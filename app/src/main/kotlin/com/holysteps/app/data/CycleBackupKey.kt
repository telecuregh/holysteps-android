package com.holysteps.app.data

import android.content.Context
import com.google.android.gms.auth.blockstore.Blockstore
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import org.json.JSONObject

/**
 * The separate key for the cycle section of a backup, used once she lets HolySteps keep a sealed copy of her recovery
 * code (Recovery escrow). From then on our server could open the main backup, so her cycle, pregnancy and loss records
 * go in a section of their own, sealed with this key instead (Backup.snapshot).
 *
 * The key is made on this phone, kept here wrapped with the phone's Keystore, and copied to Google's Block Store (which
 * moves it to her next Android phone on the same Google account, end-to-end encrypted when the phone has a screen lock).
 * It is never sent to HolySteps, so neither the server nor anyone holding the escrowed recovery code can open the
 * section. Without the key (a phone without Google Play services, a different Google account) the section can't be
 * restored, and a restore keeps the cycle records already on that phone instead.
 */
object CycleBackupKey {
    private const val PREFS = "cycle_backup_key"          // this phone's own, never in a backup itself
    private const val K_KEY = "k"
    private const val BLOCK_KEY = "holysteps_cycle_backup_key"
    const val CONTEXT = "holysteps-cycle-section-v1"
    private const val KEY_BYTES = 32
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun local(ctx: Context): ByteArray? =
        Vault.unwrap(prefs(ctx).getString(K_KEY, null))?.let { B64Url.decode(it) }?.takeIf { it.size == KEY_BYTES }

    private fun keepLocal(ctx: Context, key: ByteArray): Boolean =
        Vault.wrap(B64Url.encode(key))?.let { prefs(ctx).edit().putString(K_KEY, it).commit() } ?: false

    private suspend fun fromBlockStore(ctx: Context): ByteArray? = runCatching {
        val req = RetrieveBytesRequest.Builder().setKeys(listOf(BLOCK_KEY)).build()
        Blockstore.getClient(ctx.applicationContext).retrieveBytes(req).await().blockstoreDataMap[BLOCK_KEY]?.bytes
    }.getOrNull()?.takeIf { it.size == KEY_BYTES }

    /**
     * Puts the key in Block Store so it can follow her to a new phone — but only lets Google keep a cloud copy when
     * Google will encrypt that copy end to end, which needs a screen lock on the phone.
     *
     * This key is the only thing standing between her cycle, pregnancy and pregnancy-loss records and anyone who can
     * read the backup, so handing it to a cloud that stores it in the clear would undo the whole point of sealing
     * them separately. Without a screen lock it stays on this phone only: she can still open her own records here,
     * and a new phone will need the key brought over another way. That is the honest trade, and it is the direction
     * BlockStoreBackup.endToEnd() was written to support — nothing had called it.
     */
    private suspend fun toBlockStore(ctx: Context, key: ByteArray) {
        val cloudSafe = BlockStoreBackup.endToEnd(ctx)
        runCatching {
            val data = StoreBytesData.Builder().setKey(BLOCK_KEY).setBytes(key).setShouldBackupToCloud(cloudSafe).build()
            Blockstore.getClient(ctx.applicationContext).storeBytes(data).await()
        }
    }

    /** The key to open a cycle section with: this phone's, else the one Block Store brought from her old phone. */
    suspend fun find(ctx: Context): ByteArray? = lock.withLock {
        local(ctx) ?: fromBlockStore(ctx)?.also { keepLocal(ctx, it) }
    }

    /**
     * The key to seal a cycle section with. An older key from Block Store is reused (so sections made on her old phone
     * still open); a new one is made only when there is none anywhere. Null when this phone can't keep a key safely.
     */
    suspend fun forSealing(ctx: Context): ByteArray? = lock.withLock {
        local(ctx)?.let { return@withLock it }
        val key = fromBlockStore(ctx) ?: Vault.randomBytes(KEY_BYTES)
        if (!keepLocal(ctx, key)) return@withLock null
        toBlockStore(ctx, key)
        key
    }

    // ── Pure parts (unit-tested) ───────────────────────────────────────────

    /** [section] sealed with [key], as text for the backup JSON. */
    fun seal(key: ByteArray, section: JSONObject): String =
        B64Url.encode(Vault.seal(key, Vault.gzip(section.toString().toByteArray(Charsets.UTF_8)), CONTEXT))

    /** The section sealed in [sealed], or null with the wrong key or damaged data. */
    fun open(key: ByteArray, sealed: String): JSONObject? = runCatching {
        val bytes = B64Url.decode(sealed) ?: return null
        val plain = Vault.open(key, bytes, CONTEXT)?.let { Vault.gunzip(it) } ?: return null
        JSONObject(String(plain, Charsets.UTF_8))
    }.getOrNull()

    /** A fingerprint of [section] that only the key's holder can make: lets the hourly backup see "nothing changed"
     *  without putting anything about the plain records into the backup. */
    fun tag(key: ByteArray, section: JSONObject): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(javax.crypto.spec.SecretKeySpec(key, "HmacSHA256"))
        return mac.doFinal(section.toString().toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}

/** URL-safe Base64 without padding, in plain Kotlin (java.util.Base64 needs Android 8; minSdk is 24). */
@OptIn(kotlin.io.encoding.ExperimentalEncodingApi::class)
object B64Url {
    fun encode(b: ByteArray): String = kotlin.io.encoding.Base64.UrlSafe.encode(b).trimEnd('=')
    fun decode(s: String): ByteArray? = runCatching {
        val t = s.trim()
        kotlin.io.encoding.Base64.UrlSafe.decode(t + "=".repeat((4 - t.length % 4) % 4))
    }.getOrNull()
}
