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
import com.holysteps.app.i18n.tr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Period products and birth control: what the person uses, when to change or empty it, when bleeding is heavy enough
 * to call a doctor, and the daily pill or the patch/ring/shot/IUD/implant dates.
 *
 * Sources (checked Nov 2026): FDA, tampons: change every 4–8 hours, never longer than 8, lowest absorbency needed
 * (TSS). FDA, menstrual cups and discs: empty every 8–12 hours, no longer than 12. CDC heavy menstrual bleeding:
 * soaking a pad or tampon every hour for several hours, needing to double up, changing at night, clots the size of a
 * quarter or larger, bleeding longer than 7 days. CDC U.S. Selected Practice Recommendations for Contraceptive Use
 * 2024: the missed-pill, patch, ring and shot rules in [BirthControlLogic.missedHelp].
 *
 * Nothing here leaves the phone. Notifications hide their text on the lock screen.
 */
object PeriodProduct {
    const val PAD = "pad"; const val TAMPON = "tampon"; const val CUP = "cup"; const val DISC = "disc"; const val UNDERWEAR = "underwear"
    val ALL = listOf(PAD, TAMPON, CUP, DISC, UNDERWEAR)

    fun label(p: String) = when (p) { PAD -> "Pad"; TAMPON -> "Tampon"; CUP -> "Cup"; DISC -> "Disc"; else -> "Period underwear" }
    fun emoji(p: String) = when (p) { PAD -> "🩹"; TAMPON -> "🌸"; CUP -> "🍷"; DISC -> "💿"; else -> "🩲" }
    /** Cups and discs collect; everything else absorbs. */
    fun collects(p: String) = p == CUP || p == DISC
    fun verb(p: String) = if (collects(p)) "Emptied" else "Changed"

    /** FDA: tampons 8 hours at most; cups and discs 12. Pads and period underwear: change when full, at least every 8. */
    fun maxMinutes(p: String) = if (collects(p)) 12 * 60 else 8 * 60
    fun defaultMinutes(p: String) = when (p) { TAMPON, PAD -> 4 * 60; CUP, DISC -> 8 * 60; else -> 6 * 60 }
    val CHOICES = listOf(2, 3, 4, 6, 8, 10, 12)
}

object HeavyFlowLogic {
    data class Change(val product: String, val ms: Long, val fill: String = "")

    /** The CDC signs the log can show. [periodDay] is 1 on the first day of bleeding. */
    fun signs(changes: List<Change>, clots: Boolean, doubledUp: Boolean, nightChange: Boolean, periodDay: Int): List<String> {
        val out = mutableListOf<String>()
        val absorb = changes.filter { !PeriodProduct.collects(it.product) }.sortedBy { it.ms }
        // Soaking through about hourly for several hours: three changes in a row, each within ~75 minutes.
        var run = 1
        for (i in 1 until absorb.size) {
            run = if (absorb[i].ms - absorb[i - 1].ms <= 75 * 60_000L) run + 1 else 1
            if (run >= 3) { out += "Soaking a pad or tampon about every hour for several hours"; break }
        }
        val full = changes.filter { PeriodProduct.collects(it.product) && it.fill == "Full" }.sortedBy { it.ms }
        if ((1 until full.size).any { full[it].ms - full[it - 1].ms <= 2 * 3_600_000L }) out += "A full cup or disc within 2 hours, more than once"
        if (clots) out += "Clots the size of a quarter or larger"
        if (doubledUp) out += "Needing two products at once to control the flow"
        if (nightChange) out += "Waking at night to change"
        if (periodDay > 7) out += "Bleeding longer than 7 days"
        return out
    }
}

object PeriodCare {
    const val ACTION = "com.holysteps.app.alarm.PERIOD_PRODUCT"
    private const val PREFS = "women_care"
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun bump() { _version.value++ }
    private fun today() = LocalDate.now().toString()

    fun products(ctx: Context): Set<String> = prefs(ctx).getStringSet("products", emptySet())!!.toSet()
    fun setProducts(ctx: Context, s: Set<String>) {
        (products(ctx) - s).forEach { cancel(ctx, it) }
        prefs(ctx).edit().putStringSet("products", s).apply(); bump()
    }

    fun minutes(ctx: Context, p: String) = prefs(ctx).getInt("min_$p", PeriodProduct.defaultMinutes(p)).coerceAtMost(PeriodProduct.maxMinutes(p))
    fun setMinutes(ctx: Context, p: String, m: Int) {
        prefs(ctx).edit().putInt("min_$p", m.coerceIn(60, PeriodProduct.maxMinutes(p))).apply()
        lastChange(ctx, p)?.let { if (it.ms > System.currentTimeMillis() - PeriodProduct.maxMinutes(p) * 60_000L) schedule(ctx, p, it.ms) }
        bump()
    }

    fun remindersOn(ctx: Context) = prefs(ctx).getBoolean("remind", true)
    fun setRemindersOn(ctx: Context, on: Boolean) {
        prefs(ctx).edit().putBoolean("remind", on).apply()
        products(ctx).forEach { p -> if (on) lastChange(ctx, p)?.let { schedule(ctx, p, it.ms) } else cancel(ctx, p) }
        bump()
    }

    /** The last two days of changes, so an overnight change still counts toward this morning. */
    fun changes(ctx: Context): List<HeavyFlowLogic.Change> {
        val cut = System.currentTimeMillis() - 48 * 3_600_000L
        return (LocalCrypto.openString(prefs(ctx).getString("log", "")) ?: "").split(";").mapNotNull { e ->
            val f = e.split(",")
            if (f.size < 2) null else HeavyFlowLogic.Change(f[0], f[1].toLongOrNull() ?: return@mapNotNull null, f.getOrElse(2) { "" })
        }.filter { it.ms >= cut }
    }
    fun todayChanges(ctx: Context): List<HeavyFlowLogic.Change> {
        val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        return changes(ctx).filter { it.ms >= start }
    }
    fun lastChange(ctx: Context, p: String) = changes(ctx).filter { it.product == p }.maxByOrNull { it.ms }

    fun logChange(ctx: Context, p: String, fill: String = "") {
        val now = System.currentTimeMillis()
        val list = changes(ctx) + HeavyFlowLogic.Change(p, now, fill)
        prefs(ctx).edit().putString("log", LocalCrypto.sealString(list.joinToString(";") { "${it.product},${it.ms},${it.fill}" })).apply()
        val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        if (hour in 0..4) flag(ctx, "night", true)
        if (remindersOn(ctx)) schedule(ctx, p, now)
        NotificationManagerCompat.from(ctx).cancel(notifId(p))
        bump()
    }
    /**
     * Takes back the last change logged. The change reminder for that product follows what's left: it is set again from
     * the change before (if that one isn't long overdue), or cancelled when there is none.
     */
    fun undoLast(ctx: Context) {
        val sorted = changes(ctx).sortedBy { it.ms }
        val removed = sorted.lastOrNull() ?: return
        val list = sorted.dropLast(1)
        prefs(ctx).edit().putString("log", LocalCrypto.sealString(list.joinToString(";") { "${it.product},${it.ms},${it.fill}" })).apply()
        val p = removed.product
        cancel(ctx, p)
        val prev = list.filter { it.product == p }.maxByOrNull { it.ms }
        if (prev != null && remindersOn(ctx) && p in products(ctx)) schedule(ctx, p, prev.ms)
        bump()
    }

    /** Cancels every product's change reminder (no period now, or the cycle data was deleted). The log is kept. */
    fun cancelAll(ctx: Context) {
        PeriodProduct.ALL.forEach { cancel(ctx, it) }
        PeriodProduct.ALL.forEach { NotificationManagerCompat.from(ctx).cancel(notifId(it)) }
        bump()
    }

    /**
     * After the period days change and she isn't on her period: the change reminders stop, but never while a product
     * might still be in (a change logged in the last 12 hours keeps its reminder, for safety: the FDA's 8-hour tampon limit).
     */
    fun cancelAllIfIdle(ctx: Context) {
        val now = System.currentTimeMillis()
        if (changes(ctx).none { now - it.ms < 12 * 3_600_000L }) cancelAll(ctx)
    }

    /** Today-only yes/no signs: clots, doubling up, a night change. */
    fun flag(ctx: Context, k: String): Boolean = prefs(ctx).getString("flag_$k", "") == today()
    fun flag(ctx: Context, k: String, on: Boolean) { prefs(ctx).edit().putString("flag_$k", if (on) today() else "").apply(); bump() }

    fun nextDueMs(ctx: Context, p: String): Long? = lastChange(ctx, p)?.let { it.ms + minutes(ctx, p) * 60_000L }

    private fun notifId(p: String) = 2400 + PeriodProduct.ALL.indexOf(p).coerceAtLeast(0)
    private fun pending(ctx: Context, p: String, create: Boolean = true) = PendingIntent.getBroadcast(ctx, 3100 + PeriodProduct.ALL.indexOf(p).coerceAtLeast(0),
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION).putExtra("p", p),
        PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)

    /** The FDA's 8-hour tampon limit, as its own alarm when her change reminder is set earlier (it can be missed). */
    const val ACTION_MAX = "com.holysteps.app.alarm.PERIOD_PRODUCT_MAX"
    const val FDA_MAX_MIN = 480
    private fun maxPending(ctx: Context, p: String, create: Boolean = true) = PendingIntent.getBroadcast(ctx, 3160 + PeriodProduct.ALL.indexOf(p).coerceAtLeast(0),
        Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_MAX).putExtra("p", p),
        PendingIntent.FLAG_IMMUTABLE or if (create) PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_NO_CREATE)

    private fun cancel(ctx: Context, p: String) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        pending(ctx, p, false)?.let { runCatching { am.cancel(it) } }
        maxPending(ctx, p, false)?.let { runCatching { am.cancel(it) } }
    }

    private fun schedule(ctx: Context, p: String, fromMs: Long) {
        val now = System.currentTimeMillis()
        if (p == PeriodProduct.TAMPON && minutes(ctx, p) < FDA_MAX_MIN && fromMs + FDA_MAX_MIN * 60_000L > now)
            maxPending(ctx, p)?.let { WomenAlarms.set(ctx, fromMs + FDA_MAX_MIN * 60_000L, it) }
        val at = fromMs + minutes(ctx, p) * 60_000L
        if (at < now) return
        WomenAlarms.set(ctx, at, pending(ctx, p) ?: return)
    }

    /** Eight hours since the last tampon change and none logged since: the FDA maximum. */
    fun fireMax(ctx: Context, p: String) {
        if (p !in products(ctx) || !remindersOn(ctx)) return
        val last = lastChange(ctx, p) ?: return
        if (System.currentTimeMillis() < last.ms + FDA_MAX_MIN * 60_000L - 60_000L) return
        WomenAlarms.notify(ctx, notifId(p), "${PeriodProduct.emoji(p)} ${tr("8 hours, the FDA maximum: change it now")}",
            tr("Leaving a tampon in longer raises the risk of toxic shock syndrome."), "cycle",
            WomenAlarms.action(ctx, 3150 + PeriodProduct.ALL.indexOf(p), ACTION_DONE, "p", p, tr(PeriodProduct.verb(p))))
    }

    fun rearm(ctx: Context) {
        if (!remindersOn(ctx)) return
        products(ctx).forEach { p -> lastChange(ctx, p)?.let { schedule(ctx, p, it.ms) } }
    }

    fun fire(ctx: Context, p: String) {
        if (p !in products(ctx) || !remindersOn(ctx)) return
        val last = lastChange(ctx, p) ?: return
        val due = last.ms + minutes(ctx, p) * 60_000L
        if (System.currentTimeMillis() < due - 60_000L) { schedule(ctx, p, last.ms); return }
        val hours = minutes(ctx, p) / 60
        val (title, text) = when (p) {
            PeriodProduct.TAMPON -> "Time to change your tampon" to ("It's been about $hours hours. Never leave one in longer than 8 hours (FDA)." +
                // In the evening: the night is often longer than 8 hours.
                if (java.time.LocalTime.now().hour >= 20) " Sleeping more than 8 hours? A pad, cup or period underwear is safer overnight." else "")
            PeriodProduct.CUP -> "Time to empty your cup" to "It's been about $hours hours. Empty, rinse, and reinsert. No longer than 12 hours."
            PeriodProduct.DISC -> "Time to empty your disc" to "It's been about $hours hours. Empty, rinse, and reinsert. No longer than 12 hours."
            PeriodProduct.PAD -> "Time to change your pad" to "It's been about $hours hours. A fresh one keeps you comfortable."
            else -> "Time to change your period underwear" to "It's been about $hours hours."
        }
        WomenAlarms.notify(ctx, notifId(p), "${PeriodProduct.emoji(p)} ${tr(title)}", tr(text), "cycle",
            WomenAlarms.action(ctx, 3150 + PeriodProduct.ALL.indexOf(p), ACTION_DONE, "p", p, tr(PeriodProduct.verb(p))))
    }

    const val ACTION_DONE = "com.holysteps.app.alarm.PERIOD_PRODUCT_DONE"
    fun done(ctx: Context, p: String) = logChange(ctx, p)
}

// ───────────────────────────── Birth control ─────────────────────────────

enum class BcMethod(val label: String, val emoji: String) {
    NONE("None", "—"),
    COMBINED("Combined pill", "💊"),
    MINIPILL("Progestin-only pill", "💊"),
    DROSP("Drospirenone pill (Slynd)", "💊"),
    PATCH("Patch", "🩹"),
    RING("Ring", "⭕"),
    SHOT("Shot (Depo-Provera)", "💉"),
    /** Hormonal (levonorgestrel) IUD. Stored as "IUD", the name every earlier version saved. */
    IUD("Hormonal IUD", "📍"),
    IMPLANT("Implant", "📍"),
    COPPER_IUD("Copper IUD", "📍");
    val isPill get() = this == COMBINED || this == MINIPILL || this == DROSP
    val isIud get() = this == IUD || this == COPPER_IUD
}

object BirthControlLogic {
    /** 1-based day in a 28-day pack or patch/ring cycle. */
    fun cycleDay(startEpoch: Long, todayEpoch: Long): Int = Math.floorMod(todayEpoch - startEpoch, 28L).toInt() + 1

    /** Combined packs come 21/7, 24/4 or 28 active. Drospirenone: 24 active + 4 inactive. Norethindrone: all 28 active. */
    fun pillActive(m: BcMethod, day: Int, activeDays: Int): Boolean = when (m) {
        BcMethod.COMBINED -> day <= activeDays
        BcMethod.DROSP -> day <= 24
        else -> true
    }

    /** What today asks for, or null when nothing is due. */
    fun todayTask(m: BcMethod, startEpoch: Long, todayEpoch: Long, activeDays: Int, years: Int): String? {
        if (startEpoch <= 0L) return null
        val d = cycleDay(startEpoch, todayEpoch)
        return when (m) {
            BcMethod.COMBINED, BcMethod.DROSP -> if (pillActive(m, d, activeDays)) "Take today's pill (day $d of 28)" else "Inactive pill today (day $d of 28) — keep the habit"
            BcMethod.MINIPILL -> "Take today's pill — same time every day"
            BcMethod.PATCH -> when (d) { 1 -> "Put on a new patch"; 8, 15 -> "Change your patch today"; 22 -> "Take off your patch — patch-free week"; else -> null }
            BcMethod.RING -> when (d) { 1 -> "Insert a new ring"; 22 -> "Remove your ring — ring-free week"; else -> null }
            BcMethod.SHOT -> { val due = startEpoch + 91; when { todayEpoch == due - 7 -> "Your next shot is due in a week — book it"; todayEpoch == due -> "Your shot is due today"; todayEpoch == due + 14 -> "Your shot is 2 weeks late — get it this week"; else -> null } }
            BcMethod.IUD, BcMethod.COPPER_IUD, BcMethod.IMPLANT -> { val due = startEpoch + years * 365L; if (todayEpoch == due - 30 || todayEpoch == due) "Your ${m.label} is due to be replaced ${if (todayEpoch == due) "today" else "in 30 days"}" else null }
            BcMethod.NONE -> null
        }
    }

    fun nextLine(m: BcMethod, startEpoch: Long, todayEpoch: Long, years: Int): String? {
        if (startEpoch <= 0L) return null
        val d = cycleDay(startEpoch, todayEpoch)
        fun date(e: Long) = LocalDate.ofEpochDay(e).let { "${it.month.name.lowercase().replaceFirstChar { c -> c.uppercase() }.take(3)} ${it.dayOfMonth}" }
        return when (m) {
            BcMethod.PATCH -> { val next = listOf(1, 8, 15, 22, 29).first { it > d }; "Next: ${if (next == 22) "patch off" else "new patch"} ${date(todayEpoch + next - d)}" }
            BcMethod.RING -> if (d < 22) "Ring out ${date(todayEpoch + 22 - d)}" else "New ring in ${date(todayEpoch + 29 - d)}"
            BcMethod.SHOT -> "Next shot due ${date(startEpoch + 91)} (on time up to ${date(startEpoch + 105)})"
            BcMethod.IUD, BcMethod.COPPER_IUD, BcMethod.IMPLANT -> "Replace by ${LocalDate.ofEpochDay(startEpoch + years * 365L).let { "${it.monthValue}/${it.dayOfMonth}/${it.year}" }}"
            else -> null
        }
    }

    /** CDC US SPR 2024. [hoursLate] counts from when the first missed active pill was due. */
    fun missedHelp(m: BcMethod, hoursLate: Double): String? = when (m) {
        BcMethod.COMBINED -> when {
            hoursLate <= 0 -> null
            hoursLate < 48 -> "Take the missed pill now, even if that means two today, then keep going as usual. No backup is needed."
            else -> "Two or more pills missed: take the most recent missed pill now and throw away the other missed ones. Keep going as usual. Use condoms or avoid sex until you've taken 7 active pills in a row. If this happened in the last week of active pills, skip the inactive pills and start a new pack. If it was the first week and you had sex without a condom in the last 5 days, ask about emergency contraception."
        }
        BcMethod.MINIPILL -> if (hoursLate > 3) "More than 3 hours late counts as missed: take one pill now and the next at your usual time. Use condoms or avoid sex for the next 2 days. If you had sex without a condom, ask about emergency contraception." else null
        BcMethod.DROSP -> when {
            hoursLate <= 0 -> null
            hoursLate < 48 -> "Take the missed pill now, then keep going as usual. No backup is needed."
            else -> "Two or more missed (48 hours or more): take the last missed pill now and keep going with the pack. Use condoms or avoid sex until you've taken 7 active pills in a row. If this was the first week and you had sex without a condom, ask about emergency contraception."
        }
        else -> null
    }

    fun lateHelp(m: BcMethod): String? = when (m) {
        BcMethod.PATCH -> "Patch late or fell off for less than 48 hours: put on a new one now, no backup needed. 48 hours or more: put one on now and use condoms for 7 days."
        BcMethod.RING -> "Ring out or late for less than 48 hours: put it in now, no backup needed. 48 hours or more: put it in now and use condoms for 7 days."
        BcMethod.SHOT -> "The shot works for up to 15 weeks. Later than that, you can still get it if pregnancy is ruled out — use condoms for 7 days after."
        else -> null
    }
}

object BirthControl {
    const val ACTION = "com.holysteps.app.alarm.BIRTH_CONTROL"
    const val ACTION_FOLLOW = "com.holysteps.app.alarm.BIRTH_CONTROL_FOLLOW"
    /** "Done" on a patch, ring or shot reminder: just clears it (the next one is worked out from the start date). */
    const val ACTION_DONE_TASK = "com.holysteps.app.alarm.BIRTH_CONTROL_DONE"
    fun doneTask(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(NOTIF)
    const val ACTION_TAKEN = "com.holysteps.app.alarm.BIRTH_CONTROL_TAKEN"
    private const val PREFS = "women_care"
    private const val NOTIF = 2410
    private val _version = MutableStateFlow(0)
    val version: StateFlow<Int> = _version
    private fun bump() { _version.value++ }
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun todayEpoch() = LocalDate.now().toEpochDay()

    fun method(ctx: Context) = runCatching { BcMethod.valueOf(LocalCrypto.openString(prefs(ctx).getString("bc_method", "NONE")) ?: "NONE") }.getOrDefault(BcMethod.NONE)
    fun minute(ctx: Context) = prefs(ctx).getInt("bc_min", 21 * 60)
    fun start(ctx: Context) = prefs(ctx).getLong("bc_start", 0L)
    fun activeDays(ctx: Context) = prefs(ctx).getInt("bc_active", 21)
    fun years(ctx: Context) = prefs(ctx).getInt("bc_years", when (method(ctx)) { BcMethod.IMPLANT -> 5; BcMethod.COPPER_IUD -> 10; else -> 8 })
    fun takenEpoch(ctx: Context) = prefs(ctx).getLong("bc_taken", 0L)
    fun takenToday(ctx: Context) = takenEpoch(ctx) == todayEpoch()

    fun set(ctx: Context, m: BcMethod? = null, minute: Int? = null, start: Long? = null, activeDays: Int? = null, years: Int? = null) {
        prefs(ctx).edit().apply {
            m?.let { putString("bc_method", LocalCrypto.sealString(it.name)) }
            minute?.let { putInt("bc_min", Math.floorMod(it, 24 * 60)) }
            start?.let { putLong("bc_start", it) }
            activeDays?.let { putInt("bc_active", it) }
            years?.let { putInt("bc_years", it) }
        }.apply()
        schedule(ctx); bump()
    }

    fun markTaken(ctx: Context) {
        prefs(ctx).edit().putLong("bc_taken", todayEpoch()).apply()
        NotificationManagerCompat.from(ctx).cancel(NOTIF)
        bump()
    }
    fun undoTaken(ctx: Context) { prefs(ctx).edit().putLong("bc_taken", todayEpoch() - 1).apply(); bump() }

    /** Hours since the first active pill that wasn't marked taken was due; 0 when nothing is missed. */
    fun hoursLate(ctx: Context, nowMs: Long = System.currentTimeMillis()): Double {
        val m = method(ctx); if (!m.isPill) return 0.0
        val taken = takenEpoch(ctx); if (taken <= 0L) return 0.0
        val zone = ZoneId.systemDefault()
        var e = taken + 1
        while (e <= todayEpoch()) {
            val due = ReminderClock.at(LocalDate.ofEpochDay(e), minute(ctx), zone).toInstant().toEpochMilli()
            val active = start(ctx) <= 0L || BirthControlLogic.pillActive(m, BirthControlLogic.cycleDay(start(ctx), e), activeDays(ctx))
            if (active) return if (nowMs > due) (nowMs - due) / 3_600_000.0 else 0.0
            e++
        }
        return 0.0
    }

    private fun pi(ctx: Context, action: String, code: Int) = PendingIntent.getBroadcast(ctx, code,
        Intent(ctx, ReminderReceiver::class.java).setAction(action), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)

    fun schedule(ctx: Context) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val main = pi(ctx, ACTION, 3170)
        if (method(ctx) == BcMethod.NONE) { runCatching { am.cancel(main); am.cancel(pi(ctx, ACTION_FOLLOW, 3171)) }; return }
        // The wall time on the right day (adding 24 hours or minutes past midnight is an hour off when the clocks change).
        val at = ReminderClock.nextDaily(java.time.ZonedDateTime.now(), minute(ctx), java.time.Duration.ofSeconds(30)).toInstant().toEpochMilli()
        WomenAlarms.set(ctx, at, main)
    }

    fun rearm(ctx: Context) = schedule(ctx)

    fun fire(ctx: Context, follow: Boolean) {
        val m = method(ctx)
        if (!follow) schedule(ctx)
        if (m == BcMethod.NONE) return
        if (m.isPill && takenToday(ctx)) return
        val task = BirthControlLogic.todayTask(m, start(ctx), todayEpoch(), activeDays(ctx), years(ctx))
            ?: if (m.isPill) "Take today's pill" else return
        if (follow && !m.isPill) return
        val text = when {
            follow && m == BcMethod.MINIPILL -> tr("Your 3-hour window closes in about an hour. Take it now if you can.")
            follow -> tr("Still need to take it? Tap Taken once you have.")
            m.isPill -> tr("Tap Taken once you have.")
            else -> tr(BirthControlLogic.nextLine(m, start(ctx), todayEpoch(), years(ctx)) ?: "")
        }
        WomenAlarms.notify(ctx, NOTIF, "${m.emoji} ${tr(task)}", text, "cycle",
            if (m.isPill) WomenAlarms.action(ctx, 3172, ACTION_TAKEN, null, null, tr("Taken"))
            else WomenAlarms.action(ctx, 3173, ACTION_DONE_TASK, null, null, tr("Done")))
        // A pill reminder gets one follow-up two hours later if it wasn't marked taken.
        if (!follow && m.isPill) WomenAlarms.set(ctx, System.currentTimeMillis() + 2 * 3_600_000L, pi(ctx, ACTION_FOLLOW, 3171))
    }
}

/** Alarms and private notifications shared by period products and birth control. */
object WomenAlarms {
    fun set(ctx: Context, at: Long, pi: PendingIntent) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        runCatching {
            if (Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
            else am.setWindow(AlarmManager.RTC_WAKEUP, at, 10 * 60_000L, pi)
        }
    }

    fun action(ctx: Context, code: Int, action: String, key: String?, value: String?, label: String): NotificationCompat.Action {
        val i = Intent(ctx, ReminderReceiver::class.java).setAction(action)
        if (key != null) i.putExtra(key, value)
        return NotificationCompat.Action(0, label, PendingIntent.getBroadcast(ctx, code, i, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
    }

    fun notify(ctx: Context, id: Int, title: String, text: String, route: String, act: NotificationCompat.Action?,
               channel: String = ReminderChannels.CYCLE_CARE) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderChannels.createAll(ctx)
        val open = PendingIntent.getActivity(ctx, id, Intent(ctx, com.holysteps.app.MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP).putExtra("open_route", route),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // On the lock screen only "HolySteps reminder" shows: what someone uses is their business.
        val public = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification).setContentTitle(tr("HolySteps reminder")).build()
        val b = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(title).setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setPublicVersion(public)
            .setContentIntent(open).setAutoCancel(true)
        act?.let { b.addAction(it) }
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}
