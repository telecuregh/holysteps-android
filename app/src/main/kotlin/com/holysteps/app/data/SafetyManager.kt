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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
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

private fun listenerError(e: Exception): String = "error"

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
 * Walk Safety for the whole process, local-only (decisions 4 and 6): it shares the live walk with the person's circle,
 * runs the safe-walk timer and raises an SOS.
 *
 * - The circle is an end-to-end encrypted relay group (kind "safety", [SealedGroups]): who is in it, names, the live
 *   walk and alerts are sealed on the phones; the server only passes ciphertext along and deletes it once delivered
 *   (7 days at most). There is no push and no server timer.
 * - An SOS, and a safe-walk timer that runs out, are texted from the person's own phone to the contacts they chose
 *   ([SafetySms]); HolySteps never sees or delivers those texts. The circle also gets the alert through the relay when
 *   its members' phones next check in, which can be late; the screens say so.
 */
object SafetyManager {
    private const val TAG = "SafetyManager"
    private const val PREFS = "holysteps_safety"
    private const val OUTBOX_KEY = "outbox"
    private const val OUTBOX_WORK = "safety_outbox"
    private const val OUTBOX_MAX = 40

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val started = AtomicBoolean(false)
    @Volatile private var appContext: Context? = null
    private val groups by lazy { com.holysteps.app.firebase.SealedGroups(appContext!!) }

    private val _local = MutableStateFlow(SafetyLocal())
    val local: StateFlow<SafetyLocal> = _local.asStateFlow()
    private val _sos = MutableStateFlow<SosFlow>(SosFlow.Idle)
    val sos: StateFlow<SosFlow> = _sos.asStateFlow()

    @Volatile private var lastPublished: SafetyLogic.PublishedFix? = null
    private var checkInJob: Job? = null
    private var sosJob: Job? = null

    fun uid(): String? = appContext?.let { com.holysteps.app.data.relay.LocalIdentity.id(it) }
    private fun nowMs() = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

    /** The circle's invite as made when it was created or re-keyed (CODE-SECRET), or the code alone. */
    fun shareableInvite(code: String): String =
        appContext?.let { com.holysteps.app.data.relay.RelayPrefs.of(it, PREFS).getString("invite", null) } ?: code

    private suspend fun writeMyCard(cid: String) {
        val me = uid() ?: return
        runCatching { groups.writeCard(cid, me, JSONObject().put("name", _local.value.myName.trim().take(80))) }
    }

    /** No older apps to bridge for: everything goes sealed. Kept for the screens. */
    val legacyBridge: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()

    // ── Start-up ─────────────────────────────────────────────────────────────

    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appContext = app
        if (!started.compareAndSet(false, true)) return
        SafetyNotifier.createChannels(app)
        _local.value = load(app)
        scope.launch { refreshMembership(); resumeAfterRestart(app) }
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

    // ── Circle (a relay group) ──────────────────────────────────────────────

    /** The circle this phone is in (the first safety group it holds), and what the phone remembers. */
    suspend fun refreshMembership() {
        val app = appContext ?: return
        com.holysteps.app.data.relay.RelayGroups.load(app)
        val g = com.holysteps.app.data.relay.RelayGroups.groups.value.values.firstOrNull { it.kind == "safety" && !it.removed }
        if (g == null) { if (_local.value.circleId.isNotBlank()) leftCircleLocally(); return }
        if (_local.value.circleId != g.gid || _local.value.ownerUid != g.owner) update { it.copy(circleId = g.gid, ownerUid = g.owner) }
    }

    private fun joinedCircleLocally(id: String, owner: String) { update { it.copy(circleId = id, ownerUid = owner) } }

    private fun leftCircleLocally() {
        stopSharingLocal()
        update { it.copy(circleId = "", ownerUid = "", sosActive = false, sosAt = 0, checkInPrompt = false, shareNext = false) }
    }

    private fun saveInvite(invite: String) { appContext?.let { com.holysteps.app.data.relay.RelayPrefs.of(it, PREFS).edit().putString("invite", invite).apply() } }

    suspend fun createCircle(): SafetyResult {
        if (TeenMode.isTeen) return SafetyResult.Rejected(403, "teen_restricted", "Walk Safety isn't part of Teen Mode.")
        val me = uid() ?: return SafetyResult.Offline
        return try {
            val c = groups.create(me, "safety", "SAFE", JSONObject().put("name", "Walk Safety"), JSONObject().put("name", _local.value.myName.trim().take(80)), gate = 0)
            saveInvite(c.invite)
            joinedCircleLocally(c.gid, me)
            SafetyResult.Ok(mapOf("circleId" to c.gid))
        } catch (e: CancellationException) { throw e } catch (_: Exception) { SafetyResult.Offline }
    }

    /** The circle's invite (CODE-SECRET), ready to share; "code" in the answer. */
    suspend fun invite(): SafetyResult {
        val inv = appContext?.let { com.holysteps.app.data.relay.RelayPrefs.of(it, PREFS).getString("invite", null) }
            ?: return SafetyResult.Rejected(404, "no_invite", "Only the person who started the circle can invite. Ask them for the invite.")
        return SafetyResult.Ok(mapOf("code" to inv))
    }

    /** [code]: the invite (CODE or CODE-SECRET, or a link); [secret]: the circle key when given apart. */
    suspend fun join(code: String, secret: String? = null, kid: Int = 0): SafetyResult {
        if (TeenMode.isTeen) return SafetyResult.Rejected(403, "teen_restricted", "Walk Safety isn't part of Teen Mode.")
        val me = uid() ?: return SafetyResult.Offline
        val inv = com.holysteps.app.firebase.SealedGroups.parseInvite(if (secret != null && !code.contains(secret)) "$code-$secret" else code, "SAFE")
            ?: secret?.let { com.holysteps.app.firebase.SealedGroups.Invite(code, it, null, kid) }
            ?: return SafetyResult.Rejected(400, "bad_code", "That invite isn't complete. Ask for the whole invite again.")
        return try {
            val gid = groups.join(me, inv, JSONObject().put("name", _local.value.myName.trim().take(80)), "safety")
                ?: return SafetyResult.Rejected(404, "not_found", "That invite didn't work. Ask for a new one.")
            saveInvite(com.holysteps.app.data.PairCrypto.invite(inv.code, inv.secret))
            joinedCircleLocally(gid, "")
            refreshMembership()
            SafetyResult.Ok(mapOf("circleId" to gid))
        } catch (e: CancellationException) { throw e }
        catch (e: com.holysteps.app.data.relay.RelayApi.RelayError) { if (e.code == 409) SafetyResult.Rejected(409, "full", "That circle is full.") else SafetyResult.Offline }
        catch (_: Exception) { SafetyResult.Offline }
    }

    suspend fun leave(): SafetyResult {
        if (_local.value.sharing) stopSharing(tellCircle = false)
        val cid = _local.value.circleId
        if (cid.isNotBlank()) runCatching { groups.leave(cid, uid().orEmpty()) }
        leftCircleLocally()
        return SafetyResult.Ok()
    }

    suspend fun remove(uid: String): SafetyResult {
        val cid = _local.value.circleId.ifBlank { return SafetyResult.Rejected(404, "no_circle", "You're not in a circle.") }
        val me = uid() ?: return SafetyResult.Offline
        val inv = runCatching { groups.remove(cid, uid, me) }.getOrNull() ?: return SafetyResult.Rejected(403, "not_owner", "Only the person who started the circle can remove someone.")
        saveInvite(inv)
        return SafetyResult.Ok()
    }

    // ── Live walk ────────────────────────────────────────────────────────────

    private fun deleteWalkDoc() {
        val me = uid() ?: return
        val id = _local.value.circleId.ifBlank { return }
        scope.launch { runCatching { groups.deleteState(id, "walk:$me") } }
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
        scope.launch { writeMyCard(l.circleId) }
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
        // Sealed inside the circle's relay group; it lapses by itself at the share-until time.
        val ttlDays = ((until - nowMs()).coerceAtLeast(3_600_000L) + 3_600_000L) / 86_400_000.0
        val box = JSONObject().also { o -> plain.forEach { (k, v) -> o.put(if (k == "displayName") "name" else k, v) } }.put("uid", me)
        scope.launch { runCatching { groups.setState(l.circleId, "walk:$me", box, ttlDays.coerceAtMost(7.0)) } }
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
                // No server timer: after the grace with no answer, this phone tells the circle (relay) and offers to
                // text the person's contacts from their own number.
                delay(SAFETY_OVERDUE_GRACE_MS)
                if (_local.value.checkInPrompt && _local.value.dueAt == due) {
                    val loc = appContext?.let { bestLocation(it) }
                    send("alert", kind = "OVERDUE", lat = loc?.first, lng = loc?.second)
                    appContext?.let { SafetySms.notifyOverdue(it, SafetyLogic.smsBody(_local.value.myName, loc?.first, loc?.second)) }
                }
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
        // The text message goes from this phone to the person's chosen contacts (HolySteps never sees it).
        app?.let { SafetySms.open(it, SafetyLogic.smsBody(_local.value.myName, loc?.first, loc?.second)) }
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

    /** No push any more (decision 6); kept for callers. */
    suspend fun registerPushToken() = Unit
    fun onNewToken(ctx: Context, @Suppress("UNUSED_PARAMETER") token: String) { init(ctx) }

    // ── Settings ─────────────────────────────────────────────────────────────

    fun setShareNext(on: Boolean, hours: Int = _local.value.nextHours, dueMin: Int = _local.value.nextDueMin) =
        update { it.copy(shareNext = on, nextHours = SafetyLogic.clampShareHours(hours), nextDueMin = dueMin) }

    fun setTellOnStart(on: Boolean) = update { it.copy(tellOnStart = on) }

    fun setEmergencyNumber(raw: String): Boolean {
        if (raw.isBlank()) {
            // Cleared: no number, so Call opens the phone's dialer empty again.
            appContext?.let { com.holysteps.app.data.relay.RelayPrefs.of(it, PREFS) }?.edit()?.putBoolean("emergencyNumberChosen", false)?.apply()
            update { it.copy(emergencyNumber = "") }
            return true
        }
        val n = SafetyLogic.cleanEmergencyNumber(raw) ?: return false
        appContext?.let { com.holysteps.app.data.relay.RelayPrefs.of(it, PREFS) }?.edit()?.putBoolean("emergencyNumberChosen", true)?.apply()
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
        SafetyOutbox.decode(com.holysteps.app.data.relay.RelayPrefs.of(ctx, PREFS).getString(OUTBOX_KEY, "[]") ?: "[]")

    @SuppressLint("ApplySharedPref")   // on purpose: an SOS must be on disk before anything tries to send it
    private fun writeOutbox(ctx: Context, ops: List<SafetyOp>) {
        val a = SafetyOutbox.encode(ops)
        // commit, not apply: an SOS must be on disk before anything tries to send it.
        com.holysteps.app.data.relay.RelayPrefs.of(ctx, PREFS).edit().putString(OUTBOX_KEY, a).commit()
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
        val cid = _local.value.circleId.ifBlank { return SafetyResult.Rejected(404, "no_circle", "You're not in a circle.") }
        val me = uid() ?: return SafetyResult.Offline
        return try {
            when (op.action) {
                "alert" -> {
                    val box = JSONObject().put("from", me).put("name", _local.value.myName).put("kind", op.kind).put("at", nowMs()).put("rid", op.id)
                    if (op.lat != null && op.lng != null) box.put("lat", op.lat).put("lng", op.lng)
                    groups.addItem(cid, "alert", box, 3.0, id = op.id)
                    // The relay counts as sent once the item is queued; it goes out at the next connection.
                    val g = com.holysteps.app.data.relay.RelayGroups.get(appContext!!, cid)
                    if (com.holysteps.app.data.relay.RelayGroups.Outbox.list(appContext!!, cid).isNotEmpty()) SafetyResult.Offline
                    else SafetyResult.Ok(mapOf("members" to ((g?.members?.size ?: 1) - 1), "reachable" to ((g?.members?.size ?: 1) - 1)))
                }
                // The timer runs on the walker's phone; the circle sees the deadline and works out "overdue" itself.
                "due" -> { groups.setState(cid, "due:$me", JSONObject().put("dueAt", _local.value.dueAt).put("checkin", op.checkin), 1.0); SafetyResult.Ok() }
                else -> SafetyResult.Ok()
            }
        } catch (e: CancellationException) { throw e } catch (_: Exception) { SafetyResult.Offline }
    }

    // ── What the circle screens watch ────────────────────────────────────────

    private val GENERIC_NAMES = setOf("Someone in your circle", "Someone", "A friend", "Member", "")

    private fun membersOf(cards: Map<String, com.holysteps.app.firebase.SealedGroups.Card>): List<SafetyMember> =
        cards.map { (u, c) -> SafetyMember(u, c.data?.optString("name")?.takeIf { it.isNotBlank() } ?: "A friend", c.data?.optLong("joinedAt") ?: 0L) }.sortedBy { it.joinedAt }

    private fun walksOf(state: Map<String, JSONObject>): Map<String, SafetyWalk> =
        state.filterKeys { it.startsWith("walk:") }.mapNotNull { (k, o) -> SafetyLogic.walkFromSealed(k.removePrefix("walk:"), o)?.let { k.removePrefix("walk:") to it } }.toMap()

    private fun alertsOf(items: List<com.holysteps.app.firebase.SealedGroups.Item>, walks: Map<String, SafetyWalk>, now: Long): List<SafetyAlert> {
        val since = now - SafetyLogic.ALERT_FEED_MS
        val real = items.mapNotNull { it ->
            val b = it.data
            val at = b.optLong("at", it.at).takeIf { t -> t > since } ?: return@mapNotNull null
            SafetyAlert(it.id, b.optString("from"), b.optString("name").ifBlank { "Someone" }, b.optString("kind"), at,
                b.takeIf { x -> x.has("lat") }?.optDouble("lat"), b.takeIf { x -> x.has("lng") }?.optDouble("lng"))
        }
        // No server timer: a walk whose deadline has passed (plus the grace) with no news shows as overdue here.
        val overdue = walks.values.filter { w -> w.dueAt > 0 && now > w.dueAt + SAFETY_OVERDUE_GRACE_MS && w.updatedAt < w.dueAt }.map { w ->
            SafetyAlert("overdue-${w.uid}-${w.dueAt}", w.uid, w.name, "OVERDUE", w.dueAt + SAFETY_OVERDUE_GRACE_MS, w.lat, w.lng)
        }
        return (real + overdue).sortedByDescending { it.at }.take(30)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun observe(): Flow<SafetyUi> {
        val app = appContext ?: return flowOf(SafetyUi(loaded = true))
        if (uid() == null) return flowOf(SafetyUi(loaded = true))
        com.holysteps.app.data.relay.RelayGroups.load(app)
        return com.holysteps.app.data.relay.RelayGroups.groups.map { m -> m.values.firstOrNull { it.kind == "safety" && !it.removed } }
            .map { it?.gid }.kotlinxDistinct().flatMapLatest { cid ->
                if (cid == null) { if (_local.value.inCircle) leftCircleLocally(); flowOf(SafetyUi(loaded = true)) }
                else combine(groups.observe(cid), groups.observeMembers(cid), groups.observeState(cid), groups.observeItems(cid, "alert", 60)) { g, cards, st, items ->
                    val c = g?.let { SafetyCircleInfo(it.gid, it.ownerUid, it.memberUids) }
                    if (c != null && (_local.value.circleId != c.id || _local.value.ownerUid != c.ownerUid)) update { it.copy(circleId = c.id, ownerUid = c.ownerUid) }
                    val walks = walksOf(st)
                    SafetyUi(true, c, membersOf(cards), walks, alertsOf(items, walks, nowMs()))
                }
            }.onStart { emit(SafetyUi(loaded = false)) }
    }

    private fun <T> Flow<T>.kotlinxDistinct(): Flow<T> = this.distinctUntilChanged()

    // ── Storage on the phone ─────────────────────────────────────────────────

    private fun update(f: (SafetyLocal) -> SafetyLocal) {
        val n = _local.updateAndGet(f)
        appContext?.let { save(it, n) }
    }

    private fun save(ctx: Context, l: SafetyLocal) {
        com.holysteps.app.data.relay.RelayPrefs.of(ctx, PREFS).edit()
            .putString("circleId", l.circleId).putString("ownerUid", l.ownerUid).putString("myName", l.myName)
            .putBoolean("sharing", l.sharing).putLong("shareStartedAt", l.shareStartedAt).putLong("shareUntil", l.shareUntil).putLong("dueAt", l.dueAt)
            .putBoolean("checkInPrompt", l.checkInPrompt).putString("promptKind", l.promptKind)
            .putBoolean("sosActive", l.sosActive).putLong("sosAt", l.sosAt)
            .putBoolean("shareNext", l.shareNext).putInt("nextHours", l.nextHours).putInt("nextDueMin", l.nextDueMin)
            .putBoolean("tellOnStart", l.tellOnStart).putString("emergencyNumber", l.emergencyNumber)
            .apply()
    }

    private fun load(ctx: Context): SafetyLocal {
        val p = com.holysteps.app.data.relay.RelayPrefs.of(ctx, PREFS)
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
