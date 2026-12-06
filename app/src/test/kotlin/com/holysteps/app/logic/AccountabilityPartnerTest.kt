package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class AccountabilityPartnerTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now = 1_800_000_000_000L

    private fun struggle(id: String = "s1", kind: FreedomKind = FreedomKind.GAMBLING, freeDays: Long = 12, runs: List<FreedomRun> = emptyList()) =
        FreedomStruggle(id, kind, createdMs = now - 100 * DAY_MS, streakStartMs = now - freeDays * DAY_MS, pastRuns = runs)

    private fun state(vararg s: FreedomStruggle, checkIns: List<FreedomCheckIn> = emptyList(), link: PartnerLink? = null) =
        FreedomState(struggles = s.toList(), activeId = s.first().id, checkIns = checkIns, partner = link)

    @Test fun nothingIsSharedUntilEachItemIsSwitchedOn() {
        val fs = state(struggle(), checkIns = listOf(FreedomCheckIn("2027-01-14", "s1", DayStatus.FREE)))
        val off = partnerShareFields(fs, PartnerLink("p", myName = "Sam", struggleId = "s1"), now)
        assertEquals(setOf("displayName", "updatedAt"), off.keys)
        assertEquals("Sam", off["displayName"])

        val streak = partnerShareFields(fs, PartnerLink("p", myName = "Sam", struggleId = "s1", shareStreak = true), now)
        assertEquals(now - 12 * DAY_MS, streak["streakStart"])
        assertFalse("lastCheckIn" in streak)

        val both = partnerShareFields(fs, PartnerLink("p", myName = "Sam", struggleId = "s1", shareStreak = true, shareCheckIns = true), now)
        assertEquals("2027-01-14", both["lastCheckIn"])
    }

    @Test fun theStruggleItselfIsNeverInWhatIsShared() {
        val fs = state(struggle(kind = FreedomKind.PORN).copy(nickname = "Goliath", why = "my family", customName = "x"))
        val link = PartnerLink("p", myName = "Sam", struggleId = "s1", shareStreak = true, shareCheckIns = true, alertSlips = true, alertProtection = true)
        val everything = partnerShareFields(fs, link, now).toString().lowercase()
        for (secret in listOf("porn", "goliath", "my family", "gambling", "s1")) assertFalse(secret, secret in everything)
        // Only these keys can ever appear — the same list firestore.rules allows.
        assertTrue(partnerShareFields(fs, link, now).keys.all { it in setOf("displayName", "updatedAt", "streakStart", "lastCheckIn") })
    }

    @Test fun aSupporterSharesOnlyAName() {
        val fs = state(struggle())
        val link = PartnerLink("p", myName = "  ", struggleId = "", shareStreak = true, shareCheckIns = true)
        val f = partnerShareFields(fs, link, now)
        assertEquals(setOf("displayName", "updatedAt"), f.keys)
        assertEquals("Your partner", f["displayName"])
        assertFalse(link.sharesAnything)
    }

    @Test fun theNameIsTrimmedAndCapped() {
        val f = partnerShareFields(state(struggle()), PartnerLink("p", myName = "  " + "A".repeat(80)), now)
        assertEquals(PARTNER_NAME_MAX, (f["displayName"] as String).length)
    }

    @Test fun onlyChangesToWhatIsSharedCauseAWrite() {
        val link = PartnerLink("p", myName = "Sam", struggleId = "s1", shareStreak = true, shareCheckIns = true)
        val a = state(struggle(), link = link)
        val sameButLater = partnerShareContent(a, link)
        assertEquals(partnerShareContent(a, link), sameButLater)
        val checkedIn = a.copy(checkIns = listOf(FreedomCheckIn("2027-01-15", "s1", DayStatus.HELD)))
        assertTrue(partnerShareContent(a, link) != partnerShareContent(checkedIn, link))
        assertFalse("updatedAt" in partnerShareContent(a, link))
    }

    @Test fun aSlipIsNoticedOnlyForTheSharedStruggle() {
        val before = state(struggle(), struggle("s2", FreedomKind.ALCOHOL))
        val slipped = before.copy(struggles = before.struggles.map { if (it.id == "s1") it.slipped(now) else it })
        assertTrue(slipRecorded(before, slipped, "s1"))
        assertFalse(slipRecorded(before, slipped, "s2"))
        assertFalse(slipRecorded(null, slipped, "s1"))
        assertFalse(slipRecorded(before, before, "s1"))
        assertFalse(slipRecorded(before, slipped, ""))
        assertFalse(slipRecorded(before, slipped, "gone"))
    }

    @Test fun messageIdsLimitASenderToOnePerKindPerHour() {
        val h = 3_600_000L
        val t = 490_000L * h + 10 * 60_000L
        assertEquals("u1_abc123_490000", partnerMessageId("u1", "abc123", t))
        assertEquals(partnerMessageId("u1", "slip01", t), partnerMessageId("u1", "slip01", t + 40 * 60_000L))
        assertTrue(partnerMessageId("u1", "slip01", t) != partnerMessageId("u1", "slip01", t + h))
        assertTrue(partnerMessageId("u1", "slip01", t) != partnerMessageId("u1", "nudge1", t))
        assertTrue(partnerMessageId("u1", "slip01", t) != partnerMessageId("u2", "slip01", t))
    }

    @Test fun streakAndCheckInWording() {
        assertEquals(12, partnerStreakDays(now - 12 * DAY_MS - 5_000, now))
        assertEquals(0, partnerStreakDays(now + 5_000, now))
        assertEquals("today", daysAgoLabel("2027-01-15", "2027-01-15", utc))
        assertEquals("yesterday", daysAgoLabel("2027-01-14", "2027-01-15", utc))
        assertEquals("3 days ago", daysAgoLabel("2027-01-12", "2027-01-15", utc))
        assertEquals("today", daysAgoLabel("2027-01-16", "2027-01-15", utc))
        assertNull(daysAgoLabel("not a date", "2027-01-15", utc))
        assertEquals("yesterday", daysAgoLabel("2026-12-31", "2027-01-01", utc))
    }

    @Test fun agoWording() {
        assertEquals("just now", agoLabel(now - 20_000, now))
        assertEquals("just now", agoLabel(now + 5_000, now))
        assertEquals("5 min ago", agoLabel(now - 5 * 60_000, now))
        assertEquals("3 h ago", agoLabel(now - 3 * 3_600_000L, now))
        assertEquals("1 day ago", agoLabel(now - 30 * 3_600_000L, now))
        assertEquals("4 days ago", agoLabel(now - 4 * DAY_MS, now))
    }

    @Test fun unreadMeansTheirMessagesAfterTheLastOneSeen() {
        val msgs = listOf(
            PartnerMessageDoc("them", "ENCOURAGE", "hi", 300), PartnerMessageDoc("me", "ENCOURAGE", "hey", 250),
            PartnerMessageDoc("them", "NUDGE", "how are you", 200), PartnerMessageDoc("them", "ENCOURAGE", "old", 100)
        )
        assertEquals(listOf(300L), unreadFromPartner(msgs, "me", 200).map { it.createdAt })
        assertEquals(2, unreadFromPartner(msgs, "me", 150).size)
        assertTrue(unreadFromPartner(msgs, "me", 300).isEmpty())
    }

    @Test fun theLinkSurvivesTheEncryptedStorageFormat() {
        val link = PartnerLink(
            "pair9", inviteCode = "PAIR-ABC234", myName = "Sam", struggleId = "s1", shareStreak = true, shareCheckIns = false,
            alertSlips = true, alertProtection = true, seenMs = 5, notifiedMs = 7, pending = setOf(PartnerKind.SLIP, PartnerKind.PROTECTION_OFF)
        )
        val fs = state(struggle(), link = link)
        assertEquals(link, parseFreedomState(fs.toJson()).partner)
        assertNull(parseFreedomState(state(struggle()).toJson()).partner)
        // A saved file from before partners existed still opens.
        val old = org.json.JSONObject(fs.toJson()).apply { remove("partner") }.toString()
        assertNull(parseFreedomState(old).partner)
    }

    @Test fun aLinkWithoutAPairIdIsIgnoredAndUnknownKindsAreDropped() {
        val o = org.json.JSONObject(state(struggle(), link = PartnerLink("p")).toJson())
        o.getJSONObject("partner").put("pair", "")
        assertNull(parseFreedomState(o.toString()).partner)
        val o2 = org.json.JSONObject(state(struggle(), link = PartnerLink("p")).toJson())
        o2.getJSONObject("partner").put("pending", org.json.JSONArray().put("SLIP").put("MADE_UP"))
        assertEquals(setOf(PartnerKind.SLIP), parseFreedomState(o2.toString()).partner!!.pending)
    }

    @Test fun theInviteTextNamesNoStruggle() {
        val t = partnerInviteText("PAIR-ABC234").lowercase()
        assertTrue("PAIR-ABC234".lowercase() in t)
        for (word in listOf("freedom", "addict", "porn", "gambl", "alcohol", "struggle", "habit")) assertFalse(word, word in t)
    }

    @Test fun presetMessagesFitTheLimit() {
        val all = PARTNER_ENCOURAGEMENTS + listOf(PARTNER_STRUGGLING_TEXT, PARTNER_NUDGE_TEXT, PARTNER_SLIP_TEXT, PARTNER_PROTECTION_TEXT)
        assertTrue(all.all { it.length <= PARTNER_MESSAGE_MAX })
    }
}
