package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MissionBackgroundSyncTest {
    @Test fun countsAppAndBackgroundStepsSinceTheMissionStarted() {
        val days = MissionBackgroundSync.stepsByDay(
            history = mapOf("2026-11-08" to 9000, "2026-11-09" to 4000, "2026-11-14" to 6000),
            lastStepDate = "2026-11-15", todaySteps = 1200,
            ledger = mapOf("2026-11-15" to 800),       // walked while the app was closed, not yet in the app's count
            today = "2026-11-15")
        assertEquals(4000L + 6000 + 1200 + 800, MissionBackgroundSync.stepsSince("2026-11-09", days, "2026-11-15"))
        assertEquals(0L, MissionBackgroundSync.stepsSince("2026-11-16", days, "2026-11-15"))
        // A stale "today" from yesterday isn't counted as today.
        val stale = MissionBackgroundSync.stepsByDay(emptyMap(), "2026-11-14", 5000, emptyMap(), "2026-11-15")
        assertEquals(0L, MissionBackgroundSync.stepsSince("2026-11-15", stale, "2026-11-15"))
    }
}
