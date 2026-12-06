package com.holysteps.app.logic

import com.holysteps.app.data.ClipHealth
import com.holysteps.app.data.ClipHealth.OnError
import com.holysteps.app.data.ClipHealth.Verdict
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The trainer's looping clips must never sit frozen on the screen: a stuck player is nudged, rebuilt and only then given
 * up on, a damaged file is replaced, and a half-written download is never kept.
 */
class ClipHealthTest {
    private val stall = ClipHealth.STALL_MS

    @Test fun aClipThatShouldNotBePlayingIsNeverCalledStuck() {
        assertEquals(Verdict.OK, ClipHealth.verdict(shouldPlay = false, nowMs = 100_000, lastFrameMs = 0, strikes = 0))
        assertEquals(Verdict.OK, ClipHealth.verdict(shouldPlay = false, nowMs = 100_000, lastFrameMs = 0, strikes = 5))
    }

    @Test fun aLoopRestartIsNotAStall() {
        // Restarting the clip at the end of its loop takes well under a second; frames then carry on.
        assertEquals(Verdict.OK, ClipHealth.verdict(true, nowMs = 900, lastFrameMs = 0, strikes = 0))
        assertEquals(Verdict.OK, ClipHealth.verdict(true, nowMs = stall - 1, lastFrameMs = 0, strikes = 0))
    }

    @Test fun aStuckClipIsNudgedThenRebuiltThenGivenUpOn() {
        assertEquals(Verdict.NUDGE, ClipHealth.verdict(true, stall, 0, 0))
        assertEquals(Verdict.REBUILD, ClipHealth.verdict(true, stall, 0, 1))
        assertEquals(Verdict.GIVE_UP, ClipHealth.verdict(true, stall, 0, 2))
        assertEquals(Verdict.GIVE_UP, ClipHealth.verdict(true, stall, 0, 9))
    }

    @Test fun theWatchdogLooksOftenEnoughToActWithinAFewSeconds() {
        // Worst case from freezing to the first fix: one stall window plus one check.
        assertTrue(stall + ClipHealth.CHECK_MS <= 4_000)
        assertTrue(ClipHealth.CHECK_MS < stall)
        // A player that never finishes preparing is replaced before the person gives up watching.
        assertTrue(ClipHealth.PREPARE_MS in 3_000..10_000)
        assertTrue(ClipHealth.MAX_REBUILDS in 1..3)
    }

    @Test fun aDamagedFileIsThrownAwayAtOnce() {
        assertEquals(OnError.GIVE_UP_BROKEN, ClipHealth.onError(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_MALFORMED, 0, everRendered = false))
        assertEquals(OnError.GIVE_UP_BROKEN, ClipHealth.onError(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_UNSUPPORTED, 0, everRendered = true))
        // Some phones report these as the main code rather than the extra one.
        assertEquals(OnError.GIVE_UP_BROKEN, ClipHealth.onError(ClipHealth.ERROR_MALFORMED, 0, 0, everRendered = true))
    }

    @Test fun otherErrorsGetAFreshPlayerTwiceBeforeGivingUp() {
        assertEquals(OnError.REBUILD, ClipHealth.onError(ClipHealth.ERROR_SERVER_DIED, 0, 0, everRendered = true))
        assertEquals(OnError.REBUILD, ClipHealth.onError(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_IO, 1, everRendered = false))
        assertEquals(OnError.GIVE_UP, ClipHealth.onError(ClipHealth.ERROR_SERVER_DIED, 0, ClipHealth.MAX_REBUILDS, everRendered = true))
    }

    @Test fun aFileThatNeverShowedAFrameIsTreatedAsBadButOneThatPlayedIsKept() {
        assertEquals(OnError.GIVE_UP_BROKEN, ClipHealth.onError(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_TIMED_OUT, ClipHealth.MAX_REBUILDS, everRendered = false))
        assertEquals(OnError.GIVE_UP, ClipHealth.onError(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_TIMED_OUT, ClipHealth.MAX_REBUILDS, everRendered = true))
    }

    @Test fun onlyAnMp4IsKept() {
        val mp4 = ByteArray(12).also { "ftyp".toByteArray().copyInto(it, 4) }
        assertTrue(ClipHealth.looksLikeMp4(mp4))
        assertFalse(ClipHealth.looksLikeMp4("<html><body>Sign in to the Wi-Fi</body></html>".toByteArray().copyOf(12)))
        assertFalse(ClipHealth.looksLikeMp4(ByteArray(12)))
        assertFalse(ClipHealth.looksLikeMp4(ByteArray(6)))
        assertFalse(ClipHealth.looksLikeMp4(ByteArray(0)))
        // Only the bytes actually read count.
        assertFalse(ClipHealth.looksLikeMp4(mp4, length = 8))
    }

    @Test fun aHalfDownloadedClipIsNeverKept() {
        assertTrue(ClipHealth.completeDownload(received = 313_000, expected = 313_000))
        assertTrue(ClipHealth.completeDownload(received = 313_000, expected = -1))       // the server did not say how long
        assertFalse(ClipHealth.completeDownload(received = 120_000, expected = 313_000)) // the connection dropped part way
        assertFalse(ClipHealth.completeDownload(received = 0, expected = -1))
    }

    // ── Guards on the player's wiring (they read the source, like the list-key checks) ──

    private fun source(name: String): String {
        val root = listOf(File("src/main/kotlin/com/holysteps/app"), File("app/src/main/kotlin/com/holysteps/app")).first { it.isDirectory }
        return root.walkTopDown().first { it.name == name }.readText()
    }

    @Test fun everyMoveGetsItsOwnViewAndPlayer() {
        // A TextureView that already has a surface never asks for another, so a clip for the next move must not reuse the
        // previous one's view: the picture froze on the last frame of the move before. The clip is keyed on its file.
        val src = source("TrainerMediaViews.kt")
        val body = src.substringAfter("private fun LoopingClip(").substringBefore("@Composable")
        assertTrue("LoopingClip must key its view on the file", body.contains("key(file.absolutePath)"))
    }

    @Test fun theClipPlayerIsReleasedWhenItLeavesTheScreen() {
        val src = source("TrainerMediaViews.kt")
        assertTrue(src.contains("private class ClipPlayer("))
        assertTrue(src.contains("RememberObserver"))
        assertTrue(src.contains("override fun onForgotten() = release()"))
        assertTrue(src.contains("override fun onAbandoned() = release()"))
    }

    @Test fun twoDownloadsOfOneClipCannotShareAFile() {
        // The workout screen and the prefetch ask for the same move at once; two writers on one file left a clip full of zeros.
        val src = source("TrainerMediaViews.kt")
        val loops = src.substringAfter("private object TrainerLoops").substringBefore("fun TrainerMotion(")
        assertTrue(loops.contains("gates.getOrPut(url) { Mutex() }.withLock"))
        assertTrue("each download writes its own temporary file", loops.contains("System.nanoTime() + \".part\""))
        assertTrue("a clip is only kept whole", loops.contains("ClipHealth.completeDownload") && loops.contains("ClipHealth.looksLikeMp4"))
    }
}
