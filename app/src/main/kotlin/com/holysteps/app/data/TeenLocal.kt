package com.holysteps.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A teen's own things, kept **only on this phone** (teen-13plus.md §4A "My Cycle", §5.2): period days and symptoms,
 * the gentle streak, youth-group codes, pack progress and Phone Fast. Never synced, never in HolySteps backup (Backup
 * refuses in Teen Mode), and excluded from Android cloud backup and device transfer (data_extraction_rules.xml).
 * Nothing about conception, no sex log and no pregnancy tools ever exist here.
 */
object TeenLocal {
    private const val PREFS = "teen_local"
    private fun p(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── My Cycle ─────────────────────────────────────────────────────────────

    /** Symptoms a teen can log (no sex, no mucus, no temperature). */
    val SYMPTOMS = listOf("cramps", "mood", "energy", "sleep", "skin", "headache", "bloating", "tender")

    fun periodStarts(ctx: Context): List<LocalDate> = p(ctx).getString("starts", "")!!.split(',').mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()

    fun logPeriodStart(ctx: Context, day: LocalDate) {
        val list = (periodStarts(ctx) + day).distinct().sorted().takeLast(60)
        p(ctx).edit().putString("starts", list.joinToString(",")).putBoolean("notYet", false).apply()
    }

    fun removePeriodStart(ctx: Context, day: LocalDate) {
        p(ctx).edit().putString("starts", periodStarts(ctx).filter { it != day }.joinToString(",")).apply()
    }

    /** "I haven't had my first period yet": the first-period guide and a "Log my first period" button. */
    fun notYet(ctx: Context): Boolean = p(ctx).getBoolean("notYet", false)
    fun setNotYet(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("notYet", on).apply()

    /** "Hormonal medicine (pill, patch, ring, shot, IUD, implant)": a neutral switch so the range stays honest. */
    fun hormonal(ctx: Context): Boolean = p(ctx).getBoolean("hormonal", false)
    fun setHormonal(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("hormonal", on).apply()

    fun symptoms(ctx: Context, day: LocalDate): Set<String> = p(ctx).getString("sym_$day", "")!!.split(',').filter { it in SYMPTOMS }.toSet()
    fun setSymptoms(ctx: Context, day: LocalDate, s: Set<String>) = p(ctx).edit().putString("sym_$day", s.filter { it in SYMPTOMS }.joinToString(",")).apply()

    /** Deletes every cycle entry on this phone. */
    fun eraseCycle(ctx: Context) {
        val e = p(ctx).edit()
        p(ctx).all.keys.filter { it == "starts" || it.startsWith("sym_") || it == "notYet" || it == "hormonal" }.forEach { e.remove(it) }
        e.apply()
    }

    /** What My Cycle shows: no prediction until two periods are logged, then an honest range (teen cycles vary a lot). */
    data class CycleView(val logged: Int, val gaps: List<Int>, val nextFrom: LocalDate?, val nextTo: LocalDate?, val redFlags: List<String>)

    /** Pure: the range and the "talk to a parent or doctor" flags (ACOG CO 651) from [starts]. */
    fun cycleView(starts: List<LocalDate>, today: LocalDate, hormonal: Boolean = false): CycleView {
        val s = starts.distinct().sorted()
        val gaps = s.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }.filter { it in 10..200 }
        var from: LocalDate? = null; var to: LocalDate? = null
        if (s.size >= 2 && gaps.isNotEmpty() && !hormonal) {
            val recent = gaps.takeLast(6)
            // Never narrower than a week, never outside the usual 21–45 days of the first years.
            val lo = (recent.min()).coerceIn(21, 45)
            val hi = maxOf(recent.max().coerceAtMost(45), lo + 6)
            from = s.last().plusDays(lo.toLong()); to = s.last().plusDays(hi.toLong())
        }
        val flags = buildList {
            if (gaps.any { it < 21 }) add("short")
            if (gaps.any { it > 90 }) add("long")
            if (s.isNotEmpty() && ChronoUnit.DAYS.between(s.last(), today) > 90 && !hormonal) add("late90")
        }
        return CycleView(s.size, gaps, from, to, flags)
    }

    // ── Gentle streak ("Done for today") ─────────────────────────────────────

    /** A missed day is covered by a grace day, automatically and for free; two missed in a row quietly start a new count (as on iOS). */
    const val GRACE_DAYS = 1

    fun showedUpDays(ctx: Context): List<LocalDate> = p(ctx).getString("showed", "")!!.split(',').mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()

    /** Today counts: any devotional, walk, prayer or Bible chapter. */
    fun showedUp(ctx: Context, day: LocalDate = LocalDate.now()) {
        val list = (showedUpDays(ctx) + day).distinct().sorted().takeLast(400)
        p(ctx).edit().putString("showed", list.joinToString(",")).apply()
    }

    /** The monthly count is hidden by default (contract 9a(5)); Teen settings or Home's "Show my monthly count" shows it. */
    fun streakHidden(ctx: Context): Boolean = p(ctx).getBoolean("monthHidden", true)
    fun setStreakHidden(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("monthHidden", on).apply()

    /** Pure: how many different days this month the teen showed up (no runs, no resets). Tested. */
    fun daysThisMonth(days: List<LocalDate>, today: LocalDate): Int =
        days.filter { it.year == today.year && it.month == today.month && !it.isAfter(today) }.distinct().size

    /**
     * Pure: the days showed up in the current run, where a gap of up to [GRACE_DAYS] missed days is covered. A longer gap
     * quietly starts a new count: there is no "you lost it" screen, no repair to buy and no number shown to anyone else.
     */
    fun gentleStreak(days: List<LocalDate>, today: LocalDate): Int {
        val s = days.distinct().sorted().filter { !it.isAfter(today) }
        if (s.isEmpty()) return 0
        if (ChronoUnit.DAYS.between(s.last(), today) > GRACE_DAYS + 1) return 0
        var n = 1
        for (i in s.lastIndex downTo 1) {
            if (ChronoUnit.DAYS.between(s[i - 1], s[i]) <= GRACE_DAYS + 1) n++ else break
        }
        return n
    }

    /** Milestones that get a shareable card (7, 30, 100 days). */
    val MILESTONES = listOf(7, 30, 100, 365)

    // ── Pack progress ────────────────────────────────────────────────────────

    fun done(ctx: Context, pack: String): Set<String> = p(ctx).getStringSet("done_$pack", emptySet())!!.toSet()
    fun markDone(ctx: Context, pack: String, id: String) {
        p(ctx).edit().putStringSet("done_$pack", done(ctx, pack) + id).apply()
        showedUp(ctx)
    }

    // ── Youth-group codes (content only; nothing flows back but one anonymous count) ──

    data class YouthCode(val code: String, val planId: String, val title: String, val startDay: String, val endDay: String,
                         val label: String, val welcome: String)

    fun youthCodes(ctx: Context): List<YouthCode> = runCatching {
        val a = JSONArray(p(ctx).getString("youth", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map {
            YouthCode(it.optString("code"), it.optString("planId"), it.optString("title"), it.optString("startDay"), it.optString("endDay"),
                it.optString("label"), it.optString("welcome"))
        }
    }.getOrDefault(emptyList())

    fun saveYouthCode(ctx: Context, y: YouthCode) {
        val list = youthCodes(ctx).filter { it.code != y.code } + y
        val a = JSONArray(); list.takeLast(10).forEach { a.put(JSONObject().put("code", it.code).put("planId", it.planId).put("title", it.title)
            .put("startDay", it.startDay).put("endDay", it.endDay).put("label", it.label).put("welcome", it.welcome)) }
        p(ctx).edit().putString("youth", a.toString()).apply()
    }

    fun removeYouthCode(ctx: Context, code: String) {
        val list = youthCodes(ctx).filter { it.code != code }
        val a = JSONArray(); list.forEach { a.put(JSONObject().put("code", it.code).put("planId", it.planId).put("title", it.title)
            .put("startDay", it.startDay).put("endDay", it.endDay).put("label", it.label).put("welcome", it.welcome)) }
        p(ctx).edit().putString("youth", a.toString()).apply()
    }

    /** The redeem's `first` flag: true only the first time this phone redeems [code], ever. */
    fun firstRedeem(ctx: Context, code: String): Boolean {
        val seen = p(ctx).getStringSet("youthSeen", emptySet())!!
        if (code in seen) return false
        p(ctx).edit().putStringSet("youthSeen", seen + code).apply()
        return true
    }

    /** Pure: a youth code as typed ("yg-ab12 cd34" → "YG-AB12-CD34"), or null when it can't be one. */
    fun normalizeYouthCode(raw: String): String? {
        val t = raw.uppercase().replace(Regex("[^A-Z0-9]"), "")
        val body = t.removePrefix("YG")
        if (body.length != 8) return null
        return "YG-${body.substring(0, 4)}-${body.substring(4)}"
    }

    // ── Phone Fast ───────────────────────────────────────────────────────────

    fun phoneFastStart(ctx: Context): LocalDate? = p(ctx).getString("pfStart", null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    fun startPhoneFast(ctx: Context) = p(ctx).edit().putString("pfStart", LocalDate.now().toString()).apply()
    fun stopPhoneFast(ctx: Context) = p(ctx).edit().remove("pfStart").apply()
}
