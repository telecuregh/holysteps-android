package com.holysteps.app.billing

import com.holysteps.app.data.Plan
import com.holysteps.app.data.WebStore

/**
 * The plans the Google Play build sells through Play Billing, outside the US (see [PurchaseRegion]): the four plans
 * and Complete, each a Play subscription with a "monthly" and a "yearly" base plan at the same US price as the
 * website (Play converts it to local prices). Couple, Family and Church (shared codes) and Complete for 2 years
 * (Play has no 2-year period) stay on the website. Must match PLAY_PLAN_PRODUCTS in HolySteps-admin playPlansCore.ts
 * and the products created in Play Console (CHANGES/play-products.csv). Unit-tested in PlayPlansTest.
 */
object PlayPlans {
    const val MONTHLY = "monthly"
    const val YEARLY = "yearly"

    /** Play product id → the plans it gives. */
    val PRODUCTS: Map<String, Set<Plan>> = linkedMapOf(
        "plan_faith" to setOf(Plan.FAITH),
        "plan_fitness" to setOf(Plan.FITNESS),
        "plan_cycle" to setOf(Plan.CYCLE),
        "plan_wellness" to setOf(Plan.WELLNESS),
        "plan_choose_two" to emptySet(),
        "plan_complete" to Plan.ALL,
    )

    fun isPlanProduct(productId: String): Boolean = productId in PRODUCTS

    /** The Play product and base plan for a website item ("cycle_yearly" → plan_cycle / yearly), or null if Play doesn't sell it. */
    fun forItem(item: WebStore.Item): Pair<String, String>? {
        if (item.seats != 1) return null
        val base = when (item.term) {
            WebStore.Term.MONTH -> MONTHLY
            WebStore.Term.YEAR -> YEARLY
            WebStore.Term.TWO_YEARS -> return null
        }
        val product = if (item.isChooseTwo) "plan_choose_two"
            else if (item.plans == Plan.ALL) "plan_complete"
            else item.plans.singleOrNull()?.let { "plan_${it.key}" } ?: return null
        return if (product in PRODUCTS) product to base else null
    }

    /** True when Play sells [item] (so the paywall can show or hide its card in Play Billing mode). */
    fun sells(item: WebStore.Item): Boolean = forItem(item) != null

    /**
     * The account id passed to Play with each purchase (BillingFlowParams.setObfuscatedAccountId), so the server can tell
     * which HolySteps account bought it without Google seeing the uid. Must match playAccountIdFor in playPlansCore.ts.
     */
    fun obfuscatedAccountId(uid: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest("holysteps-play:$uid".toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
