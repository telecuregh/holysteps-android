package com.holysteps.app.data

/**
 * First-run navigation between the welcome screen (create an account or sign in) and setup (onboarding), with no
 * Android in it so it is tested on a computer (FirstRunGateTest).
 *
 * Someone who started setup can always get back to the welcome screen: every setup step has a "Sign in" button, and
 * system back on the first step goes back there instead of leaving the app. Signing in from it is the same sign-in as
 * on first launch, so it finishes setup the same way.
 */
object FirstRunGate {
    /** Automatic restore may replace an empty install only, and only from the signed-in account. */
    fun autoRestore(fresh: Boolean, localKey: Boolean, signedIn: Boolean, matchingKey: Boolean): Boolean =
        fresh && !localKey && signedIn && matchingKey

    /**
     * Whether the welcome screen shows instead of the app. [accountOnPhone]: this phone already holds an account, which
     * normally skips it; [reopened]: the person asked for it again from setup.
     */
    fun showWelcome(completedOnboarding: Boolean, seenPrompt: Boolean, accountOnPhone: Boolean, reopened: Boolean): Boolean =
        !completedOnboarding && !seenPrompt && (!accountOnPhone || reopened)

    /** System back during setup: the step before [step], or null on the first step (back to the welcome screen). */
    fun <T> previousStep(flow: List<T>, step: T): T? = flow.indexOf(step).let { i -> if (i > 0) flow[i - 1] else null }

    /** The welcome screen's tab when reopened from setup: sign in when asked for, or when this phone already has an account. */
    fun welcomeTab(signInAsked: Boolean, accountOnPhone: Boolean): String = if (signInAsked || accountOnPhone) "signin" else "create"
}
