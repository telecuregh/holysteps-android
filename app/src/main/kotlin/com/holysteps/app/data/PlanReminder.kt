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
 * A plan that isn't going to renew (a gift, a cancelled subscription, or one whose card keeps failing) ends, so the app
 * says so before it does: once three days before, and once when it has ended. A subscription that renews never gets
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
                .apply { description = "A heads-up before a plan you bought on the website ends" }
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
        val soonAt = endsAt - 3 * WebStore.DAY_MS
        val extras = mapOf("ends_at" to endsAt.toString())
        if (soonAt > now) JobAlarm.set(app, WORK_SOON, soonAt, extras + ("kind" to "soon")) else JobAlarm.cancel(app, WORK_SOON)
        JobAlarm.set(app, WORK_ENDED, endsAt + 60_000L, extras + ("kind" to "ended"))
    }

    /** The plan name passed for a trial; the reminder then names no plan (and says nothing about a free week). */
    const val TRIAL = "trial"

    /** What the reminder says. */
    fun text(kind: String, planName: String): Pair<String, String> = when {
        planName == TRIAL && kind == "soon" ->
            "Your plan ends in 3 days" to "Keep everything you've started: Complete is ${WebStore.complete(WebStore.Term.YEAR).shortText} a year, or pick just the plan you use. Tap to see them."
        planName == TRIAL ->
            "Your plan has ended" to "You're back on the free app, and everything you saved is still here. Tap to pick a plan whenever you like."
        kind == "soon" ->
            "Your $planName plan ends in 3 days" to "Tap to keep it going. Subscribed? Check the card on file at holysteps.org/manage."
        else ->
            "Your $planName plan has ended" to "You're back on the free app. Tap to pick a plan again whenever you like."
    }

    internal fun post(ctx: Context, endsAt: Long, kind: String) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("ends_at", 0L) != endsAt) return          // renewed or changed since this was set
        val (title, body) = text(kind, prefs.getString("plan", null) ?: "HolySteps")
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
