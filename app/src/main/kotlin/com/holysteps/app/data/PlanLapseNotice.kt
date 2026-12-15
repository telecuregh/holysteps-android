package com.holysteps.app.data

import android.content.Context

/**
 * The one-time card on the first open after a plan (or the free week) ends: what is locked now, that everything
 * the person saved is kept, a "See plans" button and a "Download my data" link. Each plan's end is shown once;
 * a later end of the same plan (after a renewal that lapsed again) is shown again.
 */
object PlanLapseNotice {
    private const val PREFS = "plan_lapse_notice"
    /** Only a recent end gets the card (a phone opened months later doesn't need it). */
    const val RECENT_MS = 30L * WebStore.DAY_MS
    /** A store plan's end is counted a few hours late: the store moves it at each renewal, which can take a moment. */
    const val STORE_SLACK_MS = 6L * 60 * 60 * 1000

    const val TITLE_ONE = "Your {0} plan has ended"
    const val TITLE_MANY = "Your plans have ended"
    const val TITLE_FREE_WEEK = "Your free week has ended"
    const val LOCKED_NOW = "Locked for now:"
    const val BODY = PlanReminder.DATA_KEPT
    const val SEE_PLANS = "See plans"
    const val DOWNLOAD = "Download my data"
    const val NOT_NOW = "Not now"

    /**
     * The plans whose end came and hasn't been shown yet. [shown] is the last end shown per plan; [storePlan] says
     * whether a plan's current end came from Google Play or the App Store; [running] are plans still open now (a
     * seat, a license or another purchase may keep one open).
     */
    fun due(ends: PlanEnds, now: Long, shown: Map<Plan, Long>, storePlan: (Plan) -> Boolean, running: Set<Plan>): Set<Plan> =
        Plan.entries.filter { p ->
            val end = ends[p]
            val slack = if (storePlan(p)) STORE_SLACK_MS else 0L
            p !in running && end > 0L && end + slack <= now && end > now - RECENT_MS && end > (shown[p] ?: 0L)
        }.toSet()

    /** What the card lists as locked: a few of each lapsed plan's features, in the person's mode. */
    fun lockedLines(plans: Set<Plan>, faith: Boolean, perPlan: Int = 3): List<String> =
        Plan.entries.filter { it in plans }.flatMap { it.featuresFor(faith).take(perPlan) }.distinct()

    fun shown(ctx: Context): Map<Plan, Long> {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Plan.entries.associateWith { p.getLong(it.key, 0L) }
    }

    /** The card was seen: these ends won't show it again. */
    fun markShown(ctx: Context, ends: PlanEnds, plans: Set<Plan>) {
        val e = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        plans.forEach { e.putLong(it.key, ends[it]) }
        e.apply()
    }
}
