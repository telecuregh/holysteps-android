package com.holysteps.app.data

/**
 * What may go to the AI service (privacy promise, S4). Pure, so it is tested on a computer (AiDataUseTest).
 *
 *  - "Use smart features" (AppState.aiFeaturesOn) is OFF until the person turns it on. Off: nothing is sent at all.
 *  - On, by default only what the person types in a chat goes. No name, goals or gender, no steps, walks, scores or
 *    plans, and no AI-written daily notes (those are written on the phone instead).
 *  - "Use my data with AI" (AppState.aiUseMyData, off by default) adds the profile and activity context (steps, walks,
 *    today's plan) and turns on the AI-written notes and the walk check.
 *  - "Use my health info in coaching" (aiHealthContext, its own consent) adds cycle, mood, journal and ring data, and
 *    only together with "Use my data with AI".
 */
object AiDataUse {
    const val SWITCH_TITLE = "Use my data with AI"
    const val SWITCH_ON = "On: your name, goals, steps, walks and today's plan go with chat questions, and the daily notes and walk check are written by AI."
    const val SWITCH_OFF = "Off: only what you type in a chat is sent. Daily notes are written on your phone."
    const val SWITCH_AI_OFF = "Smart features are off, so nothing is sent."
    const val WALK_CHECK_NEEDS_DATA = "A coach note on this walk sends its distance, time and pace to the AI service. Turn on \"Use my data with AI\" in Profile to use it."

    /** One-time notice for someone who already used AI before this change: AI stays on, "Use my data" starts off. */
    const val KEPT_ON_NOTICE = "AI chat is still on. It now sends only what you type. To include your name, goals, steps and walks, turn on \"Use my data with AI\" in Profile."

    /**
     * Owner rule (Dec 8, 23:25): someone who already used AI keeps it on; only "Use my data" starts off. Earlier
     * versions had AI on by default and saved nothing until the person changed the switch, so "already used" is read
     * from what only the AI leaves behind: a saved chat (either mode) or an AI-written coach note.
     */
    fun usedBefore(chatJson: String?, wellnessChatJson: String?, coachNoteDate: String?): Boolean {
        fun hasMessages(j: String?) = !j.isNullOrBlank() && j.trim() != "[]"
        return hasMessages(chatJson) || hasMessages(wellnessChatJson) || !coachNoteDate.isNullOrBlank()
    }

    /** AI-written daily notes (reflection, coach note) and the walk check: these send activity data, so both switches. */
    fun mayUseActivity(aiOn: Boolean, useMyData: Boolean): Boolean = aiOn && useMyData

    /**
     * Health details (cycle, mood, journal, prayer text, ring numbers): never, since 1.4.392 (subpoena-free, owner rule
     * "health data never leaves the phone"). Only what the person types in a chat message goes; the old "Use my health
     * info in coaching" switch is gone and the server discards any healthContext an older app sends.
     */
    @Suppress("UNUSED_PARAMETER")
    fun mayUseHealth(aiOn: Boolean, useMyData: Boolean, healthOn: Boolean): Boolean = false

    /** The profile a chat prompt is built from: with "Use my data with AI" off, nothing personal (no name, goals or gender). */
    fun chatProfile(user: UserProfile, useMyData: Boolean): UserProfile =
        if (useMyData) user else user.copy(name = "", goals = emptySet(), gender = UserGender.UNSET)
}
