package com.holysteps.app.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.firebase.FirebaseRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs an accountability partnership for the whole process, so it keeps working when no screen is open: it keeps
 * the partner's copy of the shared items current, sends the automatic alerts the person switched on (and retries
 * them until they get through), and checks for messages in the background.
 *
 * There is no push server behind this, so a message is noticed when the app is open or by a background check that
 * Android runs about every 15 minutes at best, and later in battery saver or Doze. It is not an emergency channel;
 * the screens say so, and point to the trusted person's phone number and the helplines.
 */
object PartnerSync {
    private const val TAG = "PartnerSync"
    private const val POLL_WORK = "holysteps_partner_poll"
    private const val CHANNEL = "partner_messages"
    const val NOTIFICATION_ID = 1003

    enum class Outcome { SENT, ALREADY_SENT, FAILED }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val repo by lazy { FirebaseRepository() }
    private val started = AtomicBoolean(false)
    private val flushLock = Mutex()
    @Volatile private var polling: Boolean? = null
    @Volatile private var appContext: Context? = null

    /** Whether this person uses Faith mode (their automatic messages mention prayer only then). Faith when unknown. */
    private suspend fun currentFaith(): Boolean = try {
        appContext?.holyDataStore?.data?.first()?.contentMode()?.isFaith ?: true
    } catch (_: Exception) { true }

    fun uid(): String? = appContext?.let { com.holysteps.app.data.relay.LocalIdentity.id(it) }

    @OptIn(FlowPreview::class)
    fun init(ctx: Context) {
        val app = ctx.applicationContext
        appContext = app
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            FreedomStore.ready.first { it }
            var previous: FreedomState? = null
            FreedomStore.state.collect { fs ->
                val before = previous
                previous = fs
                val link = fs.partner
                setPolling(app, link != null)
                if (link != null && link.alertSlips && slipRecorded(before, fs, link.struggleId)) queueAlert(PartnerKind.SLIP)
            }
        }
        scope.launch {
            FreedomStore.ready.first { it }
            FreedomStore.state
                .map { fs -> fs.partner?.let { it.pairId to partnerShareContent(fs, it) } }
                .distinctUntilChanged()
                .debounce(1_500)
                .collect { if (it != null) publishNow() }
        }
        scope.launch {   // anything that couldn't be sent last time
            FreedomStore.ready.first { it }
            flushPending()
        }
    }

    private suspend fun awaitReady(): Boolean = withTimeoutOrNull(10_000) { FreedomStore.ready.first { it } } == true

    // ── Pairing ──────────────────────────────────────────────────────────────

    /** Why an invitation couldn't be made, so the person is told the real reason. */
    enum class InviteProblem { NOT_SIGNED_IN, NOT_READY, ALREADY_PAIRED, OFFLINE, REFUSED, FAILED }

    /** The last reason [invite] returned null. */
    @Volatile var lastInviteProblem: InviteProblem = InviteProblem.FAILED
        private set

    /** Starts a pairing and returns its invite code, or null if it couldn't be created (see [lastInviteProblem]). */
    suspend fun invite(template: PartnerLink): String? {
        val me = uid() ?: run { lastInviteProblem = InviteProblem.NOT_SIGNED_IN; return null }
        if (!awaitReady()) { lastInviteProblem = InviteProblem.NOT_READY; return null }
        if (FreedomStore.state.value.partner != null) { lastInviteProblem = InviteProblem.ALREADY_PAIRED; return null }
        return try {
            val secret = PairCrypto.newSecret()
            val (id, code) = repo.createPartnerPair(me, secret)
            val invite = PairCrypto.invite(code, secret)   // the secret never goes to the server
            FreedomStore.update { it.copy(partner = template.copy(pairId = id, inviteCode = invite, secret = secret)) }
            publishNow()
            invite
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "invite failed", e)
            lastInviteProblem = when ((e as? com.google.firebase.firestore.FirebaseFirestoreException)?.code) {
                com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED -> InviteProblem.REFUSED
                com.google.firebase.firestore.FirebaseFirestoreException.Code.UNAVAILABLE -> InviteProblem.OFFLINE
                else -> InviteProblem.FAILED
            }
            null
        }
    }

    suspend fun accept(code: String, template: PartnerLink): FirebaseRepository.PartnerJoinResult {
        val me = uid() ?: return FirebaseRepository.PartnerJoinResult.Failed
        if (!awaitReady() || FreedomStore.state.value.partner != null) return FirebaseRepository.PartnerJoinResult.Failed
        val (lookup, secret) = PairCrypto.split(code, "PAIR") ?: return FirebaseRepository.PartnerJoinResult.NotFound
        val result = try {
            repo.joinPartnerPairByCode(me, lookup, secret)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "join failed", e); FirebaseRepository.PartnerJoinResult.Failed }
        if (result is FirebaseRepository.PartnerJoinResult.Joined) {
            FreedomStore.update { it.copy(partner = template.copy(pairId = result.pairId, inviteCode = "", secret = secret)) }
            publishNow()
        }
        return result
    }

    /** Ends the partnership: this person's shared items are deleted first. False if it couldn't be reached. */
    suspend fun leave(): Boolean {
        val link = FreedomStore.state.value.partner ?: return true
        val me = uid() ?: return false
        return try {
            repo.leavePartnerPair(me, link.pairId)
            FreedomStore.update { it.copy(partner = null) }
            true
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "leave failed", e); false }
    }

    /**
     * "Erase Freedom": ends any partnership first (a best effort, up to 8 seconds, so nothing shared stays on the
     * server), then erases the phone's copy. It runs on the process's own scope so leaving the screen can't cancel it.
     */
    fun endAndErase(onErased: () -> Unit) {
        scope.launch {
            if (FreedomStore.state.value.partner != null) withTimeoutOrNull(8_000) { leave() }
            FreedomStore.erase()
            withContext(Dispatchers.Main) { onErased() }
        }
    }

    fun updateLink(change: (PartnerLink) -> PartnerLink) {
        FreedomStore.update { s -> s.partner?.let { s.copy(partner = change(it)) } ?: s }
    }

    fun markSeen(newestMs: Long) = updateLink { it.copy(seenMs = maxOf(it.seenMs, newestMs), notifiedMs = maxOf(it.notifiedMs, newestMs)) }

    // ── Sharing and messages ─────────────────────────────────────────────────

    suspend fun publishNow(): Boolean {
        val fs = FreedomStore.state.value
        val link = fs.partner ?: return false
        val me = uid() ?: return false
        return try {
            repo.publishPartnerShare(link.pairId, me, partnerShareFields(fs, link, System.currentTimeMillis()), keyOf(link) ?: return false)
            flushPending()
            true
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "publish failed", e); false }
    }

    suspend fun send(kind: PartnerKind, text: String): Outcome {
        val link = FreedomStore.state.value.partner ?: return Outcome.FAILED
        val me = uid() ?: return Outcome.FAILED
        val clean = text.trim().take(PARTNER_MESSAGE_MAX)
        if (clean.isBlank()) return Outcome.FAILED
        return try {
            val key = keyOf(link) ?: return Outcome.FAILED
            if (repo.sendPartnerMessage(link.pairId, PartnerMessageDoc(me, kind.name, clean, System.currentTimeMillis()), key)) Outcome.SENT
            else Outcome.ALREADY_SENT
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "send failed", e); Outcome.FAILED }
    }

    /** Called by the protection feature when it's switched off or tampered with. */
    fun protectionSwitchedOff() {
        scope.launch {
            if (!awaitReady()) return@launch
            if (FreedomStore.state.value.partner?.alertProtection == true) queueAlert(PartnerKind.PROTECTION_OFF)
        }
    }

    private fun alertText(kind: PartnerKind, faith: Boolean) = when (kind) {
        PartnerKind.SLIP -> partnerSlipText(faith)
        PartnerKind.PROTECTION_OFF -> PARTNER_PROTECTION_TEXT
        PartnerKind.STRUGGLING -> partnerStrugglingText(faith)
        PartnerKind.NUDGE -> PARTNER_NUDGE_TEXT
        PartnerKind.ENCOURAGE -> partnerEncouragements(faith).first()
    }

    private fun queueAlert(kind: PartnerKind) {
        FreedomStore.update { s -> s.partner?.let { s.copy(partner = it.copy(pending = it.pending + kind)) } ?: s }
        scope.launch { flushPending() }
    }

    /** Sends the automatic alerts still waiting. One that was already sent this hour counts as sent. */
    suspend fun flushPending() = flushLock.withLock {
        val link = FreedomStore.state.value.partner ?: return@withLock
        val me = uid() ?: return@withLock
        val faith = currentFaith()
        val key = keyOf(link) ?: return@withLock
        for (kind in link.pending.toList()) {
            val delivered = try {
                repo.sendPartnerMessage(link.pairId, PartnerMessageDoc(me, kind.name, alertText(kind, faith), System.currentTimeMillis()), key)
                true
            } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            if (delivered) FreedomStore.update { s -> s.partner?.let { s.copy(partner = it.copy(pending = it.pending - kind)) } ?: s }
        }
    }

    // ── Live view for the screen ─────────────────────────────────────────────

    private object Loading
    private object Gone

    /** The pairing key, or null for a pairing made before sharing was end-to-end encrypted (it has to be redone). */
    private fun keyOf(link: PartnerLink): ByteArray? = link.secret.takeIf { it.isNotBlank() }?.let { PairCrypto.key(it, link.pairId) }

    fun live(pairId: String): Flow<PartnerLive> {
        val key = FreedomStore.state.value.partner?.takeIf { it.pairId == pairId }?.let { keyOf(it) } ?: ByteArray(32)
        val pair = repo.observePartnerPair(pairId).map<PairDoc?, Any> { it ?: Gone }.onStart { emit(Loading) }
        val shares = repo.observePartnerShares(pairId, key).onStart { emit(emptyMap()) }
        val messages = repo.observePartnerMessages(pairId, key).onStart { emit(emptyList()) }
        return combine(pair, shares, messages) { p, s, m ->
            PartnerLive(loaded = p !== Loading, pair = p as? PairDoc, shares = s, messages = m)
        }
    }

    // ── Background check ─────────────────────────────────────────────────────

    private fun setPolling(ctx: Context, on: Boolean) {
        if (polling == on) return
        polling = on
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        if (on) {
            wm.enqueueUniquePeriodicWork(
                POLL_WORK, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<PartnerPollWorker>(15, TimeUnit.MINUTES)
                    .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                    .build()
            )
        } else {
            wm.cancelUniqueWork(POLL_WORK)
        }
    }

    suspend fun pollOnce(ctx: Context) {
        FreedomStore.init(ctx)
        if (!awaitReady()) return
        val link = FreedomStore.state.value.partner ?: return
        val me = uid() ?: return
        flushPending()
        val since = maxOf(link.seenMs, link.notifiedMs)
        val key = keyOf(link) ?: return
        val fresh = repo.partnerMessagesSince(link.pairId, since, key).filter { it.fromUid != me }
        if (fresh.isEmpty()) return
        notifyNew(ctx)
        val newest = fresh.maxOf { it.createdAt }
        FreedomStore.update { s -> s.partner?.let { s.copy(partner = it.copy(notifiedMs = maxOf(it.notifiedMs, newest))) } ?: s }
    }

    /** The words never say what it's about, and it stays hidden on the lock screen. */
    private fun notifyNew(ctx: Context) {
        val canPost = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!canPost) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Partner messages"), NotificationManager.IMPORTANCE_DEFAULT)
                        .apply { description = "A message from your accountability partner"; lockscreenVisibility = android.app.Notification.VISIBILITY_SECRET }
                )
            }
        }
        val intent = Intent(ctx, MainActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .putExtra("open_route", "freedom_partner")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pi = PendingIntent.getActivity(ctx, 2003, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("You have a message"))
            .setContentText(com.holysteps.app.i18n.tr("Open HolySteps to read it."))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET)
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}

/** Checks for partner messages in the background (see [PartnerSync]). */
class PartnerPollWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        PartnerSync.pollOnce(applicationContext)
        Result.success()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w("PartnerSync", "poll failed", e)
        Result.retry()
    }
}
