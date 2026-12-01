package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap

/**
 * The server-hosted content library that admins fill from the console (worship music, hymns, sermons, kids/sleep
 * stories). The app fetches a type's catalog from holysteps.org/holysteps/library, then streams each
 * item or downloads it for offline use.
 *
 * Everything here is additive: with no server content — or offline on first use — a type's list is simply empty and
 * nothing bundled in the app changes. This is the shared data layer; each screen (Music first) reads from it.
 */
object ContentLibrary {

    const val BASE_URL = "https://holysteps.org/holysteps/library"

    /** Must match CONTENT_TYPES in the server's contentLibrary.ts. */
    val TYPES = listOf("music", "hymn", "sermon", "kids_story", "voice")

    data class Item(
        val id: String,
        val type: String,
        val title: String,
        val author: String,
        val category: String,
        val premium: Boolean,
        /** A fresh, expiring signed URL for streaming; valid for the session it was fetched in. */
        val url: String,
        val mime: String,
        val bytes: Long,
        /** For a sermon: the built-in sermon id this recording replaces ("" = a new sermon of its own). */
        val replaces: String = "",
        /** For a sermon: its words, shown as captions while it plays ("" = keep the built-in sermon's words). */
        val script: String = "",
    )

    private val catalogs = ConcurrentHashMap<String, List<Item>>()
    private val fetchedAt = ConcurrentHashMap<String, Long>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private const val TTL_MS = 10 * 60 * 1000L

    private val _state = MutableStateFlow<Map<String, List<Item>>>(emptyMap())
    /** The catalogs fetched so far, keyed by type, for screens to observe. */
    val state: StateFlow<Map<String, List<Item>>> = _state.asStateFlow()

    /**
     * The catalog for [type]: served from the ~10-minute memory cache when fresh, otherwise fetched. On a failed
     * fetch it falls back to the last catalog in memory, then to the on-disk copy, so a screen opened offline still
     * shows what was there last. An unknown type returns an empty list.
     */
    suspend fun catalog(context: Context, type: String, force: Boolean = false): List<Item> {
        if (type !in TYPES) return emptyList()
        val appContext = context.applicationContext
        fun fresh() = System.currentTimeMillis() - (fetchedAt[type] ?: 0L) < TTL_MS
        if (!force && fresh()) catalogs[type]?.let { return it }
        val lock = locks.getOrPut(type) { Mutex() }
        return lock.withLock {
            if (!force && fresh()) catalogs[type]?.let { return@withLock it }
            val fetched = withContext(Dispatchers.IO) { runCatching { fetchCatalog(type) }.getOrNull() }
            if (fetched != null) {
                catalogs[type] = fetched
                fetchedAt[type] = System.currentTimeMillis()
                withContext(Dispatchers.IO) { cacheIndex(appContext, type, fetched) }
                _state.value = _state.value + (type to fetched)
                if (type == "sermon") Sermons.applyLibrary(appContext, fetched)
                if (type == "voice") VoiceReplacements.apply(appContext, fetched)
                fetched
            } else {
                catalogs[type] ?: withContext(Dispatchers.IO) { readCachedIndex(appContext, type) }
                    .also { if (it.isNotEmpty()) { catalogs[type] = it; _state.value = _state.value + (type to it) } }
                    .also { if (type == "sermon") Sermons.applyLibrary(appContext, it) }
                    .also { if (type == "voice") VoiceReplacements.apply(appContext, it) }
            }
        }
    }

    private fun fetchCatalog(type: String): List<Item> {
        val conn = (URL("$BASE_URL/index.json?type=$type").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000; requestMethod = "GET"
            // Signed in: the server includes premium items' audio links when this account has a plan.
            runCatching {
                com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.let { u ->
                    com.google.android.gms.tasks.Tasks.await(u.getIdToken(false), 10, java.util.concurrent.TimeUnit.SECONDS)?.token
                }
            }.getOrNull()?.let { setRequestProperty("Authorization", "Bearer $it") }
        }
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            return parse(type, conn.inputStream.bufferedReader().readText())
        } finally { conn.disconnect() }
    }

    /** Parses a catalog response. Internal so it can be unit-tested without the network. */
    internal fun parse(type: String, body: String): List<Item> {
        val arr = JSONObject(body).optJSONArray("items") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            val id = o.optString("id"); val url = o.optString("audio")
            // A premium item comes without a link for a free account: keep it listed (locked) so people see what the plan adds.
            if (id.isBlank() || (url.isBlank() && !o.optBoolean("premium"))) return@mapNotNull null
            // Each recording is in one language (set in the console): show it only to people using the app in that language.
            val lang = o.optString("lang", "en").ifBlank { "en" }
            if (lang != (if (com.holysteps.app.i18n.I18n.spanish) "es" else "en")) return@mapNotNull null
            Item(
                id = id, type = type, title = o.optString("title"), author = o.optString("author"),
                category = o.optString("category"), premium = o.optBoolean("premium"),
                url = url, mime = o.optString("mime"), bytes = o.optLong("bytes"),
                replaces = o.optString("replaces"), script = o.optString("script"),
            )
        }
    }

    // ── Offline: the last catalog, and audio cached on play ──────────────────────────

    private fun libraryDir(context: Context, type: String) =
        File(context.filesDir, "library/$type").apply { mkdirs() }

    private fun indexFile(context: Context, type: String) = File(libraryDir(context, type), "index.json")

    private fun cacheIndex(context: Context, type: String, items: List<Item>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { it ->
                arr.put(JSONObject().apply {
                    put("id", it.id); put("title", it.title); put("author", it.author); put("category", it.category)
                    put("premium", it.premium); put("audio", it.url); put("mime", it.mime); put("bytes", it.bytes)
                    put("replaces", it.replaces); put("script", it.script)
                })
            }
            indexFile(context, type).writeText(JSONObject().put("items", arr).toString())
        }
    }

    internal fun readCachedIndex(context: Context, type: String): List<Item> =
        runCatching { parse(type, indexFile(context, type).readText()) }.getOrDefault(emptyList())

    private fun extOf(item: Item): String =
        item.url.substringBefore('?').substringAfterLast('.', "").lowercase().takeIf { it in setOf("m4a", "mp3", "ogg", "wav") } ?: "m4a"

    /** A local cached copy of the item's audio if it's been downloaded, otherwise null (stream from [Item.url]). */
    fun cachedFile(context: Context, item: Item): File? {
        val f = File(libraryDir(context, item.type), "${item.id}.${extOf(item)}")
        return f.takeIf { it.exists() && it.length() > 0 }
    }

    /** True when the item plays offline (already downloaded). */
    fun isDownloaded(context: Context, item: Item): Boolean = cachedFile(context, item) != null

    /** Downloads the item's audio for offline use; returns the local File, or null on failure. */
    suspend fun download(context: Context, item: Item, onProgress: (Float) -> Unit = {}): File? = withContext(Dispatchers.IO) {
        cachedFile(context, item)?.let { return@withContext it }
        val dir = libraryDir(context, item.type)
        val tmp = File(dir, ".dl-${item.id}")
        val out = File(dir, "${item.id}.${extOf(item)}")
        runCatching {
            val conn = (URL(item.url).openConnection() as HttpURLConnection).apply { connectTimeout = 10_000; readTimeout = 30_000 }
            try {
                if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: item.bytes
                conn.inputStream.use { ins ->
                    tmp.outputStream().use { os ->
                        val buf = ByteArray(64 * 1024); var readBytes = 0L; var n: Int
                        while (ins.read(buf).also { n = it } >= 0) {
                            os.write(buf, 0, n); readBytes += n
                            if (total > 0) onProgress((readBytes.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
                if (!tmp.renameTo(out)) { tmp.copyTo(out, overwrite = true); tmp.delete() }
                out
            } finally { conn.disconnect() }
        }.getOrElse { runCatching { tmp.delete() }; null }
    }
}
