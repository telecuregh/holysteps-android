package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun WalkScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    SkyGlass { WalkScreenContent(viewModel, state, onNavigate) }
}

@Composable
private fun WalkScreenContent(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    val scrollState = rememberScrollState()
    val walkPlan = rememberCoachPlan(state)
    val sabbathToday = state.isSabbathToday()
    val dayTarget = state.todayStepTarget()
    val pacingRest = state.pacingMode && !sabbathToday && dayTarget == 0
    val ringGoal = if (dayTarget > 0) dayTarget else state.user.stepGoal
    val stepProgress = (state.todaySteps.toFloat() / ringGoal).coerceIn(0f, 1f)
    val distanceKm = state.todaySteps * state.walkBody.strideM / 1000.0
    val calories = WalkEnergy.stepsKcal(state.todaySteps, state.walkBody)
    var showManual by remember { mutableStateOf(false) }
    var showGoal by remember { mutableStateOf(false) }

    if (showManual) {
        ManualWalkDialog(
            onLog = { mins -> viewModel.logManualWalk(mins); showManual = false },
            onDismiss = { showManual = false }
        )
    }
    // The same Daily Step Goal dialog as Profile → Goals, so Train has the iPhone's "Step goal" tile too.
    if (showGoal) {
        NumberEditDialog(
            title = "Daily Step Goal", current = state.user.stepGoal, range = 1000..30000, step = 500, suffix = "steps",
            onConfirm = { viewModel.updateStepGoal(it); showGoal = false },
            onDismiss = { showGoal = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        var tab by rememberSaveable { mutableIntStateOf(0) }
        if (state.signatureLook) {
            val detail = if (com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL)
                "Every step strengthens body and spirit" else "Every step counts"
            val streakCaption = if (state.walkStreakDays > 0) "${state.walkStreakDays}-day goal streak" else null
            if (tab < 2) {
                TrainingStudioEntry(state, onNavigate, header = { open ->
                    SignatureHeader(com.holysteps.app.R.drawable.prem_strength, "Fitness", detail, onNavigate, "My training", streakCaption, open)
                }) { viewModel.showPaywall(PaywallReason.WALK_PLUS) }
            } else {
                SignatureHeader(com.holysteps.app.R.drawable.prem_strength, "Fitness", detail, onNavigate, caption=streakCaption)
            }
        } else {
            com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_fitness)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 44.dp, start = 20.dp, end = 20.dp, bottom = 14.dp)
            ) {
                Column {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            HarmonyIconBadge(icon = Icons.Outlined.DirectionsRun, tint = HarmonyRingBody, size = 30.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("YOUR BODY & ACTIVITY", color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, letterSpacing = 0.6.sp)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            // No "0-day streak": until there is one, a welcome to start it.
                            Text(if (state.walkStreakDays > 0) "${state.walkStreakDays}-day goal streak" else "Start a streak today",
                                color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            Spacer(Modifier.width(4.dp))
                            // Same search button as Home: opens the app-wide feature search.
                            com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") })
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Wellness & Progress", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Normal)
                    HarmonyItalicAccent(
                        text = "Your steps, walks, sleep and how rested you are",
                        fontSize = 17,
                        textAlign = TextAlign.Start
                    )
                }
            }
        }
        LaunchedEffect(SubTabRequest.fitness) { SubTabRequest.fitness?.let { tab = it; SubTabRequest.fitness = null } }
        SubTabs(listOf("Today", "Train", "Progress", "Together"), tab, { tab = it }, accent = GoldPrimary)
        if (!state.signatureLook && !TeenMode.isTeen && tab < 2) TrainingStudioEntry(state, onNavigate) { viewModel.showPaywall(PaywallReason.WALK_PLUS) }
        if (tab == 1) OutdoorForecast()
        var scrolledTab by rememberSaveable { mutableIntStateOf(tab) }
        LaunchedEffect(tab) { if (tab != scrolledTab) { scrolledTab = tab; scrollState.scrollTo(0) } }
        Spacer(Modifier.height(16.dp))

        val faithMode = LocalContentMode.current.isFaith
        // Faith in Fitness: faith tools, wording and cards here only at Full; Light and Fitness only get the neutral twins.
        val fitFaith = com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL
        val canMap = state.user.canUse(Feature.PRAYER_WALK_MAP)
        val activeMin = remember(state.walkRecords, state.coachLog) { state.weekActiveMinutesAll(todayString()) }
        val activeCount = state.challenges.count { it.status == com.holysteps.app.data.ChallengeStatus.ACTIVE }
        val week = lastSevenDays(state)
        val weekTotal = week.sumOf { it.second }
        val goalDays = week.count { it.second >= state.user.stepGoal }

        when (tab) {
        0 -> {
            if (state.signatureLook) SignatureTrainingWeek(state)
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    state.walkComeback?.let { cb ->
                        val by = StreakComeback.dayLabel(cb.deadline)
                        Text(
                            if (cb.done == 0) "Win back your ${cb.lost}-day streak: hit your goal ${StreakComeback.DAYS_TO_RETURN} days in a row, starting ${if (cb.deadline == todayString()) "today" else "by $by"}"
                            else "${cb.left} more goal day${if (cb.left == 1) "" else "s"} in a row wins back your ${cb.lost}-day streak · by $by",
                            color = GoldText, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                    }
                    StatRing(
                        progress = stepProgress, size = 168.dp, color = GoldPrimary,
                        // Before the first step: a welcome, not a zero.
                        value = if (state.todaySteps > 0) "%,d".format(state.todaySteps) else "Ready",
                        label = if (state.todaySteps > 0) "steps today" else "for your first steps", strokeWidth = 14f
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            sabbathToday -> if (fitFaith) "Sabbath rest: no step goal today" else "Rest day: no step goal today"
                            pacingRest -> "Pacing rest day: no step goal today"
                            state.pacingMode -> "Pacing budget today: %,d steps (full goal %,d)".format(dayTarget, state.user.stepGoal)
                            dayTarget < state.user.stepGoal -> "Goal today: %,d steps (a gentler day; usually %,d)".format(dayTarget, state.user.stepGoal)
                            else -> "Goal: %,d steps".format(state.user.stepGoal)
                        },
                        color = TextMuted, fontSize = 13.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        when {
                            pacingRest -> "Rest is the plan today. Your streak is safe."
                            state.pacingMode && state.todaySteps > ringGoal * 1.1 -> "Over today's budget. Time to rest."
                            stepProgress >= 1f -> if (state.pacingMode) "Budget reached. Rest now to protect tomorrow. +20 pts" else "Goal reached! +20 pts earned"
                            sabbathToday -> "Walk only if it refreshes you. Your streak is resting too."
                            stepProgress >= 0.75f -> "So close — %,d more steps to your goal".format(ringGoal - state.todaySteps)
                            else -> "%,d steps to your goal · +20 pts when you hit it".format(ringGoal - state.todaySteps)
                        },
                        color = GoldText,
                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    // A goal from her own last week (StepGoalAdvice), with "7,000 is enough" framing.
                    if (!state.pacingMode) StepGoalAdvice.advise(state.stepHistory, com.holysteps.app.data.todayString(), state.user.stepGoal)?.let { a ->
                        Spacer(Modifier.height(10.dp))
                        Text(a.line, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center)
                        androidx.compose.material3.TextButton(onClick = { viewModel.updateStepGoal(a.suggested) }) {
                            Text("Use %,d as my goal".format(a.suggested), color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            if (state.todaySteps > 0) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Teen Mode shows no calories (teen-13plus.md §4A): minutes, steps and distance only.
                    if (!com.holysteps.app.data.TeenMode.isTeen) StatCard(Icons.Outlined.LocalFireDepartment, "$calories", "kcal", Modifier.weight(1f))
                    StatCard(Icons.Outlined.Place, state.user.distanceUnit.valueText(distanceKm, 2), state.user.distanceUnit.short, Modifier.weight(1f))
                    StatCard(Icons.Outlined.Timer, estimateMinutes(state.todaySteps), "walking", Modifier.weight(1f))
                }

                Text(
                    "Calories are the total your body used while walking, including what it burns at rest.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth()
                )
            } else {
                // No wall of zeros before the first step: one welcoming line in place of three empty tiles.
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.DirectionsWalk, contentDescription = null, tint = GoldText, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Your first walk starts here", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("Distance, time and calories show up as you move.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
            if (!state.walkBody.isSet || (state.walkBody.heightCm !in 100..230 && !state.walkBody.hasLearnedStep)) {
                Text(
                    "Calories and distance are for an average adult. Add your weight and height under Start a Walk to get your own.",
                    color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp).fillMaxWidth()
                        .clickable(onClickLabel = "Start a walk") { onNavigate("walk_live") }
                )
            }

            if (!state.hasStepSensor) {
                Spacer(Modifier.height(12.dp))
                InsightBubble(
                    text = "This phone can't count steps on its own. Use \"Log a Walk\" under Train to add your walks manually.",
                    accentColor = HarmonyPeachItalic
                )
            } else if (!state.stepPermissionGranted) {
                Spacer(Modifier.height(12.dp))
                StepPermissionCard()
            }

            Spacer(Modifier.height(14.dp))

            GlassCard(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Start a walk") { onNavigate("walk_live") }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HarmonyIconBadge(icon = Icons.Outlined.DirectionsWalk, tint = HarmonyRingBody, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Start a Walk", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Spacer(Modifier.height(3.dp))
                        Text("Live map, pace coaching, warm-up and cool-down. Outdoor or indoor. Earn up to +40 pts.",
                            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    GoldPlayBadge(icon = Icons.Default.PlayArrow, size = 38.dp)
                }
            }

            // Treadmill: its own card so it is seen without hunting (Bluetooth, Wi-Fi, from an app, or typed in).
            Spacer(Modifier.height(10.dp))
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClickLabel = "Open Treadmill") { onNavigate("treadmill") }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    HarmonyIconBadge(icon = Icons.Outlined.Speed, tint = HarmonyRingBody, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Treadmill", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                        Spacer(Modifier.height(3.dp))
                        Text("Connect by Bluetooth, Wi-Fi or an app, or enter it yourself.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("›", color = GoldText, fontSize = 26.sp)
                }
            }

            Spacer(Modifier.height(14.dp))
            // Step milestones with the research behind them (teens: their own, with no health figures).
            StepMilestoneLadder(state, onNavigate, Modifier.padding(horizontal = 20.dp))

            Spacer(Modifier.height(8.dp))
            // Insights from her own last week and nights (only with enough data; worked out on this phone).
            FitnessInsights(state, onNavigate)
            Spacer(Modifier.height(8.dp))
            if (state.pacingMode) {
                PacingCard(
                    state,
                    onLog = { pain, fatigue -> viewModel.logPacingDay(pain, fatigue) },
                    onRest = { viewModel.setPacingRest(it) },
                    onTurnOff = { viewModel.setPacingMode(false) }
                )
                Spacer(Modifier.height(12.dp))
            }
            DailyCoachCard(state = state, onNavigate = onNavigate, onCheckIn = { viewModel.openCheckIn() })
            Spacer(Modifier.height(18.dp))
            SectionHeader("For the walk")
            ComfortCard(
                ComfortWords.word(ComfortWords.forFitness(walkPlan.zone, sabbathToday, state.wearForInsights()), todayEpochDay()),
                fitFaith, modifier = Modifier.padding(horizontal = 20.dp)
            )
            // Worship music is faith content: only at Faith in Fitness = Full (Light and Fitness only get none on this tab).
            if (fitFaith) {
                Spacer(Modifier.height(12.dp))
                MusicForMoment(com.holysteps.app.audio.MusicPhase.WALKING, null, onDark = false, onMore = { onNavigate("music") }, full = state.user.canUse(com.holysteps.app.data.Feature.HYMNS), modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
        1 -> {
            ProgramsEntryCard(state, onNavigate, inFitness = true)
            Spacer(Modifier.height(12.dp))
            ToolSection("Train", listOf(
                ToolItem(Icons.Default.Map, HarmonyRingFaith, PrayerWords.featureName(fitFaith),
                    if (fitFaith) "Pray for each place you pass" else "A kind thought for each place you pass",
                    // Below Full the plan's neutral name, as on the walk's own kindness-walk switch (no "Faith plan" here).
                    null, locked = if (canMap) null else Feature.PRAYER_WALK_MAP.lockLabel(faithMode && fitFaith), lockedFor = Feature.PRAYER_WALK_MAP) {
                    onNavigate("walk_live?venue=outdoor&prayer=1")
                },
                ToolItem(Icons.Default.CameraAlt, HarmonyPeachItalic, "Form Coach", "Squats, push-ups, lunges and more, checked on-device",
                    null, locked = if (state.user.canUse(Feature.FORM_COACH)) null else Feature.FORM_COACH.lockLabel(faithMode), lockedFor = Feature.FORM_COACH) { onNavigate("form_coach") },
                ToolItem(Icons.Default.SportsGymnastics, HarmonyRingBody, "Workouts",
                    "${libraryRoutines(null, state.user.gender, state.user.lifeStage, fitFaith, state.pregnancyWeekOrNull()).size} guided sessions with a coach's voice") { onNavigate("coach") },
                ToolItem(Icons.Default.FitnessCenter, HarmonyRingBody, "Strength log", "Sets, reps, weight and your bests") { onNavigate("strength_log") },
                ToolItem(Icons.Outlined.Speed, HarmonyRingBody, "Treadmill", "Connect by Bluetooth, Wi-Fi or an app") { onNavigate("treadmill") },
                ToolItem(Icons.Default.Add, HarmonyRingMind, "Log a Walk", "Walked without your phone? Add it") { showManual = true },
                ToolItem(Icons.Default.Psychology, HarmonyRingFaith, "Adaptive Coach", "Sleep and stress shape today's plan") { onNavigate("adaptive_coach") },
                ToolItem(Icons.Default.Bolt, HarmonyPeachItalic, "Body energy", "How ready your body is today") { onNavigate("body") },
                ToolItem(Icons.Default.TrackChanges, HarmonyRingBody, "Step goal", "%,d steps a day".format(state.user.stepGoal)) { showGoal = true },
                // Same list, in the same order, as the iPhone's Train section. The music library is worship songs, so it
                // shows here only at Faith in Fitness = Full (it stays in the Faith tab for everyone in Faith mode).
                if (fitFaith) ToolItem(Icons.Default.MusicNote, HarmonyPeachItalic, "Walking music", "Gospel songs to walk with") { onNavigate("music") } else null
            ).filterNotNull())
            // A walk added by hand by mistake (or twice) can be taken back today.
            state.manualWalksToday.lastOrNull()?.let { steps ->
                Spacer(Modifier.height(12.dp))
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Walk added by hand: %,d steps".format(steps), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.undoManualWalk() }) { Text("Undo", color = GoldText, fontWeight = FontWeight.SemiBold) }
                }
            }
            if (!state.pacingMode) {
                Spacer(Modifier.height(12.dp))
                PacingInviteCard(onTurnOn = { viewModel.setPacingMode(true) })
            } else {
                Spacer(Modifier.height(12.dp))
                GlassCard(
                    modifier = Modifier
                        .padding(horizontal = 20.dp)
                        .fillMaxWidth()
                        .clickable { tab = 0 }
                ) {
                    Text(
                        "Pacing is on. Your budget, morning check and off switch are on Today ›",
                        color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        2 -> {
            WalkDateStrip(state) { id -> onNavigate("walk_summary/$id") }
            Spacer(Modifier.height(14.dp))
            ToolSection("Your data", listOf(
                ToolItem(Icons.Default.BarChart, HarmonyRingBody, "Statistics", "$activeMin of $WEEKLY_ACTIVE_TARGET_MIN active min this week") { onNavigate("walk_stats") },
                ToolItem(Icons.Default.Watch, HarmonyPeachItalic, "Wearables", "Health Connect, heart rate and sleep") { onNavigate("health_connect") },
                ToolItem(Icons.Default.Settings, HarmonyRingMind, "Auto tracking", "How walks are noticed on their own") { onNavigate("walk_tracking") }
            ))
            Spacer(Modifier.height(10.dp))
            SectionHeader("This Week")
            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatCard(Icons.Outlined.DirectionsWalk, "%,d".format(weekTotal), "steps", Modifier.weight(1f))
                StatCard(Icons.Outlined.TrackChanges, "$goalDays/7", "goal days", Modifier.weight(1f))
                StatCard(Icons.Outlined.TrendingUp, "%,d".format(if (week.isEmpty()) 0 else weekTotal / 7), "daily avg", Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            WeeklyBars(week = week, goal = state.user.stepGoal)
            Spacer(Modifier.height(18.dp))
            InsightBubble(text = getWalkInsight(state, goalDays), accentColor = HarmonyRingBody)
        }
        else -> {
            ToolSection("Together", listOf(
                ToolItem(Icons.Default.EmojiEvents, HarmonyPeachItalic, "Leagues", "Weekly step cohort, promotion and relegation") { onNavigate("leagues") },
                ToolItem(Icons.Default.Groups, HarmonyRingBody, "Habit Circles",
                    if (fitFaith) "Move and pray with friends" else "Move and grow with friends") { SubTabRequest.circlesFromFitness = true; onNavigate("habit_circles") },
                ToolItem(Icons.Default.Flag, HarmonyRingCycle, "Commitments",
                    if (activeCount > 0) "$activeCount pledge${if (activeCount == 1) "" else "s"} in progress" else "Pledge an amount, hit your goal",
                    null, locked = if (state.user.canUse(Feature.REAL_STAKES)) null else Feature.REAL_STAKES.lockLabel(faithMode), lockedFor = Feature.REAL_STAKES) { onNavigate("challenges") }
            ))
        }
        }
        Spacer(Modifier.height(100.dp))
    }
}

@Composable
internal fun AdaptiveCoachCard(viewModel: AppViewModel, state: AppState) {
    androidx.compose.runtime.LaunchedEffect(state.sleepQualityToday, state.namedStressors, state.user.canUse(Feature.ADAPTIVE_COACH)) {
        viewModel.refreshAdaptiveCoachNote(force = true)
    }
    var stressorText by remember { mutableStateOf("") }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    var previousId by remember { mutableStateOf<String?>(null) }
    var savedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(state.namedStressors) {
        val latest = state.namedStressors.lastOrNull()
        if (previousId != null && latest != null && latest.id != previousId && latest.text == stressorText.trim()) {
            savedId = latest.id
            previousId = null
            stressorText = ""
        }
    }

    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            HarmonyIconBadge(icon = Icons.Outlined.Explore, tint = HarmonyPeachItalic, size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text("Your Coach", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            if (state.user.canUse(Feature.ADAPTIVE_COACH)) {
                Spacer(Modifier.width(8.dp))
                Text("Deep plan", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (state.coachNoteLoading && state.coachNoteMessage.isNotBlank()) {
                Spacer(Modifier.width(8.dp))
                CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 2.dp, color = GoldText)
            }
        }
        Spacer(Modifier.height(10.dp))
        if (state.coachNoteLoading && state.coachNoteMessage.isBlank()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = GoldText)
                Spacer(Modifier.width(10.dp))
                Text(if (state.coachNoteMessage.isBlank()) "Reading today's signals…" else "Updating today's plan with what you told me…", color = TextMuted, fontSize = 13.sp)
            }
        } else {
            Text(
                state.coachNoteMessage.ifBlank { "Tap below to tell your coach what's on your mind, or just check back after your first log today." },
                color = if (state.coachNoteLoading) TextMuted else TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
            )
        }

        if (!state.user.canUse(Feature.ADAPTIVE_COACH)) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                    .background(HarmonyGoldButton.copy(alpha = 0.16f))
                    .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .clickable { viewModel.showPaywall(PaywallReason.ADAPTIVE_COACH) }
                    .padding(10.dp)
            ) {
                Text("Tell coach requires Fitness. View plans →",
                    color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("How did you sleep?", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("poor" to "Poor", "okay" to "Okay", "great" to "Great").forEach { (key, label) ->
                val isSel = state.sleepQualityToday == key
                Box(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (isSel) HarmonyGoldButton.copy(alpha = 0.22f) else NeutralOverlay(0.04f))
                        .border(1.dp, if (isSel) HarmonyGoldEdge.copy(alpha = 0.55f) else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                        .clickable { viewModel.logSleepQuality(key) }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) { Text(label, color = if (isSel) GoldText else TextSecondary, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal) }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("What's weighing on you today?", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = stressorText,
                enabled = state.user.canUse(Feature.ADAPTIVE_COACH),
                onValueChange = { stressorText = it.take(140) },
                placeholder = { Text("exam next week, new job stress…", color = TextMuted, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = androidx.compose.ui.text.TextStyle(color = TextPrimary, fontSize = 13.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                    focusedBorderColor = HarmonyGoldButton, unfocusedBorderColor = NeutralOverlay(0.15f)
                )
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                enabled = state.user.canUse(Feature.ADAPTIVE_COACH) && stressorText.isNotBlank(),
                onClick = {
                    focus.clearFocus()
                    if (state.user.canUse(Feature.ADAPTIVE_COACH)) {
                        previousId = state.namedStressors.lastOrNull()?.id.orEmpty()
                        viewModel.addStressor(stressorText)
                    }
                }
            ) {
                Text(
                    if (state.user.canUse(Feature.ADAPTIVE_COACH)) "Tell coach" else "Tell coach  " + Feature.ADAPTIVE_COACH.lockLabel(),
                    color = if (state.user.canUse(Feature.ADAPTIVE_COACH) && stressorText.isNotBlank()) GoldText else TextMuted,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp
                )
            }
        }

        if (state.user.canUse(Feature.ADAPTIVE_COACH) && state.namedStressors.any { it.id == savedId }) {
            Text("Added to today’s plan", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(state.coachNoteMessage, color = TextPrimary, fontSize = 13.sp)
        }
        if (state.namedStressors.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            state.namedStressors.takeLast(3).reversed().forEach { stressor ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.04f))
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(stressor.text, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Text("✕", color = TextMuted, fontSize = 12.sp,
                        modifier = Modifier.clickable { viewModel.removeStressor(stressor.id) }.padding(start = 8.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("Remove") })
                }
            }
        }
    }
}

@Composable
private fun StepPermissionCard() {
    val context = LocalContext.current
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clickable {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HarmonyIconBadge(icon = Icons.Outlined.DirectionsWalk, tint = HarmonyPeachItalic, size = 36.dp)
            Column(Modifier.weight(1f)) {
                Text("Step counting is off", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Allow \"Physical activity\" for HolySteps so your steps are counted, even with the phone in your pocket. Tap to open settings. Until then, use \"Log a walk\" below.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    }
}

@Composable
fun JourneyTrack(journey: BibleJourney, km: Double) {
    val progress = (km / journey.distanceKm).toFloat().coerceIn(0f, 1f)
    Column {
        Box(Modifier.fillMaxWidth().height(22.dp), contentAlignment = Alignment.CenterStart) {
            ProgressBar(progress = progress, color = HarmonyRingBody, modifier = Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                journey.stops.forEach { stop ->
                    val reached = km >= stop.atKm
                    Box(
                        Modifier.size(14.dp).clip(RoundedCornerShape(7.dp))
                            .background(if (reached) HarmonyGoldButton else Color(0xFF241B30))
                            .border(2.dp, if (reached) HarmonyPeachItalic else NeutralOverlay(0.2f), RoundedCornerShape(7.dp))
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(journey.stops.first().name, color = TextMuted, fontSize = 11.sp)
            Text(journey.stops.last().name, color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun StatCard(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String, unit: String, modifier: Modifier = Modifier) {
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // One accent: a gold line icon, the number in plain text.
            Icon(icon, contentDescription = null, tint = GoldText, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(4.dp))
            Text(value, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                style = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum"))
            Text(unit, color = TextMuted, fontSize = 11.sp)
        }
    }
}

private fun lastSevenDays(state: AppState): List<Pair<String, Int>> {
    val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val lbl = SimpleDateFormat("EEE", Locale.getDefault())
    return (6 downTo 0).map { ago ->
        val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -ago) }
        val key = ymd.format(c.time)
        (if (ago == 0) "Today" else lbl.format(c.time)) to (state.stepHistory[key] ?: 0)
    }
}

@Composable
private fun WeeklyBars(week: List<Pair<String, Int>>, goal: Int) {
    // The same steps as before, drawn as the insight charts are: rounded bars, today in gold, a dashed goal line.
    val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val days = (week.size - 1 downTo 0).map { ago -> ymd.format(Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -ago) }.time) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        com.holysteps.app.ui.components.StepBarsChart(days, week.map { it.second }, goal, Modifier.fillMaxWidth())
    }
}

@Composable
private fun ManualWalkDialog(onLog: (Int) -> Unit, onDismiss: () -> Unit) {
    var minutes by remember { mutableStateOf(20) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Log a walk", color = TextPrimary) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("$minutes min", color = GoldText, fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
                Text("≈ %,d steps".format(minutes * 100), color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                // Church step totals are named only at Faith in Fitness = Full.
                val fullFaith = com.holysteps.app.data.LocalFitnessFaith.current == com.holysteps.app.data.FitnessFaith.FULL
                Text(if (fullFaith) "Added to your own day, goal and streak. Steps you add by hand don't count in leagues, group missions or church totals."
                    else "Added to your own day, goal and streak. Steps you add by hand don't count in leagues or group missions.",
                    color = TextSubtle, fontSize = 12.sp, lineHeight = 16.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                Slider(
                    value = minutes.toFloat(),
                    onValueChange = { minutes = it.toInt() },
                    valueRange = 5f..120f,
                    colors = SliderDefaults.colors(thumbColor = HarmonyGoldButton, activeTrackColor = HarmonyGoldButton)
                )
            }
        },
        confirmButton = { TextButton(onClick = { onLog(minutes) }) { Text("Add walk", color = GoldText, fontWeight = FontWeight.SemiBold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

private fun estimateMinutes(steps: Int): String {
    val minutes = (steps / 100).coerceAtLeast(0)
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "$minutes min"
}

private fun getWalkInsight(state: AppState, goalDays: Int): String {
    val pct = (state.todaySteps.toFloat() / state.user.stepGoal * 100).toInt()
    return when {
        pct >= 100 -> "You've crushed your goal today!"
        goalDays >= 5 -> "$goalDays goal days this week — that's real discipline. Keep showing up."
        pct >= 50 -> "Halfway there! A 15-minute walk after a meal is an easy way to finish."
        else -> "Start with just 10 minutes. Short walks add up fast."
    }
}
