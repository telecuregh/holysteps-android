package com.holysteps.app.qa

import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.screens.ConsentWords
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10: a teen (13–17) reaches the consent screen right after the age gate puts them in Teen Mode, and Android told
 * them "HolySteps is for adults 18 and older" and made "I agree" confirm they were at least 18. iOS shows the Teen Mode
 * wording (legal drafts §3.1); Android now shows the same words.
 */
class TeenConsentGateTest {
    @After fun english() = I18n.useForTest(null, "en")

    @Test fun aTeenIsNeverAskedToConfirmTheyAre18() {
        val teen = ConsentWords.bullets(teen = true) + ConsentWords.agreeLine(teen = true)
        for (line in teen) assertFalse(line, Regex("""\b18\b""").containsMatchIn(line))
        assertTrue(ConsentWords.agreeLine(true).contains("13 to 17") && ConsentWords.agreeLine(true).contains("Teen Mode"))
        assertTrue(ConsentWords.bullets(true).first().startsWith("Teen Mode has no community features"))
    }

    @Test fun adultsSeeTheSameWordsAsBefore() {
        assertEquals("By tapping “I agree” you confirm you are at least 18 years old and accept the Terms of Service and Privacy Policy.", ConsentWords.agreeLine(false))
        assertEquals("HolySteps is for adults 18 and older.", ConsentWords.bullets(false).first())
        assertEquals(3, ConsentWords.bullets(false).size)
    }

    @Test fun theTeenWordsAreInSpanish() {
        val es = (File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText()
        I18n.useForTest(es, "es")
        for (line in ConsentWords.bullets(true) + ConsentWords.agreeLine(true)) assertNotEquals("no Spanish: $line", line, I18n.tr(line))
        assertTrue(I18n.tr(ConsentWords.TEEN_AGREE).startsWith("Al tocar “Acepto”, confirmas que tienes entre 13 y 17 años"))
    }

    @Test fun theScreenUsesTheseWords() {
        val src = (File("src/main/kotlin/com/holysteps/app/ui/screens/ConsentGate.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/ui/screens/ConsentGate.kt")).readText()
        val screen = src.substring(src.indexOf("fun ConsentGate("))
        assertTrue(screen.contains("ConsentWords.bullets(teen)") && screen.contains("ConsentWords.agreeLine(teen)"))
        assertFalse(screen.contains("\"HolySteps is for adults 18 and older.\""))
    }
}
