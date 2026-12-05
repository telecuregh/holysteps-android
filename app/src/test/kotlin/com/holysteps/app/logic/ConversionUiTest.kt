package com.holysteps.app.logic

import com.holysteps.app.data.Plan
import com.holysteps.app.data.ReviewPrompt
import com.holysteps.app.data.WebStore
import com.holysteps.app.ui.screens.savePercent
import org.junit.Assert.*
import org.junit.Test

class ConversionUiTest {
    private fun item(term: WebStore.Term, usd: Double) = WebStore.Item("x", "X", Plan.ALL, 1, term, usd)

    @Test fun yearlySavingComesFromRealPrices() {
        assertEquals(44, savePercent(item(WebStore.Term.MONTH, 14.99), item(WebStore.Term.YEAR, 99.99)))   // Complete
        assertEquals(65, savePercent(item(WebStore.Term.MONTH, 10.99), item(WebStore.Term.YEAR, 44.99)))   // Cycle
        assertEquals(44, savePercent(item(WebStore.Term.MONTH, 8.99), item(WebStore.Term.YEAR, 59.99)))    // Fitness
        assertEquals(62, savePercent(item(WebStore.Term.MONTH, 10.99), item(WebStore.Term.YEAR, 49.99)))   // Wellness
        assertEquals(40, savePercent(item(WebStore.Term.MONTH, 6.99), item(WebStore.Term.YEAR, 49.99)))    // Faith
        assertNull(savePercent(item(WebStore.Term.MONTH, 5.0), item(WebStore.Term.YEAR, 60.0)))
    }

    @Test fun reviewAskedAfterAGoodMomentAtMostEvery90Days() {
        val now = 1_000_000_000_000L
        assertFalse(ReviewPrompt.due(3, 2, 0L, now))
        assertTrue(ReviewPrompt.due(7, 0, 0L, now))
        assertTrue(ReviewPrompt.due(0, 9, 0L, now))
        assertFalse(ReviewPrompt.due(7, 0, now - 89L * 86_400_000, now))
        assertTrue(ReviewPrompt.due(7, 0, now - 90L * 86_400_000, now))
    }

    @Test fun plansUseCurrentNamesAndFitnessListsFitnessOnly() {
        assertFalse(Plan.WELLNESS.tagline.startsWith("For men"))
        assertTrue(Plan.FITNESS.features.none { it.contains("safety circle", true) || it.contains("Calm check", true) })
        assertTrue(Plan.FAITH.features.none { it.contains("sermon", true) })
    }
}
