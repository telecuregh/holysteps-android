package com.holysteps.app.data

import kotlinx.coroutines.flow.first
import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar

/**
 * The sermon is weekly: a new one each week, on the day the person picks (Sunday unless they choose another). It stays
 * available all week, and a reminder comes on their sermon day. Pure week math is in [SermonWeekLogic] for tests.
 */
object SermonWeekLogic {
    /** ISO day of the week for an epoch day: 1 = Monday … 7 = Sunday (1970-01-01 was a Thursday). */
    fun dayOfWeek(epochDay: Int): Int = Math.floorMod(epochDay + 3, 7) + 1

    /** The epoch day this sermon week began: the latest [sermonDay] on or before [epochDay]. */
    fun weekStart(epochDay: Int, sermonDay: Int): Int = epochDay - Math.floorMod(dayOfWeek(epochDay) - sermonDay, 7)

    /** Which sermon this week is: everyone with the same sermon day hears the same one. */
    fun index(epochDay: Int, sermonDay: Int, count: Int): Int = Math.floorMod(Math.floorDiv(weekStart(epochDay, sermonDay), 7), count)

    fun isSermonDay(epochDay: Int, sermonDay: Int): Boolean = dayOfWeek(epochDay) == sermonDay

    /** Days until the next new sermon (0 when today is the sermon day). */
    fun daysUntil(epochDay: Int, sermonDay: Int): Int = Math.floorMod(sermonDay - dayOfWeek(epochDay), 7)

    /** The week the Through the Bible series began (Monday, Nov 16, 2026): Genesis that week, then one book a week. */
    const val BIBLE_SERIES_START = 20773

    /** How many book sermons are out by [epochDay]: one more each week on the person's sermon day, up to [total]. */
    fun booksReleased(epochDay: Int, sermonDay: Int, total: Int): Int =
        (Math.floorDiv(weekStart(epochDay, sermonDay) - weekStart(BIBLE_SERIES_START, sermonDay), 7) + 1).coerceIn(1, total)

    val DAY_NAMES = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    fun dayName(isoDay: Int): String = DAY_NAMES[(isoDay - 1).coerceIn(0, 6)]
}

object SermonWeek {
    const val PREFS = "sermon_prefs"          // included in the encrypted backup
    const val ACTION = "com.holysteps.app.alarm.SERMON"
    private const val K_DAY = "day"
    private const val K_REMIND = "remind"
    private const val CHANNEL = "sermons"
    private const val NOTIFICATION_ID = 1016
    const val REMIND_HOUR = 9

    data class Settings(val day: Int = 7, val remind: Boolean = true)

    private val _settings = MutableStateFlow<Settings?>(null)
    val settings: StateFlow<Settings?> = _settings.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(ctx: Context): Settings = _settings.value ?: prefs(ctx).let {
        Settings(it.getInt(K_DAY, 7).coerceIn(1, 7), it.getBoolean(K_REMIND, true))
    }.also { _settings.value = it }

    fun save(ctx: Context, s: Settings) {
        prefs(ctx).edit().putInt(K_DAY, s.day.coerceIn(1, 7)).putBoolean(K_REMIND, s.remind).apply()
        _settings.value = s
        schedule(ctx)
    }

    /** This week's sermon for this person. */
    fun current(ctx: Context, epochDay: Int = todayEpochDay(), paid: Boolean? = null): SanctuaryJourney {
        Sermons.ensureLoaded(ctx)
        // Everyone hears Joel: one book of his Through-the-Bible series a week, Genesis to Revelation (free listeners
        // too). The last known plan is still kept for the reminder, which runs without the app open.
        val p = prefs(ctx)
        if (paid != null && p.getBoolean(K_PAID, true) != paid) p.edit().putBoolean(K_PAID, paid).apply()
        val list = BibleSermons.BOOKS
        val i = (SermonWeekLogic.booksReleased(epochDay, load(ctx).day, list.size) - 1).coerceIn(0, list.size - 1)
        return Sermons.resolve(list[i])
    }
    private const val K_PAID = "paid"

    private fun pending(ctx: Context) = PendingIntent.getBroadcast(ctx, 3007, Intent(ctx, ReminderReceiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** The next reminder: the sermon day at 9 AM (today if it's that day and still before 9). */
    fun schedule(ctx: Context) {
        val app = ctx.applicationContext
        val am = app.getSystemService(AlarmManager::class.java) ?: return
        val s = load(app)
        if (!s.remind) { runCatching { am.cancel(pending(app)) }; return }
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, REMIND_HOUR); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        // Calendar: Sunday = 1 … Saturday = 7; ISO: Monday = 1 … Sunday = 7.
        val wanted = if (s.day == 7) Calendar.SUNDAY else s.day + 1
        while (cal.get(Calendar.DAY_OF_WEEK) != wanted || cal.timeInMillis <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_MONTH, 1)
        runCatching { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending(app)) }
    }

    suspend fun fire(ctx: Context) {
        val app = ctx.applicationContext
        val s = load(app)
        schedule(app)                                                     // next week's
        if (!s.remind || !SermonWeekLogic.isSermonDay(todayEpochDay(), s.day)) return
        // Sermons are Faith content: nothing in Wellness mode.
        if (!runCatching { app.holyDataStore.data.first().contentMode().isFaith }.getOrDefault(true)) return
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= 26) app.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Weekly sermon"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = com.holysteps.app.i18n.tr("A reminder on the day your new sermon is ready") })
        val sermon = current(app)
        val open = PendingIntent.getActivity(app, NOTIFICATION_ID, Intent(app, com.holysteps.app.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", "sanctuary/${sermon.id}"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(app, CHANNEL)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr("This week's sermon is ready 🎙️"))
            .setContentText(com.holysteps.app.i18n.tr(sermon.title) + " · " + sermon.minutesLabel)
            .setContentIntent(open).setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(app, NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
    }
}
