package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// ═════════════════════════════════════════════════════════════════════════════
// How finished walks are written down. Pure: the Android side (WalkRecorder) only decides where the text lives.
// ═════════════════════════════════════════════════════════════════════════════

const val MAX_WALK_RECORDS = 300

fun walkRecordToJson(r: WalkRecord): JSONObject = JSONObject().apply {
    put("id", r.id); put("s", r.startMs); put("e", r.endMs)
    put("v", r.venue.name); put("p", r.planId)
    put("a", r.activeSec); put("st", r.stillSec); put("d", r.distanceM); put("n", r.steps)
    put("b", JSONArray(r.bandSec))
    put("kmh", r.avgKmh)
    r.adherence?.let { put("adh", it) }
    r.warmUpDone?.let { put("wu", it) }
    r.coolDownDone?.let { put("cd", it) }
    put("kc", r.kcal); put("rt", r.hasRoute); put("ai", r.aiCheck)
    put("run", r.runSec); put("veh", r.vehicleSec); put("au", r.auto)
    if (r.prayers > 0) put("pr", r.prayers)
    if (r.stepMm > 0) put("sl", r.stepMm)
}

fun walkRecordFromJson(o: JSONObject): WalkRecord? {
    val id = o.optString("id").takeIf { it.isNotBlank() } ?: return null
    val venue = WalkVenue.entries.firstOrNull { it.name == o.optString("v") } ?: return null
    val band = o.optJSONArray("b")?.let { a -> List(PaceBand.entries.size) { i -> a.optInt(i, 0).coerceAtLeast(0) } }
        ?: List(PaceBand.entries.size) { 0 }
    val start = o.optLong("s"); val end = o.optLong("e")
    if (start <= 0L || end < start) return null
    return WalkRecord(
        id = id, startMs = start, endMs = end, venue = venue, planId = o.optString("p", FREE_WALK.id),
        activeSec = o.optInt("a").coerceAtLeast(0), stillSec = o.optInt("st").coerceAtLeast(0),
        distanceM = o.optInt("d").coerceAtLeast(0), steps = o.optInt("n").coerceAtLeast(0),
        bandSec = band, avgKmh = o.optDouble("kmh", 0.0).let { if (it.isNaN() || it < 0) 0.0 else it },
        adherence = if (o.has("adh")) o.optInt("adh") else null,
        warmUpDone = if (o.has("wu")) o.optBoolean("wu") else null,
        coolDownDone = if (o.has("cd")) o.optBoolean("cd") else null,
        kcal = o.optInt("kc").coerceAtLeast(0), hasRoute = o.optBoolean("rt"), aiCheck = o.optString("ai", ""),
        runSec = o.optInt("run").coerceAtLeast(0), vehicleSec = o.optInt("veh").coerceAtLeast(0), auto = o.optBoolean("au"),
        prayers = o.optInt("pr").coerceIn(0, PrayerLog.MAX),
        stepMm = o.optInt("sl").takeIf { it in 400..1100 } ?: 0
    )
}

fun serializeWalkRecords(list: List<WalkRecord>): String =
    JSONArray().also { arr -> list.takeLast(MAX_WALK_RECORDS).forEach { arr.put(walkRecordToJson(it)) } }.toString()

fun parseWalkRecords(raw: String): List<WalkRecord> = try {
    val arr = JSONArray(raw)
    (0 until arr.length()).mapNotNull { i -> arr.optJSONObject(i)?.let { walkRecordFromJson(it) } }
        .distinctBy { it.id }.sortedBy { it.startMs }
} catch (_: Exception) { emptyList() }

/** Adds [r], replacing one with the same id, keeping only the newest [MAX_WALK_RECORDS]. Returns the new list and the ids that fell off. */
fun addWalkRecord(list: List<WalkRecord>, r: WalkRecord): Pair<List<WalkRecord>, List<String>> {
    val all = (list.filter { it.id != r.id } + r).sortedBy { it.startMs }
    val keep = all.takeLast(MAX_WALK_RECORDS)
    return keep to all.dropLast(keep.size).map { it.id }
}

// ── Routes: one "lat,lon,band,seg" line per point, 5 decimals (about a meter) ───────────────────────────────
// Walks recorded with timing add ",tSec,dM,alt" (alt empty when unknown), which splits and elevation are worked out from.

fun serializeRoute(points: List<RoutePoint>): String =
    points.joinToString("\n") {
        if (it.tSec < 0 && it.dM < 0 && it.altM.isNaN()) String.format(Locale.US, "%.5f,%.5f,%d,%d", it.lat, it.lon, it.band, it.seg)
        else String.format(Locale.US, "%.5f,%.5f,%d,%d,%d,%d,%s", it.lat, it.lon, it.band, it.seg, it.tSec, it.dM,
            if (it.altM.isNaN()) "" else String.format(Locale.US, "%.1f", it.altM))
    }

fun parseRoute(raw: String): List<RoutePoint> =
    raw.lineSequence().mapNotNull { line ->
        val p = line.split(",")
        if (p.size != 4 && p.size != 7) return@mapNotNull null
        val lat = p[0].toDoubleOrNull() ?: return@mapNotNull null
        val lon = p[1].toDoubleOrNull() ?: return@mapNotNull null
        if (lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
        if (p.size == 4) RoutePoint(lat, lon, p[2].toIntOrNull() ?: -1, p[3].toIntOrNull() ?: 0)
        else RoutePoint(lat, lon, p[2].toIntOrNull() ?: -1, p[3].toIntOrNull() ?: 0,
            tSec = p[4].toIntOrNull() ?: -1, dM = p[5].toIntOrNull() ?: -1,
            altM = p[6].toFloatOrNull()?.takeIf { it in -500f..9000f } ?: Float.NaN)
    }.toList()

/** Route files are named by walk id; only ids this app generates (digits and letters) are ever turned into a file name. */
fun isSafeWalkId(id: String): Boolean = id.length in 1..40 && id.all { it.isLetterOrDigit() || it == '_' }
