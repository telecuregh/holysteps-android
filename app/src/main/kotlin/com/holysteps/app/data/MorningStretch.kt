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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * A 3-minute wake-up stretch offered the moment someone starts moving in the morning.
 *
 * Android's activity recognition (the low-power motion chip, already used for walk detection) wakes the app when
 * someone starts walking. The first time that happens in the morning after a long still night, one notification
 * comes: "Good morning. 3-minute wake-up stretch?" At most once a morning; ignored three mornings in a row, it
 * rests for a week. Nothing leaves the phone.
 */
object MorningStretch {
    const val ROUTINE_ID = "wake_stretch"
    const val ROUTE = "coach_routine/$ROUTINE_ID"
    const val CHANNEL_ID = "morning_stretch"
    private const val NOTIFY_ID = 1401
    private const val PREFS = "morning_stretch"

    /** The morning: from 4 am until 11 am. */
    const val FROM_HOUR = 4
    const val UNTIL_HOUR = 11
    /** Still for at least this long before = a night's sleep, not a walk to the kitchen at noon. */
    const val STILL_MS = 4 * 3_600_000L
    const val MAX_IGNORED = 3
    const val REST_DAYS = 7L

    data class Memory(
        val lastMoveMs: Long = 0L,
        val lastShownDay: String? = null,
        val lastOpenedDay: String? = null,
        val ignoredInARow: Int = 0,
        val restUntilDay: String? = null,
    )

    private val _enabled = MutableStateFlow(true)
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()
    private val _openedToday = MutableStateFlow(false)
    /** True once the stretch was opened this morning (Home stops offering it). */
    val openedToday: StateFlow<Boolean> = _openedToday.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        _enabled.value = p.getBoolean("enabled", true)
        _openedToday.value = p.getString("opened_day", null) == LocalDate.now().toString()
    }

    fun setEnabled(ctx: Context, on: Boolean) {
        _enabled.value = on
        prefs(ctx).edit().putBoolean("enabled", on).putInt("ignored", 0).remove("rest_until").apply()
    }

    private fun read(ctx: Context): Memory = prefs(ctx).let {
        Memory(it.getLong("last_move", 0L), it.getString("shown_day", null), it.getString("opened_day", null),
            it.getInt("ignored", 0), it.getString("rest_until", null))
    }

    // ---- pure logic (unit tested) ----

    /**
     * Whether starting to move at [atMs] should bring the stretch: in the morning, after a long still stretch
     * (or the first movement ever seen), not already offered today, and not resting after being ignored.
     */
    fun shouldOffer(atMs: Long, m: Memory, zone: ZoneId = ZoneId.systemDefault()): Boolean {
        val dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(atMs), zone)
        if (dt.hour < FROM_HOUR || dt.hour >= UNTIL_HOUR) return false
        val day = dt.toLocalDate().toString()
        if (m.lastShownDay == day || m.lastOpenedDay == day) return false
        if (m.restUntilDay != null && day < m.restUntilDay) return false
        return m.lastMoveMs == 0L || atMs - m.lastMoveMs >= STILL_MS
    }

    /** How the memory changes when the stretch is offered on [day]: an offer from yesterday never opened counts as ignored. */
    fun afterOffer(m: Memory, day: LocalDate): Memory {
        val prevIgnored = m.lastShownDay != null && m.lastShownDay != m.lastOpenedDay
        val ignored = if (prevIgnored) m.ignoredInARow + 1 else 0
        return if (ignored >= MAX_IGNORED)
            m.copy(lastShownDay = null, ignoredInARow = 0, restUntilDay = day.plusDays(REST_DAYS).toString())
        else m.copy(lastShownDay = day.toString(), ignoredInARow = ignored)
    }

    // ---- wiring ----

    /** Called with each batch of movement changes from activity recognition (in time order). */
    internal fun onTransitions(ctx: Context, events: List<TransitionEvent>) {
        if (events.isEmpty()) return
        val p = prefs(ctx)
        var m = read(ctx)
        val zone = ZoneId.systemDefault()
        var offer = false
        for (e in events) {
            val moving = e.kind != null
            if (moving && e.enter && e.kind?.onFoot == true && p.getBoolean("enabled", true) && !WalkLive.isRecording && shouldOffer(e.atMs, m, zone)) {
                val day = LocalDateTime.ofInstant(Instant.ofEpochMilli(e.atMs), zone).toLocalDate()
                // A long rest is about to begin: don't show today, just remember.
                val next = afterOffer(m, day)
                offer = next.restUntilDay == m.restUntilDay || next.restUntilDay == null
                m = next
            }
            if (moving) m = m.copy(lastMoveMs = maxOf(m.lastMoveMs, e.atMs))
        }
        p.edit().putLong("last_move", m.lastMoveMs).putString("shown_day", m.lastShownDay)
            .putInt("ignored", m.ignoredInARow).putString("rest_until", m.restUntilDay).apply()
        if (offer) post(ctx)
        // Up and moving after the night: lift a bedtime Do Not Disturb.
        if (events.any { it.kind != null && it.enter }) BedtimeDnd.onMorning(ctx)
    }

    /** The stretch screen was opened: counts as taken up (resets the ignore count). */
    fun opened(ctx: Context) {
        val today = LocalDate.now().toString()
        _openedToday.value = true
        prefs(ctx).edit().putString("opened_day", today).putInt("ignored", 0).apply()
        NotificationManagerCompat.from(ctx).cancel(NOTIFY_ID)
    }

    fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Morning stretch"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "A 3-minute wake-up stretch when you start moving in the morning" }
        )
    }

    private fun post(ctx: Context) {
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        createChannel(ctx)
        val open = PendingIntent.getActivity(
            ctx, NOTIFY_ID,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", ROUTE)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("Good morning"))
            .setContentText(com.holysteps.app.i18n.tr("A 3-minute wake-up stretch? Tap to begin."))
            .setContentIntent(open)
            .addAction(0, com.holysteps.app.i18n.tr("Begin"), open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(90 * 60_000L)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, NOTIFY_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
