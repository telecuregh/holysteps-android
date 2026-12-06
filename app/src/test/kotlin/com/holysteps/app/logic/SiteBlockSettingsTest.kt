package com.holysteps.app.logic

import com.holysteps.app.blocker.*
import com.holysteps.app.data.FreedomState
import com.holysteps.app.data.toJson
import com.holysteps.app.data.parseFreedomState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.Assert.assertNotNull
import org.json.JSONObject

class SiteBlockSettingsTest {
    private val t0 = 1_700_000_000_000L
    private val min = 60_000L
    private val on = BlockSettings(enabled = true, delayMin = 10)

    private fun BlockSettings.applied(e: BlockEdit, now: Long = t0): BlockSettings = (request(e, now) as EditResult.Applied).settings

    @Test fun typedNamesAreCleanedUp() {
        assertEquals("example.com", normalizeDomain("https://www.Example.com/page?x=1#top"))
        assertEquals("example.com", normalizeDomain("  EXAMPLE.com:8080 "))
        assertEquals("sub.example.co.uk", normalizeDomain("http://user:pw@sub.example.co.uk/"))
        assertEquals("xn--bcher-kva.example", normalizeDomain("bücher.example"))
        assertEquals("example.com", normalizeDomain("example.com."))
    }

    @Test fun thingsThatAreNotSiteNamesAreRefused() {
        listOf("", "   ", "localhost", "example", "192.168.1.1", "[::1]", "-bad.com", "bad-.com", "a..com", "exa mple.com",
            "a".repeat(64) + ".com", "https://", "x.1", "exam_ple.com", "http://[2001:db8::1]/").forEach {
            assertNull("'$it' should be refused", normalizeDomain(it))
        }
    }

    @Test fun strengtheningChangesApplyAtOnce() {
        val s = on.copy(adult = false, gambling = false, delayMin = 10)
        assertTrue(s.applied(BlockEdit.Flag(BlockFlag.ADULT, true)).adult)
        assertTrue("reddit.com" in s.applied(BlockEdit.AddCustom("reddit.com")).custom)
        assertEquals(60, s.applied(BlockEdit.Delay(60)).delayMin)
        assertEquals(ResolverChoice.FAMILY, s.copy(resolver = ResolverChoice.NETWORK).applied(BlockEdit.Resolver(ResolverChoice.FAMILY)).resolver)
        assertFalse("x.com" in s.copy(allowed = setOf("x.com")).applied(BlockEdit.RemoveAllowed("x.com")).allowed)
    }

    @Test fun weakeningChangesWaitAndThenNeedConfirming() {
        val r = on.request(BlockEdit.Flag(BlockFlag.ADULT, false), t0) as EditResult.Waiting
        assertTrue("still on while it waits", r.settings.adult)
        assertEquals(t0 + 10 * min, r.change.readyMs)
        assertEquals(t0 + 40 * min, r.change.expiresMs)
        // Too early.
        val early = r.settings.confirmPending(t0 + 9 * min)
        assertTrue(early is EditResult.Refused); assertTrue(early.settings.adult); assertNotNull(early.settings.pending)
        // Ready.
        val done = r.settings.confirmPending(t0 + 10 * min) as EditResult.Applied
        assertFalse(done.settings.adult); assertNull(done.settings.pending)
    }

    @Test fun aWaitingChangeExpiresIfNotConfirmedInTime() {
        val r = on.request(BlockEdit.Master(false), t0) as EditResult.Waiting
        val late = r.settings.confirmPending(t0 + 41 * min)
        assertTrue(late is EditResult.Refused)
        assertNull(late.settings.pending)
        assertTrue("the filter stays on", late.settings.enabled)
        assertNull(r.settings.expire(t0 + 41 * min).pending)
        assertNotNull(r.settings.expire(t0 + 30 * min).pending)
    }

    @Test fun onlyOneWeakeningChangeCanWaitAtATime() {
        val first = on.request(BlockEdit.Flag(BlockFlag.ADULT, false), t0) as EditResult.Waiting
        val second = first.settings.request(BlockEdit.Flag(BlockFlag.SAFE_SEARCH, false), t0 + min)
        assertTrue(second is EditResult.Refused)
        // A stronger change is still welcome while one waits.
        assertTrue(first.settings.request(BlockEdit.Flag(BlockFlag.GAMBLING, true), t0 + min) is EditResult.Applied)
        // Once the first one expires, a new one can start.
        assertTrue(first.settings.request(BlockEdit.Flag(BlockFlag.SAFE_SEARCH, false), t0 + 41 * min) is EditResult.Waiting)
    }

    @Test fun cancelDropsTheWaitingChange() {
        val first = on.request(BlockEdit.Master(false), t0) as EditResult.Waiting
        val cancelled = first.settings.cancelPending()
        assertNull(cancelled.pending); assertTrue(cancelled.enabled)
    }

    @Test fun everythingAppliesAtOnceWhileTheFilterIsOff() {
        val off = BlockSettings(enabled = false, custom = setOf("a.com"))
        assertTrue(off.request(BlockEdit.RemoveCustom("a.com"), t0) is EditResult.Applied)
        assertTrue(off.request(BlockEdit.Delay(5), t0) is EditResult.Applied)
        assertTrue(off.request(BlockEdit.AddAllowed("b.com"), t0) is EditResult.Applied)
    }

    @Test fun eachKindOfWeakeningIsCaught() {
        val s = on.copy(custom = setOf("a.com"), allowed = setOf("ok.com"), delayMin = 30, resolver = ResolverChoice.FAMILY)
        assertTrue(s.weakens(BlockEdit.Master(false)))
        assertTrue(s.weakens(BlockEdit.Flag(BlockFlag.LOOPHOLES, false)))
        assertTrue(s.weakens(BlockEdit.RemoveCustom("a.com")))
        assertTrue(s.weakens(BlockEdit.AddAllowed("new.com")))
        assertTrue(s.weakens(BlockEdit.Delay(10)))
        assertTrue(s.weakens(BlockEdit.Resolver(ResolverChoice.CLOUDFLARE)))
        assertTrue(s.weakens(BlockEdit.Resolver(ResolverChoice.NETWORK)))
        assertFalse(s.weakens(BlockEdit.Flag(BlockFlag.GAMBLING, true)))
        assertFalse(s.weakens(BlockEdit.Flag(BlockFlag.GAMBLING, false)))        // already off: nothing to weaken
        assertFalse(s.weakens(BlockEdit.AddCustom("b.com")))
        assertFalse(s.weakens(BlockEdit.RemoveAllowed("ok.com")))
        assertFalse(s.weakens(BlockEdit.Delay(60)))
    }

    @Test fun addingToOneListTakesTheNameOffTheOther() {
        val s = on.copy(custom = setOf("a.com"), allowed = setOf("b.com"))
        val allowedNow = s.request(BlockEdit.AddAllowed("a.com"), t0) as EditResult.Waiting
        assertTrue("stays blocked until the wait is over", "a.com" in allowedNow.settings.custom)
        val done = allowedNow.settings.confirmPending(t0 + 10 * min).settings
        assertTrue("a.com" in done.allowed); assertFalse("a.com" in done.custom)
        val blockedNow = s.applied(BlockEdit.AddCustom("b.com"))
        assertTrue("b.com" in blockedNow.custom); assertFalse("b.com" in blockedNow.allowed)
    }

    @Test fun duplicatesLimitsAndBadChoicesAreRefused() {
        val s = on.copy(custom = setOf("a.com"))
        assertTrue(s.request(BlockEdit.AddCustom("a.com"), t0) is EditResult.Refused)
        assertTrue(s.request(BlockEdit.RemoveCustom("zzz.com"), t0) is EditResult.Refused)
        assertTrue(s.request(BlockEdit.Delay(7), t0) is EditResult.Refused)
        assertTrue(s.request(BlockEdit.Delay(s.delayMin), t0) is EditResult.Refused)
        val full = on.copy(custom = (1..MAX_CUSTOM).map { "site$it.com" }.toSet())
        assertTrue(full.request(BlockEdit.AddCustom("one-more.com"), t0) is EditResult.Refused)
    }

    @Test fun theAppsOwnServicesCannotBeBlocked() {
        assertTrue(on.request(BlockEdit.AddCustom("holysteps.org"), t0) is EditResult.Refused)
        assertTrue(on.request(BlockEdit.AddCustom("firestore.googleapis.com"), t0) is EditResult.Refused)
        val loaded = parseBlockSettings(JSONObject("""{"custom":["getonthejob.com","ok.com"]}"""))
        assertEquals(setOf("ok.com"), loaded.custom)
    }

    @Test fun turningTheFilterBackOnClearsARevokedFlag() {
        val s = on.markRevoked(t0)
        assertTrue(s.revoked); assertEquals(t0, s.revokedMs)
        val again = s.applied(BlockEdit.Master(true))
        assertFalse(again.revoked)
        assertFalse(BlockSettings(enabled = false).markRevoked(t0).revoked)       // nothing to revoke if it was never on
    }

    @Test fun recentBlocksAreKeptNewestFirstAndCapped() {
        var s = on
        s = s.addHits(listOf(BlockedHit("a.com", BlockReason.ADULT, t0), BlockedHit("b.com", BlockReason.CUSTOM, t0 + min)))
        assertEquals(listOf("b.com", "a.com"), s.log.map { it.name })
        assertEquals(2L, s.blockedTotal)
        s = s.addHits((1..40).map { BlockedHit("s$it.com", BlockReason.GAMBLING, t0 + (10 + it) * min) })
        assertEquals(MAX_LOG, s.log.size)
        assertEquals(42L, s.blockedTotal)
        assertEquals("s40.com", s.log.first().name)
        assertTrue(s.clearLog().log.isEmpty())
        assertEquals(42L, s.clearLog().blockedTotal)
    }

    @Test fun settingsSurviveSavingAndLoading() {
        val pending = PendingChange(BlockEdit.Flag(BlockFlag.ADULT, false), t0, t0 + 10 * min, t0 + 40 * min)
        val s = BlockSettings(
            enabled = true, adult = true, gambling = true, safeSearch = false, youtubeRestricted = true, closeLoopholes = false,
            custom = setOf("a.com", "b.org"), allowed = setOf("c.net"), resolver = ResolverChoice.CLOUDFLARE, delayMin = 60,
            pending = pending, log = listOf(BlockedHit("x.com", BlockReason.ADULT, t0)), blockedTotal = 7, revoked = true, revokedMs = t0
        )
        val back = parseBlockSettings(JSONObject(s.toJson().toString()))
        assertEquals(s, back)
        val viaState = parseFreedomState(FreedomState(block = s).toJson())
        assertEquals(s, viaState.block)
    }

    @Test fun everyKindOfWaitingChangeSurvivesSaving() {
        listOf(
            BlockEdit.Master(false), BlockEdit.Flag(BlockFlag.YOUTUBE, false), BlockEdit.RemoveCustom("a.com"),
            BlockEdit.AddAllowed("a.com"), BlockEdit.Delay(5), BlockEdit.Resolver(ResolverChoice.NETWORK),
            BlockEdit.AddCustom("z.com"), BlockEdit.RemoveAllowed("z.com")
        ).forEach { e ->
            val s = on.copy(pending = PendingChange(e, t0, t0 + min, t0 + 2 * min))
            assertEquals(e, parseBlockSettings(JSONObject(s.toJson().toString())).pending?.edit)
        }
    }

    @Test fun damagedOrMissingSettingsFallBackToSafeDefaults() {
        assertEquals(BlockSettings(), parseBlockSettings(null))
        val odd = JSONObject("""{"on":true,"delay":3,"resolver":"NOPE","custom":["not a site","ok.com","192.168.0.1"],"pending":{"edit":{"k":"zzz"}},"log":[{"n":"a","r":"???","t":1}]}""")
        val s = parseBlockSettings(odd)
        assertTrue(s.enabled)
        assertEquals(DEFAULT_DELAY_MIN, s.delayMin)
        assertEquals(ResolverChoice.FAMILY, s.resolver)
        assertEquals(setOf("ok.com"), s.custom)
        assertNull(s.pending)
        assertTrue(s.log.isEmpty())
    }

    @Test fun waitingTimesAreShownInPlainWords() {
        assertEquals("a minute", minutesLeft(30_000))
        assertEquals("9 minutes", minutesLeft(9 * min - 1))
        assertEquals("1 h 30 min", minutesLeft(90 * min))
    }
}
