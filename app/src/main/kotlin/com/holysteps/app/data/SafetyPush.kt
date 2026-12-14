package com.holysteps.app.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ForegroundInfo
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.holysteps.app.MainActivity
import com.holysteps.app.R

/**
 * Walk Safety notifications: alerts from the circle (they arrive as push messages from the HolySteps server), and the
 * "are you okay?" prompt when a safe-walk timer runs out.
 */
object SafetyNotifier {
    const val CH_URGENT = "safety_urgent"
    const val CH_INFO = "safety_info"
    const val CH_SYNC = "safety_sync"
    private const val CHECKIN_ID = 4990
    private const val SYNC_ID = 4991
    const val ACTION_OK_EXTEND = "com.holysteps.app.SAFETY_OK_EXTEND"
    private val KINDS = setOf("SOS", "SAFE", "START", "ARRIVED", "OVERDUE", "JOINED", "CHECKIN")
    private val ALARM_KINDS = setOf("SOS", "OVERDUE", "SAFE", "CHECKIN")

    fun createChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_URGENT, com.holysteps.app.i18n.tr("Safety alerts"), NotificationManager.IMPORTANCE_HIGH).apply {
                description = "SOS, missed safe-walk timers, and \"I'm safe\" or \"checked in\" from people in your safety circle"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 200, 400, 200, 400)
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INFO, com.holysteps.app.i18n.tr("Circle updates"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "When someone in your circle starts or finishes a walk, or joins"
            }
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SYNC, com.holysteps.app.i18n.tr("Safety sync"), NotificationManager.IMPORTANCE_MIN).apply {
                description = "Shown briefly while a queued safety message is being sent"
            }
        )
    }

    private fun canPost(ctx: Context) = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun openApp(ctx: Context, route: String, code: Int): PendingIntent {
        val i = Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(ctx, code, i, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    private fun clip(s: String?, max: Int) = (s ?: "").replace(Regex("[\\u0000-\\u001f\\u007f]"), " ").trim().take(max)

    /** Builds the notification for a push from the server. Anything unexpected is ignored rather than shown. */
    fun showAlert(ctx: Context, d: Map<String, String>) {
        val kind = d["kind"] ?: return
        if (kind !in KINDS) return
        if (!canPost(ctx)) return
        createChannels(ctx)
        val urgent = kind in ALARM_KINDS
        val title = clip(d["title"], 80).ifBlank { "Safety circle" }
        val body = clip(d["body"], 200)
        val from = clip(d["fromUid"], 128)
        // One notification per person for the alarm and what resolves it, so "I'm safe" or "checked in" replaces the
        // SOS or missed check-in it answers instead of leaving it on screen. A sealed alert names nobody: its own slot.
        val id = SafetyLogic.alertNotificationId(SafetyLogic.alertNotificationKey(kind, urgent, from, clip(d["alertId"], 160), clip(d["at"], 20)))
        val b = NotificationCompat.Builder(ctx, if (urgent) CH_URGENT else CH_INFO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setContentIntent(openApp(ctx, "safety", id))
            .setAutoCancel(true)
            .setPriority(if (urgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(if (kind == "SOS" || kind == "OVERDUE") NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        val lat = d["lat"]?.toDoubleOrNull()
        val lng = d["lng"]?.toDoubleOrNull()
        if (lat != null && lng != null && SafetyLogic.validCoords(lat, lng)) {
            val geo = Intent(Intent.ACTION_VIEW, Uri.parse(String.format(java.util.Locale.US, "geo:%.5f,%.5f?q=%.5f,%.5f", lat, lng, lat, lng)))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val pi = PendingIntent.getActivity(ctx, id + 1000, geo, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            b.addAction(0, com.holysteps.app.i18n.tr("Open map"), pi)
        }
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }

    /** "Are you okay?" Its action answers from the lock screen. */
    fun showCheckIn(ctx: Context, stopped: Boolean) {
        if (!canPost(ctx)) return
        createChannels(ctx)
        val ok = PendingIntent.getBroadcast(
            ctx, CHECKIN_ID, Intent(ctx, SafetyActionReceiver::class.java).setAction(ACTION_OK_EXTEND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = if (stopped) "HolySteps stopped while you were sharing your walk. Open it to tell your circle you're okay."
        else "Your safe-walk timer ran out. Tap to answer, or your circle will be told where you were last seen."
        val b = NotificationCompat.Builder(ctx, CH_URGENT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Are you okay?"))
            .setContentText(com.holysteps.app.i18n.tr(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(text)))
            .setContentIntent(openApp(ctx, if (stopped) "safety" else "walk_live", CHECKIN_ID))
            .setAutoCancel(true)
            .setOngoing(false)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        if (!stopped) b.addAction(0, com.holysteps.app.i18n.tr("I'm okay (+${SafetyLogic.EXTEND_MINUTES} min)"), ok)
        try { com.holysteps.app.data.TeenNotify.post(ctx, CHECKIN_ID, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }

    private const val SECURITY_ID = 4991

    /**
     * An account-security notice from the server: someone asked for this account's recovery code, or someone tried to
     * use its recovery email. Shown here so the message is not lost when the app happens to be open — the FCM SDK
     * draws its own notification only while the app is in the background, and these are the messages that matter most.
     *
     * The title and body come from the server (securityNotice.ts) and deliberately name nobody, because whoever is
     * holding the phone may not be the person who made the request. Nothing is added to them here.
     */
    fun showSecurityNotice(ctx: Context, title: String?, body: String?) {
        if (!canPost(ctx)) return
        if (title.isNullOrBlank() && body.isNullOrBlank()) return
        createChannels(ctx)
        val heading = title ?: com.holysteps.app.i18n.tr("HolySteps account")
        val b = NotificationCompat.Builder(ctx, CH_URGENT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(heading)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setContentIntent(openApp(ctx, "account", SECURITY_ID))
            // The detail stays off the lock screen: it says someone is trying to reach this account's backup, which
            // is not something to show to whoever picks the phone up. The heading alone is enough to prompt opening it.
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(
                NotificationCompat.Builder(ctx, CH_URGENT)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(com.holysteps.app.i18n.tr("HolySteps account"))
                    .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                    .build()
            )
        body?.let { b.setContentText(it).setStyle(NotificationCompat.BigTextStyle().bigText(it)) }
        try { com.holysteps.app.data.TeenNotify.post(ctx, SECURITY_ID, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }

    fun cancelCheckIn(ctx: Context) { runCatching { NotificationManagerCompat.from(ctx).cancel(CHECKIN_ID) } }

    fun syncForegroundInfo(ctx: Context): ForegroundInfo {
        createChannels(ctx)
        val n: Notification = NotificationCompat.Builder(ctx, CH_SYNC)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Sending your safety message"))
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        // Only used by WorkManager to run an urgent job on Android 10 and older; newer versions run it without a service.
        return ForegroundInfo(SYNC_ID, n)
    }
}

/** Receives the push messages the HolySteps server sends for the safety circle, and the push address changing. */
class HolyStepsMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        SafetyManager.onNewToken(applicationContext, token)
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val d = message.data
        when (d["type"]) {
            "safety" -> SafetyNotifier.showAlert(applicationContext, d)
            "room" -> com.holysteps.app.live.LiveNotifier.show(applicationContext, d)
            "duel" -> DuelAlerts.show(applicationContext, d)
            // Account-security notices (someone asked for your recovery code, someone tried to use your recovery
            // email). The server sends a notification block, which the SDK draws by itself only while the app is in
            // the background — with the app open this handler is the only chance to show it, and these are exactly the
            // messages that must not be missed.
            else -> message.notification?.let { SafetyNotifier.showSecurityNotice(applicationContext, it.title, it.body) }
        }
    }
}

/** The "I'm okay" button on the check-in notification. */
class SafetyActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SafetyNotifier.ACTION_OK_EXTEND) return
        SafetyManager.init(context)
        SafetyManager.answerCheckIn(extend = true)
    }
}
