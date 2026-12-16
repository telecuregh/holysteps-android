package com.holysteps.app.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import livekit.org.webrtc.ContextUtils
import livekit.org.webrtc.DataChannel
import livekit.org.webrtc.IceCandidate
import livekit.org.webrtc.MediaConstraints
import livekit.org.webrtc.MediaStream
import livekit.org.webrtc.PeerConnection
import livekit.org.webrtc.PeerConnectionFactory
import livekit.org.webrtc.SdpObserver
import livekit.org.webrtc.SessionDescription
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * HolySteps Link, the phone's side: sends this phone's full backup content straight to HolySteps open in a browser on
 * the person's computer, over an end-to-end encrypted WebRTC data channel. HolySteps' server only passes sealed
 * envelopes between the two (it never holds the key, which is only in the computer's QR code), and keeps nothing.
 *
 * WebRTC comes from the libwebrtc that the LiveKit SDK (Live Rooms) already ships (package livekit.org.webrtc), so
 * this adds no native library to the app.
 *
 * Nothing at all is sent, not even a hello, until the person taps Send ([send]).
 */
object ComputerLink {
    private const val API = "https://holysteps.org/holysteps/api/sync/"
    private const val HOST = "holysteps.org"
    private const val CONNECT_TIMEOUT_MS = 60_000L
    private const val ACK_TIMEOUT_MS = 30_000L
    private const val RESULT_TIMEOUT_MS = 90_000L
    /** The server takes 60 messages per session (both sides). The phone's own share, keeping room for a goodbye. */
    private const val MAX_POSTS = 40
    private const val BUFFER_HIGH = 1L shl 20

    /**
     * Our own STUN server (coturn on the HolySteps server, no logs; SUBPOENA-EXPOSURE A4), never Google's: a STUN
     * server sees both phones' addresses at link time. The server's /sync/ice answer, when it has one, comes first.
     */
    val STUN = listOf("stun:holysteps.org:3478")

    // The words people see. Kept here so every failure reads the same, and so the Spanish table can cover them.
    const val ERR_DIRECT = "Couldn't connect directly. Try both on the same Wi-Fi."
    const val ERR_NO_ANSWER = "The computer didn't answer. Keep the HolySteps page open on the computer and try again."
    const val ERR_EXPIRED = "This code has expired. Show a new code on the computer and scan it again."
    const val ERR_OTHER_ACCOUNT = "Sign in to the same HolySteps account on your phone."
    const val ERR_OFFLINE = "Couldn't reach HolySteps. Check your internet connection and try again."
    const val ERR_BUSY = "Too many tries. Wait a minute and try again."
    const val ERR_LOST = "The connection to the computer was lost. Try again."
    const val ERR_ENDED = "The computer ended the link."
    const val ERR_REFUSED = "The computer couldn't use the data. Show a new code and try again."
    const val ERR_STALLED = "The computer stopped responding. Try again."
    const val ERR_BACKUP = "Your data couldn't be gathered on this phone. Try again."
    const val ERR_SIGN_IN = "Sign in to your HolySteps account first."
    const val ERR_GENERIC = "Something went wrong. Try again."

    sealed interface Phase {
        data object Idle : Phase
        /** A code was scanned or opened; waiting for the person to tap Send. */
        data class Confirm(val code: LinkCode) : Phase
        data object Connecting : Phase
        data class Sending(val percent: Int) : Phase
        /** Everything went; the browser is checking it. */
        data object Finishing : Phase
        data object Sent : Phase
        data class Failed(val message: String) : Phase
    }

    private val _phase = MutableStateFlow<Phase>(Phase.Idle)
    val phase: StateFlow<Phase> = _phase.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    @Volatile private var session: Session? = null

    /** A code arrived (scanner or link). Replaces whatever was there, unless a transfer is under way. */
    fun offer(code: LinkCode): Boolean {
        if (busy()) return false
        _phase.value = Phase.Confirm(code)
        return true
    }

    fun busy(): Boolean = _phase.value.let { it is Phase.Connecting || it is Phase.Sending || it is Phase.Finishing }

    /** The person tapped Send. */
    fun send(ctx: Context) {
        val code = (_phase.value as? Phase.Confirm)?.code ?: return
        val app = ctx.applicationContext
        _phase.value = Phase.Connecting
        val s = Session(app, code)
        session = s
        job = scope.launch {
            val outcome = try {
                s.execute { if (session === s) _phase.value = it }
                Phase.Sent
            } catch (e: LinkFailure) {
                Phase.Failed(e.message ?: ERR_GENERIC)
            } catch (e: CancellationException) {
                withContext(NonCancellable) { s.close() }
                throw e
            } catch (e: Exception) {
                Phase.Failed(ERR_GENERIC)
            }
            withContext(NonCancellable) {
                if (outcome is Phase.Failed) s.sayBye("failed")
                s.close()
            }
            if (session === s) { session = null; _phase.value = outcome }
        }
    }

    /** Cancel at any time: tells the computer (bye), closes the connection, forgets the code. */
    fun cancel() {
        val s = session
        session = null
        job?.cancel(); job = null
        if (s != null) scope.launch { withContext(NonCancellable) { s.sayBye("cancelled"); s.close() } }
        _phase.value = Phase.Idle
    }

    /** Back to the start after a result was shown. */
    fun reset() { if (!busy()) _phase.value = Phase.Idle }

    // ─────────────────────────────────────────────────────────────────────────

    private class LinkFailure(message: String) : Exception(message)

    private class Session(private val app: Context, private val code: LinkCode) {
        private val sig = Signaling(code)
        private var factory: PeerConnectionFactory? = null
        private var pc: PeerConnection? = null
        private var dc: DataChannel? = null
        @Volatile private var closed = false
        @Volatile private var finished = false

        private val outbox = Channel<JSONObject>(Channel.UNLIMITED)
        private val earlyCandidates = ArrayList<JSONObject>()
        private var offerQueued = false
        private val candidateLock = Any()

        private val remotePending = ArrayList<IceCandidate>()
        @Volatile private var remoteSet = false
        private val answered = CompletableDeferred<Unit>()
        private val channelOpen = CompletableDeferred<Unit>()
        private val failure = CompletableDeferred<String>()
        @Volatile private var failMsg: String? = null
        private fun fail(message: String) { if (failMsg == null) failMsg = message; failure.complete(message) }
        private val lastAck = MutableStateFlow(-1)
        private val result = CompletableDeferred<Boolean>()

        suspend fun execute(onPhase: (Phase) -> Unit) = coroutineScope {
            // The backup is gathered while the connection is made.
            val payload = async(Dispatchers.Default) {
                runCatching { LinkPayload.gzip(LinkPayload.forComputer(Backup.snapshot(app), PairKeys.FILE, FaithFamily.FILE).let { if (TeenMode.isTeen) LinkPayload.withoutTeenCycle(it) else it }.toString().toByteArray(Charsets.UTF_8)) }.getOrNull()
            }
            val ice = sig.iceServers()
            outbox.trySend(JSONObject().put("t", "hello").put("device", deviceName()).put("app", "android " + com.holysteps.app.BuildConfig.VERSION_NAME))
            val sender = launch { sendLoop() }
            val poller = launch { pollLoop() }

            openPeer(ice)
            val offer = createOffer()
            synchronized(candidateLock) {
                outbox.trySend(JSONObject().put("t", "offer").put("sdp", offer.description))
                offerQueued = true
                earlyCandidates.forEach { outbox.trySend(it) }
                earlyCandidates.clear()
            }

            // Connect within 60 seconds, or say why not.
            try {
                withTimeout(CONNECT_TIMEOUT_MS) {
                    val first = kotlinx.coroutines.selects.select<String?> {
                        channelOpen.onAwait { null }
                        failure.onAwait { it }
                    }
                    if (first != null) throw LinkFailure(first)
                }
            } catch (e: TimeoutCancellationException) {
                throw LinkFailure(if (answered.isCompleted) ERR_DIRECT else ERR_NO_ANSWER)
            }

            val bytes = payload.await() ?: throw LinkFailure(ERR_BACKUP)
            val total = LinkPayload.chunkCount(bytes.size)
            onPhase(Phase.Sending(0))
            if (!sendFrame(LinkPayload.meta(LinkPayload.format(Backup.FORMAT), bytes, System.currentTimeMillis()))) throw LinkFailure(ERR_LOST)
            var lastShown = -1
            for (i in 0 until total) {
                failure.takeIfDone()?.let { throw LinkFailure(it) }
                if (!LinkPayload.maySend(i, lastAck.value)) {
                    withTimeoutOrNull(ACK_TIMEOUT_MS) { lastAck.first { LinkPayload.maySend(i, it) } } ?: throw LinkFailure(ERR_STALLED)
                }
                while ((dc?.bufferedAmount() ?: 0L) > BUFFER_HIGH) { failure.takeIfDone()?.let { throw LinkFailure(it) }; delay(20) }
                if (!sendFrame(LinkPayload.chunk(bytes, i))) throw LinkFailure(failure.takeIfDone() ?: ERR_LOST)
                val pct = (i + 1) * 100 / total
                if (pct != lastShown) { lastShown = pct; onPhase(Phase.Sending(pct)) }
            }
            if (!sendFrame(LinkPayload.done())) throw LinkFailure(ERR_LOST)
            onPhase(Phase.Finishing)
            val ok = withTimeoutOrNull(RESULT_TIMEOUT_MS) {
                kotlinx.coroutines.selects.select<Boolean?> {
                    result.onAwait { it }
                    failure.onAwait { null }
                }
            }
            when (ok) {
                true -> { finished = true }
                false -> throw LinkFailure(ERR_REFUSED)
                null -> throw LinkFailure(failure.takeIfDone() ?: ERR_STALLED)
            }
            poller.cancel(); sender.cancel()
        }

        private fun CompletableDeferred<String>.takeIfDone(): String? = failMsg

        // ── Signaling ───────────────────────────────────────────────────────

        private var posts = 0

        private suspend fun sendLoop() {
            for (m in outbox) {
                val essential = m.optString("t") != "ice"
                if (!essential && posts >= MAX_POSTS) continue         // enough candidates already; stay under the server's cap
                posts++
                val err = sig.post(LinkBox.seal(code.key, code.sid, LinkBox.PHONE, m))
                if (err != null && essential && !channelOpen.isCompleted) fail(err)
            }
        }

        private suspend fun pollLoop() {
            var after = 0L
            var misses = 0
            while (currentCoroutineContextActive()) {
                when (val r = sig.poll(after)) {
                    is Signaling.Polled.Messages -> {
                        misses = 0
                        for ((n, box) in r.messages) {
                            if (n > after) after = n
                            val m = LinkBox.open(code.key, code.sid, LinkBox.WEB, box) ?: continue   // not from the computer with this code
                            handleSignal(m)
                        }
                    }
                    // Once the data channel is open only the channel decides how it ends: the computer deletes the session
                    // as soon as it has the data, which can reach this poll before its "ok" reaches the channel.
                    is Signaling.Polled.Gone -> { if (!finished && !channelOpen.isCompleted) fail(r.message); return }
                    Signaling.Polled.Offline -> { if (++misses >= 4) { if (!channelOpen.isCompleted) fail(ERR_OFFLINE); return }; delay(1500L * misses) }
                }
            }
        }

        private suspend fun currentCoroutineContextActive(): Boolean = kotlinx.coroutines.currentCoroutineContext().isActive && !closed

        private fun handleSignal(m: JSONObject) {
            val p = pc ?: return
            when (m.optString("t")) {
                "answer" -> {
                    if (answered.isCompleted) return
                    val sdp = m.optString("sdp").takeIf { it.isNotBlank() } ?: return
                    p.setRemoteDescription(object : SdpObserver {
                        override fun onCreateSuccess(d: SessionDescription?) {}
                        override fun onCreateFailure(e: String?) {}
                        override fun onSetSuccess() {
                            answered.complete(Unit)
                            synchronized(remotePending) { remoteSet = true; remotePending.forEach { p.addIceCandidate(it) }; remotePending.clear() }
                        }
                        override fun onSetFailure(e: String?) { fail(ERR_DIRECT) }
                    }, SessionDescription(SessionDescription.Type.ANSWER, sdp))
                }
                "ice" -> {
                    val cand = m.optString("candidate").takeIf { it.isNotBlank() } ?: return      // "" marks the end of the computer's list
                    val c = IceCandidate(m.optString("sdpMid", "0"), m.optInt("sdpMLineIndex", 0), cand)
                    synchronized(remotePending) { if (remoteSet) p.addIceCandidate(c) else remotePending += c }
                }
                "bye" -> if (!finished && !channelOpen.isCompleted) fail(ERR_ENDED)
            }
        }

        /** Best effort, never throws: tells the computer the phone stopped. */
        suspend fun sayBye(reason: String) {
            if (finished) return
            withTimeoutOrNull(5_000) { sig.post(LinkBox.seal(code.key, code.sid, LinkBox.PHONE, JSONObject().put("t", "bye").put("reason", reason))) }
        }

        // ── WebRTC ──────────────────────────────────────────────────────────

        private fun openPeer(ice: List<PeerConnection.IceServer>) {
            // LiveKit initializes libwebrtc with its own settings when a Live Room opens; never initialize over it.
            if (ContextUtils.getApplicationContext() == null) {
                PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(app).createInitializationOptions())
            }
            val f = PeerConnectionFactory.builder().createPeerConnectionFactory()
            factory = f
            val config = PeerConnection.RTCConfiguration(ice).apply {
                sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
                continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_ONCE
            }
            val p = f.createPeerConnection(config, object : PeerConnection.Observer {
                override fun onSignalingChange(s: PeerConnection.SignalingState?) {}
                override fun onIceConnectionChange(s: PeerConnection.IceConnectionState?) {
                    if (s == PeerConnection.IceConnectionState.FAILED && !finished) fail(ERR_DIRECT)
                }
                override fun onConnectionChange(s: PeerConnection.PeerConnectionState?) {
                    if (finished || closed) return
                    when (s) {
                        PeerConnection.PeerConnectionState.FAILED -> fail(if (channelOpen.isCompleted) ERR_LOST else ERR_DIRECT)
                        PeerConnection.PeerConnectionState.CLOSED -> fail(ERR_LOST)
                        else -> {}
                    }
                }
                override fun onIceConnectionReceivingChange(b: Boolean) {}
                override fun onIceGatheringChange(s: PeerConnection.IceGatheringState?) {}
                override fun onIceCandidate(c: IceCandidate?) {
                    c ?: return
                    val m = JSONObject().put("t", "ice").put("candidate", c.sdp).put("sdpMid", c.sdpMid ?: "0").put("sdpMLineIndex", c.sdpMLineIndex)
                    synchronized(candidateLock) { if (offerQueued) outbox.trySend(m) else earlyCandidates += m }
                }
                override fun onIceCandidatesRemoved(c: Array<out IceCandidate>?) {}
                override fun onAddStream(s: MediaStream?) {}
                override fun onRemoveStream(s: MediaStream?) {}
                override fun onDataChannel(d: DataChannel?) {}     // the phone makes the only channel
                override fun onRenegotiationNeeded() {}
            }) ?: throw LinkFailure(ERR_GENERIC)
            pc = p
            val d = p.createDataChannel(LinkPayload.LABEL, DataChannel.Init().apply { ordered = true }) ?: throw LinkFailure(ERR_GENERIC)
            dc = d
            d.registerObserver(object : DataChannel.Observer {
                override fun onBufferedAmountChange(previous: Long) {}
                override fun onStateChange() {
                    when (d.state()) {
                        DataChannel.State.OPEN -> channelOpen.complete(Unit)
                        DataChannel.State.CLOSED, DataChannel.State.CLOSING -> if (!finished && !closed) fail(ERR_LOST)
                        else -> {}
                    }
                }
                override fun onMessage(buffer: DataChannel.Buffer) {
                    if (buffer.binary) return
                    val bytes = ByteArray(buffer.data.remaining()).also { buffer.data.get(it) }
                    if (bytes.size > LinkPayload.MAX_FRAME) return
                    val m = runCatching { JSONObject(String(bytes, Charsets.UTF_8)) }.getOrNull() ?: return
                    when (m.optString("t")) {
                        "ack" -> { val i = m.optInt("i", -1); if (i > lastAck.value) lastAck.value = i }
                        "ok" -> result.complete(true)
                        "fail" -> result.complete(false)
                    }
                }
            })
        }

        private suspend fun createOffer(): SessionDescription {
            val p = pc ?: throw LinkFailure(ERR_GENERIC)
            val offer = suspendCancellableCoroutine<SessionDescription> { cont ->
                p.createOffer(object : SdpObserver {
                    override fun onCreateSuccess(d: SessionDescription) { if (cont.isActive) cont.resume(d) }
                    override fun onCreateFailure(e: String?) { if (cont.isActive) cont.resumeWithException(LinkFailure(ERR_GENERIC)) }
                    override fun onSetSuccess() {}
                    override fun onSetFailure(e: String?) {}
                }, MediaConstraints())
            }
            suspendCancellableCoroutine<Unit> { cont ->
                p.setLocalDescription(object : SdpObserver {
                    override fun onCreateSuccess(d: SessionDescription?) {}
                    override fun onCreateFailure(e: String?) {}
                    override fun onSetSuccess() { if (cont.isActive) cont.resume(Unit) }
                    override fun onSetFailure(e: String?) { if (cont.isActive) cont.resumeWithException(LinkFailure(ERR_GENERIC)) }
                }, offer)
            }
            return offer
        }

        private fun sendFrame(m: JSONObject): Boolean {
            val d = dc ?: return false
            if (d.state() != DataChannel.State.OPEN) return false
            val bytes = m.toString().toByteArray(Charsets.UTF_8)
            check(bytes.size <= LinkPayload.MAX_FRAME)
            return d.send(DataChannel.Buffer(ByteBuffer.wrap(bytes), false))
        }

        fun close() {
            if (closed) return
            closed = true
            outbox.close()
            runCatching { dc?.unregisterObserver(); dc?.close() }
            runCatching { pc?.close() }
            runCatching { dc?.dispose() }
            runCatching { pc?.dispose() }
            runCatching { factory?.dispose() }
            dc = null; pc = null; factory = null
        }
    }

    private fun deviceName(): String {
        val maker = Build.MANUFACTURER.orEmpty().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty()
        return (if (model.startsWith(maker, ignoreCase = true) || maker.isBlank()) model else "$maker $model").take(60).ifBlank { "Android phone" }
    }

    // ── The server's relay ──────────────────────────────────────────────────

    private class Signaling(private val code: LinkCode) {
        sealed interface Polled {
            data class Messages(val messages: List<Pair<Long, String>>) : Polled
            data class Gone(val message: String) : Polled
            data object Offline : Polled
        }

        private class Reply(val code: Int, val body: String)

        /** Short-lived TURN credentials if the server offers them; our own STUN server otherwise (404 included). */
        suspend fun iceServers(): List<PeerConnection.IceServer> {
            val fallback = STUN.map { PeerConnection.IceServer.builder(it).createIceServer() }
            val r = runCatching { call("GET", "ice", null, readTimeoutMs = 5_000) }.getOrNull() ?: return fallback
            if (r.code != 200) return fallback
            return runCatching { parseIceServers(JSONObject(r.body).optJSONArray("iceServers")) }.getOrNull()?.takeIf { it.isNotEmpty() } ?: fallback
        }

        /** Null when the server took it, otherwise what to tell the person. */
        suspend fun post(box: String): String? {
            val body = JSONObject().put("from", LinkBox.PHONE).put("box", box).toString()
            val r = try { call("POST", "signal/${code.sid}", body) } catch (e: CancellationException) { throw e } catch (_: Exception) { return ERR_OFFLINE }
            return if (r.code in 200..299) null else problem(r)
        }

        suspend fun poll(after: Long): Polled {
            val r = try { call("GET", "signal/${code.sid}?as=phone&after=$after", null, readTimeoutMs = 35_000) }
                catch (e: CancellationException) { throw e } catch (_: Exception) { return Polled.Offline }
            if (r.code !in 200..299) return if (r.code >= 500 || r.code == 408) Polled.Offline else Polled.Gone(problem(r))
            val list = runCatching {
                val a = JSONObject(r.body).optJSONArray("messages") ?: JSONArray()
                (0 until a.length()).mapNotNull { i -> a.optJSONObject(i)?.let { o -> o.optLong("n") to o.optString("box") }?.takeIf { it.second.isNotEmpty() } }
            }.getOrElse { emptyList() }
            return Polled.Messages(list)
        }

        private fun problem(r: Reply): String = when (r.code) {
            401, 403 -> runCatching { JSONObject(r.body).optString("error") }.getOrNull()
                ?.takeIf { it.isNotBlank() && it.length <= 160 && r.code == 403 } ?: ERR_OTHER_ACCOUNT
            404, 410 -> ERR_EXPIRED
            413, 429 -> ERR_BUSY
            else -> ERR_GENERIC
        }

        /**
         * Subpoena-free (1.4.392): the phone proves it scanned the QR code with a token made from the link key
         * (X-HS-Link-Token, server sync.ts v2), with no sign-in, so the relay never learns an account. A page opened by
         * an older website (a signed-in session) refuses the token; then, only for that, the account's sign-in is used.
         */
        private suspend fun call(method: String, path: String, body: String?, readTimeoutMs: Int = 20_000): Reply = withContext(Dispatchers.IO) {
            val r = once(method, path, body, "X-HS-Link-Token" to LinkCode.phoneToken(code.key), readTimeoutMs)
            if (r.code != 403 && r.code != 401) return@withContext r
            var last: Reply = r
            for (attempt in 0..1) {
                val user = com.holysteps.app.data.FirebaseGate.currentUser()
                if (user == null || user.isAnonymous) return@withContext last
                val token = try { user.getIdToken(attempt == 1).await()?.token } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
                    ?: return@withContext last
                last = once(method, path, body, "Authorization" to "Bearer $token", readTimeoutMs)
                if (last.code != 401) return@withContext last
            }
            last
        }

        private fun once(method: String, path: String, body: String?, auth: Pair<String, String>, readTimeoutMs: Int): Reply {
            val u = URL(API + path)
            require(u.protocol == "https" && u.host == HOST) { "blocked host" }
            val c = u.openConnection() as HttpURLConnection
            try {
                c.requestMethod = method
                c.instanceFollowRedirects = false
                c.useCaches = false
                c.connectTimeout = 15_000
                c.readTimeout = readTimeoutMs
                c.setRequestProperty(auth.first, auth.second)
                c.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                }
                val code = c.responseCode
                val stream = if (code in 200..299) c.inputStream else c.errorStream
                return Reply(code, stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(256 * 1024) } ?: "")
            } finally { c.disconnect() }
        }
    }

    /** `{ iceServers: [{ urls: "turn:…" | ["…"], username?, credential? }] }` → libwebrtc's servers (stun/turn/turns only). */
    internal fun parseIceServers(a: JSONArray?): List<PeerConnection.IceServer> {
        a ?: return emptyList()
        val out = ArrayList<PeerConnection.IceServer>()
        for (i in 0 until minOf(a.length(), 8)) {
            val o = a.optJSONObject(i) ?: continue
            val urls = (o.optJSONArray("urls")?.let { arr -> (0 until arr.length()).map { arr.optString(it) } } ?: listOf(o.optString("urls")))
                .filter { u -> u.startsWith("stun:") || u.startsWith("turn:") || u.startsWith("turns:") }
            if (urls.isEmpty()) continue
            val b = PeerConnection.IceServer.builder(urls)
            o.optString("username").takeIf { it.isNotEmpty() }?.let { b.setUsername(it) }
            o.optString("credential").takeIf { it.isNotEmpty() }?.let { b.setPassword(it) }
            out += b.createIceServer()
        }
        return out
    }
}
