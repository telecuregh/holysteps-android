package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.holysteps.app.i18n.tr
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.data.BodyBasics.MealKind
import com.holysteps.app.data.BodyBasics.NumberKind
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.util.Calendar

// ─────────────────────────────────────────────────────────────────────────────
// Small shared pieces
// ─────────────────────────────────────────────────────────────────────────────

@Composable
private fun Chip(label: String, on: Boolean, accent: Color = PurplePrimary, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (on) accent.copy(alpha = 0.18f) else BgSurface)
            .border(1.dp, if (on) accent.copy(alpha = 0.6f) else NeutralOverlay(0.10f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 44.dp).padding(horizontal = 6.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (on) TextPrimary else TextSecondary, fontSize = 14.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
}

/** Choices in rows of [perRow], each taking an equal share of the width, so nothing runs off a narrow screen. */
@Composable
private fun <T> ChipGrid(items: List<T>, perRow: Int, label: (T) -> String, isOn: (T) -> Boolean, accent: Color = PurplePrimary, onPick: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(perRow).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { item -> Chip(label(item), isOn(item), accent, Modifier.weight(1f).fillMaxHeight()) { onPick(item) } }
                repeat(perRow - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, unit: String, onMinus: () -> Unit, onPlus: () -> Unit, unitOne: String = unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("$value ${if (value == 1) unitOne else unit}", color = TextMuted, fontSize = 13.sp)
        }
        StepButton("−", "Less $label", onMinus)
        Spacer(Modifier.width(8.dp))
        StepButton("+", "More $label", onPlus)
    }
}

@Composable
private fun StepButton(sign: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.08f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(sign, color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun Primary(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (enabled) HarmonyGoldButton else NeutralOverlay(0.10f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp).padding(14.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (enabled) HarmonyOnGold else TextMuted, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun NumField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier, decimal: Boolean = true) {
    OutlinedTextField(
        value = value, onValueChange = { v -> onChange(v.filter { it.isDigit() || (decimal && it == '.') }.take(6)) },
        label = { Text(label) }, singleLine = true, modifier = modifier,
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number)
    )
}

private fun bandColor(b: Numbers.Band) = when (b) {
    Numbers.Band.GOOD -> Color(0xFF4F6F5E); Numbers.Band.WATCH -> Color(0xFFB7791F)
    Numbers.Band.HIGH -> Color(0xFFC2410C); Numbers.Band.URGENT -> Color(0xFFB91C1C)
}

// ─────────────────────────────────────────────────────────────────────────────
// Readiness (Wellness Today)
// ─────────────────────────────────────────────────────────────────────────────

/** The one readiness engine (Readiness.gather + score), the same one behind the men's daily mode. */
@Composable
fun readinessFor(state: AppState): Readiness.Result? {
    val ctx = LocalContext.current
    val lifts by BodyBasics.lifts.collectAsState()
    val habits by BodyBasics.habits.collectAsState()
    val nights by PhoneSleep.nights.collectAsState()
    val today = todayString(); val yday = daysAgoString(1)
    return remember(state.checkIns, state.stepHistory, state.sleepQualityToday, state.coachLog, state.programDates, state.health, lifts, habits, nights, today) {
        Readiness.score(Readiness.gather(ctx, today, state.stepHistory, state.user.stepGoal, state.todayCheckIn, state.sleepQualityToday,
            workedOutYesterday = state.coachLog.any { it.date == yday } || yday in state.programDates))
    }
}

@Composable
fun ReadinessCard(viewModel: AppViewModel, state: AppState, modifier: Modifier = Modifier) {
    val r = readinessFor(state)
    var open by remember { mutableStateOf(false) }
    GlassCard(modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("Readiness today", color = GreenText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        if (r == null) {
            Spacer(Modifier.height(6.dp))
            Text("Check in, or connect a ring or watch, and each morning you'll see how ready your body is.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(10.dp))
            Primary("Check in") { viewModel.openCheckIn() }
            return@GlassCard
        }
        // Readiness is shown as a word and advice only, never as a number (patent guardrail P4, audit report 11 §3.1:
        // no numeric recovery or readiness score; an attorney looks first at any numeric score).
        Column {
            if (state.signatureLook) SignatureReadiness(r.label)
            else Text(r.label, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(r.advice, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        if (r.reasons.isNotEmpty()) {
            Text(if (open) "Hide why" else "Why ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { open = !open }.padding(vertical = 10.dp))
            if (open) r.reasons.forEach { Text("• $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Quick log (Wellness Today): water, protein and tonight's habits in a few taps
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun QuickLogCard(onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val food by BodyBasics.food.collectAsState()
    val habitsMap by BodyBasics.habits.collectAsState()
    val f = food[todayString()] ?: BodyBasics.FoodDay(todayString())
    val h = habitsMap[todayString()] ?: BodyBasics.HabitDay(todayString())
    GlassCard(modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Quick log", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Meals ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { onNavigate("food_water") }.padding(8.dp))
        }
        Stepper("Water", f.water, "glasses (8 oz)", { BodyBasics.addWater(ctx, -1) }, { BodyBasics.addWater(ctx, 1) }, unitOne = "glass (8 oz)")
        Spacer(Modifier.height(10.dp))
        Stepper("Protein", f.protein, "palm-size servings", { BodyBasics.addProtein(ctx, -1) }, { BodyBasics.addProtein(ctx, 1) }, unitOne = "palm-size serving")
        Spacer(Modifier.height(10.dp))
        Stepper("Drinks (alcohol)", h.drinks, "today", { BodyBasics.setHabits(ctx, h.copy(drinks = (h.drinks - 1).coerceAtLeast(0))) },
            { BodyBasics.setHabits(ctx, h.copy(drinks = (h.drinks + 1).coerceAtMost(20))) })
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Chip("Late caffeine", h.lateCaffeine, modifier = Modifier.weight(1f)) { BodyBasics.setHabits(ctx, h.copy(lateCaffeine = !h.lateCaffeine)) }
            Chip("Late screens", h.lateScreens, modifier = Modifier.weight(1f)) { BodyBasics.setHabits(ctx, h.copy(lateScreens = !h.lateScreens)) }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Food & water
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun FoodWaterScreen(onBack: () -> Unit, gender: UserGender = UserGender.UNSET, pregnant: Boolean = false) {
    val ctx = LocalContext.current
    val food by BodyBasics.food.collectAsState()
    val f = food[todayString()] ?: BodyBasics.FoodDay(todayString())
    var kind by remember { mutableStateOf(defaultMeal()) }
    var quality by remember { mutableStateOf(0) }
    var full by remember { mutableStateOf(0) }
    DetailScreen("🥗 BODY", "Food & water", "A few taps a day. No calorie counting: what matters is enough water, enough protein, and mostly real food.", GreenPrimary, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            val waterGoal = SelfCareReminders.waterGoalFor(gender, pregnant)
            Stepper("Water", f.water, "of $waterGoal glasses (8 oz)", { BodyBasics.addWater(ctx, -1) }, { BodyBasics.addWater(ctx, 1) })
            Text("All drinks count. Drink more on hot days and when you work out. If your doctor has limited your fluids, follow that instead.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(12.dp))
            Stepper("Protein", f.protein, "palm-size servings (aim for one each meal)", { BodyBasics.addProtein(ctx, -1) }, { BodyBasics.addProtein(ctx, 1) },
                unitOne = "palm-size serving (aim for one each meal)")
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader("Log a meal")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            ChipGrid(MealKind.values().toList(), 2, { it.label }, { kind == it }, GreenPrimary) { kind = it }
            Spacer(Modifier.height(14.dp))
            Text("What was it mostly?", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            ChipGrid(listOf(1 to "Processed", 2 to "Mixed", 3 to "Real food"), 3, { it.second }, { quality == it.first }, GreenPrimary) { quality = it.first }
            Spacer(Modifier.height(14.dp))
            Text("How do you feel?", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            ChipGrid(listOf(1 to "Still hungry", 2 to "Just right", 3 to "Too full"), 3, { it.second }, { full == it.first }, GreenPrimary) { full = it.first }
            Spacer(Modifier.height(14.dp))
            Primary("Save meal", enabled = quality > 0 && full > 0) { BodyBasics.addMeal(ctx, kind, quality, full); quality = 0; full = 0 }
        }
        if (f.meals.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Today")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                f.meals.sortedBy { it.atMs }.forEach { m ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(m.kind.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text("${listOf("", "Processed", "Mixed", "Real food")[m.quality]} · ${listOf("", "still hungry", "just right", "too full")[m.full]}", color = TextMuted, fontSize = 13.sp)
                        }
                        Text("Remove", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { BodyBasics.removeMeal(ctx, m.atMs) }.padding(10.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader("Your last 7 days")
        val week = (0..6).map { daysAgoString(it) }.mapNotNull { food[it] }
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            if (week.isEmpty()) Text("Log for a few days and your week will show here.", color = TextSecondary, fontSize = 14.sp)
            else {
                val water = week.map { it.water }.average()
                val meals = week.flatMap { it.meals }
                Text("Water: about ${"%.1f".format(java.util.Locale.US, water)} glasses a day${if (water < 6) ". Try keeping a bottle in sight." else ". Nice."}", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                if (meals.isNotEmpty()) {
                    val real = meals.count { it.quality == 3 } * 100 / meals.size
                    val over = meals.count { it.full == 3 }
                    Spacer(Modifier.height(6.dp))
                    Text("Real food: $real% of your meals.", color = TextPrimary, fontSize = 14.sp)
                    if (over >= 3) Text("You felt too full after $over meals. Eating a little slower helps you notice when you've had enough.", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

private fun defaultMeal(): MealKind = Calendar.getInstance().get(Calendar.HOUR_OF_DAY).let { h ->
    when { h < 11 -> MealKind.BREAKFAST; h < 16 -> MealKind.LUNCH; h < 21 -> MealKind.DINNER; else -> MealKind.SNACK }
}

// ─────────────────────────────────────────────────────────────────────────────
// Habits
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun HabitsScreen(onBack: () -> Unit, gender: UserGender = UserGender.UNSET, pregnant: Boolean = false) {
    val ctx = LocalContext.current
    val map by BodyBasics.habits.collectAsState()
    val h = map[todayString()] ?: BodyBasics.HabitDay(todayString())
    DetailScreen("📋 BODY", "Habits", "The small things that change how you sleep and feel. Log them and About you will show what they do for you.", PurplePrimary, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Today", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Stepper("Alcoholic drinks", h.drinks, "today", { BodyBasics.setHabits(ctx, h.copy(drinks = (h.drinks - 1).coerceAtLeast(0))) },
                { BodyBasics.setHabits(ctx, h.copy(drinks = (h.drinks + 1).coerceAtMost(20))) })
            Spacer(Modifier.height(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Caffeine after 2 pm", h.lateCaffeine, modifier = Modifier.fillMaxWidth()) { BodyBasics.setHabits(ctx, h.copy(lateCaffeine = !h.lateCaffeine)) }
                Chip("Screens in the last hour before bed", h.lateScreens, modifier = Modifier.fillMaxWidth()) { BodyBasics.setHabits(ctx, h.copy(lateScreens = !h.lateScreens)) }
                Chip("Smoked or vaped", h.smoked, modifier = Modifier.fillMaxWidth()) { BodyBasics.setHabits(ctx, h.copy(smoked = !h.smoked)) }
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader("Last 7 days")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            val days = (0..6).mapNotNull { map[daysAgoString(it)] }
            if (days.isEmpty()) Text("Nothing logged yet.", color = TextSecondary, fontSize = 14.sp)
            else {
                Text("Drinks: ${days.sumOf { it.drinks }} this week", color = TextPrimary, fontSize = 14.sp)
                Text("Late caffeine: ${days.count { it.lateCaffeine }} days · late screens: ${days.count { it.lateScreens }} nights", color = TextSecondary, fontSize = 14.sp)
                if (days.any { it.smoked }) Text("Smoked or vaped: ${days.count { it.smoked }} days. Your doctor or pharmacist can help you quit.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
                // NIAAA low-risk limits by sex: women 7 a week (3 a day), men 14 (4 a day); none in pregnancy.
                DrinkLimits.warning(days.map { it.drinks }, gender, pregnant)?.let { w ->
                    Spacer(Modifier.height(6.dp))
                    Text(w, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Strength log
// ─────────────────────────────────────────────────────────────────────────────

/** "2026-11-17" as "Nov 17" (the saved form is kept as it is). */
private fun friendlyDay(ymd: String): String = runCatching {
    java.time.LocalDate.parse(ymd).format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US))
}.getOrDefault(ymd)

@Composable
fun StrengthLogScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val lifts by BodyBasics.lifts.collectAsState()
    var exercise by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf("") }
    var sets by remember { mutableStateOf(listOf("" to "")) }   // reps to lb
    var justBest by remember { mutableStateOf<String?>(null) }
    val name = exercise.ifBlank { custom.trim() }
    DetailScreen("🏋️ FITNESS", "Strength log", "Log sets, reps and weight. You'll see your bests and what to aim for next time.", GreenPrimary, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Exercise", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            val recent = lifts.sortedByDescending { it.atMs }.map { it.exercise }.distinct().take(4)
            ChipGrid((recent + Strength.COMMON).distinct(), 2, { it }, { exercise == it }, GreenPrimary) { e -> exercise = if (exercise == e) "" else e; custom = "" }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(value = custom, onValueChange = { custom = it.take(40); exercise = "" }, label = { Text("Or type another exercise") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (name.isNotBlank()) Strength.nextTarget(lifts, name)?.let {
                Spacer(Modifier.height(10.dp))
                Text(it, color = GreenText, fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(14.dp))
            sets.forEachIndexed { i, (reps, lb) ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Set ${i + 1}", color = TextMuted, fontSize = 13.sp, modifier = Modifier.width(48.dp))
                    NumField("Reps", reps, { v -> sets = sets.toMutableList().also { it[i] = v to lb } }, Modifier.weight(1f), decimal = false)
                    NumField("lb (0 = body)", lb, { v -> sets = sets.toMutableList().also { it[i] = reps to v } }, Modifier.weight(1f))
                    // A set added by mistake comes off (the form always keeps one).
                    if (sets.size > 1) Text("✕", color = TextMuted, fontSize = 14.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp))
                        .semantics { contentDescription = tr("Remove this set") }
                        .clickable(role = Role.Button) { sets = sets.filterIndexed { j, _ -> j != i } }.padding(8.dp))
                }
            }
            Text("+ Add a set", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { sets = sets + (sets.last().first to sets.last().second) }.padding(vertical = 12.dp))
            val parsed = sets.mapNotNull { (r, w) -> r.toIntOrNull()?.takeIf { it in 1..500 }?.let { BodyBasics.LiftSet(it, w.toDoubleOrNull() ?: 0.0) } }
            Primary("Save", enabled = name.isNotBlank() && parsed.isNotEmpty()) {
                BodyBasics.addLift(ctx, name, parsed)
                val saved = BodyBasics.lifts.value.maxByOrNull { it.atMs }
                justBest = if (saved != null && Strength.isBest(BodyBasics.lifts.value, saved)) "New best on $name!" else null
                sets = listOf(parsed.last().reps.toString() to (if (parsed.last().lb > 0) parsed.last().lb.toString().removeSuffix(".0") else ""))
            }
            justBest?.let { Spacer(Modifier.height(8.dp)); Text("🏆 $it", color = GoldText, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
        val byExercise = lifts.groupBy { it.exercise }
        if (byExercise.isNotEmpty()) {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Your bests")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                byExercise.entries.sortedByDescending { e -> e.value.maxOf { it.atMs } }.forEach { (ex, list) ->
                    val top = list.flatMap { it.sets }.maxByOrNull(Strength::estMax)!!
                    val sessions = list.size
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ex, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(if (top.lb > 0) "Best: ${top.reps} × ${Strength.fmtLb(top.lb)}" else "Best: ${top.reps} reps", color = TextMuted, fontSize = 13.sp)
                        }
                        Text("$sessions session${if (sessions == 1) "" else "s"}", color = TextMuted, fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            SectionHeader("Recent")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                lifts.sortedByDescending { it.atMs }.take(10).forEach { l ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("${l.exercise} · ${friendlyDay(l.date)}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(l.sets.joinToString("  ") { if (it.lb > 0) "${it.reps}×${Strength.fmtLb(it.lb)}" else "${it.reps}" }, color = TextMuted, fontSize = 13.sp)
                        }
                        Text("Delete", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { BodyBasics.removeLift(ctx, l.atMs) }.padding(10.dp))
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Know your numbers + check-ups
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NumbersScreen(state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val readings by BodyBasics.numbers.collectAsState()
    val habits by BodyBasics.habits.collectAsState()
    val male = state.user.gender == UserGender.MALE
    var kind by remember { mutableStateOf(NumberKind.WEIGHT) }
    var v1 by remember { mutableStateOf("") }
    var v2 by remember { mutableStateOf("") }
    DetailScreen("❤️ BODY", "Know your numbers", "Keep your health numbers in one place and see what they mean. This is information, not a diagnosis: your doctor knows your full picture.", PinkCycle, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Add a number", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            ChipGrid(NumberKind.values().toList(), 2, { it.label }, { kind == it }, PinkCycle) { k -> kind = k; v1 = ""; v2 = "" }
            Spacer(Modifier.height(10.dp))
            if (kind == NumberKind.BP) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumField("Top (systolic)", v1, { v1 = it }, Modifier.weight(1f), decimal = false)
                NumField("Bottom (diastolic)", v2, { v2 = it }, Modifier.weight(1f), decimal = false)
            } else NumField("${kind.label} (${kind.unit})", v1, { v1 = it }, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            val a = v1.toDoubleOrNull(); val b = v2.toDoubleOrNull()
            val ok = a != null && a > 0 && (kind != NumberKind.BP || (b != null && b > 0))
            Primary("Save", enabled = ok) {
                BodyBasics.addReading(ctx, BodyBasics.Reading(todayString(), kind, a!!, if (kind == NumberKind.BP) b else null)); v1 = ""; v2 = ""
            }
        }
        val latest = readings.groupBy { it.kind }.mapValues { (_, l) -> l.sortedBy { it.date } }
        // Blood pressure lives in the one blood pressure store and is judged by the home average, not one reading.
        LaunchedEffect(Unit) { BloodPressure.ensure(ctx) }
        val bp by BloodPressure.readings.collectAsState()
        val perinatal = state.user.cycleGoal == com.holysteps.app.data.CycleGoal.PREGNANT || state.user.cycleGoal == com.holysteps.app.data.CycleGoal.POSTPARTUM
        val bpSummary = remember(bp, perinatal) { BloodPressure.summary(bp, perinatal) }
        if (latest.isNotEmpty() || bpSummary != null) {
            Spacer(Modifier.height(20.dp))
            SectionHeader("Your numbers")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (bpSummary != null) Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp)) {
                    val last = bp.last()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(NumberKind.BP.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${last.sys}/${last.dia} ${NumberKind.BP.unit}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(bpSummary, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Text("${bp.size} reading${if (bp.size == 1) "" else "s"} · edit them in Blood pressure", color = TextSubtle, fontSize = 12.sp)
                }
                NumberKind.values().filter { it != NumberKind.BP }.forEach { k ->
                    val list = latest[k] ?: return@forEach
                    val r = list.last(); val prev = list.dropLast(1).lastOrNull()
                    val shown = if (k == NumberKind.BP) "${r.value.toInt()}/${r.value2?.toInt() ?: 0}" else if (r.value % 1.0 == 0.0) "${r.value.toInt()}" else "${r.value}"
                    val verdict = Numbers.judge(k, r.value, r.value2, male, state.walkBody.heightCm,
                        perinatal = state.user.cycleGoal == com.holysteps.app.data.CycleGoal.PREGNANT || state.user.cycleGoal == com.holysteps.app.data.CycleGoal.POSTPARTUM)
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(k.label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            Text("$shown ${k.unit}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                            // Removes this reading (logged by mistake); the one before it shows again.
                            Text("✕", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(8.dp))
                                .semantics { contentDescription = tr("Remove this reading") }
                                .clickable(role = Role.Button) { BodyBasics.removeReading(ctx, r) }.padding(8.dp))
                        }
                        verdict?.let { Text(it.words, color = bandColor(it.band).readable(), fontSize = 13.sp, lineHeight = 18.sp) }
                        if (prev != null && k != NumberKind.BP) {
                            val d = r.value - prev.value
                            if (d != 0.0) Text("${if (d > 0) "Up" else "Down"} ${"%.1f".format(java.util.Locale.US, kotlin.math.abs(d))} ${k.unit} since ${prev.date}", color = TextMuted, fontSize = 12.sp)
                        }
                        Text("${r.date} · ${list.size} reading${if (list.size == 1) "" else "s"}", color = TextSubtle, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        SectionHeader("Check-ups for you")
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            // The same table as the Checkups screen (MenCareRules), so the two never disagree.
            com.holysteps.app.data.MenCare.version.collectAsState().value
            val profile = com.holysteps.app.data.MenCare.profile(ctx, state.user.birthYear)?.let { p ->
                if (habits.values.any { it.smoked }) p.copy(smoked = true) else p
            }
            val list = profile?.let { com.holysteps.app.data.MenCareRules.checkupsFor(it, women = !male) }.orEmpty()
            if (list.isEmpty()) Text("Add your birth year in Profile and you'll see which check-ups are due at your age.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            else {
                list.forEach { c ->
                    Column(Modifier.padding(vertical = 6.dp)) {
                        Text(c.title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(c.what, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                        Text(c.source, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Rules as of ${com.holysteps.app.data.MenCareRules.VERSION}, for people at average risk. Your doctor may suggest something different for you.", color = TextSubtle, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Mind tracks
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun MindTracksScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val done by BodyBasics.tracks.collectAsState()
    DetailScreen("🧠 MIND", "Mind tracks", "Seven short days each: a thought, one thing to do, and a question to write about.", PurplePrimary, onBack) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            MindTracks.forGender(state.user.gender).forEach { t ->
                val n = done[t.id]?.size ?: 0
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                    .clickable(role = Role.Button) { onNavigate("mind_track/${t.id}") }.padding(16.dp)) {
                    Text(t.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(t.blurb, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(if (n == 0) "7 days · start" else if (n >= 7) "Finished ✓" else "Day ${n + 1} of 7", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun MindTrackScreen(id: String, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val t = MindTracks.byId(id) ?: return
    val done by BodyBasics.tracks.collectAsState()
    val mine = done[t.id] ?: emptySet()
    val faith = state.user.contentMode.isFaith
    var open by remember { mutableStateOf(((1..7).firstOrNull { it !in mine } ?: 7)) }
    DetailScreen("🧠 MIND TRACK", t.title, t.blurb, PurplePrimary, onBack) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            t.days.forEachIndexed { i, d ->
                val day = i + 1
                val isDone = day in mine
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
                    .border(1.dp, if (open == day) PurplePrimary.copy(alpha = 0.4f) else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { open = day }.padding(14.dp)) {
                    Text("${if (isDone) "✓ " else ""}Day $day · ${d.title}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    if (open == day) {
                        Spacer(Modifier.height(8.dp))
                        Text(d.read, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                        if (faith) { Spacer(Modifier.height(6.dp)); Text("Read: ${d.ref}", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                        Spacer(Modifier.height(10.dp))
                        Text("Do this", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(d.doThis, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Write about it", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Text(d.write, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Chip("Open journal", false, modifier = Modifier.weight(1f)) { onNavigate("journal") }
                            Chip(if (isDone) "Done ✓" else "Mark done", isDone, modifier = Modifier.weight(1f)) { if (!isDone) { BodyBasics.markTrackDay(ctx, t.id, day); if (day < 7) open = day + 1 } else BodyBasics.unmarkTrackDay(ctx, t.id, day) }
                        }
                    }
                }
            }
        }
    }
}
