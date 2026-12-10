package com.holysteps.app.audio

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps a Sanctuary journey playing with the screen off or the app in the
 * background (a sleep story must not stop when the phone locks). Shows a quiet
 * media notification with pause/resume and stop, pauses when headphones are
 * unplugged, and holds a partial wake lock only while audio is actually playing.
 */
class SanctuaryPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "sanctuary_playback"
        private const val NOTIFICATION_ID = 4107
        private const val ACTION_TOGGLE = "com.holysteps.app.sanctuary.TOGGLE"
        private const val ACTION_STOP = "com.holysteps.app.sanctuary.STOP"
        private const val WAKE_LOCK_TIMEOUT_MS = 3L * 60 * 60 * 1000 // safety cap: 3 hours

        fun start(context: Context) {
            runCatching {
                ContextCompat.startForegroundService(context, Intent(context, SanctuaryPlaybackService::class.java))
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var wakeLock: PowerManager.WakeLock? = null
    private var receiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) SanctuaryEngine.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        // The media session first, so even the first notification carries lock-screen controls.
        buttons = MediaButtons(this, "HolyStepsSanctuary",
            onPlay = { SanctuaryEngine.resume() }, onPause = { SanctuaryEngine.pause() }, onStop = { SanctuaryEngine.stop() })
        goForeground(SanctuaryEngine.state.value)
        ContextCompat.registerReceiver(
            this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
        scope.launch {
            SanctuaryEngine.state
                .map { Triple(it.active, it.playing, it.title + "|" + it.ambientOnly + "|" + it.finished + "|" + it.soundscape) }
                .distinctUntilChanged()
                .collect {
                    val s = SanctuaryEngine.state.value
                    if (!s.active) {
                        stopSelfCleanly()
                    } else {
                        notificationManager().notify(NOTIFICATION_ID, buildNotification(s))
                        buttons?.update(SanctuaryNotice.title(s), "HolySteps", s.playing)
                        holdWakeLock(s.playing)
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Every startForegroundService() must be answered with startForeground().
        goForeground(SanctuaryEngine.state.value)
        when (intent?.action) {
            ACTION_TOGGLE -> SanctuaryEngine.toggle()
            ACTION_STOP -> SanctuaryEngine.stop()
        }
        if (!SanctuaryEngine.state.value.active) stopSelfCleanly()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        if (receiverRegistered) runCatching { unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
        buttons?.release(); buttons = null
        holdWakeLock(false)
        super.onDestroy()
    }

    private var buttons: MediaButtons? = null

    private fun stopSelfCleanly() {
        buttons?.release(); buttons = null
        holdWakeLock(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(s: SanctuaryEngine.PlaybackState) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(s), type) }
    }

    private fun holdWakeLock(hold: Boolean) {
        if (hold) {
            if (wakeLock?.isHeld == true) return
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:Sanctuary").apply {
                setReferenceCounted(false)
                acquire(WAKE_LOCK_TIMEOUT_MS)
            }
        } else {
            wakeLock?.let { if (it.isHeld) runCatching { it.release() } }
            wakeLock = null
        }
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = notificationManager()
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Audio session playback"), NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows what's playing so guided audio keeps going with the screen off"
                    setShowBadge(false)
                    setSound(null, null)
                }
            )
        }
    }

    /**
     * A media notification (lock-screen controls through the media session): what is playing, Pause/Play and Stop.
     * It can't be swiped away while a session is loaded, so there is always a way to stop the sound.
     */
    private fun buildNotification(s: SanctuaryEngine.PlaybackState): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 4106,   // its own request code, so other notifications can't overwrite where it opens
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", if (s.journeyId.isNotBlank()) "sanctuary/${s.journeyId}" else "audio"),
            flags
        )
        val toggle = PendingIntent.getService(this, 1, Intent(this, SanctuaryPlaybackService::class.java).setAction(ACTION_TOGGLE), flags)
        val stop = PendingIntent.getService(this, 2, Intent(this, SanctuaryPlaybackService::class.java).setAction(ACTION_STOP), flags)
        @Suppress("DEPRECATION")
        val b = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) Notification.Builder(this, CHANNEL_ID) else Notification.Builder(this).setPriority(Notification.PRIORITY_LOW)
        fun action(icon: Int, title: String, pi: PendingIntent) =
            Notification.Action.Builder(android.graphics.drawable.Icon.createWithResource(this, icon), com.holysteps.app.i18n.tr(title), pi).build()
        b.setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(SanctuaryNotice.title(s)))
            .setContentText(com.holysteps.app.i18n.tr(SanctuaryNotice.status(s)))
            .setContentIntent(open)
            .setDeleteIntent(stop)
            .setOngoing(s.active)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(action(if (s.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play, if (s.playing) "Pause" else "Play", toggle))
            .addAction(action(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stop))
            .setStyle(Notification.MediaStyle().also { st -> buttons?.token?.let { st.setMediaSession(it) } }.setShowActionsInCompactView(0, 1))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
        return b.build()
    }
}

/** The words on the Sanctuary's notification and lock screen. Pure, for tests. */
object SanctuaryNotice {
    fun title(s: SanctuaryEngine.PlaybackState): String =
        if (s.ambientOnly) s.soundscape.label else s.title.ifBlank { "Audio session" }

    fun status(s: SanctuaryEngine.PlaybackState): String = when {
        s.ambientOnly && s.playing -> "Ambience playing · tap Stop to end it"
        s.finished -> "Complete"
        s.playing && s.soundscape != com.holysteps.app.data.Soundscape.NONE -> "Playing · " + s.soundscape.label
        s.playing -> "Playing"
        else -> "Paused"
    }
}
