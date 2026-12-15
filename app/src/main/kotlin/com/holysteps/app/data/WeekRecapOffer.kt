package com.holysteps.app.data

/**
 * The day-6 "Your week" card on Home: on the 6th day of a new account's first week, a short recap of the paid features
 * the person actually used (from this phone's own usage log, [Habits.uses]) and the plans that keep them, with a button
 * to the plans. It shows on that one day only, never says how long anything lasts, and is gone after the week. Nothing
 * shows when nothing paid was used, or for anyone who already has a plan of their own. Pure logic (WeekRecapOfferTest).
 */
object WeekRecapOffer {
    const val SHOW_DAY = 6
    private const val DAY_MS = 86_400_000L

    /** One thing used: its words, on how many different days, and the plan that keeps it (null = any plan). */
    data class Used(val key: String, val emoji: String, val title: String, val days: Int, val plan: Plan?)

    /** What the card shows: up to three things used, and the plans that keep them (Complete when it's two or more). */
    data class Offer(val used: List<Used>, val plans: List<Plan>) {
        val complete: Boolean get() = plans.size >= 2
    }

    private data class Kind(val emoji: String, val faithTitle: String, val calmTitle: String, val plan: (UserGender) -> Plan?)

    private val bodyPlan: (UserGender) -> Plan = { g -> if (g == UserGender.MALE) Plan.WELLNESS else Plan.CYCLE }

    /** Screens (Habits route keys) whose full use needs a plan. Free things (walks, Bible reading, highlights) aren't listed. */
    private val KINDS: Map<String, Kind> = mapOf(
        "audio" to Kind("🎧", "Prayer and calm sessions", "Stillness sessions") { Plan.FAITH },
        "sleep" to Kind("🌙", "Bible bedtime stories", "Bedtime stories") { Plan.FAITH },
        "journeys" to Kind("🧭", "Bible journeys", "Walking journeys") { Plan.FAITH },
        "verses" to Kind("📖", "Scripture memory", "Memory practice") { Plan.FAITH },
        "devotional" to Kind("📖", "Devotional plans", "Guided plans") { Plan.FAITH },
        "music" to Kind("🎶", "Hymns and worship songs", "Music") { Plan.FAITH },
        "prayer_walk" to Kind("👣", "Prayer walk map", "Kindness walk map") { Plan.FAITH },
        "mindful_walk" to Kind("👣", "Prayer walk map", "Kindness walk map") { Plan.FAITH },
        "coach" to Kind("💪", "Adaptive Coach", "Adaptive Coach") { Plan.FITNESS },
        "programs" to Kind("🏋️", "Workout programs", "Workout programs") { Plan.FITNESS },
        "trends" to Kind("📈", "Life and Wellness Trends", "Life and Wellness Trends", bodyPlan),
        "weekly_report" to Kind("📊", "Your weekly report", "Your weekly report", bodyPlan),
        "new_parents" to Kind("💛", "New-parent care", "New-parent care", bodyPlan),
        "skin_journal" to Kind("📓", "Skin journal patterns", "Skin journal patterns") { Plan.CYCLE },
        "breath_pace" to Kind("🧘", "Breathing insights", "Breathing insights") { Plan.WELLNESS },
        "chat" to Kind("💬", "Faith Chat", "Coach Chat") { null },
        "journal" to Kind("📓", "Your journal", "Your journal") { null },
    )

    /** The 6th day of the first week, for an account with no plan of its own (only the first week's own end dates). */
    fun due(user: UserProfile, now: Long, hasSharedPlan: Boolean): Boolean {
        val start = user.trialUsedAt
        if (FirstWeek.dayOf(start, now) != SHOW_DAY || hasSharedPlan || user.planRank() > 0) return false
        val weekEnd = start + FirstWeek.DAYS * DAY_MS + 300_000L
        // Bought something already (a plan running past the first week): nothing to offer.
        return Plan.entries.none { user.planEnds[it] > weekEnd }
    }

    /** The recap from what was opened since the week started ([uses]: Habits' log). Null when nothing paid was used. */
    fun build(user: UserProfile, uses: List<Habits.Use>, now: Long): Offer? {
        val start = user.trialUsedAt
        if (start <= 0L) return null
        val faith = user.contentMode.isFaith
        val days = HashMap<String, MutableSet<Long>>()
        for (u in uses) {
            if (u.atMs < start || u.atMs > now) continue
            val route = when {
                u.key.startsWith("route:") -> u.key.removePrefix("route:")
                u.key.startsWith("play:") -> "audio"   // a prayer or calm session started
                else -> continue
            }
            // The two walk maps are one thing.
            val k = if (route == "mindful_walk") "prayer_walk" else route
            if (k !in KINDS) continue
            days.getOrPut(k) { HashSet() } += (u.atMs - start) / DAY_MS
        }
        val offered = user.plansToOffer().toSet()
        val used = days.entries
            .map { (k, d) -> KINDS.getValue(k).let { kind -> Used(k, kind.emoji, if (faith) kind.faithTitle else kind.calmTitle, d.size, kind.plan(user.gender)) } }
            // Never a plan made for the other sex (it still comes inside Complete).
            .filter { it.plan == null || it.plan in offered }
            .sortedWith(compareByDescending<Used> { it.days }.thenBy { it.key })
            .take(3)
        if (used.isEmpty()) return null
        val plans = used.mapNotNull { it.plan }.distinct()
        return Offer(used, plans)
    }

    /** "On 3 days" / "Once": how often, for the line under each thing used. */
    fun often(days: Int): String = if (days <= 1) "Once" else "On $days days"
}
