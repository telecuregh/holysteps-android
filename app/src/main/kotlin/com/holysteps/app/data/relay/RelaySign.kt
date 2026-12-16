package com.holysteps.app.data.relay

import com.holysteps.app.data.SealedCrypto
import com.holysteps.app.data.Vault
import org.json.JSONObject
import java.math.BigInteger
import java.security.KeyFactory
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

/**
 * Signed group messages (RELAY-API.md "Message types v1 / signing"; SECURITY-REVIEW finding 1). Pure, so the vectors
 * are checked on a computer.
 *
 *  - Member id = hex(SHA256(65-byte uncompressed P-256 point))[0:20]: `from` is the sender's key, so it can be checked.
 *  - Envelope: {"v":1,"m":"<message JSON text>","k":"<pub, std base64>","s":"<raw r‖s, base64url>"}.
 *  - Signature: ECDSA P-256 SHA-256 over UTF8("hs-relay-sig-v1|" + mb + "|" + m).
 */
object RelaySign {
    const val PREFIX = "hs-relay-sig-v1"

    sealed class Result {
        data class Ok(val msg: JSONObject, val pub: String) : Result()
        data class Bad(val reason: String) : Result()
    }

    /** The member id for a public key (standard base64 of the 65-byte point), or null when it isn't one. */
    fun idOf(pub: String): String? = runCatching {
        val raw = Base64.getDecoder().decode(pub)
        if (raw.size != 65 || raw[0] != 4.toByte()) return null
        Vault.hex(Vault.sha256(raw)).take(20)
    }.getOrNull()

    /** True when [pub] is a real P-256 point whose hash is [id]: a "verified card". */
    fun verifiedCard(id: String, pub: String?): Boolean =
        !pub.isNullOrBlank() && idOf(pub) == id && SealedCrypto.decodePub(pub) != null

    private fun input(mb: String, m: String) = "$PREFIX|$mb|$m".toByteArray(Charsets.UTF_8)

    fun sign(priv: ByteArray, pub: String, mb: String, msg: JSONObject): JSONObject {
        val m = msg.toString()
        val pk = KeyFactory.getInstance("EC").generatePrivate(PKCS8EncodedKeySpec(priv)) as ECPrivateKey
        val der = Signature.getInstance("SHA256withECDSA").run { initSign(pk); update(input(mb, m)); sign() }
        return JSONObject().put("v", 1).put("m", m).put("k", pub)
            .put("s", Base64.getUrlEncoder().withoutPadding().encodeToString(derToRaw(der)))
    }

    /** Checks an item's plaintext in the order the spec gives; returns the message only when every check passes. */
    fun open(mb: String, env: JSONObject): Result {
        if (env.optInt("v") != 1 || env.opt("m") !is String || env.opt("k") !is String || env.opt("s") !is String) return Result.Bad("unsigned")
        val m = env.getString("m"); val k = env.getString("k")
        val key = SealedCrypto.decodePub(k) ?: return Result.Bad("bad_signature")
        val sig = runCatching { Base64.getUrlDecoder().decode(env.getString("s")) }.getOrNull()
        if (sig == null || sig.size != 64) return Result.Bad("bad_signature")
        val ok = runCatching {
            Signature.getInstance("SHA256withECDSA").run { initVerify(key as ECPublicKey); update(input(mb, m)); verify(rawToDer(sig)) }
        }.getOrDefault(false)
        if (!ok) return Result.Bad("bad_signature")
        val msg = runCatching { JSONObject(m) }.getOrNull() ?: return Result.Bad("bad_signature")
        if (msg.optString("from") != idOf(k)) return Result.Bad("id_mismatch")
        if (msg.optString("t") == "card" && msg.optString("pub") != k) return Result.Bad("card_pub_mismatch")
        return Result.Ok(msg, k)
    }

    // ── DER ⇄ raw r‖s ───────────────────────────────────────────────────────

    private fun fixed32(b: BigInteger): ByteArray {
        val raw = b.toByteArray()
        return when {
            raw.size == 32 -> raw
            raw.size > 32 -> raw.copyOfRange(raw.size - 32, raw.size)
            else -> ByteArray(32 - raw.size) + raw
        }
    }

    fun derToRaw(der: ByteArray): ByteArray {
        var i = 2
        if (der[1].toInt() and 0x80 != 0) i = 2 + (der[1].toInt() and 0x7f)
        require(der[i] == 0x02.toByte()); val rl = der[i + 1].toInt(); val r = BigInteger(1, der.copyOfRange(i + 2, i + 2 + rl)); i += 2 + rl
        require(der[i] == 0x02.toByte()); val sl = der[i + 1].toInt(); val s = BigInteger(1, der.copyOfRange(i + 2, i + 2 + sl))
        return fixed32(r) + fixed32(s)
    }

    fun rawToDer(raw: ByteArray): ByteArray {
        fun int(b: ByteArray): ByteArray {
            var v = b.dropWhile { it == 0.toByte() }.toByteArray()
            if (v.isEmpty()) v = byteArrayOf(0)
            if (v[0].toInt() and 0x80 != 0) v = byteArrayOf(0) + v
            return byteArrayOf(0x02, v.size.toByte()) + v
        }
        val body = int(raw.copyOfRange(0, 32)) + int(raw.copyOfRange(32, 64))
        return byteArrayOf(0x30, body.size.toByte()) + body
    }
}
