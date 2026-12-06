package com.holysteps.app.data

/**
 * Comeback streaks. Losing a long streak is the moment many people stop for good, so a broken streak of
 * [MIN_LOST] days or more can be won back: come back within [MAX_AWAY_DAYS] missed days, show up
 * [DAYS_TO_RETURN] days in a row, finishing within [WINDOW_DAYS] days of coming back, and the old streak returns
 * with the comeback days added on top. One comeback every [COOLDOWN_DAYS] days, so it stays a second chance for
 * a bad week (illness, travel) and never replaces the streak itself.
 *
 * Stored per streak as "lost|brokeOn|lastUsed":
 *  - lost      the streak that broke (0 when no comeback is open)
 *  - brokeOn   the day the person came back, which is day 1 of the comeback
 *  - lastUsed  the day a comeback last completed (for the cooldown)
 *
 * Pure logic with no Android dependencies, so it is unit tested directly.
 */
object StreakComeback {
    const val MIN_LOST = 14
    /** The most days someone can have missed and still win the streak back. */
    const val MAX_AWAY_DAYS = 7
    const val DAYS_TO_RETURN = 3
    const val WINDOW_DAYS = 10
    const val COOLDOWN_DAYS = 60

    private val YMD = Regex("""\d{4}-\d{2}-\d{2}""")

    data class Record(val lost: Int = 0, val brokeOn: String = "", val lastUsed: String = "")

    /** What one streak bump did to the comeback, and the streak to store. */
    data class Outcome(
        val record: Record,
        val streak: Int,
        /** The lost streak that just came back (0 if none did). */
        val restoredFrom: Int = 0,
        /** The lost streak a comeback was just opened for (0 if none was). */
        val started: Int = 0
    )

    /**
     * An open comeback, for the UI: [done] of [DAYS_TO_RETURN] days so far (today included when [doneToday]).
     * [deadline] is the last day to finish, or, before coming back ([done] 0), the last day to come back.
     */
    data class Pending(val lost: Int, val done: Int, val deadline: String, val doneToday: Boolean = false) {
        val left: Int get() = (DAYS_TO_RETURN - done).coerceAtLeast(0)
    }

    fun keyName(streakKeyName: String): String = "${streakKeyName}_comeback"

    fun parse(raw: String?): Record {
        val p = (raw ?: "").split("|")
        val lost = p.getOrNull(0)?.trim()?.toIntOrNull()?.coerceAtLeast(0) ?: 0
        val brokeOn = p.getOrNull(1)?.trim()?.takeIf { YMD.matches(it) } ?: ""
        val lastUsed = p.getOrNull(2)?.trim()?.takeIf { YMD.matches(it) } ?: ""
        // A comeback without the day it started can't be timed, so it isn't open.
        return if (lost > 0 && brokeOn.isBlank()) Record(0, "", lastUsed) else Record(lost, brokeOn, lastUsed)
    }

    fun serialize(r: Record): String = "${r.lost}|${r.brokeOn}|${r.lastUsed}"

    /** True when no comeback completed in the last [COOLDOWN_DAYS] days. */
    fun cooledDown(record: Record, today: String): Boolean =
        record.lastUsed.isBlank() || daysBetween(record.lastUsed, today) >= COOLDOWN_DAYS

    /** True when someone coming back after a streak gap of [gap] days (1 = no day missed) can still win it back. */
    fun awayShortEnough(gap: Int): Boolean = gap in 2..(MAX_AWAY_DAYS + 1)

    /**
     * Applies one streak bump. [before] is the stored streak before the bump, [after] the streak the bump worked out
     * (1 when it broke), [broke] whether an earlier streak just broke, and [gap] the days since the last active day
     * as the streak counts them (rest days left out).
     */
    fun onBump(record: Record, before: Int, after: Int, broke: Boolean, today: String, gap: Int): Outcome {
        if (broke) {
            // A long streak just broke after a short time away: open a comeback for it, unless one was used recently.
            // Breaking during an open comeback ends that comeback.
            val opens = before >= MIN_LOST && awayShortEnough(gap) && cooledDown(record, today)
            return Outcome(
                Record(lost = if (opens) before else 0, brokeOn = if (opens) today else "", lastUsed = record.lastUsed),
                after,
                started = if (opens) before else 0
            )
        }
        if (record.lost <= 0) return Outcome(record, after)
        val elapsed = daysBetween(record.brokeOn, today)
        // The window has passed (or the clock moved back before it started): the comeback closes.
        if (elapsed !in 0 until WINDOW_DAYS) return Outcome(Record(lastUsed = record.lastUsed), after)
        if (after < DAYS_TO_RETURN) return Outcome(record, after)
        return Outcome(Record(lastUsed = today), record.lost + after, restoredFrom = record.lost)
    }

    /**
     * The comeback to show right now, or null.
     *  - On the way back: [displayed] days done and the rest can still finish inside the window.
     *  - Just broken and not yet back: what coming back can win, while the time away ([gap] days since the last active
     *    day) is still short enough, the streak can't be saved another way ([savable], a shield or a repair) and the
     *    cooldown has passed.
     * [doneToday] is whether today already counts toward the streak.
     */
    fun pending(record: Record, stored: Int, displayed: Int, doneToday: Boolean, savable: Boolean, today: String, gap: Int): Pending? {
        if (record.lost > 0 && displayed > 0) {
            if (displayed >= DAYS_TO_RETURN) return null
            val elapsed = daysBetween(record.brokeOn, today)
            if (elapsed !in 0 until WINDOW_DAYS) return null
            val left = DAYS_TO_RETURN - displayed
            val finishesOn = SeasonDates.plusDays(today, if (doneToday) left else left - 1)
            val deadline = SeasonDates.plusDays(record.brokeOn, WINDOW_DAYS - 1)
            if (daysBetween(finishesOn, deadline) < 0) return null
            return Pending(record.lost, displayed, deadline, doneToday)
        }
        if (displayed == 0 && !savable && stored >= MIN_LOST && awayShortEnough(gap) && cooledDown(record, today)) {
            // The last day to come back; a rest day in between only ever makes the real one later.
            return Pending(stored, 0, SeasonDates.plusDays(today, MAX_AWAY_DAYS + 1 - gap))
        }
        return null
    }

    /** "Nov 22" for a yyyy-MM-dd day. */
    fun dayLabel(ymd: String): String {
        val p = ymd.split("-")
        val m = p.getOrNull(1)?.toIntOrNull() ?: return ymd
        val d = p.getOrNull(2)?.toIntOrNull() ?: return ymd
        val months = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return if (m in 1..12) "${months[m - 1]} $d" else ymd
    }
}
