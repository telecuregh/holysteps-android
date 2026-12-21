package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyIconBadge
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun dayStartMs(ymd: String): Long =
    runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd)?.time }.getOrNull() ?: 0L

@Composable
fun WalkDateStrip(state: AppState, onOpenWalk: (String) -> Unit) {
    val today = todayString()
    val days = remember(today) { lastNDates(today, 14) }
    var selected by remember(today) { mutableStateOf(today) }
    val scroll = rememberScrollState()
    LaunchedEffect(Unit) { scroll.scrollTo(scroll.maxValue) }
    val goal = state.user.stepGoal.coerceAtLeast(1)
    val unit = state.user.distanceUnit

    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        Text(
            SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(dayStartMs(selected))),
            color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 20.dp)
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(scroll).padding(horizontal = 14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            days.forEach { d ->
                val steps = if (d == today) state.todaySteps else state.stepHistory[d] ?: 0
                val progress = (steps.toFloat() / goal).coerceIn(0f, 1f)
                val sel = d == selected
                val hasWalk = state.walkRecords.any { recordDate(it) == d }
                Column(
                    Modifier.width(48.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) HarmonyGoldButton.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { selected = d }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(dayOfWeekName(d).take(3), color = if (sel) GoldText else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.fillMaxSize()) {
                            val sw = 3.dp.toPx()
                            drawArc(HarmonyRingBody.copy(alpha = 0.18f), -90f, 360f, false, topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), style = Stroke(sw))
                            if (progress > 0f) drawArc(if (progress >= 1f) HarmonyRingBody else HarmonyPeachItalic, -90f, 360f * progress, false,
                                topLeft = androidx.compose.ui.geometry.Offset(sw / 2, sw / 2), size = Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                        }
                        Text(d.takeLast(2).trimStart('0'), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(Modifier.size(5.dp).clip(CircleShape).background(if (hasWalk) HarmonyRingMind else Color.Transparent))
                }
            }
        }

        val steps = if (selected == today) state.todaySteps else state.stepHistory[selected] ?: 0
        val walks = state.walkRecords.filter { recordDate(it) == selected }.sortedBy { it.startMs }
        val now = System.currentTimeMillis()
        val episodes = episodesOnDay(state.activityLog, dayStartMs(selected), now)
        GlassCard(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (selected == today) "Today" else SimpleDateFormat("EEEE, MMM d", Locale.US).format(Date(dayStartMs(selected))),
                    color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f)
                )
                Text("%,d steps".format(steps), color = GreenText, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Text(if (steps >= goal) "Goal reached ✓" else "${steps * 100 / goal}% of your ${"%,d".format(goal)} goal", color = TextMuted, fontSize = 12.sp)
            if (walks.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Text("Walks", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                walks.forEach { WalkRow(it, unit, onOpenWalk, fitnessFaithOn(state), state.walkShowPace) }
            }
            if (episodes.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("What your phone noticed", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                episodes.forEach { e ->
                    val t = SimpleDateFormat("h:mm a", Locale.US).format(Date(e.startMs))
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("${e.kind.emoji} ${e.kind.label}", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(
                            "$t · ${if (e.isOpen) "now" else formatMinutes(e.durationSec(now))}" + (if (e.kind.onFoot && e.steps > 0) " · %,d steps".format(e.steps) else ""),
                            color = TextMuted, fontSize = 12.sp
                        )
                    }
                }
            }
            if (walks.isEmpty() && episodes.isEmpty() && selected != today) {
                Spacer(Modifier.height(6.dp))
                Text("Nothing was recorded on this day apart from your steps.", color = TextSubtle, fontSize = 12.sp)
            }
        }
    }
}

@Composable
fun AutoTrackCard(viewModel: AppViewModel, state: AppState) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
    val hasActivity = remember(tick) { WalkRecorder.hasActivityPermission(ctx) }
    val hasFine = remember(tick) { WalkRecorder.hasFineLocation(ctx) }
    val hasBg = remember(tick) { WalkRecorder.hasBackgroundLocation(ctx) }
    val canRequestBackground = !com.holysteps.app.data.WebPayments.viaPlay
    val available = remember { ActivityDetector.isAvailable(ctx) }
    val p = state.autoPrefs
    var disclosure by remember { mutableStateOf(false) }

    val actLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++; ActivityDetector.syncAsync(ctx) }
    val bgLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val fineLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        if (canRequestBackground && WalkRecorder.hasFineLocation(ctx) && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
    }

    val last = state.activityLog.lastOrNull()
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HarmonyIconBadge(icon = Icons.Outlined.Sensors, tint = HarmonyRingMind, size = 36.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Always listening", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(
                    when {
                        !p.detect -> "Off. Turn it on to have walks, runs and drives noticed for you."
                        !hasActivity -> "Allow Physical activity so the phone can notice when you move."
                        !available -> "Needs Google Play services, which this phone doesn't have."
                        else -> "Your phone notices walking, running, cycling and driving, even with the app closed."
                    },
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
        if (!hasActivity && p.detect) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { if (android.os.Build.VERSION.SDK_INT >= 29) actLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
            ) { Text("Allow physical activity", color = PremiumText) }
        }
        if (last != null && p.detect) {
            val ago = ((System.currentTimeMillis() - (if (last.isOpen) System.currentTimeMillis() else last.endMs)) / 60_000L).toInt()
            Spacer(Modifier.height(8.dp))
            Text(
                "Last noticed: ${last.kind.emoji} ${last.kind.label}" + if (last.isOpen) " (now)" else if (ago < 1) " (just now)" else if (ago < 60) " ($ago min ago)" else " (${ago / 60} h ago)",
                color = TextSecondary, fontSize = 12.sp
            )
        }
        HorizontalDivider(Modifier.padding(vertical = 10.dp), color = HarmonyGoldEdge.copy(alpha = 0.16f))
        ToggleRow("Notice walking, running and driving", "Works on your phone. Never uses your location.", p.detect) { viewModel.setAutoPrefs(p.copy(detect = it)) }
        ToggleRow("Start recording by itself", "When you start walking or running. A small notification shows while it records, and a walk is only kept if it was a real one.", p.autoTrack && p.detect, enabled = p.detect) { viewModel.setAutoPrefs(p.copy(autoTrack = it)) }
        ToggleRow("Offer a map walk", "If it isn't recording by itself, a notification asks \"Track with map?\" (at most 3 a day).", p.suggest && p.detect, enabled = p.detect && !p.autoTrack) { viewModel.setAutoPrefs(p.copy(suggest = it)) }

        if (p.detect && p.autoTrack) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = HarmonyGoldEdge.copy(alpha = 0.16f))
            if (hasBg) {
                Text("✓ The map and exact distance are recorded on automatic walks.", color = GreenText, fontSize = 12.sp, lineHeight = 17.sp)
            } else if (!canRequestBackground) {
                Text("Automatic walks count steps. Start a walk in the app to record your route with location permission.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            } else {
                Text("Automatic walks currently use your steps only. To also draw the map and measure exact distance, allow location all the time.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { disclosure = true },
                    shape = RoundedCornerShape(12.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.4f))
                ) { Text("Add the map to automatic walks", color = GoldText) }
            }
        }
    }

    if (canRequestBackground && disclosure) AlertDialog(
        onDismissRequest = { disclosure = false },
        containerColor = SolidSurface,
        title = { Text("Use location in the background?", color = TextPrimary) },
        text = {
            Text(
                "HolySteps collects your location to draw the map and measure the distance of a walk or run it records for you, even when the app is closed or not in use.\n\n" +
                    "This only happens while a walk or run is being recorded, and a notification shows while it does. The route is stored on this phone, and in your encrypted backup if you turn that on, locked with your recovery code. " +
                    "You can turn this off at any time here or in your phone's settings.\n\n" +
                    if (hasFine) "On the next screen, choose \"Allow all the time\"." else "Next, Android asks for location, then for \"Allow all the time\".",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp
            )
        },
        confirmButton = {
            TextButton(onClick = {
                disclosure = false
                if (!hasFine) fineLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) bgLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
            }) { Text("Continue", color = GoldText) }
        },
        dismissButton = { TextButton(onClick = { disclosure = false }) { Text("Not now", color = TextMuted) } }
    )
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = if (enabled) TextPrimary else TextSubtle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
fun WalkStatsLinkCard(state: AppState, onClick: () -> Unit) {
    val active = remember(state.walkRecords) { weeklyActiveMinutes(state.walkRecords, todayString()) }
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HarmonyIconBadge(icon = Icons.Outlined.BarChart, tint = HarmonyRingBody, size = 38.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Statistics & insights", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("$active of $WEEKLY_ACTIVE_TARGET_MIN active minutes this week · pace, bests, trends", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text("›", color = GoldText, fontSize = 20.sp)
        }
    }
}
