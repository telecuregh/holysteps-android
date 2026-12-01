package com.holysteps.app.data

/**
 * HolySteps sells plans only on its website (holysteps.org, card checkout by Stripe), in every build,
 * including the one from Google Play. After paying, the buyer's plan switches on in the app by itself, and a license
 * key with its QR code arrives by email, to use on this phone or another (Profile → Redeem a code).
 * Google Play Billing is kept only so people who subscribed through Play in the past still get their access back.
 */
object WebPayments {
    const val ENABLED = true

    /** "web", "play" or "galaxy" (see app/build.gradle.kts). */
    val STORE: String get() = com.holysteps.app.BuildConfig.STORE

    /** The Play build may only link out where Google's program allows it (the US). */
    val viaPlay: Boolean get() = STORE == "play"

    /**
     * Off: the Play build never opens the website's checkout. A tap-through from a Play app counts only under Google's
     * external content links program, and Google charges a fee on every sale made within 24 hours of one (10% of the
     * first $1M a year, then 20%). Instead the Play build names the website in plain words, which US rules let any app
     * do, and people redeem the license key from their email. Turning this on means enrolling in that program first.
     */
    const val PLAY_LINK_OUT = false

    /** The Play build only tells people where plans are sold; it opens no checkout. */
    val playNamesSiteOnly: Boolean get() = viaPlay && !PLAY_LINK_OUT

    /** What the Play build says when someone wants a plan. */
    const val PLAY_HOW_TO_BUY = "Plans are sold on our website, holysteps.org. Open it in your browser and pay by card " +
        "(secure checkout by Stripe). Your license key comes by email: enter it here under “Have a license key or QR code?”."
    /** Shields each plan adds at the start of every month (instead of selling them). */
    const val MONTHLY_PLAN_SHIELDS = 2
    const val SHIELD_CAP = 10
}
