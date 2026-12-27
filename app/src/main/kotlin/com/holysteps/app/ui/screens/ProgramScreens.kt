package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.TrainingVoice
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.components.ProgressBar
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay

private val ProgNight = Color(0xFF1E1B4B)
private val ProgGold = Color(0xFFFBBF24)

private fun progBibleRoute(book: String, ch: Int) = "bible?book=${Uri.encode(book)}&ch=$ch"

/** Small card that opens the programs list; shown on the Faith and Walk screens. */
@Composable
fun ProgramsEntryCard(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier, inFitness: Boolean = false) {
    // On the Fitness tab, Faith in Fitness decides; on the Faith tab, the whole-app mode does.
    val faith = if (inFitness) fitnessFaithFull(state) else state.user.contentMode.isFaith
    val active = Programs.ALL.firstOrNull { p -> Programs.doneDays(p, state.programDone) in 1 until p.dayCount }
    GlassCard(modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable { onNavigate(if (active != null) "program/${active.id}" else "programs") }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(active?.emojiFor(faith) ?: "🏋️", fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                if (active != null) {
                    val next = Programs.nextDay(active, state.programDone)
                    Text(active.titleFor(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Day $next of ${active.dayCount} is ready", color = TextMuted, fontSize = 12.sp)
                } else {
                    Text(if (faith) "Faith + fitness programs" else "Fitness programs", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (faith) "Short workouts with a passage and a prayer each day" else "Short workouts that build week by week", color = TextMuted, fontSize = 12.sp)
                }
            }
            Text("›", color = TextMuted, fontSize = 22.sp)
        }
    }
}

@Composable
fun ProgramsScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val faith = fitnessFaithFull(state)   // workouts: Faith in Fitness decides (Full shows the passage and prayer)
    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("‹ Back", color = TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    glow = HarmonyRingBody,
                    warm = true
                ) {
                    Text(if (faith) "FAITH + FITNESS" else "FITNESS PROGRAMS", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(if (faith) "Faith + fitness" else "Programs", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                    HarmonyItalicAccent(
                        text = "strength & rhythm week by week",
                        fontSize = 18,
                        textAlign = TextAlign.Start
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        if (faith) "A few weeks of short workouts with a trainer, a passage to read each day and a prayer for each week. The first ${Programs.FREE_DAYS} days of every program are free."
                        else "A few weeks of short workouts with a trainer and one thought a day. The first ${Programs.FREE_DAYS} days of every program are free.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
                    )
                }
            }
        }
        // Teen Mode: the postpartum and midlife programs aren't listed.
        items(Programs.forGender(state.user.gender).filter { !com.holysteps.app.data.TeenMode.isTeen || com.holysteps.app.data.TeenProfile.allowsProgram(it.id) }, key = { it.id }) { p ->
            val done = Programs.doneDays(p, state.programDone)
            GlassCard(Modifier.padding(horizontal = 20.dp).clickable { onNavigate("program/${p.id}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(52.dp).clip(RoundedCornerShape(14.dp))) {
                        RemoteImage(Programs.photo(Programs.workout(p, 1).getOrNull(2)?.move ?: "SQUAT", state.user.gender), Modifier.fillMaxSize())
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${p.emojiFor(faith)} ${com.holysteps.app.i18n.tr(p.titleFor(faith))}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text("${p.dayCount} days · ${p.minutes}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(p.blurbFor(faith), color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                if (done > 0) {
                    Spacer(Modifier.height(10.dp))
                    ProgressBar(progress = done / p.dayCount.toFloat(), color = ProgGold, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(if (done >= p.dayCount) "Finished! 🎉" else "$done of ${p.dayCount} days done", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
fun ProgramScreen(viewModel: AppViewModel, state: AppState, programId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val p = Programs.byId(programId) ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val faith = fitnessFaithFull(state)   // workouts: Faith in Fitness decides
    val next = Programs.nextDay(p, state.programDone)
    val finished = next > p.dayCount
    var open by remember(programId) { mutableStateOf(next.coerceAtMost(p.dayCount)) }
    var playing by remember { mutableStateOf<Int?>(null) }
    var confirmRestart by remember { mutableStateOf(false) }

    playing?.let { day ->
        ProgramPlayer(p, day, HealthToday.tune(p, state, day).first, state.user.gender, state.user.lifeStage, onClose = { playing = null }, onDone = {
            viewModel.completeProgramDay(p.id, day)
            playing = null
            open = (day + 1).coerceAtMost(p.dayCount)
        })
        return
    }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                Text("‹ Programs", color = TextMuted, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    glow = HarmonyRingBody,
                    warm = true
                ) {
                    Text("${p.emojiFor(faith)} ${com.holysteps.app.i18n.tr(p.titleFor(faith))}", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light)
                    Spacer(Modifier.height(4.dp))
                    Text(p.blurbFor(faith), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(10.dp))
                    val done = Programs.doneDays(p, state.programDone)
                    ProgressBar(progress = done / p.dayCount.toFloat(), color = HarmonyGoldButton, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(if (finished) "All ${p.dayCount} days done. Well done! 🎉" else "$done of ${p.dayCount} days done", color = HarmonyAccent, fontSize = 12.sp)
                }
            }
        }
        p.note?.let { note ->
            item {
                GlassCard(Modifier.padding(horizontal = 20.dp), color = Color(0x33F59E0B)) {
                    Text("⚠️ Before you start", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(note, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
        item {
            val day = open
            val info = p.dayInfo(day)
            val week = p.week(day)
            val (tune, tuneNote) = remember(p.id, day, state.cyclePhase, state.currentCycleDay, state.checkIns, state.stepHistory, state.user.birthYear, state.user.cycleGoal) { HealthToday.tune(p, state, day) }
            val steps = remember(p.id, day, tune) { Programs.workout(p, day, tune) }
            val isDone = "${p.id}:$day" in state.programDone
            val locked = day > next
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("Week ${(day - 1) / 7 + 1} · ${if (faith) week.theme else week.wellnessTheme}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text(if (p.isRest(day)) "Day $day · Rest walk" else "Day $day", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text(if (p.isRest(day)) "An easy walk and a long stretch." else "About ${Programs.minutesOf(steps)} minutes · ${steps.count { !it.rest }} moves",
                    color = TextMuted, fontSize = 13.sp)
                if (!isDone && !locked) tuneNote?.let { Text(if (tune == Programs.Tune.LIGHTER) "🌿 $it" else "💪 $it", color = GoldText, fontSize = 12.sp, lineHeight = 17.sp) }
                Spacer(Modifier.height(10.dp))
                if (faith) {
                    val links = remember(info.ref) { PassageLinks.parse(info.ref) }
                    Text("📖 ${info.ref}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(info.line, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, fontStyle = FontStyle.Italic)
                    links.firstOrNull()?.let { l ->
                        AssistChip(onClick = { onNavigate(progBibleRoute(l.book, l.ch)) }, label = { Text("Read ${l.book} ${l.ch}") })
                    }
                    if ((day - 1) % 7 == 0 || p.isRest(day)) {
                        Spacer(Modifier.height(6.dp))
                        Text("🙏 Prayer for this week", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(week.prayer, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                } else {
                    Text("💭 ${Programs.wellnessLine(day)}", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                }
                Spacer(Modifier.height(12.dp))
                // Moves in today's workout, with the trainer.
                val distinct = steps.filter { !it.rest }.map { it.move }.distinct()
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    distinct.take(5).forEach { m ->
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().aspectRatio(0.8f).clip(RoundedCornerShape(10.dp))) {
                                RemoteImage(Programs.photo(m, state.user.gender), Modifier.fillMaxSize(), contentDescription = Programs.moveName(m))
                            }
                            Text(Programs.moveName(m), color = TextMuted, fontSize = 11.sp, maxLines = 2, textAlign = TextAlign.Center, lineHeight = 12.sp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when {
                    isDone -> OutlinedButton(onClick = { playing = day }, modifier = Modifier.fillMaxWidth()) { Text("✓ Done · Do it again") }
                    locked -> Text("Finish day ${next} first.", color = TextMuted, fontSize = 13.sp)
                    else -> Button(
                        onClick = { if (viewModel.canOpenProgramDay(day)) playing = day },
                        enabled = day <= Programs.FREE_DAYS || state.user.hasPaid(Feature.DEVOTIONAL_PLANS) || state.user.canUse(Feature.WALK_PLUS),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) {
                        Text(if (day > Programs.FREE_DAYS && !(state.user.hasPaid(Feature.DEVOTIONAL_PLANS) || state.user.canUse(Feature.WALK_PLUS))) "🔒 Start day $day · ${if (faith) "Faith" else "Fitness"} plan" else "Start day $day",
                            color = HarmonyOnGold, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        // Day picker.
        p.weeks.forEachIndexed { wi, week ->
            item {
                Column(Modifier.padding(horizontal = 20.dp)) {
                    Text("Week ${wi + 1} · ${if (faith) week.theme else week.wellnessTheme}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        week.days.indices.forEach { di ->
                            val d = wi * 7 + di + 1
                            val done = "${p.id}:$d" in state.programDone
                            val bg = when { d == open -> PurplePrimary; done -> Color(0xFF059669); else -> BgSurface }
                            Box(Modifier.weight(1f).aspectRatio(1f).clip(CircleShape).background(bg).clickable { open = d }, contentAlignment = Alignment.Center) {
                                Text(if (done && d != open) "✓" else if (p.isRest(d)) "🚶" else "$d",
                                    color = if (d == open || done) Color.White else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
        if (Programs.doneDays(p, state.programDone) > 0) {
            item {
                TextButton(onClick = { confirmRestart = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Start this program over", color = TextMuted) }
            }
        }
    }
    if (confirmRestart) {
        AlertDialog(
            onDismissRequest = { confirmRestart = false },
            title = { Text("Start over?") },
            text = { Text("Your days in this program will be cleared and you'll start again from day 1. Points you earned stay.") },
            confirmButton = { TextButton(onClick = { viewModel.restartProgram(p.id); open = 1; confirmRestart = false }) { Text("Start over") } },
            dismissButton = { TextButton(onClick = { confirmRestart = false }) { Text("Cancel") } },
        )
    }
}

/**
 * Full-screen timer that walks through the day's moves with the trainer. The coach speaks each move, rest and round,
 * calls "ten seconds", and beeps 3-2-1 before every change, so nobody has to watch the screen while they move.
 */
@Composable
private fun ProgramPlayer(p: Program, day: Int, tune: Programs.Tune, gender: UserGender, lifeStage: com.holysteps.app.data.LifeStage, onClose: () -> Unit, onDone: () -> Unit) {
    val steps = remember(p.id, day) { Programs.workout(p, day, tune) }
    var index by remember { mutableIntStateOf(0) }
    var left by remember { mutableIntStateOf(steps.first().seconds) }
    var paused by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    val view = LocalView.current
    DisposableEffect(Unit) { view.keepScreenOn = true; onDispose { view.keepScreenOn = false } }
    val finished = index >= steps.size
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(p.id, day, gender) { prefetchTrainerLoops(context, steps.mapNotNull { Programs.photo(it.move, gender) }) }

    // The coach's voice and the countdown beeps. One switch for every workout screen.
    var voiceOn by remember { mutableStateOf(TrainingVoice.savedOn(context)) }
    val voice = rememberTrainingVoice()
    SideEffect { voice.muted = !voiceOn }
    // Each step is announced as it starts, whether the timer or a skip started it; the end says the day is done.
    LaunchedEffect(index) {
        if (index >= steps.size) {
            voice.beep(TrainingVoice.Beep.DONE)
            voice.say(TrainingCues.programDone(day))
        } else {
            if (index > 0) voice.beep(TrainingVoice.Beep.CHANGE)
            voice.say(TrainingCues.programStep(steps, index))
        }
    }
    LaunchedEffect(paused) { if (paused) voice.stop() }

    LaunchedEffect(index, paused) {
        if (finished || paused) return@LaunchedEffect
        while (left > 0) {
            delay(1000)
            left--
            if (left in 1..3) voice.beep(TrainingVoice.Beep.TICK)
            if (left == 10 && TrainingCues.wantsTenSecondCue(steps[index])) voice.say(TEN_SECONDS_CUE)
        }
        index++
        steps.getOrNull(index)?.let { left = it.seconds }
    }

    BackHandler(enabled = !finished) { confirmExit = true }
    if (confirmExit) {
        AlertDialog(
            onDismissRequest = { confirmExit = false },
            title = { Text("End today's workout?") },
            text = { Text("You're ${index * 100 / steps.size}% through. A day you don't finish isn't saved.") },
            confirmButton = { TextButton(onClick = { confirmExit = false; onClose() }) { Text("End", color = Color(0xFFFB7185).readable()) } },
            dismissButton = { TextButton(onClick = { confirmExit = false }) { Text("Keep going", color = PurpleText) } },
            containerColor = SolidSurface
        )
    }

    val accent = accentTrack(ProgGold)
    Column(Modifier.fillMaxSize().background(BgDark).padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 100.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { if (finished) onClose() else confirmExit = true }) { Icon(Icons.Default.Close, "Close", tint = TextMuted) }
            Spacer(Modifier.weight(1f))
            Text("Day $day · ${(index + 1).coerceAtMost(steps.size)} / ${steps.size}", color = TextMuted, fontSize = 13.sp)
            VoiceToggle(voiceOn, {
                voiceOn = !voiceOn
                TrainingVoice.saveOn(context, voiceOn)
                if (!voiceOn) voice.stop()
            })
        }
        Spacer(Modifier.height(8.dp))
        ProgressBar(progress = index / steps.size.toFloat(), color = accent, modifier = Modifier.fillMaxWidth())
        TrainingVoiceHint(voice, voiceOn, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(12.dp))
        if (finished) {
            Spacer(Modifier.weight(1f))
            Text("🎉", fontSize = 64.sp)
            Text("Day $day done!", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text("Well done. Drink some water and take a breath.", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.weight(1f))
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary), contentColor = onAccent(PurplePrimary))) {
                Text("Save my day", fontWeight = FontWeight.Bold)
            }
            return@Column
        }
        val s = steps[index]
        // The same soft dusk stage the Daily Coach uses in the premium look, so every trainer clip sits on one backdrop.
        val stage: Brush = if (com.holysteps.app.ui.premium.LocalPremium.current) Brush.verticalGradient(listOf(Color(0xFF47434F), Color(0xFF34313B), Color(0xFF29272F)))
            else androidx.compose.ui.graphics.SolidColor(BgSurface)
        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(20.dp)).background(stage)) {
            val motion = com.holysteps.app.ui.art.motionForPhotoKey(s.move)
            val style = com.holysteps.app.ui.art.figureStyleFor(gender, lifeStage)
            TrainerMotion(Programs.photo(s.move, gender), animate = !paused && !s.rest, Modifier.fillMaxSize(), Programs.moveName(s.move), showFigure = motion != null && gender != UserGender.UNSET) { m ->
                if (motion != null) com.holysteps.app.ui.art.HumanFigure(motion, style, m, animate = !paused && !s.rest)
                else RemoteImage(Programs.photo(s.move, gender), m, contentDescription = Programs.moveName(s.move), contentScale = androidx.compose.ui.layout.ContentScale.Crop)
            }
            if (s.rest) Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
                Text("Rest", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(if (s.rest) "Up next: ${Programs.moveName(s.move)}" else Programs.moveName(s.move), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        if (s.rounds > 1) Text("Round ${s.round} of ${s.rounds}", color = TextMuted, fontSize = 13.sp)
        Text(
            if (left >= 60) "%d:%02d".format(left / 60, left % 60) else "$left",
            color = if (PremiumDark) TextPrimary else ProgGold, fontSize = 56.sp, fontWeight = FontWeight.ExtraBold
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = { paused = !paused }, shape = RoundedCornerShape(14.dp)) {
                Icon(if (paused) Icons.Default.PlayArrow else Icons.Default.Pause, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (paused) "Go on" else "Pause")
            }
            OutlinedButton(onClick = { index++; steps.getOrNull(index)?.let { left = it.seconds } }, shape = RoundedCornerShape(14.dp)) {
                Icon(Icons.Default.SkipNext, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Skip")
            }
        }
    }
}
