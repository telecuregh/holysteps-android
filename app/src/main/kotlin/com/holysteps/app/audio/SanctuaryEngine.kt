package com.holysteps.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.tts.TextToSpeech
import android.widget.Toast
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import com.holysteps.app.data.BreathPattern
import com.holysteps.app.data.BreathPhase
import com.holysteps.app.data.SanctuaryJourney
import com.holysteps.app.data.VoiceReplacements
import com.holysteps.app.data.ScriptSegment
import com.holysteps.app.data.Soundscape
import com.holysteps.app.data.NARRATION_WORDS_PER_MINUTE
import com.holysteps.app.data.NarrationItem
import com.holysteps.app.data.VOICE_PREVIEW_LINE
import com.holysteps.app.data.narrationItems
import com.holysteps.app.data.spokenText
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * The Audio Sanctuary player: narrates a journey with a Kokoro neural voice
 * (downloaded once as a voice pack, see [VoicePacks]) or, when that isn't
 * available, the phone's own text-to-speech voice; runs breath pacing; and mixes
 * live ambience underneath
 * (see [AmbientSynth]). Lives for the whole process so playback continues with
 * the screen off while [SanctuaryPlaybackService] keeps the app in the
 * foreground; the UI simply observes [state].
 */
object SanctuaryEngine {
    /** Fires when a recording needs a plan, so the app opens the plans screen (a free listener is told it's paid). */
    val planNeeded = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    data class VoiceOption(val name: String, val label: String, val network: Boolean)

    data class PlaybackState(
        /** A journey is loaded (the foreground service runs while this is true). */
        val active: Boolean = false,
        val playing: Boolean = false,
        /** Narration reached the end (the journey counts as completed). */
        val finished: Boolean = false,
        /** Narration done; ambience keeps playing until [afterglowEndMs]. */
        val ambientOnly: Boolean = false,
        val journeyId: String = "",
        val title: String = "",
        val itemIndex: Int = 0,
        val itemCount: Int = 0,
        val caption: String = "",
        val breathPhase: BreathPhase? = null,
        val breathPhaseSeconds: Int = 0,
        /** [SystemClock.elapsedRealtime] when the current breath phase began. */
        val breathPhaseStartMs: Long = 0L,
        val breathCycle: Int = 0,
        val breathCycles: Int = 0,
        val elapsedSec: Int = 0,
        val totalSec: Int = 0,
        val afterglowEndMs: Long = 0L,
        val soundscape: Soundscape = Soundscape.NONE,
        val volume: Float = 0.08f,
        val ttsAvailable: Boolean = true,
        /** Downloading the narrator's recordings before the first play of a journey. */
        val preparing: Boolean = false,
        val prepareProgress: Float = 0f,
        /** Who is speaking: a narrator's name, or "Phone voice". */
        val narrator: String = "",
        /** True when no recording could be had (offline, or not on the server yet); playback waits for the listener. */
        val narratorFallback: Boolean = false,
        /** Sleep timer: [SystemClock.elapsedRealtime] when everything fades out and stops (0 = off). */
        val sleepTimerEndMs: Long = 0L,
        val sleepTimerMinutes: Int = 0
    )

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val _voices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val voices: StateFlow<List<VoiceOption>> = _voices.asStateFlow()

    /** Called once when a journey's narration completes (wired by AppViewModel). */
    @Volatile var onJourneyCompleted: ((String) -> Unit)? = null
    /** Called when a session ends for any reason: (journeyId, line reached, lines in all, finished). */
    @Volatile var onStopped: ((String, Int, Int, Boolean) -> Unit)? = null

    private var app: Context? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val synth = AmbientSynth()

    private var tts: TextToSpeech? = null
    private var ttsInit: CompletableDeferred<Boolean>? = null
    private val pending = ConcurrentHashMap<String, CancellableContinuation<Unit>>()

    private var items: List<NarrationItem> = emptyList()
    private var itemStarts: IntArray = IntArray(0)   // estimated start second of each item
    private var itemStartedAt = 0L
    private var voiceName = ""           // device TTS voice name ("" = best available)
    private var narratorPack: VoicePacks.Pack? = null
    private var sentenceGapMs = 120L
    private var sermon = false
    private var journeyNarrator: String? = null   // the journey's own recorded reader, the last resort before stopping
    private var ttsGapMs = 350L
    private var cuePack: VoicePacks.Pack? = null
    private var narratorId: String? = null    // the Kokoro narrator loaded (or loading) for this session
    /** Set while a recorded journey (a console-added sermon or kids' story) is playing; null for narrated journeys. */
    private var recorded: android.media.MediaPlayer? = null
    private var recordedCaptions: List<String> = emptyList()
    private var recordedCaptionStarts: FloatArray = FloatArray(0)
    private var prepareJob: Job? = null
    private var prepareToken: Any? = null
    private var previewJob: Job? = null
    private var resumeAfterPreview = false
    private var afterglowMinutes = 0

    private var playJob: Job? = null
    private var tickJob: Job? = null
    private var afterglowJob: Job? = null
    private var sleepJob: Job? = null
    /** Narration loudness while the sleep timer fades it out (1 = full). */
    @Volatile private var voiceGain = 1f
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false

    // ── Public API ────────────────────────────────────────────────────────────

    /** Warm up text-to-speech early (e.g. when the Sanctuary opens) so voices are listed. */
    fun prepare(context: Context) {
        if (app == null) app = context.applicationContext
    }

    /**
     * Starts [journey]. [voice] is a Kokoro narrator id (see [VoicePacks.NARRATORS]),
     * [VoicePacks.DEVICE_VOICE], or "device:<name>" for a specific phone voice.
     */
    fun play(
        context: Context,
        original: SanctuaryJourney,
        voice: String,
        soundscape: Soundscape,
        volume: Float,
        afterglowMinutes: Int,
        /** Start part-way through (picking up a story someone fell asleep to). */
        startAt: Int = 0
    ) {
        if (app == null) app = context.applicationContext
        // A recording uploaded in the console in place of this one plays instead of the narrated lines.
        VoiceReplacements.ensureLoaded(context)
        val journey = VoiceReplacements.resolve(original)
        com.holysteps.app.data.ListenPlanner.heard(context, original.id)
        com.holysteps.app.data.FeatureUse.use("listen_" + when {
            original.id.startsWith("sermon_") -> "sermon"
            com.holysteps.app.data.Declarations.isDeclaration(original.id) -> "declaration"
            else -> original.moment.name.lowercase()
        })
        // A recorded sermon or kids' story (added in the console): play the file, not a narrated script. Same
        // soundscape, sleep timer and screen-off playback as any other journey.
        if (journey.recordedUrl != null) {
            playRecorded(context, journey, soundscape, volume, afterglowMinutes, startAt)
            return
        }
        MusicPlayer.stop()
        teardown()
        narratorPack = null
        // A sermon is preached: sentences follow each other like speech, not with a meditation's long breath.
        sermon = journey.id.startsWith("sermon_")
        journeyNarrator = journey.narrator
        sentenceGapMs = if (journey.id.startsWith("sermon_")) SERMON_GAP_MS else NARRATOR_GAP_MS
        ttsGapMs = if (journey.id.startsWith("sermon_")) SERMON_TTS_GAP_MS else TTS_GAP_MS
        cuePack = null
        // Sermons are preached a paragraph at a time, and Grace recorded the Mental Health sessions, talks and stories
        // a paragraph at a time too (the way the iPhone plays them), so those keys are whole paragraphs. Splitting them
        // into sentences found no recording for most lines, which left the session silent and over in about a minute.
        items = narrationItems(
            journey.segments,
            wholeParagraphs = journey.id.startsWith("sermon_") || com.holysteps.app.data.MindLibrary.byId(journey.id) != null
        )
        itemStarts = IntArray(items.size).also { arr ->
            var acc = 0
            items.forEachIndexed { i, item -> arr[i] = acc; acc += estimate(item) }
        }
        this.afterglowMinutes = afterglowMinutes
        // Grace reads everything: a saved phone voice (or anything unknown) becomes Grace.
        val narrator = VoicePacks.voiceById(voice) ?: VoicePacks.voiceById("af_heart")!!
        voiceName = ""
        val total = items.sumOf { estimate(it) }
        val needsDownload = narrator != null &&
            !VoicePacks.isDownloaded(context, narrator.id, VoicePacks.journeyPackId(journey.id))
        _state.value = PlaybackState(
            active = true, playing = true, journeyId = journey.id, title = journey.title,
            itemIndex = startAt.coerceIn(0, (items.size - 1).coerceAtLeast(0)),
            itemCount = items.size, totalSec = total, soundscape = soundscape, volume = volume,
            preparing = needsDownload, narrator = narrator.name
        )
        requestFocus()
        synth.start(soundscape, volume)
        synth.chime(AmbientSynth.Chime.BELL)
        SanctuaryPlaybackService.start(context.applicationContext)
        narratorId = narrator?.id
        if (narrator == null) {
            runFrom(startAt.coerceIn(0, (items.size - 1).coerceAtLeast(0)), leadInMs = 1500)
            return
        }
        loadNarrator(narrator, journey.id, startWhenReady = true)
    }

    /** Plays a recorded journey's audio file with a MediaPlayer, over the chosen soundscape. */
    private fun playRecorded(
        context: Context, journey: SanctuaryJourney, soundscape: Soundscape,
        volume: Float, afterglowMinutes: Int, startAt: Int
    ) {
        MusicPlayer.stop()
        teardown()
        narratorPack = null; narratorId = null; cuePack = null
        this.afterglowMinutes = afterglowMinutes
        _state.value = PlaybackState(
            active = true, playing = true, journeyId = journey.id, title = journey.title,
            itemIndex = 0, itemCount = 1, totalSec = journey.estimatedSeconds.coerceAtLeast(1),
            // The recorded sermons were all read by Joel; show his name while his recording plays.
            soundscape = soundscape, volume = volume, preparing = true, narrator = "Joel"
        )
        requestFocus()
        synth.start(soundscape, volume)
        synth.chime(AmbientSynth.Chime.BELL)
        SanctuaryPlaybackService.start(context.applicationContext)
        // Captions follow the recording: each paragraph of the script shows for its share of the audio, by length.
        recordedCaptions = captionLines(journey.script)
        recordedCaptionStarts = run {
            val total = recordedCaptions.sumOf { it.length }.coerceAtLeast(1).toFloat()
            var acc = 0
            FloatArray(recordedCaptions.size) { i -> (acc / total).also { acc += recordedCaptions[i].length } }
        }
        val mp = android.media.MediaPlayer()
        recorded = mp
        runCatching {
            mp.setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                    // Screen recorders and other apps can't capture the recording's sound (Android 10 and later).
                    .apply { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) setAllowedCapturePolicy(android.media.AudioAttributes.ALLOW_CAPTURE_BY_NONE) }
                    .build()
            )
            mp.setOnPreparedListener { p ->
                if (recorded !== p) { runCatching { p.release() }; return@setOnPreparedListener }
                _state.update { it.copy(preparing = false, totalSec = (p.duration / 1000).coerceAtLeast(1)) }
                if (startAt > 0) runCatching { p.seekTo(startAt * 1000) }
                if (_state.value.playing) runCatching { p.start() }
                startTicker()
            }
            mp.setOnCompletionListener { p -> if (recorded === p) recordedFinished() }
            mp.setOnErrorListener { p, what, extra ->
                if (recorded === p) {
                    com.holysteps.app.data.FeatureUse.problem("audio_failed", "${journey.id}: $what/$extra")
                    _state.update { it.copy(preparing = false) }; stop()
                }
                true
            }
            // A sermon recorded more than once plays its takes in turn, one per listen (a resumed listen keeps its take).
            val takes = journey.recordedTakes.ifEmpty { listOfNotNull(journey.recordedUrl) }
            val turn = context.applicationContext.getSharedPreferences("sermon_takes", Context.MODE_PRIVATE)
            val n = turn.getInt(journey.id, 0)
            val pick = if (takes.size < 2) 0 else if (startAt > 0) (n - 1).mod(takes.size) else n % takes.size
            if (takes.size > 1 && startAt <= 0) turn.edit().putInt(journey.id, n + 1).apply()
            val ordered = takes.drop(pick) + takes.take(pick)
            val sermonFile = com.holysteps.app.data.SermonAudio.fileOf(ordered.firstOrNull())
            if (sermonFile == null) {
                mp.setDataSource(ordered.first())
                mp.prepareAsync()
            } else {
                // HolySteps' own recordings: saved encrypted on the phone the first time, then played from there.
                val app = context.applicationContext
                scope.launch {
                    var last: com.holysteps.app.data.SermonAudio.Result? = null
                    for ((i, url) in ordered.withIndex()) {
                        val f = com.holysteps.app.data.SermonAudio.fileOf(url) ?: continue
                        // Offline, fall back to another take only if it is already saved on the phone.
                        if (i > 0 && !com.holysteps.app.data.SermonAudio.isSaved(app, f)) continue
                        last = com.holysteps.app.data.SermonAudio.prepare(app, f)
                        if (last is com.holysteps.app.data.SermonAudio.Result.Ready) break
                        if ((last as com.holysteps.app.data.SermonAudio.Result.Failed).problem != com.holysteps.app.data.SermonAudio.Problem.OFFLINE) break
                    }
                    when (val r = last) {
                        is com.holysteps.app.data.SermonAudio.Result.Ready -> if (recorded === mp) {
                            runCatching { mp.setDataSource(r.source); mp.prepareAsync() }
                                .onFailure { _state.update { it.copy(preparing = false) }; stop() }
                        }
                        is com.holysteps.app.data.SermonAudio.Result.Failed -> if (recorded === mp) {
                            val msg = when (r.problem) {
                                com.holysteps.app.data.SermonAudio.Problem.OFFLINE -> "Connect to the internet once to download this sermon. After that it plays offline."
                                com.holysteps.app.data.SermonAudio.Problem.SIGN_IN -> "Your HolySteps account is still connecting. Try this sermon again in a moment."
                                com.holysteps.app.data.SermonAudio.Problem.NOT_ALLOWED -> "Joel's recorded sermons are part of the Faith plan. This week's sermon is free."
                                com.holysteps.app.data.SermonAudio.Problem.FAILED -> "The sermon didn't download. Please try again."
                                com.holysteps.app.data.SermonAudio.Problem.NOT_FOUND -> "This one isn't ready to play yet. Please try again later."
                            }
                            Toast.makeText(app, com.holysteps.app.i18n.tr(msg), Toast.LENGTH_LONG).show()
                            if (r.problem == com.holysteps.app.data.SermonAudio.Problem.NOT_FOUND || r.problem == com.holysteps.app.data.SermonAudio.Problem.FAILED)
                                com.holysteps.app.data.FeatureUse.problem("sermon_audio", "${journey.id}: ${r.problem.name.lowercase()}")
                            if (r.problem == com.holysteps.app.data.SermonAudio.Problem.NOT_ALLOWED) planNeeded.tryEmit(Unit)
                            _state.update { it.copy(preparing = false) }
                            stop()
                        }
                        null -> if (recorded === mp) { _state.update { it.copy(preparing = false) }; stop() }
                    }
                }
            }
        }.onFailure {
            _state.update { it.copy(preparing = false) }
            stop()
        }
    }

    /** A recorded journey reached its end: ring the closing bell and let the ambience fade like a narrated one. */
    private fun recordedFinished() {
        val s = _state.value
        synth.chime(AmbientSynth.Chime.BELL)
        _state.update { it.copy(finished = true, caption = "", elapsedSec = it.totalSec, itemIndex = 1) }
        tickJob?.cancel()
        onJourneyCompleted?.invoke(s.journeyId)
        if (afterglowMinutes > 0 && s.soundscape != Soundscape.NONE) {
            _state.update { it.copy(ambientOnly = true) }
            scheduleAfterglowEnd(afterglowMinutes)
        } else {
            afterglowJob?.cancel()
            afterglowJob = scope.launch {
                delay(3_000)
                synth.fadeOutAndStop(2_500)
                delay(2_700)
                stop()
            }
        }
    }

    /**
     * Fetches [narrator]'s recordings of [journeyId] plus the breathing cues. With
     * [startWhenReady] the narration begins once they're in hand; otherwise the session
     * carries on and the new voice takes over from the next line.
     */
    private fun loadNarrator(narrator: VoicePacks.Voice, journeyId: String, startWhenReady: Boolean, switching: Boolean = false) {
        prepareJob?.cancel()
        val token = Any()
        prepareToken = token
        prepareJob = scope.launch {
            val ctx = app ?: return@launch
            val packId = VoicePacks.journeyPackId(journeyId)
            // The chosen narrator first, then Grace (she has every recording), then another of our own recorded voices. The phone's voice is never
            // used unless the listener picks it: with no recording we stop and say so.
            var speaker = narrator
            var pack = VoicePacks.ensure(ctx, narrator.id, packId) { p ->
                if (prepareToken === token) _state.update { it.copy(prepareProgress = p) }
            }
            for (alt in listOfNotNull(VoicePacks.PREACHER, "af_heart", "am_michael", journeyNarrator).distinct().filter { it != narrator.id }) {
                if (pack != null || prepareToken !== token) break
                if (alt == VoicePacks.PREACHER && !sermon) continue
                val v = VoicePacks.voiceById(alt) ?: continue
                pack = VoicePacks.ensure(ctx, v.id, packId) { }
                if (pack != null) { speaker = v; narratorId = v.id }
            }
            val cues = if (pack == null) null else if (packId == "breath") pack else VoicePacks.ensure(ctx, speaker.id, "breath")
            if (prepareToken !== token) return@launch
            narratorPack = pack
            cuePack = cues
            retime()
            if (pack == null) {
                playJob?.cancel(); tickJob?.cancel()
                synth.setVolume(0f)
                _state.update { it.copy(preparing = false, prepareProgress = 1f, playing = false, narrator = narrator.name, narratorFallback = true) }
                return@launch
            }
            _state.update {
                it.copy(preparing = false, prepareProgress = 1f, narrator = speaker.name, narratorFallback = false)
            }
            if (startWhenReady && _state.value.playing) runFrom(_state.value.itemIndex, leadInMs = if (switching) 250 else 800)
        }
    }

    fun pause() {
        val s = _state.value
        if (!s.active || !s.playing) return
        recorded?.let { mp ->
            runCatching { mp.pause() }
            tickJob?.cancel(); afterglowJob?.cancel()
            synth.setVolume(0f)
            _state.update { it.copy(playing = false) }
            return
        }
        playJob?.cancel(); tickJob?.cancel(); afterglowJob?.cancel()
        tts?.stop()
        synth.setVolume(0f)
        _state.update { it.copy(playing = false) }
    }

    /** Tries the recording again after it couldn't be had (no phone voice in between). */
    fun retryRecording() {
        val s = _state.value
        val v = narratorId?.let { VoicePacks.voiceById(it) } ?: return
        if (!s.active) return
        requestFocus()
        if (!synth.isRunning) synth.start(s.soundscape, s.volume) else synth.setVolume(s.volume)
        _state.update { it.copy(playing = true, preparing = true, prepareProgress = 0f, narratorFallback = false) }
        loadNarrator(v, s.journeyId, startWhenReady = true)
    }

    fun resume() {
        val s = _state.value
        if (!s.active || s.playing) return
        recorded?.let { mp ->
            requestFocus()
            if (!synth.isRunning) synth.start(s.soundscape, s.volume) else synth.setVolume(s.volume)
            _state.update { it.copy(playing = true) }
            if (!s.preparing && !s.finished) { runCatching { mp.start() }; startTicker() }
            return
        }
        if (narratorId != null && narratorPack == null && !s.preparing && !s.ambientOnly) { retryRecording(); return }
        requestFocus()
        if (!synth.isRunning) synth.start(s.soundscape, s.volume) else synth.setVolume(s.volume)
        _state.update { it.copy(playing = true) }
        if (s.ambientOnly) {
            scheduleAfterglowEnd(((s.afterglowEndMs - SystemClock.elapsedRealtime()) / 60_000L).toInt().coerceAtLeast(1))
        } else if (!s.preparing) {
            runFrom(s.itemIndex, leadInMs = 300)
        }
    }

    fun toggle() { if (_state.value.playing) pause() else resume() }

    /** Jump forward ~[seconds] of narration (to the start of the item that covers it). */
    fun skipForward(seconds: Int = 30) = seekBy(seconds)

    fun skipBack(seconds: Int = 15) = seekBy(-seconds)

    fun setVolume(volume: Float) {
        _state.update { it.copy(volume = volume) }
        if (_state.value.playing) synth.setVolume(volume)
    }

    fun setSoundscape(soundscape: Soundscape) {
        _state.update { it.copy(soundscape = soundscape) }
        if (synth.isRunning) synth.setSoundscape(soundscape)
        else if (_state.value.playing) synth.start(soundscape, _state.value.volume)
    }

    /**
     * Switches narrator from the next line on (downloading the recordings if needed).
     * While a narrator is still downloading, choosing another — or the phone voice —
     * starts the session with that voice instead.
     */
    fun setVoice(name: String) {
        val s = _state.value
        val narrator = VoicePacks.NARRATORS.firstOrNull { it.id == name } ?: VoicePacks.voiceById("af_heart")!!
        if (!s.active || s.finished) return
        if (narrator.id == narratorId && (narratorPack != null || s.preparing) && !s.narratorFallback) return
        narratorId = narrator.id
        if (s.preparing) _state.update { it.copy(narrator = narrator.name, prepareProgress = 0f) }
        // Playing already: the new voice takes over the moment it's ready, restarting the current line in that voice.
        loadNarrator(narrator, s.journeyId, startWhenReady = s.preparing || s.playing, switching = !s.preparing && s.playing)
    }

    private fun useDeviceVoice(deviceVoiceName: String) {
        val s = _state.value
        val startNow = s.active && s.preparing && s.playing
        prepareJob?.cancel(); prepareJob = null; prepareToken = null
        narratorId = null
        voiceName = deviceVoiceName
        narratorPack = null; cuePack = null
        retime()
        _state.update { it.copy(narrator = "Phone voice", narratorFallback = false, preparing = false) }
        if (startNow) runFrom(s.itemIndex, leadInMs = 300)
        else Unit
    }

    /**
     * Lets the listener hear a narrator (or a phone voice) before choosing. A session
     * that is speaking pauses for the sample and picks up again afterwards.
     */
    fun previewVoice(context: Context, name: String) {
        if (app == null) app = context.applicationContext
        val s = _state.value
        if (s.active && s.playing && !s.preparing && !s.finished && !s.ambientOnly) {
            pause()
            resumeAfterPreview = true
        }
        val previous = previewJob
        lateinit var job: Job
        job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val ctx = app ?: return@launch
                val narrator = VoicePacks.NARRATORS.firstOrNull { it.id == name } ?: VoicePacks.voiceById("af_heart")!!
                val pack = VoicePacks.ensure(ctx, narrator.id, "breath")
                if (!VoicePacks.play(pack, VOICE_PREVIEW_LINE)) {
                    Toast.makeText(ctx, com.holysteps.app.i18n.tr("Couldn't load ${narrator.name}'s voice — check your connection and try again."), Toast.LENGTH_SHORT).show()
                }
            } finally {
                if (previewJob === job) {
                    previewJob = null
                    applyVoice() // the session's own phone voice again
                    if (resumeAfterPreview) {
                        resumeAfterPreview = false
                        if (_state.value.active && !_state.value.playing) resume()
                    }
                }
            }
        }
        previewJob = job
        previous?.cancel()
        job.start()
    }

    /**
     * Sleep timer: after [minutes] everything (voice and ambience) fades out over the last minute and stops, wherever
     * the story is. 0 turns it off. It runs on while paused, the way a bedside timer does.
     */
    fun setSleepTimer(minutes: Int) {
        sleepJob?.cancel(); sleepJob = null
        voiceGain = 1f
        if (minutes <= 0 || !_state.value.active) {
            _state.update { it.copy(sleepTimerEndMs = 0L, sleepTimerMinutes = 0) }
            return
        }
        val total = minutes * 60_000L
        _state.update { it.copy(sleepTimerEndMs = SystemClock.elapsedRealtime() + total, sleepTimerMinutes = minutes) }
        sleepJob = scope.launch {
            val fade = 60_000L.coerceAtMost(total)
            delay(total - fade)
            synth.fadeOutAndStop(fade)
            val steps = 20
            repeat(steps) { k ->
                voiceGain = 1f - (k + 1).toFloat() / steps
                recorded?.let { runCatching { it.setVolume(voiceGain, voiceGain) } }
                delay(fade / steps)
            }
            stop()
        }
    }

    fun stop() {
        val s = _state.value
        if (s.active && s.journeyId.isNotBlank()) runCatching { onStopped?.invoke(s.journeyId, s.itemIndex, s.itemCount, s.finished) }
        teardown()
        _state.update { it.copy(active = false, playing = false, ambientOnly = false, breathPhase = null, finished = false) }
    }

    // ── Sequencer ─────────────────────────────────────────────────────────────

    private fun runFrom(index: Int, leadInMs: Long = 0L) {
        playJob?.cancel()
        playJob = scope.launch {
            _state.update { it.copy(ttsAvailable = true) }   // Grace's recordings; the phone's voice is never needed
            if (leadInMs > 0) delay(leadInMs)
            var i = index
            while (i < items.size && isActive) {
                itemStartedAt = SystemClock.elapsedRealtime()
                _state.update { it.copy(itemIndex = i) }
                when (val item = items[i]) {
                    is NarrationItem.Say -> {
                        _state.update { it.copy(caption = item.text, breathPhase = null) }
                        speakAndWait(item.text)
                    }
                    is NarrationItem.Silence -> {
                        _state.update { it.copy(breathPhase = null) }
                        delay(item.seconds * 1000L)
                    }
                    is NarrationItem.Breathe -> runBreath(item)
                }
                i++
            }
            if (isActive) narrationFinished()
        }
        startTicker()
    }

    private suspend fun runBreath(b: NarrationItem.Breathe) {
        try { runBreathCycles(b) } finally { app?.let { BreathHaptics.stop(it) } }   // stops when the round ends, pauses or is cancelled
    }

    private suspend fun runBreathCycles(b: NarrationItem.Breathe) {
        val p = b.pattern
        val phases = listOf(
            BreathPhase.INHALE to p.inhale, BreathPhase.HOLD to p.hold,
            BreathPhase.EXHALE to p.exhale, BreathPhase.HOLD_AFTER to p.holdAfter
        ).filter { it.second > 0 }
        for (cycle in 1..b.cycles) {
            for ((phase, secs) in phases) {
                _state.update {
                    it.copy(
                        breathPhase = phase, breathPhaseSeconds = secs, breathPhaseStartMs = SystemClock.elapsedRealtime(),
                        breathCycle = cycle, breathCycles = b.cycles, caption = phase.cue
                    )
                }
                synth.chime(if (phase == BreathPhase.INHALE) AmbientSynth.Chime.SOFT else AmbientSynth.Chime.LOW)
                app?.let { BreathHaptics.start(it, phase, secs) }   // felt, not just heard, so it works with eyes closed
                coroutineScope {
                    // Spoken cues for the first two rounds; after that the chimes carry it.
                    if (cycle <= 2) launch {
                        // Grace's recording of the cue (Spanish: her Spanish line first). No recording: the chime carries it.
                        if (!(com.holysteps.app.i18n.I18n.spanish && VoicePacks.play(cuePack, com.holysteps.app.i18n.tr(phase.cue)))) VoicePacks.play(cuePack, phase.cue)
                    }
                    delay(secs * 1000L)
                }
            }
        }
        _state.update { it.copy(breathPhase = null) }
    }

    private suspend fun speakAndWait(text: String) {
        // Grace's recording only; the phone's voice never reads. In Spanish her Spanish line first, then the English one.
        // The sermons are English only for now: they keep Onyx's recording in Spanish too.
        val es = com.holysteps.app.i18n.I18n.spanish && !sermon
        val packSpeed = if (sermon) SERMON_SPEED else NARRATOR_SPEED
        val voiced = (es && VoicePacks.play(narratorPack, com.holysteps.app.i18n.tr(text), voiceGain.coerceIn(0f, 1f), speed = packSpeed)) ||
            VoicePacks.play(narratorPack, text, voiceGain.coerceIn(0f, 1f), speed = packSpeed)
        // A line with no recording keeps the captions moving at a calm reading pace instead of being read by the phone.
        if (!voiced) delay(estimateSpeechSeconds(text) * 1000L)
        delay(sentenceGapMs) // a quick breath between sentences (shorter and livelier in a sermon)
    }

    private suspend fun ttsSpeakAndWait(engine: TextToSpeech, spoken: String) {
        val id = "say${System.nanoTime()}"
        suspendCancellableCoroutine<Unit> { cont ->
            pending[id] = cont
            cont.invokeOnCancellation { pending.remove(id); engine.stop() }
            val result = TextToSpeech.ERROR   // the phone's own voice is never used
            if (result != TextToSpeech.SUCCESS) {
                pending.remove(id)
                if (cont.isActive) cont.resume(Unit)
            }
        }
    }

    private fun narrationFinished() {
        val s = _state.value
        synth.chime(AmbientSynth.Chime.BELL)
        _state.update { it.copy(finished = true, caption = "", breathPhase = null, elapsedSec = it.totalSec, itemIndex = items.size) }
        tickJob?.cancel()
        onJourneyCompleted?.invoke(s.journeyId)
        if (afterglowMinutes > 0 && s.soundscape != Soundscape.NONE) {
            _state.update { it.copy(ambientOnly = true) }
            scheduleAfterglowEnd(afterglowMinutes)
        } else {
            afterglowJob?.cancel()
            afterglowJob = scope.launch {
                delay(4_000)          // let the closing bell ring out
                synth.fadeOutAndStop(2_500)
                delay(2_700)
                stop()
            }
        }
    }

    private fun scheduleAfterglowEnd(minutes: Int) {
        val end = SystemClock.elapsedRealtime() + minutes * 60_000L
        _state.update { it.copy(afterglowEndMs = end) }
        afterglowJob?.cancel()
        afterglowJob = scope.launch {
            val fade = 60_000L.coerceAtMost(minutes * 60_000L)
            delay(minutes * 60_000L - fade)
            synth.fadeOutAndStop(fade)
            delay(fade + 300)
            stop()
        }
    }

    /** A recording's script cut into short caption lines: whole sentences, about two at a time, so a line never
     *  fills the screen. Each line then shows for its share of the audio, by length. */
    internal fun captionLines(script: String, maxChars: Int = 150): List<String> {
        val out = mutableListOf<String>()
        script.split(Regex("\\n\\s*\\n")).map { it.trim() }.filter { it.isNotEmpty() }.forEach { para ->
            val sentences = Regex("""[^.!?]+(?:[.!?]+["')\]]*|$)""").findAll(para).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
            var line = ""
            for (sn in sentences) {
                if (line.isNotEmpty() && line.length + 1 + sn.length > maxChars) { out += line; line = sn }
                else line = if (line.isEmpty()) sn else "$line $sn"
            }
            if (line.isNotEmpty()) out += line
        }
        return out
    }

    private fun startTicker() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive) {
                val s = _state.value
                val mp = recorded
                if (mp != null) {
                    if (s.playing && !s.finished) {
                        val elapsed = runCatching { mp.currentPosition / 1000 }.getOrDefault(s.elapsedSec).coerceIn(0, s.totalSec)
                        val frac = runCatching { mp.currentPosition.toFloat() / mp.duration.coerceAtLeast(1) }.getOrDefault(0f)
                        val line = recordedCaptionStarts.indexOfLast { it <= frac }.let { recordedCaptions.getOrNull(it) } ?: ""
                        if (elapsed != s.elapsedSec || line != s.caption) _state.update { it.copy(elapsedSec = elapsed, caption = line) }
                    }
                } else if (s.playing && !s.finished && s.itemIndex < itemStarts.size) {
                    val within = ((SystemClock.elapsedRealtime() - itemStartedAt) / 1000L).toInt()
                    val cap = estimate(items[s.itemIndex])
                    val elapsed = (itemStarts[s.itemIndex] + within.coerceAtMost(cap)).coerceAtMost(s.totalSec)
                    if (elapsed != s.elapsedSec) _state.update { it.copy(elapsedSec = elapsed) }
                }
                delay(500)
            }
        }
    }

    private fun seekBy(deltaSeconds: Int) {
        val s = _state.value
        if (!s.active || s.finished) return
        recorded?.let { mp ->
            val at = runCatching { mp.currentPosition / 1000 }.getOrDefault(s.elapsedSec)
            val target = (at + deltaSeconds).coerceIn(0, s.totalSec)
            runCatching { mp.seekTo(target * 1000) }
            _state.update { it.copy(elapsedSec = target) }
            return
        }
        if (items.isEmpty()) return
        val targetSec = (s.elapsedSec + deltaSeconds).coerceIn(0, s.totalSec)
        var idx = itemStarts.indexOfLast { it <= targetSec }.coerceAtLeast(0)
        if (deltaSeconds > 0 && idx <= s.itemIndex) idx = (s.itemIndex + 1).coerceAtMost(items.size - 1)
        tts?.stop()
        _state.update { it.copy(itemIndex = idx, elapsedSec = itemStarts[idx], breathPhase = null) }
        if (s.playing) runFrom(idx)
    }

    private fun teardown() {
        resumeAfterPreview = false
        playJob?.cancel(); tickJob?.cancel(); afterglowJob?.cancel(); prepareJob?.cancel(); previewJob?.cancel(); sleepJob?.cancel()
        playJob = null; tickJob = null; afterglowJob = null; prepareJob = null; previewJob = null; prepareToken = null; sleepJob = null
        recorded?.let { runCatching { it.stop() }; runCatching { it.release() } }
        recorded = null
        voiceGain = 1f
        tts?.stop()
        pending.clear()
        synth.stop()
        abandonFocus()
    }

    // ── Text-to-speech ────────────────────────────────────────────────────────

    /** The phone's own voice is never used: Grace's recordings read everything. */
    @Suppress("UNUSED_PARAMETER")
    private suspend fun ensureTts(): Boolean {
        if (true) return false
        val ctx = app ?: return false
        val existing = ttsInit
        if (existing != null) return withTimeoutOrNull(8_000) { existing.await() } ?: false
        val init = CompletableDeferred<Boolean>()
        ttsInit = init
        var engine: TextToSpeech? = null
        engine = TextToSpeech(ctx) { status ->
            val ok = status == TextToSpeech.SUCCESS
            if (ok) {
                engine?.let { e ->
                    e.language = com.holysteps.app.i18n.I18n.speechLocale()
                    e.setSpeechRate(0.9f)
                    e.setPitch(0.98f)
                    e.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    e.setOnUtteranceProgressListener(listener)
                    _voices.value = listVoices(e)
                }
            } else {
                engine?.shutdown()
                tts = null
                ttsInit = null // allow a retry on the next play
            }
            init.complete(ok)
        }
        tts = engine
        return withTimeoutOrNull(8_000) { init.await() } ?: false
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {}
        override fun onDone(utteranceId: String?) { finish(utteranceId) }
        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) { finish(utteranceId) }
        override fun onError(utteranceId: String?, errorCode: Int) { finish(utteranceId) }
        private fun finish(id: String?) {
            val cont = id?.let { pending.remove(it) } ?: return
            scope.launch { if (cont.isActive) cont.resume(Unit) }
        }
    }

    private fun applyVoice() {
        val engine = tts ?: return
        val all = engine.voices ?: return
        val chosen = all.firstOrNull { it.name == voiceName } ?: bestDefaultVoice(all)
        if (chosen != null && engine.voice?.name != chosen.name) runCatching { engine.voice = chosen }
    }

    internal fun looksMale(name: String): Boolean = maleVoice(name)

    private fun usable(v: Voice) =
        v.locale.language == "en" && !v.features.orEmpty().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)

    /** When the phone's voice has to step in, a man's voice if the phone has one, so it sounds like our narrators. */
    private fun bestDefaultVoice(all: Set<Voice>): Voice? {
        val offline = all.filter { usable(it) && !it.isNetworkConnectionRequired }
        val us = offline.filter { it.locale.country == "US" }
        return (us.filter { looksMale(it.name) } + offline.filter { looksMale(it.name) }).maxByOrNull { it.quality }
            ?: us.maxByOrNull { it.quality } ?: offline.maxByOrNull { it.quality }
    }

    private fun listVoices(engine: TextToSpeech): List<VoiceOption> {
        val all = engine.voices.orEmpty().filter { usable(it) }
        val sorted = all.sortedWith(
            compareBy<Voice>({ it.locale.country != "US" }, { it.isNetworkConnectionRequired }, { -it.quality }, { it.name })
        ).take(14)
        val perRegion = HashMap<String, Int>()
        return sorted.map { v ->
            val region = when (v.locale.country) {
                "US" -> "American"; "GB" -> "British"; "AU" -> "Australian"; "IN" -> "Indian"
                "NG" -> "Nigerian"; "CA" -> "Canadian"; "IE" -> "Irish"; "ZA" -> "South African"
                else -> v.locale.displayCountry.ifBlank { "English" }
            }
            val n = (perRegion[region] ?: 0) + 1
            perRegion[region] = n
            val quality = if (v.quality >= Voice.QUALITY_HIGH) " · HD" else ""
            VoiceOption(v.name, "$region voice $n$quality${if (v.isNetworkConnectionRequired) " · online" else ""}", v.isNetworkConnectionRequired)
        }
    }

    // ── Audio focus ───────────────────────────────────────────────────────────

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS -> { resumeOnFocusGain = false; pause() }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                if (_state.value.playing) { resumeOnFocusGain = true; pause() }
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> synth.setVolume(_state.value.volume * 0.3f)
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (resumeOnFocusGain) { resumeOnFocusGain = false; resume() }
                else if (_state.value.playing) synth.setVolume(_state.value.volume)
            }
        }
    }

    private fun requestFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = focusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
                )
                .setOnAudioFocusChangeListener(focusListener)
                .setWillPauseWhenDucked(false)
                .build().also { focusRequest = it }
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(focusListener, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN)
        }
    }

    private fun abandonFocus() {
        val am = app?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(focusListener)
        }
    }

    // ── Script → playable items ───────────────────────────────────────────────

    // Narrators (Grace) used to leave 650 ms after every sentence, which sounded halting next to Joel's continuous recordings.
    private const val NARRATOR_GAP_MS = 120L
    // Grace speaks at Joel's brisk, conversational pace instead of a slow meditation pace.
    private const val NARRATOR_SPEED = 1.15f
    // Sermons play a touch faster and with a shorter breath between paragraphs — friend-talking-one-on-one pace.
    private const val SERMON_SPEED = 1.22f
    private const val SERMON_GAP_MS = 650L
    private const val SERMON_TTS_GAP_MS = 220L
    private const val TTS_GAP_MS = 350L

    private fun estimate(item: NarrationItem): Int = when (item) {
        // A recorded line's real length is known; the phone voice's is estimated.
        is NarrationItem.Say -> narratorPack?.clipFor(item.text)?.let {
            val spd = if (sermon) SERMON_SPEED else NARRATOR_SPEED
            val gap = if (sermon) SERMON_GAP_MS else NARRATOR_GAP_MS
            ((it.ms.toFloat() / spd + gap.toFloat() + 500f) / 1000f).toInt().coerceAtLeast(1)
        } ?: (estimateSpeechSeconds(item.text) + 1)
        is NarrationItem.Silence -> item.seconds
        is NarrationItem.Breathe -> (item.pattern.inhale + item.pattern.hold + item.pattern.exhale + item.pattern.holdAfter) * item.cycles
    }

    /** Rebuilds the timeline once the narrator (and so each line's length) is known. */
    private fun retime() {
        if (items.isEmpty()) return
        var acc = 0
        val starts = IntArray(items.size)
        items.forEachIndexed { i, item -> starts[i] = acc; acc += estimate(item) }
        itemStarts = starts
        _state.update { st ->
            if (st.finished) st.copy(totalSec = acc)
            else st.copy(totalSec = acc, elapsedSec = starts[st.itemIndex.coerceIn(0, items.size - 1)])
        }
    }

    private fun estimateSpeechSeconds(text: String): Int {
        val words = text.split(Regex("\\s+")).count { it.isNotBlank() }
        return ((words * 60.0) / NARRATION_WORDS_PER_MINUTE).toInt().coerceAtLeast(1)
    }

}

/** Names phone engines give their men's voices: Google ("en-us-x-iom"), Samsung ("SMTm"), or "male" outright. */
internal fun maleVoice(name: String): Boolean {
    val n = name.lowercase()
    if ("female" in n) return false
    return "male" in n || "smtm" in n || listOf("-x-iol", "-x-iom", "-x-tpd", "-x-gbd", "-x-rjs", "-x-gbb").any { it in n }
}
