package com.holysteps.app.today

import com.holysteps.app.data.TodayProgress
import com.holysteps.app.data.TodayProgress.Day
import com.holysteps.app.data.TodayProgress.Step
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ticks, "Day complete" and the streak, across midnight and a skipped day. */
class TodayProgressTest {
    private fun full(days: Map<String, Day>, date: String, at: Long = 1L): Map<String, Day> =
        Step.entries.fold(days) { d, s -> TodayProgress.tick(d, date, s, at).days }

    @Test fun ticksCompleteTheDayOnce() {
        var c = TodayProgress.tick(emptyMap(), "2026-12-18", Step.WORD, 100)
        assertTrue(c.stepDone); assertFalse(c.dayCompleted)
        c = TodayProgress.tick(c.days, "2026-12-18", Step.WORD, 101)
        assertFalse("a second tick of the same step changes nothing", c.stepDone)
        c = TodayProgress.tick(c.days, "2026-12-18", Step.WALK, 102)
        assertFalse(c.dayCompleted)
        c = TodayProgress.tick(c.days, "2026-12-18", Step.CARE, 103)
        assertTrue(c.stepDone); assertTrue(c.dayCompleted)
        val d = c.days.getValue("2026-12-18")
        assertTrue(d.complete); assertEquals(103L, d.completedAt); assertEquals(3, d.doneCount)
    }

    @Test fun untickTakesTheDayBack() {
        val days = full(emptyMap(), "2026-12-18", 50)
        val back = TodayProgress.untick(days, "2026-12-18", Step.CARE)
        assertFalse(back.getValue("2026-12-18").complete); assertEquals(0L, back.getValue("2026-12-18").completedAt)
        assertEquals(0, TodayProgress.streak(back, "2026-12-18"))
        assertEquals(back, TodayProgress.untick(back, "2026-12-18", Step.CARE))
        assertEquals(emptyMap<String, Day>(), TodayProgress.untick(emptyMap(), "2026-12-18", Step.WALK))
    }

    @Test fun aNewDayStartsFresh_andYesterdayStaysAsItWas() {
        var days = full(emptyMap(), "2026-12-18")
        // one minute after midnight: nothing is ticked for the new day
        assertEquals(null, days["2026-12-19"])
        days = TodayProgress.tick(days, "2026-12-19", Step.WORD, 5).days
        assertTrue(days.getValue("2026-12-18").complete)
        assertEquals(Day(wordDone = true), days.getValue("2026-12-19"))
    }

    @Test fun streakAcrossMidnight_todayCountsOnceDone() {
        var days = full(full(emptyMap(), "2026-12-17"), "2026-12-18")
        assertEquals(2, TodayProgress.streak(days, "2026-12-18"))
        // after midnight, before anything is done: yesterday's run still shows
        assertEquals(2, TodayProgress.streak(days, "2026-12-19"))
        days = TodayProgress.tick(days, "2026-12-19", Step.WORD, 9).days
        assertEquals("a half-done today doesn't count yet", 2, TodayProgress.streak(days, "2026-12-19"))
        days = full(days, "2026-12-19")
        assertEquals(3, TodayProgress.streak(days, "2026-12-19"))
    }

    @Test fun aSkippedDayEndsTheStreak() {
        var days = full(full(emptyMap(), "2026-12-15"), "2026-12-16")
        // the 17th is skipped
        assertEquals(0, TodayProgress.streak(days, "2026-12-18"))
        days = full(days, "2026-12-18")
        assertEquals(1, TodayProgress.streak(days, "2026-12-18"))
        // a day with two of three steps is a skipped day too
        days = TodayProgress.tick(TodayProgress.tick(days, "2026-12-19", Step.WORD, 1).days, "2026-12-19", Step.WALK, 1).days
        days = full(days, "2026-12-20")
        assertEquals(1, TodayProgress.streak(days, "2026-12-20"))
    }

    @Test fun streakCrossesMonthsYearsAndLeapDays() {
        var days = emptyMap<String, Day>()
        for (d in listOf("2027-12-30", "2027-12-31", "2028-01-01", "2028-02-28", "2028-02-29", "2028-03-01")) days = full(days, d)
        assertEquals(3, TodayProgress.streak(days, "2028-01-01"))
        assertEquals(3, TodayProgress.streak(days, "2028-03-01"))
        assertEquals(0, TodayProgress.streak(days, "not a date"))
    }

    @Test fun walkTicksItselfAtTheMinutes() {
        assertFalse(TodayProgress.walkReached(9.9, 10)); assertTrue(TodayProgress.walkReached(10.0, 10)); assertTrue(TodayProgress.walkReached(31.0, 20))
        assertFalse(TodayProgress.walkReached(0.0, 0))
    }

    @Test fun theUsersOwnMinutesAreKeptForThatDayOnly() {
        var days = TodayProgress.setWalkMinutes(emptyMap(), "2026-12-18", 25)
        assertEquals(25, days.getValue("2026-12-18").walkMinutes)
        days = TodayProgress.setWalkMinutes(days, "2026-12-18", 500)
        assertEquals(60, days.getValue("2026-12-18").walkMinutes)
        assertEquals(null, days["2026-12-19"])
        days = TodayProgress.tick(days, "2026-12-18", Step.CARE, 4).days
        assertEquals("ticking keeps the minutes", 60, days.getValue("2026-12-18").walkMinutes)
    }

    @Test fun storedTextRoundTrips_andIgnoresDamage() {
        var days = full(emptyMap(), "2026-12-17", 777)
        days = TodayProgress.tick(days, "2026-12-18", Step.WALK, 5).days
        days = TodayProgress.setWalkMinutes(days, "2026-12-18", 35)
        val text = TodayProgress.serialize(days)
        assertEquals("2026-12-17|1|1|1|777|0\n2026-12-18|0|1|0|0|35", text)
        assertEquals(days, TodayProgress.parse(text))
        // the first version of the line (no minutes) still reads
        assertEquals(Day(true, true, true, 777), TodayProgress.parse("2026-12-17|1|1|1|777").getValue("2026-12-17"))
        assertEquals(emptyMap<String, Day>(), TodayProgress.parse(null))
        assertEquals(1, TodayProgress.parse("garbage\n2026-12-18|1|0|0|0\n2026-13|1|1|1|5\n2026-12-19|2|0|0|0\n2026-12-20|1|1|1|x").size)
        // a completed time on a day that isn't complete is not believed
        assertEquals(0L, TodayProgress.parse("2026-12-18|1|0|1|999").getValue("2026-12-18").completedAt)
        // only flags, a time and minutes are ever written: nothing about which verse, tip or thought
        assertTrue(Regex("""^(\d{4}-\d{2}-\d{2}\|[01]\|[01]\|[01]\|\d+\|\d+\n?)+$""").matches(text))
    }

    @Test fun onlyTheLast400DaysAreKept() {
        var days = emptyMap<String, Day>()
        var d = java.time.LocalDate.parse("2025-01-01")
        repeat(450) { days = TodayProgress.tick(days, d.toString(), Step.WORD, 1).days; d = d.plusDays(1) }
        assertEquals(TodayProgress.KEEP_DAYS, days.size)
        assertTrue(d.minusDays(1).toString() in days)
    }
}
