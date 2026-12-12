package com.holysteps.app.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDateTime

/**
 * The optional "walk after meals" tip (STEP-MILESTONES-CONTRACT; Buffey 2022): off by default, turned on in Profile ›
 * App › Reminders and routines, with reminders only at the times the person picks (after breakfast, lunch and dinner,
 * each on or off). No percentages. A reminder the person set, so Teen Mode allows it outside quiet hours.
 */
object MealWalk {
    const val JOB_PREFIX = "meal_walk_"
    private const val PREFS = "meal_walk"

    /** The three meal slots and their default times (minutes after midnight). */
    val SLOT_NAMES = listOf("After breakfast", "After lunch", "After dinner")
    val DEFAULT_MINUTES = listOf(8 * 60 + 30, 13 * 60, 19 * 60)

    data class Settings(val enabled: Boolean, val slotOn: List<Boolean>, val minutes: List<Int>) {
        /** The times that remind (minutes after midnight): none while the tip is off. */
        fun activeMinutes(): List<Int> = if (!enabled) emptyList() else minutes.filterIndexed { i, _ -> slotOn.getOrElse(i) { false } }
    }

    /** Off by default; all three meals picked once it is turned on, so the person only has to untick or move them. */
    val DEFAULT = Settings(false, listOf(true, true, true), DEFAULT_MINUTES)

    private val _settings = MutableStateFlow(DEFAULT)
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) { _settings.value = load(ctx) }

    private fun load(ctx: Context): Settings {
        val p = prefs(ctx)
        return Settings(
            p.getBoolean("enabled", false),
            (0..2).map { p.getBoolean("on_$it", true) },
            (0..2).map { p.getInt("min_$it", DEFAULT_MINUTES[it]).mod(24 * 60) },
        )
    }

    fun save(ctx: Context, s: Settings) {
        val e = prefs(ctx).edit().putBoolean("enabled", s.enabled)
        for (i in 0..2) e.putBoolean("on_$i", s.slotOn[i]).putInt("min_$i", s.minutes[i].mod(24 * 60))
        e.apply()
        _settings.value = s
        schedule(ctx)
    }

    /** Arms one alarm per picked time; cancels the rest. */
    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val s = load(ctx)
        for (i in 0..2) {
            val name = "$JOB_PREFIX$i"
            if (s.enabled && s.slotOn[i]) JobAlarm.set(ctx, name, ReminderClock.nextDailyMs(now, s.minutes[i], java.time.Duration.ofMinutes(1)))
            else JobAlarm.cancel(ctx, name)
        }
    }

    internal fun fire(ctx: Context) {
        if (!load(ctx).enabled) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        ReminderChannels.createAll(ctx)
        val open = PendingIntent.getActivity(ctx, ReminderIds.MEAL_WALK,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "walk")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val body = tr(StepMilestones.MEAL_TIP)
        val n = NotificationCompat.Builder(ctx, ReminderChannels.SELF_CARE)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(tr(StepMilestones.MEAL_TITLE)).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open).setAutoCancel(true).setTimeoutAfter(2 * 3_600_000L).build()
        try { TeenNotify.post(ctx, ReminderIds.MEAL_WALK, n, TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}
