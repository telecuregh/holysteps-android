package com.holysteps.app.data

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.work.WorkManager
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Wall-clock reminder times, worked out in the phone's time zone so a reminder set for 8:00 rings at 8:00 on the
 * days the clocks change too (a day is not always 24 hours). Pure java.time, unit-tested (ReminderClockTest).
 */
object ReminderClock {
    const val DAY_MIN = 24 * 60

    /** [minuteOfDay] on [date] in [zone]. Minutes past midnight (up to 48 h) roll into the next day. In a spring-forward
     *  gap the time moves forward by the gap (2:30 becomes 3:30); in a fall-back overlap the first 1:30 is used. */
    fun at(date: LocalDate, minuteOfDay: Int, zone: ZoneId): ZonedDateTime {
        val m = minuteOfDay.coerceIn(0, 2 * DAY_MIN - 1)
        return date.plusDays((m / DAY_MIN).toLong()).atTime(m % DAY_MIN / 60, m % 60).atZone(zone)
    }

    /** The next [minuteOfDay] after [now] (plus [notBefore]): today when still ahead, else tomorrow, same wall time. */
    fun nextDaily(now: ZonedDateTime, minuteOfDay: Int, notBefore: Duration = Duration.ZERO): ZonedDateTime {
        val limit = now.plus(notBefore)
        var date = now.toLocalDate()
        while (true) {
            val c = at(date, minuteOfDay, now.zone)
            if (c.isAfter(limit)) return c
            date = date.plusDays(1)
        }
    }

    /** The next [day] at [minuteOfDay] after [now] (a week later when today's has passed). */
    fun nextWeekly(now: ZonedDateTime, day: DayOfWeek, minuteOfDay: Int): ZonedDateTime {
        var date = now.toLocalDate()
        while (date.dayOfWeek != day) date = date.plusDays(1)
        var c = at(date, minuteOfDay, now.zone)
        if (!c.isAfter(now)) c = at(date.plusDays(7), minuteOfDay, now.zone)
        return c
    }

    /** [nextDaily] from a local date-time in the phone's zone, as epoch milliseconds. */
    fun nextDailyMs(now: LocalDateTime, minuteOfDay: Int, notBefore: Duration = Duration.ZERO, zone: ZoneId = ZoneId.systemDefault()): Long =
        nextDaily(now.atZone(zone), minuteOfDay, notBefore).toInstant().toEpochMilli()
}

/**
 * Notification ids and alarm request codes, in one place so no two reminders share one (a shared id replaced the other
 * reminder's notification; a shared request code made one alarm cancel the other). Unit-tested for clashes.
 */
object ReminderIds {
    // Notification ids
    const val FAITH_DAILY = 1001
    const val MIGRAINE = 1011
    const val PERIOD_NOTICE = 1012
    const val BODY_DOSE = 1013
    const val PLAN_ENDING = 1210          // was 1201, which the wake-up alarm also used
    const val WAKE_ALARM = 1201
    const val HABIT_NUDGE = 1301
    const val SUNDAY_REFLECTION = 1605    // was 1601, which the health helper also used
    const val HEALTH_HELPER_BASE = 1601   // 1601..1604: sitting, wind-down, water
    const val LISTEN_BASE = 1700          // 1700..1702 listening slots
    const val BREATH = 1710
    const val BP_MORNING = 1801
    const val BP_EVENING = 1802
    const val STEP_MILESTONE = 1520       // one a day at most (StepMilestoneNotify)
    const val MEAL_WALK = 1521            // the optional walk-after-meals tip (MealWalk)
    const val STEP_MILESTONE_WEEKLY = 1522 // the weekly average, Sunday evening (StepMilestoneNotify)
    /** Medicines: 8000 + (id hash & 0x3ff), so 8000..9023, clear of everything else. */
    const val MED_BASE = 8000
    const val MED_SPAN = 0x400
    fun medicine(medId: String) = MED_BASE + (medId.hashCode() and (MED_SPAN - 1))

    // Alarm request codes for the fixed daily alarms (each PendingIntent also has its own action)
    const val REQ_FAITH = 3001
    const val REQ_FREEDOM = 3002
    const val REQ_DOSE = 3003
    const val REQ_DOSE_TAKEN = 3004
    const val REQ_CYCLE_NOTICE = 3008

    /** The fixed notification ids, for the clash test. */
    val FIXED_NOTIFICATIONS = listOf(FAITH_DAILY, MIGRAINE, PERIOD_NOTICE, BODY_DOSE, PLAN_ENDING, WAKE_ALARM, HABIT_NUDGE,
        SUNDAY_REFLECTION, HEALTH_HELPER_BASE, HEALTH_HELPER_BASE + 1, HEALTH_HELPER_BASE + 2, LISTEN_BASE, LISTEN_BASE + 1,
        LISTEN_BASE + 2, BREATH, BP_MORNING, BP_EVENING, STEP_MILESTONE, MEAL_WALK, STEP_MILESTONE_WEEKLY)
    val FIXED_REQUESTS = listOf(REQ_FAITH, REQ_FREEDOM, REQ_DOSE, REQ_DOSE_TAKEN, REQ_CYCLE_NOTICE)

    /** A unique address per alarm ("holysteps://med/<id>/<minute>"), so two alarms never share a PendingIntent. */
    fun alarmUri(kind: String, vararg parts: Any): String = "holysteps://$kind/" + parts.joinToString("/") { java.net.URLEncoder.encode(it.toString(), "UTF-8") }
}

/**
 * A named reminder on AlarmManager (exact when allowed, else within 10 minutes), delivered to [ReminderReceiver]. It
 * replaces the WorkManager delays these reminders used: Doze postponed those, they weren't re-armed after a time-zone
 * change, and rescheduling one from app start (REPLACE) deleted the job that had just come due.
 */
internal object JobAlarm {
    const val ACTION = "com.holysteps.app.alarm.JOB"

    private fun intent(ctx: Context, name: String) = Intent(ctx, ReminderReceiver::class.java).setAction(ACTION)
        .setData(Uri.parse(ReminderIds.alarmUri("job", name))).putExtra("job", name)

    fun set(ctx: Context, name: String, atMs: Long, extras: Map<String, String> = emptyMap()) {
        retireWork(ctx, name)
        val i = intent(ctx, name).apply { extras.forEach { (k, v) -> putExtra(k, v) } }
        val pi = PendingIntent.getBroadcast(ctx, 0, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        WomenAlarms.set(ctx, atMs, pi)
    }

    /** True while the alarm [name] is armed. */
    fun isSet(ctx: Context, name: String): Boolean =
        PendingIntent.getBroadcast(ctx, 0, intent(ctx, name), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE) != null

    fun cancel(ctx: Context, name: String) {
        retireWork(ctx, name)
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        PendingIntent.getBroadcast(ctx, 0, intent(ctx, name), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
            ?.let { runCatching { am.cancel(it); it.cancel() } }
    }

    /** A job an older version queued under the same name must not fire as well. */
    private fun retireWork(ctx: Context, name: String) { runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(name) } }

    /** Runs the reminder that came due, then arms its next time. */
    suspend fun run(ctx: Context, name: String, intent: Intent) {
        val later = { m: Long -> LocalDateTime.now().plusMinutes(m) }
        when {
            name == "nudge_steps" || name == "nudge_streak" -> {
                DayNudges.fire(ctx, intent.getStringExtra("kind") ?: if (name == "nudge_steps") "steps" else "streak")
                DayNudges.schedule(ctx, later(2))
            }
            name.startsWith(MealWalk.JOB_PREFIX) -> { MealWalk.fire(ctx); MealWalk.schedule(ctx, later(2)) }
            name == "sunday_reflection" -> { SundayReflection.fire(ctx); SundayReflection.schedule(ctx, later(5)) }
            name == "breath_break" -> { BreathAdvisor.fire(ctx); BreathAdvisor.schedule(ctx, later(5)) }
            name.startsWith("listen_") -> {
                ListenPlanner.init(ctx)
                val slot = ListenPlanner.Slot.values().firstOrNull { it.workName == name } ?: return
                ListenPlanner.fire(ctx, slot); ListenPlanner.schedule(ctx, slot, later(5))
            }
            name.startsWith("declare_") -> {
                DeclarationPlanner.init(ctx)
                val slot = DeclarationPlanner.Slot.values().firstOrNull { it.workName == name } ?: return
                DeclarationPlanner.fire(ctx, slot); DeclarationPlanner.schedule(ctx, slot, later(5))
            }
            name == "bp_am" || name == "bp_pm" -> {
                BloodPressure.init(ctx)
                BloodPressure.fire(ctx, name.removePrefix("bp_")); BloodPressure.schedule(ctx, later(5))
            }
            name == "hh_wind" -> {
                HealthHelper.init(ctx)
                runCatching { HealthHelper.windFire(ctx) }
                HealthHelper.schedule(ctx, later(2))
            }
            name == "plan_end_soon" || name == "plan_ended" ->
                PlanReminder.fire(ctx, intent.getStringExtra("ends_at")?.toLongOrNull() ?: 0L, intent.getStringExtra("kind") ?: "soon")
            name == "habit_nudge" -> {
                val key = intent.getStringExtra("key") ?: return
                Habits.init(ctx)
                if (Habits.shouldNudge(key)) HabitNudge.post(ctx, key)
                Habits.nudgeSent()
                Habits.scheduleNudge(force = true)
            }
        }
    }
}

/**
 * Each kind of reminder on its own channel, so turning one off in the phone's settings doesn't silence the others (they
 * all used to share "Daily faith reminders", a confusing name in Wellness mode). Names stay neutral: they can show in
 * the phone's settings to anyone holding it.
 */
object ReminderChannels {
    const val CYCLE_CARE = "cycle_care"
    const val SELF_CARE = "self_care"
    const val BODY_DOSE = "body_dose"
    const val RHYTHMS = "rhythms"
    const val FREEDOM = "freedom_checkin"

    fun createAll(ctx: Context) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(android.app.NotificationManager::class.java) ?: return
        fun ch(id: String, name: String, desc: String, importance: Int) = runCatching {
            nm.createNotificationChannel(android.app.NotificationChannel(id, com.holysteps.app.i18n.tr(name), importance)
                .apply { description = com.holysteps.app.i18n.tr(desc) })
        }
        ch(CYCLE_CARE, "Care reminders", "Pill, product-change and health check-in reminders, and cycle updates", android.app.NotificationManager.IMPORTANCE_HIGH)
        ch(SELF_CARE, "Self-care reminders", "Water, moving and wind-down reminders you turned on", android.app.NotificationManager.IMPORTANCE_DEFAULT)
        ch(BODY_DOSE, "Dose reminders", "Your daily dose reminder", android.app.NotificationManager.IMPORTANCE_HIGH)
        ch(RHYTHMS, "Rhythm reminders", "A nudge before something you usually do", android.app.NotificationManager.IMPORTANCE_DEFAULT)
        ch(FREEDOM, "Evening check-in", "Your evening check-in reminder", android.app.NotificationManager.IMPORTANCE_DEFAULT)
    }
}

/**
 * Period due/late notices and the menstrual-migraine heads-up, on their own daily alarm at 9:00 (they used to go out
 * only with the daily verse reminder, so turning that off or moving it silenced them). Only for women in the "I have
 * periods" stage.
 */
object CycleNotice {
    suspend fun schedule(ctx: Context) {
        val p = ctx.holyDataStore.data.first()
        val on = p[PrefKeys.USER_GENDER] == "FEMALE" && (p[PrefKeys.LIFE_STAGE] ?: LifeStage.CYCLING.name) == LifeStage.CYCLING.name
        if (on) DailyAlarm.schedule(ctx, DailyAlarm.ACTION_CYCLE_NOTICE, 9, 0) else DailyAlarm.cancel(ctx, DailyAlarm.ACTION_CYCLE_NOTICE)
    }
}

/**
 * Direct boot: after a restart and before the first unlock, the app's own storage can't be opened. The wake-up alarm's
 * settings are mirrored to device-protected storage so it can still be armed and ring then.
 */
object DirectBoot {
    fun unlocked(ctx: Context): Boolean = android.os.Build.VERSION.SDK_INT < 24 ||
        (ctx.getSystemService(android.os.UserManager::class.java)?.isUserUnlocked ?: true)

    private fun dp(ctx: Context) = (if (android.os.Build.VERSION.SDK_INT >= 24) ctx.createDeviceProtectedStorageContext() else ctx)
        .getSharedPreferences("wake_alarm_dp", Context.MODE_PRIVATE)

    fun mirrorWake(ctx: Context, s: WakeAlarmSettings) = runCatching {
        dp(ctx).edit().putBoolean("on", s.enabled).putInt("h", s.hour).putInt("m", s.minute)
            .putString("days", s.days.sorted().joinToString("")).apply()
    }

    fun wakeSettings(ctx: Context): WakeAlarmSettings? = runCatching {
        val p = dp(ctx)
        if (!p.contains("on")) return null
        WakeAlarmSettings(enabled = p.getBoolean("on", false), hour = p.getInt("h", 6).coerceIn(0, 23), minute = p.getInt("m", 30).coerceIn(0, 59),
            days = (p.getString("days", "1234567") ?: "").mapNotNull { it.digitToIntOrNull() }.filter { it in 1..7 }.toSet())
    }.getOrNull()

    /** Runs [then] once the person unlocks the phone (the process started before that). */
    fun whenUnlocked(ctx: Context, then: () -> Unit) {
        val app = ctx.applicationContext
        val r = object : android.content.BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { runCatching { app.unregisterReceiver(this) }; then() }
        }
        runCatching { app.registerReceiver(r, android.content.IntentFilter(Intent.ACTION_USER_UNLOCKED)) }
    }
}
