package com.holysteps.app.data

import android.content.Context
import java.io.File
import java.io.FileOutputStream

/**
 * Personal files kept on the phone (baby moment photos, saved sleep-sound clips, the map places around the person's
 * walks, walk routes, skin photos), encrypted with [LocalCrypto]. Files written before this are plain: [sweep] seals
 * them in place at startup (read, seal to a temporary file, check it opens to the same bytes, then replace), and
 * every reader goes through [read], which opens both kinds, so nothing is lost on the way.
 *
 * Also removes old share files: pictures and PDFs the person shared are written plain to cache/share for the app they
 * chose to read, and deleted here an hour later instead of lingering.
 */
object SealedFiles {
    /** Folders under filesDir/noBackupFilesDir whose every file is personal. */
    val FILES_DIRS = listOf("baby-moments", "sleep_clips", "walks", "skin")
    val NO_BACKUP_DIRS = listOf("places")
    private const val SHARE_KEEP_MS = 60L * 60 * 1000

    /** Kept in memory and retried if the Keystore can't seal it now; never written plain (LocalCrypto.files). */
    fun write(f: File, bytes: ByteArray) { LocalCrypto.writeBytes(f, bytes) }
    fun read(f: File): ByteArray = LocalCrypto.readBytes(f)

    /** Startup, off the main thread: seals anything still plain in the personal folders and clears old share files. */
    fun sweep(ctx: Context) {
        val app = ctx.applicationContext
        Thread({
            runCatching {
                FILES_DIRS.forEach { resealDir(KeystoreSealer, File(app.filesDir, it)) }
                NO_BACKUP_DIRS.forEach { resealDir(KeystoreSealer, File(app.noBackupFilesDir, it)) }
                pruneShares(File(app.cacheDir, "share"), System.currentTimeMillis())
            }
        }, "sealed-files-sweep").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start()
    }

    /** Atomic: a temporary file, flushed to disk, then renamed over [f]. */
    internal fun writeWith(sealer: ByteSealer, f: File, bytes: ByteArray) {
        f.parentFile?.mkdirs()
        val tmp = File(f.parentFile, f.name + ".tmp")
        val sealed = sealer.seal(bytes)
        if (!sealer.isSealed(sealed)) throw java.io.IOException("Couldn't seal ${f.name}")   // never plaintext on disk
        FileOutputStream(tmp).use { it.write(sealed); it.fd.sync() }
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) { tmp.delete(); throw java.io.IOException("Couldn't save ${f.name}") } }
    }

    /** Seals every plain file in [dir] (recursively). A file is replaced only once its sealed copy is checked. Returns how many. */
    internal fun resealDir(sealer: ByteSealer, dir: File): Int {
        if (!dir.isDirectory) return 0
        var n = 0
        dir.walkTopDown().filter { it.isFile && !it.name.endsWith(".tmp") }.forEach { f ->
            runCatching {
                val mtime = f.lastModified()
                val plain = f.readBytes()
                if (plain.isEmpty() || sealer.isSealed(plain)) return@runCatching
                val sealed = sealer.seal(plain)
                if (!sealer.isSealed(sealed)) return@runCatching          // the Keystore can't be used right now: try next time
                if (!sealer.open(sealed).contentEquals(plain)) return@runCatching
                val tmp = File(f.parentFile, f.name + ".tmp")
                FileOutputStream(tmp).use { it.write(sealed); it.fd.sync() }
                // Written again meanwhile (always sealed now): keep that one.
                if (f.lastModified() != mtime || f.length() != plain.size.toLong()) { tmp.delete(); return@runCatching }
                if (tmp.renameTo(f)) { f.setLastModified(mtime); n++ } else tmp.delete()
            }
        }
        return n
    }

    internal fun pruneShares(dir: File, now: Long) {
        dir.listFiles()?.forEach { if (it.isFile && now - it.lastModified() > SHARE_KEEP_MS) it.delete() }
    }
}

/** Plays bytes held in memory (a decrypted clip) with MediaPlayer, without writing them anywhere. */
class BytesMediaSource(private val bytes: ByteArray) : android.media.MediaDataSource() {
    override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
        if (position >= bytes.size) return -1
        val n = minOf(size.toLong(), bytes.size - position).toInt()
        System.arraycopy(bytes, position.toInt(), buffer, offset, n)
        return n
    }
    override fun getSize(): Long = bytes.size.toLong()
    override fun close() {}
}
