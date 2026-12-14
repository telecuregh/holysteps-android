package com.holysteps.app.qa

import com.holysteps.app.data.Backup
import com.holysteps.app.data.LinkPayload
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Owner decision Dec 10: a teen's cycle data never leaves the phone, not even over HolySteps Link to a computer. */
class TeenLinkCycleTest {
    private fun snapshot(): JSONObject {
        val main = JSONObject().put("period_starts", JSONArray().put("s").put("2026-12-01")).put("cycle_length", JSONArray().put("i").put(28))
            .put("step_history", JSONArray().put("s").put("{}")).put("journal", JSONArray().put("s").put("[]"))
        val shared = JSONObject().put("teen_local", JSONObject().put("starts", JSONArray().put("s").put("2026-12-01"))
            .put("sym_2026-12-01", JSONArray().put("s").put("cramps")).put("hormonal", JSONArray().put("b").put(true)).put("notYet", JSONArray().put("b").put(false)))
            .put("cycle_log", JSONObject()).put("symptom_scores", JSONObject()).put("women_care", JSONObject())
            .put("verse_review", JSONObject().put("x", 1)).put("pair_keys", JSONObject())
        return JSONObject().put("v", 1).put("main", main).put("shared", shared).put("cycleSealed", "box").put("cycleTag", "t").put("cycleLeftOut", true)
            .put("walks", JSONArray()).put("baby", JSONObject())
    }

    @Test fun teenPayloadHasNoCycleDataAtAll() {
        val out = LinkPayload.withoutTeenCycle(LinkPayload.forComputer(snapshot(), "pair_keys"))
        val main = out.getJSONObject("main"); val shared = out.getJSONObject("shared")
        Backup.CYCLE_MAIN_KEYS.forEach { assertFalse(it, main.has(it)) }
        (Backup.CYCLE_FILES + "teen_local").forEach { assertFalse(it, shared.has(it)) }
        assertFalse(out.has("cycleSealed") || out.has("cycleTag") || out.has("cycleLeftOut"))
        // Everything else still goes.
        assertTrue(main.has("step_history") && main.has("journal") && shared.has("verse_review") && out.has("baby"))
        assertEquals("teen_local", LinkPayload.TEEN_CYCLE_FILE)
    }

    @Test fun adultPayloadIsUnchangedAndLinkUsesTheTeenFilter() {
        val adult = LinkPayload.forComputer(snapshot(), "pair_keys")
        assertTrue(adult.getJSONObject("main").has("period_starts"))
        val src = (File("src/main/kotlin/com/holysteps/app/data/ComputerLink.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/data/ComputerLink.kt")).readText()
        assertTrue(src.contains("if (TeenMode.isTeen) LinkPayload.withoutTeenCycle(it) else it"))
    }
}
