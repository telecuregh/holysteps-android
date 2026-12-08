package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Random
import kotlin.math.abs
import kotlin.math.hypot

/** The map-privacy engine: along-route trims, private zones, stored randomness, recomputed numbers, and the attacks. */
class WalkPrivacyTest {
    private val baseLat = 39.95
    private val baseLon = -75.16

    /** A point [x] m east and [y] m north of the base. */
    private fun at(x: Double, y: Double, seg: Int = 0) = WalkPrivacy.moveM(baseLat, baseLon, y, x).let { RoutePoint(it.first, it.second, 2, seg) }

    /** Local meters (east, north) of a point. */
    private fun xy(p: RoutePoint): Pair<Double, Double> {
        val y = haversineM(baseLat, baseLon, p.lat, baseLon) * (if (p.lat >= baseLat) 1 else -1)
        val x = haversineM(baseLat, baseLon, baseLat, p.lon) * (if (p.lon >= baseLon) 1 else -1)
        return x to y
    }

    /** A line of points every [step] m through the given corners (meters). */
    private fun path(vararg corners: Pair<Double, Double>, step: Double = 20.0): List<RoutePoint> {
        val out = ArrayList<RoutePoint>()
        out += at(corners[0].first, corners[0].second)
        for (k in 1 until corners.size) {
            val (ax, ay) = corners[k - 1]; val (bx, by) = corners[k]
            val len = hypot(bx - ax, by - ay)
            val n = (len / step).toInt().coerceAtLeast(1)
            for (i in 1..n) out += at(ax + (bx - ax) * i / n, ay + (by - ay) * i / n)
        }
        return out
    }

    private fun record(distanceM: Int, steps: Int = 4000, activeSec: Int = 1800) = WalkRecord(
        id = "w1", startMs = 1_700_000_000_000L, endMs = 1_700_000_000_000L + activeSec * 1000L, venue = WalkVenue.OUTDOOR,
        planId = FREE_WALK.id, activeSec = activeSec, stillSec = 0, distanceM = distanceM, steps = steps,
        bandSec = List(PaceBand.entries.size) { 0 }, avgKmh = 5.0, adherence = null, warmUpDone = null, coolDownDone = null,
        kcal = 200, hasRoute = true, aiCheck = ""
    )

    private val noExtra = WalkShareSecret(WalkPrivacy.EXTRA_MIN_M, WalkPrivacy.EXTRA_MIN_M)

    @Test fun trimsAlongTheRouteAtBothEnds() {
        val route = path(0.0 to 0.0, 0.0 to 3000.0)
        val secret = WalkShareSecret(150, 250)
        val t = WalkPrivacy.trim(route, MapPrivacySettings(trimM = 400), secret)
        assertTrue(t.hiddenStartM >= 550.0 && t.hiddenStartM < 570.0)
        assertTrue(t.hiddenEndM >= 650.0 && t.hiddenEndM < 670.0)
        val first = xy(t.points.first()); val last = xy(t.points.last())
        assertTrue(first.second >= 549.0)
        assertTrue(3000.0 - last.second >= 649.0)
        // Measured along the route, not as a radius: a zigzag start hides 550 m of walking, though it ends close by.
        val zig = path(0.0 to 0.0, 0.0 to 200.0, 100.0 to 200.0, 100.0 to 0.0, 200.0 to 0.0, 200.0 to 3000.0)
        val tz = WalkPrivacy.trim(zig, MapPrivacySettings(trimM = 400), secret)
        assertTrue(tz.hiddenStartM >= 550.0)
        val fz = xy(tz.points.first())
        assertTrue("straight-line distance is less than the trim here", hypot(fz.first, fz.second) < 550.0)
    }

    @Test fun cutsSnapToRealPointsOfTheTrack() {
        val route = path(0.0 to 0.0, 0.0 to 1500.0, 1500.0 to 1500.0, step = 37.0)
        val t = WalkPrivacy.trim(route, MapPrivacySettings(), WalkShareSecret(180, 220))
        val original = route.map { it.lat to it.lon }.toSet()
        assertTrue(t.points.isNotEmpty())
        assertTrue(t.points.all { (it.lat to it.lon) in original })
        // The owner's mask matches what is drawn.
        assertEquals(t.visible.count { it }, t.visiblePoints)
    }

    @Test fun zonesClipEveryPointInsideThemAndApplyToOldWalks() {
        val route = path(0.0 to 0.0, 0.0 to 4000.0)
        val before = WalkPrivacy.trim(route, MapPrivacySettings(), noExtra)
        // A church zone in the middle, added after the walk: applied when the picture is drawn.
        val zone = PrivateZone("c", ZoneKind.CHURCH, at(0.0, 2000.0).lat, at(0.0, 2000.0).lon, 300)
        val after = WalkPrivacy.trim(route, MapPrivacySettings(zones = listOf(zone)), noExtra)
        assertTrue(before.points.any { haversineM(it.lat, it.lon, zone.lat, zone.lon) <= 300 })
        assertTrue(after.points.none { haversineM(it.lat, it.lon, zone.lat, zone.lon) <= 300 + WalkPrivacy.EXTRA_MIN_M - 1 })
        assertEquals(2, after.pieces.size)
        assertTrue(after.visibleM < before.visibleM - 600)
        // A long straight line with no point inside the zone still counts as passing through it.
        val hits = WalkPrivacy.zoneHits(listOf(at(0.0, 1000.0), at(0.0, 3000.0)), listOf(zone))
        assertTrue(hits.all { it })
    }

    @Test fun zoneCenterIsOffsetOnceAndStored() {
        val rng = Random(7)
        val home = at(0.0, 0.0)
        val z = WalkPrivacy.newZone("h", ZoneKind.HOME, home.lat, home.lon, 800, rng)
        val off = haversineM(home.lat, home.lon, z.lat, z.lon)
        assertTrue("offset $off", off >= 800 * WalkPrivacy.OFFSET_MIN_FRAC - 1 && off <= 800 * WalkPrivacy.OFFSET_MAX_FRAC + 1)
        assertTrue("the picked place is still well inside", off < 800 * 0.6)
        // Saved and read back: the same moved center, not a fresh draw.
        val st = MapPrivacyState(MapPrivacySettings(zones = listOf(z)))
        val back = WalkPrivacy.parse(WalkPrivacy.serialize(st))
        assertEquals(z.lat, back.settings.zones.single().lat, 1e-12)
        assertEquals(z.lon, back.settings.zones.single().lon, 1e-12)
        assertEquals(WalkPrivacy.parse(WalkPrivacy.serialize(back)).settings.zones, back.settings.zones)
        // Sizes are kept in range.
        assertEquals(WalkPrivacy.MIN_ZONE_M, WalkPrivacy.newZone("x", ZoneKind.OTHER, home.lat, home.lon, 50, rng).radiusM)
        assertEquals(WalkPrivacy.MAX_ZONE_M, WalkPrivacy.newZone("x", ZoneKind.OTHER, home.lat, home.lon, 99_999, rng).radiusM)
    }

    @Test fun eachWalkGetsOneStoredSecretSoSharesAreIdentical() {
        val rng = Random(3)
        var st = MapPrivacyState()
        val (s1, a) = WalkPrivacy.secretFor(st, "walk1", rng); st = s1
        val (s2, b) = WalkPrivacy.secretFor(st, "walk1", rng); st = s2
        assertEquals(a, b)
        assertSame(s1, s2)
        assertTrue(a.startExtraM in 100..300 && a.endExtraM in 100..300)
        // Survives saving.
        val back = WalkPrivacy.parse(WalkPrivacy.serialize(st.copy(walks = st.walks + ("walk2" to WalkShareSecret(111, 299, 900, null)))))
        assertEquals(a, back.walks["walk1"])
        assertEquals(WalkShareSecret(111, 299, 900, null), back.walks["walk2"])
        // The same walk trims the same way every time.
        val route = path(0.0 to 0.0, 0.0 to 2500.0, 800.0 to 2500.0)
        val x = WalkPrivacy.trim(route, back.settings, a); val y = WalkPrivacy.trim(route, back.settings, back.walks["walk1"]!!)
        assertEquals(x.points, y.points)
        assertTrue(x.visible.contentEquals(y.visible))
        // Many draws cover the range and never go outside it.
        val draws = (1..500).map { WalkPrivacy.drawSecret(rng) }
        assertTrue(draws.all { it.startExtraM in 100..300 && it.endExtraM in 100..300 })
        assertTrue(draws.map { it.startExtraM }.toSet().size > 50)
        // Bad input never breaks it.
        assertEquals(MapPrivacyState(), WalkPrivacy.parse("not json"))
        assertEquals(WalkPrivacy.MIN_TRIM_M, WalkPrivacy.parse("{\"trim\":5}").settings.trimM)
    }

    @Test fun perWalkTrimOverridesTheDefault() {
        val route = path(0.0 to 0.0, 0.0 to 4000.0)
        val d = WalkPrivacy.trim(route, MapPrivacySettings(trimM = 400), noExtra)
        val o = WalkPrivacy.trim(route, MapPrivacySettings(trimM = 400), noExtra.copy(startTrimM = 1200, endTrimM = 50))
        assertTrue(o.hiddenStartM >= 1300)
        assertTrue("never under the minimum", o.hiddenEndM >= WalkPrivacy.MIN_TRIM_M + WalkPrivacy.EXTRA_MIN_M)
        assertTrue(d.hiddenStartM < 520)
    }

    @Test fun sharedNumbersComeFromTheVisiblePartOnly() {
        val route = path(0.0 to 0.0, 0.0 to 3000.0)
        val t = WalkPrivacy.trim(route, MapPrivacySettings(trimM = 400), WalkShareSecret(100, 100))
        val r = record(distanceM = 3000, steps = 4000, activeSec = 1800)
        val s = WalkPrivacy.sharedStats(r, t, DistanceUnit.MILES, hidePace = true)
        val ratio = t.visibleM / t.fullM
        assertTrue(ratio < 0.7)
        // Distance: rounded down to 0.1 mi, never more than what's visible.
        assertTrue(s.distanceTenths / 10.0 <= t.visibleM / 1609.344)
        assertTrue(s.distanceTenths / 10.0 > t.visibleM / 1609.344 - 0.1)
        // Steps and minutes scaled to the visible share and rounded down.
        assertTrue(s.steps <= 4000 * ratio && s.steps > 4000 * ratio - 10)
        assertEquals(0, s.steps % 10)
        assertTrue(s.minutes <= 30 * ratio && s.minutes >= 30 * ratio - 1)
        assertNull(s.paceSecPerUnit)
        val withPace = WalkPrivacy.sharedStats(r, t, DistanceUnit.MILES, hidePace = false)
        assertNotNull(withPace.paceSecPerUnit)
        // Same pace as the whole walk (time and distance scaled together): 1800 s per 3 km is 16:05 a mile.
        assertEquals(1800 / (3.0 / 1.609344), withPace.paceSecPerUnit!!.toDouble(), 15.0)
        // Kilometers, too.
        val km = WalkPrivacy.sharedStats(r, t, DistanceUnit.KILOMETERS, hidePace = true)
        assertTrue(km.distanceTenths / 10.0 <= t.visibleM / 1000.0)
        // Elevation isn't recorded, so nothing about it is printed; the coarse card rounds the whole walk down.
        val c = WalkPrivacy.coarseStats(r, DistanceUnit.MILES)
        assertEquals("1.5", c.distanceText)
        assertEquals(4000, c.steps); assertEquals(30, c.minutes); assertNull(c.paceSecPerUnit)
        assertEquals("Under 0.5", WalkPrivacy.coarseStats(record(distanceM = 700), DistanceUnit.MILES).distanceText)
    }

    @Test fun tooLittleLeftHidesTheMap() {
        // 1.2 km: 500 m off each end leaves about 200 m.
        val short = WalkPrivacy.trim(path(0.0 to 0.0, 0.0 to 1200.0), MapPrivacySettings(), noExtra)
        assertTrue(short.tooShort)
        // Long enough, but only a few points left (a sparse track).
        val sparse = WalkPrivacy.trim(path(0.0 to 0.0, 0.0 to 3000.0, step = 250.0), MapPrivacySettings(), noExtra)
        assertTrue(sparse.visibleM >= 300)
        assertTrue(sparse.visiblePoints < 10)
        assertTrue(sparse.tooShort)
        // A walk that stays inside the home zone shows nothing at all.
        val zone = PrivateZone("h", ZoneKind.HOME, baseLat, baseLon, 1600)
        val inside = WalkPrivacy.trim(path(0.0 to 0.0, 0.0 to 1200.0, 600.0 to 1200.0, 0.0 to 0.0), MapPrivacySettings(zones = listOf(zone)), noExtra)
        assertTrue(inside.pieces.isEmpty())
        assertTrue(inside.tooShort)
        assertTrue(inside.visible.none { it })
        // And a long walk is fine.
        assertFalse(WalkPrivacy.trim(path(0.0 to 0.0, 0.0 to 3000.0), MapPrivacySettings(), noExtra).tooShort)
        // Nothing to trim.
        assertTrue(WalkPrivacy.trim(emptyList(), MapPrivacySettings(), noExtra).tooShort)
    }

    @Test fun segmentsAreNeverJoinedAcrossAGap() {
        val a = path(0.0 to 0.0, 0.0 to 2000.0)
        val b = path(500.0 to 2000.0, 500.0 to 4000.0).map { it.copy(seg = 1) }
        val t = WalkPrivacy.trim(a + b, MapPrivacySettings(), noExtra)
        assertEquals(2, t.pieces.size)
        assertTrue(t.visibleM < WalkPrivacy.fullLength(a + b))
    }

    // ── Attacks ─────────────────────────────────────────────────────────────

    /** A walk on a 100 m street grid that leaves home, wanders 2–4 km and comes back. */
    private fun gridWalk(rng: Random, hx: Double, hy: Double): List<RoutePoint> {
        val corners = ArrayList<Pair<Double, Double>>()
        var x = hx; var y = hy
        corners += x to y
        val dirs = listOf(1.0 to 0.0, -1.0 to 0.0, 0.0 to 1.0, 0.0 to -1.0)
        var d = dirs[rng.nextInt(4)]
        var walked = 0.0
        val target = 2000.0 + rng.nextInt(2000)
        var first = true
        while (walked < target) {
            val len = if (first) 100.0 * (9 + rng.nextInt(8)) else 100.0 * (2 + rng.nextInt(6))
            first = false
            x += d.first * len; y += d.second * len; walked += len
            corners += x to y
            // Turn left or right.
            d = if (d.first != 0.0) dirs[2 + rng.nextInt(2)] else dirs[rng.nextInt(2)]
        }
        // Home again: across, then along.
        if (x != hx) corners += hx to y
        if (y != hy) corners += hx to hy
        return path(*corners.toTypedArray())
    }

    /** Least-squares circle through the points (Kåsa), as in Hassan et al.'s intersection attack. Returns the center. */
    private fun circleFit(pts: List<Pair<Double, Double>>): Pair<Double, Double> {
        // Solve for D, E, F in x² + y² + Dx + Ey + F = 0.
        val m = Array(3) { DoubleArray(3) }; val v = DoubleArray(3)
        for ((x, y) in pts) {
            val row = doubleArrayOf(x, y, 1.0); val rhs = -(x * x + y * y)
            for (i in 0..2) { for (j in 0..2) m[i][j] += row[i] * row[j]; v[i] += row[i] * rhs }
        }
        for (c in 0..2) {
            val p = (c..2).maxByOrNull { abs(m[it][c]) }!!
            val tmp = m[c]; m[c] = m[p]; m[p] = tmp; val tv = v[c]; v[c] = v[p]; v[p] = tv
            for (r in 0..2) if (r != c) {
                val f = m[r][c] / m[c][c]
                for (k in c..2) m[r][k] -= f * m[c][k]
                v[r] -= f * v[c]
            }
        }
        return -v[0] / m[0][0] / 2 to -v[1] / m[1][1] / 2
    }

    @Test fun intersectionAttackFailsWithTheZoneOn() {
        for (trial in 0 until 25) {
            val rng = Random(1000L + trial)
            val hx = rng.nextInt(400) - 200.0; val hy = rng.nextInt(400) - 200.0
            val home = at(hx, hy)
            val zone = WalkPrivacy.newZone("h", ZoneKind.HOME, home.lat, home.lon, WalkPrivacy.DEFAULT_ZONE_M, rng)
            val settings = MapPrivacySettings(zones = listOf(zone))
            val walks = (0 until 10).map { gridWalk(rng, hx, hy) }
            val ends = ArrayList<Pair<Double, Double>>()
            val naive = ArrayList<Pair<Double, Double>>()
            for (w in walks) {
                val secret = WalkPrivacy.drawSecret(rng)
                val t = WalkPrivacy.trim(w, settings, secret)
                if (t.pieces.isEmpty()) continue
                ends += xy(t.points.first()); ends += xy(t.points.last())
                // Nothing shown is near home.
                assertTrue(t.points.none { haversineM(it.lat, it.lon, home.lat, home.lon) < 400 })
                // Shared distance never includes the hidden part.
                val s = WalkPrivacy.sharedStats(record(WalkPrivacy.fullLength(w).toInt()), t, DistanceUnit.MILES, hidePace = true)
                assertTrue(s.distanceTenths / 10.0 * 1609.344 <= t.fullM - t.hiddenStartM - t.hiddenEndM + 1e-6)
                assertTrue(s.distanceTenths / 10.0 * 1609.344 <= t.visibleM + 1e-6)
                // The naive version (circle centered on home, cut exactly at its edge), for comparison.
                val i0 = w.indexOfFirst { haversineM(it.lat, it.lon, home.lat, home.lon) > 800 }
                val i1 = w.indexOfLast { haversineM(it.lat, it.lon, home.lat, home.lon) > 800 }
                if (i0 >= 0) { naive += xy(w[i0]); naive += xy(w[i1]) }
            }
            assertTrue("trial $trial: some walks show a map", ends.size >= 10)
            val (nx, ny) = circleFit(naive)
            assertTrue("trial $trial: the attack does find home without the defenses (${hypot(nx - hx, ny - hy)} m)", hypot(nx - hx, ny - hy) < 60)
            val (cx, cy) = circleFit(ends)
            val miss = hypot(cx - hx, cy - hy)
            assertTrue("trial $trial: circle fit lands $miss m from home", miss > 200)
        }
    }
}
