package com.holysteps.app.data

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// A treadmill session, from live Bluetooth/Wi-Fi readings or typed in, turned into the app's normal indoor WalkRecord (the
// same history, statistics and step-goal logic as every other walk). Pure Kotlin, unit-tested on the JVM.
// ═════════════════════════════════════════════════════════════════════════════

/** What the live readout shows. Null means the machine has not said. */
data class TreadmillLive(
    val elapsedSec: Int = 0, val distanceM: Int = 0, val speedKmh: Double? = null, val inclinePct: Double? = null,
    val heartRate: Int? = null, val kcal: Int = 0, val steps: Int = 0, val maxSpeedKmh: Double = 0.0, val avgHeartRate: Int? = null
)

object TreadmillMath {
    /** The step rate at which this person's stride (from height or learned) works out to [kmh]; the app's own stride logic. */
    fun cadenceFor(body: WalkBody, kmh: Double): Int =
        (40..200).minByOrNull { abs(body.kmhAt(it) - kmh) } ?: 100

    /** Steps for [distanceM] covered at an average [kmh], for stats only: labeled "estimated" wherever it is shown. */
    fun estimateSteps(distanceM: Double, kmh: Double, body: WalkBody): Int {
        if (distanceM <= 0.0) return 0
        val step = body.stepM(cadenceFor(body, kmh.coerceAtLeast(1.0))).coerceAtLeast(0.2)
        return (distanceM / step).roundToInt()
    }

    fun kcalPerSecond(kmh: Double, body: WalkBody): Double {
        val met = WalkEnergy.met(kmh, running = kmh >= 8.0, treadmill = true)
        return WalkEnergy.activeKcal(met, body.kg, 1.0)
    }
}

class TreadmillTracker(private val body: WalkBody, val startMs: Long) {
    companion object { const val MAX_GAP_MS = 10_000L }

    private var lastMs = startMs
    private var lastSpeed: Double? = null
    private var activeMs = 0.0
    // The machine's own clock and odometer: reset-safe (only forward steps count; a drop is a new baseline).
    private var tmElapsedBase = 0; private var tmElapsedLast: Int? = null
    private var tmDistLast: Int? = null; private var tmDistSum = 0
    private var speedDistM = 0.0
    private var tmKcalLast: Int? = null; private var tmKcalSum = 0; private var estKcal = 0.0
    private val band = DoubleArray(PaceBand.entries.size)
    private var stillMs = 0.0
    private var maxSpeed = 0.0
    private var inclineWeighted = 0.0; private var inclineMs = 0.0
    private var hrSum = 0.0; private var hrN = 0; private var hrMax = 0; private var lastHr: Int? = null
    private var lastIncline: Double? = null
    var lastReadingMs: Long = startMs; private set
    var seen = false; private set

    @Synchronized fun onHeartRate(tMs: Long, bpm: Int) {
        if (bpm !in 30..230) return
        lastHr = bpm; hrSum += bpm; hrN++; hrMax = max(hrMax, bpm)
    }

    @Synchronized fun onReading(tMs: Long, r: TreadmillReading) {
        seen = true
        val dt = (tMs - lastMs).coerceAtLeast(0L)
        val gap = dt > MAX_GAP_MS
        val prevSpeed = lastSpeed
        val speed = r.speedKmh ?: r.avgSpeedKmh ?: prevSpeed
        if (!gap && prevSpeed != null) {
            val s = prevSpeed
            if (s >= 0.8) {
                val b = PaceBand.fromKmh(s).ordinal; band[b] += dt / 1000.0
                activeMs += dt
                speedDistM += s / 3.6 * dt / 1000.0
                estKcal += TreadmillMath.kcalPerSecond(s, body) * dt / 1000.0
                lastIncline?.let { inclineWeighted += it * dt; inclineMs += dt.toDouble() }
            } else stillMs += dt
        }
        lastMs = tMs; lastReadingMs = tMs
        if (speed != null) { lastSpeed = speed; maxSpeed = max(maxSpeed, speed.coerceAtMost(30.0)) }
        r.inclinePct?.let { lastIncline = it }
        r.heartRate?.let { onHeartRate(tMs, it) }
        r.elapsedSec?.let { e ->
            val l = tmElapsedLast
            if (l != null && e < l) tmElapsedBase += l
            tmElapsedLast = e
        }
        r.distanceM?.let { d ->
            val l = tmDistLast
            if (l != null && d >= l) tmDistSum += d - l
            tmDistLast = d
        }
        r.energyKcal?.let { k ->
            val l = tmKcalLast
            if (l != null && k >= l) tmKcalSum += k - l
            tmKcalLast = k
        }
    }

    private fun elapsed(): Int = if (tmElapsedLast != null) max(tmElapsedBase + (tmElapsedLast ?: 0), 0).let { v -> if (v == 0) (activeMs / 1000).toInt() else v } else (activeMs / 1000).toInt()
    private fun distance(): Int = if (tmDistLast != null) tmDistSum.coerceAtLeast(0).let { if (it == 0 && speedDistM > 20) speedDistM.roundToInt() else it } else speedDistM.roundToInt()
    private fun kcal(): Int = if (tmKcalLast != null && tmKcalSum > 0) tmKcalSum else estKcal.roundToInt()
    private fun avgKmh(): Double { val s = elapsed(); return if (s > 0) distance() / s.toDouble() * 3.6 else 0.0 }

    @Synchronized fun live(): TreadmillLive {
        val d = distance()
        return TreadmillLive(
            elapsedSec = elapsed(), distanceM = d, speedKmh = lastSpeed, inclinePct = lastIncline, heartRate = lastHr, kcal = kcal(),
            steps = TreadmillMath.estimateSteps(d.toDouble(), avgKmh(), body), maxSpeedKmh = maxSpeed,
            avgHeartRate = if (hrN > 0) (hrSum / hrN).roundToInt() else null
        )
    }

    /** The finished session as a normal indoor walk. Null when nothing worth keeping was recorded (under 30 s or 10 m). */
    @Synchronized fun toRecord(id: String, endMs: Long): WalkRecord? {
        val sec = elapsed(); val d = distance()
        if (sec < 30 || d < 10) return null
        return TreadmillRecords.build(id, startMs, endMs, sec, d, avgKmh(), kcal(), band.map { it.roundToInt() }, stillMs.roundToInt() / 1000, body)
    }
}

object TreadmillRecords {
    fun build(id: String, startMs: Long, endMs: Long, activeSec: Int, distanceM: Int, avgKmh: Double, kcal: Int, bandSec: List<Int>, stillSec: Int, body: WalkBody): WalkRecord =
        WalkRecord(
            id = id, startMs = startMs, endMs = max(endMs, startMs), venue = WalkVenue.INDOOR, planId = FREE_WALK.id,
            activeSec = activeSec, stillSec = stillSec, distanceM = distanceM,
            steps = TreadmillMath.estimateSteps(distanceM.toDouble(), avgKmh, body),
            bandSec = bandSec, avgKmh = avgKmh, adherence = null, warmUpDone = null, coolDownDone = null,
            kcal = kcal, hasRoute = false, aiCheck = "", auto = false
        )

    /** The same id every time for the same Health Connect workout, so importing it twice replaces rather than duplicates. */
    fun importId(key: String): String =
        "hc" + java.security.MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(12).joinToString("") { "%02x".format(it.toInt() and 0xFF) }

    /**
     * A workout another app wrote to Health Connect. Needs a distance, or steps to work a distance out from; with neither the
     * app has nothing to show for it and returns null.
     */
    fun fromImport(key: String, startMs: Long, endMs: Long, distanceM: Int?, steps: Int?, body: WalkBody): WalkRecord? {
        val sec = ((endMs - startMs) / 1000L).toInt().coerceIn(0, 12 * 3600)
        if (sec < 60) return null
        val dist = distanceM?.takeIf { it > 10 } ?: steps?.takeIf { it > 20 }?.let { (it * body.strideM).roundToInt() } ?: return null
        val kmh = dist / sec.toDouble() * 3.6
        if (kmh > 30) return null
        val band = IntArray(PaceBand.entries.size).also { it[PaceBand.fromKmh(kmh).ordinal] = sec }.toList()
        val kcal = WalkEnergy.activeKcal(WalkEnergy.met(kmh, running = kmh >= 8.0, treadmill = true), body.kg, sec.toDouble()).roundToInt()
        val r = build(importId(key), startMs, endMs, sec, dist, kmh, kcal, band, 0, body)
        return if (steps != null && steps > 20) r.copy(steps = steps) else r
    }

    /**
     * A session typed in: [minutes] at [speedKmh], with [distanceM] if given (else speed times time). Speed, incline and time
     * are kept to sane limits so a typo cannot write a 400 km walk. Null when there is nothing to save.
     */
    fun fromTyped(id: String, endMs: Long, minutes: Int, speedKmh: Double, inclinePct: Double, distanceM: Int?, body: WalkBody): WalkRecord? {
        val m = minutes.coerceIn(0, 600)
        if (m < 1) return null
        val dist = (distanceM?.takeIf { it in 1..200_000 } ?: (speedKmh.coerceIn(0.0, 30.0) * 1000.0 * m / 60.0).roundToInt())
        if (dist < 10) return null
        val sec = m * 60
        val kmh = dist / sec.toDouble() * 3.6
        val band = IntArray(PaceBand.entries.size).also { it[PaceBand.fromKmh(kmh).ordinal] = sec }.toList()
        val incl = inclinePct.coerceIn(0.0, 30.0)
        val met = WalkEnergy.met(kmh, running = kmh >= 8.0, treadmill = true) + incl * 0.1   // a small lift for incline: about 0.1 MET per percent
        val kcal = WalkEnergy.activeKcal(met, body.kg, sec.toDouble()).roundToInt()
        return build(id, endMs - sec * 1000L, endMs, sec, dist, kmh, kcal, band, 0, body)
    }
}

/** Parses what a person types in a number box; a comma counts as a decimal point. Null when not a number. */
fun parseTypedNumber(s: String): Double? = s.trim().replace(',', '.').toDoubleOrNull()?.takeIf { !it.isNaN() && !it.isInfinite() && it >= 0 }
