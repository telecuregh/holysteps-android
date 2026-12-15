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
import kotlinx.coroutines.tasks.await

/**
 * A plan that isn't going to renew (a gift, a code, a cancelled subscription, one whose card keeps failing, or the free
 * week) ends, so the app says so before it does: once three days before, and once when it has ended, never between
 * 9 pm and 8 am (the "3 days" notice moves earlier, to the evening before; the "ended" one to the next morning).
 * A plan that renews by itself gets no reminder: Google Play and the App Store write the renewal moment as the end
 * date, so PlanRenewal leaves out plans marked as renewing and store plans with no word on renewal. Before the
 * "ended" notice goes out the account is read again, and the notice stays quiet if the plan renewed meanwhile.
 * Kept in step with the account by AppViewModel (each new end date replaces the reminders); a reminder for an end
 * date that has since moved (renewed on another phone) stays quiet. Every "ended" notice says the person's data is
 * kept and comes back with a plan.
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

    /**
     * [endsAt] 0 = no running term (cancels any reminder). [plans] are the plans ending then and [source] where they
     * were bought (for the wording). Cheap to call on every account update: unchanged = no-op.
     */
    fun sync(ctx: Context, endsAt: Long, planName: String, plans: Set<Plan> = emptySet(),
             source: PlanRenewal.Source = PlanRenewal.Source.OTHER) {
        val app = ctx.applicationContext
        val prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val planKeys = plans.joinToString(",") { it.key }
        // Unchanged and still armed: nothing to do. (A restored phone has the saved end date but no alarm yet, so it
        // arms them; that used to return early and leave a restored phone without the reminder.)
        if (prefs.getLong("ends_at", -1L) == endsAt && prefs.getString("plan", null) == planName &&
            prefs.getString("plans", "") == planKeys && prefs.getString("source", null) == source.key &&
            (endsAt <= System.currentTimeMillis() || JobAlarm.isSet(app, WORK_ENDED))) return
        prefs.edit().putLong("ends_at", endsAt).putString("plan", planName).putString("plans", planKeys)
            .putString("source", source.key).apply()
        arm(app, endsAt)
    }

    /** The plans the armed reminder is for (empty for an older single plan or license). */
    internal fun savedPlans(ctx: Context): Set<Plan> {
        val keys = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("plans", "").orEmpty().split(',')
        return Plan.entries.filter { it.key in keys }.toSet()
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

    /** The line every "plan has ended" notice carries: nothing the person saved is lost. */
    const val DATA_KEPT = "Everything you saved is still here, and it all comes back the moment you pick a plan again."

    /** What the reminder says. [endsAt] dates the free week's reminder; [source] is where the plan was bought. */
    fun text(kind: String, planName: String, endsAt: Long = 0L, zone: java.time.ZoneId = java.time.ZoneId.systemDefault(),
             spanish: Boolean = com.holysteps.app.i18n.I18n.spanish,
             source: PlanRenewal.Source = PlanRenewal.Source.OTHER): Pair<String, String> = when {
        planName == TRIAL && kind == "soon" ->
            FreeWeek.ENDS_SOON_TITLE to FreeWeek.endsSoonBody(endsAt, zone, spanish)
        planName == TRIAL ->
            FreeWeek.ENDED_TITLE to FreeWeek.ENDED_BODY
        kind == "soon" -> "Your $planName plan ends in 3 days" to when (source) {
            PlanRenewal.Source.PLAY -> "Tap to keep it going. You can turn renewal back on in your Google Play subscriptions."
            PlanRenewal.Source.APP_STORE -> "You can turn renewal back on in your App Store subscriptions on your iPhone."
            PlanRenewal.Source.OTHER -> "Tap to keep it going. Subscribed on the website? Check the card on file at holysteps.org/manage."
        }
        else -> "Your $planName plan has ended" to when (source) {
            PlanRenewal.Source.PLAY -> "$DATA_KEPT If a payment didn't go through, update it in your Google Play subscriptions. Tap to see the plans."
            PlanRenewal.Source.APP_STORE -> "$DATA_KEPT If a payment didn't go through, update it in your App Store subscriptions. Tap to see the plans."
            PlanRenewal.Source.OTHER -> "$DATA_KEPT Tap to see the plans."
        }
    }

    /**
     * Reads this account again from the server, just before the "ended" notice, and says whether the plans really
     * ended (see [PlanRenewal.stillEnded]). Offline or signed out, it answers with no fresh copy.
     */
    internal suspend fun confirmEnded(ctx: Context, endsAt: Long): Boolean {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val source = PlanRenewal.Source.of(prefs.getString("source", null))
        val plans = savedPlans(ctx)
        if (plans.isEmpty()) return true   // an older single plan or license: its date moves only on the server
        val fresh = try {
            kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return@withTimeoutOrNull null
                com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(uid)
                    .get(com.google.firebase.firestore.Source.SERVER).await()
                    .toObject(com.holysteps.app.data.PublicUserDoc::class.java)
            }
        } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
        return PlanRenewal.stillEnded(plans, endsAt, source, fresh?.planEnds(), PlanRenewal.boolMap(fresh?.renewsPlans))
    }

    /** A reminder came due. A plan can renew after it was set (another phone, the website, the store): before
     *  "ended" the account is read again, and the notice stays quiet if it renewed. */
    suspend fun fire(ctx: Context, endsAt: Long, kind: String) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("ends_at", 0L) != endsAt) return          // renewed or changed since this was set
        if (kind == "ended") {
            if (!confirmEnded(ctx, endsAt)) return
        }
        post(ctx, endsAt, kind)
    }

    internal fun post(ctx: Context, endsAt: Long, kind: String) {
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getLong("ends_at", 0L) != endsAt) return          // renewed or changed since this was set
        val (title, body) = text(kind, prefs.getString("plan", null) ?: "HolySteps", endsAt,
            source = PlanRenewal.Source.of(prefs.getString("source", null)))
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
        PlanReminder.fire(applicationContext, inputData.getLong("ends_at", 0L), inputData.getString("kind") ?: "soon")
        return Result.success()
    }
}
