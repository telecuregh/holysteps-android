package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/** Bible studies read by Grace: start-here card, one topic group at a time, each study opening in the Sanctuary player. */
@Composable
fun BibleStudiesScreen(state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit, onPaywall: () -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { BibleStudies.init(context) }
    val all = BibleStudies.ALL
    val full = state.user.canUse(Feature.SANCTUARY_FULL)
    var group by rememberSaveable { mutableStateOf(BibleStudies.GROUPS.first()) }
    fun open(j: SanctuaryJourney) { if (j.premium && !full) onPaywall() else onNavigate("sanctuary/${j.id}") }

    LazyColumn(Modifier.fillMaxSize().background(BgDark), contentPadding = PaddingValues(bottom = 80.dp)) {
        item {
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 8.dp)) {
                Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
                Spacer(Modifier.height(8.dp))
                Text("DEEP STUDY & HERITAGE", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                Text("Guided Bible studies", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                Text("${all.size} studies, read by Grace. King James Version. A question after each passage, then takeaways and a prayer.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        item {
            val start = all.filter { it.journey.id in BibleStudies.FREE }
            if (start.isNotEmpty()) GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), warm = true) {
                Text("START HERE · FREE", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.2.sp)
                start.forEach { s ->
                    Row(Modifier.fillMaxWidth().clickable { open(s.journey) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.journey.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                            Text("${s.journey.subtitle} · ${s.minutes} min", color = TextMuted, fontSize = 12.sp)
                        }
                        Text("▶", color = HarmonyAccent, fontSize = 18.sp)
                    }
                }
            }
        }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BibleStudies.GROUPS.filter { g -> all.any { it.group == g } }.forEach { g ->
                    val on = g == group
                    Text(g, color = if (on) Color.White else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) PurplePrimary else NeutralOverlay(0.06f))
                            .clickable { group = g }.padding(horizontal = 14.dp, vertical = 7.dp))
                }
            }
        }
        items(all.filter { it.group == group }, key = { it.journey.id }) { s ->
            val locked = s.journey.premium && !full
            val done = s.journey.id in state.audioSessionCompleted
            Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.06f), RoundedCornerShape(14.dp)).then(if (locked) Modifier.lockedLook(com.holysteps.app.data.PaywallReason.PREMIUM_JOURNEY) else Modifier.clickable { open(s.journey) }).padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.journey.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(s.journey.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2)
                    Text("${s.minutes} min", color = TextSubtle, fontSize = 11.sp)
                }
                Text(when { done -> "✓"; locked -> com.holysteps.app.data.Feature.SANCTUARY_FULL.lockLabel(); else -> "▶" }, color = if (locked) TextMuted else PurpleText, fontSize = if (locked) 11.sp else 16.sp)
            }
        }
        item {
            Text("Scripture is from the King James Version, read word for word. Write your answers to each study's questions in your Faith Journal.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(20.dp))
        }
    }
}
