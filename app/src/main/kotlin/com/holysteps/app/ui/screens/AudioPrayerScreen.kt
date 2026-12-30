package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.components.GlassCard
import android.content.Intent
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.data.*
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.art.*
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════════════
// Audio Sanctuary — immersive guided audio: narration (Grace's recordings), live
// ambience, breath pacing, curated by the moment of the day.
// ═══════════════════════════════════════════════════════════════════════════════

private val Moment.color get() = Color(android.graphics.Color.parseColor(colorHex))
private typealias Moment = SanctuaryMoment

/** Which moments this person sees (cycle care for cycling women, menopause care for peri/post). */
internal fun visibleMoments(state: AppState): List<SanctuaryMoment> = SanctuaryMoment.values().filter { m ->
    when (m) {
        SanctuaryMoment.CYCLE -> state.user.gender == UserGender.FEMALE && state.tracksCycle()
        SanctuaryMoment.MENOPAUSE -> state.user.gender == UserGender.FEMALE &&
            (state.isPostMenopause() || state.isPerimenopause() || state.user.showAllContent)
        else -> true
    }
}

private fun sceneForHour(hour: Int, faith: Boolean = true): Pair<SceneKind, ScenePeople> = when (hour) {
    in 5..10 -> SceneKind.DAWN to (if (faith) ScenePeople.PRAISE else ScenePeople.YOGA)
    in 11..16 -> SceneKind.DAY to ScenePeople.WALKER
    in 17..20 -> SceneKind.DUSK to (if (faith) ScenePeople.PRAYER else ScenePeople.SITTER)
    else -> SceneKind.NIGHT to ScenePeople.STARGAZER
}

private fun greetingForHour(hour: Int, faith: Boolean = true) = when (hour) {
    in 5..10 -> if (faith) "Good morning — begin with Him" else "Good morning. Start gently."
    in 11..16 -> "A pause in the middle of your day"
    in 17..20 -> if (faith) "Good evening — set the day down" else "Good evening. Set the day down."
    else -> if (faith) "Rest now. He watches over you." else "Rest now. You've done enough today."
}

/** Afterglow minutes actually used: the preference, or automatic (30 for sleep/evening). */
internal fun afterglowFor(state: AppState, j: SanctuaryJourney): Int =
    if (state.sanctuaryAfterglowMinutes >= 0) state.sanctuaryAfterglowMinutes
    else if (j.moment == SanctuaryMoment.SLEEP || j.moment == SanctuaryMoment.EVENING) 30 else 0

private fun soundscapeFor(state: AppState, j: SanctuaryJourney): Soundscape {
    val chosen = Soundscape.sanctuary.firstOrNull { it.name == state.sanctuarySoundscape } ?: return j.soundscape
    // Everyone may turn the ambience off; picking another one comes with the plan that includes it.
    return if (chosen == Soundscape.NONE || state.user.canUse(Feature.SANCTUARY_FULL)) chosen else j.soundscape
}

/** Everything the Sanctuary asks the app to do, so the screen itself stays stateless. */
class SanctuaryActions(
    val showPaywall: () -> Unit = {},
    val setVoice: (String) -> Unit = {},
    val setSoundscape: (String) -> Unit = {},
    val setAmbientVolume: (Float) -> Unit = {},
    val setAfterglow: (Int) -> Unit = {},
    val openMusic: (() -> Unit)? = null,
    /** The sleep timer last chosen (remembered for next time), and a sleep story or night prayer started tonight. */
    val setSleepTimer: (Int) -> Unit = {},
    val onSleepListen: (SanctuaryJourney) -> Unit = {},
    /** Opens the camera calm check ("before" or "after") for a session; null where there's nowhere to open it. */
    val openCalmCheck: ((tag: String, sessionId: String) -> Unit)? = null
)

@Composable
fun AudioPrayerScreen(viewModel: AppViewModel, state: AppState, openJourneyId: String? = null, onBack: (() -> Unit)? = null, onOpenMusic: (() -> Unit)? = null, onCalmCheck: ((String, String) -> Unit)? = null) {
    val actions = remember(viewModel, onOpenMusic, onCalmCheck) {
        SanctuaryActions(
            showPaywall = { viewModel.showPaywall(PaywallReason.SANCTUARY) },
            setVoice = { viewModel.setSanctuaryVoice(it) },
            setSoundscape = { viewModel.setSanctuarySoundscape(it) },
            setAmbientVolume = { viewModel.setSanctuaryAmbientVolume(it) },
            setAfterglow = { viewModel.setSanctuaryAfterglow(it) },
            openMusic = onOpenMusic,
            setSleepTimer = { viewModel.setSleepTimerMinutes(it) },
            onSleepListen = { viewModel.noteSleepListen(it.id) },
            openCalmCheck = onCalmCheck
        )
    }
    SanctuaryScreen(state, actions, openJourneyId, onBack)
}

@Composable
fun SanctuaryScreen(state: AppState, actions: SanctuaryActions, openJourneyId: String? = null, onBack: (() -> Unit)? = null) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { SanctuaryEngine.prepare(context) }
    var openId by rememberSaveable { mutableStateOf(openJourneyId) }
    // Paid listeners hear Joel's recording where one exists; free listeners hear the Kokoro preacher (FacingSermons.forListener).
    val paid = state.user.canUse(com.holysteps.app.data.Feature.SANCTUARY_FULL)
    // Sermons are weekly only: everyone gets this week's sermon, free, and no other sermon can be picked or opened.
    val released = com.holysteps.app.data.SermonWeekLogic.booksReleased(
        com.holysteps.app.data.todayEpochDay(), com.holysteps.app.data.SermonWeek.load(context).day, com.holysteps.app.data.BibleSermons.BOOKS.size)
    val weeklyId = remember(released) { com.holysteps.app.data.SermonWeek.current(context).id }
    val raw = remember(openId) { openId?.let { sanctuaryJourneyById(it) } }
    val bookNo = raw?.id?.removePrefix("sermon_faith_")?.takeIf { raw.id.startsWith("sermon_faith_") }?.toIntOrNull()
    val thisWeek = raw != null && (raw.id == weeklyId || openId == weeklyId || bookNo == released)
    // True stories ("sermon_hope_…") share the sermon id prefix but aren't sermons: they always open.
    val isSermon = raw != null && com.holysteps.app.data.HopeStories.byId(raw.id) == null &&
        !(openId ?: "").startsWith("sermon_hope_") &&
        (raw.id.startsWith("sermon_") || raw.id.startsWith("lib_sermon_") || (openId ?: "").startsWith("sermon_") ||
        com.holysteps.app.data.BibleSermons.byId(raw.id) != null)
    // This week's sermon plays the same for everyone (Joel's recording where there is one), plan or no plan.
    val journey = remember(raw, paid, thisWeek) { raw?.let { com.holysteps.app.data.FacingSermons.forListener(it, paid || thisWeek) } }
    // A paid session opened straight by its link (a notification, a deep link, a shared route) still needs the plan:
    // the lists lock it, but the player must too, or the text could be read aloud by the phone's own voice.
    val locked = journey != null && !thisWeek && !paid && (journey.premium || com.holysteps.app.data.BibleSermons.byId(journey.id) != null)
    if (journey != null && isSermon && !thisWeek) {
        // Any sermon other than this week's (an old link, a saved shortcut, a past week's notification) just closes.
        val close = { if (openJourneyId != null && onBack != null) onBack() else openId = null }
        LaunchedEffect(journey.id) { close() }
    } else if (journey != null && locked) {
        val close = { if (openJourneyId != null && onBack != null) onBack() else openId = null }
        LaunchedEffect(journey.id) { actions.showPaywall() }
        Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("🔒", fontSize = 36.sp)
            Spacer(Modifier.height(12.dp))
            Text(journey.title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text("This one comes with the ${com.holysteps.app.data.Feature.SANCTUARY_FULL.planLabel(state.user.contentMode.isFaith)} plan.", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = { actions.showPaywall() }) { Text("See plans", color = GoldText, fontWeight = FontWeight.SemiBold) }
            TextButton(onClick = close) { Text("Go back", color = TextMuted) }
        }
    } else if (journey != null) {
        SanctuaryPlayer(actions, state, journey, gracePrayer = openJourneyId == TODAY_GRACE_ID, onClose = { if (openJourneyId != null && onBack != null) onBack() else openId = null })
    } else {
        SanctuaryHome(actions, state, onOpen = { openId = it.id }, onBack = onBack)
    }
}

// ── Home ──────────────────────────────────────────────────────────────────────

@Composable
internal fun SanctuaryHome(actions: SanctuaryActions, state: AppState, onOpen: (SanctuaryJourney) -> Unit, onBack: (() -> Unit)?) {
    val hour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
    val faith = state.user.contentMode.isFaith
    val (scene, people) = sceneForHour(hour, faith)
    val style = figureStyleFor(state.user.gender, state.user.lifeStage)
    val moments = remember(state.user) { visibleMoments(state) }
    val playback by SanctuaryEngine.state.collectAsState()
    val weekLog = remember(state.sanctuaryLog) {
        val since = shiftDate(todayString(), -6)
        state.sanctuaryLog.filter { it.first >= since }
    }
    val weekMinutes = remember(weekLog) { weekLog.sumOf { (_, id) -> (sanctuaryJourneyById(id)?.estimatedSeconds ?: 0) } / 60 }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(240.dp)) {
            SceneArt(scene, Modifier.fillMaxSize(), people = people, style = style, peopleAt = 0.78f)
            SceneScrim(0.6f)
            if (onBack != null) {
                HeroBackButton(onBack)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp).fillMaxWidth(0.7f)) {
                Text(if (faith) "🎧 AUDIO SANCTUARY" else "🎧 CALM SESSIONS", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text(greetingForHour(hour, faith), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp)
                Spacer(Modifier.height(4.dp))
                Text(
                    if (weekLog.isEmpty()) (if (faith) "Scripture, breath and stillness — with live ambience" else "Breath, stillness and sleep, with live ambience")
                    else "${weekLog.size} session${if (weekLog.size == 1) "" else "s"} · $weekMinutes min this week",
                    color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp
                )
            }
        }

        // Now playing
        if (playback.active) {
            val j = remember(playback.journeyId) { sanctuaryJourneyById(playback.journeyId) }
            if (j != null) {
                GlassCard(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().clickable { onOpen(j) },
                    glow = HarmonyRingMind,
                    warm = true
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.GraphicEq, null, tint = HarmonyAccent)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Now playing", color = TextMuted, fontSize = 11.sp)
                            Text(j.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                        }
                        IconButton(onClick = { SanctuaryEngine.toggle() }) {
                            Icon(if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow, "Play/pause", tint = HarmonyAccent)
                        }
                    }
                }
            }
        }


        SanctuarySection("Breathe")
        BreathNow(state, faith, onOpen)

        // Chosen for the person, not browsed: one session for now, one for how they feel, and a daily rhythm.
        ListenForYou(actions, state, moments, faith, style, onOpen)
        Spacer(Modifier.height(16.dp))
        Text(
            "Grace reads every session aloud (recordings download once, then work offline). Ambience is generated live on your phone.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp)
        )
        Spacer(Modifier.height(32.dp))
    }
}

/** One breath, picked for this moment; the full set is one tap away for anyone who wants to choose. */
@Composable
private fun BreathNow(state: AppState, faith: Boolean, onOpen: (SanctuaryJourney) -> Unit) {
    val context = LocalContext.current
    val advice = remember(state.checkIns, state.coachLog, state.programDates) { BreathAdvisor.forNow(context, state) }
    var choose by rememberSaveable { mutableStateOf(false) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable {
        BreathAdvisor.started(context, advice.pattern, advice.minutes, advice.pattern)
        onOpen(breathJourney(advice.pattern, advice.minutes, faith))
    }, glow = HarmonyRingMind) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Breathe now", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text("${advice.pattern.label} · ${advice.minutes} min", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(advice.why, color = TextSecondary, fontSize = 12.sp, lineHeight = 15.sp)
            }
            Icon(Icons.Default.PlayArrow, "Start", tint = HarmonyAccent, modifier = Modifier.size(32.dp))
        }
    }
    Text(if (choose) "Hide the other breaths" else "Choose a different breath", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).clickable { choose = !choose })
    if (choose) BreathTools(onStart = { p, min ->
        BreathAdvisor.started(context, p, min, advice.pattern)
        onOpen(breathJourney(p, min, faith))
    })
}

@Composable
private fun ListenForYou(actions: SanctuaryActions, state: AppState, moments: List<SanctuaryMoment>, faith: Boolean, style: FigureStyle, onOpen: (SanctuaryJourney) -> Unit) {
    val context = LocalContext.current
    val premiumOk = state.user.canUse(Feature.SANCTUARY_FULL)
    LaunchedEffect(faith, premiumOk) { ListenPlanner.init(context); ListenPlanner.remember(context, faith, premiumOk, state.user.accessUntil(Feature.SANCTUARY_FULL)) }
    val plans by ListenPlanner.plans.collectAsState()

    SanctuarySection("Your daily rhythm")
    Text("Turn on the ones you want. Your session arrives by itself at that time, and moves toward when you usually listen.",
        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 20.dp))
    Spacer(Modifier.height(6.dp))
    if (plans.values.any { it.on }) { com.holysteps.app.ui.components.ReminderPermissionBanner(needExact = true); Spacer(Modifier.height(6.dp)) }
    ListenPlanner.Slot.values().forEach { sl ->
        val plan = plans[sl] ?: ListenPlanner.Plan(false, sl.defaultMinute)
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(BgSurface).border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(sl.moment.emoji, fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(sl.labelFor(faith), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(if (plan.on) "Every day at ${minuteLabel(plan.minute)} · tap to change" else "Off", color = TextMuted, fontSize = 11.sp,
                    modifier = Modifier.clickable(enabled = plan.on) {
                        android.app.TimePickerDialog(context, { _, h, m -> ListenPlanner.set(context, sl, true, h * 60 + m) },
                            plan.minute / 60, plan.minute % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
                    })
            }
            Switch(checked = plan.on, onCheckedChange = { ListenPlanner.set(context, sl, it, plan.minute) })
        }
    }
    LaunchedEffect(Unit) { BreathAdvisor.init(context) }
    val breathPlan by BreathAdvisor.plan.collectAsState()
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(BgSurface).border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🌬️", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Breath break", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(if (breathPlan.on) "Every day at ${minuteLabel(breathPlan.minute)} · the right breath for then" else "Off", color = TextMuted, fontSize = 11.sp,
                modifier = Modifier.clickable(enabled = breathPlan.on) {
                    android.app.TimePickerDialog(context, { _, h, m -> BreathAdvisor.set(context, true, h * 60 + m) },
                        breathPlan.minute / 60, breathPlan.minute % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
                })
        }
        Switch(checked = breathPlan.on, onCheckedChange = { BreathAdvisor.set(context, it, breathPlan.minute) })
    }
    DeclarationRhythm(faith, premiumOk, onOpen)
}

/**
 * Faith Declarations ("Declarations" in Wellness), under the daily rhythm and in the same rows: each part of the day can
 * be turned on with a time, and today's declaration can be heard right away from its row.
 */
@Composable
private fun DeclarationRhythm(faith: Boolean, premiumOk: Boolean, onOpen: (SanctuaryJourney) -> Unit) {
    if (!Declarations.anyFor(faith)) return
    val context = LocalContext.current
    LaunchedEffect(faith, premiumOk) { DeclarationPlanner.init(context); DeclarationPlanner.remember(context, faith, premiumOk) }
    val plans by DeclarationPlanner.plans.collectAsState()

    SanctuarySection(if (faith) "Faith Declarations" else "Declarations")
    Text("Short, bold words for your day. Grace says each line; you say it back.",
        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 20.dp))
    Spacer(Modifier.height(6.dp))
    // A part of the day with nothing written for this mode yet isn't offered.
    DeclarationPlanner.Slot.values().filter { Declarations.pool(it.key, faith, premiumOk = true).isNotEmpty() }.forEach { sl ->
        val plan = plans[sl] ?: ListenPlanner.Plan(false, sl.defaultMinute)
        val today = remember(sl, faith, premiumOk) { DeclarationPlanner.todayPick(context, sl, faith, premiumOk) }
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(BgSurface).border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(sl.emoji, fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(sl.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text(if (plan.on) "Every day at ${minuteLabel(plan.minute)} · tap to change" else "Off", color = TextMuted, fontSize = 11.sp,
                    modifier = Modifier.clickable(enabled = plan.on) {
                        android.app.TimePickerDialog(context, { _, h, m -> DeclarationPlanner.set(context, sl, true, h * 60 + m) },
                            plan.minute / 60, plan.minute % 60, android.text.format.DateFormat.is24HourFormat(context)).show()
                    })
            }
            if (today != null) IconButton(onClick = { onOpen(today) }) {
                Icon(Icons.Default.PlayArrow, tr("Hear today's declaration"), tint = HarmonyAccent)
            }
            Switch(checked = plan.on, onCheckedChange = { DeclarationPlanner.set(context, sl, it, plan.minute) })
        }
    }
}

private fun minuteLabel(m: Int): String {
    val h = m / 60; val min = m % 60
    return String.format(java.util.Locale.US, "%d:%02d %s", if (h % 12 == 0) 12 else h % 12, min, if (h < 12) "AM" else "PM")
}

private fun openOrPaywall(actions: SanctuaryActions, state: AppState, j: SanctuaryJourney, onOpen: (SanctuaryJourney) -> Unit) {
    if (!(j.premium && !state.user.canUse(Feature.SANCTUARY_FULL))) onOpen(j)   // locked ones are grayed out
}

@Composable
private fun SanctuarySection(title: String) {
    Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp))
}

@Composable
private fun MomentChip(label: String, emoji: String, selected: Boolean, color: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp))
            .background(if (selected) color.copy(alpha = 0.85f) else NeutralOverlay(0.05f))
            .border(1.dp, if (selected) color else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
            .clickable { onClick() }.padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 12.sp)
        Spacer(Modifier.width(5.dp))
        Text(label, color = if (selected) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun JourneyTile(j: SanctuaryJourney, state: AppState, style: FigureStyle, modifier: Modifier, onClick: () -> Unit) {
    val locked = j.premium && !state.user.canUse(Feature.SANCTUARY_FULL)
    Column(modifier.clip(RoundedCornerShape(16.dp)).background(BgSurface).then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.SANCTUARY) else Modifier.clickable { onClick() })) {
        Box(Modifier.fillMaxWidth().height(120.dp)) {
            SceneArt(j.scene, Modifier.fillMaxSize(), animate = false, people = journeyPeople(j), style = style, peopleAt = 0.7f)
            Row(Modifier.padding(8.dp).clip(RoundedCornerShape(10.dp)).background(Color.Black.copy(alpha = 0.45f)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                Text("${j.moment.emoji} ${j.minutesLabel}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            if (locked) Text("🔒", fontSize = 16.sp, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
            if (j.id in state.audioSessionCompleted) Text("✅", fontSize = 14.sp, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
        Column(Modifier.padding(10.dp)) {
            Text(j.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
            Text(j.subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 2, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun JourneyRow(j: SanctuaryJourney, state: AppState, style: FigureStyle, onClick: () -> Unit) {
    val locked = j.premium && !state.user.canUse(Feature.SANCTUARY_FULL)
    val done = j.id in state.audioSessionCompleted
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 5.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(BgSurface).border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.SANCTUARY) else Modifier.clickable { onClick() }),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(width = 84.dp, height = 72.dp)) {
            SceneArt(j.scene, Modifier.fillMaxSize(), animate = false, people = journeyPeople(j), style = style, peopleAt = 0.5f)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text(j.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
            Text(j.subtitle, color = TextMuted, fontSize = 11.sp, maxLines = 1)
            Text("${j.moment.emoji} ${j.moment.label} · ${j.minutesLabel}", color = j.moment.color.readable(), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(
            when { done -> "✅"; locked -> "🔒"; else -> "▶" },
            color = PurpleText, fontSize = 16.sp, modifier = Modifier.padding(end = 14.dp)
        )
    }
}

@Composable
private fun BreathTools(onStart: (BreathPattern, Int) -> Unit) {
    var minutes by rememberSaveable { mutableIntStateOf(3) }
    val hapticCtx = LocalContext.current
    var feel by remember { mutableStateOf(com.holysteps.app.audio.BreathHaptics.enabled(hapticCtx)) }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(1, 3, 5, 10).forEach { m ->
                val sel = minutes == m
                Box(
                    Modifier.clip(RoundedCornerShape(10.dp)).background(if (sel) Color(0xFF0E7490) else NeutralOverlay(0.05f))
                        .clickable { minutes = m }.padding(horizontal = 12.dp, vertical = 6.dp)
                ) { Text("$m min", color = if (sel) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier.clip(RoundedCornerShape(10.dp)).background(if (feel) Color(0xFF0E7490) else NeutralOverlay(0.05f))
                .clickable { feel = !feel; com.holysteps.app.audio.BreathHaptics.setEnabled(hapticCtx, feel) }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) { Text(if (feel) "📳 Feel each breath: on" else "📳 Feel each breath: off", color = if (feel) Color.White else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Text("Soft pulses swell as you breathe in and fade as you breathe out, so you can keep your eyes closed.", color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        BreathPattern.values().toList().chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                row.forEach { p ->
                    GlassCard(
                        modifier = Modifier.weight(1f).clickable { onStart(p, minutes) },
                        glow = HarmonyRingMind
                    ) {
                        Text(p.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text(p.description, color = TextSecondary, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 3)
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

// ── Player ────────────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SanctuaryPlayer(actions: SanctuaryActions, state: AppState, journey: SanctuaryJourney, gracePrayer: Boolean = false, onClose: () -> Unit) {
    val context = LocalContext.current
    val playback by SanctuaryEngine.state.collectAsState()
    val isThis = playback.journeyId == journey.id && (playback.active || playback.finished)
    val style = figureStyleFor(state.user.gender, state.user.lifeStage)
    var showSettings by remember { mutableStateOf(false) }

    // Leaving the player with this session paused ends it, so nothing waits half-loaded with no screen showing it
    // (a playing session keeps going, with the Now playing bar, the notification and lock-screen controls).
    DisposableEffect(journey.id) {
        onDispose {
            var c: android.content.Context = context
            while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
            val rotating = (c as? android.app.Activity)?.isChangingConfigurations == true
            val s = SanctuaryEngine.state.value
            if (!rotating && s.active && !s.playing && s.journeyId == journey.id) SanctuaryEngine.stop()
        }
    }

    val sleepy = journey.moment == SanctuaryMoment.SLEEP || journey.moment == SanctuaryMoment.KIDS
    // Bedtime and kids' stories are always read by their own narrator (Grace, who recorded them), a sermon by its
    // preacher and a declaration by Grace; every other journey uses the narrator the listener picked.
    val ownReader = if (gracePrayer) VoicePacks.ENGLISH_FALLBACK else journey.narrator.takeIf { sleepy || journey.id.startsWith("sermon_") || Declarations.isDeclaration(journey.id) }
    // Who reads this one: Joel for the recorded sermons, otherwise the listener's chosen narrator (never the phone's voice).
    val previewReader = run {
        val recorded = journey.recordedUrl != null || journey.recordedTakes.isNotEmpty()
        if (recorded) "Joel"
        else com.holysteps.app.audio.VoicePacks.voiceById(ownReader ?: state.narratorVoice())?.name ?: "Grace"
    }
    fun begin() {
        val chosen = state.narratorVoice()
        com.holysteps.app.data.Habits.notePlay(journey.id)
        // Picking up a story someone fell asleep to: start from that line (only when "Continue" was tapped).
        val startAt = if (sleepy) com.holysteps.app.data.NightSession.takeStart(journey.id) else 0
        SanctuaryEngine.play(
            context, journey,
            voice = ownReader ?: chosen,
            soundscape = soundscapeFor(state, journey),
            volume = state.sanctuaryAmbientVolume,
            afterglowMinutes = afterglowFor(state, journey),
            startAt = startAt
        )
        if (sleepy) {
            com.holysteps.app.data.NightSession.onSleepStoryBegan(context)
            if (state.sleepTimerMinutes > 0) SanctuaryEngine.setSleepTimer(state.sleepTimerMinutes)
            actions.onSleepListen(journey)
        }
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF0B0718))) {
        SceneArt(journey.scene, Modifier.fillMaxSize(), people = journeyPeople(journey), style = style, peopleAt = 0.5f)
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.78f)))))

        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(top = 40.dp, start = 8.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.Default.KeyboardArrowDown, "Minimize", tint = Color.White) }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Tune, "Sound settings", tint = Color.White) }
            }

            Spacer(Modifier.weight(1f))

            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                when {
                    !isThis -> {
                        Text("${journey.moment.emoji} ${journey.moment.label.uppercase()}", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(journey.title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 33.sp)
                        Spacer(Modifier.height(6.dp))
                        Text(journey.subtitle, color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(4.dp))
                        Text("${journey.minutesLabel} · ${soundscapeFor(state, journey).let { "${it.emoji} ${it.labelFor(state.user.contentMode)}" }}", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("🎙 Read by $previewReader", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                    }
                    playback.finished && !playback.ambientOnly -> FinishedPanel(journey, state.user.contentMode.isFaith)
                    playback.ambientOnly -> {
                        Text(if (state.user.contentMode.isFaith) "Amen 🙏" else "Stay a moment 🌿", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        AfterglowCountdown(playback.afterglowEndMs, playback.soundscape)
                    }
                    playback.preparing -> {
                        Text("Preparing ${playback.narrator}'s voice…", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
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
                    else -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Caption(playback.caption)
                        // A line with no recording is shown to read, and says so: the screen never pretends Grace is speaking.
                        if (playback.lineUnrecorded && isThis && !playback.audioMissing) {
                            Spacer(Modifier.height(10.dp))
                            Text("🔇 Not read aloud yet: audio for this line isn't available", color = Color.White.copy(alpha = 0.75f),
                                fontSize = 12.sp, textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            Spacer(Modifier.weight(1f))

            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 36.dp)) {
                if (!isThis) {
                    Button(
                        onClick = { begin() }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1147))
                    ) {
                        Icon(Icons.Default.PlayArrow, null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (gracePrayer) "Play" else "Begin", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Find a comfortable position. Headphones recommended.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp,
                        modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                    val calm = actions.openCalmCheck
                    if (calm != null && !sleepy) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "💓 Check your calm first", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.14f))
                                .clickable { calm(CalmReading.TAG_BEFORE, journey.id) }.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                } else if (!playback.finished || playback.ambientOnly) {
                    if (playback.narratorFallback && !playback.ambientOnly) {
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.Black.copy(alpha = 0.4f)).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (playback.planUnconfirmed) "We couldn’t confirm your plan. Try again or restore purchases in Plans."
                                else if (playback.audioMissing) "Audio not available yet. ${playback.narrator} is still recording this one, and we've let the team know. Try again later."
                                else "${playback.narrator}'s recording couldn't be loaded. Check your connection and try again.",
                                color = Color.White, fontSize = 13.sp, textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Try again", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.18f))
                                    .clickable { SanctuaryEngine.retryRecording() }.padding(horizontal = 18.dp, vertical = 10.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                    if (!playback.ambientOnly) {
                        val frac = if (playback.totalSec > 0) playback.elapsedSec / playback.totalSec.toFloat() else 0f
                        LinearProgressIndicator(
                            progress = { frac.coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                            color = Color.White, trackColor = Color.White.copy(alpha = 0.2f)
                        )
                        Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                            Text(clock(playback.elapsedSec), color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                            Spacer(Modifier.weight(1f))
                            Text("-${clock((playback.totalSec - playback.elapsedSec).coerceAtLeast(0))}", color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
                        }
                        if (playback.narrator.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text("🎙 ${playback.narrator}", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(8.dp))
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                        if (!playback.ambientOnly) {
                            IconButton(onClick = { SanctuaryEngine.skipBack(15) }, modifier = Modifier.size(52.dp)) {
                                Icon(Icons.Default.Replay10, "Back 15 seconds", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                        IconButton(
                            onClick = { SanctuaryEngine.toggle() },
                            modifier = Modifier.size(76.dp).clip(CircleShape).background(Color.White)
                        ) {
                            Icon(if (playback.playing) Icons.Default.Pause else Icons.Default.PlayArrow, if (playback.playing) "Pause" else "Play",
                                tint = Color(0xFF1F1147), modifier = Modifier.size(38.dp))
                        }
                        if (!playback.ambientOnly) {
                            IconButton(onClick = { SanctuaryEngine.skipForward(30) }, modifier = Modifier.size(52.dp)) {
                                Icon(Icons.Default.Forward30, "Forward 30 seconds", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                    }
                    if (sleepy) {
                        Spacer(Modifier.height(10.dp))
                        SleepTimerRow(playback) { m -> SanctuaryEngine.setSleepTimer(m); actions.setSleepTimer(m) }
                        // Visible proof the sleep-sounds counter is on (counts only, nothing is recorded).
                        val live by com.holysteps.app.audio.SleepSoundStore.live.collectAsState()
                        if (live.running) {
                            Spacer(Modifier.height(8.dp))
                            Row(Modifier.align(Alignment.CenterHorizontally).clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.10f))
                                .padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Mic, null, tint = Color(0xFF86EFAC), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Listening for snoring and coughs · stays on this phone", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                            }
                        }
                    } else if (!playback.ambientOnly) {
                        // Every session can fade out and stop on a timer (the engine already supports it); outside the
                        // sleep library the choice isn't saved as the bedtime default.
                        Spacer(Modifier.height(10.dp))
                        SleepTimerRow(playback) { m -> SanctuaryEngine.setSleepTimer(m) }
                    }
                    Spacer(Modifier.height(6.dp))
                    // Ends it and leaves the player, so the tap always visibly does something (a sleep story used to
                    // look unresponsive). A full-size touch target, not a small text link.
                    TextButton(onClick = { SanctuaryEngine.stop(); onClose() },
                        modifier = Modifier.align(Alignment.CenterHorizontally).defaultMinSize(minWidth = 160.dp, minHeight = 48.dp)) {
                        Text(if (playback.ambientOnly) "Stop ambience" else "End session", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
                    }
                } else {
                    val calm = actions.openCalmCheck
                    val waiting = remember(state.calmChecks, journey.id) {
                        CalmLog.openBefore(state.calmChecks, journey.id, System.currentTimeMillis()) != null
                    }
                    if (calm != null && waiting) {
                        Button(
                            onClick = { calm(CalmReading.TAG_AFTER, journey.id) }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                        ) { Text("💓 See how calm you are now", fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.height(10.dp))
                    }
                    Button(
                        onClick = { SanctuaryEngine.stop(); onClose() }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF1F1147))
                    ) { Text("Done", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }

    if (showSettings) {
        SoundSettingsSheet(actions, state, journey, onDismiss = { showSettings = false })
    }
}

/** "Stop after": off, 15, 30, 45 or 60 minutes, with what's left of the one running. */
@Composable
private fun SleepTimerRow(playback: SanctuaryEngine.PlaybackState, onPick: (Int) -> Unit) {
    var now by remember { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(playback.sleepTimerEndMs) {
        while (playback.sleepTimerEndMs > 0) { now = android.os.SystemClock.elapsedRealtime(); kotlinx.coroutines.delay(15_000) }
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        val left = ((playback.sleepTimerEndMs - now) / 60_000L).toInt() + 1
        Text(
            if (playback.sleepTimerEndMs > 0) "🌙 Fading out in about $left min" else "🌙 Sleep timer",
            color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SleepLibrary.TIMER_MINUTES.forEach { m ->
                val on = playback.sleepTimerMinutes == m
                Text(
                    if (m == 0) "Off" else "$m",
                    color = if (on) Color(0xFF1F1147) else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(14.dp)).background(if (on) Color.White else Color.White.copy(alpha = 0.14f))
                        .clickable { onPick(m) }.padding(horizontal = 12.dp, vertical = 6.dp)
                        .semantics { contentDescription = if (m == 0) "Sleep timer off" else "Stop after $m minutes" }
                )
            }
        }
    }
}

@Composable
internal fun Caption(text: String) {
    AnimatedContent(targetState = text, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "caption") { t ->
        Text(
            // A long line (a sermon's paragraph read by a narrator) gets smaller type so it never runs into the controls.
            t.ifBlank { " " }, color = Color.White,
            fontSize = when { t.length > 260 -> 16.sp; t.length > 160 -> 19.sp; else -> 22.sp },
            lineHeight = when { t.length > 260 -> 23.sp; t.length > 160 -> 27.sp; else -> 32.sp }, textAlign = TextAlign.Center,
            fontFamily = FontFamily.Serif, modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun BreathPacer(p: SanctuaryEngine.PlaybackState) {
    // Smooth 60 fps progress through the current phase, from the engine's start time.
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(p.breathPhaseStartMs) {
        while (true) { withFrameMillis { now = SystemClock.elapsedRealtime() } }
    }
    val total = (p.breathPhaseSeconds * 1000L).coerceAtLeast(1L)
    val t = ((now - p.breathPhaseStartMs).toFloat() / total).coerceIn(0f, 1f)
    val eased = (1f - kotlin.math.cos(t * Math.PI.toFloat())) / 2f
    val scale = when (p.breathPhase) {
        BreathPhase.INHALE -> 0.5f + 0.5f * eased
        BreathPhase.HOLD -> 1f
        BreathPhase.EXHALE -> 1f - 0.5f * eased
        else -> 0.5f
    }
    val remaining = (p.breathPhaseSeconds - ((now - p.breathPhaseStartMs) / 1000L).toInt()).coerceAtLeast(1)
    Box(Modifier.size(240.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            drawCircle(Brush.radialGradient(listOf(Color(0x8067E8F9), Color(0x0067E8F9)), center, r), r, center)
            drawCircle(Color.White.copy(alpha = 0.25f), r * 0.98f, center, style = Stroke(1.5.dp.toPx()))
            drawCircle(Brush.radialGradient(listOf(Color(0xFFE0F2FE), Color(0xFF67E8F9)), center, r * scale), r * scale * 0.92f, center)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(p.breathPhase?.cue ?: "", color = Color(0xFF0C4A6E), fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("$remaining", color = Color(0xFF0C4A6E), fontSize = 28.sp, fontWeight = FontWeight.Light)
        }
    }
    Spacer(Modifier.height(12.dp))
    Text("Round ${p.breathCycle} of ${p.breathCycles}", color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
}

@Composable
private fun AfterglowCountdown(endMs: Long, soundscape: Soundscape) {
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(endMs) { while (true) { now = SystemClock.elapsedRealtime(); delay(1000) } }
    val left = ((endMs - now) / 1000L).coerceAtLeast(0).toInt()
    Text(
        "${soundscape.emoji} ${soundscape.labelFor(LocalContentMode.current)} keeps playing for ${clock(left)}, then gently fades.",
        color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, textAlign = TextAlign.Center
    )
}

@Composable
private fun FinishedPanel(journey: SanctuaryJourney, faith: Boolean) {
    Text(if (faith) "Amen 🙏" else "Well done 🌿", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(6.dp))
    Text("${journey.title} · complete", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
    Spacer(Modifier.height(4.dp))
    Text(if (faith) "“The LORD will give strength to his people. The LORD will bless his people with peace.” — Psalm 29:11 (WEB)"
         else "Take a moment before you go back to your day. You can come back to this any time.",
        color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, textAlign = TextAlign.Center, fontFamily = FontFamily.Serif)
}

private fun clock(sec: Int) = String.format(java.util.Locale.US, "%d:%02d", sec / 60, sec % 60)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun SoundSettingsSheet(actions: SanctuaryActions, state: AppState, journey: SanctuaryJourney, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val playback by SanctuaryEngine.state.collectAsState()
    val premium = state.user.canUse(Feature.SANCTUARY_FULL)
    val currentScape = if (playback.active && playback.journeyId == journey.id) playback.soundscape else soundscapeFor(state, journey)
    var volume by remember { mutableFloatStateOf(state.sanctuaryAmbientVolume) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = SolidSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            Text("Sound", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Spacer(Modifier.height(14.dp))

            Text("Ambience", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Soundscape.sanctuary.forEach { sc ->
                    // Turning the ambience off, or keeping the session's own, is always allowed.
                    val locked = !premium && sc != journey.soundscape && sc != Soundscape.NONE
                    val sel = sc == currentScape
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.05f))
                            .border(1.dp, if (sel) PurpleLight else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
                            .then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.SANCTUARY) else Modifier.clickable {
                                actions.setSoundscape(if (sc == journey.soundscape) "" else sc.name)
                                if (playback.active) SanctuaryEngine.setSoundscape(sc)
                            }).padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text("${sc.emoji} ${sc.labelFor(state.user.contentMode)}${if (locked) " 🔒" else ""}", color = if (sel) Color.White else TextPrimary, fontSize = 12.sp) }
                }
            }
            if (!premium) {
                Spacer(Modifier.height(6.dp))
                Text("The other ambiences come with the ${PlanTier.FAITH.nameFor(state.user.contentMode.isFaith)} plan and above. Tap one to see plans.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Spacer(Modifier.height(12.dp))
            Text("Ambience volume", color = TextMuted, fontSize = 12.sp)
            Slider(
                value = volume,
                onValueChange = { volume = it; SanctuaryEngine.setVolume(it) },
                onValueChangeFinished = { actions.setAmbientVolume(volume) },
                colors = SliderDefaults.colors(thumbColor = PurpleLight, activeTrackColor = PurplePrimary)
            )

            Spacer(Modifier.height(8.dp))
            Text("After the narration", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Keep the ambience playing so you can drift off.", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            val after = afterglowFor(state, journey)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "Off", 15 to "15 min", 30 to "30 min", 60 to "1 hr").forEach { (m, label) ->
                    val sel = after == m
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp)).background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.05f))
                            .clickable { actions.setAfterglow(m) }.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) { Text(label, color = if (sel) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp) }
                }
            }
            if (playback.active) Text("Applies from your next session.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))

            // Playback speed of the recorded voice: the same shared pace as Profile (VoicePace), from the next line on.
            // A console-uploaded recording plays its file as it is, so it isn't offered there.
            if (journey.recordedUrl == null && journey.recordedTakes.isEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Voice pace", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                var pace by remember { mutableStateOf(com.holysteps.app.audio.VoicePace.choice) }
                val paceRate = com.holysteps.app.audio.VoicePace.current
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    com.holysteps.app.audio.VoicePace.Choice.entries.forEach { c ->
                        val sel = pace == c || (pace == null && kotlin.math.abs(paceRate - c.rate) < 0.01f)
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.05f))
                                .clickable { pace = c; com.holysteps.app.audio.VoicePace.set(context, c) }.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) { Text(c.label, color = if (sel) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp) }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Narrator", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Human-sounding voices recorded with Kokoro. Downloaded once per session, then they work offline.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(6.dp))
            val current = state.narratorVoice()
            VoicePacks.availableNarrators().forEach { n ->
                NarratorRow(
                    title = n.name, subtitle = n.description, selected = current == n.id,
                    onSelect = { actions.setVoice(n.id); SanctuaryEngine.setVoice(n.id) },
                    onPreview = { SanctuaryEngine.previewVoice(context, n.id) }
                )
            }
            if (VoicePacks.NARRATORS.any { it.id == current }) OfflineDownloadRow(current, state.user.canUse(Feature.SANCTUARY_FULL))
        }
    }
}

@Composable
private fun NarratorRow(title: String, subtitle: String, selected: Boolean, onSelect: () -> Unit, onPreview: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp))
            .background(if (selected) PurplePrimary.copy(alpha = 0.2f) else NeutralOverlay(0.03f))
            .border(1.dp, if (selected) PurpleLight else Color.Transparent, RoundedCornerShape(12.dp))
            .clickable { onSelect() }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (selected) "●" else "○", color = if (selected) PurpleText else TextMuted, fontSize = 14.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = TextMuted, fontSize = 11.sp)
        }
        Text("▶ Listen", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onPreview() }.padding(6.dp))
    }
}

/** "Download every session for offline use" for the chosen narrator, with live progress. */
@Composable
private fun OfflineDownloadRow(voice: String, includePaid: Boolean) {
    val context = LocalContext.current
    val bulk by VoicePacks.bulk.collectAsState()
    val mine = bulk?.takeIf { it.voice == voice }
    val running = mine?.running == true
    val otherRunning = bulk?.running == true && !running
    var pending by remember(voice) { mutableStateOf<Pair<Int, Long>?>(null) }
    LaunchedEffect(voice, running, includePaid) { if (!running) pending = VoicePacks.pendingDownload(context, voice, includePaid) }
    val p = pending
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.03f))
            .clickable(enabled = !running && !otherRunning && p != null && p.first > 0) {
                VoicePacks.startDownloadAll(context, voice, includePaid)
            }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("⬇", fontSize = 16.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                when {
                    running -> "Downloading… ${((mine?.progress ?: 0f) * 100).toInt()}%"
                    otherRunning -> "Finishing another narrator's download…"
                    p == null -> "Offline downloads need a connection"
                    p.first == 0 -> "Every session is saved for offline use ✓"
                    else -> "Save every session for offline use"
                },
                color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
            if (running) {
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { (mine?.progress ?: 0f).coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)),
                    color = PurpleText, trackColor = PurpleLight.copy(alpha = 0.2f)
                )
                Text("Keeps going if you close this.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            } else if (p != null && p.first > 0) {
                val mb = p.second / 1_000_000.0
                Text(
                    "${p.first} downloads · ${if (mb < 10) "%.1f".format(java.util.Locale.US, mb) else "%.0f".format(java.util.Locale.US, mb)} MB",
                    color = TextMuted, fontSize = 11.sp
                )
            }
            if (mine?.failed == true && !running) Text("Some downloads didn't finish — tap to try again.", color = Color(0xFFFB7185).readable(), fontSize = 11.sp)
        }
    }
}
