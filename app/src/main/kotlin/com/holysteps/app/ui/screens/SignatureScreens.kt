package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.content.Intent
import android.os.SystemClock
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ══════════════════════════════════════════════════════════════════════════════
// BIBLE JOURNEYS
// ══════════════════════════════════════════════════════════════════════════════

@Composable
fun JourneysScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    val context = LocalContext.current
    val lifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current.lifecycle
    var outcomeRevision by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) outcomeRevision++
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
    val outcomeDone = remember(outcomeRevision) { completedOutcomeSteps(context) }
    val outcomeStarted = remember(outcomeRevision) { startedOutcomeJourneys(context) }
    val faith = state.user.contentMode.isFaith
    val active = journeyById(state.activeJourneyId)
    val km = state.journeyStepsDone * STEP_LENGTH_KM
    val unit = state.user.distanceUnit
    val speaker = rememberStorySpeaker()
    // A stop passed since last time: show its story once (the newest, if several were passed at once).
    val unseen = unseenStops(active, state.journeyStepsDone, state.journeyStopsSeen)
    unseen.lastOrNull()?.let { (_, stop) ->
        StopReachedDialog(stop, speaker,
            onRead = stopBibleRoute(stop.reference)?.takeIf { faith }?.let { r -> { viewModel.markJourneyStopsSeen(unseen.map { it.first }); onNavigate(r) } },
            onDone = { viewModel.markJourneyStopsSeen(unseen.map { it.first }) })
    }

    LazyColumn(
        Modifier.fillMaxSize().background(BgDark),
        contentPadding = PaddingValues(bottom = 100.dp)
    ) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush(Brush.verticalGradient(listOf(Deep(0xFF3A2C12), BgDark))))
                    .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Column {
                    Text("🧭 JOURNEYS", color = GreenText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Start with the outcome you want", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Each journey brings the right HolySteps tools together and remembers your progress.",
                        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }

        item { SectionHeader("Choose a journey") }
        items(OutcomeJourneys.forMode(faith)) { journey ->
            val done = journey.steps.count { "${journey.id}:${it.id}" in outcomeDone }
            val started = journey.id in outcomeStarted || done > 0
            GlassCard(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth()
                    .clickable { onNavigate("outcome_journey/${journey.id}") }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(journey.emoji, fontSize = 28.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(journey.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(journey.outcome, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                        Text(com.holysteps.app.i18n.tr("{0}-day path · {1} tools")
                            .replace("{0}", journey.days.toString()).replace("{1}", journey.steps.size.toString()),
                            color = TextSubtle, fontSize = 11.sp)
                    }
                    Text(when { done == journey.steps.size -> "✓ Done"; started -> "$done/${journey.steps.size}"; else -> "Start" },
                        color = if (done == journey.steps.size) GreenText else GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (started) {
                    LinearProgressIndicator(progress = { done.toFloat() / journey.steps.size },
                        modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(5.dp).clip(RoundedCornerShape(3.dp)),
                        color = GoldText, trackColor = NeutralOverlay(0.10f))
                }
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            SectionHeader(if (faith) "Walking Bible journeys" else "Walking journeys")
        }

        // Active journey with story stops
        item {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(active.emoji, fontSize = 30.sp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Now walking", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(active.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                        Text("${unit.valueText(km.coerceAtMost(active.distanceKm))} of ${unit.compactText(active.distanceKm)} · ${"%,d".format(Locale.US, state.journeyStepsDone)} steps",
                            color = TextMuted, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                JourneyTrack(journey = active, km = km)
                Spacer(Modifier.height(14.dp))
                active.stops.forEach { stop ->
                    val reached = km >= stop.atKm
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .background(if (reached) accentFill(GreenPrimary) else NeutralOverlay(0.06f)),
                            contentAlignment = Alignment.Center
                        ) { Text(if (reached) "✓" else "🔒", fontSize = 11.sp, color = if (reached) onAccent(GreenPrimary) else TextMuted) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row {
                                Text(stop.name, color = if (reached) TextPrimary else TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
                                    modifier = Modifier.weight(1f))
                                Text(unit.compactText(stop.atKm), color = TextSubtle, fontSize = 11.sp)
                            }
                            if (reached) {
                                Text(stop.story, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (stop.reference.isNotBlank()) Text(stop.reference, color = PurpleText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.width(12.dp))
                                    Text(if (speaker.speaking) "⏹ Stop" else "🔊 Listen", color = GreenText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.clickable { speaker.toggle(stopNarration(stop)) })
                                }
                            } else {
                                Text("Walk ${unit.remainingText(stop.atKm - km)} more to unlock", color = TextSubtle, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            SectionHeader("Choose a walking route")
        }

        items(journeysFor(state.user.contentMode)) { j ->
            val isActive = j.id == active.id
            val done = j.id in state.completedJourneys
            val locked = j.premium && !state.user.canUse(Feature.BIBLE_JOURNEYS)
            Row(
                Modifier
                    .padding(horizontal = 20.dp, vertical = 5.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isActive) GreenPrimary.copy(alpha = 0.12f) else BgSurface)
                    .border(1.dp, if (isActive) GreenPrimary else NeutralOverlay(0.08f), RoundedCornerShape(14.dp))
                    .then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.PREMIUM_JOURNEY) else Modifier.clickable(enabled = !isActive) { viewModel.startJourney(j.id) })
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(j.emoji, fontSize = 26.sp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(j.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(j.subtitle, color = TextMuted, fontSize = 11.sp)
                    Text("${unit.compactText(j.distanceKm)} · ≈ ${"%,d".format(Locale.US, j.totalSteps)} steps · ${j.stops.size} stops", color = TextSubtle, fontSize = 11.sp)
                }
                Text(
                    when { isActive -> "Active"; done -> "✓ Done"; locked -> Feature.BIBLE_JOURNEYS.lockLabel(); else -> "Start" },
                    color = when { isActive || done -> GreenText; locked -> TextMuted; else -> PurpleText },
                    fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Spacer(Modifier.height(12.dp))
            Text(
                "Switching journeys starts the new one from your current step count.",
                color = TextSubtle, fontSize = 11.sp, textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
            )
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// PRAYER WALK — guided prompts + live timer + steps
// ══════════════════════════════════════════════════════════════════════════════

@Composable
fun PrayerWalkScreen(viewModel: AppViewModel, state: AppState, onDone: () -> Unit, prayerMode: Boolean = true, mindful: Boolean = false,
                     /** Opens the GPS walk (same prompts, with a route), for a share card with the map. */
                     onRouteWalk: (() -> Unit)? = null) {
    val context = LocalContext.current
    val prompts = if (mindful) MINDFUL_WALK_PROMPTS else if (prayerMode) PRAYER_WALK_PROMPTS else WALK_COACH_PROMPTS
    // The walk's clock is real elapsed time (it keeps counting with the screen off and the CPU asleep), not a
    // counter of one-second ticks, which would fall behind whenever the phone sleeps. State is saveable so a
    // rotation or the system recreating the screen does not reset a walk in progress.
    var running by rememberSaveable { mutableStateOf(false) }
    var started by rememberSaveable { mutableStateOf(false) }
    var bankedMs by rememberSaveable { mutableStateOf(0L) }      // time from earlier running stretches
    var spanStartMs by rememberSaveable { mutableStateOf(0L) }   // when the current running stretch began
    var nowMs by remember { mutableStateOf(SystemClock.elapsedRealtime()) }
    var promptIndex by rememberSaveable { mutableStateOf(0) }
    var autoPrompts by rememberSaveable { mutableStateOf(0) }
    var startSteps by rememberSaveable { mutableStateOf(0) }
    var finished by rememberSaveable { mutableStateOf(false) }

    // Ends the foreground service when this screen's back-stack entry is really gone (back button, finish) but
    // not on rotation: a ViewModel on the entry survives rotation and is cleared only when the entry is removed.
    val owner = LocalViewModelStoreOwner.current
    if (owner != null) remember(owner) { ViewModelProvider(owner)[WalkSessionGuard::class.java] }

    // After the system recreates the process mid-walk, put the recorder back.
    LaunchedEffect(Unit) { if (started && running && !finished) WalkForegroundService.start(context) }

    LaunchedEffect(running) {
        while (running) {
            nowMs = SystemClock.elapsedRealtime()
            val should = ((bankedMs + (nowMs - spanStartMs).coerceAtLeast(0L)) / 180_000L).toInt()
            while (autoPrompts < should) { promptIndex = (promptIndex + 1) % prompts.size; autoPrompts++ }
            delay(1000)
        }
    }

    val elapsedMs = bankedMs + if (running) (nowMs - spanStartMs).coerceAtLeast(0L) else 0L
    val seconds = (elapsedMs / 1000).toInt()
    // If midnight passed mid-walk, today's count restarted from 0, so count from the start of the new day.
    val stepsBase = if (state.todaySteps >= startSteps) startSteps else 0
    val stepsThisWalk = if (started) (state.todaySteps - stepsBase).coerceAtLeast(0) else 0
    val minutes = seconds / 60

    // The page itself (deep navy, or the ivory page in Light): no colored gradient, gold is the one accent.
    Column(
        Modifier.fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(56.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(if (mindful) Icons.Outlined.SelfImprovement else if (prayerMode) Icons.Outlined.DirectionsWalk else Icons.Outlined.DirectionsRun,
                contentDescription = null, tint = GoldText, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(if (mindful) "Mindful Walk" else if (prayerMode) "Prayer Walk" else "Walk", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.height(24.dp))

        if (finished) {
            Box(Modifier.size(84.dp).clip(CircleShape).border(1.5.dp, HarmonyGoldEdge.copy(alpha = 0.6f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.TaskAlt, contentDescription = null, tint = GoldText, modifier = Modifier.size(44.dp))
            }
            Spacer(Modifier.height(12.dp))
            Text("Walk complete", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            val stepsDisplay = if (state.stepsFromSensor) stepsThisWalk else minutes * 100
            val walkSummary = "$minutes min · %,d steps".format(stepsDisplay) +
                if (prayerMode) (if (promptIndex == 0) " · 1 prayer focus" else " · ${promptIndex + 1} prayer focuses") else if (mindful) (if (promptIndex == 0) " · 1 mindful focus" else " · ${promptIndex + 1} mindful focuses") else ""
            Text(walkSummary, color = TextMuted, fontSize = 14.sp)
            Spacer(Modifier.height(20.dp))
            GlassCard {
                if (prayerMode) {
                    Text("\"The prayer of a righteous person is powerful and effective.\"",
                        color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                    Text("— James 5:16", color = GoldText, fontSize = 12.sp)
                } else if (mindful) {
                    Text("Nice work. A mindful walk eases stress and clears your head as well as moving your body.", color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                } else {
                    Text("Nice work. Regular walks improve heart health, mood and sleep.", color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
            Spacer(Modifier.height(20.dp))
            // A card to send: time, steps (distance estimated from them, as no route was recorded) and, with Faith in
            // Fitness on, the prayer minutes and a verse.
            val unit = state.user.distanceUnit
            val endedAt = remember { System.currentTimeMillis() }
            WalkStatsShareButton {
                WalkSharePicture.noRoute(
                    sec = seconds, steps = stepsDisplay, km = null, unit = unit, showPace = false,
                    prayerWalk = !mindful && WalkShareWords.isPrayerWalk(state.fitnessFaith(), answeredPrayed = prayerMode, placesLogged = false),
                    faith = fitnessFaithOn(state), startMs = endedAt - elapsedMs
                )
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = onDone,
                modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp).height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
            ) { Text("Done", fontWeight = FontWeight.Bold, fontSize = 16.sp, color = onAccent(GreenPrimary)) }
            return@Column
        }

        // Timer
        Text("%02d:%02d".format(minutes, seconds % 60), color = TextPrimary, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold)
        Text(
            if (state.stepsFromSensor) "%,d steps this walk".format(stepsThisWalk) else "≈ %,d steps".format(minutes * 100),
            color = GoldText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(32.dp))

        // Prompt card
        AnimatedContent(
            targetState = promptIndex,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "prompt"
        ) { idx ->
            Box(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(NeutralOverlay(0.06f))
                    .border(1.dp, NeutralOverlay(0.12f), RoundedCornerShape(20.dp))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (started) prompts[idx]
                    else if (mindful) "Press start, put your phone in your pocket, and walk. A new mindful focus appears every 3 minutes."
                    else if (prayerMode) "Press start, put your phone in your pocket, and walk. A new prayer focus appears every 3 minutes."
                    else "Press start and go. A new coaching tip appears every 3 minutes.",
                    color = TextPrimary, fontSize = 18.sp, lineHeight = 27.sp, textAlign = TextAlign.Center
                )
            }
        }
        if (!started && onRouteWalk != null) {
            TextButton(onClick = onRouteWalk, modifier = Modifier.defaultMinSize(minHeight = 44.dp)) {
                Text("Walking outside? Record your route for a map card →", color = GoldText, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
        }
        if (started) {
            OutlinedButton(onClick = { promptIndex = (promptIndex + 1) % prompts.size },
                modifier = Modifier.padding(horizontal = 24.dp).fillMaxWidth().defaultMinSize(minHeight = 52.dp)) {
                Text(if (mindful) "Next focus →" else if (prayerMode) "Next prayer focus →" else "Next tip →", color = GoldText, fontSize = 16.sp)
            }
        }

        Spacer(Modifier.weight(1f))

        val finishWalk: () -> Unit = {
            if (running) bankedMs += (SystemClock.elapsedRealtime() - spanStartMs).coerceAtLeast(0L)
            running = false
            finished = true
            WalkForegroundService.stop(context)
            viewModel.completePrayerWalk(
                minutes = minutes.coerceAtLeast(1),
                manualSteps = if (state.stepsFromSensor) 0 else minutes * 100,
                prayer = prayerMode
            )
        }
        // Leaving with Back mid-walk used to drop the walk without a word. Past a minute, ask first.
        var askLeave by remember { mutableStateOf(false) }
        androidx.activity.compose.BackHandler(enabled = started && !finished && seconds >= 60) { askLeave = true }
        if (askLeave) AlertDialog(
            onDismissRequest = { askLeave = false },
            containerColor = SolidSurface,
            title = { Text("Save this walk?") },
            text = { Text("You've walked $minutes min. Save it before you leave?") },
            confirmButton = { TextButton(onClick = { askLeave = false; finishWalk() }) { Text("Save walk") } },
            dismissButton = {
                Row {
                    TextButton(onClick = { askLeave = false }) { Text("Keep walking") }
                    TextButton(onClick = { askLeave = false; WalkForegroundService.stop(context); onDone() }) { Text("Discard") }
                }
            }
        )
        Row(Modifier.fillMaxWidth().padding(bottom = 32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = {
                    nowMs = SystemClock.elapsedRealtime()
                    if (!started) {
                        started = true
                        startSteps = state.todaySteps
                        // Foreground service: keeps recording steps with the screen off and the phone pocketed.
                        WalkForegroundService.start(context)
                    }
                    if (running) {
                        bankedMs += (nowMs - spanStartMs).coerceAtLeast(0L)   // pausing banks the time so far
                        running = false
                    } else {
                        spanStartMs = nowMs
                        running = true
                    }
                },
                modifier = Modifier.weight(1f).height(54.dp)
                    .then(if (running) Modifier else Modifier.satinGold(RoundedCornerShape(14.dp))),
                shape = RoundedCornerShape(14.dp),
                // Start and Resume are satin gold (the one accent); Pause is a quiet navy button.
                colors = ButtonDefaults.buttonColors(containerColor = if (running) NeutralOverlay(0.3f) else Color.Transparent,
                    contentColor = if (running) TextPrimary else HarmonyOnGold)
            ) {
                Icon(if (running) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (!started) "Start" else if (running) "Pause" else "Resume", fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    color = if (running) TextPrimary else HarmonyOnGold)
            }
            if (started) {
                Button(
                    onClick = finishWalk,
                    enabled = seconds >= 60,
                    modifier = Modifier.weight(1f).height(54.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BgSurface, contentColor = TextPrimary),
                    border = androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.45f))
                ) { Text(if (seconds >= 60) "Finish" else "Walk 1 min+", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = TextPrimary) }
            }
        }
    }
}

// ══════════════════════════════════════════════════════════════════════════════
// PRAYER LIST — requests, daily praying, answered prayers
// ══════════════════════════════════════════════════════════════════════════════

@Composable
fun PrayerListScreen(viewModel: AppViewModel, state: AppState, onBack: (() -> Unit)? = null) {
    val faith = state.user.contentMode.isFaith
    var showAdd by remember { mutableStateOf(false) }
    var answeringId by remember { mutableStateOf<String?>(null) }
    var tab by remember { mutableStateOf(0) }  // 0 = praying, 1 = answered timeline
    val active = state.prayerRequests.filter { !it.answered }
    val answered = state.prayerRequests.filter { it.answered }.sortedByDescending { it.answeredMs }
    val fmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val context = LocalContext.current

    if (showAdd) {
        AddPrayerDialog(
            faith = faith,
            onAdd = { text, who -> viewModel.addPrayerRequest(text, who); showAdd = false },
            onDismiss = { showAdd = false }
        )
    }
    answeringId?.let { id ->
        val req = state.prayerRequests.firstOrNull { it.id == id }
        if (req != null) {
            AnsweredTestimonyDialog(
                faith = faith,
                prayerText = req.text,
                onConfirm = { testimony -> viewModel.markPrayerAnswered(id, testimony); answeringId = null },
                onDismiss = { answeringId = null }
            )
        }
    }

    Box(Modifier.fillMaxSize().background(BgDark)) {
        LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
            item {
                Box(
                    Modifier.fillMaxWidth()
                        .background(headerBrush(Brush.verticalGradient(listOf(Deep(0xFF1C2540), BgDark))))
                        .padding(top = if (onBack != null) 4.dp else 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
                ) {
                    Column {
                        onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it) }
                        Text(if (faith) "📝 Prayer List" else "📝 Intentions", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(if (faith) "Watch God answer" else "Turn them into wins", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            MiniCounter("${active.size}", if (faith) "Praying for" else "Working on", PurpleLight, Modifier.weight(1f))
                            MiniCounter("${answered.size}", if (faith) "Answered 🙌" else "Achieved 🏆", GoldLight, Modifier.weight(1f))
                            MiniCounter("${state.prayerRequests.sumOf { it.timesPrayed }}", if (faith) "Times prayed" else "Times worked on", GreenLight, Modifier.weight(1f))
                        }
                    }
                }
            }
            item {
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(if (faith) "Praying (${active.size})" else "Working on (${active.size})", if (faith) "📜 Timeline (${answered.size})" else "🏆 Wins (${answered.size})").forEachIndexed { i, label ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (tab == i) accentFill(PurplePrimary) else BgSurface)
                                .clickable { tab = i }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = if (tab == i) Color.White else TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (tab == 1 && answered.isNotEmpty()) {
                    Text(
                        if (faith) "Your Prayer Answered Timeline — a record of God's faithfulness, worth revisiting."
                        else "Your wins: a record of what you've achieved, worth looking back on.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }

            val list = if (tab == 0) active else answered
            if (list.isEmpty()) {
                item {
                    Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (tab == 0) (if (faith) "🕊️" else "🎯") else (if (faith) "🙌" else "🏆"), fontSize = 48.sp)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (faith) {
                                if (tab == 0) "Add the people and needs on your heart. Tap \"I prayed\" each time you lift them up."
                                else "When God answers, mark it here and tell your coach what happened. Over time this becomes a visual timeline of His faithfulness."
                            } else {
                                if (tab == 0) "Add the goals, habits and people you care about. Tap \"I worked on it\" each time you make progress."
                                else "When you achieve something, mark it here and note what happened. Over time this becomes a record of your progress."
                            },
                            color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 21.sp
                        )
                    }
                }
            }
            items(list, key = { it.id }) { req ->
                Column(
                    Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgSurface)
                        .border(1.dp, if (req.answered) GoldPrimary.copy(alpha = 0.5f) else NeutralOverlay(0.08f), RoundedCornerShape(14.dp))
                        .padding(14.dp)
                ) {
                    if (req.forWhom.isNotBlank()) Text("For ${req.forWhom}", color = PurpleText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text(req.text, color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (req.answered) "${if (faith) "Answered" else "Achieved"} ${fmt.format(Date(req.answeredMs))} · ${if (faith) "prayed" else "worked on"} ${req.timesPrayed}×"
                        else "Since ${fmt.format(Date(req.createdMs))} · ${if (faith) "prayed" else "worked on"} ${req.timesPrayed}×",
                        color = TextSubtle, fontSize = 11.sp
                    )
                    if (req.answered && req.testimony.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(GoldPrimary.copy(alpha = 0.08f)).padding(10.dp)
                        ) {
                            Text("“${req.testimony}”", color = TextSecondary, fontSize = 13.sp,
                                fontStyle = FontStyle.Italic, lineHeight = 18.sp)
                        }
                    }
                    if (!req.answered) {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallAction(if (faith) "🙏 I prayed" else "💪 I worked on it", PurplePrimary, Modifier.weight(1f)) { viewModel.prayForRequest(req.id) }
                            SmallAction(if (faith) "🙌 Answered" else "🏆 Achieved", GoldPrimary, Modifier.weight(1f)) { answeringId = req.id }
                            // Marked answered by mistake: back to the open list.
                            SmallAction("Undo", NeutralOverlay(0.3f)) { viewModel.unmarkPrayerAnswered(req.id) }
                            SmallAction("✕", NeutralOverlay(0.3f)) { viewModel.deletePrayerRequest(req.id) }
                        }
                        // A tap made today by mistake can be taken back.
                        if (req.timesPrayed > 0 && req.lastPrayedDay == com.holysteps.app.data.todayString())
                            Text("Undo last tap", color = TextMuted, fontSize = 12.sp,
                                modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).clickable { viewModel.undoPrayForRequest(req.id) }.padding(6.dp))
                    } else {
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SmallAction("📤 Share", GoldPrimary, Modifier.weight(1f)) {
                                val body = buildString {
                                    append(if (faith) "🙌 Prayer answered: ${req.text}" else "🏆 Goal achieved: ${req.text}")
                                    if (req.testimony.isNotBlank()) append("\n\n\"${req.testimony}\"")
                                    append("\n\n— shared from HolySteps")
                                }
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(body))
                                }
                                context.startActivity(Intent.createChooser(intent, com.holysteps.app.i18n.tr(if (faith) "Share this answered prayer" else "Share this win")))
                            }
                            SmallAction("✕", NeutralOverlay(0.3f)) { viewModel.deletePrayerRequest(req.id) }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAdd = true },
            containerColor = accentFill(PurplePrimary),
            modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp)
        ) { Text("＋", color = onAccent(PurplePrimary), fontSize = 26.sp) }
    }
}

@Composable
private fun MiniCounter(value: String, label: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, color = color.readable(), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun SmallAction(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.25f))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = color.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun AddPrayerDialog(faith: Boolean, onAdd: (String, String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var who by remember { mutableStateOf("") }
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.15f),
        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, cursorColor = PurpleLight
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(if (faith) "New prayer request" else "New intention", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(value = who, onValueChange = { who = it.take(40) }, singleLine = true,
                    label = { Text("For whom? (optional)", color = TextMuted) }, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = text, onValueChange = { text = it.take(300) }, minLines = 3,
                    label = { Text(if (faith) "What are you praying for?" else "What do you want to work toward?", color = TextMuted) }, colors = fieldColors,
                    modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(onClick = { onAdd(text, who) }, enabled = text.isNotBlank()) {
                Text("Add · +5", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

/** Captures the later life event tied to an answered prayer — the detail that
 *  turns a date stamp into a specific memory on the Prayer Answered Timeline. */
@Composable
internal fun AnsweredTestimonyDialog(faith: Boolean, prayerText: String, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var testimony by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(if (faith) "Prayer answered! 🙌" else "Intention achieved! 🏆", color = TextPrimary) },
        text = {
            Column {
                Text("“$prayerText”", color = TextMuted, fontSize = 13.sp, fontStyle = FontStyle.Italic, lineHeight = 18.sp)
                Spacer(Modifier.height(12.dp))
                Text("What happened? (optional, but worth keeping)", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = testimony, onValueChange = { testimony = it.take(200) }, minLines = 2,
                    placeholder = { Text(if (faith) "Got the job offer…" else "Walked every day for a month…", color = TextMuted, fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GoldPrimary, unfocusedBorderColor = NeutralOverlay(0.15f),
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(testimony) }) { Text(if (faith) "Mark answered · +25" else "Mark achieved · +25", color = GoldText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

// ══════════════════════════════════════════════════════════════════════════════
// VERSE MEMORY — reveal, self-test, master
// ══════════════════════════════════════════════════════════════════════════════

@Composable
fun VerseMemoryScreen(viewModel: AppViewModel, state: AppState, onBack: (() -> Unit)? = null) {
    var practicing by remember { mutableStateOf<MemoryVerse?>(null) }
    val mastered = state.memorizedVerses.size

    practicing?.let { v ->
        PracticeDialog(
            verse = v,
            onMastered = { viewModel.markVerseMemorized(v.id); practicing = null },
            onDismiss = { practicing = null }
        )
    }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp)) {
        item {
            Box(
                Modifier.fillMaxWidth()
                    .background(headerBrush(Brush.verticalGradient(listOf(Deep(0xFF3B1E08), BgDark))))
                    .padding(top = if (onBack != null) 4.dp else 48.dp, start = 20.dp, end = 20.dp, bottom = 20.dp)
            ) {
                Column {
                    onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it) }
                    Text("🧠 Verse Memory", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Spacer(Modifier.height(6.dp))
                    Text("Hide His Word in your heart", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Psalm 119:11", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(14.dp))
                    Text("$mastered of ${MEMORY_VERSES.size} mastered", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    ProgressBar(progress = mastered.toFloat() / MEMORY_VERSES.size, color = GoldPrimary, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        items(MEMORY_VERSES, key = { it.id }) { v ->
            val done = v.id in state.memorizedVerses
            val locked = v.premium && !state.user.canUse(Feature.VERSES_PREMIUM)
            Row(
                Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (done) GoldPrimary.copy(alpha = 0.1f) else BgSurface)
                    .border(1.dp, if (done) GoldPrimary.copy(alpha = 0.5f) else NeutralOverlay(0.08f), RoundedCornerShape(14.dp))
                    .then(if (locked) Modifier.lockedLook() else Modifier.clickable { practicing = v })
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(v.reference, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(if (locked) "Premium verse" else v.text, color = TextMuted, fontSize = 12.sp, maxLines = 2, lineHeight = 17.sp)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    when { done -> "✓"; locked -> Feature.VERSES_PREMIUM.lockLabel(); else -> "Practice" },
                    color = when { done -> GoldText; locked -> GoldText; else -> PurpleText },
                    fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun PracticeDialog(verse: MemoryVerse, onMastered: () -> Unit, onDismiss: () -> Unit) {
    // Each round hides more words; user taps to reveal and self-checks.
    var round by remember { mutableStateOf(0) }
    var revealed by remember { mutableStateOf(false) }
    val words = verse.text.split(" ")
    val hiddenEvery = when (round) { 0 -> 0; 1 -> 3; 2 -> 2; else -> 1 }
    val shown = words.mapIndexed { i, w ->
        if (revealed || hiddenEvery == 0 || i % hiddenEvery != 0) w else "_".repeat(w.length.coerceIn(2, 8))
    }.joinToString(" ")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(verse.reference, color = GoldText, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    when (round) { 0 -> "Read it slowly, out loud."; 1 -> "Fill in the missing words."; 2 -> "Half the words are gone."; else -> "Say the whole verse from memory." },
                    color = TextMuted, fontSize = 12.sp
                )
                Spacer(Modifier.height(10.dp))
                Text(shown, color = TextPrimary, fontSize = 17.sp, lineHeight = 26.sp)
                com.holysteps.app.ui.ShareQuoteLink(verse.text, verse.reference, asCard = true)
                if (round > 0 && !revealed) {
                    TextButton(onClick = { revealed = true }) { Text("Reveal answer", color = PurpleText) }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(4) { i ->
                        Box(Modifier.weight(1f).height(5.dp).clip(RoundedCornerShape(3.dp))
                            .background(if (i <= round) GoldPrimary else NeutralOverlay(0.1f)))
                    }
                }
            }
        },
        confirmButton = {
            if (round < 3) {
                TextButton(onClick = { round++; revealed = false }) { Text("Next round →", color = PurpleText, fontWeight = FontWeight.Bold) }
            } else {
                TextButton(onClick = onMastered) { Text("I know it! · +30", color = GoldText, fontWeight = FontWeight.Bold) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) } }
    )
}
