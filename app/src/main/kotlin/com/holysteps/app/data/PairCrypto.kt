package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject

/**
 * End-to-end encryption for what two partners share (cycle coaching tips, Freedom accountability shares and messages).
 *
 * The invite the person sends is the group's code plus a secret: `PAIR-ABCDEFGHJK-XXXXXXXXXXXXXXXX`. Only the code part
 * is ever sent to Firestore (it finds the pairing). The secret stays on the two phones and makes the key, so what's
 * stored in Firestore is sealed with AES-256-GCM and readable by neither HolySteps nor Google. Who is paired with whom,
 * and when something was written, is still visible to the server; what was written is not.
 */
object PairCrypto {
    const val SECRET_CHARS = 16                                     // 80 bits
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"  // same alphabet as invite codes
    private val random = java.security.SecureRandom()

    fun newSecret(): String = (1..SECRET_CHARS).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    /** What the person shares: the Firestore code and the secret together. */
    fun invite(code: String, secret: String): String = "$code-$secret"

    /** The Firestore code and the secret from what the partner typed or scanned, or null if it isn't a full invite. */
    fun split(input: String, prefix: String): Pair<String, String>? {
        val clean = input.uppercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() || it == '-' }
        // 16 characters (older invites) or 26 (relay groups, 130 bits).
        val m = Regex("^($prefix-[A-Z2-9]{10})-?([A-Z2-9]{$SECRET_CHARS}|[A-Z2-9]{26})$").find(clean) ?: return null
        return m.groupValues[1] to m.groupValues[2]
    }

    /** One key per pairing: the secret, bound to the pairing's document. */
    fun key(secret: String, docId: String): ByteArray =
        Vault.hmac(Vault.sha256("holysteps-pair-v1|$secret".toByteArray(Charsets.UTF_8)), "pair|$docId")

    fun seal(key: ByteArray, obj: JSONObject, context: String): String =
        java.util.Base64.getEncoder().encodeToString(Vault.seal(key, obj.toString().toByteArray(Charsets.UTF_8), context))

    /** Null when it wasn't sealed with this key for this [context] (an old invite, a wrong key, or tampering). */
    fun open(key: ByteArray, box: String?, context: String): JSONObject? = runCatching {
        val bytes = java.util.Base64.getDecoder().decode(box ?: return null)
        Vault.open(key, bytes, context)?.let { JSONObject(String(it, Charsets.UTF_8)) }
    }.getOrNull()

    /** A short opaque label (for document ids), so the id doesn't reveal what kind of message it is. */
    fun tag(key: ByteArray, label: String): String = Vault.hex(Vault.hmac(key, "tag|$label")).take(12)
}

/**
 * The pairing secrets for cycle partner coaching, kept on the phone. The file is included in the encrypted backup, so a
 * restored phone can still read and write the shared tips.
 */
object PairKeys {
    const val FILE = "hs_pairkeys"
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    fun put(ctx: Context, docId: String, secret: String) { prefs(ctx).edit().putString(docId, secret).apply() }
    fun secret(ctx: Context, docId: String): String? = prefs(ctx).getString(docId, null)
    fun key(ctx: Context, docId: String): ByteArray? = secret(ctx, docId)?.let { PairCrypto.key(it, docId) }
    fun remove(ctx: Context, docId: String) { prefs(ctx).edit().remove(docId).apply() }
}
