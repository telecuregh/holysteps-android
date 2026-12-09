package com.holysteps.app.data

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Baby tracker: feeds (breast with a side timer, bottle, solids), pumping, sleep, diapers and growth for one or more
 * babies, with WHO growth percentiles, an age-based wake-window guide, CDC milestones, safe-sleep basics and the
 * signs that mean calling the doctor. Everything stays on the phone. A guide for parents, not medical advice.
 */
object BabyLog {

    enum class Sex(val label: String) { BOY("Boy"), GIRL("Girl"), UNSET("Not set") }

    data class Baby(val id: String, val name: String, val birth: String, val sex: Sex)

    enum class Kind(val code: String, val label: String, val emoji: String) {
        BREAST("br", "Breastfeed", "🤱"), BOTTLE("bo", "Bottle", "🍼"), SOLIDS("so", "Solids", "🥣"),
        PUMP("pu", "Pumping", "🫙"), SLEEP("sl", "Sleep", "😴"), DIAPER("di", "Diaper", "🧷"), GROWTH("gr", "Growth", "📏");
        companion object { fun of(code: String) = values().firstOrNull { it.code == code } }
    }

    enum class Side(val code: String, val label: String) { LEFT("L", "Left"), RIGHT("R", "Right");
        val other: Side get() = if (this == LEFT) RIGHT else LEFT
        companion object { fun of(code: String?) = values().firstOrNull { it.code == code } }
    }

    enum class Milk(val code: String, val label: String) { BREAST_MILK("bm", "Breast milk"), FORMULA("fo", "Formula");
        companion object { fun of(code: String?) = values().firstOrNull { it.code == code } }
    }

    enum class Diaper(val code: String, val label: String, val emoji: String) {
        WET("w", "Wet", "💧"), DIRTY("d", "Dirty", "💩"), BOTH("b", "Both", "💧💩"), DRY("x", "Dry", "⚪");
        val wet: Boolean get() = this == WET || this == BOTH
        val dirty: Boolean get() = this == DIRTY || this == BOTH
        companion object { fun of(code: String?) = values().firstOrNull { it.code == code } }
    }

    /**
     * One log entry. [start] and [end] are epoch milliseconds ([end] = 0 for something that happened at one moment).
     * Breastfeeds keep seconds on each side and the side they started on; bottles and pumping keep millilitres
     * ([ml2] is the right side when pumping); growth keeps grams and millimetres (0 = not measured).
     */
    data class Entry(
        val id: String,
        val babyId: String,
        val kind: Kind,
        val start: Long,
        val end: Long = 0L,
        val leftSec: Int = 0,
        val rightSec: Int = 0,
        val firstSide: Side? = null,
        val ml: Int = 0,
        val ml2: Int = 0,
        val milk: Milk? = null,
        val diaper: Diaper? = null,
        val weightG: Int = 0,
        val lengthMm: Int = 0,
        val headMm: Int = 0,
        val note: String = "",
    ) {
        val durationMs: Long get() = if (end > start) end - start else 0L
    }

    /** A running breastfeed or sleep timer. For a feed, [side] is the side running now (null = paused). */
    data class Timer(
        val babyId: String,
        val kind: Kind,
        val start: Long,
        val side: Side? = null,
        val sideSince: Long = 0L,
        val leftMs: Long = 0L,
        val rightMs: Long = 0L,
        val firstSide: Side? = null,
    ) {
        fun leftNow(now: Long): Long = leftMs + if (side == Side.LEFT) (now - sideSince).coerceAtLeast(0) else 0
        fun rightNow(now: Long): Long = rightMs + if (side == Side.RIGHT) (now - sideSince).coerceAtLeast(0) else 0
        fun elapsed(now: Long): Long = if (kind == Kind.SLEEP) (now - start).coerceAtLeast(0) else leftNow(now) + rightNow(now)
    }

    const val MAX_NOTE = 200
    const val MAX_BABIES = 6
    const val KEEP_ENTRIES = 5000
    const val MAX_TIMER_MS = 14L * 60 * 60 * 1000   // a timer left running longer than this is treated as forgotten

    // ── Timers ──────────────────────────────────────────────────────────────

    fun startFeed(babyId: String, side: Side, now: Long) = Timer(babyId, Kind.BREAST, now, side, now, firstSide = side)

    /** Switches the running side, or resumes on [side] while paused. */
    fun switchSide(t: Timer, side: Side, now: Long): Timer {
        if (t.kind != Kind.BREAST || t.side == side) return t
        return t.copy(side = side, sideSince = now, leftMs = t.leftNow(now), rightMs = t.rightNow(now), firstSide = t.firstSide ?: side)
    }

    fun pause(t: Timer, now: Long): Timer =
        if (t.kind != Kind.BREAST || t.side == null) t else t.copy(side = null, leftMs = t.leftNow(now), rightMs = t.rightNow(now))

    fun startSleep(babyId: String, now: Long) = Timer(babyId, Kind.SLEEP, now)

    /** Turns a stopped timer into a log entry (null if it ran for under 5 seconds). */
    fun finish(t: Timer, now: Long, id: String): Entry? {
        val end = minOf(now, t.start + MAX_TIMER_MS)
        return when (t.kind) {
            Kind.BREAST -> {
                val l = (minOf(t.leftNow(end), MAX_TIMER_MS) / 1000).toInt(); val r = (minOf(t.rightNow(end), MAX_TIMER_MS) / 1000).toInt()
                if (l + r < 5) null else Entry(id, t.babyId, Kind.BREAST, t.start, end, leftSec = l, rightSec = r, firstSide = t.firstSide)
            }
            Kind.SLEEP -> if (end - t.start < 5_000) null else Entry(id, t.babyId, Kind.SLEEP, t.start, end)
            else -> null
        }
    }

    /** Which side to offer first next time: the one not started on last time. */
    fun nextSide(entries: List<Entry>, babyId: String): Side? =
        entries.filter { it.babyId == babyId && it.kind == Kind.BREAST && it.firstSide != null }.maxByOrNull { it.start }?.firstSide?.other

    // ── Age ─────────────────────────────────────────────────────────────────

    fun ageDays(birth: String, today: String): Int = daysBetween(birth, today)

    fun ageLabel(birth: String, today: String): String {
        val d = ageDays(birth, today)
        if (d < 0) return "Due soon"
        if (d == 0) return "Born today"
        if (d < 14) return "$d day${if (d == 1) "" else "s"} old"
        if (d < 13 * 7) { val w = d / 7; val r = d % 7; return "$w weeks${if (r > 0) ", $r day${if (r == 1) "" else "s"}" else ""} old" }
        val m = (d / 30.4375).toInt()
        if (m < 24) return "$m months old"
        val y = m / 12; val rm = m % 12
        return "$y year${if (y == 1) "" else "s"}${if (rm > 0) ", $rm month${if (rm == 1) "" else "s"}" else ""} old"
    }

    // ── Today ───────────────────────────────────────────────────────────────

    data class DaySummary(
        val feeds: Int,
        val breastFeeds: Int,
        val breastMinutes: Int,
        val bottleMl: Int,
        val bottles: Int,
        val solids: Int,
        val pumpedMl: Int,
        val sleepMinutes: Int,
        val naps: Int,
        val wet: Int,
        val dirty: Int,
        val lastFeed: Long?,
        val lastDiaper: Long?,
        val lastWake: Long?,
    )

    /** Start and end (epoch ms) of the local calendar day [ymd]. */
    fun dayBounds(ymd: String, zone: TimeZone = TimeZone.getDefault()): Pair<Long, Long> {
        val p = ymd.split("-").map { it.toInt() }
        val c = Calendar.getInstance(zone).apply { clear(); set(p[0], p[1] - 1, p[2], 0, 0, 0) }
        val start = c.timeInMillis
        c.add(Calendar.DAY_OF_YEAR, 1)
        return start to c.timeInMillis
    }

    /** What happened in [from, to): sleep is counted only for the part inside the window. */
    fun summary(entries: List<Entry>, babyId: String, from: Long, to: Long): DaySummary {
        val mine = entries.filter { it.babyId == babyId || (it.kind == Kind.PUMP && it.babyId.isBlank()) }
        val inWin = mine.filter { it.start in from until to }
        val feeds = inWin.filter { it.kind == Kind.BREAST || it.kind == Kind.BOTTLE || it.kind == Kind.SOLIDS }
        val sleeps = mine.filter { it.kind == Kind.SLEEP && it.end > from && it.start < to }
        val sleepMs = sleeps.sumOf { minOf(it.end, to) - maxOf(it.start, from) }
        val diapers = inWin.filter { it.kind == Kind.DIAPER }
        return DaySummary(
            feeds = feeds.size,
            breastFeeds = feeds.count { it.kind == Kind.BREAST },
            breastMinutes = (feeds.filter { it.kind == Kind.BREAST }.sumOf { it.leftSec + it.rightSec } / 60.0).roundToInt(),
            bottleMl = feeds.filter { it.kind == Kind.BOTTLE }.sumOf { it.ml },
            bottles = feeds.count { it.kind == Kind.BOTTLE },
            solids = feeds.count { it.kind == Kind.SOLIDS },
            pumpedMl = inWin.filter { it.kind == Kind.PUMP }.sumOf { it.ml + it.ml2 },
            sleepMinutes = (sleepMs / 60_000).toInt(),
            naps = sleeps.size,
            wet = diapers.count { it.diaper?.wet == true },
            dirty = diapers.count { it.diaper?.dirty == true },
            lastFeed = mine.filter { it.kind == Kind.BREAST || it.kind == Kind.BOTTLE || it.kind == Kind.SOLIDS }.maxOfOrNull { it.start },
            lastDiaper = mine.filter { it.kind == Kind.DIAPER }.maxOfOrNull { it.start },
            lastWake = mine.filter { it.kind == Kind.SLEEP && it.end > 0 }.maxOfOrNull { it.end },
        )
    }

    // ── Sleep guide ─────────────────────────────────────────────────────────

    /** Typical awake time between sleeps by age (minutes), and typical total sleep in 24 hours (hours). */
    data class SleepGuide(val fromDays: Int, val minWake: Int, val maxWake: Int, val minSleepH: Int, val maxSleepH: Int, val naps: String)

    val SLEEP_GUIDE = listOf(
        SleepGuide(0, 35, 60, 14, 17, "Many short sleeps, day and night"),
        SleepGuide(28, 60, 90, 14, 17, "4 to 5 naps"),
        SleepGuide(84, 75, 120, 12, 16, "3 to 4 naps"),
        SleepGuide(150, 120, 180, 12, 16, "3 naps"),
        SleepGuide(213, 150, 210, 12, 16, "2 to 3 naps"),
        SleepGuide(304, 180, 240, 12, 16, "2 naps"),
        SleepGuide(426, 240, 360, 11, 14, "1 to 2 naps"),
        SleepGuide(548, 300, 360, 11, 14, "1 nap"),
    )

    fun sleepGuide(ageDays: Int): SleepGuide = SLEEP_GUIDE.last { ageDays.coerceAtLeast(0) >= it.fromDays }

    /** The window (epoch ms) when the next sleep is likely to go well, from when the baby last woke. */
    fun nextSleepWindow(ageDays: Int, lastWake: Long?): Pair<Long, Long>? {
        val w = lastWake ?: return null
        val g = sleepGuide(ageDays)
        return (w + g.minWake * 60_000L) to (w + g.maxWake * 60_000L)
    }

    // ── Feeding and diaper checks ───────────────────────────────────────────

    /** Gentle flags from the last 24 hours. Only shown once the parent has been logging for at least a day. */
    fun flags(entries: List<Entry>, baby: Baby, now: Long, today: String): List<String> {
        val age = ageDays(baby.birth, today)
        val mine = entries.filter { it.babyId == baby.id }
        val first = mine.minOfOrNull { it.start } ?: return emptyList()
        if (now - first < 24 * 3_600_000L) return emptyList()
        val last24 = summary(entries, baby.id, now - 24 * 3_600_000L, now)
        val out = mutableListOf<String>()
        if (age in 6..60 && last24.wet < 6) {
            val count = if (last24.wet == 0) "No wet diapers" else "Only ${last24.wet} wet diaper${if (last24.wet == 1) "" else "s"}"
            out += "$count logged in the last 24 hours. After the first week most babies have 6 or more. If that count is right, call your baby's doctor today."
        }
        if (age in 0..28 && last24.feeds < 8) {
            val count = if (last24.feeds == 0) "No feeds" else "${last24.feeds} feed${if (last24.feeds == 1) "" else "s"}"
            out += "$count logged in the last 24 hours. Newborns usually feed 8 to 12 times a day. If that count is right, talk with your baby's doctor or a lactation consultant."
        }
        return out
    }

    // ── Growth (WHO Child Growth Standards, birth to 2 years) ──────────────

    enum class Measure(val label: String) { WEIGHT("Weight"), LENGTH("Length"), HEAD("Head") }

    private fun table(m: Measure, sex: Sex): DoubleArray? = when (sex) {
        Sex.BOY -> when (m) { Measure.WEIGHT -> WhoGrowthTables.WEIGHT_BOYS; Measure.LENGTH -> WhoGrowthTables.LENGTH_BOYS; Measure.HEAD -> WhoGrowthTables.HEAD_BOYS }
        Sex.GIRL -> when (m) { Measure.WEIGHT -> WhoGrowthTables.WEIGHT_GIRLS; Measure.LENGTH -> WhoGrowthTables.LENGTH_GIRLS; Measure.HEAD -> WhoGrowthTables.HEAD_GIRLS }
        Sex.UNSET -> null
    }

    /** The L, M and S values at [ageDays], interpolated between the WHO monthly values; null outside 0–24 months. */
    fun lms(m: Measure, sex: Sex, ageDays: Int): Triple<Double, Double, Double>? {
        val t = table(m, sex) ?: return null
        val months = ageDays / 30.4375
        if (months < 0 || months > 24.0) return null
        val i = months.toInt().coerceAtMost(23)
        val f = months - i
        fun at(k: Int, j: Int) = t[k * 3 + j]
        return Triple(at(i, 0) + (at(i + 1, 0) - at(i, 0)) * f, at(i, 1) + (at(i + 1, 1) - at(i, 1)) * f, at(i, 2) + (at(i + 1, 2) - at(i, 2)) * f)
    }

    /** z-score of [value] (kg or cm) with the LMS method. */
    fun zScore(value: Double, l: Double, mu: Double, s: Double): Double =
        if (abs(l) < 1e-9) ln(value / mu) / s else ((value / mu).pow(l) - 1) / (l * s)

    /** Percentile (0–100) for a measurement; null when the sex isn't set, the age is outside 0–24 months, or no value. */
    fun percentile(m: Measure, sex: Sex, ageDays: Int, value: Double): Double? {
        if (value <= 0) return null
        val (l, mu, s) = lms(m, sex, ageDays) ?: return null
        return normalCdf(zScore(value, l, mu, s)) * 100
    }

    /** The value at a given percentile (for chart lines). */
    fun valueAt(m: Measure, sex: Sex, ageDays: Int, pct: Double): Double? {
        val (l, mu, s) = lms(m, sex, ageDays) ?: return null
        val z = inverseNormal(pct / 100.0)
        return if (abs(l) < 1e-9) mu * exp(s * z) else mu * (1 + l * s * z).pow(1 / l)
    }

    fun percentileLabel(p: Double): String = when {
        p < 0.1 -> "below the 0.1st percentile"
        p > 99.9 -> "above the 99.9th percentile"
        else -> { val r = p.roundToInt().coerceIn(1, 99); "${r}${ordinal(r)} percentile" }
    }

    private fun ordinal(n: Int): String = if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }

    /** A note for the parent. CDC's cutoffs on the WHO charts for children under 2 are the 2nd and 98th percentiles. */
    fun growthNote(p: Double): String? = when {
        p < 2.3 -> "Below the 2nd percentile. Many healthy babies are small, but it's worth asking your baby's doctor about."
        p > 97.7 -> "Above the 98th percentile. Many healthy babies are big, but it's worth asking your baby's doctor about."
        else -> null
    }

    /** Standard normal CDF (Abramowitz and Stegun 7.1.26 erf, error under 1.5e-7). */
    fun normalCdf(z: Double): Double {
        val x = abs(z) / sqrt(2.0)
        val t = 1 / (1 + 0.3275911 * x)
        val y = 1 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x)
        return if (z >= 0) 0.5 * (1 + y) else 0.5 * (1 - y)
    }

    /** Inverse standard normal (Acklam's rational approximation). */
    fun inverseNormal(p: Double): Double {
        val q0 = p.coerceIn(1e-9, 1 - 1e-9)
        val a = doubleArrayOf(-39.69683028665376, 220.9460984245205, -275.9285104469687, 138.3577518672690, -30.66479806614716, 2.506628277459239)
        val b = doubleArrayOf(-54.47609879822406, 161.5858368580409, -155.6989798598866, 66.80131188771972, -13.28068155288572)
        val c = doubleArrayOf(-0.007784894002430293, -0.3223964580411365, -2.400758277161838, -2.549732539343734, 4.374664141464968, 2.938163982698783)
        val d = doubleArrayOf(0.007784695709041462, 0.3224671290700398, 2.445134137142996, 3.754408661907416)
        val lo = 0.02425
        return when {
            q0 < lo -> { val q = sqrt(-2 * ln(q0)); (((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1) }
            q0 > 1 - lo -> { val q = sqrt(-2 * ln(1 - q0)); -(((((c[0] * q + c[1]) * q + c[2]) * q + c[3]) * q + c[4]) * q + c[5]) / ((((d[0] * q + d[1]) * q + d[2]) * q + d[3]) * q + 1) }
            else -> { val q = q0 - 0.5; val r = q * q; (((((a[0] * r + a[1]) * r + a[2]) * r + a[3]) * r + a[4]) * r + a[5]) * q / (((((b[0] * r + b[1]) * r + b[2]) * r + b[3]) * r + b[4]) * r + 1) }
        }
    }

    // ── Units ───────────────────────────────────────────────────────────────

    const val ML_PER_OZ = 29.5735
    const val G_PER_LB = 453.59237
    const val MM_PER_IN = 25.4

    fun defaultImperial(locale: Locale = Locale.getDefault()): Boolean = locale.country in setOf("US", "LR", "MM")

    fun formatVolume(ml: Int, imperial: Boolean): String =
        if (imperial) "%.1f oz".format(Locale.US, ml / ML_PER_OZ).replace(".0 oz", " oz") else "$ml ml"

    fun formatWeight(g: Int, imperial: Boolean): String = if (imperial) {
        val totalOz = (g / G_PER_LB * 16).roundToInt(); "${totalOz / 16} lb ${totalOz % 16} oz"
    } else "%.2f kg".format(Locale.US, g / 1000.0)

    fun formatLength(mm: Int, imperial: Boolean): String =
        if (imperial) "%.1f in".format(Locale.US, mm / MM_PER_IN) else "%.1f cm".format(Locale.US, mm / 10.0)

    fun minutes(ms: Long): String { val m = (ms / 60_000).toInt(); return if (m < 60) "$m min" else "${m / 60} h ${m % 60} min" }

    fun clock(ms: Long): String { val s = (ms / 1000).toInt(); return "%d:%02d".format(s / 60, s % 60) }

    fun timeOfDay(ms: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(zone).apply { timeInMillis = ms }
        return hourMinute(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE))
    }

    fun hourMinute(h: Int, m: Int): String = "%d:%02d %s".format(Locale.US, if (h % 12 == 0) 12 else h % 12, m, if (h < 12) "AM" else "PM")

    // ── Report for the doctor or a sitter ───────────────────────────────────

    fun describe(e: Entry, imperial: Boolean): String = when (e.kind) {
        Kind.BREAST -> buildString {
            append("Breastfeed ${minutes((e.leftSec + e.rightSec) * 1000L)}")
            val parts = listOfNotNull(e.leftSec.takeIf { it > 0 }?.let { "L ${it / 60} min" }, e.rightSec.takeIf { it > 0 }?.let { "R ${it / 60} min" })
            if (parts.isNotEmpty()) append(" (${parts.joinToString(", ")})")
        }
        Kind.BOTTLE -> "Bottle ${formatVolume(e.ml, imperial)}${e.milk?.let { " ${it.label.lowercase()}" } ?: ""}"
        Kind.SOLIDS -> "Solids${if (e.note.isNotBlank()) ": ${e.note}" else ""}"
        Kind.PUMP -> "Pumped ${formatVolume(e.ml + e.ml2, imperial)}${if (e.ml > 0 && e.ml2 > 0) " (L ${formatVolume(e.ml, imperial)}, R ${formatVolume(e.ml2, imperial)})" else ""}"
        Kind.SLEEP -> if (e.end > 0) "Slept ${minutes(e.durationMs)}" else "Fell asleep"
        Kind.DIAPER -> "Diaper: ${e.diaper?.label?.lowercase() ?: "changed"}"
        Kind.GROWTH -> listOfNotNull(
            e.weightG.takeIf { it > 0 }?.let { "weight ${formatWeight(it, imperial)}" },
            e.lengthMm.takeIf { it > 0 }?.let { "length ${formatLength(it, imperial)}" },
            e.headMm.takeIf { it > 0 }?.let { "head ${formatLength(it, imperial)}" },
        ).joinToString(", ").let { "Measured: $it" }
    }

    fun report(entries: List<Entry>, baby: Baby, now: Long, today: String, imperial: Boolean, hours: Int = 24, zone: TimeZone = TimeZone.getDefault()): String {
        val from = now - hours * 3_600_000L
        val s = summary(entries, baby.id, from, now)
        val recent = entries.filter { (it.babyId == baby.id || (it.kind == Kind.PUMP && it.babyId.isBlank())) && it.start in from..now }.sortedBy { it.start }
        return buildString {
            appendLine("${baby.name.ifBlank { "Baby" }}: last $hours hours (${ageLabel(baby.birth, today)})")
            appendLine()
            appendLine("• Feeds: ${s.feeds}${if (s.breastFeeds > 0) " (${s.breastFeeds} breast, ${s.breastMinutes} min)" else ""}${if (s.bottles > 0) ", ${s.bottles} bottle${if (s.bottles == 1) "" else "s"} ${formatVolume(s.bottleMl, imperial)}" else ""}${if (s.solids > 0) ", ${s.solids} solids" else ""}")
            appendLine("• Sleep: ${minutes(s.sleepMinutes * 60_000L)}")
            appendLine("• Diapers: ${s.wet} wet, ${s.dirty} dirty")
            if (s.pumpedMl > 0) appendLine("• Pumped: ${formatVolume(s.pumpedMl, imperial)}")
            nextSide(entries, baby.id)?.let { appendLine("• Next breastfeed: start on the ${it.label.lowercase()}") }
            val g = latestGrowth(entries, baby.id)
            if (g != null) {
                val age = ageDays(baby.birth, SeasonDates.ofEpochDay(Math.floorDiv(g.start + zone.getOffset(g.start), 86_400_000L)))
                appendLine()
                appendLine("Latest measurements")
                growthLines(g, baby, age, imperial).forEach { appendLine("• $it") }
            }
            if (recent.isNotEmpty()) {
                appendLine()
                appendLine("Log")
                recent.forEach { appendLine("${timeOfDay(it.start, zone)}  ${describe(it, imperial)}${if (it.note.isNotBlank() && it.kind != Kind.SOLIDS) " · ${it.note}" else ""}") }
            }
            appendLine()
            append("Logged in the HolySteps app. Not medical advice.")
        }
    }

    fun latestGrowth(entries: List<Entry>, babyId: String): Entry? =
        entries.filter { it.babyId == babyId && it.kind == Kind.GROWTH }.maxByOrNull { it.start }

    fun growthLines(g: Entry, baby: Baby, ageDays: Int, imperial: Boolean): List<String> = listOfNotNull(
        g.weightG.takeIf { it > 0 }?.let { w -> "Weight ${formatWeight(w, imperial)}" + (percentile(Measure.WEIGHT, baby.sex, ageDays, w / 1000.0)?.let { ", ${percentileLabel(it)}" } ?: "") },
        g.lengthMm.takeIf { it > 0 }?.let { l -> "Length ${formatLength(l, imperial)}" + (percentile(Measure.LENGTH, baby.sex, ageDays, l / 10.0)?.let { ", ${percentileLabel(it)}" } ?: "") },
        g.headMm.takeIf { it > 0 }?.let { h -> "Head ${formatLength(h, imperial)}" + (percentile(Measure.HEAD, baby.sex, ageDays, h / 10.0)?.let { ", ${percentileLabel(it)}" } ?: "") },
    )

    // ── Milestones ──────────────────────────────────────────────────────────

    /** The milestone age to show: the next checklist the baby is heading toward (or the last one after 2 years). */
    fun milestoneAge(ageDays: Int): CdcMilestones.Age {
        val months = ageDays / 30.4375
        return CdcMilestones.AGES.firstOrNull { it.months + 0.5 >= months } ?: CdcMilestones.AGES.last()
    }

    fun milestoneKey(babyId: String, months: Int, group: Int, item: Int) = "$babyId:$months:$group:$item"

    // ── Storage ─────────────────────────────────────────────────────────────

    private val ID = Regex("[A-Za-z0-9]{1,24}")
    private val YMD = Regex("""\d{4}-\d{2}-\d{2}""")

    fun cleanText(s: String, max: Int): String = s.replace(Regex("[|~^\\r\\n\\t]"), " ").replace(Regex(" {2,}"), " ").trim().take(max)

    fun parseBabies(raw: String?): List<Baby> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 4 || !ID.matches(p[0]) || !YMD.matches(p[2])) null
        else Baby(p[0], cleanText(p[1], 40), p[2], Sex.values().firstOrNull { s -> s.name == p[3] } ?: Sex.UNSET)
    }.distinctBy { it.id }.take(MAX_BABIES)

    fun serializeBabies(b: List<Baby>): String = b.distinctBy { it.id }.take(MAX_BABIES).joinToString("|") { "${it.id}~${cleanText(it.name, 40)}~${it.birth}~${it.sex.name}" }

    // kind~id~baby~start~end~leftSec~rightSec~firstSide~ml~ml2~milk~diaper~weightG~lengthMm~headMm~note
    fun parse(raw: String?): List<Entry> = (raw ?: "").split("|").mapNotNull { row ->
        val p = row.split("~")
        if (p.size < 5) return@mapNotNull null
        val kind = Kind.of(p[0]) ?: return@mapNotNull null
        if (!ID.matches(p[1]) || (p[2].isNotEmpty() && !ID.matches(p[2]))) return@mapNotNull null
        val start = p[3].toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
        fun i(k: Int, max: Int) = p.getOrNull(k)?.toIntOrNull()?.coerceIn(0, max) ?: 0
        Entry(
            id = p[1], babyId = p[2], kind = kind, start = start,
            end = p[4].toLongOrNull()?.takeIf { it >= start } ?: 0L,
            leftSec = i(5, 86_400), rightSec = i(6, 86_400), firstSide = Side.of(p.getOrNull(7)),
            ml = i(8, 2000), ml2 = i(9, 2000), milk = Milk.of(p.getOrNull(10)), diaper = Diaper.of(p.getOrNull(11)),
            weightG = i(12, 40_000), lengthMm = i(13, 1_500), headMm = i(14, 700),
            note = cleanText(p.getOrNull(15).orEmpty(), MAX_NOTE),
        )
    }.distinctBy { it.id }.sortedBy { it.start }

    /** Keeps every growth measurement and the most recent [KEEP_ENTRIES] other entries. */
    fun serialize(entries: List<Entry>): String {
        val all = entries.distinctBy { it.id }.sortedBy { it.start }
        val keepOthers = all.filter { it.kind != Kind.GROWTH }.takeLast(KEEP_ENTRIES).map { it.id }.toSet()
        return all.filter { it.kind == Kind.GROWTH || it.id in keepOthers }.joinToString("|") { e -> row(e) }
    }

    private fun row(e: Entry): String = run {
        listOf(e.kind.code, e.id, e.babyId, e.start, e.end, e.leftSec, e.rightSec, e.firstSide?.code ?: "", e.ml, e.ml2,
            e.milk?.code ?: "", e.diaper?.code ?: "", e.weightG, e.lengthMm, e.headMm, cleanText(e.note, MAX_NOTE)).joinToString("~")
    }

    fun parseTimers(raw: String?): List<Timer> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 8 || !ID.matches(p[0])) return@mapNotNull null
        val kind = Kind.of(p[1])?.takeIf { k -> k == Kind.BREAST || k == Kind.SLEEP } ?: return@mapNotNull null
        Timer(p[0], kind, p[2].toLongOrNull() ?: return@mapNotNull null, Side.of(p[3]), p[4].toLongOrNull() ?: 0L,
            p[5].toLongOrNull()?.coerceAtLeast(0) ?: 0L, p[6].toLongOrNull()?.coerceAtLeast(0) ?: 0L, Side.of(p[7]))
    }.distinctBy { it.babyId to it.kind }

    fun serializeTimers(t: List<Timer>): String = t.distinctBy { it.babyId to it.kind }.joinToString("|") {
        "${it.babyId}~${it.kind.code}~${it.start}~${it.side?.code ?: ""}~${it.sideSince}~${it.leftMs}~${it.rightMs}~${it.firstSide?.code ?: ""}"
    }

    fun newId(now: Long, salt: Int = (Math.random() * 1_000_000).toInt()): String =
        java.lang.Long.toString(now, 36) + Integer.toString(salt and 0xFFFFF, 36)

    // ── First moments ───────────────────────────────────────────────────────

    data class Moment(val id: String, val babyId: String, val date: String, val title: String, val note: String = "", val photo: Boolean = false)

    val MOMENT_IDEAS = listOf("First smile", "First laugh", "Rolled over", "Sat up", "First tooth", "First food", "Crawled", "First word",
        "Pulled to stand", "First steps", "First bath", "First haircut", "Slept through the night")

    fun parseMoments(raw: String?): List<Moment> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~")
        if (p.size < 6 || !ID.matches(p[0]) || !ID.matches(p[1]) || !YMD.matches(p[2])) null
        else Moment(p[0], p[1], p[2], cleanText(p[3], 60), cleanText(p[4], MAX_NOTE), p[5] == "1")
    }.distinctBy { it.id }

    fun serializeMoments(m: List<Moment>): String = m.distinctBy { it.id }.take(2000).joinToString("|") {
        "${it.id}~${it.babyId}~${it.date}~${cleanText(it.title, 60)}~${cleanText(it.note, MAX_NOTE)}~${if (it.photo) 1 else 0}"
    }

    /** Where a moment's photo lives (on this phone only). */
    fun momentPhoto(ctx: android.content.Context, id: String): java.io.File =
        java.io.File(java.io.File(ctx.applicationContext.filesDir, "baby-moments").apply { mkdirs() }, "$id.jpg")

    /** When to remind about the next feed: [minutes] after the latest feed started, if that's still ahead. */
    fun nextFeedReminder(entries: List<Entry>, babyId: String, minutes: Int, now: Long): Long? {
        if (minutes <= 0) return null
        val last = entries.filter { it.babyId == babyId && (it.kind == Kind.BREAST || it.kind == Kind.BOTTLE) }.maxOfOrNull { it.start } ?: return null
        val at = last + minutes * 60_000L
        return at.takeIf { it > now }
    }

    // ── Safety, guidance, verses ────────────────────────────────────────────

    /** AAP safe-sleep basics. */
    val SAFE_SLEEP = listOf(
        "Alone: your baby sleeps in their own space, with no pillows, blankets, bumpers or toys.",
        "Back: always on their back, for naps and at night, until their first birthday.",
        "Crib: a firm, flat mattress with a fitted sheet, in a crib, bassinet or play yard. Not a couch, armchair, swing or car seat.",
        "Share your room, not your bed, ideally for at least the first 6 months.",
        "Keep them from getting too warm: light layers or a wearable blanket that isn't weighted.",
        "Stop swaddling as soon as your baby shows signs of trying to roll over.",
        "No inclined sleepers or loungers, and no smoke or vaping around your baby. A pacifier at sleep time also lowers the risk of SIDS.",
        "White noise: keep it quiet and the speaker at least 2 metres (7 feet) from the crib.",
    )

    /** Signs that mean calling the doctor (or emergency services) now. */
    val CALL_DOCTOR = listOf(
        "A temperature of 100.4°F (38°C) or higher in a baby under 3 months: call the doctor right away, day or night. A rectal temperature is the most accurate at this age.",
        "From 3 to 6 months, a temperature of 101°F (38.3°C) or higher; from 6 months, 103°F (39.4°C) or higher; and under 2 years, any fever that lasts more than 24 hours (AAP).",
        "A seizure, or your baby won't wake up: call your local emergency number.",
        "Trouble breathing, blue or grey lips, or a pause in breathing: call emergency services.",
        "Very hard to wake, unusually floppy, or a weak, high-pitched cry.",
        "Fewer wet diapers than usual, a dry mouth, or no tears when crying (signs of dehydration).",
        "Green vomit, forceful vomiting after every feed, or blood in the stool.",
        "Yellow skin or eyes that spread or get deeper, especially in the first two weeks.",
        "Refusing to feed, or feeding much less than usual.",
        "You feel something is wrong. Trust that and call.",
    )

    val FEEDING_GUIDE = listOf(
        "Newborns usually feed 8 to 12 times in 24 hours. Feed when you see early hunger cues: rooting, hands to mouth, lip smacking. Crying is a late cue.",
        "By about day 5, expect 6 or more wet diapers a day. Diapers are the best everyday sign your baby is getting enough.",
        "Solids usually start around 6 months, alongside milk, once your baby sits with support and shows interest.",
        "Prepare formula exactly as the label says. Never add extra water.",
        "Babies under 6 months don't need water; breast milk or formula is enough.",
        "No honey before the first birthday, not even a taste: it can cause infant botulism.",
        "Breastfed babies need vitamin D drops (400 IU a day) starting in the first days. Ask your baby's doctor.",
        "When solids start, offer common allergy foods like peanut (thinned peanut butter, never whole nuts) and egg early. If your baby has severe eczema or an egg allergy, ask the doctor first.",
    )

    data class Word(val ref: String, val text: String)

    /** King James Version, exactly as written. */
    val VERSES = listOf(
        Word("Psalm 127:3", "Lo, children are an heritage of the LORD: and the fruit of the womb is his reward."),
        Word("Numbers 6:24-26", "The LORD bless thee, and keep thee: The LORD make his face shine upon thee, and be gracious unto thee: The LORD lift up his countenance upon thee, and give thee peace."),
        Word("Isaiah 40:11", "He shall feed his flock like a shepherd: he shall gather the lambs with his arm, and carry them in his bosom, and shall gently lead those that are with young."),
        Word("Psalm 139:13", "For thou hast possessed my reins: thou hast covered me in my mother's womb."),
        Word("Psalm 4:8", "I will both lay me down in peace, and sleep: for thou, LORD, only makest me dwell in safety."),
    )

    val PRAYERS = listOf(
        "Lord, thank You for this little one. Keep them safe tonight, and give us patience and joy in the long hours.",
        "Father, when I'm tired and unsure, be my strength. Help me to know what my baby needs.",
        "Jesus, You welcomed the little children. Hold my child close, and hold me too.",
    )

    val REFLECTIONS = listOf(
        "There's no perfect schedule. You're learning each other, one feed and one nap at a time.",
        "The log is a help, not a test. A missed entry doesn't make you a worse parent.",
        "Rest when you can, and let others help. Caring for you is caring for your baby.",
        "Every baby is different. Ranges are guides, not deadlines.",
    )
}
