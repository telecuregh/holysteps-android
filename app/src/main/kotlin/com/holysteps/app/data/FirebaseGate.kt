package com.holysteps.app.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.File

/**
 * The only way into Firebase Auth, Firestore and App Check.
 *
 * Owner decision (Dec 17): HolySteps accounts are back. Every install has one HolySteps account, a Firebase anonymous
 * sign-in made at the first start ([ensureSignedIn]), so the admin console can grant access to it and license codes
 * redeem onto it ([AccountPass]). Personal data still stays on the phone, encrypted; groups stay on the relay.
 *
 * A Kids Profile never touches Firebase: every call here then answers null without creating anything. Teen Mode has
 * its own fresh account (TeenMode.signOutForTeenMode), which holds only what the server writes.
 */
object FirebaseGate {
    /** Firebase Auth keeps its signed-in user in this SharedPreferences file (name prefix) under this key. */
    const val AUTH_STORE_PREFIX = "com.google.firebase.auth.api.Store"
    const val AUTH_USER_KEY = "com.google.firebase.auth.FIREBASE_USER"

    @Volatile private var opened = false
    private val signInLock = Mutex()

    /** Pure: whether [sharedPrefsDir] holds a Firebase user saved earlier (read as a file: nothing starts). Tested. */
    fun hasPersistedUser(sharedPrefsDir: File): Boolean =
        sharedPrefsDir.listFiles()?.any { f ->
            f.isFile && f.name.startsWith(AUTH_STORE_PREFIX) && f.name.endsWith(".xml") && f.length() in 1..2_000_000 &&
                runCatching { f.readText().contains(AUTH_USER_KEY) }.getOrDefault(false)
        } ?: false

    /** Pure: whether Firebase may be opened now: everywhere except a Kids Profile. Tested. */
    fun mayOpen(kids: Boolean): Boolean = !kids

    /** True unless this is a Kids Profile. */
    fun needed(@Suppress("UNUSED_PARAMETER") ctx: Context): Boolean = mayOpen(kids = KidsMode.active)

    /** Whether Auth/Firestore were created in this process (tests and diagnostics). */
    val isOpen: Boolean get() = opened

    private fun open(ctx: Context): Boolean {
        if (!needed(ctx)) return false
        if (!opened) synchronized(this) {
            if (!opened) {
                val app = ctx.applicationContext as? android.app.Application ?: return false
                // App Check: a token for the account's own Firebase calls (no auto-refresh).
                com.holysteps.app.security.AppCheckSetup.install(app)
                // No plain on-disk Firestore cache, before Firestore is first used.
                LocalOnlyMigration.memoryOnlyFirestore()
                opened = true
            }
        }
        return true
    }

    fun auth(ctx: Context): FirebaseAuth? = if (open(ctx)) runCatching { FirebaseAuth.getInstance() }.getOrNull() else null
    fun firestore(ctx: Context): FirebaseFirestore? = if (open(ctx)) runCatching { FirebaseFirestore.getInstance() }.getOrNull() else null

    /** This install's account user, if it exists yet (null in a Kids Profile). Nothing is created. */
    fun currentUser(ctx: Context = com.holysteps.app.HolyStepsApp.instance): FirebaseUser? = auth(ctx)?.currentUser

    /**
     * The account, made now if this install has none yet (anonymous: no email, no name). A sign-in the server no longer
     * knows (deleted or disabled) is replaced by a fresh one. Null offline (tried again at the next start or call) and
     * in a Kids Profile.
     */
    suspend fun ensureSignedIn(ctx: Context): FirebaseUser? = signInLock.withLock {
        val a = auth(ctx) ?: return@withLock null
        a.currentUser?.let { u ->
            val gone = try { u.reload().await(); false }
                catch (e: CancellationException) { throw e }
                catch (e: FirebaseAuthInvalidUserException) { e.errorCode != "ERROR_USER_DISABLED" }
                catch (_: Exception) { false }   // offline: keep it
            if (!gone) return@withLock u
            runCatching { a.signOut() }
        }
        // A new account: nothing from an older one is left to move (LocalOnlyMigration never runs for it).
        runCatching { LocalOnlyMigration.noOldAccount(ctx) }
        try { a.signInAnonymously().await().user } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
    }
}
