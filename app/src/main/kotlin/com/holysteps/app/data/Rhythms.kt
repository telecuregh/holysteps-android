package com.holysteps.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Rhythms: what HolySteps learns about a person's days, on this phone only, so the app can show them their routines,
 * put what they usually do at the top when they usually do it, and (only if they say yes) remind them.
 *
 * How it is built, and why:
 *  - Habits are context-dependent repetition: the same thing, in the same situation, again and again; time of day is
 *    the most common cue (Lally et al. 2010; UCL Health Behaviour Research). So a routine here is something done on
 *    at least [MIN_DAYS] of the last [WINDOW_DAYS] days, around the same time.
 *  - Times of day wrap at midnight, so the usual time and how much it varies are circular statistics (mean direction
 *    and resultant length), never a plain average of clock times.
 *  - Habits took 66 days on average to become automatic in Lally's study (18 to 254), and a single missed day made
 *    little difference. Progress is shown against that, and a missed day is never called a broken streak.
 *  - An if-then plan tied to a cue ("when it's about 6 PM, I walk") had a medium-to-large effect on reaching goals
 *    across 94 tests (Gollwitzer & Sheeran 2006), so a learned routine can become a reminder at that moment, but only
 *    when the person turns it on (people trust personalization they are asked about; Penn State overt vs. covert).
 *  - Adaptive screens help when they are accurate and predictable and hurt when they shuffle things (Gajos et al.
 *    2008; Findlater & McGrenere 2004). So nothing on Home moves: suggestions are copies in their own row, shown only
 *    when a routine is consistent, and at most three.
 *  - Messages at the wrong time wear people out (JITAI receptivity research). Reminders that are ignored five times
 *    in a row pause themselves, and at most three rhythm reminders go out a day.
 * Nothing here leaves the phone. The person can see everything it learned, forget any of it, or turn learning off.
 */
object RhythmsLogic {
    const val DAY_MIN = 1440
    const val WINDOW_DAYS = 28
    const val MIN_DAYS = 6
    const val HABIT_DAYS = 66
    /** A routine whose time varies more than this (circular SD, minutes) isn't a routine. */
    const val MAX_SPREAD = 90

    data class Event(val key: String, val ms: Long)

    enum class Pattern(val label: String) { EVERY_DAY("most days"), WEEKDAYS("on weekdays"), WEEKENDS("on weekends") }

    data class Routine(
        val key: String,
        val minute: Int,
        val spreadMin: Int,
        val days: Int,
        val pattern: Pattern,
        val consistency: Double,
        /** Days in all kept history it happened near this time: progress toward [HABIT_DAYS]. */
        val habitDays: Int,
    ) {
        val id: String get() = "$key@${minute / 60}"
        val perWeek: Double get() = days * 7.0 / WINDOW_DAYS
    }

    data class Summary(val bedMinute: Int, val wakeMinute: Int, val bedSpreadMin: Int, val nights: Int)

    // ── Circular statistics for times of day ──

    private fun rad(min: Int) = min * 2 * PI / DAY_MIN

    /** Usual time (minutes after midnight) and how tightly the times cluster (0 = all over, 1 = identical). */
    fun circularMean(mins: List<Int>): Pair<Int, Double> {
        if (mins.isEmpty()) return 0 to 0.0
        val s = mins.sumOf { sin(rad(it)) } / mins.size
        val c = mins.sumOf { cos(rad(it)) } / mins.size
        val r = sqrt(s * s + c * c)
        val m = ((atan2(s, c) * DAY_MIN / (2 * PI)).roundToInt() + DAY_MIN) % DAY_MIN
        return m to r
    }

    /** Circular standard deviation, in minutes. */
    fun spreadMin(r: Double): Int = if (r >= 0.999999) 0 else (sqrt(-2 * ln(r.coerceAtLeast(1e-9))) * DAY_MIN / (2 * PI)).roundToInt()

    fun circDist(a: Int, b: Int): Int { val d = abs(a - b) % DAY_MIN; return minOf(d, DAY_MIN - d) }

    private fun local(ms: Long, zone: ZoneId) = Instant.ofEpochMilli(ms).atZone(zone)
    private fun minuteOf(ms: Long, zone: ZoneId) = local(ms, zone).let { it.hour * 60 + it.minute }
    private fun weekend(d: LocalDate) = d.dayOfWeek == DayOfWeek.SATURDAY || d.dayOfWeek == DayOfWeek.SUNDAY

    /**
     * The routines in [events]: for each kind of event, the times of day it clusters around. Each hour's share is
     * counted in distinct days; peaks with enough days become candidates, the nearest time on each day within two
     * hours of the peak is taken, and the cluster is kept when it happened on [MIN_DAYS] days or more and varies
     * less than [MAX_SPREAD] minutes. Two routines of the same kind (morning and evening prayer) are both found.
     */
    fun routines(events: List<Event>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): List<Routine> {
        val today = local(nowMs, zone).toLocalDate()
        val from = today.minusDays(WINDOW_DAYS.toLong() - 1)
        val out = ArrayList<Routine>()
        for ((key, list) in events.groupBy { it.key }) {
            val all = list.map { local(it.ms, zone).toLocalDate() to minuteOf(it.ms, zone) }
            val recent = all.filter { it.first >= from && it.first <= today }
            if (recent.map { it.first }.distinct().size < MIN_DAYS) continue
            // Distinct days per hour, smoothed around the clock.
            val perHour = IntArray(24) { h -> recent.filter { it.second / 60 == h }.map { it.first }.distinct().size }
            val smooth = DoubleArray(24) { h -> perHour[(h + 23) % 24] * 0.5 + perHour[h] + perHour[(h + 1) % 24] * 0.5 }
            val peaks = (0 until 24).filter { h -> smooth[h] > 0 && smooth[h] >= smooth[(h + 23) % 24] && smooth[h] >= smooth[(h + 1) % 24] }
                .sortedByDescending { smooth[it] }
            val found = ArrayList<Routine>()
            for (h in peaks) {
                val center = h * 60 + 30
                if (found.any { circDist(it.minute, center) < 180 }) continue
                val nearest = recent.filter { circDist(it.second, center) <= 120 }.groupBy { it.first }
                    .map { (_, v) -> v.minByOrNull { circDist(it.second, center) }!! }
                if (nearest.size < MIN_DAYS) continue
                val (mean, r) = circularMean(nearest.map { it.second })
                val sd = spreadMin(r)
                if (sd > MAX_SPREAD) continue
                val days = nearest.map { it.first }
                val wkd = days.count { !weekend(it) }; val wke = days.count { weekend(it) }
                // The 28-day window has 20 weekdays and 8 weekend days: compare rates, not counts.
                val wkdRate = wkd / 20.0; val wkeRate = wke / 8.0
                val pattern = when {
                    wkeRate < 0.2 * wkdRate -> Pattern.WEEKDAYS
                    wkdRate < 0.2 * wkeRate -> Pattern.WEEKENDS
                    else -> Pattern.EVERY_DAY
                }
                val near = maxOf(60, 2 * sd)
                val habitDays = all.filter { circDist(it.second, mean) <= near }.map { it.first }.distinct().size
                found += Routine(key, mean, sd, days.size, pattern, r, habitDays)
            }
            out += found
        }
        return out.sortedBy { it.minute }
    }

    fun appliesOn(p: Pattern, d: LocalDate) = when (p) { Pattern.EVERY_DAY -> true; Pattern.WEEKDAYS -> !weekend(d); Pattern.WEEKENDS -> weekend(d) }

    /** Done today near its usual time (an event of that kind within three hours of it). */
    fun doneToday(r: Routine, events: List<Event>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val today = local(nowMs, zone).toLocalDate()
        return events.any { it.key == r.key && local(it.ms, zone).toLocalDate() == today && circDist(minuteOf(it.ms, zone), r.minute) <= 180 }
    }

    /**
     * What to put in front of the person now: routines whose usual time is within the next 30 minutes or has started
     * in the last hour (or their own spread, if wider), that apply today and aren't done yet. Most reliable first.
     */
    fun now(rs: List<Routine>, events: List<Event>, nowMs: Long, hidden: Set<String>, zone: ZoneId = ZoneId.systemDefault(), max: Int = 3): List<Routine> {
        val t = local(nowMs, zone)
        val m = t.hour * 60 + t.minute
        return rs.filter { r ->
            r.id !in hidden && appliesOn(r.pattern, t.toLocalDate()) && !doneToday(r, events, nowMs, zone) && run {
                val ahead = ((r.minute - m) % DAY_MIN + DAY_MIN) % DAY_MIN      // minutes until its usual time
                ahead <= 30 || DAY_MIN - ahead <= maxOf(60, r.spreadMin)
            }
        }.sortedByDescending { it.consistency * it.days }.take(max)
    }

    /** Most-used kinds of events in the last four weeks, recent use counting more (half-weight after two weeks). */
    fun favorites(events: List<Event>, nowMs: Long, max: Int = 6, minDays: Int = 3): List<String> =
        events.filter { it.ms >= nowMs - WINDOW_DAYS * 86_400_000L }.groupBy { it.key }
            // Something counts as a habit only once it was used on [minDays] different days.
            .filterValues { v -> v.map { it.ms / 86_400_000L }.distinct().size >= minDays }
            .mapValues { (_, v) -> v.sumOf { exp(-(nowMs - it.ms) / (14.0 * 86_400_000L) * ln(2.0)) } }
            .entries.sortedByDescending { it.value }.take(max).map { it.key }

    /** Usual bedtime and wake time from the phone's sleep nights. */
    fun sleep(nights: List<Pair<Long, Long>>, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Summary? {
        val recent = nights.filter { it.second >= nowMs - WINDOW_DAYS * 86_400_000L && it.second > it.first }
        if (recent.size < 5) return null
        val (bed, r) = circularMean(recent.map { minuteOf(it.first, zone) })
        val (wake, _) = circularMean(recent.map { minuteOf(it.second, zone) })
        return Summary(bed, wake, spreadMin(r), recent.size)
    }

    /** Days with any learned event, for the "still learning" message. */
    fun daysLearned(events: List<Event>, zone: ZoneId = ZoneId.systemDefault()): Int = events.map { local(it.ms, zone).toLocalDate() }.distinct().size

    fun clock(min: Int): String {
        val h = (min / 60) % 24; val m = min % 60
        return "${if (h % 12 == 0) 12 else h % 12}:${"%02d".format(m)} ${if (h < 12) "AM" else "PM"}"
    }

    fun serialize(list: List<Event>): String = list.joinToString(";") { "${it.key}|${it.ms}" }
    fun parse(raw: String?): List<Event> = raw.orEmpty().split(';').mapNotNull { p ->
        val i = p.lastIndexOf('|'); if (i <= 0) return@mapNotNull null
        p.substring(i + 1).toLongOrNull()?.let { Event(p.substring(0, i), it) }
    }
}

object Rhythms {
    const val ACTION_FIRE = "com.holysteps.app.alarm.RHYTHM"
    const val ACTION_STOP = "com.holysteps.app.alarm.RHYTHM_STOP"
    private const val PREFS = "rhythms"
    private const val KEEP_DAYS = 120
    private const val MAX_EVENTS = 6000
    private const val MAX_FIRES_A_DAY = 3
    private const val IGNORED_TO_PAUSE = 5

    data class Label(val title: String, val emoji: String, val route: String)

    /** Screens that are about the app itself, not something the person does: never a routine or a favorite. */
    // "freedom" and the cycle screens are left out on purpose: a Rhythms reminder puts its label straight into a
    // notification title, and "\ud83d\udee1 Freedom" on a lock screen tells anyone holding the phone that the person is
    // working through an addiction. The app hides that word everywhere else; a routine suggestion must not undo it.
    private val NOT_ROUTINES = setOf("open:rhythms", "open:app_update", "open:pricing", "open:plans",
        "open:freedom", "open:cycle", "open:cycle_log", "open:skin_journal", "open:symptom_severity",
        "open:preg_tools", "open:cycle_headaches", "open:np_safety", "open:men_mood", "open:men_care")

    /** An accepted reminder: everything the alarm needs, so it works with the app closed. */
    data class Reminder(val id: String, val key: String, val minute: Int, val pattern: RhythmsLogic.Pattern, val title: String, val emoji: String, val route: String,
                        val paused: Boolean = false, val ignored: Int = 0, val lastFireMs: Long = 0L)

    data class Settings(
        val on: Boolean = true,
        val hidden: Set<String> = emptySet(),
        val declined: Set<String> = emptySet(),
        val reminders: Map<String, Reminder> = emptyMap(),
        val lastOfferDate: String = "",
        val firedDate: String = "",
        val firedCount: Int = 0,
    )

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private val _version = kotlinx.coroutines.flow.MutableStateFlow(0)
    /** Goes up whenever something learned or a setting changes, so screens can recompute. */
    val version: kotlinx.coroutines.flow.StateFlow<Int> = _version

    @Volatile private var cache: List<RhythmsLogic.Event>? = null

    fun events(ctx: Context): List<RhythmsLogic.Event> =
        cache ?: RhythmsLogic.parse(LocalCrypto.openString(prefs(ctx).getString("events", null))).also { cache = it }

    private fun saveEvents(ctx: Context, list: List<RhythmsLogic.Event>) {
        val cut = System.currentTimeMillis() - KEEP_DAYS * 86_400_000L
        val kept = list.filter { it.ms >= cut }.sortedBy { it.ms }.takeLast(MAX_EVENTS)
        cache = kept
        prefs(ctx).edit().putString("events", LocalCrypto.sealString(RhythmsLogic.serialize(kept))).apply()
        _version.value++
    }

    fun settings(ctx: Context): Settings = runCatching {
        val o = JSONObject(LocalCrypto.openString(prefs(ctx).getString("settings", null)) ?: "{}")
        fun set(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } ?: emptySet()
        val rem = HashMap<String, Reminder>()
        o.optJSONArray("reminders")?.let { a ->
            for (i in 0 until a.length()) {
                val r = a.getJSONObject(i)
                rem[r.getString("id")] = Reminder(r.getString("id"), r.getString("key"), r.getInt("min"),
                    RhythmsLogic.Pattern.values().firstOrNull { it.name == r.optString("p") } ?: RhythmsLogic.Pattern.EVERY_DAY,
                    r.optString("t"), r.optString("e"), r.optString("r"), r.optBoolean("paused"), r.optInt("ign"), r.optLong("last"))
            }
        }
        Settings(o.optBoolean("on", true), set("hidden"), set("declined"), rem, o.optString("offer"), o.optString("firedDate"), o.optInt("fired"))
    }.getOrDefault(Settings())

    private fun saveSettings(ctx: Context, s: Settings) {
        val o = JSONObject().put("on", s.on).put("hidden", JSONArray(s.hidden.toList())).put("declined", JSONArray(s.declined.toList()))
            .put("offer", s.lastOfferDate).put("firedDate", s.firedDate).put("fired", s.firedCount)
            .put("reminders", JSONArray().also { a -> s.reminders.values.forEach { r ->
                a.put(JSONObject().put("id", r.id).put("key", r.key).put("min", r.minute).put("p", r.pattern.name).put("t", r.title).put("e", r.emoji)
                    .put("r", r.route).put("paused", r.paused).put("ign", r.ignored).put("last", r.lastFireMs))
            } })
        prefs(ctx).edit().putString("settings", LocalCrypto.sealString(o.toString())).apply()
        _version.value++
    }

    private fun update(ctx: Context, f: (Settings) -> Settings) = saveSettings(ctx, f(settings(ctx)))

    // ── What gets learned ──

    @Volatile private var tracked: Map<String, Label>? = null

    /** The screens worth learning: everything in the feature catalog (with and without faith content). */
    fun labels(): Map<String, Label> = tracked ?: run {
        val m = HashMap<String, Label>()
        for (faith in listOf(true, false)) for (female in listOf(true, false))
            FeatureSearch.catalog(faith, female).forEach { m.putIfAbsent("open:${it.route}", Label(it.title, it.emoji, it.route)) }
        m["move:walk"] = Label("Walk", "🚶", "walk_live")
        m["move:run"] = Label("Run", "🏃", "walk_live")
        m.also { tracked = it }
    }

    fun label(key: String): Label? = labels()[key]

    /** A screen opened. Only catalog screens count, and the same one again within 15 minutes is the same visit. */
    fun recordOpen(ctx: Context, route: String?) {
        if (route.isNullOrBlank()) return
        val key = "open:$route"
        if (key !in labels()) return
        record(ctx, key)
    }

    fun record(ctx: Context, key: String, ms: Long = System.currentTimeMillis()) {
        if (!settings(ctx).on) return
        val list = events(ctx)
        if (list.any { it.key == key && abs(it.ms - ms) < 15 * 60_000L }) return
        saveEvents(ctx, list + RhythmsLogic.Event(key, ms))
    }

    /**
     * Everything to learn from: screens opened, plus walks and runs the phone noticed (10 minutes or more) and
     * walks recorded in the app. Movement isn't stored again; it is read from where it already lives.
     */
    fun allEvents(ctx: Context, state: AppState): List<RhythmsLogic.Event> {
        val moves = state.activityLog.filter { it.kind.onFoot && it.durationSec(System.currentTimeMillis()) >= 600 }
            .map { RhythmsLogic.Event(if (it.kind == DetectedKind.RUNNING) "move:run" else "move:walk", it.startMs) } +
            state.walkRecords.map { RhythmsLogic.Event("move:walk", it.startMs) }
        return events(ctx) + moves
    }

    data class Analysis(
        val on: Boolean,
        val daysLearned: Int,
        val routines: List<RhythmsLogic.Routine>,
        val now: List<RhythmsLogic.Routine>,
        val favorites: List<String>,
        val sleep: RhythmsLogic.Summary?,
        val screenAvgMin: Int?,
        val lateNights: Int,
        val findings: List<WholeYou.Finding>,
        val settings: Settings,
    )

    /** Everything learned, worked out fresh (a few thousand events: quick enough to do when a screen opens). */
    fun analyze(ctx: Context, state: AppState, withFindings: Boolean = true): Analysis {
        val s = settings(ctx)
        val ev = allEvents(ctx, state)
        val now = System.currentTimeMillis()
        val rs = RhythmsLogic.routines(ev.filter { it.key !in NOT_ROUTINES }, now).filter { it.id !in s.hidden }
        PhoneSleep.init(ctx); EnvLog.init(ctx)
        val sleep = RhythmsLogic.sleep(PhoneSleep.nights.value.map { it.startMs to it.endMs }, now)
        val cut = LocalDate.now().minusDays(RhythmsLogic.WINDOW_DAYS.toLong()).toString()
        val env = EnvLog.days.value.values.filter { it.date >= cut }
        val screens = env.mapNotNull { it.screenMin }
        val findings = if (withFindings) runCatching { WholeYou.analyze(ctx, state).first.filter { it.lever }.take(3) }.getOrDefault(emptyList()) else emptyList()
        return Analysis(s.on, RhythmsLogic.daysLearned(ev), rs, if (s.on) RhythmsLogic.now(rs, ev, now, s.hidden) else emptyList(),
            RhythmsLogic.favorites(ev.filter { it.key.startsWith("open:") && it.key !in NOT_ROUTINES }, now).filter { it in labels() },
            sleep, screens.takeIf { it.size >= 5 }?.average()?.roundToInt(), env.count { it.lateScreens == true }, findings, s)
    }

    /**
     * One offer at most a day, never again once declined: the most reliable routine with no reminder yet that has
     * held for ten days or more.
     */
    fun offer(a: Analysis): RhythmsLogic.Routine? {
        if (!a.on || a.settings.lastOfferDate == LocalDate.now().toString()) return null
        return a.routines.filter { it.days >= 10 && it.id !in a.settings.declined && it.id !in a.settings.reminders }
            .maxByOrNull { it.consistency * it.days }
    }

    fun decline(ctx: Context, id: String) = update(ctx) { it.copy(declined = it.declined + id, lastOfferDate = LocalDate.now().toString()) }
    fun hide(ctx: Context, id: String) { update(ctx) { it.copy(hidden = it.hidden + id, reminders = it.reminders - id) }; cancel(ctx, id) }
    fun setOn(ctx: Context, on: Boolean) = update(ctx) { it.copy(on = on) }

    /**
     * Testing only (hidden on the Your rhythms page): three weeks of sample days, so every part of the page, the Home
     * row and the offer can be checked without waiting. Prayer list every morning, devotional on weekdays, a walk most
     * evenings, journal at night, and one thing due in 10 minutes so "For you now" shows straight away.
     * Erase removes it.
     */
    fun seedSample(ctx: Context) {
        val zone = ZoneId.systemDefault()
        val now = java.time.ZonedDateTime.now(zone)
        val have = labels().keys
        fun pick(vararg routes: String) = routes.map { "open:$it" }.firstOrNull { it in have }
        val rnd = java.util.Random(7)
        val out = ArrayList<RhythmsLogic.Event>()
        fun add(key: String?, daysAgo: Int, minute: Int) {
            if (key == null) return
            val m = (minute + rnd.nextInt(21) - 10 + RhythmsLogic.DAY_MIN) % RhythmsLogic.DAY_MIN
            out += RhythmsLogic.Event(key, now.toLocalDate().minusDays(daysAgo.toLong()).atStartOfDay(zone).plusMinutes(m.toLong()).toInstant().toEpochMilli())
        }
        val dueSoon = now.hour * 60 + now.minute + 10
        for (d in 1..21) {
            val day = now.toLocalDate().minusDays(d.toLong())
            val weekend = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY
            add(pick("prayer_list", "devotional", "bible"), d, 6 * 60 + 45)
            if (!weekend) add(pick("devotional", "verses", "journal"), d, 7 * 60 + 15)
            if (d % 5 != 0) add("move:walk", d, 18 * 60)
            add(pick("journal", "sleep", "chat"), d, 21 * 60 + 30)
            add(pick("food_water", "my_reminders", "headaches"), d, dueSoon)
        }
        saveEvents(ctx, events(ctx) + out)
        update(ctx) { it.copy(lastOfferDate = "") }
    }

    /** Erases everything learned, every setting, and every rhythm reminder. */
    fun eraseAll(ctx: Context) {
        settings(ctx).reminders.keys.forEach { cancel(ctx, it) }
        prefs(ctx).edit().clear().apply()
        cache = emptyList()
        _version.value++
    }

    // ── Reminders the person chose ──

    fun remind(ctx: Context, r: RhythmsLogic.Routine) {
        val l = label(r.key) ?: return
        val rem = Reminder(r.id, r.key, r.minute, r.pattern, l.title, l.emoji, l.route)
        update(ctx) { it.copy(reminders = it.reminders + (r.id to rem), lastOfferDate = LocalDate.now().toString()) }
        schedule(ctx, rem)
    }

    fun stopReminder(ctx: Context, id: String) { update(ctx) { it.copy(reminders = it.reminders - id) }; cancel(ctx, id) }

    fun resume(ctx: Context, id: String) {
        val r = settings(ctx).reminders[id] ?: return
        val on = r.copy(paused = false, ignored = 0)
        update(ctx) { it.copy(reminders = it.reminders + (id to on)) }
        schedule(ctx, on)
    }

    private fun code(id: String) = 4000 + Math.floorMod(id.hashCode(), 900)

    // Each reminder has its own address (holysteps://rhythm/<id>): two ids whose hashes met used to share one alarm.
    private fun pending(ctx: Context, id: String, create: Boolean = true): PendingIntent? = PendingIntent.getBroadcast(ctx, 0,
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE).setData(android.net.Uri.parse(ReminderIds.alarmUri("rhythm", id))).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)

    private fun cancel(ctx: Context, id: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        pending(ctx, id, create = false)?.let { runCatching { am.cancel(it) } }
        // An alarm armed by an older version under the old request code.
        PendingIntent.getBroadcast(ctx, code(id), Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra("id", id),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE)?.let { runCatching { am.cancel(it) } }
    }

    /** Ten minutes before the usual time, on the next day the routine applies. Inexact, so it costs no battery. */
    fun nextAt(r: Reminder, nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        val fireMin = (r.minute - 10 + RhythmsLogic.DAY_MIN) % RhythmsLogic.DAY_MIN
        var d = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        repeat(8) {
            // The wall time on that day (not midnight plus minutes, which is an hour off on the days the clocks change).
            val at = ReminderClock.at(d, fireMin, zone).toInstant().toEpochMilli()
            if (at > nowMs + 60_000L && RhythmsLogic.appliesOn(r.pattern, d)) return at
            d = d.plusDays(1)
        }
        return nowMs + 86_400_000L
    }

    private fun schedule(ctx: Context, r: Reminder) {
        if (r.paused) return
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val at = nextAt(r, System.currentTimeMillis())
        // On time matters: a reminder an hour late lands after the routine. Exact when the person allowed exact alarms
        // (HolySteps asks for the wake-up alarm), otherwise within a 15-minute window instead of Android's usual hour.
        pending(ctx, r.id)?.let { pi -> runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setWindow(AlarmManager.RTC_WAKEUP, at, 15 * 60_000L, pi)
        } }
    }

    fun rearm(ctx: Context) = settings(ctx).reminders.values.forEach { schedule(ctx, it) }

    /**
     * The alarm went off. Skipped when it's already done today or three rhythm reminders went out today. If the last
     * one went unused (nothing of that kind within three hours of it), that counts as ignored; five in a row pause it.
     */
    fun fire(ctx: Context, id: String) {
        val s = settings(ctx)
        val r = s.reminders[id] ?: return
        val now = System.currentTimeMillis()
        val ev = events(ctx)
        val usedLast = r.lastFireMs == 0L || ev.any { it.key == r.key && it.ms in r.lastFireMs..(r.lastFireMs + 3 * 3_600_000L) }
        val ignored = if (usedLast) 0 else r.ignored + 1
        if (ignored >= IGNORED_TO_PAUSE) {
            update(ctx) { it.copy(reminders = it.reminders + (id to r.copy(paused = true, ignored = ignored))) }
            return
        }
        val today = LocalDate.now().toString()
        val fired = if (s.firedDate == today) s.firedCount else 0
        val doneToday = ev.any { e -> e.key == r.key && e.ms >= now - 3 * 3_600_000L }
        val send = fired < MAX_FIRES_A_DAY && !doneToday
        val next = r.copy(ignored = ignored, lastFireMs = if (send) now else r.lastFireMs)
        update(ctx) { it.copy(reminders = it.reminders + (id to next), firedDate = today, firedCount = fired + if (send) 1 else 0) }
        if (send) notify(ctx, next)
        schedule(ctx, next)
    }

    private fun notify(ctx: Context, r: Reminder) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderChannels.createAll(ctx)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        // (No address on the activity intent: MainActivity reads an address as a website link, not as the route.)
        val open = PendingIntent.getActivity(ctx, code(r.id) + 1000,
            Intent(ctx, com.holysteps.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", r.route), flags)
        val stop = PendingIntent.getBroadcast(ctx, 0, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_STOP)
            .setData(android.net.Uri.parse(ReminderIds.alarmUri("rhythm-stop", r.id))).putExtra("id", r.id), flags)
        val title = "${r.emoji} ${com.holysteps.app.i18n.tr(r.title)}"
        val text = com.holysteps.app.i18n.tr("You usually do this around {0}. A good time for it now?").replace("{0}", RhythmsLogic.clock(r.minute))
        val b = NotificationCompat.Builder(ctx, ReminderChannels.RHYTHMS)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true)
            // Belt and braces alongside NOT_ROUTINES: whatever the label turns out to be, the lock screen shows only a
            // neutral line. Same pattern as WomenCare and Reminders.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, ReminderChannels.RHYTHMS)
                    .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
                    .setContentTitle(com.holysteps.app.i18n.tr("HolySteps reminder"))
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .build()
            )
            .addAction(0, com.holysteps.app.i18n.tr("Stop this reminder"), stop)
        try { com.holysteps.app.data.TeenNotify.post(ctx, 2200 + Math.floorMod(r.id.hashCode(), 90), b.build(), com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
