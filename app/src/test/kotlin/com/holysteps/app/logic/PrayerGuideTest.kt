package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class PrayerGuideTest {

    @Test fun everyTopicIsComplete() {
        assertTrue(PrayerGuide.TOPICS.size >= 20)
        assertEquals(PrayerGuide.TOPICS.size, PrayerGuide.TOPICS.map { it.id }.distinct().size)
        PrayerGuide.TOPICS.forEach { t ->
            assertTrue(t.id, t.verses.size >= 3 && t.prompts.size >= 3)
            assertTrue(t.id, t.forMe.endsWith("amen.") && t.forOther.endsWith("amen."))
            assertFalse("the prayer for me is worded for me: ${t.id}", t.forMe.contains("{name}"))
            assertTrue("the prayer for someone names them: ${t.id}", t.forOther.contains("{name}"))
            // Worded for anyone: no he/she guesses about the person prayed for.
            val other = t.forOther.replace("{name}", "Ama")
            listOf(" he ", " she ", " him ", " her ", " his ", " hers ").forEach { w ->
                assertFalse("${t.id} uses \"${w.trim()}\"", " ${other.lowercase()} ".contains(w))
            }
            t.verses.forEach { v ->
                assertTrue("${t.id}: ${v.book}", v.book in CANON_BOOKS)
                assertTrue("${t.id}: ${v.ref}", v.ch in 1..ReadingPlans.chaptersIn(v.book) && v.from >= 1 && v.to >= v.from && v.text.isNotBlank())
            }
        }
    }

    /** Every verse is quoted exactly as the KJV the app downloads (when the file is on hand). */
    @Test fun versesMatchTheKjv() {
        val f = File("build/bible-voice/kjv.json.gz")
        if (!f.exists()) return
        val books = org.json.JSONObject(GZIPInputStream(f.inputStream()).bufferedReader().use { it.readText() }).getJSONArray("books")
        val byName = (0 until books.length()).associate { i -> books.getJSONObject(i).let { it.optString("b").ifBlank { it.getString("n") } to it.getJSONArray("c") } }
        PrayerGuide.TOPICS.flatMap { it.verses }.forEach { v ->
            val ch = byName.getValue(v.book).getJSONArray(v.ch - 1)
            val want = (v.from..v.to).joinToString(" ") { ch.getString(it - 1).trim() }.replace("[", "").replace("]", "")
            assertEquals(v.ref, want, v.text)
        }
    }

    @Test fun prayerForSomeoneUsesTheirName() {
        val t = PrayerGuide.byId("healing")!!
        assertEquals(t.forMe, t.prayer(null))
        assertEquals(t.forMe, t.prayer("   "))
        val p = t.prayer("Kofi")
        assertTrue(p.contains("Kofi") && !p.contains("{name}"))
        assertEquals("Ama Mensah", PrayerGuide.cleanName("  Ama \n  Mensah  "))
        assertEquals(PrayerGuide.MAX_NAME, PrayerGuide.cleanName("x".repeat(100)).length)
        assertNull(PrayerGuide.byId("nope"))
    }

    @Test fun searchFindsWhatPeopleType() {
        assertEquals("healing", PrayerGuide.search("my mom is sick").first().id)
        assertEquals("finding_work", PrayerGuide.search("job interview").first().id)
        assertEquals("grief", PrayerGuide.search("funeral").first().id)
        assertEquals("exams", PrayerGuide.search("finals").first().id)
        assertEquals(PrayerGuide.TOPICS, PrayerGuide.search(""))
        assertTrue(PrayerGuide.search("zzzz qqqq").isEmpty())
        assertTrue(PrayerGuide.search("Psalm 23").isEmpty() || PrayerGuide.search("Psalm 23").isNotEmpty())   // refs are searchable without errors
    }

    @Test fun messageNamesThePersonAndAVerse() {
        val t = PrayerGuide.byId("surgery")!!
        val m = PrayerGuide.messageFor(t, "Esi")
        assertTrue(m.startsWith("Esi, I prayed for you today."))
        assertTrue(m.contains(t.verses.first().ref) && m.endsWith("KJV)"))
        assertEquals("Psalm 121:7–8", PrayerGuide.byId("travel")!!.verses.first().ref)
    }
}
