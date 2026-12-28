package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

// ═══════════════════════════════════════════════════════════════════════════════
// Trainer photos and videos.
//
// The people who run HolySteps add real trainer footage on the server, tied to a workout or walk plan id. The app
// downloads the small catalog (a list of ids and links), shows the trainer's picture on that workout, and plays the
// clip when asked. A workout with no clip shows nothing extra, so an empty catalog changes nothing.
//
// Everything that arrives from the network is checked here before it reaches the screen: https only, no addresses
// with a user name or port, known media extensions, bounded lengths.
// ═══════════════════════════════════════════════════════════════════════════════

data class TrainerClip(
    val routineId: String,
    val trainer: String,
    val title: String,
    val credit: String,
    val photoUrl: String,
    val videoUrl: String
) {
    fun matches(gender: UserGender): Boolean {
        val name = when (gender) {
            UserGender.MALE -> "Kojo"
            UserGender.FEMALE -> "Amara"
            UserGender.UNSET -> return trainer.removePrefix("Coach ") in setOf("Kojo", "Amara")
        }
        return trainer == name || trainer == "Coach $name"
    }
    val hasPhoto: Boolean get() = photoUrl.isNotEmpty()
    val hasVideo: Boolean get() = videoUrl.isNotEmpty()
}

/**
 * Adds this account's sign-in to a request for HolySteps' own workout media: the server only serves trainer photos,
 * clips and the catalog to signed-in app accounts. Blocking: call it on a background thread.
 */
internal fun isTrainerRequest(url: URL): Boolean =
    url.toExternalForm() == TRAINER_CATALOG_URL || TRAINER_FILE.matches(url.toExternalForm())

private val TRAINER_FILE = Regex("""https://holysteps[.]org/holysteps/trainers/(woman_3d|man_3d|woman_a|man_b)/[A-Z][A-Z0-9_]{1,39}[.](jpg|mp4)""")

fun addHolyStepsSignIn(c: HttpURLConnection) {
    if (!isTrainerRequest(c.url)) return
    c.instanceFollowRedirects = false
    c.useCaches = false
    val token = runCatching {
        val user = FirebaseGate.currentUser() ?: return@runCatching null
        com.google.android.gms.tasks.Tasks.await(
            user.getIdToken(false), 8L, java.util.concurrent.TimeUnit.SECONDS
        ).token
    }.getOrNull()
    if (!token.isNullOrBlank()) {
        c.setRequestProperty("Authorization", "Bearer $token")
    } else {
        runCatching { ContentPass.blocking(com.holysteps.app.HolyStepsApp.instance) }.getOrNull()?.let { c.setRequestProperty("X-HS-Pass", it) }
    }
}

const val TRAINER_CATALOG_URL = "https://holysteps.org/holysteps/api/trainer-media"
private const val MAX_URL_LENGTH = 500
private const val MAX_CATALOG_ITEMS = 200
private val ROUTINE_ID = Regex("^[a-z0-9_]{1,40}$")
private val PHOTO_EXT = setOf("jpg", "jpeg", "png", "webp")
private val VIDEO_EXT = setOf("mp4", "webm", "m3u8")

/** The link if it is a safe public https media address of the given kind, otherwise "". */
fun safeMediaUrl(raw: String?, video: Boolean): String {
    val s = raw?.trim().orEmpty()
    if (s.isEmpty() || s.length > MAX_URL_LENGTH) return ""
    val u = runCatching { URI(s) }.getOrNull() ?: return ""
    val host = u.host?.lowercase().orEmpty()
    if (u.scheme != "https" || u.userInfo != null || u.port != -1 || u.rawQuery?.contains(' ') == true) return ""
    if (!host.contains('.') || host.endsWith(".local") || host.endsWith(".internal") || host.endsWith(".localhost")) return ""
    if (host.all { it.isDigit() || it == '.' } || host.contains(':')) return ""        // no raw IP addresses
    val ext = u.path.orEmpty().substringAfterLast('.', "").lowercase()
    if (ext !in (if (video) VIDEO_EXT else PHOTO_EXT)) return ""
    return s
}

private fun cleanText(s: String, max: Int) = s.filter { it >= ' ' && it != '\u007f' }.trim().take(max)

/** Reads the server's catalog. Never throws: anything unreadable is skipped, and an entry with no usable media is dropped. */
fun parseTrainerCatalog(json: String): Map<String, TrainerClip> {
    val out = LinkedHashMap<String, TrainerClip>()
    runCatching {
        val items = JSONObject(json).optJSONArray("items") ?: return@runCatching
        for (i in 0 until minOf(items.length(), MAX_CATALOG_ITEMS)) {
            val o = items.optJSONObject(i) ?: continue
            val id = o.optString("routineId")
            if (!ROUTINE_ID.matches(id)) continue
            val photo = safeMediaUrl(o.optString("photo"), video = false)
            val video = safeMediaUrl(o.optString("video"), video = true)
            if (photo.isEmpty() && video.isEmpty()) continue
            out[id] = TrainerClip(
                routineId = id,
                trainer = cleanText(o.optString("trainer"), 80),
                title = cleanText(o.optString("title"), 80),
                credit = cleanText(o.optString("credit"), 160),
                photoUrl = photo,
                videoUrl = video
            )
        }
    }
    return out
}

/** The downloaded catalog, kept on the phone so workouts show their trainer offline. Refreshed at most every few hours. */
object TrainerMedia {
    private const val CACHE_FILE = "trainer-media.json"
    private const val MAX_AGE_MS = 6L * 60 * 60 * 1000
    private const val MAX_BYTES = 512 * 1024

    private val _catalog = MutableStateFlow<Map<String, TrainerClip>>(emptyMap())
    val catalog: StateFlow<Map<String, TrainerClip>> get() = _catalog
    private val lock = Mutex()
    @Volatile private var loadedFromDisk = false

    fun clipFor(routineId: String): TrainerClip? = _catalog.value[routineId]

    /** Loads the saved catalog, then refreshes it from the server when it is old. Silent when offline. */
    suspend fun refresh(ctx: Context, force: Boolean = false) = withContext(Dispatchers.IO) {
        lock.withLock {
            val file = File(ctx.applicationContext.filesDir, CACHE_FILE)
            if (!loadedFromDisk) {
                loadedFromDisk = true
                runCatching { if (file.exists() && file.length() <= MAX_BYTES) _catalog.value = parseTrainerCatalog(file.readText()) }
            }
            val fresh = file.exists() && System.currentTimeMillis() - file.lastModified() < MAX_AGE_MS
            if (fresh && !force) return@withLock
            runCatching {
                val u = URL(TRAINER_CATALOG_URL)
                val c = u.openConnection() as HttpURLConnection
                try {
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 8_000; c.readTimeout = 10_000
                    c.setRequestProperty("Accept", "application/json")
                    addHolyStepsSignIn(c)
                    if (c.responseCode != 200) return@runCatching
                    val body = c.inputStream.use { it.readBytes() }
                    if (body.size > MAX_BYTES) return@runCatching
                    val text = String(body, Charsets.UTF_8)
                    val parsed = parseTrainerCatalog(text)
                    val tmp = File(file.parentFile, "$CACHE_FILE.tmp")
                    tmp.writeText(text)
                    if (!tmp.renameTo(file)) { file.writeText(text); tmp.delete() }
                    _catalog.value = parsed
                } finally { c.disconnect() }
            }
        }
    }
}
