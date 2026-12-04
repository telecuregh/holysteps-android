package com.holysteps.app.data

import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkManager
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Faith Declarations at the times the person chose: the declarations' own daily rhythm, next to ListenPlanner's sessions
 * and built from its helpers.
 *
 *  - When: Morning, Afternoon and Bedtime can each be turned on (all off at first) with a time. The reminder comes then,
 *    never on a day that part of the day's declarations were already heard. Once they've been heard on
 *    [ListenPlanner.LEARN_MIN_DAYS] days, the reminder moves toward when the person really listens, never more than
 *    [ListenPlanner.DRIFT_MAX_MIN] minutes from the time they chose.
 *  - What: today's declaration for each part of the day rotates daily, is never one heard lately, and holds all day, so
 *    the reminder, Home and the Listen screen agree. Faith or Wellness and the plan decide the pool ([Declarations.pool]).
 *  - Home: inside that part of the day's window, while it's on (or already a habit) and not heard yet today.
 */
object DeclarationPlanner {
    enum class Slot(
        val key: String,
        val label: String,
        val emoji: String,
        val moment: SanctuaryMoment,
        val soundscape: Soundscape,
        val scene: SceneKind,
        val defaultMinute: Int,
        val from: Int,
        val to: Int,
        val notifyTitle: String
    ) {
        MORNING("morning", "Morning declarations", "☀️", SanctuaryMoment.MORNING, Soundscape.STREAM, SceneKind.DAWN,
            7 * 60, 5 * 60, 11 * 60, "Your morning declarations are ready"),
        MIDDAY("midday", "Afternoon declarations", "🌤️", SanctuaryMoment.MIDDAY, Soundscape.SANCTUARY, SceneKind.DAY,
            12 * 60 + 30, 11 * 60, 17 * 60, "Time for your afternoon declarations"),
        BEDTIME("bedtime", "Bedtime declarations", "🌙", SanctuaryMoment.SLEEP, Soundscape.RAIN, SceneKind.NIGHT,
            21 * 60 + 30, 19 * 60, 23 * 60 + 59, "Your bedtime declarations are ready");

        val workName: String get() = "declare_$key"
        val notifyId: Int get() = 1530 + ordinal

        companion object {
            /** The slot for a declaration's "morning" / "midday" / "bedtime". */
            fun of(key: String): Slot? = values().firstOrNull { it.key.equals(key.trim(), ignoreCase = true) }
        }
    }

    private const val PREFS = "declaration_planner"
    private const val CHANNEL_ID = "declarations_daily"
    private const val RECENT_KEEP = 60

    private val _plans = MutableStateFlow<Map<Slot, ListenPlanner.Plan>>(emptyMap())
    val plans: StateFlow<Map<Slot, ListenPlanner.Plan>> = _plans.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        _plans.value = Slot.values().associateWith { ListenPlanner.Plan(p.getBoolean("on_${it.name}", false), p.getInt("min_${it.name}", it.defaultMinute)) }
    }

    fun set(ctx: Context, slot: Slot, on: Boolean, minute: Int) {
        if (_plans.value.isEmpty()) init(ctx)
        val m = minute.coerceIn(slot.from, slot.to)
        prefs(ctx).edit().putBoolean("on_${slot.name}", on).putInt("min_${slot.name}", m).apply()
        _plans.value = _plans.value + (slot to ListenPlanner.Plan(on, m))
        schedule(ctx, slot)
    }

    /** What the background reminder needs to pick like the screens do (kept fresh whenever Listen or Home shows them). */
    fun remember(ctx: Context, faith: Boolean, premiumOk: Boolean) {
        val p = prefs(ctx)
        if (!p.contains("faith") || p.getBoolean("faith", true) != faith || p.getBoolean("premiumOk", false) != premiumOk)
            p.edit().putBoolean("faith", faith).putBoolean("premiumOk", premiumOk).apply()
    }

    /** A declaration started playing (SanctuaryEngine, through ListenPlanner.heard): heard today, and not picked again soon. */
    fun heard(ctx: Context, journeyId: String, today: LocalDate = LocalDate.now()) {
        val slot = Declarations.slotOf(journeyId) ?: return
        val list = recent(ctx).filter { it != journeyId } + journeyId
        prefs(ctx).edit().putString("recent", list.takeLast(RECENT_KEEP).joinToString(","))
            .putString("heard_${slot.name}", today.toString()).apply()
    }

    internal fun recent(ctx: Context): List<String> = prefs(ctx).getString("recent", "").orEmpty().split(",").filter { it.isNotBlank() }

    /** The part of the day whose window holds [minuteOfDay] (minutes since midnight), if any; at 11:00 it is still the morning. */
    fun slotAt(minuteOfDay: Int): Slot? = Slot.values().firstOrNull { minuteOfDay in it.from..it.to }

    /**
     * Pure: the pick from [pool], rotating by [seed] (the day) and never one of the last ones heard from this pool
     * (ListenPlanner.choose: up to 12 of them, always leaving at least one to choose). Plays from other pools don't count.
     */
    fun choose(pool: List<SanctuaryJourney>, recent: List<String>, seed: Long): SanctuaryJourney? {
        val ids = pool.mapTo(HashSet()) { it.id }
        return ListenPlanner.choose(pool, recent.filter { it in ids }, seed)
    }

    /** Today's declaration for [slot]: picked once, then the same all day. Mode and plan default to the last remembered. */
    fun todayPick(ctx: Context, slot: Slot, faith: Boolean? = null, premiumOk: Boolean? = null, today: LocalDate = LocalDate.now()): SanctuaryJourney? {
        val p = prefs(ctx)
        val pool = Declarations.pool(slot.key, faith ?: p.getBoolean("faith", true), premiumOk ?: p.getBoolean("premiumOk", false))
        val saved = p.getString("pick_${slot.name}", null)?.split("|")
        if (saved != null && saved.size == 2 && saved[0] == today.toString()) pool.firstOrNull { it.id == saved[1] }?.let { return it }
        val j = choose(pool, recent(ctx), today.toEpochDay()) ?: return null
        p.edit().putString("pick_${slot.name}", "$today|${j.id}").apply()
        return j
    }

    /** Pure: whether a declaration for [slot] was played today, from the play log. Other sessions never count. */
    fun heardIn(slot: Slot, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        ListenPlanner.playedToday(uses, now, zone) { Declarations.slotOf(it) == slot }

    /** Whether [slot]'s declarations were heard today: the play log, or this planner's own note (habit learning may be off). */
    fun heardToday(ctx: Context, slot: Slot, uses: List<Habits.Use>, now: LocalDateTime = LocalDateTime.now()): Boolean {
        val zone = ZoneId.systemDefault()
        return prefs(ctx).getString("heard_${slot.name}", null) == now.toLocalDate().toString() ||
            heardIn(slot, uses, now.atZone(zone).toInstant().toEpochMilli(), zone)
    }

    /** Whether [slot]'s declarations are the person's habit already: heard on [ListenPlanner.LEARN_MIN_DAYS]+ days lately. */
    fun isHabit(slot: Slot, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Boolean =
        ListenPlanner.playDays(uses, now, zone) { Declarations.slotOf(it) == slot } >= ListenPlanner.LEARN_MIN_DAYS

    /** Pure: the part of the day due on Home at [minuteOfDay]: inside its window, [active] (on or a habit), not [heard] today. */
    fun dueSlot(minuteOfDay: Int, active: (Slot) -> Boolean, heard: (Slot) -> Boolean): Slot? =
        slotAt(minuteOfDay)?.takeIf { active(it) && !heard(it) }

    /** Today's declaration if it is due on Home now, else null. */
    fun dueOnHome(ctx: Context, uses: List<Habits.Use>, faith: Boolean, premiumOk: Boolean, now: LocalDateTime = LocalDateTime.now()): SanctuaryJourney? {
        if (_plans.value.isEmpty()) init(ctx)
        remember(ctx, faith, premiumOk)
        val zone = ZoneId.systemDefault()
        val nowMs = now.atZone(zone).toInstant().toEpochMilli()
        val slot = dueSlot(now.hour * 60 + now.minute,
            active = { _plans.value[it]?.on == true || isHabit(it, uses, nowMs, zone) },
            heard = { heardToday(ctx, it, uses, now) }) ?: return null
        return todayPick(ctx, slot, faith, premiumOk, now.toLocalDate())
    }

    /** Pure: when [slot]'s reminder should come: [chosen], moving toward when the person really hears them (ListenPlanner.learnedMinute). */
    fun reminderMinute(slot: Slot, chosen: Int, uses: List<Habits.Use>, now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault()): Int =
        ListenPlanner.learnedMinute(slot.from, slot.to, chosen, uses, now, zone) { Declarations.slotOf(it) == slot }

    // ---- reminders (ListenReminderWorker runs them, with "decl" = the slot) ----

    fun scheduleAll(ctx: Context) { if (_plans.value.isEmpty()) init(ctx); Slot.values().forEach { schedule(ctx, it) } }

    fun schedule(ctx: Context, slot: Slot, now: LocalDateTime = LocalDateTime.now()) {
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        val p = prefs(ctx)
        if (!p.getBoolean("on_${slot.name}", false)) { wm.cancelUniqueWork(slot.workName); return }
        Habits.init(ctx)
        val minute = reminderMinute(slot, p.getInt("min_${slot.name}", slot.defaultMinute), Habits.uses.value)
        ListenPlanner.enqueueReminder(wm, slot.workName, minute, "decl", slot.name, now)
    }

    internal fun fire(ctx: Context, slot: Slot) {
        val p = prefs(ctx)
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        if (!p.getBoolean("on_${slot.name}", false) || p.getString("sent_${slot.name}", null) == today.toString()) return
        Habits.init(ctx)
        if (heardToday(ctx, slot, Habits.uses.value, now)) return
        if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) return
        val j = todayPick(ctx, slot, today = today) ?: return
        ListenPlanner.postReminder(ctx, CHANNEL_ID, tr("Daily declarations"),
            tr("Your morning, afternoon and bedtime declarations, at the times you chose"),
            slot.notifyId, "sanctuary/${j.id}", tr(slot.notifyTitle), "${tr(j.title)} · ${j.minutesLabel}")
        p.edit().putString("sent_${slot.name}", today.toString()).apply()
    }
}
