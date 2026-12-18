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
        // Local-only: a stored older tier opens none of it.
        moved.forEach { assertFalse(it.name, user(premium = true, tier = PlanTier.BASIC).canUse(it, now)) }
        assertEquals(Plan.FAITH, PaywallReason.HYMNS.suggestedPlan(free))
        assertEquals(Plan.CYCLE, PaywallReason.BABY_TRACKER.suggestedPlan(UserProfile(gender = UserGender.FEMALE)))
        assertEquals(Plan.WELLNESS, PaywallReason.BODY_ENERGY.suggestedPlan(UserProfile(gender = UserGender.MALE)))
        assertEquals("Women's Wellness or Wellness", Feature.BABY_TRACKER.planLabel(true, webStore = true))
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
                "faith_monthly" to WebStore.Live(3.49, 3.49),                         // a raised price
                "family_yearly" to WebStore.Live(59.99, 79.99, saleEndsAt = 1L),      // a discount that has ended
                "cycle_yearly" to WebStore.Live(0.0, 20.99)))                         // not a real price: ignored
            val c = WebStore.complete(WebStore.Term.YEAR)
            assertEquals(39.99, c.priceUsd, 0.001)
            assertEquals(54.99, c.listUsd, 0.001)
            assertTrue(c.onSale)
            assertEquals(27, c.percentOff)
            assertEquals("\$39.99 (was \$54.99, save 27%)", c.priceLabel)
            val f = WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH)
            assertEquals(3.49, f.priceUsd, 0.001)
            assertFalse(f.onSale)
            assertEquals("\$3.49", f.priceLabel)
            val fam = WebStore.FAMILY
            assertEquals(79.99, fam.priceUsd, 0.001)
            assertFalse(fam.onSale)
            assertEquals(20.99, WebStore.planItem(Plan.CYCLE, WebStore.Term.YEAR).priceUsd, 0.001)
            assertEquals(10.00, WebStore.complete(WebStore.Term.MONTH).priceUsd, 0.001)
            // Lines written as sentences follow the website's prices too.
            assertEquals("Plans from \$3 a month", "Plans from ${WebStore.lowestMonthly().shortText} a month")
            // The free week's reminder names no price (CX quick wins, Dec 10): it says when the week ends instead.
            assertFalse(PlanReminder.text("soon", PlanReminder.TRIAL, 1_800_000_000_000L).second.contains("$"))
        } finally {
            WebStore.applyLive(emptyMap())
        }
        assertEquals(66.99, WebStore.complete(WebStore.Term.YEAR).priceUsd, 0.001)
        assertFalse(PlanReminder.text("soon", PlanReminder.TRIAL, 1_800_000_000_000L).second.contains("$"))
    }

    @Test fun completeOpensEverythingAndAPlanStopsOnItsEndDate() {
        val all = user(PlanEnds(now + d, now + d, now + d, now + d))
        Feature.entries.forEach { assertTrue(it.name, all.canUse(it, now)) }
        assertEquals(HABIT_CIRCLE_PREMIUM_LIMIT, all.habitCircleLimit(now))
        assertEquals("Complete", all.planName(now))
        assertTrue(all.hasAllPlans(now))
        // The next day, nothing but what is free for everyone (reading and hearing the Bible, highlights and notes).
        Feature.entries.forEach { assertEquals(it.name, it in FREE_LIKE_BIBLE_APPS, all.canUse(it, now + 2 * d)) }
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, all.habitCircleLimit(now + 2 * d))
        assertEquals("Free", all.planName(now + 2 * d))
        assertEquals("Faith + Women's Wellness", user(PlanEnds(faith = now + d, cycle = now + d)).planName(now))
        assertEquals(HABIT_CIRCLE_PLUS_LIMIT, user(PlanEnds(cycle = now + d)).habitCircleLimit(now))
    }

    @Test fun anOlderTierFlagOpensNothingInLocalOnly() {
        // Local-only (owner, Dec 15): only Play purchases checked with Google, member passes and the free week open plans.
        for (t in listOf(PlanTier.BASIC, PlanTier.MAXIMUM, null)) {
            val u = user(premium = true, tier = t)
            assertFalse(u.canUse(Feature.SANCTUARY_FULL, now)); assertFalse(u.canUse(Feature.AI_UNLIMITED, now))
            assertTrue(u.heldPlans(now).isEmpty())
        }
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
        // The usual prices set in the admin console (no discounts): a month, then a year.
        // Each plan has its own price (Cycle's year is $20.99 since Dec 18, 2026, the same as Faith's and Wellness's).
        val prices = mapOf(Plan.FAITH to (3.00 to 20.99), Plan.FITNESS to (3.00 to 22.99), Plan.CYCLE to (3.00 to 20.99), Plan.WELLNESS to (3.00 to 20.99))
        prices.forEach { (p, mY) ->
            assertEquals(p.name, mY.first, WebStore.planItem(p, WebStore.Term.MONTH).priceUsd, 0.001)
            assertEquals(p.name, mY.second, WebStore.planItem(p, WebStore.Term.YEAR).priceUsd, 0.001)
            assertFalse(p.name, WebStore.planItem(p, WebStore.Term.YEAR).onSale)
        }
        assertEquals("\$22.99", WebStore.planItem(Plan.FITNESS, WebStore.Term.YEAR).priceText)
        assertEquals(listOf("complete_monthly", "complete_yearly", "complete_2yr"), WebStore.COMPLETE.map { it.id })
        assertEquals(listOf(10.00, 66.99, 119.99), WebStore.COMPLETE.map { it.priceUsd })
        assertEquals(99.99, WebStore.COUPLE.priceUsd, 0.001)
        assertEquals(2, WebStore.COUPLE.seats)
        assertEquals(119.99, WebStore.FAMILY.priceUsd, 0.001)
        assertEquals(6, WebStore.FAMILY.seats)
        // Church: 10, 15, 25, 80 or 100 people (bigger: Upgrade from the church page, or contact us).
        assertEquals(listOf(10, 15, 25, 80, 100), WebStore.CHURCH.map { it.seats })
        assertEquals(listOf(598.80, 898.20, 1497.00, 4790.40, 5988.00), WebStore.CHURCH.map { it.priceUsd })
        assertEquals("\$5,988.00", ChurchUpgrade.money(Math.round(WebStore.CHURCH.last().priceUsd * 100)))
        assertEquals(20, WebStore.ALL_ITEMS.map { it.id }.toSet().size)
        assertEquals(279.96, WebStore.SEPARATE_APPS_TOTAL, 0.001)
    }

    /** Church: $4.99 a person a month, billed yearly ($59.88 a person a year), at every size and for every extra seat. */
    @Test fun churchPricesForAnySize() {
        assertEquals(59_880L, WebStore.churchYearCents(10))
        assertEquals(89_820L, WebStore.churchYearCents(15))
        assertEquals(149_700L, WebStore.churchYearCents(25))
        assertEquals(479_040L, WebStore.churchYearCents(80))
        assertEquals(598_800L, WebStore.churchYearCents(100))
        assertEquals(59_880L, WebStore.churchYearCents(5))                        // under 10: the 10-person price
        assertEquals(71_856L, WebStore.churchYearCents(12))
        assertEquals(119_760L, WebStore.churchYearCents(20))
        assertEquals(299_400L, WebStore.churchYearCents(50))
        assertEquals(538_920L, WebStore.churchYearCents(90))
        assertEquals(604_788L, WebStore.churchYearCents(101))
        assertEquals(1_197_600L, WebStore.churchYearCents(200))
        assertEquals(5_988_000L, WebStore.churchYearCents(1000))
        // From 10 people up, every size is exactly $59.88 a person a year.
        (10..1000).forEach { assertEquals("$it", it * 5_988L, WebStore.churchYearCents(it)) }
        assertEquals(499L, WebStore.CHURCH_SEAT_MONTH_CENTS)
        // Every size sold above costs what churchYearCents says, and bigger never costs less.
        WebStore.CHURCH.forEach { assertEquals(it.name, Math.round(it.priceUsd * 100), WebStore.churchYearCents(it.seats)) }
        (1..1000).zipWithNext().forEach { (a, b) -> assertTrue("$a→$b", WebStore.churchYearCents(b) >= WebStore.churchYearCents(a)) }
        // Moving up from the church page: 100 people and up, $59.88 a person.
        assertEquals(5_988L, ChurchUpgrade.SEAT_CENTS)
        assertEquals(listOf(200, 300, 400, 500, 600, 700, 800, 900, 1000), ChurchUpgrade.options(100))
        assertEquals(1_796_400L, ChurchUpgrade.yearCents(300))
        assertEquals("\$17,964.00", ChurchUpgrade.money(ChurchUpgrade.yearCents(300)))
        ChurchUpgrade.SIZES.forEach { assertEquals(it * ChurchUpgrade.SEAT_CENTS, ChurchUpgrade.yearCents(it)) }
    }

    @Test fun pricesInASentence() {
        assertEquals("\$2", WebStore.sentencePrice(2.0))
        assertEquals("\$80", WebStore.sentencePrice(80.0))
        assertEquals("\$1,000", WebStore.sentencePrice(1000.0))
        assertEquals("\$70.99", WebStore.sentencePrice(70.99))
        assertEquals("\$300.60", WebStore.sentencePrice(300.6))
        assertEquals(3.00, WebStore.lowestMonthly().priceUsd, 0.001)
        assertEquals("\$3", WebStore.lowestMonthly().shortText)
        assertEquals("\$66.99", WebStore.complete(WebStore.Term.YEAR).shortText)
    }

    /** The setup card's Complete line reads right whichever is cheaper (each plan has its own price). */
    @Test fun setupCompleteLineReadsRight() {
        fun apart(vararg p: Plan) = p.sumOf { WebStore.planItem(it, WebStore.Term.YEAR).priceUsd }
        val c = WebStore.complete(WebStore.Term.YEAR).priceUsd
        // Faith + Fitness + Wellness: $64.97 apart.
        assertEquals("Or all four as Complete for \$66.99 a year, just \$2.02 more than these 3.",
            com.holysteps.app.ui.screens.completeVsApart(c, apart(Plan.FAITH, Plan.FITNESS, Plan.WELLNESS), 3))
        // Faith + Cycle: $41.98 apart.
        assertEquals("Or all four as Complete for \$66.99 a year, just \$25.01 more than these 2.",
            com.holysteps.app.ui.screens.completeVsApart(c, apart(Plan.FAITH, Plan.CYCLE), 2))
        assertEquals("Or all four as Complete for \$66.99 a year, the same as these 2 on their own.",
            com.holysteps.app.ui.screens.completeVsApart(66.99, 66.99, 2))
        assertEquals("Or all four as Complete for \$66.99 a year, \$33.01 less than these 3 on their own.",
            com.holysteps.app.ui.screens.completeVsApart(66.99, 100.0, 3))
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
        assertEquals("Women's Wellness or Wellness", Feature.TRENDS.planLabel(true, webStore = true))
        assertEquals("Complete", Feature.HABIT_TEMPLATES.planLabel(true, webStore = true))
        assertEquals("Stillness", Plan.FAITH.nameFor(false))
    }

    @Test fun freeWeekReminderNamesTheFreeWeek() {
        // Owner, Dec 10 (CX quick wins): the person who has the free week is told what it is and when it ends, as
        // "free week" (never "trial", never "your plan": they never chose one).
        assertEquals("Your free week ends in 3 days", PlanReminder.text("soon", PlanReminder.TRIAL, 1_800_000_000_000L, java.time.ZoneId.of("America/New_York"), false).first)
        assertEquals("Your free week has ended", PlanReminder.text("ended", PlanReminder.TRIAL).first)
        listOf("soon", "ended").forEach { k -> PlanReminder.text(k, PlanReminder.TRIAL, 1_800_000_000_000L).toList().forEach {
            assertFalse(it, Regex("(?i)\\btrial|your plan").containsMatchIn(it))
        } }
        assertTrue(PlanReminder.text("ended", "Faith").first.contains("Faith plan"))
    }
}
