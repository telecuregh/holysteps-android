package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.UpgradeMoment
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/**
 * The upgrade card shown at a good moment (UpgradeMoments decides when). A celebration first, the offer second:
 * the free week while it is unused, otherwise the plans. Tapping outside or "Not now" closes it for good.
 */
@Composable
fun MomentOfferSheet(moment: UpgradeMoment, state: AppState, onAccept: () -> Unit, onDismiss: () -> Unit) {
    val pop = remember(moment.kind) { Animatable(0.85f) }
    LaunchedEffect(moment.kind) { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy)) }
    val noRipple = remember { MutableInteractionSource() }

    Box(
        Modifier.fillMaxSize().background(Color(0xB3000000))
            .clickable(interactionSource = noRipple, indication = null, onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Column(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .background(SolidSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .clickable(interactionSource = noRipple, indication = null) { }      // taps inside don't close it
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 22.dp)
                .padding(bottom = 72.dp),      // clear of the tab bar, which draws on top of this sheet
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(Modifier.width(40.dp).height(4.dp).clip(RoundedCornerShape(2.dp)).background(NeutralOverlay(0.18f)))
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.size(76.dp).scale(pop.value).clip(CircleShape)
                    .background(Brush.radialGradient(listOf(HarmonyGoldButton.copy(alpha = 0.32f), Color.Transparent)))
                    .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.45f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Text(moment.emoji, fontSize = 38.sp) }
            Spacer(Modifier.height(10.dp))
            Text(moment.title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center)
            HarmonyItalicAccent(
                text = "a deeper rhythm awaits",
                fontSize = 18,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(moment.body, color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))

            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyRingFaith,
                warm = true
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (moment.offerTrial) "FREE FOR 7 DAYS" else "WITH A PLAN", color = HarmonyAccent, fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold, letterSpacing = 1.4.sp)
                    moment.unlocks.forEach { line ->
                        Row(verticalAlignment = Alignment.Top) {
                            Text("✓", color = HarmonyRingBody, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Text(line, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            Button(
                onClick = onAccept, enabled = !state.trialBusy,
                modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) {
                Text(
                    when { state.trialBusy -> "Starting…"; moment.offerTrial && state.trialBlocked == null -> "Start my free week"; else -> "See the plans" },
                    color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 16.sp
                )
            }
            if (moment.offerTrial) state.trialBlocked?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            state.trialMessage?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Warning, fontSize = 13.sp, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onDismiss) {
                Text("Not now", color = TextMuted, fontSize = 14.sp)
            }
            if (moment.offerTrial) Text("No card needed. After 7 days you're back on the free app, with everything you saved.",
                color = TextSubtle, fontSize = 11.sp, textAlign = TextAlign.Center)
        }
    }
}
