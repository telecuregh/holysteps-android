package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class BibleStudyTest {
    private fun hl(v: Int, color: Bible.Color = Bible.Color.GOLD, note: String = "", noteOnly: Boolean = false) =
        Bible.Highlight("John", 3, v, color, "verse $v", "KJV", 1000L + v, note, noteOnly)

    @Test fun notesAreNeverLostByUnhighlighting() {
        var list = Bible.toggle(emptyList(), hl(16))
        list = Bible.withNote(list, "John", 3, 16, "verse 16", "KJV", "  God so loved  ", 5)
        assertEquals("God so loved", list.single().note)
        // The same color again takes the color off but keeps the note.
        list = Bible.toggle(list, hl(16))
        assertTrue(list.single().noteOnly)
        assertEquals("God so loved", list.single().note)
        // Highlighting again brings the color back with the note.
        list = Bible.toggle(list, hl(16, Bible.Color.ROSE))
        assertFalse(list.single().noteOnly)
        assertEquals(Bible.Color.ROSE, list.single().color)
        assertEquals("God so loved", list.single().note)
    }

    @Test fun noteOnlyVerses() {
        var list = Bible.withNote(emptyList(), "John", 3, 17, "verse 17", "KJV", "Not to condemn", 7)
        assertTrue(list.single().noteOnly)
        assertFalse(list.single().isHighlighted)
        assertSame(list, Bible.withNote(list, "John", 3, 18, "verse 18", "KJV", "   ", 8))     // a blank note on a bare verse adds nothing
        list = Bible.withNote(list, "John", 3, 17, "verse 17", "KJV", "", 9)                    // clearing it removes the entry
        assertTrue(list.isEmpty())
        val kept = Bible.withNote(listOf(hl(16, note = "x")), "John", 3, 16, "verse 16", "KJV", "", 9)
        assertEquals(1, kept.size)                                                              // a highlighted verse keeps its color
        assertEquals("", kept.single().note)
        assertEquals(Bible.MAX_NOTE, Bible.withNote(emptyList(), "John", 3, 1, "", "KJV", "n".repeat(5000), 1).single().note.length)
    }

    @Test fun highlightsRoundTripWithNotes() {
        val list = listOf(hl(1), hl(2, Bible.Color.SKY, note = "a note"), hl(3, note = "only a note", noteOnly = true))
        assertEquals(list, Bible.parseHighlights(Bible.serialize(list)))
        // A note-only entry whose note is blank is dropped as damaged.
        val damaged = """[{"b":"John","c":3,"v":4,"k":"GOLD","t":"","tr":"KJV","at":1,"n":"","o":1}]"""
        assertTrue(Bible.parseHighlights(damaged).isEmpty())
        assertTrue(Bible.parseHighlights("nope").isEmpty())
    }

    @Test fun crossReferenceTable() {
        val t = CrossRefs.parseTable(sequenceOf("# comment", "42.3.16\t44.5.8;61.4.9-61.4.10", "bad line", "0.1.1\t42.1.1-42.1.3;18.33.4-19.1.2"))
        assertEquals(2, t.size)
        val refs = CrossRefs.parseRefs("44.5.8;61.4.9-61.4.10;0.1.1-1.2.3;99.1.1;x")
        assertEquals(3, refs.size)
        assertEquals("Romans 5:8", refs[0].label())
        assertEquals("1 John 4:9–10", refs[1].label())
        assertEquals("Genesis 1:1 – Exodus 2:3", refs[2].label())
        assertEquals("Psalm 23:1", CrossRefs.Ref("Psalms", 23, 1).label())
        assertEquals("John 3:16–4:2", CrossRefs.Ref("John", 3, 16, 4, 2).label())
    }

    /** The bundled cross-reference file parses, and its book numbers are the ones the app uses. */
    @Test fun bundledCrossReferences() {
        val f = File("src/main/assets/bible/xref.txt.gz")
        if (!f.exists()) return
        val t = GZIPInputStream(f.inputStream()).bufferedReader().useLines { CrossRefs.parseTable(it) }
        assertTrue(t.size > 25_000)
        val sample = t.values.take(500).flatMap { CrossRefs.parseRefs(it) }
        assertTrue(sample.isNotEmpty())
        assertTrue(sample.all { it.book in CANON_BOOKS && it.ch in 1..ReadingPlans.chaptersIn(it.book) })
    }

    @Test fun commentaryFiles() {
        val idx = Commentary.parseIndex("""{"translations":[],"commentary":{"books":[
            {"b":"John","file":"mhar.0123456789ab.json.gz","bytes":10,"sha256":"ff"},
            {"b":"Bad","file":"../etc/passwd","bytes":1,"sha256":""}]}}""")
        assertEquals(setOf("John"), idx.keys)
        assertEquals("mhar.0123456789ab.json.gz", idx.getValue("John").file)
        assertTrue(Commentary.parseIndex("""{"translations":[]}""").isEmpty())
        val book = Commentary.parseBook("""{"b":"John","c":[{"i":"Intro","s":[[1,5,"In the beginning"],[6,14,"John the witness"]]},{"i":"","s":[]}]}""")
        assertEquals(2, book.size)
        assertEquals("Intro", book[0].intro)
        assertEquals(listOf("John the witness"), book[0].forVerse(9).map { it.text })
        assertTrue(book[0].forVerse(20).isEmpty())
        assertTrue(book[1].sections.isEmpty())
    }

    @Test fun readerPrefs() {
        val p = ReaderPrefs()
        assertEquals(ReaderPrefs.DEFAULT_SIZE * ReaderPrefs.DEFAULT_LINE, p.lineHeightSp, 0.001f)
        assertTrue(ReaderPrefs.DEFAULT_SIZE in ReaderPrefs.SIZES)
        assertTrue(ReaderPrefs.DEFAULT_LINE in ReaderPrefs.LINES)
        assertTrue(ReaderPrefs.SIZES.first >= 12 && ReaderPrefs.SIZES.last <= 40)
    }
}
