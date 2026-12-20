package com.holysteps.app.logic

import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** App updates must never reset a paid subscription, an existing license, or an admin grant. */
class LicenseSafetyTest {
    @Test fun missingServerEndsNeverWipeSavedEnds() {
        val saved = PlanEnds(faith = 200L, fitness = 300L, cycle = 400L, wellness = 500L)
        assertEquals(saved, PlanEnds().preservingMissingFrom(saved))
        assertEquals(saved.active(250L), PlanEnds().preservingMissingFrom(saved).active(250L))
    }

    @Test fun realServerEndsAreHonoured() {
        val saved = PlanEnds(faith = 200L, fitness = 300L)
        val incoming = PlanEnds(faith = 150L, fitness = 350L)
        assertEquals(incoming, incoming.preservingMissingFrom(saved))
    }

    @Test fun partialMissingEndsKeepOnlyTheMissingPlans() {
        val saved = PlanEnds(faith = 200L, fitness = 300L, cycle = 400L, wellness = 500L)
        val merged = PlanEnds(fitness = 350L).preservingMissingFrom(saved)
        assertEquals(PlanEnds(faith = 200L, fitness = 350L, cycle = 400L, wellness = 500L), merged)
        assertTrue(Plan.FAITH in merged.active(100L))
    }

    @Test fun privacyExplanationLivesOnPrivacyPageOnly() {
        val root = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.exists() } ?: error("main source root not found")
        val offenders = root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .filter { it.name != "PrivacyPromise.kt" && it.name != "LegalText.kt" }
            .filter { it.readText().contains("PrivacyPromise.") }
            .map { it.name }.toList()
        assertEquals("PrivacyPromise used outside the privacy page: $offenders", emptyList<String>(), offenders)
    }

    @Test fun planPageViewsAreCountedInAggregate() {
        val root = listOf(File("src/main"), File("app/src/main")).firstOrNull { it.exists() } ?: error("main source root not found")
        val counted = root.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .any { it.readText().contains("FeatureUse.use(\"plan_page\")") }
        assertTrue("plan_page aggregate count missing", counted)
    }
}
