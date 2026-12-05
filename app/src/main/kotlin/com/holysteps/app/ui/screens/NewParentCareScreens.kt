package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

private val NpRose = Color(0xFFE11D48)

/** Opens the phone's share sheet with [text] (Messages, WhatsApp, email…), so nothing is sent without the person. */
internal fun shareText(ctx: android.content.Context, text: String, title: String = "Send with") {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
private fun NpButton(label: String, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (filled) NpRose else NpRose.copy(alpha = 0.12f))
            .border(1.dp, NpRose.copy(alpha = if (filled) 0f else 0.4f), RoundedCornerShape(12.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 46.dp).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (filled) Color.White else TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

private fun firstBaby(d: BabyData): BabyLog.Baby? = d.babies.firstOrNull { it.id == d.selected } ?: d.babies.firstOrNull()

// ─────────────────────────────────────────────────────────────────────────────
// Daily mood (Check in)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DailyMoodCard(role: Postpartum.Role, onFullCheck: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { NewParentCare.init(ctx) }
    val moods by NewParentCare.moods.collectAsState()
    val baby by BabyStore.flow(ctx).collectAsState(initial = BabyData())
    val today = todayString()
    val mine = moods[today]
    val wakes = remember(baby.entries) {
        (0 until 60).associate { SeasonDates.plusDays(today, -it) to it }.keys
            .mapNotNull { d -> NewParentCare.nightWakes(baby.entries, d)?.let { d to it } }.toMap()
    }
    val insight = remember(moods, wakes) { NewParentCare.nightsInsight(moods, wakes) }
    val low = remember(moods) { NewParentCare.lowStreak(moods, today) }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("Today, in one tap", color = NpRose.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { v ->
                val on = mine == v
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(if (on) NpRose.copy(alpha = 0.18f) else BgSurface)
                        .border(1.dp, if (on) NpRose else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = NewParentCare.MOOD_WORDS[v]) { NewParentCare.setMood(ctx, v) }
                        .padding(vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(listOf("", "😞", "🙁", "😐", "🙂", "😊")[v], fontSize = 22.sp)
                    Text(NewParentCare.MOOD_WORDS[v], color = TextSecondary, fontSize = 11.sp, textAlign = TextAlign.Center, lineHeight = 12.sp)
                }
            }
        }
        // The last 14 days at a glance.
        val days = (13 downTo 0).map { SeasonDates.plusDays(today, -it) }
        if (days.any { moods[it] != null }) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().height(40.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                days.forEach { d ->
                    val v = moods[d]
                    Box(Modifier.weight(1f).fillMaxHeight(if (v == null) 0.08f else v / 5f).clip(RoundedCornerShape(3.dp))
                        .background(if (v == null) NeutralOverlay(0.10f) else if (v <= 2) NpRose.copy(alpha = 0.75f) else GreenPrimary.copy(alpha = 0.6f)))
                }
            }
            Text("Last 14 days", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (mine != null && mine <= 2 || low >= 5) {
            Spacer(Modifier.height(12.dp))
            Text(
                if (low >= 5) "You've had $low low days in the last two weeks. That's more than tiredness. Please take the full check, and tell someone you trust."
                else "I'm sorry today is hard. You don't have to carry it alone.",
                color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NpButton("Tell my partner", Modifier.weight(1f)) { shareText(ctx, NewParentCare.partnerMessage(role)) }
                NpButton("Take the full check", Modifier.weight(1f)) { onFullCheck() }
            }
        } else if (role != Postpartum.Role.SUPPORTER) {
            Spacer(Modifier.height(10.dp))
            Text("Can't say it out loud? Tell my partner ›", color = NpRose.readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { shareText(ctx, NewParentCare.partnerMessage(role)) }.padding(vertical = 8.dp))
        }
        insight?.let { Spacer(Modifier.height(8.dp)); Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp) }
        if (insight == null && baby.babies.isNotEmpty() && moods.size in 1..5)
            Text("Keep tapping each day. With the baby's nights logged too, you'll see how sleep is affecting you.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// The baby's checkups + a summary for the doctor (Check in)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun CheckupCard(state: AppState, role: Postpartum.Role) {
    val ctx = LocalContext.current
    val moods by NewParentCare.moods.collectAsState()
    val baby by BabyStore.flow(ctx).collectAsState(initial = BabyData())
    val b = firstBaby(baby)
    val next = b?.let { NewParentCare.nextCheckup(it.birth, todayString()) }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("At the doctor", color = NpRose.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                next == null -> "Pediatricians are supposed to ask moms how they're doing at the baby's 1, 2, 4 and 6-month visits. Use those visits: you can talk about yourself too."
                next.second > 0 -> "${b?.name?.ifBlank { "Baby" }}'s ${next.first} checkup is in about ${next.second} day${if (next.second == 1) "" else "s"}. The doctor should ask how ${if (role == Postpartum.Role.MOM) "you're" else "mom is"} doing. Be honest: it's what the question is for."
                else -> "${b?.name?.ifBlank { "Baby" }}'s ${next.first} checkup is around now. The doctor should ask how ${if (role == Postpartum.Role.MOM) "you're" else "mom is"} doing. Be honest: it's what the question is for."
            },
            color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp
        )
        if (role != Postpartum.Role.SUPPORTER) {
            Spacer(Modifier.height(10.dp))
            NpButton("Share my check-ins with my doctor", Modifier.fillMaxWidth()) {
                shareText(ctx, NewParentCare.doctorSummary(state.postpartumChecks.filter { it.role == role }, moods, todayString()), "Send to your doctor with")
            }
            Text("Opens your phone's share options, so you choose where it goes. Nothing is sent otherwise.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Signs in dads and partners (Learn)
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun DadSignsCard(onHabits: () -> Unit) {
    val habits by BodyBasics.habits.collectAsState()
    val drinks = (0..6).sumOf { habits[daysAgoString(it)]?.drinks ?: 0 }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("In dads it often looks like this", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        NewParentCare.DAD_SIGNS.forEach { Text("• $it", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(NewParentCare.DAD_NOTE, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
        if (drinks >= 10) {
            Spacer(Modifier.height(8.dp))
            Text("You've logged $drinks drinks this week. Drinking more is one of the most common ways depression shows up in dads.", color = NpRose.readable(), fontSize = 13.sp, lineHeight = 19.sp)
        }
        Text("Track drinks and late nights in Habits ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onHabits).padding(vertical = 10.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Help list
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun HelpListScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { NewParentCare.init(ctx) }
    val helpers by NewParentCare.helpers.collectAsState()
    var name by remember { mutableStateOf("") }
    DetailScreen("🤝 NEW PARENTS", "Your help list", "People have offered to help. This makes it easy to say yes: pick a job, and send a ready-made ask from your own phone.", NpRose, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Who has offered to help?", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.weight(1f))
                NpButton("Add", filled = true) { NewParentCare.addHelper(ctx, name); name = "" }
            }
        }
        if (helpers.isEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text("Think of family, friends, neighbors, people from church or work. Most people want to help but don't know how.", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 24.dp))
        }
        helpers.forEach { h ->
            Spacer(Modifier.height(12.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(h.name, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("Remove", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { NewParentCare.removeHelper(ctx, h.name) }.padding(8.dp))
                }
                Text("Good at:", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(6.dp))
                NewParentCare.TASKS.chunked(2).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        row.forEach { t ->
                            val on = t in h.tasks
                            Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (on) NpRose.copy(alpha = 0.16f) else BgSurface)
                                .border(1.dp, if (on) NpRose.copy(alpha = 0.5f) else NeutralOverlay(0.08f), RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button) { NewParentCare.toggleTask(ctx, h.name, t) }.heightIn(min = 44.dp).padding(8.dp),
                                contentAlignment = Alignment.Center) { Text(t, color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 15.sp) }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
                if (h.tasks.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    h.tasks.forEach { t ->
                        Text("Ask ${h.name} to ${t.replaceFirstChar { it.lowercase() }} ›", color = NpRose.readable(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button) { shareText(ctx, NewParentCare.askMessage(h.name, t)) }.padding(vertical = 8.dp))
                    }
                }
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Night shift plan
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NightShiftScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var bed by rememberSaveable { mutableIntStateOf(22 * 60) }
    var wake by rememberSaveable { mutableIntStateOf(6 * 60) }
    var breast by rememberSaveable { mutableStateOf(true) }
    val shifts = NewParentCare.nightShifts(bed, wake, breast)
    fun label(m: Int) = "%d:%02d %s".format(java.util.Locale.US, if ((m / 60) % 12 == 0) 12 else (m / 60) % 12, m % 60, if (m / 60 < 12) "am" else "pm")
    DetailScreen("🌙 NEW PARENTS", "Night shifts", "Two exhausted parents do worse than one rested one. Split the night so each of you gets one long, protected stretch of sleep.", NpRose, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            listOf(Triple("Night starts", bed) { v: Int -> bed = v }, Triple("Night ends", wake) { v: Int -> wake = v }).forEach { (l, v, set) ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                    Text(l, color = TextPrimary, fontSize = 15.sp, modifier = Modifier.weight(1f))
                    NpButton("−") { set((v - 30 + 1440) % 1440) }
                    Text(label(v), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.width(92.dp), textAlign = TextAlign.Center)
                    NpButton("+") { set((v + 30) % 1440) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NpButton("Breastfeeding", Modifier.weight(1f), filled = breast) { breast = true }
                NpButton("Bottle", Modifier.weight(1f), filled = !breast) { breast = false }
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader("Your plan")
        if (shifts.isEmpty()) Text("Make the night at least four hours long.", color = TextMuted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 24.dp))
        shifts.forEach { s ->
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()) {
                Text("${s.from} – ${s.to}: ${s.who} on duty", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(s.job, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
        if (shifts.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            NpButton("Send the plan to my partner", Modifier.padding(horizontal = 20.dp).fillMaxWidth(), filled = true) {
                shareText(ctx, "Our night plan:\n" + shifts.joinToString("\n") { "${it.from}–${it.to}: ${it.who} — ${it.job}" })
            }
            Spacer(Modifier.height(10.dp))
            Text("Tip: whoever is off duty sleeps somewhere they can't hear the baby, with earplugs or a fan on. Swap the order every few nights if that's fairer.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp))
        }
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Five-minute, one-handed sessions
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun NpSessionsScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    DetailScreen("🫶 NEW PARENTS", "Five minutes for you", "Short sessions you can do one-handed, even mid-feed: big text, tap anywhere for the next step.", NpRose, onBack) {
        Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            NewParentCare.SESSIONS.forEach { s ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                    .clickable(role = Role.Button) { onNavigate("np_session/${s.id}") }.padding(16.dp)) {
                    Text(s.title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(s.blurb, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
        }
    }
}

@Composable
fun NpSessionScreen(id: String, onBack: () -> Unit) {
    val s = NewParentCare.session(id) ?: return
    var step by rememberSaveable { mutableIntStateOf(0) }
    val last = step >= s.steps.size - 1
    Column(
        Modifier.fillMaxSize().background(BgDark)
            .clickable(role = Role.Button, onClickLabel = if (last) "Finish" else "Next step") { if (last) onBack() else step++ }
            .padding(horizontal = 28.dp).navigationBarsPadding()
    ) {
        Spacer(Modifier.height(52.dp))
        Text("← Back", color = TextMuted, fontSize = 14.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Text(s.title, color = NpRose.readable(), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(s.steps[step], color = TextPrimary, fontSize = 26.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            s.steps.indices.forEach { i -> Box(Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (i <= step) NpRose else NeutralOverlay(0.12f))) }
        }
        Text(if (last) "Tap to finish" else "Tap anywhere for the next step", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 28.dp))
    }
}

// ─────────────────────────────────────────────────────────────────────────────
// Safety plan
// ─────────────────────────────────────────────────────────────────────────────

@Composable
fun SafetyPlanScreen(onBack: () -> Unit, cycleGoal: com.holysteps.app.data.CycleGoal = com.holysteps.app.data.CycleGoal.WELLNESS, hasPostpartumChecks: Boolean = false) {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { NewParentCare.init(ctx) }
    val plan by NewParentCare.plan.collectAsState()
    val moods by NewParentCare.moods.collectAsState()
    // A general plan for everyone; the baby and midwife wording only in the new-parent season.
    val newParent = NewParentCare.safetyPlanIsForNewParent(cycleGoal, hasPostpartumChecks, moods.isNotEmpty())
    val sections = NewParentCare.safetySections(newParent)
    DetailScreen("🛟 YOUR SAFETY PLAN", "For the hardest moments", "Fill this in on a calmer day, so it's ready if a hard moment comes. Kept only on this phone, never uploaded or backed up.", NpRose, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text(NewParentCare.safetyWarning(newParent), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NpButton(com.holysteps.app.data.CrisisLine.CALL, Modifier.weight(1f), filled = true) { com.holysteps.app.data.CrisisLine.openDialer(ctx) }
                NpButton(com.holysteps.app.data.CrisisWords.FIND_HELPLINE, Modifier.weight(1f)) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(com.holysteps.app.data.CrisisLine.DIRECTORY)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            }
        }
        sections.forEachIndexed { i, (key, title) ->
            Spacer(Modifier.height(12.dp))
            var text by remember(key) { mutableStateOf(plan[key].orEmpty()) }
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("${i + 1}. $title", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 19.sp)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(value = text, onValueChange = { text = it.take(800); NewParentCare.setPlan(ctx, key, text) },
                    modifier = Modifier.fillMaxWidth(), minLines = 2)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("Tip: take a screenshot of this, or share it with someone you trust, so it's there when you need it most.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(8.dp))
        NpButton("Share my plan with someone I trust", Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            shareText(ctx, "My safety plan\n\n" + sections.joinToString("\n\n") { (k, t) -> "$t:\n${plan[k].orEmpty().ifBlank { "—" }}" } +
                "\n\nCrisis help: call your local emergency number, or reach out to a crisis line where you live.")
        }
    }
}
