package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.holysteps.app.health.HealthLogic
import com.holysteps.app.health.HealthSnapshot
import com.holysteps.app.health.HealthSync
import com.holysteps.app.health.Readiness
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun agoText(ms: Long): String {
    if (ms <= 0) return "never"
    val m = ((System.currentTimeMillis() - ms) / 60_000L).coerceAtLeast(0)
    return when {
        m < 1 -> "just now"
        m < 60 -> "$m min ago"
        m < 24 * 60 -> "${m / 60} h ago"
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(ms))
    }
}

/** Rings & watches: connect Health Connect, choose what it's used for, and see the latest numbers. */
@Composable
/** [insights]: sleep and heart numbers are open (the Fitness or Wellness plan); steps from a ring or watch are free. */
fun HealthConnectScreen(onBack: () -> Unit, onSync: (force: Boolean) -> Unit, insights: Boolean = true, onUnlock: () -> Unit = {}) {
    val ctx = LocalContext.current
    val ui by HealthSync.ui.collectAsState()
    val preview = LocalInspectionMode.current
    val scope = rememberCoroutineScope()
    // Also on coming back from Health Connect's own settings, where the person may have changed what is allowed.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { if (!preview) onSync(false) }
    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
            Column {
                Text("⌚ RINGS & WATCHES", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Your wearable, in HolySteps", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 40.dp)) {
            Text(
                "Oura, Samsung Galaxy Watch and Ring, Garmin, Pixel Watch, Fitbit and other rings and watches share their data with Health Connect on your phone. HolySteps reads it from there, with your permission.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
            )
            Spacer(Modifier.height(14.dp))
            when {
                !ui.checked -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurpleLight) }
                ui.support == HealthSync.Support.NOT_SUPPORTED -> InfoCard(
                    "Not available on this phone",
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) "Health Connect needs Android 9 or later." else "Health Connect isn't available here (it doesn't work in work profiles)."
                )
                ui.support == HealthSync.Support.NEEDS_APP -> {
                    InfoCard("Install Health Connect first", "It's a free app from Google that collects data from your ring and watch apps. After installing it, open your ring or watch app and turn on sharing with Health Connect, then come back here.")
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { HealthSync.openInstall(ctx) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) { Text("Get Health Connect") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { scope.launch { HealthSync.refresh(ctx) } }, modifier = Modifier.fillMaxWidth()) { Text("I've installed it") }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> ConnectedBody(ui, onSync, insights, onUnlock)
            }
        }
    }
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun ConnectedBody(ui: HealthSync.Ui, onSync: (force: Boolean) -> Unit, insights: Boolean, onUnlock: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDisconnect by remember { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { _ -> onSync(true) }
    val kinds = HealthSync.kinds()
    val missing = kinds.filter { it.first !in ui.granted }

    if (!ui.connected) {
        InfoCard("Connect your ring or watch", "First, in your ring or watch app (Oura, Samsung Health, Garmin Connect, Fitbit, and so on), turn on sharing with Health Connect. Then allow HolySteps to read it.")
        Spacer(Modifier.height(8.dp))
        // Why each kind is read, shown before Health Connect's own dialog (Play's Health Connect policy).
        HealthSync.reasons().forEach { Text("• $it", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp) }
        Spacer(Modifier.height(10.dp))
        Button(onClick = { request.launch(HealthSync.permissions()) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)) {
            Text("Connect with Health Connect", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(8.dp))
        Text("HolySteps only reads. It never writes to Health Connect or changes your data there.", color = TextSubtle, fontSize = 11.sp)
        return
    }

    // ── Connected ──
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GreenPrimary.copy(alpha = 0.14f)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("✅", fontSize = 18.sp); Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Connected", color = TextPrimary, fontWeight = FontWeight.Bold)
            val src = ui.snapshot?.sources.orEmpty()
            Text(if (src.isNotEmpty()) "Data from ${src.joinToString(", ")}" else "No data yet. Check sharing is on in your ring or watch app.", color = TextMuted, fontSize = 12.sp)
            // Steps are only taken from ring, watch and band apps HolySteps knows: say so when another app wrote some.
            val skipped = ui.snapshot?.stepSourcesIgnored.orEmpty()
            if (skipped.isNotEmpty()) Text("Steps from ${skipped.joinToString(", ")} aren't counted. HolySteps counts steps from the ring and watch apps it knows.", color = TextSubtle, fontSize = 11.sp)
            Text("Updated ${agoText(ui.lastSyncAt)}", color = TextSubtle, fontSize = 11.sp)
        }
        if (ui.syncing) CircularProgressIndicator(Modifier.size(20.dp), color = PurpleLight, strokeWidth = 2.dp)
        else IconButton(onClick = { onSync(true) }) { Icon(Icons.Default.Refresh, contentDescription = com.holysteps.app.i18n.tr("Update now"), tint = PurpleLight) }
    }
    ui.error?.let { Spacer(Modifier.height(6.dp)); Text(it, color = Warning, fontSize = 12.sp) }

    ui.snapshot?.let {
        Spacer(Modifier.height(10.dp))
        HealthDataReceipt(it, ui.useSteps)
    }

    // Reading while HolySteps is closed: group goals stay current with the ring or watch.
    if (!ui.background && HealthSync.backgroundDeclared(ctx)) {
        Spacer(Modifier.height(10.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(PurpleLight.copy(alpha = 0.10f)).padding(12.dp)) {
            Text("Keep counting while HolySteps is closed", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Spacer(Modifier.height(2.dp))
            Text("Every 15 minutes HolySteps reads your ring or watch steps, so your groups see your walking even when the phone sits on the couch. Your day still takes the higher of phone and ring, never both.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = { request.launch(HealthSync.backgroundPermission()) }) { Text("Allow", color = PurpleLight, fontWeight = FontWeight.Bold) }
        }
    }

    Spacer(Modifier.height(14.dp))
    ui.snapshot?.let { WearableNumbers(it, insights, onUnlock) }

    Spacer(Modifier.height(14.dp))
    Text("Use it for", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    ToggleRow("Steps", "Count your ring or watch's steps when they're more than your phone's (never added on top). Your daily total counts in leagues and duels as usual.", ui.useSteps) {
        HealthSync.setUseSteps(ctx, it); if (it) onSync(false)
    }
    ToggleRow("Coach insights", "Let the coach see a short summary: last night's sleep, resting heart rate, HRV and recent workouts.", ui.coachUse) {
        HealthSync.setCoachUse(ctx, it)
    }

    Spacer(Modifier.height(14.dp))
    Text("Allowed", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Text(kinds.filter { it.first in ui.granted }.joinToString(", ") { it.second }.ifBlank { "Nothing yet" }, color = TextPrimary, fontSize = 13.sp)
    if (missing.isNotEmpty()) {
        Spacer(Modifier.height(6.dp))
        val reasons = HealthSync.reasons()
        kinds.forEachIndexed { i, k -> if (k.first !in ui.granted) reasons.getOrNull(i)?.let { Text("• $it", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp) } }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = { request.launch(HealthSync.permissions()) }, modifier = Modifier.fillMaxWidth()) {
            Text("Allow more: ${missing.joinToString(", ") { it.second.lowercase(Locale.US) }}", textAlign = TextAlign.Center)
        }
    }
    Spacer(Modifier.height(8.dp))
    TextButton(onClick = { HealthSync.openSettings(ctx) }) { Text("Manage in Health Connect settings", color = PurpleLight) }
    TextButton(onClick = { confirmDisconnect = true }) { Text("Disconnect", color = Warning) }
    Spacer(Modifier.height(8.dp))
    Text(
        "Your health data stays on your phone. HolySteps doesn't upload it; only your daily step total counts in leagues, as it does from the phone. Suggestions here are not medical advice.",
        color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp
    )

    if (confirmDisconnect) {
        AlertDialog(
            onDismissRequest = { confirmDisconnect = false },
            title = { Text("Disconnect your ring and watch?") },
            text = { Text("HolySteps will stop reading from Health Connect and forget the last numbers it read. Steps already counted stay counted.") },
            confirmButton = { TextButton(onClick = { confirmDisconnect = false; scope.launch { HealthSync.disconnect(ctx) } }) { Text("Disconnect") } },
            dismissButton = { TextButton(onClick = { confirmDisconnect = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(14.dp)) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        Text(body, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            Text(sub, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.width(8.dp))
        Switch(checked = on, onCheckedChange = onChange)
    }
}

/** A plain-language audit trail: what was measured, what was selected, and what was not combined. */
@Composable
private fun HealthDataReceipt(s: HealthSnapshot, useWearable: Boolean) {
    val receipt = HealthLogic.stepReceipt(s.phoneStepsToday, s.stepsToday, s.stepSources, useWearable)
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(14.dp)) {
        Text("How today's data was chosen", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(10.dp))
        Text("MEASURED", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.1.sp)
        Text(receipt.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(receipt.detail, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        s.sleep?.let {
            Spacer(Modifier.height(9.dp))
            Text("Sleep: ${HealthLogic.formatMinutes(it.minutes)} from ${it.source.ifBlank { "your connected health app" }}. HolySteps uses the main overnight session; it does not add a nap or a second app's copy on top.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(10.dp))
        Text("Measured = read from a device · Reported by you = something you entered · Estimated = a suggestion, never a measurement.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

/** Sleep, heart and step numbers from the wearable, with the walk suggestion. Without [insights], only the steps. */
@Composable
fun WearableNumbers(s: HealthSnapshot, insights: Boolean = true, onUnlock: () -> Unit = {}) {
    val (ready, reasons) = HealthLogic.readiness(s)
    if (!insights) {
        s.stepsToday?.let {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp)) {
                Text("👣", fontSize = 18.sp)
                Text("%,d".format(Locale.US, it), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("wearable's measured steps", color = TextMuted, fontSize = 11.sp)
            }
            Spacer(Modifier.height(10.dp))
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GoldPrimary.copy(alpha = 0.14f)).clickable(onClick = onUnlock).padding(12.dp)
        ) {
            Text("👑 Sleep, heart and your walk suggestion", color = TextPrimary, fontWeight = FontWeight.Bold)
            Text("Last night's sleep, resting heart rate, HRV and whether today is for an easy or a normal walk come with the Fitness or Wellness plan.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        return
    }
    if (ready != Readiness.UNKNOWN) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(if (ready == Readiness.STEADY) GreenPrimary.copy(alpha = 0.12f) else GoldPrimary.copy(alpha = 0.14f)).padding(12.dp)
        ) {
            Text(if (ready == Readiness.STEADY) "🌤️ Steady today" else "🌿 Go easier today", color = TextPrimary, fontWeight = FontWeight.Bold)
            Text(
                if (ready == Readiness.STEADY) (if (HealthLogic.betterThanUsual(s)) "Your heart numbers look better than usual. A normal or slightly longer walk is a good fit."
                    else "Your sleep and heart numbers look like your usual. A normal walk is a good fit.")
                else reasons.joinToString(" · ") + ". A gentler walk and an early night may help.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
        }
        Spacer(Modifier.height(10.dp))
    }
    val tiles = buildList {
        s.sleep?.let { add(Triple("😴", HealthLogic.formatMinutes(it.minutes), if (it.hasStages) "sleep · deep ${HealthLogic.formatMinutes(it.deepMin)}, REM ${HealthLogic.formatMinutes(it.remMin)}" else "sleep last night")) }
        s.restingHr?.let { add(Triple("❤️", "$it bpm", "resting" + (s.restingHrBaseline?.let { b -> " · usual $b" } ?: ""))) }
        s.hrvMs?.let { add(Triple("〰️", "$it ms", "HRV" + (s.hrvBaseline?.let { b -> " · usual $b" } ?: ""))) }
        s.spo2?.let { add(Triple("🫁", "%.0f%%".format(Locale.US, it), "blood oxygen")) }
        s.stepsToday?.let { add(Triple("👣", "%,d".format(Locale.US, it), "wearable's measured steps")) }
        s.avgHrToday?.let { add(Triple("💓", "$it bpm", "average heart rate today")) }
    }
    tiles.chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
            row.forEach { (e, v, l) ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp)) {
                    Text(e, fontSize = 18.sp)
                    Text(v, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(l, color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
    if (s.workouts.isNotEmpty()) {
        Text("Recent workouts", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        s.workouts.take(5).forEach { w ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(w.emoji, fontSize = 16.sp); Spacer(Modifier.width(8.dp))
                Text(w.label, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${w.minutes} min · ${SimpleDateFormat("EEE h:mm a", Locale.US).format(Date(w.startMs))}", color = TextSubtle, fontSize = 11.sp)
            }
        }
    }
}

/** On the Fitness tab: the wearable's numbers when connected, or a short invitation to connect one. */
@Composable
fun WearableCard(onOpen: () -> Unit, modifier: Modifier = Modifier, insights: Boolean = true) {
    val ui by HealthSync.ui.collectAsState()
    val ctx = LocalContext.current
    val preview = LocalInspectionMode.current
    LaunchedEffect(Unit) { if (!preview) HealthSync.refresh(ctx) }
    if (!ui.checked || ui.support == HealthSync.Support.NOT_SUPPORTED) return
    val s = ui.snapshot
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(16.dp)).clickable(onClick = onOpen).padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⌚", fontSize = 18.sp); Spacer(Modifier.width(8.dp))
            Text(if (ui.connected) "From your ring & watch" else "Connect your ring or watch", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text("›", color = TextSubtle, fontSize = 20.sp)
        }
        if (!ui.connected || s == null) {
            Text("Oura, Galaxy Watch and Ring, Garmin, Pixel Watch, Fitbit and more, through Health Connect.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        } else {
            val parts = listOfNotNull(
                s.sleep?.takeIf { insights }?.let { "😴 ${HealthLogic.formatMinutes(it.minutes)}" },
                s.restingHr?.takeIf { insights }?.let { "❤️ $it bpm" },
                s.hrvMs?.takeIf { insights }?.let { "〰️ HRV $it" },
                s.stepsToday?.let { "👣 ${"%,d".format(Locale.US, it)}" }
            )
            Text(parts.joinToString("   ").ifBlank { "No new data yet." }, color = TextPrimary, fontSize = 13.sp)
            if (insights) {
                val (ready, _) = HealthLogic.readiness(s)
                if (ready == Readiness.TAKE_IT_EASY) Text("🌿 Your body may want an easier walk today.", color = GoldText, fontSize = 12.sp)
            } else if (s.sleep != null || s.restingHr != null) {
                Text("👑 Sleep and heart: with Fitness or Wellness", color = GoldText, fontSize = 12.sp)
            }
        }
    }
}
