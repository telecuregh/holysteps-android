package com.holysteps.app.wear

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * Gentle prayer nudges on the watch at the four prayer times (inexact, to save battery). Only with faith on (the phone's
 * Faith in Fitness = Full): otherwise they are cancelled and never shown, so Wellness mode and "Fitness only" get none.
 */
class NudgeReceiver : BroadcastReceiver() {
    companion object {
        private const val CHANNEL = "prayer_nudges"
        private const val EXTRA_SLOT = "slot"

        private fun intent(ctx: Context, i: Int, slot: String) = PendingIntent.getBroadcast(ctx, 100 + i,
            Intent(ctx, NudgeReceiver::class.java).putExtra(EXTRA_SLOT, slot), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

        /** Arms the nudges with faith on, and cancels them (and any shown) with it off. */
        fun sync(ctx: Context) = if (WearFaith.faith(ctx)) schedule(ctx) else cancel(ctx)

        private fun schedule(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java) ?: return
            Prayers.SLOTS.forEachIndexed { i, s ->
                val at = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, s.hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                    if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                }
                am.setInexactRepeating(AlarmManager.RTC_WAKEUP, at.timeInMillis, AlarmManager.INTERVAL_DAY, intent(ctx, i, s.key))
            }
        }

        private fun cancel(ctx: Context) {
            val am = ctx.getSystemService(AlarmManager::class.java)
            Prayers.SLOTS.forEachIndexed { i, s -> runCatching { am?.cancel(intent(ctx, i, s.key)) } }
            val nm = ctx.getSystemService(NotificationManager::class.java)
            Prayers.SLOTS.indices.forEach { i -> runCatching { nm?.cancel(200 + i) } }
        }
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) { sync(ctx); return }
        // The setting may have changed since this alarm was armed.
        if (!WearFaith.faith(ctx)) { sync(ctx); return }
        val key = intent.getStringExtra(EXTRA_SLOT) ?: return
        val slot = Prayers.SLOTS.firstOrNull { it.key == key } ?: return
        if (key in Prayers.done(ctx)) return
        val lang = WearFaith.lang(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(NotificationChannel(CHANNEL, Prayers.Words.nudgeChannel(lang), NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(ctx, 0, Intent(ctx, PrayActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = android.app.Notification.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_steps).setContentTitle(Prayers.name(slot, true, lang)).setContentText(Prayers.Words.nudgeText(lang))
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(200 + Prayers.SLOTS.indexOf(slot), n) }
    }
}
