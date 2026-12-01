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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

@Composable
fun ProfileScreen(viewModel: AppViewModel, state: AppState) {
    val scrollState = rememberScrollState()
    val name = state.user.name.ifBlank { "Sister" }
    val initials = name.take(2).uppercase()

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
                .background(Brush.verticalGradient(listOf(Color(0xFF1A0A2E), BgDark)))
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 32.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                // Avatar
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            Brush.linearGradient(listOf(PurplePrimary, Color(0xFF7C3AED))),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(initials, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                Text(name, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("HolySteps Member", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(16.dp))

                // Stats row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    ProfileStat("👣", "${state.user.stepGoal}", "Step Goal")
                    ProfileStat("🔥", "${state.prayerStreakDays}", "Streak")
                    ProfileStat("⭐", "${state.user.rewardPoints}", "Points")
                    ProfileStat("🌸", "${state.user.cycleLength}d", "Cycle")
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Settings sections
        SectionHeader("My Goals")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("👣", "Daily Step Goal", "${state.user.stepGoal} steps", PurplePrimary)
            SettingsItem("🌸", "Cycle Length", "${state.user.cycleLength} days", Color(0xFFEC4899))
            SettingsItem("📆", "Period Length", "${state.user.periodLength} days", Color(0xFFEC4899))
        }

        Spacer(Modifier.height(16.dp))

        SectionHeader("Wellness")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("📖", "Bible Reading Plan", "One Year Plan", Color(0xFFF59E0B))
            SettingsItem("🙏", "Prayer Reminders", "Morning & Evening", PurplePrimary)
            SettingsItem("💪", "Fitness Integration", "Step Counter Active", GreenPrimary)
        }

        Spacer(Modifier.height(16.dp))

        SectionHeader("About")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("ℹ️", "App Version", "1.0.0", TextMuted)
            SettingsItem("📋", "Terms of Service", "", TextMuted)
            SettingsItem("🔒", "Privacy Policy", "", TextMuted)
        }

        Spacer(Modifier.height(16.dp))

        // Verse
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🌸", fontSize = 24.sp)
                Column {
                    Text(
                        "\"She is clothed with strength and dignity; she can laugh at the days to come.\"",
                        color = TextPrimary, fontSize = 13.sp, lineHeight = 20.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("— Proverbs 31:25", color = PurpleLight, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun ProfileStat(emoji: String, value: String, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(emoji, fontSize = 18.sp)
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text(label, color = TextMuted, fontSize = 10.sp)
    }
}

@Composable
private fun SettingsItem(emoji: String, title: String, value: String, accentColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF1A1035))
            .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(12.dp))
            .clickable {}
            .padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(accentColor.copy(alpha = 0.1f), RoundedCornerShape(8.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 16.sp)
            }
            Text(title, color = TextPrimary, fontSize = 14.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (value.isNotEmpty()) Text(value, color = TextMuted, fontSize = 12.sp)
            Text("›", color = TextMuted, fontSize = 18.sp)
        }
    }
}
