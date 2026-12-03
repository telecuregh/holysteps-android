package com.holysteps.app

import com.holysteps.app.data.Recovery
import com.holysteps.app.data.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class RecoveryInputTest {
    @Test fun emailIsTrimmedLowercasedAndChecked() {
        assertEquals("name@example.com", Recovery.normalizeEmail("  Name@Example.COM "))
        assertNull(Recovery.emailProblem(" Name@Example.com "))
        assertNotNull(Recovery.emailProblem(""))
        assertNotNull(Recovery.emailProblem("name@example"))
        assertNotNull(Recovery.emailProblem("name example.com"))
    }

    @Test fun sixDigitCodeIgnoresSpacesAndDashes() {
        assertEquals("123456", Recovery.cleanSixDigit(" 123-456 "))
        assertEquals("123456", Recovery.cleanSixDigit("Your code is 123 456789"))
    }

    @Test fun recoveryCodeForgivesSpacesDashesAndCase() {
        val code = Vault.newRecoveryCode()
        assertEquals(code, Vault.normalizeRecoveryCode(Vault.grouped(code).lowercase()))
        assertEquals(code, Vault.normalizeRecoveryCode(" " + code.chunked(4).joinToString(" ") + " "))
    }
}
