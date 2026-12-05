package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.theme.*

private val MigraineViolet = Color(0xFF8B5CF6)

/** Cycle tab: headache log matched to real period dates, the pattern, and a heads-up before the risk window. */
@Composable
fun MenstrualMigraineCard(
    state: AppState,
    onLog: (MenstrualMigraine.Headache) -> Unit,
    onDelete: (String) -> Unit,
    /** When set (on the headache screen), logging and editing open the full headache log instead of the short one. */
    onOpen: ((MenstrualMigraine.Headache?) -> Unit)? = null,
) {
    val today = todayString()
    var editing by remember { mutableStateOf<MenstrualMigraine.Headache?>(null) }
    var open by remember { mutableStateOf(false) }
    val summary = remember(state.headaches, state.periodStarts, state.user.cycleLength, today) {
        MenstrualMigraine.summarize(state.headaches, state.periodStarts, state.user.cycleLength, today)
    }
    val toWindow = MenstrualMigraine.daysToWindow(summary, state.periodStarts, state.user.cycleLength, state.cyclePrediction?.nextPeriodDate, today)
    val headsUp = MenstrualMigraine.headsUp(toWindow, state.user.contentMode.isFaith)
    val todayLog = state.headaches.lastOrNull { it.date == today }

    if (open) {
        HeadacheDialog(
            initial = editing,
            onSave = { onLog(it); open = false; editing = null },
            onDelete = editing?.let { e -> { onDelete(e.date); open = false; editing = null } },
            onDismiss = { open = false; editing = null }
        )
    }

    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, MigraineViolet.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🧠", fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("Headaches & your cycle", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("${summary.headacheDays} headache day${if (summary.headacheDays == 1) "" else "s"} logged", color = TextMuted, fontSize = 11.sp)
            }
        }
        headsUp?.let {
            Spacer(Modifier.height(10.dp))
            Text("🔔 $it", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MigraineViolet.copy(alpha = 0.15f)).padding(10.dp))
        }
        Spacer(Modifier.height(10.dp))
        Text(patternText(summary), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)

        if (summary.headacheDays > 0) {
            Spacer(Modifier.height(10.dp))
            MenstrualMigraine.Phase.values().forEach { ph ->
                val n = summary.byPhase[ph] ?: 0
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(ph.label, color = TextSecondary, fontSize = 11.sp, modifier = Modifier.width(150.dp))
                    Box(Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(NeutralOverlay(0.08f))) {
                        Box(Modifier.fillMaxWidth(n.toFloat() / summary.headacheDays).fillMaxHeight().clip(RoundedCornerShape(4.dp))
                            .background(if (ph == MenstrualMigraine.Phase.MENSTRUAL) MigraineViolet else MigraineViolet.copy(alpha = 0.45f)))
                    }
                    Text("$n", color = TextMuted, fontSize = 11.sp, modifier = Modifier.width(28.dp).padding(start = 6.dp))
                }
            }
            if (summary.avgPainWindow != null && summary.avgPainOther != null) {
                Text("Average pain: ${summary.avgPainWindow}/10 in the period window vs ${summary.avgPainOther}/10 at other times." +
                    if (summary.avgMoodWindow != null && summary.avgMoodOther != null) " Mood ${summary.avgMoodWindow}/5 vs ${summary.avgMoodOther}/5." else "",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            }
        }
        if (state.headaches.any { it.aura }) {
            Text("You've logged migraine with aura. If you use birth control that contains estrogen, tell your doctor: aura can change which options are safe for you.",
                color = Color(0xFFF59E0B).readable(), fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
        }

        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(MigraineViolet.copy(alpha = 0.2f))
                .clickable(role = Role.Button) { if (onOpen != null) onOpen(todayLog) else { editing = todayLog; open = true } }
                .padding(vertical = 11.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(if (todayLog != null) "Edit today's headache (${todayLog.pain}/10)" else "+ Log a headache today",
                color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        state.headaches.filter { it.date != today }.sortedByDescending { it.date }.take(4).forEach { h ->
            val ph = MenstrualMigraine.phaseOf(h.date, state.periodStarts.sorted(), state.user.cycleLength, state.cyclePrediction?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL)
            Row(
                Modifier.fillMaxWidth().padding(top = 6.dp).clip(RoundedCornerShape(8.dp)).background(NeutralOverlay(0.04f))
                    .clickable { if (onOpen != null) onOpen(h) else { editing = h; open = true } }.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(h.date.substring(5).replace('-', '/'), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(48.dp))
                Text("Pain ${h.pain}/10 · ${ph.label}${if (h.aura) " · aura" else ""}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f), maxLines = 1)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Uses the medical definition: a headache from 2 days before to 3 days after your period starts, in at least 2 of 3 cycles. Log your period starts so this stays accurate. See a doctor for a sudden severe headache, or one with weakness, confusion or trouble speaking (call your local emergency number).",
            color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp)
    }
}

private fun patternText(s: MenstrualMigraine.Summary): String = when (s.kind) {
    MenstrualMigraine.Kind.NOT_ENOUGH_DATA ->
        "Log headaches on the days they happen, and your period starts. After 2 full cycles HolySteps shows whether your migraines follow your cycle (${s.cyclesChecked} of 2 so far)."
    MenstrualMigraine.Kind.PURE ->
        "Your headaches came only in your period window, in ${s.cyclesWithWindowAttack} of the last ${s.cyclesChecked} cycles. This matches pure menstrual migraine. Worth showing your doctor: there are treatments timed to this window."
    MenstrualMigraine.Kind.RELATED ->
        "Headaches came in your period window in ${s.cyclesWithWindowAttack} of the last ${s.cyclesChecked} cycles" +
            (if (s.windowLift >= 1.5) ", about ${if (s.windowLift >= 9.9) "many times" else "${s.windowLift}×"} as often as on other days" else "") +
            ". This matches menstrually related migraine. You'll get a heads-up before the window."
    MenstrualMigraine.Kind.NO_LINK ->
        "No clear link to your period so far: headaches in the window in ${s.cyclesWithWindowAttack} of ${s.cyclesChecked} cycles. Keep logging; patterns can take a few months."
}

@Composable
internal fun HeadacheDialog(
    initial: MenstrualMigraine.Headache?,
    onSave: (MenstrualMigraine.Headache) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var pain by remember { mutableIntStateOf(initial?.pain ?: 5) }
    var mood by remember { mutableIntStateOf(initial?.mood ?: 3) }
    var meds by remember { mutableStateOf(initial?.tookMeds ?: false) }
    var aura by remember { mutableStateOf(initial?.aura ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(if (initial != null) "Headache on ${initial.date.substring(5).replace('-', '/')}" else "Headache today", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text("Pain: $pain / 10", color = TextSecondary, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    (1..10).forEach { v ->
                        Box(
                            Modifier.weight(1f).padding(1.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (v <= pain) MigraineViolet.copy(alpha = 0.2f + v * 0.06f) else NeutralOverlay(0.05f))
                                .clickable(role = Role.Button, onClickLabel = "Pain $v of 10") { pain = v }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("$v", color = TextPrimary, fontSize = 11.sp) }
                    }
                }
                Text("Mood", color = TextSecondary, fontSize = 13.sp)
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    listOf("😞", "🙁", "😐", "🙂", "😄").forEachIndexed { i, e ->
                        val v = i + 1
                        Box(
                            Modifier.weight(1f).padding(2.dp).clip(RoundedCornerShape(8.dp))
                                .background(if (mood == v) MigraineViolet.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                                .clickable(role = Role.Button, onClickLabel = "Mood $v of 5") { mood = v }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(e, fontSize = 18.sp) }
                    }
                }
                CheckRow("Took medicine for it", meds) { meds = it }
                CheckRow("Had aura (vision changes, tingling before it)", aura) { aura = it }
                if (pain >= 9) Text("If this is the worst headache of your life or came on suddenly, call your local emergency number.", color = Color(0xFFF43F5E).readable(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(MenstrualMigraine.Headache(initial?.date ?: todayString(), pain, mood, meds, aura)) }) {
                Text("Save", color = MigraineViolet.readable(), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) TextButton(onClick = onDelete) { Text("Delete", color = Color(0xFFF43F5E).readable()) }
                TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
            }
        }
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange, colors = CheckboxDefaults.colors(checkedColor = MigraineViolet))
        Text(label, color = TextSecondary, fontSize = 13.sp)
    }
}
