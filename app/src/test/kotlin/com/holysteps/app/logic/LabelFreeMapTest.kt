package com.holysteps.app.logic

import com.holysteps.app.data.LabelFreeMap
import com.holysteps.app.data.LabelFreeStyle
import com.holysteps.app.data.MapLayerStyle
import com.holysteps.app.data.MapMath
import com.holysteps.app.data.MvtDecoder
import com.holysteps.app.data.MvtFeature
import com.holysteps.app.data.RouteBounds
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

/** The walk card's map has no words on it: no symbol layers in the style, and label layers are never decoded or drawn. */
class LabelFreeMapTest {

    // ── A tiny protobuf writer, to build vector tiles in the test ────────────
    private class Pb {
        val out = ByteArrayOutputStream()
        fun varint(v: Long) { var x = v; while (true) { if (x and 0x7FL.inv() == 0L) { out.write(x.toInt()); return }; out.write(((x and 0x7F) or 0x80).toInt()); x = x ushr 7 } }
        fun key(field: Int, wire: Int) = varint(((field shl 3) or wire).toLong())
        fun bytes(field: Int, b: ByteArray) { key(field, 2); varint(b.size.toLong()); out.write(b) }
        fun string(field: Int, s: String) = bytes(field, s.toByteArray())
        fun uint(field: Int, v: Int) { key(field, 0); varint(v.toLong()) }
        fun packed(field: Int, vs: IntArray) { val p = Pb(); vs.forEach { p.varint(it.toLong() and 0xFFFFFFFFL) }; bytes(field, p.out.toByteArray()) }
        fun done(): ByteArray = out.toByteArray()
    }

    private fun zz(n: Int) = (n shl 1) xor (n shr 31)
    private fun cmd(id: Int, count: Int) = (id and 7) or (count shl 3)

    private fun feature(type: Int, tags: IntArray, geom: IntArray) = Pb().apply { packed(2, tags); uint(3, type); packed(4, geom) }.done()

    private fun layer(name: String, keys: List<String>, values: List<String>, features: List<ByteArray>) = Pb().apply {
        uint(15, 2); string(1, name)
        features.forEach { bytes(2, it) }
        keys.forEach { string(3, it) }
        values.forEach { v -> bytes(4, Pb().apply { string(1, v) }.done()) }
        uint(5, 4096)
    }.done()

    private fun tile(vararg layers: ByteArray) = Pb().apply { layers.forEach { bytes(3, it) } }.done()

    private val line = intArrayOf(cmd(1, 1), zz(2), zz(2), cmd(2, 2), zz(0), zz(8), zz(8), zz(0))
    private val square = intArrayOf(cmd(1, 1), zz(0), zz(0), cmd(2, 3), zz(100), zz(0), zz(0), zz(100), zz(-100), zz(0), cmd(7, 1))

    private val sample = tile(
        layer("transportation_name", listOf("name", "class"), listOf("Main Street", "minor"), listOf(feature(2, intArrayOf(0, 0, 1, 1), line))),
        layer("place", listOf("name"), listOf("Springfield"), listOf(feature(1, intArrayOf(0, 0), intArrayOf(cmd(1, 1), zz(5), zz(5))))),
        layer("poi", listOf("name"), listOf("Joe's Cafe"), listOf(feature(1, intArrayOf(0, 0), intArrayOf(cmd(1, 1), zz(9), zz(9))))),
        layer("housenumber", listOf("housenumber"), listOf("221B"), listOf(feature(1, intArrayOf(0, 0), intArrayOf(cmd(1, 1), zz(1), zz(1))))),
        layer("transportation", listOf("class", "name"), listOf("minor", "Main Street"), listOf(feature(2, intArrayOf(0, 0, 1, 1), line))),
        layer("water", listOf("class"), listOf("lake"), listOf(feature(3, intArrayOf(0, 0), square))),
    )

    @Test fun theStyleHasNoLabelOrSymbolLayers() {
        // Only background, fill and line exist: there is no kind that can draw text or icons.
        assertEquals(setOf(MapLayerStyle.Kind.BACKGROUND, MapLayerStyle.Kind.FILL, MapLayerStyle.Kind.LINE), MapLayerStyle.Kind.entries.toSet())
        assertTrue(LabelFreeStyle.layers.none { it.sourceLayer in LabelFreeStyle.LABEL_SOURCE_LAYERS })
        assertTrue(LabelFreeStyle.sourceLayers.intersect(LabelFreeStyle.LABEL_SOURCE_LAYERS).isEmpty())
        assertTrue(LabelFreeStyle.layers.none { it.id.contains("label") || it.id.contains("name") || it.id.contains("poi") })
        // Every OpenMapTiles layer that carries words is on the never list.
        for (l in listOf("transportation_name", "place", "water_name", "poi", "housenumber", "aerodrome_label", "mountain_peak"))
            assertTrue(l, l in LabelFreeStyle.LABEL_SOURCE_LAYERS)
        assertEquals(1, LabelFreeStyle.layers.count { it.kind == MapLayerStyle.Kind.BACKGROUND })
    }

    @Test fun labelLayersAreNeverDecodedEvenWhenAskedFor() {
        val all = setOf("transportation_name", "place", "poi", "housenumber", "transportation", "water")
        val layers = MvtDecoder.decode(sample, wanted = all)
        assertEquals(listOf("transportation", "water"), layers.map { it.name })
        // Names are not kept on the features that are decoded either: only the style's tags.
        assertTrue(layers.flatMap { it.features }.none { f -> f.tags.keys.any { it == "name" } || f.tags.values.any { it.contains("Street") } })
        assertEquals("minor", layers[0].features.single().tags["class"])
        // And the default (the style's own layers) reads the same two.
        assertEquals(listOf("transportation", "water"), MvtDecoder.decode(sample).map { it.name })
    }

    @Test fun matchesRefusesLabelLayersWhateverTheStyleSays() {
        val rogue = MapLayerStyle("rogue", MapLayerStyle.Kind.LINE, "transportation_name", color = 0)
        val f = MvtFeature(MvtFeature.LINE, mapOf("class" to "minor"), listOf(intArrayOf(0, 0, 1, 1)))
        assertFalse(LabelFreeStyle.matches(rogue, "transportation_name", f, 15.0))
        val minor = LabelFreeStyle.layers.first { it.id == "road_minor" }
        assertTrue(LabelFreeStyle.matches(minor, "transportation", f, 15.0))
        assertFalse(LabelFreeStyle.matches(minor, "transportation", f, 10.0))                         // too far out
        assertFalse(LabelFreeStyle.matches(minor, "transportation", MvtFeature(MvtFeature.LINE, mapOf("class" to "minor", "brunnel" to "tunnel"), f.parts), 15.0))
        assertFalse(LabelFreeStyle.matches(minor, "transportation", MvtFeature(MvtFeature.POINT, mapOf("class" to "minor"), f.parts), 15.0))
    }

    @Test fun geometryFollowsTheSpec() {
        // The MVT spec's examples: a line (2,2)->(2,10)->(10,10), and a closed square.
        val l = MvtDecoder.geometry(line).single()
        assertArrayEquals(intArrayOf(2, 2, 2, 10, 10, 10), l)
        val sq = MvtDecoder.geometry(square).single()
        assertArrayEquals(intArrayOf(0, 0, 100, 0, 100, 100, 0, 100, 0, 0), sq)
        // Two MoveTos make two parts; a truncated stream keeps what was read.
        val two = MvtDecoder.geometry(intArrayOf(cmd(1, 1), zz(1), zz(1), cmd(2, 1), zz(1), zz(0), cmd(1, 1), zz(5), zz(5), cmd(2, 1), zz(0), zz(1)))
        assertEquals(2, two.size)
        assertArrayEquals(intArrayOf(7, 6, 7, 7), two[1])
        assertEquals(1, MvtDecoder.geometry(intArrayOf(cmd(1, 1), zz(1), zz(1), cmd(2, 3), zz(1))).size)
    }

    @Test fun badOrGzippedInputIsHandled() {
        assertTrue(MvtDecoder.decode(byteArrayOf(0x1A, 0x7F, 0x01)).isEmpty())
        assertTrue(MvtDecoder.decode(ByteArray(0)).isEmpty())
        val gz = ByteArrayOutputStream().also { o -> java.util.zip.GZIPOutputStream(o).use { it.write(sample) } }.toByteArray()
        assertEquals(listOf("transportation", "water"), MvtDecoder.decode(gz).map { it.name })
    }

    @Test fun tileJsonOnlyFromOpenFreeMap() {
        val ok = """{"tiles":["https://tiles.openfreemap.org/planet/20261122_124456_pt/{z}/{x}/{y}.pbf"]}"""
        val tpl = LabelFreeMap.tileTemplate(ok)!!
        assertEquals("https://tiles.openfreemap.org/planet/20261122_124456_pt/14/4824/6156.pbf", LabelFreeMap.tileUrl(tpl, MapMath.TileId(14, 4824, 6156)))
        assertNull(LabelFreeMap.tileTemplate("""{"tiles":["https://evil.example/{z}/{x}/{y}.pbf"]}"""))
        assertNull(LabelFreeMap.tileTemplate("not json"))
        // The attribution OpenFreeMap and OpenStreetMap ask for is on the picture.
        assertTrue(LabelFreeMap.ATTRIBUTION.contains("OpenFreeMap") && LabelFreeMap.ATTRIBUTION.contains("OpenMapTiles") && LabelFreeMap.ATTRIBUTION.contains("OpenStreetMap"))
    }

    @Test fun aWalkFitsWithFewTiles() {
        // About a 2 mile loop in a city park.
        val b = RouteBounds(40.7644, 40.7812, -73.9819, -73.9580)
        val (view, z) = LabelFreeMap.plan(b, 960.0, 886.0, 110.0)
        assertTrue(view.zoom in 13.0..16.0)
        assertTrue(z <= LabelFreeMap.MAX_TILE_ZOOM)
        val tiles = view.tiles(z)
        assertTrue("${tiles.size} tiles", tiles.size in 1..LabelFreeMap.MAX_TILES)
        // The route's corners are inside the picture, with the padding.
        for ((lat, lon) in listOf(b.minLat to b.minLon, b.maxLat to b.maxLon)) {
            assertTrue(view.x(lon) in 100.0..860.0); assertTrue(view.y(lat) in 100.0..786.0)
        }
        // The tiles cover the whole picture.
        val left = tiles.minOf { view.tileLeft(it) }; val top = tiles.minOf { view.tileTop(it) }
        val right = tiles.maxOf { view.tileLeft(it) + view.tileSize(it.z) }; val bottom = tiles.maxOf { view.tileTop(it) + view.tileSize(it.z) }
        assertTrue(left <= 0 && top <= 0 && right >= 960 && bottom >= 886)
        // A short walk never zooms past the limit; a very long one uses coarser tiles instead of hundreds.
        assertTrue(LabelFreeMap.plan(RouteBounds(40.7700, 40.7704, -73.9700, -73.9696), 960.0, 886.0, 110.0).first.zoom <= LabelFreeMap.MAX_VIEW_ZOOM)
        val far = LabelFreeMap.plan(RouteBounds(40.0, 41.0, -74.5, -73.5), 960.0, 886.0, 110.0)
        assertTrue(far.first.tiles(far.second).size <= LabelFreeMap.MAX_TILES)
    }
}
