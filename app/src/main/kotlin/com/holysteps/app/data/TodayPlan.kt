package com.holysteps.app.data

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The "Today" card (owner-approved Dec 18, 2026; TODAY-SPEC.md, the contract shared with the iPhone and the web app):
 * three linked steps for the day (Word or Thought, Walk, Care), worked out on this phone from what is already on it.
 * No new permission, nothing sent anywhere, no AI call.
 *
 * Pure Kotlin with no Android in it, so the shared test vectors V1 to V11 run on a computer (TodayPlanTest). The ids
 * and the order of the rules must stay the same in all three apps.
 */
object TodayPlan {
    const val FAITH = "faith"
    const val FITNESS = "fitness"
    const val CYCLE = "cycle"
    const val WELLNESS = "wellness"
    const val COMPLETE = "complete"
    val ALL_PLANS: Set<String> = setOf(FAITH, FITNESS, CYCLE, WELLNESS)

    const val MODE_FAITH = "faith"
    const val MODE_WELLNESS = "wellness"

    val PHASES: List<String> = listOf("menstrual", "follicular", "ovulation", "luteal")

    const val FREE_WALK_MINUTES = 10
    const val MAX_WALK_MINUTES = 45
    const val SHORT_NIGHT_HOURS = 6.0
    const val SHORT_NIGHT_WALK_MINUTES = 15
    /** The person may change today's suggested minutes: 5 to 60, in steps of 5. */
    const val MIN_CHOSEN_MINUTES = 5
    const val MAX_CHOSEN_MINUTES = 60
    const val MINUTES_STEP = 5
    const val THOUGHTS = 30
    const val GENERAL_TIPS = 14
    const val TIPS_PER_GROUP = 3

    /** A reading plan or devotional the person is part-way through. [kind] is "plan" or "devotional". */
    data class Reading(val kind: String, val id: String, val nextDay: Int)

    data class Input(
        /** The local calendar day, yyyy-mm-dd. */
        val date: String,
        /** 1..366. */
        val dayOfYear: Int,
        /** [MODE_FAITH] or [MODE_WELLNESS]. */
        val mode: String = MODE_FAITH,
        val teen: Boolean = false,
        /** A Kids Profile: no card at all. */
        val kids: Boolean = false,
        /** The plans open now among faith, fitness, cycle and wellness. */
        val access: Set<String> = emptySet(),
        /** A free week is running: all four plans are open. */
        val freeWeek: Boolean = false,
        /** This account had a free week and it is over. The spec's "has had a free week that ended". */
        val freeWeekEnded: Boolean = false,
        /** Minutes walked on each of 7 days, oldest first; no data is all zeros. */
        val walkMinutesLast7: List<Double> = emptyList(),
        val readingInProgress: Reading? = null,
        /** One of [PHASES], worked out only from dates the person logged; null when Cycle isn't used (or a teen hasn't set it up). */
        val cyclePhase: String? = null,
        /** Last night, only when a watch or Health source already gives it. */
        val sleepHours: Double? = null,
        /** "advent", "lent" or null. Carried for the screens; no rule reads it. */
        val season: String? = null,
        /** The person's sex is female (only used to choose which plan the line after a free week names). */
        val female: Boolean = false,
    )

    /** [kind] "reading" | "verse" | "thought"; [audio] "full" | "sample" | "none". */
    data class Word(val kind: String, val refId: String, val audio: String)
    /** [pace] "easy" | "steady". */
    data class Walk(val minutes: Int, val pace: String, val adaptive: Boolean)
    /** [matched] "cycle" | "sleep" | "general". */
    data class Care(val tipId: String, val matched: String)
    /** [plan] "faith" | "fitness" | "cycle" | "complete". */
    data class Upsell(val plan: String, val lineId: String)
    data class Plan(val word: Word, val walk: Walk, val care: Care, val upsell: Upsell?)

    /** True when [date] (yyyy-mm-dd) is a Sunday on the local calendar. */
    fun isSunday(date: String): Boolean =
        runCatching { LocalDate.parse(date).dayOfWeek == DayOfWeek.SUNDAY }.getOrDefault(false)

    /** Nearest 5, halves up (22.5 gives 25), the same as the iPhone and the web app. */
    internal fun roundTo5(x: Double): Int = (Math.floor(x / 5.0 + 0.5) * 5).toInt()

    /** The adaptive walk: 10% over the 7-day mean, to the nearest 5, kept between 10 and 45 minutes. */
    fun adaptiveMinutes(walkMinutesLast7: List<Double>): Int {
        val days = walkMinutesLast7.map { if (it.isNaN() || it < 0.0) 0.0 else it }
        val avg = if (days.isEmpty()) 0.0 else days.sum() / days.size
        return roundTo5(avg * 1.1).coerceIn(FREE_WALK_MINUTES, MAX_WALK_MINUTES)
    }

    /** Today's minutes after the person moves them one step up or down ([delta] +1 or -1): 5 to 60, on a multiple of 5. */
    fun adjustMinutes(current: Int, delta: Int): Int {
        val base = current.coerceIn(MIN_CHOSEN_MINUTES, MAX_CHOSEN_MINUTES)
        val snapped = if (delta > 0) base / MINUTES_STEP * MINUTES_STEP else (base + MINUTES_STEP - 1) / MINUTES_STEP * MINUTES_STEP
        return (snapped + Integer.signum(delta) * MINUTES_STEP).coerceIn(MIN_CHOSEN_MINUTES, MAX_CHOSEN_MINUTES)
    }

    /** The minutes that count today: the person's own choice when they made one ([chosen] > 0), else the suggestion. */
    fun walkMinutesFor(suggested: Int, chosen: Int): Int =
        if (chosen > 0) chosen.coerceIn(MIN_CHOSEN_MINUTES, MAX_CHOSEN_MINUTES) else suggested

    /** The day's plan, or null for a Kids Profile (no card). The rules run in the spec's order. */
    fun buildToday(input: Input): Plan? {
        if (input.kids) return null
        val access = if (input.freeWeek) ALL_PLANS else input.access.filter { it in ALL_PLANS }.toSet()
        val wellnessMode = input.mode == MODE_WELLNESS
        val day = input.dayOfYear
        val phase = input.cyclePhase?.takeIf { it in PHASES }
        val shortNight = input.sleepHours != null && input.sleepHours < SHORT_NIGHT_HOURS && (FITNESS in access || WELLNESS in access)

        // 1. Word
        val sundayAudio = if (isSunday(input.date)) "sample" else "none"
        val reading = input.readingInProgress
        val word = when {
            wellnessMode -> Word("thought", "thought-" + Math.floorMod(day, THOUGHTS), if (access.isNotEmpty()) "full" else sundayAudio)
            reading != null -> Word("reading", reading.id + ":" + reading.nextDay, if (FAITH in access) "full" else sundayAudio)
            else -> Word("verse", "votd-$day", if (FAITH in access) "full" else sundayAudio)
        }

        // 2. Walk
        val adaptive = FITNESS in access
        var minutes = if (adaptive) adaptiveMinutes(input.walkMinutesLast7) else FREE_WALK_MINUTES
        var pace = "steady"
        if (shortNight) { minutes = minOf(minutes, SHORT_NIGHT_WALK_MINUTES); pace = "easy" }
        // The cycle phase never changes the walk (patent and legal check, Dec 18): it only picks a Care text tip below.
        val walk = Walk(minutes, pace, adaptive)

        // 3. Care (a teen's cycle tips come from their own list)
        val n = Math.floorMod(day, TIPS_PER_GROUP)
        val care = when {
            CYCLE in access && phase != null -> Care((if (input.teen) "teen-cycle-" else "cycle-") + phase + "-" + n, "cycle")
            shortNight -> Care("sleep-$n", "sleep")
            else -> Care("general-" + Math.floorMod(day, GENERAL_TIPS), "general")
        }

        return Plan(word, walk, care, upsell(input, access))
    }

    /** The one line after a free week has ended. Never in Teen Mode (no purchases there), never while a free week runs. */
    private fun upsell(input: Input, access: Set<String>): Upsell? {
        if (input.teen || input.freeWeek || !input.freeWeekEnded || access.containsAll(ALL_PLANS)) return null
        val missing = listOf(FAITH, FITNESS, CYCLE).count { it !in access }
        return when {
            FITNESS !in access -> Upsell(FITNESS, "walk-adapts")
            FAITH !in access && input.mode == MODE_FAITH -> Upsell(FAITH, "word-audio")
            input.female && CYCLE !in access -> Upsell(CYCLE, "care-matches")
            missing >= 2 -> Upsell(COMPLETE, "all-three")
            else -> null
        }
    }

    /** Every tip id the rules can give, so the words (and their translations) can be checked to cover all of them. */
    val TIP_IDS: List<String> =
        (0 until GENERAL_TIPS).map { "general-$it" } +
            (0 until TIPS_PER_GROUP).map { "sleep-$it" } +
            PHASES.flatMap { p -> (0 until TIPS_PER_GROUP).map { "cycle-$p-$it" } } +
            PHASES.flatMap { p -> (0 until TIPS_PER_GROUP).map { "teen-cycle-$p-$it" } }

    val THOUGHT_IDS: List<String> = (0 until THOUGHTS).map { "thought-$it" }

    val UPSELL_LINE_IDS: List<String> = listOf("walk-adapts", "word-audio", "care-matches", "all-three")

    // ── Usage events: fixed ids only, never any content ─────────────────────────────────────────────────────
    const val EV_OPEN = "today_open"
    const val EV_WORD_DONE = "today_word_done"
    const val EV_WALK_DONE = "today_walk_done"
    const val EV_CARE_DONE = "today_care_done"
    const val EV_COMPLETE = "today_complete"
    const val EV_UPSELL_SHOWN = "today_upsell_shown"
    const val EV_UPSELL_TAP = "today_upsell_tap"
    val EVENTS: List<String> = listOf(EV_OPEN, EV_WORD_DONE, EV_WALK_DONE, EV_CARE_DONE, EV_COMPLETE, EV_UPSELL_SHOWN, EV_UPSELL_TAP)
}

/**
 * What the person has done on the Today card, per local day, and the streak. Pure (TodayProgressTest): the phone side
 * ([TodayStore]) only decides where the text lives. Nothing here says which verse, tip or thought it was.
 */
object TodayProgress {
    enum class Step { WORD, WALK, CARE }

    /** [completedAt] is when the third step was ticked (ms since 1970), 0 while the day isn't complete. */
    data class Day(val wordDone: Boolean = false, val walkDone: Boolean = false, val careDone: Boolean = false, val completedAt: Long = 0L,
                   /** The minutes the person chose for this day's walk; 0 = the suggestion as it is. */
                   val walkMinutes: Int = 0) {
        val complete: Boolean get() = wordDone && walkDone && careDone
        val doneCount: Int get() = listOf(wordDone, walkDone, careDone).count { it }
        fun done(step: Step): Boolean = when (step) { Step.WORD -> wordDone; Step.WALK -> walkDone; Step.CARE -> careDone }
    }

    /** Days kept: a streak can't be longer than this, and older days are dropped as new ones are written. */
    const val KEEP_DAYS = 400

    /** What changed with a tick, for the usage events: the step newly done, and whether that completed the day. */
    data class Change(val days: Map<String, Day>, val stepDone: Boolean, val dayCompleted: Boolean)

    /** Ticks [step] for [date]. Ticking a done step changes nothing; the day's [Day.completedAt] is set once. */
    fun tick(days: Map<String, Day>, date: String, step: Step, now: Long): Change {
        val was = days[date] ?: Day()
        if (was.done(step)) return Change(days, stepDone = false, dayCompleted = false)
        var d = when (step) {
            Step.WORD -> was.copy(wordDone = true)
            Step.WALK -> was.copy(walkDone = true)
            Step.CARE -> was.copy(careDone = true)
        }
        val completed = d.complete && was.completedAt == 0L
        if (completed) d = d.copy(completedAt = now)
        return Change(prune(days + (date to d), date), stepDone = true, dayCompleted = completed)
    }

    /** Takes a hand-made tick back (a step ticked by mistake). A complete day is no longer complete. */
    fun untick(days: Map<String, Day>, date: String, step: Step): Map<String, Day> {
        val was = days[date] ?: return days
        if (!was.done(step)) return days
        val d = when (step) {
            Step.WORD -> was.copy(wordDone = false)
            Step.WALK -> was.copy(walkDone = false)
            Step.CARE -> was.copy(careDone = false)
        }.copy(completedAt = 0L)
        return days + (date to d)
    }

    /** Keeps the person's own minutes for [date] (see [TodayPlan.adjustMinutes]). */
    fun setWalkMinutes(days: Map<String, Day>, date: String, minutes: Int): Map<String, Day> =
        prune(days + (date to (days[date] ?: Day()).copy(walkMinutes = minutes.coerceIn(TodayPlan.MIN_CHOSEN_MINUTES, TodayPlan.MAX_CHOSEN_MINUTES))), date)

    /** True when the walk step should tick itself: today's recorded walking has reached the day's minutes. */
    fun walkReached(walkedMinutes: Double, targetMinutes: Int): Boolean = targetMinutes > 0 && walkedMinutes >= targetMinutes

    /**
     * Consecutive local days with all three steps done. Today counts once it is done; until then the streak is the run
     * that ended yesterday, so an unfinished today never shows as a broken streak. A skipped day ends the run.
     */
    fun streak(days: Map<String, Day>, today: String): Int {
        var d = runCatching { LocalDate.parse(today) }.getOrNull() ?: return 0
        if (days[d.toString()]?.complete != true) d = d.minusDays(1)
        var n = 0
        while (n < KEEP_DAYS && days[d.toString()]?.complete == true) { n++; d = d.minusDays(1) }
        return n
    }

    private fun prune(days: Map<String, Day>, today: String): Map<String, Day> {
        if (days.size <= KEEP_DAYS) return days
        val keep = days.keys.sorted().takeLast(KEEP_DAYS).toSet()
        return days.filterKeys { it in keep || it == today }
    }

    private val DATE = Regex("""^\d{4}-\d{2}-\d{2}$""")

    /** One line per day: "yyyy-mm-dd|w|k|c|completedAt|minutes" with 1 or 0 for word, walk and care (minutes 0 = not changed). */
    fun serialize(days: Map<String, Day>): String = days.entries.sortedBy { it.key }.takeLast(KEEP_DAYS).joinToString("\n") { (k, d) ->
        "$k|${if (d.wordDone) 1 else 0}|${if (d.walkDone) 1 else 0}|${if (d.careDone) 1 else 0}|${d.completedAt}|${d.walkMinutes}"
    }

    /** Lines that aren't a day (a damaged or foreign store) are left out, never guessed. */
    fun parse(raw: String?): Map<String, Day> {
        val out = LinkedHashMap<String, Day>()
        for (line in raw.orEmpty().lineSequence()) {
            val p = line.trim().split('|')
            if (p.size !in 5..6 || !DATE.matches(p[0]) || p.subList(1, 4).any { it != "0" && it != "1" }) continue
            val at = p[4].toLongOrNull()?.coerceAtLeast(0L) ?: continue
            val mins = p.getOrNull(5)?.toIntOrNull()?.takeIf { it in TodayPlan.MIN_CHOSEN_MINUTES..TodayPlan.MAX_CHOSEN_MINUTES } ?: 0
            val d = Day(p[1] == "1", p[2] == "1", p[3] == "1", at, mins)
            out[p[0]] = if (d.complete) d else d.copy(completedAt = 0L)
        }
        return out
    }
}
