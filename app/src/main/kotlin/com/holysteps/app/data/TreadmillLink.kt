package com.holysteps.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

// ═════════════════════════════════════════════════════════════════════════════
// The live link to a treadmill: Bluetooth (the standard Fitness Machine Service, 0x1826) or the local Wi-Fi service some
// treadmills offer (Wahoo Direct Connect). Read only: it listens, it never sends a command. Nothing leaves the phone.
// ═════════════════════════════════════════════════════════════════════════════

enum class LinkPhase { IDLE, SCANNING, CONNECTING, CONNECTED, LOST, ERROR }

data class TreadmillDevice(val id: String, val name: String, val rssi: Int?, val wifi: Boolean, val host: String? = null, val port: Int = 0)

data class LinkUi(
    val phase: LinkPhase = LinkPhase.IDLE,
    val devices: List<TreadmillDevice> = emptyList(),
    val deviceName: String = "",
    val message: String = "",
    val live: TreadmillLive = TreadmillLive(),
    val features: FtmsFeatures? = null,
    val startMs: Long = 0L,
    val wifiSearching: Boolean = false,
    val gotData: Boolean = false
)

@SuppressLint("MissingPermission")   // every entry point checks hasBlePermissions first
object TreadmillLink {
    private const val TAG = "TreadmillLink"
    private const val SCAN_MS = 20_000L
    private val main = Handler(Looper.getMainLooper())
    private val _ui = MutableStateFlow(LinkUi())
    val ui: StateFlow<LinkUi> = _ui.asStateFlow()

    private var tracker: TreadmillTracker? = null
    private var body = WalkBody()
    private var gatt: BluetoothGatt? = null
    private var scanning: ScanCallback? = null
    private val found = LinkedHashMap<String, TreadmillDevice>()
    private var queue = ArrayDeque<() -> Unit>()
    private var queueBusy = false
    private var socket: Socket? = null
    @Volatile private var wifiToken = 0
    private var nsd: NsdManager? = null
    private var nsdListener: NsdManager.DiscoveryListener? = null

    private fun uuid(s: String) = UUID.fromString(s)

    // ── Permissions and Bluetooth state ──────────────────────────────────────

    /** Android 12+: Nearby devices (scan and connect; location is not needed). Android 11 and earlier: location. */
    fun requiredPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        else arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)

    fun hasBlePermissions(ctx: Context): Boolean = requiredPermissions().all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED }

    fun hasBluetoothHardware(ctx: Context): Boolean = ctx.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    private fun adapter(ctx: Context): BluetoothAdapter? = (ctx.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    fun bluetoothOn(ctx: Context): Boolean = runCatching { adapter(ctx)?.isEnabled == true }.getOrDefault(false)

    fun begin(body: WalkBody) { this.body = body }

    // ── Bluetooth scan ───────────────────────────────────────────────────────

    fun startScan(ctx: Context) {
        if (!hasBluetoothHardware(ctx)) return fail("This phone has no Bluetooth Low Energy, which treadmills use. Try From an app, or enter it yourself.")
        if (!hasBlePermissions(ctx)) return fail("Allow Nearby devices to find your treadmill.")
        val ad = adapter(ctx)
        if (ad == null || !ad.isEnabled) return fail("Bluetooth is off. Turn it on, then try again.")
        val sc = ad.bluetoothLeScanner ?: return fail("Bluetooth is not ready. Turn it off and on, then try again.")
        stopScan()
        found.keys.removeAll { found[it]?.wifi == false }
        publishDevices()
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, r: ScanResult) {
                val name = runCatching { r.scanRecord?.deviceName ?: r.device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Treadmill"
                found[r.device.address] = TreadmillDevice(r.device.address, name, r.rssi, wifi = false)
                publishDevices()
            }
            override fun onScanFailed(errorCode: Int) { Log.w(TAG, "scan failed $errorCode"); stopScan(); fail("Could not search for treadmills. Try again.") }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(uuid(Ftms.SERVICE_FITNESS_MACHINE))).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        val ok = runCatching { sc.startScan(filters, settings, cb) }.isSuccess
        if (!ok) return fail("Could not start the search. Check Bluetooth and try again.")
        scanning = cb
        _ui.update { it.copy(phase = LinkPhase.SCANNING, message = "") }
        main.postDelayed({ if (scanning === cb) { stopScan(); idleAfterScan() } }, SCAN_MS)
    }

    private fun idleAfterScan() { _ui.update { if (it.phase == LinkPhase.SCANNING) it.copy(phase = LinkPhase.IDLE) else it } }

    fun stopScan() {
        val cb = scanning ?: return
        scanning = null
        main.removeCallbacksAndMessages(null)
        // The adapter is reached through a stored context-free path; stopScan needs the scanner, which the callback identifies.
        runCatching { BluetoothAdapter.getDefaultAdapter()?.bluetoothLeScanner?.stopScan(cb) }
        idleAfterScan()
    }

    private fun publishDevices() { _ui.update { it.copy(devices = found.values.sortedByDescending { d -> d.rssi ?: -127 }) } }

    private fun fail(msg: String) { _ui.update { it.copy(phase = LinkPhase.ERROR, message = msg) } }

    // ── Bluetooth connect ────────────────────────────────────────────────────

    fun connect(ctx: Context, d: TreadmillDevice) {
        if (d.wifi) return connectWifi(d)
        if (!hasBlePermissions(ctx)) return fail("Allow Nearby devices to connect.")
        val dev: BluetoothDevice = runCatching { adapter(ctx)?.getRemoteDevice(d.id) }.getOrNull() ?: return fail("That treadmill is no longer in range. Search again.")
        stopScan()
        disconnectQuietly()
        tracker = TreadmillTracker(body, System.currentTimeMillis())
        _ui.value = LinkUi(phase = LinkPhase.CONNECTING, devices = _ui.value.devices, deviceName = d.name, startMs = tracker!!.startMs)
        queue.clear(); queueBusy = false
        gatt = runCatching { dev.connectGatt(ctx.applicationContext, false, gattCb, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
        if (gatt == null) fail("Could not connect. Try again.")
        main.postDelayed({ if (_ui.value.phase == LinkPhase.CONNECTING) { disconnectQuietly(); fail("The treadmill did not answer. Wake it up, close other apps that use it, and try again.") } }, 20_000L)
    }

    private fun next() {
        main.post {
            val op = queue.removeFirstOrNull()
            if (op == null) { queueBusy = false; return@post }
            queueBusy = true
            runCatching { op() }.onFailure { Log.w(TAG, "op failed ${it.javaClass.simpleName}"); next() }
        }
    }
    private fun enqueue(op: () -> Unit) { main.post { queue.addLast(op); if (!queueBusy) next() } }

    private val gattCb = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (g !== gatt) return
            if (newState == BluetoothProfile.STATE_CONNECTED) { main.post { runCatching { g.discoverServices() } } }
            else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                runCatching { g.close() }
                gatt = null
                main.post { lost(if (_ui.value.phase == LinkPhase.CONNECTING) "Could not connect. Wake the treadmill, close other apps that use it, and try again." else null) }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val svc = g.getService(uuid(Ftms.SERVICE_FITNESS_MACHINE))
            val data = svc?.getCharacteristic(uuid(Ftms.CHAR_TREADMILL_DATA))
            if (svc == null || data == null) { main.post { disconnectQuietly(); fail("This device does not share treadmill data over Bluetooth. Try From an app or Wi-Fi, or enter it yourself.") }; return }
            main.post { main.removeCallbacksAndMessages(null); _ui.update { it.copy(phase = LinkPhase.CONNECTED, message = "") } }
            svc.getCharacteristic(uuid(Ftms.CHAR_FEATURE))?.let { c -> enqueue { if (!g.readCharacteristic(c)) next() } }
            enqueue { if (!setNotify(g, data)) next() }
            g.getService(uuid(Ftms.SERVICE_HEART_RATE))?.getCharacteristic(uuid(Ftms.CHAR_HEART_RATE))?.let { hr -> enqueue { if (!setNotify(g, hr)) next() } }
        }

        @Deprecated("API 33 uses the overload below")
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, status: Int) { @Suppress("DEPRECATION") handleRead(c.uuid, c.value, status) }
        override fun onCharacteristicRead(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray, status: Int) { handleRead(c.uuid, value, status) }

        @Deprecated("API 33 uses the overload below")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) { @Suppress("DEPRECATION") handleData(c.uuid, c.value) }
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) { handleData(c.uuid, value) }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) { next() }
    }

    /** Turns on notifications (or indications when that is all the characteristic offers) by writing its CCCD. */
    private fun setNotify(g: BluetoothGatt, c: BluetoothGattCharacteristic): Boolean {
        val notify = c.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0
        val indicate = c.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
        if (!notify && !indicate) return false
        if (!g.setCharacteristicNotification(c, true)) return false
        val cccd = c.getDescriptor(uuid(Ftms.CCCD)) ?: return false
        val v = if (notify) BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE else BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) g.writeDescriptor(cccd, v) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        else @Suppress("DEPRECATION") run { cccd.value = v; g.writeDescriptor(cccd) }
    }

    private fun handleRead(u: UUID, v: ByteArray?, status: Int) {
        if (status == BluetoothGatt.GATT_SUCCESS && u == uuid(Ftms.CHAR_FEATURE)) FtmsParser.parseFeatures(v)?.let { f -> _ui.update { it.copy(features = f) } }
        next()
    }

    private fun handleData(u: UUID, v: ByteArray?) = onBytes(u.toString().lowercase(), v)

    /** One notification from either link. Anything malformed is ignored. */
    private fun onBytes(char: String, v: ByteArray?) {
        val t = tracker ?: return
        val now = System.currentTimeMillis()
        when (char) {
            Ftms.CHAR_TREADMILL_DATA -> FtmsParser.parseTreadmillData(v)?.let { t.onReading(now, it); publish(true) }
            Ftms.CHAR_HEART_RATE -> FtmsParser.parseHeartRate(v)?.let { t.onHeartRate(now, it); publish(false) }
        }
    }

    private fun publish(data: Boolean) {
        val t = tracker ?: return
        _ui.update { it.copy(live = t.live(), gotData = it.gotData || data) }
    }

    /** Called once a second by the screen so the clock moves between notifications. */
    fun refresh() { if (_ui.value.phase == LinkPhase.CONNECTED) publish(false) }

    private fun lost(connectError: String?) {
        val t = tracker
        if (connectError != null) { fail(connectError); return }
        if (t != null && t.seen) _ui.update { it.copy(phase = LinkPhase.LOST, live = t.live(), message = "The treadmill disconnected. What was recorded is kept: save it or start over.") }
        else if (_ui.value.phase != LinkPhase.IDLE && _ui.value.phase != LinkPhase.ERROR) fail("The treadmill disconnected before sending anything. Try again.")
    }

    // ── Wi-Fi (Wahoo Direct Connect): found with mDNS, then a local TCP socket ─────

    fun startWifiSearch(ctx: Context) {
        stopWifiSearch()
        val m = ctx.applicationContext.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return fail("This phone cannot search the network.")
        nsd = m
        val l = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(t: String) {}
            override fun onServiceFound(s: NsdServiceInfo) {
                @Suppress("DEPRECATION")
                runCatching { m.resolveService(s, object : NsdManager.ResolveListener {
                    override fun onResolveFailed(i: NsdServiceInfo, e: Int) {}
                    override fun onServiceResolved(i: NsdServiceInfo) {
                        val host = i.host?.hostAddress ?: return
                        val id = "wifi:$host:${i.port}"
                        found[id] = TreadmillDevice(id, i.serviceName.ifBlank { "Treadmill" }, null, wifi = true, host = host, port = i.port)
                        main.post { publishDevices() }
                    }
                }) }
            }
            override fun onServiceLost(s: NsdServiceInfo) {}
            override fun onDiscoveryStopped(t: String) {}
            override fun onStartDiscoveryFailed(t: String, e: Int) { main.post { _ui.update { it.copy(wifiSearching = false, message = "Could not search the network.") } } }
            override fun onStopDiscoveryFailed(t: String, e: Int) {}
        }
        nsdListener = l
        if (runCatching { m.discoverServices(DirCon.MDNS_TYPE, NsdManager.PROTOCOL_DNS_SD, l) }.isFailure) { nsdListener = null; return fail("Could not search the network.") }
        _ui.update { it.copy(wifiSearching = true, message = "") }
        main.postDelayed({ stopWifiSearch() }, SCAN_MS)
    }

    fun stopWifiSearch() {
        val l = nsdListener ?: return
        nsdListener = null
        runCatching { nsd?.stopServiceDiscovery(l) }
        _ui.update { it.copy(wifiSearching = false) }
    }

    private fun connectWifi(d: TreadmillDevice) {
        val host = d.host ?: return
        stopWifiSearch(); stopScan(); disconnectQuietly()
        tracker = TreadmillTracker(body, System.currentTimeMillis())
        _ui.value = LinkUi(phase = LinkPhase.CONNECTING, devices = _ui.value.devices, deviceName = d.name, startMs = tracker!!.startMs)
        val token = ++wifiToken
        Thread {
            var s: Socket? = null
            try {
                s = Socket().also { it.connect(InetSocketAddress(host, d.port), 5000); it.soTimeout = 0 }
                socket = s
                val out = s.getOutputStream(); val inp = s.getInputStream()
                // Listen only: ask which services and characteristics exist, then switch notifications on. No control messages.
                out.write(DirCon.encode(DirCon.MSG_DISCOVER_SERVICES, 1)); out.flush()
                out.write(DirCon.encode(DirCon.MSG_ENABLE_NOTIFICATIONS, 2, DirCon.enablePayload(Ftms.CHAR_TREADMILL_DATA, true))); out.flush()
                out.write(DirCon.encode(DirCon.MSG_ENABLE_NOTIFICATIONS, 3, DirCon.enablePayload(Ftms.CHAR_HEART_RATE, true))); out.flush()
                main.post { if (token == wifiToken) { _ui.update { it.copy(phase = LinkPhase.CONNECTED, message = "") }
                    main.postDelayed({ val u = _ui.value; if (token == wifiToken && u.phase == LinkPhase.CONNECTED && !u.gotData) _ui.update { x -> x.copy(message = "Connected, but this treadmill is not sending data over Wi-Fi yet. Start it, or use Bluetooth or From an app.") } }, 10_000L) } }
                val buf = ByteArray(4096); var have = 0
                while (token == wifiToken) {
                    val n = inp.read(buf, have, buf.size - have)
                    if (n < 0) break
                    have += n
                    while (true) {
                        val (m, used) = DirCon.decode(buf, have) ?: break
                        System.arraycopy(buf, used, buf, 0, have - used); have -= used
                        DirCon.notification(m)?.let { (c, v) -> onBytes(c, v) }
                    }
                    if (have >= buf.size) have = 0
                }
            } catch (e: Exception) {
                Log.w(TAG, "wifi ${e.javaClass.simpleName}")
            } finally {
                runCatching { s?.close() }
                if (token == wifiToken) main.post { lost(if (_ui.value.phase == LinkPhase.CONNECTING) "Could not connect over Wi-Fi. Make sure the phone and treadmill are on the same network, or use Bluetooth or From an app." else null) }
            }
        }.also { it.isDaemon = true }.start()
    }

    // ── Ending ───────────────────────────────────────────────────────────────

    private fun disconnectQuietly() {
        wifiToken++
        runCatching { socket?.close() }; socket = null
        val g = gatt; gatt = null
        runCatching { g?.disconnect(); g?.close() }
        queue.clear(); queueBusy = false
    }

    /** Stops listening. The session so far stays in [ui] (phase LOST) so it can be saved. */
    fun stop() {
        val t = tracker
        disconnectQuietly()
        _ui.update { if (t != null && t.seen) it.copy(phase = LinkPhase.LOST, live = t.live(), message = "") else LinkUi(devices = it.devices) }
    }

    /** The session as a walk record to save, or null when too little was recorded. */
    fun record(id: String): WalkRecord? = tracker?.toRecord(id, System.currentTimeMillis())

    /** Forget the session (after saving or discarding). */
    fun reset() { disconnectQuietly(); stopScan(); stopWifiSearch(); tracker = null; _ui.value = LinkUi() }
}
