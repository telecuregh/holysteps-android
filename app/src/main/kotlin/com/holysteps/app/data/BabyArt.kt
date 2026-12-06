package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.math.roundToInt

/**
 * Week-by-week pregnancy illustrations that turn: up to 8 pictures of the same baby for each week (every 45°),
 * published on our server and listed in /baby-art/index.json. The app downloads only the week being viewed (and
 * quietly the next one), checks each file's SHA-256, keeps it on the phone, and works offline after that.
 * Nothing about the person is sent: the requests carry no account or pregnancy details.
 */
object BabyArt {
    const val BASE_URL = "https://holysteps.org/baby-art"
    const val FIRST_WEEK = 4
    const val LAST_WEEK = 40
    val ANGLES = listOf(0, 45, 90, 135, 180, 225, 270, 315)

    data class Frame(val angle: Int, val file: String, val bytes: Long, val sha256: String)

    /** Skin tones the pictures come in. The person picks the one that looks like their family. */
    enum class Tone(val id: String, val label: String) { LIGHT("light", "Lighter"), MEDIUM("medium", "Medium"), DARK("dark", "Darker");
        companion object { fun of(id: String?) = values().firstOrNull { it.id == id } }
    }

    /** What's published: for each tone, the frames of each week. */
    data class Index(val tones: Map<Tone, Map<Int, List<Frame>>>) {
        /** Tones with a picture for every week. */
        val completeTones: List<Tone> get() = Tone.values().filter { t -> tones[t]?.keys?.containsAll((FIRST_WEEK..LAST_WEEK).toList()) == true }
        /** Tones the person can choose: any with pictures. A week not drawn yet in their tone says it's coming soon. */
        val offeredTones: List<Tone> get() = Tone.values().filter { !tones[it].isNullOrEmpty() }
        fun frames(tone: Tone, week: Int): List<Frame>? = tones[tone]?.get(week)
        /**
         * The week to show for [week] in [tone]: that week when it is drawn, otherwise the closest drawn week
         * (the earlier one wins a tie, so a baby never looks further along than the pregnancy). Null when the tone has no pictures.
         */
        fun nearestWeek(tone: Tone, week: Int): Int? {
            val drawn = tones[tone]?.filterValues { it.isNotEmpty() }?.keys ?: return null
            if (week in drawn) return week
            return drawn.minWithOrNull(compareBy<Int> { kotlin.math.abs(it - week) }.thenBy { it })
        }
        fun isEmpty() = tones.values.all { it.isEmpty() }
        companion object { val EMPTY = Index(emptyMap()) }
    }

    /** The tone to show: the person's choice while it has pictures, otherwise the first complete tone, otherwise any tone with pictures. */
    fun toneToShow(idx: Index, chosen: Tone?): Tone? =
        chosen?.takeIf { it in idx.offeredTones } ?: idx.completeTones.firstOrNull() ?: idx.offeredTones.firstOrNull()

    private val FILE_RE = Regex("""^week(0[4-9]|[1-3][0-9]|40)_(light|medium|dark)_(000|045|090|135|180|225|270|315)\.[0-9a-f]{12}\.webp$""")
    private val HEX64 = Regex("^[0-9a-f]{64}$")
    private const val MAX_BYTES = 2_000_000L
    private const val INDEX_TTL_MS = 24 * 60 * 60 * 1000L

    fun clampWeek(week: Int): Int = week.coerceIn(FIRST_WEEK, LAST_WEEK)

    /** The frame to show after dragging [dragPx] from frame [start]: one frame per [stepPx], wrapping around. */
    fun frameAfterDrag(start: Int, dragPx: Float, stepPx: Float, count: Int): Int =
        if (count <= 1 || stepPx <= 0f) 0 else Math.floorMod(start + (dragPx / stepPx).roundToInt(), count)

    /** Reads index.json: { "tones": { "light": { "20": [ { "angle": 0, "file": "...", "bytes": 1, "sha256": "..." } ] } } }. Bad entries are dropped. */
    fun parseIndex(json: String): Index {
        val tones = runCatching { JSONObject(json).getJSONObject("tones") }.getOrNull() ?: return Index.EMPTY
        val out = HashMap<Tone, Map<Int, List<Frame>>>()
        for (t in Tone.values()) {
            val weeks = tones.optJSONObject(t.id) ?: continue
            parseWeeks(weeks, t).takeIf { it.isNotEmpty() }?.let { out[t] = it }
        }
        return Index(out)
    }

    private fun parseWeeks(weeks: JSONObject, tone: Tone): Map<Int, List<Frame>> {
        val out = HashMap<Int, List<Frame>>()
        for (key in weeks.keys()) {
            val week = key.toIntOrNull()?.takeIf { it in FIRST_WEEK..LAST_WEEK } ?: continue
            val arr = weeks.optJSONArray(key) ?: continue
            val frames = (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val f = Frame(o.optInt("angle", -1), o.optString("file"), o.optLong("bytes"), o.optString("sha256").lowercase())
                val m = FILE_RE.matchEntire(f.file) ?: return@mapNotNull null
                if (m.groupValues[1].toInt() != week || m.groupValues[2] != tone.id || m.groupValues[3].toInt() != f.angle) return@mapNotNull null
                if (f.angle !in ANGLES || f.bytes !in 1..MAX_BYTES || !HEX64.matches(f.sha256)) return@mapNotNull null
                f
            }.distinctBy { it.angle }.sortedBy { it.angle }
            if (frames.isNotEmpty()) out[week] = frames
        }
        return out
    }

    private val lock = Mutex()
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var index: Index? = null
    @Volatile private var indexAt = 0L

    private fun dir(ctx: Context) = File(ctx.applicationContext.filesDir, "baby-art").apply { mkdirs() }

    /** What's published (cached for a day; the last copy on the phone is used when offline). Empty when nothing is published. */
    suspend fun published(ctx: Context): Index = withContext(Dispatchers.IO) {
        lock.withLock {
            val now = System.currentTimeMillis()
            index?.let { if (now - indexAt < INDEX_TTL_MS) return@withLock it }
            val cached = File(dir(ctx), "index.json")
            val fresh = runCatching { httpGetText("$BASE_URL/index.json") }.getOrNull()
            val parsed = when {
                fresh != null -> parseIndex(fresh).also { if (!it.isEmpty()) runCatching { cached.writeText(fresh) } else runCatching { cached.delete() } }
                cached.exists() -> parseIndex(runCatching { cached.readText() }.getOrDefault(""))
                else -> Index.EMPTY
            }
            index = parsed
            // A failed fetch (offline, server down) is tried again in 5 minutes, not tomorrow.
            indexAt = if (fresh != null) now else now - INDEX_TTL_MS + 5 * 60_000L
            if (fresh != null) cleanUp(ctx, parsed)
            parsed
        }
    }

    /** The pictures for [week] in [tone] on the phone, downloading any that are missing. Null when not published or can't be fetched. */
    suspend fun frames(ctx: Context, tone: Tone, week: Int): List<File>? = withContext(Dispatchers.IO) {
        val w = clampWeek(week)
        val list = published(ctx).frames(tone, w) ?: return@withContext null
        val files = list.mapNotNull { f ->
            val target = File(dir(ctx), f.file)
            if (target.exists() && target.length() == f.bytes) target
            else runCatching { download("$BASE_URL/${f.file}", target, f.bytes, f.sha256); target }.getOrNull()
        }
        // Quietly get the next week ready too.
        if (files.isNotEmpty() && w < LAST_WEEK) background.launch { runCatching { prefetch(ctx, tone, w + 1) } }
        files.takeIf { it.isNotEmpty() }
    }

    /** What the screen shows: the pictures, and the week they are drawn for (not [week] itself while that week is still being drawn). */
    data class Shown(val week: Int, val files: List<File>)

    /** The pictures for [week] in [tone], or for the closest drawn week in that tone until the real ones are published. */
    suspend fun framesOrClosest(ctx: Context, tone: Tone, week: Int): Shown? {
        val near = published(ctx).nearestWeek(tone, clampWeek(week)) ?: return null
        val files = frames(ctx, tone, near) ?: return null
        return Shown(near, files)
    }

    private suspend fun prefetch(ctx: Context, tone: Tone, week: Int) {
        val list = published(ctx).frames(tone, week) ?: return
        list.forEach { f ->
            val target = File(dir(ctx), f.file)
            if (!(target.exists() && target.length() == f.bytes)) runCatching { download("$BASE_URL/${f.file}", target, f.bytes, f.sha256) }
        }
    }

    /** Removes pictures that are no longer published (a redrawn week gets a new file name). */
    private fun cleanUp(ctx: Context, idx: Index) {
        val keep = idx.tones.values.flatMap { it.values.flatten() }.map { it.file }.toSet() + "index.json"
        dir(ctx).listFiles()?.forEach { if (it.name !in keep) it.delete() }
    }

    private fun download(url: String, target: File, expected: Long, sha256: String) {
        val tmp = File(target.parentFile, target.name + ".part")
        val conn = open(url)
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        done += n
                        if (done > MAX_BYTES) throw IllegalStateException("too large")
                        out.write(buf, 0, n); md.update(buf, 0, n)
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (done != expected || hex != sha256) throw IllegalStateException("checksum mismatch")
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) throw IllegalStateException("rename")
        } finally {
            conn.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }

    private fun httpGetText(url: String): String {
        val conn = open(url)
        try {
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText().take(200_000) }
        } finally { conn.disconnect() }
    }

    /** The skin tone the person picked (kept on the phone only), or null if they haven't. */
    fun chosenTone(ctx: Context): Tone? = Tone.of(ctx.getSharedPreferences("baby_art", Context.MODE_PRIVATE).getString("tone", null))

    fun choose(ctx: Context, tone: Tone) { ctx.getSharedPreferences("baby_art", Context.MODE_PRIVATE).edit().putString("tone", tone.id).apply() }

    private fun open(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        instanceFollowRedirects = false
        setRequestProperty("User-Agent", "HolySteps-Android")
    }
}
