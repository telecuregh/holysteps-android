package com.holysteps.app.data

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.TimeZone

// ─── What the narrator says ──────────────────────────────────────────────────────────────────────

/** How the narrator wakes the person. Prayer and Scripture are Faith-mode only; Calm is the Wellness counterpart. */
enum class WakeStyle(val label: String, val emoji: String, val blurb: String, val faithOnly: Boolean = false, val wellnessOnly: Boolean = false) {
    PRAYER("Morning prayer", "🙏", "The narrator prays over your day with you", faithOnly = true),
    SCRIPTURE("Scripture", "📖", "A verse read aloud, with a word for today", faithOnly = true),
    MOTIVATION("Motivation", "🔥", "A short pep talk to get you up and moving"),
    CALM("Calm start", "🌿", "A slow, mindful wake-up", wellnessOnly = true),
    ROTATE("Surprise me", "✨", "A different style each morning");

    fun availableIn(faith: Boolean) = if (faith) !wellnessOnly else !faithOnly

    companion object {
        fun forMode(faith: Boolean) = values().filter { it.availableIn(faith) }
        fun parse(name: String?, faith: Boolean): WakeStyle {
            val s = values().firstOrNull { it.name == name } ?: (if (faith) PRAYER else MOTIVATION)
            return if (s.availableIn(faith)) s else if (faith) PRAYER else MOTIVATION
        }
    }
}

/**
 * Every wake-up the narrator can read. Each one is a few short lines, recorded line by line in the "wake"
 * voice pack (see VoiceManifestTest), so they play offline at dawn. Scripture is quoted from the KJV.
 */
object WakeScripts {
    const val PACK_ID = "wake"

    val PRAYER: List<List<String>> = listOf(
        listOf("Good morning. Let's begin this day with the Lord.", "Father, thank You for waking me up and for the breath in my lungs.", "Your mercies are new this morning, and I receive them.", "Guide my steps, guard my words, and help me love the people I meet today.", "In Jesus' name, amen."),
        listOf("Rise and shine. Let's pray together before the day begins.", "Lord, before the noise of the day, I give You the first moment.", "Give me strength for what is ahead, and peace for what I cannot control.", "Let my work today honor You.", "Amen."),
        listOf("Good morning, child of God.", "Lord, this is the day You have made. I will rejoice and be glad in it.", "Fill me with Your Spirit, so I walk in patience, kindness and joy.", "Where I am weak, be my strength.", "In Jesus' name, amen."),
        listOf("It's a new morning. Let's start it with prayer.", "Father, I lay my plans before You. Order my steps.", "Help me hear Your voice above every other voice today.", "Keep my family safe and draw them close to You.", "Amen."),
        listOf("Good morning. Take a slow breath, and let's pray.", "Lord, I thank You for rest through the night and for a fresh start.", "Calm every worry I woke up with. I trust You with all of it.", "Make me a blessing to someone today.", "In Jesus' name, amen."),
        listOf("Wake up, and greet the Lord with me.", "Jesus, You are my shepherd. I lack nothing I truly need.", "Lead me beside still waters, even on a busy day.", "Restore my soul and keep me close to You.", "Amen."),
        listOf("Good morning. Before your feet touch the floor, let's pray.", "Lord, I surrender this day to You, the meetings, the errands, and the quiet moments.", "Give me wisdom when I must choose, and grace when I must forgive.", "Let Your joy be my strength.", "In Jesus' name, amen."),
        listOf("A new day is here. Let's give it to God.", "Father, thank You that nothing today will surprise You.", "Protect my mind from fear, and my heart from bitterness.", "Help me take care of the body You gave me.", "Amen."),
        listOf("Good morning. Let's pray for the day ahead.", "Lord, open my eyes to the good You have placed in front of me.", "Give me courage to do the hard thing, and humility to ask for help.", "Let everything I do today be done in love.", "In Jesus' name, amen."),
        listOf("Rise up. Your Father is with you this morning.", "God, I am grateful for this life, and for Your love that never lets go.", "Strengthen my faith, steady my steps, and lift my eyes to You.", "I am ready for today, because You go before me.", "Amen."),
        listOf("Good morning. Let's open this day with God.", "Lord, thank You for keeping me through the night.", "Give me a clear mind, a kind heart, and steady hands for today's work.", "Let everything I do today point back to You.", "Amen."),
        listOf("Wake up, beloved. Let's pray.", "Father, I don't know everything today will bring, but You do.", "Go before me, walk beside me, and stand behind me.", "Help me trust You with what I can't see.", "In Jesus' name, amen."),
        listOf("Good morning. Breathe in, and let's talk to God.", "Lord, fill this house with Your peace today.", "Bless everyone who lives here, and everyone we'll meet.", "Make us patient with each other and quick to forgive.", "Amen."),
        listOf("It's morning. Let's begin with thanks.", "Thank You, Lord, for a new day I didn't earn and couldn't make.", "Help me use it well, and not waste it on worry.", "Show me one person I can encourage today.", "Amen."),
        listOf("Rise and pray with me.", "Jesus, You are the light of the world. Shine through me today.", "Where there's darkness in my thoughts, bring light. Where there's fear, bring courage.", "Keep my eyes on You.", "In Your name, amen."),
        listOf("Good morning, friend. Before anything else, let's pray.", "Lord, I give You my body, my mind, my time and my words today.", "Use them for good.", "Thank You that Your love for me doesn't depend on how this day goes.", "Amen."),
    )

    val SCRIPTURE: List<List<String>> = listOf(
        listOf("Good morning. Here is your word for today.", "It is of the LORD's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness.", "Lamentations, chapter three.", "Whatever yesterday held, this morning is new. Get up and walk in it."),
        listOf("Good morning. Listen to this.", "This is the day which the LORD hath made; we will rejoice and be glad in it.", "Psalm one hundred eighteen.", "You have been given this day on purpose. Make it count."),
        listOf("Rise and shine. Here is today's verse.", "They that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary.", "Isaiah forty.", "If you feel tired, borrow His strength. It doesn't run out."),
        listOf("Good morning. A word to carry with you.", "Trust in the LORD with all thine heart; and lean not unto thine own understanding.", "Proverbs three.", "You don't have to figure it all out before breakfast. Trust Him with it."),
        listOf("Wake up. Here is your verse.", "I can do all things through Christ which strengtheneth me.", "Philippians four.", "Whatever is waiting for you today, you will not face it alone."),
        listOf("Good morning. Hear this.", "Be strong and of a good courage; be not afraid, for the LORD thy God is with thee whithersoever thou goest.", "Joshua one.", "Everywhere you go today, He is already there."),
        listOf("Good morning. Today's word.", "My voice shalt thou hear in the morning, O LORD; in the morning will I direct my prayer unto thee, and will look up.", "Psalm five.", "Start this morning by looking up. He hears you."),
        listOf("Rise up. A verse for your morning.", "Come unto me, all ye that labour and are heavy laden, and I will give you rest.", "Matthew eleven.", "If you woke up heavy, hand it to Him before you get going."),
        listOf("Good morning. Here is your scripture.", "Cast thy burden upon the LORD, and he shall sustain thee.", "Psalm fifty five.", "Let Him carry what is too heavy for you today."),
        listOf("Good morning. Take this with you today.", "The LORD is my light and my salvation; whom shall I fear?", "Psalm twenty seven.", "Walk into today with your head up. You are not afraid."),
        listOf("Good morning. Here is your word for today.", "Trust in the LORD with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths.", "Proverbs three.", "You don't have to figure everything out today. Trust Him with the path."),
        listOf("Rise and shine. Listen to this.", "Be strong and of a good courage; be not afraid, neither be thou dismayed: for the LORD thy God is with thee whithersoever thou goest.", "Joshua one.", "Wherever you go today, you won't go alone."),
        listOf("Good morning. Here is today's verse.", "The LORD is my shepherd; I shall not want.", "Psalm twenty-three.", "Whatever you need today, He knows it already."),
        listOf("Wake up and hear this.", "I can do all things through Christ which strengtheneth me.", "Philippians four.", "Whatever's in front of you today, you have the strength you need."),
        listOf("Good morning. Your word for today.", "Cast thy burden upon the LORD, and he shall sustain thee.", "Psalm fifty-five.", "Put down the heavy thing before you even get out of bed."),
        listOf("Rise up. Here is today's word.", "Weeping may endure for a night, but joy cometh in the morning.", "Psalm thirty.", "Whatever last night felt like, this is the morning. Let joy find you."),
    )

    val MOTIVATION: List<List<String>> = listOf(
        listOf("Good morning! It's time to get up.", "You don't need to feel ready. You just need to start.", "Sit up, put your feet on the floor, and take one deep breath.", "Small steps today build the life you want. Let's go."),
        listOf("Rise and shine! A brand new day is waiting.", "Yesterday is done. Today is a clean page.", "Pick one thing that matters most, and give it your best.", "You've got this."),
        listOf("Wake up, champion.", "The hardest part of the day is the first minute. You're already doing it.", "Stretch, drink some water, and let the light in.", "Momentum starts now."),
        listOf("Good morning! Time to move.", "Every great day starts with a simple choice to get up.", "Your goals don't need perfect conditions. They need you, showing up.", "Up you get. Let's make today a good one."),
        listOf("Hey, it's morning. Let's do this.", "You are stronger than the snooze button.", "Think of one person you'll help today, and one step you'll take for yourself.", "Now get up and go meet your day."),
        listOf("Good morning! Open your eyes and take a big breath.", "Discipline is just remembering what you want most.", "Get moving, even for five minutes. Your body will thank you.", "Today is yours."),
        listOf("Rise up! The day is starting with or without you.", "Let's make it with you.", "Make your bed, wash your face, and win the first small battle of the day.", "Wins stack up. Start stacking."),
        listOf("Good morning! You made it to a new day.", "Progress, not perfection. That's the goal today.", "Do the thing you've been putting off, even just a little.", "Let's get after it."),
        listOf("Wake up. Today is a gift.", "Don't count the days. Make the days count.", "Breathe in, roll your shoulders back, and stand up tall.", "Go be great."),
        listOf("Good morning! It's go time.", "You've been through hard days before, and you came out stronger.", "Whatever today brings, you can handle it one step at a time.", "Up and at it."),
        listOf("Good morning! Up you get.", "Today is a chance to do one thing better than yesterday.", "Not everything. Just one thing.", "Find it, and go after it."),
        listOf("Rise and shine! The day is waiting for you.", "Open the curtains and let the light hit your face.", "Your body wakes up faster when it sees the sun.", "Let's go."),
        listOf("Wake up, friend.", "You made it through every hard day so far.", "Today is just one more you'll get through.", "And maybe this one will surprise you."),
        listOf("Good morning! Time to move.", "Drink a glass of water before anything else.", "Then stretch tall, and take three deep breaths.", "You're ready."),
        listOf("Up and at it!", "Discipline is remembering what you want most.", "Remember it now, and take the first small step.", "Momentum will do the rest."),
        listOf("Good morning, superstar.", "Somebody out there is glad you exist. Probably more than one somebody.", "Go be the kind of person who makes their day better.", "Let's go."),
    )

    val CALM: List<List<String>> = listOf(
        listOf("Good morning. There's no rush.", "Take a slow breath in, and let it out gently.", "Notice the light in the room, and the weight of your body resting.", "When you're ready, sit up slowly and greet the day."),
        listOf("Good morning. Let's wake up gently.", "Breathe in through your nose, and out through your mouth.", "Wiggle your fingers and toes, and stretch whatever feels tight.", "Today can be steady and kind. Start with yourself."),
        listOf("Good morning. You slept, and now a new day begins.", "Before you reach for your phone, take three quiet breaths.", "Set one simple intention for today.", "Then rise, softly and on purpose."),
        listOf("Good morning. Let the day come to you.", "Roll your shoulders, loosen your jaw, and breathe.", "You don't have to do everything today. Just the next good thing.", "Whenever you're ready, get up and begin."),
        listOf("Good morning. Notice how you feel, without judging it.", "Breathe in calm, and breathe out tension.", "A glass of water and some daylight will help you wake.", "Have a gentle, good day."),
        listOf("Good morning. Welcome to a fresh start.", "Think of one thing you're grateful for this morning.", "Hold it for a moment, and let it warm you.", "Now let's get up and carry that feeling into the day."),
        listOf("Good morning. Slowly come back to the room.", "Breathe in for four, and out for six.", "Again. In for four, and out for six.", "You're awake, and you're ready."),
        listOf("Good morning. Today is a new page.", "Let go of anything from yesterday that you don't need to carry.", "Stretch your arms up high, and let them fall.", "Rise gently, and go well."),
        listOf("Good morning. Take your time.", "Before you move, notice three slow breaths.", "Feel the warmth of the blanket and the weight of your body.", "Then rise, slowly, when you're ready."),
        listOf("Good morning. The day can wait a moment.", "Stretch your arms above your head, and point your toes.", "Let your body wake up at its own pace.", "Today, try to move a little slower than usual."),
        listOf("Good morning. Welcome back.", "You rested, and your body did its quiet work through the night.", "Thank it with a long, gentle stretch.", "Then sit up, and begin."),
        listOf("Good morning. Let's start softly.", "Breathe in, and imagine fresh air filling you up.", "Breathe out, and let the last of sleep drift away.", "Begin the day kindly."),
        listOf("Good morning. Notice the quiet.", "There's no rush yet. The world can wait one more minute.", "Pick one thing you're looking forward to today.", "Hold onto it as you get up."),
        listOf("Good morning. You're here, and that's enough.", "Drink some water and open a window if you can.", "Let the morning light in.", "Take today one step at a time."),
    )

    private val ROTATION_FAITH = listOf(WakeStyle.PRAYER, WakeStyle.SCRIPTURE, WakeStyle.MOTIVATION)
    private val ROTATION_WELLNESS = listOf(WakeStyle.MOTIVATION, WakeStyle.CALM)

    private fun library(style: WakeStyle) = when (style) {
        WakeStyle.PRAYER -> PRAYER
        WakeStyle.SCRIPTURE -> SCRIPTURE
        WakeStyle.MOTIVATION -> MOTIVATION
        WakeStyle.CALM, WakeStyle.ROTATE -> CALM
    }

    /** The style actually used this morning (resolves "Surprise me"). */
    fun styleFor(style: WakeStyle, faith: Boolean, epochDay: Int): WakeStyle {
        val s = WakeStyle.parse(style.name, faith)
        if (s != WakeStyle.ROTATE) return s
        val r = if (faith) ROTATION_FAITH else ROTATION_WELLNESS
        return r[Math.floorMod(epochDay, r.size)]
    }

    /** This morning's lines for [style]; each day moves to the next script. */
    fun linesFor(style: WakeStyle, faith: Boolean, epochDay: Int): Pair<WakeStyle, List<String>> {
        val s = styleFor(style, faith, epochDay)
        val lib = library(s)
        return s to lib[Math.floorMod(epochDay, lib.size)]
    }

    /** Every line, for the voice pack. */
    fun allLines(): List<String> = (PRAYER + SCRIPTURE + MOTIVATION + CALM).flatten().distinct()
}

// ─── Settings ────────────────────────────────────────────────────────────────────────────────────

data class WakeAlarmSettings(
    val enabled: Boolean = false,
    val hour: Int = 6,
    val minute: Int = 30,
    /** Calendar.SUNDAY (1) .. Calendar.SATURDAY (7). Empty means every day. */
    val days: Set<Int> = (1..7).toSet(),
    val style: WakeStyle = WakeStyle.PRAYER,
    /** Ring the alarm tone after the narrator finishes, until the person gets up. Off = voice only. */
    val ringAfter: Boolean = true,
    val snoozeMinutes: Int = 9,
) {
    val timeLabel: String get() {
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        return "%d:%02d %s".format(h12, minute, if (hour < 12) "AM" else "PM")
    }
    val daysLabel: String get() = when {
        days.size == 7 || days.isEmpty() -> "Every day"
        days == setOf(2, 3, 4, 5, 6) -> "Weekdays"
        days == setOf(1, 7) -> "Weekends"
        else -> listOf(1 to "Sun", 2 to "Mon", 3 to "Tue", 4 to "Wed", 5 to "Thu", 6 to "Fri", 7 to "Sat")
            .filter { it.first in days }.joinToString(", ") { it.second }
    }
}

object WakeAlarmStore {
    private val ON = booleanPreferencesKey("wake_alarm_on")
    private val HOUR = intPreferencesKey("wake_alarm_hour")
    private val MINUTE = intPreferencesKey("wake_alarm_minute")
    private val DAYS = stringPreferencesKey("wake_alarm_days")
    private val STYLE = stringPreferencesKey("wake_alarm_style")
    private val RING = booleanPreferencesKey("wake_alarm_ring_after")
    private val SNOOZE = intPreferencesKey("wake_alarm_snooze_min")
    internal val SNOOZE_UNTIL = longPreferencesKey("wake_alarm_snooze_until")

    fun from(p: Preferences): WakeAlarmSettings {
        val faith = p.contentMode().isFaith
        return WakeAlarmSettings(
            enabled = p[ON] ?: false,
            hour = (p[HOUR] ?: 6).coerceIn(0, 23),
            minute = (p[MINUTE] ?: 30).coerceIn(0, 59),
            days = (p[DAYS] ?: "1234567").mapNotNull { it.digitToIntOrNull() }.filter { it in 1..7 }.toSet(),
            style = WakeStyle.parse(p[STYLE], faith),
            ringAfter = p[RING] ?: true,
            snoozeMinutes = (p[SNOOZE] ?: 9).coerceIn(1, 30),
        )
    }

    fun flow(ctx: Context): Flow<WakeAlarmSettings> = ctx.holyDataStore.data.map { from(it) }
    suspend fun read(ctx: Context): WakeAlarmSettings = from(ctx.holyDataStore.data.first())

    /** Saves and re-arms (or cancels) the alarm. */
    suspend fun save(ctx: Context, s: WakeAlarmSettings) {
        DirectBoot.mirrorWake(ctx, s)
        ctx.holyDataStore.edit { p ->
            p[ON] = s.enabled
            p[HOUR] = s.hour
            p[MINUTE] = s.minute
            p[DAYS] = s.days.sorted().joinToString("")
            p[STYLE] = s.style.name
            p[RING] = s.ringAfter
            p[SNOOZE] = s.snoozeMinutes
        }
        WakeAlarm.schedule(ctx, s)
    }
}

/**
 * The next moment [hour]:[minute] falls on one of [days] (Calendar day-of-week numbers) strictly after [nowMs].
 * Empty [days] means every day. Daylight-saving shifts are handled by Calendar.
 */
internal fun nextWakeMillis(nowMs: Long, hour: Int, minute: Int, days: Set<Int>, zone: TimeZone = TimeZone.getDefault()): Long {
    val now = Calendar.getInstance(zone).apply { timeInMillis = nowMs }
    val c = (now.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }
    repeat(8) {
        if (c.after(now) && (days.isEmpty() || c.get(Calendar.DAY_OF_WEEK) in days)) return c.timeInMillis
        c.add(Calendar.DAY_OF_YEAR, 1)
        c.set(Calendar.HOUR_OF_DAY, hour); c.set(Calendar.MINUTE, minute)
    }
    return c.timeInMillis
}

// ─── Scheduling ──────────────────────────────────────────────────────────────────────────────────

object WakeAlarm {
    const val ACTION_FIRE = "com.holysteps.app.wake.FIRE"
    const val ACTION_SNOOZE_FIRE = "com.holysteps.app.wake.SNOOZE_FIRE"
    const val CHANNEL = "wake_alarm_v1"
    const val CHANNEL_RING = "wake_alarm_ring_v1"
    const val NOTIFICATION_ID = 1201
    private const val REQ_DAILY = 3201
    private const val REQ_SNOOZE = 3202
    private const val REQ_SHOW = 3203

    private fun pending(ctx: Context, action: String, req: Int): PendingIntent =
        PendingIntent.getBroadcast(
            ctx, req, Intent(ctx, WakeAlarmReceiver::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    /** The alarm-clock icon in the status bar opens the alarm settings. */
    private fun showIntent(ctx: Context): PendingIntent {
        val launch = (ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
            ?: Intent().setClassName(ctx, "com.holysteps.app.MainActivity"))
            .putExtra("open_route", "wake_alarm").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        return PendingIntent.getActivity(ctx, REQ_SHOW, launch, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** Exact alarms need the "Alarms & reminders" permission on Android 12+ (off by default on 14+). */
    fun canExact(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return false
        return am.canScheduleExactAlarms()
    }

    /** Whether the alarm may open over the lock screen (Android 14+ asks the person). */
    fun canFullScreen(ctx: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        return ctx.getSystemService(NotificationManager::class.java)?.canUseFullScreenIntent() ?: false
    }

    private fun arm(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            if (canExact(ctx)) am.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(ctx)), pi)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi) // may run a few minutes late
        }
    }

    fun schedule(ctx: Context, s: WakeAlarmSettings) {
        val pi = pending(ctx, ACTION_FIRE, REQ_DAILY)
        if (!s.enabled) {
            ctx.getSystemService(AlarmManager::class.java)?.cancel(pi)
            cancelSnooze(ctx)
            return
        }
        arm(ctx, nextWakeMillis(System.currentTimeMillis(), s.hour, s.minute, s.days), pi)
    }

    fun snooze(ctx: Context, minutes: Int) {
        val at = System.currentTimeMillis() + minutes.coerceIn(1, 30) * 60_000L
        arm(ctx, at, pending(ctx, ACTION_SNOOZE_FIRE, REQ_SNOOZE))
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { ctx.holyDataStore.edit { it[WakeAlarmStore.SNOOZE_UNTIL] = at } }
        }
    }

    fun cancelSnooze(ctx: Context) {
        ctx.getSystemService(AlarmManager::class.java)?.cancel(pending(ctx, ACTION_SNOOZE_FIRE, REQ_SNOOZE))
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            runCatching { ctx.holyDataStore.edit { it.remove(WakeAlarmStore.SNOOZE_UNTIL) } }
        }
    }

    /** After a reboot, app update, clock or time-zone change, or a change to the exact-alarm permission. */
    suspend fun rearm(ctx: Context) {
        val prefs = ctx.holyDataStore.data.first()
        val s = WakeAlarmStore.from(prefs)
        DirectBoot.mirrorWake(ctx, s)
        schedule(ctx, s)
        val snoozeAt = prefs[WakeAlarmStore.SNOOZE_UNTIL] ?: 0L
        if (s.enabled && snoozeAt > System.currentTimeMillis()) arm(ctx, snoozeAt, pending(ctx, ACTION_SNOOZE_FIRE, REQ_SNOOZE))
    }

    fun ensureChannels(ctx: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        // The narrator and tone are played by WakeAlarmService, so this channel itself is silent.
        nm.createNotificationChannel(NotificationChannel(CHANNEL, com.holysteps.app.i18n.tr("Wake-up alarm"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Your wake-up alarm with the narrator"
            setSound(null, null)
            enableVibration(false)
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        })
        // Used only if Android won't let the alarm start its player: the system rings this one.
        nm.createNotificationChannel(NotificationChannel(CHANNEL_RING, com.holysteps.app.i18n.tr("Wake-up alarm (backup ring)"), NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Rings if the narrator can't play"
            setSound(
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 400, 600, 400, 600)
            setBypassDnd(true)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        })
    }

    /** Backup when the player service can't start: an insistent, ringing notification with the same buttons. */
    @android.annotation.SuppressLint("MissingPermission")
    /** "Good morning ☀️" only in the morning: an alarm set for an evening nap or a night shift said good morning at 9 PM. */
    fun greeting(name: String = "", hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): String {
        val (word, icon) = when (hour) {
            in 3..11 -> "Good morning" to "☀️"
            in 12..16 -> "Good afternoon" to "🌤️"
            else -> "Good evening" to "🌙"
        }
        return if (name.isNotBlank()) "$word, $name $icon" else "$word $icon"
    }

    /** Morning scripts open with a "Good morning…" line; outside the morning that line is left out and the prayer starts at "Lord, …". */
    fun linesForHour(lines: List<String>, hour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): List<String> =
        if (hour in 3..11 || lines.size < 2 || !lines.first().startsWith("Good morning")) lines else lines.drop(1)

    internal fun postBackupRing(ctx: Context, title: String, body: String) {
        ensureChannels(ctx)
        val full = PendingIntent.getActivity(
            ctx, 3210, Intent(ctx, com.holysteps.app.ui.WakeAlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL_RING)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title)).setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(full, true)
            .setContentIntent(full)
            .setTimeoutAfter(10 * 60_000L)
            .build().apply { flags = flags or android.app.Notification.FLAG_INSISTENT }
        // Without the notification permission notify() throws; runCatching keeps the alarm sound and screen going.
        runCatching { NotificationManagerCompat.from(ctx).notify(NOTIFICATION_ID, n) }
    }
}

/** Fires the alarm (and re-arms the next one); also re-arms when the exact-alarm permission changes. */
class WakeAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext
        val action = intent.action ?: return
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch {
            try {
                // Before the first unlock after a restart: the saved settings can't be read, so the copy in device
                // storage arms the next one and the system alarm sound rings (the narrator's voice packs are locked too).
                if (!DirectBoot.unlocked(app)) {
                    DirectBoot.wakeSettings(app)?.let { WakeAlarm.schedule(app, it) }
                    if (action == WakeAlarm.ACTION_FIRE || action == WakeAlarm.ACTION_SNOOZE_FIRE)
                        WakeAlarm.postBackupRing(app, WakeAlarm.greeting(), "Time to get up. Tap to stop the alarm.")
                    return@launch
                }
                val s = WakeAlarmStore.read(app)
                when (action) {
                    WakeAlarm.ACTION_FIRE, WakeAlarm.ACTION_SNOOZE_FIRE -> {
                        if (action == WakeAlarm.ACTION_FIRE) WakeAlarm.schedule(app, s) // next morning
                        else app.holyDataStore.edit { it.remove(WakeAlarmStore.SNOOZE_UNTIL) }
                        if (s.enabled) startRinging(app)
                    }
                    // Exact alarms just allowed (or taken away): every reminder is armed again, not only this one.
                    else -> ReminderRearm.all(app) // SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
                }
            } catch (_: Exception) {
            } finally {
                pending.finish()
            }
        }
    }

    private fun startRinging(ctx: Context) {
        try {
            ContextCompat.startForegroundService(ctx, Intent(ctx, com.holysteps.app.audio.WakeAlarmService::class.java).setAction(com.holysteps.app.audio.WakeAlarmService.ACTION_START))
        } catch (_: Exception) {
            // Android refused to start the player (rare: inexact alarm without the exact-alarm permission). Ring anyway.
            WakeAlarm.postBackupRing(ctx, WakeAlarm.greeting(), "Time to get up. Tap to stop the alarm.")
        }
    }
}
