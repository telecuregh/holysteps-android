package com.holysteps.app.today

import com.holysteps.app.data.Feature
import com.holysteps.app.data.TodayPlan
import com.holysteps.app.data.TodayPlan.Care
import com.holysteps.app.data.TodayPlan.Input
import com.holysteps.app.data.TodayPlan.Upsell
import com.holysteps.app.data.TodayPlan.Walk
import com.holysteps.app.data.TodayPlan.Word
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.canUse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The shared test vectors of TODAY-SPEC.md (V1 to V11, with the Dec 18 changes) and the rules around them. */
class TodayPlanTest {
    private val WED = "2026-12-16"
    private val SUN = "2026-12-20"
    private val V3_WEEK = listOf(20.0, 0.0, 30.0, 25.0, 0.0, 40.0, 20.0)

    private fun input(date: String = WED, access: Set<String> = emptySet(), mode: String = "faith") =
        Input(date = date, dayOfYear = 352, mode = mode, access = access)

    private fun build(i: Input) = TodayPlan.buildToday(i)!!

    @Test fun v1_freeUserFaithWednesdayNoData() {
        val p = build(input())
        assertEquals(Word("verse", "votd-352", "none"), p.word)
        assertEquals(Walk(10, "steady", false), p.walk)
        assertEquals(Care("general-2", "general"), p.care)
        assertNull(p.upsell)
    }

    @Test fun v2_sundayGivesTheSample() {
        assertEquals(Word("verse", "votd-352", "sample"), build(input(date = SUN)).word)
    }

    @Test fun v3_fitnessAdaptsToTheWeek() {
        assertEquals(Walk(20, "steady", true), build(input(access = setOf("fitness")).copy(walkMinutesLast7 = V3_WEEK)).walk)
    }

    @Test fun v4_fitnessAllZeros() {
        assertEquals(Walk(10, "steady", true), build(input(access = setOf("fitness")).copy(walkMinutesLast7 = List(7) { 0.0 })).walk)
        assertEquals(Walk(10, "steady", true), build(input(access = setOf("fitness"))).walk)   // missing data = all zeros
    }

    @Test fun v5_fitnessCapsAt45() {
        assertEquals(45, build(input(access = setOf("fitness")).copy(walkMinutesLast7 = List(7) { 60.0 })).walk.minutes)
    }

    @Test fun v6_shortNightWithFitness() {
        val p = build(input(access = setOf("fitness")).copy(walkMinutesLast7 = V3_WEEK, sleepHours = 5.0))
        assertEquals(Walk(15, "easy", true), p.walk)
        assertEquals(Care("sleep-1", "sleep"), p.care)
    }

    @Test fun v7_cycleAccessLutealNoFitness_walkIsNotChanged() {
        val p = build(input(access = setOf("cycle")).copy(cyclePhase = "luteal"))
        assertEquals(Walk(10, "steady", false), p.walk)   // Dec 18: the cycle phase never changes the walk
        assertEquals(Care("cycle-luteal-1", "cycle"), p.care)
    }

    @Test fun v8_wellnessModeNoPlansWednesday() {
        val p = build(input(mode = "wellness"))
        assertEquals(Word("thought", "thought-22", "none"), p.word)
        assertEquals("sample", build(input(date = SUN, mode = "wellness")).word.audio)
        assertEquals("full", build(input(mode = "wellness", access = setOf("cycle"))).word.audio)   // any plan
    }

    @Test fun v9_faithAccessWithAReadingInProgress() {
        val p = build(input(access = setOf("faith")).copy(readingInProgress = TodayPlan.Reading("plan", "john21", 5)))
        assertEquals(Word("reading", "john21:5", "full"), p.word)
    }

    @Test fun v10_afterAFreeWeekEnded_neverInTeenMode() {
        val ended = input().copy(freeWeekEnded = true)
        assertEquals(Upsell("fitness", "walk-adapts"), build(ended).upsell)
        assertNull(build(ended.copy(teen = true)).upsell)
    }

    @Test fun v11_kidsProfileHasNoCard() {
        assertNull(TodayPlan.buildToday(input().copy(kids = true)))
        assertNull(TodayPlan.buildToday(input(access = TodayPlan.ALL_PLANS).copy(kids = true, freeWeek = true)))
    }

    // ── The Dec 18 changes ──────────────────────────────────────────────────────────────────────────────────

    @Test fun cyclePhaseNeverChangesTheWalk_withAnyAccessOrPhase() {
        val accesses = listOf(emptySet(), setOf("cycle"), setOf("fitness"), setOf("cycle", "fitness"), TodayPlan.ALL_PLANS)
        for (access in accesses) for (teen in listOf(false, true)) for (sleep in listOf(null, 5.0, 8.0)) {
            val base = input(access = access).copy(walkMinutesLast7 = V3_WEEK, sleepHours = sleep, teen = teen)
            val without = build(base).walk
            for (phase in TodayPlan.PHASES) assertEquals("$access $phase teen=$teen sleep=$sleep", without, build(base.copy(cyclePhase = phase)).walk)
        }
    }

    @Test fun cyclePhaseOnlyPicksTheCareTip_andOnlyWithCycleAccess() {
        for (phase in TodayPlan.PHASES) {
            assertEquals(Care("cycle-$phase-1", "cycle"), build(input(access = setOf("cycle")).copy(cyclePhase = phase)).care)
            assertEquals(Care("teen-cycle-$phase-1", "cycle"), build(input(access = setOf("cycle")).copy(cyclePhase = phase, teen = true)).care)
            assertEquals("no Cycle plan: a general tip", Care("general-2", "general"), build(input(access = setOf("fitness")).copy(cyclePhase = phase)).care)
        }
        assertEquals("an unknown phase is not used", "general", build(input(access = setOf("cycle")).copy(cyclePhase = "fertile")).care.matched)
    }

    @Test fun theUserCanChangeTodaysMinutes_5to60_inStepsOf5() {
        assertEquals(25, TodayPlan.adjustMinutes(20, +1))
        assertEquals(15, TodayPlan.adjustMinutes(20, -1))
        assertEquals(5, TodayPlan.adjustMinutes(10, -1))
        assertEquals(5, TodayPlan.adjustMinutes(5, -1))
        assertEquals(60, TodayPlan.adjustMinutes(55, +1))
        assertEquals(60, TodayPlan.adjustMinutes(60, +1))
        assertEquals(60, TodayPlan.adjustMinutes(999, +1))
        assertEquals(5, TodayPlan.adjustMinutes(-3, -1))
        // off-step values land on the next multiple of 5 in the direction asked
        assertEquals(25, TodayPlan.adjustMinutes(22, +1)); assertEquals(20, TodayPlan.adjustMinutes(22, -1))
        var m = 5; val seen = mutableListOf(m)
        repeat(20) { m = TodayPlan.adjustMinutes(m, +1); seen += m }
        assertEquals((5..60 step 5).toList(), seen.distinct())
        assertEquals("no choice: the suggestion", 20, TodayPlan.walkMinutesFor(20, 0))
        assertEquals(35, TodayPlan.walkMinutesFor(20, 35))
        assertEquals(60, TodayPlan.walkMinutesFor(20, 500))
    }

    // ── The rules around the vectors ────────────────────────────────────────────────────────────────────────

    @Test fun roundingIsToTheNearest5_halvesUp() {
        assertEquals(20, TodayPlan.roundTo5(21.2)); assertEquals(25, TodayPlan.roundTo5(22.5)); assertEquals(20, TodayPlan.roundTo5(22.49))
        assertEquals(30, TodayPlan.adaptiveMinutes(List(7) { 25.0 }))     // 27.5 goes up
        assertEquals(10, TodayPlan.adaptiveMinutes(List(7) { 3.0 }))      // never under 10
        assertEquals(10, TodayPlan.adaptiveMinutes(listOf(Double.NaN, -5.0)))
    }

    @Test fun aRunningFreeWeekOpensAllFour() {
        val p = build(input().copy(freeWeek = true, walkMinutesLast7 = V3_WEEK, cyclePhase = "follicular", sleepHours = 5.0))
        assertEquals("full", p.word.audio)
        assertEquals(Walk(15, "easy", true), p.walk)
        assertEquals("cycle", p.care.matched)
        assertNull(p.upsell)
    }

    @Test fun shortNightNeedsFitnessOrWellness_andNeverRaisesTheWalk() {
        assertEquals(Walk(10, "steady", false), build(input().copy(sleepHours = 4.0)).walk)
        assertEquals("general", build(input(access = setOf("faith", "cycle")).copy(sleepHours = 4.0)).care.matched)
        val w = build(input(access = setOf("wellness")).copy(sleepHours = 5.9))
        assertEquals(Walk(10, "easy", false), w.walk); assertEquals("sleep", w.care.matched)
        assertEquals("steady", build(input(access = setOf("wellness")).copy(sleepHours = 6.0)).walk.pace)
        // cycle comes before sleep for the tip
        assertEquals("cycle", build(input(access = setOf("cycle", "fitness")).copy(sleepHours = 5.0, cyclePhase = "menstrual")).care.matched)
    }

    @Test fun upsellOrderAndLimits() {
        fun up(access: Set<String>, mode: String = "faith", female: Boolean = false, ended: Boolean = true, freeWeek: Boolean = false) =
            build(input(access = access, mode = mode).copy(freeWeekEnded = ended, female = female, freeWeek = freeWeek)).upsell
        assertNull("never had a free week", up(emptySet(), ended = false))
        assertNull("a free week is running", up(emptySet(), freeWeek = true))
        assertNull("all four", up(TodayPlan.ALL_PLANS))
        assertEquals(Upsell("fitness", "walk-adapts"), up(setOf("faith", "cycle", "wellness")))
        assertEquals(Upsell("faith", "word-audio"), up(setOf("fitness")))
        assertEquals(Upsell("cycle", "care-matches"), up(setOf("fitness", "faith"), female = true))
        assertEquals(Upsell("cycle", "care-matches"), up(setOf("fitness"), mode = "wellness", female = true))
        assertEquals(Upsell("complete", "all-three"), up(setOf("fitness"), mode = "wellness"))
        assertNull(up(setOf("fitness", "faith")))                    // a man missing only Cycle: nothing to say
        assertNull(up(setOf("fitness", "faith", "cycle")))
        for (a in listOf(emptySet(), setOf("fitness"), setOf("faith"))) for (m in listOf("faith", "wellness")) for (f in listOf(true, false))
            assertNull(build(input(access = a, mode = m).copy(freeWeekEnded = true, female = f, teen = true)).upsell)
    }

    @Test fun everyIdTheRulesGiveIsAKnownOne() {
        for (day in 1..366) for (phase in listOf<String?>(null) + TodayPlan.PHASES) for (teen in listOf(false, true)) for (sleep in listOf(null, 4.0)) {
            val p = build(Input(date = WED, dayOfYear = day, access = TodayPlan.ALL_PLANS, cyclePhase = phase, teen = teen, sleepHours = sleep))
            assertTrue(p.care.tipId, p.care.tipId in TodayPlan.TIP_IDS)
            assertTrue(p.care.tipId.startsWith("teen-cycle-") == (teen && phase != null))
        }
        for (day in 1..366) assertTrue(build(Input(date = WED, dayOfYear = day, mode = "wellness")).word.refId in TodayPlan.THOUGHT_IDS)
        assertEquals(14 + 3 + 12 + 12, TodayPlan.TIP_IDS.toSet().size)
        assertEquals(30, TodayPlan.THOUGHT_IDS.size)
    }

    // ── What is free today stays free ───────────────────────────────────────────────────────────────────────

    @Test fun theFreeCardIsWhole_andNothingFreeTodayMovesBehindAPlan() {
        // A free person on any day gets all three steps: a 10-minute walk, a general tip, and the Sunday sample.
        for (day in 1..366) for (mode in listOf("faith", "wellness")) {
            val p = TodayPlan.buildToday(Input(date = WED, dayOfYear = day, mode = mode, sleepHours = 4.0, cyclePhase = "luteal"))
            assertNotNull(p); p!!
            assertEquals(Walk(10, "steady", false), p.walk)
            assertEquals("general", p.care.matched)
            assertNull(p.upsell)
        }
        // Reading and hearing the Bible are free for everyone today, and the card changes nothing about that.
        assertTrue(UserProfile().canUse(Feature.BIBLE_AUDIO))
        // The card and its store never check a plan themselves and never lock a screen: the only gate is the pure
        // function's access set, which decides what the card suggests, not what the app opens.
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        for (name in listOf("ui/screens/TodayPlanCard.kt", "data/TodayStore.kt", "data/TodayContent.kt", "data/TodayPlan.kt")) {
            val src = File(main, "kotlin/com/holysteps/app/$name").readText()
            for (banned in listOf("canUse(", "hasPaid(", "lockedLook", "PlanLock", "PlanOverrides", "WebCheckout"))
                assertFalse("$name must not gate or sell by itself: $banned", src.contains(banned))
        }
        val card = File(main, "kotlin/com/holysteps/app/ui/screens/TodayPlanCard.kt").readText()
        assertTrue(card.contains("onSeePlans(") && !card.contains("http"))
    }

    @Test fun pureFilesHaveNoAndroidImports() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        for (name in listOf("TodayPlan.kt", "TodayContent.kt")) {
            val src = File(main, "kotlin/com/holysteps/app/data/$name").readText()
            assertFalse(name, Regex("""^import (android|androidx|org\.json|kotlinx)""", RegexOption.MULTILINE).containsMatchIn(src))
        }
    }
}
