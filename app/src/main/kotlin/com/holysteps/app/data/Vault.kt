package com.holysteps.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONObject

/**
 * The cryptography and the server calls behind the encrypted backup and the shared baby log. Everything is encrypted
 * on the phone before it leaves (AES-256-GCM); the keys come from codes only people hold (a recovery code, a family
 * invite code), so our server only ever stores unreadable bytes and can't open them.
 */
object Vault {
    // ── Codes ───────────────────────────────────────────────────────────────

    private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"   // Crockford base32: no I, L, O or U
    private val random = SecureRandom()

    fun randomBytes(n: Int): ByteArray = ByteArray(n).also { random.nextBytes(it) }

    fun base32(bytes: ByteArray): String {
        val out = StringBuilder()
        var buffer = 0; var bits = 0
        for (b in bytes) {
            buffer = (buffer shl 8) or (b.toInt() and 0xFF); bits += 8
            while (bits >= 5) { out.append(ALPHABET[(buffer shr (bits - 5)) and 31]); bits -= 5 }
        }
        if (bits > 0) out.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return out.toString()
    }

    /** Reads base32 the way people type it: any case, with spaces or dashes, O for 0 and I or L for 1. */
    fun unbase32(text: String, bytes: Int): ByteArray? {
        val clean = text.uppercase().filter { !it.isWhitespace() && it != '-' }
            .map { when (it) { 'O' -> '0'; 'I', 'L' -> '1'; else -> it } }.joinToString("")
        if (clean.length != (bytes * 8 + 4) / 5) return null
        val out = ByteArray(bytes)
        var buffer = 0; var bits = 0; var i = 0
        for (c in clean) {
            val v = ALPHABET.indexOf(c); if (v < 0) return null
            buffer = (buffer shl 5) or v; bits += 5
            if (bits >= 8) { if (i < bytes) out[i++] = (buffer shr (bits - 8)).toByte(); bits -= 8 }
        }
        return if (i == bytes) out else null
    }

    /** Groups of four, easy to read out and write down. */
    fun grouped(code: String): String = code.chunked(4).joinToString("-")

    fun hex(b: ByteArray): String = b.joinToString("") { "%02x".format(it) }
    fun sha256(b: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(b)
    fun hmac(key: ByteArray, label: String): ByteArray =
        Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(label.toByteArray(Charsets.UTF_8))

    // ── Recovery code (backup) ──────────────────────────────────────────────

    const val RECOVERY_BYTES = 15          // 120 bits, 24 characters

    fun newRecoveryCode(): String = base32(randomBytes(RECOVERY_BYTES))

    fun normalizeRecoveryCode(input: String): String? = unbase32(input, RECOVERY_BYTES)?.let { base32(it) }

    /** What the recovery code turns into: where the backup lives, the secret that opens it on the server, and the key. */
    class BackupKeys(val lookup: String, val secret: String, val key: ByteArray)

    fun backupKeys(code: String): BackupKeys {
        val spec = PBEKeySpec(code.toCharArray(), "HolySteps backup v1".toByteArray(), 120_000, 512)
        val out = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return BackupKeys(hex(out.copyOfRange(32, 48)), hex(sha256(out.copyOfRange(48, 64))), out.copyOfRange(0, 32))
    }

    // ── Family invite (shared baby log) ─────────────────────────────────────

    const val FAMILY_ID_BYTES = 10
    const val FAMILY_KEY_BYTES = 16

    class FamilyKeys(val fid: String, val secret: String, val key: ByteArray, val invite: String)

    fun newFamily(): FamilyKeys = familyFrom(randomBytes(FAMILY_ID_BYTES + FAMILY_KEY_BYTES))

    fun familyFromInvite(invite: String): FamilyKeys? = unbase32(invite, FAMILY_ID_BYTES + FAMILY_KEY_BYTES)?.let { familyFrom(it) }

    private fun familyFrom(raw: ByteArray): FamilyKeys {
        val id = raw.copyOfRange(0, FAMILY_ID_BYTES)
        val k = raw.copyOfRange(FAMILY_ID_BYTES, raw.size)
        return FamilyKeys(hex(id), hex(hmac(k, "holysteps family auth v1")), hmac(k, "holysteps family enc v1"), base32(raw))
    }

    // ── Encryption ──────────────────────────────────────────────────────────

    private val MAGIC = byteArrayOf('H'.code.toByte(), 'S'.code.toByte(), 'V'.code.toByte(), 1)

    fun seal(key: ByteArray, plain: ByteArray, context: String): ByteArray {
        val nonce = randomBytes(12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD(context.toByteArray(Charsets.UTF_8))
        return MAGIC + nonce + c.doFinal(plain)
    }

    /** Null when the bytes weren't sealed with this key for this [context] (wrong code, damaged, or swapped). */
    fun open(key: ByteArray, sealed: ByteArray, context: String): ByteArray? = runCatching {
        if (sealed.size < MAGIC.size + 12 + 16 || !sealed.copyOfRange(0, 4).contentEquals(MAGIC)) return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, sealed.copyOfRange(4, 16)))
        c.updateAAD(context.toByteArray(Charsets.UTF_8))
        c.doFinal(sealed.copyOfRange(16, sealed.size))
    }.getOrNull()

    fun gzip(b: ByteArray): ByteArray = java.io.ByteArrayOutputStream().also { o -> java.util.zip.GZIPOutputStream(o).use { it.write(b) } }.toByteArray()
    fun gunzip(b: ByteArray, max: Int = 64 * 1024 * 1024): ByteArray? = runCatching {
        java.util.zip.GZIPInputStream(b.inputStream()).use { input ->
            val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024); var total = 0
            while (true) { val n = input.read(buf); if (n < 0) break; total += n; if (total > max) return null; out.write(buf, 0, n) }
            out.toByteArray()
        }
    }.getOrNull()

    /** The browser account vault. It uses the same recovery-code key as a phone backup, but its own AAD and the
     * smaller web model rather than the full phone snapshot. */
    fun openWebVault(code: String): JSONObject? {
        val k = backupKeys(code)
        val r = request("GET", "/web-vault", emptyMap(), maxBytes = 16 * 1024 * 1024)
        if (r.code == 404 || !r.ok) return null
        val plain = open(k.key, r.body, "holysteps-web-v1") ?: return null
        val web = runCatching { JSONObject(String(plain, Charsets.UTF_8)) }.getOrNull() ?: return null
        if (web.optString("platform") != "web") return null
        if (web.optJSONObject("model") != null) return web
        if (web.optJSONArray("walks") == null || web.optJSONObject("steps") == null) return null
        return JSONObject().put("platform", "web").put("model", web)
    }

    // Only send these fields, never a phone snapshot, when private backup is off.
    internal fun basics(name: String, goal: Int?, day: Int?, translation: String?, mode: String?): JSONObject {
        val m = JSONObject("""{"platform":"web","steps":{},"walks":[],"prayers":[],"journal":[],"plans":[],"prayerDays":[],"prayerWalks":0,"prayerStreak":0,"readDays":[],"readStreak":0,"walkStreak":0,"bible":{"lastBook":"","lastCh":0,"highlights":[],"memorized":0},"fasting":{"done":0,"goalHours":0,"since":0},"distanceUnit":"mi","cycleSealed":false,"otherKeys":0}""")
        m.put("name", name.take(80)).put("stepGoal", goal ?: 8000).put("createdAt", System.currentTimeMillis())
        m.getJSONObject("bible").put("day", day ?: 0).put("translation", translation.orEmpty().take(40))
        if (mode == "WELLNESS") m.put("ext", JSONObject("""{"profile":{"mode":"wellness"}}"""))
        return m
    }

    fun syncBasics(k: BackupKeys, owner: String, name: String, goal: Int?, day: Int?, translation: String?, mode: String?): Boolean {
        val old = request("GET", "/web-vault", emptyMap(), owner = owner)
        val m = basics(name, goal, day, translation, mode)
        val tag = if (old.code == 404) "\"0\"" else {
            if (!old.ok) return false
            val raw = open(k.key, old.body, "holysteps-web-v1") ?: return false
            val prior = JSONObject(String(raw, Charsets.UTF_8))
            // Browser edits own the model once the browser has saved it. Never overwrite that copy.
            if (prior.optString("source") != "android-basics-v1") return true
            val previous = prior.getJSONObject("model")
            if (name.isBlank()) m.put("name", previous.optString("name"))
            if (goal == null) m.put("stepGoal", previous.optInt("stepGoal", 8000))
            val bible = previous.getJSONObject("bible")
            if (day == null) m.getJSONObject("bible").put("day", bible.optInt("day"))
            if (translation == null) m.getJSONObject("bible").put("translation", bible.optString("translation"))
            if (mode == null && previous.optJSONObject("ext")?.optJSONObject("profile")?.optString("mode") == "wellness")
                m.put("ext", JSONObject("""{"profile":{"mode":"wellness"}}"""))
            old.etag ?: return false
        }
        val wrapped = JSONObject().put("platform","web").put("model",m).put("source","android-basics-v1")
        val body = seal(k.key, wrapped.toString().toByteArray(Charsets.UTF_8), "holysteps-web-v1")
        return request("PUT", "/web-vault", mapOf("Content-Type" to "application/octet-stream", "If-Match" to tag), body, owner = owner).ok
    }

    /** Stores the already-encrypted `.hsb` file under the signed-in account. The server never sees the recovery key. */
    fun uploadAccountPhoneVault(file: ByteArray, owner: String, firstOnly: Boolean = false): Boolean {
        val headers = mutableMapOf("Content-Type" to "application/octet-stream")
        if (firstOnly) headers["If-None-Match"] = "*"
        val r = request("PUT", "/account/phone-vault", headers, file, maxBytes = 64 * 1024 * 1024, owner = owner)
        return r.ok
    }

    // ── Keeping a code on this phone ────────────────────────────────────────
    // The recovery code and family keys are kept on the phone encrypted with a key in Android's Keystore, which
    // never leaves the phone's secure hardware.

    private const val KEY_ALIAS = "holysteps_vault_v1"

    private fun deviceKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        // An existing key is used or the call fails; a new one is never made over it, because that would lock away the
        // recovery code kept with the old one for good.
        if (ks.containsAlias(KEY_ALIAS)) return ks.getKey(KEY_ALIAS, null) as? SecretKey ?: throw IllegalStateException("The saved key couldn't be loaded.")
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build())
        return gen.generateKey()
    }

    fun wrap(plain: String): String? = runCatching {
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.ENCRYPT_MODE, deviceKey())
        android.util.Base64.encodeToString(c.iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)), android.util.Base64.NO_WRAP)
    }.getOrNull()

    fun unwrap(wrapped: String?): String? = runCatching {
        val b = android.util.Base64.decode(wrapped ?: return null, android.util.Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding"); c.init(Cipher.DECRYPT_MODE, deviceKey(), GCMParameterSpec(128, b.copyOfRange(0, 12)))
        String(c.doFinal(b.copyOfRange(12, b.size)), Charsets.UTF_8)
    }.getOrNull()

    // ── Server ──────────────────────────────────────────────────────────────

    const val API = "https://holysteps.org/holysteps/api"

    class HttpResult(val code: Int, val body: ByteArray, val etag: String? = null) {
        val ok get() = code in 200..299
        fun text() = String(body, Charsets.UTF_8)
        fun error(): String = runCatching { org.json.JSONObject(text()).optString("error") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: if (code == 0) "Couldn't reach HolySteps. Check your connection and try again." else "Something went wrong ($code). Try again."
    }

    /**
     * Must run off the main thread. Never throws: a failed connection comes back as code 0. [tokenOptional]: sent without
     * a sign-in when none can be had (app monitoring's hello), instead of not at all.
     */
    fun request(method: String, path: String, headers: Map<String, String>, body: ByteArray? = null, maxBytes: Int = 16 * 1024 * 1024,
                tokenOptional: Boolean = false, owner: String? = null): HttpResult {
        val token = idToken(owner)
        if (token == null && !tokenOptional) return HttpResult(401, """{"error":"Not signed in yet. Check your connection and try again."}""".toByteArray())
        return runCatching {
            val conn = (URL("$API$path").openConnection() as HttpURLConnection).apply {
                requestMethod = method; connectTimeout = 15_000; readTimeout = 60_000; instanceFollowRedirects = false
                if (token != null) setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("User-Agent", "HolySteps-Android")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
                if (body != null) { doOutput = true; if ("Content-Type" !in headers) setRequestProperty("Content-Type", "application/octet-stream"); setFixedLengthStreamingMode(body.size) }
            }
            try {
                if (body != null) conn.outputStream.use { it.write(body) }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bytes = stream?.use { input ->
                    val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(64 * 1024); var total = 0
                    while (true) { val n = input.read(buf); if (n < 0) break; total += n; if (total > maxBytes) error("too large"); out.write(buf, 0, n) }
                    out.toByteArray()
                } ?: ByteArray(0)
                HttpResult(code, bytes, conn.getHeaderField("ETag"))
            } finally { conn.disconnect() }
        }.getOrElse { HttpResult(0, ByteArray(0)) }
    }

    private fun idToken(owner: String?): String? = try {
        val auth = com.holysteps.app.data.FirebaseGate.auth(com.holysteps.app.HolyStepsApp.instance) ?: throw IllegalStateException("no account")
        // A brand-new install (restoring on a new phone) may not have its own sign-in yet: the app starts one at launch,
        // so wait briefly for it, then start one here. Before, the restore failed with "Not signed in yet".
        var user = auth.currentUser
        if (owner != null && user?.email != AccountRules.email(owner)) error("Account changed")
        var waited = 0
        while (user == null && waited < 4_000) { Thread.sleep(250); waited += 250; user = auth.currentUser }
        // Not when this phone belongs to an account whose session ended: that person is asked to sign in again instead.
        // No accounts (local-only): never start a sign-in here.
        user?.getIdToken(false)?.let {
            com.google.android.gms.tasks.Tasks.await(it, 15, java.util.concurrent.TimeUnit.SECONDS)?.token
        }
    } catch (_: Exception) { null }
}
