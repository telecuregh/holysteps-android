package com.holysteps.app.audio

import android.content.Context
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.delay

/** Pack ids for the lines outside the Sanctuary, Bible and workout-routine packs. All of them are recorded by Grace. */
object GraceExtras {
    /** Every journey-stop story on the walking map. */
    const val STORIES = "stories"
    /** The verses and prayers of "Pray about…". */
    const val PRAYERS = "prayer_guide"
    /** Program steps, walk-plan phases and Form Coach cues. */
    const val COACH = "coach_cues"
    /** The prayers of a prayer walk, each with the kind of place where its name would be. */
    const val PRAYER_WALK = "prayer_walk"
}

/** Reads text aloud in Grace's voice from a recording pack. The phone's own voice is never used. */
object GraceReader {
    private const val GRACE = "af_heart"

    /**
     * Plays [lines] one after another with [gapMs] between them. Returns false when Grace's recordings couldn't be
     * loaded; a single line with no recording is skipped. Cancel the calling coroutine to stop.
     */
    suspend fun read(ctx: Context, packId: String, lines: List<String>, gapMs: Long = 700): Boolean {
        val pack = VoicePacks.ensure(ctx, GRACE, packId) ?: return false
        lines.forEachIndexed { i, line ->
            if (!(I18n.spanish && VoicePacks.play(pack, tr(line)))) VoicePacks.play(pack, line)
            if (i < lines.lastIndex) delay(gapMs)
        }
        return true
    }
}
