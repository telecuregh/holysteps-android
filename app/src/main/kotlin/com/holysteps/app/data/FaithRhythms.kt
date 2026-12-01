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
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/** Prayer list rotation: one or two people from the list each day, so no one gets forgotten. */
object PrayerRotation {
    /**
     * Today's names: unanswered requests, the least-prayed-for first, rotating by day so everyone comes up in turn.
     * Same answer all day; a short list shows one a day, a longer one two.
     */
    fun forToday(list: List<PrayerRequest>, epochDay: Long): List<PrayerRequest> {
        val open = list.filter { !it.answered }.sortedWith(compareBy<PrayerRequest> { it.createdMs }.thenBy { it.id })
        if (open.isEmpty()) return emptyList()
        val n = if (open.size >= 4) 2 else 1
        val start = ((epochDay * n) % open.size).toInt()
        return (0 until n).map { open[(start + it) % open.size] }.distinctBy { it.id }
    }
}

/**
 * Verse review timing: memorized verses come back for a short review, spaced further apart each time they're
 * remembered (1, 3, 7, 14, 30, 60 days) and sooner again when not. Kept on the phone.
 */
object VerseReview {
    private const val PREFS = "verse_review"
    val STEPS = intArrayOf(1, 3, 7, 14, 30, 60)

    /** level = index into [STEPS]; due = the day it's next due. */
    data class Card(val verseId: String, val level: Int, val due: String)

    private val _cards = MutableStateFlow<Map<String, Card>>(emptyMap())
    val cards: StateFlow<Map<String, Card>> = _cards.asStateFlow()
    private var ctx: Context? = null

    fun init(context: Context) {
        if (ctx != null) return
        ctx = context.applicationContext
        _cards.value = parse(prefs()?.getString("cards", null))
    }

    private fun prefs() = ctx?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ---- pure ----
    /** Newly memorized verses enter the schedule, due tomorrow; verses no longer memorized drop out. */
    fun sync(cards: Map<String, Card>, memorized: Set<String>, today: LocalDate): Map<String, Card> =
        memorized.associateWith { id -> cards[id] ?: Card(id, 0, today.plusDays(1).toString()) }

    fun due(cards: Map<String, Card>, today: LocalDate): Card? =
        cards.values.filter { !LocalDate.parse(it.due).isAfter(today) }.minWithOrNull(compareBy({ it.due }, { it.verseId }))

    fun answer(c: Card, remembered: Boolean, today: LocalDate): Card {
        val level = if (remembered) minOf(c.level + 1, STEPS.size - 1) else 0
        return c.copy(level = level, due = today.plusDays(STEPS[level].toLong()).toString())
    }

    fun serialize(m: Map<String, Card>) = m.values.joinToString(";") { "${it.verseId},${it.level},${it.due}" }
    fun parse(raw: String?): Map<String, Card> = raw.orEmpty().split(";").mapNotNull { e ->
        val p = e.split(","); if (p.size != 3) return@mapNotNull null
        val lv = p[1].toIntOrNull()?.coerceIn(0, STEPS.size - 1) ?: return@mapNotNull null
        runCatching { LocalDate.parse(p[2]) }.getOrNull() ?: return@mapNotNull null
        Card(p[0], lv, p[2])
    }.associateBy { it.verseId }

    // ---- wiring ----
    fun syncWith(memorized: Set<String>) {
        val next = sync(_cards.value, memorized, LocalDate.now())
        if (next != _cards.value) save(next)
    }

    fun record(verseId: String, remembered: Boolean) {
        val c = _cards.value[verseId] ?: return
        save(_cards.value + (verseId to answer(c, remembered, LocalDate.now())))
    }

    private fun save(m: Map<String, Card>) { _cards.value = m; prefs()?.edit()?.putString("cards", serialize(m))?.apply() }
}

/**
 * Sunday reflection: the weekly report arrives by itself on Sunday evening (or at the time the person usually
 * opens it on a Sunday), with the one most useful line from their week.
 */
object SundayReflection {
    private const val PREFS = "sunday_reflection"
    private const val WORK = "sunday_reflection"
    private const val CHANNEL_ID = "weekly_reflection"
    private const val NOTIFY_ID = 1601

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) { _enabled.value = prefs(ctx).getBoolean("enabled", true) }

    fun setEnabled(ctx: Context, on: Boolean) {
        _enabled.value = on; prefs(ctx).edit().putBoolean("enabled", on).apply(); schedule(ctx)
    }

    /** Pure: the next Sunday at [minute] after [now]. */
    fun nextSunday(now: LocalDateTime, minute: Int): LocalDateTime {
        var d = now.toLocalDate()
        while (d.dayOfWeek != DayOfWeek.SUNDAY) d = d.plusDays(1)
        var at = d.atStartOfDay().plusMinutes(minute.toLong())
        if (!at.isAfter(now)) at = at.plusDays(7)
        return at
    }

    /** The line to send, kept fresh by the app: the strongest "what helps you" finding, else the focus. */
    fun remember(ctx: Context, report: WeeklyReport.Report) {
        if (!report.hasEnough) { prefs(ctx).edit().remove("line").apply(); return }
        val line = report.helps.firstOrNull() ?: report.focus
        prefs(ctx).edit().putString("line", LocalCrypto.sealString(line)).apply()
    }

    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        if (!prefs(ctx).getBoolean("enabled", true)) { wm.cancelUniqueWork(WORK); return }
        Habits.init(ctx)
        val usual = Habits.usualDayMinute(Habits.uses.value.filter {
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it.atMs), java.time.ZoneId.systemDefault()).dayOfWeek == DayOfWeek.SUNDAY
        }, "route:weekly_report", System.currentTimeMillis())
        val at = nextSunday(now, (usual ?: (18 * 60 + 30)).coerceIn(12 * 60, 20 * 60 + 30))
        wm.enqueueUniqueWork(WORK, ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<SundayReflectionWorker>()
            .setInitialDelay(java.time.Duration.between(now, at).toMillis(), TimeUnit.MILLISECONDS).build())
    }

    internal fun fire(ctx: Context) {
        val p = prefs(ctx)
        val today = LocalDate.now().toString()
        if (!p.getBoolean("enabled", true) || p.getString("sent", null) == today) return
        val line = LocalCrypto.openString(p.getString("line", null)) ?: return             // not enough this week to say something true
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Weekly reflection"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "Your week in one line, on Sunday" })
        val open = PendingIntent.getActivity(ctx, NOTIFY_ID,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", "weekly_report")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification).setContentTitle(com.holysteps.app.i18n.tr("Your week"))
            .setContentText(com.holysteps.app.i18n.tr(line)).setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(line)))
            .setContentIntent(open).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(ctx).notify(NOTIFY_ID, n) } catch (_: SecurityException) { }
        p.edit().putString("sent", today).apply()
    }
}

class SundayReflectionWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        SundayReflection.fire(applicationContext)
        SundayReflection.schedule(applicationContext, LocalDateTime.now().plusMinutes(5))
        return Result.success()
    }
}
