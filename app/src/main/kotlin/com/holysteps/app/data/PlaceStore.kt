package com.holysteps.app.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * The places for the Prayer walk map, one map square ("cell", about 2 km across) at a time. A cell comes from
 * HolySteps' server and is kept on the phone for a month, so walking the same streets again needs no network at all.
 * Only the cell's name is ever sent: never a position, a route or anything about the person.
 * Files live in the no-backup folder (they are a cache, and the app opts out of backups anyway).
 */
object PlaceStore {
    const val URL = "https://holysteps.org/holysteps/api/places"
    const val FRESH_MS = 30L * 86_400_000
    const val KEEP_MS = 180L * 86_400_000
    const val MAX_DISK_BYTES = 30L * 1024 * 1024
    const val MAX_RESPONSE_BYTES = 8 * 1024 * 1024
    private const val TAG = "PlaceStore"

    private val mem = android.util.LruCache<String, PlaceCell>(8)
    private val locks = ConcurrentHashMap<String, Mutex>()
    /** cell → (failures in a row, don't ask again before this elapsed time). */
    private val failures = ConcurrentHashMap<String, Pair<Int, Long>>()

    private fun dir(ctx: Context): File = File(ctx.noBackupFilesDir, "places").also { it.mkdirs() }
    private fun file(ctx: Context, id: String) = File(dir(ctx), "$id.json")

    /** The cell, from memory, the phone or the server, in that order. Null when none of them has it right now. */
    suspend fun cell(ctx: Context, id: String): PlaceCell? = withContext(Dispatchers.IO) {
        if (!PlaceCells.isCellId(id)) return@withContext null
        mem.get(id)?.let { return@withContext it }
        locks.getOrPut(id) { Mutex() }.withLock {
            mem.get(id)?.let { return@withLock it }
            val f = file(ctx, id)
            val age = if (f.exists()) System.currentTimeMillis() - f.lastModified() else Long.MAX_VALUE
            val disk = if (age < KEEP_MS) readDisk(f, id) else null
            if (disk != null && age < FRESH_MS) { mem.put(id, disk); return@withLock disk }
            val wait = failures[id]
            if (wait != null && SystemClock.elapsedRealtime() < wait.second) return@withLock disk?.also { mem.put(id, it) }
            val got = download(id)
            if (got != null) {
                writeDisk(ctx, f, got.first)
                failures.remove(id)
                mem.put(id, got.second)
                runCatching { prune(ctx) }
                return@withLock got.second
            }
            val n = (wait?.first ?: 0) + 1
            failures[id] = n to SystemClock.elapsedRealtime() + PlaceCells.backoffMs(n)
            disk?.also { mem.put(id, it) }        // an older copy is better than none
        }
    }

    private fun readDisk(f: File, id: String): PlaceCell? = runCatching {
        if (!f.exists() || f.length() !in 10..MAX_RESPONSE_BYTES.toLong() + 64) return@runCatching null
        PlaceCells.parse(String(SealedFiles.read(f), Charsets.UTF_8), id) ?: run { f.delete(); null }      // damaged: removed, fetched again later
    }.getOrNull()

    private fun writeDisk(ctx: Context, f: File, text: String) {
        // Which places were fetched says where the person walks: encrypted on the phone.
        runCatching { SealedFiles.write(f, text.toByteArray(Charsets.UTF_8)) }
    }

    private fun download(id: String): Pair<String, PlaceCell>? {
        var c: HttpURLConnection? = null
        return try {
            c = (URL(URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 30_000
                doOutput = true
                instanceFollowRedirects = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "HolySteps/${BuildConfig.VERSION_NAME} (Android; https://holysteps.org)")
            }
            c.outputStream.use { it.write(JSONObject().put("cell", id).toString().toByteArray(Charsets.UTF_8)) }
            if (c.responseCode != 200) return null
            val bytes = c.inputStream.use { input ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > MAX_RESPONSE_BYTES) return null
                }
                out.toByteArray()
            }
            val text = String(bytes, Charsets.UTF_8)
            PlaceCells.parse(text, id)?.let { text to it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "places lookup failed: ${e.javaClass.simpleName}")   // never the cell: it says roughly where the person is
            null
        } finally {
            c?.disconnect()
        }
    }

    /** Anything past [KEEP_MS], then the oldest until the folder fits in [MAX_DISK_BYTES]. */
    private fun prune(ctx: Context) {
        val now = System.currentTimeMillis()
        val files = dir(ctx).listFiles()?.filter { it.isFile } ?: return
        val keep = ArrayList<File>()
        for (f in files) if (now - f.lastModified() > KEEP_MS || f.name.endsWith(".tmp") && now - f.lastModified() > 3_600_000) f.delete() else keep += f
        var total = keep.sumOf { it.length() }
        for (f in keep.sortedBy { it.lastModified() }) {
            if (total <= MAX_DISK_BYTES) break
            total -= f.length()
            f.delete()
        }
    }

    /** Everything this keeps: used when the person deletes their data. */
    suspend fun clearAll(ctx: Context) = withContext(Dispatchers.IO) {
        mem.evictAll()
        failures.clear()
        runCatching { dir(ctx).deleteRecursively() }
        Unit
    }
}
