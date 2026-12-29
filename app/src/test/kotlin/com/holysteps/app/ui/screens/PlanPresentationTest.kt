package com.holysteps.app.ui.screens

import com.holysteps.app.data.FreeWeek
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.WebStore
import org.junit.Assert.*
import org.junit.Test

class PlanPresentationTest {
    private val now = 1_800_000_000_000L
    private val server = 9_007_199_254_740_991L
    private val account = WebStore.Account()

    @Test fun permanentGrantsNeverShowDatesCountdownsOrRenewal() {
        for (end in listOf(server, Long.MAX_VALUE)) {
            assertEquals("Gift · You already have this with no end date.", PlanPresentation.profileDetail(end, now, gift = true))
            assertEquals("Faith · You already have this with no end date.", PlanPresentation.accessLine("Faith", end))
            assertEquals(PlanPresentation.NO_END, PlanPresentation.ownedNote(end))
            assertFalse(PlanPresentation.endingSoon(end, now))
        }
    }

    @Test fun absentPlanAndLegacyLifetimeAreDifferent() {
        assertFalse(PlanPresentation.noEnd(0L))
        assertFalse(PlanPresentation.lifetimeGrant(account))
        val legacy = account.copy(isPremium = true, adminGrantedPremium = true)
        assertTrue(PlanPresentation.lifetimeGrant(legacy))
        assertFalse(PlanPresentation.lifetimeGrant(legacy.copy(premiumExpiresAt = now + WebStore.DAY_MS)))
        assertFalse(PlanPresentation.hasOpenEnd(account, emptySet(), PlanEnds(faith = server)))
    }

    @Test fun completeGroupsEquivalentEndsButKeepsMixedTermsSeparate() {
        val ends = PlanEnds(server, Long.MAX_VALUE, server, Long.MAX_VALUE)
        val common = PlanPresentation.completeEnd(Plan.ALL, ends)
        assertEquals(PlanPresentation.NO_END, PlanPresentation.ownedNote(common))
        assertNull(PlanPresentation.completeEnd(setOf(Plan.FAITH), ends))
        val mixed = ends.copy(cycle = now + WebStore.DAY_MS)
        assertNull(PlanPresentation.completeEnd(Plan.ALL, mixed))
        assertEquals("Included in your plan", PlanPresentation.ownedNote(null))
        assertEquals("Included in your plan", PlanPresentation.ownedNote(mixed.cycle))
    }

    @Test fun datedGiftsKeepTheirRealCountdownAndWarning() {
        val tomorrow = now + WebStore.DAY_MS
        assertTrue(PlanPresentation.profileDetail(tomorrow, now, true).startsWith("Gift · Until "))
        assertTrue(PlanPresentation.profileDetail(tomorrow, now).endsWith("1 day left"))
        assertTrue(PlanPresentation.endingSoon(now + 7 * WebStore.DAY_MS, now))
        assertFalse(PlanPresentation.endingSoon(now + 7 * WebStore.DAY_MS + 1, now))
        assertTrue(PlanPresentation.accessLine("Complete", tomorrow).startsWith("Complete runs until "))
    }

    @Test fun freeWeekKeepsItsEndAndIsNotOwned() {
        val end = now + WebStore.TRIAL_DAYS * WebStore.DAY_MS
        val week = PlanEnds(end, end, end, end)
        assertEquals(end, FreeWeek.runningEnd(now, week, now))
        assertEquals(end, PlanPresentation.completeEnd(Plan.ALL, week))
        assertNull(PlanPresentation.completeEnd(week.ownedForPricing(now, now), week))
        assertFalse(PlanPresentation.hasOpenEnd(account, Plan.ALL, week))
        assertTrue(PlanPresentation.FREE_WEEK.contains("no charge"))
    }

    @Test fun overlappingBundleNeverAddsTimeToPermanentAccessForDisplay() {
        for (end in listOf(server, Long.MAX_VALUE)) {
            val mixed = PlanEnds(faith = end, fitness = now + WebStore.DAY_MS)
            val pair = WebStore.choose2(WebStore.Term.YEAR).forPlans(listOf(Plan.FAITH, Plan.FITNESS))
            assertEquals("Yearly · Renews until you cancel.", buyLine(account, mixed, pair, now))
            assertEquals(PlanPresentation.NO_END + "\nYearly · Renews until you cancel.",
                buyLine(account, mixed.copy(fitness = end), pair, now))
            val complete = WebStore.complete(WebStore.Term.MONTH)
            assertEquals("Monthly · Renews until you cancel.", buyLine(account, mixed, complete, now))
            assertEquals(PlanPresentation.NO_END, buyLine(account, PlanEnds(end, end, end, end), complete, now))
        }
    }

    @Test fun giftsUseTheSamePriceForAFixedTerm() {
        for (term in WebStore.Term.entries) {
            val item = WebStore.complete(term)
            assertEquals("${item.priceText} · ${term.days} days", PlanPresentation.giftPrice(item))
        }
        assertTrue(PlanPresentation.GIFT_TERMS.contains("One payment each"))
        assertTrue(PlanPresentation.GIFT_CODE.contains("email"))
    }
}
