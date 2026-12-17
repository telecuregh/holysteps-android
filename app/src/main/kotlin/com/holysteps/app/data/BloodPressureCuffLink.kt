package com.holysteps.app.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID

// ═════════════════════════════════════════════════════════════════════════════
// The live link to a Bluetooth blood-pressure cuff (standard Blood Pressure service, 0x1810). Read only: it listens for the
// cuff's indications and never sends anything to it. Readings stay on the phone and only go into the blood-pressure log
// when the person taps Save. The scan, permission and Bluetooth-state helpers are the Treadmill ones (TreadmillLink).
// ═════════════════════════════════════════════════════════════════════════════

data class CuffDevice(val id: String, val name: String, val rssi: Int?)

/** A reading the cuff sent, with the time to log it at and whether it was saved already. */
data class CuffItem(val reading: CuffReading, val atMs: Long, val saved: Boolean = false)

data class CuffUi(
    val phase: LinkPhase = LinkPhase.IDLE,
    val devices: List<CuffDevice> = emptyList(),
    val deviceName: String = "",
    val message: String = "",
    /** Newest first. */
    val items: List<CuffItem> = emptyList(),
    /** Cuff pressure in mmHg while it inflates (Intermediate Cuff Pressure), or null. */
    val livePressure: Int? = null,
    /** True once the cuff accepted indications, so it is ready for a measurement. */
    val ready: Boolean = false
)

@SuppressLint("MissingPermission")   // every entry point checks the Treadmill permission helper first
object BloodPressureCuffLink {
    private const val TAG = "BpCuffLink"
    private const val SCAN_MS = 20_000L
    private val main = Handler(Looper.getMainLooper())
    private val _ui = MutableStateFlow(CuffUi())
    val ui: StateFlow<CuffUi> = _ui.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private var scanning: ScanCallback? = null
    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null
    private val found = LinkedHashMap<String, CuffDevice>()
    private var queue = ArrayDeque<() -> Unit>()
    private var queueBusy = false

    private fun uuid(s: String) = UUID.fromString(s)

    private fun adapter(ctx: Context): BluetoothAdapter? =
        (ctx.applicationContext.getSystemService(Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager)?.adapter

    // ── Scan ─────────────────────────────────────────────────────────────────

    fun startScan(ctx: Context) {
        if (!TreadmillLink.hasBluetoothHardware(ctx)) return fail("This phone has no Bluetooth Low Energy, which blood-pressure cuffs use. You can still type your readings in.")
        if (!TreadmillLink.hasBlePermissions(ctx)) return fail("Allow Nearby devices to find your cuff.")
        val ad = adapter(ctx)
        if (ad == null || !ad.isEnabled) return fail("Bluetooth is off. Turn it on, then try again.")
        val sc = ad.bluetoothLeScanner ?: return fail("Bluetooth is not ready. Turn it off and on, then try again.")
        stopScan()
        found.clear()
        _ui.update { it.copy(devices = emptyList()) }
        val cb = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, r: ScanResult) {
                val name = runCatching { r.scanRecord?.deviceName ?: r.device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Blood-pressure cuff"
                found[r.device.address] = CuffDevice(r.device.address, name, r.rssi)
                _ui.update { it.copy(devices = found.values.sortedByDescending { d -> d.rssi ?: -127 }) }
            }
            override fun onScanFailed(errorCode: Int) { Log.w(TAG, "scan failed $errorCode"); stopScan(); fail("Could not search for cuffs. Try again.") }
        }
        val filters = listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(uuid(BpGatt.SERVICE_BLOOD_PRESSURE))).build())
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        if (runCatching { sc.startScan(filters, settings, cb) }.isFailure) return fail("Could not start the search. Check Bluetooth and try again.")
        scanning = cb; scanner = sc
        _ui.update { it.copy(phase = LinkPhase.SCANNING, message = "") }
        main.postDelayed({ if (scanning === cb) stopScan() }, SCAN_MS)
    }

    fun stopScan() {
        val cb = scanning ?: return
        scanning = null
        runCatching { scanner?.stopScan(cb) }
        scanner = null
        _ui.update { if (it.phase == LinkPhase.SCANNING) it.copy(phase = LinkPhase.IDLE) else it }
    }

    private fun fail(msg: String) { _ui.update { it.copy(phase = LinkPhase.ERROR, message = msg) } }

    // ── Connect ──────────────────────────────────────────────────────────────

    fun connect(ctx: Context, d: CuffDevice) {
        if (!TreadmillLink.hasBlePermissions(ctx)) return fail("Allow Nearby devices to connect.")
        val dev: BluetoothDevice = runCatching { adapter(ctx)?.getRemoteDevice(d.id) }.getOrNull() ?: return fail("That cuff is no longer in range. Search again.")
        stopScan()
        closeGatt()
        _ui.value = CuffUi(phase = LinkPhase.CONNECTING, devices = _ui.value.devices, deviceName = d.name)
        gatt = runCatching { dev.connectGatt(ctx.applicationContext, false, gattCb, BluetoothDevice.TRANSPORT_LE) }.getOrNull()
        if (gatt == null) return fail("Could not connect. Try again.")
        main.postDelayed({ if (_ui.value.phase == LinkPhase.CONNECTING) { closeGatt(); fail("The cuff did not answer. Switch it on, put it in pairing mode if it has one, and try again.") } }, 25_000L)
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
            if (newState == BluetoothProfile.STATE_CONNECTED) main.post { runCatching { g.discoverServices() } }
            else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                runCatching { g.close() }
                gatt = null
                main.post { lost() }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val svc = g.getService(uuid(BpGatt.SERVICE_BLOOD_PRESSURE))
            val meas = svc?.getCharacteristic(uuid(BpGatt.CHAR_MEASUREMENT))
            if (svc == null || meas == null) { main.post { closeGatt(); fail("This device does not share blood-pressure readings over Bluetooth. Some cuffs only work with their own app: you can still type your readings in.") }; return }
            main.post { main.removeCallbacksAndMessages(null); _ui.update { it.copy(phase = LinkPhase.CONNECTED, message = "") } }
            enqueue { if (!enable(g, meas, indicate = true)) { main.post { _ui.update { it.copy(message = "The cuff did not accept the connection. Try pairing it in Bluetooth settings, then connect again.") } }; next() } }
            svc.getCharacteristic(uuid(BpGatt.CHAR_INTERMEDIATE))?.let { c -> enqueue { if (!enable(g, c, indicate = false)) next() } }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, d: BluetoothGattDescriptor, status: Int) {
            if (d.characteristic.uuid == uuid(BpGatt.CHAR_MEASUREMENT)) {
                main.post {
                    if (status == BluetoothGatt.GATT_SUCCESS) _ui.update { it.copy(ready = true, message = "") }
                    else _ui.update { it.copy(message = "The cuff did not accept the connection. Try pairing it in Bluetooth settings, then connect again.") }
                }
            }
            next()
        }

        @Deprecated("API 33 uses the overload below")
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic) { @Suppress("DEPRECATION") handle(c.uuid, c.value) }
        override fun onCharacteristicChanged(g: BluetoothGatt, c: BluetoothGattCharacteristic, value: ByteArray) { handle(c.uuid, value) }
    }

    /** Turns on indications (the measurement; the standard says 0x2A35 is indicate-only) or notifications by writing the CCCD. */
    private fun enable(g: BluetoothGatt, c: BluetoothGattCharacteristic, indicate: Boolean): Boolean {
        if (!g.setCharacteristicNotification(c, true)) return false
        val cccd = c.getDescriptor(uuid(Ftms.CCCD)) ?: return false
        val supportsInd = c.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0
        val v = if (indicate && supportsInd) BluetoothGattDescriptor.ENABLE_INDICATION_VALUE else BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) g.writeDescriptor(cccd, v) == android.bluetooth.BluetoothStatusCodes.SUCCESS
        else @Suppress("DEPRECATION") run { cccd.value = v; g.writeDescriptor(cccd) }
    }

    private fun handle(u: UUID, v: ByteArray?) {
        val copy = v?.copyOf()
        main.post {
            when (u) {
                uuid(BpGatt.CHAR_MEASUREMENT) -> BpParser.parseMeasurement(copy)?.let { r -> add(r, System.currentTimeMillis()) }
                uuid(BpGatt.CHAR_INTERMEDIATE) -> BpParser.parseIntermediate(copy)?.let { p -> _ui.update { it.copy(livePressure = p) } }
            }
        }
    }

    /** Adds a reading (the same one sent twice, as cuffs sometimes do, is kept once). */
    internal fun add(r: CuffReading, now: Long) {
        val at = BpParser.readingTime(r, now)
        _ui.update { u ->
            if (u.items.any { it.atMs == at && it.reading.sys == r.sys && it.reading.dia == r.dia }) u
            else u.copy(items = (listOf(CuffItem(r, at)) + u.items).sortedByDescending { it.atMs }.take(30), livePressure = null)
        }
    }

    fun markSaved(item: CuffItem) { _ui.update { u -> u.copy(items = u.items.map { if (it === item) it.copy(saved = true) else it }) } }

    private fun lost() {
        val had = _ui.value.items.isNotEmpty()
        when (_ui.value.phase) {
            LinkPhase.CONNECTING -> fail("Could not connect. Switch the cuff on, put it in pairing mode if it has one, close other apps that use it, and try again.")
            LinkPhase.IDLE, LinkPhase.ERROR -> {}
            else -> _ui.update { it.copy(phase = LinkPhase.LOST, ready = false, livePressure = null, message = if (had) "The cuff disconnected. Readings it sent are kept here until you leave this screen." else "The cuff disconnected before sending a reading. Connect again, then start a measurement.") }
        }
    }

    private fun closeGatt() {
        main.removeCallbacksAndMessages(null)
        val g = gatt; gatt = null
        runCatching { g?.disconnect(); g?.close() }
        queue.clear(); queueBusy = false
    }

    /** Disconnects but keeps the readings shown (phase LOST becomes IDLE for the screen). */
    fun disconnect() { closeGatt(); _ui.update { it.copy(phase = LinkPhase.IDLE, ready = false, livePressure = null, message = "") } }

    /** Leaves the screen: stop everything and forget what was shown. */
    fun reset() { closeGatt(); stopScan(); _ui.value = CuffUi() }
}
