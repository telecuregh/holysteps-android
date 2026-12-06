package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

/**
 * Exports the narrated Bible chapters as voice packs for the Kokoro renderer, one pack per chapter, keyed exactly as
 * the player looks each verse up (narrationKey of the verse as shown). Runs only when the KJV file has been placed at
 * build/bible-voice/kjv.json.gz; writes build/bible-voice-manifest.json.
 */
class BibleVoiceManifestTest {

    @Test fun packIdsAreServerSafe() {
        assertEquals("bkjv_psalms_23", BibleAudio.packId("Psalms", 23))
        assertEquals("bkjv_1_corinthians_13", BibleAudio.packId("1 Corinthians", 13))
        BibleAudio.RECORDED.forEach { (b, c) -> assertTrue(Regex("^[a-z0-9_]{1,80}$").matches(BibleAudio.packId(b, c))) }
        assertEquals(BibleAudio.RECORDED.size, BibleAudio.RECORDED.toSet().size)
        assertTrue(BibleAudio.isRecorded("KJV", "John", 3))
        listOf("ASV", "BBE", "DRC", "WBT", "YLT", "RVES").forEach { assertTrue(BibleAudio.isRecorded(it, "John", 3)) }
        assertEquals("basv_john_3", BibleAudio.packId("John", 3, "ASV"))
        assertTrue(!BibleAudio.isRecorded("XYZ", "John", 3))
        assertEquals("Ben-oni", BibleAudio.spoken("Ben–oni"))
        assertEquals("the Lord is good", BibleAudio.spoken("the LORD [is] good"))
    }

    @Test fun exportBibleVoiceManifest() {
        val src = File("build/bible-voice/kjv.json.gz")
        assumeTrue("KJV not placed for export", src.exists())
        val kjv = Bible.parse(GZIPInputStream(src.inputStream()).bufferedReader().use { it.readText() })
        val packs = JSONObject()
        var lines = 0; var words = 0
        BibleAudio.RECORDED.forEach { (book, ch) ->
            val verses = kjv.chapter(book, ch)
            assertTrue("missing $book $ch", verses.isNotEmpty())
            val arr = JSONArray()
            val seen = HashMap<String, String>()
            verses.forEach { v ->
                val key = narrationKey(v)
                val say = BibleAudio.spoken(v)
                val prior = seen.put(key, say)
                if (prior == null) { arr.put(JSONObject().put("key", key).put("text", say)); words += say.split(" ").size }
            }
            lines += arr.length()
            packs.put(BibleAudio.packId(book, ch), JSONObject().put("speed", 0.92).put("lines", arr))
        }
        val out = File("build/bible-voice-manifest.json")
        out.writeText(JSONObject().put("packs", packs).toString(1))
        println("bible voice manifest: ${BibleAudio.RECORDED.size} chapters, $lines verses, $words words -> ${out.absolutePath}")
    }
}
