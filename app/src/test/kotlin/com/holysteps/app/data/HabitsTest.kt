package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class HabitsTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun windows() {
        assertEquals(Habits.Window.MORNING, Habits.windowOf(6))
        assertEquals(Habits.Window.AFTERNOON, Habits.windowOf(13))
        assertEquals(Habits.Window.EVENING, Habits.windowOf(19))
        assertEquals(Habits.Window.NIGHT, Habits.windowOf(23))
        assertEquals(Habits.Window.NIGHT, Habits.windowOf(2))
    }

    @Test fun needsThreeDaysAtThisTime() {
        val two = listOf(Habits.Use(at(1, 22), "play:a"), Habits.Use(at(2, 22), "play:a"))
        assertTrue(Habits.picksFor(two, at(10, 22, 30), zone).isEmpty())
        val three = two + Habits.Use(at(3, 23), "play:a")
        assertEquals(listOf("play:a" to 3), Habits.picksFor(three, at(10, 22, 30), zone))
    }

    @Test fun otherTimesOfDayDontCount() {
        val morning = (1..5).map { Habits.Use(at(it, 7), "route:devotional") }
        assertTrue(Habits.picksFor(morning, at(10, 22), zone).isEmpty())
        assertEquals("route:devotional", Habits.picksFor(morning, at(10, 8), zone).single().first)
    }

    @Test fun pastMidnightBelongsToTheNightBefore() {
        // Used at 1 am on three nights; at 11 pm it is suggested, and once used tonight it steps aside.
        val uses = (2..4).map { Habits.Use(at(it, 1), "route:sleep") }
        assertEquals("route:sleep", Habits.picksFor(uses, at(10, 23), zone).single().first)
        val tonight = uses + Habits.Use(at(11, 0, 30), "route:sleep")
        assertTrue(Habits.picksFor(tonight, at(11, 1), zone).isEmpty())
    }

    @Test fun recentHabitsRankFirst() {
        val old = (1..4).map { Habits.Use(at(it, 21), "play:old") }
        val recent = (7..9).map { Habits.Use(at(it, 21), "play:new") }
        assertEquals("play:new", Habits.picksFor(old + recent, at(10, 22), zone).first().first)
    }

    @Test fun repeatOpensCountOnceAndOldOnesDrop() {
        val now = at(10, 22)
        val a = Habits.record(emptyList(), Habits.Use(now, "route:sleep"), now)
        val b = Habits.record(a, Habits.Use(now + 60_000, "route:sleep"), now + 60_000)
        assertEquals(1, b.size)
        val ancient = listOf(Habits.Use(now - 90L * 86_400_000L, "route:journal"))
        assertEquals(listOf("route:sleep"), Habits.record(ancient, Habits.Use(now, "route:sleep"), now).map { it.key })
    }

    @Test fun privateAndTabRoutesAreNeverLearned() {
        assertNull(Habits.keyForRoute("freedom"))
        assertNull(Habits.keyForRoute("freedom_urge"))
        assertNull(Habits.keyForRoute("safety"))
        assertNull(Habits.keyForRoute("home"))
        assertEquals("route:sleep", Habits.keyForRoute("sleep"))
        assertEquals("route:walk_session", Habits.keyForRoute("walk_session"))
    }

    @Test fun storageRoundTrips() {
        val l = listOf(Habits.Use(1L, "play:x|y"), Habits.Use(2L, "route:sleep"))
        assertEquals(l, Habits.parse(Habits.serialize(l)))
        assertTrue(Habits.parse("garbage\n\n|x").isEmpty())
    }

    @Test fun nudgeTenMinutesBeforeTheUsualTime() {
        // Sleep story around 10:30 pm on five nights: remind at 10:20 pm tonight.
        val uses = (3..7).map { Habits.Use(at(it, 22, 25 + it), "play:a") }
        val n = Habits.nextNudge(uses, at(10, 18), zone)!!
        assertEquals("play:a", n.key)
        assertEquals(at(10, 22, 20), n.atMs)
    }

    @Test fun noNudgeUntilItIsAStrongHabit() {
        val uses = (3..6).map { Habits.Use(at(it, 22, 30), "play:a") }
        assertNull(Habits.nextNudge(uses, at(10, 18), zone))
    }

    @Test fun nudgeSkipsTonightIfDoneOrAlreadyRemindedToday() {
        val uses = (3..7).map { Habits.Use(at(it, 22, 30), "play:a") }
        val doneTonight = uses + Habits.Use(at(10, 21), "play:a")
        assertEquals(at(11, 22, 20), Habits.nextNudge(doneTonight, at(10, 21, 30), zone)!!.atMs)
        assertEquals(at(11, 22, 20), Habits.nextNudge(uses, at(10, 18), zone, lastNudgeDay = "2026-11-10")!!.atMs)
    }

    @Test fun pastMidnightHabitIsRemindedAfterMidnight() {
        val uses = (3..7).map { Habits.Use(at(it, 0, 40), "route:sleep") }
        val n = Habits.nextNudge(uses, at(10, 20), zone)!!
        assertEquals(at(11, 0, 30), n.atMs)
    }
}
