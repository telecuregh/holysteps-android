package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DayNudgesTest {
    private fun snap(steps: Int = 2000, target: Int = 8000, rest: Boolean = false, streak: Int = 5, prayed: Boolean = false) =
        DayNudges.Snapshot("2026-11-13", steps, target, rest, streak, prayed, true)

    @Test fun catchUpOnlyWhenWellBehind() {
        assertNull(DayNudges.catchUp(snap(), 4000))                      // half way: fine
        val (min, reach, full) = DayNudges.catchUp(snap(), 3000)!!
        assertEquals(30, min); assertEquals(6000, reach); assertFalse(full)
    }

    @Test fun catchUpReachesTheGoalWhenItCan() {
        val (min, reach, full) = DayNudges.catchUp(snap(target = 4000), 1700)!!
        assertEquals(25, min); assertEquals(4000, reach); assertTrue(full)
    }

    @Test fun silentOnRestDays() {
        assertNull(DayNudges.catchUp(snap(rest = true), 0))
        assertNull(DayNudges.catchUp(snap(target = 0), 0))
        assertFalse(DayNudges.streakAtRisk(snap(rest = true), "2026-11-13"))
    }

    @Test fun streakSaverOnlyWhenItWouldBreakToday() {
        assertTrue(DayNudges.streakAtRisk(snap(), "2026-11-13"))
        assertFalse(DayNudges.streakAtRisk(snap(prayed = true), "2026-11-13"))
        assertFalse(DayNudges.streakAtRisk(snap(streak = 0), "2026-11-13"))
        assertFalse(DayNudges.streakAtRisk(snap(), "2026-11-14"))
    }

    @Test fun timesFollowTheUsualWithSafeBounds() {
        assertEquals(15 * 60 + 30, DayNudges.stepsMinute(null))
        assertEquals(17 * 60, DayNudges.stepsMinute(17 * 60))
        assertEquals(14 * 60, DayNudges.stepsMinute(12 * 60))
        assertEquals(21 * 60, DayNudges.streakMinute(null))
        assertEquals(22 * 60 + 30, DayNudges.streakMinute(1500))       // usually up till 1 am: still by 10:30 pm
    }

    @Test fun snapshotRoundTrips() {
        val s = snap()
        assertEquals(s, DayNudges.parse(DayNudges.serialize(s)))
        assertNull(DayNudges.parse("x|y"))
    }
}
