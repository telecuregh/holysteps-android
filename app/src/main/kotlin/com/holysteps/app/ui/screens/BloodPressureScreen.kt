package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/** Blood pressure at home: log (2 readings a sitting), averages and trend, warning signs, reminders and a doctor report. */
@Composable
fun BloodPressureScreen(state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    LaunchedEffect(Unit) { if (BloodPressure.readings.value.isEmpty()) BloodPressure.init(context) }
    val readings by BloodPressure.readings.collectAsState()
    val reminders by BloodPressure.reminders.collectAsState()
    val meds by HealthHelper.meds.collectAsState()
    val taken by HealthHelper.taken.collectAsState()
    val babyData by BabyStore.flow(context).collectAsState(initial = BabyData())
    val perinatalStatus = remember(state.user.cycleGoal, state.postpartumChecks, babyData.babies) {
        PerinatalSafety.resolve(state.user.cycleGoal, babyData.babies.map { it.birth }, state.postpartumChecks)
    }
    val perinatal = perinatalStatus.active
    val sittings = remember(readings) { BloodPressure.sittings(readings) }
    val week = remember(sittings) { BloodPressure.average(BloodPressure.window(sittings, 7)) }
    val month = remember(sittings) { BloodPressure.average(BloodPressure.window(sittings, 30)) }
    val alert = remember(readings, perinatal) { BloodPressure.alert(readings, perinatal) }
    val medEffect = remember(readings, meds, taken) { BloodPressure.medicineEffect(readings, meds, taken) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 48.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(8.dp))
            Text("❤️ Blood pressure", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
            Text("Measured at home, kept on this phone.", color = TextMuted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(8.dp))
        com.holysteps.app.ui.components.SubTabs(listOf("Log", "Trends", "Reminders", "Report"), tab, { tab = it })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
            alert?.let { a ->
                val bg = when (a.level) { Numbers.Band.URGENT -> Color(0xFF7F1D1D); Numbers.Band.HIGH -> Color(0xFF78350F); else -> Color(0xFF1E3A5F) }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(bg.copy(alpha = 0.7f)).padding(14.dp)) {
                    Text("⚠️ ${a.title}", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(a.words, color = Color.White, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                    if (a.level == Numbers.Band.URGENT) Text("Call your local emergency number now if you have chest pain, shortness of breath, back pain, numbness or weakness, vision changes or trouble speaking.",
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
            }
            if (perinatal) {
                GlassCard(Modifier.fillMaxWidth()) {
                    Text("Pregnancy and recent-birth safety is on", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        if (perinatalStatus.source == PerinatalSafety.Source.UNDATED_POSTPARTUM)
                            "HolySteps is using the safer pregnancy blood-pressure thresholds because your profile says postpartum. Add your baby's birth date in Baby so this setting can expire after one year."
                        else "HolySteps uses the safer blood-pressure thresholds for pregnancy and the first year after birth, based on private information stored on this phone.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp,
                    )
                }
                Spacer(Modifier.height(12.dp))
            }
            when (tab) {
                0 -> LogTab(context, onNavigate, readings, sittings, week, perinatal)
                1 -> TrendsTab(sittings, week, month, medEffect)
                2 -> RemindersTab(context, reminders, readings)
                else -> ReportTab(context, readings, meds, onNavigate)
            }
            Spacer(Modifier.height(16.dp))
            Text("Home readings help your doctor; they don't diagnose. The ranges are reference ranges from the AHA, for conversations with your doctor. In an emergency, call your local emergency number.",
                color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(40.dp))
        }
    }
}

@Composable
private fun LogTab(context: android.content.Context, onNavigate: (String) -> Unit, readings: List<BloodPressure.Reading>, sittings: List<BloodPressure.Sitting>, week: BloodPressure.Avg?, perinatal: Boolean) {
    var sys by rememberSaveable { mutableStateOf("") }
    var dia by rememberSaveable { mutableStateOf("") }
    var pulse by rememberSaveable { mutableStateOf("") }
    var note by remember { mutableStateOf<String?>(null) }
    week?.let {
        GlassCard(Modifier.fillMaxWidth()) {
            Text("This week at home", color = TextMuted, fontSize = 12.sp)
            Text("${it.sys}/${it.dia}", color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("${BloodPressure.range(it.sys, it.dia)} · ${it.sittings} sittings", color = TextSecondary, fontSize = 13.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Bluetooth cuff", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Have a cuff with Bluetooth? Connect it and its readings come straight here.", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { onNavigate("bp_cuff") }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("Connect a cuff") }
    }
    Spacer(Modifier.height(12.dp))
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Add a reading", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Take 2 readings 1 minute apart and add both; they count as one sitting.", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(sys, { sys = it.filter(Char::isDigit).take(3) }, label = { Text("Top") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(dia, { dia = it.filter(Char::isDigit).take(3) }, label = { Text("Bottom") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            OutlinedTextField(pulse, { pulse = it.filter(Char::isDigit).take(3) }, label = { Text("Pulse") }, singleLine = true, modifier = Modifier.weight(1f),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
        }
        val s = sys.toIntOrNull(); val d = dia.toIntOrNull()
        val ok = s != null && d != null && s in 60..260 && d in 30..180 && s > d
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            BloodPressure.add(context, BloodPressure.Reading(System.currentTimeMillis(), s!!, d!!, pulse.toIntOrNull()?.takeIf { it in 30..220 }))
            note = Numbers.judge(BodyBasics.NumberKind.BP, s.toDouble(), d.toDouble(), perinatal = perinatal)?.words
            sys = ""; dia = ""; pulse = ""
        }, enabled = ok, modifier = Modifier.fillMaxWidth()) { Text("Save reading") }
        note?.let { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
    Spacer(Modifier.height(12.dp))
    GlassCard(Modifier.fillMaxWidth()) {
        Text("How to measure", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        listOf("No caffeine, exercise or smoking for 30 minutes before.", "Empty your bladder, then sit quietly for 5 minutes.",
            "Back supported, feet flat, legs uncrossed.", "Cuff on bare upper arm, arm resting at heart level.", "Don't talk. Take 2 readings 1 minute apart.",
            "Morning before medicine, and again in the evening.").forEach { Text("• $it", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp) }
    }
    if (sittings.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        Text("Recent", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        val fmt = remember { java.time.format.DateTimeFormatter.ofPattern("EEE MMM d · h:mm a", java.util.Locale.US) }
        sittings.takeLast(14).reversed().forEach { x ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(java.time.Instant.ofEpochMilli(x.atMs).atZone(java.time.ZoneId.systemDefault()).format(fmt), color = TextMuted, fontSize = 12.sp)
                    // One sitting is never labeled (review M1): only averages get a reference range.
                    if (x.count > 1) Text("Average of ${x.count}", color = TextSubtle, fontSize = 11.sp)
                }
                Text("${x.sys}/${x.dia}" + (x.pulse?.let { "  ♥$it" } ?: ""), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("  ✕", color = TextSubtle, fontSize = 13.sp, modifier = Modifier.clickable {
                    readings.filter { it.atMs >= x.atMs && it.atMs - x.atMs <= BloodPressure.SITTING_MS }.forEach { BloodPressure.remove(context, it) }
                })
            }
        }
    }
}

@Composable
private fun TrendsTab(sittings: List<BloodPressure.Sitting>, week: BloodPressure.Avg?, month: BloodPressure.Avg?, medEffect: Pair<BloodPressure.Avg, BloodPressure.Avg>?) {
    if (sittings.size < 2) { Text("Add a few readings and your averages and trend show here.", color = TextMuted, fontSize = 14.sp); return }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("7 days" to week, "30 days" to month).forEach { (label, a) ->
            GlassCard(Modifier.weight(1f)) {
                Text(label, color = TextMuted, fontSize = 12.sp)
                Text(a?.let { "${it.sys}/${it.dia}" } ?: "—", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(a?.let { BloodPressure.range(it.sys, it.dia) } ?: "", color = TextSecondary, fontSize = 12.sp)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    val am = BloodPressure.average(BloodPressure.window(sittings, 30).filter { it.morning })
    val pm = BloodPressure.average(BloodPressure.window(sittings, 30).filter { !it.morning })
    if (am != null && pm != null) Text("Mornings ${am.sys}/${am.dia} · evenings ${pm.sys}/${pm.dia}", color = TextSecondary, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    // Top number over the last 30 days, with the 130 and 120 lines.
    val pts = BloodPressure.window(sittings, 30)
    if (pts.size >= 2) {
        val line = PurpleText; val guide = TextSubtle
        Canvas(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(10.dp)) {
            val lo = minOf(100, pts.minOf { it.sys } - 5); val hi = maxOf(160, pts.maxOf { it.sys } + 5)
            fun y(v: Int) = size.height * (1f - (v - lo).toFloat() / (hi - lo))
            listOf(120, 130).forEach { g -> drawLine(guide, Offset(0f, y(g)), Offset(size.width, y(g)), strokeWidth = 1f) }
            val t0 = pts.first().atMs; val span = (pts.last().atMs - t0).coerceAtLeast(1L)
            pts.zipWithNext().forEach { (a, b) ->
                drawLine(line, Offset(size.width * (a.atMs - t0) / span, y(a.sys)), Offset(size.width * (b.atMs - t0) / span, y(b.sys)), strokeWidth = 4f)
            }
        }
        Text("Top number, last 30 days. Lines at 120 and 130.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    medEffect?.let { (on, off) ->
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Your medicine and your readings", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("Days you took every dose: ${on.sys}/${on.dia}. Days a dose was missed: ${off.sys}/${off.dia}.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            if (off.sys - on.sys >= 5) Text("Missed doses go with higher readings for you. Reminders can help; never change a dose without your doctor.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun RemindersTab(context: android.content.Context, r: BloodPressure.Reminders, readings: List<BloodPressure.Reading>) {
    fun label(m: Int) = String.format(java.util.Locale.US, "%d:%02d %s", if (m / 60 % 12 == 0) 12 else m / 60 % 12, m % 60, if (m < 720) "AM" else "PM")
    if (r.on) { com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier, needExact = true); Spacer(Modifier.height(8.dp)) }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Remind me to measure", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("Morning and evening. Skipped when you've already measured.", color = TextMuted, fontSize = 12.sp)
            }
            Switch(r.on, { BloodPressure.setReminders(context, r.copy(on = it)) })
        }
        if (r.on) listOf("Morning" to r.morning, "Evening" to r.evening).forEach { (name, m) ->
            Text("$name · ${label(m)} ›", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).clickable {
                android.app.TimePickerDialog(context, { _, h, mm -> val v = h * 60 + mm
                    BloodPressure.setReminders(context, if (name == "Morning") r.copy(morning = v) else r.copy(evening = v)) }, m / 60, m % 60, false).show()
            })
        }
    }
    Spacer(Modifier.height(12.dp))
    val (am, pm) = remember(readings) { BloodPressure.weekCheck(readings) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Before a doctor visit", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Measure twice a day for 7 days. This week: ${am.coerceAtMost(7)} of 7 mornings, ${pm.coerceAtMost(7)} of 7 evenings.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        LinearProgressIndicator(progress = { ((am.coerceAtMost(7) + pm.coerceAtMost(7)) / 14f) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
    }
    Spacer(Modifier.height(12.dp))
    Text("Medicine reminders are in Wellness helper (they learn when you really take each one).", color = TextMuted, fontSize = 12.sp)
}

@Composable
private fun ReportTab(context: android.content.Context, readings: List<BloodPressure.Reading>, meds: List<HealthHelper.Medicine>, onNavigate: (String) -> Unit) {
    val text = remember(readings, meds) { BloodPressure.report(readings, meds) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("For your doctor", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        Text("Your averages and every sitting from the last 30 days. You choose who gets it.", color = TextMuted, fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Button(onClick = {
            context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "Home blood pressure report").putExtra(Intent.EXTRA_TEXT, text), "Share report"))
        }, enabled = readings.isNotEmpty(), modifier = Modifier.fillMaxWidth()) { Text("Share report") }
    }
    Spacer(Modifier.height(12.dp))
    Text(text, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
}
