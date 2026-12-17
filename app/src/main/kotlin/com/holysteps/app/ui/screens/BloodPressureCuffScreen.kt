package com.holysteps.app.ui.screens

import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

// ═════════════════════════════════════════════════════════════════════════════
// Connect a Bluetooth blood-pressure cuff: scan, pick it, connect, take a reading on the cuff, see it here and save it to the
// same blood-pressure log that typed readings go to. Read only; everything stays on the phone.
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun BloodPressureCuffScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val ui by BloodPressureCuffLink.ui.collectAsState()
    var denied by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }
    var btOff by remember { mutableStateOf(false) }
    val live = ui.phase == LinkPhase.CONNECTED || ui.phase == LinkPhase.CONNECTING
    DisposableEffect(Unit) { onDispose { BloodPressureCuffLink.reset() } }

    fun scan() { asked = true; btOff = false; BloodPressureCuffLink.startScan(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) { denied = false; scan() } else denied = true
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) scan() else btOff = true }
    fun onScanTap() {
        when {
            !TreadmillLink.hasBluetoothHardware(ctx) -> scan()
            !TreadmillLink.hasBlePermissions(ctx) -> permLauncher.launch(TreadmillLink.requiredPermissions())
            !TreadmillLink.bluetoothOn(ctx) -> runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }.onFailure { btOff = true }
            else -> scan()
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(48.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Blood-pressure cuff", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Connect a Bluetooth cuff and save its readings.", color = TextMuted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Everything stays on your phone. HolySteps only reads from your cuff and never controls it.", color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(14.dp))

            if (live) {
                ConnectCard(if (ui.phase == LinkPhase.CONNECTING) "Connecting to" else "Connected to", ui.deviceName) {
                    if (ui.phase == LinkPhase.CONNECTED) {
                        Text(if (ui.ready) "Ready. Put the cuff on and start a measurement on the cuff." else "Getting ready…", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                        ui.livePressure?.let { Text("Cuff pressure: $it mmHg", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                        if (ui.message.isNotBlank()) Note(ui.message, error = true)
                    }
                    ActionButton("Disconnect", filled = false) { BloodPressureCuffLink.disconnect() }
                }
            } else {
                ConnectCard("Find your cuff", "Switch the cuff on. If it has a Bluetooth or pairing button, press it. Then scan.") {
                    if (ui.phase == LinkPhase.ERROR && ui.message.isNotBlank()) Note(ui.message, error = true)
                    if (ui.phase == LinkPhase.LOST && ui.message.isNotBlank()) Note(ui.message)
                    if (btOff) Note("Bluetooth is off. Turn it on, then try again.", error = true)
                    if (denied) {
                        Note("Nearby devices is off for HolySteps. Allow it in Settings to find your cuff.", error = true)
                        ActionButton("Open settings", filled = false) {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    }
                    ActionButton(if (ui.phase == LinkPhase.SCANNING) "Searching…" else if (asked) "Try again" else "Scan for cuffs", enabled = ui.phase != LinkPhase.SCANNING) { onScanTap() }
                    ui.devices.forEach { d -> CuffRow(d) { BloodPressureCuffLink.connect(ctx, d) } }
                    if (asked && ui.phase != LinkPhase.SCANNING && ui.devices.isEmpty() && ui.phase != LinkPhase.ERROR && !denied && !btOff) {
                        Note("No cuffs found. Switch the cuff on and keep it close. If it has a pairing button, press it. Some cuffs must be paired in your phone's Bluetooth settings first, and many allow only one connection, so close other apps that use it. A cuff that works only with its maker's own app cannot be found here: you can still type your readings in.")
                    }
                }
            }

            if (ui.items.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Text("Readings from your cuff", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Spacer(Modifier.height(8.dp))
                ui.items.forEach { item -> CuffReadingCard(item); Spacer(Modifier.height(10.dp)) }
            }
            Spacer(Modifier.height(16.dp))
            Text("Home readings help your doctor; they don't diagnose. In an emergency, call your local emergency number.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(100.dp))
        }
    }
}

@Composable
private fun CuffRow(d: CuffDevice, onTap: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)).clickable(onClick = onTap).padding(14.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(when { d.rssi == null -> "Bluetooth"; d.rssi >= -60 -> "Bluetooth · strong signal"; d.rssi >= -80 -> "Bluetooth · good signal"; else -> "Bluetooth · weak signal" }, color = TextMuted, fontSize = 11.sp)
        }
        Text("Connect", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun CuffReadingCard(item: CuffItem) {
    val ctx = LocalContext.current
    val r = item.reading
    val fmt = remember { DateTimeFormatter.ofPattern("EEE MMM d · h:mm a", Locale.US) }
    val ok = BpParser.saveable(r)
    GlassCard(Modifier.fillMaxWidth()) {
        Text(Instant.ofEpochMilli(item.atMs).atZone(ZoneId.systemDefault()).format(fmt), color = TextMuted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (r.sys != null && r.dia != null) "${r.sys}/${r.dia}" else "—", color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.width(6.dp))
            Text("mmHg", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
            BpParser.pulseOrNull(r)?.let { Text("   ♥ $it", color = TextSecondary, fontSize = 15.sp, modifier = Modifier.padding(bottom = 5.dp)) }
        }
        r.status?.let { s ->
            if (s.bodyMovement) Note("You moved during this reading, so it may be off. Sit still and take it again.")
            if (s.cuffLoose) Note("The cuff was loose. Fit it snugly on your bare upper arm and take it again.")
            if (s.badPosition) Note("The cuff was not at heart level. Rest your arm at heart level and take it again.")
            if (s.irregularPulse) Note("The cuff noticed an uneven pulse. If you see this often, tell your doctor.")
        }
        Spacer(Modifier.height(6.dp))
        when {
            item.saved -> Text("Saved to your blood-pressure log.", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            !ok -> Note("This reading cannot be saved because the numbers are outside what a home cuff normally gives. Take it again.")
            else -> ActionButton("Save to my log") {
                BloodPressure.add(ctx, BloodPressure.Reading(item.atMs, r.sys!!, r.dia!!, BpParser.pulseOrNull(r), "Bluetooth cuff"))
                BloodPressureCuffLink.markSaved(item)
            }
        }
    }
}
