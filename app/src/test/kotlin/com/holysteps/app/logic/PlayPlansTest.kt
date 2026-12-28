package com.holysteps.app.logic

import com.holysteps.app.billing.PlayPlans
import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** Google Play Billing plans outside the US. Must match HolySteps-admin playPlansCore.ts (test/playPlans.test.ts). */
class PlayPlansTest {
    @Test fun activeFaithCannotConfirmFitnessOrAnExpiredOverlappingReceipt() {
        val faith = mapOf("faith" to 200L)
        val both = faith + ("fitness" to 200L)
        assertFalse(PlayPlans.confirmsPurchase("plan_fitness", emptySet(), 200L, faith, 100L))
        assertFalse(PlayPlans.confirmsPurchase("plan_fitness", emptySet(), 100L, both, 100L))
        assertFalse(PlayPlans.confirmsPurchase("unknown", emptySet(), 200L, both, 100L))
        assertTrue(PlayPlans.confirmsPurchase("plan_fitness", emptySet(), 200L, both, 100L))
    }

    @Test fun chooseTwoRequiresBothSelectedAreasAndItsOwnLiveReceipt() {
        val pair = setOf(Plan.FAITH, Plan.FITNESS)
        val ends = Plan.ALL.associate { it.key to 200L }
        fun confirms(picked: Set<Plan>, expiry: Long = 200L, areas: Map<String, Long> = ends) =
            PlayPlans.confirmsPurchase(PlayPlans.PAIR, picked, expiry, areas, 100L)
        assertFalse(confirms(emptySet()))
        assertFalse(confirms(setOf(Plan.FAITH)))
        assertFalse(confirms(Plan.ALL))
        assertFalse(confirms(pair, expiry = 99L))
        assertFalse(confirms(pair, areas = ends - "faith"))
        assertFalse(confirms(pair, areas = ends + ("fitness" to 100L)))
        assertTrue(confirms(pair, areas = ends - "cycle" - "wellness"))
        assertFalse(PlayPlans.confirmsPurchase("plan_complete", emptySet(), 200L, ends - "cycle", 100L))
        assertTrue(PlayPlans.confirmsPurchase("plan_complete", emptySet(), 200L, ends, 100L))
    }

    @Test fun chooseTwoCannotMasqueradeAsASingleOrComplete() {
        for (term in listOf(WebStore.Term.MONTH, WebStore.Term.YEAR)) {
            val choice = WebStore.choose2(term)
            assertEquals("plan_choose_two" to (if (term == WebStore.Term.MONTH) "monthly" else "yearly"), PlayPlans.forItem(choice.forPlans(setOf(Plan.FAITH, Plan.CYCLE))))
            assertTrue(PlayPlans.PRODUCTS.getValue("plan_choose_two").isEmpty())
            for (picked in listOf(setOf(Plan.FAITH), Plan.ALL))
                assertNull(PlayPlans.forItem(choice.forPlans(picked)))
        }
    }

    @Test fun theFourPlansAndCompleteMapToPlayProductsAndBasePlans() {
        assertEquals("plan_faith" to "monthly", PlayPlans.forItem(WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH)))
        assertEquals("plan_cycle" to "yearly", PlayPlans.forItem(WebStore.planItem(Plan.CYCLE, WebStore.Term.YEAR)))
        assertEquals("plan_complete" to "monthly", PlayPlans.forItem(WebStore.complete(WebStore.Term.MONTH)))
        assertEquals("plan_complete" to "yearly", PlayPlans.forItem(WebStore.complete(WebStore.Term.YEAR)))
        // Not sold in Play: 2 years, Couple, Family, Church.
        assertNull(PlayPlans.forItem(WebStore.complete(WebStore.Term.TWO_YEARS)))
        assertNull(PlayPlans.forItem(WebStore.COUPLE))
        assertNull(PlayPlans.forItem(WebStore.FAMILY))
        WebStore.CHURCH.forEach { assertNull(PlayPlans.forItem(it)) }
        // Every product grants exactly the plans of the website item it stands for.
        Plan.entries.forEach { p -> assertEquals(setOf(p), PlayPlans.PRODUCTS[PlayPlans.forItem(WebStore.planItem(p, WebStore.Term.YEAR))!!.first]) }
        assertEquals(Plan.ALL, PlayPlans.PRODUCTS["plan_complete"])
        // None of them is an older tier's product id.
        PlayPlans.PRODUCTS.keys.forEach { assertNull(PlanTier.fromSku(it)); assertEquals(0, rankOfProduct(it)) }
    }

    /** Local-only decision 1: nothing tying a purchase to an account goes to Play any more. */
    @Test fun noAccountIdGoesToPlay() {
        val src = (java.io.File("src/main/kotlin/com/holysteps/app/billing").takeIf { it.exists() } ?: java.io.File("app/src/main/kotlin/com/holysteps/app/billing"))
            .walkTopDown().filter { it.extension == "kt" }.joinToString("\n") { it.readText() }
        assertFalse(src.contains("setObfuscatedAccountId("))
        assertFalse(src.contains("setObfuscatedProfileId("))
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
