package com.holysteps.app.security

import android.app.Application
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.holysteps.app.BuildConfig
import java.util.concurrent.TimeUnit

/**
 * Firebase App Check: Firestore, Auth and our own server can tell requests from the real HolySteps app on a real phone
 * apart from scripts using the public Firebase key (security audit S4). Installed only by [com.holysteps.app.data.FirebaseGate],
 * when the one-time local-only move still needs the old account; never at start-up, in Teen Mode or a Kids Profile.
 *
 *  - Store builds (release, Play, Galaxy): Play Integrity.
 *  - Debug builds: the debug provider, which exists only in debug builds (debugImplementation) and is loaded by name,
 *    so no release build contains it. Its debug secret is printed to logcat once and must be added in the Firebase
 *    console (App Check → Apps → Manage debug tokens) for a test phone's requests to count as valid.
 *
 * Monitor mode only: nothing is enforced until the owner turns enforcement on in the Firebase console, so a phone that
 * can't get a token (no Play services, a sideloaded copy) keeps working exactly as before. The token says nothing about
 * the person: it is not linked to the account, which is why map tiles use it instead of the sign-in token.
 */
object AppCheckSetup {
    @Volatile private var installed = false

    fun install(app: Application) {
        if (installed) return
        runCatching {
            FirebaseApp.initializeApp(app) ?: return
            val appCheck = FirebaseAppCheck.getInstance()
            appCheck.installAppCheckProviderFactory(debugFactory() ?: PlayIntegrityAppCheckProviderFactory.getInstance())
            // No standing refresh: a token is fetched only when the one-time move makes a Firebase call (FirebaseGate).
            appCheck.setTokenAutoRefreshEnabled(false)
            installed = true
        }
    }

    /** The debug provider, only in debug builds (absent from every store build). */
    private fun debugFactory(): AppCheckProviderFactory? {
        if (!BuildConfig.DEBUG) return null
        return runCatching {
            Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                .getMethod("getInstance").invoke(null) as AppCheckProviderFactory
        }.getOrNull()
    }

    /**
     * A current App Check token (the SDK caches and refreshes it), or null if there is none yet. Blocks: call it off the
     * main thread. Sent to our own server as X-Firebase-AppCheck; it carries no account id.
     */
    fun tokenBlocking(timeoutSec: Long = 5): String? {
        if (!installed) return null
        return runCatching {
            Tasks.await(FirebaseAppCheck.getInstance().getAppCheckToken(false), timeoutSec, TimeUnit.SECONDS)?.token
        }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
