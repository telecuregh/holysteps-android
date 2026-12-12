package com.holysteps.app.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.LocalDate

/**
 * Posts the step-milestone notifications ([StepMilestones]):
 *  - daily: one a day at most, today's message picked by the rotation rules (never the same message two days running,
 *    at most one mortality message every 3 days), first seen when the milestone is reached;
 *  - weekly: "over 8,200 a day this week", Sunday from 6 pm, once a week at most (adults);
 *  - the creativity line on the "Walk saved" notification after a walk of 1,000+ steps, once a week at most (everyone).
 * On its own channel with its own off switch (Profile › App › Reminders and routines, and the ladder's "Turn off
 * milestones"). Quiet from 10 pm to 6 am (the app's quiet hours); Teen Mode's notification rules apply through
 * [TeenNotify]. Uses the phone's own step count only: everything stays in this file on the phone, nothing is sent.
 *
 * Never at the same moment as a step or streak nudge ([DayNudges]): the milestone wins, and the nudge is held back.
 */
object StepMilestoneNotify {
    const val CHANNEL_ID = "step_milestones"
    private const val PREFS = "step_milestones"
    private const val K_ON = "enabled"
    private const val K_LAST_ID = "last_id"
    private const val K_LAST_DAY = "sent_day"
    private const val K_LAST_MORT = "last_mortality_day"
    private const val K_SENT_DAYS = "sent_days"
    private const val K_SENT_MS = "sent_ms"
    private const val K_WEEKLY_DAY = "weekly_day"
    private const val K_CREATIVE_DAY = "creative_day"
    private const val K_REACHED_DAY = "reached_day"
    private const val K_REACHED = "reached"

    /** A nudge within this long of a milestone counts as "the same moment". */
    const val MERGE_WINDOW_MS = 30 * 60_000L

    private val _enabled = MutableStateFlow(true)
    /** On by default; the person can turn it off. */
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    private val _reached = MutableStateFlow<Map<String, Long>>(emptyMap())
    /** Today's milestones reached on this phone: id to the time first seen (ms). For the ladder and the card. */
    val reachedToday: StateFlow<Map<String, Long>> = _reached.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        _enabled.value = p.getBoolean(K_ON, true)
        _reached.value = if (p.getString(K_REACHED_DAY, null) == todayString()) parseMap(p.getString(K_REACHED, null)).mapNotNull { (k, v) -> v.toLongOrNull()?.let { k to it } }.toMap() else emptyMap()
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        _enabled.value = on
        prefs(ctx).edit().putBoolean(K_ON, on).apply()
    }

    // ---- pure helpers (unit tested) ----

    internal fun parseMap(raw: String?): Map<String, String> = raw.orEmpty().split(",").mapNotNull {
        val i = it.indexOf('='); if (i > 0) it.substring(0, i) to it.substring(i + 1) else null
    }.toMap()

    internal fun serializeMap(m: Map<String, String>): String = m.entries.joinToString(",") { "${it.key}=${it.value}" }

    /** [old] plus every ladder row reached at [steps], first time kept. */
    internal fun markReached(old: Map<String, Long>, ladder: List<StepMilestones.Milestone>, steps: Int, nowMs: Long): Map<String, Long> {
        val out = old.toMutableMap()
        for (m in ladder) if (steps >= m.steps && m.id !in out) out[m.id] = nowMs
        return out
    }

    /** True when a nudge posted at [nudgeMs] and a milestone posted at [milestoneMs] fall at the same moment. */
    fun sameMoment(nudgeMs: Long?, milestoneMs: Long?): Boolean =
        nudgeMs != null && milestoneMs != null && kotlin.math.abs(nudgeMs - milestoneMs) <= MERGE_WINDOW_MS

    /** Quiet hours: the app's 10 pm to 6 am. */
    fun quiet(hour: Int): Boolean = TeenProfile.quietHour(hour)

    /** The last 7 days' step totals, oldest first, today ([todaySteps]) last. */
    internal fun lastSevenDays(history: Map<String, Int>, today: LocalDate, todaySteps: Int): List<Int> =
        (6 downTo 1).map { history[today.minusDays(it.toLong()).toString()] ?: 0 } + todaySteps

    private fun history(ctx: Context): StepMilestones.History {
        val p = prefs(ctx)
        return StepMilestones.History(p.getString(K_LAST_ID, null), p.getString(K_LAST_DAY, null), p.getString(K_LAST_MORT, null),
            parseMap(p.getString(K_SENT_DAYS, null)))
    }

    // ---- wiring ----

    /** The person, read from what's saved (for the background worker). */
    suspend fun personFromStore(ctx: Context): StepMilestones.Person {
        val p = ctx.holyDataStore.data.first()
        val age = CycleSigns.ageFrom(p[PrefKeys.BIRTH_YEAR] ?: 0, todayString())
        val female = when (p[PrefKeys.USER_GENDER]) { "FEMALE" -> true; "MALE" -> false; else -> null }
        return StepMilestones.Person(TeenMode.isTeen, age, female)
    }

    /** Today's steps the app has counted plus those the background worker has not handed over yet. */
    suspend fun stepsTodayFromStore(ctx: Context): Int {
        val p = ctx.holyDataStore.data.first()
        val today = todayString()
        val inApp = if (p[PrefKeys.LAST_STEP_DATE] == today) p[PrefKeys.TODAY_STEPS] ?: 0 else 0
        return inApp + (parseStepLedger(p[PrefKeys.BG_STEP_LEDGER] ?: "")[today] ?: 0)
    }

    /** The last 7 days from the saved step history, with today's [todaySteps]. */
    suspend fun weekFromStore(ctx: Context, todaySteps: Int): List<Int> =
        lastSevenDays(parseStepHistory(ctx.holyDataStore.data.first()[PrefKeys.STEP_HISTORY] ?: ""), LocalDate.now(), todaySteps)

    /** From the background worker and the step nudge: everything from the store. */
    suspend fun checkFromStore(ctx: Context) {
        val steps = stepsTodayFromStore(ctx)
        check(ctx, steps, personFromStore(ctx), weekFromStore(ctx, steps))
    }

    /** The time the last milestone notification was posted, or null. */
    fun lastPostedMs(ctx: Context): Long? = prefs(ctx).getLong(K_SENT_MS, 0L).takeIf { it > 0 }

    /**
     * Records what is reached and posts today's milestone notification, and the weekly one, when due. Returns true when
     * it posted.
     */
    @Synchronized
    fun check(ctx: Context, steps: Int, person: StepMilestones.Person, week: List<Int>? = null,
              nowMs: Long = System.currentTimeMillis(), hour: Int = java.time.LocalTime.now().hour): Boolean {
        val p = prefs(ctx)
        val today = todayString()
        val ladder = StepMilestones.ladder(person)
        val before = if (p.getString(K_REACHED_DAY, null) == today) parseMap(p.getString(K_REACHED, null)).mapNotNull { (k, v) -> v.toLongOrNull()?.let { k to it } }.toMap() else emptyMap()
        var after = markReached(before, ladder, steps, nowMs)
        if (week != null && !person.asTeen && StepMilestones.weeklyAverageReached(week) && StepMilestones.M8200_AVG !in after) after = after + (StepMilestones.M8200_AVG to nowMs)
        if (after != before || p.getString(K_REACHED_DAY, null) != today) {
            p.edit().putString(K_REACHED_DAY, today).putString(K_REACHED, serializeMap(after.mapValues { it.value.toString() })).apply()
        }
        _reached.value = after
        if (!p.getBoolean(K_ON, true) || quiet(hour)) return false
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return false

        val h = history(ctx)
        StepMilestones.pick(person, steps, today, h)?.let { msg ->
            val next = StepMilestones.record(h, msg, today)
            p.edit().putString(K_LAST_ID, next.lastId).putString(K_LAST_DAY, next.lastDay).putString(K_LAST_MORT, next.lastMortalityDay)
                .putString(K_SENT_DAYS, serializeMap(next.sentDays)).putLong(K_SENT_MS, nowMs).apply()
            val route = if (person.asTeen) "walk" else "step_milestone/${msg.milestone.id}"
            post(ctx, ReminderIds.STEP_MILESTONE, StepMilestones.title(msg.milestone.steps), StepMilestones.body(msg), route)
            // The milestone wins over a step or streak nudge shown at the same moment.
            DayNudges.yieldTo(ctx, nowMs)
            return true
        }
        // The weekly average, Sunday evening; never at the same moment as today's milestone (it waits for a later check).
        if (week != null && StepMilestones.weeklyDue(person, LocalDate.now(), hour, week, p.getString(K_WEEKLY_DAY, null)) &&
            !sameMoment(nowMs, lastPostedMs(ctx))) {
            p.edit().putString(K_WEEKLY_DAY, today).putLong(K_SENT_MS, nowMs).apply()
            post(ctx, ReminderIds.STEP_MILESTONE_WEEKLY, StepMilestones.WEEKLY_TITLE, StepMilestones.weeklyBody(), "step_milestone/${StepMilestones.M8200_AVG}")
            DayNudges.yieldTo(ctx, nowMs)
            return true
        }
        return false
    }

    /**
     * For the "Walk saved" notification: the creativity line (with its reference) after a walk of 1,000+ steps in one go,
     * at most once a week, for everyone including Teen Mode. Null when not due or milestones are off. Marks it sent.
     */
    fun creativityLine(ctx: Context, walkSteps: Int): String? {
        val p = prefs(ctx)
        val today = todayString()
        if (!p.getBoolean(K_ON, true) || !StepMilestones.creativityDue(walkSteps, today, p.getString(K_CREATIVE_DAY, null))) return null
        p.edit().putString(K_CREATIVE_DAY, today).apply()
        return tr(StepMilestones.CREATIVITY) + "\n" + StepMilestones.OPPEZZO.short
    }

    private fun post(ctx: Context, id: Int, titleEn: String, bodyEn: String, route: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, tr("Step milestones"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = tr("One note a day at most when you reach a step milestone, with the research behind it") })
        val open = PendingIntent.getActivity(ctx, id,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = tr(titleEn)
        // Each line on its own (the reference line stays as published).
        val body = bodyEn.split("\n").joinToString("\n") { tr(it) }
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(title).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(open).setAutoCancel(true).build()
        try { TeenNotify.post(ctx, id, n, TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
