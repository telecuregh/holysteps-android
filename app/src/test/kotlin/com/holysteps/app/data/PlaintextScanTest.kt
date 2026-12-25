package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Exercises the encrypted stores the way the app does (an update from a version that kept plain files, then normal
 * use), then scans every file of the app's storage and fails if any personal text can still be read in plain.
 *
 * Plus a guard on the source: every SharedPreferences file the app opens must go through the encrypted store, and
 * every plain file write must be one that is known to hold nothing personal.
 */
class PlaintextScanTest {
    private val root: File = Files.createTempDirectory("appdata").toFile()
    private val sealer = TestSealer()

    private val markers = listOf(
        "MARKER-journal-Lord-heal-my-marriage", "MARKER-cycle-2026-12-01-heavy", "MARKER-prayer-for-Grandma-Ruth",
        "MARKER-epds-score-14", "MARKER-baby-feed-0300", "MARKER-place-cell-u4pruyd", "MARKER-sleep-clip-cough",
    )

    private fun scan(): List<String> {
        val hits = ArrayList<String>()
        root.walkTopDown().filter { it.isFile }.forEach { f ->
            val text = String(f.readBytes(), Charsets.ISO_8859_1)
            for (m in markers) if (text.contains(m) || text.contains(m.toByteArray(Charsets.UTF_16LE).toString(Charsets.ISO_8859_1))) hits.add("${f.relativeTo(root)}: $m")
        }
        return hits
    }

    @Test fun noPersonalPlaintextRemainsAfterUpdateAndUse() {
        // 1. A phone on an older version: plain SharedPreferences files and plain personal files.
        FakeLegacy(root, "holysteps_journal").write(mapOf("today" to markers[0], "count" to 2))
        FakeLegacy(root, "cycle_log").write(mapOf("log" to markers[1], "days" to setOf(markers[1], "other")))
        FakeLegacy(root, "prayer_list").write(mapOf("p" to markers[2]))
        File(root, "files/baby-moments").mkdirs(); File(root, "files/baby-moments/m1.jpg").writeText("JFIF " + markers[4])
        File(root, "no_backup/places").mkdirs(); File(root, "no_backup/places/u4.json").writeText("{\"cell\":\"${markers[5]}\"}")
        File(root, "files/sleep_clips").mkdirs(); File(root, "files/sleep_clips/COUGH_1.wav").writeText("RIFF" + markers[6])
        File(root, "cache/share").mkdirs(); File(root, "cache/share/summary.pdf").apply { writeText(markers[3]); setLastModified(System.currentTimeMillis() - 2 * 3600_000L) }
        assertTrue("the setup must be detectable, or this test proves nothing", scan().size >= markers.size)

        // 2. The update starts: stores open (and move over), the startup sweep runs, the person keeps using the app.
        val journal = newStore(root, "holysteps_journal", sealer)
        assertEquals(markers[0], journal.getString("today", null))
        assertEquals(markers[1], newStore(root, "cycle_log", sealer).getString("log", null))
        assertEquals(markers[2], newStore(root, "prayer_list", sealer).getString("p", null))
        journal.edit().putString("tomorrow", markers[0] + "-2").apply()
        newStore(root, "epds", sealer).edit().putInt("score", 14).putString("note", markers[3]).apply()
        journal.awaitWrites()
        listOf("files/baby-moments", "files/sleep_clips", "no_backup/places").forEach { SealedFiles.resealDir(sealer, File(root, it)) }
        SealedFiles.writeWith(sealer, File(root, "files/baby-moments/m2.jpg"), ("JFIF " + markers[4]).toByteArray())
        SealedFiles.pruneShares(File(root, "cache/share"), System.currentTimeMillis())

        // 3. Nothing personal readable anywhere in the app's storage, and everything still opens.
        val hits = scan()
        if (hits.isNotEmpty()) fail("Personal data left in plain text:\n" + hits.joinToString("\n"))
        assertEquals("JFIF " + markers[4], String(sealer.open(File(root, "files/baby-moments/m1.jpg").readBytes())))
        assertEquals("RIFF" + markers[6], String(sealer.open(File(root, "files/sleep_clips/COUGH_1.wav").readBytes())))
        assertEquals(markers[0] + "-2", newStore(root, "holysteps_journal", sealer).getString("tomorrow", null))
    }

    // ── Source guards ───────────────────────────────────────────────────────

    private fun projectFile(rel: String): File = listOf(File(rel), File("..", rel), File("../..", rel)).first { it.exists() }
    private fun sources(rel: String) = projectFile(rel).walkTopDown().filter { it.isFile && it.name.endsWith(".kt") }.toList()

    /** Plain SharedPreferences only for what must be read before the first unlock, and inside the stores themselves. */
    @Test fun everySharedPreferencesFileIsEncrypted() {
        val allowedFiles = setOf("SealedPrefs.kt", "WearPrefs.kt")
        val bad = (sources("app/src/main") + sources("wear/src/main")).flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (!line.contains("getSharedPreferences(") || f.name in allowedFiles || line.trimStart().startsWith("*")) null
                else if (SealedPrefs.PLAIN_ALLOWED.any { line.contains("\"$it\"") }) null
                else "${f.name}:${i + 1}: ${line.trim()}"
            }
        }
        if (bad.isNotEmpty()) fail("Use ctx.sealedPrefs(NAME) (encrypted) instead of getSharedPreferences:\n" + bad.joinToString("\n"))
    }

    /**
     * Files written as-is must be ones that hold nothing personal (downloaded content, caches of public data) or go
     * through LocalCrypto / SealedFiles. A new plain writer must be added here with its reason, or encrypted.
     */
    @Test fun plainFileWritesAreOnlyForNonPersonalContent() {
        val reviewed = mapOf(
            "SealedStore.kt" to "the encrypted store's own (sealed) writes",
            "SealedFiles.kt" to "sealed writes",
            "AppLock.kt" to "the app-lock marker: an empty file that holds nothing (fail closed if the sealed settings can't be read)",
            "LocalCrypto.kt" to "sealed writes",
            "FreedomStore.kt" to "sealed with its own Keystore key",
            "WalkCardMap.kt" to "public map tiles",
            "WalkMap.kt" to "public map tiles",
            "VoicePacks.kt" to "downloaded voice packs",
            "MusicPlayer.kt" to "downloaded hymns",
            "AncientWritings.kt" to "downloaded texts",
            "Bible.kt" to "downloaded Bible text",
            "BibleStudy.kt" to "downloaded commentary",
            "ContentLibrary.kt" to "downloaded library content",
            "TrainerMedia.kt" to "downloaded trainer media index",
            "TrainerMediaViews.kt" to "downloaded trainer images",
            "BabyArt.kt" to "downloaded published art",
            "SermonAudio.kt" to "downloaded sermon audio",
            "PaidContent.kt" to "paid files, kept as the server's ciphertext (HSE1)",
            "AppUpdater.kt" to "downloaded app update",
            "OwnBackup.kt" to "the backup file, sealed with the recovery code",
            "OwnBackupUi.kt" to "share of the sealed backup file",
            "Backup.kt" to "sealed backup / sealed walk files",
            "MyDataExport.kt" to "Download my data: written to a place the person chose",
            "SkinJournalScreen.kt" to "camera temp file deleted after sealing",
            "DnsVpnService.kt" to "the VPN tunnel descriptor, not a file",
            // Share files: written plain for the app the person chose, removed by SealedFiles.sweep after an hour.
            "YearReviewScreen.kt" to "share", "CycleScreen.kt" to "share", "VerseImage.kt" to "share", "QrCode.kt" to "share",
            "PrayerGardenScreen.kt" to "share", "DoctorSummary.kt" to "share",
        )
        val writer = Regex("""\.(writeText|writeBytes|appendText|outputStream)\(|FileOutputStream\(|FileWriter\(|openFileOutput\(""")
        val bad = sources("app/src/main").filter { it.name !in reviewed }.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                // Explicit Share art only. The PNG is passed by FileProvider with read access
                // in cache/share, which SealedFiles.sweep prunes. Keep scanning all other writes.
                if (f.name == "FaithWidgetStudio.kt" &&
                    line.trim() == "f.outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }" &&
                    f.readLines().getOrNull(i - 1)?.trim() == """val f=File.createTempFile("faith-",".png",dir)""" &&
                    f.readLines().getOrNull(i - 3)?.trim() == """val dir=File(c.cacheDir,"share").apply { mkdirs() }""")
                    return@mapIndexedNotNull null
                if (writer.containsMatchIn(line) && !line.contains("LocalCrypto.") && !line.contains("SealedFiles.") &&
                    !line.contains("contentResolver") && !line.contains("connection") && !line.contains("conn.") && !line.contains("c.outputStream"))
                    "${f.name}:${i + 1}: ${line.trim()}" else null
            }
        }
        if (bad.isNotEmpty()) fail("Plain file writes not reviewed (encrypt them with SealedFiles, or list them with a reason):\n" + bad.joinToString("\n"))
    }
}
