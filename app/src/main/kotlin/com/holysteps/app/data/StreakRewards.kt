package com.holysteps.app.data

/**
 * Points for step-goal days, the walking (step-goal) streak and step-goal challenges.
 *
 * Patent design-around P2 (owner rule: never use someone's patent). Nike's streak-reward family (US 9,375,608;
 * 11,735,308; 11,749,395; 11,798,673, in force to about 2030-2031) claims giving a reward or a streak achievement
 * notification when an athletic activity goal is met for a set number of periods. So, for the step goal only:
 *  - the walking streak stays a plain running counter on screen;
 *  - every goal day earns the same flat points, whatever the streak length (no milestone bonus, no milestone pop-up,
 *    no streak upgrade moment, no "N-day walk streak" badge);
 *  - a step-goal challenge earns flat points on each goal day it credits, with no completion bonus or pop-up.
 * Prayer, practice and check-in streaks are not athletic activity and keep their milestones (audit report 11 §3.2).
 *
 * Pure Kotlin, unit tested in StreakRewardsTest.
 */
object StreakRewards {
    /** Points for each day the step goal is reached. The same on day 1 and day 365 of a streak. */
    const val WALK_GOAL_DAY_POINTS = 20

    /** Points for each goal day a step-goal challenge credits. */
    const val STEP_CHALLENGE_DAY_POINTS = 5

    /** The points for a step-goal day. The streak length is deliberately not an input. */
    fun walkGoalDayPoints(): Int = WALK_GOAL_DAY_POINTS

    /** Points when a challenge credits a day: flat points for the step goal, nothing per day for prayer. */
    fun challengeDayPoints(metric: ChallengeMetric): Int = when (metric) {
        ChallengeMetric.STEP_GOAL -> STEP_CHALLENGE_DAY_POINTS
        ChallengeMetric.PRAYER -> 0
    }

    /** The bonus when a challenge is finished: none for the step goal; prayer keeps its bonus (5 a day, up to 100). */
    fun challengeCompletionBonus(metric: ChallengeMetric, durationDays: Int): Int = when (metric) {
        ChallengeMetric.STEP_GOAL -> 0
        ChallengeMetric.PRAYER -> (durationDays * 5).coerceIn(0, 100)
    }

    /** Whether finishing a challenge gets a celebration. Never for the step goal: its card just shows it ended. */
    fun celebratesCompletion(metric: ChallengeMetric): Boolean = metric != ChallengeMetric.STEP_GOAL
}
