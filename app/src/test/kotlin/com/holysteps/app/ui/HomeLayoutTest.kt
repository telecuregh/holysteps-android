package com.holysteps.app.ui

import com.holysteps.app.data.*
import com.holysteps.app.ui.screens.*
import org.junit.Assert.*
import org.junit.Test

class HomeLayoutTest {
    private val now = 1_800_000_000_000L
    private val day = WebStore.DAY_MS
    private val end = now + 4 * day
    private val eligible = AppState(trialChecked = true, walkStreakDays = 3)

    @Test fun permissionOffNeverShowsZeroProgress() {
        assertEquals("Turn on step counting", homeStepLabel(AppState(stepPermissionGranted = false), 8000))
    }

    @Test fun offByDefault() = assertFalse(PREVIEW_DEC21_HOME)

    @Test fun timeAndMode() {
        assertEquals("walk_live?prayer=1&mins=10", homeAction(8, true, "story").route)
        assertEquals("prayer_walk", homeAction(12, true, "story").route)
        assertEquals("story", homeAction(18, true, "story").route)
        assertEquals("mindful_walk", homeAction(10, false, "story").route)
        assertEquals("Calm session", homeAction(2, false, "story").label)
    }

    @Test fun offersWaitForEligibility() {
        assertNull(homeOffer(AppState(), now, false).card)
        assertEquals("Start free week", homeOffer(eligible, now, false).pill)
        assertEquals("See plans", homeOffer(eligible.copy(user = UserProfile(trialUsedAt = now - 9 * day)), now, false).card)
    }

    @Test fun trialWinsOverStreak() {
        val user = UserProfile(trialUsedAt = now - 3 * day, planEnds = PlanEnds(end, end, end, end))
        val offer = homeOffer(eligible.copy(user = user), now, false)
        assertEquals("Free week · 4 days left", offer.pill)
        assertNull(offer.card)
    }

    @Test fun noSalesForTeenPaidOrGranted() {
        assertNull(homeOffer(eligible, now, true).card)
        for (user in listOf(UserProfile(adminGrantedPremium = true), UserProfile(isPremium = true),
            UserProfile(planEnds = PlanEnds(fitness = end)))) {
            assertEquals("3-day streak", homeOffer(eligible.copy(user = user), now, false).pill)
            assertNull(homeOffer(eligible.copy(user = user), now, false).card)
        }
    }
}
