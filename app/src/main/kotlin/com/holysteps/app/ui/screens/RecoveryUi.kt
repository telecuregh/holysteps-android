package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.Recovery
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

private val RGreen = Color(0xFF10B981)
private val RRed = Color(0xFFEF4444)

/**
 * The "let HolySteps help you restore" card on the Backup screen. Only shown when backup is on, because it protects the
 * recovery code that backup creates. Off by default; turning it on is the one choice that lets the server open a backup.
 */
@Composable
fun RecoveryCard() {
    val context = LocalContext.current
    var state by remember { mutableStateOf(Recovery.state(context)) }
    var enrolling by remember { mutableStateOf(false) }
    var confirmOff by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    if (enrolling) EnrollDialog(onDismiss = { enrolling = false; state = Recovery.state(context) })

    if (confirmOff) AlertDialog(
        onDismissRequest = { confirmOff = false },
        title = { Text("Turn off email recovery?") },
        text = { Text("HolySteps deletes the copy it could open. Your backup still works with your recovery code — but if you lose that code, no one can restore it.") },
        confirmButton = {
            TextButton(onClick = {
                confirmOff = false; busy = true
                scope.launch {
                    message = Recovery.disable(context, state.email ?: "").fold({ "Email recovery is off." }, { it.message ?: "Couldn't turn it off." })
                    state = Recovery.state(context); busy = false
                }
            }) { Text("Turn off", color = RRed) }
        },
        dismissButton = { TextButton(onClick = { confirmOff = false }) { Text("Keep it on") } })

    CareCard {
        CareTitle(if (state.on) "Email recovery is on" else "Can't remember a code? Let us help")
        Spacer(Modifier.height(6.dp))
        if (state.on) {
            Text("If you lose this phone and your recovery code, enter ${state.email} on a new phone and we'll help you restore.",
                color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
            Text("Turning this on means HolySteps can open your backup. That's how we can restore it for you.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(10.dp))
            CarePill(if (busy) "Working…" else "Turn off", RRed, Modifier.fillMaxWidth()) { if (!busy) confirmOff = true }
        } else {
            CareBullets(listOf(
                "Give us an email. If you ever lose your phone and your code, we can restore your backup for you.",
                "This is the one case where HolySteps can open your backup — needed so we can hand it back to you.",
                "Leave it off to keep the strongest privacy: then only your recovery code can ever open your backup.",
            ), "•", RGreen)
            Spacer(Modifier.height(10.dp))
            CarePill("Set up email recovery", RGreen, Modifier.fillMaxWidth(), filled = true) { enrolling = true }
        }
        if (message.isNotBlank()) Text(message, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** Enrollment: enter an email (the server escrows the code and emails a 6-digit code), then confirm it. */
@Composable
private fun EnrollDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var done by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text("Email recovery", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            when {
                done -> {
                    Text("Email recovery is on. If you lose your phone and your code, enter this email on a new phone to restore.", color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(14.dp))
                    CarePill("Done", RGreen, Modifier.fillMaxWidth(), filled = true) { onDismiss() }
                }
                !sent -> {
                    Text("Enter an email you'll keep. We'll send a code to confirm it's yours.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(email, { email = it.take(120); error = "" }, singleLine = true, label = { Text("Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                        CarePill(if (busy) "Sending…" else "Send code", RGreen, Modifier.weight(1f), filled = true) {
                            if (busy) return@CarePill
                            busy = true; error = ""
                            scope.launch {
                                Recovery.enroll(context, email.trim()).fold({ sent = true }, { error = it.message ?: "Couldn't send the code." }); busy = false
                            }
                        }
                    }
                }
                else -> {
                    Text("Enter the 6-digit code we emailed to ${email.trim()}.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(code, { code = it.filter { c -> c.isDigit() }.take(6); error = "" }, singleLine = true, label = { Text("6-digit code") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                        CarePill(if (busy) "Checking…" else "Confirm", RGreen, Modifier.weight(1f), filled = true) {
                            if (busy) return@CarePill
                            busy = true; error = ""
                            scope.launch {
                                Recovery.verify(context, email.trim(), code).fold({ done = true }, { error = it.message ?: "That code isn't right." }); busy = false
                            }
                        }
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/**
 * Restore on a new phone using email recovery: enter the email, get a one-time code, and we hand back the recovery
 * code. [onRecovered] receives it so the normal restore can run. Reached from the Restore dialog.
 */
@Composable
fun RecoveryRestoreDialog(onDismiss: () -> Unit, onRecovered: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var email by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.padding(20.dp).widthIn(max = 520.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(20.dp)) {
            Text("Restore with email", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Spacer(Modifier.height(10.dp))
            if (!sent) {
                Text("Enter the email you set up for recovery. We'll send a one-time code.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(email, { email = it.take(120); error = "" }, singleLine = true, label = { Text("Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                    CarePill(if (busy) "Sending…" else "Send code", RGreen, Modifier.weight(1f), filled = true) {
                        if (busy) return@CarePill
                        busy = true; error = ""
                        scope.launch { Recovery.requestCode(email.trim()).fold({ sent = true }, { error = it.message ?: "Try again." }); busy = false }
                    }
                }
            } else {
                Text("Enter the 6-digit code we emailed to ${email.trim()}. If this email isn't set up for recovery, no code will arrive.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(code, { code = it.filter { c -> c.isDigit() }.take(6); error = "" }, singleLine = true, label = { Text("6-digit code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CarePill("Cancel", RGreen, Modifier.weight(1f)) { if (!busy) onDismiss() }
                    CarePill(if (busy) "Checking…" else "Restore", RGreen, Modifier.weight(1f), filled = true) {
                        if (busy) return@CarePill
                        busy = true; error = ""
                        scope.launch {
                            Recovery.redeem(email.trim(), code).fold({ onRecovered(it) }, { error = it.message ?: "That email and code don't match." }); busy = false
                        }
                    }
                }
            }
            if (error.isNotBlank()) Text(error, color = RRed, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
