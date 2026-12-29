package com.holysteps.app.localonly

import com.holysteps.app.billing.PlayPlans
import com.holysteps.app.billing.pendingRestoreSku
import com.holysteps.app.data.EntStore
import com.holysteps.app.data.LocalAccount
import com.holysteps.app.data.Plan
import org.junit.Assert.*
import org.junit.Test

class PlayRestoreFlowTest {
    private val now = 1_800_000_000_000L
    private val end = now + 86_400_000
    private val faith = EntStore.PlayOwned("plan_faith", "single", true)
    private val complete = EntStore.PlayOwned("plan_complete", "all", false)
    private val plans = { id: String -> PlayPlans.PRODUCTS[id].orEmpty() }

    @Test fun pendingRestoreReportsPendingInsteadOfNothingFound() {
        assertEquals("plan_complete", pendingRestoreSku(listOf("plan_complete"), listOf("shield"), emptySet()))
        assertNull(pendingRestoreSku(listOf("plan_complete"), listOf("plan_faith"), emptySet()))
        assertNull(pendingRestoreSku(listOf("unrelated"), emptyList(), emptySet()))
        assertNull(pendingRestoreSku(emptyList(), emptyList(), emptySet()))
    }

    @Test fun newPhoneWithFaithOrCompleteRebuildsOnlyPaidPlans() {
        for (receipt in listOf(faith, complete)) {
            val bought = EntStore.playEnds(listOf(receipt), mapOf(receipt.token to EntStore.Answer(true, end)),
                emptyMap(), emptyMap(), now, plans)
            val restored = LocalAccount.Snapshot.fromJson(LocalAccount.Snapshot(play = bought.ends).toJson())
            val expected = if (receipt == faith) setOf(Plan.FAITH) else Plan.ALL
            assertEquals(expected, Plan.entries.filter { restored.end(it) == end }.toSet())
        }
    }

    @Test fun overlappingReceiptsAreIndependentOfOrder() {
        for (receipts in listOf(listOf(faith, complete), listOf(complete, faith))) {
            val answers = receipts.associate { it.token to EntStore.Answer(true, end) }
            val state = EntStore.playEnds(receipts, answers, emptyMap(), emptyMap(), now, plans)
            val renews = EntStore.activeRenewals(receipts, answers, state, now, plans)
            assertEquals(Plan.ALL.associate { it.key to (it == Plan.FAITH) }, renews)
        }
    }

    @Test fun refundNeverRemovesAnIndependentLifetimeGrant() {
        val grant = Plan.ALL.associate { it.key to 9007199254740991L }
        val previous = LocalAccount.Snapshot(play = Plan.ALL.associate { it.key to end }, account = grant)
        val denied = EntStore.playEnds(listOf(complete), mapOf("all" to EntStore.Answer(false, 0)),
            mapOf("all" to end), emptyMap(), now, plans)
        val restored = previous.copy(play = denied.ends).after(previous)
        assertTrue(denied.ends.values.none { it > now })
        assertTrue(restored.cleared.isEmpty())
        assertEquals(grant, Plan.ALL.associate { it.key to restored.end(it) })
    }

    @Test fun cancellationAndRefundCannotLeaveFalseRenewalPromises() {
        val receipts = listOf(complete, faith)
        val answers = mapOf("single" to EntStore.Answer(true, end, renewing = false),
            "all" to EntStore.Answer(false, 0, renewing = true))
        val state = EntStore.playEnds(receipts, answers, emptyMap(), emptyMap(), now, plans)
        assertEquals(end, state.ends["faith"])
        assertEquals(mapOf("faith" to false), EntStore.activeRenewals(receipts, answers, state, now, plans))
    }

    @Test fun chooseTwoRetainsItsOwnRenewalFlagAndOnlyItsSelectedAreas() {
        val pair = listOf(EntStore.PlayOwned(PlayPlans.PAIR, "pair", false))
        val answers = mapOf("pair" to EntStore.Answer(true, end))
        val selected = { _: String -> setOf(Plan.FITNESS, Plan.WELLNESS) }
        val st = EntStore.playEnds(pair, answers, emptyMap(), emptyMap(), now, selected)
        assertEquals(mapOf("fitness" to false, "wellness" to false), EntStore.activeRenewals(pair, answers, st, now, selected))
    }
}
