package com.holysteps.app.data

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Period days: every day she bled, with its flow, the way Flo, Clue, Apple Health and Natural Cycles keep a period
 * (not only its first day). Stored as "yyyy-MM-dd:flow|…" in PrefKeys.PERIOD_DAYS, flow one of [FLOWS].
 *
 * The rules, as Clue and Natural Cycles state them:
 *  - A period starts on the first day of real flow (light, medium or heavy). Spotting never starts or extends one, and
 *    spotting before the flow belongs to the cycle before.
 *  - A period ends after at least one full day with no light-or-heavier bleeding.
 *  - Bleeding that starts fewer than [CycleSigns.SAME_PERIOD_DAYS] days after a period's first day is part of that same
 *    period (the same cycle), never a new period.
 *  - The period length to predict with is the average of the last 6 periods.
 *
 * Periods logged before days were kept only have their start ("legacy" starts). Nothing is invented for them: they stay
 * starts, are shown as start + her usual length in a lighter "logged earlier" style, and become real days only when
 * she edits one of them.
 *
 * Pure Kotlin (no Android types), so every rule is unit-tested (see PeriodDaysTest).
 */
object PeriodDays {
    const val SPOTTING = "spotting"
    const val LIGHT = "light"
    const val MEDIUM = "medium"
    const val HEAVY = "heavy"
    /** Soaking through a pad or tampon in about an hour, or flooding (NICE NG88 counts any bleeding that disrupts life). */
    const val VERY_HEAVY = "very heavy"
    val FLOWS = listOf(SPOTTING, LIGHT, MEDIUM, HEAVY, VERY_HEAVY)

    /** "None" on the Flow today slider: no bleeding today. Never stored as a day; it takes today's mark off. */
    const val NONE_LABEL = "None"
    fun isNoneLabel(label: String): Boolean = label.trim().equals(NONE_LABEL, ignoreCase = true)

    /** The Flow today slider, lightest to heaviest. */
    val SLIDER_LABELS = listOf(NONE_LABEL) + FLOWS.map { label(it) }

    /** Days kept: about three years of periods with their spotting. Older days fall off first. */
    const val MAX_DAYS = 600

    /** Period length bounds for predictions (ACOG: 2–7 days is typical; up to 10 is still tracked as a period). */
    const val MIN_LENGTH = 2
    const val MAX_LENGTH = 10

    /** How many recent periods the learned period length averages (as Clue does). */
    const val LEARN_FROM = 6

    private val DATE = Regex("""\d{4}-\d{2}-\d{2}""")

    data class Period(val start: String, val lastDay: String, val lengthDays: Int, val loggedDays: Int)

    fun isBleeding(flow: String?): Boolean = flow == LIGHT || flow == MEDIUM || flow == HEAVY || flow == VERY_HEAVY

    /** "Medium" for "medium": the label the screens show (and translate). */
    fun label(flow: String): String = flow.replaceFirstChar { it.uppercase() }

    /** "medium" from "Medium" (the Flow today slider's labels), or null for anything else. */
    fun fromLabel(label: String): String? = label.trim().lowercase().takeIf { it in FLOWS }

    fun validDate(ymd: String): Boolean =
        DATE.matches(ymd) && runCatching { SeasonDates.ofEpochDay(SeasonDates.epochDay(ymd)) == ymd }.getOrDefault(false)

    fun parse(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        val out = sortedMapOf<String, String>()
        for (part in raw.split('|')) {
            val i = part.indexOf(':')
            if (i <= 0) continue
            val d = part.substring(0, i).trim()
            val f = part.substring(i + 1).trim().lowercase()
            if (f in FLOWS && validDate(d)) out[d] = f
        }
        return out
    }

    fun serialize(days: Map<String, String>): String =
        clean(days).entries.toList().takeLast(MAX_DAYS).joinToString("|") { "${it.key}:${it.value}" }

    /** Valid dates and flows only, sorted by date. */
    fun clean(days: Map<String, String>): Map<String, String> =
        days.filter { (d, f) -> f in FLOWS && validDate(d) }.toSortedMap()

    /**
     * The periods in [days], oldest first: runs of light-or-heavier days in a row (one full day without such bleeding
     * ends a run), with a run that starts fewer than [CycleSigns.SAME_PERIOD_DAYS] days after the previous period's
     * first day folded into that period. [Period.lengthDays] counts from the first to the last bleeding day, so a day
     * she forgot to log in the middle doesn't shorten it; [Period.loggedDays] counts the days she actually logged.
     */
    fun periods(days: Map<String, String>, confirmed: Set<String> = emptySet()): List<Period> {
        val bleeding = days.filter { (d, f) -> isBleeding(f) && validDate(d) }.keys.sorted()
        val runs = ArrayList<MutableList<String>>()
        for (d in bleeding) {
            val run = runs.lastOrNull()
            // A day she confirmed as a new period always starts one, even right after other bleeding days.
            if (run != null && SeasonDates.daysBetween(run.last(), d) == 1 && d !in confirmed) run += d else runs += mutableListOf(d)
        }
        val out = ArrayList<Period>()
        for (run in runs) {
            val prev = out.lastOrNull()
            if (prev != null && run.first() !in confirmed && SeasonDates.daysBetween(prev.start, run.first()) < CycleSigns.SAME_PERIOD_DAYS) {
                val last = maxOf(prev.lastDay, run.last())
                out[out.lastIndex] = Period(prev.start, last, SeasonDates.daysBetween(prev.start, last) + 1, prev.loggedDays + run.size)
            } else {
                out += Period(run.first(), run.last(), run.size, run.size)
            }
        }
        return out
    }

    /**
     * Every period start: the starts the logged days give, plus the legacy starts (periods logged before days were kept)
     * that have no logged light-or-heavier day within [CycleSigns.SAME_PERIOD_DAYS] days, so a period she has since
     * logged day by day isn't counted twice. Sorted, same-period starts folded together.
     */
    fun starts(days: Map<String, String>, legacyStarts: List<String>, confirmed: Set<String> = emptySet()): List<String> {
        val bleeding = days.filter { (d, f) -> isBleeding(f) && validDate(d) }.keys
        val conf = confirmed.filter { isBleeding(days[it]) }.toSet()
        val kept = legacyStarts.filter { validDate(it) }.filter { l ->
            bleeding.none { d -> abs(SeasonDates.daysBetween(l, d)) < CycleSigns.SAME_PERIOD_DAYS } &&
                // A start logged earlier just before a confirmed new period was a guess: the new period replaces it.
                conf.none { c -> SeasonDates.daysBetween(l, c) in 1 until CycleSigns.SAME_PERIOD_DAYS }
        }
        return mergeKeeping(periods(days, conf).map { it.start } + kept, conf)
    }

    /** Like CycleSigns.mergeStarts (same-period starts folded together), except a [confirmed] new start is never folded. */
    fun mergeKeeping(starts: List<String>, confirmed: Set<String>): List<String> {
        val out = mutableListOf<String>()
        for (s in starts.filter { validDate(it) }.distinct().sorted()) {
            val prev = out.lastOrNull()
            if (prev == null || s in confirmed || SeasonDates.daysBetween(prev, s) >= CycleSigns.SAME_PERIOD_DAYS) out += s
        }
        return out
    }

    /** What the day would join: the period that started [start], [gap] days before it. */
    data class Fold(val start: String, val gap: Int)

    /**
     * When marking [date] with real flow would fold it into an earlier period (it starts 2–9 days after one and the day
     * before it isn't a bleeding day), that period: the app then asks "Is this a new period?". Null when it is clearly
     * a day 2 (the day before bled) or clearly a new period (no start in the 9 days before). [shownDays] are the days a
     * legacy period is shown with.
     */
    fun foldsInto(days: Map<String, String>, legacyStarts: List<String>, confirmed: Set<String>, shownDays: Set<String>, date: String): Fold? {
        if (!validDate(date) || isBleeding(days[date])) return null
        // Only real bleeding the day before makes it clearly a day 2. A lighter day (a start logged by itself, often a
        // guess) doesn't: her real start can be a few days after a guess, so she is asked. ([shownDays] isn't needed here.)
        val before = SeasonDates.plusDays(date, -1)
        if (isBleeding(days[before])) return null
        val start = (periods(days, confirmed).map { it.start } + legacyStarts)
            .filter { it < date && SeasonDates.daysBetween(it, date) in 2 until CycleSigns.SAME_PERIOD_DAYS }.maxOrNull() ?: return null
        return Fold(start, SeasonDates.daysBetween(start, date))
    }

    /**
     * The saved starts that the logged days don't explain: periods logged before days were kept (or brought in without
     * their days). [stored] is PERIOD_STARTS with LAST_PERIOD; every saved start is either one the days give or one of these.
     */
    fun legacyStarts(stored: List<String>, days: Map<String, String>, confirmed: Set<String> = emptySet()): List<String> {
        val derived = periods(days, confirmed).map { it.start }.toSet()
        // A start logged by itself just before a confirmed new period was a guess the new period replaced.
        return mergeKeeping(stored.filter { validDate(it) }, confirmed).filter { l ->
            l !in derived && confirmed.none { c -> SeasonDates.daysBetween(l, c) in 1 until CycleSigns.SAME_PERIOD_DAYS }
        }
    }

    /** Confirmed new starts, as kept in PrefKeys.PERIOD_NEW_STARTS ("yyyy-MM-dd|…"). */
    fun parseStarts(raw: String?): Set<String> = (raw ?: "").split('|').filter { validDate(it) }.toSet()
    fun serializeStarts(s: Set<String>): String = s.filter { validDate(it) }.sorted().takeLast(48).joinToString("|")

    /**
     * The usual period length: the average of the last [LEARN_FROM] periods with at least 2 logged days, rounded and
     * kept to [MIN_LENGTH]..[MAX_LENGTH]; [fallback] when there are none. With [today] given, a period that may still be
     * going on (its last day is today or yesterday) is left out, so day 2 of this period doesn't pull the average down.
     */
    fun learnedPeriodLength(periods: List<Period>, fallback: Int, today: String? = null): Int {
        val done = periods.filter { it.loggedDays >= 2 }
            .filter { today == null || SeasonDates.daysBetween(it.lastDay, today) > 1 }
            .takeLast(LEARN_FROM)
        if (done.isEmpty()) return fallback
        return done.map { it.lengthDays }.average().roundToInt().coerceIn(MIN_LENGTH, MAX_LENGTH)
    }

    /** The days to mark when she logs a period starting on [start]: her usual length from it, never after [today]. */
    fun prefill(start: String, periodLength: Int, today: String): List<String> {
        if (!validDate(start) || !validDate(today) || start > today) return emptyList()
        return (0 until periodLength.coerceIn(1, MAX_LENGTH)).map { SeasonDates.plusDays(start, it) }.filter { it <= today }
    }

    /**
     * The days shown for a legacy period: its start and her usual length, never after [today] and stopping before the
     * next period's start. Shown lighter ("logged earlier"); they become real days only when she edits one.
     */
    fun legacyDays(start: String, periodLength: Int, today: String, allStarts: List<String>): List<String> {
        val next = allStarts.filter { it > start }.minOrNull()
        return prefill(start, periodLength, today).filter { next == null || it < next }
    }

    /** Each day a legacy period is shown with, and the start it belongs to. */
    fun shownLegacy(legacy: List<String>, days: Map<String, String>, confirmed: Set<String>, periodLength: Int, today: String): Map<String, String> {
        val all = (legacy + periods(days, confirmed).map { it.start }).distinct()
        val out = HashMap<String, String>()
        for (l in legacy) legacyDays(l, periodLength, today, all).forEach { d -> if (d !in days) out[d] = l }
        return out
    }

    /** True when [date] would start a new period: no light-or-heavier day logged in the [CycleSigns.SAME_PERIOD_DAYS] days before it. */
    fun startsNewPeriod(days: Map<String, String>, date: String): Boolean =
        (1 until CycleSigns.SAME_PERIOD_DAYS).none { isBleeding(days[SeasonDates.plusDays(date, -it)]) }

    /** What she's editing: the days, the legacy periods that became real days (or were removed) while she edited, and
     *  the days she confirmed as new periods. */
    data class Draft(val days: Map<String, String>, val converted: Set<String> = emptySet(), val newStarts: Set<String> = emptySet())

    /** Turns each legacy period within [CycleSigns.SAME_PERIOD_DAYS] days of [date] into real days (medium where none logged). */
    fun convertNear(draft: Draft, legacy: List<String>, date: String, periodLength: Int, today: String): Draft {
        val near = legacy.filter { it !in draft.converted && abs(SeasonDates.daysBetween(it, date)) < CycleSigns.SAME_PERIOD_DAYS }
        if (near.isEmpty()) return draft
        val days = draft.days.toMutableMap()
        val all = (legacy + periods(draft.days).map { it.start }).distinct()
        for (l in near) legacyDays(l, periodLength, today, all).forEach { d -> if (d !in days) days[d] = MEDIUM }
        return draft.copy(days = days.toSortedMap(), converted = draft.converted + near)
    }

    /**
     * One tap on [date] in the period calendar. A marked day is unmarked; an unmarked day is marked with [flow], and when
     * it starts a new period (and isn't spotting) the following days up to her usual length are marked too, never past
     * [today] (as Flo does: she can untap any of them). A legacy period near the day becomes real days first, so
     * editing it never moves or loses its start. Future days can't be marked.
     */
    fun tap(draft: Draft, legacy: List<String>, date: String, flow: String, periodLength: Int, today: String): Draft {
        if (!validDate(date) || date > today || flow !in FLOWS) return draft
        val d0 = convertNear(draft, legacy, date, periodLength, today)
        val days = d0.days.toMutableMap()
        // A lighter day (a period logged earlier) she taps becomes a real day: the tap confirms it, it never unmarks it
        // (unmarking it moved that period's start a day later). Press and hold removes a period logged earlier.
        if (date in days && date !in draft.days) return d0.copy(days = (days + (date to flow)).toSortedMap())
        if (date in days) {
            days.remove(date)
            return d0.copy(days = days.toSortedMap(), newStarts = d0.newStarts - date)
        }
        val newPeriod = isBleeding(flow) && startsNewPeriod(days, date)
        days[date] = flow
        if (newPeriod) prefill(date, periodLength, today).forEach { d -> if (d !in days) days[d] = MEDIUM }
        return d0.copy(days = days.toSortedMap())
    }

    /**
     * "Yes, a new period" for [date]: it is marked with [flow] as a confirmed new start and her usual length is filled in
     * from it (never past [today]). Nothing earlier is turned into days: an earlier start logged by itself was a guess.
     */
    fun tapNewPeriod(draft: Draft, date: String, flow: String, periodLength: Int, today: String): Draft {
        if (!validDate(date) || date > today) return draft
        val days = draft.days.toMutableMap()
        days[date] = if (isBleeding(flow)) flow else MEDIUM
        prefill(date, periodLength, today).forEach { d -> if (d !in days) days[d] = MEDIUM }
        return draft.copy(days = days.toSortedMap(), newStarts = draft.newStarts + date)
    }

    /** Removes a legacy period (logged earlier, start only) from the draft: it won't be saved as a start again. */
    fun removeLegacy(draft: Draft, start: String): Draft = draft.copy(converted = draft.converted + start)

    /** Sets the flow of a day already marked (the flow chooser). */
    fun setFlow(draft: Draft, date: String, flow: String): Draft =
        if (date in draft.days && flow in FLOWS) draft.copy(days = (draft.days + (date to flow)).toSortedMap()) else draft

    /**
     * "Log period start" on [date] (from imports, reminders and older screens): the day is marked, a legacy period it
     * belongs to becomes real days, and when it starts a new period her usual length is marked from it (never past
     * [today]). A day 2 or 3 stays part of the period already logged.
     */
    fun logStart(draft: Draft, legacy: List<String>, date: String, periodLength: Int, today: String): Draft {
        if (!validDate(date) || date > today) return draft
        val d0 = convertNear(draft, legacy.filter { SeasonDates.daysBetween(it, date) in 0 until CycleSigns.SAME_PERIOD_DAYS }, date, periodLength, today)
        val days = d0.days.toMutableMap()
        val newPeriod = startsNewPeriod(days, date)
        if (!isBleeding(days[date])) days[date] = MEDIUM
        if (newPeriod) prefill(date, periodLength, today).forEach { d -> if (d !in days) days[d] = MEDIUM }
        return d0.copy(days = days.toSortedMap())
    }

    /**
     * Today's flow from the Flow today slider: the day is set to [flow]. Real flow inside a legacy period turns that
     * period into real days first, so the period keeps its start; spotting changes no period.
     */
    fun logFlow(draft: Draft, legacy: List<String>, date: String, flow: String, periodLength: Int, today: String): Draft {
        if (!validDate(date) || date > today || flow !in FLOWS) return draft
        val d0 = if (isBleeding(flow))
            convertNear(draft, legacy.filter { SeasonDates.daysBetween(it, date) in 0 until CycleSigns.SAME_PERIOD_DAYS }, date, periodLength, today)
        else draft
        return d0.copy(days = (d0.days + (date to flow)).toSortedMap())
    }

    /** The days of the period that starts on [start] (from its first to its last bleeding day, spotting inside it too) removed. */
    fun removePeriod(days: Map<String, String>, start: String, confirmed: Set<String> = emptySet()): Map<String, String> {
        val p = periods(days, confirmed).firstOrNull { it.start == start } ?: return days
        return days.filterKeys { it < p.start || it > p.lastDay }.toSortedMap()
    }

    // ── One source of truth ─────────────────────────────────────────────────

    /** Days older than this are ignored (the calendar goes back two years). */
    const val MAX_BACK_DAYS = 730

    /** Everything worked out from the period days, confirmed new starts and the legacy starts left, in one go. */
    data class Derived(
        val days: Map<String, String>, val confirmed: Set<String>, val starts: List<String>, val allStarts: Int,
        val lastPeriod: String, val cycleLength: Int, val periodLength: Int,
    )

    /**
     * The single derivation every save goes through: valid days on or before [today] and within two years; confirmed
     * starts that are still bleeding days; the starts (last 24); the cycle length learned from them, changed only when
     * the starts changed ([prevStarts]); the period length (2–10). Deriving its own result again gives the same result.
     */
    fun derive(days: Map<String, String>, legacy: List<String>, confirmed: Set<String>, today: String,
               prevStarts: List<String>, prevCycleLength: Int, prevPeriodLength: Int): Derived {
        val from = SeasonDates.plusDays(today, -MAX_BACK_DAYS)
        val clean = clean(days).filterKeys { it in from..today }.entries.toList().takeLast(MAX_DAYS)
            .associate { it.key to it.value }.toSortedMap()
        val conf = confirmed.filter { isBleeding(clean[it]) }.toSet()
        val leg = legacy.filter { validDate(it) && it in from..today }
        val all = starts(clean, leg, conf)
        val st = all.takeLast(24)
        val cyc = if (st != mergeKeeping(prevStarts, conf).takeLast(24)) CycleSigns.predictedCycleLength(st, prevCycleLength)
            else prevCycleLength.coerceIn(15, 90)
        val pl = learnedPeriodLength(periods(clean, conf), prevPeriodLength.coerceIn(MIN_LENGTH, MAX_LENGTH), today)
        return Derived(clean, conf, st, all.size, st.lastOrNull() ?: "", cyc.coerceIn(15, 90), pl)
    }

    /**
     * 1-based day of the cycle: today − the latest start + 1. A late period keeps counting (day 31 of 28), and so does a
     * long gap (no made-up rollover; see [longGap]). Never below 1, whatever is stored.
     */
    fun cycleDay(lastStart: String, cycleLength: Int, today: String): Int {
        if (cycleLength <= 0 || !validDate(lastStart) || !validDate(today)) return 1
        val diff = SeasonDates.daysBetween(lastStart, today)
        if (diff < 0) return 1
        // Never rolled over into a made-up new cycle: a long gap keeps counting "day N since your last period".
        return diff + 1
    }

    /** More than the cycle length and [CycleSigns.LATE_MAX_DAYS] past the latest start: she has most likely stopped
     *  logging, so no dates are predicted (the day keeps counting since the last period). */
    fun longGap(lastStart: String, cycleLength: Int, today: String): Boolean =
        validDate(lastStart) && validDate(today) && SeasonDates.daysBetween(lastStart, today) >= cycleLength.coerceAtLeast(1) + CycleSigns.LATE_MAX_DAYS

    /**
     * The calendar's tap history: tapping the same day again right after puts back exactly what was there before (the
     * days a new period filled in included); any other change starts afresh.
     */
    data class Edit(val draft: Draft, val lastDay: String? = null, val before: Draft? = null)

    fun retap(e: Edit, day: String, change: (Draft) -> Draft): Edit =
        if (e.lastDay == day && e.before != null) Edit(e.before) else Edit(change(e.draft), day, e.draft)
}
