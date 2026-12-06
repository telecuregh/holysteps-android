package com.holysteps.app.logic

import com.holysteps.app.data.Recovery
import com.holysteps.app.data.Vault
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The server's answer when a proven email already protects another backup (usually the person's own, before a reinstall). */
class RecoveryInUseTest {
    @Test fun carriesTheBackupsCodeToRestore() {
        val code = Vault.normalizeRecoveryCode(Vault.newRecoveryCode())!!
        val e = Recovery.emailInUse("""{"error":"x","code":"email_in_use","canMove":true,"recoveryCode":"$code"}""")!!
        assertTrue(e.canMove)
        assertEquals(code, e.recoveryCode)
        assertEquals(Recovery.EMAIL_IN_USE, e.message)
    }

    @Test fun olderServerSendsNoCode() {
        val e = Recovery.emailInUse("""{"error":"x","code":"email_in_use","canMove":true}""")!!
        assertNull(e.recoveryCode)
    }

    @Test fun otherAnswersAreNotInUse() {
        assertNull(Recovery.emailInUse("""{"error":"That code isn't right."}"""))
        assertNull(Recovery.emailInUse("not json"))
    }
}
