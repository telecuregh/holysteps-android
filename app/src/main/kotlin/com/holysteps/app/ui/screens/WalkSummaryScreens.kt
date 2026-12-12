package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.health.HealthSync
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private val dayFmt get() = SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US)

// One accent: gold for good news, muted blue for neutral, champagne for a tip.
private fun toneColor(t: CheckTone) = when (t) { CheckTone.GOOD -> Color(0xFFE2BE76); CheckTone.OK -> Color(0xFF8FA6D6); CheckTone.TIP -> Color(0xFFE8CC93) }

@Composable
internal fun WalkCheckCard(r: WalkRecord, unit: DistanceUnit) {
    val lines = remember(r) { walkCheck(r, unit) }
    GlassCard(Modifier.fillMaxWidth()) {
        Text("Walk check", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("Worked out on your phone from this walk's numbers.", color = TextMuted, fontSize = 11.sp)
        lines.forEach { l ->
            Spacer(Modifier.height(12.dp))
            Row {
                Box(Modifier.width(30.dp)) { com.holysteps.app.ui.components.EmojiLineIcon(l.emoji, tint = GoldText, size = 20.dp) }
                Column(Modifier.weight(1f)) {
                    Text(l.title, color = toneColor(l.tone).readable(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(l.detail, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")   // it does assign value; the check misreads the delegate form
@Composable
fun WalkSummaryScreen(viewModel: AppViewModel, state: AppState, id: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val unit = state.user.distanceUnit
    val record = state.walkRecords.firstOrNull { it.id == id }
    val route by produceState(emptyList<RoutePoint>(), id) { value = withContext(Dispatchers.IO) { WalkFiles.readRoute(ctx, id) } }
    val prayed by produceState(emptyList<PrayedPlace>(), id) { value = withContext(Dispatchers.IO) { WalkFiles.readPrayers(ctx, id) } }
    val aiBusy by viewModel.walkAiBusy.collectAsState()
    val aiError by viewModel.walkAiError.collectAsState()
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { com.holysteps.app.data.CareSignals.init(ctx) }
    val prayerAnswers by com.holysteps.app.data.CareSignals.prayerWalks.collectAsState()
    // The prayer "Yes, I prayed" ticked on this screen (-1: none), so a mistaken Yes can be taken back.
    var walkPrayer by remember(id) { mutableIntStateOf(-1) }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(44.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
            Text("Walk summary", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        Spacer(Modifier.height(14.dp))
        if (record == null) {
            Text("This walk isn't on this phone any more.", color = TextMuted, fontSize = 14.sp)
            return@Column
        }
        val plan = record.plan
        Text(dayFmt.format(java.util.Date(record.startMs)), color = TextSecondary, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            Chip(plan.title, PurplePrimary)
            Chip(if (record.venue == WalkVenue.OUTDOOR) "Outdoor" else "Indoor", GreenPrimary)
            if (record.auto) Chip("Recorded automatically", HarmonyRingMind)
            // Faith wording on a walk only at Faith in Fitness = Full.
            if (prayerAnswers[record.id] == true && fitnessFaithFull(state)) Chip("Prayer walk", GoldPrimary)
            if (record.id in prayerAnswers && record.auto) Text("Undo", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                if (walkPrayer >= 0) viewModel.unmarkPrayerItem(walkPrayer)
                walkPrayer = -1
                com.holysteps.app.data.CareSignals.clearPrayerWalk(record.id)
            }.padding(6.dp))
        }
        Spacer(Modifier.height(12.dp))
        // Recorded by itself: was it a prayer walk? Yes counts as today's prayer (and keeps the streak).
        if (record.auto && fitnessFaithFull(state) && record.id !in prayerAnswers) {
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp)).padding(14.dp)) {
                Text("Was this a prayer walk?", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text("If you prayed as you walked, it counts as today's prayer.", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Yes, I prayed", color = Color(0xFF14141A), fontSize = 13.sp, fontWeight = FontWeight.Medium,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).background(TextPrimary.copy(alpha = 0.92f)).clickable {
                            com.holysteps.app.data.CareSignals.answerPrayerWalk(record.id, true)
                            val next = state.prayerDone.indexOfFirst { !it }
                            if (next >= 0 && com.holysteps.app.data.todayString() == java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(record.startMs))) {
                                viewModel.markPrayerItem(next); walkPrayer = next
                            }
                        }.padding(horizontal = 14.dp, vertical = 8.dp))
                    Text("Not this time", color = TextPrimary, fontSize = 13.sp,
                        modifier = Modifier.clip(RoundedCornerShape(18.dp)).border(1.dp, NeutralOverlay(0.2f), RoundedCornerShape(18.dp))
                            .clickable { com.holysteps.app.data.CareSignals.answerPrayerWalk(record.id, false) }.padding(horizontal = 14.dp, vertical = 8.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
        }

        if (record.hasRoute && route.size >= 2) {
            val marks = remember(prayed) { prayed.map { MapMark(it.lat, it.lon, it.kind.emoji, it.title) } }
            // Owner's view: the parts never shown on shared pictures (map privacy) are drawn gray.
            val shareTrim = rememberWalkTrim(record.id, route)
            WalkMap(route, Modifier.fillMaxWidth().height(260.dp), marks = marks, shownToOthers = shareTrim?.visible)
            Spacer(Modifier.height(6.dp))
            BandLegend()
            if (shareTrim != null) Text("Gray parts are hidden on pictures you share.", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
        }

        // An outdoor walk: the nature-walk tip (Bratman 2015). On screen only, never a push.
        if (record.venue == WalkVenue.OUTDOOR) {
            NatureWalkTip()
            Spacer(Modifier.height(12.dp))
        }

        // Steps and time first; pace only for those who turned "Show pace" on (walkers can feel judged by pace).
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalkTile("time", formatClock(record.activeSec), "", Modifier.weight(1f))
            WalkTile("steps", "%,d".format(record.steps), "", Modifier.weight(1f))
            WalkTile("distance", unit.valueText(record.distanceKm, 2), unit.short, Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (state.walkShowPace) WalkTile("avg pace", formatPace(record.avgKmh, unit), paceUnitLabel(unit), Modifier.weight(1f))
            if (!com.holysteps.app.data.TeenMode.isTeen) WalkTile("calories", "${record.kcal}", "kcal", Modifier.weight(1f))
            WalkTile("active minutes", "${record.activeMinutes}", "min", Modifier.weight(1f))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            (if (record.venue == WalkVenue.INDOOR || !record.hasRoute) "Distance estimated from steps and stride. " else "") +
                "Calories are the total for the walk, including what your body burns at rest.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp
        )
        // Share the walk as a picture with the short link. A walk with a route opens the privacy-safe share sheet
        // (trimmed route, numbers from the visible part only); a walk without one shares only the numbers above.
        // Faith in Fitness decides the share card's faith line: on at Full and Light, the neutral line with Fitness only.
        val faithMode = fitnessFaithOn(state)
        // "Prayer walk" and 🙏 only at Full: a kindness walk (Light, Fitness only, Wellness) also logs places, and it
        // is shared as a plain walk ([WalkShareWords]).
        val prayerWalk = WalkShareWords.isPrayerWalk(state.fitnessFaith(), prayerAnswers[record.id] == true, prayed.isNotEmpty())
        Spacer(Modifier.height(12.dp))
        if (record.hasRoute && route.size >= 2) WalkShareButton(record, route, prayerWalk = prayerWalk, faith = faithMode, unit = unit, placesPrayed = prayed.size)
        else WalkStatsShareButton {
            WalkSharePicture.noRoute(
                sec = record.activeSec, steps = record.steps, km = record.distanceKm, unit = unit, showPace = state.walkShowPace,
                prayerWalk = prayerWalk, faith = faithMode, startMs = record.startMs, placesPrayed = prayed.size
            )
        }

        if (prayed.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            // The places list follows Faith in Fitness: "Your prayer walk" only at Full, the kindness walk otherwise.
            PrayerWalkSummaryCard(prayed, fitnessFaithFull(state))
        }

        // Heart rate from the ring or watch (read when the summary opens; nothing is stored)
        val wearOn = state.wearForInsights() != null
        val walkHr by produceState<Pair<Int, Int>?>(null, id, wearOn) {
            value = if (wearOn && record.endMs > record.startMs) HealthSync.heartRateDuring(ctx, record.startMs, record.endMs) else null
        }
        walkHr?.let { (avg, max) ->
            Spacer(Modifier.height(10.dp))
            GlassCard(Modifier.fillMaxWidth(), color = Color(0xFFF43F5E).copy(alpha = 0.08f)) {
                Text("💓 Heart rate during the walk", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text("Average $avg bpm · highest $max bpm, from your ring or watch.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        // Pace breakdown
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Time at each pace", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(10.dp))
            BandBar(record.bandSec, record.stillSec)
            Spacer(Modifier.height(10.dp))
            val total = (record.activeSec).coerceAtLeast(1)
            PaceBand.entries.forEachIndexed { i, b ->
                val s = record.bandSec.getOrElse(i) { 0 }
                if (s > 0) Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(paceColor(i)))
                    Text("  ${b.label}", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("${if (s < 30) "under 1 min" else formatMinutes(s)} · ${s * 100 / total}%", color = TextMuted, fontSize = 12.sp)
                }
            }
            if (record.stillSec > 0) Row(Modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(standingColor()))
                Text("  Standing", color = TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text("${if (record.stillSec < 30) "under 1 min" else formatMinutes(record.stillSec)} · ${record.stillSec * 100 / total}%", color = TextMuted, fontSize = 12.sp)
            }
            Spacer(Modifier.height(4.dp))
            Text("Moderate and Brisk minutes count once, and Power minutes (running included) count twice, toward the $WEEKLY_ACTIVE_TARGET_MIN active minutes a week that health guidelines recommend.", color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp)
        }

        // Training analytics: moving vs elapsed, Effort, splits, elevation, heart-rate zones, PR badges, the finish line.
        WalkTrainingSection(state, record, route)

        Spacer(Modifier.height(16.dp))
        WalkCheckCard(record, unit)

        // The written AI check (Maximum). Hidden when the person turned AI off.
        if (state.aiFeaturesOn || record.aiCheck.isNotBlank()) {
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth(), color = PurplePrimary.copy(alpha = 0.08f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Walk check", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp, modifier = Modifier.weight(1f))
                if (!state.user.canUse(Feature.WALK_AI_CHECK)) Text("🔒 " + Feature.WALK_AI_CHECK.planLabel(state.user.contentMode.isFaith) + " plan", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(6.dp))
            when {
                record.aiCheck.isNotBlank() -> Column {
                    Text(record.aiCheck, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp)
                    com.holysteps.app.ui.components.AiReportLink(viewModel, record.aiCheck)
                }
                aiBusy == record.id -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Text("  The coach is reading your walk…", color = TextMuted, fontSize = 13.sp)
                }
                else -> {
                    Text("A short written note from the coach on how this walk went and what to try next. Only the numbers above are sent: no name, no place, no map.", color = TextMuted, fontSize = 12.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { viewModel.requestWalkAiCheck(record.id) }, enabled = state.user.canUse(Feature.WALK_AI_CHECK), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                        Text("Check this walk", fontWeight = FontWeight.Bold, color = HarmonyOnGold)
                    }
                    if (aiError.isNotBlank()) Text(aiError, color = Color(0xFFF87171), fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }
        }

        Spacer(Modifier.height(16.dp))
        TextButton(onClick = { confirmDelete = true }) { Text("Delete this walk", color = Color(0xFFF87171)) }
        Spacer(Modifier.height(100.dp))
    }

    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this walk?") },
        text = { Text("The walk and its map are removed from this phone. Your steps still count toward the day's total.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; viewModel.deleteWalk(id); onBack() }) { Text("Delete", color = Color(0xFFF87171)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep") } }
    )
}

// ── Statistics ───────────────────────────────────────────────────────────────

private enum class StatPeriod(val label: String, val days: Int) { WEEK("Week", 7), MONTH("Month", 30), YEAR("Year", 365) }

@Composable
private fun BarChart(values: List<Float>, labels: List<String>, goal: Float?, color: Color, modifier: Modifier = Modifier) {
    val max = (maxOf(values.maxOrNull() ?: 0f, goal ?: 0f)).coerceAtLeast(1f)
    val over = Color(0xFF22C55E)
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val n = values.size.coerceAtLeast(1)
            val gap = if (n > 40) 1.dp.toPx() else if (n > 14) 2.dp.toPx() else 6.dp.toPx()
            val bw = ((size.width - gap * (n - 1)) / n).coerceAtLeast(1f)
            values.forEachIndexed { i, v ->
                val h = (v / max) * size.height
                drawRect(
                    if (goal != null && v >= goal) over else color,
                    topLeft = Offset(i * (bw + gap), size.height - h), size = Size(bw, h.coerceAtLeast(if (v > 0) 2f else 0f))
                )
            }
            if (goal != null) {
                val y = size.height - (goal / max) * size.height
                drawLine(Color(0xFFF59E0B), Offset(0f, y), Offset(size.width, y), 1.5.dp.toPx(),
                    pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(10f, 8f)))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            labels.forEach { Text(it, color = TextSubtle, fontSize = 11.sp) }
        }
    }
}

@Composable
fun WalkStatsScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onOpenWalk: (String) -> Unit) {
    var period by remember { mutableStateOf(StatPeriod.WEEK) }
    var confirmWipe by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val unit = state.user.distanceUnit
    val canPlus = state.user.canUse(Feature.WALK_PLUS)
    val today = todayString()
    val dates = remember(period, today) { lastNDates(today, period.days) }
    val stats = remember(dates, state.stepHistory, state.walkRecords, state.user.stepGoal) { periodStats(dates, state.stepHistory, state.walkRecords, state.user.stepGoal) }
    val weekActive = remember(state.walkRecords, state.coachLog, today) { state.weekActiveMinutesAll(today) }
    val weekStrength = remember(state.coachLog, state.programDates, state.formCoachLog, today) { state.weekStrengthDays(today) }
    val insights = remember(state.walkRecords, state.stepHistory, state.user.stepGoal, today, unit) {
        walkInsights(state.walkRecords, state.stepHistory, state.user.stepGoal, today, unit)
    }
    val bests = remember(state.walkRecords) { walkBests(state.walkRecords) }
    val cutoff = System.currentTimeMillis() - period.days.coerceAtMost(30) * 86_400_000L
    val noticed = remember(state.activityLog, period) {
        state.activityLog.filter { it.startMs >= cutoff && !it.isOpen }.groupBy { it.kind }.mapValues { (_, v) -> v.sumOf { it.durationSec(0) } }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(44.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("‹", color = TextMuted, fontSize = 28.sp, modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp))
            Text("Activity statistics", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatPeriod.entries.forEach { p ->
                val sel = p == period
                val locked = false   // Week, Month and Year are all free: training stats are on the free-forever list
                Text(
                    p.label + if (locked) " 🔒" else "", color = if (sel) HarmonyOnGold else TextSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
                    modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) HarmonyGoldButton else BgSurface)
                        .border(1.dp, if (sel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(20.dp))
                        .then(if (locked) Modifier.lockedLook() else Modifier.clickable { period = p })
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(14.dp))

        // Steps chart
        GlassCard(Modifier.fillMaxWidth()) {
            Text("Steps", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("%,d total · %,d a day · goal reached on ${stats.goalDays} of ${stats.days} days".format(stats.steps, stats.avgSteps), color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(10.dp))
            if (period == StatPeriod.YEAR) {
                val months = dates.groupBy { it.substring(0, 7) }.toSortedMap().entries.toList().takeLast(12)
                BarChart(months.map { (_, ds) -> if (ds.isEmpty()) 0f else ds.sumOf { state.stepHistory[it] ?: 0 }.toFloat() / ds.size },
                    months.map { it.key.substring(5) }.let { l -> if (l.size > 3) listOf(l.first(), l[l.size / 2], l.last()) else l }, state.user.stepGoal.toFloat(), GreenPrimary)
                Text("Average steps a day, by month", color = TextSubtle, fontSize = 11.sp)
            } else {
                BarChart(dates.map { (state.stepHistory[it] ?: 0).toFloat() },
                    dates.let { d -> if (d.size <= 7) d.map { dayOfWeekName(it).take(1) } else listOf(d.first().substring(5), d[d.size / 2].substring(5), d.last().substring(5)) },
                    state.user.stepGoal.toFloat(), GreenPrimary)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WalkTile("recorded walks", "${stats.walks}", "", Modifier.weight(1f))
            WalkTile("distance", unit.valueText(stats.distanceKm, if (stats.distanceKm < 1.0) 2 else 1), unit.short, Modifier.weight(1f))
            if (!com.holysteps.app.data.TeenMode.isTeen) WalkTile("calories", "%,d".format(stats.kcal), "kcal", Modifier.weight(1f))
        }
        Spacer(Modifier.height(10.dp))

        // Active minutes
        GlassCard(Modifier.fillMaxWidth()) {
            val pct = (weekActive.toFloat() / WEEKLY_ACTIVE_TARGET_MIN).coerceIn(0f, 1f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Active minutes this week", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text("$weekActive / $WEEKLY_ACTIVE_TARGET_MIN", color = GreenText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { pct }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), color = GreenPrimary, trackColor = NeutralOverlay(0.1f))
            Spacer(Modifier.height(6.dp))
            Text("Minutes at a moderate pace or faster (power pace and running count double) from your recorded walks, plus your cardio, HIIT and strength workouts, since Monday." + (if (period != StatPeriod.WEEK) " Walks in this period: ${stats.activeMin} min." else ""), color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            Spacer(Modifier.height(10.dp))
            // The other half of the guidelines: muscle strengthening on 2 or more days a week.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Strength days this week", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text("$weekStrength / $WEEKLY_STRENGTH_TARGET_DAYS", color = GreenText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(progress = { (weekStrength.toFloat() / WEEKLY_STRENGTH_TARGET_DAYS).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)), color = GreenPrimary, trackColor = NeutralOverlay(0.1f))
            Spacer(Modifier.height(6.dp))
            Text("Strength workouts, program days, logged lifts and Form Coach sets. Guidelines suggest working all major muscle groups on 2 or more days a week.", color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
        }

        // Training analytics, free: goals, training log, Fitness & Freshness, best efforts (replacing the old personal
        // bests list), Year in Steps, and the Show pace choice.
        Spacer(Modifier.height(16.dp))
        WalkTrainingStats(viewModel, state, onOpenWalk)

        // Insights
        Spacer(Modifier.height(16.dp))
        Text("Insights", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        if (insights.isEmpty()) {
            Text("Insights appear after a few recorded walks. HolySteps records them for you when you start walking.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
        } else {
            insights.forEachIndexed { i, ins ->
                if (i < 2 || canPlus) {
                    GlassCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            com.holysteps.app.ui.components.EmojiLineIcon(ins.emoji, tint = GoldText, size = 16.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(ins.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }
                        Text(ins.body, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }
            if (insights.size > 2 && !canPlus) {
                Text("${insights.size - 2} more insight${if (insights.size - 2 == 1) "" else "s"} with ${com.holysteps.app.data.Feature.WALK_PLUS.planLabel(com.holysteps.app.data.LocalContentMode.current.isFaith)}", color = GoldPrimary.readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { viewModel.showPaywall(PaywallReason.WALK_PLUS) }.padding(vertical = 4.dp))
            }
        }

        // What the phone noticed
        if (noticed.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            GlassCard(Modifier.fillMaxWidth()) {
                Text("What your phone noticed", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text("Time spent moving, from your phone (last ${period.days.coerceAtMost(30)} days).", color = TextMuted, fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                DetectedKind.entries.forEach { k ->
                    val s = noticed[k] ?: 0
                    if (s >= 60) Row(Modifier.padding(vertical = 3.dp)) {
                        com.holysteps.app.ui.components.EmojiLineIcon(k.emoji, tint = GoldText, size = 16.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(k.label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(formatMinutes(s), color = TextMuted, fontSize = 13.sp)
                    }
                }
            }
        }

        // Recent walks
        Spacer(Modifier.height(16.dp))
        Text("Recent walks", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(8.dp))
        val recent = state.walkRecords.sortedByDescending { it.startMs }.take(12)
        if (recent.isEmpty()) Text("No recorded walks yet. Tap Start a walk, or just start walking: HolySteps can record it for you.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
        recent.forEach { WalkRow(it, unit, onOpenWalk, fitnessFaithOn(state), state.walkShowPace) }
        if (state.walkRecords.isNotEmpty() || state.activityLog.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            TextButton(onClick = { confirmWipe = true }) { Text("Delete all walks and activity history", color = Color(0xFFF87171), fontSize = 13.sp) }
            Text("Walks, routes and the activity log live only on this phone.", color = TextSubtle, fontSize = 11.sp)
        }
        Spacer(Modifier.height(100.dp))
    }

    if (confirmWipe) AlertDialog(
        onDismissRequest = { confirmWipe = false },
        title = { Text("Delete all walks?") },
        text = { Text("Every recorded walk, its map route, and the list of what the phone noticed are removed from this phone. Your daily step totals stay.") },
        confirmButton = { TextButton(onClick = { confirmWipe = false; scope.launch { WalkFiles.deleteAll(ctx) } }) { Text("Delete everything", color = Color(0xFFF87171)) } },
        dismissButton = { TextButton(onClick = { confirmWipe = false }) { Text("Keep") } }
    )
}

@Composable
private fun BestRow(title: String, value: String, r: WalkRecord, onOpen: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onOpen(r.id) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(SimpleDateFormat("MMM d", Locale.US).format(java.util.Date(r.startMs)), color = TextSubtle, fontSize = 11.sp)
        }
        Text(value, color = GreenText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
internal fun WalkRow(r: WalkRecord, unit: DistanceUnit, onOpen: (String) -> Unit, faith: Boolean = true, showPace: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp)).clickable { onOpen(r.id) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(if (r.prayers > 0) (if (faith) "🙏" else "💛") else if (r.venue == WalkVenue.OUTDOOR) "🌳" else "🏠", fontSize = 22.sp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(SimpleDateFormat("EEE, MMM d · h:mm a", Locale.US).format(java.util.Date(r.startMs)), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            val prayers = when {
                r.prayers <= 0 -> ""
                faith -> " · prayed for ${r.prayers} ${if (r.prayers == 1) "place" else "places"}"
                else -> " · ${r.prayers} kind ${if (r.prayers == 1) "wish" else "wishes"}"
            }
            Text("${r.plan.title}${if (r.auto) " · automatic" else ""} · ${formatMinutes(r.activeSec)}$prayers", color = TextMuted, fontSize = 11.sp)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(unit.distanceText(r.distanceKm, 2), color = GreenText, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            // Steps unless the person chose to see pace.
            Text(if (showPace) "${formatPace(r.avgKmh, unit)} ${paceUnitLabel(unit)}" else "%,d steps".format(r.steps), color = TextSubtle, fontSize = 11.sp)
        }
    }
}
