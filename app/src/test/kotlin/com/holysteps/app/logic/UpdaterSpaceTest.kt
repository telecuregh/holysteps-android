package com.holysteps.app.logic

import com.holysteps.app.data.AppUpdater
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** A full phone must be reported as a full phone, not as a bad connection (the update is a big download). */
class UpdaterSpaceTest {
    @Test fun aFullDiskIsRecognisedHoweverItIsReported() {
        assertTrue(AppUpdater.isOutOfSpace(IOException("write failed: ENOSPC (No space left on device)")))
        assertTrue(AppUpdater.isOutOfSpace(IOException("No space left on device")))
        assertTrue(AppUpdater.isOutOfSpace(RuntimeException("download failed", IOException("no space left on device"))))
    }

    @Test fun otherFailuresAreNot() {
        assertFalse(AppUpdater.isOutOfSpace(IOException("Connection reset")))
        assertFalse(AppUpdater.isOutOfSpace(IllegalStateException("checksum mismatch")))
        assertFalse(AppUpdater.isOutOfSpace(RuntimeException()))
    }
}
