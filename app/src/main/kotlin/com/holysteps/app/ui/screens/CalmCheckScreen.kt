package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.holysteps.app.data.*
import androidx.compose.foundation.border
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import com.holysteps.app.vision.PulseAnalyzer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CalmTeal = Color(0xFFE2BE76)   // one accent: gold (was teal)
private val CalmDeep = Color(0xFF0B2A2E)

private sealed class CalmPhase {
    object Ready : CalmPhase()
    object Measuring : CalmPhase()
    data class Done(val reading: CalmReading) : CalmPhase()
    data class Failed(val reason: String) : CalmPhase()
}

/**
 * Calm check: a fingertip over the back camera and flash for 30 seconds gives heart rate and heart rate
 * variability (RMSSD). Taken before and after a prayer or session, it shows what calms this person most.
 * Measuring is free; the history and the "what calms you most" insight are part of the plans with sleep and heart
 * insights. Readings stay on the phone. Not a medical device.
 */
@Composable
fun CalmCheckScreen(viewModel: AppViewModel, state: AppState, tag: String, sessionId: String, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val insights = state.user.canUse(Feature.WEARABLE_INSIGHTS)
    val cleanTag = tag.takeIf { it == CalmReading.TAG_BEFORE || it == CalmReading.TAG_AFTER } ?: CalmReading.TAG_CHECK
    val cleanSession = sessionId.take(80).takeIf { cleanTag != CalmReading.TAG_CHECK } ?: ""
    val session = remember(cleanSession) { sanctuaryJourneyById(cleanSession) }

    var granted by remember { mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var phase by remember { mutableStateOf<CalmPhase>(CalmPhase.Ready) }

    Column(
        Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)
    ) {
        com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_calm)
        Column(
            Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
        ) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(10.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyRingMind,
                warm = true
            ) {
                Text("💓 CALM CHECK", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    when (cleanTag) {
                        CalmReading.TAG_BEFORE -> "Check your calm first"
                        CalmReading.TAG_AFTER -> "How calm are you now?"
                        else -> "How calm are you?"
                    },
                    color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() }
                )
                HarmonyItalicAccent(
                    text = "quiet breath, steady heart",
                    fontSize = 18,
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "Rest your fingertip gently over the back camera and the flash, and keep still for 30 seconds. " +
                        "Your phone reads your heart rate and how much it varies from beat to beat, a sign of how settled your body is." +
                        (session?.let { "\n\nFor: ${it.title}" } ?: ""),
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                )
            }
        }

        when (val p = phase) {
            CalmPhase.Ready -> ReadyCard(granted = granted, onStart = {
                if (granted) phase = CalmPhase.Measuring else launcher.launch(Manifest.permission.CAMERA)
            })
            CalmPhase.Measuring -> if (granted) MeasureCard(
                tag = cleanTag, sessionId = cleanSession,
                onResult = { r ->
                    when (r) {
                        is CalmPhase.Done -> { viewModel.addCalmReading(r.reading); phase = r }
                        else -> phase = r
                    }
                },
                onCancel = { phase = CalmPhase.Ready }
            ) else LaunchedEffect(Unit) { phase = CalmPhase.Ready }
            is CalmPhase.Done -> ResultCard(
                reading = p.reading, history = state.calmChecks, faith = faith, session = session,
                onAgain = { phase = CalmPhase.Ready },
                onStartSession = session?.takeIf { cleanTag == CalmReading.TAG_BEFORE }?.let { onBack },
                onDone = onBack
            )
            is CalmPhase.Failed -> GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Color(0xFFF59E0B).copy(alpha = 0.10f)) {
                Text("We couldn't get a clear reading", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text(p.reason, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                PillButton("Try again", CalmTeal) { phase = CalmPhase.Ready }
            }
        }

        HistoryAndInsight(state = state, unlocked = insights, faith = faith, onUnlock = { viewModel.showPaywall(PaywallReason.WEARABLE_INSIGHTS) },
            onClear = { viewModel.clearCalmReadings() })

        Text(com.holysteps.app.data.CalmSignal.ACCURACY_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 24.dp).padding(top = 12.dp))
        Text(
            "It doesn't diagnose or monitor any condition. Readings stay on this phone. If you feel unwell, chest pain or a racing heart that won't settle, contact a doctor or emergency services.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 12.dp)
        )
    }
}

@Composable
private fun PillButton(label: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(24.dp)).background(HarmonyGoldButton).clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 12.dp)
    ) { Text(label, color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
private fun ReadyCard(granted: Boolean, onStart: () -> Unit) {
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = CalmTeal.copy(alpha = 0.08f)) {
        Text("Before you start", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        listOf(
            "Sit down and rest your hand on a table or your knee.",
            "Cover the camera and the flash with the pad of one finger. Press lightly; pressing hard stops the blood flow.",
            "Breathe normally and stay still until the circle fills."
        ).forEach { Text("• $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        Spacer(Modifier.height(12.dp))
        Text(com.holysteps.app.data.CalmSignal.ACCURACY_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(10.dp))
        PillButton(if (granted) "Start the calm check" else "Allow the camera and start", CalmTeal, onStart)
        if (!granted) {
            Spacer(Modifier.height(6.dp))
            Text("The camera is used only to see your fingertip's color. No pictures are taken or saved.", color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun MeasureCard(tag: String, sessionId: String, onResult: (CalmPhase) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val samples = remember { ArrayList<CalmSignal.Sample>() }
    var fingerOn by remember { mutableStateOf(false) }
    var startMs by remember { mutableLongStateOf(0L) }
    var lastMs by remember { mutableLongStateOf(0L) }
    var offSinceMs by remember { mutableLongStateOf(0L) }
    var error by remember { mutableStateOf<String?>(null) }
    var done by remember { mutableStateOf(false) }

    val analyzer = remember {
        PulseAnalyzer { t, luma, red ->
            if (done) return@PulseAnalyzer
            lastMs = t
            if (PulseAnalyzer.fingerOn(luma, red)) {
                if (!fingerOn) { samples.clear(); startMs = t }
                fingerOn = true; offSinceMs = 0L
                samples += CalmSignal.Sample(t, red)
                if (t - startMs >= CalmSignal.SECONDS * 1000L) {
                    done = true
                    when (val r = CalmSignal.analyze(samples.toList())) {
                        is CalmSignal.Result.Reading -> onResult(CalmPhase.Done(CalmReading(System.currentTimeMillis(), r.bpm, r.rmssdMs, tag, sessionId)))
                        is CalmSignal.Result.Failed -> onResult(CalmPhase.Failed(r.reason))
                    }
                }
            } else {
                if (offSinceMs == 0L) offSinceMs = t
                // A brief slip is forgiven; a finger off for more than a second starts again.
                if (t - offSinceMs > 1000L) { fingerOn = false; samples.clear() }
            }
        }
    }

    DisposableEffect(Unit) {
        var provider: ProcessCameraProvider? = null
        var camera: Camera? = null
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val p = future.get(); provider = p
                if (!p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) { error = "This phone has no back camera to read your pulse."; return@addListener }
                val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
                    .also { it.setAnalyzer(ContextCompat.getMainExecutor(context), analyzer) }
                p.unbindAll()
                camera = p.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, analysis)
                if (camera?.cameraInfo?.hasFlashUnit() == true) camera?.cameraControl?.enableTorch(true)
                else error = "This phone has no flash. Try in bright light with your finger over the camera."
            } catch (_: Exception) {
                error = "The camera is busy or unavailable. Close other camera apps and try again."
            }
        }, ContextCompat.getMainExecutor(context))
        onDispose {
            done = true
            runCatching { camera?.cameraControl?.enableTorch(false) }
            runCatching { provider?.unbindAll() }
        }
    }

    // No frames at all for a while: the camera never started.
    LaunchedEffect(Unit) {
        delay(6000)
        if (lastMs == 0L && error == null) error = "The camera didn't start. Close other camera apps and try again."
    }

    val progress = if (fingerOn && startMs > 0) ((lastMs - startMs) / (CalmSignal.SECONDS * 1000f)).coerceIn(0f, 1f) else 0f
    val secondsLeft = (CalmSignal.SECONDS - (progress * CalmSignal.SECONDS).toInt()).coerceAtLeast(0)

    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = CalmTeal.copy(alpha = 0.08f)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(150.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxSize(), color = CalmTeal,
                    trackColor = CalmTeal.copy(alpha = 0.15f), strokeWidth = 8.dp)
                Text(
                    if (fingerOn) "$secondsLeft" else "☝️", color = TextPrimary, fontSize = if (fingerOn) 40.sp else 44.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                error ?: if (fingerOn) "Reading your pulse… stay still and breathe normally." else "Cover the camera and flash with your fingertip.",
                color = if (error != null) Color(0xFFFBBF24) else TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
            Spacer(Modifier.height(12.dp))
            Text("Cancel", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onCancel).padding(8.dp))
        }
    }
}

/** A plain reading of where the number sits, without judging it medically. */
internal fun calmWords(r: CalmReading): String = when {
    r.rmssdMs >= 50 -> "Your body looks settled and rested."
    r.rmssdMs >= 25 -> "Your body looks fairly calm."
    r.rmssdMs > 0 -> "Your body looks a little stirred up. A few slow breaths can help."
    else -> "Your heart rate came through clearly."
}

@Composable
private fun ResultCard(
    reading: CalmReading, history: List<CalmReading>, faith: Boolean, session: SanctuaryJourney?,
    onAgain: () -> Unit, onStartSession: (() -> Unit)?, onDone: () -> Unit
) {
    // The "before" this "after" pairs with (history may not hold the new reading yet).
    val change = remember(reading, history) {
        if (reading.tag != CalmReading.TAG_AFTER) null
        else CalmLog.changes((history.filter { it.atMs != reading.atMs }) + reading).lastOrNull { it.atMs == reading.atMs }
    }
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = CalmTeal.copy(alpha = 0.10f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(CalmTeal.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Text("💓", fontSize = 28.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.semantics(mergeDescendants = true) {
                contentDescription = com.holysteps.app.i18n.tr("Heart rate ${reading.bpm} beats a minute") + if (reading.rmssdMs > 0) ", variability ${reading.rmssdMs} milliseconds" else ""
            }) {
                Text("${reading.bpm} bpm", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                if (reading.rmssdMs > 0) Text("Variability ${reading.rmssdMs} ms", color = CalmTeal, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(calmWords(reading), color = TextPrimary, fontSize = 14.sp)
        if (change != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                when {
                    change.calmer -> "Calmer than before" + (session?.let { " ${it.title}" } ?: "") + ": your heart slowed by ${change.bpmDrop.coerceAtLeast(0)} bpm" +
                        (if (change.rmssdRise > 0) " and its variability rose by ${change.rmssdRise} ms." else ".") +
                        (if (faith) " Peace you can measure." else "")
                    else -> "About the same as before (${change.beforeBpm} → ${change.afterBpm} bpm). Some days the calm comes later; that's okay."
                },
                color = if (PremiumDark) TextSecondary else Color(0xFF99F6E4), fontSize = 13.sp, lineHeight = 19.sp
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            if (onStartSession != null) PillButton("Begin the session", CalmTeal, onStartSession)
            else PillButton("Done", CalmTeal, onDone)
            Text("Check again", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onAgain).padding(8.dp))
        }
    }
}

@Composable
private fun HistoryAndInsight(state: AppState, unlocked: Boolean, faith: Boolean, onUnlock: () -> Unit, onClear: () -> Unit) {
    val list = state.calmChecks
    if (list.isEmpty()) return
    val now = System.currentTimeMillis()
    val best = remember(list) { CalmLog.whatCalmsMost(CalmLog.changes(list)) }
    val resting = remember(list) { CalmLog.restingAverage(list, now) }
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Color(0xFF6366F1).copy(alpha = 0.08f)) {
        Text(if (faith) "✨ What brings you peace most" else "✨ What calms you most", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        if (!unlocked) {
            Text(
                "Take a calm check before and after your sessions, and we'll show which prayers and sessions slow your heart the most, and how your calm changes week to week.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            )
            Spacer(Modifier.height(10.dp))
            PillButton("👑 Unlock calm insights", Color(0xFFFBBF24), onUnlock)
        } else {
            if (best.isEmpty()) Text(
                "Do a check before and after the same session at least twice, and the ones that calm you most will show up here.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            ) else best.take(3).forEachIndexed { i, w ->
                val title = sanctuaryJourneyById(w.sessionId)?.title ?: "A session"
                Text(
                    "${i + 1}. $title: heart slows ${"%.0f".format(Locale.US, w.avgBpmDrop.coerceAtLeast(0.0))} bpm on average (${w.times} times)",
                    color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)
                )
            }
            resting?.let {
                Spacer(Modifier.height(8.dp))
                Text("Your resting average this week: $it bpm.", color = TextSecondary, fontSize = 13.sp)
            }
            Spacer(Modifier.height(10.dp))
            Text("Recent checks", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            val fmt = remember { SimpleDateFormat("EEE MMM d, h:mm a", Locale.US) }
            list.takeLast(6).reversed().forEach { r ->
                Text(
                    "${fmt.format(Date(r.atMs))} · ${r.bpm} bpm" + (if (r.rmssdMs > 0) " · ${r.rmssdMs} ms" else "") +
                        when (r.tag) { CalmReading.TAG_BEFORE -> " · before"; CalmReading.TAG_AFTER -> " · after"; else -> "" },
                    color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(vertical = 1.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            var confirm by remember { mutableStateOf(false) }
            Text(
                if (confirm) "Tap again to delete all calm checks (this can't be undone)" else "Clear my calm checks",
                color = if (confirm) Color(0xFFFCA5A5) else TextMuted, fontSize = 12.sp,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { if (confirm) { onClear(); confirm = false } else confirm = true }.padding(6.dp)
            )
        }
    }
}
