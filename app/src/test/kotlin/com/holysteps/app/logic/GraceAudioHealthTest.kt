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

    /**
     * The recorder (regenerate_bible_studies.py: parse_script / narration_items / spoken_text / narration_key) and the
     * app must cut and key every line the same way, or Grace's clips are never found. These keys were computed by the
     * recorder itself from the Dec 9 rewrite; the app must cut each study into exactly these lines with exactly these keys.
     */
    @Test fun appKeysMatchTheRecorder() {
        val spanish = BibleStudies.parse(File("src/main/assets/bible_studies_es.json").readText(), spanish = true)
        val golden = listOf(
            Triple("study_baptism", "Today's Bible study is on baptism. Jesus commanded it, and Christians all over the world practice it.", "8b11f54546a9cb91"),
            Triple("study_baptism", "This is the end of today's Bible study.", "0cb6f7f1b1b72ce2"),
            Triple("study_who_is_god", "Your phone battery dies by dinner \u2014 and if you're anything like me, it dies right when you need the map.", "435b6794cd697f34"),
            Triple("study_who_is_jesus", "Real wounds. A real body. A man who had died \u2014 and was standing right in front of him, alive!", "55e8c7f14d818b36"),
            Triple("study_gods_love", "God said it through Jeremiah. \"The LORD hath appeared of old unto me, saying, Yea, I have loved thee with an everlasting love: therefore with lovingkindness have I drawn thee.\"", "e58a77b0323aacad"),
            Triple("study_gods_love", "\"The LORD thy God in the midst of thee is mighty; he will save, he will rejoice over thee with joy; he will rest in his love, he will joy over thee with singing.\"", "ad51ae413b9e2830"),
        )
        val goldenEs = listOf(
            Triple("study_baptism", "El estudio b\u00edblico de hoy es sobre el bautismo.", "2f94437be8200f44"),
            Triple("study_baptism", "Este es el final del estudio b\u00edblico de hoy.", "cfbec6489f563c3b"),
            Triple("study_baptism", "Mas Juan lo resist\u00eda mucho, diciendo: Yo he menester ser bautizado de ti, \u00bfy t\u00fa vienes a m\u00ed?", "3f53645239219e0a"),
            Triple("study_baptism", "A la gente se le parte el coraz\u00f3n. Y preguntan, \u00bfqu\u00e9 haremos?", "73e80ea058bc3dc9"),
        )
        listOf(studies to golden, spanish to goldenEs).forEach { (list, lines) ->
            lines.forEach { (id, text, key) ->
                val study = list.first { it.journey.id == id }
                val says = narrationItems(study.journey.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
                assertTrue("$id: the app does not cut \"$text\" as one line", text in says)
                assertEquals(text, key, narrationKey(text))
            }
        }
    }

    /** The studies carry an "expression" field for the recorder only: the app ignores it, so it never changes a line or a key. */
    @Test fun expressionFieldIsIgnored() {
        val raw = File("src/main/assets/bible_studies.json").readText()
        assertTrue(raw.contains("\"expression\""))
        val o = JSONObject(raw)
        val arr = o.getJSONArray("studies")
        for (i in 0 until arr.length()) arr.getJSONObject(i).remove("expression")
        val stripped = BibleStudies.parse(o.toString())
        assertEquals(stripped, studies)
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
