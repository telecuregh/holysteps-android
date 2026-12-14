package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

// ═════════════════════════════════════════════════════════════════════════════
// Prayer walk map (in Wellness mode, the Kindness walk map). As you walk, a short prayer for what you pass: a school,
// a church, a park, a neighbor's street. Never a hospital, clinic or care home: no prayer or message is ever set off by
// being near a place of health care (WA RCW 19.373.080 and Nevada's SB 370 ban such geofences); the sick and those who
// care for them are prayed for instead in the neighborhood prayers, which no place sets off.
//
// Privacy: the phone asks HolySteps' server for the places in one map square at a time (a "cell", 0.02° on a side,
// about 2 km), never for a position. Which places you actually pass is worked out here, on the phone, and the list of
// places you prayed for is kept with the walk on the phone only.
//
// Pure: no Android here, so all of it is tested on its own (PrayerWalkTest). PlaceStore fetches and keeps the cells;
// PrayerSession runs this during a recorded walk.
// ═════════════════════════════════════════════════════════════════════════════

/** What a place is. [key] matches the server (placesCore.ts PLACE_KINDS); lower [priority] is prayed for first. */
enum class PlaceKind(val key: String, val emoji: String, val one: String, val many: String, val generic: String, val priority: Int) {
    HOSPITAL("hospital", "🏥", "hospital", "hospitals", "this hospital", 0),
    CARE("care", "🏡", "care home", "care homes", "this care home", 1),
    SHELTER("shelter", "🤲", "shelter", "shelters", "this shelter", 2),
    SCHOOL("school", "🏫", "school", "schools", "this school", 3),
    NURSERY("nursery", "🧸", "nursery", "nurseries", "this nursery", 4),
    COLLEGE("college", "🎓", "college", "colleges", "this college", 5),
    CHURCH("church", "⛪", "church", "churches", "this church", 6),
    RESCUE("rescue", "🚒", "fire or ambulance station", "fire and ambulance stations", "this station", 7),
    POLICE("police", "🚓", "police station", "police stations", "this police station", 8),
    PRISON("prison", "🔒", "prison", "prisons", "this prison", 9),
    CIVIC("civic", "🏛️", "town hall or court", "town halls and courts", "this place", 10),
    CLINIC("clinic", "🩺", "clinic", "clinics", "this clinic", 11),
    LIBRARY("library", "📚", "library", "libraries", "this library", 12),
    COMMUNITY("community", "🤝", "community center", "community centers", "this community center", 13),
    MARKET("market", "🛒", "shop or market", "shops and markets", "this shop", 14),
    PARK("park", "🌳", "park", "parks", "this park", 15),
    /** A named street you walked along (not from the place list, but from its streets). */
    STREET("street", "🏠", "street", "streets", "this street", 16),
    /** No place nearby for a while: a prayer for the homes around you. */
    HOMES("homes", "🏘️", "neighborhood", "neighborhoods", "the homes around you", 17);

    companion object {
        fun fromKey(k: String?): PlaceKind? = entries.firstOrNull { it.key == k }

        /** Places of health care: never matched, prayed for or saved, even if the server still lists them. */
        val HEALTH_CARE: Set<PlaceKind> = setOf(HOSPITAL, CARE, CLINIC)
    }
}

/** A place from the lookup. A point has [s] == [n] and [w] == [e]; a building or grounds has the box it covers. */
data class PrayerPlace(val id: String, val kind: PlaceKind, val name: String, val s: Double, val w: Double, val n: Double, val e: Double) {
    val lat: Double get() = (s + n) / 2
    val lon: Double get() = (w + e) / 2
    val isPoint: Boolean get() = s == n && w == e
}

/** A named street piece: [pts] holds lat, lon, lat, lon, … */
class PrayerStreet(val id: String, val name: String, val pts: DoubleArray)

/** One map square's places and streets, as the server sent them. */
class PlaceCell(val id: String, val fetchedAt: Long, val places: List<PrayerPlace>, val streets: List<PrayerStreet>)

object PlaceCells {
    /** Cells per degree: a cell is 0.02° on a side. The same rule as the server's placesCore.ts. */
    const val PER_DEG = 50
    const val MAX_PLACES = 1000
    const val MAX_STREETS = 5000
    const val MAX_COORDS = 300_000
    const val NAME_MAX = 80

    private val CELL_RE = Regex("^(-?[0-9]{1,4})_(-?[0-9]{1,4})$")
    private val CONTROL = Regex("[\\u0000-\\u001f\\u007f-\\u009f\\u200b-\\u200f\\u202a-\\u202e\\u2066-\\u2069\\ufeff]")

    fun cellOf(lat: Double, lon: Double): String =
        "${floor(lat * PER_DEG + 1e-9).toInt()}_${floor(lon * PER_DEG + 1e-9).toInt()}"

    fun isCellId(s: String): Boolean {
        val m = CELL_RE.matchEntire(s) ?: return false
        val (a, b) = m.destructured
        if (a == "-0" || b == "-0") return false
        val lat = a.toInt(); val lon = b.toInt()
        return lat in -90 * PER_DEG until 90 * PER_DEG && lon in -180 * PER_DEG until 180 * PER_DEG
    }

    /** The cell [lat],[lon] is in, then any neighbor within [marginM] (so places just across an edge are ready in time). */
    fun cellsNear(lat: Double, lon: Double, marginM: Double): List<String> {
        val m = Geo.metersPerDeg(lat)
        val dLat = marginM / m.first; val dLon = if (m.second > 1.0) marginM / m.second else 0.0
        val out = LinkedHashSet<String>()
        out += cellOf(lat, lon)
        for (la in doubleArrayOf(lat - dLat, lat, lat + dLat)) for (lo in doubleArrayOf(lon - dLon, lon, lon + dLon)) {
            if (la < -90.0 || la >= 90.0 || lo < -180.0 || lo >= 180.0) continue
            out += cellOf(la, lo)
        }
        return out.toList()
    }

    /** How long to leave a cell alone after [failuresInARow] failed lookups: 1, 2, 4, 8 minutes, then every 15. */
    fun backoffMs(failuresInARow: Int): Long = minOf(15L * 60_000, 60_000L * (1L shl (failuresInARow - 1).coerceIn(0, 4)))

    fun cleanName(raw: String): String {
        val s = raw.replace(CONTROL, " ").replace(Regex("\\s+"), " ").trim()
        return if (s.length <= NAME_MAX) s else s.take(NAME_MAX - 1).trimEnd() + "…"
    }

    /** The server's answer for [expect], or null if it is not one (wrong cell, wrong version, damaged). */
    fun parse(json: String, expect: String): PlaceCell? = try {
        val o = JSONObject(json)
        if (o.optInt("v") != 1 || o.optString("cell") != expect) null else {
            val at = o.optLong("at", 0L)
            val places = ArrayList<PrayerPlace>()
            val pa = o.optJSONArray("p") ?: JSONArray()
            for (i in 0 until min(pa.length(), MAX_PLACES)) {
                val r = pa.optJSONArray(i) ?: continue
                if (r.length() < 7) continue
                val kind = PlaceKind.fromKey(r.optString(1)) ?: continue          // a kind this version doesn't know: skipped
                if (kind == PlaceKind.STREET || kind == PlaceKind.HOMES) continue
                if (kind in PlaceKind.HEALTH_CARE) continue                       // no prompts near health care (see top)
                val id = r.optString(0).take(24)
                val s = r.optDouble(3); val w = r.optDouble(4); val n = r.optDouble(5); val e = r.optDouble(6)
                if (id.isBlank() || !Geo.validLat(s) || !Geo.validLat(n) || !Geo.validLon(w) || !Geo.validLon(e) || s > n || w > e) continue
                places += PrayerPlace(id, kind, cleanName(r.optString(2, "")), s, w, n, e)
            }
            val streets = ArrayList<PrayerStreet>()
            var coords = 0
            val sa = o.optJSONArray("s") ?: JSONArray()
            for (i in 0 until min(sa.length(), MAX_STREETS)) {
                val r = sa.optJSONArray(i) ?: continue
                val id = r.optString(0).take(24)
                val name = cleanName(r.optString(1, ""))
                val line = r.optJSONArray(2) ?: continue
                val count = line.length()
                if (id.isBlank() || name.isBlank() || count < 4 || count % 2 != 0 || coords + count > MAX_COORDS) continue
                val pts = DoubleArray(count) { line.optDouble(it) }
                var ok = true
                for (k in 0 until count step 2) if (!Geo.validLat(pts[k]) || !Geo.validLon(pts[k + 1])) { ok = false; break }
                if (!ok) continue
                coords += count
                streets += PrayerStreet(id, name, pts)
            }
            PlaceCell(expect, at, places, streets)
        }
    } catch (_: Exception) { null }
}

internal object Geo {
    private const val R = 6_371_008.8
    fun validLat(v: Double) = !v.isNaN() && v >= -90.0 && v <= 90.0
    fun validLon(v: Double) = !v.isNaN() && v >= -180.0 && v <= 180.0
    /** Meters per degree of latitude and of longitude around [lat]. */
    fun metersPerDeg(lat: Double): Pair<Double, Double> {
        val perLat = PI * R / 180.0
        return perLat to perLat * cos(lat * PI / 180.0)
    }

    /** Meters from a point to a box (0 inside it). */
    fun toBoxM(lat: Double, lon: Double, p: PrayerPlace): Double {
        val m = metersPerDeg(lat)
        val dy = max(0.0, max(p.s - lat, lat - p.n)) * m.first
        val dx = max(0.0, max(p.w - lon, lon - p.e)) * m.second
        return hypot(dx, dy)
    }

    /** Meters from a point to the segment between point [i] and [i]+1 of [pts]. */
    fun toSegmentM(lat: Double, lon: Double, pts: DoubleArray, i: Int): Double {
        val m = metersPerDeg(lat)
        val ax = (pts[2 * i + 1] - lon) * m.second; val ay = (pts[2 * i] - lat) * m.first
        val bx = (pts[2 * i + 3] - lon) * m.second; val by = (pts[2 * i + 2] - lat) * m.first
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 == 0.0) 0.0 else ((-ax * dx - ay * dy) / len2).coerceIn(0.0, 1.0)
        return hypot(ax + t * dx, ay + t * dy)
    }
}

// ── The words ────────────────────────────────────────────────────────────────

/**
 * The prayers (Faith mode) and kind wishes (Wellness mode). "{place}" is the place's name, or "this school" and the
 * like when it has none, so it never starts a sentence. Wellness lines carry no faith words at all.
 */
object PrayerWords {
    private val FAITH: Map<PlaceKind, List<String>> = mapOf(
        PlaceKind.HOSPITAL to listOf(
            "Lord, You are the God who heals. Be near every patient in {place}, comfort the frightened, and give the nurses and doctors strength and skill. Amen.",
            "Father, bring Your peace to the families waiting in {place}. Guide every hand that treats, and let healing come. Amen.",
            "Jesus, You touched the sick and made them whole. Touch those in pain in {place} today, and refresh the staff on their long shifts. Amen."
        ),
        PlaceKind.CARE to listOf(
            "Father, be close to the older people at {place}. Let no one there feel forgotten, and give the carers patience and joy. Amen.",
            "Lord, thank You for every long life lived at {place}. Ease their pain, quiet their worries, and send them visitors and kindness. Amen."
        ),
        PlaceKind.SHELTER to listOf(
            "Lord, You care for the poor and the hungry. Provide for everyone {place} serves, bless the volunteers, and open the way to a safe home. Amen.",
            "Father, let everyone who comes to {place} today be met with dignity, a warm meal and real hope. Amen."
        ),
        PlaceKind.SCHOOL to listOf(
            "Lord, bless the teachers and children at {place}. Give the teachers patience and joy, and keep every child safe, seen and loved. Amen.",
            "Father, fill {place} with wisdom and kindness. Protect the children on their way in and out, and strengthen everyone who cares for them. Amen.",
            "Jesus, You welcomed the little children. Be with the pupils of {place}: guard their hearts, open their minds, and let them know they are loved. Amen."
        ),
        PlaceKind.NURSERY to listOf(
            "Lord, hold the little ones at {place} close. Give their carers gentle hands and patient hearts, and keep every child safe today. Amen.",
            "Father, thank You for the children at {place}. Let them grow in laughter and love, and give their parents peace while they are apart. Amen."
        ),
        PlaceKind.COLLEGE to listOf(
            "Lord, guide the students at {place}. Steady the anxious, give clarity to those studying, and help each one find purpose and good friends. Amen.",
            "Father, give the teachers and researchers at {place} wisdom, and let what is learned there serve the world. Amen."
        ),
        PlaceKind.CHURCH to listOf(
            "Lord, bless {place}: its pastor, its people and its neighbors. Make it a light on this street and a home for anyone who walks in. Amen.",
            "Father, pour out Your Spirit on {place}. Unite the congregation in love, and let this neighborhood see Jesus in them. Amen.",
            "Jesus, You are building Your church. Strengthen {place} to serve the hurting and welcome the lonely. Amen."
        ),
        PlaceKind.RESCUE to listOf(
            "Lord, protect the firefighters and paramedics at {place}. Keep them safe on every call, and give them courage, calm and rest. Amen.",
            "Father, thank You for those who run toward danger. Bring everyone at {place} home safely at the end of their shift. Amen."
        ),
        PlaceKind.POLICE to listOf(
            "Lord, protect the officers at {place} and the people they serve. Give them wisdom, fairness and courage, and bring justice and peace to this community. Amen.",
            "Father, let {place} be where the hurting find help and the wronged find justice. Keep its officers safe and honest. Amen."
        ),
        PlaceKind.PRISON to listOf(
            "Lord, remember those inside {place}. Bring hope and change to every heart, comfort to their families, and integrity to the staff. Amen.",
            "Jesus, You came to set captives free. Meet the people in {place} with mercy, and give them a real second chance. Amen."
        ),
        PlaceKind.CIVIC to listOf(
            "Father, give wisdom to those who serve at {place}. Let them lead honestly and fairly, and seek the good of everyone in this city. Amen.",
            "Lord, we pray for all in authority. Let the decisions made at {place} bring justice and peace to this community. Amen."
        ),
        PlaceKind.CLINIC to listOf(
            "Lord, bless {place} and everyone who comes through its doors today. Give the staff wisdom and kindness, and bring healing and good news. Amen.",
            "Father, comfort everyone waiting at {place} for an answer, and let them leave with hope. Amen."
        ),
        PlaceKind.LIBRARY to listOf(
            "Lord, bless {place} and everyone who reads and learns there. Let it be a safe, quiet place for curious minds and lonely hearts. Amen."
        ),
        PlaceKind.COMMUNITY to listOf(
            "Lord, let {place} bring neighbors together. Bless the people who run it and the groups that meet there. Amen."
        ),
        PlaceKind.MARKET to listOf(
            "Lord, bless the workers at {place} on their long shifts. Provide for every family that shops there, and let no one go hungry. Amen.",
            "Father, thank You for our daily bread. Bless the hands that stock, serve and deliver at {place}. Amen."
        ),
        PlaceKind.PARK to listOf(
            "Father, thank You for {place}. Keep the children who play there safe, draw families close, and let the lonely find a friendly face. Amen.",
            "Lord, Your creation speaks of You. Let everyone who rests in {place} today find peace and fresh strength. Amen."
        ),
        PlaceKind.STREET to listOf(
            "Lord, bless the homes on {place}. Bring peace to every family, comfort to anyone alone, and healing to anyone who is sick. Amen.",
            "Father, I pray for my neighbors on {place}: protect the children, strengthen every marriage, and draw each heart to You. Amen.",
            "Jesus, You know every name behind the doors on {place}. Be their peace today, and help me be a good neighbor. Amen."
        ),
        PlaceKind.HOMES to listOf(
            "Lord, bless the homes I'm passing. Bring peace to every family, comfort to anyone alone, and healing to anyone who is sick. Amen.",
            "Father, I don't know their names, but You do. Watch over the neighbors around me, and help me love them well. Amen.",
            "Lord, let Your peace rest on this neighborhood: on every home, every child and every tired parent. Amen.",
            "Lord, be near everyone who is sick today, and give strength and rest to all who care for them. Amen."
        )
    )

    private val CALM: Map<PlaceKind, List<String>> = mapOf(
        PlaceKind.HOSPITAL to listOf(
            "Wishing everyone in {place} comfort and healing, and the nurses and doctors strength for their shift.",
            "May the families waiting in {place} hear good news and have kind people beside them."
        ),
        PlaceKind.CARE to listOf(
            "May the older people at {place} feel remembered and cared for, and may their carers have patience and rest.",
            "Wishing everyone at {place} a visit, a laugh and a gentle day."
        ),
        PlaceKind.SHELTER to listOf(
            "May everyone {place} serves find a warm meal, a safe bed and someone who treats them with dignity.",
            "Wishing the volunteers at {place} strength, and everyone they help a real way forward."
        ),
        PlaceKind.SCHOOL to listOf(
            "May the teachers at {place} have patience and joy, and every child there feel safe, seen and loved.",
            "Wishing the children of {place} good friends, curious minds and a safe walk home."
        ),
        PlaceKind.NURSERY to listOf(
            "May the little ones at {place} feel safe and happy, and their carers have gentle hands and patient hearts."
        ),
        PlaceKind.COLLEGE to listOf(
            "Wishing the students at {place} calm before their exams, good friends and a sense of purpose."
        ),
        PlaceKind.RESCUE to listOf(
            "Wishing the crews at {place} safe calls, steady hands and a quiet shift."
        ),
        PlaceKind.POLICE to listOf(
            "Wishing the officers at {place} a safe shift, and this neighborhood fairness and peace."
        ),
        PlaceKind.PRISON to listOf(
            "May the people inside {place} find hope and a second chance, and their families comfort."
        ),
        PlaceKind.CIVIC to listOf(
            "May the people who serve at {place} work honestly and fairly for the good of everyone here."
        ),
        PlaceKind.CLINIC to listOf(
            "Wishing everyone who visits {place} today good news, and the staff kindness and patience."
        ),
        PlaceKind.LIBRARY to listOf(
            "May {place} be a quiet, welcoming place for curious minds and anyone looking for company."
        ),
        PlaceKind.COMMUNITY to listOf(
            "May {place} bring neighbors together, and may everyone who helps run it feel thanked."
        ),
        PlaceKind.MARKET to listOf(
            "Wishing the workers at {place} kind customers and a good rest after their shift."
        ),
        PlaceKind.PARK to listOf(
            "May the children who play in {place} be safe, and everyone who rests there find a little peace."
        ),
        PlaceKind.STREET to listOf(
            "May the homes on {place} be peaceful today, and may anyone alone there feel a little less alone.",
            "Wishing every family on {place} a calm day, kind words and good sleep."
        ),
        PlaceKind.HOMES to listOf(
            "May the homes around you be peaceful today, and may anyone alone there feel a little less alone.",
            "Wishing every neighbor around you a kind word and a good night's sleep.",
            "Wishing comfort to everyone who is unwell today, and strength to all who care for them."
        )
    )

    fun all(faith: Boolean): Map<PlaceKind, List<String>> = if (faith) FAITH else CALM

    /** Kinds this mode prays for (or sends wishes to). Wellness mode keeps faith out entirely, churches included. */
    fun covers(kind: PlaceKind, faith: Boolean): Boolean = kind !in PlaceKind.HEALTH_CARE && (faith || kind != PlaceKind.CHURCH)

    /** The words for [kind], the [pick]th variant (any number; it wraps), with the place filled in. */
    fun text(kind: PlaceKind, name: String, faith: Boolean, pick: Int): String {
        val list = all(faith)[kind].orEmpty().ifEmpty { all(faith).getValue(PlaceKind.HOMES) }
        val place = name.ifBlank { com.holysteps.app.i18n.tr(kind.generic) }
        return com.holysteps.app.i18n.tr(list[Math.floorMod(pick, list.size)]).replace("{place}", place)
    }

    /** The prayer as Grace recorded it: the kind of place ("this school") stands where the place's name would be. */
    fun forGrace(kind: PlaceKind, name: String, text: String): String =
        if (name.isBlank()) text else text.replace(name, com.holysteps.app.i18n.tr(kind.generic))

    /** "Passing Lincoln Elementary", "Passing a school", "On Oak Avenue", "The homes around you". */
    fun title(kind: PlaceKind, name: String): String = when (kind) {
        PlaceKind.HOMES -> "The homes around you"
        PlaceKind.STREET -> "On ${name.ifBlank { "your street" }}"
        else -> if (name.isNotBlank()) "Passing $name" else "Passing a ${kind.one}"
    }

    /** What the feature is called in each mode. */
    fun featureName(faith: Boolean) = if (faith) "Prayer walk map" else "Kindness walk map"
}

// ── The engine ───────────────────────────────────────────────────────────────

/**
 * Decides, fix by fix, when there is a prayer for what you are passing. One prayer at a time, with at least
 * [MIN_GAP_MS] between them, so a busy street is a walk with God and not a list to read. A place you passed while
 * waiting is still prayed for if it was within the last [SEEN_KEEP_MS]; the most important (a hospital before a shop)
 * comes first. After [STREET_DWELL_MS] on one named street, its homes; and if nothing comes up for [HOMES_GAP_MS] of
 * walking, the homes around you.
 *
 * Thread-safe: fixes arrive on the location thread, cells from the network.
 */
class PrayerWalkEngine(private val faith: Boolean, private val seed: Int) {
    data class Moment(
        val n: Int, val kind: PlaceKind, val name: String, val title: String, val text: String,
        val lat: Double, val lon: Double, val atMs: Long
    )

    companion object {
        const val MIN_GAP_MS = 75_000L
        const val SEEN_KEEP_MS = 45_000L
        const val STREET_DWELL_MS = 40_000L
        const val STREET_GAP_MS = 180_000L
        const val HOMES_GAP_MS = 360_000L
        const val HOMES_MIN_MOVE_M = 200.0
        /** Fixes vaguer than this can't tell which side of a street you're on, so they don't match places. */
        const val MAX_ACCURACY_M = 40f
        const val POINT_REACH_M = 45.0
        const val AREA_REACH_M = 30.0
        const val STREET_REACH_M = 22.0
        /** Faster than a run: in a vehicle, no prayers (and no reading while driving). */
        const val MAX_SPEED_MPS = 6.5f
        private const val GRID = 1000.0          // index buckets of 0.001° (about 110 m by 80 m)
        private const val STREET_GRACE_MS = 12_000L
    }

    private val places = HashMap<String, PrayerPlace>()
    private val streets = HashMap<String, PrayerStreet>()
    private val cells = HashSet<String>()
    /** Places and street segments by the 0.001° buckets their box overlaps; a fix looks in the buckets around it. */
    private val placeIndex = HashMap<Long, MutableList<PrayerPlace>>()
    private class Seg(val street: PrayerStreet, val i: Int)
    private val streetIndex = HashMap<Long, MutableList<Seg>>()

    private val prayed = HashSet<String>()
    private val prayedStreets = HashSet<String>()
    private val seen = HashMap<String, Long>()
    private val moments = ArrayList<Moment>()
    private var startAt = -1L
    private var lastAt = -1L
    private var lastStreetAt = -1L
    private var street: String? = null
    private var streetSince = 0L
    private var streetLastOn = 0L
    private var movedSinceLast = 0.0
    private var prevLat = Double.NaN
    private var prevLon = Double.NaN

    private fun key(latIdx: Int, lonIdx: Int): Long = (latIdx.toLong() shl 32) or (lonIdx.toLong() and 0xffffffffL)
    private fun idx(v: Double): Int = floor(v * GRID).toInt()

    @Synchronized fun hasCell(id: String): Boolean = id in cells
    @Synchronized fun placeCount(): Int = places.size
    @Synchronized fun moments(): List<Moment> = moments.toList()

    @Synchronized fun addCell(c: PlaceCell) {
        if (!cells.add(c.id)) return
        for (p in c.places) {
            if (!PrayerWords.covers(p.kind, faith)) continue
            if (places.putIfAbsent(p.id, p) != null) continue            // the same place from a neighboring cell
            for (a in idx(p.s)..idx(p.n)) for (b in idx(p.w)..idx(p.e)) placeIndex.getOrPut(key(a, b)) { ArrayList(2) }.add(p)
        }
        for (st in c.streets) {
            if (streets.putIfAbsent(st.id, st) != null) continue
            for (i in 0 until st.pts.size / 2 - 1) {
                val la1 = st.pts[2 * i]; val lo1 = st.pts[2 * i + 1]; val la2 = st.pts[2 * i + 2]; val lo2 = st.pts[2 * i + 3]
                val seg = Seg(st, i)
                for (a in idx(min(la1, la2))..idx(max(la1, la2))) for (b in idx(min(lo1, lo2))..idx(max(lo1, lo2))) {
                    streetIndex.getOrPut(key(a, b)) { ArrayList(4) }.add(seg)
                }
            }
        }
    }

    /** The buckets within reach of a fix: one around in latitude, enough in longitude for high latitudes too. */
    private inline fun forBucketsNear(lat: Double, lon: Double, block: (Long) -> Unit) {
        val la = idx(lat); val lo = idx(lon)
        val perLon = Geo.metersPerDeg(lat).second
        val padLon = if (perLon < 1.0) 1 else kotlin.math.ceil(70.0 / perLon * GRID).toInt().coerceIn(1, 6)
        for (a in la - 1..la + 1) for (b in lo - padLon..lo + padLon) block(key(a, b))
    }

    /**
     * A position while walking. Returns the prayer for this moment, or null. [speedMps] null = unknown.
     * [atMs] is a clock that only moves forward (elapsed time).
     */
    @Synchronized fun onFix(lat: Double, lon: Double, accuracyM: Float, speedMps: Float?, atMs: Long): Moment? {
        if (!Geo.validLat(lat) || !Geo.validLon(lon)) return null
        if (startAt < 0) startAt = atMs
        if (speedMps != null && speedMps > MAX_SPEED_MPS) return null
        val sharp = accuracyM <= MAX_ACCURACY_M

        if (sharp) {
            if (!prevLat.isNaN()) movedSinceLast += haversineM(prevLat, prevLon, lat, lon)
            prevLat = lat; prevLon = lon
            noteNearby(lat, lon, accuracyM, atMs)
        }
        if (lastAt >= 0 && atMs - lastAt < MIN_GAP_MS) return null

        // 1. A place you are passing (or just passed), most important first.
        val due = seen.entries.filter { it.key !in prayed && atMs - it.value <= SEEN_KEEP_MS }
            .mapNotNull { e -> places[e.key]?.let { it to e.value } }
            .minWithOrNull(compareBy<Pair<PrayerPlace, Long>> { it.first.kind.priority }.thenByDescending { it.second })
        if (due != null) {
            val p = due.first
            prayed += p.id
            return emit(p.kind, p.name, p.lat, p.lon, atMs)
        }
        // 2. The homes on the street you have been walking along.
        val st = street
        if (st != null && atMs - streetSince >= STREET_DWELL_MS && st.lowercase() !in prayedStreets &&
            (lastStreetAt < 0 || atMs - lastStreetAt >= STREET_GAP_MS)) {
            prayedStreets += st.lowercase()
            lastStreetAt = atMs
            return emit(PlaceKind.STREET, st, lat, lon, atMs)
        }
        // 3. Nothing for a while, and you have kept walking: the homes around you.
        val since = if (lastAt >= 0) lastAt else startAt
        if (atMs - since >= HOMES_GAP_MS && movedSinceLast >= HOMES_MIN_MOVE_M) return emit(PlaceKind.HOMES, "", lat, lon, atMs)
        return null
    }

    private fun noteNearby(lat: Double, lon: Double, accuracyM: Float, atMs: Long) {
        val slack = min(accuracyM.toDouble(), 25.0) * 0.4
        var best: String? = null
        var bestD = STREET_REACH_M + min(accuracyM.toDouble(), 20.0) * 0.4
        forBucketsNear(lat, lon) { k ->
            placeIndex[k]?.forEach { p ->
                if (p.id !in prayed) {
                    val reach = (if (p.isPoint) POINT_REACH_M else AREA_REACH_M) + slack
                    if (Geo.toBoxM(lat, lon, p) <= reach) seen[p.id] = atMs
                }
            }
            streetIndex[k]?.forEach { seg ->
                val d = Geo.toSegmentM(lat, lon, seg.street.pts, seg.i)
                if (d <= bestD) { bestD = d; best = seg.street.name }
            }
        }
        val now = best
        when {
            now != null && now.equals(street, ignoreCase = true) -> streetLastOn = atMs
            now != null -> { street = now; streetSince = atMs; streetLastOn = atMs }
            atMs - streetLastOn > STREET_GRACE_MS -> street = null
        }
        // Forget places long passed (keeps the map small on a long walk).
        if (seen.size > 64) seen.entries.removeAll { atMs - it.value > SEEN_KEEP_MS }
    }

    private fun emit(kind: PlaceKind, name: String, lat: Double, lon: Double, atMs: Long): Moment {
        val n = moments.size + 1
        val m = Moment(n, kind, name, PrayerWords.title(kind, name), PrayerWords.text(kind, name, faith, seed + n), lat, lon, atMs)
        moments += m
        lastAt = atMs
        movedSinceLast = 0.0
        return m
    }
}

// ── The record kept with a walk ──────────────────────────────────────────────

/** A place prayed for on a walk: what, where, when (wall clock) and the words. Kept with the walk, on the phone only. */
data class PrayedPlace(val kind: PlaceKind, val name: String, val lat: Double, val lon: Double, val atMs: Long, val text: String = "") {
    val title: String get() = PrayerWords.title(kind, name)
}

object PrayerLog {
    const val MAX = 400

    fun serialize(list: List<PrayedPlace>): String = JSONArray().also { a ->
        list.take(MAX).forEach { p ->
            a.put(JSONObject().put("k", p.kind.key).put("n", p.name).put("a", p.lat).put("o", p.lon).put("t", p.atMs).put("x", p.text.take(400)))
        }
    }.toString()

    fun parse(raw: String): List<PrayedPlace> = try {
        val a = JSONArray(raw)
        (0 until min(a.length(), MAX)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val kind = PlaceKind.fromKey(o.optString("k")) ?: return@mapNotNull null
            val lat = o.optDouble("a"); val lon = o.optDouble("o")
            if (!Geo.validLat(lat) || !Geo.validLon(lon)) return@mapNotNull null
            PrayedPlace(kind, PlaceCells.cleanName(o.optString("n", "")), lat, lon, o.optLong("t"), o.optString("x", "").take(400))
        }
    } catch (_: Exception) { emptyList() }

    /** "2 schools, a hospital and 3 streets" (the homes around you count once, as "the homes around you"). */
    fun summary(list: List<PrayedPlace>): String {
        if (list.isEmpty()) return ""
        val parts = list.groupBy { it.kind }.toSortedMap(compareBy { it.priority }).map { (k, v) ->
            when {
                k == PlaceKind.HOMES -> "the homes around you"
                v.size == 1 -> "a ${k.one}"
                else -> "${v.size} ${k.many}"
            }
        }
        return when (parts.size) {
            1 -> parts[0]
            else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
        }
    }

    /** The sentence under a finished walk. */
    fun sentence(list: List<PrayedPlace>, faith: Boolean): String {
        val s = summary(list)
        if (s.isBlank()) return ""
        return if (faith) "You prayed for $s." else "You sent kind wishes to $s."
    }
}
