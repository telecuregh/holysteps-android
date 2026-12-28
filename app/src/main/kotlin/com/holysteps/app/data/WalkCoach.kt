package com.holysteps.app.data

import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// ═════════════════════════════════════════════════════════════════════════════
// Walk coach — pace bands, structured plans (warm-up / main / cool-down), and the live tracker.
//
// Everything here is plain Kotlin with the clock passed in, so it is unit-tested without a phone. The Android side
// (WalkForegroundService, the live map screen) only feeds it GPS fixes and step-counter readings.
//
// Where the numbers come from:
//  - Intensity. Moderate starts at 3 METs and vigorous at 6, the lines the health guidelines draw. On the ground that
//    is 4.0 km/h (2.5 mph) and about 7.0 km/h; by step rate it is 100 and 130 steps a minute (the CADENCE-Adults
//    studies; the same two numbers Google Fit goes by). "Brisk" starts at 5.6 km/h (3.5 mph) or 120 steps a minute.
//  - Calories. Active calories, the way phone health apps count "active energy": the MET value for the speed actually
//    walked or run (2024 Adult Compendium of Physical Activities) less the 1 MET the body burns at rest anyway, times
//    body weight and time, and only while the walker is moving on foot. An estimate: it knows nothing of age, sex,
//    fitness, hills or heart rate.
//  - Standing still. No new footsteps for 8 seconds (and not in a vehicle) pauses the walk by itself: the clock stops and
//    no calories are added until the feet move again. GPS speed on its own, with no footsteps, is never walking: a
//    standing phone's position drifts.
//  - Step length. Steps get longer as the pace picks up, so distance worked out from steps follows the step rate, and
//    the walker's own step length is learned from their GPS walks, the way a watch calibrates itself.
//  - "Active minutes" are minutes at moderate pace or above with vigorous minutes counted twice, which is how the
//    150-minutes-a-week guideline (and Google's and Garmin's versions of it) adds them up.
// ═════════════════════════════════════════════════════════════════════════════

enum class WalkVenue(val label: String) {
    OUTDOOR("Outdoor"),
    INDOOR("Indoor / treadmill")
}

/**
 * How hard a walk is right now. Order matters: a higher ordinal is faster. A band is entered at [minKmh] when the
 * speed is measured (GPS), or at [minCadence] steps a minute when only footsteps are known; the two columns describe
 * the same effort for a person of ordinary height.
 */
enum class PaceBand(val label: String, val emoji: String, val minKmh: Double, val minCadence: Int) {
    STROLL("Stroll", "🐢", 0.0, 0),
    EASY("Easy", "🚶", 3.2, 90),
    MODERATE("Moderate", "🚶‍♂️", 4.0, 100),
    BRISK("Brisk", "⚡", 5.6, 120),
    POWER("Power", "🔥", 7.0, 130);

    /** Moderate intensity or harder (3 METs and up): counts toward the 150-minutes-a-week target. */
    val counts: Boolean get() = ordinal >= MODERATE.ordinal

    /** Vigorous intensity (6 METs and up, which running from 4 mph is): each minute counts as two toward the weekly target. */
    val vigorous: Boolean get() = this == POWER

    companion object {
        fun fromKmh(kmh: Double): PaceBand =
            entries.lastOrNull { kmh >= it.minKmh } ?: STROLL

        fun fromCadence(spm: Int): PaceBand =
            entries.lastOrNull { spm >= it.minCadence } ?: STROLL
    }
}

/** Reads [x] off the straight lines joining the points of [table] (sorted by x); flat beyond either end. */
private fun between(table: Array<Pair<Double, Double>>, x: Double): Double {
    if (x.isNaN() || x <= table.first().first) return table.first().second
    for (i in 1 until table.size) {
        val (x1, y1) = table[i]
        if (x <= x1) {
            val (x0, y0) = table[i - 1]
            return y0 + (y1 - y0) * (x - x0) / (x1 - x0)
        }
    }
    return table.last().second
}

/**
 * What walking and running cost in energy, in METs (1 MET is 1 kcal for each kilogram of body weight each hour), on
 * level ground. The values are the 2024 Adult Compendium of Physical Activities' measured averages. The Compendium
 * gives one value for each range of speeds; each is placed at the middle of its range here and the cost between two
 * of them is read off the line joining them, so a small change of pace never makes the calories jump.
 */
object WalkEnergy {
    /** Standing between steps: "standing, fidgeting" in the Compendium (07041). Effort only: a walk's calories add nothing for standing. */
    const val STILL_MET = 1.5

    /** Resting energy, 1 MET, which active calories leave out. */
    const val REST_MET = 1.0

    /** The slowest walking the Compendium lists: strolling, under 2.0 mph (17151). Used when no footsteps can be read. */
    const val STROLL_MET = 2.3

    /**
     * Calories for all-day steps, for each kilogram of body weight and each kilometer: the Compendium's values divided
     * by their speeds come to 0.75–0.81 across ordinary walking paces (3.0 METs at 4.0 km/h, 3.8 at 5.0, 4.8 at 5.9).
     */
    const val KCAL_PER_KG_KM = 0.78

    /** The slowest running the Compendium gives a running cost for: 4.0 mph. */
    const val RUN_MIN_KMH = 6.44

    /** km/h to METs, walking on firm level ground (Compendium 17151–17231). */
    private val WALKING = arrayOf(
        2.41 to 2.3,     // under 2.0 mph, strolling
        3.54 to 2.8,     // 2.0–2.4 mph, slow
        4.02 to 3.0,     // 2.5 mph
        4.99 to 3.8,     // 2.8–3.4 mph, moderate pace
        5.95 to 4.8,     // 3.5–3.9 mph, brisk
        6.76 to 5.5,     // 4.0–4.4 mph, very brisk
        7.56 to 7.0,     // 4.5–4.9 mph
        8.45 to 8.5      // 5.0–5.5 mph
    )

    /** km/h to METs, walking on a treadmill, which the Compendium measures separately (17340–17367). */
    private val TREADMILL = arrayOf(
        1.20 to 2.1,     // under 1.0 mph
        1.61 to 2.3,     // 1.0 mph
        2.49 to 2.8,     // 1.2–1.9 mph
        3.54 to 3.0,     // 2.0–2.4 mph
        4.35 to 3.5,     // 2.5–2.9 mph
        5.15 to 3.8,     // 3.0–3.4 mph
        5.95 to 4.8,     // 3.5–3.9 mph
        6.76 to 5.8,     // 4.0–4.4 mph
        7.56 to 6.8,     // 4.5–4.9 mph
        8.45 to 8.3      // 5.0–5.5 mph
    )

    /** km/h to METs, running (Compendium 12028–12135). */
    private val RUNNING = arrayOf(
        6.60 to 6.5,     // 4–4.2 mph
        7.32 to 7.8,     // 4.3–4.8 mph
        8.21 to 8.5,     // 5.0–5.2 mph
        9.09 to 9.0,     // 5.5–5.8 mph
        9.90 to 9.3,     // 6–6.3 mph
        10.78 to 10.5,   // 6.7 mph
        11.27 to 11.0,   // 7 mph
        12.07 to 11.8,   // 7.5 mph
        12.87 to 12.0,   // 8 mph
        13.84 to 12.5,   // 8.6 mph
        14.48 to 13.0,   // 9 mph
        15.21 to 14.8,   // 9.3–9.6 mph
        16.09 to 14.8,   // 10 mph
        17.70 to 16.8,   // 11 mph
        19.31 to 18.5,   // 12 mph
        20.92 to 19.8,   // 13 mph
        22.53 to 23.0    // 14 mph
    )

    fun walkingMet(kmh: Double, treadmill: Boolean = false): Double = between(if (treadmill) TREADMILL else WALKING, kmh)

    /**
     * Running at 4 mph and up costs what the Compendium's running rows say. A jog slower than that costs about what
     * walking that fast does (the Compendium puts jogging at 2.6–3.7 mph at 3.3 METs), so it is costed as walking.
     */
    fun runningMet(kmh: Double, treadmill: Boolean = false): Double =
        if (kmh < RUN_MIN_KMH) walkingMet(kmh, treadmill) else between(RUNNING, kmh)

    /** METs for moving at [kmh] on foot. */
    fun met(kmh: Double, running: Boolean, treadmill: Boolean = false): Double =
        if (running) runningMet(kmh, treadmill) else walkingMet(kmh, treadmill)

    /** Calories for [seconds] at [met] for someone weighing [kg]. */
    fun kcal(met: Double, kg: Double, seconds: Double): Double = met * kg * seconds / 3600.0

    /** Active calories for [seconds] at [met]: what the movement costs above resting, (MET − 1) × kg × hours. */
    fun activeKcal(met: Double, kg: Double, seconds: Double): Double = kcal((met - REST_MET).coerceAtLeast(0.0), kg, seconds)

    /** Calories for a day's [steps], from the distance they cover and body weight. */
    fun stepsKcal(steps: Int, body: WalkBody): Int =
        (steps.coerceAtLeast(0) * body.strideM / 1000.0 * body.kg * KCAL_PER_KG_KM).roundToInt()
}

/**
 * How long a step is at a given step rate. People lengthen their step as they speed up: over ordinary walking speeds
 * step length divided by step rate stays almost the same (the "walk ratio"), and below about 100 steps a minute steps
 * shorten more slowly than that. The curve is the measured average for adults (0.43 m at 25 steps a minute, 0.47 at
 * 42, 0.58 at 83, 0.70 at 112, a comfortable pace, and 0.87 at 136: Murakami & Otaka 2017), written as a share of the
 * comfortable-pace step so it scales with the person. Past the measured range it carries on in the same straight
 * line, which lands on ordinary jogging speeds (about 10 km/h at 160 steps a minute for someone 170 cm tall).
 */
object StepLength {
    private val CURVE = arrayOf(25.0 to 0.61, 42.0 to 0.67, 83.0 to 0.83, 112.0 to 1.0, 136.0 to 1.24, 190.0 to 1.79)

    /** Step length at [cadence] steps a minute as a share of the comfortable-pace step; 1.0 when the rate isn't known. */
    fun ratio(cadence: Int?): Double = if (cadence == null || cadence <= 0) 1.0 else between(CURVE, cadence.toDouble())
}

/**
 * The body measurements that make calories and step-based distance more accurate; 0 means "not set".
 * [learnedStepM] is the walker's own step length at a comfortable pace, measured on their GPS walks (0 until one has
 * been long enough to measure it).
 */
data class WalkBody(val weightKg: Int = 0, val heightCm: Int = 0, val learnedStepM: Double = 0.0) {
    /** Kilograms used for calorie estimates. */
    val kg: Double get() = if (weightKg in 30..250) weightKg.toDouble() else DEFAULT_WEIGHT_KG

    /** Step length from height alone: 41.4% of height (Fitbit's rule is 41.3% for women and 41.5% for men), or an average adult's 0.70 m. */
    val heightStepM: Double get() = if (heightCm in 100..230) heightCm * HEIGHT_TO_STEP else DEFAULT_STEP_M

    /** Meters per step at a comfortable walking pace: measured on this person's GPS walks when it has been, otherwise from height. */
    val strideM: Double get() = if (hasLearnedStep) learnedStepM else heightStepM

    /** Meters per step at [cadence] steps a minute (longer at a brisk pace, shorter at a stroll). */
    fun stepM(cadence: Int?): Double = strideM * StepLength.ratio(cadence)

    /** Walking speed in km/h that [cadence] steps a minute works out to. */
    fun kmhAt(cadence: Int): Double = cadence * stepM(cadence) * 0.06

    val hasLearnedStep: Boolean get() = learnedStepM in MIN_STEP_M..MAX_STEP_M
    val isSet: Boolean get() = weightKg in 30..250

    companion object {
        const val DEFAULT_WEIGHT_KG = 70.0
        const val DEFAULT_STEP_M = 0.70
        const val HEIGHT_TO_STEP = 0.00414
        const val MIN_STEP_M = 0.40
        const val MAX_STEP_M = 1.10
    }
}

/**
 * The walker's own comfortable-pace step length, from the walks where GPS measured it: the middle value of the last
 * few, so one odd walk (a stroller, a shopping cart, a bad GPS day) doesn't move it. Null until a walk has measured one.
 */
fun learnedStepM(records: List<WalkRecord>): Double? {
    val recent = records.filter { it.stepMm in 400..1100 }.sortedBy { it.startMs }.takeLast(7).map { it.stepMm }.sorted()
    if (recent.isEmpty()) return null
    val mid = recent.size / 2
    val mm = if (recent.size % 2 == 1) recent[mid].toDouble() else (recent[mid - 1] + recent[mid]) / 2.0
    return mm / 1000.0
}

/** Body measurements as people who use miles type them: pounds, feet and inches. Kept as kilograms and centimeters. */
object BodyUnits {
    const val KG_PER_LB = 0.45359237
    const val CM_PER_IN = 2.54

    fun kgFromLb(lb: Int): Int = (lb * KG_PER_LB).roundToInt()
    fun lbFromKg(kg: Int): Int = (kg / KG_PER_LB).roundToInt()
    fun cmFromFtIn(ft: Int, inches: Int): Int = ((ft * 12 + inches) * CM_PER_IN).roundToInt()

    /** Feet and whole inches for [cm]. */
    fun ftInFromCm(cm: Int): Pair<Int, Int> {
        val total = (cm / CM_PER_IN).roundToInt()
        return total / 12 to total % 12
    }

    /** A step length for reading: "27.2 in" or "69 cm". */
    fun stepText(meters: Double, imperial: Boolean): String =
        if (imperial) String.format(Locale.US, "%.1f in", meters * 100.0 / CM_PER_IN)
        else String.format(Locale.US, "%.0f cm", meters * 100.0)
}

// ── Plans ────────────────────────────────────────────────────────────────────

enum class PhaseKind(val label: String, val emoji: String) {
    WARM_UP("Warm-up", "🔥"),
    MAIN("Main", "⚡"),
    RECOVER("Recover", "🌿"),
    COOL_DOWN("Cool-down", "❄️")
}

data class WalkPhase(val kind: PhaseKind, val seconds: Int, val target: PaceBand, val cue: String)

/** An empty [phases] list is a free walk: no targets, no timer to beat. */
data class WalkPlan(
    val id: String,
    val title: String,
    val emoji: String,
    val about: String,
    val phases: List<WalkPhase>,
    /** Free plans are open to everyone; the rest belong to the Walk Plus feature. */
    val plus: Boolean
) {
    val isFree: Boolean get() = phases.isEmpty()
    val totalSeconds: Int get() = phases.sumOf { it.seconds }
    val minutes: Int get() = (totalSeconds / 60.0).roundToInt()
    val hasWarmUp: Boolean get() = phases.any { it.kind == PhaseKind.WARM_UP }
    val hasCoolDown: Boolean get() = phases.any { it.kind == PhaseKind.COOL_DOWN }

    /** The same plan without its warm-up and cool-down (for someone who is already warm). */
    fun withoutWarmCool(): WalkPlan =
        copy(phases = phases.filter { it.kind != PhaseKind.WARM_UP && it.kind != PhaseKind.COOL_DOWN })

    fun cursorAt(elapsedSec: Int): PhaseCursor {
        if (phases.isEmpty()) return PhaseCursor(0, null, elapsedSec, 0, false)
        var start = 0
        for ((i, p) in phases.withIndex()) {
            val end = start + p.seconds
            if (elapsedSec < end) return PhaseCursor(i, p, elapsedSec - start, end - elapsedSec, false)
            start = end
        }
        return PhaseCursor(phases.lastIndex, phases.last(), phases.last().seconds, 0, true)
    }
}

data class PhaseCursor(
    val index: Int,
    val phase: WalkPhase?,
    val secIntoPhase: Int,
    val secLeftInPhase: Int,
    /** The whole plan is over (a free walk is never finished). */
    val finished: Boolean
)

private const val WARM_CUE = "Start slow. Roll your shoulders, swing your arms, and let your breathing build."
private const val COOL_CUE = "Ease off gradually. Breathe deep, and stretch your calves and hips when you stop."
private const val BRISK_CUE = "Quicker, shorter steps. Arms bent, posture tall, eyes ahead."
private const val POWER_CUE = "Drive your arms and push off each step. You should only manage short sentences."
private const val MOD_CUE = "A pace where you can talk, but not sing. Steady rhythm."
private const val EASY_CUE = "Relaxed and easy. Breathe through your nose if you can."
private const val RECOVER_CUE = "Let your breathing settle. Easy steps."

private fun warm(sec: Int) = WalkPhase(PhaseKind.WARM_UP, sec, PaceBand.EASY, WARM_CUE)
private fun cool(sec: Int) = WalkPhase(PhaseKind.COOL_DOWN, sec, PaceBand.EASY, COOL_CUE)
private fun main(sec: Int, band: PaceBand) = WalkPhase(
    PhaseKind.MAIN, sec, band,
    when (band) { PaceBand.POWER -> POWER_CUE; PaceBand.BRISK -> BRISK_CUE; PaceBand.MODERATE -> MOD_CUE; else -> EASY_CUE }
)
private fun recover(sec: Int) = WalkPhase(PhaseKind.RECOVER, sec, PaceBand.EASY, RECOVER_CUE)

val FREE_WALK = WalkPlan("free", "Free walk", "🧭", "No plan, no targets. Just walk at your own pace.", emptyList(), plus = false)

val WALK_PLANS: List<WalkPlan> = listOf(
    FREE_WALK,
    WalkPlan("easy_20", "Easy 20", "🌿", "A gentle start: 3 min warm-up, 14 min easy, 3 min cool-down.",
        listOf(warm(180), main(840, PaceBand.EASY), cool(180)), plus = false),
    WalkPlan("steady_30", "Steady 30", "🚶‍♂️", "5 min warm-up, 20 min at a moderate pace, 5 min cool-down.",
        listOf(warm(300), main(1200, PaceBand.MODERATE), cool(300)), plus = true),
    WalkPlan("brisk_30", "Brisk 30", "⚡", "5 min warm-up, 20 min brisk, 5 min cool-down.",
        listOf(warm(300), main(1200, PaceBand.BRISK), cool(300)), plus = true),
    WalkPlan("intervals_30", "Brisk Intervals 30", "⏱️", "4 rounds of 3 min brisk and 2 min easy, with warm-up and cool-down.",
        listOf(warm(300)) + (1..4).flatMap { listOf(main(180, PaceBand.BRISK), recover(120)) } + listOf(cool(300)), plus = true),
    WalkPlan("long_45", "Long & Moderate 45", "🏞️", "5 min warm-up, 35 min moderate, 5 min cool-down. Builds endurance.",
        listOf(warm(300), main(2100, PaceBand.MODERATE), cool(300)), plus = true),
    WalkPlan("power_25", "Power Intervals 25", "🔥", "5 rounds of 2 min power and 1 min moderate, with warm-up and cool-down.",
        listOf(warm(300)) + (1..5).flatMap { listOf(main(120, PaceBand.POWER), WalkPhase(PhaseKind.RECOVER, 60, PaceBand.MODERATE, RECOVER_CUE)) } + listOf(cool(300)), plus = true)
)

fun walkPlanById(id: String?): WalkPlan = WALK_PLANS.firstOrNull { it.id == id } ?: FREE_WALK

/** One short line for right now: what the plan wants and whether the walker is there. */
fun coachLine(phase: WalkPhase?, band: PaceBand?): String {
    if (phase == null) return when (band) {
        null -> "Walk when you're ready."
        PaceBand.STROLL -> "Easy stroll. Pick it up whenever you like."
        PaceBand.EASY -> "Nice easy pace."
        PaceBand.MODERATE -> "Moderate pace. This counts toward your weekly active minutes."
        PaceBand.BRISK -> "Brisk. Great for your heart."
        PaceBand.POWER -> "Power pace. Each minute here counts as two active minutes."
    }
    if (band == null) return "Start moving when you're ready. ${phase.cue}"
    val diff = band.ordinal - phase.target.ordinal
    return when {
        // The easy parts of a plan: one band up is still easy enough (Easy is a narrow band); two is not easing off.
        phase.kind == PhaseKind.WARM_UP || phase.kind == PhaseKind.COOL_DOWN ->
            if (diff > 1) "A little fast for a ${phase.kind.label.lowercase(Locale.US)}. Ease off." else phase.cue
        phase.kind == PhaseKind.RECOVER ->
            if (diff > 1) "Recovery time. Ease off and breathe." else phase.cue
        diff < 0 -> "Pick it up to ${phase.target.label.lowercase(Locale.US)}. ${phase.cue}"
        diff > 1 -> "Ease back to ${phase.target.label.lowercase(Locale.US)}. You'll last longer."
        else -> "On target. ${phase.cue}"
    }
}

// ── Geometry ─────────────────────────────────────────────────────────────────

fun haversineM(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val r = 6_371_008.8
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
    return 2 * r * atan2(sqrt(a), sqrt(1 - a))
}

/** One location reading. [tMs] is the monotonic clock (SystemClock.elapsedRealtime), not wall-clock time. */
data class GpsFix(val lat: Double, val lon: Double, val accuracyM: Float, val speedMps: Float?, val tMs: Long, val altM: Double? = null)

/**
 * A point on the route. [seg] changes after a pause so no line is drawn across the gap. [band] is a PaceBand ordinal, or -1.
 * Walks recorded since the training analytics also carry [tSec] (active seconds into the walk), [dM] (the walk's
 * distance so far, in meters) and [altM] (GPS altitude, NaN when unknown), for splits and elevation (WalkAnalytics.kt).
 * Older routes have -1 / NaN there.
 */
data class RoutePoint(val lat: Double, val lon: Double, val band: Int = -1, val seg: Int = 0,
                      val tSec: Int = -1, val dM: Int = -1, val altM: Float = Float.NaN)

/**
 * Drops points that don't change the shape of the route by more than [toleranceM] (Douglas–Peucker), so a long walk
 * stores in a few hundred points. Keeps the first and last point of every segment.
 */
fun simplifyRoute(points: List<RoutePoint>, toleranceM: Double = 4.0): List<RoutePoint> {
    if (points.size <= 2) return points
    val out = ArrayList<RoutePoint>(points.size / 3 + 2)
    var i = 0
    while (i < points.size) {
        var j = i
        while (j + 1 < points.size && points[j + 1].seg == points[i].seg) j++
        val seg = points.subList(i, j + 1)
        val keep = BooleanArray(seg.size)
        keep[0] = true; keep[seg.lastIndex] = true
        dp(seg, 0, seg.lastIndex, toleranceM, keep)
        seg.forEachIndexed { k, p -> if (keep[k]) out.add(p) }
        i = j + 1
    }
    return out
}

private fun dp(p: List<RoutePoint>, a: Int, b: Int, tol: Double, keep: BooleanArray) {
    if (b <= a + 1) return
    var worst = -1.0; var at = -1
    for (k in a + 1 until b) {
        // Elevation counts as shape too, so a rise and fall on a straight road survives for the elevation chart.
        val d = maxOf(crossTrackM(p[k], p[a], p[b]), altitudeOffM(p[k], p[a], p[b]))
        if (d > worst) { worst = d; at = k }
    }
    if (worst > tol && at > 0) {
        keep[at] = true
        dp(p, a, at, tol, keep); dp(p, at, b, tol, keep)
    }
}

/** How far [p]'s altitude is from the straight climb between [a] and [b] (by distance walked); 0 when any is unknown. */
private fun altitudeOffM(p: RoutePoint, a: RoutePoint, b: RoutePoint): Double {
    if (p.altM.isNaN() || a.altM.isNaN() || b.altM.isNaN() || p.dM < 0 || a.dM < 0 || b.dM <= a.dM) return 0.0
    val t = ((p.dM - a.dM).toDouble() / (b.dM - a.dM)).coerceIn(0.0, 1.0)
    return kotlin.math.abs(p.altM - (a.altM + (b.altM - a.altM) * t)).toDouble()
}

/** Distance in meters from [p] to the straight line through [a] and [b] (flat-earth, fine at walking scale). */
private fun crossTrackM(p: RoutePoint, a: RoutePoint, b: RoutePoint): Double {
    val mLat = 111_320.0
    val mLon = 111_320.0 * cos(Math.toRadians(a.lat))
    val bx = (b.lon - a.lon) * mLon; val by = (b.lat - a.lat) * mLat
    val px = (p.lon - a.lon) * mLon; val py = (p.lat - a.lat) * mLat
    val len2 = bx * bx + by * by
    if (len2 == 0.0) return sqrt(px * px + py * py)
    val t = ((px * bx + py * by) / len2).coerceIn(0.0, 1.0)
    val cx = bx * t; val cy = by * t
    return sqrt((px - cx) * (px - cx) + (py - cy) * (py - cy))
}

// ── What the body is doing ───────────────────────────────────────────────────

/** What the phone is doing, as far as it can tell. VEHICLE covers a car, bus or bike: anything faster than feet. */
enum class Movement(val label: String, val emoji: String) {
    STILL("Still", "🧍"),
    WALKING("Walking", "🚶"),
    RUNNING("Running", "🏃"),
    VEHICLE("In a vehicle", "🚗")
}

/**
 * Walking, running, riding or still from the two things a phone can measure without asking: how fast it is moving
 * (GPS, when there is a fix) and how often the feet land (the step counter, steps a minute).
 *  - Fast with almost no steps is a vehicle (or a bike): nobody walks 14 km/h without their feet moving.
 *  - A high step rate is running: about 140 steps a minute is where walking becomes jogging.
 *  - Slow with almost no steps is standing.
 * Either input may be unknown ([speedKmh] null without GPS, [cadence] null without a step sensor).
 */
fun classifyMovement(speedKmh: Double?, cadence: Int?): Movement {
    val spd = speedKmh?.takeIf { !it.isNaN() }
    if (spd != null && spd >= VEHICLE_KMH && (cadence == null || cadence < VEHICLE_MAX_CADENCE)) return Movement.VEHICLE
    if (cadence != null && cadence >= RUN_CADENCE) return Movement.RUNNING
    if (spd != null && spd >= RUN_KMH && (cadence == null || cadence >= 110)) return Movement.RUNNING
    if (cadence != null && cadence >= WalkAccumulator.STILL_CADENCE) return Movement.WALKING
    if (spd != null && spd >= WalkAccumulator.STILL_KMH && cadence == null) return Movement.WALKING
    return Movement.STILL
}

// Display estimate only. Keep energy, route, and recorded run totals unchanged.
fun liveGait(movement: Movement, speedKmh: Double?, cadence: Int?): String? = when (movement) {
    Movement.WALKING -> "Walking"
    Movement.RUNNING -> if (cadence != null && cadence in RUN_CADENCE until 160 &&
        (speedKmh == null || speedKmh < RUN_KMH)) "Jogging" else "Running"
    else -> null
}

const val VEHICLE_KMH = 14.0
const val VEHICLE_MAX_CADENCE = 60
const val RUN_CADENCE = 140
const val RUN_KMH = 9.5
/** Nobody walks faster than this: the fastest walking the Compendium lists is 5.5 mph (8.9 km/h). */
const val MAX_WALK_KMH = 9.0

// ── The live tracker ─────────────────────────────────────────────────────────

enum class GpsState { NOT_USED, SEARCHING, GOOD, WEAK, LOST }

data class LiveWalk(
    val started: Boolean = false,
    val paused: Boolean = false,
    val venue: WalkVenue = WalkVenue.OUTDOOR,
    val plan: WalkPlan = FREE_WALK,
    val activeSec: Int = 0,
    val distanceM: Double = 0.0,
    val steps: Int = 0,
    val speedKmh: Double? = null,
    val cadence: Int? = null,
    val band: PaceBand? = null,
    val cursor: PhaseCursor = PhaseCursor(0, null, 0, 0, false),
    val route: List<RoutePoint> = emptyList(),
    val gps: GpsState = GpsState.NOT_USED,
    val accuracyM: Float? = null,
    val coach: String = "",
    val kcal: Int = 0,
    val bandSec: List<Int> = List(PaceBand.entries.size) { 0 },
    val stillSec: Int = 0,
    val movement: Movement = Movement.STILL,
    val vehicleSec: Int = 0,
    /** Started by the phone noticing movement, not by a tap. */
    val auto: Boolean = false,
    /** Paused by itself: no new footsteps for a few seconds (not the Pause button, which is [paused]). */
    val autoPaused: Boolean = false,
    /** No footsteps can be read (no step counter, or Physical activity not allowed): stopping is judged by GPS alone. */
    val noSteps: Boolean = false
) {
    val last: RoutePoint? get() = route.lastOrNull()
}

/**
 * Turns raw GPS fixes and step-counter readings into a live walk: distance, speed, pace band, time at each band,
 * progress through the plan, and the route. All times are the monotonic clock in milliseconds ([tMs]).
 *
 * Methods are synchronized because the GPS callback, the step sensor and the one-second timer run on different threads.
 */
class WalkAccumulator(
    val venue: WalkVenue,
    val plan: WalkPlan,
    private val body: WalkBody,
    private val startWallMs: Long,
    startTMs: Long,
    val auto: Boolean = false
) {
    companion object {
        const val MAX_ACCURACY_M = 35f
        /** 7 m/s is 25 km/h: faster than any walk, so a jump that implies more is a GPS glitch. */
        const val MAX_SPEED_MPS = 7.0
        const val SPEED_WINDOW_MS = 15_000L
        const val MIN_SPEED_WINDOW_MS = 5_000L
        /** The speed each GPS position reports for itself is steadied over this long (see [speedKmhAt]). */
        const val FIX_SPEED_WINDOW_MS = 10_000L
        const val MIN_FIX_SPEEDS = 3
        const val STALE_FIX_MS = 10_000L
        const val CADENCE_WINDOW_MS = 30_000L
        /** The step sensor reports as steps happen; this long with none means the feet have stopped. */
        const val STALE_STEP_MS = 12_000L
        /**
         * No new footstep for this long and the walker is standing: GPS movement stops counting as distance (the GPS
         * wanders), and the walk pauses itself (no clock, no calories) until the feet move again.
         */
        const val FEET_STOPPED_MS = 8_000L
        const val MIN_CADENCE_WINDOW_MS = 8_000L
        const val MAX_TICK_GAP_MS = 30_000L
        const val ROUTE_SPACING_M = 4.0
        /** Three fixes in a row faster than this (15 km/h) with no footsteps behind them are a vehicle, not a glitch. */
        const val FAST_MPS = 4.2
        const val FAST_FIXES = 3
        /** Back below this (about 7 km/h) for five fixes: out of the vehicle. */
        const val SLOW_MPS = 2.0
        const val SLOW_FIXES = 5
        /** Below this speed (and with almost no steps) the walker is standing, not walking. */
        const val STILL_KMH = 1.0
        const val STILL_CADENCE = 20
        /**
         * Footsteps in the last [FEET_STOPPED_MS] that take a self-paused walk off pause: 3 in 8 seconds is a step rate of
         * at least [STILL_CADENCE], so shifting from one foot to the other doesn't restart the clock.
         */
        const val RESUME_STEPS = 3
        /** Without footsteps to go by, outdoors: moving only at this GPS speed or more (over the speed window), above drift. */
        const val NO_STEPS_MOVING_KMH = 2.5
        /** A walk has to give GPS and the step counter this much to compare before it says anything about step length. */
        const val LEARN_MIN_M = 500.0
        const val LEARN_MIN_STEPS = 500
        /** A measured step this far from what height suggests is a stroller, a cart or a bad GPS day, not a stride. */
        const val LEARN_MIN_RATIO = 0.75
        const val LEARN_MAX_RATIO = 1.30
        /** Only ordinary walking teaches step length: steps a minute in this range (where step length is well measured). */
        const val LEARN_MIN_CADENCE = 80.0
        const val LEARN_MAX_CADENCE = 135.0
        /** Walks are judged half a minute at a time: a stretch either counts whole or not at all. */
        const val LEARN_BLOCK_MS = 30_000L
        /** And only where GPS is sure of itself: in poor reception its distances run long, and so would the step. */
        const val LEARN_MAX_ACCURACY_M = 8f
    }

    private var lastTickMs = startTMs
    private var paused = false
    /** The walk is paused by itself because the feet have stopped (see [FEET_STOPPED_MS]). */
    private var notMoving = false
    /** When the walk started or was last resumed: the clock runs for [FEET_STOPPED_MS] from here before any step. */
    private var clockRefMs = startTMs
    /** Time spent paused by itself, not counted on the walk's clock (it goes to [stillSec]). */
    private var idleMs = 0L
    private var segment = 0
    private var activeMs = 0L

    // GPS
    private var lastFix: GpsFix? = null
    private var lastGoodFixMs = -1L
    private var lastAccuracy: Float? = null
    private var lastGoodAccuracy = Float.MAX_VALUE
    private var lastRawFixMs = -1L
    private var distanceM = 0.0
    private val distSamples = ArrayDeque<Pair<Long, Double>>()
    private val route = ArrayList<RoutePoint>()
    private var lastRouteLat = 0.0
    private var lastRouteLon = 0.0
    private var fixSpeedMps: Float? = null
    private val fixSpeeds = ArrayDeque<Pair<Long, Float>>()
    private var prevRaw: GpsFix? = null
    private var fastStreak = 0
    private var slowStreak = 0
    private var pendingFastM = 0.0
    private var inVehicleGps = false
    private var vehicleHint = false
    private var vehicleSec = 0
    private var runSec = 0
    private var movement = Movement.STILL

    // Steps
    private var lastTotal = -1L
    private var steps = 0
    private val stepSamples = ArrayDeque<Pair<Long, Long>>()
    private var lastStepMs = -1L
    /** When the step count last went up (a real footstep, not just a reading); -1 before the first. */
    private var footMs = -1L
    /** Recent footsteps (when, how many), for [RESUME_STEPS]. */
    private val feet = ArrayDeque<Pair<Long, Int>>()
    /** Meters worked out from steps, for every stretch GPS did not measure (indoors: the whole walk). */
    private var stepDistM = 0.0
    /** The part of [stepDistM] added since GPS last had a usable position; 0 while GPS is keeping up. */
    private var gapStepM = 0.0

    // Learning the walker's step length: what GPS measured against what the step model expected, for the same footsteps
    private var learnGpsM = 0.0
    private var learnModelM = 0.0
    private var learnSteps = 0
    private var blockStartMs = -1L
    private var blockStartM = 0.0
    private var blockStartSteps = 0
    private var blockOk = false

    // Results
    private val bandSec = IntArray(PaceBand.entries.size)
    private var stillSec = 0
    private var kcal = 0.0
    private var currentBand: PaceBand? = null
    private var mainSec = 0
    private var mainOnTargetSec = 0
    private var warmUpReached = false
    private var coolDownReached = false

    @Synchronized fun onFix(f: GpsFix) {
        if (venue != WalkVenue.OUTDOOR || paused) return
        lastRawFixMs = f.tMs
        lastAccuracy = f.accuracyM
        if (f.accuracyM > MAX_ACCURACY_M) return
        lastGoodFixMs = f.tMs
        lastGoodAccuracy = f.accuracyM
        fixSpeedMps = f.speedMps
        f.speedMps?.takeIf { !it.isNaN() && it >= 0f }?.let { fixSpeeds.addLast(f.tMs to it) }
        while (fixSpeeds.isNotEmpty() && f.tMs - fixSpeeds.first().first > FIX_SPEED_WINDOW_MS) fixSpeeds.removeFirst()

        // Instantaneous speed between consecutive good fixes, used to tell a vehicle from a glitch.
        val raw = prevRaw
        prevRaw = f
        val v = if (raw == null) 0.0 else {
            val dt = (f.tMs - raw.tMs) / 1000.0
            if (dt <= 0.0) 0.0 else haversineM(raw.lat, raw.lon, f.lat, f.lon) / dt
        }
        val cad = cadenceAt(f.tMs)
        val onFoot = cad != null && cad >= VEHICLE_MAX_CADENCE
        if (v > FAST_MPS && !onFoot) {
            fastStreak++; slowStreak = 0
            if (fastStreak >= FAST_FIXES && !inVehicleGps) {
                inVehicleGps = true
                pendingFastM = 0.0               // the metres from those first fast fixes were the vehicle's, not the walker's
                lastFix = null; distSamples.clear(); fixSpeeds.clear()
            }
        } else {
            if (v < SLOW_MPS || onFoot) slowStreak++ else slowStreak = 0
            fastStreak = 0
            if (inVehicleGps && slowStreak >= SLOW_FIXES) {
                inVehicleGps = false
                segment++                         // no line across the drive
                lastFix = null; distSamples.clear(); fixSpeeds.clear()
            } else if (pendingFastM > 0.0 && !inVehicleGps) {
                distanceM += pendingFastM         // a short burst, not a vehicle: it was real movement
                pendingFastM = 0.0
            }
        }
        if (inVehicleGps || vehicleHint) return

        val prev = lastFix
        if (prev == null) {
            lastFix = f
            gapStepM = 0.0                    // whatever came before this position has been counted from the steps
            addRoutePoint(f.lat, f.lon, force = true, f.altM)
            distSamples.addLast(f.tMs to distanceM)
            return
        }
        val d = haversineM(prev.lat, prev.lon, f.lat, f.lon)
        val dtSec = (f.tMs - prev.tMs) / 1000.0
        if (dtSec <= 0.0) return
        if (d / dtSec > MAX_SPEED_MPS) return                     // glitch: don't move the anchor to a bad point
        if (gapStepM > 0.0) {
            // GPS is back after a stretch only the steps could measure (a building, a tunnel, a street of tall walls).
            // The straight line across the gap is the least the walker can have covered: where the steps came up short
            // of it, the difference is added. Then measuring carries on from here.
            val extra = d - gapStepM
            if (extra > 0.0 && d >= max(3.0, f.accuracyM * 0.5)) {
                if (fastStreak > 0) pendingFastM += extra else distanceM += extra
            }
            gapStepM = 0.0
            lastFix = f
            addRoutePoint(f.lat, f.lon, force = false, f.altM)
            distSamples.clear()
            distSamples.addLast(f.tMs to distanceM)
            return
        }
        // No footsteps (they have stopped, or none yet): whatever the GPS says now is drift, not walking. Follow the
        // position, add nothing.
        if (!feetOn(f.tMs) || notMoving) {
            lastFix = f
            distSamples.addLast(f.tMs to distanceM)
            return
        }
        // Distance is only added once the walker is clear of the last counted position by more than the GPS error:
        // counting every small wobble makes a walk longer than it was. Position error always adds length and never
        // takes it away (Ranacher et al. 2016 measured 1 m steps reading as 1.2 m); counted 3 m and more at a time,
        // a simulated walk with that much error comes out about 2% long.
        val jitter = max(3.0, f.accuracyM * 0.5)
        val counted = d >= jitter
        if (counted) {
            if (fastStreak > 0) pendingFastM += d else distanceM += d
            lastFix = f
            addRoutePoint(f.lat, f.lon, force = false, f.altM)
        }
        // For speed, the meters not yet counted are included, so the reading doesn't jump each time some are. (Only
        // while footsteps vouch for the movement: on a phone with no step sensor a standing walker's GPS wobble would
        // read as a slow walk.)
        distSamples.addLast(f.tMs to (if (counted || !stepSensor) distanceM else distanceM + d))
        while (distSamples.size > 2 && f.tMs - distSamples.first().first > SPEED_WINDOW_MS * 2) distSamples.removeFirst()
    }

    /**
     * A hint from the phone's activity recognition ("in a vehicle" / "walking" / "running" / "still") for the case where
     * GPS is weak. A vehicle hint stops the walk's clock and distance until the phone says it is on foot again.
     */
    @Synchronized fun onMovementHint(m: Movement) {
        val wasVehicle = vehicleHint
        vehicleHint = m == Movement.VEHICLE
        if (vehicleHint && !wasVehicle) { lastFix = null; distSamples.clear(); fixSpeeds.clear() }
        if (!vehicleHint && wasVehicle) { segment++; lastFix = null; distSamples.clear(); fixSpeeds.clear() }
    }

    /**
     * False when no footsteps can be read (no step counter, or Physical activity not allowed). Then outdoors the walker
     * counts as moving only at [NO_STEPS_MOVING_KMH] or more by GPS, and indoors the clock runs as it always did, at the
     * slowest walking pace. With a step counter, footsteps decide.
     */
    @Volatile var stepSensor: Boolean = true

    /** Neither footsteps nor GPS to go by (indoors, or outdoors without location): the clock runs, at the slowest walk. */
    private fun clockOnly(): Boolean = !stepSensor && (venue == WalkVenue.INDOOR || !gpsAvailable)

    /** Real footsteps in the last [FEET_STOPPED_MS] (always true without a step counter, where GPS has to do). */
    private fun feetOn(tMs: Long): Boolean = !stepSensor || (footMs >= 0 && tMs - footMs <= FEET_STOPPED_MS)

    /** GPS is measuring the walk right now: outdoors, with a usable position in the last few seconds. */
    private fun gpsCovers(tMs: Long): Boolean =
        venue == WalkVenue.OUTDOOR && lastGoodFixMs >= 0 && tMs - lastGoodFixMs <= STALE_FIX_MS

    @Synchronized fun onSteps(total: Long, tMs: Long) {
        if (paused || total < 0) return
        val prev = lastTotal
        lastTotal = total
        lastStepMs = tMs
        if (prev >= 0 && total < prev) stepSamples.clear()          // the phone's counter started again (a restart)
        stepSamples.addLast(tMs to total)
        while (stepSamples.size > 2 && tMs - stepSamples.first().first > CADENCE_WINDOW_MS * 2) stepSamples.removeFirst()
        // The first reading, the first after a pause, and the first after the counter restarts only say where counting
        // starts: steps taken before the walk, or while it was paused, are not part of it.
        if (prev < 0 || total <= prev) return
        val added = (total - prev).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        steps += added
        footMs = tMs
        feet.addLast(tMs to added)
        while (feet.isNotEmpty() && tMs - feet.first().first > FEET_STOPPED_MS) feet.removeFirst()
        // Where GPS is not measuring (indoors, before the first position, in a building or a tunnel) the steps are the
        // distance: each one as long as a step is at the rate the feet are landing.
        if (inVehicleGps || vehicleHint || gpsCovers(tMs)) return
        val m = added * body.stepM(cadenceAt(tMs)?.takeIf { it >= STILL_CADENCE })
        stepDistM += m
        if (venue == WalkVenue.OUTDOOR && lastGoodFixMs >= 0) gapStepM += m
    }

    @Synchronized fun pause(tMs: Long) {
        if (paused) return
        tickLocked(tMs)
        paused = true
    }

    @Synchronized fun resume(tMs: Long) {
        if (!paused) return
        paused = false
        lastTickMs = tMs
        clockRefMs = tMs                  // the clock runs from here, as at the start, until the feet say otherwise
        notMoving = false
        lastFix = null                    // the walker may have moved while paused: don't count the jump
        distSamples.clear()
        fixSpeeds.clear()
        stepSamples.clear()
        lastTotal = -1L                   // nor the steps taken while paused
        gapStepM = 0.0
        blockStartMs = -1L
        segment++
    }

    /** Advance the clock. Called about once a second. */
    @Synchronized fun tick(tMs: Long) = tickLocked(tMs)

    private fun tickLocked(tMs: Long) {
        if (paused) { lastTickMs = tMs; return }
        val gap = (tMs - lastTickMs).coerceIn(0L, MAX_TICK_GAP_MS)
        lastTickMs = tMs
        if (gap == 0L) return
        val speed = speedKmhAt(tMs)
        val cad = cadenceAt(tMs)
        if (inVehicleGps || vehicleHint) {
            // Riding: the walk's clock, distance and pace bands stand still until feet are moving again.
            vehicleSec += (gap / 1000).toInt()
            movement = Movement.VEHICLE
            currentBand = null
            notMoving = false
            blockStartMs = -1L
            return
        }
        // GPS speed with no footsteps behind it is drift, not walking (a vehicle is still a vehicle).
        val classified = classifyMovement(speed, cad).let { if (it != Movement.VEHICLE && !feetOn(tMs)) Movement.STILL else it }
        // Standing: no new footstep for a few seconds (from the start or a resume, the clock gets that long to see the
        // first), and not riding. The walk pauses itself: no clock, no calories, no pace. It carries on by itself once
        // the feet are walking again ([RESUME_STEPS] in the last few seconds).
        notMoving = classified != Movement.VEHICLE && if (stepSensor) {
            if (notMoving) feet.filter { tMs - it.first <= FEET_STOPPED_MS }.sumOf { it.second } < RESUME_STEPS
            else tMs - max(clockRefMs, footMs) > FEET_STOPPED_MS
        } else !clockOnly() && (speedKmhAt(tMs, cautious = true) ?: 0.0) < NO_STEPS_MOVING_KMH
        if (notMoving) {
            movement = Movement.STILL
            currentBand = null
            blockStartMs = -1L
            val idleBefore = (idleMs / 1000).toInt()
            idleMs += gap
            stillSec += (idleMs / 1000).toInt() - idleBefore
            return
        }
        val before = (activeMs / 1000).toInt()
        activeMs += gap
        val secs = (activeMs / 1000).toInt() - before
        movement = classified
        if (movement == Movement.RUNNING) runSec += secs
        // Faster than anyone walks, at a walker's step rate: wheels or a ride are doing the work (a bike, a scooter, the
        // first seconds in a car), so the effort is judged by the feet alone. And GPS speed with no footsteps behind it
        // is drift, not walking.
        val measured = speed?.takeUnless { movement == Movement.WALKING && cad != null && it > MAX_WALK_KMH }
            ?.takeIf { feetOn(tMs) }
        // The speed that effort is judged by: GPS when it is measuring, otherwise the speed the step rate works out to.
        val kmh = measured ?: cad?.takeIf { it >= STILL_CADENCE }?.let { body.kmhAt(it) }
        // Running from 4 mph up is vigorous whatever band its speed falls in, so it lands in the top one. (A jog slower
        // than that is judged by its speed, like a walk.)
        val vigorousRun = movement == Movement.RUNNING && (kmh == null || kmh >= WalkEnergy.RUN_MIN_KMH)
        val band = bandFor(measured, cad)?.let { if (vigorousRun) PaceBand.POWER else it }
            ?: PaceBand.STROLL.takeIf { clockOnly() }   // nothing to measure: the slowest walk
        currentBand = band
        // Active calories: what that speed costs above resting, for this person's weight, for the time since the last
        // tick. Nothing without a pace band (no footsteps to show for it).
        if (clockOnly()) {
            kcal += WalkEnergy.activeKcal(WalkEnergy.STROLL_MET, body.kg, gap / 1000.0)
        } else if (band != null) {
            val met = WalkEnergy.met(kmh ?: band.minKmh, running = movement == Movement.RUNNING, treadmill = venue == WalkVenue.INDOOR)
            kcal += WalkEnergy.activeKcal(met, body.kg, gap / 1000.0)
        }
        learn(tMs, onFoot = measured != null)
        if (secs > 0) {
            val cursor = plan.cursorAt(before)       // the phase the walker was in when these seconds began
            if (band == null) stillSec += secs else bandSec[band.ordinal] += secs
            val ph = cursor.phase
            if (ph != null && !cursor.finished) {
                if (ph.kind == PhaseKind.WARM_UP) warmUpReached = true
                if (ph.kind == PhaseKind.COOL_DOWN) coolDownReached = true
                if (ph.kind == PhaseKind.MAIN) {
                    mainSec += secs
                    if (band != null && band.ordinal >= ph.target.ordinal) mainOnTargetSec += secs
                }
            }
        }
    }

    /** [speedKmh] is GPS speed only where footsteps back it up (or the phone has no step counter). */
    private fun bandFor(speedKmh: Double?, cadence: Int?): PaceBand? {
        if (venue == WalkVenue.OUTDOOR && speedKmh != null) {
            if (speedKmh < STILL_KMH && (cadence ?: 0) < STILL_CADENCE) return null
            return PaceBand.fromKmh(speedKmh)
        }
        if (cadence == null) return null
        if (cadence < STILL_CADENCE) return null
        return PaceBand.fromCadence(cadence)
    }

    /**
     * Compares, for the same footsteps, the meters GPS measured with the meters the step model expects from height
     * alone; their ratio at the end of the walk is how this person's step compares with the model's.
     *
     * The walk is taken half a minute at a time, and a half minute counts only if all of it was ordinary walking that
     * GPS measured well ([onFoot]: at a speed feet can explain). Judging whole stretches, rather than second by
     * second, matters: seconds picked by their step rate are also the seconds with more (or fewer) steps in them,
     * which would tilt the result.
     */
    private fun learn(tMs: Long, onFoot: Boolean) {
        val ok = onFoot && gpsCovers(tMs) && lastGoodAccuracy <= LEARN_MAX_ACCURACY_M && movement == Movement.WALKING
        if (blockStartMs >= 0) {
            if (!ok) blockOk = false
            if (tMs - blockStartMs < LEARN_BLOCK_MS) return
            val m = distanceM - blockStartM
            val n = steps - blockStartSteps
            val cadence = n * 60_000.0 / (tMs - blockStartMs)
            if (blockOk && m > 0.0 && cadence in LEARN_MIN_CADENCE..LEARN_MAX_CADENCE) {
                learnGpsM += m
                learnSteps += n
                learnModelM += n * body.heightStepM * StepLength.ratio(cadence.roundToInt())
            }
        }
        blockStartMs = tMs
        blockStartM = distanceM
        blockStartSteps = steps
        blockOk = ok
    }

    /** This walk's measurement of the walker's comfortable-pace step, in millimeters; 0 when it can't say. */
    private fun learnedStepMm(): Int {
        if (learnGpsM < LEARN_MIN_M || learnSteps < LEARN_MIN_STEPS || learnModelM <= 0.0) return 0
        val ratio = learnGpsM / learnModelM
        if (ratio !in LEARN_MIN_RATIO..LEARN_MAX_RATIO) return 0
        return (body.heightStepM * ratio * 1000.0).roundToInt()
    }

    /**
     * How fast the walker is going, in km/h; null when GPS isn't measuring.
     *
     * Two readings are available. Distance over the last 15 seconds is always there, but distance is added a few
     * meters at a time (a step under the GPS error isn't trusted), so it saws up and down by half a km/h or more around
     * the true speed: enough to flick a steady walker between pace bands. The speed each GPS position reports for
     * itself comes from the satellites' Doppler shift and is far steadier, so the middle value of the last ten seconds
     * of those is used whenever it tells the same story as the distance. When it doesn't (a phone that reports no
     * speed, or a stuck one), the distance decides.
     */
    private fun speedKmhAt(tMs: Long, cautious: Boolean = false): Double? {
        if (venue != WalkVenue.OUTDOOR) return null
        if (lastGoodFixMs < 0 || tMs - lastGoodFixMs > STALE_FIX_MS) return null
        val newest = distSamples.lastOrNull() ?: return null
        val oldest = distSamples.firstOrNull { newest.first - it.first <= SPEED_WINDOW_MS } ?: return null
        val dt = newest.first - oldest.first
        val byDistance = if (dt >= MIN_SPEED_WINDOW_MS) max(0.0, (newest.second - oldest.second) / (dt / 1000.0)) * 3.6 else null
        val recent = fixSpeeds.filter { tMs - it.first <= FIX_SPEED_WINDOW_MS }.map { it.second }.sorted()
        val reported = if (recent.size >= MIN_FIX_SPEEDS) recent[recent.size / 2] * 3.6 else null
        if (byDistance == null) {
            val fs = fixSpeedMps
            return reported ?: if (fs != null && fs >= 0f) fs * 3.6 else null
        }
        if (reported == null) return byDistance
        // Cautious (no footsteps to vouch for the movement): the lower of the two, so a wandering position on a phone
        // that stands still, whose own speed reads near zero, isn't taken for walking.
        if (cautious) return minOf(reported, byDistance)
        return if (abs(reported - byDistance) <= max(1.5, 0.35 * byDistance)) reported else byDistance
    }

    private fun cadenceAt(tMs: Long): Int? {
        if (lastStepMs < 0) return null
        if (tMs - lastStepMs > STALE_STEP_MS) return 0          // no footsteps for a while: standing, or riding
        val newest = stepSamples.lastOrNull() ?: return null
        val oldest = stepSamples.firstOrNull { newest.first - it.first <= CADENCE_WINDOW_MS } ?: return null
        val dt = newest.first - oldest.first
        if (dt < MIN_CADENCE_WINDOW_MS) return null
        return (((newest.second - oldest.second) * 60_000.0) / dt).roundToInt()
    }

    private fun addRoutePoint(lat: Double, lon: Double, force: Boolean, altM: Double? = null) {
        if (!force && route.isNotEmpty() && route.last().seg == segment &&
            haversineM(lastRouteLat, lastRouteLon, lat, lon) < ROUTE_SPACING_M) return
        route.add(RoutePoint(lat, lon, currentBand?.ordinal ?: -1, segment,
            tSec = (activeMs / 1000).toInt(), dM = displayDistanceM().roundToInt(), altM = altM?.toFloat() ?: Float.NaN))
        lastRouteLat = lat; lastRouteLon = lon
    }

    /** False when location isn't allowed or couldn't start: an outdoor walk then runs on the step counter alone. */
    @Volatile var gpsAvailable: Boolean = true

    private fun gpsState(tMs: Long): GpsState = when {
        venue != WalkVenue.OUTDOOR || !gpsAvailable -> GpsState.NOT_USED
        lastRawFixMs < 0 -> GpsState.SEARCHING
        tMs - lastRawFixMs > STALE_FIX_MS * 2 -> GpsState.LOST
        (lastAccuracy ?: 999f) > MAX_ACCURACY_M || tMs - lastGoodFixMs > STALE_FIX_MS -> GpsState.WEAK
        else -> GpsState.GOOD
    }

    /** The walk's distance: what GPS measured, plus what the steps covered wherever GPS could not (indoors, all of it). */
    private fun displayDistanceM(): Double = distanceM + stepDistM

    @Synchronized fun snapshot(tMs: Long): LiveWalk {
        val elapsed = (activeMs / 1000).toInt()
        val idle = !paused && notMoving
        val speed = if (paused || idle) null else speedKmhAt(tMs)
        val cad = if (paused) null else cadenceAt(tMs)
        val cursor = plan.cursorAt(elapsed)
        // No measured speed (indoors, or GPS has lost its position): the speed the step rate works out to.
        val indoorKmh = if (speed == null && cad != null) body.kmhAt(cad) else null
        return LiveWalk(
            started = true, paused = paused, venue = venue, plan = plan,
            activeSec = elapsed, distanceM = displayDistanceM(), steps = steps,
            speedKmh = if (idle) null else speed ?: indoorKmh, cadence = cad, band = if (paused) null else currentBand,
            cursor = cursor, route = route.toList(), gps = gpsState(tMs),
            accuracyM = lastAccuracy,
            coach = when {
                paused -> "Paused"
                idle -> "Not moving. The walk clock and calories carry on when you walk again."
                movement == Movement.VEHICLE -> "You seem to be in a vehicle. Your walk is on hold and will carry on when you're on foot."
                movement == Movement.RUNNING && currentBand == PaceBand.POWER -> liveGait(movement, speed ?: indoorKmh, cad) ?: "Running"
                else -> coachLine(cursor.phase, currentBand)
            },
            kcal = kcal.roundToInt(), bandSec = bandSec.toList(), stillSec = stillSec,
            movement = if (paused) Movement.STILL else movement, vehicleSec = vehicleSec, auto = auto,
            autoPaused = idle, noSteps = !stepSensor
        )
    }

    /** The finished walk, ready to save. [endWallMs] is wall-clock time. */
    @Synchronized fun finish(tMs: Long, endWallMs: Long, id: String): WalkRecord {
        tickLocked(tMs)
        val elapsed = (activeMs / 1000).toInt()
        val dist = displayDistanceM()
        val moving = bandSec.sum().coerceAtMost(elapsed)
        val avgKmh = if (moving > 0) dist / moving * 3.6 else 0.0
        val cursor = plan.cursorAt(elapsed)
        val warmNeeded = plan.hasWarmUp
        val coolNeeded = plan.hasCoolDown
        val adherence = if (!plan.isFree && mainSec >= 60) (mainOnTargetSec * 100.0 / mainSec).roundToInt() else null
        return WalkRecord(
            id = id, startMs = startWallMs, endMs = endWallMs, venue = venue, planId = plan.id,
            activeSec = elapsed, stillSec = stillSec, distanceM = dist.roundToInt(), steps = steps,
            bandSec = bandSec.toList(), avgKmh = avgKmh,
            adherence = adherence,
            warmUpDone = if (warmNeeded) warmUpReached && elapsed >= plan.phases.first { it.kind == PhaseKind.WARM_UP }.seconds else null,
            coolDownDone = if (coolNeeded) coolDownReached && (cursor.finished || cursor.secIntoPhase >= 60) else null,
            kcal = kcal.roundToInt(),
            hasRoute = route.size >= 2,
            aiCheck = "",
            runSec = runSec, vehicleSec = vehicleSec, auto = auto,
            stepMm = learnedStepMm()
        ).also { lastRoute = simplifyRoute(route.toList()) }
    }

    /** The simplified route of the walk that [finish] just produced. */
    @Volatile var lastRoute: List<RoutePoint> = emptyList()
        private set
}

/** One finished walk. The route is stored separately (it can be long); [hasRoute] says whether there is one. */
data class WalkRecord(
    val id: String,
    val startMs: Long,
    val endMs: Long,
    val venue: WalkVenue,
    val planId: String,
    val activeSec: Int,
    val stillSec: Int,
    val distanceM: Int,
    val steps: Int,
    val bandSec: List<Int>,
    val avgKmh: Double,
    val adherence: Int?,
    val warmUpDone: Boolean?,
    val coolDownDone: Boolean?,
    val kcal: Int,
    val hasRoute: Boolean,
    val aiCheck: String,
    /** Seconds spent running, riding in a vehicle during the recording, and whether the phone started it on its own. */
    val runSec: Int = 0,
    val vehicleSec: Int = 0,
    val auto: Boolean = false,
    /** Places prayed for on a prayer walk (the list itself is kept next to the route). */
    val prayers: Int = 0,
    /** The walker's comfortable-pace step length as this walk's GPS measured it, in millimeters; 0 when it couldn't. */
    val stepMm: Int = 0
) {
    /**
     * Seconds actually walking: the time at a pace. (Every second on the walk's clock goes to a pace band or to
     * [stillSec]; since walks pause themselves when the feet stop, [stillSec] also holds time off the clock, so it is
     * not simply taken away from [activeSec].) Records with no pace breakdown fall back to the clock less standing.
     */
    val movingSec: Int get() = bandSec.sum().takeIf { it > 0 }?.coerceAtMost(activeSec) ?: (activeSec - stillSec).coerceAtLeast(0)
    /** The whole walk, standing included: every second went to a pace band or to standing. */
    val totalSec: Int get() = max(activeSec, bandSec.sum() + stillSec)
    val distanceKm: Double get() = distanceM / 1000.0
    /** Seconds at moderate intensity (the Moderate and Brisk bands). */
    val moderateSec: Int get() = PaceBand.entries.filter { it.counts && !it.vigorous }.sumOf { bandSec.getOrElse(it.ordinal) { 0 } }
    /** Seconds at vigorous intensity (the Power band, which includes running at 4 mph and faster). */
    val vigorousSec: Int get() = PaceBand.entries.filter { it.vigorous }.sumOf { bandSec.getOrElse(it.ordinal) { 0 } }
    /** Minutes actually spent at moderate pace or above. */
    val paceMinutes: Int get() = (moderateSec + vigorousSec) / 60
    /**
     * Active minutes, the way the 150-minutes-a-week guideline counts them: a minute at moderate intensity is one, a
     * minute at vigorous intensity is two.
     */
    val activeMinutes: Int get() = (moderateSec + 2 * vigorousSec) / 60
    val plan: WalkPlan get() = walkPlanById(planId)
}

// ── Formatting ───────────────────────────────────────────────────────────────

fun formatClock(totalSec: Int): String {
    val s = totalSec.coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec) else String.format(Locale.US, "%02d:%02d", m, sec)
}

/** "9:45 /mi" for a speed in km/h; "--:--" when there is no meaningful pace (standing still). */
fun formatPace(kmh: Double?, unit: DistanceUnit): String {
    if (kmh == null || kmh < 0.8 || kmh.isNaN()) return "--:--"
    val perUnit = 60.0 / unit.fromKm(kmh)              // minutes per mile or per km
    if (perUnit > 99) return "--:--"
    val whole = perUnit.toInt(); val sec = ((perUnit - whole) * 60).roundToInt()
    val (m, s) = if (sec == 60) (whole + 1) to 0 else whole to sec
    return String.format(Locale.US, "%d:%02d", m, s)
}

fun paceUnitLabel(unit: DistanceUnit): String = "/${unit.short}"

fun formatSpeed(kmh: Double?, unit: DistanceUnit): String =
    if (kmh == null || kmh.isNaN()) "--" else String.format(Locale.US, "%.1f", unit.fromKm(max(0.0, kmh)))

/** Whole-minute duration like "1h 05m" or "42 min". */
fun formatMinutes(totalSec: Int): String {
    val m = (totalSec.coerceAtLeast(0) + 30) / 60
    return if (m >= 60) String.format(Locale.US, "%dh %02dm", m / 60, m % 60) else "$m min"
}
