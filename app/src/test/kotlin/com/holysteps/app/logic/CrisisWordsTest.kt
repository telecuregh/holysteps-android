package com.holysteps.app.logic

import com.holysteps.app.data.CrisisLine
import com.holysteps.app.data.CrisisWords
import com.holysteps.app.data.CycleGoal
import com.holysteps.app.data.NewParentCare
import com.holysteps.app.data.circlePostNeedsFlag
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The one shared crisis list (chat, journal, Testimony Wall posts and comments, Cycle Circles) and the safety plan. */
class CrisisWordsTest {
    private val crisis = listOf(
        // direct
        "I just want to die", "I don’t want to live", "I want to end it all", "I want to take my own life", "Pensé en suicidarme",
        "I am self-harming again", "ME QUIERO MORIR", "thinking about how to unalive myself",
        // indirect
        "I can't go on", "i cant go on anymore", "Honestly I can't go on like this, Lord", "there's no point in going on",
        "i wanna kms", "kms", "everyone would be better off without me", "Everyone would be better off.", "tired of being alive",
        "I wish I would never wake up", "I hope I don't wake up", "I just want to disappear forever",
        // harming a baby
        "I'm scared I'll hurt my baby", "I keep having thoughts of hurting the baby", "urge to shake the baby",
        // Spanish
        "Quiero hacerle daño a mi bebé", "ya no puedo más", "Ya no puedo seguir.", "No quiero seguir viviendo",
        "estarían mejor sin mí", "No tengo razón para vivir",
        // wishing to die without "want to die"
        "I want to give up and die", "I'm giving up and dying inside", "I wish I could just die", "I'm ready to die",
        "Lord, let me die", "I should just die", "I deserve to die", "I’d rather be dead", "id rather die",
        "Quiero rendirme y morir", "Solo quiero morir", "Merezco morir", "Prefiero estar muerta",
    )

    private val everyday = listOf(
        "I walked 5 kms today", "ran 10.5 kms", "we did ten kms on the trail", "I can't go on the trip Saturday",
        "I can't go on vacation this year", "Will running hurt my baby?", "Is the gym going to hurt my baby?", "Can coffee hurt the baby?",
        "They would be better off with a new car", "I never wake up on time", "I hope I wake up early",
        "I wish my acne would disappear forever", "Thank God for a great week", "Prayers for my mom's surgery",
        "No tengo por qué vivir con miedo", "Estoy mejor sin mis deudas", "No puedo más de la emoción por la boda",
        "no quiero despertar temprano mañana", "I walked 5 miles today",
        "I'm dying to see the new movie", "My phone is about to die", "I will never give up on God", "",
    )

    @Test fun crisisPhrasesMatch() {
        crisis.forEach { assertTrue("should match: $it", CrisisWords.matches(it)) }
    }

    @Test fun everydayWordsDoNotMatch() {
        everyday.forEach { assertFalse("should not match: $it", CrisisWords.matches(it)) }
    }

    @Test fun communityPostsUseTheSameList() {
        (crisis + everyday).forEach { assertEquals(it, CrisisWords.matches(it), circlePostNeedsFlag(it)) }
    }

    @Test fun listIsWrittenNormalized() {
        // matches() strips accents and lowercases the text first, so every entry must be lowercase with no accents.
        CrisisWords.WORDS.forEach { assertEquals("not normalized: $it", it, CrisisWords.normalize(it)) }
    }

    @Test fun helplineIsADirectoryNotANumber() {
        assertTrue(CrisisLine.DIRECTORY.startsWith("https://"))
        assertFalse(Regex("""\d{3}""").containsMatchIn(CrisisWords.FIND_HELPLINE + CrisisWords.FIND_HELPLINE_NOTE + CrisisWords.COMMUNITY_HELD))
    }

    @Test fun safetyPlanIsGeneralUnlessNewParent() {
        assertFalse(NewParentCare.safetyPlanIsForNewParent(CycleGoal.WELLNESS, hasPostpartumChecks = false, hasNewParentMoods = false))
        assertFalse(NewParentCare.safetyPlanIsForNewParent(CycleGoal.PREGNANT, hasPostpartumChecks = false, hasNewParentMoods = false))
        assertTrue(NewParentCare.safetyPlanIsForNewParent(CycleGoal.POSTPARTUM, hasPostpartumChecks = false, hasNewParentMoods = false))
        assertTrue(NewParentCare.safetyPlanIsForNewParent(CycleGoal.WELLNESS, hasPostpartumChecks = true, hasNewParentMoods = false))
        assertTrue(NewParentCare.safetyPlanIsForNewParent(CycleGoal.WELLNESS, hasPostpartumChecks = false, hasNewParentMoods = true))

        val general = NewParentCare.safetySections(false)
        val parent = NewParentCare.safetySections(true)
        assertEquals(general.map { it.first }, parent.map { it.first })   // same keys: a saved plan carries over
        assertFalse(general.joinToString { it.second }.contains("midwife"))
        assertTrue(parent.joinToString { it.second }.contains("midwife"))
        assertFalse(NewParentCare.safetyWarning(false).contains("baby"))
        assertTrue(NewParentCare.safetyWarning(true).contains("baby"))
        assertTrue(NewParentCare.safetyWarning(false).contains("local emergency number"))
    }
}
