package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.Backup
import com.holysteps.app.data.Recovery
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val RGreen = Color(0xFFE2BE76)   // one accent: gold (was green)
private val RRed = Color(0xFFEF4444)
private val RGold = Color(0xFFFBBF24)
private const val RESEND_SECONDS = 30

/** The email field used at sign-up and when adding a recovery email: email keyboard, no autocorrect, no capitals. */
@Composable
internal fun RecoveryEmailField(value: String, onChange: (String) -> Unit, problem: String?, modifier: Modifier = Modifier, showNote: Boolean = true) {
    OutlinedTextField(value, { onChange(it.replace(" ", "").take(254)) }, singleLine = true, label = { Text("Email") },
        supportingText = (problem ?: if (showNote) Recovery.EMAIL_NOTE else null)?.let { msg -> { Text(msg, fontSize = 11.sp, lineHeight = 14.sp) } },
        isError = problem != null,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Next),
        modifier = modifier.fillMaxWidth())
}

@Composable
private fun SixDigitField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(value, { onChange(Recovery.cleanSixDigit(it)) }, singleLine = true, label = { Text("6-digit code") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth())
}

@Composable
private fun RLink(label: String, tone: Color, onClick: () -> Unit) {
    TextButton(onClick = onClick, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)) { Text(label, color = tone, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

/**
 * Adding (and verifying) a recovery email: enter the email, get a 6-digit code, enter it. With [autoSend] and an
 * [initialEmail] the code is sent straight away (used right after sign-up). [onFinished] gets true when the email
 * was verified, false for "I'll verify later" / Cancel. Used in a dialog and inline after creating an account.
 *
 * With [requireEmail] (the required "Add your email" step) the email can't be skipped: there's no way out of the
 * email step until an email is saved on this phone; only the 6-digit verification may wait. With [setUpBackup] a
 * recovery code and the daily encrypted backup are made first when there are none, since that's what the email
 * protects.
 */
@Composable
internal fun RecoveryEmailSteps(
    initialEmail: String?, autoSend: Boolean, tone: Color, laterLabel: String, startAtCode: Boolean = false,
    requireEmail: Boolean = false, setUpBackup: Boolean = false, onFinished: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf(initialEmail.orEmpty()) }
    var phase by rememberSaveable { mutableStateOf(if ((autoSend || startAtCode) && !initialEmail.isNullOrBlank()) "code" else "email") }
    var code by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var cooldown by remember { mutableStateOf(0) }
    var autoSent by rememberSaveable { mutableStateOf(false) }
    // The code was right but the email is another account's recovery email: offer to move it here, or use another.
    var inUse by remember { mutableStateOf<Recovery.EmailInUse?>(null) }
    // "Restore my backup": with the backup's code when the server sent it, otherwise through the recovery email.
    var restoreFrom by remember { mutableStateOf<Recovery.EmailInUse?>(null) }
    restoreFrom?.let { taken ->
        RestoreDialog(onDismiss = { restoreFrom = null }, presetCode = taken.recoveryCode, presetEmail = Recovery.normalizeEmail(email))
    }
    // Whether an email is already kept on this phone (the required step lets people go on only once it is).
    var emailSaved by remember { mutableStateOf(!requireEmail || Recovery.state(context).email != null) }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown -= 1 } }

    fun send(resend: Boolean) {
        if (sending) return
        Recovery.emailProblem(email)?.let { error = it; phase = "email"; return }
        sending = true; error = ""; info = ""
        scope.launch {
            // Kept on this phone first, so the email is there even if the backup or the send fails (offline).
            if (requireEmail) Recovery.saveEmail(context, email).onSuccess { emailSaved = true }
            val ready = if (setUpBackup) Recovery.ensureBackup(context) else Result.success(Unit)
            if (ready.isFailure) {
                error = ready.exceptionOrNull()?.message ?: "Backup couldn't be turned on. Try again."
            } else Recovery.enroll(context, email).fold(
                { phase = "code"; code = ""; cooldown = RESEND_SECONDS; if (resend) info = "We sent a new code to ${Recovery.normalizeEmail(email)}." },
                { error = it.message ?: "We couldn't send the email right now. Try again later." })
            if (error.isNotEmpty() && requireEmail && emailSaved)
                info = "Your email is saved on this phone. You can verify it later in Profile, Backup & restore."
            sending = false
        }
    }
    if (autoSend && !autoSent && phase == "code") LaunchedEffect(Unit) { autoSent = true; send(resend = false) }

    when (phase) {
        "done" -> {
            Text("Your recovery email is verified. It can help you get back into your account. Your backup still opens only with your recovery code, so keep it safe.",
                color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(14.dp))
            CarePill("Done", tone, Modifier.fillMaxWidth(), filled = true) { onFinished(true) }
        }
        "email" -> {
            Text("Enter an email you'll keep. We'll send a 6-digit code to confirm it's yours.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            RecoveryEmailField(email, { email = it; error = "" }, null)
            Text(Recovery.PRIVACY_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (emailSaved) CarePill(laterLabel, tone, Modifier.weight(1f)) { if (!sending) onFinished(false) }
                CarePill(if (sending) "Sending…" else "Send code", tone, Modifier.weight(1f), filled = !sending) { send(resend = false) }
            }
        }
        else -> {
            val shown = Recovery.normalizeEmail(email)
            Text(if (sending && code.isEmpty() && info.isEmpty() && cooldown == 0) "Sending a code to $shown…"
                else "Enter the 6-digit code we sent to $shown. It expires in 15 minutes. Check your spam folder if you don't see it.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            SixDigitField(code) { code = it; error = ""; info = ""; inUse = null }
            Spacer(Modifier.height(12.dp))
            CarePill(if (busy) "Checking…" else "Verify", tone, Modifier.fillMaxWidth(), filled = !busy) {
                if (busy) return@CarePill
                if (code.length != 6) { error = "Enter the 6-digit code from the email."; return@CarePill }
                busy = true; error = ""; info = ""
                scope.launch {
                    Recovery.verify(context, code).fold({ phase = "done" }, { e ->
                        if (e is Recovery.EmailInUse) inUse = e else error = e.message ?: "That code isn't right."
                    })
                    busy = false
                }
            }
            inUse?.let { taken ->
                Spacer(Modifier.height(12.dp))
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tone.copy(alpha = 0.10f)).padding(12.dp)) {
                    Text(Recovery.EMAIL_IN_USE, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text("Restore it to bring your data back to this phone.", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    CarePill("Restore my backup", tone, Modifier.fillMaxWidth(), filled = true) { if (!busy) restoreFrom = taken }
                    if (taken.canMove) {
                        Spacer(Modifier.height(8.dp))
                        CarePill(if (busy) "Moving…" else "Move this email to this phone instead", tone, Modifier.fillMaxWidth()) {
                            if (busy) return@CarePill
                            busy = true; error = ""; info = ""
                            scope.launch {
                                Recovery.verify(context, code, move = true).fold({ inUse = null; phase = "done" }, { e ->
                                    if (e !is Recovery.EmailInUse) { inUse = null; error = e.message ?: "That code isn't right." }
                                })
                                busy = false
                            }
                        }
                        Text("If you move it, the other backup can no longer be recovered with this email.",
                            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    CarePill("Use a different email", tone, Modifier.fillMaxWidth()) {
                        if (!busy) { inUse = null; phase = "email"; email = ""; code = ""; error = ""; info = "" }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                RLink(when { sending -> "Sending…"; cooldown > 0 -> "Resend code (${cooldown}s)"; else -> "Resend code" }, tone) {
                    if (!sending && cooldown == 0 && !busy) send(resend = true)
                }
                RLink("Use a different email", tone) { if (!sending && !busy) { inUse = null; phase = "email"; code = ""; error = ""; info = "" } }
            }
            RLink(laterLabel, TextMuted) { if (!busy) onFinished(false) }
        }
    }
    if (info.isNotBlank()) Text(info, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
    if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
}

/**
 * The one-time "Back up your data" step, full screen, and skippable ("Not now"). The default is an encrypted backup
 * whose recovery code stays with the person: on this phone and in Google's Block Store (which moves it to their next
 * Android phone), never on HolySteps' server. A recovery email, which makes HolySteps keep a sealed copy of the code
 * (server escrow), is optional and only added if they choose it here or later in Backup & restore.
 */
@Composable
fun RecoveryEmailGate(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    // After turning backup on: the code, shown so the person can save it, before going on.
    var shownCode by remember { mutableStateOf<String?>(null) }
    var saved by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().background(BgDark).statusBarsPadding().navigationBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 24.dp, vertical = 32.dp)
    ) {
        Text(BackupOnboarding.TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Spacer(Modifier.height(8.dp))
        Text(BackupOnboarding.PROMISE, color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
        Spacer(Modifier.height(10.dp))
        val code = shownCode
        if (code != null) {
            Text(BackupOnboarding.SAVE_CODE, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
            androidx.compose.foundation.text.selection.SelectionContainer {
                Text(code, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Checkbox(checked = saved, onCheckedChange = { saved = it })
                Text(Recovery.FAREWELL_CONFIRM, color = TextSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(8.dp))
            CarePill("Continue", RGreen, Modifier.fillMaxWidth(), filled = saved) { if (saved) { Recovery.markStepSeen(context); BackupOnboarding.done(context); onDone() } }
            return@Column
        }
        Text(BackupOnboarding.BODY, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("You can see your recovery code any time in Profile, Backup & restore.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        // Someone coming back after a reinstall brings their old data back instead of starting a new backup.
        var restoring by remember { mutableStateOf(false) }
        if (restoring) RestoreDialog(onDismiss = { restoring = false })
        Spacer(Modifier.height(10.dp))
        RLink("Already have a backup? Restore it", RGreen) { restoring = true }
        Spacer(Modifier.height(12.dp))
        CarePill(if (busy) "Turning on…" else "Turn on encrypted backup", RGreen, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy) return@CarePill
            busy = true; error = ""
            scope.launch {
                Recovery.ensureBackup(context).fold(
                    { shownCode = Backup.recoveryCode(context)?.let { com.holysteps.app.data.Vault.grouped(com.holysteps.app.data.Vault.normalizeRecoveryCode(it) ?: it) }
                        if (shownCode == null) { Recovery.markStepSeen(context); BackupOnboarding.done(context); onDone() } },
                    { error = it.message ?: "Backup couldn't be turned on. Try again." })
                busy = false
            }
        }
        Spacer(Modifier.height(8.dp))
        // Never blocks: "Not now" goes on, and a gentle reminder comes once, a week later.
        CarePill("Not now", RGreen, Modifier.fillMaxWidth()) { if (!busy) { Recovery.markStepSeen(context); BackupOnboarding.later(context); onDone() } }
        if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The backup step in onboarding and its one reminder after 7 days (on the phone only; nothing is sent). */
object BackupOnboarding {
    private const val PREFS = "backup_onboarding"
    private const val WEEK_MS = 7L * 24 * 3_600_000L
    const val TITLE = "Keep your data safe"
    const val PROMISE = "We can't hand over what we don't have. Your health, faith and group posts stay on your phone or are encrypted so only you and your group can read them."
    const val BODY = "Turn on the encrypted backup so you don't lose anything if you change or lose your phone. Only your recovery code opens it, and HolySteps never gets a copy of the code."
    const val SAVE_CODE = "This is your recovery code. Write it down or save it somewhere safe: it's the only way to open your backup on a new phone."
    private fun p(ctx: android.content.Context) = ctx.getSharedPreferences(PREFS, android.content.Context.MODE_PRIVATE)
    fun later(ctx: android.content.Context, now: Long = System.currentTimeMillis()) { if (!p(ctx).contains("remindAt")) p(ctx).edit().putLong("remindAt", now + WEEK_MS).apply() }
    fun done(ctx: android.content.Context) { p(ctx).edit().putBoolean("reminded", true).apply() }
    /** Pure rule (tested): remind once, a week after "Not now", only while backup is still off. */
    fun dueRule(remindAt: Long, reminded: Boolean, backupOn: Boolean, now: Long): Boolean = remindAt > 0 && !reminded && !backupOn && now >= remindAt
    fun reminderDue(ctx: android.content.Context, now: Long = System.currentTimeMillis()): Boolean =
        dueRule(p(ctx).getLong("remindAt", 0L), p(ctx).getBoolean("reminded", false), Backup.cloudOn(ctx), now)
    fun reminded(ctx: android.content.Context) { p(ctx).edit().putBoolean("reminded", true).apply() }
}

/** [RecoveryEmailSteps] in a dialog. */
@Composable
internal fun RecoveryEmailDialog(initialEmail: String?, autoSend: Boolean, startAtCode: Boolean = false, onDismiss: (Boolean) -> Unit) {
    Dialog(onDismissRequest = { onDismiss(false) }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text("Recovery email", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            RecoveryEmailSteps(initialEmail, autoSend, RGreen, laterLabel = if (startAtCode || autoSend) "I'll verify later" else "Cancel", onFinished = onDismiss, startAtCode = startAtCode)
        }
    }
}

/**
 * The recovery email on the Account and Backup screens: a gentle reminder until it's added and verified (or confirmed
 * again after the recovery code changed), and the on/off controls once it is. Shown only when this phone has a
 * recovery code, because that's what the recovery email protects.
 */
@Composable
fun RecoveryCard(compact: Boolean = false) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val backup by Backup.status.collectAsState()
    var state by remember { mutableStateOf(Recovery.state(context)) }
    LaunchedEffect(backup) { state = Recovery.state(context) }
    if (Backup.recoveryCode(context) == null) return
    // 1.4.392: no new recovery emails (with no server copy of the code, an email can't restore anything; as on iPhone).
    // Someone who already set one up can still change or turn it off here.
    if (state.email == null) return
    var dialog by remember { mutableStateOf<String?>(null) }    // "add" | "code" | "resend" | "change"
    var confirmOff by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }

    dialog?.let { d ->
        RecoveryEmailDialog(
            initialEmail = if (d == "add" || d == "change") null else state.email,
            autoSend = d == "resend", startAtCode = d == "code",
        ) { dialog = null; state = Recovery.state(context) }
    }
    if (confirmOff) AlertDialog(
        onDismissRequest = { confirmOff = false },
        title = { Text("Turn off your recovery email?") },
        text = { Text("HolySteps deletes its sealed copy of your recovery code. Your backup still opens with your recovery code, but if you lose it, nobody can help you restore.") },
        confirmButton = {
            TextButton(onClick = {
                confirmOff = false; busy = true
                scope.launch {
                    message = Recovery.disable(context).fold({ "Your recovery email is off." }, { it.message ?: "Couldn't turn it off. Try again." })
                    state = Recovery.state(context); busy = false
                }
            }) { Text("Turn off", color = RRed) }
        },
        dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Keep it on") } })

    val email = state.email.orEmpty()
    CareCard(tint = if (state.on) null else RGold) {
        when {
            state.on -> {
                CareTitle("Recovery email is on")
                Spacer(Modifier.height(6.dp))
                Text(if (Recovery.escrowOn(context)) "If you lose your phone, password or recovery code, HolySteps can send your recovery code to $email."
                    else "$email can help you get back into your account. Your backup opens only with your recovery code (also kept in Google's Block Store on this phone).",
                    color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                if (!compact) Text(Recovery.PRIVACY_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Change email", RGreen, Modifier.weight(1f)) { if (!busy) dialog = "change" }
                    CarePill(if (busy) "Working…" else "Turn off", RRed, Modifier.weight(1f)) { if (!busy) confirmOff = true }
                }
            }
            state.email == null -> {
                CareTitle("Add a recovery email")
                Spacer(Modifier.height(6.dp))
                Text("If you lose your phone, password or recovery code, a verified email lets HolySteps help you get back in.",
                    color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                if (!compact) Text(Recovery.PRIVACY_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(10.dp))
                CarePill("Add email", RGreen, Modifier.fillMaxWidth(), filled = true) { dialog = "add" }
            }
            state.stale -> {
                CareTitle("Confirm your recovery email again")
                Spacer(Modifier.height(6.dp))
                Text("Your recovery code changed. Confirm $email again so it can still help you get back in.",
                    color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Use a different email", RGreen, Modifier.weight(1f)) { dialog = "change" }
                    CarePill("Send code", RGreen, Modifier.weight(1f), filled = true) { dialog = "resend" }
                }
            }
            else -> {
                CareTitle("Verify your recovery email")
                Spacer(Modifier.height(6.dp))
                Text("Finish setting up $email so HolySteps can help you get back in if you lose your phone, password or recovery code.",
                    color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Use a different email", RGreen, Modifier.weight(1f)) { dialog = "change" }
                    CarePill("Enter code", RGreen, Modifier.weight(1f), filled = true) { dialog = "code" }
                }
            }
        }
        if (message.isNotBlank()) Text(message, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/**
 * Lost the recovery code: enter the recovery email, get a one-time code, and HolySteps hands the recovery code back.
 * [onRecovered] receives the (normalized) recovery code. Used when restoring, when resetting a password, and when
 * signing in needs the code.
 */
@Composable
fun RecoveryRestoreDialog(onDismiss: () -> Unit, initialEmail: String? = null, onRecovered: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by rememberSaveable { mutableStateOf(initialEmail.orEmpty()) }
    var code by rememberSaveable { mutableStateOf("") }
    var sent by rememberSaveable { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var info by remember { mutableStateOf("") }
    var cooldown by remember { mutableStateOf(0) }
    LaunchedEffect(cooldown) { if (cooldown > 0) { delay(1000); cooldown -= 1 } }
    // A restore by email that's waiting out the server's 24-hour safety delay (Recovery.ReleaseWait).
    var waitUntil by remember { mutableStateOf(if (initialEmail.isNullOrBlank()) 0L else Recovery.pendingRelease(context, initialEmail)) }

    fun request(again: Boolean) {
        if (busy) return
        Recovery.emailProblem(email)?.let { error = it; return }
        Recovery.pendingRelease(context, email).takeIf { it > System.currentTimeMillis() }?.let { waitUntil = it; return }
        busy = true; error = ""; info = ""
        scope.launch {
            Recovery.requestCode(email).fold(
                { sent = true; code = ""; cooldown = RESEND_SECONDS; if (again) info = "We sent a new code if ${Recovery.normalizeEmail(email)} is a recovery email." },
                { error = it.message ?: "Couldn't send the code. Try again." })
            busy = false
        }
    }

    // Opened with the email already known: the code goes out straight away (unless a restore is still waiting).
    LaunchedEffect(Unit) { if (!initialEmail.isNullOrBlank() && !sent && waitUntil <= System.currentTimeMillis()) request(again = false) }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text("Get your recovery code by email", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            if (waitUntil > 0L) {
                Text(Recovery.RELEASE_WAIT_NOTE, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                val whenText = remember(waitUntil) {
                    java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(waitUntil))
                }
                Text("You can finish after:", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                Text(whenText, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Close", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                    CarePill(if (busy) "Sending…" else "Check again", RGreen, Modifier.weight(1f), filled = !busy) {
                        if (System.currentTimeMillis() < waitUntil) info = "Not yet. Come back after the time above, then check again."
                        else { waitUntil = 0L; request(again = false) }
                    }
                }
            } else if (!sent) {
                Text("Enter your recovery email. We'll send a 6-digit code.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                RecoveryEmailField(email, { email = it; error = "" }, null, showNote = false)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                    CarePill(if (busy) "Sending…" else "Send code", RGreen, Modifier.weight(1f), filled = !busy) { request(again = false) }
                }
                Text("This works only if you added and verified a recovery email before.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
            } else {
                Text("If ${Recovery.normalizeEmail(email)} is your recovery email, we've sent it a 6-digit code. It expires in 15 minutes. Check your spam folder if you don't see it.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                SixDigitField(code) { code = it; error = ""; info = "" }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                    CarePill(if (busy) "Checking…" else "Continue", RGreen, Modifier.weight(1f), filled = !busy) {
                        if (busy) return@CarePill
                        if (code.length != 6) { error = "Enter the 6-digit code from the email."; return@CarePill }
                        busy = true; error = ""; info = ""
                        scope.launch {
                            Recovery.redeem(context, email, code).fold({ onRecovered(it) }, {
                                if (it is Recovery.ReleaseWait) { waitUntil = it.releaseAt; code = "" }
                                else error = it.message ?: "That email and code don't match."
                            })
                            busy = false
                        }
                    }
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    RLink(if (cooldown > 0) "Resend code (${cooldown}s)" else "Resend code", RGreen) { if (cooldown == 0) request(again = true) }
                    RLink("Use a different email", RGreen) { if (!busy) { sent = false; code = ""; error = ""; info = "" } }
                }
            }
            if (info.isNotBlank()) Text(info, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * The one-time "Save your recovery code" step for people who let an older version keep a server copy of their code
 * (escrow, ended in 1.4.392). Shows the code once; only after "I saved my recovery code" is ticked and Done tapped does
 * the app ask the server to delete its copy. "Show me later" keeps everything as it is and asks again next start.
 */
@Composable
fun EscrowFarewellDialog(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val code = remember { Recovery.farewellCode(context) }
    var saved by remember { mutableStateOf(false) }
    if (code == null) { LaunchedEffect(Unit) { onDone() }; return }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { },
        title = { Text(Recovery.FAREWELL_TITLE) },
        text = {
            androidx.compose.foundation.layout.Column {
                Text(Recovery.FAREWELL_BODY, fontSize = 14.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(code, fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(checked = saved, onCheckedChange = { saved = it })
                    Text(Recovery.FAREWELL_CONFIRM, fontSize = 13.sp, modifier = Modifier.weight(1f))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = saved, onClick = {
                scope.launch { Recovery.confirmSavedAndEndEscrow(context) }
                onDone()
            }) { Text(Recovery.FAREWELL_DONE) }
        },
        dismissButton = { TextButton(onClick = onDone) { Text(Recovery.FAREWELL_LATER) } },
    )
}
