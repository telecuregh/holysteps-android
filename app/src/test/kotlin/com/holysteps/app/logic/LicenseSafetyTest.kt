package com.holysteps.app.logic

import com.holysteps.app.data.PlanEnds
import org.junit.Assert.assertEquals
import org.junit.Test

/** License safety: a missing/default (0) server plan end must never wipe a saved paid, licensed or granted end. */
class LicenseSafetyTest {
    private val saved = PlanEnds(faith = 100L, fitness = 200L, cycle = 300L, wellness = 400L)

    @Test fun grantClearingRequiresConfirmedLossAndNoOtherCoverage() {
        assertEquals(false, saved.canClearGrant(400L, false, false, 0L))
        assertEquals(false, saved.canClearGrant(399L, true, false, 0L))
        assertEquals(false, saved.canClearGrant(400L, true, true, 0L))
        assertEquals(false, saved.canClearGrant(400L, true, false, 401L))
        assertEquals(true, saved.canClearGrant(400L, true, false, 400L))
    }

    @Test fun missingEndPreservesSavedEnd() {
        assertEquals(100L, PlanEnds().preservingMissingFrom(saved).faith)
    }

    @Test fun allMissingEndsPreserveAllSavedEnds() {
        assertEquals(saved, PlanEnds().preservingMissingFrom(saved))
    }

    @Test fun explicitLaterEndWins() {
        assertEquals(500L, PlanEnds(faith = 500L).preservingMissingFrom(saved).faith)
    }

    @Test fun explicitEarlierEndWins() {
        assertEquals(50L, PlanEnds(faith = 50L).preservingMissingFrom(saved).faith)
    }

    @Test fun partialMissingEndsPreserveOnlyMissingPlans() {
        val merged = PlanEnds(faith = 500L, cycle = 600L).preservingMissingFrom(saved)
        assertEquals(PlanEnds(faith = 500L, fitness = 200L, cycle = 600L, wellness = 400L), merged)
    }

    @Test fun missingEndWithNoSavedEndStaysMissing() {
        assertEquals(PlanEnds(), PlanEnds().preservingMissingFrom(PlanEnds()))
    }

    @Test fun expiredSavedEndIsPreservedNotExtended() {
        val expired = PlanEnds(faith = 10L)
        assertEquals(10L, PlanEnds().preservingMissingFrom(expired).faith)
    }

    @Test fun explicitEndForOnePlanDoesNotChangeOthers() {
        val merged = PlanEnds(wellness = 900L).preservingMissingFrom(saved)
        assertEquals(100L, merged.faith)
        assertEquals(900L, merged.wellness)
    }

    @Test fun preservingMissingEndsIsIdempotent() {
        val once = PlanEnds(faith = 500L).preservingMissingFrom(saved)
        assertEquals(once, once.preservingMissingFrom(saved))
    }
}
