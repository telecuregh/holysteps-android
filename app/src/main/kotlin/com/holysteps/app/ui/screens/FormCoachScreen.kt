package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.holysteps.app.audio.TrainingVoice
import com.holysteps.app.data.AppState
import com.holysteps.app.data.Feature
import com.holysteps.app.data.canUse
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FormExercise
import com.holysteps.app.data.FormCoachSet
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.TrainingCues
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import com.holysteps.app.vision.FormCoachAnalyzer
import kotlinx.coroutines.delay

/**
 * Camera-based form coach. Everything is analyzed on-device — the camera
 * frames never leave the phone, are never recorded, and are never uploaded.
 * Premium-gated per the roadmap's monetization table.
 */
@Composable
fun FormCoachScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    // The pages around the camera sit on the night sky like the rest of the app; the live camera itself does not (see
    // FormCoachSessionView), because the sky's colour filter and opaque backdrop would hide or tint the picture.
    if (!state.user.canUse(Feature.FORM_COACH)) {
        SkyGlass {
            FormCoachLockedView(
                onBack = onBack,
                onUnlock = { viewModel.showPaywall(PaywallReason.CAMERA_FORM_COACH) }
            )
        }
        return
    }

    var selectedExercise by remember { mutableStateOf<FormExercise?>(null) }
    val exercise = selectedExercise

    if (exercise == null) {
        SkyGlass {
            FormCoachExercisePicker(
                totalSets = state.formCoachSets,
                totalReps = state.formCoachReps,
                lastSet = state.formCoachLog.lastOrNull()?.takeIf {
                    java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it.loggedMs)) == com.holysteps.app.data.todayString()
                },
                onUndoLast = { viewModel.undoLastFormCoachSet() },
                onBack = onBack,
                onPick = { selectedExercise = it }
            )
        }
    } else {
        FormCoachSessionView(
            exercise = exercise,
            onFinish = { reps, goodReps ->
                viewModel.completeFormCoachSet(exercise, reps, goodReps)
                selectedExercise = null
            },
            onExit = { selectedExercise = null }
        )
    }
}

// ─────────────────────────────────────────────
// Locked (free-tier) view
// ─────────────────────────────────────────────

@Composable
private fun FormCoachLockedView(onBack: () -> Unit, onUnlock: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
            Text("Camera Form Coach", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("📷", fontSize = 56.sp)
            Spacer(Modifier.height(16.dp))
            Text("See your form in real time", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                "Your phone's camera counts reps and checks your depth on squats and push-ups — entirely on your device.",
                color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(
                onClick = onUnlock,
                colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Get the Fitness plan", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ─────────────────────────────────────────────
// Exercise picker
// ─────────────────────────────────────────────

@Composable
private fun FormCoachExercisePicker(
    totalSets: Int,
    totalReps: Int,
    lastSet: FormCoachSet?,
    onUndoLast: () -> Unit,
    onBack: () -> Unit,
    onPick: (FormExercise) -> Unit
) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(top = 48.dp, start = 8.dp, end = 20.dp, bottom = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
                Column {
                    Text("📷 CAMERA FORM COACH", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Pick an exercise", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    HarmonyItalicAccent(
                        text = "move with mindful form",
                        fontSize = 18,
                        textAlign = TextAlign.Start
                    )
                    if (totalSets > 0) {
                        Text("$totalSets ${if (totalSets == 1) "set" else "sets"} · $totalReps ${if (totalReps == 1) "rep" else "reps"} all-time", color = TextMuted, fontSize = 12.sp)
                    }
                    // A set ended by mistake today can be taken back.
                    lastSet?.let { l ->
                        val label = FormExercise.entries.firstOrNull { it.name == l.exercise }?.label ?: l.exercise
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Last set: $label · ${l.reps} reps", color = TextMuted, fontSize = 12.sp)
                            TextButton(onClick = onUndoLast) { Text("Undo", color = HarmonyAccent, fontSize = 12.sp) }
                        }
                    }
                }
            }
        }

        Column(Modifier.padding(20.dp).fillMaxWidth()) {
            FormExercise.entries.forEach { ex ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(BgSurface)
                        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
                        .clickable { onPick(ex) }
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(ex.emoji, fontSize = 32.sp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(ex.label, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(ex.instructions, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.Top
            ) {
                Text("🔒", fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
                Text(
                    "On-device only — every frame is analyzed on your phone and discarded immediately. Nothing is recorded, saved, or uploaded.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp
                )
            }
        }
    }
}

// ─────────────────────────────────────────────
// Live session (permission + camera)
// ─────────────────────────────────────────────

@Composable
private fun FormCoachSessionView(
    exercise: FormExercise,
    onFinish: (reps: Int, goodFormReps: Int) -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    // After a "no", Android may refuse to ask again; then the only way is the app's settings page.
    var askedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPermission = granted
        askedOnce = true
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }
    // Coming back from settings with access turned on.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycle.addObserver(obs)
        onDispose { lifecycle.removeObserver(obs) }
    }
    val activity = context as? android.app.Activity
    val blocked = askedOnce && !hasCameraPermission &&
        activity != null && !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)

    if (hasCameraPermission) {
        // The live camera keeps its own opaque backdrop (above the tab bar), with the glass controls drawn over it.
        BarSafe { FormCoachCameraView(exercise = exercise, onFinish = onFinish, onExit = onExit) }
    } else {
        SkyGlass {
            FormCoachPermissionNeeded(
                blocked = blocked,
                onRetry = {
                    if (blocked) runCatching {
                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.parse("package:${context.packageName}")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    } else permissionLauncher.launch(Manifest.permission.CAMERA)
                },
                onExit = onExit
            )
        }
    }
}

@Composable
private fun FormCoachPermissionNeeded(blocked: Boolean, onRetry: () -> Unit, onExit: () -> Unit) {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text("📷", fontSize = 48.sp)
        Spacer(Modifier.height(16.dp))
        Text("Camera access needed", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(
            "The form coach needs your camera to count reps. Nothing is recorded or leaves your phone.",
            color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 36.dp)
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = onRetry, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), shape = RoundedCornerShape(14.dp)) {
            Text(if (blocked) "Open settings to allow the camera" else "Allow Camera Access", color = onAccent(PurplePrimary), fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        TextButton(onClick = onExit) { Text("Not now", color = TextMuted) }
    }
}

@Composable
private fun FormCoachCameraView(
    exercise: FormExercise,
    onFinish: (reps: Int, goodFormReps: Int) -> Unit,
    onExit: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var reps by remember(exercise) { mutableStateOf(0) }
    var goodFormReps by remember(exercise) { mutableStateOf(0) }
    var formNote by remember(exercise) { mutableStateOf("Step back so your full body is in frame") }
    var personDetected by remember(exercise) { mutableStateOf(false) }

    // The coach counts reps out loud, so nobody has to look at the phone mid-set. One switch for every workout screen.
    var voiceOn by remember { mutableStateOf(TrainingVoice.savedOn(context)) }
    val voice = rememberTrainingVoice()
    SideEffect { voice.muted = !voiceOn }
    val spoken = remember(exercise) { TrainingCues.FormVoice(exercise) }
    LaunchedEffect(exercise) {
        delay(600)
        voice.say(TrainingCues.FORM_INTRO)
    }

    // Frames are analyzed on a background thread; what they find is shown and spoken on the main one.
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val analyzer = remember(exercise) {
        FormCoachAnalyzer(
            exercise = exercise,
            onFrame = { frame -> mainHandler.post {
                reps = frame.reps
                goodFormReps = frame.goodFormReps
                formNote = frame.formNote
                personDetected = frame.personDetected
                spoken.onFrame(frame.reps, frame.goodFormReps, frame.personDetected, SystemClock.elapsedRealtime())
                    ?.let { voice.say(it.text, flush = it.interrupt) }
            } }
        )
    }
    DisposableEffect(analyzer) {
        onDispose { analyzer.close() }
    }

    Box(Modifier.fillMaxSize()) {
        // Which camera: the front one by default, so you can see yourself while you move; the switch in the top bar
        // turns to the back one (better when someone else holds the phone). The choice is remembered.
        val camPrefs = remember { context.getSharedPreferences("form_coach", android.content.Context.MODE_PRIVATE) }
        var useFront by remember { mutableStateOf(camPrefs.getBoolean("front", true)) }
        val analysisExecutor = remember { java.util.concurrent.Executors.newSingleThreadExecutor() }
        DisposableEffect(Unit) { onDispose { analysisExecutor.shutdown() } }
        val previewView = remember {
            PreviewView(context).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            }
        }
        AndroidView(modifier = Modifier.fillMaxSize(), factory = { previewView })
        DisposableEffect(useFront) {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            cameraProviderFuture.addListener({
                val cameraProvider = cameraProviderFuture.get()
                val preview = Preview.Builder().build().also { it.setSurfaceProvider(previewView.surfaceProvider) }
                val imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(analysisExecutor, analyzer) }
                val wanted = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                val other = if (useFront) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                val selector = listOf(wanted, other)
                    .firstOrNull { runCatching { cameraProvider.hasCamera(it) }.getOrDefault(false) }
                if (selector == null) {
                    formNote = "This device has no camera the coach can use."
                } else try {
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(lifecycleOwner, selector, preview, imageAnalysis)
                } catch (_: Exception) {
                    formNote = "The camera is busy or unavailable. Close other camera apps and try again."
                }
            }, ContextCompat.getMainExecutor(context))
            onDispose { runCatching { cameraProviderFuture.get().unbindAll() } }
        }

        // ── Top bar over the preview: a soft dark fade, the exercise, a note that nothing leaves the phone ──
        Row(
            modifier = Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(CamInk.scrim, Color.Transparent)))
                .padding(top = 44.dp, start = 4.dp, end = 16.dp, bottom = 22.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onExit) { Icon(Icons.Default.ArrowBack, "Back", tint = CamInk.text) }
            Text(
                exercise.label, color = CamInk.text, fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)
            )
            VoiceToggle(voiceOn, {
                voiceOn = !voiceOn
                TrainingVoice.saveOn(context, voiceOn)
                if (!voiceOn) voice.stop()
            }, tint = CamInk.text)
            IconButton(onClick = {
                useFront = !useFront
                camPrefs.edit().putBoolean("front", useFront).apply()
            }) {
                Icon(androidx.compose.material.icons.Icons.Outlined.Cameraswitch,
                    if (useFront) com.holysteps.app.i18n.tr("Use the back camera") else com.holysteps.app.i18n.tr("Use the front camera"),
                    tint = CamInk.text)
            }
            CamPill("On-device")
        }
        TrainingVoiceHint(
            voice, voiceOn,
            Modifier.align(Alignment.TopCenter).padding(top = 104.dp, start = 16.dp, end = 16.dp),
            backdrop = CamInk.glass, tint = CamInk.text
        )

        // ── Bottom panel: rep counter, good-form count, what to fix, end the set. Smoky glass over the picture. ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CamInk.glass)
                .border(0.5.dp, CamInk.edge, RoundedCornerShape(22.dp))
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("$reps", color = CamInk.text, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
                    Text("reps", color = CamInk.muted, fontSize = 12.sp)
                }
                Spacer(Modifier.width(24.dp))
                Column {
                    Text("$goodFormReps", color = CamInk.sage, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text("good form", color = CamInk.muted, fontSize = 12.sp)
                }
                Spacer(Modifier.weight(1f))
                if (!personDetected) CamPill("Finding you…")
            }
            Spacer(Modifier.height(10.dp))
            Text(
                formNote, color = CamInk.text, fontSize = 14.sp, fontWeight = FontWeight.Medium,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { onFinish(reps, goodFormReps) },
                enabled = reps > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CamInk.sage, contentColor = CamInk.onSage,
                    disabledContainerColor = Color(0x26F3EEE8), disabledContentColor = CamInk.muted
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text(if (reps > 0) "End set · $reps reps" else "Do a rep to begin", fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** The look of the controls over the live camera: the same smoky glass, warm white and sage as the rest of the app, always dark. */
private object CamInk {
    val scrim = Color(0xB3000000)
    val glass = Color(0xE61D1E24)
    val edge = Color(0x33F3EEE8)
    val text = Color(0xFFF3EEE8)
    val muted = Color(0xFFB9B2AA)
    val sage = Color(0xFF8CB8AE)
    val onSage = Color(0xFF14141A)
}

/** A small dark-glass label over the camera. */
@Composable
private fun CamPill(text: String) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Color(0x99121318))
            .border(0.5.dp, CamInk.edge, RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(text, color = CamInk.text, fontSize = 11.sp)
    }
}
