package com.holysteps.app.teen

import com.holysteps.app.data.TeenCycleHero
import com.holysteps.app.data.TeenCycleHero.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class TeenCycleHeroTest {
    private val d = LocalDate.of(2026, 12, 9)

    @Test fun noPeriodLoggedIsAWaitingState() {
        assertEquals(State.Waiting(before = false), TeenCycleHero.state(emptyList(), false, d))
        assertEquals("Waiting for your first period", TeenCycleHero.title(State.Waiting(false)))
        assertEquals(State.Waiting(before = true), TeenCycleHero.state(emptyList(), true, d))
        assertEquals("Before your first period", TeenCycleHero.title(State.Waiting(true)))
    }

    @Test fun dayOfCycleCountsFromTheFirstDay() {
        val s = TeenCycleHero.state(listOf(d), false, d) as State.Day
        assertEquals(1, s.day)
        assertEquals("Day 1 of this cycle", TeenCycleHero.title(s))
        val t = TeenCycleHero.state(listOf(d.minusDays(9)), false, d) as State.Day
        assertEquals(10, t.day); assertEquals(28, t.length); assertFalse(t.beyond)
        assertEquals("of about 28", TeenCycleHero.ringSub(t, hormonal = false))
    }

    @Test fun aFutureStartIsIgnoredAndALongGapIsMarkedBeyond() {
        assertTrue(TeenCycleHero.state(listOf(d.plusDays(3)), false, d) is State.Waiting)
        val late = TeenCycleHero.state(listOf(d.minusDays(60)), false, d) as State.Day
        assertTrue(late.beyond); assertEquals(1f, late.progress, 0f)
        assertEquals("since your last period", TeenCycleHero.ringSub(late, false))
    }

    @Test fun ringLengthFollowsRecentGapsWithinTeenBounds() {
        assertEquals(28, TeenCycleHero.ringLength(emptyList()))
        assertEquals(32, TeenCycleHero.ringLength(listOf(30, 34)))
        assertEquals(21, TeenCycleHero.ringLength(listOf(12)))
        assertEquals(45, TeenCycleHero.ringLength(listOf(120)))
        assertEquals("since your last period", TeenCycleHero.ringSub(State.Day(3, 28, false), hormonal = true))
    }

    @Test fun nextPeriodIsAlwaysARange() {
        assertEquals("Dec 3–9", TeenCycleHero.rangeText(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 9)))
        assertEquals("Dec 30 – Jan 5", TeenCycleHero.rangeText(LocalDate.of(2026, 12, 30), LocalDate.of(2027, 1, 5)))
        assertTrue(TeenCycleHero.rangeText(d, d).contains(" – "))
    }

    @Test fun stripHasOnlyPeriodAndOtherDays() {
        val cells = TeenCycleHero.stripPeriodCells(30)
        assertEquals(30, cells.size); assertEquals(TeenCycleHero.PERIOD_DAYS, cells.count { it })
        assertEquals(21, TeenCycleHero.stripPeriodCells(5).size)
    }
}
