package com.holysteps.app.logic

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.BibleStudies
import com.holysteps.app.data.NarrationItem
import com.holysteps.app.data.narrationItems
import com.holysteps.app.data.narrationKey
import com.holysteps.app.data.spokenText
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Grace's audio for the Bible studies went silent on Dec 9: the studies were rewritten on Dec 5, after Grace recorded
 * them on Nov 30, and the player finds a recording by the SHA-1 of the line's words. These tests pin the pieces the
 * fix relies on: the player can tell which lines a pack lacks, and the studies manifest (the lines and keys the
 * recording script must produce) is exported from the same code the player uses.
 */
class GraceAudioHealthTest {
    private val studies by lazy { BibleStudies.parse(File("src/main/assets/bible_studies.json").readText()) }

    private fun pack(vararg recorded: String): VoicePacks.Pack {
        val clips = recorded.associate { narrationKey(it) to VoicePacks.Clip(0, 10, 1000) }
        return VoicePacks.Pack("af_heart", "j_test", File("unused.pack"), clips)
    }

    @Test fun unrecordedFindsLinesThePackLacks() {
        val p = pack("Today's Bible study is about prayer.", "Let us pray.")
        val lines = listOf("Today's Bible study is about prayer.", "A line written after the recording.", "Let us pray.")
        assertEquals(listOf("A line written after the recording."), VoicePacks.unrecorded(p, lines))
        // Spanish: a line counts as recorded when its translation is.
        assertEquals(emptyList<String>(), VoicePacks.unrecorded(p, listOf("Oremos."), alt = { if (it == "Oremos.") "Let us pray." else it }))
        // Keys follow the spoken words: "LORD" and "Lord" are the same recording.
        assertEquals(emptyList<String>(), VoicePacks.unrecorded(pack("The Lord is near."), listOf("The LORD is near.")))
    }

    @Test fun everyStudyCutsIntoKeyedLinesWithoutCollisions() {
        assertTrue(studies.size >= 60)
        studies.forEach { s ->
            val says = narrationItems(s.journey.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
            assertTrue("${s.journey.id} has no spoken lines", says.isNotEmpty())
            val seen = HashMap<String, String>()
            says.forEach { t ->
                val prior = seen.put(narrationKey(t), spokenText(t))
                if (prior != null) assertEquals("key collision in ${s.journey.id}", prior, spokenText(t))
            }
        }
    }

    /** The owner's Dec 9 format: 15 minutes, opening "Today's Bible study", closing with the same line every time. */
    @Test fun studiesAreFifteenMinutesWithTheSameOpeningAndClose() {
        studies.forEach { s ->
            assertEquals(s.journey.id, 15, s.minutes)
            val says = narrationItems(s.journey.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
            assertTrue(s.journey.id, says.first().startsWith("Today's Bible study"))
            assertEquals(s.journey.id, "This is the end of today's Bible study.", says.last())
        }
    }

    /** Writes build/bible-studies-manifest.json (and -es.json for Grace's Spanish packs): every study's lines and keys, for checking a recording run. */
    @Test fun exportBibleStudiesManifest() {
        exportManifest(studies, "build/bible-studies-manifest.json")
        exportManifest(BibleStudies.parse(File("src/main/assets/bible_studies_es.json").readText(), spanish = true), "build/bible-studies-manifest-es.json")
    }

    private fun exportManifest(studies: List<BibleStudies.Study>, path: String) {
        val packs = JSONObject()
        studies.forEach { s ->
            val arr = JSONArray()
            narrationItems(s.journey.segments).filterIsInstance<NarrationItem.Say>().map { it.text }.distinct()
                .forEach { t -> arr.put(JSONObject().put("key", narrationKey(t)).put("text", spokenText(t))) }
            packs.put("j_${s.journey.id}", JSONObject().put("lines", arr))
        }
        val out = File(path)
        out.parentFile?.mkdirs()
        out.writeText(JSONObject().put("packs", packs).toString(1))
        assertEquals(studies.size, packs.length())
    }
}
