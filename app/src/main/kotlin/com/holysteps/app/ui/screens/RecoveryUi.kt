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
        // A short, warm summary first; the full promise (what is and isn't encrypted, and what could be handed over)
        // is one tap away, right here.
        var readMore by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
        Text(com.holysteps.app.data.PrivacyPromise.SHORT, color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
        if (readMore) {
            Spacer(Modifier.height(8.dp))
            Text(com.holysteps.app.data.PrivacyPromise.text(context), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        } else {
            RLink(com.holysteps.app.data.PrivacyPromise.READ_MORE, RGreen) { readMore = true }
        }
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
        // Sign-up (OWN-BACKUP-CONTRACT §3): the switch, on by default; Continue applies it.
        var autoOn by remember { mutableStateOf(com.holysteps.app.data.OwnBackup.signupChoice(context) ?: true) }
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text(OwnBackupText.SWITCH, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp, modifier = Modifier.weight(1f))
            Switch(checked = autoOn, onCheckedChange = { autoOn = it })
        }
        Spacer(Modifier.height(12.dp))
        CarePill(if (busy) "Turning on…" else OwnBackupText.CONTINUE, RGreen, Modifier.fillMaxWidth(), filled = !busy) {
            if (busy) return@CarePill
            com.holysteps.app.data.OwnBackup.setSignupChoice(context, autoOn)
            if (!autoOn) {
                scope.launch { Backup.setAutomatic(context, false) }
                Recovery.markStepSeen(context); BackupOnboarding.later(context); onDone(); return@CarePill
            }
            busy = true; error = ""
            scope.launch {
                Backup.setAutomatic(context, true).fold(
                    { shownCode = Backup.recoveryCode(context)?.let { com.holysteps.app.data.Vault.grouped(com.holysteps.app.data.Vault.normalizeRecoveryCode(it) ?: it) }
                        if (shownCode == null) { Recovery.markStepSeen(context); BackupOnboarding.done(context); onDone() } },
                    { error = it.message ?: "Backup couldn't be turned on. Try again." })
                busy = false
            }
        }
        if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** The backup step in onboarding and its one reminder after 7 days (on the phone only; nothing is sent). */
object BackupOnboarding {
    private const val PREFS = "backup_onboarding"
    private const val WEEK_MS = 7L * 24 * 3_600_000L
    const val TITLE = "Keep your data safe"
    /** Only what is true for this person now (PrivacyPromise); the base wording is the same for everyone. */
    const val PROMISE = com.holysteps.app.data.PrivacyPromise.BASE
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

/**
 * The recovery email on the Account and Backup screens. 1.4.392: no new recovery emails and no changing one (the
 * server answers 410), as on iPhone (EscrowRetireCard). Someone who still has one on this phone sees "Recovery email
 * is ending": they open their code, confirm they saved it, and HolySteps' copy (email and escrow) is deleted.
 */
@Composable
fun RecoveryCard(compact: Boolean = false) {
    val context = LocalContext.current
    val backup by Backup.status.collectAsState()
    var needs by remember { mutableStateOf(Recovery.needsRetire(context)) }
    LaunchedEffect(backup) { needs = Recovery.needsRetire(context) }
    var open by remember { mutableStateOf(false) }
    if (open) EscrowFarewellDialog(onDone = { open = false; needs = Recovery.needsRetire(context) })
    if (!needs || Backup.recoveryCode(context) == null) return
    CareCard(tint = RGold) {
        CareTitle(RETIRE_TITLE)
        Spacer(Modifier.height(6.dp))
        Text(RETIRE_BODY, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
        if (!compact) Text(Recovery.PRIVACY_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(10.dp))
        CarePill(RETIRE_BUTTON, RGreen, Modifier.fillMaxWidth(), filled = true) { Recovery.reopenFarewell(context); open = true }
    }
}

internal const val RETIRE_TITLE = "Recovery email is ending"
internal const val RETIRE_BODY = "Save your recovery code, then we'll delete the copy HolySteps kept. After that only your code can open your backup."
internal const val RETIRE_BUTTON = "Show my recovery code"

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
    var busy by remember { mutableStateOf(false) }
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
            // Waits for the server before closing: closing first cancelled this dialog's scope and the request with it
            // (offline, retryEscrowDelete sends it at the next start).
            TextButton(enabled = saved && !busy, onClick = {
                busy = true
                scope.launch { Recovery.confirmSavedAndEndEscrow(context); busy = false; onDone() }
            }) { Text(Recovery.FAREWELL_DONE) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDone) { Text(Recovery.FAREWELL_LATER) } },
    )
}
