package com.holysteps.app.data

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Where the places lookup stands for the square you are in. */
enum class PrayerStatus { WAITING_GPS, LOADING, READY, OFFLINE }

/** The prayer walk as the walk screen shows it. [latest] is the newest prayer; [prayed] every place so far. */
data class PrayerLive(
    val active: Boolean = false,
    val faith: Boolean = true,
    val aloud: Boolean = false,
    val status: PrayerStatus = PrayerStatus.WAITING_GPS,
    val latest: PrayerWalkEngine.Moment? = null,
    val prayed: List<PrayedPlace> = emptyList()
)

/** The prayer walk running inside the walk recorder, for the screen. Inactive when there isn't one. */
object PrayerWalkLive {
    /** What the screen can ask of the running prayer walk. */
    interface Controls {
        fun setAloud(on: Boolean)
        fun repeat()
    }

    private val _state = MutableStateFlow(PrayerLive())
    val state: StateFlow<PrayerLive> = _state.asStateFlow()
    @Volatile internal var session: Controls? = null

    internal fun publish(s: PrayerLive) { _state.value = s }
    internal fun update(f: (PrayerLive) -> PrayerLive) { _state.update(f) }

    /** Reading prayers aloud, switched during the walk. */
    fun setAloud(on: Boolean) { session?.setAloud(on) }
    /** Says the newest prayer again. */
    fun repeat() { session?.repeat() }
}

/**
 * One prayer walk, owned by WalkForegroundService for the length of a recorded outdoor walk. It feeds positions to the
 * engine, fetches the squares around you as you go (and the next one before you reach its edge), and reads each
 * prayer aloud when asked. Nothing it learns leaves the phone; [finish] hands back the list kept with the walk.
 */
class PrayerSession(
    private val app: Context,
    private val scope: CoroutineScope,
    private val faith: Boolean,
    aloud: Boolean,
    seed: Int,
    private val onMoment: (PrayerWalkEngine.Moment) -> Unit
) : PrayerWalkLive.Controls {
    private val engine = PrayerWalkEngine(faith, seed)
    private val loading = ConcurrentHashMap.newKeySet<String>()
    private val retryAt = ConcurrentHashMap<String, Long>()
    private val prayed = ArrayList<PrayedPlace>()
    @Volatile private var aloud = aloud
    @Volatile private var voice: PrayerVoice? = if (aloud) PrayerVoice(app) else null
    @Volatile private var here: String = ""
    @Volatile private var finished = false

    init {
        PrayerWalkLive.session = this
        PrayerWalkLive.publish(PrayerLive(active = true, faith = faith, aloud = aloud))
    }

    fun onFix(lat: Double, lon: Double, accuracyM: Float, speedMps: Float?, elapsedMs: Long, wallMs: Long) {
        if (finished) return
        here = PlaceCells.cellOf(lat, lon)
        if (accuracyM <= PrayerWalkEngine.MAX_ACCURACY_M * 2) ensureCells(lat, lon)
        val m = engine.onFix(lat, lon, accuracyM, speedMps, elapsedMs)
        if (m == null) { publishStatus(); return }
        val list = synchronized(prayed) { prayed += PrayedPlace(m.kind, m.name, m.lat, m.lon, wallMs, m.text); prayed.toList() }
        PrayerWalkLive.update { it.copy(latest = m, prayed = list, status = statusNow()) }
        if (aloud) voice?.say(PrayerWords.forGrace(m.kind, m.name, m.text))
        onMoment(m)
    }

    private fun ensureCells(lat: Double, lon: Double) {
        val now = SystemClock.elapsedRealtime()
        for (id in PlaceCells.cellsNear(lat, lon, 300.0)) {
            if (engine.hasCell(id) || id in loading || (retryAt[id] ?: 0L) > now) continue
            loading += id
            scope.launch {
                try {
                    val c = PlaceStore.cell(app, id)
                    if (c != null) engine.addCell(c) else retryAt[id] = SystemClock.elapsedRealtime() + 90_000L
                } finally {
                    loading -= id
                    publishStatus()
                }
            }
        }
    }

    private fun statusNow(): PrayerStatus {
        val h = here
        return when {
            h.isEmpty() -> PrayerStatus.WAITING_GPS
            engine.hasCell(h) -> PrayerStatus.READY
            h in loading -> PrayerStatus.LOADING
            retryAt.containsKey(h) -> PrayerStatus.OFFLINE
            else -> PrayerStatus.LOADING
        }
    }

    private fun publishStatus() {
        if (finished) return
        val s = statusNow()
        if (PrayerWalkLive.state.value.status != s) PrayerWalkLive.update { it.copy(status = s) }
    }

    override fun setAloud(on: Boolean) {
        aloud = on
        if (on && voice == null) voice = PrayerVoice(app)
        if (!on) voice?.stop()
        PrayerWalkLive.update { it.copy(aloud = on) }
        scope.launch { runCatching { app.holyDataStore.edit { it[PrefKeys.PRAYER_ALOUD] = on } } }
    }

    override fun repeat() {
        val m = PrayerWalkLive.state.value.latest ?: return
        if (voice == null) voice = PrayerVoice(app)
        voice?.say(PrayerWords.forGrace(m.kind, m.name, m.text))
    }

    /** Ends the session: stops the voice and returns the places prayed for, for the walk's record. */
    fun finish(): List<PrayedPlace> {
        finished = true
        voice?.shutdown(); voice = null
        if (PrayerWalkLive.session === this) PrayerWalkLive.session = null
        PrayerWalkLive.publish(PrayerLive())
        return synchronized(prayed) { prayed.toList() }
    }
}

/**
 * Prayers read aloud on a prayer walk, in Grace's voice only (the phone's own voice is never used). Her recordings are
 * the pack "prayer_walk": each prayer with the kind of place ("this school") where the place's name would be. It asks
 * for audio focus "may duck", so music or a podcast just dips while a prayer is read, and gives it back afterwards.
 */
internal class PrayerVoice(ctx: Context) {
    private val app = ctx.applicationContext
    private val am = ctx.getSystemService(AudioManager::class.java)
    private val attrs = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private var focus: AudioFocusRequest? = null
    private val scope = CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main)
    private var job: kotlinx.coroutines.Job? = null

    /** Reads [text] if Grace recorded it; otherwise nothing is spoken and the prayer stays on screen. */
    fun say(text: String) {
        job?.cancel()
        job = scope.launch {
            grab()
            try { com.holysteps.app.audio.GraceReader.read(app, com.holysteps.app.audio.GraceExtras.PRAYER_WALK, listOf(text)) }
            finally { release() }
        }
    }

    fun stop() { job?.cancel(); job = null; release() }

    fun shutdown() { stop() }

    private fun grab() {
        val m = am ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val r = focus ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attrs).build().also { focus = it }
                m.requestAudioFocus(r)
            } else {
                @Suppress("DEPRECATION")
                m.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            }
        }
    }

    private fun release() {
        val m = am ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) focus?.let { m.abandonAudioFocusRequest(it) }
            else @Suppress("DEPRECATION") m.abandonAudioFocus(null)
        }
    }
}
