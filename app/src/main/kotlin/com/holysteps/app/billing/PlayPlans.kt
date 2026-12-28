package com.holysteps.app.billing

import com.holysteps.app.data.Plan
import com.holysteps.app.data.WebStore

/**
 * The plans the Google Play build sells through Play Billing in every country: the four plans
 * and Complete, each a Play subscription with a "monthly" and a "yearly" base plan at the same US price as the
 * website (Play converts it to local prices). Couple, Family, Church, gifts and Complete for 2 years are not offered
 * inside the Play build. These are a subset of the admin verification catalog
 * and the products created in Play Console (CHANGES/play-products.csv). Unit-tested in PlayPlansTest.
 */
object PlayPlans {
    const val PAIR = "plan_choose_two"
    const val MONTHLY = "monthly"
    const val YEARLY = "yearly"

    /** Play product id → the plans it gives. */
    val PRODUCTS: Map<String, Set<Plan>> = linkedMapOf(
        "plan_faith" to setOf(Plan.FAITH),
        "plan_fitness" to setOf(Plan.FITNESS),
        "plan_cycle" to setOf(Plan.CYCLE),
        "plan_wellness" to setOf(Plan.WELLNESS),
        "plan_complete" to Plan.ALL,
        PAIR to emptySet(), // The two areas are selected at checkout.
    )

    // Overlapping subscriptions can keep an area active after this receipt expires.
    internal fun confirmsPurchase(
        sku: String, pair: Set<Plan>, receiptEnd: Long, ends: Map<String, Long>, now: Long
    ): Boolean {
        val areas = if (sku == PAIR) pair.takeIf { it.size == 2 } else PRODUCTS[sku]
        return receiptEnd > now && !areas.isNullOrEmpty() && areas.all { (ends[it.key] ?: 0L) > now }
    }

    fun isPlanProduct(productId: String): Boolean = productId in PRODUCTS

    /** The Play product and base plan for a website item ("cycle_yearly" → plan_cycle / yearly), or null if Play doesn't sell it. */
    fun forItem(item: WebStore.Item): Pair<String, String>? {
        if (item.seats != 1) return null
        val base = when (item.term) {
            WebStore.Term.MONTH -> MONTHLY
            WebStore.Term.YEAR -> YEARLY
            WebStore.Term.TWO_YEARS -> return null
        }
        if (item.isChoice) return if (item.plans.isEmpty() || item.plans.size == 2) PAIR to base else null
        val product = if (item.plans == Plan.ALL) "plan_complete"
            else item.plans.singleOrNull()?.let { "plan_${it.key}" } ?: return null
        return if (product in PRODUCTS) product to base else null
    }

    /** True when Play sells [item] (so the paywall can show or hide its card in Play Billing mode). */
    fun sells(item: WebStore.Item): Boolean = forItem(item) != null

}
