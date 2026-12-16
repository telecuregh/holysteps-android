package com.holysteps.app.data

import android.content.Context
import android.content.SharedPreferences
import java.io.File

/**
 * SharedPreferences, encrypted on the phone. Every app-owned settings file with anything personal in it goes through
 * here (`ctx.sealedPrefs(NAME)` instead of `ctx.getSharedPreferences(NAME, MODE_PRIVATE)`): the whole file, keys and
 * values, is sealed with [LocalCrypto] (AES-256-GCM, a key that never leaves Android's Keystore) and kept in
 * `no_backup/sealed_prefs/NAME.hsp`. It behaves like SharedPreferences: same getters, editor, apply/commit and listeners.
 *
 * Moving over is automatic and safe: the first time a store opens, the older plain XML file (if any) is read, written
 * here encrypted, read back and compared, and only then deleted. If anything fails on the way, the plain file is kept
 * and the move is tried again next time, so nothing is ever lost; running it again is harmless.
 *
 * Usable whenever the phone has been unlocked once since it started (Keystore keys and app storage both need that),
 * which covers background workers, alarms, widgets and the watch sync. Before the first unlock it throws, exactly
 * like the plain SharedPreferences it replaces.
 */
object SealedPrefs {
    /** Device-protected plain files that must be read before the first unlock, and nothing personal: never sealed. */
    val PLAIN_ALLOWED: Set<String> = setOf("wake_alarm_dp")

    private val stores = HashMap<String, SealedSharedPreferences>()

    fun of(ctx: Context, name: String): SharedPreferences {
        val app = ctx.applicationContext ?: ctx
        synchronized(stores) {
            stores[name]?.let { return it }
            if (!DirectBoot.unlocked(app)) {
                throw IllegalStateException("SharedPreferences in credential encrypted storage are not available until after user is unlocked")
            }
            val store = SealedSharedPreferences(
                name = name,
                file = File(File(app.noBackupFilesDir, DIR), "$name.hsp"),
                sealer = KeystoreSealer,
                legacy = FrameworkLegacy(app, name),
                dispatch = MainThreadDispatch,
            )
            stores[name] = store
            return store
        }
    }

    /** Every store's file, for "delete everything on this phone". */
    fun dir(ctx: Context): File = File(ctx.applicationContext.noBackupFilesDir, DIR)

    const val DIR = "sealed_prefs"

    /** Opens every store that has a file, off the main thread, so the screens that need them don't wait on the Keystore. */
    fun prewarm(ctx: Context) {
        val app = ctx.applicationContext
        Thread({
            runCatching {
                dir(app).listFiles()?.filter { it.name.endsWith(".hsp") }?.forEach { f -> runCatching { of(app, f.name.removeSuffix(".hsp")).contains("") } }
            }
        }, "sealed-prefs-warm").apply { isDaemon = true; priority = Thread.NORM_PRIORITY - 1 }.start()
    }

    private object MainThreadDispatch : (Runnable) -> Unit {
        private val main by lazy { android.os.Handler(android.os.Looper.getMainLooper()) }
        override fun invoke(r: Runnable) {
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) r.run() else main.post(r)
        }
    }

    /** The plain XML file Android kept before. Read through Android itself, so its own format and backup file are honoured. */
    private class FrameworkLegacy(private val app: Context, private val name: String) : SealedSharedPreferences.Legacy {
        private val xml get() = File(File(app.applicationInfo.dataDir, "shared_prefs"), "$name.xml")
        override fun exists() = xml.exists() || File(xml.path + ".bak").exists()
        override fun read(): Map<String, Any?> = app.getSharedPreferences(name, Context.MODE_PRIVATE).all
        override fun delete(): Boolean = app.deleteSharedPreferences(name)
    }
}

/** `ctx.sealedPrefs(NAME)`: the encrypted replacement for `ctx.getSharedPreferences(NAME, Context.MODE_PRIVATE)`. */
fun Context.sealedPrefs(name: String): SharedPreferences = SealedPrefs.of(this, name)

object KeystoreSealer : ByteSealer {
    override fun seal(plain: ByteArray) = LocalCrypto.seal(plain)
    override fun open(data: ByteArray) = LocalCrypto.open(data)
    override fun isSealed(data: ByteArray) = LocalCrypto.isSealed(data)
}

