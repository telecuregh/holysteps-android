package com.holysteps.app.data

/**
 * What the AI may be told about a person's health.
 *
 * "Use smart features" (aiFeaturesOn) turns the AI itself on or off. Health context is a separate, explicit choice
 * ("Use my health info in coaching", [PrefKeys.AI_HEALTH_CONTEXT]), off by default: until the person turns it on, no
 * prompt carries their cycle phase or day, perimenopause or menopause status, mood check-ins, named stressors, journal
 * or prayer text, or ring and watch numbers. The AI still answers what they type in a chat themselves.
 *
 * The prompt pieces that could carry health data are built here, from plain values, so they can be tested both ways.
 */
object AiHealthContext {
    /** Shown on every AI chat surface. */
    const val AI_LABEL = "AI, not a person. Not therapy or medical advice."

    const val CONSENT_TITLE = "Use my health info in coaching"
    const val CONSENT_INTRO = "Coach notes, the daily reflection, chats and journal reflections are written by an AI service " +
        "through HolySteps' server. If you turn this on, these details go with each request so the " +
        "answers fit your day:"
    /** Exactly what is sent when health context is on (and nothing here is sent when it's off). */
    val SENT_ITEMS = listOf(
        "Your cycle phase and cycle day, or that cycle tracking is paused",
        "Perimenopause or menopause status",
        "Your mood check-ins (mood, energy, clarity, calm, sleep)",
        "Stressors you named to the coach",
        "Your journal text and open prayer requests",
        "Ring and watch numbers (sleep, heart rate, readiness), if you connected one and allowed it there",
    )
    const val CONSENT_OFF_NOTE = "Off (the default): none of this is sent. Smart features still work from your steps, " +
        "walks and what you type in a chat. Journal reflections are written on your phone instead. " +
        "You can turn this off any time in Profile, Settings."
    const val CONSENT_PROVIDER_NOTE = "HolySteps never sends your request to a free AI tier. An approved API provider receives it to generate the answer and for limited safety monitoring under its terms; API content is not used to train its models. HolySteps doesn't sell it or use it for ads."

    // ── Chat system prompts ──────────────────────────────────────────────────────────────────────────────────

    /** The life-stage sentence for a woman's chat prompt: only with health context on. */
    fun lifeStageClause(lifeStage: LifeStage, healthOn: Boolean): String = if (!healthOn) "" else when (lifeStage) {
        LifeStage.POSTMENOPAUSE -> " She is post-menopausal: never refer to periods, cycle phases, ovulation or fertility unless she brings them up; strength, bone and heart health, sleep, and this season of life are relevant."
        LifeStage.PERIMENOPAUSE -> " She is in perimenopause: her cycles may be irregular and she may have hot flashes, poor sleep or mood changes."
        LifeStage.CYCLING -> ""
    }

    /**
     * The health lines of the chat's "what you know about them" block. Empty with health context off.
     * [rhythm] body rhythm label, [patterns] patterns found in their own logs, [easyDay] the app's easy-day reasons,
     * [sleep] their sleep rating, [stressors] named stressors, [ringLine] the ring/watch summary.
     */
    fun contextHealthLines(
        healthOn: Boolean, rhythm: String, patterns: List<String> = emptyList(), easyDay: String? = null,
        sleep: String = "", stressors: List<String> = emptyList(), ringLine: String? = null,
    ): List<String> {
        if (!healthOn) return emptyList()
        val out = mutableListOf<String>()
        rhythm.takeIf { it.isNotBlank() }?.let { out += "Body rhythm today: $it." }
        patterns.forEach { out += "A pattern in their own logs (an association, not a cause): $it" }
        easyDay?.let { out += "The app suggests an easy day today ($it). Encourage rest, an easy walk, water and an early night rather than pushing." }
        if (sleep.isNotBlank()) out += "Sleep last night (their own rating): $sleep."
        if (stressors.isNotEmpty()) out += "What they've said is weighing on them: " + stressors.takeLast(3).joinToString("; ") { it.take(80) } + "."
        ringLine?.let { out += it }
        return out
    }

    /**
     * A request's two parts: [message], which never carries health details, and [health], the health details that go
     * only in the server's separate `healthContext` field (with `healthConsent: true`), or null when health context is off.
     */
    data class Prompt(val message: String, val health: String?)

    /** Joins health lines into the healthContext text (the server keeps at most 1,500 characters), or null for none. */
    fun healthText(healthOn: Boolean, lines: List<String>): String? =
        if (!healthOn) null else lines.filter { it.isNotBlank() }.joinToString("\n") { "- $it" }.take(1500).ifBlank { null }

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
        val message = buildString {
            append("Today's real signals for this user:\n")
            append("- Steps so far: ${d.steps} of a ${d.stepGoal} daily goal\n")
            if (d.faith) {
                append("- Prayer streak: ${d.streak} day(s)\n")
                append("- Spiritual score today: ${d.spiritual}/100, physical: ${d.physical}/100 $SCORE_NOTE\n")
            } else {
                append("- Daily practice streak: ${d.streak} day(s)\n")
                append("- Mind score today: ${d.spiritual}/100, physical: ${d.physical}/100 $SCORE_NOTE\n")
            }
            if (d.healthOn) append("- More signals they chose to share are in the health details.\n")
            append(if (d.faith) "Write today's devotional grounded in at least one of these real signals." else "Write today's insight grounded in at least one of these real signals.")
        }
        val health = healthText(d.healthOn, listOfNotNull(
            "Body rhythm/phase: ${d.rhythm}".takeIf { d.rhythm.isNotBlank() },
            "Body-rhythm score today: ${d.rhythmScore}/100",
            d.openPrayers.takeIf { it.isNotEmpty() }?.let { (if (d.faith) "Open prayer requests: " else "Intentions they are working on: ") + it.joinToString("; ") },
            d.journalToday?.takeIf { it.isNotBlank() }?.let { "Today's journal entry, for emotional tone ONLY, never quote it: $it" },
        ))
        return Prompt(message, health)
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
        val message = buildString {
            append("Today's real signals for this user:\n")
            append("- Steps so far: ${c.steps} of a ${c.stepGoal} daily goal\n")
            append("- Whole-Person Daily Score — physical: ${c.physical}/100, overall: ${c.overall}/100 (${c.scoreLabel}) $SCORE_NOTE\n")
            append("- Today's coach plan: ${c.planLine}\n")
            if (c.healthOn) append("- More signals they chose to share are in the health details.\n")
            append("Write today's coaching plan grounded in at least one concrete signal.")
        }
        val health = healthText(c.healthOn, listOfNotNull(
            "Body rhythm/phase: ${c.rhythm} — ${c.rhythmTip}".takeIf { c.rhythm.isNotBlank() },
            "Rhythm score today: ${c.rhythmScore}/100",
            if (c.checkIn != null) "Today's check-in (1-5): ${c.checkIn}" else "No check-in yet today",
            c.sleep.takeIf { c.deep && it.isNotBlank() }?.let { "Sleep quality logged today: $it" },
            c.stressors.takeIf { c.deep && it.isNotEmpty() }?.let { "Stressors they named to their coach recently: ${it.joinToString("; ")}" },
            c.journal?.takeIf { c.deep && it.isNotBlank() }?.let { "Their most recent journal entry, for emotional tone ONLY, never quote it: ${it.take(600)}" },
        ))
        return Prompt(message, health)
    }

    /** The personal-context rule in the coach prompt: never promise context the AI wasn't given. */
    fun coachDepthRule(healthOn: Boolean, deep: Boolean): String = when {
        healthOn && deep -> "- You have this user's personal context (named stressors, sleep, journal tone) when given — weave in the MOST relevant one specifically. Don't list every signal; pick what matters most today."
        healthOn -> "- Keep it to body rhythm/phase and today's score — don't invent personal context you weren't given."
        else -> "- You were given activity only, no health details. Keep it to steps and today's plan — don't guess at their body, mood or cycle."
    }

    /** A journal entry for a reflection: the entry itself goes only in the health details. */
    fun journalPrompt(text: String): Prompt =
        Prompt("Please write the reflection for my journal entry. The entry is in the health details I chose to share.", healthText(true, listOf("Journal entry: $text")))

    /** A journal entry goes to the AI for a reflection only with health context on. */
    fun journalMayUseAi(aiOn: Boolean, healthOn: Boolean): Boolean = aiOn && healthOn
}
