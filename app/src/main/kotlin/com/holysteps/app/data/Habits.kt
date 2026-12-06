package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Learns what someone likes to do at each time of day (a sleep story at night, a devotional in the morning)
 * and brings those things forward on Home at that time, so the app adapts to their routine.
 *
 * Kept on the phone only: a short list of "when + what" opens, nothing else, never sent anywhere.
 * Private areas (Freedom, Safety) are never learned. It can be turned off and cleared in Profile.
 */
object Habits {
    data class Use(val atMs: Long, val key: String)

    /** One suggestion for Home: what to show, where it opens, and how often it was used at this time. */
    data class Pick(val key: String, val title: String, val subtitle: String, val route: String, val days: Int, val emoji: String = "✨")

    enum class Window(val label: String, val greeting: String) {
        MORNING("morning", "Your morning"),
        AFTERNOON("afternoon", "Your afternoon"),
        EVENING("evening", "Your evening"),
        NIGHT("night", "Before sleep");
    }

    private const val PREFS = "holysteps_habits"
    private const val K_LOG = "log"
    private const val K_ON = "enabled"
    private const val K_NUDGE = "nudges"
    private const val K_LAST_NUDGE_DAY = "last_nudge_day"
    private const val K_PLANNED = "planned"
    /** A reminder is only offered once something is a strong habit: this many different days at that time. */
    const val NUDGE_MIN_DAYS = 5
    /** The reminder comes this long before the usual time. */
    private const val NUDGE_LEAD_MIN = 10
    private const val KEEP_DAYS = 60L
    private const val MAX_ENTRIES = 2000
    /** Opening the same thing again within this time counts once. */
    private const val SAME_SESSION_MS = 20 * 60_000L
    /** A thing must have been used on this many different days at this time before it is suggested. */
    const val MIN_DAYS = 3

    private var ctx: Context? = null
    private val _uses = MutableStateFlow<List<Use>>(emptyList())
    val uses: StateFlow<List<Use>> = _uses.asStateFlow()
    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _nudges = MutableStateFlow(true)
    /** Whether to send one gentle reminder a day at the usual time of a strong habit. */
    val nudges: StateFlow<Boolean> = _nudges.asStateFlow()

    fun init(context: Context) {
        if (ctx != null) return
        ctx = context.applicationContext
        val p = prefs() ?: return
        _enabled.value = p.getBoolean(K_ON, true)
        _nudges.value = p.getBoolean(K_NUDGE, true)
        if (_uses.value.isEmpty()) _uses.value = parse(LocalCrypto.openString(p.getString(K_LOG, null)))
        HabitNudge.createChannel(context)
        scheduleNudge()
    }

    fun setNudges(on: Boolean) {
        _nudges.value = on
        prefs()?.edit()?.putBoolean(K_NUDGE, on)?.apply()
        scheduleNudge()
    }

    /** Plans the next reminder (or cancels it). Cheap: only touches WorkManager when the plan changes. */
    fun scheduleNudge(now: Long = System.currentTimeMillis(), force: Boolean = false) {
        val c = ctx ?: return
        val p = prefs() ?: return
        val next = if (_enabled.value && _nudges.value)
            nextNudge(_uses.value, now, lastNudgeDay = p.getString(K_LAST_NUDGE_DAY, null)) else null
        val plan = next?.let { "${it.key}@${it.atMs}" } ?: ""
        // force: re-arm even when the plan is unchanged (after a reboot, force-stop or restore cleared the alarm).
        if (!force && p.getString(K_PLANNED, "") == plan) return
        p.edit().putString(K_PLANNED, plan).apply()
        HabitNudge.schedule(c, next, now)
    }

    /** Called by the reminder when it fires: true if it should be shown now. */
    internal fun shouldNudge(key: String, now: Long = System.currentTimeMillis()): Boolean {
        if (!_enabled.value || !_nudges.value) return false
        // Already done (or opened) in the last few hours: no need to remind.
        return _uses.value.none { it.key == key && now - it.atMs in 0 until 3 * 3_600_000L }
    }

    internal fun nudgeSent(now: Long = System.currentTimeMillis()) {
        prefs()?.edit()?.putString(K_LAST_NUDGE_DAY, LocalDateTime.ofInstant(Instant.ofEpochMilli(now), ZoneId.systemDefault()).toLocalDate().toString())
            ?.putString(K_PLANNED, "")?.apply()
        scheduleNudge(now + 60_000)
    }

    private fun prefs() = ctx?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun setEnabled(on: Boolean) {
        _enabled.value = on
        prefs()?.edit()?.putBoolean(K_ON, on)?.apply()
        if (!on) clear() else scheduleNudge()
    }

    /** For previews and tests only: show a given history without touching storage. */
    @androidx.annotation.VisibleForTesting
    fun seedForPreview(list: List<Use>) { _uses.value = list }

    fun clear() {
        _uses.value = emptyList()
        prefs()?.edit()?.remove(K_LOG)?.apply()
        scheduleNudge()
    }

    /** Notes that a screen was opened ([route] as registered in navigation, with its arguments filled in). */
    fun noteRoute(route: String?) {
        val key = keyForRoute(route) ?: return
        note(key)
    }

    /** Notes that a session (prayer, sleep story, breathing) was started. */
    fun notePlay(journeyId: String) {
        if (journeyId.isBlank()) return
        note("play:$journeyId")
    }

    private fun note(key: String, now: Long = System.currentTimeMillis()) {
        if (!_enabled.value || ctx == null) return
        val updated = record(_uses.value, Use(now, key), now)
        if (updated === _uses.value) return
        _uses.value = updated
        prefs()?.edit()?.putString(K_LOG, LocalCrypto.sealString(serialize(updated)))?.apply()
        scheduleNudge(now)
    }

    // ---- pure logic (unit tested) ----

    /** Adds [use] unless the same thing was noted moments ago; drops old entries. */
    fun record(list: List<Use>, use: Use, now: Long): List<Use> {
        if (list.any { it.key == use.key && now - it.atMs in 0 until SAME_SESSION_MS }) return list
        val cutoff = now - KEEP_DAYS * 86_400_000L
        return (list.filter { it.atMs >= cutoff } + use).takeLast(MAX_ENTRIES)
    }

    fun windowOf(hour: Int): Window = when (hour) {
        in 5..10 -> Window.MORNING
        in 11..16 -> Window.AFTERNOON
        in 17..20 -> Window.EVENING
        else -> Window.NIGHT
    }

    /**
     * What this person usually does at this time of day: things used on at least [MIN_DAYS] different days in
     * this window over the last 30 days, favouring recent days. Things already done today in this window are
     * left out, so the card always points to what's next.
     */
    fun picksFor(list: List<Use>, now: Long, zone: ZoneId = ZoneId.systemDefault(), limit: Int = 3): List<Pair<String, Int>> {
        val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
        val window = windowOf(nowDt.hour)
        val today = nowDt.toLocalDate()
        val from = now - 30 * 86_400_000L
        data class Acc(val days: MutableSet<java.time.LocalDate> = mutableSetOf(), var score: Double = 0.0)
        val acc = HashMap<String, Acc>()
        val doneToday = HashSet<String>()
        for (u in list) {
            if (u.atMs < from || u.atMs > now) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            if (windowOf(dt.hour) != window) continue
            // The night window runs past midnight: 1 am belongs with the evening before.
            val day = if (window == Window.NIGHT && dt.hour < 5) dt.toLocalDate().minusDays(1) else dt.toLocalDate()
            val thisSitting = if (window == Window.NIGHT && nowDt.hour < 5) today.minusDays(1) else today
            if (day == thisSitting) { doneToday += u.key; continue }
            val a = acc.getOrPut(u.key) { Acc() }
            if (a.days.add(day)) {
                val ageDays = (now - u.atMs) / 86_400_000.0
                a.score += 1.0 / (1.0 + ageDays / 10.0)
            }
        }
        return acc.entries
            .filter { it.value.days.size >= MIN_DAYS && it.key !in doneToday }
            .sortedByDescending { it.value.score }
            .take(limit)
            .map { it.key to it.value.days.size }
    }

    data class Nudge(val key: String, val atMs: Long, val days: Int)

    /** The usual daytime minute (11 am to 9 pm) [key] is first used, the median over 30 days; null under [MIN_DAYS] days. */
    fun usualDayMinute(list: List<Use>, key: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
        val firsts = HashMap<java.time.LocalDate, Int>()
        for (u in list) {
            if (u.key != key || u.atMs < now - 30 * 86_400_000L || u.atMs > now) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            if (dt.hour < 11 || dt.hour >= 21) continue
            val m = dt.hour * 60 + dt.minute
            firsts[dt.toLocalDate()] = minOf(firsts[dt.toLocalDate()] ?: Int.MAX_VALUE, m)
        }
        if (firsts.size < MIN_DAYS) return null
        val s = firsts.values.sorted(); return s[s.size / 2]
    }

    /**
     * When this person usually starts their night in the app (first use after 9 pm, any feature), as minutes after
     * the evening's midnight (1 am = 1500); null under [MIN_DAYS] nights. A rough bedtime for evening reminders.
     */
    fun firstNightMinute(list: List<Use>, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
        val firsts = HashMap<java.time.LocalDate, Int>()
        for (u in list) {
            if (u.atMs < now - 30 * 86_400_000L || u.atMs > now) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            if (windowOf(dt.hour) != Window.NIGHT) continue
            val late = dt.hour < 5
            val day = if (late) dt.toLocalDate().minusDays(1) else dt.toLocalDate()
            val m = dt.hour * 60 + dt.minute + if (late) 1440 else 0
            firsts[day] = minOf(firsts[day] ?: Int.MAX_VALUE, m)
        }
        if (firsts.size < MIN_DAYS) return null
        val s = firsts.values.sorted(); return s[s.size / 2]
    }

    /**
     * The usual time (minutes after the sitting's midnight, so 1:10 am is 1510) [key] is first used in the night
     * window, the median over the last 30 days; null until it has been used on [MIN_DAYS] different nights.
     */
    fun usualNightMinute(list: List<Use>, key: String, now: Long, zone: ZoneId = ZoneId.systemDefault()): Int? {
        val from = now - 30 * 86_400_000L
        val firsts = HashMap<java.time.LocalDate, Int>()
        for (u in list) {
            if (u.key != key || u.atMs < from || u.atMs > now) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            if (windowOf(dt.hour) != Window.NIGHT) continue
            val late = dt.hour < 5
            val day = if (late) dt.toLocalDate().minusDays(1) else dt.toLocalDate()
            val m = dt.hour * 60 + dt.minute + if (late) 1440 else 0
            firsts[day] = minOf(firsts[day] ?: Int.MAX_VALUE, m)
        }
        if (firsts.size < MIN_DAYS) return null
        val sorted = firsts.values.sorted()
        return sorted[sorted.size / 2]
    }

    /**
     * The next gentle reminder: for a strong habit (used on [NUDGE_MIN_DAYS]+ different days at the same time of day
     * in the last 30 days), [NUDGE_LEAD_MIN] minutes before the usual time (the median of those days). At most one a
     * day ([lastNudgeDay] is the day of the last one sent), and never for a sitting where it was already done.
     */
    fun nextNudge(list: List<Use>, now: Long, zone: ZoneId = ZoneId.systemDefault(), lastNudgeDay: String? = null): Nudge? {
        val from = now - 30 * 86_400_000L
        // key + window -> (sitting day -> first minute of that sitting, counted from the sitting's midnight)
        val byHabit = HashMap<Pair<String, Window>, MutableMap<java.time.LocalDate, Int>>()
        for (u in list) {
            if (u.atMs < from || u.atMs > now) continue
            val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(u.atMs), zone)
            val w = windowOf(dt.hour)
            val lateNight = w == Window.NIGHT && dt.hour < 5
            val day = if (lateNight) dt.toLocalDate().minusDays(1) else dt.toLocalDate()
            val minute = dt.hour * 60 + dt.minute + if (lateNight) 1440 else 0
            val m = byHabit.getOrPut(u.key to w) { HashMap() }
            m[day] = minOf(m[day] ?: Int.MAX_VALUE, minute)
        }
        val nowDt = LocalDateTime.ofInstant(Instant.ofEpochMilli(now), zone)
        var best: Nudge? = null
        for ((kw, days) in byHabit) {
            if (days.size < NUDGE_MIN_DAYS) continue
            val sorted = days.values.sorted()
            val usual = sorted[sorted.size / 2] - NUDGE_LEAD_MIN
            for (offset in 0L..2L) {
                val sitting = nowDt.toLocalDate().minusDays(1).plusDays(offset)
                val at = sitting.atStartOfDay(zone).plusMinutes(usual.toLong()).toInstant().toEpochMilli()
                if (at <= now + 60_000) continue
                if (sitting in days) continue                       // already done in that sitting
                val atDay = LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone).toLocalDate().toString()
                if (atDay == lastNudgeDay) continue                 // one a day
                if (best == null || at < best.atMs || (at == best.atMs && days.size > best.days)) best = Nudge(kw.first, at, days.size)
                break
            }
        }
        return best
    }

    /** What the reminder says, or null if the thing no longer exists. */
    fun nudgeText(key: String): Triple<String, String, String>? {
        val p = describe(key, 0) ?: return null
        return if (key.startsWith("play:"))
            Triple("Ready for ${p.title}?", "You usually listen around this time. Tap to begin.", p.route)
        else
            Triple("Time for ${p.title}?", "You usually open it around this time. Tap to go there.", p.route)
    }

    /** Screens worth learning, with how they are shown. Tabs, settings and private areas are left out. */
    private val ROUTES: Map<String, Pair<String, String>> = mapOf(
        "devotional" to ("Devotional" to "Today's reading"),
        "journal" to ("Journal" to "Write a few lines"),
        "audio" to ("Prayer & calm" to "Guided sessions"),
        "sleep" to ("Sleep" to "Stories, sounds and your night"),
        "chat" to ("Faith Chat" to "Talk it through"),
        "prayer_list" to ("Prayer List" to "The people you pray for"),
        "verses" to ("Verse Memory" to "Practice your verses"),
        "journeys" to ("Bible Journeys" to "Continue your journey"),
        "prayer_walk" to ("Prayer Walk" to "Walk and pray"),
        "mindful_walk" to ("Mindful Walk" to "Walk and breathe"),
        "walk_session" to ("Walk" to "Start a walk"),
        "coach" to ("Daily Coach" to "Today's session"),
        "music" to ("Christian music" to "Your music"),
        "breath_pace" to ("Breath pace" to "Slow your breathing"),
        "morning_light" to ("Morning light" to "Get some daylight"),
        "bible_walk" to ("Bible Walk" to "Read as you walk"),
        "bible_highlights" to ("Highlights" to "Your saved verses"),
        "weekly_report" to ("Weekly report" to "How your week went"),
        "trends" to ("Trends" to "Your health and life trends"),
        "kids" to ("Kids" to "Time with the kids"),
        "skin_journal" to ("Skin journal" to "Log today"),
        "new_parents" to ("New parents" to "Check in and support"),
        "programs" to ("Workout program" to "Today's workout"),
    )

    private val ROUTE_EMOJI = mapOf(
        "devotional" to "📖", "journal" to "📓", "audio" to "🎧", "sleep" to "🌙", "chat" to "💬", "prayer_list" to "🙏",
        "verses" to "📖", "journeys" to "🧭", "prayer_walk" to "👣", "mindful_walk" to "👣", "walk_session" to "👣",
        "coach" to "💪", "music" to "🎶", "breath_pace" to "🧘", "morning_light" to "🌅", "bible_walk" to "📖",
        "bible_highlights" to "📖", "weekly_report" to "📊", "trends" to "📈", "kids" to "🏠", "skin_journal" to "📓",
        "new_parents" to "💛", "programs" to "🏋️",
    )

    fun keyForRoute(route: String?): String? {
        val r = route?.substringBefore('?')?.trim().orEmpty().let { if (it.startsWith("program/")) "programs" else it }
        return if (r in ROUTES) "route:$r" else null
    }

    /** Turns a learned key into something to show, or null if it no longer exists in the app. */
    fun describe(key: String, days: Int): Pick? {
        val usual = "You usually open this around now"
        return when {
            key.startsWith("route:") -> {
                val r = key.removePrefix("route:")
                val (title, sub) = ROUTES[r] ?: return null
                Pick(key, title, if (days >= 7) usual else sub, r, days, ROUTE_EMOJI[r] ?: "✨")
            }
            key.startsWith("play:") -> {
                val id = key.removePrefix("play:")
                val j = sanctuaryJourneyById(id) ?: return null
                Pick(key, j.title, if (days >= 7) usual else j.subtitle, "sanctuary/$id", days, "🎧")
            }
            else -> null
        }
    }

    fun serialize(list: List<Use>): String = list.joinToString("\n") { "${it.atMs}|${it.key}" }

    fun parse(raw: String?): List<Use> = raw.orEmpty().lineSequence().mapNotNull { line ->
        val i = line.indexOf('|')
        if (i <= 0) null else line.substring(0, i).toLongOrNull()?.let { Use(it, line.substring(i + 1)) }
    }.filter { it.key.isNotBlank() }.toList()
}
