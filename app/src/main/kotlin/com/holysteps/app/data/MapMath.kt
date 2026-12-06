package com.holysteps.app.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ═════════════════════════════════════════════════════════════════════════════
// Slippy-map math (Web Mercator, the scheme every tile server uses). Pure Kotlin so it can be unit-tested.
// "World pixels" are measured at a given zoom with a tile being [tilePx] wide on screen.
// ═════════════════════════════════════════════════════════════════════════════

object MapMath {
    const val MIN_ZOOM = 3
    const val MAX_ZOOM = 18
    private const val MAX_LAT = 85.0511

    private fun scale(zoom: Int, tilePx: Double) = tilePx * 2.0.pow(zoom)

    fun worldX(lon: Double, zoom: Int, tilePx: Double): Double = (lon + 180.0) / 360.0 * scale(zoom, tilePx)

    fun worldY(lat: Double, zoom: Int, tilePx: Double): Double {
        val s = sin(Math.toRadians(lat.coerceIn(-MAX_LAT, MAX_LAT)))
        return (0.5 - ln((1 + s) / (1 - s)) / (4 * PI)) * scale(zoom, tilePx)
    }

    fun lonAt(worldX: Double, zoom: Int, tilePx: Double): Double = worldX / scale(zoom, tilePx) * 360.0 - 180.0

    fun latAt(worldY: Double, zoom: Int, tilePx: Double): Double {
        val n = PI - 2.0 * PI * worldY / scale(zoom, tilePx)
        return Math.toDegrees(Math.atan(Math.sinh(n)))
    }

    /** The largest zoom at which the whole box (plus [paddingPx] on every side) still fits in the view. */
    fun fitZoom(
        minLat: Double, maxLat: Double, minLon: Double, maxLon: Double,
        widthPx: Double, heightPx: Double, paddingPx: Double, tilePx: Double,
        maxZoom: Int = MAX_ZOOM
    ): Int {
        val availW = max(1.0, widthPx - 2 * paddingPx)
        val availH = max(1.0, heightPx - 2 * paddingPx)
        for (z in maxZoom downTo MIN_ZOOM) {
            val w = abs(worldX(maxLon, z, tilePx) - worldX(minLon, z, tilePx))
            val h = abs(worldY(minLat, z, tilePx) - worldY(maxLat, z, tilePx))
            if (w <= availW && h <= availH) return z
        }
        return MIN_ZOOM
    }

    data class TileId(val z: Int, val x: Int, val y: Int)

    /** A tile and where its top-left corner lands in the view, in pixels. */
    data class Placed(val tile: TileId, val left: Double, val top: Double)

    /** Every tile needed to fill a [widthPx] x [heightPx] view centered on ([lat], [lon]). */
    fun tilesFor(lat: Double, lon: Double, zoom: Int, widthPx: Double, heightPx: Double, tilePx: Double): List<Placed> {
        val cx = worldX(lon, zoom, tilePx)
        val cy = worldY(lat, zoom, tilePx)
        val originX = cx - widthPx / 2
        val originY = cy - heightPx / 2
        val n = 1 shl zoom
        val x0 = floor(originX / tilePx).toInt()
        val x1 = floor((originX + widthPx) / tilePx).toInt()
        val y0 = floor(originY / tilePx).toInt()
        val y1 = floor((originY + heightPx) / tilePx).toInt()
        val out = ArrayList<Placed>()
        for (ty in y0..y1) {
            if (ty < 0 || ty >= n) continue
            for (tx in x0..x1) {
                val wrapped = ((tx % n) + n) % n
                out.add(Placed(TileId(zoom, wrapped, ty), tx * tilePx - originX, ty * tilePx - originY))
            }
        }
        return out
    }

    /** The same tiles ordered farthest-from-center first, so that when the newest request is served first, the middle of the view fills in first. */
    fun farthestFirst(tiles: List<Placed>, widthPx: Double, heightPx: Double, tilePx: Double): List<Placed> {
        fun d(p: Placed): Double {
            val dx = p.left + tilePx / 2 - widthPx / 2
            val dy = p.top + tilePx / 2 - heightPx / 2
            return dx * dx + dy * dy
        }
        return tiles.sortedByDescending { d(it) }
    }

    /** The part of a lower-zoom tile that covers a missing tile, as fractions (0..1) of the parent. */
    data class Crop(val parent: TileId, val fx: Double, val fy: Double, val fsize: Double)

    /** The tile [levels] zoom steps up that contains [t], and which part of it is [t]. Null if there is no such zoom level. */
    fun ancestor(t: TileId, levels: Int): Crop? {
        if (levels < 1 || t.z - levels < 0) return null
        val span = 1 shl levels
        val parent = TileId(t.z - levels, t.x shr levels, t.y shr levels)
        val sx = t.x and (span - 1)
        val sy = t.y and (span - 1)
        return Crop(parent, sx.toDouble() / span, sy.toDouble() / span, 1.0 / span)
    }

    /** Where a point lands in the view (pixels from the top-left) for a view centered on ([cLat], [cLon]). */
    fun project(lat: Double, lon: Double, cLat: Double, cLon: Double, zoom: Int, widthPx: Double, heightPx: Double, tilePx: Double): Pair<Double, Double> =
        (worldX(lon, zoom, tilePx) - worldX(cLon, zoom, tilePx) + widthPx / 2) to
            (worldY(lat, zoom, tilePx) - worldY(cLat, zoom, tilePx) + heightPx / 2)
}

/** The bounding box of a route, with a little breathing room when it is a single point. */
data class RouteBounds(val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double) {
    val centerLat: Double get() = (minLat + maxLat) / 2
    val centerLon: Double get() = (minLon + maxLon) / 2

    companion object {
        fun of(points: List<RoutePoint>): RouteBounds? {
            if (points.isEmpty()) return null
            var a = Double.MAX_VALUE; var b = -Double.MAX_VALUE; var c = Double.MAX_VALUE; var d = -Double.MAX_VALUE
            for (p in points) { a = min(a, p.lat); b = max(b, p.lat); c = min(c, p.lon); d = max(d, p.lon) }
            val pad = 0.0004                                           // about 40 m, so one point is not infinitely zoomed
            if (b - a < pad) { a -= pad / 2; b += pad / 2 }
            if (d - c < pad) { c -= pad / 2; d += pad / 2 }
            return RouteBounds(a, b, c, d)
        }
    }
}

/**
 * Where map tiles come from. The app asks HolySteps' own server first (it keeps each tile for a week and shares it, so
 * the map service sees one request per tile instead of one per phone); if that can't be reached, the phone asks
 * OpenStreetMap directly, within its tile policy (identifying User-Agent, two downloads at a time, local caching).
 * Only the tile number is ever sent, never the route or the person.
 */
object MapTiles {
    const val PROXY_HOST = "holysteps.org"
    const val PROXY_BASE = "https://holysteps.org/holysteps/api/tiles"
    const val OSM_HOST = "tile.openstreetmap.org"
    const val OSM_BASE = "https://tile.openstreetmap.org"
    const val ATTRIBUTION = "© OpenStreetMap contributors"
    const val MAX_TILE_BYTES = 400_000
    fun proxyUrl(t: MapMath.TileId) = "$PROXY_BASE/${t.z}/${t.x}/${t.y}.png"
    fun osmUrl(t: MapMath.TileId) = "$OSM_BASE/${t.z}/${t.x}/${t.y}.png"
    fun key(t: MapMath.TileId) = "${t.z}_${t.x}_${t.y}"

    /** A PNG starts with these eight bytes. Anything else (an error page from a captive portal, say) is not a tile. */
    fun isPng(b: ByteArray): Boolean =
        b.size in 9..MAX_TILE_BYTES &&
            b[0] == 0x89.toByte() && b[1] == 0x50.toByte() && b[2] == 0x4E.toByte() && b[3] == 0x47.toByte() &&
            b[4] == 0x0D.toByte() && b[5] == 0x0A.toByte() && b[6] == 0x1A.toByte() && b[7] == 0x0A.toByte()
}

/** Scale and gesture helpers for the map view. */
object MapScale {
    /** Real-world meters covered by one on-screen pixel at [lat], for a tile that is [tilePx] wide on screen. */
    fun metersPerPixel(lat: Double, zoom: Int, tilePx: Double): Double =
        156_543.03392 * kotlin.math.cos(lat * PI / 180) / 2.0.pow(zoom) * (256.0 / tilePx)

    /** After a pinch has stretched by [scale] in total: +1 (zoom in a level), -1 (out a level) or 0 (not far enough yet). */
    fun pinchStep(scale: Float): Int = when {
        scale >= 1.7f -> 1
        scale <= 0.59f -> -1
        else -> 0
    }
}

/** How long to wait before asking for a tile that failed again: 20 s, then doubling, up to 5 minutes. */
object TileBackoff {
    fun delayMs(failures: Int): Long = if (failures <= 0) 0L else minOf(300_000L, 20_000L * (1L shl minOf(failures - 1, 4)))
}

/** The tile requests that are waiting. The newest are served first (what's on screen now matters; what the person already panned past doesn't), and old ones expire. */
class TileQueue<T>(private val maxAgeMs: Long) {
    private val items = ArrayList<Pair<T, Long>>()
    val size: Int get() = items.size

    /** Adds [item] as the newest request, or moves it to newest if it is already waiting. */
    fun push(item: T, nowMs: Long) {
        items.removeAll { it.first == item }
        items.add(item to nowMs)
    }

    /** The newest request that hasn't expired, or null. Expired ones are dropped. */
    fun pop(nowMs: Long): T? {
        while (items.isNotEmpty()) {
            val (item, at) = items.removeAt(items.size - 1)
            if (nowMs - at <= maxAgeMs) return item
        }
        return null
    }
}

/** What the on-disk tile cache holds, for deciding what to delete. */
data class CachedTile(val path: String, val lastModifiedMs: Long, val bytes: Long)

object TileCachePolicy {
    const val FRESH_MS = 7L * 24 * 3600 * 1000
    const val MAX_BYTES = 60L * 1024 * 1024

    /** Delete anything past a month, then the oldest until the cache fits in [maxBytes]. */
    fun selectPrune(files: List<CachedTile>, nowMs: Long, maxBytes: Long = MAX_BYTES): List<String> {
        val drop = ArrayList<String>()
        val keep = ArrayList<CachedTile>()
        for (f in files) if (nowMs - f.lastModifiedMs > 4 * FRESH_MS) drop.add(f.path) else keep.add(f)
        var total = keep.sumOf { it.bytes }
        for (f in keep.sortedBy { it.lastModifiedMs }) {
            if (total <= maxBytes) break
            drop.add(f.path); total -= f.bytes
        }
        return drop
    }
}
