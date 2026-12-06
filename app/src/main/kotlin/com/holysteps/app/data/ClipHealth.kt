package com.holysteps.app.data

// ═════════════════════════════════════════════════════════════════════════════
// Keeping the trainer's looping clips alive.
//
// The rules live here, free of Android classes, so they can be tested: when a clip has stopped moving and what to do
// about it, what to do when the player reports an error, and whether a downloaded clip is whole.
// ═════════════════════════════════════════════════════════════════════════════

object ClipHealth {
    /** How often a playing clip is looked at. */
    const val CHECK_MS = 1_000L

    /** A clip that should be playing but has drawn no new frame for this long is stuck (a loop restart takes well under a second). */
    const val STALL_MS = 2_200L

    /** A player that has not finished preparing after this long is stuck. */
    const val PREPARE_MS = 7_000L

    /** How many times a player is rebuilt before the clip is given up on (the photo is shown instead). */
    const val MAX_REBUILDS = 2

    /** What to do about a clip that is not moving. */
    enum class Verdict { OK, NUDGE, REBUILD, GIVE_UP }

    /** What to do when the player reports an error. */
    enum class OnError { REBUILD, GIVE_UP, GIVE_UP_BROKEN }

    // MediaPlayer's error codes, repeated here so this file needs no Android classes.
    const val ERROR_UNKNOWN = 1
    const val ERROR_SERVER_DIED = 100
    const val ERROR_IO = -1004
    const val ERROR_MALFORMED = -1007
    const val ERROR_UNSUPPORTED = -1010
    const val ERROR_TIMED_OUT = -110

    /**
     * Is a clip that should be playing actually moving? Every frame drawn resets [lastFrameMs]; when none has arrived for
     * [STALL_MS] the first answer is to nudge it (seek to the start and play), the second to rebuild the player, the third to give up.
     */
    fun verdict(shouldPlay: Boolean, nowMs: Long, lastFrameMs: Long, strikes: Int): Verdict {
        if (!shouldPlay || nowMs - lastFrameMs < STALL_MS) return Verdict.OK
        return when {
            strikes <= 0 -> Verdict.NUDGE
            strikes == 1 -> Verdict.REBUILD
            else -> Verdict.GIVE_UP
        }
    }

    /**
     * A damaged or unplayable file is thrown away (so it is fetched again); anything else gets a fresh player, twice,
     * before giving up. A file that never showed a single frame after that is treated as bad too; one that played is kept.
     */
    fun onError(what: Int, extra: Int, rebuilds: Int, everRendered: Boolean): OnError {
        fun has(code: Int) = what == code || extra == code
        if (has(ERROR_MALFORMED) || has(ERROR_UNSUPPORTED)) return OnError.GIVE_UP_BROKEN
        if (rebuilds < MAX_REBUILDS) return OnError.REBUILD
        return if (everRendered) OnError.GIVE_UP else OnError.GIVE_UP_BROKEN
    }

    /** The first bytes of an MP4: a box size, then "ftyp". Anything else (a web page from a captive portal, say) is not a clip. */
    fun looksLikeMp4(head: ByteArray, length: Int = head.size): Boolean =
        length >= 12 && length <= head.size &&
            head[4] == 'f'.code.toByte() && head[5] == 't'.code.toByte() && head[6] == 'y'.code.toByte() && head[7] == 'p'.code.toByte()

    /** A download is whole when something arrived and, if the server said how long it would be, that many bytes did. */
    fun completeDownload(received: Long, expected: Long): Boolean = received > 0 && (expected <= 0 || received == expected)
}
