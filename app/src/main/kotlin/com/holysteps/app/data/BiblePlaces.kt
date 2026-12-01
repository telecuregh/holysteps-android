package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.zip.GZIPInputStream

/**
 * Offline Bible places database built from OpenBible.info geocoding data (CC BY 4.0).
 * Asset: assets/bible/places.json.gz
 * Format: {"v":1,"chapters":{"bookIdx.ch":[{"n":"name","la":lat,"lo":lon},...]},...}
 */
object BiblePlaces {
    data class Place(val name: String, val lat: Float, val lon: Float)

    const val ATTRIBUTION = "Places: OpenBible.info, CC BY"

    @Volatile private var cache: Map<String, List<Place>>? = null

    private fun load(ctx: Context): Map<String, List<Place>> {
        cache?.let { return it }
        return synchronized(this) {
            cache ?: run {
                val map = try {
                    ctx.assets.open("bible/places.json.gz").use { raw ->
                        GZIPInputStream(raw).use { gz ->
                            parseJson(BufferedReader(InputStreamReader(gz, Charsets.UTF_8)).readText())
                        }
                    }
                } catch (_: Exception) {
                    emptyMap()
                }
                cache = map
                map
            }
        }
    }

    private fun parseJson(text: String): Map<String, List<Place>> {
        val chapters = JSONObject(text).optJSONObject("chapters") ?: return emptyMap()
        val result = HashMap<String, List<Place>>(chapters.length())
        for (key in chapters.keys()) {
            val arr = chapters.optJSONArray(key) ?: continue
            val places = ArrayList<Place>(arr.length())
            for (i in 0 until arr.length()) {
                val p = arr.optJSONObject(i) ?: continue
                places += Place(
                    name = p.optString("n"),
                    lat  = p.optDouble("la").toFloat(),
                    lon  = p.optDouble("lo").toFloat(),
                )
            }
            result[key] = places
        }
        return result
    }

    /**
     * All places mentioned in the given chapter.
     * [bookIdx] is the 0-based index into [CANON_BOOKS] (e.g. 0=Genesis, 39=Matthew, 65=Revelation).
     */
    fun forChapter(ctx: Context, bookIdx: Int, ch: Int): List<Place> =
        if (bookIdx < 0) emptyList() else load(ctx)["$bookIdx.$ch"] ?: emptyList()
}
