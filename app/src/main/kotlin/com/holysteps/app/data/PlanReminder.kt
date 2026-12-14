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

/**
 * A plan that isn't going to renew (a gift, a cancelled subscription, one whose card keeps failing, or the free week) ends,
 * so the app says so before it does: once three days before, and once when it has ended, never between 9 pm and 8 am
 * (the "3 days" notice moves earlier, to the evening before; the "ended" one to the next morning). A subscription that renews never gets
 * here: each paid period runs a week past its billing date (see HolySteps-admin subscriptionCore.ts), and the renewal
 * moves the end date before this reminder is due. Kept in step with the account's end date by AppViewModel (each new end date replaces
 * the reminders); a reminder for an end date that has since moved (renewed on another phone) stays quiet.
 */
object PlanReminder {
    const val CHANNEL_ID = "plan_reminders"
    private const val PREFS = "plan_reminder"
    private const val WORK_SOON = "plan_end_soon"
    private const val WORK_ENDED = "plan_ended"
    private const val NOTIFY_ID = ReminderIds.PLAN_ENDING

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Plan reminders"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = com.holysteps.app.i18n.tr("A heads-up 3 days before a plan or your free week ends") }
        )
    }

    /** [endsAt] 0 = no running term (cancels any reminder). Cheap to call on every account update: unchanged = no-op. */
    fun sync(ctx: Context, endsAt: Long, planName: String) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // Unchanged and still armed: nothing to do. (A restored phone has the saved end date but no alarm yet, so it
        // arms them; that used to return early and leave a restored phone without the reminder.)
        if (prefs.getLong("ends_at", -1L) == endsAt && prefs.getString("plan", null) == planName &&
            (endsAt <= System.currentTimeMillis() || JobAlarm.isSet(app, WORK_ENDED))) return
        prefs.edit().putLong("ends_at", endsAt).putString("plan", planName).apply()
        arm(app, endsAt)
    }

    /** Arms both reminders again from the saved end date (after a reboot, restore or force-stop). */
    fun rearm(ctx: Context) {
        val app = ctx.applicationContext
        arm(app, app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong("ends_at", 0L))
    }

    private fun arm(app: Context, endsAt: Long) {
        val now = System.currentTimeMillis()
        if (endsAt <= now) { JobAlarm.cancel(app, WORK_SOON); JobAlarm.cancel(app, WORK_ENDED); return }
        val zone = java.time.ZoneId.systemDefault()
        val extras = mapOf("ends_at" to endsAt.toString())
        val soonAt = soonTime(endsAt, now, zone)
        if (soonAt != null) JobAlarm.set(app, WORK_SOON, soonAt, extras + ("kind" to "soon")) else JobAlarm.cancel(app, WORK_SOON)
        JobAlarm.set(app, WORK_ENDED, endedTime(endsAt, zone), extras + ("kind" to "ended"))
    }

    // ── When the reminders ring: never at night ──────────────────────────────

    /** No plan reminder rings from 9 pm to 8 am (the phone's time). */
    const val QUIET_FROM_HOUR = 21
    const val QUIET_TO_HOUR = 8
    /** A reminder moved out of the night: earlier to 8 pm the evening before, or later to 9 am. */
    private const val EVENING_HOUR = 20
    private const val MORNING_HOUR = 9

    fun quiet(ms: Long, zone: java.time.ZoneId): Boolean {
        val h = java.time.Instant.ofEpochMilli(ms).atZone(zone).hour
        return h >= QUIET_FROM_HOUR || h < QUIET_TO_HOUR
    }

    /** [ms], or 8 pm on the evening that night began when [ms] falls in quiet hours. */
    internal fun earlierOutOfQuiet(ms: Long, zone: java.time.ZoneId): Long {
        if (!quiet(ms, zone)) return ms
        val t = java.time.Instant.ofEpochMilli(ms).atZone(zone)
        val evening = if (t.hour >= QUIET_FROM_HOUR) t.toLocalDate() else t.toLocalDate().minusDays(1)
        return evening.atTime(EVENING_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /** [ms], or 9 am on the morning that night ends when [ms] falls in quiet hours. */
    internal fun laterOutOfQuiet(ms: Long, zone: java.time.ZoneId): Long {
        if (!quiet(ms, zone)) return ms
        val t = java.time.Instant.ofEpochMilli(ms).atZone(zone)
        val morning = if (t.hour >= QUIET_FROM_HOUR) t.toLocalDate().plusDays(1) else t.toLocalDate()
        return morning.atTime(MORNING_HOUR, 0).atZone(zone).toInstant().toEpochMilli()
    }

    /**
     * When the "ends in 3 days" reminder rings, or null when it's too late for one (less than 3 days are left): three
     * days before [endsAt], moved earlier to the evening before when that falls in the night (so it is never less than
     * three days' notice), or to the next morning if the evening has already passed.
     */
    fun soonTime(endsAt: Long, now: Long, zone: java.time.ZoneId): Long? {
        val target = endsAt - 3 * WebStore.DAY_MS
        if (target <= now) return null
        val earlier = earlierOutOfQuiet(target, zone)
        if (earlier > now) return earlier
        return laterOutOfQuiet(target, zone).takeIf { it < endsAt }
    }

    /** When the "has ended" notice rings: a minute after the end, or the next morning when that falls in the night. */
    fun endedTime(endsAt: Long, zone: java.time.ZoneId): Long = laterOutOfQuiet(endsAt + 60_000L, zone)

    /** The plan name passed for the free week; the reminder then names no plan and says "free week" (never "trial"). */
    const val TRIAL = "trial"

    /** What the reminder says. [endsAt] dates the free week's reminder. */
    fun text(kind: String, planName: String, endsAt: Long = 0L, zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
             spanish: Boolean = com.holysteps.app.i18n.I18n.spanish): Pair<String, String> = when {
        planName == TRIAL && kind == "soon" ->
            FreeWeek.ENDS_SOON_TITLE to FreeWeek.endsSoonBody(endsAt, zone, spanish)
        planName == TRIAL ->
            FreeWeek.ENDED_TITLE to FreeWeek.ENDED_BODY
        kind == "soon" ->
            "Your $planName plan ends in 3 days" to "Tap to keep it going. Subscribed? Check the card on file at holysteps.org/manage."
        else ->
            "Your $planName plan has ended" to "You're back on the free app. Tap to pick a plan again whenever you like."
    }

    internal fun post(ctx: Context, endsAt: Long, kind: String) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("ends_at", 0L) != endsAt) return          // renewed or changed since this was set
        val (title, body) = text(kind, prefs.getString("plan", null) ?: "HolySteps", endsAt)
        val open = PendingIntent.getActivity(
            ctx, NOTIFY_ID,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "plans")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFY_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}

class PlanReminderWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        PlanReminder.post(applicationContext, inputData.getLong("ends_at", 0L), inputData.getString("kind") ?: "soon")
        return Result.success()
    }
}
