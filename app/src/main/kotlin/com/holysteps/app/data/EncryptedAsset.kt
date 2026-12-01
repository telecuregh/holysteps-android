package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Reads a premium content file shipped encrypted in the app's assets (produced by the encryptPremiumAssets Gradle
 * task). Layout: [12-byte nonce][AES-256-GCM ciphertext+tag], encrypted with the content key [ContentKeys] fetches
 * from the server for entitled accounts. Decrypts in memory and caches the plaintext for the session.
 *
 * Returns null when the account has no content key (not entitled, or a tampered copy) or the asset is missing, so the
 * caller falls back to whatever free content it ships with.
 */
object EncryptedAsset {
    private val cache = HashMap<String, ByteArray>()

    /** Decrypted bytes of assets/[path] (e.g. "premium/sermons.json.enc"), or null. */
    suspend fun load(ctx: Context, path: String): ByteArray? {
        synchronized(cache) { cache[path]?.let { return it } }
        val key = ContentKeys.key(ctx) ?: return null
        return withContext(Dispatchers.IO) {
            val blob = runCatching { ctx.applicationContext.assets.open(path).use { it.readBytes() } }.getOrNull() ?: return@withContext null
            if (blob.size < 12 + 16) return@withContext null
            val out = runCatching {
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, blob.copyOfRange(0, 12)))
                c.doFinal(blob, 12, blob.size - 12)
            }.getOrNull() ?: return@withContext null
            synchronized(cache) { cache[path] = out }
            out
        }
    }

    /** Decrypted UTF-8 text (for JSON content). */
    suspend fun loadText(ctx: Context, path: String): String? = load(ctx, path)?.toString(Charsets.UTF_8)

    fun clear() { synchronized(cache) { cache.clear() } }
}
