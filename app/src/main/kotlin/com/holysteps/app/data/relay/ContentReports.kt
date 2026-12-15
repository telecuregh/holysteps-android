package com.holysteps.app.data.relay

import android.content.Context
import com.holysteps.app.data.net.Net
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * A Report button's report (RELAY-API.md "report"): the reported text and the reason, sealed on this phone to the
 * moderation team's P-256 key and sent with `POST v2/relay/report {box}`. It never goes in a mailbox anyone else reads.
 * box = base64url(ephPub(65) ‖ nonce(12) ‖ ct ‖ tag(16)); key = HKDF-SHA256(ECDH(eph, admin), salt "holysteps-report-v1",
 * info = ephPub, 32 bytes); AES-256-GCM, no AAD. No reporter, author, account or device id goes with it.
 * The admin key comes from `GET v2/relay/admin-key` (cached for a day); until it is published the report stays a
 * local hide only.
 */
object ContentReports {
    /** Optional pinned key: base64url of the 65-byte uncompressed P-256 point. Empty = ask the server. */
    const val MODERATOR_KEY = ""
    private val DROP = setOf("reporterUid", "authorUid", "uid")
    private const val MAX_BOX = 90_000

    // X.509 SubjectPublicKeyInfo prefix for an uncompressed P-256 point.
    private val P256_SPKI = hex("3059301306072a8648ce3d020106082a8648ce3d030107034200")

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
    private fun b64u(b: ByteArray) = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    private fun unb64u(s: String) = java.util.Base64.getUrlDecoder().decode(s)

    /** The 65-byte uncompressed point of a P-256 public key. */
    fun point(k: ECPublicKey): ByteArray = k.encoded.takeLast(65).toByteArray()

    /** Pure: the sealed box (tested by opening it with the admin private key). */
    fun seal(report: JSONObject, adminPointB64u: String): String {
        val raw = unb64u(adminPointB64u)
        require(raw.size == 65 && raw[0] == 4.toByte()) { "bad admin key" }
        val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(P256_SPKI + raw))
        val eph = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val shared = KeyAgreement.getInstance("ECDH").run { init(eph.private); doPhase(pub, true); generateSecret() }
        val ephPub = point(eph.public as ECPublicKey)
        val key = RelayCrypto.hkdf(shared, "holysteps-report-v1".toByteArray(), ephPub)
        val nonce = com.holysteps.app.data.Vault.randomBytes(12)
        val ctTag = Cipher.getInstance("AES/GCM/NoPadding").run {
            init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); doFinal(report.toString().toByteArray(Charsets.UTF_8))
        }
        return b64u(ephPub + nonce + ctTag)
    }

    fun clean(fields: JSONObject): JSONObject {
        val o = JSONObject().put("v", 1)
        for (k in fields.keys()) if (k !in DROP) o.put(k, fields.opt(k))
        return o.put("day", java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString())
    }

    @Volatile private var cachedKey: Pair<String, Long>? = null

    private fun adminKey(): String? {
        MODERATOR_KEY.takeIf { it.isNotBlank() }?.let { return it }
        cachedKey?.let { (k, at) -> if (System.currentTimeMillis() - at < 86_400_000L) return k }
        val r = runCatching { Net.get("v2/relay/admin-key") }.getOrNull() ?: return null
        if (r.code != 200) return null
        val k = runCatching { JSONObject(r.body).optString("pub") }.getOrNull()?.takeIf { it.isNotBlank() } ?: return null
        cachedKey = k to System.currentTimeMillis()
        return k
    }

    suspend fun send(ctx: Context, fields: JSONObject): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (!RelayGroups.allowed()) return@withContext false
        val key = adminKey() ?: return@withContext false
        runCatching {
            var report = clean(fields)
            var box = seal(report, key)
            if (box.length > MAX_BOX) { report = report.put("excerpt", report.optString("excerpt").take(2000)); box = seal(report, key) }
            Net.post("v2/relay/report", JSONObject().put("box", box).toString()).code in 200..299
        }.getOrDefault(false)
    }
}
