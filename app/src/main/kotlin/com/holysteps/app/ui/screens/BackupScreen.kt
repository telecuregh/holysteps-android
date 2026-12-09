package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import com.holysteps.app.data.Backup
import com.holysteps.app.data.PlanClaim
import com.holysteps.app.data.Recovery
import com.holysteps.app.data.Vault
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

private val Green = Color(0xFFE2BE76)   // one accent: gold (was green)
private val Red = Color(0xFFEF4444)

/** Backup & restore: an encrypted backup only the person's recovery code can open, and restoring it on a new phone. */
@Composable
fun BackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Backup.refresh(context); PlanClaim.refresh(context) }
    val status by Backup.status.collectAsState()
    val claim by PlanClaim.status.collectAsState()
    var newCode by remember { mutableStateOf<String?>(null) }
    var showCode by remember { mutableStateOf<String?>(null) }
    var confirmOff by remember { mutableStateOf(false) }
    var restoring by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    // Saving a backup file: the code it's locked with, then the system's "save file" picker.
    var fileCode by remember { mutableStateOf<String?>(null) }
    var newFileCode by remember { mutableStateOf<String?>(null) }
    val saveFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val code = fileCode
        fileCode = null
        if (uri != null && code != null) scope.launch {
            message = Backup.exportFile(context, uri, code).fold(
                { "Backup file saved. Keep it somewhere safe, like Google Drive or your email. You'll need your recovery code to open it." },
                { "Couldn't save the file: ${it.message ?: "unknown problem"}." })
        }
    }
    newFileCode?.let { code ->
        NewCodeDialog(code, confirmLabel = "I saved it, save the file", onCancel = { newFileCode = null }, onSaved = {
            newFileCode = null; fileCode = code; Backup.setCode(context, code); saveFile.launch(Backup.fileName())
        })
    }

    newCode?.let { code ->
        NewCodeDialog(code, onCancel = { newCode = null }, onSaved = {
            newCode = null
            scope.launch { message = Backup.turnOn(context, code).fold({ "Backed up. HolySteps keeps your backup up to date every hour." }, { it.message ?: "Backup failed." }) }
        })
    }
    showCode?.let { code -> CodeDialog(code, onDismiss = { showCode = null }) }
    if (confirmOff) AlertDialog(onDismissRequest = { confirmOff = false },
        title = { Text("Turn off backup?") },
        text = { Text("Your backup is deleted from our server. Everything stays on this phone. If you added a recovery email, HolySteps deletes its sealed copy of your recovery code too.") },
        confirmButton = { TextButton(onClick = { confirmOff = false; scope.launch { message = Backup.turnOff(context).fold({ "Backup is off and deleted." }, { it.message ?: "Couldn't turn it off. Try again." }) } }) { Text("Turn off", color = Red) } },
        dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Cancel") } })
    if (restoring) RestoreDialog(onDismiss = { restoring = false })

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("🔒 BACKUP", "Backup & restore", Green, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            CareCard(tint = Green) {
                CareTitle(if (status.on) "Backup is on" else "Keep everything safe if you change phones")
                Spacer(Modifier.height(6.dp))
                if (status.on) {
                    Text(
                        when {
                            status.running -> "Backing up…"
                            status.lastAt > 0 -> "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(status.lastAt))}"
                            else -> "Not backed up yet."
                        }, color = TextPrimary, fontSize = 14.sp)
                    if (status.error.isNotBlank()) Text(status.error, color = Red, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Back up now", Green, Modifier.weight(1f), filled = true) { if (!status.running) scope.launch { message = Backup.backUpNow(context).fold({ "Backed up." }, { it.message ?: "Backup failed." }) } }
                        CarePill("Show my code", Green, Modifier.weight(1f)) { showCode = Backup.recoveryCode(context) }
                    }
                } else {
                    CareBullets(listOf(
                        "Your settings, streaks, journals, prayers, Bible highlights, walks, medicines, health logs (cycle, blood pressure, headaches, temperature), Body & energy and the baby tracker, backed up every hour.",
                        "Locked on this phone with a recovery code that only you have. We can't open it — unless you tick the box to let HolySteps keep a sealed copy of your code, which is what lets us help you restore.",
                        "On a new phone, enter the code and your backup comes back. If HolySteps keeps a copy of your code, your cycle and pregnancy records also need the second key from your device keychain.",
                    ), "✓", Green)
                    Spacer(Modifier.height(10.dp))
                    CarePill("Turn on backup", Green, Modifier.fillMaxWidth(), filled = true) {
                        val existing = Backup.recoveryCode(context)
                        if (existing != null) scope.launch { message = Backup.turnOn(context, existing).fold({ "Backup is on." }, { it.message ?: "Backup failed." }) }
                        else newCode = Vault.newRecoveryCode()
                    }
                }
            }
            if (message.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(message, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
            }
            // A plan that didn't come over with the last restore yet: say so, and let the person try again.
            if (claim.pending) {
                Spacer(Modifier.height(12.dp))
                CareCard(tint = Red) {
                    CareTitle(if (claim.running) "Bringing back your plan…" else PlanClaim.FAILED)
                    Text("Your data is restored. Your plan is still on the phone this backup came from; HolySteps moves it here as soon as it can reach the server.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    CarePill(if (claim.running) "Trying…" else "Try again", Green, Modifier.fillMaxWidth(), filled = true) {
                        if (!claim.running) scope.launch {
                            message = when (val r = PlanClaim.claimNow(context)) {
                                is PlanClaim.Outcome.Done -> if (r.moved) "Your plan is back on this phone." else "Done. Your plan is up to date on this phone."
                                is PlanClaim.Outcome.NothingToMove -> r.message
                                is PlanClaim.Outcome.Failed -> r.message
                            }
                        }
                    }
                }
            }
            // The recovery email: a reminder until it's added and verified, then its on/off controls.
            if (status.on) { Spacer(Modifier.height(12.dp)); RecoveryCard() }
            Spacer(Modifier.height(12.dp))
            CareCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Include Freedom", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text("Off unless you turn it on. Freedom is encrypted the same way when it's included.", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                    Switch(checked = status.includeFreedom, onCheckedChange = { Backup.setIncludeFreedom(context, it) })
                }
            }
            Spacer(Modifier.height(12.dp))
            CareCard {
                CareTitle("New phone?")
                Text("Restore a backup with your recovery code. It replaces what's on this phone now.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(8.dp))
                CarePill("Restore from a backup", Green, Modifier.fillMaxWidth()) { restoring = true }
            }
            Spacer(Modifier.height(12.dp))
            CareCard {
                CareTitle("Backup file")
                Text("Save everything as one locked file you keep yourself: in Google Drive, in your email or on a computer. Restore it on any phone with your recovery code, even without an internet backup.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(8.dp))
                CarePill("Save a backup file", Green, Modifier.fillMaxWidth(), filled = true) {
                    val code = Backup.recoveryCode(context)
                    if (code != null) { fileCode = code; saveFile.launch(Backup.fileName()) } else newFileCode = Vault.newRecoveryCode()
                }
                Text(if (Backup.recoveryCode(context) != null) "Locked with your recovery code — the same one your backup uses." else "You'll get a recovery code to write down first.",
                    color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
            }
            Spacer(Modifier.height(12.dp))
            CareCard {
                CareTitle("What's not in the backup")
                Spacer(Modifier.height(4.dp))
                CareBullets(listOf(
                    "Plans you bought aren't stored in the backup, but restoring it moves your plan to this phone too.",
                    "Groups, circles and leagues, unless you sign in with a HolySteps account: they belong to the old phone's account.",
                    "Skin journal photos, baby diary photos and music files you added.",
                    "New-parent mood checks and safety plan, which never leave this phone.",
                ), "•", TextMuted)
            }
            val account by com.holysteps.app.data.Account.status.collectAsState()
            LaunchedEffect(Unit) { com.holysteps.app.data.Account.refresh(context) }
            if (status.on && account.username != null) {
                Spacer(Modifier.height(12.dp))
                // The account finds its data through this backup, so it stays on while the phone has an account.
                Text("Backup stays on while you have a HolySteps account, because that's how your account brings your data to a new phone. To stop it, delete your account.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp))
            } else if (status.on) {
                Spacer(Modifier.height(12.dp))
                Text("Turn off backup and delete it", color = Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp).clip(RoundedCornerShape(6.dp)).clickable { confirmOff = true }.padding(4.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("If you lose your recovery code and haven't added a recovery email, nobody can open your backup, not even us. Keep it somewhere safe, like a password manager or on paper.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 24.dp))
        }
    }
}

@Composable
internal fun NewCodeDialog(code: String, confirmLabel: String = "I saved it, turn on", onCancel: () -> Unit, onSaved: () -> Unit) {
    val context = LocalContext.current
    var check by remember { mutableStateOf("") }
    val last4 = code.takeLast(4)
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Your recovery code") },
        text = {
            Column {
                Text("Write this down or save it in a password manager. You'll need it to restore on a new phone or to reset your password.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                CodeBox(code)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { copy(context, code) }) { Text("Copy") }
                Spacer(Modifier.height(4.dp))
                OutlinedTextField(check, { check = it.filter { c -> c.isLetterOrDigit() }.take(4).uppercase() }, singleLine = true,
                    label = { Text("Type its last 4 characters") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = { TextButton(onClick = onSaved, enabled = check == last4) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun CodeDialog(code: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Your recovery code") },
        text = { Column { CodeBox(code); Spacer(Modifier.height(8.dp)); TextButton(onClick = { copy(context, code) }) { Text("Copy") } } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } })
}

@Composable
private fun CodeBox(code: String) {
    Text(Vault.grouped(code), color = TextPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp,
        textAlign = TextAlign.Center, lineHeight = 26.sp,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.08f)).padding(12.dp))
}

private fun copy(context: Context, text: String) {
    runCatching {
        val cm = context.getSystemService(ClipboardManager::class.java)
        val clip = ClipData.newPlainText("HolySteps recovery code", text)
        // Android 13+: mark it sensitive so it isn't shown in the clipboard preview.
        if (android.os.Build.VERSION.SDK_INT >= 33) clip.description.extras = android.os.PersistableBundle().apply { putBoolean("android.content.extra.IS_SENSITIVE", true) }
        cm?.setPrimaryClip(clip)
    }
}

/** Entering a recovery code, checking the backup, replacing this phone's data and restarting. Used on the backup screen and in onboarding. */
@Composable
fun RestoreDialog(onDismiss: () -> Unit, presetCode: String? = null, presetEmail: String? = null) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<Pair<Backup.Fetched.Ok, String>?>(null) }
    var done by remember { mutableStateOf(false) }
    // A backup file chosen with the system's file picker, or null for the online backup.
    var fileUri by remember { mutableStateOf<android.net.Uri?>(null) }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { fileUri = uri; error = "" } }

    // Opened with the code already known (the recovery email proved it owns this backup): look it up straight away.
    // Opened with only the email: start at "get your recovery code by email", with the code sent to it already.
    LaunchedEffect(presetCode) {
        val c = presetCode?.let { Vault.normalizeRecoveryCode(it) } ?: return@LaunchedEffect
        code = Vault.grouped(c); busy = true; error = ""
        when (val r = Backup.fetch(c)) {
            is Backup.Fetched.Ok -> found = r to c
            is Backup.Fetched.Failed -> error = r.message
        }
        busy = false
    }
    // A code Block Store brought over from the old phone: filled in, so restoring needs no email and no server copy.
    LaunchedEffect(Unit) {
        if (presetCode == null && code.isBlank()) com.holysteps.app.data.BlockStoreBackup.read(context)?.let { if (code.isBlank()) code = Vault.grouped(it) }
    }
    val emailFirst = presetEmail?.takeIf { presetCode == null && it.isNotBlank() }
    var emailRecovery by remember { mutableStateOf(emailFirst != null) }
    if (emailRecovery) {
        RecoveryRestoreDialog(
            onDismiss = { emailRecovery = false; if (emailFirst != null && found == null) onDismiss() },
            initialEmail = emailFirst,
            onRecovered = { rec ->
                emailRecovery = false
                fileUri = null                       // the code from the recovery email opens the online backup
                val normalized = Vault.normalizeRecoveryCode(rec)
                if (normalized == null) error = "The recovery code HolySteps kept for this email couldn't be read. Contact support@holysteps.org."
                else {
                    code = Vault.grouped(normalized)
                    busy = true; error = ""
                    scope.launch {
                        when (val r = Backup.fetch(normalized)) {
                            is Backup.Fetched.Ok -> found = r to normalized
                            is Backup.Fetched.Failed -> error = r.message
                        }
                        busy = false
                    }
                }
            })
        return
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text("Restore from a backup", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            when {
                done -> {
                    Text("Restored. HolySteps will restart now.", color = TextPrimary, fontSize = 14.sp)
                    // The plan comes over with the restore (PlanClaim); if it couldn't yet, it's retried after the restart.
                    val planLater = PlanClaim.status.collectAsState().value.pending
                    if (planLater) Text("${PlanClaim.FAILED} HolySteps tries again after it restarts, or tap Try again in Backup & restore.",
                        color = Red, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                    LaunchedEffect(Unit) { kotlinx.coroutines.delay(if (planLater) 3_500L else 900L); restartApp(context) }
                }
                found != null -> {
                    val (ok, normalized) = found!!
                    Text("Found a backup from ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ok.createdAt))}.", color = TextPrimary, fontSize = 14.sp)
                    Text("Restoring replaces what's on this phone now with what's in the backup.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Cancel", Green, Modifier.weight(1f)) { if (!busy) onDismiss() }
                        CarePill(if (busy) "Restoring…" else "Restore", Green, Modifier.weight(1f), filled = true) {
                            if (busy) return@CarePill
                            busy = true
                            scope.launch {
                                runCatching { Backup.restore(context, ok.snapshot, normalized, keepBackingUp = fileUri == null) }
                                    .onSuccess {
                                        // The email that proved it owns this backup stays its recovery email here.
                                        // (A code got through "by email" here is already marked by Recovery.redeem.)
                                        if (presetCode != null) presetEmail?.let { Recovery.markRecovered(context, it, normalized) }
                                        done = true
                                    }
                                    .onFailure { error = "Restoring failed: ${it.message ?: "unknown problem"}."; busy = false }
                            }
                        }
                    }
                }
                else -> {
                    Text(if (fileUri != null) "Backup file chosen. Enter the 24-character recovery code it was saved with."
                        else "Enter the 24-character recovery code you saved when you turned on backup.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(code, { code = it.take(60) }, singleLine = true, label = { Text("Recovery code") },
                        supportingText = { Text(com.holysteps.app.data.Account.CODE_HINT) },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Cancel", Green, Modifier.weight(1f)) { if (!busy) onDismiss() }
                        CarePill(if (busy) "Checking…" else "Find my backup", Green, Modifier.weight(1f), filled = true) {
                            if (busy) return@CarePill
                            val normalized = Vault.normalizeRecoveryCode(code)
                            if (normalized == null) { error = com.holysteps.app.data.Account.BAD_CODE; return@CarePill }
                            busy = true; error = ""
                            scope.launch {
                                val uri = fileUri
                                when (val r = if (uri != null) Backup.readFile(context, uri, normalized) else Backup.fetch(normalized)) {
                                    is Backup.Fetched.Ok -> found = r to normalized
                                    is Backup.Fetched.Failed -> error = r.message
                                }
                                busy = false
                            }
                        }
                    }
                }
            }
            if (found == null && !done) {
                TextButton(onClick = { if (!busy) pickFile.launch(arrayOf("*/*")) }, modifier = Modifier.padding(top = 4.dp)) {
                    Text(if (fileUri != null) "Choose a different backup file" else "Restore from a backup file instead", color = Green, fontSize = 13.sp)
                }
                TextButton(onClick = { if (!busy) emailRecovery = true }) {
                    Text("Lost your recovery code? Use your recovery email", color = Green, fontSize = 13.sp)
                }
            }
            if (error.isNotBlank()) Text(error, color = Red, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** Starts HolySteps fresh so everything reads the restored data. */
internal fun restartApp(context: Context) {
    val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
    if (intent != null) context.startActivity(intent)
    Runtime.getRuntime().exit(0)
}
