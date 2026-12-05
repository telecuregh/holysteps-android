package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Taking back a mistaken tap puts back exactly what the tap changed. */
class UndoTest {
    private val today = "2026-12-05"

    // ── Prayer tiles ──
    @Test fun unmarkingTheOnlyPrayerRestoresTheStreakAndAllPoints() {
        var r = PrayerUndo.Record(today, bumped = true, prevStreak = 6, prevLast = "2026-12-04", prevComeback = "0||", prevShields = 1, streakPts = 50)
        r = PrayerUndo.marked(r, 0, 10, 0)
        val u = PrayerUndo.unmark(r, 0, stillDone = 0)
        assertTrue(u.restoreStreak)
        assertEquals(60, u.points)          // its 10 + the milestone bonus it paid
        assertFalse(u.record.bumped)
        assertTrue(u.record.order.isEmpty())
    }

    @Test fun unmarkingOneOfSeveralKeepsTheStreakButTakesTheAllFourBonus() {
        var r = PrayerUndo.Record(today, bumped = true, prevStreak = 6, prevLast = "2026-12-04", streakPts = 0)
        r = PrayerUndo.marked(r, 0, 10, 0)
        r = PrayerUndo.marked(r, 1, 10, 0)
        r = PrayerUndo.marked(r, 2, 10, 0)
        r = PrayerUndo.marked(r, 3, 10, 20)
        val u = PrayerUndo.unmark(r, 1, stillDone = 3)
        assertFalse(u.restoreStreak)
        assertEquals(30, u.points)
        assertEquals(listOf(0, 2, 3), u.record.order)
        // Another un-mark no longer takes the bonus a second time.
        assertEquals(10, PrayerUndo.unmark(u.record, 3, stillDone = 2).points)
    }

    @Test fun aSeasonDayPrayedTodayKeepsTheStreak() {
        val r = PrayerUndo.marked(PrayerUndo.Record(today, bumped = true, prevStreak = 2), 0, 10, 0)
        assertFalse(PrayerUndo.unmark(r, 0, stillDone = 0, otherPrayedToday = true).restoreStreak)
    }

    @Test fun recordRoundTripsAndOnlyCountsToday() {
        val r = PrayerUndo.marked(PrayerUndo.Record(today, true, 4, "2026-12-04", "14|2026-11-01|", 2, true, 25), 2, 10, 0)
        assertEquals(r, PrayerUndo.parse(PrayerUndo.serialize(r)))
        assertEquals(PrayerUndo.Record("2026-12-06"), PrayerUndo.today(PrayerUndo.serialize(r), "2026-12-06"))
        assertNull(PrayerUndo.parse("junk"))
        // A mark made before this update: only its usual 10 points come back, the streak stays.
        val u = PrayerUndo.unmark(PrayerUndo.Record(today), 1, stillDone = 0)
        assertEquals(10, u.points); assertFalse(u.restoreStreak)
    }

    // ── Undo stack ──
    @Test fun undoStackPopsTheNewestMatchAndForgetsOtherDays() {
        var raw = UndoStack.push(null, today, "a,1")
        raw = UndoStack.push(raw, today, "b,2")
        raw = UndoStack.push(raw, today, "a,3")
        val (rest, e) = UndoStack.pop(raw, today) { it.startsWith("a,") }
        assertEquals("a,3", e)
        assertEquals(listOf("a,1", "b,2"), UndoStack.entries(rest, today))
        assertTrue(UndoStack.entries(raw, "2026-12-06").isEmpty())
        assertNull(UndoStack.pop(raw, "2026-12-06").second)
        assertEquals(listOf("x,y-z"), UndoStack.entries(UndoStack.push(null, today, "x;y~z"), today))
    }

    @Test fun manualWalkRecordRoundTrips() {
        val w = ManualWalkUndo(3000, 20, true, 4, "2026-12-04", "14|2026-11-01|", 1, "exodus")
        assertEquals(w, ManualWalkUndo.parse(w.serialize()))
        assertNull(ManualWalkUndo.parse("1,2"))
    }

    // ── Daily award caps ──
    @Test fun aTakenBackAwardFreesTodaysSlot() {
        val one = takeDailyAward("", today, "prayer_tap", 5)!!
        val two = takeDailyAward(one, today, "prayer_tap", 5)!!
        assertEquals(mapOf("prayer_tap" to 1), parseAwardCounts(returnDailyAward(two, today, "prayer_tap")!!, today))
        assertTrue(parseAwardCounts(returnDailyAward(one, today, "prayer_tap")!!, today).isEmpty())
        assertNull(returnDailyAward(one, today, "other"))
        assertNull(returnDailyAward(one, "2026-12-06", "prayer_tap"))
    }

    // ── Medicine ──
    @Test fun undoTakesBackOnlyTheLatestDoseOfThatMedicineToday() {
        val list = listOf(
            HealthHelper.Taken("a", today, 480), HealthHelper.Taken("a", today, 1200), HealthHelper.Taken("b", today, 1300),
            HealthHelper.Taken("a", "2026-12-04", 1300),
        )
        val after = HealthHelper.withoutLastTaken(list, "a", today)
        assertEquals(listOf(list[0], list[2], list[3]), after)
        assertEquals(list, HealthHelper.withoutLastTaken(list, "c", today))
    }

    // ── Freedom ──
    @Test fun undoingASlipPutsTheRunCheckInAndLogBack() {
        val st = FreedomStruggle(id = "s", kind = FreedomKind.values().first(), createdMs = 0L, streakStartMs = 1_000L)
        val before = FreedomState(struggles = listOf(st), activeId = "s",
            checkIns = listOf(FreedomCheckIn(today, "s", DayStatus.HELD)),
            urges = listOf(UrgeLog(500L, "s", 3, emptySet(), UrgeOutcome.RODE_IT_OUT)))
        val now = 9_000_000L
        val after = before.withStruggle(st.slipped(now)).withCheckIn(FreedomCheckIn(today, "s", DayStatus.SLIPPED))
            .withUrge(UrgeLog(now, "s", 0, emptySet(), UrgeOutcome.SLIPPED))
        val undone = after.undoSlip(before, "s", today, now)
        assertEquals(before.struggles, undone.struggles)
        assertEquals(before.checkIns, undone.checkIns)
        assertEquals(before.urges, undone.urges)
        assertEquals(emptyList<UrgeLog>(), before.withoutUrge(500L, "s").urges)
    }
}
