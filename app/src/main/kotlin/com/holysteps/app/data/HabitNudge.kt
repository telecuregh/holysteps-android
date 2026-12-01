package com.holysteps.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import java.util.concurrent.TimeUnit

/** The one gentle reminder a day for a learned routine ("Ready for The Lighthouse Keeper's Night?"). */
object HabitNudge {
    const val CHANNEL_ID = "routine_reminders"
    private const val WORK = "habit_nudge"
    private const val NOTIFY_ID = 1301

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Routine reminders"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "One gentle nudge a day for something you usually do at that time" }
        )
    }

    fun schedule(ctx: Context, next: Habits.Nudge?, now: Long) {
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        if (next == null) { wm.cancelUniqueWork(WORK); return }
        val req = OneTimeWorkRequestBuilder<HabitNudgeWorker>()
            .setInitialDelay((next.atMs - now).coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString("key", next.key).build())
            .build()
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, req)
    }

    internal fun post(ctx: Context, key: String) {
        val (title, body, route) = Habits.nudgeText(key) ?: return
        val open = PendingIntent.getActivity(
            ctx, NOTIFY_ID,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(body))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setTimeoutAfter(2 * 3_600_000L)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(NOTIFY_ID, n) } catch (_: SecurityException) { }
    }
}

class HabitNudgeWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val key = inputData.getString("key") ?: return Result.success()
        Habits.init(applicationContext)
        if (Habits.shouldNudge(key)) HabitNudge.post(applicationContext, key)
        Habits.nudgeSent()
        return Result.success()
    }
}
