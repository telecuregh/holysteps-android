package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.ui.art.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.util.Calendar
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.Icons

internal fun vitalityScene(focus: VitalityFocus): Pair<SceneKind, ScenePeople> = when (focus) {
    VitalityFocus.STRENGTH -> SceneKind.DAY to ScenePeople.LIFTER
    VitalityFocus.CARDIO -> SceneKind.MEADOW to ScenePeople.WALKER
    VitalityFocus.BALANCE -> SceneKind.DAWN to ScenePeople.YOGA
    VitalityFocus.INTERVALS -> SceneKind.MEADOW to ScenePeople.RUNNER
    VitalityFocus.NATURE -> SceneKind.STREAM to ScenePeople.WALKER
    VitalityFocus.RESTORE -> SceneKind.DUSK to ScenePeople.SITTER
}

private fun thisWeekDates(today: String): List<String> {
    val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
    val fromMonday = (dow - Calendar.MONDAY + 7) % 7
    return (fromMonday downTo 0).map { shiftDate(today, -it) }
}

data class VitalityWeek(val strengthDays: Int, val balanceSessions: Int, val activeMinutes: Int)

fun vitalityWeek(coachLog: List<CoachSession>, weekDates: List<String>): VitalityWeek {
    val week = coachLog.filter { it.date in weekDates.toSet() }
    return VitalityWeek(
        strengthDays = week.filter { it.kind == MoveKind.STRENGTH }.map { it.date }.toSet().size,
        balanceSessions = week.count { it.kind == MoveKind.BALANCE || it.kind == MoveKind.YOGA },
        activeMinutes = week.filter { it.kind in setOf(MoveKind.CARDIO, MoveKind.WALK, MoveKind.HIIT, MoveKind.STRENGTH) }.sumOf { it.minutes }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VitalityScreen(
    viewModel: AppViewModel,
    state: AppState,
    onNavigate: (String) -> Unit,
    onSymptoms: (Set<String>) -> Unit,
    onPaywall: (PaywallReason) -> Unit
) {
    val today = todayString()
    val focus = vitalityFocusFor(todayDayOfWeek())
    val (scene, people) = vitalityScene(focus)
    val style = figureStyleFor(state.user.gender, state.user.lifeStage)
    val plan = remember(state.checkIns, state.coachLog, state.symptomsToday, state.user.contentMode, today, state.user.birthYear) { buildDailyCoachPlan(coachInputFrom(state)) }
    val week = remember(state.coachLog, today) { vitalityWeek(state.coachLog, thisWeekDates(today)) }
    val day = todayEpochDay().toInt()
    val faith = state.user.contentMode.isFaith
    val wisdom = (if (faith) WISDOM_SEASON else WELLNESS_WISDOM).let { it[day.mod(it.size)] }
    val nourish = VITALITY_NOURISH[day.mod(VITALITY_NOURISH.size)]
    val savedEnergy = state.todayCheckIn?.energy?.let { (it - 1).coerceIn(1, 5) }
        ?: state.checkInEnergyToday.takeIf { state.checkInDoneToday && it in 1..5 } ?: 0
    var energyRating by remember(savedEnergy) { mutableStateOf(savedEnergy) }
    var vitalityTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_cycle, Modifier.fillMaxSize(), height = 250.dp, fade = false)
            SceneScrim(0.68f)
            // Same search button as Home: opens the app-wide feature search.
            com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") },
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 36.dp, end = 14.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp).fillMaxWidth(0.72f)) {
                Text("VITALITY", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                Text("${focus.label} day", color = Color.White, fontWeight = FontWeight.Normal, fontSize = 26.sp)
                HarmonyItalicAccent(
                    text = focus.description,
                    fontSize = 14,
                    textAlign = TextAlign.Start
                )
            }
        }

        // Three tabs keep Vitality short: what to do today, your body, and what to learn.
        Spacer(Modifier.height(8.dp))
        com.holysteps.app.ui.components.SubTabs(listOf("Today", "Body", "Learn"), vitalityTab, { vitalityTab = it })
        if (vitalityTab == 0) WellnessFocus(state, "MENOPAUSE")
        Spacer(Modifier.height(12.dp))
        when (vitalityTab) {
        0 -> {
        ReadinessCard(viewModel, state)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            val doneToday = todaysSession(state)
            val routine = doneToday?.first ?: plan.routine
            val done = doneToday != null
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 88.dp, height = 104.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)) {
                        val first = routine.steps.firstOrNull { !it.isRest && !it.name.contains("march", true) } ?: routine.steps.firstOrNull()
                        val key = photoKeyFor(motionForStep(first?.name ?: routine.title)) ?: "WALK"
                        RemoteImage(Programs.photo(key, state.user.gender), Modifier.fillMaxSize(), contentDescription = routine.title, contentScale = androidx.compose.ui.layout.ContentScale.Crop)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (done) "Done today" else "Today's session", color = if (done) GreenText else GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        Text(routine.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Text("${doneToday?.second?.minutes ?: routine.minutes} min · ${routine.kind.label}", color = TextMuted, fontSize = 12.sp)
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onNavigate(routineRoute(routine)) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
                                contentPadding = PaddingValues(horizontal = 16.dp)
                            ) { Text(if (done) "Again" else "Start", fontWeight = FontWeight.SemiBold) }
                            TextButton(onClick = { onNavigate("coach") }) { Text("Full plan ›", color = GoldText) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Text("This week", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text("Targets from the US Physical Activity Guidelines for adults.", color = TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TargetRing("🏋️", "Strength days", week.strengthDays, VITALITY_STRENGTH_TARGET, HarmonyPeachItalic, Modifier.weight(1f))
                TargetRing("🦩", "Balance", week.balanceSessions, VITALITY_BALANCE_TARGET, HarmonyRingFaith, Modifier.weight(1f))
                TargetRing("❤️", "Active min", week.activeMinutes, VITALITY_ACTIVE_MINUTES_TARGET, HarmonyRingBody, Modifier.weight(1f))
            }
            Text(
                "Workouts and walks you finish in HolySteps count automatically.",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)
            )
            Spacer(Modifier.height(18.dp))
            Spacer(Modifier.height(18.dp))
            Text("Energy today", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("🪫" to "Low", "😐" to "OK", "💪" to "Good", "⚡" to "Peak", "🔥" to "On Fire").forEachIndexed { index, (emoji, label) ->
                    val sel = energyRating == index + 1
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp))
                            .background(if (sel) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                            .border(1.dp, if (sel) HarmonyGoldEdge.copy(alpha = 0.6f) else HarmonyGoldEdge.copy(alpha = 0.20f), RoundedCornerShape(14.dp))
                            .clickable { energyRating = index + 1 }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(emoji, fontSize = 18.sp)
                        Text(label, color = if (sel) GoldText else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { viewModel.saveWellnessCheckIn(energyRating) },
                enabled = energyRating > 0,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) {
                Text(
                    when {
                        state.checkInDoneToday -> "Checked in today · Update"
                        energyRating == 0 -> "Pick your energy to check in"
                        else -> "Save today's check-in · +5pts"
                    },
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(14.dp))
            ComfortCard(ComfortWords.word(ComfortWords.forWellness(state, state.wearForInsights()), todayEpochDay()), state.user.contentMode.isFaith)
            Spacer(Modifier.height(12.dp))
            BodyTodayCard(state, onUnlock = { onPaywall(PaywallReason.WEARABLE_INSIGHTS) })
            if (state.health != null) Spacer(Modifier.height(14.dp))
        }
        }
        1 -> {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("How's your body today?", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            val chosen = state.symptomsToday
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (MENOPAUSE_SYMPTOMS + POSTMENOPAUSE_BLEEDING).forEach { s ->
                    val sel = s in chosen
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp))
                            .background(if (sel) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                            .border(1.dp, if (sel) HarmonyGoldEdge.copy(alpha = 0.6f) else HarmonyGoldEdge.copy(alpha = 0.20f), RoundedCornerShape(20.dp))
                            .clickable { onSymptoms(if (sel) chosen - s else chosen + s) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text(s, color = if (sel) GoldText else TextPrimary, fontSize = 12.sp, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal) }
                }
            }
            if (POSTMENOPAUSE_BLEEDING in chosen) {
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color(0xFF7F1D1D).copy(alpha = 0.55f)).padding(14.dp)) {
                    Text("⚠️ ${menopauseSymptomCare(POSTMENOPAUSE_BLEEDING)}", color = Color.White, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            chosen.filter { it != POSTMENOPAUSE_BLEEDING }.mapNotNull { s -> menopauseSymptomCare(s, faith)?.let { s to it } }.forEach { (s, care) ->
                Spacer(Modifier.height(8.dp))
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(s, color = GoldText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(care, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            if (chosen.any { "Hot flashes" in it || "Night sweats" in it || "Anxious" in it }) {
                val j = sanctuaryJourneyById(sessionIdFor(if (chosen.any { "Night sweats" in it }) "night_sweats_reset" else "hot_flash_calm", state.user.contentMode))
                if (j != null) {
                    Spacer(Modifier.height(8.dp))
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (j.premium && !state.user.canUse(Feature.SANCTUARY_FULL)) onPaywall(PaywallReason.SANCTUARY) else onNavigate("sanctuary/${j.id}")
                            }
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🎧", fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(j.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text(if (faith) "${j.minutesLabel} · guided breathing and Scripture" else "${j.minutesLabel} · guided breathing and calm", color = TextMuted, fontSize = 11.sp)
                            }
                            GoldPlayBadge(icon = Icons.Default.PlayArrow, size = 30.dp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        HeadacheEntryCard(state, onNavigate)
        Spacer(Modifier.height(12.dp))
        QuickLogCard(onNavigate)
        Spacer(Modifier.height(12.dp))
        ToolSection("Track your body", listOf(
            ToolItem(Icons.Default.Restaurant, HarmonyRingBody, "Food & water", "Water, protein and real food") { onNavigate("food_water") },
            ToolItem(Icons.Default.FitnessCenter, HarmonyPeachItalic, "Strength log", "Strength keeps bones and muscle strong") { onNavigate("strength_log") },
            ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Blood pressure", "Log, trends, reminders and warning signs") { onNavigate("blood_pressure") },
            ToolItem(Icons.Default.MonitorHeart, HarmonyRingCycle, "Know your numbers", "Blood pressure, cholesterol and check-ups") { onNavigate("numbers") },
            ToolItem(Icons.Default.Checklist, HarmonyRingFaith, "Habits", "Drinks, caffeine, screens and smoking") { onNavigate("habits") },
        ))
        Spacer(Modifier.height(12.dp))
        AboutYouCard(state, onNavigate)
        Spacer(Modifier.height(12.dp))
        Column(Modifier.padding(horizontal = 20.dp)) {
            BodyEnergyEntryCard(state, sidePadding = 0.dp, onOpen = { onNavigate("body") })
            Spacer(Modifier.height(14.dp))
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Shortcut("📈", "Trends", Modifier.weight(1f)) { onNavigate("trends") }
                Shortcut("🤝", "Circles", Modifier.weight(1f)) { onNavigate("habit_circles") }
                Shortcut("🎧", if (faith) "Sanctuary" else "Stillness", Modifier.weight(1f)) { onNavigate("audio") }
            }
        }
        }
        else -> {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Your vitality pillars", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            VITALITY_PILLARS.forEach { p ->
                var open by remember { mutableStateOf(false) }
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clickable { open = !open }
                        .animateContentSize()
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(p.emoji, fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(p.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(if (open) "▲" else "▼", color = TextMuted, fontSize = 11.sp)
                    }
                    if (open) {
                        Spacer(Modifier.height(6.dp))
                        Text(p.why, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        p.tips.forEach { t ->
                            Row(Modifier.padding(top = 4.dp)) {
                                Text("•", color = GoldText); Spacer(Modifier.width(6.dp))
                                Text(t, color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("Nourish today", color = GreenText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text(nourish, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            Spacer(Modifier.height(14.dp))
            NewParentsEntryCard(
                title = "A new baby in the family?",
                subtitle = "How to really help new parents, and the signs of postpartum depression to watch for",
                sidePadding = 0.dp,
                onOpen = { onNavigate("new_parents") }
            )
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth().height(130.dp).clip(RoundedCornerShape(20.dp))) {
                SceneArt(SceneKind.MOUNTAIN, Modifier.fillMaxSize(), people = ScenePeople.PRAISE, style = style, peopleAt = 0.82f)
                SceneScrim(0.62f)
                Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                    Text("WISDOM SEASON", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.5.sp)
                    Text("Your fruitful years", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                if (wisdom.paraphrase) {
                    Text(wisdom.verse, color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
                    if (wisdom.reference.isNotBlank()) Text("— based on ${wisdom.reference}", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                } else {
                    Text("“${wisdom.verse}”", color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp, fontStyle = FontStyle.Italic)
                    Text("— ${wisdom.reference} (WEB)", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text(wisdom.reflection, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(HarmonyGoldButton.copy(alpha = 0.14f)).padding(12.dp)) {
                    Text("✍️ ${wisdom.prompt}", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onNavigate("journal") }) { Text("Write about it in your journal ›", color = GoldText) }
            }
        }
        }
        }
        Column(Modifier.padding(horizontal = 20.dp)) {
            Spacer(Modifier.height(14.dp))
            Text(
                "General wellness guidance, not medical advice. For new or worsening symptoms — and always for any bleeding after menopause — talk with your doctor. In an emergency, call your local emergency number.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp
            )
            TextButton(onClick = { onNavigate("profile") }) { Text("Life stage changed? Update it in Profile", color = TextMuted, fontSize = 11.sp) }
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
private fun TargetRing(emoji: String, label: String, value: Int, target: Int, color: Color, modifier: Modifier) {
    val frac = (value / target.toFloat()).coerceIn(0f, 1f)
    val track = NeutralOverlay(0.10f)
    GlassCard(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val sw = 6.dp.toPx()
                    drawArc(track, 0f, 360f, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw))
                    drawArc(color, -90f, 360f * frac, false, Offset(sw / 2, sw / 2), Size(size.width - sw, size.height - sw), style = Stroke(sw, cap = StrokeCap.Round))
                }
                Text(if (frac >= 1f) "✓" else emoji, fontSize = if (frac >= 1f) 20.sp else 18.sp, color = color.readable())
            }
            Spacer(Modifier.height(6.dp))
            Text("$value / $target", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(label, color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun Shortcut(emoji: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(
        modifier = modifier.clickable { onClick() }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 18.sp)
            Spacer(Modifier.height(4.dp))
            Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
