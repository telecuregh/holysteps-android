package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/**
 * Every lockable feature against every way of holding the app: free, each plan on its own, Complete, the free week
 * and a plan that has ended. The table is written out by hand from what each plan is sold as, so a change to
 * Plans.kt that opens or closes something by mistake fails here.
 */
class PlanMatrixTest {
    private val d = 86_400_000L
    private val now = 1_794_430_000_000L
    private fun user(ends: PlanEnds = PlanEnds()) = UserProfile(planEnds = ends)
    private val free = user()
    private fun only(p: Plan) = user(PlanEnds().with(p, now + d))
    private val complete = user(PlanEnds(now + d, now + d, now + d, now + d))

    private val F = Plan.FAITH
    private val FIT = Plan.FITNESS
    private val C = Plan.CYCLE
    private val W = Plan.WELLNESS
    private val ANY = Plan.ALL

    /** The plans that open each feature on their own. An empty set means only Complete (all four) opens it. */
    private val opensWith: Map<Feature, Set<Plan>> = mapOf(
        Feature.BIBLE_JOURNEYS to setOf(F),
        Feature.VERSES_PREMIUM to setOf(F),
        Feature.SANCTUARY_FULL to setOf(F),
        Feature.BIBLE_AUDIO to ANY,         // free for everyone, narrators included
        Feature.DEVOTIONAL_PLANS to setOf(F),
        Feature.FAMILY_RELAY to setOf(F),
        Feature.PRAYER_WALK_MAP to setOf(F),
        Feature.HYMNS to setOf(F),
        Feature.BIBLE_NOTES to ANY,         // highlights and notes are free for everyone
        Feature.ADAPTIVE_COACH to setOf(FIT),
        Feature.FORM_COACH to setOf(FIT),
        Feature.WALK_PLUS to setOf(FIT),
        Feature.WALK_AI_CHECK to setOf(FIT),
        Feature.REAL_STAKES to setOf(FIT),
        Feature.WEARABLE_INSIGHTS to setOf(FIT, W),
        Feature.CYCLE_INSIGHTS to setOf(C),
        Feature.PARTNER_COACHING to setOf(C, W),
        Feature.TRENDS to setOf(C, W),
        Feature.BABY_TRACKER to setOf(C, W),
        Feature.BODY_ENERGY to setOf(C, W),
        Feature.MENS_HEALTH to setOf(W),
        Feature.MENS_MIND_AUDIO to setOf(W),    // the full Men's Mental Health audio library
        Feature.WOMEN_MIND_AUDIO to setOf(C),   // the full Women's Mental Health audio library
        Feature.AI_UNLIMITED to ANY,
        Feature.LIVE_ROOMS to ANY,
        Feature.JOURNAL_HISTORY to ANY,
        Feature.CREATE_GROUP to ANY,
        Feature.HABIT_TEMPLATES to emptySet(),
        Feature.CHURCH to emptySet(),           // a church needs all four plans (Complete, or a Family or Church seat)
    )

    @Test fun everyFeatureIsInTheTable() {
        assertEquals("A feature was added or removed: update the table", Feature.entries.toSet(), opensWith.keys)
    }

    @Test fun freeOpensNothingThatIsLocked() {
        for (f in Feature.entries) assertEquals("$f on the free app", f in FREE_LIKE_BIBLE_APPS, free.canUse(f, now))
        assertFalse(free.hasAnyPlan(now))
        assertEquals("Free", free.planName(now))
    }

    @Test fun eachPlanOnItsOwnOpensExactlyItsFeatures() {
        for (p in Plan.entries) for (f in Feature.entries) {
            val expected = p in opensWith.getValue(f)
            assertEquals("$f with only ${p.displayName}", expected, only(p).canUse(f, now))
        }
    }

    @Test fun completeAndTheFreeWeekOpenEverything() {
        // The free week is all four plans for seven days, so it is the same account shape as Complete.
        for (f in Feature.entries) assertTrue("$f should be open with Complete", complete.canUse(f, now))
        assertTrue(complete.hasAllPlans(now))
        assertEquals("Complete", complete.planName(now))
    }

    @Test fun everythingClosesAgainTheMomentAPlanEnds() {
        val ended = user(PlanEnds(now - 1, now - 1, now - 1, now - 1))
        for (f in Feature.entries) assertEquals("$f after the plan ends", f in FREE_LIKE_BIBLE_APPS, ended.canUse(f, now))
        assertEquals("Free", ended.planName(now))
        // The last millisecond still counts; the end itself does not.
        assertTrue(user(PlanEnds(faith = now + 1)).canUse(Feature.HYMNS, now))
        assertFalse(user(PlanEnds(faith = now)).canUse(Feature.HYMNS, now))
    }

    @Test fun threePlansAreNotComplete() {
        val three = user(PlanEnds(faith = now + d, fitness = now + d, cycle = now + d))
        assertFalse(three.canUse(Feature.HABIT_TEMPLATES, now))
        assertFalse(three.canUse(Feature.MENS_HEALTH, now))
        assertFalse(three.hasAllPlans(now))
    }

    @Test fun theLimitsFollowThePlan() {
        assertEquals(HABIT_CIRCLE_FREE_LIMIT, free.habitCircleLimit(now))
        for (p in Plan.entries) assertEquals(HABIT_CIRCLE_PLUS_LIMIT, only(p).habitCircleLimit(now))
        assertEquals(HABIT_CIRCLE_PREMIUM_LIMIT, complete.habitCircleLimit(now))
        assertEquals(SAFETY_FREE_CIRCLE_MAX, free.safetyCircleLimit(now))
        assertEquals(SAFETY_FAMILY_CIRCLE_MAX, only(FIT).safetyCircleLimit(now))
        assertEquals(SAFETY_FAMILY_CIRCLE_MAX, complete.safetyCircleLimit(now))
        for (p in listOf(F, C, W)) assertEquals(SAFETY_FREE_CIRCLE_MAX, only(p).safetyCircleLimit(now))
    }

    @Test fun theDevotionalIsFullForTheFirstFreeDaysThenWithFaith() {
        // The Faith plan is sold with "each day's full reflection and challenge"; the first few days are free.
        assertTrue(free.fullDevotional(DEVOTIONAL_FREE_DAYS, now))
        assertFalse(free.fullDevotional(DEVOTIONAL_FREE_DAYS + 1, now))
        assertFalse(only(FIT).fullDevotional(40, now))
        assertTrue(only(F).fullDevotional(40, now))
        assertTrue(complete.fullDevotional(40, now))
    }

    @Test fun everyLockedFeatureNamesAPlanToBuy() {
        for (f in Feature.entries) {
            val label = f.planLabel(faith = true, webStore = true)
            assertTrue("$f has no plan named on its paywall", label.isNotBlank())
            if (opensWith.getValue(f).isEmpty()) assertEquals("Complete", label)
        }
    }
}
