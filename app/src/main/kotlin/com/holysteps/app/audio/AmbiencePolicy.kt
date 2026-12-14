package com.holysteps.app.audio

/**
 * Rules for ambience (rain, creek, the Sanctuary's soundscapes), pure so they can be tested:
 *
 *  - Audio focus: another app or voice starting ducks the ambience only while it is playing, stops it when the other
 *    audio takes over for good, and never makes a paused session audible again. (Before Dec 9, 2026 a duck raised a
 *    paused session's muted rain back to 30%, so rain played with nothing on screen until something else stopped it.)
 *  - Now playing: whatever can be heard is shown in the app ("Now playing: Rain · Stop"), with its own Stop.
 */
object AmbiencePolicy {
    // AudioManager's values (kept here so the rules run in plain JVM tests).
    const val GAIN = 1
    const val LOSS = -1
    const val LOSS_TRANSIENT = -2
    const val LOSS_TRANSIENT_CAN_DUCK = -3

    enum class FocusAction {
        /** Lower to [DUCK_LEVEL] of the chosen volume. */
        DUCK,
        /** Stop for good (another player took over). */
        STOP,
        /** Pause and pick up again when focus comes back (a call, a navigation prompt). */
        PAUSE_FOR_NOW,
        /** Back to the chosen volume. */
        RESTORE,
        /** Resume what [PAUSE_FOR_NOW] paused. */
        RESUME,
        NONE,
    }

    const val DUCK_LEVEL = 0.3f

    /** What to do on a focus change, given whether the ambience is playing and whether a focus loss paused it. */
    fun onFocusChange(change: Int, playing: Boolean, pausedByFocus: Boolean): FocusAction = when (change) {
        LOSS -> if (playing || pausedByFocus) FocusAction.STOP else FocusAction.NONE
        LOSS_TRANSIENT -> if (playing) FocusAction.PAUSE_FOR_NOW else FocusAction.NONE
        LOSS_TRANSIENT_CAN_DUCK -> if (playing) FocusAction.DUCK else FocusAction.NONE
        GAIN -> when {
            pausedByFocus -> FocusAction.RESUME
            playing -> FocusAction.RESTORE
            else -> FocusAction.NONE
        }
        else -> FocusAction.NONE
    }

    // ── Now playing ──────────────────────────────────────────────────────────

    enum class Source { SANCTUARY, SPATIAL, SLEEP_SOUNDS, BIBLE, MUSIC }

    /** One thing that may be heard right now. [audible] is the only thing that decides whether it is shown. */
    data class Playing(val source: Source, val audible: Boolean, val label: String, val openRoute: String? = null)

    /** What the "Now playing" bar shows: the first audible thing, in the order given (null: nothing can be heard). */
    fun pick(candidates: List<Playing>): Playing? = candidates.firstOrNull { it.audible && it.label.isNotBlank() }

    /**
     * The Sanctuary's line: the session's title while it is narrating, or the soundscape's name once only the
     * ambience is left ("Gentle rain"). Audible whenever it is playing, including the afterglow.
     */
    fun sanctuary(active: Boolean, playing: Boolean, ambientOnly: Boolean, title: String, soundscapeLabel: String, journeyId: String): Playing =
        Playing(
            Source.SANCTUARY, audible = active && playing,
            label = if (ambientOnly || title.isBlank()) soundscapeLabel.ifBlank { title.ifBlank { "Audio" } } else title,
            openRoute = journeyId.takeIf { it.isNotBlank() }?.let { "sanctuary/$it" }
        )
}
