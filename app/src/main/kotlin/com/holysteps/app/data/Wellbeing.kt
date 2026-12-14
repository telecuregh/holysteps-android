package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════════════════════════════════════
// Daily check-in + Life & Health Trends
//
// A 10-second daily check-in (mood, energy, mental clarity, spiritual peace,
// sleep, symptoms, one line of gratitude) stored locally on the device, plus the
// analytics behind the Trends screen. Every insight is computed from the user's
// own logged days, carries the number of days behind it, and is only shown when
// there's enough data and a real difference — no invented statistics.
// ═══════════════════════════════════════════════════════════════════════════════

data class DailyCheckIn(
    val date: String,              // yyyy-MM-dd
    val mood: Int,                 // 1..5
    val energy: Int,               // 1..5
    val clarity: Int,              // 1..5 (mental clarity / focus)
    val peace: Int,                // 1..5 (spiritual peace)
    val sleep: String = "",        // "poor" | "okay" | "great" | ""
    val symptoms: Set<String> = emptySet(),
    val gratitude: String = "",
    /** Body rhythm at the moment of check-in (CyclePhase / MensPhase / VitalityFocus
     *  name, or "" when unknown). Stored rather than recomputed so logging a new
     *  period later never silently rewrites what phase a past day was in. */
    val rhythm: String = "",
    val savedMs: Long = 0L
)

enum class WellMetric(val label: String, val emoji: String, val colorHex: String) {
    MOOD("Mood", "😊", "#F59E0B"),
    ENERGY("Energy", "⚡", "#10B981"),
    CLARITY("Clarity", "🧠", "#3B82F6"),
    PEACE("Peace", "🕊️", "#A78BFA")
}

fun DailyCheckIn.valueOf(m: WellMetric): Int = when (m) {
    WellMetric.MOOD -> mood
    WellMetric.ENERGY -> energy
    WellMetric.CLARITY -> clarity
    WellMetric.PEACE -> peace
}

/** Emoji + short word for each 1..5 rating, per metric — shared by the check-in sheet and history. */
val METRIC_SCALE: Map<WellMetric, List<Pair<String, String>>> = mapOf(
    WellMetric.MOOD to listOf("😞" to "Low", "😕" to "Meh", "🙂" to "Okay", "😊" to "Good", "😄" to "Great"),
    WellMetric.ENERGY to listOf("🪫" to "Drained", "😴" to "Low", "🙂" to "Okay", "💪" to "Good", "⚡" to "Peak"),
    WellMetric.CLARITY to listOf("🌫️" to "Foggy", "😶" to "Scattered", "🙂" to "Okay", "🎯" to "Clear", "💡" to "Sharp"),
    WellMetric.PEACE to listOf("🌪️" to "Restless", "😟" to "Uneasy", "🙂" to "Okay", "🕊️" to "Peaceful", "✨" to "Deep peace")
)

// ── Serialization (DataStore holds a JSON array string) ──────────────────────

fun serializeCheckIns(list: List<DailyCheckIn>): String {
    val arr = JSONArray()
    list.sortedBy { it.date }.takeLast(CHECKIN_HISTORY_DAYS).forEach { c ->
        arr.put(JSONObject().apply {
            put("d", c.date); put("m", c.mood); put("e", c.energy); put("c", c.clarity); put("p", c.peace)
            put("s", c.sleep); put("sy", JSONArray(c.symptoms.toList())); put("g", c.gratitude)
            put("r", c.rhythm); put("t", c.savedMs)
        })
    }
    return arr.toString()
}

fun parseCheckIns(json: String): List<DailyCheckIn> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val sy = o.optJSONArray("sy")
        DailyCheckIn(
            date = o.optString("d"),
            mood = o.optInt("m", 3).coerceIn(1, 5),
            energy = o.optInt("e", 3).coerceIn(1, 5),
            clarity = o.optInt("c", 3).coerceIn(1, 5),
            peace = o.optInt("p", 3).coerceIn(1, 5),
            sleep = o.optString("s"),
            symptoms = if (sy == null) emptySet() else (0 until sy.length()).map { sy.optString(it) }.filter { it.isNotBlank() }.toSet(),
            gratitude = o.optString("g"),
            rhythm = o.optString("r"),
            savedMs = o.optLong("t")
        ).takeIf { it.date.length == 10 }
    }.distinctBy { it.date }.sortedBy { it.date }
} catch (_: Exception) { emptyList() }

const val CHECKIN_HISTORY_DAYS = 400

/** Replaces any existing entry for the same date (re-checking in updates today). */
fun upsertCheckIn(history: List<DailyCheckIn>, c: DailyCheckIn): List<DailyCheckIn> =
    (history.filterNot { it.date == c.date } + c).sortedBy { it.date }.takeLast(CHECKIN_HISTORY_DAYS)

// ── Per-day signals from the rest of the app (prayer, steps, workouts, audio) ──

data class DaySignals(
    val prayed: Boolean = false,
    val steps: Int = 0,
    /** null when the app has no step record for that day — unknown, not "zero steps",
     *  so it's left out of the comparison instead of skewing it. */
    val stepGoalMet: Boolean? = null,
    val workedOut: Boolean = false,
    val listened: Boolean = false
)

/** A finding from the user's own data, with the day counts behind it. */
data class TrendInsight(
    val text: String,
    val metric: WellMetric,
    val delta: Double,
    val withDays: Int,
    val withoutDays: Int
)

private fun List<DailyCheckIn>.avg(m: WellMetric): Double =
    if (isEmpty()) 0.0 else sumOf { it.valueOf(m) }.toDouble() / size

/** "😣 Cramps" → "Cramps"; plain labels ("Mood swings") are left whole. */
fun symptomWords(symptom: String): String {
    val t = symptom.trim()
    val first = t.firstOrNull() ?: return t
    return if (first.isLetterOrDigit()) t else t.substringAfter(' ', t).trim().ifBlank { t }
}

private fun fmt1(d: Double): String = ((d * 10).roundToInt() / 10.0).toString()

/**
 * Compares days where something happened against days it didn't, metric by
 * metric. A finding is reported only when both groups have at least
 * [minPerGroup] logged days and the averages differ by at least [minDelta]
 * points (on the 1–5 scale) — otherwise it's noise and is left out.
 */
fun computeTrendInsights(
    checkIns: List<DailyCheckIn>,
    signals: Map<String, DaySignals>,
    minPerGroup: Int = 3,
    minDelta: Double = 0.4,
    faith: Boolean = true
): List<TrendInsight> {
    if (checkIns.size < minPerGroup * 2) return emptyList()
    val found = mutableListOf<TrendInsight>()

    fun compare(
        withLabel: String, withoutLabel: String,
        metrics: List<WellMetric>,
        predicate: (DailyCheckIn) -> Boolean?
    ) {
        val grouped = checkIns.mapNotNull { c -> predicate(c)?.let { it to c } }
        val yes = grouped.filter { it.first }.map { it.second }
        val no = grouped.filter { !it.first }.map { it.second }
        if (yes.size < minPerGroup || no.size < minPerGroup) return
        metrics.forEach { m ->
            val a = yes.avg(m); val b = no.avg(m); val d = a - b
            if (abs(d) >= minDelta) {
                val direction = if (d > 0) "higher" else "lower"
                found += TrendInsight(
                    text = "${m.emoji} Your ${m.label.lowercase()} averages ${fmt1(a)} on days $withLabel vs ${fmt1(b)} on days $withoutLabel — ${fmt1(abs(d))} points $direction (${yes.size} vs ${no.size} days).",
                    metric = m, delta = d, withDays = yes.size, withoutDays = no.size
                )
            }
        }
    }

    compare(if (faith) "you prayed" else "you did a daily practice", "you didn't", listOf(WellMetric.PEACE, WellMetric.MOOD)) { c -> signals[c.date]?.prayed }
    compare("you hit your step goal", "you didn't", listOf(WellMetric.ENERGY, WellMetric.MOOD)) { c -> signals[c.date]?.stepGoalMet }
    compare("you worked out", "you rested", listOf(WellMetric.ENERGY, WellMetric.MOOD, WellMetric.CLARITY)) { c -> signals[c.date]?.workedOut }
    compare(if (faith) "you used Sanctuary" else "you did a calm session", "you didn't", listOf(WellMetric.PEACE)) { c -> signals[c.date]?.listened }
    compare("you slept well", "you slept poorly", listOf(WellMetric.ENERGY, WellMetric.CLARITY, WellMetric.MOOD)) { c ->
        when (c.sleep) { "great" -> true; "poor" -> false; else -> null }
    }
    compare("you wrote a gratitude", "you didn't", listOf(WellMetric.MOOD, WellMetric.PEACE)) { c -> c.gratitude.isNotBlank() }

    // Symptoms: for each symptom logged on enough days, the metric it moves most.
    val symptomCounts = checkIns.flatMap { it.symptoms }.groupingBy { it }.eachCount()
    symptomCounts.filter { it.value >= minPerGroup }.keys.forEach { symptom ->
        val yes = checkIns.filter { symptom in it.symptoms }
        val no = checkIns.filter { symptom !in it.symptoms }
        if (no.size < minPerGroup) return@forEach
        val worst = WellMetric.values().map { m -> m to (yes.avg(m) - no.avg(m)) }.minByOrNull { it.second } ?: return@forEach
        if (worst.second <= -minDelta) {
            val clean = symptomWords(symptom).lowercase()
            found += TrendInsight(
                text = "${worst.first.emoji} On days you noted \u201C$clean\u201D, your ${worst.first.label.lowercase()} averages ${fmt1(yes.avg(worst.first))} vs ${fmt1(no.avg(worst.first))} otherwise (${yes.size} vs ${no.size} days).",
                metric = worst.first, delta = worst.second, withDays = yes.size, withoutDays = no.size
            )
        }
    }

    return found.sortedByDescending { abs(it.delta) }
}

/** Average of each metric per rhythm (cycle phase, men's phase, or vitality day), with day counts. */
data class RhythmAverages(val rhythm: String, val days: Int, val averages: Map<WellMetric, Double>)

fun averagesByRhythm(checkIns: List<DailyCheckIn>, minDays: Int = 2): List<RhythmAverages> =
    checkIns.filter { it.rhythm.isNotBlank() }
        .groupBy { it.rhythm }
        .filter { it.value.size >= minDays }
        .map { (rhythm, list) -> RhythmAverages(rhythm, list.size, WellMetric.values().associateWith { list.avg(it) }) }

/** Values for [metric] on each of [dates] (null where the user didn't check in), for charts. */
fun metricSeries(checkIns: List<DailyCheckIn>, metric: WellMetric, dates: List<String>): List<Float?> {
    val byDate = checkIns.associateBy { it.date }
    return dates.map { d -> byDate[d]?.valueOf(metric)?.toFloat() }
}

/** Consecutive days with a check-in, ending today (or yesterday, if today isn't logged yet). */
fun checkInStreak(checkIns: List<DailyCheckIn>, today: String): Int {
    val dates = checkIns.map { it.date }.toSet()
    var cursor = if (today in dates) today else shiftDate(today, -1)
    var streak = 0
    while (cursor in dates) { streak++; cursor = shiftDate(cursor, -1) }
    return streak
}

/**
 * The one-line "instant insight" shown right after saving a check-in: today's
 * biggest move against the user's own trailing 7-day average. Honest when
 * there's not enough history yet.
 */
fun instantInsight(today: DailyCheckIn, history: List<DailyCheckIn>): String {
    val prior = history.filter { it.date < today.date }.takeLast(7)
    if (prior.size < 3) {
        val left = 3 - prior.size
        return "Saved. Check in $left more day${if (left == 1) "" else "s"} and your personal trends start to appear."
    }
    val deltas = WellMetric.values().map { m -> m to (today.valueOf(m) - prior.avg(m)) }
    val (m, d) = deltas.maxByOrNull { abs(it.second) }!!
    return when {
        abs(d) < 0.5 -> "Right in line with your week — steady is good."
        d > 0 -> "${m.emoji} ${m.label} is up ${fmt1(d)} on your 7-day average. Notice what's different today."
        else -> "${m.emoji} ${m.label} is ${fmt1(-d)} below your 7-day average — today's plan is adjusted to go easier."
    }
}

/**
 * A yyyy-MM-dd day as "Dec 10, 2026": read and written in one time zone, so the day shown is the day saved on every phone
 * (reading it at UTC midnight and writing it in the phone's zone showed the day before across the Americas).
 */
fun prettyYmd(ymd: String, pattern: String = "MMM d, yyyy"): String = runCatching {
    val utc = java.util.TimeZone.getTimeZone("UTC")
    val parse = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = utc; isLenient = false }
    java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply { timeZone = utc }.format(parse.parse(ymd)!!)
}.getOrDefault(ymd)

/**
 * A yyyy-MM-dd day as the Material date picker's millis (that day's UTC midnight), so the picker highlights that day on
 * every phone. Passing "now" instead highlights tomorrow from about 7 pm in the US (it is already tomorrow in UTC).
 */
fun pickerMillis(ymd: String): Long? = runCatching {
    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC"); isLenient = false }.parse(ymd)?.time
}.getOrNull()

/** yyyy-MM-dd shifted by [days] (negative = earlier). Pure calendar math in UTC, so DST never skews it. */
fun shiftDate(ymd: String, days: Int): String = try {
    val p = ymd.split("-").map { it.toInt() }
    val c = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
    c.clear(); c.set(p[0], p[1] - 1, p[2]); c.add(java.util.Calendar.DAY_OF_YEAR, days)
    "%04d-%02d-%02d".format(c.get(java.util.Calendar.YEAR), c.get(java.util.Calendar.MONTH) + 1, c.get(java.util.Calendar.DAY_OF_MONTH))
} catch (_: Exception) { ymd }

/** The [count] dates ending at [endDate] inclusive, oldest first. */
fun lastNDates(endDate: String, count: Int): List<String> = (count - 1 downTo 0).map { shiftDate(endDate, -it) }

// ── Coach session log (workouts finished in the guided player) ──────────────

data class CoachSession(
    val date: String,
    val routineId: String,
    val kind: MoveKind,
    val minutes: Int,
    val completedMs: Long
)

fun serializeCoachLog(list: List<CoachSession>): String {
    val arr = JSONArray()
    list.sortedBy { it.completedMs }.takeLast(240).forEach { s ->
        arr.put(JSONObject().apply {
            put("d", s.date); put("id", s.routineId); put("k", s.kind.name); put("min", s.minutes); put("t", s.completedMs)
        })
    }
    return arr.toString()
}

fun parseCoachLog(json: String): List<CoachSession> = try {
    val arr = JSONArray(json)
    (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val kind = try { MoveKind.valueOf(o.optString("k")) } catch (_: Exception) { return@mapNotNull null }
        CoachSession(o.optString("d"), o.optString("id"), kind, o.optInt("min"), o.optLong("t"))
    }
} catch (_: Exception) { emptyList() }

/** Sanctuary listening history: "yyyy-MM-dd~journeyId|..." (most recent 240). */
fun parseSanctuaryLog(raw: String): List<Pair<String, String>> =
    raw.split("|").mapNotNull { e -> e.split("~").takeIf { it.size == 2 }?.let { it[0] to it[1] } }

fun serializeSanctuaryLog(list: List<Pair<String, String>>): String =
    list.takeLast(240).joinToString("|") { "${it.first}~${it.second}" }

/** Builds the per-day signal map the trend analytics compare against. */
fun buildDaySignals(
    dates: Collection<String>,
    prayerDays: Set<String>,
    stepHistory: Map<String, Int>,
    stepGoal: Int,
    coachLog: List<CoachSession>,
    sanctuaryLog: List<Pair<String, String>>
): Map<String, DaySignals> {
    val workoutDays = coachLog.map { it.date }.toSet()
    val listenDays = sanctuaryLog.map { it.first }.toSet()
    return dates.associateWith { d ->
        val steps = stepHistory[d]
        DaySignals(
            prayed = d in prayerDays,
            steps = steps ?: 0,
            stepGoalMet = steps?.let { it >= stepGoal },
            workedOut = d in workoutDays,
            listened = d in listenDays
        )
    }
}
