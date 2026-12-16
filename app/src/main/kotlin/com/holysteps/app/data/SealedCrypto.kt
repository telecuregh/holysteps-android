package com.holysteps.app.data

import android.content.Context
import org.json.JSONObject
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import javax.crypto.KeyAgreement

/**
 * End-to-end encryption for sealed groups (subpoena-free, CONTRACT.md sections 1 and 2.3). Pure, so it is unit-tested;
 * the keys themselves are kept by [SealedKeys] on the phone.
 *
 *  - A group has a secret per key epoch ("kid"). K(kid) = PairCrypto.key(secret, "sg/" + gid + "@" + kid). Everything
 *    stored in Firestore is PairCrypto.seal(K, json, context = the document's path), so a box can't be moved.
 *  - tagSeed (inside the sealed meta) makes the opaque ids: channel tags and state ids. It never changes, so queries
 *    keep working after a key rotation, and the server can't tell a post from a check-in.
 *  - Key rotation: the new secret is wrapped to each member's P-256 public key with an ephemeral ECDH key.
 *  - Author tokens: 32 random bytes (base64url, 43 chars) kept on the phone; the doc stores only their SHA-256.
 */
object SealedCrypto {
    const val V = 2

    fun groupKey(secret: String, gid: String, kid: Int): ByteArray = PairCrypto.key(secret, "sg/$gid@$kid")
    fun safetyKey(secret: String, cid: String, kid: Int): ByteArray = PairCrypto.key(secret, "safety/$cid@$kid")

    /** The opaque 12-hex id for [labels] in group [gid]. */
    fun tag(tagSeed: String, gid: String, vararg labels: String): String =
        PairCrypto.tag(PairCrypto.key(tagSeed, gid), labels.joinToString("|"))

    fun seal(key: ByteArray, obj: JSONObject, path: String): String = PairCrypto.seal(key, obj, path)
    fun open(key: ByteArray, box: String?, path: String): JSONObject? = PairCrypto.open(key, box, path)

    // ── Author tokens (CONTRACT.md 2.4) ─────────────────────────────────────

    fun newToken(): String = Base64.getUrlEncoder().withoutPadding().encodeToString(Vault.randomBytes(32))
    fun authorHash(token: String): String = Vault.hex(Vault.sha256(token.toByteArray(Charsets.UTF_8)))

    // ── P-256 for key rotation ───────────────────────────────────────────────

    class KeyPair(val pub: String, val priv: ByteArray)

    fun newKeyPair(): KeyPair {
        val g = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
        val kp = g.generateKeyPair()
        return KeyPair(encodePub(kp.public as ECPublicKey), kp.private.encoded)
    }

    /** base64 of the uncompressed point (65 bytes → 88 characters). */
    fun encodePub(k: ECPublicKey): String {
        fun fixed(b: BigInteger): ByteArray {
            val raw = b.toByteArray()
            return when {
                raw.size == 32 -> raw
                raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
                else -> ByteArray(32 - raw.size) + raw
            }
        }
        return Base64.getEncoder().encodeToString(byteArrayOf(4) + fixed(k.w.affineX) + fixed(k.w.affineY))
    }

    private val p256Params by lazy {
        val g = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }
        (g.generateKeyPair().public as ECPublicKey).params
    }

    fun decodePub(pub: String): ECPublicKey? = runCatching {
        val b = Base64.getDecoder().decode(pub)
        if (b.size != 65 || b[0] != 4.toByte()) return null
        val x = BigInteger(1, b.copyOfRange(1, 33)); val y = BigInteger(1, b.copyOfRange(33, 65))
        KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), p256Params)) as ECPublicKey
    }.getOrNull()

    private fun shared(priv: ByteArray, pub: ECPublicKey): ByteArray {
        val pk = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(priv)) as ECPrivateKey
        return KeyAgreement.getInstance("ECDH").apply { init(pk); doPhase(pub, true) }.generateSecret()
    }

    private fun wrapKey(sharedSecret: ByteArray, gid: String, kid: Int, uid: String): ByteArray =
        Vault.hmac(Vault.sha256("holysteps-wrap-v1|".toByteArray(Charsets.UTF_8) + sharedSecret), "wrap|$gid|$kid|$uid")

    /** The keyring entry for [uid]: (epk, box). [path] is the keyring document's path. */
    fun wrap(secret: String, toPub: String, gid: String, kid: Int, uid: String, path: String): Pair<String, String>? {
        val peer = decodePub(toPub) ?: return null
        val eph = newKeyPair()
        val k = wrapKey(shared(eph.priv, peer), gid, kid, uid)
        return eph.pub to PairCrypto.seal(k, JSONObject().put("s", secret), path)
    }

    /** The new secret from a keyring entry, or null when it wasn't for this key pair. */
    fun unwrap(myPriv: ByteArray, epk: String, box: String, gid: String, kid: Int, myUid: String, path: String): String? = runCatching {
        val e = decodePub(epk) ?: return null
        val k = wrapKey(shared(myPriv, e), gid, kid, myUid)
        PairCrypto.open(k, box, path)?.optString("s")?.takeIf { it.isNotBlank() }
    }.getOrNull()
}

/**
 * The keys this phone holds for its sealed groups and safety circles, its own P-256 key pair, and its author tokens.
 * One preferences file, included in the encrypted backup (Backup.SHARED_FILES), so a restored phone can still read its
 * groups and delete its own posts. Never sent anywhere else.
 */
object SealedKeys {
    const val FILE = "hs_sealed_keys"
    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(FILE)

    // Group secrets: "g:<gid>" → {"seed": tagSeed, "s": {"0": secret, "1": secret}}
    fun put(ctx: Context, gid: String, kid: Int, secret: String, tagSeed: String? = null) {
        val p = prefs(ctx)
        val o = runCatching { JSONObject(p.getString("g:$gid", null) ?: "{}") }.getOrDefault(JSONObject())
        val s = o.optJSONObject("s") ?: JSONObject()
        s.put(kid.toString(), secret)
        o.put("s", s)
        if (tagSeed != null) o.put("seed", tagSeed)
        p.edit().putString("g:$gid", o.toString()).apply()
    }
    fun setSeed(ctx: Context, gid: String, tagSeed: String) {
        val p = prefs(ctx)
        val o = runCatching { JSONObject(p.getString("g:$gid", null) ?: "{}") }.getOrDefault(JSONObject())
        if (o.optString("seed") == tagSeed) return
        p.edit().putString("g:$gid", o.put("seed", tagSeed).toString()).apply()
    }
    fun secret(ctx: Context, gid: String, kid: Int): String? =
        runCatching { JSONObject(prefs(ctx).getString("g:$gid", null) ?: return null).optJSONObject("s")?.optString(kid.toString()) }.getOrNull()?.takeIf { it.isNotBlank() }
    fun seed(ctx: Context, gid: String): String? =
        runCatching { JSONObject(prefs(ctx).getString("g:$gid", null) ?: return null).optString("seed") }.getOrNull()?.takeIf { it.isNotBlank() }
    fun hasAny(ctx: Context, gid: String): Boolean = prefs(ctx).contains("g:$gid")
    fun forget(ctx: Context, gid: String) { prefs(ctx).edit().remove("g:$gid").apply() }

    fun key(ctx: Context, gid: String, kid: Int): ByteArray? = secret(ctx, gid, kid)?.let { SealedCrypto.groupKey(it, gid, kid) }

    // This phone's P-256 key pair (the private key sealed with the phone's Keystore key while stored).
    @Synchronized fun myKeyPair(ctx: Context): SealedCrypto.KeyPair {
        val p = prefs(ctx)
        val pub = p.getString("me:pub", null)
        val priv = LocalCrypto.openString(p.getString("me:priv", null))
        if (pub != null && priv != null) return SealedCrypto.KeyPair(pub, Base64.getDecoder().decode(priv))
        // The key is this phone's member id in every group (RelaySign): never replace a stored one that merely can't be
        // opened right now (a Keystore hiccup), or the phone would silently become someone else.
        if (pub != null) throw IllegalStateException("The identity key can't be opened right now.")
        val kp = SealedCrypto.newKeyPair()
        p.edit().putString("me:pub", kp.pub).putString("me:priv", LocalCrypto.sealString(Base64.getEncoder().encodeToString(kp.priv))).commit()
        return kp
    }

    /** This phone's public identity key (made on first use); needs no Keystore to read once made. */
    @Synchronized fun myPub(ctx: Context): String = prefs(ctx).getString("me:pub", null) ?: myKeyPair(ctx).pub

    // Author tokens: "t:<doc path>" → token.
    fun newAuthorToken(ctx: Context, path: String): String {
        val t = SealedCrypto.newToken()
        prefs(ctx).edit().putString("t:$path", t).commit()
        return t
    }
    fun token(ctx: Context, path: String): String? = prefs(ctx).getString("t:$path", null)
    fun forgetToken(ctx: Context, path: String) { prefs(ctx).edit().remove("t:$path").apply() }
    /** Paths of every doc this phone wrote with a token whose path starts with [prefix] ("testimonies/"). */
    fun tokenPaths(ctx: Context, prefix: String): Set<String> =
        prefs(ctx).all.keys.filter { it.startsWith("t:$prefix") }.map { it.removePrefix("t:") }.toSet()

    // The Prayer Wall: posts this phone prays for (phone only, never sent).
    fun praying(ctx: Context): Set<String> = prefs(ctx).getStringSet("praying", emptySet())?.toSet() ?: emptySet()
    fun setPraying(ctx: Context, ids: Set<String>) { prefs(ctx).edit().putStringSet("praying", ids.toSet()).apply() }

    // Small flags (migration done, etc.).
    fun flag(ctx: Context, k: String): Boolean = prefs(ctx).getBoolean("f:$k", false)
    fun setFlag(ctx: Context, k: String) { prefs(ctx).edit().putBoolean("f:$k", true).apply() }
    fun str(ctx: Context, k: String): String? = prefs(ctx).getString("x:$k", null)
    fun setStr(ctx: Context, k: String, v: String?) { prefs(ctx).edit().apply { if (v == null) remove("x:$k") else putString("x:$k", v) }.apply() }
}
