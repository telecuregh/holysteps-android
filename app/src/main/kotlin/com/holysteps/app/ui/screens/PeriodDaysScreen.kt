package com.holysteps.app.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WaterDrop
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.outlined.WaterDrop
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
/** Sunday first, the way US calendars are laid out; one letter each, in the app's language. */
private fun weekdayLetters(): List<String> =
    if (I18n.spanish) listOf("D", "L", "M", "M", "J", "V", "S") else listOf("S", "M", "T", "W", "T", "F", "S")

/** The chooser's words: "Light" or "Heavy" alone mean other things elsewhere in the app's Spanish. */
private val FLOW_LABELS = mapOf(
    PeriodDays.SPOTTING to "Spotting", PeriodDays.LIGHT to "Light flow", PeriodDays.MEDIUM to "Medium flow",
    PeriodDays.HEAVY to "Heavy flow", PeriodDays.VERY_HEAVY to "Very heavy flow",
)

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
    onSave: (days: Map<String, String>, convertedLegacy: Set<String>, newStarts: Set<String>) -> Unit,
    onClose: () -> Unit,
) {
    val today = remember { todayString() }
    val periodLength = state.user.periodLength.coerceIn(PeriodDays.MIN_LENGTH, PeriodDays.MAX_LENGTH)
    val legacy = state.legacyPeriodStarts
    val saved = remember(state.periodDays, state.confirmedPeriodStarts) {
        PeriodDays.Draft(PeriodDays.clean(state.periodDays), newStarts = state.confirmedPeriodStarts)
    }
    // Opened from "Log period" when today falls a few days after a period already logged: ask before marking it.
    val openAsk = remember {
        if (!premarkToday || today in saved.days) null
        else PeriodDays.foldsInto(saved.days, legacy, saved.newStarts,
            PeriodDays.shownLegacy(legacy, saved.days, saved.newStarts, periodLength, today).keys, today)
    }

    // The draft survives a rotation: days as PERIOD_DAYS text, then converted (or removed) legacy starts, then the
    // confirmed new starts, each joined with "|".
    var daysRaw by rememberSaveable {
        val base = saved
        val legacyNear = legacy.any { SeasonDates.daysBetween(it, today) in 0 until com.holysteps.app.data.CycleSigns.SAME_PERIOD_DAYS }
        val start = if (premarkToday && openAsk == null && today !in base.days && !legacyNear && PeriodDays.startsNewPeriod(base.days, today))
            PeriodDays.tap(base, legacy, today, PeriodDays.MEDIUM, periodLength, today) else base
        mutableStateOf(encode(start))
    }
    val draft = remember(daysRaw) { decode(daysRaw) }
    // Tapping the same day again right after puts back exactly what was there (the days a new period filled in too),
    // as PeriodDays.retap does; any other change starts afresh.
    var lastTap by rememberSaveable { mutableStateOf("") }
    var beforeTap by rememberSaveable { mutableStateOf("") }
    fun update(d: PeriodDays.Draft) { daysRaw = encode(d); lastTap = ""; beforeTap = "" }
    fun tapped(day: String, change: (PeriodDays.Draft) -> PeriodDays.Draft): PeriodDays.Draft {
        val e = PeriodDays.retap(PeriodDays.Edit(draft, lastTap.ifBlank { null }, beforeTap.takeIf { it.isNotBlank() }?.let { decode(it) }), day, change)
        daysRaw = encode(e.draft)
        lastTap = e.lastDay ?: ""; beforeTap = e.before?.let { encode(it) } ?: ""
        return e.draft
    }
    // "Is this a new period?" for a day (and the period it would join); "Remove this period?" for a lighter one.
    var ask by remember { mutableStateOf(openAsk?.let { today to it }) }
    var removeAsk by remember { mutableStateOf<String?>(null) }

    var selected by rememberSaveable { mutableStateOf(if (today in draft.days && today !in saved.days) today else "") }
    var askLeave by remember { mutableStateOf(false) }
    val dirty = draft.days != saved.days || draft.converted.isNotEmpty() || draft.newStarts != saved.newStarts
    fun leave() { if (dirty) askLeave = true else onClose() }
    fun save() { if (dirty) onSave(draft.days, draft.converted, draft.newStarts); onClose() }

    // Lighter days: periods logged before each day was kept (start + her usual length), until she edits one.
    val shownLegacyStarts = remember(draft, legacy, periodLength) {
        PeriodDays.shownLegacy(legacy.filter { it !in draft.converted }, draft.days, draft.newStarts, periodLength, today)
    }
    val shownLegacy = shownLegacyStarts.keys
    // The next period as predicted from what's saved (dashed).
    val predicted = remember(state.cyclePrediction, periodLength, state.user.cycleGoal) {
        val next = state.cyclePrediction?.nextPeriodDate
        if (next == null || !PeriodDays.validDate(next) || state.user.cycleGoal.pausesPredictions) emptySet()
        else (0 until periodLength).map { SeasonDates.plusDays(next, it) }.toSet()
    }

    Dialog(onDismissRequest = { leave() }, properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        // A dialog sits in its own window: the glass themes' background is see-through (BgDark is transparent), so
        // the screen gets a solid color of its own and nothing behind it shows through.
        val screenBg = (if (BgDark.alpha < 1f) SolidSurface else BgDark).copy(alpha = 1f)
        // A tap on a day: marks or unmarks it (asking first when it may be a new period), and selects it for the flow.
        fun dayTapped(d: String, flow: String = PeriodDays.MEDIUM) {
            if (d > today) return
            selected = d
            val fold = if (d in draft.days || d == lastTap) null
                else PeriodDays.foldsInto(draft.days, legacy.filter { it !in draft.converted }, draft.newStarts, shownLegacy, d)
            if (fold != null) ask = d to fold
            else tapped(d) { PeriodDays.tap(it, legacy.filter { l -> l !in it.converted }, d, flow, periodLength, today) }
        }
        val sel = selected.ifBlank { today }
        Column(Modifier.fillMaxSize().background(screenBg)) {
            // ── Title ──
            Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 20.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { leave() }) { Icon(Icons.Filled.Close, contentDescription = tr("Close"), tint = TextPrimary) }
                Text("Period days", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            // ── Header (stays put): what to do, the key, and the weekdays ──
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp, bottom = 8.dp)) {
                Text("Tap each day you bled. Nothing is saved until you tap Save.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                if (shownLegacy.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text("Lighter days are periods you logged earlier by their first day. Tap one to mark that period day by day.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
                Spacer(Modifier.height(10.dp))
                Legend(hasLegacy = shownLegacy.isNotEmpty(), hasPredicted = predicted.isNotEmpty())
                Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    weekdayLetters().forEach {
                        Text(it, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                    }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(HarmonyGoldEdge.copy(alpha = 0.2f)))

            // ── Months: this month at the top, back two years ──
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(top = 12.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(22.dp)) {
                val ty = today.substring(0, 4).toInt(); val tm = today.substring(5, 7).toInt()
                for (back in 0..MONTHS_BACK) {
                    val index = ty * 12 + (tm - 1) - back
                    val year = index / 12; val month = index % 12 + 1
                    val first = String.format(Locale.US, "%04d-%02d-01", year, month)
                    val nextFirst = String.format(Locale.US, "%04d-%02d-01", (index + 1) / 12, (index + 1) % 12 + 1)
                    val daysInMonth = SeasonDates.daysBetween(first, nextFirst)
                    val lead = Math.floorMod(SeasonDates.epochDay(first) + 4, 7L).toInt()   // 1970-01-01 was a Thursday; Sunday = 0
                    val weeks = (lead + daysInMonth + 6) / 7
                    Column(Modifier.fillMaxWidth()) {
                        Text(tr(MONTHS[month - 1]) + " " + year, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.semantics { heading() })
                        Spacer(Modifier.height(8.dp))
                        for (week in 0 until weeks) {
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                for (col in 0 until 7) {
                                    val n = week * 7 + col - lead + 1
                                    Box(Modifier.weight(1f).height(44.dp), contentAlignment = Alignment.Center) {
                                        if (n in 1..daysInMonth) {
                                            val d = SeasonDates.plusDays(first, n - 1)
                                            DayCell(
                                                day = n, flow = draft.days[d], legacy = d in shownLegacy, predicted = d in predicted,
                                                today = d == today, future = d > today, selected = d == sel,
                                                label = tr(MONTHS[month - 1]) + " " + n,
                                                onTap = { dayTapped(d) },
                                                // Press and hold a lighter day (logged earlier) to remove that period.
                                                onHold = {
                                                    val legacyStart = shownLegacyStarts[d]
                                                    if (legacyStart != null) removeAsk = legacyStart else selected = d
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── Flow for the chosen day, then Cancel / Save (above the phone's own navigation bar) ──
            val selFlow = draft.days[sel]
            Box(Modifier.fillMaxWidth().height(1.dp).background(HarmonyGoldEdge.copy(alpha = 0.2f)))
            Column(Modifier.fillMaxWidth().background(SolidSurface).navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)) {
                Text("Flow on ${dayLabel(sel)}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PeriodDays.FLOWS.forEach { f ->
                        val on = f == selFlow
                        Column(
                            Modifier.weight(1f).heightIn(min = 50.dp).clip(RoundedCornerShape(12.dp))
                                .background(if (on) HarmonyGoldButton.copy(alpha = 0.22f) else NeutralOverlay(0.05f))
                                .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
                                .clickable(enabled = sel <= today) {
                                    if (sel in draft.days) update(PeriodDays.setFlow(draft, sel, f)) else dayTapped(sel, f)
                                }
                                .semantics { role = Role.RadioButton; this.selected = on }
                                .padding(vertical = 6.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            FlowDrops(f)
                            Spacer(Modifier.height(3.dp))
                            Text(FLOW_LABELS[f] ?: PeriodDays.label(f), color = if (on) TextPrimary else TextSecondary, fontSize = 11.sp,
                                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center,
                                lineHeight = 13.sp, maxLines = 2)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                when (selFlow) {
                    null -> Text("Not marked. Pick a flow to mark it.", color = TextMuted, fontSize = 11.sp)
                    PeriodDays.SPOTTING -> Text("Spotting isn't counted as a period day.", color = TextMuted, fontSize = 11.sp)
                    else -> PeriodDays.periods(draft.days).firstOrNull { sel >= it.start && sel <= it.lastDay }?.let { p ->
                        Text("This period: ${p.lengthDays} days", color = TextMuted, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { leave() }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(50),
                        border = androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.55f))) {
                        Text("Cancel", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { save() }, modifier = Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) { Text("Save", color = HarmonyOnGold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }

        ask?.let { (d, fold) ->
            AlertDialog(
                onDismissRequest = { ask = null }, containerColor = SolidSurface,
                title = { Text("Is this a new period?", color = TextPrimary) },
                text = { Text("It's ${fold.gap} days after the period that started ${dayLabel(fold.start)}.", color = TextSecondary) },
                confirmButton = { TextButton(onClick = {
                    ask = null
                    tapped(d) { PeriodDays.tapNewPeriod(it, d, PeriodDays.MEDIUM, periodLength, today) }; selected = d
                }) { Text("Yes, a new period", color = HarmonyAccent, fontWeight = FontWeight.Bold) } },
                dismissButton = { TextButton(onClick = {
                    ask = null
                    val t = tapped(d) { PeriodDays.tap(it, legacy.filter { l -> l !in it.converted }, d, PeriodDays.MEDIUM, periodLength, today) }
                    selected = if (d in t.days) d else ""
                }) { Text("No, day ${fold.gap + 1} of that one", color = TextMuted) } }
            )
        }
        removeAsk?.let { start ->
            AlertDialog(
                onDismissRequest = { removeAsk = null }, containerColor = SolidSurface,
                title = { Text("Remove this period?", color = TextPrimary) },
                text = { Text("It was logged as starting ${dayLabel(start)}. Removing it takes it out of your history and predictions.", color = TextSecondary) },
                confirmButton = { TextButton(onClick = { removeAsk = null; update(PeriodDays.removeLegacy(draft, start)) }) {
                    Text("Remove this period", color = HarmonyAccent, fontWeight = FontWeight.Bold) } },
                dismissButton = { TextButton(onClick = { removeAsk = null }) { Text("Keep", color = TextMuted) } }
            )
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

/** One day: filled rose for a period day, a small dot under the number for spotting, lighter rose for a period logged
 *  earlier, a dashed outline for the predicted period, a fine ring for today and a gold ring for the chosen day. Future
 *  days are shown but can't be tapped. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayCell(
    day: Int, flow: String?, legacy: Boolean, predicted: Boolean, today: Boolean, future: Boolean, selected: Boolean,
    label: String, onTap: () -> Unit, onHold: () -> Unit,
) {
    val bleeding = flow != null && flow != PeriodDays.SPOTTING
    val spotting = flow == PeriodDays.SPOTTING
    val earlier = flow == null && legacy
    val dashed = flow == null && !legacy && predicted
    val ringColor = when { selected -> HarmonyGoldEdge; today -> TextPrimary.copy(alpha = 0.75f); else -> Color.Transparent }
    val ringWidth = if (selected) 2.dp else 1.5.dp
    val desc = buildString {
        append(label)
        if (bleeding) append(", ").append(tr(FLOW_LABELS[flow] ?: "Period"))
        else if (spotting) append(", ").append(tr("Spotting"))
        else if (earlier) append(", ").append(tr("Logged earlier"))
        else if (predicted) append(", ").append(tr("Predicted"))
        if (today) append(", ").append(tr("Today"))
    }
    Box(
        // The whole cell takes the tap (a bigger target than the circle drawn in it).
        Modifier.fillMaxSize()
            .then(if (future) Modifier else Modifier.combinedClickable(onClick = onTap, onLongClick = onHold))
            .semantics { contentDescription = desc; if (!future) role = Role.Button; this.selected = selected }
            .drawBehind {
                val c = Offset(size.width / 2f, size.height / 2f)
                val inner = 17.dp.toPx()
                when {
                    bleeding -> drawCircle(PeriodRose, inner, c)
                    earlier -> drawCircle(PeriodRose.copy(alpha = 0.3f), inner, c)
                    dashed -> drawCircle(PeriodRose.copy(alpha = 0.85f), inner - 0.75.dp.toPx(), c,
                        style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
                }
                if (ringColor != Color.Transparent) drawCircle(ringColor, 20.5.dp.toPx() - ringWidth.toPx() / 2f, c, style = Stroke(width = ringWidth.toPx()))
            },
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$day", fontSize = 14.sp, fontWeight = if (today) FontWeight.Bold else FontWeight.Normal,
                color = when { bleeding -> Color.White; future -> TextMuted.copy(alpha = 0.45f); else -> TextPrimary })
            if (spotting) Box(Modifier.padding(top = 1.dp).size(5.dp).clip(CircleShape).background(PeriodRose))
        }
    }
}

/** One outlined drop for spotting, then one, two, three and four drops as the flow gets heavier. */
@Composable
private fun FlowDrops(flow: String) {
    val n = PeriodDays.FLOWS.indexOf(flow).coerceAtLeast(1)
    Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(n) {
            Icon(if (flow == PeriodDays.SPOTTING) Icons.Outlined.WaterDrop else Icons.Filled.WaterDrop, contentDescription = null,
                tint = PeriodRose, modifier = Modifier.size(11.dp))
        }
    }
}

@Composable
private fun Legend(hasLegacy: Boolean, hasPredicted: Boolean) {
    @Composable
    fun Item(text: String, swatch: @Composable () -> Unit) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 14.dp, bottom = 6.dp)) {
            Box(Modifier.size(14.dp), contentAlignment = Alignment.Center) { swatch() }
            Spacer(Modifier.width(6.dp)); Text(text, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
        }
    }
    FlowRowCompat {
        Item("Period") { Box(Modifier.fillMaxSize().clip(CircleShape).background(PeriodRose)) }
        Item("Spotting") {
            Box(Modifier.fillMaxSize().border(1.dp, TextMuted.copy(alpha = 0.4f), CircleShape), contentAlignment = Alignment.Center) {
                Box(Modifier.size(5.dp).clip(CircleShape).background(PeriodRose))
            }
        }
        if (hasLegacy) Item("Logged earlier") { Box(Modifier.fillMaxSize().clip(CircleShape).background(PeriodRose.copy(alpha = 0.3f))) }
        if (hasPredicted) Item("Predicted") {
            Box(Modifier.fillMaxSize().drawBehind {
                drawCircle(PeriodRose.copy(alpha = 0.85f), radius = size.minDimension / 2 - 0.75.dp.toPx(),
                    style = Stroke(width = 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))))
            })
        }
        Item("Today") { Box(Modifier.fillMaxSize().border(1.5.dp, TextPrimary.copy(alpha = 0.75f), CircleShape)) }
    }
}

/** A simple wrapping row for the legend. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRowCompat(content: @Composable () -> Unit) {
    FlowRow(Modifier.fillMaxWidth()) { content() }
}

/** The draft as one saveable line: days, then converted (or removed) legacy starts, then confirmed new starts. */
private fun encode(d: PeriodDays.Draft): String =
    PeriodDays.serialize(d.days) + "#" + d.converted.joinToString("|") + "#" + d.newStarts.joinToString("|")

private fun decode(raw: String): PeriodDays.Draft {
    val f = raw.split("#")
    fun set(i: Int) = f.getOrElse(i) { "" }.split("|").filter { it.isNotBlank() }.toSet()
    return PeriodDays.Draft(PeriodDays.parse(f.getOrElse(0) { "" }), set(1), set(2))
}
