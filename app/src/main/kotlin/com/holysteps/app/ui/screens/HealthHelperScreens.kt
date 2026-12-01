package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

private val HhNight = Color(0xFF0F3D3E)
private val HhTeal = Color(0xFF2DD4BF)
private val HhAmber = Color(0x33F59E0B)

/** One line on Home: the most useful thing the health helper has today. Tapping opens the helper. */
@Composable
fun HealthHelperHomeCard(state: AppState, onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HealthHelper.init(ctx) }
    val settings by HealthHelper.settings.collectAsState()
    val today = todayString()
    val easy = remember(state.stepHistory, state.checkIns, settings, today) { HealthToday.easy(state, today) }
    val mood = remember(state.checkIns, settings, today) { HealthToday.mood(state, today) }
    val pattern = remember(state.checkIns, state.programDates, state.walkRecords, today) { HealthHelper.patternOfTheWeek(HealthToday.patterns(state), today) }
    val whole by produceState<WholeYou.Finding?>(null, state.checkIns, state.stepHistory, state.headaches, state.bodyDays) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { WholeYou.analyze(ctx, state).first }.getOrDefault(emptyList()).let { l -> l.firstOrNull { it.lever } ?: l.firstOrNull() }
        }
    }
    val faith = state.user.contentMode.isFaith
    val (emoji, title, body) = when {
        mood == HealthHelper.MoodLevel.HELP -> Triple("💛", "You've had a heavy couple of weeks", "You don't have to carry it alone. Tap for ways to get support today.")
        easy != null -> Triple("🛋️", "Take it easy today", easy.reasons.take(2).joinToString(" · ") { com.holysteps.app.i18n.tr(it) })
        mood == HealthHelper.MoodLevel.GENTLE -> Triple("🌤️", "A few low days this week", if (faith) "Be gentle with yourself. A short walk, a prayer or a call with a friend can help." else "Be gentle with yourself. A short walk or a call with a friend can help.")
        whole != null -> Triple("🧩", whole!!.title, whole!!.detail)
        pattern != null -> Triple("🔎", "What helps you", pattern.text)
        else -> Triple("🩺", "Your health helper", "Patterns from your days, medicine reminders and a summary for your doctor")
    }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable(onClickLabel = "Open health helper") { onNavigate("health_helper") },
        color = if (easy != null || mood != HealthHelper.MoodLevel.NONE) HhAmber else BgSurface) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(emoji, fontSize = 26.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(body, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, maxLines = 3)
            }
            Text("›", color = TextMuted, fontSize = 22.sp)
        }
    }
}

@Composable
fun HealthHelperScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HealthHelper.init(ctx) }
    val settings by HealthHelper.settings.collectAsState()
    val meds by HealthHelper.meds.collectAsState()
    val taken by HealthHelper.taken.collectAsState()
    val faith = state.user.contentMode.isFaith
    val today = todayString()
    val easy = remember(state.stepHistory, state.checkIns, settings) { HealthToday.easy(state, today) }
    val mood = remember(state.checkIns, settings) { HealthToday.mood(state, today) }
    val patterns = remember(state.checkIns, state.programDates, state.walkRecords) { HealthToday.patterns(state) }
    val headFactors = remember(state.headaches, state.checkIns, state.stepHistory) { HealthToday.headaches(state) }
    var editMed by remember { mutableStateOf<HealthHelper.Medicine?>(null) }
    var logHeadache by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }

    editMed?.let { m -> MedicineDialog(m, onSave = { HealthHelper.saveMedicine(ctx, it); editMed = null },
        onDelete = if (meds.any { it.id == m.id }) ({ HealthHelper.deleteMedicine(ctx, m.id); editMed = null }) else null,
        onDismiss = { editMed = null }) }
    if (logHeadache) HeadacheDialog(initial = null, onSave = { viewModel.logHeadache(it); logHeadache = false }, onDelete = null, onDismiss = { logHeadache = false })
    if (confirmClear) AlertDialog(
        onDismissRequest = { confirmClear = false },
        title = { Text("Clear the health helper?") },
        text = { Text("Your medicines, their reminders and the helper's settings are removed from this phone. Your check-ins and other logs stay.") },
        confirmButton = { TextButton(onClick = { HealthHelper.clearAll(ctx); confirmClear = false }) { Text("Clear") } },
        dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth().background(headerBrush(Brush.verticalGradient(listOf(HhNight, BgDark))))
            .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 8.dp)) {
            Column {
                Text("‹ Back", color = HhTeal, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.clickable(onClick = onBack))
                Spacer(Modifier.height(6.dp))
                Text("🩺 Health helper", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text("Learned from your own days, kept on this phone. It never diagnoses anything: for anything that worries you, see your doctor.",
                    color = Color(0xFFCCFBF1), fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        // The connections across every feature now live in one place, About you.
        Row(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                .clickable(role = androidx.compose.ui.semantics.Role.Button) { onNavigate("about_you") }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("🧩 Whole you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("What your sleep, steps, prayer, mood, cycle and more say about you, together", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Text("›", color = TextMuted, fontSize = 20.sp)
        }

        // ── Low mood ──
        if (mood != HealthHelper.MoodLevel.NONE) {
            GlassCard(Modifier.padding(horizontal = 20.dp), color = HhAmber) {
                if (mood == HealthHelper.MoodLevel.HELP) {
                    Text("💛 You've had a heavy couple of weeks", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (faith) "Your check-ins have been low for a while. That's worth talking about with someone: a friend, your doctor, a counselor or your pastor."
                        else "Your check-ins have been low for a while. That's worth talking about with someone: a friend, your doctor or a counselor.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                    Spacer(Modifier.height(8.dp))
                    Text("If you ever feel you might hurt yourself, call or text 988 (Suicide & Crisis Lifeline, US) any time, or your local emergency number.",
                        color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold)
                    val country = remember { com.holysteps.app.data.phoneCountryIso(ctx) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (com.holysteps.app.data.CrisisLine.has988(country)) {
                            Button(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:988")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Call 988") }
                            OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:988")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Text 988") }
                        } else {
                            // 988 only answers in the US: the local emergency number and verified local lines instead.
                            val emergency = com.holysteps.app.data.SafetyLogic.defaultEmergencyNumber(country)
                            Button(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$emergency")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Call $emergency") }
                            OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.holysteps.app.data.CrisisLine.DIRECTORY)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Find a helpline") }
                        }
                    }
                } else {
                    Text("🌤️ A few low days this week", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (faith) "Be gentle with yourself. Small things help: a short walk in daylight, a prayer, a call with someone you trust."
                        else "Be gentle with yourself. Small things help: a short walk in daylight, a calm session, a call with someone you trust.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(onClick = { onNavigate("walk_session") }, label = { Text("👣 Short walk") })
                    AssistChip(onClick = { onNavigate(if (faith) "audio" else "breath_pace") }, label = { Text(if (faith) "🙏 Pray" else "🧘 Breathe") })
                }
            }
        }

        // ── Take it easy ──
        GlassCard(Modifier.padding(horizontal = 20.dp), color = if (easy != null) HhAmber else BgSurface) {
            if (easy != null) {
                Text("🛋️ Take it easy today", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Your last few days look rough:", color = TextSecondary, fontSize = 13.sp)
                easy.reasons.forEach { Text("•  $it", color = TextSecondary, fontSize = 13.sp) }
                Text("An easy walk, water and an early night will help more than pushing hard. Programs go lighter today on their own. If you feel unwell, rest, and see a doctor if it doesn't pass.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            } else {
                Text("✅ Your body looks steady", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("The helper watches your sleep, energy, steps and (if connected) your watch's resting heart rate, and tells you when a few rough days in a row mean it's time to ease off.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }

        // ── Patterns ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("🔎 What helps you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (patterns.isEmpty()) Text("Do the 10-second check-in on most days. After two or three weeks, the helper shows what goes with your better days.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
            else {
                patterns.take(5).forEach { Text(it.text, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(vertical = 3.dp)) }
                Text("From your own days. A pattern isn't proof, but it's a good thing to try more of.", color = TextMuted, fontSize = 11.sp)
            }
            TextButton(onClick = { viewModel.openCheckIn() }) { Text("Check in now") }
        }

        // ── Headaches ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("🧠 Headache patterns", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            val n = state.headaches.size
            when {
                headFactors.isNotEmpty() -> {
                    Text("What has often come before your headaches:", color = TextSecondary, fontSize = 13.sp)
                    headFactors.forEach { f -> Text("•  ${com.holysteps.app.i18n.tr(f.text)}: before ${f.withRate}% of your headaches, vs ${f.baseRate}% of other days",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }
                    Text("Worth mentioning to your doctor. The summary below includes it.", color = TextMuted, fontSize = 11.sp)
                }
                n < 4 -> Text("Log each headache. After 4 or more, the helper looks at what tends to come before them: sleep, steps, low days and your cycle.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                else -> Text("No clear pattern yet in your $n headaches. Keep logging; patterns often show after a few more.", color = TextMuted, fontSize = 13.sp)
            }
            TextButton(onClick = { logHeadache = true }) { Text("Log a headache") }
        }

        // ── Medicines ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("💊 Medicine and vitamin reminders", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Names stay on this phone and off the lock screen. Tap Taken in the reminder, and the helper learns when you really take each one.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            meds.forEach { m ->
                val count = taken.count { it.medId == m.id && it.date == today }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).clickable { editMed = m }) {
                        Text(m.name, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(m.times.joinToString(" · ") { HealthHelper.timeText(it) }, color = TextMuted, fontSize = 12.sp)
                    }
                    if (count >= m.times.size) Text("✓ Taken", color = GreenText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    else OutlinedButton(onClick = { HealthHelper.markTaken(ctx, m.id) }) { Text("Taken") }
                }
                m.times.forEach { t ->
                    HealthHelper.learnedTime(m, t, taken, today)?.let { learned ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(BgSurface).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("You usually take it around ${HealthHelper.timeText(learned)}, not ${HealthHelper.timeText(t)}.", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            TextButton(onClick = { HealthHelper.saveMedicine(ctx, m.copy(times = m.times.map { if (it == t) learned else it })) }) { Text("Move it") }
                        }
                    }
                }
            }
            TextButton(onClick = { editMed = HealthHelper.Medicine(java.util.UUID.randomUUID().toString().take(8), "", listOf(8 * 60)) }) { Text("+ Add a medicine or vitamin") }
        }

        // ── Reminders ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("🔔 Helpful reminders", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            ToggleRow("Stand-up breaks", "After 90 minutes of sitting, between 9 AM and 7 PM. Never while driving or on a walk, at most 4 a day.", settings.sitBreaks) {
                HealthHelper.update(ctx, settings.copy(sitBreaks = it)) }
            ToggleRow("Wind-down reminder", "45 minutes before your usual bedtime, learned from your watch or your evenings in the app.", settings.windDown) {
                HealthHelper.update(ctx, settings.copy(windDown = it)) }
            ToggleRow("Water on long walks", "A reminder at 30 and 60 minutes into a walk.", settings.water) { HealthHelper.update(ctx, settings.copy(water = it)) }
            ToggleRow("Take-it-easy days", "Notice a few rough days in a row and lighten programs.", settings.takeEasy) { HealthHelper.update(ctx, settings.copy(takeEasy = it)) }
            ToggleRow("Low-mood watch", "Notice low check-ins over a week or more and offer support. Only shown here and on Home, never as a notification.", settings.moodWatch) {
                HealthHelper.update(ctx, settings.copy(moodWatch = it)) }
        }

        // ── Doctor summary ──
        GlassCard(Modifier.padding(horizontal = 20.dp)) {
            Text("📄 Summary for your doctor", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("A one- or two-page PDF of your steps, sleep, heart rate, check-ins, cycle, headaches and medicines, with room for notes. Made on this phone; you choose who gets it.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { runCatching { DoctorSummary.share(ctx, state, 30) } }) { Text("Last 30 days") }
                // The last 30 days are free for everyone; the 90-day report is the Cycle or Wellness plan's doctor report.
                val long = state.user.canUse(com.holysteps.app.data.Feature.CYCLE_INSIGHTS) || state.user.canUse(com.holysteps.app.data.Feature.TRENDS)
                OutlinedButton(enabled = long, onClick = { runCatching { DoctorSummary.share(ctx, state, 90) } }) {
                    if (!long) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Outlined.Lock, contentDescription = "Locked", modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                    }
                    Text("Last 90 days")
                }
            }
        }

        TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Clear the health helper", color = TextMuted) }
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(sub, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Switch(checked = on, onCheckedChange = onChange)
    }
}

@Composable
private fun MedicineDialog(initial: HealthHelper.Medicine, onSave: (HealthHelper.Medicine) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf(initial.name) }
    var times by remember { mutableStateOf(initial.times) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.name.isEmpty()) "Add a reminder" else "Edit reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, label = { Text("Name (for example, Vitamin D)") }, singleLine = true)
                Text("Times", color = TextMuted, fontSize = 12.sp)
                times.forEachIndexed { i, t ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = {
                            TimePickerDialog(ctx, { _, h, m -> times = times.toMutableList().also { it[i] = h * 60 + m }.distinct().sorted() }, t / 60, t % 60, false).show()
                        }) { Text("⏰ ${HealthHelper.timeText(t)}") }
                        if (times.size > 1) TextButton(onClick = { times = times.filterIndexed { j, _ -> j != i } }) { Text("Remove") }
                    }
                }
                if (times.size < 6) TextButton(onClick = { times = (times + ((times.maxOrNull() ?: 480) + 240).coerceAtMost(22 * 60)).distinct().sorted() }) { Text("+ Add a time") }
            }
        },
        confirmButton = { TextButton(enabled = name.isNotBlank() && times.isNotEmpty(), onClick = { onSave(initial.copy(name = name, times = times)) }) { Text("Save") } },
        dismissButton = {
            Row {
                onDelete?.let { TextButton(onClick = it) { Text("Delete") } }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}


/** Whole you: the connections across everything they log, each tested on their own days. */
@Composable
internal fun WholeYouSection(state: AppState) {
    val ctx = LocalContext.current
    val result by produceState<Triple<List<WholeYou.Finding>, List<WholeYou.PhaseRow>, WholeYou.Coverage>?>(null,
        state.checkIns, state.stepHistory, state.headaches, state.bodyDays, state.walkRecords, state.programDates, state.periodStarts) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { runCatching { WholeYou.analyze(ctx, state) }.getOrNull() }
    }
    var showAll by remember { mutableStateOf(false) }
    GlassCard(Modifier.padding(horizontal = 20.dp)) {
        Text("🧩 Whole you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(if (state.user.contentMode.isFaith) "HolySteps looks at your sleep, steps, workouts, prayer, mood, cycle, headaches, pain, heart rate and medicines together, and shows the links between them that only show up when they sit side by side."
            else "HolySteps looks at your sleep, steps, workouts, practice, mood, cycle, headaches, pain, heart rate and medicines together, and shows the links between them that only show up when they sit side by side.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        val r = result
        if (r == null) { Text("Looking at your days…", color = TextMuted, fontSize = 13.sp); return@GlassCard }
        val (findings, phases, cov) = r
        if (findings.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("No clear patterns yet. Each one needs at least ${WholeYou.MIN_EACH} days on each side and has to hold in both your earlier and later weeks, so it can take a few weeks.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        } else {
            val levers = findings.filter { it.lever }.take(3)
            if (levers.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Your biggest levers", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                levers.forEach { FindingRow(it) }
            }
            val rest = findings.filter { it !in levers }
            if (rest.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Other links in your days", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                (if (showAll) rest else rest.take(3)).forEach { FindingRow(it) }
                if (rest.size > 3) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer" else "Show all ${rest.size}") }
            }
        }
        if (phases.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            Text("Across your cycle", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            phases.forEach { p ->
                val parts = listOfNotNull(
                    p.mood?.let { "mood mostly ${WholeYou.word(it)}" },
                    p.energy?.let { "energy mostly ${WholeYou.word(it)}" },
                    p.headacheRate?.let { "a headache on $it% of days" },
                )
                Text("${p.phase.emoji} ${com.holysteps.app.i18n.tr(p.phase.label)}: ${parts.joinToString(" · ") { com.holysteps.app.i18n.tr(it) }} (${p.days} days)",
                    color = TextSecondary, fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(8.dp))
        val missing = listOfNotNull(
            if (cov.checkIns < 14) "a daily check-in" else null,
            if (cov.watchNights == 0) "a ring or watch (in Wearables)" else null,
            if (!cov.headaches) "headaches, if you get them" else null,
        )
        if (missing.isNotEmpty()) Text("More to go on: ${missing.joinToString(", ") { com.holysteps.app.i18n.tr(it) }}.", color = TextMuted, fontSize = 11.sp)
        Text("These are links in your own days, not proof that one thing causes another, and never a diagnosis. Worked out on this phone.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}

@Composable
private fun FindingRow(f: WholeYou.Finding) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(f.emoji, fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text(f.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(f.confidence.label, color = if (f.confidence == WholeYou.Confidence.STRONG) GreenText else GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        Text(f.detail, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        f.suggestion?.let { Text("→ $it", color = HhTeal, fontSize = 13.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold) }
        Text(f.evidence, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
    }
}
