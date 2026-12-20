package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.holysteps.app.data.Account
import com.holysteps.app.data.ComputerLink
import com.holysteps.app.data.LinkCode
import com.holysteps.app.ui.components.QrScannerDialog
import com.holysteps.app.ui.theme.*

private val LinkTone = Color(0xFF60A5FA)
private val LinkRed = Color(0xFFEF4444)
private val LinkGreen = Color(0xFFE2BE76)   // one accent: gold (was green)

/**
 * Profile → "Link a computer": scan the QR code HolySteps shows in a browser on the person's computer, confirm, and
 * the phone sends its data straight to that browser (ComputerLink). Also opened by holysteps.org/link#… and
 * holysteps://link#… (MainActivity hands the code to ComputerLink before opening this screen).
 */
@Composable
fun LinkComputerScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val phase by ComputerLink.phase.collectAsState()
    val acct by Account.status.collectAsState()
    LaunchedEffect(Unit) { Account.refresh(context) }
    var scanning by remember { mutableStateOf(false) }
    var rationale by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf("") }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) scanning = true else scanError = "Camera access is needed to scan the computer code. Allow it in Android Settings, then try again."
    }

    // Leaving the screen with Back cancels whatever is happening (a transfer included) and forgets the code.
    val leave = { ComputerLink.cancel(); onBack() }
    BackHandler { leave() }

    fun startScan() {
        scanError = ""
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) scanning = true
        else rationale = true
    }

    if (rationale) AlertDialog(
        onDismissRequest = { rationale = false },
        containerColor = SolidSurface,
        title = { Text("Use the camera to scan", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = { Text("HolySteps uses your camera only to read the code on your computer's screen. Nothing is recorded or saved.", color = TextSecondary, fontSize = 14.sp) },
        confirmButton = { TextButton(onClick = { rationale = false; cameraPermission.launch(Manifest.permission.CAMERA) }) { Text("Continue", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { rationale = false }) { Text("Not now", color = TextMuted) } }
    )
    if (scanning) QrScannerDialog(
        onResult = { text ->
            scanning = false
            when (val k = com.holysteps.app.data.LinkScan.classify(text)) {
                com.holysteps.app.data.LinkScan.Kind.NotLink ->
                    scanError = "That isn't a HolySteps computer code. On your computer, open holysteps.org/app and choose to link your phone."
                else -> scanError = com.holysteps.app.data.LinkScan.take(k) ?: ""
            }
        },
        onDismiss = { scanning = false },
        linkCodes = false,
        hint = "Point your camera at the code on your computer's screen",
        normalize = false
    )

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("💻 LINK", "Link a computer", LinkTone, leave)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            val needsAccount = !acct.signedIn && (phase is ComputerLink.Phase.Idle || phase is ComputerLink.Phase.Confirm)
            when {
                needsAccount -> CareCard(tint = LinkTone) {
                    CareTitle("Sign in to link a computer")
                    Spacer(Modifier.height(6.dp))
                    Text("Your computer only accepts data from the same HolySteps account. Sign in on this phone with the username you use on the computer, then come back here.",
                        color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(10.dp))
                    CarePill("Sign in", LinkTone, Modifier.fillMaxWidth(), filled = true) { onNavigate("account") }
                }

                phase is ComputerLink.Phase.Idle -> CareCard(tint = LinkTone) {
                    CareTitle("See your HolySteps on your computer")
                    Spacer(Modifier.height(6.dp))
                    CareBullets(listOf(
                        "On your computer, open holysteps.org/app and choose to link your phone.",
                        "Scan the code it shows with this phone.",
                        "Your data goes straight to that browser, encrypted the whole way. It doesn't go through HolySteps' server, and nothing is sent until you tap Send.",
                    ), "✓", LinkTone)
                    Spacer(Modifier.height(10.dp))
                    CarePill("📷  Scan the code", LinkTone, Modifier.fillMaxWidth(), filled = true) { startScan() }
                    if (scanError.isNotEmpty()) Text(scanError, color = Warning, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }

                phase is ComputerLink.Phase.Confirm -> CareCard(tint = LinkTone) {
                    CareTitle("Send to this computer?")
                    Spacer(Modifier.height(6.dp))
                    Text("Send your HolySteps data to the computer that's showing this code? It goes straight to that browser, not through HolySteps' server.",
                        color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("This includes your health and cycle logs. Only send it to a computer you're using right now.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Cancel", LinkTone, Modifier.weight(1f)) { ComputerLink.cancel() }
                        CarePill("Send", LinkTone, Modifier.weight(1f), filled = true) { ComputerLink.send(context) }
                    }
                }

                phase is ComputerLink.Phase.Connecting || phase is ComputerLink.Phase.Sending || phase is ComputerLink.Phase.Finishing -> CareCard(tint = LinkTone) {
                    val pct = (phase as? ComputerLink.Phase.Sending)?.percent ?: if (phase is ComputerLink.Phase.Finishing) 100 else null
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        CareTitle(if (pct == null) "Connecting…" else "Sending $pct%")
                        Spacer(Modifier.height(10.dp))
                        if (pct == null) LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = LinkTone, trackColor = LinkTone.copy(alpha = 0.2f))
                        else LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth(), color = LinkTone, trackColor = LinkTone.copy(alpha = 0.2f))
                        Spacer(Modifier.height(8.dp))
                        Text(if (phase is ComputerLink.Phase.Finishing) "Checking on the computer…" else "Keep HolySteps open on both until it's done.",
                            color = TextSecondary, fontSize = 13.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    CarePill("Cancel", LinkRed, Modifier.fillMaxWidth()) { ComputerLink.cancel() }
                }

                phase is ComputerLink.Phase.Sent -> CareCard(tint = LinkGreen) {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        CareTitle("Sent to the browser")
                        Spacer(Modifier.height(6.dp))
                        Text("Your data is on your computer now. To update it later, choose Sync again on the computer and scan the new code.",
                            color = TextSecondary, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    CarePill("Done", LinkGreen, Modifier.fillMaxWidth(), filled = true) { ComputerLink.reset(); onBack() }
                }

                phase is ComputerLink.Phase.Failed -> CareCard(tint = LinkRed) {
                    Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
                        CareTitle("Couldn't send")
                        Spacer(Modifier.height(6.dp))
                        Text((phase as ComputerLink.Phase.Failed).message, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Close", LinkRed, Modifier.weight(1f)) { ComputerLink.reset(); onBack() }
                        CarePill("Try again", LinkTone, Modifier.weight(1f), filled = true) { ComputerLink.reset(); startScan() }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Your computer keeps it only while the page is open, unless you choose to keep it there. Don't use \"Keep on this computer\" on a shared computer.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp))
        }
    }
}
