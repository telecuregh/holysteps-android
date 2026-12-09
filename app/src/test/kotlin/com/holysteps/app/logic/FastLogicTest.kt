package com.holysteps.app.logic

import com.holysteps.app.data.FastLogic
import org.junit.Assert.*
import org.junit.Test

class FastLogicTest {
    private val h = 3_600_000L
    private val start = 1_800_000_000_000L

    @Test fun aForgottenFastClosesTwelveHoursAfterItsGoal() {
        assertEquals(start + 12 * h, FastLogic.goalAt(start, 12))
        assertFalse(FastLogic.expired(start, 12, start + 12 * h))          // goal just reached: still open, "Complete fast"
        assertFalse(FastLogic.expired(start, 12, start + 23 * h))
        assertTrue(FastLogic.expired(start, 12, start + 24 * h))
        assertTrue("the tester's 89-hour fast", FastLogic.expired(start, 12, start + 89 * h))
        assertFalse(FastLogic.expired(0L, 12, start))                       // not fasting
        assertTrue("a missing goal counts as 1 hour", FastLogic.expired(start, 0, start + 13 * h))
    }

    @Test fun aStartInTheFutureIsInvalid() {
        assertTrue(FastLogic.invalid(start + h, start))
        assertFalse(FastLogic.invalid(start, start + h))
        assertFalse(FastLogic.invalid(start + 60_000L, start))              // small clock drift is fine
    }
}
