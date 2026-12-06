package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Breathing pace from the motion sensor: lie back with the phone resting on your chest or belly, and each breath
 * tilts it a little. The tilt is reduced to the direction it moves most, smoothed, and its rises counted.
 */
object BreathPace {
    const val SECONDS = 60
    const val RATE_HZ = 25.0
    /** Slow breathing that calms the body: about six a minute. */
    const val CALM_TARGET = 6

    data class Sample(val tMs: Long, val x: Float, val y: Float, val z: Float)

    sealed class Result {
        data class Reading(val perMinute: Double, val breaths: Int, val regularity: Float) : Result()
        data class Failed(val reason: String) : Result()
    }

    /** Evenly spaced samples (linear interpolation), so the counting works the same on every phone. */
    fun resample(s: List<Sample>): List<DoubleArray> {
        if (s.size < 2) return emptyList()
        val step = 1000.0 / RATE_HZ
        val out = ArrayList<DoubleArray>()
        var j = 0
        var t = s.first().tMs.toDouble()
        while (t <= s.last().tMs) {
            while (j < s.size - 2 && s[j + 1].tMs < t) j++
            val a = s[j]; val b = s[j + 1]
            val span = (b.tMs - a.tMs).toDouble()
            val f = if (span <= 0) 0.0 else ((t - a.tMs) / span).coerceIn(0.0, 1.0)
            out += doubleArrayOf(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f, a.z + (b.z - a.z) * f)
            t += step
        }
        return out
    }

    private fun movingAverage(x: DoubleArray, w: Int): DoubleArray {
        val out = DoubleArray(x.size); var sum = 0.0
        for (i in x.indices) { sum += x[i]; if (i >= w) sum -= x[i - w]; out[i] = sum / minOf(i + 1, w) }
        val half = w / 2
        return DoubleArray(x.size) { out[(it + half).coerceAtMost(x.size - 1)] }
    }

    /** The direction the phone moves most (the main axis of the 3-D wobble), by power iteration. */
    private fun mainAxis(v: List<DoubleArray>, mean: DoubleArray): DoubleArray {
        val c = Array(3) { DoubleArray(3) }
        v.forEach { p -> for (i in 0..2) for (k in 0..2) c[i][k] += (p[i] - mean[i]) * (p[k] - mean[k]) }
        var a = doubleArrayOf(1.0, 1.0, 1.0)
        repeat(30) {
            val n = DoubleArray(3) { i -> (0..2).sumOf { k -> c[i][k] * a[k] } }
            val len = sqrt(n.sumOf { it * it }).takeIf { it > 1e-12 } ?: return a
            a = DoubleArray(3) { n[it] / len }
        }
        return a
    }

    fun analyze(samples: List<Sample>): Result {
        val v = resample(samples)
        if (v.size < RATE_HZ * 30) return Result.Failed("The reading was too short. Lie still for the whole minute.")
        val mean = DoubleArray(3) { i -> v.sumOf { it[i] } / v.size }
        val axis = mainAxis(v, mean)
        val raw = DoubleArray(v.size) { i -> (0..2).sumOf { k -> (v[i][k] - mean[k]) * axis[k] } }
        // Breaths are slow (2–15 s): smooth over 0.8 s, and take away drift over 12 s.
        val smooth = movingAverage(raw, (RATE_HZ * 0.8).toInt())
        val trend = movingAverage(smooth, (RATE_HZ * 12).toInt())
        val y = DoubleArray(v.size) { smooth[it] - trend[it] }
        val sd = sqrt(y.sumOf { it * it } / y.size)
        if (sd < 0.004) return Result.Failed("No breathing movement came through. Rest the phone flat on your chest or belly, screen up.")
        if (sd > 0.6) return Result.Failed("Too much movement. Lie back, rest the phone on your chest and keep still.")
        // Count rises through the middle, with a dead band so small wobbles don't count twice.
        val band = 0.3 * sd
        val minGap = (RATE_HZ * 1.5).toInt()     // 40 breaths a minute at most
        val rises = ArrayList<Int>()
        var low = false
        for (i in y.indices) {
            if (y[i] < -band) low = true
            else if (low && y[i] > band) {
                if (rises.isEmpty() || i - rises.last() >= minGap) rises += i
                low = false
            }
        }
        if (rises.size < 3) return Result.Failed("Too few breaths came through. Rest the phone on your chest and breathe normally.")
        val gaps = (1 until rises.size).map { (rises[it] - rises[it - 1]) / RATE_HZ }
        val avg = gaps.average()
        val perMinute = 60.0 / avg
        if (perMinute !in 3.0..40.0) return Result.Failed("That reading didn't look right. Please try again, lying still.")
        val spread = sqrt(gaps.sumOf { (it - avg) * (it - avg) } / gaps.size) / avg
        return Result.Reading((perMinute * 10).roundToInt() / 10.0, rises.size, (1f - spread.toFloat()).coerceIn(0f, 1f))
    }

    fun words(perMinute: Double): String = when {
        perMinute <= 8 -> "Slow and deep: the pace that calms your body most."
        perMinute <= 12 -> "Relaxed and steady."
        perMinute <= 20 -> "A normal resting pace. Slowing down to about six a minute for a few minutes can calm you further."
        else -> "Quick and shallow. A few minutes of slow breathing can help you settle."
    }

    data class Reading(val atMs: Long, val perMinute: Double)

    const val MAX = 120
    fun serialize(list: List<Reading>): String = JSONArray().also { a ->
        list.takeLast(MAX).forEach { a.put(JSONObject().put("t", it.atMs).put("r", it.perMinute)) }
    }.toString()

    fun parse(raw: String?): List<Reading> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val r = o.optDouble("r"); if (r.isNaN() || r !in 3.0..40.0) null else Reading(o.optLong("t"), r)
        }.sortedBy { it.atMs }
    } catch (_: Exception) { emptyList() }

    /** Average resting pace this week against the week before, when both have readings. */
    fun weekChange(list: List<Reading>, nowMs: Long): Pair<Double, Double>? {
        val w = 7 * 86_400_000L
        val now = list.filter { nowMs - it.atMs in 0..w }.map { it.perMinute }
        val prev = list.filter { nowMs - it.atMs in (w + 1)..(2 * w) }.map { it.perMinute }
        return if (now.isEmpty() || prev.isEmpty()) null else now.average() to prev.average()
    }

}
