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
        PlanTier.entries.forEach { t ->
            val u = user(tier = t)
            Feature.entries.forEach { f ->
                assertEquals("${t.name}/${f.name} paid", f.minTier.rank <= t.rank, u.hasPaid(f))
                assertEquals("${t.name}/${f.name}", f.minTier.rank <= t.rank || f in FREE_LIKE_BIBLE_APPS, u.canUse(f))
            }
            assertEquals(t.displayName, u.planName())
        }
        assertTrue(user(tier = PlanTier.BASIC).canUse(Feature.VERSES_PREMIUM))
        assertFalse(user(tier = PlanTier.BASIC).canUse(Feature.AI_UNLIMITED))
        assertTrue(user(tier = PlanTier.PLUS).canUse(Feature.AI_UNLIMITED))
        assertFalse(user(tier = PlanTier.FAITH).canUse(Feature.FORM_COACH))
        assertTrue(user(tier = PlanTier.FIT).canUse(Feature.FORM_COACH))
        assertFalse(user(tier = PlanTier.FIT).canUse(Feature.TRENDS))
        assertTrue(user(tier = PlanTier.WELLNESS).canUse(Feature.TRENDS))
        assertFalse(user(tier = PlanTier.WELLNESS).canUse(Feature.FAMILY_RELAY))
        assertTrue(user(tier = PlanTier.FAMILY).canUse(Feature.FAMILY_RELAY))
    }

    @Test fun oldPremiumCodesAndGrantsKeepEverything() {
        // premium with no tier: the old single Premium, a license code, or an admin grant
        Feature.entries.forEach { assertTrue(user(tier = null).canUse(it)) }
        assertEquals("Maximum", user(tier = null).planName())
        // a license or grant counts as the plan it names (an admin grant records the top plan)
        assertEquals(1, user(tier = PlanTier.BASIC, admin = true).planRank())
        assertEquals(7, user(tier = PlanTier.MAXIMUM, admin = true).planRank())
        assertEquals(7, effectiveRank(true, null))
        // a stale tier on a lapsed account gives nothing
        assertEquals(0, user(premium = false, tier = PlanTier.MAXIMUM).planRank())
    }

    @Test fun habitCircleLimitsRiseWithThePlan() {
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, user(premium = false).habitCircleLimit())
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, user(tier = PlanTier.BASIC).habitCircleLimit())
        assertEquals(3, user(tier = PlanTier.PLUS).habitCircleLimit())
        assertEquals(3, user(tier = PlanTier.WELLNESS).habitCircleLimit())
        assertEquals(5, user(tier = PlanTier.FAMILY).habitCircleLimit())
        assertEquals(HABIT_CIRCLE_PREMIUM_LIMIT, user(tier = PlanTier.MAXIMUM).habitCircleLimit())
        assertEquals(HABIT_CIRCLE_PREMIUM_LIMIT, user(tier = null).habitCircleLimit())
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

/** A license counts as the plan it was bought for; an older code (no plan recorded) or an admin grant is every plan. */
class LicensePlansTest {
    private val olderCode = UserProfile(isPremium = true, adminGrantedPremium = true)

    @Test fun anOlderCodeOrAGrantIsEveryPlan() {
        assertTrue(olderCode.hasAllPlans())
        assertEquals(PlanTier.MAXIMUM.rank, olderCode.planRank())
        Feature.entries.forEach { assertTrue("an older code should include $it", olderCode.canUse(it)) }
        assertEquals("Maximum", olderCode.planName())
    }

    @Test fun aPurchasedLicenseIsThePlanItWasBoughtFor() {
        val family = UserProfile(isPremium = true, adminGrantedPremium = true, subscriptionTier = PlanTier.FAMILY)
        assertEquals(PlanTier.FAMILY.rank, family.planRank())
        assertFalse(family.hasAllPlans())
        assertTrue(family.canUse(Feature.FAMILY_RELAY))
        Feature.entries.filter { it.minTier.rank > PlanTier.FAMILY.rank }.forEach { assertFalse("Family shouldn't include $it", family.canUse(it)) }
        assertEquals("Family", family.planName())
    }

    @Test fun onlyTheTopPlanOrAGrantHasEverything() {
        assertFalse(UserProfile().hasAllPlans())
        assertFalse(UserProfile(isPremium = true, subscriptionTier = PlanTier.FAMILY).hasAllPlans())
        assertTrue(UserProfile(isPremium = true, subscriptionTier = PlanTier.MAXIMUM).hasAllPlans())
        assertFalse(UserProfile(isPremium = false, adminGrantedPremium = true).hasAllPlans())   // a grant that ended
    }
}
