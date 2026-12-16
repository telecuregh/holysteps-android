package com.holysteps.app.billing

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

/**
 * Checks a Play purchase on the phone (owner, Dec 15): Play signs each purchase's JSON with the app's own RSA key
 * (Play Console → Monetization setup → Licensing, the base64 public key, set as PLAY_LICENSE_KEY in local.properties
 * for release builds). A purchase whose signature doesn't check out never opens a plan, even offline. Without a key in
 * the build nothing is trusted on the phone alone: only Google's live answer through the server counts.
 */
object PlaySignature {
    /** Pure (tested): [signedData] = Purchase.originalJson, [signatureB64] = Purchase.signature, [keyB64] = the Play key. */
    fun verify(signedData: String, signatureB64: String, keyB64: String): Boolean = runCatching {
        if (keyB64.isBlank() || signatureB64.isBlank() || signedData.isBlank()) return false
        val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(java.util.Base64.getDecoder().decode(keyB64)))
        Signature.getInstance("SHA1withRSA").run {
            initVerify(key); update(signedData.toByteArray(Charsets.UTF_8)); verify(java.util.Base64.getDecoder().decode(signatureB64))
        }
    }.getOrDefault(false)

    fun verify(signedData: String, signatureB64: String): Boolean =
        verify(signedData, signatureB64, com.holysteps.app.BuildConfig.PLAY_LICENSE_KEY)
}
