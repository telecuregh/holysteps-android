package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Sleep sounds overnight: the phone's microphone listens on the nightstand and counts coughs, snoring, sleep
 * talking and loud noises. Each tenth of a second becomes three numbers (loudness, how "hissy" it is, and how much is
 * low rumble) in memory; the audio itself is dropped right away. Kept per night: counts, a loudness line per minute and
 * a short event log (time, kind, duration, how loud). Only if the person turns saving on (off by default) are a few
 * seconds of audio around each cough or snore also kept, on the phone only (see SleepSoundStore). Nothing is uploaded.
 *
 * How it decides, like the established sleep-sound apps: a sound counts only when it rises clearly above an adaptive
 * noise floor (the room's own fan/air hum, which the floor follows), lasts long enough to be more than a click, and has
 * the shape of the kind it's counted as.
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

    /** Order matters only for new values being added at the end (kinds are stored by name). */
    enum class Kind { COUGH, SNORE, WHEEZE, NOISE, TALK, LOUD }

    /** Over the noise floor needed to open an event, and to keep it going. */
    const val OPEN_DB = 10.0
    const val HOLD_DB = 6.0
    /** A noise this far over the floor (a door, a dog, a car alarm) is logged as a loud noise, not just counted. */
    const val LOUD_DB = 25.0
    /** Shorter than this, a sound is a click and isn't counted at all. */
    const val MIN_EVENT_MS = 200
    /** Speech pieces closer than this belong to the same bit of talking. */
    const val TALK_JOIN_MS = 1_500L
    /** Talking shorter than this in total (a murmur, a sigh) counts as a noise. */
    const val TALK_MIN_MS = 1_000

    fun noiseKind(peakOverFloorDb: Double) = if (peakOverFloorDb >= LOUD_DB) Kind.LOUD else Kind.NOISE

    /** A cough lasts this long at most (whole event, from rising over the floor to fading back). */
    const val COUGH_MAX_MS = 1_000
    /** A cough reaches its loudest within this time of starting: a sudden burst. */
    const val COUGH_ATTACK_MS = 200
    const val COUGH_PEAK_DB = 15.0
    /**
     * A cough's average zero-crossing rate is at least this. Snoring is only ever below it (see snoreLike), so the
     * two shapes can't overlap.
     */
    const val COUGH_MIN_ZCR = 0.10

    /**
     * Whether a finished sound event is a cough, from its time-domain shape only: how long the whole event lasted
     * (it ends when the sound fades, so its length varies), how fast it rose to its peak, how loud the peak was, and
     * its zero-crossing rate.
     *
     * Patent design-around P3 (Hyfe US 12,004,851, audit report 11 §3.5): the cough decision never looks at how the
     * sound's energy is spread across frequencies (the "share below 500 Hz" test it used to have is gone), and it
     * never cuts a fixed-length snippet to classify. Don't add a spectral, spectrogram or learned cough classifier
     * without a new patent check. Nights saved before the change keep their counts; the rule applies to new nights.
     */
    fun isCough(durationMs: Int, attackMs: Int, peakOverFloorDb: Double, zcr: Double): Boolean =
        durationMs in 100..COUGH_MAX_MS && attackMs <= COUGH_ATTACK_MS && peakOverFloorDb >= COUGH_PEAK_DB && zcr >= COUGH_MIN_ZCR

    /** One detected sound. [floorDb] is the room's level (dBFS) at the time; [peakOverFloorDb] how far above it it rose. */
    data class Event(val kind: Kind, val atMs: Long, val durationMs: Int, val peakOverFloorDb: Double, val floorDb: Double = 0.0)

    /** A few seconds of saved audio for one detected sound, kept on the phone so the person can play it back. */
    data class Clip(val kind: Kind, val atMs: Long, val path: String)

    /**
     * What the person chose to count. Something switched off isn't counted at all, not even as "other sounds".
     * Wheezing is listened for but not yet counted (it's being calibrated against real wheeze recordings), so it
     * stays off until that's ready. Whether sound is saved as short clips is a separate choice (see SleepSoundStore).
     */
    data class Tracking(val coughs: Boolean = true, val snoring: Boolean = true, val wheezing: Boolean = false, val talking: Boolean = true) {
        fun keeps(k: Kind) = when (k) {
            Kind.COUGH -> coughs; Kind.SNORE -> snoring; Kind.WHEEZE -> wheezing; Kind.TALK -> talking
            Kind.NOISE, Kind.LOUD -> true
        }
    }

    /**
     * Listens frame by frame. Loud stretches stand out from a slowly rising noise floor; each one is sorted by its
     * shape: a cough is short, sudden and hissy (see [isCough]); a snore is low and comes back in a rhythm every few seconds;
     * talking is mid-pitched, rises and falls with syllables, and runs on for a second or more; anything else is a
     * noise (a loud one when it is far above the floor). Frames heard while the app's own story or prayer is speaking
     * are skipped, and so are the gaps when the listener rests to save battery ([pause]).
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
        private var evSwing = 0.0
        private var evPrevDb = Double.NaN
        private var evFloor = 0.0
        private var below = 0
        private var pendingTalk: Event? = null
        private var lastSnoreCandidateMs = -1L
        private var pendingSnore: Event? = null
        val events = ArrayList<Event>()
        /** The loudest tenth of a second in each minute, in dB over the floor (0 when quiet). */
        val minuteLevels = ArrayList<Int>()
        var lastMs = startMs; private set
        var heardFrames = 0L; private set
        /** When the last sound of any kind ended (or [startMs]); the battery saver listens fully again after one. */
        var lastEventEndMs = startMs; private set
        /** The current noise floor in dBFS (NaN before the first frame). */
        val floorDb: Double get() = floor

        /** Listening stops for a while (battery saver): close any open sound so it isn't stretched across the gap. */
        fun pause(tMs: Long) { lastMs = tMs; if (inEvent) endEvent() }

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
                pendingTalk?.let { if (tMs - (it.atMs + it.durationMs) > TALK_JOIN_MS) flushTalk() }
                if (over >= OPEN_DB) {
                    inEvent = true; evStart = tMs; evFrames = 0; evPeak = -200.0; evPeakFrame = 0; evZcr = 0.0; evLow = 0.0; below = 0
                    evSwing = 0.0; evPrevDb = Double.NaN; evFloor = floor
                } else {
                    // The floor follows quiet down at once, and rises slowly (about 6 dB a minute) with a fan or rain.
                    floor = if (f.db < floor) f.db else floor + 0.01
                    return
                }
            }
            if (over >= HOLD_DB) {
                below = 0
                evFrames++
                if (over > evPeak) { evPeak = over; evPeakFrame = evFrames }
                evZcr += f.zcr; evLow += f.lowRatio
                if (!evPrevDb.isNaN()) evSwing += abs(f.db - evPrevDb)
                evPrevDb = f.db
                if (evFrames * FRAME_MS >= 8_000) endEvent()       // a long sound: close it so the floor can catch up
            } else if (++below >= 2) endEvent()
        }

        private fun endEvent() {
            inEvent = false
            if (evFrames == 0) return
            lastEventEndMs = lastMs
            val dur = evFrames * FRAME_MS
            val zcr = evZcr / evFrames; val low = evLow / evFrames
            val attackMs = (evPeakFrame - 1) * FRAME_MS
            // Average change in loudness from one tenth of a second to the next: speech rises and falls with
            // syllables (several dB), while a fan, rain or a passing car changes smoothly.
            val swing = if (evFrames > 1) evSwing / (evFrames - 1) else 0.0
            val cough = isCough(dur, attackMs, evPeak, zcr)
            val snoreLike = !cough && dur in 300..3000 && low >= 0.6 && zcr < 0.1
            val speechy = !cough && !snoreLike && dur in 300..8_000 && low in 0.2..0.75 && zcr in 0.03..0.3 && swing >= 2.5
            if (!speechy) flushTalk()
            when {
                cough -> events += Event(Kind.COUGH, evStart, dur, evPeak, evFloor)
                speechy -> {
                    val p = pendingTalk
                    pendingTalk = if (p != null && evStart - (p.atMs + p.durationMs) <= TALK_JOIN_MS)
                        p.copy(durationMs = (evStart + dur - p.atMs).toInt(), peakOverFloorDb = max(p.peakOverFloorDb, evPeak))
                    else { flushTalk(); Event(Kind.TALK, evStart, dur, evPeak, evFloor) }
                }
                dur < MIN_EVENT_MS && evPeak < LOUD_DB -> Unit      // a click or a tap: not worth counting
                snoreLike -> {
                    val gap = if (lastSnoreCandidateMs < 0) -1L else evStart - lastSnoreCandidateMs
                    val rhythmic = gap in 1_500L..10_000L
                    if (rhythmic) {
                        pendingSnore?.let { events += it.copy(kind = Kind.SNORE) }
                        pendingSnore = null
                        events += Event(Kind.SNORE, evStart, dur, evPeak, evFloor)
                    } else {
                        pendingSnore?.let { events += it.copy(kind = noiseKind(it.peakOverFloorDb)) }
                        pendingSnore = Event(Kind.NOISE, evStart, dur, evPeak, evFloor)
                    }
                    lastSnoreCandidateMs = evStart
                }
                else -> events += Event(noiseKind(evPeak), evStart, dur, evPeak, evFloor)
            }
        }

        /** Talking that has stopped is counted as talking if it went on long enough, else as a noise. */
        private fun flushTalk() {
            val p = pendingTalk ?: return
            pendingTalk = null
            events += if (p.durationMs >= TALK_MIN_MS) p else p.copy(kind = noiseKind(p.peakOverFloorDb))
        }

        fun finish(endMs: Long = lastMs, clips: List<Clip> = emptyList()): Night {
            if (inEvent) endEvent()
            flushTalk()
            pendingSnore?.let { events += it.copy(kind = noiseKind(it.peakOverFloorDb)) }
            pendingSnore = null
            return summarize(startMs, endMs, events, minuteLevels, heardFrames * FRAME_MS, tracking, clips)
        }
    }

    // ── Battery saver ───────────────────────────────────────────────────────

    /** Always listen fully for this long after starting (falling asleep is when most sounds happen). */
    const val SAVER_GRACE_MS = 30 * 60_000L
    /** On battery, after this long with no sound at all, listen in short windows instead of all the time. */
    const val SAVER_AFTER_QUIET_MS = 10 * 60_000L
    const val SAVER_PERIOD_MS = 60_000L
    const val SAVER_ON_MS = 30_000L

    /**
     * Whether the microphone should be listening at [nowMs]. Plugged in: always. On battery: always for the first
     * half hour and within ten minutes of the last sound; otherwise half of each minute, which halves the microphone
     * and processing time on a quiet night, and full listening comes straight back with the first sound heard.
     */
    fun listenNow(nowMs: Long, startMs: Long, lastSoundMs: Long, charging: Boolean): Boolean {
        if (charging) return true
        if (nowMs - startMs < SAVER_GRACE_MS) return true
        if (nowMs - lastSoundMs < SAVER_AFTER_QUIET_MS) return true
        return Math.floorMod(nowMs - startMs, SAVER_PERIOD_MS) < SAVER_ON_MS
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
            noises = events.count { it.kind == Kind.NOISE || it.kind == Kind.LOUD },
            settledAtMs = settledAt(startMs, endMs, events),
            heardMinutes = (heardMs / 60_000L).toInt(),
            coughMinutes = coughs.map { ((it.atMs - startMs) / 60_000L).toInt() }.distinct().take(300),
            minuteLevels = minuteLevels.take(MAX_HOURS * 60),
            countedCoughs = tracking.coughs, countedSnoring = tracking.snoring,
            snores = events.count { it.kind == Kind.SNORE },
            wheezes = events.count { it.kind == Kind.WHEEZE },
            countedWheezing = tracking.wheezing,
            clips = clips.filter { tracking.keeps(it.kind) }.takeLast(MAX_CLIPS),
            talks = events.count { it.kind == Kind.TALK },
            loudNoises = events.count { it.kind == Kind.LOUD },
            countedTalking = tracking.talking,
            log = eventLog(events),
        )
    }

    /** Most entries kept in one night's event log. */
    const val MAX_LOG = 200
    /** Snores closer together than this are one stretch of snoring in the log. */
    const val SNORE_JOIN_MS = 60_000L

    /**
     * The night's event log for the morning summary: coughs, talking, loud noises and wheezes one by one, snoring as
     * stretches (a snore every few seconds for an hour is one line, not a thousand), small noises left out (they're
     * only counted). Levels are rounded to whole dB. Chronological; past [MAX_LOG], the loudest are kept.
     */
    fun eventLog(events: List<Event>): List<Event> {
        val out = ArrayList<Event>()
        var snore: Event? = null
        for (e in events.sortedBy { it.atMs }) {
            when (e.kind) {
                Kind.NOISE -> Unit
                Kind.SNORE -> {
                    val s = snore
                    snore = if (s != null && e.atMs - (s.atMs + s.durationMs) <= SNORE_JOIN_MS)
                        s.copy(durationMs = (e.atMs + e.durationMs - s.atMs).toInt(), peakOverFloorDb = max(s.peakOverFloorDb, e.peakOverFloorDb))
                    else { s?.let { out += it }; e }
                }
                else -> out += e
            }
        }
        snore?.let { out += it }
        val rounded = out.map { it.copy(peakOverFloorDb = Math.round(it.peakOverFloorDb).toDouble(), floorDb = Math.round(it.floorDb).toDouble()) }
        return if (rounded.size <= MAX_LOG) rounded.sortedBy { it.atMs }
        else rounded.sortedByDescending { it.peakOverFloorDb }.take(MAX_LOG).sortedBy { it.atMs }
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
        /** Sleep talking counted (stretches of a second or more). */
        val talks: Int = 0,
        /** Of [noises], the loud ones (far above the room's level). */
        val loudNoises: Int = 0,
        val countedTalking: Boolean = true,
        /** Time, kind, duration and level of each sound worth listing (see [eventLog]). Never audio. */
        val log: List<Event> = emptyList(),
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
                .put("cl", JSONArray().also { ca -> n.clips.forEach { c -> ca.put(JSONObject().put("k", c.kind.name).put("a", c.atMs).put("p", c.path)) } })
                .put("tk", n.talks).put("ld", n.loudNoises).put("tt", n.countedTalking)
                // Each entry: [kind, ms after start, duration ms, dB over floor, floor dBFS].
                .put("lg", JSONArray().also { la -> n.log.take(MAX_LOG).forEach { e ->
                    la.put(JSONArray().put(e.kind.name).put(e.atMs - n.startMs).put(e.durationMs).put(e.peakOverFloorDb.toInt()).put(e.floorDb.toInt()))
                } }))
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
            val log = o.optJSONArray("lg")?.let { arr ->
                (0 until minOf(arr.length(), MAX_LOG)).mapNotNull { k ->
                    val ea = arr.optJSONArray(k) ?: return@mapNotNull null
                    val kind = runCatching { Kind.valueOf(ea.optString(0)) }.getOrNull() ?: return@mapNotNull null
                    val off = ea.optLong(1, -1L).takeIf { it >= 0 } ?: return@mapNotNull null
                    Event(kind, s + off, ea.optInt(2).coerceIn(0, MAX_HOURS * 3_600_000), ea.optInt(3).coerceIn(0, 120).toDouble(), ea.optInt(4).coerceIn(-120, 0).toDouble())
                }
            } ?: emptyList()
            Night(s, e, o.optInt("c").coerceAtLeast(0), o.optInt("sn").coerceAtLeast(0), o.optInt("n").coerceAtLeast(0),
                o.optLong("st").takeIf { it > 0 }, o.optInt("h").coerceAtLeast(0), ints("cm", 300), ints("ml", MAX_HOURS * 60).map { it.coerceIn(0, 60) },
                o.optBoolean("tc", true), o.optBoolean("ts", true),
                o.optInt("se").coerceAtLeast(0), o.optInt("we").coerceAtLeast(0), o.optBoolean("tw", false), clips,
                o.optInt("tk").coerceAtLeast(0), o.optInt("ld").coerceAtLeast(0), o.optBoolean("tt", true), log)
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
