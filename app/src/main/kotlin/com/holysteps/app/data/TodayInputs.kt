package com.holysteps.app.data

import java.time.LocalDate
import java.util.TimeZone

/**
 * Where the Today card's inputs come from: only what the app already keeps on this phone. Nothing new is read, asked
 * for or sent.
 *
 *  - walking minutes: the finished walks ([AppState.walkRecords], WalkStore.kt / WalkRecorder), time actually walking;
 *  - a reading in progress: the year's Bible reading (BIBLE_DAY) or the devotional plan under way;
 *  - cycle phase: only from the dates she logged (her last period start with her cycle and period lengths), for a woman
 *    who uses Cycle and has not paused predictions. No heart rate, HRV, breathing rate or temperature is read for the card;
 *    in Teen Mode from the teen's own period log (TeenLocal), and only once the teen health guides are signed off;
 *  - last night's sleep: the ring or watch night already read through Health Connect ([AppState.health]); the phone's
 *    own sleep estimate is not used;
 *  - mode, Teen Mode, Kids Profile: [ContentMode], [TeenMode], [KidsMode];
 *  - access: the one entitlement gate ([runningPlans], which a running free week fills) and [FreeWeek].
 */
object TodayInputs {
    /** The Bible-in-a-year plan's id in ReadingPlans. */
    const val YEAR_PLAN_ID = "bible_365"

    /** Minutes actually walked on each of [dates] (oldest first), from finished walks. A day with none is 0. */
    fun walkMinutes(records: List<WalkRecord>, dates: List<String>, tz: TimeZone = TimeZone.getDefault()): List<Double> {
        val byDay = HashMap<String, Int>()
        for (r in records) { val d = recordDate(r, tz); if (d in dates) byDay[d] = (byDay[d] ?: 0) + r.movingSec }
        return dates.map { (byDay[it] ?: 0) / 60.0 }
    }

    /** The 7 days before [today], oldest first: the day's target is set from finished days, so it doesn't move while the person walks. */
    fun last7(today: String): List<String> = lastNDates(shiftDate(today, -1), 7)

    /** Pure: the account had a free week and it is over ([trialUsedAt] is when it started; 0 = never). */
    fun freeWeekEnded(trialUsedAt: Long, running: Boolean, now: Long): Boolean =
        trialUsedAt > 0L && !running && now >= trialUsedAt + WebStore.TRIAL_DAYS * WebStore.DAY_MS

    /** Pure: the reading under way. The year's Bible reading once it has been started, else a devotional plan under way. */
    fun reading(bibleDay: Int, bibleReadToday: Boolean, devotionalPlanId: String, devotionalDay: Int, devotionalReadToday: Boolean,
                devotionalDays: Int): TodayPlan.Reading? {
        // Each counter is the next day to read, so once today's is done the card keeps showing today's day.
        if (bibleDay > 1 || bibleReadToday) return TodayPlan.Reading("plan", YEAR_PLAN_ID, (if (bibleReadToday) bibleDay - 1 else bibleDay).coerceAtLeast(1))
        val day = (if (devotionalReadToday) devotionalDay - 1 else devotionalDay).coerceAtLeast(1)
        if ((devotionalDay > 1 || devotionalReadToday) && devotionalPlanId.isNotBlank() && day <= devotionalDays) return TodayPlan.Reading("devotional", devotionalPlanId, day)
        return null
    }

    /** Pure: a teen's phase from her own period log, or null with nothing logged or past her usual length (not guessed). */
    fun teenPhase(starts: List<LocalDate>, notYet: Boolean, hormonal: Boolean, today: LocalDate): String? {
        val s = TeenCycleHero.state(starts, notYet, today) as? TeenCycleHero.State.Day ?: return null
        if (s.beyond) return null
        return CycleModel.phase(s.day, TeenCycleHero.PERIOD_DAYS, s.length, hormonal = hormonal).name.lowercase()
    }

    /**
     * Pure: the phase from logged dates alone: the day counted from the last logged period start, against her own
     * period and cycle lengths. Null with no date, a date in the future, or past her usual length (never guessed).
     */
    fun loggedPhase(lastPeriodStart: String, periodLength: Int, cycleLength: Int, today: String, hormonal: Boolean = false): String? {
        if (lastPeriodStart.length != 10) return null
        val day = runCatching { SeasonDates.daysBetween(lastPeriodStart, today) + 1 }.getOrNull() ?: return null
        val len = cycleLength.coerceIn(15, 90)
        if (day < 1 || day > len) return null
        return CycleModel.phase(day, periodLength.coerceIn(1, 14), len, hormonal = hormonal).name.lowercase()
    }

    /** "advent" or "lent" while that season's walk runs, else null. */
    fun season(today: String): String? = runCatching {
        SeasonWalks.current(today)?.id?.let { id -> listOf("advent", "lent").firstOrNull { id.startsWith(it) } }
    }.getOrNull()
}

/**
 * The phase to give the card for a grown-up: only when she uses Cycle, and only from the dates she logged
 * ([TodayInputs.loggedPhase]). The app's forecast (which may use a temperature shift) is deliberately not used here.
 */
fun AppState.todayCyclePhase(today: String = todayString()): String? =
    if (hasCycleData() && !user.cycleGoal.pausesPredictions) TodayInputs.loggedPhase(user.lastPeriodStart, user.periodLength, user.cycleLength, today, CycleModel.hormonal(birthControl)) else null

/** Minutes actually walked today, for the walk step ticking itself. */
fun AppState.todayWalkedMinutesOrZero(today: String = todayString()): Double = runCatching { todayWalkedMinutes(today) }.getOrDefault(0.0)

fun AppState.todayWalkedMinutes(today: String = todayString()): Double = TodayInputs.walkMinutes(walkRecords, listOf(today)).first()

/**
 * Everything [TodayPlan.buildToday] needs, from this phone. [teenPhase] is the teen's own phase (TodayInputs.teenPhase,
 * read by the screen from TeenLocal); in Teen Mode cycle and sleep tips wait for the health-guide sign-off
 * ([teenGuides]), as the teen health guides do.
 */
fun AppState.todayInput(
    today: String = todayString(),
    now: Long = PlanClock.now(),
    teen: Boolean = TeenMode.isTeen,
    kids: Boolean = KidsMode.active,
    teenPhase: String? = null,
    teenGuides: Boolean = TeenMode.healthGuidesSignedOff,
    devotionalDays: Int = Int.MAX_VALUE,
    wallNow: Long = System.currentTimeMillis(),
): TodayPlan.Input {
    val running = FreeWeek.runningEnd(user, now) > 0L && !EntitlementGate.closed
    val bodyTips = !teen || teenGuides
    return TodayPlan.Input(
        date = today,
        dayOfYear = runCatching { LocalDate.parse(today).dayOfYear }.getOrDefault(1),
        mode = if (user.contentMode.isFaith) TodayPlan.MODE_FAITH else TodayPlan.MODE_WELLNESS,
        teen = teen,
        kids = kids,
        access = user.runningPlans(now).map { it.key }.toSet(),
        freeWeek = running,
        // With the gate closed (a changed copy, an overdue check-in) nobody is told to buy what they may already have.
        freeWeekEnded = !EntitlementGate.closed && TodayInputs.freeWeekEnded(user.trialUsedAt, running, now),
        walkMinutesLast7 = TodayInputs.walkMinutes(walkRecords, TodayInputs.last7(today)),
        readingInProgress = if (!user.contentMode.isFaith) null else
            TodayInputs.reading(bibleReadingDay, bibleReadToday, activeDevotionalPlanId, devotionalDay, devotionalReadToday, devotionalDays),
        cyclePhase = if (!bodyTips) null else if (teen) teenPhase else todayCyclePhase(today),
        // Last night's only: a night that ended more than a day and a half ago says nothing about today.
        sleepHours = if (!bodyTips) null else health?.sleep?.takeIf { it.minutes > 0 && wallNow - it.endMs < 36 * 3_600_000L }?.let { it.minutes / 60.0 },
        season = TodayInputs.season(today),
        female = user.gender == UserGender.FEMALE,
    )
}
