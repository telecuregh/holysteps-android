package com.holysteps.app

import com.holysteps.app.data.DailyTruth
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyTruthTest {
    @Test fun missingCheckInIsNamedNotGuessed() {
        val r = DailyTruth.build(DailyTruth.Input(steps = 3_200, hasTrustedSteps = true))
        assertEquals(DailyTruth.Tone.NEEDS_CONTEXT, r.tone)
        assertEquals(DailyTruth.Action.CHECK_IN, r.action)
        assertTrue(r.mind.contains("will not guess"))
    }

    @Test fun aHeavyCheckInGetsCalmBeforePressure() {
        val r = DailyTruth.build(DailyTruth.Input(mood = 2, energy = 3, peace = 1, faith = true))
        assertEquals(DailyTruth.Tone.HEAVY, r.tone)
        assertEquals(DailyTruth.Action.CALM, r.action)
        assertTrue(r.actionDetail.contains("God"))
    }

    @Test fun shortMeasuredSleepMakesTheDayGentler() {
        val r = DailyTruth.build(DailyTruth.Input(sleepMinutes = 315, mood = 4, energy = 4, peace = 4))
        assertEquals(DailyTruth.Tone.RECOVERY, r.tone)
        assertEquals(DailyTruth.Action.WALK, r.action)
        assertTrue(r.body.contains("5h 15m"))
    }

    @Test fun highEnergyAndMovementBecomeMomentumWithoutAHealthClaim() {
        val r = DailyTruth.build(DailyTruth.Input(
            steps = 5_000, stepGoal = 8_000, hasTrustedSteps = true,
            sleepMinutes = 450, mood = 4, energy = 5, peace = 4,
        ))
        assertEquals(DailyTruth.Tone.MOMENTUM, r.tone)
        assertEquals(DailyTruth.Action.WALK, r.action)
        assertFalse(r.body.contains("caused", ignoreCase = true))
    }

    @Test fun confidenceReflectsOnlySignalsActuallyPresent() {
        val empty = DailyTruth.build(DailyTruth.Input())
        val full = DailyTruth.build(DailyTruth.Input(
            steps = 1, hasTrustedSteps = true, sleepMinutes = 420,
            mood = 3, energy = 3, peace = 3, heartAvailable = true,
        ))
        assertEquals(0, empty.evidenceCount)
        assertEquals("Starting point", empty.confidence)
        assertEquals(4, full.evidenceCount)
        assertEquals("Strong picture", full.confidence)
    }

    @Test fun phoneAndWearableAreNeverDescribedAsAdded() {
        val r = DailyTruth.build(DailyTruth.Input(steps = 8_400, hasTrustedSteps = true))
        assertTrue(r.body.contains("not phone and wearable totals added together"))
    }

    @Test fun everyGeneratedSentenceTranslatesInEveryReleasedPack() {
        val cases = listOf(
            DailyTruth.Input(),
            DailyTruth.Input(mood = 1, energy = 2, peace = 1, faith = true, calmRmssd = 55),
            DailyTruth.Input(mood = 2, energy = 3, peace = 2, faith = false, calmRmssd = 30),
            DailyTruth.Input(sleepMinutes = 315, mood = 3, energy = 4, peace = 3, heartOffUsual = true, calmRmssd = 10),
            DailyTruth.Input(sleepMinutes = 450, mood = 4, energy = 5, peace = 4, steps = 5_000, hasTrustedSteps = true, heartBetterUsual = true, calmRmssd = 0),
            DailyTruth.Input(sleepRating = "great", mood = 5, energy = 3, peace = 5, practiceDone = false),
            DailyTruth.Input(sleepRating = "okay", mood = 3, energy = 3, peace = 3, faith = false, practiceDone = true),
            DailyTruth.Input(sleepRating = "poor", mood = 3, energy = 3, peace = 3, morningLight = true),
            DailyTruth.Input(mood = 3, energy = 3, peace = 3, faith = true, practiceDone = true, morningLight = true, steps = 8_000, hasTrustedSteps = true),
        )
        val english = cases.map(DailyTruth::build).flatMap { r ->
            listOf(r.headline, r.body, r.mind, r.spirit, r.actionTitle, r.actionDetail, r.confidence)
        } + listOf(DailyTruth.minutes(45), DailyTruth.minutes(120), DailyTruth.minutes(135))
        try {
            for (locale in listOf("de", "es-419", "es-ES", "it")) {
                I18n.useForTest(File("src/main/assets/i18n/$locale.json").readText(), locale)
                for (line in english) assertNotEquals(line, tr(line), "$locale left generated Daily Truth in English: $line")
            }
        } finally {
            I18n.useForTest(null, "en")
        }
    }
}
