package com.holysteps.app.data

import kotlin.math.roundToInt

/**
 * Pacing mode: a step goal for people with chronic pain, fatigue, ME/CFS, long COVID or fibromyalgia, where
 * doing too much on a good day leads to a crash a day or two later ("boom and bust").
 *
 * Instead of a fixed goal, today's target is learned from the person's own safe days (days that were not
 * followed by a crash), lowered after a push yesterday or on a painful or exhausted morning, and never higher
 * than their normal goal. A rest day is a real plan, not a failure: it keeps the walking streak alive.
 */
object Pacing {
    /** One morning's pacing check: pain and fatigue on 1 (none) … 5 (severe), 0 = not rated, and whether it's a planned rest day. */
    data class Day(val date: String, val pain: Int, val fatigue: Int, val rest: Boolean = false)

    data class Plan(
        /** Steps for today; 0 = rest day. */
        val target: Int,
        /** The person's usual safe level (before today's adjustments). */
        val baseline: Int,
        /** True once there were enough days to learn the baseline; false while using the cautious starter. */
        val learned: Boolean,
        val safeDays: Int,
        val rest: Boolean,
        /** Why today differs from the baseline, in plain words. */
        val reasons: List<String>,
    )

    enum class Status { OK, NEAR, OVER }

    const val MIN_LEARN_DAYS = 5
    private const val STARTER = 3000
    private const val PUSH = 1.3
    private const val LOOKBACK = 21

    fun isCrash(d: Day?): Boolean = d != null && (d.pain >= 4 || d.fatigue >= 4)

    /** Days that count as rest for the streak: planned rest, or a morning rated 5 for pain or fatigue. */
    fun restDays(days: List<Day>): Set<String> = days.filter { it.rest || it.pain >= 5 || it.fatigue >= 5 }.map { it.date }.toSet()

    /** The usual safe level: 90% of the median steps on recent days that weren't followed by a crash in the next 2 days. */
    fun baseline(stepHistory: Map<String, Int>, days: List<Day>, today: String, stepGoal: Int): Triple<Int, Boolean, Int> {
        val byDate = days.associateBy { it.date }
        val safe = (1..LOOKBACK).mapNotNull { back ->
            val date = SeasonDates.plusDays(today, -back)
            val steps = stepHistory[date] ?: return@mapNotNull null
            if (steps <= 0) return@mapNotNull null
            if (isCrash(byDate[date])) return@mapNotNull null
            // Days 1 and 2 after must have been checked and crash-free; unknown future days don't count yet.
            val next = (1..2).map { SeasonDates.plusDays(date, it) }.filter { it < today }
            if (next.isEmpty() || next.any { isCrash(byDate[it]) } || next.none { (byDate[it]?.fatigue ?: 0) > 0 }) return@mapNotNull null
            steps
        }.sorted()
        val goal = stepGoal.coerceAtLeast(1000)
        if (safe.size < MIN_LEARN_DAYS) return Triple(minOf(goal, STARTER), false, safe.size)
        val median = if (safe.size % 2 == 1) safe[safe.size / 2] else (safe[safe.size / 2 - 1] + safe[safe.size / 2]) / 2
        return Triple(round100((median * 0.9).roundToInt()).coerceIn(500, goal), true, safe.size)
    }

    fun plan(stepHistory: Map<String, Int>, days: List<Day>, today: String, stepGoal: Int): Plan {
        val (base, learned, safeDays) = baseline(stepHistory, days, today, stepGoal)
        val todayDay = days.lastOrNull { it.date == today }
        val reasons = mutableListOf<String>()
        if (todayDay?.rest == true) return Plan(0, base, learned, safeDays, true, listOf("You planned a rest day. Your streak is safe."))
        if (todayDay != null && (todayDay.pain >= 5 || todayDay.fatigue >= 5)) {
            return Plan(0, base, learned, safeDays, true, listOf("A severe ${if (todayDay.fatigue >= 5) "fatigue" else "pain"} morning. Rest today; your streak is safe."))
        }
        var m = 1.0
        if (todayDay != null && todayDay.fatigue > 0) {
            val worst = maxOf(todayDay.pain, todayDay.fatigue)
            if (worst == 4) { m *= 0.6; reasons += "High ${if (todayDay.fatigue >= todayDay.pain) "fatigue" else "pain"} this morning: 40% lower." }
            else if (worst == 3) { m *= 0.85; reasons += "Moderate ${if (todayDay.fatigue >= todayDay.pain) "fatigue" else "pain"}: 15% lower." }
        }
        val yesterday = stepHistory[SeasonDates.plusDays(today, -1)] ?: 0
        if (base > 0 && yesterday > base * PUSH) { m *= 0.8; reasons += "You did %,d steps yesterday, well over your usual. Easing off today helps avoid a crash.".format(yesterday) }
        val target = round100((base * m).roundToInt()).coerceIn(minOf(500, base), base)
        if (!learned) reasons += "A cautious starter goal. After $MIN_LEARN_DAYS days of morning checks, HolySteps learns your own safe level ($safeDays so far)."
        return Plan(target, base, learned, safeDays, false, reasons)
    }

    fun status(steps: Int, target: Int): Status = when {
        target <= 0 -> if (steps > 1500) Status.OVER else Status.OK
        steps > target * 1.1 -> Status.OVER
        steps >= target * 0.9 -> Status.NEAR
        else -> Status.OK
    }

    /** Boom and bust: how often a big day (over 130% of the usual) was followed by a crash within 2 days, vs other days. */
    data class Pattern(val pushDays: Int, val pushThenCrash: Int, val otherDays: Int, val otherThenCrash: Int) {
        val summary: String? get() = if (pushDays < 3 || otherDays < 3) null else
            "After your big days, a crash followed ${pct(pushThenCrash, pushDays)} of the time, vs ${pct(otherThenCrash, otherDays)} after steadier days."
        private fun pct(a: Int, b: Int) = "${(a * 100f / b).roundToInt()}%"
    }

    fun pattern(stepHistory: Map<String, Int>, days: List<Day>, baseline: Int, today: String): Pattern {
        val byDate = days.associateBy { it.date }
        var pd = 0; var pc = 0; var od = 0; var oc = 0
        for ((date, steps) in stepHistory) {
            if (date >= today || steps <= 0) continue
            val next = (1..2).map { byDate[SeasonDates.plusDays(date, it)] }
            if (next.all { (it?.fatigue ?: 0) == 0 }) continue
            val crash = next.any { isCrash(it) }
            if (steps > baseline * PUSH) { pd++; if (crash) pc++ } else { od++; if (crash) oc++ }
        }
        return Pattern(pd, pc, od, oc)
    }

    private fun round100(v: Int) = ((v / 100.0).roundToInt() * 100)

    // DataStore keeps "date~pain~fatigue~rest|…"
    fun parse(raw: String?): List<Day> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 3 || p[0].length != 10) null
        else Day(p[0], p[1].toIntOrNull()?.coerceIn(0, 5) ?: return@mapNotNull null, p[2].toIntOrNull()?.coerceIn(0, 5) ?: return@mapNotNull null, p.getOrNull(3) == "1")
    }.sortedBy { it.date }

    fun serialize(days: List<Day>): String =
        days.sortedBy { it.date }.distinctBy { it.date }.takeLast(400).joinToString("|") { "${it.date}~${it.pain}~${it.fatigue}~${if (it.rest) 1 else 0}" }
}

/** Today's pacing plan (only meaningful when pacing mode is on). */
fun AppState.pacingPlan(today: String = todayString()): Pacing.Plan =
    Pacing.plan(stepHistory, pacingDays, today, user.stepGoal)

/** Today is a pacing rest day: no step goal, and the walking streak rests too. */
fun AppState.pacingRestToday(today: String = todayString()): Boolean = pacingMode && pacingPlan(today).rest
