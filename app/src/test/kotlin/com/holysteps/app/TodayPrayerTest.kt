package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class TodayPrayerTest {
    @Test fun opensFreeRecordedPrayer() {
        assertEquals("sanctuary/strength_grace_enough", TODAY_GRACE_ROUTE)
        val prayer = requireNotNull(sanctuaryJourneyById(TODAY_GRACE_ROUTE.substringAfter('/')))
        assertEquals("My Grace Is Enough", prayer.title)
        assertFalse(prayer.premium)
        assertEquals("3 min", prayer.minutesLabel)
        assertTrue(prayer.script.contains("Amen."))
    }
}
