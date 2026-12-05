package com.holysteps.app.data

/**
 * What the Cycle tab may show, given her goal and her birth control, and the one phase every screen uses.
 *
 * Birth control (ACOG "Birth Control" FAQs; NHS "Your contraception guide"; CDC US MEC/SPR 2024):
 *  - The combined pill, patch and ring, the drospirenone pill, the shot and the implant work mainly by stopping
 *    ovulation. On the pill, patch and ring the bleed in the break is a withdrawal bleed from the drop in hormones, not
 *    a true period.
 *  - The hormonal IUD and the older progestin-only (norethindrone) pill work mainly by thickening cervical mucus; many
 *    people on them still ovulate, at times nobody can predict from dates.
 *  So on any hormonal method HolySteps shows no ovulation date, fertile window, fertility chances or ovulation-based
 *  phases, and says why. A copper IUD doesn't change ovulation: cycle predictions stay, chances of pregnancy don't.
 *
 * Fertility chances (per-day %, "lower chance today") are shown only to someone trying to conceive with no method:
 * for anyone else they read as "safe days", a contraceptive claim the FDA regulates (Natural Cycles, Clue Birth Control).
 *
 * Phase: from the ovulation in the forecast (CycleForecast: a confirmed or sign-based ovulation, else her own learned
 * luteal length before the next period), never a fixed "day 14". Pure Kotlin, unit-tested (CycleModelTest).
 */
object CycleModel {
    enum class BcEffect { NONE, COPPER, HORMONAL }

    fun effect(m: BcMethod): BcEffect = when (m) {
        BcMethod.NONE -> BcEffect.NONE
        BcMethod.COPPER_IUD -> BcEffect.COPPER
        else -> BcEffect.HORMONAL
    }

    fun hormonal(m: BcMethod): Boolean = effect(m) == BcEffect.HORMONAL

    /** Ovulation date, fertile window and ovulation/luteal phases: not on a hormonal method. */
    fun showsOvulation(m: BcMethod): Boolean = !hormonal(m)

    /** Day-by-day chances of pregnancy: only while trying to conceive, with no birth control set. */
    fun showsFertilityChances(goal: CycleGoal, m: BcMethod): Boolean = goal == CycleGoal.CONCEIVE && effect(m) == BcEffect.NONE

    /** Her cycles are treated as irregular (no outliers dropped, a wide window): she said so, or has PCOS or irregular periods in her profile. */
    fun irregular(regularity: CycleRegularity, conditions: Set<GynCondition>): Boolean =
        regularity == CycleRegularity.IRREGULAR || GynCondition.PCOS in conditions || GynCondition.IRREGULAR in conditions

    /** What her bleeding is called on the Predictions card. */
    fun bleedLabel(m: BcMethod): String = when (m) {
        BcMethod.COMBINED, BcMethod.PATCH, BcMethod.RING -> "Next bleed"
        else -> "Next period"
    }

    /** A kind, plain explanation of what her method means for the Cycle tab, or null with no method. */
    fun methodNote(m: BcMethod): String? = when (m) {
        BcMethod.NONE -> null
        BcMethod.COMBINED, BcMethod.PATCH, BcMethod.RING ->
            "The combined pill, patch and ring work by stopping ovulation, so there's no ovulation day or fertile window to show you. " +
                "The bleed in your break week is a withdrawal bleed from the pause in hormones, not a true period, and it's fine if it's light or doesn't come."
        BcMethod.DROSP ->
            "The drospirenone pill works mainly by stopping ovulation, so HolySteps doesn't show ovulation or fertile days. " +
                "Bleeding on it is often irregular, lighter, or stops, and that's expected."
        BcMethod.SHOT ->
            "The shot works by stopping ovulation, so HolySteps doesn't show ovulation or fertile days. " +
                "Bleeding is often irregular at first, and many people stop having periods after a year. That's expected and not harmful."
        BcMethod.IMPLANT ->
            "The implant works mainly by stopping ovulation, so HolySteps doesn't show ovulation or fertile days. " +
                "Bleeding on it is hard to predict: it can be lighter, more frequent, irregular or stop altogether."
        BcMethod.MINIPILL ->
            "The progestin-only pill works mainly by thickening cervical mucus. Some people still ovulate, but not on days anyone can predict, " +
                "so HolySteps doesn't show ovulation or fertile days. Your pill is what protects you. Bleeding can be irregular."
        BcMethod.IUD ->
            "A hormonal IUD works mainly by thickening cervical mucus and thinning the lining. Some people still ovulate, but not on days anyone can predict, " +
                "so HolySteps doesn't show ovulation or fertile days. Periods often get lighter or stop, and that's expected."
        BcMethod.COPPER_IUD ->
            "A copper IUD doesn't stop ovulation, so your cycle and period predictions still work. HolySteps doesn't show chances of pregnancy, because your IUD is your birth control. " +
                "Periods can be heavier or crampier in the first months."
    }

    /** When bleeding on her method needs a call to her clinician (ACOG, NHS). */
    fun methodCheck(m: BcMethod): String? = if (!hormonal(m) && m != BcMethod.COPPER_IUD) null else
        "Call your clinician if bleeding is very heavy or lasts much longer than usual for you, comes with pain or fever, happens after sex, or if you think you could be pregnant."

    /** Cycle day (1-based) of [ovulationDate] in the cycle that started on [lastPeriod], or null when it isn't in it. */
    fun ovulationDay(lastPeriod: String, ovulationDate: String): Int? {
        if (!PeriodDays.validDate(lastPeriod) || !PeriodDays.validDate(ovulationDate)) return null
        val d = SeasonDates.daysBetween(lastPeriod, ovulationDate) + 1
        return d.takeIf { it in 2..180 }
    }

    /**
     * The phase on cycle [day]. Ovulation is [ovDay] (from the forecast) when known, else her [luteal] days before the
     * next period; the day before to the day after is "Ovulation", after that "Luteal". On a hormonal method only the
     * bleeding days are a phase of their own (there's no ovulation to anchor the rest).
     */
    fun phase(day: Int, periodLen: Int, cycleLen: Int, ovDay: Int? = null, luteal: Int = CycleForecast.DEFAULT_LUTEAL,
              hormonal: Boolean = false): CyclePhase {
        if (day <= periodLen) return CyclePhase.MENSTRUAL
        if (hormonal) return CyclePhase.FOLLICULAR
        val ov = (ovDay ?: (cycleLen - luteal.coerceIn(CycleForecast.MIN_LUTEAL, CycleForecast.MAX_LUTEAL))).coerceAtLeast(periodLen + 2)
        return when {
            day < ov - 1 -> CyclePhase.FOLLICULAR
            day <= ov + 1 -> CyclePhase.OVULATION
            else -> CyclePhase.LUTEAL
        }
    }
}
