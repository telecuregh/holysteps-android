package com.holysteps.app.logic

import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.ListenPlanner
import com.holysteps.app.data.Persona
import com.holysteps.app.data.levelsFor
import org.junit.Assert.*
import org.junit.Test

/** Wording found while testing the web app: Wellness (Faith content off) shows no faith words. */
class WellnessWordingTest {
    private val faithWords = Regex("""\b(faith|faithful|pray|prayer|God|Bible|verse|scripture)\b""", RegexOption.IGNORE_CASE)

    @Test fun wellnessSetupChoicesHaveNoFaithWording() {
        for (p in Persona.values().filter { it != Persona.FAITH && it != Persona.UNSET }) {
            assertFalse(p.name, faithWords.containsMatchIn(p.blurbFor(faith = false)))
        }
        assertEquals("Walking goals, workouts, and faith on the move.", Persona.FITNESS.blurbFor(faith = true))
    }

    @Test fun wellnessListenSlotsAndRemindersHaveNoPrayerWording() {
        for (s in ListenPlanner.Slot.values()) {
            assertFalse(s.name, faithWords.containsMatchIn(s.labelFor(false)))
            assertFalse(s.name, faithWords.containsMatchIn(s.notifyTitleFor(false)))
        }
        assertEquals("Morning calm", ListenPlanner.Slot.MORNING.labelFor(false))
        assertEquals("Morning prayer", ListenPlanner.Slot.MORNING.labelFor(true))
    }

    @Test fun wellnessLevelsKeepTheFaithThresholds() {
        assertEquals(levelsFor(ContentMode.FAITH).map { it.minPoints }, levelsFor(ContentMode.WELLNESS).map { it.minPoints })
    }
}
