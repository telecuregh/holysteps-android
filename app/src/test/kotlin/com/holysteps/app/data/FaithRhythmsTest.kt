package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.DayOfWeek

class FaithRhythmsTest {
    private fun req(id: String, answered: Boolean = false) = PrayerRequest(id, "t$id", "P$id", id.hashCode().toLong().let { if (it < 0) -it else it }, if (answered) 1L else 0L)

    @Test fun everyoneComesUpInTurn() {
        val list = listOf(req("a"), req("b"), req("c"))
        val seen = (0L until 3L).flatMap { PrayerRotation.forToday(list, it) }.map { it.id }.toSet()
        assertEquals(setOf("a", "b", "c"), seen)
        assertEquals(1, PrayerRotation.forToday(list, 5).size)
    }

    @Test fun longerListsShowTwoAndSkipAnswered() {
        val list = listOf(req("a"), req("b"), req("c"), req("d"), req("e", answered = true))
        val today = PrayerRotation.forToday(list, 1)
        assertEquals(2, today.size)
        assertTrue(today.none { it.answered })
        assertTrue(PrayerRotation.forToday(listOf(req("x", true)), 1).isEmpty())
    }

    @Test fun versesSpaceOutWhenRememberedAndComeBackWhenNot() {
        val d = LocalDate.of(2026, 11, 13)
        var cards = VerseReview.sync(emptyMap(), setOf("jn316"), d)
        assertNull(VerseReview.due(cards, d))
        val c = VerseReview.due(cards, d.plusDays(1))!!
        val r1 = VerseReview.answer(c, true, d.plusDays(1))
        assertEquals(d.plusDays(4).toString(), r1.due)
        val r2 = VerseReview.answer(r1, false, d.plusDays(4))
        assertEquals(0, r2.level); assertEquals(d.plusDays(5).toString(), r2.due)
        cards = VerseReview.sync(mapOf("jn316" to r2), emptySet(), d)
        assertTrue(cards.isEmpty())
        assertEquals(mapOf("jn316" to r2), VerseReview.parse(VerseReview.serialize(mapOf("jn316" to r2))))
    }

    @Test fun sundayIsTheNextSunday() {
        val fri = LocalDateTime.of(2026, 11, 13, 9, 0)
        val at = SundayReflection.nextSunday(fri, 18 * 60 + 30)
        assertEquals(DayOfWeek.SUNDAY, at.dayOfWeek); assertEquals(LocalDateTime.of(2026, 11, 15, 18, 30), at)
        assertEquals(LocalDateTime.of(2026, 11, 22, 18, 30), SundayReflection.nextSunday(LocalDateTime.of(2026, 11, 15, 19, 0), 18 * 60 + 30))
    }
}
