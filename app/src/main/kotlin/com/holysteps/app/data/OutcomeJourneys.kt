package com.holysteps.app.data

/**
 * Outcome-first paths through features HolySteps already has. These are a discovery layer, not duplicate content:
 * every step opens the real feature, and the feature keeps its own access rules and safety behavior.
 * Journeys built on prayer and Scripture are [OutcomeJourney.faith] and show only in Faith mode ([forMode]).
 */
data class OutcomeJourneyStep(val id: String, val title: String, val detail: String, val route: String)

data class OutcomeJourney(
    val id: String,
    val emoji: String,
    val title: String,
    val outcome: String,
    val days: Int,
    val steps: List<OutcomeJourneyStep>,
    /** Built on prayer or Scripture: shown only in Faith mode, never in Wellness mode. */
    val faith: Boolean = false,
)

object OutcomeJourneys {
    val all = listOf(
        OutcomeJourney("sleep_tonight", "🌙", "Better Sleep Tonight", "Build a calmer evening and make tonight easier.", 1, listOf(
            OutcomeJourneyStep("light", "Set your body clock", "Use Morning Light to strengthen tonight's sleep signal.", "morning_light"),
            OutcomeJourneyStep("breathe", "Slow your breathing", "Measure your pace, then follow a slower rhythm.", "breath_pace"),
            OutcomeJourneyStep("bedtime", "Choose your bedtime tools", "Open sleep sounds, stories and a bedtime reminder.", "sleep"),
        )),
        OutcomeJourney("walk_with_god", "🙏", "Stronger Walk With God", "Turn Scripture, prayer and walking into a daily rhythm.", 7, listOf(
            OutcomeJourneyStep("devotional", "Begin with today's devotional", "Read, reflect and pray with one focused passage.", "devotional"),
            OutcomeJourneyStep("prayers", "Name what you are praying for", "Keep people and needs in your private Prayer List.", "prayer_list"),
            OutcomeJourneyStep("walk", "Take a Prayer Walk", "Move your body while guided prayer prompts keep you present.", "prayer_walk"),
            OutcomeJourneyStep("bible", "Continue in Scripture", "Read or listen to the chapter that meets you today.", "bible"),
        ), faith = true),
        OutcomeJourney("break_habit", "🛡️", "Break a Habit", "Prepare for urges, add support and recover without hiding.", 7, listOf(
            OutcomeJourneyStep("plan", "Build your private Freedom plan", "Choose the habit, your reasons and the next right step.", "freedom"),
            OutcomeJourneyStep("urge", "Practice the urge tool", "Use the in-the-moment flow before a difficult moment arrives.", "freedom_urge"),
            OutcomeJourneyStep("circle", "Add healthy accountability", "Use a Habit Circle or a trusted partner for support.", "habit_circles"),
        )),
        OutcomeJourney("understand_cycle", "🌸", "Understand My Cycle", "See dates, symptoms and patterns together without guesswork.", 30, listOf(
            OutcomeJourneyStep("overview", "Set up your cycle", "Add your recent period so predictions start with real dates.", "cycle"),
            OutcomeJourneyStep("log", "Log mood and tests", "Capture a small daily signal instead of relying on memory.", "cycle_log"),
            OutcomeJourneyStep("severity", "Track symptom severity", "Rate pain and mood consistently for a clearer pattern.", "symptom_severity"),
            OutcomeJourneyStep("trends", "Review the pattern", "See how cycle, mood, sleep and energy move together.", "trends"),
        )),
        OutcomeJourney("mens_strength", "💪", "Men's Strength and Wellness", "Combine training, recovery and age-aware checkups.", 28, listOf(
            OutcomeJourneyStep("health", "Check your Men's Wellness view", "See age-aware checkups, energy and practical wellness guidance.", "mens_health"),
            OutcomeJourneyStep("strength", "Record your starting strength", "Log sets and reps so improvement becomes visible.", "strength_log"),
            OutcomeJourneyStep("program", "Choose a workout program", "Follow a structured plan that can adapt to your readiness.", "programs"),
            OutcomeJourneyStep("body", "Notice recovery signals", "Track energy, pain and rest days before the next session.", "body"),
        )),
        OutcomeJourney("new_parent", "🍼", "New Parent Support", "Share the load, protect rest and notice when help is needed.", 14, listOf(
            OutcomeJourneyStep("checkin", "Start with a parent check-in", "Use the postpartum and new-parent support tools for how you are doing.", "new_parents"),
            OutcomeJourneyStep("help", "Make the invisible work visible", "Create a practical helper list for meals, chores and rest.", "np_helpers"),
            OutcomeJourneyStep("nights", "Plan the night shift", "Agree who is on duty so each adult gets protected sleep.", "np_nights"),
            OutcomeJourneyStep("baby", "Track the baby's day", "Keep feeds, sleep, diapers and growth in one private place.", "baby"),
        )),
        OutcomeJourney("walk_pray_recover", "👣", "Walk, Pray and Recover", "Use one gentle loop for movement, prayer and recovery.", 7, listOf(
            OutcomeJourneyStep("readiness", "Check how your body feels", "Let energy and pain guide how hard today should be.", "body"),
            OutcomeJourneyStep("walk", "Take a Prayer Walk", "Walk with guided prayer prompts and no pace pressure.", "prayer_walk"),
            OutcomeJourneyStep("breathe", "Settle after the walk", "Slow your breathing before you return to the day.", "breath_pace"),
            OutcomeJourneyStep("sleep", "Protect tonight's recovery", "Choose a sound, story or reminder that supports rest.", "sleep"),
        ), faith = true),
    )

    fun byId(id: String): OutcomeJourney? = all.firstOrNull { it.id == id }

    /** The journeys for this content mode: Wellness mode never sees the prayer and Scripture journeys. */
    fun forMode(faith: Boolean): List<OutcomeJourney> = all.filter { faith || !it.faith }
}
