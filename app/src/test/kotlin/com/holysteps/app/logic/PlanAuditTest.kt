package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class PlanAuditTest {
    @Test fun basicSyncHasNoPrivateRecords() {
        val m = Vault.basics("Test", 5000, 4, "KJV", "WELLNESS")
        assertEquals("Test", m.getString("name"))
        assertEquals(4, m.getJSONObject("bible").getInt("day"))
        assertEquals("wellness", m.getJSONObject("ext").getJSONObject("profile").getString("mode"))
        assertFalse(m.has("cycle") || m.has("baby") || m.has("shared"))
        assertEquals(0, m.getJSONArray("journal").length())
        assertEquals(0, m.getJSONObject("steps").length())
    }
    private val start = 1700000000000L
    private val end = start + 7L * 86400000
    private val trial = PlanEnds(end, end, end, end)

    @Test fun trialAccessDoesNotHideOffers() {
        assertEquals(Plan.ALL, trial.active(start))
        assertTrue(trial.ownedForPricing(start, start).isEmpty())
        assertTrue(trial.ownedForPricing(start, end).isEmpty())
    }
    @Test fun paidDuringTrialKeepsOnlyPurchasedPlan() {
        assertEquals(setOf(Plan.FAITH), trial.copy(faith = end + 86400000).ownedForPricing(start, start))
        assertEquals(Plan.ALL, trial.ownedForPricing(0, start))
    }
    @Test fun explicitLossSurvivesRestartAndPreservesSeparatePlayPurchase() {
        val prior = LocalAccount.Snapshot(account = mapOf("faith" to end, "fitness" to end), play = mapOf("fitness" to end))
        val lost = prior.copy(account = emptyMap()).after(prior)
        val doc = LocalAccount.Snapshot.fromJson(lost.toJson()).toDoc()
        val active = doc.planEnds().preservingMissingFrom(prior.toDoc().planEnds()).active(start)
        assertEquals(setOf(Plan.FITNESS), active)
        assertTrue(prior.after(lost).cleared.isEmpty())
    }
    @Test fun malformedAnswersCannotRevokeAccess() {
        for (s in listOf("{}", """{"entitled":true}""", """{"plans":["unknown"]}"""))
            assertEquals(AccountPass.Outcome.Unreachable, AccountPass.parse(200,s))
        val p = AccountPass.parse(200, """{"plans":["faith"],"until":100,"pass":"P","exp":100,"ends":{"faith":0}}""")
        assertEquals(mapOf("faith" to end), AccountPass.nextEnds(mapOf("faith" to end), start, p, start))
    }
}
