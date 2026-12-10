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
import kotlinx.coroutines.flow.first

/** Where a fast stands. Pure, so it can be tested. */
object FastLogic {
    /** A fast nobody ended is closed this long after its goal, counted as completed at the goal. */
    const val AUTO_CLOSE_AFTER_GOAL_MS = 12 * 3_600_000L

    fun goalAt(startMs: Long, goalHours: Int): Long = startMs + goalHours.coerceAtLeast(1) * 3_600_000L

    /** The person forgot to end it: it ran well past its goal. */
    fun expired(startMs: Long, goalHours: Int, nowMs: Long): Boolean =
        startMs > 0L && nowMs >= goalAt(startMs, goalHours) + AUTO_CLOSE_AFTER_GOAL_MS

    /** A start in the future (the clock was changed) or unreadable data. */
    fun invalid(startMs: Long, nowMs: Long): Boolean = startMs > nowMs + 5 * 60_000L
}

/**
 * "Your fast is complete" at the goal time, like the big fasting apps. Without it a forgotten fast just kept counting
 * (a 12-hour fast showed 89 hours). The fast itself is closed by the app ([AppViewModel.closeForgottenFast]).
 */
object FastAlarm {
    const val ACTION = "com.holysteps.app.alarm.FAST"
    private const val CHANNEL = "fasting"
    private const val NOTIFICATION_ID = 1015

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(ctx, 3006, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    fun schedule(ctx: Context, startMs: Long, goalHours: Int) {
        val app = ctx.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        // Exact when allowed, else within 10 minutes.
        if (startMs <= 0L) runCatching { am.cancel(pending(app)) }
        else WomenAlarms.set(app, FastLogic.goalAt(startMs, goalHours), pending(app))
    }

    /** After a restart or a clock change. */
    suspend fun rearm(ctx: Context) {
        val p = ctx.applicationContext.holyDataStore.data.first()
        val start = p[PrefKeys.FAST_START] ?: 0L
        if (start > 0L && System.currentTimeMillis() < FastLogic.goalAt(start, p[PrefKeys.FAST_GOAL_HOURS] ?: 0)) schedule(ctx, start, p[PrefKeys.FAST_GOAL_HOURS] ?: 0)
    }

    suspend fun fire(ctx: Context) {
        val app = ctx.applicationContext
        val p = app.holyDataStore.data.first()
        val start = p[PrefKeys.FAST_START] ?: 0L
        val goal = p[PrefKeys.FAST_GOAL_HOURS] ?: 0
        if (start <= 0L) return                                                   // already ended
        if (System.currentTimeMillis() < FastLogic.goalAt(start, goal) - 60_000L) { schedule(app, start, goal); return }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val faith = p.contentMode().isFaith
        if (Build.VERSION.SDK_INT >= 26) app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Fasting"), NotificationManager.IMPORTANCE_DEFAULT).apply { description = com.holysteps.app.i18n.tr("When your fast reaches its goal") })
        val open = PendingIntent.getActivity(app, NOTIFICATION_ID, Intent(app, com.holysteps.app.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "faith"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Your $goal-hour fast is complete 🙌"))
            .setContentText(com.holysteps.app.i18n.tr(if (faith) "Break your fast gently and give thanks. Tap to mark it complete." else "Break your fast gently. Tap to mark it complete."))
            .setContentIntent(open).setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(app, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
