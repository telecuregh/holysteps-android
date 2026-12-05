package com.holysteps.app.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

// ═════════════════════════════════════════════════════════════════════════════
// What the numbers mean: the check on a single walk, the totals over a week/month/year, and the insights drawn from
// them. Everything here is plain arithmetic on the person's own recorded walks, so it works offline and is free.
// (The paid "AI walk check" sends a short summary of one walk to the coach for a written note; see walkAiPrompt.)
// ═════════════════════════════════════════════════════════════════════════════

const val WEEKLY_ACTIVE_TARGET_MIN = 150

enum class CheckTone { GOOD, OK, TIP }
data class CheckLine(val emoji: String, val title: String, val detail: String, val tone: CheckTone)
data class Insight(val emoji: String, val title: String, val body: String)

fun recordDate(r: WalkRecord, tz: TimeZone = TimeZone.getDefault()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = tz }.format(Date(r.startMs))

fun recordHour(r: WalkRecord, tz: TimeZone = TimeZone.getDefault()): Int =
    Calendar.getInstance(tz).apply { timeInMillis = r.startMs }.get(Calendar.HOUR_OF_DAY)

/** The deterministic check shown under every finished walk: what went well first, then tips. At most six lines. */
fun walkCheck(r: WalkRecord, unit: DistanceUnit): List<CheckLine> {
    val out = ArrayList<CheckLine>()
    if (r.activeSec < 120) {
        return listOf(CheckLine("ℹ️", "Too short to judge", "Walks under two minutes aren't scored.", CheckTone.OK))
    }
    r.warmUpDone?.let {
        out += if (it) CheckLine("🔥", "Warm-up done", "You eased in before picking up the pace, which is kinder to your joints and heart.", CheckTone.GOOD)
        else CheckLine("🔥", "Warm-up cut short", "Start the first 3 to 5 minutes at an easy pace. Cold muscles and a fast start are where most walking niggles begin.", CheckTone.TIP)
    }
    val moderate = r.paceMinutes
    if (r.movingSec >= 300) {
        out += if (moderate >= 10)
            CheckLine("⚡", "$moderate min at a moderate pace or faster",
                if (r.vigorousSec >= 60) "That is ${r.activeMinutes} of the $WEEKLY_ACTIVE_TARGET_MIN active minutes a week that health guidelines recommend: power-pace and running minutes count double."
                else "That counts toward the $WEEKLY_ACTIVE_TARGET_MIN active minutes a week that health guidelines recommend.", CheckTone.GOOD)
        else if (moderate >= 3)
            CheckLine("⚡", "$moderate min at a moderate pace", "A good start. Next time try to keep that pace for ten minutes in a row: that is what builds fitness.", CheckTone.OK)
        else
            CheckLine("🐢", "Mostly easy pace", "Easy walking is good for recovery. To count toward your weekly active minutes, add a brisk stretch (you should be able to talk, not sing).", CheckTone.TIP)
    }
    r.adherence?.let { a ->
        out += when {
            a >= 80 -> CheckLine("🎯", "$a% on target", "You held the pace this plan asked for.", CheckTone.GOOD)
            a >= 50 -> CheckLine("🎯", "$a% on target", "You hit the plan's pace about half the time. A steadier effort during the main part will lift this.", CheckTone.OK)
            else -> CheckLine("🎯", "$a% on target", "The pace fell well short of the plan. That is fine on a tired day; try an easier plan next time.", CheckTone.TIP)
        }
    }
    r.coolDownDone?.let {
        out += if (it) CheckLine("🧊", "Cool-down done", "Slowing down gradually lets your heart rate settle.", CheckTone.GOOD)
        else CheckLine("🧊", "No cool-down", "Finish with 3 to 5 minutes at an easy pace before you stop.", CheckTone.TIP)
    }
    if (r.venue == WalkVenue.OUTDOOR && !r.hasRoute) {
        out += CheckLine("📍", "No route", "Distance is estimated from your steps. Allow location for a measured distance and a map.", CheckTone.TIP)
    }
    if (r.activeSec > 0 && r.stillSec * 100 / r.activeSec >= 20) {
        out += CheckLine("⏸️", "Stopped for ${formatMinutes(r.stillSec)}", "That is ${r.stillSec * 100 / r.activeSec}% of the walk (traffic lights, phone calls, or stops to look around).", CheckTone.OK)
    }
    if (r.runSec >= 60) out += CheckLine("🏃", "You ran for ${formatMinutes(r.runSec)}", "Running is vigorous activity, which health guidelines count double.", CheckTone.OK)
    if (r.vehicleSec >= 60) out += CheckLine("🚗", "${formatMinutes(r.vehicleSec)} in a vehicle", "The phone noticed it and left that time and distance out of your walk.", CheckTone.OK)
    return out.sortedBy { it.tone.ordinal }.take(6)
}

/** The short factual summary sent to the coach for a written note. No name, no location, no route. */
fun walkAiPrompt(r: WalkRecord, unit: DistanceUnit): String {
    val bands = PaceBand.entries.mapIndexedNotNull { i, b -> r.bandSec.getOrNull(i)?.takeIf { it >= 30 }?.let { "${b.label} ${it / 60}m${it % 60}s" } }
    return buildString {
        append("Give a short, kind coaching note (4 sentences max, plain text, no lists) on this walk.\n")
        append("Plan: ${r.plan.title}${if (r.plan.isFree) "" else " (warm-up ${r.warmUpDone ?: "n/a"}, cool-down ${r.coolDownDone ?: "n/a"}, on target ${r.adherence ?: "n/a"}%)"}. ")
        append("Where: ${if (r.venue == WalkVenue.INDOOR) "indoors (at home or on a treadmill; you are not told which, so say \"indoor walk\")" else r.venue.label}. Duration ${formatMinutes(r.activeSec)}, distance ${unit.distanceText(r.distanceKm, 2)}, ${r.steps} steps, ")
        append("average ${formatSpeed(r.avgKmh, unit)} ${unit.short}/h, about ${r.kcal} kcal. ")
        if (bands.isNotEmpty()) append("Time by pace: ${bands.joinToString(", ")}. ")
        if (r.runSec >= 60) append("Ran ${r.runSec / 60} min. ")
        append("Moderate-or-faster minutes: ${r.paceMinutes}.")
    }
}

// ── Totals ──────────────────────────────────────────────────────────────────

data class PeriodStats(
    val days: Int, val steps: Long, val distanceKm: Double, val activeMin: Int, val kcal: Int, val walks: Int,
    val walkMin: Int, val bestDay: String, val bestDaySteps: Int, val avgSteps: Int, val goalDays: Int
)

/**
 * Totals for [dates]. Steps come from the daily step history (all-day steps); distance, active minutes and calories
 * come from recorded walks, so they only cover what was recorded. Active minutes are the guideline's kind: a minute
 * at moderate pace is one and a minute at power pace or running is two (see [WalkRecord.activeMinutes]).
 */
fun periodStats(dates: List<String>, stepHistory: Map<String, Int>, records: List<WalkRecord>, goal: Int, tz: TimeZone = TimeZone.getDefault()): PeriodStats {
    val set = dates.toSet()
    val inRange = records.filter { recordDate(it, tz) in set }
    var best = ""; var bestSteps = 0; var total = 0L; var goalDays = 0
    for (d in dates) {
        val s = stepHistory[d] ?: 0
        total += s
        if (s >= goal && goal > 0) goalDays++
        if (s > bestSteps) { bestSteps = s; best = d }
    }
    return PeriodStats(
        days = dates.size, steps = total,
        distanceKm = inRange.sumOf { it.distanceKm }, activeMin = inRange.sumOf { it.activeMinutes },
        kcal = inRange.sumOf { it.kcal }, walks = inRange.size, walkMin = inRange.sumOf { it.activeSec } / 60,
        bestDay = best, bestDaySteps = bestSteps,
        avgSteps = if (dates.isEmpty()) 0 else (total / dates.size).toInt(), goalDays = goalDays
    )
}

/** Monday of the week [today] (a yyyy-MM-dd string) falls in — matches iOS's WalkStore.weekActiveMinutes, which
 *  resets on Monday rather than sliding as a trailing 7-day window, so "toward your 150 this week" means the
 *  same thing on both platforms. */
fun weekStartDate(today: String): String {
    val p = today.split("-").map { it.toInt() }
    val c = java.util.GregorianCalendar(java.util.TimeZone.getTimeZone("UTC"))
    c.clear(); c.set(p[0], p[1] - 1, p[2])
    val dow = c.get(java.util.Calendar.DAY_OF_WEEK) // SUNDAY=1 .. SATURDAY=7
    return shiftDate(today, -((dow + 5) % 7))
}

fun weeklyActiveMinutes(records: List<WalkRecord>, today: String, tz: TimeZone = TimeZone.getDefault()): Int {
    val monday = weekStartDate(today)
    return records.filter { val d = recordDate(it, tz); d in monday..today }.sumOf { it.activeMinutes }
}

// ── The rest of the US activity guidelines (ODPHP, 2nd ed.): workouts count toward the 150 minutes, and muscle
// strengthening on 2 or more days a week. ─────────────────────────────────────────────────────────────────────
const val WEEKLY_STRENGTH_TARGET_DAYS = 2

/** Monday of [today]'s week through [today]. */
fun weekDatesSoFar(today: String): Set<String> {
    val monday = weekStartDate(today)
    return (0..6).map { shiftDate(monday, it) }.filter { it <= today }.toSet()
}

/**
 * Guided workout minutes on [dates] that count toward the weekly active minutes: cardio, HIIT and strength sessions.
 * Walk sessions are left out because their minutes already come from the recorded walk (no double counting).
 */
fun workoutActiveMinutes(coachLog: List<CoachSession>, dates: Set<String>): Int =
    coachLog.filter { it.date in dates && it.kind in WORKOUT_ACTIVE_KINDS && routineById(it.routineId)?.externalRoute == null }
        .sumOf { it.minutes }

private val WORKOUT_ACTIVE_KINDS = setOf(MoveKind.CARDIO, MoveKind.HIIT, MoveKind.STRENGTH)

/** Days in [dates] with muscle-strengthening work: a strength session, a program workout, a logged lift or a Form Coach set. */
fun strengthDays(coachLog: List<CoachSession>, programDates: Set<String>, liftDates: Collection<String>, formCoachDates: Collection<String>, dates: Set<String>): Int =
    (coachLog.filter { it.kind == MoveKind.STRENGTH }.map { it.date } + programDates + liftDates + formCoachDates)
        .filter { it in dates }.toSet().size

/** This week's active minutes (Monday on): recorded walks plus guided workouts. */
fun AppState.weekActiveMinutesAll(today: String = todayString()): Int =
    weeklyActiveMinutes(walkRecords, today) + workoutActiveMinutes(coachLog, weekDatesSoFar(today))

private fun formCoachDates(sets: List<FormCoachSet>): List<String> {
    val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    return sets.map { f.format(Date(it.loggedMs)) }
}

/** Strength days on [dates] from everything the app logs. */
fun AppState.strengthDaysOn(dates: Set<String>): Int =
    strengthDays(coachLog, programDates, BodyBasics.lifts.value.map { it.date }, formCoachDates(formCoachLog), dates)

/** This week's strength days (Monday on). */
fun AppState.weekStrengthDays(today: String = todayString()): Int = strengthDaysOn(weekDatesSoFar(today))

data class WalkRecords(val longestKm: WalkRecord?, val fastest: WalkRecord?, val mostSteps: WalkRecord?)

/** Personal bests among walks of at least ten minutes (a 2-minute dash isn't a pace record). */
fun walkBests(records: List<WalkRecord>): WalkRecords {
    val real = records.filter { it.venue == WalkVenue.OUTDOOR && it.hasRoute && it.movingSec >= 600 }
    return WalkRecords(
        longestKm = records.maxByOrNull { it.distanceM }?.takeIf { it.distanceM > 0 },
        fastest = real.maxByOrNull { it.avgKmh },
        mostSteps = records.maxByOrNull { it.steps }?.takeIf { it.steps > 0 }
    )
}

// ── Insights ────────────────────────────────────────────────────────────────

fun walkInsights(
    records: List<WalkRecord>, stepHistory: Map<String, Int>, goal: Int, today: String, unit: DistanceUnit,
    tz: TimeZone = TimeZone.getDefault()
): List<Insight> {
    val out = ArrayList<Insight>()
    val week = lastNDates(today, 7)
    val prevWeek = lastNDates(shiftDate(today, -7), 7)

    // 1. Weekly active minutes
    val recentWeek = records.filter { recordDate(it, tz) in week }
    if (recentWeek.isNotEmpty()) {
        val m = recentWeek.sumOf { it.activeMinutes }
        out += if (m >= WEEKLY_ACTIVE_TARGET_MIN)
            Insight("🏆", "Weekly target reached", "$m active minutes in the last 7 days: you've passed the $WEEKLY_ACTIVE_TARGET_MIN minutes health guidelines recommend.")
        else
            Insight("⏱️", "$m of $WEEKLY_ACTIVE_TARGET_MIN active minutes", "Moderate-pace or faster walking in the last 7 days (power-pace and running minutes count double). ${WEEKLY_ACTIVE_TARGET_MIN - m} more minutes reaches the weekly target.")
    }

    // 2. Pace trend: average speed of real walks, this week against last
    fun speed(rs: List<WalkRecord>): Double? {
        val real = rs.filter { it.movingSec >= 600 && it.venue == WalkVenue.OUTDOOR && it.hasRoute && it.avgKmh > 0 }
        return if (real.size >= 2) real.sumOf { it.avgKmh * it.movingSec } / real.sumOf { it.movingSec } else null
    }
    val a = speed(recentWeek); val b = speed(records.filter { recordDate(it, tz) in prevWeek })
    if (a != null && b != null && b > 0) {
        val pct = ((a - b) / b * 100).roundToInt()
        if (pct >= 3) out += Insight("📈", "You're getting faster", "Your walking pace is up $pct% on last week (${formatSpeed(a, unit)} ${unit.short}/h against ${formatSpeed(b, unit)}).")
        else if (pct <= -5) out += Insight("🌿", "A gentler week", "Your pace is down ${-pct}% on last week. Easy weeks are part of a healthy rhythm; add one brisk walk when you feel ready.")
    }

    // 3. Best time of day (last 30 days)
    val month = lastNDates(today, 30).toSet()
    val monthWalks = records.filter { recordDate(it, tz) in month }
    if (monthWalks.size >= 5) {
        fun slot(h: Int) = when (h) { in 5..10 -> "mornings"; in 11..15 -> "middays"; in 16..20 -> "evenings"; else -> "nights" }
        val top = monthWalks.groupingBy { slot(recordHour(it, tz)) }.eachCount().maxByOrNull { it.value }
        if (top != null && top.value * 100 / monthWalks.size >= 45)
            out += Insight("🕒", "You walk most in the ${top.key.removeSuffix("s")}", "${top.value} of your last ${monthWalks.size} walks were in the ${top.key.removeSuffix("s")}. Keeping a regular time is the easiest way to keep the habit.")
    }

    // 4. Warm-up habit
    val planned = monthWalks.filter { it.warmUpDone != null }
    if (planned.size >= 3) {
        val pct = planned.count { it.warmUpDone == true } * 100 / planned.size
        out += if (pct >= 80) Insight("🔥", "Great warm-up habit", "You warmed up on $pct% of your planned walks this month.")
        else Insight("🔥", "Warm-ups are slipping", "You warmed up on only $pct% of your planned walks this month. The first 3 to 5 minutes easy is the cheapest injury insurance there is.")
    }

    // 5. Goal days
    val goalDays = week.count { (stepHistory[it] ?: 0) >= goal && goal > 0 }
    val dataDays = week.count { (stepHistory[it] ?: 0) > 0 }
    if (dataDays >= 4) out += Insight("🎯", "Step goal on $goalDays of the last 7 days", if (goalDays >= 5) "That's a strong, steady week." else "A short evening walk on the days you fall short is usually enough to close the gap.")

    // 6. Strongest weekday (4+ weeks of history)
    val days28 = lastNDates(today, 28).filter { (stepHistory[it] ?: 0) > 0 }
    if (days28.size >= 21) {
        val byDow = days28.groupBy { dayOfWeekName(it) }.mapValues { (_, v) -> v.sumOf { stepHistory[it] ?: 0 } / v.size }
        val best = byDow.maxByOrNull { it.value }; val worst = byDow.minByOrNull { it.value }
        if (best != null && worst != null && best.value > worst.value * 1.3)
            out += Insight("📅", "${best.key}s are your best days", "You average %,d steps on ${best.key}s and %,d on ${worst.key}s. Try moving one walk to ${worst.key}.".format(best.value, worst.value))
    }
    return out.take(5)
}

fun dayOfWeekName(ymd: String): String {
    val c = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
    val p = ymd.split("-").map { it.toIntOrNull() ?: return "" }
    c.clear(); c.set(p[0], p[1] - 1, p[2])
    return arrayOf("Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")[c.get(Calendar.DAY_OF_WEEK) - 1]
}
