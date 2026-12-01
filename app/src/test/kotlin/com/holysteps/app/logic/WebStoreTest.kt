package com.holysteps.app.logic

import com.holysteps.app.data.BillingPeriod
import com.holysteps.app.data.PlanReminder
import com.holysteps.app.data.PlanTier
import com.holysteps.app.data.WebCheckout
import com.holysteps.app.data.WebStore
import com.holysteps.app.data.WebStore.Account
import com.holysteps.app.data.WebStore.License
import com.holysteps.app.data.WebStore.Outcome
import org.junit.Assert.*
import org.junit.Test

/** The website store's rules. Must match HolySteps-admin's storeCore (test/store.test.ts) and firestore.rules. */
class WebStoreTest {
    private val d = WebStore.DAY_MS
    private val now = 1_794_430_000_000L
    private fun licensed(tier: Int, endsInDays: Long) =
        Account(isPremium = true, adminGrantedPremium = true, redeemedLicenseCode = "GIFT-AAAA2222", subscriptionTier = tier, premiumExpiresAt = now + endsInDays * d)

    @Test fun planIdsMatchTheStore() {
        assertEquals("holysteps_family_yearly", WebStore.planId(PlanTier.FAMILY, BillingPeriod.YEARLY))
        assertEquals("holysteps_basic_monthly", WebStore.planId(PlanTier.BASIC, BillingPeriod.MONTHLY))
        assertEquals("holysteps_maximum_yearly", WebStore.planId(PlanTier.MAXIMUM, BillingPeriod.YEARLY))
        assertEquals(30, WebStore.days(BillingPeriod.MONTHLY))
        assertEquals(365, WebStore.days(BillingPeriod.YEARLY))
    }

    @Test fun aFirstLicenseStartsNowAndTheSamePlanAgainStacks() {
        assertEquals(Outcome.Ok(4, now + 30 * d, false), WebStore.planAfterLicense(Account(), License(4, 30), now))
        assertEquals(Outcome.Ok(4, now + 375 * d, true), WebStore.planAfterLicense(licensed(4, 10), License(4, 365), now))
        assertEquals(Outcome.Ok(4, now + 30 * d, false), WebStore.planAfterLicense(licensed(4, -3), License(4, 30), now))
        // Older Maximum codes carry no plan (0) and count as Maximum, so they stack with a Maximum license.
        assertEquals(Outcome.Ok(0, now + 370 * d, true), WebStore.planAfterLicense(licensed(7, 5), License(0, 365), now))
    }

    @Test fun higherPlansStartNowAndLowerOnesWait() {
        assertEquals(Outcome.Ok(6, now + 365 * d, false), WebStore.planAfterLicense(licensed(2, 100), License(6, 365), now))
        assertEquals(Outcome.HigherPlan(6, now + 100 * d), WebStore.planAfterLicense(licensed(6, 100), License(1, 30), now))
        assertTrue(WebStore.planAfterLicense(licensed(6, -1), License(1, 30), now) is Outcome.Ok)
        val play = Account(isPremium = true, subscriptionTier = 5, playExpiresAt = now + 9 * d)
        assertTrue(WebStore.planAfterLicense(play, License(3, 30), now) is Outcome.HigherPlan)
    }

    @Test fun permanentAccessIsNeverSwappedForATerm() {
        val life = Account(isPremium = true, adminGrantedPremium = true, subscriptionTier = 7)
        assertEquals(Outcome.Lifetime(7), WebStore.planAfterLicense(life, License(7, 365), now))
        assertEquals(Outcome.Ok(0, 0L, false), WebStore.planAfterLicense(life, License(0, 0), now))
    }

    @Test fun aGrantHoldsUntilItsEndDate() {
        assertTrue(WebStore.grantActive(licensed(4, 1), now))
        assertFalse(WebStore.grantActive(licensed(4, -1), now))
        assertTrue(WebStore.grantActive(Account(isPremium = true, adminGrantedPremium = true), now))       // no end date
        assertFalse(WebStore.grantActive(Account(isPremium = true, subscriptionTier = 4), now))             // Play, not a grant
        assertFalse(WebStore.grantActive(Account(), now))
    }

    @Test fun whatTheBuyButtonSays() {
        assertEquals(WebStore.BuyNote.Starts, WebStore.buyNote(Account(), PlanTier.FIT, BillingPeriod.MONTHLY, now))
        assertEquals(WebStore.BuyNote.AddsToEnd(now + 40 * d), WebStore.buyNote(licensed(4, 10), PlanTier.FIT, BillingPeriod.MONTHLY, now))
        assertEquals(WebStore.BuyNote.Replaces(2, now + 10 * d), WebStore.buyNote(licensed(2, 10), PlanTier.FAMILY, BillingPeriod.YEARLY, now))
        assertEquals(WebStore.BuyNote.Blocked(6, now + 10 * d), WebStore.buyNote(licensed(6, 10), PlanTier.BASIC, BillingPeriod.MONTHLY, now))
        assertEquals(WebStore.BuyNote.HasLifetime, WebStore.buyNote(Account(isPremium = true, adminGrantedPremium = true), PlanTier.FIT, BillingPeriod.YEARLY, now))
    }

    @Test fun anOlderPlaySubscriptionToAHigherPlanStillCounts() {
        assertNull(WebStore.combinedTier(null, PlanTier.BASIC))                 // an older code is everything
        assertEquals(PlanTier.MAXIMUM, WebStore.combinedTier(PlanTier.FAMILY, PlanTier.MAXIMUM))
        assertEquals(PlanTier.FAMILY, WebStore.combinedTier(PlanTier.FAMILY, PlanTier.BASIC))
        assertEquals(PlanTier.FIT, WebStore.combinedTier(PlanTier.FIT, null))
    }

    @Test fun daysLeftRoundUp() {
        assertEquals(1, WebStore.daysLeft(now + 1, now))
        assertEquals(30, WebStore.daysLeft(now + 30 * d, now))
        assertNull(WebStore.daysLeft(now, now))
        assertNull(WebStore.daysLeft(0L, now))
    }

    @Test fun checkoutOnlyOpensTheStoresOwnPages() {
        assertTrue(WebCheckout.allowedUrl("https://holysteps.org/?plan=holysteps_fit_monthly&mode=faith&link=abc#pricing"))
        assertFalse(WebCheckout.allowedUrl("http://holysteps.org/"))
        assertFalse(WebCheckout.allowedUrl("https://holysteps.org.evil.example/"))
        assertFalse(WebCheckout.allowedUrl("https://user@holysteps.org/"))
        assertFalse(WebCheckout.allowedUrl("https://holysteps.org:8443/"))
        assertEquals("https://holysteps.org/?plan=holysteps_fit_yearly&mode=wellness#pricing", WebCheckout.plainUrl("holysteps_fit_yearly", false))
    }

    @Test fun remindersSayWhatToDo() {
        val (title, body) = PlanReminder.text("soon", "Family")
        assertEquals("Your Family plan ends in 3 days", title)
        assertTrue(body.contains("Tap to keep it going"))
        assertEquals("Your Family plan has ended", PlanReminder.text("ended", "Family").first)
    }
}
