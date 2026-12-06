package com.holysteps.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.ToneGenerator
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The coach's voice and countdown beeps for every guided workout, program, walk plan and Form Coach.
 *
 * The voice is always Grace: her recordings of every coaching line live in one small pack ([GraceExtras.COACH]),
 * downloaded once and kept for offline use. The phone's own text-to-speech is never used. A line that has no
 * recording (or no pack at all) gives a short soft tone instead, so the person still hears that something changed,
 * and [status] says when the recordings can't be had.
 * The countdown tones are made on their own, so they keep working with the voice off.
 */
class TrainingVoice(context: Context) {

    enum class Status {
        /** Grace's recordings are still being fetched. A line asked for now is said when they are ready. */
        STARTING,
        READY,
        /** Her recordings couldn't be loaded (offline on first use). Beeps still work. */
        NO_VOICE
    }

    enum class Beep(internal val tone: Int, internal val ms: Int) {
        /** The 3-2-1 before a step changes. */
        TICK(ToneGenerator.TONE_PROP_BEEP, 120),
        /** A new step begins. */
        CHANGE(ToneGenerator.TONE_PROP_BEEP2, 250),
        /** The workout is finished. */
        DONE(ToneGenerator.TONE_PROP_ACK, 400),
        /** A coaching line Grace hasn't recorded (or her recordings couldn't be had): a short tone in its place. */
        CUE(ToneGenerator.TONE_PROP_PROMPT, 150)
    }

    private val app = context.applicationContext
    private val am: AudioManager? = runCatching { app.getSystemService(AudioManager::class.java) }.getOrNull()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var tone: ToneGenerator? = null
    private var speaking: Job? = null
    @Volatile private var pack: VoicePacks.Pack? = null
    @Volatile private var closed = false
    /** When the last tone sounded, so a missing line right after a step-change beep doesn't double it. */
    @Volatile private var lastBeepAt = 0L

    private val _status = MutableStateFlow(Status.STARTING)
    val status: StateFlow<Status> = _status.asStateFlow()

    /** True while the person has spoken coaching turned off. Beeps are not affected. */
    @Volatile var muted: Boolean = false

    private val loading: Job = scope.launch {
        pack = runCatching { VoicePacks.ensure(app, GRACE, GraceExtras.COACH) }.getOrNull()
        _status.value = if (pack != null) Status.READY else Status.NO_VOICE
    }

    /**
     * Says [text] in Grace's voice (her Spanish recording first when the app is in Spanish). With [flush] the line
     * replaces whatever is being said, which is what a coach wants: the current step, not a backlog of old ones.
     */
    fun say(text: String, flush: Boolean = true) {
        if (muted || closed || text.isBlank()) return
        val previous = speaking
        if (flush) previous?.cancel()
        speaking = scope.launch {
            if (!flush) previous?.join()
            loading.join()
            if (muted || closed) return@launch
            val p = pack
            // Grace's recording (her Spanish one first in Spanish). No recording: a short tone, never the phone's voice.
            val played = p != null && ((I18n.spanish && VoicePacks.playCue(app, p, tr(text))) || VoicePacks.playCue(app, p, text))
            if (!played && !muted && !closed) cueTone()
        }
    }

    /** The stand-in for a line with no recording; skipped when another tone sounded a moment ago. */
    private fun cueTone() {
        if (android.os.SystemClock.elapsedRealtime() - lastBeepAt < CUE_TONE_GAP_MS) return
        beep(Beep.CUE)
    }

    /** Stops speaking now (a pause, a skip, leaving the screen). */
    fun stop() { speaking?.cancel() }

    fun beep(kind: Beep) {
        if (closed) return
        synchronized(this) {
            val t = tone ?: runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, TONE_VOLUME) }.getOrNull()?.also { tone = it } ?: return
            lastBeepAt = android.os.SystemClock.elapsedRealtime()
            runCatching { t.startTone(kind.tone, kind.ms) }
        }
    }

    /** True when the music volume is all the way down, which would make the coach and the beeps inaudible. */
    fun mediaVolumeIsZero(): Boolean = runCatching { am?.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 }.getOrDefault(false)

    fun shutdown() {
        closed = true
        scope.cancel()
        synchronized(this) {
            runCatching { tone?.release() }
            tone = null
        }
    }

    companion object {
        private const val GRACE = "af_heart"
        private const val TONE_VOLUME = 70
        private const val CUE_TONE_GAP_MS = 700L
        private const val PREFS = "training_voice"
        private const val KEY_ON = "spoken_coaching"

        /** Whether spoken coaching is on. One switch for every workout screen; it is on until the person turns it off. */
        fun savedOn(context: Context): Boolean =
            runCatching { context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ON, true) }.getOrDefault(true)

        fun saveOn(context: Context, on: Boolean) {
            runCatching { context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_ON, on).apply() }
        }
    }
}
