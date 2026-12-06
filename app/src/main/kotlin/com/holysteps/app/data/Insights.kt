package com.holysteps.app.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The insight cards on Home and Fitness, as plain rules (unit-tested in InsightsTest). Everything here is worked out on
 * the phone from the person's own data (steps, which already include what a ring or watch counted through Health
 * Connect; sleep from the watch or the phone; the cycle; check-ins) and none of it is sent anywhere.
 *
 * Each card shows only when there is enough data to say something true, so a new person sees none of them, never a
 * wall of zeros. Pattern lines are correlational ("on days you…"), never causal or medical.
 */
object Insights {
    private fun fmt(n: Int) = "%,d".format(Locale.US, n)

    /** "7h 05m" */
    fun hoursMinutes(min: Int): String = "${min / 60}h ${"%02d".format(Locale.US, min % 60)}m"

    // ── (a) The last 7 days of steps ─────────────────────────────────────────────────────────────

    /**
     * The last seven days, oldest first and today last. [average] is over the finished days that have steps (today
     * is still going); [bestIndex] is the day with the most steps.
     */
    data class StepWeek(val days: List<String>, val steps: List<Int>, val average: Int, val bestIndex: Int, val goal: Int) {
        val todayIndex: Int get() = days.size - 1
        val goalDays: Int get() = steps.count { it >= goal }
    }

    /** Shown once at least [minDays] finished days of the last six have steps. */
    fun stepWeek(today: String, history: Map<String, Int>, todaySteps: Int, goal: Int, minDays: Int = 3): StepWeek? {
        val days = (6 downTo 0).map { SeasonDates.plusDays(today, -it) }
        val steps = days.map { d -> (if (d == today) todaySteps else history[d] ?: 0).coerceIn(0, StepRules.DAY_MAX) }
        val finished = steps.dropLast(1).filter { it > 0 }
        if (finished.size < minDays) return null
        val best = steps.indices.maxByOrNull { steps[it] } ?: return null
        return StepWeek(days, steps, finished.average().roundToInt(), best, goal.coerceAtLeast(1))
    }

    /** The one line under the steps chart. */
    fun stepWeekLine(w: StepWeek): String = when {
        w.goalDays >= 5 -> "You reached your goal on ${w.goalDays} of the last 7 days."
        w.goalDays >= 1 -> "You reached your goal on ${w.goalDays} of the last 7 days. One more is a good next step."
        w.average >= w.goal * 0.75 -> "You're close to your goal most days. A short walk after a meal can close the gap."
        else -> "Short walks add up. Ten minutes after a meal is an easy place to start."
    }

    // ── (b) The cycle ────────────────────────────────────────────────────────────────────────────

    /** Where today falls in the cycle, for the cycle ring. Fertile days are only set when ovulation is shown at all. */
    data class CycleRing(val day: Int, val length: Int, val periodLength: Int, val fertileFrom: Int?, val fertileTo: Int?, val phase: CyclePhase,
                         /** The predicted ovulation day (1-based), inside the fertile window, or null. */
                         val ovulation: Int? = null,
                         /** False on a hormonal method: only the bleeding days are drawn, no phases are named. */
                         val phases: Boolean = true)

    /**
     * The ring for cycle [day] (1-based). Null past the usual length (a late period is the Cycle tab's job, with care)
     * or without real numbers.
     */
    fun cycleRing(day: Int, length: Int, periodLength: Int, phase: CyclePhase, lastPeriod: String = "",
                  fertileStart: String? = null, fertileEnd: String? = null, ovulationDate: String? = null,
                  phases: Boolean = true): CycleRing? {
        if (length !in 15..60 || day !in 1..length || periodLength !in 1..14) return null
        fun dayOf(date: String?): Int? = if (date == null || date.length != 10 || lastPeriod.length != 10) null
            else runCatching { SeasonDates.daysBetween(lastPeriod, date) + 1 }.getOrNull()?.takeIf { it in 1..length }
        val from = dayOf(fertileStart)
        val to = dayOf(fertileEnd)
        val ok = from != null && to != null && to >= from
        val ov = dayOf(ovulationDate)?.takeIf { ok && it in from!!..to!! }
        return CycleRing(day, length, periodLength, if (ok) from else null, if (ok) to else null, phase, ov, phases)
    }

    // ── Cycle history (Cycle › Insights) ────────────────────────────────────────────────────────

    /** One bar of a history chart: the day it starts (yyyy-MM-dd) and its length in days. */
    data class Length(val start: String, val days: Int)

    /**
     * Cycle lengths from period starts (any order): the days from each start to the next, oldest first, the last [max].
     * Gaps under 10 or over 120 days are left out (a mistaken entry or a long pause, not a cycle to draw).
     */
    fun cycleLengths(starts: List<String>, max: Int = 6): List<Length> {
        val s = starts.filter { it.length == 10 }.distinct().sorted()
        return s.zipWithNext().mapNotNull { (a, b) ->
            runCatching { SeasonDates.daysBetween(a, b) }.getOrNull()?.takeIf { it in 10..120 }?.let { Length(a, it) }
        }.takeLast(max)
    }

    /** Period lengths, oldest first, the last [max]: a period whose last day is [today] or yesterday may still be going, so it waits. */
    fun periodLengths(periods: List<PeriodDays.Period>, today: String, max: Int = 6): List<Length> =
        periods.filter { p -> runCatching { SeasonDates.daysBetween(p.lastDay, today) }.getOrDefault(0) >= 2 }
            .filter { it.lengthDays in 1..14 }
            .map { Length(it.start, it.lengthDays) }.takeLast(max)

    /** The average, rounded to a whole day. */
    fun averageDays(l: List<Length>): Int = if (l.isEmpty()) 0 else (l.sumOf { it.days }.toDouble() / l.size).roundToInt()

    /** One general-wellness line for the phase (no predictions of how she feels, no medical claims). */
    fun cyclePhaseLine(phase: CyclePhase, day: Int, faith: Boolean): String = when (phase) {
        CyclePhase.MENSTRUAL -> "Day $day, period days. Many people like gentler movement and a little more rest now."
        CyclePhase.FOLLICULAR -> "Day $day, follicular phase. Energy often rises in the days after a period."
        CyclePhase.OVULATION -> "Day $day, around ovulation. Many people feel their most energetic now."
        CyclePhase.LUTEAL -> if (faith) "Day $day, luteal phase. Steady, gentle routines often feel best before a period. Be kind to yourself."
            else "Day $day, luteal phase. Steady, gentle routines often feel best before a period."
    }

    // ── (c) Sleep ────────────────────────────────────────────────────────────────────────────────

    /** The last seven nights (keyed by the day you woke up; oldest first, last night last); [usual] is the median of earlier nights. */
    data class SleepWeek(val days: List<String>, val minutes: List<Int?>, val lastNight: Int, val usual: Int)

    /**
     * Last night against the usual: shown only with last night and at least [minOther] earlier nights in the last two
     * weeks. Nights shorter than 2 hours or longer than 16 are left out as not real nights.
     */
    fun sleepWeek(today: String, byWakeDay: Map<String, Int>, minOther: Int = 3): SleepWeek? {
        fun real(d: String) = byWakeDay[d]?.takeIf { it in 120..960 }
        val last = real(today) ?: return null
        val earlier = (1..14).mapNotNull { real(SeasonDates.plusDays(today, -it)) }
        if (earlier.size < minOther) return null
        val sorted = earlier.sorted()
        val usual = if (sorted.size % 2 == 1) sorted[sorted.size / 2] else (sorted[sorted.size / 2 - 1] + sorted[sorted.size / 2]) / 2
        val days = (6 downTo 0).map { SeasonDates.plusDays(today, -it) }
        return SleepWeek(days, days.map { real(it) }, last, usual)
    }

    fun sleepLine(s: SleepWeek): String {
        val d = s.lastNight - s.usual
        return when {
            abs(d) < 15 -> "Last night: ${hoursMinutes(s.lastNight)}, about your usual."
            d < 0 -> "Last night: ${hoursMinutes(s.lastNight)}, ${-d} min less than your usual ${hoursMinutes(s.usual)}."
            else -> "Last night: ${hoursMinutes(s.lastNight)}, $d min more than your usual ${hoursMinutes(s.usual)}."
        }
    }

    // ── (d) Patterns from their own days ─────────────────────────────────────────────────────────

    private fun window(today: String, n: Int) = (1..n).map { SeasonDates.plusDays(today, -it) }   // finished days only

    /**
     * Steps on days they prayed (or did their practice) against the other days, over the last [days] finished days.
     * Needs 3+ days on each side, days with steps only, and a real gap (500+ steps). Correlational wording.
     */
    fun prayerStepsLine(today: String, history: Map<String, Int>, prayedDays: Set<String>, faith: Boolean, days: Int = 14): String? {
        val w = window(today, days).filter { (history[it] ?: 0) > 0 }
        val with = w.filter { it in prayedDays }.map { history[it] ?: 0 }
        val without = w.filter { it !in prayedDays }.map { history[it] ?: 0 }
        if (with.size < 3 || without.size < 3) return null
        val gap = ((with.average() - without.average()) / 100.0).roundToInt() * 100
        if (gap < 500) return null
        return if (faith) "You walk about ${fmt(gap)} more steps on days you pray (last $days days)."
            else "You walk about ${fmt(gap)} more steps on days you do your practice (last $days days)."
    }

    /** Check-in mood on step-goal days against other days, last [days] finished days: 3+ check-ins on each side, a 0.4+ gap. */
    fun moodStepsLine(today: String, history: Map<String, Int>, goal: Int, moodByDay: Map<String, Int>, days: Int = 28): String? {
        val w = window(today, days).filter { moodByDay[it] in 1..5 }
        val hit = w.filter { (history[it] ?: 0) >= goal }.mapNotNull { moodByDay[it] }
        val other = w.filter { (history[it] ?: 0) < goal }.mapNotNull { moodByDay[it] }
        if (hit.size < 3 || other.size < 3) return null
        val a = hit.average(); val b = other.average()
        if (a - b < 0.4) return null
        return "Your mood averages ${"%.1f".format(Locale.US, a)} on days you reach your step goal, ${"%.1f".format(Locale.US, b)} on other days (last $days days)."
    }

    /** Sleep after step-goal days against other days: 3+ nights each side, a 15+ minute gap. */
    fun sleepStepsLine(today: String, history: Map<String, Int>, goal: Int, sleepByWakeDay: Map<String, Int>, days: Int = 28): String? {
        val w = window(today, days).filter { (history[it] ?: 0) > 0 }
        fun night(d: String) = sleepByWakeDay[SeasonDates.plusDays(d, 1)]?.takeIf { it in 120..960 }
        val hit = w.filter { (history[it] ?: 0) >= goal }.mapNotNull { night(it) }
        val other = w.filter { (history[it] ?: 0) < goal }.mapNotNull { night(it) }
        if (hit.size < 3 || other.size < 3) return null
        val gap = (hit.average() - other.average()).roundToInt()
        if (gap < 15) return null
        return "You sleep about $gap min longer after days you reach your step goal (last $days days)."
    }
}
