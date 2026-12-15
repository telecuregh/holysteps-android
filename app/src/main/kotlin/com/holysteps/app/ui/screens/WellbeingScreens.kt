package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import kotlin.math.roundToInt
import com.holysteps.app.ui.art.SceneArt
import com.holysteps.app.ui.art.ScenePeople
import com.holysteps.app.ui.art.figureStyleFor
import com.holysteps.app.ui.theme.*
import kotlin.math.abs

private fun hex(c: String) = Color(android.graphics.Color.parseColor(c))
private val WellMetric.color: Color get() = hex(colorHex)

private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
internal fun shortDate(ymd: String): String = try {
    val p = ymd.split("-"); "${MONTHS[p[1].toInt() - 1]} ${p[2].toInt()}"
} catch (_: Exception) { ymd }

private fun fmt1(d: Double) = String.format(java.util.Locale.US, "%.1f", d)

/** Wellbeing color scale: low = violet, middle = amber, high = green. */
internal fun wellbeingColor(v: Float): Color {
    val t = ((v - 1f) / 4f).coerceIn(0f, 1f)
    val low = Color(0xFF7C3AED); val mid = Color(0xFFF59E0B); val high = Color(0xFF10B981)
    fun mix(a: Color, b: Color, f: Float) = Color(a.red + (b.red - a.red) * f, a.green + (b.green - a.green) * f, a.blue + (b.blue - a.blue) * f, 1f)
    return if (t < 0.5f) mix(low, mid, t * 2f) else mix(mid, high, (t - 0.5f) * 2f)
}

/** Back button for illustrated heroes: a soft dark disc keeps it visible over bright skies. */
@Composable
fun HeroBackButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.padding(top = 36.dp, start = 8.dp)) {
        Box(Modifier.size(36.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, com.holysteps.app.i18n.tr("Back"), tint = Color.White)
        }
    }
}

/** Bottom-weighted dark gradient so white titles stay readable over any scene. */
@Composable
fun BoxScope.SceneScrim(strength: Float = 0.55f) {
    Box(
        Modifier.matchParentSize().background(
            Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = strength))
        )
    )
}

private fun DailyCheckIn.wellbeing(): Double = (mood + energy + clarity + peace) / 4.0

// ═══════════════════════════════════════════════════════════════════════════════
// Daily check-in sheet
// ═══════════════════════════════════════════════════════════════════════════════

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyCheckInSheet(
    viewModel: AppViewModel,
    state: AppState,
    onDismiss: () -> Unit,
    onOpenTrends: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    LaunchedEffect(Unit) { viewModel.clearCheckInInsight() }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SolidSurface) {
        CheckInForm(
            state = state,
            onSave = { c ->
                viewModel.saveDailyCheckIn(
                    mood = c.mood, energy = c.energy, clarity = c.clarity, peace = c.peace,
                    sleep = c.sleep, symptoms = c.symptoms, gratitude = c.gratitude
                )
            },
            onDismiss = onDismiss,
            onOpenTrends = onOpenTrends,
            extra = { HeadacheCheckInRow(viewModel, state, inset = false) }
        )
    }
}

/** The check-in form itself (also used standalone for previews and tests). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CheckInForm(
    state: AppState,
    onSave: (DailyCheckIn) -> Unit,
    onDismiss: () -> Unit,
    onOpenTrends: () -> Unit,
    startSaved: Boolean = false,
    /** Shown just above "One thing I'm grateful for" (the headache line on the daily check-in). */
    extra: @Composable () -> Unit = {}
) {
    val existing = state.todayCheckIn
    // Most days feel a lot like yesterday: start from yesterday's answers so a check-in is often one tap (Save).
    val yesterday = remember(state.checkIns) {
        if (existing != null) null
        else state.checkIns.lastOrNull { it.date == java.time.LocalDate.now().minusDays(1).toString() }
    }
    val values = remember {
        mutableStateMapOf<WellMetric, Int>().apply {
            existing?.let { c -> WellMetric.values().forEach { put(it, c.valueOf(it)) } }
            yesterday?.let { c -> WellMetric.values().forEach { put(it, c.valueOf(it)) } }
            // Already picked an energy on Wellness → Today: start from it. That scale is Low, OK, Good, Peak, On Fire;
            // this one is Drained, Low, Okay, Good, Peak, so it moves up one step.
            if (existing == null && state.checkInDoneToday && state.checkInEnergyToday in 1..5)
                put(WellMetric.ENERGY, (state.checkInEnergyToday + 1).coerceAtMost(5))
        }
    }
    // Last night from a ring or watch fills this in when the person hasn't said themselves (they can still change it).
    val watchSleep = state.wearForInsights()?.sleep?.minutes
    // No ring or watch: the phone's own estimate of last night (from when it lay still and dark) fills it in instead.
    val phoneNights by PhoneSleep.nights.collectAsState()
    val phoneSleep = if (watchSleep == null) PhoneSleepLogic.lastNight(phoneNights, System.currentTimeMillis())?.minutes else null
    var sleep by remember { mutableStateOf(existing?.sleep ?: state.sleepQualityToday.ifBlank { DayPlan.sleepQualityFrom(watchSleep ?: phoneSleep) ?: "" }) }
    var symptoms by remember { mutableStateOf(existing?.symptoms ?: state.symptomsToday) }
    var gratitude by remember { mutableStateOf(existing?.gratitude ?: "") }
    var showSymptoms by remember { mutableStateOf(symptoms.isNotEmpty()) }
    var saved by remember { mutableStateOf(startSaved) }

    run {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)
        ) {
            if (saved) {
                Spacer(Modifier.height(8.dp))
                Text("✓ Checked in", color = GreenText, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(cardBrush(Brush.linearGradient(listOf(Color(0xFF2D1B69), Color(0xFF1E3A5F)))))
                        .padding(16.dp)
                ) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                    Text(
                        state.lastCheckInInsight.ifBlank { "Saving…" },
                        color = Color.White, fontSize = 15.sp, lineHeight = 22.sp
                    )
                }}
                Spacer(Modifier.height(10.dp))
                Text("Today's coach plan has been tuned to how you feel.", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) {
                        Text("Done", color = TextPrimary)
                    }
                    Button(
                        onClick = onOpenTrends, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                    ) { Text("See my trends", fontWeight = FontWeight.Bold, color = PremiumText) }
                }
                return@Column
            }

            Text("How are you today?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 22.sp)
            Text("10 seconds · it tunes today's plan and builds your trends", color = TextMuted, fontSize = 13.sp)
            if (yesterday != null) Text("Filled in from yesterday. Change anything that's different, then save.",
                color = GoldText, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(16.dp))

            WellMetric.values().forEach { m ->
                MetricPicker(m, values[m] ?: 0) { values[m] = it }
                Spacer(Modifier.height(12.dp))
            }

            Text("😴 Sleep last night", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            if (watchSleep != null && watchSleep > 0) {
                Text("Your ring or watch says ${fmtMinutes(watchSleep)}. Change it if it felt different.", color = TextSubtle, fontSize = 11.sp)
            } else if (phoneSleep != null && phoneSleep > 0) {
                Text("Your phone thinks you slept about ${fmtMinutes(phoneSleep)}. Change it if it felt different.", color = TextSubtle, fontSize = 11.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("poor" to "😫 Poor", "okay" to "😐 Okay", "great" to "😴 Great").forEach { (key, label) ->
                    val sel = sleep == key
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (sel) PurplePrimary.copy(alpha = 0.3f) else NeutralOverlay(0.05f))
                            .border(1.dp, if (sel) PurpleLight else NeutralOverlay(0.1f), RoundedCornerShape(12.dp))
                            .clickable { sleep = if (sel) "" else key }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = TextPrimary, fontSize = 13.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal) }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().clickable { showSymptoms = !showSymptoms }.padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("🩺 Anything physical?", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(if (symptoms.isEmpty()) "Optional ${if (showSymptoms) "▲" else "▼"}" else "${symptoms.size} selected ${if (showSymptoms) "▲" else "▼"}",
                    color = TextMuted, fontSize = 12.sp)
            }
            if (showSymptoms) {
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.checkInSymptomOptions().forEach { s ->
                        val sel = s in symptoms
                        Box(
                            Modifier.clip(RoundedCornerShape(20.dp))
                                .background(if (sel) PinkCycle.copy(alpha = 0.25f) else NeutralOverlay(0.05f))
                                .border(1.dp, if (sel) PinkCycle else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
                                .clickable { symptoms = if (sel) symptoms - s else symptoms + s }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) { Text(s, color = TextPrimary, fontSize = 12.sp) }
                    }
                }
                if (POSTMENOPAUSE_BLEEDING in symptoms) {
                    Spacer(Modifier.height(8.dp))
                    Text("⚠️ ${menopauseSymptomCare(POSTMENOPAUSE_BLEEDING)}", color = Warning, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }

            Spacer(Modifier.height(10.dp))
            extra()
            Spacer(Modifier.height(14.dp))
            Text(if (state.user.contentMode.isFaith) "🙏 One thing I'm grateful for" else "🌼 One thing I'm grateful for", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = gratitude, onValueChange = { gratitude = it.take(200) },
                placeholder = { Text(if (state.user.contentMode.isFaith) "Optional — a person, a moment, a mercy" else "Optional — a person, a moment, a small win", color = TextMuted, fontSize = 13.sp) },
                singleLine = true, modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                    focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.15f)
                )
            )

            Spacer(Modifier.height(18.dp))
            val ready = WellMetric.values().all { (values[it] ?: 0) > 0 }
            Button(
                onClick = {
                    onSave(
                        DailyCheckIn(
                            date = todayString(),
                            mood = values[WellMetric.MOOD] ?: 3, energy = values[WellMetric.ENERGY] ?: 3,
                            clarity = values[WellMetric.CLARITY] ?: 3, peace = values[WellMetric.PEACE] ?: 3,
                            sleep = sleep, symptoms = symptoms, gratitude = gratitude.trim()
                        )
                    )
                    saved = true
                },
                enabled = ready,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentFill(PurplePrimary), disabledContainerColor = NeutralOverlay(0.08f), disabledContentColor = TextMuted
                )
            ) {
                Text(
                    when {
                        !ready -> "Tap a face on each row"
                        existing != null -> "Update today's check-in"
                        else -> "Save check-in · +5 pts"
                    },
                    fontWeight = FontWeight.Bold,
                    color = if (ready) PremiumText else Color.Unspecified
                )
            }
            Spacer(Modifier.height(8.dp))
            Text("🔒 Saved only on this phone. Today's ratings help personalize your coach note.", color = TextMuted, fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun MetricPicker(metric: WellMetric, value: Int, onPick: (Int) -> Unit) {
    val scale = METRIC_SCALE.getValue(metric)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${metric.emoji} ${metric.label}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
        if (value > 0) Text(scale[value - 1].second, color = metric.color.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(6.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        scale.forEachIndexed { i, (emoji, label) ->
            val sel = value == i + 1
            // A fixed slot: the chosen face grows inside it, so nothing around it moves.
            Column(Modifier.width(58.dp).clip(RoundedCornerShape(12.dp)).clickable { onPick(i + 1) },
                horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(54.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(if (sel) 54.dp else 48.dp).clip(CircleShape)
                            .background(if (sel) metric.color.copy(alpha = 0.28f) else NeutralOverlay(0.05f))
                            .border(if (sel) 2.dp else 1.dp, if (sel) metric.color else NeutralOverlay(0.1f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) { Text(emoji, fontSize = if (sel) 26.sp else 22.sp) }
                }
                // Every face says what it means, so the choice is clear before tapping.
                Text(label, color = if (sel) metric.color.readable() else TextMuted, fontSize = 11.sp,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal, maxLines = 1,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// Home card
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun CheckInHomeCard(state: AppState, onCheckIn: () -> Unit, onTrends: () -> Unit) {
    val today = state.todayCheckIn
    val streak = remember(state.checkIns) { checkInStreak(state.checkIns, todayString()) }
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(18.dp))
    ) {
        if (today == null) {
            Box(Modifier.fillMaxWidth().height(110.dp).clickable { onCheckIn() }) {
                SceneArt(
                    SceneKind.FOREST, Modifier.fillMaxSize(), people = ScenePeople.JOURNALER,
                    style = figureStyleFor(state.user.gender, state.user.lifeStage, 2), peopleAt = 0.80f
                )
                SceneScrim()
                Column(Modifier.align(Alignment.BottomStart).padding(14.dp)) {
                    Text("How are you today?", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("10-second check-in · tunes your plan", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
                }
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (streak > 0) "🔥 $streak-day check-in streak — keep it going" else "Check in daily to unlock Life & Wellness Trends",
                    color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f)
                )
                Button(onClick = onCheckIn, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                    Text("Check in", fontWeight = FontWeight.Bold, color = PremiumText)
                }
            }
        } else {
            Column(Modifier.clickable { onTrends() }.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Today's check-in", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    if (streak > 1) Text("🔥 $streak days", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WellMetric.values().forEach { m ->
                        val v = today.valueOf(m)
                        Column(
                            Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(m.color.copy(alpha = 0.12f)).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(METRIC_SCALE.getValue(m)[v - 1].first, fontSize = 20.sp)
                            Text(m.label, color = TextMuted, fontSize = 11.sp)
                        }
                    }
                }
                if (state.lastCheckInInsight.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(state.lastCheckInInsight, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Spacer(Modifier.height(8.dp))
                Row {
                    Text("Edit check-in", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { onCheckIn() })
                    Spacer(Modifier.weight(1f))
                    Text("Life & Wellness Trends →", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// Life & Health Trends
// ═══════════════════════════════════════════════════════════════════════════════

@Composable
fun TrendsScreen(state: AppState, onBack: () -> Unit, onCheckIn: () -> Unit, onPaywall: () -> Unit) {
    var range by remember { mutableStateOf(7) }
    val today = todayString()
    val dates = remember(range, today) { lastNDates(today, range) }
    val inRange = remember(state.checkIns, dates) { state.checkIns.filter { it.date in dates.toSet() } }
    val prevDates = remember(range, today) { lastNDates(shiftDate(today, -range), range) }
    val prevRange = remember(state.checkIns, prevDates) { state.checkIns.filter { it.date in prevDates.toSet() } }
    val streak = remember(state.checkIns) { checkInStreak(state.checkIns, today) }
    val premium = state.user.canUse(Feature.TRENDS)

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())) {
        // Hero
        Box(Modifier.fillMaxWidth().height(210.dp)) {
            SceneArt(SceneKind.MEADOW, Modifier.fillMaxSize(), people = ScenePeople.JOURNALER,
                style = figureStyleFor(state.user.gender, state.user.lifeStage, 1), peopleAt = 0.78f)
            SceneScrim()
            HeroBackButton(onBack)
            Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                Text("Life & Wellness Trends", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                Text(if (state.user.contentMode.isFaith) "How your body, mind and faith move together" else "How your body and mind move together", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
            }
        }

        // Range
        Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(7, 30, 90).forEach { r ->
                val sel = range == r
                val locked = r > 7 && !premium
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp))
                        .background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                        .then(if (locked) Modifier.lockedLook() else Modifier.clickable { range = r })
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text("${r} days${if (locked) " 🔒" else ""}", color = if (sel) onAccent(PurplePrimary) else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
        }

        if (state.checkIns.isEmpty()) {
            TrendCard {
                Text("Your trends start with one check-in", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text("Log mood, energy, clarity and peace each day. After a few days you'll see charts, your best days, and how ${if (state.user.contentMode.isFaith) "prayer" else "your daily practice"}, sleep and movement actually affect you.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onCheckIn, colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)), shape = RoundedCornerShape(12.dp)) {
                    Text("Check in now", fontWeight = FontWeight.Bold, color = PremiumText)
                }
            }
            Spacer(Modifier.height(40.dp))
            return@Column
        }

        // KPIs
        val avgNow = inRange.map { it.wellbeing() }.average().takeIf { inRange.isNotEmpty() }
        val avgPrev = prevRange.map { it.wellbeing() }.average().takeIf { prevRange.isNotEmpty() }
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Kpi("🔥", "$streak", "day streak", Modifier.weight(1f))
            Kpi("📅", "${inRange.size}/$range", "days logged", Modifier.weight(1f))
            Kpi(
                "✨", avgNow?.let { fmt1(it) } ?: "—", "wellbeing",
                Modifier.weight(1f),
                delta = if (avgNow != null && avgPrev != null) avgNow - avgPrev else null
            )
        }

        // Period comparison per metric
        Spacer(Modifier.height(12.dp))
        TrendCard {
            CardTitle("This ${periodName(range)} vs the one before")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WellMetric.values().forEach { m ->
                    val now = inRange.map { it.valueOf(m) }.average().takeIf { inRange.isNotEmpty() }
                    val prev = prevRange.map { it.valueOf(m) }.average().takeIf { prevRange.isNotEmpty() }
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(m.color.copy(alpha = 0.12f)).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(m.emoji, fontSize = 18.sp)
                        Text(now?.let { fmt1(it) } ?: "—", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        val d = if (now != null && prev != null) now - prev else null
                        Text(
                            when {
                                d == null -> m.label
                                abs(d) < 0.05 -> "= ${m.label}"
                                d > 0 -> "▲ ${fmt1(d)}"
                                else -> "▼ ${fmt1(-d)}"
                            },
                            color = when { d == null || abs(d) < 0.05 -> TextMuted; d > 0 -> GreenText; else -> Color(0xFFFB7185) },
                            fontSize = 11.sp, fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // Line chart
        Spacer(Modifier.height(12.dp))
        var enabled by remember { mutableStateOf(WellMetric.values().toSet()) }
        TrendCard {
            CardTitle("Daily ratings")
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WellMetric.values().forEach { m ->
                    val on = m in enabled
                    Row(
                        Modifier.clip(RoundedCornerShape(16.dp))
                            .background(if (on) m.color.copy(alpha = 0.2f) else NeutralOverlay(0.04f))
                            .clickable { enabled = if (on && enabled.size > 1) enabled - m else enabled + m }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (on) m.color else NeutralOverlay(0.2f)))
                        Spacer(Modifier.width(4.dp))
                        Text(m.label, color = if (on) TextPrimary else TextMuted, fontSize = 11.sp)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            TrendLineChart(dates, inRange, enabled, Modifier.fillMaxWidth().height(170.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(shortDate(dates.first()), color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text(shortDate(dates.last()), color = TextMuted, fontSize = 11.sp)
            }
        }

        // Heatmap
        Spacer(Modifier.height(12.dp))
        TrendCard {
            CardTitle("Your last 5 weeks")
            Text("Each square is one day's overall wellbeing.", color = TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(10.dp))
            CalendarHeatmap(state.checkIns, today)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Lower", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.width(6.dp))
                listOf(1f, 2f, 3f, 4f, 5f).forEach { v ->
                    Box(Modifier.padding(horizontal = 2.dp).size(12.dp).clip(RoundedCornerShape(3.dp)).background(wellbeingColor(v)))
                }
                Spacer(Modifier.width(6.dp))
                Text("Higher", color = TextMuted, fontSize = 11.sp)
            }
        }

        // Steps vs energy
        if (dates.any { (state.stepHistory[it] ?: 0) > 0 }) {
            Spacer(Modifier.height(12.dp))
            TrendCard {
                CardTitle("Steps & energy")
                Text("Bars are steps; the line is your energy rating.", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(10.dp))
                StepsEnergyChart(dates, state.stepHistory, inRange, Modifier.fillMaxWidth().height(130.dp))
            }
        }

        // Rhythm breakdown
        val rhythm = remember(inRange) { averagesByRhythm(inRange) }
        Spacer(Modifier.height(12.dp))
        TrendCard {
            CardTitle(
                when {
                    state.user.gender == UserGender.MALE -> "By weekly energy rhythm"
                    state.isPostMenopause() -> "By training day"
                    else -> "By cycle phase"
                }
            )
            Spacer(Modifier.height(8.dp))
            if (rhythm.isEmpty()) {
                Text(
                    if (state.tracksCycle() && !state.hasCycleData()) "Log your period start and your check-ins will be grouped by cycle phase."
                    else "Keep checking in — you'll see how each part of your rhythm feels once there are 2+ days in each.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
                )
            } else {
                rhythm.sortedByDescending { it.days }.forEach { r ->
                    val (emoji, label) = rhythmDisplay(r.rhythm)
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("$emoji $label", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("${r.days} days", color = TextMuted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WellMetric.values().forEach { m ->
                                val v = r.averages.getValue(m)
                                Column(Modifier.weight(1f)) {
                                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(m.color.copy(alpha = 0.15f))) {
                                        Box(Modifier.fillMaxHeight().fillMaxWidth(((v - 1) / 4).toFloat().coerceIn(0.03f, 1f)).clip(RoundedCornerShape(3.dp)).background(m.color))
                                    }
                                    Text("${m.emoji} ${fmt1(v)}", color = TextMuted, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Symptoms
        val symptomCounts = remember(inRange) { inRange.flatMap { it.symptoms }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(6) }
        if (symptomCounts.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TrendCard {
                CardTitle("What your body has been saying")
                Spacer(Modifier.height(8.dp))
                val max = symptomCounts.first().value.toFloat()
                symptomCounts.forEach { (s, n) ->
                    val commonRhythm = inRange.filter { s in it.symptoms && it.rhythm.isNotBlank() }
                        .groupingBy { it.rhythm }.eachCount().maxByOrNull { it.value }?.key
                    Column(Modifier.padding(vertical = 5.dp)) {
                        Row {
                            Text(s, color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text("$n day${if (n == 1) "" else "s"}", color = TextMuted, fontSize = 11.sp)
                        }
                        Spacer(Modifier.height(3.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(PinkCycle.copy(alpha = 0.12f))) {
                            Box(Modifier.fillMaxHeight().fillMaxWidth(n / max).clip(RoundedCornerShape(3.dp)).background(PinkCycle))
                        }
                        if (commonRhythm != null) Text("Most often: ${rhythmDisplay(commonRhythm).second}", color = TextMuted, fontSize = 11.sp)
                    }
                }
            }
        }

        // Insights
        val insights = remember(state.checkIns, state.activeDays, state.stepHistory, state.coachLog, state.sanctuaryLog, state.user.contentMode, state.programDates, state.walkRecords) {
            HealthToday.patterns(state)
        }
        Spacer(Modifier.height(12.dp))
        TrendCard {
            CardTitle("What your data says")
            Spacer(Modifier.height(8.dp))
            if (insights.isEmpty()) {
                Text(
                    "Insights appear once there are at least 3 days with and 3 days without a habit (like ${if (state.user.contentMode.isFaith) "prayer" else "a daily practice"}, a workout, or good sleep) and a real difference between them. ${state.checkIns.size} check-in${if (state.checkIns.size == 1) "" else "s"} so far.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
                )
            } else {
                val visible = if (premium) insights else insights.take(1)
                visible.forEach { i ->
                    Row(Modifier.padding(vertical = 5.dp)) {
                        Box(Modifier.padding(top = 5.dp).size(8.dp).clip(CircleShape).background(i.metric.color))
                        Spacer(Modifier.width(10.dp))
                        Text(i.text, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
                if (!premium && insights.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(GoldPrimary.copy(alpha = 0.15f))
                            .clickable { onPaywall() }.padding(12.dp)
                    ) {
                        Text("👑 ${insights.size - 1} more insight${if (insights.size == 2) "" else "s"} with ${Feature.TRENDS.planLabel(state.user.contentMode.isFaith)} →", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Based only on your own logged days. Patterns, not proof — but worth noticing.", color = TextMuted, fontSize = 11.sp)
            }
        }

        // The ring or watch, with the rest of the app: sleep and resting heart rate over 30 days, and what they line up with.
        val wear = state.wearForInsights()
        if (wear != null && (wear.sleepByDay.isNotEmpty() || wear.restingHrByDay.isNotEmpty())) {
            val wearFound = remember(wear, state.stepHistory, state.checkIns, state.user.stepGoal) {
                wearInsights(wear.sleepByDay, state.stepHistory, state.user.stepGoal, state.checkIns)
            }
            Spacer(Modifier.height(12.dp))
            TrendCard {
                CardTitle("⌚ From your ring or watch")
                Spacer(Modifier.height(8.dp))
                if (wear.sleepByDay.isNotEmpty()) {
                    val avg = wear.sleepByDay.values.average().roundToInt()
                    Text("😴 You've slept ${fmtMinutes(avg)} a night on average over the last ${wear.sleepByDay.size} nights.", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                }
                if (wear.restingHrByDay.size >= 3) {
                    val v = wear.restingHrByDay.toSortedMap().values
                    Text("❤️ Resting heart rate ${v.last()} bpm today; ${v.minOrNull()} to ${v.maxOrNull()} over the last ${v.size} days.", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp,
                        modifier = Modifier.padding(top = 4.dp))
                }
                wearFound.forEach { w ->
                    Text("${w.emoji} ${w.text}", color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 6.dp))
                }
                if (wearFound.isEmpty()) {
                    Text("Findings like how you sleep after walking days appear after a few weeks of nights from your ring or watch.",
                        color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(6.dp))
                Text("From Health Connect, kept on your phone. Patterns, not medical advice.", color = TextMuted, fontSize = 11.sp)
            }
        }

        // Gratitude
        val gratitude = state.checkIns.filter { it.gratitude.isNotBlank() }.sortedByDescending { it.date }.take(8)
        if (gratitude.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TrendCard {
                CardTitle(if (state.user.contentMode.isFaith) "🙏 Your gratitude" else "🌼 Your gratitude")
                Spacer(Modifier.height(6.dp))
                gratitude.forEach { c ->
                    Row(Modifier.padding(vertical = 4.dp)) {
                        Text(shortDate(c.date), color = TextMuted, fontSize = 11.sp, modifier = Modifier.width(52.dp))
                        Text("\"${c.gratitude}\"", color = TextPrimary, fontSize = 13.sp, fontStyle = FontStyle.Italic)
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        Text("🔒 Your check-in history stays on this phone (and in your encrypted backup, if it's on). It isn't synced anywhere else. Only today's ratings are used for your coach note.", color = TextMuted, fontSize = 11.sp,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp), textAlign = TextAlign.Center)
        Spacer(Modifier.height(40.dp))
    }
}

private fun periodName(range: Int) = when (range) { 7 -> "week"; 30 -> "month"; else -> "quarter" }

@Composable
private fun TrendCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(16.dp))
            .padding(14.dp)
            .animateContentSize(),
        content = content
    )
}

@Composable
private fun CardTitle(text: String) {
    Text(text, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
}

@Composable
private fun Kpi(emoji: String, value: String, label: String, modifier: Modifier, delta: Double? = null) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp)).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 18.sp)
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(label, color = TextMuted, fontSize = 11.sp)
        if (delta != null && abs(delta) >= 0.05) {
            Text(if (delta > 0) "▲ ${fmt1(delta)}" else "▼ ${fmt1(-delta)}",
                color = if (delta > 0) GreenText else Color(0xFFFB7185), fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ── Charts ──────────────────────────────────────────────────────────────────────

@Composable
fun TrendLineChart(dates: List<String>, checkIns: List<DailyCheckIn>, enabled: Set<WellMetric>, modifier: Modifier) {
    val grid = NeutralOverlay(0.08f)
    val label = TextMuted
    Row(modifier) {
        Column(Modifier.fillMaxHeight().width(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
            (5 downTo 1).forEach { Text("$it", color = label, fontSize = 11.sp) }
        }
        Canvas(Modifier.weight(1f).fillMaxHeight()) {
            val n = dates.size
            fun x(i: Int) = if (n <= 1) size.width / 2 else size.width * i / (n - 1)
            fun y(v: Float) = size.height * (1f - (v - 1f) / 4f)
            for (v in 1..5) drawLine(grid, Offset(0f, y(v.toFloat())), Offset(size.width, y(v.toFloat())), strokeWidth = 1f)
            enabled.forEach { m ->
                val series = metricSeries(checkIns, m, dates)
                val color = m.color
                var path: Path? = null
                series.forEachIndexed { i, v ->
                    if (v == null) {
                        path?.let { drawPath(it, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
                        path = null
                    } else {
                        val p = Offset(x(i), y(v))
                        if (path == null) path = Path().apply { moveTo(p.x, p.y) } else path!!.lineTo(p.x, p.y)
                        if (n <= 31) drawCircle(color, 3.dp.toPx(), p)
                    }
                }
                path?.let { drawPath(it, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)) }
            }
        }
    }
}

@Composable
fun CalendarHeatmap(checkIns: List<DailyCheckIn>, today: String) {
    val byDate = remember(checkIns) { checkIns.associateBy { it.date } }
    // 5 weeks ending this week, Monday-first.
    val todayDow = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)
    val mondayOffset = (todayDow - java.util.Calendar.MONDAY + 7) % 7
    val firstMonday = shiftDate(today, -mondayOffset - 28)
    val empty = NeutralOverlay(0.05f)
    val border = NeutralOverlay(0.12f)
    Row(Modifier.fillMaxWidth()) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEach {
            Text(it, color = TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
        }
    }
    Spacer(Modifier.height(4.dp))
    for (week in 0 until 5) {
        Row(Modifier.fillMaxWidth()) {
            for (d in 0 until 7) {
                val date = shiftDate(firstMonday, week * 7 + d)
                val c = byDate[date]
                val future = date > today
                Box(
                    Modifier.weight(1f).aspectRatio(1f).padding(2.dp).clip(RoundedCornerShape(6.dp))
                        .background(if (c != null) wellbeingColor(c.wellbeing().toFloat()) else if (future) Color.Transparent else empty)
                        .then(if (date == today) Modifier.border(2.dp, PurplePrimary, RoundedCornerShape(6.dp)) else if (c == null && !future) Modifier.border(1.dp, border, RoundedCornerShape(6.dp)) else Modifier),
                    contentAlignment = Alignment.Center
                ) {
                    if (!future) Text(date.takeLast(2).trimStart('0'), color = if (c != null) Color.White else TextMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun StepsEnergyChart(dates: List<String>, stepHistory: Map<String, Int>, checkIns: List<DailyCheckIn>, modifier: Modifier) {
    val byDate = remember(checkIns) { checkIns.associateBy { it.date } }
    val bar = GreenPrimary.copy(alpha = 0.55f)
    val line = WellMetric.ENERGY.color
    Canvas(modifier) {
        val n = dates.size
        val maxSteps = (dates.maxOf { stepHistory[it] ?: 0 }).coerceAtLeast(1).toFloat()
        val slot = size.width / n
        val bw = (slot * 0.6f).coerceAtLeast(2f)
        dates.forEachIndexed { i, d ->
            val s = stepHistory[d] ?: 0
            val h = size.height * 0.92f * (s / maxSteps)
            drawRoundRect(bar, Offset(i * slot + (slot - bw) / 2, size.height - h), Size(bw, h), CornerRadius(3f, 3f))
        }
        // Energy line, broken on days without a check-in (a gap is unknown, not "average").
        val stroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        var path: Path? = null
        dates.forEachIndexed { i, d ->
            val e = byDate[d]?.energy
            if (e == null) {
                path?.let { drawPath(it, line, style = stroke) }
                path = null
                return@forEachIndexed
            }
            val p = Offset(i * slot + slot / 2, size.height * (1f - (e - 1) / 4f * 0.92f) - 4f)
            if (path == null) path = Path().apply { moveTo(p.x, p.y) } else path!!.lineTo(p.x, p.y)
            if (n <= 31) drawCircle(line, 3.5.dp.toPx(), p)
        }
        path?.let { drawPath(it, line, style = stroke) }
    }
}
