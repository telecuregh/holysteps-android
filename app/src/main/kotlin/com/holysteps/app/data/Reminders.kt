package com.holysteps.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.datastore.preferences.core.edit
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

/** Minute of the hour a reminder fires at (Midday is 12:30). */
internal val ReminderTime.minute: Int get() = if (this == ReminderTime.MIDDAY) 30 else 0

/** The next wall-clock moment [hour]:[minute] occurs strictly after [nowMs] in [zone]. */
internal fun nextTriggerMillis(nowMs: Long, hour: Int, minute: Int, zone: TimeZone = TimeZone.getDefault()): Long {
    val now = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
    val next = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
    }
    return next.timeInMillis
}

/**
 * Daily reminders use AlarmManager.setAndAllowWhileIdle, which Android delivers even in Doze (deep sleep), instead
 * of a WorkManager delay, which Doze postpones until the phone is next used. Each firing re-arms the next day, and
 * [ReminderReceiver] re-arms everything after a reboot, an app update, or a clock or time-zone change.
 */
internal object DailyAlarm {
    const val ACTION_FAITH = "com.holysteps.app.alarm.FAITH"
    const val ACTION_FREEDOM = "com.holysteps.app.alarm.FREEDOM"
    /** Body & energy daily dose reminder. */
    const val ACTION_DOSE = "com.holysteps.app.alarm.DOSE"
    /** The reminder's "Taken" button (not an alarm). */
    const val ACTION_DOSE_TAKEN = "com.holysteps.app.alarm.DOSE_TAKEN"
    /** Period due/late and the migraine heads-up, on their own daily alarm (they used to ride on the verse reminder). */
    const val ACTION_CYCLE_NOTICE = "com.holysteps.app.alarm.CYCLE_NOTICE"

    private fun pending(ctx: Context, action: String): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, when (action) { ACTION_FAITH -> ReminderIds.REQ_FAITH; ACTION_DOSE -> ReminderIds.REQ_DOSE
                ACTION_CYCLE_NOTICE -> ReminderIds.REQ_CYCLE_NOTICE; else -> ReminderIds.REQ_FREEDOM },
            Intent(ctx, ReminderReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** Exact when allowed, else within 10 minutes (an inexact alarm can come an hour late, too late for a dose). */
    fun schedule(ctx: Context, action: String, hour: Int, minute: Int) {
        val at = nextTriggerMillis(System.currentTimeMillis(), hour, minute)
        WomenAlarms.set(ctx, at, pending(ctx, action))
    }

    fun cancel(ctx: Context, action: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        runCatching { am.cancel(pending(ctx, action)) }
    }
}

/** Schedules one daily reminder at the user's chosen time. */
object ReminderScheduler {
    private const val LEGACY_WORK_NAME = "holysteps_daily_reminder"
    const val CHANNEL_ID = "daily_faith"

    fun schedule(context: Context, time: ReminderTime) {
        // Older versions used WorkManager; retire any pending job so the reminder never fires twice.
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(LEGACY_WORK_NAME) }
        if (time == ReminderTime.OFF) {
            DailyAlarm.cancel(context, DailyAlarm.ACTION_FAITH)
            return
        }
        DailyAlarm.schedule(context, DailyAlarm.ACTION_FAITH, time.hour, time.minute)
    }

    /** Creates the channel, or refreshes its name and description, so the system settings match the user's mode. */
    fun ensureChannel(context: Context, faith: Boolean = true) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java)
            val name = if (faith) "Daily faith reminders" else "Daily reminders"
            val desc = if (faith) "Your daily prayer, verse and streak reminder" else "Your daily reflection and streak reminder"
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr(name), NotificationManager.IMPORTANCE_DEFAULT).apply { description = desc }
            )
        }
    }
}

/** Reads the saved reminder choice. */
private suspend fun savedReminderTime(ctx: Context): ReminderTime {
    val prefs = ctx.holyDataStore.data.first()
    return try {
        ReminderTime.valueOf(prefs[PrefKeys.REMINDER_TIME] ?: ReminderTime.MORNING.name)
    } catch (_: Exception) { ReminderTime.MORNING }
}

/** Posts today's faith reminder if the user has reminders on. Returns the saved choice. */
internal suspend fun postFaithReminder(ctx: Context): ReminderTime {
    val prefs = ctx.holyDataStore.data.first()
    val today = todayString()
    val reminder = savedReminderTime(ctx)
    if (reminder == ReminderTime.OFF) return reminder

    val name   = (prefs[PrefKeys.USER_NAME] ?: "").ifBlank { "friend" }
    val streak = prefs[PrefKeys.PRAYER_STREAK] ?: 0
    val lastPrayer = prefs[PrefKeys.LAST_PRAYER_DATE] ?: ""
    val prayedToday = lastPrayer == today
    val faith = prefs.contentMode().isFaith
    val dayOfYear = Calendar.getInstance().get(Calendar.DAY_OF_YEAR)
    val verse = DailyVerseText.resolve(ctx, (prefs[PrefKeys.BIBLE_TRANSLATION] ?: "").ifBlank { "KJV" }, DAILY_VERSES[dayOfYear % DAILY_VERSES.size])
    val thought = reflectionOfTheDay(dayOfYear).thought

    // A season walk (Advent's Walk to Bethlehem) on one of its days: today's reading is the reminder.
    val season = if (faith) SeasonWalks.current(today, prefs[PrefKeys.FAITH_TRADITION] == FaithTradition.ORTHODOX.name)?.takeIf { it.dayNumber(today) in 1..it.dayCount } else null
    val seasonDay = season?.days?.getOrNull(season.dayNumber(today) - 1)
    // The Sabbath: no streak nudges, only rest.
    val sabbath = DayPlan.isSabbath(today, prefs[PrefKeys.SABBATH_DAY] ?: 0)
    val (title, body) = if (sabbath && season == null)
        (if (faith) "A day of rest 🕊️" to "Your streaks are resting today too. “Come unto me, all ye that labour and are heavy laden, and I will give you rest.” Matthew 11:28"
         else "A day of rest 🌿" to "Your streaks are resting today too. Do what restores you.")
    else if (season != null && seasonDay != null)
        "Day ${season.dayNumber(today)} of ${season.title} ${season.emoji}" to "Today: ${seasonDay.title}. “${seasonDay.verse}” ${seasonDay.reference}"
    else if (faith) when {
        prayedToday ->
            "You showed up today, $name 🙌" to "\"${verse.text}\" — ${verse.reference}"
        streak >= 2 && daysBetween(lastPrayer, today) == 1 && !TeenMode.isTeen ->
            "Keep your $streak-day streak alive 🔥" to "A short prayer keeps it going. \"${verse.text}\""
        else ->
            "Good to see you, $name 🙏" to "Today's verse: \"${verse.text}\" — ${verse.reference}"
    } else when {
        prayedToday ->
            "You showed up today, $name 🙌" to "\"$thought\""
        streak >= 2 && daysBetween(lastPrayer, today) == 1 && !TeenMode.isTeen ->
            "Keep your $streak-day streak alive 🔥" to "One small daily practice keeps it going. \"$thought\""
        else ->
            "Good to see you, $name 👋" to "Today's reflection: \"$thought\""
    }

    ReminderScheduler.ensureChannel(ctx, faith)
    val canPost = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (canPost) {
        val launch = (ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?: Intent().setClassName(ctx, "com.holysteps.app.MainActivity"))
            .apply { if (season != null) putExtra("open_route", "season/${season.id}") }
        val pi = PendingIntent.getActivity(
            ctx, 0, launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, 1001, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
    return reminder
}

/**
 * Period notices, as Flo and Clue send them: "may start in about 2 days" before it's due, and once when it is
 * 3 days late. Sent with the daily reminder (only when reminders are on), at most once each per cycle, never for an
 * irregular cycle (the dates would be noise) or outside the "I have periods" stage. On the lock screen the text is
 * hidden behind a plain "HolySteps reminder", since a period date is private.
 */
internal suspend fun postPeriodNotice(ctx: Context) {
    val prefs = ctx.holyDataStore.data.first()
    // No dates are guessed while predictions are paused or the cycle goal pauses them.
    if (prefs[PrefKeys.PREDICTIONS_PAUSED] == true || PregnancyLoss.pausing) return
    if (prefs[PrefKeys.USER_GENDER] != "FEMALE") return
    if ((prefs[PrefKeys.LIFE_STAGE] ?: LifeStage.CYCLING.name) != LifeStage.CYCLING.name) return
    if (prefs[PrefKeys.CYCLE_REGULARITY] == CycleRegularity.IRREGULAR.name) return
    val last = prefs[PrefKeys.LAST_PERIOD] ?: return
    if (last.length != 10) return
    val cycleLength = prefs[PrefKeys.CYCLE_LENGTH] ?: 28
    val today = todayString()
    val due = runCatching { SeasonDates.plusDays(last, cycleLength) }.getOrNull() ?: return
    val toDue = daysBetween(today, due)
    val late = CycleSigns.daysLate(last, cycleLength, today)
    val (key, title, body) = when {
        toDue == 2 -> Triple("due:$due", "Cycle update 🌸", "Your period may start in about 2 days.")
        late == 3 -> Triple("late:$due", "Cycle update 🌸",
            "Your period is 3 days late. Log it in HolySteps when it starts. If there's a chance you're pregnant, a home pregnancy test can give a reliable result now.")
        else -> return
    }
    if (prefs[PrefKeys.PERIOD_NOTICE] == key) return
    val canPost = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (!canPost) return
    ReminderChannels.createAll(ctx)
    val launch = (ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        ?: Intent().setClassName(ctx, "com.holysteps.app.MainActivity")).apply { putExtra("open_route", "cycle") }
    val pi = PendingIntent.getActivity(
        ctx, 3, launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val hidden = NotificationCompat.Builder(ctx, ReminderChannels.CYCLE_CARE)
        .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
        .setContentTitle(com.holysteps.app.i18n.tr("HolySteps reminder"))
        .build()
    val n = NotificationCompat.Builder(ctx, ReminderChannels.CYCLE_CARE)
        .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
        .setContentTitle(com.holysteps.app.i18n.tr(title))
        .setContentText(com.holysteps.app.i18n.tr(body))
        .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(hidden)
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    try {
        com.holysteps.app.data.TeenNotify.post(ctx, 1012, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT)
        ctx.holyDataStore.edit { it[PrefKeys.PERIOD_NOTICE] = key }
    } catch (_: SecurityException) { }
}

/**
 * A heads-up 1–2 days before the period window, for someone whose headache log shows menstrual migraine.
 * Sent with the daily reminder (and only when reminders are on), at most once per cycle window.
 */
internal suspend fun postMigraineHeadsUp(ctx: Context) {
    val prefs = ctx.holyDataStore.data.first()
    val today = todayString()
    val starts = (prefs[PrefKeys.PERIOD_STARTS] ?: "").split("|").filter { it.length == 10 }.sorted()
    val cycleLength = prefs[PrefKeys.CYCLE_LENGTH] ?: 28
    val summary = MenstrualMigraine.summarize(MenstrualMigraine.parse(prefs[PrefKeys.HEADACHE_LOG]), starts, cycleLength, today)
    val days = MenstrualMigraine.daysToWindow(summary, starts, cycleLength, null, today) ?: return
    if (days !in 1..2) return
    val last = prefs[PrefKeys.MM_HEADSUP_DATE] ?: ""
    if (last.isNotBlank() && daysBetween(last, today) in 0..7) return
    val body = MenstrualMigraine.headsUp(days, prefs.contentMode().isFaith) ?: return
    val canPost = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    if (!canPost) return
    ReminderChannels.createAll(ctx)
    val launch = (ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
        ?: Intent().setClassName(ctx, "com.holysteps.app.MainActivity")).apply { putExtra("open_route", "cycle") }
    val pi = PendingIntent.getActivity(
        ctx, 2, launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    val n = NotificationCompat.Builder(ctx, ReminderChannels.CYCLE_CARE)
        .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
        .setContentTitle(com.holysteps.app.i18n.tr("Migraine heads-up 🧠"))
        .setContentText(com.holysteps.app.i18n.tr(body))
        .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
        .setContentIntent(pi)
        .setAutoCancel(true)
        .build()
    try {
        com.holysteps.app.data.TeenNotify.post(ctx, 1011, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER)
        ctx.holyDataStore.edit { it[PrefKeys.MM_HEADSUP_DATE] = today }
    } catch (_: SecurityException) { }
}

/** Receives the daily alarms, and re-arms them after anything that clears or shifts alarms. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val app = context.applicationContext
        // Before the first unlock after a restart only the wake-up alarm can be armed (BOOT_COMPLETED does the rest).
        if (!DirectBoot.unlocked(app)) {
            if (action == "android.intent.action.LOCKED_BOOT_COMPLETED") DirectBoot.wakeSettings(app)?.let { WakeAlarm.schedule(app, it) }
            return
        }
        if (action == "android.intent.action.LOCKED_BOOT_COMPLETED") return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                when (action) {
                    // Tomorrow's is armed first, so a failure while posting never costs the next one.
                    DailyAlarm.ACTION_FAITH -> {
                        ReminderScheduler.schedule(app, savedReminderTime(app))
                        try { postFaithReminder(app) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                    }
                    DailyAlarm.ACTION_CYCLE_NOTICE -> {
                        CycleNotice.schedule(app)
                        try { postMigraineHeadsUp(app) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                        try { postPeriodNotice(app) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
                    }
                    JobAlarm.ACTION -> JobAlarm.run(app, intent.getStringExtra("job") ?: "", intent)
                    DailyAlarm.ACTION_FREEDOM -> runFreedomCheckInReminder(app)
                    DailyAlarm.ACTION_DOSE -> BodyDose.fire(app)
                    DailyAlarm.ACTION_DOSE_TAKEN -> BodyDose.taken(app)
                    BabyFeedReminder.ACTION -> BabyFeedReminder.fire(app)
                    FastAlarm.ACTION -> FastAlarm.fire(app)
                    SermonWeek.ACTION -> SermonWeek.fire(app)
                    MedAlarm.ACTION_FIRE -> MedAlarm.fire(app, intent.getStringExtra("med") ?: "", intent.getIntExtra("min", -1))
                    MedAlarm.ACTION_TAKEN -> MedAlarm.taken(app, intent.getStringExtra("med") ?: "")
                    SelfCareReminders.ACTION_FIRE -> SelfCareReminders.fire(app, intent.getStringExtra("kind") ?: "")
                    SelfCareReminders.ACTION_DRANK -> SelfCareReminders.drank(app)
                    Rhythms.ACTION_FIRE -> Rhythms.fire(app, intent.getStringExtra("id") ?: "")
                    PeriodCare.ACTION -> PeriodCare.fire(app, intent.getStringExtra("p") ?: "")
                    PeriodCare.ACTION_DONE -> PeriodCare.done(app, intent.getStringExtra("p") ?: "")
                    PeriodCare.ACTION_MAX -> PeriodCare.fireMax(app, intent.getStringExtra("p") ?: "")
                    BirthControl.ACTION -> BirthControl.fire(app, follow = false)
                    BirthControl.ACTION_FOLLOW -> BirthControl.fire(app, follow = true)
                    BirthControl.ACTION_TAKEN -> BirthControl.markTaken(app)
                    BirthControl.ACTION_DONE_TASK -> BirthControl.doneTask(app)
                    MenCare.ACTION -> MenCare.fire(app)
                    Rhythms.ACTION_STOP -> { val id = intent.getStringExtra("id") ?: ""; Rhythms.stopReminder(app, id)
                        androidx.core.app.NotificationManagerCompat.from(app).cancel(2200 + Math.floorMod(id.hashCode(), 90)) }
                    else -> ReminderRearm.all(app)   // boot, app update, clock or time-zone change, exact-alarm permission

                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }
}

/**
 * Arms every reminder again from what's saved. Run after anything that can clear or shift alarms: a reboot, an app
 * update, a clock or time-zone change, the exact-alarm permission changing, a force-stop or deep sleep (so also at
 * every app start), and a restore.
 */
object ReminderRearm {
    suspend fun all(app: Context) {
        // Each on its own: right after a restart one store can briefly fail to open (the Keystore is still starting),
        // and that must never cost the medicine reminders or the wake-up alarm.
        suspend fun step(work: suspend () -> Unit) { try { work() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { } }
        step { WakeAlarm.rearm(app) }
        step { MedAlarm.rearm(app) }
        step { BodyDose.rearm(app) }
        step { SelfCareReminders.rearm(app) }
        step { Rhythms.rearm(app) }
        step { PeriodCare.rearm(app) }
        step { BirthControl.rearm(app) }
        step { MenCare.rearm(app) }
        step { ReminderScheduler.schedule(app, savedReminderTime(app)) }
        step { CycleNotice.schedule(app) }
        step { rearmFreedomReminder(app) }
        step { HealthHelper.init(app); HealthHelper.schedule(app) }
        step { BabyFeedReminder.reschedule(app, BabyStore.current(app)) }
        step { FastAlarm.rearm(app) }
        step { SermonWeek.schedule(app) }
        step { ScriptureWidget.rearm(app) }
        step { DayNudges.init(app); DayNudges.schedule(app) }
        step { MealWalk.init(app); MealWalk.schedule(app) }
        step { SundayReflection.init(app); SundayReflection.schedule(app) }
        step { ListenPlanner.init(app); ListenPlanner.scheduleAll(app) }
        step { DeclarationPlanner.init(app); DeclarationPlanner.scheduleAll(app) }
        step { BloodPressure.init(app); BloodPressure.schedule(app) }
        step { Habits.init(app); Habits.scheduleNudge(force = true) }
        step { PlanReminder.rearm(app) }
        step { com.holysteps.app.blocker.SiteBlocker.onBoot(app) }
    }
}

private suspend fun rearmFreedomReminder(ctx: Context) {
    val s = withContext(Dispatchers.IO) { FreedomStore.readNow(ctx) }
    FreedomReminder.schedule(ctx, if (s.isSetUp) s.reminderHour else -1)
}

/** Posts the Freedom evening check-in prompt if a check-in is still open today, then arms tomorrow's. */
internal suspend fun runFreedomCheckInReminder(ctx: Context) {
    val s = withContext(Dispatchers.IO) { FreedomStore.readNow(ctx) }
    if (!s.isSetUp || s.reminderHour !in 0..23) return
    val today = todayString()
    if (s.struggles.any { s.checkInFor(it.id, today) == null }) FreedomReminder.post(ctx)
    FreedomReminder.schedule(ctx, s.reminderHour)
}

/**
 * Kept so a job queued by an older version still runs cleanly after an update: it posts the reminder and hands
 * over to the alarm. New schedules never use WorkManager.
 */
class ReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val reminder = postFaithReminder(applicationContext)
        postMigraineHeadsUp(applicationContext)
        postPeriodNotice(applicationContext)
        if (reminder != ReminderTime.OFF) DailyAlarm.schedule(applicationContext, DailyAlarm.ACTION_FAITH, reminder.hour, reminder.minute)
        return Result.success()
    }
}


/**
 * The Body & energy daily dose reminder. The notification never names a condition or a medicine (it can show on the
 * lock screen): it only says it's time for the daily dose, with a "Taken" button that logs it.
 */
internal object BodyDose {
    private const val NOTIFICATION_ID = ReminderIds.BODY_DOSE

    /** Records today's dose as taken or not in the Body & energy log, keeping the rest of the day's entry. */
    fun mark(p: androidx.datastore.preferences.core.MutablePreferences, date: String, taken: Boolean) {
        val days = BodyEnergy.parse(p[PrefKeys.BODY_DAYS])
        val day = days.lastOrNull { it.date == date } ?: BodyEnergy.Day(date)
        p[PrefKeys.BODY_DAYS] = BodyEnergy.serialize(days.filter { it.date != date } + day.copy(dose = taken))
    }

    private suspend fun time(ctx: Context): Pair<Int, Int>? {
        val prefs = ctx.holyDataStore.data.first()
        if (BodyEnergy.Condition.THYROID !in BodyEnergy.parseConditions(prefs[PrefKeys.BODY_CONDITIONS])) return null
        return BodyEnergy.parseTime(prefs[PrefKeys.BODY_DOSE_TIME])
    }

    suspend fun rearm(ctx: Context) {
        val t = time(ctx)
        if (t == null) DailyAlarm.cancel(ctx, DailyAlarm.ACTION_DOSE) else DailyAlarm.schedule(ctx, DailyAlarm.ACTION_DOSE, t.first, t.second)
    }

    /** Arms tomorrow's first, then posts the reminder unless today's dose is already logged. */
    suspend fun fire(ctx: Context) {
        val t = time(ctx) ?: return
        DailyAlarm.schedule(ctx, DailyAlarm.ACTION_DOSE, t.first, t.second)
        val prefs = ctx.holyDataStore.data.first()
        val today = todayString()
        val logged = BodyEnergy.parse(prefs[PrefKeys.BODY_DAYS]).lastOrNull { it.date == today }?.dose == true
        try { if (!logged) post(ctx, prefs.contentMode().isFaith) } catch (_: Exception) { }
    }

    suspend fun taken(ctx: Context) {
        ctx.holyDataStore.edit { mark(it, todayString(), true) }
        NotificationManagerCompat.from(ctx).cancel(NOTIFICATION_ID)
    }

    private fun post(ctx: Context, faith: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderChannels.createAll(ctx)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(ctx, 1013,
            Intent(ctx, com.holysteps.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", "body"), flags)
        val taken = PendingIntent.getBroadcast(ctx, 3004, Intent(ctx, ReminderReceiver::class.java).setAction(DailyAlarm.ACTION_DOSE_TAKEN), flags)
        val n = NotificationCompat.Builder(ctx, ReminderChannels.BODY_DOSE)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Time for your daily dose 💊"))
            .setContentText(com.holysteps.app.i18n.tr("Tap Taken once you've had it."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(0, com.holysteps.app.i18n.tr("Taken"), taken)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}
