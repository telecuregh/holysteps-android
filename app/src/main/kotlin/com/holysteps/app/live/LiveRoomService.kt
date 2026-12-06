package com.holysteps.app.live

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R

/**
 * Keeps a live room going with the screen off or the app in the background: a foreground service with an ongoing
 * notification ("Leave" and, while the mic is on, "Mute"). It plays the room as media, and adds the microphone type
 * only while the person's mic is on, as Android requires.
 */
class LiveRoomService : Service() {
    companion object {
        private const val TAG = "LiveRoomService"
        const val CHANNEL_ID = "live_room_ongoing"
        private const val NOTIFICATION_ID = 4801
        private const val ACTION_LEAVE = "com.holysteps.app.live.LEAVE"
        private const val ACTION_MUTE = "com.holysteps.app.live.MUTE"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_MIC = "mic"

        @Volatile private var running: LiveRoomService? = null

        fun start(ctx: Context, title: String, mic: Boolean) {
            val i = Intent(ctx, LiveRoomService::class.java).putExtra(EXTRA_TITLE, title).putExtra(EXTRA_MIC, mic)
            try { ContextCompat.startForegroundService(ctx, i) } catch (e: Exception) { Log.w(TAG, "start", e) }
        }

        /** Updates the notification and whether the service may use the mic. */
        fun update(ctx: Context, title: String, mic: Boolean) {
            val s = running
            if (s != null) s.apply(title, mic) else start(ctx, title, mic)
        }

        fun stop(ctx: Context) {
            running?.let { ServiceCompat.stopForeground(it, ServiceCompat.STOP_FOREGROUND_REMOVE) }
            runCatching { ctx.stopService(Intent(ctx, LiveRoomService::class.java)) }
        }

        fun createChannel(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Live room in progress"), NotificationManager.IMPORTANCE_LOW).apply {
                        description = "Shown while you're in a live room, so it keeps going with the screen off"
                        setShowBadge(false)
                        setSound(null, null)
                    }
                )
            }
        }
    }

    private var title = "Live room"
    private var mic = false
    private var cpuLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    /** With the screen off the phone would otherwise sleep the CPU and Wi-Fi and the voice would cut out. */
    private fun holdLocks() {
        runCatching {
            if (cpuLock?.isHeld != true) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                cpuLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "HolySteps:liveRoom").apply { setReferenceCounted(false); acquire(4 * 60 * 60 * 1000L) }
            }
        }
        runCatching {
            if (wifiLock?.isHeld != true) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) WifiManager.WIFI_MODE_FULL_LOW_LATENCY else @Suppress("DEPRECATION") WifiManager.WIFI_MODE_FULL_HIGH_PERF
                wifiLock = wm.createWifiLock(mode, "HolySteps:liveRoom").apply { setReferenceCounted(false); acquire() }
            }
        }
    }

    private fun releaseLocks() {
        runCatching { cpuLock?.takeIf { it.isHeld }?.release() }
        runCatching { wifiLock?.takeIf { it.isHeld }?.release() }
        cpuLock = null; wifiLock = null
    }

    override fun onCreate() {
        super.onCreate()
        running = this
        createChannel(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_LEAVE -> { goForeground(); LiveRoomManager.leave(); return START_NOT_STICKY }
            ACTION_MUTE -> { goForeground(); LiveRoomManager.setMic(false); return START_NOT_STICKY }
        }
        title = intent?.getStringExtra(EXTRA_TITLE)?.take(80)?.ifBlank { null } ?: title
        mic = intent?.getBooleanExtra(EXTRA_MIC, false) ?: mic
        goForeground()   // every startForegroundService() must be answered with startForeground()
        holdLocks()
        if (!LiveRoomManager.ui.value.inRoom && LiveRoomManager.ui.value.phase != LiveRoomManager.Phase.CONNECTING) {
            // Restarted with nothing to do (the room already closed).
            stopSelfCleanly()
        }
        return START_NOT_STICKY
    }

    fun apply(title: String, mic: Boolean) {
        this.title = title.take(80).ifBlank { this.title }
        this.mic = mic
        goForeground()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // The app was swiped away: leave the room rather than staying in it with no way back to the controls.
        LiveRoomManager.leave()
        stopSelfCleanly()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (running === this) running = null
        releaseLocks()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun stopSelfCleanly() {
        releaseLocks()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun micAllowed() = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun goForeground() {
        var type = 0
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            type = ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && mic && micAllowed()) type = type or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        }
        try {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, build(), type)
        } catch (e: Exception) {
            // Android refuses the microphone type when the app isn't in front; keep playing the room without it.
            Log.w(TAG, "startForeground", e)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && type and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE != 0) {
                runCatching { ServiceCompat.startForeground(this, NOTIFICATION_ID, build(), type and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE.inv()) }
            }
        }
    }

    private fun build(): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 4802,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "live_room"),
            flags
        )
        val leave = PendingIntent.getService(this, 4803, Intent(this, LiveRoomService::class.java).setAction(ACTION_LEAVE), flags)
        val b = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(if (mic) "Your mic is on" else "You're in a live room"))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, com.holysteps.app.i18n.tr("Leave"), leave)
        if (mic) {
            val mute = PendingIntent.getService(this, 4804, Intent(this, LiveRoomService::class.java).setAction(ACTION_MUTE), flags)
            b.addAction(0, com.holysteps.app.i18n.tr("Mute"), mute)
        }
        return b.build()
    }
}
