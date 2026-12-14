package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OutcomeJourneysTest {
    @Test fun hasTheSevenPromisedOutcomesWithUniqueSteps() {
        assertEquals(listOf(
            "Better Sleep Tonight", "Stronger Walk With God", "Break a Habit", "Understand My Cycle",
            "Men's Strength and Wellness", "New Parent Support", "Walk, Pray and Recover",
        ), OutcomeJourneys.all.map { it.title })
        assertEquals(OutcomeJourneys.all.size, OutcomeJourneys.all.map { it.id }.toSet().size)
        OutcomeJourneys.all.forEach { journey ->
            assertTrue(journey.steps.size >= 3)
            assertEquals(journey.steps.size, journey.steps.map { it.id }.toSet().size)
            assertTrue(journey.steps.all { it.route.isNotBlank() && it.detail.isNotBlank() })
        }
    }

    @Test fun wellnessModeNeverSeesPrayerJourneys() {
        val wellness = OutcomeJourneys.forMode(faith = false)
        assertTrue(wellness.none { it.faith })
        val words = Regex("""\b(God|pray|prayer|Scripture|Bible|devotional)\b""", RegexOption.IGNORE_CASE)
        wellness.forEach { j ->
            val text = (listOf(j.title, j.outcome) + j.steps.flatMap { listOf(it.title, it.detail) }).joinToString(" ")
            assertTrue("faith words in a Wellness journey: ${j.id}", !words.containsMatchIn(text))
            assertTrue("prayer routes in a Wellness journey: ${j.id}", j.steps.none { it.route in setOf("prayer_walk", "prayer_list", "devotional", "bible") })
        }
        assertEquals(OutcomeJourneys.all.size, OutcomeJourneys.forMode(faith = true).size)
    }
}
