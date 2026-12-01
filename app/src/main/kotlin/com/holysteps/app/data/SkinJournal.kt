package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Skin journal: a private photo a day (kept only on this phone, never uploaded) with the person's own notes, so
 * they can compare over time and see how their skin follows their cycle. It describes what they logged; it never
 * judges or diagnoses the skin.
 */
object SkinJournal {
    val TAGS = listOf("Clear", "Breakout", "Dry", "Oily", "Red or irritated", "Glowing", "Tired")
    const val MAX = 400

    data class Entry(val date: String, val file: String, val tags: Set<String>, val cycleDay: Int?)

    fun fileFor(date: String) = "skin_$date.jpg"

    fun serialize(list: List<Entry>): String = JSONArray().also { a ->
        list.takeLast(MAX).forEach { e ->
            a.put(JSONObject().put("d", e.date).put("f", e.file).put("t", JSONArray(e.tags.toList())).put("c", e.cycleDay ?: 0))
        }
    }.toString()

    fun parse(raw: String?): List<Entry> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val d = o.optString("d"); val f = o.optString("f")
            if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(d) || !Regex("""skin_[0-9-]{10}\.jpg""").matches(f)) return@mapNotNull null
            val t = o.optJSONArray("t")?.let { arr -> (0 until arr.length()).map { arr.optString(it) }.filter { it in TAGS }.toSet() } ?: emptySet()
            Entry(d, f, t, o.optInt("c").takeIf { it > 0 })
        }.sortedBy { it.date }.distinctBy { it.date }
    } catch (_: Exception) { emptyList() }

    /** Replaces the day's entry (one photo a day). */
    fun upsert(list: List<Entry>, e: Entry): List<Entry> = (list.filter { it.date != e.date } + e).sortedBy { it.date }.takeLast(MAX)

    enum class Stretch(val label: String) {
        PERIOD("during your period"), AFTER("in the week after your period"), MIDDLE("around the middle of your cycle"), BEFORE("in the week or so before your period")
    }

    fun stretchFor(cycleDay: Int, cycleLength: Int): Stretch {
        val len = cycleLength.coerceIn(21, 45)
        val ov = len - 14
        return when {
            cycleDay <= 5 -> Stretch.PERIOD
            cycleDay < ov - 1 -> Stretch.AFTER
            cycleDay <= ov + 2 -> Stretch.MIDDLE
            else -> Stretch.BEFORE
        }
    }

    data class Pattern(val tag: String, val stretch: Stretch, val times: Int, val of: Int)

    /** For each note logged at least three times with a cycle day, the part of the cycle where most (60%+) of them fell. */
    fun patterns(list: List<Entry>, cycleLength: Int): List<Pattern> =
        TAGS.mapNotNull { tag ->
            val days = list.filter { tag in it.tags && it.cycleDay != null }.map { stretchFor(it.cycleDay!!, cycleLength) }
            if (days.size < 3) return@mapNotNull null
            val (top, n) = days.groupingBy { it }.eachCount().maxByOrNull { it.value } ?: return@mapNotNull null
            if (n * 10 >= days.size * 6) Pattern(tag, top, n, days.size) else null
        }
}
