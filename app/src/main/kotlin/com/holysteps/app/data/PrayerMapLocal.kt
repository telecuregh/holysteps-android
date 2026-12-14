package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * The church prayer map, kept on this phone only (privacy promise, S5): the squares of the map YOUR prayer walks
 * crossed, around each church's center. Nothing is uploaded: earlier versions added every prayer walk's squares to the
 * church's shared map in Firestore, which let members see near-live walking areas; that stopped. A shared map comes back
 * only with a design that keeps walkers private (delayed, aggregated, several walkers per square).
 *
 * Stored sealed with this phone's key (LocalCrypto). A map belongs to one center: if a leader moves it, it starts again.
 */
object PrayerMapLocal {
    private const val PREFS = "church_prayer_map"
    private const val MAX_CHURCHES = 12

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Adds one prayer walk's squares (already trimmed at both ends, PrayerMap.squaresOf) to [churchId]'s map here. */
    @Synchronized fun add(ctx: Context, churchId: String, center: ChurchCenter, squares: Collection<String>, day: String): Int {
        if (squares.isEmpty() || !center.valid() || churchId.isBlank()) return 0
        val p = prefs(ctx)
        val before = LocalCrypto.openString(p.getString(churchId, null))
        p.edit().putString(churchId, LocalCrypto.sealString(merge(before, center, squares, day))).apply()
        // Keep it small: the oldest maps go first past a dozen churches.
        val keys = p.all.keys.toList()
        if (keys.size > MAX_CHURCHES) p.edit().apply { keys.take(keys.size - MAX_CHURCHES).forEach { remove(it) } }.apply()
        return squares.size
    }

    /** This phone's own squares for [churchId] around [center] (empty if none, or if the center moved). */
    fun squares(ctx: Context, churchId: String, center: ChurchCenter): List<Pair<String, PrayerSquareDoc>> =
        read(LocalCrypto.openString(prefs(ctx).getString(churchId, null)), center)

    fun clear(ctx: Context) { prefs(ctx).edit().clear().apply() }

    // ── Pure (PrayerMapLocalTest) ─────────────────────────────────────────────

    /** [before] (null: none) plus one walk over [squares] on [day]. A different center starts a new map. */
    fun merge(before: String?, center: ChurchCenter, squares: Collection<String>, day: String): String {
        val o = runCatching { JSONObject(before ?: "{}") }.getOrElse { JSONObject() }
        val same = o.has("lat") && PrayerMap.sameSpot(ChurchCenter(o.optDouble("lat"), o.optDouble("lon")), center)
        val sq = if (same) o.optJSONObject("sq") ?: JSONObject() else JSONObject()
        for (id in squares) {
            if (PrayerMap.parse(id) == null) continue
            val cur = sq.optJSONObject(id)
            sq.put(id, JSONObject().put("w", (cur?.optLong("w") ?: 0L) + 1).put("d", day))
        }
        return JSONObject().put("lat", center.lat).put("lon", center.lon).put("sq", sq).toString()
    }

    fun read(raw: String?, center: ChurchCenter): List<Pair<String, PrayerSquareDoc>> {
        val o = runCatching { JSONObject(raw ?: return emptyList()) }.getOrNull() ?: return emptyList()
        if (!PrayerMap.sameSpot(ChurchCenter(o.optDouble("lat"), o.optDouble("lon")), center)) return emptyList()
        val sq = o.optJSONObject("sq") ?: return emptyList()
        return sq.keys().asSequence().mapNotNull { id ->
            val x = sq.optJSONObject(id) ?: return@mapNotNull null
            if (PrayerMap.parse(id) == null) null else id to PrayerSquareDoc(x.optLong("w").coerceAtLeast(1), x.optString("d"))
        }.toList()
    }
}
