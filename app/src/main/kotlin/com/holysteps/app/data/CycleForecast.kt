package com.holysteps.app.data

import kotlin.math.roundToInt

/**
 * The cycle prediction, in one place, so every card on the Cycle tab shows the same dates: the next period, ovulation,
 * the fertile window and how sure the app is.
 *
 *  - One ovulation estimate everywhere: a positive ovulation (LH) test beats a temperature shift (waking temperature,
 *    then a ring's or watch's skin temperature), which beats the mucus peak, which beats the calendar
 *    ([CycleSigns.ovulation]). The fertile window is the 5 days before it and the day after (Wilcox et al., NEJM 1995).
 *  - The calendar places ovulation her own luteal length before the next period: 13 days until her logs show otherwise
 *    ([lutealLength], learned from past cycles with a confirmed ovulation, kept to 10–16 days). 13, not the textbook 14:
 *    the average luteal phase in 600,000 tracked cycles was 12.4 days (Bull et al., npj Digit Med 2019), and Apple Cycle
 *    Tracking uses 13.
 *  - Once ovulation is confirmed this cycle (a positive test or a temperature shift), the next period is counted from it
 *    with that luteal length, the way Apple Cycle Tracking and Natural Cycles adjust; a late ovulation then moves the
 *    period instead of calling it "late". Mucus alone moves the ovulation date, not the period.
 *  - The window around the next period and its confidence come from [PredictionRange] (outliers dropped).
 *
 * The cycle length and period length come from PeriodDays.derive, the single source of truth; nothing here changes
 * them. Pure Kotlin, unit-tested (CycleForecastTest). An estimate to understand her body, never birth control.
 */
object CycleForecast {
    const val DEFAULT_LUTEAL = 13
    const val MIN_LUTEAL = 10
    const val MAX_LUTEAL = 16
    /** Luteal phases outside this many days are taken as a logging slip, not her body, and not learned from. */
    private val PLAUSIBLE_LUTEAL = 7..20
    private const val LEARN_FROM = 6

    /**
     * Ovulation between [from] and [to] that her signs confirm, or null: the day after the last positive ovulation test,
     * else the day before a waking-temperature shift, else the day before a ring or watch skin-temperature shift.
     */
    fun confirmedBetween(from: String, to: String, lhDays: Set<String>, signs: Map<String, CycleSigns.Day>): Pair<String, CycleSigns.Source>? {
        lhDays.filter { PeriodDays.validDate(it) && it >= from && it <= to }.maxOrNull()
            ?.let { return SeasonDates.plusDays(it, 1) to CycleSigns.Source.LH }
        CycleSigns.bbtOvulation(signs, from, to)?.let { return it to CycleSigns.Source.BBT }
        CycleSigns.skinShift(signs, from, to)?.let { return SeasonDates.plusDays(it.first, -1) to CycleSigns.Source.WEARABLE }
        return null
    }

    /**
     * Her luteal phases (ovulation to the day before the next period) from past cycles where ovulation was confirmed,
     * oldest first. Cycles of 15–90 days only; a phase outside 7–20 days is left out.
     */
    fun lutealPhases(starts: List<String>, lhDays: Set<String>, signs: Map<String, CycleSigns.Day>): List<Int> =
        starts.filter { PeriodDays.validDate(it) }.distinct().sorted().zipWithNext().mapNotNull { (a, b) ->
            val len = SeasonDates.daysBetween(a, b)
            if (len !in 15..90) return@mapNotNull null
            // Ovulation can't be in the first days of bleeding; signs on the next period's first day belong to that cycle.
            val ov = confirmedBetween(SeasonDates.plusDays(a, 5), SeasonDates.plusDays(b, -1), lhDays, signs)?.first ?: return@mapNotNull null
            (SeasonDates.daysBetween(ov, b) - 1).takeIf { it in PLAUSIBLE_LUTEAL }
        }

    /** Her usual luteal length: the average of her last [LEARN_FROM] confirmed cycles, kept to 10–16 days; [DEFAULT_LUTEAL] when none. */
    fun lutealLength(starts: List<String>, lhDays: Set<String>, signs: Map<String, CycleSigns.Day>): Int {
        val l = lutealPhases(starts, lhDays, signs).takeLast(LEARN_FROM)
        if (l.isEmpty()) return DEFAULT_LUTEAL
        return l.average().roundToInt().coerceIn(MIN_LUTEAL, MAX_LUTEAL)
    }

    data class Forecast(val prediction: CyclePrediction, val range: PredictionRange.Range?)

    /**
     * The prediction for the cycle that started on [lastPeriod] ([cycleLen] and [periodLen] from PeriodDays.derive).
     * A period that is due but not logged yet is shown as late, never rolled into the next cycle; only when she has
     * clearly stopped logging (more than 60 days past due) do the dates roll forward, and then signs aren't used.
     */
    fun forecast(lastPeriod: String, cycleLen: Int, periodLen: Int, today: String, starts: List<String>,
                 lhDays: Set<String>, signs: Map<String, CycleSigns.Day>, irregular: Boolean = false, perimenopause: Boolean = false): Forecast? {
        if (!PeriodDays.validDate(lastPeriod) || !PeriodDays.validDate(today) || cycleLen <= 0) return null
        val cyc = cycleLen.coerceIn(15, 90)
        val lateByDates = CycleSigns.daysLate(lastPeriod, cyc, today)
        var start = lastPeriod
        var rolled = 0
        if (lateByDates == 0) while (rolled < 24 && SeasonDates.daysBetween(SeasonDates.plusDays(start, cyc), today) > 0) {
            start = SeasonDates.plusDays(start, cyc); rolled++
        }
        val luteal = lutealLength(starts + lastPeriod, lhDays, signs)
        val calOv = SeasonDates.plusDays(start, (cyc - luteal).coerceAtLeast(periodLen.coerceAtLeast(1) + 2) - 1)
        // Her signs only count for the cycle she actually logged, and only after its first days.
        val est = if (rolled == 0) CycleSigns.ovulation(calOv, lhDays, signs).takeIf { SeasonDates.daysBetween(start, it.first) >= 5 } else null
        val (ov, source) = est ?: (calOv to CycleSigns.Source.CALENDAR)
        val byDates = SeasonDates.plusDays(start, cyc)
        val confirmed = source.confirms
        val next = if (!confirmed) byDates else {
            // Counted from ovulation, kept within a sane distance of the cycle's start.
            val fromOv = SeasonDates.plusDays(ov, luteal + 1)
            val d = SeasonDates.daysBetween(start, fromOv).coerceIn(15, cyc + 30)
            SeasonDates.plusDays(start, d)
        }
        val late = if (rolled > 0) 0 else if (!confirmed) lateByDates
            else SeasonDates.daysBetween(next, today).let { if (it in 1..CycleSigns.LATE_MAX_DAYS) it else 0 }
        val fertStart = maxOf(start, SeasonDates.plusDays(ov, -5))
        val range = PredictionRange.forNext(starts, next, irregular, perimenopause, if (confirmed) source else null, luteal)
        val p = CyclePrediction(
            nextPeriodDate = next,
            fertileWindowStart = fertStart,
            fertileWindowEnd = SeasonDates.plusDays(ov, 1),
            ovulationDate = ov,
            daysUntilNextPeriod = SeasonDates.daysBetween(today, next).coerceAtLeast(0),
            confidenceScore = PredictionRange.score(range),
            daysLate = late,
            ovulationSource = source.name,
            lutealDays = luteal,
        )
        return Forecast(p, range)
    }
}
