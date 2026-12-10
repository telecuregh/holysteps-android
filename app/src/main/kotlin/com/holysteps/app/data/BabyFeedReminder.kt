package com.holysteps.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * "Time for a feed?" a set time after the last feed started (2, 2½, 3 or 4 hours), for the baby picked in the tracker.
 * Logging a new feed moves the reminder; with the reminder off, nothing is scheduled.
 */
object BabyFeedReminder {
    const val ACTION = "com.holysteps.app.alarm.FEED"
    private const val CHANNEL = "baby_feeds"
    private const val NOTIFICATION_ID = 1014
    val CHOICES = listOf(0, 120, 150, 180, 240)

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(ctx, 3005, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun reschedule(ctx: Context, d: BabyData) {
        val app = ctx.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val baby = d.baby
        val at = baby?.let { BabyLog.nextFeedReminder(d.entries, it.id, d.feedReminderMin, System.currentTimeMillis()) }
        // Exact when allowed, else within 10 minutes (an inexact alarm could be an hour late for a feed).
        if (at == null) runCatching { am.cancel(pending(app)) } else WomenAlarms.set(app, at, pending(app))
    }

    /** The alarm went off: remind, unless a newer feed was logged in the meantime (then just move the reminder). */
    suspend fun fire(ctx: Context) {
        val app = ctx.applicationContext
        val d = BabyStore.current(app)
        val baby = d.baby ?: return
        if (d.feedReminderMin <= 0) return
        val last = d.entries.filter { it.babyId == baby.id && (it.kind == BabyLog.Kind.BREAST || it.kind == BabyLog.Kind.BOTTLE) }.maxOfOrNull { it.start } ?: return
        if (System.currentTimeMillis() < last + d.feedReminderMin * 60_000L - 60_000L) { reschedule(app, d); return }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= 26) app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Baby feed reminders"), NotificationManager.IMPORTANCE_DEFAULT).apply { description = "A reminder a set time after your baby's last feed" })
        val open = PendingIntent.getActivity(app, 1014, Intent(app, com.holysteps.app.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "baby"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val name = baby.name.ifBlank { "your baby" }
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Time for a feed? 🍼"))
            .setContentText(com.holysteps.app.i18n.tr("It's been ${BabyLog.minutes(System.currentTimeMillis() - last)} since $name's last feed started."))
            .setContentIntent(open).setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(app, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
