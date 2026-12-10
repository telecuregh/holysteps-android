package com.holysteps.app.data

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

// ═════════════════════════════════════════════════════════════════════════════
// A map with no words on it, for walk share cards. The ground (water, parks, streets) is drawn on the phone from
// OpenFreeMap's vector tiles (OpenMapTiles schema). The style below only has fill and line layers, and the decoder
// never even reads the label layers of a tile (street names, places, house numbers, points of interest), so no name
// can reach the picture. Pure Kotlin: decoding, the style, zoom and tile maths are unit-tested.
//
// OpenFreeMap (https://openfreemap.org): free, commercial use allowed, no API key. Attribution is required:
// "OpenFreeMap © OpenMapTiles Data from OpenStreetMap". The map data is © OpenStreetMap contributors (ODbL), so the
// picture carries [ATTRIBUTION] in small type on the map.
// ═════════════════════════════════════════════════════════════════════════════

object LabelFreeMap {
    /** TileJSON for the current planet build; its "tiles" entry gives the versioned tile URL. */
    const val TILEJSON_URL = "https://tiles.openfreemap.org/planet"
    const val HOST = "tiles.openfreemap.org"
    /** Printed on every picture that shows the map. */
    const val ATTRIBUTION = "© OpenFreeMap  © OpenMapTiles  © OpenStreetMap contributors"
    /** OpenMapTiles vector tiles stop at zoom 14; closer views scale those up (vector, so still sharp). */
    const val MAX_TILE_ZOOM = 14
    const val MAX_VIEW_ZOOM = 17.0
    const val MIN_VIEW_ZOOM = 3.0
    /** At most this many tiles for one picture (OpenFreeMap allows 4 downloads at a time; we stay well inside it). */
    const val MAX_TILES = 16
    const val PARALLEL = 4

    /** The "tiles" URL template from a TileJSON document, or null. Pure (the JSON is passed in as text). */
    fun tileTemplate(tileJson: String): String? = runCatching {
        val arr = org.json.JSONObject(tileJson).getJSONArray("tiles")
        arr.getString(0).takeIf { it.startsWith("https://$HOST/") && it.contains("{z}") && it.contains("{x}") && it.contains("{y}") }
    }.getOrNull()

    fun tileUrl(template: String, t: MapMath.TileId): String =
        template.replace("{z}", t.z.toString()).replace("{x}", t.x.toString()).replace("{y}", t.y.toString())

    // ── Zoom and tiles ────────────────────────────────────────────────────────

    private fun wx(lon: Double, z: Double) = (lon + 180.0) / 360.0 * 256.0 * 2.0.pow(z)
    private fun wy(lat: Double, z: Double): Double {
        val s = sin(Math.toRadians(lat.coerceIn(-85.0511, 85.0511)))
        return (0.5 - ln((1 + s) / (1 - s)) / (4 * PI)) * 256.0 * 2.0.pow(z)
    }

    /** The (fractional) zoom at which the box plus [padPx] on each side just fits [w] x [h] pixels. */
    fun fitZoom(b: RouteBounds, w: Double, h: Double, padPx: Double): Double {
        val spanX = (wx(b.maxLon, 0.0) - wx(b.minLon, 0.0)).coerceAtLeast(1e-9)
        val spanY = (wy(b.minLat, 0.0) - wy(b.maxLat, 0.0)).coerceAtLeast(1e-9)
        val z = min(log2(max(1.0, w - 2 * padPx) / spanX), log2(max(1.0, h - 2 * padPx) / spanY))
        return z.coerceIn(MIN_VIEW_ZOOM, MAX_VIEW_ZOOM)
    }

    /** Which tile zoom to fetch for a view at [viewZoom]: one level coarser, so each tile is 2–4x its size on screen and few are needed. */
    fun tileZoom(viewZoom: Double): Int = (floor(viewZoom).toInt() - 1).coerceIn(0, MAX_TILE_ZOOM)

    /** A view: [w] x [h] pixels centered on ([lat], [lon]) at [zoom]. Maps a point to pixels from the top-left. */
    class View(val lat: Double, val lon: Double, val zoom: Double, val w: Double, val h: Double) {
        private val ox = wx(lon, zoom) - w / 2
        private val oy = wy(lat, zoom) - h / 2
        fun x(lon: Double) = wx(lon, zoom) - ox
        fun y(lat: Double) = wy(lat, zoom) - oy
        /** Where tile [t]'s top-left corner lands, and how wide it is on screen. */
        fun tileLeft(t: MapMath.TileId) = t.x * tileSize(t.z) - ox
        fun tileTop(t: MapMath.TileId) = t.y * tileSize(t.z) - oy
        fun tileSize(z: Int) = 256.0 * 2.0.pow(zoom - z)

        /** The tiles at [z] that cover the view, middle first. */
        fun tiles(z: Int): List<MapMath.TileId> {
            val s = tileSize(z)
            val n = 1 shl z
            val x0 = floor(ox / s).toInt(); val x1 = floor((ox + w) / s).toInt()
            val y0 = floor(oy / s).toInt(); val y1 = floor((oy + h) / s).toInt()
            val out = ArrayList<MapMath.TileId>()
            for (ty in y0..y1) for (tx in x0..x1) if (ty in 0 until n && tx in 0 until n) out += MapMath.TileId(z, tx, ty)
            val cx = (ox + w / 2) / s; val cy = (oy + h / 2) / s
            return out.sortedBy { (it.x + 0.5 - cx).pow(2) + (it.y + 0.5 - cy).pow(2) }
        }
    }

    /** The view for a route's box in [w] x [h] pixels, and the tile zoom (coarser while there would be too many tiles). */
    fun plan(b: RouteBounds, w: Double, h: Double, padPx: Double): Pair<View, Int> {
        val view = View(b.centerLat, b.centerLon, fitZoom(b, w, h, padPx), w, h)
        var z = tileZoom(view.zoom)
        while (z > 0 && view.tiles(z).size > MAX_TILES) z--
        return view to z
    }
}

// ── The style: only shapes, never words ──────────────────────────────────────

/** A layer of the label-free style. There is no symbol (text or icon) kind at all. */
data class MapLayerStyle(
    val id: String,
    val kind: Kind,
    /** OpenMapTiles source layer ("water", "transportation", ...). */
    val sourceLayer: String,
    /** Only features whose "class" is one of these (null: all). */
    val classes: Set<String>? = null,
    val color: Int,
    /** Line width in pixels at view zoom 15 (scaled with the zoom). */
    val width: Float = 0f,
    /** Below this view zoom the layer is left out. */
    val minZoom: Double = 0.0,
) {
    enum class Kind { BACKGROUND, FILL, LINE }
}

object LabelFreeStyle {
    /** Source layers that hold words (names, numbers, icons). Never decoded, never drawn. */
    val LABEL_SOURCE_LAYERS = setOf(
        "transportation_name", "place", "water_name", "poi", "housenumber", "aerodrome_label", "mountain_peak", "aeroway_label",
    )

    // HolySteps night palette: deep navy land, a darker blue for water, a quiet green-navy for parks, and streets a few
    // steps lighter than the land so the gold route is the brightest thing on the map.
    const val LAND = 0xFF0F1A33.toInt()
    const val WATER = 0xFF0B2A52.toInt()
    const val PARK = 0xFF12283A.toInt()
    const val BUILDING = 0xFF14213F.toInt()
    const val MINOR = 0xFF1E2C4F.toInt()
    const val MID = 0xFF283A63.toInt()
    const val MAJOR = 0xFF334A7A.toInt()
    const val PATH = 0xFF22335A.toInt()

    private val MAJOR_ROADS = setOf("motorway", "trunk", "primary")
    private val MID_ROADS = setOf("secondary", "tertiary")
    private val MINOR_ROADS = setOf("minor", "service", "busway", "raceway")
    private val PATHS = setOf("path", "track", "pedestrian", "bridleway", "cycleway", "footway", "steps")

    val layers: List<MapLayerStyle> = listOf(
        MapLayerStyle("background", MapLayerStyle.Kind.BACKGROUND, "", color = LAND),
        MapLayerStyle("park", MapLayerStyle.Kind.FILL, "park", color = PARK),
        MapLayerStyle("landcover_green", MapLayerStyle.Kind.FILL, "landcover", setOf("wood", "grass", "farmland", "wetland"), color = PARK),
        MapLayerStyle("landuse_green", MapLayerStyle.Kind.FILL, "landuse", setOf("cemetery", "pitch", "playground", "stadium", "garden"), color = PARK),
        MapLayerStyle("water", MapLayerStyle.Kind.FILL, "water", color = WATER),
        MapLayerStyle("waterway", MapLayerStyle.Kind.LINE, "waterway", color = WATER, width = 3f),
        MapLayerStyle("building", MapLayerStyle.Kind.FILL, "building", color = BUILDING, minZoom = 15.0),
        MapLayerStyle("road_path", MapLayerStyle.Kind.LINE, "transportation", PATHS, color = PATH, width = 1.6f, minZoom = 14.0),
        MapLayerStyle("road_minor", MapLayerStyle.Kind.LINE, "transportation", MINOR_ROADS, color = MINOR, width = 4f, minZoom = 12.5),
        MapLayerStyle("road_mid", MapLayerStyle.Kind.LINE, "transportation", MID_ROADS, color = MID, width = 6f),
        MapLayerStyle("road_major", MapLayerStyle.Kind.LINE, "transportation", MAJOR_ROADS, color = MAJOR, width = 8.5f),
    )

    /** The source layers the style draws (what the decoder reads from a tile). */
    val sourceLayers: Set<String> = layers.map { it.sourceLayer }.filter { it.isNotEmpty() }.toSet()

    /** True when [feature] in [sourceLayer] is drawn by [layer] at [zoom]. Label layers never are, whatever the style says. */
    fun matches(layer: MapLayerStyle, sourceLayer: String, feature: MvtFeature, zoom: Double): Boolean {
        if (sourceLayer in LABEL_SOURCE_LAYERS) return false
        if (layer.kind == MapLayerStyle.Kind.BACKGROUND || layer.sourceLayer != sourceLayer || zoom < layer.minZoom) return false
        if (layer.kind == MapLayerStyle.Kind.FILL && feature.type != MvtFeature.POLYGON) return false
        if (layer.kind == MapLayerStyle.Kind.LINE && feature.type != MvtFeature.LINE) return false
        if (feature.tags["brunnel"] == "tunnel") return false
        val cls = layer.classes ?: return true
        return feature.tags["class"] in cls
    }

    /** Line width in pixels at [zoom] (the style's widths are for zoom 15). */
    fun widthAt(layer: MapLayerStyle, zoom: Double): Float = (layer.width * 2.0.pow(zoom - 15.0).coerceIn(0.45, 2.2)).toFloat()
}

// ── Mapbox Vector Tile decoding (protobuf, spec 2.1) ─────────────────────────

/** One feature: its "class"-style tags (string values only) and its geometry as parts of tile coordinates (x0,y0,x1,y1...). */
class MvtFeature(val type: Int, val tags: Map<String, String>, val parts: List<IntArray>) {
    companion object { const val POINT = 1; const val LINE = 2; const val POLYGON = 3 }
}

class MvtLayer(val name: String, val extent: Int, val features: List<MvtFeature>)

object MvtDecoder {
    /** Tags kept on a feature (all the style looks at). */
    private val KEPT_KEYS = setOf("class", "brunnel", "subclass")

    /** Decodes the layers named in [wanted] (label layers are skipped even if asked for). Bad input gives what was read so far. */
    fun decode(bytes: ByteArray, wanted: Set<String> = LabelFreeStyle.sourceLayers): List<MvtLayer> {
        val data = gunzipIfNeeded(bytes)
        val out = ArrayList<MvtLayer>()
        runCatching {
            val r = Pb(data, 0, data.size)
            while (r.more()) {
                val (field, wire) = r.key()
                if (field == 3 && wire == 2) {
                    val (s, e) = r.lenRange()
                    layer(data, s, e, wanted)?.let { out += it }
                } else r.skip(wire)
            }
        }
        return out
    }

    private fun gunzipIfNeeded(b: ByteArray): ByteArray =
        if (b.size > 2 && b[0] == 0x1f.toByte() && b[1] == 0x8b.toByte())
            runCatching { java.util.zip.GZIPInputStream(b.inputStream()).use { it.readBytes() } }.getOrDefault(ByteArray(0))
        else b

    private fun layer(d: ByteArray, start: Int, end: Int, wanted: Set<String>): MvtLayer? {
        // First pass: the name (and skip early when the layer isn't wanted).
        var name = ""
        var extent = 4096
        val keys = ArrayList<String>()
        val values = ArrayList<String?>()
        val featureRanges = ArrayList<IntArray>()
        val r = Pb(d, start, end)
        while (r.more()) {
            val (f, w) = r.key()
            when {
                f == 1 && w == 2 -> { name = r.string(); if (name in LabelFreeStyle.LABEL_SOURCE_LAYERS || name !in wanted) return null }
                f == 2 && w == 2 -> { val (s, e) = r.lenRange(); featureRanges += intArrayOf(s, e) }
                f == 3 && w == 2 -> keys += r.string()
                f == 4 && w == 2 -> { val (s, e) = r.lenRange(); values += value(d, s, e) }
                f == 5 && w == 0 -> extent = r.varint().toInt()
                else -> r.skip(w)
            }
        }
        if (name.isEmpty()) return null
        val feats = featureRanges.mapNotNull { (s, e) -> feature(d, s, e, keys, values) }
        return MvtLayer(name, extent.coerceAtLeast(1), feats)
    }

    private fun value(d: ByteArray, s: Int, e: Int): String? {
        val r = Pb(d, s, e)
        var v: String? = null
        while (r.more()) {
            val (f, w) = r.key()
            if (f == 1 && w == 2) v = r.string() else r.skip(w)
        }
        return v
    }

    private fun feature(d: ByteArray, s: Int, e: Int, keys: List<String>, values: List<String?>): MvtFeature? {
        val r = Pb(d, s, e)
        var type = 0
        var tags: IntArray = IntArray(0)
        var geom: IntArray = IntArray(0)
        while (r.more()) {
            val (f, w) = r.key()
            when {
                f == 2 && w == 2 -> tags = r.packed()
                f == 3 && w == 0 -> type = r.varint().toInt()
                f == 4 && w == 2 -> geom = r.packed()
                else -> r.skip(w)
            }
        }
        if (type !in 1..3) return null
        val map = HashMap<String, String>(4)
        var i = 0
        while (i + 1 < tags.size) {
            val k = keys.getOrNull(tags[i]); val v = values.getOrNull(tags[i + 1])
            if (k != null && v != null && k in KEPT_KEYS) map[k] = v
            i += 2
        }
        return MvtFeature(type, map, geometry(geom))
    }

    /** Decodes the command stream into parts (each MoveTo starts one). ClosePath repeats the first point. */
    fun geometry(g: IntArray): List<IntArray> {
        val parts = ArrayList<IntArray>()
        var cur = IntArrayList()
        var x = 0; var y = 0
        var i = 0
        while (i < g.size) {
            val cmd = g[i] and 7; val count = g[i] ushr 3
            i++
            when (cmd) {
                1, 2 -> for (k in 0 until count) {
                    if (i + 1 >= g.size) { i = g.size; break }   // truncated: keep what was read
                    x += zigzag(g[i]); y += zigzag(g[i + 1]); i += 2
                    if (cmd == 1) { if (cur.size >= 2) parts += cur.toArray(); cur = IntArrayList() }
                    cur.add(x); cur.add(y)
                }
                7 -> if (cur.size >= 2) { cur.add(cur[0]); cur.add(cur[1]) }
                else -> { i = g.size }
            }
        }
        if (cur.size >= 2) parts += cur.toArray()
        return parts
    }

    private fun zigzag(n: Int): Int = (n ushr 1) xor -(n and 1)

    private class IntArrayList {
        private var a = IntArray(16); var size = 0; private set
        fun add(v: Int) { if (size == a.size) a = a.copyOf(size * 2); a[size++] = v }
        operator fun get(i: Int) = a[i]
        fun toArray(): IntArray = a.copyOf(size)
    }

    /** A minimal protobuf reader over [d] from [pos] to [end]. */
    private class Pb(val d: ByteArray, var pos: Int, val end: Int) {
        fun more() = pos < end
        fun varint(): Long {
            var shift = 0; var result = 0L
            while (true) {
                require(pos < end) { "truncated" }
                val b = d[pos++].toInt()
                result = result or ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) return result
                shift += 7
                require(shift < 64) { "varint too long" }
            }
        }
        fun key(): Pair<Int, Int> { val k = varint(); return (k ushr 3).toInt() to (k and 7).toInt() }
        fun lenRange(): Pair<Int, Int> {
            val len = varint().toInt()
            require(len >= 0 && pos + len <= end) { "bad length" }
            val s = pos; pos += len; return s to pos
        }
        fun string(): String { val (s, e) = lenRange(); return String(d, s, e - s, Charsets.UTF_8) }
        fun packed(): IntArray {
            val (s, e) = lenRange()
            val sub = Pb(d, s, e)
            val out = IntArrayList()
            while (sub.more()) out.add(sub.varint().toInt())
            return out.toArray()
        }
        fun skip(wire: Int) {
            when (wire) {
                0 -> varint()
                1 -> pos += 8
                2 -> lenRange()
                5 -> pos += 4
                else -> throw IllegalArgumentException("wire $wire")
            }
            require(pos <= end) { "truncated" }
        }
    }
}
