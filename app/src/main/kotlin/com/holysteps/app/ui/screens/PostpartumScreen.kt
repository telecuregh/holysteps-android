package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.SectionHeader
import com.holysteps.app.ui.components.SubTabs
import com.holysteps.app.ui.components.ToolSection
import com.holysteps.app.ui.components.ToolItem
import androidx.compose.material.icons.filled.*
import com.holysteps.app.ui.theme.*

private val Rose = Color(0xFFF472B6)
private val Crisis = Color(0xFFEF4444)

/** Default tab: mothers see the mom view, men the partner view, everyone else the helper view. */
fun defaultPostpartumRole(state: AppState): Postpartum.Role = when (state.user.gender) {
    UserGender.MALE -> Postpartum.Role.PARTNER
    UserGender.FEMALE -> if (state.isPostMenopause()) Postpartum.Role.SUPPORTER else Postpartum.Role.MOM
    else -> Postpartum.Role.SUPPORTER
}

/**
 * New parents: postpartum mood for mothers, fathers and partners, and the people caring for them.
 * Free for everyone (it's a safety feature), works offline, and nothing on this screen leaves the phone.
 */
@Composable
fun PostpartumScreen(
    state: AppState,
    onBack: () -> Unit,
    onSaveCheck: (Postpartum.Check) -> Unit,
    onDeleteChecks: () -> Unit,
    onOpenBaby: () -> Unit = {},
    onNavigate: (String) -> Unit = {},
) {
    val faith = state.user.contentMode.isFaith
    var role by rememberSaveable { mutableStateOf(defaultPostpartumRole(state)) }
    var checking by remember { mutableStateOf(false) }
    var justSaved by remember { mutableStateOf<Postpartum.Check?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tab by rememberSaveable { mutableIntStateOf(0) }

    if (checking && role != Postpartum.Role.SUPPORTER) {
        SelfCheckDialog(
            role = role,
            onDone = { c -> onSaveCheck(c); justSaved = c; checking = false },
            onDismiss = { checking = false },
        )
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete your check-ins?") },
            text = { Text("This removes every mood check-in saved on this phone. It can't be undone.") },
            confirmButton = { TextButton(onClick = { onDeleteChecks(); justSaved = null; confirmDelete = false }) { Text("Delete", color = Crisis) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
        )
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
            Column {
                Text("👶 NEW PARENTS", color = Rose, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("After the baby arrives", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            }
        }

        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 32.dp)) {
            EmergencyStrip()
            Spacer(Modifier.height(12.dp))

            // Who is this for
            Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Postpartum.Role.values().forEach { r ->
                    val on = r == role
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                            .background(if (on) Rose.copy(alpha = 0.18f) else BgSurface)
                            .border(1.dp, if (on) Rose else Color.Transparent, RoundedCornerShape(12.dp))
                            .selectable(selected = on, role = Role.Tab, onClick = { role = r; justSaved = null })
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(r.emoji, fontSize = 20.sp)
                        Text(r.tab, color = if (on) TextPrimary else TextSecondary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, lineHeight = 14.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // Three short sections instead of one long page.
            SubTabs(listOf("Check in", "Support", "Learn"), tab, { tab = it }, accent = Rose)
            Spacer(Modifier.height(16.dp))

            when (tab) {
            0 -> {
                if (role != Postpartum.Role.SUPPORTER) {
                    SectionHeader(if (role == Postpartum.Role.MOM) "How are you, really?" else "How are you doing, Dad?")
                    DailyMoodCard(role, onFullCheck = { checking = true })
                    Spacer(Modifier.height(12.dp))
                    CheckCard(state, role, justSaved, onStart = { checking = true }, onDelete = { confirmDelete = true })
                    Spacer(Modifier.height(16.dp))
                }
                CheckupCard(state, role)
                Spacer(Modifier.height(16.dp))
            }
            1 -> {
                ToolSection("Get support", listOf(
                    ToolItem(Icons.Default.Groups, Rose, "Help list", "Say yes to people who offered: ready-made asks") { onNavigate("np_helpers") },
                    ToolItem(Icons.Default.Bedtime, Color(0xFF818CF8), "Night shifts", "Split the night so you both sleep") { onNavigate("np_nights") },
                    ToolItem(Icons.Default.SelfImprovement, Color(0xFF2DD4BF), "Five minutes for you", "One-handed sessions, even mid-feed") { onNavigate("np_sessions") },
                    ToolItem(Icons.Default.HealthAndSafety, Crisis, "Safety plan", "Ready for the hardest moments") { onNavigate("np_safety") },
                    ToolItem(Icons.Default.Forum, Color(0xFFF59E0B), "New parent circle", "A private group with parents you know") { onNavigate("cycle_circles") },
                    ToolItem(Icons.Default.ChildCare, Color(0xFF38BDF8), "Baby log", "Feeds, sleep and diapers") { onOpenBaby() },
                    ToolItem(Icons.Default.Thermostat, Color(0xFFF97316), "Temperature", "Fever check for you or your baby") { onNavigate("temperature") },
                ))
                Spacer(Modifier.height(16.dp))
                SectionHeader("Free help, any time")
                Column(
                    Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)
                ) {
                    localHelplines(Postpartum.HELP, androidx.compose.ui.platform.LocalContext.current.let { c -> remember { phoneCountryIso(c) } }).forEach { PostpartumHelpline(it) }
                }
                Spacer(Modifier.height(16.dp))
            }
            else -> {
                SectionHeader(when (role) {
                    Postpartum.Role.MOM -> "Taking care of you"
                    Postpartum.Role.PARTNER -> "Caring for her, and for you"
                    Postpartum.Role.SUPPORTER -> "How to really help"
                })
                TipsCard(when (role) {
                    Postpartum.Role.MOM -> Postpartum.MOM_TIPS
                    Postpartum.Role.PARTNER -> Postpartum.PARTNER_TIPS
                    Postpartum.Role.SUPPORTER -> Postpartum.SUPPORTER_TIPS
                })
                Spacer(Modifier.height(16.dp))
                if (role == Postpartum.Role.PARTNER) {
                    SectionHeader("Depression in dads")
                    DadSignsCard(onHabits = { onNavigate("habits") })
                    Spacer(Modifier.height(16.dp))
                }
                if (role != Postpartum.Role.MOM) {
                    SectionHeader("Signs she needs more help")
                    BulletCard(Postpartum.WARNING_SIGNS, "⚠️")
                    Spacer(Modifier.height(12.dp))
                    SectionHeader("How to ask")
                    BulletCard(Postpartum.HOW_TO_ASK, "💬")
                    Spacer(Modifier.height(16.dp))
                }
                SectionHeader(if (role == Postpartum.Role.MOM) "Body warning signs after birth" else "Her body: warning signs after birth")
                BulletCard(Postpartum.BODY_WARNING_SIGNS, "🚨")
                Spacer(Modifier.height(16.dp))
                SectionHeader("Baby blues, or something more?")
                Postpartum.CONDITIONS.forEach { ConditionCard(it) }
                Spacer(Modifier.height(16.dp))
                if (faith) {
                    SectionHeader("For your heart")
                    FaithCard(role)
                    Spacer(Modifier.height(16.dp))
                }
            }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "🔒 Your check-ins, daily moods and safety plan stay on this phone. They're never uploaded, and they aren't in backups. You choose if anything is shared. This is a self-check, not a diagnosis: only a doctor can diagnose postpartum depression.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 24.dp)
            )
        }
    }
}

@Composable
private fun EmergencyStrip() {
    val context = LocalContext.current
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(Crisis.copy(alpha = 0.12f)).border(1.dp, Crisis.copy(alpha = 0.4f), RoundedCornerShape(12.dp)).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The country's own emergency number (911 in the US, 112 in Ghana and most of the world).
        val emergency = remember { SafetyLogic.defaultEmergencyNumber(phoneCountryIso(context)) }
        Text(Postpartum.EMERGENCY.replace("call 911", "call $emergency"), color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        PillAction("Call $emergency", Crisis) { context.dialNumber(emergency) }
    }
}

@Composable
private fun CheckCard(state: AppState, role: Postpartum.Role, justSaved: Postpartum.Check?, onStart: () -> Unit, onDelete: () -> Unit) {
    val today = todayString()
    val mine = state.postpartumChecks.filter { it.role == role }
    val last = justSaved?.takeIf { it.role == role } ?: mine.lastOrNull()
    val due = Postpartum.dueForCheck(state.postpartumChecks, role, today)
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, Rose.copy(alpha = 0.3f), RoundedCornerShape(16.dp)).padding(14.dp)
    ) {
        Text(
            "11 quick questions about the last two weeks (the PHQ-9 and GAD-2 that many doctors use after a birth). About 2 minutes, private, and you can show the result to your doctor.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        last?.let { c ->
            val r = Postpartum.result(c)
            Spacer(Modifier.height(12.dp))
            ResultBlock(c, r)
        }
        if (mine.size >= 2) {
            Spacer(Modifier.height(10.dp))
            Text("Your check-ins", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            mine.takeLast(6).forEach { c ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    Text(ppDate(c.date), color = TextSecondary, fontSize = 12.sp, modifier = Modifier.width(110.dp))
                    Text("Mood ${c.depression}/27 · Worry ${c.anxiety}/6${if (c.selfHarm) " · ⚠️" else ""}", color = TextPrimary, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Rose)) {
                Text(if (last == null) "Start check-in" else if (due) "Check in again" else "Check in now", color = Color.White, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.width(12.dp))
            if (last != null && !due) Text("Next suggested ${ppDate(SeasonDates.plusDays(last.date, 14))}", color = TextMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            else Spacer(Modifier.weight(1f))
            if (mine.isNotEmpty()) TextButton(onClick = onDelete) { Text("Delete", color = TextMuted, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun ResultBlock(c: Postpartum.Check, r: Postpartum.Result) {
    val context = LocalContext.current
    val tone = when (r.urgency) {
        Postpartum.Urgency.CRISIS -> Crisis
        Postpartum.Urgency.TODAY -> Crisis
        Postpartum.Urgency.THIS_WEEK -> GoldPrimary
        Postpartum.Urgency.WATCH -> PurplePrimary
        Postpartum.Urgency.OK -> Color(0xFF10B981)
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(tone.copy(alpha = 0.14f))
            .border(1.dp, tone.copy(alpha = 0.45f), RoundedCornerShape(12.dp)).padding(12.dp)
    ) {
        Text(r.headline, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("${ppDate(c.date)} · Mood ${c.depression}/27 (${r.level.label.lowercase()}) · Worry ${c.anxiety}/6${if (r.anxious) " (high)" else ""}",
            color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(6.dp))
        r.advice.forEach { Text("• $it", color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 2.dp)) }
        if (r.urgency == Postpartum.Urgency.CRISIS || r.urgency == Postpartum.Urgency.TODAY) {
            Spacer(Modifier.height(8.dp))
            val country = remember { phoneCountryIso(context) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (CrisisLine.has988(country)) {
                    PillAction("Call 988", Crisis) { context.dialNumber("988") }
                    PillAction("Text 988", Crisis) { context.textNumber("988") }
                    PillAction("Call TLC-MAMA", Rose) { context.dialNumber("18338526262") }
                } else {
                    // 988 and TLC-MAMA only answer in the US: the local emergency number and verified local lines instead.
                    val emergency = SafetyLogic.defaultEmergencyNumber(country)
                    PillAction("Call $emergency", Crisis) { context.dialNumber(emergency) }
                    PillAction("Find a helpline", Rose) { context.openUrl(CrisisLine.DIRECTORY) }
                }
            }
        }
    }
}

@Composable
private fun SelfCheckDialog(role: Postpartum.Role, onDone: (Postpartum.Check) -> Unit, onDismiss: () -> Unit) {
    val questions = Postpartum.PHQ9 + Postpartum.GAD2
    val answers = remember { mutableStateListOf<Int>().apply { repeat(questions.size) { add(-1) } } }
    var index by remember { mutableIntStateOf(0) }
    val q = questions[index]
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Question ${index + 1} of ${questions.size}", color = TextMuted, fontSize = 12.sp)
                Text("Over the last 2 weeks, how often have you been bothered by:", fontSize = 14.sp, fontWeight = FontWeight.Normal)
            }
        },
        text = {
            Column {
                Text(q, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp)
                if (index == 2 || index == 3) {
                    Text(Postpartum.SLEEP_NOTE, fontSize = 12.sp, fontStyle = FontStyle.Italic, lineHeight = 16.sp, modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.height(10.dp))
                Postpartum.ANSWERS.forEachIndexed { i, label ->
                    val on = answers[index] == i
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (on) Rose.copy(alpha = 0.18f) else Color.Transparent)
                            .selectable(selected = on, role = Role.RadioButton, onClick = { answers[index] = i })
                            .padding(vertical = 8.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = on, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = Rose))
                        Spacer(Modifier.width(8.dp))
                        Text(label, fontSize = 14.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = answers[index] >= 0, onClick = {
                if (index < questions.lastIndex) index++
                else onDone(Postpartum.Check(todayString(), role, answers.take(9).toList(), answers.drop(9).toList()))
            }) { Text(if (index < questions.lastIndex) "Next" else "See result", color = if (answers[index] >= 0) Rose else TextMuted) }
        },
        dismissButton = {
            TextButton(onClick = { if (index > 0) index-- else onDismiss() }) { Text(if (index > 0) "Back" else "Cancel") }
        },
    )
}

@Composable
private fun TipsCard(tips: List<String>) = BulletCard(tips, "✓")

@Composable
private fun BulletCard(items: List<String>, mark: String) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)) {
        items.forEach {
            Row(Modifier.padding(vertical = 4.dp)) {
                Text(mark, color = Rose, fontSize = 13.sp, modifier = Modifier.width(22.dp))
                Text(it, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

@Composable
private fun ConditionCard(c: Postpartum.Condition) {
    var open by rememberSaveable(c.title) { mutableStateOf(false) }
    val emergency = c.emoji == "🚨"
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(if (emergency) Crisis.copy(alpha = 0.10f) else BgSurface)
            .clickable(onClickLabel = if (open) "Hide" else "Read more") { open = !open }.padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(c.emoji, fontSize = 16.sp)
            Spacer(Modifier.width(8.dp))
            Text(c.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(if (open) "−" else "+", color = TextMuted, fontSize = 16.sp)
        }
        if (open || emergency) {
            Spacer(Modifier.height(6.dp))
            Text(c.body, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun FaithCard(role: Postpartum.Role) {
    val v = Postpartum.VERSES.getValue(role)
    Column(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(PurplePrimary.copy(alpha = 0.10f)).padding(14.dp)
    ) {
        Text("“${v.text}”", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
        Text("— ${v.ref}", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        Text("“${Postpartum.COMFORT.text}”", color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp, fontStyle = FontStyle.Italic)
        Text("— ${Postpartum.COMFORT.ref}", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(12.dp))
        Text("🙏 A prayer", color = PurpleText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(Postpartum.PRAYERS.getValue(role), color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        Text(Postpartum.FAITH_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun PostpartumHelpline(h: FreedomHelpline) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(h.name, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(h.detail, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            h.call?.let { n -> PillAction("Call", PurplePrimary) { context.dialNumber(n) } }
            h.text?.let { n -> PillAction("Text", PurplePrimary) { context.textNumber(n) } }
            h.web?.let { u -> PillAction("Website", PurplePrimary) { context.openUrl(u) } }
        }
    }
}

@Composable
private fun PillAction(label: String, tone: Color, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(10.dp)).background(tone.copy(alpha = 0.16f))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp)
    ) { Text(label, color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
}

private fun Context.dialNumber(number: String) =
    runCatching { startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

private fun Context.textNumber(number: String) =
    runCatching { startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

private fun Context.openUrl(url: String) =
    runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

/** Small entry card for the Cycle, Men's Wellness and Vitality tabs. */
@Composable
fun NewParentsEntryCard(title: String, subtitle: String, sidePadding: androidx.compose.ui.unit.Dp = 20.dp, onOpen: () -> Unit) {
    Row(
        Modifier.padding(horizontal = sidePadding).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(Rose.copy(alpha = 0.10f)).border(1.dp, Rose.copy(alpha = 0.3f), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onOpen).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("👶", fontSize = 22.sp)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(subtitle, color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Text("›", color = TextMuted, fontSize = 20.sp)
    }
}

private fun ppDate(ymd: String): String = runCatching {
    val f = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
    java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US).format(f.parse(ymd)!!)
}.getOrDefault(ymd)
