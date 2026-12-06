package com.holysteps.app.blocker

import android.app.PendingIntent
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.holysteps.app.data.FreedomStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.random.Random

/**
 * The site filter: a DNS-only VPN that lives entirely on this phone.
 *
 * Only one address, a made-up DNS server (10.111.222.2), is routed into the tunnel, so everything else the phone does
 * goes straight out as usual and is never seen by this service. The phone's apps ask that server for the address of a
 * name; each question is checked against the person's settings (see [decide]). Blocked names get "no such site",
 * safe-search names get the search engine's own filtered address, and everything else is passed unchanged to the
 * chosen resolver over a socket that bypasses the tunnel ([protect]). No traffic content is read, nothing is sent to
 * HolySteps, and the only thing kept is a short local list of what was stopped.
 *
 * If Android or another VPN app takes the VPN away ([onRevoke]), that is recorded and the accountability partner, if
 * the person set one up and allowed it, hears that protection went off. The wait on weakening changes can't be enforced
 * against Android's own settings, which is why that alert exists.
 */
class DnsVpnService : VpnService() {
    companion object {
        private const val TAG = "SiteBlock"
        const val ACTION_STOP = "com.holysteps.app.blocker.STOP"
        private val TUN_ADDR = byteArrayOf(10, 111, 222.toByte(), 1)
        private val DNS_ADDR = byteArrayOf(10, 111, 222.toByte(), 2)
        private const val UPSTREAM_TIMEOUT_MS = 2500
        private const val FLUSH_EVERY_MS = 15_000L
        private const val REPEAT_WINDOW_MS = 60_000L

        private val _running = MutableStateFlow(false)
        /** True while the tunnel is up. */
        val running: StateFlow<Boolean> = _running.asStateFlow()
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val pool = ThreadPoolExecutor(2, 6, 30, TimeUnit.SECONDS, ArrayBlockingQueue(128), ThreadPoolExecutor.DiscardPolicy())
    private val hits = ConcurrentLinkedQueue<BlockedHit>()
    private val lastHit = ConcurrentHashMap<String, Long>()
    private val rewriteCache = ConcurrentHashMap<String, Pair<Long, List<ByteArray>>>()
    private val writeLock = Any()

    @Volatile private var settings = BlockSettings()
    @Volatile private var tun: ParcelFileDescriptor? = null
    @Volatile private var out: FileOutputStream? = null
    @Volatile private var intentionalStop = false
    @Volatile private var starting = false
    private var reader: Thread? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            intentionalStop = true
            shutdown()
            stopSelf()
            return START_NOT_STICKY
        }
        if (!SiteBlocker.available) { stopSelf(); return START_NOT_STICKY }
        if (tun == null && !starting) {
            starting = true
            scope.launch { try { begin() } finally { starting = false } }
        }
        return START_STICKY
    }

    private suspend fun begin() {
        FreedomStore.init(applicationContext)
        if (withTimeoutOrNull(10_000) { FreedomStore.ready.first { it } } != true) { stopSelf(); return }
        settings = FreedomStore.state.value.block
        if (!settings.enabled) { stopSelf(); return }
        val fd = try {
            Builder()
                .setSession("HolySteps site blocking")
                .setMtu(1500)
                .addAddress(InetAddress.getByAddress(TUN_ADDR), 32)
                .addDnsServer(InetAddress.getByAddress(DNS_ADDR))
                .addRoute(InetAddress.getByAddress(DNS_ADDR), 32)
                .setBlocking(true)
                .apply {
                    if (Build.VERSION.SDK_INT >= 29) setMetered(false)
                    runCatching {
                        val open = PendingIntent.getActivity(
                            this@DnsVpnService, 2101,
                            Intent(this@DnsVpnService, com.holysteps.app.MainActivity::class.java)
                                .putExtra("open_route", "freedom_block")
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                        )
                        setConfigureIntent(open)
                    }
                }
                .establish()
        } catch (e: Exception) {
            Log.w(TAG, "could not set up the tunnel", e)
            null
        }
        if (fd == null) {
            // The person hasn't (or no longer) allowed the VPN: record that protection is not running.
            if (!intentionalStop) SiteBlocker.protectionLost(applicationContext)
            stopSelf()
            return
        }
        tun = fd
        out = FileOutputStream(fd.fileDescriptor)
        _running.value = true
        reader = Thread({ readLoop(fd) }, "site-filter-reader").also { it.isDaemon = true; it.start() }
        scope.launch { watchSettings() }
        scope.launch { flushLoop() }
    }

    /** Follows the person's settings; the tunnel closes itself when the filter is turned off. */
    private suspend fun watchSettings() {
        FreedomStore.state.collect { s ->
            settings = s.block
            if (!s.block.enabled && !intentionalStop) {
                intentionalStop = true
                shutdown()
                stopSelf()
            }
        }
    }

    private suspend fun flushLoop() {
        while (scope.isActive) {
            delay(FLUSH_EVERY_MS)
            flushHits()
            val cutoff = System.currentTimeMillis() - REPEAT_WINDOW_MS
            lastHit.entries.removeIf { it.value < cutoff }
        }
    }

    private fun flushHits() {
        val batch = ArrayList<BlockedHit>()
        while (true) batch.add(hits.poll() ?: break)
        if (batch.isEmpty()) return
        FreedomStore.update { it.copy(block = it.block.addHits(batch)) }
    }

    // ── Packets ──────────────────────────────────────────────────────────────

    private fun readLoop(fd: ParcelFileDescriptor) {
        val input = FileInputStream(fd.fileDescriptor)
        val buf = ByteArray(32767)
        try {
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (n == 0) continue
                handlePacket(buf, n)
            }
        } catch (e: IOException) {
            // The tunnel was closed (we shut down, or Android revoked it).
        } catch (e: Exception) {
            Log.w(TAG, "reader stopped", e)
        }
    }

    private fun handlePacket(p: ByteArray, n: Int) {
        if (n < 20 || (p[0].toInt() and 0xF0) != 0x40) return                       // IPv4 only; nothing else is routed here
        if (!(p[16] == DNS_ADDR[0] && p[17] == DNS_ADDR[1] && p[18] == DNS_ADDR[2] && p[19] == DNS_ADDR[3])) return
        when (p[9].toInt() and 0xFF) {
            17 -> {
                val d = parseIpv4Udp(p, n) ?: return
                if (d.dstPort != 53) return
                try { pool.execute { answer(d) } } catch (_: RejectedExecutionException) { }
            }
            6 -> buildTcpReset(p, n)?.let { write(it) }                              // we only speak UDP: fail TCP fast
        }
    }

    private fun write(packet: ByteArray) {
        val o = out ?: return
        try { synchronized(writeLock) { o.write(packet) } } catch (_: IOException) { }
    }

    private fun reply(d: UdpDatagram, dns: ByteArray) {
        write(buildIpv4Udp(DNS_ADDR, d.src, 53, d.srcPort, dns))
    }

    private fun answer(d: UdpDatagram) {
        try {
            val q = parseDnsQuestion(d.payload) ?: return
            val response = when (val decision = decide(q.name, settings)) {
                is Decision.Allow -> forward(d.payload) ?: buildDnsResponse(d.payload, q, RCODE_SERVFAIL)
                is Decision.Block -> {
                    record(q.name, decision.reason)
                    buildDnsResponse(d.payload, q, RCODE_NXDOMAIN)
                }
                is Decision.Rewrite -> rewrite(d.payload, q, decision.target)
            }
            reply(d, response)
        } catch (e: Exception) {
            Log.w(TAG, "could not answer a question", e)
        }
    }

    private fun record(name: String, reason: BlockReason) {
        if (reason == BlockReason.LOOPHOLE) return                                  // system chatter, not the person's doing
        val now = System.currentTimeMillis()
        val prev = lastHit.put(name, now)
        if (prev != null && now - prev < REPEAT_WINDOW_MS) return                   // one page load asks for a name several times
        hits.add(BlockedHit(name, reason, now))
        if (hits.size >= 10) scope.launch { flushHits() }
    }

    /** Answers a search-engine name with its safe-search host's addresses; other record types pass through. */
    private fun rewrite(raw: ByteArray, q: DnsQuestion, target: String): ByteArray = when (q.type) {
        TYPE_A, TYPE_AAAA -> {
            val addresses = lookup(target, q.type)
            if (addresses.isEmpty()) buildDnsResponse(raw, q, RCODE_SERVFAIL)
            else buildDnsResponse(raw, q, RCODE_OK, q.type, addresses, 60)
        }
        // Browsers may ask for an HTTPS record carrying their own address hints; "none" sends them back to A/AAAA.
        TYPE_HTTPS -> buildDnsResponse(raw, q, RCODE_OK)
        else -> forward(raw) ?: buildDnsResponse(raw, q, RCODE_SERVFAIL)
    }

    private fun lookup(target: String, type: Int): List<ByteArray> {
        val key = "$target/$type"
        val now = System.currentTimeMillis()
        rewriteCache[key]?.let { (expires, list) -> if (expires > now && list.isNotEmpty()) return list }
        val query = buildDnsQuery(Random.nextInt(0x10000), target, type) ?: return emptyList()
        val resp = forward(query)?.let { parseDnsAnswers(it) }
        val list = resp?.takeIf { it.rcode == RCODE_OK }?.addresses?.filter { it.first == type }?.map { it.second }.orEmpty()
        if (list.isNotEmpty()) {
            if (rewriteCache.size > 32) rewriteCache.clear()
            rewriteCache[key] = now + 60_000 to list
        }
        return list
    }

    // ── Upstream ─────────────────────────────────────────────────────────────

    private fun upstreams(): List<InetAddress> {
        val choice = settings.resolver
        val names = if (choice == ResolverChoice.NETWORK) networkDns() else choice.servers
        val list = (names.ifEmpty { ResolverChoice.CLOUDFLARE.servers }).mapNotNull { runCatching { InetAddress.getByName(it) }.getOrNull() }
        // IPv4 first: a phone on an IPv4-only network shouldn't wait for an IPv6 attempt to fail.
        return list.sortedBy { it.address.size != 4 }
    }

    /** The DNS servers of the real (non-VPN) network, for people who want their own network's resolver. */
    private fun networkDns(): List<String> = runCatching {
        val cm = getSystemService(ConnectivityManager::class.java)
        cm.allNetworks.asSequence()
            .filter { n -> cm.getNetworkCapabilities(n)?.let { it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && !it.hasTransport(NetworkCapabilities.TRANSPORT_VPN) } == true }
            .flatMap { n -> cm.getLinkProperties(n)?.dnsServers.orEmpty().asSequence() }
            .mapNotNull { it.hostAddress }
            .filter { !it.startsWith("10.111.222.") }
            .distinct().toList()
    }.getOrDefault(emptyList())

    /** Sends [query] to the resolvers in turn and returns the first answer, or null if none answered. */
    private fun forward(query: ByteArray): ByteArray? {
        for (server in upstreams().take(3)) {
            val udp = queryUdp(server, query) ?: continue
            val parsed = parseDnsAnswers(udp)
            if (parsed != null && parsed.truncated) queryTcp(server, query)?.let { return it }
            return udp
        }
        return null
    }

    private fun queryUdp(server: InetAddress, query: ByteArray): ByteArray? = try {
        DatagramSocket().use { s ->
            protect(s)                                                              // never route our own lookups back into the tunnel
            s.soTimeout = UPSTREAM_TIMEOUT_MS
            s.connect(InetSocketAddress(server, 53))
            s.send(DatagramPacket(query, query.size))
            val buf = ByteArray(4096)
            val p = DatagramPacket(buf, buf.size)
            s.receive(p)
            if (p.length >= 12 && buf[0] == query[0] && buf[1] == query[1]) buf.copyOf(p.length) else null
        }
    } catch (e: IOException) { null }

    private fun queryTcp(server: InetAddress, query: ByteArray): ByteArray? = try {
        Socket().use { s ->
            protect(s)
            s.soTimeout = UPSTREAM_TIMEOUT_MS
            s.connect(InetSocketAddress(server, 53), UPSTREAM_TIMEOUT_MS)
            val o = s.getOutputStream()
            o.write(byteArrayOf((query.size shr 8).toByte(), query.size.toByte())); o.write(query); o.flush()
            val i = s.getInputStream()
            val h = ByteArray(2)
            readFully(i, h)
            val len = ((h[0].toInt() and 0xFF) shl 8) or (h[1].toInt() and 0xFF)
            if (len < 12) null else ByteArray(len).also { readFully(i, it) }
        }
    } catch (e: IOException) { null }

    private fun readFully(i: java.io.InputStream, b: ByteArray) {
        var off = 0
        while (off < b.size) { val n = i.read(b, off, b.size - off); if (n < 0) throw IOException("closed"); off += n }
    }

    // ── Stopping ─────────────────────────────────────────────────────────────

    private fun shutdown() {
        _running.value = false
        flushHits()
        reader?.interrupt()
        runCatching { tun?.close() }
        tun = null; out = null
        pool.shutdownNow()
        scope.cancel()
    }

    /** Android or another VPN app took the VPN away. */
    override fun onRevoke() {
        if (!intentionalStop) SiteBlocker.protectionLost(applicationContext)
        shutdown()
        super.onRevoke()
    }

    override fun onDestroy() {
        _running.value = false
        runCatching { tun?.close() }
        scope.cancel()
        super.onDestroy()
    }
}
