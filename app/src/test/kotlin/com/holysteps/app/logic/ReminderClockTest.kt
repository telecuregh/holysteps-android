package com.holysteps.app.logic

import com.holysteps.app.data.ReminderClock
import com.holysteps.app.data.ReminderIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

/** Reminder times stay on the wall clock across daylight-saving changes, and no two reminders share an id. */
class ReminderClockTest {
    private val ny = ZoneId.of("America/New_York")
    private fun at(s: String) = LocalDateTime.parse(s).atZone(ny)

    @Test fun eightAmStaysEightAmAcrossSpringForward() {
        // 2026-03-08: clocks jump from 2:00 to 3:00. The day is 23 hours long.
        val next = ReminderClock.nextDaily(at("2026-03-07T09:00"), 8 * 60)
        assertEquals(at("2026-03-08T08:00"), next)
        assertEquals(8, next.hour)
        // Midnight plus 480 minutes, the old way, would have rung at 9:00.
        assertEquals(9, at("2026-03-08T00:00").plusMinutes(480).withZoneSameInstant(ny).hour)
    }

    @Test fun eightAmStaysEightAmAcrossFallBack() {
        // 2026-11-01: clocks go from 2:00 back to 1:00. The day is 25 hours long.
        val next = ReminderClock.nextDaily(at("2026-10-31T21:00"), 8 * 60)
        assertEquals(LocalDateTime.parse("2026-11-01T08:00"), next.toLocalDateTime())
        assertEquals(Duration.ofHours(12), Duration.between(at("2026-10-31T21:00"), next))   // 11 h of wall time + the extra hour
    }

    @Test fun aTimeInTheSpringGapMovesForwardAndTheOverlapUsesTheFirst() {
        assertEquals(LocalDateTime.parse("2026-03-08T03:30"), ReminderClock.at(java.time.LocalDate.parse("2026-03-08"), 150, ny).toLocalDateTime())
        val overlap = ReminderClock.at(java.time.LocalDate.parse("2026-11-01"), 90, ny)
        assertEquals(ZoneId.of("America/New_York").rules.getOffset(overlap.toLocalDateTime()), overlap.offset)
    }

    @Test fun todayWhenAheadElseTomorrowAndALeadIsRespected() {
        assertEquals(at("2026-12-05T20:00"), ReminderClock.nextDaily(at("2026-12-05T19:00"), 20 * 60))
        assertEquals(at("2026-12-06T20:00"), ReminderClock.nextDaily(at("2026-12-05T20:00"), 20 * 60))
        assertEquals(at("2026-12-06T20:00"), ReminderClock.nextDaily(at("2026-12-05T19:59:30"), 20 * 60, Duration.ofMinutes(1)))
        // Minutes past midnight roll into the next day (a 00:15 wind-down).
        assertEquals(at("2026-12-06T00:15"), ReminderClock.nextDaily(at("2026-12-05T23:00"), 24 * 60 + 15))
    }

    @Test fun weeklyLandsOnTheDayAtTheWallTime() {
        // Sunday after the fall-back change, and the Sunday of the spring change itself.
        assertEquals(LocalDateTime.parse("2026-11-01T18:30"), ReminderClock.nextWeekly(at("2026-10-29T12:00"), DayOfWeek.SUNDAY, 18 * 60 + 30).toLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-03-08T18:30"), ReminderClock.nextWeekly(at("2026-03-08T10:00"), DayOfWeek.SUNDAY, 18 * 60 + 30).toLocalDateTime())
        assertEquals(LocalDateTime.parse("2026-03-15T18:30"), ReminderClock.nextWeekly(at("2026-03-08T19:00"), DayOfWeek.SUNDAY, 18 * 60 + 30).toLocalDateTime())
    }

    @Test fun everyDayOfAYearRingsAtTheSameWallTime() {
        var now: ZonedDateTime = at("2026-01-01T12:00")
        repeat(366) {
            val next = ReminderClock.nextDaily(now, 7 * 60 + 45)
            assertEquals(7, next.hour); assertEquals(45, next.minute)
            assertEquals(now.toLocalDate().plusDays(1), next.toLocalDate())
            now = next.plusHours(4)
        }
    }

    @Test fun noTwoRemindersShareAnId() {
        assertEquals(ReminderIds.FIXED_NOTIFICATIONS.size, ReminderIds.FIXED_NOTIFICATIONS.toSet().size)
        assertEquals(ReminderIds.FIXED_REQUESTS.size, ReminderIds.FIXED_REQUESTS.toSet().size)
        assertNotEquals(ReminderIds.PLAN_ENDING, ReminderIds.WAKE_ALARM)
        assertNotEquals(ReminderIds.SUNDAY_REFLECTION, ReminderIds.HEALTH_HELPER_BASE)
        // Medicines stay in their own range, clear of every fixed id (the old 1700.. range met listening and blood pressure).
        val meds = (0 until 5000).map { ReminderIds.medicine("med$it") }
        assertTrue(meds.all { it in ReminderIds.MED_BASE until ReminderIds.MED_BASE + ReminderIds.MED_SPAN })
        assertTrue(meds.none { it in ReminderIds.FIXED_NOTIFICATIONS })
        // Each dose time has its own alarm address: two times 30 minutes apart used to share one alarm.
        assertNotEquals(ReminderIds.alarmUri("med", "a1", 480), ReminderIds.alarmUri("med", "a1", 510))
        val uris = (0 until 1440 step 5).map { ReminderIds.alarmUri("med", "abc", it) }
        assertEquals(uris.size, uris.toSet().size)
        assertNotEquals(ReminderIds.alarmUri("rhythm", "x|1"), ReminderIds.alarmUri("rhythm", "x/1"))
    }
}
