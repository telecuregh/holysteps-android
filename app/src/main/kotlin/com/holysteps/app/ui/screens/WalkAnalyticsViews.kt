package com.holysteps.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.health.HealthSync
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.ChartBlue
import com.holysteps.app.ui.components.ChartGold
import com.holysteps.app.ui.components.ChartNavy
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.sqrt

// Training analytics on screen (WalkAnalytics.kt does the math): the walk summary's splits, elevation, heart-rate
// zones, Effort and PR badges, and the statistics screen's goals, training log, Fitness & Freshness, best efforts and
// Year in Steps. Free for everyone. Gold on navy, nothing animates. Steps and time come first; pace only when asked.

private fun meters(unit: DistanceUnit): Double = if (unit == DistanceUnit.MILES) METERS_PER_MILE else 1000.0

private fun elevText(m: Double, unit: DistanceUnit): String =
    if (unit == DistanceUnit.MILES) String.format(Locale.US, "%,d ft", (m * 3.28084).toInt()) else String.format(Locale.US, "%,d m", m.toInt())

/** Everything every walk's best efforts need: all routes, read once off the main thread. */
@Composable
private fun rememberBests(state: AppState): List<BestEffort> {
    val ctx = LocalContext.current
    val bests by produceState(emptyList<BestEffort>(), state.walkRecords, state.stepHistory) {
        value = withContext(Dispatchers.IO) {
            val routes = HashMap<String, List<RoutePoint>>()
            bestEfforts(state.walkRecords, { id ->
                state.walkRecords.firstOrNull { it.id == id }?.takeIf { it.hasRoute }?.let { routes.getOrPut(id) { runCatching { WalkFiles.readRoute(ctx, id) }.getOrDefault(emptyList()) } } ?: emptyList()
            }, state.stepHistory)
        }
    }
    return bests
}

private fun bestValueText(b: BestEffort, unit: DistanceUnit): String = when (b.key) {
    "LONGEST" -> unit.distanceText(b.value / 1000.0, 2)
    "STEPS_DAY" -> String.format(Locale.US, "%,d steps", b.value)
    else -> formatClock(b.value.toInt())
}

// ── Walk summary ─────────────────────────────────────────────────────────────

/**
 * The training part of a walk's summary: moving and elapsed time, PR badges, Effort, splits, elevation, heart-rate
 * zones, and the line at the finish (a verse at Full or Light, encouragement with Fitness only).
 */
@Composable
internal fun WalkTrainingSection(state: AppState, record: WalkRecord, route: List<RoutePoint>) {
    val ctx = LocalContext.current
    val unit = state.user.distanceUnit
    val showPace = state.walkShowPace
    val wearOn = state.wearForInsights() != null
    val hr by produceState(emptyList<Pair<Long, Int>>(), record.id, wearOn) {
        value = if (wearOn && record.endMs > record.startMs) HealthSync.heartRateSamples(ctx, record.startMs, record.endMs) else emptyList()
    }
    val maxHr = remember(state.user.birthYear) { maxHeartRate(state.user.birthYear) }
    val effort = remember(record, hr) {
        walkEffort(record, hr, state.health?.restingHr, maxHr, state.user.gender == UserGender.FEMALE)
    }
    val splits = remember(route, unit) { walkSplits(route, meters(unit)) }
    val elevation = remember(route) { walkElevation(route) }
    val bests = rememberBests(state)
    val held = remember(bests, record.id) { bestsHeldBy(record.id, bests) }

    Spacer(Modifier.height(16.dp))
    // Moving vs elapsed: elapsed includes pauses and stops; moving is the time actually on the move.
    val elapsed = ((record.endMs - record.startMs) / 1000).toInt().coerceAtLeast(record.activeSec)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        WalkTile("moving time", formatClock(record.movingSec), "", Modifier.weight(1f))
        WalkTile("elapsed time", formatClock(elapsed), "", Modifier.weight(1f))
        WalkTile("effort", "${effort.score}", "", Modifier.weight(1f))
    }

    if (held.isNotEmpty()) {
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            held.forEach { b ->
                Row(Modifier.clip(RoundedCornerShape(20.dp)).background(HarmonyGoldButton.copy(alpha = 0.16f))
                    .border(1.dp, HarmonyGoldEdge, RoundedCornerShape(20.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    com.holysteps.app.ui.components.EmojiLineIcon("🏆", tint = GoldText, size = 14.dp)
                    Spacer(Modifier.width(6.dp))
                    Text("PR · ${tr(b.label)}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Effort
    Spacer(Modifier.height(16.dp))
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Effort", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(if (effort.fromHeart) "From your heart rate during the walk." else "Estimated from your pace and time. Wear a ring or watch for heart-rate Effort.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${effort.score}", color = GoldText, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                Text(effort.label, color = TextSecondary, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Effort adds up how hard and how long you moved. Your daily Effort feeds the Fitness & Freshness trend on the statistics screen.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
    }

    // Splits
    if (splits.isNotEmpty()) {
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Splits", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(if (unit == DistanceUnit.MILES) "Each mile of this walk." else "Each kilometer of this walk.", color = TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            val fastest = splits.filter { !it.partial }.minByOrNull { it.seconds }?.index
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text(unit.short, color = TextSubtle, fontSize = 11.sp, modifier = Modifier.weight(0.6f))
                Text("Time", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.weight(1f))
                if (showPace) Text("Pace", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.weight(1f))
                Text("Elev", color = TextSubtle, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
            }
            val maxSec = splits.maxOf { it.seconds }.coerceAtLeast(1)
            splits.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (s.partial) unit.valueText(s.meters / 1000.0, 2) else "${s.index}", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(0.6f))
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Text(formatClock(s.seconds), color = if (s.index == fastest) GoldText else TextPrimary, fontSize = 13.sp,
                            fontWeight = if (s.index == fastest) FontWeight.Bold else FontWeight.Normal)
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.height(6.dp).width((40f * s.seconds / maxSec).dp).clip(RoundedCornerShape(3.dp)).background(if (s.index == fastest) ChartGold else ChartNavy))
                    }
                    if (showPace) Text("${formatPace(s.kmh, unit)} ${paceUnitLabel(unit)}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text(if (s.gainM == 0.0 && s.lossM == 0.0) "—" else "+${elevText(s.gainM, unit)} / −${elevText(s.lossM, unit)}",
                        color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                }
            }
        }
    }

    // Elevation
    if (elevation.hasData) {
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Elevation", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                Text("+${elevText(elevation.gainM, unit)} · −${elevText(elevation.lossM, unit)}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(10.dp))
            ElevationChart(elevation.profile, Modifier.fillMaxWidth().height(110.dp))
            Spacer(Modifier.height(4.dp))
            Text("From your phone's GPS altitude. Small wobbles under 3 m (10 ft) aren't counted as climbing.", color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        }
    }

    // Heart-rate zones
    if (hr.size >= 10) {
        val zones = remember(hr, maxHr) { hrZoneSeconds(hr, maxHr) }
        val total = zones.sum().coerceAtLeast(1)
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Heart-rate zones", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Based on an estimated max of $maxHr bpm for your age. From your ring or watch; it stays on this phone.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(8.dp))
            zones.forEachIndexed { i, sec ->
                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(HR_ZONE_LABELS[i], color = TextPrimary, fontSize = 12.sp, modifier = Modifier.weight(1.2f))
                    Box(Modifier.weight(1.4f).height(8.dp).clip(RoundedCornerShape(4.dp)).background(NeutralOverlay(0.08f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(sec.toFloat() / total).clip(RoundedCornerShape(4.dp)).background(if (i >= 3) ChartGold else ChartBlue))
                    }
                    Text(if (sec < 30) "—" else formatMinutes(sec), color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.weight(0.8f))
                }
            }
        }
    }

    // The finish: a verse at Full or Light, encouragement with Fitness only.
    Spacer(Modifier.height(16.dp))
    FitnessFinishCard(state.fitnessFaith(), record.id.hashCode())
}

/** Altitude along the walk as a soft gold line with a faint fill. No axes; the lowest and highest are labeled in text. */
@Composable
private fun ElevationChart(profile: List<Pair<Double, Double>>, modifier: Modifier) {
    val gold = ChartGold
    Canvas(modifier.semantics { contentDescription = "Elevation profile" }) {
        if (profile.size < 2) return@Canvas
        val maxX = profile.last().first.coerceAtLeast(1.0)
        val lo = profile.minOf { it.second }; val hi = profile.maxOf { it.second }
        val span = (hi - lo).coerceAtLeast(10.0)
        fun x(v: Double) = (v / maxX * size.width).toFloat()
        fun y(v: Double) = (size.height - (v - lo) / span * size.height * 0.85 - size.height * 0.05).toFloat()
        val line = Path().apply { profile.forEachIndexed { i, (d, a) -> if (i == 0) moveTo(x(d), y(a)) else lineTo(x(d), y(a)) } }
        val fill = Path().apply { addPath(line); lineTo(x(profile.last().first), size.height); lineTo(0f, size.height); close() }
        drawPath(fill, gold.copy(alpha = 0.14f))
        drawPath(line, gold, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

// ── Statistics screen ────────────────────────────────────────────────────────

/** The statistics screen's training part: goals, training log, Fitness & Freshness, best efforts, Year in Steps. */
@Composable
internal fun WalkTrainingStats(viewModel: AppViewModel, state: AppState, onOpenWalk: (String) -> Unit) {
    val unit = state.user.distanceUnit
    val today = todayString()
    WalkGoalsCard(viewModel, state, today)
    Spacer(Modifier.height(16.dp))
    TrainingLogCard(state, today)
    Spacer(Modifier.height(16.dp))
    FitnessFreshnessCard(state, today)
    Spacer(Modifier.height(16.dp))
    BestEffortsCard(state, unit, onOpenWalk)
    Spacer(Modifier.height(16.dp))
    YearInStepsCard(state, today)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Show pace", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Off: walk stats lead with steps and time.", color = TextMuted, fontSize = 11.sp)
        }
        Switch(checked = state.walkShowPace, onCheckedChange = { viewModel.setWalkShowPace(it) })
    }
}

@Composable
private fun WalkGoalsCard(viewModel: AppViewModel, state: AppState, today: String) {
    var period by remember { mutableStateOf(GoalPeriod.WEEK) }
    var editing by remember { mutableStateOf(false) }
    val unit = state.user.distanceUnit
    val goal = state.walkGoals.of(period)
    val progress = remember(period, today, state.walkRecords, state.stepHistory, state.todaySteps) {
        goalProgress(period, today, state.walkRecords, state.stepHistory, state.todaySteps)
    }
    GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Goals", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
            Text(if (goal.isEmpty) "Set" else "Edit", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { editing = true }.padding(6.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            GoalPeriod.entries.forEach { p ->
                val sel = p == period
                Text(p.label, color = if (sel) HarmonyOnGold else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (sel) HarmonyGoldButton else BgSurface)
                        .clickable { period = p }.padding(horizontal = 12.dp, vertical = 6.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        if (goal.isEmpty) {
            Text("Set a target for steps, time, walks or distance, and a ring fills as you go.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        } else {
            val rings = progress.fractions(goal)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                rings.forEach { (k, f) ->
                    val (now, target) = when (k) {
                        "steps" -> String.format(Locale.US, "%,d", progress.steps) to String.format(Locale.US, "%,d", goal.steps)
                        "time" -> "${progress.minutes}" to "${goal.minutes} min"
                        "walks" -> "${progress.walks}" to "${goal.walks}"
                        else -> unit.valueText(progress.distanceKm, 1) to unit.distanceText(goal.distanceKm, 0)
                    }
                    GoalRing(f, now, "of $target", when (k) { "steps" -> "Steps"; "time" -> "Time"; "walks" -> "Walks"; else -> "Distance" })
                }
            }
        }
    }
    if (editing) GoalEditDialog(period, goal, unit, onSave = { viewModel.setWalkGoals(state.walkGoals.with(period, it)); editing = false }, onDismiss = { editing = false })
}

@Composable
private fun GoalRing(fraction: Float, value: String, sub: String, label: String) {
    val gold = ChartGold; val track = NeutralOverlay(0.10f)
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(76.dp)) {
        Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val w = 6.dp.toPx()
                val s = Size(size.width - w, size.height - w)
                drawArc(track, 0f, 360f, false, Offset(w / 2, w / 2), s, style = Stroke(w))
                drawArc(gold, -90f, 360f * fraction, false, Offset(w / 2, w / 2), s, style = Stroke(w, cap = StrokeCap.Round))
            }
            Text(value, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        Text(sub, color = TextMuted, fontSize = 10.sp, maxLines = 1, textAlign = TextAlign.Center)
    }
}

@Composable
private fun GoalEditDialog(period: GoalPeriod, goal: GoalSet, unit: DistanceUnit, onSave: (GoalSet) -> Unit, onDismiss: () -> Unit) {
    var steps by remember { mutableStateOf(if (goal.steps > 0) "${goal.steps}" else "") }
    var minutes by remember { mutableStateOf(if (goal.minutes > 0) "${goal.minutes}" else "") }
    var walks by remember { mutableStateOf(if (goal.walks > 0) "${goal.walks}" else "") }
    var dist by remember { mutableStateOf(if (goal.distanceKm > 0) unit.valueText(goal.distanceKm, 1) else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("${tr(period.label)}: goals", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Leave a box empty for no target.", color = TextMuted, fontSize = 12.sp)
                GoalField(steps, { steps = it }, "Steps")
                GoalField(minutes, { minutes = it }, "Minutes walking")
                GoalField(walks, { walks = it }, "Walks")
                GoalField(dist, { dist = it }, if (unit == DistanceUnit.MILES) "Distance (mi)" else "Distance (km)")
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val d = dist.toDoubleOrNull()?.takeIf { it > 0 } ?: 0.0
                onSave(GoalSet(
                    distanceKm = if (unit == DistanceUnit.MILES) d / KM_TO_MILES else d,
                    minutes = minutes.toDoubleOrNull()?.toInt()?.coerceIn(0, 100_000) ?: 0,
                    walks = walks.toDoubleOrNull()?.toInt()?.coerceIn(0, 10_000) ?: 0,
                    steps = steps.toDoubleOrNull()?.toInt()?.coerceIn(0, 50_000_000) ?: 0
                ))
            }) { Text("Save", color = GoldText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun GoalField(v: String, set: (String) -> Unit, label: String) {
    OutlinedTextField(v, { s -> set(s.filter { it.isDigit() || it == '.' }.take(8)) }, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun TrainingLogCard(state: AppState, today: String) {
    val unit = state.user.distanceUnit
    val weeks = remember(state.walkRecords, today) { trainingLog(state.walkRecords, today, 8) }
    val maxM = weeks.flatten().maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Training log", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("The last 8 weeks. Each dot is a day's walks, sized by distance.", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth()) {
            (weeks.firstOrNull() ?: emptyList()).forEach { (d, _) ->
                Text(com.holysteps.app.ui.components.dayInitial(d), color = TextSubtle, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.width(56.dp))
        }
        val gold = ChartGold; val faint = NeutralOverlay(0.10f)
        weeks.forEach { week ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                week.forEach { (_, m) ->
                    Box(Modifier.weight(1f).height(26.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.size(24.dp)) {
                            if (m > 0) drawCircle(gold, radius = (size.minDimension / 2) * (0.3f + 0.7f * sqrt(m.toFloat() / maxM)))
                            else if (m == 0) drawCircle(faint, radius = 2.dp.toPx())
                        }
                    }
                }
                val total = week.sumOf { it.second.coerceAtLeast(0) }
                Text(if (total > 0) unit.distanceText(total / 1000.0, 1) else "—", color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
            }
        }
    }
}

@Composable
private fun FitnessFreshnessCard(state: AppState, today: String) {
    val series = remember(state.walkRecords, today) {
        val days = lastNDates(today, 90)
        fitnessFreshness(dailyLoads(state.walkRecords), days)
    }
    val now = series.lastOrNull()
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Fitness & Freshness", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("The last 90 days, from each day's walking Effort.", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(10.dp))
        if (now != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TrendStat("Fitness", String.format(Locale.US, "%.0f", now.fitness), ChartGold)
            TrendStat("Fatigue", String.format(Locale.US, "%.0f", now.fatigue), ChartBlue)
            TrendStat("Form", String.format(Locale.US, "%+.0f", now.form), TextPrimary)
        }
        Spacer(Modifier.height(8.dp))
        val gold = ChartGold; val blue = ChartBlue
        Canvas(Modifier.fillMaxWidth().height(100.dp).semantics { contentDescription = "Fitness and fatigue over 90 days" }) {
            if (series.size < 2) return@Canvas
            val hi = series.maxOf { maxOf(it.fitness, it.fatigue) }.coerceAtLeast(1.0)
            fun pt(i: Int, v: Double) = Offset(i * size.width / (series.size - 1), (size.height - v / hi * size.height * 0.9).toFloat())
            listOf(gold to { d: FitnessDay -> d.fitness }, blue to { d: FitnessDay -> d.fatigue }).forEach { (c, f) ->
                val p = Path().apply { series.forEachIndexed { i, d -> val o = pt(i, f(d)); if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
                drawPath(p, c, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(formSentence(now), color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(6.dp))
        Text("Fitness is your average Effort over about six weeks: it rises slowly as you keep walking. Fatigue is the same over about one week, so it moves fast. Form is Fitness minus Fatigue: above zero you're fresh, below zero you're carrying recent work.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
    }
}

@Composable
private fun TrendStat(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = color, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@Composable
private fun BestEffortsCard(state: AppState, unit: DistanceUnit, onOpenWalk: (String) -> Unit) {
    val bests = rememberBests(state)
    if (bests.isEmpty()) return
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Best efforts", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Your personal records. A new one gets a PR badge on its walk.", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        bests.forEach { b ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .then(if (b.walkId != null) Modifier.clickable { onOpenWalk(b.walkId) } else Modifier).padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                com.holysteps.app.ui.components.EmojiLineIcon("🏆", tint = GoldText, size = 16.dp)
                Spacer(Modifier.width(8.dp))
                Text(b.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                Text(bestValueText(b, unit), color = GoldText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                if (b.walkId != null) Text("  ›", color = TextMuted, fontSize = 14.sp)
            }
        }
    }
}

@Composable
private fun YearInStepsCard(state: AppState, today: String) {
    val unit = state.user.distanceUnit
    val year = today.take(4).toIntOrNull() ?: return
    val recap = remember(state.walkRecords, state.stepHistory, year, state.user.stepGoal) {
        yearRecap(year, state.walkRecords, state.stepHistory, state.user.stepGoal)
    }
    if (recap.steps <= 0L && recap.walks == 0) return
    val level = state.fitnessFaith()
    val title = if (level == FitnessFaith.OFF) "Year in Steps" else "Steps of Faith"
    GlassCard(Modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
        Text("$title $year", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalkTile("steps", String.format(Locale.US, "%,d", recap.steps), "", Modifier.weight(1f))
            WalkTile("distance", unit.valueText(recap.distanceKm, 0), unit.short, Modifier.weight(1f))
            WalkTile("walks", "${recap.walks}", "", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        RecapLine("Time walking", formatMinutes(recap.activeSec.toInt()))
        recap.longestWalk?.let { RecapLine("Longest walk", unit.distanceText(it.distanceKm, 2)) }
        RecapLine("Longest goal streak", "${recap.longestStreak} days")
        RecapLine("Days at your step goal", "${recap.goalDays}")
        recap.topMonth?.let { m -> RecapLine("Top month", "${tr(MONTH_NAMES[(m - 1).coerceIn(0, 11)])} · ${String.format(Locale.US, "%,d", recap.topMonthSteps)} steps") }
        Spacer(Modifier.height(4.dp))
        com.holysteps.app.ui.ShareMomentButton(share = {
            com.holysteps.app.ui.MomentShare(
                kind = "year_steps", emoji = "👣", kicker = "$title $year",
                headline = String.format(Locale.US, "%,d steps", recap.steps),
                detail = "${unit.distanceText(recap.distanceKm, 0)} · ${recap.walks} walks · ${recap.longestStreak}-day streak",
                line = FitnessWords.shareLine(level),
                message = String.format(Locale.US, "My %d on HolySteps: %,d steps and %d walks.", year, recap.steps, recap.walks)
            )
        }, label = "Share my year")
        Text("The card shows totals only: never a map, a route or a place.", color = TextSubtle, fontSize = 11.sp)
    }
}

@Composable
private fun RecapLine(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
