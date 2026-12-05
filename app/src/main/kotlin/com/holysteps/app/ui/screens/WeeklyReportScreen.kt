package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.SleepSoundStore
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

private val Gold = Color(0xFFFBBF24)

/** The weekly whole-person report: body, sleep, mind and faith together, and what helps this person most. */
@Composable
fun WeeklyReportScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val stored by SleepSoundStore.nights.collectAsState()
    val nights = stored ?: remember { SleepSoundStore.load(context) }
    val report = remember(state, nights) { state.weeklyReport(nights) }
    val unlocked = state.user.canUse(Feature.TRENDS)
    val faith = state.user.contentMode.isFaith

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Box(Modifier.fillMaxWidth().background(headerBrush(Brush.verticalGradient(listOf(Color(0xFF2A1F05), BgDark)))).padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Column {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(6.dp))
                Text("📋 YOUR WEEK", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("The whole you", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.height(4.dp))
                Text("Body, sleep, mind and ${if (faith) "faith" else "peace"} from the last 7 days, and what helps you most, found from your own days. Worked out on your phone.",
                    color = Color(0xFFFEF3C7), fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Gold.copy(alpha = 0.10f)) {
            Text("🎯 Your focus", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(report.focus, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }

        if (!report.hasEnough) {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
                Text("Your report fills in as you go. Check in each day, take a calm check, and connect a ring or watch for sleep.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Text("Check in now ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(6.dp)).clickable { viewModel.openCheckIn() }.padding(vertical = 4.dp))
            }
        }

        report.sections.forEach { s ->
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    com.holysteps.app.ui.components.EmojiLineIcon(s.emoji, tint = GoldText, size = 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(s.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
                }
                Spacer(Modifier.height(4.dp))
                s.lines.forEach { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 1.dp)) }
            }
        }

        GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()) {
            Text("What helps you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            when {
                !unlocked -> {
                    Text("HolySteps compares your own days, like your mood on walk days vs other days, or your sleep after morning light, to show what really works for you.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Text("Unlock what helps you", color = Gold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).clickable { viewModel.showPaywall(PaywallReason.TRENDS) }.padding(vertical = 4.dp))
                }
                report.helps.isEmpty() -> Text("Not enough days yet. After a few weeks of check-ins, the patterns that matter to you will show here.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                else -> report.helps.forEach { Text("• $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 2.dp)) }
            }
        }

        Text("More detail ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp).clip(RoundedCornerShape(6.dp)).clickable { onNavigate("trends") }.padding(vertical = 4.dp))
        Text("Patterns from your own logs, not medical advice. They show what goes together for you, not what causes what.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
    }
}
