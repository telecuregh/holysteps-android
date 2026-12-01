package com.holysteps.app.data

import android.content.Context
import android.os.BatteryManager
import android.os.SystemClock
import java.util.Calendar
import kotlin.math.sqrt

// ═══════════════════════════════════════════════════════════════════════════════════════════════════════════════
// Which counted steps are a person's. The phone's step counter counts whatever shakes it: a hand, a pendulum
// "phone shaker", an app that injects readings. Three plain rules sort that out, for every way steps reach the app
// (the app itself, the background worker every 15 minutes, a walk in progress):
//
//  1. Rate. Steps can only arrive as fast as legs move: a sprint is about 4 a second for seconds, and nobody keeps
//     more than about 200 a minute up for minutes. Anything above that is dropped, not credited. The limit holds
//     over any stretch of time, however often the counter is read.
//  2. Rhythm. A person's cadence wanders: quarter of an hour to quarter of an hour it differs by a percent or more
//     even on a treadmill, and people stop. A machine doesn't. Four hours of quarter-hours whose pace agrees to within
//     a fraction of a percent (or two such hours on a charger in the small hours) is a machine: those steps are taken
//     back and no more are credited until the rhythm breaks. Two such hours at any other time are only noted.
//  3. Pauses. Nobody steps briskly for twelve hours without stopping once: a quarter-hour with a stop in it has
//     clearly fewer steps than the ones beside it, and a machine's never do.
//
// What slips under these (a slow, uneven cheat) is bounded on the server, which only lets leaderboard and mission
// totals grow as fast as time passes at the account's daily allowance (firestore.rules, "Step integrity").
// ═══════════════════════════════════════════════════════════════════════════════════════════════════════════════

/** The rules, with no Android in them so they are unit-tested (StepGuardTest). */
internal object StepRules {
    /** The most steps credited to one day: about 50 km of walking, more than a marathon day. */
    const val DAY_MAX = 70_000

    const val BURST = 25.0
    private const val BURST_RATE = 4.5          // steps a second, for seconds
    const val SUSTAINED_HEADROOM = 90.0
    private const val SUSTAINED_RATE = 3.3      // steps a second over minutes: 198 a minute

    /** The most steps any stretch of [elapsedMs] can honestly hold. */
    fun allowance(elapsedMs: Long): Int {
        val s = elapsedMs.coerceAtLeast(1_000L) / 1000.0
        return minOf(BURST + BURST_RATE * s, SUSTAINED_HEADROOM + SUSTAINED_RATE * s).toInt()
    }

    // ── Rhythm ───────────────────────────────────────────────────────────────────────────────────────────────

    const val BUCKET_MS = 15 * 60_000L
    /** A window longer than this (the phone slept through several) says nothing about rhythm. */
    const val MAX_BUCKET_MS = 45 * 60_000L
    private const val MIN_BUCKET_MS = 10 * 60_000L
    /** Steps a second below which a window was mostly rest. */
    private const val ACTIVE_RATE = 0.4
    /** Steps a second that count as stepping briskly the whole window (48 a minute, averaged). */
    private const val BRISK_RATE = 0.8

    private const val TIGHT_CV = 0.004          // 0.4 %: a motor or a pendulum
    private const val LOOSE_CV = 0.008          // 0.8 %
    private const val TIGHT_RUN = 8             // two hours of quarter-hours
    private const val TIGHT_RUN_ALONE = 16      // four hours: nothing else needed
    private const val LOOSE_RUN_STEADY = 12
    private const val LOOSE_RUN_ALONE = 24      // six hours
    const val NO_REST_SOFT_MS = 8 * 3_600_000L
    const val NO_REST_HARD_MS = 12 * 3_600_000L
    /** A window with this much fewer steps than the windows beside it had a stop in it (two minutes in fifteen). */
    private const val PAUSE_DIP = 0.85
    private const val CHARGING_BUCKETS = 6      // an hour and a half of stepping on the charger within a day

    /**
     * One window of time between two readings of the step counter: how long it was, the steps the counter counted in
     * it ([steps]), the steps credited ([credited]; fewer when some were dropped, 0 once taken back), whether the
     * phone was on a charger at every reading in it, and the local day and wall-clock time it ended.
     */
    data class Bucket(val endWallMs: Long, val durMs: Long, val steps: Int, val credited: Int, val charging: Boolean, val day: String) {
        val rate: Double get() = if (durMs <= 0) 0.0 else steps / (durMs / 1000.0)
        val rhythmic: Boolean get() = durMs in MIN_BUCKET_MS..MAX_BUCKET_MS && rate >= ACTIVE_RATE
        val brisk: Boolean get() = durMs <= MAX_BUCKET_MS && rate >= BRISK_RATE
    }

    enum class Pattern { NONE, STEADY, MACHINE }

    /**
     * @param evenRun how many of the newest windows form the even run ([Pattern.STEADY] or [Pattern.MACHINE]), else 0
     * @param noRestMs how long the newest windows have been brisk without a pause (see [noRestMs])
     * @param chargingBuckets active windows on the charger in the 24 hours before the newest window
     */
    data class Verdict(val pattern: Pattern, val evenRun: Int, val noRestMs: Long, val chargingBuckets: Int) {
        val machine: Boolean get() = pattern == Pattern.MACHINE || noRestMs >= NO_REST_HARD_MS
    }

    /** Spread of the windows' paces, as a fraction of their average (standard deviation over mean). */
    internal fun spread(b: List<Bucket>): Double {
        if (b.size < 2) return Double.MAX_VALUE
        val mean = b.sumOf { it.rate } / b.size
        if (mean <= 0.0) return Double.MAX_VALUE
        return sqrt(b.sumOf { (it.rate - mean) * (it.rate - mean) } / b.size) / mean
    }

    /** The longest run of the newest windows, at least [min] long, whose paces agree to within [limit]. 0 if none. */
    private fun evenSuffix(run: List<Bucket>, limit: Double, min: Int): Int {
        for (n in run.size downTo min) if (spread(run.subList(run.size - n, run.size)) <= limit) return n
        return 0
    }

    /**
     * How long the newest windows have been brisk with no pause: back to the newest window that was a rest (few steps,
     * or a long gap between readings) or that had a stop in it (clearly fewer steps than the windows beside it).
     * People stop: for a crossing, a drink, a photo. A machine doesn't.
     */
    internal fun noRestMs(buckets: List<Bucket>): Long {
        val run = buckets.takeLastWhile { it.brisk }
        var ms = 0L
        for (i in run.indices.reversed()) {
            val beside = maxOf(run.getOrNull(i - 1)?.rate ?: 0.0, run.getOrNull(i + 1)?.rate ?: 0.0)
            if (run[i].rate < beside * PAUSE_DIP) break
            ms += run[i].durMs
        }
        return ms
    }

    /** Reads the newest windows ([buckets], oldest first). [night]: true for a wall-clock time in the small hours. */
    fun analyze(buckets: List<Bucket>, night: (Long) -> Boolean): Verdict {
        if (buckets.isEmpty()) return Verdict(Pattern.NONE, 0, 0L, 0)
        val run = buckets.takeLastWhile { it.rhythmic }
        val tight = evenSuffix(run, TIGHT_CV, TIGHT_RUN)
        val loose = evenSuffix(run, LOOSE_CV, LOOSE_RUN_STEADY)
        var pattern = Pattern.NONE
        var even = 0
        if (tight >= TIGHT_RUN_ALONE) { pattern = Pattern.MACHINE; even = tight }
        else if (loose >= LOOSE_RUN_ALONE) { pattern = Pattern.MACHINE; even = loose }
        else if (tight >= TIGHT_RUN) {
            // Two hours this even is rare for a person but not unheard of (a treadmill), so on its own it is only
            // noted. On a charger in the small hours it is a machine left running overnight.
            val r = run.takeLast(tight)
            val overnightOnCharger = r.count { it.charging } * 2 >= r.size && r.count { night(it.endWallMs) } * 2 >= r.size
            pattern = if (overnightOnCharger) Pattern.MACHINE else Pattern.STEADY
            even = tight
        } else if (loose >= LOOSE_RUN_STEADY) { pattern = Pattern.STEADY; even = loose }
        val noRest = noRestMs(buckets)
        val newest = buckets.last().endWallMs
        val charging = buckets.count { it.charging && it.rhythmic && newest - it.endWallMs < 24 * 3_600_000L }
        return Verdict(pattern, even, noRest, charging)
    }

    /** What a verdict is called when it is reported (the server's names; see HolySteps-admin trustCore.ts). */
    fun flags(v: Verdict): Set<String> = buildSet {
        if (v.pattern == Pattern.MACHINE) add("MACHINE_MOTION")
        if (v.pattern == Pattern.STEADY) add("STEADY_CADENCE")
        if (v.noRestMs >= NO_REST_SOFT_MS) add("NO_REST")
        if (v.chargingBuckets >= CHARGING_BUCKETS) add("CHARGING_STEPS")
    }

    // ── Keeping the windows ──────────────────────────────────────────────────────────────────────────────────

    const val KEEP = 64

    fun encode(b: List<Bucket>): String = b.takeLast(KEEP).joinToString(";") {
        "${it.endWallMs},${it.durMs},${it.steps},${it.credited},${if (it.charging) 1 else 0},${it.day}"
    }

    fun decode(raw: String): List<Bucket> = raw.split(';').mapNotNull { e ->
        val p = e.split(',')
        if (p.size != 6) return@mapNotNull null
        val end = p[0].toLongOrNull() ?: return@mapNotNull null
        val dur = p[1].toLongOrNull() ?: return@mapNotNull null
        val steps = p[2].toIntOrNull() ?: return@mapNotNull null
        val credited = p[3].toIntOrNull() ?: return@mapNotNull null
        if (dur <= 0 || steps < 0 || credited < 0 || !Regex("\\d{4}-\\d{2}-\\d{2}").matches(p[5])) return@mapNotNull null
        Bucket(end, dur, steps, credited, p[4] == "1", p[5])
    }.takeLast(KEEP)

    /** Wall-clock windows (start to end) the newest [n] windows cover, merged into one. */
    fun windowOf(b: List<Bucket>, n: Int): Pair<Long, Long>? {
        val r = b.takeLast(n)
        if (r.isEmpty()) return null
        return (r.first().endWallMs - r.first().durMs) to r.last().endWallMs
    }

    /** How long a stretch judged machine-made is remembered: a day longer than Health Connect is read back. */
    const val KEEP_WINDOWS_MS = 9 * 86_400_000L

    /**
     * [windows] with [w] added. Stretches that touch or overlap become one, and those that ended more than
     * [KEEP_WINDOWS_MS] before [nowWallMs] are forgotten.
     */
    fun addWindow(windows: List<Pair<Long, Long>>, w: Pair<Long, Long>, nowWallMs: Long): List<Pair<Long, Long>> {
        var a = w.first
        var z = w.second
        val apart = ArrayList<Pair<Long, Long>>()
        for (x in windows.sortedBy { it.first }) {
            if (nowWallMs - x.second >= KEEP_WINDOWS_MS) continue
            if (x.first <= z && x.second >= a) { a = minOf(a, x.first); z = maxOf(z, x.second) } else apart += x
        }
        return (apart + (a to z)).sortedBy { it.first }.takeLast(24)
    }

    fun encodeWindows(w: List<Pair<Long, Long>>): String = w.takeLast(24).joinToString(";") { "${it.first},${it.second}" }
    fun decodeWindows(raw: String): List<Pair<Long, Long>> = raw.split(';').mapNotNull { e ->
        val p = e.split(',')
        val a = p.getOrNull(0)?.toLongOrNull(); val z = p.getOrNull(1)?.toLongOrNull()
        if (p.size == 2 && a != null && z != null && z > a) a to z else null
    }


    // ── One reading of the step counter ──────────────────────────────────────────────────────────────────────

    /** The first reading since install has no earlier one to measure from: assume a normal gap. */
    private const val FIRST_READING_ASSUMED_MS = 15 * 60_000L

    /**
     * What the guard remembers between readings. [lastAt]: the monotonic clock at the previous reading (-1: none yet).
     * [spare], [spareSustained]: what is left of the two rate limits (steps that could still arrive at once: the
     * sprint limit and the limit for minutes). [bStart], [bSteps], [bCred], [bCharging]: the window in progress (when
     * it began, steps counted and credited in it, and whether every reading in it was on a charger). [buckets]: the
     * finished windows. [withhold]: a machine verdict stands, so nothing is credited until the rhythm breaks.
     * [windows]: wall-clock stretches judged machine-made.
     */
    data class State(
        val lastAt: Long = -1L,
        val spare: Double = BURST, val spareSustained: Double = SUSTAINED_HEADROOM,
        val bStart: Long = -1L, val bSteps: Int = 0, val bCred: Int = 0, val bCharging: Boolean = false,
        val buckets: List<Bucket> = emptyList(),
        val withhold: Boolean = false,
        val windows: List<Pair<Long, Long>> = emptyList()
    )

    /**
     * What one reading led to. [credit]: how many of its steps count. [rejected]: how many were dropped as impossible
     * or machine-made. [flags]: verdicts to report. [clawback]: steps credited earlier to take back, per day.
     */
    data class Outcome(val state: State, val credit: Int, val rejected: Int, val flags: Set<String>, val clawback: Map<String, Int>)

    /**
     * Takes one reading: [delta] steps since the previous one. [nowElapsedMs] is the monotonic clock (it restarts at
     * zero when the phone restarts, and changing the phone's date or time does not move it); [nowWallMs] and [today]
     * say when the steps were walked; [onCharger] whether the phone is charging now.
     */
    fun step(s: State, delta: Int, nowElapsedMs: Long, nowWallMs: Long, today: String, onCharger: Boolean, night: (Long) -> Boolean): Outcome {
        // After a restart the clock began again and the counter's value is the steps since then, so the time since
        // the restart is the right window.
        val rebooted = s.lastAt >= 0 && nowElapsedMs < s.lastAt
        val elapsed = when {
            s.lastAt < 0 -> FIRST_READING_ASSUMED_MS
            rebooted -> nowElapsedMs
            else -> nowElapsedMs - s.lastAt
        }
        val counted = delta.coerceAtLeast(0)
        // Two limits, each a little headroom plus so many steps a second, kept across readings: reading the counter
        // more often earns nothing extra, and a long gap between readings allows what that much time could hold.
        val secs = elapsed.coerceAtLeast(0L) / 1000.0
        val roomSprint = s.spare.coerceIn(0.0, BURST) + BURST_RATE * secs
        val roomSustained = s.spareSustained.coerceIn(0.0, SUSTAINED_HEADROOM) + SUSTAINED_RATE * secs
        val fits = minOf(counted.toDouble(), roomSprint, roomSustained).toInt().coerceAtLeast(0)
        val ok = if (s.withhold) 0 else fits

        var bStart = s.bStart; var bSteps = s.bSteps; var bCred = s.bCred; var bChg = s.bCharging
        if (bStart < 0 || rebooted || nowElapsedMs < bStart) { bStart = if (rebooted) 0L else nowElapsedMs; bSteps = 0; bCred = 0; bChg = onCharger }
        bSteps += counted; bCred += ok; bChg = bChg && onCharger

        var buckets = s.buckets
        var withhold = s.withhold
        var windows = s.windows
        var flags = emptySet<String>()
        val back = HashMap<String, Int>()
        if (nowElapsedMs - bStart >= BUCKET_MS) {
            buckets = (buckets + Bucket(nowWallMs, nowElapsedMs - bStart, bSteps, bCred, bChg, today)).takeLast(KEEP)
            val v = analyze(buckets, night)
            flags = flags(v)
            // When the machine ran, by the clock: a health app's records for those stretches are left out too.
            var stretch: Pair<Long, Long>? = null
            if (v.pattern == Pattern.MACHINE) {
                // Take back what the machine's windows were credited (once). (Half a day without rest only stops the
                // crediting from here on: nothing already counted is taken away for it.)
                val from = buckets.size - v.evenRun.coerceIn(1, buckets.size)
                buckets = buckets.mapIndexed { i, b -> if (i >= from && b.credited > 0) { back[b.day] = (back[b.day] ?: 0) + b.credited; b.copy(credited = 0) } else b }
                stretch = windowOf(buckets, buckets.size - from)
            } else if (s.withhold || v.machine) {
                stretch = windowOf(buckets, 1)   // a window whose steps weren't credited, or won't be from here on
            }
            stretch?.let { windows = addWindow(windows, it, nowWallMs) }
            withhold = v.machine
            bStart = nowElapsedMs; bSteps = 0; bCred = 0; bChg = onCharger
        }
        val state = State(nowElapsedMs, minOf(BURST, roomSprint - fits), minOf(SUSTAINED_HEADROOM, roomSustained - fits),
            bStart, bSteps, bCred, bChg, buckets, withhold, windows)
        return Outcome(state, if (delta <= 0) delta else ok, counted - ok, flags, back)
    }
}

/**
 * The guard itself: remembers the last reading, sorts new steps into windows, and applies [StepRules].
 * Call [cap] on every step-counter reading, even when nothing was counted (rest is part of the picture).
 */
object StepGuard {
    private const val PREFS = "step_guard"
    private const val K_AT = "at"              // elapsedRealtime of the previous reading
    private const val K_REJECTED = "rej"       // impossible steps dropped since the last report
    private const val K_SPARE = "spare"        // what is left of the sprint limit ...
    private const val K_SPARE_SUS = "spare_s"  // ... and of the limit for minutes
    private const val K_B_START = "b_start"    // the window in progress: when it began (elapsedRealtime) ...
    private const val K_B_STEPS = "b_steps"    // ... steps counted in it ...
    private const val K_B_CRED = "b_cred"      // ... steps credited from it ...
    private const val K_B_CHG = "b_chg"        // ... and whether every reading in it was on a charger
    private const val K_BUCKETS = "buckets"
    private const val K_WITHHOLD = "withhold"  // a machine verdict stands: credit nothing until the rhythm breaks
    private const val K_FLAGS = "flags"        // verdicts not yet reported
    private const val K_CLAW = "claw"          // "day:steps|day:steps" credited steps to take back
    private const val K_WINDOWS = "windows"    // wall-clock stretches judged machine-made, for Health Connect

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun charging(ctx: Context): Boolean = runCatching {
        (ctx.applicationContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager)?.isCharging == true
    }.getOrDefault(false)

    private fun night(wallMs: Long): Boolean =
        Calendar.getInstance().apply { timeInMillis = wallMs }.get(Calendar.HOUR_OF_DAY) < 5

    /**
     * Returns how many of [delta] new steps to credit. [nowElapsedMs] is the monotonic clock, so changing the phone's
     * date or time changes nothing here. The deciding is [StepRules.step]; this keeps what it remembers.
     */
    @Synchronized
    fun cap(ctx: Context, delta: Int, nowElapsedMs: Long = SystemClock.elapsedRealtime(), nowWallMs: Long = System.currentTimeMillis(),
            today: String = todayString(), onCharger: Boolean = charging(ctx)): Int {
        val p = prefs(ctx)
        val before = StepRules.State(
            lastAt = p.getLong(K_AT, -1L),
            spare = p.getFloat(K_SPARE, StepRules.BURST.toFloat()).toDouble(), spareSustained = p.getFloat(K_SPARE_SUS, StepRules.SUSTAINED_HEADROOM.toFloat()).toDouble(),
            bStart = p.getLong(K_B_START, -1L), bSteps = p.getInt(K_B_STEPS, 0), bCred = p.getInt(K_B_CRED, 0), bCharging = p.getBoolean(K_B_CHG, false),
            buckets = StepRules.decode(p.getString(K_BUCKETS, "") ?: ""),
            withhold = p.getBoolean(K_WITHHOLD, false),
            windows = StepRules.decodeWindows(p.getString(K_WINDOWS, "") ?: "")
        )
        val o = StepRules.step(before, delta, nowElapsedMs, nowWallMs, today, onCharger, ::night)
        val st = o.state
        val ed = p.edit().putLong(K_AT, st.lastAt).putFloat(K_SPARE, st.spare.toFloat()).putFloat(K_SPARE_SUS, st.spareSustained.toFloat())
            .putLong(K_B_START, st.bStart).putInt(K_B_STEPS, st.bSteps).putInt(K_B_CRED, st.bCred).putBoolean(K_B_CHG, st.bCharging)
        if (st.buckets != before.buckets) ed.putString(K_BUCKETS, StepRules.encode(st.buckets))
        if (st.withhold != before.withhold) ed.putBoolean(K_WITHHOLD, st.withhold)
        if (st.windows != before.windows) ed.putString(K_WINDOWS, StepRules.encodeWindows(st.windows))
        if (o.flags.isNotEmpty()) ed.putStringSet(K_FLAGS, (p.getStringSet(K_FLAGS, emptySet()) ?: emptySet()) + o.flags)
        if (o.clawback.isNotEmpty()) ed.putString(K_CLAW, mergeDays(p.getString(K_CLAW, "") ?: "", o.clawback))
        if (o.rejected > 0) ed.putLong(K_REJECTED, p.getLong(K_REJECTED, 0L) + o.rejected)
        ed.apply()
        return o.credit
    }

    private fun parseDays(raw: String): Map<String, Int> = raw.split('|').mapNotNull { e ->
        val p = e.split(':'); val n = p.getOrNull(1)?.toIntOrNull()
        if (p.size == 2 && n != null && n > 0) p[0] to n else null
    }.toMap()

    private fun mergeDays(raw: String, add: Map<String, Int>): String {
        val m = parseDays(raw).toMutableMap()
        for ((d, n) in add) m[d] = (m[d] ?: 0) + n
        return m.entries.sortedBy { it.key }.takeLast(14).joinToString("|") { "${it.key}:${it.value}" }
    }

    /** Steps dropped for another reason (the day's ceiling), so they are reported with the rest. */
    @Synchronized fun noteRejected(ctx: Context, steps: Int) {
        if (steps <= 0) return
        val p = prefs(ctx); p.edit().putLong(K_REJECTED, p.getLong(K_REJECTED, 0L) + steps).apply()
    }

    fun rejected(ctx: Context): Long = prefs(ctx).getLong(K_REJECTED, 0L)
    @Synchronized fun clearRejected(ctx: Context, reported: Long = Long.MAX_VALUE) {
        val p = prefs(ctx); p.edit().putLong(K_REJECTED, (p.getLong(K_REJECTED, 0L) - reported).coerceAtLeast(0L)).apply()
    }

    /** Verdicts waiting to be reported. */
    fun pendingFlags(ctx: Context): Set<String> = prefs(ctx).getStringSet(K_FLAGS, emptySet())?.toSet() ?: emptySet()
    @Synchronized fun clearFlags(ctx: Context, sent: Set<String>) {
        val p = prefs(ctx); p.edit().putStringSet(K_FLAGS, (p.getStringSet(K_FLAGS, emptySet()) ?: emptySet()) - sent).apply()
    }

    /** Credited steps to take back, per day (yyyy-MM-dd). Call [clawbackDone] once they are out of the day's count. */
    fun pendingClawback(ctx: Context): Map<String, Int> = parseDays(prefs(ctx).getString(K_CLAW, "") ?: "")
    @Synchronized fun clawbackDone(ctx: Context, done: Map<String, Int>) {
        val p = prefs(ctx)
        val left = parseDays(p.getString(K_CLAW, "") ?: "").mapValues { (d, n) -> n - (done[d] ?: 0) }.filterValues { it > 0 }
        p.edit().putString(K_CLAW, left.entries.joinToString("|") { "${it.key}:${it.value}" }).apply()
    }

    /** Stretches of wall-clock time whose steps were judged machine-made, so the same steps aren't let back in through a watch or ring app. */
    fun machineWindows(ctx: Context): List<Pair<Long, Long>> = StepRules.decodeWindows(prefs(ctx).getString(K_WINDOWS, "") ?: "")
}
