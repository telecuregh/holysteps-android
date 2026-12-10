package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

// ═════════════════════════════════════════════════════════════════════════════
// Map privacy for shared walks. Pure Kotlin (unit-tested); the share picture and the owner's gray "hidden" parts both
// come from [WalkPrivacy.trim], so every renderer hides exactly the same thing.
//
// The recipe (see the Strava benchmark): hide a stretch measured ALONG THE ROUTE at the start and end of every walk
// (the person's base, 400 m by default, plus a random 100–300 m drawn once per walk and stored); hide every point in any
// private zone, where a zone is a circle whose center was moved by a random offset ONCE, when it was made; past a zone's
// edge, hide that walk's random extra too, so the visible ends don't sit on the circle (Hassan et al., USENIX 2018);
// cut only at points the route really has; and work every shared number out from the visible part alone, so the hidden
// distance never leaks (Dhondt et al., CCS 2022). Trimming is done when the picture is drawn, so changes to the settings
// or zones apply to old walks too. Nothing is re-randomized per share: the same walk always shares the same way.
// ═════════════════════════════════════════════════════════════════════════════

enum class ZoneKind(val label: String, val emoji: String) {
    HOME("Home", "🏠"), WORK("Work", "💼"), CHURCH("Community", "🏛️"), SCHOOL("School", "🏫"), FAMILY("Family", "👪"), OTHER("Other", "📍")
}

/** Who the person usually shares walk pictures with. The app never posts anything itself; this sets the reminders. */
enum class ShareAudience(val label: String, val detail: String) {
    ONLY_ME("Only me", "Pictures stay with you. The app asks before you send one anywhere."),
    PEOPLE("People I choose", "Family, friends or a group you walk with, in a message you send."),
    PUBLIC("Anyone", "A public post. Route only, with no street map, is the safest look.")
}

/**
 * A private zone: everything within [radiusM] of ([lat], [lon]) is hidden. ([lat], [lon]) is NOT the place the person
 * picked: it was moved a random 30–55% of the radius in a random direction when the zone was made, and only the moved
 * center is kept, so the zone file doesn't hold the exact address and the circle isn't centered on it.
 */
data class PrivateZone(val id: String, val kind: ZoneKind, val lat: Double, val lon: Double, val radiusM: Int)

/**
 * What is drawn once for each walk and kept with it, plus that walk's own start/end setting (null: use the default).
 * [v2]: drawn under the home-safe rules (Dec 2026): [startExtraM]/[endExtraM] (100–300) then stand for a jitter of
 * -100…+100 m around the person's secret trim, and for the 100–300 m kept past a zone's edge. Older (v1) secrets keep
 * their old meaning as a floor, so a walk shared before never shows more than it did then.
 */
data class WalkShareSecret(val startExtraM: Int, val endExtraM: Int, val startTrimM: Int? = null, val endTrimM: Int? = null, val v2: Boolean = false)

data class MapPrivacySettings(
    val trimM: Int = WalkPrivacy.DEFAULT_TRIM_M,
    val zones: List<PrivateZone> = emptyList(),
    val audience: ShareAudience = ShareAudience.PEOPLE,
    val hidePace: Boolean = true,
    val hideStartTime: Boolean = true,
    val hideMap: Boolean = false,
    /** The short explainer was shown and acknowledged (first share). */
    val explained: Boolean = false,
    /**
     * This person's secret trim (400–1,000 m, uniform), drawn once on this phone and kept in the encrypted file and the
     * encrypted backup. 0 = not drawn yet. Used instead of [trimM] unless the person picked their own ([customTrim]).
     */
    val secretTrimM: Int = 0,
    /** The person moved the "Hide the start and end" slider themselves: [trimM] is their choice. */
    val customTrim: Boolean = false,
    /** 32 random bytes (hex), drawn once: each walk's jitter is derived from it, so it never changes for that walk. */
    val seed: String = ""
)

/** The whole file: settings plus each walk's secret, by walk id. */
data class MapPrivacyState(val settings: MapPrivacySettings = MapPrivacySettings(), val walks: Map<String, WalkShareSecret> = emptyMap())

/** The route as others see it. [visible] has one entry per input point. */
class TrimmedWalk(
    val visible: BooleanArray,
    /** Runs of visible points that are joined by a line (each run is its own seg, so nothing is drawn across a gap). */
    val pieces: List<List<RoutePoint>>,
    /** Meters of line others see, and of the whole recorded line (gaps between segments don't count in either). */
    val visibleM: Double,
    val fullM: Double,
    /** How far along the route the visible part starts, and how far before the end it stops (0 when nothing shows). */
    val hiddenStartM: Double,
    val hiddenEndM: Double
) {
    val visiblePoints: Int get() = pieces.sumOf { it.size }
    /** Too little is left to show a map safely (a short stub right outside a zone points straight at it). */
    val tooShort: Boolean get() = visibleM < WalkPrivacy.MIN_VISIBLE_M || visiblePoints < WalkPrivacy.MIN_VISIBLE_POINTS
    /** The visible points, flattened (for bounds and drawing). */
    val points: List<RoutePoint> get() = pieces.flatten()
}

/**
 * The numbers printed on a share. [distanceTenths] is tenths of the person's unit, rounded DOWN, so the hidden part is
 * never in it; [coarse] numbers are the whole walk rounded down to half a unit, 500 steps and 5 minutes (used only when
 * no map is shown at all). [paceSecPerUnit] is null when pace is hidden or unknown. Elevation isn't recorded by the
 * walk recorder, so there is none to share.
 */
data class SharedWalkStats(
    val distanceTenths: Int,
    val minutes: Int,
    val steps: Int,
    val paceSecPerUnit: Int?,
    val coarse: Boolean,
    val unit: DistanceUnit,
    /** The time shown on the card (the visible part's share of the walk, or rounded down to 5 minutes when coarse). */
    val seconds: Int = minutes * 60
) {
    val distanceText: String get() = if (coarse && distanceTenths < 5) "Under 0.5" else "${distanceTenths / 10}.${distanceTenths % 10}"
    val paceText: String? get() = paceSecPerUnit?.let { String.format(java.util.Locale.US, "%d:%02d", it / 60, it % 60) }
}

object WalkPrivacy {
    const val DEFAULT_TRIM_M = 400
    const val MIN_TRIM_M = 200
    const val MAX_TRIM_M = 1600
    const val EXTRA_MIN_M = 100
    const val EXTRA_MAX_M = 300
    const val DEFAULT_ZONE_M = 800
    const val MIN_ZONE_M = 200
    const val MAX_ZONE_M = 1600
    const val OFFSET_MIN_FRAC = 0.30
    const val OFFSET_MAX_FRAC = 0.55
    const val MIN_VISIBLE_M = 300.0
    const val MIN_VISIBLE_POINTS = 10
    const val MAX_ZONES = 12
    private const val MAX_SECRETS = 600
    /** The per-person secret trim is drawn uniformly from this range, once (home-safe sharing, D1). */
    const val SECRET_TRIM_MIN_M = 400
    const val SECRET_TRIM_MAX_M = 1000
    /** A v2 secret's extra (100–300) minus this is the walk's jitter on its trim: -100…+100 m. */
    const val JITTER_CENTER_M = 200
    /**
     * A home zone's size: 1,000 m (2 km across). Walks leaving home in many directions leave a zone at points that
     * average out about halfway between home and the zone's (moved) center; at 800 m that put home within about 200 m
     * after 10 shares, at 1,000 m the best attack misses by over 250 m (WalkPrivacyTest).
     */
    const val HOME_ZONE_M = 1000
    fun defaultRadius(kind: ZoneKind): Int = if (kind == ZoneKind.HOME) HOME_ZONE_M else DEFAULT_ZONE_M
    /** Walks that start or end this close together suggest a home zone (on the phone only). */
    const val SUGGEST_RADIUS_M = 150.0
    const val SUGGEST_MIN_WALKS = 2

    // ── Randomness: drawn once, then stored ──────────────────────────────────

    /** A new walk's random extras (start and end drawn separately). */
    fun drawSecret(rng: java.util.Random): WalkShareSecret = WalkShareSecret(
        startExtraM = EXTRA_MIN_M + rng.nextInt(EXTRA_MAX_M - EXTRA_MIN_M + 1),
        endExtraM = EXTRA_MIN_M + rng.nextInt(EXTRA_MAX_M - EXTRA_MIN_M + 1)
    )

    /** The person's secret trim, uniform in 400–1,000 m. */
    fun drawSecretTrim(rng: java.util.Random): Int = SECRET_TRIM_MIN_M + rng.nextInt(SECRET_TRIM_MAX_M - SECRET_TRIM_MIN_M + 1)

    /** 32 random bytes as hex, for [walkSecret]. */
    fun drawSeed(rng: java.util.Random): String = ByteArray(32).also { rng.nextBytes(it) }.joinToString("") { "%02x".format(it) }

    /** Draws the secret trim and the seed if this file has none yet (once per person; both are then kept). */
    fun withUserSecrets(state: MapPrivacyState, rng: java.util.Random): MapPrivacyState {
        val s = state.settings
        if (s.secretTrimM in SECRET_TRIM_MIN_M..SECRET_TRIM_MAX_M && s.seed.length == 64) return state
        return state.copy(settings = s.copy(
            secretTrimM = s.secretTrimM.takeIf { it in SECRET_TRIM_MIN_M..SECRET_TRIM_MAX_M } ?: drawSecretTrim(rng),
            seed = s.seed.takeIf { it.length == 64 } ?: drawSeed(rng)
        ))
    }

    /** The trim at each end before a walk's jitter: the person's own choice, else their secret, else the old default. */
    fun effectiveTrim(s: MapPrivacySettings): Int =
        if (s.customTrim || s.secretTrimM !in SECRET_TRIM_MIN_M..SECRET_TRIM_MAX_M) s.trimM.coerceIn(MIN_TRIM_M, MAX_TRIM_M) else s.secretTrimM

    /**
     * A walk's v2 secret, derived from the person's [seed] and the walk id (HMAC-SHA256), so the same walk always gets
     * the same jitter, even after its stored copy was dropped. Without a seed, a fresh secure draw.
     */
    fun walkSecret(seed: String, walkId: String, rng: java.util.Random): WalkShareSecret {
        if (seed.length != 64) return drawSecret(rng).copy(v2 = true)
        val key = seed.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val mac = javax.crypto.Mac.getInstance("HmacSHA256").apply { init(javax.crypto.spec.SecretKeySpec(key, "HmacSHA256")) }
        val h = mac.doFinal("holysteps-walk-trim-v2|$walkId".toByteArray(Charsets.UTF_8))
        fun u16(i: Int) = ((h[i].toInt() and 0xFF) shl 8) or (h[i + 1].toInt() and 0xFF)
        val span = EXTRA_MAX_M - EXTRA_MIN_M + 1
        return WalkShareSecret(EXTRA_MIN_M + u16(0) % span, EXTRA_MIN_M + u16(2) % span, v2 = true)
    }

    /**
     * How far along the route each end is cut, before zones: the base (this walk's own setting, or [effectiveTrim])
     * plus the walk's jitter, never under [MIN_TRIM_M]. A v1 secret also never cuts less than it did before.
     */
    fun endCuts(settings: MapPrivacySettings, secret: WalkShareSecret): Pair<Double, Double> {
        val eff = effectiveTrim(settings)
        val sx = secret.startExtraM.coerceIn(EXTRA_MIN_M, EXTRA_MAX_M); val ex = secret.endExtraM.coerceIn(EXTRA_MIN_M, EXTRA_MAX_M)
        val bs = (secret.startTrimM ?: eff).coerceIn(MIN_TRIM_M, MAX_TRIM_M); val be = (secret.endTrimM ?: eff).coerceIn(MIN_TRIM_M, MAX_TRIM_M)
        val v2s = maxOf(MIN_TRIM_M, bs + sx - JITTER_CENTER_M); val v2e = maxOf(MIN_TRIM_M, be + ex - JITTER_CENTER_M)
        if (secret.v2) return v2s.toDouble() to v2e.toDouble()
        val (os, oe) = baseTrims(settings, secret)
        return maxOf(os + sx, v2s).toDouble() to maxOf(oe + ex, v2e).toDouble()
    }

    // ── Home zone suggestion (on the phone only) ─────────────────────────────

    /** A walk's first and last recorded points. */
    data class WalkEnds(val walkId: String, val startLat: Double, val startLon: Double, val endLat: Double, val endLon: Double)

    /** Where walks usually begin or end, and how many walks do: the prefill for a home zone. */
    data class HomeSuggestion(val lat: Double, val lon: Double, val walks: Int)

    /**
     * The densest place where walks start or end: the point with the most different walks starting or ending within
     * [SUGGEST_RADIUS_M], when at least [SUGGEST_MIN_WALKS] walks do, averaged over those points. Null otherwise, or
     * when a zone already covers it. Pure; worked out on the phone and never sent anywhere.
     */
    fun suggestHome(ends: List<WalkEnds>, zones: List<PrivateZone> = emptyList()): HomeSuggestion? {
        data class P(val walk: String, val lat: Double, val lon: Double)
        val pts = ends.flatMap { listOf(P(it.walkId, it.startLat, it.startLon), P(it.walkId, it.endLat, it.endLon)) }
            .filter { it.lat in -90.0..90.0 && it.lon in -180.0..180.0 && !(it.lat == 0.0 && it.lon == 0.0) }
        var best: List<P> = emptyList(); var bestWalks = 0
        for (c in pts) {
            val near = pts.filter { haversineM(c.lat, c.lon, it.lat, it.lon) <= SUGGEST_RADIUS_M }
            val walks = near.map { it.walk }.toSet().size
            if (walks > bestWalks || (walks == bestWalks && near.size > best.size)) { best = near; bestWalks = walks }
        }
        if (bestWalks < SUGGEST_MIN_WALKS) return null
        val lat = best.sumOf { it.lat } / best.size; val lon = best.sumOf { it.lon } / best.size
        if (zones.any { haversineM(lat, lon, it.lat, it.lon) <= it.radiusM }) return null
        return HomeSuggestion(lat, lon, bestWalks)
    }

    /** A route-showing share with no private zone at all needs an explicit "share anyway" (D1). */
    fun needsShareAnyway(settings: MapPrivacySettings, showsRoute: Boolean): Boolean = showsRoute && settings.zones.isEmpty()

    /** A zone around the picked place, its center moved once at random. The picked place itself is not kept. */
    fun newZone(id: String, kind: ZoneKind, pickedLat: Double, pickedLon: Double, radiusM: Int, rng: java.util.Random): PrivateZone {
        val r = radiusM.coerceIn(MIN_ZONE_M, MAX_ZONE_M)
        val dist = r * (OFFSET_MIN_FRAC + rng.nextDouble() * (OFFSET_MAX_FRAC - OFFSET_MIN_FRAC))
        val bearing = rng.nextDouble() * 2 * PI
        val (lat, lon) = moveM(pickedLat, pickedLon, dist * cos(bearing), dist * sin(bearing))
        return PrivateZone(id, kind, lat, lon, r)
    }

    /** The point [northM] north and [eastM] east of ([lat], [lon]) (flat-earth; fine within a few km). */
    fun moveM(lat: Double, lon: Double, northM: Double, eastM: Double): Pair<Double, Double> {
        val dLat = northM / M_PER_DEG
        val dLon = eastM / (M_PER_DEG * cos(Math.toRadians(lat)).coerceAtLeast(0.01))
        return (lat + dLat).coerceIn(-89.9, 89.9) to normLon(lon + dLon)
    }

    private const val M_PER_DEG = 111_320.0
    private fun normLon(l: Double) = if (l > 180) l - 360 else if (l < -180) l + 360 else l

    // ── Trimming ─────────────────────────────────────────────────────────────

    /** The start and end trims for this walk (its own setting if it has one, else the default), before the random extra. */
    fun baseTrims(settings: MapPrivacySettings, secret: WalkShareSecret): Pair<Int, Int> =
        (secret.startTrimM ?: settings.trimM).coerceIn(MIN_TRIM_M, MAX_TRIM_M) to (secret.endTrimM ?: settings.trimM).coerceIn(MIN_TRIM_M, MAX_TRIM_M)

    fun trim(route: List<RoutePoint>, settings: MapPrivacySettings, secret: WalkShareSecret): TrimmedWalk {
        val n = route.size
        val none = TrimmedWalk(BooleanArray(n), emptyList(), 0.0, fullLength(route), 0.0, 0.0)
        if (n < 2) return none
        val cum = DoubleArray(n)
        for (i in 1 until n) cum[i] = cum[i - 1] + haversineM(route[i - 1].lat, route[i - 1].lon, route[i].lat, route[i].lon)
        val total = cum[n - 1]
        val hit = zoneHits(route, settings.zones)
        val (firstCutS, firstCutE) = endCuts(settings, secret)
        // Kept past a zone's edge (100–300 m, this walk's own), so the visible ends don't trace the circle.
        val sx = secret.startExtraM.coerceIn(EXTRA_MIN_M, EXTRA_MAX_M).toDouble()
        val ex = secret.endExtraM.coerceIn(EXTRA_MIN_M, EXTRA_MAX_M).toDouble()

        // Start: the first point at least the cut along the route (see endCuts); if that is in a zone, the first point the
        // extra past where the route leaves it, and so on. Cuts land on points the route has (never mid-line).
        var cutS = firstCutS
        var s: Int
        while (true) {
            s = (0 until n).firstOrNull { cum[it] >= cutS } ?: return none
            if (!hit[s]) break
            val out = (s + 1 until n).firstOrNull { !hit[it] } ?: return none
            cutS = cum[out] + sx
        }
        var cutE = firstCutE
        var e: Int
        while (true) {
            e = (n - 1 downTo 0).firstOrNull { total - cum[it] >= cutE } ?: return none
            if (!hit[e]) break
            val out = (e - 1 downTo 0).firstOrNull { !hit[it] } ?: return none
            cutE = total - cum[out] + ex
        }
        if (s >= e) return none

        val vis = BooleanArray(n) { it in s..e && !hit[it] }
        // A zone passed in the middle: hide its points, and the extra on each side so the gap doesn't trace the circle.
        var i = s
        while (i <= e) {
            if (!hit[i]) { i++; continue }
            var j = i
            while (j + 1 <= e && hit[j + 1]) j++
            val from = cum[i] - sx; val to = cum[j] + ex
            for (k in s..e) if (cum[k] > from && cum[k] < to) vis[k] = false
            i = j + 1
        }
        // Pieces: visible points joined by visible lines in the same segment. A lone point is dropped.
        val pieces = ArrayList<List<RoutePoint>>()
        var cur = ArrayList<RoutePoint>()
        var piece = 0
        var visibleM = 0.0
        fun flush() { if (cur.size >= 2) { pieces += cur.map { it.copy(seg = piece) }; piece++ }; cur = ArrayList() }
        for (k in 0 until n) {
            if (!vis[k]) { flush(); continue }
            if (cur.isNotEmpty() && route[k - 1].seg != route[k].seg) flush()
            if (cur.isNotEmpty()) visibleM += cum[k] - cum[k - 1]
            cur.add(route[k])
        }
        flush()
        val keep = BooleanArray(n)
        // Points left out of every piece (lone points) are hidden too, so the owner's gray matches what others see.
        run {
            val inPiece = HashSet<Int>()
            var k = 0
            while (k < n) {
                if (!vis[k]) { k++; continue }
                var j = k
                while (j + 1 < n && vis[j + 1] && route[j + 1].seg == route[j].seg) j++
                if (j > k) for (q in k..j) inPiece += q
                k = j + 1
            }
            inPiece.forEach { keep[it] = true }
        }
        if (pieces.isEmpty()) return none
        return TrimmedWalk(keep, pieces, visibleM, fullLength(route), cum[s], total - cum[e])
    }

    /** Line length with no jump across a segment gap. */
    fun fullLength(route: List<RoutePoint>): Double {
        var d = 0.0
        for (i in 1 until route.size) if (route[i].seg == route[i - 1].seg) d += haversineM(route[i - 1].lat, route[i - 1].lon, route[i].lat, route[i].lon)
        return d
    }

    /** Points inside a zone, or at either end of a line that passes through one (a long straight line can skip a zone's points). */
    fun zoneHits(route: List<RoutePoint>, zones: List<PrivateZone>): BooleanArray {
        val hit = BooleanArray(route.size)
        if (zones.isEmpty()) return hit
        for ((k, p) in route.withIndex()) if (zones.any { haversineM(p.lat, p.lon, it.lat, it.lon) <= it.radiusM }) hit[k] = true
        for (k in 1 until route.size) {
            if (hit[k] && hit[k - 1]) continue
            val a = route[k - 1]; val b = route[k]
            if (zones.any { lineDistanceM(a, b, it.lat, it.lon) <= it.radiusM }) { hit[k] = true; hit[k - 1] = true }
        }
        return hit
    }

    /** Shortest distance from ([lat], [lon]) to the line a–b, in meters, in a flat projection around the point. */
    fun lineDistanceM(a: RoutePoint, b: RoutePoint, lat: Double, lon: Double): Double {
        val c = cos(Math.toRadians(lat))
        val ax = (a.lon - lon) * M_PER_DEG * c; val ay = (a.lat - lat) * M_PER_DEG
        val bx = (b.lon - lon) * M_PER_DEG * c; val by = (b.lat - lat) * M_PER_DEG
        val dx = bx - ax; val dy = by - ay
        val len2 = dx * dx + dy * dy
        val t = if (len2 <= 0.0) 0.0 else (-(ax * dx + ay * dy) / len2).coerceIn(0.0, 1.0)
        val px = ax + t * dx; val py = ay + t * dy
        return sqrt(px * px + py * py)
    }

    // ── Shared numbers ───────────────────────────────────────────────────────

    /**
     * Numbers for a share that shows the trimmed route: distance of the visible line (rounded down to 0.1), and time,
     * steps worked out as the visible share of the walk (steps are a distance proxy, so a full count beside a trimmed
     * map would give the hidden distance away). Pace from the visible part, unless hidden.
     */
    fun sharedStats(record: WalkRecord, t: TrimmedWalk, unit: DistanceUnit, hidePace: Boolean): SharedWalkStats {
        val ratio = if (t.fullM > 0) (t.visibleM / t.fullM).coerceIn(0.0, 1.0) else 0.0
        val visKm = t.visibleM / 1000.0
        val tenths = floor(unit.fromKm(visKm) * 10 + 1e-9).toInt().coerceAtLeast(0)
        val sec = record.activeSec * ratio
        val minutes = floor(sec / 60).toInt()
        val steps = (floor(record.steps * ratio / 10).toInt() * 10).coerceAtLeast(0)
        val units = unit.fromKm(visKm)
        val pace = if (hidePace || units < 0.05 || sec < 60) null else (sec / units).toInt().takeIf { it in 120..3600 }
        return SharedWalkStats(tenths, minutes, steps, pace, coarse = false, unit = unit, seconds = floor(sec).toInt())
    }

    /** Numbers for a card with no map at all: the whole walk, rounded down coarsely (half a unit, 500 steps, 5 minutes), no pace. */
    fun coarseStats(record: WalkRecord, unit: DistanceUnit): SharedWalkStats {
        val half = floor(unit.fromKm(record.distanceKm) * 2 + 1e-9).toInt()
        return SharedWalkStats(half * 5, (record.activeSec / 300) * 5, (record.steps / 500) * 500, null, coarse = true, unit = unit)
    }

    // ── Storage format (the file itself is encrypted on the phone) ───────────

    fun serialize(s: MapPrivacyState): String = JSONObject().apply {
        put("v", 1)
        val st = s.settings
        put("trim", st.trimM); put("aud", st.audience.name); put("hp", st.hidePace); put("ht", st.hideStartTime)
        put("hm", st.hideMap); put("ex", st.explained)
        put("ct", st.customTrim)
        if (st.secretTrimM > 0) put("st", st.secretTrimM)
        if (st.seed.isNotEmpty()) put("sd", st.seed)
        put("zones", JSONArray().also { a ->
            st.zones.forEach { z -> a.put(JSONObject().put("id", z.id).put("k", z.kind.name).put("lat", z.lat).put("lon", z.lon).put("r", z.radiusM)) }
        })
        put("walks", JSONObject().also { w ->
            s.walks.entries.toList().takeLast(MAX_SECRETS).forEach { (id, x) ->
                w.put(id, JSONObject().put("s", x.startExtraM).put("e", x.endExtraM).apply {
                    x.startTrimM?.let { put("os", it) }; x.endTrimM?.let { put("oe", it) }
                    if (x.v2) put("j", 1)
                })
            }
        })
    }.toString()

    fun parse(raw: String?): MapPrivacyState {
        if (raw.isNullOrBlank()) return MapPrivacyState()
        return try {
            val o = JSONObject(raw)
            val zones = o.optJSONArray("zones")?.let { a ->
                (0 until a.length()).mapNotNull { i ->
                    val z = a.optJSONObject(i) ?: return@mapNotNull null
                    val lat = z.optDouble("lat", Double.NaN); val lon = z.optDouble("lon", Double.NaN)
                    if (lat.isNaN() || lon.isNaN() || lat !in -90.0..90.0 || lon !in -180.0..180.0) return@mapNotNull null
                    PrivateZone(z.optString("id").ifBlank { "z$i" }, ZoneKind.entries.firstOrNull { it.name == z.optString("k") } ?: ZoneKind.OTHER,
                        lat, lon, z.optInt("r", DEFAULT_ZONE_M).coerceIn(MIN_ZONE_M, MAX_ZONE_M))
                }
            }.orEmpty().take(MAX_ZONES)
            val trim = o.optInt("trim", DEFAULT_TRIM_M).coerceIn(MIN_TRIM_M, MAX_TRIM_M)
            val settings = MapPrivacySettings(
                trimM = trim, zones = zones,
                audience = ShareAudience.entries.firstOrNull { it.name == o.optString("aud") } ?: ShareAudience.PEOPLE,
                hidePace = o.optBoolean("hp", true), hideStartTime = o.optBoolean("ht", true),
                hideMap = o.optBoolean("hm", false), explained = o.optBoolean("ex", false),
                // Files from before the secret trim: a trim other than the old default was the person's own choice.
                customTrim = if (o.has("ct")) o.optBoolean("ct", false) else trim != DEFAULT_TRIM_M,
                secretTrimM = o.optInt("st", 0).takeIf { it in SECRET_TRIM_MIN_M..SECRET_TRIM_MAX_M } ?: 0,
                seed = o.optString("sd", "").takeIf { Regex("^[0-9a-f]{64}$").matches(it) } ?: ""
            )
            val walks = LinkedHashMap<String, WalkShareSecret>()
            o.optJSONObject("walks")?.let { w ->
                for (id in w.keys()) {
                    val x = w.optJSONObject(id) ?: continue
                    if (!isSafeWalkId(id)) continue
                    walks[id] = WalkShareSecret(
                        x.optInt("s", EXTRA_MAX_M).coerceIn(EXTRA_MIN_M, EXTRA_MAX_M), x.optInt("e", EXTRA_MAX_M).coerceIn(EXTRA_MIN_M, EXTRA_MAX_M),
                        if (x.has("os")) x.optInt("os").coerceIn(MIN_TRIM_M, MAX_TRIM_M) else null,
                        if (x.has("oe")) x.optInt("oe").coerceIn(MIN_TRIM_M, MAX_TRIM_M) else null,
                        v2 = x.optInt("j", 0) == 1
                    )
                }
            }
            MapPrivacyState(settings, walks)
        } catch (_: Exception) { MapPrivacyState() }
    }

    /**
     * This walk's secret, adding one if it has none yet (a v2 secret from the person's seed; see [walkSecret]). Returns
     * the (possibly new) state and the secret.
     */
    fun secretFor(state: MapPrivacyState, walkId: String, rng: java.util.Random): Pair<MapPrivacyState, WalkShareSecret> {
        state.walks[walkId]?.let { return state to it }
        val s = walkSecret(state.settings.seed, walkId, rng)
        return state.copy(walks = state.walks + (walkId to s)) to s
    }
}
