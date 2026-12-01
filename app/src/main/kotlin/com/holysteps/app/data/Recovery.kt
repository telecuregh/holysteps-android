package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Opt-in email recovery.
 *
 * Normally a backup can be opened only with the recovery code the person holds, and our server keeps nothing but
 * unreadable bytes — we can't open it, and we can't help if the code is lost. If someone would rather HolySteps be
 * able to restore for them when they lose both their phone and their code, they enroll an email here: the app sends
 * the recovery code once, and the server seals it with its own key. That is the one path where the server can open a
 * backup, and it is entered only by choosing it. Email ownership is the proof — to enroll, and to restore on a new
 * phone. People who never enroll stay fully zero-knowledge.
 */
object Recovery {
    private const val PREFS = "hs_recovery"
    private val JSON = mapOf("Content-Type" to "application/json")
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** What this phone knows about its own enrollment. [on] means the email is enrolled and confirmed. */
    data class State(val email: String?, val verified: Boolean) { val on get() = email != null && verified }
    fun state(ctx: Context): State = prefs(ctx).let { State(it.getString("email", null), it.getBoolean("verified", false)) }

    private suspend fun call(method: String, path: String, body: JSONObject): Vault.HttpResult =
        withContext(Dispatchers.IO) { Vault.request(method, path, JSON, body.toString().toByteArray()) }

    /** Start enrollment: escrow this phone's recovery code under [email]; the server emails a 6-digit code to confirm. */
    suspend fun enroll(ctx: Context, email: String): Result<Unit> {
        val code = Backup.recoveryCode(ctx) ?: return Result.failure(Exception("Turn on backup first, so there's a code to protect."))
        val r = call("PUT", "/recovery/enroll", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return Result.failure(Exception(r.error()))
        prefs(ctx).edit().putString("email", email).putBoolean("verified", false).apply()
        return Result.success(Unit)
    }

    /** Confirm the email with the 6-digit code from the enrollment message. */
    suspend fun verify(ctx: Context, email: String, code: String): Result<Unit> {
        val r = call("POST", "/recovery/verify", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return Result.failure(Exception(r.error()))
        prefs(ctx).edit().putString("email", email).putBoolean("verified", true).apply()
        return Result.success(Unit)
    }

    /** Turn email recovery off. The server erases the escrowed code; only this phone's own code can open backups again. */
    suspend fun disable(ctx: Context, email: String): Result<Unit> {
        val code = Backup.recoveryCode(ctx) ?: return Result.failure(Exception("No recovery code on this phone."))
        val r = call("POST", "/recovery/disable", JSONObject().put("email", email).put("code", code))
        val ok = r.ok && runCatching { JSONObject(r.text()).optBoolean("ok") }.getOrDefault(false)
        if (!ok) return Result.failure(Exception("Couldn't turn it off. Check the email and try again."))
        prefs(ctx).edit().clear().apply()
        return Result.success(Unit)
    }

    /** New phone: ask the server to email a one-time code. Always succeeds (so an outsider can't learn which emails are enrolled). */
    suspend fun requestCode(email: String): Result<Unit> {
        val r = call("POST", "/recovery/request", JSONObject().put("email", email))
        return if (r.ok) Result.success(Unit) else Result.failure(Exception(r.error()))
    }

    /** New phone: redeem the emailed code; returns the recovery code to restore with. */
    suspend fun redeem(email: String, code: String): Result<String> {
        val r = call("POST", "/recovery/redeem", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return Result.failure(Exception(r.error()))
        return runCatching { JSONObject(r.text()).getString("recoveryCode") }
            .fold({ Result.success(it) }, { Result.failure(Exception("Unexpected response from the server.")) })
    }
}
