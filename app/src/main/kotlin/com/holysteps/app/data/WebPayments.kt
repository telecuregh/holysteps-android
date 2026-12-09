package com.holysteps.app.data

/** Website/Galaxy builds use HolySteps checkout. The Google Play build sells app subscriptions only through Play. */
object WebPayments {
    const val ENABLED = true

    /** "web", "play" or "galaxy" (see app/build.gradle.kts). */
    val STORE: String get() = com.holysteps.app.BuildConfig.STORE

    /** True for the Google Play release. */
    val viaPlay: Boolean get() = STORE == "play"

    /** Fail closed: the Play build never links to an external checkout for a digital app subscription. */
    const val PLAY_LINK_OUT = false

    /** Legacy website-copy switch. It must remain false now that Play Billing is the checkout. */
    const val playNamesSiteOnly = false

    /** What the Play build says when someone wants a plan. */
    const val PLAY_HOW_TO_BUY = "Subscriptions in this app are purchased and managed securely through Google Play."
    /** Shields each plan adds at the start of every month (instead of selling them). */
    const val MONTHLY_PLAN_SHIELDS = 2
    const val SHIELD_CAP = 10
}
