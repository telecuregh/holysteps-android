package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class NewParentCareTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private fun at(date: String, h: Int, m: Int = 0): Long {
        val c = java.util.Calendar.getInstance(utc); val (y, mo, d) = date.split("-").map { it.toInt() }
        c.clear(); c.set(y, mo - 1, d, h, m, 0); return c.timeInMillis
    }
    private fun feed(t: Long) = BabyLog.Entry("f$t", "b", BabyLog.Kind.BOTTLE, t)

    @Test fun nightWakesCountsSeparateWakeUpsOnly() {
        val e = listOf(feed(at("2026-11-13", 23)), feed(at("2026-11-14", 2)), feed(at("2026-11-14", 2, 10)), feed(at("2026-11-14", 5)),
            feed(at("2026-11-14", 14)))   // an afternoon feed doesn't count
        assertEquals(3, NewParentCare.nightWakes(e, "2026-11-14", utc))
        assertNull(NewParentCare.nightWakes(e, "2026-11-10", utc))
    }

    @Test fun moodAfterRoughNightsIsCalledOut() {
        val moods = mapOf("a" to 2, "b" to 2, "c" to 1, "d" to 4, "e" to 4, "f" to 5)
        val wakes = mapOf("a" to 5, "b" to 4, "c" to 6, "d" to 1, "e" to 2, "f" to 0)
        assertTrue(NewParentCare.nightsInsight(moods, wakes)!!.startsWith("Your mood is clearly lower"))
        assertNull(NewParentCare.nightsInsight(moods.filterKeys { it != "a" && it != "b" }, wakes))
    }

    @Test fun nightShiftsSplitTheNightInHalf() {
        val s = NewParentCare.nightShifts(22 * 60, 6 * 60, breastfeeding = false)
        assertEquals(2, s.size)
        assertEquals("10:00 pm", s[0].from); assertEquals("2:00 am", s[0].to); assertEquals("6:00 am", s[1].to)
        assertTrue(NewParentCare.nightShifts(22 * 60, 23 * 60, false).isEmpty())
        assertEquals("Your partner", NewParentCare.nightShifts(22 * 60, 6 * 60, breastfeeding = true)[0].who)
    }

    @Test fun nextCheckupFollowsBabyAge() {
        assertEquals("2-month" to 11, NewParentCare.nextCheckup("2026-09-25", "2026-11-14"))
        assertEquals("1-month" to 30, NewParentCare.nextCheckup("2026-11-14", "2026-11-14"))
        assertNull(NewParentCare.nextCheckup("2025-01-01", "2026-11-14"))
    }

    @Test fun lowStreakCountsTheLastTwoWeeks() {
        val moods = (0 until 20).associate { SeasonDates.plusDays("2026-11-14", -it) to (if (it % 2 == 0) 2 else 4) }
        assertEquals(7, NewParentCare.lowStreak(moods, "2026-11-14"))
    }

    @Test fun doctorSummaryListsChecksAndMoods() {
        val c = Postpartum.Check("2026-11-01", Postpartum.Role.MOM, List(9) { 1 }, listOf(1, 1))
        val text = NewParentCare.doctorSummary(listOf(c), mapOf("2026-11-14" to 2), "2026-11-14")
        assertTrue(text.contains("2026-11-01: mood 9/27, worry 2/6"))
        assertFalse("no instrument names (review M1)", text.contains("PHQ") || text.contains("GAD"))
        assertTrue(text.contains("1 days low or very low"))
    }

    @Test fun everySessionHasSteps() {
        NewParentCare.SESSIONS.forEach { assertTrue(it.id, it.steps.size >= 5) }
        assertEquals(12, NewParentCare.CIRCLE_PROMPTS.size)
    }
}
