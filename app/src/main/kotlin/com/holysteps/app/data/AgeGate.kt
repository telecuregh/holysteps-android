package com.holysteps.app.data

/**
 * The phone's age band (TEEN-CONTRACT §1.1): `"13-17"` or `"18+"`. Nothing else about a person's age is kept: the
 * gate's month and year are used once to work the band out, then dropped. The server keeps `"teen"` / `"adult"`.
 */
enum class AgeBand(val phone: String, val server: String) {
    TEEN("13-17", "teen"),
    ADULT("18+", "adult");

    companion object {
        fun fromPhone(v: String?): AgeBand? = entries.firstOrNull { it.phone == v }
        fun fromServer(v: String?): AgeBand? = entries.firstOrNull { it.server == v }
    }
}

/**
 * The neutral age gate and the store's age signal (teen-13plus.md §1, §5.1; teen-legal-drafts.md §1), with no Android
 * in it so AgeGateTest checks it on a computer.
 *
 * - The gate asks for a month and a year (no day, no default year). In the birthday month we can't tell whether the
 *   birthday has passed, so the person is taken as the younger age: someone turning 13 this month waits until next month,
 *   and someone turning 18 this month stays in Teen Mode until next month. Both err toward protecting a minor.
 * - Under 13: blocked, nothing is made or sent, and the gate can't be tried again on this phone for 24 hours.
 * - **The signal wins.** A store signal of a minor is never overridden by a typed adult birth date (California AB 1043:
 *   the signal is the primary indicator). A store signal of an adult lets an adult through without the gate.
 */
object AgeGate {
    /** What the gate or the signal decided. */
    enum class Outcome { UNDER_13, TEEN, ADULT }

    const val RETRY_MS = 24L * 60 * 60 * 1000

    /** Whole years old for a birth [year]/[month] (1–12) on [todayYear]/[todayMonth], counting the birthday month as not yet reached. */
    fun ageYears(year: Int, month: Int, todayYear: Int, todayMonth: Int): Int {
        val months = (todayYear * 12 + (todayMonth - 1)) - (year * 12 + (month - 1))
        // In the birthday month (months % 12 == 0) the birthday may not have come yet: one month fewer.
        return Math.floorDiv(months - 1, 12)
    }

    /** The gate's answer for a birth [year]/[month], or null when the date is impossible (in the future, or before 1900). */
    fun fromBirth(year: Int, month: Int, todayYear: Int, todayMonth: Int): Outcome? {
        if (month !in 1..12 || year < 1900) return null
        if (year * 12 + month > todayYear * 12 + todayMonth) return null
        val age = ageYears(year, month, todayYear, todayMonth)
        return when {
            age < 13 -> Outcome.UNDER_13
            age < 18 -> Outcome.TEEN
            else -> Outcome.ADULT
        }
    }

    /**
     * Google Play Age Signals (0.0.4+): [lower]/[upper] are the age range Play shares, inclusive. Lower null: no age
     * shared (the gate asks). Upper null with a lower bound: the open top band ("18 and over"). A range wholly under 13
     * blocks; one that straddles 13 can't decide (the gate asks); one that reaches 18 from below is Teen Mode.
     */
    fun fromSignal(lower: Int?, upper: Int?): Outcome? {
        if (lower == null) return null
        return when {
            upper != null && upper < 13 -> Outcome.UNDER_13
            lower >= 18 -> Outcome.ADULT
            // A range that reaches both under and over 13 can't say which side: the gate asks.
            lower < 13 -> null
            else -> Outcome.TEEN
        }
    }

    /**
     * The store's answer wins: a typed date can make the band younger (more protective), never older. A minor signal
     * stands against a typed adult date (California AB 1043); under 13 from either side blocks. Same rule as iOS.
     */
    fun combine(signal: Outcome?, typed: Outcome?): Outcome? = when {
        signal == null -> typed
        typed == null -> signal
        else -> if (typed.ordinal < signal.ordinal) typed else signal
    }

    /** The band an outcome keeps on the phone (null for under 13: nothing is kept but the 24-hour block). */
    fun band(o: Outcome): AgeBand? = when (o) {
        Outcome.UNDER_13 -> null
        Outcome.TEEN -> AgeBand.TEEN
        Outcome.ADULT -> AgeBand.ADULT
    }

    /** Is the gate still closed on this phone after an under-13 answer at [blockedAt]? */
    fun stillBlocked(blockedAt: Long, now: Long): Boolean = blockedAt > 0 && now - blockedAt in 0 until RETRY_MS

    /**
     * Once a band is kept it only moves up (teen → adult), never down by the app, and never up while the store's signal
     * still says minor. [current] null means no band yet (an existing user is asked once).
     */
    fun mayChange(current: AgeBand?, next: AgeBand, signalSaysMinor: Boolean): Boolean = when {
        current == null -> true
        current == next -> true
        current == AgeBand.TEEN && next == AgeBand.ADULT -> !signalSaysMinor
        else -> false
    }

    /** The years offered in the gate's year picker, newest first, with no default chosen. */
    fun yearChoices(todayYear: Int): List<Int> = (todayYear downTo todayYear - 100).toList()
}
