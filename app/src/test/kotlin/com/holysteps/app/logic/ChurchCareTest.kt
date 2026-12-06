package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** The church features in data/ChurchCare.kt. */
class ChurchCareTest {
    private val day = 86_400_000L

    // ── Sermon to week ──

    @Test fun sermonBecomesFiveMomentsFromWhatWasPosted() {
        val m = SundayToWeek.moments("Walking in the light", "John 8:12; 1 John 1:5-7", "1. God is light\n- We walk with Him\n• We walk with each other")
        assertEquals(5, m.size)
        assertEquals("John 8:12", m[0].passage)
        assertTrue(m[1].body.contains("God is light"))
        assertTrue(m[2].body.contains("We walk with Him"))
        assertTrue(m[3].body.contains("We walk with each other"))
        assertTrue(m[4].body.contains("Walking in the light"))
    }

    @Test fun sermonWithNoOutlineOrPassagesStillHasAWeek() {
        val m = SundayToWeek.moments("Hope", "", "")
        assertEquals(5, m.size)
        assertTrue(m.all { it.body.isNotBlank() })
    }

    @Test fun sermonWeekRunsMondayToFriday() {
        // Sunday 2026-11-15: Monday is day 0, Friday day 4, Saturday and Sunday are outside the week.
        assertEquals(-1, SundayToWeek.dayIndex("2026-11-15", "2026-11-15"))
        assertEquals(0, SundayToWeek.dayIndex("2026-11-15", "2026-11-16"))
        assertEquals(4, SundayToWeek.dayIndex("2026-11-15", "2026-11-20"))
        assertEquals(-1, SundayToWeek.dayIndex("2026-11-15", "2026-11-21"))
    }

    @Test fun daysDoneAreBitsAndTotalsCountPeopleNotNames() {
        var bits = 0
        bits = SundayToWeek.withDone(bits, 0); bits = SundayToWeek.withDone(bits, 2)
        assertTrue(SundayToWeek.isDone(bits, 0)); assertFalse(SundayToWeek.isDone(bits, 1)); assertEquals(2, SundayToWeek.doneCount(bits))
        val members = listOf(ChurchMemberDoc(sermonId = "s1", sermonDays = 1), ChurchMemberDoc(sermonId = "s1", sermonDays = 3), ChurchMemberDoc(sermonId = "old", sermonDays = 31))
        assertArrayEquals(intArrayOf(2, 1, 0, 0, 0), SundayToWeek.totals(members, "s1"))
    }

    // ── Forty-day season ──

    @Test fun groupsAreAboutFiveAndTheSameOnEveryPhone() {
        val uids = (1..12).map { "u$it" }
        val g = ChurchSeason.groups(uids, "2026-11-01")
        assertEquals(g, ChurchSeason.groups(uids.reversed(), "2026-11-01"))
        assertEquals(12, g.sumOf { it.size })
        assertTrue(g.all { it.size in 3..7 })
        // A tail of one or two joins the group before it.
        assertEquals(1, ChurchSeason.groups(listOf("a", "b", "c", "d", "e", "f"), "2026-11-01").size)
    }

    @Test fun groupTotalsCountOnlyThisSeason() {
        val groups = listOf(listOf("a", "b"))
        val members = mapOf("a" to ChurchMemberDoc(challengeKey = "2026-11-01", challengeSteps = 1000), "b" to ChurchMemberDoc(challengeKey = "2026-10-01", challengeSteps = 5000))
        assertEquals(listOf(1000L), ChurchSeason.groupTotals(groups, members, "2026-11-01"))
    }

    // ── Check on me ──

    @Test fun onlyOptedInAndQuietForTwoWeeksAndNotYetCalled() {
        val today = "2026-11-30"
        assertTrue(ChurchQuiet.mightCall(ChurchCareDoc(optIn = true, lastActive = "2026-11-10"), today))
        assertFalse(ChurchQuiet.mightCall(ChurchCareDoc(optIn = false, lastActive = "2026-11-01"), today))
        assertFalse(ChurchQuiet.mightCall(ChurchCareDoc(optIn = true, lastActive = "2026-11-20"), today))
        // Reached out after they went quiet: not flagged again until they come back and go quiet once more.
        assertFalse(ChurchQuiet.mightCall(ChurchCareDoc(optIn = true, lastActive = "2026-11-10", checkedAt = "2026-11-25"), today))
        assertTrue(ChurchQuiet.mightCall(ChurchCareDoc(optIn = true, lastActive = "2026-11-10", checkedAt = "2026-11-01"), today))
    }

    // ── Care buddies ──

    @Test fun buddiesCountWeeksTalkedAndEndAfterTwelve() {
        val b = CareBuddyDoc(aUid = "a", aName = "Ann", bUid = "b", bName = "Ben", startDate = "2026-11-01")
        assertEquals("Ben", b.otherName("a"))
        assertFalse(CareBuddies.talkedThisWeek(b, "2026-11-03"))
        val talked = b.copy(callWeeks = CareBuddies.markTalked(b, "2026-11-03"))
        assertTrue(CareBuddies.talkedThisWeek(talked, "2026-11-05"))
        assertFalse(CareBuddies.talkedThisWeek(talked, "2026-11-09"))
        assertEquals(1, CareBuddies.weeksTalked(talked))
        assertFalse(CareBuddies.isOver(b, "2027-01-23"))
        assertTrue(CareBuddies.isOver(b, "2027-01-24"))
    }

    @Test fun unpairedLeavesOutPeopleInARunningPairing() {
        val members = listOf("a", "b", "c").map { it to ChurchMemberDoc(displayName = it) }
        val pairs = listOf("p" to CareBuddyDoc(aUid = "a", bUid = "b", startDate = "2026-11-01"))
        assertEquals(listOf("c"), CareBuddies.unpaired(members, pairs, "2026-11-10").map { it.first })
        assertEquals(3, CareBuddies.unpaired(members, pairs, "2027-03-01").size)
    }

    // ── A new member's first six months ──

    @Test fun onTrackFollowsTheDaysSinceJoining() {
        val now = 1_800_000_000_000L
        val tenDays = ChurchMemberDoc(joinedAt = now - 10 * day)
        val twentyDays = ChurchMemberDoc(joinedAt = now - 20 * day)
        assertTrue(NewcomerPath.onTrack(tenDays, now))
        assertFalse(NewcomerPath.onTrack(twentyDays, now))
        assertTrue(NewcomerPath.onTrack(twentyDays.copy(path = NewcomerPath.GROUP), now))
        assertFalse(NewcomerPath.isNew(ChurchMemberDoc(joinedAt = now - 200 * day), now))
        assertEquals(2 to 1, NewcomerPath.summary(listOf(tenDays, twentyDays, ChurchMemberDoc(joinedAt = now - 300 * day)), now))
    }

    // ── Prayer map ──

    @Test fun prayerWalkLeavesOutItsStartAndEnd() {
        val c = ChurchCenter(40.0, -74.0)
        // A straight walk north from the church: about 1.1 km in 100 m steps.
        val route = (0..11).map { RoutePoint(40.0 + it * 0.0009, -74.0) }
        val squares = PrayerMap.squaresOf(c, route)
        assertTrue(squares.isNotEmpty())
        // The church's own square (where the walk began) is inside the first 250 m and left out.
        val start = PrayerMap.id(PrayerMap.square(c, 40.0, -74.0)!!)
        assertFalse(start in squares)
        // A short walk shows nothing at all.
        assertTrue(PrayerMap.squaresOf(c, route.take(4)).isEmpty())
    }

    @Test fun squaresStayOnTheMap() {
        val c = ChurchCenter(40.0, -74.0)
        assertNull(PrayerMap.square(c, 40.5, -74.0))
        val sq = PrayerMap.square(c, 40.0, -74.0)!!
        assertEquals(sq, PrayerMap.parse(PrayerMap.id(sq)))
        assertNull(PrayerMap.parse("99_1"))
        assertNull(PrayerMap.parse("a_b"))
    }

    // ── Pastor care ──

    @Test fun pastorCheckInsStayOnePerDayAndNoticeRunningLow() {
        var raw = PastorCare.add(null, "2026-11-01", 2)
        raw = PastorCare.add(raw, "2026-11-01", 0)
        assertEquals(listOf("2026-11-01" to 0), PastorCare.parse(raw))
        raw = PastorCare.add(raw, "2026-11-08", 2); raw = PastorCare.add(raw, "2026-11-15", 2); raw = PastorCare.add(raw, "2026-11-22", 2)
        assertTrue(PastorCare.runningLow(PastorCare.parse(raw)))
        assertTrue(PastorCare.answeredThisWeek(PastorCare.parse(raw), "2026-11-16"))
        assertFalse(PastorCare.answeredThisWeek(PastorCare.parse(raw), "2026-11-23"))
    }
}
