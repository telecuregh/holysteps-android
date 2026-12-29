package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.Backup
import com.holysteps.app.data.MyDataExport
import com.holysteps.app.data.OwnBackup
import com.holysteps.app.data.Vault
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.DateFormat
import java.util.Date

private val OGold = Color(0xFFE2BE76)
private val ORed = Color(0xFFEF4444)

/** The switch's words, the same at sign-up, in the one-time sheet and in Settings (OWN-BACKUP-CONTRACT §3). */
internal object OwnBackupText {
    const val SWITCH = "Back up automatically to this phone and my cloud"
    val SWITCH_BODY: String get() = when (com.holysteps.app.i18n.I18n.locale.language) {
        "de" -> "Dein Wiederherstellungscode schützt die Sicherung auf diesem Smartphone. Für eine weitere Kopie kannst du einen Ordner auswählen. Google-Backups hängen von den Einstellungen deines Smartphones ab. Wenn du angemeldet bist, werden auch dein Basisprofil und dein Bibelfortschritt verschlüsselt synchronisiert."
        "es" -> "Tu código de recuperación protege la copia de este teléfono. Puedes elegir una carpeta para otra copia. La copia de Google depende de los ajustes del teléfono. Al iniciar sesión, tu perfil básico y tu progreso en la Biblia también se sincronizan de forma cifrada."
        "it" -> "Il codice di recupero protegge la copia su questo telefono. Puoi scegliere una cartella per una seconda copia. Il backup di Google dipende dalle impostazioni del telefono. Quando accedi, anche il profilo di base e i progressi nella Bibbia si sincronizzano in forma crittografata."
        else -> "Your recovery code protects the backup on this phone. You can choose a folder for another copy. Google backup depends on your phone settings. When signed in, your basic profile and Bible progress also sync in encrypted form."
    }
    const val SHEET_TITLE = "Your backup is yours now"
    const val SHEET_BODY = "Your backup is locked with your recovery code. Manage account backup in Settings."
    const val CHOOSE_FOLDER = "Choose a folder for a copy"
    const val CHANGE_FOLDER = "Change folder"
    const val CHOOSE_AGAIN = "Choose folder again"
    const val FOLDER_LOST = "HolySteps can't reach your backup folder anymore."
    const val FOLDER_FAILED = "The last copy to your folder didn't go through. HolySteps tries again with the next backup."
    const val NO_FOLDER = "No folder yet. A folder in Google Drive or on a computer keeps a copy even if you lose this phone."
    val FOLDER_HINT: String get() = when (com.holysteps.app.i18n.I18n.locale.language) {
        "de" -> "Prüfe in den Sicherungseinstellungen deines Smartphones, ob Google-Backups aktiv sind. Für eine weitere Kopie kannst du einen Ordner auswählen."
        "es" -> "Comprueba la copia de Google en los ajustes de copia de seguridad del teléfono. También puedes elegir una carpeta para guardar otra copia."
        "it" -> "Controlla il backup di Google nelle impostazioni di backup del telefono. Puoi anche scegliere una cartella per una copia aggiuntiva."
        else -> "Check your phone’s backup settings for a Google backup. You can also choose a folder for an extra copy."
    }
    const val FOLDER_CANT_WRITE = "That folder can't take files. Pick another folder, for example one from a cloud app that offers folders, or one on this phone."
    const val SYSTEM_BACKUP_TITLE = "Your Google account's phone backup"
    val SYSTEM_BACKUP_BODY: String get() = when (com.holysteps.app.i18n.I18n.locale.language) {
        "de" -> "Wenn die Google-Sicherung aktiviert ist, kann Android diese Datei einschließen. HolySteps kann nicht prüfen, ob eine Kopie gespeichert wurde. Sieh in den Sicherungseinstellungen deines Smartphones nach."
        "es" -> "Si está activada, la copia de seguridad de Google puede incluir este archivo. HolySteps no puede verificar si se guardó una copia. Comprueba los ajustes del teléfono."
        "it" -> "Se attivo, il backup di Google può includere questo file. HolySteps non può verificare se è stata salvata una copia. Controlla le impostazioni di backup del telefono."
        else -> "If enabled, Android can include this file in your Google backup. HolySteps can’t verify whether a copy was saved. Check your phone’s backup settings."
    }
    const val SYSTEM_BACKUP_BUTTON = "Check the phone's backup settings"
    const val SYSTEM_BACKUP_NONE = "Couldn't open the backup settings. Look for Backup in your phone's Settings app."
    const val RESTORE_FILE = "Restore from a file"
    const val BACK_UP_NOW = "Back up now"
    const val SHOW_CODE = "Show my code"
    const val CONTINUE = "Continue"
    const val RESTORED_TITLE = "Welcome back"
    const val RESTORED_BODY = "Your HolySteps backup came over to this phone with your Google account. Restore it to bring back your data."
    const val RESTORE_IT = "Restore my backup"
    const val START_FRESH = "Start fresh"
    const val DOWNLOAD = "Download my data"
    const val DOWNLOAD_BODY = "A readable copy (spreadsheets and JSON), made on this phone. HolySteps doesn't receive it."
}

/**
 * Picks a folder with the system's folder picker (ACTION_OPEN_DOCUMENT_TREE: any provider that offers folder trees,
 * cloud apps included) and keeps the permission. A folder that can't take files (some cloud providers can't, in a
 * whole-folder pick) isn't kept: [onProblem] says so and the person can pick another one.
 */
@Composable
internal fun rememberFolderPicker(onProblem: (String) -> Unit = {}, onPicked: () -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
            if (!withContext(Dispatchers.IO) { OwnBackup.folderWorks(context, uri) }) {
                runCatching { context.contentResolver.releasePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION) }
                onProblem(OwnBackupText.FOLDER_CANT_WRITE)
                return@launch
            }
            OwnBackup.setFolder(context, uri)
            onPicked()
            if (Backup.recoveryCode(context) != null) Backup.backUpNow(context)
        }
    }
    return { runCatching { launcher.launch(null) } }
}

/** The one hint line shown before the folder picker. */
@Composable
internal fun FolderHint() {
    Text(OwnBackupText.FOLDER_HINT, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(bottom = 6.dp))
}

/**
 * Settings → Plan & account → Backup: the switch, "Back up now", the last backup, the folder, "Show my code" and
 * "Restore from a file". Not in Teen Mode (no backup in Teen Mode).
 */
@Composable
fun OwnBackupSection(onMessage: (String) -> Unit = {}) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { Backup.refresh(context); OwnBackup.refresh(context) }
    val status by Backup.status.collectAsState()
    val own by OwnBackup.status.collectAsState()
    var newCode by remember { mutableStateOf<String?>(null) }
    var showCode by remember { mutableStateOf<String?>(null) }
    var restoring by remember { mutableStateOf(false) }
    val pickFolder = rememberFolderPicker(onProblem = onMessage)

    newCode?.let { code ->
        NewCodeDialog(code, onCancel = { newCode = null }, onSaved = {
            newCode = null
            Backup.setCode(context, code)
            scope.launch { Backup.setAutomatic(context, true).onFailure { onMessage(it.message ?: "Backup failed.") } }
        })
    }
    showCode?.let { code -> ShowCodeDialog(code) { showCode = null } }
    if (restoring) RestoreDialog(onDismiss = { restoring = false }, pickFileFirst = true)

    CareCard(tint = OGold) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(OwnBackupText.SWITCH, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp)
            }
            Switch(checked = status.on, onCheckedChange = { want ->
                if (want && Backup.recoveryCode(context) == null) newCode = Vault.newRecoveryCode()
                else scope.launch { Backup.setAutomatic(context, want).onFailure { onMessage(it.message ?: "Backup failed.") } }
            })
        }
        Text(OwnBackupText.SWITCH_BODY, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        Text(
            when {
                status.running -> "Backing up…"
                status.lastAt > 0 -> "Last backup: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(status.lastAt))}"
                else -> "Not backed up yet."
            }, color = TextPrimary, fontSize = 14.sp)
        if (status.error.isNotBlank()) Text(status.error, color = ORed, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CarePill(OwnBackupText.BACK_UP_NOW, OGold, Modifier.weight(1f), filled = true) {
                if (status.running) return@CarePill
                if (Backup.recoveryCode(context) == null) { newCode = Vault.newRecoveryCode(); return@CarePill }
                scope.launch { onMessage(Backup.backUpNow(context).fold({ "Backed up." }, { it.message ?: "Backup failed." })) }
            }
            if (Backup.recoveryCode(context) != null) CarePill(OwnBackupText.SHOW_CODE, OGold, Modifier.weight(1f)) {
                showCode = Backup.recoveryCode(context)?.let { Vault.normalizeRecoveryCode(it) ?: it }
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CareCard {
        CareTitle("Your folder")
        Spacer(Modifier.height(4.dp))
        when (own.folderState) {
            OwnBackup.FolderState.NONE -> Text(OwnBackupText.NO_FOLDER, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            OwnBackup.FolderState.REVOKED -> Text(OwnBackupText.FOLDER_LOST, color = ORed, fontSize = 13.sp, lineHeight = 18.sp)
            OwnBackup.FolderState.FAILED -> {
                Text(own.folderName, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(OwnBackupText.FOLDER_FAILED, color = ORed, fontSize = 12.sp, lineHeight = 16.sp)
            }
            OwnBackup.FolderState.OK -> {
                Text(own.folderName, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (own.folderAt > 0) Text("Last copy: ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(own.folderAt))}",
                    color = TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        FolderHint()
        CarePill(when (own.folderState) {
            OwnBackup.FolderState.NONE -> OwnBackupText.CHOOSE_FOLDER
            OwnBackup.FolderState.REVOKED -> OwnBackupText.CHOOSE_AGAIN
            else -> OwnBackupText.CHANGE_FOLDER
        }, OGold, Modifier.fillMaxWidth(), filled = own.folderState == OwnBackup.FolderState.REVOKED) { pickFolder() }
    }
    Spacer(Modifier.height(12.dp))
    CareCard {
        CareTitle(OwnBackupText.SYSTEM_BACKUP_TITLE)
        Text(OwnBackupText.SYSTEM_BACKUP_BODY, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        CarePill(OwnBackupText.SYSTEM_BACKUP_BUTTON, OGold, Modifier.fillMaxWidth()) {
            if (!OwnBackup.openSystemBackupSettings(context)) onMessage(OwnBackupText.SYSTEM_BACKUP_NONE)
        }
    }
    Spacer(Modifier.height(12.dp))
    CareCard {
        CareTitle("New phone?")
        Text("Pick your HolySteps-backup.hsb file and enter your recovery code. It replaces what's on this phone now.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        CarePill(OwnBackupText.RESTORE_FILE, OGold, Modifier.fillMaxWidth()) { restoring = true }
    }
}

@Composable
private fun ShowCodeDialog(code: String, onDismiss: () -> Unit) {
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Your recovery code") },
        text = {
            Column {
                Text("You need it to open your backup on a new phone.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(Vault.grouped(code), color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } })
}

/**
 * The one-time sheet after the update for people who already used HolySteps (§3): the same switch, on unless they
 * turn it off, and the folder. Not shown in UI test runs (OwnBackup.uiTestMode) or in Teen Mode.
 */
@Composable
fun OwnBackupUpdateSheet(onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(true) }
    var newCode by remember { mutableStateOf<String?>(null) }
    var folderPicked by remember { mutableStateOf(OwnBackup.status.value.folder != null) }
    var folderProblem by remember { mutableStateOf("") }
    val pickFolder = rememberFolderPicker(onProblem = { folderProblem = it }) { folderPicked = true; folderProblem = "" }
    fun finish() { OwnBackup.sheetDone(context); onDone() }
    newCode?.let { code ->
        NewCodeDialog(code, confirmLabel = "I saved it, turn on", onCancel = { newCode = null }, onSaved = {
            newCode = null
            Backup.setCode(context, code)
            scope.launch { Backup.setAutomatic(context, true) }
            finish()
        })
    }
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false,
        decorFitsSystemWindows = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Column(Modifier.safeDrawingPadding().padding(16.dp).widthIn(max = 520.dp).fillMaxWidth()
            .clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(16.dp)) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Text(OwnBackupText.SHEET_TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(8.dp))
                Text(OwnBackupText.SHEET_BODY, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(OwnBackupText.SWITCH, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.weight(1f))
                    Switch(checked = on, onCheckedChange = { on = it })
                }
                if (on) {
                    Spacer(Modifier.height(10.dp))
                    FolderHint()
                    CarePill(if (folderPicked) OwnBackupText.CHANGE_FOLDER else OwnBackupText.CHOOSE_FOLDER, OGold, Modifier.fillMaxWidth()) { pickFolder() }
                    if (folderPicked) Text(OwnBackup.status.collectAsState().value.folderName, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    if (folderProblem.isNotBlank()) Text(folderProblem, color = ORed, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            CarePill(OwnBackupText.CONTINUE, OGold, Modifier.fillMaxWidth(), filled = true) {
                if (!on) { scope.launch { Backup.setAutomatic(context, false) }; finish(); return@CarePill }
                if (Backup.recoveryCode(context) == null) newCode = Vault.newRecoveryCode()
                else { scope.launch { Backup.setAutomatic(context, true) }; finish() }
            }
        }
    }
}

/** Sign-up (§3): the switch, on by default. The choice is saved and applied at once. */
@Composable
internal fun SignupBackupSwitch() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(OwnBackup.signupChoice(context) ?: true) }
    LaunchedEffect(Unit) {
        if (OwnBackup.signupChoice(context) == null) {
            OwnBackup.setSignupChoice(context, on)
            if (on && !Backup.cloudOn(context)) Backup.setAutomatic(context, true)
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(OGold.copy(alpha = if (on) 0.18f else 0.08f)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(OwnBackupText.SWITCH, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            Switch(checked = on, onCheckedChange = { want ->
                on = want
                OwnBackup.setSignupChoice(context, want)
                scope.launch { Backup.setAutomatic(context, want) }
            })
        }
        Text("Locked with a recovery code only you have. You can change this any time in Profile.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
    }
}

/** First launch on a new phone whose Android restore brought the backup file over (§4). */
@Composable
fun SystemRestoreOffer(onDone: () -> Unit) {
    val context = LocalContext.current
    var restoring by remember { mutableStateOf(false) }
    if (restoring) RestoreDialog(onDismiss = { restoring = false }, presetFile = OwnBackup.privateFile(context))
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text(OwnBackupText.RESTORED_TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(8.dp))
            Text(OwnBackupText.RESTORED_BODY, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(14.dp))
            CarePill(OwnBackupText.RESTORE_IT, OGold, Modifier.fillMaxWidth(), filled = true) { restoring = true }
            Spacer(Modifier.height(8.dp))
            CarePill(OwnBackupText.START_FRESH, OGold, Modifier.fillMaxWidth()) { OwnBackup.restoreOfferSeen(context); onDone() }
        }
    }
}

// ── Download my data (§6) ───────────────────────────────────────────────────

/** Builds the zip on the phone. Null when it couldn't be made. */
internal suspend fun buildMyDataZip(context: Context, cycleOnly: Boolean = false): java.io.File? = withContext(Dispatchers.IO) {
    runCatching {
        val snap = Backup.snapshot(context, forExport = true)
        val now = System.currentTimeMillis()
        val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
        val name = if (cycleOnly) "HolySteps-cycle-data-${java.time.LocalDate.now()}.zip" else MyDataExport.fileName(java.time.LocalDate.now())
        java.io.File(dir, name).apply { writeBytes(MyDataExport.build(snap, now, cycleOnly)) }
    }.getOrNull()
}

/** Profile → Plan & account → Your data → "Download my data": share it, or save it where the person chooses. */
@Composable
fun DownloadMyDataDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var file by remember { mutableStateOf<java.io.File?>(null) }
    var failed by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { file = buildMyDataZip(context); failed = file == null }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val f = file
        if (uri != null && f != null) scope.launch {
            val ok = withContext(Dispatchers.IO) { runCatching { context.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(f.readBytes()) } }.isSuccess }
            saved = if (ok) "Saved." else "Couldn't save the file."
        }
    }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(OwnBackupText.DOWNLOAD) },
        text = {
            Column {
                Text(OwnBackupText.DOWNLOAD_BODY, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                when {
                    failed -> Text("Couldn't make the file. Try again.", color = ORed, fontSize = 13.sp)
                    file == null -> Text("Getting your data ready…", color = TextPrimary, fontSize = 13.sp)
                    else -> {
                        Text(file!!.name, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        CarePill("Save to a file", OGold, Modifier.fillMaxWidth(), filled = true) { save.launch(file!!.name) }
                        Spacer(Modifier.height(8.dp))
                        CarePill("Share", OGold, Modifier.fillMaxWidth()) { shareFile(context, file!!, "application/zip", "Save or send your data") }
                        if (saved.isNotBlank()) Text(saved, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } })
}

internal fun shareFile(context: Context, f: java.io.File, mime: String, title: String): Boolean = runCatching {
    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
    context.startActivity(android.content.Intent.createChooser(
        android.content.Intent(android.content.Intent.ACTION_SEND).setType(mime)
            .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
        com.holysteps.app.i18n.tr(title)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
}.isSuccess
