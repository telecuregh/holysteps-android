package com.holysteps.app.ui.screens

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

@Composable
fun HomeScreen(viewModel: AppViewModel, state: AppState) {
    val scrollState = rememberScrollState()
    val name = state.user.name.ifBlank { "Sister" }
    val phaseColor = Color(android.graphics.Color.parseColor(state.cyclePhase.colorHex))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color(0xFF1A0A2E), BgDark))
                )
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 24.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            getGreeting(name),
                            color = TextPrimary,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Walk in faith today 🙏",
                            color = TextMuted,
                            fontSize = 13.sp
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(phaseColor.copy(alpha = 0.2f), CircleShape)
                            .border(2.dp, phaseColor.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(state.cyclePhase.emoji, fontSize = 20.sp)
                    }
                }

                Spacer(Modifier.height(20.dp))

                // Stat rings row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatRing(
                        progress = (state.todaySteps.toFloat() / state.user.stepGoal).coerceIn(0f, 1f),
                        size = 90.dp,
                        color = GreenPrimary,
                        value = formatSteps(state.todaySteps),
                        label = "Steps",
                        strokeWidth = 10f
                    )
                    StatRing(
                        progress = if (state.prayerStreakDays > 0) 1f else 0f,
                        size = 90.dp,
                        color = PurplePrimary,
                        value = "${state.prayerStreakDays}",
                        label = "Prayer Streak",
                        strokeWidth = 10f
                    )
                    StatRing(
                        progress = (state.currentCycleDay.toFloat() / state.user.cycleLength),
                        size = 90.dp,
                        color = phaseColor,
                        value = "Day ${state.currentCycleDay}",
                        label = "Cycle",
                        strokeWidth = 10f
                    )
                }
            }
        }

        // Cycle phase banner
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(phaseColor.copy(alpha = 0.15f))
                .border(1.dp, phaseColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(state.cyclePhase.emoji, fontSize = 24.sp)
            Column {
                Text(state.cyclePhase.label, color = phaseColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("Day ${state.currentCycleDay} of ${state.user.cycleLength}", color = TextMuted, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(16.dp))

        // Daily verse
        SectionHeader("Today's Verse 📖")
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
            Text(
                "\"${state.dailyVerse.text}\"",
                color = TextPrimary,
                fontSize = 15.sp,
                lineHeight = 24.sp,
                fontStyle = FontStyle.Italic
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "— ${state.dailyVerse.reference}",
                color = PurpleLight,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(16.dp))

        // AI Insight
        InsightBubble(
            text = getCycleInsight(state),
            accentColor = phaseColor
        )

        Spacer(Modifier.height(16.dp))

        // Module grid
        SectionHeader("My Journey")
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModuleCard(
                emoji = "👣",
                title = "Steps",
                subtitle = "${formatSteps(state.todaySteps)} / ${formatSteps(state.user.stepGoal)}",
                color = GreenPrimary,
                modifier = Modifier.weight(1f)
            )
            ModuleCard(
                emoji = "🙏",
                title = "Prayer",
                subtitle = "${state.prayerStreakDays} day streak",
                color = PurplePrimary,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ModuleCard(
                emoji = "📖",
                title = "Bible",
                subtitle = "Day ${state.bibleReadingDay}",
                color = Color(0xFFF59E0B),
                modifier = Modifier.weight(1f)
            )
            ModuleCard(
                emoji = "🌸",
                title = "Cycle",
                subtitle = state.cyclePhase.label,
                color = phaseColor,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(16.dp))

        // Reward points teaser
        SectionHeader("Rewards 🏆")
        Row(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF7C3AED), Color(0xFF5B21B6))
                    )
                )
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("${state.user.rewardPoints}", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("HolySteps Points", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("🌟", fontSize = 32.sp)
                Text("View Rewards →", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun ModuleCard(
    emoji: String, title: String, subtitle: String,
    color: Color, modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1035))
            .border(1.dp, color.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
            .padding(14.dp)
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.height(8.dp))
        Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(subtitle, color = TextMuted, fontSize = 11.sp)
    }
}

private fun getGreeting(name: String): String {
    val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning, $name"
        hour < 17 -> "Good afternoon, $name"
        else -> "Good evening, $name"
    }
}

private fun formatSteps(steps: Int): String {
    return if (steps >= 1000) "${steps / 1000}.${(steps % 1000) / 100}k" else steps.toString()
}

private fun getCycleInsight(state: AppState): String {
    return when (state.cyclePhase) {
        com.holysteps.app.data.CyclePhase.MENSTRUAL ->
            "Rest and restore today. Your body is doing important work. Gentle walks and prayer will carry you through."
        com.holysteps.app.data.CyclePhase.FOLLICULAR ->
            "Your energy is rising! This is a great time to set new goals and push your step count higher."
        com.holysteps.app.data.CyclePhase.OVULATION ->
            "Peak energy phase — you can do more today. Celebrate your strength and commit those extra steps to God."
        com.holysteps.app.data.CyclePhase.LUTEAL ->
            "Be gentle with yourself this week. Focus on consistency over intensity in your walk and prayer time."
    }
}
