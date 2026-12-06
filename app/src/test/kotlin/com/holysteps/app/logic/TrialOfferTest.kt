package com.holysteps.app.logic

import com.holysteps.app.data.AppState
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.trialOffered
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The free week is offered only where it can really start; once it was had (here or on this phone) it isn't shown. */
class TrialOfferTest {
    private val now = 1_800_000_000_000L
    private val fresh = AppState(user = UserProfile(), trialChecked = true, trialBlocked = null)

    @Test fun offeredWhenNeverUsedAndTheServerSaysItCanStart() = assertTrue(fresh.trialOffered(now))

    @Test fun notOfferedUntilTheServerHasAnswered() = assertFalse(fresh.copy(trialChecked = false).trialOffered(now))

    @Test fun notOfferedOnceUsedEvenAfterItEnded() =
        assertFalse(fresh.copy(user = UserProfile(trialUsedAt = now - 30L * 86_400_000L)).trialOffered(now))

    @Test fun notOfferedWhenThisPhoneAlreadyHadOne() =
        assertFalse(fresh.copy(trialBlocked = "This phone has already had a free week.").trialOffered(now))

    @Test fun notOfferedWithAPlanRunning() =
        assertFalse(fresh.copy(user = UserProfile(planEnds = PlanEnds(faith = now + 86_400_000L))).trialOffered(now))
}
