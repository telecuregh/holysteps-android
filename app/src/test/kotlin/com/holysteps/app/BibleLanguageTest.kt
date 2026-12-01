package com.holysteps.app

import com.holysteps.app.data.Bible
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BibleLanguageTest {
    @Test fun defaultFollowsPhoneLanguage() {
        assertEquals("RVES", Bible.defaultId("es", false))
        assertEquals("JNDFR", Bible.defaultId("fr", false))
        assertEquals("CRAMP", Bible.defaultId("fr", true))
        assertEquals("DRC", Bible.defaultId("en", true))
        assertEquals("KJV", Bible.defaultId("en", false))
        assertEquals("ABTL", Bible.defaultId("fil", false))
        assertEquals("KJV", Bible.defaultId("xx", false))
        assertEquals("TWIAK", Bible.defaultId("ak", false))
        assertEquals("TWIAK", Bible.defaultId("tw", false))
        assertEquals("EWEGH", Bible.defaultId("ee", false))
    }

    @Test fun idsFitTheServerFileNames() {
        Bible.KNOWN.forEach { assertTrue(it.id, Regex("[A-Z]{2,8}").matches(it.id)) }
        assertEquals(Bible.KNOWN.size, Bible.KNOWN.map { it.id }.distinct().size)
        assertEquals("en", Bible.languages(Bible.KNOWN).first().first)
    }

    @Test fun bookNamesDisplayInTheirLanguage() {
        val t = Bible.parse("""{"id":"RVES","name":"Reina-Valera","books":[{"n":"Psalms","d":"Salmos","c":[["a"]]},{"n":"John","d":"Juan","c":[["b"]]}]}""")
        assertEquals("Juan", t.display("John"))
        assertEquals("Salmos", t.display("Psalms"))
        assertEquals("b", t.chapter("John", 1)[0])
        val en = Bible.parse("""{"id":"KJV","name":"KJV","books":[{"n":"Psalms","c":[["a"]]}]}""")
        assertEquals("Psalm", en.display("Psalms"))
        assertEquals("Psalms", en.display("Psalms", single = false))
    }
}
