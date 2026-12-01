package com.holysteps.app.wear

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/** Gentle prayer nudges on the watch at the four prayer times (inexact, to save battery). */
class NudgeReceiver : BroadcastReceiver() {
    companion object {
        private const val CHANNEL = "prayer_nudges"
        private const val EXTRA_SLOT = "slot"

        fun schedule(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            Prayers.SLOTS.forEachIndexed { i, s ->
                val at = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, s.hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                }
                val pi = PendingIntent.getBroadcast(ctx, 100 + i, Intent(ctx, NudgeReceiver::class.java).putExtra(EXTRA_SLOT, s.name),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
                am.setInexactRepeating(AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, pi)
            }
        }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) { schedule(ctx); return }
        val slot = intent.getStringExtra(EXTRA_SLOT) ?: return
        if (slot in Prayers.done(ctx)) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Prayer nudges", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, PrayActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = android.app.Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_pray).setContentTitle("$slot prayer").setContentText("A moment with God. Tap to pray.")
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(200 + Prayers.SLOTS.indexOfFirst { it.name == slot }, n) }
    }
}
