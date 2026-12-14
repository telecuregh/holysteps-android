package com.holysteps.app

import com.holysteps.app.data.Bible
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.nio.file.Files
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * The King James Version and the Reina-Valera 1909 ship inside the app (assets/bible), so the Bible opens with no
 * connection from the very first launch; newer editions from holysteps.org still replace them.
 */
class BibleBundledTest {
    private val main: File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private val assets = File(main, "assets")
    private val asset: (String) -> InputStream = { name -> File(assets, name).inputStream() }
    private val dir: File = Files.createTempDirectory("bible").toFile()

    @After fun cleanUp() { dir.deleteRecursively() }

    private fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private fun gzip(s: String): ByteArray = ByteArrayOutputStream().also { o -> GZIPOutputStream(o).use { it.write(s.toByteArray()) } }.toByteArray()

    /** A small stand-in for a newer KJV edition from the server. */
    private fun newerKjv(marker: String): Pair<Bible.Translation, ByteArray> {
        val bytes = gzip("""{"id":"KJV","name":"King James Version","books":[{"n":"John","c":[["$marker"]]}]}""")
        val sha = sha256(bytes)
        return Bible.Translation("KJV", "King James Version", "kjv.${sha.take(12)}.json.gz", bytes.size.toLong(), sha) to bytes
    }

    @Test fun bundledFilesAreTheServersPublicDomainEditions() {
        assertEquals(listOf("KJV", "RVES"), Bible.BUNDLED.map { it.id })
        // The default Bible for English and for Spanish (and for any language HolySteps has no Bible in).
        assertEquals("KJV", Bible.defaultId("en", false))
        assertEquals("RVES", Bible.defaultId("es", false))
        for (b in Bible.BUNDLED) {
            val f = File(assets, b.asset)
            assertTrue("${b.asset} is bundled", f.isFile)
            val bytes = f.readBytes()
            assertEquals("${b.file}: the hash the server's index lists", b.sha256, sha256(bytes))
            assertEquals("${b.id.lowercase()}.${b.sha256.take(12)}.json.gz", b.file)
            // Public domain: no credit line is required (openly licensed texts carry one in KNOWN).
            assertTrue(b.id, Bible.KNOWN.first { it.id == b.id }.attribution.isBlank())
            val t = Bible.parse(GZIPInputStream(bytes.inputStream()).bufferedReader().use { it.readText() })
            assertEquals(b.id, t.id)
            assertEquals(66, t.books.size)
            assertEquals(21, t.chapters("John"))
        }
    }

    @Test fun firstOpenWorksOfflineFromTheBundledCopy() {
        // A fresh install (or cleared data): nothing downloaded, the server's list never fetched.
        val (kjv, p) = Bible.readLocal(dir, "KJV", null, asset)!!
        assertEquals(Bible.Source.Bundle(Bible.bundled("KJV")!!), p.open)
        assertNull("nothing to download before reading", p.fetch)
        assertTrue(kjv.chapter("John", 3)[15].startsWith("For God so loved the world"))
        val (rves, _) = Bible.readLocal(dir, "RVES", null, asset)!!
        assertEquals("San Juan", rves.display("John"))
        assertTrue(rves.chapter("John", 3)[15].contains("de tal manera amó Dios al mundo"))
        // The built-in list (server unreachable, nothing saved) has no file names: the bundled copy still opens.
        val (_, offline) = Bible.readLocal(dir, "KJV", Bible.KNOWN.first { it.id == "KJV" }, asset)!!
        assertTrue(offline.open is Bible.Source.Bundle)
        assertNull(offline.fetch)
        // A translation that isn't bundled still needs one download.
        assertNull(Bible.readLocal(dir, "ASV", null, asset))
        assertNull(Bible.plan("ASV", null, emptyList()).open)
    }

    @Test fun theBundledEditionIsNeverDownloadedAgain() {
        for (b in Bible.BUNDLED) {
            val listed = Bible.Translation(b.id, b.id, b.file, 0, b.sha256)
            assertEquals(Bible.Plan(Bible.Source.Bundle(b), null), Bible.plan(b.id, listed, emptyList()))
        }
        // A copy of the same edition downloaded before this version is cleared: the bundled one is read instead.
        val b = Bible.bundled("KJV")!!
        File(dir, b.file).writeBytes(File(assets, b.asset).readBytes())
        val (_, p) = Bible.readLocal(dir, "KJV", Bible.Translation("KJV", "King James Version", b.file, 0, b.sha256), asset)!!
        assertEquals(Bible.Plan(Bible.Source.Bundle(b), null), p)
        assertFalse(File(dir, b.file).exists())
        // So is an older download, once the server lists the bundled edition.
        File(dir, "kjv.0123456789ab.json.gz").writeBytes(gzip("""{"id":"KJV","name":"old","books":[]}"""))
        val (_, again) = Bible.readLocal(dir, "KJV", Bible.Translation("KJV", "King James Version", b.file, 0, b.sha256), asset)!!
        assertEquals(Bible.Source.Bundle(b), again.open)
        assertNull(again.fetch)
        assertTrue("an older download is removed", Bible.copies(dir, "KJV").isEmpty())
    }

    @Test fun aNewerServerEditionReplacesTheBundledOne() {
        val (listed, bytes) = newerKjv("a newer edition")
        // The bundled copy opens now; the newer edition is fetched (in the background).
        val before = Bible.plan("KJV", listed, Bible.copies(dir, "KJV"))
        assertEquals(Bible.Source.Bundle(Bible.bundled("KJV")!!), before.open)
        assertEquals(listed.file, before.fetch)
        // A damaged download is refused and nothing is kept.
        try { Bible.save(dir, listed.copy(sha256 = "0".repeat(64)), bytes); fail("a wrong hash must be refused") } catch (_: IllegalStateException) {}
        assertTrue(Bible.copies(dir, "KJV").isEmpty())
        // Once saved, the newer edition is what opens, and nothing more is fetched.
        Bible.save(dir, listed, bytes)
        val (text, after) = Bible.readLocal(dir, "KJV", listed, asset)!!
        assertEquals(Bible.Plan(Bible.Source.Downloaded(listed.file), null), after)
        assertEquals("a newer edition", text.chapter("John", 1)[0])
        // Offline later (no list): the download still wins over the bundled copy.
        assertEquals(Bible.Source.Downloaded(listed.file), Bible.readLocal(dir, "KJV", null, asset)!!.second.open)
        // A still newer edition replaces it, and the older download is removed.
        val (next, nextBytes) = newerKjv("newer still")
        Bible.save(dir, next, nextBytes)
        assertEquals(listOf(next.file), Bible.copies(dir, "KJV"))
        assertEquals("newer still", Bible.readLocal(dir, "KJV", next, asset)!!.first.chapter("John", 1)[0])
    }

    @Test fun aDamagedDownloadFallsBackToTheBundledCopy() {
        File(dir, "kjv.0123456789ab.json.gz").writeText("not a Bible")
        val (text, p) = Bible.readLocal(dir, "KJV", null, asset)!!
        assertTrue(p.open is Bible.Source.Bundle)
        assertEquals(66, text.books.size)
        assertFalse(File(dir, "kjv.0123456789ab.json.gz").exists())
        // Only real Bible files count as copies (not a half-written download or another translation).
        File(dir, "kjv.0123456789ab.json.gz.part").writeText("x")
        File(dir, "kjva.0123456789ab.json.gz").writeText("x")
        assertTrue(Bible.copies(dir, "KJV").isEmpty())
    }

    @Test fun teenModeIsUnaffected() {
        // Teen Mode's Bible card opens the same reader, and the store has no Teen Mode branch: a teen gets the bundled
        // Bible offline exactly like everyone else.
        val store = File(main, "kotlin/com/holysteps/app/data/Bible.kt").readText()
        assertFalse(store.contains("TeenMode") || store.contains("isTeen"))
        assertTrue(File(main, "kotlin/com/holysteps/app/ui/screens/TeenUi.kt").readText().contains("Triple(\"Bible\", TeenIcons.BibleCross, \"bible\")"))
        assertNotNull(Bible.readLocal(dir, Bible.defaultId("es", false), null, asset))
        // The teen packs are still bundled beside it, in both languages, and the Bible files are kept apart from them.
        val teen = File(assets, "teen").list()!!.filter { it.endsWith(".json") }
        assertEquals(26, teen.size)
        assertTrue(Bible.BUNDLED.all { it.asset.startsWith("bible/") })
    }
}
