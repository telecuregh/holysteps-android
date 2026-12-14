package com.holysteps.app.data

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure helpers for the teen My Cycle header (the phase ring, the cycle strip and the range text), so they can be tested
 * without a screen. Nothing here names an adult-only topic: a teen sees "Day N of this cycle", the period days and a
 * range for the next period, never a single date.
 */
object TeenCycleHero {
    const val DEFAULT_LENGTH = 28
    private val MD: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

    sealed class State {
        /** No period logged yet. [before] = "I haven't had my first period yet" was chosen. */
        data class Waiting(val before: Boolean) : State()
        /** [day] counts from the first day of the last period (1-based). [beyond]: today is past the usual length. */
        data class Day(val day: Int, val length: Int, val beyond: Boolean) : State() {
            val progress: Float get() = (day.toFloat() / length.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
    }

    /** The ring's length: the typical recent gap (21 to 45 days, as in [TeenLocal.cycleView]), or 28 before there is one. */
    fun ringLength(gaps: List<Int>): Int =
        if (gaps.isEmpty()) DEFAULT_LENGTH else gaps.takeLast(6).average().roundToInt().coerceIn(21, 45)

    fun state(starts: List<LocalDate>, notYet: Boolean, today: LocalDate): State {
        val s = starts.distinct().sorted().filter { !it.isAfter(today) }
        if (s.isEmpty()) return State.Waiting(before = notYet)
        val day = (ChronoUnit.DAYS.between(s.last(), today) + 1).toInt().coerceAtLeast(1)
        val gaps = s.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b).toInt() }.filter { it in 10..200 }
        val len = ringLength(gaps)
        return State.Day(day, len, beyond = day > len)
    }

    fun title(s: State): String = when (s) {
        is State.Waiting -> if (s.before) "Before your first period" else "Waiting for your first period"
        is State.Day -> "Day ${s.day} of this cycle"
    }

    /** The small line under the day number in the ring. */
    fun ringSub(s: State.Day, hormonal: Boolean): String =
        if (hormonal || s.beyond) "since your last period" else "of about ${s.length}"

    /** "Mar 3–7", or "Mar 30 – Apr 3" across months. Always a range, never one date. */
    fun rangeText(from: LocalDate, to: LocalDate): String =
        if (from.year == to.year && from.month == to.month && from != to) from.format(MD) + "–" + to.dayOfMonth
        else from.format(MD) + " – " + to.format(MD)

    /** How many strip cells are period days: the usual period length, 5 by default (3 to 7). */
    const val PERIOD_DAYS = 5

    /** Strip cells for a cycle of [length] days: true where the cell is a period day. */
    fun stripPeriodCells(length: Int): List<Boolean> = (1..length.coerceIn(21, 45)).map { it <= PERIOD_DAYS }
}
