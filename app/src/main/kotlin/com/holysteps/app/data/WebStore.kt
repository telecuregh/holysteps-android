package com.holysteps.app.data

import java.util.Locale

/**
 * The HolySteps web store, as plain data and plain rules (unit-tested in WebStoreTest).
 *
 * The four plans (Faith, Fitness, Cycle, Wellness), Complete (all four), Family (Complete for 6) and Church & groups
 * (Complete for 10 to 100 people and more, $4.99 a person a month billed yearly; set up by support, not self-serve) are sold on holysteps.org as subscriptions that renew until cancelled (a gift
 * is one payment for a set number of days). Each paid period is a license for its days: each plan has its own end date
 * on the account, and new time (a renewal, or buying a plan that is still running) is added to its end. HolySteps-admin applies website purchases with the same rule
 * (storeCore.planEndsAfterLicense), and firestore.rules checks it for codes redeemed here (isValidPlanRedemptionTerms),
 * so an account ends up the same whichever way a license reaches it.
 *
 * Licenses from before the four plans (the seven tiers) still work: a term one goes to the plan end dates for the
 * plans its tier covered, and a permanent comp goes to the older fields with the older rule below.
 */
object WebStore {
    const val DAY_MS = 86_400_000L
    const val SITE = "https://holysteps.org"
    const val CHECKOUT_LINK_URL = "$SITE/holysteps/api/checkout/link"
    /** The Google Play build's one-time code instead of a link (it opens no checkout, so Google takes no fee). */
    const val CHECKOUT_CODE_URL = "$SITE/holysteps/api/checkout/code"
    /** The Google Play build's "Email me the link": the checkout link goes to the person's email, not through the app. */
    const val CHECKOUT_EMAIL_URL = "$SITE/holysteps/api/checkout/email"

    /** "holysteps_family_yearly": the store's id for a plan and length (see storeCore.STORE_PLANS). */
    fun planId(tier: PlanTier, period: BillingPeriod): String =
        "${tier.skuId}_${if (period == BillingPeriod.MONTHLY) "monthly" else "yearly"}"

    fun days(period: BillingPeriod): Int = if (period == BillingPeriod.MONTHLY) 30 else 365

    /** The plan fields of /users/{uid} that a license reads and writes. */
    data class Account(
        val isPremium: Boolean = false,
        val adminGrantedPremium: Boolean = false,
        val redeemedLicenseCode: String = "",
        /** 0 = none recorded; a premium account with none counts as everything (Maximum). */
        val subscriptionTier: Int = 0,
        /** 0 = no end date. */
        val premiumExpiresAt: Long = 0L,
        /** An older Google Play subscription's end. */
        val playExpiresAt: Long = 0L,
        /** When the free week started (0 = never). Paid time starts fresh instead of stacking on it. */
        val trialUsedAt: Long = 0L
    )

    /** A license's own terms. tier 0 = everything (older codes and comps); days 0 = no end date. */
    data class License(val tier: Int, val days: Int)

    sealed class Outcome {
        data class Ok(val tier: Int, val expiresAt: Long, val extended: Boolean) : Outcome()
        /** The account already has access with no end date; a paid term would only shorten it. */
        data class Lifetime(val currentTier: Int) : Outcome()
        /** A higher plan is still running; this lower one can wait until it ends. */
        data class HigherPlan(val currentTier: Int, val endsAt: Long) : Outcome()
    }

    fun effectiveTier(t: Int): Int = if (t in 1..7) t else 7

    fun termRunning(a: Account, now: Long): Boolean = a.isPremium && a.redeemedLicenseCode.isNotBlank() && a.premiumExpiresAt > now

    fun isLifetime(a: Account): Boolean = a.isPremium && a.adminGrantedPremium && a.premiumExpiresAt == 0L

    /** The plan rank the account uses right now (license, grant or an older Play subscription), or 0 for none. */
    fun runningTier(a: Account, now: Long): Int = when {
        isLifetime(a) || termRunning(a, now) -> effectiveTier(a.subscriptionTier)
        a.isPremium && !a.adminGrantedPremium && a.playExpiresAt > now -> effectiveTier(a.subscriptionTier)
        else -> 0
    }

    /** What redeeming [lic] does to [a] at [now]. Must match isValidLicenseRedemptionTerms in firestore.rules. */
    fun planAfterLicense(a: Account, lic: License, now: Long): Outcome {
        val licTier = effectiveTier(lic.tier)
        if (isLifetime(a) && lic.days > 0) return Outcome.Lifetime(effectiveTier(a.subscriptionTier))
        val current = runningTier(a, now)
        if (current > licTier && lic.days > 0) {
            return Outcome.HigherPlan(current, if (termRunning(a, now)) a.premiumExpiresAt else a.playExpiresAt)
        }
        if (lic.days > 0 && termRunning(a, now) && effectiveTier(a.subscriptionTier) == licTier) {
            return Outcome.Ok(lic.tier, a.premiumExpiresAt + lic.days * DAY_MS, extended = true)
        }
        return Outcome.Ok(lic.tier, if (lic.days > 0) now + lic.days * DAY_MS else 0L, extended = false)
    }

    /** True while the server's grant on this account holds: a license or an admin grant, with no end date or one still ahead. */
    fun grantActive(a: Account, now: Long): Boolean =
        (a.adminGrantedPremium || (a.isPremium && a.redeemedLicenseCode.isNotBlank())) &&
            (a.premiumExpiresAt == 0L || a.premiumExpiresAt > now)

    /** What buying [tier] for [period] on the website would do, for the line under the buy button. */
    sealed class BuyNote {
        data object Starts : BuyNote()
        data class AddsToEnd(val newEnd: Long) : BuyNote()
        /** A lower plan, still running, ends now (its days left don't carry over). */
        data class Replaces(val currentTier: Int, val endsAt: Long) : BuyNote()
        data class Blocked(val currentTier: Int, val endsAt: Long) : BuyNote()
        data object HasLifetime : BuyNote()
    }

    fun buyNote(a: Account, tier: PlanTier, period: BillingPeriod, now: Long): BuyNote =
        when (val o = planAfterLicense(a, License(tier.rank, days(period)), now)) {
            is Outcome.Lifetime -> BuyNote.HasLifetime
            is Outcome.HigherPlan -> BuyNote.Blocked(o.currentTier, o.endsAt)
            is Outcome.Ok -> when {
                o.extended -> BuyNote.AddsToEnd(o.expiresAt)
                runningTier(a, now) in 1 until tier.rank && termRunning(a, now) -> BuyNote.Replaces(runningTier(a, now), a.premiumExpiresAt)
                else -> BuyNote.Starts
            }
        }

    /** A grant's plan ([grant], null = everything) next to a running Play subscription's ([play]): the higher one. */
    fun combinedTier(grant: PlanTier?, play: PlanTier?): PlanTier? = when {
        grant == null -> null
        play == null -> grant
        else -> if (play.rank > grant.rank) play else grant
    }

    /** Days left on a running term (rounded up), or null with no end date or none running. */
    fun daysLeft(endsAt: Long, now: Long): Int? =
        if (endsAt <= now) null else ((endsAt - now + DAY_MS - 1) / DAY_MS).toInt()

    // ── The four plans (1.4.3 on) ────────────────────────────────────────────

    enum class Term(val label: String, val suffix: String, val days: Int, val per: String) {
        MONTH("Monthly", "monthly", 30, "/mo"),
        YEAR("Yearly", "yearly", 365, "/yr"),
        TWO_YEARS("2 years", "2yr", 730, " for 2 years")
    }

    /**
     * Something on sale: one plan, Complete, Family or Church, for a length of time. [priceUsd] is what the checkout
     * charges now; [listUsd] is the usual price, which is higher while a discount runs. The prices written in this
     * file are the ones the app ships with: the website's own (changed in the admin console) replace them as soon as
     * the app has fetched them (see [applyLive]).
     */
    data class Item(val id: String, val name: String, val plans: Set<Plan>, val seats: Int, val term: Term, val priceUsd: Double,
                    val listUsd: Double = priceUsd,
                    /** 0 for a fixed bundle; 2 for Choose 2, where the buyer picks which two plans ([plans] is empty until they have). */
                    val selectionCount: Int = 0) {
        val isChoice: Boolean get() = selectionCount > 0
        /** This Choose 2 item with the buyer's two plans filled in (what the checkout is sent and what [itemNote] works from). */
        fun forPlans(chosen: Collection<Plan>): Item = copy(plans = chosen.toSet())
        val priceText: String get() = String.format(Locale.US, "$%.2f", priceUsd)
        val listText: String get() = String.format(Locale.US, "$%.2f", listUsd)
        val isGroup: Boolean get() = seats > 1
        /** True while a discount runs on this. */
        val onSale: Boolean get() = listUsd - priceUsd > 0.004
        val percentOff: Int get() = if (onSale) Math.round((1.0 - priceUsd / listUsd) * 100).toInt() else 0
        /** "$39.99", or with a discount running "$39.99 (was $54.99, save 27%)". */
        val priceLabel: String get() = if (onSale) "$priceText (was $listText, save $percentOff%)" else priceText
        /** The price for a sentence: "$80" for whole dollars, "$6.99" otherwise ("Plans from $3 a month"). */
        val shortText: String get() = sentencePrice(priceUsd)
    }

    /** "$500", "$1,000" or "$6.99": whole dollars without the cents, for prices written into a sentence. */
    fun sentencePrice(usd: Double): String =
        if (Math.abs(usd - Math.rint(usd)) < 0.005) String.format(Locale.US, "$%,d", Math.round(usd))
        else String.format(Locale.US, "$%,.2f", usd)

    /** A price as the website has it now: what the checkout charges, the usual price, and when a discount stops (0 = no end). */
    data class Live(val priceUsd: Double, val listUsd: Double, val saleEndsAt: Long = 0L)

    @Volatile private var live: Map<String, Live> = emptyMap()

    /** The website's prices, by item id (from /api/holysteps/plans). Anything that can't be a real price is left out. */
    fun applyLive(prices: Map<String, Live>) {
        live = prices.filterValues { it.priceUsd in 0.5..100_000.0 && it.listUsd in 0.5..100_000.0 && it.listUsd >= it.priceUsd }
    }

    /** [item] at the website's price, if the app has it; a discount past its end counts as the usual price. */
    private fun priced(item: Item): Item {
        val l = live[item.id] ?: return item
        val saleOn = l.priceUsd < l.listUsd && (l.saleEndsAt == 0L || PlanClock.now() < l.saleEndsAt)
        return item.copy(priceUsd = if (saleOn) l.priceUsd else l.listUsd, listUsd = l.listUsd)
    }

    /** One plan on its own, for a month or a year. */
    fun planItem(p: Plan, term: Term): Item =
        priced(Item("${p.key}_${term.suffix}", p.displayName, setOf(p), 1,
            if (term == Term.TWO_YEARS) Term.YEAR else term, if (term == Term.MONTH) p.monthlyUsd else p.yearlyUsd))

    private val BASE_COMPLETE: List<Item> = listOf(
        Item("complete_monthly", "Complete", Plan.ALL, 1, Term.MONTH, 10.00),
        Item("complete_yearly", "Complete", Plan.ALL, 1, Term.YEAR, 66.99),
        Item("complete_2yr", "Complete", Plan.ALL, 1, Term.TWO_YEARS, 119.99)
    )
    /** Husband and wife: one code for two people. Faith for both, Cycle for her, Wellness (men's health) for him. */
    private val BASE_COUPLE = Item("couple_yearly", "Couple", setOf(Plan.FAITH, Plan.CYCLE, Plan.WELLNESS), 2, Term.YEAR, 99.99)
    private val BASE_FAMILY = Item("family_yearly", "Family", Plan.ALL, 6, Term.YEAR, 119.99)
    // Church, a year, at $4.99 a person a month billed yearly ($59.88 a person a year) at every size: 10 people $598.80,
    // 15 $898.20, 25 $1,497.00, 80 $4,790.40, 100 $5,988.00; more than 100, $59.88 a person (see [churchYearCents]).
    // The server's storeCore.ts is the source of truth; these are the display/fallback values and must match it.
    private val BASE_CHURCH: List<Item> = listOf(
        Item("church10_yearly", "Church · 10 people", Plan.ALL, 10, Term.YEAR, 598.80),
        Item("church15_yearly", "Church · 15 people", Plan.ALL, 15, Term.YEAR, 898.20),
        Item("church25_yearly", "Church · 25 people", Plan.ALL, 25, Term.YEAR, 1497.00),
        Item("church80_yearly", "Church · 80 people", Plan.ALL, 80, Term.YEAR, 4790.40),
        Item("church100_yearly", "Church · 100 people", Plan.ALL, 100, Term.YEAR, 5988.00)
    )

    /** A church seat, a month, in cents: $4.99, billed yearly. Must match CHURCH_SEAT_MONTH_CENTS in storeCore.ts. */
    const val CHURCH_SEAT_MONTH_CENTS = 499L

    /** What a church plan costs a year above 100 people, a person, in cents ($59.88). Must match CHURCH_EXTRA_SEAT_CENTS. */
    const val CHURCH_SEAT_CENTS_OVER_100 = CHURCH_SEAT_MONTH_CENTS * 12

    /** "$4.99 a person a month, billed yearly ($59.88 a person a year)": the church price everywhere it's written. */
    val CHURCH_PRICE_LINE: String get() = sentencePrice(CHURCH_SEAT_MONTH_CENTS / 100.0) + " a person a month, billed yearly (" +
        sentencePrice(CHURCH_SEAT_CENTS_OVER_100 / 100.0) + " a person a year)"

    /**
     * A church plan for [seats] people, a year, in cents: the price of that size above; between two of those sizes, the
     * price on the straight line between them; more than 100 people, $59.88 a person ($5,988.00 at 100, so it
     * carries straight on); under 10 people, the 10-person price. Must match churchYearCents in storeCore.ts.
     */
    fun churchYearCents(seats: Int): Long {
        val sizes = BASE_CHURCH.map { it.seats to Math.round(it.priceUsd * 100) }
        val (topSeats, topCents) = sizes.last()
        if (seats <= sizes.first().first) return sizes.first().second
        if (seats >= topSeats) return topCents + (seats - topSeats) * CHURCH_SEAT_CENTS_OVER_100
        val i = sizes.indexOfFirst { it.first >= seats }
        val (n1, c1) = sizes[i - 1]
        val (n2, c2) = sizes[i]
        return c1 + Math.round((c2 - c1) * (seats - n1).toDouble() / (n2 - n1))
    }

    /** The single plan with the lowest monthly price now (the website's, once the app has it): "Plans from $3 a month". */
    fun lowestMonthly(): Item = Plan.entries.map { planItem(it, Term.MONTH) }.minBy { it.priceUsd }

    val COMPLETE: List<Item> get() = BASE_COMPLETE.map { priced(it) }
    val FAMILY: Item get() = priced(BASE_FAMILY)
    val COUPLE: Item get() = priced(BASE_COUPLE)
    val CHURCH: List<Item> get() = BASE_CHURCH.map { priced(it) }

    fun complete(term: Term): Item = COMPLETE.first { it.term == term }

    // Choose 2: any two of the four plans in one subscription ($6.00 a month, $39.99 a year). Complete stays the best
    // value for all four. Must match choose2_monthly / choose2_yearly in storeCore.ts.
    const val CHOOSE2_COUNT = 2
    private val BASE_CHOOSE2: List<Item> = listOf(
        Item("choose2_monthly", "Choose 2", emptySet(), 1, Term.MONTH, 6.00, selectionCount = CHOOSE2_COUNT),
        Item("choose2_yearly", "Choose 2", emptySet(), 1, Term.YEAR, 39.99, selectionCount = CHOOSE2_COUNT)
    )
    val CHOOSE2: List<Item> get() = BASE_CHOOSE2.map { priced(it) }

    /** Choose 2 for a month or a year (a 2-year term uses the yearly one, as the single plans do). */
    fun choose2(term: Term): Item = CHOOSE2.first { it.term == if (term == Term.MONTH) Term.MONTH else Term.YEAR }

    /** Every id the website sells now (an older id from a link goes to its nearest one on the server). */
    val ALL_ITEMS: List<Item> get() = Plan.entries.flatMap { listOf(planItem(it, Term.MONTH), planItem(it, Term.YEAR)) } + CHOOSE2 + COMPLETE + COUPLE + FAMILY + CHURCH

    /** What four single-purpose apps cost in a year, next to Complete: the main rivals' published US yearly prices as of
     *  Dec 5, 2026 (Hallow $69.99, Flo $59.99, Strava $79.99, Calm $69.99). The website names them; the app keeps it
     *  general. Must match the table on holysteps.html. */
    const val SEPARATE_APPS_AS_OF = "December 2026"
    val SEPARATE_APPS: List<Pair<String, Double>> = listOf("A prayer app" to 69.99, "A period tracker" to 59.99,
        "A fitness app" to 79.99, "A calm and sleep app" to 69.99)
    val SEPARATE_APPS_TOTAL: Double get() = SEPARATE_APPS.sumOf { it.second }

    /** The plans a license gives: its own list, or for a license from before the four plans, what its tier covered
     *  (0 = everything). Must match licensePlans in firestore.rules. */
    fun licensePlans(planKeys: List<String>?, tier: Int): Set<Plan> =
        planKeys?.mapNotNull { Plan.fromKey(it) }?.toSet() ?: tierPlans(tier)

    /** When a running older license that covers [p] ends, so new time for [p] starts after it (0 if none). Must match
     *  legacyPlanEnd in firestore.rules. */
    fun legacyLicenseEnd(a: Account, p: Plan): Long =
        if (a.isPremium && a.redeemedLicenseCode.isNotBlank() && a.premiumExpiresAt > 0L && p in tierPlans(a.subscriptionTier)) a.premiumExpiresAt else 0L

    sealed class PlanOutcome {
        data class Ok(val ends: PlanEnds, val plans: Set<Plan>, val activeUntil: Long, val stacked: Boolean) : PlanOutcome()
        /** The account already has these plans with no end date; a paid term would add nothing. */
        data object Lifetime : PlanOutcome()
        /** No days (a permanent code, which goes to the older fields) or no plans. */
        data object NoPlans : PlanOutcome()
    }

    /**
     * What redeeming a license for [plans] and [days] does to [current] at [now]: each plan runs [days] from now, from
     * its own end, or from the end of an older license that covers it, whichever is latest. Must match
     * isValidPlanRedemptionTerms in firestore.rules.
     */
    fun planEndsAfterLicense(a: Account, current: PlanEnds, plans: Set<Plan>, days: Int, now: Long): PlanOutcome {
        if (days <= 0 || plans.isEmpty()) return PlanOutcome.NoPlans
        if (isLifetime(a) && plans.all { it in tierPlans(a.subscriptionTier) }) return PlanOutcome.Lifetime
        var ends = current
        var stacked = false
        for (p in plans) {
            // Days left on the free week don't carry over: a purchase starts fresh from today.
            val own = current[p].let { e -> if (a.trialUsedAt > 0 && e <= a.trialUsedAt + TRIAL_DAYS * DAY_MS + 300_000L) 0L else e }
            val from = maxOf(now, own, legacyLicenseEnd(a, p))
            if (from > now) stacked = true
            ends = ends.with(p, from + days * DAY_MS)
        }
        return PlanOutcome.Ok(ends, plans, ends.latest(plans), stacked)
    }

    /** What buying [item] would do, for the line under its button. */
    sealed class ItemNote {
        data class RunsUntil(val end: Long, val stacked: Boolean) : ItemNote()
        data object HasLifetime : ItemNote()
    }

    fun itemNote(a: Account, ends: PlanEnds, item: Item, now: Long): ItemNote =
        when (val o = planEndsAfterLicense(a, ends, item.plans, item.term.days, now)) {
            is PlanOutcome.Ok -> ItemNote.RunsUntil(o.activeUntil, o.stacked)
            else -> ItemNote.HasLifetime
        }

    /** The account field holding when [p] ends. */
    fun endField(p: Plan): String = "${p.key}EndsAt"

    const val TRIAL_URL = "$SITE/holysteps/api/trial/start"
    const val TRIAL_DAYS = 7

    /** The phone's one-way id for "one free week per phone": SHA-256 of its ANDROID_ID, never the ID itself. */
    fun trialDeviceHash(androidId: String): String =
        java.security.MessageDigest.getInstance("SHA-256").digest("holysteps-trial:$androidId".toByteArray())
            .joinToString("") { "%02x".format(it) }
}

/**
 * The picker on the Choose 2 card: exactly two of the four plans. Tapping a plan picks it; tapping a picked plan
 * un-picks it; tapping a third drops the one picked first, so the buyer is never stuck. Buying needs exactly two.
 */
object Choose2Picker {
    fun toggle(picked: List<Plan>, p: Plan, count: Int = WebStore.CHOOSE2_COUNT): List<Plan> = when {
        p in picked -> picked - p
        picked.size >= count -> picked.drop(picked.size - count + 1) + p
        else -> picked + p
    }
    fun ready(picked: Collection<Plan>, count: Int = WebStore.CHOOSE2_COUNT): Boolean = picked.toSet().size == count
    /** The plan keys sent with the checkout request, in the app's plan order. */
    fun keys(picked: Collection<Plan>): List<String> = Plan.entries.filter { it in picked }.map { it.key }
}

/** The Couple plan's words on every plans screen: Faith + Cycle + Wellness for two people (what [WebStore.COUPLE] grants). */
const val COUPLE_SUBTITLE = "Faith, Cycle and Wellness for 2 people"
val COUPLE_LINES = listOf(
    "Faith, Cycle and Wellness for both of you",
    "Partner coaching included",
    "One code: each of you redeems it on your own phone"
)
