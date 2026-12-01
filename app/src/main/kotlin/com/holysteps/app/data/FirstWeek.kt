package com.holysteps.app.data

/**
 * The first-week path: one small step a day during the 7-day free week, so a new person sees what HolySteps does.
 * Pure logic, no stored state: the day is counted from when the free week started ([UserProfile.trialUsedAt]), so it
 * adds no second trial clock and can't extend or change the trial. A missed day costs nothing; each day just shows its step.
 */
object FirstWeek {
    private const val DAY_MS = 86_400_000L
    const val DAYS = 7

    data class Step(val day: Int, val emoji: String, val title: String, val subtitle: String, val route: String)

    /** 1..7 during the free week, counted from the day it started; 0 when it never started or is over. */
    fun dayOf(startMs: Long, nowMs: Long): Int {
        if (startMs <= 0L || nowMs < startMs) return 0
        val d = ((nowMs - startMs) / DAY_MS).toInt() + 1
        return if (d in 1..DAYS) d else 0
    }

    /** The seven steps. [wellnessRoute] is the person's own wellness screen (men's, cycle or vitality), so nobody is sent to the other one. */
    fun steps(faith: Boolean, wellnessRoute: String): List<Step> = listOf(
        Step(1, "👣", "A 10-minute walk", if (faith) "Take today's verse with you." else "Start with a short walk.", "walk"),
        Step(2, if (faith) "🙏" else "🌅", if (faith) "One short prayer" else "A morning intention", "A minute, guided.", "faith"),
        Step(3, "🌙", "A sleep story tonight", "Wind down and set a bedtime reminder.", "sleep"),
        Step(4, "📊", "Add one thing to track", "Your own screen, only what fits you.", wellnessRoute),
        Step(5, if (faith) "📖" else "🎧", if (faith) "This week's sermon" else "A calming session", "Listen at your own pace.", if (faith) "faith" else "sleep"),
        Step(6, if (faith) "❓" else "📓", if (faith) "Today's Bible quiz" else "A one-line journal", "Two minutes.", if (faith) "bible_quiz" else "journal"),
        Step(7, "✨", "Your week", "See what helped you most.", "weekly_report")
    )

    fun stepFor(day: Int, faith: Boolean, wellnessRoute: String): Step? =
        steps(faith, wellnessRoute).firstOrNull { it.day == day }
}
