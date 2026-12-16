package com.holysteps.app.data

/**
 * The one gate every paid feature goes through (owner, Dec 15). `UserProfile.canUse / hasPaid / runningPlans /
 * planRank` (Plans.kt) all read [closed] and [legacyTiers]; nothing else in the app decides "paid".
 *
 * Where a plan can come from, on this phone only:
 *  - a Google Play purchase whose signature checks out with the app's Play key and that Google confirms live through
 *    `v2/sub/google` (EntStore.playEnds). The end is kept sealed (LocalAccount, SealedPrefs) with its expiry, never as a
 *    plain "premium" boolean;
 *  - a Family/Couple member pass from `v2/sub/member` (EntStore.refreshMember), also with its expiry;
 *  - the one-time free week.
 * The older single-"Premium" flag in DataStore ([UserProfile.isPremium]) no longer opens anything ([legacyTiers]).
 *
 * Everything paid closes, while every piece of data stays, when:
 *  - the app's own signature check fails (AppIntegrity.tampered);
 *  - the phone is overdue to reach the server (PlanClock.locked: a clock that never runs backwards, anchored to the
 *    server's time whenever one is seen);
 *  - `v2/config` says this build is too old or blocked (AppConfig.blocked).
 */
object EntitlementGate {
    /** Re-check with Play (and the server) at launch, whenever the phone comes back online, and at least this often. */
    const val RECHECK_MS = 24L * 3_600_000L
    /** Coming back online re-checks at most this often (the online answer always wins). */
    const val ONLINE_RECHECK_MIN_MS = 10L * 60_000L

    /** Older Play tiers and comp flags open nothing in local-only (there are no such paid users). */
    val legacyTiers: Boolean get() = false

    /** True while no paid feature may open. */
    val closed: Boolean get() = closedBy(AppIntegrity.tampered, PlanClock.locked, AppConfig.blocked)

    /** Pure (tested). */
    fun closedBy(tampered: Boolean, clockLocked: Boolean, configBlocked: Boolean): Boolean = tampered || clockLocked || configBlocked

    /** Pure (tested): whether a Play re-check is due now. */
    fun recheckDue(lastCheck: Long, now: Long, cameOnline: Boolean): Boolean =
        lastCheck <= 0L || now - lastCheck >= RECHECK_MS || now < lastCheck ||
            (cameOnline && now - lastCheck >= ONLINE_RECHECK_MIN_MS)
}
