package com.holysteps.app.data

/**
 * A step goal from the person's own last 7 days instead of a guess. The evidence: in a 2025 Lancet Public Health
 * meta-analysis of 57 studies (Ding et al.), about 7,000 steps a day went with roughly half the risk of early death
 * of 2,000 steps, with smaller gains beyond that, so 10,000 is not a magic number. For people below 7,000 the
 * suggestion is their own usual plus about 1,000 (a step they can take this week), never above 7,000; for people
 * already there, their usual, rounded down. Pure, unit-tested.
 */
object StepGoalAdvice {
    const val ENOUGH = 7_000
    const val MIN_DAYS = 5

    data class Advice(val usual: Int, val suggested: Int, val days: Int, val line: String)

    /** The median of the last 7 days before [today] that have steps, or null with fewer than [MIN_DAYS] of them. */
    fun baseline(stepHistory: Map<String, Int>, today: String): Pair<Int, Int>? {
        val week = (1..7).mapNotNull { stepHistory[SeasonDates.plusDays(today, -it)] }.filter { it > 0 }.sorted()
        if (week.size < MIN_DAYS) return null
        return week[week.size / 2] to week.size
    }

    fun advise(stepHistory: Map<String, Int>, today: String, currentGoal: Int): Advice? {
        val (usual, days) = baseline(stepHistory, today) ?: return null
        val suggested = if (usual < ENOUGH) minOf(ENOUGH, roundUp500(usual + 1_000)).coerceAtLeast(2_000)
            else maxOf(ENOUGH, usual / 500 * 500)
        if (suggested == currentGoal) return null
        val line = if (usual < ENOUGH)
            "Your usual is about %,d steps a day. Aim for %,d this week, then add about 1,000 more each week until you reach 7,000. About 7,000 a day is linked to much lower health risks; you don't need 10,000.".format(java.util.Locale.US, usual, suggested)
        else "Your usual is about %,d steps a day, already past 7,000, the amount linked to most of the health benefit. A goal of %,d keeps you there.".format(java.util.Locale.US, usual, suggested)
        return Advice(usual, suggested, days, line)
    }

    private fun roundUp500(n: Int) = (n + 499) / 500 * 500
}
