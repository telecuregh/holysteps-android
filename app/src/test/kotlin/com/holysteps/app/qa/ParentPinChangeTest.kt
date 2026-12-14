package com.holysteps.app.qa

import com.holysteps.app.data.Kids
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

private fun pinSrc(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()

/** Owner, Dec 10: changing the parent PIN didn't ask for the current one, so a child could reset it and leave. */
class ParentPinChangeTest {
    @Test fun aSetPinNeedsTheCurrentOneFirst() {
        assertEquals(Kids.PinChange.WRONG_CURRENT, Kids.pinChange(pinSet = true, currentTyped = "1111", currentMatches = false, newPin = "2222"))
        assertEquals(Kids.PinChange.WRONG_LENGTH, Kids.pinChange(pinSet = true, currentTyped = "", currentMatches = false, newPin = "2222"))
        assertEquals(Kids.PinChange.WRONG_LENGTH, Kids.pinChange(pinSet = true, currentTyped = "12", currentMatches = false, newPin = "2222"))
        assertEquals(Kids.PinChange.WRONG_LENGTH, Kids.pinChange(pinSet = true, currentTyped = "1234", currentMatches = true, newPin = "22"))
        assertEquals(Kids.PinChange.OK, Kids.pinChange(pinSet = true, currentTyped = "1234", currentMatches = true, newPin = "2222"))
    }

    @Test fun theFirstPinNeedsOnlyFourDigits() {
        assertEquals(Kids.PinChange.OK, Kids.pinChange(pinSet = false, currentTyped = "", currentMatches = false, newPin = "0000"))
        assertEquals(Kids.PinChange.WRONG_LENGTH, Kids.pinChange(pinSet = false, currentTyped = "", currentMatches = false, newPin = "123"))
    }

    @Test fun eachRefusalSaysWhy() {
        assertNull(Kids.pinChangeMessage(Kids.PinChange.OK))
        assertEquals("A PIN is 4 digits.", Kids.pinChangeMessage(Kids.PinChange.WRONG_LENGTH))
        assertEquals("That PIN isn't right.", Kids.pinChangeMessage(Kids.PinChange.WRONG_CURRENT))
    }

    @Test fun theOnlyWayToSetThePinChecksTheCurrentOne() {
        val vm = pinSrc("data/AppViewModel.kt")
        assertFalse(vm.contains("fun setKidsPin("))
        assertTrue(vm.contains("Kids.pinChange(pinSet, current, pinSet && checkKidsPin(current), newPin)"))
        assertTrue(pinSrc("ui/screens/KidsScreens.kt").contains("SetPinDialog(askCurrent = state.kidsPinSet"))
    }
}
