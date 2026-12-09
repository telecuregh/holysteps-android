package com.holysteps.app

import com.holysteps.app.data.Bible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BibleSearchTest {
    private val t = Bible.Text("TEST", "Test", listOf(
        "Genesis" to listOf(listOf("In the beginning God created the heaven and the earth.")),
        "Psalms" to List(23) { c -> if (c == 22) listOf("The LORD is my shepherd; I shall not want.") else listOf("Praise.") },
        "John" to List(3) { c -> if (c == 2) List(16) { v -> if (v == 15) "For God so loved the world, that he gave his only begotten Son." else "Verse." } else listOf("Text.") },
        "1 Corinthians" to List(13) { listOf("Love is patient.") },
        "Philippians" to listOf(listOf("Rejoice.")), "Philemon" to listOf(listOf("Grace.")),
    ), mapOf("John" to "Juan"))

    @Test fun referencesJumpToTheRightPlace() {
        assertEquals(Bible.Ref("John", 3, 16), Bible.parseRef("John 3:16", t))
        assertEquals(Bible.Ref("John", 3, 16), Bible.parseRef("jn 3 16", t))
        assertEquals(Bible.Ref("John", 3, 16), Bible.parseRef("Juan 3:16", t))       // the translation's own book name
        assertEquals(Bible.Ref("Psalms", 23, null), Bible.parseRef("Psalm 23", t))
        assertEquals(Bible.Ref("Psalms", 23, 1), Bible.parseRef("ps 23:1", t))
        assertEquals(Bible.Ref("1 Corinthians", 13, null), Bible.parseRef("1 cor 13", t))
        assertEquals(Bible.Ref("Philippians", 1, null), Bible.parseRef("phil 1", t))   // first in Bible order
        assertEquals(Bible.Ref("John", 3, null), Bible.parseRef("John 3:99", t))      // verse that doesn't exist: just the chapter
        assertNull(Bible.parseRef("John 30", t))                                       // chapter that doesn't exist
        assertNull(Bible.parseRef("loved the world", t))
    }

    @Test fun wordsFindEveryVerseThatHasThem() {
        val hits = Bible.search(t, "loved world")
        assertEquals(listOf(Triple("John", 3, 16)), hits.map { Triple(it.book, it.ch, it.v) })
        assertEquals(1, Bible.search(t, "SHEPHERD").size)
        assertEquals(1, Bible.search(t, "love").filter { it.book == "John" }.size)    // "love" finds "loved"
        assertEquals(0, Bible.search(t, "art").size)                                   // not inside "heart"/"earth"
        assertEquals(0, Bible.search(t, "a").size)                                     // too short to search
    }
}
