package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

/**
 * Brings the person's plan along after a restore. Restoring with the recovery code (or the recovery email, which hands
 * the code back) on a new phone runs under that phone's own new identity, while the plan stays with the identity that
 * saved the backup. After every restore the app asks the server to move the plan here:
 *
 *   POST /recovery/claim-plans  { lookup, auth }  → { ok, moved, plans, until }
 *
 * [lookup] and [auth] are the backup's own lookup id and access secret (Vault.backupKeys), the same values every backup
 * call already sends: they prove this phone holds the recovery code without the code ever leaving it. A claim that
 * can't finish (offline, server trouble) stays pending, is retried quietly at the next launch, and Backup & restore
 * offers "Try again". A signed-in account that restores its own backup gets "same_account" back: its plan is already
 * here, because the account keeps the same ID on every phone.
 */
object PlanClaim {
    private const val PREFS = "hs_plan_claim"       // never backed up (not in Backup.SHARED_FILES)
    private const val K_PENDING = "pending"         // {lookup, auth}, sealed with this phone's Keystore
    private const val K_ERROR = "error"
    const val FAILED = "Couldn't bring back your plan yet. Try again."

    data class Status(val pending: Boolean = false, val running: Boolean = false, val error: String = "")

    sealed interface Outcome {
        /** The plan is on this phone now ([moved] false: nothing was left to move, e.g. it was already moved). */
        data class Done(val moved: Boolean, val plans: List<String>) : Outcome
        /** Nothing to bring: this account already has it, or the backup's account isn't known. Not retried. */
        data class NothingToMove(val message: String) : Outcome
        data class Failed(val message: String) : Outcome
    }

    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()
    private val lock = Mutex()
    @Volatile private var memoryPending: String? = null   // in case this phone's Keystore can't seal it

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun refresh(ctx: Context) {
        val p = prefs(ctx)
        _status.value = _status.value.copy(pending = p.contains(K_PENDING) || memoryPending != null, error = p.getString(K_ERROR, "") ?: "")
    }

    private fun pendingBody(ctx: Context): String? = prefs(ctx).getString(K_PENDING, null)?.let { Vault.unwrap(it) } ?: memoryPending

    /** Remembers that the plan behind [code]'s backup should come to this phone. Slow (derives the keys): call off the main thread. */
    suspend fun markPending(ctx: Context, code: String) = withContext(Dispatchers.Default) {
        val k = Vault.backupKeys(code)
        val body = JSONObject().put("lookup", k.lookup).put("auth", k.secret).toString()
        val wrapped = Vault.wrap(body)
        val e = prefs(ctx).edit().remove(K_ERROR)
        if (wrapped != null) { e.putString(K_PENDING, wrapped); memoryPending = null } else { e.remove(K_PENDING); memoryPending = body }
        e.commit()
        refresh(ctx)
    }

    private fun finish(ctx: Context) {
        prefs(ctx).edit().remove(K_PENDING).remove(K_ERROR).commit()
        memoryPending = null
        refresh(ctx)
    }

    /** Runs the pending claim now. Never throws. */
    suspend fun claimNow(ctx: Context): Outcome = lock.withLock {
        withContext(Dispatchers.IO) {
            val body = pendingBody(ctx) ?: return@withContext Outcome.Done(moved = false, plans = emptyList())
            _status.value = _status.value.copy(running = true)
            val r = Vault.request("POST", "/recovery/claim-plans", mapOf("Content-Type" to "application/json"), body.toByteArray(Charsets.UTF_8))
            val json = runCatching { JSONObject(r.text()) }.getOrNull()
            val reason = json?.optString("reason").orEmpty()
            val out: Outcome = when {
                r.ok -> {
                    val plans = json?.optJSONArray("plans")?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()
                    finish(ctx)
                    refreshPlanFromServer()
                    Outcome.Done(json?.optBoolean("moved") == true, plans)
                }
                // Final answers: nothing here to move (this account already has it, or no backup/owner for this code).
                r.code == 400 || (r.code == 404 && (reason == "not_found" || reason == "owner_unknown")) || (r.code == 409 && reason == "same_account") -> {
                    finish(ctx)
                    Outcome.NothingToMove(if (reason == "same_account") "Your plan is already on this account." else "There was no plan to bring back with this backup.")
                }
                // Anything else (offline, a server that doesn't know the route yet, a profile not made yet, too many tries): later.
                else -> {
                    prefs(ctx).edit().putString(K_ERROR, FAILED).commit()
                    refresh(ctx)
                    Outcome.Failed(FAILED)
                }
            }
            _status.value = _status.value.copy(running = false)
            out
        }
    }

    /** Right after a restore: remember the claim, then try it (briefly; the next launch tries again if it didn't go through). */
    suspend fun afterRestore(ctx: Context, code: String): Outcome {
        runCatching { markPending(ctx, code) }.onFailure { return Outcome.Failed(FAILED) }
        return withTimeoutOrNull(25_000) { claimNow(ctx) } ?: Outcome.Failed(FAILED).also {
            prefs(ctx).edit().putString(K_ERROR, FAILED).commit(); _status.value = _status.value.copy(running = false); refresh(ctx)
        }
    }

    /** At launch (and when the phone comes back online): finish a claim that didn't go through, quietly. */
    suspend fun retryPending(ctx: Context) {
        refresh(ctx)
        // A brand-new install makes its profile a moment after launch; the server waits for it ("no_account").
        for (wait in listOf(0L, 20_000L, 60_000L)) {
            if (pendingBody(ctx) == null) return
            if (wait > 0) delay(wait)
            if (claimNow(ctx) !is Outcome.Failed) return
        }
    }

    /** Reads this account's /users doc from the server, so the live listener (AppViewModel) shows the plan at once. */
    private fun refreshPlanFromServer() {
        runCatching {
            val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: return
            val task = com.google.firebase.firestore.FirebaseFirestore.getInstance().collection("users").document(uid)
                .get(com.google.firebase.firestore.Source.SERVER)
            com.google.android.gms.tasks.Tasks.await(task, 15, java.util.concurrent.TimeUnit.SECONDS)
        }
    }
}
