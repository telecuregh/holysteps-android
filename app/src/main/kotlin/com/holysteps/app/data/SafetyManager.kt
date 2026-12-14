package com.holysteps.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/** What the circle screens show: the circle, who is in it, who is sharing a walk right now, and recent alerts. */
data class SafetyUi(
    val loaded: Boolean = false,
    val circle: SafetyCircleInfo? = null,
    val members: List<SafetyMember> = emptyList(),
    val walks: Map<String, SafetyWalk> = emptyMap(),
    val alerts: List<SafetyAlert> = emptyList(),
    /** Why the circle couldn't be loaded ("offline", "denied" or "error"); empty when it loaded. */
    val error: String = ""
)

/** One answer from the circle listener: the circle (null = not in one), or why it couldn't be read. */
private data class CircleSnap(val info: SafetyCircleInfo?, val error: String = "")

private fun listenerError(e: Exception): String = when ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code) {
    com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> "denied"
    com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE -> "offline"
    else -> "error"
}

sealed class SosOutcome {
    data class Sent(val members: Int, val reachable: Int) : SosOutcome()
    /** No connection right now: it is queued and goes out as soon as the phone is online. */
    object Queued : SosOutcome()
    object NoCircle : SosOutcome()
    data class Failed(val message: String) : SosOutcome()
}

sealed class SosFlow {
    object Idle : SosFlow()
    data class Countdown(val secLeft: Int) : SosFlow()
    object Sending : SosFlow()
    data class Done(val outcome: SosOutcome, val lat: Double?, val lng: Double?) : SosFlow()
}

/**
 * Runs Walk Safety for the whole process, so it keeps working with no screen open: it publishes the live walk while it
 * is being shared, runs the safe-walk timer, raises an SOS, and keeps the push address current.
 *
 * Who is in a circle is changed only by the HolySteps server (see safety.ts); this talks to it for that, and writes to
 * Firestore only the person's own live-walk document, sealed card and push address (see the safety rules).
 *
 * Subpoena-free (1.4.392, CONTRACT.md 2.6): the circle has a key made on the phone that started it, shared in the
 * invite (CODE-SECRET, or the link's #k=). Names, the live walk (place, speed, distance) and an SOS's location are sealed
 * with it, so the server only relays ciphertext and "wake up" pushes; it never learns a name or where anyone is.
 */
object SafetyManager {
    private const val TAG = "SafetyManager"
    private const val API = "https://holysteps.org/holysteps/api/safety"
    private const val HOST = "holysteps.org"
    private const val PREFS = "holysteps_safety"
    private const val OUTBOX_KEY = "outbox"
    private const val OUTBOX_WORK = "safety_outbox"
    private const val OUTBOX_MAX = 40

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    @Volatile private var appContext: Context? = null
    private val db get() = FirebaseFirestore.getInstance()

    private val _local = MutableStateFlow(SafetyLocal())
    val local: StateFlow<SafetyLocal> = _local.asStateFlow()
    private val _sos = MutableStateFlow<SosFlow>(SosFlow.Idle)
    val sos: StateFlow<SosFlow> = _sos.asStateFlow()

    @Volatile private var lastPublished: SafetyLogic.PublishedFix? = null
    private var checkInJob: Job? = null
    private var sosJob: Job? = null

    fun uid(): String? = runCatching { FirebaseAuth.getInstance().currentUser?.uid }.getOrNull()

    // ── The circle key (sealed walks, names and SOS) ─────────────────────────

    private fun keyId(cid: String) = "safety_$cid"
    /** The newest key epoch this phone holds for [cid], or null. */
    private fun myKid(cid: String): Int? { val a = appContext ?: return null; return (MAX_KID downTo 0).firstOrNull { SealedKeys.secret(a, keyId(cid), it) != null } }
    private const val MAX_KID = 200
    private fun keyFor(cid: String, kid: Int): ByteArray? = appContext?.let { a -> SealedKeys.secret(a, keyId(cid), kid)?.let { SealedCrypto.safetyKey(it, cid, kid) } }
    private fun sealedExp(ms: Long) = com.google.firebase.Timestamp(java.util.Date(ms))
    private fun nowMs() = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    /** What to share: the server's code with this phone's circle key after it. */
    fun shareableInvite(code: String): String {
        val cid = _local.value.circleId
        val kid = myKid(cid) ?: return code
        val secret = appContext?.let { SealedKeys.secret(it, keyId(cid), kid) } ?: return code
        return "${code.uppercase()}-$secret" + (if (kid > 0) "-$kid" else "")
    }

    /** This member's sealed card (name) and public key, so others can read the name and hand over a new key. */
    private suspend fun writeMyCard(cid: String) {
        val app = appContext ?: return
        val me = uid() ?: return
        val kp = SealedKeys.myKeyPair(app)
        val kid = myKid(cid)
        val path = "safetyCircles/$cid/cards/$me"
        val fields = mutableMapOf<String, Any>("v" to 2, "pub" to kp.pub, "at" to nowMs(), "exp" to sealedExp(nowMs() + 399L * 86_400_000L))
        val k = kid?.let { keyFor(cid, it) }
        if (kid != null && k != null) { fields["kid"] = kid; fields["box"] = SealedCrypto.seal(k, JSONObject().put("name", _local.value.myName.trim().take(80)), path) }
        runCatching { db.collection("safetyCircles").document(cid).collection("cards").document(me).set(fields).await() }
    }

    /**
     * Keys: picks up a key wrapped for this phone; the owner makes the circle's first key for a circle that has none
     * (made before 1.4.392); and the circle's owner (or anyone, once the owner has left) wraps it for members whose card
     * has no sealed part yet. Only that steward may write keyring entries (firestore.rules).
     */
    private suspend fun syncKeys(cid: String, ownerUid: String) {
        val app = appContext ?: return
        val me = uid() ?: return
        val kp = SealedKeys.myKeyPair(app)
        val circle = db.collection("safetyCircles").document(cid)
        runCatching {
            for (d in circle.collection("keyring").whereEqualTo("to", me).get().await().documents) {
                val kid = (d.getLong("kid") ?: continue).toInt()
                SealedCrypto.unwrap(kp.priv, d.getString("epk").orEmpty(), d.getString("box").orEmpty(), cid, kid, me, "safetyCircles/$cid/keyring/${d.id}")
                    ?.let { SealedKeys.put(app, keyId(cid), kid, it); runCatching { d.reference.delete().await() } }
            }
        }
        // The owner with no key (a circle from before 1.4.392, or a reinstall without the HolySteps backup) makes one at a
        // NEW key number, above every number on the members' cards: reusing one they already hold would fork the key
        // (REVIEW-2 M4), and the wrap below goes to every member because their cards are all on older numbers.
        if (myKid(cid) == null && me == ownerUid) {
            val seen = runCatching { circle.collection("cards").get().await().documents.mapNotNull { it.getLong("kid")?.toInt() } }.getOrNull()
            // Can't read the cards right now: no key yet (the readable bridge keeps the SOS and walk visible meanwhile).
            if (seen != null) SealedKeys.put(app, keyId(cid), SafetyLogic.freshKid(seen), PairCrypto.newSecret())
        }
        writeMyCard(cid)
        val kid = myKid(cid) ?: run { refreshBridge(cid); return }
        val secret = SealedKeys.secret(app, keyId(cid), kid) ?: return
        runCatching {
            val members = (circle.get().await().get("memberUids") as? List<*>)?.map { it.toString() }.orEmpty()
            if (!com.holysteps.app.firebase.SealedGroups.stewardRule(me, members, ownerUid, emptyList())) return@runCatching
            for (c in circle.collection("cards").get().await().documents) {
                val u = c.id
                if (u == me || u !in members) continue
                val pub = c.getString("pub").orEmpty()
                if (pub.length != 88 || ((c.getLong("kid") ?: -1L).toInt() >= kid && c.getString("box") != null)) continue
                val id = "${kid}_$u"
                val ref = circle.collection("keyring").document(id)
                if (runCatching { ref.get().await().exists() }.getOrDefault(true)) continue
                val w = SealedCrypto.wrap(secret, pub, cid, kid, u, "safetyCircles/$cid/keyring/$id") ?: continue
                ref.set(mapOf("v" to 2, "kid" to kid, "to" to u, "epk" to w.first, "box" to w.second, "at" to nowMs(), "exp" to sealedExp(nowMs() + 29L * 86_400_000L))).await()
            }
        }
        refreshBridge(cid)
    }

    /** After the owner removes someone: a new key, wrapped to everyone still in the circle. */
    private suspend fun rotateKey(cid: String) {
        val app = appContext ?: return
        val me = uid() ?: return
        val seen = runCatching { db.collection("safetyCircles").document(cid).collection("cards").get().await().documents.mapNotNull { it.getLong("kid")?.toInt() } }.getOrDefault(emptyList())
        val kid = SafetyLogic.freshKid(seen + listOfNotNull(myKid(cid)))
        val secret = PairCrypto.newSecret()
        SealedKeys.put(app, keyId(cid), kid, secret)
        if (me.isEmpty()) return
        // syncKeys wraps the new key for every member whose card is on an older one.
        syncKeys(cid, _local.value.ownerUid)
    }

    // ── Readable bridge for older apps (SafetyBridge, REVIEW-2 M3) ──────────

    private val _bridge = MutableStateFlow(false)
    /** True while an SOS or walk also goes out readable (no key here, or someone in the circle can't open it). */
    val legacyBridge: StateFlow<Boolean> = _bridge.asStateFlow()
    @Volatile private var bridgeCheckedAt = 0L
    @Volatile private var bridgeTriedAt = 0L

    /** Looks again at who in the circle can open the sealed copy. Unknown (offline) keeps the last answer. */
    private suspend fun refreshBridge(cid: String): Boolean {
        val me = uid() ?: return _bridge.value
        if (cid.isBlank()) { _bridge.value = false; return false }
        val circle = db.collection("safetyCircles").document(cid)
        val r = withTimeoutOrNull(4_000) {
            runCatching {
                val members = (circle.get().await().get("memberUids") as? List<*>)?.map { it.toString() }.orEmpty()
                val cards = circle.collection("cards").get().await().documents.associate { d ->
                    d.id to SafetyBridge.Card(d.getLong("kid")?.toInt(), !d.getString("box").isNullOrEmpty())
                }
                SafetyBridge.needed(me, myKid(cid), members, cards)
            }.getOrNull()
        }
        // Never heard back and never known: assume someone may need the readable copy (safety first).
        val v = r ?: if (bridgeCheckedAt == 0L) true else _bridge.value
        if (r != null) bridgeCheckedAt = System.currentTimeMillis()
        _bridge.value = v
        return v
    }

    // ── Start-up ─────────────────────────────────────────────────────────────

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appContext = app
        if (!started.compareAndSet(false, true)) return
        SafetyNotifier.createChannels(app)
        _local.value = load(app)
        runCatching {
            FirebaseAuth.getInstance().addAuthStateListener { a ->
                if (a.currentUser != null) scope.launch { refreshMembership() }
            }
        }
        scope.launch { resumeAfterRestart(app) }
    }

    /**
     * Sharing is tied to a walk being recorded. If the app was killed mid-walk, the sharing it left behind is stale:
     * the walk document stays (so the circle sees "last seen"), and a timer set on the server still fires. The person
     * is asked whether they're OK instead of the circle being told they finished.
     */
    fun onWalkInterrupted() { appContext?.let { resumeAfterRestart(it) } }

    private fun resumeAfterRestart(app: Context) {
        val l = _local.value
        if (!l.sharing || WalkLive.isRecording) return
        val now = System.currentTimeMillis()
        if (l.shareUntil in 1..now) {
            // It expired long ago. Tidy up quietly.
            update { it.copy(sharing = false, dueAt = 0, checkInPrompt = false) }
            deleteWalkDoc()
            send("due")
            return
        }
        update { it.copy(sharing = false, checkInPrompt = true, promptKind = "STOPPED") }
        SafetyNotifier.showCheckIn(app, stopped = true)
    }

    // ── The server ───────────────────────────────────────────────────────────

    private fun parseFields(text: String): Map<String, Any?> = try {
        val j = JSONObject(text)
        j.keys().asSequence().associateWith { k -> j.opt(k)?.takeIf { it != JSONObject.NULL } }
    } catch (_: Exception) { emptyMap() }

    suspend fun call(body: JSONObject): SafetyResult = withContext(Dispatchers.IO) {
        for (attempt in 0..1) {
            val token = try { FirebaseAuth.getInstance().currentUser?.getIdToken(attempt == 1)?.await()?.token } catch (_: Exception) { null }
                ?: return@withContext SafetyResult.Offline
            val (code, text) = try { post(body.toString(), token) } catch (e: CancellationException) { throw e } catch (_: Exception) { return@withContext SafetyResult.Offline }
            when {
                code in 200..299 -> return@withContext SafetyResult.Ok(parseFields(text))
                code == 401 && attempt == 0 -> continue            // stale sign-in token: refresh once
                code >= 500 -> return@withContext SafetyResult.Offline
                else -> {
                    val f = parseFields(text)
                    return@withContext SafetyResult.Rejected(code, f["code"]?.toString() ?: "", f["error"]?.toString() ?: "Something went wrong. Try again.")
                }
            }
        }
        SafetyResult.Offline
    }

    private fun post(body: String, idToken: String): Pair<Int, String> {
        val u = URL(API)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.instanceFollowRedirects = false
            c.connectTimeout = 12_000
            c.readTimeout = 20_000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            c.setRequestProperty("Authorization", "Bearer $idToken")
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            return code to (stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(16 * 1024) } ?: "")
        } finally { c.disconnect() }
    }

    private fun req(action: String) = JSONObject().put("action", action)

    // ── Circle ───────────────────────────────────────────────────────────────

    /** Looks up this person's circle (the server is the source of truth) and updates what the phone remembers. */
    suspend fun refreshMembership() {
        val me = uid() ?: return
        try {
            val snap = db.collection("safetyCircles").whereArrayContains("memberUids", me).limit(1).get().await()
            val d = snap.documents.firstOrNull()
            if (d == null) {
                if (_local.value.circleId.isNotBlank()) leftCircleLocally()
            } else {
                val id = d.id
                val owner = d.getString("ownerUid") ?: ""
                if (_local.value.circleId != id || _local.value.ownerUid != owner) update { it.copy(circleId = id, ownerUid = owner) }
                registerPushToken()
                syncKeys(id, owner)
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "refreshMembership", e) }
    }

    private fun joinedCircleLocally(id: String, owner: String) {
        update { it.copy(circleId = id, ownerUid = owner) }
        scope.launch { registerPushToken() }
    }

    private fun leftCircleLocally() {
        stopSharingLocal()
        update { it.copy(circleId = "", ownerUid = "", sosActive = false, sosAt = 0, checkInPrompt = false, shareNext = false) }
        unregisterPush()
    }

    /** Since 1.4.392 the name never goes to the server: it is in this member's sealed card. */
    private fun withName(body: JSONObject): JSONObject = body

    suspend fun createCircle(): SafetyResult {
        val r = call(withName(req("create")))
        if (r is SafetyResult.Ok) {
            val id = r.fields["circleId"]?.toString() ?: return r
            // The circle's key is made here, on the phone that started it.
            appContext?.let { SealedKeys.put(it, keyId(id), 0, PairCrypto.newSecret()) }
            joinedCircleLocally(id, uid() ?: "")
            writeMyCard(id)
        }
        return r
    }

    /** A one-time code from the server; "code" in the answer comes back as CODE-SECRET, ready to share. */
    suspend fun invite(): SafetyResult {
        val r = call(req("invite"))
        if (r is SafetyResult.Ok) {
            val code = r.fields["code"]?.toString() ?: return r
            return SafetyResult.Ok(r.fields + ("code" to shareableInvite(code)))
        }
        return r
    }

    /** [secret]: the circle key from the invite (null with an old invite: the key then comes from a member's phone). */
    suspend fun join(code: String, secret: String? = null, kid: Int = 0): SafetyResult {
        val r = call(withName(req("join").put("code", code)))
        if (r is SafetyResult.Ok) {
            val id = r.fields["circleId"]?.toString() ?: return r
            if (secret != null) appContext?.let { SealedKeys.put(it, keyId(id), kid, secret) }
            joinedCircleLocally(id, "")
            refreshMembership()
        }
        return r
    }

    suspend fun leave(): SafetyResult {
        if (_local.value.sharing) stopSharing(tellCircle = false)
        val r = call(req("leave"))
        if (r is SafetyResult.Ok) leftCircleLocally()
        return r
    }

    suspend fun remove(uid: String): SafetyResult {
        val r = call(req("remove").put("uid", uid))
        if (r is SafetyResult.Ok) _local.value.circleId.takeIf { it.isNotBlank() }?.let { runCatching { rotateKey(it) } }
        return r
    }

    // ── Live walk ────────────────────────────────────────────────────────────

    private fun walksRef(circleId: String, uid: String) = db.collection("safetyCircles").document(circleId).collection("walks").document(uid)

    private fun deleteWalkDoc() {
        val me = uid() ?: return
        val id = _local.value.circleId.ifBlank { return }
        runCatching { walksRef(id, me).delete() }
        lastPublished = null
    }

    /** The name the circle sees. A change is passed on to the circle (alerts use the name the server holds). */
    fun setMyName(name: String) {
        val n = name.trim().take(80)
        if (n.isBlank() || n == _local.value.myName) return
        val had = _local.value.myName.isNotBlank()
        update { it.copy(myName = n) }
        // The new name goes in this member's sealed card; the server never holds it.
        if (had && _local.value.inCircle) scope.launch { writeMyCard(_local.value.circleId) }
    }

    /** Starts sharing the walk that is being recorded. [dueMinutes] > 0 also starts the safe-walk timer. */
    fun startSharing(hours: Int, dueMinutes: Int, tellCircle: Boolean = _local.value.tellOnStart) {
        val l = _local.value
        // Teen Mode (Phase 1): no location leaves the phone (the server refuses it too, 403 teen_restricted).
        if (TeenMode.isTeen) return
        if (!l.inCircle || l.sharing) return
        val now = System.currentTimeMillis()
        val due = if (dueMinutes > 0) now + dueMinutes * 60_000L else 0L
        update { it.copy(sharing = true, shareStartedAt = now, shareUntil = now + SafetyLogic.clampShareHours(hours) * 3_600_000L, dueAt = due, checkInPrompt = false) }
        lastPublished = null
        scope.launch { refreshBridge(l.circleId); publishFromWalk(force = true) }
        publishFromWalk(force = true)
        if (due > 0) { send("due"); scheduleCheckIn() }
        if (tellCircle) send("alert", kind = "START")
    }

    /** Stops sharing. [tellCircle] sends "finished their walk"; it is not sent when the person is leaving or an SOS is active. */
    /**
     * Stops sharing. [announce] tells the circle "finished" even if sharing had already stopped (the app was killed mid-walk
     * and the person has now said they're fine). [checkin] means the person answered a check-in themselves.
     */
    fun stopSharing(tellCircle: Boolean, announce: Boolean = false, checkin: Boolean = false) {
        val was = _local.value
        if (!was.sharing && !was.checkInPrompt && was.dueAt == 0L) return
        stopSharingLocal()
        deleteWalkDoc()
        if (was.dueAt > 0 || checkin) send("due", checkin = checkin)
        if (tellCircle && (was.sharing || announce) && !was.sosActive) send("alert", kind = "ARRIVED", checkin = checkin)
        SafetyNotifier.cancelCheckIn(appContext ?: return)
    }

    private fun stopSharingLocal() {
        checkInJob?.cancel()
        update { it.copy(sharing = false, shareStartedAt = 0, shareUntil = 0, dueAt = 0, checkInPrompt = false) }
    }

    /** The walk service calls this for every GPS fix. It only publishes while sharing, and never more often than the rhythm allows. */
    fun onFix(lat: Double, lng: Double, accuracyM: Float, speedMps: Float?) {
        val l = _local.value
        if (!l.sharing || !l.inCircle) return
        val now = System.currentTimeMillis()
        if (l.shareUntil in 1..now) { stopSharing(tellCircle = true); return }
        if (!SafetyLogic.validCoords(lat, lng) || !SafetyLogic.shouldPublish(lastPublished, lat, lng, now)) return
        publish(lat, lng, accuracyM.toDouble(), (speedMps ?: 0f).toDouble(), now, force = false)
    }

    /** The walk ended (finished, discarded, or the service went away). */
    fun onWalkEnded() {
        if (_local.value.sharing) stopSharing(tellCircle = true)
    }

    private fun publishFromWalk(force: Boolean) {
        val w = WalkLive.live.value
        val p = w.last ?: return
        publish(p.lat, p.lon, (w.accuracyM ?: 20f).toDouble(), ((w.speedKmh ?: 0.0) / 3.6), System.currentTimeMillis(), force)
    }

    private fun publish(lat: Double, lng: Double, accuracyM: Double, speedMps: Double, now: Long, force: Boolean) {
        val me = uid() ?: return
        val l = _local.value
        if (!l.inCircle || !SafetyLogic.validCoords(lat, lng)) return
        lastPublished = SafetyLogic.PublishedFix(lat, lng, now)
        val w = WalkLive.live.value
        // Times on the server's clock (QA2): the rules refuse an `updatedAt` more than 5 minutes ahead of theirs, and the
        // circle reads "live" and "due back in" against server-anchored time.
        val skew = SafetyLogic.serverSkewMs()
        val until = SafetyLogic.toServerTime(l.shareUntil, skew)
        val plain = SafetyLogic.walkDoc(
            l.myName, "WALK", lat, lng, accuracyM, speedMps, w.distanceM,
            SafetyLogic.toServerTime(l.shareStartedAt.takeIf { it > 0 } ?: now, skew), SafetyLogic.toServerTime(now, skew), until,
            SafetyLogic.toServerTime(l.dueAt, skew), l.sosActive
        )
        // Sealed with the circle key. With no key yet, or someone in the circle who can't open it (an older app), the
        // readable fields go along too, with exp = the share-until time (SafetyBridge): the walk always reaches everyone.
        if (System.currentTimeMillis() - bridgeTriedAt > 5 * 60_000L) { bridgeTriedAt = System.currentTimeMillis(); scope.launch { refreshBridge(l.circleId) } }
        val kid = myKid(l.circleId)
        if (kid == null) { scope.launch { syncKeys(l.circleId, l.ownerUid) }; _bridge.value = true }
        val key = kid?.let { keyFor(l.circleId, it) }
        val sealed = if (kid != null && key != null) SafetyLogic.sealedWalkDoc(plain, key, kid, "safetyCircles/${l.circleId}/walks/$me", nowMs(), until) else null
        val doc = if (sealed == null || _bridge.value) SafetyBridge.bridgedWalkDoc(plain, sealed, nowMs(), until) else sealed
        // No waiting for the server's answer: offline, the write is queued by Firestore and goes out when the phone is back online.
        walksRef(l.circleId, me).set(doc).addOnFailureListener { e ->
            Log.w(TAG, "publish failed", e)
            if ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                scope.launch { refreshMembership() }   // probably removed from the circle
            }
        }
    }

    // ── Safe-walk timer ──────────────────────────────────────────────────────

    private fun scheduleCheckIn() {
        checkInJob?.cancel()
        val due = _local.value.dueAt
        if (due <= 0 || !_local.value.sharing) return
        checkInJob = scope.launch {
            delay((due - System.currentTimeMillis()).coerceAtLeast(0))
            val l = _local.value
            if (l.sharing && l.dueAt == due) {
                update { it.copy(checkInPrompt = true, promptKind = "TIMER") }
                appContext?.let { SafetyNotifier.showCheckIn(it, stopped = false) }
            }
        }
    }

    /** "I'm OK". With [extend] the timer restarts for another stretch; otherwise sharing stops and the circle is told you're done. */
    fun answerCheckIn(extend: Boolean) {
        val l = _local.value
        if (extend && l.sharing) {
            val due = System.currentTimeMillis() + SafetyLogic.EXTEND_MINUTES * 60_000L
            update { it.copy(dueAt = due, checkInPrompt = false) }
            send("due", checkin = true)
            scheduleCheckIn()
            publishFromWalk(force = true)
        } else {
            stopSharing(tellCircle = true, announce = true, checkin = true)
            update { it.copy(checkInPrompt = false) }
        }
        appContext?.let { SafetyNotifier.cancelCheckIn(it) }
    }

    fun changeTimer(minutes: Int) {
        val l = _local.value
        if (!l.sharing) return
        val due = if (minutes > 0) System.currentTimeMillis() + minutes * 60_000L else 0L
        update { it.copy(dueAt = due, checkInPrompt = false) }
        send("due", checkin = true)
        if (due > 0) scheduleCheckIn() else checkInJob?.cancel()
    }

    // ── SOS ──────────────────────────────────────────────────────────────────

    /** Starts the 5-second countdown. Cancel it with [cancelSos]; at zero the SOS is sent. */
    fun beginSos() {
        if (_sos.value !is SosFlow.Idle && _sos.value !is SosFlow.Done) return
        if (!_local.value.inCircle) { _sos.value = SosFlow.Done(SosOutcome.NoCircle, null, null); return }
        sosJob?.cancel()
        sosJob = scope.launch {
            for (s in SAFETY_SOS_COUNTDOWN_SEC downTo 1) { _sos.value = SosFlow.Countdown(s); delay(1000) }
            _sos.value = SosFlow.Sending
            val (outcome, loc) = sendSos()
            _sos.value = SosFlow.Done(outcome, loc?.first, loc?.second)
        }
    }

    fun cancelSos() { sosJob?.cancel(); _sos.value = SosFlow.Idle }

    /** After a failed SOS: send it again straight away (the person already confirmed it once). */
    fun resendSos() {
        if (_sos.value !is SosFlow.Done) return
        sosJob?.cancel()
        sosJob = scope.launch {
            _sos.value = SosFlow.Sending
            val (outcome, loc) = sendSos()
            _sos.value = SosFlow.Done(outcome, loc?.first, loc?.second)
        }
    }
    fun dismissSos() { if (_sos.value is SosFlow.Done) _sos.value = SosFlow.Idle }

    private suspend fun sendSos(): Pair<SosOutcome, Pair<Double, Double>?> {
        val app = appContext
        val loc = if (app != null) bestLocation(app) else null
        val now = System.currentTimeMillis()
        // The server drops the safe-walk timer when an SOS comes in (the circle has been told something more urgent).
        checkInJob?.cancel()
        update { it.copy(sosActive = true, sosAt = now, checkInPrompt = false, dueAt = 0) }
        app?.let { SafetyNotifier.cancelCheckIn(it) }
        // An SOS during a walk that wasn't being shared starts sharing it, so the circle can follow.
        if (WalkLive.isRecording && !_local.value.sharing) startSharing(hours = 2, dueMinutes = 0, tellCircle = false)
        if (_local.value.sharing) publishFromWalk(force = true)
        val id = send("alert", kind = "SOS", lat = loc?.first, lng = loc?.second, kick = false) ?: return SosOutcome.Failed("HolySteps isn't ready yet.") to loc
        drainOrSchedule()
        return when (val r = results.remove(id)) {
            null -> SosOutcome.Queued to loc                   // no connection: it is saved and goes out the moment there is one
            is SafetyResult.Ok -> SosOutcome.Sent((r.fields["members"] as? Number)?.toInt() ?: 0, (r.fields["reachable"] as? Number)?.toInt() ?: 0) to loc
            is SafetyResult.Offline -> SosOutcome.Queued to loc
            is SafetyResult.Rejected -> when (r.code) {
                "no_circle" -> SosOutcome.NoCircle to loc
                else -> SosOutcome.Failed(r.message) to loc
            }
        }
    }

    /** "I'm safe": ends the SOS and tells the circle. */
    fun imSafe() {
        if (!_local.value.sosActive) return
        update { it.copy(sosActive = false, sosAt = 0) }
        if (_local.value.sharing) publishFromWalk(force = true)
        send("alert", kind = "SAFE", checkin = true)
        dismissSos()
    }

    @SuppressLint("MissingPermission")
    private suspend fun bestLocation(ctx: Context): Pair<Double, Double>? {
        WalkLive.live.value.last?.takeIf { WalkLive.isRecording }?.let { return it.lat to it.lon }
        val fine = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        if (!fine && !coarse) return null
        try {
            val client = LocationServices.getFusedLocationProviderClient(ctx)
            val cts = CancellationTokenSource()
            val fresh = try {
                withTimeoutOrNull(6_000) { client.getCurrentLocation(if (fine) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await() }
            } finally { cts.cancel() }
            val l = fresh ?: withTimeoutOrNull(2_000) { client.lastLocation.await() }
            if (l != null && SafetyLogic.validCoords(l.latitude, l.longitude)) return l.latitude to l.longitude
        } catch (e: CancellationException) { throw e } catch (_: Exception) { /* fall through to the phone's own last position */ }
        return try {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            val l = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).mapNotNull { runCatching { lm?.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }
            l?.takeIf { SafetyLogic.validCoords(it.latitude, it.longitude) }?.let { it.latitude to it.longitude }
        } catch (_: Exception) { null }
    }

    // ── Push address ─────────────────────────────────────────────────────────

    /** Push (FCM) is switched on while the person is in a circle (Live Rooms may want it too; see PushRegistry). */
    suspend fun registerPushToken() {
        val app = appContext ?: return
        if (uid() == null || !_local.value.inCircle) return
        PushRegistry.want(app, PushRegistry.SAFETY, true)
    }

    fun onNewToken(ctx: Context, @Suppress("UNUSED_PARAMETER") token: String) {
        init(ctx)
        PushRegistry.onNewToken(ctx)
    }

    private fun unregisterPush() {
        appContext?.let { PushRegistry.want(it, PushRegistry.SAFETY, false) }
    }

    // ── Settings ─────────────────────────────────────────────────────────────

    fun setShareNext(on: Boolean, hours: Int = _local.value.nextHours, dueMin: Int = _local.value.nextDueMin) =
        update { it.copy(shareNext = on, nextHours = SafetyLogic.clampShareHours(hours), nextDueMin = dueMin) }

    fun setTellOnStart(on: Boolean) = update { it.copy(tellOnStart = on) }

    fun setEmergencyNumber(raw: String): Boolean {
        if (raw.isBlank()) {
            // Cleared: no number, so Call opens the phone's dialer empty again.
            appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean("emergencyNumberChosen", false)?.apply()
            update { it.copy(emergencyNumber = "") }
            return true
        }
        val n = SafetyLogic.cleanEmergencyNumber(raw) ?: return false
        appContext?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean("emergencyNumberChosen", true)?.apply()
        update { it.copy(emergencyNumber = n) }
        return true
    }

    /** A walk just started: if the person asked to share the next one, do. */
    fun onWalkStarted() {
        val l = _local.value
        if (l.shareNext && l.inCircle && !l.sharing) startSharing(l.nextHours, l.nextDueMin)
    }

    // ── Outbox: what the circle must hear, in order, even after no signal or a restart ──────────────────

    private val outboxLock = Any()
    private val drainLock = Mutex()
    /** What happened to each call the moment it went out, for the one screen that waits on it (SOS). */
    private val results = ConcurrentHashMap<String, SafetyResult>()
    private val random = SecureRandom()

    private fun newId(): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        return (1..24).map { alphabet[random.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun readOutbox(ctx: Context): List<SafetyOp> =
        SafetyOutbox.decode(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(OUTBOX_KEY, "[]") ?: "[]")

    @SuppressLint("ApplySharedPref")   // on purpose: an SOS must be on disk before anything tries to send it
    private fun writeOutbox(ctx: Context, ops: List<SafetyOp>) {
        val a = SafetyOutbox.encode(ops)
        // commit, not apply: an SOS must be on disk before anything tries to send it.
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(OUTBOX_KEY, a).commit()
    }

    /** Adds a call to the outbox and starts sending. Returns its id (null if the app isn't set up yet). */
    private fun send(action: String, kind: String = "", lat: Double? = null, lng: Double? = null, checkin: Boolean = false, kick: Boolean = true): String? {
        val app = appContext ?: return null
        val now = System.currentTimeMillis()
        val id = newId()
        synchronized(outboxLock) { writeOutbox(app, SafetyOutbox.add(readOutbox(app), SafetyOp(id, action, kind, lat, lng, checkin, now), OUTBOX_MAX)) }
        if (kick) scope.launch { drainOrSchedule() }
        return id
    }

    /** Sends what it can now; whatever is left goes to WorkManager, which tries again when there is a connection. */
    private suspend fun drainOrSchedule() {
        val app = appContext ?: return
        if (!drain()) scheduleDrain(app)
    }

    private fun scheduleDrain(app: Context) {
        val urgent = synchronized(outboxLock) { readOutbox(app).any { it.urgent } }
        val work = OneTimeWorkRequestBuilder<SafetyApiWorker>()
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .apply {
                if (urgent) {
                    setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    setBackoffCriteria(BackoffPolicy.LINEAR, 15, TimeUnit.SECONDS)
                } else setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            }
            .build()
        // An SOS replaces a slower pending run so it goes out as soon as possible; otherwise keep the one already waiting.
        runCatching { WorkManager.getInstance(app).enqueueUniqueWork(OUTBOX_WORK, if (urgent) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, work) }
    }

    /** True when the outbox is empty. One sender at a time, oldest first, urgent calls ahead of the rest. */
    internal suspend fun drain(): Boolean = drainLock.withLock {
        val app = appContext ?: return@withLock false
        while (true) {
            val op = synchronized(outboxLock) { SafetyOutbox.next(readOutbox(app)) } ?: return@withLock true
            val r = sendOp(op)
            synchronized(outboxLock) { writeOutbox(app, SafetyOutbox.afterSend(readOutbox(app), op.id, delivered = r !is SafetyResult.Offline)) }
            if (r !is SafetyResult.Offline) {
                results[op.id] = r
                if (results.size > 50) results.keys.filter { it != op.id }.take(results.size - 50).forEach { results.remove(it) }
            } else return@withLock false
        }
        @Suppress("UNREACHABLE_CODE") false
    }

    private suspend fun sendOp(op: SafetyOp): SafetyResult {
        if (SafetyOutbox.expired(op, System.currentTimeMillis())) return SafetyResult.Ok()     // too old to be useful now
        val body = req(op.action)
        when (op.action) {
            "alert" -> {
                body.put("kind", op.kind).put("rid", op.id)
                // Who and where go sealed with the circle key; the server relays the box and pushes "open the app".
                val cid = _local.value.circleId
                val kid = myKid(cid)
                val key = kid?.let { keyFor(cid, it) }
                val sealed = cid.isNotBlank() && kid != null && key != null
                if (sealed) {
                    body.put("circleId", cid).put("kid", kid)
                    body.put("box", SafetyLogic.sealedAlertBox(key!!, "safetyCircles/$cid/alerts", uid().orEmpty(), _local.value.myName, op.lat, op.lng,
                        kind = op.kind, at = nowMs(), rid = op.id))
                }
                // Safety before privacy (SafetyBridge, CONTRACT "Server agent answers, REVIEW-2"): with no key, or someone in
                // the circle who can't open the box, the same request also carries `legacy: true` with the name and place
                // an older app reads. The server keeps them on that one alert doc (beside the box), deleted after 72 hours.
                val bridge = !sealed || (if (System.currentTimeMillis() - bridgeCheckedAt < 120_000L) _bridge.value else refreshBridge(cid))
                if (bridge) SafetyBridge.addLegacy(body, _local.value.myName, op.lat, op.lng)
            }
            // The server runs the timer on its own clock: send the deadline on that clock (QA2, SafetyLogic.toServerTime).
            "due" -> body.put("dueAt", SafetyLogic.toServerTime(_local.value.dueAt, SafetyLogic.serverSkewMs()))
            "rename" -> return SafetyResult.Ok()   // names live in the sealed card now
        }
        if (op.checkin) body.put("checkin", true)
        return call(body)
    }

    // ── What the circle screens watch ────────────────────────────────────────

    private fun circleFlow(uid: String): Flow<CircleSnap> = callbackFlow {
        val reg = db.collection("safetyCircles").whereArrayContains("memberUids", uid).limit(1).addSnapshotListener { snap, err ->
            // Say so instead of leaving the screen loading forever.
            if (err != null) { Log.w(TAG, "circle listener", err); trySend(CircleSnap(null, listenerError(err))); return@addSnapshotListener }
            val d = snap?.documents?.firstOrNull()
            @Suppress("UNCHECKED_CAST")
            val info = d?.let { SafetyCircleInfo(it.id, it.getString("ownerUid") ?: "", (it.get("memberUids") as? List<String>) ?: emptyList()) }
            // Keep what the phone remembers in step with the server (never with the phone's own cache, which can be empty).
            if (snap != null && !snap.metadata.isFromCache) {
                val l = _local.value
                when {
                    info == null && l.inCircle -> leftCircleLocally()               // removed by the owner, or the circle closed
                    info != null && (l.circleId != info.id || l.ownerUid != info.ownerUid) -> update { it.copy(circleId = info.id, ownerUid = info.ownerUid) }
                }
            }
            trySend(CircleSnap(info))
        }
        awaitClose { reg.remove() }
    }

    /** Names from the sealed cards; the server's members list gives who is in and since when (an older one, a name too). */
    private fun membersFlow(circleId: String): Flow<List<SafetyMember>> = callbackFlow {
        var server: List<SafetyMember> = emptyList()
        var names: Map<String, String> = emptyMap()
        fun emit() = trySend(server.map { m -> m.copy(name = names[m.uid]?.takeIf { it.isNotBlank() } ?: m.name) }.sortedBy { it.joinedAt })
        val reg = db.collection("safetyCircles").document(circleId).collection("members").addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "members listener", err); trySend(emptyList()); return@addSnapshotListener }
            server = snap?.documents?.map { SafetyMember(it.id, it.getString("displayName") ?: "A friend", it.getLong("joinedAt") ?: 0L) } ?: emptyList()
            emit()
        }
        val reg2 = db.collection("safetyCircles").document(circleId).collection("cards").addSnapshotListener { snap, err ->
            if (err != null) return@addSnapshotListener
            names = snap?.documents?.associate { d ->
                val kid = (d.getLong("kid") ?: -1L).toInt()
                d.id to (if (kid >= 0) keyFor(circleId, kid)?.let { SealedCrypto.open(it, d.getString("box"), "safetyCircles/$circleId/cards/${d.id}")?.optString("name") } else null).orEmpty()
            } ?: emptyMap()
            emit()
        }
        awaitClose { reg.remove(); reg2.remove() }
    }

    private fun walksFlow(circleId: String): Flow<Map<String, SafetyWalk>> = callbackFlow {
        val reg = db.collection("safetyCircles").document(circleId).collection("walks").addSnapshotListener { snap, err ->
            if (err != null) { Log.w(TAG, "walks listener", err); trySend(emptyMap()); return@addSnapshotListener }
            val out = HashMap<String, SafetyWalk>()
            for (d in snap?.documents ?: emptyList()) {
                if ((d.getLong("v") ?: 1L) == 2L) {
                    val o = d.getLong("kid")?.toInt()?.let { kid -> keyFor(circleId, kid)?.let { SealedCrypto.open(it, d.getString("box"), "safetyCircles/$circleId/walks/${d.id}") } }
                    val w = o?.let { SafetyLogic.walkFromSealed(d.id, it) }
                    if (w != null) { out[d.id] = w; continue }
                    // Not openable here: the readable copy beside it (SafetyBridge), if the sender sent one, is used below.
                    if (d.getDouble("lat") == null) continue
                }
                val lat = d.getDouble("lat") ?: continue
                val lng = d.getDouble("lng") ?: continue
                if (!SafetyLogic.validCoords(lat, lng)) continue
                out[d.id] = SafetyWalk(
                    d.id, d.getString("displayName") ?: "A friend", d.getString("activity") ?: "WALK", lat, lng,
                    d.getDouble("accuracy") ?: 0.0, d.getDouble("speedMps") ?: 0.0, d.getDouble("distanceM") ?: 0.0,
                    d.getLong("startedAt") ?: 0L, d.getLong("updatedAt") ?: 0L, d.getLong("shareUntil") ?: 0L, d.getLong("dueAt") ?: 0L,
                    d.getBoolean("sos") ?: false
                )
            }
            trySend(out)
        }
        awaitClose { reg.remove() }
    }

    private val GENERIC_NAMES = setOf("Someone in your circle", "Someone", "A friend", "Member", "")

    /** Request ids of sealed alerts already shown, and the alert id each first came in (one request id shows once). */
    private val seenAlertRids = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun alertsFlow(circleId: String): Flow<List<SafetyAlert>> = callbackFlow {
        // The server-corrected clock: a phone clock running ahead must not push real alerts out of the window.
        val since = nowMs() - SafetyLogic.ALERT_FEED_MS
        val reg: ListenerRegistration = db.collection("safetyCircles").document(circleId).collection("alerts")
            .whereGreaterThan("at", since).orderBy("at", Query.Direction.DESCENDING).limit(30)
            .addSnapshotListener { snap, err ->
                if (err != null) { Log.w(TAG, "alerts listener", err); trySend(emptyList()); return@addSnapshotListener }
                val docs = snap?.documents.orEmpty()
                fun openOf(d: com.google.firebase.firestore.DocumentSnapshot) =
                    d.getLong("kid")?.toInt()?.let { k -> keyFor(circleId, k)?.let { SealedCrypto.open(it, d.getString("box"), "safetyCircles/$circleId/alerts") } }
                val openedById = docs.associate { it.id to openOf(it) }
                // Twins (SafetyBridge): the sealed copy and the readable one of the same request id show once.
                val openedRids = openedById.values.mapNotNull { it?.optString("rid")?.takeIf { r -> r.isNotEmpty() } }.toSet()
                val plainRids = docs.filter { it.getString("box") == null && it.getString("fromUid") != null }.mapNotNull { SafetyBridge.ridOf(it.id) }.toSet()
                // Oldest first, so the first alert with a request id keeps it and a later copy is the replay.
                trySend(docs.sortedBy { it.getLong("at") ?: 0L }.mapNotNull { d ->
                    val kind = d.getString("kind") ?: return@mapNotNull null
                    val at = d.getLong("at") ?: return@mapNotNull null
                    // Sealed alerts (1.4.392): who and where are inside the box.
                    val opened = openedById[d.id]
                    val isSealed = d.getString("box") != null
                    if (SafetyBridge.skip(isSealed, opened != null, d.id, openedRids, plainRids)) return@mapNotNull null
                    // A sealed alert this phone can't open (no key yet, or a key it never got) is never dropped: it shows
                    // as "someone in your circle", with its time, and still rings (REVIEW-2 M4).
                    // (A switch-over alert carries the readable name and place beside the box: shown from those instead.)
                    if (isSealed && opened == null && d.getString("fromUid").isNullOrBlank())
                        return@mapNotNull SafetyAlert(d.id, "", SafetyBridge.UNOPENED_NAME, kind, at, null, null, unopened = true)
                    // A box that isn't this alert (another kind or request id, a request id already shown, sealed more
                    // than 72 h before the server's time) is a replay: drop it. A clock gap alone only marks it.
                    val check = opened?.let { SafetyLogic.checkAlertBox(it, kind, at, d.id, nowMs(), seenAlertRids) }
                    if (check == SafetyLogic.AlertCheck.REJECT) return@mapNotNull null
                    opened?.optString("rid")?.takeIf { it.isNotEmpty() }?.let { seenAlertRids.putIfAbsent(it, d.id) }
                    val box = opened
                    val from = box?.optString("from")?.takeIf { it.isNotBlank() } ?: d.getString("fromUid") ?: ""
                    if (from.isBlank() && box == null && d.getString("fromUid") == null) return@mapNotNull null
                    SafetyAlert(d.id, from, box?.optString("name")?.takeIf { it.isNotBlank() } ?: d.getString("name") ?: "Someone", kind, at,
                        box?.takeIf { it.has("lat") }?.optDouble("lat") ?: d.getDouble("lat"), box?.takeIf { it.has("lng") }?.optDouble("lng") ?: d.getDouble("lng"),
                        timeOff = check == SafetyLogic.AlertCheck.TIME_OFF)
                }.sortedByDescending { it.at })
            }
        awaitClose { reg.remove() }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<SafetyUi> {
        val me = uid() ?: return flowOf(SafetyUi(loaded = true))
        return circleFlow(me).flatMapLatest { snap ->
            val c = snap.info
            when {
                snap.error.isNotEmpty() -> flowOf(SafetyUi(loaded = true, error = snap.error))
                c == null -> flowOf(SafetyUi(loaded = true))
                // Each part reports something even when it fails, so one bad listener can't hold the whole screen.
                else -> combine(membersFlow(c.id), walksFlow(c.id), alertsFlow(c.id)) { m, w, a ->
                    // A readable alert from a new app carries only the server's generic name: use the sealed card's.
                    val names = m.associate { it.uid to it.name }
                    SafetyUi(true, c, m, w, a.map { x -> names[x.fromUid]?.takeIf { n -> x.fromUid.isNotBlank() && n.isNotBlank() && n != "A friend" && x.name in GENERIC_NAMES }?.let { n -> x.copy(name = n) } ?: x })
                }
            }
        }.onStart { emit(SafetyUi(loaded = false)) }
    }

    // ── Storage on the phone ─────────────────────────────────────────────────

    private fun update(f: (SafetyLocal) -> SafetyLocal) {
        val n = _local.updateAndGet(f)
        appContext?.let { save(it, n) }
    }

    private fun save(ctx: Context, l: SafetyLocal) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("circleId", l.circleId).putString("ownerUid", l.ownerUid).putString("myName", l.myName)
            .putBoolean("sharing", l.sharing).putLong("shareStartedAt", l.shareStartedAt).putLong("shareUntil", l.shareUntil).putLong("dueAt", l.dueAt)
            .putBoolean("checkInPrompt", l.checkInPrompt).putString("promptKind", l.promptKind)
            .putBoolean("sosActive", l.sosActive).putLong("sosAt", l.sosAt)
            .putBoolean("shareNext", l.shareNext).putInt("nextHours", l.nextHours).putInt("nextDueMin", l.nextDueMin)
            .putBoolean("tellOnStart", l.tellOnStart).putString("emergencyNumber", l.emergencyNumber)
            .apply()
    }

    private fun load(ctx: Context): SafetyLocal {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return SafetyLocal(
            circleId = p.getString("circleId", "") ?: "", ownerUid = p.getString("ownerUid", "") ?: "", myName = p.getString("myName", "") ?: "",
            sharing = p.getBoolean("sharing", false), shareStartedAt = p.getLong("shareStartedAt", 0), shareUntil = p.getLong("shareUntil", 0), dueAt = p.getLong("dueAt", 0),
            checkInPrompt = p.getBoolean("checkInPrompt", false), promptKind = p.getString("promptKind", "TIMER") ?: "TIMER",
            sosActive = p.getBoolean("sosActive", false), sosAt = p.getLong("sosAt", 0),
            shareNext = p.getBoolean("shareNext", false), nextHours = p.getInt("nextHours", 2), nextDueMin = p.getInt("nextDueMin", 0),
            tellOnStart = p.getBoolean("tellOnStart", true),
            // Only a number the person entered themselves; otherwise none, and Call opens the dialer empty
            // (older versions saved a default number for everyone, which isn't kept).
            emergencyNumber = (if (p.getBoolean("emergencyNumberChosen", false)) SafetyLogic.cleanEmergencyNumber(p.getString("emergencyNumber", "") ?: "") else null)
                ?: SAFETY_DEFAULT_EMERGENCY_NUMBER
        )
    }
}

/** Sends what is waiting in the Walk Safety outbox once there is a connection. See [SafetyManager]. */
class SafetyApiWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        SafetyManager.init(applicationContext)
        if (SafetyManager.drain()) Result.success() else Result.retry()
    } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w("SafetyManager", "outbox run failed", e); Result.retry() }

    /** Needed so an urgent call can run as an expedited job on Android 11 and older. */
    override suspend fun getForegroundInfo(): ForegroundInfo = SafetyNotifier.syncForegroundInfo(applicationContext)
}
