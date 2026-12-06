package com.holysteps.app.logic

import com.holysteps.app.data.habitProgressWorthSending
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HabitProgressTest {
    @Test fun firstOfTheDayIsSent() = assertTrue(habitProgressWorthSending("", -1, "2026-11-18", 0))
    @Test fun smallMovesAreNotSent() = assertFalse(habitProgressWorthSending("2026-11-18", 40, "2026-11-18", 43))
    @Test fun fivePointsIsSent() = assertTrue(habitProgressWorthSending("2026-11-18", 40, "2026-11-18", 45))
    @Test fun reachingTheGoalIsAlwaysSent() = assertTrue(habitProgressWorthSending("2026-11-18", 98, "2026-11-18", 100))
    @Test fun sameValueIsNotSentAgain() = assertFalse(habitProgressWorthSending("2026-11-18", 100, "2026-11-18", 100))
    @Test fun aNewDayStartsAgain() = assertTrue(habitProgressWorthSending("2026-11-17", 100, "2026-11-18", 0))
}

class CheerRankingTest {
    private fun cheer(to: String, at: Long) = com.holysteps.app.data.HabitCheerDoc("x", "X", to, "👏", "2026-11-18", at)

    @Test fun mostCheeredComesFirst() {
        val r = com.holysteps.app.data.cheerRanking(listOf(cheer("a", 1), cheer("b", 2), cheer("b", 3)), listOf("a", "b"))
        org.junit.Assert.assertEquals(listOf("b" to 2, "a" to 1), r)
    }

    @Test fun peopleWhoLeftAreNotCounted() {
        val r = com.holysteps.app.data.cheerRanking(listOf(cheer("gone", 1), cheer("a", 2)), listOf("a"))
        org.junit.Assert.assertEquals(listOf("a" to 1), r)
    }
}
