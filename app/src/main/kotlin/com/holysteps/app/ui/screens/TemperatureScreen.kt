package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.RequiresApi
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.holysteps.app.data.*
import com.holysteps.app.health.TemperatureReader
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Warm = Color(0xFFF97316)
private val Danger = Color(0xFFEF4444)
private val Calm = Color(0xFF38BDF8)

private fun tone(l: TempLog.Level) = when (l) {
    TempLog.Level.CALL_NOW -> Danger
    TempLog.Level.CALL_DOCTOR -> Warm
    TempLog.Level.FEVER -> Color(0xFFF59E0B)
    TempLog.Level.CHECK -> Color(0xFFA78BFA)
    else -> Color(0xFF10B981)
}

/** Temperature: log a reading from a thermometer, or read one from a watch, ring or Pixel, and see what it means. */
@Composable
fun TemperatureScreen(state: AppState, viewModel: AppViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { TempLog.init(ctx) }
    val mine by TempLog.entries.collectAsState()
    var imported by remember { mutableStateOf<List<TempLog.Entry>>(emptyList()) }
    var nights by remember { mutableStateOf<List<Pair<String, Double>>>(emptyList()) }
    var logging by remember { mutableStateOf(false) }
    val pregnancyYear = state.user.cycleGoal == CycleGoal.PREGNANT || state.user.cycleGoal == CycleGoal.POSTPARTUM
    val all = remember(mine, imported) { (mine + imported).distinctBy { it.ms to it.who }.sortedBy { it.ms } }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("🌡️ TEMPERATURE", "Temperature log", Warm, onBack)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 40.dp)) {
            // Wellness wording (review M1): a log of your own thermometer readings, with the one safety pointer up top.
            Text(TempLog.BABY_SAFETY, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
            Text(TempLog.LOG_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp))
            // ── Latest reading and what it means ──
            val latest = all.lastOrNull()
            if (latest != null) {
                val a = TempLog.assess(latest, all.filter { it.ms < latest.ms }, pregnancyYear)
                CareCard(tint = tone(a.level)) {
                    Text(TempLog.fmt(latest.f), color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${latest.site.label} · ${if (latest.who == TempLog.ME) "Me" else latest.who} · ${latest.age.label} · ${whenText(latest.ms)}", color = TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    Text(a.title, color = tone(a.level), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    a.lines.forEach { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp)) }
                }
            } else {
                CareCard {
                    CareTitle("Check for a fever")
                    Text("Take a temperature with a digital thermometer and log it here. HolySteps tells you what it means for that person's age, and when to call the doctor.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { logging = true }, modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                Text("🌡️  Log a temperature", fontWeight = FontWeight.Bold, color = HarmonyOnGold)
            }
            Spacer(Modifier.height(16.dp))

            // ── Watch, ring or Pixel ──
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) DeviceTemps(onLoaded = { b, n -> imported = b; nights = n })
            TempLog.trend(nights)?.let { t ->
                Spacer(Modifier.height(12.dp))
                CareCard(tint = if (t.notable) Warm else null) {
                    CareTitle("🌙 Night skin temperature")
                    val sign = if (t.riseF >= 0) "+" else "−"
                    Text("Last night: $sign${"%.1f".format(Locale.US, kotlin.math.abs(t.riseF))}°F compared with your usual (${t.nights} nights).",
                        color = TextPrimary, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
                    Text(if (t.notable) "That's a big rise for you. It can come before a cold or flu. Take a real temperature, and rest if you can."
                        else "Watches and rings measure skin, not body temperature, so this shows changes, not a fever.",
                        color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }

            // ── History ──
            if (all.isNotEmpty()) {
                Spacer(Modifier.height(16.dp))
                Text("Recent readings", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
                CareCard {
                    all.takeLast(12).asReversed().forEach { e ->
                        val a = TempLog.assess(e, all.filter { it.ms < e.ms }, pregnancyYear)
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(10.dp).clip(RoundedCornerShape(5.dp)).background(tone(a.level)))
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${TempLog.fmt(e.f)} · ${a.title}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text("${if (e.who == TempLog.ME) "Me" else e.who} · ${e.site.label} · ${whenText(e.ms)}${if (e.source != "manual") " · from your device" else ""}",
                                    color = TextMuted, fontSize = 11.sp)
                            }
                            if (e.source == "manual") Text("✕", color = TextMuted, fontSize = 14.sp,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { TempLog.delete(ctx, e.ms) }.padding(8.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("Delete") })
                        }
                    }
                }
            }

            // ── How to take it ──
            Spacer(Modifier.height(16.dp))
            Text("Getting an accurate reading", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, bottom = 8.dp))
            CareCard {
                CareBullets(listOf(
                    "Under 3 months: rectal is the most accurate. Armpit is fine for a first check; if it's over 99°F, check rectally.",
                    "3 months to 4 years: rectal or forehead. Ear thermometers work from 6 months.",
                    "4 years and up: by mouth, forehead or ear. Wait 15 minutes after eating or drinking.",
                    "A fever starts at 100.4°F rectal, forehead or ear; 100°F by mouth; 99°F in the armpit.",
                    "Phones can't take a body temperature on their own (only phones with a built-in thermometer, like the Pixel 8 Pro). Use a digital thermometer; they cost about \$10.",
                ), "•", Calm)
            }
            Text("Not medical advice. If you're worried, call your doctor, whatever the number says.", color = TextSubtle, fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
        }
    }

    if (logging) LogTempDialog(
        cycling = !pregnancyYear && state.user.lastPeriodStart.isNotBlank(),
        onDismiss = { logging = false },
        onSave = { e, morning ->
            TempLog.add(ctx, e)
            // Taken first thing on waking by a woman tracking her cycle: it also counts as her morning (basal) temperature.
            if (morning && e.who == TempLog.ME && e.f in 94.0..101.5) {
                val day = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(e.ms))
                viewModel.logCycleSign(state.cycleSigns[day]?.copy(bbtF = e.f) ?: CycleSigns.Day(day, bbtF = e.f))
            }
            logging = false
        })
}

@RequiresApi(Build.VERSION_CODES.P)
@Composable
private fun DeviceTemps(onLoaded: (List<TempLog.Entry>, List<Pair<String, Double>>) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    if (!TemperatureReader.available(ctx)) return
    var granted by remember { mutableStateOf<Set<String>?>(null) }
    val wanted = remember { TemperatureReader.permissions(ctx) }
    suspend fun load() {
        granted = TemperatureReader.granted(ctx)
        onLoaded(runCatching { TemperatureReader.bodyTemps(ctx) }.getOrDefault(emptyList()), runCatching { TemperatureReader.skinNights(ctx) }.getOrDefault(emptyList()))
    }
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { scope.launch { load() } }
    LaunchedEffect(Unit) { load() }
    val g = granted ?: return
    if (wanted.any { it !in g }) {
        CareCard {
            CareTitle("⌚ From a watch, ring or Pixel")
            Text("Bring in temperatures from the Pixel Thermometer, a smart thermometer, or the nightly skin temperature from a Galaxy Watch, Oura ring, Pixel Watch or Fitbit. HolySteps only reads them.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(8.dp))
            Text("Why: body temperature shows a thermometer app's readings here with fever guidance; skin temperature shows how last night compared with your usual nights.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(6.dp))
            OutlinedButton(onClick = { request.launch(wanted) }, shape = RoundedCornerShape(12.dp)) { Text("Allow in Health Connect") }
        }
    }
}

@Composable
private fun LogTempDialog(cycling: Boolean, onDismiss: () -> Unit, onSave: (TempLog.Entry, Boolean) -> Unit) {
    var text by remember { mutableStateOf("") }
    var celsius by remember { mutableStateOf(false) }
    var forMe by remember { mutableStateOf(true) }
    var name by remember { mutableStateOf("") }
    var age by remember { mutableStateOf(TempLog.Age.ADULT) }
    var site by remember { mutableStateOf(TempLog.Site.ORAL) }
    var morning by remember { mutableStateOf(false) }
    val value = text.replace(',', '.').toDoubleOrNull()
    val f = value?.let { if (celsius) TempLog.cToF(it) else it }
    val ok = f != null && TempLog.plausible(f) && (forMe || name.isNotBlank())
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Log a temperature", color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = text, onValueChange = { text = it.take(6) }, singleLine = true, modifier = Modifier.weight(1f),
                        label = { Text(if (celsius) "°C" else "°F") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = text.isNotBlank() && (f == null || !TempLog.plausible(f)))
                    Spacer(Modifier.width(8.dp))
                    Pick(if (celsius) "°C" else "°F", true) { celsius = !celsius }
                }
                Label("Who")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pick("Me", forMe) { forMe = true; age = TempLog.Age.ADULT; site = TempLog.Site.ORAL }
                    Pick("Someone else", !forMe) { forMe = false; age = TempLog.Age.UNDER_3M; site = TempLog.Site.RECTAL }
                }
                if (!forMe) {
                    OutlinedTextField(value = name, onValueChange = { name = it.take(30) }, singleLine = true, label = { Text("Their name") }, modifier = Modifier.fillMaxWidth())
                    Label("Age")
                    // The best site for each age (AAP): rectal under 4 (forehead is also accurate from 3 months), mouth from 4.
                    TempLog.Age.values().forEach { a -> Pick(a.label, age == a, Modifier.fillMaxWidth()) {
                        age = a
                        site = if (a == TempLog.Age.ADULT || a == TempLog.Age.Y2_PLUS) TempLog.Site.ORAL else TempLog.Site.RECTAL
                    } }
                }
                Label("Where it was taken")
                TempLog.Site.values().toList().chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { row.forEach { s -> Pick(s.label, site == s, Modifier.weight(1f)) { site = s } } }
                }
                if (forMe && cycling) Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = morning, onCheckedChange = { morning = it })
                    Text("Taken right after waking, before getting up (also counts toward my fertility signs)", color = TextSecondary, fontSize = 12.sp)
                }
            }
        },
        confirmButton = { TextButton(enabled = ok, onClick = {
            onSave(TempLog.Entry(System.currentTimeMillis(), f!!, site, if (forMe) TempLog.Age.ADULT else age, if (forMe) TempLog.ME else name.trim()), morning && forMe)
        }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun Label(t: String) = Text(t, color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)

@Composable
private fun Pick(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(if (on) Warm.copy(alpha = 0.18f) else BgDark)
        .border(1.dp, if (on) Warm.copy(alpha = 0.6f) else NeutralOverlay(0.10f), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 10.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (on) TextPrimary else TextSecondary, fontSize = 13.sp)
    }
}

private fun whenText(ms: Long): String = SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(ms))
