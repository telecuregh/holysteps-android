package com.holysteps.app.health

import com.holysteps.app.data.StepRules
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Rings and watches (Oura, Galaxy Watch and Ring, Garmin, Pixel Watch and Fitbit, and anything else that writes to
 * Health Connect), as plain data and plain rules. Nothing here touches Android, so it is unit-tested
 * (HealthLogicTest). Health Connect keeps the data on the phone; HolySteps reads it on the phone and does not upload it.
 */

data class SleepSummary(
    val startMs: Long,
    val endMs: Long,
    /** Time asleep (awake and out-of-bed stages left out when the device reports stages). */
    val minutes: Int,
    val deepMin: Int = 0,
    val remMin: Int = 0,
    val lightMin: Int = 0,
    val awakeMin: Int = 0,
    val source: String = ""
) {
    val hasStages: Boolean get() = deepMin + remMin + lightMin > 0
}

data class WorkoutSummary(val type: Int, val label: String, val emoji: String, val startMs: Long, val minutes: Int, val source: String)

/** What Health Connect said at [at]. Every field is optional: a person may share only some kinds of data. */
data class HealthSnapshot(
    val at: Long,
    /** Today's steps measured by HolySteps from the phone, kept so the screen can explain which count was used. */
    val phoneStepsToday: Long? = null,
    /** Today's steps from the ring or watch apps, for showing. Steps are only ever added from [stepsByDay]. */
    val stepsToday: Long? = null,
    /**
     * yyyy-MM-dd (the phone's own calendar) to steps a ring, watch or band counted, for the days of the past week on
     * which it holds more than the phone measured. Every number here has been through [HealthLogic.wearableSteps].
     */
    val stepsByDay: Map<String, Long> = emptyMap(),
    val sleep: SleepSummary? = null,
    val restingHr: Int? = null,
    val restingHrBaseline: Int? = null,
    val hrvMs: Int? = null,
    val hrvBaseline: Int? = null,
    val spo2: Double? = null,
    val avgHrToday: Int? = null,
    val workouts: List<WorkoutSummary> = emptyList(),
    /** Apps the data came from, by name ("Oura", "Samsung Health"). */
    val sources: List<String> = emptyList(),
    /** Ring/watch/band apps that supplied today's wearable step count. */
    val stepSources: List<String> = emptyList(),
    /** Minutes asleep each night of the last 30, keyed by the day you woke up (yyyy-MM-dd), for Trends. */
    val sleepByDay: Map<String, Int> = emptyMap(),
    /** The day's resting heart rate for the last 30 days (yyyy-MM-dd to bpm), for Trends. */
    val restingHrByDay: Map<String, Int> = emptyMap(),
    /** Apps that wrote steps today which aren't counted (not a ring, watch or band app HolySteps knows), by name. */
    val stepSourcesIgnored: List<String> = emptyList()
) {
    val isEmpty: Boolean
        get() = stepsToday == null && stepsByDay.isEmpty() && sleep == null && restingHr == null && hrvMs == null &&
            spo2 == null && avgHrToday == null && workouts.isEmpty()
}

/** A user-facing receipt for the one step total HolySteps uses. */
data class StepReceipt(val total: Long?, val title: String, val detail: String)

enum class Readiness { STEADY, TAKE_IT_EASY, UNKNOWN }

/** One sleep session as Health Connect reports it, reduced to what the rules need. */
data class SleepSessionLike(val startMs: Long, val endMs: Long, val stages: List<Triple<Long, Long, Int>>, val source: String)

/**
 * One step record as Health Connect holds it, reduced to what the rules need: [count] steps between [startMs] and
 * [endMs], written by the app [origin] (its package name). [manual]: typed in by hand, not counted by a device.
 * [phone]: counted by a phone, not by a ring, watch or band.
 */
data class StepRecordLike(val startMs: Long, val endMs: Long, val count: Long, val origin: String, val manual: Boolean = false, val phone: Boolean = false)

object HealthLogic {
    /** More than this in a day isn't a real day of walking (the app's own ceiling for a day: StepRules.DAY_MAX). */
    const val MAX_DAILY_STEPS = 70_000L

    // ── Steps from a ring or watch ───────────────────────────────────────────────────────────────────────────
    // Health Connect takes steps from any app that asks to write them, including ones made to add steps nobody
    // walked. So "use my ring or watch's steps" counts only what a wearable counted: see [wearableSteps].

    private const val SLOT_MS = 15 * 60_000L
    /** The most steps a quarter of an hour can honestly hold: the same limit the phone's own steps are held to. */
    internal val SLOT_MAX: Double = StepRules.allowance(SLOT_MS).toDouble()

    /** The time [windows] (which don't overlap each other) take out of the stretch from [a] to [z], in milliseconds. */
    private fun overlapMs(windows: List<Pair<Long, Long>>, a: Long, z: Long): Long =
        windows.sumOf { (minOf(z, it.second) - maxOf(a, it.first)).coerceAtLeast(0L) }.coerceAtMost(z - a)

    /**
     * The steps a ring, watch or band counted between [dayStartMs] and [dayEndMs], from Health Connect's records:
     *  - only records from apps known to carry a wearable's own count ([isStepSource]);
     *  - not steps typed in by hand, and not steps a phone counted (the app counts the phone's steps itself, under
     *    its own checks);
     *  - no quarter of an hour holds more steps than legs can take in it;
     *  - time the phone's step guard judged machine-made ([machineWindows], wall-clock) is left out, so steps taken
     *    back from the phone's count don't return through a health app that counted the same shaking.
     * With more than one such app, the one that counted the most is used: they are never added together.
     */
    fun wearableSteps(records: List<StepRecordLike>, dayStartMs: Long, dayEndMs: Long, machineWindows: List<Pair<Long, Long>> = emptyList()): Long {
        if (dayEndMs <= dayStartMs) return 0L
        val slots = ((dayEndMs - dayStartMs + SLOT_MS - 1) / SLOT_MS).toInt().coerceIn(1, 110)   // a day is at most 25 hours
        var best = 0L
        val counted = records.filter { isStepSource(it.origin) && !it.manual && !it.phone && it.endMs > it.startMs && it.count > 0 }
        for ((_, list) in counted.groupBy { it.origin }) {
            val perSlot = DoubleArray(slots)
            var coveredUntil = Long.MIN_VALUE
            for (r in list.sortedWith(compareBy({ it.startMs }, { it.endMs }))) {
                // One app's records follow each other; where two overlap, that time is counted once.
                val from = maxOf(r.startMs, coveredUntil)
                if (from >= r.endMs) continue
                coveredUntil = r.endMs
                val perMs = r.count.toDouble() / (r.endMs - r.startMs)
                var a = maxOf(from, dayStartMs)
                val z = minOf(r.endMs, dayEndMs)
                while (a < z) {
                    val slot = ((a - dayStartMs) / SLOT_MS).toInt().coerceAtMost(slots - 1)
                    val slotEnd = minOf(z, dayStartMs + (slot + 1) * SLOT_MS).coerceAtLeast(a + 1)
                    val live = (slotEnd - a) - overlapMs(machineWindows, a, slotEnd)
                    if (live > 0) perSlot[slot] += perMs * live
                    a = slotEnd
                }
            }
            val total = Math.round(perSlot.sumOf { minOf(it, SLOT_MAX) })
            if (total > best) best = total
        }
        return best.coerceAtMost(MAX_DAILY_STEPS)
    }

    // Health Connect's sleep stage numbers (SleepSessionRecord.STAGE_TYPE_*).
    const val STAGE_UNKNOWN = 0
    const val STAGE_AWAKE = 1
    const val STAGE_SLEEPING = 2
    const val STAGE_OUT_OF_BED = 3
    const val STAGE_LIGHT = 4
    const val STAGE_DEEP = 5
    const val STAGE_REM = 6
    const val STAGE_AWAKE_IN_BED = 7

    /**
     * How many steps to add to today's count so it matches the ring or watch, when that counted more than the phone.
     * The two are never added together (the same walk would count twice); the larger one is kept.
     */
    fun stepsToAdd(appToday: Int, wearableToday: Long?): Int {
        val w = wearableToday ?: return 0
        if (w <= 0 || w > MAX_DAILY_STEPS) return 0
        return (w - appToday).coerceAtLeast(0).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    /** Explains the same higher-count rule used by [stepsToAdd], without implying that two device totals were added. */
    fun stepReceipt(phoneToday: Long?, wearableToday: Long?, wearableSources: List<String> = emptyList(), useWearable: Boolean = true): StepReceipt {
        val phone = phoneToday?.takeIf { it in 0..MAX_DAILY_STEPS }
        val availableWearable = wearableToday?.takeIf { it in 1..MAX_DAILY_STEPS }
        val wearable = availableWearable.takeIf { useWearable }
        val source = wearableSources.joinToString(", ").ifBlank { "your ring or watch" }
        return when {
            !useWearable && phone != null && availableWearable != null -> StepReceipt(phone, "Phone count used", "Your phone measured ${formatNumber(phone)} steps. $source measured ${formatNumber(availableWearable)}, but wearable steps are turned off, so that count was not used.")
            phone == null && wearable == null -> StepReceipt(null, "No measured steps yet", "HolySteps has not received a trusted step count today.")
            wearable == null -> StepReceipt(phone, "Phone count used", "Your phone measured ${formatNumber(phone!!)} steps. No wearable count was added.")
            phone == null -> StepReceipt(wearable, "Wearable count used", "$source measured ${formatNumber(wearable)} steps.")
            wearable > phone -> StepReceipt(wearable, "Wearable count used", "$source measured ${formatNumber(wearable)} steps; your phone measured ${formatNumber(phone)}. HolySteps used the higher count and did not add them together.")
            phone > wearable -> StepReceipt(phone, "Phone count used", "Your phone measured ${formatNumber(phone)} steps; $source measured ${formatNumber(wearable)}. HolySteps used the higher count and did not add them together.")
            else -> StepReceipt(phone, "Counts agree", "Your phone and $source both reported ${formatNumber(phone)} steps. HolySteps counted that total once.")
        }
    }

    private fun formatNumber(n: Long): String = String.format(Locale.US, "%,d", n)

    /** The same for earlier days this week, so a walk with only the watch still counts. Today is left to [stepsToAdd]. */
    fun pastStepsToAdd(appHistory: Map<String, Int>, wearableByDay: Map<String, Long>, today: String): Map<String, Int> =
        wearableByDay.filterKeys { it < today && it.matches(Regex("\\d{4}-\\d{2}-\\d{2}")) }
            .mapValues { (day, w) -> stepsToAdd(appHistory[day] ?: 0, w) }
            .filterValues { it > 0 }

    /** Minutes asleep per night, keyed by the local day each night ended ([dayOf] turns an end time into yyyy-MM-dd).
     *  A night is the longest sleep that ended on that day, so a nap doesn't replace it. */
    fun sleepByWakeDay(sessions: List<SleepSessionLike>, dayOf: (Long) -> String): Map<String, Int> =
        sessions.filter { it.endMs > it.startMs }
            .groupBy { dayOf(it.endMs) }
            .mapValues { (_, list) -> summarize(list.maxByOrNull { it.endMs - it.startMs }!!).minutes }
            .filterValues { it in 60..(16 * 60) }

    /** The last reading of each local day ([dayOf] turns a time into yyyy-MM-dd). */
    fun lastPerDay(samples: List<Pair<Long, Double>>, dayOf: (Long) -> String): Map<String, Int> =
        samples.sortedBy { it.first }.groupBy { dayOf(it.first) }.mapValues { (_, l) -> Math.round(l.last().second).toInt() }

    /** Last night: the longest sleep that ended in the 18 hours before [now] (a nap later in the day doesn't replace it). */
    fun lastNight(sessions: List<SleepSessionLike>, now: Long): SleepSummary? {
        val s = sessions.filter { it.endMs in (now - 18 * 3600_000L)..now && it.endMs > it.startMs }
            .maxByOrNull { it.endMs - it.startMs } ?: return null
        return summarize(s)
    }

    fun summarize(s: SleepSessionLike): SleepSummary {
        fun minutesOf(vararg types: Int) = s.stages.filter { it.third in types }.sumOf { ((it.second - it.first).coerceAtLeast(0)) } / 60_000L
        val deep = minutesOf(STAGE_DEEP).toInt()
        val rem = minutesOf(STAGE_REM).toInt()
        val light = minutesOf(STAGE_LIGHT, STAGE_SLEEPING).toInt()
        val awake = minutesOf(STAGE_AWAKE, STAGE_AWAKE_IN_BED, STAGE_OUT_OF_BED).toInt()
        val inBed = ((s.endMs - s.startMs) / 60_000L).toInt()
        // With stages, time asleep is the sleep stages; without, the whole session counts.
        val asleep = if (deep + rem + light > 0) deep + rem + light + minutesOf(STAGE_UNKNOWN).toInt() else inBed
        return SleepSummary(s.startMs, s.endMs, asleep.coerceAtMost(inBed), deep, rem, light, awake, s.source)
    }

    /** The newest value and the average of the ones before it (the person's own usual), if there are enough. */
    fun latestAndBaseline(samples: List<Pair<Long, Double>>): Pair<Double?, Double?> {
        if (samples.isEmpty()) return null to null
        val sorted = samples.sortedBy { it.first }
        val latest = sorted.last().second
        val before = sorted.dropLast(1).map { it.second }
        return latest to (if (before.size >= 3) before.average() else null)
    }

    /**
     * A plain hint for today's walk from sleep, resting heart rate and heart rate variability, compared with the
     * person's own usual. It is a nudge, not a medical judgement.
     */
    fun readiness(s: HealthSnapshot?): Pair<Readiness, List<String>> {
        if (s == null) return Readiness.UNKNOWN to emptyList()
        val reasons = mutableListOf<String>()
        s.sleep?.let { if (it.minutes in 1 until 360) reasons += "Short sleep (${formatMinutes(it.minutes)})" }
        if (s.restingHr != null && s.restingHrBaseline != null && s.restingHr - s.restingHrBaseline >= 5) reasons += "Resting heart rate higher than usual"
        if (s.hrvMs != null && s.hrvBaseline != null && s.hrvBaseline > 0 && (s.hrvBaseline - s.hrvMs).toDouble() / s.hrvBaseline >= 0.15) reasons += "Heart rate variability lower than usual"
        val any = s.sleep != null || s.restingHr != null || s.hrvMs != null
        return when {
            reasons.isNotEmpty() -> Readiness.TAKE_IT_EASY to reasons
            any -> Readiness.STEADY to emptyList()
            else -> Readiness.UNKNOWN to emptyList()
        }
    }

    /** Today's heart numbers are clearly better than the person's own usual: HRV at least 15% higher, or resting
     *  heart rate at least 5 bpm lower (the mirror of what [readiness] flags), so a good morning isn't called "usual". */
    fun betterThanUsual(s: HealthSnapshot?): Boolean {
        if (s == null) return false
        val hrv = s.hrvMs; val hrvBase = s.hrvBaseline; val rhr = s.restingHr; val rhrBase = s.restingHrBaseline
        return (hrv != null && hrvBase != null && hrvBase > 0 && (hrv - hrvBase).toDouble() / hrvBase >= 0.15) ||
            (rhr != null && rhrBase != null && rhrBase - rhr >= 5)
    }

    /** One line for the AI coach, only ever sent when the person turned that on. */
    fun coachLine(s: HealthSnapshot?): String? {
        if (s == null || s.isEmpty) return null
        val parts = mutableListOf<String>()
        s.sleep?.let { parts += "slept ${formatMinutes(it.minutes)} last night" + if (it.hasStages) " (deep ${formatMinutes(it.deepMin)}, REM ${formatMinutes(it.remMin)})" else "" }
        s.restingHr?.let { parts += "resting heart rate $it bpm" + (s.restingHrBaseline?.let { b -> " (usual $b)" } ?: "") }
        s.hrvMs?.let { parts += "HRV $it ms" + (s.hrvBaseline?.let { b -> " (usual $b)" } ?: "") }
        // The kind of workout only: a title typed in the watch app (which may name people or places) is not sent.
        val recent = s.workouts.take(3).joinToString(", ") { "${exerciseLabel(it.type).first.lowercase(Locale.US)} ${it.minutes} min" }
        if (recent.isNotBlank()) parts += "recent workouts: $recent"
        if (parts.isEmpty()) return null
        return "From their ring or watch: " + parts.joinToString("; ") + "."
    }

    fun formatMinutes(m: Int): String {
        val h = m / 60
        val r = m % 60
        return if (h > 0) "${h}h ${r}m" else "${r}m"
    }

    private val SOURCES = mapOf(
        "com.ouraring.oura" to "Oura",
        "com.sec.android.app.shealth" to "Samsung Health",
        "com.samsung.android.wear.shealth" to "Samsung Health",
        "com.garmin.android.apps.connectmobile" to "Garmin Connect",
        "com.google.android.apps.fitness" to "Google Fit",
        "com.fitbit.FitbitMobile" to "Fitbit",
        "com.google.android.apps.healthdata" to "Health Connect",
        "com.xiaomi.wearable" to "Mi Fitness",
        "com.mi.health" to "Mi Fitness",
        "com.xiaomi.hm.health" to "Zepp Life",
        "com.withings.wiscale2" to "Withings",
        "com.polar.polarflow" to "Polar Flow",
        "com.suunto.connectivity" to "Suunto",
        "com.stt.android.suunto" to "Suunto",
        "com.strava" to "Strava",
        "com.huami.watch.hmwatchmanager" to "Zepp",
        "com.google.android.apps.wearables.maestro.companion" to "Pixel Watch",
        "com.whoop.android" to "WHOOP",
        "com.ultrahuman.android" to "Ultrahuman",
        "com.oneplus.health.international" to "OHealth",
        "com.heytap.health.international" to "OHealth",
        "com.coros.coros" to "COROS",
        "nl.appyhapps.healthsync" to "Health Sync"
    )

    /** Named in [SOURCES] but not something that counts steps on a wrist or finger. */
    private val NOT_STEP_SOURCES = setOf("com.google.android.apps.healthdata", "com.strava")

    /** The apps whose steps count: the ones known to carry a ring's, watch's or band's own step count. */
    val STEP_SOURCE_PACKAGES: Set<String> = SOURCES.keys - NOT_STEP_SOURCES

    fun isStepSource(pkg: String): Boolean = pkg in STEP_SOURCE_PACKAGES

    /** Health Connect's own record of the phone's step counter (Android keeps one on newer versions). */
    fun isPhoneOrigin(pkg: String): Boolean = pkg == "android" || pkg.startsWith("com.android.healthconnect") ||
        pkg == "com.google.android.apps.healthdata" || pkg == "com.google.android.healthconnect.controller"

    /** A data source's name for people: known apps by name, anything else as "another app". */
    fun sourceLabel(pkg: String, fallback: String? = null): String = SOURCES[pkg] ?: fallback?.takeIf { it.isNotBlank() } ?: "another app"

    /** Health Connect's exercise type numbers (ExerciseSessionRecord.EXERCISE_TYPE_*) for the common ones. */
    fun exerciseLabel(type: Int): Pair<String, String> = when (type) {
        79 -> "Walk" to "🚶"
        56 -> "Run" to "🏃"
        37 -> "Hike" to "🥾"
        8 -> "Ride" to "🚴"
        9 -> "Indoor ride" to "🚴"
        74 -> "Pool swim" to "🏊"
        73 -> "Open water swim" to "🏊"
        70 -> "Strength" to "🏋️"
        83 -> "Yoga" to "🧘"
        36 -> "HIIT" to "🔥"
        25 -> "Elliptical" to "⚡"
        53, 54 -> "Rowing" to "🚣"
        16 -> "Dance" to "💃"
        48 -> "Pilates" to "🤸"
        57 -> "Treadmill run" to "🏃"
        else -> "Workout" to "💪"
    }

    fun isWalkLike(type: Int) = type == 79 || type == 56 || type == 37 || type == 57
}
