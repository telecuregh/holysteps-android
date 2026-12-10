package com.holysteps.app.data

import android.app.Activity
import android.content.Context
import com.google.android.play.agesignals.AgeSignalsAccessRequest
import com.google.android.play.agesignals.AgeSignalsManagerFactory
import com.google.android.play.agesignals.AgeSignalsRequest
import com.google.android.play.agesignals.model.AgeSignalsStatus
import com.google.android.play.agesignals.model.SignificantChangeStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Google Play Age Signals (library 0.0.6, the "two-function" API from 0.0.4: `requestAgeSignalsAccess` then
 * `checkAgeSignals`; `userStatus` is gone, replaced by `ageRangeSource` and `significantChangeStatus`).
 *
 * Asked on each launch until the gate has an answer, and again on each launch for a teen (Play refreshes the range
 * within 2–8 weeks of a birthday, and a parent can decline a significant change). The result is used at once and
 * never stored: only the band it gives is kept ([TeenMode]). Where Play has no age to share (not installed from Play,
 * another country, "Never share", an error), the neutral birth-date gate asks instead.
 */
object AgeSignals {
    sealed interface Result {
        /** Play shared an age range; [declined]: a parent declined the latest significant change. */
        data class Range(val lower: Int?, val upper: Int?, val declined: Boolean) : Result
        /** A US state that requires store age verification, and this person isn't verified yet: resolve it in the Play Store. */
        data object VerificationRequired : Result
        /** No signal (not shared, not available, or an error). */
        data object None : Result
    }

    suspend fun check(context: Context, activity: Activity?): Result = try {
        withTimeoutOrNull(10_000L) {
            val manager = AgeSignalsManagerFactory.create(context.applicationContext)
            if (activity != null) {
                val access = manager.requestAgeSignalsAccess(AgeSignalsAccessRequest.builder().setActivity(activity).build()).await()
                when (access.ageSignalsStatus()) {
                    AgeSignalsStatus.VERIFICATION_REQUIRED -> return@withTimeoutOrNull Result.VerificationRequired
                    AgeSignalsStatus.SHARED -> Unit
                    else -> return@withTimeoutOrNull Result.None
                }
            }
            val r = manager.checkAgeSignals(AgeSignalsRequest.builder().build()).await()
            if (r.ageLower() == null) Result.None
            else Result.Range(r.ageLower(), r.ageUpper(), r.significantChangeStatus() == SignificantChangeStatus.DECLINED)
        } ?: Result.None
    } catch (e: CancellationException) { throw e } catch (_: Exception) { Result.None }

    /** The gate's outcome from a Play result (null: Play didn't decide). */
    fun outcome(r: Result): AgeGate.Outcome? = (r as? Result.Range)?.let { AgeGate.fromSignal(it.lower, it.upper) }
}
