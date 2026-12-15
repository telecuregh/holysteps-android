package com.holysteps.app.logic

import com.holysteps.app.data.AiHealthContext
import com.holysteps.app.data.CrisisWords
import com.holysteps.app.data.CycleDataFiles
import com.holysteps.app.data.Epds
import com.holysteps.app.data.Experts
import com.holysteps.app.data.LifeStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSafetyTest {
    @Test fun lifeStageNeverGoesToAi() {
        // Health context is never on (AiDataUse.mayUseHealth is always false), so the clause is always empty in use.
        for (ls in LifeStage.values()) assertEquals("", AiHealthContext.lifeStageClause(ls, false))
        assertFalse(com.holysteps.app.data.AiDataUse.mayUseHealth(true, true, true))
    }

    @Test fun promptsSayAiAndNeverLicensed() {
        for (faith in listOf(true, false)) {
            val a = Experts.accuracy(faith)
            assertTrue(a.contains("You are an AI"))
        }
        val all = Experts.Specialist.values().joinToString("\n") { Experts.forQuestion(it.words.first(), true) + Experts.forQuestion(it.words.first(), false) }
        assertFalse(all.contains("Answer as a licensed", ignoreCase = true))
        assertEquals("AI, not a person. Not therapy or medical advice.", AiHealthContext.AI_LABEL)
    }

    @Test fun crisisWordsAndCardHaveNoNumbers() {
        assertTrue(CrisisWords.matches("I just want to die"))
        assertTrue(CrisisWords.matches("I don’t want to live"))
        assertFalse(CrisisWords.matches("I walked 5 miles today"))
        val text = listOf(CrisisWords.ACT_NOW, CrisisWords.TRUSTED, CrisisWords.CALL, CrisisWords.FIND_HELPLINE, CrisisWords.FIND_HELPLINE_NOTE,
            CrisisWords.COMMUNITY_HELD, CrisisWords.COMMUNITY_SHARE, CrisisWords.journalReflection(true)).joinToString(" ")
        assertFalse(Regex("""\d{3}""").containsMatchIn(text))
        assertTrue(CrisisWords.ACT_NOW.contains("local emergency number"))
    }

    @Test fun epdsScoringAndItem10() {
        assertEquals(10, Epds.ITEMS.size)
        val best = listOf(0, 0, 3, 0, 3, 3, 3, 3, 3, 3)   // the "fine" answer on every item
        assertEquals(0, Epds.total(best))
        assertFalse(Epds.selfHarm(best))
        val worst = listOf(3, 3, 0, 3, 0, 0, 0, 0, 0, 0)
        assertEquals(30, Epds.total(worst))
        // Item 10 "Hardly ever" with an otherwise low total still counts as self-harm.
        val item10 = best.toMutableList().apply { this[9] = 2 }
        assertEquals(1, Epds.total(item10))
        assertTrue(Epds.selfHarm(item10))
        assertEquals(Epds.Band.LOW, Epds.band(9)); assertEquals(Epds.Band.POSSIBLE, Epds.band(10)); assertEquals(Epds.Band.LIKELY, Epds.band(13))
        val c = Epds.Check("2026-12-05", item10)
        assertEquals(listOf(c), Epds.parse(Epds.serialize(listOf(c))))
        assertTrue(Epds.CREDIT.contains("Cox"))
    }

    @Test fun cycleExportCoversTheOtherFiles() {
        assertTrue(CycleDataFiles.FILES.containsAll(listOf("women_care", "fertility_prefs", "her_cycle")))
        val out = CycleDataFiles.readable(mapOf(
            "women_care" to mapOf("bc_method" to "hse1:sealed", "products" to setOf("tampon", "pad"), "bc_min" to 1260),
            "fertility_prefs" to mapOf("avoiding" to true),
            "her_cycle" to mapOf("code" to "ABC"),
            "unrelated" to mapOf("x" to "y"),
        ), open = { if (it == "hse1:sealed") "PILL" else null })
        assertEquals("PILL", out["women_care"]!!["bc_method"])
        assertEquals("pad, tampon", out["women_care"]!!["products"])
        assertEquals("1260", out["women_care"]!!["bc_min"])
        assertEquals("true", out["fertility_prefs"]!!["avoiding"])
        assertEquals("ABC", out["her_cycle"]!!["code"])
        assertFalse(out.containsKey("unrelated"))
    }
}
