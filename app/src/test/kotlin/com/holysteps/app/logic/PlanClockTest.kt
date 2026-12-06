package com.holysteps.app.logic

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.holysteps.app.data.PlanClock
import com.holysteps.app.data.PlanClock.Saved
import com.holysteps.app.data.PlanGuard
import org.junit.Assert.*
import org.junit.Test

/** The plan clock only moves forward, whatever the phone's clock is set to (see PlanClock). */
class PlanClockTest {
    private val day = 86_400_000L
    private val t0 = 1_794_430_000_000L

    @Test fun settingTheClockBackGivesNoTimeBack() {
        val saved = Saved(ms = t0, elapsed = 50_000L, boot = 7, syncMs = t0)
        // Same boot, an hour of uptime later, clock set back a week: an hour has still passed.
        assertEquals(t0 + 3_600_000L, PlanClock.advance(saved, wall = t0 - 7 * day, elapsed = 50_000L + 3_600_000L, boot = 7))
        // After a restart the uptime counter starts over; the saved time still stands against a clock set back.
        assertEquals(t0, PlanClock.advance(saved, wall = t0 - 7 * day, elapsed = 1_000L, boot = 8))
    }

    @Test fun anHonestClockIsFollowed() {
        val saved = Saved(ms = t0, elapsed = 50_000L, boot = 7, syncMs = t0)
        assertEquals(t0 + 2 * day, PlanClock.advance(saved, wall = t0 + 2 * day, elapsed = 9_000L, boot = 8))
        // Nothing saved yet: the phone's clock is all there is.
        assertEquals(t0, PlanClock.advance(Saved(), wall = t0, elapsed = 5L, boot = 1))
        // A boot count the phone couldn't give never counts as "the same boot".
        assertEquals(t0, PlanClock.advance(Saved(ms = t0, elapsed = 10L, boot = -1), wall = t0 - day, elapsed = 99_999L, boot = -1))
    }

    @Test fun plansWaitForACheckInAfterThirtyDaysOffline() {
        val saved = Saved(ms = t0, syncMs = t0)
        assertFalse(PlanClock.overdue(saved, t0 + 30 * day))
        assertTrue(PlanClock.overdue(saved, t0 + 30 * day + 1))
        assertFalse("a phone that never checked in isn't held to it", PlanClock.overdue(Saved(ms = t0), t0 + 400 * day))
    }

    @Test fun beforeItIsStartedItIsThePhonesClock() {
        val before = System.currentTimeMillis()
        val now = PlanClock.now()
        assertTrue(now >= before && now <= System.currentTimeMillis())
        assertFalse(PlanClock.locked)
    }

    /** A settings file that isn't encrypted could have been written by anyone: its data is kept, a plan in it is not. */
    @Test fun aPlanFoundInAnUnencryptedFileIsDropped() {
        val premium = booleanPreferencesKey("is_premium")
        val faithEnds = longPreferencesKey("plan_ends_faith")
        val clock = longPreferencesKey("plan_clock_ms")
        val name = stringPreferencesKey("user_name")
        val out = PlanGuard.strip(mutablePreferencesOf(premium to true, faithEnds to 9_999_999_999_999L, clock to 5L, name to "Ada"))
        assertNull(out[premium])
        assertNull(out[faithEnds])
        assertNull(out[clock])
        assertEquals("Ada", out[name])
        val plain = mutablePreferencesOf(name to "Ada")
        assertSame(plain, PlanGuard.strip(plain))
    }
}
