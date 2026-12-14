package com.holysteps.app.qa2

import com.holysteps.app.data.UserGender
import com.holysteps.app.ui.screens.ALL_PLANS
import com.holysteps.app.ui.screens.activeDevotionalPlan
import com.holysteps.app.ui.screens.devotionalPlanFinished
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2: a devotional plan never ended. After its last day (21 or 30) the next morning showed that day again with
 * "Complete Day 30", gave its 20 points again every day, and Home and Faith said "Day 31 of your plan" forever.
 */
class DevotionalPlanEndTest {
    private fun src(path: String): String = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @Test fun aPlanIsFinishedOnlyAfterItsLastDay() {
        ALL_PLANS.forEach { p ->
            val n = p.days.size
            assertTrue(p.id, n == 21 || n == 30)
            // devotionalDay is the next day to read: day 1 at the start, n + 1 once day n is done.
            assertFalse(devotionalPlanFinished(1, n))
            assertFalse(devotionalPlanFinished(n, n))
            assertTrue(devotionalPlanFinished(n + 1, n))
            assertTrue(devotionalPlanFinished(n + 9, n))
        }
        // The VM's default (no plan length given) never stops a plan.
        assertFalse(devotionalPlanFinished(400, Int.MAX_VALUE))
    }

    @Test fun theActivePlanIsTheChosenOneOrTheFirstForThePerson() {
        assertEquals("faith_foundations_21", activeDevotionalPlan("faith_foundations_21", UserGender.MALE).id)
        assertEquals("men_strength_30", activeDevotionalPlan(null, UserGender.MALE).id)
        assertEquals("women_strength_30", activeDevotionalPlan("gone", UserGender.FEMALE).id)
    }

    @Test fun completingAfterTheEndGivesNothing() {
        val vm = src("data/AppViewModel.kt")
        val f = vm.substringAfter("fun completeDevotionalDay(planDays: Int = Int.MAX_VALUE)").substringBefore("fun undoDevotionalDay")
        assertTrue(f.contains("devotionalPlanFinished(prefs[PrefKeys.DEVOTIONAL_DAY] ?: 1, planDays)) return@edit"))
        assertTrue(f.indexOf("return@edit") < f.indexOf("prefs.award(20)"))
        val screen = src("ui/screens/DevotionalScreen.kt")
        assertEquals(2, Regex("""completeDevotionalDay\(activePlan\.days\.size\)""").findAll(screen).count())
        assertTrue(screen.contains("if (state.devotionalReadToday || finished) return@LaunchedEffect"))
        assertTrue(screen.contains("\"🎉 Plan complete!\""))
    }

    @Test fun homeAndFaithStopSayingDay31() {
        assertTrue(src("ui/screens/HomeScreen.kt").contains("!devotionalPlanFinished(state.devotionalDay, activeDevotionalPlan("))
        assertTrue(src("ui/screens/FaithScreen.kt").contains("devotionalPlanFinished(state.devotionalDay, activeDevotionalPlan("))
    }

    @Test fun planCompleteIsTranslated() {
        val es = (File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText()
        assertTrue(es.contains("\"🎉 Plan complete!\""))
    }
}
