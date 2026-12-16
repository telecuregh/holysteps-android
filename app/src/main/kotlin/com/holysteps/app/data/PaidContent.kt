package com.holysteps.app.data

import android.content.Context
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Paid files (RELAY-API "Paid content"): `GET /holysteps/paid/index.json` lists them; each is
 * `/holysteps/paid/<kid>/<plan>/<path>.hse`, public ciphertext: "HSE1" ‖ kid (7 ASCII) ‖ nonce (12) ‖ AES-256-GCM
 * ciphertext ‖ tag (16), AAD = "hs-content-v1|" + kid + "|" + plan + "|" + path. Files stay on the phone encrypted
 * (cache dir) and are opened in memory with [ContentKeys]; nothing decrypted is written to disk.
 */
object PaidContent {
    const val BASE = "https://holysteps.org/holysteps/paid"

    /** Pure (tested): the kid written in a file's header, or null if it isn't an HSE1 file. */
    fun kidOf(blob: ByteArray): String? =
        if (blob.size >= 4 + 7 + 12 + 16 && String(blob, 0, 4, Charsets.US_ASCII) == "HSE1") String(blob, 4, 7, Charsets.US_ASCII) else null

    /** Pure (tested): opens an HSE1 file, or null if the key, plan or path doesn't match. */
    fun open(blob: ByteArray, key: ByteArray, plan: String, path: String): ByteArray? = runCatching {
        val kid = kidOf(blob) ?: return null
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, blob.copyOfRange(11, 23)))
        c.updateAAD("hs-content-v1|$kid|$plan|$path".toByteArray(Charsets.UTF_8))
        c.doFinal(blob, 23, blob.size - 23)
    }.getOrNull()

    /** Pure (tested): seals like the server does (used by tests and tools). */
    fun seal(plain: ByteArray, key: ByteArray, kid: String, plan: String, path: String, nonce: ByteArray): ByteArray {
        require(kid.length == 7 && nonce.size == 12)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, nonce))
        c.updateAAD("hs-content-v1|$kid|$plan|$path".toByteArray(Charsets.UTF_8))
        return "HSE1".toByteArray(Charsets.US_ASCII) + kid.toByteArray(Charsets.US_ASCII) + nonce + c.doFinal(plain)
    }

    private fun download(url: String): ByteArray? = runCatching {
        val u = java.net.URL(url)
        require(u.protocol == "https" && u.host == "holysteps.org")
        val c = u.openConnection() as java.net.HttpURLConnection
        try {
            c.instanceFollowRedirects = false; c.connectTimeout = 15_000; c.readTimeout = 60_000
            if (c.responseCode != 200) null else c.inputStream.use { it.readBytes() }
        } finally { c.disconnect() }
    }.getOrNull()

    /**
     * The decrypted bytes of a paid file, or null when no plan opens it (or offline with nothing cached). [kid] is the
     * month's key id from the index ("current"); a cached file with another kid is downloaded again.
     */
    suspend fun load(ctx: Context, kid: String, plan: String, path: String): ByteArray? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        if (EntitlementGate.closed) return@withContext null
        val dir = java.io.File(ctx.cacheDir, "paid/$plan").apply { mkdirs() }
        val f = java.io.File(dir, path.replace('/', '_') + ".hse")
        var blob = f.takeIf { it.exists() }?.readBytes()
        if (blob == null || kidOf(blob) != kid) {
            blob = download("$BASE/$kid/$plan/$path.hse") ?: blob ?: return@withContext null
            f.writeBytes(blob)   // ciphertext only (PlaintextScan: encrypted content)
        }
        val k = ContentKeys.keyFor(ctx, kidOf(blob) ?: return@withContext null, plan) ?: return@withContext null
        open(blob, k, plan, path)
    }
}
