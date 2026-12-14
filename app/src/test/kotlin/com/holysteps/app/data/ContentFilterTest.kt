package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The name filter shared with iPhone (Core/ContentFilter.swift) and the server (src/contentFilter.ts). The table below
 * was run through the server's checkText and read against the iPhone rules; the three agree on every line.
 */
class ContentFilterTest {
    private val reject = listOf(
        "shit", "Sh1t happens", "@sshole", "f.u.c.k", "fuuuck", "F*ck", "you are a b!tch", "motherfucker", "nigger", "faggot",
        "asshole", "Dumbass", "visit www.spam.com", "name dot com", "https://x.co/a", "me@mail.com", "call 555 123 4567",
        "+1 (555) 123-4567", "5551234", "f u c k",
    )
    private val accept = listOf(
        "Scunthorpe", "class", "assistant", "Dickens", "Analyst", "Shittim wood", "Maya", "Sam", "María José", "John 3:16",
        "1 Corinthians 13:4-7", "Psalm 23", "Grace 2026", "Sam123", "12/05/2026", "Hello there", "Bishop", "Peacock", "Assist the poor", "",
    )

    @Test fun content_filter_vectors_match_ios_and_server() {
        for (s in reject) assertFalse("should refuse: $s", ContentFilter.isClean(s))
        for (s in accept) assertTrue("should accept: $s", ContentFilter.isClean(s))
        assertEquals(ContentFilter.MESSAGE, ContentFilter.problem("shit"))
        assertNull(ContentFilter.problem("Maya"))
        // The iPhone's Spanish words are kept too.
        assertFalse(ContentFilter.isClean("pendejo"))
        assertFalse(ContentFilter.isClean("Mierda"))
    }

    @Test fun names_that_pass_for_the_team_are_refused() {
        for (n in listOf("HolySteps", "Holy Steps", "h0lysteps", "Admin", "Moderator Jo", "HolySteps Support", "verified")) {
            assertTrue("impersonates: $n", DuelChallenge.impersonates(n))
            assertTrue(DuelChallenge.checkName(n) is DuelChallenge.NameCheck.Bad)
        }
        for (n in listOf("Holly Stephens", "Administrative Kofi", "Maya", "Sam")) assertFalse("fine: $n", DuelChallenge.impersonates(n))
        assertEquals(DuelChallenge.NameCheck.Ok("Maya"), DuelChallenge.checkName("  Maya "))
        assertEquals(DuelChallenge.NameCheck.Ok(""), DuelChallenge.checkName("   "))
        assertTrue(DuelChallenge.checkName("a".repeat(21)) is DuelChallenge.NameCheck.Bad)
        assertNotNull((DuelChallenge.checkName("a".repeat(20))))
        assertTrue(DuelChallenge.checkName("a".repeat(20)) is DuelChallenge.NameCheck.Ok)
    }
}
