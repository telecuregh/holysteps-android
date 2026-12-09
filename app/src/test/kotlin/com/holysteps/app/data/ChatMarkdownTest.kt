package com.holysteps.app.data

import com.holysteps.app.ui.ChatMarkdown
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatMarkdownTest {
    @Test fun stripsMarkers() {
        assertEquals("Frequency: 2 days a week", ChatMarkdown.plain("**Frequency:** 2 days a week"))
        assertEquals("The Plan\n• Rest *well*?".replace("*well*", "well"), ChatMarkdown.plain("## The Plan\n- Rest *well*?"))
        assertEquals("2 * 3 = 6 and a*b", ChatMarkdown.plain("2 * 3 = 6 and a*b"))
        assertEquals("John 3:16", ChatMarkdown.plain("John 3:16"))
    }
    @Test fun boldSpan() {
        val a = ChatMarkdown.render("Hi **Sam**")
        assertEquals("Hi Sam", a.text); assertEquals(1, a.spanStyles.size); assertEquals(3, a.spanStyles[0].start)
    }
}
