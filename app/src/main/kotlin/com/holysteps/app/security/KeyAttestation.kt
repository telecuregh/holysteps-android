package com.holysteps.app.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.spec.ECGenParameterSpec

/**
 * Proof, from the phone's own secure hardware, that this is the real HolySteps on a real, unmodified phone. It works
 * on every build, including the one from the website, which has no Google Play Integrity.
 *
 * The app asks the hardware keystore for a new key and hands it a one-time challenge from HolySteps' server. The
 * hardware answers with a certificate chain that ends at Google's attestation root. Android itself writes into it
 * which app asked (package name and signing certificate) and whether the phone's bootloader is locked and its system
 * verified; the app cannot choose or change any of that. The server checks the chain (HolySteps-admin,
 * attestation.ts). A copy of the app that was changed and re-signed carries another signing certificate, so it cannot
 * get a chain that names this one.
 *
 * The key is thrown away again at once: only the certificates matter.
 */
object KeyAttestation {
    private const val TAG = "KeyAttestation"
    private const val STORE = "AndroidKeyStore"
    private const val ALIAS = "holysteps_attestation"

    /**
     * The certificate chain for a fresh key bound to [challenge], each certificate Base64-encoded, the key's own first.
     * Null when the phone can't attest (very old hardware, a keystore error): then nothing vouches for it, no more.
     * Takes up to a second or two on some phones; call it off the main thread.
     */
    fun chain(challenge: ByteArray): List<String>? = try {
        val ks = KeyStore.getInstance(STORE).apply { load(null) }
        runCatching { ks.deleteEntry(ALIAS) }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_SIGN)
            .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1"))
            .setDigests(KeyProperties.DIGEST_SHA256)
            .setAttestationChallenge(challenge)
            .build()
        KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, STORE).apply { initialize(spec) }.generateKeyPair()
        val certs = ks.getCertificateChain(ALIAS)
        runCatching { ks.deleteEntry(ALIAS) }
        certs?.takeIf { it.size in 2..8 }?.map { Base64.encodeToString(it.encoded, Base64.NO_WRAP) }
    } catch (t: Throwable) {
        // ProviderException and friends: this phone has no attestation key, or its keystore is unwell.
        Log.w(TAG, "attestation unavailable: ${t.javaClass.simpleName}")
        null
    }
}
