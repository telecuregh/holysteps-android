package com.holysteps.app.localonly

import com.holysteps.app.data.FeatureUse
import com.holysteps.app.data.UsageEvents
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/** The install's first local day comes from when the phone says the app was installed, so an update isn't a "first day". */
class FirstDayTest {
    private val ny = ZoneId.of("America/New_York")
    private fun ms(y: Int, m: Int, d: Int, h: Int, zone: ZoneId) = ZonedDateTime.of(y, m, d, h, 30, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun anUpdatedPhoneKeepsItsRealInstallDay() {
        val today = LocalDate.parse("2026-12-18")
        assertEquals("2026-03-02", FeatureUse.firstDayFrom(ms(2026, 3, 2, 9, ny), ny, today))
        // ... so its batches are bucketed as an old install, not day 0
        assertEquals("d31p", UsageEvents.ageBucket("2026-12-18", FeatureUse.firstDayFrom(ms(2026, 3, 2, 9, ny), ny, today)))
        assertEquals("d0", UsageEvents.ageBucket("2026-12-18", FeatureUse.firstDayFrom(ms(2026, 12, 18, 8, ny), ny, today)))
    }

    @Test fun theDayIsTheLocalOne() {
        val today = LocalDate.parse("2026-12-18")
        // 11:30 pm on Dec 10 in New York is already Dec 11 in UTC and in Singapore
        val t = ms(2026, 12, 10, 23, ny)
        assertEquals("2026-12-10", FeatureUse.firstDayFrom(t, ny, today))
        assertEquals("2026-12-11", FeatureUse.firstDayFrom(t, ZoneId.of("UTC"), today))
        assertEquals("2026-12-11", FeatureUse.firstDayFrom(t, ZoneId.of("Asia/Singapore"), today))
    }

    @Test fun fallsBackToTodayOnlyWhenTheInstallTimeIsNoUse() {
        val today = LocalDate.parse("2026-12-18")
        assertEquals("2026-12-18", FeatureUse.firstDayFrom(null, ny, today))
        assertEquals("2026-12-18", FeatureUse.firstDayFrom(0L, ny, today))
        assertEquals("2026-12-18", FeatureUse.firstDayFrom(-5L, ny, today))
        assertEquals("a future install time (a wrong clock) is not believed", "2026-12-18", FeatureUse.firstDayFrom(ms(2027, 1, 5, 9, ny), ny, today))
        assertEquals("2026-12-18", FeatureUse.firstDayFrom(Long.MAX_VALUE, ny, today))
    }
}
