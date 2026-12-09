package com.holysteps.app.data

import android.app.Application
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ProcessLifecycleOwner
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * User monitoring, the phone's side of the admin's monitoring contract (POST /api/app/hello and /api/app/screens):
 *
 *  - hello: this install (a random id made once), the phone, the app version and how it was installed, sent at every
 *    cold start, on coming back after 30+ minutes away, right after signing in or creating an account, and on the first
 *    launch of a new version. Always sent: the account's devices and sign-ins are kept for its security.
 *  - screens: which screen keys were opened and when, in batches (at most once a minute while open, and when the app
 *    goes to the background), only while "Share app activity with HolySteps" is on. It is OFF until the person turns it
 *    on (Profile). Health screens are not recorded at all (not even as "health").
 *
 * The hello carries the phone's model, never the name the person gave their phone, and no time zone: where the
 * connection comes from is worked out on the server, to the city and country only.
 *
 * Fire and forget, off the main thread; a few failed tries and it gives up. Never anything a person writes, logs, prays,
 * tracks or listens to: no titles, no search text, no free text.
 */
object AppTelemetry {
    /** This install only: never backed up, so a restored phone is a new install. */
    private const val PREFS = "app_telemetry"
    /** The person's choice, backed up with their other settings (Backup.SHARED_FILES). */
    const val SHARE_PREFS = "app_activity"
    private const val K_INSTALL = "install_id"
    private const val K_BUILD = "build"
    private const val K_SHARE = "share"
    private const val K_SHARE_AT = "share_at"
    private const val PATH_HELLO = "/app/hello"
    private const val PATH_SCREENS = "/app/screens"
    const val SCREENS_GAP_MS = 60_000L
    const val MAX_PER_POST = 100
    const val MAX_TRIES = 3
    private const val SIGNIN_COVERS_RESTORE_MS = 10 * 60_000L

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val screensLock = Mutex()
    private val batch = ScreenBatch()
    @Volatile private var app: Context? = null
    @Volatile private var sessionId: String? = null
    @Volatile private var started = false
    @Volatile private var stoppedAt = 0L
    @Volatile private var lastScreensAt = 0L
    @Volatile private var screenFailures = 0
    @Volatile private var retryScreensAt = 0L
    @Volatile private var lastSigninAt = 0L

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private fun sharePrefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(SHARE_PREFS, Context.MODE_PRIVATE)

    /** From HolyStepsApp.onCreate (the main thread): watches the whole app coming to the front and going away. */
    fun init(application: Application) {
        app = application.applicationContext
        adoptOldChoice(application)
        runCatching {
            ProcessLifecycleOwner.get().lifecycle.addObserver(LifecycleEventObserver { _, e ->
                when (e) {
                    Lifecycle.Event.ON_START -> onForeground()
                    Lifecycle.Event.ON_STOP -> onBackground()
                    else -> {}
                }
            })
        }
    }

    /** A random id for this install, made once and kept (updates keep it; a new phone or a reinstall gets a new one). */
    @Synchronized fun installId(ctx: Context): String {
        val p = prefs(ctx)
        p.getString(K_INSTALL, null)?.takeIf { it.isNotBlank() }?.let { return it }
        val id = UUID.randomUUID().toString()
        p.edit().putString(K_INSTALL, id).commit()
        return id
    }

    // ── "Share app activity with HolySteps" ───────────────────────────────────

    /** Off until the person turns it on, here or in the old "Share how I use HolySteps" (whose answer is kept). */
    fun shareOn(ctx: Context): Boolean {
        val p = sharePrefs(ctx)
        return TelemetryRules.timelineOn(if (p.contains(K_SHARE)) p.getBoolean(K_SHARE, false) else null, FeatureUse.shareChoice(ctx))
    }

    /** True only when the person said no (here or in the old switch); never chosen is not a no. */
    fun shareExplicitlyOff(ctx: Context): Boolean {
        val p = sharePrefs(ctx)
        return if (p.contains(K_SHARE)) !p.getBoolean(K_SHARE, false) else FeatureUse.shareChoice(ctx) == false
    }

    /** When the person last flipped the switch (ms), or null if they never have. */
    fun shareSetAt(ctx: Context): Long? = sharePrefs(ctx).getLong(K_SHARE_AT, 0L).takeIf { it > 0 }

    fun setShare(ctx: Context, on: Boolean) {
        sharePrefs(ctx).edit().putBoolean(K_SHARE, on).putLong(K_SHARE_AT, System.currentTimeMillis()).apply()
        if (!on) {
            batch.clear()
            // The old account-linked usage stops too, and what it kept is deleted.
            FeatureUse.setShare(ctx, false)
        }
    }

    /** The old switch's answer becomes this one's, so someone who said no stays off (and it is backed up from now on). */
    private fun adoptOldChoice(ctx: Context) {
        val p = sharePrefs(ctx)
        if (!p.contains(K_SHARE)) FeatureUse.shareChoice(ctx)?.let { p.edit().putBoolean(K_SHARE, it).apply() }
    }

    // ── Screens ───────────────────────────────────────────────────────────────

    /** A NavHost destination (the NavController's listener): sent as its allowlist key; health screens are dropped. */
    fun screen(route: String?, faith: Boolean, arg: (String) -> String?) {
        val c = app ?: return
        if (!shareOn(c)) return
        val key = ScreenKeys.keyFor(route, faith, arg)
        if (key == ScreenKeys.HEALTH) return
        record(c, key)
    }

    /** A screen that isn't a NavHost route (sign-in, the plans sheet), by its allowlist key. */
    fun screenKey(key: String) {
        val c = app ?: return
        if (!shareOn(c)) return
        val allowed = ScreenKeys.allowed(key)
        if (allowed == ScreenKeys.HEALTH) return
        record(c, allowed)
    }

    private fun record(c: Context, key: String) {
        if (key == ScreenKeys.HEALTH) return
        batch.add(key, System.currentTimeMillis())
        flushScreens(c, background = false)
    }

    /** While open, at most once a minute (one post); going to the background, everything waiting. */
    private fun flushScreens(c: Context, background: Boolean) {
        val now = System.currentTimeMillis()
        // Waits for the hello's session (they're dropped if the hello never gets through).
        val sid = sessionId ?: return
        if (batch.size == 0 || now < retryScreensAt) return
        if (!background && now - lastScreensAt < SCREENS_GAP_MS) return
        lastScreensAt = now
        scope.launch { sendScreens(c, sid, all = background) }
    }

    private suspend fun sendScreens(c: Context, sid: String, all: Boolean) = screensLock.withLock {
        if (!shareOn(c)) { batch.clear(); return@withLock }
        do {
            val events = batch.take(MAX_PER_POST)
            if (events.isEmpty()) return@withLock
            val body = JSONObject().put("installId", installId(c)).put("sessionId", sid)
                .put("events", JSONArray().also { a -> events.forEach { (k, t) -> a.put(JSONObject().put("s", k).put("t", t)) } })
            val r = post(PATH_SCREENS, body)
            if (!r.ok) {
                screenFailures++
                // The server refused them, or a few tries failed: drop them rather than pile up.
                if (r.code in 400..499 || screenFailures >= MAX_TRIES) { batch.clear(); screenFailures = 0; retryScreensAt = 0L }
                else { batch.putBack(events); retryScreensAt = System.currentTimeMillis() + TelemetryRules.backoffMs(screenFailures) }
                return@withLock
            }
            screenFailures = 0
        } while (all)
    }

    // ── Hello ─────────────────────────────────────────────────────────────────

    private fun onForeground() {
        val c = app ?: return
        val now = System.currentTimeMillis()
        val saved = prefs(c).let { if (it.contains(K_BUILD)) it.getInt(K_BUILD, 0) else null }
        val event = TelemetryRules.foregroundEvent(!started, saved, BuildConfig.VERSION_CODE, if (stoppedAt > 0) now - stoppedAt else null)
        started = true
        if (event != null) hello(c, event, null)
    }

    private fun onBackground() {
        val c = app ?: return
        stoppedAt = System.currentTimeMillis()
        flushScreens(c, background = true)
    }

    /** Right after signing in to or creating an account. [method]: password, email-code or restore. */
    fun signedIn(ctx: Context, signup: Boolean, method: String) {
        lastSigninAt = System.currentTimeMillis()
        hello(ctx.applicationContext, if (signup) "signup" else "signin", method)
    }

    /** A backup was restored onto this phone: a sign-in by restore, unless an account sign-in just reported it. */
    fun restored(ctx: Context) {
        if (System.currentTimeMillis() - lastSigninAt < SIGNIN_COVERS_RESTORE_MS) return
        signedIn(ctx, signup = false, method = "restore")
    }

    private fun hello(c: Context, event: String, method: String?) {
        scope.launch {
            val body = runCatching { helloBody(c, event, method) }.getOrNull() ?: return@launch
            for (attempt in 1..MAX_TRIES) {
                val r = post(PATH_HELLO, body)
                if (r.ok) {
                    prefs(c).edit().putInt(K_BUILD, BuildConfig.VERSION_CODE).apply()
                    val next = runCatching { JSONObject(r.text()).optString("sessionId") }.getOrNull()?.trim()?.take(120)
                    if (!next.isNullOrBlank() && next != sessionId) {
                        sessionId?.let { old -> sendScreens(c, old, all = true) }   // what was seen so far belongs to the old session
                        sessionId = next
                    }
                    flushScreens(c, background = false)
                    return@launch
                }
                if (r.code in 400..499 && r.code != 408 && r.code != 429) break    // refused: trying again won't help
                if (attempt < MAX_TRIES) delay(TelemetryRules.backoffMs(attempt))
            }
            // Never heard back: screens seen meanwhile can't be placed in a session.
            if (sessionId == null) batch.clear()
        }
    }

    private fun post(path: String, body: JSONObject): Vault.HttpResult =
        Vault.request("POST", path, mapOf("Content-Type" to "application/json"), body.toString().toByteArray(Charsets.UTF_8),
            maxBytes = 64 * 1024, tokenOptional = true)

    /** The hello's body: this install, the phone and the app. Nothing the person wrote, and no names. */
    private fun helloBody(c: Context, event: String, method: String?): JSONObject {
        val cr = c.contentResolver
        val info = packageInfo(c)
        val env = JSONObject()
            .put("emulator", TelemetryRules.looksLikeEmulator(Build.FINGERPRINT, Build.MODEL, Build.MANUFACTURER, Build.BRAND, Build.DEVICE, Build.PRODUCT, Build.HARDWARE))
            .put("testLab", TelemetryRules.isTestLab(runCatching { Settings.System.getString(cr, "firebase.test.lab") }.getOrNull()))
            .put("debuggable", (c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0)
            .put("simulator", false)
        return JSONObject()
            .put("installId", installId(c))
            .put("event", event)
            .put("platform", "android")
            .put("appVersion", BuildConfig.VERSION_NAME)
            .put("build", BuildConfig.VERSION_CODE.toString())
            .put("os", "Android")
            .put("osVersion", Build.VERSION.RELEASE.orEmpty())
            .put("manufacturer", Build.MANUFACTURER.orEmpty())
            .put("model", Build.MODEL.orEmpty())
            // A name for the model ("Galaxy S25 Ultra") from the model code only: the phone's own name is never read.
            .also { o -> TelemetryRules.modelName(Build.MANUFACTURER, Build.MODEL)?.let { o.put("deviceName", it) } }
            .put("deviceClass", TelemetryRules.deviceClass(c.resources.configuration.smallestScreenWidthDp))
            .put("locale", Locale.getDefault().toLanguageTag())
            .also { o -> info?.let { o.put("installedAt", it.firstInstallTime).put("updatedAt", it.lastUpdateTime) } }
            .put("installer", TelemetryRules.installerKey(installerPackage(c)))
            .put("env", env)
            .also { o -> if (method != null && (event == "signin" || event == "signup")) o.put("signinMethod", method) }
            .also { o -> TelemetryRules.putActivity(o, shareOn(c), shareSetAt(c)) }
    }

    private fun packageInfo(c: Context): PackageInfo? = runCatching {
        if (Build.VERSION.SDK_INT >= 33) c.packageManager.getPackageInfo(c.packageName, PackageManager.PackageInfoFlags.of(0))
        else @Suppress("DEPRECATION") c.packageManager.getPackageInfo(c.packageName, 0)
    }.getOrNull()

    private fun installerPackage(c: Context): String? = runCatching {
        if (Build.VERSION.SDK_INT >= 30) c.packageManager.getInstallSourceInfo(c.packageName).installingPackageName
        else @Suppress("DEPRECATION") c.packageManager.getInstallerPackageName(c.packageName)
    }.getOrNull()
}
