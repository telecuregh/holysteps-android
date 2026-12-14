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
        assertEquals(Outcome.DELETED, AccountDeletion.outcome(200, "deleted", filed = true))
        assertEquals(Outcome.FINISHING, AccountDeletion.outcome(202, "finishing", filed = true))
        assertEquals(Outcome.RECORDED, AccountDeletion.outcome(202, "recorded", filed = true))
        assertEquals(Outcome.FINISHING, AccountDeletion.outcome(200, null, filed = true))
    }

    @Test fun olderServerOrNoAnswerFallsBackToTheFiledRequest() {
        assertEquals(Outcome.RECORDED, AccountDeletion.outcome(404, null, filed = true))
        assertEquals(Outcome.RECORDED, AccountDeletion.outcome(503, null, filed = true))
        assertEquals(Outcome.RECORDED, AccountDeletion.outcome(null, null, filed = true))
        assertEquals(Outcome.FAILED, AccountDeletion.outcome(null, null, filed = false))
        assertEquals(Outcome.FAILED, AccountDeletion.outcome(401, null, filed = false))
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
