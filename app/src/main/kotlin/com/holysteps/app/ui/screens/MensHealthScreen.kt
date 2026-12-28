package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import com.holysteps.app.data.canUse
import com.holysteps.app.data.ComfortWords
import com.holysteps.app.data.wearForInsights
import com.holysteps.app.data.todayEpochDay
import com.holysteps.app.data.PaywallReason
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.MensPhase
import com.holysteps.app.data.MensReadiness
import com.holysteps.app.data.mindsetTipToday
import com.holysteps.app.data.moveIdeasToday
import com.holysteps.app.data.nourishTipsToday
import com.holysteps.app.ui.theme.*
import com.holysteps.app.ui.components.SubTabs
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.StatRing
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.data.MEN_CHECKIN_SYMPTOMS
import com.holysteps.app.data.todayString
import androidx.compose.ui.text.style.TextAlign
import com.holysteps.app.ui.components.ToolSection
import com.holysteps.app.ui.components.ToolItem
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import java.util.Calendar

@Composable
fun MensHealthScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    val calendar = Calendar.getInstance()
    val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK)
    // Today's mode comes from his own sleep, heart and steps (MensReadiness), never from the weekday.
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val lifts by com.holysteps.app.data.BodyBasics.lifts.collectAsState()
    val habits by com.holysteps.app.data.BodyBasics.habits.collectAsState()
    // The same engine and inputs as the Insights "Readiness today" card, so the two always agree.
    val readiness = remember(state.stepHistory, state.checkIns, state.sleepQualityToday, state.coachLog, state.programDates, state.health, lifts, habits) {
        MensReadiness.today(state, ctx)
    }
    val phase = readiness.phase
    val phaseColor = Color(android.graphics.Color.parseColor(phase.colorHex))
    val modeStep = when (phase) { MensPhase.PEAK -> 4; MensPhase.BUILD -> 3; MensPhase.REST -> 2; MensPhase.RESET -> 1 }

    // Reopening the screen shows the energy already saved today, so "Update" works without picking it again.
    // The full check-in saves on its own scale (Drained, Low, Okay, Good, Peak), one step below this one.
    val savedEnergy = state.todayCheckIn?.energy?.let { (it - 1).coerceIn(1, 5) }
        ?: state.checkInEnergyToday.takeIf { state.checkInDoneToday && it in 1..5 } ?: 0
    var energyRating by remember(savedEnergy) { mutableStateOf(savedEnergy) }
    var selectedFocusItems by remember { mutableStateOf(setOf<String>()) }
    val scrollState = rememberScrollState()
    val selected = state.symptomsToday

    // The same layout as the Cycle tab (and the iPhone's Women tab): photo, title, then five sub tabs.
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(scrollState)) {
        if (state.signatureLook) {
            SignatureHeader(com.holysteps.app.R.drawable.prem_pine, "Men’s Wellness", "", onNavigate)
        } else {
            com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_wellness_men)
            Box(Modifier.fillMaxWidth().padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                Column {
                    Text("Men", color = TextPrimary, fontWeight = FontWeight.Light, fontSize = 28.sp)
                    HarmonyItalicAccent(text = "your readiness & strength", fontSize = 19, textAlign = TextAlign.Start)
                }
                // Same search button as Home: opens the app-wide feature search.
                com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") }, modifier = Modifier.align(Alignment.TopEnd))
            }
        }
        var tab by rememberSaveable { mutableIntStateOf(0) }
        SubTabs(listOf("Today", "Plan", "Insights", "Mental Health", "More"), tab, { tab = it }, accent = HarmonyAccent)
        var scrolledTab by rememberSaveable { mutableIntStateOf(tab) }
        LaunchedEffect(tab) { if (tab != scrolledTab) { scrolledTab = tab; scrollState.scrollTo(0) } }

        when (tab) {
        0 -> {
            if (state.signatureLook) ReadinessCard(viewModel, state)
            WellnessFocus(state, "MEN", savedEnergy in 1..2)
            Spacer(Modifier.height(12.dp))
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = phaseColor, warm = true) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    StatRing(
                        progress = modeStep / 4f, size = 150.dp, color = phaseColor,
                        value = phase.emoji, label = "today's readiness", strokeWidth = 14f
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("${phase.emoji} ${phase.label}", color = HarmonyAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Today's energy mode", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(phase.tip, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 8.dp))
                    Spacer(Modifier.height(14.dp))
                    readiness.reasons.forEach { Text("• ${com.holysteps.app.i18n.tr(it)}", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.fillMaxWidth()) }
                    Spacer(Modifier.height(16.dp))
                    Text("Energy today", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("🪫" to "Low", "😐" to "OK", "💪" to "Good", "⚡" to "Peak", "🔥" to "On Fire").forEachIndexed { index, (emoji, label) ->
                            val sel = energyRating == index + 1
                            Column(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(if (sel) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                                    .border(1.dp, if (sel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                    .clickable { energyRating = index + 1 }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(emoji, fontSize = 18.sp)
                                Text(label, color = if (sel) TextPrimary else TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { viewModel.saveWellnessCheckIn(energyRating) },
                        enabled = energyRating > 0,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold,
                            // Keep the gold background and dark-on-gold text while disabled too, so "Pick your energy
                            // to check in" stays readable in every theme (Material's faded default could hide it).
                            disabledContainerColor = HarmonyGoldButton.copy(alpha = 0.45f), disabledContentColor = HarmonyOnGold)
                    ) {
                        Text(
                            when {
                                state.checkInDoneToday -> "✓ Checked in today · Update"
                                energyRating == 0 -> "Pick your energy to check in"
                                else -> "⚡ Save today's check-in · +5 pts"
                            },
                            fontWeight = FontWeight.Bold, color = HarmonyOnGold
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            AboutYouCard(state, onNavigate)
            Spacer(Modifier.height(12.dp))
            HeadacheEntryCard(state, onNavigate)

            SectionHeader("How do you feel today?")
            Text(
                if (selected.isEmpty()) "Tap everything that applies — first log of the day earns +5 pts"
                else "✓ ${selected.size} logged for today · saved to your history",
                color = if (selected.isEmpty()) TextMuted else GreenText, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            Column(Modifier.padding(horizontal = 20.dp)) {
                MensChipRows(MEN_CHECKIN_SYMPTOMS, selected) { s ->
                    viewModel.updateSymptoms(if (s in selected) selected - s else selected + s)
                }
                // Picked "Headache": one tap to log it properly, so it joins the headache diary and its patterns.
                if (selected.any { it.contains("Headache") } && state.headaches.none { it.date == todayString() }) {
                    Spacer(Modifier.height(8.dp))
                    HeadacheCheckInRow(viewModel, state, inset = false)
                }
            }
            val care = selected.mapNotNull { s -> mensSymptomCare(s)?.let { s to it } }
            if (care.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(), glow = phaseColor) {
                    Text("💪 Care for today", color = HarmonyAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    care.forEach { (s, tip) ->
                        Spacer(Modifier.height(10.dp))
                        Text(s, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(tip, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }

            SectionHeader("Today's focus")
            Column(Modifier.padding(horizontal = 20.dp)) {
                phaseFocusOptions(phase).forEach { item ->
                    val isSelected = item in selectedFocusItems
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isSelected) HarmonyGoldButton.copy(alpha = 0.18f) else BgSurface)
                            .border(1.dp, if (isSelected) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                            .clickable { selectedFocusItems = if (isSelected) selectedFocusItems - item else selectedFocusItems + item }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .background(if (isSelected) HarmonyGoldButton else NeutralOverlay(0.1f), CircleShape)
                                .border(1.dp, if (isSelected) HarmonyGoldEdge else NeutralOverlay(0.2f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) Text("✓", color = HarmonyOnGold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(item, color = if (isSelected) TextPrimary else TextSecondary, fontSize = 14.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        1 -> {
            Spacer(Modifier.height(16.dp))
            var planTab by remember { mutableStateOf(0) }
            SectionHeader("Your ${phase.label} plan")
            GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(), glow = phaseColor) {
                Text(phase.tip, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("🏃 Move", "🥗 Nourish", "🧠 Mind").forEachIndexed { i, label ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (planTab == i) HarmonyGoldButton.copy(alpha = 0.25f) else NeutralOverlay(0.04f))
                                .border(1.dp, if (planTab == i) HarmonyGoldEdge else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { planTab = i }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = if (planTab == i) HarmonyAccent else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // The full plan comes with the Wellness plan; everyone sees today's first idea.
                val full = state.user.canUse(com.holysteps.app.data.Feature.MENS_HEALTH)
                when (planTab) {
                    0 -> MensBulletList(if (full) phase.moveIdeasToday() else phase.moveIdeasToday().take(1), phaseColor)
                    1 -> MensBulletList(if (full) phase.nourishTipsToday() else phase.nourishTipsToday().take(1), phaseColor)
                    else -> if (full) Text("💡 ${phase.mindsetTipToday()}", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium)
                }
                Spacer(Modifier.height(12.dp))
                if (!full) {
                    Box(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(HarmonyGoldButton.copy(alpha = 0.18f))
                            .clickable { viewModel.showPaywall(PaywallReason.MENS_HEALTH) }
                            .padding(10.dp)
                    ) {
                        Text("👑 See your whole plan: every move, meal and mindset idea, each day. Comes with Wellness.",
                            color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // New dads: postpartum depression in fathers and how to care for a new mom
            NewParentsEntryCard(
                title = "New dad, or a baby on the way?",
                subtitle = "Postpartum depression in moms and dads, how to care for her, and for yourself",
                onOpen = { onNavigate("new_parents") }
            )
            Spacer(Modifier.height(8.dp))
        }
        2 -> {
            Spacer(Modifier.height(16.dp))
            SectionHeader("This week")
            if (state.user.canUse(com.holysteps.app.data.Feature.MENS_HEALTH))
                CheckInComparison(state, MEN_CHECKIN_SYMPTOMS)
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ComfortCard(ComfortWords.word(ComfortWords.forWellness(state, state.wearForInsights()), todayEpochDay()), state.user.contentMode.isFaith)
                BodyTodayCard(state, onUnlock = { viewModel.showPaywall(PaywallReason.WEARABLE_INSIGHTS) })
            }
            Spacer(Modifier.height(12.dp))
            ReadinessCard(viewModel, state)
            Spacer(Modifier.height(12.dp))
            QuickLogCard(onNavigate)
            SectionHeader("Your numbers")
            MensStatRow(state = state, phaseColor = phaseColor)
            Spacer(Modifier.height(8.dp))
        }
        // Mental Health: Grace's talks, sessions and stories for men, and the private mood check.
        3 -> MindHubTab(viewModel, state, "men", onNavigate)
        else -> {
            Spacer(Modifier.height(16.dp))
            ToolSection("Track your body", listOf(
                ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Water, protein and real food, in a few taps") { onNavigate("food_water") },
                ToolItem(Icons.Default.FitnessCenter, Color(0xFFF59E0B), "Strength log", "Sets, reps, weight and your bests") { onNavigate("strength_log") },
                ToolItem(Icons.Default.VerifiedUser, HarmonyRingBody, "Checkups & self-checks", "What's due for your age, vaccines, warning signs") { onNavigate("men_care") },
                ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Blood pressure", "Log, trends, reminders and warning signs") { onNavigate("blood_pressure") },
                ToolItem(Icons.Default.MonitorHeart, PinkCycle, "Know your numbers", "Blood pressure, cholesterol, weight and check-ups") { onNavigate("numbers") },
                ToolItem(Icons.Default.Checklist, PurplePrimary, "Habits", "Drinks, caffeine, screens and smoking") { onNavigate("habits") },
            ))
            Spacer(Modifier.height(14.dp))
            // Men's Mental Health and the mood check live in their own tab, so they aren't listed here twice.
            ToolSection("Mind and family", listOf(
                ToolItem(Icons.Default.Favorite, Color(0xFFF472B6), "Support your partner's cycle", "Your partner's phase and how to love her well this week") { onNavigate("her_cycle") },
                ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Mind tracks", "Work pressure, anger, becoming a dad, purpose") { onNavigate("mind_tracks") },
                ToolItem(Icons.Default.Insights, Color(0xFF38BDF8), "About you", "What all of it says about you") { onNavigate("about_you") },
            ))
            Spacer(Modifier.height(8.dp))
        }
        }
        Spacer(Modifier.height(96.dp))
    }
}

/** Two-per-row tappable chips, the same look as the Cycle tab's symptom grid. */
@Composable
private fun MensChipRows(symptoms: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    symptoms.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { symptom ->
                val isSel = symptom in selected
                Box(
                    Modifier.weight(1f).padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                        .border(1.dp, if (isSel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .clickable { onToggle(symptom) }
                        .padding(vertical = 11.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) { Text((if (isSel) "✓ " else "") + symptom, color = if (isSel) TextPrimary else TextSecondary, fontSize = 12.sp) }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Practical, non-diagnostic care for what a man logged today; warning signs say when to get help. */
internal fun mensSymptomCare(symptom: String): String? = when {
    "Tired" in symptom -> "An earlier bedtime, a short walk in daylight and water through the day help most. Tiredness that lasts for weeks is worth a check-up."
    "Headache" in symptom -> "Drink water, rest your eyes from screens and try a cool cloth on your forehead. A sudden, severe headache, or one with weakness or confusion, means call your local emergency number."
    "Back pain" in symptom -> "Keep moving gently: a short walk and easy stretches usually help more than bed rest. See a doctor for numbness, leg weakness or pain after a fall."
    "Sore muscles" in symptom -> "Light movement, a warm shower and protein with your next meal help recovery. Keep today's training easy."
    "Stressed" in symptom -> "Breathe in for 4 and out for 6, for two minutes. A 10-minute walk lowers stress for hours afterward."
    "Irritable" in symptom -> "Give yourself extra margin today. Food, water and a short walk often take the edge off. Ask what's underneath it."
    "Poor sleep" in symptom -> "Keep the same wake time tomorrow, get daylight early, have caffeine before noon only and put the phone away 30 minutes before bed."
    "Run down" in symptom -> "Rest, fluids and simple food. If you have a fever over 100.4°F or it lasts more than a few days, check in with your doctor."
    else -> null
}

@Composable
private fun MensStatRow(state: AppState, phaseColor: Color) {
    Row(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        listOf(
            Triple("👟", "Steps", "${state.todaySteps}"),
            Triple("⚡", "Walk streak", "${state.walkStreakDays}d"),
            Triple("🏆", "Points", "${state.user.rewardPoints}")
        ).forEach { (emoji, label, value) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(14.dp))
                    .background(NeutralOverlay(0.03f))
                    .border(1.dp, NeutralOverlay(0.07f), RoundedCornerShape(14.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(emoji, fontSize = 20.sp)
                Spacer(Modifier.height(4.dp))
                Text(value, color = phaseColor.readable(), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(label, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

/** Dot-bulleted list for the Move/Nourish plan card — mirrors CycleScreen's PlanBulletList. */
@Composable
private fun MensBulletList(items: List<String>, dotColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = dotColor.readable(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(item, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

private fun phaseFocusOptions(phase: MensPhase): List<String> = when (phase) {
    MensPhase.PEAK -> listOf(
        "Hit my step goal — no excuses",
        "One hard conversation I've been avoiding",
        "Deep work block — 90 minutes, no distractions",
        "Train with intensity today"
    )
    MensPhase.BUILD -> listOf(
        "Consistent, steady pace on all tasks",
        "Invest in a relationship that matters",
        "Build a habit — repeat yesterday's discipline",
        "Morning routine + evening wind-down"
    )
    MensPhase.REST -> listOf(
        "Active recovery — walk, stretch, breathe",
        "Listen more than I speak today",
        "Journal — what this week taught me",
        "Be fully present with family or friends"
    )
    MensPhase.RESET -> listOf(
        "Full rest — no striving today",
        "Reflect on the week: wins and lessons",
        "Recharge — music, time outdoors, gratitude",
        "Plan next week with priorities first"
    )
}


@Composable
internal fun CheckInComparison(state: com.holysteps.app.data.AppState, allowed: List<String>) {
    val today = java.time.LocalDate.now()
    val days = state.symptomHistory.filter { it.date in today.minusDays(27).toString()..today.toString() }
        .groupBy { it.date }.mapValues { (_, logs) -> logs.flatMap { it.symptoms }.intersect(allowed.toSet()) }
        .filterValues { it.isNotEmpty() }
    val current = days.filterKeys { it >= today.minusDays(13).toString() }.values
    val prior = days.filterKeys { it < today.minusDays(13).toString() }.values
    if (current.size < 3 || prior.size < 3) return
    val top = allowed.distinct().sortedByDescending { tag -> current.count { tag in it } }
        .filter { tag -> current.count { tag in it } >= 2 }.take(3)
    if (top.isEmpty()) return
    Column(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Days logged · latest 14 vs previous 14", color = TextPrimary, fontSize = 14.sp)
        top.forEach { tag ->
            Text("$tag · ${current.count { tag in it }}/${current.size} vs ${prior.count { tag in it }}/${prior.size}",
                color = TextMuted, fontSize = 13.sp)
        }
        Text("Only days with check-ins are counted.", color = TextMuted, fontSize = 12.sp)
    }
}
