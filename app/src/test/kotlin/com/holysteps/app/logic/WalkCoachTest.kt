package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class WalkCoachTest {
    @Test fun gaitEstimateUsesCadenceAndSpeed() {
        fun gait(speed: Double?, steps: Int?) = liveGait(classifyMovement(speed, steps), speed, steps)
        assertEquals("Walking", gait(5.0, 105))
        assertEquals("Jogging", gait(7.5, 144))
        assertEquals("Jogging", gait(null, 155))
        assertEquals("Running", gait(10.0, 150))
        assertEquals("Running", gait(null, 160))
        assertNull(gait(null, null))
        assertNull(gait(45.0, 0))
    }


    private val M_PER_DEG = 111_320.0

    /** Drives a [WalkAccumulator] the way the service does: a GPS fix, a step reading and a tick every second. */
    private class Sim(val acc: WalkAccumulator) {
        var t = 1_000L
        var lat = 40.0
        val lon = -75.0
        private var stepAcc = 0.0
        private val base = 50_000L
        fun go(seconds: Int, mps: Double, spm: Int, gps: Boolean = true, accuracy: Float = 5f) {
            repeat(seconds) {
                t += 1000
                lat += mps / 111_320.0
                stepAcc += spm / 60.0
                if (gps) acc.onFix(GpsFix(lat, lon, accuracy, mps.toFloat(), t))
                if (spm > 0) acc.onSteps(base + stepAcc.toLong(), t)
                acc.tick(t)
            }
        }
        fun snap() = acc.snapshot(t)
    }

    private fun outdoor(plan: WalkPlan = FREE_WALK, auto: Boolean = false) =
        Sim(WalkAccumulator(WalkVenue.OUTDOOR, plan, WalkBody(), 1_700_000_000_000L, 1_000L, auto))

    @Test fun speedBands() {
        assertEquals(PaceBand.STROLL, PaceBand.fromKmh(2.0))
        assertEquals(PaceBand.EASY, PaceBand.fromKmh(3.5))
        assertEquals(PaceBand.MODERATE, PaceBand.fromKmh(4.0))          // about 3 METs on the Compendium
        assertEquals(PaceBand.MODERATE, PaceBand.fromKmh(5.0))
        assertEquals(PaceBand.BRISK, PaceBand.fromKmh(6.0))
        assertEquals(PaceBand.POWER, PaceBand.fromKmh(7.0))
        assertEquals(PaceBand.POWER, PaceBand.fromKmh(9.0))
        assertEquals(PaceBand.STROLL, PaceBand.fromKmh(-1.0))
    }

    @Test fun cadenceBands() {
        assertEquals(PaceBand.STROLL, PaceBand.fromCadence(60))
        assertEquals(PaceBand.STROLL, PaceBand.fromCadence(85))
        assertEquals(PaceBand.EASY, PaceBand.fromCadence(95))
        assertEquals(PaceBand.MODERATE, PaceBand.fromCadence(100))
        assertEquals(PaceBand.BRISK, PaceBand.fromCadence(120))
        assertEquals(PaceBand.POWER, PaceBand.fromCadence(135))
        assertTrue(PaceBand.MODERATE.counts && PaceBand.POWER.counts)
        assertFalse(PaceBand.EASY.counts)
    }

    @Test fun planLengthsMatchTheirNames() {
        assertEquals(20, walkPlanById("easy_20").minutes)
        assertEquals(30, walkPlanById("steady_30").minutes)
        assertEquals(30, walkPlanById("brisk_30").minutes)
        assertEquals(30, walkPlanById("intervals_30").minutes)
        assertEquals(45, walkPlanById("long_45").minutes)
        assertEquals(25, walkPlanById("power_25").minutes)
        assertTrue(walkPlanById("nope").isFree)
        assertTrue(WALK_PLANS.first { it.id == "free" }.isFree)
        assertEquals(WALK_PLANS.map { it.id }.toSet().size, WALK_PLANS.size)
    }

    @Test fun everyStructuredPlanWarmsUpAndCoolsDown() {
        WALK_PLANS.filter { !it.isFree }.forEach {
            assertEquals(it.id, PhaseKind.WARM_UP, it.phases.first().kind)
            assertEquals(it.id, PhaseKind.COOL_DOWN, it.phases.last().kind)
            assertTrue(it.id, it.phases.any { p -> p.kind == PhaseKind.MAIN })
        }
        val bare = walkPlanById("brisk_30").withoutWarmCool()
        assertFalse(bare.hasWarmUp); assertFalse(bare.hasCoolDown)
        assertEquals(1200, bare.totalSeconds)
    }

    @Test fun planCursorWalksThroughPhases() {
        val p = walkPlanById("easy_20")
        assertEquals(PhaseKind.WARM_UP, p.cursorAt(0).phase!!.kind)
        assertEquals(180, p.cursorAt(0).secLeftInPhase)
        assertEquals(PhaseKind.MAIN, p.cursorAt(180).phase!!.kind)
        assertEquals(PhaseKind.MAIN, p.cursorAt(1019).phase!!.kind)
        assertEquals(PhaseKind.COOL_DOWN, p.cursorAt(1020).phase!!.kind)
        assertFalse(p.cursorAt(1199).finished)
        assertTrue(p.cursorAt(1200).finished)
        assertTrue(p.cursorAt(5000).finished)
        val free = FREE_WALK.cursorAt(9999)
        assertNull(free.phase); assertFalse(free.finished)
    }

    @Test fun intervalPlanAlternatesBriskAndRecover() {
        val p = walkPlanById("intervals_30")
        assertEquals(4, p.phases.count { it.kind == PhaseKind.MAIN })
        assertEquals(4, p.phases.count { it.kind == PhaseKind.RECOVER })
        assertEquals(PaceBand.BRISK, p.phases.first { it.kind == PhaseKind.MAIN }.target)
    }

    @Test fun walkingAtModeratePaceIsMeasuredFromGps() {
        val s = outdoor()
        s.go(90, 1.6, 110)
        val l = s.snap()
        assertEquals(90, l.activeSec)
        assertEquals(144.0, l.distanceM, 8.0)
        assertEquals(5.76, l.speedKmh!!, 0.4)
        assertEquals(PaceBand.BRISK, l.band)                   // brisk starts at 5.6 km/h
        assertEquals(Movement.WALKING, l.movement)
        assertEquals(GpsState.GOOD, l.gps)
        assertTrue(l.steps in 150..170)
        assertTrue(l.route.size > 10)
        assertTrue(l.bandSec[PaceBand.BRISK.ordinal] > 60)
    }

    @Test fun standingStillWithGpsJitterCoversNoDistance() {
        val s = outdoor()
        repeat(60) { i ->
            s.t += 1000
            val off = if (i % 2 == 0) 0.00001 else -0.00001      // about 1.1 m either side
            s.acc.onFix(GpsFix(40.0 + off, -75.0, 6f, 0f, s.t))
            s.acc.tick(s.t)
        }
        val l = s.snap()
        assertTrue("distance ${l.distanceM}", l.distanceM < 3.0)
        assertEquals(Movement.STILL, l.movement)
        assertNull(l.band)
        assertTrue(l.stillSec >= 55)
    }

    @Test fun gpsDriftWhileStandingDoesNotAddDistance() {
        val s = outdoor()
        s.go(20, 1.5, 105)
        val walked = s.snap().distanceM
        // Stands still: the footsteps stop, but the GPS keeps wandering a few metres either way.
        repeat(60) { i ->
            s.t += 1000
            val off = if (i % 2 == 0) 0.000018 else -0.000018        // about 2 m either side
            s.acc.onFix(GpsFix(s.lat + off, -75.0, 8f, 0f, s.t))
            s.acc.tick(s.t)
        }
        val l = s.snap()
        assertTrue("distance ${l.distanceM - walked}", l.distanceM - walked < 25.0)
        assertEquals(Movement.STILL, l.movement)
        // And it measures from where they stopped, not from before the drift.
        s.go(20, 1.5, 105)
        assertEquals(walked + 30.0, s.snap().distanceM, 25.0)
    }

    @Test fun aSingleGpsJumpIsIgnored() {
        val s = outdoor()
        s.go(20, 1.5, 105)
        val before = s.snap().distanceM
        s.t += 1000
        s.acc.onFix(GpsFix(s.lat + 0.005, -75.0, 5f, 1.5f, s.t))   // 550 m in one second
        s.acc.tick(s.t)
        val after = s.snap().distanceM
        assertEquals(before, after, 4.0)
        s.go(10, 1.5, 105)       // carries on from where it was
        assertTrue(s.snap().distanceM < before + 30.0)
    }

    @Test fun poorFixesAreNotTrusted() {
        val s = outdoor()
        s.go(30, 1.5, 105, accuracy = 80f)
        val l = s.snap()
        // A poor GPS fix is never drawn on the map or measured; until GPS gives a usable fix the walk runs on its steps.
        assertTrue(l.route.isEmpty())
        assertEquals(l.steps * WalkBody().stepM(105), l.distanceM, 3.0)
        assertEquals(GpsState.WEAK, l.gps)
    }

    @Test fun drivingIsRecognisedAndDoesNotCountAsWalking() {
        val s = outdoor()
        s.go(40, 1.5, 105)                       // walks to the car
        val walked = s.snap()
        s.go(40, 20.0, 0)                        // drives at 72 km/h, no footsteps
        val driving = s.snap()
        assertEquals(Movement.VEHICLE, driving.movement)
        assertEquals(walked.activeSec.toDouble(), driving.activeSec.toDouble(), 20.0)    // the walk's clock stood still
        assertEquals(walked.distanceM, driving.distanceM, 12.0)    // and so did its distance
        assertTrue(driving.vehicleSec > 15)
        assertTrue(driving.coach.contains("vehicle"))
        // Parks and walks away: counting resumes and the drive isn't added.
        s.go(15, 0.0, 0)
        s.go(30, 1.5, 105)
        val after = s.snap()
        assertNotEquals(Movement.VEHICLE, after.movement)
        assertTrue("distance ${after.distanceM}", after.distanceM < walked.distanceM + 70.0)
        assertTrue(after.activeSec > driving.activeSec)
    }

    @Test fun anActivityHintFromThePhoneAlsoPausesForAVehicle() {
        val s = outdoor()
        s.go(20, 1.5, 105)
        val a = s.snap()
        s.acc.onMovementHint(Movement.VEHICLE)
        s.go(20, 1.5, 105)
        val b = s.snap()
        assertEquals(Movement.VEHICLE, b.movement)
        assertEquals(a.activeSec, b.activeSec)
        s.acc.onMovementHint(Movement.WALKING)
        s.go(10, 1.5, 105)
        assertTrue(s.snap().activeSec > b.activeSec)
    }

    @Test fun movementClassifier() {
        assertEquals(Movement.RUNNING, classifyMovement(10.0, 160))
        assertEquals(Movement.RUNNING, classifyMovement(null, 150))
        assertEquals(Movement.RUNNING, classifyMovement(16.0, 150))   // fast, but with the feet of a runner
        assertEquals(Movement.VEHICLE, classifyMovement(25.0, 0))
        assertEquals(Movement.VEHICLE, classifyMovement(40.0, null))
        assertEquals(Movement.WALKING, classifyMovement(null, 105))
        assertEquals(Movement.WALKING, classifyMovement(5.5, 110))
        assertEquals(Movement.WALKING, classifyMovement(4.0, null))
        assertEquals(Movement.STILL, classifyMovement(0.2, 0))
        assertEquals(Movement.STILL, classifyMovement(null, null))
        assertEquals(Movement.STILL, classifyMovement(null, 5))
    }

    @Test fun runningIsLabelledAsRunning() {
        val s = outdoor()
        s.go(60, 3.0, 165)            // 10.8 km/h at 165 steps a minute
        val l = s.snap()
        assertEquals(Movement.RUNNING, l.movement)
        assertEquals(PaceBand.POWER, l.band)
        assertTrue(s.acc.finish(s.t, 1L, "x").runSec >= 50)
    }

    @Test fun indoorWalkUsesCadenceAndStride() {
        val acc = WalkAccumulator(WalkVenue.INDOOR, FREE_WALK, WalkBody(heightCm = 170), 0L, 0L)
        var t = 0L; var steps = 1000L; var f = 0.0
        repeat(120) { t += 1000; f += 2.0; steps = 1000 + f.toLong(); acc.onSteps(steps, t); acc.tick(t) }
        val l = acc.snapshot(t)
        assertEquals(GpsState.NOT_USED, l.gps)
        assertEquals(PaceBand.BRISK, l.band)                 // 120 steps a minute
        assertEquals(240.0, l.steps.toDouble(), 3.0)           // the first reading only sets the baseline
        // A 170 cm walker's step (41.4% of height), lengthened for 120 steps a minute.
        assertEquals(l.steps * WalkBody(heightCm = 170).stepM(120), l.distanceM, 3.0)
        assertEquals(Movement.WALKING, l.movement)
        assertTrue(l.route.isEmpty())
    }

    @Test fun outdoorWithoutLocationRunsOnSteps() {
        val acc = WalkAccumulator(WalkVenue.OUTDOOR, FREE_WALK, WalkBody(heightCm = 170), 0L, 0L, auto = true)
        acc.gpsAvailable = false
        var t = 0L; var f = 0.0
        repeat(180) { t += 1000; f += 1.8; acc.onSteps(5000 + f.toLong(), t); acc.tick(t) }   // 108 steps a minute
        val l = acc.snapshot(t)
        assertEquals(GpsState.NOT_USED, l.gps)
        assertEquals(PaceBand.MODERATE, l.band)
        assertTrue(l.distanceM > 200.0)
        assertEquals(l.steps * WalkBody(heightCm = 170).stepM(108), l.distanceM, 3.0)
        val rec = acc.finish(t, 1_000_000L, "w1")
        assertFalse(rec.hasRoute)
        assertTrue(rec.auto)
        assertTrue(rec.distanceM > 200)
    }

    @Test fun pausingStopsTheClockAndResumingDoesNotCountTheGap() {
        val s = outdoor()
        s.go(30, 1.5, 105)
        s.acc.pause(s.t)
        val a = s.snap()
        assertTrue(a.paused)
        s.t += 600_000L                      // ten minutes pass
        s.acc.tick(s.t)
        assertEquals(a.activeSec, s.snap().activeSec)
        s.acc.resume(s.t)
        s.go(30, 1.5, 105)
        val b = s.snap()
        assertEquals(60, b.activeSec)
        assertEquals(a.distanceM + 45.0, b.distanceM, 12.0)
        assertTrue(b.route.map { it.seg }.toSet().size == 2)     // a gap in the line, not a straight bridge
    }

    @Test fun planProgressAndAdherence() {
        val plan = walkPlanById("easy_20")
        val s = outdoor(plan)
        s.go(1200, 1.5, 105)       // 5.4 km/h the whole way: at or above the Easy target all through
        val l = s.snap()
        assertTrue(l.cursor.finished)
        val r = s.acc.finish(s.t, 2L, "id1")
        assertEquals(100, r.adherence)
        assertEquals(true, r.warmUpDone)
        assertEquals(true, r.coolDownDone)
        assertEquals("easy_20", r.planId)
        assertTrue(r.activeMinutes in 18..20)
    }

    @Test fun walkingTooSlowMissesTheTarget() {
        val plan = walkPlanById("brisk_30")
        val s = outdoor(plan)
        s.go(1800, 1.3, 100)      // 4.7 km/h: easy, never brisk
        val r = s.acc.finish(s.t, 2L, "id2")
        assertTrue("adherence ${r.adherence}", (r.adherence ?: 100) < 10)
    }

    @Test fun skippingTheWarmUpIsRecorded() {
        val plan = walkPlanById("easy_20").withoutWarmCool()
        val s = outdoor(plan)
        s.go(600, 1.5, 105)
        val r = s.acc.finish(s.t, 2L, "id3")
        assertNull(r.warmUpDone); assertNull(r.coolDownDone)
    }

    @Test fun finishedRecordCarriesTheTotals() {
        val s = outdoor(FREE_WALK, auto = true)
        s.go(300, 1.6, 110)
        val r = s.acc.finish(s.t, 1_700_000_300_000L, "walk1")
        assertTrue(r.auto)
        assertEquals(300, r.activeSec)
        assertEquals(480.0, r.distanceM.toDouble(), 20.0)
        assertTrue(r.hasRoute)
        assertTrue(r.avgKmh in 5.3..6.2)
        assertTrue(s.acc.lastRoute.size in 2..r.steps)
        assertTrue(r.kcal in 15..30)
        assertNull(r.adherence)
    }

    @Test fun calories() {
        // Calories come from the Compendium's METs for the speed (WalkEnergy), not from heart-rate zones.
        assertEquals(266.0, WalkEnergy.kcal(3.8, 70.0, 3600.0), 0.01)
        assertEquals(0.0, WalkEnergy.kcal(3.8, 70.0, 0.0), 0.0)
        assertTrue(WalkEnergy.met(6.0, running = false) > WalkEnergy.met(4.0, running = false))
        assertTrue(WalkEnergy.met(10.0, running = true) > WalkEnergy.met(6.0, running = false))
        assertEquals(70.0, WalkBody().kg, 0.0)
        assertEquals(82.0, WalkBody(weightKg = 82).kg, 0.0)
        assertEquals(70.0, WalkBody(weightKg = 5).kg, 0.0)
    }

    @Test fun routeSimplification() {
        val line = (0..100).map { RoutePoint(40.0 + it * 0.00001, -75.0) }
        assertEquals(2, simplifyRoute(line).size)
        // An L-shaped route keeps its corner.
        val l = (0..50).map { RoutePoint(40.0 + it * 0.00002, -75.0) } + (1..50).map { RoutePoint(40.001, -75.0 + it * 0.00002) }
        val simple = simplifyRoute(l)
        assertTrue(simple.size in 3..5)
        assertTrue(simple.any { Math.abs(it.lat - 40.001) < 1e-9 && Math.abs(it.lon + 75.0) < 1e-9 })
        // Segments stay separate.
        val two = (0..10).map { RoutePoint(40.0 + it * 0.00001, -75.0, seg = 0) } + (0..10).map { RoutePoint(41.0 + it * 0.00001, -75.0, seg = 1) }
        val out = simplifyRoute(two)
        assertEquals(4, out.size)
        assertEquals(setOf(0, 1), out.map { it.seg }.toSet())
        assertEquals(2, simplifyRoute(listOf(RoutePoint(1.0, 1.0), RoutePoint(2.0, 2.0))).size)
    }

    @Test fun distanceBetweenPoints() {
        assertEquals(111_195.0, haversineM(0.0, 0.0, 1.0, 0.0), 200.0)
        assertEquals(0.0, haversineM(40.0, -75.0, 40.0, -75.0), 0.0)
    }

    @Test fun formatting() {
        assertEquals("1:02:05", formatClock(3725))
        assertEquals("05:09", formatClock(309))
        assertEquals("1h 05m", formatMinutes(3900))
        assertEquals("42 min", formatMinutes(2520))
        assertEquals("15:00", formatPace(6.437, DistanceUnit.MILES))
        assertEquals("12:00", formatPace(5.0, DistanceUnit.KILOMETERS))
        assertEquals("--:--", formatPace(null, DistanceUnit.MILES))
        assertEquals("--:--", formatPace(0.3, DistanceUnit.MILES))
        assertEquals("/mi", paceUnitLabel(DistanceUnit.MILES))
        assertEquals("3.1", formatSpeed(5.0, DistanceUnit.MILES))
    }

    @Test fun coachLines() {
        val warm = walkPlanById("brisk_30").phases.first()
        assertTrue(coachLine(warm, PaceBand.BRISK).contains("Ease off"))
        assertTrue(coachLine(warm, PaceBand.EASY).contains("Start slow"))
        val main = walkPlanById("brisk_30").phases[1]
        assertTrue(coachLine(main, PaceBand.EASY).startsWith("Pick it up"))
        assertTrue(coachLine(main, PaceBand.BRISK).startsWith("On target"))
        assertTrue(coachLine(main, PaceBand.POWER).startsWith("On target"))
        val easyMain = walkPlanById("easy_20").phases[1]
        assertTrue(coachLine(easyMain, PaceBand.POWER).startsWith("Ease back"))
        assertTrue(coachLine(null, PaceBand.MODERATE).contains("active minutes"))
        assertTrue(coachLine(main, null).isNotBlank())
    }

    // ── Standing still pauses the walk by itself ─────────────────────────────

    /** Stands in one place for [seconds]: no footsteps, GPS wandering about with a reported speed of 0–3 km/h. */
    private fun Sim.stand(seconds: Int) {
        repeat(seconds) { i ->
            t += 1000
            val off = (i % 5 - 2) * 0.00001                       // up to about 2 m either side
            val kmh = (i % 4).toDouble()                          // 0, 1, 2, 3 km/h of drift
            acc.onFix(GpsFix(lat + off, lon + off, 8f, (kmh / 3.6).toFloat(), t))
            acc.tick(t)
        }
    }

    @Test fun standingOutdoorsWithGpsDriftStopsTheClockAndCalories() {
        val s = outdoor()
        s.stand(60)
        val l = s.snap()
        assertTrue("activeSec ${l.activeSec}", l.activeSec <= WalkAccumulator.FEET_STOPPED_MS / 1000)
        assertEquals(0, l.kcal)
        assertTrue(l.autoPaused)
        assertFalse(l.paused)
        assertNull(l.band)
        assertEquals(Movement.STILL, l.movement)
        assertTrue("stillSec ${l.stillSec}", l.stillSec >= 52)
        assertTrue(l.coach.startsWith("Not moving"))
        assertTrue("distance ${l.distanceM}", l.distanceM < 3.0)
        val r = s.acc.finish(s.t, 1L, "still")
        assertEquals(0, r.kcal)
        assertTrue(r.bandSec.all { it == 0 })
        assertEquals(0, r.movingSec)
    }

    @Test fun gpsSpeedWithoutFootstepsIsNeverWalking() {
        val s = outdoor()
        // A steady 3 km/h from the GPS (drift or a slow slide) with no footsteps at all: not a walk.
        repeat(30) { s.t += 1000; s.lat += 0.83 / 111_320.0; s.acc.onFix(GpsFix(s.lat, s.lon, 8f, 0.83f, s.t)); s.acc.tick(s.t) }
        val l = s.snap()
        assertNull(l.band)
        assertEquals(0, l.kcal)
        assertTrue(l.activeSec <= 8)
        assertNotEquals(Movement.WALKING, l.movement)
    }

    @Test fun standingAfterWalkingPausesAfterTheGraceAndAddsNoCalories() {
        val s = outdoor()
        s.go(60, 1.5, 105)
        val walked = s.snap()
        assertEquals(60, walked.activeSec)
        assertFalse(walked.autoPaused)
        s.stand(60)
        val stood = s.snap()
        assertTrue("grew ${stood.activeSec - walked.activeSec}", stood.activeSec - walked.activeSec <= 8)
        assertTrue(stood.autoPaused)
        // Calories may only grow during the few seconds of grace (the feet were moving moments ago).
        val graceKcal = stood.kcal - walked.kcal
        assertTrue("kcal while standing $graceKcal", graceKcal <= 1)
        val kcalAtPause = stood.kcal
        s.stand(60)
        assertEquals(kcalAtPause, s.snap().kcal)
        assertEquals(stood.activeSec, s.snap().activeSec)
    }

    @Test fun standingIndoorsStopsTheClockToo() {
        val acc = WalkAccumulator(WalkVenue.INDOOR, FREE_WALK, WalkBody(), 0L, 0L)
        var t = 0L
        acc.onSteps(1000, t)                                    // the first reading: only where counting starts
        repeat(60) { t += 1000; acc.onSteps(1000, t); acc.tick(t) }
        val l = acc.snapshot(t)
        assertTrue("activeSec ${l.activeSec}", l.activeSec <= 8)
        assertEquals(0, l.kcal)
        assertTrue(l.autoPaused)
        assertNull(l.band)
        assertEquals(0, l.steps)
    }

    @Test fun walkingAtCadence100CountsTimeAndActiveCalories() {
        val acc = WalkAccumulator(WalkVenue.INDOOR, FREE_WALK, WalkBody(weightKg = 70), 0L, 0L)
        var t = 0L; var f = 0.0
        repeat(600) { t += 1000; f += 100 / 60.0; acc.onSteps(1000 + f.toLong(), t); acc.tick(t) }
        val l = acc.snapshot(t)
        assertEquals(600, l.activeSec)
        assertFalse(l.autoPaused)
        assertEquals(PaceBand.MODERATE, l.band)
        // Ten minutes on a treadmill at the speed 100 steps a minute works out to, less the 1 MET of rest.
        val kmh = WalkBody(weightKg = 70).kmhAt(100)
        val expected = WalkEnergy.activeKcal(WalkEnergy.walkingMet(kmh, treadmill = true), 70.0, 600.0)
        assertEquals(expected, l.kcal.toDouble(), 2.0)
        assertTrue(l.kcal < WalkEnergy.kcal(WalkEnergy.walkingMet(kmh, treadmill = true), 70.0, 600.0))
    }

    @Test fun walkingAgainAfterStandingCarriesOnByItself() {
        val s = outdoor()
        s.go(60, 1.5, 105)
        s.stand(60)
        val stood = s.snap()
        assertTrue(stood.autoPaused)
        s.go(60, 1.5, 105)
        val l = s.snap()
        assertFalse(l.autoPaused)
        assertFalse(l.paused)
        assertNotNull(l.band)
        // Back on the clock within a couple of seconds of the first footsteps.
        assertTrue("resumed ${l.activeSec - stood.activeSec}", l.activeSec - stood.activeSec >= 56)
        assertTrue(l.kcal > stood.kcal)
        assertEquals(Movement.WALKING, l.movement)
    }

    @Test fun shiftingFromFootToFootDoesNotRestartTheClock() {
        val s = outdoor()
        s.go(30, 1.5, 105)
        s.stand(30)
        val a = s.snap()
        // One stray step while standing.
        s.go(1, 0.0, 60)
        s.stand(20)
        val b = s.snap()
        assertTrue(b.autoPaused)
        assertTrue("grew ${b.activeSec - a.activeSec}", b.activeSec - a.activeSec <= 1)
        assertEquals(a.kcal, b.kcal)
    }

    @Test fun manualPauseStillWorksAndIsNotTheSelfPause() {
        val s = outdoor()
        s.go(30, 1.5, 105)
        s.acc.pause(s.t)
        val a = s.snap()
        assertTrue(a.paused)
        assertFalse(a.autoPaused)
        assertEquals("Paused", a.coach)
        s.go(60, 1.5, 105)                                         // walking while paused counts for nothing
        assertEquals(a.activeSec, s.snap().activeSec)
        assertEquals(a.kcal, s.snap().kcal)
        s.acc.resume(s.t)
        s.go(30, 1.5, 105)
        assertEquals(60, s.snap().activeSec)
    }

    @Test fun aVehicleIsStillAVehicleNotStanding() {
        val s = outdoor()
        s.go(40, 1.5, 105)
        s.go(40, 20.0, 0)                                          // riding at 72 km/h, no footsteps
        val l = s.snap()
        assertEquals(Movement.VEHICLE, l.movement)
        assertFalse(l.autoPaused)
        assertTrue(l.vehicleSec > 15)
        assertTrue(l.coach.contains("vehicle"))
    }

    @Test fun activeCaloriesLeaveOutRest() {
        assertEquals(WalkEnergy.kcal(2.8, 70.0, 3600.0), WalkEnergy.activeKcal(3.8, 70.0, 3600.0), 1e-9)
        assertEquals(0.0, WalkEnergy.activeKcal(1.0, 70.0, 3600.0), 0.0)
        assertEquals(0.0, WalkEnergy.activeKcal(0.5, 70.0, 3600.0), 0.0)
    }

    @Test fun movingTimeAndTotalTimeWithSelfPausedStanding() {
        val bands = listOf(0, 0, 600, 0, 0)
        // A new walk: 600 s on the clock, all of it at a pace, and 120 s standing off the clock.
        val r = WalkRecord("a", 0L, 1L, WalkVenue.OUTDOOR, "free", 600, 120, 800, 1000, bands, 4.8, null, null, null, 30, true, "")
        assertEquals(600, r.movingSec)
        assertEquals(720, r.totalSec)
        // An older walk, where standing was counted on the clock.
        val old = WalkRecord("b", 0L, 1L, WalkVenue.OUTDOOR, "free", 720, 120, 800, 1000, bands, 4.8, null, null, null, 30, true, "")
        assertEquals(600, old.movingSec)
        assertEquals(720, old.totalSec)
    }

    // ── No footsteps to read (no step counter, or Physical activity not allowed) ──

    private fun noStepsOutdoor() = Sim(WalkAccumulator(WalkVenue.OUTDOOR, FREE_WALK, WalkBody(), 1_700_000_000_000L, 1_000L).also { it.stepSensor = false })

    @Test fun withoutFootstepsOutdoorsWalkingByGpsStillCounts() {
        val s = noStepsOutdoor()
        s.go(120, 1.4, 0)                                          // 5 km/h by GPS, no step readings
        val l = s.snap()
        assertTrue(l.noSteps)
        assertTrue("activeSec ${l.activeSec}", l.activeSec >= 100)
        assertFalse(l.autoPaused)
        assertNotNull(l.band)
        assertTrue(l.kcal > 0)
        assertTrue("distance ${l.distanceM}", l.distanceM > 120.0)
    }

    @Test fun withoutFootstepsOutdoorsGpsDriftBelowTheFloorIsStanding() {
        val s = noStepsOutdoor()
        s.go(60, 1.4, 0)
        val walked = s.snap()
        s.stand(60)                                                // drift of 0–3 km/h, about 1.5 in the middle
        val l = s.snap()
        assertTrue(l.autoPaused)
        assertTrue("grew ${l.activeSec - walked.activeSec}", l.activeSec - walked.activeSec <= 12)
        val k = l.kcal
        s.stand(60)
        assertEquals(k, s.snap().kcal)
        assertEquals(l.activeSec, s.snap().activeSec)
    }

    @Test fun withoutFootstepsIndoorsTheClockRunsAtTheSlowestWalk() {
        val acc = WalkAccumulator(WalkVenue.INDOOR, FREE_WALK, WalkBody(weightKg = 70), 0L, 0L)
        acc.stepSensor = false
        var t = 0L
        repeat(600) { t += 1000; acc.tick(t) }
        val l = acc.snapshot(t)
        assertTrue(l.noSteps)
        assertEquals(600, l.activeSec)
        assertFalse(l.autoPaused)
        assertEquals(WalkEnergy.activeKcal(WalkEnergy.STROLL_MET, 70.0, 600.0), l.kcal.toDouble(), 1.0)
        val r = acc.finish(t, 1L, "nosteps")
        assertEquals(600, r.movingSec)
        assertEquals(600, r.bandSec[PaceBand.STROLL.ordinal])
    }

    @Test fun withoutFootstepsOrLocationOutdoorsTheClockStillRuns() {
        val acc = WalkAccumulator(WalkVenue.OUTDOOR, FREE_WALK, WalkBody(), 0L, 0L)
        acc.stepSensor = false
        acc.gpsAvailable = false
        var t = 0L
        repeat(120) { t += 1000; acc.tick(t) }
        assertEquals(120, acc.snapshot(t).activeSec)
        assertTrue(acc.snapshot(t).kcal > 0)
    }

    @Test fun withAStepCounterTheFallbackNoteIsNotShown() {
        val s = outdoor()
        s.go(10, 1.4, 100)
        assertFalse(s.snap().noSteps)
    }
}
