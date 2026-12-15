package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.util.Calendar

@Composable
fun AboutYouScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val isMale = state.user.gender == UserGender.MALE
    val isFemale = state.user.gender == UserGender.FEMALE
    val postMeno = state.isPostMenopause()
    val checkIn = state.todayCheckIn
    val picture by produceState<Pair<List<WholeYou.Finding>, List<String>>?>(null,
        state.checkIns, state.stepHistory, state.activeDays, state.journalEntries, state.walkRecords, state.coachLog,
        state.headaches, state.bodyDays, state.periodStarts, state.sanctuaryLog) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val found = WholeYou.analyze(context, state).first
                found to WholeYou.storyFor(context, state, found.firstOrNull())
            }.getOrNull()
        }
    }
    val name = state.user.name.ifBlank { "you" }

    DetailScreen("YOU", "About $name", "Everything you do in HolySteps, joined up into one picture of you. Private, on this phone.", HarmonyPeachItalic, onBack) {

        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Your week", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            val story = picture?.second
            if (story == null) Text("Putting your week together…", color = TextMuted, fontSize = 14.sp)
            else story.forEach { line ->
                Text(line, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp, modifier = Modifier.padding(vertical = 2.dp))
            }
            val next = picture?.first?.firstOrNull { it.lever }?.suggestion
            if (next != null) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(HarmonyGoldButton.copy(alpha = 0.14f))
                        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.30f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text("Try this", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        Text(next, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))

        SectionHeader("Your day so far")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            TruthLabel("MEASURED")
            Text(if (state.todaySteps > 0) "HolySteps counted ${"%,d".format(state.todaySteps)} steps today." else "No steps have been measured yet today.",
                color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
            Spacer(Modifier.height(14.dp))
            TruthLabel("REPORTED BY YOU")
            Text(if (state.prayerDone.any { it }) (if (faith) "You recorded prayer today." else "You completed a practice today.")
                else (if (faith) "No prayer has been recorded yet today." else "No practice has been recorded yet today."),
                color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(8.dp))
            if (checkIn != null) {
                Text(feelingSentence(checkIn, faith), color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                if (checkIn.symptoms.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("You noted: ${checkIn.symptoms.joinToString(", ").lowercase()}.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            } else if (state.checkInDoneToday) {
                Text("You checked in today. Add how you're feeling and anything you noticed to see more here.",
                    color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(10.dp))
                PlainButton("Add more") { viewModel.openCheckIn() }
            } else {
                Text("You haven't checked in today. It takes 30 seconds and makes everything on this page about you.",
                    color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(10.dp))
                PlainButton("Check in now") { viewModel.openCheckIn() }
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("What you're going through")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)
            when {
                isMale -> {
                    val p = state.mensPhase
                    Stage("Today's readiness: ${p.label}", p.tip)
                    LinkLine("See today's plan") { onNavigate("mens_health") }
                }
                postMeno -> {
                    val v = vitalityFocusFor(dow)
                    Stage("Today's focus: ${v.label}", v.description)
                    LinkLine("See your Vitality plan") { onNavigate("vitality") }
                }
                isFemale && state.user.cycleGoal == CycleGoal.PREGNANT ->
                    { Stage("You're pregnant", "Your cycle predictions are paused. The Cycle tab shows your pregnancy week and what to expect."); LinkLine("Open Cycle") { onNavigate("cycle") } }
                isFemale && state.user.cycleGoal == CycleGoal.POSTPARTUM ->
                    { Stage("You've just had a baby", "Your body and mood are adjusting. Baby blues are common in the first two weeks; if low moods last longer, the New parents check-in can help."); LinkLine("Open New parents") { onNavigate("new_parents") } }
                isFemale && state.isPerimenopause() ->
                    { Stage("Perimenopause", "Cycles can shift and symptoms can come and go. Logging how you feel helps you and your doctor see the pattern."); LinkLine("Open Cycle") { onNavigate("cycle") } }
                isFemale && state.user.lastPeriodStart.isNotBlank() -> {
                    val plan = remember(state.cyclePhase) { phasePlan(state.cyclePhase) }
                    Stage("Day ${state.currentCycleDay} · ${state.cyclePhase.label} phase", plan.whyFeel)
                    LinkLine("See your ${state.cyclePhase.label} plan") { onNavigate("cycle") }
                }
                isFemale -> {
                    Stage("Your cycle isn't set up yet", "Log the first day of your last period and this will explain what your body is doing each day.")
                    LinkLine("Set up Cycle") { onNavigate("cycle") }
                }
                else -> Stage("Tell us a little about you", "Add your details in Profile and this will explain what your body is going through each day.")
            }
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader("What we've noticed")
        WholeYouSection(state)

        Spacer(Modifier.height(20.dp))
        ToolSection("Look deeper", listOfNotNull(
            ToolItem(Icons.Default.Insights, HarmonyGoldEdge, "Your Daily Truth", "One useful next step") { onNavigate("daily_truth") },
            ToolItem(Icons.Default.Summarize, HarmonyPeachItalic, "Your week", "Body, sleep, mind and ${if (faith) "faith" else "peace"} together") { onNavigate("weekly_report") },
            ToolItem(Icons.Default.ShowChart, HarmonyRingFaith, "Life & wellness trends", "Mood, energy and sleep over time") { onNavigate("trends") },
            ToolItem(Icons.Default.Bolt, HarmonyRingBody, "Body energy", "How ready your body is today") { onNavigate("body") },
            if (isFemale && !postMeno) ToolItem(Icons.Default.Insights, HarmonyRingCycle, "Cycle insights", "Predictions and your patterns") { onNavigate("cycle") } else null,
        ))
    }
}

@Composable
private fun TruthLabel(text: String) {
    Text(text, color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.1.sp)
    Spacer(Modifier.height(5.dp))
}

private fun feelingSentence(c: DailyCheckIn, faith: Boolean): String {
    fun word(v: Int) = when (v) { 1 -> "very low"; 2 -> "low"; 3 -> "okay"; 4 -> "good"; else -> "great" }
    val sleep = when (c.sleep) { "poor" -> " You slept poorly."; "okay" -> " You slept okay."; "great" -> " You slept well."; else -> "" }
    return "Today you said your mood is ${word(c.mood)}, your energy is ${word(c.energy)}, and your ${if (faith) "peace with God" else "sense of peace"} is ${word(c.peace)}.$sleep"
}

@Composable
private fun Stage(title: String, body: String) {
    Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(6.dp))
    Text(body, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
}

@Composable
private fun LinkLine(label: String, onClick: () -> Unit) {
    Spacer(Modifier.height(8.dp))
    Text("$label ›", color = GoldText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp))
}

@Composable
private fun PlainButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(14.dp)).background(HarmonyGoldButton)
            .clickable(role = Role.Button, onClick = onClick).heightIn(min = 44.dp).padding(horizontal = 18.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = HarmonyOnGold, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun AboutYouCard(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val picture by produceState<Pair<String, String?>?>(null, state.checkIns, state.stepHistory, state.activeDays, state.journalEntries, state.walkRecords, state.headaches) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching {
                val found = WholeYou.analyze(context, state).first
                val story = WholeYou.storyFor(context, state, found.firstOrNull())
                (story.lastOrNull { it.startsWith("The clearest") } ?: story.first()) to found.firstOrNull { it.lever }?.suggestion
            }.getOrNull()
        }
    }
    GlassCard(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clickable(role = Role.Button, onClickLabel = "Open About you") { onNavigate("about_you") }
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("About you", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("See all ›", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        Text(picture?.first ?: "Putting your picture together…", color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp)
        picture?.second?.let {
            Spacer(Modifier.height(8.dp))
            Text("Try this: $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
