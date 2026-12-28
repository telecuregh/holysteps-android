package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

// ═════════════════════════════════════════════════════════════════════════════
// Starting, recording and finishing a walk. The recording itself runs in WalkForegroundService (so it continues with the
// screen off); these screens only show what it reports through WalkLive and send it commands.
// ═════════════════════════════════════════════════════════════════════════════

@Composable
internal fun WalkTile(label: String, value: String, unit: String = "", modifier: Modifier = Modifier, big: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(BgSurface).border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp)).padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = TextPrimary, fontSize = if (big) 26.sp else 20.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        if (unit.isNotBlank()) Text(unit, color = TextMuted, fontSize = 11.sp, maxLines = 1)
        Text(label, color = TextSubtle, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
internal fun Chip(text: String, color: Color, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Text(
        text, color = color.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = modifier.clip(RoundedCornerShape(20.dp)).background(color.copy(alpha = 0.14f))
            .border(1.dp, color.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    )
}

/** The highlight on a chosen option: a quiet sage glow on the night sky, the option's own colour by day. */
@Composable
private fun pickFill(c: Color): Color = HarmonyGoldButton.copy(alpha = 0.22f)

@Composable
private fun pickRing(c: Color): Color = HarmonyGoldEdge

// Phases in the navy and gold system: gold for the work, muted blue and champagne for the easy parts.
private val PhaseColors = mapOf(
    PhaseKind.WARM_UP to Color(0xFFE8CC93), PhaseKind.MAIN to Color(0xFFE2BE76),
    PhaseKind.RECOVER to Color(0xFF8FA6D6), PhaseKind.COOL_DOWN to Color(0xFFC9B48A)
)

/** The plan drawn as a bar: one colored block per phase, with how far along the walk is. */
@Composable
internal fun PhaseBar(plan: WalkPlan, elapsedSec: Int, modifier: Modifier = Modifier) {
    if (plan.isFree) return
    val total = plan.totalSeconds.coerceAtLeast(1)
    Box(modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp))) {
        Row(Modifier.fillMaxSize()) {
            plan.phases.forEach { p ->
                Box(Modifier.weight(p.seconds.toFloat()).fillMaxHeight().background((PhaseColors[p.kind] ?: Color.Gray).copy(alpha = 0.45f)))
            }
        }
        Row(Modifier.fillMaxSize()) {
            val done = (elapsedSec.coerceIn(0, total).toFloat() / total)
            if (done > 0f) Box(Modifier.weight(done).fillMaxHeight().background(Color.White.copy(alpha = 0.35f)))
            if (done < 1f) Spacer(Modifier.weight(1f - done))
        }
    }
}

/** How a walk's time divides between paces: one stacked bar. */
@Composable
internal fun BandBar(bandSec: List<Int>, stillSec: Int, modifier: Modifier = Modifier) {
    val total = (bandSec.sum() + stillSec).coerceAtLeast(1)
    Row(modifier.fillMaxWidth().height(16.dp).clip(RoundedCornerShape(8.dp)).background(NeutralOverlay(0.08f))) {
        PaceBand.entries.forEachIndexed { i, _ ->
            val s = bandSec.getOrElse(i) { 0 }
            if (s > 0) Box(Modifier.weight(s.toFloat() / total).fillMaxHeight().background(paceColor(i)))
        }
        if (stillSec > 0) Box(Modifier.weight(stillSec.toFloat() / total).fillMaxHeight().background(standingColor().copy(alpha = 0.4f)))
    }
}

@Composable
fun WalkLiveScreen(
    viewModel: AppViewModel,
    state: AppState,
    autoStart: Boolean,
    onFinished: (String) -> Unit,
    onBack: () -> Unit,
    presetVenue: String = "",
    presetPlan: String = "",
    presetPrayer: Boolean = false,
    onOpenSafety: () -> Unit = {},
    onOpenTreadmill: () -> Unit = {},
    /** From the Today card: today's walk in minutes (0 = none) and its pace ("easy" or "steady"), shown as the target. */
    targetMinutes: Int = 0,
    targetPace: String = ""
) {
    val ctx = LocalContext.current
    val live by WalkLive.live.collectAsState()
    val finished by WalkLive.finished.collectAsState()
    var startError by remember { mutableStateOf("") }

    // A walk that just ended: give points for one the person started, then show its summary.
    LaunchedEffect(finished?.record?.id) {
        val f = finished ?: return@LaunchedEffect
        WalkLive.consumeFinished()
        if (!f.record.auto && f.record.activeSec >= 60) viewModel.completePrayerWalk(minutes = (f.record.activeSec / 60).coerceAtLeast(1), manualSteps = 0,
            prayer = f.record.prayers > 0 && fitnessFaithFull(state))
        // A prayer walk colours in the streets it crossed on each of my churches' prayer maps (squares only).
        if (!f.record.auto && f.record.prayers > 0 && fitnessFaithFull(state)) viewModel.addPrayerWalkToChurches(f.route)
        onFinished(f.record.id)
    }

    val actLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        startError = if (granted) "Permission allowed. Tap Start again." else
            "HolySteps needs \"Physical activity\" to record steps. You can allow it in the phone's Settings, under Apps, HolySteps, Permissions."
        if (granted) ActivityDetector.syncAsync(ctx)
    }

    var pending by remember { mutableStateOf<WalkStart?>(null) }
    fun begin(r: WalkStart) {
        val plan = walkPlanById(r.planId)
        if (plan.plus && !state.user.canUse(Feature.WALK_PLUS)) return   // locked plans can't be picked
        // The prayer map needs its plan: without it the walk just starts without it (the toggle is grayed out).
        val prayer = r.prayer && r.venue == WalkVenue.OUTDOOR && state.user.canUse(Feature.PRAYER_WALK_MAP)
        if (!WalkRecorder.hasActivityPermission(ctx)) { actLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION); return }
        viewModel.setWalkSetup(r.venue, r.planId, r.warm, prayer)
        startError = if (WalkRecorder.start(ctx, r.venue, r.planId, r.warm, prayer = prayer)) "" else "Android would not start the walk recorder. Try again with the app open."
    }
    val locLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        pending?.let { r -> pending = null; begin(r) }      // with or without location: without it the walk uses steps
    }
    fun startWithLocation(r: WalkStart) {
        if (r.venue == WalkVenue.OUTDOOR && !WalkRecorder.hasFineLocation(ctx)) {
            pending = r
            locLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        } else begin(r)
    }

    // The one-tap start from the "Looks like you're walking" notification.
    LaunchedEffect(autoStart) { if (autoStart && !WalkLive.isRecording) startWithLocation(WalkStart(WalkVenue.OUTDOOR, FREE_WALK.id, false, false)) }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        if (live.started) RecordingView(live, state, onBack, onOpenSafety)
        else SetupView(viewModel, state, startError, onBack, presetVenue, presetPlan, presetPrayer, onOpenSafety, onOpenTreadmill, targetMinutes, targetPace) { r -> startWithLocation(r) }
    }
}

/**
 * The quick "Scripture cues" switch on the walk setup screen, mirroring Profile > Faith in Fitness. On is Full. Off is
 * Light (a verse at the finish only) unless the person already chose Fitness only, which it leaves as it is.
 */
@Composable
internal fun ScriptureCuesToggle(level: FitnessFaith, onChange: (FitnessFaith) -> Unit) {
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Scripture cues", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when (level) {
                        FitnessFaith.FULL -> "Prayers and verses during your walk."
                        FitnessFaith.LIGHT -> "Off while you walk. A verse at the finish."
                        FitnessFaith.OFF -> "Fitness only. Turn it back on anytime."
                    },
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp
                )
            }
            Switch(checked = level == FitnessFaith.FULL, onCheckedChange = { on ->
                onChange(if (on) FitnessFaith.FULL else if (level == FitnessFaith.OFF) FitnessFaith.OFF else FitnessFaith.LIGHT)
            })
        }
    }
}

/** What the person picked on the setup screen. */
private data class WalkStart(val venue: WalkVenue, val planId: String, val warm: Boolean, val prayer: Boolean)

// ── Setup ────────────────────────────────────────────────────────────────────

@Composable
private fun SetupView(
    viewModel: AppViewModel, state: AppState, error: String, onBack: () -> Unit,
    presetVenue: String, presetPlan: String, presetPrayer: Boolean,
    onOpenSafety: () -> Unit,
    onOpenTreadmill: () -> Unit,
    targetMinutes: Int = 0,
    targetPace: String = "",
    onStart: (WalkStart) -> Unit
) {
    // A workout that opens the recorder can say where and how; a locked plan is never preselected for someone who cannot use it.
    val startVenue = when (presetVenue) { "indoor" -> WalkVenue.INDOOR; "outdoor" -> WalkVenue.OUTDOOR; else -> state.walkVenue }
    val startPlan = presetPlan.takeIf { id -> WALK_PLANS.any { it.id == id && (!it.plus || state.user.canUse(Feature.WALK_PLUS)) } } ?: state.walkPlanId
    var venue by remember(startVenue) { mutableStateOf(startVenue) }
    var planId by remember(startPlan) { mutableStateOf(startPlan) }
    var warmCool by remember(state.walkWarmCool) { mutableStateOf(state.walkWarmCool) }
    // Opened from the Prayer walk map card: on. Otherwise the last choice, as long as the plan still includes it.
    var prayer by remember(presetPrayer, state.walkPrayer) {
        mutableStateOf((presetPrayer || state.walkPrayer) && state.user.canUse(Feature.PRAYER_WALK_MAP))
    }
    LaunchedEffect(presetPrayer) { if (presetPrayer && startVenue != WalkVenue.OUTDOOR) venue = WalkVenue.OUTDOOR }
    val plan = walkPlanById(planId)
    val canPlus = state.user.canUse(Feature.WALK_PLUS)
    val unit = state.user.distanceUnit
    val trainerCtx = LocalContext.current
    LaunchedEffect(Unit) { TrainerMedia.refresh(trainerCtx) }
    val catalogForProfile by TrainerMedia.catalog.collectAsState()
    val trainerClips = remember(catalogForProfile, state.user.gender) {
        catalogForProfile.filterValues { it.matches(state.user.gender) }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(48.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp))
            Column(Modifier.weight(1f)) {
                Text("Start a walk", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                Text("Pick where and how. Your phone does the measuring.", color = TextMuted, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(18.dp))

        // From the Today card: the day's walk as the target (the recorder itself is unchanged; the card ticks the step
        // when today's recorded walking reaches it).
        if (targetMinutes > 0) {
            GlassCard(Modifier.fillMaxWidth()) {
                Text(TodayContent.TODAYS_WALK, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("$targetMinutes min", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                if (targetPace == "easy" || targetPace == "steady") Text(TodayContent.paceLine(targetPace), color = TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(12.dp))
        }

        // Where
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalkVenue.entries.forEach { v ->
                val sel = v == venue
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) pickFill(GreenPrimary) else BgSurface)
                        .border(1.5.dp, if (sel) pickRing(GreenPrimary) else NeutralOverlay(0.1f), RoundedCornerShape(14.dp))
                        .clickable { venue = v }.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (v == WalkVenue.OUTDOOR) "🌳" else "🏠", fontSize = 26.sp)
                    Text(if (v == WalkVenue.OUTDOOR) "Outdoor" else "Indoor", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (v == WalkVenue.OUTDOOR) "Live map and distance" else "Treadmill or at home: steps", color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                }
            }
        }
        if (venue == WalkVenue.INDOOR) {
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pickFill(GreenPrimary))
                    .border(1.5.dp, pickRing(GreenPrimary), RoundedCornerShape(14.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Open Treadmill") { onOpenTreadmill() }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Treadmill", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Connect by Bluetooth, Wi-Fi or an app, or enter it yourself.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
                }
                Text("›", color = GoldText, fontSize = 24.sp)
            }
        }
        Spacer(Modifier.height(18.dp))

        // Plan
        Text("Plan", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WALK_PLANS.forEach { p ->
                val sel = p.id == planId
                Column(
                    Modifier.width(138.dp).clip(RoundedCornerShape(14.dp))
                        .background(if (sel) pickFill(PurplePrimary) else BgSurface)
                        .border(1.5.dp, if (sel) pickRing(PurplePrimary) else NeutralOverlay(0.1f), RoundedCornerShape(14.dp))
                        .then(if (p.plus && !canPlus) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.WALK_PLUS) else Modifier.clickable { planId = p.id }).padding(12.dp)
                ) {
                    Text(p.emoji, fontSize = 22.sp)
                    Text(p.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2)
                    Text(if (p.isFree) "Open-ended" else "${p.minutes} min", color = TextMuted, fontSize = 11.sp)
                    if (p.plus && !canPlus) Text("🔒 ${Feature.WALK_PLUS.planLabel(state.user.contentMode.isFaith)} plan", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        trainerClips[planId]?.let { clip ->
            TrainerCard(clip)
            Spacer(Modifier.height(10.dp))
        }
        Text(plan.about, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        if (!plan.isFree) {
            Spacer(Modifier.height(10.dp))
            val shown = if (warmCool) plan else plan.withoutWarmCool()
            PhaseBar(shown, 0)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PhaseKind.entries.filter { k -> shown.phases.any { it.kind == k } }.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(9.dp).clip(CircleShape).background((PhaseColors[k] ?: Color.Gray).copy(alpha = 0.7f)))
                        Spacer(Modifier.width(4.dp))
                        Text(k.label, color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
            if (plan.hasWarmUp) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Warm-up and cool-down", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Turn off if you are already warm.", color = TextMuted, fontSize = 11.sp)
                    }
                    Switch(checked = warmCool, onCheckedChange = { warmCool = it })
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        BodyCard(viewModel, state)
        // Faith in Fitness, in context: scripture and prayer cues during the walk on or off (off keeps a verse for the finish).
        if (state.user.contentMode.isFaith) {
            Spacer(Modifier.height(12.dp))
            ScriptureCuesToggle(state.user.fitnessFaith) { viewModel.setFitnessFaith(it) }
        }
        if (venue == WalkVenue.OUTDOOR) {
            Spacer(Modifier.height(12.dp))
            PrayerWalkToggle(state, prayer, onChange = { prayer = it }, onAloud = { viewModel.setPrayerAloud(it) },
                onLocked = { viewModel.showPaywall(PaywallReason.PRAYER_WALK_MAP) })
            // Walk Safety shares a place: never offered in Teen Mode (TEEN-CONTRACT §3, "walkSafety").
            if (!com.holysteps.app.data.TeenMode.isTeen) {
                Spacer(Modifier.height(12.dp))
                ShareNextWalkCard(onOpenSafety)
            }
        }

        if (error.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Color(0xFFF87171), fontSize = 13.sp, lineHeight = 19.sp)
        }
        if (venue == WalkVenue.OUTDOOR) OutdoorForecast()
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = { onStart(WalkStart(venue, planId, warmCool, prayer && venue == WalkVenue.OUTDOOR)) },
            modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text("▶  Start", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = HarmonyOnGold) }
        Spacer(Modifier.height(8.dp))
        Text(
            if (venue == WalkVenue.OUTDOOR) "You will be asked to allow location so the map and distance are exact. Without it, distance is estimated from your steps."
            else "Indoor walks use your steps and stride to estimate speed and distance (${unit.label.lowercase()}).",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp
        )
        Spacer(Modifier.height(100.dp))
    }
}

/**
 * Weight and height make calories and step-based distance more accurate. They stay on the phone. People who measure
 * in miles type pounds, feet and inches; what is kept is kilograms and centimeters either way.
 */
@Composable
internal fun BodyCard(viewModel: AppViewModel, state: AppState) {
    val body = state.walkBody
    val imperial = state.user.distanceUnit == DistanceUnit.MILES
    val hasHeight = body.heightCm in 100..230
    var open by remember { mutableStateOf(false) }
    var weight by remember(body, imperial) {
        mutableStateOf(if (!body.isSet) "" else if (imperial) BodyUnits.lbFromKg(body.weightKg).toString() else body.weightKg.toString())
    }
    var height by remember(body, imperial) {
        mutableStateOf(if (!hasHeight) "" else if (imperial) BodyUnits.ftInFromCm(body.heightCm).first.toString() else body.heightCm.toString())
    }
    var inches by remember(body, imperial) { mutableStateOf(if (hasHeight && imperial) BodyUnits.ftInFromCm(body.heightCm).second.toString() else "") }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Make calories and distance more accurate", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    when {
                        !body.isSet -> "Optional: weight and height. Stored on this phone only."
                        imperial -> "Using ${BodyUnits.lbFromKg(body.weightKg)} lb" +
                            (if (hasHeight) BodyUnits.ftInFromCm(body.heightCm).let { (ft, inch) -> ", $ft ft $inch in" } else "")
                        else -> "Using ${body.weightKg} kg" + (if (hasHeight) ", ${body.heightCm} cm" else "")
                    },
                    color = TextMuted, fontSize = 11.sp
                )
                if (body.hasLearnedStep) {
                    Text("Your step length, measured on your outdoor walks: ${BodyUnits.stepText(body.learnedStepM, imperial)}", color = TextMuted, fontSize = 11.sp)
                }
            }
            Text(if (open) "▴" else "▾", color = TextMuted, fontSize = 16.sp)
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(weight, { weight = it.filter(Char::isDigit).take(3) }, label = { Text(if (imperial) "Weight (lb)" else "Weight (kg)") }, singleLine = true, modifier = Modifier.weight(1f))
                if (imperial) {
                    OutlinedTextField(height, { height = it.filter(Char::isDigit).take(1) }, label = { Text("Height (ft)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(inches, { inches = it.filter(Char::isDigit).take(2) }, label = { Text("Inches") }, singleLine = true, modifier = Modifier.weight(1f))
                } else {
                    OutlinedTextField(height, { height = it.filter(Char::isDigit).take(3) }, label = { Text("Height (cm)") }, singleLine = true, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(8.dp))
            TextButton(onClick = {
                val typedWeight = weight.toIntOrNull() ?: 0
                val typedHeight = height.toIntOrNull() ?: 0
                val kg = if (imperial) BodyUnits.kgFromLb(typedWeight) else typedWeight
                val cm = if (imperial) BodyUnits.cmFromFtIn(typedHeight, inches.toIntOrNull() ?: 0) else typedHeight
                viewModel.setWalkBody(kg, cm); open = false
            }) { Text("Save") }
        }
    }
}

// ── Recording ────────────────────────────────────────────────────────────────

@Composable
private fun RecordingView(live: LiveWalk, state: AppState, onBack: () -> Unit, onOpenSafety: () -> Unit) {
    val unit = state.user.distanceUnit
    val haptic = LocalHapticFeedback.current
    var confirmFinish by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    // Spoken plan cues come from the walk service (they work with the screen off); this is the same switch as the workouts'.
    val context = androidx.compose.ui.platform.LocalContext.current
    var coachOn by remember { mutableStateOf(com.holysteps.app.audio.TrainingVoice.savedOn(context)) }

    // A buzz when the plan moves to its next phase.
    var lastPhase by remember { mutableStateOf(live.cursor.index) }
    LaunchedEffect(live.cursor.index) {
        if (live.cursor.index != lastPhase) { lastPhase = live.cursor.index; haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
    }

    val phase = live.cursor.phase
    val target = phase?.target
    val bandOrd = live.band?.ordinal
    val showMap = live.venue == WalkVenue.OUTDOOR && live.gps != GpsState.NOT_USED
    val prayer by PrayerWalkLive.state.collectAsState()
    // A gentle buzz when a new prayer comes up (the screen is on: the notification and the voice cover a pocket).
    LaunchedEffect(prayer.latest?.n) { if (prayer.latest != null) haptic.performHapticFeedback(HapticFeedbackType.LongPress) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(44.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
            Text(if (live.auto) "Walk detected" else live.plan.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.weight(1f))
            if (!live.plan.isFree) VoiceToggle(coachOn, {
                coachOn = !coachOn
                com.holysteps.app.audio.TrainingVoice.saveOn(context, coachOn)
            })
            val (gpsText, gpsColor) = when (live.gps) {
                GpsState.NOT_USED -> (if (live.venue == WalkVenue.INDOOR) "Indoor · steps" else "Steps only") to Color(0xFF94A3B8)
                GpsState.SEARCHING -> "Finding location…" to Color(0xFF94A3B8)
                GpsState.GOOD -> "Location good" to HarmonyGoldButton
                GpsState.WEAK -> "Location weak" to Color(0xFFE8CC93)
                GpsState.LOST -> "Location lost" to Color(0xFFEF4444)
            }
            Chip(gpsText, gpsColor)
        }
        Spacer(Modifier.height(10.dp))

        if (live.venue == WalkVenue.OUTDOOR) OutdoorForecast()
        // Phase banner
        if (!live.plan.isFree) {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background((PhaseColors[phase?.kind] ?: HarmonyGoldButton).copy(alpha = 0.10f))
                    .border(1.dp, (PhaseColors[phase?.kind] ?: HarmonyGoldButton).copy(alpha = 0.35f), RoundedCornerShape(16.dp)).padding(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (live.cursor.finished) "Plan complete" else phase?.kind?.label ?: "",
                        color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                    if (!live.cursor.finished) Text(formatClock(live.cursor.secLeftInPhase), color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                }
                if (target != null && !live.cursor.finished) {
                    Spacer(Modifier.height(4.dp))
                    val status = when {
                        bandOrd == null -> "Start moving to begin"
                        bandOrd >= target.ordinal -> "On target: ${target.label}"
                        else -> "Aim for ${target.label}: pick it up a little"
                    }
                    Text(status, color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(4.dp))
                Text(live.coach, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                PhaseBar(live.plan, live.activeSec)
            }
        } else {
            Text(live.coach, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 4.dp))
        }
        Spacer(Modifier.height(12.dp))

        if (prayer.active) {
            PrayerNowCard(prayer)
            Spacer(Modifier.height(10.dp))
        } else if (state.walkPrayer && live.venue == WalkVenue.OUTDOOR && !live.auto && live.gps == GpsState.NOT_USED) {
            Text(
                "${PrayerWords.featureName(fitnessFaithFull(state))} needs location to know which places you pass. " +
                    "You can allow it in the phone's Settings, under Apps, HolySteps, Permissions.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
            )
            Spacer(Modifier.height(10.dp))
        }

        if (showMap) {
            val marks = remember(prayer.prayed) { prayer.prayed.map { MapMark(it.lat, it.lon, it.kind.emoji, it.title) } }
            WalkMap(live.route, Modifier.fillMaxWidth().then(if (state.signatureLook) Modifier.height(300.dp).clip(RoundedCornerShape(24.dp)) else Modifier.height(250.dp)), follow = true, marks = marks)
            Spacer(Modifier.height(10.dp))
        }

        // Big numbers
        Text(formatClock(live.activeSec), color = TextPrimary, fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.align(Alignment.CenterHorizontally))
        Row(Modifier.align(Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val b = live.band
            if (live.paused) Chip("Paused", Color(0xFF94A3B8))
            else if (live.autoPaused) Chip("Paused · not moving", standingColor())
            else if (live.movement == Movement.VEHICLE) Chip("In a vehicle: on hold", Color(0xFF94A3B8))
            else if (b != null) Chip(liveGait(live.movement, live.speedKmh, live.cadence) ?: b.label, paceColor(b.ordinal))
            else Chip("Standing", standingColor())
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalkTile("distance", unit.valueText(live.distanceM / 1000.0, 2), unit.short, Modifier.weight(1f))
            WalkTile("pace", formatPace(live.speedKmh, unit), paceUnitLabel(unit), Modifier.weight(1f))
            WalkTile("steps", "%,d".format(live.steps), "", Modifier.weight(1f))
            if (!com.holysteps.app.data.TeenMode.isTeen) WalkTile("calories", "${live.kcal}", "kcal", Modifier.weight(1f))
        }
        var targetSec by remember(unit) { mutableStateOf(0) }
        val currentSec = live.speedKmh?.takeIf {
            it.isFinite() && it >= 1 && (live.gps == GpsState.GOOD || live.gps == GpsState.NOT_USED) && !live.paused && !live.autoPaused && live.band != null && live.movement != Movement.VEHICLE
        }?.let { (3600.0 * (if (unit == DistanceUnit.MILES) 1.609344 else 1.0) / it + 0.5).toInt() }
        if (targetSec == 0) {
            androidx.compose.material3.TextButton(onClick = { targetSec = if (unit == DistanceUnit.MILES) 579 else 360 }) { Text("Set a pace target") }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.TextButton(onClick = { targetSec = (targetSec - 5).coerceAtLeast(60) }) { Text("5 s faster") }
                androidx.compose.material3.TextButton(onClick = { targetSec = (targetSec + 5).coerceAtMost(6000) }) { Text("5 s slower") }
            }
        }
        if (targetSec > 0 || currentSec != null) {
            androidx.compose.material3.TextButton(onClick = { targetSec = if (targetSec > 0) 0 else currentSec ?: 0 }) {
                val gap = currentSec?.minus(targetSec)
                val status = when {
                    gap == null -> "Waiting for pace"
                    gap > 10 -> "$gap s slower"
                    gap < -10 -> "${-gap} s faster"
                    else -> "On pace"
                }
                Text(if (targetSec == 0) "Use current pace as target"
                    else "%d:%02d/%s · %s · Clear".format(targetSec / 60, targetSec % 60, unit.short, status))
            }
        }
        if (live.venue == WalkVenue.INDOOR || live.gps == GpsState.NOT_USED) {
            Spacer(Modifier.height(6.dp))
            Text("Distance is estimated from your steps and stride.", color = TextSubtle, fontSize = 11.sp)
        }
        if (live.noSteps) {
            Spacer(Modifier.height(6.dp))
            Text("Turn on Physical activity for HolySteps so it can tell when you stop.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }

        if (live.venue == WalkVenue.OUTDOOR && !com.holysteps.app.data.TeenMode.isTeen) {
            Spacer(Modifier.height(14.dp))
            WalkSafetyCard(onOpenSafety)
        }

        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = { if (live.paused) WalkLive.resume() else WalkLive.pause() },
                modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = NeutralOverlay(0.25f))
            ) { Text(if (live.paused) "Resume" else "Pause", fontWeight = FontWeight.Bold) }
            Button(
                onClick = { confirmFinish = true },
                modifier = Modifier.weight(1f).height(54.dp), shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
            ) { Text("Finish", fontWeight = FontWeight.Bold, color = onAccent(GreenPrimary)) }
        }
        Spacer(Modifier.height(100.dp))
    }

    if (confirmFinish) AlertDialog(
        onDismissRequest = { confirmFinish = false },
        title = { Text("Finish this walk?") },
        text = { Text("It will be saved with its map and pace breakdown.") },
        confirmButton = { TextButton(onClick = { confirmFinish = false; WalkLive.finish() }) { Text("Save walk") } },
        dismissButton = {
            Row {
                TextButton(onClick = { confirmFinish = false; confirmDiscard = true }) { Text("Discard", color = Color(0xFFF87171)) }
                TextButton(onClick = { confirmFinish = false }) { Text("Keep going") }
            }
        }
    )
    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("Discard this walk?") },
        text = { Text("Nothing will be saved. Your steps still count toward today's total.") },
        confirmButton = { TextButton(onClick = { confirmDiscard = false; WalkLive.discard() }) { Text("Discard", color = Color(0xFFF87171)) } },
        dismissButton = { TextButton(onClick = { confirmDiscard = false }) { Text("Keep it") } }
    )
}
