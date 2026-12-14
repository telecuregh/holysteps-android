package com.holysteps.app.qa

import com.holysteps.app.data.prettyYmd
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.TimeZone

/** QA Dec 10: the baby's birth day and a milestone's date showed one day early on phones west of UTC (all of the US). */
class PrettyYmdTest {
    private val saved = TimeZone.getDefault()
    @After fun restore() = TimeZone.setDefault(saved)

    @Test fun theDaySavedIsTheDayShownInEveryZone() {
        for (zone in listOf("America/New_York", "America/Los_Angeles", "Pacific/Honolulu", "UTC", "Asia/Tokyo", "Pacific/Kiritimati")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            assertEquals(zone, "Dec 10, 2026", prettyYmd("2026-12-10"))
            assertEquals(zone, "Jan 1, 2027", prettyYmd("2027-01-01"))
        }
    }

    @Test fun badInputComesBackAsIs() {
        assertEquals("", prettyYmd(""))
        assertEquals("2026-13-40", prettyYmd("2026-13-40"))
    }
}
