package com.holysteps.app.data

import android.os.Build
import com.holysteps.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

/**
 * "Share with support" (1.4.392, CONTRACT.md "Share with support" v1, same as iPhone): a report the person chooses to
 * send, end-to-end encrypted to HolySteps support's public key, so only the support inbox (which decrypts in the
 * browser with a private key that is never on the server) can read it. Sent with no sign-in and no account; or shown
 * as a QR code for the admin console to scan, and then nothing is sent at all.
 *
 * It holds the app version, phone model, system, language, recent problem codes, and only what the person ticks:
 * feature settings, and health details (off unless ticked). The server keeps the sealed blob for 30 days at most.
 */
object SupportReport {
    private const val KEY_URL = "https://holysteps.org/holysteps/api/support/key"
    private const val REPORT_URL = "https://holysteps.org/holysteps/api/support/report"
    const val AAD = "holysteps-support-v1"
    const val QR_PREFIX = "HSSUP1"

    data class SupportKey(val kid: String, val pub: String)
    data class Sealed(val kid: String, val epk: String, val box: String) {
        fun qrText(): String = "$QR_PREFIX.$kid.$epk.$box"
    }

    /** Pure: the report's plain JSON (before sealing). [features] and [health] only when the person ticked them. */
    fun plain(problems: List<String>, features: Map<String, Any>?, health: Map<String, Any>?, note: String, now: Long = System.currentTimeMillis()): JSONObject {
        val o = JSONObject()
            .put("app", "android ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            .put("model", "${Build.MANUFACTURER} ${Build.MODEL}".trim().take(60))
            .put("os", "Android ${Build.VERSION.RELEASE}")
            .put("language", java.util.Locale.getDefault().toLanguageTag())
            .put("at", now)
            .put("problems", JSONArray(problems.take(40)))
        if (features != null) o.put("features", JSONObject(features))
        if (health != null) o.put("health", JSONObject(health))
        if (note.isNotBlank()) o.put("note", note.trim().take(2000))
        return o
    }

    /** Pure: seals [plain] to the support key (ECDH P-256 → HMAC-SHA-256 → AES-256-GCM, AAD [AAD]). */
    fun seal(key: SupportKey, plain: JSONObject): Sealed? {
        val pub = SealedCrypto.decodePub(key.pub) ?: return null
        val eph = SealedCrypto.newKeyPair()
        val shared = runCatching {
            val pk = java.security.KeyFactory.getInstance("EC").generatePrivate(java.security.spec.PKCS8EncodedKeySpec(eph.priv))
            javax.crypto.KeyAgreement.getInstance("ECDH").apply { init(pk); doPhase(pub, true) }.generateSecret()
        }.getOrNull() ?: return null
        val k = Vault.hmac(Vault.sha256("holysteps-support-v1|".toByteArray(Charsets.UTF_8) + shared), "support|${key.kid}|${eph.pub}")
        val box = Base64.getEncoder().encodeToString(Vault.seal(k, plain.toString().toByteArray(Charsets.UTF_8), AAD))
        return Sealed(key.kid, eph.pub, box)
    }

    suspend fun fetchKey(): SupportKey? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(KEY_URL).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 10_000; c.instanceFollowRedirects = false
                if (c.responseCode != 200) return@runCatching null
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText().take(4096) })
                val kid = j.optString("kid").takeIf { it.isNotBlank() && it.length <= 40 } ?: return@runCatching null
                val pub = j.optString("pub").takeIf { it.length == 88 } ?: return@runCatching null
                SupportKey(kid, pub)
            } finally { c.disconnect() }
        }.getOrNull()
    }

    /** Sends it with no sign-in. Returns the short reference to read out, or null (offline: offer the QR instead). */
    suspend fun send(s: Sealed): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(REPORT_URL).openConnection() as HttpURLConnection
            try {
                c.requestMethod = "POST"; c.connectTimeout = 10_000; c.readTimeout = 15_000; c.doOutput = true; c.instanceFollowRedirects = false
                c.setRequestProperty("Content-Type", "application/json")
                c.outputStream.use { it.write(JSONObject().put("v", 1).put("kid", s.kid).put("epk", s.epk).put("box", s.box).toString().toByteArray()) }
                if (c.responseCode !in 200..299) return@runCatching null
                JSONObject(c.inputStream.bufferedReader().use { it.readText().take(2048) }).optString("ref").takeIf { it.isNotBlank() }?.take(40)
            } finally { c.disconnect() }
        }.getOrNull()
    }

    const val TITLE = "Share with support"
    const val INTRO = "Send our support team a short report to help fix a problem. It's encrypted so only HolySteps support can open it, and it isn't tied to your account. It includes the app version, your phone model and recent error codes."
    const val INCLUDE_SETTINGS = "Include my app settings"
    const val INCLUDE_HEALTH = "Include health details (cycle, sleep, steps)"
    const val NOTE_LABEL = "What went wrong? (optional)"
    const val SEND = "Send report"
    const val SHOW_QR = "Show as QR code instead"
    const val SENT = "Sent. Your reference is {0}. Support keeps it for 30 days at most."
    const val NOT_SENT = "Couldn't send it right now. You can show it as a QR code instead."
    const val QR_NOTE = "Show this to HolySteps support. Nothing is sent from your phone."
}
