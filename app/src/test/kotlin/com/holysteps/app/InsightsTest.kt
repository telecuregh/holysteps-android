package com.holysteps.app

import com.holysteps.app.data.CyclePhase
import com.holysteps.app.data.Insights
import com.holysteps.app.data.PeriodDays
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InsightsTest {
    private val today = "2026-06-15"
    private fun ago(n: Int) = SeasonDates.plusDays(today, -n)

    @Test fun noStepCardForANewPerson() {
        assertNull(Insights.stepWeek(today, emptyMap(), 0, 8000))
        assertNull(Insights.stepWeek(today, mapOf(ago(1) to 5000, ago(2) to 4000), 300, 8000))
    }

    @Test fun stepWeekAveragesFinishedDaysAndFindsTheBest() {
        val h = mapOf(ago(1) to 6000, ago(2) to 9000, ago(3) to 3000, ago(5) to 6000)
        val w = Insights.stepWeek(today, h, 1200, 8000)!!
        assertEquals(7, w.days.size)
        assertEquals(today, w.days.last())
        assertEquals(6000, w.average)                 // (6000 + 9000 + 3000 + 6000) / 4, today left out
        assertEquals(w.days.indexOf(ago(2)), w.bestIndex)
        assertEquals(1, w.goalDays)
        assertTrue(Insights.stepWeekLine(w).startsWith("You reached your goal on 1 of the last 7 days"))
    }

    @Test fun sleepNeedsLastNightAndAUsual() {
        assertNull(Insights.sleepWeek(today, mapOf(ago(1) to 420, ago(2) to 430, ago(3) to 400)))
        assertNull(Insights.sleepWeek(today, mapOf(today to 400, ago(1) to 420)))
        val s = Insights.sleepWeek(today, mapOf(today to 380, ago(1) to 420, ago(2) to 440, ago(3) to 430, ago(4) to 60))!!
        assertEquals(430, s.usual)                    // median of 420, 430, 440 (a 1-hour "night" is left out)
        assertEquals("Last night: 6h 20m, 50 min less than your usual 7h 10m.", Insights.sleepLine(s))
        assertEquals(7, s.minutes.size)
        assertEquals(380, s.minutes.last())
        assertEquals("Last night: 7h 15m, about your usual.", Insights.sleepLine(s.copy(lastNight = 435)))
    }

    @Test fun prayerStepsPatternIsCorrelationalAndNeedsEnoughDays() {
        val prayed = setOf(ago(1), ago(3), ago(5), ago(7))
        val h = (1..14).associate { ago(it) to (if (ago(it) in prayed) 8000 else 5900) }
        val line = Insights.prayerStepsLine(today, h, prayed, faith = true)!!
        assertEquals("You walk about 2,100 more steps on days you pray (last 14 days).", line)
        assertTrue(line.contains("on days you"))
        // Too few prayer days, or no real gap: nothing.
        assertNull(Insights.prayerStepsLine(today, h, setOf(ago(1), ago(3)), faith = true))
        assertNull(Insights.prayerStepsLine(today, (1..14).associate { ago(it) to 6000 }, prayed, faith = true))
        assertFalse(Insights.prayerStepsLine(today, h, prayed, faith = false)!!.contains("pray"))
    }

    @Test fun moodAndSleepPatterns() {
        val h = (1..28).associate { ago(it) to (if (it % 2 == 0) 9000 else 4000) }
        val moods = (1..28).associate { ago(it) to (if (it % 2 == 0) 4 else 3) }
        assertEquals("Your mood averages 4.0 on days you reach your step goal, 3.0 on other days (last 28 days).",
            Insights.moodStepsLine(today, h, 8000, moods))
        val nights = (1..28).associate { ago(it - 1) to (if (it % 2 == 0) 450 else 410) }
        assertEquals("You sleep about 40 min longer after days you reach your step goal (last 28 days).",
            Insights.sleepStepsLine(today, h, 8000, nights))
        assertNull(Insights.moodStepsLine(today, h, 8000, emptyMap()))
    }

    @Test fun cycleRingPlacesFertileDaysAndSkipsLate() {
        val r = Insights.cycleRing(12, 28, 5, CyclePhase.FOLLICULAR, "2026-06-04", "2026-06-14", "2026-06-19")
        assertNotNull(r)
        assertEquals(11, r!!.fertileFrom)
        assertEquals(16, r.fertileTo)
        assertNull(Insights.cycleRing(31, 28, 5, CyclePhase.LUTEAL))
        assertNull(Insights.cycleRing(3, 28, 5, CyclePhase.MENSTRUAL, "2026-06-13", "2026-05-01", "2026-05-02")!!.fertileFrom)
        assertTrue(Insights.cyclePhaseLine(CyclePhase.MENSTRUAL, 2, true).startsWith("Day 2, period days."))
    }
    @Test fun cycleHistoryLengthsAndAverage() {
        val l = Insights.cycleLengths(listOf("2026-08-01", "2026-06-04", "2026-07-02", "2026-07-02", "2026-12-30"))
        assertEquals(listOf(28, 30), l.map { it.days })   // the 151-day gap is left out
        assertEquals("2026-06-04", l.first().start)
        assertEquals(29, Insights.averageDays(l))
        assertTrue(Insights.cycleLengths(listOf("2026-06-04")).isEmpty())
        val periods = listOf(PeriodDays.Period("2026-06-04", "2026-06-08", 5, 5), PeriodDays.Period("2026-07-02", "2026-07-07", 6, 6),
            PeriodDays.Period("2026-08-01", "2026-08-03", 3, 3))
        // The last one may still be going on Aug 4, so it waits.
        assertEquals(listOf(5, 6), Insights.periodLengths(periods, "2026-08-04").map { it.days })
        assertEquals(listOf(5, 6, 3), Insights.periodLengths(periods, "2026-08-06").map { it.days })
    }

    @Test fun cycleRingPlacesOvulationInsideTheWindow() {
        val r = Insights.cycleRing(12, 28, 5, CyclePhase.FOLLICULAR, "2026-06-04", "2026-06-14", "2026-06-19", "2026-06-18", phases = false)!!
        assertEquals(15, r.ovulation)
        assertEquals(false, r.phases)
        assertNull(Insights.cycleRing(12, 28, 5, CyclePhase.FOLLICULAR, "2026-06-04", "2026-06-14", "2026-06-19", "2026-06-25")!!.ovulation)
    }
}
