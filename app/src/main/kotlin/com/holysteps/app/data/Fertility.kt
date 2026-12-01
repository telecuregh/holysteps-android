package com.holysteps.app.data

/**
 * Day-by-day fertility around the predicted ovulation, for planning a pregnancy or understanding the cycle.
 * The chances are the per-day pregnancy rates from intercourse on a single day in the classic study of 221 couples
 * trying to conceive (Wilcox, Weinberg and Baird, NEJM 1995). Not a method of birth control: no day is fully safe.
 */
object Fertility {
    /** Chance of pregnancy from intercourse on a day, by days from ovulation (−5 to +1). */
    private val CHANCE = mapOf(-5 to 0.10, -4 to 0.16, -3 to 0.14, -2 to 0.27, -1 to 0.31, 0 to 0.33, 1 to 0.05)

    enum class Level(val label: String) { LOW("Lower chance"), MEDIUM("Fertile"), HIGH("High"), PEAK("Peak") }

    data class Day(val date: String, val offset: Int, val chance: Double, val level: Level)

    fun chanceAt(offset: Int): Double = CHANCE[offset] ?: 0.0

    fun levelAt(offset: Int): Level = when (offset) {
        -2, -1, 0 -> Level.PEAK
        -3 -> Level.HIGH
        -5, -4, 1 -> Level.MEDIUM
        else -> Level.LOW
    }

    /** A positive ovulation (LH) test means ovulation in about a day: it moves the estimate when it falls near the prediction. */
    fun ovulationFrom(predicted: String, lhPositiveDays: Set<String>): String {
        val near = lhPositiveDays.filter { d -> SeasonDates.daysBetween(predicted, d) in -7..5 }.maxOrNull() ?: return predicted
        return SeasonDates.plusDays(near, 1)
    }

    /** The week around ovulation, day by day. */
    fun window(ovulation: String): List<Day> = (-5..1).map { o -> Day(SeasonDates.plusDays(ovulation, o), o, chanceAt(o), levelAt(o)) }

    fun today(ovulation: String, today: String): Day {
        val o = SeasonDates.daysBetween(ovulation, today)
        return Day(today, o, chanceAt(o), levelAt(o))
    }

    /** The plain truth about "safe days", shown wherever the lower-chance days are. */
    const val NOT_CONTRACEPTION =
        "Not a method of birth control. Cycles shift, sperm can live up to 5 days, and with typical use up to about 1 in 4 people relying on fertility awareness alone get pregnant within a year. " +
            "If you don't want to get pregnant, use contraception every time."

    /** "I'm avoiding pregnancy" on the fertility card: kept on this phone only, never shared or backed up to a partner. */
    private const val PREFS = "fertility_prefs"
    private val _avoiding = kotlinx.coroutines.flow.MutableStateFlow<Boolean?>(null)
    /** The switch's state for every screen that shows it, so the cards on the Cycle tab always agree. */
    val avoidingFlow: kotlinx.coroutines.flow.StateFlow<Boolean?> = _avoiding
    fun avoiding(ctx: android.content.Context): Boolean = _avoiding.value
        ?: ctx.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getBoolean("avoiding", false).also { _avoiding.value = it }
    fun setAvoiding(ctx: android.content.Context, on: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().putBoolean("avoiding", on).apply()
        _avoiding.value = on
    }

    /**
     * Shown instead of any "avoiding pregnancy" mode. Telling someone which days are safe for sex is contraception, which
     * the FDA regulates as a medical device (Natural Cycles De Novo 2018; Clue Birth Control 510(k) K193330, 2021).
     */
    const val AVOIDING_NOTE =
        "Avoiding pregnancy? HolySteps can't tell you which days are safe, and no app's calendar should be your only method. " +
            "Talk with a doctor about birth control, or, if you prefer natural family planning, learn it from a certified instructor " +
            "(for example Creighton, Marquette, Billings or FEMM) and chart with their method."

    /** For people using natural family planning, often for reasons of faith. */
    const val NFP_NOTE =
        "Using natural family planning? It works best when you learn it from a trained instructor and track your morning temperature and cervical mucus every day, not dates alone. " +
            "Log them in Fertility signs below and HolySteps uses them to place your ovulation."

    /** The question people ask most; the honest answer. */
    const val BOY_OR_GIRL =
        "Can timing choose a boy or a girl? No. Large studies found the timing of sex around ovulation doesn't change the odds; it stays about 50/50."
}
