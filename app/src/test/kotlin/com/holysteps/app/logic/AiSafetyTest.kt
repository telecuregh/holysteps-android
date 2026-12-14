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
    private val rhythm = "Luteal phase, cycle day 23 (perimenopause — cycles may be irregular)"
    private val journal = "JOURNAL-SECRET I felt anxious at work"
    private val prayer = "PRAYER-SECRET for my sister"
    private val stressor = "STRESSOR-SECRET money"

    private fun daily(on: Boolean, faith: Boolean) = AiHealthContext.dailySignals(AiHealthContext.Daily(
        healthOn = on, faith = faith, rhythm = rhythm, steps = 4200, stepGoal = 8000, streak = 3,
        spiritual = 60, physical = 40, rhythmScore = 70, openPrayers = listOf(prayer), journalToday = journal,
    ))

    private fun coach(on: Boolean) = AiHealthContext.coachSignals(AiHealthContext.Coach(
        healthOn = on, faith = false, deep = true, rhythm = rhythm, rhythmTip = "Steady movement", steps = 4200, stepGoal = 8000,
        physical = 40, rhythmScore = 70, overall = 55, scoreLabel = "Steady", planLine = "Steady zone",
        checkIn = "mood 2, energy 3", sleep = "SLEEP-SECRET poor", stressors = listOf(stressor), journal = journal,
    ))

    private val secrets = listOf("Luteal", "cycle day", "perimenopause", "JOURNAL-SECRET", "PRAYER-SECRET", "STRESSOR-SECRET", "SLEEP-SECRET", "mood 2", "body-rhythm", "rhythm:")

    @Test fun dailyPromptHasNoHealthContextWhenOff() {
        for (faith in listOf(true, false)) {
            val p = daily(false, faith)
            secrets.forEach { assertFalse("'$it' leaked (faith=$faith): $p", p.message.contains(it)) }
            assertEquals(null, p.health)
            assertTrue(p.message.contains("4200"))
        }
    }

    @Test fun dailyHealthOnlyInHealthFieldWhenOn() {
        val p = daily(true, true)
        secrets.forEach { assertFalse("'$it' in the message: ${p.message}", p.message.contains(it)) }
        listOf("Luteal", "cycle day 23", "perimenopause", "JOURNAL-SECRET", "PRAYER-SECRET").forEach { assertTrue("missing '$it'", p.health!!.contains(it)) }
        assertTrue(p.health!!.length <= 1500)
    }

    @Test fun coachPromptBothWays() {
        val off = coach(false)
        secrets.forEach { assertFalse("'$it' leaked: $off", off.message.contains(it)) }
        assertEquals(null, off.health)
        val on = coach(true)
        secrets.forEach { assertFalse("'$it' in the message", on.message.contains(it)) }
        listOf("Luteal", "mood 2", "SLEEP-SECRET", "STRESSOR-SECRET", "JOURNAL-SECRET").forEach { assertTrue("missing '$it'", on.health!!.contains(it)) }
        assertFalse(AiHealthContext.coachDepthRule(false, true).contains("stressors"))
        val j = AiHealthContext.journalPrompt(journal)
        assertFalse(j.message.contains("JOURNAL-SECRET")); assertTrue(j.health!!.contains("JOURNAL-SECRET"))
    }

    @Test fun chatContextAndLifeStageBothWays() {
        assertEquals(null, AiHealthContext.healthText(false, listOf("x")))
        assertTrue(AiHealthContext.contextHealthLines(false, rhythm, listOf("p"), "low sleep", "poor", listOf(stressor), "Ring: HRV 40").isEmpty())
        val on = AiHealthContext.contextHealthLines(true, rhythm, listOf("p"), "low sleep", "poor", listOf(stressor), "Ring: HRV 40").joinToString("\n")
        listOf("Luteal", "STRESSOR-SECRET", "Ring: HRV 40", "poor").forEach { assertTrue(on.contains(it)) }
        for (ls in LifeStage.values()) assertEquals("", AiHealthContext.lifeStageClause(ls, false))
        assertTrue(AiHealthContext.lifeStageClause(LifeStage.PERIMENOPAUSE, true).contains("perimenopause"))
    }

    @Test fun journalGoesToAiOnlyWithBothSwitches() {
        assertFalse(AiHealthContext.journalMayUseAi(aiOn = true, healthOn = false))
        assertFalse(AiHealthContext.journalMayUseAi(aiOn = false, healthOn = true))
        assertTrue(AiHealthContext.journalMayUseAi(aiOn = true, healthOn = true))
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
