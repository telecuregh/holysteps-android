package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Your own words from before the subpoena-free update, kept on this phone (owner decision, Dec 9): sermon comments and
 * reading-group notes are copied here before their plain-text copies on the server are deleted (by this phone, or by
 * the server's purge after the forced-update date). Included in the encrypted backup (Backup.SHARED_FILES).
 * Other members' older comments and notes are theirs: they are not copied here, and the screens say so.
 */
object LegacyArchive {
    const val PREFS = "legacy_archive"
    const val TITLE = "Saved on this phone"
    const val NOTE = "Your own comments and notes from before this update are kept here, on your phone. Older comments and notes written by other members may not move over."

    data class Entry(val path: String, val group: String, val kind: String, val title: String, val text: String, val at: Long)

    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** [path]: the old document's path (one entry each, so saving twice changes nothing). [group]: "col/id" of the old group. */
    fun save(ctx: Context, path: String, group: String, kind: String, title: String, text: String, at: Long) {
        if (text.isBlank() || p(ctx).contains(path)) return
        p(ctx).edit().putString(path, encode(Entry(path, group, kind, title.take(200), text.take(4000), at))).apply()
    }

    fun has(ctx: Context, path: String): Boolean = p(ctx).contains(path)

    fun forGroup(ctx: Context, group: String): List<Entry> =
        p(ctx).all.mapNotNull { (k, v) -> (v as? String)?.let { decode(k, it) } }.filter { it.group == group }.sortedBy { it.at }

    internal fun encode(e: Entry): String =
        JSONObject().put("g", e.group).put("k", e.kind).put("title", e.title).put("text", e.text).put("at", e.at).toString()

    internal fun decode(path: String, s: String): Entry? = runCatching {
        val j = JSONObject(s)
        Entry(path, j.getString("g"), j.optString("k"), j.optString("title"), j.getString("text"), j.optLong("at"))
    }.getOrNull()
}
