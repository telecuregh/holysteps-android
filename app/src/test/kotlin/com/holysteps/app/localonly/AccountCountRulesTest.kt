package com.holysteps.app.localonly
import com.holysteps.app.data.AccountCountRules
import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class AccountCountRulesTest {
    @Test fun onlyApprovedCounters() {
        assertTrue(AccountCountRules.accepts("devotion",false))
        for (name in listOf("app_open","session_start","foreground_minute","workout_done","devotion_done")) {
            assertFalse(AccountCountRules.accepts(name,false))
            assertTrue(AccountCountRules.accepts(name,true))
        }
        for (name in listOf("steps_sync","cycle","journal","prayer","arbitrary")) {
            assertFalse(AccountCountRules.accepts(name,true))
        }
    }
    @Test fun sameBoundaryForEveryPhone() {
        val date = Instant.parse("2027-01-01T04:59:59Z")
        assertEquals("2026-12-31",AccountCountRules.day(date).toString())
        assertEquals("2027-01-01",AccountCountRules.day(date.plusSeconds(1)).toString())
        assertFalse(AccountCountRules.newVisit(0L,1799999L))
        assertTrue(AccountCountRules.newVisit(0L,1800000L))
    }
}
