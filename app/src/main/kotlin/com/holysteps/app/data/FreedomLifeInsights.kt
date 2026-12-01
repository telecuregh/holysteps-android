package com.holysteps.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════════════════════════════════════
// Freedom — life insights.
//
// Looks across everything the person has chosen to log — urges, check-ins, slips, and (optionally) the
// sleep, mood and steps they already track in the rest of the app — and says, in plain words, what lines
// up with their hard moments, and what is going well. Everything here is computed on the phone from data
// that never leaves it, and every statement needs a minimum amount of evidence behind it: with too little
// data it says nothing rather than guessing. These are patterns in what was logged, never causes.
// ═══════════════════════════════════════════════════════════════════════════════

enum class InsightTone { HEADS_UP, PATTERN, STRENGTH }

data class LifeInsight(val id: String, val tone: InsightTone, val title: String, val body: String)

/** Day-keyed (yyyy-MM-dd) signals from the rest of the app. All optional. */
data class LifeSignals(
    val moodByDate: Map<String, Int> = emptyMap(),      // 1..5 from the daily wellbeing check-in
    val sleepByDate: Map<String, String> = emptyMap(),  // "poor" | "okay" | "great"
    val stepsByDate: Map<String, Int> = emptyMap()
)

/** Hard moments by weekday (Sunday first) and time window (morning, afternoon, evening, late night). */
data class RiskMap(val cells: List<List<Int>>, val total: Int) {
    val peak: Int get() = cells.maxOf { row -> row.max() }
}

data class WeekBucket(val hard: Int, val slips: Int)

data class LifeInsightReport(
    val insights: List<LifeInsight>,
    /** Null until there are enough hard moments for a map to mean anything. */
    val riskMap: RiskMap?,
    /** The last eight weeks, oldest first. */
    val weeks: List<WeekBucket>,
    val hardMoments: Int,
    val checkInDays: Int
) {
    /** False while there's too little logged for patterns — the screen then explains what to log. */
    val enoughData: Boolean get() = hardMoments >= MIN_MOMENTS || checkInDays >= 10
}

const val MIN_MOMENTS = 5
internal val LIFE_WINDOW_START = listOf(5, 12, 17, 21)
internal val LIFE_WINDOW_SHORT = listOf("Morning", "Afternoon", "Evening", "Late night")
private val LIFE_WINDOW_PHRASE = listOf("in the morning", "in the afternoon", "in the evening", "late at night")

internal fun lifeWindowOf(hour: Int): Int = when (hour) { in 5..11 -> 0; in 12..16 -> 1; in 17..20 -> 2; else -> 3 }

private val TRIGGER_WORD = mapOf(
    UrgeTrigger.TIRED to "tired", UrgeTrigger.LONELY to "lonely", UrgeTrigger.STRESSED to "stressed", UrgeTrigger.ANGRY to "angry",
    UrgeTrigger.BORED to "bored", UrgeTrigger.DOWN to "down", UrgeTrigger.ANXIOUS to "anxious", UrgeTrigger.CELEBRATING to "celebrating"
)

private data class Moment(val atMs: Long, val slip: Boolean)

/** Every urge, plus every slip that has no urge logged beside it (a slip is one moment, however it was recorded). */
private fun momentsOf(s: FreedomStruggle, urges: List<UrgeLog>): List<Moment> {
    val mine = urges.filter { it.struggleId == s.id }
    val out = mine.map { Moment(it.atMs, it.outcome == UrgeOutcome.SLIPPED) }.toMutableList()
    val slippedAt = mine.filter { it.outcome == UrgeOutcome.SLIPPED }.map { it.atMs }
    for (r in s.pastRuns) if (slippedAt.none { abs(it - r.endMs) <= 6 * 3_600_000L }) out += Moment(r.endMs, true)
    return out.sortedBy { it.atMs }
}

private fun median(values: List<Int>): Int {
    val v = values.sorted()
    return if (v.size % 2 == 1) v[v.size / 2] else (v[v.size / 2 - 1] + v[v.size / 2]) / 2
}

private fun pct(n: Int, d: Int): Int = if (d == 0) 0 else (n * 100.0 / d).roundToInt()

fun lifeInsightReport(
    fs: FreedomState, struggleId: String, nowMs: Long, signals: LifeSignals = LifeSignals(), zone: TimeZone = TimeZone.getDefault()
): LifeInsightReport {
    val s = fs.struggles.firstOrNull { it.id == struggleId }
        ?: return LifeInsightReport(emptyList(), null, List(8) { WeekBucket(0, 0) }, 0, 0)
    val moments = momentsOf(s, fs.urges)
    val mineCheckIns = fs.checkIns.filter { it.struggleId == s.id }
    val cal = Calendar.getInstance(zone)
    val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = zone }
    fun dateOf(ms: Long) = dayFmt.format(java.util.Date(ms))
    fun hourOf(ms: Long): Int { cal.timeInMillis = ms; return cal.get(Calendar.HOUR_OF_DAY) }
    fun weekdayOf(ms: Long): Int { cal.timeInMillis = ms; return cal.get(Calendar.DAY_OF_WEEK) - 1 }

    // ── Heat map and weekly trend ──
    val cells = List(7) { IntArray(4) }
    moments.forEach { cells[weekdayOf(it.atMs)][lifeWindowOf(hourOf(it.atMs))]++ }
    val riskMap = if (moments.size >= MIN_MOMENTS) RiskMap(cells.map { it.toList() }, moments.size) else null
    val weeks = (7 downTo 0).map { i ->
        val start = nowMs - (i + 1) * 7 * DAY_MS
        val end = nowMs - i * 7 * DAY_MS
        val inWeek = moments.filter { it.atMs > start && it.atMs <= end }
        WeekBucket(inWeek.size, inWeek.count { it.slip })
    }

    val headsUps = mutableListOf<LifeInsight>()
    val patterns = mutableListOf<LifeInsight>()
    val strengths = mutableListOf<LifeInsight>()

    val byWindow = IntArray(4)
    val byDay = IntArray(7)
    moments.forEach { byWindow[lifeWindowOf(hourOf(it.atMs))]++; byDay[weekdayOf(it.atMs)]++ }

    // ── Heads-up for right now ──
    if (moments.size >= MIN_MOMENTS) {
        val w = byWindow.indices.maxByOrNull { byWindow[it] }!!
        if (byWindow[w] >= 3 && byWindow[w] * 100 >= moments.size * 40) {
            val hour = hourOf(nowMs)
            val inIt = lifeWindowOf(hour) == w
            val soon = !inIt && ((LIFE_WINDOW_START[w] - hour + 24) % 24) in 1..3
            if (inIt || soon) {
                val day = weekdayOf(nowMs)
                val dayHard = byDay[day] >= 3 && byDay[day] * 100 >= moments.size * 30
                headsUps += LifeInsight(
                    "heads_up", InsightTone.HEADS_UP,
                    if (inIt) "You're in one of your harder stretches" else "A harder stretch is coming up",
                    "${byWindow[w]} of your ${moments.size} hard moments happened ${LIFE_WINDOW_PHRASE[w]}." +
                        (if (dayHard) " ${WEEKDAYS[day]} are also a harder day for you." else "") +
                        " Decide now what you'll do instead: leave the room, call someone, or tap “I need help now” before it builds."
                )
            }
        }
    }

    // ── When slips happen ──
    val slips = moments.filter { it.slip }
    if (slips.size >= 3) {
        val sw = IntArray(4)
        slips.forEach { sw[lifeWindowOf(hourOf(it.atMs))]++ }
        val top = sw.indices.maxByOrNull { sw[it] }!!
        if (sw[top] * 2 >= slips.size) {
            patterns += LifeInsight(
                "slip_window", InsightTone.PATTERN, "Your slips cluster ${LIFE_WINDOW_PHRASE[top]}",
                "${sw[top]} of your ${slips.size} slips happened ${LIFE_WINDOW_PHRASE[top]}. That's the stretch to plan for first: change where your phone sleeps, who you're with, or what's within reach."
            )
        }
    }

    // ── How long runs last ──
    val runs = s.pastRuns.map { ((it.endMs - it.startMs).coerceAtLeast(0L) / DAY_MS).toInt() }
    if (runs.size >= 3) {
        val med = median(runs)
        val cur = s.currentDays(nowMs)
        if (med >= 2 && cur >= 1 && cur in (med - 1)..(med + 1)) {
            headsUps += LifeInsight(
                "near_wall", InsightTone.HEADS_UP, "You're near where past runs ended",
                "Your earlier clean runs usually lasted about $med days, and you're on day $cur. That stretch has been harder for you, so add support now: check in every day and tell someone you trust."
            )
        } else if (cur >= 3 && cur > med + 1) {
            strengths += LifeInsight(
                "past_wall", InsightTone.STRENGTH, "You're past where your runs usually ended",
                "Your earlier clean runs usually lasted about $med days. You're on day $cur, further than you've usually gone."
            )
        }
        if (runs.size >= 6) {
            val last = runs.takeLast(3).average()
            val before = runs.dropLast(3).takeLast(3).average()
            if (last >= before * 1.3 && last - before >= 2.0) {
                strengths += LifeInsight(
                    "longer_runs", InsightTone.STRENGTH, "Your clean runs are getting longer",
                    "Your last three runs averaged ${last.roundToInt()} days, up from ${before.roundToInt()} before. That's real progress, even with the slips in between."
                )
            }
        }
    }

    // ── Triggers ──
    val mineUrges = fs.urges.filter { it.struggleId == s.id }
    val overallSlipRate = if (mineUrges.isEmpty()) 0.0 else mineUrges.count { it.outcome == UrgeOutcome.SLIPPED }.toDouble() / mineUrges.size
    val byTrigger = TRIGGER_WORD.keys.associateWith { t -> mineUrges.filter { t in it.triggers } }.filterValues { it.size >= 3 }
    byTrigger.entries
        .map { (t, list) -> Triple(t, list.size, list.count { it.outcome == UrgeOutcome.SLIPPED }) }
        .filter { (_, n, slipped) -> slipped >= 2 && slipped.toDouble() / n >= 0.4 && slipped.toDouble() / n >= overallSlipRate + 0.2 }
        .maxByOrNull { (_, n, slipped) -> slipped.toDouble() / n }
        ?.let { (t, n, slipped) ->
            patterns += LifeInsight(
                "trigger_hard", InsightTone.PATTERN, "Feeling ${TRIGGER_WORD[t]} is your hardest trigger",
                "You slipped on $slipped of $n urges that came when you were ${TRIGGER_WORD[t]}, against ${pct(mineUrges.count { it.outcome == UrgeOutcome.SLIPPED }, mineUrges.size)}% of urges overall. Have a plan ready for exactly that feeling."
            )
        }
    byTrigger.entries
        .map { (t, list) -> Triple(t, list.size, list.count { it.outcome != UrgeOutcome.SLIPPED }) }
        .filter { (_, n, held) -> n >= 4 && held == n }
        .maxByOrNull { (_, n, _) -> n }
        ?.let { (t, n, _) ->
            strengths += LifeInsight(
                "trigger_strong", InsightTone.STRENGTH, "You hold up well when you're ${TRIGGER_WORD[t]}",
                "You rode out or reached out on all $n urges that came when you were ${TRIGGER_WORD[t]}. Whatever you do then is working."
            )
        }

    // ── Direction of travel (two weeks against the two before) ──
    if (s.createdMs <= nowMs - 28 * DAY_MS) {
        val recent = moments.count { it.atMs > nowMs - 14 * DAY_MS && it.atMs <= nowMs }
        val prior = moments.count { it.atMs > nowMs - 28 * DAY_MS && it.atMs <= nowMs - 14 * DAY_MS }
        if (prior >= 3 && recent * 10 <= prior * 7) {
            strengths += LifeInsight(
                "fewer", InsightTone.STRENGTH, "Fewer hard moments lately",
                "You logged $recent in the last two weeks, down from $prior in the two weeks before."
            )
        } else if (recent >= 3 && recent * 10 >= prior * 14 && recent - prior >= 2) {
            patterns += LifeInsight(
                "more", InsightTone.PATTERN, "More hard moments lately",
                "You logged $recent in the last two weeks, up from $prior in the two before. That's information, not failure. Ask what changed — sleep, stress, a new routine — and lean on someone this week."
            )
        }
    }

    // ── Going quiet ──
    val firstCheckIn = mineCheckIns.minOfOrNull { it.date }
    if (firstCheckIn != null && slips.size >= 3) {
        val have = mineCheckIns.map { it.date }.toSet()
        val dayBefore = { d: String, back: Int ->
            val c = Calendar.getInstance(zone)
            c.time = dayFmt.parse(d)!!
            c.add(Calendar.DAY_OF_YEAR, -back)
            dayFmt.format(c.time)
        }
        val judged = slips.map { dateOf(it.atMs) }.filter { d -> dayBefore(d, 2) >= firstCheckIn }
        val quiet = judged.count { d -> dayBefore(d, 1) !in have && dayBefore(d, 2) !in have }
        if (judged.size >= 3 && quiet * 3 >= judged.size * 2) {
            patterns += LifeInsight(
                "quiet", InsightTone.PATTERN, "Going quiet is a warning sign",
                "$quiet of ${judged.size} slips came after two days without a check-in. A thirty-second check-in on a hard day keeps you honest and keeps help close."
            )
        }
    }

    // ── Sleep, mood and steps ──
    val engaged = (mineCheckIns.map { it.date } + moments.map { dateOf(it.atMs) }).toSortedSet()
    val hardDays = (moments.map { dateOf(it.atMs) } + mineCheckIns.filter { it.status != DayStatus.FREE }.map { it.date }).toSet()
    val today = dateOf(nowMs)
    val days = engaged.filter { it < today }
    fun compare(flagged: List<String>, others: List<String>): Pair<Int, Int>? {
        if (flagged.size < 4 || others.size < 4) return null
        val a = flagged.count { it in hardDays }.toDouble() / flagged.size
        val b = others.count { it in hardDays }.toDouble() / others.size
        if (a < 0.4 || a - b < 0.25) return null
        return (a * 100).roundToInt() to (b * 100).roundToInt()
    }
    val sleepDays = days.filter { it in signals.sleepByDate }
    compare(sleepDays.filter { signals.sleepByDate[it] == "poor" }, sleepDays.filter { signals.sleepByDate[it] != "poor" })?.let { (a, b) ->
        patterns += LifeInsight(
            "sleep", InsightTone.PATTERN, "Rough nights, harder days",
            "Hard moments showed up on $a% of the days you logged poor sleep, against $b% of other days. Sleep is part of this fight. A steady bedtime and the phone out of reach help."
        )
    }
    val moodDays = days.filter { it in signals.moodByDate }
    compare(moodDays.filter { (signals.moodByDate[it] ?: 3) <= 2 }, moodDays.filter { (signals.moodByDate[it] ?: 3) >= 3 })?.let { (a, b) ->
        patterns += LifeInsight(
            "mood", InsightTone.PATTERN, "Low days, harder days",
            "Hard moments showed up on $a% of the days you logged a low mood, against $b% of other days. When you're low, treat the whole day as higher risk and stay near people."
        )
    }
    val stepDays = days.filter { (signals.stepsByDate[it] ?: -1) >= 0 }
    if (stepDays.size >= 10) {
        val med = median(stepDays.map { signals.stepsByDate.getValue(it) })
        val low = stepDays.filter { signals.stepsByDate.getValue(it) < med }
        val high = stepDays.filter { signals.stepsByDate.getValue(it) >= med }
        compare(low, high)?.let { (a, b) ->
            patterns += LifeInsight(
                "steps", InsightTone.PATTERN, "Still days, harder days",
                "On days you walked under about ${"%,d".format(Locale.US, med)} steps, hard moments showed up on $a% of days, against $b% on more active days. A walk is one of the quickest ways to break an urge."
            )
        }
    }

    // ── Other things going right ──
    val reached = mineUrges.count { it.outcome == UrgeOutcome.REACHED_OUT }
    if (reached >= 2) {
        strengths += LifeInsight("reached_out", InsightTone.STRENGTH, "You've reached out $reached times",
            "Telling someone is the hardest step and one of the most effective. Every time counts.")
    }
    val intense = mineUrges.filter { it.intensity >= 4 }
    val intenseHeld = intense.count { it.outcome != UrgeOutcome.SLIPPED }
    if (intense.size >= 3 && intenseHeld >= 2) {
        strengths += LifeInsight("intense_held", InsightTone.STRENGTH, "You've held through the intense ones",
            "You rode out or reached out on $intenseHeld of ${intense.size} urges you rated 4 or 5 out of 5.")
    }
    val fortnightAgo = dateOf(nowMs - 13 * DAY_MS)
    val recentCheckIns = mineCheckIns.count { it.date >= fortnightAgo && it.date <= today }
    if (recentCheckIns >= 7) {
        strengths += LifeInsight("steady", InsightTone.STRENGTH, "Steady check-ins",
            "You've checked in on $recentCheckIns of the last 14 days. Showing up honestly is most of the work.")
    }

    val insights = headsUps + patterns.take(4) + strengths.take(3)
    return LifeInsightReport(insights, riskMap, weeks, moments.size, mineCheckIns.size)
}
