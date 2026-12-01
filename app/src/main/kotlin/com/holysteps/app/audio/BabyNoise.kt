package com.holysteps.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.data.Soundscape
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Baby sleep sounds: white noise, a deep hum, shushing or a heartbeat, made live on the phone (no audio files), with
 * a timer or all night (up to 12 hours). Keeps playing with the screen off through [BabyNoiseService].
 */
object BabyNoise {
    /** [forBaby] false: grown-up sleep sounds from the Sleep screen (rain, ocean, white noise…), louder allowed. */
    data class State(val playing: Boolean = false, val sound: Soundscape = Soundscape.WHITE_NOISE, val volume: Float = DEFAULT_VOLUME, val endsAtMs: Long = 0L, val forBaby: Boolean = true)

    /** Kept low: AAP advice is a machine under 50 dB, at least 2 m (7 ft) from the crib. */
    const val DEFAULT_VOLUME = 0.3f
    const val MAX_VOLUME = 0.6f
    const val ADULT_MAX_VOLUME = 1.0f
    /** Sounds offered on the Sleep screen for grown-ups. */
    val ADULT_SOUNDS: List<Soundscape> = listOf(Soundscape.RAIN, Soundscape.TENT_RAIN, Soundscape.THUNDER, Soundscape.OCEAN,
        Soundscape.STREAM, Soundscape.WIND, Soundscape.NIGHT, Soundscape.FIRE, Soundscape.FAN, Soundscape.SANCTUARY,
        Soundscape.WHITE_NOISE, Soundscape.PINK_NOISE, Soundscape.BROWN_NOISE)
    private fun maxFor(forBaby: Boolean) = if (forBaby) MAX_VOLUME else ADULT_MAX_VOLUME
    const val ALL_NIGHT_MINUTES = 12 * 60
    val TIMERS = listOf(30, 60, 120, ALL_NIGHT_MINUTES)

    private val synth = AmbientSynth()
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun start(ctx: Context, sound: Soundscape, volume: Float, minutes: Int, forBaby: Boolean = true) {
        if (forBaby && !sound.forBaby) return
        if (!forBaby && sound !in ADULT_SOUNDS) return
        val v = volume.coerceIn(0.05f, maxFor(forBaby))
        val mins = minutes.coerceIn(1, ALL_NIGHT_MINUTES)
        // start() also cancels a fade-out still in progress (Play pressed again as the timer ends).
        synth.start(sound, v)
        _state.value = State(true, sound, v, System.currentTimeMillis() + mins * 60_000L, forBaby)
        BabyNoiseService.start(ctx.applicationContext)
    }

    fun setVolume(volume: Float) {
        val v = volume.coerceIn(0.05f, maxFor(_state.value.forBaby))
        synth.setVolume(v)
        _state.value = _state.value.copy(volume = v)
    }

    fun setSound(sound: Soundscape) {
        if (!sound.forBaby) return
        if (synth.isRunning && _state.value.forBaby) synth.setSoundscape(sound)
        if (_state.value.forBaby) _state.value = _state.value.copy(sound = sound)
    }

    /** Picks a grown-up sound; switches live if grown-up sounds are already playing. */
    fun setAdultSound(sound: Soundscape) {
        if (sound !in ADULT_SOUNDS) return
        val s = _state.value
        if (synth.isRunning && s.playing && !s.forBaby) synth.setSoundscape(sound)
        _state.value = s.copy(sound = sound)
    }

    /** Stops now, or fades out over [fadeMs] (used when the timer ends, so the change doesn't wake the baby). */
    fun stop(ctx: Context, fadeMs: Long = 0L) {
        if (fadeMs > 0 && synth.isRunning) synth.fadeOutAndStop(fadeMs) else synth.stop()
        _state.value = _state.value.copy(playing = false, endsAtMs = 0L)
        BabyNoiseService.stop(ctx.applicationContext)
    }
}

class BabyNoiseService : Service() {
    companion object {
        private const val CHANNEL_ID = "baby_sleep_sounds"
        private const val NOTIFICATION_ID = 4911
        private const val ACTION_STOP = "com.holysteps.app.babynoise.STOP"
        private const val FADE_MS = 20_000L

        fun start(ctx: Context) {
            runCatching { ContextCompat.startForegroundService(ctx, Intent(ctx, BabyNoiseService::class.java)) }
        }

        fun stop(ctx: Context) {
            runCatching { ctx.stopService(Intent(ctx, BabyNoiseService::class.java)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timer: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground()
        if (intent?.action == ACTION_STOP || !BabyNoise.state.value.playing) {
            BabyNoise.stop(this)
            finish()
            return START_NOT_STICKY
        }
        holdWakeLock()
        timer?.cancel()
        timer = scope.launch {
            val left = BabyNoise.state.value.endsAtMs - System.currentTimeMillis()
            if (left > 0) delay(left)
            BabyNoise.stop(this@BabyNoiseService, FADE_MS)
            delay(FADE_MS + 500)
            finish()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun finish() {
        releaseWakeLock()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun holdWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:BabyNoise").apply {
            setReferenceCounted(false)
            acquire(BabyNoise.ALL_NIGHT_MINUTES * 60_000L + 60_000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
        wakeLock = null
    }

    private fun goForeground() {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, notification(), type) }
    }

    private fun notification(): Notification {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Baby sleep sounds"), NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shows while white noise is playing for your baby"
                setShowBadge(false)
                setSound(null, null)
            })
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(this, 11, Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", if (BabyNoise.state.value.forBaby) "baby" else "sleep"), flags)
        val stop = PendingIntent.getService(this, 12, Intent(this, BabyNoiseService::class.java).setAction(ACTION_STOP), flags)
        val s = BabyNoise.state.value
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("${s.sound.emoji} ${s.sound.label}"))
            .setContentText(com.holysteps.app.i18n.tr(if (s.forBaby) "Playing for your baby" else "Sleep sounds · fades out on its own"))
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.holysteps.app.i18n.tr("Stop"), stop)
            .build()
    }
}
