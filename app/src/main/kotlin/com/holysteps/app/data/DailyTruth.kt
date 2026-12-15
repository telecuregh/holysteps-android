package com.holysteps.app.data

/**
 * HolySteps Daily Truth turns today's separate signals into one honest, plain-language reflection.
 *
 * This is deliberately deterministic and on-device. It never diagnoses, invents a feeling, or claims that one
 * signal caused another. Device provenance stays outside this model so each platform can show the exact receipt
 * supplied by Health Connect or Apple Health.
 */
object DailyTruth {
    enum class Tone { NEEDS_CONTEXT, HEAVY, RECOVERY, LOW_ENERGY, MOMENTUM, STEADY }
    enum class Action { CHECK_IN, CALM, WALK, PRAY, MORNING_LIGHT, JOURNAL }

    data class Input(
        val steps: Int = 0,
        val stepGoal: Int = 8_000,
        val hasTrustedSteps: Boolean = false,
        val sleepMinutes: Int? = null,
        val sleepRating: String = "",
        val mood: Int? = null,
        val energy: Int? = null,
        val peace: Int? = null,
        val faith: Boolean = true,
        val practiceDone: Boolean = false,
        val workedOut: Boolean = false,
        val morningLight: Boolean = false,
        val calmRmssd: Int? = null,
        val heartAvailable: Boolean = false,
        val heartOffUsual: Boolean = false,
        val heartBetterUsual: Boolean = false,
    )

    data class Result(
        val tone: Tone,
        val headline: String,
        val body: String,
        val mind: String,
        val spirit: String,
        val actionTitle: String,
        val actionDetail: String,
        val action: Action,
        val evidenceCount: Int,
        val confidence: String,
    )

    fun build(i: Input): Result {
        val hasCheckIn = i.mood != null && i.energy != null && i.peace != null
        val shortSleep = i.sleepMinutes?.let { it in 1 until 360 } == true || i.sleepRating == "poor"
        val heavy = hasCheckIn && (i.mood!! <= 2 || i.peace!! <= 2)
        val lowEnergy = i.energy?.let { it <= 2 } == true
        val momentum = i.energy?.let { it >= 4 } == true && (i.steps >= i.stepGoal / 2 || i.workedOut)

        val tone = when {
            heavy -> Tone.HEAVY
            shortSleep || i.heartOffUsual -> Tone.RECOVERY
            lowEnergy -> Tone.LOW_ENERGY
            momentum -> Tone.MOMENTUM
            !hasCheckIn -> Tone.NEEDS_CONTEXT
            else -> Tone.STEADY
        }
        val headline = when (tone) {
            Tone.HEAVY -> "Your day looks heavy. Be gentle with yourself."
            Tone.RECOVERY -> "Your body is asking for a gentler day."
            Tone.LOW_ENERGY -> "Your energy is low. Small steps count today."
            Tone.MOMENTUM -> "You have useful momentum today."
            Tone.NEEDS_CONTEXT -> "HolySteps knows part of your day, not how it feels yet."
            Tone.STEADY -> "Your day looks steady."
        }

        val body = buildList {
            when {
                i.sleepMinutes != null && i.sleepMinutes > 0 && shortSleep ->
                    add("Last night was short: ${minutes(i.sleepMinutes)} of sleep. A gentler pace makes sense today.")
                i.sleepMinutes != null && i.sleepMinutes > 0 ->
                    add("You slept ${minutes(i.sleepMinutes)} last night. That is useful context for today's pace.")
                i.sleepRating == "great" -> add("You reported sleeping well last night.")
                i.sleepRating == "okay" -> add("You reported that last night's sleep was okay.")
                i.sleepRating == "poor" -> add("You reported poor sleep last night.")
                else -> add("No sleep information is available yet, so HolySteps will not guess how rested you are.")
            }
            if (i.hasTrustedSteps) add("You have moved ${format(i.steps)} steps today. HolySteps uses one trusted total, not phone and wearable totals added together.")
            else add("No trusted step count has arrived yet today.")
            when {
                i.heartOffUsual -> add("Your connected heart signals are off your usual, which supports taking today easier.")
                i.heartBetterUsual -> add("Your connected heart signals look better than your usual today.")
                i.heartAvailable -> add("Your connected heart signals look close to your usual today.")
            }
        }.joinToString(" ")

        val mind = buildList {
            if (hasCheckIn) {
                add("You described your mood as ${word(i.mood!!)}, energy as ${word(i.energy!!)}, and peace as ${word(i.peace!!)}.")
            } else {
                add("You have not checked in yet, so HolySteps will not guess how you feel.")
            }
            i.calmRmssd?.let { add(calmWords(it)) }
        }.joinToString(" ")

        val spirit = buildList {
            if (i.faith) {
                add(if (i.practiceDone) "You recorded prayer or Scripture today." else "You have not recorded prayer or Scripture yet today.")
            } else {
                add(if (i.practiceDone) "You recorded a calming practice today." else "You have not recorded a calming practice yet today.")
            }
            if (i.morningLight) add("You also recorded morning daylight today.")
        }.joinToString(" ")

        val action: Action
        val actionTitle: String
        val actionDetail: String
        when {
            heavy -> {
                action = Action.CALM
                actionTitle = "Choose calm before pressure"
                actionDetail = if (i.faith) "Take five slow breaths, then say one honest sentence to God." else "Take five slow breaths and name what feels heaviest."
            }
            shortSleep || i.heartOffUsual || lowEnergy -> {
                action = Action.WALK
                actionTitle = "Make today gentler"
                actionDetail = "Choose an easy 10-minute walk or extra rest, and aim for an earlier night."
            }
            momentum -> {
                action = Action.WALK
                actionTitle = "Use the momentum gently"
                actionDetail = "Take a 15-minute outdoor walk before your energy drops."
            }
            !hasCheckIn -> {
                action = Action.CHECK_IN
                actionTitle = "Check in for 30 seconds"
                actionDetail = "Tell HolySteps your mood, energy and peace so today's truth can be personal."
            }
            i.faith && !i.practiceDone -> {
                action = Action.PRAY
                actionTitle = "Start with a short prayer"
                actionDetail = "One honest minute is enough."
            }
            !i.morningLight -> {
                action = Action.MORNING_LIGHT
                actionTitle = "Step into daylight"
                actionDetail = "Take a short, easy walk outside and let daylight be today's reset."
            }
            i.steps < i.stepGoal * 2 / 5 -> {
                action = Action.WALK
                actionTitle = "Take a 10-minute outdoor walk"
                actionDetail = "Easy movement is the simplest useful next step today."
            }
            else -> {
                action = Action.JOURNAL
                actionTitle = "Keep the day steady"
                actionDetail = "Pause for one minute, notice what helped, and write it down."
            }
        }

        val evidence = listOf(
            i.hasTrustedSteps,
            (i.sleepMinutes ?: 0) > 0 || i.sleepRating.isNotBlank(),
            hasCheckIn,
            i.heartAvailable || i.calmRmssd != null,
        ).count { it }
        val confidence = when (evidence) {
            0 -> "Starting point"
            1 -> "Limited picture"
            2 -> "Useful picture"
            else -> "Strong picture"
        }
        return Result(tone, headline, body, mind, spirit, actionTitle, actionDetail, action, evidence, confidence)
    }

    fun minutes(value: Int): String = when {
        value < 60 -> "$value min"
        value % 60 == 0 -> "${value / 60}h"
        else -> "${value / 60}h ${value % 60}m"
    }

    private fun word(value: Int): String = when (value) {
        1 -> "very low"
        2 -> "low"
        3 -> "okay"
        4 -> "good"
        else -> "great"
    }

    private fun calmWords(rmssd: Int): String = when {
        rmssd >= 50 -> "Your optional Calm Check suggests your body looks settled and rested."
        rmssd >= 25 -> "Your optional Calm Check suggests your body looks fairly calm."
        rmssd > 0 -> "Your optional Calm Check suggests your body looks a little stirred up."
        else -> "Your optional Calm Check received a clear pulse signal."
    }

    private fun format(value: Int): String = String.format(java.util.Locale.US, "%,d", value.coerceAtLeast(0))
}
