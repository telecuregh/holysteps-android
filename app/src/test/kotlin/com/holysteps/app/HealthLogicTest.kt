package com.holysteps.app

import com.holysteps.app.health.HealthLogic
import com.holysteps.app.health.HealthSnapshot
import com.holysteps.app.health.HealthSync
import com.holysteps.app.health.Readiness
import com.holysteps.app.health.SleepSessionLike
import com.holysteps.app.health.SleepSummary
import com.holysteps.app.health.WorkoutSummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthLogicTest {
    private val h = 3_600_000L
    private val m = 60_000L
    private val now = 1_762_848_000_000L

    // ── Steps: the larger of phone and wearable, never both ──

    @Test fun stepsToAddTakesOnlyTheDifference() {
        assertEquals(3_000, HealthLogic.stepsToAdd(5_000, 8_000))
        assertEquals(0, HealthLogic.stepsToAdd(8_000, 8_000))
        assertEquals(0, HealthLogic.stepsToAdd(9_000, 8_000))
        assertEquals(8_000, HealthLogic.stepsToAdd(0, 8_000))
    }

    @Test fun stepsToAddIgnoresMissingAndImpossibleCounts() {
        assertEquals(0, HealthLogic.stepsToAdd(100, null))
        assertEquals(0, HealthLogic.stepsToAdd(100, 0))
        assertEquals(0, HealthLogic.stepsToAdd(100, -50))
        assertEquals(0, HealthLogic.stepsToAdd(0, HealthLogic.MAX_DAILY_STEPS + 1))
        assertEquals(HealthLogic.MAX_DAILY_STEPS.toInt(), HealthLogic.stepsToAdd(0, HealthLogic.MAX_DAILY_STEPS))
    }

    @Test fun stepReceiptExplainsOneTotalWithoutAddingDevices() {
        val wearable = HealthLogic.stepReceipt(5_000, 8_000, listOf("Oura"))
        assertEquals(8_000L, wearable.total)
        assertEquals("Wearable count used", wearable.title)
        assertTrue(wearable.detail.contains("did not add them together"))

        val phone = HealthLogic.stepReceipt(9_000, 7_000, listOf("Galaxy Watch"))
        assertEquals(9_000L, phone.total)
        assertEquals("Phone count used", phone.title)

        val equal = HealthLogic.stepReceipt(6_000, 6_000, listOf("Fitbit"))
        assertEquals("Counts agree", equal.title)
        assertTrue(equal.detail.contains("counted that total once"))

        val disabled = HealthLogic.stepReceipt(5_000, 8_000, listOf("Oura"), useWearable = false)
        assertEquals(5_000L, disabled.total)
        assertTrue(disabled.detail.contains("wearable steps are turned off"))
    }

    @Test fun pastStepsOnlyForEarlierDaysAndOnlyWhenHigher() {
        val app = mapOf("2026-11-08" to 4_000, "2026-11-09" to 9_000)
        val wear = mapOf(
            "2026-11-08" to 6_500L, "2026-11-09" to 7_000L, "2026-11-10" to 3_000L,
            "2026-11-11" to 12_000L, "2026-11-12" to 5_000L, "bad-key" to 9_999L, "2026-11-07" to 200_000L
        )
        val add = HealthLogic.pastStepsToAdd(app, wear, today = "2026-11-11")
        assertEquals(mapOf("2026-11-08" to 2_500, "2026-11-10" to 3_000), add)
    }

    // ── Sleep ──

    @Test fun lastNightPicksTheLongestRecentSleep() {
        val night = SleepSessionLike(now - 9 * h, now - 1 * h, emptyList(), "Oura")
        val nap = SleepSessionLike(now - 30 * m, now - 5 * m, emptyList(), "Oura")
        val old = SleepSessionLike(now - 40 * h, now - 30 * h, emptyList(), "Oura")
        val s = HealthLogic.lastNight(listOf(nap, old, night), now)!!
        assertEquals(night.startMs, s.startMs)
        assertEquals(480, s.minutes)
        assertFalse(s.hasStages)
        assertNull(HealthLogic.lastNight(listOf(old), now))
        assertNull(HealthLogic.lastNight(emptyList(), now))
        // A session that hasn't ended yet, or ends before it starts, is not last night.
        assertNull(HealthLogic.lastNight(listOf(SleepSessionLike(now - h, now + h, emptyList(), "x")), now))
        assertNull(HealthLogic.lastNight(listOf(SleepSessionLike(now - h, now - 2 * h, emptyList(), "x")), now))
    }

    @Test fun stagesCountOnlyTimeAsleep() {
        val start = now - 8 * h
        val stages = listOf(
            Triple(start, start + 60 * m, HealthLogic.STAGE_LIGHT),
            Triple(start + 60 * m, start + 150 * m, HealthLogic.STAGE_DEEP),
            Triple(start + 150 * m, start + 180 * m, HealthLogic.STAGE_AWAKE),
            Triple(start + 180 * m, start + 300 * m, HealthLogic.STAGE_REM),
            Triple(start + 300 * m, start + 420 * m, HealthLogic.STAGE_SLEEPING),
            Triple(start + 420 * m, start + 480 * m, HealthLogic.STAGE_OUT_OF_BED)
        )
        val s = HealthLogic.summarize(SleepSessionLike(start, start + 480 * m, stages, "Galaxy Watch"))
        assertEquals(90, s.deepMin)
        assertEquals(120, s.remMin)
        assertEquals(180, s.lightMin)
        assertEquals(90, s.awakeMin)
        assertEquals(390, s.minutes)
        assertTrue(s.hasStages)
    }

    // ── Heart numbers against the person's own usual ──

    @Test fun baselineNeedsThreeEarlierValues() {
        assertEquals(null to null, HealthLogic.latestAndBaseline(emptyList()))
        assertEquals(60.0 to null, HealthLogic.latestAndBaseline(listOf(1L to 58.0, 2L to 59.0, 3L to 60.0)))
        val (latest, base) = HealthLogic.latestAndBaseline(listOf(4L to 66.0, 1L to 58.0, 3L to 62.0, 2L to 60.0))
        assertEquals(66.0, latest!!, 0.0)
        assertEquals(60.0, base!!, 0.0001)
    }

    @Test fun readinessComparesWithTheirUsual() {
        assertEquals(Readiness.UNKNOWN, HealthLogic.readiness(null).first)
        assertEquals(Readiness.UNKNOWN, HealthLogic.readiness(HealthSnapshot(at = now, stepsToday = 4_000)).first)
        val good = HealthSnapshot(at = now, sleep = sleep(450), restingHr = 58, restingHrBaseline = 57, hrvMs = 48, hrvBaseline = 50)
        assertEquals(Readiness.STEADY to emptyList<String>(), HealthLogic.readiness(good))
        val (r1, why1) = HealthLogic.readiness(good.copy(sleep = sleep(300)))
        assertEquals(Readiness.TAKE_IT_EASY, r1); assertEquals(listOf("Short sleep (5h 0m)"), why1)
        assertEquals(Readiness.TAKE_IT_EASY, HealthLogic.readiness(good.copy(restingHr = 62)).first)
        assertEquals(Readiness.STEADY, HealthLogic.readiness(good.copy(restingHr = 61)).first)
        assertEquals(Readiness.TAKE_IT_EASY, HealthLogic.readiness(good.copy(hrvMs = 42)).first)
        assertEquals(Readiness.STEADY, HealthLogic.readiness(good.copy(hrvMs = 43)).first)
        // No usual yet: nothing to compare with, so heart numbers alone don't flag anything.
        assertEquals(Readiness.STEADY, HealthLogic.readiness(HealthSnapshot(at = now, restingHr = 90)).first)
        val all = HealthLogic.readiness(good.copy(sleep = sleep(200), restingHr = 70, hrvMs = 20)).second
        assertEquals(3, all.size)
    }

    // ── What the coach may see (only with the person's opt-in) ──

    @Test fun coachLineSummarisesWithoutRawData() {
        assertNull(HealthLogic.coachLine(null))
        assertNull(HealthLogic.coachLine(HealthSnapshot(at = now)))
        val s = HealthSnapshot(
            at = now, sleep = SleepSummary(0, 1, 420, deepMin = 80, remMin = 95, lightMin = 245), restingHr = 58, restingHrBaseline = 60,
            hrvMs = 45, workouts = listOf(WorkoutSummary(79, "Walk", "🚶", now - h, 35, "Garmin Connect"))
        )
        assertEquals(
            "From their ring or watch: slept 7h 0m last night (deep 1h 20m, REM 1h 35m); resting heart rate 58 bpm (usual 60); HRV 45 ms; recent workouts: walk 35 min.",
            HealthLogic.coachLine(s)
        )
        // A title typed in the watch app is never sent, only the kind of workout.
        val titled = HealthSnapshot(at = now, workouts = listOf(WorkoutSummary(56, "Run with Sarah to Oak Park", "🏃", now - h, 20, "Strava")))
        assertEquals("From their ring or watch: recent workouts: run 20 min.", HealthLogic.coachLine(titled))
        // Steps alone aren't worth a coach line.
        assertNull(HealthLogic.coachLine(HealthSnapshot(at = now, stepsToday = 5_000)))
    }

    @Test fun labels() {
        assertEquals("0m", HealthLogic.formatMinutes(0))
        assertEquals("59m", HealthLogic.formatMinutes(59))
        assertEquals("1h 1m", HealthLogic.formatMinutes(61))
        assertEquals("Oura", HealthLogic.sourceLabel("com.ouraring.oura"))
        assertEquals("Samsung Health", HealthLogic.sourceLabel("com.sec.android.app.shealth"))
        assertEquals("Ring app", HealthLogic.sourceLabel("com.example.ring", "Ring app"))
        assertEquals("another app", HealthLogic.sourceLabel("com.example.ring", " "))
        assertEquals("Walk" to "🚶", HealthLogic.exerciseLabel(79))
        assertEquals("Treadmill run" to "🏃", HealthLogic.exerciseLabel(57))
        assertEquals("Workout" to "💪", HealthLogic.exerciseLabel(9_999))
        assertTrue(HealthLogic.isWalkLike(37)); assertFalse(HealthLogic.isWalkLike(70))
    }

    // ── The copy kept on the phone survives a round trip ──

    @Test fun snapshotRoundTrip() {
        val full = HealthSnapshot(
            at = now, phoneStepsToday = 6_950, stepsToday = 7_321, stepsByDay = mapOf("2026-11-10" to 9_100L, "2026-11-11" to 7_321L),
            sleep = SleepSummary(now - 8 * h, now - h, 400, 70, 90, 240, 20, "Oura"), restingHr = 57, restingHrBaseline = 59,
            hrvMs = 52, hrvBaseline = 49, spo2 = 97.5, avgHrToday = 74,
            workouts = listOf(WorkoutSummary(56, "Run", "🏃", now - 3 * h, 28, "Garmin Connect"), WorkoutSummary(83, "Yoga", "🧘", now - 30 * h, 40, "Fitbit")),
            sources = listOf("Oura", "Garmin Connect"), stepSources = listOf("Oura")
        )
        assertEquals(full, HealthSync.decode(HealthSync.encode(full)))
        val bare = HealthSnapshot(at = now)
        assertEquals(bare, HealthSync.decode(HealthSync.encode(bare)))
        assertTrue(HealthSync.decode(HealthSync.encode(bare))!!.isEmpty)
        assertNull(HealthSync.decode("not json"))
        assertNull(HealthSync.decode("{}"))
    }

    private fun sleep(min: Int) = SleepSummary(now - 9 * h, now - h, min)
}
