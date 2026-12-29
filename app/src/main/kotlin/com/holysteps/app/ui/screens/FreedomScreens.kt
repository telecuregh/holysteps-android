package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.SystemClock
import android.provider.ContactsContract
import android.view.WindowManager
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.holysteps.app.audio.MusicPhase
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.data.*
import com.holysteps.app.ui.art.SceneArt
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.UUID

// ═══════════════════════════════════════════════════════════════════════════════
// Freedom screens. Every screen here blocks screenshots and hides itself in the
// recent-apps preview; all but "Need help now" sit behind the optional lock.
// ═══════════════════════════════════════════════════════════════════════════════

internal val FreeGreen = Color(0xFF34D399)
internal val HeldBlue = Color(0xFF60A5FA)
internal val SlipAmber = Color(0xFFFBBF24)
internal val HelpCoral = Color(0xFFF97366)

// ── Lock ─────────────────────────────────────────────────────────────────────

/**
 * The optional lock uses the phone's own screen lock (fingerprint, face or PIN).
 * Once unlocked it stays open while the person moves between Freedom screens,
 * and locks again a minute after they leave Freedom or the app.
 */
object FreedomLock {
    private const val GRACE_MS = 60_000L
    @Volatile private var unlocked = false
    @Volatile private var lastLeaveMs = 0L
    private var visible = 0 // main thread only

    fun deviceSecure(context: Context): Boolean =
        runCatching { context.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true }.getOrDefault(false)

    fun isLocked(context: Context, s: FreedomState): Boolean {
        if (!s.lockEnabled || !deviceSecure(context)) return false
        if (!unlocked) return true
        return visible == 0 && lastLeaveMs != 0L && SystemClock.elapsedRealtime() - lastLeaveMs > GRACE_MS
    }

    fun markUnlocked() { unlocked = true; lastLeaveMs = 0L }
    fun enter() { visible++ }
    fun leave() { visible = (visible - 1).coerceAtLeast(0); if (visible == 0) lastLeaveMs = SystemClock.elapsedRealtime() }
    fun backgrounded() { lastLeaveMs = SystemClock.elapsedRealtime() }
    fun foregrounded() {
        if (lastLeaveMs != 0L && SystemClock.elapsedRealtime() - lastLeaveMs > GRACE_MS) unlocked = false
    }
}

/** Keeps FLAG_SECURE on while any Freedom screen is showing (counted, so moving between them never drops it). */
private object FreedomSecureWindow {
    private var count = 0
    fun acquire(activity: Activity) { if (count++ == 0) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    fun release(activity: Activity) {
        count = (count - 1).coerceAtLeast(0)
        if (count == 0) activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun SecureFreedomWindow() {
    val activity = LocalContext.current.findActivity() ?: return
    DisposableEffect(activity) {
        FreedomSecureWindow.acquire(activity)
        onDispose { FreedomSecureWindow.release(activity) }
    }
}

/** Asks for the phone's own screen lock. Returns a function that shows the prompt. */
@Composable
private fun rememberDeviceAuth(onSuccess: () -> Unit, onFail: (String) -> Unit = {}): () -> Unit {
    val context = LocalContext.current
    val success by rememberUpdatedState(onSuccess)
    val fail by rememberUpdatedState(onFail)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) success() else fail("")
    }
    return remember(context) {
        {
            if (!FreedomLock.deviceSecure(context)) {
                success()
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val builder = BiometricPrompt.Builder(context)
                    .setTitle("Unlock Freedom")
                    .setSubtitle("Use your phone's screen lock")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    builder.setAllowedAuthenticators(
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                    )
                } else {
                    @Suppress("DEPRECATION")
                    builder.setDeviceCredentialAllowed(true)
                }
                runCatching {
                    builder.build().authenticate(CancellationSignal(), context.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { success() }
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { fail(errString.toString()) }
                    })
                }.onFailure { fail("") }
            } else {
                val km = context.getSystemService(KeyguardManager::class.java)
                @Suppress("DEPRECATION")
                val intent = km?.createConfirmDeviceCredentialIntent("Unlock Freedom", "Use your phone's screen lock")
                if (intent != null) runCatching { launcher.launch(intent) }.onFailure { fail("") } else success()
            }
        }
    }
}

@Composable
private fun FreedomLockScreen(onUnlocked: () -> Unit, onBack: () -> Unit) {
    var error by remember { mutableStateOf("") }
    val auth = rememberDeviceAuth(onSuccess = onUnlocked, onFail = { error = it })
    LaunchedEffect(Unit) { auth() }
    Column(
        Modifier.fillMaxSize().background(BgDark).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Box(Modifier.size(84.dp).clip(CircleShape).background(PurplePrimary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Lock, null, tint = PurpleText, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(18.dp))
        Text("Freedom is locked", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text("Use your phone's screen lock to open it.", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
        if (error.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(error, color = Warning, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = { error = ""; auth() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
        ) { Text("Unlock", fontWeight = FontWeight.Bold, color = PremiumText) }
        TextButton(onClick = onBack) { Text("Back", color = TextMuted) }
    }
}

/** Loads the private store, then shows the lock (if on) or [content]. */
@Composable
internal fun FreedomGate(onBack: () -> Unit, content: @Composable (FreedomState) -> Unit) {
    val context = LocalContext.current
    val fs by FreedomStore.state.collectAsState()
    val ready by FreedomStore.ready.collectAsState()
    SecureFreedomWindow()
    var tick by remember { mutableIntStateOf(0) }
    val locked = remember(ready, fs.lockEnabled, tick) { ready && FreedomLock.isLocked(context, fs) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        FreedomLock.enter()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> FreedomLock.backgrounded()
                Lifecycle.Event.ON_START -> { FreedomLock.foregrounded(); tick++ }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); FreedomLock.leave() }
    }
    when {
        !ready -> Box(Modifier.fillMaxSize().background(BgDark), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = PurpleText)
        }
        locked -> FreedomLockScreen(onUnlocked = { FreedomLock.markUnlocked(); tick++ }, onBack = onBack)
        else -> content(fs)
    }
}

// ── Small shared pieces ──────────────────────────────────────────────────────

@Composable
internal fun FreedomTopBar(title: String, onBack: () -> Unit, action: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 36.dp, start = 4.dp, end = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = TextPrimary) }
        Text(title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        action?.invoke()
    }
}

@Composable
internal fun FCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(16.dp)).padding(16.dp),
        content = content
    )
}

@Composable
private fun CardTitle(text: String) {
    Text(text, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
}

@Composable
internal fun ChoiceChip(label: String, selected: Boolean, color: Color = PurplePrimary, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) color.copy(alpha = 0.22f) else NeutralOverlay(0.05f))
            .border(1.dp, if (selected) color else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)
    ) { Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal) }
}

@Composable
private fun VerseBlock(v: FreedomVerse, onDark: Boolean = false) {
    Text(
        "“${v.text}”", color = if (onDark) Color.White else TextPrimary, fontSize = 15.sp, lineHeight = 22.sp,
        fontFamily = FontFamily.Serif
    )
    if (v.reference.isNotBlank()) {
        Spacer(Modifier.height(4.dp))
        Text("— ${v.reference}", color = if (onDark) Color.White.copy(alpha = 0.7f) else TextMuted, fontSize = 12.sp)
    }
    com.holysteps.app.ui.ShareQuoteLink(v.text, v.reference, color = if (onDark) Color.White.copy(alpha = 0.8f) else com.holysteps.app.ui.theme.GoldText, asCard = true)
}

private fun Context.dial(number: String) =
    runCatching { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${number.filter { it.isDigit() || it == '+' }}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

private fun Context.textTo(number: String, body: String) = runCatching {
    startActivity(
        Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${number.filter { it.isDigit() || it == '+' }}"))
            .putExtra("sms_body", body).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private fun Context.openWeb(url: String) =
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

@Composable
private fun HelplineRow(h: FreedomHelpline, onDark: Boolean = false) {
    val context = LocalContext.current
    val title = if (onDark) Color.White else TextPrimary
    val body = if (onDark) Color.White.copy(alpha = 0.75f) else TextMuted
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(h.name, color = title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(h.detail, color = body, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (h.emergency) SmallAction(com.holysteps.app.data.CrisisLine.CALL, onDark) { com.holysteps.app.data.CrisisLine.openDialer(context) }
            h.web?.let { u -> SmallAction(if (h.emergency) "Find a helpline" else "Find a group", onDark) { context.openWeb(u) } }
        }
    }
}

@Composable
private fun SmallAction(label: String, onDark: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (onDark) Color.White.copy(alpha = 0.14f) else PurplePrimary.copy(alpha = 0.14f))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp)
    ) { Text(label, color = if (onDark) Color.White else PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun PrivacyFooter() {
    val paired = FreedomStore.state.collectAsState().value.partner != null
    Text(
        if (paired) "🔒 Freedom stays on this phone, encrypted, and screenshots are blocked here. It's left out of backups unless you choose to include it. Otherwise, the only things that leave it are the items you chose to share with your accountability partner."
        else "🔒 Freedom stays on this phone, encrypted, and screenshots are blocked here. It's left out of backups unless you choose to include it.",
        color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun SaveFailedNotice() {
    val failed by FreedomStore.saveFailed.collectAsState()
    if (!failed) return
    Text(
        "This phone couldn't encrypt Freedom's data, so changes aren't being saved.",
        color = Warning, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
    )
}

/** Ticks once a minute so "5 hours free" stays true while the screen is open. */
@Composable
internal fun rememberNow(): Long {
    val now by produceState(System.currentTimeMillis()) {
        while (true) { delay(60_000); value = System.currentTimeMillis() }
    }
    return now
}

// ── Freedom home ─────────────────────────────────────────────────────────────

@Composable
fun FreedomScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    FreedomGate(onBack = onBack) { fs ->
        // Stay in setup until its last step is closed, even though the struggle now exists.
        var inSetup by rememberSaveable { mutableStateOf(!fs.isSetUp) }
        if (inSetup || !fs.isSetUp) {
            FreedomSetupFlow(fs = fs, onBack = onBack, onDone = { inSetup = false }, firstTime = true)
        } else {
            FreedomHome(state, fs, onAwardPoints = { viewModel.awardPoints(it) }, onNavigate = onNavigate, onBack = onBack)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FreedomHome(state: AppState, fs: FreedomState, onAwardPoints: (Int) -> Unit, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val active = fs.active ?: return
    val now = rememberNow()
    val today = todayString()
    val faith = state.user.contentMode.isFaith
    val profile = remember(active.kind, faith) { freedomProfile(active.kind, faith) }
    val narrator = state.narratorVoice()
    // Have the guided session ready before it's needed.
    LaunchedEffect(narrator) { VoicePacks.ensure(context, narrator, "freedom") }

    // Milestones reached since the last visit.
    val due = remember(active.id, active.milestonesAwarded, active.streakStartMs, now / 60_000L) { active.dueMilestones(now) }
    var celebrate by remember { mutableStateOf<List<Int>>(emptyList()) }
    LaunchedEffect(due) { if (due.isNotEmpty() && celebrate.isEmpty()) celebrate = due }
    var editWhy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        FreedomTopBar("Freedom", onBack) {
            IconButton(onClick = { onNavigate("freedom_settings") }) { Icon(Icons.Default.Settings, "Freedom settings", tint = TextMuted) }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            SaveFailedNotice()
            if (fs.struggles.size > 1) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 12.dp)) {
                    fs.struggles.forEach { s ->
                        ChoiceChip(s.displayName().replaceFirstChar { it.uppercase() }, s.id == active.id) {
                            FreedomStore.update { it.copy(activeId = s.id) }
                        }
                    }
                }
            }

            // ── Counter ──
            val (num, unit) = freedomCounterLabel(active.cleanMs(now))
            val days = active.currentDays(now)
            val next = nextMilestone(days)
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                    .background(cardBrush(Brush.linearGradient(listOf(Color(0xFF2D1B69), Color(0xFF134E4A)))))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                Text(num, color = Color.White, fontSize = 64.sp, fontWeight = FontWeight.Bold, lineHeight = 66.sp)
                Text(unit, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("from ${active.displayName()}", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp)
                if (next != null) {
                    Spacer(Modifier.height(14.dp))
                    val prev = FREEDOM_MILESTONES.lastOrNull { it <= days } ?: 0
                    val frac = ((active.cleanMs(now) - prev * DAY_MS).toFloat() / ((next - prev) * DAY_MS)).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { frac }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                        color = FreeGreen, trackColor = Color.White.copy(alpha = 0.15f)
                    )
                    Spacer(Modifier.height(6.dp))
                    val left = next - days
                    Text("Next: ${milestoneLabel(next)} · $left ${if (left == 1) "day" else "days"} to go",
                        color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }}
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val urgesRidden = fs.urges.count { it.struggleId == active.id && it.outcome != UrgeOutcome.SLIPPED }
                StatTile("${active.totalCleanDays(now)}", "Total clean days", Modifier.weight(1f))
                StatTile("${active.bestDays(now)}", "Best streak", Modifier.weight(1f))
                StatTile("$urgesRidden", "Urges ridden out", Modifier.weight(1f))
            }

            // ── Help now ──
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { onNavigate("freedom_urge") }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(29.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HelpCoral, contentColor = Color.White)
            ) { Text("I need help now", fontWeight = FontWeight.Bold, fontSize = 17.sp) }
            Text(
                "Tip: long-press the HolySteps icon for this any time.", color = TextMuted, fontSize = 11.sp,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )

            // ── Today ──
            Spacer(Modifier.height(16.dp))
            val todays = fs.checkInFor(active.id, today)
            FCard {
                CardTitle(if (todays == null) "How did today go?" else "Today: ${todays.status.label}")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayStatus.values().forEach { st ->
                        val color = when (st) { DayStatus.FREE -> FreeGreen; DayStatus.HELD -> HeldBlue; DayStatus.SLIPPED -> SlipAmber }
                        val sel = todays?.status == st
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                .background(if (sel) color.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                                .border(1.dp, if (sel) color else NeutralOverlay(0.1f), RoundedCornerShape(12.dp))
                                .clickable {
                                    if (st == DayStatus.SLIPPED) {
                                        onNavigate("freedom_slip")
                                    } else {
                                        // "First check-in today" is decided on the saved state, atomically, so a
                                        // double-tap can't award twice.
                                        val first = FreedomStore.updateReturning { s ->
                                            s.withCheckIn(FreedomCheckIn(today, active.id, st)) to (s.checkInFor(active.id, today) == null)
                                        } == true
                                        if (first) onAwardPoints(FREEDOM_CHECKIN_POINTS)
                                    }
                                }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(st.label, color = TextPrimary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                WeekStrip(fs, active.id)
                if (todays == null) {
                    Text("Honest answers only. Every check-in earns +$FREEDOM_CHECKIN_POINTS pts.", color = TextMuted, fontSize = 11.sp,
                        modifier = Modifier.padding(top = 8.dp))
                }
            }

            // ── 30-Day Plan ──
            Spacer(Modifier.height(12.dp))
            val planId = planIdFor(active.kind)
            val plan = freedomPlansFor(state.user.contentMode)[planId]
            if (plan != null) {
                val planDay = active.planDay
                val alreadyReadToday = active.planLastRead == today
                FCard(Modifier.clickable { onNavigate("freedom_plan") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            CardTitle(plan.title)
                            if (planDay == 0) {
                                Text(if (faith) "30-day reading plan · Start today" else "30-day plan · Start today", color = TextMuted, fontSize = 13.sp)
                            } else {
                                Text("Day $planDay of 30${if (alreadyReadToday) " · Done for today ✓" else if (faith) " · Read today's" else " · Today's page is ready"}", color = TextMuted, fontSize = 13.sp)
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { planDay / 30f }, modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    color = FreeGreen, trackColor = NeutralOverlay(0.1f)
                                )
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, "Open plan", tint = TextMuted)
                    }
                }
            }

            // ── Why ──
            Spacer(Modifier.height(12.dp))
            FCard(Modifier.clickable { editWhy = true }) {
                CardTitle("Why I'm doing this")
                Text(
                    active.why.ifBlank { "Tap to write your reason. You'll see it when it's hard." },
                    color = if (active.why.isBlank()) TextMuted else TextPrimary, fontSize = 15.sp, lineHeight = 21.sp,
                    fontFamily = if (active.why.isBlank()) FontFamily.Default else FontFamily.Serif
                )
            }

            if (active.focusTip.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("My one change")
                    Text(active.focusTip, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                    TextButton(onClick = { FreedomStore.update { it.withStruggle(active.copy(focusTip = "")) } }, contentPadding = PaddingValues(0.dp)) {
                        Text("Done with this", color = PurpleText, fontSize = 12.sp)
                    }
                }
            }

            // ── What the log shows ──
            val insights = remember(fs.urges, active.id) { freedomInsights(fs.urges, active.id) }
            if (insights != null) {
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("What your log shows")
                    InsightLine("You've ridden out ${insights.rodeOut} of ${insights.urgeCount} urges you logged.")
                    insights.hardestTime?.let { InsightLine("Hardest time: ${it.replaceFirstChar { c -> c.lowercase() }}.") }
                    insights.hardestDay?.let { InsightLine("Hardest day: $it.") }
                    if (insights.topTriggers.isNotEmpty()) InsightLine("Most often when you're ${insights.topTriggers.joinToString(" or ") { it.label.lowercase() }}.")
                    Text("Plan something else for those moments.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            // ── Recent urges: one logged by mistake can be removed ──
            val recentUrges = fs.urges.filter { it.struggleId == active.id && it.outcome != UrgeOutcome.SLIPPED }.takeLast(5).reversed()
            if (recentUrges.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Recent urges")
                    val fmt = remember { java.text.SimpleDateFormat("MMM d, h:mm a", java.util.Locale.US) }
                    recentUrges.forEach { u ->
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(fmt.format(java.util.Date(u.atMs)) + if (u.outcome == UrgeOutcome.REACHED_OUT) " · reached out" else " · rode it out",
                                color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { FreedomStore.update { it.withoutUrge(u.atMs, u.struggleId) } }) { Text("Remove", color = TextMuted, fontSize = 12.sp) }
                        }
                    }
                }
            }

            // ── Life insights ──
            val signals = remember(state.checkIns, state.stepHistory) { lifeSignalsFrom(state) }
            val report = remember(fs.urges, fs.checkIns, active, signals, now / 600_000L) { lifeInsightReport(fs, active.id, now, signals) }
            Spacer(Modifier.height(12.dp))
            FCard(Modifier.clickable { onNavigate("freedom_insights") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Life insights", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, "Open life insights", tint = TextMuted)
                }
                Spacer(Modifier.height(8.dp))
                if (!report.enoughData) {
                    Text(
                        "Log urges and check in each day. Once there's enough, this shows when hard moments happen, what lines up with them, and what's working.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Text(
                        "${report.hardMoments.coerceAtMost(MIN_MOMENTS)} of $MIN_MOMENTS hard moments logged",
                        color = PurpleText, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)
                    )
                } else {
                    val top = report.insights.take(2)
                    if (top.isEmpty()) Text("Nothing stands out yet. Patterns need a few more days.", color = TextMuted, fontSize = 13.sp)
                    top.forEach { InsightRow(it) }
                    Text("See all insights", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
                }
            }

            // ── Scripture (Faith) / a thought for the day (Wellness) ──
            Spacer(Modifier.height(12.dp))
            FCard {
                CardTitle(if (faith) "Today's verse" else "Today's thought")
                VerseBlock(freedomVerseOfTheDay(active.kind, Calendar.getInstance().get(Calendar.DAY_OF_YEAR), faith))
            }

            // ── Practical steps ──
            Spacer(Modifier.height(12.dp))
            FCard {
                CardTitle("Steps that help")
                profile.tips.forEach { tip ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text("•", color = FreeGreen.readable(), fontSize = 14.sp, modifier = Modifier.width(14.dp))
                        Text(tip, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            profile.safetyNote?.let { note ->
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SlipAmber.copy(alpha = 0.12f))
                        .border(1.dp, SlipAmber.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(14.dp)
                ) { Text("⚠️ $note", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp) }
            }

            // ── Accountability partner ──
            Spacer(Modifier.height(12.dp))
            PartnerCard(fs.partner) { onNavigate("freedom_partner") }

            // ── Site blocking (not in the Google Play build) ──
            if (com.holysteps.app.blocker.SiteBlocker.available) {
                Spacer(Modifier.height(12.dp))
                SiteBlockCard(fs.block) { onNavigate("freedom_block") }
            }

            // ── Music ──
            Spacer(Modifier.height(12.dp))
            MusicForMoment(MusicPhase.ANY, fs.active?.kind, onDark = false, onMore = { onNavigate("music") }, full = state.user.canUse(Feature.HYMNS))

            // ── People ──
            Spacer(Modifier.height(12.dp))
            FCard {
                CardTitle("People who can help")
                fs.trusted?.let { p ->
                    Text(p.name.ifBlank { "Your trusted person" }, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("They'll only see what you send.", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallAction("Call") { context.dial(p.phone) }
                        SmallAction("Text") { context.textTo(p.phone, trustedText(faith)) }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = NeutralOverlay(0.08f))
                } ?: run {
                    Text("Add someone you trust in settings, so help is one tap away.", color = TextMuted, fontSize = 12.sp)
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = NeutralOverlay(0.08f))
                }
                profile.helplines.forEach { HelplineRow(it) }
                if (faith) {
                    HorizontalDivider(Modifier.padding(vertical = 10.dp), color = NeutralOverlay(0.08f))
                    Text("Christ-centered recovery groups", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text("Find a Christ-centered recovery group near you, in person or online.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                    Spacer(Modifier.height(6.dp))
                    SmallAction("Find a group") { context.openWeb("https://holysteps.org/recovery") }
                }
            }
            Spacer(Modifier.height(16.dp))
            PrivacyFooter()
            Spacer(Modifier.height(32.dp))
        }
    }

    if (celebrate.isNotEmpty()) {
        val best = celebrate.max()
        val pts = celebrate.sumOf { milestonePoints(it) }
        fun award() {
            val reached = celebrate
            // Only milestones not already recorded as awarded earn points, decided atomically on the saved state.
            val earned = FreedomStore.updateReturning { s ->
                val st = s.struggles.firstOrNull { it.id == active.id } ?: return@updateReturning s to 0
                val fresh = reached.filter { it !in st.milestonesAwarded }
                if (fresh.isEmpty()) s to 0
                else s.withStruggle(st.copy(milestonesAwarded = st.milestonesAwarded + fresh)) to fresh.sumOf { milestonePoints(it) }
            } ?: 0
            if (earned > 0) onAwardPoints(earned)
            celebrate = emptyList()
        }
        AlertDialog(
            onDismissRequest = { award() },
            confirmButton = { TextButton(onClick = { award() }) { Text(if (faith) "Thank you, Lord" else "Keep going", color = PurpleText, fontWeight = FontWeight.Bold) } },
            title = { Text("🎉 ${milestoneLabel(best)} free", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        if (faith) "Look what God is doing in you. Keep going, one day at a time."
                        else "Look what you've built. Keep going, one day at a time.",
                        color = TextSecondary, fontSize = 14.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    VerseBlock(
                        if (faith) FreedomVerse("If therefore the Son makes you free, you will be free indeed.", "John 8:36")
                        else FreedomVerse("Every day you choose differently, the choice gets a little lighter.", "")
                    )
                    if (pts > 0) {
                        Spacer(Modifier.height(10.dp))
                        Text("+$pts pts", color = GoldText, fontWeight = FontWeight.Bold)
                    }
                }
            },
            containerColor = SolidSurface
        )
    }

    if (editWhy) {
        var text by remember { mutableStateOf(active.why) }
        AlertDialog(
            onDismissRequest = { editWhy = false },
            confirmButton = {
                TextButton(onClick = {
                    FreedomStore.update { s -> s.withStruggle(active.copy(why = text.trim().take(200))) }
                    editWhy = false
                }) { Text("Save", color = PurpleText, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { editWhy = false }) { Text("Cancel", color = TextMuted) } },
            title = { Text("Why I'm doing this", color = TextPrimary) },
            text = { WhyField(text) { text = it } },
            containerColor = SolidSurface
        )
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(vertical = 12.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 14.sp)
    }
}

@Composable
private fun InsightLine(text: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text("•", color = PurpleText, fontSize = 14.sp, modifier = Modifier.width(14.dp))
        Text(text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

private fun lifeSignalsFrom(state: AppState) = LifeSignals(
    moodByDate = state.checkIns.associate { it.date to it.mood },
    sleepByDate = state.checkIns.filter { it.sleep.isNotBlank() }.associate { it.date to it.sleep },
    stepsByDate = state.stepHistory
)

private fun InsightTone.accent(): Color = when (this) {
    InsightTone.HEADS_UP -> HelpCoral
    InsightTone.PATTERN -> HeldBlue
    InsightTone.STRENGTH -> FreeGreen
}

private fun InsightTone.label(): String = when (this) {
    InsightTone.HEADS_UP -> "Heads-up"
    InsightTone.PATTERN -> "Pattern"
    InsightTone.STRENGTH -> "Going well"
}

/** Freedom home: the way in to the accountability partner, with a dot when they've written. */
@Composable
private fun PartnerCard(link: PartnerLink?, onOpen: () -> Unit) {
    val me = PartnerSync.uid()
    val live by remember(link?.pairId) { if (link != null) PartnerSync.live(link.pairId) else kotlinx.coroutines.flow.flowOf(PartnerLive()) }
        .collectAsState(initial = PartnerLive())
    val unread = if (link != null && me != null) unreadFromPartner(live.messages, me, link.seenMs).size else 0
    FCard(Modifier.clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Accountability partner", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (unread > 0) {
                Box(Modifier.padding(end = 8.dp).clip(CircleShape).background(HelpCoral).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("$unread new", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Open accountability partner", tint = TextMuted)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                link == null -> "Someone to look out for you, and you for them. It's optional, and you choose exactly what's shared."
                live.ended -> "This partnership has ended."
                live.pair?.let { it.memberUids.size < 2 } == true -> "Waiting for your partner to join."
                else -> "Open to encourage each other or ask for support."
            },
            color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
        )
    }
}

/** Freedom home: the way in to site blocking, and whether it is on. */
@Composable
private fun SiteBlockCard(block: com.holysteps.app.blocker.BlockSettings, onOpen: () -> Unit) {
    val running by com.holysteps.app.blocker.DnsVpnService.running.collectAsState()
    val status = com.holysteps.app.blocker.SiteBlocker.status(block, running)
    FCard(Modifier.clickable { onOpen() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Site blocking", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (status == com.holysteps.app.blocker.FilterStatus.STOPPED) {
                Box(Modifier.padding(end = 8.dp).clip(CircleShape).background(HelpCoral).padding(horizontal = 8.dp, vertical = 2.dp)) {
                    Text("Not running", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
            Icon(Icons.AutoMirrored.Filled.ArrowForward, "Open site blocking", tint = TextMuted)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            when (status) {
                com.holysteps.app.blocker.FilterStatus.RUNNING -> "On. Adult and gambling sites, and your own list, are blocked on this phone."
                com.holysteps.app.blocker.FilterStatus.STOPPED -> "Turned on, but Android stopped it. Open to turn it back on."
                else -> "Make the sites that pull you under harder to reach. Private, on this phone."
            },
            color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
        )
    }
}

/** One insight, compact (Freedom home). */
@Composable
private fun InsightRow(i: LifeInsight) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Box(Modifier.padding(top = 3.dp).width(4.dp).height(34.dp).clip(RoundedCornerShape(2.dp)).background(i.tone.accent()))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(i.title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(i.body, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}

/** One insight, in full (insights screen). The label is text, so meaning never depends on colour alone. */
@Composable
private fun InsightCard(i: LifeInsight) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(16.dp))
    ) {
        Box(Modifier.width(5.dp).fillMaxHeight().background(i.tone.accent()))
        Column(Modifier.padding(16.dp)) {
            Text(i.tone.label().uppercase(), color = i.tone.accent(), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text(i.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(i.body, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun RiskMapCard(map: RiskMap) {
    FCard {
        CardTitle("When hard moments happen")
        val labels = listOf("Morning", "Afternoon", "Evening", "Night")
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.width(34.dp))
            labels.forEach { Text(it, color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
        }
        val letters = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        map.cells.forEachIndexed { day, row ->
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(letters[day], color = TextMuted, fontSize = 11.sp, modifier = Modifier.width(34.dp))
                row.forEachIndexed { w, n ->
                    val a = if (n == 0 || map.peak == 0) 0.05f else 0.2f + 0.7f * (n.toFloat() / map.peak)
                    Box(
                        Modifier.weight(1f).padding(horizontal = 2.dp).height(28.dp).clip(RoundedCornerShape(6.dp))
                            .background(if (n == 0) NeutralOverlay(a) else HelpCoral.copy(alpha = a)),
                        contentAlignment = Alignment.Center
                    ) { if (n > 0) Text("$n", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        Text(
            "Darker means more. Based on ${map.total} urges and slips you logged. Morning is 5 a.m.–noon, afternoon to 5, evening to 9, night 9 p.m.–5 a.m.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun WeeksCard(weeks: List<WeekBucket>) {
    FCard {
        CardTitle("The last eight weeks")
        val peak = weeks.maxOf { it.hard }.coerceAtLeast(1)
        Row(Modifier.fillMaxWidth().height(86.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
            weeks.forEach { w ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                    if (w.hard > 0) Text("${w.hard}", color = TextMuted, fontSize = 11.sp)
                    val h = (60f * w.hard / peak).dp
                    Column(Modifier.fillMaxWidth().height(h).clip(RoundedCornerShape(4.dp))) {
                        if (w.slips > 0) Box(Modifier.fillMaxWidth().weight(w.slips.toFloat()).background(SlipAmber))
                        if (w.hard - w.slips > 0) Box(Modifier.fillMaxWidth().weight((w.hard - w.slips).toFloat()).background(HeldBlue))
                    }
                    if (w.hard == 0) Box(Modifier.fillMaxWidth().height(2.dp).background(NeutralOverlay(0.12f)))
                }
            }
        }
        Text(
            "Oldest week on the left, this week on the right. Blue is urges you rode out or reached out through; amber is slips. Logging more also raises the count, so read it kindly.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun FreedomInsightsScreen(state: AppState, onBack: () -> Unit) {
    FreedomGate(onBack = onBack) { fs ->
        val active = fs.active
        if (active == null) {
            LaunchedEffect(Unit) { onBack() }
            return@FreedomGate
        }
        val now = rememberNow()
        val signals = remember(state.checkIns, state.stepHistory) { lifeSignalsFrom(state) }
        val report = remember(fs.urges, fs.checkIns, active, signals, now / 600_000L) { lifeInsightReport(fs, active.id, now, signals) }
        Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
            FreedomTopBar("Life insights", onBack)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "Patterns in what you've logged about ${active.displayName()}. They're clues, not causes, and they never leave this phone.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
                )
                if (!report.enoughData) {
                    FCard {
                        CardTitle("Not enough yet, and that's okay")
                        Text(
                            "Insights appear after about $MIN_MOMENTS logged urges or slips, or ten days of check-ins. Each time an urge hits, log it from “I need help now”, with what set it off. Check in each evening, even on good days.",
                            color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                        )
                        Text(
                            "${report.hardMoments.coerceAtMost(MIN_MOMENTS)} of $MIN_MOMENTS hard moments · ${report.checkInDays.coerceAtMost(10)} of 10 check-ins",
                            color = PurpleText, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                } else {
                    if (report.insights.isEmpty()) {
                        FCard { Text("Nothing stands out yet. Patterns need a few more days of logging, and some people simply don't have a clear one.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }
                    }
                    report.insights.forEach { InsightCard(it) }
                    report.riskMap?.let { RiskMapCard(it) }
                    WeeksCard(report.weeks)
                }
                FCard {
                    CardTitle("What these use")
                    Text(
                        "Your urge log, your Freedom check-ins and your slips, plus the sleep and mood from your daily check-in and your step counts from the rest of HolySteps when you have them. It's all worked out on this phone. Nothing about Freedom is sent anywhere.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                    )
                }
                PrivacyFooter()
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** The last seven days at a glance. */
@Composable
private fun WeekStrip(fs: FreedomState, struggleId: String) {
    val cal = Calendar.getInstance()
    val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    val weekday = java.text.SimpleDateFormat("EEE", com.holysteps.app.i18n.I18n.locale)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        for (back in 6 downTo 0) {
            val c = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -back) }
            val status = fs.checkInFor(struggleId, fmt.format(c.time))?.status
            val color = when (status) { DayStatus.FREE -> FreeGreen; DayStatus.HELD -> HeldBlue; DayStatus.SLIPPED -> SlipAmber; null -> null }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(weekday.format(c.time).trimEnd('.'), color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(5.dp))
                Box(Modifier.widthIn(max=34.dp).fillMaxWidth(.92f).aspectRatio(1f).clip(CircleShape)
                    .background(if(back==0) Color(0xFFEFCC8C) else NeutralOverlay(0.06f))
                    .border(2.dp, color ?: NeutralOverlay(0.16f), CircleShape),
                    contentAlignment = Alignment.Center) {
                    Text(c.get(Calendar.DAY_OF_MONTH).toString(), color=if(back==0) Color(0xFF231806) else TextPrimary,fontSize=13.sp)
                }
            }
        }
    }
}

@Composable
private fun WhyField(value: String, onChange: (String) -> Unit) {
    val faith = LocalContentMode.current.isFaith
    Column {
        OutlinedTextField(
            value = value, onValueChange = { onChange(it.take(200)) },
            placeholder = { Text(if (faith) "For my family, to be close to God…" else "For my family, to feel like myself again…", color = TextMuted, fontSize = 13.sp) },
            modifier = Modifier.fillMaxWidth(), minLines = 2,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.15f)
            )
        )
        Spacer(Modifier.height(8.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("For my family", if (faith) "To be close to God" else "To feel like myself", "For my health", "For my future", "To be free").forEach { s ->
                ChoiceChip(s, value == s) { onChange(s) }
            }
        }
    }
}

// ── Setup ────────────────────────────────────────────────────────────────────

internal enum class SetupStep { INTRO, KIND, SINCE, WHY, PERSON, DONE }

/** Route "freedom_setup": add another struggle (or set up, if nothing is there yet). */
@Composable
fun FreedomSetupScreen(onBack: () -> Unit) {
    FreedomGate(onBack = onBack) { fs ->
        FreedomSetupFlow(fs = fs, onBack = onBack, onDone = onBack, firstTime = false)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FreedomSetupFlow(
    fs: FreedomState, onBack: () -> Unit, onDone: () -> Unit, firstTime: Boolean,
    startStep: SetupStep? = null, startKind: FreedomKind? = null
) {
    val context = LocalContext.current
    val faith = LocalContentMode.current.isFaith
    val adding = !firstTime
    var step by rememberSaveable { mutableStateOf(startStep ?: if (adding) SetupStep.KIND else SetupStep.INTRO) }
    var kind by rememberSaveable { mutableStateOf(startKind) }
    var custom by rememberSaveable { mutableStateOf("") }
    var nickname by rememberSaveable { mutableStateOf("") }
    var daysFree by rememberSaveable { mutableIntStateOf(0) }
    var why by rememberSaveable { mutableStateOf("") }
    var personName by rememberSaveable { mutableStateOf(fs.trusted?.name ?: "") }
    var personPhone by rememberSaveable { mutableStateOf(fs.trusted?.phone ?: "") }
    var reminderOn by rememberSaveable { mutableStateOf(true) }

    val pickContact = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val uri = r.data?.data ?: return@rememberLauncherForActivityResult
        readPickedContact(context, uri)?.let { (n, p) -> personName = n; personPhone = p }
    }

    fun finish() {
        val now = System.currentTimeMillis()
        val k = kind ?: return
        val struggle = FreedomStruggle(
            id = UUID.randomUUID().toString().replace("-", "").take(12),
            kind = k, customName = custom.trim().take(60), nickname = nickname.trim().take(40), why = why.trim().take(200),
            createdMs = now, streakStartMs = now - daysFree * DAY_MS
        )
        val person = personPhone.trim().takeIf { it.count(Char::isDigit) >= 7 }?.let { TrustedPerson(personName.trim().take(60), it.take(30)) }
        FreedomStore.update { s ->
            s.copy(
                struggles = (s.struggles + struggle).takeLast(MAX_STRUGGLES),
                activeId = struggle.id,
                trusted = person ?: s.trusted,
                reminderHour = if (adding) s.reminderHour else if (reminderOn) 21 else -1
            )
        }
    }

    val back: () -> Unit = {
        when (step) {
            SetupStep.INTRO -> onBack()
            SetupStep.KIND -> if (adding) onBack() else step = SetupStep.INTRO
            SetupStep.SINCE -> step = SetupStep.KIND
            SetupStep.WHY -> step = SetupStep.SINCE
            SetupStep.PERSON -> step = SetupStep.WHY
            SetupStep.DONE -> onDone()
        }
    }
    BackHandler(onBack = back)

    Column(Modifier.fillMaxSize().background(BgDark)) {
        FreedomTopBar(if (adding) "Add another" else "Freedom", back)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
            when (step) {
                SetupStep.INTRO -> {
                    Spacer(Modifier.height(12.dp))
                    Text("🕊️", fontSize = 44.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Break free, one day at a time", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (faith) "Freedom helps you fight a habit or addiction with God's help: a counter, a guided session for hard moments, honest check-ins, Scripture and real help when you need it."
                        else "Freedom helps you break a habit or addiction: a counter, a guided calm session for hard moments, honest check-ins, a 30-day plan and real help when you need it.",
                        color = TextSecondary, fontSize = 15.sp, lineHeight = 22.sp
                    )
                    Spacer(Modifier.height(18.dp))
                    FCard {
                        Text("🔒 It's completely private", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "What you share here stays on this phone, encrypted. It never shows up anywhere else in HolySteps, and it's left out of backups unless you choose to include it. You can add a lock and erase it any time.",
                            color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
                        )
                    }
                }
                SetupStep.KIND -> {
                    Spacer(Modifier.height(8.dp))
                    Text("What do you want freedom from?", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                    Text("This is how Freedom knows how to help. Only you will see it.", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    val taken = fs.struggles.map { it.kind }.filter { it != FreedomKind.OTHER && it != FreedomKind.PRIVATE }
                    FreedomKind.values().filter { it !in taken }.forEach { k ->
                        val sel = kind == k
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (sel) PurplePrimary.copy(alpha = 0.2f) else BgSurface)
                                .border(1.dp, if (sel) PurpleLight else NeutralOverlay(0.06f), RoundedCornerShape(14.dp))
                                .clickable { kind = k }.padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(if (sel) "●" else "○", color = if (sel) PurpleText else TextMuted, fontSize = 14.sp)
                            Spacer(Modifier.width(12.dp))
                            Text(k.label, color = TextPrimary, fontSize = 15.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal)
                        }
                    }
                    if (kind == FreedomKind.OTHER) {
                        Spacer(Modifier.height(8.dp))
                        FreedomField(custom, { custom = it.take(60) }, "What is it?", "In your own words")
                    }
                    if (kind != null) {
                        Spacer(Modifier.height(8.dp))
                        FreedomField(nickname, { nickname = it.take(40) }, "A private name for it (optional)", "e.g. Goliath, the habit")
                        Text("If you add one, Freedom uses it instead.", color = TextMuted, fontSize = 11.sp)
                    }
                }
                SetupStep.SINCE -> {
                    Spacer(Modifier.height(8.dp))
                    Text("How long have you been free?", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                    Text("Starting today is a strong place to start.", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(24.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        StepperButton("−") { daysFree = (daysFree - 1).coerceAtLeast(0) }
                        Column(Modifier.width(150.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$daysFree", color = TextPrimary, fontSize = 52.sp, fontWeight = FontWeight.Bold)
                            Text(if (daysFree == 1) "day" else "days", color = TextMuted, fontSize = 14.sp)
                        }
                        StepperButton("+") { daysFree = (daysFree + 1).coerceAtMost(3650) }
                    }
                    Spacer(Modifier.height(20.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0 to "Starting today", 1 to "1 day", 7 to "1 week", 30 to "30 days", 90 to "90 days", 365 to "1 year").forEach { (d, label) ->
                            ChoiceChip(label, daysFree == d) { daysFree = d }
                        }
                    }
                }
                SetupStep.WHY -> {
                    Spacer(Modifier.height(8.dp))
                    Text("Why do you want to be free?", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                    Text("You'll see this when it's hard. Optional.", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    WhyField(why) { why = it }
                }
                SetupStep.PERSON -> {
                    Spacer(Modifier.height(8.dp))
                    Text("Who can you reach out to?", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 29.sp)
                    Text("One tap calls or texts them when it's hard. Optional.", color = TextMuted, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { runCatching { pickContact.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } },
                        modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(12.dp)
                    ) { Text("Choose from contacts", color = TextPrimary) }
                    Spacer(Modifier.height(10.dp))
                    FreedomField(personName, { personName = it.take(60) }, "Name", if (faith) "e.g. Pastor Mike" else "e.g. Sam")
                    Spacer(Modifier.height(8.dp))
                    FreedomField(personPhone, { personPhone = it.take(30) }, "Phone number", "", KeyboardType.Phone)
                    Spacer(Modifier.height(12.dp))
                    FCard {
                        Text("What they'll get if you tap Text:", color = TextMuted, fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("“${trustedText(faith)}”", color = TextPrimary, fontSize = 14.sp, fontFamily = FontFamily.Serif)
                        Text("Nothing more, unless you add it.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                    }
                }
                SetupStep.DONE -> {
                    Spacer(Modifier.height(12.dp))
                    Text("✓ You're set", color = FreeGreen.readable(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(if (faith) "God is with you in this. So is Freedom." else "You're not doing this alone. Freedom is with you.", color = TextSecondary, fontSize = 15.sp)
                    Spacer(Modifier.height(16.dp))
                    FCard {
                        Text("When an urge hits", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Long-press the HolySteps icon and tap Need help now, or open Freedom in the ${if (faith) "Faith" else "Mind"} tab.",
                            color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                    if (!adding) {
                        Spacer(Modifier.height(10.dp))
                        FCard {
                            SettingSwitch(
                                "Evening check-in", "A quiet reminder at 9 PM. It never says what it's about.", reminderOn
                            ) { on -> reminderOn = on; FreedomStore.update { it.copy(reminderHour = if (on) 21 else -1) } }
                            HorizontalDivider(Modifier.padding(vertical = 8.dp), color = NeutralOverlay(0.08f))
                            LockSwitch(fs)
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }

        // ── Bottom button ──
        val ready = when (step) {
            SetupStep.KIND -> kind != null && (kind != FreedomKind.OTHER || custom.isNotBlank())
            else -> true
        }
        val label = when (step) {
            SetupStep.INTRO -> "Get started"
            SetupStep.WHY -> if (why.isBlank()) "Skip" else "Continue"
            SetupStep.PERSON -> if (personPhone.isBlank()) "Skip for now" else "Continue"
            SetupStep.DONE -> if (adding) "Done" else "Open Freedom"
            else -> "Continue"
        }
        Button(
            onClick = {
                when (step) {
                    SetupStep.INTRO -> step = SetupStep.KIND
                    SetupStep.KIND -> step = SetupStep.SINCE
                    SetupStep.SINCE -> step = SetupStep.WHY
                    SetupStep.WHY -> step = if (adding && fs.trusted != null) { finish(); SetupStep.DONE } else SetupStep.PERSON
                    SetupStep.PERSON -> { finish(); step = SetupStep.DONE }
                    SetupStep.DONE -> onDone()
                }
            },
            enabled = ready,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp).padding(bottom = 28.dp).height(54.dp),
            shape = RoundedCornerShape(27.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary), disabledContainerColor = NeutralOverlay(0.08f), disabledContentColor = TextMuted)
        ) { Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PremiumText) }
    }
}

@Composable
private fun StepperButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(NeutralOverlay(0.08f)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = TextPrimary, fontSize = 26.sp) }
}

@Composable
internal fun FreedomField(value: String, onChange: (String) -> Unit, label: String, placeholder: String, keyboard: KeyboardType = KeyboardType.Text) {
    OutlinedTextField(
        value = value, onValueChange = onChange, singleLine = true,
        label = { Text(label, fontSize = 13.sp) },
        placeholder = { if (placeholder.isNotBlank()) Text(placeholder, color = TextMuted, fontSize = 13.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.fillMaxWidth(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
            focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.15f),
            focusedLabelColor = PurpleLight, unfocusedLabelColor = TextMuted
        )
    )
}

private fun readPickedContact(context: Context, uri: Uri): Pair<String, String>? = runCatching {
    context.contentResolver.query(
        uri, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null
    )?.use { c -> if (c.moveToFirst()) (c.getString(0).orEmpty() to c.getString(1).orEmpty()) else null }
}.getOrNull()

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = if (enabled) TextPrimary else TextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked, onCheckedChange = onChange, enabled = enabled,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accentTrack(PurplePrimary))
        )
    }
}

/** Turning the lock on asks for the screen lock once, so the person knows it works. */
@Composable
private fun LockSwitch(fs: FreedomState) {
    val context = LocalContext.current
    val secure = remember { FreedomLock.deviceSecure(context) }
    val enable = rememberDeviceAuth(onSuccess = {
        FreedomLock.markUnlocked()
        FreedomStore.update { it.copy(lockEnabled = true) }
    })
    SettingSwitch(
        "Lock Freedom",
        if (secure) "Opens with your fingerprint, face or PIN." else "Set a screen lock on your phone first.",
        fs.lockEnabled && secure, enabled = secure
    ) { on -> if (on) enable() else FreedomStore.update { it.copy(lockEnabled = false) } }
}

// ── Need help now ────────────────────────────────────────────────────────────

enum class UrgePhase { START, SESSION, LOG, DONE }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreedomUrgeScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit, startPhase: UrgePhase = UrgePhase.START) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    SecureFreedomWindow()
    val fs by FreedomStore.state.collectAsState()
    val active = fs.active
    // Opened from an unlocked Freedom, this screen counts as inside it; opened cold
    // (the icon shortcut) while Freedom is locked, it helps right away but stays
    // neutral — the general session, the crisis line — until the person unlocks.
    val inside = remember { !FreedomLock.isLocked(context, FreedomStore.state.value) }
    var tick by remember { mutableIntStateOf(0) }
    val locked = remember(fs.lockEnabled, tick) { FreedomLock.isLocked(context, fs) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        if (inside) FreedomLock.enter()
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> FreedomLock.backgrounded()
                Lifecycle.Event.ON_START -> { FreedomLock.foregrounded(); tick++ }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer); if (inside) FreedomLock.leave() }
    }
    val unlock = rememberDeviceAuth(onSuccess = { FreedomLock.markUnlocked(); tick++ })
    val kind = if (locked) null else active?.kind
    val journey = remember(kind, faith) { urgeJourneyFor(kind, faith) }
    val playback by SanctuaryEngine.state.collectAsState()
    val isThis = playback.journeyId == journey.id && (playback.active || playback.finished)
    var phase by rememberSaveable { mutableStateOf(startPhase) }
    var reachedOut by rememberSaveable { mutableStateOf(false) }
    // The urge note just saved (time, struggle), so a mistaken Save can be taken back from the next step.
    var savedUrge by remember { mutableStateOf<Pair<Long, String>?>(null) }
    val narrator = state.narratorVoice()
    LaunchedEffect(narrator) { VoicePacks.ensure(context, narrator, "freedom") }
    LaunchedEffect(isThis, playback.finished) {
        if (phase == UrgePhase.SESSION && isThis && playback.finished) phase = if (active != null) UrgePhase.LOG else UrgePhase.DONE
    }
    DisposableEffect(Unit) {
        onDispose {
            val s = SanctuaryEngine.state.value
            if (s.active && isFreedomJourney(s.journeyId)) SanctuaryEngine.stop()
        }
    }

    fun begin() {
        SanctuaryEngine.play(
            context, journey, voice = narrator, soundscape = Soundscape.SANCTUARY,
            volume = state.sanctuaryAmbientVolume, afterglowMinutes = 0
        )
        phase = UrgePhase.SESSION
    }
    fun okayNow() {
        if (SanctuaryEngine.state.value.active) SanctuaryEngine.stop()
        phase = if (active != null) UrgePhase.LOG else UrgePhase.DONE
    }
    fun callTrusted() { fs.trusted?.let { reachedOut = true; context.dial(it.phone) } }
    fun textTrusted() { fs.trusted?.let { reachedOut = true; context.textTo(it.phone, trustedText(faith)) } }
    // The accountability partner, if the person set one up: one tap asks them to pray or call. Reaching out counts as reaching out.
    val partnerScope = rememberCoroutineScope()
    var partnerMsg by rememberSaveable { mutableStateOf("") }
    fun messagePartner() {
        if (partnerMsg == "Sent ✓") return
        partnerScope.launch {
            partnerMsg = when (PartnerSync.send(PartnerKind.STRUGGLING, partnerStrugglingText(faith))) {
                PartnerSync.Outcome.SENT, PartnerSync.Outcome.ALREADY_SENT -> { reachedOut = true; "Sent ✓" }
                PartnerSync.Outcome.FAILED -> "Couldn't send. Try again, or call someone."
            }
        }
    }

    BackHandler(enabled = phase == UrgePhase.SESSION) { okayNow() }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0718))) {
        SceneArt(SceneKind.NIGHT, Modifier.fillMaxSize())
        // A deeper scrim while there's text to read; lighter during the session so the night sky breathes.
        val scrimTop = if (phase == UrgePhase.SESSION) 0.35f else 0.55f
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = scrimTop), Color.Black.copy(alpha = 0.62f), Color.Black.copy(alpha = 0.88f)))))
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(top = 36.dp, start = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { if (phase == UrgePhase.SESSION) okayNow() else onBack() }) {
                    Icon(Icons.Default.Close, "Close", tint = Color.White)
                }
            }
            when (phase) {
                UrgePhase.START -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                    Spacer(Modifier.height(8.dp))
                    Text("You don't have to act on this.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("Urges rise, peak and pass. Let's ride this one out together.", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { begin() }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(29.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1147))
                    ) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Ride it out with me · ${journey.minutesLabel}", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Text("Headphones help if you're not alone.", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    Spacer(Modifier.height(18.dp))
                    fs.trusted?.let { p ->
                        val who = if (locked) "your person" else p.name.ifBlank { "them" }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassButton("Call $who", Modifier.weight(1f)) { callTrusted() }
                            GlassButton("Text $who", Modifier.weight(1f)) { textTrusted() }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (fs.partner != null && !locked) {
                        GlassButton(if (partnerMsg.isBlank()) "Message my partner" else partnerMsg, Modifier.fillMaxWidth()) { messagePartner() }
                        Spacer(Modifier.height(10.dp))
                    }
                    GlassButton(if (faith) "Walk and pray" else "Take a mindful walk", Modifier.fillMaxWidth()) { onNavigate(if (faith) "prayer_walk" else "mindful_walk") }
                    Spacer(Modifier.height(10.dp))
                    MusicForMoment(MusicPhase.URGE, kind, onDark = true, onMore = { onNavigate("music") }, full = state.user.canUse(Feature.HYMNS))
                    if (locked) {
                        Spacer(Modifier.height(10.dp))
                        GlassButton("Unlock for your own plan", Modifier.fillMaxWidth()) { unlock() }
                    }
                    active?.why?.takeIf { it.isNotBlank() && !locked }?.let { why ->
                        Spacer(Modifier.height(18.dp))
                        Text("Remember why", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        Text(why, color = Color.White, fontSize = 18.sp, fontFamily = FontFamily.Serif, lineHeight = 25.sp)
                    }
                    Spacer(Modifier.height(18.dp))
                    VerseBlock(kind?.let { freedomProfile(it, faith).verses.first() } ?: freedomSlipVerses(faith).first(), onDark = true)
                    Spacer(Modifier.height(18.dp))
                    Text("Talk to someone now", color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                    val lines = kind?.let { freedomProfile(it, faith).helplines } ?: listOf(HELP_CRISIS)
                    lines.filter { it.emergency }.forEach { HelplineRow(it, onDark = true) }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { okayNow() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("I'm okay now", color = Color.White.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.height(24.dp))
                }
                UrgePhase.SESSION -> {
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        when {
                            isThis && playback.preparing -> {
                                Text("Getting your guide ready…", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(12.dp))
                                LinearProgressIndicator(
                                    progress = { playback.prepareProgress.coerceIn(0f, 1f) },
                                    modifier = Modifier.fillMaxWidth(0.6f).height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = Color.White, trackColor = Color.White.copy(alpha = 0.2f)
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("One-time download · then it plays offline", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                            }
                            playback.breathPhase != null -> BreathPacer(playback)
                            else -> Caption(playback.caption)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 32.dp)) {
                        val frac = if (playback.totalSec > 0) playback.elapsedSec / playback.totalSec.toFloat() else 0f
                        LinearProgressIndicator(
                            progress = { frac.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = Color.White, trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { SanctuaryEngine.toggle() },
                                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White)
                            ) {
                                Icon(if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playback.playing) "Pause" else "Play",
                                    tint = Color(0xFF1F1147), modifier = Modifier.size(32.dp))
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        fs.trusted?.let { p ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                GlassButton(if (locked) "Call your person" else "Call ${p.name.ifBlank { "them" }}", Modifier.weight(1f)) { callTrusted() }
                                GlassButton("Text", Modifier.weight(1f)) { textTrusted() }
                            }
                        }
                        TextButton(onClick = { okayNow() }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                            Text("I'm okay now", color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
                UrgePhase.LOG -> Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
                    var intensity by rememberSaveable { mutableIntStateOf(0) }
                    var triggers by remember { mutableStateOf(setOf<UrgeTrigger>()) }
                    Spacer(Modifier.height(8.dp))
                    Text("You rode it out.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("A quick note helps Freedom spot your hard moments. Optional, and only on this phone.",
                        color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp, lineHeight = 20.sp)
                    Spacer(Modifier.height(18.dp))
                    Text("How strong was it?", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (1..5).forEach { n ->
                            val sel = intensity == n
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.12f))
                                    .clickable { intensity = if (sel) 0 else n }.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) { Text("$n", color = if (sel) Color(0xFF1F1147) else Color.White, fontWeight = FontWeight.Bold) }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        Text("Mild", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                        Spacer(Modifier.weight(1f))
                        Text("Very strong", color = Color.White.copy(alpha = 0.6f), fontSize = 11.sp)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("What was going on?", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UrgeTrigger.values().forEach { t ->
                            val sel = t in triggers
                            Box(
                                Modifier.clip(RoundedCornerShape(20.dp))
                                    .background(if (sel) Color.White else Color.White.copy(alpha = 0.12f))
                                    .clickable { triggers = if (sel) triggers - t else triggers + t }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) { Text(t.label, color = if (sel) Color(0xFF1F1147) else Color.White, fontSize = 13.sp) }
                        }
                    }
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = {
                            active?.let { a ->
                                val at = System.currentTimeMillis()
                                FreedomStore.update {
                                    it.withUrge(UrgeLog(at, a.id, intensity, triggers,
                                        if (reachedOut) UrgeOutcome.REACHED_OUT else UrgeOutcome.RODE_IT_OUT))
                                }
                                savedUrge = at to a.id
                            }
                            phase = UrgePhase.DONE
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1147))
                    ) { Text("Save", fontWeight = FontWeight.Bold) }
                    TextButton(onClick = { onNavigate("freedom_slip") }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        Text("I gave in", color = Color.White.copy(alpha = 0.8f))
                    }
                    Spacer(Modifier.height(24.dp))
                }
                UrgePhase.DONE -> Column(
                    Modifier.weight(1f).padding(horizontal = 24.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("🕊️", fontSize = 48.sp)
                    Spacer(Modifier.height(10.dp))
                    Text("Well done.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Each urge you ride out makes the next one easier to face.", color = Color.White.copy(alpha = 0.85f),
                        fontSize = 15.sp, textAlign = TextAlign.Center, lineHeight = 21.sp)
                    Spacer(Modifier.height(10.dp))
                    VerseBlock(
                        if (faith) FreedomVerse("God is our refuge and strength, a very present help in trouble.", "Psalm 46:1")
                        else FreedomVerse("You stayed with the urge until it passed. That is a skill, and you just used it.", ""),
                        onDark = true
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onBack, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1147))
                    ) { Text("Done", fontWeight = FontWeight.Bold) }
                    // Saved by mistake: the note comes off the log.
                    savedUrge?.let { (at, id) ->
                        TextButton(onClick = { FreedomStore.update { it.withoutUrge(at, id) }; savedUrge = null; onBack() }) {
                            Text("Undo, don't log this urge", color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassButton(label: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(Color.White.copy(alpha = 0.14f))
            .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
}

// ── After a slip ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreedomSlipScreen(viewModel: AppViewModel, onBack: () -> Unit, onOpenMusic: (() -> Unit)? = null) {
    FreedomGate(onBack = onBack) { fs ->
        val st by viewModel.state.collectAsState()
        FreedomSlipContent(fs, onAwardPoints = { viewModel.awardPoints(it) }, onBack = onBack, onOpenMusic = onOpenMusic,
            onTakeBackPoints = { viewModel.takeBackPoints(it) }, musicFull = st.user.canUse(Feature.HYMNS))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FreedomSlipContent(fs: FreedomState, onAwardPoints: (Int) -> Unit, onBack: () -> Unit, startDone: Boolean = false, onOpenMusic: (() -> Unit)? = null,
                                onTakeBackPoints: (Int) -> Unit = {}, musicFull: Boolean = false) {
    run {
        val active = fs.active
        if (active == null) {
            LaunchedEffect(Unit) { onBack() }
            return
        }
        val faith = LocalContentMode.current.isFaith
        val slipVerses = freedomSlipVerses(faith)
        val profile = remember(active.kind, faith) { freedomProfile(active.kind, faith) }
        var triggers by remember { mutableStateOf(setOf<UrgeTrigger>()) }
        var change by rememberSaveable { mutableStateOf("") }
        var done by rememberSaveable { mutableStateOf(startDone) }
        // What "Start again" changed, so it can be taken back right after: (state before, struggle, date, time, points).
        var slipUndo by remember { mutableStateOf<SlipUndo?>(null) }

        Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
            FreedomTopBar("", onBack)
            Column(Modifier.padding(horizontal = 22.dp)) {
                if (!done) {
                    Text("A slip is not the end of your story.", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("You were honest, and that matters. Let's see what happened and get you back up.",
                        color = TextSecondary, fontSize = 15.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(16.dp))
                    FCard {
                        VerseBlock(slipVerses[0])
                        Spacer(Modifier.height(12.dp))
                        VerseBlock(slipVerses[2])
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("What was going on?", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        UrgeTrigger.values().forEach { t -> ChoiceChip(t.label, t in triggers) { triggers = if (t in triggers) triggers - t else triggers + t } }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text("One change for tomorrow", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Pick one. Small and specific beats big and vague.", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    profile.tips.forEach { tip ->
                        val sel = change == tip
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (sel) PurplePrimary.copy(alpha = 0.2f) else BgSurface)
                                .border(1.dp, if (sel) PurpleLight else NeutralOverlay(0.06f), RoundedCornerShape(12.dp))
                                .clickable { change = if (sel) "" else tip }.padding(12.dp)
                        ) {
                            Text(if (sel) "●" else "○", color = if (sel) PurpleText else TextMuted, fontSize = 13.sp)
                            Spacer(Modifier.width(10.dp))
                            Text(tip, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    FCard {
                        CardTitle(if (faith) "Pray" else "Say it to yourself")
                        Text(freedomSlipPrayer(faith), color = TextSecondary, fontSize = 14.sp, lineHeight = 21.sp, fontFamily = FontFamily.Serif)
                        Spacer(Modifier.height(10.dp))
                        VerseBlock(slipVerses[1])
                    }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = {
                            val now = System.currentTimeMillis()
                            val today = todayString()
                            val before = FreedomStore.state.value
                            val first = FreedomStore.updateReturning { s ->
                                val st = s.struggles.firstOrNull { it.id == active.id } ?: return@updateReturning s to false
                                s.withStruggle(st.slipped(now).copy(focusTip = change.ifBlank { st.focusTip }))
                                    .withCheckIn(FreedomCheckIn(today, st.id, DayStatus.SLIPPED))
                                    .withUrge(UrgeLog(now, st.id, 0, triggers, UrgeOutcome.SLIPPED)) to
                                    (s.checkInFor(st.id, today) == null)
                            } == true
                            if (first) onAwardPoints(FREEDOM_CHECKIN_POINTS)
                            slipUndo = SlipUndo(before, active.id, today, now, if (first) FREEDOM_CHECKIN_POINTS else 0)
                            done = true
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                    ) { Text("Start again", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = PremiumText) }
                } else {
                    val now = System.currentTimeMillis()
                    val current = fs.active ?: active
                    Spacer(Modifier.height(12.dp))
                    Text("Back on your feet.", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                    // Tapped by mistake: puts the counter, the day's check-in and the log back as they were.
                    slipUndo?.let { u ->
                        TextButton(onClick = {
                            FreedomStore.update { it.undoSlip(u.before, u.struggleId, u.date, u.atMs) }
                            onTakeBackPoints(u.points)
                            slipUndo = null; done = false
                        }, contentPadding = PaddingValues(0.dp)) { Text("Undo, I didn't slip", color = PurpleText, fontSize = 13.sp) }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Your counter starts again, but you're not starting over. Every clean day still counts.",
                        color = TextSecondary, fontSize = 15.sp, lineHeight = 21.sp
                    )
                    onOpenMusic?.let { open ->
                        Spacer(Modifier.height(16.dp))
                        MusicForMoment(MusicPhase.AFTER_SLIP, current.kind, onDark = false, onMore = open, full = musicFull)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile("${current.totalCleanDays(now)}", "Total clean days", Modifier.weight(1f))
                        StatTile("${current.bestDays(now)}", "Best streak", Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(16.dp))
                    FCard { VerseBlock(slipVerses[3]) }
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = onBack, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                    ) { Text("Back to Freedom", fontWeight = FontWeight.Bold, color = PremiumText) }
                }
                Spacer(Modifier.height(16.dp))
                PrivacyFooter()
                Spacer(Modifier.height(28.dp))
            }
        }
    }
}

// ── Settings ─────────────────────────────────────────────────────────────────

@Composable
fun FreedomSettingsScreen(onNavigate: (String) -> Unit, onBack: () -> Unit, onErased: () -> Unit) {
    val context = LocalContext.current
    FreedomGate(onBack = onBack) { fs ->
        var editing by remember { mutableStateOf<FreedomStruggle?>(null) }
        var removing by remember { mutableStateOf<FreedomStruggle?>(null) }
        var editPerson by remember { mutableStateOf(false) }
        var confirmErase by remember { mutableStateOf(false) }
        var erasing by remember { mutableStateOf(false) }
        val now = System.currentTimeMillis()

        Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
            FreedomTopBar("Freedom settings", onBack)
            Column(Modifier.padding(horizontal = 20.dp)) {
                SaveFailedNotice()
                FCard {
                    CardTitle("What you're working on")
                    fs.struggles.forEach { s ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(s.displayName().replaceFirstChar { it.uppercase() }, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${s.currentDays(now)} days · best ${s.bestDays(now)}", color = TextMuted, fontSize = 12.sp)
                            }
                            SmallAction("Edit") { editing = s }
                            Spacer(Modifier.width(6.dp))
                            SmallAction("Remove") { removing = s }
                        }
                    }
                    if (fs.struggles.size < MAX_STRUGGLES) {
                        TextButton(onClick = { onNavigate("freedom_setup") }, contentPadding = PaddingValues(0.dp)) {
                            Text("+ Add another", color = PurpleText, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Someone you trust")
                    val p = fs.trusted
                    Text(
                        if (p == null) "Not set yet" else "${p.name.ifBlank { "No name" }} · ${p.phone}",
                        color = if (p == null) TextMuted else TextPrimary, fontSize = 14.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SmallAction(if (p == null) "Add" else "Change") { editPerson = true }
                        if (p != null) SmallAction("Remove") { FreedomStore.update { it.copy(trusted = null) } }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Privacy")
                    LockSwitch(fs)
                    HorizontalDivider(Modifier.padding(vertical = 8.dp), color = NeutralOverlay(0.08f))
                    SettingSwitch(
                        "Show my day count on Home", "Shows “Freedom · Day 12” on your Home screen. Never what it's about.", fs.showOnHome
                    ) { on -> FreedomStore.update { it.copy(showOnHome = on) } }
                }
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Evening check-in")
                    Text("A quiet reminder if you haven't checked in. It never says what it's about.", color = TextMuted, fontSize = 12.sp)
                    if (fs.reminderHour >= 0) { Spacer(Modifier.height(6.dp)); com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier, channelId = com.holysteps.app.data.ReminderChannels.FREEDOM) }
                    Spacer(Modifier.height(8.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(-1 to "Off", 19 to "7 PM", 20 to "8 PM", 21 to "9 PM", 22 to "10 PM", 23 to "11 PM").forEach { (h, label) ->
                            ChoiceChip(label, fs.reminderHour == h) { FreedomStore.update { it.copy(reminderHour = h) } }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Help in a hurry")
                    Text("Long-press the HolySteps icon and tap Need help now. It opens the guided session straight away, even when Freedom is locked.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(12.dp))
                FCard {
                    CardTitle("Your data")
                    Text(
                        "Everything in Freedom stays on this phone, encrypted with a key that never leaves it. It's left out of backups unless you include it there (then only your recovery code can open it), so otherwise it won't move to a new phone.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFEF4444).copy(alpha = 0.14f))
                            .clickable { confirmErase = true }.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) { Text("Erase Freedom data", color = Color(0xFFF87171).readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
                Spacer(Modifier.height(32.dp))
            }
        }

        editing?.let { s ->
            var nick by remember(s.id) { mutableStateOf(s.nickname) }
            var why by remember(s.id) { mutableStateOf(s.why) }
            AlertDialog(
                onDismissRequest = { editing = null },
                confirmButton = {
                    TextButton(onClick = {
                        FreedomStore.update { st -> st.withStruggle(s.copy(nickname = nick.trim().take(40), why = why.trim().take(200))) }
                        editing = null
                    }) { Text("Save", color = PurpleText, fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel", color = TextMuted) } },
                title = { Text(s.kind.label, color = TextPrimary) },
                text = {
                    Column {
                        FreedomField(nick, { nick = it.take(40) }, "Private name (optional)", "e.g. Goliath")
                        Spacer(Modifier.height(10.dp))
                        WhyField(why) { why = it }
                    }
                },
                containerColor = SolidSurface
            )
        }

        removing?.let { s ->
            AlertDialog(
                onDismissRequest = { removing = null },
                confirmButton = {
                    TextButton(onClick = {
                        FreedomStore.update { st ->
                            st.copy(
                                struggles = st.struggles.filterNot { it.id == s.id },
                                checkIns = st.checkIns.filterNot { it.struggleId == s.id },
                                urges = st.urges.filterNot { it.struggleId == s.id },
                                activeId = if (st.activeId == s.id) "" else st.activeId
                            )
                        }
                        removing = null
                        if (fs.struggles.size <= 1) onErased()
                    }) { Text("Remove", color = Color(0xFFF87171).readable(), fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { removing = null }) { Text("Keep", color = TextMuted) } },
                title = { Text("Remove ${s.displayName()}?", color = TextPrimary) },
                text = { Text("Its counter, check-ins and urge log are deleted from this phone. This can't be undone.", color = TextSecondary) },
                containerColor = SolidSurface
            )
        }

        if (editPerson) {
            var name by remember { mutableStateOf(fs.trusted?.name ?: "") }
            var phone by remember { mutableStateOf(fs.trusted?.phone ?: "") }
            val pick = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
                val uri = r.data?.data ?: return@rememberLauncherForActivityResult
                readPickedContact(context, uri)?.let { (n, p) -> name = n; phone = p }
            }
            val valid = phone.count(Char::isDigit) >= 7
            AlertDialog(
                onDismissRequest = { editPerson = false },
                confirmButton = {
                    TextButton(enabled = valid, onClick = {
                        FreedomStore.update { it.copy(trusted = TrustedPerson(name.trim().take(60), phone.trim().take(30))) }
                        editPerson = false
                    }) { Text("Save", color = if (valid) PurpleText else TextMuted, fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { editPerson = false }) { Text("Cancel", color = TextMuted) } },
                title = { Text("Someone you trust", color = TextPrimary) },
                text = {
                    Column {
                        OutlinedButton(
                            onClick = { runCatching { pick.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) } },
                            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)
                        ) { Text("Choose from contacts", color = TextPrimary) }
                        Spacer(Modifier.height(10.dp))
                        FreedomField(name, { name = it.take(60) }, "Name", "")
                        Spacer(Modifier.height(8.dp))
                        FreedomField(phone, { phone = it.take(30) }, "Phone number", "", KeyboardType.Phone)
                    }
                },
                containerColor = SolidSurface
            )
        }

        if (erasing) {
            AlertDialog(
                onDismissRequest = { }, confirmButton = { },
                title = { Text("Erasing…", color = TextPrimary) },
                text = { Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(color = PurpleText, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Removing everything from this phone.", color = TextSecondary)
                } },
                containerColor = SolidSurface
            )
        }
        if (confirmErase) {
            AlertDialog(
                onDismissRequest = { confirmErase = false },
                confirmButton = {
                    TextButton(onClick = {
                        confirmErase = false
                        // Ends any accountability partnership first, so nothing shared stays on the server.
                        erasing = true
                        PartnerSync.endAndErase { erasing = false; onErased() }
                    }) { Text("Erase everything", color = Color(0xFFF87171).readable(), fontWeight = FontWeight.Bold) }
                },
                dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Cancel", color = TextMuted) } },
                title = { Text("Erase Freedom data?", color = TextPrimary) },
                text = { Text("Every counter, check-in, urge log and setting in Freedom is deleted from this phone, along with its encryption key. This can't be undone.", color = TextSecondary) },
                containerColor = SolidSurface
            )
        }
    }
}

// ── Outside Freedom: Home card and the onboarding invitation ─────────────────

/** Optional Home card. Shows only the day count, never what it's about. */
@Composable
fun FreedomHomeCard(onOpen: () -> Unit) {
    val fs by FreedomStore.state.collectAsState()
    val active = fs.active
    if (!fs.showOnHome || active == null) return
    val now = rememberNow()
    val (num, unit) = freedomCounterLabel(active.cleanMs(now))
    val next = nextMilestone(active.currentDays(now))
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, FreeGreen.copy(alpha = 0.25f), RoundedCornerShape(16.dp)).clickable(onClick = onOpen).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🕊️", fontSize = 26.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Freedom", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("$num $unit${next?.let { " · next: ${milestoneLabel(it)}" } ?: ""}", color = TextMuted, fontSize = 12.sp)
        }
        Text("›", color = TextMuted, fontSize = 22.sp)
    }
    Spacer(Modifier.height(16.dp))
}

/** Shown once on Home for people who chose "Break free from a habit" during onboarding. */
@Composable
fun FreedomInviteCard(state: AppState, onStart: () -> Unit) {
    val fs by FreedomStore.state.collectAsState()
    val ready by FreedomStore.ready.collectAsState()
    if (!ready || fs.isSetUp || fs.inviteDismissed || FREEDOM_GOAL !in state.user.goals) return
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(cardBrush(Brush.linearGradient(listOf(Color(0xFF2D1B69), Color(0xFF134E4A))))).padding(16.dp)
    ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
        Text("🕊️ Ready to break free?", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("Freedom is private help for hard habits. It stays on this phone, encrypted.", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White).clickable(onClick = onStart).padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Start", color = Color(0xFF1F1147), fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
            Box(Modifier.clip(RoundedCornerShape(10.dp)).clickable { FreedomStore.update { it.copy(inviteDismissed = true) } }.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text("Not now", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
            }
        }
    }}
    Spacer(Modifier.height(16.dp))
}

// ── 30-Day Plan Screen ────────────────────────────────────────────────────────

@Composable
fun FreedomPlanScreen(viewModel: AppViewModel, onBack: () -> Unit) {
    val faith = LocalContentMode.current.isFaith
    FreedomGate(onBack = onBack) { fs ->
        val active = fs.active
        if (active == null) {
            LaunchedEffect(Unit) { onBack() }
            return@FreedomGate
        }
        val plan = freedomPlansFor(if (faith) ContentMode.FAITH else ContentMode.WELLNESS)[planIdFor(active.kind)]
        if (plan == null) {
            LaunchedEffect(Unit) { onBack() }
            return@FreedomGate
        }

        val today = todayString()
        val planDay = active.planDay          // 0 = not started
        val alreadyReadToday = active.planLastRead == today
        // The day index to show: if not started → day 1 (index 0), else current day index (clamped to 29)
        val showIndex = (if (planDay == 0) 0 else planDay - 1).coerceIn(0, 29)
        val entry = plan.days[showIndex]

        val scrollState = rememberScrollState()

        Scaffold(
            containerColor = SolidSurface,
            topBar = {
                FreedomTopBar("${plan.title} · Day ${showIndex + 1}", onBack)
            }
        ) { pv ->
            Column(
                Modifier.fillMaxSize().padding(pv).verticalScroll(scrollState).padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Plan title + subtitle
                FCard {
                    Text(entry.title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, lineHeight = 24.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Day ${showIndex + 1} of 30 · ${plan.subtitle}", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (showIndex + 1) / 30f },
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = FreeGreen, trackColor = NeutralOverlay(0.1f)
                    )
                }

                // Scripture (Faith) / the day's thought (Wellness)
                FCard {
                    CardTitle(if (faith) "📖 ${entry.reference}" else "💭 Today's thought")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        entry.verse,
                        color = TextPrimary, fontSize = 15.sp, lineHeight = 23.sp,
                        fontFamily = FontFamily.Serif
                    )
                }

                // Reflection
                FCard {
                    CardTitle("Reflection")
                    Text(entry.reflection, color = TextSecondary, fontSize = 14.sp, lineHeight = 22.sp)
                }

                // Prayer
                FCard {
                    CardTitle(if (faith) "🙏 Prayer" else "💬 Say it to yourself")
                    Text(entry.prayer, color = TextSecondary, fontSize = 14.sp, lineHeight = 22.sp, fontFamily = FontFamily.Serif)
                }

                // Step
                FCard {
                    CardTitle("Today's step")
                    Text(entry.step, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                }

                // Mark read button
                Spacer(Modifier.height(4.dp))
                if (alreadyReadToday) {
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(FreeGreen.copy(alpha = 0.12f))
                            .border(1.dp, FreeGreen.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                            .padding(vertical = 16.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("✓ Done for today · +$FREEDOM_PLAN_POINTS pts earned", color = FreeGreen.readable(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    val nextDay = if (planDay == 0) 1 else (planDay + 1).coerceAtMost(30)
                    Button(
                        onClick = {
                            // One read per day, decided on the saved state, so a double-tap can't earn twice.
                            val earned = FreedomStore.updateReturning { s ->
                                val cur = s.struggles.firstOrNull { it.id == active.id } ?: return@updateReturning s to false
                                if (cur.planLastRead == today) s to false
                                else s.withStruggle(
                                    cur.copy(planDay = (if (cur.planDay == 0) 1 else cur.planDay + 1).coerceAtMost(30), planLastRead = today)
                                ) to true
                            } == true
                            if (earned) viewModel.awardPoints(FREEDOM_PLAN_POINTS)
                        },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(27.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = FreeGreen, contentColor = Color.White)
                    ) {
                        Text(
                            if (planDay == 0) "Start the plan · Mark day 1 ${if (faith) "read" else "done"} (+$FREEDOM_PLAN_POINTS pts)"
                            else "Mark day ${showIndex + 1} ${if (faith) "read" else "done"} (+$FREEDOM_PLAN_POINTS pts)",
                            fontWeight = FontWeight.Bold, fontSize = 15.sp
                        )
                    }
                }

                // Plan complete message
                if (planDay >= 30) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(cardBrush(Brush.linearGradient(listOf(Color(0xFF2D1B69), Color(0xFF134E4A)))))
                            .padding(20.dp)
                    ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("🎉 Plan complete!", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("You've walked all 30 days. Keep going — the streak matters more than the plan.", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp, textAlign = TextAlign.Center)
                        }
                    }}
                }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** What a slip's "Start again" changed, kept on screen so it can be taken back right after. */
private data class SlipUndo(val before: FreedomState, val struggleId: String, val date: String, val atMs: Long, val points: Int)
