package com.holysteps.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The rules and the cryptography behind a HolySteps account, with no Android or Firebase in them so they can be tested.
 *
 * A zero-knowledge login, the same idea Bitwarden, 1Password and Proton use:
 *  - The person picks a username and password (plus a recovery email, which is separate: see [Recovery]).
 *  - On the phone the password goes through PBKDF2-SHA256 (600,000 rounds, OWASP 2023) with the username as salt and
 *    splits into two keys. One becomes the Firebase sign-in password ("hs1.…"), so Google and HolySteps only ever see a
 *    value that can't be turned back into the password. The other seals the person's recovery code.
 *  - The sealed recovery code is kept on our server for the signed-in owner. A new phone signs in, opens it with the
 *    password and restores the encrypted backup. We never hold anything that opens the data.
 *  - Forgot password: the recovery code proves who you are and sets a new password; nothing readable changes hands.
 */
object AccountRules {
    const val EMAIL_DOMAIN = "id.holysteps.org"   // never receives mail: Firebase needs an email-shaped name
    const val ITERATIONS = 600_000
    const val PASSWORD_MIN = 10
    const val PASSWORD_MAX = 128
    private val USERNAME = Regex("^[a-z0-9](?:[a-z0-9._-]{1,22})[a-z0-9]$")
    private val RESERVED = setOf("admin", "administrator", "holysteps", "support", "help", "root", "system", "official",
        "moderator", "staff", "team", "security", "billing", "privacy", "null", "undefined", "anonymous")
    // The most common passwords in breach lists that are 10 characters or longer.
    private val COMMON = setOf("1234567890", "0987654321", "qwertyuiop", "password12", "password123", "password1234",
        "1q2w3e4r5t", "1qaz2wsx3edc", "qwerty1234", "qwerty12345", "iloveyou12", "iloveyou123", "abcdefghij", "abc1234567",
        "1111111111", "0000000000", "1234512345", "princess12", "sunshine12", "football12", "jesuslovesme", "jesusislord",
        "blessed123", "godisgood1", "godisgood123", "faithfulgod", "holysteps1", "holysteps123", "letmein123", "welcome123")

    fun normalizeUsername(input: String): String = input.trim().lowercase(java.util.Locale.ROOT)

    /** Null when the username is fine, otherwise what to fix. */
    fun usernameProblem(input: String): String? {
        val u = normalizeUsername(input)
        return when {
            u.length < 3 -> "Use at least 3 characters."
            u.length > 24 -> "Use 24 characters or fewer."
            !USERNAME.matches(u) -> "Use letters, numbers, dots, dashes or underscores, starting and ending with a letter or number."
            u in RESERVED -> "That username isn't available."
            else -> null
        }
    }

    /** Null when the password is fine. Length over composition rules, as NIST SP 800-63B recommends. */
    fun passwordProblem(password: String, username: String): String? {
        val lower = password.lowercase(java.util.Locale.ROOT)
        val u = normalizeUsername(username)
        return when {
            password.length < PASSWORD_MIN -> "Use at least $PASSWORD_MIN characters. A short phrase is easiest to remember."
            password.length > PASSWORD_MAX -> "Use $PASSWORD_MAX characters or fewer."
            password.toSet().size < 4 -> "Use a mix of different characters."
            lower in COMMON -> "That password is too common. Try a short phrase only you would know."
            u.length >= 3 && lower.contains(u) -> "Don't include your username in your password."
            else -> null
        }
    }

    /** 0 to 4, for the strength bar. */
    fun strength(password: String): Int {
        if (password.isEmpty()) return 0
        val classes = listOf(Regex("[a-z]"), Regex("[A-Z]"), Regex("[0-9]"), Regex("[^A-Za-z0-9]")).count { it.containsMatchIn(password) }
        val score = when {
            password.length >= 20 -> 4
            password.length >= 14 -> 3
            password.length >= PASSWORD_MIN -> 2
            password.length >= 6 -> 1
            else -> 0
        } + if (classes >= 3) 1 else 0
        return score.coerceIn(0, 4)
    }

    fun email(username: String) = "${normalizeUsername(username)}@$EMAIL_DOMAIN"

    class Derived(val signInPassword: String, val wrapKey: ByteArray)

    /** Slow on purpose (about a second): run it off the main thread. */
    fun derive(username: String, password: String, iterations: Int = ITERATIONS): Derived {
        val salt = "HolySteps account v1|${normalizeUsername(username)}".toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, 512)
        val master = try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
        val auth = Vault.hmac(master.copyOfRange(0, 32), "holysteps-account-signin")
        val wrap = Vault.hmac(master.copyOfRange(32, 64), "holysteps-account-wrap")
        master.fill(0)
        val b64 = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(auth)
        return Derived("hs1.$b64", wrap)
    }

    private fun context(username: String) = "holysteps-account-v1:${normalizeUsername(username)}"

    fun sealCode(d: Derived, username: String, recoveryCode: String): ByteArray =
        Vault.seal(d.wrapKey, recoveryCode.toByteArray(Charsets.UTF_8), context(username))

    fun openCode(d: Derived, username: String, sealed: ByteArray): String? =
        Vault.open(d.wrapKey, sealed, context(username))?.toString(Charsets.UTF_8)?.let { Vault.normalizeRecoveryCode(it) }

    /** What proves the recovery code to the server for a password reset (the server keeps only its SHA-256). */
    fun resetProof(recoveryCode: String): String = Vault.hex(Vault.hmac(Vault.backupKeys(recoveryCode).key, "holysteps-account-reset"))

    fun codeFingerprint(recoveryCode: String): String = Vault.hex(Vault.sha256("holysteps-code|$recoveryCode".toByteArray(Charsets.UTF_8)))
}

/**
 * The account on this phone. HolySteps stays offline-first: everything lives and works on the phone, signed in or not,
 * online or not. Signing in is only needed once per phone; Firebase keeps the session after that, and the backup
 * catches up whenever there's a connection.
 */
object Account {
    data class Status(
        val username: String? = null,       // the account this phone belongs to, if any
        val signedIn: Boolean = false,      // Firebase has this account's session right now
        val needsPassword: Boolean = false, // the recovery code changed (backup turned off/on, or restored) and the account must be re-sealed
        val pendingUpload: Boolean = false, // the sealed key hasn't reached the server yet (offline); retried automatically
    ) {
        /** The account exists on this phone but its session ended (password changed on another phone, or signed out by us). */
        val sessionEnded get() = username != null && !signedIn
    }

    sealed interface SignIn {
        /** This phone already had this account's data. Nothing to restore. */
        data object Ready : SignIn
        /** The account's backup, ready to replace what's on this phone. */
        data class Restore(val snapshot: JSONObject, val createdAt: Long, val code: String) : SignIn
        /** Signed in, but the saved key couldn't be opened with this password. The recovery code finishes it. */
        data object NeedsRecoveryCode : SignIn
        /** Authentication succeeded; keep the existing phone data when an old backup cannot be read by this build. */
        data class LocalDataReady(val code: String) : SignIn
        data class Failed(val message: String) : SignIn
    }

    private const val PREFS = "hs_vault"            // excluded from backups, like the recovery code itself
    private const val K_UID = "acct_profile_uid"
    private const val K_USER = "acct_user"
    private const val K_EXISTING = "acct_existing"   // signed in to an account made before (not one made just now)
    private const val K_PENDING = "acct_pending"
    private const val K_CODE_FP = "acct_code_fp"
    private const val K_LOCAL_ENCRYPTION_CHOICE = "acct_local_encryption_choice"

    private val lock = Mutex()
    @Volatile private var memoryPending: String? = null
    private val _status = MutableStateFlow(Status())
    val status: StateFlow<Status> = _status.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)
    /** Username/password accounts are enabled; personal data remains encrypted on the phone. */
    private val auth: FirebaseAuth? get() = FirebaseGate.auth(com.holysteps.app.HolyStepsApp.instance)

    fun username(ctx: Context): String? = prefs(ctx).getString(K_USER, null)

    /** Signed in on this phone to an account that existed before (so setup's questions aren't asked again). */
    fun signedInToExisting(ctx: Context): Boolean = prefs(ctx).getBoolean(K_EXISTING, false)

    fun localEncryptionChoiceMade(ctx: Context): Boolean = prefs(ctx).getBoolean(K_LOCAL_ENCRYPTION_CHOICE, false)
    fun markLocalEncryptionChoiceMade(ctx: Context) { prefs(ctx).edit().putBoolean(K_LOCAL_ENCRYPTION_CHOICE, true).apply() }

    fun refresh(ctx: Context) {
        val p = prefs(ctx)
        val user = p.getString(K_USER, null)
        val current = auth?.currentUser
        val signedIn = user != null && current != null && !current.isAnonymous && current.email == AccountRules.email(user)
        val fp = p.getString(K_CODE_FP, null)
        val code = Backup.recoveryCode(ctx)
        _status.value = Status(
            username = user,
            signedIn = signedIn,
            needsPassword = signedIn && fp != null && (code == null || AccountRules.codeFingerprint(code) != fp),
            pendingUpload = p.getString(K_PENDING, null) != null || memoryPending != null,
        )
    }

    /** Called when the app starts and when the connection comes back: finishes anything that waited for the internet. */
    suspend fun sync(ctx: Context) {
        // Ask the server whether the account still exists. Without this a deleted or disabled account looked signed in
        // until its sign-in expired (up to an hour), and the screen offered nothing to clear it off the phone.
        // Only a definite "no such user" signs out; offline or any other error changes nothing.
        auth?.currentUser?.takeIf { !it.isAnonymous }?.let { u ->
            try { u.reload().await() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: FirebaseAuthInvalidUserException) { runCatching { auth?.signOut() } }
            catch (_: Exception) { }
        }
        refresh(ctx)
        if (_status.value.pendingUpload && _status.value.signedIn) uploadPending(ctx)
    }

    // ── Create ──────────────────────────────────────────────────────────────

    /**
     * Turns this phone's anonymous identity into an account, keeping the same ID, so plans, groups and consents stay.
     * [newCode] is used only if backup isn't on yet (the screen shows it first so it can be written down).
     */
    @Volatile private var ACCOUNTS_ENABLED = true
    const val NO_ACCOUNTS = "Username sign-in isn't available right now. Check your connection and try again."

    suspend fun create(ctx: Context, usernameInput: String, password: String, newCode: String?): Result<Unit> = lock.withLock {
        if (!ACCOUNTS_ENABLED) return@withLock fail(NO_ACCOUNTS)
        withContext(Dispatchers.IO) {
            val username = AccountRules.normalizeUsername(usernameInput)
            if (Account.username(ctx)?.let { it != username } == true)
                return@withContext fail("Sign out of the current profile before switching accounts.")
            AccountRules.usernameProblem(username)?.let { return@withContext fail(it) }
            AccountRules.passwordProblem(password, username)?.let { return@withContext fail(it) }
            if (!ConnectivityObserver.isOnlineNow(ctx)) return@withContext fail(OFFLINE)
            val user = auth?.currentUser ?: return@withContext fail("Couldn't reach HolySteps. Check your connection and try again.")
            if (!user.isAnonymous) return@withContext fail("This phone is already signed in to an account.")

            // Backup first: the account is how a new phone finds it.
            // Own backup: the account needs the recovery code (to seal it for a new phone), not a server backup, so an
            // existing code is used as it is and the person's own backup switch is left as they set it.
            val code = Backup.recoveryCode(ctx) ?: run {
                val c = newCode?.let { Vault.normalizeRecoveryCode(it) } ?: return@withContext fail("Turn on backup first.")
                Backup.turnOn(ctx, c).onFailure { return@withContext fail(it.message ?: "Backup failed. Try again.") }
                c
            }
            val d = withContext(Dispatchers.Default) { AccountRules.derive(username, password) }
            // Firebase's client-side anonymous linking can be blocked by "verify before changing email" even though
            // this is a synthetic username address that receives no mail. HolySteps' server performs this one trusted
            // transition with the Admin SDK, preserving the uid and therefore every plan, group and consent.
            val createBody = JSONObject().put("username", username).put("password", d.signInPassword)
            val created = Vault.request("POST", "/account/create", mapOf("Content-Type" to "application/json"), createBody.toString().toByteArray(Charsets.UTF_8))
            if (!created.ok) return@withContext fail(when (created.code) {
                409 -> "That username is taken. Try another."
                else -> serverProblem(created)
            })
            try {
                val signedIn = (auth ?: throw IllegalStateException(NO_ACCOUNTS)).signInWithEmailAndPassword(AccountRules.email(username), d.signInPassword).await().user
                    ?: return@withContext fail("The account was created, but sign-in didn't finish. Try signing in again.")
                if (signedIn.uid != user.uid) return@withContext fail("Couldn't keep this phone's account data. Contact support before trying again.")
                signedIn.getIdToken(true).await()             // the next requests carry the account's name
            } catch (e: Exception) {
                return@withContext fail(friendly(e))
            }
            remember(ctx, username, code, AccountRules.sealCode(d, username, code))
            uploadPending(ctx)                                // offline or failed: retried by sync()
            refresh(ctx)
            Backup.backUpNow(ctx, force = true)                // now authenticated: keep a local copy
            prefs(ctx).edit().putBoolean(K_EXISTING, false).apply(); AppTelemetry.signedIn(ctx, signup = true, method = "password")
            Result.success(Unit)
        }
    }

    // ── Sign in ─────────────────────────────────────────────────────────────

    /**
     * Runs just before this phone signs in to another account, while it is still the old one: the app takes the old
     * identity's row out of this week's league, which only that identity may do. Without it the same person showed
     * twice in the league (same name, two IDs) for the rest of the week.
     */
    @Volatile var beforeIdentityChange: (suspend () -> Unit)? = null

    private suspend fun leaveOldIdentity() {
        runCatching { kotlinx.coroutines.withTimeoutOrNull(5_000) { beforeIdentityChange?.invoke() } }
    }

    suspend fun signIn(ctx: Context, usernameInput: String, password: String): SignIn = lock.withLock {
        if (!ACCOUNTS_ENABLED) return@withLock SignIn.Failed(NO_ACCOUNTS)
        withContext(Dispatchers.IO) {
            val username = AccountRules.normalizeUsername(usernameInput)
            if (Account.username(ctx)?.let { it != username } == true)
                return@withContext SignIn.Failed("Sign out of the current profile before switching accounts.")
            if (AccountRules.usernameProblem(username) != null || password.isEmpty()) return@withContext SignIn.Failed(WRONG)
            if (!ConnectivityObserver.isOnlineNow(ctx)) return@withContext SignIn.Failed(OFFLINE)
            val d = withContext(Dispatchers.Default) { AccountRules.derive(username, password) }
            if (Account.username(ctx) == null && ctx.applicationContext.holyDataStore.data.first()[PrefKeys.ONBOARDING_DONE] == true)
                return@withContext SignIn.Failed("This phone has a local profile. Save and remove it before signing in.")
            leaveOldIdentity()
            signInWith(ctx, username, d)?.let { return@withContext SignIn.Failed(it) }
            prefs(ctx).edit().putBoolean(K_EXISTING, true).apply(); AppTelemetry.signedIn(ctx, signup = false, method = "password")
            val r = Vault.request("GET", "/account/key", emptyMap())
            val code = if (r.ok) runCatching { JSONObject(r.text()).getString("wrapped") }.getOrNull()
                ?.let { AccountRules.openCode(d, username, android.util.Base64.decode(it, android.util.Base64.NO_WRAP)) } else null
            if (code == null) {
                if (r.code != 404 && !r.ok) return@withContext SignIn.Failed(serverProblem(r))
                return@withContext SignIn.NeedsRecoveryCode
            }
            prefs(ctx).edit().putString(K_USER, username).putString(K_CODE_FP, AccountRules.codeFingerprint(code)).apply()
            refresh(ctx)
            afterSignIn(ctx, code)
        }
    }

    /** The saved key couldn't be opened (an old key, or none yet): the recovery code finishes signing in and re-seals it. */
    suspend fun finishWithRecoveryCode(ctx: Context, usernameInput: String, password: String, codeInput: String): SignIn = lock.withLock {
        withContext(Dispatchers.IO) {
            val username = AccountRules.normalizeUsername(usernameInput)
            val code = Vault.normalizeRecoveryCode(codeInput) ?: return@withContext SignIn.Failed(BAD_CODE)
            val current = auth?.currentUser
            if (current == null || current.isAnonymous || current.email != AccountRules.email(username)) return@withContext SignIn.Failed("Sign in again first.")
            val d = withContext(Dispatchers.Default) { AccountRules.derive(username, password) }
            // Is it really this account's code? Its backup answers to it (or the account has none).
            val fetched = auth?.currentUser?.let { PhoneProfiles.read(ctx, it.uid, code) } ?: Backup.fetch(code, username)
            if (fetched is Backup.Fetched.Failed && !fetched.message.startsWith("No backup found") &&
                !fetched.message.contains("newer HolySteps", ignoreCase = true)) return@withContext SignIn.Failed(fetched.message)
            remember(ctx, username, code, AccountRules.sealCode(d, username, code))
            uploadPending(ctx)
            refresh(ctx)
            when {
                Backup.recoveryCode(ctx) == code -> SignIn.Ready
                fetched is Backup.Fetched.Ok -> SignIn.Restore(fetched.snapshot, fetched.createdAt, code)
                fetched is Backup.Fetched.Failed && fetched.message.startsWith("No backup found") -> {
                    startBackupIfMissing(ctx.applicationContext, code)
                    SignIn.Ready
                }
                else -> SignIn.LocalDataReady(code) // Never replace a newer-format copy.
            }
        }
    }

    private suspend fun afterSignIn(ctx: Context, code: String): SignIn {
        // An existing device owns its entries. A legacy snapshot can be older.
        if (Backup.recoveryCode(ctx) == code) return SignIn.Ready
        val user = auth?.currentUser ?: return SignIn.Failed(WRONG)
        if (user.isAnonymous || user.email != username(ctx)?.let { AccountRules.email(it) }) return SignIn.Failed(WRONG)
        PhoneProfiles.read(ctx, user.uid, code)?.let { local ->
            if (auth?.currentUser?.uid != user.uid) return SignIn.Failed(WRONG)
            return when (local) {
                is Backup.Fetched.Ok -> SignIn.Restore(local.snapshot, local.createdAt, code)
                is Backup.Fetched.Failed -> SignIn.Failed(local.message)
            }
        }
        val web = Vault.openWebVault(code)?.takeIf { WebBackupMerge.isWeb(it) }
        return when (val f = Backup.fetch(code, prefs(ctx).getString(K_USER, null))) {
            is Backup.Fetched.Ok -> {
                // Backup.restore replaces phone-only state. Put the web model into the same restore transaction so
                // browser prayers/journal/setup data are merged after that replacement, not wiped by it.
                web?.let { f.snapshot.put("webMerge", it) }
                SignIn.Restore(f.snapshot, f.createdAt, code)
            }
            is Backup.Fetched.Failed -> if (f.message.startsWith("No backup found")) {
                // A web-created account has its recovery key before it has a phone backup. Keep the
                // signed-in phone moving into the app and initialize its backup automatically.
                web?.let { mergeWebVault(ctx, it) }
                startBackupIfMissing(ctx.applicationContext, code)
                SignIn.Ready
            } else if (f.message.contains("newer HolySteps", ignoreCase = true)) {
                // This is a backup-format mismatch, not an authentication failure. The local account and its data
                // are still usable, so do not send the person back through account creation.
                if (localEncryptionChoiceMade(ctx)) SignIn.Ready else SignIn.LocalDataReady(code)
            } else SignIn.Failed(f.message)
        }
    }

    /** Decrypt and merge the browser vault. Missing/temporarily unavailable web data must not block sign-in. */
    internal fun ownsCode(ctx: Context, code: String) =
        prefs(ctx).getString(K_CODE_FP, null) == AccountRules.codeFingerprint(code)

    internal suspend fun mergeWebVault(ctx: Context, web: JSONObject) = withContext(Dispatchers.IO) {
        ctx.applicationContext.holyDataStore.edit { p ->
            val cur = WebBackupMerge.Store(p[PrefKeys.USER_NAME] ?: "", p[PrefKeys.STEP_GOAL], p[PrefKeys.PRAYER_REQUESTS] ?: "",
                p[PrefKeys.JOURNAL_ENTRIES] ?: "", p[PrefKeys.STEP_HISTORY] ?: "")
            val r = WebBackupMerge.merge(cur, web, System.currentTimeMillis()).store
            if (r.name.isNotBlank()) p[PrefKeys.USER_NAME] = r.name
            r.stepGoal?.let { p[PrefKeys.STEP_GOAL] = it }
            p[PrefKeys.PRAYER_REQUESTS] = r.prayers
            p[PrefKeys.JOURNAL_ENTRIES] = r.journal
            p[PrefKeys.STEP_HISTORY] = r.steps
        }
    }

    private val backupWork = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + Dispatchers.IO)

    private fun startBackupIfMissing(app: Context, code: String) {
        backupWork.launch {
            lock.withLock {
                if (status.value.signedIn && ownsCode(app, code) && Backup.recoveryCode(app) == null) {
                    Backup.turnOn(app, code)
                    refresh(app)
                }
            }
        }
    }

    suspend fun resetPassword(ctx: Context, usernameInput: String, codeInput: String, newPassword: String): SignIn = lock.withLock {
        withContext(Dispatchers.IO) {
            val username = AccountRules.normalizeUsername(usernameInput)
            if (Account.username(ctx)?.let { it != username } == true)
                return@withContext SignIn.Failed("Sign out of the current profile before switching accounts.")
            AccountRules.usernameProblem(username)?.let { return@withContext SignIn.Failed("Check your username.") }
            if (Account.username(ctx) == null && ctx.applicationContext.holyDataStore.data.first()[PrefKeys.ONBOARDING_DONE] == true)
                return@withContext SignIn.Failed("This phone has a local profile. Save and remove it before signing in.")
            val code = Vault.normalizeRecoveryCode(codeInput) ?: return@withContext SignIn.Failed(BAD_CODE)
            AccountRules.passwordProblem(newPassword, username)?.let { return@withContext SignIn.Failed(it) }
            if (!ConnectivityObserver.isOnlineNow(ctx)) return@withContext SignIn.Failed(OFFLINE)
            if (auth?.currentUser == null) return@withContext SignIn.Failed(NO_ACCOUNTS)
            val d = withContext(Dispatchers.Default) { AccountRules.derive(username, newPassword) }
            val body = JSONObject().put("username", username).put("reset", AccountRules.resetProof(code)).put("password", d.signInPassword)
            val r = Vault.request("POST", "/account/reset", mapOf("Content-Type" to "application/json"), body.toString().toByteArray(Charsets.UTF_8))
            if (!r.ok) return@withContext SignIn.Failed(when (r.code) {
                404 -> "That username and recovery code don't match. Check both and try again."
                400 -> "Check your username and recovery code, then try again."
                else -> serverProblem(r)
            })
            leaveOldIdentity()
            signInWith(ctx, username, d)?.let { return@withContext SignIn.Failed(it) }
            // Signed in with the recovery code, either kept by the person or sent to their email.
            prefs(ctx).edit().putBoolean(K_EXISTING, true).apply(); AppTelemetry.signedIn(ctx, signup = false, method = if (Recovery.redeemedHere(ctx, code)) "email-code" else "restore")
            remember(ctx, username, code, AccountRules.sealCode(d, username, code))
            uploadPending(ctx)
            refresh(ctx)
            afterSignIn(ctx, code)
        }
    }

    // ── Signed in ───────────────────────────────────────────────────────────

    suspend fun changePassword(ctx: Context, oldPassword: String, newPassword: String): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            val username = username(ctx) ?: return@withContext fail("You're not signed in.")
            val user = auth?.currentUser?.takeIf { !it.isAnonymous } ?: return@withContext fail("Sign in again first.")
            AccountRules.passwordProblem(newPassword, username)?.let { return@withContext fail(it) }
            if (newPassword == oldPassword) return@withContext fail("Choose a password you haven't used here.")
            if (!ConnectivityObserver.isOnlineNow(ctx)) return@withContext fail(OFFLINE)
            val code = Backup.recoveryCode(ctx) ?: return@withContext fail("Turn backup on again first.")
            val old = withContext(Dispatchers.Default) { AccountRules.derive(username, oldPassword) }
            val new = withContext(Dispatchers.Default) { AccountRules.derive(username, newPassword) }
            try {
                user.reauthenticate(EmailAuthProvider.getCredential(AccountRules.email(username), old.signInPassword)).await()
                user.updatePassword(new.signInPassword).await()   // other phones are signed out and need the new password
                user.getIdToken(true).await()
            } catch (e: Exception) {
                return@withContext fail(if (e is FirebaseAuthInvalidCredentialsException) "Your current password isn't right." else friendly(e))
            }
            remember(ctx, username, code, AccountRules.sealCode(new, username, code))
            uploadPending(ctx)
            refresh(ctx)
            Result.success(Unit)
        }
    }

    /** After the recovery code changed (backup turned off and on, or a different backup restored): re-seals the new code. */
    suspend fun reseal(ctx: Context, password: String): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            val username = username(ctx) ?: return@withContext fail("You're not signed in.")
            val user = auth?.currentUser?.takeIf { !it.isAnonymous } ?: return@withContext fail("Sign in again first.")
            val code = Backup.recoveryCode(ctx) ?: return@withContext fail("Turn backup on first.")
            if (!ConnectivityObserver.isOnlineNow(ctx)) return@withContext fail(OFFLINE)
            val d = withContext(Dispatchers.Default) { AccountRules.derive(username, password) }
            try { user.reauthenticate(EmailAuthProvider.getCredential(AccountRules.email(username), d.signInPassword)).await() }
            catch (e: Exception) { return@withContext fail(if (e is FirebaseAuthInvalidCredentialsException) "That password isn't right." else friendly(e)) }
            remember(ctx, username, code, AccountRules.sealCode(d, username, code))
            uploadPending(ctx)
            refresh(ctx)
            Result.success(Unit)
        }
    }

    suspend fun saveAndSignOut(ctx: Context): Result<Unit> = lock.withLock {
        withContext(Dispatchers.IO) {
            runCatching {
                val user = auth?.currentUser ?: error("Sign in again before switching.")
                check(!user.isAnonymous && user.email == username(ctx)?.let { AccountRules.email(it) })
                val code = Backup.recoveryCode(ctx) ?: error("Enable backup before switching accounts.")
                check(ownsCode(ctx, code)) { "Confirm your password before switching accounts." }
                check(uploadPending(ctx)) { "Connect to finish saving your account key first." }
                Backup.backUpNow(ctx).getOrThrow()
                check(auth?.currentUser?.uid == user.uid && ownsCode(ctx, code))
                PhoneProfiles.stage(ctx, user.uid, code, OwnBackup.privateFile(ctx).readBytes(),
                    ctx.applicationContext.holyDataStore.data.first()[PrefKeys.LEGAL_ACCEPTED_VERSION])
                runCatching { auth?.signOut() }
                runCatching { ctx.getSystemService(android.app.NotificationManager::class.java)?.cancelAll() }
                ScriptureWidget.clearPersonalArt(ctx)
                android.os.Process.killProcess(android.os.Process.myPid())
            }
        }
    }

    /** Teen Mode has no account (TeenMode.signOutForTeenMode): forget the account on this phone, keep everything else. */
    fun forgetForTeenMode(ctx: Context) {
        prefs(ctx).edit().remove(K_USER).remove(K_PENDING).remove(K_CODE_FP).remove(K_EXISTING).apply()
        memoryPending = null
        refresh(ctx)
    }

    fun signOutAndErase(ctx: Context) {
        AccountActivityCounts.end()
        runCatching { auth?.signOut() }
        memoryPending = null
        AccountPass.forget(ctx)
        PhoneProfiles.stageRemoval(ctx)
        ScriptureWidget.clearPersonalArt(ctx)
        android.os.Process.killProcess(android.os.Process.myPid())
    }

    // ── Internals ───────────────────────────────────────────────────────────

    private fun remember(ctx: Context, username: String, code: String, sealed: ByteArray) {
        val pending = JSONObject()
            .put("wrapped", android.util.Base64.encodeToString(sealed, android.util.Base64.NO_WRAP))
            .put("reset", AccountRules.resetProof(code))
        prefs(ctx).edit()
            .putString(K_USER, username)
            .putString(K_UID, auth?.currentUser?.uid)
            .putString(K_CODE_FP, AccountRules.codeFingerprint(code))
            // Sealed with this phone's Keystore: the reset proof inside could reset the password.
            .putString(K_PENDING, Vault.wrap(pending.toString()))
            .apply()
        memoryPending = pending.toString()   // in case this phone's Keystore can't seal it
    }

    private fun uploadPending(ctx: Context): Boolean {
        val owner = username(ctx) ?: return false
        val pending = prefs(ctx).getString(K_PENDING, null)?.let { Vault.unwrap(it) } ?: memoryPending ?: return true
        val r = Vault.request("PUT", "/account/key", mapOf("Content-Type" to "application/json"), pending.toByteArray(Charsets.UTF_8), owner = owner)
        if (r.ok && owner == username(ctx)) { prefs(ctx).edit().remove(K_PENDING).apply(); memoryPending = null }
        return r.ok
    }

    /** Null on success, otherwise what to show. */
    private suspend fun signInWith(ctx: Context, username: String, d: AccountRules.Derived): String? = try {
        (auth ?: throw IllegalStateException(NO_ACCOUNTS)).signInWithEmailAndPassword(AccountRules.email(username), d.signInPassword).await()
        auth?.currentUser?.getIdToken(true)?.await()
        val p = prefs(ctx)
        val uid = requireNotNull(auth?.currentUser?.uid)
        if (p.getString(K_UID, null)?.let { it != uid } == true) {
            auth?.signOut()
            error("Sign in to the original profile first.")
        }
        val edit = p.edit().putString(K_UID, uid)
        if (p.getString(K_USER, null) != username) {
            memoryPending = null
            edit.remove(K_PENDING).remove(K_CODE_FP)
            AccountPass.forget(ctx)
        }
        edit.putString(K_USER, username).apply()
        AccountActivityCounts.foreground(ctx)
        null
    } catch (e: Exception) {
        when {
            e is FirebaseAuthInvalidUserException && e.errorCode == "ERROR_USER_DISABLED" ->
                "This account has been turned off. Contact support@holysteps.org."
            e is FirebaseAuthInvalidCredentialsException || e is FirebaseAuthInvalidUserException -> WRONG
            else -> friendly(e)
        }
    }

    /** What to show for a failed call to our server, never a bare "something went wrong". */
    private fun serverProblem(r: Vault.HttpResult): String = when (r.code) {
        0 -> "Couldn't reach HolySteps. Check your connection and try again."
        401 -> "Your sign-in didn't go through. Check your connection and sign in again."
        403 -> "Your sign-in didn't finish. Sign in again."
        429 -> "Too many tries from this network. Wait a few minutes and try again."
        in 500..599 -> "HolySteps is having trouble right now (${r.code}). Try again in a few minutes."
        else -> r.error()
    }

    private fun friendly(e: Exception): String = when {
        e is FirebaseNetworkException -> OFFLINE
        e is FirebaseTooManyRequestsException -> "Too many tries from this network. Wait a few minutes and try again."
        e is com.google.firebase.auth.FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
            "Signing in is turned off on our side right now. Try again later or contact support@holysteps.org."
        e is com.google.firebase.auth.FirebaseAuthException -> "That didn't go through (${e.errorCode.removePrefix("ERROR_").lowercase().replace('_', ' ')}). Try again in a moment."
        else -> "That didn't go through: ${e.message?.take(120) ?: "unknown problem"}. Try again in a moment."
    }

    private fun <T> fail(message: String): Result<T> = Result.failure(IllegalStateException(message))

    const val OFFLINE = "You're offline. Everything on this phone still works; connect to the internet to do this."
    const val WRONG = "That username or password isn't right."
    const val BAD_CODE = "That isn't a complete recovery code. It has 24 letters and numbers. Dashes and spaces are optional."
    /** Shown under every field where a recovery code is typed. */
    const val CODE_HINT = "No need to type the dashes. Just enter the letters and numbers."
}
