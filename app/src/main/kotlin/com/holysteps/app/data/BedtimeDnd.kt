package com.holysteps.app.data

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Do Not Disturb at bedtime: turned on when a sleep story or overnight sleep listening starts at night, and back off
 * in the morning (when you start moving, open the app, or at 7:30 am at the latest).
 *
 * Uses Android's own priority mode, so alarms and anyone the person has allowed (starred contacts, repeat callers)
 * still get through. It only ever turns off a Do Not Disturb it turned on itself; one the person set by hand is left.
 */
object BedtimeDnd {
    private const val PREFS = "bedtime_dnd"
    private const val WORK = "bedtime_dnd_off"
    /** Night: from 8 pm to 5 am. A sleep story in the afternoon doesn't silence the phone. */
    const val FROM_HOUR = 20
    const val UNTIL_HOUR = 5
    val LATEST_OFF: LocalTime = LocalTime.of(7, 30)

    private val _enabled = MutableStateFlow(false)
    /** Off until the person turns it on (it needs Android's permission anyway). */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun nm(ctx: Context) = ctx.getSystemService(NotificationManager::class.java)

    fun init(ctx: Context) { _enabled.value = prefs(ctx).getBoolean("enabled", false) }

    fun hasAccess(ctx: Context): Boolean = runCatching { nm(ctx)?.isNotificationPolicyAccessGranted == true }.getOrDefault(false)

    /** Android's screen where the person allows HolySteps to manage Do Not Disturb. */
    fun accessIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun setEnabled(ctx: Context, on: Boolean) {
        _enabled.value = on
        prefs(ctx).edit().putBoolean("enabled", on).apply()
        if (!on) restore(ctx)
    }

    /** Pure: is [t] bedtime? */
    fun isNight(t: LocalTime): Boolean = t.hour >= FROM_HOUR || t.hour < UNTIL_HOUR

    /** Pure: how long from [now] until the latest switch-off the next morning. */
    fun untilMorning(now: LocalDateTime): Duration {
        var off = now.toLocalDate().atTime(LATEST_OFF)
        if (!off.isAfter(now)) off = off.plusDays(1)
        return Duration.between(now, off)
    }

    /** A sleep story or overnight listening just started. */
    fun onSleepStarted(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        if (!prefs(ctx).getBoolean("enabled", false) || !isNight(now.toLocalTime()) || !hasAccess(ctx)) return
        val m = nm(ctx) ?: return
        val current = m.currentInterruptionFilter
        if (current != NotificationManager.INTERRUPTION_FILTER_ALL) return      // already quiet: the person's own setting
        runCatching { m.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY) }.onSuccess {
            prefs(ctx).edit().putBoolean("we_set", true).apply()
            runCatching {
                WorkManager.getInstance(ctx).enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<BedtimeDndWorker>().setInitialDelay(untilMorning(now).toMillis(), TimeUnit.MILLISECONDS).build())
            }
        }
    }

    /** Morning (movement, opening the app, or 7:30 am): put things back if we changed them. */
    fun onMorning(ctx: Context, now: LocalTime = LocalTime.now()) {
        if (isNight(now)) return
        restore(ctx)
    }

    private fun restore(ctx: Context) {
        val p = prefs(ctx)
        if (!p.getBoolean("we_set", false)) return
        p.edit().putBoolean("we_set", false).apply()
        runCatching { WorkManager.getInstance(ctx).cancelUniqueWork(WORK) }
        val m = nm(ctx) ?: return
        if (!hasAccess(ctx)) return
        // Only undo our own change: if the person has since picked another mode, leave it.
        if (m.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            runCatching { m.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL) }
    }
}

class BedtimeDndWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        BedtimeDnd.onMorning(applicationContext)
        return Result.success()
    }
}
