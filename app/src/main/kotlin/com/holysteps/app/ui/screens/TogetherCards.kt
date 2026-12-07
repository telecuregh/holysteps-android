package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.health.HealthLogic
import com.holysteps.app.health.Readiness
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

// Cards that tie the app together: a word for the moment, what the ring or watch says about today next to the body's
// rhythm, and today's devotional chosen for the week of the cycle. Used on the Cycle, Fitness, men's health and
// Vitality tabs.

/** A verse and a line of comfort for what today is like (Wellness mode: the line only). */
@Composable
fun ComfortCard(word: ComfortWord, faith: Boolean, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        glow = HarmonyGoldButton,
        warm = true
    ) {
        Text(if (faith) "💛 A word for today" else "💛 For today", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        val v = word.verse
        if (faith && v != null) {
            Text("“${v.verse}”", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            Text("${v.reference} (KJV)", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(6.dp))
        }
        Text(word.text(faith), color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
    }
}

/** A short, general note on how sleep and heart numbers tend to move with this person's rhythm. Not medical advice. */
internal fun rhythmNote(state: AppState): String? {
    if (state.user.gender == UserGender.MALE) return null
    if (state.isPostMenopause()) return "Good sleep and steady movement do more for energy than any single workout."
    if (!state.hasCycleData()) return null
    return when (state.cyclePhase) {
        CyclePhase.MENSTRUAL -> "Sleep can be lighter around a period. An earlier night and something warm may help."
        CyclePhase.FOLLICULAR -> "Many women recover faster this week, so a good night is a green light for a stronger walk."
        CyclePhase.OVULATION -> "Energy often peaks around now. If you slept well, it's a good day to push a little."
        CyclePhase.LUTEAL -> "Resting heart rate often runs a few beats higher in the second half of the cycle, so a small rise this week is common."
    }
}

/**
 * What the ring or watch says about today, next to the body's rhythm. Shows the numbers when the plan includes sleep
 * and heart insights; a short invitation when a ring or watch is connected but they aren't included; nothing otherwise.
 */
@Composable
fun BodyTodayCard(state: AppState, onUnlock: () -> Unit, modifier: Modifier = Modifier) {
    val snap = state.health ?: return
    val wear = state.wearForInsights()
    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .then(if (wear == null) Modifier.clickable(onClick = onUnlock) else Modifier),
        glow = HarmonyRingBody
    ) {
        Text("⌚ Your body today", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        if (wear == null) {
            if (snap.sleep != null || snap.restingHr != null) {
                Text("👑 Last night's sleep, your resting heart rate and what they mean for today come with the Fitness or Men's Health plan.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
            }
            return@GlassCard
        }
        val (ready, _) = HealthLogic.readiness(wear)
        if (ready != Readiness.UNKNOWN) {
            Text(when {
                    ready != Readiness.STEADY -> "🌿 Your body may want an easier day"
                    com.holysteps.app.health.HealthLogic.betterThanUsual(wear) -> "💪 Your numbers look better than usual"
                    else -> "🌤️ Your numbers look like your usual"
                },
                color = if (ready == Readiness.STEADY) GreenText else GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp))
        }
        val parts = listOfNotNull(
            wear.sleep?.let { "😴 ${fmtMinutes(it.minutes)} sleep" },
            wear.restingHr?.let { hr -> "❤️ $hr bpm resting" + (wear.restingHrBaseline?.let { " (usual $it)" } ?: "") },
            wear.hrvMs?.let { v -> "〰️ HRV $v" + (wear.hrvBaseline?.let { " (usual $it)" } ?: "") }
        )
        if (parts.isNotEmpty()) Text(parts.joinToString("  ·  "), color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        rhythmNote(state)?.let { Text(it, color = TextSubtle, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
}

/** Today's devotional, chosen by the coach for this week of the cycle and today's signals (Faith mode). */
@Composable
fun PhaseDevotionalRow(plan: DailyCoachPlan, label: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    GlassCard(
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpen),
        glow = HarmonyRingFaith
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📖", fontSize = 20.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                Text(plan.devotional.theme, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (plan.devotional.reference.isNotBlank()) Text(plan.devotional.reference, color = HarmonyAccent, fontSize = 11.sp)
            }
            Text("›", color = HarmonyAccent, fontSize = 20.sp)
        }
    }
}
