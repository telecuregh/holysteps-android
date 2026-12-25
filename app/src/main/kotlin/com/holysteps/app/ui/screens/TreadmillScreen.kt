package com.holysteps.app.ui.screens

import com.holysteps.app.data.hasAnyPlan
import android.app.Activity
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.holysteps.app.data.*
import com.holysteps.app.health.HealthSync
import com.holysteps.app.health.ImportableWorkout
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

// ═════════════════════════════════════════════════════════════════════════════
// Treadmill: three ways to connect (Bluetooth, Wi-Fi, From an app) plus typing it in. Everything stays on the phone; the
// screen only reads from the treadmill and never controls it.
// ═════════════════════════════════════════════════════════════════════════════

@Composable
fun TreadmillScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val link by TreadmillLink.ui.collectAsState()
    val unit = state.user.distanceUnit
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.walkBody) { TreadmillLink.begin(state.walkBody) }
    DisposableEffect(Unit) { onDispose { TreadmillLink.stopScan(); TreadmillLink.stopWifiSearch() } }
    var saved by remember { mutableStateOf<String?>(null) }       // a note after a save
    var denied by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf(false) }               // a search was run at least once
    val live = link.phase == LinkPhase.CONNECTED || link.phase == LinkPhase.CONNECTING || link.phase == LinkPhase.LOST

    // Keep the screen on while a treadmill is connected, and let the clock move between notifications.
    val view = LocalView.current
    DisposableEffect(link.phase) { view.keepScreenOn = link.phase == LinkPhase.CONNECTED; onDispose { view.keepScreenOn = false } }
    LaunchedEffect(link.phase) { while (link.phase == LinkPhase.CONNECTED) { delay(1000); TreadmillLink.refresh() } }

    fun scan() { asked = true; saved = null; TreadmillLink.startScan(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) { denied = false; scan() } else denied = true
    }
    val enableLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r -> if (r.resultCode == Activity.RESULT_OK) scan() }
    fun onScanTap() {
        saved = null
        when {
            !TreadmillLink.hasBluetoothHardware(ctx) -> scan()
            !TreadmillLink.hasBlePermissions(ctx) -> permLauncher.launch(TreadmillLink.requiredPermissions())
            !TreadmillLink.bluetoothOn(ctx) -> runCatching { enableLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }.onFailure { scan() }
            else -> scan()
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(48.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = { if (live) TreadmillLink.stop(); onBack() }).padding(end = 12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Treadmill", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Connect your treadmill or enter it yourself.", color = TextMuted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(16.dp))
            Text("Everything stays on your phone. HolySteps only reads from your treadmill and never controls it.", color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(14.dp))

            if (saved != null) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Saved", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(saved ?: "", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("It is in your walk history and counts toward your week.", color = TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
            }

            if (live) {
                LiveCard(link, unit, state.walkBody,
                    onStop = { TreadmillLink.stop() },
                    onSave = {
                        val rec = TreadmillLink.record("tm" + System.currentTimeMillis())
                        if (rec == null) { saved = null } else viewModel.saveTreadmillSession(rec, creditSteps = true) { ok ->
                            if (ok) { saved = rec.distanceM.let { "${unit.distanceText(it / 1000.0, 2)}, ${rec.activeSec / 60} min"}; TreadmillLink.reset() }
                        }
                    },
                    onDiscard = { TreadmillLink.reset() })
            } else {
                if (!state.user.hasAnyPlan()) {
                    ConnectCard("Connected workouts · Any plan", "Track a session live over Bluetooth or Wi-Fi, or import a saved workout. Manual entry stays free.") {
                        ActionButton("View plans") { viewModel.showUpgrade(com.holysteps.app.data.UpgradeChoice.Treadmill) }
                    }
                } else {
                // 1. Bluetooth
                ConnectCard("Bluetooth", "Find your treadmill nearby and watch your workout live.") {
                    if (link.phase == LinkPhase.ERROR && link.message.isNotBlank()) Note(link.message, error = true)
                    if (denied) {
                        Note("Nearby devices is off for HolySteps. Allow it in Settings to find your treadmill.", error = true)
                        ActionButton("Open settings", filled = false) {
                            runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }
                    }
                    ActionButton(if (link.phase == LinkPhase.SCANNING) "Searching…" else if (asked) "Try again" else "Scan for treadmills", enabled = link.phase != LinkPhase.SCANNING) { onScanTap() }
                    val ble = link.devices.filter { !it.wifi }
                    ble.forEach { d -> DeviceRow(d, unit) { TreadmillLink.connect(ctx, d) } }
                    if (asked && link.phase != LinkPhase.SCANNING && ble.isEmpty() && link.phase != LinkPhase.ERROR) {
                        Note("No treadmills found. Wake the treadmill (step on the belt or press a key). Many treadmills allow only one connection, so close other apps that use it, then try again.")
                    }
                }
                Spacer(Modifier.height(12.dp))
                // 2. Wi-Fi
                ConnectCard("Wi-Fi", "A few treadmills share live data on your home network (Wahoo Direct Connect). Most treadmills only use Wi-Fi to talk to their own app: for those, use From an app below.") {
                    ActionButton(if (link.wifiSearching) "Searching…" else "Search my network", filled = false, enabled = !link.wifiSearching) { saved = null; TreadmillLink.startWifiSearch(ctx) }
                    val wifi = link.devices.filter { it.wifi }
                    wifi.forEach { d -> DeviceRow(d, unit) { TreadmillLink.connect(ctx, d) } }
                    if (!link.wifiSearching && wifi.isEmpty()) Text("Nothing found yet. Your phone and treadmill must be on the same Wi-Fi.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(12.dp))
                // 3. From an app
                FromAppCard(viewModel, state, scope) { note -> saved = note }
                Spacer(Modifier.height(12.dp))
                }
                // 4. By hand
                ManualCard(viewModel, state) { note -> saved = note }
            }
            Spacer(Modifier.height(100.dp))
        }
    }
}

// ── Pieces ───────────────────────────────────────────────────────────────────

@Composable
internal fun ConnectCard(title: String, about: String, content: @Composable ColumnScope.() -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(2.dp))
        Text(about, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(10.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
internal fun Note(text: String, error: Boolean = false) {
    Text(text, color = if (error) Color(0xFFF87171) else TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
}

@Composable
internal fun ActionButton(label: String, filled: Boolean = true, enabled: Boolean = true, onClick: () -> Unit) {
    val colors = if (filled) ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        else ButtonDefaults.outlinedButtonColors(contentColor = GoldText)
    val shape = RoundedCornerShape(14.dp)
    if (filled) Button(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = shape, colors = colors) {
        Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = HarmonyOnGold)
    } else OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = shape, colors = colors) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = GoldText)
    }
}

@Composable
private fun DeviceRow(d: TreadmillDevice, unit: DistanceUnit, onTap: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)).clickable(onClick = onTap).padding(14.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(d.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            Text(if (d.wifi) "Wi-Fi" else signalWord(d.rssi), color = TextMuted, fontSize = 11.sp)
        }
        Text("Connect", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

private fun signalWord(rssi: Int?): String = when { rssi == null -> "Bluetooth"; rssi >= -60 -> "Bluetooth · strong signal"; rssi >= -80 -> "Bluetooth · good signal"; else -> "Bluetooth · weak signal" }

@Composable
private fun Stat(label: String, value: String, unitLabel: String, modifier: Modifier = Modifier) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.06f)).padding(14.dp)) {
        Text(label, color = TextMuted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(value, color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            if (unitLabel.isNotBlank()) { Spacer(Modifier.width(4.dp)); Text(unitLabel, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 5.dp)) }
        }
    }
}

private fun speedUnit(u: DistanceUnit) = if (u == DistanceUnit.MILES) "mph" else "km/h"

@Composable
private fun LiveCard(link: LinkUi, unit: DistanceUnit, body: WalkBody, onStop: () -> Unit, onSave: () -> Unit, onDiscard: () -> Unit) {
    val l = link.live
    val connected = link.phase == LinkPhase.CONNECTED
    GlassCard(Modifier.fillMaxWidth()) {
        when (link.phase) {
            LinkPhase.CONNECTING -> { Text("Connecting to", color = TextMuted, fontSize = 12.sp); Text(link.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            LinkPhase.CONNECTED -> { Text("Connected to", color = TextMuted, fontSize = 12.sp); Text(link.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
            else -> { Text("Disconnected from", color = TextMuted, fontSize = 12.sp); Text(link.deviceName, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp) }
        }
        if (link.message.isNotBlank()) { Spacer(Modifier.height(6.dp)); Note(link.message) }
        if (connected && !link.gotData && link.message.isBlank()) { Spacer(Modifier.height(6.dp)); Note("Connected. Start the belt and your numbers appear here.") }
    }
    if (link.phase == LinkPhase.CONNECTING) return
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Time", formatClock(l.elapsedSec), "", Modifier.weight(1f))
        Stat("Speed", l.speedKmh?.let { formatSpeed(it, unit) } ?: "--", speedUnit(unit), Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Distance", unit.valueText(l.distanceM / 1000.0, 2), unit.short, Modifier.weight(1f))
        Stat("Incline", l.inclinePct?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--", "%", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Stat("Heart rate", l.heartRate?.toString() ?: "--", "bpm", Modifier.weight(1f))
        Stat("Calories", l.kcal.toString(), "kcal", Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.06f)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Steps (estimated)", color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text("%,d".format(l.steps), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    }
    Spacer(Modifier.height(14.dp))
    if (connected) ActionButton("Stop", filled = false) { onStop() }
    else {
        ActionButton("Save", enabled = l.elapsedSec >= 30 && l.distanceM >= 10) { onSave() }
        Spacer(Modifier.height(8.dp))
        ActionButton("Discard", filled = false) { onDiscard() }
        if (l.elapsedSec < 30 || l.distanceM < 10) { Spacer(Modifier.height(6.dp)); Note("Too little was recorded to save (at least 30 seconds and a few steps of belt).") }
    }
}

@Composable
private fun FromAppCard(viewModel: AppViewModel, state: AppState, scope: kotlinx.coroutines.CoroutineScope, onSaved: (String) -> Unit) {
    val ctx = LocalContext.current
    val unit = state.user.distanceUnit
    var workouts by remember { mutableStateOf<List<ImportableWorkout>?>(null) }
    var msg by remember { mutableStateOf("") }
    val have = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && HealthSync.ready(ctx)
    val existing = state.walkRecords.map { it.id }.toSet()
    fun load() { scope.launch {
        val w = HealthSync.treadmillWorkouts(ctx)
        if (w == null) msg = "HolySteps cannot read workouts yet. Allow it in Health Connect and try again."
        else { workouts = w; msg = if (w.isEmpty()) "No walks or runs from the last 14 days were found. Finish a workout in your treadmill app, make sure it shares with Health Connect, then try again." else "" }
    } }
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        if (granted.any { it.endsWith("READ_EXERCISE") }) load()
        else msg = "Without permission to read workouts there is nothing to import."
    }
    ConnectCard("From an app", "Peloton, iFit, Kinomap, Zwift, Samsung Health, Garmin and other apps can share a finished workout through Health Connect. Choose one to add it here. HolySteps only reads and never writes.") {
        if (!have) Note("Health Connect is not available on this phone. Install or update it from Google Play, or enter your workout yourself below.")
        else ActionButton("Choose a workout", filled = false) { msg = ""; request.launch(HealthSync.workoutImportPermissions()) }
        if (msg.isNotBlank()) Note(msg)
        workouts?.forEach { w ->
            val id = com.holysteps.app.data.TreadmillRecords.importId(w.key)
            val done = id in existing
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)).padding(14.dp)) {
                Text(w.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(w.startMs)), color = TextMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(formatMinutes(((w.endMs - w.startMs) / 1000).toInt()), color = TextSecondary, fontSize = 12.sp)
                    w.distanceM?.let { Text(unit.distanceText(it / 1000.0, 2), color = TextSecondary, fontSize = 12.sp) }
                    w.avgHr?.let { Text("$it bpm", color = TextSecondary, fontSize = 12.sp) }
                }
                Text(w.source, color = TextSubtle, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                if (done) Text("Already added", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                else if (w.distanceM == null && w.steps == null) Text("No distance or steps shared, so it cannot be added.", color = TextMuted, fontSize = 12.sp)
                else Text("Add to my walks", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.clickable {
                    val rec = com.holysteps.app.data.TreadmillRecords.fromImport(w.key, w.startMs, w.endMs, w.distanceM, w.steps, state.walkBody)
                    if (rec == null) msg = "That workout is too short or has no distance to add."
                    else viewModel.saveTreadmillSession(rec, creditSteps = false) { ok -> if (ok) onSaved("${unit.distanceText(rec.distanceM / 1000.0, 2)}, ${rec.activeSec / 60} min") else msg = "Could not save. Try again." }
                }.padding(vertical = 6.dp))
            }
        }
    }
}

@Composable
private fun ManualCard(viewModel: AppViewModel, state: AppState, onSaved: (String) -> Unit) {
    val unit = state.user.distanceUnit
    var speed by remember { mutableStateOf("") }
    var incline by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf("") }
    var dist by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    val perKm = if (unit == DistanceUnit.MILES) KM_TO_MILES else 1.0
    @Composable fun field(v: String, label: String, onChange: (String) -> Unit) =
        OutlinedTextField(value = v, onValueChange = { onChange(it.take(7)); err = "" }, label = { Text(label) }, singleLine = true, keyboardOptions = kb, modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary))
    ConnectCard("Enter it yourself", "No connection needed. Type what the treadmill showed.") {
        field(speed, if (unit == DistanceUnit.MILES) "Speed (mph)" else "Speed (km/h)") { speed = it }
        field(incline, "Incline (%)") { incline = it }
        field(minutes, "Minutes") { minutes = it }
        field(dist, if (unit == DistanceUnit.MILES) "Distance (mi, optional)" else "Distance (km, optional)") { dist = it }
        if (err.isNotBlank()) Note(err, error = true)
        ActionButton("Save") {
            val m = parseTypedNumber(minutes)?.toInt() ?: 0
            val sp = parseTypedNumber(speed)?.div(perKm) ?: 0.0
            val d = parseTypedNumber(dist)?.takeIf { it > 0 }?.let { (it / perKm * 1000.0).toInt() }
            val rec = com.holysteps.app.data.TreadmillRecords.fromTyped("tm" + System.currentTimeMillis(), System.currentTimeMillis(), m, sp, parseTypedNumber(incline) ?: 0.0, d, state.walkBody)
            if (rec == null) err = "Enter the minutes, and either the speed or the distance."
            else viewModel.saveTreadmillSession(rec, creditSteps = true) { ok ->
                if (ok) { speed = ""; incline = ""; minutes = ""; dist = ""; onSaved("${unit.distanceText(rec.distanceM / 1000.0, 2)}, ${rec.activeSec / 60} min") } else err = "Could not save. Try again."
            }
        }
        Text("Steps are estimated from the distance and your stride.", color = TextSubtle, fontSize = 11.sp)
    }
}
