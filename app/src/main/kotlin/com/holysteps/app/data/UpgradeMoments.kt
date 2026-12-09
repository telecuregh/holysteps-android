package com.holysteps.app.data

/**
 * Upgrade offers at the right moment.
 *
 * A locked feature already opens the plans when someone taps it. This adds the other half: an offer when the person is
 * feeling good about HolySteps (they just set it up, kept a streak going, finished a week of devotionals, or moved up a
 * league), which converts far better than a locked screen. It is a card, never a wall: one tap closes it.
 *
 * The rules, so it never nags:
 *  • never for someone who already has a plan running;
 *  • each moment at most once per person (a 7-day streak offer shows once, ever);
 *  • at most one offer every [GAP_MS] (the welcome offer right after setup is the only exception);
 *  • the free week is offered while it is unused; after that the card offers the plans instead.
 *
 * Pure Kotlin (no Android), so the choice of moment is unit-tested on its own.
 */
data class UpgradeMoment(
    /** Stable id stored in the "shown" list, e.g. "streak7". */
    val kind: String,
    val emoji: String,
    val title: String,
    val body: String,
    /** What the free week (or a plan) adds for this person, 2 to 3 short lines. */
    val unlocks: List<String>,
    /** True: the main button starts the free week. False: it opens the plans. */
    val offerTrial: Boolean
)

object UpgradeMoments {
    const val GAP_MS = 72L * 3_600_000L          // at most one offer every 3 days
    val STREAK_MILESTONES = listOf(3, 7, 14, 30, 60, 100)
    /** Devotional day after which the "first week" moment fires (the day counter starts at 1). */
    const val DEVOTIONAL_WEEK_DAY = 8

    data class Inputs(
        val faith: Boolean,
        val name: String,
        val goals: Set<String>,
        val hasPlan: Boolean,
        val trialOpen: Boolean,
        val walkStreak: Int,
        val prayerStreak: Int,
        val devotionalDay: Int,
        /** A moment waiting to be shown: "welcome" or "promoted:<tier name>". Empty when none. */
        val pending: String,
        val shown: Set<String>,
        val lastShownAt: Long,
        val now: Long,
        /** Periods have stopped: offer her Vitality care, never cycle insights. */
        val afterMenopause: Boolean = false
    )

    fun pick(i: Inputs): UpgradeMoment? {
        if (i.hasPlan) return null
        val unlocks = unlocksFor(i.faith, i.goals, i.afterMenopause)
        val first = i.name.trim().substringBefore(' ').take(24)

        // Right after setup: the plan they just built, with the free week to try all of it.
        if (i.pending == "welcome" && "welcome" !in i.shown) {
            return UpgradeMoment(
                "welcome", "🕊️",
                if (first.isNotBlank()) "Your plan is ready, $first" else "Your plan is ready",
                "Here is what a plan adds to the HolySteps you just set up.",
                unlocks, NO_TRIAL_OFFER
            )
        }
        if (i.now - i.lastShownAt < GAP_MS) return null

        if (i.pending.startsWith("promoted:")) {
            val tier = i.pending.removePrefix("promoted:").ifBlank { "a new league" }
            val kind = "promoted_" + tier.lowercase().filter { it.isLetter() }
            if (kind !in i.shown) return UpgradeMoment(
                kind, "🏆", "Promoted to $tier!",
                "Your steps carried you up a league this week. Keep climbing with the coaching and plans that got you here.",
                unlocks, NO_TRIAL_OFFER
            )
        }

        // The biggest streak milestone reached and not yet celebrated.
        val streak = maxOf(i.walkStreak, i.prayerStreak)
        val prayerLed = i.faith && i.prayerStreak >= i.walkStreak
        STREAK_MILESTONES.filter { it <= streak && "streak$it" !in i.shown }.maxOrNull()?.let { m ->
            return UpgradeMoment(
                "streak$m", "🔥", "$m days in a row!",
                when {
                    prayerLed -> "You've met with God $m days running. That's how lasting habits are built."
                    i.faith -> "You've kept your walk going $m days running. Faith and fitness, one step at a time."
                    else -> "You've kept going $m days running. That's how lasting habits are built."
                },
                unlocks, NO_TRIAL_OFFER
            )
        }

        if (i.faith && i.devotionalDay >= DEVOTIONAL_WEEK_DAY && "devweek1" !in i.shown) {
            return UpgradeMoment(
                "devweek1", "📖", "A full week in the Word",
                "You've finished your first week of devotionals. There are whole plans waiting for what comes next.",
                unlocksFor(true, i.goals + "📖 Read the Bible consistently", i.afterMenopause), NO_TRIAL_OFFER
            )
        }
        return null
    }

    /** What a plan adds, matched to the goals picked during setup. Always 3 lines, most relevant first. */
    fun unlocksFor(faith: Boolean, goals: Set<String>, afterMenopause: Boolean = false): List<String> {
        val g = goals.joinToString(" ").lowercase()
        val out = LinkedHashSet<String>()
        fun has(vararg words: String) = words.any { it in g }
        if (faith && has("prayer")) out += "The full Audio Sanctuary: every guided prayer journey"
        if (faith && has("bible")) out += "Every devotional plan and Bible walking journey"
        if (has("body", "wellness")) out += if (afterMenopause) "Your full Vitality plan: menopause care, strength and heart days" else "Every cycle phase insight and your cycle report"
        if (has("stronger", "fitter", "discipline")) out += "Your Adaptive Coach and Camera Form Coach"
        if (has("walk more")) out += "Guided walk plans with month and year statistics"
        if (has("anxious", "anxiety", "calmer", "peace")) out += if (faith) "Calm check, night prayers and Bible bedtime stories" else "Calm check, bedtime stories and breathing insights"
        if (has("sleep")) out += if (faith) "Bible bedtime stories and night prayers" else "Bedtime stories, wind-downs and sleep insights"
        if (faith && has("family")) out += "Family Faith Relay for your household"
        if (has("accountability", "the man god called")) out += "The men's health plan and weekly whole-person report"
        if (has("habits", "purpose")) out += if (faith) "Unlimited Faith Chat, whenever you need guidance" else "Unlimited coach chat"
        // Fill to 3 with the strongest general benefits.
        val defaults = if (faith) listOf("Unlimited Faith Chat, whenever you need guidance", "Every devotional plan and Bible walking journey", "Your Adaptive Coach and Camera Form Coach")
        else listOf("Unlimited coach chat", "Your Adaptive Coach and Camera Form Coach", "Bedtime stories, wind-downs and sleep insights")
        for (d in defaults) { if (out.size >= 3) break; out += d }
        return out.take(3)
    }
}

/** Owner rule: no free trial is offered or promised anywhere, so upgrade moments always open the plans. */
private const val NO_TRIAL_OFFER = false
