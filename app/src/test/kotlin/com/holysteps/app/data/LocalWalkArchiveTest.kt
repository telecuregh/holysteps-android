package com.holysteps.app.data

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LocalWalkArchiveTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun largeArchivesStaySeparateAcrossRepeatedSwitches() {
        val profiles = temp.newFolder("profiles")
        val ids = (1..11).map { "walk_$it" }
        for (uid in listOf("A", "B")) {
            val dir = File(profiles, "${PhoneProfiles.slot(uid)}.previous/files/walks")
            assertTrue(dir.mkdirs())
            for (id in ids) File(dir, "$id.rt").writeBytes(ByteArray(1024 * 1024) { uid.first().code.toByte() })
            File(dir, "walk_1.pr").writeText(uid)
            File(dir, "removed.rt").writeText("obsolete")
        }
        for (uid in listOf("A", "B", "A", "B", "A")) {
            val files = temp.newFolder()
            PhoneProfiles.restoreWalkFiles(profiles, files, uid, ids + "../invalid") { it }
            for (id in ids) {
                val bytes = File(files, "walks/$id.rt").readBytes()
                assertEquals(1024 * 1024, bytes.size)
                assertTrue(bytes.all { it == uid.first().code.toByte() })
            }
            val prayer = File(files, "walks/walk_1.pr")
            assertEquals(uid, prayer.readText())
            assertFalse(File(files, "walks/removed.rt").exists())
            prayer.writeText("new")
            PhoneProfiles.restoreWalkFiles(profiles, files, uid, ids) { error("must keep existing copies") }
            assertEquals("new", prayer.readText())
        }
    }
}
