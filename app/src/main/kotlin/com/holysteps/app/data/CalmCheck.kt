package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

// ═════════════════════════════════════════════════════════════════════════════
// Calm check: heart rate and heart-rate variability from a fingertip on the back camera, with the flash on
// (photoplethysmography: each heartbeat changes how much light the fingertip lets through). Taken before and after
// a prayer, a breathing session or a sleep story, it shows what actually calms you.
//
// For wellness only: not a medical device, no diagnosis. Everything is worked out and kept on the phone.
// Pure: tested in CalmCheckTest with synthetic pulses.
// ═════════════════════════════════════════════════════════════════════════════

object CalmSignal {
    /** Shown wherever the camera reads a pulse or HRV (review M1; Apple 1.4.1, Play health apps policy). */
    const val ACCURACY_NOTE = "Not a medical device; for general wellness only. Camera readings are estimates, and accuracy varies with light, movement and how you hold your finger."

    const val SECONDS = 30
    const val RATE_HZ = 30.0
    /** Frames with less red than this (Cr above neutral) don't have a finger over the lens and flash. */
    const val MIN_RED = 12.0
    const val MIN_LUMA = 35.0

    data class Sample(val tMs: Long, val value: Double)

    sealed class Result {
        data class Reading(val bpm: Int, val rmssdMs: Int, val beats: Int, val quality: Float) : Result()
        data class Failed(val reason: String) : Result()
    }

    /** True when a frame looks like a fingertip pressed over the lit lens (bright and strongly red). */
    fun fingerOn(lumaMean: Double, redMean: Double): Boolean = lumaMean >= MIN_LUMA && redMean >= MIN_RED

    /** Evenly spaced values at [RATE_HZ], linearly interpolated from frames that arrive unevenly. */
    fun resample(samples: List<Sample>): DoubleArray {
        if (samples.size < 2) return DoubleArray(0)
        val s = samples.sortedBy { it.tMs }
        val t0 = s.first().tMs; val t1 = s.last().tMs
        val n = ((t1 - t0) / 1000.0 * RATE_HZ).toInt()
        if (n < 2) return DoubleArray(0)
        val out = DoubleArray(n)
        var j = 0
        for (i in 0 until n) {
            val t = t0 + i * 1000.0 / RATE_HZ
            while (j < s.size - 2 && s[j + 1].tMs < t) j++
            val a = s[j]; val b = s[j + 1]
            val span = (b.tMs - a.tMs).toDouble()
            out[i] = if (span <= 0) a.value else a.value + (b.value - a.value) * ((t - a.tMs) / span).coerceIn(0.0, 1.0)
        }
        return out
    }

    private fun movingAverage(x: DoubleArray, window: Int): DoubleArray {
        val w = window.coerceAtLeast(1)
        val out = DoubleArray(x.size)
        var sum = 0.0
        for (i in x.indices) {
            sum += x[i]
            if (i >= w) sum -= x[i - w]
            out[i] = sum / minOf(i + 1, w)
        }
        // Centre the window (shift back by half) so peaks don't move.
        val half = w / 2
        return DoubleArray(x.size) { i -> out[(i + half).coerceAtMost(x.size - 1)] }
    }

    /**
     * Where the top of a beat really falls, in samples: the camera only sees it every thirtieth of a second, so the top
     * is taken from the curve through the highest sample and its two neighbors rather than from the sample itself.
     * Timing beats to the nearest frame (33 ms) is fine for heart rate but not for variability: it adds 20–30 ms of
     * RMSSD that isn't there, enough to make a stirred-up heart look like a calm one.
     */
    internal fun peakPosition(y: DoubleArray, i: Int): Double {
        if (i <= 0 || i >= y.size - 1) return i.toDouble()
        val a = y[i - 1]; val b = y[i]; val c = y[i + 1]
        val bend = a - 2 * b + c
        return if (bend < 0.0) i + (0.5 * (a - c) / bend).coerceIn(-0.5, 0.5) else i.toDouble()
    }

    /**
     * Heart rate and RMSSD from fingertip brightness. [samples] are the red-channel means of the frames, in time order.
     * Brightness dips as blood arrives with each beat, so beats are the troughs: the signal is detrended, smoothed,
     * flipped and its peaks found, at least a third of a second apart, each timed between frames ([peakPosition]).
     * Beat-to-beat intervals outside 0.33–1.5 s, or more than 25% from the median, are dropped as noise (a moved
     * finger, a missed beat).
     */
    fun analyze(samples: List<Sample>): Result {
        val x = resample(samples)
        if (x.size < RATE_HZ * 15) return Result.Failed("The reading was too short. Hold still for the full 30 seconds.")
        val trend = movingAverage(x, RATE_HZ.toInt())                         // 1 s
        val detrended = DoubleArray(x.size) { x[it] - trend[it] }
        val smooth = movingAverage(detrended, 5)                              // ~0.17 s low-pass
        val y = DoubleArray(smooth.size) { -smooth[it] }
        val mean = y.average()
        val sd = sqrt(y.sumOf { (it - mean) * (it - mean) } / y.size)
        if (sd < 1e-6) return Result.Failed("No pulse could be seen. Cover the camera and flash completely with your fingertip.")
        val minGap = (RATE_HZ / 3.0).toInt()                                  // 180 bpm at most
        // The first and last half second are left out: the averaging windows are incomplete there, which bends the
        // shape of a beat and puts its top in the wrong place.
        val edge = (RATE_HZ / 2.0).toInt()
        val peaks = ArrayList<Int>()
        for (i in edge until y.size - edge) {
            if (y[i] > y[i - 1] && y[i] >= y[i + 1] && y[i] - mean > 0.3 * sd) {
                if (peaks.isNotEmpty() && i - peaks.last() < minGap) {
                    if (y[i] > y[peaks.last()]) peaks[peaks.size - 1] = i
                } else peaks += i
            }
        }
        if (peaks.size < 8) return Result.Failed("Not enough heartbeats came through. Press a little more gently and keep very still.")
        val at = peaks.map { peakPosition(y, it) }
        val ibis = (1 until at.size).map { (at[it] - at[it - 1]) * 1000.0 / RATE_HZ }
        val plausible = ibis.filter { it in 333.0..1500.0 }
        if (plausible.size < 6) return Result.Failed("The pulse was unclear. Keep your finger still and try again.")
        val median = plausible.sorted()[plausible.size / 2]
        val ok = ibis.map { it in 333.0..1500.0 && abs(it - median) <= 0.25 * median }
        val kept = ibis.filterIndexed { i, _ -> ok[i] }
        val quality = kept.size.toFloat() / ibis.size
        if (kept.size < 6 || quality < 0.6f) return Result.Failed("Too much movement to read your pulse. Rest your hand on something and try again.")
        val diffs = (1 until ibis.size).filter { ok[it] && ok[it - 1] }.map { ibis[it] - ibis[it - 1] }
        val rmssd = if (diffs.size >= 3) sqrt(diffs.sumOf { it * it } / diffs.size) else 0.0
        val bpm = (60_000.0 / kept.sorted()[kept.size / 2]).roundToInt()
        if (bpm !in 35..200) return Result.Failed("That reading didn't look right. Please try again.")
        return Result.Reading(bpm, rmssd.roundToInt().coerceIn(0, 300), kept.size + 1, quality)
    }
}

/** One calm check: when, the numbers, and whether it came before or after a session (and which). */
data class CalmReading(val atMs: Long, val bpm: Int, val rmssdMs: Int, val tag: String = TAG_CHECK, val sessionId: String = "") {
    companion object {
        const val TAG_BEFORE = "before"
        const val TAG_AFTER = "after"
        const val TAG_CHECK = "check"
    }
}

/** What a session did: the change from the reading before it to the one after. */
data class CalmChange(val sessionId: String, val beforeBpm: Int, val afterBpm: Int, val beforeRmssd: Int, val afterRmssd: Int, val atMs: Long) {
    val bpmDrop: Int get() = beforeBpm - afterBpm
    val rmssdRise: Int get() = afterRmssd - beforeRmssd
    /** Calmer: the heart slowed by 3+ beats a minute, or its rhythm loosened (RMSSD up 10%+) without speeding up. */
    val calmer: Boolean get() = bpmDrop >= 3 || (beforeRmssd > 0 && rmssdRise >= beforeRmssd * 0.1 && bpmDrop >= 0)
}

object CalmLog {
    const val MAX = 200
    /** An "after" counts for a "before" taken up to this long earlier. */
    const val PAIR_WINDOW_MS = 90 * 60_000L

    fun serialize(list: List<CalmReading>): String = JSONArray().also { a ->
        list.takeLast(MAX).forEach { r ->
            a.put(JSONObject().put("t", r.atMs).put("b", r.bpm).put("h", r.rmssdMs).put("g", r.tag).put("s", r.sessionId))
        }
    }.toString()

    fun parse(raw: String?): List<CalmReading> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val bpm = o.optInt("b"); if (bpm !in 35..200) return@mapNotNull null
            CalmReading(o.optLong("t"), bpm, o.optInt("h").coerceIn(0, 300), o.optString("g", CalmReading.TAG_CHECK), o.optString("s", "").take(80))
        }.sortedBy { it.atMs }
    } catch (_: Exception) { emptyList() }

    /** Before-and-after pairs: each "after" with the latest "before" for the same session in the window before it. */
    fun changes(list: List<CalmReading>): List<CalmChange> {
        val sorted = list.sortedBy { it.atMs }
        val used = HashSet<Long>()
        return sorted.filter { it.tag == CalmReading.TAG_AFTER }.mapNotNull { after ->
            val before = sorted.lastOrNull {
                it.tag == CalmReading.TAG_BEFORE && it.sessionId == after.sessionId && it.atMs < after.atMs &&
                    after.atMs - it.atMs <= PAIR_WINDOW_MS && it.atMs !in used
            } ?: return@mapNotNull null
            used += before.atMs
            CalmChange(after.sessionId, before.bpm, after.bpm, before.rmssdMs, after.rmssdMs, after.atMs)
        }
    }

    /** The latest "before" still waiting for its "after" (to offer the second check when a session ends). */
    fun openBefore(list: List<CalmReading>, sessionId: String, nowMs: Long): CalmReading? {
        val before = list.lastOrNull { it.tag == CalmReading.TAG_BEFORE && it.sessionId == sessionId && nowMs - it.atMs <= PAIR_WINDOW_MS } ?: return null
        return if (list.any { it.tag == CalmReading.TAG_AFTER && it.sessionId == sessionId && it.atMs > before.atMs }) null else before
    }

    data class WhatCalms(val sessionId: String, val avgBpmDrop: Double, val times: Int)

    /** Sessions tried at least twice, by how much they slow the heart on average: what calms you most. */
    fun whatCalmsMost(changes: List<CalmChange>, minTimes: Int = 2): List<WhatCalms> =
        changes.groupBy { it.sessionId }.filter { it.value.size >= minTimes }
            .map { (id, c) -> WhatCalms(id, c.map { it.bpmDrop.toDouble() }.average(), c.size) }
            .sortedByDescending { it.avgBpmDrop }

    /** Resting readings (plain checks and "befores") over the last [days]: the average, for the weekly picture. */
    fun restingAverage(list: List<CalmReading>, nowMs: Long, days: Int = 7): Int? {
        val from = nowMs - days * 86_400_000L
        val r = list.filter { it.atMs >= from && it.tag != CalmReading.TAG_AFTER }
        return if (r.size < 2) null else r.map { it.bpm }.average().roundToInt()
    }
}
