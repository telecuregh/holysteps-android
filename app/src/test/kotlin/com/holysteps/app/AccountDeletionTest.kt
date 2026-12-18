package com.holysteps.app

import com.holysteps.app.data.AccountDeletion
import com.holysteps.app.data.AccountDeletion.Outcome
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * "Delete my account" is instant and permanent (owner decision, Dec 10 2026): what each server answer means, that the
 * phone signs out only once the request is on record, and that nothing promises a waiting period or an undo.
 */
class AccountDeletionTest {
    private fun src(path: String) = (File("src/main/kotlin/com/holysteps/app/$path").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$path")).readText()

    @Test fun serverAnswers() {
        assertEquals(Outcome.DELETED, AccountDeletion.outcome(200, "deleted"))
        assertEquals(Outcome.FINISHING, AccountDeletion.outcome(202, "finishing"))
        assertEquals(Outcome.RECORDED, AccountDeletion.outcome(202, "recorded"))
        assertEquals(Outcome.FINISHING, AccountDeletion.outcome(200, null))
    }

    /** The server files the request itself: without its 2xx nothing changed, so the phone keeps the account and its
     *  data (an earlier build erased the phone after a local stub said "filed"). */
    @Test fun noAnswerOrRefusalChangesNothing() {
        for (c in listOf(null, 401, 404, 410, 429, 503)) assertEquals("$c", Outcome.FAILED, AccountDeletion.outcome(c, null))
        val src = src("data/AccountDeletion.kt")
        assertFalse(src.contains("requestAccountDeletion"))
        assertFalse(src.contains("filed"))
    }

    /** Signed in with the account's own Firebase ID token; once the server took it, signed out and the account pass gone. */
    @Test fun usesTheFirebaseTokenThenSignsOutAndForgetsTheAccountPass() {
        val src = src("data/AccountDeletion.kt")
        assertTrue(src.contains("FirebaseGate.currentUser()?.getIdToken(false)"))
        assertTrue(src.contains("\"Authorization\", \"Bearer \$idToken\""))
        val forget = src.substringAfter("private suspend fun forgetAccount()")
        assertTrue(forget.contains("FirebaseGate.auth(ctx)?.signOut()"))
        assertTrue(forget.contains("AccountPass.forget(ctx)"))
        // Only after a 2xx.
        val req = src.substringAfter("fun request(uid: String)").substringBefore("private suspend fun forgetAccount()")
        assertTrue(req.indexOf("if (!signsOut(o))") in 0 until req.indexOf("forgetAccount()"))
    }

    /** Reachable: Profile › Your data, not behind Teen Mode or a Kids Profile check that would hide it from an account. */
    @Test fun reachableInProfile() {
        val profile = src("ui/screens/ProfileScreen.kt")
        val yourData = profile.substringAfter("SectionHeader(\"Your data\")").substringBefore("Spacer(Modifier.height(100.dp))")
        assertTrue(yourData.contains("\"Delete my account\""))
        assertTrue(yourData.contains("showDeleteDialog = true"))
    }

    @Test fun signsOutOnlyOnceTheRequestIsOnRecord() {
        assertTrue(AccountDeletion.signsOut(Outcome.DELETED))
        assertTrue(AccountDeletion.signsOut(Outcome.FINISHING))
        assertTrue(AccountDeletion.signsOut(Outcome.RECORDED))
        assertFalse(AccountDeletion.signsOut(Outcome.FAILED))
    }

    @Test fun asksForImmediateDeletionAndLinksToPlaySubscriptions() {
        assertTrue(JSONObject(AccountDeletion.requestBody()).getBoolean("immediate"))
        assertEquals("https://holysteps.org/holysteps/api/account/delete", AccountDeletion.URL_DELETE)
        assertEquals("https://play.google.com/store/account/subscriptions", AccountDeletion.PLAY_SUBSCRIPTIONS_URL)
    }

    @Test fun messagesAndDialogPromiseNoWaitAndHaveSpanish() {
        val es = JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())
        for (o in Outcome.values()) {
            val en = AccountDeletion.message(o)
            assertFalse(en, en.contains("30 days"))
            assertTrue("no Spanish for: $en", es.has(en))
        }
        val profile = src("ui/screens/ProfileScreen.kt")
        val dialog = profile.substringAfter("private fun DeleteAccountDialog(").substringBefore("private fun ChoiceDialog(")
        assertFalse(dialog.contains("30 days"))
        assertFalse(dialog.contains("Request deletion"))
        assertTrue(dialog.contains("can't be undone"))
        assertTrue(dialog.contains("Google Play subscription"))
        assertTrue(dialog.contains("onManageSubscriptions"))
        // After the request is on record: signed out and the phone's HolySteps data erased.
        assertTrue(profile.contains("Account.signOutAndErase(profileContext)"))
        assertFalse(src("data/AccountDeletion.kt").contains("within 30 days"))
    }
}
