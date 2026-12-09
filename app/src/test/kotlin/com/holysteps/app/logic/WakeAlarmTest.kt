package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class WakeAlarmTest {
    private val ny = TimeZone.getTimeZone("America/New_York")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) = Calendar.getInstance(ny).apply { clear(); set(y, m - 1, d, h, min) }.timeInMillis
    private fun fields(ms: Long) = Calendar.getInstance(ny).apply { timeInMillis = ms }.let {
        listOf(it.get(Calendar.MONTH) + 1, it.get(Calendar.DAY_OF_MONTH), it.get(Calendar.HOUR_OF_DAY), it.get(Calendar.MINUTE))
    }

    @Test fun laterTodayFiresToday() {
        // Friday Nov 13 2026, 5:00 → 6:30 same day
        assertEquals(listOf(11, 13, 6, 30), fields(nextWakeMillis(at(2026, 11, 13, 5, 0), 6, 30, emptySet(), ny)))
    }

    @Test fun pastTimeFiresTomorrow() {
        assertEquals(listOf(11, 14, 6, 30), fields(nextWakeMillis(at(2026, 11, 13, 6, 30), 6, 30, (1..7).toSet(), ny)))
    }

    @Test fun weekdaysSkipTheWeekend() {
        // Friday after the alarm → Monday Nov 16
        val weekdays = setOf(Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY)
        assertEquals(listOf(11, 16, 6, 30), fields(nextWakeMillis(at(2026, 11, 13, 7, 0), 6, 30, weekdays, ny)))
    }

    @Test fun oneDayAWeekWaitsAWeek() {
        // Friday only, asked on Friday after the alarm → next Friday
        assertEquals(listOf(11, 20, 6, 30), fields(nextWakeMillis(at(2026, 11, 13, 7, 0), 6, 30, setOf(Calendar.FRIDAY), ny)))
    }

    @Test fun keepsWallClockTimeAcrossDaylightSaving() {
        // US DST ends Nov 1 2026: an alarm set the night before still rings at 6:30 local
        assertEquals(listOf(11, 1, 6, 30), fields(nextWakeMillis(at(2026, 10, 31, 22, 0), 6, 30, emptySet(), ny)))
        // DST starts Mar 14 2027
        assertEquals(listOf(3, 14, 6, 30), fields(nextWakeMillis(at(2027, 3, 13, 22, 0), 6, 30, emptySet(), ny)))
    }

    @Test fun faithOnlyStylesNeverReachWellnessMode() {
        assertEquals(WakeStyle.MOTIVATION, WakeStyle.parse("PRAYER", faith = false))
        assertEquals(WakeStyle.MOTIVATION, WakeStyle.parse("SCRIPTURE", faith = false))
        assertEquals(WakeStyle.PRAYER, WakeStyle.parse("CALM", faith = true))
        for (day in 0..60) {
            val s = WakeScripts.styleFor(WakeStyle.ROTATE, faith = false, epochDay = day)
            assertTrue(s == WakeStyle.MOTIVATION || s == WakeStyle.CALM)
            assertNotEquals(WakeStyle.ROTATE, WakeScripts.styleFor(WakeStyle.ROTATE, faith = true, epochDay = day))
        }
    }

    @Test fun wellnessLinesNeverMentionGod() {
        val words = Regex("\\b(god|lord|jesus|christ|amen|pray|prayer|scripture|bible|spirit|father)\\b", RegexOption.IGNORE_CASE)
        (WakeScripts.MOTIVATION + WakeScripts.CALM).flatten().forEach { assertFalse("faith word in wellness line: $it", words.containsMatchIn(it)) }
    }

    @Test fun scriptsAreShortAndEveryDayHasOne() {
        listOf(WakeScripts.PRAYER, WakeScripts.SCRIPTURE, WakeScripts.MOTIVATION, WakeScripts.CALM).forEach { lib ->
            assertTrue(lib.size >= 8)
            lib.forEach { script ->
                assertTrue(script.size in 3..6)
                script.forEach { assertTrue("line too long to record cleanly: $it", it.split(" ").size <= 32) }
            }
        }
        val (_, lines) = WakeScripts.linesFor(WakeStyle.PRAYER, faith = true, epochDay = -5)
        assertTrue(lines.isNotEmpty())
    }

    @Test fun everyLineHasItsOwnRecordingKey() {
        val keys = WakeScripts.allLines().map { narrationKey(it) }
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test fun labels() {
        assertEquals("6:05 AM", WakeAlarmSettings(hour = 6, minute = 5).timeLabel)
        assertEquals("12:00 PM", WakeAlarmSettings(hour = 12, minute = 0).timeLabel)
        assertEquals("12:30 AM", WakeAlarmSettings(hour = 0, minute = 30).timeLabel)
        assertEquals("Weekdays", WakeAlarmSettings(days = setOf(2, 3, 4, 5, 6)).daysLabel)
        assertEquals("Mon, Wed", WakeAlarmSettings(days = setOf(2, 4)).daysLabel)
    }
}
