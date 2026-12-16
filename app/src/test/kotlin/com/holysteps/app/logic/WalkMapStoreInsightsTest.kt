package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class WalkMapStoreInsightsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val tile = 256.0

    // ── Map math ──────────────────────────────────────────────────────────
    @Test fun worldCoordinates() {
        assertEquals(tile / 2, MapMath.worldX(0.0, 0, tile), 1e-9)
        assertEquals(tile / 2, MapMath.worldY(0.0, 0, tile), 1e-9)
        assertEquals(tile, MapMath.worldX(180.0, 0, tile), 1e-9)
        assertEquals(0.0, MapMath.worldX(-180.0, 3, tile), 1e-9)
        val lat = 40.7128; val lon = -74.0060
        assertEquals(lon, MapMath.lonAt(MapMath.worldX(lon, 14, tile), 14, tile), 1e-9)
        assertEquals(lat, MapMath.latAt(MapMath.worldY(lat, 14, tile), 14, tile), 1e-9)
        // Poles are clamped, never infinite.
        assertTrue(MapMath.worldY(90.0, 5, tile).isFinite())
    }

    @Test fun fitZoomChoosesTheLargestZoomThatFits() {
        val b = RouteBounds(40.7000, 40.7100, -74.0100, -74.0000)           // about 1 km
        val z = MapMath.fitZoom(b.minLat, b.maxLat, b.minLon, b.maxLon, 800.0, 600.0, 40.0, tile)
        val wAt = { zz: Int -> Math.abs(MapMath.worldX(b.maxLon, zz, tile) - MapMath.worldX(b.minLon, zz, tile)) }
        assertTrue(wAt(z) <= 720.0)
        assertTrue(z == MapMath.MAX_ZOOM || wAt(z + 1) > 720.0 || Math.abs(MapMath.worldY(b.minLat, z + 1, tile) - MapMath.worldY(b.maxLat, z + 1, tile)) > 520.0)
        // A route across a continent is clamped to the minimum.
        assertEquals(MapMath.MIN_ZOOM, MapMath.fitZoom(-40.0, 60.0, -120.0, 150.0, 300.0, 300.0, 10.0, tile))
    }

    @Test fun tilesCoverTheView() {
        val w = 800.0; val h = 600.0
        val placed = MapMath.tilesFor(51.5, -0.12, 15, w, h, tile)
        assertTrue(placed.isNotEmpty())
        assertTrue(placed.minOf { it.left } <= 0.0 && placed.maxOf { it.left } + tile >= w)
        assertTrue(placed.minOf { it.top } <= 0.0 && placed.maxOf { it.top } + tile >= h)
        assertEquals(placed.size, placed.map { it.tile }.toSet().size)
        assertTrue(placed.all { it.tile.x in 0 until (1 shl 15) && it.tile.y in 0 until (1 shl 15) })
    }

    @Test fun tilesWrapAcrossTheDateLine() {
        val placed = MapMath.tilesFor(0.0, 179.99, 3, 800.0, 400.0, tile)
        assertTrue(placed.any { it.tile.x == 0 })
        assertTrue(placed.any { it.tile.x == 7 })
    }

    @Test fun projectionPutsTheCenterInTheMiddle() {
        val (x, y) = MapMath.project(48.85, 2.35, 48.85, 2.35, 16, 400.0, 300.0, tile)
        assertEquals(200.0, x, 1e-6); assertEquals(150.0, y, 1e-6)
        val (x2, y2) = MapMath.project(48.851, 2.351, 48.85, 2.35, 16, 400.0, 300.0, tile)
        assertTrue(x2 > 200.0 && y2 < 150.0)                                 // north-east is up and to the right
    }

    @Test fun boundsOfASinglePointAreNotZeroSized() {
        val b = RouteBounds.of(listOf(RoutePoint(10.0, 20.0)))!!
        assertTrue(b.maxLat > b.minLat && b.maxLon > b.minLon)
        assertNull(RouteBounds.of(emptyList()))
        assertEquals("https://holysteps.org/holysteps/api/tiles/15/16371/10895.png", MapTiles.proxyUrl(MapMath.TileId(15, 16371, 10895)))
    }

    // ── Storage ───────────────────────────────────────────────────────────
    private fun rec(id: String, start: Long, band: List<Int> = listOf(60, 120, 300, 200, 0), activeSec: Int = 1200, steps: Int = 2500,
                    adherence: Int? = null, warm: Boolean? = null, cool: Boolean? = null, auto: Boolean = false, hasRoute: Boolean = true,
                    still: Int = 0, dist: Int = 1600, kmh: Double = 5.2, veh: Int = 0, run: Int = 0) =
        WalkRecord(id, start, start + activeSec * 1000L, WalkVenue.OUTDOOR, "free", activeSec, still, dist, steps, band, kmh, adherence, warm, cool, 120, hasRoute, "", run, veh, auto)

    @Test fun recordsRoundTrip() {
        val a = rec("w1", 1_700_000_000_000L, adherence = 85, warm = true, cool = false, auto = true)
        val b = rec("w2", 1_700_100_000_000L)
        val back = parseWalkRecords(serializeWalkRecords(listOf(b, a)))
        assertEquals(listOf(a, b), back)
        assertNull(back[1].adherence); assertNull(back[1].warmUpDone)
        assertEquals(true, back[0].warmUpDone); assertEquals(false, back[0].coolDownDone)
        // The step length a walk measured travels with it; walks saved before it existed, or with nonsense in it, have none.
        val c = rec("w3", 1_700_200_000_000L).copy(stepMm = 684)
        assertEquals(684, parseWalkRecords(serializeWalkRecords(listOf(c))).single().stepMm)
        assertEquals(0, back[0].stepMm)
        assertEquals(0, parseWalkRecords(serializeWalkRecords(listOf(c)).replace("684", "9999")).single().stepMm)
    }

    @Test fun badRecordsAreDropped() {
        assertTrue(parseWalkRecords("not json").isEmpty())
        assertTrue(parseWalkRecords("[{\"id\":\"\"},{\"id\":\"x\",\"v\":\"MARS\"},{\"id\":\"y\",\"v\":\"OUTDOOR\",\"s\":0,\"e\":5}]").isEmpty())
    }

    @Test fun addReplacesAndBounds() {
        val a = rec("w1", 1000L)
        val (l1, _) = addWalkRecord(listOf(a), a.copy(steps = 99))
        assertEquals(1, l1.size); assertEquals(99, l1[0].steps)
        var list = emptyList<WalkRecord>(); val dropped = ArrayList<String>()
        for (i in 1..(MAX_WALK_RECORDS + 5)) { val (nl, d) = addWalkRecord(list, rec("w$i", i * 1000L)); list = nl; dropped += d }
        assertEquals(MAX_WALK_RECORDS, list.size)
        assertEquals(listOf("w1", "w2", "w3", "w4", "w5"), dropped)
    }

    @Test fun routeRoundTripAndSafety() {
        val pts = listOf(RoutePoint(40.71281, -74.00602, 2, 0), RoutePoint(40.71301, -74.00555, 3, 1))
        assertEquals(pts, parseRoute(serializeRoute(pts)))
        assertTrue(parseRoute("junk\n1,2,3").isEmpty())
        assertTrue(parseRoute("95.0,10.0,1,0").isEmpty())
        assertTrue(isSafeWalkId("w1700000000000")); assertFalse(isSafeWalkId("../etc")); assertFalse(isSafeWalkId(""))
    }

    // ── Checks and stats ─────────────────────────────────────────────────
    @Test fun checkPraisesAGoodPlannedWalk() {
        val r = rec("a", 1L, adherence = 90, warm = true, cool = true).copy(planId = "steady_30")
        val c = walkCheck(r, DistanceUnit.MILES)
        assertTrue(c.size <= 6)
        assertTrue(c.any { it.title.startsWith("Warm-up done") && it.tone == CheckTone.GOOD })
        assertTrue(c.any { it.title.startsWith("Cool-down done") })
        assertTrue(c.any { it.title.contains("90% on target") })
        assertTrue(c.first().tone == CheckTone.GOOD || c.first().tone == CheckTone.OK)
    }

    @Test fun checkFlagsMissingWarmupCooldownAndGps() {
        val r = rec("a", 1L, warm = false, cool = false, hasRoute = false, still = 400, band = listOf(900, 300, 0, 0, 0))
        val c = walkCheck(r, DistanceUnit.KILOMETERS)
        assertEquals(CheckTone.TIP, c.last().tone)                            // good news first, tips last
        assertTrue(c.any { it.title.startsWith("Warm-up cut short") })
        assertTrue(c.any { it.title == "No cool-down" })
        assertTrue(c.any { it.title == "No route" })
        assertTrue(c.any { it.title.startsWith("Mostly easy pace") })
        assertTrue(c.any { it.title.startsWith("Stopped for") })
    }

    @Test fun tinyWalksAreNotScored() {
        val c = walkCheck(rec("a", 1L, activeSec = 60), DistanceUnit.MILES)
        assertEquals(1, c.size); assertEquals("Too short to judge", c[0].title)
    }

    @Test fun theWalkNoteIsWrittenOnThePhone() {
        val p = walkCoachNote(rec("secretid", 1L, adherence = 70, warm = true, cool = true), DistanceUnit.MILES)
        assertFalse(p.contains("secretid"))
        assertTrue(p.contains("on this walk."))
        assertTrue(p.contains("Well done:"))
    }

    private val day0 = 1_800_000_000_000L - (1_800_000_000_000L % 86_400_000L)      // a UTC midnight

    private fun dateOfMs(ms: Long) = recordDate(rec("x", ms), utc)

    @Test fun periodTotalsUseStepsForStepsAndWalksForTheRest() {
        val today = dateOfMs(day0 + 40_000_000)
        val dates = lastNDates(today, 7)
        val hist = dates.associateWith { 5000 }.toMutableMap().also { it[dates[6]] = 9000; it[dates[2]] = 8000 }
        val walks = listOf(rec("a", day0 + 40_000_000, band = listOf(0, 0, 600, 300, 0)), rec("b", day0 - 86_400_000L * 30, band = listOf(0, 0, 900, 0, 0)))
        val s = periodStats(dates, hist, walks, 8000, utc)
        assertEquals(7, s.days); assertEquals(5000L * 5 + 9000 + 8000, s.steps)
        assertEquals(2, s.goalDays); assertEquals(1, s.walks); assertEquals(15, s.activeMin)
        assertEquals(9000, s.bestDaySteps); assertEquals(dates[6], s.bestDay)
        assertEquals(15, weeklyActiveMinutes(walks, today, utc))
    }

    @Test fun powerAndRunningMinutesCountTwiceTowardTheWeek() {
        val today = dateOfMs(day0 + 40_000_000)
        // Ten minutes moderate, five brisk, ten at power pace (or running): 15 + 2 × 10.
        val r = rec("a", day0 + 40_000_000, band = listOf(0, 0, 600, 300, 600), activeSec = 1500)
        assertEquals(25, r.paceMinutes)
        assertEquals(35, r.activeMinutes)
        assertEquals(35, weeklyActiveMinutes(listOf(r), today, utc))
        assertEquals(35, periodStats(lastNDates(today, 7), emptyMap(), listOf(r), 8000, utc).activeMin)
        // The walk check says how long was actually spent at that pace, and what it counts for.
        val line = walkCheck(r, DistanceUnit.MILES).first { it.title.contains("moderate pace or faster") }
        assertTrue(line.title.startsWith("25 min"))
        assertTrue(line.detail.contains("35 of the $WEEKLY_ACTIVE_TARGET_MIN"))
        assertTrue(walkCoachNote(r, DistanceUnit.MILES).contains("25 min at a moderate pace or faster"))
    }

    @Test fun personalBestsIgnoreTinyAndIndoorWalks() {
        val fastTiny = rec("t", 1L, activeSec = 300, kmh = 12.0)
        val normal = rec("n", 2L, kmh = 5.5, dist = 3000)
        val longest = rec("l", 3L, kmh = 4.0, dist = 9000, steps = 12000, activeSec = 4000)
        val b = walkBests(listOf(fastTiny, normal, longest))
        assertEquals("l", b.longestKm?.id); assertEquals("n", b.fastest?.id); assertEquals("l", b.mostSteps?.id)
        assertNull(walkBests(emptyList()).longestKm)
    }

    @Test fun insightsNeedEnoughData() {
        val today = dateOfMs(day0 + 40_000_000)
        assertTrue(walkInsights(emptyList(), emptyMap(), 8000, today, DistanceUnit.MILES, utc).isEmpty())
        val walks = (0 until 6).map { rec("w$it", day0 - it * 86_400_000L + 8 * 3_600_000L, warm = if (it < 2) true else false, adherence = 70) }
        val hist = lastNDates(today, 7).associateWith { 9000 }
        val ins = walkInsights(walks, hist, 8000, today, DistanceUnit.MILES, utc)
        assertTrue(ins.any { it.title.contains("of $WEEKLY_ACTIVE_TARGET_MIN active minutes") || it.title == "Weekly target reached" })
        assertTrue(ins.any { it.title.contains("morning") })
        assertTrue(ins.any { it.title.startsWith("Warm-ups are slipping") })
        assertTrue(ins.any { it.title.startsWith("Step goal on 7 of the last 7") })
        assertTrue(ins.size <= 5)
    }

    @Test fun paceTrend() {
        val today = dateOfMs(day0 + 40_000_000)
        val thisWeek = listOf(rec("a", day0, kmh = 6.0, activeSec = 1500), rec("b", day0 - 86_400_000L, kmh = 6.2, activeSec = 1500))
        val lastWeek = listOf(rec("c", day0 - 8 * 86_400_000L, kmh = 5.0, activeSec = 1500), rec("d", day0 - 9 * 86_400_000L, kmh = 5.1, activeSec = 1500))
        val ins = walkInsights(thisWeek + lastWeek, emptyMap(), 8000, today, DistanceUnit.KILOMETERS, utc)
        assertTrue(ins.any { it.title == "You're getting faster" })
    }

    @Test fun dayNames() {
        assertEquals("Wednesday", dayOfWeekName("2026-11-11"))
        assertEquals("", dayOfWeekName("bad"))
    }
}
