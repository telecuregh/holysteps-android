package com.holysteps.app.audio

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.datastore.preferences.core.Preferences
import com.holysteps.app.data.PrefKeys
import com.holysteps.app.data.WakeAlarm
import com.holysteps.app.data.WakeAlarmStore
import com.holysteps.app.data.WakeScripts
import com.holysteps.app.data.WakeStyle
import com.holysteps.app.data.contentMode
import com.holysteps.app.data.holyDataStore
import com.holysteps.app.data.spokenText
import com.holysteps.app.data.todayEpochDay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

/** What the alarm screen shows while the alarm is going. */
data class WakeRinging(val style: WakeStyle, val lines: List<String>, val speaking: Int, val ringing: Boolean, val snoozeMinutes: Int, val faith: Boolean)

/**
 * The wake-up alarm player. Runs as a foreground service so it keeps going with the screen off and locked:
 * a soft tone, then the narrator (the person's chosen Kokoro voice, from the offline "wake" pack, or the
 * phone's voice), then the alarm tone rising until they snooze or get up. Plays on the alarm stream, so
 * it is heard with media volume down and through Do Not Disturb's "alarms" setting. Stops itself after
 * ten minutes either way.
 */
class WakeAlarmService : Service() {

    companion object {
        const val ACTION_START = "com.holysteps.app.wake.START"
        const val ACTION_SNOOZE = "com.holysteps.app.wake.SNOOZE"
        const val ACTION_STOP = "com.holysteps.app.wake.STOP"
        private const val MAX_RUN_MS = 10 * 60_000L

        private val _ringing = MutableStateFlow<WakeRinging?>(null)
        val ringing: StateFlow<WakeRinging?> = _ringing.asStateFlow()

        /** Snooze from anywhere (the alarm screen, a notification button). Works whether or not the player is running. */
        fun snooze(ctx: Context) {
            val minutes = _ringing.value?.snoozeMinutes ?: 9
            WakeAlarm.snooze(ctx, minutes)
            finish(ctx)
        }

        /** "I'm up": stop for today. */
        fun stop(ctx: Context) {
            WakeAlarm.cancelSnooze(ctx)
            finish(ctx)
        }

        private fun finish(ctx: Context) {
            _ringing.value = null
            runCatching { androidx.core.app.NotificationManagerCompat.from(ctx).cancel(WakeAlarm.NOTIFICATION_ID) }
            runCatching { ctx.stopService(Intent(ctx, WakeAlarmService::class.java)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private var tone: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var focus: AudioFocusRequest? = null
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_SNOOZE -> { goForeground(); snooze(this); return START_NOT_STICKY }
            ACTION_STOP -> { goForeground(); stop(this); return START_NOT_STICKY }
        }
        // ACTION_START (or a restart): every startForegroundService() must be answered with startForeground().
        goForeground()
        if (job?.isActive != true) job = scope.launch { runAlarm() }
        return START_NOT_STICKY
    }

    private fun goForeground() {
        if (foreground) return
        WakeAlarm.ensureChannels(this)
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, WakeAlarm.NOTIFICATION_ID, notification(WakeAlarm.greeting(), "Your alarm is going."), type) }
        foreground = true
    }

    private fun notification(title: String, body: String): android.app.Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val screen = Intent(this, com.holysteps.app.ui.WakeAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION)
        val full = PendingIntent.getActivity(this, 3220, screen, flags)
        val up = PendingIntent.getActivity(this, 3221, Intent(screen).setAction(com.holysteps.app.ui.WakeAlarmActivity.ACTION_UP), flags)
        val snooze = PendingIntent.getService(this, 3222, Intent(this, WakeAlarmService::class.java).setAction(ACTION_SNOOZE), flags)
        return NotificationCompat.Builder(this, WakeAlarm.CHANNEL)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title)).setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setSilent(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .addAction(0, com.holysteps.app.i18n.tr("Snooze"), snooze)
            .addAction(0, com.holysteps.app.i18n.tr("I'm up"), up)
            .build()
    }

    private suspend fun runAlarm() {
        val started = System.currentTimeMillis()
        acquireWakeLock()
        requestFocus()
        val prefs = withContext(Dispatchers.IO) { holyDataStore.data.first() }
        val settings = WakeAlarmStore.from(prefs)
        val faith = prefs.contentMode().isFaith
        val (style, allLines) = WakeScripts.linesFor(settings.style, faith, todayEpochDay())
        val lines = WakeAlarm.linesForHour(allLines)
        val name = (prefs[PrefKeys.USER_NAME] ?: "").trim()
        _ringing.value = WakeRinging(style, lines, -1, false, settings.snoozeMinutes, faith)
        val title = WakeAlarm.greeting(name)
        refreshNotification(title, lines.first())

        withTimeoutOrNull(MAX_RUN_MS) {
            vibrate()
            playTone(seconds = 4, startVolume = 0.12f, endVolume = 0.35f)
            val voice = narrator(prefs)
            val pack = if (!VoicePacks.isDownloaded(this@WakeAlarmService, voice, WakeScripts.PACK_ID)) null
                else runCatching { VoicePacks.ensure(this@WakeAlarmService, voice, WakeScripts.PACK_ID) }.getOrNull()
            // Fetch the recordings for next time if they're missing (this morning the alarm tone carries on alone).
            if (pack == null) {
                CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { runCatching { VoicePacks.ensure(applicationContext, voice, WakeScripts.PACK_ID) } }
            }
            val rounds = if (settings.ringAfter) 1 else 3
            repeat(rounds) { round ->
                speakAll(lines, pack, voice)
                if (settings.ringAfter) {
                    _ringing.value = _ringing.value?.copy(speaking = -1, ringing = true)
                    refreshNotification(title, "Time to get up. Snooze or tap “I'm up”.")
                    playTone(seconds = ((MAX_RUN_MS - (System.currentTimeMillis() - started)) / 1000).toInt().coerceAtLeast(30), startVolume = 0.25f, endVolume = 1f, rampSeconds = 60)
                } else if (round < rounds - 1) {
                    delay(60_000)
                }
            }
        }
        // Ran its course without an answer: leave the next alarm as scheduled.
        finish(this)
    }

    private fun narrator(prefs: Preferences): String {
        val saved = prefs[PrefKeys.SANCTUARY_VOICE] ?: ""
        return when {
            VoicePacks.NARRATORS.any { it.id == saved } -> saved
            else -> "af_heart"      // Grace; a phone voice saved by an earlier build becomes Grace
        }
    }

    private suspend fun speakAll(lines: List<String>, pack: VoicePacks.Pack?, voice: String) {
        lines.forEachIndexed { i, line ->
            _ringing.value = _ringing.value?.copy(speaking = i, ringing = false)
            val played = pack != null && VoicePacks.play(pack, line, 1f, AudioAttributes.USAGE_ALARM)
            // Only Grace's recording is ever spoken; with none, the alarm tone carries on alone.
            if (!played) delay(2500)
            delay(650)
        }
        _ringing.value = _ringing.value?.copy(speaking = -1)
    }

    private suspend fun speakWithPhone(text: String, voice: String) {
        val engine = tts ?: initTts() ?: run { delay(2500); return }
        voice.removePrefix(VoicePacks.DEVICE_VOICE).removePrefix(":").takeIf { it.isNotBlank() }?.let { wanted ->
            runCatching { engine.voices?.firstOrNull { it.name == wanted }?.let { engine.voice = it } }
        }
        withTimeoutOrNull(30_000) {
            suspendCancellableCoroutine<Unit> { cont ->
                val id = "wake_${System.nanoTime()}"
                engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { if (utteranceId == id && cont.isActive) cont.resume(Unit) }
                })
                cont.invokeOnCancellation { runCatching { engine.stop() } }
                if (cont.isActive) cont.resume(Unit)   // the phone's own voice is never used
            }
        }
    }

    private suspend fun initTts(): TextToSpeech? = withTimeoutOrNull(5_000) {
        suspendCancellableCoroutine<TextToSpeech?> { cont ->
            var engine: TextToSpeech? = null
            engine = TextToSpeech(applicationContext) { status ->
                val e = engine
                if (status == TextToSpeech.SUCCESS && e != null) {
                    e.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    runCatching { e.language = com.holysteps.app.i18n.I18n.speechLocale() }
                    e.setSpeechRate(0.92f)
                    tts = e
                    if (cont.isActive) cont.resume(e)
                } else if (cont.isActive) cont.resume(null)
            }
        }
    }

    /** Plays the alarm tone for [seconds], fading from [startVolume] to [endVolume] over [rampSeconds]. */
    private suspend fun playTone(seconds: Int, startVolume: Float, endVolume: Float, rampSeconds: Int = seconds) {
        val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE) ?: return
        val player = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                setDataSource(this@WakeAlarmService, uri)
                isLooping = true
                setVolume(startVolume, startVolume)
                prepare()
                start()
            }
        }.getOrNull() ?: run { delay(seconds * 1000L); return }
        tone = player
        try {
            val steps = (seconds * 4).coerceAtLeast(1)
            for (i in 0 until steps) {
                val t = ((i / 4f) / rampSeconds.coerceAtLeast(1)).coerceIn(0f, 1f)
                val v = startVolume + (endVolume - startVolume) * t
                runCatching { player.setVolume(v, v) }
                delay(250)
            }
        } finally {
            runCatching { player.stop() }
            runCatching { player.release() }
            if (tone === player) tone = null
        }
    }

    private fun vibrate() {
        val v = if (Build.VERSION.SDK_INT >= 31) getSystemService(android.os.VibratorManager::class.java)?.defaultVibrator
            else @Suppress("DEPRECATION") getSystemService(Vibrator::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= 26) v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500), -1))
            else @Suppress("DEPRECATION") v?.vibrate(longArrayOf(0, 500, 300, 500), -1)
        }
    }

    @android.annotation.SuppressLint("MissingPermission")   // notify() without permission throws; runCatching handles it
    private fun refreshNotification(title: String, body: String) {
        runCatching { androidx.core.app.NotificationManagerCompat.from(this).notify(WakeAlarm.NOTIFICATION_ID, notification(title, body)) }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(PowerManager::class.java) ?: return
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:WakeAlarm").apply {
            setReferenceCounted(false); acquire(MAX_RUN_MS + 30_000)
        }
    }

    private fun requestFocus() {
        val am = getSystemService(AudioManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()).build()
            focus = req
            runCatching { am.requestAudioFocus(req) }
        }
    }

    override fun onDestroy() {
        job?.cancel()
        scope.cancel()
        runCatching { tone?.stop() }; runCatching { tone?.release() }; tone = null
        runCatching { tts?.stop() }; runCatching { tts?.shutdown() }; tts = null
        focus?.let { f -> runCatching { getSystemService(AudioManager::class.java)?.abandonAudioFocusRequest(f) } }
        runCatching { wakeLock?.release() }
        _ringing.value = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
