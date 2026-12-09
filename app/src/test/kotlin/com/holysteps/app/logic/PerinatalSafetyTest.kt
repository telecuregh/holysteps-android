package com.holysteps.app.logic

import com.holysteps.app.data.CycleGoal
import com.holysteps.app.data.PerinatalSafety
import com.holysteps.app.data.Postpartum
import org.junit.Assert.*
import org.junit.Test

class PerinatalSafetyTest {
    private val today = "2026-12-06"

    @Test fun pregnancyAndRecentBirthTurnOnSaferThresholds() {
        assertEquals(PerinatalSafety.Source.PREGNANCY,
            PerinatalSafety.resolve(CycleGoal.PREGNANT, emptyList(), emptyList(), today).source)
        assertEquals(PerinatalSafety.Source.RECENT_BIRTH,
            PerinatalSafety.resolve(CycleGoal.TRACK, listOf("2026-01-01"), emptyList(), today).source)
    }

    @Test fun birthEvidenceExpiresAndFutureDatesAreRejected() {
        assertFalse(PerinatalSafety.resolve(CycleGoal.TRACK, listOf("2025-12-05"), emptyList(), today).active)
        assertFalse(PerinatalSafety.resolve(CycleGoal.TRACK, listOf("2026-12-07"), emptyList(), today).active)
    }

    @Test fun onlyTheMothersRecentPostpartumCheckCountsAsPhysicalContext() {
        fun check(role: Postpartum.Role) = Postpartum.Check("2026-11-20", role, List(9) { 0 }, List(2) { 0 })
        assertTrue(PerinatalSafety.resolve(CycleGoal.TRACK, emptyList(), listOf(check(Postpartum.Role.MOM)), today).active)
        assertFalse(PerinatalSafety.resolve(CycleGoal.TRACK, emptyList(), listOf(check(Postpartum.Role.PARTNER)), today).active)
        assertFalse(PerinatalSafety.resolve(CycleGoal.TRACK, emptyList(), listOf(check(Postpartum.Role.SUPPORTER)), today).active)
    }

    @Test fun undatedPostpartumModeFailsSafeAndIsIdentifiable() {
        val status = PerinatalSafety.resolve(CycleGoal.POSTPARTUM, emptyList(), emptyList(), today)
        assertTrue(status.active)
        assertFalse(status.dated)
        assertEquals(PerinatalSafety.Source.UNDATED_POSTPARTUM, status.source)
    }
}
