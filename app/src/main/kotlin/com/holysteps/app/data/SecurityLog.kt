package com.holysteps.app.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.google.firebase.auth.FirebaseAuth
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * The security and fraud log: tells HolySteps' server each time the app is opened or closed, with the phone's one-way id
 * (the same hash the trust system uses), its model, system and app version, and whether this copy of the app passed its
 * integrity check. The server adds the network address. It catches shared, sold or stolen accounts, phones farming free
 * trials, and modified apps (sessionLog.ts). Every account, as the privacy policy says; never which features are used.
 */
object SecurityLog {
    private const val URL_SESSION = "https://$UPDATE_HOST/holysteps/api/session"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile private var lastOpenAt = 0L

    /** The app came to the front. Coming back within 15 seconds is the same visit. */
    fun opened(ctx: Context) {
        val now = System.currentTimeMillis()
        if (now - lastOpenAt < 15_000) return
        lastOpenAt = now
        send(ctx.applicationContext, "open")
    }

    /** The app went to the background. */
    fun closed(ctx: Context) = send(ctx.applicationContext, "close")

    private fun send(app: Context, event: String) {
        scope.launch {
            runCatching {
                val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token ?: return@runCatching
                val body = JSONObject()
                    .put("event", event)
                    .put("device", phoneId(app))
                    .put("model", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60))
                    .put("os", "Android ${Build.VERSION.RELEASE}")
                    .put("version", BuildConfig.VERSION_NAME)
                    .put("platform", "android")
                    .put("store", BuildConfig.STORE)
                    .put("tampered", AppIntegrity.tampered)
                val c = URL(URL_SESSION).openConnection() as HttpURLConnection
                try {
                    c.requestMethod = "POST"; c.connectTimeout = 8000; c.readTimeout = 8000; c.doOutput = true
                    c.setRequestProperty("Content-Type", "application/json")
                    c.setRequestProperty("Authorization", "Bearer $token")
                    c.outputStream.use { it.write(body.toString().toByteArray()) }
                    c.responseCode
                } finally { c.disconnect() }
            }
        }
    }

    /** SHA-256 of Android's per-app device id, as TrustReporter makes it: can't be turned back into the id. */
    @SuppressLint("HardwareIds")
    private fun phoneId(app: Context): String = runCatching {
        val id = Settings.Secure.getString(app.contentResolver, Settings.Secure.ANDROID_ID) ?: return@runCatching ""
        if (id.isBlank()) "" else MessageDigest.getInstance("SHA-256").digest("holysteps-device|$id".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }.getOrDefault("")
}
