package com.holysteps.app.data

import android.content.Context
import com.google.android.gms.auth.blockstore.Blockstore
import com.google.android.gms.auth.blockstore.DeleteBytesRequest
import com.google.android.gms.auth.blockstore.RetrieveBytesRequest
import com.google.android.gms.auth.blockstore.StoreBytesData
import kotlinx.coroutines.tasks.await

/**
 * The default way to keep the recovery code safe: Google's Block Store on this phone, which Google copies to a new
 * Android phone signed in to the same Google account (end-to-end encrypted with the phone's screen lock when the phone
 * has one). HolySteps' server never sees it. Server escrow (the recovery email) is a separate, opt-in choice.
 * Everything here is best effort: a phone without Google Play services just doesn't get it.
 */
object BlockStoreBackup {
    private const val KEY = "holysteps_recovery_code"

    /** Keeps [code] in Block Store (replacing any older one). True when stored. */
    suspend fun save(ctx: Context, code: String): Boolean = runCatching {
        if (PhoneProfiles.sharedPhone(ctx)) return@runCatching false
        // Only let Google keep a cloud copy when Google will encrypt it end to end, which needs a screen lock.
        // This is the recovery code itself: the one secret that opens the whole backup. On a phone with no screen
        // lock it stays on this device, so a family Google account cannot hand it to someone else.
        val cloudSafe = endToEnd(ctx)
        val data = StoreBytesData.Builder().setKey(KEY).setBytes(code.toByteArray(Charsets.UTF_8)).setShouldBackupToCloud(cloudSafe).build()
        Blockstore.getClient(ctx.applicationContext).storeBytes(data).await()
        true
    }.getOrDefault(false)

    /** The recovery code Block Store holds for this app (brought over from an old phone), or null. */
    suspend fun read(ctx: Context): String? = runCatching {
        if (PhoneProfiles.sharedPhone(ctx)) return@runCatching null
        val req = RetrieveBytesRequest.Builder().setKeys(listOf(KEY)).build()
        val bytes = Blockstore.getClient(ctx.applicationContext).retrieveBytes(req).await().blockstoreDataMap[KEY]?.bytes
        bytes?.toString(Charsets.UTF_8)?.let { Vault.normalizeRecoveryCode(it) }
    }.getOrNull()

    /** Whether Google will encrypt it end to end (the phone has a screen lock). */
    suspend fun endToEnd(ctx: Context): Boolean = runCatching {
        Blockstore.getClient(ctx.applicationContext).isEndToEndEncryptionAvailable.await() == true
    }.getOrDefault(false)

    suspend fun delete(ctx: Context) {
        if (PhoneProfiles.sharedPhone(ctx)) return
        runCatching { Blockstore.getClient(ctx.applicationContext).deleteBytes(DeleteBytesRequest.Builder().setKeys(listOf(KEY)).build()).await() }
    }

    /** Keeps Block Store in step with this phone's current recovery code (called at start and after it changes). */
    suspend fun sync(ctx: Context) {
        val code = Backup.recoveryCode(ctx)?.let { Vault.normalizeRecoveryCode(it) ?: it } ?: return
        save(ctx, code)
    }
}
