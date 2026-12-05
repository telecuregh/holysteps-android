package com.holysteps.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.AppState
import com.holysteps.app.data.PeriodDays
import com.holysteps.app.data.SeasonDates
import com.holysteps.app.data.pausesPredictions
import com.holysteps.app.data.todayString
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.util.Locale

private val PeriodRose = Color(0xFFF43F5E)
private val MONTHS = listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
private val WEEKDAYS = listOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")   // US: weeks start on Sunday

/** How far back the calendar goes (the cycle history keeps the last 24 periods). */
private const val MONTHS_BACK = 24

/** "Dec 3" (or "3 dic" in Spanish). */
private fun dayLabel(ymd: String): String {
    val m = ymd.substring(5, 7).toInt(); val d = ymd.substring(8, 10).toInt()
    val mon = tr(MONTHS[m - 1].take(3))
    return if (I18n.spanish) "$d $mon" else "$mon $d"
}

/**
 * The period calendar, as Flo and Clue do it: she taps each day she bled (a new period fills in her usual length, never
 * past today, and she can untap any day), picks a flow for a day, and nothing is written until she taps Save. Months go
 * back two years, newest first; future days can't be marked. Periods logged before each day was kept show lighter, as
 * their start plus her usual length, and become real days when she edits one.
 *
 * [premarkToday]: opened from "Log period" while she isn't on her period, so today (and the days the prefill gives)
 * is marked for her, unsaved, when it would start a new period.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PeriodDaysEditor(
    state: AppState,
    premarkToday: Boolean,
    onSave: (days: Map<String, String>, convertedLegacy: Set<String>) -> Unit,
    onClose: () -> Unit,
) {
    val today = remember { todayString() }
    val periodLength = state.user.periodLength.coerceIn(PeriodDays.MIN_LENGTH, PeriodDays.MAX_LENGTH)
    val legacy = state.legacyPeriodStarts
    val saved = remember(state.periodDays) { PeriodDays.Draft(PeriodDays.clean(state.periodDays)) }

    // The draft survives a rotation: days as PERIOD_DAYS text, converted legacy starts joined with "|".
    var daysRaw by rememberSaveable {
        val base = saved
        val legacyNear = legacy.any { SeasonDates.daysBetween(it, today) in 0 until com.holysteps.app.data.CycleSigns.SAME_PERIOD_DAYS }
        val start = if (premarkToday && today !in base.days && !legacyNear && PeriodDays.startsNewPeriod(base.days, today))
            PeriodDays.tap(base, legacy, today, PeriodDays.MEDIUM, periodLength, today) else base
        mutableStateOf(PeriodDays.serialize(start.days) + "#" + start.converted.joinToString("|"))
    }
    val draft = remember(daysRaw) {
        val (d, c) = daysRaw.split("#", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        PeriodDays.Draft(PeriodDays.parse(d), c.split("|").filter { it.isNotBlank() }.toSet())
    }
    fun update(d: PeriodDays.Draft) { daysRaw = PeriodDays.serialize(d.days) + "#" + d.converted.joinToString("|") }

    var monthOffset by rememberSaveable { mutableIntStateOf(0) }    // 0 = this month
    var selected by rememberSaveable { mutableStateOf(if (today in draft.days && today !in saved.days) today else "") }
    var askLeave by remember { mutableStateOf(false) }
    val dirty = draft.days != saved.days || draft.converted.isNotEmpty()
    fun leave() { if (dirty) askLeave = true else onClose() }
    fun save() { if (dirty) onSave(draft.days, draft.converted); onClose() }

    // Lighter days: periods logged before each day was kept (start + her usual length), until she edits one.
    val shownLegacy = remember(draft, legacy, periodLength) {
        val all = (legacy + PeriodDays.periods(draft.days).map { it.start }).distinct()
        legacy.filter { it !in draft.converted }
            .flatMap { PeriodDays.legacyDays(it, periodLength, today, all) }
            .filter { it !in draft.days }.toSet()
    }
    // The next period as predicted from what's saved (dashed).
    val predicted = remember(state.cyclePrediction, periodLength, state.user.cycleGoal) {
        val next = state.cyclePrediction?.nextPeriodDate
        if (next == null || !PeriodDays.validDate(next) || state.user.cycleGoal.pausesPredictions) emptySet()
        else (0 until periodLength).map { SeasonDates.plusDays(next, it) }.toSet()
    }

    Dialog(onDismissRequest = { leave() }, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(Modifier.fillMaxSize().background(BgDark)) {
            // ── Title ──
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { leave() }) { Icon(Icons.Filled.Close, contentDescription = tr("Close"), tint = TextPrimary) }
                Text("Period days", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
                Text("Tap the days you had your period, and tap again to unmark one. A new period fills in your usual length; untap any day that's wrong.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(14.dp))

                // ── Month ──
                val ty = today.substring(0, 4).toInt(); val tm = today.substring(5, 7).toInt()
                val index = ty * 12 + (tm - 1) - monthOffset
                val year = index / 12; val month = index % 12 + 1
                val first = String.format(Locale.US, "%04d-%02d-01", year, month)
                val nextFirst = String.format(Locale.US, "%04d-%02d-01", (index + 1) / 12, (index + 1) % 12 + 1)
                val daysInMonth = SeasonDates.daysBetween(first, nextFirst)
                val lead = Math.floorMod(SeasonDates.epochDay(first) + 4, 7L).toInt()   // 1970-01-01 was a Thursday; Sunday = 0
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { if (monthOffset < MONTHS_BACK) monthOffset++ }, enabled = monthOffset < MONTHS_BACK) {
                        Icon(Icons.Filled.ChevronLeft, contentDescription = tr("Previous month"),
                            tint = if (monthOffset < MONTHS_BACK) TextPrimary else TextSubtle.copy(alpha = 0.4f))
                    }
                    Text(tr(MONTHS[month - 1]) + " " + year, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    IconButton(onClick = { if (monthOffset > 0) monthOffset-- }, enabled = monthOffset > 0) {
                        Icon(Icons.Filled.ChevronRight, contentDescription = tr("Next month"),
                            tint = if (monthOffset > 0) TextPrimary else TextSubtle.copy(alpha = 0.4f))
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    WEEKDAYS.forEach { Text(it, color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                }
                // Swipe right for the month before, left for the month after (no slide animation: it simply changes).
                Column(Modifier.fillMaxWidth().pointerInput(monthOffset) {
                    var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { dx = 0f },
                        onDragEnd = {
                            if (dx > 120f && monthOffset < MONTHS_BACK) monthOffset++
                            else if (dx < -120f && monthOffset > 0) monthOffset--
                        },
                        onHorizontalDrag = { _, amount -> dx += amount }
                    )
                }) {
                    // Always six weeks, so the screen doesn't jump from month to month.
                    for (week in 0 until 6) {
                        Row(Modifier.fillMaxWidth()) {
                            for (col in 0 until 7) {
                                val n = week * 7 + col - lead + 1
                                Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                                    if (n in 1..daysInMonth) {
                                        val d = SeasonDates.plusDays(first, n - 1)
                                        DayCell(
                                            day = n, flow = draft.days[d], legacy = d in shownLegacy, predicted = d in predicted,
                                            today = d == today, future = d > today, selected = d == selected,
                                            label = tr(MONTHS[month - 1]) + " " + n,
                                            onTap = {
                                                val t = PeriodDays.tap(draft, legacy, d, PeriodDays.MEDIUM, periodLength, today)
                                                update(t)
                                                selected = if (d in t.days) d else ""
                                            },
                                            // Press and hold: choose a marked day's flow (a lighter day becomes real days first).
                                            onHold = {
                                                val t = if (d in shownLegacy) PeriodDays.convertNear(draft, legacy, d, periodLength, today) else draft
                                                if (t !== draft) update(t)
                                                if (d in t.days) selected = d
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Legend(hasLegacy = shownLegacy.isNotEmpty(), hasPredicted = predicted.isNotEmpty())
                if (shownLegacy.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Lighter days are periods you logged before each day was kept. Tap one to edit that period.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }

                // ── Flow for the selected day ──
                Spacer(Modifier.height(16.dp))
                val selFlow = draft.days[selected]
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(SolidSurface).padding(14.dp)) {
                    if (selFlow == null) {
                        Text("Mark a day to set its flow", color = TextMuted, fontSize = 13.sp)
                        Text("Press and hold a marked day to change its flow.", color = TextSubtle, fontSize = 12.sp)
                    } else {
                        Text("Flow on ${dayLabel(selected)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PeriodDays.FLOWS.forEach { f ->
                                val on = f == selFlow
                                Box(
                                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                        .background(if (on) PeriodRose.copy(alpha = 0.85f) else NeutralOverlay(0.05f))
                                        .border(1.dp, if (on) PeriodRose else HarmonyGoldEdge.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                        .clickable { update(PeriodDays.setFlow(draft, selected, f)) }
                                        .semantics { role = Role.RadioButton }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) { Text(PeriodDays.label(f), color = if (on) Color.White else TextSecondary, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Spotting doesn't count as a period.", color = TextSubtle, fontSize = 11.sp)
                        PeriodDays.periods(draft.days).firstOrNull { selected >= it.start && selected <= it.lastDay }?.let { p ->
                            Text("This period: ${p.lengthDays} days", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            // ── Cancel / Save ──
            Row(Modifier.fillMaxWidth().background(SolidSurface).padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = { leave() }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp)) {
                    Text("Cancel", color = TextPrimary)
                }
                Button(
                    onClick = { save() }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                ) { Text("Save", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
            }
        }

        if (askLeave) AlertDialog(
            onDismissRequest = { askLeave = false }, containerColor = SolidSurface,
            title = { Text("Save your changes?", color = TextPrimary) },
            text = { Text("Your changes to your period days aren't saved yet.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { askLeave = false; save() }) { Text("Save", color = HarmonyAccent, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { askLeave = false; onClose() }) { Text("Discard", color = TextMuted) } }
        )
    }
}

/** One day: filled rose for a logged day (deeper for heavier flow), a dot for spotting, lighter for a period logged
 *  earlier, a dashed outline for the predicted period, a ring for today. Future days are shown but can't be tapped. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    day: Int, flow: String?, legacy: Boolean, predicted: Boolean, today: Boolean, future: Boolean, selected: Boolean,
    label: String, onTap: () -> Unit, onHold: () -> Unit,
) {
    val fill = when (flow) {
        PeriodDays.HEAVY -> PeriodRose
        PeriodDays.MEDIUM -> PeriodRose.copy(alpha = 0.8f)
        PeriodDays.LIGHT -> PeriodRose.copy(alpha = 0.5f)
        else -> if (legacy) PeriodRose.copy(alpha = 0.22f) else Color.Transparent
    }
    val ring = when { selected -> TextPrimary; today -> HarmonyGoldEdge; else -> Color.Transparent }
    val dashed = predicted && flow == null && !legacy
    val numberColor = when {
        future -> TextSubtle.copy(alpha = 0.45f)
        flow == PeriodDays.HEAVY || flow == PeriodDays.MEDIUM -> Color.White
        else -> TextPrimary
    }
    val desc = buildString {
        append(label)
        if (flow != null) append(", ").append(tr(PeriodDays.label(flow)))
        else if (legacy) append(", ").append(tr("Logged earlier"))
        else if (predicted) append(", ").append(tr("Predicted"))
        if (today) append(", ").append(tr("Today"))
    }
    Box(
        // The whole cell takes the tap (a bigger target than the circle drawn in it).
        Modifier.fillMaxSize().clip(CircleShape)
            .then(if (future) Modifier else Modifier.combinedClickable(onClick = onTap, onLongClick = onHold))
            .semantics { contentDescription = desc; if (!future) role = Role.Checkbox }
            .padding(2.dp)
            .border(2.dp, ring, CircleShape)
            .padding(3.dp)
            .clip(CircleShape)
            .background(fill)
            .drawBehind {
                if (dashed) drawCircle(PeriodRose, radius = size.minDimension / 2 - 1.dp.toPx(),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))))
                if (flow == PeriodDays.SPOTTING) {
                    drawCircle(PeriodRose, radius = size.minDimension / 2 - 1.dp.toPx(), style = Stroke(width = 1.dp.toPx()))
                    drawCircle(PeriodRose, radius = 2.5.dp.toPx(), center = Offset(size.width / 2, size.height - 6.dp.toPx()))
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text("$day", color = numberColor, fontSize = 14.sp, fontWeight = if (today || flow != null) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun Legend(hasLegacy: Boolean, hasPredicted: Boolean) {
    @Composable
    fun Item(text: String, swatch: @Composable () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 14.dp, bottom = 4.dp)) {
            swatch(); Spacer(Modifier.width(6.dp)); Text(text, color = TextMuted, fontSize = 11.sp)
        }
    }
    FlowRowCompat {
        Item("Period") { Box(Modifier.size(12.dp).clip(CircleShape).background(PeriodRose.copy(alpha = 0.8f))) }
        Item("Spotting") { Box(Modifier.size(12.dp).clip(CircleShape).border(1.dp, PeriodRose, CircleShape)) }
        if (hasLegacy) Item("Logged earlier") { Box(Modifier.size(12.dp).clip(CircleShape).background(PeriodRose.copy(alpha = 0.22f))) }
        if (hasPredicted) Item("Predicted") {
            Box(Modifier.size(12.dp).drawBehind {
                drawCircle(PeriodRose, radius = size.minDimension / 2 - 0.5.dp.toPx(),
                    style = Stroke(width = 1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))))
            })
        }
        Item("Today") { Box(Modifier.size(12.dp).border(2.dp, HarmonyGoldEdge, CircleShape)) }
    }
}

/** A simple wrapping row for the legend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth()) { content() }
}
