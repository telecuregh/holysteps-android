package com.holysteps.app.logic

import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.InviteLinks
import org.junit.Assert.*
import org.junit.Test
import java.net.URI

/** S7: invite secrets go after "#" (never in the path or query, so never in server logs or link previews). */
class InviteLinksTest {
    private val pair = "PAIR-ABCDEFGHJK-ABCDEFGHJKLMNPQR"          // code + 80-bit pairing secret
    private val baby = "MFRGGZDFMZTWQ2LKNNWG23TPOBYXE43UOV3HO6DZPI"  // family id + 128-bit key, base32

    @Test fun newLinksPutTheCodeAfterTheHash() {
        for ((code, kind) in listOf(pair to null, baby to "baby", "CIRCLE-ABCDEFGH" to null, "SAFE12345" to "safety")) {
            val url = InviteLinks.url(code, kind)
            val u = URI(url)
            assertEquals("holysteps.org", u.host)
            assertEquals("/join", u.path)
            assertNull("nothing in the query: $url", u.rawQuery)
            // A sealed invite (CODE-SECRET) puts its key in its own field, k=, still after the hash (1.4.392).
            val sealed = InviteLinks.sealedParts(code)
            assertTrue(if (sealed != null) u.rawFragment.contains("c=${sealed.first}&k=${sealed.second}") else u.rawFragment.contains("c=$code"))
            assertFalse(url.substringBefore('#').contains(code))
            // And it reads back.
            assertEquals(code, InviteLinks.parse(url)?.code)
        }
        assertEquals("https://holysteps.org/join#c=$baby&t=baby", InviteLinks.url(baby, "baby"))
    }

    @Test fun oldLinksStillWork() {
        assertEquals(InviteLinks.Invite(pair, "PAIR"), InviteLinks.parse("https://holysteps.org/join?c=$pair"))
        assertEquals(InviteLinks.Invite(baby, "baby"), InviteLinks.parse("https://holysteps.org/join/?c=$baby&t=baby"))
        assertEquals(InviteLinks.Invite("FAITH-ABC123", "FAITH"), InviteLinks.parse("holysteps://join?c=FAITH-ABC123"))
        assertEquals(InviteLinks.Invite("FAITH-ABC123", "FAITH"), InviteLinks.parse("holysteps://join#c=FAITH-ABC123"))
        // Mixed: the kind in the query, the code in the fragment.
        assertEquals(InviteLinks.Invite(baby, "baby"), InviteLinks.parse("https://holysteps.org/join?t=baby#c=$baby"))
        // The app opening an address (MainActivity passes the query and the fragment).
        assertEquals("join?c=FAITH-ABC123&t=FAITH", AppLinks.route("https", "holysteps.org", "/join", null, "c=FAITH-ABC123"))
        assertEquals("join?c=FAITH-ABC123&t=FAITH", AppLinks.route("https", "holysteps.org", "/join", "c=FAITH-ABC123", null))
        assertEquals("join?c=FAITH-ABC123&t=FAITH", AppLinks.route("holysteps", "join", "", null, "c=FAITH-ABC123"))
    }

    @Test fun onlyOurJoinAddressIsRead() {
        assertNull(InviteLinks.parse("https://holysteps.org/joinx#c=FAITH-ABC123"))
        assertNull(InviteLinks.parse("https://holysteps.org/join/other#c=FAITH-ABC123"))
        assertNull(InviteLinks.parse("https://evil.example/join#c=FAITH-ABC123"))
        assertNull(InviteLinks.parse("https://holysteps.org/join#c=bad"))
        assertNull(InviteLinks.parse("https://holysteps.org/join"))
        assertNull(AppLinks.route("https", "evil.example", "/join", null, "c=FAITH-ABC123"))
        assertEquals("FAITH-ABC123", InviteLinks.codeFrom("https://holysteps.org/join#c=FAITH-ABC123"))
        assertEquals("FAITH-ABC123", InviteLinks.codeFrom("  FAITH-ABC123 "))
    }
}
