package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutcomeJourneysTest {
    @Test fun hasTheSevenPromisedOutcomesWithUniqueSteps() {
        assertEquals(listOf(
            "Better Sleep Tonight", "Stronger Walk With God", "Break a Habit", "Understand My Cycle",
            "Men's Strength and Health", "New Parent Support", "Walk, Pray and Recover",
        ), OutcomeJourneys.all.map { it.title })
        assertEquals(OutcomeJourneys.all.size, OutcomeJourneys.all.map { it.id }.toSet().size)
        OutcomeJourneys.all.forEach { journey ->
            assertTrue(journey.steps.size >= 3)
            assertEquals(journey.steps.size, journey.steps.map { it.id }.toSet().size)
            assertTrue(journey.steps.all { it.route.isNotBlank() && it.detail.isNotBlank() })
        }
    }
}
