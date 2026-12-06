package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

class MorningStretchTest {
    private val zone = ZoneId.of("America/New_York")
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 11, day, h, m).atZone(zone).toInstant().toEpochMilli()
    private val M = MorningStretch

    @Test fun firstMovementAfterTheNightBringsIt() {
        val mem = MorningStretch.Memory(lastMoveMs = at(10, 22, 40))
        assertTrue(M.shouldOffer(at(11, 6, 50), mem, zone))
    }

    @Test fun notAfterAShortStillOrOutsideTheMorning() {
        assertFalse(M.shouldOffer(at(11, 7), MorningStretch.Memory(lastMoveMs = at(11, 5)), zone))      // moved 2 h ago
        assertFalse(M.shouldOffer(at(11, 13), MorningStretch.Memory(lastMoveMs = at(11, 1)), zone))     // afternoon
        assertFalse(M.shouldOffer(at(11, 2), MorningStretch.Memory(lastMoveMs = at(10, 18)), zone))     // night
    }

    @Test fun onceAMorning() {
        assertFalse(M.shouldOffer(at(11, 8), MorningStretch.Memory(lastMoveMs = at(11, 1), lastShownDay = "2026-11-11"), zone))
        assertFalse(M.shouldOffer(at(11, 8), MorningStretch.Memory(lastMoveMs = at(11, 1), lastOpenedDay = "2026-11-11"), zone))
    }

    @Test fun ignoredThreeMorningsRestsAWeek() {
        var m = MorningStretch.Memory()
        for (d in 1..3) m = M.afterOffer(m, LocalDate.of(2026, 11, d))
        assertEquals(2, m.ignoredInARow)
        m = M.afterOffer(m, LocalDate.of(2026, 11, 4))
        assertEquals("2026-11-11", m.restUntilDay)
        assertNull(m.lastShownDay)
        assertFalse(M.shouldOffer(at(10, 7), m.copy(lastMoveMs = at(9, 22)), zone))
        assertTrue(M.shouldOffer(at(11, 7), m.copy(lastMoveMs = at(10, 22)), zone))
    }

    @Test fun openingResetsTheIgnoreCount() {
        val m = M.afterOffer(MorningStretch.Memory(lastShownDay = "2026-11-01", lastOpenedDay = "2026-11-01", ignoredInARow = 2), LocalDate.of(2026, 11, 2))
        assertEquals(0, m.ignoredInARow)
    }

    @Test fun routineIsThreeMinutesAndReadsRightInBothModes() {
        val faith = routineById(M.ROUTINE_ID, faith = true)!!
        assertEquals(180, faith.steps.sumOf { it.seconds })
        val wellness = routineById(M.ROUTINE_ID, faith = false)!!
        assertTrue(wellness.steps.none { it.cue.contains("Lord") })
    }
}
