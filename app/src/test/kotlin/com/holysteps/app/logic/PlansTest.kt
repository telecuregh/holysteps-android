package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class PlansTest {
    private fun user(premium: Boolean = true, tier: PlanTier? = null, admin: Boolean = false) =
        UserProfile(isPremium = premium, subscriptionTier = tier, adminGrantedPremium = admin)

    @Test fun sevenPlansInOrderWithRisingPrices() {
        assertEquals(7, PlanTier.entries.size)
        assertEquals((1..7).toList(), PlanTier.entries.map { it.rank })
        PlanTier.entries.zipWithNext().forEach { (a, b) ->
            assertTrue(b.monthlyUsd > a.monthlyUsd && b.yearlyUsd > a.yearlyUsd)
        }
        PlanTier.entries.forEach { t ->
            assertTrue(t.yearlyUsd < t.monthlyUsd * 12)
            assertTrue(t.yearlySavingPercent in 15..18)
            assertTrue(t.adds.isNotEmpty())
        }
        assertEquals("$1.99", PlanTier.BASIC.priceText(BillingPeriod.MONTHLY))
        assertEquals("$149.99", PlanTier.MAXIMUM.priceText(BillingPeriod.YEARLY))
    }

    @Test fun productIdsAreUniqueAndDoNotClashWithOldOnes() {
        val ids = PlanTier.entries.map { it.skuId } + SubscriptionPlan.entries.map { it.skuId }
        assertEquals(ids.size, ids.toSet().size)
        PlanTier.entries.forEach { assertEquals(it, PlanTier.fromSku(it.skuId)) }
        assertNull(PlanTier.fromSku("holysteps_premium_annual"))
        assertEquals(listOf("monthly", "yearly"), BillingPeriod.entries.map { it.basePlanId })
    }

    @Test fun freeUserCanUseNothingPaid() {
        val u = user(premium = false)
        assertEquals(0, u.planRank())
        // Reading and hearing the Bible, with highlights and notes, is free for everyone (FREE_LIKE_BIBLE_APPS);
        // nothing else opens, and nothing at all is paid for.
        Feature.entries.forEach {
            assertEquals(it.name, it in FREE_LIKE_BIBLE_APPS, u.canUse(it))
            assertFalse(it.name, u.hasPaid(it))
        }
        assertEquals("Free", u.planName())
    }

    @Test fun eachPlanUnlocksItsOwnFeaturesAndEverythingBelow() {
        // The tier ladder itself (effectiveRank) is unchanged; local-only never opens anything from a stored tier.
        PlanTier.entries.forEach { t ->
            assertEquals(t.rank, effectiveRank(true, t))
            val u = user(tier = t)
            Feature.entries.filter { it.minTier.rank > 0 }.forEach { f -> assertFalse("${t.name}/${f.name}", u.hasPaid(f)) }
        }
    }

    @Test fun oldPremiumCodesAndGrantsOpenNothingInLocalOnly() {
        assertEquals(7, effectiveRank(true, null))
        assertEquals(0, user(tier = null).planRank())
        assertEquals(0, user(tier = PlanTier.MAXIMUM, admin = true).planRank())
        assertEquals(0, user(premium = false, tier = PlanTier.MAXIMUM).planRank())
    }

    @Test fun habitCircleLimitsRiseWithThePlan() {
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, user(premium = false).habitCircleLimit())
        // A stored older tier counts for nothing in local-only.
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, user(tier = PlanTier.MAXIMUM).habitCircleLimit())
    }

    @Test fun paywallSuggestsTheCheapestPlanThatHelps() {
        assertEquals(PlanTier.PLUS, PaywallReason.AI_CHAT_LIMIT.suggestedTier())
        assertEquals(PlanTier.FAITH, PaywallReason.SANCTUARY.suggestedTier())
        assertEquals(PlanTier.BASIC, PaywallReason.PREMIUM_JOURNEY.suggestedTier())
        assertEquals(PlanTier.FIT, PaywallReason.CAMERA_FORM_COACH.suggestedTier())
        assertEquals(PlanTier.FAMILY, PaywallReason.FAMILY_RELAY.suggestedTier())
        assertNull(PaywallReason.GENERIC.suggestedTier())
        assertEquals(PlanTier.PLUS, PaywallReason.HABIT_CIRCLE_LIMIT.suggestedTier(0))
        assertEquals(PlanTier.FAMILY, PaywallReason.HABIT_CIRCLE_LIMIT.suggestedTier(2))
        assertEquals(PlanTier.MAXIMUM, PaywallReason.HABIT_CIRCLE_LIMIT.suggestedTier(6))
        // every reason that names a feature points at a plan that really unlocks it
        PaywallReason.entries.forEach { r -> r.suggestedTier(0) }
    }

    @Test fun bestPurchaseWinsAndOldProductsCountAsTop() {
        assertEquals(7, rankOfProduct("holysteps_premium_monthly"))
        assertEquals(7, rankOfProduct("holysteps_premium_2yr"))
        assertEquals(3, rankOfProduct("holysteps_faith"))
        assertEquals(0, rankOfProduct("something_else"))
    }
}

/** Local-only (owner, Dec 15): an older code, comp or tier flag stored on the phone opens nothing; only Play purchases
 *  checked with Google, member passes and the free week do (EntitlementGate). */
class LicensePlansTest {
    @Test fun storedPremiumFlagsOpenNothing() {
        for (u in listOf(UserProfile(isPremium = true, adminGrantedPremium = true), UserProfile(isPremium = true, subscriptionTier = PlanTier.MAXIMUM),
                         UserProfile(isPremium = true, adminGrantedPremium = true, subscriptionTier = PlanTier.FAMILY))) {
            assertEquals(0, u.planRank())
            assertFalse(u.hasAllPlans())
            Feature.entries.filter { it.minTier.rank > 0 }.forEach { assertFalse("$it", u.hasPaid(it)) }
        }
    }
}
