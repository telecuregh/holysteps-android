package com.holysteps.app.data

import android.content.Context
import android.media.MediaDataSource
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * The recorded sermons, kept on the phone but only in a form the app can play.
 *
 * The server never hands out a plain copy: it sends each recording AES-256-CTR encrypted with that file's own key, and
 * gives the key (and a short-lived download link) only to a signed-in account (holysteps-admin sermonAudio.ts). The
 * phone saves the encrypted file in app-private storage that backups skip, keeps the file's key wrapped by the
 * Keystore-backed [Vault], and decrypts in memory while it plays. So a sermon downloads once and then plays offline,
 * but the saved file is useless if copied off the phone, and the link stops working within the hour.
 */
object SermonAudio {
    private const val HOST = "holysteps.org"
    private const val API = "https://holysteps.org/holysteps/api/content/sermon/"
    private const val PREFS = "sermon_audio"
    private val FILE_RE = Regex("^[a-z0-9_]{1,60}\\.[0-9a-f]{12}\\.mp3$")
    private val lock = Mutex()

    /** Why a sermon could not be made ready. */
    enum class Problem { OFFLINE, SIGN_IN, NOT_ALLOWED, FAILED, NOT_FOUND }
    sealed class Result {
        class Ready(val source: MediaDataSource) : Result()
        class Failed(val problem: Problem) : Result()
    }

    /** The file name in a recorded sermon's URL, when it is one of HolySteps' own recordings. */
    fun fileOf(url: String?): String? {
        if (url == null) return null
        val u = runCatching { URL(url) }.getOrNull() ?: return null
        if (u.protocol != "https" || u.host != HOST || !u.path.startsWith("/sermon-audio/") || u.query != null) return null
        return u.path.removePrefix("/sermon-audio/").takeIf { FILE_RE.matches(it) }
    }

    private fun dir(ctx: Context) = File(ctx.applicationContext.noBackupFilesDir, "sermon-audio").apply { mkdirs() }
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** True when this sermon is already saved and can play offline. */
    fun isSaved(ctx: Context, file: String) = File(dir(ctx), "$file.enc").isFile && prefs(ctx).contains(file)

    /** The sermon ready to play: from the saved copy, or downloaded (encrypted) first. In Spanish the Spanish
     *  recording of the same sermon is used when there is one; otherwise the English one plays. */
    suspend fun prepare(ctx: Context, file: String): Result = lock.withLock {
        withContext(Dispatchers.IO) {
            val app = ctx.applicationContext
            if (com.holysteps.app.i18n.I18n.spanish) {
                prefs(app).getString("es_for_$file", null)?.let { es -> saved(app, es)?.let { return@withContext Result.Ready(it) } }
                val r = fetch(app, file, spanish = true)
                if (r is Result.Ready) return@withContext r
                val p = (r as Result.Failed).problem
                if (p != Problem.NOT_FOUND && p != Problem.OFFLINE && p != Problem.FAILED) return@withContext r
            }
            fetch(app, file, spanish = false)
        }
    }

    private suspend fun fetch(app: Context, file: String, spanish: Boolean): Result {
            if (!spanish) saved(app, file)?.let { return Result.Ready(it) }
            // Every phone gets a HolySteps account quietly (no sign-in): make it now if it isn't there yet.
            if (Firebase.auth.currentUser == null) runCatching { Firebase.auth.signInAnonymously().await() }
            val token = runCatching { Firebase.auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
                ?: return Result.Failed(if (online()) Problem.SIGN_IN else Problem.OFFLINE)
            val (code, text) = runCatching { getJson(API + file + (if (spanish) "?lang=es" else ""), token) }.getOrNull()
                ?: return Result.Failed(Problem.OFFLINE)
            when (code) {
                200 -> Unit
                401 -> return Result.Failed(Problem.SIGN_IN)
                402, 403 -> return Result.Failed(Problem.NOT_ALLOWED)
                404 -> return Result.Failed(Problem.NOT_FOUND)
                else -> return Result.Failed(Problem.FAILED)
            }
            val j = runCatching { JSONObject(text) }.getOrNull() ?: return Result.Failed(Problem.FAILED)
            // The server names the recording it sent (the Spanish one has its own file); it must be one of ours.
            val name = j.optString("file", file).takeIf { FILE_RE.matches(it) } ?: return Result.Failed(Problem.FAILED)
            if (spanish && name == file) return Result.Failed(Problem.NOT_FOUND)
            val key = runCatching { Base64.decode(j.optString("key"), Base64.NO_WRAP) }.getOrNull()
            val iv = runCatching { Base64.decode(j.optString("iv"), Base64.NO_WRAP) }.getOrNull()
            val link = j.optString("url")
            if (key == null || key.size != 32 || iv == null || iv.size != 16) return Result.Failed(Problem.FAILED)
            val out = File(dir(app), "$name.enc")
            val tmp = File(dir(app), "$name.part")
            val ok = runCatching { download(link, tmp) }.getOrDefault(false)
            if (!ok) { tmp.delete(); return Result.Failed(if (online()) Problem.FAILED else Problem.OFFLINE) }
            val wrapped = Vault.wrap(Base64.encodeToString(key + iv, Base64.NO_WRAP))
                ?: run { tmp.delete(); return Result.Failed(Problem.FAILED) }
            if (!tmp.renameTo(out)) { tmp.delete(); return Result.Failed(Problem.FAILED) }
            prefs(app).edit().putString(name, wrapped).apply {
                if (spanish) putString("es_for_$file", name)
            }.apply()
            return Result.Ready(CtrSource(out, key, iv))
    }

    private fun saved(app: Context, file: String): MediaDataSource? {
        val f = File(dir(app), "$file.enc")
        val wrapped = prefs(app).getString(file, null) ?: return null
        if (!f.isFile) { prefs(app).edit().remove(file).apply(); return null }
        val raw = Vault.unwrap(wrapped)?.let { runCatching { Base64.decode(it, Base64.NO_WRAP) }.getOrNull() } ?: return null
        if (raw.size != 48) return null
        return CtrSource(f, raw.copyOfRange(0, 32), raw.copyOfRange(32, 48))
    }

    /** Remove every saved sermon (sign-out, or "free up space"). */
    fun clear(ctx: Context) {
        dir(ctx).listFiles()?.forEach { it.delete() }
        prefs(ctx).edit().clear().apply()
    }

    /** Space the saved sermons take, in bytes. */
    fun savedBytes(ctx: Context): Long = dir(ctx).listFiles()?.sumOf { it.length() } ?: 0L

    private fun online(): Boolean = runCatching {
        java.net.InetAddress.getAllByName(HOST).isNotEmpty()
    }.getOrDefault(false)

    private fun getJson(url: String, idToken: String): Pair<Int, String> {
        val u = URL(url)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "GET"; c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $idToken")
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(8 * 1024) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }

    private fun download(link: String, to: File): Boolean {
        val u = URL(link)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 60_000
            if (c.responseCode != 200) return false
            val max = 80L * 1024 * 1024
            var n = 0L
            c.inputStream.use { input -> to.outputStream().use { out ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val r = input.read(buf); if (r < 0) break
                    n += r; if (n > max) return false
                    out.write(buf, 0, r)
                }
            } }
            val expect = c.contentLengthLong
            return n > 0 && (expect < 0 || expect == n)
        } finally { c.disconnect() }
    }

    /** Plays an AES-256-CTR file by decrypting just the bytes asked for, so seeking works and no plain copy is written. */
    private class CtrSource(file: File, key: ByteArray, private val iv: ByteArray) : MediaDataSource() {
        private val raf = RandomAccessFile(file, "r")
        private val spec = SecretKeySpec(key, "AES")
        private val cipher = Cipher.getInstance("AES/CTR/NoPadding")

        override fun getSize(): Long = raf.length()

        @Synchronized
        override fun readAt(position: Long, buffer: ByteArray, offset: Int, size: Int): Int {
            val len = raf.length()
            if (position >= len) return -1
            val n = minOf(size.toLong(), len - position).toInt()
            if (n <= 0) return 0
            val block = position / 16
            val skip = (position % 16).toInt()
            val enc = ByteArray(skip + n)
            raf.seek(block * 16)
            raf.readFully(enc, 0, skip + n)
            cipher.init(Cipher.DECRYPT_MODE, spec, IvParameterSpec(counter(block)))
            val plain = cipher.doFinal(enc)
            System.arraycopy(plain, skip, buffer, offset, n)
            return n
        }

        /** The IV advanced by [blocks] (a 128-bit big-endian add, as Node's aes-256-ctr counts). */
        private fun counter(blocks: Long): ByteArray {
            val c = iv.copyOf()
            var carry = blocks
            var i = 15
            while (i >= 0 && carry != 0L) {
                val sum = (c[i].toLong() and 0xff) + (carry and 0xff)
                c[i] = sum.toByte()
                carry = (carry ushr 8) + (sum ushr 8)
                i--
            }
            return c
        }

        override fun close() { runCatching { raf.close() } }
    }
}
