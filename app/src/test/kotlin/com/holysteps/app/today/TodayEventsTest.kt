package com.holysteps.app.today

import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.LinkedRules
import com.holysteps.app.data.TodayPlan
import com.holysteps.app.data.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The Today card's usage events: seven fixed ids, and only the id (Dec 18 legal check, change 6). */
class TodayEventsTest {
    private val main: File get() = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    /** The code of a file, without its comments (which explain what is never sent, in those very words). */
    private fun src(path: String) = File(main, "kotlin/com/holysteps/app/$path").readLines()
        .filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") || it.trim().startsWith("/**") }.joinToString("\n") { it.substringBefore(" // ") }

    @Test fun theSevenFixedIds() {
        assertEquals(listOf("today_open", "today_word_done", "today_walk_done", "today_care_done", "today_complete", "today_upsell_shown", "today_upsell_tap"), TodayPlan.EVENTS)
    }

    @Test fun everyIdIsOnBothAllowLists() {
        for (id in TodayPlan.EVENTS) {
            assertTrue("anonymous counts: $id", id in FeatureUse.ALLOWED)
            assertEquals("counted under its own name", id, FeatureUse.counterForUse(id))
            assertTrue("linked usage: $id", id in LinkedRules.COUNTERS && LinkedRules.knownEvent(id))
            assertFalse("never a wellness-area flag", id in FeatureUse.AREA_FLAGS)
            // No second event is derived from it, so nothing else rides along.
            assertNull(UsageEvents.useFeatureForCounter(id))
        }
    }

    @Test fun aLinkedEventIsTheIdAlone_evenIfSomethingTriedToAddMore() {
        for (id in TodayPlan.EVENTS) {
            val plain = LinkedRules.sanitize(id, 1_000L)!!
            assertEquals(id, plain.n); assertTrue(plain.p.isEmpty())
            // What must never ride along has no property that could carry it: these keys are dropped by the rules.
            val tried = LinkedRules.sanitize(id, 1_000L, mapOf("tip" to "cycle-luteal-1", "matched" to "cycle", "phase" to "luteal", "sleep" to "5", "tipId" to "sleep-1", "minutes" to "20"))!!
            assertTrue("$id: ${tried.p}", tried.p.isEmpty())
            assertEquals("the name is not coarsened or changed", id, tried.n)
        }
    }

    @Test fun theIdsThemselvesSayNothingAboutTheContent() {
        val telling = Regex("cycle|phase|luteal|menstrual|follicular|ovulat|sleep|general|teen|faith|fitness|plan|tip|verse|thought|\\d")
        for (id in TodayPlan.EVENTS) assertFalse(id, telling.containsMatchIn(id))
    }

    /** The card and its store count with the one-argument call only: a fixed id from [TodayPlan], nothing built from the plan. */
    @Test fun theCardOnlyEverCountsAFixedId() {
        val call = Regex("""FeatureUse\.\w+\(([^)]*)\)""")
        var calls = 0
        for (path in listOf("ui/screens/TodayPlanCard.kt", "data/TodayStore.kt")) {
            val s = src(path)
            for (m in call.findAll(s)) {
                calls++
                val arg = m.groupValues[1].trim()
                assertTrue("$path: ${m.value}", m.value.startsWith("FeatureUse.count(") && (Regex("""^TodayPlan\.EV_[A-Z_]+$""").matches(arg) || arg.startsWith("when (step")))
            }
            // No other way out: no linked event, feature event or network call is made from here.
            for (banned in listOf("LinkedUsage", "FeatureUse.event", "FeatureUse.use(", "FeatureUse.step", "UsageEvents.", "Net.", "AppTelemetry", "Firebase", "http"))
                assertFalse("$path must not use $banned", s.contains(banned))
        }
        assertTrue(calls >= 5)
        // The store's "when (step)" picks among the three fixed ids only.
        val store = src("data/TodayStore.kt")
        val whenBlock = store.substringAfter("FeatureUse.count(when (step) {").substringBefore("})")
        assertEquals(listOf("TodayPlan.EV_WORD_DONE", "TodayPlan.EV_WALK_DONE", "TodayPlan.EV_CARE_DONE"), Regex("""TodayPlan\.EV_\w+""").findAll(whenBlock).map { it.value }.toList())
        // Nothing from the plan (tip id, match, phase, sleep, upsell plan or line) is ever handed to a count.
        for (path in listOf("ui/screens/TodayPlanCard.kt", "data/TodayStore.kt")) for (m in call.findAll(src(path)))
            for (leak in listOf("tipId", "matched", "cyclePhase", "sleepHours", "upsell", "lineId", "refId", "minutes", "pace")) assertFalse("${m.value} carries $leak", m.groupValues[1].contains(leak))
    }

    @Test fun whatIsStoredOnThePhoneIsFlagsOnly_andTheFileIsInTheBackup() {
        assertTrue(com.holysteps.app.data.TodayStore.FILE in com.holysteps.app.data.Backup.SHARED_FILES)
        val store = src("data/TodayStore.kt")
        for (leak in listOf("tipId", "matched", "cyclePhase", "sleepHours", "refId")) assertFalse(leak, store.contains(leak))
    }
}
