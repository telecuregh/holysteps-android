package com.holysteps.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The last [MAX] app error codes with their times, kept sealed on this phone for the support summary (owner, Dec 15).
 * Codes only, like "relay_403" or "sub_google_timeout": never a message, nothing typed, no names, no places. Nothing
 * here is ever sent by HolySteps; the person can put it in an email they write themselves.
 */
object ErrorLog {
    const val MAX = 20
    private const val PREFS = "hs_error_codes"
    private val CODE = Regex("^[a-z0-9_.:-]{1,48}$")
    @Volatile var appContext: Context? = null

    /** Pure (tested): a code is kept only if it is a short lowercase token (so no free text can slip in). */
    fun clean(code: String): String? = code.lowercase().replace(' ', '_').take(48).takeIf { CODE.matches(it) }

    /** Pure (tested): adds [code] at [at] and keeps the newest [MAX]. */
    fun push(list: List<Pair<String, Long>>, code: String, at: Long): List<Pair<String, Long>> =
        (list + (code to at)).takeLast(MAX)

    fun record(code: String, ctx: Context? = appContext) {
        val c = ctx ?: return
        val k = clean(code) ?: return
        runCatching {
            synchronized(this) {
                val p = c.applicationContext.sealedPrefs(PREFS)
                val next = push(read(c), k, System.currentTimeMillis())
                p.edit().putString("codes", JSONArray(next.map { JSONObject().put("c", it.first).put("t", it.second) }).toString()).apply()
            }
        }
    }

    fun read(ctx: Context): List<Pair<String, Long>> = runCatching {
        val a = JSONArray(ctx.applicationContext.sealedPrefs(PREFS).getString("codes", "[]"))
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o -> clean(o.optString("c"))?.let { it to o.optLong("t") } }
    }.getOrDefault(emptyList())
}
