package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class NightSessionTest {
    private fun at(d: Int, h: Int) = LocalDateTime.of(2026, 11, d, h, 15)

    @Test fun fellAsleepPartWayIsOffered() {
        val r = NightSession.resumeFor("s1", "The Lighthouse", 12, 40, false, at(12, 23))!!
        assertEquals(12, r.line); assertEquals("2026-11-12", r.day)
    }

    @Test fun afterMidnightBelongsToTheNightBefore() {
        assertEquals("2026-11-12", NightSession.resumeFor("s1", "t", 12, 40, false, at(13, 1))!!.day)
    }

    @Test fun notWhenFinishedNearTheEndBarelyStartedOrDaytime() {
        assertNull(NightSession.resumeFor("s1", "t", 12, 40, true, at(12, 23)))
        assertNull(NightSession.resumeFor("s1", "t", 38, 40, false, at(12, 23)))
        assertNull(NightSession.resumeFor("s1", "t", 0, 40, false, at(12, 23)))
        assertNull(NightSession.resumeFor("s1", "t", 12, 40, false, at(12, 14)))
    }

    @Test fun keptForAFewDaysAndStoredSafely() {
        val r = NightSession.Resume("s1", "A | title", 3, 9, "2026-11-10")
        assertEquals(r, NightSession.parse(NightSession.serialize(r)))
        assertTrue(NightSession.fresh(r, LocalDate.of(2026, 11, 13)))
        assertFalse(NightSession.fresh(r, LocalDate.of(2026, 11, 14)))
        assertNull(NightSession.parse("junk"))
    }

    @Test fun continueStartsOnceAtTheArmedLine() {
        NightSession.arm(NightSession.Resume("s1", "t", 7, 20, "2026-11-12"))
        assertEquals(0, NightSession.takeStart("other"))
        NightSession.arm(NightSession.Resume("s1", "t", 7, 20, "2026-11-12"))
        assertEquals(7, NightSession.takeStart("s1"))
        assertEquals(0, NightSession.takeStart("s1"))
    }
}
