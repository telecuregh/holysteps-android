package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** Faith in Fitness: Full / Light / Off against Faith and Wellness mode, and the neutral twins it swaps in. */
class FitnessFaithTest {
    private fun state(mode: ContentMode, level: FitnessFaith) = AppState(user = UserProfile(contentMode = mode, fitnessFaith = level))

    @Test fun resolverMatrix() {
        for (level in FitnessFaith.entries) {
            // Faith mode: the setting applies as chosen.
            assertEquals(level, effectiveFitnessFaith(ContentMode.FAITH, level))
            // Wellness mode: no faith anywhere, whatever the setting says.
            assertEquals(FitnessFaith.OFF, effectiveFitnessFaith(ContentMode.WELLNESS, level))
        }
    }

    @Test fun helpersPerCell() {
        // (mode, level) → (fitnessFaithOn: faith at the finish and on share cards, fitnessFaithFull: faith mid-session)
        val expected = mapOf(
            (ContentMode.FAITH to FitnessFaith.FULL) to (true to true),
            (ContentMode.FAITH to FitnessFaith.LIGHT) to (true to false),
            (ContentMode.FAITH to FitnessFaith.OFF) to (false to false),
            (ContentMode.WELLNESS to FitnessFaith.FULL) to (false to false),
            (ContentMode.WELLNESS to FitnessFaith.LIGHT) to (false to false),
            (ContentMode.WELLNESS to FitnessFaith.OFF) to (false to false),
        )
        for ((k, v) in expected) {
            val s = state(k.first, k.second)
            assertEquals("on for $k", v.first, fitnessFaithOn(s))
            assertEquals("full for $k", v.second, fitnessFaithFull(s))
        }
    }

    @Test fun defaultsAndStoredNames() {
        assertEquals(FitnessFaith.FULL, UserProfile().fitnessFaith)
        assertEquals(FitnessFaith.FULL, FitnessFaith.fromName(null))
        assertEquals(FitnessFaith.FULL, FitnessFaith.fromName("SOMETHING_ELSE"))
        assertEquals(FitnessFaith.LIGHT, FitnessFaith.fromName("LIGHT"))
        assertEquals(FitnessFaith.OFF, FitnessFaith.fromName("OFF"))
        // Existing users keep the app as it was.
        assertTrue(fitnessFaithFull(AppState()))
    }

    @Test fun wordingIsFitnessOnlyNeverSecular() {
        assertEquals("Fitness only", FitnessFaith.OFF.label)
        for (f in FitnessFaith.entries) {
            assertFalse(f.label.contains("secular", ignoreCase = true))
            assertFalse(f.blurb.contains("secular", ignoreCase = true))
        }
    }

    @Test fun neutralTwinsNeverGoSilentOrFaith() {
        for (seed in -20..20) {
            val off = FitnessWords.finish(FitnessFaith.OFF, seed)
            assertTrue(off.text.isNotBlank())
            assertTrue(off.reference.isBlank())
            assertFalse("faith word in '${off.text}': ${firstFaithWord(off.text)}", looksFaith(off.text))
            val light = FitnessWords.finish(FitnessFaith.LIGHT, seed)
            assertTrue(light.reference.isNotBlank())
            assertEquals(light, FitnessWords.finish(FitnessFaith.FULL, seed))
            assertEquals(light, FitnessWords.finish(FitnessFaith.LIGHT, seed))    // the same walk always gets the same line
        }
        assertFalse(looksFaith(FitnessWords.shareLine(FitnessFaith.OFF)))
        assertTrue(looksFaith(FitnessWords.shareLine(FitnessFaith.LIGHT)))
        assertEquals("neutral", FitnessWords.live(FitnessFaith.LIGHT, "faith", "neutral"))
        assertEquals("neutral", FitnessWords.live(FitnessFaith.OFF, "faith", "neutral"))
        assertEquals("faith", FitnessWords.live(FitnessFaith.FULL, "faith", "neutral"))
    }

    @Test fun neutralRoutinesCarryNoFaithWords() {
        // Light and Fitness only use the Wellness twin of every guided workout during the session.
        for (r in libraryRoutines(null, UserGender.FEMALE, LifeStage.CYCLING, faith = false)) {
            assertFalse("faith word in ${r.id}: ${firstFaithWord(r.title)}", looksFaith(r.title))
        }
    }
}
