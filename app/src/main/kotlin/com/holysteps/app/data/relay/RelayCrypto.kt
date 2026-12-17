package com.holysteps.app.data.relay

import com.holysteps.app.data.Vault
import org.json.JSONObject
import java.nio.ByteBuffer
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * The relay's keys and envelope (RELAY-API.md; server src/localOnly/relayCore.ts). Pure, so vectors are checked on a
 * computer. For a secret G at epoch e: Kg = HKDF-SHA256(ikm = G, salt = "holysteps-relay-v1", info = "relay/g@" + e).
 * The server is sent the mailbox id and the caps and stores only their SHA-256; it never sees Kg or anything sealed.
 */
object RelayCrypto {
    /** New secrets: 26 characters of the invite alphabet (130 bits). Older 16-character secrets keep working. */
    const val SECRET_CHARS = 26
    private const val ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    private val random = java.security.SecureRandom()

    fun newSecret(): String = (1..SECRET_CHARS).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(key, "HmacSHA256")); doFinal(data) }
    private fun hmac(key: ByteArray, label: String) = hmac(key, label.toByteArray(Charsets.UTF_8))
    fun b64u(b: ByteArray): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)

    /** HKDF-SHA256 (RFC 5869), 32 bytes. */
    fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray): ByteArray {
        val prk = hmac(salt, ikm)
        return hmac(prk, info + byteArrayOf(1))
    }

    fun k(secret: String, label: String): ByteArray =
        hkdf(secret.toByteArray(Charsets.UTF_8), "holysteps-relay-v1".toByteArray(Charsets.UTF_8), label.toByteArray(Charsets.UTF_8))

    data class Box(val mb: String, val write: String, val read: String, val live: String, val kg: ByteArray) {
        /** Every item of a mailbox is sealed with one key: the server hands items back by seq only, with no id. */
        fun itemKey(): ByteArray = hmac(kg, "seal")   // RELAY-API.md: box key = HMAC-SHA256(Kg, "seal")
        fun aad(): String = "relay|$mb"
        fun readerTag(seed: String): String = b64u(hmac(kg, "reader|$seed"))
        fun livekitKey(): ByteArray = hmac(kg, "livekit")
        /** The group id every member uses for a group made from this secret. */
        fun groupId(): String = Vault.hex(hmac(kg, "gid")).take(20)
    }

    /**
     * The mailbox id the server binds to its caps (server relayCore.ts mbFor, SECURITY-REVIEW 2;
     * relay-protocol-for-phones.md): hex(SHA256("hs-mb-v1|" + cap + "|" + w + "|" + r + "|" + ch))[0:32]. Group and
     * board mailboxes are opened without a bound close cap, so ch = "" and every member computes the id from the
     * invite alone. (The Dec 15 form hex(HMAC(Kg, "mbox"))[0:32] is refused by the server: 400 mb_mismatch.)
     */
    fun mbFor(cap: Int, w: String, r: String): String =
        Vault.hex(java.security.MessageDigest.getInstance("SHA-256").digest("hs-mb-v1|$cap|$w|$r|".toByteArray(Charsets.UTF_8))).take(32)

    /** [cap]: the mailbox's reader cap, part of its id: 0 public board, 2 pairs, 200 a church, 50 other groups. */
    fun box(secret: String, epoch: Int, cap: Int): Box {
        val kg = k(secret, "relay/g@$epoch")
        val w = b64u(hmac(kg, "write"))
        val r = b64u(hmac(kg, "read"))
        return Box(
            mb = mbFor(cap, w, r),
            write = w,
            read = r,
            live = b64u(hmac(kg, "live")),
            kg = kg,
        )
    }

    /** Sizes of a whole sealed box on the wire (the server refuses any other size). */
    val BUCKETS = intArrayOf(1024, 2048, 4096, 8192, 16384, 32768, 65536)
    const val MAX_ITEM = 8192
    const val MAX_SNAPSHOT = 65536
    /** "HSV\x01" + 12-byte nonce + 16-byte tag. */
    const val OVERHEAD = 32

    /** uint32 big-endian length ‖ UTF-8 JSON ‖ zero bytes, so the sealed box is exactly a bucket. Null if too big. */
    fun pad(json: String, max: Int = MAX_ITEM): ByteArray? {
        val raw = json.toByteArray(Charsets.UTF_8)
        val bucket = BUCKETS.firstOrNull { it >= raw.size + 4 + OVERHEAD } ?: return null
        if (bucket > max) return null
        return ByteBuffer.allocate(bucket - OVERHEAD).putInt(raw.size).put(raw).array()
    }

    fun unpad(b: ByteArray): String? {
        if (b.size < 4) return null
        val n = ByteBuffer.wrap(b, 0, 4).int
        if (n < 0 || n > b.size - 4) return null
        return String(b, 4, n, Charsets.UTF_8)
    }

    /** Seals one item; returns standard base64 of the box. Null when it is too large for the relay. */
    fun seal(box: Box, plain: JSONObject, max: Int = MAX_ITEM): String? {
        val padded = pad(plain.toString(), max) ?: return null
        return java.util.Base64.getEncoder().encodeToString(Vault.seal(box.itemKey(), padded, box.aad()))
    }

    fun open(box: Box, sealed: String): JSONObject? = runCatching {
        val b = java.util.Base64.getDecoder().decode(sealed)
        Vault.open(box.itemKey(), b, box.aad())?.let { unpad(it) }?.let { JSONObject(it) }
    }.getOrNull()

    /** A random item id (inside the box) for dedupe and deletes. */
    fun newItemId(): String = Vault.hex(Vault.randomBytes(16))

    // ── Opening a mailbox costs a small proof of work (relayCore.ts powOk) ──

    const val POW_PREFIX = "hs-relay-pow-v1"

    fun powBits(mb: String, day: String, nonce: String): Int {
        val h = java.security.MessageDigest.getInstance("SHA-256").digest("$POW_PREFIX|$mb|$day|$nonce".toByteArray(Charsets.UTF_8))
        var bits = 0
        for (byte in h) {
            val v = byte.toInt() and 0xff
            if (v == 0) { bits += 8; continue }
            bits += Integer.numberOfLeadingZeros(v) - 24
            break
        }
        return bits
    }

    fun solvePow(mb: String, day: String, need: Int): String {
        var i = 0L
        while (true) { val n = java.lang.Long.toString(i, 36); if (powBits(mb, day, n) >= need) return n; i++ }
    }
}
