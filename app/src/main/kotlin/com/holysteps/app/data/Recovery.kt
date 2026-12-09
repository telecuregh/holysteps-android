package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Recovery email.
 *
 * A backup can be opened only with the recovery code the person holds, and our server keeps nothing but unreadable
 * bytes. Since 1.4.392 (subpoena-free) the recovery code is never sent to the server: a recovery email no longer comes
 * with a server-kept copy of the code ("escrow"). People who turned escrow on with an older version are shown their
 * code once ([EscrowFarewell]); after they confirm they saved it, the app asks the server to delete its copy
 * (POST /recovery/escrow/delete). The server deletes any copy left after 60 days.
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
    private const val K_RELEASE_AT = "release_at"       // a restore by email waiting out the server's safety delay
    private const val K_RELEASE_EMAIL = "release_email"
    private const val K_GIVEN = "email_given"
    private const val K_STEP_SEEN = "step_seen"
    private const val K_ESCROW = "escrow"           // the person opted in to HolySteps keeping a sealed copy of the code     // the optional one-time backup step was shown (and maybe skipped)       // an email was given at least once (the one-time "Add your email" step is done)
    private val JSON = mapOf("Content-Type" to "application/json")
    private val EMAIL_RE = Regex("^[^\\s@]{1,64}@[^\\s@]{1,255}\\.[^\\s@]{2,}$")   // the same check as the server
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    // Emails are kept on this phone only, sealed with the phone's Keystore key (LocalCrypto); plain values written by
    // an earlier version still read, and are sealed again the next time they're read. Never logged.
    private fun sealEmail(email: String) = LocalCrypto.sealString(email)
    private fun readEmail(p: android.content.SharedPreferences, key: String): String? {
        val raw = p.getString(key, null) ?: return null
        val plain = LocalCrypto.openString(raw)
        if (plain != null && !raw.startsWith("hse1:")) p.edit().putString(key, sealEmail(plain)).apply()
        return plain
    }

    /** Clears everything about the recovery email except that one was given, so the one-time step doesn't come back. */
    private fun clearKeepingGiven(p: android.content.SharedPreferences) {
        val given = p.getBoolean(K_GIVEN, false)
        val seen = p.getBoolean(K_STEP_SEEN, false)
        p.edit().clear().putBoolean(K_GIVEN, given).putBoolean(K_STEP_SEEN, seen).apply()
    }

    // ── Input ────────────────────────────────────────────────────────────────

    const val EMAIL_NOTE = "We'll only use this to help you get back into your account if you lose your phone, password or recovery code. No marketing."
    const val PRIVACY_NOTE = "Optional. A recovery email helps you get back into your account. Your backup opens only with your recovery code: HolySteps never gets a copy of it."

    /** Whether the server still keeps a sealed copy of this phone's code (turned on with a version before 1.4.392). */
    fun escrowOn(ctx: Context): Boolean = prefs(ctx).getBoolean(K_ESCROW, false)

    // ── Ending escrow (1.4.392) ──────────────────────────────────────────────

    private const val K_FAREWELL_SHOWN = "escrow_farewell_shown"
    const val FAREWELL_TITLE = "Save your recovery code"
    const val FAREWELL_BODY = "HolySteps no longer keeps a copy of your recovery code, so only you can open your backup. Write this code down or save it somewhere safe. We'll show it only this once, then delete our copy."
    const val FAREWELL_CONFIRM = "I saved my recovery code"
    const val FAREWELL_DONE = "Done"
    const val FAREWELL_LATER = "Show me later"

    /**
     * Whether to show the one-time "Save your recovery code" step: this phone turned escrow on before, holds the code,
     * and hasn't shown it yet. Never drops the server's copy before the code has been shown here.
     */
    fun needsEscrowFarewell(ctx: Context): Boolean =
        escrowOn(ctx) && !prefs(ctx).getBoolean(K_FAREWELL_SHOWN, false) && Backup.recoveryCode(ctx) != null

    /** The code to show, grouped for writing down ("ABCD-EFGH-..."), or null when the phone holds none. */
    fun farewellCode(ctx: Context): String? = Backup.recoveryCode(ctx)?.let { Vault.grouped(Vault.normalizeRecoveryCode(it) ?: it) }

    /**
     * The person confirmed they saved the code: it is never shown again, and the server's copy is deleted now (or at the
     * next start, if offline). Returns whether the server confirmed the deletion.
     */
    suspend fun confirmSavedAndEndEscrow(ctx: Context): Boolean {
        prefs(ctx).edit().putBoolean(K_FAREWELL_SHOWN, true).apply()
        return deleteEscrowOnly(ctx)
    }

    /** At start: a deletion the person already confirmed but that didn't reach the server yet. */
    suspend fun retryEscrowDelete(ctx: Context) {
        if (escrowOn(ctx) && prefs(ctx).getBoolean(K_FAREWELL_SHOWN, false)) runCatching { deleteEscrowOnly(ctx) }
    }

    /** Pure rule, tested: escrow is deleted only after the code was shown here. */
    fun mayDeleteEscrow(farewellShown: Boolean): Boolean = farewellShown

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
        var email = readEmail(p, K_EMAIL)
        var verified = p.getBoolean(K_VERIFIED, false)
        var fp = p.getString(K_FP, null)
        // A restore (or password reset) with a code got through the recovery email: that email already holds this code.
        val redeemed = readEmail(p, K_REDEEMED_EMAIL)
        if (redeemed != null && current != null && p.getString(K_REDEEMED_FP, null) == current) {
            email = redeemed; verified = true; fp = current
            p.edit().putString(K_EMAIL, sealEmail(redeemed)).putBoolean(K_VERIFIED, true).putString(K_FP, fp).putBoolean(K_GIVEN, true)
                .remove(K_REDEEMED_EMAIL).remove(K_REDEEMED_FP).remove(K_OLD).apply()
        }
        // No fingerprint: set up by an older version, before codes were tracked. Treat it as this phone's code.
        val stale = verified && fp != null && current != null && fp != current
        return State(email, verified, stale)
    }

    private suspend fun call(method: String, path: String, body: JSONObject): Vault.HttpResult =
        withContext(Dispatchers.IO) { Vault.request(method, path, JSON, body.toString().toByteArray(Charsets.UTF_8)) }

    // ── Required email ───────────────────────────────────────────────────────

    /**
     * Whether to show the one-time full-screen "Add your email" step: nobody on this phone has given an email yet.
     * Everyone gives one (with or without an account); only verifying it may wait. Someone who later turns the
     * recovery email (or backup) off on purpose isn't asked again.
     */
    fun needsEmailStep(ctx: Context): Boolean = state(ctx).email == null && !prefs(ctx).getBoolean(K_GIVEN, false) && !prefs(ctx).getBoolean(K_STEP_SEEN, false)

    /** The one-time backup step was shown and skipped ("Not now"): it isn't shown again. The email stays optional. */
    fun markStepSeen(ctx: Context) { prefs(ctx).edit().putBoolean(K_STEP_SEEN, true).apply() }

    /** Keeps [emailInput] on this phone (sealed) as the recovery email still to be confirmed. No network. */
    fun saveEmail(ctx: Context, emailInput: String): Result<Unit> {
        emailProblem(emailInput)?.let { return fail(it) }
        val code = Backup.recoveryCode(ctx)?.let { Vault.normalizeRecoveryCode(it) ?: it }
        remember(ctx, normalizeEmail(emailInput), code)
        return Result.success(Unit)
    }

    private fun remember(ctx: Context, email: String, code: String?) {
        val p = prefs(ctx)
        val previous = readEmail(p, K_EMAIL)
        val e = p.edit().putString(K_EMAIL, sealEmail(email)).putBoolean(K_VERIFIED, false).putBoolean(K_GIVEN, true)
        if (code != null) e.putString(K_FP, AccountRules.codeFingerprint(code)) else e.remove(K_FP)
        if (previous != null && previous != email) e.putString(K_OLD, sealEmail(previous))
        e.apply()
    }

    /**
     * The recovery email protects the recovery code, so there must be one, with the daily encrypted cloud backup it
     * opens: makes a new code and turns backup on when there's none, or turns the cloud backup on for a code kept only
     * for backup files. The code is kept and the daily backup scheduled even when the first upload fails (offline);
     * that upload is retried by the daily backup. Fails only when this phone couldn't store a code at all.
     */
    suspend fun ensureBackup(ctx: Context): Result<Unit> {
        val existing = Backup.recoveryCode(ctx)
        if (existing != null && Backup.cloudOn(ctx)) return Result.success(Unit)
        val code = existing ?: Vault.newRecoveryCode().let { Vault.normalizeRecoveryCode(it) ?: it }
        val r = Backup.turnOn(ctx, code)
        return if (Backup.recoveryCode(ctx) != null) Result.success(Unit) else r
    }

    // ── Setting it up ────────────────────────────────────────────────────────

    /** Sends this phone's recovery code to be sealed under [emailInput]; the server emails a 6-digit code to confirm. */
    suspend fun enroll(ctx: Context, emailInput: String): Result<Unit> {
        emailProblem(emailInput)?.let { return fail(it) }
        val email = normalizeEmail(emailInput)
        val raw = Backup.recoveryCode(ctx) ?: return fail("Turn on backup first, so there's a recovery code to protect.")
        val code = Vault.normalizeRecoveryCode(raw) ?: raw
        // Remember the email right away, so "verify later" can pick it up even if the email is slow or the send failed.
        remember(ctx, email, code)
        // Never the recovery code itself (1.4.392): the server only learns the email, to send a 6-digit code.
        val r = call("PUT", "/recovery/enroll", enrollBody(email))
        if (!r.ok) return fail(when (r.code) {
            503 -> "We couldn't send the email right now. Try again later."
            else -> r.error()
        })
        return Result.success(Unit)
    }

    /** Pure: what enroll sends. Only the email, never a "code" field (tested). */
    fun enrollBody(email: String): JSONObject = JSONObject().put("email", email)

    /** Sends a new 6-digit code to the email this phone is setting up. */
    suspend fun resend(ctx: Context): Result<Unit> {
        val email = readEmail(prefs(ctx), K_EMAIL) ?: return fail("Enter your email first.")
        return enroll(ctx, email)
    }

    /**
     * The code was right, but the email already protects another backup (usually this person's own, from before a
     * reinstall). [recoveryCode]: that backup's code, sent back by the server to the proven owner so it can be restored
     * here (normalized; null from an older server).
     */
    class EmailInUse(message: String, val canMove: Boolean, val recoveryCode: String? = null) : IllegalStateException(message)

    const val EMAIL_IN_USE = "This email already has a HolySteps backup."

    /** Reads the server's 409 answer to verify: null when it isn't the email-in-use answer. */
    fun emailInUse(body: String): EmailInUse? {
        val j = runCatching { JSONObject(body) }.getOrNull() ?: return null
        if (j.optString("code") != "email_in_use") return null
        val code = j.optString("recoveryCode").takeIf { it.isNotBlank() }?.let { Vault.normalizeRecoveryCode(it) }
        return EmailInUse(EMAIL_IN_USE, j.optBoolean("canMove", false), code)
    }

    /**
     * After [code] was restored on this phone because [emailInput] proved it owns it: the email counts as set up for
     * that code here (as after [redeem]), so nothing asks to verify it again.
     */
    fun markRecovered(ctx: Context, emailInput: String, code: String) {
        val c = Vault.normalizeRecoveryCode(code) ?: code
        prefs(ctx).edit().putString(K_REDEEMED_EMAIL, sealEmail(normalizeEmail(emailInput))).putString(K_REDEEMED_FP, AccountRules.codeFingerprint(c))
            .putBoolean(K_GIVEN, true).apply()
    }

    /**
     * Confirms the email with the 6-digit code from the email. Fails with [EmailInUse] when the email belongs to another
     * account; then [move] = true (same email and code) moves it to this account, and the other account can no longer
     * recover with it.
     */
    suspend fun verify(ctx: Context, codeInput: String, move: Boolean = false): Result<Unit> {
        val p = prefs(ctx)
        val email = readEmail(p, K_EMAIL) ?: return fail("Enter your email first.")
        val code = cleanSixDigit(codeInput)
        if (code.length != 6) return fail("Enter the 6-digit code from the email.")
        val body = JSONObject().put("email", email).put("code", code)
        if (move) body.put("move", true)
        val r = call("POST", "/recovery/verify", body)
        if (r.code == 409) emailInUse(r.text())?.let { return Result.failure(it) }
        if (!r.ok) return fail(when (r.code) {
            404 -> "That code has expired. Tap Resend to get a new one."
            else -> r.error()
        })
        p.edit().putBoolean(K_VERIFIED, true).apply()
        // A different email was set up before: the new one replaces it, so the server drops the old copy.
        readEmail(p, K_OLD)?.let { old ->
            Backup.recoveryCode(ctx)?.let { c -> runCatching { disableOn(old, Vault.normalizeRecoveryCode(c) ?: c) } }
            p.edit().remove(K_OLD).apply()
        }
        return Result.success(Unit)
    }

    /** Turns the recovery email off: the server deletes its sealed copy of the recovery code. */
    suspend fun disable(ctx: Context): Result<Unit> {
        val email = readEmail(prefs(ctx), K_EMAIL) ?: run { clearKeepingGiven(prefs(ctx)); return Result.success(Unit) }
        val raw = Backup.recoveryCode(ctx) ?: return fail("There's no recovery code on this phone.")
        val r = disableOn(email, Vault.normalizeRecoveryCode(raw) ?: raw)
        if (!r.ok) return fail(r.error())
        val ok = runCatching { JSONObject(r.text()).optBoolean("ok") }.getOrDefault(false)
        // Not on the server for this code (never verified, or set up from another phone): nothing left to delete there.
        val s = state(ctx)
        if (!ok && s.verified && !s.stale) return fail("HolySteps couldn't turn it off for $email. Try again in a moment.")
        clearKeepingGiven(prefs(ctx))
        return Result.success(Unit)
    }

    /**
     * Backup is being turned off: drop the server's copy too, quietly (best effort).
     *
     * Only sends the recovery code when escrow is actually on. Without escrow the server holds no sealed copy to
     * delete, and the privacy policy promises that unless you turn on HolySteps recovery we never receive the code —
     * so sending it here to prove a deletion that has nothing to delete would make that promise false for people who
     * only ever added a recovery email.
     */
    internal suspend fun forget(ctx: Context, code: String) {
        if (escrowOn(ctx)) {
            readEmail(prefs(ctx), K_EMAIL)?.let { email -> runCatching { disableOn(email, Vault.normalizeRecoveryCode(code) ?: code) } }
        }
        clearKeepingGiven(prefs(ctx))
    }

    /**
     * Stop HolySteps keeping a sealed copy of the recovery code, while keeping the recovery email for getting back
     * into the account. Proof is the signed-in account that enrolled it, so the code never leaves the phone.
     * (/recovery/escrow/delete has always accepted uid proof; nothing called it before.)
     */
    suspend fun deleteEscrowOnly(ctx: Context): Boolean {
        if (!mayDeleteEscrow(prefs(ctx).getBoolean(K_FAREWELL_SHOWN, false))) return false
        val email = readEmail(prefs(ctx), K_EMAIL) ?: return false
        val r = runCatching { call("POST", "/recovery/escrow/delete", JSONObject().put("email", email)) }.getOrNull()
        val ok = r != null && r.ok
        if (ok) prefs(ctx).edit().putBoolean(K_ESCROW, false).apply()
        return ok
    }

    /**
     * This phone's recovery code changed (backup turned on with a new code, or a different backup restored). The
     * server's sealed copy is moved to the new code, so the recovery email never hands back a code that opens nothing.
     * If the server can't (an older server, or offline), the card asks the person to confirm the email again.
     */
    internal suspend fun rotate(ctx: Context, oldCode: String, newCode: String) {
        val p = prefs(ctx)
        // Only while an old escrow still waits for its farewell: with it off there is no sealed copy to move, and the
        // code is never sent otherwise.
        if (!escrowOn(ctx) || prefs(ctx).getBoolean(K_FAREWELL_SHOWN, false)) return
        val email = readEmail(p, K_EMAIL) ?: return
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
        if (!r.ok) {
            // The server waits (24 hours) before it hands back a recovery code it keeps, and emails a link to stop it.
            val releaseAt = if (r.code == 409) runCatching { JSONObject(r.text()).takeIf { it.optBoolean("pending") }?.optLong("releaseAt") }.getOrNull() ?: 0L else 0L
            if (releaseAt > 0L) {
                prefs(ctx).edit().putLong(K_RELEASE_AT, releaseAt).putString(K_RELEASE_EMAIL, sealEmail(email)).apply()
                return Result.failure(ReleaseWait(releaseAt))
            }
            return fail(when (r.code) {
                404 -> "That email and code don't match, or the code expired. Check the email address, or send a new code."
                else -> r.error()
            })
        }
        prefs(ctx).edit().remove(K_RELEASE_AT).remove(K_RELEASE_EMAIL).apply()
        val raw = runCatching { JSONObject(r.text()).getString("recoveryCode") }.getOrNull()
            ?: return fail("Something went wrong. Try again.")
        val recovered = Vault.normalizeRecoveryCode(raw)
            ?: return fail("The recovery code HolySteps kept for this email couldn't be read. Contact support@holysteps.org.")
        // Once this phone uses the code (restore or password reset), the recovery email counts as set up here too.
        prefs(ctx).edit().putString(K_REDEEMED_EMAIL, sealEmail(email)).putString(K_REDEEMED_FP, AccountRules.codeFingerprint(recovered)).apply()
        return Result.success(recovered)
    }

    /** Whether [code] is the one this phone got by email (redeem), not one the person typed in from their records. */
    fun redeemedHere(ctx: Context, code: String): Boolean =
        prefs(ctx).getString(K_REDEEMED_FP, null) == AccountRules.codeFingerprint(code)

    private fun <T> fail(message: String): Result<T> = Result.failure(IllegalStateException(message))

    /** What the app says while a restore by email waits out the server's safety delay. */
    const val RELEASE_WAIT_NOTE = "For your safety, restoring with your email takes 24 hours. We've emailed you; if this wasn't you, use the link to stop it."

    /** A restore by email is waiting until [releaseAt] (epoch ms); after that a new email code finishes it. */
    class ReleaseWait(val releaseAt: Long) : IllegalStateException(RELEASE_WAIT_NOTE)

    /**
     * When a restore by email for [emailInput] that this phone started can finish (epoch ms), or 0 when none is waiting.
     * Kept for a week after it's due, the time the server keeps it open.
     */
    fun pendingRelease(ctx: Context, emailInput: String, now: Long = System.currentTimeMillis()): Long {
        val p = prefs(ctx)
        val at = p.getLong(K_RELEASE_AT, 0L)
        if (at <= 0L || now > at + 7 * 24 * 3_600_000L) return 0L
        val email = readEmail(p, K_RELEASE_EMAIL) ?: return 0L
        return if (email == normalizeEmail(emailInput)) at else 0L
    }
}
