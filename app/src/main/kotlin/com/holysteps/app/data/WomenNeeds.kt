package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.roundToInt

// ═══════════════════════════════════════════════════════════════════════════════
// What women ask for and rarely get from a tracker: an honest read on the
// menopause transition, a gentle path after a pregnancy loss, predictions shown
// as a range with how sure the app is, and short explainers that name a source.
// Everything here is worked out on this phone. None of it is a diagnosis.
// ═══════════════════════════════════════════════════════════════════════════════

/**
 * Where her own period logs sit against the bleeding criteria doctors use for the menopause transition
 * (STRAW+10, Harlow et al. 2012): the early transition is a persistent difference of 7 days or more in the
 * length of consecutive cycles ("persistent" = it happens again within 10 cycles), the late transition is a
 * gap of 60 days or more, and menopause is 12 months with no period. Hormone tests are not part of this.
 */
object PeriStage {
    enum class Stage { NOT_ENOUGH, STEADY, EARLY, LATE, TWELVE_MONTHS }

    data class Read(val stage: Stage, val title: String, val body: String, val daysSinceLast: Int, val longestGap: Int)

    const val SOURCE = "Stages follow the STRAW+10 bleeding criteria used by menopause specialists. Only a clinician can confirm your stage."

    /** Gaps between logged period starts, oldest first. Gaps under 15 days are the same period logged twice. */
    fun gaps(starts: List<String>): List<Int> =
        starts.filter { it.length == 10 }.distinct().sorted().zipWithNext { a, b -> SeasonDates.daysBetween(a, b) }.filter { it >= 15 }

    fun read(starts: List<String>, today: String): Read {
        val sorted = starts.filter { it.length == 10 }.distinct().sorted()
        val since = sorted.lastOrNull()?.let { SeasonDates.daysBetween(it, today) } ?: 0
        val g = gaps(sorted).takeLast(10)
        // Gaps from the last 12 months only, for the 60-day rule.
        val recent = sorted.filter { SeasonDates.daysBetween(it, today) <= 365 }
        val longest = maxOf(gaps(recent).maxOrNull() ?: 0, since)
        val jumps = g.zipWithNext { a, b -> kotlin.math.abs(a - b) }.count { it >= 7 }
        return when {
            sorted.isNotEmpty() && since >= 365 -> Read(Stage.TWELVE_MONTHS, "12 months without a period",
                "It has been ${since / 30} months since the last period you logged. Twelve months with no period is how doctors define menopause. " +
                    "If that matches your life, switch to the Vitality plan. Any bleeding from here on should be checked by a doctor.", since, longest)
            longest >= 60 -> Read(Stage.LATE, "Long gaps between periods",
                "You've had a gap of $longest days. A gap of 60 days or more is what doctors call the late transition; on average the final period comes one to three years after this starts. " +
                    "Hot flashes and sleep trouble are most common now. You can still get pregnant until 12 months have passed with no period.", since, longest)
            sorted.size < 4 -> Read(Stage.NOT_ENOUGH, "Keep logging",
                "Log each period start. After about four periods HolySteps can show how your pattern compares with the stages doctors use.", since, longest)
            jumps >= 2 -> Read(Stage.EARLY, "Cycle lengths are shifting",
                "Your cycle length has changed by 7 days or more from one cycle to the next $jumps times lately. When that keeps happening, doctors call it the early transition. " +
                    "It often lasts several years, and it is normal for periods to come closer together before they spread out.", since, longest)
            else -> Read(Stage.STEADY, "Cycles still fairly steady",
                "Your logged cycles haven't shifted by 7 days or more more than once. Symptoms such as hot flashes or poor sleep can still start before cycles change, so keep logging them.", since, longest)
        }
    }

    /** Bleeding patterns that need a doctor even when periods are expected to be irregular (ACOG). */
    val SEE_A_DOCTOR = listOf(
        "Very heavy bleeding: soaking a pad or tampon every hour for 2 hours or more",
        "Bleeding that lasts longer than 7 days",
        "Periods less than 21 days apart",
        "Bleeding or spotting between periods or after sex",
        "Any bleeding after 12 months without a period",
    )
}

/**
 * The next period as a window with a plain confidence level, instead of one date that looks more certain than it is.
 * The confidence follows the window: the narrower it is, the surer the app is ([score]).
 */
object PredictionRange {
    enum class Confidence(val label: String) { LOW("Low"), MEDIUM("Medium"), HIGH("High") }

    data class Range(val earliest: String, val latest: String, val confidence: Confidence, val why: String) {
        /** Days from the earliest to the latest date. */
        val widthDays: Int get() = runCatching { SeasonDates.daysBetween(earliest, latest) }.getOrDefault(28)
    }

    /**
     * The cycle lengths the window is built from: the last six typical ones. For a regular cycle a one-off cycle more
     * than 9 days from the usual (a missed log, a pill-skipped period, a loss) is dropped, the same rule
     * CycleSigns.predictedCycleLength uses, so one 60-day cycle can't stretch every later window. Nothing is dropped
     * when her cycles are [irregular] (she said so, or has PCOS) or when one of them was longer than 90 days: then long
     * cycles are her real pattern, and the window has to show it honestly (2023 International PCOS Guideline).
     */
    fun typicalLengths(starts: List<String>, irregular: Boolean = false): List<Int> {
        val lens = CycleSigns.allCycleLengths(starts).takeLast(12)
        if (lens.size < 3) return lens
        if (irregular || lens.any { it > CycleSigns.LONG_CYCLE_DAYS }) return lens.takeLast(6)
        val median = lens.sorted()[lens.size / 2]
        return lens.filter { kotlin.math.abs(it - median) <= 9 }.ifEmpty { lens }.takeLast(6)
    }

    /**
     * [next] is the single predicted date. The window is as wide as her typical cycles have varied around their
     * average (at least a day each side), and wider when there is little history to go on. When ovulation was
     * confirmed this cycle ([confirmedBy]: a positive ovulation test or a temperature shift), the next period is
     * counted from it with her own luteal length, which varies far less than whole cycles do, so the window is ±2 days.
     */
    fun forNext(starts: List<String>, next: String, irregular: Boolean, perimenopause: Boolean,
                confirmedBy: CycleSigns.Source? = null, lutealDays: Int = CycleForecast.DEFAULT_LUTEAL): Range? {
        if (next.length != 10) return null
        if (confirmedBy != null && confirmedBy.confirms) {
            val conf = if (perimenopause || irregular) Confidence.MEDIUM else Confidence.HIGH
            return Range(SeasonDates.plusDays(next, -2), SeasonDates.plusDays(next, 2), conf,
                "Ovulation was confirmed by ${confirmedBy.label}, so your next period is counted from it ($lutealDays days after ovulation is your usual).")
        }
        val lens = typicalLengths(starts, irregular || perimenopause)
        if (lens.size < 2) return Range(SeasonDates.plusDays(next, -3), SeasonDates.plusDays(next, 3), Confidence.LOW,
            "Based on the cycle length you entered. Log two or three periods and this tightens up.")
        val long = lens.any { it > CycleSigns.LONG_CYCLE_DAYS }
        // Long or irregular cycles get the wide window they really have, not one squeezed to two weeks.
        val cap = when { long -> 60; irregular || perimenopause -> 30; else -> 14 }
        val avg = lens.average()
        val early = (avg - lens.min()).roundToInt().coerceIn(1, cap)
        val late = (lens.max() - avg).roundToInt().coerceIn(1, cap)
        val spread = lens.max() - lens.min()
        val width = early + late
        val conf = when {
            long || perimenopause || irregular -> Confidence.LOW
            lens.size >= 5 && width <= 4 -> Confidence.HIGH
            lens.size >= 3 && width <= 8 -> Confidence.MEDIUM
            else -> Confidence.LOW
        }
        val why = when {
            long -> "Some of your cycles were longer than 90 days, so this is a wide, rough guide. If your cycles are often longer than 90 days, talk to a doctor."
            perimenopause -> "Cycles shift in perimenopause, so this is a rough guide."
            irregular -> "Your cycles vary, so this is a rough guide."
            conf == Confidence.HIGH -> "Your last ${lens.size} cycles were within $spread days of each other."
            lens.size < 3 -> "Only ${lens.size} cycles logged so far."
            else -> "Your last ${lens.size} cycles varied by $spread days."
        }
        return Range(SeasonDates.plusDays(next, -early), SeasonDates.plusDays(next, late), conf, why)
    }

    /**
     * How sure the prediction is, 0.1–0.95, from the window's width alone: a 2-day window scores 0.95, a 2-week one
     * about 0.5, a 4-week one 0.1. Saved with the prediction (and exported) in place of a made-up number.
     */
    fun score(r: Range?): Float {
        if (r == null) return 0.1f
        return (1.0 - (r.widthDays - 2) / 26.0).coerceIn(0.1, 0.95).toFloat()
    }
}

/**
 * After a miscarriage or other pregnancy loss. Turning this on stops period predictions, fertile days, pregnancy
 * content and baby prompts everywhere in the app until her period returns or she says she's ready. Kept on this
 * phone only; it is never sent to a partner, a circle or the smart features.
 */
object PregnancyLoss {
    private const val PREFS = "loss_prefs"
    private val _since = MutableStateFlow("")
    /** The date she entered ("yyyy-MM-dd"), or "" when this path is off. */
    val since: StateFlow<String> = _since
    private val _paused = MutableStateFlow(false)
    val paused: StateFlow<Boolean> = _paused
    /** Read by [CycleGoal.pausesPredictions], which has no Context. */
    @Volatile var pausing: Boolean = false
        private set

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) = runCatching {
        val p = prefs(ctx)
        _since.value = p.getString("since", "") ?: ""
        pausing = p.getBoolean("paused", false) && _since.value.length == 10
        _paused.value = pausing
    }

    fun start(ctx: Context, date: String) {
        if (date.length != 10) return
        prefs(ctx).edit().putString("since", date).putBoolean("paused", true).apply()
        _since.value = date; pausing = true; _paused.value = true
    }

    /** Her period came back (or she asked for predictions again): tracking resumes, the support card stays. */
    fun resume(ctx: Context) {
        if (!pausing) return
        prefs(ctx).edit().putBoolean("paused", false).apply()
        pausing = false; _paused.value = false
    }

    /** A period logged on or after the loss date ends the pause. */
    fun periodLogged(ctx: Context, date: String) {
        if (pausing && date.length == 10 && date >= _since.value) resume(ctx)
    }

    /** Leaves this path entirely and removes the date. */
    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _since.value = ""; pausing = false; _paused.value = false
    }

    const val OPENING = "We are so sorry for your loss. There is no right way to feel, and nothing here will rush you."

    /** ACOG: early pregnancy loss is almost never caused by something the woman did. */
    const val NOT_YOUR_FAULT =
        "This was not your fault. Working, exercising, stress, sex or an argument do not cause a miscarriage. Most early losses happen because the pregnancy was not developing as it should."

    val WHAT_TO_EXPECT = listOf(
        "Bleeding and cramping usually ease within one to two weeks. Light spotting can come and go for a few weeks.",
        "Your period usually returns in four to six weeks. The first one can be heavier or different.",
        "You can ovulate as soon as two weeks after a loss, so pregnancy is possible before your first period.",
        "Tiredness, tears and mood swings are common as hormones settle. Rest, eat and drink well, and accept help.",
    )

    val CALL_DOCTOR = listOf(
        "Soaking two large pads an hour for two hours in a row",
        "Fever, chills or feeling very unwell",
        "Severe pain in your belly or pelvis that medicine does not ease",
        "Discharge that smells bad",
        "Bleeding that is still going after two weeks, or no period after eight weeks",
    )

    const val EMERGENCY = "Call your local emergency number if you feel faint, dizzy or short of breath with heavy bleeding."

    const val GRIEF =
        "Grief after a loss is real grief, however early it was. Your partner may grieve differently, or later. If sadness stays heavy for more than two weeks, or you can't get through the day, tell your doctor."

    val SUPPORT = listOf(
        "Many places have support groups after pregnancy loss, in person or online. Your doctor or midwife can point you to one.",
        "If you ever think about harming yourself, call your local emergency number now, or reach out to a crisis line where you live.",
    )

    const val TRYING_AGAIN =
        "When to try again is your decision. Ask your doctor what is right for your body, and give your heart the time it needs."

    const val RETURNED = "Your period is back, so predictions have started again. The first few cycles can be uneven; that usually settles."

    const val PRAYER =
        "Lord, You see this loss and You know this child. Hold what I cannot carry. Stay close to my broken heart, and bring me comfort in Your time. Amen."

    const val SOURCE = "Recovery guidance from ACOG (Early Pregnancy Loss). Not a substitute for your own doctor."
}

/** Short answers to the questions women ask most, each naming where it comes from. */
object CycleFacts {
    data class Fact(val emoji: String, val question: String, val answer: String, val source: String)

    val ALL = listOf(
        Fact("📅", "What is a normal cycle?",
            "For adults, 21 to 35 days from the first day of one period to the first day of the next, with bleeding for 2 to 7 days. A few days of change from month to month is normal.",
            "ACOG; NIH Office on Women's Health"),
        Fact("🩸", "How heavy is too heavy?",
            "See a doctor if you soak a pad or tampon every hour for several hours, need to double up or change at night, pass clots the size of a quarter or larger, or bleed longer than 7 days.",
            "CDC, Heavy Menstrual Bleeding"),
        Fact("✨", "When am I most likely to conceive?",
            "In the six days ending on ovulation day, and most of all in the last three. An app's ovulation date is an estimate; LH tests, temperature and cervical mucus place it better than dates alone.",
            "ACOG; Wilcox et al., NEJM 1995"),
        Fact("🌧️", "Is it PMS or PMDD?",
            "PMS is common and mild to moderate. PMDD is severe mood symptoms in the week or two before a period that lift within a few days of bleeding and get in the way of work or relationships. It is diagnosed from two cycles of daily ratings, and it is treatable.",
            "ACOG; DSM-5-TR"),
        Fact("⏰", "My period is late. When should I worry?",
            "Stress, illness, travel, weight change and hard training can all delay a period. Take a pregnancy test if that is possible for you. See a doctor if you miss three periods in a row and are not pregnant.",
            "ACOG; NIH (NICHD)"),
        Fact("🌗", "How do I know if this is perimenopause?",
            "Usually in the 40s: cycle lengths start to shift by a week or more, then gaps of 60 days or longer appear. Hot flashes, night sweats and poor sleep often come with it. There is no single test; doctors go by age, symptoms and your period pattern.",
            "The Menopause Society; STRAW+10"),
        Fact("🔥", "What helps hot flashes?",
            "Hormone therapy is often the most effective option for hot flashes, but only a qualified clinician can weigh its benefits and risks for you. Evidence-based non-hormone options also exist, including certain prescription medicines and behavioral approaches. Do not start, stop, or change hormones, medicine, or supplements based on HolySteps; bring this list to a clinician.",
            "The Menopause Society, 2022 and 2023 position statements"),
        Fact("🚫", "Can an app tell me which days are safe?",
            "No. HolySteps estimates fertile days to help you understand your body or conceive. It is not birth control. If you want to avoid pregnancy, use contraception or learn a fertility awareness method from a certified instructor.",
            "FDA; CDC contraception guidance"),
    )
}
