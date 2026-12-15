package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// ═══════════════════════════════════════════════════════════════════════════════
// Walk Safety screens: the circle, live walks, SOS and the "are you okay?" prompt.
// The rules and wording are in data/Safety.kt; the work is done by SafetyManager.
// ═══════════════════════════════════════════════════════════════════════════════

private val SosRed = Color(0xFFDC2626)
private val SosRedDark = Color(0xFF7F1D1D)
private val LiveGreen = Color(0xFF22C55E)
private val StaleAmber = Color(0xFFF59E0B)

private fun Context.launchSafely(intent: Intent): Boolean =
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess

/** This app's notification settings (Android 8+), or its app info page on older versions. */
private fun Context.openNotificationSettings() {
    val direct = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        launchSafely(Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
    if (!direct) launchSafely(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
}

private fun Context.openMap(lat: Double, lng: Double, label: String) {
    val q = String.format(java.util.Locale.US, "geo:%.5f,%.5f?q=%.5f,%.5f(%s)", lat, lng, lat, lng, Uri.encode(label))
    launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(q)))
}

/** The person's own emergency number; with none set, the dialer opens empty so they dial their local number. */
private fun Context.dial(number: String) = launchSafely(if (number.isBlank()) Intent(Intent.ACTION_DIAL) else Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")))

/** Opens the messaging app with the text ready for the person's chosen contacts (SafetySms); they tap Send. */
private fun Context.textCircle(body: String) = com.holysteps.app.data.SafetySms.open(this, body)

private fun notificationsOn(ctx: Context): Boolean =
    (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
        androidx.core.app.NotificationManagerCompat.from(ctx).areNotificationsEnabled()

@Composable
private fun SCard(modifier: Modifier = Modifier, border: Color = NeutralOverlay(0.06f), content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, border, RoundedCornerShape(16.dp)).padding(16.dp),
        content = content
    )
}

@Composable
private fun STitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun SBody(text: String, color: Color = TextSecondary, size: Int = 13) {
    Text(text, color = color, fontSize = size.sp, lineHeight = (size + 6).sp)
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (selected) accentFill(GreenPrimary) else NeutralOverlay(0.12f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(label, color = if (selected) onAccent(GreenPrimary) else TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

private fun hoursLabel(h: Int) = if (h == 1) "1 hour" else "$h hours"
private fun minutesLabel(m: Int) = if (m == 0) "No timer" else if (m < 60) "$m min" else if (m % 60 == 0) "${m / 60} h" else "${m / 60} h ${m % 60}"

// ── SOS ──────────────────────────────────────────────────────────────────────

/** Press and hold for [SAFETY_SOS_HOLD_MS]; a tap does nothing, so it can't go off in a pocket. TalkBack users get a normal action. */
@Composable
fun SosHoldButton(modifier: Modifier = Modifier, compact: Boolean = false, onTriggered: () -> Unit) {
    var progress by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    Box(
        modifier
            .height(if (compact) 48.dp else 58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(SosRedDark)
            .semantics {
                contentDescription = com.holysteps.app.i18n.tr("SOS. Press and hold to alert your safety circle. You will have 5 seconds to cancel.")
                onClick(label = com.holysteps.app.i18n.tr("Start the SOS countdown")) { onTriggered(); true }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    val job = scope.launch {
                        val start = System.currentTimeMillis()
                        while (true) {
                            val p = ((System.currentTimeMillis() - start).toFloat() / SAFETY_SOS_HOLD_MS).coerceIn(0f, 1f)
                            progress = p
                            if (p >= 1f) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onTriggered(); break }
                            delay(30)
                        }
                    }
                    tryAwaitRelease()
                    job.cancel()
                    progress = 0f
                })
            },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(progress).background(SosRed).align(Alignment.CenterStart))
        Text(if (progress > 0f) "Keep holding…" else "🆘  Hold for SOS", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 15.sp else 17.sp)
    }
}

/**
 * Floats above every screen: the SOS countdown and what happens after it, and the "are you okay?" question when a
 * safe-walk timer runs out (or the app stopped while sharing).
 */
@Composable
fun SafetyOverlayHost(state: AppState) {
    val sos by SafetyManager.sos.collectAsState()
    val local by SafetyManager.local.collectAsState()
    LaunchedEffect(state.user.name) { SafetyManager.setMyName(state.user.name) }

    when (val s = sos) {
        is SosFlow.Idle -> if (local.checkInPrompt) CheckInDialog(local)
        is SosFlow.Countdown -> SosCountdown(s.secLeft)
        is SosFlow.Sending -> FullScreenDialog { Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.height(16.dp))
            Text("Sending your SOS…", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        } }
        is SosFlow.Done -> SosDone(s, local)
    }
}

@Composable
private fun FullScreenDialog(content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = {}, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)) {
        // The quiet look: a near-black night panel with a soft red glow at the top, so it still reads as an emergency.
        val quiet = PremiumDark
        Column(Modifier.fillMaxSize().background(sheetFill(SosRedDark)).then(
            if (quiet) Modifier.background(Brush.verticalGradient(listOf(Color(0x66802A2A), Color.Transparent, Color.Transparent))) else Modifier
        ).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center, content = content)
    }
}

@Composable
private fun SosCountdown(secLeft: Int) {
    val haptic = LocalHapticFeedback.current
    LaunchedEffect(secLeft) { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    FullScreenDialog {
        Text("Sending SOS in", color = sosAccent(), fontSize = 20.sp)
        Text("$secLeft", color = Color.White, fontSize = 120.sp, fontWeight = FontWeight.ExtraBold)
        Text("Your safety circle will get your location.", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = { SafetyManager.cancelSos() },
            modifier = Modifier.fillMaxWidth().height(64.dp), shape = RoundedCornerShape(16.dp),
            colors = sosMainButton()
        ) { Text("Cancel. I don't need help.", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
    }
}

/** One line while an SOS or walk also goes out readable for older apps (SafetyBridge, REVIEW-2 M3). */
@Composable
private fun BridgeNotice(color: Color = StaleAmber) {
    val bridge by SafetyManager.legacyBridge.collectAsState()
    if (bridge) SBody(SafetyBridge.NOTICE, color, 12)
}

@Composable
private fun SosDone(s: SosFlow.Done, local: SafetyLocal) {
    val ctx = LocalContext.current
    val title: String
    val detail: String
    when (val o = s.outcome) {
        is SosOutcome.Sent -> { title = "Your circle has been alerted"; detail = SafetyText.reachNote(o.members, o.reachable) }
        is SosOutcome.Queued -> { title = "No connection yet"; detail = "Your SOS is saved and will send the moment your phone is online. Call or text now." }
        is SosOutcome.NoCircle -> { title = "You're not in a safety circle"; detail = "Set one up so people can be alerted. For now, call emergency services." }
        is SosOutcome.Failed -> { title = "Couldn't send your SOS"; detail = o.message + " Call or text now." }
    }
    FullScreenDialog {
        Text(title, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(detail, color = Color.White.copy(alpha = 0.9f), fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
        if (s.outcome is SosOutcome.Sent || s.outcome is SosOutcome.Queued) {
            val bridge by SafetyManager.legacyBridge.collectAsState()
            if (bridge) { Spacer(Modifier.height(8.dp)); Text(SafetyBridge.NOTICE, color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 16.sp) }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { ctx.dial(local.emergencyNumber) }, modifier = Modifier.fillMaxWidth().height(60.dp), shape = RoundedCornerShape(16.dp),
            colors = sosMainButton()
        ) { Text(if (local.emergencyNumber.isBlank()) "📞  Call emergency services" else "📞  Call ${local.emergencyNumber}", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { ctx.textCircle(SafetyLogic.smsBody(local.myName, s.lat, s.lng)) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) { Text("💬  Text my location to someone", fontWeight = FontWeight.Bold) }
        if (s.outcome is SosOutcome.Failed) {
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = { SafetyManager.resendSos() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
            ) { Text("🔁  Try sending the SOS again", fontWeight = FontWeight.Bold) }
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { SafetyManager.imSafe() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
        ) { Text("✅  I'm safe. Tell my circle", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { SafetyManager.dismissSos() }) { Text("Close (the SOS stays active)", color = Color.White.copy(alpha = 0.8f)) }
        Spacer(Modifier.height(8.dp))
        Text(SafetyText.HONEST_LIMITS, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 15.sp)
    }
}

@Composable
private fun CheckInDialog(local: SafetyLocal) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(5_000); now = System.currentTimeMillis() } }
    val timer = local.promptKind == "TIMER"
    val untilAlert = (local.dueAt + SAFETY_OVERDUE_GRACE_MS - now)
    AlertDialog(
        onDismissRequest = {},
        containerColor = SolidSurface, titleContentColor = TextPrimary, textContentColor = TextSecondary,
        title = { Text("Are you okay?") },
        text = {
            Text(
                if (timer) {
                    if (untilAlert > 0) "Your safe-walk timer ran out. Unless you answer, your circle will be told in about ${SafetyLogic.untilText(untilAlert)} and shown where you were last seen."
                    else "Your safe-walk timer ran out, so your circle is being told where you were last seen."
                } else "HolySteps stopped while you were sharing your walk. Let your circle know you're okay, or ask for help."
            )
        },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End) {
                if (timer && local.sharing) TextButton(onClick = { SafetyManager.answerCheckIn(extend = true) }) { Text("I'm okay, ${SafetyLogic.EXTEND_MINUTES} more minutes") }
                TextButton(onClick = { SafetyManager.answerCheckIn(extend = false) }) { Text(if (timer && local.sharing) "I'm okay, I'm done" else "I'm okay") }
                TextButton(onClick = { SafetyManager.beginSos() }) { Text("I need help", color = sosAccent(SosRed), fontWeight = FontWeight.Bold) }
            }
        }
    )
}

/** The big button on the SOS screens: white on red normally, a frosted pill with warm text in the quiet look. */
@Composable
private fun sosMainButton() = if (PremiumDark) ButtonDefaults.buttonColors(containerColor = PremiumPill, contentColor = Color(0xFFF3EEE8))
    else ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = SosRedDark)

/** A soft coral for the one line that must still say "emergency" in the quiet look. */
@Composable
private fun sosAccent(normal: Color = Color.White.copy(alpha = 0.85f)): Color = if (PremiumDark) Color(0xFFE9A59D) else normal

// ── On the walk screens ──────────────────────────────────────────────────────

/** Before a walk: share the next one with the circle. */
@Composable
fun ShareNextWalkCard(onOpenSafety: () -> Unit) {
    val local by SafetyManager.local.collectAsState()
    SCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🛡️", fontSize = 20.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Walk Safety", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(if (local.inCircle) "Let your circle follow this walk" else "Let family or friends follow your walk and get your SOS", color = TextMuted, fontSize = 12.sp)
            }
            if (local.inCircle) Switch(checked = local.shareNext, onCheckedChange = { SafetyManager.setShareNext(it) })
        }
        if (!local.inCircle) {
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenSafety, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))) { Text("Set up my safety circle", color = PremiumText) }
        } else if (local.shareNext) {
            Spacer(Modifier.height(10.dp))
            SBody("Sharing stops when the walk ends or after:", TextMuted, 12)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafetyLogic.SHARE_HOURS.forEach { h -> SelectChip(hoursLabel(h), local.nextHours == h) { SafetyManager.setShareNext(true, hours = h) } }
            }
            Spacer(Modifier.height(10.dp))
            SBody("Safe-walk timer: tell my circle if I haven't finished in", TextMuted, 12)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafetyLogic.DUE_MINUTES.forEach { m -> SelectChip(minutesLabel(m), local.nextDueMin == m) { SafetyManager.setShareNext(true, dueMin = m) } }
            }
        }
    }
}

/** During a walk: share it, run the timer, and the SOS button. */
@Composable
fun WalkSafetyCard(onOpenSafety: () -> Unit) {
    val local by SafetyManager.local.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); now = System.currentTimeMillis() } }
    var hours by remember { mutableIntStateOf(local.nextHours) }
    var timerMin by remember { mutableIntStateOf(local.nextDueMin) }

    SCard(border = if (local.sharing) LiveGreen.copy(alpha = 0.5f) else NeutralOverlay(0.06f)) {
        if (!local.inCircle) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🛡️", fontSize = 20.sp); Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("Walk Safety", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text("Let family or friends follow your walk and get your SOS", color = TextMuted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(onClick = onOpenSafety, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))) { Text("Set up my safety circle", color = PremiumText) }
            return@SCard
        }
        if (local.sharing) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(LiveGreen))
                Spacer(Modifier.width(8.dp))
                Text("Sharing live with your circle", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            SBody("Stops in ${SafetyLogic.untilText(local.shareUntil - now)}" + if (local.dueAt > 0) " · Timer: ${SafetyLogic.untilText(local.dueAt - now)} left" else "", TextMuted, 12)
            BridgeNotice()
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                if (local.dueAt > 0) {
                    SelectChip("+${SafetyLogic.EXTEND_MINUTES} min", false) { SafetyManager.changeTimer(((local.dueAt - now) / 60_000).toInt().coerceAtLeast(0) + SafetyLogic.EXTEND_MINUTES) }
                    SelectChip("Timer off", false) { SafetyManager.changeTimer(0) }
                } else {
                    listOf(30, 60).forEach { m -> SelectChip("Timer ${minutesLabel(m)}", false) { SafetyManager.changeTimer(m) } }
                }
                SelectChip("Stop sharing", false) { SafetyManager.stopSharing(tellCircle = true) }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🛡️", fontSize = 20.sp); Spacer(Modifier.width(10.dp))
                Text("Let your circle follow this walk", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafetyLogic.SHARE_HOURS.forEach { h -> SelectChip(hoursLabel(h), hours == h) { hours = h } }
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SafetyLogic.DUE_MINUTES.forEach { m -> SelectChip(minutesLabel(m), timerMin == m) { timerMin = m } }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { SafetyManager.startSharing(hours, timerMin) },
                modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
            ) { Text("Start sharing", fontWeight = FontWeight.Bold, color = PremiumText) }
        }
        Spacer(Modifier.height(12.dp))
        if (local.sosActive) {
            Button(
                onClick = { SafetyManager.imSafe() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LiveGreen)
            ) { Text("SOS is active. Tap if you're safe", fontWeight = FontWeight.ExtraBold) }
        } else {
            SosHoldButton(Modifier.fillMaxWidth(), compact = true) { SafetyManager.beginSos() }
        }
    }
}

// ── The circle screen ────────────────────────────────────────────────────────

@Composable
fun SafetyScreen(state: AppState, onBack: () -> Unit, onUpgrade: () -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val local by SafetyManager.local.collectAsState()
    var uid by remember { mutableStateOf(SafetyManager.uid()) }
    var attempt by remember { mutableIntStateOf(0) }
    var signInSlow by remember { mutableStateOf(false) }
    LaunchedEffect(uid, attempt) {
        signInSlow = false
        var waited = 0
        while (uid == null) { delay(700); waited += 700; uid = SafetyManager.uid(); if (waited >= 12_000) signInSlow = true }
    }
    val flow = remember(uid, attempt) { SafetyManager.observe() }
    val ui by flow.collectAsState(SafetyUi())
    // Server-anchored time (CONTRACT 2.6, "SOS clock gap"): alert and invite times are the server's, so a phone clock
    // running a day ahead must not drop a live SOS out of the 24-hour "needs help" window, nor show an invite as expired.
    var now by remember { mutableLongStateOf(SafetyLogic.screenNow()) }
    LaunchedEffect(Unit) { while (true) { delay(10_000); now = SafetyLogic.screenNow() } }
    LaunchedEffect(state.user.name) { SafetyManager.setMyName(state.user.name) }
    LaunchedEffect(Unit) { SafetyManager.refreshMembership() }

    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    // Kept through a rotation, a theme or font change and process death (QA2): before, the code on screen was lost, and
    // each new one used up one of the 5 open invites the server allows ("You have several unused invites").
    var inviteCode by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var inviteExpires by androidx.compose.runtime.saveable.rememberSaveable { mutableLongStateOf(0L) }
    var joinText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(com.holysteps.app.data.InvitePrefill.take("safety") ?: "") }
    var confirmLeave by remember { mutableStateOf(false) }
    var removeTarget by remember { mutableStateOf<SafetyMember?>(null) }
    var emergencyText by remember(local.emergencyNumber) { mutableStateOf(local.emergencyNumber) }
    var notifOn by remember { mutableStateOf(notificationsOn(ctx)) }
    // Coming back from the phone's settings, look again.
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) notifOn = notificationsOn(ctx) }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    // If Android won't ask again (the person said no before), the only way left is the settings page.
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notifOn = notificationsOn(ctx)
        if (!granted) ctx.openNotificationSettings()
    }
    fun askNotifications() { if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }

    fun explain(r: SafetyResult): String = when (r) {
        is SafetyResult.Rejected -> r.message
        is SafetyResult.Offline -> "Couldn't reach HolySteps. Check your connection and try again."
        is SafetyResult.Ok -> ""
    }

    // Short trails for the maps, built from the updates as they arrive.
    val trails = remember { mutableStateMapOf<String, List<RoutePoint>>() }
    LaunchedEffect(ui.walks) {
        ui.walks.forEach { (id, w) ->
            val old = trails[id] ?: emptyList()
            val last = old.lastOrNull()
            if (last == null || last.lat != w.lat || last.lon != w.lng) trails[id] = (old + RoutePoint(w.lat, w.lng)).takeLast(120)
        }
        trails.keys.filter { it !in ui.walks }.forEach { trails.remove(it) }
    }

    val circle = ui.circle
    val isOwner = circle != null && circle.ownerUid == uid
    val limit = state.user.safetyCircleLimit()
    val others = ui.members.filter { it.uid != uid }
    val active = SafetyLogic.activeAlerts(ui.alerts, now).filterKeys { it != uid }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(44.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
            Text("🛡️ ${SafetyText.TITLE}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        }
        Spacer(Modifier.height(12.dp))

        if (!notifOn && (local.inCircle || circle != null)) {
            SCard(border = StaleAmber.copy(alpha = 0.5f)) {
                SBody(SafetyText.NO_NOTIFICATIONS, StaleAmber)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) askNotifications()
                    else ctx.openNotificationSettings() },
                    shape = RoundedCornerShape(12.dp)) { Text("Turn on notifications") }
            }
            Spacer(Modifier.height(12.dp))
        }

        // Someone needs help.
        active.values.forEach { a ->
            val walk = ui.walks[a.fromUid]
            val lat = walk?.lat ?: a.lat
            val lng = walk?.lng ?: a.lng
            SCard(border = SosRed) {
                Text(if (a.unopened && a.kind == "SOS") "🆘 ${SafetyBridge.UNOPENED_TITLE}" else if (a.kind == "SOS") "🆘 ${a.name} pressed SOS" else "⏰ ${a.name} didn't check in", color = SosRed, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Spacer(Modifier.height(4.dp))
                SBody(SafetyLogic.agoText(now - a.at) + if (lat != null) ". Their last known location is below." else ". No location was shared.", TextSecondary)
                if (a.unopened) SBody(SafetyBridge.UNOPENED_HELP, TextSecondary, 13)
                if (a.timeOff) SBody("Time may be off", TextMuted, 12)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lat != null && lng != null) Button(onClick = { ctx.openMap(lat, lng, a.name) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = SosRed)) { Text("Open map") }
                    OutlinedButton(onClick = { ctx.dial(local.emergencyNumber) }, shape = RoundedCornerShape(12.dp)) { Text(if (local.emergencyNumber.isBlank()) "Call emergency services" else "Call ${local.emergencyNumber}") }
                }
                Spacer(Modifier.height(6.dp))
                if (!a.unopened) SBody("Try phoning ${a.name} first. If you can't reach them, call emergency services and give them this location.", TextMuted, 12)
            }
            Spacer(Modifier.height(12.dp))
        }
        if (local.sosActive) {
            SCard(border = SosRed) {
                Text("Your SOS is active", color = SosRed, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                Spacer(Modifier.height(8.dp))
                Button(onClick = { SafetyManager.imSafe() }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = LiveGreen)) { Text("I'm safe. Tell my circle", fontWeight = FontWeight.ExtraBold) }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (ui.error.isNotEmpty() || (uid == null && signInSlow)) {
            SCard(border = StaleAmber.copy(alpha = 0.5f)) {
                STitle("Your safety circle couldn't load")
                SBody(
                    when {
                        uid == null -> "HolySteps couldn't connect your account. Check your connection."
                        ui.error == "offline" -> "You're offline. Your circle will appear when you're back online."
                        ui.error == "denied" -> "The server refused to load it. Try again in a moment."
                        else -> "Something went wrong loading it. Try again in a moment."
                    } + if (local.inCircle) " SOS still works: it's sent the moment there's a connection." else ""
                )
                Spacer(Modifier.height(8.dp))
                Button(onClick = { attempt++ }, shape = RoundedCornerShape(12.dp)) { Text("Try again") }
                if (local.inCircle) {
                    Spacer(Modifier.height(12.dp))
                    SosHoldButton(Modifier.fillMaxWidth()) { SafetyManager.beginSos() }
                }
            }
            Spacer(Modifier.height(12.dp))
        } else if (!ui.loaded && !local.inCircle) {
            Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = GreenPrimary) }
        } else if (circle == null) {
            // ── No circle yet ──
            SCard {
                STitle(SafetyText.TAGLINE)
                SBody(SafetyText.WHAT_THEY_SEE)
                Spacer(Modifier.height(8.dp))
                SBody(SafetyText.TIMER_HELP)
                Spacer(Modifier.height(8.dp))
                SBody(SafetyText.HONEST_LIMITS, TextMuted, 12)
            }
            Spacer(Modifier.height(12.dp))
            SCard {
                STitle("Start a circle")
                SBody("You're the one who invites people. ${SafetyText.limitNote(limit)}", TextMuted, 12)
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = !busy,
                    onClick = {
                        busy = true; error = ""
                        scope.launch {
                            val r = SafetyManager.createCircle()
                            error = explain(r)
                            busy = false
                            if (r is SafetyResult.Ok) askNotifications()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
                ) { Text(if (busy) "Creating…" else "Create my circle", fontWeight = FontWeight.Bold, color = PremiumText) }
            }
            Spacer(Modifier.height(12.dp))
            SCard {
                STitle("Join someone's circle")
                SBody("Ask them for a code. Type it or paste their message.", TextMuted, 12)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = joinText, onValueChange = { joinText = it.take(300); error = "" },
                    label = { Text("Invite code") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                )
                com.holysteps.app.ui.components.ScanQrButton({ scanned -> joinText = scanned.take(300); error = "" })
                val code = SafetyLogic.parseSealedInvite(joinText)?.first ?: SafetyLogic.parseInvite(joinText)
                Button(
                    enabled = !busy && code != null,
                    onClick = {
                        busy = true; error = ""
                        scope.launch {
                            val sealedInvite = SafetyLogic.parseSealedInvite(joinText)
                            val r = SafetyManager.join(sealedInvite?.first ?: code ?: return@launch, sealedInvite?.second, sealedInvite?.third ?: 0)
                            error = explain(r)
                            busy = false
                            if (r is SafetyResult.Ok) { joinText = ""; askNotifications() }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
                ) { Text(if (busy) "Joining…" else "Join", fontWeight = FontWeight.Bold, color = PremiumText) }
            }
        } else {
            // ── In a circle ──
            val walkers = ui.walks.values.filter { it.uid != uid }.sortedWith(compareByDescending<SafetyWalk> { it.sos }.thenByDescending { it.updatedAt })
            if (walkers.isNotEmpty()) {
                walkers.forEach { w -> WalkerCard(w, trails[w.uid] ?: emptyList(), now, ctx) ; Spacer(Modifier.height(12.dp)) }
            } else {
                SCard {
                    SBody(if (others.isEmpty()) "Nobody else is in your circle yet. Invite someone below." else "Nobody is sharing a walk right now. You'll see them here, live, when they start.", TextMuted)
                }
                Spacer(Modifier.height(12.dp))
            }

            SCard {
                STitle(if (isOwner) "People in your circle (${ui.members.size} of $limit)" else "People in your circle (${ui.members.size})")
                ui.members.forEach { m ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (m.uid == circle.ownerUid) "👑" else "🙂", fontSize = 18.sp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(m.name + if (m.uid == uid) " (you)" else "", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            val w = ui.walks[m.uid]
                            if (w != null) Text(when (SafetyLogic.freshness(w, now)) {
                                ShareFreshness.LIVE -> "Walking now"
                                ShareFreshness.STALE -> "Last seen ${SafetyLogic.agoText(now - w.updatedAt)}"
                                ShareFreshness.ENDED -> "Sharing ended"
                            }, color = TextMuted, fontSize = 12.sp)
                        }
                        if (isOwner && m.uid != uid) TextButton(onClick = { removeTarget = m }) { Text("Remove", color = TextMuted) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (isOwner) SBody(SafetyText.limitNote(limit), TextMuted, 12)
                if (isOwner && limit < SAFETY_FAMILY_CIRCLE_MAX) TextButton(onClick = onUpgrade) { Text("See plans") }
            }
            Spacer(Modifier.height(12.dp))

            if (isOwner) {
                SCard {
                    STitle("Invite someone")
                    if (inviteCode.isBlank() || inviteExpires < now) {
                        SBody(SafetyText.INVITE_NOTE, TextMuted, 12)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !busy && ui.members.size < limit,
                            onClick = {
                                busy = true; error = ""
                                scope.launch {
                                    val r = SafetyManager.invite()
                                    if (r is SafetyResult.Ok) { inviteCode = r.fields["code"]?.toString() ?: ""; inviteExpires = (r.fields["expiresAt"] as? Number)?.toLong() ?: 0L } else error = explain(r)
                                    busy = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
                        ) { Text(if (ui.members.size >= limit) "Your circle is full" else if (busy) "Making a code…" else "Make an invite code", fontWeight = FontWeight.Bold, color = PremiumText) }
                    } else {
                        Text(SafetyLogic.inviteDisplay(inviteCode), color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.CenterHorizontally))
                        SBody("Works once. Expires in ${SafetyLogic.untilText(inviteExpires - now)}.", TextMuted, 12)
                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = { com.holysteps.app.ui.components.InviteShare.send(ctx, "Invite to my safety circle", com.holysteps.app.i18n.tr(SafetyLogic.inviteShareText(inviteCode)), inviteCode, "safety") },
                            modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
                        ) { Text("Send the invite", fontWeight = FontWeight.Bold, color = PremiumText) }
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { com.holysteps.app.ui.components.ShowQrButton(inviteCode, "Show QR code to scan", kind = "safety") }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            SCard {
                STitle("Your walks")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Share my next walk", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("Starts sharing when you start a walk", color = TextMuted, fontSize = 12.sp)
                    }
                    Switch(checked = local.shareNext, onCheckedChange = { SafetyManager.setShareNext(it) })
                }
                if (local.shareNext) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { SafetyLogic.SHARE_HOURS.forEach { h -> SelectChip(hoursLabel(h), local.nextHours == h) { SafetyManager.setShareNext(true, hours = h) } } }
                    Spacer(Modifier.height(8.dp))
                    SBody("Safe-walk timer", TextMuted, 12)
                    Spacer(Modifier.height(4.dp))
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { SafetyLogic.DUE_MINUTES.forEach { m -> SelectChip(minutesLabel(m), local.nextDueMin == m) { SafetyManager.setShareNext(true, dueMin = m) } } }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Tell my circle when I start and finish", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text("A quiet notification, not an alarm", color = TextMuted, fontSize = 12.sp)
                    }
                    Switch(checked = local.tellOnStart, onCheckedChange = { SafetyManager.setTellOnStart(it) })
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = emergencyText, onValueChange = { emergencyText = it.take(16); SafetyManager.setEmergencyNumber(it) },
                    label = { Text("Emergency number to call") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    isError = emergencyText.isNotBlank() && SafetyLogic.cleanEmergencyNumber(emergencyText) == null,
                    supportingText = {
                        Text(when {
                            emergencyText.isBlank() -> "Enter your local emergency number. Until you do, Call opens your phone's dialer."
                            SafetyLogic.cleanEmergencyNumber(emergencyText) == null -> "Digits only, 3 to 15."
                            else -> "The SOS screen's Call button dials this number."
                        })
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                )
                SBody(SafetyText.TIMER_HELP, TextMuted, 12)
            }
            Spacer(Modifier.height(12.dp))

            SmsContactsCard()
            Spacer(Modifier.height(12.dp))

            SCard(border = SosRed.copy(alpha = 0.5f)) {
                STitle("SOS")
                SBody(SafetyText.SOS_HELP, TextSecondary)
                BridgeNotice()
                Spacer(Modifier.height(10.dp))
                SosHoldButton(Modifier.fillMaxWidth()) { SafetyManager.beginSos() }
                Spacer(Modifier.height(8.dp))
                SBody(SafetyText.HONEST_LIMITS, TextMuted, 12)
            }
            Spacer(Modifier.height(12.dp))


            if (ui.alerts.isNotEmpty()) {
                SCard {
                    STitle("Recent alerts")
                    ui.alerts.take(8).forEach { a ->
                        val what = when (a.kind) { "SOS" -> "pressed SOS"; "SAFE" -> "says they're safe"; "OVERDUE" -> "didn't check in"; "CHECKIN" -> "checked in and is okay"; else -> a.kind.lowercase() }
                        Text("${a.name} $what · ${SafetyLogic.agoText(now - a.at)}", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 3.dp, bottom = if (a.timeOff) 0.dp else 3.dp))
                        if (a.timeOff) Text("Time may be off", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
                        if (a.unopened && a.kind == "SOS") Text(SafetyBridge.UNOPENED_HELP, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(bottom = 3.dp))
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            TextButton(onClick = { confirmLeave = true }) { Text("Leave this circle", color = TextMuted) }
        }
        // Not safe at home: the local emergency number (the dialer opens empty) and a directory of helplines by country.
        SCard(border = Color(0xFFA78BFA).copy(alpha = 0.45f)) {
            STitle("Not safe at home?")
            SBody("If you're in danger now, call your local emergency number, or reach out to a domestic violence helpline where you live.", TextSecondary)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { ctx.launchSafely(CrisisLine.dialer()) }, shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text(CrisisLine.CALL) }
                OutlinedButton(onClick = { ctx.launchSafely(Intent(Intent.ACTION_VIEW, Uri.parse(CrisisLine.DIRECTORY))) },
                    shape = RoundedCornerShape(12.dp), modifier = Modifier.weight(1f)) { Text("Find a helpline") }
            }
        }
        Spacer(Modifier.height(12.dp))

        if (error.isNotBlank()) { Spacer(Modifier.height(8.dp)); SBody(error, Color(0xFFEF4444)) }
        Spacer(Modifier.height(120.dp))
    }

    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("Leave this circle?") },
        text = { Text(if (isOwner && others.isNotEmpty()) "You'll stop sharing with them and they'll stop seeing you. The person who joined first takes over the circle." else if (others.isEmpty()) "You're the only one in it, so the circle will close." else "You'll stop sharing with them and they'll stop seeing you.") },
        confirmButton = { TextButton(onClick = { confirmLeave = false; scope.launch { error = explain(SafetyManager.leave()) } }) { Text("Leave") } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Stay") } }
    )
    removeTarget?.let { m ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("Remove ${m.name}?") },
            text = { Text("They'll stop seeing your walks and won't get your alerts. They can join again only with a new code from you.") },
            confirmButton = { TextButton(onClick = { removeTarget = null; scope.launch { error = explain(SafetyManager.remove(m.uid)) } }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("Keep") } }
        )
    }
}

@Composable
private fun WalkerCard(w: SafetyWalk, trail: List<RoutePoint>, now: Long, ctx: Context) {
    val fresh = SafetyLogic.freshness(w, now)
    var open by remember(w.uid) { mutableStateOf(w.sos) }
    val unit = DistanceUnit.MILES
    val color = when { w.sos -> SosRed; fresh == ShareFreshness.LIVE -> LiveGreen; else -> StaleAmber }
    SCard(border = color.copy(alpha = 0.6f)) {
        Row(Modifier.clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text(w.name + if (w.sos) " · SOS" else "", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(
                    when (fresh) {
                        ShareFreshness.LIVE -> "Live · updated ${SafetyLogic.agoText(now - w.updatedAt)}"
                        ShareFreshness.STALE -> "Last seen ${SafetyLogic.agoText(now - w.updatedAt)}. They may be out of signal."
                        ShareFreshness.ENDED -> "Sharing ended ${SafetyLogic.agoText(now - w.updatedAt)}"
                    },
                    color = if (fresh == ShareFreshness.LIVE) TextMuted else StaleAmber, fontSize = 12.sp
                )
            }
            Text(if (open) "▲" else "▼", color = TextMuted)
        }
        Spacer(Modifier.height(8.dp))
        SBody(
            "${unit.valueText(w.distanceM / 1000.0, 2)} ${unit.short} · ${formatPace((w.speedMps * 3.6).takeIf { it > 0.3 }, unit)} ${paceUnitLabel(unit)}" +
                if (w.dueAt > 0 && w.dueAt > now) " · Due back in ${SafetyLogic.untilText(w.dueAt - now)}" else "",
            TextSecondary, 13
        )
        if (open) {
            Spacer(Modifier.height(10.dp))
            WalkMap(
                trail.ifEmpty { listOf(RoutePoint(w.lat, w.lng)) }, Modifier.fillMaxWidth().height(220.dp), follow = true,
                markerColor = color, accuracyM = w.accuracyM, showStart = false,
                description = "Map showing where ${w.name} is now",
                offlineNote = "Map pictures can't load right now. Their location still updates."
            )
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(onClick = { ctx.openMap(w.lat, w.lng, w.name) }, shape = RoundedCornerShape(12.dp)) { Text("Open in Maps") }
    }
}

/** Who gets the SOS and missed-timer texts: up to 5 people, kept only on this phone (SafetySms). */
@Composable
private fun SmsContactsCard() {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(com.holysteps.app.data.SafetySms.contacts(ctx)) }
    var name by remember { mutableStateOf("") }
    var number by remember { mutableStateOf("") }
    SCard {
        STitle("Who gets my safety texts")
        SBody(com.holysteps.app.data.SafetySms.EXPLAIN, TextMuted, 12)
        Spacer(Modifier.height(8.dp))
        list.forEachIndexed { i, c ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("${c.name.ifBlank { "Contact" }} · ${c.number}", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    list = list.filterIndexed { j, _ -> j != i }
                    com.holysteps.app.data.SafetySms.setContacts(ctx, list)
                }) { Text("Remove") }
            }
        }
        if (list.size < 5) {
            OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = number, onValueChange = { number = it.take(16) }, label = { Text("Mobile number") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                isError = number.isNotBlank() && SafetyLogic.cleanEmergencyNumber(number) == null)
            Spacer(Modifier.height(6.dp))
            Button(enabled = SafetyLogic.cleanEmergencyNumber(number) != null, onClick = {
                val next = list + com.holysteps.app.data.SafetySms.Contact(name, number)
                if (com.holysteps.app.data.SafetySms.setContacts(ctx, next)) { list = com.holysteps.app.data.SafetySms.contacts(ctx); name = ""; number = "" }
            }) { Text("Add") }
        }
    }
}
