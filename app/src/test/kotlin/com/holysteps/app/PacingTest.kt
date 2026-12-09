package com.holysteps.app

import com.holysteps.app.data.DayPlan
import com.holysteps.app.data.Pacing
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PacingTest {
    private val today = "2026-11-20"
    private fun d(back: Int) = SeasonDates.plusDays(today, -back)

    @Test fun starterUntilEnoughDays() {
        val p = Pacing.plan(emptyMap(), emptyList(), today, 8000)
        assertFalse(p.learned)
        assertEquals(3000, p.target)
    }

    @Test fun learnsFromSafeDaysOnly() {
        val steps = (1..14).associate { d(it) to if (it % 7 == 3) 12000 else 4000 }
        // A crash 1–2 days after each big day; mornings logged every day.
        val days = (1..14).map { back -> Pacing.Day(d(back), 2, if ((back + 1) % 7 == 3 || (back + 2) % 7 == 3) 4 else 2) }
        val p = Pacing.plan(steps, days, today, 8000)
        assertTrue(p.learned)
        assertEquals(3600, p.baseline)   // 90% of the 4,000 safe-day median
    }

    @Test fun morningAndYesterdayLowerTheTarget() {
        val steps = (1..14).associate { d(it) to 5000 } + (d(1) to 9000)
        val calm = (1..14).map { Pacing.Day(d(it), 1, 2) }
        val base = Pacing.plan(steps, calm, today, 8000)
        val tired = Pacing.plan(steps, calm + Pacing.Day(today, 2, 4), today, 8000)
        assertTrue(tired.target < base.target)
        assertTrue(base.reasons.any { it.contains("yesterday") })
        val severe = Pacing.plan(steps, calm + Pacing.Day(today, 5, 2), today, 8000)
        assertTrue(severe.rest)
        assertEquals(0, severe.target)
    }

    @Test fun neverAboveTheNormalGoal() {
        val steps = (1..20).associate { d(it) to 20000 }
        val days = (1..20).map { Pacing.Day(d(it), 1, 1) }
        assertTrue(Pacing.plan(steps, days, today, 6000).target <= 6000)
    }

    @Test fun statusAndRestDays() {
        assertEquals(Pacing.Status.OK, Pacing.status(1000, 3000))
        assertEquals(Pacing.Status.NEAR, Pacing.status(2800, 3000))
        assertEquals(Pacing.Status.OVER, Pacing.status(3500, 3000))
        val rest = Pacing.restDays(listOf(Pacing.Day("2026-11-10", 0, 0, true), Pacing.Day("2026-11-11", 2, 5), Pacing.Day("2026-11-12", 2, 2)))
        assertEquals(setOf("2026-11-10", "2026-11-11"), rest)
    }

    @Test fun restDayKeepsStreak() {
        // Goal met on the 9th, rest on the 10th, today the 11th: still consecutive.
        assertEquals(1, DayPlan.streakGap("2026-11-09", "2026-11-11", 0, setOf("2026-11-10")))
        assertEquals(2, DayPlan.streakGap("2026-11-09", "2026-11-11", 0))
    }

    @Test fun roundTrip() {
        val days = listOf(Pacing.Day("2026-11-01", 3, 4, false), Pacing.Day("2026-11-02", 0, 0, true))
        assertEquals(days, Pacing.parse(Pacing.serialize(days)))
        assertNotNull(Pacing.parse("garbage|2026-11-01~x~2"))
    }
}
