package com.holysteps.app.data

/**
 * Taking back a prayer marked by mistake (the four prayer tiles, as iOS toggles them). Marking the day's first prayer
 * moves the prayer streak, may spend Streak Shields, adds an active day and can pay a milestone bonus; each prayer pays
 * its own points and all four pay a bonus. This record keeps, for today only, what each mark changed, so un-marking puts
 * back exactly what it took: the prayer's points, the all-four bonus, and, once no prayer of today is left, the streak
 * as it was before today (with its shields, comeback and active day) and the milestone bonus.
 *
 * Stored as one line in PrefKeys.PRAYER_UNDO. Pure Kotlin, unit-tested (PrayerUndoTest).
 */
object PrayerUndo {
    data class Record(
        val date: String,
        /** True when today's first mark moved the streak; the fields below are the streak as it was before. */
        val bumped: Boolean = false,
        val prevStreak: Int = 0,
        val prevLast: String = "",
        val prevComeback: String = "",
        val prevShields: Int = 0,
        val hadActiveDay: Boolean = false,
        /** The streak milestone bonus paid with today's first mark. */
        val streakPts: Int = 0,
        /** Points each prayer paid (without bonuses). */
        val itemPts: Map<Int, Int> = emptyMap(),
        /** The all-four bonus, while it stands. */
        val allFourPts: Int = 0,
        /** The order the prayers were marked in, so "Undo" can take back the latest. */
        val order: List<Int> = emptyList(),
    )

    fun serialize(r: Record): String = listOf(
        r.date, if (r.bumped) "1" else "0", r.prevStreak.toString(), r.prevLast, r.prevComeback.replace(";", ","),
        r.prevShields.toString(), if (r.hadActiveDay) "1" else "0", r.streakPts.toString(),
        r.itemPts.entries.joinToString(",") { "${it.key}:${it.value}" }, r.allFourPts.toString(), r.order.joinToString(","),
    ).joinToString(";")

    fun parse(raw: String?): Record? {
        val f = raw?.split(";") ?: return null
        if (f.size != 11 || f[0].length != 10) return null
        return runCatching {
            Record(
                date = f[0], bumped = f[1] == "1", prevStreak = f[2].toInt(), prevLast = f[3], prevComeback = f[4],
                prevShields = f[5].toInt(), hadActiveDay = f[6] == "1", streakPts = f[7].toInt(),
                itemPts = f[8].split(",").filter { it.contains(':') }.associate { it.substringBefore(':').toInt() to it.substringAfter(':').toInt() },
                allFourPts = f[9].toInt(), order = f[10].split(",").mapNotNull { it.toIntOrNull() },
            )
        }.getOrNull()
    }

    /** Today's record (a record from another day is no use: that day's marks can't be taken back). */
    fun today(raw: String?, today: String): Record = parse(raw)?.takeIf { it.date == today } ?: Record(today)

    /** After prayer [index] was marked and paid [pts] (all-four bonus apart). */
    fun marked(r: Record, index: Int, pts: Int, allFourPts: Int): Record =
        r.copy(itemPts = r.itemPts + (index to pts), allFourPts = r.allFourPts + allFourPts, order = r.order.filter { it != index } + index)

    /** What un-marking a prayer gives back. */
    data class Undo(val points: Int, val restoreStreak: Boolean, val record: Record)

    /**
     * Un-marking prayer [index] when [stillDone] other prayers of today stay marked. Without a record of the mark (it
     * was made before this update) only its usual 10 points come back and the streak is left as it is.
     */
    fun unmark(r: Record, index: Int, stillDone: Int, otherPrayedToday: Boolean = false): Undo {
        val known = index in r.itemPts
        var pts = if (known) r.itemPts.getValue(index) else 10
        pts += r.allFourPts
        val restore = stillDone == 0 && r.bumped && !otherPrayedToday
        if (restore) pts += r.streakPts
        val next = r.copy(
            itemPts = r.itemPts - index, allFourPts = 0, order = r.order.filter { it != index },
            bumped = r.bumped && !restore, streakPts = if (restore) 0 else r.streakPts,
        )
        return Undo(pts, restore, next)
    }
}
