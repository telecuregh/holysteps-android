package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class StepCounterRulesTest {
    @Test fun firstReadingOnlySetsBaseline() {
        assertEquals(StepRead(0, 1200), readStepCounter(-1, 1200))
    }

    @Test fun normalReadingCreditsDifference() {
        assertEquals(StepRead(35, 1235), readStepCounter(1200, 1235))
        assertEquals(StepRead(0, 1200), readStepCounter(1200, 1200))
    }

    @Test fun impossibleJumpIsIgnoredButBaselineAdvances() {
        assertEquals(StepRead(0, 100_000), readStepCounter(1000, 100_000))
    }

    @Test fun staleOutOfOrderReadingNeverLowersBaseline() {
        // Two readers (the app and the walk service) can deliver readings out of order. The older, lower
        // reading must credit nothing and must NOT pull the baseline back, or the next reading double-counts.
        val afterNewer = readStepCounter(1000, 1150)       // service saw 1150 first
        assertEquals(StepRead(150, 1150), afterNewer)
        val afterStale = readStepCounter(afterNewer.newBaseline, 1145)   // app's older reading arrives late
        assertEquals(StepRead(0, 1150), afterStale)
        val next = readStepCounter(afterStale.newBaseline, 1160)
        assertEquals(10, next.delta)                         // exactly the 10 new steps, nothing repeated
    }

    @Test fun rebootCreditsStepsWalkedSinceBoot() {
        // Counter restarted at 0 after a reboot; the first reading of 820 is real steps, not lost.
        assertEquals(StepRead(820, 820), readStepCounter(48_000, 820))
    }

    @Test fun rebootRightAfterAnotherRebootStillCredits() {
        // Stored baseline is still low from an earlier reboot; a second reboot must not be mistaken for a stale blip.
        assertEquals(StepRead(50, 50), readStepCounter(300, 50))
        // ...while a true stale blip (a few steps) is still ignored.
        assertEquals(StepRead(0, 300), readStepCounter(300, 295))
    }

    @Test fun sequentialReadingsNeverCountAStepTwice() {
        var base = -1L
        var total = 0
        for (reading in listOf(500L, 520L, 520L, 610L, 605L, 700L)) {   // 605 is a stale blip
            val r = readStepCounter(base, reading)
            base = r.newBaseline
            total += r.delta
        }
        assertEquals(200, total)   // 700 - 500
    }
}

class ReminderTimingTest {
    private fun at(zone: TimeZone, y: Int, m: Int, d: Int, h: Int, min: Int): Long =
        Calendar.getInstance(zone).apply { clear(); set(y, m - 1, d, h, min, 0) }.timeInMillis

    private val ny = TimeZone.getTimeZone("America/New_York")

    @Test fun laterTodayWhenTimeHasNotPassed() {
        val now = at(ny, 2026, 11, 10, 6, 0)
        assertEquals(at(ny, 2026, 11, 10, 7, 0), nextTriggerMillis(now, 7, 0, ny))
    }

    @Test fun tomorrowWhenTimeHasPassedOrIsNow() {
        val now = at(ny, 2026, 11, 10, 7, 0)
        assertEquals(at(ny, 2026, 11, 11, 7, 0), nextTriggerMillis(now, 7, 0, ny))
        assertEquals(at(ny, 2026, 11, 11, 7, 0), nextTriggerMillis(at(ny, 2026, 11, 10, 9, 30), 7, 0, ny))
    }

    @Test fun middayIsHalfPast() {
        assertEquals(30, ReminderTime.MIDDAY.minute)
        assertEquals(0, ReminderTime.MORNING.minute)
    }

    @Test fun stillSevenAmAcrossDaylightSavingChange() {
        // US clocks go back on 2026-11-01: the day is 25 hours long, and the reminder must still be 7:00 local.
        val now = at(ny, 2026, 10, 31, 8, 0)
        val next = nextTriggerMillis(now, 7, 0, ny)
        assertEquals(at(ny, 2026, 11, 1, 7, 0), next)
        assertEquals(24L * 3600_000, next - now)   // 23 wall-clock hours + the hour gained when clocks fall back
    }
}

class JourneyAwardTest {
    private val emmaus = journeyById("emmaus")   // stops at 3, 6, 9 and 11 km; 11 km is the end
    private fun steps(km: Double) = (km / STEP_LENGTH_KM).toLong()

    @Test fun nothingBeforeFirstStop() {
        assertNull(journeyAward(emmaus, false, 0, steps(2.0), steps(2.0)))
    }

    @Test fun crossingOneStopAwardsTen() {
        val a = journeyAward(emmaus, false, 0, steps(3.1), steps(1.0))!!
        assertEquals(10, a.points); assertFalse(a.completesJourney); assertEquals("A Stranger Joins", a.lastStopName)
    }

    @Test fun bulkStepsRewardEveryStopCrossedNotJustTheLast() {
        // A day recorded in the background and filed at once: 0 km -> 9.5 km crosses 3, 6 and 9.
        val a = journeyAward(emmaus, false, 0, steps(9.5), steps(9.5))!!
        assertEquals(30, a.points); assertFalse(a.completesJourney); assertEquals("Hearts Burning", a.lastStopName)
    }

    @Test fun crossingTheEndCompletesEvenWhenFiledLate() {
        val a = journeyAward(emmaus, false, 0, steps(11.2), steps(1.5))!!   // 9.7 km -> 11.2 km: only the end is crossed
        assertTrue(a.completesJourney); assertEquals(100, a.points)
        // From 8.7 km the 9 km stop is crossed as well.
        assertEquals(110, journeyAward(emmaus, false, 0, steps(11.2), steps(2.5))!!.points)
    }

    @Test fun completingWithMiddleStopsInOneBatch() {
        val a = journeyAward(emmaus, false, 0, steps(12.0), steps(12.0))!!
        assertTrue(a.completesJourney); assertEquals(100 + 3 * 10, a.points)
    }

    @Test fun neverAwardsTwiceForTheSameStop() {
        assertNull(journeyAward(emmaus, false, 0, steps(3.5), 0))                       // no new steps
        assertNull(journeyAward(emmaus, false, 0, steps(3.5) + 100, 100))               // already past the stop
        assertNull(journeyAward(emmaus, true, 0, steps(11.5), steps(11.5)))             // journey already done
    }

    @Test fun progressIsMeasuredFromWhereTheJourneyStarted() {
        // Lifetime 50,000 steps when the journey began; only steps after that count toward it.
        assertNull(journeyAward(emmaus, false, 50_000, 50_000 + steps(2.0), steps(2.0)))
        assertEquals(10, journeyAward(emmaus, false, 50_000, 50_000 + steps(3.1), steps(1.5))!!.points)
    }
}

class DailyAwardCapTest {
    @Test fun allowsUpToTheLimitThenStops() {
        var raw = ""
        repeat(3) { raw = takeDailyAward(raw, "2026-11-10", "prayer_add", 3) ?: error("should allow") }
        assertNull(takeDailyAward(raw, "2026-11-10", "prayer_add", 3))
    }

    @Test fun keysAreIndependent() {
        val a = takeDailyAward("", "2026-11-10", "chat", 1)!!
        assertNull(takeDailyAward(a, "2026-11-10", "chat", 1))
        assertNotNull(takeDailyAward(a, "2026-11-10", "journal", 1))
    }

    @Test fun limitsResetOnANewDay() {
        val a = takeDailyAward("", "2026-11-10", "chat", 1)!!
        assertNull(takeDailyAward(a, "2026-11-10", "chat", 1))
        assertNotNull(takeDailyAward(a, "2026-11-11", "chat", 1))
    }

    @Test fun damagedStoredValueFailsOpenToAFreshDay() {
        assertNotNull(takeDailyAward("garbage", "2026-11-10", "chat", 2))
        assertNotNull(takeDailyAward("2026-11-10|chat:x,:3,oops", "2026-11-10", "chat", 2))
    }

    @Test fun roundTrips() {
        val raw = takeDailyAward(takeDailyAward("", "2026-11-10", "b", 5)!!, "2026-11-10", "a", 5)!!
        assertEquals(mapOf("a" to 1, "b" to 1), parseAwardCounts(raw, "2026-11-10"))
        assertTrue(parseAwardCounts(raw, "2026-11-11").isEmpty())
    }
}
