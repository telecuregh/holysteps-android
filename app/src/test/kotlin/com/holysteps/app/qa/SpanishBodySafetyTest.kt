package com.holysteps.app.qa

import com.holysteps.app.data.DaySlot
import com.holysteps.app.data.SafetyLogic
import com.holysteps.app.data.ScriptureWidget
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10, Spanish in the Body, Safety and Account areas:
 *  - "Text my location to someone" (after an SOS) always wrote the text message in English.
 *  - The home-screen widget showed "Psalm 5:3" under a Spanish verse, and TalkBack read the widget in English.
 *  - Lines still in English: Men's "Today's focus", the Cycle tab's "N more tools", period-range confidence, the kick
 *    counter and contraction timer, the PHQ-9 history line, the recovery-email code message, the plan-claim retry line,
 *    "Finding your league…", and Health Connect's skipped-apps note.
 */
class SpanishBodySafetyTest {
    private fun es(): String = (File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText()

    @Before fun spanish() = I18n.useForTest(es(), "es")
    @After fun english() = I18n.useForTest(null, "en")

    @Test fun theSosTextMessageIsInSpanish() {
        assertEquals("SOS de Ama. Necesita ayuda. Ubicación: https://maps.google.com/?q=5.60000,-0.19000", SafetyLogic.smsBody("Ama", 5.6, -0.19))
        assertEquals("SOS. Necesito ayuda. No pude obtener mi ubicación.", SafetyLogic.smsBody("", null, null))
    }

    @Test fun theSosTextMessageIsUnchangedInEnglish() {
        I18n.useForTest(null, "en")
        assertEquals("SOS from Ama. They need help. Location: https://maps.google.com/?q=5.60000,-0.19000", SafetyLogic.smsBody("Ama", 5.6, -0.19))
        assertEquals("SOS. I need help. I couldn't get a location.", SafetyLogic.smsBody(" ", 0.0, 0.0))
    }

    @Test fun everyWidgetReferenceReadsInSpanish() {
        val src = (File("src/main/kotlin/com/holysteps/app/data/ScriptureWidget.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/data/ScriptureWidget.kt")).readText()
        val refs = Regex("""WidgetWord\("(?:[^"\\]|\\.)*", "((?:[^"\\]|\\.)*)"\)""").findAll(src).map { it.groupValues[1] }.toList()
        assertTrue(refs.size > 40)
        for (r in refs) assertNotEquals("no Spanish for $r", r, I18n.tr(r))
        assertTrue(src.contains("setTextViewText(com.holysteps.app.R.id.widget_ref, com.holysteps.app.i18n.tr(w.reference))"))
        val w = ScriptureWidget.MORNING_VERSES.first { it.reference == "Psalm 5:3" }
        val d = ScriptureWidget.widgetDescription(DaySlot.MORNING, true, w)
        assertTrue(d, d.startsWith("Mañana · Escritura: "))
        assertTrue(d, d.contains("Salmo 5:3") && !d.contains("Psalm") && d.endsWith("Abre HolySteps."))
    }

    /** TalkBack labels set through semantics skip the on-screen Text() translation: they go through tr() themselves. */
    @Test fun talkBackLabelsReadInSpanish() {
        fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()
        assertTrue(src("ui/screens/SafetyScreens.kt").contains("onClick(label = com.holysteps.app.i18n.tr(\"Start the SOS countdown\"))"))
        val map = src("ui/screens/WalkMap.kt")
        assertEquals(2, Regex("""contentDescription = com\.holysteps\.app\.i18n\.tr\(description\)""").findAll(map).count())
        assertTrue(!map.contains("contentDescription = description"))
        assertTrue(src("ui/screens/CycleScreen.kt").contains("contentDescription = com.holysteps.app.i18n.tr(\"\${season.chipLabel()} mode\")"))
        assertEquals("Iniciar la cuenta regresiva del SOS", I18n.tr("Start the SOS countdown"))
        assertEquals("Mapa que muestra dónde está Ama ahora", I18n.tr("Map showing where Ama is now"))
        for (m in listOf("Period", "Trying to conceive", "Pregnant", "Postpartum", "Perimenopause", "Menopause")) {
            assertTrue(m, I18n.tr("$m mode").startsWith("Modo "))
        }
    }

    @Test fun theLinesLeftInEnglishNowReadInSpanish() {
        val lines = listOf(
            "Today's focus", "12 more tools", "Low confidence", "High confidence", "Source: ACOG",
            "Lasting 01:05", "Mar 3 · 10 movements in 42 min", "Last full check-in (PHQ-9) Dec 1: Mild (7 of 27)",
            "If ama@example.com is your recovery email, we've sent it a 6-digit code. It expires in 15 minutes. Check your spam folder if you don't see it.",
            "Couldn't bring back your plan yet. Try again.",
            "Couldn't bring back your plan yet. Try again. HolySteps tries again after it restarts, or tap Try again in Backup & restore.",
            "Finding your league…\nCome back in a moment.",
            "Steps from Oura, Garmin aren't counted. HolySteps counts steps from the ring and watch apps it knows.",
        )
        for (l in lines) assertNotEquals("still English: $l", l, I18n.tr(l))
        assertEquals("Confianza baja", I18n.tr("Low confidence"))
        assertEquals("Buscando tu liga…\nVuelve en un momento.", I18n.tr("Finding your league…\nCome back in a moment."))
        assertEquals("Todavía no pudimos recuperar tu plan. Intenta de nuevo. HolySteps lo vuelve a intentar cuando se reinicia, o toca Intentar de nuevo en Copia de seguridad y restauración.",
            I18n.tr("Couldn't bring back your plan yet. Try again. HolySteps tries again after it restarts, or tap Try again in Backup & restore."))
        assertTrue(I18n.tr("If ama@example.com is your recovery email, we've sent it a 6-digit code. It expires in 15 minutes. Check your spam folder if you don't see it.").startsWith("Si ama@example.com es tu correo de recuperación"))
    }
}
