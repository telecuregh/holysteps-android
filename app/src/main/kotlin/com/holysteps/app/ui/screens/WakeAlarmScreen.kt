package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.audio.WakeAlarmService
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.data.*
import androidx.compose.ui.text.style.TextAlign
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

private val Dawn = Color(0xFFF59E0B)

/** Wake-up alarm settings: time, days, what the narrator says, ring after, snooze, and the permissions it needs. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WakeAlarmScreen(state: AppState, onBack: () -> Unit) {
    androidx.activity.compose.BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val faith = state.user.contentMode.isFaith
    val saved by remember { WakeAlarmStore.flow(context) }.collectAsState(initial = null)
    val s = saved ?: return
    fun save(next: WakeAlarmSettings) { scope.launch { WakeAlarmStore.save(context, next) } }

    // Permission status, re-read whenever the person comes back from Settings.
    var exact by remember { mutableStateOf(WakeAlarm.canExact(context)) }
    var fullScreen by remember { mutableStateOf(WakeAlarm.canFullScreen(context)) }
    fun notifOk() = Build.VERSION.SDK_INT < 33 ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    var notifications by remember { mutableStateOf(notifOk()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) {
                exact = WakeAlarm.canExact(context); fullScreen = WakeAlarm.canFullScreen(context); notifications = notifOk()
                if (s.enabled) WakeAlarm.schedule(context, s) // re-arm as exact once permission is granted
            }
        }
        lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
    }
    val askedAt = remember { longArrayOf(0L) }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        notifications = ok
        // Once Android has stopped asking (it was declined twice) the answer comes back at once with no question shown,
        // so the button would do nothing: take the person to this app's notification settings instead.
        if (!ok && System.currentTimeMillis() - askedAt[0] < 500) runCatching {
            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // Recordings for the morning: downloaded once so the alarm works offline.
    val voice = state.narratorVoice()
    var packReady by remember(voice) { mutableStateOf(VoicePacks.isDownloaded(context, voice, WakeScripts.PACK_ID)) }
    var packProgress by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(voice, s.enabled) {
        if (s.enabled && !packReady) {
            packProgress = 0f
            packReady = VoicePacks.ensure(context, voice, WakeScripts.PACK_ID) { packProgress = it } != null
            packProgress = null
        }
    }

    // Without exact alarms Android may hold the alarm back by 10 minutes or more (seen in testing): a wake-up alarm
    // that rings late is a broken alarm, so ask the moment it's switched on rather than leaving it to a card below.
    var askExact by remember { mutableStateOf(false) }
    fun openExactSettings() {
        if (Build.VERSION.SDK_INT >= 31) runCatching {
            context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
    fun saveOn(next: WakeAlarmSettings) {
        save(next)
        if (next.enabled && !WakeAlarm.canExact(context)) askExact = true
    }
    if (askExact) {
        AlertDialog(
            onDismissRequest = { askExact = false },
            title = { Text("Let your alarm ring on time") },
            text = { Text("Android holds back alarms from apps that aren't allowed to set exact alarms, sometimes by 10 minutes or more. Turn on \"Alarms & reminders\" for HolySteps so it rings at the time you chose.") },
            confirmButton = { TextButton(onClick = { askExact = false; openExactSettings() }) { Text("Allow", color = PurplePrimary.readable()) } },
            dismissButton = { TextButton(onClick = { askExact = false }) { Text("Not now", color = TextMuted) } }
        )
    }

    var picking by remember { mutableStateOf(false) }
    if (picking) {
        val tp = rememberTimePickerState(initialHour = s.hour, initialMinute = s.minute, is24Hour = false)
        AlertDialog(
            onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = { saveOn(s.copy(hour = tp.hour, minute = tp.minute, enabled = true)); picking = false }) { Text("Set", color = PurplePrimary.readable()) } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel", color = TextMuted) } },
            text = { TimePicker(state = tp) }
        )
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(10.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyGoldButton,
                warm = true
            ) {
                Text("⏰ WAKE-UP ALARM", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text(if (faith) "Wake up to prayer" else "Wake up with purpose", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() })
                HarmonyItalicAccent(
                    text = "begin your morning anchored",
                    fontSize = 18,
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Your narrator wakes you with ${if (faith) "a prayer, a verse or a word of motivation" else "a word of motivation or a calm start"}, then the alarm rings until you're up.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }

        // Time + on/off
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).clickable(onClickLabel = "Change time") { picking = true }) {
                    Text(s.timeLabel, color = if (s.enabled) TextPrimary else TextMuted, fontSize = 40.sp, fontWeight = FontWeight.Light)
                    Text(if (s.enabled) "${s.daysLabel} · tap to change" else "Off · tap the time to set it", color = TextMuted, fontSize = 13.sp)
                }
                Switch(
                    checked = s.enabled, onCheckedChange = { saveOn(s.copy(enabled = it)) },
                    colors = SwitchDefaults.colors(checkedTrackColor = Dawn, checkedThumbColor = Color.White)
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(1 to "S", 2 to "M", 3 to "T", 4 to "W", 5 to "T", 6 to "F", 7 to "S").forEach { (d, l) ->
                    val on = d in s.days || s.days.isEmpty()
                    val full = listOf("", "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday")[d]
                    Box(
                        Modifier.size(38.dp).clip(CircleShape)
                            .background(if (on) Dawn.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.06f))
                            .semantics { selected = on }
                            .clickable(role = Role.Checkbox, onClickLabel = full) {
                                val cur = if (s.days.isEmpty()) (1..7).toSet() else s.days
                                val next = if (d in cur) cur - d else cur + d
                                if (next.isNotEmpty()) save(s.copy(days = next))
                            },
                        contentAlignment = Alignment.Center
                    ) { Text(l, color = if (on) Color.Black else TextMuted, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }
            }
        }

        // Permission problems first: an alarm that can't ring is worse than none.
        val problems = buildList {
            if (!notifications) add(Triple("Allow notifications", "Needed to show the alarm.") { askedAt[0] = System.currentTimeMillis(); notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) })
            if (!exact) add(Triple("Allow exact alarms", "Without this, Android can ring the alarm 10 or more minutes late.") {
                if (Build.VERSION.SDK_INT >= 31) runCatching { context.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))) }
            })
            if (!fullScreen) add(Triple("Show over the lock screen", "Lets the alarm fill the screen when your phone is locked.") {
                if (Build.VERSION.SDK_INT >= 34) runCatching { context.startActivity(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}"))) }
            })
        }
        if (s.enabled && problems.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp), color = Color(0xFF3B1D0A)) {
                Text("Finish setting up", color = Dawn, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                problems.forEach { (title, why, act) ->
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth().clickable(onClick = act), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(why, color = TextMuted, fontSize = 12.sp)
                        }
                        Text("Open →", color = Dawn, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // What the narrator says
        SectionHeader("What wakes you")
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WakeStyle.forMode(faith).forEach { style ->
                val chosen = s.style == style
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(if (chosen) Dawn.copy(alpha = 0.14f) else BgCard)
                        .border(1.dp, if (chosen) Dawn else Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                        .semantics { selected = chosen }
                        .clickable(role = Role.RadioButton) { save(s.copy(style = style)) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(style.emoji, fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(style.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(style.blurb, color = TextMuted, fontSize = 12.sp)
                    }
                    if (chosen) Text("✓", color = Dawn, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
        }

        // Narrator status
        Spacer(Modifier.height(10.dp))
        val narratorName = VoicePacks.NARRATORS.firstOrNull { it.id == voice }?.name ?: "Grace"
        Text(
            when {
                packProgress != null -> "Saving $narratorName's recordings for offline use… ${((packProgress ?: 0f) * 100).toInt()}%"
                packReady -> "Read by $narratorName · saved on your phone, works offline."
                s.enabled -> "Couldn't download $narratorName's recordings yet. Connect to the internet once so they can be saved; until then the alarm tone rings."
                else -> "Read by $narratorName."
            },
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp)
        )

        // Ring after + snooze
        SectionHeader("After the narrator")
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Ring until I'm up", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(if (s.ringAfter) "The alarm tone rises gently after the message." else "Voice only: the message repeats twice more, a minute apart.", color = TextMuted, fontSize = 12.sp)
                }
                Switch(checked = s.ringAfter, onCheckedChange = { save(s.copy(ringAfter = it)) }, colors = SwitchDefaults.colors(checkedTrackColor = Dawn, checkedThumbColor = Color.White))
            }
            Spacer(Modifier.height(12.dp))
            Text("Snooze", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 9, 15).forEach { m ->
                    val on = s.snoozeMinutes == m
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp)).background(if (on) Dawn.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.06f))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { save(s.copy(snoozeMinutes = m)) }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) { Text("$m min", color = if (on) Color.Black else TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(
            onClick = { ContextCompat.startForegroundService(context, Intent(context, WakeAlarmService::class.java).setAction(WakeAlarmService.ACTION_START)) },
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(50.dp), shape = RoundedCornerShape(25.dp)
        ) { Text("▶  Try it now", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }
        Text(
            "Plays the full alarm, so you can hear the narrator and check the volume. Alarms use your phone's alarm volume.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
    }
}

/** Entry card for the Faith tab and the Sleep screen: shows the alarm time, or invites setting one. */
@Composable
fun WakeAlarmCard(faith: Boolean, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val s by remember { WakeAlarmStore.flow(context) }.collectAsState(initial = null)
    val a = s ?: return
    GlassCard(
        modifier = modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable(onClickLabel = "Open wake-up alarm", onClick = onOpen),
        glow = HarmonyGoldButton
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("⏰", fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (a.enabled) {
                    Text("Wake-up alarm · ${a.timeLabel}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${a.style.emoji} ${a.style.label} · ${a.daysLabel}", color = TextMuted, fontSize = 12.sp)
                } else {
                    Text(if (faith) "Wake up to prayer" else "Wake up with purpose", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (faith) "Your narrator prays, reads a verse or motivates you awake" else "Your narrator motivates you awake, or eases you in", color = TextMuted, fontSize = 12.sp)
                }
            }
            Text("→", color = HarmonyAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    }
}
