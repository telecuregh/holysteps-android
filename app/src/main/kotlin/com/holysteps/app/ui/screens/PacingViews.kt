package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*

private val PaceOrange = Color(0xFFF97316)
private val PaceAmber = Color(0xFFF59E0B)
private val PaceRed = Color(0xFFF43F5E)

/** Offered on the Fitness tab while pacing mode is off. */
@Composable
fun PacingInviteCard(onTurnOn: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, PaceOrange.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Turn on pacing mode", onClick = onTurnOn)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔋", fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Pacing mode", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Living with chronic pain or fatigue? Get a step goal that learns your safe level and adjusts each morning. Rest days keep your streak.",
                color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.width(8.dp))
        Text("Turn on", color = PaceOrange.readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

/** Today's pacing budget, the morning check, warnings and the boom-and-bust pattern. */
@Composable
fun PacingCard(state: AppState, onLog: (pain: Int, fatigue: Int) -> Unit, onRest: (Boolean) -> Unit, onTurnOff: () -> Unit) {
    val today = todayString()
    val plan = remember(state.stepHistory, state.pacingDays, state.user.stepGoal, today) { state.pacingPlan(today) }
    val target = state.todayStepTarget(today)
    val status = Pacing.status(state.todaySteps, target)
    val todayDay = state.pacingDays.lastOrNull { it.date == today }
    val pattern = remember(state.stepHistory, state.pacingDays, plan.baseline) { Pacing.pattern(state.stepHistory, state.pacingDays, plan.baseline, today) }
    val accent = when (status) { Pacing.Status.OK -> PaceOrange; Pacing.Status.NEAR -> PaceAmber; Pacing.Status.OVER -> PaceRed }

    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BgSurface)
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp))
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔋", fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text("Pacing", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Switch(
                checked = true, onCheckedChange = { if (!it) onTurnOff() },
                colors = SwitchDefaults.colors(checkedTrackColor = accentTrack(PaceOrange)),
                modifier = Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr("Pacing mode") }
            )
        }
        Text(
            if (plan.rest || target == 0) "Rest day. No step goal, and your streak is safe."
            else "Today's budget: %,d steps · used %,d".format(target, state.todaySteps),
            color = accent.readable(), fontWeight = FontWeight.Bold, fontSize = 14.sp
        )
        if (!plan.rest && target > 0) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(NeutralOverlay(0.08f))) {
                Box(Modifier.fillMaxWidth((state.todaySteps.toFloat() / target).coerceIn(0f, 1f)).fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(accent))
            }
        }
        when (status) {
            Pacing.Status.NEAR -> Warning("Nearly at today's budget. A good time to stop and rest, even if you feel fine.", PaceAmber)
            Pacing.Status.OVER -> Warning(
                if (target == 0) "You're moving a lot on a rest day. Sit or lie down when you can; the crash often comes a day or two later."
                else "Over today's budget. Stop when you can and rest. Pushing through now is what tends to cause a crash tomorrow.", PaceRed)
            Pacing.Status.OK -> {}
        }
        plan.reasons.forEach { Text("• $it", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (plan.learned) Text("Your usual safe level: %,d steps (from %d days without a crash).".format(plan.baseline, plan.safeDays),
            color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))

        Spacer(Modifier.height(12.dp))
        Text("This morning", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        RatingRow("Pain", todayDay?.pain ?: 0) { onLog(it, todayDay?.fatigue?.takeIf { f -> f > 0 } ?: 1) }
        RatingRow("Fatigue", todayDay?.fatigue ?: 0) { onLog(todayDay?.pain?.takeIf { p -> p > 0 } ?: 1, it) }
        Text("1 = none · 5 = severe. A 5 makes today a rest day.", color = TextMuted, fontSize = 10.sp)

        Spacer(Modifier.height(10.dp))
        val restSet = todayDay?.rest == true
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .background(if (restSet) PaceOrange.copy(alpha = 0.2f) else NeutralOverlay(0.05f))
                .clickable(role = Role.Button) { onRest(!restSet) }
                .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (restSet) "✓ Rest day planned · tap to undo" else "🛋️ Make today a rest day", color = if (restSet) TextPrimary else TextSecondary,
                fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        pattern.summary?.let {
            Spacer(Modifier.height(10.dp))
            Text("📈 $it", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("Stop before you feel tired, not after. If you have ME/CFS, avoid graded exercise unless your doctor supervises it.",
            color = TextMuted, fontSize = 10.sp, lineHeight = 14.sp)
    }
}

@Composable
private fun Warning(text: String, color: Color) {
    Text("⚠️ $text", color = color.readable(), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp,
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(color.copy(alpha = 0.12f)).padding(10.dp))
}

@Composable
private fun RatingRow(label: String, value: Int, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(60.dp))
        (1..5).forEach { v ->
            val sel = value == v
            Box(
                Modifier.weight(1f).padding(horizontal = 2.dp).clip(RoundedCornerShape(8.dp))
                    .background(if (sel) PaceOrange.copy(alpha = 0.25f) else NeutralOverlay(0.04f))
                    .border(1.dp, if (sel) PaceOrange else NeutralOverlay(0.08f), RoundedCornerShape(8.dp))
                    .clickable(role = Role.Button, onClickLabel = "$label $v of 5") { onPick(v) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) { Text("$v", color = if (sel) TextPrimary else TextSecondary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal) }
        }
    }
}
