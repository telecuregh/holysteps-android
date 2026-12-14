package com.holysteps.app.wear

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The watch's Breathe and Workout screens: neutral below Full, faith only at Full, Spanish for every line. */
class WearExtrasTest {
    private val faithWords = Regex(
        "\\b(god|lord|jesus|christ|holy|pray|prayer|praying|psalm|scripture|bible|amen|spirit|gospel|church|worship|" +
            "bless|blessed|verse|faith|heaven|dios|señor|jesús|oración|orar|salmos|amén|iglesia|biblia|fe)\\b|🙏|✝|⛪|📖|🕊",
        RegexOption.IGNORE_CASE
    )

    @Test fun neutralScreensHaveNoFaithWords() {
        val lines = WearExtras.neutralLines().flatMap { listOf(it.en, it.es) } +
            listOf("en", "es").flatMap { l -> listOf(WearExtras.finished(false, l), WearExtras.heartRate(70, 62, l), WearExtras.round(1, 8, l)) }
        for (t in lines) assertFalse("faith wording on the neutral watch: $t", faithWords.containsMatchIn(t))
    }

    @Test fun faithLinesOnlyAtFull() {
        assertTrue(WearExtras.finished(true, "en").contains("Amen"))
        assertTrue(WearExtras.breathsCue(true).en.contains("God"))
        assertFalse(faithWords.containsMatchIn(WearExtras.breathsCue(false).en))
    }

    @Test fun everyLineHasSpanish() {
        for (line in WearExtras.neutralLines() + WearExtras.breathsCue(true)) {
            assertTrue("blank: $line", line.en.isNotBlank() && line.es.isNotBlank())
            if (line.en.length > 12) assertNotEquals("not translated: ${line.en}", line.en, line.es)
        }
    }
}
