package com.holysteps.app.logic

import com.holysteps.app.data.CycleForecast
import com.holysteps.app.data.CycleSigns
import com.holysteps.app.data.PredictionRange
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One ovulation estimate everywhere, re-predicted from confirmed ovulation with her own luteal length (CycleForecast). */
class CycleForecastTest {
    private fun d(from: String, n: Int) = SeasonDates.plusDays(from, n)
    private val noSigns = emptyMap<String, CycleSigns.Day>()

    @Test fun calendarOnlyMatchesTheClassicMath() {
        val f = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-10", listOf("2026-11-01"), emptySet(), noSigns)!!.prediction
        assertEquals("2026-11-29", f.nextPeriodDate)
        assertEquals("2026-11-15", f.ovulationDate)            // cycle day 15 of 28: 13 days before the next period
        assertEquals("2026-11-10", f.fertileWindowStart)       // 5 days before
        assertEquals("2026-11-16", f.fertileWindowEnd)         // and the day after
        assertEquals(CycleSigns.Source.CALENDAR, f.source)
        assertEquals(19, f.daysUntilNextPeriod)
        assertEquals(0, f.daysLate)
    }

    @Test fun dueDayIsDueTodayNotTheNextCycle() {
        val f = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-29", listOf("2026-11-01"), emptySet(), noSigns)!!.prediction
        assertEquals("2026-11-29", f.nextPeriodDate)
        assertEquals(0, f.daysUntilNextPeriod)
        assertEquals(0, f.daysLate)
        val late = CycleForecast.forecast("2026-11-01", 28, 5, "2026-12-02", listOf("2026-11-01"), emptySet(), noSigns)!!.prediction
        assertEquals(3, late.daysLate)
    }

    @Test fun positiveTestMovesOvulationAndThePeriodOnEveryCard() {
        // A late surge: positive test on cycle day 19, so ovulation is day 20 and the period comes 14 days later.
        val f = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-30", listOf("2026-11-01"), setOf("2026-11-19"), noSigns)!!
        val p = f.prediction
        assertEquals("2026-11-20", p.ovulationDate)
        assertEquals("2026-11-15", p.fertileWindowStart)
        assertEquals("2026-11-21", p.fertileWindowEnd)
        assertEquals("2026-12-04", p.nextPeriodDate)
        assertEquals(0, p.daysLate)                        // not "late": she ovulated late
        assertTrue(p.ovulationConfirmed)
        assertEquals(PredictionRange.Confidence.HIGH, f.range!!.confidence)
        assertEquals(4, f.range!!.widthDays)
        assertTrue(p.confidenceScore > 0.9f)
    }

    @Test fun mucusMovesOvulationButNotThePeriod() {
        val signs = listOf(12, 13).associate { n -> d("2026-11-01", n).let { it to CycleSigns.Day(it, mucus = CycleSigns.Mucus.EGG_WHITE) } }
        val p = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-10", listOf("2026-11-01"), emptySet(), signs)!!.prediction
        assertEquals("2026-11-14", p.ovulationDate)            // her mucus peak, not the calendar's day 15
        assertEquals(CycleSigns.Source.MUCUS, p.source)
        assertFalse(p.ovulationConfirmed)
        assertEquals("2026-11-29", p.nextPeriodDate)
    }

    @Test fun temperatureShiftConfirmsOvulation() {
        val temps = listOf(97.2, 97.3, 97.1, 97.4, 97.3, 97.2, 97.1, 97.2, 97.3, 97.2, 97.1, 97.3, 97.2, 97.3, 97.2, 97.8, 97.9, 97.8, 97.9)
        val signs = temps.mapIndexed { i, t -> CycleSigns.Day(d("2026-11-01", i + 1), bbtF = t) }.associateBy { it.date }
        val p = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-22", listOf("2026-11-01"), emptySet(), signs)!!.prediction
        assertEquals(CycleSigns.Source.BBT, p.source)
        assertEquals("2026-11-16", p.ovulationDate)       // the day before the first high reading (Nov 17)
        assertEquals("2026-11-30", p.nextPeriodDate)      // 13-day luteal phase, then day 1
    }

    @Test fun ringSkinTemperatureConfirmsWhenNoWakingTemperature() {
        val deltas = listOf(-0.1, 0.0, -0.1, 0.0, -0.2, 0.0, -0.1, 0.0, -0.1, 0.0, -0.1, 0.0, -0.1, 0.0, 0.3, 0.4, 0.35, 0.4)
        val signs = deltas.mapIndexed { i, c -> CycleSigns.Day(d("2026-11-01", i + 1), skinC = c) }.associateBy { it.date }
        val p = CycleForecast.forecast("2026-11-01", 28, 5, "2026-11-22", listOf("2026-11-01"), emptySet(), signs)!!.prediction
        assertEquals(CycleSigns.Source.WEARABLE, p.source)
        assertEquals("2026-11-15", p.ovulationDate)
        assertEquals(signs, CycleSigns.parse(CycleSigns.serialize(signs.values)))
    }

    @Test fun lutealLengthIsLearnedAndKeptInRange() {
        // Two cycles with a positive test 14 days before the next period: ovulation the day after, a 12-day luteal phase.
        val starts = listOf("2026-08-01", "2026-08-29", "2026-09-26")
        val lh = setOf("2026-08-15", "2026-09-12")
        assertEquals(listOf(12, 12), CycleForecast.lutealPhases(starts, lh, noSigns))
        assertEquals(12, CycleForecast.lutealLength(starts, lh, noSigns))
        // With a 12-day luteal phase the calendar places ovulation on cycle day 16 of 28, not 14.
        val p = CycleForecast.forecast("2026-09-26", 28, 5, "2026-09-30", starts, lh, noSigns)!!.prediction
        assertEquals("2026-10-11", p.ovulationDate)
        assertEquals(12, p.lutealDays)
        // Nothing confirmed: 13 (Bull 2019; Apple). A long luteal phase is kept to 16; an impossible one (a logging slip) is ignored.
        assertEquals(13, CycleForecast.lutealLength(starts, emptySet(), noSigns))
        assertEquals(16, CycleForecast.lutealLength(listOf("2026-08-01", "2026-09-01"), setOf("2026-08-12"), noSigns))
        assertEquals(13, CycleForecast.lutealLength(listOf("2026-08-01", "2026-09-01"), setOf("2026-08-06"), noSigns))
    }

    @Test fun rangeDropsOutliersAndConfidenceFollowsWidth() {
        var s = "2026-01-01"
        val starts = mutableListOf(s)
        listOf(28, 28, 29, 28, 60, 28, 28).forEach { s = SeasonDates.plusDays(s, it); starts += s }
        val typical = PredictionRange.typicalLengths(starts)
        assertFalse(60 in typical)
        val r = PredictionRange.forNext(starts, SeasonDates.plusDays(s, 28), irregular = false, perimenopause = false)
        assertNotNull(r)
        assertTrue("one 60-day cycle must not stretch the window", r!!.widthDays <= 3)
        val wide = PredictionRange.Range("2026-12-01", "2026-12-21", PredictionRange.Confidence.LOW, "")
        assertTrue(PredictionRange.score(r) > PredictionRange.score(wide))
        assertEquals(0.95f, PredictionRange.score(PredictionRange.Range("2026-12-01", "2026-12-02", PredictionRange.Confidence.HIGH, "")), 0.001f)
    }

    @Test fun longStoppedLoggingRollsForwardWithoutSigns() {
        val p = CycleForecast.forecast("2026-06-01", 28, 5, "2026-11-20", listOf("2026-06-01"), setOf("2026-06-14"), noSigns)!!.prediction
        assertEquals(CycleSigns.Source.CALENDAR, p.source)
        assertEquals(0, p.daysLate)
        assertTrue(p.nextPeriodDate >= "2026-11-20")
    }
}
