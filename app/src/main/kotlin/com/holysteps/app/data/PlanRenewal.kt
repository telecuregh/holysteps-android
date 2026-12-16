package com.holysteps.app.data

/**
 * Which plan end dates deserve a "your plan ends" reminder, and where each plan was bought, so the reminder never
 * tells a store subscriber whose plan renews by itself that it is ending, and sends each person to the right place
 * to manage it. Pure: tested in PlanRenewalTest.
 *
 * Google Play and the App Store write a subscription's exact end (its renewal moment) as the plan end, so an
 * auto-renewing store plan looks like it is ending every month. The server marks plans that renew
 * (renewsPlans in the on-phone plan record, from Play Billing isAutoRenewing on this phone), and Play on this phone
 * reports its own purchases' auto-renewing state; either one is enough to know.
 */
object PlanRenewal {
    enum class Source(val key: String) {
        PLAY("play"), APP_STORE("apple"), OTHER("other");

        companion object {
            fun of(key: String?): Source = entries.firstOrNull { it.key == key } ?: OTHER
        }
    }

    /** Where [plan]'s current end [end] came from: the store whose own record matches it, otherwise the website or a code. */
    fun sourceOf(plan: Plan, end: Long, playEnds: Map<String, Long>, appleEnds: Map<String, Long>): Source = when {
        end > 0L && playEnds[plan.key] == end -> Source.PLAY
        end > 0L && appleEnds[plan.key] == end -> Source.APP_STORE
        else -> Source.OTHER
    }

    /**
     * Whether [plan] renews by itself: the server's word first, then Play on this phone (which knows only the Play
     * subscriptions of the Google account signed in here). Null when nothing says either way.
     */
    fun renews(plan: Plan, serverRenews: Map<String, Boolean>, playRenews: Map<Plan, Boolean>): Boolean? =
        serverRenews[plan.key] ?: playRenews[plan]

    /** What a reminder is armed for: the end, the plans ending then, and where they were bought. */
    data class Target(val endsAt: Long, val plans: Set<Plan>, val source: Source) {
        companion object { val NONE = Target(0L, emptySet(), Source.OTHER) }
    }

    /**
     * The next end that needs a reminder. A plan that renews is left out. A store plan with no word on renewal is
     * left out too: the store moves the end date at each renewal, so a reminder would most likely be false, and the
     * store itself tells a person who cancels. Any other plan (the website, a code, a gift, a free week) counts.
     */
    fun target(ends: PlanEnds, now: Long, playEnds: Map<String, Long>, appleEnds: Map<String, Long>,
               serverRenews: Map<String, Boolean>, playRenews: Map<Plan, Boolean>): Target {
        val due = Plan.entries.filter { p ->
            val end = ends[p]
            if (end <= now) return@filter false
            val r = renews(p, serverRenews, playRenews)
            when {
                r == true -> false
                r == false -> true
                else -> sourceOf(p, end, playEnds, appleEnds) == Source.OTHER
            }
        }
        val next = due.minOfOrNull { ends[it] } ?: return Target.NONE
        val plans = due.filter { ends[it] == next }.toSet()
        val sources = plans.map { sourceOf(it, next, playEnds, appleEnds) }.toSet()
        return Target(next, plans, sources.singleOrNull() ?: Source.OTHER)
    }

    /**
     * Whether the "has ended" notice should still go out, judged on a fresh copy of the account read just before:
     * not when any of [plans] now runs past [endsAt] (it renewed) or is marked as renewing. With no fresh copy
     * ([freshEnds] null, offline), a store plan stays quiet (it most likely renewed); any other plan still gets it.
     */
    fun stillEnded(plans: Set<Plan>, endsAt: Long, source: Source, freshEnds: PlanEnds?, freshRenews: Map<String, Boolean>): Boolean {
        if (freshEnds == null) return source == Source.OTHER
        if (plans.any { freshRenews[it.key] == true }) return false
        return plans.none { freshEnds[it] > endsAt }
    }

    /** Reads a map of plan key → number written by the server, skipping anything that isn't a number. */
    fun longMap(raw: Map<String, Any?>?): Map<String, Long> =
        raw.orEmpty().mapNotNull { (k, v) -> (v as? Number)?.toLong()?.let { k to it } }.toMap()

    /** Reads a map of plan key → true/false written by the server, skipping anything else. */
    fun boolMap(raw: Map<String, Any?>?): Map<String, Boolean> =
        raw.orEmpty().mapNotNull { (k, v) -> (v as? Boolean)?.let { k to it } }.toMap()
}
