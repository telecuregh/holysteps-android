package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.util.Date
import java.util.Locale

@Composable
private fun Pill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
            .border(1.dp, if (selected) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) TextPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

private fun clock(ms: Long) = SimpleDateFormat("h:mm a", Locale.US).format(Date(ms))
private fun clockMin(m: Int): String = java.time.LocalTime.of(m / 60, m % 60).format(java.time.format.DateTimeFormatter.ofPattern("h:mm a", Locale.US))

/** Products in use, change/empty reminders, and the CDC heavy-bleeding check. Shown during a period. */
@Composable
fun PeriodProductsCard(periodDay: Int, flowToday: String) {
    val ctx = LocalContext.current
    PeriodCare.version.collectAsState().value
    val products = PeriodCare.products(ctx)
    val today = PeriodCare.todayChanges(ctx)
    var fillFor by remember { mutableStateOf<String?>(null) }
    var showHow by remember { mutableStateOf(false) }

    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("What are you using today?", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Pick all that apply — a pad as backup with a cup or tampon is fine.", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PeriodProduct.ALL.forEach { p ->
                Pill("${PeriodProduct.emoji(p)} ${PeriodProduct.label(p)}", p in products) {
                    var next = if (p in products) products - p else products + p
                    // A tampon can't be worn with a cup or disc; picking one swaps out the others.
                    if (p == PeriodProduct.TAMPON && p in next) next = next - PeriodProduct.CUP - PeriodProduct.DISC
                    if (PeriodProduct.collects(p) && p in next) next = next - PeriodProduct.TAMPON - (if (p == PeriodProduct.CUP) PeriodProduct.DISC else PeriodProduct.CUP)
                    PeriodCare.setProducts(ctx, next)
                }
            }
        }
        products.sortedBy { PeriodProduct.ALL.indexOf(it) }.forEach { p ->
            Spacer(Modifier.height(10.dp))
            val count = today.count { it.product == p }
            val due = PeriodCare.nextDueMs(ctx, p)
            val mins = PeriodCare.minutes(ctx, p)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${PeriodProduct.emoji(p)} ${PeriodProduct.label(p)} · ${PeriodProduct.verb(p).lowercase()} $count× today", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        when {
                            due == null -> "Tap when you put a fresh one in"
                            due < System.currentTimeMillis() -> "⏰ Due now — it's been over ${mins / 60} h"
                            else -> "Next reminder ${clock(due)}"
                        },
                        color = if (due != null && due < System.currentTimeMillis()) Color(0xFFF43F5E) else TextMuted, fontSize = 11.sp
                    )
                }
                Pill(if (PeriodProduct.collects(p)) "Emptied" else "Changed", false) {
                    if (PeriodProduct.collects(p)) fillFor = p else PeriodCare.logChange(ctx, p)
                }
            }
            if (fillFor == p) {
                Spacer(Modifier.height(6.dp))
                Text("How full was it?", color = TextMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("¼", "½", "¾", "Full").forEach { f -> Pill(f, false, Modifier.weight(1f)) { PeriodCare.logChange(ctx, p, f); fillFor = null } }
                }
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Remind every", color = TextMuted, fontSize = 11.sp)
                PeriodProduct.CHOICES.filter { it * 60 <= PeriodProduct.maxMinutes(p) }.forEach { h ->
                    Pill("${h}h", mins == h * 60) { PeriodCare.setMinutes(ctx, p, h * 60) }
                }
            }
            if (p == PeriodProduct.TAMPON) Text("Use the lowest absorbency you need. Never more than 8 hours — toxic shock risk.", color = TextMuted, fontSize = 11.sp)
            if (PeriodProduct.collects(p)) Text("Empty at least every 12 hours. Wash hands before and after; rinse and reinsert.", color = TextMuted, fontSize = 11.sp)
        }
        if (today.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("Undo last", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { PeriodCare.undoLast(ctx) })
        }

        // Heavy-bleeding check (CDC)
        Spacer(Modifier.height(12.dp))
        Text("Any of these today?", color = TextMuted, fontSize = 11.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("clots" to "Clots ≥ a quarter", "double" to "Doubling up", "night" to "Changed overnight").forEach { (k, l) ->
                val on = PeriodCare.flag(ctx, k)
                Pill(l, on) { PeriodCare.flag(ctx, k, !on) }
            }
        }
        val signs = HeavyFlowLogic.signs(PeriodCare.changes(ctx), PeriodCare.flag(ctx, "clots"), PeriodCare.flag(ctx, "double"), PeriodCare.flag(ctx, "night"), periodDay)
        if (signs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            InsightBubble(
                text = "These can be signs of heavy menstrual bleeding: " + signs.joinToString("; ") { com.holysteps.app.i18n.tr(it) } +
                    ". It's common and treatable — call your doctor. Dizzy, faint, short of breath, or chest pain? Get emergency care now.",
                accentColor = Color(0xFFF43F5E)
            )
        } else if (flowToday == "Heavy" || flowToday == "Very heavy") {
            Spacer(Modifier.height(8.dp))
            InsightBubble(text = "Heavy today. If you soak a pad or tampon every hour for several hours, or bleed over 7 days, tell your doctor.", accentColor = Color(0xFFF43F5E))
        }

        Spacer(Modifier.height(10.dp))
        if (PeriodCare.remindersOn(ctx) && PeriodCare.products(ctx).isNotEmpty()) { com.holysteps.app.ui.components.ReminderPermissionBanner(Modifier, channelId = com.holysteps.app.data.ReminderChannels.CYCLE_CARE, needExact = true); Spacer(Modifier.height(6.dp)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(if (PeriodCare.remindersOn(ctx)) "🔔 Change reminders on" else "🔕 Change reminders off", color = TextMuted, fontSize = 11.sp,
                modifier = Modifier.weight(1f).clickable { PeriodCare.setRemindersOn(ctx, !PeriodCare.remindersOn(ctx)) })
            Text(if (showHow) "Hide guide" else "How each one works", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { showHow = !showHow })
        }
        if (showHow) {
            Spacer(Modifier.height(6.dp))
            listOf(
                "🩹 Pad — sticks inside underwear. Change every 4–8 hours or when full. Good alone, overnight, or as backup.",
                "🌸 Tampon — goes inside and absorbs. Lowest absorbency you need, change every 4–8 hours, never over 8.",
                "🍷 Cup — folds, sits low in the vaginal canal and collects. Empty every 8–12 hours. Reusable for years.",
                "💿 Disc — sits higher, tucked behind the pubic bone. Empty every 8–12 hours. Can be worn during sex.",
                "🩲 Period underwear — absorbent layer built in. Change when full; rinse cold, then wash.",
                "Together: pad or period underwear + tampon, cup, or disc is fine as backup. Never a tampon with a cup or disc.",
            ).forEach { Text(it, color = TextSecondary, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        }
    }
    Spacer(Modifier.height(10.dp))
}

/** Daily pill, patch/ring weeks, shot every 13 weeks, IUD/implant replacement — with CDC missed-dose help. */
@Composable
fun BirthControlCard() {
    val ctx = LocalContext.current
    BirthControl.version.collectAsState().value
    val m = BirthControl.method(ctx)
    var editing by remember { mutableStateOf(false) }
    val todayE = LocalDate.now().toEpochDay()
    val start = BirthControl.start(ctx)

    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("💊 Birth control", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (editing) "Done" else if (m == BcMethod.NONE) "Set up" else "Edit", color = HarmonyGoldEdge, fontSize = 12.sp, modifier = Modifier.clickable { editing = !editing })
        }
        if (m == BcMethod.NONE && !editing) {
            Text("Reminders for the pill, patch, ring, shot, IUD, or implant — private, free, on your phone only.", color = TextMuted, fontSize = 11.sp)
        }
        if (editing) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                BcMethod.values().forEach { b -> Pill(if (b == BcMethod.NONE) "None" else b.label, m == b) {
                    BirthControl.set(ctx, m = b, start = if (start <= 0L && b != BcMethod.NONE) todayE else null, years = when (b) { BcMethod.IMPLANT -> 5; BcMethod.IUD -> 8; BcMethod.COPPER_IUD -> 10; else -> null })
                } }
            }
            if (m != BcMethod.NONE) {
                Spacer(Modifier.height(8.dp))
                val startLabel = when (m) {
                    BcMethod.COMBINED, BcMethod.DROSP -> "Pack started"; BcMethod.MINIPILL -> "Started"
                    BcMethod.PATCH -> "First patch of this cycle"; BcMethod.RING -> "Ring inserted"
                    BcMethod.SHOT -> "Last shot"; else -> "Placed on"
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("$startLabel: ${LocalDate.ofEpochDay(if (start > 0) start else todayE).let { "${it.monthValue}/${it.dayOfMonth}/${it.year}" }}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Pill("−1 day", false) { BirthControl.set(ctx, start = (if (start > 0) start else todayE) - 1) }
                    Pill("+1 day", false) { BirthControl.set(ctx, start = minOf(todayE, (if (start > 0) start else todayE) + 1)) }
                }
                if (m == BcMethod.SHOT || m.isIud || m == BcMethod.IMPLANT) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("−1 month", false) { BirthControl.set(ctx, start = (if (start > 0) start else todayE) - 30) }
                    if (m != BcMethod.SHOT) Pill("−1 year", false) { BirthControl.set(ctx, start = (if (start > 0) start else todayE) - 365) }
                }
                if (m == BcMethod.COMBINED) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Active pills", color = TextMuted, fontSize = 11.sp)
                        listOf(21, 24, 28).forEach { d -> Pill("$d", BirthControl.activeDays(ctx) == d) { BirthControl.set(ctx, activeDays = d) } }
                    }
                }
                if (m.isIud || m == BcMethod.IMPLANT) {
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Lasts", color = TextMuted, fontSize = 11.sp)
                        (when (m) { BcMethod.IMPLANT -> listOf(3, 5); BcMethod.COPPER_IUD -> listOf(10, 12); else -> listOf(3, 5, 8) }).forEach { y -> Pill("$y yr", BirthControl.years(ctx) == y) { BirthControl.set(ctx, years = y) } }
                    }
                    Text(if (m == BcMethod.IUD) "Check your card: Skyla 3, Kyleena 5, Mirena & Liletta 8." else if (m == BcMethod.COPPER_IUD) "Paragard is FDA-approved for 10 years. Some clinicians keep it in for 12; check your card." else "Nexplanon is FDA-approved for 5 years (since Jan 2026). Older cards may say 3.", color = TextMuted, fontSize = 11.sp)
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind at ${clockMin(BirthControl.minute(ctx))}", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Pill("−30m", false) { BirthControl.set(ctx, minute = BirthControl.minute(ctx) - 30) }
                    Pill("+30m", false) { BirthControl.set(ctx, minute = BirthControl.minute(ctx) + 30) }
                }
            }
        }
        if (m != BcMethod.NONE && !editing) {
            Spacer(Modifier.height(6.dp))
            val task = BirthControlLogic.todayTask(m, start, todayE, BirthControl.activeDays(ctx), BirthControl.years(ctx))
            if (m.isPill) {
                val taken = BirthControl.takenToday(ctx)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (taken) "✓ Taken today" else task ?: "Take today's pill", color = if (taken) GreenText else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Reminder ${clockMin(BirthControl.minute(ctx))}${if (m == BcMethod.MINIPILL) " · 3-hour window" else ""}", color = TextMuted, fontSize = 11.sp)
                    }
                    if (taken) Text("Undo", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { BirthControl.undoTaken(ctx) })
                    else Pill("Taken", false) { BirthControl.markTaken(ctx) }
                }
                BirthControlLogic.missedHelp(m, BirthControl.hoursLate(ctx))?.let {
                    Spacer(Modifier.height(8.dp)); InsightBubble(text = "Missed a pill? $it", accentColor = Color(0xFFF59E0B))
                }
            } else {
                task?.let { Text(it, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                BirthControlLogic.nextLine(m, start, todayE, BirthControl.years(ctx))?.let { Text(it, color = TextMuted, fontSize = 11.sp) }
                BirthControlLogic.lateHelp(m)?.let { Spacer(Modifier.height(4.dp)); Text("If you're late: $it", color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Follows CDC guidance. Your clinician's instructions come first.", color = TextMuted, fontSize = 11.sp)
        }
    }
    Spacer(Modifier.height(10.dp))
}
