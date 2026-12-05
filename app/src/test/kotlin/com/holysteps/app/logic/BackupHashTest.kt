package com.holysteps.app.logic

import com.holysteps.app.data.Backup
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** The hourly backup uploads only when something changed: the moment a snapshot was made doesn't count as a change. */
class BackupHashTest {
    private fun snap(at: Long, steps: Int) = JSONObject().put("v", 1).put("createdAt", at).put("main", JSONObject().put("steps", steps))

    @Test fun sameContentAtAnotherTimeIsUnchanged() = assertEquals(Backup.contentHash(snap(1, 500)), Backup.contentHash(snap(9_999, 500)))
    @Test fun newContentIsAChange() = assertNotEquals(Backup.contentHash(snap(1, 500)), Backup.contentHash(snap(1, 501)))
    @Test fun hourly() = assertEquals(60L, Backup.EVERY_MINUTES)
}
