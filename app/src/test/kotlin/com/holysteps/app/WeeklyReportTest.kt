package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class WeeklyReportTest {
    private val today = "2026-11-12"
    private fun d(n: Int) = SeasonDates.plusDays(today, -n)

    @Test fun findsWhatHelps() {
        val lightDays = (0 until 28 step 2).map { d(it) }.toSet()
        val checkIns = (0 until 28).map { n -> DailyCheckIn(d(n), mood = if (d(n) in lightDays) 4 else 3, energy = 3, clarity = 3, peace = 4) }
        val r = WeeklyReport.build(WeeklyReport.Input(today, true, 8000, (0 until 14).associate { d(it) to 6000 + it * 100 }, checkIns, emptySet(), lightDays = lightDays, prayerStreak = 5))
        assertTrue(r.hasEnough)
        assertTrue(r.helps.any { it.startsWith("Morning light lifts you") })
        assertEquals(listOf("Body", "Mind", "Faith"), r.sections.map { it.title })
        assertTrue(r.focus.isNotBlank())
    }

    @Test fun shortSleepBecomesTheFocusAndEmptyIsHonest() {
        val sleep = (0 until 7).associate { d(it) to 330 }
        val r = WeeklyReport.build(WeeklyReport.Input(today, false, 8000, emptyMap(), emptyList(), emptySet(), sleepByDay = sleep))
        assertTrue(r.focus.contains("protect your sleep"))
        val empty = WeeklyReport.build(WeeklyReport.Input(today, false, 8000, emptyMap(), emptyList(), emptySet()))
        assertFalse(empty.hasEnough)
        assertTrue(empty.helps.isEmpty())
    }
}
