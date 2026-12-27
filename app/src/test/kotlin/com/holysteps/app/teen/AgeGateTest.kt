package com.holysteps.app.teen

import com.holysteps.app.data.AgeBand
import com.holysteps.app.data.AgeGate
import com.holysteps.app.data.AgeGate.Outcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The neutral age gate and Google Play's age signal (teen-13plus.md §1, §5.1; TEEN-CONTRACT §1). */
class AgeGateTest {
    @Test fun bandsFromMonthAndYear() {
        // Today: December 2026.
        assertEquals(Outcome.UNDER_13, AgeGate.fromBirth(2015, 1, 2026, 12))
        assertEquals(Outcome.TEEN, AgeGate.fromBirth(2013, 11, 2026, 12))   // 13 last month
        assertEquals(Outcome.TEEN, AgeGate.fromBirth(2009, 1, 2026, 12))    // 17
        assertEquals(Outcome.ADULT, AgeGate.fromBirth(2008, 11, 2026, 12))  // 18 last month
        assertEquals(Outcome.ADULT, AgeGate.fromBirth(1980, 6, 2026, 12))
    }

    @Test fun theBirthdayMonthCountsAsNotYet() {
        // Turning 13 this month: still under 13 until next month. Turning 18 this month: still Teen Mode.
        assertEquals(Outcome.UNDER_13, AgeGate.fromBirth(2013, 12, 2026, 12))
        assertEquals(Outcome.TEEN, AgeGate.fromBirth(2008, 12, 2026, 12))
        assertEquals(Outcome.TEEN, AgeGate.fromBirth(2013, 12, 2027, 1))
        assertEquals(Outcome.ADULT, AgeGate.fromBirth(2008, 12, 2027, 1))
    }

    @Test fun impossibleDatesAreRefused() {
        assertNull(AgeGate.fromBirth(2027, 1, 2026, 12))
        assertNull(AgeGate.fromBirth(2000, 13, 2026, 12))
        assertNull(AgeGate.fromBirth(1800, 1, 2026, 12))
    }

    @Test fun playSignalRanges() {
        assertNull(AgeGate.fromSignal(null, null))                 // not shared: the gate asks
        assertEquals(Outcome.UNDER_13, AgeGate.fromSignal(0, 12))
        assertEquals(Outcome.TEEN, AgeGate.fromSignal(13, 15))
        assertEquals(Outcome.TEEN, AgeGate.fromSignal(16, 17))
        assertEquals(Outcome.ADULT, AgeGate.fromSignal(18, null))
        assertEquals(Outcome.TEEN, AgeGate.fromSignal(13, null))   // open band starting under 18: protect the minor
        assertNull(AgeGate.fromSignal(10, 15))                     // straddles 13: the gate asks
    }

    @Test fun theSignalWins() {
        // A minor signal stands against a typed adult date (AB 1043).
        assertEquals(Outcome.TEEN, AgeGate.combine(Outcome.TEEN, Outcome.ADULT))
        assertEquals(Outcome.UNDER_13, AgeGate.combine(Outcome.ADULT, Outcome.UNDER_13))
        assertEquals(Outcome.UNDER_13, AgeGate.combine(Outcome.UNDER_13, null))
        assertEquals(Outcome.ADULT, AgeGate.combine(null, Outcome.ADULT))
        assertEquals(Outcome.ADULT, AgeGate.combine(Outcome.ADULT, null))
        // A typed date can only make it younger (as on iOS).
        assertEquals(Outcome.TEEN, AgeGate.combine(Outcome.ADULT, Outcome.TEEN))
    }

    @Test fun onlyTheBandIsKept() {
        assertNull(AgeGate.band(Outcome.UNDER_13))
        assertEquals("13-17", AgeGate.band(Outcome.TEEN)!!.phone)
        assertEquals("18+", AgeGate.band(Outcome.ADULT)!!.phone)
        assertEquals("teen", AgeBand.TEEN.server)
        assertEquals("adult", AgeBand.ADULT.server)
        assertEquals(AgeBand.TEEN, AgeBand.fromPhone("13-17"))
        assertNull(AgeBand.fromPhone("1990-05"))
    }

    @Test fun under13WaitsADay() {
        val t = 1_000_000_000L
        assertTrue(AgeGate.stillBlocked(t, t + 60_000))
        assertTrue(AgeGate.stillBlocked(t, t + AgeGate.RETRY_MS - 1))
        assertFalse(AgeGate.stillBlocked(t, t + AgeGate.RETRY_MS))
        assertFalse(AgeGate.stillBlocked(0, t))
    }

    @Test fun theBandOnlyMovesUpAndNeverAgainstTheSignal() {
        assertTrue(AgeGate.mayChange(null, AgeBand.TEEN, false))
        assertTrue(AgeGate.mayChange(null, AgeBand.ADULT, false))
        assertTrue(AgeGate.mayChange(AgeBand.TEEN, AgeBand.ADULT, false))
        assertFalse(AgeGate.mayChange(AgeBand.TEEN, AgeBand.ADULT, signalSaysMinor = true))
        assertFalse("the app never lowers a band", AgeGate.mayChange(AgeBand.ADULT, AgeBand.TEEN, false))
    }

    @Test fun theYearPickerHasNoDefaultAndCoversACentury() {
        val y = AgeGate.yearChoices(2026)
        assertEquals(2026, y.first()); assertEquals(1926, y.last())
    }

    /** The gate's words are the drafts' (teen-legal-drafts.md §1), and the birth date is never written anywhere. */
    @Test fun gateTextAndNoBirthDateStored() {
        val main = java.io.File("src/main").takeIf { it.isDirectory } ?: java.io.File("app/src/main")
        val screens = java.io.File(main, "kotlin/com/holysteps/app/ui/screens/TeenScreens.kt").readText()
        val entry = screens.substringAfter("fun AgeGateScreen(").substringBefore("private fun Title")
        assertTrue(entry.contains("AgeGroupChoice {"))
        assertFalse(entry.contains("BirthPicker"))
        assertTrue(entry.contains("AgeGate.combine(signalOutcome, answer)"))
        listOf("We use your birth month and year to check eligibility and turn on Teen Mode when needed.",
            "We use this only to set up the right experience, then keep just your age group. Your birth date isn't stored.",
            "HolySteps is for ages 13 and up.", "You're all set with Teen Mode.").forEach { assertTrue(it, screens.contains(it)) }
        val mode = java.io.File(main, "kotlin/com/holysteps/app/data/TeenMode.kt").readText()
        assertFalse(Regex("""put(Int|String)\("birth""").containsMatchIn(mode))
    }
}
