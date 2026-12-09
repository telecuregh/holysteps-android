package com.holysteps.app.logic

import com.holysteps.app.blocker.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiteBlockPolicyTest {
    private val all = BlockSettings(enabled = true, adult = true, gambling = true, safeSearch = true, youtubeRestricted = true, closeLoopholes = true)
    private fun blocked(name: String, s: BlockSettings = all) = decide(name, s) is Decision.Block
    private fun reason(name: String, s: BlockSettings = all) = (decide(name, s) as? Decision.Block)?.reason

    @Test fun blocksKnownAdultSitesAndEverythingUnderThem() {
        assertEquals(BlockReason.ADULT, reason("pornhub.com"))
        assertEquals(BlockReason.ADULT, reason("www.pornhub.com"))
        assertEquals(BlockReason.ADULT, reason("cdn.static.xvideos.com"))
        assertEquals(BlockReason.ADULT, reason("somesite.xxx"))
        assertEquals(BlockReason.ADULT, reason("free-porn-videos.net"))
        assertEquals(BlockReason.ADULT, reason("PORNHUB.COM."))                  // case and the trailing root dot
    }

    @Test fun blocksKnownGamblingSitesAndObviousNames() {
        assertEquals(BlockReason.GAMBLING, reason("draftkings.com"))
        assertEquals(BlockReason.GAMBLING, reason("sportsbook.fanduel.com"))
        assertEquals(BlockReason.GAMBLING, reason("luckycasino.net"))
        assertEquals(BlockReason.GAMBLING, reason("best-slots-online.com"))
        assertEquals(BlockReason.GAMBLING, reason("bet-on-football.com"))
    }

    @Test fun doesNotBlockInnocentNamesThatContainBadLookingLetters() {
        listOf(
            "essex.ac.uk", "sussex.ac.uk", "middlesex.edu", "analytics.google.com", "scunthorpe.gov.uk", "alphabet.com",
            "betterhelp.com", "bet.com", "cocktail.com", "assessment.org", "classic.com", "pennsylvania.gov", "popcorn.com",
            "slotted.com", "getonthejob.com", "holysteps.org", "firebaseio.com", "play.google.com", "wikipedia.org"
        ).forEach { assertFalse("$it should be allowed", blocked(it)) }
    }

    @Test fun categoriesOnlyBlockWhenSwitchedOn() {
        val adultOnly = all.copy(gambling = false)
        assertTrue(blocked("pornhub.com", adultOnly)); assertFalse(blocked("draftkings.com", adultOnly))
        val gamblingOnly = all.copy(adult = false)
        assertFalse(blocked("pornhub.com", gamblingOnly)); assertTrue(blocked("draftkings.com", gamblingOnly))
    }

    @Test fun customNamesBlockAndAllowedNamesWin() {
        val s = all.copy(custom = setOf("reddit.com", "news.example.org"))
        assertEquals(BlockReason.CUSTOM, reason("reddit.com", s))
        assertEquals(BlockReason.CUSTOM, reason("old.reddit.com", s))
        assertFalse(blocked("notreddit.com", s))                                  // a different name that merely ends the same
        assertFalse(blocked("example.org", s))                                    // the parent of a listed name is not listed
        val allowed = s.copy(allowed = setOf("pornhub.com", "reddit.com"))
        assertFalse(blocked("pornhub.com", allowed)); assertFalse(blocked("www.pornhub.com", allowed))
        assertFalse(blocked("reddit.com", allowed))                               // allowed beats custom
    }

    @Test fun neverBlocksTheAppsOwnServicesEvenWithAKeywordInTheName() {
        val hostile = all.copy(custom = emptySet())
        assertFalse(blocked("firestore.googleapis.com", hostile))
        assertFalse(blocked("play.google.com", hostile))
        assertFalse(blocked("holysteps.org", hostile))
    }

    @Test fun closesDnsOverHttpsLoopholesOnlyWhenAsked() {
        assertEquals(BlockReason.LOOPHOLE, reason("dns.google"))
        assertEquals(BlockReason.LOOPHOLE, reason("mozilla.cloudflare-dns.com"))
        assertEquals(BlockReason.LOOPHOLE, reason("use-application-dns.net"))
        assertFalse(blocked("dns.google", all.copy(closeLoopholes = false)))
    }

    @Test fun safeSearchRewritesSearchEnginesToTheirFilteredHosts() {
        assertEquals(Decision.Rewrite("forcesafesearch.google.com"), decide("www.google.com", all))
        assertEquals(Decision.Rewrite("forcesafesearch.google.com"), decide("google.co.uk", all))
        assertEquals(Decision.Rewrite("strict.bing.com"), decide("www.bing.com", all))
        assertEquals(Decision.Rewrite("safe.duckduckgo.com"), decide("duckduckgo.com", all))
        assertEquals(Decision.Rewrite("restrictmoderate.youtube.com"), decide("www.youtube.com", all))
        assertEquals(Decision.Allow, decide("www.google.com", all.copy(safeSearch = false, youtubeRestricted = false)))
        assertEquals(Decision.Allow, decide("www.youtube.com", all.copy(youtubeRestricted = false)))
        assertEquals(Decision.Rewrite("restrictmoderate.youtube.com"), decide("www.youtube.com", all.copy(safeSearch = false)))
        assertEquals(Decision.Allow, decide("www.google.com", all.copy(safeSearch = false)))
        assertEquals(Decision.Allow, decide("mail.google.com", all))              // only search hosts are rewritten
        assertEquals(Decision.Allow, decide("google.evil.com", all))
    }

    @Test fun emptyNamesAreLeftAlone() {
        assertEquals(Decision.Allow, decide("", all))
        assertEquals(Decision.Allow, decide(".", all))
    }

    @Test fun listsAreLowercaseAndFree_OfDuplicatesAndMistakes() {
        listOf(ADULT_DOMAINS, GAMBLING_DOMAINS, DOH_HOSTS, ALWAYS_ALLOWED).forEach { set ->
            set.forEach { n ->
                assertEquals(n, n.lowercase()); assertTrue("$n has no dot", '.' in n); assertEquals(n, normalizeDomain(n))
            }
        }
        // Nothing the app depends on may be on a block list.
        ALWAYS_ALLOWED.forEach { a ->
            assertFalse("$a is blocked", ADULT_DOMAINS.any { it == a || a.endsWith(".$it") } || GAMBLING_DOMAINS.any { it == a || a.endsWith(".$it") })
        }
    }
}
