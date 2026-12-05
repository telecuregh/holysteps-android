package com.holysteps.app.data

import kotlin.math.roundToInt

/**
 * Menstrual migraine view: a headache log matched against the person's real period start dates.
 *
 * The International Classification of Headache Disorders (ICHD-3, appendix A1.1.1–A1.1.2) counts an attack as
 * menstrual when it starts between 2 days before and 3 days after the first day of bleeding (day -2 to +3), and
 * calls the pattern menstrual migraine when that happens in at least 2 of 3 cycles. HolySteps uses the same
 * window so what it shows matches what a neurologist will ask about. It describes a pattern; it never diagnoses.
 */
object MenstrualMigraine {
    data class Headache(val date: String, val pain: Int, val mood: Int, val tookMeds: Boolean = false, val aura: Boolean = false)

    enum class Phase(val label: String) { MENSTRUAL("Period window (day -2 to +3)"), PREMENSTRUAL("Week before"), MID("Around ovulation"), OTHER("Other days") }

    const val WINDOW_BEFORE = 2
    const val WINDOW_AFTER = 3

    /** Days from the nearest period start (negative = before it), or null when no start is close enough to tell. */
    fun offset(date: String, starts: List<String>, cycleLength: Int): Int? {
        var best: Int? = null
        for (s in starts) {
            val d = daysBetween(s, date)
            if (d < -10 || d > cycleLength + 5) continue
            if (best == null || kotlin.math.abs(d) < kotlin.math.abs(best)) best = d
        }
        return best
    }

    /** [luteal]: her learned luteal length (CyclePrediction.lutealDays), so "around ovulation" matches the Cycle tab. */
    fun phaseOf(date: String, starts: List<String>, cycleLength: Int, luteal: Int = CycleForecast.DEFAULT_LUTEAL): Phase {
        val o = offset(date, starts, cycleLength) ?: return Phase.OTHER
        val lut = luteal.coerceIn(CycleForecast.MIN_LUTEAL, CycleForecast.MAX_LUTEAL)
        return when {
            o in -WINDOW_BEFORE..WINDOW_AFTER -> Phase.MENSTRUAL
            o in -7..-3 -> Phase.PREMENSTRUAL
            kotlin.math.abs(o - (cycleLength - lut)) <= 2 || kotlin.math.abs(o + lut) <= 2 -> Phase.MID
            else -> Phase.OTHER
        }
    }

    data class Summary(
        val headacheDays: Int,
        val byPhase: Map<Phase, Int>,
        /** Past cycles whose period window falls inside the logged range. */
        val cyclesChecked: Int,
        /** Of those, how many had a headache in the window. */
        val cyclesWithWindowAttack: Int,
        /** Headaches per day inside the window ÷ per day outside it (0 when unknown). */
        val windowLift: Double,
        val avgPainWindow: Double?,
        val avgPainOther: Double?,
        val avgMoodWindow: Double?,
        val avgMoodOther: Double?,
        val kind: Kind,
    ) {
        val hasPattern: Boolean get() = kind == Kind.PURE || kind == Kind.RELATED
    }

    enum class Kind { NOT_ENOUGH_DATA, PURE, RELATED, NO_LINK }

    fun summarize(logs: List<Headache>, starts: List<String>, cycleLength: Int, today: String): Summary {
        val cl = cycleLength.coerceIn(21, 45)
        val sortedStarts = starts.filter { it.length == 10 }.distinct().sorted()
        val byPhase = Phase.values().associateWith { 0 }.toMutableMap()
        val days = logs.distinctBy { it.date }
        for (h in days) byPhase[phaseOf(h.date, sortedStarts, cl)] = (byPhase[phaseOf(h.date, sortedStarts, cl)] ?: 0) + 1

        val firstLog = days.minOfOrNull { it.date }
        val dates = days.map { it.date }.toSet()
        // A cycle counts once its whole window is in the past and the person was already logging headaches by then.
        val checked = sortedStarts.filter { s ->
            firstLog != null && SeasonDates.plusDays(s, -WINDOW_BEFORE) >= firstLog && SeasonDates.plusDays(s, WINDOW_AFTER) < today
        }.takeLast(3)
        val withAttack = checked.count { s -> (-WINDOW_BEFORE..WINDOW_AFTER).any { SeasonDates.plusDays(s, it) in dates } }

        val inWindow = days.filter { phaseOf(it.date, sortedStarts, cl) == Phase.MENSTRUAL }
        val outWindow = days - inWindow.toSet()
        val span = if (firstLog == null) 0 else daysBetween(firstLog, today) + 1
        val windowDaysCovered = sortedStarts.sumOf { s -> (-WINDOW_BEFORE..WINDOW_AFTER).count { val d = SeasonDates.plusDays(s, it); firstLog != null && d >= firstLog && d <= today } }
        val otherDaysCovered = (span - windowDaysCovered).coerceAtLeast(1)
        val lift = if (windowDaysCovered == 0) 0.0 else {
            val inRate = inWindow.size.toDouble() / windowDaysCovered
            val outRate = outWindow.size.toDouble() / otherDaysCovered
            if (outRate == 0.0) (if (inRate > 0) 9.9 else 0.0) else ((inRate / outRate) * 10).roundToInt() / 10.0
        }

        val kind = when {
            checked.size < 2 -> Kind.NOT_ENOUGH_DATA
            // ICHD-3: attacks in the window in at least 2 of 3 cycles (2 of 2 while only 2 are known).
            withAttack >= 2 && outWindow.isEmpty() -> Kind.PURE
            withAttack >= 2 -> Kind.RELATED
            else -> Kind.NO_LINK
        }
        fun avg(l: List<Int>) = if (l.isEmpty()) null else (l.average() * 10).roundToInt() / 10.0
        return Summary(
            days.size, byPhase, checked.size, withAttack, lift,
            avg(inWindow.map { it.pain }), avg(outWindow.map { it.pain }),
            avg(inWindow.map { it.mood }), avg(outWindow.map { it.mood }), kind,
        )
    }

    /** The next period start: the app's prediction when it has one, else the last start plus the cycle length. */
    fun nextStart(starts: List<String>, cycleLength: Int, predicted: String?, today: String): String? {
        predicted?.takeIf { it.length == 10 && it >= today }?.let { return it }
        val last = starts.filter { it.length == 10 }.maxOrNull() ?: return null
        var next = SeasonDates.plusDays(last, cycleLength.coerceIn(21, 45))
        while (next < today) next = SeasonDates.plusDays(next, cycleLength.coerceIn(21, 45))
        return next
    }

    /** Days until the next risk window opens (0 = it opens today; negative = inside it now), or null with no pattern/prediction. */
    fun daysToWindow(summary: Summary, starts: List<String>, cycleLength: Int, predicted: String?, today: String): Int? {
        if (!summary.hasPattern) return null
        val next = nextStart(starts, cycleLength, predicted, today) ?: return null
        val open = SeasonDates.plusDays(next, -WINDOW_BEFORE)
        val d = daysBetween(today, open)
        // Inside the current window, counted from the most recent start.
        val last = starts.filter { it.length == 10 && it <= today }.maxOrNull()
        if (last != null && daysBetween(last, today) in 0..WINDOW_AFTER) return -daysBetween(last, today) - 1
        return d
    }

    fun headsUp(days: Int?, faith: Boolean): String? = when (days) {
        null -> null
        in 1..2 -> "Your period window starts in $days day${if (days == 1) "" else "s"}. Migraines often come then for you. Keep water, sleep and meals steady, and have your usual treatment ready." +
            if (faith) " Be gentle with yourself; rest is holy too." else ""
        0 -> "Your period window starts today: a higher-risk time for your migraines. Plan a lighter day if you can."
        in -WINDOW_AFTER - 1..-1 -> "You're in your period window. Migraines are more likely for the next few days."
        else -> null
    }

    fun parse(raw: String?): List<Headache> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 3 || p[0].length != 10) null
        else Headache(p[0], p[1].toIntOrNull()?.coerceIn(1, 10) ?: return@mapNotNull null, p[2].toIntOrNull()?.coerceIn(1, 5) ?: return@mapNotNull null, p.getOrNull(3) == "1", p.getOrNull(4) == "1")
    }.sortedBy { it.date }

    fun serialize(list: List<Headache>): String =
        list.sortedBy { it.date }.distinctBy { it.date }.takeLast(400)
            .joinToString("|") { "${it.date}~${it.pain}~${it.mood}~${if (it.tookMeds) 1 else 0}~${if (it.aura) 1 else 0}" }
}
