package com.holysteps.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/** Ledger format: "yyyy-MM-dd:steps|yyyy-MM-dd:steps". Steps recorded by the background worker, per day walked. */
internal fun parseStepLedger(raw: String): Map<String, Int> =
    raw.split("|").mapNotNull {
        val p = it.split(":")
        val n = if (p.size == 2) p[1].toIntOrNull() else null
        if (n != null && n > 0) p[0] to n else null
    }.toMap()

internal fun serializeStepLedger(map: Map<String, Int>): String =
    map.entries.sortedBy { it.key }.takeLast(14).joinToString("|") { "${it.key}:${it.value}" }

/** Largest step jump we accept between two readings (a sensor glitch or a long gap is ignored, not credited). */
internal const val MAX_STEP_JUMP = 40_000L
/**
 * A counter reading more than this far below the stored one means the phone rebooted. A smaller drop is a stale,
 * out-of-order reading from another reader (they differ by a few steps at most, a second or two of walking).
 * Kept small so a reboot right after another reboot, when the stored value is still low, is not mistaken for one.
 */
internal const val REBOOT_DROP_THRESHOLD = 100L

/** Result of comparing a new step-counter reading to the stored baseline. */
internal data class StepRead(val delta: Int, val newBaseline: Long)

/**
 * The single rule for turning a cumulative since-boot step-counter reading into new steps. Used by the app, the
 * background worker and the walk service so they can never disagree.
 *  - First reading (no baseline): set the baseline, credit nothing.
 *  - Normal: credit the difference (ignored if it is an impossible jump).
 *  - Reading slightly below the baseline: a stale reading that arrived out of order from another reader. Ignored,
 *    and the baseline is NOT lowered (lowering it would make the next reading double-count).
 *  - Reading far below the baseline: the phone rebooted and the counter restarted at 0, so the reading itself is
 *    the steps walked since boot. Credit them instead of silently losing them.
 */
internal fun readStepCounter(last: Long, total: Long): StepRead = when {
    total < 0 -> StepRead(0, last)
    last < 0 -> StepRead(0, total)
    total >= last -> {
        val d = total - last
        StepRead(if (d in 1..MAX_STEP_JUMP) d.toInt() else 0, total)
    }
    last - total <= REBOOT_DROP_THRESHOLD -> StepRead(0, last)
    else -> StepRead(if (total in 1..MAX_STEP_JUMP) total.toInt() else 0, total)
}

/**
 * Keeps step counting accurate while the app is closed. The phone's step counter is cumulative since
 * boot, so without this, everything walked while the app was closed is credited to whatever day the
 * app is next opened (an evening walk would count toward tomorrow's goal and streak). This wakes about
 * every 15 minutes, reads the counter once, and files the new steps under the day they were walked.
 * The app applies the ledger the next time it runs (see AppViewModel.drainStepLedger).
 */
object StepSyncScheduler {
    private const val WORK_NAME = "holysteps_step_sync"

    /** Idempotent: safe to call on every app start; an existing schedule is kept. */
    fun schedule(context: Context) {
        val req = PeriodicWorkRequestBuilder<StepSyncWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, req)
    }
}

/**
 * Files the steps since the stored baseline under [today] in the background ledger and advances the baseline,
 * atomically. The app drains the ledger the next time it runs. Returns the number of steps credited.
 * Steps no person could have taken are left out, and steps a machine made are taken back ([StepGuard]).
 */
internal suspend fun recordStepsToLedger(ctx: Context, total: Long, today: String): Int {
    var credited = 0
    var tookBack: Map<String, Int> = emptyMap()
    ctx.holyDataStore.edit { prefs ->
        val read = readStepCounter(prefs[PrefKeys.LAST_SENSOR_STEPS] ?: -1L, total)
        prefs[PrefKeys.LAST_SENSOR_STEPS] = read.newBaseline
        val delta = StepGuard.cap(ctx, read.delta)
        if (delta > 0) {
            val ledger = parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: "").toMutableMap()
            ledger[today] = (ledger[today] ?: 0) + delta
            prefs[PrefKeys.BG_STEP_LEDGER] = serializeStepLedger(ledger)
            credited = delta
        }
        tookBack = StepGuard.pendingClawback(ctx).also { takeBackSteps(prefs, it) }
    }
    if (tookBack.isNotEmpty()) StepGuard.clawbackDone(ctx, tookBack)
    return credited
}

/** Removes steps [StepGuard] judged machine-made from the days they were credited to. For the app, which counts on its own path. */
internal suspend fun applyStepClawback(ctx: Context) {
    val back = StepGuard.pendingClawback(ctx)
    if (back.isEmpty()) return
    ctx.holyDataStore.edit { prefs -> takeBackSteps(prefs, back) }
    StepGuard.clawbackDone(ctx, back)
}

/**
 * Takes [back] (day to steps) out of what has been counted: first from the background ledger (steps not yet in the
 * app's own count), then from the day's count in the history, today's running count and the lifetime total. A day
 * never goes below zero. Points and streaks those steps earned stay as they are.
 */
internal fun takeBackSteps(prefs: androidx.datastore.preferences.core.MutablePreferences, back: Map<String, Int>) {
    if (back.isEmpty()) return
    val ledger = parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: "").toMutableMap()
    val history = parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: "").toMutableMap()
    var fromCounted = 0L
    for ((day, n) in back) {
        var left = n
        val inLedger = minOf(left, ledger[day] ?: 0)
        if (inLedger > 0) { ledger[day] = (ledger[day] ?: 0) - inLedger; left -= inLedger }
        val inHistory = minOf(left, history[day] ?: 0)
        if (inHistory > 0) {
            history[day] = (history[day] ?: 0) - inHistory
            fromCounted += inHistory
            if (prefs[PrefKeys.LAST_STEP_DATE] == day) prefs[PrefKeys.TODAY_STEPS] = ((prefs[PrefKeys.TODAY_STEPS] ?: 0) - inHistory).coerceAtLeast(0)
        }
    }
    prefs[PrefKeys.BG_STEP_LEDGER] = serializeStepLedger(ledger.filterValues { it > 0 })
    if (fromCounted > 0) {
        prefs[PrefKeys.STEP_HISTORY] = serializeStepHistory(history)
        prefs[PrefKeys.TOTAL_STEPS] = ((prefs[PrefKeys.TOTAL_STEPS] ?: 0L) - fromCounted).coerceAtLeast(0L)
    }
}

/** The phone's cumulative step counter, read once. Null if there is no sensor, no permission, or it did not answer in time. */
internal suspend fun readStepSensorOnce(ctx: Context, timeoutMs: Long = 8_000L): Long? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
    ) return null
    val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
    val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: return null
    // The step counter delivers its latest value as soon as a listener registers.
    return withTimeoutOrNull(timeoutMs) {
        suspendCancellableCoroutine<Long> { cont ->
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    if (event == null || event.values.isEmpty()) return
                    sm.unregisterListener(this)
                    if (cont.isActive) cont.resume(event.values[0].toLong())
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            }
            sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            cont.invokeOnCancellation { sm.unregisterListener(listener) }
        }
    }
}

class StepSyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) return Result.success()
        if ((ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) == null) return Result.success()
        val total = readStepSensorOnce(ctx) ?: return Result.retry()
        recordStepsToLedger(ctx, total, todayString())
        // Walking through the Bible: a chapter the walking just opened gets a notification, even with the app closed.
        runCatching { notifyBibleWalkChapter(ctx) }
        // Step milestones (one a day at most), from the phone's own count.
        runCatching { StepMilestoneNotify.checkFromStore(ctx) }
        // Tell the server what this phone saw and, once a day, prove it is the real app on a real phone. First, so the
        // totals sent next carry the allowance and the signing key the server just gave.
        runCatching { com.holysteps.app.security.TrustReporter.report(ctx) }
        // A ring or watch (when the person allowed reading while closed): today's count, for group goals only. The
        // app credits the day itself on next open, taking the higher of phone and ring, never both.
        val ringToday = runCatching { com.holysteps.app.health.HealthSync.backgroundStepsToday(ctx) }.getOrNull()
        val anotherAccountsToday = runCatching {
            todayString() in (ctx.holyDataStore.data.first()[PrefKeys.OTHER_ACCOUNT_DAYS] ?: "").split('|')
        }.getOrDefault(true)
        val floor = if (ringToday != null && !anotherAccountsToday) ringToday.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() else 0
        // Group missions get this walking too, even while the app is closed.
        runCatching { MissionBackgroundSync.run(ctx, todayFloor = floor) }
        return Result.success()
    }
}


/**
 * When the steps since the last check open a new Walk-through-the-Bible chapter, says so once with a notification
 * that opens that chapter. Counts the day's steps the app has taken in plus those still waiting in the ledger.
 */
internal suspend fun notifyBibleWalkChapter(ctx: Context) {
    val prefs = ctx.holyDataStore.data.first()
    val start = prefs[PrefKeys.BIBLE_WALK_START] ?: ""
    if (start.isBlank()) return
    // Faith in Fitness: faith in fitness notifications only at Full, so at Light and "Fitness only" walking doesn't send
    // Bible notifications (the Bible walk is still in the Faith tab).
    if (prefs.fitnessFaith() != FitnessFaith.FULL) return
    val today = todayString()
    val inApp = if (prefs[PrefKeys.LAST_STEP_DATE] == today) prefs[PrefKeys.TODAY_STEPS] ?: 0 else 0
    val waiting = parseStepLedger(prefs[PrefKeys.BG_STEP_LEDGER] ?: "")[today] ?: 0
    val p = BibleWalk.progress(
        start, prefs[PrefKeys.BIBLE_WALK_BANKED_TO] ?: "", prefs[PrefKeys.BIBLE_WALK_BANK] ?: 0L, prefs[PrefKeys.BIBLE_WALK_READ] ?: 0,
        parseStepHistory(prefs[PrefKeys.STEP_HISTORY] ?: ""), inApp + waiting, today
    )
    val told = prefs[PrefKeys.BIBLE_WALK_NOTIFIED] ?: 0
    if (p.unlocked <= told || p.waiting <= 0) return
    ctx.holyDataStore.edit { it[PrefKeys.BIBLE_WALK_NOTIFIED] = p.unlocked }
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
    val next = p.read + 1
    val (book, ch) = BibleWalk.chapter(next)
    ReminderScheduler.ensureChannel(ctx)
    val open = android.content.Intent().setClassName(ctx, "com.holysteps.app.MainActivity")
        .putExtra("open_route", "bible?book=${android.net.Uri.encode(book.name)}&ch=$ch")
        .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
    val pi = android.app.PendingIntent.getActivity(ctx, 1017, open,
        android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
    val title = if (p.waiting > 1) "${p.waiting} chapters are ready to read" else "${BibleWalk.label(next)} is ready to read"
    val body = "You walked into ${BibleWalk.label(next)}. Tap to read it now."
    val n = androidx.core.app.NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
        .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
        .setContentTitle(com.holysteps.app.i18n.tr(title))
        .setContentText(com.holysteps.app.i18n.tr(body))
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    try { com.holysteps.app.data.TeenNotify.post(ctx, 1017, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
}
