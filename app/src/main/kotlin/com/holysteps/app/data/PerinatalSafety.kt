package com.holysteps.app.data

/**
 * Resolves whether pregnancy/recent-birth blood-pressure thresholds apply from the private facts already on this
 * phone. A baby birth date or a mother's postpartum check expires after one year; an explicit pregnancy/postpartum
 * mode remains a conservative fallback when no dated record exists.
 */
object PerinatalSafety {
    enum class Source { PREGNANCY, RECENT_BIRTH, POSTPARTUM_CHECK, UNDATED_POSTPARTUM, NONE }
    data class Status(val active: Boolean, val source: Source, val dated: Boolean)

    fun resolve(
        goal: CycleGoal,
        babyBirths: List<String>,
        checks: List<Postpartum.Check>,
        today: String = todayString(),
    ): Status {
        if (goal == CycleGoal.PREGNANT) return Status(true, Source.PREGNANCY, false)
        if (babyBirths.any { withinPastYear(it, today) }) return Status(true, Source.RECENT_BIRTH, true)
        if (checks.any { it.role == Postpartum.Role.MOM && withinPastYear(it.date, today) })
            return Status(true, Source.POSTPARTUM_CHECK, true)
        if (goal == CycleGoal.POSTPARTUM) return Status(true, Source.UNDATED_POSTPARTUM, false)
        return Status(false, Source.NONE, false)
    }

    internal fun withinPastYear(date: String, today: String): Boolean = runCatching {
        SeasonDates.daysBetween(date, today) in 0..365
    }.getOrDefault(false)
}
