package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone
import kotlin.math.exp

/** Training analytics: splits, elevation, best efforts, Effort (TRIMP and METs), Fitness & Freshness, goals, recap. */
class WalkAnalyticsTest {
    private val utc = TimeZone.getTimeZone("UTC")

    private fun ms(ymd: String, hour: Int = 8): Long = java.time.LocalDate.parse(ymd).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() + hour * 3_600_000L

    private fun walk(id: String, day: String, distanceM: Int, activeSec: Int, steps: Int = distanceM * 13 / 10, stillSec: Int = 0,
                     bandSec: List<Int> = listOf(0, 0, activeSec - stillSec, 0, 0)) = WalkRecord(
        id = id, startMs = ms(day), endMs = ms(day) + activeSec * 1000L, venue = WalkVenue.OUTDOOR, planId = FREE_WALK.id,
        activeSec = activeSec, stillSec = stillSec, distanceM = distanceM, steps = steps, bandSec = bandSec,
        avgKmh = if (activeSec > 0) distanceM / 1000.0 / (activeSec / 3600.0) else 0.0, adherence = null, warmUpDone = null,
        coolDownDone = null, kcal = 0, hasRoute = true, aiCheck = ""
    )

    /** A straight route with a point every [stepM] meters, [secPerM] seconds a meter, and an altitude for each meter. */
    private fun route(totalM: Int, stepM: Int = 50, secPerM: (Int) -> Double = { 0.6 }, alt: (Int) -> Float = { Float.NaN }): List<RoutePoint> {
        var t = 0.0
        return (0..totalM step stepM).map { m ->
            if (m > 0) t += (m - stepM until m).sumOf { secPerM(it) }
            RoutePoint(40.0 + m / 111_320.0, -75.0, 2, 0, tSec = t.toInt(), dM = m, altM = alt(m))
        }
    }

    // ── Splits ──

    @Test fun kilometerSplitsWithPartialLast() {
        val s = walkSplits(route(2500), 1000.0)
        assertEquals(3, s.size)
        assertEquals(600, s[0].seconds); assertEquals(600, s[1].seconds)
        assertFalse(s[0].partial)
        assertTrue(s[2].partial)
        assertEquals(500.0, s[2].meters, 0.5)
        assertEquals(300, s[2].seconds)
        assertEquals(6.0, s[0].kmh, 0.01)
    }

    @Test fun mileSplitsInterpolateBetweenPoints() {
        val s = walkSplits(route(3500), METERS_PER_MILE)
        assertEquals(3, s.size)
        assertEquals((METERS_PER_MILE * 0.6), s[0].seconds.toDouble(), 1.5)
        assertEquals((3500 - 2 * METERS_PER_MILE), s[2].meters, 0.5)
        // 3,300 m leaves 81 m, under a tenth of a mile: two splits.
        assertEquals(2, walkSplits(route(3300), METERS_PER_MILE).size)
    }

    @Test fun tinyTailIsDropped() {
        // 2,050 m in km splits: the last 50 m is under a tenth of a split and is left off.
        assertEquals(2, walkSplits(route(2050), 1000.0).size)
    }

    @Test fun oldRoutesWithoutTimingHaveNoSplits() {
        val old = (0..20).map { RoutePoint(40.0 + it * 0.001, -75.0) }
        assertTrue(walkSplits(old, 1000.0).isEmpty())
        assertFalse(walkElevation(old).hasData)
    }

    @Test fun splitsCarryTheirClimb() {
        // Up 20 m over the first km, down 20 m over the second.
        val r = route(2000, alt = { m -> if (m <= 1000) m / 50f else (2000 - m) / 50f })
        val s = walkSplits(r, 1000.0)
        // Counted in steps of at least 3 m, so up to 3 m at the very top can stay uncounted.
        assertEquals(20.0, s[0].gainM, 3.0); assertEquals(0.0, s[0].lossM, 1e-9)
        assertEquals(0.0, s[1].gainM, 1e-9); assertEquals(20.0, s[1].lossM, 3.0)
    }

    // ── Elevation ──

    @Test fun climbHysteresisIgnoresWobble() {
        val wobble = listOf(100.0, 101.0, 99.5, 100.8, 99.2, 100.5)
        assertEquals(0.0 to 0.0, climb(wobble))
        val (g, l) = climb(listOf(100.0, 105.0, 110.0, 130.0, 120.0, 110.0))
        assertEquals(30.0, g, 1e-9); assertEquals(20.0, l, 1e-9)
    }

    @Test fun elevationGainAndLoss() {
        val r = route(3000, alt = { m -> when { m <= 1000 -> 50f + m * 0.03f; m <= 2000 -> 80f; else -> 80f - (m - 2000) * 0.02f } })
        val e = walkElevation(r)
        assertTrue(e.hasData)
        assertEquals(30.0, e.gainM, 3.0)
        assertEquals(20.0, e.lossM, 3.0)
        assertEquals(3000.0, e.profile.last().first, 1e-9)
    }

    // ── Best efforts ──

    @Test fun fastestMileFindsTheQuickestStretch() {
        // 1 km easy (0.6 s/m), then 2 km brisk (0.45 s/m), then 1 km easy.
        val r = route(4000, stepM = 10, secPerM = { m -> if (m in 1000 until 3000) 0.45 else 0.6 })
        val w = walk("a", "2026-03-02", 4000, r.last().tSec)
        val mile = fastestWithin(w, r, METERS_PER_MILE)!!
        assertEquals(METERS_PER_MILE * 0.45, mile.toDouble(), 3.0)
        assertNull(fastestWithin(w, r, 5000.0))
    }

    @Test fun withoutARouteBestEffortsUseAveragePace() {
        val w = walk("b", "2026-03-03", 5000, 3000)
        assertEquals(3000, fastestWithin(w, emptyList(), 5000.0))
        assertEquals(3000 * METERS_PER_MILE / 5000, fastestWithin(w, emptyList(), METERS_PER_MILE)!!.toDouble(), 1.0)
    }

    @Test fun bestEffortsPickTheRecordHolders() {
        val slow = walk("slow", "2026-03-01", 5200, 3600)
        val fast = walk("fast", "2026-03-02", 5100, 3000)
        val long = walk("long", "2026-03-04", 11000, 8000)
        val bests = bestEfforts(listOf(slow, fast, long), { emptyList() }, mapOf("2026-03-01" to 9000, "2026-03-04" to 15000))
        fun of(k: String) = bests.firstOrNull { it.key == k }
        assertEquals("long", of("TEN_K")!!.walkId)
        assertEquals("long", of("LONGEST")!!.walkId)
        assertEquals("2026-03-04", of("STEPS_DAY")!!.day)
        assertEquals(15000L, of("STEPS_DAY")!!.value)
        // 5K and mile: fast covers 5 km in 3000×5000/5100 ≈ 2,941 s; long needs 8000×5000/11000 ≈ 3,636 s.
        assertEquals("fast", of("FIVE_K")!!.walkId)
        assertEquals(2941L, of("FIVE_K")!!.value)
        assertEquals("fast", of("MILE")!!.walkId)
        assertTrue(bestsHeldBy("slow", bests).isEmpty())
        assertEquals(setOf("MILE", "FIVE_K"), bestsHeldBy("fast", bests).map { it.key }.toSet())
        assertEquals(setOf("TEN_K", "LONGEST"), bestsHeldBy("long", bests).map { it.key }.toSet())
    }

    // ── Effort ──

    @Test fun trimpMatchesBanister() {
        // 30 one-minute samples at a heart-rate reserve of 0.5 (rest 60, max 180 → 120 bpm), a man: k = 1.92.
        val samples = (0..30).map { it * 60_000L to 120 }
        val t = trimp(samples, 60, 180, female = false)
        assertEquals(30 * 0.5 * 0.64 * exp(1.92 * 0.5), t, 0.01)
        val w = trimp(samples, 60, 180, female = true)
        assertEquals(30 * 0.5 * 0.64 * exp(1.67 * 0.5), w, 0.01)
    }

    @Test fun zonesAndMaxHeartRate() {
        assertEquals(180, maxHeartRate(1986, 2026))      // 208 − 0.7 × 40
        assertEquals(180, maxHeartRate(0, 2026))         // unknown age: 40
        assertEquals(0, hrZone(100, 180)); assertEquals(2, hrZone(130, 180)); assertEquals(4, hrZone(170, 180))
        val secs = hrZoneSeconds(listOf(0L to 100, 60_000L to 130, 120_000L to 170), 180)
        assertEquals(60, secs[0]); assertEquals(60, secs[2]); assertEquals(5, secs[4])
        // A gap longer than a minute counts as a minute.
        assertEquals(60, hrZoneSeconds(listOf(0L to 100, 600_000L to 100), 180)[0] - 5)
    }

    @Test fun effortFallsBackToMetsWithoutHeartRate() {
        val w = walk("c", "2026-03-05", 2500, 1800)          // 30 min in the Moderate band
        val e = walkEffort(w, emptyList(), null, 180, false)
        assertFalse(e.fromHeart)
        // Moderate band ≈ 4.8 km/h ≈ 3.8 METs: (3.8 − 1) × 30 × 0.2 ≈ 17.
        assertEquals(16.0, e.score.toDouble(), 2.0)
        val hr = (0..30).map { ms("2026-03-05") + it * 60_000L to 120 }
        assertTrue(walkEffort(w, hr, 60, 180, false).fromHeart)
    }

    // ── Fitness & Freshness ──

    @Test fun ctlAtlTsbOneDay() {
        val f = fitnessFreshness(mapOf("2026-03-10" to 100.0), listOf("2026-03-10"), warmUp = 0).single()
        assertEquals(100 * (1 - exp(-1.0 / 42)), f.fitness, 1e-9)
        assertEquals(100 * (1 - exp(-1.0 / 7)), f.fatigue, 1e-9)
        assertEquals(f.fitness - f.fatigue, f.form, 1e-12)
        assertTrue(f.form < 0)
    }

    @Test fun steadyLoadConvergesAndRestFreshens() {
        val start = java.time.LocalDate.parse("2026-01-01")
        val days = (0 until 200).map { start.plusDays(it.toLong()).toString() }
        val loads = days.take(180).associateWith { 30.0 }
        val s = fitnessFreshness(loads, days, warmUp = 0)
        val day179 = s[179]
        assertEquals(30.0, day179.fitness, 0.5)
        assertEquals(30.0, day179.fatigue, 0.01)
        assertEquals(0.0, day179.form, 0.5)
        // Ten days of rest: fatigue falls much faster than fitness, so form turns positive.
        assertTrue(s[189].form > 5)
        assertTrue(formSentence(s[189]).startsWith("Fresh"))
    }

    @Test fun dailyLoadsSumAWalksDay() {
        val a = walk("a", "2026-03-05", 2500, 1800); val b = walk("b", "2026-03-05", 1000, 600)
        val loads = dailyLoads(listOf(a, b), utc)
        assertEquals((metEffort(a) + metEffort(b)).toDouble(), loads["2026-03-05"]!!, 1e-9)
    }

    // ── Goals ──

    @Test fun periodStarts() {
        assertEquals("2026-12-07", periodStart(GoalPeriod.WEEK, "2026-12-09"))    // a Wednesday → Monday
        assertEquals("2026-12-07", periodStart(GoalPeriod.WEEK, "2026-12-07"))
        assertEquals("2026-12-01", periodStart(GoalPeriod.MONTH, "2026-12-09"))
        assertEquals("2026-01-01", periodStart(GoalPeriod.YEAR, "2026-12-09"))
    }

    @Test fun goalProgressAndRings() {
        val records = listOf(walk("old", "2026-12-06", 3000, 1800), walk("a", "2026-12-07", 4000, 2400), walk("b", "2026-12-09", 2000, 1200))
        val steps = mapOf("2026-12-06" to 9000, "2026-12-07" to 8000, "2026-12-08" to 6000, "2026-12-09" to 1000)
        val p = goalProgress(GoalPeriod.WEEK, "2026-12-09", records, steps, todaySteps = 4000, tz = utc)
        assertEquals(2, p.walks)
        assertEquals(6.0, p.distanceKm, 1e-9)
        assertEquals(60, p.minutes)
        assertEquals(8000 + 6000 + 4000, p.steps)     // today: the live count when it's ahead of the stored one
        val rings = p.fractions(GoalSet(distanceKm = 12.0, minutes = 30, walks = 0, steps = 36000)).toMap()
        assertEquals(setOf("steps", "time", "distance"), rings.keys)
        assertEquals(0.5f, rings["steps"]!!, 1e-6f)
        assertEquals(1f, rings["time"]!!, 1e-6f)       // capped at a full ring
        assertEquals(0.5f, rings["distance"]!!, 1e-6f)
    }

    @Test fun goalsRoundTrip() {
        val g = WalkGoals(GoalSet(10.5, 150, 4, 50000), GoalSet(), GoalSet(1000.0, 0, 200, 3_000_000))
        assertEquals(g, WalkGoals.parse(g.serialize()))
        assertEquals(WalkGoals(), WalkGoals.parse(null))
        assertEquals(WalkGoals(), WalkGoals.parse("garbage"))
        assertTrue(GoalSet().isEmpty)
    }

    // ── Training log and recap ──

    @Test fun trainingLogWeeks() {
        val log = trainingLog(listOf(walk("a", "2026-12-07", 3000, 1800), walk("b", "2026-12-07", 1000, 600)), "2026-12-09", 2, utc)
        assertEquals(2, log.size)
        assertEquals("2026-11-30", log[0][0].first)
        assertEquals("2026-12-07" to 4000, log[1][0])
        assertEquals(-1, log[1][6].second)    // Sunday hasn't happened yet
    }

    @Test fun yearRecapTotals() {
        val steps = mapOf("2026-01-01" to 8000, "2026-01-02" to 8000, "2026-01-03" to 8000, "2026-01-05" to 9000, "2026-02-01" to 3000, "2025-12-31" to 20000)
        val r = yearRecap(2026, listOf(walk("a", "2026-01-02", 6000, 3600), walk("x", "2025-12-31", 9000, 5000)), steps, 7500, utc)
        assertEquals(36000L, r.steps)
        assertEquals(1, r.walks)
        assertEquals("a", r.longestWalk!!.id)
        assertEquals(3, r.longestStreak)
        assertEquals(4, r.goalDays)
        assertEquals(1, r.topMonth)
        assertEquals(33000L, r.topMonthSteps)
        assertEquals(0, longestRun(emptyList()))
    }

    // ── Routes keep their timing through storage ──

    @Test fun routeRoundTripKeepsTimingAndAltitude() {
        val pts = listOf(RoutePoint(40.0, -75.0, 2, 0, 0, 0, 12.5f), RoutePoint(40.001, -75.0, 2, 0, 60, 111, Float.NaN), RoutePoint(40.002, -75.0))
        val back = parseRoute(serializeRoute(pts))
        assertEquals(3, back.size)
        assertEquals(60, back[1].tSec); assertEquals(111, back[1].dM); assertTrue(back[1].altM.isNaN())
        assertEquals(12.5f, back[0].altM, 0.05f)
        assertEquals(-1, back[2].tSec)
        // Old four-field lines still read.
        assertEquals(1, parseRoute("40.00000,-75.00000,2,0").size)
    }
}
