package com.holysteps.app

import com.holysteps.app.data.AgeGate
import com.holysteps.app.data.FirstRunMigration as M
import com.holysteps.app.data.FirstRunMigration.Install
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirstRunMigrationTest {
    private val none = M.Signals(false, false, false, false, false, false)

    @Test fun freshInstallIsNewAndSeesEverything() {
        val i = M.decide(null, none)
        assertEquals(Install.NEW, i)
        assertTrue(M.showLanguageScreen(i, hasExplicitChoice = false))
        assertTrue(M.blockingAgeGate(i, hasBand = false))
        assertFalse(M.pinCurrentLanguage(i, false))
        assertFalse(M.ageCardDue(i, false, false))
    }

    @Test fun anyEarlierPersonActionMeansExisting() {
        listOf(none.copy(onboardingDone = true), none.copy(termsAccepted = true), none.copy(welcomePassed = true),
            none.copy(accountOnPhone = true), none.copy(ageAnswered = true), none.copy(backupStepDone = true))
            .forEach { assertEquals(Install.EXISTING, M.decide(null, it)) }
    }

    @Test fun existingInstallNeverSeesLanguageOrBlockingAgeGate() {
        val i = Install.EXISTING
        assertFalse(M.showLanguageScreen(i, hasExplicitChoice = false))
        assertTrue(M.pinCurrentLanguage(i, hasExplicitChoice = false))
        assertFalse(M.pinCurrentLanguage(i, hasExplicitChoice = true))   // already chosen: left alone
        assertFalse(M.blockingAgeGate(i, hasBand = false))
        assertTrue(M.trySilentSignal(i, hasBand = false))
        assertFalse(M.trySilentSignal(i, hasBand = true))
    }

    @Test fun verdictIsKeptEvenWhenSignalsChange() {
        // A new install that later does things stays new; an existing one stays existing.
        assertEquals(Install.NEW, M.decide(Install.NEW, none.copy(onboardingDone = true)))
        assertEquals(Install.EXISTING, M.decide(Install.EXISTING, none))
    }

    @Test fun ageIsAskedOnceNonBlockingForExistingInstallsOnly() {
        assertTrue(M.ageCardDue(Install.EXISTING, hasBand = false, dismissed = false))
        assertFalse(M.ageCardDue(Install.EXISTING, hasBand = false, dismissed = true))
        assertFalse(M.ageCardDue(Install.EXISTING, hasBand = true, dismissed = false))
        assertFalse(M.ageCardDue(Install.NEW, hasBand = false, dismissed = false))   // new installs use the gate instead
    }

    @Test fun playSignalActsSilentlyAndMinorsAreProtected() {
        assertEquals(M.Silent.SET_TEEN, M.silentAction(AgeGate.Outcome.TEEN))
        assertEquals(M.Silent.SET_ADULT, M.silentAction(AgeGate.Outcome.ADULT))
        assertEquals(M.Silent.BLOCK_UNDER_13, M.silentAction(AgeGate.Outcome.UNDER_13))
        assertEquals(M.Silent.NOTHING, M.silentAction(null))
    }
}
