package com.holysteps.app.logic

import com.holysteps.app.data.Choose2Picker
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.WebCheckout
import com.holysteps.app.data.WebStore
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Choose 2: any two of the four plans in one subscription ($6.00 a month, $39.99 a year). */
class Choose2Test {
    @Test fun pricesAndIds() {
        val m = WebStore.choose2(WebStore.Term.MONTH)
        val y = WebStore.choose2(WebStore.Term.YEAR)
        assertEquals("choose2_monthly", m.id); assertEquals("choose2_yearly", y.id)
        assertEquals(6.00, m.priceUsd, 0.001); assertEquals(39.99, y.priceUsd, 0.001)
        assertEquals("\$6.00", m.priceText); assertEquals("\$39.99", y.priceText)
        assertEquals("Choose 2", m.name); assertEquals(2, m.selectionCount); assertTrue(m.isChoice)
        assertEquals(listOf("choose2_monthly", "choose2_yearly"), WebStore.CHOOSE2.map { it.id })
        assertTrue(WebStore.ALL_ITEMS.any { it.id == "choose2_yearly" })
    }

    @Test fun completeCostsMoreThanChoose2() {
        assertTrue(WebStore.complete(WebStore.Term.MONTH).priceUsd > WebStore.choose2(WebStore.Term.MONTH).priceUsd)
        assertTrue(WebStore.complete(WebStore.Term.YEAR).priceUsd > WebStore.choose2(WebStore.Term.YEAR).priceUsd)
        // Choose 2 is cheaper than two singles, monthly and yearly.
        assertTrue(WebStore.choose2(WebStore.Term.MONTH).priceUsd < 2 * WebStore.planItem(Plan.FAITH, WebStore.Term.MONTH).priceUsd + 0.001)
        assertTrue(WebStore.choose2(WebStore.Term.YEAR).priceUsd <= WebStore.planItem(Plan.FAITH, WebStore.Term.YEAR).priceUsd + WebStore.planItem(Plan.FITNESS, WebStore.Term.YEAR).priceUsd)
    }

    @Test fun pickerNeedsExactlyTwo() {
        var p = emptyList<Plan>()
        assertFalse(Choose2Picker.ready(p))
        p = Choose2Picker.toggle(p, Plan.FAITH); assertFalse(Choose2Picker.ready(p))
        p = Choose2Picker.toggle(p, Plan.CYCLE); assertTrue(Choose2Picker.ready(p))
        // A third drops the one picked first; never more than two.
        p = Choose2Picker.toggle(p, Plan.WELLNESS)
        assertEquals(listOf(Plan.CYCLE, Plan.WELLNESS), p)
        // Tapping a picked plan un-picks it.
        p = Choose2Picker.toggle(p, Plan.CYCLE)
        assertEquals(listOf(Plan.WELLNESS), p); assertFalse(Choose2Picker.ready(p))
        assertFalse(Choose2Picker.ready(listOf(Plan.FAITH, Plan.FAITH)))
    }

    @Test fun checkoutBodyCarriesThePair() {
        val keys = Choose2Picker.keys(listOf(Plan.FITNESS, Plan.FAITH))
        assertEquals(listOf("faith", "fitness"), keys)
        val j = JSONObject(WebCheckout.linkBody("choose2_yearly", true, false, keys))
        assertEquals("choose2_yearly", j.getString("planId"))
        assertEquals(listOf("faith", "fitness"), (0 until j.getJSONArray("plans").length()).map { j.getJSONArray("plans").getString(it) })
        // Other plans send no plans list.
        assertFalse(JSONObject(WebCheckout.linkBody("complete_yearly", true, false)).has("plans"))
        assertTrue(WebCheckout.plainUrl("choose2_monthly", false, plans = keys).contains("&plans=faith,fitness"))
    }

    @Test fun twoPlansUnlockOtherTwoStayLocked() {
        val now = 1_000_000L
        val ends = PlanEnds(faith = now + 1000, fitness = now + 1000)
        assertEquals(setOf(Plan.FAITH, Plan.FITNESS), ends.active(now))
        assertFalse(Plan.CYCLE in ends.active(now)); assertFalse(Plan.WELLNESS in ends.active(now))
        val item = WebStore.choose2(WebStore.Term.YEAR).forPlans(listOf(Plan.CYCLE, Plan.WELLNESS))
        val note = WebStore.itemNote(WebStore.Account(), PlanEnds(), item, now)
        assertTrue(note is WebStore.ItemNote.RunsUntil)
        // An unpicked item grants nothing to run.
        assertTrue(WebStore.itemNote(WebStore.Account(), PlanEnds(), WebStore.choose2(WebStore.Term.YEAR), now) is WebStore.ItemNote.HasLifetime)
    }
}
