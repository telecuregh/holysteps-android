package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Review M1 (Dec 15): wellness wording, with the safety help for self-harm answers kept exactly. */
class WellnessWordingTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()
    private fun shown(path: String): String = Regex("\"([^\"\\\\]|\\\\.)*\"").findAll(src(path)).joinToString("\n") { it.value }

    @Test fun checkInsNameNoInstrumentAndNoDiagnosis() {
        val files = listOf("ui/screens/EpdsCard.kt", "ui/screens/PostpartumScreen.kt", "ui/screens/MindScreens.kt", "ui/screens/MenCareScreens.kt",
            "data/NewParentCare.kt", "data/DoctorSummary.kt", "data/Postpartum.kt", "data/Epds.kt", "data/Screenings.kt")
        for (f in files) {
            // The EPDS credit line stays (the scale's required attribution, shown as a source, not a label).
            val text = shown(f).lineSequence().filterNot { it.contains("Edinburgh Postnatal Depression Scale (EPDS). Source") }.joinToString("\n")
            for (bad in listOf("PHQ-9", "PHQ-2", "GAD-2", "GAD-7", "AUDIT-C", "(EPDS)", "Start EPDS", "Edinburgh check-in",
                "Possible depression", "Likely depression", "Few signs of depression", "Moderate signs", "Severe signs",
                "This is a screening", "I think I have postpartum depression", "suggests depression"))
                assertFalse("$f shows '$bad'", text.contains(bad))
        }
        assertTrue(WellnessCheckIn.NOTE.startsWith("A wellness check-in, not a screening or diagnosis."))
        assertEquals("Mostly okay", WellnessCheckIn.moodLabel(3)); assertEquals("A very heavy stretch", WellnessCheckIn.moodLabel(22))
        assertEquals("Mostly calm", WellnessCheckIn.worryLabel(2)); assertEquals("Worry most days", WellnessCheckIn.worryLabel(18))
    }

    @Test fun theSelfHarmSafetyHelpIsUnchanged() {
        // Postpartum item 9 above "Not at all": the crisis result, whatever the total, with its exact words.
        val c = Postpartum.Check("2026-12-01", Postpartum.Role.MOM, List(8) { 0 } + 1, listOf(0, 0))
        val r = Postpartum.result(c)
        assertEquals(Postpartum.Urgency.CRISIS, r.urgency)
        assertEquals("Please reach out right now", r.headline)
        assertTrue(r.advice.any { it.contains("call your local emergency number now, or reach out to a crisis line where you live") })
        assertFalse(Regex("""\d{3}""").containsMatchIn(r.advice.joinToString(" ")))
        assertTrue(src("ui/screens/PostpartumScreen.kt").contains("if (lastCheck?.selfHarm == true)"))
        assertTrue(src("ui/screens/PostpartumScreen.kt").contains("PillAction(\"Find a helpline\", Rose) { context.openUrl(CrisisLine.DIRECTORY) }"))
        // EPDS item 10 and the men's mood item 9 still show the crisis card.
        assertTrue(Epds.selfHarm(listOf(0, 0, 3, 0, 3, 3, 3, 3, 3, 2)))
        assertTrue(src("ui/screens/EpdsCard.kt").contains("if (c.selfHarm) {"))
        assertTrue(src("ui/screens/MenCareScreens.kt").contains("if (i == 8 && (answers[8] ?: 0) > 0) CrisisBox()"))
        assertTrue(CrisisLine.DIRECTORY.contains("findahelpline.com"))
    }

    @Test fun temperatureIsALogWithTheBabySafetyPointer() {
        assertFalse(shown("ui/screens/PostpartumScreen.kt").contains("Fever check"))
        assertFalse(shown("ui/screens/TemperatureScreen.kt").contains("Fever check"))
        assertTrue(TempLog.BABY_SAFETY.contains("under 3 months") && TempLog.BABY_SAFETY.contains("100.4°F (38°C)") && TempLog.BABY_SAFETY.contains("call your doctor now"))
        assertTrue(src("ui/screens/TemperatureScreen.kt").contains("Text(TempLog.BABY_SAFETY"))
    }

    @Test fun bloodPressureUsesReferenceRangesNotStages() {
        assertEquals("Under 120/80 range", BloodPressure.range(115, 75))
        assertEquals("130–139 / 80–89 range", BloodPressure.range(134, 84))
        assertEquals("140/90 or higher range", BloodPressure.range(150, 85))
        for (f in listOf("ui/screens/BloodPressureScreen.kt", "data/DoctorSummary.kt")) assertFalse(f, src(f).contains("BloodPressure.category("))
        assertFalse(shown("data/BloodPressure.kt").contains("stage 1 high") || shown("data/BloodPressure.kt").contains("stage 2 high"))
        assertFalse(shown("data/BodyBasics.kt").contains("(stage"))
        assertTrue(shown("ui/screens/BloodPressureScreen.kt").contains("reference ranges from the AHA, for conversations with your doctor"))
        // Very high readings still say what to do at once (a safety pointer).
        assertEquals(Numbers.Band.URGENT, Numbers.judge(BodyBasics.NumberKind.BP, 190.0, 100.0)!!.band)
    }

    @Test fun cameraPulseSaysItIsNotAMedicalDevice() {
        assertTrue(CalmSignal.ACCURACY_NOTE.startsWith("Not a medical device; for general wellness only."))
        assertTrue(src("ui/screens/CalmCheckScreen.kt").contains("CalmSignal.ACCURACY_NOTE"))
        assertTrue(src("ui/screens/DailyTruthScreen.kt").contains("CalmSignal.ACCURACY_NOTE"))
    }
}
