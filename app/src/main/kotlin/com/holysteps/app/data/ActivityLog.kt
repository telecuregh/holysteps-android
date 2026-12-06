package com.holysteps.app.data

import java.util.Calendar
import java.util.TimeZone

// ═════════════════════════════════════════════════════════════════════════════
// What the phone noticed you doing: walking, running, driving or riding. Android's own activity recognition reports
// the changes ("started walking", "stopped"), and this keeps them as a log of episodes. Plain Kotlin, unit-tested;
// the receiver that feeds it lives in ActivityDetector.kt.
//
// Nothing here uses location. An episode is a kind, a start, an end, and the step-counter reading at each end.
// ═════════════════════════════════════════════════════════════════════════════

enum class DetectedKind(val label: String, val emoji: String, val onFoot: Boolean) {
    WALKING("Walking", "🚶", true),
    RUNNING("Running", "🏃", true),
    CYCLING("Cycling", "🚴", false),
    DRIVING("Driving", "🚗", false);

    fun toMovement(): Movement = when (this) {
        WALKING -> Movement.WALKING
        RUNNING -> Movement.RUNNING
        CYCLING, DRIVING -> Movement.VEHICLE
    }
}

/** [endMs] of 0 means still going. Step readings are the phone's since-boot counter, or -1 if it couldn't be read. */
data class ActivityEpisode(
    val kind: DetectedKind,
    val startMs: Long,
    val endMs: Long = 0L,
    val startSteps: Long = -1L,
    val endSteps: Long = -1L
) {
    val isOpen: Boolean get() = endMs == 0L
    fun durationSec(nowMs: Long): Int = ((if (isOpen) nowMs else endMs) - startMs).coerceAtLeast(0L).div(1000L).toInt()

    /** Steps taken during the episode, when both counter readings are known and sane. */
    val steps: Int
        get() = if (startSteps >= 0 && endSteps >= startSteps && endSteps - startSteps < 200_000L) (endSteps - startSteps).toInt() else 0
}

/** One change reported by activity recognition. [kind] null is "standing still". */
data class TransitionEvent(val kind: DetectedKind?, val enter: Boolean, val atMs: Long)

private const val KEEP_DAYS = 30
private const val MAX_EPISODES = 200
/** An episode nobody closed for this long (the phone was off, say) is cut off rather than left running forever. */
private const val MAX_OPEN_MS = 6L * 60 * 60 * 1000

/**
 * Applies [events] (in time order) to [log]. [counter] is the step counter at the time the events were read; it is
 * recorded against each start or end, so steps per episode are approximate when events arrive a little late.
 */
fun applyTransitions(log: List<ActivityEpisode>, events: List<TransitionEvent>, counter: Long, nowMs: Long): List<ActivityEpisode> {
    val out = log.toMutableList()
    for (e in events.sortedBy { it.atMs }) {
        if (e.kind == null) {
            if (e.enter) closeAll(out, e.atMs, counter)          // standing still ends whatever was moving
            continue
        }
        if (e.enter) {
            if (out.any { it.kind == e.kind && it.isOpen }) continue
            closeAll(out, e.atMs, counter)                       // you can only be doing one thing
            out.add(ActivityEpisode(e.kind, e.atMs, 0L, counter, -1L))
        } else {
            val i = out.indexOfLast { it.kind == e.kind && it.isOpen }
            if (i >= 0) out[i] = out[i].close(e.atMs, counter)
        }
    }
    // Housekeeping.
    for (i in out.indices) if (out[i].isOpen && nowMs - out[i].startMs > MAX_OPEN_MS) out[i] = out[i].close(out[i].startMs + MAX_OPEN_MS, -1L)
    val cutoff = nowMs - KEEP_DAYS * 86_400_000L
    return out.filter { it.startMs >= cutoff }.sortedBy { it.startMs }.takeLast(MAX_EPISODES)
}

private fun closeAll(list: MutableList<ActivityEpisode>, atMs: Long, counter: Long) {
    for (i in list.indices) if (list[i].isOpen) list[i] = list[i].close(atMs, counter)
}

private fun ActivityEpisode.close(atMs: Long, counter: Long): ActivityEpisode =
    copy(endMs = atMs.coerceAtLeast(startMs + 1), endSteps = if (counter >= 0 && counter >= startSteps) counter else -1L)

/** Short blips aren't worth showing: a real walk, run or drive lasts a couple of minutes. */
fun ActivityEpisode.isMeaningful(nowMs: Long): Boolean = durationSec(nowMs) >= 120

fun serializeEpisodes(list: List<ActivityEpisode>): String =
    list.takeLast(MAX_EPISODES).joinToString("|") { "${it.kind.name},${it.startMs},${it.endMs},${it.startSteps},${it.endSteps}" }

fun parseEpisodes(raw: String): List<ActivityEpisode> =
    raw.split("|").mapNotNull {
        val p = it.split(",")
        if (p.size != 5) return@mapNotNull null
        val kind = DetectedKind.entries.firstOrNull { k -> k.name == p[0] } ?: return@mapNotNull null
        val s = p[1].toLongOrNull() ?: return@mapNotNull null
        val e = p[2].toLongOrNull() ?: return@mapNotNull null
        ActivityEpisode(kind, s, e, p[3].toLongOrNull() ?: -1L, p[4].toLongOrNull() ?: -1L)
    }

/** The episodes that overlap the calendar day [dayStartMs, dayStartMs + 24h), oldest first, shortest blips removed. */
fun episodesOnDay(list: List<ActivityEpisode>, dayStartMs: Long, nowMs: Long): List<ActivityEpisode> {
    val dayEnd = dayStartMs + 86_400_000L
    return list.filter { it.startMs < dayEnd && (if (it.isOpen) nowMs else it.endMs) > dayStartMs && it.isMeaningful(nowMs) }
        .sortedBy { it.startMs }
}

// ── What to do about it ──────────────────────────────────────────────────────

/** How much the app may do on its own. Detection and the daily log need nothing but the step permission. */
data class AutoPrefs(
    /** Listen for walking, running and driving and keep the log. */
    val detect: Boolean = true,
    /** Notify "looks like you're walking" with a button to start the map. */
    val suggest: Boolean = true,
    /** Start recording by itself when walking or running begins (the route needs location allowed all the time). */
    val autoTrack: Boolean = true
)

const val MAX_SUGGESTIONS_PER_DAY = 3
const val MIN_SUGGEST_GAP_MS = 30L * 60 * 1000

/**
 * A notification asking "start tracking this walk?": only for walking or running, never while already tracking or
 * driving, not in the middle of the night, and never nagging (a gap between them and a daily cap).
 */
fun shouldSuggestTracking(
    kind: DetectedKind, prefs: AutoPrefs, tracking: Boolean, nowMs: Long, lastSuggestMs: Long,
    suggestionsToday: Int, hourOfDay: Int
): Boolean =
    prefs.detect && prefs.suggest && kind.onFoot && !tracking &&
        hourOfDay in 6..21 &&
        nowMs - lastSuggestMs >= MIN_SUGGEST_GAP_MS &&
        suggestionsToday < MAX_SUGGESTIONS_PER_DAY

/**
 * Start recording on its own: only on foot. Without location allowed all the time the recording is steps-only (no map);
 * with it, the route is recorded too. [cooldownUntilMs] holds it back after an automatic recording that turned out to be a
 * short trip around the house.
 */
fun shouldAutoTrack(kind: DetectedKind, prefs: AutoPrefs, tracking: Boolean, nowMs: Long = 0L, cooldownUntilMs: Long = 0L): Boolean =
    prefs.detect && prefs.autoTrack && kind.onFoot && !tracking && nowMs >= cooldownUntilMs

/** An automatic recording shorter or smaller than this was a walk to the kitchen, not a walk: it isn't saved. */
fun shouldKeepAutoWalk(activeSec: Int, distanceM: Int, steps: Int): Boolean =
    activeSec >= 180 && (distanceM >= 200 || steps >= 300)

/** "yyyy-MM-dd:count" bookkeeping for the daily cap: today's count, or 0 if the stored day is another day. */
fun suggestionsToday(raw: String, today: String): Int {
    val p = raw.split(":")
    return if (p.size == 2 && p[0] == today) p[1].toIntOrNull() ?: 0 else 0
}

fun bumpSuggestions(raw: String, today: String): String = "$today:${suggestionsToday(raw, today) + 1}"

fun hourOfDay(ms: Long, tz: TimeZone = TimeZone.getDefault()): Int =
    Calendar.getInstance(tz).apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)
