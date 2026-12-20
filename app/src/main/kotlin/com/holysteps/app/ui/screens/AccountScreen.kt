package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.AutofillNode
import androidx.compose.ui.autofill.AutofillType
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalAutofill
import androidx.compose.ui.platform.LocalAutofillTree
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Account
import com.holysteps.app.data.AccountRules
import com.holysteps.app.data.Backup
import com.holysteps.app.data.ConnectivityObserver
import com.holysteps.app.data.Recovery
import com.holysteps.app.data.Vault
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyMark
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/**
 * Your HolySteps account: a username and password that bring everything back on a new phone, while HolySteps
 * still can't read any of it (see [AccountRules]). The app works fully without one, and offline with one.
 */
private val Green = androidx.compose.ui.graphics.Color(0xFFE2BE76)   // one accent: gold (was green)
private val Red = androidx.compose.ui.graphics.Color(0xFFEF4444)
private val Gold = androidx.compose.ui.graphics.Color(0xFFFBBF24)
private const val AGREE_TEXT = "I understand that if I lose both my password and my recovery code, nobody can bring my data back, not even HolySteps."

@Composable
fun AccountScreen(onBack: () -> Unit, startWithSignIn: Boolean = false) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { Account.sync(context); Backup.refresh(context) }
    val status by Account.status.collectAsState()
    val online by remember { ConnectivityObserver.observe(context) }.collectAsState(initial = ConnectivityObserver.isOnlineNow(context))
    var mode by rememberSaveable { mutableStateOf(if (startWithSignIn && !Account.status.value.signedIn) "signin" else "home") }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("👤 ACCOUNT", "Your HolySteps account", PurpleLight) {
            if (mode == "home" || mode == "signedin") onBack() else mode = "home"
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().navigationBarsPadding().padding(bottom = 32.dp)) {
            if (!online) OfflineNote()
            // The flows come before "signed in": they sign in part-way through, and showing the signed-in card then used
            // to throw the flow away mid-way (its work was cancelled), so a sign-in never offered to bring the backup
            // back and a new account never reached its next step.
            when {
                mode == "signin" -> SignInFlow(prefill = status.username.orEmpty(), onForgot = { mode = "forgot" }, onFinished = { mode = "home" })
                mode == "forgot" -> ForgotFlow(prefill = status.username.orEmpty(), onReady = { mode = "home" })
                mode == "create" -> CreateForm(onDone = { mode = "home" })
                status.signedIn -> SignedIn(status)
                else -> Intro(status, onCreate = { mode = "create" }, onSignIn = { mode = "signin" })
            }
        }
    }
}

// ── Not signed in ───────────────────────────────────────────────────────────

@Composable
private fun Intro(status: Account.Status, onCreate: () -> Unit, onSignIn: () -> Unit) {
    if (status.sessionEnded) {
        val context = LocalContext.current
        var removing by remember { mutableStateOf(false) }
        CareCard(tint = Gold) {
            CareTitle("Sign in again")
            Text("You were signed out of ${status.username}, maybe because the password changed on another phone or the account was deleted. Everything on this phone is still here; sign in to keep it backed up.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            CarePill("Sign in", PurpleLight, Modifier.fillMaxWidth(), filled = true, onClick = onSignIn)
            Spacer(Modifier.height(8.dp))
            // Without this a phone signed out from elsewhere (or whose account is gone) had no way to clear the old account.
            CarePill("Remove ${status.username}'s data from this phone", Red, Modifier.fillMaxWidth()) { removing = true }
        }
        Spacer(Modifier.height(12.dp))
        if (removing) AlertDialog(
            onDismissRequest = { removing = false },
            title = { Text("Remove it from this phone?") },
            text = {
                Text("Everything HolySteps keeps on this phone is erased and the app closes. Anything not in your last backup can't be brought back, because you're signed out and this phone can't back up now.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            },
            confirmButton = { TextButton(onClick = { Account.signOutAndErase(context) }) { Text("Remove", color = Red) } },
            dismissButton = { TextButton(onClick = { removing = false }) { Text("Cancel") } },
        )
    }
    CareCard(tint = PurpleLight) {
        CareTitle("One login, your data still private")
        Spacer(Modifier.height(6.dp))
        CareBullets(listOf(
            "Sign in on any phone and everything comes back: streaks, journals, prayers, walks, plans and groups.",
            "A username, a password and a recovery email. No phone number or real name needed.",
            "Your password never leaves your phone. It locks your data before anything is sent, so we can't read it, and neither can Google or anyone else.",
            "Your recovery email lets HolySteps keep a sealed copy of your recovery code, used only to help you get back in.",
            "Works offline. Sign in once and HolySteps keeps working with no internet; your backup catches up when you're back online.",
        ), "✓", PurpleLight)
        Spacer(Modifier.height(12.dp))
        CarePill("Create an account", PurpleLight, Modifier.fillMaxWidth(), filled = true, onClick = onCreate)
        Spacer(Modifier.height(8.dp))
        CarePill("I have an account: sign in", PurpleLight, Modifier.fillMaxWidth(), onClick = onSignIn)
    }
    Spacer(Modifier.height(12.dp))
    Text("An account is optional. Without one, HolySteps keeps everything on this phone only.",
        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp))
}

@Composable
private fun CreateForm(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf<String?>(null) }
    val userProblem = username.takeIf { it.isNotBlank() }?.let { AccountRules.usernameProblem(it) }
    val passProblem = password.takeIf { it.isNotEmpty() }?.let { AccountRules.passwordProblem(it, username) }
    // No email is asked for (1.4.392, as on iPhone): recovery email has ended, and the server keeps no email.
    val ready = username.isNotBlank() && userProblem == null && password.isNotEmpty() && passProblem == null && password == confirm && agreed

    fun submit(code: String?) {
        busy = true; error = ""
        scope.launch {
            Account.create(context, username, password, code).onFailure { error = it.message ?: "Something went wrong. Try again." }
            busy = false
            if (error.isEmpty()) { password = ""; confirm = ""; onDone() }
        }
    }

    newCode?.let { c ->
        NewCodeDialog(c, confirmLabel = "I saved it, create my account", onCancel = { newCode = null }) { newCode = null; submit(c) }
    }

    CareCard {
        CareTitle("Create your account")
        Spacer(Modifier.height(10.dp))
        UsernameField(username, { username = it; error = "" }, userProblem, newAccount = true)
        Spacer(Modifier.height(8.dp))
        PasswordField(password, { password = it; error = "" }, "Password", passProblem, newPassword = true)
        StrengthBar(AccountRules.strength(password))
        Spacer(Modifier.height(8.dp))
        PasswordField(confirm, { confirm = it; error = "" }, "Type it again",
            if (confirm.isNotEmpty() && confirm != password) "The passwords don't match." else null, newPassword = true, last = true)
        Spacer(Modifier.height(10.dp))
        Text("Choose a password you'll remember. We can't see it or send it to you. If you forget it, your recovery code lets you set a new one.",
            color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Checkbox(agreed, { agreed = it })
            Text(AGREE_TEXT, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.height(10.dp))
        CarePill(if (busy) "Creating your account…" else "Create account", PurpleLight, Modifier.fillMaxWidth(), filled = ready && !busy) {
            if (busy) return@CarePill
            if (!ready) {
                // Say exactly what's missing instead of doing nothing.
                error = when {
                    username.isBlank() -> "Choose a username."
                    userProblem != null -> userProblem
                    password.isEmpty() -> "Choose a password."
                    passProblem != null -> passProblem
                    confirm != password -> "Type the same password again to confirm it."
                    else -> "Tick the box to confirm you understand how recovery works."
                }
                return@CarePill
            }
            // Backup holds the data the account brings back. If it's off, show the new recovery code first.
            if (Backup.recoveryCode(context) == null) newCode = Vault.newRecoveryCode() else submit(null)
        }
        ErrorText(error)
        Text("By creating an account you agree to the Terms of Service and Privacy Policy. We keep your username and the locked data your phone sends. ${Recovery.PRIVACY_NOTE}",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Sign in, then whatever the account needs: restore its backup, keep this phone's data, or finish with the recovery code. */
@Composable
private fun SignInFlow(prefill: String, onForgot: () -> Unit, onFinished: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(prefill) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Account.SignIn?>(null) }

    when (val r = result) {
        is Account.SignIn.Restore -> { RestoreStep(r); return }
        is Account.SignIn.NoBackup -> { AdoptStep(r.code, onDone = onFinished); return }
        is Account.SignIn.LocalDataReady -> { LocalDataStep(r.code, onDone = onFinished); return }
        Account.SignIn.Ready -> { LaunchedEffect(Unit) { onFinished() }; return }
        Account.SignIn.NeedsRecoveryCode -> {
            RecoveryCodeStep(onSubmit = { code -> Account.finishWithRecoveryCode(context, username, password, code) }) { result = it }
            return
        }
        else -> Unit
    }

    CareCard {
        CareTitle("Sign in")
        Spacer(Modifier.height(10.dp))
        UsernameField(username, { username = it; error = "" }, null, newAccount = false)
        Spacer(Modifier.height(8.dp))
        PasswordField(password, { password = it; error = "" }, "Password", null, newPassword = false, last = true)
        Spacer(Modifier.height(12.dp))
        CarePill(if (busy) "Signing in…" else "Sign in", PurpleLight, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy) return@CarePill
            if (username.isBlank() || password.isEmpty()) { error = "Enter your username and password."; return@CarePill }
            busy = true; error = ""
            scope.launch {
                when (val r = Account.signIn(context, username, password)) {
                    is Account.SignIn.Failed -> error = r.message
                    else -> result = r
                }
                busy = false
            }
        }
        ErrorText(error)
        TextButton(onClick = onForgot, modifier = Modifier.padding(top = 4.dp)) { Text("Forgot password?", color = PurpleLight, fontSize = 13.sp) }
    }
}

/**
 * Sign-in succeeded, but the backup made by a newer app cannot be opened by this Play build. Keep the local account
 * usable. Encryption is optional: turning it on creates the phone's recovery-protected backup and shows the code;
 * Not now records the choice and goes straight to the existing Home data.
 */
@Composable
private fun LocalDataStep(code: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var shownCode by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }

    CareCard(tint = Green) {
        CareTitle("Your account is signed in")
        if (shownCode == null) {
            Text("Your existing HolySteps data is still on this phone. This older app could not open the newer backup, so nothing was replaced.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            Text("You can turn on an encrypted backup now, or continue with the data already here.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(12.dp))
            CarePill(if (busy) "Turning on encryption…" else "Turn on encryption", Green, Modifier.fillMaxWidth(), filled = !busy) {
                if (busy) return@CarePill
                busy = true; error = ""
                scope.launch {
                    Backup.turnOn(context, code).fold(
                        onSuccess = { shownCode = Vault.grouped(Vault.normalizeRecoveryCode(code) ?: code) },
                        onFailure = { error = it.message ?: "Encryption couldn't be turned on. Try again." }
                    )
                    busy = false
                }
            }
            Spacer(Modifier.height(6.dp))
            TextButton(enabled = !busy, onClick = {
                Account.markLocalEncryptionChoiceMade(context)
                onDone()
            }, modifier = Modifier.fillMaxWidth()) { Text("Not now — continue to Home", color = TextMuted) }
        } else {
            Text("Save this recovery code. You need it to restore your encrypted backup on a new phone.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(shownCode!!, color = TextPrimary, fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                Checkbox(checked = saved, onCheckedChange = { saved = it })
                Text("I saved my recovery code", color = TextSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
            CarePill("Continue to Home", Green, Modifier.fillMaxWidth(), filled = saved) {
                if (!saved) return@CarePill
                Account.markLocalEncryptionChoiceMade(context)
                onDone()
            }
        }
        if (error.isNotBlank()) ErrorText(error)
    }
}

@Composable
private fun ForgotFlow(prefill: String, onReady: (() -> Unit)? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var username by rememberSaveable { mutableStateOf(prefill) }
    var code by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<Account.SignIn?>(null) }
    var lostCode by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf("") }

    if (lostCode) RecoveryRestoreDialog(onDismiss = { lostCode = false }, onRecovered = { rec ->
        lostCode = false; code = Vault.grouped(rec); error = ""
        info = "We filled in your recovery code. Now choose a new password."
    })

    when (val r = result) {
        is Account.SignIn.Restore -> { RestoreStep(r); return }
        is Account.SignIn.NoBackup -> { AdoptStep(r.code, onDone = onReady); return }
        else -> Unit
    }
    val passProblem = password.takeIf { it.isNotEmpty() }?.let { AccountRules.passwordProblem(it, username) }

    CareCard {
        CareTitle("Set a new password")
        Text("Enter your username and the 24-character recovery code you saved when you made your account. It proves the account is yours, sets a new password and brings your backup back, even on a new phone.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        UsernameField(username, { username = it; error = "" }, null, newAccount = false)
        Spacer(Modifier.height(8.dp))
        CodeField(code) { code = it; error = ""; info = "" }
        if (info.isNotBlank()) Text(info, color = Green, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        PasswordField(password, { password = it; error = "" }, "New password", passProblem, newPassword = true)
        StrengthBar(AccountRules.strength(password))
        Spacer(Modifier.height(8.dp))
        PasswordField(confirm, { confirm = it; error = "" }, "Type it again",
            if (confirm.isNotEmpty() && confirm != password) "The passwords don't match." else null, newPassword = true, last = true)
        Spacer(Modifier.height(12.dp))
        val ready = username.isNotBlank() && code.isNotBlank() && password.isNotEmpty() && passProblem == null && password == confirm
        CarePill(if (busy) "Setting your new password…" else "Set new password and sign in", PurpleLight, Modifier.fillMaxWidth(), filled = ready && !busy) {
            if (busy) return@CarePill
            if (!ready) {
                error = when {
                    username.isBlank() -> "Enter your username."
                    code.isBlank() -> "Enter your recovery code."
                    password.isEmpty() -> "Choose a new password."
                    passProblem != null -> passProblem
                    else -> "Type the same password again to confirm it."
                }
                return@CarePill
            }
            busy = true; error = ""
            scope.launch {
                when (val r = Account.resetPassword(context, username, code, password)) {
                    is Account.SignIn.Failed -> error = r.message
                    Account.SignIn.Ready -> { result = r; onReady?.invoke() }
                    else -> result = r
                }
                busy = false
            }
        }
        ErrorText(error)
        TextButton(onClick = { if (!busy) lostCode = true }, modifier = Modifier.padding(top = 4.dp)) {
            Text("I lost my recovery code too", color = PurpleLight, fontSize = 13.sp)
        }
        Text("Your recovery email can send it back to you. A phone that's still signed in also shows it in Backup & restore.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun RestoreStep(r: Account.SignIn.Restore) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var done by remember { mutableStateOf(false) }
    CareCard(tint = Green) {
        CareTitle("Signed in")
        if (done) {
            Text("Restored. HolySteps will restart now.", color = TextPrimary, fontSize = 14.sp)
            LaunchedEffect(Unit) { kotlinx.coroutines.delay(900); restartApp(context) }
            return@CareCard
        }
        Text("Your account's backup is from ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(r.createdAt))}.",
            color = TextPrimary, fontSize = 14.sp)
        Text("Bringing it back replaces what's on this phone now.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(12.dp))
        CarePill(if (busy) "Restoring…" else "Bring back my data", Green, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy) return@CarePill
            busy = true
            scope.launch {
                runCatching { Backup.restore(context, r.snapshot, r.code) }
                    .onSuccess { done = true }
                    .onFailure { error = "Restoring failed. Try again."; busy = false }
            }
        }
        ErrorText(error)
    }
}

/** Signed in to an account with no backup yet: this phone's data becomes its backup by itself (no button), then every
 *  hour. It never blocks: the person can go on while it finishes, and a problem shows with "Try again". */
@Composable
private fun AdoptStep(code: String, onDone: (() -> Unit)? = null) {
    val context = LocalContext.current
    var outcome by remember { mutableStateOf<Result<Unit>?>(null) }
    var attempt by remember { mutableStateOf(0) }
    LaunchedEffect(code, attempt) {
        outcome = null
        val r = Account.adoptThisPhone(context.applicationContext, code)
        outcome = r
        if (r.isSuccess) onDone?.invoke()
    }
    CareCard(tint = Green) {
        CareTitle("Signed in")
        val o = outcome
        when {
            o == null -> {
                Text("Backing up this phone…", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("You can keep using HolySteps: it finishes by itself.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(top = 4.dp))
            }
            o.isSuccess -> Text("Backup is on. HolySteps saves it on this phone and in your own cloud every hour.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            else -> {
                ErrorText(o.exceptionOrNull()?.message ?: "Backup failed. Try again.")
                Spacer(Modifier.height(8.dp))
                CarePill("Try again", Green, Modifier.fillMaxWidth(), filled = true) { attempt++ }
                Text("HolySteps also tries again by itself every hour.", color = TextMuted, fontSize = 12.sp,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (onDone != null && o?.isSuccess != true) {
            TextButton(onClick = onDone, modifier = Modifier.padding(top = 4.dp)) { Text("Continue", color = Green, fontSize = 13.sp) }
        }
        // No backup under this account's code, but the person may have one under another code (backup turned off and
        // on again on the old phone): their recovery email or that code brings it back over this phone's data.
        var restoring by remember { mutableStateOf(false) }
        if (restoring) RestoreDialog(onDismiss = { restoring = false })
        TextButton(onClick = { restoring = true }, modifier = Modifier.padding(top = 2.dp)) {
            Text("Had a backup before? Restore it", color = Green, fontSize = 13.sp)
        }
    }
}

@Composable
private fun RecoveryCodeStep(onSubmit: suspend (String) -> Account.SignIn, onResult: (Account.SignIn) -> Unit) {
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var lostCode by remember { mutableStateOf(false) }
    if (lostCode) RecoveryRestoreDialog(onDismiss = { lostCode = false }, onRecovered = { rec -> lostCode = false; code = Vault.grouped(rec); error = "" })
    CareCard(tint = Gold) {
        CareTitle("One more step")
        Text("Your account needs your recovery code once to finish. This happens when the code changed after your account was set up.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(10.dp))
        CodeField(code) { code = it; error = "" }
        Spacer(Modifier.height(12.dp))
        CarePill(if (busy) "Checking…" else "Continue", PurpleLight, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy) return@CarePill
            if (code.isBlank()) { error = "Enter your recovery code."; return@CarePill }
            busy = true; error = ""
            scope.launch {
                when (val r = onSubmit(code)) {
                    is Account.SignIn.Failed -> error = r.message
                    else -> onResult(r)
                }
                busy = false
            }
        }
        ErrorText(error)
        TextButton(onClick = { if (!busy) lostCode = true }, modifier = Modifier.padding(top = 4.dp)) {
            Text("I lost my recovery code", color = PurpleLight, fontSize = 13.sp)
        }
    }
}

// ── Signed in ───────────────────────────────────────────────────────────────

@Composable
private fun SignedIn(status: Account.Status) {
    val backup by Backup.status.collectAsState()
    var changing by remember { mutableStateOf(false) }
    var signingOut by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    CareCard(tint = PurpleLight) {
        Text("Signed in as", color = TextMuted, fontSize = 12.sp)
        Text(status.username.orEmpty(), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(when {
            backup.running -> "Backing up…"
            backup.lastAt > 0 -> "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(backup.lastAt))}"
            else -> "Not backed up yet."
        }, color = TextSecondary, fontSize = 13.sp)
        if (status.pendingUpload) Text("Finishing account setup when you're back online.", color = Gold, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text("Everything works on this phone with or without internet. Your data is locked with your password before it leaves the phone.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
    }

    if (status.needsPassword) {
        Spacer(Modifier.height(12.dp))
        ResealCard()
    }
    // Until a recovery email is added and verified: a gentle reminder (with "Add email" for accounts made before it).
    Spacer(Modifier.height(12.dp))
    RecoveryCard(compact = true)

    Spacer(Modifier.height(12.dp))
    Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CarePill("Change password", PurpleLight, Modifier.fillMaxWidth()) { changing = true }
        CarePill("Sign out of this phone", Red, Modifier.fillMaxWidth()) { signingOut = true }
    }
    if (message.isNotBlank()) Text(message, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))

    if (changing) ChangePasswordDialog(status.username.orEmpty(), onDismiss = { changing = false }) { changing = false; message = "Password changed. Other phones will ask for the new one." }
    if (signingOut) SignOutDialog(onDismiss = { signingOut = false })
}

@Composable
private fun ResealCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    CareCard(tint = Gold) {
        CareTitle("Confirm your password")
        Text("Your recovery code changed. Enter your password so a new phone can still find your backup.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(8.dp))
        PasswordField(password, { password = it; error = "" }, "Password", null, newPassword = false, last = true)
        Spacer(Modifier.height(10.dp))
        CarePill(if (busy) "Saving…" else "Confirm", PurpleLight, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy || password.isEmpty()) return@CarePill
            busy = true; error = ""
            scope.launch { Account.reseal(context, password).onFailure { error = it.message ?: "Try again." }; busy = false; password = "" }
        }
        ErrorText(error)
    }
}

@Composable
private fun ChangePasswordDialog(username: String, onDismiss: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var old by remember { mutableStateOf("") }
    var new by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val problem = new.takeIf { it.isNotEmpty() }?.let { AccountRules.passwordProblem(it, username) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Change password") },
        text = {
            Column {
                PasswordField(old, { old = it; error = "" }, "Current password", null, newPassword = false)
                Spacer(Modifier.height(8.dp))
                PasswordField(new, { new = it; error = "" }, "New password", problem, newPassword = true)
                StrengthBar(AccountRules.strength(new))
                Spacer(Modifier.height(8.dp))
                PasswordField(confirm, { confirm = it; error = "" }, "Type it again",
                    if (confirm.isNotEmpty() && confirm != new) "The passwords don't match." else null, newPassword = true, last = true)
                ErrorText(error)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && old.isNotEmpty() && new.isNotEmpty() && problem == null && new == confirm, onClick = {
                busy = true; error = ""
                scope.launch {
                    Account.changePassword(context, old, new).fold({ onDone() }, { error = it.message ?: "Try again." })
                    busy = false
                }
            }) { Text(if (busy) "Changing…" else "Change") }
        },
        dismissButton = { TextButton(onClick = { if (!busy) onDismiss() }) { Text("Cancel") } },
    )
}

@Composable
private fun SignOutDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var backupFailed by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Sign out of this phone?") },
        text = {
            Column {
                Text("HolySteps saves your backup file one last time, then removes your data from this phone and closes. To bring it back on any phone, restore that file with your recovery code.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                backupFailed?.let {
                    Spacer(Modifier.height(8.dp))
                    Text("The last backup didn't go through: $it", color = Red, fontSize = 12.sp, lineHeight = 16.sp)
                    Text("If you sign out anyway, anything that isn't in a backup file you keep will be lost.", color = Red, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                if (backupFailed != null) { Account.signOutAndErase(context); return@TextButton }
                busy = true
                scope.launch {
                    Account.finalBackup(context).fold({ Account.signOutAndErase(context) }, { backupFailed = it.message ?: "Backup failed." })
                    busy = false
                }
            }) { Text(when { busy -> "Backing up…"; backupFailed != null -> "Sign out anyway"; else -> "Sign out" }, color = Red) }
        },
        dismissButton = { TextButton(onClick = { if (!busy) onDismiss() }) { Text("Cancel") } },
    )
}

// ── Fields ──────────────────────────────────────────────────────────────────

@Composable
private fun OfflineNote() {
    Text("You're offline. Everything on this phone still works. Signing in, creating an account and backups wait for the internet.",
        color = Gold, fontSize = 12.sp, lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp))
            .background(Gold.copy(alpha = 0.10f)).padding(10.dp))
}

@Composable
@OptIn(ExperimentalComposeUiApi::class)
private fun UsernameField(value: String, onChange: (String) -> Unit, problem: String?, newAccount: Boolean) {
    OutlinedTextField(value, { onChange(it.take(24).replace(" ", "")) }, singleLine = true,
        label = { Text("Username") },
        supportingText = { Text(problem ?: if (newAccount) "3 to 24 letters or numbers. Don't use your real name if you'd rather stay private." else "") },
        isError = problem != null,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        modifier = Modifier.fillMaxWidth().autofill(listOf(if (newAccount) AutofillType.NewUsername else AutofillType.Username), onChange))
}

@Composable
@OptIn(ExperimentalComposeUiApi::class)
private fun PasswordField(value: String, onChange: (String) -> Unit, label: String, problem: String?, newPassword: Boolean, last: Boolean = false) {
    var shown by remember { mutableStateOf(false) }
    OutlinedTextField(value, { onChange(it.take(AccountRules.PASSWORD_MAX)) }, singleLine = true,
        label = { Text(label) },
        supportingText = problem?.let { { Text(it) } },
        isError = problem != null,
        visualTransformation = if (shown) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = { TextButton(onClick = { shown = !shown }) { Text(if (shown) "Hide" else "Show", fontSize = 12.sp) } },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = if (last) ImeAction.Done else ImeAction.Next),
        modifier = Modifier.fillMaxWidth().autofill(listOf(if (newPassword) AutofillType.NewPassword else AutofillType.Password), onChange))
}

@Composable
private fun CodeField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(it.take(60)) }, singleLine = true, label = { Text("Recovery code") },
        supportingText = { Text(Account.CODE_HINT) },
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        textStyle = LocalTextStyle.current.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun StrengthBar(score: Int) {
    if (score == 0) return
    val (label, tone) = when (score) { 1 -> "Weak" to Red; 2 -> "Okay" to Gold; 3 -> "Strong" to Green; else -> "Very strong" to Green }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        repeat(4) { i ->
            Box(Modifier.weight(1f).height(4.dp).padding(end = 3.dp).clip(RoundedCornerShape(2.dp)).background(if (i < score) tone else NeutralOverlay(0.12f)))
        }
        Spacer(Modifier.width(8.dp))
        Text(label, color = tone, fontSize = 11.sp)
    }
}

@Composable
private fun ErrorText(error: String) {
    if (error.isNotBlank()) Text(error, color = Red, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
}

/** Lets password managers fill these fields (Android Autofill). */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.autofill(types: List<AutofillType>, onFill: (String) -> Unit): Modifier = composed {
    val autofill = LocalAutofill.current
    val node = remember(types) { AutofillNode(autofillTypes = types, onFill = onFill) }
    LocalAutofillTree.current += node
    this.onGloballyPositioned { node.boundingBox = it.boundsInWindow() }
        .onFocusChanged { if (it.isFocused) autofill?.requestAutofillForNode(node) else autofill?.cancelAutofillForNode(node) }
}

// ── First-launch welcome: sign in or create an account ──────────────────────
//
// The first screen after Terms & Privacy on a new install. The brand sits on top (the navy-and-gold medallion), the
// form sits in a panel at the bottom where a thumb reaches it. It always uses the brand's own navy and champagne,
// whatever theme the person later picks, because it's the entrance. All account logic is the same as Profile →
// Account (Account.create / Account.signIn / the restore, adopt and recovery-code steps); only the look is new.

private val WNavyTop @Composable get() = if (IsLightTheme) Color(0xFFF6EDE6) else HarmonyPlumTop
private val WNavyBottom @Composable get() = if (IsLightTheme) Color(0xFFDFCCD5) else HarmonyPlumBottom
private val WSteel = HarmonyRingFaith
private val WChampagne @Composable get() = HarmonyAccent
private val WChampagneDeep = HarmonyGoldButton
private val WInk @Composable get() = TextPrimary
private val WMuted @Composable get() = TextMuted
private val WPanel @Composable get() = SolidSurface
private val WLine @Composable get() = HarmonyGoldEdge.copy(alpha = 0.28f)

/** @param onDone called once an account is made, the person is signed in, or they choose to continue without one. */
@Composable
@OptIn(ExperimentalComposeUiApi::class)   // AutofillType, so password managers can fill these fields
fun WelcomeAuthScreen(startTab: String = "create", onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val online by remember { ConnectivityObserver.observe(context) }.collectAsState(initial = ConnectivityObserver.isOnlineNow(context))
    var tab by rememberSaveable { mutableStateOf(startTab) }   // "create" | "signin" | "forgot"
    var username by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var agreed by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var newCode by remember { mutableStateOf<String?>(null) }
    var result by remember { mutableStateOf<Account.SignIn?>(null) }

    if (result == Account.SignIn.Ready) LaunchedEffect(Unit) { onDone() }

    fun switchTo(t: String) { tab = t; error = ""; password = ""; confirm = "" }

    val userProblem = if (tab == "create") username.takeIf { it.isNotBlank() }?.let { AccountRules.usernameProblem(it) } else null
    val passProblem = if (tab == "create") password.takeIf { it.isNotEmpty() }?.let { AccountRules.passwordProblem(it, username) } else null

    fun create(code: String?) {
        busy = true; error = ""
        scope.launch {
            Account.create(context, username, password, code).onFailure { error = it.message ?: "Something went wrong. Try again." }
            busy = false
            // No email step (1.4.392, as on iPhone): the account is ready.
            if (error.isEmpty()) { password = ""; confirm = ""; onDone() }
        }
    }

    newCode?.let { c ->
        NewCodeDialog(c, confirmLabel = "I saved it, create my account", onCancel = { newCode = null }) { newCode = null; create(c) }
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(WNavyTop, WNavyBottom)))) {
        val screenHeight = maxHeight
        // A soft steel-blue glow behind the medallion.
        Box(
            Modifier.align(Alignment.TopCenter).padding(top = 24.dp).size(380.dp)
                .background(Brush.radialGradient(listOf(WSteel.copy(alpha = 0.32f), Color.Transparent)))
        )
        Column(
            Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState())
        ) {
            Column(Modifier.fillMaxWidth().heightIn(min = screenHeight), verticalArrangement = Arrangement.SpaceBetween) {

                // ── Brand ───────────────────────────────────────────────────
                Column(
                    Modifier.fillMaxWidth().statusBarsPadding().padding(top = 36.dp, bottom = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(com.holysteps.app.R.mipmap.ic_launcher_fg),
                        contentDescription = "HolySteps",
                        modifier = Modifier.size(176.dp)
                    )
                    Text("HolySteps", color = WInk, fontSize = 32.sp, fontWeight = FontWeight.Light, letterSpacing = 0.5.sp)
                    HarmonyMark(Modifier.padding(top = 6.dp), color = WChampagne)
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.width(26.dp).height(1.dp).background(WChampagne.copy(alpha = 0.6f)))
                        Text("FAITH · FITNESS · CYCLE · CALM", color = WChampagne, fontSize = 11.sp, letterSpacing = 2.sp,
                            fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp))
                        Box(Modifier.width(26.dp).height(1.dp).background(WChampagne.copy(alpha = 0.6f)))
                    }
                }

                // ── Form panel ──────────────────────────────────────────────
                val panelShape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
                Column(
                    Modifier.fillMaxWidth().clip(panelShape).background(WPanel.copy(alpha = 0.94f)).border(1.dp, WLine, panelShape)
                        .navigationBarsPadding().padding(start = 22.dp, end = 22.dp, top = 24.dp, bottom = 20.dp)
                ) {
                    if (!online) {
                        Text("You're offline. Signing in and creating an account need the internet; everything else works without it.",
                            color = WChampagne, fontSize = 12.sp, lineHeight = 16.sp,
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(WChampagne.copy(alpha = 0.10f)).padding(10.dp))
                        Spacer(Modifier.height(14.dp))
                    }

                    when (val r = result) {
                        // After signing in: whatever the account still needs (same steps as Profile → Account).
                        is Account.SignIn.Restore -> RestoreStep(r)
                        is Account.SignIn.NoBackup -> {
                            AdoptStep(r.code)
                            Spacer(Modifier.height(10.dp))
                            WelcomeLink("Continue to HolySteps", WChampagne, Modifier.fillMaxWidth()) { onDone() }
                        }
                        Account.SignIn.NeedsRecoveryCode ->
                            RecoveryCodeStep(onSubmit = { code -> Account.finishWithRecoveryCode(context, username, password, code) }) { result = it }
                        else -> when (tab) {
                            "forgot" -> {
                                ForgotFlow(prefill = username, onReady = onDone)
                                // A reset can also end in "keep this phone's data" (no backup yet); let them carry on after it.
                                val acct by Account.status.collectAsState()
                                if (acct.signedIn) WelcomeLink("Continue to HolySteps", WChampagne, Modifier.fillMaxWidth()) { onDone() }
                                else WelcomeLink("Back to sign in", WMuted, Modifier.fillMaxWidth()) { switchTo("signin") }
                            }
                            else -> {
                                WelcomeTabs(tab) { switchTo(it) }
                                Spacer(Modifier.height(20.dp))
                                Text(if (tab == "create") "Create your account" else "Welcome back",
                                    color = WInk, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Text(if (tab == "create") "One login brings everything back on any phone, and your data stays private."
                                    else "Sign in to bring back your streaks, journals, plans and groups.",
                                    color = WMuted, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                                Spacer(Modifier.height(18.dp))

                                WelcomeField(username, { username = it.take(24).replace(" ", ""); error = "" }, "Username", password = false,
                                    autofill = if (tab == "create") AutofillType.NewUsername else AutofillType.Username, last = false,
                                    problem = userProblem, hint = if (tab == "create") "3 to 24 letters or numbers. No real name needed." else null)
                                Spacer(Modifier.height(10.dp))
                                WelcomeField(password, { password = it.take(AccountRules.PASSWORD_MAX); error = "" }, "Password", password = true,
                                    autofill = if (tab == "create") AutofillType.NewPassword else AutofillType.Password, last = tab != "create",
                                    problem = passProblem)
                                if (tab == "create") {
                                    StrengthBar(AccountRules.strength(password))
                                    Spacer(Modifier.height(10.dp))
                                    WelcomeField(confirm, { confirm = it.take(AccountRules.PASSWORD_MAX); error = "" }, "Confirm password", password = true,
                                        autofill = AutofillType.NewPassword, last = true,
                                        problem = if (confirm.isNotEmpty() && confirm != password) "The passwords don't match." else null)
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                                        Checkbox(agreed, { agreed = it },
                                            colors = CheckboxDefaults.colors(checkedColor = WChampagne, uncheckedColor = WMuted, checkmarkColor = WNavyBottom))
                                        Text(AGREE_TEXT, color = WMuted, fontSize = 12.sp, lineHeight = 16.sp)
                                    }
                                } else {
                                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                        WelcomeLink("Forgot password?", WChampagne) { switchTo("forgot") }
                                    }
                                }
                                Spacer(Modifier.height(14.dp))

                                WelcomePrimary(
                                    label = when {
                                        busy && tab == "create" -> "Creating your account…"
                                        busy -> "Signing in…"
                                        tab == "create" -> "Create account"
                                        else -> "Sign in"
                                    },
                                    ready = !busy && username.isNotBlank() && password.isNotEmpty() &&
                                        (tab != "create" || (userProblem == null && passProblem == null && password == confirm && agreed))
                                ) {
                                    if (busy) return@WelcomePrimary
                                    if (tab == "create") {
                                        error = when {
                                            username.isBlank() -> "Choose a username."
                                            userProblem != null -> userProblem
                                            password.isEmpty() -> "Choose a password."
                                            passProblem != null -> passProblem
                                            confirm != password -> "Type the same password again to confirm it."
                                            !agreed -> "Tick the box to confirm you understand how recovery works."
                                            else -> ""
                                        }
                                        if (error.isNotEmpty()) return@WelcomePrimary
                                        // Backup holds what the account brings back; if it's off, show the new recovery code first.
                                        if (Backup.recoveryCode(context) == null) newCode = Vault.newRecoveryCode() else create(null)
                                    } else {
                                        if (username.isBlank() || password.isEmpty()) { error = "Enter your username and password."; return@WelcomePrimary }
                                        busy = true; error = ""
                                        scope.launch {
                                            when (val s = Account.signIn(context, username, password)) {
                                                is Account.SignIn.Failed -> error = s.message
                                                else -> result = s
                                            }
                                            busy = false
                                        }
                                    }
                                }
                                ErrorText(error)
                            }
                        }
                    }

                    // ── Footer ──────────────────────────────────────────────
                    Spacer(Modifier.height(14.dp))
                    if (result == null) {
                        WelcomeLink("Continue without an account", WMuted, Modifier.fillMaxWidth()) { onDone() }
                    }
                    Text(if (tab == "create") "Your password never leaves this phone. Your data is locked before it's sent. ${Recovery.PRIVACY_NOTE}"
                        else "Your password never leaves this phone. Your data is locked before it's sent.",
                        color = WMuted.copy(alpha = 0.8f), fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                }
            }
        }
    }
}

@Composable
private fun WelcomeTabs(tab: String, onTab: (String) -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().clip(shape).background(BgSurface).border(1.dp, WLine, shape).padding(4.dp)) {
        listOf("create" to "Create account", "signin" to "Sign in").forEach { (key, label) ->
            val on = tab == key
            Box(
                Modifier.weight(1f).height(42.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) HarmonyGoldButton else Color.Transparent)
                    .clickable(role = Role.Tab) { onTab(key) },
                contentAlignment = Alignment.Center
            ) { Text(label, color = if (on) HarmonyOnGold else WMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
@OptIn(ExperimentalComposeUiApi::class)
private fun WelcomeField(
    value: String, onChange: (String) -> Unit, label: String, password: Boolean, autofill: AutofillType, last: Boolean,
    problem: String? = null, hint: String? = null,
) {
    var shown by remember { mutableStateOf(false) }
    val showToggle: @Composable () -> Unit = {
        TextButton(onClick = { shown = !shown }) { Text(if (shown) "Hide" else "Show", color = WMuted, fontSize = 12.sp) }
    }
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label) },
        supportingText = (problem ?: hint)?.let { msg -> { Text(msg, fontSize = 11.sp) } },
        isError = problem != null,
        visualTransformation = if (password && !shown) PasswordVisualTransformation() else VisualTransformation.None,
        trailingIcon = if (password) showToggle else null,
        keyboardOptions = if (password)
            KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false, imeAction = if (last) ImeAction.Done else ImeAction.Next)
        else
            KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Next),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = WInk, unfocusedTextColor = WInk,
            focusedContainerColor = NeutralOverlay(0.04f), unfocusedContainerColor = NeutralOverlay(0.03f),
            focusedBorderColor = WChampagne, unfocusedBorderColor = WLine,
            focusedLabelColor = WChampagne, unfocusedLabelColor = WMuted,
            cursorColor = WChampagne,
            focusedSupportingTextColor = WMuted, unfocusedSupportingTextColor = WMuted,
            errorBorderColor = Red, errorLabelColor = Red, errorSupportingTextColor = Red, errorTextColor = WInk,
            errorContainerColor = NeutralOverlay(0.04f),
        ),
        modifier = Modifier.fillMaxWidth().autofill(listOf(autofill), onChange),
    )
}

@Composable
private fun WelcomePrimary(label: String, ready: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    val fill = if (ready) Brush.horizontalGradient(listOf(Color(0xFFF1D7A8), HarmonyGoldButton, Color(0xFFB98C52)))
        else Brush.horizontalGradient(listOf(HarmonyGoldButton.copy(alpha = 0.42f), HarmonyGoldButton.copy(alpha = 0.42f)))
    Box(
        Modifier.fillMaxWidth().height(54.dp).clip(shape).background(fill).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = HarmonyOnGold, fontSize = 16.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.3.sp) }
}

@Composable
private fun WelcomeLink(label: String, tone: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center) {
        Text(label, color = tone, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}
