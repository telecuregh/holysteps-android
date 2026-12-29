package com.holysteps.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import com.holysteps.app.data.AppState
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.isFreedomJourney
import com.holysteps.app.data.narrationKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Human narration recorded with Kokoro (the same open-source neural voices used
 * by GetOnTheJob), hosted on holysteps.org.
 *
 * Each Sanctuary journey, the breathing tools and the workout coach have their own
 * small "voice pack": every spoken line as its own MP3, joined into one file, plus
 * a JSON index of where each line sits. A pack is downloaded once, checked against
 * its SHA-256, kept on the phone, and works offline from then on. A line with no
 * recording (or no pack at all) is never read by the phone's own text-to-speech:
 * callers skip it, keep time silently, or (the workout coach) give a short beep.
 */
object VoicePacks {

    const val BASE_URL = "https://holysteps.org/voice"
    /** A narrator value older builds saved for the phone's built-in voice. Never played: it is treated as Grace. */
    const val DEVICE_VOICE = "device"

    data class Voice(val id: String, val name: String, val description: String, val gender: String)

    /** Narrators offered when the server has their recordings (index.json decides). */
    val NARRATORS = listOf(
        Voice("af_heart", "Grace", "Warm and gentle · American", "female"),
        Voice("am_michael", "Michael", "Calm and steady · American", "male")
    )

    /** Voices kept for one kind of content and not offered in the narrator picker: Onyx preaches the weekly sermon. */
    const val PREACHER = "am_onyx"
    val PREACHERS = listOf(Voice(PREACHER, "Onyx", "Calm and steady · American", "male"))

    /** Grace's Spanish recordings (Kokoro af_heart reading the Spanish text), served as their own voice folder. */
    const val SPANISH_NARRATOR = "es_heart"

    /** The recordings to use for [voice] and [packId]: in Spanish every narrator's sessions are Grace's Spanish
     *  recordings; the preacher (sermons) and the Bible chapters keep their own. */
    private val BIBLE_PACK = Regex("^b(kjv|asv|bbe|drc|wbt|ylt|rves)_")

    fun effectiveVoice(voice: String, packId: String): String =
        if (com.holysteps.app.i18n.I18n.spanish && voice != PREACHER && !BIBLE_PACK.containsMatchIn(packId) && NARRATORS.any { it.id == voice }) SPANISH_NARRATOR
        else voice

    /** Grace's English voice: what a Spanish listener hears for a session she hasn't recorded in Spanish yet. */
    const val ENGLISH_FALLBACK = "af_heart"

    /**
     * Pure: the recordings to try when [voice]'s pack can't be had. Only Grace's Spanish voice falls back, to her English
     * recording, and only when the voice index is known and doesn't have this pack ([notOnServer]). Offline with nothing
     * saved, or a download that failed, stays as it was (no recording: the player says so).
     */
    internal fun fallbackVoice(voice: String, notOnServer: Boolean): String? =
        if (voice == SPANISH_NARRATOR && notOnServer) ENGLISH_FALLBACK else null

    /** Packs Grace hasn't recorded in Spanish (per the voice index): their English recording plays. Cleared with each new index. */
    private val noSpanish: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** The voice folder [voice0]'s recordings of [packId] come from: [effectiveVoice], or English where Spanish is missing. */
    private fun sourceVoice(voice0: String, packId: String): String =
        effectiveVoice(voice0, packId).let { if (it == SPANISH_NARRATOR && packId in noSpanish) ENGLISH_FALLBACK else it }

    /** Any voice the server records, picker narrators and the preacher alike. */
    fun voiceById(id: String): Voice? = NARRATORS.firstOrNull { it.id == id } ?: PREACHERS.firstOrNull { it.id == id }

    data class Clip(val offset: Long, val length: Long, val ms: Int)

    class Pack internal constructor(val voice: String, val id: String, val file: File, private val clips: Map<String, Clip>) {
        fun clipFor(text: String): Clip? = clips[narrationKey(text)]
        val size: Int get() = clips.size
    }

    private data class PackEntry(val file: String, val json: String, val bytes: Long, val sha256: String)

    private val loaded = ConcurrentHashMap<String, Pack>()
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val revalidated: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val background = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var index: Map<String, Map<String, PackEntry>>? = null
    @Volatile private var indexFetchedAt = 0L
    @Volatile private var indexFailedAt = 0L

    /** "Save every session for offline use": survives the settings sheet closing. */
    data class BulkDownload(val voice: String, val progress: Float, val running: Boolean, val failed: Boolean)
    private val _bulk = MutableStateFlow<BulkDownload?>(null)
    val bulk: StateFlow<BulkDownload?> = _bulk.asStateFlow()

    fun journeyPackId(journeyId: String): String = when {
        journeyId.startsWith("breath_") || journeyId.startsWith("wbreath_") -> "breath"
        // Every Freedom session shares one pack, so downloading it never reveals which struggle.
        isFreedomJourney(journeyId) -> "freedom"
        else -> "j_$journeyId"
    }

    /** Narrators that have recordings on the server (falls back to the built-in list offline). */
    fun availableNarrators(): List<Voice> {
        val idx = index ?: return NARRATORS
        return NARRATORS.filter { idx.containsKey(it.id) }
    }

    /** True when this pack is already on the phone (no download needed). */
    fun isDownloaded(context: Context, voice0: String, packId: String): Boolean {
        val voice = sourceVoice(voice0, packId)
        return loaded.containsKey("$voice/$packId") || localPair(File(context.filesDir, "voice/$voice"), packId) != null
    }

    /**
     * Makes [packId] for [voice] available. A pack already on the phone is used at once
     * (a re-recorded version, if the server has one, is fetched quietly in the background);
     * otherwise it is downloaded, with [onProgress] from 0 to 1. [latest] insists on the
     * server's current version when it can be had. Returns null when no copy can be had
     * (offline on first use, server down) — callers then say so or beep; never the phone's voice.
     *
     * In Spanish, a session the server has no Spanish recording of (it isn't in the voice index) plays Grace's English
     * recording instead of nothing ([fallbackVoice]).
     */
    suspend fun ensure(
        context: Context,
        voice0: String,
        packId: String,
        latest: Boolean = false,
        onProgress: (Float) -> Unit = {}
    ): Pack? {
        if (voice0 == DEVICE_VOICE || (voiceById(voice0) == null && voice0 != SPANISH_NARRATOR)) return null
        denied.remove(packId)
        val voice = sourceVoice(voice0, packId)
        val got = obtain(context, voice, packId, latest, onProgress)
        if (got.pack != null) return got.pack
        val fallback = fallbackVoice(voice, got.notOnServer) ?: return null
        noSpanish += packId
        return obtain(context, fallback, packId, latest, onProgress).pack
    }

    /** The voices the player tries for [voice0]'s recording of [packId], in order: [ensure]'s voice (Grace's Spanish
     *  voice in Spanish, then her English one), then Grace and Michael (SanctuaryEngine.loadNarrator). */
    internal fun voicesTried(voice0: String, packId: String): List<String> {
        val v = effectiveVoice(voice0, packId)
        return listOfNotNull(v, if (v == SPANISH_NARRATOR) ENGLISH_FALLBACK else null, "af_heart", "am_michael").distinct()
    }

    /** Local-only check for the voices the player can use. Never fetch the remote index for a child. */
    internal fun savedNarration(context: Context, voice: String, packId: String): Boolean =
        voicesTried(voice, packId).any { v ->
            loaded.containsKey("$v/$packId") || localPair(File(context.filesDir, "voice/$v"), packId) != null
        }

    /** Pure: [packId] is in the voice index ([index]: voice to its pack ids) under one of [voices]. */
    internal fun listedUnder(index: Map<String, Set<String>>, voices: List<String>, packId: String): Boolean =
        voices.any { index[it]?.contains(packId) == true }

    /**
     * True when [packId] can play for [voice0]: a recording is on the phone, or the voice index (fetched, or the copy
     * saved on the phone) lists one. False when it isn't recorded yet, and when that can't be known (offline with no
     * saved index, the server down): a "Listen" button is then left out and the text is read on screen instead.
     */
    suspend fun recorded(context: Context, voice0: String, packId: String): Boolean = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val voices = voicesTried(voice0, packId)
        if (savedNarration(app, voice0, packId)) return@withContext true
        if (com.holysteps.app.data.KidsMode.active) return@withContext false
        val idx = runCatching { loadIndex(app) }.getOrNull() ?: return@withContext false
        listedUnder(idx.mapValues { it.value.keys }, voices, packId)
    }

    /** Packs the voice index doesn't list in the last voice asked for (not recorded yet): the player says "Audio not available yet". */
    private class PlanRefused : Exception()
    private val denied = ConcurrentHashMap.newKeySet<String>()
    fun accessRefused(packId: String) = packId in denied

    private val unrecordedPacks: MutableSet<String> = ConcurrentHashMap.newKeySet()

    /** True when the server's voice index was reached and has no recording of [packId] yet. */
    fun notRecordedYet(packId: String): Boolean = packId in unrecordedPacks

    /** What [obtain] found: the pack, or null; [notOnServer] when the voice index is known and doesn't list it. */
    private class Obtained(val pack: Pack?, val notOnServer: Boolean)

    /** [ensure] for one voice folder exactly as named (no language mapping). */
    private suspend fun obtain(context: Context, voice: String, packId: String, latest: Boolean, onProgress: (Float) -> Unit): Obtained {
        val key = "$voice/$packId"
        if (!latest) loaded[key]?.let { return Obtained(it, false) }
        val appContext = context.applicationContext
        val lock = locks.getOrPut(key) { Mutex() }
        return lock.withLock {
            withContext(Dispatchers.IO) {
                val dir = File(appContext.filesDir, "voice/$voice").apply { mkdirs() }
                val current = loaded[key] ?: localPack(dir, voice, packId)
                // A child's space streams nothing (KidsMode): only a recording already on the phone plays.
                if (com.holysteps.app.data.KidsMode.active) {
                    current?.let { loaded[key] = it }
                    return@withContext Obtained(current, false)
                }
                if (!latest && current != null) {
                    loaded[key] = current
                    revalidateLater(appContext, voice, packId)
                    return@withContext Obtained(current, false)
                }
                val index = runCatching { loadIndex(appContext) }.getOrNull()
                val listed = index?.get(voice)?.get(packId)
                // A recording added since the list was last fetched (new chapters, new sessions): ask the server once more.
                val entry = if (listed == null && current == null && System.currentTimeMillis() - indexFetchedAt > 120_000L)
                    runCatching { loadIndex(appContext, force = true)?.get(voice)?.get(packId) }.getOrNull()
                else listed
                val pack = when {
                    entry == null -> current
                    current != null && current.file.name == entry.file -> current
                    else -> runCatching { fetchPack(dir, voice, packId, entry, onProgress) }
                        .onFailure { if (it is PlanRefused) denied.add(packId) }.getOrNull() ?: current
                }
                // Reached the server but still nothing to play: tell the team (not recorded yet, or the download failed).
                // Paid narration isn't served to accounts without a plan, so its downloads failing isn't reported.
                if (pack == null && index != null && (entry == null || packId !in com.holysteps.app.data.paidJourneyPackIds()))
                    com.holysteps.app.data.FeatureUse.problem(if (entry == null) "voice_missing" else "pack_failed", "$voice/$packId")
                pack?.also { install(key, dir, packId, it) }
                val notListed = pack == null && index != null && entry == null
                if (notListed) unrecordedPacks += packId else if (pack != null) unrecordedPacks -= packId
                Obtained(pack, notListed)
            }
        }
    }

    /** Once per app run, checks whether the server has a newer recording of a pack in use. */
    private fun revalidateLater(context: Context, voice: String, packId: String) {
        if (!revalidated.add("$voice/$packId")) return
        background.launch { runCatching { ensure(context, voice, packId, latest = true) } }
    }

    /** Makes [pack] the one in use, then clears older recordings of it off the phone. */
    private fun install(key: String, dir: File, packId: String, pack: Pack) {
        loaded[key] = pack
        val keep = setOf(pack.file.name, pack.file.name.removeSuffix(".pack") + ".json")
        dir.listFiles()?.filter { it.name.startsWith("$packId.") && it.name !in keep }
            ?.forEach { runCatching { it.delete() } }
    }

    /**
     * Packs of [voice] not yet on the phone: (count, bytes), or null when the server can't be reached. Without
     * [includePaid] the paid sessions' packs aren't counted: [downloadAll] doesn't fetch them, so the row could never
     * reach "Every session is saved".
     */
    suspend fun pendingDownload(context: Context, voice0: String, includePaid: Boolean = true): Pair<Int, Long>? = withContext(Dispatchers.IO) {
        val voice = effectiveVoice(voice0, "")
        val packs = runCatching { loadIndex(context) }.getOrNull()?.get(voice) ?: return@withContext null
        val dir = File(context.filesDir, "voice/$voice")
        val paid = if (includePaid) emptySet() else com.holysteps.app.data.paidJourneyPackIds()
        val missing = missingPacks(packs.mapValues { (_, e) -> e.file to e.bytes }, paid) { name, bytes -> File(dir, name).let { it.exists() && it.length() == bytes } }
        missing.size to missing.sumOf { it.second }
    }

    /** Pure: the (file, bytes) of the packs in [packs] (id to file and size) that aren't on the phone, paid ones left out. */
    internal fun missingPacks(packs: Map<String, Pair<String, Long>>, paid: Set<String>, onPhone: (String, Long) -> Boolean): List<Pair<String, Long>> =
        packs.filterKeys { it !in paid }.values.filter { (name, bytes) -> !onPhone(name, bytes) }

    /** Downloads every session, the breathing tools and the coach for [voice] (for offline use). */
    suspend fun downloadAll(context: Context, voice: String, includePaid: Boolean = true, onProgress: (Float) -> Unit): Boolean {
        // Paid sessions' narration is only served to accounts with a plan, so it isn't fetched without one.
        val paid = if (includePaid) emptySet() else com.holysteps.app.data.paidJourneyPackIds()
        val ids = withContext(Dispatchers.IO) { runCatching { loadIndex(context.applicationContext) }.getOrNull()?.get(effectiveVoice(voice, ""))?.keys?.filter { it !in paid }?.sorted() }
            ?: return false
        var ok = true
        ids.forEachIndexed { i, id ->
            if (ensure(context, voice, id, latest = true) { p -> onProgress((i + p) / ids.size) } == null) ok = false
            onProgress((i + 1f) / ids.size)
        }
        return ok
    }

    /** Starts [downloadAll] in the background; progress is published on [bulk]. */
    fun startDownloadAll(context: Context, voice: String, includePaid: Boolean = true) {
        if (_bulk.value?.running == true) return
        val app = context.applicationContext
        _bulk.value = BulkDownload(voice, 0f, running = true, failed = false)
        background.launch {
            val ok = runCatching {
                downloadAll(app, voice, includePaid) { p -> _bulk.value = BulkDownload(voice, p, running = true, failed = false) }
            }.getOrDefault(false)
            _bulk.value = BulkDownload(voice, 1f, running = false, failed = !ok)
        }
    }

    /** What happened to one line: it played, there is no recording of it, or the recording wouldn't play. */
    enum class LineResult { PLAYED, NO_RECORDING, FAILED }

    /** Plays one recorded line to the end. Returns false if the line isn't in [pack] or won't play. */
    suspend fun play(pack: Pack?, text: String, volume: Float = 1f, usage: Int = AudioAttributes.USAGE_MEDIA, speed: Float = 1f): Boolean =
        playLine(pack, text, volume, usage, speed) == LineResult.PLAYED

    /**
     * Plays one recorded line and says what happened. A recording that fails to play (a decoder hiccup, audio focus
     * lost mid-prepare) is tried once more before it counts as [LineResult.FAILED], so a passing error doesn't leave
     * the line silent.
     */
    suspend fun playLine(pack: Pack?, text: String, volume: Float = 1f, usage: Int = AudioAttributes.USAGE_MEDIA, speed: Float = 1f): LineResult {
        // A pack refreshed in the background replaces the one the caller holds.
        val p = pack?.let { loaded["${it.voice}/${it.id}"] ?: it } ?: return LineResult.NO_RECORDING
        val clip = p.clipFor(text) ?: return LineResult.NO_RECORDING
        if (playClip(p, clip, volume, usage, speed)) return LineResult.PLAYED
        kotlinx.coroutines.delay(250)
        return if (playClip(p, clip, volume, usage, speed)) LineResult.PLAYED else LineResult.FAILED
    }

    /**
     * Pure: the lines of [texts] that [pack] has no recording of (in Spanish a line also counts as recorded when its
     * translation [alt] is). The player checks this before it starts, so a session whose script changed after Grace
     * recorded it says so instead of moving the captions in silence.
     */
    fun unrecorded(pack: Pack, texts: List<String>, alt: ((String) -> String)? = null): List<String> =
        texts.filter { t -> pack.clipFor(t) == null && (alt == null || pack.clipFor(alt(t)) == null) }

    private suspend fun playClip(p: Pack, clip: Clip, volume: Float, usage: Int, speed: Float): Boolean {
        return withContext(Dispatchers.Main) {
            val player = MediaPlayer()
            var failed = false
            try {
                player.setAudioAttributes(
                    AudioAttributes.Builder().setUsage(usage)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                FileInputStream(p.file).use { input -> player.setDataSource(input.fd, clip.offset, clip.length) }
                player.setVolume(volume, volume)
                player.prepare()
                suspendCancellableCoroutine<Unit> { cont ->
                    player.setOnCompletionListener { if (cont.isActive) cont.resume(Unit) }
                    player.setOnErrorListener { _, _, _ -> failed = true; if (cont.isActive) cont.resume(Unit); true }
                    cont.invokeOnCancellation { runCatching { player.stop() } }
                    player.start()
                    // Listening speed, set once playing so the clip can't start before the listeners. The Bible player
                    // passes its own speed; every other recorded voice also follows the pace chosen in Profile.
                    val rate = if (BIBLE_PACK.containsMatchIn(p.id)) speed else speed * VoicePace.current
                    if (rate != 1f) runCatching { player.playbackParams = player.playbackParams.setSpeed(rate.coerceIn(0.5f, 2f)) }
                }
                !failed
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            } finally {
                runCatching { player.release() }
            }
        }
    }

    /**
     * Plays a workout cue over whatever else is playing (the listener's music dips for
     * the cue, the way running apps do it). Returns false if the line isn't recorded.
     */
    suspend fun playCue(context: Context, pack: Pack?, text: String): Boolean {
        val p = pack?.let { loaded["${it.voice}/${it.id}"] ?: it } ?: return false
        if (p.clipFor(text) == null) return false
        val am = context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return play(p, text)
        val request = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                ).build()
        } else null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
            am.requestAudioFocus(request)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        }
        try {
            return play(p, text)
        } finally {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && request != null) {
                am.abandonAudioFocusRequest(request)
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
    }

    // ── Index + downloads ─────────────────────────────────────────────────────

    private fun loadIndex(context: Context, force: Boolean = false): Map<String, Map<String, PackEntry>>? {
        val now = System.currentTimeMillis()
        if (!force) index?.let { if (now - indexFetchedAt < INDEX_TTL_MS) return it }
        val cacheFile = File(context.filesDir, "voice/index.json")
        // After a failed fetch, don't keep the listener waiting on the network for a minute.
        val fresh = if (now - indexFailedAt < 60_000L) null else runCatching {
            httpGetText("$BASE_URL/index.json", connectMs = 8_000, readMs = 15_000).also { body ->
                parseIndex(body) // only cache what parses
                cacheFile.parentFile?.mkdirs()
                val tmp = File(cacheFile.parentFile, "index.json.part")
                tmp.writeText(body)
                if (!tmp.renameTo(cacheFile)) cacheFile.writeText(body)
            }
        }.onFailure { indexFailedAt = now }.getOrNull()
        if (fresh == null) index?.let { return it }
        val text = fresh ?: runCatching { cacheFile.readText() }.getOrNull() ?: return null
        val parsed = runCatching { parseIndex(text) }.getOrNull() ?: return null
        index = parsed
        if (fresh != null) { indexFetchedAt = now; noSpanish.clear() }
        return parsed
    }

    private fun parseIndex(text: String): Map<String, Map<String, PackEntry>> {
        val root = JSONObject(text)
        val voices = root.optJSONObject("voices") ?: return emptyMap()
        val out = HashMap<String, Map<String, PackEntry>>()
        for (voice in voices.keys()) {
            val packs = voices.optJSONObject(voice)?.optJSONObject("packs") ?: continue
            val m = HashMap<String, PackEntry>()
            for (id in packs.keys()) {
                val p = packs.optJSONObject(id) ?: continue
                val file = p.optString("file"); val json = p.optString("json")
                if (!SAFE_NAME.matches(file) || !SAFE_NAME.matches(json)) continue
                m[id] = PackEntry(file, json, p.optLong("bytes"), p.optString("sha256"))
            }
            out[voice] = m
        }
        return out
    }

    private fun fetchPack(dir: File, voice: String, packId: String, e: PackEntry, onProgress: (Float) -> Unit): Pack {
        val packFile = File(dir, e.file)
        val jsonFile = File(dir, e.json)
        if (!(packFile.exists() && packFile.length() == e.bytes)) {
            download("$BASE_URL/$voice/${e.file}", packFile, e.bytes, e.sha256, onProgress)
        }
        if (!jsonFile.exists()) {
            val body = httpGetText("$BASE_URL/$voice/${e.json}")
            JSONObject(body).getJSONObject("clips") // only keep a clip list that parses
            val tmp = File(dir, e.json + ".part")
            tmp.writeText(body)
            if (!tmp.renameTo(jsonFile)) throw IllegalStateException("rename")
        }
        return runCatching { readPack(voice, packId, packFile, jsonFile) }.getOrElse { jsonFile.delete(); throw it }
    }

    /** The newest complete recording of [packId] on the phone (pack plus its clip list). */
    private fun localPair(dir: File, packId: String): Pair<File, File>? =
        dir.listFiles()
            ?.filter { it.name.startsWith("$packId.") && it.name.endsWith(".pack") }
            ?.sortedByDescending { it.lastModified() }
            ?.firstNotNullOfOrNull { pack ->
                File(dir, pack.name.removeSuffix(".pack") + ".json").takeIf { it.exists() }?.let { pack to it }
            }

    private fun localPack(dir: File, voice: String, packId: String): Pack? {
        val (pack, json) = localPair(dir, packId) ?: return null
        return runCatching { readPack(voice, packId, pack, json) }.getOrNull()
    }

    private fun readPack(voice: String, packId: String, packFile: File, jsonFile: File): Pack {
        val clipsJson = JSONObject(jsonFile.readText()).getJSONObject("clips")
        val clips = HashMap<String, Clip>(clipsJson.length())
        for (k in clipsJson.keys()) {
            val a = clipsJson.getJSONArray(k)
            clips[k] = Clip(a.getLong(0), a.getLong(1), a.getInt(2))
        }
        return Pack(voice, packId, packFile, clips)
    }

    private fun download(url: String, target: File, expectedBytes: Long, sha256: String, onProgress: (Float) -> Unit) {
        val tmp = File(target.parentFile, target.name + ".part")
        val conn = open(url)
        try {
            if (conn.responseCode == 403 || conn.responseCode == 401) throw PlanRefused()
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val md = MessageDigest.getInstance("SHA-256")
            var done = 0L
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        done += n
                        if (expectedBytes > 0) onProgress((done.toFloat() / expectedBytes).coerceIn(0f, 1f))
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (sha256.isNotBlank() && !hex.equals(sha256, ignoreCase = true)) {
                tmp.delete(); throw IllegalStateException("checksum mismatch")
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) throw IllegalStateException("rename")
        } finally {
            conn.disconnect()
            if (tmp.exists() && !target.exists()) tmp.delete()
        }
    }

    private fun httpGetText(url: String, connectMs: Int = 15_000, readMs: Int = 30_000): String {
        val conn = open(url, connectMs, readMs)
        try {
            if (conn.responseCode == 403 || conn.responseCode == 401) throw PlanRefused()
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
    }

    private fun open(url: String, connectMs: Int = 15_000, readMs: Int = 30_000): HttpURLConnection =
        (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = connectMs
            readTimeout = readMs
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "HolySteps-Android")
            // Narration for paid sessions is only served to signed-in accounts with a plan.
            if ("/voice/" in url && !url.endsWith("index.json")) idToken()?.let { setRequestProperty("X-HS-Pass", it) }
        }

    /** The account's sign-in token (called on a download thread, never the main one), or null when signed out. */
    private fun idToken(): String? = try { com.holysteps.app.data.ContentPass.blocking(com.holysteps.app.HolyStepsApp.instance) } catch (_: Exception) { null }

    private const val INDEX_TTL_MS = 6 * 60 * 60 * 1000L
    private val SAFE_NAME = Regex("""^[a-z0-9_]+\.[0-9a-f]{12}\.(pack|json)$""")
}

/**
 * The narrator this person hears: their saved choice, or Grace by default. A phone voice saved by an older build becomes Grace.
 */
fun AppState.narratorVoice(): String {
    val saved = sanctuaryVoice
    return when {
        VoicePacks.NARRATORS.any { it.id == saved } -> saved
        else -> "af_heart"      // Grace reads everything; a phone voice saved by an earlier build becomes Grace
    }
}
