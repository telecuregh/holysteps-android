package com.holysteps.app.data

import android.content.Context
import android.util.Base64
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * The key that decrypts the app's premium content. HolySteps' server (content.ts) hands it over only to an account it
 * judges premium and untampered — so a patched copy that flipped its own isPremium flag never gets it, and the
 * encrypted content stays unreadable on it. Once an entitled phone has the key it is kept, wrapped by the
 * Keystore-backed [Vault], so premium content reads offline afterwards. If the server later finds the copy tampered
 * (or the plan lapsed) it answers 402/403 and the key is dropped, locking premium again at the next daily check.
 */
object ContentKeys {
    private const val URL_KEY = "https://holysteps.org/holysteps/api/content/key"
    private const val HOST = "holysteps.org"
    private const val PREFS = "content_keys"
    private const val K_WRAPPED = "wrapped"
    private const val K_AT = "at"
    private const val REFRESH_MS = 24L * 60 * 60 * 1000   // re-check entitlement daily while online

    @Volatile private var mem: ByteArray? = null
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** The stored key, no network, or null if none is kept yet. */
    fun cached(ctx: Context): ByteArray? {
        mem?.let { return it }
        val wrapped = prefs(ctx).getString(K_WRAPPED, null) ?: return null
        val b64 = Vault.unwrap(wrapped) ?: return null
        return runCatching { Base64.decode(b64, Base64.NO_WRAP) }.getOrNull()?.also { mem = it }
    }

    /** The content key: the cached one, refreshed from the server when old or missing. Null when the account isn't
     *  entitled (or the server has no key configured). Never throws; offline keeps the last key. */
    suspend fun key(ctx: Context): ByteArray? {
        val app = ctx.applicationContext
        val have = cached(app)
        if (have != null && System.currentTimeMillis() - prefs(app).getLong(K_AT, 0L) in 0 until REFRESH_MS) return have
        return lock.withLock {
            val again = cached(app)
            if (again != null && System.currentTimeMillis() - prefs(app).getLong(K_AT, 0L) in 0 until REFRESH_MS) return again
            fetch(app) ?: again
        }
    }

    private suspend fun fetch(app: Context): ByteArray? = withContext(Dispatchers.IO) {
        val token = runCatching { Firebase.auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull() ?: return@withContext null
        val (code, text) = runCatching { get(token) }.getOrNull() ?: return@withContext null
        when (code) {
            200 -> {
                val b64 = runCatching { JSONObject(text).optString("key") }.getOrNull().orEmpty()
                val raw = runCatching { Base64.decode(b64, Base64.NO_WRAP) }.getOrNull()
                if (raw == null || raw.size != 32) return@withContext null
                val wrapped = Vault.wrap(b64) ?: return@withContext null
                prefs(app).edit().putString(K_WRAPPED, wrapped).putLong(K_AT, System.currentTimeMillis()).apply()
                mem = raw
                raw
            }
            402, 403 -> { clear(app); null }   // no plan, or a tampered copy: lock premium now
            else -> null                        // 401 / 404 / 5xx: keep what we have
        }
    }

    /** Forget the stored key (sign-out, or the server says this account is no longer entitled). */
    fun clear(ctx: Context) { mem = null; prefs(ctx).edit().remove(K_WRAPPED).remove(K_AT).apply() }

    private fun get(idToken: String): Pair<Int, String> {
        val u = URL(URL_KEY)
        require(u.protocol == "https" && u.host == HOST) { "blocked host" }
        val c = u.openConnection() as HttpURLConnection
        try {
            c.requestMethod = "GET"; c.instanceFollowRedirects = false
            c.connectTimeout = 15_000; c.readTimeout = 20_000
            c.setRequestProperty("Authorization", "Bearer $idToken")
            val code = c.responseCode
            val text = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader(Charsets.UTF_8)?.use { it.readText().take(8 * 1024) } ?: ""
            return code to text
        } finally { c.disconnect() }
    }
}
