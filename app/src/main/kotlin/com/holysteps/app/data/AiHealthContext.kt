package com.holysteps.app.data

/**
 * Privacy boundary for AI. Only words deliberately typed in AI Chat may be sent to a provider. Everything else stays
 * on the phone. Legacy prompt helpers remain during migration but now return no provider context.
 */
object AiHealthContext {
    /** Shown on every AI chat surface. */
    const val AI_LABEL = "AI, not a person. Not therapy or medical advice."

    const val CONSENT_TITLE = "Your app data stays on this phone"
    const val CONSENT_INTRO = "AI receives only the words you deliberately type in AI Chat. Cycle, pregnancy, health, mood, journal, prayer, steps, sleep and wearable data are never sent to AI."
    val SENT_ITEMS = listOf(
        "Profile, goals and faith choices stay on this phone",
        "Cycle, pregnancy and health logs stay on this phone",
        "Journal, prayer, steps, sleep and wearable data stay on this phone",
        "Automatic coach notes and reflections are generated on this phone",
    )
    const val CONSENT_OFF_NOTE = "Only text you choose to type in AI Chat leaves the phone for an AI response."
    const val CONSENT_PROVIDER_NOTE = "Typed AI Chat is sent through HolySteps' server to an approved API provider. Do not type anything you do not want sent to that provider."

    // ── Chat system prompts ──────────────────────────────────────────────────────────────────────────────────

    /** The life-stage sentence for a woman's chat prompt: only with health context on. */
    @Suppress("UNUSED_PARAMETER")
    fun lifeStageClause(lifeStage: LifeStage, healthOn: Boolean): String = ""

    /**
     * The health lines of the chat's "what you know about them" block. Empty with health context off.
     * [rhythm] body rhythm label, [patterns] patterns found in their own logs, [easyDay] the app's easy-day reasons,
     * [sleep] their sleep rating, [stressors] named stressors, [ringLine] the ring/watch summary.
     */
    fun contextHealthLines(
        healthOn: Boolean, rhythm: String, patterns: List<String> = emptyList(), easyDay: String? = null,
        sleep: String = "", stressors: List<String> = emptyList(), ringLine: String? = null,
    ): List<String> {
        return emptyList()
    }

    /** Legacy prompt shape. [health] is now always null. */
    data class Prompt(val message: String, val health: String?)

    /** Health and app context never enter an AI request. */
    @Suppress("UNUSED_PARAMETER")
    fun healthText(healthOn: Boolean, lines: List<String>): String? = null

    // ── Daily reflection / insight ───────────────────────────────────────────────────────────────────────────

    data class Daily(
        val healthOn: Boolean,
        val faith: Boolean,
        val rhythm: String,
        val steps: Int,
        val stepGoal: Int,
        val streak: Int,
        val spiritual: Int,
        val physical: Int,
        val rhythmScore: Int,
        val openPrayers: List<String>,
        val journalToday: String?,
    )

    private const val SCORE_NOTE = "(these scores measure progress so far TODAY, not health or fitness: a low physical score early in the day only means few steps yet. Never call it a sign the body is worn out or needs a break, and never quote the numbers)"

    fun dailySignals(d: Daily): Prompt {
        return Prompt(if (d.faith) "Use the on-device devotional fallback." else "Use the on-device daily insight fallback.", null)
    }

    // ── Coach note ───────────────────────────────────────────────────────────────────────────────────────────

    data class Coach(
        val healthOn: Boolean,
        val faith: Boolean,
        val deep: Boolean,
        val rhythm: String,
        val rhythmTip: String,
        val steps: Int,
        val stepGoal: Int,
        val physical: Int,
        val rhythmScore: Int,
        val overall: Int,
        val scoreLabel: String,
        val planLine: String,
        /** Today's check-in already written as "mood 3, energy 2, ..." or null when there's none. */
        val checkIn: String?,
        val sleep: String,
        val stressors: List<String>,
        val journal: String?,
    )

    fun coachSignals(c: Coach): Prompt {
        return Prompt("Use the on-device coach fallback.", null)
    }

    /** The personal-context rule in the coach prompt: never promise context the AI wasn't given. */
    @Suppress("UNUSED_PARAMETER")
    fun coachDepthRule(healthOn: Boolean, deep: Boolean): String = "- No app, profile or health context is available to AI."

    /** A journal entry for a reflection: the entry itself goes only in the health details. */
    @Suppress("UNUSED_PARAMETER")
    fun journalPrompt(text: String): Prompt = Prompt("Use the on-device journal reflection.", null)

    /** A journal entry goes to the AI for a reflection only with health context on. */
    @Suppress("UNUSED_PARAMETER")
    fun journalMayUseAi(aiOn: Boolean, healthOn: Boolean): Boolean = false
}
