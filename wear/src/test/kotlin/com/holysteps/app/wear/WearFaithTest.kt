package com.holysteps.app.wear

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The watch follows the phone's Faith in Fitness: prayers, verses and prayer nudges only at Full; neutral moves
 * otherwise (and before the phone has said anything). Every line on the watch has Spanish.
 */
class WearFaithTest {
    private val faithWords = Regex(
        "\\b(god|lord|jesus|christ|holy|pray|prayer|prayers|praying|prayed|psalm|psalms|scripture|bible|amen|spirit|gospel|church|worship|" +
            "bless|blessed|verse|verses|faith|father|heaven|dios|señor|jesús|oración|oraciones|orar|salmos|amén|iglesia|biblia|fe)\\b|🙏|✝|⛪|📖|🕊",
        RegexOption.IGNORE_CASE
    )

    @Test fun onlyFullTurnsFaithOn() {
        assertTrue(WearFaith.isFaith("FULL"))
        assertFalse(WearFaith.isFaith("LIGHT"))
        assertFalse(WearFaith.isFaith("OFF"))
        assertFalse("neutral until the phone has said something", WearFaith.isFaith(null))
    }

    @Test fun neutralMomentsHaveNoFaithWordsInEitherLanguage() {
        val lines = Prayers.allLines(faith = false).flatMap { listOf(it.en, it.es) } +
            Prayers.SLOTS.flatMap { s -> listOf("en", "es").flatMap { l -> listOf(Prayers.name(s, false, l), Prayers.text(s, false, l)) } } +
            listOf("en", "es").flatMap { l ->
                listOf(Prayers.Words.progress(false, 2, l), Prayers.Words.allDone(false, l), Prayers.Words.button(false, l),
                    Prayers.Words.complicationDesc(false, "Morning", l), Prayers.Words.allDoneLong(false, l), Prayers.Words.mark(false),
                    Prayers.Words.today(1, l), Prayers.Words.allDoneShort(l), Prayers.lineOfDay(false, l))
            }
        for (t in lines) assertFalse("faith wording on the neutral watch: $t", faithWords.containsMatchIn(t))
    }

    @Test fun faithMomentsKeepThePrayers() {
        assertTrue(Prayers.text(Prayers.SLOTS[0], true, "en").contains("Amen"))
        assertTrue(Prayers.text(Prayers.SLOTS[0], true, "es").contains("Amén"))
        assertEquals("Amen", Prayers.Words.button(true, "en"))
        assertEquals("🙏", Prayers.Words.mark(true))
    }

    @Test fun everyLineHasSpanish() {
        for (faith in listOf(true, false)) for (line in Prayers.allLines(faith)) {
            assertTrue("blank: $line", line.en.isNotBlank() && line.es.isNotBlank())
            // Short words like "Fitness" may match; every full sentence must be translated.
            if (line.en.length > 12) assertNotEquals("not translated: ${line.en}", line.en, line.es)
        }
        assertEquals(Prayers.VERSES.size, Prayers.VERSES.count { it.es.isNotBlank() })
    }
}
