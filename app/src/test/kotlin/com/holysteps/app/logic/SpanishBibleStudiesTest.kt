package com.holysteps.app.logic

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.BibleStudies
import com.holysteps.app.data.NarrationItem
import com.holysteps.app.data.narrationItems
import com.holysteps.app.data.narrationKey
import com.holysteps.app.data.spokenText
import com.holysteps.app.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The Spanish Bible studies (assets/bible_studies_es.json): the same 61 studies, same ids and order, read by Grace in
 * Spanish ("es_heart", pack "j_<id>" keyed by the Spanish words). In Spanish the list and the player use them; a study
 * with no Spanish version stays English.
 */
class SpanishBibleStudiesTest {
    private val english by lazy { BibleStudies.parse(File("src/main/assets/bible_studies.json").readText()) }
    private val spanish by lazy { BibleStudies.parse(File("src/main/assets/bible_studies_es.json").readText(), spanish = true) }

    @After fun reset() {
        I18n.useForTest(null, "en")
        BibleStudies.use(emptyList()); BibleStudies.useSpanish(emptyList())
    }

    @Test fun spanishFileHasEveryStudyWithTheSameIds() {
        assertEquals(61, spanish.size)
        assertEquals(english.map { it.journey.id }, spanish.map { it.journey.id })
        spanish.forEach { s ->
            val j = s.journey
            assertTrue(j.id, j.title.isNotBlank() && j.subtitle.isNotBlank() && s.group.isNotBlank())
            assertEquals(j.id, 15, s.minutes)
            assertEquals(j.id, VoicePacks.SPANISH_NARRATOR, j.narrator)
            assertNotEquals("${j.id} is not translated", english.first { it.journey.id == j.id }.journey.script, j.script)
            val says = narrationItems(j.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
            assertTrue(j.id, says.first().startsWith("El estudio bíblico de hoy"))
            assertEquals(j.id, "Este es el final del estudio bíblico de hoy.", says.last())
            // Keys are the SHA-1 of the spoken words: two different Spanish lines must never share one.
            val seen = HashMap<String, String>()
            says.forEach { t ->
                val prior = seen.put(narrationKey(t), spokenText(t))
                if (prior != null) assertEquals("key collision in ${j.id}", prior, spokenText(t))
            }
        }
        // Each English group maps to one Spanish group.
        val groups = english.zip(spanish).groupBy({ it.first.group }, { it.second.group }).mapValues { it.value.toSet() }
        groups.forEach { (en, es) -> assertEquals(en, 1, es.size) }
        assertEquals(BibleStudies.GROUPS.toSet(), groups.keys)
    }

    @Test fun spanishModePicksTheSpanishScriptAndNarrator() {
        BibleStudies.use(english); BibleStudies.useSpanish(spanish)
        val en = english.first { it.journey.id == "study_prayer" }
        val es = spanish.first { it.journey.id == "study_prayer" }

        I18n.useForTest(null, "es")
        val j = BibleStudies.byId("study_prayer")!!
        assertEquals(es.journey.script, j.script)
        assertEquals(es.journey.title, j.title)
        assertEquals(VoicePacks.SPANISH_NARRATOR, j.narrator)
        // Whatever narrator the listener picked, Spanish plays Grace's Spanish pack for this study.
        val packId = VoicePacks.journeyPackId(j.id)
        assertEquals("j_study_prayer", packId)
        assertEquals(VoicePacks.SPANISH_NARRATOR, VoicePacks.effectiveVoice("af_heart", packId))
        assertEquals(VoicePacks.SPANISH_NARRATOR, VoicePacks.effectiveVoice("am_michael", packId))
        // The list keeps the English group as the filter key and shows the Spanish one.
        val row = BibleStudies.ALL.first { it.journey.id == "study_prayer" }
        assertEquals(en.group, row.group)
        assertEquals(es.group, row.groupLabel)
        assertTrue(BibleStudies.inSpanish)

        I18n.useForTest(null, "en")
        val e = BibleStudies.byId("study_prayer")!!
        assertEquals(en.journey.script, e.script)
        assertEquals("af_heart", e.narrator)
        assertEquals("af_heart", VoicePacks.effectiveVoice("af_heart", packId))
    }

    @Test fun aStudyWithNoSpanishVersionStaysEnglish() {
        val partial = spanish.filter { it.journey.id != "study_baptism" }
        val shown = BibleStudies.localize(english, partial, inSpanish = true)
        assertEquals(english.size, shown.size)
        assertEquals(english.first { it.journey.id == "study_baptism" }.journey.script, shown.first { it.journey.id == "study_baptism" }.journey.script)
        assertEquals(spanish.first { it.journey.id == "study_prayer" }.journey.script, shown.first { it.journey.id == "study_prayer" }.journey.script)
        // No Spanish file at all: the English studies.
        assertEquals(english, BibleStudies.localize(english, emptyList(), inSpanish = true))
    }

    /** A Spanish pack recorded from the old text (or the English pack) doesn't cover the Spanish script: "Audio not available yet". */
    @Test fun anEnglishPackDoesNotCoverTheSpanishStudy() {
        I18n.useForTest(null, "es")
        val es = spanish.first { it.journey.id == "study_prayer" }.journey
        val en = english.first { it.journey.id == "study_prayer" }.journey
        val lines = { s: String -> narrationItems(s.let { t -> es.copy(script = t) }.segments).filterIsInstance<NarrationItem.Say>().map { it.text }.distinct() }
        val englishPack = VoicePacks.Pack("af_heart", "j_study_prayer", File("unused.pack"),
            lines(en.script).associate { narrationKey(it) to VoicePacks.Clip(0, 10, 1000) })
        val spanishLines = lines(es.script)
        assertEquals(spanishLines.size, VoicePacks.unrecorded(englishPack, spanishLines, alt = { com.holysteps.app.i18n.tr(it) }).size)
        val spanishPack = VoicePacks.Pack(VoicePacks.SPANISH_NARRATOR, "j_study_prayer", File("unused.pack"),
            spanishLines.associate { narrationKey(it) to VoicePacks.Clip(0, 10, 1000) })
        assertEquals(0, VoicePacks.unrecorded(spanishPack, spanishLines, alt = { com.holysteps.app.i18n.tr(it) }).size)
    }
}
