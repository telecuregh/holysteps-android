package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.CycleSigns
import com.holysteps.app.data.MealWalk
import com.holysteps.app.data.StepMilestoneNotify
import com.holysteps.app.data.StepMilestones
import com.holysteps.app.data.TeenMode
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.todayString
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.BackTap
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/** The person for the milestones, from what the app knows (age and sex only when given). */
fun AppState.milestonePerson(): StepMilestones.Person = StepMilestones.Person(
    teen = TeenMode.isTeen,
    age = CycleSigns.ageFrom(user.birthYear, todayString()),
    female = when (user.gender) { UserGender.FEMALE -> true; UserGender.MALE -> false; UserGender.UNSET -> null },
)

/**
 * The milestone ladder on Fitness › Today: a row for each milestone this person qualifies for, checked once reached
 * today. Adult rows open the study card; teen rows have none. Hidden while milestones are turned off.
 */
@Composable
fun StepMilestoneLadder(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier) {
    val on by StepMilestoneNotify.enabled.collectAsState()
    if (!on) return
    val person = state.milestonePerson()
    val rows = remember(person) { StepMilestones.ladder(person) }
    val steps = state.todaySteps
    GlassCard(modifier = modifier.fillMaxWidth()) {
        Text(StepMilestones.LADDER_TITLE, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.semantics { heading() })
        Spacer(Modifier.height(2.dp))
        Text(if (person.asTeen) StepMilestones.LADDER_NOTE_TEEN else StepMilestones.LADDER_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(8.dp))
        for (m in rows) {
            val reached = steps >= m.steps
            val sub = when {
                m.teen -> if (reached) StepMilestones.teenLine(m.steps) else null
                m.id == StepMilestones.M_AGE -> StepMilestones.ageRowNote(person.age)
                else -> null
            }
            LadderRow(StepMilestones.rowLabel(m), sub, reached,
                onClick = if (m.teen) null else ({ onNavigate("step_milestone/${m.id}") }))
        }
        // The weekly average (adults): over 8,200 a day across the last 7 days.
        if (!person.asTeen) {
            val week = remember(state.stepHistory, steps) {
                com.holysteps.app.data.StepMilestoneNotify.lastSevenDays(state.stepHistory, java.time.LocalDate.now(), steps)
            }
            LadderRow(StepMilestones.WEEKLY_ROW, null, StepMilestones.weeklyAverageReached(week),
                onClick = { onNavigate("step_milestone/${StepMilestones.M8200_AVG}") })
        }
        // The age row for an unknown age: both ranges, never checked (no milestone without a known age).
        if (!person.asTeen && person.age == null) {
            LadderRow(StepMilestones.ageRowNote(null), "Add your birth year in Profile to see your own range", null,
                onClick = { onNavigate("step_milestone/${StepMilestones.M_AGE}") })
        }
        Spacer(Modifier.height(4.dp))
        Text(StepMilestones.TURN_OFF, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(vertical = 6.dp).clickable { SubTabRequest.profile = 2; onNavigate("profile") })
    }
}

@Composable
private fun LadderRow(label: String, sub: String?, reached: Boolean?, onClick: (() -> Unit)?) {
    Row(
        Modifier.fillMaxWidth().let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (reached != null) {
            Icon(if (reached) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                contentDescription = tr(if (reached) "Reached today" else "Not reached yet today"),
                tint = if (reached) GoldPrimary else TextSubtle, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(10.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(label, color = TextPrimary, fontSize = 14.sp)
            sub?.let { Text(it, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp) }
        }
        if (onClick != null) Text("›", color = TextMuted, fontSize = 18.sp)
    }
}

/** The study card: from the notification or a ladder row. Teens have no card (they go back). */
@Composable
fun StepMilestoneCardScreen(id: String, state: AppState, onBack: () -> Unit) {
    val person = state.milestonePerson()
    if (person.asTeen || id !in StepMilestones.ADULT_IDS) { LaunchedEffect(Unit) { onBack() }; return }
    val ctx = LocalContext.current
    val uri = LocalUriHandler.current
    LaunchedEffect(Unit) { StepMilestoneNotify.init(ctx) }
    val reached by StepMilestoneNotify.reachedToday.collectAsState()
    val at = reached[id]
    val findings = StepMilestones.findings(id, person.age)
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 60.dp)) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = BackTap.modifier(onBack))
        Spacer(Modifier.height(8.dp))
        Text(StepMilestones.cardTitle(id, person.age),
            color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { heading() })
        Text(
            if (at != null) "Reached today at ${android.text.format.DateFormat.getTimeFormat(ctx).format(java.util.Date(at))}" else "Not reached yet today",
            color = TextMuted, fontSize = 13.sp,
        )
        Spacer(Modifier.height(16.dp))
        GlassCard(Modifier.fillMaxWidth()) {
            Text(StepMilestones.CARD_HEADING, color = GoldText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(8.dp))
            findings.forEach { f ->
                val bullet = f.bullet
                Text(if (bullet) "• ${tr(f.text)}" else f.text, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp,
                    modifier = Modifier.padding(bottom = 6.dp, start = if (bullet) 6.dp else 0.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        for (s in StepMilestones.cardStudies(id, person.age)) {
            GlassCard(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                // Citations stay as published (journal names are not translated).
                androidx.compose.material3.Text(s.full, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                if (s.url.isNotEmpty()) Text(StepMilestones.READ_THE_STUDY, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp).clickable { runCatching { uri.openUri(s.url) } })
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(StepMilestones.FOOTER, color = TextSubtle, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

/** Settings: the optional walk-after-meals tip, off by default, at the times the person picks. */
@Composable
fun MealWalkDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val saved by MealWalk.settings.collectAsState()
    var s by remember { mutableStateOf(saved) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(StepMilestones.MEAL_TITLE) },
        text = {
            Column {
                Text(StepMilestones.MEAL_TIP, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(4.dp))
                androidx.compose.material3.Text(StepMilestones.BUFFEY.full, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Remind me", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = s.enabled, onCheckedChange = { s = s.copy(enabled = it) })
                }
                if (s.enabled) for (i in 0..2) {
                    val min = s.minutes[i]
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text(MealWalk.SLOT_NAMES[i], color = TextPrimary, fontSize = 14.sp)
                            Text(android.text.format.DateFormat.getTimeFormat(ctx).format(
                                java.util.Date(java.time.LocalDate.now().atTime(min / 60, min % 60).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli())),
                                color = GoldText, fontSize = 13.sp,
                                modifier = Modifier.clickable {
                                    android.app.TimePickerDialog(ctx, { _, h, mm ->
                                        s = s.copy(minutes = s.minutes.toMutableList().also { it[i] = h * 60 + mm })
                                    }, min / 60, min % 60, android.text.format.DateFormat.is24HourFormat(ctx)).show()
                                })
                        }
                        Switch(checked = s.slotOn[i], onCheckedChange = { on -> s = s.copy(slotOn = s.slotOn.toMutableList().also { it[i] = on }) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { MealWalk.save(ctx, s); onDismiss() }) { Text("Done") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** The nature-walk tip (Bratman 2015) for the walk summary of an outdoor walk: not a push. Fine for everyone. */
@Composable
fun NatureWalkTip(modifier: Modifier = Modifier) {
    val uri = LocalUriHandler.current
    GlassCard(modifier.fillMaxWidth()) {
        Text(StepMilestones.NATURE_TIP, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Spacer(Modifier.height(4.dp))
        androidx.compose.material3.Text(StepMilestones.BRATMAN.full, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        Text(StepMilestones.READ_THE_STUDY, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp).clickable { runCatching { uri.openUri(StepMilestones.BRATMAN.url) } })
    }
}
