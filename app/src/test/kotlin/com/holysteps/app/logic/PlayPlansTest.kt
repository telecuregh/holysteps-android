package com.holysteps.app.logic

import com.holysteps.app.billing.PlayPlans
import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** Google Play Billing plans outside the US. Must match HolySteps-admin playPlansCore.ts (test/playPlans.test.ts). */
class PlayPlansTest {
    @Test fun theFourPlansAndCompleteMapToPlayProductsAndBasePlans() {
        assertEquals("plan_faith" to "monthly", PlayPlans.forItem(WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH)))
        assertEquals("plan_cycle" to "yearly", PlayPlans.forItem(WebStore.planItem(Plan.CYCLE, WebStore.Term.YEAR)))
        assertEquals("plan_complete" to "monthly", PlayPlans.forItem(WebStore.complete(WebStore.Term.MONTH)))
        assertEquals("plan_complete" to "yearly", PlayPlans.forItem(WebStore.complete(WebStore.Term.YEAR)))
        assertEquals("plan_choose_two" to "monthly", PlayPlans.forItem(WebStore.chooseTwo(WebStore.Term.MONTH)))
        assertEquals("plan_choose_two" to "yearly", PlayPlans.forItem(WebStore.chooseTwo(WebStore.Term.YEAR)))
        // Not sold in Play: 2 years, Couple, Family, Church.
        assertNull(PlayPlans.forItem(WebStore.complete(WebStore.Term.TWO_YEARS)))
        assertNull(PlayPlans.forItem(WebStore.COUPLE))
        assertNull(PlayPlans.forItem(WebStore.FAMILY))
        WebStore.CHURCH.forEach { assertNull(PlayPlans.forItem(it)) }
        // Every product grants exactly the plans of the website item it stands for.
        Plan.entries.forEach { p -> assertEquals(setOf(p), PlayPlans.PRODUCTS[PlayPlans.forItem(WebStore.planItem(p, WebStore.Term.YEAR))!!.first]) }
        assertEquals(Plan.ALL, PlayPlans.PRODUCTS["plan_complete"])
        assertEquals(emptySet<Plan>(), PlayPlans.PRODUCTS["plan_choose_two"])
        // None of them is an older tier's product id.
        PlayPlans.PRODUCTS.keys.forEach { assertNull(PlanTier.fromSku(it)); assertEquals(0, rankOfProduct(it)) }
    }

    @Test fun theAccountIdIsAOneWayHashOfTheUid() {
        val id = PlayPlans.obfuscatedAccountId("abc")
        assertEquals(64, id.length)
        assertTrue(id.all { it in "0123456789abcdef" })
        assertNotEquals(id, PlayPlans.obfuscatedAccountId("abd"))
        assertFalse(id.contains("abc"))
    }

    @Test fun everyPaidFeatureOpensThePlansAboutIt() {
        Feature.entries.forEach { f ->
            val r = f.paywallReason()
            assertNotEquals(f.name, PaywallReason.GENERIC, r)
            // The plan the sheet suggests is one that opens the feature (or none, for "any plan").
            val user = UserProfile(gender = UserGender.FEMALE)
            r.suggestedPlan(user)?.let { assertTrue("${f.name} → ${r.name}", it in f.plans || f.plans.size > 1) }
        }
    }
}
