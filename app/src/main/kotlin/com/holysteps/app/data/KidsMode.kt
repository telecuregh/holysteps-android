package com.holysteps.app.data

/**
 * While a child's space (Kids profile) is open, HolySteps sends nothing about it and streams nothing (COPPA; teen legal
 * package §4.1): no feature counts, live-view pings or problem reports ([FeatureUse]), and no audio is fetched from the
 * server. Bedtime stories play only from recordings already saved on the phone (the parent gets them ready from the
 * grown-up side, Kids profiles → "Get bedtime stories ready"). A console recording that would stream is skipped.
 *
 * On from the moment the child's space opens until the parent's PIN closes it, including the story player the child
 * opens from there. Teens can't make Kids profiles ([TeenProfile]). Same switch as the iPhone's KidsMode.
 */
object KidsMode {
    @Volatile var active: Boolean = false

    /** The child's space's route ("kids_mode/{id}"). */
    const val ROUTE_PREFIX = "kids_mode"

    /**
     * Pure: is a child's space open anywhere in this back stack ([routes], oldest first)? While it is, the tab bar, the
     * now-playing bar and links or notifications that would open other screens stay away, so only the parent's PIN
     * leads out (a bedtime story the child opens from there counts as inside).
     */
    fun inKidsSpace(routes: List<String?>): Boolean = routes.any { it?.startsWith(ROUTE_PREFIX) == true }

    /**
     * Pure: the switch after the screen changed. A child's space still in the back stack keeps it on; once none is
     * (the PIN closed it, or it was left some other way), it is off again, so the grown-up side streams as usual.
     */
    fun afterNavigation(wasActive: Boolean, routes: List<String?>): Boolean = wasActive && inKidsSpace(routes)

    // ── Staying in the child's space (owner, Dec 10) ─────────────────────────
    // Which child's space is open is kept on the phone, so closing the app (swiping it away, a restart, the system
    // ending it in the background) reopens straight into that space. Only the parent's PIN ([leave]) forgets it.

    private const val PREFS = "kids_mode"
    private const val K_KID = "active_kid"

    /** The child whose space is open, kept across app restarts; null when none is. */
    fun savedKid(ctx: android.content.Context): String? =
        ctx.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).getString(K_KID, null)?.takeIf { it.isNotBlank() }

    /** The child's space for [kidId] opened. Written at once (commit), so a kill right after still reopens it. */
    fun enter(ctx: android.content.Context, kidId: String) {
        active = true
        if (savedKid(ctx) != kidId) ctx.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
            .edit().putString(K_KID, kidId).commit()
    }

    /** The parent's PIN closed it (or the profile is gone): nothing reopens. */
    fun leave(ctx: android.content.Context) {
        active = false
        ctx.applicationContext.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE).edit().remove(K_KID).commit()
    }

    /**
     * Pure: where the app must go now. With a saved child's space ([savedKid]) that isn't open in the back stack
     * ([inKids] false) and whose profile still exists ([kidIds]), the route of that space; otherwise null.
     */
    fun reopenRoute(savedKid: String?, inKids: Boolean, kidIds: Set<String>): String? =
        if (savedKid.isNullOrBlank() || inKids || savedKid !in kidIds) null else "$ROUTE_PREFIX/$savedKid"

    /** Pure: may audio from [url] play while a child's space is open? Only a file already on the phone. */
    fun mayPlay(url: String?, kids: Boolean = active): Boolean =
        !kids || url.isNullOrBlank() || url.startsWith("file:") || url.startsWith("/") || url.startsWith("content:")
}
