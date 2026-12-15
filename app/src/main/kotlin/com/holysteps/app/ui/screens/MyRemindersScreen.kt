package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.holysteps.app.data.SelfCareReminders
import com.holysteps.app.data.SelfCareReminders.Kind
import com.holysteps.app.data.SelfCareReminders.Setting
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

private fun hourLabel(h: Int): String = when {
    h == 0 -> "12 AM"; h < 12 -> "$h AM"; h == 12 -> "12 PM"; else -> "${h - 12} PM"
}

@Composable
fun MyRemindersScreen(onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<Map<Kind, Setting>>(emptyMap()) }
    LaunchedEffect(Unit) { settings = SelfCareReminders.settings(ctx) }
    var pendingOn by remember { mutableStateOf<Kind?>(null) }
    var blocked by remember { mutableStateOf(false) }

    fun update(k: Kind, s: Setting) {
        settings = settings + (k to s)
        scope.launch { SelfCareReminders.save(ctx, k, s) }
    }
    val askPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val k = pendingOn ?: return@rememberLauncherForActivityResult
        pendingOn = null
        if (granted) settings[k]?.let { update(k, it.copy(on = true)) } else blocked = true
    }
    fun turnOn(k: Kind, s: Setting) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingOn = k; askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else update(k, s.copy(on = true))
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 120.dp)) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Spacer(Modifier.height(10.dp))
        Text("My reminders", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Text("Gentle nudges for the things that matter most. Each one is off until you turn it on.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        if (settings.values.any { it.on }) { Spacer(Modifier.height(8.dp)); com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier, channelId = com.holysteps.app.data.ReminderChannels.SELF_CARE) }
        if (blocked) {
            Spacer(Modifier.height(8.dp))
            Text("Notifications are off for HolySteps. Turn them on in your phone's Settings → Apps → HolySteps → Notifications.",
                color = GoldText, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(14.dp))

        listOf(
            Triple(Kind.WATER, "💧 Drink water", "A glass of water every few hours. Tap \"I drank one\" on the reminder to count it."),
            Triple(Kind.MOVE, "🚶 Stand up and move", "A short walk or stretch when you've been sitting."),
            Triple(Kind.BED, "🌙 Wind down for bed", "One reminder each night to put the phone away and rest.")
        ).forEach { (k, title, blurb) ->
            val s = settings[k] ?: SelfCareReminders.default(k)
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(blurb, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Switch(checked = s.on, onCheckedChange = { on -> if (on) turnOn(k, s) else update(k, s.copy(on = false)) })
                }
                if (s.on) {
                    Spacer(Modifier.height(10.dp))
                    if (k.repeats) {
                        Text("How often", color = TextMuted, fontSize = 12.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..3).forEach { h -> ReminderPill(if (h == 1) "Every hour" else "Every $h hours", s.everyHours == h, Modifier.weight(1f)) { update(k, s.copy(everyHours = h)) } }
                        }
                        Spacer(Modifier.height(8.dp))
                        ReminderHourStepper("From", s.startHour) { h -> update(k, s.copy(startHour = h, endHour = maxOf(h, s.endHour))) }
                        ReminderHourStepper("Until", s.endHour) { h -> update(k, s.copy(endHour = h, startHour = minOf(h, s.startHour))) }
                    } else {
                        ReminderHourStepper("At", s.startHour) { h -> update(k, s.copy(startHour = h, endHour = h)) }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }

        GlassCard(modifier = Modifier.clickable { onNavigate("health_helper") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("💊 Medicine reminders", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text("Each medicine at its own times, with a Taken button. Set them up in Wellness Helper.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Text("→", color = HarmonyPeachItalic, fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun ReminderPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(if (selected) HarmonyGoldButton else BgSurface)
            .border(1.dp, if (selected) Color.Transparent else HarmonyGoldEdge.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) HarmonyOnGold else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun ReminderHourStepper(label: String, hour: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextMuted, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text("−", color = TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { onChange((hour + 23) % 24) }.padding(horizontal = 14.dp))
        Text(hourLabel(hour), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(64.dp))
        Text("+", color = TextPrimary, fontSize = 20.sp, modifier = Modifier.clickable { onChange((hour + 1) % 24) }.padding(horizontal = 14.dp))
    }
}
