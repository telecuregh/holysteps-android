package com.holysteps.app.ui.screens

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import com.holysteps.app.R
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import androidx.compose.material.icons.outlined.*
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import com.holysteps.app.ui.theme.*
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    if (com.holysteps.app.BuildConfig.DEBUG && PREVIEW_DEC21_HOME) {
        HomeLayoutPreviewHost(state, onNavigate)
        return
    }
    val scrollState = rememberScrollState()
    val isMale = state.user.gender == UserGender.MALE
    val faith = state.user.contentMode.isFaith
    val name = state.user.name.ifBlank { if (!faith || state.user.gender == UserGender.UNSET) "Friend" else if (isMale) "Brother" else "Sister" }
    var showServiceRepairDialog by remember { mutableStateOf(false) }

    if (showServiceRepairDialog) {
        ServiceRepairDialog(
            onRepair = { text -> viewModel.repairStreakWithService(text); showServiceRepairDialog = false },
            onDismiss = { showServiceRepairDialog = false }
        )
    }

    val dayOfWeek = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val mensPhase = state.mensPhase
    val postMenopause = state.isPostMenopause()
    val pregnant = !isMale && state.user.cycleGoal == CycleGoal.PREGNANT
    val postpartum = !isMale && state.user.cycleGoal == CycleGoal.POSTPARTUM
    val vitality = vitalityFocusFor(dayOfWeek)
    // A blank or malformed due date must not crash Home: weekFromDue parses the date strictly.
    val pregnancyWeek = if (pregnant && state.pregnancyDue.length == 10) runCatching { CycleSigns.weekFromDue(state.pregnancyDue, todayString()) }.getOrNull() else null
    val phaseEmoji = when { isMale -> mensPhase.emoji; postMenopause -> vitality.emoji; pregnant -> "🤰"; postpartum -> "🍼"; else -> state.cyclePhase.emoji }
    val phaseLabel = when {
        isMale -> mensPhase.label
        postMenopause -> "${vitality.label} day"
        pregnant -> pregnancyWeek?.let { "Pregnancy week $it" } ?: "Pregnancy"
        postpartum -> "Postpartum recovery"
        else -> state.cyclePhase.label
    }
    val phaseColor = when {
        isMale -> Color(android.graphics.Color.parseColor(mensPhase.colorHex))
        postMenopause -> Color(0xFF14B8A6)
        else -> Color(android.graphics.Color.parseColor(state.cyclePhase.colorHex))
    }
    val wellnessRoute = when { isMale -> "mens_health"; postMenopause -> "vitality"; else -> "cycle" }

    val todayPlan = rememberCoachPlan(state)
    val sabbath = state.isSabbathToday()
    val stepTarget = state.todayStepTarget()
    val bodyRest = !sabbath && state.bodyAdjust().rest
    val pacingRest = !sabbath && (state.pacingMode || bodyRest) && stepTarget == 0

    val clock by produceState(System.currentTimeMillis()) { while (true) { kotlinx.coroutines.delay(60_000); value = System.currentTimeMillis() } }
    val forcedHour = com.holysteps.app.ui.theme.LocalSkyHour.current
    val nightNow = com.holysteps.app.data.Habits.windowOf(forcedHour?.toInt() ?: java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(clock), java.time.ZoneId.systemDefault()).hour) == com.holysteps.app.data.Habits.Window.NIGHT
    var showAllAtNight by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(nightNow) { if (!nightNow) showAllAtNight = false }
    if (nightNow && !showAllAtNight) {
        val stepGoalNow = if (stepTarget > 0) stepTarget else state.user.stepGoal
        val hs = state.health
        val sleepMin = hs?.sleep?.minutes?.takeIf { it > 0 }
        val ready = com.holysteps.app.health.HealthLogic.readiness(hs).first
        val dayStats = buildList {
            if (ready != com.holysteps.app.health.Readiness.UNKNOWN) add(NightStat("Readiness",
                if (ready == com.holysteps.app.health.Readiness.STEADY) "Steady" else "Easy",
                if (ready == com.holysteps.app.health.Readiness.STEADY) "like your usual" else "go gently tomorrow", null, "health_connect"))
            if (sleepMin != null) add(NightStat("Sleep", "${sleepMin / 60}h ${sleepMin % 60}m", "last night", (sleepMin / 480f).coerceIn(0f, 1f), "sleep"))
            // No zeros at night either: a gentle next step stands in for an empty count.
            if (state.todaySteps > 0) add(NightStat("Activity", "%,d".format(state.todaySteps), "of %,d steps".format(stepGoalNow),
                (state.todaySteps.toFloat() / stepGoalNow.coerceAtLeast(1)).coerceIn(0f, 1f), "walk"))
            else add(NightStat("Activity", "Rest", "a fresh walk tomorrow", null, "walk"))
            if (faith) add(if (state.prayerStreakDays > 0) NightStat("Faith", "${state.prayerStreakDays} ${if (state.prayerStreakDays == 1) "day" else "days"}", if (state.prayerDone.any { it }) "prayed today" else "not yet today",
                state.prayerDone.count { it } / 4f, "faith") else NightStat("Faith", "Tonight", "a short night prayer", null, "faith"))
            else add(NightStat("Mind", if (state.prayerDone.any { it }) "Done" else "Not yet", "today's practice", state.prayerDone.count { it } / 4f, "faith"))
            when {
                isMale -> add(NightStat("Men", phaseLabel, if (state.checkInDoneToday) "checked in today" else "check in tomorrow", null, wellnessRoute))
                postMenopause -> add(NightStat("Vitality", vitality.label, "today's focus", null, wellnessRoute))
                pregnant -> add(NightStat("Pregnancy", pregnancyWeek?.let { "Week $it" } ?: "Set due date", "pregnancy-safe plan", pregnancyWeek?.div(40f), wellnessRoute))
                postpartum -> add(NightStat("Postpartum", "Recovery", if (state.checkInDoneToday) "checked in today" else "a gentle check-in", null, wellnessRoute))
                state.hasCycleData() -> add(NightStat("Cycle", "Day ${state.currentCycleDay}", phaseLabel,
                    (state.currentCycleDay.toFloat() / state.user.cycleLength.coerceAtLeast(1)).coerceIn(0f, 1f), wellnessRoute))
                state.tracksCycle() -> add(NightStat("Cycle", "Set up", "add your last period", null, wellnessRoute))
            }
            hs?.restingHr?.let { hr -> add(NightStat("Heart rate", "$hr", hs.restingHrBaseline?.let { b -> "bpm · usual $b" } ?: "bpm resting", null, "health_connect")) }
        }
        NightHome(name = name, now = clock, stats = dayStats, shortNightMin = sleepMin?.takeIf { it < 6 * 60 }, onNavigate = onNavigate, onShowAll = { showAllAtNight = true })
        return
    }

    val level = levelFor(state.user.lifetimePoints, state.user.contentMode)
    val nextLevel = nextLevelFor(state.user.lifetimePoints, state.user.contentMode)
    val effectiveStepGoal = (if (stepTarget > 0) stepTarget else state.user.stepGoal).coerceAtLeast(1)
    val stepProgress = (state.todaySteps.toFloat() / effectiveStepGoal).coerceIn(0f, 1f)
    val faithProgress = (state.prayerDone.count { it } / 4f).coerceIn(0f, 1f)
    val mindProgress = ((if (state.todayCheckIn != null || state.checkInDoneToday) 0.5f else 0f) +
        (if (state.journaledToday) 0.5f else 0f)).coerceIn(0f, 1f)
    // Real values only: the 4th ring is vitality (after menopause), the daily check-in (men) or the cycle.
    val vitalityProgress = remember(state.coachLog, postMenopause) {
        if (!postMenopause) 0f else {
            val today = todayString()
            val fromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            val week = vitalityWeek(state.coachLog, (fromMonday downTo 0).map { shiftDate(today, -it) })
            listOf(
                week.strengthDays / VITALITY_STRENGTH_TARGET.toFloat(),
                week.balanceSessions / VITALITY_BALANCE_TARGET.toFloat(),
                week.activeMinutes / VITALITY_ACTIVE_MINUTES_TARGET.toFloat()
            ).map { it.coerceIn(0f, 1f) }.average().toFloat()
        }
    }
    val cycleProgress = when {
        postMenopause -> vitalityProgress
        isMale -> if (state.checkInDoneToday) 1f else 0f
        state.user.lastPeriodStart.isBlank() -> 0f
        else -> (state.currentCycleDay.toFloat() / state.user.cycleLength.coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    // ── Living Home: what each part says comes from this person's own day (rules and tests: data/LivingHome.kt) ──
    val livingCtx = androidx.compose.ui.platform.LocalContext.current
    val today = todayString()
    val yesterday = shiftDate(today, -1)
    val nowHour = forcedHour?.toInt() ?: java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(clock), java.time.ZoneId.systemDefault()).hour
    val wear = state.wearForInsights()
    val learned = rememberAnalysis(state, withFindings = true)
    val openDays = rememberOpenDays()
    val perfectYesterday = remember(today) { yesterday in LivingHomeStore.perfectDays(livingCtx) }
    LaunchedEffect(state.perfectDayToday, today) { if (state.perfectDayToday) LivingHomeStore.notePerfectDay(livingCtx, today) }
    val checkIn = state.todayCheckIn
    val heavyToday = checkIn != null && (checkIn.mood in 1..2 || (faith && checkIn.peace in 1..2))
    val shortNightNow = (wear?.sleep?.minutes ?: Int.MAX_VALUE) < 6 * 60
    val periodDayNow = !isMale && state.hasCycleData() && !state.user.cycleGoal.pausesPredictions && state.currentCycleDay in 1..state.user.periodLength
    val stepsWithToday = state.stepHistory + (today to state.todaySteps)
    val prayKeys = setOf("open:faith", "open:prayer_list")
    val livingSteps = LivingHome.steps(LivingHome.StepsInput(
        today = today, faith = faith, male = isMale,
        prayedToday = state.prayerDone.any { it }, prayerStreak = state.prayerStreakDays,
        usualPrayMinute = learned?.routines?.firstOrNull { it.key in prayKeys }?.minute,
        devotionalDays = LivingHome.daysIn(openDays["open:devotional"].orEmpty() + (if (state.devotionalReadToday) setOf(today) else emptySet()), today),
        bibleDays = LivingHome.daysIn(openDays["open:bible"].orEmpty() + (if (state.bibleReadToday) setOf(today) else emptySet()), today),
        journalDays = LivingHome.daysIn(state.journalEntries.map { it.dateKey }.toSet(), today),
        devotionalDay = state.devotionalDay, devotionalReadToday = state.devotionalReadToday,
        bibleReadToday = state.bibleReadToday, bibleLast = state.bibleLast, journaledToday = state.journaledToday,
        steps = state.todaySteps, stepsYesterday = state.stepHistory[yesterday], stepGoal = state.user.stepGoal, stepTarget = stepTarget,
        walkStreak = state.walkStreakDays, sabbath = sabbath, bodyRest = bodyRest, pacingMode = state.pacingMode,
        shortNight = shortNightNow, lowEnergy = checkIn?.energy?.let { it in 1..2 } == true, periodDay = periodDayNow,
        programDay = LivingHome.programDay(state.programDone, state.programDates, today),
        wellnessDone = state.todayCheckIn != null || (if (isMale) state.checkInDoneToday else (state.symptomsToday.isNotEmpty() || state.journaledToday)),
        checkIn = checkIn, yesterdayCheckIn = state.checkIns.lastOrNull { it.date == yesterday },
    ))
    val heroLine = LivingHome.heroLine(LivingHome.Today(
        today = today, hour = nowHour, faith = faith, male = isMale,
        sleepMin = wear?.sleep?.minutes, restingHr = wear?.restingHr, restingHrUsual = wear?.restingHrBaseline,
        checkIn = checkIn, bodyRest = bodyRest || pacingRest, sabbath = sabbath, perfectDayYesterday = perfectYesterday,
        prayerStreak = state.prayerStreakDays, walkStreak = state.walkStreakDays,
        stepsYesterday = state.stepHistory[yesterday], stepGoal = state.user.stepGoal,
        leverFindingId = learned?.findings?.firstOrNull { it.lever && LivingHome.patternLine(it.id, faith) != null }?.id,
        cycleDay = if (!isMale && state.hasCycleData() && !state.user.cycleGoal.pausesPredictions) state.currentCycleDay else null,
        cycleLength = state.user.cycleLength, periodLength = state.user.periodLength,
        mensPhase = if (isMale) mensPhase else null,
        doneCount = livingSteps.count { it.done }, stepsToday = state.todaySteps,
    ))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        val lightPage = IsLightTheme
        AgeGroupHomeCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        // The rich looks (Harmony Dark navy, Harmony Light ivory): richer rows, satin gold, navy shades on the photo.
        val richDarkPage = RichDark
        val richLook = RichLook
        var showWaiting by remember { mutableStateOf(false) }
        // Today's plan items not done yet, for the bell.
        val checkInWaiting = !(state.todayCheckIn != null ||
            (if (isMale) state.checkInDoneToday else (state.symptomsToday.isNotEmpty() || state.journaledToday)))
        val waiting = buildList {
            if (!state.prayerDone.any { it }) add(Triple(if (faith) "Pray" else "Practice", if (faith) "Start with a short prayer" else "Start with a morning intention", "faith"))
            if (faith && !state.devotionalReadToday && !devotionalPlanFinished(state.devotionalDay, activeDevotionalPlan(state.activeDevotionalPlanId, state.user.gender).days.size))
                add(Triple("Devotional", "Day ${state.devotionalDay} of your plan", "devotional"))
            if (!faith && !state.journaledToday) add(Triple("Journal", "A minute with today's prompt", "journal"))
            if (stepTarget > 0 && state.todaySteps < stepTarget) add(Triple("Walk",
                if (state.todaySteps > 0) "%,d of %,d steps".format(state.todaySteps, stepTarget) else "Your first walk starts here", "walk"))
            if (checkInWaiting) add(Triple("Check in", "10 seconds: mood, energy, peace", "checkin"))
        }
        if (showWaiting) AlertDialog(
            onDismissRequest = { showWaiting = false },
            containerColor = if (richLook) SolidSurface else if (IsLightTheme) Color(0xFFFBF7F5) else Color(0xFF191322),
            title = { Text(if (waiting.isEmpty()) "All caught up" else "Waiting for you today", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (waiting.isEmpty()) Text("Everything on today's plan is done. Well done.", color = TextMuted, fontSize = 14.sp)
                    waiting.forEach { (title, sub, route) ->
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .clickable { showWaiting = false; onNavigate(route) }.padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            com.holysteps.app.ui.components.EmojiLineIcon("", route = route, tint = GoldText, size = 20.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Text(sub, color = TextMuted, fontSize = 12.sp)
                            }
                            Text("›", color = TextMuted, fontSize = 20.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showWaiting = false }) { Text("Close", color = PurpleText) } },
            dismissButton = { TextButton(onClick = { showWaiting = false; onNavigate("profile") }) { Text("Reminder times", color = TextMuted) } }
        )
        // ── Hero: photo, halo, logo, search, and the HolySteps mark (three linked rings) ──
        Box(Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(fitnessArt(state)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alignment = Alignment.CenterEnd,
                modifier = Modifier
                    .matchParentSize()
                    // Fade the photo out at the bottom into whatever page background the theme has.
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            Brush.verticalGradient(0f to Color.Black, 0.5f to Color.Black, 1f to Color.Transparent),
                            blendMode = BlendMode.DstIn
                        )
                    }
            )
            // Preserve readable text over either profile portrait.
            // Rich Dark: the photo fades into the page.
            val topShade = if (richDarkPage) Color(0xFF05080F).copy(alpha = 0.55f) else Color.Black.copy(alpha = 0.5f)
            val bottomShade = if (richDarkPage) Color(0xFF111612).copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.25f)
            Canvas(Modifier.matchParentSize()) {
                if (lightPage) drawRect(Brush.horizontalGradient(listOf(Color(0xDCFFFFFF), Color(0x88FFFFFF), Color.Transparent)))
                else drawRect(Brush.horizontalGradient(listOf(Color(0xC2000000), Color(0x6E000000), Color.Transparent)))
                if (!lightPage) drawRect(Brush.verticalGradient(0f to topShade, 0.28f to Color.Transparent))
                else drawRect(Brush.verticalGradient(0f to Color.White.copy(alpha = 0.45f), 0.25f to Color.Transparent))
                if (!lightPage) drawRect(Brush.verticalGradient(0.55f to Color.Transparent, 1f to bottomShade))
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = if (state.signatureLook) 290.dp else 318.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Keep the wordmark and the four actions intact. Wrap the group that doesn't fit.
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 20.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(Modifier.heightIn(min = 38.dp).padding(end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (state.signatureLook) {
                            Image(painterResource(R.mipmap.ic_launcher_fg), null, Modifier.size(28.dp).scale(1.48f))
                        } else HolyStepsMark(Modifier.size(22.dp))
                        Spacer(Modifier.width(6.dp))
                        if (state.signatureLook) Text("HolySteps", color = Color.White, fontSize = 18.sp, maxLines = 1, softWrap = false,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif, fontWeight = FontWeight.SemiBold)
                        else Text("HolySteps", color = if (IsLightTheme) Color(0xFF3A3135) else Color.White.copy(alpha = 0.88f), fontSize = 17.sp,
                            fontWeight = FontWeight.Light, maxLines = 1, softWrap = false)
                    }
                    // Search and the theme switch (glass circles, so the photo shows through).
                    // Solid enough to read over any part of the photo (bright sky included).
                    val ink = if (lightPage) Color(0xFF3A3135) else Color.White
                    val chip = if (lightPage) Color.White.copy(alpha = 0.82f) else if (richDarkPage) Color(0xFF1C251E).copy(alpha = 0.86f) else Color(0xFF140C18).copy(alpha = 0.55f)
                    val chipEdge = if (lightPage) Color(0xFF3A3135).copy(alpha = 0.18f) else if (richDarkPage) Color(0xFF2E3543) else Color.White.copy(alpha = 0.35f)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(chip)
                                .border(1.dp, chipEdge, CircleShape)
                                .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("Search") }
                                .clickable { onNavigate("search") },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Outlined.Search, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp)) }

                        // Scan a QR code: invites, links, anything. Links are shown before they open.
                        var scanning by remember { mutableStateOf(false) }
                        var scanned by remember { mutableStateOf<String?>(null) }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(chip)
                                .border(1.dp, chipEdge, CircleShape)
                                .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("Scan a QR code") }
                                .clickable { scanning = true },
                            contentAlignment = Alignment.Center
                        ) { Icon(Icons.Outlined.QrCodeScanner, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp)) }
                        if (scanning) com.holysteps.app.ui.components.QrScannerDialog(
                            onResult = { scanning = false; scanned = it.trim() }, onDismiss = { scanning = false },
                            hint = "Point your camera at a QR code", normalize = false)
                        scanned?.let { code ->
                            ScannedCodeDialog(code, onDismiss = { scanned = null }, onNavigate = onNavigate,
                                onRedeem = { viewModel.redeemLicenseCode(it); scanned = null })
                        }

                        val themes = listOf(ThemeMode.DARK, ThemeMode.SEA, ThemeMode.CANVAS_DARK, ThemeMode.CANVAS_LIGHT)
                        val nextTheme = themes[(themes.indexOf(state.themeMode) + 1) % themes.size]
                        val nextThemeIcon = when (nextTheme) {
                            ThemeMode.DARK, ThemeMode.NAVY, ThemeMode.BRONZE, ThemeMode.GOLD -> Icons.Outlined.DarkMode
                            ThemeMode.LIGHT, ThemeMode.PEARL, ThemeMode.CANVAS_LIGHT -> Icons.Outlined.LightMode
                            ThemeMode.SEA -> Icons.Outlined.Water
                            ThemeMode.CANVAS_DARK -> Icons.Outlined.Contrast
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(chip)
                                .border(1.dp, chipEdge, CircleShape)
                                .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("Switch theme") }
                                .clickable { viewModel.setThemeMode(nextTheme) },
                            contentAlignment = Alignment.Center
                        ) { Icon(nextThemeIcon, contentDescription = null, tint = ink, modifier = Modifier.size(18.dp)) }

                        // The bell: what's still waiting today (gold dot while anything is), each a tap away.
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(chip)
                                .border(1.dp, chipEdge, CircleShape)
                                .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("Waiting for you today") }
                                .clickable { showWaiting = true },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Outlined.NotificationsNone, contentDescription = null, tint = ink, modifier = Modifier.size(20.dp))
                            if (waiting.isNotEmpty()) Box(
                                Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 8.dp).size(8.dp).satinGold(CircleShape)
                            )
                        }

                    }
                }
                if (state.signatureLook) {
                    Column(
                        Modifier.padding(start = 20.dp, top = 22.dp, end = 42.dp, bottom = 24.dp).widthIn(max = 390.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        SignatureGreeting(getGreeting(name), name)
                        Text(heroLine, color = Color.White, fontSize = 15.sp, lineHeight = 20.sp)
                        if (sabbath || bodyRest || stepTarget <= 0 || shortNightNow || heavyToday || (checkIn?.energy ?: 5) <= 2 || nowHour !in 5..19) {
                            SignatureButton("Check in") { viewModel.openCheckIn() }
                        } else if (!TeenMode.isTeen && state.user.canUse(Feature.WALK_PLUS) && state.coachLog.none { it.date == today }) {
                            TrainingStudioEntry(state, onNavigate, header = { open ->
                                SignatureButton("Daily coach", open)
                            }) { viewModel.showPaywall(PaywallReason.WALK_PLUS) }
                        } else {
                            SignatureButton("Start a walk") { onNavigate("walk_live") }
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 10.dp)
                    ) {
                        // In the white theme the greeting sits on a soft white pill, so it reads over any part of the photo.
                        Text(
                            text = getGreeting(name),
                            color = if (lightPage) Color(0xFF2E2529) else Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp,
                            fontWeight = if (lightPage) FontWeight.SemiBold else FontWeight.Normal,
                            letterSpacing = 0.4.sp,
                            modifier = if (lightPage) Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.85f))
                                .padding(horizontal = 14.dp, vertical = 4.dp) else Modifier
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            // Living Home: one plain line about today (care, a win, a pattern, the cycle or the day's progress).
                            text = heroLine,
                            color = if (IsLightTheme) Color(0xFF3A3135) else Color.White.copy(alpha = 0.92f),
                            // Always one line: longer lines are set a little smaller.
                            fontSize = if (heroLine.length > 38) 15.sp else if (heroLine.length > 32) 16.5.sp else 18.sp,
                            fontWeight = FontWeight.Light,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            lineHeight = 24.sp
                        )
                        // The week at a glance (steps against the goal, days they prayed or listened), in place of the old tagline.
                        HomeWeekChart(state, faith, onOpen = { onNavigate("weekly_report") })
                    }
                }
            }
        }
        val layout = homeBlocks(faith)
        EditHomeButton(faith)
        var moreToday by androidx.compose.runtime.saveable.rememberSaveable(today) { mutableStateOf(false) }
        val planItems = livingSteps.map { PlanItem(it.emoji, it.title, it.subtitle, it.done, it.route) }
        val doneCount = planItems.count { it.done }
        val trained = state.coachLog.any { it.date == today }
        val gentle = sabbath || bodyRest || shortNightNow || heavyToday || (checkIn?.energy ?: 5) <= 2
        val minute = nowHour * 60 + java.time.Instant.ofEpochMilli(clock).atZone(java.time.ZoneId.systemDefault()).minute
        val nearby = learned?.routines.orEmpty().filter { kotlin.math.abs(it.minute - minute) <= 60 }
            .sortedBy { kotlin.math.abs(it.minute - minute) }.map { it.key }
        val availableNow = livingSteps.filter { !it.done && (it.kind != LivingHome.StepKind.MOVE ||
            (!gentle && !trained && nowHour in 5..20)) }
        val habit = if (gentle) null else nearby.firstNotNullOfOrNull { key ->
            availableNow.firstOrNull { step -> key == "open:" + step.route.substringBefore('/') ||
                (step.route == "walk" && key == "move:walk") }
        }
        val priority = when {
            gentle -> listOf(3,1,0)
            nowHour < 11 -> listOf(0,2,1,3)
            nowHour < 17 -> listOf(2,3,1,0)
            else -> listOf(3,1,0,2)
        }
        val next = habit ?: priority.mapNotNull { livingSteps.getOrNull(it) }.firstOrNull { it in availableNow }
        val highlights = planItems.filter { it.done }.map { it.title }.toMutableList()
        if (trained && "Workout" !in highlights) highlights.add("Workout")

        val verseSection: @Composable () -> Unit = {
            // What today needs (a heavy start, a tired day, a hard body day, period days, the Sabbath, a win), chosen
            // once a day and kept all day; null is the normal rotation, shown without a reason line.
            val (verseNeed, chosenVerse) = remember(today) {
                LivingHomeStore.verseToday(livingCtx, today)?.let { (ref, needName) ->
                    val need = LivingHome.Need.values().firstOrNull { it.name == needName }
                    need to (if (need == null) null else LivingHome.verseByRef(ref))
                } ?: run {
                    val need = LivingHome.verseNeed(
                        heavy = heavyToday, shortNight = shortNightNow,
                        takeItEasy = com.holysteps.app.health.HealthLogic.readiness(wear).first == com.holysteps.app.health.Readiness.TAKE_IT_EASY,
                        flareOrPain = state.bodyToday(today)?.let { it.flare || it.pain >= 4 } == true,
                        periodDay = periodDayNow, sabbath = sabbath,
                        winYesterday = perfectYesterday || state.prayerStreakDays in LivingHome.MILESTONES,   // not walking-streak milestones (P2)
                    )
                    val v = if (need != null && faith) LivingHome.verseFor(need, todayEpochDay().toLong()) else null
                    LivingHomeStore.keepVerse(livingCtx, today, need, v?.reference.orEmpty())
                    need to v
                }
            }
            if (faith) {
                val verse = chosenVerse ?: state.dailyVerse
                SectionHeader("Today's Verse")
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (verseNeed != null && chosenVerse != null) {
                        Text(verseNeed.faithReason, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("\"${verse.text}\"", color = TextPrimary, fontSize = 15.sp, lineHeight = 24.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("— ${verse.reference}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            com.holysteps.app.ui.ShareQuoteLink(verse.text, verse.reference, asCard = true)
                            Text("Memorize →", color = GoldText, fontSize = 12.sp, modifier = Modifier.clickable { onNavigate("verses") })
                        }
                    }
                }
            } else {
                val fitted = remember(today, verseNeed) { LivingHome.reflectionFor(verseNeed, todayEpochDay().toLong()) }
                val rotation = remember { reflectionOfTheDay() }
                val reflection = fitted ?: rotation
                SectionHeader("Today's Reflection")
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (verseNeed != null && fitted != null) {
                        Text(verseNeed.reason, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(6.dp))
                    }
                    Text("\"${reflection.thought}\"", color = TextPrimary, fontSize = 15.sp, lineHeight = 24.sp, fontStyle = FontStyle.Italic)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(reflection.theme, color = GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Read more →", color = GoldText, fontSize = 12.sp, modifier = Modifier.clickable { onNavigate("faith") })
                    }
                }
            }
        }
        val dailyPlan: @Composable () -> Unit = {
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Your day so far", color = GoldText,
                            fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(if (highlights.isEmpty()) "Start at your own pace." else "Completed · " + highlights.joinToString(" · "),
                            color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                    }
                    StatRing(progress = doneCount / planItems.size.toFloat(), size = 48.dp, color = GoldPrimary,
                        value = "$doneCount/${planItems.size}", label = "", strokeWidth = 6f)
                }
                Text("%,d steps".format(state.todaySteps) +
                    if (sabbath || bodyRest || stepTarget <= 0) " · Rest day" else " / %,d".format(stepTarget),
                    color = GoldText, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                if (!moreToday && next != null) {
                    Text(when {
                        gentle -> "Take it easy"
                        nowHour < 12 -> "This morning"
                        nowHour < 17 -> "This afternoon"
                        else -> "This evening"
                    }, color = GoldText, fontSize = 12.sp)
                }
                planItems.filter { moreToday || it.route == next?.route }.forEach { item ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .then(
                                // Rich: navy (or warm sand) rows; a done row is rich emerald (soft green in Light).
                                if (richLook) Modifier.richRow(RoundedCornerShape(14.dp), lightPage, item.done)
                                else Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(if (item.done) HarmonyRingBody.copy(alpha = 0.14f) else NeutralOverlay(0.04f))
                            )
                            .clickable { if (item.route == "checkin") viewModel.openCheckIn() else onNavigate(item.route) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(26.dp).clip(CircleShape)
                                .then(
                                    when {
                                        richLook && item.done -> Modifier.drawBehind { drawRichCheck(lightPage) }
                                        richLook -> Modifier
                                            .background(if (lightPage) Color(0xFFEAE0CF) else Color(0xFF26304A))
                                            .border(1.dp, if (lightPage) Color(0xFFD2C3A8) else Color(0xFF3A4766), CircleShape)
                                        else -> Modifier
                                            .background(if (item.done) HarmonyGoldButton else NeutralOverlay(0.06f))
                                            .border(1.dp, if (item.done) HarmonyGoldEdge else NeutralOverlay(0.15f), CircleShape)
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            // A line icon for the step (gold), and a check once it's done.
                            if (item.done) Icon(Icons.Default.Check, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(15.dp))
                            else com.holysteps.app.ui.components.EmojiLineIcon(item.emoji, route = item.route,
                                tint = if (lightPage) Color(0xFF7F5C2B) else HarmonyPeachItalic, size = 15.dp)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(item.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.subtitle, color = if (richDarkPage && item.done) RichDoneSubtext else TextMuted, fontSize = 11.sp)
                        }
                        if (!item.done) Text("›", color = TextMuted, fontSize = 20.sp)
                    }
                }
            }
        }
        layout.forEach { block ->
            key(block) {
                when (block) {
                    HomeBlock.SHORTCUTS -> HomeShortcuts(state, onNavigate)
                    HomeBlock.VERSE -> verseSection()
                    HomeBlock.PLAN -> dailyPlan()
                    HomeBlock.WEEK -> HomeWeekStrip(faith, onNavigate, summary = LivingHome.weekLine(faith, state.activeDays, stepsWithToday, today))
                    HomeBlock.RINGS -> HomeHarmonyRings(state, isMale, onNavigate)
                    HomeBlock.SEASON -> SeasonHomeCard(state = state, onOpen = onNavigate)
                    else -> GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                        .fillMaxWidth().clickable(role = Role.Button) {
                            if (block == HomeBlock.CHECK_IN) viewModel.openCheckIn()
                            else block.route?.let(onNavigate)
                        }) {
                        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(block.title, modifier = Modifier.weight(1f), color = TextPrimary, fontWeight = FontWeight.SemiBold)
                            Icon(Icons.Default.KeyboardArrowRight, contentDescription = null, tint = GoldText)
                        }
                    }
                }
            }
        }

        StepTrackingNotice(state, onNavigate, Modifier.padding(horizontal = 20.dp, vertical = 4.dp))

        // ── Home, the same as the iPhone (HomeView.swift): only what this person does. Right now, what they usually do
        //    about now, today's four steps, their own shortcuts and today's verse. Everything else lives on the tabs. ──
        UpdateBanner(onOpen = { onNavigate("app_update") }, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            if (AppIntegrity.tampered) {
                Text(AppIntegrity.MESSAGE, color = Color(0xFFFCA5A5), fontSize = 13.sp, lineHeight = 18.sp,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF7F1D1D).copy(alpha = 0.35f)).padding(12.dp))
            }
        val unit = state.user.distanceUnit
        val kmToday = state.todaySteps * STEP_LENGTH_KM
        val restingHr = state.health?.restingHr
        val journey = journeyById(state.activeJourneyId)
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = { moreToday = !moreToday }, modifier = Modifier.fillMaxWidth()) {
            Text(if (moreToday) "Show less" else "More for today", color = GoldText)
        }
        if (moreToday) {
            if (state.signatureLook) CalendarWeek(state,if (sabbath || bodyRest) 0 else stepTarget) { onNavigate("weekly_report") }
            if (state.signatureLook) WeeklyPatterns(state)
            OutcomeJourneyHomeCard(faith, onNavigate)
            if (state.signatureLook) SignatureSummary(state, if (sabbath || bodyRest) 0 else stepTarget, faith, onNavigate)
            TodayPlanCard(state, onNavigate, onSeePlans = { viewModel.showPaywall(it) })
            DailyTruthHomeCard(
                state = state,
                onOpen = { onNavigate("daily_truth") },
                onAction = { action ->
                    when (action) {
                        DailyTruth.Action.CHECK_IN -> viewModel.openCheckIn()
                        DailyTruth.Action.CALM -> onNavigate("calm_check")
                        DailyTruth.Action.WALK -> onNavigate("walk")
                        DailyTruth.Action.PRAY -> onNavigate("faith")
                        DailyTruth.Action.MORNING_LIGHT -> onNavigate("morning_light")
                        DailyTruth.Action.JOURNAL -> onNavigate("journal")
                    }
                }
            )
            // Home follows the day (HomeOrder): what fits this part of the day comes first, and as the day moves on the
            // cards move with it. A new person's first week always leads; the week and the help footer always end it.
            // At most three smart cards, the most useful first (HomeRanking); the feelings question always shows.
            val homeCtx = androidx.compose.ui.platform.LocalContext.current
            val homeUses by Habits.uses.collectAsState()
            val listenPlans by ListenPlanner.plans.collectAsState()
            val declarationPlans by DeclarationPlanner.plans.collectAsState()
            val cards = remember(homeUses, listenPlans, declarationPlans, state.user, state.journalEntries.size) { HomeRanking.pick(homeCtx, state, homeUses) }
            if (HomeRanking.Card.WEEK_RECAP in cards) WeekRecapCard(state, homeUses, onSeePlans = { viewModel.showPaywall() })
            if (HomeRanking.Card.FIRST_WEEK in cards) FirstWeekCard(state, wellnessRoute, onNavigate)
            // Dec 15 to Jan 31: "Your Year with God" is ready (the same window as iPhone; never in a child's space).
            if (YearReview.showOnHome(todayString(), com.holysteps.app.data.KidsMode.active)) {
                YearReviewHomeCard(state) { onNavigate("year_review") }
                Spacer(Modifier.height(8.dp))
            }
            val homeHour = forcedHour?.toInt() ?: java.time.LocalTime.ofInstant(java.time.Instant.ofEpochMilli(clock), java.time.ZoneId.systemDefault()).hour
            val rightNowSection: @Composable () -> Unit = {
                if (HomeRanking.Card.RIGHT_NOW in cards) RightNowCard(state, onNavigate)
            }
            val feelingSection: @Composable () -> Unit = {
                FeelingCard(state, onNavigate)
            }
            val suggestionsSection: @Composable () -> Unit = {
                if (HomeRanking.Card.REFLECTION in cards) SermonReflectionCard(state, onSaveJournal = { viewModel.saveJournalEntry(it) }, onNavigate = onNavigate)
                if (HomeRanking.Card.SESSION in cards) RhythmSessionCard(state, onNavigate)
                if (HomeBlock.SEASON !in layout && HomeRanking.Card.SEASON in cards) SeasonHomeCard(state = state, onOpen = onNavigate)
                // What HolySteps has learned about this person: their usual things for now, and what their days show.
                if (HomeRanking.Card.FOR_YOU in cards) HomeForYou(state, onNavigate, onCheckIn = { viewModel.openCheckIn() }, modifier = Modifier.padding(vertical = 6.dp))
            }
            val ringsSection: @Composable () -> Unit = {
                HomeHarmonyRings(state, isMale, onNavigate)
                if (state.user.contentMode.isFaith && SeasonWalks.current(todayString(), state.user.faithTradition == FaithTradition.ORTHODOX) != null) Spacer(Modifier.height(16.dp))
            }
            val shortcutsSection: @Composable () -> Unit = {
                // The six things this person uses most, learned on this phone (their onboarding picks until then).
                HomeShortcuts(state, onNavigate)
            }
            // A section with nothing to show today is left out, so it doesn't leave an empty gap between the cards.
            val suggestionCards = listOf(HomeRanking.Card.REFLECTION, HomeRanking.Card.SESSION, HomeRanking.Card.SEASON, HomeRanking.Card.FOR_YOU)
            HomeOrder.forHour(homeHour).filter { section ->
                when (section) {
                    HomeOrder.Section.SHORTCUTS, HomeOrder.Section.VERSE -> false
                    HomeOrder.Section.FEELING -> checkIn == null
                    HomeOrder.Section.RINGS -> HomeBlock.RINGS !in layout
                    HomeOrder.Section.STEPS -> false
                    HomeOrder.Section.RIGHT_NOW -> HomeRanking.Card.RIGHT_NOW in cards
                    HomeOrder.Section.SUGGESTIONS -> suggestionCards.any { it in cards }
                    else -> true
                }
            }.forEach { section ->
                key(section) {
                    when (section) {
                        HomeOrder.Section.VERSE -> verseSection()
                        HomeOrder.Section.STEPS -> Unit
                        HomeOrder.Section.RIGHT_NOW -> rightNowSection()
                        HomeOrder.Section.FEELING -> feelingSection()
                        HomeOrder.Section.SUGGESTIONS -> suggestionsSection()
                        HomeOrder.Section.RINGS -> ringsSection()
                        HomeOrder.Section.SHORTCUTS -> shortcutsSection()
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }


        // The iPhone Home ends here: the week and the help footer. Everything else lives in its own tab.
            // What this person's own days show (only with enough data; worked out on this phone).
            HomeInsights(state, onNavigate)
        }
            Spacer(Modifier.height(14.dp))

            HomeHelpFooter(onNavigate)
            Spacer(Modifier.height(16.dp))
        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun PulseWaveSpark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val mid = h * 0.55f
        val p = Path().apply {
            moveTo(0f, mid)
            lineTo(w * 0.22f, mid)
            lineTo(w * 0.34f, h * 0.15f)
            lineTo(w * 0.48f, h * 0.90f)
            lineTo(w * 0.62f, h * 0.25f)
            lineTo(w * 0.74f, mid)
            lineTo(w, mid)
        }
        drawPath(
            path = p,
            color = HarmonyPeachItalic.copy(alpha = 0.75f),
            style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

private data class PlanItem(val emoji: String, val title: String, val subtitle: String, val done: Boolean, val route: String)

@Composable
private fun ScoreBar(label: String, value: Int, color: Color) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextMuted, fontSize = 11.sp, modifier = Modifier.width(62.dp))
        ProgressBar(progress = value / 100f, color = color, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        Text("$value", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(24.dp), textAlign = TextAlign.End)
    }
}

private fun getGreeting(name: String): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning, $name"
        hour < 17 -> "Good afternoon, $name"
        else      -> "Good evening, $name"
    }
}

private fun formatSteps(steps: Int): String =
    if (steps >= 1000) "${steps / 1000}.${(steps % 1000) / 100}k" else steps.toString()

private fun getMensInsight(phase: MensPhase, faith: Boolean = true): String = when (phase) {
    MensPhase.PEAK  -> if (faith) "You're well rested: push your steps and lean into bold prayer today." else "You're well rested: push your steps and take on something bold today."
    MensPhase.BUILD -> "Great energy for consistency. Stack your habits and trust the compound effect."
    MensPhase.REST  -> "Recovery is not weakness. A quiet walk and reflection will restore you."
    MensPhase.RESET -> if (faith) "Full recovery, worship, and planning. The man who plans with God leads with wisdom."
                       else "Full recovery and planning. A calm reset now sets up a stronger week."
}

private fun getCycleInsight(state: AppState): String {
    val faith = state.user.contentMode.isFaith
    if (state.user.lastPeriodStart.isBlank()) return "Log your last period in the Cycle tab to unlock your phase, predictions and daily tips."
    return when (state.cyclePhase) {
        CyclePhase.MENSTRUAL  -> if (faith) "Rest and restore today. Gentle walks and prayer will carry you through." else "Rest and restore today. Gentle walks and calm breathing will carry you through."
        CyclePhase.FOLLICULAR -> "Your energy is rising — a great time to set new goals and push your steps higher."
        CyclePhase.OVULATION  -> if (faith) "Peak energy phase. Celebrate your strength and commit those extra steps to God." else "Peak energy phase. Celebrate your strength and go for those extra steps."
        CyclePhase.LUTEAL     -> if (faith) "Be gentle with yourself. Focus on consistency over intensity in your walk and prayer." else "Be gentle with yourself. Focus on consistency over intensity in your walks and routines."
    }
}

@Composable
private fun ServiceRepairDialog(onRepair: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Repair through service", color = TextPrimary) },
        text = {
            Column {
                Text(
                    "What act of service or generosity did you do? This saves your streak instead of spending a shield.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(140) },
                    placeholder = { Text("helped a neighbor, gave to someone in need…", color = TextMuted, fontSize = 12.sp) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = HarmonyGoldButton
                    )
                )
            }
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = { onRepair(text) }) {
                Text("Repair my streak", color = if (text.isNotBlank()) GreenText else TextMuted, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun RoutineCard(onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.holysteps.app.data.Habits.init(context) }
    val on by com.holysteps.app.data.Habits.enabled.collectAsState()
    val uses by com.holysteps.app.data.Habits.uses.collectAsState()
    val now by produceState(System.currentTimeMillis()) { while (true) { kotlinx.coroutines.delay(60_000); value = System.currentTimeMillis() } }
    if (!on) return
    val picks = remember(uses, now / 60_000) {
        com.holysteps.app.data.Habits.picksFor(uses, now).mapNotNull { (k, d) -> com.holysteps.app.data.Habits.describe(k, d) }
    }
    if (picks.isEmpty()) return
    val window = com.holysteps.app.data.Habits.windowOf(java.time.LocalTime.now().hour)
    SectionHeader(window.greeting)
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Text(
            "What you usually reach for this ${window.label}",
            color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp)
        )
        picks.forEach { p ->
            Row(
                Modifier.fillMaxWidth().clickable { onNavigate(p.route) }.padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.holysteps.app.ui.components.EmojiLineIcon(p.emoji, tint = GoldText, size = 18.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(p.subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1)
                }
                Text("›", color = TextMuted, fontSize = 20.sp)
            }
        }
    }
}

@Composable
private fun NightHome(name: String, now: Long, stats: List<NightStat>, shortNightMin: Int? = null, onNavigate: (String) -> Unit, onShowAll: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.holysteps.app.data.Habits.init(context) }
    val H = com.holysteps.app.data.Habits
    val learning by H.enabled.collectAsState()
    val uses by H.uses.collectAsState()
    val picks = remember(uses, now / 60_000, learning) {
        (if (learning) H.picksFor(uses, now, limit = 2).mapNotNull { (k, d) -> H.describe(k, d) } else emptyList())
            .ifEmpty { listOfNotNull(H.describe("route:sleep", 0)) }
    }
    val usual = remember(uses, picks) { picks.firstOrNull()?.let { H.usualNightMinute(uses, it.key, now) } }
    LaunchedEffect(Unit) { com.holysteps.app.data.NightSession.init(context) }
    val resume by com.holysteps.app.data.NightSession.resume.collectAsState()
    val forced = com.holysteps.app.ui.theme.LocalSkyHour.current
    val nowT = forced?.let { java.time.LocalTime.of(it.toInt() % 24, ((it % 1f) * 60).toInt()) } ?: java.time.LocalTime.now()
    val nowMin = nowT.hour * 60 + nowT.minute + if (nowT.hour < 5) 1440 else 0
    fun clockText(m: Int): String {
        val h24 = (m / 60) % 24; val mm = m % 60
        val h12 = if (h24 % 12 == 0) 12 else h24 % 12
        return "%d:%02d %s".format(h12, mm, if (h24 < 12) "AM" else "PM")
    }
    fun frac(m: Int) = ((m - 1260) / 480f).coerceIn(0f, 1f)
    val cream = TextPrimary
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
      Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(56.dp))
        Text("Good night, $name", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.fillMaxWidth())
        if (shortNightMin != null) Text(
            "Short night last night (${shortNightMin / 60}h ${shortNightMin % 60}m). An earlier night will help.",
            color = TextMuted, fontSize = 13.sp, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
        )
      }
        if (stats.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            NightTogetherPanel(stats, onNavigate)
        }
      Column(Modifier.padding(horizontal = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(4.dp))
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.BottomCenter) {
            // Keep scaled time and captions clear of the dial's fixed tick labels.
            val belowDial = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.2f
            val dialHeight = if (belowDial) 180.dp else 250.dp
            Canvas(Modifier.fillMaxWidth().height(dialHeight).align(Alignment.TopCenter)) {
                val stroke = 1.5.dp.toPx()
                val r = minOf(size.width * 0.44f, size.height - 60.dp.toPx())
                val c = Offset(size.width / 2, size.height - 20.dp.toPx())
                val tl = Offset(c.x - r, c.y - r)
                val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
                drawArc(cream.copy(alpha = 0.18f), 180f, 180f, false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                drawArc(HarmonyPeachItalic.copy(alpha = 0.65f), 180f, 180f * frac(nowMin), false, tl, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                fun at(f: Float): Offset {
                    val a = Math.toRadians((180.0 + 180.0 * f))
                    return Offset(c.x + r * Math.cos(a).toFloat(), c.y + r * Math.sin(a).toFloat())
                }
                usual?.let {
                    drawCircle(cream.copy(alpha = 0.8f), 5.dp.toPx(), at(frac(it)), style = Stroke(1.2.dp.toPx()))
                }
                val tickPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.argb(150, (cream.red * 255).toInt(), (cream.green * 255).toInt(), (cream.blue * 255).toInt())
                    textSize = 10.dp.toPx(); textAlign = android.graphics.Paint.Align.CENTER
                }
                listOf(0f to "9 PM", 0.25f to "11 PM", 0.5f to "1 AM", 0.75f to "3 AM", 1f to "5 AM").forEach { (f, label) ->
                    val a = Math.toRadians(180.0 + 180.0 * f)
                    val inner = Offset(c.x + (r - 5.dp.toPx()) * Math.cos(a).toFloat(), c.y + (r - 5.dp.toPx()) * Math.sin(a).toFloat())
                    val outer = Offset(c.x + (r + 5.dp.toPx()) * Math.cos(a).toFloat(), c.y + (r + 5.dp.toPx()) * Math.sin(a).toFloat())
                    drawLine(cream.copy(alpha = 0.35f), inner, outer, 1.dp.toPx())
                    val lx = c.x + (r + 20.dp.toPx()) * Math.cos(a).toFloat()
                    val ly = c.y + (r + 20.dp.toPx()) * Math.sin(a).toFloat() + 4.dp.toPx()
                    val half = tickPaint.measureText(label) / 2 + 2.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawText(label, lx.coerceIn(half, size.width - half), if (f == 0f || f == 1f) c.y + 16.dp.toPx() else ly, tickPaint)
                }
                val p = at(frac(nowMin))
                drawCircle(Brush.radialGradient(listOf(HarmonyPeachItalic.copy(alpha = 0.45f), Color.Transparent), center = p, radius = 18.dp.toPx()), 18.dp.toPx(), p)
                drawCircle(HarmonyPeachItalic, 4.dp.toPx(), p)
            }
            Column(Modifier.padding(top = if (belowDial) dialHeight + 8.dp else 0.dp, bottom = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(clockText(usual ?: nowMin), color = TextPrimary, fontSize = 40.sp, fontWeight = FontWeight.Light, letterSpacing = (-0.5).sp, textAlign = TextAlign.Center)
                Text(if (usual != null) "your usual wind-down" else "time to slow down", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                if (usual != null) Text("now ${clockText(nowMin)}", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
            }
        }
      }
      Column(Modifier.padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(30.dp))
        Text("Tonight", color = TextMuted, fontSize = 13.sp, letterSpacing = 0.6.sp, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(4.dp))
        resume?.let { r ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .satinGold(RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button) { com.holysteps.app.data.NightSession.arm(r); onNavigate("sanctuary/${r.journeyId}") }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Headphones, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Continue ${r.title}", color = HarmonyOnGold, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text("Pick up where you fell asleep", color = HarmonyOnGold, fontSize = 12.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text("Play", color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        picks.filter { resume == null || it.route != "sanctuary/${resume?.journeyId}" }.forEachIndexed { i, p ->
            val first = i == 0 && resume == null
            Row(
                Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    .then(if (first) Modifier.satinGold(RoundedCornerShape(28.dp)) else Modifier.clip(RoundedCornerShape(28.dp)).background(BgSurface))
                    .border(1.dp, if (first) Color.Transparent else HarmonyGoldEdge.copy(alpha = 0.28f), RoundedCornerShape(28.dp))
                    .clickable(role = Role.Button) { onNavigate(p.route) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                com.holysteps.app.ui.components.EmojiLineIcon(p.emoji, tint = if (first) HarmonyOnGold else GoldText, size = 20.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(p.title, color = if (first) HarmonyOnGold else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Text(p.subtitle, color = if (first) HarmonyOnGold else TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.width(8.dp))
                Text(if (first) "Begin" else "›", color = if (first) HarmonyOnGold else TextMuted, fontSize = if (first) 13.sp else 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onShowAll,
            modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().heightIn(min = 52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = BgSurface, contentColor = TextPrimary),
            border = BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f))
        ) {
            Text("Show everything", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text("›", fontSize = 20.sp)
        }
        Spacer(Modifier.height(100.dp))
      }
    }
}

private data class NightStat(val label: String, val value: String, val sub: String, val progress: Float?, val route: String)

@Composable
private fun NightStatCard(s: NightStat, onClick: () -> Unit) {
    Column(
        Modifier.width(104.dp)
            .clip(RoundedCornerShape(18.dp)).background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(s.label, color = TextMuted, fontSize = 11.sp, maxLines = 1)
        Text(s.value, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Light, maxLines = 1)
        Text(s.sub, color = TextSubtle, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(2.dp).clip(RoundedCornerShape(1.dp)).background(if (s.progress != null) NeutralOverlay(0.10f) else Color.Transparent)) {
            if (s.progress != null) Box(Modifier.fillMaxWidth(s.progress.coerceIn(0f, 1f)).fillMaxHeight().background(HarmonyPeachItalic))
        }
    }
}

@Composable
private fun MorningStretchCard(onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.holysteps.app.data.MorningStretch.init(context) }
    val on by com.holysteps.app.data.MorningStretch.enabled.collectAsState()
    val done by com.holysteps.app.data.MorningStretch.openedToday.collectAsState()
    val hour = com.holysteps.app.ui.theme.LocalSkyHour.current?.toInt() ?: java.time.LocalTime.now().hour
    if (!on || done || hour < com.holysteps.app.data.MorningStretch.FROM_HOUR || hour >= com.holysteps.app.data.MorningStretch.UNTIL_HOUR) return
    Spacer(Modifier.height(12.dp))
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .satinGold(RoundedCornerShape(24.dp))
            .clickable { onNavigate(com.holysteps.app.data.MorningStretch.ROUTE) }
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Outlined.WbTwilight, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("Wake-up stretch", color = HarmonyOnGold, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("3 easy minutes to start the day", color = HarmonyOnGold.copy(alpha = 0.7f), fontSize = 12.sp)
        }
        Text("Begin", color = HarmonyOnGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun FaithRhythmCard(state: AppState, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val people = remember(state.prayerRequests, todayString()) {
        com.holysteps.app.data.PrayerRotation.forToday(state.prayerRequests, java.time.LocalDate.now().toEpochDay())
    }
    if (people.isEmpty()) return
    Spacer(Modifier.height(12.dp))
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        if (people.isNotEmpty()) Row(
            Modifier.fillMaxWidth().clickable { onNavigate("prayer_list") }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HarmonyIconBadge(icon = Icons.Outlined.VolunteerActivism, tint = HarmonyPeachItalic, size = 34.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Pray today for", color = TextMuted, fontSize = 11.sp)
                Text(people.joinToString(" and ") { it.forWhom.ifBlank { it.text.take(32) } }, color = TextPrimary, fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text("›", color = TextMuted, fontSize = 20.sp)
        }
    }
}

@Composable
private fun CareCards(state: AppState, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(Unit) { com.holysteps.app.data.CareSignals.init(context); com.holysteps.app.data.Habits.init(context) }
    val uses by com.holysteps.app.data.Habits.uses.collectAsState()
    val dismissed by com.holysteps.app.data.CareSignals.parentDismissed.collectAsState()
    val pre = state.hasCycleData() && !state.user.cycleGoal.pausesPredictions &&
        com.holysteps.app.data.CareSignals.isPremenstrual(state.currentCycleDay, state.user.cycleLength)
    val prePicks = remember(pre, uses, state.periodStarts) {
        if (!pre) emptyList() else com.holysteps.app.data.CareSignals.premenstrualKeys(uses, state.periodStarts)
            .ifEmpty { com.holysteps.app.data.CareSignals.PREMENSTRUAL_DEFAULTS }
            .mapNotNull { com.holysteps.app.data.Habits.describe(it, 0) }
    }
    val lastCheck = state.postpartumChecks.maxOfOrNull { it.date }
    val parent = remember(state.activityLog, lastCheck, dismissed) {
        com.holysteps.app.data.CareSignals.offerParentCheck(state.activityLog, lastCheck, dismissed, System.currentTimeMillis())
    }
    if (prePicks.isEmpty() && !parent) return
    Spacer(Modifier.height(12.dp))
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        if (prePicks.isNotEmpty()) {
            Text("Before your period: what tends to help you", color = GoldText, fontSize = 12.sp,
                modifier = Modifier.padding(bottom = 6.dp))
            prePicks.forEach { p ->
                Row(Modifier.fillMaxWidth().clickable { onNavigate(p.route) }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    com.holysteps.app.ui.components.EmojiLineIcon(p.emoji, tint = GoldText, size = 18.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(p.subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1)
                    }
                    Text("›", color = TextMuted, fontSize = 20.sp)
                }
            }
        }
        if (parent) {
            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text("Nights have been busy lately", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("When you have a minute, a gentle check-in on how you're doing. Help is always one tap away there.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Check in", color = HarmonyOnGold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.satinGold(RoundedCornerShape(18.dp))
                            .clickable { onNavigate("new_parents") }.padding(horizontal = 14.dp, vertical = 8.dp))
                    Text("Not now", color = TextPrimary, fontSize = 12.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, HarmonyGoldEdge.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                            .clickable { com.holysteps.app.data.CareSignals.dismissParentCheck() }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
        }
    }
}

/** The HolySteps mark beside the name on Home: two S-shaped flames, pink→violet→blue and pink→green. */
@Composable
internal fun HolyStepsMark(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        fun flame(dx: Float, dy: Float) = androidx.compose.ui.graphics.Path().apply {
            fun x(v: Float) = (v + dx) * w
            fun y(v: Float) = (v + dy) * h
            moveTo(x(0.40f), y(0.10f))
            cubicTo(x(0.16f), y(0.22f), x(0.14f), y(0.40f), x(0.34f), y(0.54f))
            cubicTo(x(0.52f), y(0.66f), x(0.50f), y(0.80f), x(0.38f), y(0.94f))
            cubicTo(x(0.64f), y(0.82f), x(0.68f), y(0.62f), x(0.48f), y(0.47f))
            cubicTo(x(0.32f), y(0.36f), x(0.30f), y(0.22f), x(0.40f), y(0.10f))
            close()
        }
        val left = flame(-0.08f, 0.04f)
        val right = flame(0.16f, -0.04f)
        val leftBrush = Brush.verticalGradient(listOf(Color(0xFFEFA4B8), Color(0xFFB28BE0), Color(0xFF7FA8EC)), 0f, h)
        val rightBrush = Brush.verticalGradient(listOf(Color(0xFFF0A6B9), Color(0xFFD8A9C9), Color(0xFF8FD0A8)), 0f, h)
        // soft glow, then the flames
        drawPath(left, leftBrush, alpha = 0.25f, style = Stroke(width = w * 0.10f))
        drawPath(right, rightBrush, alpha = 0.25f, style = Stroke(width = w * 0.10f))
        drawPath(left, leftBrush)
        drawPath(right, rightBrush)
    }
}

/** The night header's day at a glance: one gold pulse line with a beat for each area (body, faith or mind, and
 *  cycle / vitality / wellness). Each beat rises as far as that area went today; the line draws itself in once.
 *  Ring or watch readings (sleep, readiness, resting heart rate) sit on a quiet line beneath. */
@Composable
private fun NightTogetherPanel(stats: List<NightStat>, onNavigate: (String) -> Unit) {
    val extraLabels = setOf("Readiness", "Sleep", "Heart rate")
    val main = stats.filter { it.label !in extraLabels }.take(3)
    val extra = stats.filter { it.label in extraLabels }
    if (main.isEmpty()) return
    val gold = HarmonyGoldButton
    val peak = HarmonyPeachItalic
    val reveal = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, androidx.compose.animation.core.tween(1400, easing = androidx.compose.animation.core.FastOutSlowInEasing)) }
    // An area with no progress to measure (a focus or season) still gets a gentle beat.
    val heights = main.map { (it.progress ?: 0.45f).coerceIn(0.08f, 1f) }

    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Box(Modifier.fillMaxWidth()) {
            val waveHeight = 64.dp
            Canvas(Modifier.fillMaxWidth().height(waveHeight)) {
                val w = size.width; val h = size.height
                val base = h * 0.66f
                val seg = w / main.size
                val path = Path().apply {
                    moveTo(0f, base)
                    heights.forEachIndexed { i, f ->
                        val cx = seg * i + seg / 2
                        val up = (base - 4.dp.toPx()) * f            // how high this beat reaches
                        val dip = (h - base - 4.dp.toPx()) * (0.35f + 0.65f * f)
                        lineTo(cx - 14.dp.toPx(), base)
                        lineTo(cx - 8.dp.toPx(), base - 6.dp.toPx() * f)
                        lineTo(cx - 3.dp.toPx(), base + 4.dp.toPx())
                        lineTo(cx, base - up)
                        lineTo(cx + 5.dp.toPx(), base + dip)
                        lineTo(cx + 10.dp.toPx(), base)
                    }
                    lineTo(w, base)
                }
                val measure = androidx.compose.ui.graphics.PathMeasure().apply { setPath(path, false) }
                val shown = Path()
                measure.getSegment(0f, measure.length * reveal.value, shown, true)
                drawPath(path, gold.copy(alpha = 0.10f), style = Stroke(1.dp.toPx()))
                drawPath(shown, gold, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
                // A soft light on each beat that is complete, once the line has reached it.
                heights.forEachIndexed { i, f ->
                    val cx = seg * i + seg / 2
                    if (f >= 0.999f && reveal.value >= (i + 0.6f) / main.size) {
                        val y = base - (base - 4.dp.toPx())
                        drawCircle(peak.copy(alpha = 0.25f), 6.dp.toPx(), Offset(cx, y))
                        drawCircle(peak, 2.5.dp.toPx(), Offset(cx, y))
                    }
                }
            }
            // One focus stop and tap target spans each beat and its visible text.
            Row(Modifier.fillMaxWidth()) {
                main.forEach { s ->
                    Column(
                        Modifier.weight(1f).clickable(role = Role.Button) { onNavigate(s.route) }
                            .padding(top = waveHeight, start = 2.dp, end = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(s.value, color = TextPrimary, fontSize = 13.sp, textAlign = TextAlign.Center)
                        Text(s.label, color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (extra.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                extra.forEach { s ->
                    val label = if (s.label == "Heart rate") "Resting" else s.label
                    val value = if (s.label == "Heart rate") "${s.value} bpm" else s.value
                    Row(Modifier.clip(RoundedCornerShape(8.dp)).clickable { onNavigate(s.route) }.padding(vertical = 2.dp)) {
                        Text("$label ", color = TextMuted, fontSize = 11.sp, maxLines = 1)
                        Text(value, color = TextPrimary, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}


/** "Genesis 1 is ready to read": shows only while a chapter opened by Walk through the Bible is waiting to be read. */
@Composable
private fun BibleWalkReadyCard(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    // Faith in Fitness "Fitness only": walking doesn't surface Bible chapters on Home (they wait in the Faith tab).
    if (!state.user.contentMode.isFaith || state.bibleWalkStart.isBlank() || state.fitnessFaith() == FitnessFaith.OFF) return
    val p = remember(state.bibleWalkStart, state.bibleWalkBank, state.bibleWalkBankedTo, state.bibleWalkRead, state.todaySteps, state.stepHistory) {
        viewModel.bibleWalkProgress(state)
    }
    if (p.waiting <= 0) return
    val next = p.read + 1
    val (book, ch) = com.holysteps.app.data.BibleWalk.chapter(next)
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clickable { onNavigate("bible?book=${android.net.Uri.encode(book.name)}&ch=$ch") },
        glow = HarmonyGoldButton, warm = true
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("WALK THROUGH THE BIBLE", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                Spacer(Modifier.height(4.dp))
                Text("${com.holysteps.app.data.BibleWalk.label(next)} is ready to read", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text(if (p.waiting > 1) "You walked into it · ${p.waiting} chapters waiting" else "You walked into it. It counts as read when you finish it.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text("Read", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.satinGold(RoundedCornerShape(12.dp)).padding(horizontal = 14.dp, vertical = 8.dp))
        }
    }
    Spacer(Modifier.height(14.dp))
}

/** What a QR code held: a link shows its full address before it opens; anything else can be copied. */
@Composable
private fun ScannedCodeDialog(code: String, onDismiss: () -> Unit, onNavigate: (String) -> Unit, onRedeem: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val uri = remember(code) { runCatching { android.net.Uri.parse(code) }.getOrNull()?.takeIf { it.scheme == "https" || it.scheme == "http" } }
    val ours = uri?.host?.lowercase()?.let { it == "holysteps.org" || it.endsWith(".holysteps.org") } == true
    val license = remember(code) { normalizeLicenseCode(code).takeIf { it.isNotBlank() } }
    if (license != null && !com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("HolySteps access code") },
            text = { Text("This app can’t redeem that code. Sign in to check your existing access.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close") } }
        )
        return
    }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (license != null) "HolySteps access code" else if (uri == null) "QR code" else if (ours) "HolySteps link" else "Open this link?") },
        text = {
            Column {
                if (license != null) {
                    Text("This code is for HolySteps access. Redeem it on this signed-in account to unlock Complete.", fontSize = 14.sp)
                } else Text(code, fontSize = 14.sp)
                if (uri != null && !ours) Text("Only open links you trust.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = {
                if (license != null) onRedeem(license)
                else if (uri != null) runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).setPackage(if (ours) context.packageName else null)) }
                    .onFailure { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri)) } }
                else (context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                    .setPrimaryClip(android.content.ClipData.newPlainText("QR code", code))
                onDismiss()
            }) { Text(if (license != null) "Redeem" else if (uri != null) "Open" else "Copy") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
