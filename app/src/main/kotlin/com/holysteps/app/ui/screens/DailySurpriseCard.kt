package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.DailySurprise
import com.holysteps.app.data.todayStepTarget
import com.holysteps.app.data.MEMORY_VERSES
import com.holysteps.app.data.Sermons
import com.holysteps.app.data.todayString
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/** The daily surprise on Home: three habits to finish, then a gift box to open. */
@Composable
fun DailySurpriseCard(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    val faith = state.user.contentMode.isFaith
    val p = DailySurprise.progress(state)
    val today = todayString()
    val opened = state.surpriseDate == today
    val gift = if (opened) DailySurprise.Gift.decode(state.surpriseGift) else null
    var verseCard by remember { mutableStateOf<com.holysteps.app.ui.VerseCard?>(null) }
    verseCard?.let { c -> com.holysteps.app.ui.VerseImageDialog(c, onDismiss = { verseCard = null }) }

    val wiggle by rememberInfiniteTransition(label = "box").animateFloat(
        initialValue = -6f, targetValue = 6f, animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse), label = "w")

    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
                    .background(if (p.ready && !opened) HarmonyGoldButton else BgSurface)
                    .border(1.dp, HarmonyGoldEdge.copy(alpha = if (p.ready) 0.8f else 0.3f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    if (opened) giftEmoji(gift) else "🎁", fontSize = 28.sp,
                    modifier = if (p.ready && !opened) Modifier.rotate(wiggle).scale(1.08f) else Modifier
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    when { opened -> "Today's surprise"; p.ready -> "Your surprise is ready!"; else -> "Today's surprise" },
                    color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold
                )
                Text(
                    when {
                        opened -> giftLine(gift, faith)
                        p.ready -> "Tap to open it."
                        else -> "Finish all three to open it · ${p.done} of 3"
                    },
                    color = if (p.ready && !opened) GoldText else TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
        if (!opened) {
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SurpriseChip(if (faith) "🙏 Pray" else "🌿 Practice", p.first, Modifier.weight(1f)) { onNavigate("faith") }
                SurpriseChip(if (faith) "📖 Bible" else "📖 Reflect", p.second, Modifier.weight(1f)) { onNavigate(if (faith) "bible" else "audio") }
                SurpriseChip(run { val t = runCatching { state.todayStepTarget() }.getOrDefault(state.user.stepGoal); if (t <= 0) "👟 Rest day" else "👟 ${"%,d".format(minOf(state.todaySteps, t))} / ${"%,d".format(t)}" }, p.steps, Modifier.weight(1f)) { onNavigate("walk") }
            }
        }
        if (p.ready && !opened) {
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HarmonyGoldButton)
                    .clickable { viewModel.openDailySurprise() }.padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) { Text("Open my surprise", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
        }
        if (opened && gift != null) {
            when (gift.kind) {
                DailySurprise.Kind.VERSE -> MEMORY_VERSES.firstOrNull { it.id == gift.ref }?.let { v ->
                    Spacer(Modifier.height(10.dp))
                    Text("“${v.text}”", color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                    Text(v.reference, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    SurpriseLink("Make it a picture to share →") { verseCard = com.holysteps.app.ui.VerseCard(v.text, v.reference, "KJV") }
                }
                DailySurprise.Kind.SERMON -> com.holysteps.app.data.sanctuaryJourneyById(gift.ref)?.let { s ->
                    Spacer(Modifier.height(10.dp))
                    Text(s.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(s.subtitle, color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    SurpriseLink("Listen now →") { onNavigate("sanctuary/${s.id}") }
                }
                else -> {}
            }
            Spacer(Modifier.height(6.dp))
            Text("A new surprise waits tomorrow.", color = TextSubtle, fontSize = 11.sp)
        }
    }
}

private fun giftEmoji(g: DailySurprise.Gift?): String = when (g?.kind) {
    DailySurprise.Kind.POINTS -> "⭐"; DailySurprise.Kind.VERSE -> "📜"; DailySurprise.Kind.SERMON -> "🎧"
    DailySurprise.Kind.SHIELD -> "🛡️"; null -> "🎁"
}

private fun giftLine(g: DailySurprise.Gift?, faith: Boolean): String = when (g?.kind) {
    DailySurprise.Kind.POINTS -> if (g.points >= 50) "A rare one: +${g.points} points!" else "+${g.points} bonus points"
    DailySurprise.Kind.VERSE -> "A verse to keep and share"
    DailySurprise.Kind.SERMON -> if (faith) "This week's sermon" else "A session picked for you"
    DailySurprise.Kind.SHIELD -> "A free Streak Shield. It protects your streak if you miss a day."
    null -> "Opened"
}

@Composable
private fun SurpriseChip(label: String, done: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(10.dp))
            .background(if (done) GreenText.copy(alpha = 0.16f) else BgSurface)
            .border(1.dp, if (done) GreenText.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(enabled = !done, onClick = onClick).padding(vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(if (done) "${com.holysteps.app.i18n.tr(label)} ✓" else label, color = if (done) GreenText else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun SurpriseLink(label: String, onClick: () -> Unit) =
    Text(label, color = HarmonyPeachItalic, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClick))
