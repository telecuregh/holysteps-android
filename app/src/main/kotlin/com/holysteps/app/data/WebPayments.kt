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
     * On: the US Play build sells through Google Play's external content links program (US only, since Oct 29, 2025):
     * Play shows its notice, then the website checkout opens in a Custom Tab inside the app. Google charges its
     * program fee on those sales (reported with the external transaction token). The owner must enroll the app in
     * the program in Play Console; until Play reports it available, US buyers get the email-link sheet instead, and
     * outside the US the Play build sells nothing (PurchaseRegion).
     */
    const val PLAY_LINK_OUT = true

    /** The Play build only tells people where plans are sold; it opens no checkout. */
    val playNamesSiteOnly: Boolean get() = viaPlay && !PLAY_LINK_OUT

    /** What the Play build says when someone wants a plan. */
    const val PLAY_HOW_TO_BUY = "Plans are sold on our website, holysteps.org. Open it in your browser and pay by card " +
        "(secure checkout by Stripe). Your license key comes by email: enter it here under “Have a license key or QR code?”."
    /** Shields each plan adds at the start of every month (instead of selling them). */
    const val MONTHLY_PLAN_SHIELDS = 2
    const val SHIELD_CAP = 10
}
