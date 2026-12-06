package com.holysteps.app.data

/**
 * Today's taps that can be taken back, newest last, as one line: "yyyy-MM-dd~entry;entry;…". Each entry is what one tap
 * changed (its own small comma-separated record, never containing ';' or '~'). Taps from an earlier day are dropped:
 * only today's can be undone. Pure Kotlin, unit-tested (UndoTest).
 */
object UndoStack {
    const val MAX = 50

    fun entries(raw: String?, today: String): List<String> {
        if (raw.isNullOrBlank() || raw.substringBefore('~') != today) return emptyList()
        return raw.substringAfter('~', "").split(';').filter { it.isNotBlank() }
    }

    private fun join(today: String, list: List<String>): String = if (list.isEmpty()) "" else today + "~" + list.takeLast(MAX).joinToString(";")

    fun push(raw: String?, today: String, entry: String): String =
        join(today, entries(raw, today) + entry.replace(";", ",").replace("~", "-"))

    /** Takes off the newest entry that [match]es: (the new line, that entry or null). */
    fun pop(raw: String?, today: String, match: (String) -> Boolean = { true }): Pair<String, String?> {
        val list = entries(raw, today)
        val i = list.indexOfLast(match)
        if (i < 0) return (raw ?: "") to null
        return join(today, list.filterIndexed { j, _ -> j != i }) to list[i]
    }
}

/**
 * What a walk added by hand changed, so "Undo" can take it back the same day: the steps, the points it paid, and, when it
 * reached the day's goal, the walking streak as it was before (with shields and comeback) and a journey it finished.
 */
data class ManualWalkUndo(
    val steps: Int,
    val points: Int,
    val reachedGoal: Boolean = false,
    val prevStreak: Int = 0,
    val prevGoalDate: String = "",
    val prevComeback: String = "",
    val prevShields: Int = 0,
    val finishedJourney: String = "",
) {
    fun serialize(): String = listOf(steps, points, if (reachedGoal) 1 else 0, prevStreak, prevGoalDate, prevComeback.replace(",", "/"), prevShields, finishedJourney.replace(",", "/"))
        .joinToString(",")

    companion object {
        fun parse(raw: String?): ManualWalkUndo? {
            val f = raw?.split(",") ?: return null
            if (f.size != 8) return null
            return runCatching {
                ManualWalkUndo(f[0].toInt(), f[1].toInt(), f[2] == "1", f[3].toInt(), f[4], f[5].replace("/", ","), f[6].toInt(), f[7])
            }.getOrNull()
        }
    }
}
