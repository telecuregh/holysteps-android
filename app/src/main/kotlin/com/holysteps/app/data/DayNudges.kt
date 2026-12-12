package com.holysteps.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Two quiet daytime nudges, each at most once a day:
 *  - Step catch-up: well behind on steps in the afternoon, at the time this person usually walks.
 *  - Streak saver: about an hour before their usual bedtime, if the prayer (or practice) streak would break tonight.
 * Silent on the Sabbath and on rest days. The app keeps a small snapshot of today for them; nothing leaves the phone.
 */
object DayNudges {
    const val CHANNEL_ID = "day_nudges"
    private const val PREFS = "day_nudges"
    private const val WORK_STEPS = "nudge_steps"
    private const val WORK_STREAK = "nudge_streak"
    private const val ID_STEPS = 1501
    private const val ID_STREAK = 1502

    /** Behind = under this share of today's target at nudge time. */
    const val BEHIND_SHARE = 0.45
    const val STEPS_PER_MIN = 100

    data class Snapshot(
        val day: String, val steps: Int, val target: Int, val restDay: Boolean,
        val streak: Int, val prayedToday: Boolean, val faith: Boolean,
    )

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) { _enabled.value = prefs(ctx).getBoolean("enabled", true) }

    fun setEnabled(ctx: Context, on: Boolean) {
        _enabled.value = on
        prefs(ctx).edit().putBoolean("enabled", on).apply()
        schedule(ctx)
    }

    // ---- pure logic (unit tested) ----

    /** The walk to suggest, or null when not behind: (minutes, steps it would reach, reaches the target). */
    fun catchUp(s: Snapshot, steps: Int): Triple<Int, Int, Boolean>? {
        if (s.restDay || s.target <= 0 || steps >= s.target * BEHIND_SHARE) return null
        val remaining = s.target - steps
        val minutes = (((remaining + STEPS_PER_MIN - 1) / STEPS_PER_MIN + 4) / 5 * 5).coerceIn(10, 30)
        val reach = steps + minutes * STEPS_PER_MIN
        return Triple(minutes, minOf(reach, s.target), reach >= s.target)
    }

    fun catchUpText(minutes: Int, reach: Int, full: Boolean): Pair<String, String> =
        (if (full) "A $minutes-minute walk now gets you to %,d".format(reach) else "A $minutes-minute walk now puts you at %,d".format(reach)) to
            "You usually walk around this time. Tap to start."

    /** Streak saver needed: a streak alive, nothing logged today, not a rest day. */
    fun streakAtRisk(s: Snapshot, today: String): Boolean = s.day == today && s.streak > 0 && !s.prayedToday && !s.restDay

    fun streakText(s: Snapshot): Pair<String, String> =
        if (s.faith) "Your ${s.streak}-day prayer streak ends tonight" to "A 1-minute prayer keeps it going. Tap to pray."
        else "Your ${s.streak}-day practice streak ends tonight" to "A 1-minute practice keeps it going. Tap to begin."

    /** Minutes after midnight for each nudge, from what this person usually does (with gentle defaults). */
    fun stepsMinute(usualWalk: Int?): Int = (usualWalk ?: (15 * 60 + 30)).coerceIn(14 * 60, 18 * 60 + 30)
    fun streakMinute(usualNight: Int?): Int = ((usualNight ?: (22 * 60)) - 60).coerceIn(19 * 60 + 30, 22 * 60 + 30)

    // ---- wiring ----

    fun serialize(s: Snapshot) = listOf(s.day, s.steps, s.target, s.restDay, s.streak, s.prayedToday, s.faith).joinToString("|")
    fun parse(raw: String?): Snapshot? = raw?.split("|")?.takeIf { it.size == 7 }?.let {
        Snapshot(it[0], it[1].toIntOrNull() ?: return null, it[2].toIntOrNull() ?: return null, it[3] == "true",
            it[4].toIntOrNull() ?: return null, it[5] == "true", it[6] == "true")
    }

    /** The app's latest view of today. Cheap; reschedules only when the day changes. */
    fun update(ctx: Context, s: Snapshot) {
        val p = prefs(ctx)
        val old = parse(p.getString("snap", null))
        if (old == s) return
        p.edit().putString("snap", serialize(s)).apply()
        if (old?.day != s.day) schedule(ctx)
    }

    /** Plans today's (or tomorrow's) two nudges at this person's usual times. */
    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        if (!prefs(ctx).getBoolean("enabled", true)) { JobAlarm.cancel(ctx, WORK_STEPS); JobAlarm.cancel(ctx, WORK_STREAK); return }
        Habits.init(ctx)
        val uses = Habits.uses.value
        val nowMs = System.currentTimeMillis()
        val walk = Habits.usualDayMinute(uses, "route:walk_session", nowMs)
        val night = Habits.firstNightMinute(uses, nowMs)
        enqueue(ctx, WORK_STEPS, "steps", now, stepsMinute(walk))
        enqueue(ctx, WORK_STREAK, "streak", now, streakMinute(night))
    }

    /** Arms the nudge on AlarmManager at [minute] (today if more than a minute ahead, else tomorrow, same wall time). */
    private fun enqueue(ctx: Context, name: String, kind: String, now: LocalDateTime, minute: Int) {
        JobAlarm.set(ctx, name, ReminderClock.nextDailyMs(now, minute, java.time.Duration.ofMinutes(1)), mapOf("kind" to kind))
    }

    internal suspend fun fire(ctx: Context, kind: String) {
        val p = prefs(ctx)
        val today = LocalDate.now().toString()
        if (!p.getBoolean("enabled", true) || p.getString("sent_$kind", null) == today) return
        val s = parse(p.getString("snap", null)) ?: return
        // A step milestone at the same moment wins: check it first, and hold this nudge back if one is (or just was) shown.
        if (kind == "steps") runCatching { StepMilestoneNotify.checkFromStore(ctx) }
        if (StepMilestoneNotify.sameMoment(System.currentTimeMillis(), StepMilestoneNotify.lastPostedMs(ctx))) {
            p.edit().putString("sent_$kind", today).apply()
            return
        }
        when (kind) {
            "steps" -> {
                if (s.day != today) return                   // the app hasn't seen today yet: we don't know the plan
                // Steps since the app last looked, from the phone's counter.
                readStepSensorOnce(ctx, 4_000L)?.let { runCatching { recordStepsToLedger(ctx, it, today) } }
                val pending = runCatching { parseStepLedger(ctx.holyDataStore.data.first()[PrefKeys.BG_STEP_LEDGER] ?: "")[today] ?: 0 }.getOrDefault(0)
                val (min, reach, full) = catchUp(s, s.steps + pending) ?: return
                val (t, b) = catchUpText(min, reach, full)
                post(ctx, ID_STEPS, t, b, "walk_session")
            }
            "streak" -> {
                // The app hasn't been opened today, so its snapshot is yesterday's: read the streak from what's saved.
                val now = if (s.day == today) s else {
                    val p0 = ctx.holyDataStore.data.first()
                    val last = p0[PrefKeys.LAST_PRAYER_DATE] ?: ""
                    val alive = last == today || runCatching { java.time.LocalDate.parse(last).plusDays(1).toString() == today }.getOrDefault(false)
                    s.copy(day = today, streak = if (alive) p0[PrefKeys.PRAYER_STREAK] ?: 0 else 0, prayedToday = last == today,
                        restDay = DayPlan.isSabbath(today, p0[PrefKeys.SABBATH_DAY] ?: 0), faith = p0.contentMode().isFaith)
                }
                if (!streakAtRisk(now, today)) return
                val (t, b) = streakText(now)
                post(ctx, ID_STREAK, t, b, "faith")
            }
        }
        p.edit().putString("sent_$kind", today).apply()
    }

    /**
     * A step milestone was just shown ([StepMilestoneNotify]): a step or streak nudge posted at the same moment is
     * taken down, so the two never show together (the milestone wins).
     */
    fun yieldTo(ctx: Context, milestoneMs: Long) {
        val p = prefs(ctx)
        for ((id, key) in listOf(ID_STEPS to "posted_steps", ID_STREAK to "posted_streak")) {
            val at = p.getLong(key, 0L).takeIf { it > 0 }
            if (StepMilestoneNotify.sameMoment(at, milestoneMs)) runCatching { NotificationManagerCompat.from(ctx).cancel(id) }
        }
    }

    private fun post(ctx: Context, id: Int, title: String, body: String, route: String) {
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        prefs(ctx).edit().putLong(if (id == ID_STEPS) "posted_steps" else "posted_streak", System.currentTimeMillis()).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Step and streak nudges"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "One step catch-up and one streak reminder a day at most" })
        val open = PendingIntent.getActivity(ctx, id,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(com.holysteps.app.i18n.tr(title)).setContentText(com.holysteps.app.i18n.tr(body))
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(3 * 3_600_000L).build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}

class DayNudgeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val kind = inputData.getString("kind") ?: return Result.success()
        DayNudges.fire(applicationContext, kind)
        DayNudges.schedule(applicationContext, LocalDateTime.now().plusMinutes(2))   // the same one, tomorrow
        return Result.success()
    }
}
