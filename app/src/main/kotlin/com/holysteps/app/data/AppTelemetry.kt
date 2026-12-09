package com.holysteps.app.data

import android.app.Application
import android.content.Context

/**
 * What used to be user monitoring (the app "hello" and screen timeline endpoints). Since 1.4.392 (subpoena-free) the app
 * sends neither: no "hello" with this install, the phone and a sign-in token (the server turned the network address
 * into a city), and no per-person screen timeline. HolySteps keeps no record of when or where a person opens the app.
 *
 * Kept as a no-op so older call sites stay harmless. Anonymous feature counts with no sign-in and no device id still
 * go through [FeatureUse] when the console's switch is on; crash reports carry no account and no network address.
 */
object AppTelemetry {
    /** The old "Share app activity" choice; cleared on first start of this version (its preference file stays valid). */
    const val SHARE_PREFS = "app_activity"
    private const val PREFS = "app_telemetry"
    /** Kept for the batching rules' tests: nothing is posted any more. */
    const val MAX_PER_POST = 100

    /** From HolyStepsApp.onCreate. Forgets the install id and any old sharing choice, so nothing can be sent later. */
    fun init(application: Application) {
        runCatching {
            application.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
            application.getSharedPreferences(SHARE_PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        }
    }

    /** Nothing is sent: there is no network call in this object (a test checks it). */
    fun screen(route: String?, faith: Boolean, arg: (String) -> String?) = Unit
    fun screenKey(key: String) = Unit
    fun signedIn(ctx: Context, signup: Boolean, method: String) = Unit
    fun restored(ctx: Context) = Unit

    /** Sharing activity with an account no longer exists. */
    fun shareOn(ctx: Context): Boolean = false
    fun shareExplicitlyOff(ctx: Context): Boolean = true
}
