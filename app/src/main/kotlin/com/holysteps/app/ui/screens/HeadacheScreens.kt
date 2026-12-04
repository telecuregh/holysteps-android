@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.holysteps.app.ui.screens

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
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
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

private val HeadViolet = Color(0xFF8B5CF6)

/** Saves a headache with what the phone sees right now, into both the detailed diary and the simple log. */
@Composable
internal fun rememberHeadacheSaver(viewModel: AppViewModel, state: AppState): Pair<(HeadacheTracker.Entry, HeadacheTracker.Env?) -> Unit, (String) -> Unit> {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val latest by rememberUpdatedState(state)
    val save: (HeadacheTracker.Entry, HeadacheTracker.Env?) -> Unit = { e, keepEnv ->
        scope.launch {
            // A past day keeps what was saved with it; today gets a fresh reading.
            val env = keepEnv ?: runCatching { EnvLog.snapshot(ctx, latest) }.getOrDefault(HeadacheTracker.Env())
            withContext(Dispatchers.IO) { HeadacheTracker.save(ctx, e.copy(env = env, loggedAtMs = System.currentTimeMillis())) }
            val mood = latest.headaches.firstOrNull { it.date == e.date }?.mood ?: 3
            viewModel.logHeadache(MenstrualMigraine.Headache(e.date, e.pain, mood, e.tookMeds, e.aura))
        }
    }
    val delete: (String) -> Unit = { date ->
        scope.launch {
            withContext(Dispatchers.IO) { HeadacheTracker.delete(ctx, date) }
            viewModel.deleteHeadache(date)
        }
    }
    return save to delete
}

/** Every logged day: the detailed diary, plus older days that only have the simple log. */
private fun allEntries(detailed: List<HeadacheTracker.Entry>, simple: List<MenstrualMigraine.Headache>): List<HeadacheTracker.Entry> {
    val have = detailed.map { it.date }.toSet()
    val older = simple.filter { it.date !in have }.map { h ->
        HeadacheTracker.Entry(date = h.date, pain = h.pain, tookMeds = h.tookMeds, symptoms = if (h.aura) listOf(HeadacheTracker.SYMPTOMS[0]) else emptyList())
    }
    return (detailed + older).sortedByDescending { it.date }
}

// ════════════════════════════════════════════════════════════════════════════
// The headache screen
// ════════════════════════════════════════════════════════════════════════════

@Composable
fun HeadacheScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        HeadacheTracker.init(ctx); EnvLog.init(ctx)
        runCatching { EnvLog.record(ctx, foreground = true) }
    }
    val detailed by HeadacheTracker.entries.collectAsState()
    val now by EnvLog.now.collectAsState()
    val envDays by EnvLog.days.collectAsState()
    val entries = remember(detailed, state.headaches) { allEntries(detailed, state.headaches) }
    val (save, delete) = rememberHeadacheSaver(viewModel, state)
    val today = todayString()
    val yesterday = LocalDate.now().minusDays(1).toString()
    val tracksCycle = HealthToday.tracksCycle(state)
    val starts = remember(state.periodStarts) { state.periodStarts.sorted() }
    val periodWindow: (String) -> Boolean? = { d ->
        if (!tracksCycle) null else MenstrualMigraine.phaseOf(d, starts, state.user.cycleLength) == MenstrualMigraine.Phase.MENSTRUAL
    }
    var refresh by remember { mutableIntStateOf(0) }

    val links by produceState(emptyList<HeadacheTracker.Link>(), entries, envDays, state.checkIns, state.stepHistory, refresh) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                BodyBasics.init(ctx)
                HeadacheTracker.links(entries, envDays, WholeYou.watchHistory(ctx).first, state.checkIns,
                    BodyBasics.food.value.mapValues { it.value.water }, state.stepHistory, periodWindow, nights = EnvLog.nightsByDay(ctx))
            }.getOrDefault(emptyList())
        }
    }
    val risk by produceState<HeadacheTracker.Risk?>(null, now, envDays, links, state.todayCheckIn) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                BodyBasics.init(ctx)
                HeadacheTracker.risk(now, envDays[today], WholeYou.watchHistory(ctx).first[today], state.todayCheckIn?.sleep,
                    BodyBasics.food.value[yesterday]?.water, periodWindow(today), links, lastNight = EnvLog.lastNight(ctx))
            }.getOrNull()
        }
    }

    var dialogFor by remember { mutableStateOf<HeadacheTracker.Entry?>(null) }
    var dialogNew by remember { mutableStateOf(false) }
    if (dialogNew || dialogFor != null) {
        val editing = dialogFor
        HeadacheLogDialog(
            initial = editing,
            onSave = { e -> save(e, if (editing != null && e.date != today) editing.env else null); dialogNew = false; dialogFor = null },
            onDelete = editing?.let { e -> { delete(e.date); dialogNew = false; dialogFor = null } },
            onDismiss = { dialogNew = false; dialogFor = null },
        )
    }

    val locationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        scope.launch { runCatching { EnvLog.record(ctx) }; refresh++ }
    }

    DetailScreen(
        "HEADACHES", "Headaches & migraines",
        "Log each one. HolySteps lines them up with your sleep, water, steps, screen time, cycle and the weather, to find what sets yours off.",
        HeadViolet, onBack
    ) {
        // ── Today ───────────────────────────────────────────────────────────
        val todayEntry = entries.firstOrNull { it.date == today }
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = HeadViolet) {
            Text("Today", color = HeadViolet.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            val r = risk
            Text(r?.let { "Headache chance today: ${it.label}" } ?: "Checking today…", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (r != null && r.reasons.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Text(r.reasons.joinToString(" · "), color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                if (r.level >= 2) {
                    Spacer(Modifier.height(4.dp))
                    Text("Drink water, eat on time, take screen breaks and keep your medicine close.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (todayEntry != null) {
                Text("Logged: ${todayEntry.kind.emoji} ${todayEntry.kind.label} · ${todayEntry.pain}/10" +
                    (if (todayEntry.lasted.isNotBlank()) " · ${todayEntry.lasted}" else ""), color = TextPrimary, fontSize = 14.sp)
                Spacer(Modifier.height(8.dp))
                HeadButton("Edit today's log", filled = false) { dialogFor = todayEntry }
            } else {
                HeadButton("🧠 Log a headache or migraine", filled = true) { dialogNew = true }
            }
        }

        // ── The air around you ─────────────────────────────────────────────
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("🌦️ The air around you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            val n = now
            if (n?.pressure != null) {
                val inHg = n.pressure * 0.02953
                val change = n.change24
                Text("Pressure ${"%.2f".format(java.util.Locale.US, inHg)} inHg" + when {
                    change == null -> ""
                    change <= -EnvLog.FALL_HPA -> " · falling fast"
                    change <= -2 -> " · falling"
                    change >= 2 -> " · rising"
                    else -> " · steady"
                }, color = TextSecondary, fontSize = 13.sp)
                n.next12?.let { if (it <= -EnvLog.FALL_HPA) Text("Forecast: falling fast in the next 12 hours", color = GoldText, fontSize = 13.sp) }
                val weather = listOfNotNull(
                    n.tempC?.let { "${(it * 9 / 5 + 32).toInt()}°F" },
                    n.humidity?.let { "$it% humidity" },
                    n.lux?.let { "light ${if (it >= 10_000) "very bright" else if (it >= 1_000) "bright" else "soft"}" },
                ).joinToString(" · ")
                if (weather.isNotBlank()) Text(weather, color = TextSecondary, fontSize = 13.sp)
                Text(if (n.fromForecast) "From the local forecast and this phone." else "From this phone.",
                    color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                val problem by EnvLog.forecastProblem.collectAsState()
                problem?.let { Text("Forecast: $it", color = TextMuted, fontSize = 11.sp) }
            } else {
                Text("Weather and air pressure changes are common triggers. Allow location so HolySteps can check the local forecast (only a rough area, about 6 miles, is used).",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
            if (!EnvLog.hasLocation(ctx)) {
                Spacer(Modifier.height(8.dp))
                HeadButton("Allow location for weather", filled = false) { locationLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
            }
        }

        // ── Noise ──────────────────────────────────────────────────────────
        Spacer(Modifier.height(12.dp))
        NoiseCard(envDays[today]?.noiseMax, now?.noise)

        // ── Last night ─────────────────────────────────────────────────────
        val night = remember(refresh, now) { EnvLog.lastNight(ctx) }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("🌙 Last night", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            if (night == null) {
                Text("Turn on Sleep sounds at bedtime (Sleep screen) and HolySteps counts snoring, coughs and noises, then checks them against your headaches.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                HeadButton("Open Sleep", filled = false) { onNavigate("sleep") }
            } else {
                Text(listOfNotNull(
                    "${night.minutes / 60} h ${night.minutes % 60} min heard",
                    if (night.countedSnoring) "snoring ${night.snoreMinutes} min" else null,
                    if (night.countedCoughs) "${night.coughs} cough${if (night.coughs == 1) "" else "s"}" else null,
                    "${night.noises} noise${if (night.noises == 1) "" else "s"}",
                ).joinToString(" · "), color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        // ── Screen time ────────────────────────────────────────────────────
        if (!EnvLog.hasUsageAccess(ctx)) {
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("📱 Add screen time", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                Text("Long screen days and late-night scrolling can bring on headaches. Allow usage access and HolySteps counts only how long the screen was on, never which apps or what you did.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(8.dp))
                HeadButton("Allow in Settings", filled = false) {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
        } else {
            envDays[today]?.screenMin?.let { m ->
                Spacer(Modifier.height(8.dp))
                Text("📱 Screen on today: ${m / 60} h ${m % 60} min", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
            }
        }

        // ── What goes with your headaches ──────────────────────────────────
        Spacer(Modifier.height(16.dp))
        Text("What goes with your headaches", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(6.dp))
        if (links.isEmpty()) {
            Text(
                if (entries.size < 3) "Log a few headaches (even mild ones) and keep using the app for 2 weeks. Then HolySteps compares your headache days with your sleep, water, steps, screen time, cycle and the weather."
                else "No clear pattern yet. Keep logging; patterns show once there are enough days on each side.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 20.dp)
            )
        } else {
            links.forEach { l ->
                GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth()) {
                    Text("${l.emoji} ${l.label}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Headache on ${l.withRate}% of these days, ${l.withoutRate}% of other days (${l.withDays} and ${l.withoutDays} days).",
                        color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
                    Text(l.tip, color = GreenText, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
                }
            }
            Text("Patterns, not proof: they show what tends to come together for you.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }
        val named = remember(entries) { HeadacheTracker.namedTriggers(entries).take(5) }
        if (named.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("What you've noticed: " + named.joinToString(", ") { "${it.first} (${it.second})" },
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 20.dp))
        }

        // ── This month ─────────────────────────────────────────────────────
        val monthStart = LocalDate.now().minusDays(29).toString()
        val month = entries.filter { it.date >= monthStart }
        if (month.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("Last 30 days", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Spacer(Modifier.height(4.dp))
                val migraines = month.count { it.kind == HeadacheTracker.Kind.MIGRAINE }
                val medDays = month.count { it.tookMeds }
                Text("${month.size} headache day${if (month.size == 1) "" else "s"}" +
                    (if (migraines > 0) " · $migraines migraine${if (migraines == 1) "" else "s"}" else "") +
                    " · average pain ${"%.1f".format(java.util.Locale.US, month.map { it.pain }.average())}/10" +
                    " · medicine on $medDays day${if (medDays == 1) "" else "s"}", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                if (medDays >= 10) Text("Headache medicine on 10 or more days a month can cause rebound headaches (medication overuse headache): the line is 10 days for triptans and combination pills, 15 for ibuprofen, naproxen or acetaminophen alone. Worth talking to your doctor.",
                    color = GoldText, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
                if (month.size >= 15) Text("Headaches on 15 or more days a month: please see your doctor. There are good treatments to prevent them.",
                    color = GoldText, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }

        // ── Period link ────────────────────────────────────────────────────
        if (tracksCycle) {
            Spacer(Modifier.height(12.dp))
            MenstrualMigraineCard(state, onLog = { viewModel.logHeadache(it) }, onDelete = { delete(it) },
                onOpen = { h -> val e = h?.let { x -> entries.firstOrNull { it.date == x.date } }; if (e != null) dialogFor = e else dialogNew = true })
        }

        // ── History ────────────────────────────────────────────────────────
        if (entries.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text("Your log", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(6.dp))
            entries.take(30).forEach { e -> HeadacheRow(e, envDays[e.date]) { dialogFor = e } }
        }

        Spacer(Modifier.height(16.dp))
        Text("Not medical advice. Call your local emergency number for a sudden, severe \"worst ever\" headache, or one with weakness, confusion, trouble speaking, vision loss, a stiff neck with fever, or after a head injury. " +
            "If you're pregnant or gave birth in the last year, a headache that won't go away or comes with vision changes or swelling can be preeclampsia: get care right away.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 20.dp))
    }
}

@Composable
private fun HeadacheRow(e: HeadacheTracker.Entry, day: EnvLog.Day?, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp, vertical = 3.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .clickable(role = Role.Button, onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(e.kind.emoji, fontSize = 20.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            val d = runCatching { LocalDate.parse(e.date) }.getOrNull()
            Text("${d?.let { "${it.dayOfWeek.name.take(3).lowercase().replaceFirstChar { c -> c.uppercase() }} ${it.monthValue}/${it.dayOfMonth}" } ?: e.date} · ${e.kind.label} · ${e.pain}/10",
                color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val bits = listOfNotNull(
                e.lasted.takeIf { it.isNotBlank() },
                if (e.tookMeds) (if (e.relief in HeadacheTracker.RELIEF.indices) "medicine: ${HeadacheTracker.RELIEF[e.relief].lowercase()}" else "took medicine") else null,
                if (day?.pressureFalling == true || (e.env.pressureChange24h ?: 0.0) <= -EnvLog.FALL_HPA) "pressure falling" else null,
                e.env.sleepMin?.let { "slept ${it / 60}h ${it % 60}m" },
                e.env.nightSnoreMin?.takeIf { it >= 30 }?.let { "snoring $it min" },
                e.env.nightCoughs?.takeIf { it >= 10 }?.let { "$it coughs at night" },
                (e.env.noiseDb ?: day?.noiseMax)?.takeIf { it >= EnvLog.LOUD_DB }?.let { "loud day" },
            )
            if (bits.isNotEmpty()) Text(bits.joinToString(" · "), color = TextMuted, fontSize = 12.sp)
        }
        Text("›", color = TextMuted, fontSize = 18.sp)
    }
}

// ════════════════════════════════════════════════════════════════════════════
// Logging one headache
// ════════════════════════════════════════════════════════════════════════════

@Composable
internal fun HeadacheLogDialog(
    initial: HeadacheTracker.Entry?,
    onSave: (HeadacheTracker.Entry) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val today = todayString()
    val yesterday = LocalDate.now().minusDays(1).toString()
    var date by remember { mutableStateOf(initial?.date ?: today) }
    var kind by remember { mutableStateOf(initial?.kind ?: HeadacheTracker.Kind.HEADACHE) }
    var pain by remember { mutableIntStateOf(initial?.pain ?: 5) }
    var started by remember { mutableStateOf(initial?.started ?: "") }
    var lasted by remember { mutableStateOf(initial?.lasted ?: "") }
    val where = remember { mutableStateListOf<String>().apply { addAll(initial?.where.orEmpty()) } }
    val symptoms = remember { mutableStateListOf<String>().apply { addAll(initial?.symptoms.orEmpty()) } }
    val triggers = remember { mutableStateListOf<String>().apply { addAll(initial?.triggers.orEmpty()) } }
    var tookMeds by remember { mutableStateOf(initial?.tookMeds ?: false) }
    var medicine by remember { mutableStateOf(initial?.medicine ?: "") }
    var relief by remember { mutableIntStateOf(initial?.relief ?: -1) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(if (initial != null) "Edit headache" else "Log a headache", color = TextPrimary, fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                if (initial == null) {
                    HeadLabel("When")
                    HeadChipRow(listOf("Today" to today, "Yesterday" to yesterday)) { (l, v) -> HeadChip(l, date == v) { date = v } }
                }
                HeadLabel("What kind")
                HeadChipRow(HeadacheTracker.Kind.values().toList()) { k -> HeadChip("${k.emoji} ${k.label}", kind == k) { kind = k } }
                HeadLabel("Pain: $pain / 10")
                Row(Modifier.fillMaxWidth()) {
                    (1..10).forEach { v ->
                        Box(
                            Modifier.weight(1f).padding(1.dp).clip(RoundedCornerShape(6.dp))
                                .background(if (v <= pain) HeadViolet.copy(alpha = 0.2f + v * 0.06f) else NeutralOverlay(0.05f))
                                .clickable(role = Role.Button, onClickLabel = "Pain $v of 10") { pain = v }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) { Text("$v", color = TextPrimary, fontSize = 11.sp) }
                    }
                }
                HeadLabel("Started")
                HeadChipRow(HeadacheTracker.STARTED) { s -> HeadChip(s, started == s) { started = if (started == s) "" else s } }
                HeadLabel("How long")
                HeadChipRow(HeadacheTracker.LASTED) { s -> HeadChip(s, lasted == s) { lasted = if (lasted == s) "" else s } }
                HeadLabel("Where")
                HeadChipRow(HeadacheTracker.WHERE) { s -> HeadChip(s, s in where) { if (s in where) where.remove(s) else where.add(s) } }
                HeadLabel("Also had")
                HeadChipRow(HeadacheTracker.SYMPTOMS) { s -> HeadChip(s, s in symptoms) { if (s in symptoms) symptoms.remove(s) else symptoms.add(s) } }
                HeadLabel("What might have set it off")
                HeadChipRow(HeadacheTracker.TRIGGERS) { s -> HeadChip(s, s in triggers) { if (s in triggers) triggers.remove(s) else triggers.add(s) } }
                HeadLabel("Medicine")
                HeadChipRow(listOf(false, true)) { v -> HeadChip(if (v) "Took medicine" else "None", tookMeds == v) { tookMeds = v; if (!v) relief = -1 } }
                if (tookMeds) {
                    OutlinedTextField(value = medicine, onValueChange = { medicine = it.take(60) }, singleLine = true,
                        label = { Text("Which one (optional)") }, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
                    HeadLabel("Did it help?")
                    HeadChipRow(HeadacheTracker.RELIEF.indices.toList()) { i -> HeadChip(HeadacheTracker.RELIEF[i], relief == i) { relief = i } }
                }
                OutlinedTextField(value = note, onValueChange = { note = it.take(300) }, label = { Text("Note (optional)") },
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
                Text("When you save, HolySteps also notes the air pressure, weather, light, screen time, sleep, steps and water for that day.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
                if (pain >= 9 || "Tingling or numbness" in symptoms)
                    Text("If this came on suddenly, is the worst of your life, or comes with weakness, confusion or trouble speaking, call your local emergency number.",
                        color = Color(0xFFF43F5E).readable(), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onSave(HeadacheTracker.Entry(
                    date = date, kind = kind, pain = pain, started = started, lasted = lasted,
                    where = where.toList(), symptoms = symptoms.toList(), triggers = triggers.toList(),
                    medicine = if (tookMeds) medicine.trim() else "", tookMeds = tookMeds, relief = if (tookMeds) relief else -1,
                    note = note.trim(), env = initial?.env ?: HeadacheTracker.Env(),
                ))
            }) { Text("Save", color = HeadViolet.readable(), fontWeight = FontWeight.Bold) }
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
private fun HeadLabel(text: String) {
    Text(text, color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
private fun <T> HeadChipRow(items: List<T>, chip: @Composable (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { chip(it) }
    }
}

@Composable
private fun HeadChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp))
            .background(if (selected) HeadViolet.copy(alpha = 0.28f) else NeutralOverlay(0.05f))
            .border(1.dp, if (selected) HeadViolet else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp, vertical = 7.dp)
    ) { Text(label, color = TextPrimary, fontSize = 12.sp) }
}

@Composable
private fun HeadButton(label: String, filled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(if (filled) HeadViolet else Color.Transparent)
            .border(1.dp, HeadViolet.copy(alpha = if (filled) 0f else 0.6f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (filled) Color.White else HeadViolet.readable(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

// ════════════════════════════════════════════════════════════════════════════
// Entry points: the Cycle, Vitality and Wellness tabs, and the daily check-in
// ════════════════════════════════════════════════════════════════════════════

/** A row on the Cycle, Vitality and Wellness tabs that opens the headache screen. */
@Composable
fun HeadacheEntryCard(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HeadacheTracker.init(ctx) }
    val detailed by HeadacheTracker.entries.collectAsState()
    val entries = remember(detailed, state.headaches) { allEntries(detailed, state.headaches) }
    val monthStart = LocalDate.now().minusDays(29).toString()
    val month = entries.count { it.date >= monthStart }
    val todayLogged = entries.any { it.date == todayString() }
    Row(
        modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, HeadViolet.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClickLabel = "Open headaches") { onNavigate("headaches") }.padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🧠", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Headaches & migraines", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(when {
                todayLogged -> "Logged today · $month in the last 30 days"
                month > 0 -> "$month in the last 30 days · tap to log or see what sets them off"
                else -> "Log one and HolySteps finds your triggers"
            }, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

/** A line under the daily check-in: log a headache without leaving the sheet. */
@Composable
fun HeadacheCheckInRow(viewModel: AppViewModel, state: AppState, inset: Boolean = true) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { HeadacheTracker.init(ctx) }
    val detailed by HeadacheTracker.entries.collectAsState()
    val todayEntry = remember(detailed, state.headaches) { allEntries(detailed, state.headaches).firstOrNull { it.date == todayString() } }
    val (save, delete) = rememberHeadacheSaver(viewModel, state)
    var open by remember { mutableStateOf(false) }
    if (open) HeadacheLogDialog(
        initial = todayEntry,
        onSave = { save(it, null); open = false },
        onDelete = todayEntry?.let { e -> { delete(e.date); open = false } },
        onDismiss = { open = false },
    )
    Row(
        Modifier.padding(horizontal = if (inset) 20.dp else 0.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(HeadViolet.copy(alpha = 0.10f)).clickable(role = Role.Button) { open = true }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🧠", fontSize = 18.sp)
        Spacer(Modifier.width(10.dp))
        Text(todayEntry?.let { "${it.kind.label} today · ${it.pain}/10 · tap to edit" } ?: "Headache or migraine today? Log it",
            color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Text("›", color = TextMuted, fontSize = 18.sp)
    }
}

/** Opt-in: a 3-second loudness check when HolySteps opens (at most once an hour), to see if loud days bring headaches. */
@Composable
private fun NoiseCard(todayMax: Int?, latest: Int?) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(EnvLog.noiseOn(ctx)) }
    var measuring by remember { mutableStateOf(false) }
    var reading by remember { mutableStateOf(latest) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) {
            EnvLog.setNoiseOn(ctx, true); on = true
            scope.launch { measuring = true; reading = EnvLog.noiseNow(ctx) ?: reading; measuring = false }
        }
    }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔊 Noise around you", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = on, onCheckedChange = { want ->
                if (!want) { EnvLog.setNoiseOn(ctx, false); on = false }
                else if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    EnvLog.setNoiseOn(ctx, true); on = true
                    scope.launch { measuring = true; reading = EnvLog.noiseNow(ctx) ?: reading; measuring = false }
                } else micLauncher.launch(Manifest.permission.RECORD_AUDIO)
            })
        }
        Spacer(Modifier.height(4.dp))
        Text(
            if (!on) "Loud places can bring on headaches. Turn this on and HolySteps listens for 3 seconds when you open the app (at most once an hour) and keeps only how loud it was. Nothing is recorded."
            else "HolySteps checks for 3 seconds when you open the app, at most once an hour, and keeps only how loud it was. Nothing is recorded.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        if (on) {
            val show = reading ?: todayMax
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    measuring -> "Listening…"
                    show == null -> "No reading yet today."
                    else -> "About $show dB · " + when {
                        show >= 85 -> "very loud"
                        show >= EnvLog.LOUD_DB -> "loud"
                        show >= 50 -> "normal"
                        else -> "quiet"
                    }
                }, color = TextPrimary, fontSize = 13.sp
            )
            Spacer(Modifier.height(8.dp))
            HeadButton("Measure now", filled = false) {
                if (!measuring) scope.launch { measuring = true; reading = EnvLog.noiseNow(ctx) ?: reading; measuring = false }
            }
            Text("Phone microphones aren't sound meters, so the number is a rough guide.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
