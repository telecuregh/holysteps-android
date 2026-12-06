package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class TogetherTest {

    @Test fun canonHasEveryChapter() {
        assertEquals(66, CANON_BOOKS.size)
        assertEquals(66, CANON_CHAPTERS.size)
        assertEquals(1189, CANON_CHAPTERS.sum())
        assertEquals(929, CANON_CHAPTERS.take(39).sum())
        assertEquals(150, ReadingPlans.chaptersIn("Psalms"))
        assertEquals(0, ReadingPlans.chaptersIn("Tobit"))
    }

    /** The chapter counts match the KJV text the app downloads, when it's on hand (BibleVoiceManifestTest's file). */
    @Test fun canonMatchesTheKjvFile() {
        val f = File("build/bible-voice/kjv.json.gz")
        if (!f.exists()) return
        val o = org.json.JSONObject(GZIPInputStream(f.inputStream()).bufferedReader().use { it.readText() })
        val books = o.getJSONArray("books")
        for (i in 0 until books.length()) {
            val b = books.getJSONObject(i)
            assertEquals(CANON_BOOKS[i], b.optString("b").ifBlank { b.getString("n") })
            assertEquals("chapters in ${CANON_BOOKS[i]}", CANON_CHAPTERS[i], b.getJSONArray("c").length())
        }
    }

    @Test fun everyPlanReadsEachChapterOnceInOrder() {
        ReadingPlans.ALL.forEach { p ->
            val read = (1..p.days).flatMap { ReadingPlans.readings(p, it) }
            assertEquals(p.id, p.chapters, read)
            assertTrue(p.id, (1..p.days).all { ReadingPlans.readings(p, it).isNotEmpty() })
            assertTrue(ReadingPlans.readings(p, 0).isEmpty())
            assertTrue(ReadingPlans.readings(p, p.days + 1).isEmpty())
            assertTrue("plan id fits the rules", p.id.length <= 40)
        }
        assertEquals(ReadingPlans.ALL.size, ReadingPlans.ALL.map { it.id }.distinct().size)
        val year = ReadingPlans.byId("bible_365")!!
        assertEquals(1189, year.chapters.size)
        val perDay = (1..365).map { ReadingPlans.readings(year, it).size }
        assertTrue(perDay.all { it in 3..4 })
    }

    @Test fun labels() {
        val john = ReadingPlans.byId("john_21")!!
        assertEquals("John 3", ReadingPlans.label(ReadingPlans.readings(john, 3)))
        val psalms = ReadingPlans.byId("psalms_30")!!
        assertEquals("Psalms 1–5", ReadingPlans.label(ReadingPlans.readings(psalms, 1)))
        assertEquals("Psalm 23", ReadingPlans.Chapter("Psalms", 23).label)
        val nt = ReadingPlans.byId("nt_90")!!
        val crossing = (1..90).map { ReadingPlans.readings(nt, it) }.first { r -> r.first().book != r.last().book }
        assertTrue(ReadingPlans.label(crossing).contains(" – "))
        assertEquals("", ReadingPlans.label(emptyList()))
    }

    @Test fun dayNumbersAndCatchingUp() {
        assertEquals(1, ReadingPlans.dayNumber("2026-11-16", "2026-11-16"))
        assertEquals(3, ReadingPlans.dayNumber("2026-11-16", "2026-11-18"))
        assertEquals(0, ReadingPlans.dayNumber("2026-11-16", "2026-11-15"))
        assertEquals(0, ReadingPlans.dayNumber("", "2026-11-15"))
        val john = ReadingPlans.byId("john_21")!!
        assertEquals(listOf(2, 4), ReadingPlans.missed(john, listOf(1, 3), today = 5))
        assertEquals(emptyList<Int>(), ReadingPlans.missed(john, emptyList(), today = 1))
        assertEquals((1..21).toList(), ReadingPlans.missed(john, emptyList(), today = 40))
        assertEquals(listOf(1, 2, 21), ReadingPlans.cleanDone(john, listOf(2, 1, 2, 0, 22, 21, -3)))
    }

    @Test fun passagesPeopleWrite() {
        val l = PassageLinks.parse("John 3:16-21; Rom 8; Ps. 23, 1 Cor 13:4; First John 4:8\nSong of Songs 2; Revelations 21:4")
        assertEquals(listOf("John" to 3, "Romans" to 8, "Psalms" to 23, "1 Corinthians" to 13, "1 John" to 4, "Song of Solomon" to 2, "Revelation" to 21),
            l.map { it.book to it.ch })
        assertEquals(16, l[0].verse)
        assertEquals(0, l[1].verse)
        assertTrue(PassageLinks.parse("Psalm 151; Hezekiah 3; hello; 3:16").isEmpty())   // no such chapter, no such book, no book
        assertTrue(PassageLinks.parse("").isEmpty())
    }

    @Test fun sermonNotesRoundTripAndOrder() {
        val a = SermonNote("a", "2026-11-08", title = "Grace", notes = "Line 1\nLine \"2\"", createdAt = 1)
        val b = SermonNote("b", "2026-11-15", title = "Hope", speaker = "Pastor Ama", church = "Grace Chapel", passages = "Rom 8", takeaway = "Pray daily", prayer = "My sister", createdAt = 2)
        val list = SermonNotes.upsert(SermonNotes.upsert(emptyList(), a), b)
        assertEquals(listOf("b", "a"), list.map { it.id })                       // newest Sunday first
        assertEquals(list, SermonNotes.parse(SermonNotes.serialize(list)))
        val edited = SermonNotes.upsert(list, a.copy(title = "Amazing grace"))
        assertEquals(2, edited.size)
        assertEquals("Amazing grace", edited.first { it.id == "a" }.title)
        assertEquals(listOf("b"), SermonNotes.upsert(list, a.copy(title = "", notes = "  ")).map { it.id })   // emptied = removed
        assertEquals(listOf("b"), SermonNotes.search(list, "sister").map { it.id })
        assertEquals(2, SermonNotes.search(list, "  ").size)
        assertEquals(emptyList<SermonNote>(), SermonNotes.parse("not json"))
        val text = b.asText()
        assertTrue(text.startsWith("Hope\nNovember 15, 2026 · Pastor Ama · Grace Chapel"))
        assertTrue(text.contains("📖 Rom 8") && text.contains("What I'm taking with me:\nPray daily") && text.contains("To pray about:\nMy sister"))
        val long = SermonNotes.clean(a.copy(title = "x".repeat(500), notes = "y".repeat(20_000)))
        assertEquals(SermonNotes.MAX_SHORT, long.title.length)
        assertEquals(SermonNotes.MAX_FIELD, long.notes.length)
    }

    @Test fun limitsFitTheRules() {
        // firestore.rules allows a little more than the app sends.
        assertTrue(TogetherLimits.GROUP_NAME <= 240 && TogetherLimits.CHURCH_NAME <= 240)
        assertTrue(TogetherLimits.NOTE <= 2000 && TogetherLimits.OUTLINE <= 8000 && TogetherLimits.SERMON_TITLE <= 300)
        assertTrue(TogetherLimits.SPEAKER <= 160 && TogetherLimits.PASSAGES <= 600)
        assertTrue(TogetherLimits.READING_MEMBERS <= 50 && TogetherLimits.CHURCH_MEMBERS <= 1000 && TogetherLimits.CHURCH_LEADERS <= 20)
        assertTrue(ReadingPlans.ALL.all { it.days <= 400 })
        assertTrue(generateInviteCode("CHURCH").length <= 40)
    }

    @Test fun pricingFreeListNamesNothingBehindAPlan() {
        val paid = Feature.entries.map { it.label.lowercase() }
        for (faith in listOf(true, false)) {
            val free = com.holysteps.app.ui.screens.freeFeatures(faith)
            assertTrue(free.size >= 10)
            free.forEach { (_, text) ->
                // A free line may point to a plan for the deeper version, but never names a paid feature as free.
                val t = text.lowercase()
                if (!t.contains(" plan)")) assertFalse(text, paid.any { p -> t.contains(p) && p.length > 12 })
            }
        }
    }
}
