package com.holysteps.app.data

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// Training analytics for walks: splits, elevation, heart-rate zones, Effort, best efforts, Fitness & Freshness, goals
// and the Year in Steps recap. The things Strava charges for, free in HolySteps. Pure (unit tested); everything is
// worked out on the phone from the walks and steps already stored there. Health data never leaves the phone.
// ═════════════════════════════════════════════════════════════════════════════

const val METERS_PER_MILE = 1609.344

// ── Splits ───────────────────────────────────────────────────────────────────

/** One mile or kilometer of a walk. The last one can be shorter ([partial]). Elevation in meters. */
data class WalkSplit(val index: Int, val meters: Double, val seconds: Int, val gainM: Double, val lossM: Double, val partial: Boolean) {
    /** Average speed over the split, for the pace column (shown only when the person wants pace). */
    val kmh: Double get() = if (seconds > 0) meters / seconds * 3.6 else 0.0
}

/** The route points that carry timing (walks recorded since the analytics came in), in walking order. */
internal fun timedPoints(route: List<RoutePoint>): List<RoutePoint> {
    val out = ArrayList<RoutePoint>(route.size)
    for (p in route) {
        if (p.tSec < 0 || p.dM < 0) continue
        val last = out.lastOrNull()
        if (last != null && (p.dM < last.dM || p.tSec < last.tSec)) continue   // never go backwards
        out.add(p)
    }
    return out
}

/** Active seconds when the walk had covered [m] meters, read between the two points around it. */
private fun timeAt(pts: List<RoutePoint>, m: Double): Double {
    if (pts.isEmpty()) return 0.0
    if (m <= pts.first().dM) return pts.first().tSec.toDouble()
    var lo = 0; var hi = pts.lastIndex
    if (m >= pts[hi].dM) return pts[hi].tSec.toDouble()
    while (hi - lo > 1) { val mid = (lo + hi) / 2; if (pts[mid].dM <= m) lo = mid else hi = mid }
    val a = pts[lo]; val b = pts[hi]
    val span = (b.dM - a.dM).toDouble()
    return if (span <= 0.0) a.tSec.toDouble() else a.tSec + (b.tSec - a.tSec) * ((m - a.dM) / span)
}

/** Altitude at [m] meters along, or NaN when the points around it have none. */
private fun altAt(pts: List<RoutePoint>, m: Double): Double {
    val withAlt = pts.filter { !it.altM.isNaN() }
    if (withAlt.isEmpty()) return Double.NaN
    if (m <= withAlt.first().dM) return withAlt.first().altM.toDouble()
    if (m >= withAlt.last().dM) return withAlt.last().altM.toDouble()
    val i = withAlt.indexOfFirst { it.dM >= m }
    val a = withAlt[i - 1]; val b = withAlt[i]
    val span = (b.dM - a.dM).toDouble()
    return if (span <= 0.0) a.altM.toDouble() else a.altM + (b.altM - a.altM) * ((m - a.dM) / span)
}

/**
 * The walk cut into [splitM]-meter splits (a mile or a kilometer), each with its time and climb. A last piece shorter
 * than a tenth of a split is left off. Empty for routes recorded before timing was stored.
 */
fun walkSplits(route: List<RoutePoint>, splitM: Double): List<WalkSplit> {
    val pts = timedPoints(route)
    if (pts.size < 2 || splitM <= 0.0) return emptyList()
    val start = pts.first().dM.toDouble(); val end = pts.last().dM.toDouble()
    val total = end - start
    if (total < splitM * 0.1) return emptyList()
    val out = ArrayList<WalkSplit>()
    var from = start; var i = 0
    while (from < end - 1e-6) {
        val to = minOf(from + splitM, end)
        val len = to - from
        if (len < splitM * 0.1 && out.isNotEmpty()) break
        val secs = (timeAt(pts, to) - timeAt(pts, from)).roundToInt().coerceAtLeast(0)
        // The altitude series inside this split, with the edges read in between points.
        val alts = buildList {
            add(altAt(pts, from))
            pts.filter { it.dM > from && it.dM < to && !it.altM.isNaN() }.forEach { add(it.altM.toDouble()) }
            add(altAt(pts, to))
        }.filter { !it.isNaN() }
        val (g, l) = climb(alts)
        out += WalkSplit(i + 1, len, secs, g, l, partial = len < splitM - 0.5)
        from = to; i++
    }
    return out
}

// ── Elevation ────────────────────────────────────────────────────────────────

/** Gain and loss in meters, and the profile as (meters along, altitude) for the chart. */
data class WalkElevation(val gainM: Double, val lossM: Double, val profile: List<Pair<Double, Double>>) {
    val hasData: Boolean get() = profile.size >= 2
    val minM: Double get() = profile.minOfOrNull { it.second } ?: 0.0
    val maxM: Double get() = profile.maxOfOrNull { it.second } ?: 0.0
}

/** GPS altitude wobbles by a few meters: changes smaller than this are not counted as climbing (hysteresis). */
const val CLIMB_THRESHOLD_M = 3.0

/** Gain and loss along [alts], counting a change only once it passes [threshold] meters from the last counted level. */
fun climb(alts: List<Double>, threshold: Double = CLIMB_THRESHOLD_M): Pair<Double, Double> {
    if (alts.size < 2) return 0.0 to 0.0
    var ref = alts.first(); var gain = 0.0; var loss = 0.0
    for (a in alts.drop(1)) {
        if (a - ref >= threshold) { gain += a - ref; ref = a }
        else if (ref - a >= threshold) { loss += ref - a; ref = a }
    }
    return gain to loss
}

/** Moving average over [window] points, to steady GPS altitude before counting the climb. */
internal fun smooth(xs: List<Double>, window: Int = 5): List<Double> {
    if (xs.size < 3 || window < 2) return xs
    val h = window / 2
    return xs.indices.map { i -> xs.subList(maxOf(0, i - h), minOf(xs.size, i + h + 1)).average() }
}

fun walkElevation(route: List<RoutePoint>): WalkElevation {
    val pts = timedPoints(route).filter { !it.altM.isNaN() }
    if (pts.size < 2) return WalkElevation(0.0, 0.0, emptyList())
    val alts = smooth(pts.map { it.altM.toDouble() })
    val (g, l) = climb(alts)
    val base = pts.first().dM.toDouble()
    return WalkElevation(g, l, pts.mapIndexed { i, p -> (p.dM - base) to alts[i] })
}

// ── Heart rate and Effort ────────────────────────────────────────────────────

/** Highest heart rate for an age (Tanaka 2001: 208 − 0.7 × age). 40 years old when the birth year isn't known. */
fun maxHeartRate(birthYear: Int, thisYear: Int = LocalDate.now().year): Int {
    val age = if (birthYear in 1900..thisYear) thisYear - birthYear else 40
    return (208 - 0.7 * age).roundToInt()
}

/** The five zones as shares of max heart rate: under 60%, 60–70, 70–80, 80–90, 90% and up. */
val HR_ZONE_LABELS = listOf("Zone 1 · Easy", "Zone 2 · Steady", "Zone 3 · Moderate", "Zone 4 · Hard", "Zone 5 · Max")

fun hrZone(bpm: Int, maxHr: Int): Int {
    val pct = bpm.toDouble() / maxHr.coerceAtLeast(100)
    return when { pct < 0.6 -> 0; pct < 0.7 -> 1; pct < 0.8 -> 2; pct < 0.9 -> 3; else -> 4 }
}

/** A sample counts until the next one, but never for more than this (a watch that stopped sending). */
const val HR_SAMPLE_MAX_SEC = 60

/** Seconds in each zone from (epoch ms, bpm) samples, oldest first. */
fun hrZoneSeconds(samples: List<Pair<Long, Int>>, maxHr: Int): IntArray {
    val out = IntArray(5)
    samples.forEachIndexed { i, (t, bpm) ->
        val next = samples.getOrNull(i + 1)?.first
        val dt = if (next == null) 5 else ((next - t) / 1000).toInt().coerceIn(0, HR_SAMPLE_MAX_SEC)
        out[hrZone(bpm, maxHr)] += dt
    }
    return out
}

/**
 * Banister's training impulse (TRIMP) from heart-rate samples: each minute weighted by how far the heart rate sat
 * between resting and max, rising steeply toward max (k = 1.92 for men, 1.67 for women).
 */
fun trimp(samples: List<Pair<Long, Int>>, restHr: Int, maxHr: Int, female: Boolean): Double {
    if (samples.size < 2 || maxHr <= restHr) return 0.0
    val k = if (female) 1.67 else 1.92
    var sum = 0.0
    samples.forEachIndexed { i, (t, bpm) ->
        val next = samples.getOrNull(i + 1)?.first ?: return@forEachIndexed
        val min = ((next - t) / 1000).coerceIn(0, HR_SAMPLE_MAX_SEC.toLong()) / 60.0
        val r = ((bpm - restHr).toDouble() / (maxHr - restHr)).coerceIn(0.0, 1.0)
        sum += min * r * 0.64 * exp(k * r)
    }
    return sum
}

/** Typical speed in each pace band, for METs when there's no heart rate. */
private val BAND_KMH = doubleArrayOf(2.5, 3.6, 4.8, 6.3, 7.5)

/**
 * MET-minutes above rest scaled to sit on the same scale as TRIMP for walking (a 30-minute brisk walk comes out
 * about 20 either way). Used when no ring or watch recorded heart rate.
 */
const val MET_EFFORT_SCALE = 0.2

/** The walk's MET-minutes above resting (1 MET), from the time spent in each pace band and standing. */
fun walkMetMinutesAboveRest(r: WalkRecord): Double {
    var sum = 0.0
    PaceBand.entries.forEachIndexed { i, _ ->
        val sec = r.bandSec.getOrElse(i) { 0 }
        sum += (WalkEnergy.walkingMet(BAND_KMH[i], r.venue == WalkVenue.INDOOR) - 1.0) * sec / 60.0
    }
    sum += (WalkEnergy.STILL_MET - 1.0) * r.stillSec / 60.0
    return sum
}

/** Effort: TRIMP when heart rate is there, otherwise the MET estimate. [fromHeart] says which. */
data class WalkEffort(val score: Int, val fromHeart: Boolean) {
    val label: String get() = when { score < 10 -> "Easy"; score < 25 -> "Moderate"; score < 50 -> "Solid"; score < 90 -> "Hard"; else -> "Very hard" }
}

fun walkEffort(r: WalkRecord, hr: List<Pair<Long, Int>>, restHr: Int?, maxHr: Int, female: Boolean): WalkEffort {
    if (hr.size >= 10) {
        val t = trimp(hr, restHr ?: 60, maxHr, female)
        if (t > 0.0) return WalkEffort(t.roundToInt(), true)
    }
    return WalkEffort(metEffort(r), false)
}

fun metEffort(r: WalkRecord): Int = (walkMetMinutesAboveRest(r) * MET_EFFORT_SCALE).roundToInt()

// ── Best efforts ─────────────────────────────────────────────────────────────

enum class BestDistance(val label: String, val meters: Double) {
    MILE("Fastest mile", METERS_PER_MILE), FIVE_K("Fastest 5K", 5000.0), TEN_K("Fastest 10K", 10000.0)
}

/**
 * The fastest time in this walk to cover [meters], in seconds, or null when the walk was shorter. From the timed route
 * when there is one (the best stretch anywhere in the walk); otherwise the walk's average moving pace.
 */
fun fastestWithin(r: WalkRecord, route: List<RoutePoint>, meters: Double): Int? {
    if (r.distanceM < meters - 1) return null
    val pts = timedPoints(route)
    if (pts.size >= 2 && pts.last().dM - pts.first().dM >= meters - 1) {
        var best = Double.MAX_VALUE
        for (p in pts) {
            val endM = p.dM + meters
            if (endM > pts.last().dM + 0.5) break
            best = minOf(best, timeAt(pts, endM) - p.tSec)
        }
        if (best < Double.MAX_VALUE && best > 0) return best.roundToInt()
    }
    val moving = r.movingSec
    return if (moving > 0 && r.distanceM > 0) (moving * meters / r.distanceM).roundToInt() else null
}

/** A personal best: what it is, its value (seconds, meters or steps), and the walk (or day) it belongs to. */
data class BestEffort(val key: String, val label: String, val value: Long, val walkId: String?, val day: String?)

/**
 * Fastest mile, 5K and 10K, longest walk and most steps in a day. [routes] gives a walk's route (may be empty).
 * Walks recorded in a vehicle for most of the time are left out.
 */
fun bestEfforts(records: List<WalkRecord>, routes: (String) -> List<RoutePoint>, stepHistory: Map<String, Int>): List<BestEffort> {
    val ok = records.filter { it.vehicleSec < it.activeSec / 2 && it.distanceM > 0 }
    val out = ArrayList<BestEffort>()
    for (d in BestDistance.entries) {
        var best: Pair<Int, WalkRecord>? = null
        for (r in ok) {
            if (r.distanceM < d.meters - 1) continue
            val s = fastestWithin(r, routes(r.id), d.meters) ?: continue
            if (best == null || s < best.first) best = s to r
        }
        best?.let { out += BestEffort(d.name, d.label, it.first.toLong(), it.second.id, null) }
    }
    ok.maxByOrNull { it.distanceM }?.let { out += BestEffort("LONGEST", "Longest walk", it.distanceM.toLong(), it.id, null) }
    stepHistory.filter { it.value > 0 }.maxByOrNull { it.value }?.let { out += BestEffort("STEPS_DAY", "Most steps in a day", it.value.toLong(), null, it.key) }
    return out
}

/** The bests this walk holds (for the PR badges on its summary). */
fun bestsHeldBy(walkId: String, bests: List<BestEffort>): List<BestEffort> = bests.filter { it.walkId == walkId }

// ── Fitness & Freshness ──────────────────────────────────────────────────────

/** One day's Fitness (CTL, 42-day), Fatigue (ATL, 7-day) and Form (TSB = Fitness − Fatigue). */
data class FitnessDay(val day: String, val load: Double, val fitness: Double, val fatigue: Double) {
    val form: Double get() = fitness - fatigue
}

const val FITNESS_DAYS = 42
const val FATIGUE_DAYS = 7

/**
 * Exponentially weighted averages of daily effort, as training-load models do: each day the average moves toward that
 * day's load by 1 − e^(−1/T). [loads] maps yyyy-MM-dd to the day's effort; [days] are the days to report, oldest first.
 * Averages start from zero [warmUp] days before the first reported day, so a short history isn't overstated.
 */
fun fitnessFreshness(loads: Map<String, Double>, days: List<String>, warmUp: Int = FITNESS_DAYS * 2): List<FitnessDay> {
    if (days.isEmpty()) return emptyList()
    val kF = 1 - exp(-1.0 / FITNESS_DAYS)
    val kA = 1 - exp(-1.0 / FATIGUE_DAYS)
    var ctl = 0.0; var atl = 0.0
    val first = LocalDate.parse(days.first())
    for (i in warmUp downTo 1) {
        val l = loads[first.minusDays(i.toLong()).toString()] ?: 0.0
        ctl += (l - ctl) * kF; atl += (l - atl) * kA
    }
    return days.map { d ->
        val l = loads[d] ?: 0.0
        ctl += (l - ctl) * kF; atl += (l - atl) * kA
        FitnessDay(d, l, ctl, atl)
    }
}

/** Each day's total Effort from its walks (the MET estimate, so every walk counts the same way). */
fun dailyLoads(records: List<WalkRecord>, tz: java.util.TimeZone = java.util.TimeZone.getDefault()): Map<String, Double> =
    records.groupBy { recordDate(it, tz) }.mapValues { (_, rs) -> rs.sumOf { metEffort(it).toDouble() } }

/** A plain-English reading of Form. */
fun formSentence(f: FitnessDay?): String = when {
    f == null || f.fitness < 1.0 && f.fatigue < 1.0 -> "Walk a few times this week and your trend will start to show here."
    f.form > 5 -> "Fresh: you've rested more than you've trained lately. A good day for a longer walk."
    f.form >= -10 -> "Balanced: your recent walks match your usual load. Keep it steady."
    f.form >= -30 -> "Building: you've done more than usual this week. That's how fitness grows; plan an easier day soon."
    else -> "Tired: much more than usual lately. An easy day or rest will let your body catch up."
}

// ── Goals ────────────────────────────────────────────────────────────────────

/** Targets for a period. 0 means no target for that measure. */
data class GoalSet(val distanceKm: Double = 0.0, val minutes: Int = 0, val walks: Int = 0, val steps: Int = 0) {
    val isEmpty: Boolean get() = distanceKm <= 0.0 && minutes <= 0 && walks <= 0 && steps <= 0
}

enum class GoalPeriod(val label: String) { WEEK("This week"), MONTH("This month"), YEAR("This year") }

data class WalkGoals(val week: GoalSet = GoalSet(), val month: GoalSet = GoalSet(), val year: GoalSet = GoalSet()) {
    fun of(p: GoalPeriod): GoalSet = when (p) { GoalPeriod.WEEK -> week; GoalPeriod.MONTH -> month; GoalPeriod.YEAR -> year }
    fun with(p: GoalPeriod, g: GoalSet): WalkGoals = when (p) { GoalPeriod.WEEK -> copy(week = g); GoalPeriod.MONTH -> copy(month = g); GoalPeriod.YEAR -> copy(year = g) }

    fun serialize(): String = listOf(week, month, year).joinToString(";") { g ->
        String.format(java.util.Locale.US, "%.2f|%d|%d|%d", g.distanceKm, g.minutes, g.walks, g.steps)
    }

    companion object {
        fun parse(raw: String?): WalkGoals {
            if (raw.isNullOrBlank()) return WalkGoals()
            val sets = raw.split(";").map { part ->
                val p = part.split("|")
                GoalSet(
                    p.getOrNull(0)?.toDoubleOrNull()?.takeIf { it >= 0 && !it.isNaN() } ?: 0.0,
                    p.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    p.getOrNull(2)?.toIntOrNull()?.coerceAtLeast(0) ?: 0,
                    p.getOrNull(3)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
                )
            }
            return WalkGoals(sets.getOrElse(0) { GoalSet() }, sets.getOrElse(1) { GoalSet() }, sets.getOrElse(2) { GoalSet() })
        }
    }
}

/** What's been done so far in a period. */
data class GoalProgress(val distanceKm: Double, val minutes: Int, val walks: Int, val steps: Int) {
    /** Share of each set target reached (0..1), in the order steps, minutes, walks, distance; unset targets skipped. */
    fun fractions(g: GoalSet): List<Pair<String, Float>> = buildList {
        if (g.steps > 0) add("steps" to (steps.toFloat() / g.steps).coerceIn(0f, 1f))
        if (g.minutes > 0) add("time" to (minutes.toFloat() / g.minutes).coerceIn(0f, 1f))
        if (g.walks > 0) add("walks" to (walks.toFloat() / g.walks).coerceIn(0f, 1f))
        if (g.distanceKm > 0) add("distance" to (distanceKm / g.distanceKm).toFloat().coerceIn(0f, 1f))
    }
}

/** The first day of [p] that contains [today] (weeks start on Monday). */
fun periodStart(p: GoalPeriod, today: String): String {
    val d = LocalDate.parse(today)
    return when (p) {
        GoalPeriod.WEEK -> d.minusDays((d.dayOfWeek.value - 1).toLong())
        GoalPeriod.MONTH -> d.withDayOfMonth(1)
        GoalPeriod.YEAR -> d.withDayOfYear(1)
    }.toString()
}

/** Progress from [periodStart] through [today]: recorded walks for distance, time and count; daily steps for steps. */
fun goalProgress(p: GoalPeriod, today: String, records: List<WalkRecord>, stepHistory: Map<String, Int>, todaySteps: Int,
                 tz: java.util.TimeZone = java.util.TimeZone.getDefault()): GoalProgress {
    val from = periodStart(p, today)
    val rs = records.filter { val d = recordDate(it, tz); d >= from && d <= today }
    val steps = stepHistory.filter { it.key >= from && it.key < today }.values.sum() + todaySteps.coerceAtLeast(stepHistory[today] ?: 0)
    return GoalProgress(rs.sumOf { it.distanceKm }, rs.sumOf { it.activeSec } / 60, rs.size, steps)
}

// ── Training log ─────────────────────────────────────────────────────────────

/** [weeks] weeks of days (Monday first, oldest week first), each day's walked meters; days after [today] are -1. */
fun trainingLog(records: List<WalkRecord>, today: String, weeks: Int, tz: java.util.TimeZone = java.util.TimeZone.getDefault()): List<List<Pair<String, Int>>> {
    val byDay = records.groupBy { recordDate(it, tz) }.mapValues { (_, rs) -> rs.sumOf { it.distanceM } }
    val monday = LocalDate.parse(periodStart(GoalPeriod.WEEK, today))
    val t = LocalDate.parse(today)
    return (weeks - 1 downTo 0).map { w ->
        val start = monday.minusWeeks(w.toLong())
        (0 until 7).map { i ->
            val d = start.plusDays(i.toLong())
            d.toString() to (if (d.isAfter(t)) -1 else byDay[d.toString()] ?: 0)
        }
    }
}

// ── Year in Steps ────────────────────────────────────────────────────────────

data class YearRecap(
    val year: Int, val steps: Long, val distanceKm: Double, val walks: Int, val activeSec: Long,
    val longestWalk: WalkRecord?, val longestStreak: Int, val topMonth: Int?, val topMonthSteps: Long, val goalDays: Int
)

/** The longest run of consecutive days in [days] (yyyy-MM-dd). */
fun longestRun(days: Collection<String>): Int {
    val sorted = days.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.distinct().sorted()
    var best = 0; var run = 0; var prev: LocalDate? = null
    for (d in sorted) {
        run = if (prev != null && ChronoUnit.DAYS.between(prev, d) == 1L) run + 1 else 1
        best = max(best, run); prev = d
    }
    return best
}

/** The year's totals: steps from the daily history, walks from the recordings. Streak = days in a row at the step goal. */
fun yearRecap(year: Int, records: List<WalkRecord>, stepHistory: Map<String, Int>, stepGoal: Int,
              tz: java.util.TimeZone = java.util.TimeZone.getDefault()): YearRecap {
    val y = year.toString()
    val days = stepHistory.filter { it.key.startsWith("$y-") }
    val rs = records.filter { recordDate(it, tz).startsWith("$y-") }
    val months = days.entries.groupBy { it.key.substring(5, 7).toIntOrNull() ?: 0 }.mapValues { (_, l) -> l.sumOf { it.value.toLong() } }
    val top = months.filter { it.value > 0 }.maxByOrNull { it.value }
    val goalDays = days.filter { stepGoal > 0 && it.value >= stepGoal }.keys
    return YearRecap(
        year, days.values.sumOf { it.toLong() }, rs.sumOf { it.distanceKm }, rs.size, rs.sumOf { it.activeSec.toLong() },
        rs.maxByOrNull { it.distanceM }, longestRun(goalDays), top?.key, top?.value ?: 0L, goalDays.size
    )
}

val MONTH_NAMES = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
