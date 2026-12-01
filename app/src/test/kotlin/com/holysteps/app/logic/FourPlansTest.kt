package com.holysteps.app.logic

import com.holysteps.app.data.*
import com.holysteps.app.data.WebStore.Account
import com.holysteps.app.data.WebStore.PlanOutcome
import org.junit.Assert.*
import org.junit.Test

/** The four plans. Must match HolySteps-admin (planAccess.ts, storeCore.ts, test/store.test.ts) and firestore.rules. */
class FourPlansTest {
    private val d = WebStore.DAY_MS
    private val now = 1_794_430_000_000L
    private val none = PlanEnds()
    private fun user(ends: PlanEnds = none, premium: Boolean = false, tier: PlanTier? = null) =
        UserProfile(planEnds = ends, isPremium = premium, subscriptionTier = tier)
    private fun licensed(tier: Int, endsInDays: Long) =
        Account(isPremium = true, adminGrantedPremium = true, redeemedLicenseCode = "GIFT-AAAA2222", subscriptionTier = tier, premiumExpiresAt = now + endsInDays * d)

    @Test fun anOlderTierCoversThePlansItsFeaturesBelongedTo() {
        for (t in 1..3) assertEquals(setOf(Plan.FAITH), tierPlans(t))
        assertEquals(setOf(Plan.FAITH, Plan.FITNESS), tierPlans(4))
        for (t in listOf(0, 5, 6, 7, 99)) assertEquals(Plan.ALL, tierPlans(t))
    }

    @Test fun eachPlanOpensItsOwnFeaturesAndNoOthers() {
        val faith = user(PlanEnds(faith = now + d))
        assertTrue(faith.canUse(Feature.SANCTUARY_FULL, now))
        assertTrue(faith.canUse(Feature.DEVOTIONAL_PLANS, now))
        assertTrue(faith.canUse(Feature.AI_UNLIMITED, now))
        assertTrue(faith.canUse(Feature.LIVE_ROOMS, now))
        assertFalse(faith.canUse(Feature.CYCLE_INSIGHTS, now))
        assertFalse(faith.canUse(Feature.FORM_COACH, now))
        assertFalse(faith.canUse(Feature.HABIT_TEMPLATES, now))
        val cycle = user(PlanEnds(cycle = now + d))
        assertTrue(cycle.canUse(Feature.CYCLE_INSIGHTS, now) && cycle.canUse(Feature.TRENDS, now) && cycle.canUse(Feature.PARTNER_COACHING, now))
        assertFalse(cycle.canUse(Feature.MENS_HEALTH, now) || cycle.canUse(Feature.WEARABLE_INSIGHTS, now))
        val wellness = user(PlanEnds(wellness = now + d))
        assertTrue(wellness.canUse(Feature.MENS_HEALTH, now) && wellness.canUse(Feature.TRENDS, now) && wellness.canUse(Feature.WEARABLE_INSIGHTS, now))
        val fitness = user(PlanEnds(fitness = now + d))
        assertTrue(fitness.canUse(Feature.WALK_AI_CHECK, now) && fitness.canUse(Feature.WEARABLE_INSIGHTS, now) && fitness.canUse(Feature.REAL_STAKES, now))
        assertEquals(SAFETY_FAMILY_CIRCLE_MAX, fitness.safetyCircleLimit(now))
        assertEquals(SAFETY_FREE_CIRCLE_MAX, faith.safetyCircleLimit(now))
    }

    @Test fun whatUsedToBeFreeNowOpensWithItsPlan() {
        val free = user()
        val faith = user(PlanEnds(faith = now + d))
        val cycle = user(PlanEnds(cycle = now + d))
        val wellness = user(PlanEnds(wellness = now + d))
        val fitness = user(PlanEnds(fitness = now + d))
        val moved = listOf(Feature.BABY_TRACKER, Feature.BODY_ENERGY, Feature.HYMNS, Feature.JOURNAL_HISTORY, Feature.CREATE_GROUP)
        moved.forEach { assertFalse(it.name, free.canUse(it, now)) }
        // The trackers come with Cycle or Wellness, the Bible marks and hymns with Faith.
        for (u in listOf(cycle, wellness)) assertTrue(u.canUse(Feature.BABY_TRACKER, now) && u.canUse(Feature.BODY_ENERGY, now))
        for (u in listOf(faith, fitness)) assertFalse(u.canUse(Feature.BABY_TRACKER, now) || u.canUse(Feature.BODY_ENERGY, now))
        assertTrue(faith.canUse(Feature.HYMNS, now))
        for (u in listOf(cycle, wellness, fitness)) assertFalse(u.canUse(Feature.HYMNS, now))
        // Bible highlights, notes and verse images are free for everyone, like the big Bible apps.
        assertTrue(free.canUse(Feature.BIBLE_NOTES, now))
        // The whole journal and starting a group come with any plan.
        for (u in listOf(faith, cycle, wellness, fitness)) assertTrue(u.canUse(Feature.JOURNAL_HISTORY, now) && u.canUse(Feature.CREATE_GROUP, now))
        // Every older tier keeps all of it.
        moved.forEach { assertTrue(it.name, user(premium = true, tier = PlanTier.BASIC).canUse(it, now)) }
        assertEquals(Plan.FAITH, PaywallReason.HYMNS.suggestedPlan(free))
        assertEquals(Plan.CYCLE, PaywallReason.BABY_TRACKER.suggestedPlan(UserProfile(gender = UserGender.FEMALE)))
        assertEquals(Plan.WELLNESS, PaywallReason.BODY_ENERGY.suggestedPlan(UserProfile(gender = UserGender.MALE)))
        assertEquals("Cycle or Wellness", Feature.BABY_TRACKER.planLabel(true, webStore = true))
    }

    @Test fun freeShowsAWeekOfJournalAndThreeFullDevotionalDays() {
        fun entry(id: String, daysAgo: Long) = JournalEntry(id, "", "text", "", timestampMs = now - daysAgo * d)
        val entries = listOf(entry("a", 0), entry("b", 6), entry("c", 8), entry("e", 400))
        assertEquals(listOf("a", "b"), visibleJournal(entries, fullHistory = false, now = now).map { it.id })
        assertEquals(entries, visibleJournal(entries, fullHistory = true, now = now))
        val free = user()
        // Devotional plans come with Faith: free shows the full reflection for the first DEVOTIONAL_FREE_DAYS days only.
        assertTrue(free.fullDevotional(1, now) && free.fullDevotional(DEVOTIONAL_FREE_DAYS, now))
        assertFalse(free.fullDevotional(DEVOTIONAL_FREE_DAYS + 1, now))
    }

    /** Prices and discounts are set in the admin console; the app shows the website's once it has fetched them. */
    @Test fun theWebsitesPricesAndDiscountsReplaceTheBuiltInOnes() {
        try {
            WebStore.applyLive(mapOf(
                "complete_yearly" to WebStore.Live(39.99, 54.99),                     // a discount
                "faith_monthly" to WebStore.Live(6.49, 6.49),                         // a raised price
                "family_yearly" to WebStore.Live(59.99, 79.99, saleEndsAt = 1L),      // a discount that has ended
                "cycle_yearly" to WebStore.Live(0.0, 29.99)))                         // not a real price: ignored
            val c = WebStore.complete(WebStore.Term.YEAR)
            assertEquals(39.99, c.priceUsd, 0.001)
            assertEquals(54.99, c.listUsd, 0.001)
            assertTrue(c.onSale)
            assertEquals(27, c.percentOff)
            assertEquals("\$39.99 (was \$54.99, save 27%)", c.priceLabel)
            val f = WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH)
            assertEquals(6.49, f.priceUsd, 0.001)
            assertFalse(f.onSale)
            assertEquals("\$6.49", f.priceLabel)
            val fam = WebStore.FAMILY
            assertEquals(79.99, fam.priceUsd, 0.001)
            assertFalse(fam.onSale)
            assertEquals(30.00, WebStore.planItem(Plan.CYCLE, WebStore.Term.YEAR).priceUsd, 0.001)
            assertEquals(15.00, WebStore.complete(WebStore.Term.MONTH).priceUsd, 0.001)
        } finally {
            WebStore.applyLive(emptyMap())
        }
        assertEquals(100.00, WebStore.complete(WebStore.Term.YEAR).priceUsd, 0.001)
    }

    @Test fun completeOpensEverythingAndAPlanStopsOnItsEndDate() {
        val all = user(PlanEnds(now + d, now + d, now + d, now + d))
        Feature.entries.forEach { assertTrue(it.name, all.canUse(it, now)) }
        assertEquals(HABIT_CIRCLE_PREMIUM_LIMIT, all.habitCircleLimit(now))
        assertEquals("Complete", all.planName(now))
        assertTrue(all.hasAllPlans(now))
        // The next day, nothing.
        Feature.entries.forEach { assertFalse(it.name, all.canUse(it, now + 2 * d)) }
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, all.habitCircleLimit(now + 2 * d))
        assertEquals("Free", all.planName(now + 2 * d))
        assertEquals("Faith + Cycle", user(PlanEnds(faith = now + d, cycle = now + d)).planName(now))
        assertEquals(HABIT_CIRCLE_PLUS_LIMIT, user(PlanEnds(cycle = now + d)).habitCircleLimit(now))
    }

    @Test fun anOlderTierStillOpensExactlyWhatItDid() {
        // Basic (1) never had the Sanctuary, and the four plans don't change that.
        val basic = user(premium = true, tier = PlanTier.BASIC)
        assertTrue(basic.canUse(Feature.BIBLE_JOURNEYS, now))
        assertFalse(basic.canUse(Feature.SANCTUARY_FULL, now))
        // Features that were free before the four plans stay open for every older tier.
        assertTrue(basic.canUse(Feature.DEVOTIONAL_PLANS, now) && basic.canUse(Feature.WEARABLE_INSIGHTS, now) && basic.canUse(Feature.MENS_HEALTH, now))
        assertTrue(user(premium = true, tier = PlanTier.MAXIMUM).canUse(Feature.HABIT_TEMPLATES, now))
        // An old single Premium (no tier) is everything.
        Feature.entries.forEach { assertTrue(user(premium = true).canUse(it, now)) }
        assertEquals(setOf(Plan.FAITH, Plan.FITNESS), user(premium = true, tier = PlanTier.FIT).heldPlans(now))
    }

    @Test fun aLicenseMovesOnlyItsPlansAndStacksOnWhatIsRunning() {
        val first = WebStore.planEndsAfterLicense(Account(), none, setOf(Plan.FAITH), 30, now) as PlanOutcome.Ok
        assertEquals(PlanEnds(faith = now + 30 * d), first.ends)
        assertFalse(first.stacked)
        val running = PlanEnds(faith = now + 10 * d, cycle = now + 3 * d)
        val again = WebStore.planEndsAfterLicense(Account(), running, setOf(Plan.FAITH), 365, now) as PlanOutcome.Ok
        assertEquals(PlanEnds(faith = now + 375 * d, cycle = now + 3 * d), again.ends)
        assertTrue(again.stacked)
        val all = WebStore.planEndsAfterLicense(Account(), running, Plan.ALL, 30, now) as PlanOutcome.Ok
        assertEquals(PlanEnds(now + 40 * d, now + 30 * d, now + 33 * d, now + 30 * d), all.ends)
        assertEquals(now + 40 * d, all.activeUntil)
        // An ended plan starts again from now.
        val ended = WebStore.planEndsAfterLicense(Account(), PlanEnds(fitness = now - 5 * d), setOf(Plan.FITNESS), 30, now) as PlanOutcome.Ok
        assertEquals(now + 30 * d, ended.ends.fitness)
    }

    @Test fun newTimeWaitsForAnOlderLicenseThatCoversThePlan() {
        val r = WebStore.planEndsAfterLicense(licensed(4, 20), none, setOf(Plan.FAITH, Plan.CYCLE), 30, now) as PlanOutcome.Ok
        assertEquals(listOf(now + 50 * d, now + 30 * d, 0L), listOf(r.ends.faith, r.ends.cycle, r.ends.fitness))
        val play = Account(isPremium = true, subscriptionTier = 4, playExpiresAt = now + 9 * d)
        assertEquals(now + 30 * d, (WebStore.planEndsAfterLicense(play, none, setOf(Plan.FAITH), 30, now) as PlanOutcome.Ok).ends.faith)
    }

    @Test fun permanentAccessAndEmptyLicensesDoNothing() {
        val life = Account(isPremium = true, adminGrantedPremium = true, subscriptionTier = 7)
        assertEquals(PlanOutcome.Lifetime, WebStore.planEndsAfterLicense(life, none, setOf(Plan.FAITH), 365, now))
        assertEquals(PlanOutcome.NoPlans, WebStore.planEndsAfterLicense(Account(), none, setOf(Plan.FAITH), 0, now))
        assertEquals(PlanOutcome.NoPlans, WebStore.planEndsAfterLicense(Account(), none, emptySet(), 30, now))
    }

    @Test fun licensePlansComeFromTheListOrTheOlderTier() {
        assertEquals(setOf(Plan.FAITH, Plan.CYCLE), WebStore.licensePlans(listOf("cycle", "faith", "gold"), 0))
        assertEquals(setOf(Plan.FAITH, Plan.FITNESS), WebStore.licensePlans(null, 4))
        assertEquals(Plan.ALL, WebStore.licensePlans(null, 0))
        assertEquals(emptySet<Plan>(), WebStore.licensePlans(emptyList(), 7))
    }

    @Test fun storeIdsAndPricesMatchTheWebsite() {
        assertEquals("faith_monthly", WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH).id)
        assertEquals("wellness_yearly", WebStore.planItem(Plan.WELLNESS, WebStore.Term.YEAR).id)
        assertEquals(60.00, WebStore.planItem(Plan.FITNESS, WebStore.Term.YEAR).priceUsd, 0.001)
        assertEquals(10.00, WebStore.planItem(Plan.CYCLE, WebStore.Term.MONTH).priceUsd, 0.001)
        assertEquals(listOf("complete_monthly", "complete_yearly", "complete_2yr"), WebStore.COMPLETE.map { it.id })
        assertEquals(listOf(15.00, 100.00, 180.00), WebStore.COMPLETE.map { it.priceUsd })
        assertEquals(6, WebStore.FAMILY.seats)
        // Church: 10, 15, 25, 80 or 100 people at $7.48 a person a month, billed yearly = $89.76 a person a year
        // (bigger: Upgrade from the church page, or contact us).
        assertEquals(listOf(10, 15, 25, 80, 100), WebStore.CHURCH.map { it.seats })
        assertEquals(listOf(897.60, 1346.40, 2244.00, 7180.80, 8976.00), WebStore.CHURCH.map { it.priceUsd })
        assertEquals(18, WebStore.ALL_ITEMS.map { it.id }.toSet().size)
        assertEquals(189.97, WebStore.SEPARATE_APPS_TOTAL, 0.001)
    }

    @Test fun nextEndIsTheSoonestStillToCome() {
        val e = PlanEnds(faith = now + 9 * d, fitness = now - d, cycle = now + 2 * d)
        assertEquals(now + 2 * d, e.nextEnd(now))
        assertEquals(0L, PlanEnds().nextEnd(now))
        assertEquals(setOf(Plan.FAITH, Plan.CYCLE), e.active(now))
    }

    @Test fun theTrialHashIsOneWayAndStable() {
        val h = WebStore.trialDeviceHash("abc123")
        assertEquals(64, h.length)
        assertTrue(h.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(h, WebStore.trialDeviceHash("abc123"))
        assertNotEquals(h, WebStore.trialDeviceHash("abc124"))
        assertFalse(h.contains("abc123"))
    }

    @Test fun thePaywallPointsAtThePlanThatOpensWhatWasTapped() {
        val her = UserProfile(gender = UserGender.FEMALE)
        val him = UserProfile(gender = UserGender.MALE)
        assertEquals(Plan.FAITH, PaywallReason.SANCTUARY.suggestedPlan(her))
        assertEquals(Plan.CYCLE, PaywallReason.CYCLE_INSIGHTS.suggestedPlan(her))
        assertEquals(Plan.CYCLE, PaywallReason.TRENDS.suggestedPlan(her))
        assertEquals(Plan.WELLNESS, PaywallReason.TRENDS.suggestedPlan(him))
        assertEquals(Plan.FITNESS, PaywallReason.WALK_PLUS.suggestedPlan(him))
        assertNull(PaywallReason.AI_CHAT_LIMIT.suggestedPlan(him))
        assertEquals("Fitness", Feature.WALK_PLUS.planLabel(true, webStore = true))
        assertEquals("Fit", Feature.WALK_PLUS.planLabel(true, webStore = false))
        assertEquals("Cycle or Wellness", Feature.TRENDS.planLabel(true, webStore = true))
        assertEquals("Complete", Feature.HABIT_TEMPLATES.planLabel(true, webStore = true))
        assertEquals("Calm", Plan.FAITH.nameFor(false))
    }

    @Test fun trialReminderSaysItIsTheFreeWeek() {
        assertTrue(PlanReminder.text("soon", PlanReminder.TRIAL).first.contains("free week"))
        assertTrue(PlanReminder.text("ended", "Faith").first.contains("Faith plan"))
    }
}
