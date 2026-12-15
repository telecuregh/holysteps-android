package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * A backup file from the web app (HSB1 web; WEBAPP-LOCAL-ONLY.md R-W2) is merged into this phone, never replacing
 * anything: prayers and journal entries are added when their text isn't here yet, step days take the higher count,
 * and the name and step goal are filled in only when this phone has none. Pure (maps of the store's values), so the
 * shared vector is checked on a computer.
 */
object WebBackupMerge {
    data class Store(val name: String, val stepGoal: Int?, val prayers: String, val journal: String, val steps: String)
    data class Result(val store: Store, val prayersAdded: Int, val journalAdded: Int)

    fun isWeb(json: JSONObject): Boolean = json.optString("platform") == "web" && json.has("model")

    fun merge(cur: Store, web: JSONObject, now: Long): Result {
        val m = web.optJSONObject("model") ?: JSONObject()
        val prayers = runCatching { JSONArray(cur.prayers.ifBlank { "[]" }) }.getOrDefault(JSONArray())
        val have = (0 until prayers.length()).mapNotNull { prayers.optJSONObject(it)?.optString("t")?.trim()?.lowercase() }.toMutableSet()
        var pAdded = 0
        m.optJSONArray("prayers")?.let { a ->
            for (i in 0 until a.length()) {
                val p = a.optJSONObject(i) ?: continue
                val text = p.optString("text").trim().take(600)
                if (text.isBlank() || text.lowercase() in have) continue
                prayers.put(JSONObject().put("id", "web-" + p.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }).put("t", text)
                    .put("w", p.optString("forWhom")).put("c", p.optLong("created", now)).put("a", if (p.optBoolean("answered")) p.optLong("answeredAt", now) else 0L)
                    .put("n", p.optInt("timesPrayed")).put("ty", "").put("d", p.optInt("daysPrayed", 1)).put("ld", "").put("b", 0))
                have += text.lowercase(); pAdded++
            }
        }
        val journal = runCatching { JSONArray(cur.journal.ifBlank { "[]" }) }.getOrDefault(JSONArray())
        val jHave = (0 until journal.length()).mapNotNull { journal.optJSONObject(it)?.optString("text")?.trim()?.lowercase() }.toMutableSet()
        var jAdded = 0
        m.optJSONArray("journal")?.let { a ->
            for (i in 0 until a.length()) {
                val j = a.optJSONObject(i) ?: continue
                val text = j.optString("text").trim()
                if (text.isBlank() || text.lowercase() in jHave) continue
                val at = j.optLong("at", now)
                val day = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString()
                journal.put(JSONObject().put("id", "web-" + j.optString("id").ifBlank { java.util.UUID.randomUUID().toString() }).put("dk", day)
                    .put("text", text).put("ai", j.optString("reflection")).put("ts", at))
                jHave += text.lowercase(); jAdded++
            }
        }
        val steps = parseStepHistory(cur.steps).toMutableMap()
        m.optJSONObject("steps")?.let { o -> for (d in o.keys()) if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(d)) steps[d] = maxOf(steps[d] ?: 0, o.optInt(d).coerceIn(0, 200_000)) }
        val name = cur.name.ifBlank { m.optString("name").trim().take(60) }
        val goal = cur.stepGoal ?: m.optInt("stepGoal", 0).takeIf { it in 1000..30_000 }
        return Result(Store(name, goal, prayers.toString(), journal.toString(), serializeStepHistory(steps)), pAdded, jAdded)
    }
}
