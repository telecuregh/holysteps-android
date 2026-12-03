package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Recovery email.
 *
 * Normally a backup can be opened only with the recovery code the person holds, and our server keeps nothing but
 * unreadable bytes. If someone adds a recovery email, the app sends the recovery code once and the server keeps a
 * sealed copy of it (sealed with the server's own key). HolySteps uses that copy only to help that person restore:
 * when they prove they own the email (a 6-digit code), the server hands the recovery code back to them. People who
 * never add an email stay fully zero-knowledge.
 *
 * Server contract (holysteps.org/holysteps/api, any Firebase sign-in, JSON bodies):
 *   PUT  /recovery/enroll  { email, code: recoveryCode }  → { ok } and emails a 6-digit code (15 minutes)
 *   POST /recovery/verify  { email, code: sixDigits }     → { ok }
 *   POST /recovery/disable { email, code: recoveryCode }  → { ok: boolean }
 *   POST /recovery/request { email }                      → { ok } always (emails a code only to a verified email)
 *   POST /recovery/redeem  { email, code: sixDigits }     → { recoveryCode }
 */
object Recovery {
    private const val PREFS = "hs_recovery"
    private const val K_EMAIL = "email"
    private const val K_VERIFIED = "verified"
    private const val K_FP = "code_fp"              // which recovery code the server's sealed copy is of
    private const val K_OLD = "old_email"           // a previous email to turn off once the new one is verified
    private const val K_REDEEMED_EMAIL = "redeemed_email"
    private const val K_REDEEMED_FP = "redeemed_fp"
    private val JSON = mapOf("Content-Type" to "application/json")
    private val EMAIL_RE = Regex("^[^\\s@]{1,64}@[^\\s@]{1,255}\\.[^\\s@]{2,}$")   // the same check as the server
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // ── Input ────────────────────────────────────────────────────────────────

    const val EMAIL_NOTE = "We'll only use this to help you get back into your account if you lose your phone, password or recovery code. No marketing."
    const val PRIVACY_NOTE = "Adding a recovery email means HolySteps keeps a sealed copy of your recovery code. We use it only to help you restore if you lose your phone, password or recovery code."

    fun normalizeEmail(input: String): String = input.trim().lowercase(java.util.Locale.ROOT)

    /** Null when the email looks right, otherwise what to fix. */
    fun emailProblem(input: String): String? {
        val e = normalizeEmail(input)
        return when {
            e.isEmpty() -> "Enter your email."
            e.length > 254 || !EMAIL_RE.matches(e) -> "Check your email. It should look like name@example.com."
            else -> null
        }
    }

    /** The 6-digit code as people paste it: spaces, dashes or a whole sentence around it. */
    fun cleanSixDigit(input: String): String = input.filter { it in '0'..'9' }.take(6)

    // ── State on this phone ──────────────────────────────────────────────────

    /**
     * [email] the recovery email this phone set up (or null), [verified] whether it was confirmed, [stale] when this
     * phone's recovery code changed after it was confirmed (the server's copy is of the old code, so it must be
     * confirmed again).
     */
    data class State(val email: String?, val verified: Boolean, val stale: Boolean) {
        val on get() = email != null && verified && !stale
        /** Something to finish: no email yet, not verified yet, or verified for an old code. */
        val needsAttention get() = !on
    }

    fun state(ctx: Context): State {
        val p = prefs(ctx)
        val current = Backup.recoveryCode(ctx)?.let { AccountRules.codeFingerprint(Vault.normalizeRecoveryCode(it) ?: it) }
        var email = p.getString(K_EMAIL, null)
        var verified = p.getBoolean(K_VERIFIED, false)
        var fp = p.getString(K_FP, null)
        // A restore (or password reset) with a code got through the recovery email: that email already holds this code.
        val redeemed = p.getString(K_REDEEMED_EMAIL, null)
        if (redeemed != null && current != null && p.getString(K_REDEEMED_FP, null) == current) {
            email = redeemed; verified = true; fp = current
            p.edit().putString(K_EMAIL, email).putBoolean(K_VERIFIED, true).putString(K_FP, fp)
                .remove(K_REDEEMED_EMAIL).remove(K_REDEEMED_FP).remove(K_OLD).apply()
        }
        // No fingerprint: set up by an older version, before codes were tracked. Treat it as this phone's code.
        val stale = verified && fp != null && current != null && fp != current
        return State(email, verified, stale)
    }

    private suspend fun call(method: String, path: String, body: JSONObject): Vault.HttpResult =
        withContext(Dispatchers.IO) { Vault.request(method, path, JSON, body.toString().toByteArray(Charsets.UTF_8)) }

    // ── Setting it up ────────────────────────────────────────────────────────

    /** Sends this phone's recovery code to be sealed under [emailInput]; the server emails a 6-digit code to confirm. */
    suspend fun enroll(ctx: Context, emailInput: String): Result<Unit> {
        emailProblem(emailInput)?.let { return fail(it) }
        val email = normalizeEmail(emailInput)
        val raw = Backup.recoveryCode(ctx) ?: return fail("Turn on backup first, so there's a recovery code to protect.")
        val code = Vault.normalizeRecoveryCode(raw) ?: raw
        val p = prefs(ctx)
        val previous = p.getString(K_EMAIL, null)
        // Remember the email right away, so "verify later" can pick it up even if the email is slow or the send failed.
        val e = p.edit().putString(K_EMAIL, email).putBoolean(K_VERIFIED, false).putString(K_FP, AccountRules.codeFingerprint(code))
        if (previous != null && previous != email) e.putString(K_OLD, previous)
        e.apply()
        val r = call("PUT", "/recovery/enroll", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return fail(when (r.code) {
            503 -> "We couldn't send the email right now. Try again later."
            else -> r.error()
        })
        return Result.success(Unit)
    }

    /** Sends a new 6-digit code to the email this phone is setting up. */
    suspend fun resend(ctx: Context): Result<Unit> {
        val email = prefs(ctx).getString(K_EMAIL, null) ?: return fail("Enter your email first.")
        return enroll(ctx, email)
    }

    /** Confirms the email with the 6-digit code from the email. */
    suspend fun verify(ctx: Context, codeInput: String): Result<Unit> {
        val p = prefs(ctx)
        val email = p.getString(K_EMAIL, null) ?: return fail("Enter your email first.")
        val code = cleanSixDigit(codeInput)
        if (code.length != 6) return fail("Enter the 6-digit code from the email.")
        val r = call("POST", "/recovery/verify", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return fail(when (r.code) {
            404 -> "That code has expired. Tap Resend to get a new one."
            else -> r.error()
        })
        p.edit().putBoolean(K_VERIFIED, true).apply()
        // A different email was set up before: the new one replaces it, so the server drops the old copy.
        p.getString(K_OLD, null)?.let { old ->
            Backup.recoveryCode(ctx)?.let { c -> runCatching { disableOn(old, Vault.normalizeRecoveryCode(c) ?: c) } }
            p.edit().remove(K_OLD).apply()
        }
        return Result.success(Unit)
    }

    /** Turns the recovery email off: the server deletes its sealed copy of the recovery code. */
    suspend fun disable(ctx: Context): Result<Unit> {
        val email = prefs(ctx).getString(K_EMAIL, null) ?: run { prefs(ctx).edit().clear().apply(); return Result.success(Unit) }
        val raw = Backup.recoveryCode(ctx) ?: return fail("There's no recovery code on this phone.")
        val r = disableOn(email, Vault.normalizeRecoveryCode(raw) ?: raw)
        if (!r.ok) return fail(r.error())
        val ok = runCatching { JSONObject(r.text()).optBoolean("ok") }.getOrDefault(false)
        // Not on the server for this code (never verified, or set up from another phone): nothing left to delete there.
        val s = state(ctx)
        if (!ok && s.verified && !s.stale) return fail("HolySteps couldn't turn it off for $email. Try again in a moment.")
        prefs(ctx).edit().clear().apply()
        return Result.success(Unit)
    }

    /** Backup is being turned off: drop the server's copy too, quietly (best effort). */
    internal suspend fun forget(ctx: Context, code: String) {
        prefs(ctx).getString(K_EMAIL, null)?.let { email -> runCatching { disableOn(email, Vault.normalizeRecoveryCode(code) ?: code) } }
        prefs(ctx).edit().clear().apply()
    }

    /**
     * This phone's recovery code changed (backup turned on with a new code, or a different backup restored). The
     * server's sealed copy is moved to the new code, so the recovery email never hands back a code that opens nothing.
     * If the server can't (an older server, or offline), the card asks the person to confirm the email again.
     */
    internal suspend fun rotate(ctx: Context, oldCode: String, newCode: String) {
        val p = prefs(ctx)
        val email = p.getString(K_EMAIL, null) ?: return
        val from = Vault.normalizeRecoveryCode(oldCode) ?: oldCode
        val to = Vault.normalizeRecoveryCode(newCode) ?: newCode
        if (from == to) return
        val r = runCatching { call("POST", "/recovery/rotate", JSONObject().put("email", email).put("code", from).put("newCode", to)) }.getOrNull()
        val ok = r != null && r.ok && runCatching { JSONObject(r.text()).optBoolean("ok") }.getOrDefault(false)
        if (ok) p.edit().putString(K_FP, AccountRules.codeFingerprint(to)).apply()
    }

    private suspend fun disableOn(email: String, code: String) =
        call("POST", "/recovery/disable", JSONObject().put("email", email).put("code", code))

    // ── Lost the code ────────────────────────────────────────────────────────

    /** New phone: asks the server to email a one-time code. The answer is the same whether or not the email is set up. */
    suspend fun requestCode(emailInput: String): Result<Unit> {
        emailProblem(emailInput)?.let { return fail(it) }
        val r = call("POST", "/recovery/request", JSONObject().put("email", normalizeEmail(emailInput)))
        return if (r.ok) Result.success(Unit) else fail(r.error())
    }

    /** New phone: trades the emailed code for the recovery code (normalized, ready to use). */
    suspend fun redeem(ctx: Context, emailInput: String, codeInput: String): Result<String> {
        emailProblem(emailInput)?.let { return fail(it) }
        val email = normalizeEmail(emailInput)
        val code = cleanSixDigit(codeInput)
        if (code.length != 6) return fail("Enter the 6-digit code from the email.")
        val r = call("POST", "/recovery/redeem", JSONObject().put("email", email).put("code", code))
        if (!r.ok) return fail(when (r.code) {
            404 -> "That email and code don't match, or the code expired. Check the email address, or send a new code."
            else -> r.error()
        })
        val raw = runCatching { JSONObject(r.text()).getString("recoveryCode") }.getOrNull()
            ?: return fail("Something went wrong. Try again.")
        val recovered = Vault.normalizeRecoveryCode(raw)
            ?: return fail("The recovery code HolySteps kept for this email couldn't be read. Contact support@holysteps.org.")
        // Once this phone uses the code (restore or password reset), the recovery email counts as set up here too.
        prefs(ctx).edit().putString(K_REDEEMED_EMAIL, email).putString(K_REDEEMED_FP, AccountRules.codeFingerprint(recovered)).apply()
        return Result.success(recovered)
    }

    private fun <T> fail(message: String): Result<T> = Result.failure(IllegalStateException(message))
}
