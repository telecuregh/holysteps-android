package com.holysteps.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.time.LocalTime

/**
 * "Tell me when someone wants a duel": off until the person turns it on (on the Duels screen). While it is on, the
 * phone listens to one shared push topic; when anyone starts looking for a Scripture duel, the server sends a short
 * note to that topic and this phone shows it, so two people who both want a game find each other.
 * Kept gentle: nothing at night (10 pm to 7 am), at most one alert every 20 minutes, never for your own search, and
 * the alert clears itself after a few minutes because the other person won't wait long.
 */
object DuelAlerts {
    const val REASON = "duel"
    private const val TOPIC = "duel_seekers"
    private const val CHANNEL_ID = "duel_alerts"
    private const val NOTIFY_ID = 1410
    private const val PREFS = "duel_alerts"
    private const val URL_SEEKING = "https://$UPDATE_HOST/holysteps/api/duel/seeking"
    private const val GAP_MS = 20 * 60_000L
    private const val ANNOUNCE_GAP_MS = 5 * 60_000L

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(ctx: Context): Boolean = prefs(ctx).getBoolean("on", false)

    fun setEnabled(ctx: Context, on: Boolean) {
        val app = ctx.applicationContext
        prefs(app).edit().putBoolean("on", on).apply()
        runCatching {
            if (on) { PushRegistry.want(app, REASON, true); FirebaseMessaging.getInstance().subscribeToTopic(TOPIC) }
            else { FirebaseMessaging.getInstance().unsubscribeFromTopic(TOPIC); PushRegistry.want(app, REASON, false) }
        }
    }

    /** The short tag the server puts on an alert in place of the account id, so a phone can skip its own search. */
    private fun tag(uid: String): String =
        MessageDigest.getInstance("SHA-256").digest(uid.toByteArray()).joinToString("") { "%02x".format(it) }.take(16)

    /** Called when this person starts looking for a duel: asks the server to tell the people who opted in. */
    fun announce(ctx: Context, scope: CoroutineScope) {
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        if (now - p.getLong("announcedAt", 0L) < ANNOUNCE_GAP_MS) return
        p.edit().putLong("announcedAt", now).apply()
        scope.launch(Dispatchers.IO) {
            runCatching {
                val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: return@runCatching
                val c = URL(URL_SEEKING).openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"; c.connectTimeout = 8000; c.readTimeout = 8000; c.doOutput = true
                    c.setRequestProperty("Authorization", "Bearer $token"); c.setRequestProperty("Content-Type", "application/json")
                    c.outputStream.use { it.write("{}".toByteArray()) }
                    c.responseCode
                } finally { c.disconnect() }
            }
        }
    }

    /** A push of type "duel" arrived. */
    fun show(ctx: Context, d: Map<String, String>) {
        if (!enabled(ctx)) return
        val me = FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        if (me.isNotBlank() && d["from"] == tag(me)) return
        val hour = LocalTime.now().hour
        if (hour >= 22 || hour < 7) return
        val p = prefs(ctx)
        val now = System.currentTimeMillis()
        if (now - p.getLong("shownAt", 0L) < GAP_MS) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        p.edit().putLong("shownAt", now).apply()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("Duel alerts"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "When someone is looking for a Scripture duel (only if you turned this on)" })
        val open = PendingIntent.getActivity(ctx, NOTIFY_ID,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "duels")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(tr("Someone wants a Scripture duel"))
            .setContentText(tr("They're waiting now. Tap to play."))
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(4 * 60_000L).build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFY_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
