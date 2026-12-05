package com.holysteps.app.data

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Fertility signs, pregnancy weeks, and "is this normal?" for the Cycle tab.
 *
 * Signs: basal body temperature (°F, taken on waking), cervical mucus, and sex (protected or not), one entry a day.
 * They sharpen the ovulation estimate: a positive ovulation test beats a temperature shift, which beats the mucus
 * peak, which beats the calendar. Everything stays on the phone.
 */
object CycleSigns {
    enum class Mucus(val label: String, val fertile: Int) { DRY("Dry", 0), STICKY("Sticky", 1), CREAMY("Creamy", 2), WATERY("Watery", 3), EGG_WHITE("Egg white (stretchy)", 4) }
    enum class Sex(val label: String) { NONE("None"), PROTECTED("Protected"), UNPROTECTED("Unprotected") }

    /**
     * [skinC] is the night's skin temperature change (°C from the wearer's own baseline) that a ring or watch shared
     * through Health Connect. It only helps confirm ovulation after the fact; it is never a contraceptive signal.
     */
    data class Day(val date: String, val bbtF: Double? = null, val mucus: Mucus? = null, val sex: Sex? = null, val skinC: Double? = null) {
        val isEmpty: Boolean get() = bbtF == null && mucus == null && sex == null && skinC == null
    }

    const val MAX_DAYS = 400

    fun serialize(days: Collection<Day>): String = JSONArray().also { a ->
        days.sortedBy { it.date }.takeLast(MAX_DAYS).forEach { d ->
            a.put(JSONObject().put("d", d.date).apply {
                d.bbtF?.let { put("t", it) }; d.mucus?.let { put("m", it.name) }; d.sex?.let { put("s", it.name) }; d.skinC?.let { put("k", it) }
            })
        }
    }.toString()

    fun parse(raw: String?): Map<String, Day> = try {
        val a = JSONArray(raw ?: "[]")
        (0 until minOf(a.length(), MAX_DAYS)).mapNotNull { i ->
            val o = a.optJSONObject(i) ?: return@mapNotNull null
            val d = o.optString("d"); if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(d)) return@mapNotNull null
            Day(d, o.optDouble("t").takeIf { !it.isNaN() && it in 94.0..101.5 },
                Mucus.values().firstOrNull { it.name == o.optString("m") }, Sex.values().firstOrNull { it.name == o.optString("s") },
                o.optDouble("k").takeIf { !it.isNaN() && it in -3.0..3.0 })
        }.associateBy { it.date }
    } catch (_: Exception) { emptyMap() }

    /**
     * Temperature shift by the "three over six" rule as the symptothermal method (Sensiplan) states it: three readings in
     * a row above the highest of the six before them (the cover line), the third at least 0.2 °C (0.36 °F) above it.
     * Returns the first high day and the third high day, or null.
     */
    fun bbtShift(days: Map<String, Day>, from: String, to: String): Pair<String, String>? {
        val temps = days.values.filter { it.bbtF != null && it.date >= from && it.date <= to }.sortedBy { it.date }
        for (i in 6..temps.size - 3) {
            val cover = temps.subList(i - 6, i).maxOf { it.bbtF!! }
            if ((0..2).all { temps[i + it].bbtF!! > cover } && temps[i + 2].bbtF!! >= cover + 0.36) return temps[i].date to temps[i + 2].date
        }
        return null
    }

    /**
     * The same three-over-six rule on a ring's or watch's nightly skin temperature change. The rule only compares
     * readings with each other, so the change (°C) is put on a °F scale around a usual waking temperature first.
     */
    fun skinShift(days: Map<String, Day>, from: String, to: String): Pair<String, String>? {
        val asF = days.values.filter { it.skinC != null }.associate { it.date to Day(it.date, bbtF = 97.5 + it.skinC!! * 1.8) }
        return bbtShift(asF, from, to)
    }

    /** Ovulation from the temperature shift: the day before the first high reading. */
    fun bbtOvulation(days: Map<String, Day>, from: String, to: String): String? =
        bbtShift(days, from, to)?.let { SeasonDates.plusDays(it.first, -1) }

    /**
     * The days to treat as fertile when avoiding pregnancy, following the symptothermal rules (Frank-Herrmann et al.,
     * Hum Reprod 2007) where signs exist, and Wilcox, Dunson & Baird (BMJ 2000) where only dates do.
     * Start: cycle day 6 (the "first 5 days" rule, only for cycles of 26 days or more; shorter cycles start on day 1),
     * or the first day any mucus is seen, if earlier.
     * End: the evening of the third high temperature and the third day after the mucus peak, whichever is later
     * (temperature or mucus alone use their own); an ovulation test alone, two days after the estimated ovulation;
     * dates alone, cycle day 21 or the day after predicted ovulation, whichever is later.
     */
    fun avoidWindow(lastStart: String, cycleLen: Int, predictedOv: String, lhDays: Set<String>, days: Map<String, Day>): Triple<String, String, Source> {
        var start = if (cycleLen < 26) lastStart else SeasonDates.plusDays(lastStart, 5)
        days.values.filter { it.mucus != null && it.mucus != Mucus.DRY && it.date >= lastStart && it.date < start }
            .minByOrNull { it.date }?.let { start = it.date }
        val from = SeasonDates.plusDays(predictedOv, -10); val to = SeasonDates.plusDays(predictedOv, 8)
        val t3 = bbtShift(days, maxOf(from, lastStart), to)?.second
        val peak = mucusPeak(days, maxOf(from, lastStart), to)?.let { SeasonDates.plusDays(it, 3) }
        val lh = Fertility.ovulationFrom(predictedOv, lhDays).takeIf { it != predictedOv }
        return when {
            t3 != null && peak != null -> Triple(start, maxOf(t3, peak), Source.BBT)
            t3 != null -> Triple(start, t3, Source.BBT)
            peak != null -> Triple(start, peak, Source.MUCUS)
            lh != null -> Triple(start, SeasonDates.plusDays(lh, 2), Source.LH)
            else -> Triple(start, maxOf(SeasonDates.plusDays(predictedOv, 1), SeasonDates.plusDays(lastStart, 20)), Source.CALENDAR)
        }
    }

    /** The last day of the most fertile mucus (egg white, or watery if none) in the window: the "peak day". */
    fun mucusPeak(days: Map<String, Day>, from: String, to: String): String? {
        val inWin = days.values.filter { it.mucus != null && it.date >= from && it.date <= to }
        val best = inWin.maxOfOrNull { it.mucus!!.fertile } ?: return null
        if (best < 3) return null
        return inWin.filter { it.mucus!!.fertile == best }.maxOf { it.date }
    }

    enum class Source(val label: String) {
        LH("your ovulation test"), BBT("your temperature shift"), WEARABLE("your ring or watch temperature"), MUCUS("your mucus peak"), CALENDAR("your cycle dates");
        /** Signs that show ovulation has happened (or is about to, for a positive test), so the next period can be counted from it. */
        val confirms: Boolean get() = this == LH || this == BBT || this == WEARABLE
    }

    /** The best ovulation estimate for the cycle around [predicted], and what it's based on. */
    fun ovulation(predicted: String, lhDays: Set<String>, days: Map<String, Day>): Pair<String, Source> {
        val lh = Fertility.ovulationFrom(predicted, lhDays)
        if (lh != predicted) return lh to Source.LH
        val from = SeasonDates.plusDays(predicted, -10); val to = SeasonDates.plusDays(predicted, 8)
        bbtOvulation(days, from, to)?.let { return it to Source.BBT }
        skinShift(days, from, to)?.let { return SeasonDates.plusDays(it.first, -1) to Source.WEARABLE }
        mucusPeak(days, from, to)?.let { return it to Source.MUCUS }
        return predicted to Source.CALENDAR
    }

    // ── Is this normal? ─────────────────────────────────────────────────────

    /** Period start dates, kept so the app can show cycle lengths over time (most recent last). Cycles of 15–90 days,
     *  for the length to predict with; [allCycleLengths] keeps the long ones for confidence, "is this normal?" and the
     *  doctor summary. */
    fun cycleLengths(starts: List<String>): List<Int> =
        starts.sorted().zipWithNext { a, b -> SeasonDates.daysBetween(a, b) }.filter { it in 15..90 }

    /** A cycle longer than this is worth a doctor's visit at any age (ACOG CO 651; 2023 International PCOS Guideline). */
    const val LONG_CYCLE_DAYS = 90

    /**
     * Every cycle length, long ones included (gaps under 15 days are the same period logged twice). Long cycles are part
     * of her real pattern (PCOS, breastfeeding, the menopause transition, stress), so they are never thrown away here.
     */
    fun allCycleLengths(starts: List<String>): List<Int> =
        starts.filter { it.length == 10 }.distinct().sorted().zipWithNext { a, b -> runCatching { SeasonDates.daysBetween(a, b) }.getOrDefault(0) }.filter { it >= 15 }

    /** How many of her logged cycles were longer than [LONG_CYCLE_DAYS]. */
    fun longCycleCount(starts: List<String>): Int = allCycleLengths(starts).count { it > LONG_CYCLE_DAYS }

    /** Her age this year from the birth year she gave (0 = not given), or null. */
    fun ageFrom(birthYear: Int, today: String): Int? {
        val y = today.take(4).toIntOrNull() ?: return null
        return (y - birthYear).takeIf { birthYear in 1900..y && it in 8..120 }
    }

    /** Typical cycle lengths: 21–45 days for teens in the years after the first period (ACOG CO 651), else 21–35. */
    fun typicalCycleRange(age: Int?): IntRange = if (age != null && age < 18) 21..45 else 21..35

    /** Shown wherever a cycle over 90 days appears. Gentle, and never a diagnosis. */
    const val LONG_CYCLE_NOTE =
        "A cycle longer than 90 days is worth talking to a doctor about, even if your cycles are often irregular. " +
            "Long gaps can come from many things, such as PCOS, thyroid changes, stress, weight changes or breastfeeding, and a doctor can help find out why."

    /**
     * Bleeding logged this soon after a period started is that period's day 2, 3 and so on, never a new period (as Flo,
     * Clue and Apple Health keep a period's days together). Without this, tapping "Log period start" again on day 2
     * started the cycle over at Day 1 and taught the app a one-day cycle.
     */
    const val SAME_PERIOD_DAYS = 10

    /** Period starts with any start less than [SAME_PERIOD_DAYS] after the one before it folded into that period
     *  (its earliest day stays the start). Sorted, no repeats. */
    fun mergeStarts(starts: List<String>): List<String> {
        val out = mutableListOf<String>()
        for (s in starts.filter { it.length == 10 }.distinct().sorted()) {
            val prev = out.lastOrNull()
            val gap = prev?.let { runCatching { SeasonDates.daysBetween(it, s) }.getOrNull() }
            if (prev == null || gap == null || gap >= SAME_PERIOD_DAYS) out += s
        }
        return out
    }

    /** The current period's start from the saved last start and history, with same-period days folded together. */
    fun currentStart(last: String?, starts: String?): String =
        mergeStarts((starts ?: "").split("|") + listOfNotNull(last)).lastOrNull() ?: (last ?: "")

    /** A period counts as late from the day after it was due; past this many days the app assumes logging stopped. */
    const val LATE_MAX_DAYS = 60

    /**
     * The cycle length to predict with, learned from the logged periods the way the big trackers do: the average of
     * the last 6 typical cycles out of the last 12, the 3 latest weighted 3, 2 and 1. A one-off cycle more than 9 days from the usual (a missed log, a
     * pill-skipped period, a miscarriage) is left out so it doesn't throw every later prediction off. With fewer than
     * 3 logged cycles, the length the person entered still counts as one cycle, so early guesses stay steady.
     */
    fun predictedCycleLength(starts: List<String>, fallback: Int): Int {
        val base = fallback.coerceIn(15, 90)
        val lens = cycleLengths(starts).takeLast(12)
        if (lens.isEmpty()) return base
        if (lens.size < 3) return ((lens.sum() + base) / (lens.size + 1.0)).roundToInt()
        val median = lens.sorted()[lens.size / 2]
        val typical = lens.filter { kotlin.math.abs(it - median) <= 9 }.ifEmpty { lens }
        // Recent cycles count most: weights 3, 2, 1 for the three latest and 1 for older ones (up to 6).
        val recent = typical.takeLast(6).reversed()
        val weights = recent.indices.map { i -> when (i) { 0 -> 3.0; 1 -> 2.0; else -> 1.0 } }
        return (recent.indices.sumOf { recent[it] * weights[it] } / weights.sum()).roundToInt().coerceIn(15, 90)
    }

    /**
     * Days the period is overdue (0 when it isn't due yet or came), from the last logged start and the cycle length.
     * Past [LATE_MAX_DAYS] it reports 0: by then the person has most likely stopped logging, and predictions roll on.
     */
    fun daysLate(lastStart: String, cycleLength: Int, today: String): Int {
        if (lastStart.length != 10 || cycleLength <= 0) return 0
        val late = runCatching { SeasonDates.daysBetween(SeasonDates.plusDays(lastStart, cycleLength), today) }.getOrNull() ?: return 0
        return if (late in 1..LATE_MAX_DAYS) late else 0
    }

    data class Normal(val label: String, val value: String, val typical: String, val ok: Boolean, val note: String)

    /**
     * The person's numbers beside the ranges doctors use (ACOG and NICHD): cycles of 21–35 days for adults (24–38 by the
     * newer definition) and 21–45 days for teens ([age] under 18, ACOG CO 651), periods of 2–7 days, and cycle lengths
     * that vary by up to 7–9 days. Every logged cycle counts, long ones included: a 120-day gap is never left out to make
     * the average look typical, and any cycle over 90 days gets its own line.
     */
    fun normals(starts: List<String>, periodLength: Int, cycleLength: Int, age: Int? = null): List<Normal> {
        val lens = allCycleLengths(starts)
        val out = ArrayList<Normal>()
        val range = typicalCycleRange(age)
        val rangeText = "${range.first}–${range.last} days"
        val teen = range.last == 45
        val avg = if (lens.isNotEmpty()) lens.average().roundToInt() else cycleLength
        out += Normal("Cycle length", "$avg days" + if (lens.isNotEmpty()) " (from ${lens.size} cycles)" else "", rangeText,
            avg in range, when {
                avg in range && teen -> "Typical for your age. Cycles often take a few years after the first period to settle."
                avg in range -> "Right in the typical range."
                teen -> "Outside the usual 21–45 days for teens. Worth mentioning to a doctor."
                else -> "Outside the usual 21–35 days. Worth mentioning to a doctor, especially if it's new."
            })
        val longest = lens.maxOrNull() ?: 0
        if (longest > LONG_CYCLE_DAYS) out += Normal("Longest cycle", "$longest days", "Under 90 days", false, LONG_CYCLE_NOTE)
        out += Normal("Period length", "$periodLength days", "2–7 days", periodLength in 2..7,
            if (periodLength in 2..7) "Typical." else "Periods longer than 7 days are worth checking with a doctor.")
        if (lens.size >= 3) {
            val spread = lens.max() - lens.min()
            out += Normal("How much it varies", "$spread days", "Up to 7–9 days", spread <= 9,
                if (spread <= 9) "Your cycle is fairly regular." else "Your cycle length varies a lot. Stress, sleep and health conditions such as PCOS can cause this; a doctor can help.")
        }
        return out
    }

    // ── Pregnancy ───────────────────────────────────────────────────────────

    /**
     * Completed weeks pregnant from the due date (ACOG counts gestational age in completed weeks from the last period, with
     * the due date at 40 weeks 0 days), or null outside the pregnancy. The first six days count as week 1 for display.
     */
    fun weekFromDue(due: String, today: String): Int? {
        val daysIn = 280 - SeasonDates.daysBetween(today, due)
        if (daysIn !in 0..(43 * 7 - 1)) return null
        return (daysIn / 7).coerceIn(1, 42)
    }

    fun dueFromLastPeriod(lastPeriod: String): String = SeasonDates.plusDays(lastPeriod, 280)

    data class Week(val size: String, val baby: String, val you: String)

    /** One line each, for the week-by-week view (sizes are rough, as most guides give them). */
    fun week(w: Int): Week = when (w.coerceIn(1, 42)) {
        in 1..3 -> Week("a poppy seed", "Your body is getting ready; conception happens around week 2.", "You may not feel anything yet. Start a prenatal vitamin with folic acid if you haven't.")
        4 -> Week("a poppy seed", "The embryo has just settled into the womb.", "A missed period and a positive test. Book your first prenatal visit.")
        5 -> Week("a sesame seed", "The heart is starting to form.", "Tiredness and tender breasts are common.")
        6 -> Week("a lentil", "A tiny heartbeat may show on an ultrasound.", "Morning sickness often starts now. Small, frequent meals help.")
        7 -> Week("a blueberry", "Arms and legs are budding.", "You may need the bathroom more often.")
        8 -> Week("a raspberry", "Fingers and toes are forming.", "Nausea and fatigue may peak around now.")
        9 -> Week("a cherry", "All the main organs have started to form.", "Mood swings are normal; be gentle with yourself.")
        10 -> Week("a strawberry", "Baby can bend arms and legs.", "Your first prenatal tests may be around now.")
        11 -> Week("a fig", "Baby's head is almost half its length.", "Energy may start to return soon.")
        12 -> Week("a lime", "Reflexes are developing.", "The chance of miscarriage drops a lot after this week.")
        13 -> Week("a lemon", "Fingerprints are forming.", "Welcome to the second trimester.")
        14 -> Week("a peach", "Baby can make faces.", "Many people feel better and more energetic now.")
        15 -> Week("an apple", "Baby is sensing light.", "Gentle exercise like walking is great for you both.")
        16 -> Week("an avocado", "Baby's bones are hardening from soft cartilage.", "You may start to show.")
        17 -> Week("a turnip", "Fat is starting to form under the skin.", "Sleeping on your side gets more comfortable now.")
        18 -> Week("a bell pepper", "Baby can hear sounds.", "You may feel the first flutters.")
        19 -> Week("a mango", "A protective coating covers baby's skin.", "Mild aches in the belly and back are common.")
        20 -> Week("a banana", "Halfway there!", "The anatomy scan is often around now.")
        21 -> Week("a carrot", "Baby is swallowing and tasting.", "Kicks get stronger.")
        22 -> Week("a papaya", "Baby's senses are sharpening.", "Stretch marks may appear; moisturizing helps comfort.")
        23 -> Week("a grapefruit", "Baby can hear your voice.", "Swollen ankles are common; put your feet up.")
        24 -> Week("an ear of corn", "Lungs are developing quickly.", "The glucose screening is often between weeks 24 and 28.")
        25 -> Week("a cauliflower", "Baby is gaining fat.", "Heartburn is common; smaller meals help.")
        26 -> Week("a head of lettuce", "Eyes are starting to open.", "Back aches may increase; a pregnancy pillow can help.")
        27 -> Week("a rutabaga", "Baby has sleep and wake cycles.", "The third trimester starts next week.")
        28 -> Week("an eggplant", "Baby can blink.", "Start counting kicks once a day, as your doctor advises.")
        29 -> Week("a butternut squash", "Muscles and lungs keep maturing.", "You may feel short of breath; slow down and rest.")
        30 -> Week("a cabbage", "Baby is about 3 pounds.", "Sleep may get harder; extra pillows help.")
        31 -> Week("a coconut", "Baby can turn their head.", "Practice contractions (Braxton Hicks) may start.")
        32 -> Week("a jicama", "Toenails and fingernails have grown.", "Visits may get more frequent.")
        33 -> Week("a pineapple", "Bones are hardening, except the skull.", "Think about your birth plan.")
        34 -> Week("a cantaloupe", "Lungs are nearly ready.", "Pack your hospital bag.")
        35 -> Week("a honeydew melon", "Baby is filling out.", "Group B strep testing is often weeks 36–37.")
        36 -> Week("a head of romaine", "Baby may settle head down.", "Visits are now usually weekly.")
        37 -> Week("a bunch of chard", "Baby is early term.", "Know the signs of labor and when to call.")
        38 -> Week("a leek", "Baby is practicing breathing.", "Rest as much as you can.")
        39 -> Week("a mini watermelon", "Baby is full term.", "Any day now.")
        40 -> Week("a small pumpkin", "Your due date!", "Only about 1 in 20 babies arrive on the due date; you're close.")
        else -> Week("a watermelon", "Baby is past the due date.", "Your doctor or midwife will talk with you about next steps.")
    }

    /** Typical length in centimeters: head to bottom up to week 19, head to heel from week 20 (how most guides give it). */
    private val LENGTH_CM = mapOf(
        4 to 0.1, 5 to 0.2, 6 to 0.5, 7 to 1.0, 8 to 1.6, 9 to 2.3, 10 to 3.1, 11 to 4.1, 12 to 5.4, 13 to 7.4, 14 to 8.7, 15 to 10.1,
        16 to 11.6, 17 to 13.0, 18 to 14.2, 19 to 15.3, 20 to 25.6, 21 to 26.7, 22 to 27.8, 23 to 28.9, 24 to 30.0, 25 to 34.6,
        26 to 35.6, 27 to 36.6, 28 to 37.6, 29 to 38.6, 30 to 39.9, 31 to 41.1, 32 to 42.4, 33 to 43.7, 34 to 45.0, 35 to 46.2,
        36 to 47.4, 37 to 48.6, 38 to 49.8, 39 to 50.7, 40 to 51.2
    )

    /** A small picture of the week's size comparison, where one exists; empty when there is none. */
    fun sizeEmoji(w: Int): String = when (w.coerceIn(1, 42)) {
        in 1..6 -> "🌱"; 7 -> "🫐"; 8 -> "🍓"; 9 -> "🍒"; 10 -> "🍓"; 12 -> "🍋"; 13 -> "🍋"; 14 -> "🍑"; 15 -> "🍎"; 16 -> "🥑"
        18 -> "🫑"; 19 -> "🥭"; 20 -> "🍌"; 21 -> "🥕"; 23 -> "🍊"; 24 -> "🌽"; 25, 26, 30, 36, 37 -> "🥬"; 28 -> "🍆"
        31 -> "🥥"; 33 -> "🍍"; 34, 35 -> "🍈"; 38 -> "🥬"; 39, 41, 42 -> "🍉"; 40 -> "🎃"
        else -> ""
    }

    /** "About the size of an avocado · 4.6 in (11.6 cm), head to bottom", for the week being looked at. */
    fun sizeLine(w: Int): String {
        val base = "About the size of ${week(w).size}"
        val cm = LENGTH_CM[w] ?: return base
        val inches = cm / 2.54
        val inText = if (inches < 1) "under 1 in" else "%.1f in".format(java.util.Locale.US, inches).replace(".0 in", " in")
        // One decimal while the baby is small (so it agrees with the inches beside it), whole centimeters from 20 cm.
        val cmText = (if (cm < 20) "%.1f".format(java.util.Locale.US, cm) else "%.0f".format(java.util.Locale.US, cm)).removeSuffix(".0")
        return "$base · $inText ($cmText cm), ${if (w < 20) "head to bottom" else "head to heel"}"
    }

    /** Signs that always need a call to the doctor or midwife right away. */
    // The CDC's urgent maternal warning signs (Hear Her campaign), plus contractions before 37 weeks (preterm labor, ACOG).
    const val PREGNANCY_WARNING =
        "Get medical care right away for: a headache that won't go away or gets worse, dizziness or fainting, vision changes, a fever of 100.4°F or higher, " +
            "extreme swelling of your hands or face, trouble breathing, chest pain or a racing heartbeat, severe nausea and vomiting, severe belly pain that doesn't go away, " +
            "overwhelming tiredness, bleeding or fluid leaking from the vagina, a swollen, red or painful leg, regular contractions before 37 weeks, " +
            "your baby moving less than usual, or thoughts of harming yourself or your baby. Call your local emergency number for chest pain, trouble breathing, fainting or a seizure."
}
