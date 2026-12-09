package com.holysteps.app.logic

import com.holysteps.app.data.AccountRules
import com.holysteps.app.data.Vault
import org.junit.Assert.*
import org.junit.Test

class AccountRulesTest {
    private val fast = 1_000   // the real 600,000 rounds are checked once below

    @Test fun usernamesAreLowercaseAndPrivateByDesign() {
        assertEquals("grace.m", AccountRules.normalizeUsername("  Grace.M "))
        for (ok in listOf("grace", "john.doe", "a_b-c9", "abc")) assertNull(ok, AccountRules.usernameProblem(ok))
        for (bad in listOf("ab", "-abc", "abc.", "a b c", "x".repeat(25), "émile", "admin", "holysteps")) assertNotNull(bad, AccountRules.usernameProblem(bad))
        assertEquals("grace@id.holysteps.org", AccountRules.email("Grace"))
    }

    @Test fun passwordsFollowNistLengthRulesAndRefuseTheObviousOnes() {
        assertNull(AccountRules.passwordProblem("walking with God daily", "grace"))
        assertNotNull(AccountRules.passwordProblem("short", "grace"))
        assertNotNull(AccountRules.passwordProblem("aaaaaaaaaaaa", "grace"))
        assertNotNull(AccountRules.passwordProblem("password123", "grace"))
        assertNotNull(AccountRules.passwordProblem("JesusIsLord", "grace"))
        assertNotNull(AccountRules.passwordProblem("grace-is-amazing", "grace"))
        assertNotNull(AccountRules.passwordProblem("x".repeat(129) + "abc", "grace"))
        assertTrue(AccountRules.strength("walking with God daily 7") > AccountRules.strength("walkingdaily"))
    }

    @Test fun thePasswordBecomesTwoUnrelatedKeysAndNeverTheSignInPasswordItself() {
        val d = AccountRules.derive("grace", "walking with God daily", fast)
        val again = AccountRules.derive("GRACE", "walking with God daily", fast)
        assertEquals(d.signInPassword, again.signInPassword)
        assertArrayEquals(d.wrapKey, again.wrapKey)
        assertTrue(d.signInPassword.matches(Regex("^hs1\\.[A-Za-z0-9_-]{43}$")))   // what the server accepts
        assertFalse(d.signInPassword.contains("walking"))
        assertNotEquals(Vault.hex(d.wrapKey), d.signInPassword.removePrefix("hs1."))
        // Same password, another username: different keys (the username is the salt).
        assertNotEquals(d.signInPassword, AccountRules.derive("john", "walking with God daily", fast).signInPassword)
    }

    @Test fun theRecoveryCodeIsSealedSoOnlyThePasswordOpensIt() {
        val code = Vault.newRecoveryCode()
        val d = AccountRules.derive("grace", "walking with God daily", fast)
        val sealed = AccountRules.sealCode(d, "grace", code)
        assertEquals(code, AccountRules.openCode(d, "grace", sealed))
        assertNull(AccountRules.openCode(AccountRules.derive("grace", "wrong password here", fast), "grace", sealed))
        assertNull("bound to its username", AccountRules.openCode(d, "john", sealed))
        assertFalse(String(sealed, Charsets.ISO_8859_1).contains(code))
    }

    @Test fun theResetProofComesFromTheCodeButIsNotTheCodeOrTheBackupSecret() {
        val code = Vault.newRecoveryCode()
        val proof = AccountRules.resetProof(code)
        assertTrue(proof.matches(Regex("^[0-9a-f]{64}$")))
        assertEquals(proof, AccountRules.resetProof(code))
        assertNotEquals(proof, AccountRules.resetProof(Vault.newRecoveryCode()))
        assertNotEquals(proof, Vault.backupKeys(code).secret)
        assertNotEquals(AccountRules.codeFingerprint(code), proof)
    }

    @Test fun theRealWorkFactorIsUsedByDefault() {
        assertEquals(600_000, AccountRules.ITERATIONS)
        val d = AccountRules.derive("grace", "walking with God daily")
        assertNotEquals(AccountRules.derive("grace", "walking with God daily", fast).signInPassword, d.signInPassword)
    }
}
