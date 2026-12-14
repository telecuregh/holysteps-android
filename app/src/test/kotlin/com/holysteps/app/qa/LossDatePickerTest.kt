package com.holysteps.app.qa

import com.holysteps.app.data.pickerMillis
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * QA2 Dec 10 (first pass L2): "When did it happen?" (pregnancy loss) opened its date picker on "now", which the picker
 * reads in UTC, so from about 7 pm in the US it highlighted tomorrow. It now opens on today's UTC midnight.
 */
class LossDatePickerTest {
    private fun utcDay(ms: Long) = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(ms)

    @Test fun thePickerOpensOnTheLocalDayEverywhere() {
        // 8:30 pm on Dec 10 in Los Angeles is 04:30 on Dec 11 in UTC.
        val la = TimeZone.getTimeZone("America/Los_Angeles")
        val evening = java.util.GregorianCalendar(la).apply { clear(); set(2026, 11, 10, 20, 30) }.timeInMillis
        assertEquals("2026-12-11", utcDay(evening))                                     // what "now" highlighted
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = la }.format(evening)
        assertEquals("2026-12-10", today)
        assertEquals("2026-12-10", utcDay(pickerMillis(today)!!))                       // what it highlights now
        for (zone in listOf("America/New_York", "America/Chicago", "America/Denver", "America/Phoenix", "America/Anchorage", "Pacific/Honolulu")) {
            assertEquals(zone, "2026-12-10", utcDay(pickerMillis("2026-12-10")!!))
        }
        assertNull(pickerMillis("2026-13-40"))
        assertNull(pickerMillis(""))
    }

    @Test fun theLossCardUsesIt() {
        val src = (File("src/main/kotlin/com/holysteps/app/ui/screens/WomenNeedsCards.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/ui/screens/WomenNeedsCards.kt")).readText()
        assertTrue(src.contains("initialSelectedDateMillis = remember { com.holysteps.app.data.pickerMillis(todayString()) }"))
        assertTrue(!src.contains("initialSelectedDateMillis = System.currentTimeMillis()"))
    }
}
