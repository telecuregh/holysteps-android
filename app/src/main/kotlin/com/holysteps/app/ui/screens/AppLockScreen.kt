package com.holysteps.app.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppLock
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.BgDark
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary

object AppLockText {
    const val TITLE = "HolySteps is locked"
    const val UNLOCK = "Unlock"
    const val PASSWORD = "Enter your HolySteps password"
    const val WRONG = "That's not it. Try again."
    const val FORGOT = "Forgot password?"
    const val FORGOT_BODY = "We can't reset your HolySteps password, because it never leaves this phone. To get back in, restore from your backup file with your recovery code. This replaces what's on this phone with your backup."
    const val SETTING = "Lock HolySteps"
    const val OFF = "Off. Anyone who can unlock this phone can open HolySteps."
    const val OPT_DEVICE = "Use fingerprint, face or phone passcode"
    const val OPT_PASSWORD = "Use a HolySteps password"
    const val BACKUP_FIRST = "Save a backup first? If something goes wrong with the lock, your backup file is how you get your data back."
    const val PW_WARN_TITLE = "If you forget this password, we can't reset it"
    const val PW_WARN = "HolySteps will ask for this password every time it opens. HolySteps doesn't have it and can't recover it.\n\nIf you forget it, you can still restore everything from your backup file with your recovery code. Without a backup, that data is lost."
}

/** The phone's own lock prompt (fingerprint, face or passcode). Returns the function that shows it. */
@Composable
private fun rememberDeviceAuth(onSuccess: () -> Unit, onFail: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val fail by rememberUpdatedState(onFail)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) success() else fail() }
    return remember(context) {
        {
            val km = context.getSystemService(KeyguardManager::class.java)
            if (km?.isDeviceSecure != true) success()
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val b = BiometricPrompt.Builder(context).setTitle(com.holysteps.app.i18n.tr(AppLockText.TITLE))
                    .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
                runCatching {
                    b.build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { success() }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { fail() }
                    })
                }.onFailure { fail() }
            } else {
                @Suppress("DEPRECATION")
                val intent = km.createConfirmDeviceCredentialIntent(com.holysteps.app.i18n.tr(AppLockText.TITLE), "")
                if (intent != null) runCatching { launcher.launch(intent) }.onFailure { fail() } else success()
            }
        }
    }
}

/** Covers the whole app while it is locked. */
@Composable
fun AppLockGate(onRestoreBackup: () -> Unit) {
    val ctx = LocalContext.current
    val locked by AppLock.locked.collectAsState()
    LaunchedEffect(Unit) { AppLock.onForeground(ctx) }
    if (!locked) return
    var pw by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var forgot by remember { mutableStateOf(false) }
    val device = AppLock.mode(ctx) == AppLock.MODE_DEVICE
    val ask = rememberDeviceAuth(onSuccess = { AppLock.unlocked() }, onFail = {})
    LaunchedEffect(device) { if (device) ask() }
    Column(Modifier.fillMaxSize().background(BgDark).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("🔒", fontSize = 44.sp)
        Spacer(Modifier.height(12.dp))
        Text(AppLockText.TITLE, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        if (device) Button(onClick = ask) { Text(AppLockText.UNLOCK) }
        else {
            OutlinedTextField(value = pw, onValueChange = { pw = it; wrong = false }, label = { Text(AppLockText.PASSWORD) }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), isError = wrong)
            if (wrong) Text(AppLockText.WRONG, color = MaterialTheme.colorScheme.error, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            Button(onClick = { if (AppLock.checkPassword(ctx, pw)) { pw = ""; AppLock.unlocked() } else wrong = true }) { Text(AppLockText.UNLOCK) }
            TextButton(onClick = { forgot = true }) { Text(AppLockText.FORGOT) }
        }
    }
    if (forgot) AlertDialog(onDismissRequest = { forgot = false }, text = { Text(AppLockText.FORGOT_BODY) },
        confirmButton = { TextButton(onClick = { forgot = false; AppLock.disable(ctx); onRestoreBackup() }) { Text("Restore from backup") } },
        dismissButton = { TextButton(onClick = { forgot = false }) { Text("Try again") } })
}

/** Settings for the lock: off, the phone's lock, or a HolySteps password; and how soon it locks again. */
@Composable
fun AppLockSettingsScreen(onBackup: () -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var mode by remember { mutableStateOf(AppLock.mode(ctx)) }
    var after by remember { mutableStateOf(AppLock.afterMs(ctx)) }
    var askBackup by remember { mutableStateOf<String?>(null) }
    var pwWarn by remember { mutableStateOf(false) }
    var pw by remember { mutableStateOf("") }
    val confirmDevice = rememberDeviceAuth(onSuccess = { AppLock.enableDevice(ctx); mode = AppLock.mode(ctx) }, onFail = {})
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(Modifier.height(36.dp))
        TextButton(onClick = onBack) { Text("Back") }
        Text(AppLockText.SETTING, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (mode == null) Text(AppLockText.OFF, color = TextMuted, fontSize = 13.sp)
        OutlinedButton(onClick = { askBackup = AppLock.MODE_DEVICE }, modifier = Modifier.fillMaxWidth()) { Text(AppLockText.OPT_DEVICE + if (mode == AppLock.MODE_DEVICE) " ✓" else "") }
        OutlinedButton(onClick = { askBackup = AppLock.MODE_PASSWORD }, modifier = Modifier.fillMaxWidth()) { Text(AppLockText.OPT_PASSWORD + if (mode == AppLock.MODE_PASSWORD) " ✓" else "") }
        if (mode != null) {
            Text("Lock after", color = TextPrimary, fontSize = 15.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0L to "Right away", 60_000L to "1 minute", 300_000L to "5 minutes").forEach { (ms, label) ->
                    FilterChip(selected = after == ms, onClick = { AppLock.setAfter(ctx, ms); after = ms }, label = { Text(label) })
                }
            }
            TextButton(onClick = { AppLock.disable(ctx); mode = null }) { Text("Turn off the lock") }
        }
    }
    askBackup?.let { m ->
        AlertDialog(onDismissRequest = { askBackup = null }, text = { Text(AppLockText.BACKUP_FIRST) },
            confirmButton = { TextButton(onClick = { askBackup = null; onBackup() }) { Text("Back up now") } },
            dismissButton = { TextButton(onClick = { askBackup = null; if (m == AppLock.MODE_DEVICE) confirmDevice() else pwWarn = true }) { Text("Skip") } })
    }
    if (pwWarn) AlertDialog(onDismissRequest = { pwWarn = false }, title = { Text(AppLockText.PW_WARN_TITLE) },
        text = { Column { Text(AppLockText.PW_WARN); Spacer(Modifier.height(8.dp))
            OutlinedTextField(value = pw, onValueChange = { pw = it }, label = { Text("New HolySteps password (4+ characters)") }, singleLine = true, visualTransformation = PasswordVisualTransformation()) } },
        confirmButton = { TextButton(enabled = pw.length >= 4, onClick = { if (AppLock.enablePassword(ctx, pw)) { mode = AppLock.mode(ctx); pw = ""; pwWarn = false } }) { Text("I understand, set password") } },
        dismissButton = { TextButton(onClick = { pwWarn = false; pw = "" }) { Text("Cancel") } })
}
