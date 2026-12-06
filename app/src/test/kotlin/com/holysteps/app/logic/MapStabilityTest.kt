package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

/** The map's pure logic: where tiles come from, what is asked for first, how failures back off, and what the disk cache keeps. */
class MapStabilityTest {
    private val tile = 192.0

    @Test fun tileUrlsAreHttpsAndOnKnownHosts() {
        val t = MapMath.TileId(16, 32743, 21790)
        assertEquals("https://holysteps.org/holysteps/api/tiles/16/32743/21790.png", MapTiles.proxyUrl(t))
        assertEquals("https://tile.openstreetmap.org/16/32743/21790.png", MapTiles.osmUrl(t))
        assertTrue(MapTiles.PROXY_BASE.startsWith("https://${MapTiles.PROXY_HOST}/"))
        assertTrue(MapTiles.OSM_BASE.startsWith("https://${MapTiles.OSM_HOST}"))
        assertEquals("16_32743_21790", MapTiles.key(t))
    }

    @Test fun onlyRealPngsAreAccepted() {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3)
        assertTrue(MapTiles.isPng(png))
        assertFalse(MapTiles.isPng("<html>Please sign in to the Wi-Fi</html>".toByteArray()))
        assertFalse(MapTiles.isPng(ByteArray(0)))
        assertFalse(MapTiles.isPng(png.copyOf(8)))                                // header only
        assertFalse(MapTiles.isPng(png + ByteArray(MapTiles.MAX_TILE_BYTES)))     // too big to be a tile
    }

    @Test fun metersPerPixelHalvesWithEachZoomAndShrinksWithLatitude() {
        val a = MapScale.metersPerPixel(0.0, 10, 256.0)
        assertEquals(152.874, a, 0.01)
        assertEquals(a / 2, MapScale.metersPerPixel(0.0, 11, 256.0), 1e-6)
        assertEquals(a / 2, MapScale.metersPerPixel(0.0, 10, 512.0), 1e-6)       // bigger on screen = fewer meters per pixel
        assertEquals(a * Math.cos(Math.toRadians(60.0)), MapScale.metersPerPixel(60.0, 10, 256.0), 1e-6)
    }

    @Test fun pinchStepsOnlyAfterClearlyStretching() {
        assertEquals(0, MapScale.pinchStep(1.0f))
        assertEquals(0, MapScale.pinchStep(1.5f))
        assertEquals(0, MapScale.pinchStep(0.7f))
        assertEquals(1, MapScale.pinchStep(1.7f))
        assertEquals(1, MapScale.pinchStep(3.0f))
        assertEquals(-1, MapScale.pinchStep(0.59f))
        assertEquals(-1, MapScale.pinchStep(0.2f))
    }

    @Test fun backoffGrowsAndIsCapped() {
        assertEquals(0L, TileBackoff.delayMs(0))
        assertEquals(20_000L, TileBackoff.delayMs(1))
        assertEquals(40_000L, TileBackoff.delayMs(2))
        assertEquals(80_000L, TileBackoff.delayMs(3))
        assertEquals(300_000L, TileBackoff.delayMs(5))
        assertEquals(300_000L, TileBackoff.delayMs(500))
    }

    @Test fun queueServesNewestFirstAndDropsExpired() {
        val q = TileQueue<String>(maxAgeMs = 1_000)
        q.push("a", 0); q.push("b", 100); q.push("c", 200)
        assertEquals("c", q.pop(300))
        assertEquals("b", q.pop(300))
        q.push("d", 400)
        assertEquals("d", q.pop(500))
        assertEquals("a", q.pop(900))                                            // still within its second
        assertNull(q.pop(900))
        assertEquals(0, q.size)
        q.push("old", 0)
        assertNull(q.pop(5_000))                                                 // expired, dropped without being served
        assertEquals(0, q.size)
    }

    @Test fun pushingAgainMovesToFrontWithoutDuplicating() {
        val q = TileQueue<String>(10_000)
        q.push("a", 0); q.push("b", 1); q.push("a", 2)
        assertEquals(2, q.size)
        assertEquals("a", q.pop(3))
        assertEquals("b", q.pop(3))
        assertNull(q.pop(3))
    }

    @Test fun centerTilesAreLoadedFirst() {
        val placed = MapMath.tilesFor(51.5, -0.12, 15, 800.0, 600.0, tile)
        val order = MapMath.farthestFirst(placed, 800.0, 600.0, tile)
        assertEquals(placed.size, order.size)
        assertEquals(placed.toSet(), order.toSet())
        fun d(p: MapMath.Placed) = Math.hypot(p.left + tile / 2 - 400, p.top + tile / 2 - 300)
        // The queue pops from the end, so the last element must be the closest to the middle.
        assertEquals(order.minOf { d(it) }, d(order.last()), 1e-9)
        assertEquals(order.maxOf { d(it) }, d(order.first()), 1e-9)
    }

    @Test fun ancestorCropFindsTheRightQuarter() {
        val t = MapMath.TileId(16, 32743, 21790)                                  // x odd, y even
        val c = MapMath.ancestor(t, 1)!!
        assertEquals(MapMath.TileId(15, 16371, 10895), c.parent)
        assertEquals(0.5, c.fx, 1e-9); assertEquals(0.0, c.fy, 1e-9); assertEquals(0.5, c.fsize, 1e-9)
        val c3 = MapMath.ancestor(t, 3)!!
        assertEquals(MapMath.TileId(13, 4092, 2723), c3.parent)
        assertEquals(1.0 / 8, c3.fsize, 1e-9)
        assertEquals(7.0 / 8, c3.fx, 1e-9)                                        // 32743 and 7 = 7
        assertEquals(6.0 / 8, c3.fy, 1e-9)                                        // 21790 and 7 = 6
        assertNull(MapMath.ancestor(MapMath.TileId(2, 1, 1), 3))                  // no zoom -1
        assertNull(MapMath.ancestor(t, 0))
    }

    @Test fun ancestorCropIsTheSameSpotOnTheMap() {
        // A child's corner, found through its parent crop, is the same longitude/latitude as found directly.
        val t = MapMath.TileId(14, 8185, 5448)
        val c = MapMath.ancestor(t, 2)!!
        val n = (1 shl c.parent.z).toDouble()
        val parentLonLeft = c.parent.x / n * 360.0 - 180.0
        val parentLonWidth = 360.0 / n
        val viaParent = parentLonLeft + c.fx * parentLonWidth
        val direct = t.x / (1 shl t.z).toDouble() * 360.0 - 180.0
        assertEquals(direct, viaParent, 1e-9)
    }

    @Test fun cachePruneDropsTheOldAndKeepsWithinTheLimit() {
        val day = 24L * 3600 * 1000
        val now = 100 * day
        val files = listOf(
            CachedTile("ancient", now - 40 * day, 1000),
            CachedTile("old", now - 20 * day, 1000),
            CachedTile("mid", now - 5 * day, 1000),
            CachedTile("new", now - 1 * day, 1000)
        )
        assertEquals(listOf("ancient"), TileCachePolicy.selectPrune(files, now, maxBytes = 10_000))
        // Over the size limit: the oldest of what's left go first, until it fits.
        assertEquals(listOf("ancient", "old", "mid"), TileCachePolicy.selectPrune(files, now, maxBytes = 1_000))
        assertEquals(emptyList<String>(), TileCachePolicy.selectPrune(emptyList(), now))
    }
}
