package com.holysteps.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════════════
// Self-care reminders the user sets: drink water, stand up and move (every 1–3 hours between two times of day) and
// wind down for bed (once a night). Off until turned on. The water reminder's "I drank one" button adds a glass to
// today's count in Body basics. Alarms re-arm themselves after each firing and after a reboot (ReminderReceiver).
// Medicine reminders are their own thing, in Health Helper.
// ═══════════════════════════════════════════════════════════════════════════════

object SelfCareReminders {
    const val ACTION_FIRE = "com.holysteps.app.alarm.SELFCARE"
    const val ACTION_DRANK = "com.holysteps.app.alarm.WATER_DRANK"
    /** Fallback only: the goal now comes from [waterGoalFor]. */
    const val WATER_GOAL = 8

    /**
     * Daily drinks goal in 8 oz glasses (all drinks count, not only water). National Academies adequate intake for
     * total beverages: about 3.0 L for men and 2.2 L for women, 2.3 L in pregnancy (about 20% more water comes from
     * food). Unknown sex gets the lower goal. More on hot days and workout days; a doctor's fluid limit comes first.
     */
    fun waterGoalFor(gender: UserGender, pregnant: Boolean = false): Int = when {
        gender == UserGender.MALE -> 13
        pregnant -> 10
        else -> 9
    }

    private suspend fun waterGoal(ctx: Context): Int {
        val p = ctx.holyDataStore.data.first()
        val g = runCatching { UserGender.valueOf(p[PrefKeys.USER_GENDER] ?: "UNSET") }.getOrDefault(UserGender.UNSET)
        val pregnant = p[PrefKeys.CYCLE_GOAL] == CycleGoal.PREGNANT.name
        return waterGoalFor(g, pregnant)
    }

    enum class Kind(val id: String, val requestCode: Int, val notificationId: Int,
                    val defaultEvery: Int, val defaultStart: Int, val defaultEnd: Int, val repeats: Boolean) {
        WATER("water", 3101, 1021, 2, 9, 21, true),
        MOVE("move", 3102, 1022, 2, 10, 18, true),
        BED("bed", 3103, 1023, 0, 22, 22, false)
    }

    /** [everyHours] 1–3 for repeating reminders; [startHour]..[endHour] is the window (BED uses [startHour] as its time). */
    data class Setting(val on: Boolean, val everyHours: Int, val startHour: Int, val endHour: Int)

    fun default(k: Kind) = Setting(false, k.defaultEvery, k.defaultStart, k.defaultEnd)

    fun key(k: Kind) = stringPreferencesKey("selfcare_${k.id}")

    fun parse(raw: String?, k: Kind): Setting {
        val p = raw?.split("|")?.mapNotNull { it.toIntOrNull() } ?: return default(k)
        if (p.size != 4) return default(k)
        return Setting(p[0] == 1, p[1].coerceIn(1, 3), p[2].coerceIn(0, 23), p[3].coerceIn(0, 23))
    }

    fun encode(s: Setting) = "${if (s.on) 1 else 0}|${s.everyHours}|${s.startHour}|${s.endHour}"

    /** The next time this reminder should fire after [nowMs], or null when it's off. */
    fun nextAt(nowMs: Long, k: Kind, s: Setting): Long? {
        if (!s.on) return null
        val hours = if (!k.repeats) listOf(s.startHour)
            else (s.startHour..maxOf(s.startHour, s.endHour) step s.everyHours.coerceIn(1, 3)).toList()
        for (dayOffset in 0..1) for (h in hours) {
            val t = Calendar.getInstance().apply {
                timeInMillis = nowMs; add(Calendar.DAY_OF_YEAR, dayOffset)
                set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (t > nowMs + 30_000L) return t
        }
        return null
    }

    private fun pending(ctx: Context, k: Kind): PendingIntent = PendingIntent.getBroadcast(
        ctx, k.requestCode,
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE).putExtra("kind", k.id),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun arm(ctx: Context, k: Kind, s: Setting) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val at = nextAt(System.currentTimeMillis(), k, s)
        runCatching { if (at == null) am.cancel(pending(ctx, k)) else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx, k)) }
    }

    suspend fun settings(ctx: Context): Map<Kind, Setting> {
        val prefs = ctx.holyDataStore.data.first()
        return Kind.values().associateWith { parse(prefs[key(it)], it) }
    }

    suspend fun save(ctx: Context, k: Kind, s: Setting) {
        ctx.holyDataStore.edit { it[key(k)] = encode(s) }
        arm(ctx, k, s)
    }

    /** After a reboot, update or clock change. */
    suspend fun rearm(ctx: Context) = settings(ctx).forEach { (k, s) -> arm(ctx, k, s) }

    suspend fun fire(ctx: Context, id: String) {
        val k = Kind.values().firstOrNull { it.id == id } ?: return
        val s = settings(ctx)[k] ?: return
        if (!s.on) return
        // The next one is armed first, so a failure while posting never costs it.
        arm(ctx, k, s)
        try { post(ctx, k, ctx.holyDataStore.data.first().contentMode().isFaith) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { }
    }

    /** "I drank one" on the water reminder: one more glass today, and the notification says so. */
    suspend fun drank(ctx: Context) {
        BodyBasics.init(ctx)
        BodyBasics.addWater(ctx, 1)
        val glasses = BodyBasics.food.value[todayString()]?.water ?: 1
        val goal = waterGoal(ctx)
        notify(ctx, Kind.WATER, "💧 Nice! $glasses of $goal glasses today",
            if (glasses >= goal) "You reached today's goal. Well done." else "Keep it up. Another reminder will come later.", withAction = false)
    }

    private suspend fun post(ctx: Context, k: Kind, faith: Boolean) {
        when (k) {
            Kind.WATER -> {
                BodyBasics.init(ctx)
                val glasses = BodyBasics.food.value[todayString()]?.water ?: 0
                notify(ctx, k, "💧 Time for a glass of water", "$glasses of ${waterGoal(ctx)} glasses so far today.", withAction = true)
            }
            Kind.MOVE -> notify(ctx, k, "🚶 Stand up and move",
                "A minute of walking or stretching helps your back, your mood and your focus.", withAction = false)
            Kind.BED -> notify(ctx, k, "🌙 Time to wind down",
                if (faith) "Put the phone away, pray, and rest. \"He giveth his beloved sleep.\" Psalm 127:2"
                else "Put the phone away and give yourself a calm, early night.", withAction = false)
        }
    }

    private fun notify(ctx: Context, k: Kind, title: String, text: String, withAction: Boolean) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderChannels.createAll(ctx)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(ctx, k.requestCode + 50,
            Intent(ctx, com.holysteps.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", if (k == Kind.WATER) "food_water" else "my_reminders"), flags)
        val b = NotificationCompat.Builder(ctx, ReminderChannels.SELF_CARE)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title))
            .setContentText(com.holysteps.app.i18n.tr(text))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(text)))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(!withAction)
        if (withAction) {
            val drank = PendingIntent.getBroadcast(ctx, 3111, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_DRANK), flags)
            b.addAction(0, com.holysteps.app.i18n.tr("I drank one"), drank)
        }
        try { com.holysteps.app.data.TeenNotify.post(ctx, k.notificationId, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}
