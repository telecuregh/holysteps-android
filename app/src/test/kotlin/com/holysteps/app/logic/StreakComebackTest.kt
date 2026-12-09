package com.holysteps.app.logic

import com.holysteps.app.data.StreakComeback
import com.holysteps.app.data.StreakComeback.Record
import org.junit.Assert.*
import org.junit.Test

class StreakComebackTest {

    @Test fun parseAndSerializeRoundTrip() {
        val r = Record(30, "2026-11-10", "2026-08-01")
        assertEquals(r, StreakComeback.parse(StreakComeback.serialize(r)))
        assertEquals(Record(), StreakComeback.parse(null))
        assertEquals(Record(), StreakComeback.parse(""))
        assertEquals(Record(), StreakComeback.parse("garbage"))
        // An open comeback without a valid start day can't be timed, so it isn't open; the cooldown day survives.
        assertEquals(Record(0, "", "2026-08-01"), StreakComeback.parse("30|nope|2026-08-01"))
        assertEquals(Record(0, "", ""), StreakComeback.parse("-5||"))
    }

    @Test fun longStreakBreakingOpensAComeback() {
        val o = StreakComeback.onBump(Record(), before = 30, after = 1, broke = true, today = "2026-11-10", gap = 4)
        assertEquals(Record(30, "2026-11-10", ""), o.record)
        assertEquals(1, o.streak)
        assertEquals(30, o.started)
        assertEquals(0, o.restoredFrom)
    }

    @Test fun shortStreakBreakingOpensNothing() {
        val o = StreakComeback.onBump(Record(), before = StreakComeback.MIN_LOST - 1, after = 1, broke = true, today = "2026-11-10", gap = 3)
        assertEquals(0, o.record.lost)
        assertEquals(0, o.started)
        assertEquals(1, o.streak)
    }

    @Test fun awayTooLongOpensNothing() {
        // A week of missed days is the most a comeback covers (gap 8 = 7 days missed).
        assertEquals(30, StreakComeback.onBump(Record(), 30, 1, broke = true, today = "2026-11-10", gap = 8).started)
        val o = StreakComeback.onBump(Record(), 30, 1, broke = true, today = "2026-11-10", gap = 9)
        assertEquals(0, o.started)
        assertEquals(0, o.record.lost)
        assertTrue(StreakComeback.awayShortEnough(2) && StreakComeback.awayShortEnough(8))
        assertFalse(StreakComeback.awayShortEnough(1) || StreakComeback.awayShortEnough(9) || StreakComeback.awayShortEnough(-1))
        // The preview stops once it's too late, and on the last day says so.
        assertNull(StreakComeback.pending(Record(), 30, 0, false, false, "2026-11-13", gap = 9))
        assertEquals("2026-11-13", StreakComeback.pending(Record(), 30, 0, false, false, "2026-11-13", gap = 8)!!.deadline)
    }

    @Test fun threeDaysInARowWinsTheStreakBack() {
        var rec = StreakComeback.onBump(Record(), 30, 1, broke = true, today = "2026-11-10", gap = 3).record
        val day2 = StreakComeback.onBump(rec, 1, 2, broke = false, today = "2026-11-11", gap = 1)
        assertEquals(2, day2.streak)
        assertEquals(0, day2.restoredFrom)
        rec = day2.record
        val day3 = StreakComeback.onBump(rec, 2, 3, broke = false, today = "2026-11-12", gap = 1)
        assertEquals(33, day3.streak)
        assertEquals(30, day3.restoredFrom)
        assertEquals(Record(0, "", "2026-11-12"), day3.record)
    }

    @Test fun finishingOnTheLastDayOfTheWindowCounts() {
        val rec = Record(20, "2026-11-01", "")
        val last = "2026-11-10"   // day 10 of the window (elapsed 9)
        val o = StreakComeback.onBump(rec, 2, 3, broke = false, today = last, gap = 1)
        assertEquals(23, o.streak)
        assertEquals(20, o.restoredFrom)
    }

    @Test fun windowPassingClosesTheComeback() {
        val rec = Record(20, "2026-11-01", "")
        val o = StreakComeback.onBump(rec, 2, 3, broke = false, today = "2026-11-11", gap = 1)   // elapsed 10
        assertEquals(3, o.streak)
        assertEquals(0, o.restoredFrom)
        assertEquals(0, o.record.lost)
    }

    @Test fun breakingAgainDuringAComebackEndsIt() {
        val rec = Record(40, "2026-11-01", "")
        val o = StreakComeback.onBump(rec, 2, 1, broke = true, today = "2026-11-05", gap = 3)
        assertEquals(0, o.record.lost)
        assertEquals(0, o.started)
        assertEquals(1, o.streak)
    }

    @Test fun cooldownBlocksASecondComebackSoon() {
        val used = Record(0, "", "2026-10-01")
        val soon = StreakComeback.onBump(used, 25, 1, broke = true, today = "2026-11-10", gap = 3)   // 40 days later
        assertEquals(0, soon.record.lost)
        assertEquals("2026-10-01", soon.record.lastUsed)
        val later = StreakComeback.onBump(used, 25, 1, broke = true, today = "2026-11-30", gap = 3)  // 60 days later
        assertEquals(25, later.record.lost)
        assertEquals(25, later.started)
    }

    @Test fun clockMovingBackClosesAnOpenComeback() {
        val rec = Record(20, "2026-11-10", "")
        val o = StreakComeback.onBump(rec, 1, 2, broke = false, today = "2026-11-08", gap = 1)
        assertEquals(2, o.streak)
        assertEquals(0, o.record.lost)
    }

    @Test fun pendingPreviewBeforeComingBack() {
        val p = StreakComeback.pending(Record(), stored = 30, displayed = 0, doneToday = false, savable = false, today = "2026-11-13", gap = 3)
        assertNotNull(p)
        assertEquals(30, p!!.lost)
        assertEquals(0, p.done)
        assertEquals(3, p.left)
        assertEquals("2026-11-18", p.deadline)   // the last day to come back: 7 missed days at most
    }

    @Test fun noPreviewWhenTheStreakCanStillBeSavedOrIsShort() {
        assertNull(StreakComeback.pending(Record(), 30, 0, false, savable = true, today = "2026-11-13", gap = 2))
        assertNull(StreakComeback.pending(Record(), StreakComeback.MIN_LOST - 1, 0, false, false, "2026-11-13", 3))
        assertNull(StreakComeback.pending(Record(0, "", "2026-11-01"), 30, 0, false, false, "2026-11-13", 3))   // cooldown
    }

    @Test fun pendingOnTheWayBack() {
        val rec = Record(30, "2026-11-10", "")
        val p = StreakComeback.pending(rec, stored = 2, displayed = 2, doneToday = true, savable = false, today = "2026-11-11", gap = 0)
        assertEquals(StreakComeback.Pending(30, 2, "2026-11-19", true), p)
        assertEquals(1, p!!.left)
    }

    @Test fun pendingHiddenWhenItCanNoLongerFinishInTime() {
        val rec = Record(30, "2026-11-01", "")
        // Day 1 done on Nov 9 (elapsed 8): two more days would end on Nov 11, past the Nov 10 deadline.
        assertNull(StreakComeback.pending(rec, 1, 1, doneToday = true, savable = false, today = "2026-11-09", gap = 0))
        // Day 2 done yesterday, today is the last day: still possible.
        assertNotNull(StreakComeback.pending(rec, 2, 2, doneToday = false, savable = false, today = "2026-11-10", gap = 1))
        // Already won back (3+ days): nothing to show.
        assertNull(StreakComeback.pending(rec, 3, 3, doneToday = true, savable = false, today = "2026-11-03", gap = 0))
    }

    @Test fun dayLabelIsUsStyle() {
        assertEquals("Nov 22", StreakComeback.dayLabel("2026-11-22"))
        assertEquals("Jan 1", StreakComeback.dayLabel("2027-01-01"))
        assertEquals("bad", StreakComeback.dayLabel("bad"))
    }
}
