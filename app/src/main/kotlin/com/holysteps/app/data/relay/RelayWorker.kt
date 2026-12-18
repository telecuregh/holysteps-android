package com.holysteps.app.data.relay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import java.util.concurrent.TimeUnit

/**
 * Background delivery for the relay (contract 7): every 15 minutes (Android's minimum) while there is a connection,
 * fetches what's new for every group and, if something arrived from someone else, shows one local notification: the
 * generic "New in your group" unless the person turned previews on. Also renews Family/Couple seat grants and the
 * plan check. Nothing in Teen Mode or a Kids Profile (no relay there).
 */
class RelayWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext
        if (com.holysteps.app.data.KidsMode.active) return Result.success()
        // The account's granted plans, on the same schedule as the purchase checks below (Teen Mode too: no relay).
        if (com.holysteps.app.data.EntitlementGate.recheckDue(com.holysteps.app.data.AccountPass.checkedAt(app), com.holysteps.app.data.PlanClock.now(), cameOnline = false))
            runCatching { com.holysteps.app.data.AccountPass.refresh(app) }
        if (com.holysteps.app.data.TeenMode.isTeen) return Result.success()
        RelayApi.appContext = app
        val n = runCatching { RelayGroups.syncAll(app) }.getOrDefault(0)
        runCatching { com.holysteps.app.data.EntStore.renewGrants(app) }
        runCatching { com.holysteps.app.data.EntStore.refreshMember(app) }
        if (n > 0) RelayNotify.newInGroup(app)
        return Result.success()
    }

    companion object {
        private const val WORK = "relay_sync"
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<RelayWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            runCatching { WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, req) }
        }
        fun cancel(ctx: Context) { runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(WORK) } }
    }
}

object RelayNotify {
    private const val CHANNEL = "relay_groups"
    private const val ID = 5100
    const val GENERIC = "New in your group"
    const val AWAY = "You were away more than 7 days. Messages older than 7 days aren't kept, so you may have missed some. You're caught up from here."
    const val TIMING = "Messages arrive when HolySteps opens or checks in the background, which can take a while."
    const val E2E = "End-to-end encrypted. HolySteps can't read this group."

    fun newInGroup(ctx: Context) {
        if (com.holysteps.app.data.TeenMode.isTeen || com.holysteps.app.data.KidsMode.active) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Groups"), NotificationManager.IMPORTANCE_DEFAULT))
            val open = PendingIntent.getActivity(ctx, ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val n = NotificationCompat.Builder(ctx, CHANNEL).setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(com.holysteps.app.i18n.tr(GENERIC)).setContentIntent(open).setAutoCancel(true).build()
            com.holysteps.app.data.TeenNotify.post(ctx, ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT)
        }
    }
}
