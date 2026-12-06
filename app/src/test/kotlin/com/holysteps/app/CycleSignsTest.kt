package com.holysteps.app

import com.holysteps.app.data.CycleSigns
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.*
import org.junit.Test

class CycleSignsTest {
    private fun d(n: Int) = SeasonDates.plusDays("2026-11-01", n)

    @Test fun temperatureShiftThreeOverSix() {
        val temps = listOf(97.2, 97.3, 97.1, 97.4, 97.3, 97.2, 97.1, 97.8, 97.9, 97.8, 97.9)
        val days = temps.mapIndexed { i, t -> CycleSigns.Day(d(i), bbtF = t) }.associateBy { it.date }
        assertEquals(d(6), CycleSigns.bbtOvulation(days, d(0), d(20)))
        val flat = (0..10).map { CycleSigns.Day(d(it), bbtF = 97.3) }.associateBy { it.date }
        assertNull(CycleSigns.bbtOvulation(flat, d(0), d(20)))
    }

    @Test fun priorityAndRoundTrip() {
        val days = mapOf(d(12) to CycleSigns.Day(d(12), mucus = CycleSigns.Mucus.EGG_WHITE), d(13) to CycleSigns.Day(d(13), mucus = CycleSigns.Mucus.EGG_WHITE, sex = CycleSigns.Sex.PROTECTED))
        assertEquals(d(13) to CycleSigns.Source.MUCUS, CycleSigns.ovulation(d(14), emptySet(), days))
        assertEquals(CycleSigns.Source.LH, CycleSigns.ovulation(d(14), setOf(d(12)), days).second)
        assertEquals(d(14) to CycleSigns.Source.CALENDAR, CycleSigns.ovulation(d(14), emptySet(), emptyMap()))
        assertEquals(days, CycleSigns.parse(CycleSigns.serialize(days.values)))
    }

    @Test fun normalsAndPregnancy() {
        val starts = listOf("2026-08-01", "2026-08-29", "2026-09-27", "2026-10-24")
        val n = CycleSigns.normals(starts, 5, 28)
        assertTrue(n.all { it.ok })
        assertFalse(CycleSigns.normals(listOf("2026-08-01", "2026-09-20"), 9, 28).all { it.ok })
        val due = CycleSigns.dueFromLastPeriod("2026-11-01")
        assertEquals(1, CycleSigns.weekFromDue(due, "2026-11-01"))
        // Completed weeks, the way doctors count (ACOG): the day before the due date is 39 weeks 6 days.
        assertEquals(39, CycleSigns.weekFromDue(due, SeasonDates.plusDays(due, -1)))
        assertEquals(40, CycleSigns.weekFromDue(due, due))
        assertNull(CycleSigns.weekFromDue(due, SeasonDates.plusDays(due, 30)))
    }
}

class BibleAndKidsTest {
    @Test fun highlightsToggleAndRoundTrip() {
        val h = com.holysteps.app.data.Bible.Highlight("John", 3, 16, com.holysteps.app.data.Bible.Color.GOLD, "For God so loved", "KJV", 1L)
        val one = com.holysteps.app.data.Bible.toggle(emptyList(), h)
        assertEquals(1, one.size)
        val recolor = com.holysteps.app.data.Bible.toggle(one, h.copy(color = com.holysteps.app.data.Bible.Color.SKY))
        assertEquals(com.holysteps.app.data.Bible.Color.SKY, recolor.single().color)
        assertTrue(com.holysteps.app.data.Bible.toggle(recolor, h.copy(color = com.holysteps.app.data.Bible.Color.SKY)).isEmpty())
        assertEquals(recolor, com.holysteps.app.data.Bible.parseHighlights(com.holysteps.app.data.Bible.serialize(recolor)))
        assertEquals("John 3:16", h.ref)
        val t = com.holysteps.app.data.Bible.parse("""{"id":"KJV","name":"K","books":[{"n":"Genesis","c":[["In the beginning","And the earth"]]}]}""")
        assertEquals("And the earth", t.chapter("Genesis", 1)[1])
    }

    @Test fun kidsAndQuestions() {
        val k = listOf(com.holysteps.app.data.Kids.Profile("a", "Mia", 4, "🦁"))
        assertEquals(k, com.holysteps.app.data.Kids.parse(com.holysteps.app.data.Kids.serialize(k)))
        assertTrue(com.holysteps.app.data.Kids.prayersFor(4).all { it.young })
        assertTrue(com.holysteps.app.data.Kids.prayersFor(9).size > com.holysteps.app.data.Kids.prayersFor(4).size)
        assertNotEquals(com.holysteps.app.data.Kids.hashPin("1234", "s"), com.holysteps.app.data.Kids.hashPin("1235", "s"))
        assertEquals(com.holysteps.app.data.DailyQuestion.forDay(5), com.holysteps.app.data.DailyQuestion.forDay(5 + com.holysteps.app.data.DailyQuestion.QUESTIONS.size.toLong()))
        assertTrue(com.holysteps.app.data.DailyQuestion.isToday(1_000L, 2_000L))
    }

    @Test fun everyPictureWeekHasASizeLineWithALength() {
        assertEquals("About the size of an avocado · 4.6 in (11.6 cm), head to bottom", com.holysteps.app.data.CycleSigns.sizeLine(16))
        assertEquals("About the size of a banana · 10.1 in (26 cm), head to heel", com.holysteps.app.data.CycleSigns.sizeLine(20))
        assertEquals("About the size of a poppy seed · under 1 in (0.1 cm), head to bottom", com.holysteps.app.data.CycleSigns.sizeLine(4))
        (4..40).forEach { w -> assertTrue("week $w", com.holysteps.app.data.CycleSigns.sizeLine(w).contains(" cm)")) }
        // Lengths only grow from week to week within each way of measuring.
        assertEquals("🥑", com.holysteps.app.data.CycleSigns.sizeEmoji(16))
    }

    @Test fun predictedCycleLengthLearnsFromRecentTypicalCycles() {
        val c = com.holysteps.app.data.CycleSigns
        // No logs: the entered length.
        assertEquals(28, c.predictedCycleLength(emptyList(), 28))
        // One logged cycle of 32 days next to an entered 28: blended, not jumped.
        assertEquals(30, c.predictedCycleLength(listOf("2026-01-01", "2026-02-02"), 28))
        // Steady 30-day cycles with one missed log (a 60-day gap) left out as atypical.
        val starts = listOf("2026-01-01", "2026-01-31", "2026-03-02", "2026-05-01", "2026-05-31", "2026-06-30")
        assertEquals(30, c.predictedCycleLength(starts, 28))
    }

    @Test fun aLatePeriodIsReportedNotRolledOver() {
        val c = com.holysteps.app.data.CycleSigns
        assertEquals(0, c.daysLate("2026-10-01", 28, "2026-10-29"))   // due today
        assertEquals(3, c.daysLate("2026-10-01", 28, "2026-11-01"))   // 3 days late
        assertEquals(0, c.daysLate("2026-01-01", 28, "2026-11-01"))   // long past due: logging stopped
        assertEquals(0, c.daysLate("", 28, "2026-11-01"))
    }
}
