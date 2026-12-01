package com.holysteps.app.security

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.play.core.integrity.IntegrityManagerFactory
import com.google.android.play.core.integrity.IntegrityServiceException
import com.google.android.play.core.integrity.IntegrityTokenRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * Google Play Integrity, for the Google Play build. The token carries a one-time challenge from HolySteps' server and
 * is sealed by Google: this app cannot read it or judge it. The server sends it to Google, which says whether the app
 * is the one Play distributes and the device a genuine one (HolySteps-admin, trust.ts).
 *
 * The website and Galaxy Store builds don't ask: Play can't speak for an app it didn't install. They prove themselves
 * with hardware attestation instead ([KeyAttestation]), which the Play build sends as well.
 */
object PlayIntegrity {
    private const val TAG = "PlayIntegrity"

    /** A token for [nonce], or null (not the Play build, a debug build, or Google Play services didn't answer). */
    suspend fun token(ctx: Context, nonce: String): String? {
        if (com.holysteps.app.BuildConfig.DEBUG || com.holysteps.app.BuildConfig.STORE != "play") return null
        return withContext(Dispatchers.IO) {
            try {
                val manager = IntegrityManagerFactory.create(ctx.applicationContext)
                val request = IntegrityTokenRequest.builder().setNonce(nonce).build()
                Tasks.await(manager.requestIntegrityToken(request), 15L, TimeUnit.SECONDS).token()
            } catch (e: Exception) {
                val code = ((e as? IntegrityServiceException) ?: (e.cause as? IntegrityServiceException))?.errorCode
                Log.w(TAG, "no integrity token" + (code?.let { " (code $it)" } ?: ": ${e.javaClass.simpleName}"))
                null
            }
        }
    }
}
