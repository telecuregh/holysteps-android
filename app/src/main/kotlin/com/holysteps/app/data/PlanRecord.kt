package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject

/**
 * The small plan-recovery record on HolySteps' server (OWN-BACKUP-CONTRACT §5). With no backup on the server any more,
 * this is what lets a restore on a new phone bring the plan along (PlanClaim): the server keeps only which account
 * the recovery code's lookup belongs to, proven with the same lookup and secret PlanClaim sends.
 *
 *   POST /recovery/plan-record  { lookup, auth }  → 200 {ok:true} · 400 bad_request · 404 not_found · 429 rate_limited
 *
 * Sent when a recovery code is made or changes (sign-up, turning backup on, a new code), after every restore, and at
 * most once a week otherwise (the server forgets records untouched for 400 days). Never blocks a screen; a call that
 * doesn't go through is tried again later. Never in Teen Mode.
 */
object PlanRecord {
    private const val PREFS = "hs_plan_record"      // never in any backup
    private const val K_AT = "ok_at"
    private const val K_FP = "ok_fp"                // fingerprint of the code last recorded (not the code)
    private const val K_PENDING = "pending"
    const val WEEK_MS = 7L * 24 * 3_600_000L
    const val PATH = "/recovery/plan-record"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Pure (tested): whether to send the record now. [force]: a code was just made, changed or restored.
     * Otherwise: a code not recorded yet, a call still owed, or a week since the last one.
     */
    fun due(teen: Boolean, hasCode: Boolean, force: Boolean, codeChanged: Boolean, pending: Boolean, lastOkAt: Long, now: Long): Boolean = when {
        teen || !hasCode -> false
        force || codeChanged || pending || lastOkAt <= 0L -> true
        now < lastOkAt -> true                       // a clock set back: send again rather than wait
        else -> now - lastOkAt >= WEEK_MS
    }

    /** Pure (tested): the request body. */
    fun body(keys: Vault.BackupKeys): String = JSONObject().put("lookup", keys.lookup).put("auth", keys.secret).toString()

    /** Pure (tested): 200 is done; anything else is tried again later (404: the lookup is another code's, kept to retry). */
    fun done(code: Int): Boolean = code in 200..299

    /** Sends the record in the background when [due]. Never blocks the caller. */
    /** Retired (local-only decision 1): the server keeps no plan record. Plans come back from Google Play or a seat. */
    @Suppress("UNUSED_PARAMETER")
    fun ensure(ctx: Context, force: Boolean = false) = Unit

    internal suspend fun sendIfDue(ctx: Context, force: Boolean) = lock.withLock {
        val code = Backup.recoveryCode(ctx)?.let { Vault.normalizeRecoveryCode(it) ?: it }
        val p = prefs(ctx)
        val fp = code?.let { AccountRules.codeFingerprint(it) }
        if (!due(TeenMode.isTeen, code != null, force, fp != p.getString(K_FP, null), p.getBoolean(K_PENDING, false), p.getLong(K_AT, 0L), System.currentTimeMillis())) return@withLock
        val k = Vault.backupKeys(code!!)
        val r = Vault.request("POST", PATH, mapOf("Content-Type" to "application/json"), body(k).toByteArray(Charsets.UTF_8))
        if (done(r.code)) p.edit().putLong(K_AT, System.currentTimeMillis()).putString(K_FP, fp).putBoolean(K_PENDING, false).apply()
        else p.edit().putBoolean(K_PENDING, true).apply()
    }
}
