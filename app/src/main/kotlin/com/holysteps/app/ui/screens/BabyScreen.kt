@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import androidx.compose.foundation.Canvas
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.BabyNoise
import com.holysteps.app.data.*
import com.holysteps.app.data.BabyLog.Kind
import com.holysteps.app.data.BabyLog.Side
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

private val Sky = Color(0xFF38BDF8)
private val Rose = Color(0xFFF472B6)
private val Alert = Color(0xFFEF4444)

private enum class BabyTab(val label: String) { TODAY("Today"), GROWTH("Growth"), MILESTONES("Milestones"), MOMENTS("Moments"), SLEEP("Sleep & safety") }

/**
 * Baby tracker: feeds with a side timer, bottles, solids, pumping, sleep, diapers, WHO growth percentiles, CDC
 * milestones, a wake-window guide, white noise, safe sleep and when to call the doctor. On the phone only; comes with the Cycle or Wellness plan (see Navigation).
 */
@Composable
fun BabyScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val data by remember { BabyStore.flow(context) }.collectAsState(BabyData())
    val faith = state.user.contentMode.isFaith
    var tab by rememberSaveable { mutableStateOf(BabyTab.TODAY) }
    var editBaby by remember { mutableStateOf<BabyLog.Baby?>(null) }
    var addingBaby by remember { mutableStateOf(false) }
    var sharing by remember { mutableStateOf(com.holysteps.app.data.InvitePrefill.peek("baby") != null) }
    // Shared babies: catch up when the screen opens, then every 30 seconds while it's open.
    LaunchedEffect(data.shares.size) { if (data.shares.isNotEmpty()) while (true) { runCatching { BabyShare.sync(context) }; delay(30_000) } }
    val imperial = data.imperial ?: BabyLog.defaultImperial()
    val baby = data.baby

    // Ticks once a second while a timer runs, otherwise once a minute (for "2 h ago" labels).
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val ticking = data.timers.isNotEmpty()
    LaunchedEffect(ticking) { while (true) { now = System.currentTimeMillis(); delay(if (ticking) 1_000 else 30_000) } }

    if (addingBaby || editBaby != null) {
        BabyDialog(editBaby, onDismiss = { addingBaby = false; editBaby = null },
            onSave = { b -> scope.launch { BabyStore.saveBaby(context, b) }; addingBaby = false; editBaby = null },
            onDelete = editBaby?.let { b -> { scope.launch { BabyStore.deleteBaby(context, b.id) }; editBaby = null } })
    }

    if (sharing) ShareDialog(data, data.baby, onDismiss = { sharing = false })

    Column(Modifier.fillMaxSize().background(BgDark)) {
        CareHeader("👶 BABY", baby?.let { "${it.name.ifBlank { "Your baby" }} · ${BabyLog.ageLabel(it.birth, todayString())}" } ?: "Baby tracker", Sky, onBack)
        if (!data.loaded) return@Column
        if (baby == null) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
                CareCard(tint = Sky) {
                    CareTitle("Track feeds, sleep, diapers and growth")
                    Spacer(Modifier.height(6.dp))
                    CareBullets(listOf(
                        "Breastfeeding timer for each side, and which side to start on next",
                        "Bottles, solids and pumping",
                        "Sleep timer, a wake-window guide and white noise",
                        "Wet and dirty diapers, with a nudge if the count looks low",
                        "Weight, length and head size on the WHO growth charts",
                        "CDC milestones for each age, and when to call the doctor",
                        "A summary to share with your doctor, partner or sitter",
                    ), "✓", Sky)
                    Spacer(Modifier.height(10.dp))
                    CarePill("Add your baby", Sky, Modifier.fillMaxWidth(), filled = true) { addingBaby = true }
                    Spacer(Modifier.height(8.dp))
                    CarePill("Join a baby shared with me", Sky, Modifier.fillMaxWidth()) { sharing = true }
                    Spacer(Modifier.height(8.dp))
                    Text("Everything stays on this phone, and in your encrypted backup if you turn that on. A guide, not medical advice.", color = TextMuted, fontSize = 11.sp)
                }
            }
            return@Column
        }

        // Babies (twins, siblings) and tabs
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (data.babies.size > 1) data.babies.forEach { b ->
                val on = b.id == baby.id
                Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Sky.copy(alpha = 0.22f) else NeutralOverlay(0.05f))
                    .selectable(on, role = Role.Tab) { scope.launch { BabyStore.select(context, b.id) } }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(b.name.ifBlank { "Baby" }, color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(if (data.shareOf(baby.id) != null) "👥 Shared" else "Share", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { sharing = true }.padding(6.dp))
            Text("Edit", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { editBaby = baby }.padding(6.dp))
            if (data.babies.size < BabyLog.MAX_BABIES) Text("+ Baby", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { addingBaby = true }.padding(6.dp))
        }
        ScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 16.dp, containerColor = Color.Transparent, contentColor = TextPrimary) {
            BabyTab.values().forEach { t -> Tab(selected = t == tab, onClick = { tab = t }, text = { Text(t.label, fontSize = 13.sp) }) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(top = 12.dp, bottom = 32.dp)) {
            when (tab) {
                BabyTab.TODAY -> TodayTab(context, data, baby, imperial, now)
                BabyTab.GROWTH -> GrowthTab(context, data, baby, imperial)
                BabyTab.MILESTONES -> MilestonesTab(context, data, baby)
                BabyTab.MOMENTS -> MomentsTab(context, data, baby)
                BabyTab.SLEEP -> SleepTab(context, data, baby, now, faith, imperial, onNavigate)
            }
        }
    }
}

// ── Today ──────────────────────────────────────────────────────────────────

@Composable
private fun TodayTab(context: Context, data: BabyData, baby: BabyLog.Baby, imperial: Boolean, now: Long) {
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<Kind?>(null) }
    var showAll by rememberSaveable { mutableStateOf(false) }
    val feed = data.timer(Kind.BREAST)
    val sleep = data.timer(Kind.SLEEP)
    val today = todayString()
    val next = BabyLog.nextSide(data.entries, baby.id)

    dialog?.let { k ->
        EntryDialog(k, baby, imperial, onDismiss = { dialog = null }) { e -> scope.launch { BabyStore.add(context, e) }; dialog = null }
    }

    // Running timers
    if (feed != null) {
        CareCard(tint = Rose) {
            CareTitle("🤱 Breastfeeding · ${BabyLog.clock(feed.elapsed(now))}")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Side.values().forEach { s ->
                    val running = feed.side == s
                    val ms = if (s == Side.LEFT) feed.leftNow(now) else feed.rightNow(now)
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (running) Rose.copy(alpha = 0.3f) else NeutralOverlay(0.06f))
                            .border(1.dp, if (running) Rose else Color.Transparent, RoundedCornerShape(14.dp))
                            .clickable(role = Role.Button, onClickLabel = if (running) "Pause" else "Feed on ${s.label.lowercase()}") {
                                scope.launch { if (running) BabyStore.pauseFeed(context, baby.id) else BabyStore.startFeed(context, baby.id, s) }
                            }.padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(s.label, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text(BabyLog.clock(ms), color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(if (running) "Tap to pause" else "Tap to switch", color = TextSecondary, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarePill("Discard", Rose, Modifier.weight(1f)) { scope.launch { BabyStore.stopTimer(context, baby.id, Kind.BREAST, save = false) } }
                CarePill("Done · save", Rose, Modifier.weight(1f), filled = true) { scope.launch { BabyStore.stopTimer(context, baby.id, Kind.BREAST) } }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if (sleep != null) {
        CareCard(tint = PurplePrimary) {
            CareTitle("😴 Asleep · ${BabyLog.minutes(sleep.elapsed(now)).let { if (sleep.elapsed(now) < 60_000) BabyLog.clock(sleep.elapsed(now)) else it }}")
            Text("Since ${BabyLog.timeOfDay(sleep.start)}", color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CarePill("Discard", PurplePrimary, Modifier.weight(1f)) { scope.launch { BabyStore.stopTimer(context, baby.id, Kind.SLEEP, save = false) } }
                CarePill("Woke up · save", PurplePrimary, Modifier.weight(1f), filled = true) { scope.launch { BabyStore.stopTimer(context, baby.id, Kind.SLEEP) } }
            }
        }
        Spacer(Modifier.height(12.dp))
    }

    // Quick log
    CareCard {
        CareTitle("Log")
        Spacer(Modifier.height(8.dp))
        if (feed == null) {
            Text(next?.let { "Breastfeed · start on the ${it.label.lowercase()} (you started on the ${it.other.label.lowercase()} last time)" } ?: "Breastfeed · tap the side you're starting on",
                color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Side.values().forEach { s ->
                    CarePill("🤱 ${s.label}${if (s == next) " ★" else ""}", Rose, Modifier.weight(1f), filled = s == next) { scope.launch { BabyStore.startFeed(context, baby.id, s) } }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CarePill("🍼 Bottle", Sky) { dialog = Kind.BOTTLE }
            CarePill("🥣 Solids", Sky) { dialog = Kind.SOLIDS }
            CarePill("🫙 Pumping", Sky) { dialog = Kind.PUMP }
            CarePill("🤱 Past feed", Rose) { dialog = Kind.BREAST }
            if (sleep == null) CarePill("😴 Asleep now", PurplePrimary) { scope.launch { BabyStore.startSleep(context, baby.id) } }
            CarePill("😴 Past sleep", PurplePrimary) { dialog = Kind.SLEEP }
        }
        Spacer(Modifier.height(10.dp))
        Text("Diaper", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BabyLog.Diaper.values().forEach { d ->
                CarePill("${d.emoji}\n${d.label}", Sky, Modifier.weight(1f)) {
                    val t = System.currentTimeMillis()
                    scope.launch { BabyStore.add(context, BabyLog.Entry(BabyLog.newId(t), baby.id, Kind.DIAPER, t, diaper = d)) }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        if (data.feedReminderMin > 0) { com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier, needExact = true); Spacer(Modifier.height(6.dp)) }
        Text("Remind me about the next feed", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BabyFeedReminder.CHOICES.forEach { m ->
                CarePill(if (m == 0) "Off" else if (m % 60 == 0) "${m / 60} h" else "${m / 60}½ h", Sky, Modifier.weight(1f), filled = data.feedReminderMin == m) {
                    scope.launch { BabyStore.setFeedReminder(context, m) }
                }
            }
        }
        if (data.feedReminderMin > 0) Text("A reminder ${if (data.feedReminderMin % 60 == 0) "${data.feedReminderMin / 60} hours" else "${data.feedReminderMin / 60}½ hours"} after each feed starts. Logging a feed moves it.",
            color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(12.dp))

    // Today so far
    val (from, to) = remember(today) { BabyLog.dayBounds(today) }
    val s = remember(data.entries, baby.id, today, now / 60_000) { BabyLog.summary(data.entries, baby.id, from, to) }
    val ageDays = BabyLog.ageDays(baby.birth, today)
    CareCard(tint = Sky) {
        CareTitle("Today so far")
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Feeds", "${s.feeds}", Modifier.weight(1f))
            Stat("Sleep", BabyLog.minutes(s.sleepMinutes * 60_000L), Modifier.weight(1f))
            Stat("Wet", "${s.wet}", Modifier.weight(1f))
            Stat("Dirty", "${s.dirty}", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        val lines = buildList {
            if (s.breastFeeds > 0) add("Breast: ${s.breastFeeds} feed${if (s.breastFeeds == 1) "" else "s"}, ${s.breastMinutes} min")
            if (s.bottles > 0) add("Bottles: ${s.bottles}, ${BabyLog.formatVolume(s.bottleMl, imperial)}")
            if (s.pumpedMl > 0) add("Pumped: ${BabyLog.formatVolume(s.pumpedMl, imperial)}")
            s.lastFeed?.let { add("Last feed ${ago(now - it)} (${BabyLog.timeOfDay(it)})") }
            if (sleep == null) s.lastWake?.let { w ->
                add("Awake for ${BabyLog.minutes(now - w)}")
                BabyLog.nextSleepWindow(ageDays, w)?.let { (a, b) -> if (b > now) add("Next sleep likely to go well around ${BabyLog.timeOfDay(a)}–${BabyLog.timeOfDay(b)}") }
            }
        }
        lines.forEach { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }
    }
    BabyLog.flags(data.entries, baby, now, today).forEach {
        Spacer(Modifier.height(8.dp))
        CareCard(tint = Alert) { Text("⚠️ $it", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp) }
    }
    Spacer(Modifier.height(16.dp))

    // Timeline
    SectionHeader("Log")
    val shown = remember(data.entries, baby.id, showAll) {
        val cutoff = System.currentTimeMillis() - (if (showAll) 7 else 1) * 86_400_000L
        data.entries.filter { (it.babyId == baby.id || (it.kind == Kind.PUMP && it.babyId.isBlank())) && it.start >= cutoff }.sortedByDescending { it.start }
    }
    var confirmDelete by remember { mutableStateOf<BabyLog.Entry?>(null) }
    confirmDelete?.let { e ->
        AlertDialog(onDismissRequest = { confirmDelete = null }, title = { Text("Delete this entry?") }, text = { Text(BabyLog.describe(e, imperial)) },
            confirmButton = { TextButton(onClick = { scope.launch { BabyStore.delete(context, e.id) }; confirmDelete = null }) { Text("Delete", color = Alert) } },
            dismissButton = { TextButton(onClick = { confirmDelete = null }) { Text("Cancel") } })
    }
    CareCard {
        if (shown.isEmpty()) Text("Nothing logged in the last ${if (showAll) "7 days" else "24 hours"}.", color = TextSecondary, fontSize = 13.sp)
        var lastDay = ""
        shown.forEach { e ->
            val d = dayLabel(e.start)
            if (d != lastDay) { lastDay = d; Text(d, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp)) }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Delete") { confirmDelete = e }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(BabyLog.timeOfDay(e.start), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(72.dp))
                Text(e.kind.emoji, fontSize = 14.sp, modifier = Modifier.width(26.dp))
                Text(BabyLog.describe(e, imperial) + if (e.note.isNotBlank() && e.kind != Kind.SOLIDS) " · ${e.note}" else "", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.weight(1f))
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(if (showAll) "Show last 24 hours" else "Show last 7 days", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { showAll = !showAll }.padding(4.dp))
    }
    Spacer(Modifier.height(12.dp))
    CarePill("Share the last 24 hours", Sky, Modifier.padding(horizontal = 20.dp).fillMaxWidth(), filled = true) {
        context.shareCareText(BabyLog.report(data.entries, baby, System.currentTimeMillis(), today, imperial), "${baby.name.ifBlank { "Baby" }}: last 24 hours")
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, textAlign = TextAlign.Center)
        Text(label, color = TextSecondary, fontSize = 11.sp)
    }
}

private fun ago(ms: Long): String = when {
    ms < 60_000 -> "just now"
    ms < 3_600_000 -> "${ms / 60_000} min ago"
    else -> "${ms / 3_600_000} h ${(ms % 3_600_000) / 60_000} min ago"
}

private fun dayLabel(ms: Long): String {
    val ymd = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(ms))
    val today = todayString()
    return when (daysBetween(ymd, today)) { 0 -> "TODAY"; 1 -> "YESTERDAY"; else -> SimpleDateFormat("EEE, MMM d", Locale.US).format(java.util.Date(ms)).uppercase() }
}

// ── Entry dialogs ──────────────────────────────────────────────────────────

/** Time picker row: today at a chosen time (yesterday if that time hasn't come yet). */
@Composable
private fun WhenRow(at: Long, onPick: (Long) -> Unit) {
    val context = LocalContext.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("When", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text("${dayLabel(at).lowercase().replaceFirstChar { it.uppercase() }}, ${BabyLog.timeOfDay(at)}", color = Sky, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                val c = java.util.Calendar.getInstance().apply { timeInMillis = at }
                android.app.TimePickerDialog(context, { _, h, m ->
                    val n = System.currentTimeMillis()
                    val pick = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, h); set(java.util.Calendar.MINUTE, m); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }
                    if (pick.timeInMillis > n) pick.add(java.util.Calendar.DAY_OF_YEAR, -1)
                    onPick(pick.timeInMillis)
                }, c.get(java.util.Calendar.HOUR_OF_DAY), c.get(java.util.Calendar.MINUTE), android.text.format.DateFormat.is24HourFormat(context)).show()
            }.padding(6.dp))
    }
}

/** A stepper for an amount or a number of minutes. */
@Composable
private fun Stepper(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
        CarePill("−", Sky, onClick = onMinus)
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.width(84.dp))
        CarePill("+", Sky, onClick = onPlus)
    }
}

@Composable
private fun EntryDialog(kind: Kind, baby: BabyLog.Baby, imperial: Boolean, onDismiss: () -> Unit, onSave: (BabyLog.Entry) -> Unit) {
    val start = remember { System.currentTimeMillis() }
    var at by remember { mutableLongStateOf(start) }
    // Volumes step by half an ounce or 10 ml; stored as ml.
    val step = if (imperial) BabyLog.ML_PER_OZ / 2 else 10.0
    var units by remember { mutableIntStateOf(if (imperial) 6 else 9) }          // 3 oz or 90 ml
    var units2 by remember { mutableIntStateOf(if (imperial) 6 else 9) }
    var milk by remember { mutableStateOf(BabyLog.Milk.BREAST_MILK) }
    var leftMin by remember { mutableIntStateOf(10) }
    var rightMin by remember { mutableIntStateOf(10) }
    var first by remember { mutableStateOf(Side.LEFT) }
    var sleepMin by remember { mutableIntStateOf(60) }
    var note by remember { mutableStateOf("") }
    fun vol(u: Int) = BabyLog.formatVolume((u * step).roundToInt(), imperial)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${kind.emoji} ${when (kind) { Kind.BREAST -> "Past breastfeed"; Kind.SLEEP -> "Past sleep"; else -> kind.label }}") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                WhenRow(at) { at = it }
                when (kind) {
                    Kind.BOTTLE -> {
                        Stepper("Amount", vol(units), { units = (units - 1).coerceAtLeast(1) }, { units = (units + 1).coerceAtMost(if (imperial) 24 else 36) })
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            BabyLog.Milk.values().forEach { m -> CarePill(m.label, Sky, Modifier.weight(1f), filled = milk == m) { milk = m } }
                        }
                    }
                    Kind.PUMP -> {
                        Stepper("Left", vol(units), { units = (units - 1).coerceAtLeast(0) }, { units = (units + 1).coerceAtMost(30) })
                        Stepper("Right", vol(units2), { units2 = (units2 - 1).coerceAtLeast(0) }, { units2 = (units2 + 1).coerceAtMost(30) })
                    }
                    Kind.BREAST -> {
                        Stepper("Left", "$leftMin min", { leftMin = (leftMin - 1).coerceAtLeast(0) }, { leftMin = (leftMin + 1).coerceAtMost(90) })
                        Stepper("Right", "$rightMin min", { rightMin = (rightMin - 1).coerceAtLeast(0) }, { rightMin = (rightMin + 1).coerceAtMost(90) })
                        Text("Started on", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Side.values().forEach { s -> CarePill(s.label, Rose, Modifier.weight(1f), filled = first == s) { first = s } }
                        }
                    }
                    Kind.SLEEP -> Stepper("How long", BabyLog.minutes(sleepMin * 60_000L), { sleepMin = (sleepMin - 10).coerceAtLeast(10) }, { sleepMin = (sleepMin + 10).coerceAtMost(14 * 60) })
                    else -> {}
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(note, { note = it.take(BabyLog.MAX_NOTE) },
                    label = { Text(if (kind == Kind.SOLIDS) "What did they eat?" else "Note (optional)") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                if (kind == Kind.SOLIDS) Text("New foods one at a time, a few days apart, makes it easier to spot a reaction.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val id = BabyLog.newId(System.currentTimeMillis())
                val e = when (kind) {
                    Kind.BOTTLE -> BabyLog.Entry(id, baby.id, kind, at, ml = (units * step).roundToInt(), milk = milk, note = note)
                    Kind.PUMP -> BabyLog.Entry(id, "", kind, at, ml = (units * step).roundToInt(), ml2 = (units2 * step).roundToInt(), note = note)
                    Kind.BREAST -> BabyLog.Entry(id, baby.id, kind, at, at + (leftMin + rightMin) * 60_000L, leftSec = leftMin * 60, rightSec = rightMin * 60,
                        firstSide = if (leftMin == 0) Side.RIGHT else if (rightMin == 0) Side.LEFT else first, note = note)
                    Kind.SLEEP -> BabyLog.Entry(id, baby.id, kind, at - sleepMin * 60_000L, at, note = note)
                    else -> BabyLog.Entry(id, baby.id, kind, at, note = note)
                }
                if (kind == Kind.BREAST && leftMin + rightMin == 0) return@TextButton
                if (kind == Kind.PUMP && units + units2 == 0) return@TextButton
                onSave(e)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun BabyDialog(existing: BabyLog.Baby?, onDismiss: () -> Unit, onSave: (BabyLog.Baby) -> Unit, onDelete: (() -> Unit)?) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var birth by remember { mutableStateOf(existing?.birth ?: todayString()) }
    var sex by remember { mutableStateOf(existing?.sex ?: BabyLog.Sex.UNSET) }
    var picking by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val utc = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }
    if (picking) {
        val ps = rememberDatePickerState(initialSelectedDateMillis = runCatching { utc.parse(birth)?.time }.getOrNull())
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = {
                ps.selectedDateMillis?.let { val d = utc.format(java.util.Date(it)); if (d <= todayString()) birth = d }
                picking = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) { DatePicker(state = ps) }
    }
    if (confirmDelete && onDelete != null) {
        AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Remove ${existing?.name?.ifBlank { "this baby" } ?: "this baby"}?") },
            text = { Text("This deletes everything logged for them on this phone. It can't be undone.") },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Remove", color = Alert) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add your baby" else "Edit") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name or nickname") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Born", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(com.holysteps.app.data.prettyYmd(birth), color = Sky, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { picking = true }.padding(6.dp))
                }
                Spacer(Modifier.height(10.dp))
                Text("For the growth charts (WHO has separate charts for boys and girls)", color = TextSecondary, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BabyLog.Sex.values().forEach { s -> CarePill(s.label, Sky, Modifier.weight(1f), filled = sex == s) { sex = s } }
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(14.dp))
                    Text("Remove this baby", color = Alert, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { confirmDelete = true }.padding(6.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(BabyLog.Baby(existing?.id ?: "", name.trim(), birth, sex)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ── Growth ─────────────────────────────────────────────────────────────────

@Composable
private fun GrowthTab(context: Context, data: BabyData, baby: BabyLog.Baby, imperial: Boolean) {
    val scope = rememberCoroutineScope()
    var adding by remember { mutableStateOf(false) }
    var measure by rememberSaveable { mutableStateOf(BabyLog.Measure.WEIGHT) }
    val today = todayString()
    val age = BabyLog.ageDays(baby.birth, today)
    val growth = remember(data.entries, baby.id) { data.entries.filter { it.babyId == baby.id && it.kind == Kind.GROWTH }.sortedBy { it.start } }
    fun ageAt(e: BabyLog.Entry) = BabyLog.ageDays(baby.birth, SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(e.start)))

    if (adding) GrowthDialog(imperial, onDismiss = { adding = false }) { w, l, h, at ->
        val id = BabyLog.newId(System.currentTimeMillis())
        scope.launch { BabyStore.add(context, BabyLog.Entry(id, baby.id, Kind.GROWTH, at, weightG = w, lengthMm = l, headMm = h)) }
        adding = false
    }

    if (baby.sex == BabyLog.Sex.UNSET) {
        CareCard(tint = GoldPrimary) { Text("Set boy or girl (Edit, at the top) to see percentiles: the WHO charts are different for each.", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp) }
        Spacer(Modifier.height(12.dp))
    } else if (age > 730) {
        CareCard(tint = GoldPrimary) { Text("The WHO charts here cover birth to 2 years. After that, your doctor uses the CDC charts.", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp) }
        Spacer(Modifier.height(12.dp))
    }

    val latest = growth.lastOrNull()
    CareCard {
        CareTitle("Latest")
        Spacer(Modifier.height(6.dp))
        if (latest == null) Text("No measurements yet. Add the ones from your baby's checkups, or from home.", color = TextSecondary, fontSize = 13.sp)
        else {
            Text(dayLabel(latest.start).lowercase().replaceFirstChar { it.uppercase() }, color = TextMuted, fontSize = 11.sp)
            BabyLog.growthLines(latest, baby, ageAt(latest), imperial).forEach { Text(it, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp) }
            listOfNotNull(
                latest.weightG.takeIf { it > 0 }?.let { BabyLog.percentile(BabyLog.Measure.WEIGHT, baby.sex, ageAt(latest), it / 1000.0) },
                latest.lengthMm.takeIf { it > 0 }?.let { BabyLog.percentile(BabyLog.Measure.LENGTH, baby.sex, ageAt(latest), it / 10.0) },
                latest.headMm.takeIf { it > 0 }?.let { BabyLog.percentile(BabyLog.Measure.HEAD, baby.sex, ageAt(latest), it / 10.0) },
            ).mapNotNull { BabyLog.growthNote(it) }.distinct().forEach { Text(it, color = GoldText, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp)) }
        }
        Spacer(Modifier.height(10.dp))
        CarePill("Add a measurement", Sky, Modifier.fillMaxWidth(), filled = true) { adding = true }
    }
    Spacer(Modifier.height(12.dp))

    if (baby.sex != BabyLog.Sex.UNSET) {
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BabyLog.Measure.values().forEach { m -> CarePill(m.label, Sky, Modifier.weight(1f), filled = measure == m) { measure = m } }
        }
        Spacer(Modifier.height(8.dp))
        val points = growth.mapNotNull { e ->
            val v = when (measure) { BabyLog.Measure.WEIGHT -> e.weightG / 1000.0; BabyLog.Measure.LENGTH -> e.lengthMm / 10.0; BabyLog.Measure.HEAD -> e.headMm / 10.0 }
            if (v > 0) ageAt(e) to v else null
        }
        CareCard {
            GrowthChart(measure, baby.sex, points, maxOf(age, points.maxOfOrNull { it.first } ?: 0))
            Text("Lines: 3rd, 15th, 50th, 85th and 97th percentiles (WHO). Dots: your baby.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        Spacer(Modifier.height(12.dp))
    }

    if (growth.isNotEmpty()) {
        SectionHeader("History")
        var confirm by remember { mutableStateOf<BabyLog.Entry?>(null) }
        confirm?.let { e ->
            AlertDialog(onDismissRequest = { confirm = null }, title = { Text("Delete this measurement?") }, text = { Text(BabyLog.describe(e, imperial)) },
                confirmButton = { TextButton(onClick = { scope.launch { BabyStore.delete(context, e.id) }; confirm = null }) { Text("Delete", color = Alert) } },
                dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } })
        }
        CareCard {
            growth.asReversed().forEach { e ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClickLabel = "Delete") { confirm = e }.padding(vertical = 6.dp)) {
                    Text("${SimpleDateFormat("MMM d, yyyy", Locale.US).format(java.util.Date(e.start))} · ${BabyLog.ageLabel(baby.birth, SimpleDateFormat("yyyy-MM-dd", Locale.US).format(java.util.Date(e.start)))}",
                        color = TextMuted, fontSize = 11.sp)
                    BabyLog.growthLines(e, baby, ageAt(e), imperial).forEach { Text(it, color = TextPrimary, fontSize = 13.sp) }
                }
            }
        }
    }
}

@Composable
private fun GrowthChart(m: BabyLog.Measure, sex: BabyLog.Sex, points: List<Pair<Int, Double>>, lastAge: Int) {
    val maxDays = (((lastAge / 30.4375).toInt() + 3).coerceIn(6, 24) * 30.4375).toInt()
    val pcts = listOf(3.0, 15.0, 50.0, 85.0, 97.0)
    val curves = remember(m, sex, maxDays) {
        pcts.map { p -> (0..maxDays step 7).mapNotNull { d -> BabyLog.valueAt(m, sex, d, p)?.let { d to it } } }
    }
    val all = curves.flatten().map { it.second } + points.map { it.second }
    if (all.isEmpty()) return
    val lo = all.min() * 0.95; val hi = all.max() * 1.03
    val line = TextMuted
    val median = Sky
    Canvas(Modifier.fillMaxWidth().height(200.dp).semantics { contentDescription = com.holysteps.app.i18n.tr("${m.label} growth chart") }) {
        fun x(d: Int) = d / maxDays.toFloat() * size.width
        fun y(v: Double) = (size.height - ((v - lo) / (hi - lo) * size.height)).toFloat()
        curves.forEachIndexed { i, c ->
            if (c.size < 2) return@forEachIndexed
            val path = Path().apply { moveTo(x(c[0].first), y(c[0].second)); c.drop(1).forEach { lineTo(x(it.first), y(it.second)) } }
            drawPath(path, if (i == 2) median.copy(alpha = 0.8f) else line.copy(alpha = 0.45f), style = Stroke(width = if (i == 2) 3f else 2f))
        }
        if (points.size > 1) {
            val path = Path().apply { moveTo(x(points[0].first), y(points[0].second)); points.drop(1).forEach { lineTo(x(it.first), y(it.second)) } }
            drawPath(path, Rose, style = Stroke(width = 3f))
        }
        points.forEach { drawCircle(Rose, radius = 6f, center = Offset(x(it.first), y(it.second))) }
    }
}

@Composable
private fun GrowthDialog(imperial: Boolean, onDismiss: () -> Unit, onSave: (weightG: Int, lengthMm: Int, headMm: Int, at: Long) -> Unit) {
    var at by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var lb by remember { mutableStateOf("") }
    var oz by remember { mutableStateOf("") }
    var kg by remember { mutableStateOf("") }
    var len by remember { mutableStateOf("") }
    var head by remember { mutableStateOf("") }
    fun num(s: String) = s.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0 }
    val weightG = if (imperial) ((num(lb) ?: 0.0) * BabyLog.G_PER_LB + (num(oz) ?: 0.0) * BabyLog.G_PER_LB / 16).roundToInt() else ((num(kg) ?: 0.0) * 1000).roundToInt()
    val lengthMm = ((num(len) ?: 0.0) * if (imperial) BabyLog.MM_PER_IN else 10.0).roundToInt()
    val headMm = ((num(head) ?: 0.0) * if (imperial) BabyLog.MM_PER_IN else 10.0).roundToInt()
    // Plausible ranges for birth to 2 years (anything else is almost certainly a typo).
    val ok = (weightG == 0 || weightG in 400..25_000) && (lengthMm == 0 || lengthMm in 250..1_200) && (headMm == 0 || headMm in 200..600) && (weightG + lengthMm + headMm > 0)
    val kb = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("📏 Add a measurement") },
        text = {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Date", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    DateChip(at) { at = it }
                }
                if (imperial) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(lb, { lb = it.take(5) }, label = { Text("Weight lb") }, singleLine = true, keyboardOptions = kb, modifier = Modifier.weight(1f))
                    OutlinedTextField(oz, { oz = it.take(5) }, label = { Text("oz") }, singleLine = true, keyboardOptions = kb, modifier = Modifier.weight(1f))
                } else OutlinedTextField(kg, { kg = it.take(6) }, label = { Text("Weight kg") }, singleLine = true, keyboardOptions = kb, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(len, { len = it.take(6) }, label = { Text("Length ${if (imperial) "in" else "cm"}") }, singleLine = true, keyboardOptions = kb, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(head, { head = it.take(6) }, label = { Text("Head ${if (imperial) "in" else "cm"}") }, singleLine = true, keyboardOptions = kb, modifier = Modifier.fillMaxWidth())
                if (!ok && weightG + lengthMm + headMm > 0) Text("That doesn't look right for a baby under 2. Check the numbers and units.", color = Alert, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton(onClick = { if (ok) onSave(weightG, lengthMm, headMm, at) }, enabled = ok) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun DateChip(at: Long, onPick: (Long) -> Unit) {
    var picking by remember { mutableStateOf(false) }
    Text(SimpleDateFormat("MMM d, yyyy", Locale.US).format(java.util.Date(at)), color = Sky, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { picking = true }.padding(6.dp))
    if (picking) {
        val utc = TimeZone.getTimeZone("UTC")
        val local = java.util.Calendar.getInstance().apply { timeInMillis = at }
        val initial = java.util.Calendar.getInstance(utc).apply { clear(); set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH), local.get(java.util.Calendar.DAY_OF_MONTH)) }.timeInMillis
        val ps = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = {
                ps.selectedDateMillis?.let {
                    val u = java.util.Calendar.getInstance(utc).apply { timeInMillis = it }
                    val c = java.util.Calendar.getInstance().apply { clear(); set(u.get(java.util.Calendar.YEAR), u.get(java.util.Calendar.MONTH), u.get(java.util.Calendar.DAY_OF_MONTH), 12, 0) }
                    if (c.timeInMillis <= System.currentTimeMillis() + 86_400_000L) onPick(minOf(c.timeInMillis, System.currentTimeMillis()))
                }
                picking = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) { DatePicker(state = ps) }
    }
}

// ── Milestones ─────────────────────────────────────────────────────────────

@Composable
private fun MilestonesTab(context: Context, data: BabyData, baby: BabyLog.Baby) {
    val scope = rememberCoroutineScope()
    val age = BabyLog.ageDays(baby.birth, todayString())
    var months by rememberSaveable(baby.id) { mutableIntStateOf(BabyLog.milestoneAge(age).months) }
    val sel = CdcMilestones.AGES.first { it.months == months }
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        CdcMilestones.AGES.forEach { a ->
            val on = a.months == months
            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) Sky.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                .selectable(on, role = Role.Tab) { months = a.months }.padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text(if (a.months < 24) "${a.months}m" else "2y", color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    CareCard(tint = Sky) {
        CareTitle("What most babies do by ${sel.label}")
        Text("Most babies (3 in 4) do these by this age. Tick what you've seen.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 2.dp))
    }
    Spacer(Modifier.height(8.dp))
    sel.groups.forEachIndexed { gi, g ->
        CareCard {
            Text(g.area, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(4.dp))
            g.items.forEachIndexed { ii, item ->
                val key = BabyLog.milestoneKey(baby.id, sel.months, gi, ii)
                val on = key in data.milestones
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).toggleable(on, role = Role.Checkbox) { scope.launch { BabyStore.toggleMilestone(context, key) } }
                    .padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = on, onCheckedChange = null)
                    Spacer(Modifier.width(6.dp))
                    Text(item, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
    val total = sel.groups.sumOf { it.items.size }
    val done = sel.groups.withIndex().sumOf { (gi, g) -> g.items.indices.count { BabyLog.milestoneKey(baby.id, sel.months, gi, it) in data.milestones } }
    CareCard(tint = GoldPrimary) {
        Text("$done of $total ticked", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text("Every child grows at their own pace. If your baby isn't doing some of these by this age, has lost skills they had, or you're worried, don't wait: talk with your baby's doctor. Acting early helps most.",
            color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
        if (sel.screening) Text("Doctors also do a developmental screening at this age. Ask about it at the checkup.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
        Text("Milestones: CDC's Learn the Signs. Act Early.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

// ── Sleep and safety ───────────────────────────────────────────────────────

@Composable
private fun SleepTab(context: Context, data: BabyData, baby: BabyLog.Baby, now: Long, faith: Boolean, imperial: Boolean, onNavigate: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    val age = BabyLog.ageDays(baby.birth, todayString())
    val g = BabyLog.sleepGuide(age)
    val lastWake = data.entries.filter { it.babyId == baby.id && it.kind == Kind.SLEEP && it.end > 0 }.maxOfOrNull { it.end }
    CareCard(tint = PurplePrimary) {
        CareTitle("😴 Sleep at ${BabyLog.ageLabel(baby.birth, todayString()).removeSuffix(" old")}")
        Spacer(Modifier.height(4.dp))
        CareBullets(listOf(
            "Awake time between sleeps: about ${wake(g.minWake)} to ${wake(g.maxWake)}",
            "Total sleep in 24 hours: about ${g.minSleepH} to ${g.maxSleepH} hours",
            "Naps: ${g.naps.replaceFirstChar { it.lowercase() }}",
        ), "•", PurplePrimary)
        if (data.timer(Kind.SLEEP) == null) BabyLog.nextSleepWindow(age, lastWake)?.let { (a, b) ->
            if (b > now) Text("Next sleep likely to go well around ${BabyLog.timeOfDay(a)}–${BabyLog.timeOfDay(b)}.", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        }
        Text("A guide, not a rule. Watch for sleepy cues: yawning, rubbing eyes, looking away, fussing.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
    }
    Spacer(Modifier.height(12.dp))
    WhiteNoiseCard(context)
    Spacer(Modifier.height(16.dp))

    BabySafetyGuide(onLogTemp = { onNavigate("temperature") })
    val day = Math.floorMod(todayString().hashCode(), 1000)
    val v = BabyLog.VERSES[day % BabyLog.VERSES.size]
    CareWordCard(faith, v.ref, v.text, BabyLog.PRAYERS[day % BabyLog.PRAYERS.size], BabyLog.REFLECTIONS[day % BabyLog.REFLECTIONS.size])
    Spacer(Modifier.height(12.dp))
    CareCard(tint = Rose) {
        CareTitle("💛 How are you doing?")
        Text("Caring for a baby is hard. A two-minute check on your own mood, for mothers, fathers and partners.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(8.dp))
        CarePill("New parents check-in", Rose) { onNavigate("new_parents") }
    }
    Spacer(Modifier.height(16.dp))

    SectionHeader("Settings")
    var confirmAll by remember { mutableStateOf(false) }
    if (confirmAll) AlertDialog(onDismissRequest = { confirmAll = false }, title = { Text("Delete the whole baby tracker?") },
        text = { Text("This removes every baby and everything logged on this phone. It can't be undone.") },
        confirmButton = { TextButton(onClick = { scope.launch { BabyStore.deleteAll(context) }; confirmAll = false }) { Text("Delete all", color = Alert) } },
        dismissButton = { TextButton(onClick = { confirmAll = false }) { Text("Cancel") } })
    CareCard {
        Text("Units", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            CarePill("oz · lb · in", Sky, Modifier.weight(1f), filled = imperial) { scope.launch { BabyStore.setImperial(context, true) } }
            CarePill("ml · kg · cm", Sky, Modifier.weight(1f), filled = !imperial) { scope.launch { BabyStore.setImperial(context, false) } }
        }
        Spacer(Modifier.height(12.dp))
        Text("Delete the whole baby tracker", color = Alert, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { confirmAll = true }.padding(6.dp))
        Text("Everything here stays on this phone, and in your encrypted backup if you turn that on. A guide for parents, not medical advice.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

private fun wake(min: Int): String = if (min < 60) "$min minutes" else if (min % 60 == 0) "${min / 60} hour${if (min == 60) "" else "s"}" else "%.1f hours".format(Locale.US, min / 60.0)

@Composable
private fun WhiteNoiseCard(context: Context) {
    val noise by BabyNoise.state.collectAsState()
    var minutes by rememberSaveable { mutableIntStateOf(60) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(noise.playing) { while (noise.playing) { now = System.currentTimeMillis(); delay(15_000) } }
    CareCard {
        CareTitle("🔊 White noise")
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Soundscape.baby.forEach { s ->
                CarePill("${s.emoji} ${s.label}", Sky, filled = noise.sound == s) { BabyNoise.setSound(s) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Play for", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BabyNoise.TIMERS.forEach { m ->
                CarePill(if (m == BabyNoise.ALL_NIGHT_MINUTES) "All night" else if (m < 60) "$m min" else "${m / 60} h", Sky, Modifier.weight(1f), filled = minutes == m) { minutes = m }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text("Volume", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Slider(value = noise.volume, onValueChange = { BabyNoise.setVolume(it) }, valueRange = 0.05f..BabyNoise.MAX_VOLUME)
        if (noise.playing && noise.forBaby) {
            val left = noise.endsAtMs - now
            Text(if (left > 0) "Playing · stops ${if (minutes == BabyNoise.ALL_NIGHT_MINUTES) "by morning" else "in ${BabyLog.minutes(left)}"}, fading out gently" else "Fading out…",
                color = TextSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            CarePill("Stop", Sky, Modifier.fillMaxWidth()) { BabyNoise.stop(context) }
        } else CarePill("Play", Sky, Modifier.fillMaxWidth(), filled = true) { BabyNoise.start(context, noise.sound, noise.volume, minutes) }
        Text("Keep it quiet (about the level of a shower) and the phone at least 2 metres (7 feet) from the crib.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** Entry card for the New parents screen. */
@Composable
fun BabyEntryCard(onOpen: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Sky.copy(alpha = 0.10f)).border(1.dp, Sky.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🍼", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("Baby tracker", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Feeds, sleep, diapers, growth charts, milestones and white noise.", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

// ── Sharing with a partner or caregiver ────────────────────────────────────

@Composable
private fun ShareDialog(data: BabyData, baby: BabyLog.Baby?, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val share = baby?.let { data.shareOf(it.id) }
    val syncing by BabyShare.syncing.collectAsState()
    val problem by BabyShare.message.collectAsState()
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var code by remember { mutableStateOf(com.holysteps.app.data.InvitePrefill.take("baby") ?: "") }
    var scanning by remember { mutableStateOf(false) }
    var confirmEnd by remember { mutableStateOf(false) }
    val invite = remember(share) { share?.let { BabyShare.invite(data, it.babyId) } }

    if (scanning) com.holysteps.app.ui.components.QrScannerDialog(onResult = { code = it; scanning = false }, onDismiss = { scanning = false }, hint = "Point your camera at the baby invite QR code")
    if (confirmEnd && baby != null) AlertDialog(onDismissRequest = { confirmEnd = false },
        title = { Text("Stop sharing for everyone?") },
        text = { Text("The shared log is deleted from our server and the other phones stop getting updates. Everything already logged stays on each phone.") },
        confirmButton = { TextButton(onClick = { confirmEnd = false; busy = true; scope.launch { BabyShare.leave(context, baby.id, true).onFailure { error = it.message ?: "" }; busy = false; onDismiss() } }) { Text("Stop for everyone", color = Alert) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Cancel") } })

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (share != null) "Shared ${baby?.name?.ifBlank { "baby" } ?: "baby"}" else "Share with your partner or sitter") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (share != null && invite != null) {
                    Text("Everyone with this code logs into the same baby. It's end-to-end encrypted: only phones with the code can read it.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { com.holysteps.app.ui.components.QrCodeImage(com.holysteps.app.data.InviteLinks.url(invite, "baby"), 170.dp) }
                    Spacer(Modifier.height(8.dp))
                    Text(com.holysteps.app.data.Vault.grouped(invite), color = TextPrimary, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace, fontSize = 13.sp,
                        textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    CarePill("Send the invite", Sky, Modifier.fillMaxWidth(), filled = true) {
                        context.shareCareText("Join ${baby?.name?.ifBlank { "our baby" } ?: "our baby"} in HolySteps: open the baby tracker, tap Share, then Join, and enter this code:\n\n${com.holysteps.app.data.Vault.grouped(invite)}\n\nKeep it private: anyone with it can see and add to the baby's log.", "Baby invite")
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(when { syncing -> "Syncing…"; problem.isNotBlank() -> problem; data.outbox.any { it.fid == share.fid } -> "Some changes are waiting to be sent."; else -> "Up to date." },
                        color = if (problem.isNotBlank()) Alert else TextSecondary, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Sync now", Sky, Modifier.weight(1f)) { scope.launch { BabyShare.sync(context) } }
                        CarePill("Leave", Sky, Modifier.weight(1f)) { if (baby != null) { busy = true; scope.launch { BabyShare.leave(context, baby.id, false); busy = false; onDismiss() } } }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Stop sharing for everyone", color = Alert, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { confirmEnd = true }.padding(4.dp))
                } else {
                    if (baby != null) {
                        Text("Both parents (and a sitter or grandparent) log into the same baby, from their own phones. End-to-end encrypted: only phones with the invite code can read it, not even us.",
                            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(10.dp))
                        CarePill(if (busy) "Sharing…" else "Share ${baby.name.ifBlank { "this baby" }}", Sky, Modifier.fillMaxWidth(), filled = true) {
                            if (busy) return@CarePill
                            busy = true; error = ""
                            scope.launch { BabyShare.start(context, baby.id).onFailure { error = (it.message ?: "Couldn't share.") + " It will finish when you're back online." }; busy = false }
                        }
                        Spacer(Modifier.height(16.dp))
                    }
                    Text("Joining someone else's baby?", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(code, { code = it.take(80) }, label = { Text("Invite code") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CarePill("Scan QR", Sky, Modifier.weight(1f)) { scanning = true }
                        CarePill(if (busy) "Joining…" else "Join", Sky, Modifier.weight(1f), filled = true) {
                            if (busy || code.isBlank()) return@CarePill
                            busy = true; error = ""
                            scope.launch {
                                BabyShare.join(context, code).fold({ busy = false; onDismiss() }, { error = it.message ?: "Couldn't join."; busy = false })
                            }
                        }
                    }
                }
                if (error.isNotBlank()) Text(error, color = Alert, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = { TextButton(onClick = { if (!busy) onDismiss() }) { Text("Done") } },
    )
}

// ── First moments ──────────────────────────────────────────────────────────

@Composable
private fun MomentsTab(context: Context, data: BabyData, baby: BabyLog.Baby) {
    val scope = rememberCoroutineScope()
    var editing by remember { mutableStateOf<BabyLog.Moment?>(null) }
    val moments = data.moments.filter { it.babyId == baby.id }
    editing?.let { m -> MomentDialog(m, onDismiss = { editing = null }, onSave = { saved -> scope.launch { BabyStore.saveMoment(context, saved) }; editing = null },
        onDelete = if (data.moments.any { it.id == m.id }) ({ scope.launch { BabyStore.deleteMoment(context, m.id) }; editing = null }) else null) }
    CareCard(tint = Rose) {
        CareTitle("First moments")
        Text("A first smile, a first tooth, first steps. Add a photo if you like: photos stay on this phone.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        CarePill("Add a moment", Rose, Modifier.fillMaxWidth(), filled = true) { editing = BabyLog.Moment(BabyLog.newId(System.currentTimeMillis()), baby.id, todayString(), "") }
    }
    Spacer(Modifier.height(12.dp))
    if (moments.isEmpty()) Text("Nothing here yet.", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp))
    moments.forEach { m ->
        val photo = remember(m.id, m.photo) { if (m.photo) BabyLog.momentPhoto(context, m.id).takeIf { it.exists() }?.let { f -> runCatching { com.holysteps.app.data.SealedFiles.read(f).let { b -> BitmapFactory.decodeByteArray(b, 0, b.size) }?.asImageBitmap() }.getOrNull() } else null }
        CareCard(Modifier.clickable { editing = m }) {
            if (photo != null) {
                androidx.compose.foundation.Image(photo, contentDescription = m.title, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(12.dp)))
                Spacer(Modifier.height(8.dp))
            }
            Text(m.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("${runCatching { SimpleDateFormat("MMM d, yyyy", Locale.US).format(SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(m.date)!!) }.getOrDefault(m.date)} · ${BabyLog.ageLabel(baby.birth, m.date).removeSuffix(" old")}",
                color = TextMuted, fontSize = 12.sp)
            if (m.note.isNotBlank()) Text(m.note, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MomentDialog(start: BabyLog.Moment, onDismiss: () -> Unit, onSave: (BabyLog.Moment) -> Unit, onDelete: (() -> Unit)?) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(start.title) }
    var note by remember { mutableStateOf(start.note) }
    var date by remember { mutableStateOf(start.date) }
    var hasPhoto by remember { mutableStateOf(start.photo) }
    var picking by remember { mutableStateOf(false) }
    var photoBusy by remember { mutableStateOf(false) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { photoBusy = true; scope.launch { hasPhoto = saveMomentPhoto(context, uri, start.id) || hasPhoto; photoBusy = false } }
    }
    val utc = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }
    if (picking) {
        val ps = rememberDatePickerState(initialSelectedDateMillis = runCatching { utc.parse(date)?.time }.getOrNull())
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = { ps.selectedDateMillis?.let { val d = utc.format(java.util.Date(it)); if (d <= todayString()) date = d }; picking = false }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) { DatePicker(state = ps) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (onDelete == null) "Add a moment" else "Moment") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BabyLog.MOMENT_IDEAS.take(9).forEach { idea -> CarePill(idea, Rose, filled = title == idea) { title = idea } }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(title, { title = it.take(60) }, label = { Text("What happened") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text("Date", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text(com.holysteps.app.data.prettyYmd(date), color = Sky, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { picking = true }.padding(6.dp))
                }
                OutlinedTextField(note, { note = it.take(BabyLog.MAX_NOTE) }, label = { Text("A few words (optional)") }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                Spacer(Modifier.height(8.dp))
                CarePill(when { photoBusy -> "Adding photo…"; hasPhoto -> "📷 Change photo"; else -> "📷 Add a photo" }, Rose, Modifier.fillMaxWidth()) {
                    pick.launch(androidx.activity.result.PickVisualMediaRequest(androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                if (onDelete != null) {
                    Spacer(Modifier.height(10.dp))
                    Text("Delete this moment", color = Alert, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { onDelete() }.padding(6.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank()) onSave(start.copy(title = title.trim(), note = note, date = date, photo = hasPhoto)) }, enabled = title.isNotBlank() && !photoBusy) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Copies a picked photo into the app's own files, at most 1600 pixels on its long side. */
private suspend fun saveMomentPhoto(context: Context, uri: android.net.Uri, id: String): Boolean = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1600) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample }) } ?: return@runCatching false
        val scale = 1600f / maxOf(bmp.width, bmp.height)
        val out = if (scale < 1f) android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
        val jpeg = java.io.ByteArrayOutputStream().also { out.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, it) }.toByteArray()
        com.holysteps.app.data.SealedFiles.write(BabyLog.momentPhoto(context, id), jpeg)   // encrypted on the phone
        true
    }.getOrDefault(false)
}

/**
 * Safe sleep, when to call the doctor, and feeding basics (AAP and CDC). Free for everyone: it is shown on the baby
 * tracker and also under the plan offer for people without a plan, since none of it should ever be behind a paywall.
 */
@Composable
fun BabySafetyGuide(side: androidx.compose.ui.unit.Dp = 20.dp, onLogTemp: (() -> Unit)? = null) {
    if (side == 0.dp) Text("Free for every parent", color = Sky, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    Text("Safe sleep", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = side, top = 4.dp, bottom = 8.dp))
    CareCard(side = side) { CareBullets(BabyLog.SAFE_SLEEP, "✓", Sky) }
    Spacer(Modifier.height(12.dp))
    CareCard(tint = Alert, side = side) {
        CareTitle("🚨 Call the doctor")
        Spacer(Modifier.height(4.dp))
        CareBullets(BabyLog.CALL_DOCTOR, "!", Alert)
        if (onLogTemp != null) Text("🌡️ Log a temperature and see what it means ›", color = Alert, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(8.dp)).clickable(onClick = onLogTemp).padding(vertical = 4.dp))
    }
    Spacer(Modifier.height(12.dp))
    Text("Feeding", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = side, top = 4.dp, bottom = 8.dp))
    CareCard(side = side) { CareBullets(BabyLog.FEEDING_GUIDE, "•", Sky) }
    Spacer(Modifier.height(12.dp))
}
