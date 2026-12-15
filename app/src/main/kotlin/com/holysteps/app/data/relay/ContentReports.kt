package com.holysteps.app.data.relay

import android.content.Context
import org.json.JSONObject
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.spec.ECGenParameterSpec
import java.security.spec.X509EncodedKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * A Report button's report (RELAY-API.md "reports"): the reported text and the reason, sealed on this phone to the
 * moderators' public key (ECDH P-256, HKDF-SHA256, AES-256-GCM) and put in the write-only reports mailbox. Only staff
 * can open it; no reporter, author, account or device id goes with it. Until the server publishes the moderators' key
 * ([MODERATOR_KEY] or `v2/reports/key`), the item is only hidden on this phone.
 */
object ContentReports {
    /** X.509 base64 of the moderators' P-256 public key. */
    const val MODERATOR_KEY = ""
    private const val SECRET = "holysteps-public-v1:contentReports"
    private val DROP = setOf("reporterUid", "authorUid", "uid")

    /** Pure: the sealed report (tested). */
    fun seal(report: JSONObject, moderatorPubB64: String): JSONObject {
        val pub = KeyFactory.getInstance("EC").generatePublic(X509EncodedKeySpec(java.util.Base64.getDecoder().decode(moderatorPubB64)))
        val eph = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()
        val shared = KeyAgreement.getInstance("ECDH").run { init(eph.private); doPhase(pub, true); generateSecret() }
        val key = RelayCrypto.hkdf(shared, "holysteps-report-v1".toByteArray(), eph.public.encoded)
        val nonce = com.holysteps.app.data.Vault.randomBytes(12)
        val ct = Cipher.getInstance("AES/GCM/NoPadding").run { init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce)); doFinal(report.toString().toByteArray()) }
        val b64 = java.util.Base64.getEncoder()
        return JSONObject().put("t", "report").put("v", 1).put("epk", b64.encodeToString(eph.public.encoded)).put("n", b64.encodeToString(nonce)).put("ct", b64.encodeToString(ct))
    }

    fun clean(fields: JSONObject): JSONObject {
        val o = JSONObject()
        for (k in fields.keys()) if (k !in DROP) o.put(k, fields.opt(k))
        return o.put("day", java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString())
    }

    suspend fun send(ctx: Context, fields: JSONObject): Boolean {
        val key = MODERATOR_KEY.ifBlank { return false }
        if (!RelayGroups.allowed()) return false
        return runCatching { RelayBoard.get(ctx, "content-reports", SECRET, 1).put(seal(clean(fields), key), 7L * 86_400) }.getOrDefault(false)
    }
}
