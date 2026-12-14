package com.holysteps.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface MusicSource {
    data class Hymn(val hymnId: String) : MusicSource
    data class DeviceFile(val uri: String) : MusicSource
    /** A song that comes inside the app, e.g. "music/remember_me.m4a". */
    data class Asset(val path: String) : MusicSource
}

class MusicItem(val id: String, val title: String, val subtitle: String, val source: MusicSource)

fun hymnItem(h: com.holysteps.app.audio.Hymn) = MusicItem("hymn:${h.id}", h.title, h.subtitle, MusicSource.Hymn(h.id))

/** Where a hymn's rendered sound is kept, so it is made once and played from then on. */
internal object HymnFiles {
    fun ensure(ctx: Context, hymn: com.holysteps.app.audio.Hymn): File {
        val dir = File(ctx.cacheDir, "hymns").apply { mkdirs() }
        val file = File(dir, "${hymn.id}-v${hymn.version}.wav")
        if (file.exists() && file.length() > 10_000) return file
        val tmp = File(dir, "${hymn.id}-v${hymn.version}.tmp")
        tmp.outputStream().buffered().use { writeWav(it, renderHymnSamples(hymn)) }
        if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
        return file
    }
}

/**
 * Plays a queue of hymns and the person's own audio files, one at a time, in the background (see
 * [MusicPlaybackService]). Starting music stops a Sanctuary session and the other way round, so two things never play
 * over each other. Nothing here is uploaded anywhere: hymns are made on the phone and files are read where they are.
 */
object MusicPlayer {
    data class State(
        val active: Boolean = false,
        val playing: Boolean = false,
        val loading: Boolean = false,
        val title: String = "",
        val subtitle: String = "",
        val index: Int = 0,
        val count: Int = 0,
        val positionMs: Int = 0,
        val durationMs: Int = 0,
        val repeat: Boolean = true,
        val shuffle: Boolean = false,
        val volume: Float = 0.8f,
        /** [System.currentTimeMillis] when the sleep timer stops the music, or 0 for none. */
        val sleepEndMs: Long = 0L,
        val currentId: String = "",
        /** The last track that couldn't be played, for a short note on the screen. */
        val error: String = ""
    )

    private const val TAG = "MusicPlayer"
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mp: MediaPlayer? = null
    private var queue: List<MusicItem> = emptyList()
    private var order: List<Int> = emptyList()
    private var pos = 0
    private var loadJob: Job? = null
    private var tickJob: Job? = null
    private var sleepJob: Job? = null
    private var wantPlaying = true
    private var failures = 0
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var ducked = false

    // ── Public API ────────────────────────────────────────────────────────────

    fun play(context: Context, items: List<MusicItem>, startIndex: Int = 0, shuffle: Boolean = false) {
        if (items.isEmpty()) return
        app = context.applicationContext
        // hymn, sung, worship, lib (HolySteps songs saved on the phone) or file (the person's own music)
        com.holysteps.app.data.FeatureUse.use("listen_music_" + (items.getOrNull(startIndex) ?: items[0]).id.substringBefore(':'))
        SanctuaryEngine.stop()
        com.holysteps.app.ui.screens.SpatialSanctuaryEngine.stop()
        releasePlayer()
        queue = items
        val start = startIndex.coerceIn(items.indices)
        order = buildOrder(items.size, start, shuffle)
        pos = 0
        failures = 0
        wantPlaying = true
        _state.update { it.copy(active = true, playing = true, loading = true, count = items.size, shuffle = shuffle, error = "") }
        requestFocus()
        MusicPlaybackService.start(context.applicationContext)
        loadCurrent()
    }

    fun toggle() {
        val p = mp
        if (!_state.value.active) return
        if (p == null || _state.value.loading) { wantPlaying = !wantPlaying; _state.update { it.copy(playing = wantPlaying) }; return }
        if (runCatching { p.isPlaying }.getOrDefault(false)) pause() else resume()
    }

    fun pause() {
        wantPlaying = false
        resumeOnFocusGain = false
        runCatching { mp?.takeIf { it.isPlaying }?.pause() }
        _state.update { it.copy(playing = false) }
    }

    fun resume() {
        if (!_state.value.active) return
        wantPlaying = true
        requestFocus()
        val p = mp
        if (p == null || _state.value.loading) { _state.update { it.copy(playing = true) }; return }
        runCatching { p.start() }
        _state.update { it.copy(playing = true) }
        startTicker()
    }

    fun next() {
        if (!_state.value.active || queue.isEmpty()) return
        advance(userAction = true)
    }

    fun previous() {
        if (!_state.value.active || queue.isEmpty()) return
        val p = mp
        if (p != null && !_state.value.loading && runCatching { p.currentPosition }.getOrDefault(0) > 3000) { seekTo(0); return }
        pos = if (pos > 0) pos - 1 else if (_state.value.repeat) order.size - 1 else 0
        loadCurrent()
    }

    fun seekTo(ms: Int) {
        val p = mp ?: return
        if (_state.value.loading) return
        runCatching { p.seekTo(ms.coerceIn(0, _state.value.durationMs.coerceAtLeast(0))) }
        _state.update { it.copy(positionMs = ms) }
    }

    fun setVolume(v: Float) {
        val vol = v.coerceIn(0f, 1f)
        _state.update { it.copy(volume = vol) }
        applyVolume()
    }

    fun setRepeat(on: Boolean) {
        _state.update { it.copy(repeat = on) }
        applyLooping()
    }

    fun setShuffle(on: Boolean) {
        if (queue.isEmpty()) { _state.update { it.copy(shuffle = on) }; return }
        val currentIdx = order.getOrNull(pos) ?: 0
        order = buildOrder(queue.size, currentIdx, on)
        pos = 0
        _state.update { it.copy(shuffle = on) }
    }

    /** Stops the music after [minutes] with a gentle fade, or cancels the timer when [minutes] is 0. */
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel()
        if (minutes <= 0 || !_state.value.active) { _state.update { it.copy(sleepEndMs = 0L) }; return }
        val end = System.currentTimeMillis() + minutes * 60_000L
        _state.update { it.copy(sleepEndMs = end) }
        sleepJob = scope.launch {
            delay(minutes * 60_000L - 8_000L)
            val startVol = _state.value.volume
            for (step in 1..16) { delay(500); mp?.let { p -> val v = startVol * (1f - step / 16f); runCatching { p.setVolume(v, v) } } }
            stop()
        }
    }

    fun stop() {
        sleepJob?.cancel(); sleepJob = null
        loadJob?.cancel(); tickJob?.cancel()
        releasePlayer()
        abandonFocus()
        queue = emptyList(); order = emptyList(); pos = 0
        _state.update { it.copy(active = false, playing = false, loading = false, positionMs = 0, durationMs = 0, title = "", subtitle = "", currentId = "", sleepEndMs = 0L, count = 0, index = 0) }
    }

    // ── Loading and moving on ─────────────────────────────────────────────────

    private fun buildOrder(n: Int, first: Int, shuffle: Boolean): List<Int> =
        if (!shuffle) (first until n) + (0 until first)
        else listOf(first) + (0 until n).filter { it != first }.shuffled()

    private fun loadCurrent() {
        val ctx = app ?: return
        val item = queue.getOrNull(order.getOrNull(pos) ?: -1) ?: return
        loadJob?.cancel()
        tickJob?.cancel()
        releasePlayer()
        _state.update {
            it.copy(loading = true, title = item.title, subtitle = item.subtitle, index = pos, currentId = item.id, positionMs = 0, durationMs = 0, playing = wantPlaying)
        }
        loadJob = scope.launch {
            val player = MediaPlayer()
            try {
                player.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                player.setWakeMode(ctx, PowerManager.PARTIAL_WAKE_LOCK)
                withContext(Dispatchers.IO) {
                    when (val src = item.source) {
                        is MusicSource.Hymn -> {
                            val h = hymnById(src.hymnId) ?: throw IllegalStateException("Unknown hymn")
                            player.setDataSource(HymnFiles.ensure(ctx, h).absolutePath)
                        }
                        is MusicSource.DeviceFile -> player.setDataSource(ctx, Uri.parse(src.uri))
                        is MusicSource.Asset -> ctx.assets.openFd(src.path).use { afd -> player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length) }
                    }
                }
                player.setOnPreparedListener { p ->
                    if (mp !== p) return@setOnPreparedListener
                    failures = 0
                    _state.update { it.copy(loading = false, durationMs = runCatching { p.duration }.getOrDefault(0).coerceAtLeast(0)) }
                    applyVolume(); applyLooping()
                    if (wantPlaying) { runCatching { p.start() }; startTicker() }
                }
                player.setOnCompletionListener { p -> if (mp === p) onCompleted() }
                player.setOnErrorListener { p, what, extra ->
                    Log.w(TAG, "playback error $what/$extra for ${item.title}")
                    if (item.source !is MusicSource.DeviceFile) com.holysteps.app.data.FeatureUse.problem("audio_failed", "${item.id}: $what/$extra")
                    if (mp === p) onTrackFailed(item)
                    true
                }
                mp = player
                player.prepareAsync()
            } catch (e: kotlinx.coroutines.CancellationException) {
                runCatching { player.release() }
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "could not load ${item.title}", e)
                runCatching { player.release() }
                if (mp === player) mp = null
                onTrackFailed(item)
            }
        }
    }

    private fun onTrackFailed(item: MusicItem) {
        failures++
        _state.update { it.copy(error = "Couldn't play ${item.title}.") }
        if (failures >= queue.size) { stop(); _state.update { it.copy(error = "Couldn't play ${item.title}.") }; return }
        advance(userAction = false)
    }

    private fun onCompleted() {
        if (queue.size == 1 && _state.value.repeat) { seekTo(0); runCatching { mp?.start() }; return }
        advance(userAction = false)
    }

    private fun advance(userAction: Boolean) {
        if (pos + 1 < order.size) pos++
        else if (_state.value.repeat || userAction) {
            pos = 0
            if (_state.value.shuffle) order = buildOrder(queue.size, order.getOrNull(pos) ?: 0, true)
        } else { stop(); return }
        loadCurrent()
    }

    private fun releasePlayer() {
        val p = mp
        mp = null
        if (p != null) runCatching { p.setOnPreparedListener(null); p.setOnCompletionListener(null); p.setOnErrorListener(null); p.release() }
    }

    private fun applyLooping() {
        val p = mp ?: return
        runCatching { p.isLooping = queue.size == 1 && _state.value.repeat }
    }

    private fun applyVolume() {
        val v = _state.value.volume * (if (ducked) 0.3f else 1f)
        runCatching { mp?.setVolume(v, v) }
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (true) {
                val p = mp
                if (p != null && !_state.value.loading && runCatching { p.isPlaying }.getOrDefault(false)) {
                    val position = runCatching { p.currentPosition }.getOrDefault(0)
                    _state.update { it.copy(positionMs = position) }
                }
                delay(500)
            }
        }
    }

    // ── Audio focus ───────────────────────────────────────────────────────────

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> { pause() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                val was = _state.value.playing
                runCatching { mp?.takeIf { it.isPlaying }?.pause() }
                _state.update { it.copy(playing = false) }
                resumeOnFocusGain = was
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> { ducked = true; applyVolume() }
            AudioManager.AUDIOFOCUS_GAIN -> {
                ducked = false; applyVolume()
                if (resumeOnFocusGain && _state.value.active) { resumeOnFocusGain = false; resume() }
            }
        }
    }

    private fun requestFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                .setOnAudioFocusChangeListener(focusListener).build().also { focusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION") am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) focusRequest?.let { am.abandonAudioFocusRequest(it) }
        else @Suppress("DEPRECATION") am.abandonAudioFocus(focusListener)
        focusRequest = null
        ducked = false
    }
}
