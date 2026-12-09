package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class DistanceUnitTest {
    @Test fun kilometersAreShownUnchanged() {
        assertEquals("5.0 km", DistanceUnit.KILOMETERS.distanceText(5.0))
        assertEquals("1.25", DistanceUnit.KILOMETERS.valueText(1.25, 2))
    }

    @Test fun milesConvertFromKilometers() {
        assertEquals("3.1 mi", DistanceUnit.MILES.distanceText(5.0))
        assertEquals("6.21", DistanceUnit.MILES.valueText(10.0, 2))
        assertEquals(0.621371, DistanceUnit.MILES.fromKm(1.0), 1e-9)
    }

    @Test fun badInputNeverProducesNegativeOrNaNText() {
        assertEquals("0.0", DistanceUnit.MILES.valueText(-3.0))
        assertEquals("0.0", DistanceUnit.KILOMETERS.valueText(-0.0))
        assertEquals("0.0", DistanceUnit.MILES.valueText(Double.NaN))
        assertEquals("0.0", DistanceUnit.KILOMETERS.valueText(Double.POSITIVE_INFINITY))
    }

    @Test fun numbersUseUsFormattingRegardlessOfPhoneLocale() {
        val saved = java.util.Locale.getDefault()
        try {
            java.util.Locale.setDefault(java.util.Locale.GERMANY)   // would print "1,5" with a naive format
            assertEquals("1.5 km", DistanceUnit.KILOMETERS.distanceText(1.5))
        } finally { java.util.Locale.setDefault(saved) }
    }

    @Test fun routeLengthsShowWholeNumbersOnlyWhenTheyAreWhole() {
        assertEquals("11 km", DistanceUnit.KILOMETERS.compactText(11.0))
        assertEquals("6.8 mi", DistanceUnit.MILES.compactText(11.0))      // not a misleading "7 mi"
        assertEquals("120 km", DistanceUnit.KILOMETERS.compactText(120.0))
        assertEquals("0 km", DistanceUnit.KILOMETERS.compactText(0.0))
    }

    @Test fun remainingNeverReadsZeroWhileSomethingIsLeft() {
        assertEquals("<0.1 km", DistanceUnit.KILOMETERS.remainingText(0.01))
        assertEquals("<0.1 mi", DistanceUnit.MILES.remainingText(0.05))
        assertEquals("1.5 km", DistanceUnit.KILOMETERS.remainingText(1.5))
        assertEquals("0.0 km", DistanceUnit.KILOMETERS.remainingText(0.0))
        assertEquals("0.0 mi", DistanceUnit.MILES.remainingText(-2.0))
    }

    @Test fun defaultUnitFollowsThePhoneRegion() {
        assertEquals(DistanceUnit.MILES, defaultDistanceUnit("US"))
        assertEquals(DistanceUnit.MILES, defaultDistanceUnit("gb"))
        assertEquals(DistanceUnit.MILES, defaultDistanceUnit(""))          // no region set → US default
        assertEquals(DistanceUnit.MILES, defaultDistanceUnit(null))
        assertEquals(DistanceUnit.KILOMETERS, defaultDistanceUnit("GH"))
        assertEquals(DistanceUnit.KILOMETERS, defaultDistanceUnit("DE"))
    }

    @Test fun switchingUnitsNeverChangesStoredProgress() {
        // Progress is stored in km; the unit only changes the label, so the same steps give the same journey position.
        val km = 5_000 * STEP_LENGTH_KM
        val inMiles = DistanceUnit.MILES.fromKm(km)
        assertEquals(km, inMiles / KM_TO_MILES, 1e-9)
    }
}

class LicenseCodeTest {
    @Test fun typedKeysAreForgivingAboutCaseSpacesAndDashes() {
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("gift-abcd2345"))
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("  GIFT ABCD2345 "))
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("giftabcd2345"))
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("abcd 2345"))      // prefix left off
    }

    @Test fun keyIsFoundInsideALinkOrSentence() {
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("https://holysteps.example/redeem?code=gift-abcd2345"))
        assertEquals("GIFT-ABCD2345", normalizeLicenseCode("My key is GIFT-ABCD2345, thanks"))
    }

    @Test fun nonKeysAreNotInventedIntoKeys() {
        assertEquals("HELLO", normalizeLicenseCode("hello"))
        assertEquals("GIFT-ABCD23456", normalizeLicenseCode("GIFT-ABCD23456"))   // 9 characters is not a key
        assertFalse(looksLikeLicenseCode(normalizeLicenseCode("some random qr text")))
        assertFalse(looksLikeLicenseCode(""))
    }

    @Test fun shapeCheckAcceptsExactlyAKey() {
        assertTrue(looksLikeLicenseCode("GIFT-ABCD2345"))
        assertFalse(looksLikeLicenseCode("GIFT-ABCD234"))
        assertFalse(looksLikeLicenseCode("gift-abcd2345"))                        // must be normalized first
    }
}
