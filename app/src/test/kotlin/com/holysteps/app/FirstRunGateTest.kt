package com.holysteps.app

import com.holysteps.app.data.FirstRunGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** First run: setup can always go back to the welcome screen to sign in, and back never leaves the app mid-setup. */
class FirstRunGateTest {
    @Test fun automaticRestoreRequiresAnEmptyInstallAndTheCorrectSignedInOwner() {
        assertTrue(FirstRunGate.autoRestore(true, false, true, true))
        assertFalse(FirstRunGate.autoRestore(false, false, true, true))
        assertFalse(FirstRunGate.autoRestore(true, true, true, true))
        assertFalse(FirstRunGate.autoRestore(true, false, false, true))
        assertFalse(FirstRunGate.autoRestore(true, false, true, false))
    }

    @Test fun welcomeShowsOnFirstLaunchAndWhenSetupAsksForIt() {
        assertTrue(FirstRunGate.showWelcome(completedOnboarding = false, seenPrompt = false, accountOnPhone = false, reopened = false))
        // Created an account, then went on to setup: setup shows, unless the person asks to sign in instead.
        assertFalse(FirstRunGate.showWelcome(false, seenPrompt = true, accountOnPhone = true, reopened = false))
        assertFalse(FirstRunGate.showWelcome(false, seenPrompt = false, accountOnPhone = true, reopened = false))
        assertTrue(FirstRunGate.showWelcome(false, seenPrompt = false, accountOnPhone = true, reopened = true))
        assertTrue(FirstRunGate.showWelcome(false, seenPrompt = false, accountOnPhone = false, reopened = true))
        // Signed in / continued: the welcome screen is done.
        assertFalse(FirstRunGate.showWelcome(false, seenPrompt = true, accountOnPhone = false, reopened = false))
        // Setup finished: never again.
        assertFalse(FirstRunGate.showWelcome(completedOnboarding = true, seenPrompt = false, accountOnPhone = false, reopened = true))
    }

    @Test fun backGoesToThePreviousStepThenToTheWelcomeScreen() {
        val flow = listOf("mode", "welcome", "persona", "faith")
        assertEquals("persona", FirstRunGate.previousStep(flow, "faith"))
        assertEquals("mode", FirstRunGate.previousStep(flow, "welcome"))
        assertNull(FirstRunGate.previousStep(flow, "mode"))   // first step: back to the welcome screen, not out of the app
    }

    @Test fun reopenedWelcomeOpensOnSignInWhenItShould() {
        assertEquals("signin", FirstRunGate.welcomeTab(signInAsked = true, accountOnPhone = false))
        assertEquals("signin", FirstRunGate.welcomeTab(signInAsked = false, accountOnPhone = true))   // can't create a second one here
        assertEquals("create", FirstRunGate.welcomeTab(signInAsked = false, accountOnPhone = false))
    }
}
