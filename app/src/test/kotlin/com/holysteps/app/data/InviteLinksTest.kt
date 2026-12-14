package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InviteLinksTest {
    @Test fun roundTrip() {
        val u = InviteLinks.url("FAITH-ABC123XYZ9")
        // The code travels after "#" (S7), so it never reaches a server log; the old "?c=" form still parses (below).
        assertEquals("https://holysteps.org/join#c=FAITH-ABC123XYZ9", u)
        assertEquals(InviteLinks.Invite("FAITH-ABC123XYZ9", "FAITH"), InviteLinks.parse("https://holysteps.org/join?c=FAITH-ABC123XYZ9"))
        assertEquals(InviteLinks.Invite("FAITH-ABC123XYZ9", "FAITH"), InviteLinks.parse(u))
        assertEquals(InviteLinks.Invite("ABCD2345", "safety"), InviteLinks.parse(InviteLinks.url("ABCD2345", "safety")))
        assertEquals("PAIR-ABC2345678-Zx9", InviteLinks.codeFrom(InviteLinks.url("PAIR-ABC2345678-Zx9")))
    }
    @Test fun rejectsOthers() {
        assertNull(InviteLinks.parse("https://evil.example/join?c=FAITH-ABC123XYZ9"))
        assertNull(InviteLinks.parse("https://holysteps.org/join?c=<script>"))
        assertNull(InviteLinks.parse("https://holysteps.org/join?c=ABCD2345"))          // no prefix, no kind
        assertNull(InviteLinks.parse("https://holysteps.org/join?c=ABCD2345&t=admin"))
        assertEquals("GIFT-ABCD2345EFGH", InviteLinks.codeFrom(" GIFT-ABCD2345EFGH "))
    }
}
