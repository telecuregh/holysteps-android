package com.holysteps.app.qa

import com.holysteps.app.data.BodyEnergy
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** QA Dec 10: every "Back" button (and TalkBack's "Back" label) read "Espalda", the body part, in Spanish. */
class SpanishBackButtonTest {
    @After fun reset() = I18n.useForTest(null, "en")

    @Test fun backIsAtrasAndTheBodyPartHasItsOwnLine() {
        val es = File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")
        I18n.useForTest(es.readText(), "es")
        assertEquals("Atrás", I18n.tr("Back"))
        // The one place "Back" meant the body (Body & energy, arthritis) says so now, and reads as such in Spanish.
        val back = BodyEnergy.Condition.entries.flatMap { it.symptoms }.first { it.id == "back" }
        assertEquals("Back pain", back.label)
        assertEquals("Dolor de espalda", I18n.tr(back.label))
        assertTrue(BodyEnergy.Condition.entries.flatMap { it.symptoms }.none { it.label == "Back" })
    }
}
