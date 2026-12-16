package com.holysteps.app.data

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import java.io.File

/**
 * The only way into Firebase Auth, Firestore and App Check (local-only: the app has no account and no Firestore).
 * They are created lazily, and only while the one-time move ([LocalOnlyMigration]) still has to run for a phone that
 * was signed in to the old account. A fresh install, a phone that has moved, Teen Mode and Kids Profiles never touch
 * them: every call here then answers null without creating anything.
 */
object FirebaseGate {
    /** Firebase Auth keeps its signed-in user in this SharedPreferences file (name prefix) under this key. */
    const val AUTH_STORE_PREFIX = "com.google.firebase.auth.api.Store"
    const val AUTH_USER_KEY = "com.google.firebase.auth.FIREBASE_USER"

    @Volatile private var opened = false

    /** Pure: whether [sharedPrefsDir] holds a Firebase user saved by an older version (read as a file: nothing starts). Tested. */
    fun hasPersistedUser(sharedPrefsDir: File): Boolean =
        sharedPrefsDir.listFiles()?.any { f ->
            f.isFile && f.name.startsWith(AUTH_STORE_PREFIX) && f.name.endsWith(".xml") && f.length() in 1..2_000_000 &&
                runCatching { f.readText().contains(AUTH_USER_KEY) }.getOrDefault(false)
        } ?: false

    /** Pure: whether Firebase may be opened now. Tested. */
    fun mayOpen(migrationDone: Boolean, persistedUser: Boolean, kids: Boolean, teen: Boolean): Boolean =
        !migrationDone && persistedUser && !kids && !teen

    private fun sharedPrefsDir(ctx: Context) = File(ctx.applicationContext.applicationInfo.dataDir, "shared_prefs")

    /** True while the move still needs the old account (and this isn't a Kids Profile or Teen Mode). */
    fun needed(ctx: Context): Boolean = mayOpen(
        migrationDone = runCatching { LocalOnlyMigration.done(ctx) }.getOrDefault(true),
        persistedUser = hasPersistedUser(sharedPrefsDir(ctx)),
        kids = KidsMode.active, teen = TeenMode.isTeen,
    )

    /** Whether Auth/Firestore were created in this process (tests and diagnostics). */
    val isOpen: Boolean get() = opened

    private fun open(ctx: Context): Boolean {
        if (!needed(ctx)) return false
        if (!opened) synchronized(this) {
            if (!opened) {
                val app = ctx.applicationContext as? android.app.Application ?: return false
                // App Check: a token only now, for the move's own Firebase calls (no auto-refresh).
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

    /** The old account's user while the move still has to run; null otherwise (nothing is created). */
    fun currentUser(ctx: Context = com.holysteps.app.HolyStepsApp.instance): FirebaseUser? = auth(ctx)?.currentUser
}
