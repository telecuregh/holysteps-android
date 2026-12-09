package com.holysteps.app.logic

import com.holysteps.app.security.LocationRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What a recorded walk's GPS fixes are worth (LocationRules): the decisions behind LocationIntegrityChecker. */
class LocationRulesTest {
    private val lat = 40.0
    private val lon = -75.0
    /** About 1.1 m of latitude. */
    private val step = 0.00001

    @Test fun aMockFixIsSaidToBeOne() {
        val r = LocationRules()
        assertTrue(r.onFix(mock = true, lat, lon, fixMs = 1_000, speedMps = 1.4f, nowMs = 1_000).mock)
        assertFalse(r.onFix(mock = false, lat, lon, fixMs = 2_000, speedMps = 1.4f, nowMs = 2_000).mock)
    }

    @Test fun aJumpNoVehicleCouldMakeIsATeleport() {
        val r = LocationRules()
        assertFalse(r.onFix(false, lat, lon, 1_000, null, 1_000).teleport)                     // the first fix has nothing before it
        assertFalse(r.onFix(false, lat + 2 * step, lon, 2_000, null, 2_000).teleport)          // a step
        assertFalse(r.onFix(false, lat + 0.0006, lon, 4_000, null, 4_000).teleport)            // a train: about 120 km/h
        assertTrue(r.onFix(false, lat + 0.01, lon, 5_000, null, 5_000).teleport)               // a kilometer in a second
        // A long silence (a tunnel) says nothing, and neither do two fixes with the same time stamp.
        assertFalse(r.onFix(false, lat + 0.5, lon, 5_000 + 301_000, null, 5_000 + 301_000).teleport)
        assertFalse(r.onFix(false, lat + 0.9, lon, 5_000 + 301_000, null, 5_000 + 301_000).teleport)
    }

    /** Feeds the motion sensor for [ms] up to [untilMs], about five readings a second. [still]: lying on a table. */
    private fun motion(r: LocationRules, untilMs: Long, ms: Long, still: Boolean) {
        var t = untilMs - ms
        var i = 0
        while (t <= untilMs) { r.onAccel(if (still) 0.01f * (i % 2) else if (i % 2 == 0) 2.5f else -1.5f, t); t += 200; i++ }
    }

    @Test fun movingByGpsOnAPhoneThatLiesStillOnlyCountsOnceItHasLasted() {
        val r = LocationRules()
        var now = 100_000L
        motion(r, now, 5_000, still = true)
        assertFalse(r.onFix(false, lat, lon, now, 8f, now).stillButMoving)                     // just begun
        for (i in 1..29) { now += 1_000; motion(r, now, 1_000, still = true); assertFalse(r.onFix(false, lat, lon, now, 8f, now).stillButMoving) }
        now += 1_500; motion(r, now, 1_500, still = true)
        assertTrue(r.onFix(false, lat, lon, now, 8f, now).stillButMoving)                      // half a minute of it
        // The phone is picked up: over.
        now += 3_000; motion(r, now, 6_000, still = false)
        assertFalse(r.onFix(false, lat, lon, now, 8f, now).stillButMoving)
    }

    @Test fun aWalkingPhoneOrAStandingOneIsNeverAMismatch() {
        val walking = LocationRules()
        var now = 50_000L
        for (i in 0..60) { now += 1_000; motion(walking, now, 1_000, still = false); assertFalse(walking.onFix(false, lat, lon, now, 1.4f, now).stillButMoving) }
        val standing = LocationRules()
        for (i in 0..60) { now += 1_000; motion(standing, now, 1_000, still = true); assertFalse(standing.onFix(false, lat, lon, now, 0.2f, now).stillButMoving) }
    }

    @Test fun oldSensorReadingsAreNotHeldAgainstAWalk() {
        val r = LocationRules()
        assertNull(r.recentMotion(10_000))                                 // the sensor hasn't said anything
        motion(r, 20_000, 5_000, still = true)
        assertNotNull(r.recentMotion(20_000))
        assertNull(r.recentMotion(23_000))                                 // its newest reading is three seconds old
        // With the screen off the readings came late: the GPS moves, but nothing recent says the phone is still.
        var now = 60_000L
        for (i in 0..60) { now += 1_000; assertFalse(r.onFix(false, lat, lon, now, 8f, now).stillButMoving) }
        // And no speed from the GPS means nothing to compare.
        motion(r, now, 5_000, still = true)
        for (i in 0..40) { now += 1_000; motion(r, now, 1_000, still = true); assertFalse(r.onFix(false, lat, lon, now, null, now).stillButMoving) }
    }
}
