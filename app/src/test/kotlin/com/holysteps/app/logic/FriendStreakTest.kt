package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class FriendStreakTest {
    private val circle = HabitCircleDoc(templateId = FRIEND_STREAK_ID, memberUids = listOf("me", "sam"), inviteCode = "HABIT-ABC")
    private fun ci(uid: String, date: String) = HabitCheckinDoc(uid = uid, date = date)
    private val names = mapOf("sam" to HabitMemberDoc(displayName = "Sam"))

    @Test fun growsOnlyOnDaysBothShowUp() {
        val c = listOf(
            ci("me", "2026-11-17"), ci("sam", "2026-11-17"),
            ci("me", "2026-11-18"), ci("sam", "2026-11-18"),
            ci("me", "2026-11-19"),                          // Sam missed: breaks the run
            ci("me", "2026-11-20"), ci("sam", "2026-11-20")
        )
        val s = friendStreakInfo("id", circle, "me", names, c, "2026-11-20")
        assertEquals(1, s.streak)
        assertEquals(2, s.best)
        assertTrue(s.meToday && s.friendToday)
        assertFalse(s.atRisk)
        assertEquals("Sam", s.friendName)
    }

    @Test fun todayStillOpenKeepsYesterdaysRun() {
        val c = listOf(ci("me", "2026-11-18"), ci("sam", "2026-11-18"), ci("me", "2026-11-19"), ci("sam", "2026-11-19"), ci("me", "2026-11-20"))
        val s = friendStreakInfo("id", circle, "me", names, c, "2026-11-20")
        assertEquals(2, s.streak)
        assertTrue(s.meToday)
        assertFalse(s.friendToday)
        assertTrue(s.atRisk)
    }

    @Test fun waitingForFriend() {
        val solo = circle.copy(memberUids = listOf("me"))
        val s = friendStreakInfo("id", solo, "me", emptyMap(), listOf(ci("me", "2026-11-20")), "2026-11-20")
        assertTrue(s.waitingForFriend)
        assertEquals(0, s.streak)
        assertFalse(s.atRisk)
    }

    @Test fun prayOrReadCounts() {
        assertTrue(solo(HabitProof.PRAY_OR_READ) in setOf("faith"))
        assertTrue(circle.isFriendStreak)
        assertEquals(FRIEND_STREAK_TEMPLATE, habitTemplateById(FRIEND_STREAK_ID))
    }
    private fun solo(p: HabitProof) = habitProofRoute(p)
}
