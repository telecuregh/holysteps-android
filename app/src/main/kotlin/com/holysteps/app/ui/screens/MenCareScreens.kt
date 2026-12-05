package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.net.Uri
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
import java.time.LocalDate

private val Red = Color(0xFFF43F5E)
private val Amber = Color(0xFFF59E0B)

@Composable
private fun Chip(label: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.clip(RoundedCornerShape(12.dp))
        .background(if (on) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
        .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(label, color = if (on) TextPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

private fun date(e: Long) = LocalDate.ofEpochDay(e).let { "${it.monthValue}/${it.dayOfMonth}/${it.year}" }

@Composable
private fun Expandable(emoji: String, title: String, lines: List<String>, accent: Color = HarmonyGoldEdge) {
    var open by remember { mutableStateOf(false) }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(Modifier.clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Text("$emoji $title", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(if (open) "−" else "+", color = accent, fontSize = 18.sp)
        }
        if (open) lines.forEach { Text(it, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
fun EmergencyCard() {
    val ctx = LocalContext.current
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("🚨 Call your local emergency number now for", color = Red, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Heart attack: chest pressure or pain; pain in the arm, back, neck or jaw; shortness of breath; cold sweat, nausea or lightheadedness.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text("Stroke — BE FAST: Balance loss, Eyes (vision loss), Face drooping, Arm weakness, Speech trouble, Time to call emergency services.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(4.dp))
        Text("Blood pressure above 180 and/or 120 with chest pain, shortness of breath, back pain, numbness, weakness, vision change or trouble speaking. No symptoms? Recheck in 5 minutes and call your doctor.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(8.dp))
        Chip("📞 Call emergency services", false) { com.holysteps.app.data.CrisisLine.openDialer(ctx) }
        Text("Source: American Heart Association", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(10.dp))
}

/** Checkups and vaccines by age, monthly self-checks, and warning signs. */
@Composable
fun MenCareScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    MenCare.version.collectAsState().value
    LaunchedEffect(state.user.birthYear) {
        if (state.user.birthYear > 0) MenCare.setBirthYear(ctx, state.user.birthYear)
        if (MenCare.flag(ctx, "women")) MenCare.setFlag(ctx, "women", false)
        MenCare.schedule(ctx)
    }
    val today = MenCare.today()
    val year = MenCare.birthYear(ctx, state.user.birthYear)
    val p = MenCare.profile(ctx, state.user.birthYear)

    DetailScreen("🛡️ MEN'S HEALTH", "Checkups & self-checks", "What's due for your age, private on your phone. Information, not a diagnosis — your doctor knows your full picture.", PurplePrimary, onBack) {
        EmergencyCard()

        // About you
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("About you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (year > 0) "Born ${year} · age ${LocalDate.now().year - year}" else "Add your birth year to see what's due",
                    color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Chip("−", false) { MenCare.setBirthYear(ctx, (if (year > 0) year else 1985) - 1) }
                Chip("+", false) { MenCare.setBirthYear(ctx, minOf(LocalDate.now().year - 15, (if (year > 0) year else 1985) + 1)) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Optional — only changes which checks show:", color = TextMuted, fontSize = 11.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Ever smoked", MenCare.flag(ctx, "smoked")) { MenCare.setFlag(ctx, "smoked", !MenCare.flag(ctx, "smoked")) }
                Chip("20+ pack-years, quit < 15 yrs or still smoke", MenCare.flag(ctx, "heavy")) { val v = !MenCare.flag(ctx, "heavy"); MenCare.setFlag(ctx, "heavy", v); if (v) MenCare.setFlag(ctx, "smoked", true) }
                Chip("Black, or dad/brother had prostate cancer", MenCare.flag(ctx, "prostate_risk")) { MenCare.setFlag(ctx, "prostate_risk", !MenCare.flag(ctx, "prostate_risk")) }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (p != null) {
            listOf(false to "Checkups", true to "Vaccines").forEach { (vax, header) ->
                SectionHeader(header)
                MenCareRules.ALL.filter { it.vaccine == vax && it.applies(p) }
                    .sortedBy { MenCareRules.status(MenCareRules.nextDue(it, p, MenCare.done(ctx, it.id), today), today).ordinal }
                    .forEach { r ->
                        val done = MenCare.done(ctx, r.id)
                        val next = MenCareRules.nextDue(r, p, done, today)
                        val st = MenCareRules.status(next, today)
                        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${r.emoji} ${r.title}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(when {
                                        done <= 0L -> "Not logged yet"
                                        next == null -> "Done ${date(done)} · once is enough"
                                        st == MenCareRules.Status.DUE -> "Due — last ${date(done)}"
                                        else -> "Next ${date(next)} · last ${date(done)}"
                                    }, color = when (st) { MenCareRules.Status.DUE -> Amber; MenCareRules.Status.SOON -> HarmonyGoldEdge; else -> GreenText }, fontSize = 11.sp)
                                }
                                if (done > 0L && st != MenCareRules.Status.DUE) Text("Undo", color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.clearDone(ctx, r.id) }.padding(end = 8.dp))
                                Chip("Done", false) { MenCare.markDone(ctx, r.id) }
                            }
                            Text(r.what, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                            r.note?.let { Text(it, color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp) }
                            if (r.id == "colon") Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MenCareRules.COLON_TESTS.forEach { (label, yrs) -> Chip(label, p.colonEvery == yrs) { MenCare.setColonEvery(ctx, yrs) } }
                            }
                            Text(r.source, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
            }
            Text("Rules as of ${MenCareRules.VERSION}. National guidance is being updated — your doctor has the latest.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(10.dp))
        }

        SectionHeader("Monthly self-checks")
        listOf(
            Triple("testes", "🥚 Testicular check", "After a warm shower, roll each testicle gently between thumb and fingers. Most common at ages 15–35. See a doctor for a lump (often painless), swelling, heaviness or a dull ache. Caught early, it's almost always curable."),
            Triple("skin", "🔆 Skin check", "Head to toe, with a mirror or your partner's help for your back. ABCDE: Asymmetry, uneven Border, more than one Color, Diameter bigger than a pencil eraser, Evolving (changing). Men are more likely than women to die of melanoma — get any changing spot looked at."),
        ).forEach { (id, title, how) ->
            val ok = MenCare.selfCheckThisMonth(ctx, id)
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (ok) Text("✓ This month · Undo", color = GreenText, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.undoSelfCheck(ctx, id) }.padding(4.dp))
                    else Chip("Done", false) { MenCare.markSelfCheck(ctx, id) }
                }
                Text(how, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        if (MenCare.remindersOn(ctx)) com.holysteps.app.ui.components.ReminderPermissionBanner(channelId = com.holysteps.app.data.ReminderChannels.CYCLE_CARE)
        Row(Modifier.padding(horizontal = 20.dp)) {
            Text(if (MenCare.remindersOn(ctx)) "🔔 Monthly check-in reminder on (first Saturday, 10 AM)" else "🔕 Monthly check-in reminder off",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.setRemindersOn(ctx, !MenCare.remindersOn(ctx)) })
        }
        Spacer(Modifier.height(14.dp))

        SectionHeader("Know the warning signs")
        Expandable("😴", "Snoring & sleep apnea", listOf(
            "Talk to your doctor if you have loud snoring with pauses, choking or gasping in sleep; feel sleepy during the day or doze off driving; wake with headaches; get up often at night to urinate; or have high blood pressure.",
            "Sleep apnea is common in men and treatable. A phone or tracker can't diagnose it — a sleep test can.",
            "Source: American Academy of Sleep Medicine"))
        Expandable("❤️", "Erection trouble can be a heart signal", listOf(
            "Erection problems often show up 3–5 years before heart disease, because the same small blood vessels are affected.",
            "It's common and nothing to be ashamed of. Mention it at your next checkup and ask for a heart-risk check (blood pressure, cholesterol, blood sugar).",
            "Skip online pill sellers — a doctor can treat both the cause and the symptom safely.",
            "Sources: peer-reviewed reviews; ACC 2024"))
        Expandable("🔋", "Low testosterone", listOf(
            "Possible signs: low sex drive, fewer morning erections, low energy, low mood, losing muscle, gaining belly fat.",
            "Only a doctor can diagnose it — it takes symptoms plus repeated early-morning blood tests. Sleep, weight, alcohol and some medicines can lower it, and fixing those often helps.",
            "Be careful with \"T-booster\" supplements: they aren't FDA-approved to treat low testosterone."))
        Expandable("🧠", "When stress is more than stress", listOf(
            "In men, depression often looks like anger, irritability, working nonstop, risk-taking, drinking more, or aches with no clear cause.",
            "It's treatable. Take the private check-in, and talk to your doctor — or someone you trust.",
            "Thinking about ending your life? Call your local emergency number now, or reach out to a crisis line where you live."))
        Primary("Take the 1-minute mood check-in") { onNavigate("men_mood") }
    }
}

@Composable
private fun Primary(label: String, onClick: () -> Unit) {
    Box(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(HarmonyGoldButton)
        .clickable(onClick = onClick).padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
        Text(label, color = Color(0xFF1A1206), fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
    Spacer(Modifier.height(10.dp))
}

@Composable
fun CrisisBox() {
    val ctx = LocalContext.current
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("You don't have to carry this alone", color = Red, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("If you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live.",
            color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("📞 Call emergency services", false, Modifier.weight(1f)) { com.holysteps.app.data.CrisisLine.openDialer(ctx) }
            Chip("Find a helpline", false, Modifier.weight(1f)) { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(com.holysteps.app.data.CrisisLine.DIRECTORY))) } }
        }
    }
    Spacer(Modifier.height(10.dp))
}

/** PHQ-2, then PHQ-9 if it's positive. Any answer above "Not at all" on item 9 shows the crisis box at once. */
@Composable
fun MenMoodScreen(faith: Boolean, onBack: () -> Unit) {
    val ctx = LocalContext.current
    MenCare.version.collectAsState().value
    val answers = remember { mutableStateListOf<Int?>(*arrayOfNulls(9)) }
    var full by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf<Int?>(null) }
    val shown = if (full) 9 else 2
    val last = MenCare.moodHistory(ctx).lastOrNull()

    DetailScreen("🧠 MIND", "Mood check-in", "Over the last 2 weeks, how often have you been bothered by the following? Private — it stays on your phone.", Color(0xFFA78BFA), onBack) {
        last?.let { (d, s) -> Text("Last check-in ${date(d)}: ${PHQ.band(s)} ($s)", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp)) }
        Spacer(Modifier.height(8.dp))
        for (i in 0 until shown) {
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("${i + 1}. ${PHQ.ITEMS[i]}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp)
                Spacer(Modifier.height(6.dp))
                PHQ.ANSWERS.chunked(2).forEachIndexed { row, pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        pair.forEachIndexed { j, a -> val v = row * 2 + j; Chip(a, answers[i] == v, Modifier.weight(1f)) { answers[i] = v; saved = null } }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            if (i == 8 && (answers[8] ?: 0) > 0) CrisisBox()
        }
        val answered = (0 until shown).all { answers[it] != null }
        if (answered && saved == null) {
            val a = answers.map { it ?: 0 }
            if (!full && PHQ.phq2Positive(a)) {
                Text("Thanks for being honest. A few more questions will give a clearer picture.", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(8.dp))
                Primary("Continue (7 more)") { full = true }
            } else {
                Primary("See my result") { val s = if (full) a.sum() else a.take(2).sum(); MenCare.saveMood(ctx, s); saved = s }
            }
        }
        saved?.let { s ->
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                if (!full) {
                    Text("✓ Doing okay", color = GreenText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text("Nothing here points to depression right now. Check in again next month — or any time things feel heavy.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                } else {
                    Text("${PHQ.band(s)} · $s of 27", color = if (s >= 10) Amber else TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(when {
                        s >= 20 -> "This is a lot to carry. Please see a doctor or counselor this week — depression at this level responds well to treatment."
                        s >= 10 -> "This suggests depression that's worth treating. Book a visit with your doctor or a counselor, and tell someone you trust."
                        s >= 5 -> "Some mild symptoms. Sleep, movement, sunlight and time with people help. If it lasts or grows, talk to your doctor."
                        else -> "Few symptoms right now. Keep doing what's working."
                    }, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    Text("This is a screening, not a diagnosis (PHQ-9).", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            if (full && s >= 10 && (answers[8] ?: 0) == 0) CrisisBox()
            if (faith) Text("\"Come to me, all you who are weary and burdened, and I will give you rest.\" — Matthew 11:28", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp))
        }
    }
}

/** Women's checkups and vaccines by age, monthly self-checks and warning signs. Same storage and layout as the men's. */
@Composable
fun WomenCareScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    MenCare.version.collectAsState().value
    LaunchedEffect(state.user.birthYear) {
        if (state.user.birthYear > 0) MenCare.setBirthYear(ctx, state.user.birthYear)
        if (!MenCare.flag(ctx, "women")) MenCare.setFlag(ctx, "women", true)
        MenCare.schedule(ctx)
    }
    val today = MenCare.today()
    val year = MenCare.birthYear(ctx, state.user.birthYear)
    val p = MenCare.profile(ctx, state.user.birthYear)

    DetailScreen("🌸 WOMEN'S HEALTH", "Checkups & self-checks", "What's due for your age, private on your phone. Information, not a diagnosis — your doctor knows your full picture.", PinkCycle, onBack) {
        EmergencyCard()

        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("About you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(if (year > 0) "Born ${year} · age ${LocalDate.now().year - year}" else "Add your birth year to see what's due",
                    color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Chip("−", false) { MenCare.setBirthYear(ctx, (if (year > 0) year else 1985) - 1) }
                Chip("+", false) { MenCare.setBirthYear(ctx, minOf(LocalDate.now().year - 15, (if (year > 0) year else 1985) + 1)) }
            }
            Spacer(Modifier.height(6.dp))
            Text("Optional — only changes which checks show:", color = TextMuted, fontSize = 11.sp)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Chip("Ever smoked", MenCare.flag(ctx, "smoked")) { MenCare.setFlag(ctx, "smoked", !MenCare.flag(ctx, "smoked")) }
                Chip("20+ pack-years, quit < 15 yrs or still smoke", MenCare.flag(ctx, "heavy")) { val v = !MenCare.flag(ctx, "heavy"); MenCare.setFlag(ctx, "heavy", v); if (v) MenCare.setFlag(ctx, "smoked", true) }
                Chip("Past menopause, with a bone risk (thin, smoker, steroids, parent broke a hip)", MenCare.flag(ctx, "bone_risk")) { MenCare.setFlag(ctx, "bone_risk", !MenCare.flag(ctx, "bone_risk")) }
            }
        }
        Spacer(Modifier.height(10.dp))

        if (p != null) {
            listOf(false to "Checkups", true to "Vaccines").forEach { (vax, header) ->
                SectionHeader(header)
                MenCareRules.WOMEN.filter { it.vaccine == vax && it.applies(p) }
                    .sortedBy { MenCareRules.status(MenCareRules.nextDue(it, p, MenCare.done(ctx, it.id), today), today).ordinal }
                    .forEach { r ->
                        val done = MenCare.done(ctx, r.id)
                        val next = MenCareRules.nextDue(r, p, done, today)
                        val st = MenCareRules.status(next, today)
                        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("${r.emoji} ${r.title}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    Text(when {
                                        done <= 0L -> "Not logged yet"
                                        next == null -> "Done ${date(done)} · once is enough"
                                        st == MenCareRules.Status.DUE -> "Due — last ${date(done)}"
                                        else -> "Next ${date(next)} · last ${date(done)}"
                                    }, color = when (st) { MenCareRules.Status.DUE -> Amber; MenCareRules.Status.SOON -> HarmonyGoldEdge; else -> GreenText }, fontSize = 11.sp)
                                }
                                if (done > 0L && st != MenCareRules.Status.DUE) Text("Undo", color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.clearDone(ctx, r.id) }.padding(end = 8.dp))
                                Chip("Done", false) { MenCare.markDone(ctx, r.id) }
                            }
                            Text(r.what, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
                            r.note?.let { Text(it, color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp) }
                            if (r.id == "colon") Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                MenCareRules.COLON_TESTS.forEach { (label, yrs) -> Chip(label, p.colonEvery == yrs) { MenCare.setColonEvery(ctx, yrs) } }
                            }
                            Text(r.source, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 2.dp))
                        }
                        Spacer(Modifier.height(8.dp))
                    }
            }
            Text("Rules as of ${MenCareRules.VERSION}. National guidance is being updated — your doctor has the latest.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp))
            Spacer(Modifier.height(10.dp))
        }

        SectionHeader("Monthly self-checks")
        listOf(
            Triple("breast", "🎗️ Know your breasts", "Get to know how your breasts normally look and feel, so you notice a change. See a doctor for a new lump, skin dimpling or puckering, nipple changes or discharge, redness, or swelling in the breast or armpit."),
            Triple("skin", "🔆 Skin check", "Head to toe, with a mirror for your back. ABCDE: Asymmetry, uneven Border, more than one Color, Diameter bigger than a pencil eraser, Evolving (changing). See a doctor for a spot that changes, bleeds or won't heal."),
        ).forEach { (id, title, how) ->
            val ok = MenCare.selfCheckThisMonth(ctx, id)
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    if (ok) Text("✓ This month · Undo", color = GreenText, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.undoSelfCheck(ctx, id) }.padding(4.dp))
                    else Chip("Done", false) { MenCare.markSelfCheck(ctx, id) }
                }
                Text(how, color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(8.dp))
        }
        if (MenCare.remindersOn(ctx)) com.holysteps.app.ui.components.ReminderPermissionBanner(channelId = com.holysteps.app.data.ReminderChannels.CYCLE_CARE)
        Row(Modifier.padding(horizontal = 20.dp)) {
            Text(if (MenCare.remindersOn(ctx)) "🔔 Monthly check-in reminder on (first Saturday, 10 AM)" else "🔕 Monthly check-in reminder off",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.clickable { MenCare.setRemindersOn(ctx, !MenCare.remindersOn(ctx)) })
        }
        Spacer(Modifier.height(14.dp))

        SectionHeader("Know the warning signs")
        Expandable("❤️", "Heart attack signs in women", listOf(
            "Chest pain or pressure is still the most common sign, but women more often also have shortness of breath, nausea or vomiting, a cold sweat, lightheadedness, or pain in the back, jaw, neck or arm.",
            "Some feel unusual tiredness for days before. Don't wait it out: call your local emergency number.",
            "Source: American Heart Association"))
        Expandable("🧠", "When stress is more than stress", listOf(
            "Feeling down, empty or on edge most days for two weeks or more, losing interest in things you enjoy, or sleep and appetite changes can be depression. After a baby, and around menopause, it's more common.",
            "It's treatable. Take the private check-in, and talk to your doctor — or someone you trust.",
            "Thinking about ending your life? Call your local emergency number now, or reach out to a crisis line where you live."))
        Primary("Take the 1-minute mood check-in") { onNavigate("men_mood") }
    }
}
