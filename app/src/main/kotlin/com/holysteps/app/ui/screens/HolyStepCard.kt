package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.LivingHome
import com.holysteps.app.ui.components.EmojiLineIcon
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * Picks one useful action from the four-part daily plan. Care wins on a hard day; otherwise the choice follows the
 * person's day. The ordering is stable, so reopening Home never makes the recommendation jump around.
 */
internal fun chooseHolyStep(
    steps: List<LivingHome.Step>,
    hour: Int,
    careFirst: Boolean,
): LivingHome.Step? {
    val open = steps.filterNot { it.done }
    if (open.isEmpty()) return null
    val order = when {
        careFirst -> listOf(LivingHome.StepKind.CARE, LivingHome.StepKind.FAITH, LivingHome.StepKind.MOVE, LivingHome.StepKind.LEARN)
        hour < 11 -> listOf(LivingHome.StepKind.FAITH, LivingHome.StepKind.MOVE, LivingHome.StepKind.LEARN, LivingHome.StepKind.CARE)
        hour < 17 -> listOf(LivingHome.StepKind.MOVE, LivingHome.StepKind.CARE, LivingHome.StepKind.LEARN, LivingHome.StepKind.FAITH)
        else -> listOf(LivingHome.StepKind.CARE, LivingHome.StepKind.LEARN, LivingHome.StepKind.FAITH, LivingHome.StepKind.MOVE)
    }
    return order.firstNotNullOfOrNull { kind -> open.firstOrNull { it.kind == kind } } ?: open.first()
}

/** The signature Home action: one clear next step, using the real plan and completion state underneath it. */
@Composable
internal fun HolyStepCard(step: LivingHome.Step?, faith: Boolean, onOpen: (String) -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val title = step?.title ?: if (faith) "Begin today with one short prayer" else "Begin today with one small step"
    val subtitle = step?.subtitle ?: "One step at a time"
    val route = step?.route ?: "faith"
    Box(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(shape)
            .background(Brush.linearGradient(listOf(HarmonyGoldButton.copy(alpha = 0.24f), BgSurface, GreenPrimary.copy(alpha = 0.10f))))
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.58f), shape)
            .clickable { onOpen(route) }
            .padding(18.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(42.dp).clip(CircleShape).background(HarmonyGoldButton.copy(alpha = 0.18f))
                        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.52f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    EmojiLineIcon(step?.emoji ?: "👣", route = route, tint = HarmonyPeachItalic, size = 22.dp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("HolySteps", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                        Text("  ·  ", color = TextSubtle, fontSize = 11.sp)
                        Text("Today", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    }
                    Text(title, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                }
                Box(
                    Modifier.size(38.dp).clip(CircleShape).background(HarmonyGoldButton),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Start", tint = HarmonyOnGold, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(subtitle, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            Text("One step at a time", color = TextMuted, fontSize = 11.sp)
        }
    }
}
