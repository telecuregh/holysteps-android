package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.data.*
import com.holysteps.app.ui.art.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════════
// Cycle-Synced Coach: Home card, Coach screen, guided routine player
// ═══════════════════════════════════════════════════════════════════════════════

internal val EnergyZone.color: Color get() = Color(android.graphics.Color.parseColor(colorHex))

/** The illustrated scene + person for a routine (people do the kind of movement planned). */
internal fun sceneFor(routine: GuidedRoutine, zone: EnergyZone): Pair<SceneKind, ScenePeople> = when (routine.kind) {
    MoveKind.HIIT, MoveKind.CARDIO -> SceneKind.MEADOW to ScenePeople.RUNNER
    MoveKind.STRENGTH -> SceneKind.DAY to ScenePeople.LIFTER
    MoveKind.WALK -> (if (zone.rank >= EnergyZone.STEADY.rank) SceneKind.DAY else SceneKind.DUSK) to ScenePeople.WALKER
    MoveKind.CORE, MoveKind.YOGA, MoveKind.MOBILITY, MoveKind.BALANCE ->
        (if (zone == EnergyZone.LOW) SceneKind.DUSK else SceneKind.DAWN) to ScenePeople.YOGA
    MoveKind.RESTORE -> SceneKind.NIGHT to ScenePeople.SITTER
}

/** The routine the user picked today (gentler / stronger swap), or the plan's default. */
private fun chosenRoutine(plan: DailyCoachPlan, choiceId: String?, faith: Boolean): GuidedRoutine =
    choiceId?.let { routineById(it, faith) } ?: plan.routine

private fun doneToday(state: AppState, routineId: String) =
    state.coachLog.any { it.date == todayString() && it.routineId == routineId }

@Composable
internal fun rememberCoachPlan(state: AppState): DailyCoachPlan =
    remember(
        state.checkIns, state.coachLog, state.symptomsToday, state.cyclePhase, state.currentCycleDay,
        state.user.gender, state.user.lifeStage, state.user.lastPeriodStart, state.user.contentMode, state.user.fitnessFaith, todayString(),
        state.health, state.user.sabbathDay, state.user.planEnds, state.planClock,
        state.user.birthYear, state.user.cycleGoal, state.pregnancyDue
    ) { buildDailyCoachPlan(coachInputFrom(state)) }

/** Today's finished session, if any — shown instead of the plan once you've moved. */
internal fun todaysSession(state: AppState): Pair<GuidedRoutine, CoachSession>? =
    state.coachLog.lastOrNull { it.date == todayString() }?.let { s -> routineById(s.routineId, fitnessFaithFull(state))?.let { it to s } }

/** Starts a routine: built-in walks hand off to the walk screens, everything else to the player. */
internal fun routineRoute(r: GuidedRoutine): String = r.externalRoute ?: "coach_routine/${r.id}"

// ── Home card ─────────────────────────────────────────────────────────────────

@Composable
fun DailyCoachCard(state: AppState, onNavigate: (String) -> Unit, onCheckIn: () -> Unit) {
    val plan = rememberCoachPlan(state)
    val doneToday = todaysSession(state)
    val routine = doneToday?.first ?: plan.routine
    val done = doneToday != null
    val (scene, people) = sceneFor(routine, plan.zone)
    val journey = remember(plan.journeyId) { sanctuaryJourneyById(plan.journeyId) }
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BgSurface)
            .border(1.dp, plan.zone.color.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .clickable { onNavigate("coach") }
    ) {
        Box(Modifier.fillMaxWidth().height(150.dp)) {
            SceneArt(scene, Modifier.fillMaxSize(), people = if (state.user.gender != com.holysteps.app.data.UserGender.UNSET) people else ScenePeople.NONE,
                style = figureStyleFor(state.user.gender, state.user.lifeStage), peopleAt = 0.80f)
            SceneScrim(0.6f)
            Column(Modifier.align(Alignment.BottomStart).padding(14.dp).fillMaxWidth(0.66f)) {
                ZoneChip(plan.zone)
                Spacer(Modifier.height(6.dp))
                Text("Your coach for today", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Text(plan.rhythmLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
        }
        Column(Modifier.padding(14.dp)) {
            if (plan.needsCheckIn) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PurplePrimary.copy(alpha = 0.15f))
                        .clickable { onCheckIn() }.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(if (state.checkInDoneToday) "You logged your energy. Add mood and sleep (10 sec) so I can tune today"
                        else "Check in (10 sec) so I can tune today to how you feel", color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("›", color = PurpleText, fontSize = 18.sp)
                }
                Spacer(Modifier.height(10.dp))
            }
            CoachRow(
                emoji = if (done) "✅" else routine.kind.emoji,
                title = routine.title,
                subtitle = if (done) "Done today · ${doneToday!!.second.minutes} min — nice work" else "${routine.minutes} min · ${routine.kind.label}",
                action = if (done) null else "Start",
                onClick = { onNavigate(if (done) "coach" else routineRoute(routine)) }
            )
            CoachRow(
                emoji = if (state.coachWordDoneToday) "✅" else if (fitnessFaithFull(state)) "📖" else "💭",
                title = plan.devotional.theme,
                subtitle = plan.devotional.reference.ifBlank { "Today's reflection" },
                action = null,
                onClick = { onNavigate("coach") }
            )
            if (journey != null) {
                CoachRow(
                    emoji = "🎧",
                    title = journey.title,
                    subtitle = "${journey.minutesLabel} · ${journey.moment.label}",
                    action = "Play",
                    onClick = { onNavigate("sanctuary/${journey.id}") }
                )
            }
        }
    }
}

@Composable
private fun CoachRow(emoji: String, title: String, subtitle: String, action: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(NeutralOverlay(0.03f)).clickable { onClick() }.padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1)
        }
        if (action != null) {
            Box(Modifier.clip(RoundedCornerShape(10.dp)).background(HarmonyGoldButton).padding(horizontal = 12.dp, vertical = 6.dp)) {
                Text(action, color = HarmonyOnGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        } else Text("›", color = HarmonyAccent, fontSize = 18.sp)
    }
}

@Composable
internal fun ZoneChip(zone: EnergyZone) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(if (PremiumDark) NeutralOverlay(0.14f) else zone.color.copy(alpha = 0.9f)).padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(zone.emoji, fontSize = 12.sp)
        Spacer(Modifier.width(4.dp))
        Text(zone.label, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// ── Coach screen ──────────────────────────────────────────────────────────────

@Composable
fun CoachScreen(
    state: AppState,
    onBack: () -> Unit,
    onNavigate: (String) -> Unit,
    onCheckIn: () -> Unit,
    onAmen: () -> Unit,
    onUndoAmen: () -> Unit = {},
    onRefreshNote: () -> Unit,
    viewModel: AppViewModel? = null
) {
    val plan = rememberCoachPlan(state)
    var choiceId by rememberSaveable { mutableStateOf<String?>(null) }
    val faith = fitnessFaithFull(state)   // Faith in Fitness: the coach's word and faith routines only at Full
    val routine = chosenRoutine(plan, choiceId, faith)
    val (scene, people) = sceneFor(routine, plan.zone)
    val journey = remember(plan.journeyId) { sanctuaryJourneyById(plan.journeyId) }
    val style = figureStyleFor(state.user.gender, state.user.lifeStage)

    LaunchedEffect(Unit) { onRefreshNote() }
    // Trainer pictures and videos for workouts (empty until real footage has been added on the server).
    val trainerCtx = LocalContext.current
    LaunchedEffect(Unit) { TrainerMedia.refresh(trainerCtx) }
    val catalogForProfile by TrainerMedia.catalog.collectAsState()
    val trainerClips = remember(catalogForProfile, state.user.gender) {
        catalogForProfile.filterValues { it.matches(state.user.gender) }
    }
    var venueFilter by rememberSaveable { mutableStateOf<String?>(null) }
    // Fetch the coach's voice for this workout ahead of time, so cues are human from the first rep.
    val coachContext = LocalContext.current
    val narrator = state.narratorVoice()
    LaunchedEffect(narrator, routine.id) {
        if (routine.steps.isNotEmpty()) VoicePacks.ensure(coachContext, narrator, coachPackId(routine.id))
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            SceneArt(scene, Modifier.fillMaxSize(), people = if (state.user.gender != com.holysteps.app.data.UserGender.UNSET) people else ScenePeople.NONE, style = style, peopleAt = 0.76f)
            SceneScrim(0.65f)
            HeroBackButton(onBack)
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp).fillMaxWidth(0.7f)) {
                ZoneChip(plan.zone)
                Spacer(Modifier.height(8.dp))
                Text("Today's plan", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 26.sp)
                Text(plan.rhythmLabel, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }

        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            Text(plan.zone.headlineFor(faith), color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))

            // Why
            CoachCard {
                Text("Why this plan", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                plan.reasons.forEach { r ->
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("•", color = plan.zone.color.readable(), fontWeight = FontWeight.Bold)
                        Spacer(Modifier.width(8.dp))
                        Text(r, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    }
                }
                if (plan.needsCheckIn) {
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = onCheckIn, shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) { Text("Check in to personalize", fontWeight = FontWeight.Bold, color = HarmonyOnGold) }
                }
            }

            // Movement
            Spacer(Modifier.height(12.dp))
            SectionLabel("🏃 Move")
            val done = doneToday(state, routine.id)
            CoachCard(padding = 0.dp) {
                Row(Modifier.fillMaxWidth().height(170.dp).background(BgSurface)) {
                    val first = routine.steps.firstOrNull { !it.isRest && it.seconds >= 30 && !it.name.contains("march", true) }
                        ?: routine.steps.firstOrNull()
                    val m0 = motionForStep(first?.name ?: routine.title, false)
                    TrainerMotion(com.holysteps.app.ui.art.photoKeyFor(m0)?.let { com.holysteps.app.data.Programs.photo(it, state.user.gender) },
                        animate = true, Modifier.weight(1f).fillMaxHeight().padding(8.dp), first?.name, showFigure = state.user.gender != com.holysteps.app.data.UserGender.UNSET) { m ->
                        HumanFigure(m0, style, m)
                    }
                }
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(routine.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Text("${routine.kind.emoji} ${routine.kind.label} · ${routine.minutes} min · ${routine.venue.emoji} ${routine.venue.label}", color = TextMuted, fontSize = 12.sp)
                        }
                        if (done) Text("✅ Done", color = GreenText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    trainerClips[routine.id]?.let { clip ->
                        Spacer(Modifier.height(10.dp))
                        TrainerCard(clip)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(routine.summary, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(4.dp))
                    Text("Equipment: ${routine.equipment}", color = TextMuted, fontSize = 11.sp)
                    // Every routine carries a caution: its own, then the general one.
                    Spacer(Modifier.height(6.dp))
                    Text("⚠️ " + listOf(routine.caution, com.holysteps.app.data.WorkoutReadiness.GENERAL_CAUTION).filter { it.isNotBlank() }.joinToString(" "),
                        color = Warning, fontSize = 11.sp, lineHeight = 15.sp)
                    if (routine.steps.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        val moves = routine.steps.filter { !it.isRest }.map { it.name }.distinct()
                        Text(moves.joinToString(" · "), color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 3)
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { onNavigate(routineRoute(routine)) },
                        modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = plan.zone.color)
                    ) {
                        Text(
                            when {
                                done -> "Do it again"
                                routine.externalRoute != null -> "Start walk"
                                else -> "Start guided workout"
                            },
                            fontWeight = FontWeight.Bold, color = Color.White
                        )
                    }
                    val swaps = listOfNotNull(
                        plan.gentler?.let { "🌙 Gentler" to it },
                        plan.stronger?.let { "⚡ Stronger" to it },
                        if (choiceId != null) "↺ Coach's pick" to plan.routine else null
                    ).filter { it.second.id != routine.id }
                    if (swaps.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            swaps.forEach { (label, r) ->
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.05f))
                                        .border(1.dp, NeutralOverlay(0.1f), RoundedCornerShape(12.dp))
                                        .clickable { choiceId = if (r.id == plan.routine.id) null else r.id }
                                        .padding(vertical = 8.dp, horizontal = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        Text("${r.title} · ${r.minutes}m", color = TextMuted, fontSize = 11.sp, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Library: every workout, filtered by where you are
            Spacer(Modifier.height(12.dp))
            SectionLabel("📚 All workouts")
            WorkoutLibrary(state, venueFilter, trainerClips, onFilter = { venueFilter = it }, onStart = { onNavigate(routineRoute(it)) })

            // Word
            Spacer(Modifier.height(12.dp))
            SectionLabel(if (faith) "📖 Today's word" else "💭 Today's reflection")
            val d = plan.devotional
            CoachCard {
                Text(d.theme, color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                Text("“${d.verse}”", color = TextPrimary, fontSize = 16.sp, lineHeight = 23.sp)
                if (faith) Text("— ${d.reference} (WEB)", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(10.dp))
                Text(d.reflection, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PurplePrimary.copy(alpha = 0.12f)).padding(12.dp)) {
                    Text(if (faith) d.prayer else "Try this: ${d.prayer}", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Spacer(Modifier.height(10.dp))
                if (state.coachWordDoneToday) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Check, contentDescription = null, tint = GoldText, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (faith) "Amen — received today" else "Done for today", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = onUndoAmen) { Text("Undo", color = TextMuted, fontSize = 12.sp) }
                    }
                } else {
                    OutlinedButton(onClick = onAmen, shape = RoundedCornerShape(12.dp)) {
                        Text(if (faith) "Amen" else "Done", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Listen
            if (journey != null) {
                Spacer(Modifier.height(12.dp))
                SectionLabel("🎧 Listen")
                Box(
                    Modifier.fillMaxWidth().height(120.dp).clip(RoundedCornerShape(16.dp))
                        .clickable { onNavigate("sanctuary/${journey.id}") }
                ) {
                    SceneArt(journey.scene, Modifier.fillMaxSize(), people = if (state.user.gender != com.holysteps.app.data.UserGender.UNSET) journeyPeople(journey) else ScenePeople.NONE, style = style, peopleAt = 0.82f)
                    SceneScrim(0.6f)
                    Column(Modifier.align(Alignment.BottomStart).padding(14.dp).fillMaxWidth(0.72f)) {
                        Text(journey.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${journey.minutesLabel} · ${journey.subtitle}", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 2)
                    }
                    Box(
                        Modifier.align(Alignment.CenterEnd).padding(end = 14.dp).size(44.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.9f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Default.PlayArrow, "Play", tint = Color(0xFF1F1147)) }
                }
            }

            // Nourish
            Spacer(Modifier.height(12.dp))
            SectionLabel("🥗 Nourish")
            CoachCard { Text(plan.nourish, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }

            // AI note
            Spacer(Modifier.height(12.dp))
            SectionLabel("💬 From your coach")
            CoachCard {
                when {
                    state.coachNoteLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = PurpleText)
                        Spacer(Modifier.width(10.dp))
                        Text("Writing today's note…", color = TextMuted, fontSize = 13.sp)
                    }
                    state.coachNoteMessage.isNotBlank() -> Column {
                        Text(state.coachNoteMessage, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        if (state.aiFeaturesOn && viewModel != null) com.holysteps.app.ui.components.AiReportLink(viewModel, state.coachNoteMessage)
                    }
                    else -> Text("Your coach note appears here once you're online.", color = TextMuted, fontSize = 13.sp)
                }
            }

            Spacer(Modifier.height(12.dp))
            Text(
                "This plan is general wellness guidance, not medical advice. Stop if anything hurts, and talk to your doctor about what's right for your body.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp
            )
            Spacer(Modifier.height(36.dp))
        }
    }
}

/** Who appears in a Sanctuary scene, matched to the journey's moment. */
internal fun journeyPeople(j: SanctuaryJourney): ScenePeople = when (j.moment) {
    SanctuaryMoment.MORNING -> ScenePeople.PRAISE
    SanctuaryMoment.MIDDAY -> ScenePeople.WALKER
    SanctuaryMoment.POST_WORKOUT -> ScenePeople.SITTER
    SanctuaryMoment.EVENING -> ScenePeople.PRAYER
    SanctuaryMoment.SLEEP -> ScenePeople.STARGAZER
    SanctuaryMoment.ANXIOUS -> ScenePeople.PRAYER
    SanctuaryMoment.CYCLE -> ScenePeople.SITTER
    SanctuaryMoment.MENOPAUSE -> ScenePeople.YOGA
    SanctuaryMoment.STRENGTH -> ScenePeople.PRAISE
    SanctuaryMoment.RELATIONSHIPS -> ScenePeople.GROUP
    SanctuaryMoment.KIDS -> ScenePeople.STARGAZER
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp, start = 2.dp))
}

/** Indoor / Outdoor filter and the full list of workouts, each with its trainer picture when real footage exists. */
@Composable
private fun WorkoutLibrary(
    state: AppState,
    filter: String?,
    clips: Map<String, TrainerClip>,
    onFilter: (String?) -> Unit,
    onStart: (GuidedRoutine) -> Unit
) {
    val venue = when (filter) { "indoor" -> Venue.INDOOR; "outdoor" -> Venue.OUTDOOR; else -> null }
    val pregnancyWeek = state.pregnancyWeekOrNull()
    val list = remember(filter, state.user.gender, state.user.lifeStage, state.user.contentMode, pregnancyWeek) {
        libraryRoutines(venue, state.user.gender, state.user.lifeStage, fitnessFaithFull(state), pregnancyWeek)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf<Pair<String?, String>>(null to "All", "indoor" to "🏠 Indoor", "outdoor" to "🌳 Outdoor").forEach { (key, label) ->
            val sel = filter == key
            Box(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (sel) PurplePrimary.copy(alpha = 0.16f) else NeutralOverlay(0.05f))
                    .border(1.dp, if (sel) PurplePrimary else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
                    .clickable { onFilter(key) }.padding(horizontal = 14.dp, vertical = 8.dp)
            ) { Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
        }
    }
    Spacer(Modifier.height(8.dp))
    CoachCard(padding = 0.dp) {
        list.forEachIndexed { i, r ->
            if (i > 0) HorizontalDivider(color = NeutralOverlay(0.08f))
            Row(
                Modifier.fillMaxWidth().clickable { onStart(r) }.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val clip = clips[r.id]
                if (clip != null && clip.hasPhoto) {
                    RemoteImage(clip.photoUrl, Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)), "Trainer for ${r.title}")
                } else {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.06f)), contentAlignment = Alignment.Center) {
                        Text(r.kind.emoji, fontSize = 22.sp)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        "${r.venue.emoji} ${r.venue.label} · ${r.minutes} min · ${r.kind.label}" + if (clip?.hasVideo == true) " · 🎥 video" else "",
                        color = TextMuted, fontSize = 11.sp
                    )
                }
                Text("Start", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        if (list.isEmpty()) Text("No workouts match.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(14.dp))
    }
}

@Composable
private fun CoachCard(padding: androidx.compose.ui.unit.Dp = 14.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(16.dp)).padding(padding),
        content = content
    )
}

// ── Guided routine player ─────────────────────────────────────────────────────

private const val GET_READY_SECONDS = 5

@Composable
fun RoutinePlayerScreen(
    state: AppState,
    routineId: String,
    onComplete: (String) -> Unit,
    onExit: () -> Unit,
    onNavigate: (String) -> Unit
) {
    // Faith in Fitness: faith cues during the workout only at Full; Light still closes with a verse (RoutineDone).
    val faith = fitnessFaithFull(state)
    val finishFaith = fitnessFaithOn(state)
    val routine = remember(routineId, faith) { routineById(routineId, faith) }
    if (routine == null || routine.steps.isEmpty()) {
        LaunchedEffect(Unit) { onExit() }
        return
    }
    val steps = routine.steps
    val loopCtx = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(routine.id) {
        prefetchTrainerLoops(loopCtx, steps.mapNotNull { s ->
            (if (s.isRest) "BELLY_BREATH" else com.holysteps.app.ui.art.photoKeyFor(motionForStep(s.name, s.isRest)))?.let { com.holysteps.app.data.Programs.photo(it, state.user.gender) }
        })
    }
    val style = figureStyleFor(state.user.gender, state.user.lifeStage)
    val context = LocalContext.current

    // -1 = "get ready"; 0..n-1 = step; finished = done screen.
    var index by rememberSaveable { mutableIntStateOf(-1) }
    var remaining by rememberSaveable { mutableIntStateOf(GET_READY_SECONDS) }
    var paused by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }
    var logged by rememberSaveable { mutableStateOf(false) }
    var voiceOn by rememberSaveable { mutableStateOf(com.holysteps.app.audio.TrainingVoice.savedOn(context)) }
    var confirmExit by remember { mutableStateOf(false) }
    var skipTick by remember { mutableIntStateOf(0) }

    // Keep the screen awake for the whole workout.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    // Voice cues + countdown beeps. One voice for every workout screen: Grace's recordings (Spanish first in Spanish),
    // ducking music while she talks, a short tone for a line she hasn't recorded, and a hint (below) when she can't be heard.
    val voice = rememberTrainingVoice()
    SideEffect { voice.muted = !voiceOn }

    // The coach's voice: the chosen Kokoro narrator's pack for this workout (downloaded once), else Grace's shared coach
    // pack through [voice]. The phone's own text-to-speech is never used.
    val narrator = state.narratorVoice()
    var coachPack by remember { mutableStateOf<VoicePacks.Pack?>(null) }
    LaunchedEffect(narrator) { coachPack = VoicePacks.ensure(context, narrator, coachPackId(routine.id)) }
    val cueScope = rememberCoroutineScope()
    var cueJob by remember { mutableStateOf<Job?>(null) }

    fun say(text: String) {
        if (!voiceOn) return
        cueJob?.cancel()
        val pack = coachPack
        // In Spanish the workout's pack holds her Spanish lines: look the translated line up first, then the English one.
        val es = com.holysteps.app.i18n.I18n.spanish
        val line = if (es && pack?.clipFor(com.holysteps.app.i18n.tr(text)) != null) com.holysteps.app.i18n.tr(text) else text
        if (pack?.clipFor(line) != null) {
            voice.stop()
            // A recording that won't play falls back to Grace's shared coach pack (or a short tone) instead of a gap.
            cueJob = cueScope.launch { if (!VoicePacks.playCue(context, pack, line)) voice.say(text) }
            return
        }
        voice.say(text)
    }

    fun announce(i: Int) = say(stepAnnouncement(steps, i))

    LaunchedEffect(Unit) {
        if (index == -1 && remaining == GET_READY_SECONDS) {
            delay(400)
            say(getReadyCue(routine))
        }
    }

    LaunchedEffect(index, paused, finished, skipTick) {
        if (paused || finished) return@LaunchedEffect
        while (remaining > 0) {
            delay(1000)
            remaining--
            if (remaining in 1..3) voice.beep(com.holysteps.app.audio.TrainingVoice.Beep.TICK)
            if (remaining == 10 && index >= 0 && !steps[index].isRest && steps[index].seconds >= 30) say(TEN_SECONDS_CUE)
        }
        if (index + 1 >= steps.size) {
            voice.beep(com.holysteps.app.audio.TrainingVoice.Beep.DONE)
            finished = true
            say(WORKOUT_DONE_CUE)
            if (!logged) { logged = true; onComplete(routine.id) }
        } else {
            voice.beep(com.holysteps.app.audio.TrainingVoice.Beep.CHANGE)
            index++
            remaining = steps[index].seconds
            announce(index)
        }
    }

    // A paused workout is a quiet one.
    LaunchedEffect(paused) { if (paused) { voice.stop(); cueJob?.cancel() } }

    BackHandler(enabled = !finished) { confirmExit = true }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("End workout?") },
            text = { Text("You're ${(((index + 1).coerceAtLeast(0)) * 100 / steps.size)}% through. Unfinished workouts aren't logged.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onExit() }) { Text("End", color = Color(0xFFFB7185).readable()) } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep going", color = PurpleText) } },
            containerColor = SolidSurface
        )
    }

    if (finished) {
        RoutineDone(routine, style, finishFaith, state.user.gender != com.holysteps.app.data.UserGender.UNSET, onExit = onExit, onNavigate = onNavigate)
        return
    }

    val step = if (index >= 0) steps[index] else null
    val total = if (index >= 0) step!!.seconds else GET_READY_SECONDS
    val upcoming = if (index >= 0) steps.getOrNull(index + 1) else steps.first()
    val secondsLeftTotal = remaining + steps.drop(index + 1).sumOf { it.seconds }
    val accent = when {
        step == null -> PurplePrimary
        step.isRest -> Color(0xFF3B82F6)
        else -> GreenPrimary
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        // Top bar
        Row(Modifier.fillMaxWidth().padding(top = 40.dp, start = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { confirmExit = true }) { Icon(Icons.Default.Close, "End", tint = TextMuted) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(routine.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("${formatClock(secondsLeftTotal)} left", color = TextMuted, fontSize = 12.sp)
            }
            VoiceToggle(voiceOn, {
                voiceOn = !voiceOn
                com.holysteps.app.audio.TrainingVoice.saveOn(context, voiceOn)
                if (!voiceOn) { voice.stop(); cueJob?.cancel() }
            })
        }
        if (routine.venue != Venue.INDOOR) OutdoorForecast()
        // Segmented progress
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            steps.forEachIndexed { i, s ->
                Box(
                    Modifier.weight(s.seconds.toFloat()).height(4.dp).clip(RoundedCornerShape(2.dp))
                        .background(
                            when {
                                i < index -> GreenPrimary
                                i == index -> accent.copy(alpha = 0.9f)
                                else -> NeutralOverlay(0.1f)
                            }
                        )
                )
            }
        }

        TrainingVoiceHint(voice, voiceOn, Modifier.padding(horizontal = 16.dp, vertical = 4.dp))

        // Demo
        Box(
            Modifier.fillMaxWidth().weight(1f).padding(horizontal = 16.dp).clip(RoundedCornerShape(24.dp))
                .background(
                    // Premium look: a soft dusk stage instead of a bright white one.
                    if (com.holysteps.app.ui.premium.LocalPremium.current) Brush.verticalGradient(listOf(Color(0xFF47434F), Color(0xFF34313B), Color(0xFF29272F)))
                    else androidx.compose.ui.graphics.SolidColor(BgSurface)
                )
        ) {
            val motion = if (step == null) motionForStep(steps.first().name, steps.first().isRest) else motionForStep(step.name, step.isRest)
            // The real trainer for this move when there's a photo for it; the drawn, moving figure otherwise and during rests.
            // Rests show the trainer breathing calmly; every other step shows the trainer doing the move.
            val photo = (if (step != null && step.isRest) "BELLY_BREATH" else com.holysteps.app.ui.art.photoKeyFor(motion))?.let { com.holysteps.app.data.Programs.photo(it, state.user.gender) }
            TrainerMotion(photo, animate = !paused, Modifier.fillMaxSize(), step?.name, showFigure = state.user.gender != com.holysteps.app.data.UserGender.UNSET) { m ->
                HumanFigure(motion, style, m, animate = !paused)
            }
            if (step == null) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1F1147)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text("GET READY", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp)
                }
            } else if (step.isRest) {
                Box(Modifier.align(Alignment.TopCenter).padding(top = 14.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1E3A8A)).padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text("REST · BREATHE", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 2.sp)
                }
            }
        }

        // Step info + timer
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    step?.name ?: steps.first().name,
                    color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 28.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    when {
                        step == null -> "First up · ${steps.first().seconds}s"
                        step.isRest -> upcoming?.let { "Next: ${it.name}" } ?: "Last one done"
                        else -> step.cue
                    },
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, maxLines = 3
                )
            }
            Spacer(Modifier.width(12.dp))
            Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
                val trackColor = NeutralOverlay(0.08f)
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 8.dp.toPx()
                    drawArc(trackColor, 0f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                    val frac = if (total > 0) remaining / total.toFloat() else 0f
                    drawArc(accent, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text("$remaining", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 32.sp)
            }
        }

        // Up next
        if (upcoming != null && step != null && !step.isRest) {
            Text(
                "Up next: ${upcoming.name}${if (upcoming.isRest) " (${upcoming.seconds}s)" else ""}",
                color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        // Controls
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 28.dp),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (index > 0) { index--; remaining = steps[index].seconds; announce(index) }
                    else { index = -1; remaining = GET_READY_SECONDS }
                },
                modifier = Modifier.size(52.dp).clip(CircleShape).background(NeutralOverlay(0.06f))
            ) { Icon(Icons.Default.SkipPrevious, "Previous", tint = TextPrimary) }
            IconButton(
                onClick = { paused = !paused },
                modifier = Modifier.size(72.dp).clip(CircleShape).background(accent)
            ) { Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause, if (paused) "Resume" else "Pause", tint = Color.White, modifier = Modifier.size(36.dp)) }
            IconButton(
                onClick = { remaining = 0; paused = false; skipTick++ },
                modifier = Modifier.size(52.dp).clip(CircleShape).background(NeutralOverlay(0.06f))
            ) { Icon(Icons.Default.SkipNext, "Skip", tint = TextPrimary) }
        }
    }
}

private fun formatClock(seconds: Int): String = String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)

@Composable
private fun RoutineDone(routine: GuidedRoutine, style: FigureStyle, faith: Boolean, showCoach: Boolean, onExit: () -> Unit, onNavigate: (String) -> Unit) {
    val gratitude = remember(faith) { sanctuaryJourneyById(if (faith) "post_workout_gratitude" else "w_cooldown") }
    Column(
        Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.fillMaxWidth().height(280.dp)) {
            SceneArt(SceneKind.DAWN, Modifier.fillMaxSize(), people = if (showCoach) ScenePeople.PRAISE else ScenePeople.NONE, style = style)
            SceneScrim(0.5f)
        }
        Spacer(Modifier.height(16.dp))
        Text("Workout complete", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Text("${routine.title} · ${routine.minutes} min", color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Text(
            if (faith) "“Whatever you do, work heartily, as for the Lord.” — Colossians 3:23 (WEB)"
            else "Every session counts. You showed up for yourself today.",
            color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        )
        // Share the finished workout as a picture with the short link.
        com.holysteps.app.ui.ShareMomentButton(share = {
            com.holysteps.app.ui.MomentShare(
                kind = "workout", emoji = "💪", kicker = "Workout done",
                headline = routine.title, detail = "${routine.minutes} min",
                line = if (faith) "“Whatever you do, work heartily, as for the Lord.” — Colossians 3:23" else "Every session counts.",
                message = "I just finished ${routine.title} (${routine.minutes} min) on HolySteps."
            )
        }, label = "Share my workout")
        Spacer(Modifier.height(12.dp))
        if (gratitude != null) {
            Box(
                Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(cardBrush(Brush.linearGradient(listOf(Color(0xFF064E3B), Color(0xFF1E3A5F)))))
                    .clickable { onNavigate("sanctuary/${gratitude.id}") }.padding(16.dp)
            ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                Column {
                    Text(if (faith) "🎧 Cool down with gratitude" else "🎧 Cool down and unwind", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("${gratitude.title} · ${gratitude.minutesLabel}", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
            }}
            Spacer(Modifier.height(12.dp))
        }
        Button(
            onClick = onExit, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
        ) { Text("Done", fontWeight = FontWeight.Bold, color = PremiumText) }
        Spacer(Modifier.height(32.dp))
    }
}
