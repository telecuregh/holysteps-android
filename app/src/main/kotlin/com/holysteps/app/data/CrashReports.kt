package com.holysteps.app.data

import android.content.Context

/**
 * Crash reports (Firebase Crashlytics) only after the person says yes (privacy review H3/M7, Dec 15). Off by default:
 * the manifest turns automatic collection off (firebase_crashlytics_collection_enabled = false) and the app turns it
 * on only with consent. Never in Teen Mode or while a child's space (Kids profile) is open. Reports recorded while it
 * was off are deleted, never sent later. The choice is asked once, after onboarding, and can be changed in Profile.
 */
object CrashReports {
    private const val PREFS = "crash_reports"
    private const val K_ON = "on"

    const val TITLE = "Help us fix crashes?"
    const val BODY = "If HolySteps crashes, it can send a crash report to Google Firebase Crashlytics so we can fix it: the app version, phone model, Android version, the part of the app's code that failed, and a random ID for this install. No name, account ID, health or faith information goes with it. It stays off unless you turn it on, and you can change it any time in Profile."
    const val YES = "Send crash reports"
    const val NO = "Don't send"
    const val SETTING = "Send crash reports"
    const val SETTING_ON = "On: if the app crashes, a report goes to Google Firebase Crashlytics. No name, account ID, health or faith information."
    const val SETTING_OFF = "Off: nothing is sent when the app crashes."
    /** The Privacy summary's line (LegalText). */
    const val LEGAL = "Crash reports go to Google Firebase Crashlytics only if you turn them on (Profile, Your data). They're never sent in Teen Mode or from a Kids profile."
    const val SETTING_TEEN = "Off in Teen Mode: nothing is sent when the app crashes."

    /** Pure: whether reports may be collected now. Only a "yes", and never in Teen Mode or a child's space. */
    fun enabled(choice: Boolean?, teen: Boolean, kids: Boolean): Boolean = choice == true && !teen && !kids

    /** Pure: whether to ask (once, never in Teen Mode or a child's space). */
    fun shouldAsk(choice: Boolean?, teen: Boolean, kids: Boolean, onboarded: Boolean): Boolean =
        choice == null && onboarded && !teen && !kids

    /** The person's choice: null when not asked yet (off). */
    fun choice(ctx: Context): Boolean? {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return if (p.contains(K_ON)) p.getBoolean(K_ON, false) else null
    }

    fun set(ctx: Context, on: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_ON, on).apply()
        apply(ctx)
    }

    /** Applies the choice to Crashlytics: at start, after a change, and when a child's space opens or closes. */
    fun apply(ctx: Context, kids: Boolean = KidsMode.active) {
        val want = enabled(choice(ctx), TeenMode.isTeen, kids)
        runCatching {
            val c = com.google.firebase.crashlytics.FirebaseCrashlytics.getInstance()
            if (want && !c.isCrashlyticsCollectionEnabled()) {
                c.deleteUnsentReports()   // anything recorded while it was off is never sent
                c.setCrashlyticsCollectionEnabled(true)
            } else if (!want) {
                c.setCrashlyticsCollectionEnabled(false)
                c.deleteUnsentReports()
            }
        }
    }
}
