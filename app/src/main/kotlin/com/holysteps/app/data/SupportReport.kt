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
 * "Share with support" (1.4.392): a report the person chooses to send, end-to-end encrypted to HolySteps support's
 * public key, so only the support inbox (which decrypts in the browser with a private key that is never on the server)
 * can read it. Sent with no sign-in and no account; or shown as a QR code for the admin console, and then nothing is
 * sent at all.
 *
 * Format: the server's (server-fix src/supportReports.ts, CONTRACT.md "Support reports", same as iPhone):
 *   GET  /holysteps/api/support-report/key → {v:1, alg, kid, pub}; pub = 32-byte X25519 key, base64url;
 *        kid = first 16 hex of SHA-256(pub raw).
 *   envelope {v:1, kid, epk, iv, ct}: epk = one-time X25519 public key (base64url); key = HKDF-SHA256(ikm = X25519
 *        shared, salt = epk ‖ pub, info = "holysteps-support-report-v1", 32); ct = AES-256-GCM(ciphertext ‖ tag),
 *        AAD = "holysteps-support-report-v1|" + kid; iv 12 random bytes. All base64url without padding.
 *   POST /holysteps/api/support-report (the envelope, no Authorization) → {id, ref}. QR: the envelope JSON itself.
 *
 * It holds the app version, phone model, system, language, recent problem codes, and only what the person ticks:
 * feature settings, and health details (off unless ticked). The server keeps the sealed blob for 30 days at most.
 */
object SupportReport {
    private const val KEY_URL = "https://holysteps.org/holysteps/api/support-report/key"
    private const val REPORT_URL = "https://holysteps.org/holysteps/api/support-report"
    const val INFO = "holysteps-support-report-v1"

    private val B64U = Base64.getUrlEncoder().withoutPadding()
    private fun unb64u(s: String): ByteArray? = runCatching { Base64.getUrlDecoder().decode(s) }.getOrNull()

    data class SupportKey(val kid: String, val pub: String)
    data class Sealed(val kid: String, val epk: String, val iv: String, val ct: String) {
        fun envelope(): JSONObject = JSONObject().put("v", 1).put("kid", kid).put("epk", epk).put("iv", iv).put("ct", ct)
        /** The QR alternative: the same envelope JSON the admin console pastes or scans. */
        fun qrText(): String = envelope().toString()
    }

    /** kid of a support public key: the first 16 hex characters of SHA-256 of its 32 raw bytes. */
    fun kidOf(pubRaw: ByteArray): String = Vault.sha256(pubRaw).joinToString("") { "%02x".format(it) }.take(16)

    /** Pure: the report's plain JSON (before sealing). [features] and [health] only when the person ticked them. */
    fun plain(problems: List<String>, features: Map<String, Any>?, health: Map<String, Any>?, note: String, now: Long = System.currentTimeMillis()): JSONObject {
        val o = JSONObject()
            .put("v", 1)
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

    /** Pure: seals [plain] to the support key (X25519 → HKDF-SHA-256 → AES-256-GCM). */
    fun seal(key: SupportKey, plain: JSONObject): Sealed? =
        sealBytes(key, plain.toString().toByteArray(Charsets.UTF_8), X25519.newPrivate(), ByteArray(12).also { java.security.SecureRandom().nextBytes(it) })

    /** The seal with a given one-time key and iv (tests check it against the server's shared vector). */
    fun sealBytes(key: SupportKey, plain: ByteArray, ephPriv: ByteArray, iv: ByteArray): Sealed? {
        val pubRaw = unb64u(key.pub)?.takeIf { it.size == 32 } ?: return null
        if (kidOf(pubRaw) != key.kid || iv.size != 12) return null
        val epkRaw = X25519.publicKey(ephPriv)
        val shared = X25519.shared(ephPriv, pubRaw) ?: return null
        val k = hkdf(shared, epkRaw + pubRaw, INFO.toByteArray(Charsets.US_ASCII))
        val ct = runCatching {
            javax.crypto.Cipher.getInstance("AES/GCM/NoPadding").run {
                init(javax.crypto.Cipher.ENCRYPT_MODE, javax.crypto.spec.SecretKeySpec(k, "AES"), javax.crypto.spec.GCMParameterSpec(128, iv))
                updateAAD("$INFO|${key.kid}".toByteArray(Charsets.US_ASCII))
                doFinal(plain)
            }
        }.getOrNull() ?: return null
        return Sealed(key.kid, B64U.encodeToString(epkRaw), B64U.encodeToString(iv), B64U.encodeToString(ct))
    }

    /** HKDF-SHA256 (RFC 5869) with a 32-byte output: one expand block. */
    internal fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray): ByteArray {
        fun mac(k: ByteArray, m: ByteArray) = javax.crypto.Mac.getInstance("HmacSHA256").run { init(javax.crypto.spec.SecretKeySpec(k, "HmacSHA256")); doFinal(m) }
        val prk = mac(salt, ikm)
        return mac(prk, info + byteArrayOf(1))
    }

    /** The production support key (public; the server serves it and iOS pins the same one). CONTRACT.md "Support key pin". */
    const val PRODUCTION_KID = "81850204404eec87"
    const val PRODUCTION_PUB = "XzVAv64ouDn6a-Yjskgq6h0-vzfCBCCFBEs39ZnGtWE"
    const val PRODUCTION_FINGERPRINT = "81850204404eec8767e1655118cd3d776b05224f5426ad92a8d572582b57d4dd"

    /** The support key this build trusts (its kid): the production key, unless local.properties overrides it. */
    val PINNED_KID: String get() = BuildConfig.SUPPORT_KEY_KID

    /** Pure rule (tested): the production key must match its full fingerprint, not only the 16-hex kid. */
    fun fingerprintOk(kid: String, raw: ByteArray): Boolean =
        kid != PRODUCTION_KID || java.security.MessageDigest.getInstance("SHA-256").digest(raw).joinToString("") { "%02x".format(it) } == PRODUCTION_FINGERPRINT

    /** Pure rule (tested): a key is used only when its kid is the one pinned in the app (fail closed when none is). */
    fun pinned(kid: String, pinnedKid: String = PINNED_KID): Boolean =
        Regex("^[0-9a-f]{16}$").matches(pinnedKid) && kid == pinnedKid

    /** Set when the server offered a key other than the pinned one, or answered 409 key_changed: the app must update. */
    @Volatile var needsUpdate: Boolean = false
        private set

    suspend fun fetchKey(): SupportKey? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL(KEY_URL).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = 10_000; c.readTimeout = 10_000; c.instanceFollowRedirects = false
                if (c.responseCode != 200) return@runCatching null
                val j = JSONObject(c.inputStream.bufferedReader().use { it.readText().take(4096) })
                val pub = j.optString("pub")
                val raw = unb64u(pub)?.takeIf { it.size == 32 } ?: return@runCatching null
                // The kid must be the key's own: a key that doesn't match its id isn't used.
                val kid = j.optString("kid").takeIf { it == kidOf(raw) } ?: return@runCatching null
                // Pinned (review fix S1): a key the app wasn't built with is never used, even if the server serves it.
                if (!pinned(kid) || !fingerprintOk(kid, raw)) { needsUpdate = true; return@runCatching null }
                needsUpdate = false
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
                c.outputStream.use { it.write(s.envelope().toString().toByteArray()) }
                if (c.responseCode == 409) { needsUpdate = true; return@runCatching null }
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
    const val SENT = "Sent. Your reference is {0}. This report has no name or contact on it, so we can't reply to it. To get an answer, email support@holysteps.org and include {0}."
    const val NOT_SENT = "Couldn't send it right now. You can show it as a QR code instead."
    const val UPDATE_APP = "This version of HolySteps can't send reports. Update the app to send one."
    const val QR_NOTE = "Show this to HolySteps support. Nothing is sent from your phone."
}
