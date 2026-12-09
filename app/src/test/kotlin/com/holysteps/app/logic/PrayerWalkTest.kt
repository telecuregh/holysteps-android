package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.cos

class PrayerWalkTest {
    private val lat0 = 40.71
    private val lon0 = -74.01
    private fun north(m: Double) = m / 111_195.0
    private fun east(m: Double, lat: Double = lat0) = m / (111_195.0 * cos(Math.toRadians(lat)))

    private fun point(id: String, kind: PlaceKind, name: String, dn: Double, de: Double) =
        PrayerPlace(id, kind, name, lat0 + north(dn), lon0 + east(de), lat0 + north(dn), lon0 + east(de))

    private fun cellOf(places: List<PrayerPlace>, streets: List<PrayerStreet> = emptyList(), id: String = PlaceCells.cellOf(lat0, lon0)) =
        PlaceCell(id, 0L, places, streets)

    private fun engine(vararg places: PrayerPlace, streets: List<PrayerStreet> = emptyList(), faith: Boolean = true) =
        PrayerWalkEngine(faith, 7).also { it.addCell(cellOf(places.toList(), streets)) }

    /** Walks east along [dn] from [fromM] to [toM] at [mps], one fix a second, starting at [startMs]. */
    private fun walkEast(
        e: PrayerWalkEngine, fromM: Double, toM: Double, startMs: Long = 0L, dn: Double = 0.0, mps: Double = 1.4,
        acc: Float = 5f, speed: Float? = mps.toFloat()
    ): Pair<List<PrayerWalkEngine.Moment>, Long> {
        val out = ArrayList<PrayerWalkEngine.Moment>()
        var t = startMs; var x = fromM
        while (x <= toM) {
            e.onFix(lat0 + north(dn), lon0 + east(x), acc, speed, t)?.let { out += it }
            x += mps; t += 1000
        }
        return out to t
    }

    // ── Passing places ──

    @Test fun passingASchoolGivesItsPrayer() {
        val e = engine(point("n1", PlaceKind.SCHOOL, "Lincoln Elementary", dn = 10.0, de = 100.0))
        val (m, _) = walkEast(e, 0.0, 200.0)
        assertEquals(1, m.size)
        assertEquals(PlaceKind.SCHOOL, m[0].kind)
        assertEquals("Passing Lincoln Elementary", m[0].title)
        assertTrue(m[0].text, m[0].text.contains("Lincoln Elementary"))
        assertEquals(1, m[0].n)
        assertEquals(1, e.moments().size)
    }

    @Test fun prayersAreSpacedOutAndAPlaceStillInReachWaits() {
        val e = engine(
            point("a", PlaceKind.SCHOOL, "First School", dn = 10.0, de = 50.0),
            point("b", PlaceKind.PARK, "Riverside Park", dn = 10.0, de = 110.0)
        )
        val (m, _) = walkEast(e, 0.0, 250.0)
        assertEquals(listOf(PlaceKind.SCHOOL, PlaceKind.PARK), m.map { it.kind })
        assertTrue("the second waits for the gap", m[1].atMs - m[0].atMs >= PrayerWalkEngine.MIN_GAP_MS)
    }

    @Test fun aPlaceLongPassedWhileWaitingIsLetGo() {
        // Both in reach at the start: the shelter comes first; the park is behind you long before the gap ends.
        // (Hospitals, clinics and care homes are never prayer prompts any more: PlaceKind.HEALTH_CARE, S6.)
        val e = engine(
            point("h", PlaceKind.SHELTER, "Mercy Shelter", dn = 10.0, de = 0.0),
            point("p", PlaceKind.PARK, "Pocket Park", dn = 40.0, de = 20.0)
        )
        val (m, _) = walkEast(e, 0.0, 300.0, mps = 2.0)
        assertEquals(listOf("Mercy Shelter"), m.map { it.name })
    }

    @Test fun theMostImportantPlaceComesFirst() {
        val e = engine(
            point("m", PlaceKind.MARKET, "Corner Market", dn = 5.0, de = 0.0),
            point("h", PlaceKind.SHELTER, "Harbor Shelter", dn = -5.0, de = 0.0)
        )
        val out = ArrayList<PrayerWalkEngine.Moment>()
        for (t in 0..80) e.onFix(lat0, lon0, 5f, 0f, t * 1000L)?.let { out += it }       // standing at the corner
        assertEquals(listOf(PlaceKind.SHELTER, PlaceKind.MARKET), out.map { it.kind })
        assertEquals(0L, out[0].atMs)
        assertEquals(PrayerWalkEngine.MIN_GAP_MS, out[1].atMs)
    }

    @Test fun aPlaceInTwoCellsIsPrayedForOnce() {
        val p = point("w9", PlaceKind.CHURCH, "Grace Church", dn = 5.0, de = 60.0)
        val e = PrayerWalkEngine(true, 1)
        e.addCell(cellOf(listOf(p), id = "2035_-3701"))
        e.addCell(cellOf(listOf(p), id = "2035_-3700"))
        e.addCell(cellOf(listOf(p), id = "2035_-3701"))                                   // the same cell again: ignored
        assertEquals(1, e.placeCount())
        val (there, t) = walkEast(e, 0.0, 120.0)
        val (back, _) = walkEast(e, 0.0, 120.0, startMs = t + 200_000)                   // walk past again later
        assertEquals(1, there.size + back.count { it.kind == PlaceKind.CHURCH })
    }

    @Test fun buildingsAndGroundsCountFromTheirEdge() {
        val park = PrayerPlace("w5", PlaceKind.PARK, "Central Green", lat0 + north(20.0), lon0 + east(150.0), lat0 + north(120.0), lon0 + east(250.0))
        val e = engine(park)
        val (m, _) = walkEast(e, 0.0, 300.0)
        assertEquals(1, m.size)
        // In reach about 25 m before the corner (20 m to the side), not only at its middle.
        val x = (m[0].atMs / 1000.0) * 1.4
        assertTrue("prayed at ${x}m", x in 115.0..151.0)
    }

    @Test fun farNorthPlacesAreFoundToo() {
        val lat = 69.5; val lon = 18.9
        val school = PrayerPlace("n7", PlaceKind.SCHOOL, "Nordlys skole", lat, lon + east(40.0, lat), lat, lon + east(40.0, lat))
        val e = PrayerWalkEngine(true, 3).also { it.addCell(PlaceCell(PlaceCells.cellOf(lat, lon), 0L, listOf(school), emptyList())) }
        assertNotNull(e.onFix(lat, lon, 5f, 0f, 0L))
    }

    @Test fun noPrayersInAVehicleOrWithAVagueFix() {
        val e = engine(point("s", PlaceKind.SCHOOL, "Hill School", dn = 5.0, de = 100.0))
        assertTrue(walkEast(e, 0.0, 200.0, mps = 12.0).first.isEmpty())                    // driving past
        val e2 = engine(point("s", PlaceKind.SCHOOL, "Hill School", dn = 5.0, de = 100.0))
        assertTrue(walkEast(e2, 0.0, 200.0, acc = 120f).first.isEmpty())                   // the GPS can't tell where you are
        val e3 = engine(point("s", PlaceKind.SCHOOL, "Hill School", dn = 5.0, de = 100.0))
        assertEquals(1, walkEast(e3, 0.0, 200.0, speed = null).first.size)                 // no speed reported: fine
    }

    // ── Streets and the homes around you ──

    @Test fun aStreetYouWalkAlongIsPrayedForOnce() {
        val oak = PrayerStreet("w20", "Oak Avenue", doubleArrayOf(lat0, lon0 + east(-50.0), lat0, lon0 + east(2000.0)))
        val e = engine(streets = listOf(oak))
        val (m, _) = walkEast(e, 0.0, 500.0)                                                 // under 6 minutes: no "homes" prayer yet
        assertEquals(1, m.size)
        assertEquals(PlaceKind.STREET, m[0].kind)
        assertEquals("On Oak Avenue", m[0].title)
        assertTrue(m[0].text.contains("Oak Avenue"))
        assertTrue(m[0].atMs >= PrayerWalkEngine.STREET_DWELL_MS)
    }

    @Test fun streetPrayersAreSpacedFurtherApart() {
        val oak = PrayerStreet("w20", "Oak Avenue", doubleArrayOf(lat0, lon0 + east(-50.0), lat0, lon0 + east(200.0)))
        val elmX = 100.0
        val elm = PrayerStreet("w21", "Elm Street", doubleArrayOf(lat0 + north(-50.0), lon0 + east(elmX), lat0 + north(3000.0), lon0 + east(elmX)))
        val e = engine(streets = listOf(oak, elm))
        val out = ArrayList<PrayerWalkEngine.Moment>()
        var t = 0L
        // 60 s along Oak (about 84 m), then north up Elm for 6 minutes.
        for (s in 0 until 60) { e.onFix(lat0, lon0 + east(s * 1.4), 5f, 1.4f, t)?.let { out += it }; t += 1000 }
        for (s in 0 until 360) { e.onFix(lat0 + north(40.0 + s * 1.4), lon0 + east(elmX), 5f, 1.4f, t)?.let { out += it }; t += 1000 }
        assertEquals(listOf("Oak Avenue", "Elm Street"), out.filter { it.kind == PlaceKind.STREET }.map { it.name })
        assertTrue(out[1].atMs - out[0].atMs >= PrayerWalkEngine.STREET_GAP_MS)
    }

    @Test fun withNothingNearbyTheHomesAroundYouArePrayedFor() {
        val e = PrayerWalkEngine(true, 5)
        val (m, _) = walkEast(e, 0.0, 420.0, mps = 1.0)                                    // 7 minutes, no places known
        assertEquals(1, m.size)
        assertEquals(PlaceKind.HOMES, m[0].kind)
        assertEquals("The homes around you", m[0].title)
        assertEquals(PrayerWalkEngine.HOMES_GAP_MS, m[0].atMs)
        // Standing still for as long: nothing.
        val still = PrayerWalkEngine(true, 5)
        var any = false
        for (s in 0..420) if (still.onFix(lat0, lon0, 5f, 0f, s * 1000L) != null) any = true
        assertFalse(any)
    }

    @Test fun wellnessModeLeavesChurchesOut() {
        val e = engine(point("c", PlaceKind.CHURCH, "Grace Church", dn = 5.0, de = 50.0), faith = false)
        assertEquals(0, e.placeCount())
        assertTrue(walkEast(e, 0.0, 120.0).first.isEmpty())
        val school = engine(point("s", PlaceKind.SCHOOL, "Hill School", dn = 5.0, de = 50.0), faith = false)
        val m = walkEast(school, 0.0, 120.0).first.single()
        assertNull(firstFaithWord(m.text))
    }

    // ── The words ──

    @Test fun everyKindHasWordsInBothModesWithThePlaceFilledIn() {
        val leading = Regex("(^|[.!?:]\\s+)this\\b")
        for (faith in listOf(true, false)) for (k in PlaceKind.entries) {
            if (!PrayerWords.covers(k, faith)) continue
            val variants = PrayerWords.all(faith)[k]
            assertFalse("$k faith=$faith has words", variants.isNullOrEmpty())
            for (pick in 0 until variants!!.size) for (name in listOf("Lincoln Elementary", "")) {
                val t = PrayerWords.text(k, name, faith, pick)
                assertFalse(t, t.contains("{") || t.contains("}"))
                assertFalse("generic name must not start a sentence: $t", leading.containsMatchIn(t))
                if (name.isNotEmpty() && k != PlaceKind.HOMES) assertTrue(t, t.contains(name))
                if (faith) assertTrue(t, t.endsWith("Amen.")) else assertNull("faith word in Wellness: $t", firstFaithWord(t))
                assertTrue("short enough to read at a glance: $t", t.length <= 200)
            }
        }
        assertEquals(PrayerWords.text(PlaceKind.SCHOOL, "", true, 0), PrayerWords.text(PlaceKind.SCHOOL, "", true, 3))   // wraps
        assertEquals(PrayerWords.text(PlaceKind.SCHOOL, "", true, -1), PrayerWords.text(PlaceKind.SCHOOL, "", true, 2))
    }

    @Test fun titles() {
        assertEquals("Passing a school", PrayerWords.title(PlaceKind.SCHOOL, ""))
        assertEquals("Passing a fire or ambulance station", PrayerWords.title(PlaceKind.RESCUE, ""))
        assertEquals("Passing Mercy Hospital", PrayerWords.title(PlaceKind.HOSPITAL, "Mercy Hospital"))
        assertEquals("On Oak Avenue", PrayerWords.title(PlaceKind.STREET, "Oak Avenue"))
        assertEquals("The homes around you", PrayerWords.title(PlaceKind.HOMES, ""))
        assertEquals("Prayer walk map", PrayerWords.featureName(true))
        assertEquals("Kindness walk map", PrayerWords.featureName(false))
        assertNull(firstFaithWord(PrayerWords.featureName(false)))
    }

    @Test fun kindsMatchTheServer() {
        // The server's PLACE_KINDS (placesCore.ts), in the same priority order.
        val server = listOf("hospital", "care", "shelter", "school", "nursery", "college", "church", "rescue", "police", "prison",
            "civic", "clinic", "library", "community", "market", "park")
        assertEquals(server, PlaceKind.entries.filter { it != PlaceKind.STREET && it != PlaceKind.HOMES }.sortedBy { it.priority }.map { it.key })
        for (k in server) assertNotNull(PlaceKind.fromKey(k))
        assertNull(PlaceKind.fromKey("casino"))
    }

    // ── Cells ──

    @Test fun cellsMatchTheServerRule() {
        assertEquals("2001_-3701", PlaceCells.cellOf(40.02, -74.02))
        assertEquals("-1_0", PlaceCells.cellOf(-0.0001, 0.0001))
        assertEquals("0_0", PlaceCells.cellOf(0.0, 0.0))
        assertEquals("2035_-3701", PlaceCells.cellOf(40.71, -74.01))
        assertEquals("280_-10", PlaceCells.cellOf(5.6037, -0.187))                             // Accra
        for (ok in listOf("2006_-3756", "0_0", "-4500_-9000", "4499_8999")) assertTrue(ok, PlaceCells.isCellId(ok))
        for (bad in listOf("4500_0", "0_9000", "-0_1", "1_-0", "1.5_2", "a_b", "", "1_", "12345_1")) assertFalse(bad, PlaceCells.isCellId(bad))
    }

    @Test fun theNextCellIsReadyBeforeYouReachItsEdge() {
        // The middle of a cell: just that one.
        val mid = PlaceCells.cellsNear(40.71, -74.01, 300.0)
        assertEquals(listOf("2035_-3701"), mid)
        // 100 m from the east edge (-74.00): its neighbour too.
        val near = PlaceCells.cellsNear(40.71, -74.0 - east(100.0), 300.0)
        assertEquals("2035_-3701", near.first())
        assertTrue(near.toString(), "2035_-3700" in near)
        assertEquals(near.size, near.toSet().size)
    }

    private fun payload(cell: String, places: JSONArray, streets: JSONArray, v: Int = 1) =
        JSONObject().put("v", v).put("cell", cell).put("at", 123L).put("p", places).put("s", streets).toString()

    @Test fun theServersAnswerIsReadCarefully() {
        val places = JSONArray()
            .put(JSONArray(listOf("w2", "school", "Lincoln‮ Elementary", 40.7099, -74.0104, 40.7104, -74.0098)))
            .put(JSONArray(listOf("n3", "church", "Grace Church", 40.715, -74.015, 40.715, -74.015)))
            .put(JSONArray(listOf("n4", "casino", "Lucky", 40.7, -74.0, 40.7, -74.0)))           // a kind this version doesn't know
            .put(JSONArray(listOf("n5", "school", "Bad box", 40.8, -74.0, 40.7, -74.0)))         // south above north
            .put(JSONArray(listOf("n6", "school", "Off the map", 95.0, -74.0, 95.0, -74.0)))
            .put(JSONArray(listOf("", "school", "No id", 40.7, -74.0, 40.7, -74.0)))
            .put(JSONArray(listOf("n7", "street", "Not a place", 40.7, -74.0, 40.7, -74.0)))
            .put(JSONArray(listOf("n8", "park")))
            .put("junk")
        val streets = JSONArray()
            .put(JSONArray().put("w20").put("Oak Avenue").put(JSONArray(listOf(40.71, -74.012, 40.71, -74.01))))
            .put(JSONArray().put("w21").put("Odd").put(JSONArray(listOf(40.71, -74.012, 40.71))))
            .put(JSONArray().put("w22").put("").put(JSONArray(listOf(40.71, -74.012, 40.71, -74.01))))
            .put(JSONArray().put("w23").put("Too far north").put(JSONArray(listOf(91.0, -74.012, 40.71, -74.01))))
        val c = PlaceCells.parse(payload("2035_-3701", places, streets), "2035_-3701")
        assertNotNull(c)
        c!!
        assertEquals(listOf("w2", "n3"), c.places.map { it.id })
        assertEquals("Lincoln Elementary", c.places[0].name)
        assertFalse(c.places[0].isPoint)
        assertTrue(c.places[1].isPoint)
        assertEquals(listOf("Oak Avenue"), c.streets.map { it.name })
        assertEquals(123L, c.fetchedAt)
        // Not this cell, another version, or not JSON at all: nothing.
        assertNull(PlaceCells.parse(payload("2035_-3702", places, streets), "2035_-3701"))
        assertNull(PlaceCells.parse(payload("2035_-3701", places, streets, v = 2), "2035_-3701"))
        assertNull(PlaceCells.parse("<html>captive portal</html>", "2035_-3701"))
        assertEquals(0, PlaceCells.parse(payload("0_0", JSONArray(), JSONArray()), "0_0")!!.places.size)
    }

    @Test fun longNamesAreCut() {
        val n = PlaceCells.cleanName("A".repeat(200))
        assertTrue(n.length <= PlaceCells.NAME_MAX)
        assertTrue(n.endsWith("…"))
        assertEquals("St. Mary's", PlaceCells.cleanName("  St.\u0000  Mary's ​"))
    }

    @Test fun failedLookupsWaitLongerEachTime() {
        assertEquals(listOf(60_000L, 120_000L, 240_000L, 480_000L, 900_000L, 900_000L), listOf(1, 2, 3, 4, 5, 9).map { PlaceCells.backoffMs(it) })
    }

    // ── What a walk keeps ──

    @Test fun thePlacesPrayedForAreKeptWithTheWalk() {
        val list = listOf(
            PrayedPlace(PlaceKind.STREET, "Oak Avenue", 40.71, -74.01, 1000L, "Lord, bless the homes on Oak Avenue. Amen."),
            PrayedPlace(PlaceKind.SCHOOL, "Lincoln", 40.711, -74.011, 2000L, "x"),
            PrayedPlace(PlaceKind.SCHOOL, "", 40.712, -74.012, 3000L),
            PrayedPlace(PlaceKind.HOSPITAL, "Mercy", 40.713, -74.013, 4000L),
            PrayedPlace(PlaceKind.HOMES, "", 40.714, -74.014, 5000L)
        )
        val back = PrayerLog.parse(PrayerLog.serialize(list))
        assertEquals(list, back)
        assertEquals("a hospital, 2 schools, a street and the homes around you", PrayerLog.summary(list))
        assertEquals("You prayed for a hospital, 2 schools, a street and the homes around you.", PrayerLog.sentence(list, true))
        assertEquals("You sent kind wishes to a hospital, 2 schools, a street and the homes around you.", PrayerLog.sentence(list, false))
        assertEquals("a park", PrayerLog.summary(listOf(PrayedPlace(PlaceKind.PARK, "", 0.0, 0.0, 0L))))
        assertEquals("", PrayerLog.sentence(emptyList(), true))
        assertEquals("Passing a school", back[2].title)
        assertTrue(PrayerLog.parse("not json").isEmpty())
        assertTrue(PrayerLog.parse("""[{"k":"casino","n":"x","a":1,"o":1,"t":1},{"k":"park","a":200,"o":1}]""").isEmpty())
    }

    @Test fun theWalkRecordKeepsItsCount() {
        val r = WalkRecord(
            id = "w1700000000000", startMs = 1_700_000_000_000L, endMs = 1_700_000_600_000L, venue = WalkVenue.OUTDOOR, planId = FREE_WALK.id,
            activeSec = 600, stillSec = 0, distanceM = 800, steps = 1100, bandSec = List(PaceBand.entries.size) { 0 }, avgKmh = 4.8,
            adherence = null, warmUpDone = null, coolDownDone = null, kcal = 40, hasRoute = true, aiCheck = "", prayers = 6
        )
        assertEquals(6, walkRecordFromJson(walkRecordToJson(r))!!.prayers)
        val old = walkRecordToJson(r.copy(prayers = 0))
        assertFalse(old.has("pr"))
        assertEquals(0, walkRecordFromJson(old)!!.prayers)
    }
}
