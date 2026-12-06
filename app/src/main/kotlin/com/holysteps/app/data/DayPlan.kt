package com.holysteps.app.data

import com.holysteps.app.health.HealthSnapshot
import kotlin.math.roundToInt

/**
 * The parts of the day every screen and every streak share, so they never disagree: the Sabbath (a weekly day of rest
 * the person chooses, when streaks and the step goal rest too) and the step target that counts today (the person's own
 * goal, gentler on a gentle or recovery day, none on their Sabbath).
 */
object DayPlan {
    /** No Sabbath chosen. Otherwise the weekday as java.util.Calendar numbers it: SUNDAY = 1 … SATURDAY = 7. */
    const val SABBATH_OFF = 0
    const val SUNDAY = 1
    const val SATURDAY = 7

    /** Weekday (Calendar.SUNDAY = 1 … Calendar.SATURDAY = 7) of a yyyy-MM-dd date. 1970-01-01 was a Thursday. */
    fun weekday(ymd: String): Int = Math.floorMod(SeasonDates.epochDay(ymd) + 4, 7L).toInt() + 1

    fun isSabbath(ymd: String, sabbathDay: Int): Boolean = sabbathDay in 1..7 && ymd.isNotBlank() && weekday(ymd) == sabbathDay

    /**
     * Days from [last] to [today] as a streak counts them: the person's Sabbath days in between don't count, so resting
     * on the Sabbath never breaks a streak. Same conventions as daysBetween (-1 when either date is missing).
     */
    fun streakGap(last: String, today: String, sabbathDay: Int, restDays: Set<String> = emptySet()): Int {
        val raw = daysBetween(last, today)
        if ((sabbathDay !in 1..7 && restDays.isEmpty()) || raw <= 1) return raw
        var rest = 0
        // Planned pacing rest days count like the Sabbath: resting on purpose never breaks a walking streak.
        for (i in 1 until raw) { val d = SeasonDates.plusDays(last, i); if ((sabbathDay in 1..7 && weekday(d) == sabbathDay) || d in restDays) rest++ }
        return raw - rest
    }

    /**
     * The steps that count as today's goal: the person's own [stepGoal], made gentler (never harder) by the coach's
     * [multiplier] on a gentle or recovery day, rounded to the nearest 100, and none on their [sabbath].
     */
    fun stepTarget(stepGoal: Int, multiplier: Double, sabbath: Boolean): Int {
        if (sabbath) return 0
        val goal = stepGoal.coerceAtLeast(1)
        val gentle = ((goal * multiplier.coerceAtMost(1.0)) / 100.0).roundToInt() * 100
        return gentle.coerceIn(minOf(goal, 500), goal)
    }

    /** "poor", "okay" or "great", as the check-in records sleep, from a ring or watch's night (null with none). */
    fun sleepQualityFrom(minutes: Int?): String? = when {
        minutes == null || minutes <= 0 -> null
        minutes < 6 * 60 -> "poor"
        minutes < 7 * 60 + 30 -> "okay"
        else -> "great"
    }
}

/** Today's step target for this person (see [DayPlan.stepTarget]). */
fun AppState.todayStepTarget(today: String = todayString()): Int {
    val body = bodyAdjust(today)
    // Body & energy: a flare, empty-energy or severe-pain day is a rest day; a low day eases the goal.
    val coach = if (body.rest) 0 else DayPlan.stepTarget(user.stepGoal, buildDailyCoachPlan(coachInputFrom(this)).stepTargetMultiplier * body.multiplier, DayPlan.isSabbath(today, user.sabbathDay))
    if (!pacingMode || coach == 0) return coach
    // Pacing mode: the lower of the coach's day and the person's learned safe level, and none on a rest day.
    val pacing = pacingPlan(today)
    return if (pacing.rest) 0 else minOf(coach, pacing.target)
}

/** Today is this person's Sabbath. */
fun AppState.isSabbathToday(today: String = todayString()): Boolean = DayPlan.isSabbath(today, user.sabbathDay)

/** The ring or watch reading the app may use for insights: connected, and the person's plan includes them. */
fun AppState.wearForInsights(): HealthSnapshot? = health?.takeIf { user.canUse(Feature.WEARABLE_INSIGHTS) }

/** What the ring or watch says about sleep and the night after walking, from the last 30 days. */
data class WearInsight(val emoji: String, val text: String)

/**
 * Findings that need the ring or watch and the rest of the app together: sleep after step-goal days against sleep after
 * other days, and check-in energy after a full night against a short one. Each is shown only with enough nights on both
 * sides and a real difference, the same bar as the rest of Trends.
 */
fun wearInsights(
    sleepByDay: Map<String, Int>,
    stepHistory: Map<String, Int>,
    stepGoal: Int,
    checkIns: List<DailyCheckIn>,
    minNights: Int = 4
): List<WearInsight> {
    val out = mutableListOf<WearInsight>()
    // A night is keyed by the day you woke up; the walking that came before it was the day before.
    val after = sleepByDay.mapNotNull { (day, min) -> stepHistory[shiftDate(day, -1)]?.let { (it >= stepGoal) to min } }
    val walked = after.filter { it.first }.map { it.second }
    val rested = after.filter { !it.first }.map { it.second }
    if (walked.size >= minNights && rested.size >= minNights) {
        val d = walked.average() - rested.average()
        if (kotlin.math.abs(d) >= 15) {
            val more = if (d > 0) "longer" else "less"
            out += WearInsight("😴", "After days you reach your step goal, you sleep ${fmtMinutes(kotlin.math.abs(d).roundToInt())} $more " +
                "(${fmtMinutes(walked.average().roundToInt())} vs ${fmtMinutes(rested.average().roundToInt())}, ${walked.size} vs ${rested.size} nights).")
        }
    }
    val full = checkIns.mapNotNull { c -> sleepByDay[c.date]?.let { (it >= 7 * 60) to c.energy } }
    val good = full.filter { it.first }.map { it.second }
    val short = full.filter { !it.first }.map { it.second }
    if (good.size >= 3 && short.size >= 3) {
        val d = good.average() - short.average()
        if (kotlin.math.abs(d) >= 0.4) {
            out += WearInsight("⚡", "Your energy averages ${"%.1f".format(java.util.Locale.US, good.average())} after 7 hours of sleep or more, " +
                "and ${"%.1f".format(java.util.Locale.US, short.average())} after less (${good.size} vs ${short.size} mornings).")
        }
    }
    return out
}

internal fun fmtMinutes(m: Int): String = if (m >= 60) "${m / 60}h ${"%02d".format(java.util.Locale.US, m % 60)}m" else "${m}m"
