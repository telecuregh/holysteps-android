package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.data.BodyEnergy.Condition
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.theme.*
import kotlin.math.roundToInt

private val Teal = Color(0xFFE2BE76)   // one accent: gold (was teal)
private val Flare = Color(0xFFEF4444)

/**
 * Body & energy: a daily check for menopause, arthritis and autoimmune conditions, thyroid conditions and chronic
 * pain, that turns flare and low-energy days into rest days and gentler goals. On the phone only; comes with the Cycle or Wellness plan (see Navigation).
 */
@Composable
fun BodyEnergyScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = fitnessFaithFull(state)   // a Fitness tool: Faith in Fitness decides its verse and prayer
    val today = todayString()
    var editing by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete your Body & energy log?") },
            text = { Text("This removes every day you've logged on this phone. It can't be undone.") },
            confirmButton = { TextButton(onClick = { viewModel.deleteBodyLog(); confirmDelete = false }) { Text("Delete", color = Flare) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("🔋 BODY & ENERGY", "How your body is today", Teal, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            if (!state.bodyTrackerOn || editing) {
                ConditionPicker(state, onSave = { viewModel.setBodyConditions(it); editing = false }, onCancel = if (state.bodyTrackerOn) ({ editing = false }) else null)
                Spacer(Modifier.height(16.dp))
                if (!state.bodyTrackerOn) {
                    CareCard {
                        Text("How it works", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Spacer(Modifier.height(6.dp))
                        CareBullets(listOf(
                            "A five-second check each day: energy, pain, sleep, mood, and whether it's a flare.",
                            "A flare or an empty day becomes a rest day: no step goal, and your walking streak is safe.",
                            "A low day eases your goal, so you're never pushed into a crash.",
                            "Over time you see your own patterns, and can share a 30-day summary with your doctor.",
                            "It stays on this phone, and in your encrypted backup if you turn that on. It's a log, not medical advice.",
                        ), "✓", Teal)
                    }
                }
                return@Column
            }

            val day = state.bodyToday(today)
            TodayCheck(state, day, onSave = { viewModel.logBodyDay(it) })
            Spacer(Modifier.height(12.dp))
            PlanCard(state)
            Spacer(Modifier.height(16.dp))

            if (Condition.THYROID in state.bodyConditions) {
                if (state.bodyDoseTime.isNotBlank()) { com.holysteps.app.ui.components.ReminderPermissionBanner(channelId = com.holysteps.app.data.ReminderChannels.BODY_DOSE, needExact = true); Spacer(Modifier.height(8.dp)) }
                DoseCard(state, day, onTaken = { viewModel.markBodyDose(it) }, onTime = { viewModel.setBodyDoseTime(it) })
                Spacer(Modifier.height(16.dp))
            }
            if (Condition.CHRONIC_PAIN in state.bodyConditions) {
                CareCard(tint = Teal) {
                    CareTitle("🔋 Pacing mode")
                    Text(
                        if (state.pacingMode) "On. Your mornings here also feed pacing mode, which learns your own safe step level."
                        else "Learns your own safe step level from your mornings and lowers the goal after a push, to break the boom-and-bust cycle.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    CarePill(if (state.pacingMode) "Turn pacing mode off" else "Turn on pacing mode", Teal) { viewModel.setPacingMode(!state.pacingMode) }
                }
                Spacer(Modifier.height(16.dp))
            }
            if (Condition.MENOPAUSE in state.bodyConditions) {
                CareCard(tint = Color(0xFFF472B6)) {
                    CareTitle("🌬️ A hot flash starting?")
                    Text("Slow, paced breathing (in 5, out 5) can take the edge off.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    CarePill("Open Breath pace", Color(0xFFF472B6)) { onNavigate("breath_pace") }
                }
                Spacer(Modifier.height(16.dp))
            }

            SectionHeader("Your last 30 days")
            TrendCard(state, today)
            val patterns = remember(state.bodyDays, state.stepHistory) { BodyEnergy.patterns(state.bodyDays, state.stepHistory, today) }
            Spacer(Modifier.height(12.dp))
            CareCard {
                CareTitle("🔎 Your patterns")
                Spacer(Modifier.height(6.dp))
                if (patterns.isEmpty()) Text("Keep logging. Patterns show up here once there are enough days to compare (usually 2 to 3 weeks).",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                else CareBullets(patterns, "•", Teal)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarePill("Share 30 days with my doctor", Teal, Modifier.weight(1f), filled = true) {
                    context.shareCareText(BodyEnergy.report(state.bodyDays, state.bodyConditions, state.stepHistory, today, 30, state.user.name), "Body & energy log")
                }
            }
            Spacer(Modifier.height(16.dp))

            SectionHeader("Caring for your body")
            state.bodyConditions.sortedBy { it.ordinal }.forEach { c ->
                TipsBlock(c)
                Spacer(Modifier.height(8.dp))
            }
            Spacer(Modifier.height(8.dp))
            CareCard(tint = Flare) {
                CareTitle("🚨 Get help")
                Spacer(Modifier.height(4.dp))
                CareBullets(BodyEnergy.URGENT, "!", Flare)
            }
            Spacer(Modifier.height(16.dp))

            CareWordCard(
                faith = faith,
                verseRef = BodyEnergy.verseFor(today).ref, verseText = BodyEnergy.verseFor(today).text,
                prayer = BodyEnergy.prayerFor(today), reflection = BodyEnergy.reflectionFor(today),
                onPrayAbout = if (faith) ({ onNavigate("pray_about") }) else null,
            )
            Spacer(Modifier.height(16.dp))

            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarePill("Change conditions", Teal, Modifier.weight(1f)) { editing = true }
                CarePill("Delete my log", Flare, Modifier.weight(1f)) { confirmDelete = true }
            }
            Spacer(Modifier.height(12.dp))
            Text("Everything here stays on this phone, and in your encrypted backup if you turn that on. HolySteps doesn't diagnose or treat anything; talk with your doctor about your care.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 24.dp))
        }
    }
}

@Composable
private fun ConditionPicker(state: AppState, onSave: (Set<Condition>) -> Unit, onCancel: (() -> Unit)?) {
    val offered = Condition.values().filter { it != Condition.MENOPAUSE || state.user.gender != UserGender.MALE }
    val suggested = if (state.bodyConditions.isEmpty() && (state.isPerimenopause() || state.isPostMenopause())) setOf(Condition.MENOPAUSE) else state.bodyConditions
    var picked by remember(state.bodyConditions) { mutableStateOf(suggested) }
    CareCard {
        CareTitle("What are you living with?")
        Text("Pick any that apply. You can change this any time.", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp, bottom = 10.dp))
        offered.forEach { c ->
            val on = c in picked
            Row(
                Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Teal.copy(alpha = 0.16f) else NeutralOverlay(0.04f))
                    .border(1.dp, if (on) Teal else Color.Transparent, RoundedCornerShape(12.dp))
                    .toggleable(value = on, role = Role.Checkbox) { picked = if (on) picked - c else picked + c }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(c.emoji, fontSize = 20.sp)
                Spacer(Modifier.width(10.dp))
                Text(c.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(if (on) "✓" else "", color = Teal, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (onCancel != null) CarePill("Cancel", Teal, Modifier.weight(1f), onClick = onCancel)
            CarePill(if (picked.isEmpty() && state.bodyTrackerOn) "Turn off Body & energy" else "Save", Teal, Modifier.weight(1f), filled = true) {
                if (picked.isNotEmpty() || state.bodyTrackerOn) onSave(picked)
            }
        }
    }
}

@Composable
private fun TodayCheck(state: AppState, existing: BodyEnergy.Day?, onSave: (BodyEnergy.Day) -> Unit) {
    val today = todayString()
    val key = existing?.toString() ?: today
    var energy by remember(key) { mutableIntStateOf(existing?.energy ?: 0) }
    var pain by remember(key) { mutableIntStateOf(existing?.pain ?: 0) }
    var sleep by remember(key) { mutableIntStateOf(existing?.sleep ?: 0) }
    var mood by remember(key) { mutableIntStateOf(existing?.mood ?: 0) }
    var flare by remember(key) { mutableStateOf(existing?.flare ?: false) }
    var symptoms by remember(key) { mutableStateOf(existing?.symptoms ?: emptySet()) }
    var hot by remember(key) { mutableIntStateOf(existing?.hotFlashes ?: -1) }
    var stiff by remember(key) { mutableIntStateOf(existing?.stiffMinutes ?: -1) }
    var note by remember(key) { mutableStateOf(existing?.note ?: "") }
    var saved by remember(key) { mutableStateOf(existing?.rated == true) }
    val conditions = state.bodyConditions

    CareCard {
        CareTitle(if (existing?.rated == true) "Today's check ✓" else "Today's check")
        Spacer(Modifier.height(4.dp))
        CareScale("Energy", energy, BodyEnergy.ENERGY_LABELS, Teal) { energy = it; saved = false }
        CareScale("Pain", pain, BodyEnergy.PAIN_LABELS, Flare) { pain = it; saved = false }
        CareScale("Sleep last night", sleep, BodyEnergy.SLEEP_LABELS, PurplePrimary) { sleep = it; saved = false }
        CareScale("Mood", mood, BodyEnergy.MOOD_LABELS, GoldPrimary) { mood = it; saved = false }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(if (flare) Flare.copy(alpha = 0.18f) else NeutralOverlay(0.05f))
                .border(1.dp, if (flare) Flare else Color.Transparent, RoundedCornerShape(12.dp))
                .toggleable(value = flare, role = Role.Switch) { flare = !flare; saved = false }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🔥", fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Column(Modifier.weight(1f)) {
                Text("It's a flare day", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Rest is the plan: no step goal, streak safe", color = TextSecondary, fontSize = 12.sp)
            }
            Switch(checked = flare, onCheckedChange = null)
        }
        Spacer(Modifier.height(12.dp))
        Text("Anything else today?", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        val chips = conditions.sortedBy { it.ordinal }.flatMap { it.symptoms }.distinctBy { it.id }.map { it.id to it.label }
        CareChips(chips, symptoms, Teal) { id -> symptoms = if (id in symptoms) symptoms - id else symptoms + id; saved = false }

        if (Condition.MENOPAUSE in conditions) {
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Hot flashes today", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                CarePill("−", Teal) { hot = (hot - 1).coerceAtLeast(-1); saved = false }
                Text(if (hot < 0) "–" else "$hot", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.width(44.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                CarePill("+", Teal) { hot = (hot.coerceAtLeast(0) + 1).coerceAtMost(BodyEnergy.MAX_HOT_FLASHES); saved = false }
            }
        }
        if (Condition.ARTHRITIS in conditions) {
            Spacer(Modifier.height(12.dp))
            Text("Morning stiffness", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            val opts = listOf(0 to "None", 15 to "15 min", 30 to "30 min", 60 to "1 hour", 120 to "2 hours+")
            CareChips(opts.map { it.first.toString() to it.second }, if (stiff >= 0) setOf(stiff.toString()) else emptySet(), Teal) { id ->
                val v = id.toInt(); stiff = if (stiff == v) -1 else v; saved = false
            }
        }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = note, onValueChange = { note = it.take(BodyEnergy.MAX_NOTE); saved = false },
            label = { Text("A note (optional)") }, modifier = Modifier.fillMaxWidth(), maxLines = 3,
        )
        Spacer(Modifier.height(12.dp))
        val any = energy > 0 || pain > 0 || sleep > 0 || mood > 0 || flare || symptoms.isNotEmpty() || hot >= 0 || stiff >= 0 || note.isNotBlank()
        CarePill(if (saved) "Saved ✓" else "Save today", Teal, Modifier.fillMaxWidth(), filled = !saved && any) {
            if (!any) return@CarePill
            onSave(BodyEnergy.Day(today, energy, pain, sleep, mood, flare, symptoms, hot, stiff, existing?.dose, note))
            saved = true
        }
    }
}

@Composable
private fun PlanCard(state: AppState) {
    val adj = state.bodyAdjust()
    val target = state.todayStepTarget()
    CareCard(tint = if (adj.rest) Flare else Teal) {
        CareTitle(if (adj.rest || target == 0) "🛋️ Today: rest" else "👣 Today: %,d steps".format(target))
        Spacer(Modifier.height(4.dp))
        val lines = adj.reasons.ifEmpty {
            if (state.bodyToday() == null) listOf("Log today to fit your goal to how you feel.") else listOf("Your usual goal. Stop early if your body says so.")
        }
        lines.forEach { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp) }
    }
}

@Composable
private fun DoseCard(state: AppState, day: BodyEnergy.Day?, onTaken: (Boolean) -> Unit, onTime: (String?) -> Unit) {
    val context = LocalContext.current
    val time = BodyEnergy.parseTime(state.bodyDoseTime)
    CareCard {
        CareTitle("💊 Daily dose")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CarePill(if (day?.dose == true) "Taken today ✓" else "Mark taken", Teal, Modifier.weight(1f), filled = day?.dose != true) { onTaken(day?.dose != true) }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            if (time == null) "No reminder set." else "Reminder every day at ${BabyLog.hourMinute(time.first, time.second)}. It says only \"daily dose\", never the medicine.",
            color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CarePill(if (time == null) "Set a reminder" else "Change time", Teal, Modifier.weight(1f)) {
                val (h, m) = time ?: (7 to 0)
                android.app.TimePickerDialog(context, { _, hh, mm -> onTime(BodyEnergy.formatTime(hh, mm)) }, h, m,
                    android.text.format.DateFormat.is24HourFormat(context)).show()
            }
            if (time != null) CarePill("Turn off", Teal, Modifier.weight(1f)) { onTime(null) }
        }
    }
}

@Composable
private fun TrendCard(state: AppState, today: String) {
    val t = remember(state.bodyDays, state.bodyConditions) { BodyEnergy.trend(state.bodyDays, today, 30, state.bodyConditions) }
    val energy = remember(state.bodyDays) { BodyEnergy.series(state.bodyDays, today, 30) { it.energy } }
    val pain = remember(state.bodyDays) { BodyEnergy.series(state.bodyDays, today, 30) { it.pain } }
    CareCard {
        if (t.logged == 0) {
            Text("Nothing logged yet. Your trends appear here after a few days.", color = TextSecondary, fontSize = 13.sp)
            return@CareCard
        }
        Text("Last 7 days vs previous 7", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        val measures = listOf("Energy" to energy, "Sleep" to BodyEnergy.series(state.bodyDays, today, 30) { it.sleep },
            "Mood" to BodyEnergy.series(state.bodyDays, today, 30) { it.mood }, "Pain" to pain)
        for ((label, scores) in measures) {
            val recent = scores.takeLast(7).filter { it > 0 }
            val prior = scores.takeLast(14).take(7).filter { it > 0 }
            if (recent.size >= 3 && prior.size >= 3) {
                Text("%s · %.1f vs %.1f (%d and %d days)".format(label, recent.average(), prior.average(), recent.size, prior.size),
                    color = TextSecondary, fontSize = 13.sp)
            }
        }
        Text("Each comparison needs three entries per week. Missing days are left out.", color = TextSecondary, fontSize = 12.sp)
        Text("Energy", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        CareBars(energy, Teal, "Energy for the last 30 days")
        Spacer(Modifier.height(8.dp))
        Text("Pain", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        CareBars(pain, Flare, "Pain for the last 30 days")
        Spacer(Modifier.height(10.dp))
        fun f(v: Double?) = v?.let { "%.1f".format(it) } ?: "–"
        Text("Logged ${t.logged} of 30 days · flare days ${t.flareDays}", color = TextSecondary, fontSize = 12.sp)
        Text("Average energy ${f(t.energy)} · pain ${f(t.pain)} · sleep ${f(t.sleep)} · mood ${f(t.mood)}", color = TextSecondary, fontSize = 12.sp)
        t.hotFlashesPerDay?.let { Text("Hot flashes: ${"%.1f".format(it)} a day", color = TextSecondary, fontSize = 12.sp) }
        t.stiffMinutes?.let { Text("Morning stiffness: ${it.roundToInt()} min on average", color = TextSecondary, fontSize = 12.sp) }
        if (t.doseLogged > 0) Text("Dose taken on ${t.doseTaken} of ${t.doseLogged} days logged", color = TextSecondary, fontSize = 12.sp)
        if (t.topSymptoms.isNotEmpty()) Text("Most often: " + t.topSymptoms.joinToString { "${it.first} (${it.second})" }, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun TipsBlock(c: Condition) {
    var open by rememberSaveable(c.id) { mutableStateOf(false) }
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .clickable(onClickLabel = if (open) "Hide" else "Read more") { open = !open }.padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.emoji, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text(c.short, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (open) "−" else "+", color = TextMuted, fontSize = 16.sp)
        }
        if (open) {
            Spacer(Modifier.height(6.dp))
            CareBullets(BodyEnergy.tips(c), "✓", Teal)
        }
    }
}

/** Entry card for the Walk and Vitality tabs. */
@Composable
fun BodyEnergyEntryCard(state: AppState, sidePadding: androidx.compose.ui.unit.Dp = 20.dp, onOpen: () -> Unit) {
    val on = state.bodyTrackerOn
    val day = state.bodyToday()
    Row(
        Modifier.padding(horizontal = sidePadding).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Teal.copy(alpha = 0.10f)).border(1.dp, Teal.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🔋", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(if (on) "Body & energy" else if (state.showsMenopauseContent()) "Living with menopause, arthritis, thyroid or chronic pain?" else "Living with arthritis, thyroid or chronic pain?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                when {
                    !on -> "A daily check that turns flare days into rest days and shows your patterns."
                    day?.rated == true -> if (state.bodyAdjust().rest) "Logged ✓ · a rest day for your body" else "Logged ✓ · energy ${day.energy.takeIf { it > 0 } ?: "–"}/5"
                    else -> "How is your body today? Five seconds to log."
                },
                color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp
            )
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}
