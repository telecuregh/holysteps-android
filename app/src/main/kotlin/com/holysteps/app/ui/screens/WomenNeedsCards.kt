package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Locale

private fun shortDay(ymd: String): String = runCatching {
    SimpleDateFormat("MMM d", Locale.US).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd)!!)
}.getOrDefault(ymd)

/** The privacy promise, first thing on the Cycle tab instead of at the bottom of the last one. */
@Composable
internal fun PrivacyPromiseBar(onMore: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(HarmonyRingBody.copy(alpha = 0.14f)).border(1.dp, HarmonyRingBody.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .clickable { onMore() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔒", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Your cycle data is kept on this phone", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text("Never sold, never used for ads. Nothing is shared unless you choose to. Export or delete it anytime.", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text("›", color = TextMuted, fontSize = 18.sp)
    }
}

/** Her own logs against the stages doctors use for the menopause transition. */
@Composable
internal fun PeriStageCard(starts: List<String>, onVitality: () -> Unit) {
    val today = todayString()
    val read = remember(starts, today) { PeriStage.read(starts, today) }
    var open by rememberSaveable { mutableStateOf(false) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(), glow = HarmonyRingCycle) {
        Text("🌗 Where you are in the transition", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Text(read.title, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 2.dp))
        Text(read.body, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
        if (read.stage == PeriStage.Stage.TWELVE_MONTHS) {
            Button(onClick = onVitality, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(top = 10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                Text("🌿 Switch to the Vitality plan", fontWeight = FontWeight.Bold, color = HarmonyOnGold)
            }
        }
        Text(if (open) "Hide when to see a doctor ‹" else "When to see a doctor ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(6.dp)).clickable { open = !open }.padding(vertical = 6.dp))
        if (open) {
            Text("Irregular periods are expected now, but these are not part of it:", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            PeriStage.SEE_A_DOCTOR.forEach { Text("• $it", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 3.dp)) }
        }
        Text(PeriStage.SOURCE, color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

/** The next period as a window, with how sure the app is and why. */
@Composable
internal fun PredictionRangeCard(state: AppState, next: String) {
    val pred = state.cyclePrediction
    val r = remember(state.periodStarts, next, state.user.cycleRegularity, state.user.cycleConditions, state.user.lifeStage, pred?.ovulationSource, pred?.lutealDays) {
        PredictionRange.forNext(state.periodStarts, next, CycleModel.irregular(state.user.cycleRegularity, state.user.cycleConditions), state.user.lifeStage == LifeStage.PERIMENOPAUSE,
            pred?.source?.takeIf { it.confirms }, pred?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL)
    } ?: return
    val dot = when (r.confidence) {
        PredictionRange.Confidence.HIGH -> HarmonyRingBody
        PredictionRange.Confidence.MEDIUM -> Color(0xFFF59E0B)
        PredictionRange.Confidence.LOW -> Color(0xFFF43F5E)
    }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("Most likely between", color = TextMuted, fontSize = 11.sp)
        Text("${shortDay(r.earliest)} – ${shortDay(r.latest)}", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Box(Modifier.size(9.dp).clip(RoundedCornerShape(50)).background(dot))
            Spacer(Modifier.width(6.dp))
            Text("${r.confidence.label} confidence", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(r.why, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
    }
    Spacer(Modifier.height(10.dp))
}

/** A quiet way in. Nothing about loss is shown to anyone who hasn't asked for it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PregnancyLossEntry(onStart: (String) -> Unit) {
    var asking by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    Text("🕊️ I've had a pregnancy loss ›", color = TextMuted, fontSize = 13.sp,
        modifier = Modifier.padding(horizontal = 20.dp).clip(RoundedCornerShape(6.dp)).clickable { asking = true }.padding(vertical = 8.dp))
    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("We're so sorry", color = TextPrimary) },
        text = { Text("HolySteps will stop period predictions, fertile days, pregnancy weeks and baby prompts, and show gentle recovery support instead. This stays on this phone and is never shared with a partner or a circle.", color = TextSecondary) },
        confirmButton = { TextButton(onClick = { asking = false; picking = true }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = { asking = false }) { Text("Not now") } }
    )
    if (picking) {
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") } }
        // The picker works in UTC midnights: today here, not "now" (which after about 7 pm in the US is tomorrow in UTC).
        val ps = rememberDatePickerState(initialSelectedDateMillis = remember { com.holysteps.app.data.pickerMillis(todayString()) })
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = {
                val ymd = ps.selectedDateMillis?.let { fmt.format(java.util.Date(it)) } ?: todayString()
                // A date in the future is a slip of the finger; today is the latest it can be.
                onStart(if (ymd > todayString()) todayString() else ymd)
                picking = false
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) {
            DatePicker(state = ps, title = { Text("When did it happen?", color = TextPrimary, modifier = Modifier.padding(start = 24.dp, top = 16.dp)) })
        }
    }
}

/** Recovery, warning signs, grief support and (in Faith mode) a verse and a prayer. No baby content, no predictions. */
@Composable
internal fun PregnancyLossCard(since: String, paused: Boolean, faith: Boolean, onResume: () -> Unit, onLeave: () -> Unit) {
    var section by rememberSaveable { mutableIntStateOf(-1) }
    var confirmLeave by remember { mutableStateOf(false) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(), warm = true) {
        Text("🕊️", fontSize = 26.sp)
        Text(PregnancyLoss.OPENING, color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
        Text(PregnancyLoss.NOT_YOUR_FAULT, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
        if (!paused) Text(PregnancyLoss.RETURNED, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
        if (faith) {
            Text("“The LORD is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.”", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp,
                modifier = Modifier.padding(top = 10.dp))
            Text("Psalm 34:18 (KJV)", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(8.dp))
        val sections = listOfNotNull(
            "What to expect in your body" to PregnancyLoss.WHAT_TO_EXPECT,
            "When to call your doctor" to (PregnancyLoss.CALL_DOCTOR + PregnancyLoss.EMERGENCY),
            "Grief, and people who can help" to (listOf(PregnancyLoss.GRIEF) + PregnancyLoss.SUPPORT),
            "Thinking about trying again" to listOf(PregnancyLoss.TRYING_AGAIN),
            if (faith) "A prayer for today" to listOf(PregnancyLoss.PRAYER) else null,
        )
        sections.forEachIndexed { i, (title, lines) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { section = if (section == i) -1 else i }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(if (section == i) "‹" else "›", color = TextMuted, fontSize = 16.sp)
            }
            if (section == i) lines.forEach {
                Text(if (lines.size > 1) "• $it" else it, color = if (it == PregnancyLoss.EMERGENCY) Color(0xFFFCA5A5) else TextSecondary,
                    fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(bottom = 5.dp))
            }
        }
        Text(PregnancyLoss.SOURCE, color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (paused) TextButton(onClick = onResume) { Text("Start predictions again", color = PurpleText, fontSize = 13.sp) }
            TextButton(onClick = { confirmLeave = true }) { Text("Hide this", color = TextMuted, fontSize = 13.sp) }
        }
    }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("Hide this support?", color = TextPrimary) },
        text = { Text("The date is removed from this phone and regular tracking returns. You can come back to it from the More tab.", color = TextSecondary) },
        confirmButton = { TextButton(onClick = { confirmLeave = false; onLeave() }) { Text("Hide") } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep") } }
    )
}

/** Short answers that name where they come from. */
@Composable
internal fun CycleFactsCard() {
    var open by rememberSaveable { mutableIntStateOf(-1) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize()) {
        Text("📚 Straight answers", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Short, sourced, and never a sales pitch.", color = TextMuted, fontSize = 12.sp)
        CycleFacts.ALL.forEachIndexed { i, f ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { open = if (open == i) -1 else i }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(f.emoji, fontSize = 16.sp)
                Spacer(Modifier.width(10.dp))
                Text(f.question, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text(if (open == i) "‹" else "›", color = TextMuted, fontSize = 16.sp)
            }
            if (open == i) {
                Text(f.answer, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Text("Source: ${f.source}", color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
            }
        }
        Text("General information, not medical advice.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
