package com.holysteps.app.data

/**
 * What may go to the AI service (privacy promise; privacy review C2, Dec 15). Pure, so it is tested on a computer.
 *
 *  - "Use smart features" (AppState.aiFeaturesOn) is OFF until the person turns it on. Off: nothing is sent at all.
 *  - On, only what the person types in a chat goes (AiProxy.Kind.CHAT), and only while chat is available
 *    (AiAvailability: not in Teen Mode, not in the EEA/UK/Switzerland, not while AI is paused).
 *  - Nothing else ever goes: no name, goals or gender, no steps (Health Connect or the phone), walks, scores or plans,
 *    no health details. The daily reflection, coach notes, journal reflections and the walk check are written on the
 *    phone. The old "Use my data with AI" switch is gone; its saved value is kept but no longer read.
 */
object AiDataUse {
    /** One-time notice for someone who already used AI before the Dec 2026 change: AI stays on, typed chat only. */
    const val KEPT_ON_NOTICE = "AI chat is still on. It sends only what you type."

    /**
     * Owner rule (Dec 8, 23:25): someone who already used AI keeps it on. Earlier versions had AI on by default and
     * saved nothing until the person changed the switch, so "already used" is read from what only the AI leaves
     * behind: a saved chat (either mode) or an AI-written coach note.
     */
    fun usedBefore(chatJson: String?, wellnessChatJson: String?, coachNoteDate: String?): Boolean {
        fun hasMessages(j: String?) = !j.isNullOrBlank() && j.trim() != "[]"
        return hasMessages(chatJson) || hasMessages(wellnessChatJson) || !coachNoteDate.isNullOrBlank()
    }

    /** Automatic notes (daily reflection, coach note, walk check) and activity context: never sent (privacy C2). */
    @Suppress("UNUSED_PARAMETER")
    fun mayUseActivity(aiOn: Boolean, useMyData: Boolean): Boolean = false

    /** Health details (cycle, mood, journal, prayer text, ring numbers): never (subpoena-free, 1.4.392). */
    @Suppress("UNUSED_PARAMETER")
    fun mayUseHealth(aiOn: Boolean, useMyData: Boolean, healthOn: Boolean): Boolean = false
}
