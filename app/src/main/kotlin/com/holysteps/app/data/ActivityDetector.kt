package com.holysteps.app.data

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionEvent
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

// ═════════════════════════════════════════════════════════════════════════════
// Always listening. Android's own activity recognition runs on the phone's low-power motion chip and wakes this app
// when you start or stop walking, running, riding a bike or driving. That keeps the daily log, and (unless turned off)
// starts recording a walk or offers to. No location is used to detect movement.
// ═════════════════════════════════════════════════════════════════════════════

fun readAutoPrefs(p: Preferences) = AutoPrefs(
    detect = p[PrefKeys.AUTO_DETECT] ?: true,
    suggest = p[PrefKeys.AUTO_SUGGEST] ?: true,
    autoTrack = p[PrefKeys.AUTO_TRACK] ?: true
)

object ActivityDetector {
    private const val REQUEST_CODE = 4411

    private fun pendingIntent(ctx: Context): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, REQUEST_CODE, Intent(ctx, ActivityTransitionReceiver::class.java),
            // Mutable on purpose: Google Play services adds the result to this intent. It is explicit (our own receiver).
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )

    private fun request(): ActivityTransitionRequest {
        val list = ArrayList<ActivityTransition>()
        for (type in intArrayOf(DetectedActivity.WALKING, DetectedActivity.RUNNING, DetectedActivity.IN_VEHICLE, DetectedActivity.ON_BICYCLE)) {
            list += ActivityTransition.Builder().setActivityType(type).setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER).build()
            list += ActivityTransition.Builder().setActivityType(type).setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT).build()
        }
        list += ActivityTransition.Builder().setActivityType(DetectedActivity.STILL).setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER).build()
        return ActivityTransitionRequest(list)
    }

    /** Detection needs Google Play services (it is how Android exposes the motion chip). */
    fun isAvailable(ctx: Context): Boolean =
        runCatching { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(ctx) == ConnectionResult.SUCCESS }.getOrDefault(false)

    /** Registers or removes the listener to match the person's settings and permissions. Safe to call any time. */
    @android.annotation.SuppressLint("MissingPermission")   // checked just below (hasActivityPermission); a revoked permission is caught
    suspend fun sync(ctx: Context) {
        val app = ctx.applicationContext
        val on = runCatching { readAutoPrefs(app.holyDataStore.data.first()).detect }.getOrDefault(true)
        runCatching {
            val client = ActivityRecognition.getClient(app)
            if (on && WalkRecorder.hasActivityPermission(app) && isAvailable(app)) {
                client.requestActivityTransitionUpdates(request(), pendingIntent(app)).await()
            } else {
                client.removeActivityTransitionUpdates(pendingIntent(app)).await()
            }
        }
    }

    fun syncAsync(ctx: Context) {
        val app = ctx.applicationContext
        CoroutineScope(Dispatchers.Default).launch { withTimeoutOrNull(15_000) { sync(app) } }
    }

    /** What the receiver does with a batch of changes. [events] are in time order. */
    internal suspend fun process(ctx: Context, events: List<TransitionEvent>) {
        val nowWall = System.currentTimeMillis()
        val counter = readStepSensorOnce(ctx, 3_000L) ?: -1L
        if (counter >= 0) runCatching { recordStepsToLedger(ctx, counter, todayString()) }
        ctx.holyDataStore.edit { p ->
            p[PrefKeys.ACTIVITY_LOG] = serializeEpisodes(applyTransitions(parseEpisodes(p[PrefKeys.ACTIVITY_LOG] ?: ""), events, counter, nowWall))
        }
        runCatching { MorningStretch.onTransitions(ctx, events) }
        runCatching { HealthHelper.noteVehicle(ctx, events) }
        val prefs = ctx.holyDataStore.data.first()
        val ap = readAutoPrefs(prefs)
        if (!ap.detect) return
        val last = events.maxByOrNull { it.atMs } ?: return
        if (!last.enter) return
        val kind = last.kind
        if (kind == null) { WalkLive.hint(Movement.STILL); return }
        WalkLive.hint(kind.toMovement())
        if (!kind.onFoot || WalkLive.isRecording) return
        val cooldown = prefs[PrefKeys.AUTO_COOLDOWN_UNTIL_MS] ?: 0L
        if (shouldAutoTrack(kind, ap, false, nowWall, cooldown)) {
            if (WalkRecorder.start(ctx, WalkVenue.OUTDOOR, FREE_WALK.id, warmCool = false, auto = true)) return
        }
        maybeSuggest(ctx, kind, ap, prefs, nowWall)
    }

    @android.annotation.SuppressLint("MissingPermission")   // areNotificationsEnabled() is checked first; notify() is guarded too
    private suspend fun maybeSuggest(ctx: Context, kind: DetectedKind, ap: AutoPrefs, prefs: Preferences, nowWall: Long) {
        val today = todayString()
        val count = suggestionsToday(prefs[PrefKeys.AUTO_SUGGEST_COUNT] ?: "", today)
        val ok = shouldSuggestTracking(kind, ap, WalkLive.isRecording, nowWall, prefs[PrefKeys.AUTO_SUGGEST_LAST_MS] ?: 0L, count, hourOfDay(nowWall))
        if (!ok || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        WalkForegroundService.createChannels(ctx)
        val open = PendingIntent.getActivity(
            ctx, 3,
            RouteSeal.put(ctx, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP), "walk_live?go=1"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, WalkForegroundService.SUGGEST_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(if (kind == DetectedKind.RUNNING) "Looks like you're running" else "Looks like you're walking"))
            .setContentText(com.holysteps.app.i18n.tr("Track it with a live map and pace coaching?"))
            .setContentIntent(open)
            .addAction(android.R.drawable.ic_menu_mapmode, com.holysteps.app.i18n.tr("Track with map"), open)
            .setAutoCancel(true)
            .setTimeoutAfter(20L * 60 * 1000)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .build()
        runCatching { com.holysteps.app.data.TeenNotify.post(ctx, WalkForegroundService.SUGGEST_NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) }
        ctx.holyDataStore.edit {
            it[PrefKeys.AUTO_SUGGEST_LAST_MS] = nowWall
            it[PrefKeys.AUTO_SUGGEST_COUNT] = bumpSuggestions(it[PrefKeys.AUTO_SUGGEST_COUNT] ?: "", today)
        }
    }

    internal fun toEvent(e: ActivityTransitionEvent, nowWall: Long): TransitionEvent? {
        val kind = when (e.activityType) {
            DetectedActivity.WALKING -> DetectedKind.WALKING
            DetectedActivity.RUNNING -> DetectedKind.RUNNING
            DetectedActivity.IN_VEHICLE -> DetectedKind.DRIVING
            DetectedActivity.ON_BICYCLE -> DetectedKind.CYCLING
            DetectedActivity.STILL -> null
            else -> return null
        }
        val enter = e.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER
        if (kind == null && !enter) return null
        // The event carries when it happened (it can arrive a little later), on the monotonic clock.
        val ageMs = ((SystemClock.elapsedRealtimeNanos() - e.elapsedRealTimeNanos) / 1_000_000L).coerceIn(0L, 6L * 3_600_000L)
        return TransitionEvent(kind, enter, nowWall - ageMs)
    }
}

class ActivityTransitionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return
        val now = System.currentTimeMillis()
        val events = result.transitionEvents.mapNotNull { ActivityDetector.toEvent(it, now) }.sortedBy { it.atMs }
        if (events.isEmpty()) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try { withTimeoutOrNull(9_000L) { ActivityDetector.process(app, events) } } finally { pending.finish() }
        }
    }
}

/** Android forgets these registrations on restart and after an update, so they are made again. */
class ActivityBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val a = intent.action
        if (a != Intent.ACTION_BOOT_COMPLETED && a != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.Default).launch {
            try { withTimeoutOrNull(9_000L) { ActivityDetector.sync(app) } } finally { pending.finish() }
        }
    }
}
