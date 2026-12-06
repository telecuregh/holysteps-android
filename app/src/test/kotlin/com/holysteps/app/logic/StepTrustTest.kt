package com.holysteps.app.logic

import androidx.datastore.preferences.core.mutablePreferencesOf
import com.holysteps.app.data.GroupSteps
import com.holysteps.app.data.PrefKeys
import com.holysteps.app.data.StepTrust
import com.holysteps.app.data.TrustDays
import com.holysteps.app.data.WalkRecord
import com.holysteps.app.data.WalkVenue
import com.holysteps.app.data.takeBackSteps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The app's side of the server's step rules (firestore.rules, "Step integrity"): how much a total may hold, the
 * signature over it, what the trust report says about recent days, and taking a machine's steps back out.
 */
class StepTrustTest {
    private val day = 86_400_000L
    private val nov16noon = 1_794_830_400_000L        // 2026-11-16 12:00 UTC

    // ── How much a total may hold: the same sum as the rules' stepsFit ──

    @Test fun aTotalMayHoldTheAllowanceForEveryDaySinceTheStartPlusOne() {
        // Started today: today and a day of slack for time zones.
        assertEquals(70_000L, StepTrust.room(35_000, "2026-11-16", StepTrust.MISSION_DAYS, nov16noon))
        // Started six days ago: 6 whole days + 2.
        assertEquals(8 * 35_000L, StepTrust.room(35_000, "2026-11-10", StepTrust.MISSION_DAYS, nov16noon))
        // A week's total never holds more than eight days' worth, however late it is sent.
        assertEquals(8 * 35_000L, StepTrust.room(35_000, "2026-11-02", StepTrust.WEEK_DAYS, nov16noon))
        assertEquals(3 * 15_000L, StepTrust.room(15_000, "2026-11-15", StepTrust.WEEK_DAYS, nov16noon))
    }

    @Test fun aStartAheadOfTheClockIsATimeZoneOrNothing() {
        // East of Greenwich the day begins up to 14 hours early: one day's worth, as the rules give it.
        assertEquals(35_000L, StepTrust.room(35_000, "2026-11-17", StepTrust.MISSION_DAYS, nov16noon))
        // More than 15 hours ahead is no time zone.
        assertEquals(0L, StepTrust.room(35_000, "2026-11-18", StepTrust.MISSION_DAYS, nov16noon))
        assertEquals(0L, StepTrust.room(35_000, "not a day", StepTrust.MISSION_DAYS, nov16noon))
        assertEquals(0L, StepTrust.room(0, "2026-11-10", StepTrust.MISSION_DAYS, nov16noon))   // a blocked account
    }

    @Test fun theOpenAllowanceDropsWhenTheGraceEnds() {
        assertEquals(1_797_292_800_000L, StepTrust.GRACE_END_MS)     // 15 December 2026, 00:00 UTC: the rules' date
        assertEquals(35_000, StepTrust.openAllowance(StepTrust.GRACE_END_MS - 1))
        assertEquals(15_000, StepTrust.openAllowance(StepTrust.GRACE_END_MS))
    }

    @Test fun theAllowanceIsWhatTheRulesWillWorkOut() {
        val before = StepTrust.GRACE_END_MS - 1; val after = StepTrust.GRACE_END_MS
        // Nothing from the server yet: the open allowance.
        assertEquals(35_000, StepTrust.allowance(-1, fresh = false, signed = false, nowMs = before))
        assertEquals(15_000, StepTrust.allowance(-1, fresh = false, signed = false, nowMs = after))
        // Vouched for: the full allowance when the total is signed; unsigned it is the open one.
        assertEquals(35_000, StepTrust.allowance(35_000, fresh = true, signed = true, nowMs = after))
        assertEquals(15_000, StepTrust.allowance(35_000, fresh = true, signed = false, nowMs = after))
        // An answer more than a week old signs nothing, but a limit or a block in it stays.
        assertEquals(15_000, StepTrust.allowance(35_000, fresh = false, signed = true, nowMs = after))
        assertEquals(15_000, StepTrust.allowance(15_000, fresh = false, signed = false, nowMs = before))
        assertEquals(0, StepTrust.allowance(0, fresh = false, signed = true, nowMs = before))
        assertEquals(15_000, StepTrust.allowance(15_000, fresh = true, signed = true, nowMs = before))
    }

    // ── The signature: what the rules recompute with hashing.sha256(key + ':' + payload) ──

    @Test fun signaturesAndPayloadsAreExactlyWhatTheRulesRecompute() {
        val key = "0123456789abcdef0123456789abcdef"
        assertEquals("g1:2026-11-10:12345", StepTrust.missionPayload("g1", "2026-11-10", 12_345))
        assertEquals("bdc20a246d3454e40654a1231270eef6bcb0958b6b4b9f59a09a81ef421bebfc", StepTrust.signature(key, StepTrust.missionPayload("g1", "2026-11-10", 12_345)))
        assertEquals("L9:48211:5", StepTrust.leaguePayload("L9", 48_211, 5))
        assertEquals("c1:2026-11-16:9100:2026-11-01:150000", StepTrust.churchPayload("c1", "2026-11-16", 9_100, "2026-11-01", 150_000))
        assertEquals("c1:2026-11-16:9100::0", StepTrust.churchPayload("c1", "2026-11-16", 9_100, "", 0))
        assertEquals(64, StepTrust.signature(key, "x").length)
    }

    // ── What the trust report says about recent days ──

    private fun walk(startMs: Long, steps: Int, meters: Int, venue: WalkVenue = WalkVenue.OUTDOOR, route: Boolean = true) =
        WalkRecord("w$startMs", startMs, startMs + 3_600_000L, venue, "free", 3_600, 0, meters, steps, emptyList(), 4.5, null, null, null, 200, route, "")

    @Test fun onlyStepsOnARecordedRouteCountAsBackedUp() {
        val dayOf = { ms: Long -> if (ms < nov16noon) "2026-11-15" else "2026-11-16" }
        val v = TrustDays.verifiedByDay(listOf(
            walk(nov16noon - day, 6_000, 4_500),                          // a real walk: every step on the route
            walk(nov16noon, 9_000, 600),                                  // stepping on the spot: 600 m carries 2,000 steps
            walk(nov16noon + 1, 5_000, 4_000, venue = WalkVenue.INDOOR),  // a treadmill has no route to check
            walk(nov16noon + 2, 5_000, 4_000, route = false),             // no GPS route kept
            walk(nov16noon + 3, 0, 4_000)
        ), dayOf)
        assertEquals(mapOf("2026-11-15" to 6_000, "2026-11-16" to 2_000), v)
    }

    @Test fun theReportCoversTheNewestEightDaysWithSteps() {
        val byDay = (1..12).associate { "2026-11-%02d".format(it) to it * 1_000 } + mapOf("2026-11-20" to 5_000, "2026-11-05" to 0, "junk" to 9)
        val s = TrustDays.summarize(byDay, mapOf("2026-11-12" to 50_000, "2026-11-11" to 4_000), today = "2026-11-12")
        assertEquals(setOf("2026-11-12", "2026-11-11", "2026-11-10", "2026-11-09", "2026-11-08", "2026-11-07", "2026-11-06", "2026-11-04"), s.keys)
        assertEquals(12_000 to 12_000, s["2026-11-12"])      // never more backed up than counted
        assertEquals(11_000 to 4_000, s["2026-11-11"])
        assertEquals(10_000 to 0, s["2026-11-10"])
        assertNull(s["2026-11-20"])                          // a day that hasn't come
    }

    // ── Which steps count in groups: only what this app measured for this account ──

    @Test fun typedInStepsShowInTheDayButNotInGroups() {
        val history = mapOf("2026-11-14" to 9_000, "2026-11-15" to 5_000, "2026-11-16" to 90_000)
        assertEquals(mapOf("2026-11-14" to 9_000, "2026-11-15" to 5_000, "2026-11-16" to 70_000), GroupSteps.counted(history, emptyMap()))
        // 4,000 of the 14th were typed in; the 15th holds more typed-in steps than it has left after a correction.
        assertEquals(mapOf("2026-11-14" to 5_000, "2026-11-15" to 0, "2026-11-16" to 70_000),
            GroupSteps.counted(history, mapOf("2026-11-14" to 4_000, "2026-11-15" to 7_000, "2026-11-01" to 300)))
    }

    @Test fun aRingOrWatchVouchesForWhatItCounted() {
        // The phone measured 2,000 and 6,000 were typed in (a walk without the phone). The watch was on that walk.
        assertEquals(1_000, GroupSteps.afterWearable(existing = 8_000, uncounted = 6_000, wearable = 7_000))   // it counted 7,000 of the 8,000
        assertEquals(0, GroupSteps.afterWearable(8_000, 6_000, 9_000))                                         // it counted more: the day is its count
        assertEquals(6_000, GroupSteps.afterWearable(8_000, 6_000, 1_500))                                     // it counted less than the phone: nothing changes
        assertEquals(0, GroupSteps.afterWearable(8_000, 0, 7_000))
        assertEquals(0, GroupSteps.afterWearable(3_000, 9_999, 3_000))
    }

    @Test fun stepsFromAnotherAccountOrABackupAreHeldBackWhole() {
        val held = GroupSteps.disown(mapOf("2026-11-14" to 9_000, "2026-11-15" to 0, "2026-11-16" to 4_000), mapOf("2026-11-16" to 700, "2026-11-17" to 300))
        assertEquals(mapOf("2026-11-14" to 9_000, "2026-11-16" to 4_700, "2026-11-17" to 300), held)
        assertEquals(0, GroupSteps.counted(mapOf("2026-11-14" to 9_000), held).values.sum())
    }

    @Test fun aBackupThatProvesToBeTheAccountsOwnCountsAgain() {
        val restoredHistory = mapOf("2026-11-14" to 9_000, "2026-11-15" to 5_000)
        val restoredTypedIn = mapOf("2026-11-14" to 2_000)
        // After the restore everything was held back; since then 1,200 more were typed in on the 15th and 800 on the 16th.
        val now = mapOf("2026-11-14" to 9_000, "2026-11-15" to 6_200, "2026-11-16" to 800)
        assertEquals(mapOf("2026-11-14" to 2_000, "2026-11-15" to 1_200, "2026-11-16" to 800), GroupSteps.reown(now, restoredHistory, restoredTypedIn))
        assertTrue(GroupSteps.reown(restoredHistory, restoredHistory, emptyMap()).isEmpty())
        // The signature is over the two stored strings exactly: change a digit and it is another backup.
        assertEquals("backup:2026-11-14:9000|2026-11-15:5000|2026-11-14:2000", GroupSteps.backupPayload("2026-11-14:9000|2026-11-15:5000", "2026-11-14:2000"))
        val key = "0123456789abcdef0123456789abcdef"
        assertFalse(StepTrust.signature(key, GroupSteps.backupPayload("2026-11-14:9000", "")) == StepTrust.signature(key, GroupSteps.backupPayload("2026-11-14:90000", "")))
        assertFalse(StepTrust.signature(key, GroupSteps.backupPayload("2026-11-14:9000", "")) == StepTrust.signature("another-accounts-key-0123456789abcd", GroupSteps.backupPayload("2026-11-14:9000", "")))
    }

    // ── Taking a machine's steps back out ──

    @Test fun takenBackStepsLeaveTheLedgerFirstThenTheDaysCount() {
        val prefs = mutablePreferencesOf(
            PrefKeys.BG_STEP_LEDGER to "2026-11-15:500|2026-11-16:3000",
            PrefKeys.STEP_HISTORY to "2026-11-14:8000|2026-11-15:9000|2026-11-16:4000",
            PrefKeys.LAST_STEP_DATE to "2026-11-16", PrefKeys.TODAY_STEPS to 4_000, PrefKeys.TOTAL_STEPS to 100_000L
        )
        takeBackSteps(prefs, mapOf("2026-11-16" to 5_000, "2026-11-15" to 2_500, "2026-11-01" to 700))
        assertEquals("", prefs[PrefKeys.BG_STEP_LEDGER])                                              // 3,000 and 500 came from the ledger
        assertEquals("2026-11-14:8000|2026-11-15:7000|2026-11-16:2000", prefs[PrefKeys.STEP_HISTORY]) // the rest from the days themselves
        assertEquals(2_000, prefs[PrefKeys.TODAY_STEPS])
        assertEquals(96_000L, prefs[PrefKeys.TOTAL_STEPS])                                            // a day that isn't there takes nothing
    }

    @Test fun aDayNeverGoesBelowZero() {
        val prefs = mutablePreferencesOf(PrefKeys.STEP_HISTORY to "2026-11-16:1200", PrefKeys.LAST_STEP_DATE to "2026-11-15", PrefKeys.TODAY_STEPS to 300, PrefKeys.TOTAL_STEPS to 1_000L)
        takeBackSteps(prefs, mapOf("2026-11-16" to 9_999))
        assertEquals("2026-11-16:0", prefs[PrefKeys.STEP_HISTORY])
        assertEquals(300, prefs[PrefKeys.TODAY_STEPS])       // today's running count belongs to another day here
        assertEquals(0L, prefs[PrefKeys.TOTAL_STEPS])
    }
}
