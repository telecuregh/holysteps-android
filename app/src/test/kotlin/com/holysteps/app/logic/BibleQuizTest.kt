package com.holysteps.app.logic

import com.holysteps.app.data.BibleQuiz
import org.junit.Assert.*
import org.junit.Test

class BibleQuizTest {
    @Test fun bankIsClean() {
        assertTrue(BibleQuiz.ALL.size >= 140)
        assertEquals("no repeated questions", BibleQuiz.ALL.size, BibleQuiz.ALL.map { it.question }.toSet().size)
        BibleQuiz.ALL.forEach { q ->
            assertEquals(q.question, 3, q.wrong.size)
            assertEquals("four different answers: ${q.question}", 4, (q.wrong + q.answer).toSet().size)
            assertTrue(q.reference.isNotBlank())
        }
    }

    @Test fun sameForEveryoneAndNoRepeatsForWeeks() {
        assertEquals(BibleQuiz.today("2026-11-20"), BibleQuiz.today("2026-11-20"))
        val days = (0 until BibleQuiz.ALL.size / BibleQuiz.PER_DAY).map { com.holysteps.app.data.SeasonDates.plusDays("2026-11-20", it) }
        val asked = days.flatMap { BibleQuiz.today(it) }
        assertEquals(asked.size, asked.toSet().size)
        val q = BibleQuiz.today("2026-11-20").first()
        assertEquals(BibleQuiz.options(q, "2026-11-20"), BibleQuiz.options(q, "2026-11-20"))
        assertTrue(q.answer in BibleQuiz.options(q, "2026-11-20"))
    }

    @Test fun pointsStreakAndLog() {
        assertEquals(0, BibleQuiz.points(0))
        assertEquals(10, BibleQuiz.points(2))
        assertEquals(25, BibleQuiz.points(3))
        assertEquals(3, BibleQuiz.streak(setOf("2026-11-18", "2026-11-19", "2026-11-20"), "2026-11-20"))
        assertEquals(2, BibleQuiz.streak(setOf("2026-11-18", "2026-11-19"), "2026-11-20"))
        val log = mapOf("2026-11-16" to 3, "2026-11-17" to 1, "2026-11-10" to 3)
        assertEquals(log, BibleQuiz.parseLog(BibleQuiz.encodeLog(log)))
        assertEquals(4, BibleQuiz.weekCorrect(log, "2026-11-16"))
        assertTrue(BibleQuiz.parseLog("bad|2026-11-20:9").isEmpty())
    }
}
