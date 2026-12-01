package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Sleep sounds overnight: the phone's microphone listens on the nightstand and counts coughs, snoring and other
 * noises. Each tenth of a second becomes three numbers (loudness, how "hissy" it is, and how much is low rumble),
 * and only the counts and a loudness line per minute are kept. If the person turns saving on, a few seconds of audio
 * around each cough or snore is also kept — on the phone only (see SleepSoundStore). Nothing is ever uploaded.
 */
object SleepSounds {
    const val SAMPLE_RATE = 16_000
    const val FRAME_MS = 100
    const val FRAME_SAMPLES = SAMPLE_RATE * FRAME_MS / 1000
    /** Longest night recorded; the listener stops by itself after this. */
    const val MAX_HOURS = 12
    /** Minutes in a row with no noise or cough (snoring allowed) that count as settled. */
    const val SETTLE_MINUTES = 20

    /** One tenth of a second of sound, reduced to three numbers. */
    data class Frame(val db: Double, val zcr: Double, val lowRatio: Double)

    /** Turns raw 16-bit samples into a [Frame]: loudness in dBFS, zero-crossing rate, and the share below ~500 Hz. */
    fun frameOf(buf: ShortArray, n: Int = buf.size): Frame {
        if (n <= 1) return Frame(-100.0, 0.0, 0.0)
        var sumSq = 0.0; var lowSq = 0.0; var y = 0.0; var crossings = 0
        var prev = buf[0].toInt()
        for (i in 0 until n) {
            val x = buf[i].toDouble()
            sumSq += x * x
            y += 0.178 * (x - y)                       // one-pole low-pass, ~500 Hz at 16 kHz
            lowSq += y * y
            val cur = buf[i].toInt()
            if (i > 0 && ((cur >= 0) != (prev >= 0))) crossings++
            prev = cur
        }
        val rms = sqrt(sumSq / n)
        val db = if (rms < 1.0) -100.0 else 20 * log10(rms / 32768.0)
        return Frame(db, crossings.toDouble() / (n - 1), if (sumSq > 0) (lowSq / sumSq).coerceIn(0.0, 1.0) else 0.0)
    }

    enum class Kind { COUGH, SNORE, WHEEZE, NOISE }

    data class Event(val kind: Kind, val atMs: Long, val durationMs: Int, val peakOverFloorDb: Double)

    /** A few seconds of saved audio for one detected sound, kept on the phone so the person can play it back. */
    data class Clip(val kind: Kind, val atMs: Long, val path: String)

    /**
     * What the person chose to count. Something switched off isn't counted at all, not even as "other sounds".
     * Wheezing is listened for but not yet counted (it's being calibrated against real wheeze recordings), so it
     * stays off until that's ready. Whether sound is saved as short clips is a separate choice (see SleepSoundStore).
     */
    data class Tracking(val coughs: Boolean = true, val snoring: Boolean = true, val wheezing: Boolean = false) {
        fun keeps(k: Kind) = when (k) { Kind.COUGH -> coughs; Kind.SNORE -> snoring; Kind.WHEEZE -> wheezing; Kind.NOISE -> true }
    }

    /**
     * Listens frame by frame. Loud stretches stand out from a slowly rising noise floor; each one is sorted by its
     * shape: a cough is short, sudden and broadband; a snore is low and comes back in a rhythm every few seconds;
     * anything else is a noise. Frames heard while the app's own story or prayer is speaking are skipped.
     */
    class Detector(private val startMs: Long, val tracking: Tracking = Tracking()) {
        private var floor = Double.NaN
        private var inEvent = false
        private var evStart = 0L
        private var evFrames = 0
        private var evPeak = -200.0
        private var evPeakFrame = 0
        private var evZcr = 0.0
        private var evLow = 0.0
        private var below = 0
        private var lastSnoreCandidateMs = -1L
        private var pendingSnore: Event? = null
        val events = ArrayList<Event>()
        /** The loudest tenth of a second in each minute, in dB over the floor (0 when quiet). */
        val minuteLevels = ArrayList<Int>()
        var lastMs = startMs; private set
        var heardFrames = 0L; private set

        fun feed(tMs: Long, f: Frame, ownAudioPlaying: Boolean = false) {
            lastMs = tMs
            val minute = ((tMs - startMs) / 60_000L).toInt()
            while (minuteLevels.size <= minute && minuteLevels.size < MAX_HOURS * 60) minuteLevels += 0
            if (ownAudioPlaying) { if (inEvent) endEvent(); return }
            heardFrames++
            if (floor.isNaN()) floor = f.db
            val over = f.db - floor
            if (minute < minuteLevels.size) minuteLevels[minute] = max(minuteLevels[minute], over.toInt().coerceIn(0, 60))
            if (!inEvent) {
                if (over >= 10.0) {
                    inEvent = true; evStart = tMs; evFrames = 0; evPeak = -200.0; evPeakFrame = 0; evZcr = 0.0; evLow = 0.0; below = 0
                } else {
                    // The floor follows quiet down at once, and rises slowly (about 6 dB a minute) with a fan or rain.
                    floor = if (f.db < floor) f.db else floor + 0.01
                    return
                }
            }
            if (over >= 6.0) {
                below = 0
                evFrames++
                if (over > evPeak) { evPeak = over; evPeakFrame = evFrames }
                evZcr += f.zcr; evLow += f.lowRatio
                if (evFrames * FRAME_MS >= 8_000) endEvent()       // a long sound: close it so the floor can catch up
            } else if (++below >= 2) endEvent()
        }

        private fun endEvent() {
            inEvent = false
            if (evFrames == 0) return
            val dur = evFrames * FRAME_MS
            val zcr = evZcr / evFrames; val low = evLow / evFrames
            val attackMs = (evPeakFrame - 1) * FRAME_MS
            val cough = dur in 100..1000 && attackMs <= 200 && evPeak >= 15.0 && zcr >= 0.08 && low < 0.7
            val snoreLike = !cough && dur in 300..3000 && low >= 0.6 && zcr < 0.1
            when {
                cough -> events += Event(Kind.COUGH, evStart, dur, evPeak)
                snoreLike -> {
                    val gap = if (lastSnoreCandidateMs < 0) -1L else evStart - lastSnoreCandidateMs
                    val rhythmic = gap in 1_500L..10_000L
                    if (rhythmic) {
                        pendingSnore?.let { events += it.copy(kind = Kind.SNORE) }
                        pendingSnore = null
                        events += Event(Kind.SNORE, evStart, dur, evPeak)
                    } else {
                        pendingSnore?.let { events += it.copy(kind = Kind.NOISE) }
                        pendingSnore = Event(Kind.NOISE, evStart, dur, evPeak)
                    }
                    lastSnoreCandidateMs = evStart
                }
                else -> events += Event(Kind.NOISE, evStart, dur, evPeak)
            }
        }

        fun finish(endMs: Long = lastMs, clips: List<Clip> = emptyList()): Night {
            if (inEvent) endEvent()
            pendingSnore?.let { events += it }
            pendingSnore = null
            return summarize(startMs, endMs, events, minuteLevels, heardFrames * FRAME_MS, tracking, clips)
        }
    }

    /** First minute from which [SETTLE_MINUTES] pass with no cough or noise (snoring is fine): "settled by". */
    fun settledAt(startMs: Long, endMs: Long, events: List<Event>): Long? {
        val disturbing = events.filter { it.kind != Kind.SNORE }.map { ((it.atMs - startMs) / 60_000L).toInt() }.toSet()
        val total = ((endMs - startMs) / 60_000L).toInt()
        var run = 0
        for (m in 0 until total) {
            if (m in disturbing) run = 0 else run++
            if (run >= SETTLE_MINUTES) return startMs + (m - SETTLE_MINUTES + 1) * 60_000L
        }
        return null
    }

    fun summarize(startMs: Long, endMs: Long, all: List<Event>, minuteLevels: List<Int>, heardMs: Long, tracking: Tracking = Tracking(), clips: List<Clip> = emptyList()): Night {
        val events = all.filter { tracking.keeps(it.kind) }
        val coughs = events.filter { it.kind == Kind.COUGH }
        val snoreMinutes = events.filter { it.kind == Kind.SNORE }.map { (it.atMs - startMs) / 60_000L }.toSet().size
        return Night(
            startMs = startMs, endMs = endMs,
            coughs = coughs.size,
            snoreMinutes = snoreMinutes,
            noises = events.count { it.kind == Kind.NOISE },
            settledAtMs = settledAt(startMs, endMs, events),
            heardMinutes = (heardMs / 60_000L).toInt(),
            coughMinutes = coughs.map { ((it.atMs - startMs) / 60_000L).toInt() }.distinct().take(300),
            minuteLevels = minuteLevels.take(MAX_HOURS * 60),
            countedCoughs = tracking.coughs, countedSnoring = tracking.snoring,
            snores = events.count { it.kind == Kind.SNORE },
            wheezes = events.count { it.kind == Kind.WHEEZE },
            countedWheezing = tracking.wheezing,
            clips = clips.filter { tracking.keeps(it.kind) }.takeLast(MAX_CLIPS)
        )
    }

    /** One night's summary: counts and a loudness line, never audio. */
    data class Night(
        val startMs: Long, val endMs: Long,
        val coughs: Int, val snoreMinutes: Int, val noises: Int,
        val settledAtMs: Long?, val heardMinutes: Int,
        val coughMinutes: List<Int> = emptyList(),
        val minuteLevels: List<Int> = emptyList(),
        /** False when the person had this switched off that night (so 0 means "not counted", not "none"). */
        val countedCoughs: Boolean = true,
        val countedSnoring: Boolean = true,
        /** Snore count as separate stretches (distinct from snoreMinutes, the minutes any snoring was heard). */
        val snores: Int = 0,
        /** Wheezes counted. Stays 0 while wheeze detection is being calibrated. */
        val wheezes: Int = 0,
        val countedWheezing: Boolean = false,
        /** Short audio clips saved on the phone for this night, if the person turned saving on. */
        val clips: List<Clip> = emptyList(),
    ) {
        val minutes: Int get() = ((endMs - startMs) / 60_000L).toInt().coerceAtLeast(0)
    }

    // ── Keeping the nights ──────────────────────────────────────────────────

    const val MAX_NIGHTS = 60
    /** Most saved clips kept across all nights; the oldest files are deleted first. */
    const val MAX_CLIPS = 60
    /** Nights shorter than this (a test, a mistaken start) aren't kept. */
    const val MIN_MINUTES = 60

    fun serialize(nights: List<Night>): String = JSONArray().also { a ->
        nights.takeLast(MAX_NIGHTS).forEach { n ->
            a.put(JSONObject().put("s", n.startMs).put("e", n.endMs).put("c", n.coughs).put("sn", n.snoreMinutes).put("n", n.noises)
                .put("st", n.settledAtMs ?: 0L).put("h", n.heardMinutes)
                .put("cm", JSONArray(n.coughMinutes)).put("ml", JSONArray(n.minuteLevels))
                .put("tc", n.countedCoughs).put("ts", n.countedSnoring)
                .put("se", n.snores).put("we", n.wheezes).put("tw", n.countedWheezing)
                .put("cl", JSONArray().also { ca -> n.clips.forEach { c -> ca.put(JSONObject().put("k", c.kind.name).put("a", c.atMs).put("p", c.path)) } }))
        }
    }.toString()

    fun parse(raw: String?): List<Night> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX_NIGHTS)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val s = o.optLong("s"); val e = o.optLong("e")
            if (s <= 0 || e <= s) return@mapNotNull null
            fun ints(k: String, cap: Int) = o.optJSONArray(k)?.let { arr -> (0 until minOf(arr.length(), cap)).map { arr.optInt(it) } } ?: emptyList()
            val clips = o.optJSONArray("cl")?.let { arr ->
                (0 until minOf(arr.length(), MAX_CLIPS)).mapNotNull { k ->
                    val co = arr.optJSONObject(k) ?: return@mapNotNull null
                    val path = co.optString("p").takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val kind = runCatching { Kind.valueOf(co.optString("k")) }.getOrNull() ?: return@mapNotNull null
                    Clip(kind, co.optLong("a"), path)
                }
            } ?: emptyList()
            Night(s, e, o.optInt("c").coerceAtLeast(0), o.optInt("sn").coerceAtLeast(0), o.optInt("n").coerceAtLeast(0),
                o.optLong("st").takeIf { it > 0 }, o.optInt("h").coerceAtLeast(0), ints("cm", 300), ints("ml", MAX_HOURS * 60).map { it.coerceIn(0, 60) },
                o.optBoolean("tc", true), o.optBoolean("ts", true),
                o.optInt("se").coerceAtLeast(0), o.optInt("we").coerceAtLeast(0), o.optBoolean("tw", false), clips)
        }.sortedBy { it.startMs }
    } catch (_: Exception) { emptyList() }

    // ── What it means ───────────────────────────────────────────────────────

    data class Notes(val lines: List<String>, val seeDoctor: String?)

    /**
     * Plain observations about the latest night against the ones before it. The doctor line is the general advice
     * health services give (a cough lasting three weeks, loud snoring most nights); it never names a condition.
     */
    fun notes(nights: List<Night>): Notes {
        val last = nights.lastOrNull() ?: return Notes(emptyList(), null)
        val before = nights.dropLast(1).takeLast(14)
        val lines = ArrayList<String>()
        // Compare only with nights that counted the same thing.
        val coughBefore = before.filter { it.countedCoughs }
        val snoreBefore = before.filter { it.countedSnoring }
        if (last.countedCoughs && coughBefore.size >= 3) {
            val usualCough = coughBefore.map { it.coughs }.sorted()[coughBefore.size / 2]
            if (last.coughs >= 5 && last.coughs >= usualCough * 2 + 3) lines += "You coughed more than usual last night (${last.coughs} times; usually about $usualCough)."
            else if (last.coughs + 3 <= usualCough) lines += "Fewer coughs than usual last night."
        }
        if (last.countedSnoring && snoreBefore.size >= 3) {
            val usualSnore = snoreBefore.map { it.snoreMinutes }.sorted()[snoreBefore.size / 2]
            if (last.snoreMinutes >= usualSnore + 30) lines += "More snoring than usual (about ${last.snoreMinutes} minutes)."
        }
        val recent = nights.takeLast(21)
        val coughStreak = recent.reversed().takeWhile { it.countedCoughs && it.coughs >= 5 }.size
        val loudSnoreNights = nights.takeLast(7).count { it.countedSnoring && it.snoreMinutes >= 60 }
        val doctor = when {
            coughStreak >= 21 -> "You've coughed through the night for three weeks. A cough that lasts more than three weeks is worth checking with a doctor."
            loudSnoreNights >= 5 && nights.size >= 7 -> "You've snored for an hour or more on most nights this week. Regular loud snoring, especially with gasping or daytime sleepiness, is worth mentioning to a doctor."
            else -> null
        }
        return Notes(lines, doctor)
    }
}
