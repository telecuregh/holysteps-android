package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Gentle signals from the person's own patterns, all on the phone:
 *  - Cycle-aware: in the days before a period, what this person actually reached for before past periods.
 *  - New parents: when night wakings jump (up on several nights this week), a soft check-in a few days on.
 *  - Prayer walks: an automatically recorded walk can be marked as a prayer walk afterward.
 */
object CareSignals {
    private const val PREFS = "care_signals"
    /** "The days before a period" = the 4 days before it starts. */
    const val PRE_DAYS = 4

    // ---- cycle-aware (pure) ----

    /** True in the [PRE_DAYS] days before the next expected period. */
    fun isPremenstrual(cycleDay: Int, cycleLength: Int): Boolean {
        if (cycleDay <= 0 || cycleLength < 15) return false
        val until = cycleLength - cycleDay + 1
        return until in 1..PRE_DAYS
    }

    /**
     * What this person used in the days before their past periods: keys used before at least two different periods,
     * most cycles first. Calm and gentle things rise naturally because that's what people reach for then.
     */
    fun premenstrualKeys(uses: List<Habits.Use>, periodStarts: List<String>, zone: ZoneId = ZoneId.systemDefault(), limit: Int = 2): List<String> {
        val windows = periodStarts.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }
            .map { start -> start.minusDays(PRE_DAYS.toLong()) to start.minusDays(1) }
        if (windows.size < 2) return emptyList()
        val cyclesByKey = HashMap<String, MutableSet<Int>>()
        for (u in uses) {
            val d = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone).toLocalDate()
            windows.forEachIndexed { i, (from, to) -> if (!d.isBefore(from) && !d.isAfter(to)) cyclesByKey.getOrPut(u.key) { HashSet() } += i }
        }
        return cyclesByKey.filter { it.value.size >= 2 }.entries.sortedByDescending { it.value.size }.take(limit).map { it.key }
    }

    /** Gentle picks when there's no history yet. */
    val PREMENSTRUAL_DEFAULTS = listOf("route:breath_pace", "route:sleep")

    // ---- new parents (pure) ----

    /** Nights (counted by the evening they belong to) with movement between midnight and 5 am, in the last [days] nights. */
    fun nightWakings(episodes: List<ActivityEpisode>, now: Long, zone: ZoneId = ZoneId.systemDefault(), days: Int = 7): Int {
        val from = now - days * 86_400_000L
        return episodes.filter { it.startMs in from..now && it.kind.onFoot }
            .map { LocalDateTime.ofInstant(Instant.ofEpochMilli(it.startMs), zone) }
            .filter { it.hour < 5 }
            .map { it.toLocalDate() }.toSet().size
    }

    /**
     * Offer a soft check-in when someone already uses the new-parents check (they opted in), was up on 3+ of the
     * last 7 nights after a quieter fortnight before, last checked 5+ days ago, and hasn't put this off this week.
     */
    fun offerParentCheck(episodes: List<ActivityEpisode>, lastCheck: String?, dismissedOn: String?, now: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        if (lastCheck == null) return false
        val today = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone).toLocalDate()
        if (runCatching { LocalDate.parse(lastCheck) }.getOrNull()?.let { !it.isBefore(today.minusDays(5)) } != false) return false
        if (dismissedOn != null && runCatching { LocalDate.parse(dismissedOn) }.getOrNull()?.isAfter(today.minusDays(7)) == true) return false
        val recent = nightWakings(episodes, now, zone, 7)
        val before = nightWakings(episodes, now - 7 * 86_400_000L, zone, 14)
        return recent >= 3 && recent > before            // a jump: more wakeful nights this week than in the two weeks before
    }

    // ---- wiring ----
    private var ctx: Context? = null
    private val _parentDismissed = MutableStateFlow<String?>(null)
    val parentDismissed: StateFlow<String?> = _parentDismissed.asStateFlow()
    private val _prayerWalks = MutableStateFlow<Map<String, Boolean>>(emptyMap())
    /** Automatic walks the person answered "Was this a prayer walk?" for: id → yes/no. */
    val prayerWalks: StateFlow<Map<String, Boolean>> = _prayerWalks.asStateFlow()

    fun init(context: Context) {
        if (ctx != null) return
        ctx = context.applicationContext
        val p = prefs() ?: return
        _parentDismissed.value = p.getString("parent_dismissed", null)
        _prayerWalks.value = p.getString("prayer_walks", null).orEmpty().split(";").mapNotNull {
            val i = it.indexOf('='); if (i <= 0) null else it.substring(0, i) to (it.substring(i + 1) == "1")
        }.toMap()
    }

    private fun prefs() = ctx?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun dismissParentCheck() {
        val d = LocalDate.now().toString()
        _parentDismissed.value = d
        prefs()?.edit()?.putString("parent_dismissed", d)?.apply()
    }

    /** Forgets the answer for a walk (an answer tapped by mistake), so the question shows again. */
    fun clearPrayerWalk(walkId: String) {
        val m = _prayerWalks.value - walkId
        _prayerWalks.value = m
        prefs()?.edit()?.putString("prayer_walks", m.entries.joinToString(";") { "${it.key}=${if (it.value) 1 else 0}" })?.apply()
    }

    fun answerPrayerWalk(walkId: String, yes: Boolean) {
        val m = (_prayerWalks.value + (walkId to yes)).entries.toList().takeLast(200).associate { it.key to it.value }
        _prayerWalks.value = m
        prefs()?.edit()?.putString("prayer_walks", m.entries.joinToString(";") { "${it.key}=${if (it.value) 1 else 0}" })?.apply()
    }
}
