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
import androidx.core.app.NotificationCompat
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

/** Keeps music playing with the screen off, with a quiet media notification (previous, play/pause, next, stop). */
class MusicPlaybackService : Service() {

    companion object {
        private const val CHANNEL_ID = "music_playback"
        private const val NOTIFICATION_ID = 4108
        private const val ACTION_TOGGLE = "com.holysteps.app.music.TOGGLE"
        private const val ACTION_NEXT = "com.holysteps.app.music.NEXT"
        private const val ACTION_PREVIOUS = "com.holysteps.app.music.PREVIOUS"
        private const val ACTION_STOP = "com.holysteps.app.music.STOP"

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, MusicPlaybackService::class.java)) }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var receiverRegistered = false

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) MusicPlayer.pause()
        }
    }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        goForeground(MusicPlayer.state.value)
        ContextCompat.registerReceiver(this, noisyReceiver, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY), ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        buttons = MediaButtons(this, "HolyStepsMusic",
            onPlay = { MusicPlayer.resume() }, onPause = { MusicPlayer.pause() }, onStop = { MusicPlayer.stop() },
            onNext = { MusicPlayer.next() }, onPrevious = { MusicPlayer.previous() })
        scope.launch {
            MusicPlayer.state
                .map { Triple(it.active, it.playing, it.title + "|" + it.subtitle) }
                .distinctUntilChanged()
                .collect {
                    val s = MusicPlayer.state.value
                    if (!s.active) stopSelfCleanly()
                    else {
                        notificationManager().notify(NOTIFICATION_ID, buildNotification(s))
                        buttons?.update(s.title.ifBlank { "Music" }, s.subtitle, s.playing)
                    }
                }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        goForeground(MusicPlayer.state.value)      // every startForegroundService() must be answered with startForeground()
        when (intent?.action) {
            ACTION_TOGGLE -> MusicPlayer.toggle()
            ACTION_NEXT -> MusicPlayer.next()
            ACTION_PREVIOUS -> MusicPlayer.previous()
            ACTION_STOP -> MusicPlayer.stop()
        }
        if (!MusicPlayer.state.value.active) stopSelfCleanly()
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        if (receiverRegistered) runCatching { unregisterReceiver(noisyReceiver) }
        receiverRegistered = false
        buttons?.release(); buttons = null
        super.onDestroy()
    }

    private var buttons: MediaButtons? = null

    private fun stopSelfCleanly() {
        buttons?.release(); buttons = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun goForeground(s: MusicPlayer.State) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0
        runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, buildNotification(s), type) }
    }

    private fun notificationManager() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = notificationManager()
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Music playback"), NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows what's playing so music keeps going with the screen off"
                    setShowBadge(false)
                    setSound(null, null)
                }
            )
        }
    }

    private fun buildNotification(s: MusicPlayer.State): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 10,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "music"),
            flags
        )
        fun action(code: Int, act: String) = PendingIntent.getService(this, code, Intent(this, MusicPlaybackService::class.java).setAction(act), flags)
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(s.title.ifBlank { "Music" }))
            .setContentText(com.holysteps.app.i18n.tr(if (s.error.isNotBlank() && !s.playing) s.error else s.subtitle.ifBlank { if (s.playing) "Playing" else "Paused" }))
            .setContentIntent(open)
            .setOngoing(s.playing)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(android.R.drawable.ic_media_previous, com.holysteps.app.i18n.tr("Previous"), action(11, ACTION_PREVIOUS))
            .addAction(
                if (s.playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
                com.holysteps.app.i18n.tr(if (s.playing) "Pause" else "Play"), action(12, ACTION_TOGGLE)
            )
            .addAction(android.R.drawable.ic_media_next, com.holysteps.app.i18n.tr("Next"), action(13, ACTION_NEXT))
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.holysteps.app.i18n.tr("Stop"), action(14, ACTION_STOP))
            .build()
    }
}
