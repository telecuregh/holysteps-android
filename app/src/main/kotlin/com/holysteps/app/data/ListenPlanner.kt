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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * Listen, chosen for the person instead of browsed. The app picks one session for each part of the day and one for
 * each feeling, and brings the daily ones by itself at the time the person chose.
 *
 * How it decides (just-in-time adaptive support: the right session, at a time the person is open to it):
 *  - What: one session for the moment, rotating day by day and never one heard in the last several plays.
 *    The pick holds all day, so the reminder and the Listen screen always agree.
 *  - When: the person turns on Morning, Midday reset or Evening and picks a time. Once they've listened in that part
 *    of the day on at least [LEARN_MIN_DAYS] days, the reminder moves to just before when they really listen, never
 *    more than [DRIFT_MAX_MIN] minutes from the time they chose. No reminder on a day they already listened.
 *  - Need: signals the app already has (a low check-in today, the days before or during a period, a workout just
 *    done) put one fitting session first. Everything stays on the phone.
 */
object ListenPlanner {
    enum class Slot(val moment: SanctuaryMoment, val label: String, val defaultMinute: Int, val from: Int, val to: Int, val notifyTitle: String) {
        MORNING(SanctuaryMoment.MORNING, "Morning prayer", 7 * 60, 5 * 60, 11 * 60, "Your morning prayer is ready"),
        MIDDAY(SanctuaryMoment.MIDDAY, "Midday reset", 12 * 60 + 30, 11 * 60, 17 * 60, "Time for a midday reset"),
        EVENING(SanctuaryMoment.EVENING, "Evening wind-down", 20 * 60 + 30, 17 * 60, 23 * 60 + 30, "Your evening wind-down is ready");
        val workName get() = "listen_${name.lowercase()}"
        /** Wellness (Faith content off) has no prayer wording: the morning slot is "Morning calm" there. */
        fun labelFor(faith: Boolean): String = if (faith || this != MORNING) label else "Morning calm"
        fun notifyTitleFor(faith: Boolean): String = if (faith || this != MORNING) notifyTitle else "Your morning calm is ready"
    }

    data class Plan(val on: Boolean, val minute: Int)

    /** Feelings someone can name; each starts one fitting session. */
    val FEELINGS = listOf(SanctuaryMoment.ANXIOUS, SanctuaryMoment.STRENGTH, SanctuaryMoment.RELATIONSHIPS,
        SanctuaryMoment.POST_WORKOUT, SanctuaryMoment.CYCLE, SanctuaryMoment.MENOPAUSE)

    private const val PREFS = "listen_planner"
    private const val CHANNEL_ID = "listen_daily"
    const val LEARN_MIN_DAYS = 4
    const val DRIFT_MAX_MIN = 90
    private const val LEAD_MIN = 5
    private const val RECENT_KEEP = 40

    private val _plans = MutableStateFlow<Map<Slot, Plan>>(emptyMap())
    val plans: StateFlow<Map<Slot, Plan>> = _plans.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        _plans.value = Slot.values().associateWith { Plan(p.getBoolean("on_${it.name}", false), p.getInt("min_${it.name}", it.defaultMinute)) }
    }

    fun set(ctx: Context, slot: Slot, on: Boolean, minute: Int) {
        val m = minute.coerceIn(slot.from, slot.to)
        prefs(ctx).edit().putBoolean("on_${slot.name}", on).putInt("min_${slot.name}", m).apply()
        _plans.value = _plans.value + (slot to Plan(on, m))
        schedule(ctx, slot)
    }

    /** What the background reminder needs to pick like the screen does (kept fresh whenever Listen opens). */
    fun remember(ctx: Context, faith: Boolean, premiumOk: Boolean, premiumUntil: Long = Long.MAX_VALUE) {
        prefs(ctx).edit().putBoolean("faith", faith).putBoolean("premiumOk", premiumOk).putLong("premiumUntil", premiumUntil).apply()
    }

    /** Pure: the full library counts for a reminder only while the plan that opened it hasn't ended (no stale "yes"). */
    internal fun premiumStillOk(saved: Boolean, until: Long, now: Long): Boolean = saved && now < until

    /** Called when a session starts playing, so it isn't picked again soon. Declarations keep their own list. */
    fun heard(ctx: Context, journeyId: String) {
        if (journeyId.isBlank()) return
        if (Declarations.isDeclaration(journeyId)) { DeclarationPlanner.heard(ctx, journeyId); return }
        val p = prefs(ctx)
        val list = recent(ctx).filter { it != journeyId } + journeyId
        p.edit().putString("recent", list.takeLast(RECENT_KEEP).joinToString(",")).apply()
    }

    internal fun recent(ctx: Context): List<String> = prefs(ctx).getString("recent", "").orEmpty().split(",").filter { it.isNotBlank() }

    fun slotFor(hour: Int): Slot = when (hour) {
        in 5..10 -> Slot.MORNING
        in 11..16 -> Slot.MIDDAY
        else -> Slot.EVENING
    }

    private val sleepIds by lazy { (SleepLibrary.FAITH_ALL + SleepLibrary.CALM_ALL).map { it.id }.toSet() }

    /** Pure: the pick from [pool], skipping what was heard lately and rotating by [seed]. */
    fun choose(pool: List<SanctuaryJourney>, recent: List<String>, seed: Long): SanctuaryJourney? {
        if (pool.isEmpty()) return null
        val sorted = pool.sortedBy { it.id }
        val skip = recent.takeLast((sorted.size - 1).coerceAtLeast(0).coerceAtMost(12)).toSet()
        val fresh = sorted.filter { it.id !in skip }.ifEmpty { sorted }
        return fresh[Math.floorMod(seed, fresh.size.toLong()).toInt()]
    }

    private fun pool(moment: SanctuaryMoment, faith: Boolean, premiumOk: Boolean, teen: Boolean = TeenMode.isTeen): List<SanctuaryJourney> =
        poolOf(sessionsFor(if (faith) ContentMode.FAITH else ContentMode.WELLNESS), moment, premiumOk, teen)

    /**
     * Pure: the sessions a part of the day picks from. In Teen Mode only sessions a teen may open: an adult one would
     * arrive as "your morning prayer is ready" and then open the "What's in Teen Mode?" page instead.
     */
    internal fun poolOf(sessions: List<SanctuaryJourney>, moment: SanctuaryMoment, premiumOk: Boolean, teen: Boolean): List<SanctuaryJourney> {
        val all = sessions.filter { it.moment == moment && it.id !in sleepIds && (!teen || TeenProfile.allowsSession(it.id)) }
        return if (premiumOk) all else all.filter { !it.premium }.ifEmpty { all }
    }

    /** Today's session for a part of the day: picked once, then the same all day. */
    fun todayPick(ctx: Context, slot: Slot, today: LocalDate = LocalDate.now()): SanctuaryJourney? {
        val p = prefs(ctx)
        val faith = p.getBoolean("faith", true)
        val premiumOk = premiumStillOk(p.getBoolean("premiumOk", false), p.getLong("premiumUntil", Long.MAX_VALUE), PlanClock.now())
        val saved = p.getString("pick_${slot.name}", null)?.split("|")
        if (saved != null && saved.size == 2 && saved[0] == today.toString()) {
            sanctuaryJourneyById(saved[1])?.takeIf { it.moment == slot.moment && (premiumOk || !it.premium) && (!TeenMode.isTeen || TeenProfile.allowsSession(it.id)) }?.let { return it }
        }
        val j = choose(pool(slot.moment, faith, premiumOk), recent(ctx), today.toEpochDay()) ?: return null
        p.edit().putString("pick_${slot.name}", "$today|${j.id}").apply()
        return j
    }

    /** One from [pool] for today, rotating daily and skipping what was heard lately (tonight's sleep story). */
    fun pickForToday(ctx: Context, pool: List<SanctuaryJourney>, today: LocalDate = LocalDate.now()): SanctuaryJourney? =
        choose(pool, recent(ctx), today.toEpochDay())

    /** A session for a feeling, chosen fresh each time (never the one just heard). */
    fun forFeeling(ctx: Context, moment: SanctuaryMoment, faith: Boolean, premiumOk: Boolean): SanctuaryJourney? =
        choose(pool(moment, faith, premiumOk), recent(ctx), System.currentTimeMillis() / 60_000L)

    /** Whether the person already listened to something from this part of the day today. */
    fun listenedToday(slot: Slot, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        playedToday(uses, now, zone) { sessionMoment(it) == slot.moment }

    /**
     * The moment a play counts toward in this rhythm. Declarations have their own rhythm (DeclarationPlanner), so hearing
     * the morning declarations never counts as the morning session, or teaches its reminder time.
     */
    private fun sessionMoment(journeyId: String): SanctuaryMoment? =
        if (Declarations.isDeclaration(journeyId)) null else sanctuaryJourneyById(journeyId)?.moment

    /** Pure: whether a play that [counts] (given the journey id) happened today. */
    internal fun playedToday(uses: List<Habits.Use>, now: Long, zone: ZoneId, counts: (String) -> Boolean): Boolean {
        val today = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalDate()
        return uses.any { u ->
            if (!u.key.startsWith("play:")) return@any false
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            dt.toLocalDate() == today && counts(u.key.removePrefix("play:"))
        }
    }

    /** Pure: on how many days of the last 30 there was a play that [counts]. */
    internal fun playDays(uses: List<Habits.Use>, now: Long, zone: ZoneId, counts: (String) -> Boolean): Int =
        uses.filter { it.key.startsWith("play:") && it.atMs >= now - 30 * 86_400_000L && counts(it.key.removePrefix("play:")) }
            .map { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.atMs), zone).toLocalDate() }.distinct().size

    /** Today's part-of-day session if it is due on Home now (rhythm on or already a habit, not heard today), else null. */
    fun dueOnHome(ctx: Context, uses: List<Habits.Use>, now: LocalDateTime = LocalDateTime.now()): SanctuaryJourney? {
        val slot = slotFor(now.hour)
        if (now.hour * 60 + now.minute !in slot.from..slot.to) return null
        if (_plans.value.isEmpty()) init(ctx)
        val on = _plans.value[slot]?.on == true || isHabit(slot, uses)
        if (!on || listenedToday(slot, uses)) return null
        return todayPick(ctx, slot)
    }

    /** Whether this part of the day is the person's habit already: they listened in it on [LEARN_MIN_DAYS]+ days lately. */
    fun isHabit(slot: Slot, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        playDays(uses, now, zone) { sessionMoment(it) == slot.moment } >= LEARN_MIN_DAYS

    /**
     * Pure: when the reminder should come. The median minute this person starts a session for [slot] (in its part of
     * the day, last 30 days), a little before, within [DRIFT_MAX_MIN] of [chosen]; [chosen] until there's enough to learn from.
     */
    fun reminderMinute(slot: Slot, chosen: Int, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(),
                       zone: ZoneId = ZoneId.systemDefault(), momentOf: (String) -> SanctuaryMoment? = { sessionMoment(it) }): Int =
        learnedMinute(slot.from, slot.to, chosen, uses, now, zone) { momentOf(it) == slot.moment }

    /** Pure: [reminderMinute] for any rhythm: plays that [counts], started between [from] and [to] (minutes of the day). */
    fun learnedMinute(from: Int, to: Int, chosen: Int, uses: List<Habits.Use>, now: Long, zone: ZoneId, counts: (String) -> Boolean): Int {
        val firsts = HashMap<LocalDate, Int>()
        for (u in uses) {
            if (!u.key.startsWith("play:") || u.atMs < now - 30 * 86_400_000L || u.atMs > now) continue
            if (!counts(u.key.removePrefix("play:"))) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            val m = dt.hour * 60 + dt.minute
            if (m !in from..to) continue
            firsts[dt.toLocalDate()] = minOf(firsts[dt.toLocalDate()] ?: Int.MAX_VALUE, m)
        }
        if (firsts.size < LEARN_MIN_DAYS) return chosen
        val s = firsts.values.sorted()
        return (s[s.size / 2] - LEAD_MIN).coerceIn(chosen - DRIFT_MAX_MIN, chosen + DRIFT_MAX_MIN).coerceIn(from, to)
    }

    /** The session the person most likely needs right now, with the reason shown to them; null when nothing stands out. */
    fun suggestion(s: AppState, moments: List<SanctuaryMoment>, now: LocalDateTime = LocalDateTime.now()): Pair<SanctuaryMoment, String>? {
        val today = now.toLocalDate().toString()
        val check = s.checkIns.firstOrNull { it.date == today }
        if (check != null && (check.mood <= 2 || check.peace <= 2) && SanctuaryMoment.ANXIOUS in moments)
            return SanctuaryMoment.ANXIOUS to "You checked in feeling low today"
        val workedOut = s.coachLog.any { it.date == today } || today in s.programDates
        if (workedOut && now.hour >= 6 && SanctuaryMoment.POST_WORKOUT in moments)
            return SanctuaryMoment.POST_WORKOUT to "You worked out today"
        if (SanctuaryMoment.CYCLE in moments) {
            val start = s.periodStarts.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.filter { !it.isAfter(now.toLocalDate()) }.maxOrNull()
            if (start != null) {
                val day = (now.toLocalDate().toEpochDay() - start.toEpochDay()).toInt() + 1
                if (day in 1..s.user.periodLength.coerceAtLeast(1)) return SanctuaryMoment.CYCLE to "For the days of your period"
                if (CareSignals.isPremenstrual(day, s.user.cycleLength)) return SanctuaryMoment.CYCLE to "Your period is a few days away"
            }
        }
        return null
    }

    // ---- reminders ----

    fun scheduleAll(ctx: Context) { if (_plans.value.isEmpty()) init(ctx); Slot.values().forEach { schedule(ctx, it) }; BreathAdvisor.schedule(ctx) }

    fun schedule(ctx: Context, slot: Slot, now: LocalDateTime = LocalDateTime.now()) {
        val p = prefs(ctx)
        if (!p.getBoolean("on_${slot.name}", false)) { JobAlarm.cancel(ctx, slot.workName); return }
        Habits.init(ctx)
        val minute = reminderMinute(slot, p.getInt("min_${slot.name}", slot.defaultMinute), Habits.uses.value)
        enqueueReminder(ctx, slot.workName, minute, "slot", slot.name, now)
    }

    /** Arms the reminder [workName] next at [minute] of the day (today if still ahead, else tomorrow), with [key] = [value]. */
    internal fun enqueueReminder(ctx: Context, workName: String, minute: Int, key: String, value: String, now: LocalDateTime) {
        JobAlarm.set(ctx, workName, ReminderClock.nextDailyMs(now, minute), mapOf(key to value))
    }

    internal fun fire(ctx: Context, slot: Slot) {
        val p = prefs(ctx)
        val today = LocalDate.now().toString()
        if (!p.getBoolean("on_${slot.name}", false) || p.getString("sent_${slot.name}", null) == today) return
        Habits.init(ctx)
        if (listenedToday(slot, Habits.uses.value)) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        val j = todayPick(ctx, slot) ?: return
        postReminder(ctx, CHANNEL_ID, tr("Daily listening"), "Your morning, midday and evening sessions, at the times you chose",
            1700 + slot.ordinal, "sanctuary/${j.id}", tr(slot.notifyTitleFor(p.getBoolean("faith", true))), "${tr(j.title)} · ${j.minutesLabel}")
        p.edit().putString("sent_${slot.name}", today).apply()
    }

    /** Posts a daily-rhythm reminder that opens [route] when tapped (creating its channel the first time). */
    internal fun postReminder(ctx: Context, channelId: String, channelName: String, channelDescription: String, id: Int,
                              route: String, title: String, text: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(channelId, channelName, NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = channelDescription })
        val open = PendingIntent.getActivity(ctx, id,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, channelId)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open).setAutoCancel(true).build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}

class ListenReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        inputData.getString("decl")?.let { name ->
            val slot = DeclarationPlanner.Slot.values().firstOrNull { it.name == name } ?: return Result.success()
            DeclarationPlanner.fire(applicationContext, slot)
            DeclarationPlanner.schedule(applicationContext, slot, LocalDateTime.now().plusMinutes(5))
            return Result.success()
        }
        if (inputData.getString("slot") == "BREATH") {
            BreathAdvisor.fire(applicationContext)
            BreathAdvisor.schedule(applicationContext, LocalDateTime.now().plusMinutes(5))
            return Result.success()
        }
        val slot = runCatching { ListenPlanner.Slot.valueOf(inputData.getString("slot").orEmpty()) }.getOrNull() ?: return Result.success()
        ListenPlanner.fire(applicationContext, slot)
        ListenPlanner.schedule(applicationContext, slot, LocalDateTime.now().plusMinutes(5))
        return Result.success()
    }
}

/**
 * Breathing, picked for the moment instead of chosen from a list. Evidence it follows:
 *  - Long, slow exhales calm best: in a randomized trial, 5 minutes a day of exhale-focused breathing lifted mood and
 *    slowed breathing more than mindfulness meditation (Balban et al., Cell Reports Medicine 2023). So stress and a low
 *    check-in get the calming breath (in 4, out 6) for 5 minutes.
 *  - Paced breathing at about six breaths a minute eases hot flashes and helps recovery: menopause and after a workout.
 *  - 4-7-8 at night, to settle for sleep; box breathing midday, to steady focus.
 * When the person picks a different pattern in a part of the day, that choice is remembered and comes first next time.
 * An optional daily breath break arrives at the time they chose and moves toward when they usually breathe.
 */
object BreathAdvisor {
    data class Advice(val pattern: BreathPattern, val minutes: Int, val why: String)

    private const val PREFS = "breath_advisor"
    private const val WORK = "breath_break"
    private const val CHANNEL_ID = "listen_daily"
    const val DEFAULT_BREAK_MIN = 15 * 60
    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    private val _plan = MutableStateFlow(ListenPlanner.Plan(false, DEFAULT_BREAK_MIN))
    val plan: StateFlow<ListenPlanner.Plan> = _plan.asStateFlow()

    fun init(ctx: Context) { val p = prefs(ctx); _plan.value = ListenPlanner.Plan(p.getBoolean("on", false), p.getInt("min", DEFAULT_BREAK_MIN)) }

    private fun windowOf(hour: Int) = when (hour) { in 5..10 -> "morning"; in 11..16 -> "midday"; in 17..20 -> "evening"; else -> "night" }

    /** Pure: the breath for this moment, from what the app knows; null signals mean the time of day decides. */
    fun advise(hour: Int, lowCheckIn: Boolean, workedOut: Boolean, menopause: Boolean, preferred: BreathPattern?, minutes: Int): Advice = when {
        lowCheckIn -> Advice(BreathPattern.CALM, maxOf(minutes, 5), "You checked in feeling low. A long exhale calms you fastest.")
        hour >= 21 || hour < 5 -> Advice(BreathPattern.SLEEP, minutes, "Late in the day: this one helps your body settle for sleep.")
        preferred != null -> Advice(preferred, minutes, "Your usual at this time of day.")
        menopause && hour in 11..20 -> Advice(BreathPattern.PACED, minutes, "Slow, even breathing eases hot flashes.")
        workedOut -> Advice(BreathPattern.PACED, minutes, "You worked out today. Slow breathing helps you recover.")
        hour in 11..16 -> Advice(BreathPattern.BOX, minutes, "A midday reset to steady your focus.")
        hour in 17..20 -> Advice(BreathPattern.CALM, minutes, "Let the day go with a longer exhale.")
        else -> Advice(BreathPattern.PACED, minutes, "Start the day steady, about six slow breaths a minute.")
    }

    fun forNow(ctx: Context, s: AppState, now: LocalDateTime = LocalDateTime.now()): Advice {
        val p = prefs(ctx)
        val win = windowOf(now.hour)
        val preferred = p.getString("pref_$win", null)?.let { n -> BreathPattern.values().firstOrNull { it.name == n } }
        val today = now.toLocalDate().toString()
        val check = s.checkIns.firstOrNull { it.date == today }
        return advise(now.hour, check != null && (check.mood <= 2 || check.peace <= 2),
            s.coachLog.any { it.date == today } || today in s.programDates,
            s.user.gender == UserGender.FEMALE && (s.isPerimenopause() || s.isPostMenopause()),
            preferred, p.getInt("minutes", 5))
    }

    /** Remembers what the person actually started, so their own choice comes first next time. */
    fun started(ctx: Context, pattern: BreathPattern, minutes: Int, suggested: BreathPattern?, hour: Int = LocalDateTime.now().hour) {
        val e = prefs(ctx).edit().putInt("minutes", minutes)
        if (suggested != null && pattern != suggested) e.putString("pref_${windowOf(hour)}", pattern.name)
        e.apply()
    }

    fun set(ctx: Context, on: Boolean, minute: Int) {
        prefs(ctx).edit().putBoolean("on", on).putInt("min", minute.coerceIn(5 * 60, 23 * 60)).apply()
        _plan.value = ListenPlanner.Plan(on, minute.coerceIn(5 * 60, 23 * 60))
        schedule(ctx)
    }

    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val p = prefs(ctx)
        if (!p.getBoolean("on", false)) { JobAlarm.cancel(ctx, WORK); return }
        Habits.init(ctx)
        val chosen = p.getInt("min", DEFAULT_BREAK_MIN)
        // Learn from when breathing sessions really start (ids "breath_*" / "wbreath_*"), within 90 minutes of the choice.
        val firsts = HashMap<LocalDate, Int>()
        val cut = System.currentTimeMillis() - 30 * 86_400_000L
        for (u in Habits.uses.value) {
            if (u.atMs < cut || !(u.key.startsWith("play:breath_") || u.key.startsWith("play:wbreath_"))) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), ZoneId.systemDefault())
            val m = dt.hour * 60 + dt.minute
            if (kotlin.math.abs(m - chosen) > 180) continue
            firsts[dt.toLocalDate()] = minOf(firsts[dt.toLocalDate()] ?: Int.MAX_VALUE, m)
        }
        val minute = if (firsts.size < ListenPlanner.LEARN_MIN_DAYS) chosen
            else (firsts.values.sorted()[firsts.size / 2] - 5).coerceIn(chosen - ListenPlanner.DRIFT_MAX_MIN, chosen + ListenPlanner.DRIFT_MAX_MIN)
        JobAlarm.set(ctx, WORK, ReminderClock.nextDailyMs(now, minute), mapOf("slot" to "BREATH"))
    }

    internal fun fire(ctx: Context) {
        val p = prefs(ctx)
        val today = LocalDate.now()
        if (!p.getBoolean("on", false) || p.getString("sent", null) == today.toString()) return
        Habits.init(ctx)
        val breathedToday = Habits.uses.value.any { (it.key.startsWith("play:breath_") || it.key.startsWith("play:wbreath_")) &&
            LocalDateTime.ofInstant(Instant.ofEpochMilli(it.atMs), ZoneId.systemDefault()).toLocalDate() == today }
        if (breathedToday || !NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        val now = LocalDateTime.now()
        val preferred = p.getString("pref_${windowOf(now.hour)}", null)?.let { n -> BreathPattern.values().firstOrNull { it.name == n } }
        val a = advise(now.hour, false, false, false, preferred, p.getInt("minutes", 5))
        val faith = ctx.sealedPrefs("listen_planner").getBoolean("faith", true)
        val id = "${if (faith) "" else "w"}breath_${a.pattern.name.lowercase()}_${a.minutes}"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("Daily listening"), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(ctx, 1710,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "sanctuary/$id")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(tr("Time for a breath break"))
            .setContentText("${tr(a.pattern.label)} · ${a.minutes} min")
            .setContentIntent(open).setAutoCancel(true).build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, 1710, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
        p.edit().putString("sent", today.toString()).apply()
    }
}
