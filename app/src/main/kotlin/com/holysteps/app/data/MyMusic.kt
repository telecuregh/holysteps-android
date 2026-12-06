package com.holysteps.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** One of the person's own audio files. Only where it lives and a name are kept, on this phone; the file is never copied or uploaded. */
data class MyTrack(val uri: String, val title: String)

const val MAX_MY_TRACKS = 300

/** "01_Great_Is_Thy_Faithfulness.mp3" → "01 Great Is Thy Faithfulness". */
fun trackTitleFromName(fileName: String?): String {
    val base = fileName.orEmpty().trim().substringBeforeLast('.', fileName.orEmpty().trim()).replace('_', ' ').replace(Regex("\\s+"), " ").trim()
    return base.ifBlank { "Untitled track" }.take(120)
}

fun myTracksToJson(tracks: List<MyTrack>): String =
    JSONArray().apply { tracks.forEach { put(JSONObject().put("u", it.uri).put("t", it.title)) } }.toString()

fun parseMyTracks(json: String?): List<MyTrack> {
    if (json.isNullOrBlank()) return emptyList()
    return try {
        val arr = JSONArray(json)
        val out = LinkedHashMap<String, MyTrack>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val uri = o.optString("u").takeIf { it.startsWith("content://") } ?: continue
            if (out.size >= MAX_MY_TRACKS) break
            out.putIfAbsent(uri, MyTrack(uri, o.optString("t").ifBlank { "Untitled track" }))
        }
        out.values.toList()
    } catch (_: Exception) { emptyList() }
}

/** Adds [added] after [existing], skipping ones already there and keeping to the limit. */
fun mergeMyTracks(existing: List<MyTrack>, added: List<MyTrack>): List<MyTrack> {
    val out = LinkedHashMap<String, MyTrack>()
    (existing + added).forEach { if (out.size < MAX_MY_TRACKS) out.putIfAbsent(it.uri, it) }
    return out.values.toList()
}

/** The person's own music list, kept in this app's private storage (not backed up, never uploaded). */
object MyMusicStore {
    private const val PREFS = "my_music"
    private const val KEY = "tracks"

    fun load(ctx: Context): List<MyTrack> = parseMyTracks(ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null))

    fun save(ctx: Context, tracks: List<MyTrack>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, myTracksToJson(tracks)).apply()
    }
}
