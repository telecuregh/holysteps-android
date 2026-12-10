package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Teen Mode's screens (ages 13–17, Phase 1 "solo"): the neutral age gate, the "What's in Teen Mode?" page, the teen
 * Home, My Cycle (on this phone only), Teen Body & Mind, the content packs (Grace for Teens, seasons, Exam Week,
 * Teen Sleep, Phone Fast, Walk & Pray), youth-group codes, plans through Google Play and the Family plan seat.
 * Texts follow audit/teen-legal-drafts.md word for word where it has them (§1 gate, §2 explainer, §8 crisis).
 */

/** Off until Phase 2 (a lawyer's sign-off and the parent link). While off, nothing of Parent Companion is shown. */
object TeenFlags {
    const val PARENT_COMPANION = false
}

// ── Shared bits ─────────────────────────────────────────────────────────────

@Composable
private fun TeenCard(title: String, body: String? = null, emoji: String = "", onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit = {}) {
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().let { if (onClick != null) it.clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick) else it }) {
        Text((if (emoji.isNotBlank()) "$emoji  " else "") + tr(title), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        if (body != null) {
            Spacer(Modifier.height(4.dp))
            Text(body, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
        }
        content()
    }
}

@Composable
private fun Bullets(lines: List<String>) {
    lines.forEach { Text("• " + tr(it), color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp)) }
}

@Composable
private fun TeenButton(label: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
        shape = RoundedCornerShape(14.dp)) { Text(label, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
}

/** The non-crisis help line for teens (teen-legal-drafts.md §8). No numbers. */
const val TEEN_HELP_LINE = "It might help to talk to a parent, a trusted adult, a school nurse or counselor, or your doctor."

/** Opens the phone's share sheet with [text] (Share with a parent, milestones). Nothing goes through HolySteps. */
fun teenShareText(ctx: android.content.Context, text: String, title: String = "Share") {
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT, tr(text))
    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, tr(title)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

// ── 1. The neutral age gate ─────────────────────────────────────────────────

/**
 * First launch for everyone, and once for people who had the app before Teen Mode. The store's signal is asked first
 * (Google Play Age Signals); the date picker shows only when Play has no age to share. The picker starts empty: no
 * default year, no "you must be 13" hint before the answer. Only the band is kept.
 */
@Composable
fun AgeGateScreen(onAdult: () -> Unit, onTeen: () -> Unit, onClose: () -> Unit) {
    val ctx = LocalContext.current
    val activity = ctx as? android.app.Activity ?: (ctx as? android.content.ContextWrapper)?.baseContext as? android.app.Activity
    var phase by rememberSaveable { mutableStateOf(if (TeenMode.under13Blocked(ctx)) "under13" else "checking") }
    var signalOutcome by remember { mutableStateOf<AgeGate.Outcome?>(null) }

    fun apply(o: AgeGate.Outcome, src: String) {
        when (o) {
            AgeGate.Outcome.UNDER_13 -> { TeenMode.blockUnder13(ctx); phase = "under13" }
            AgeGate.Outcome.TEEN -> { TeenMode.setBand(ctx, AgeBand.TEEN, src); phase = "teen" }
            AgeGate.Outcome.ADULT -> { if (TeenMode.setBand(ctx, AgeBand.ADULT, src)) onAdult() else phase = "teen" }
        }
    }

    LaunchedEffect(Unit) {
        if (phase != "checking") return@LaunchedEffect
        val r = AgeSignals.check(ctx, activity)
        TeenMode.parentDeclined = (r as? AgeSignals.Result.Range)?.declined == true
        val o = AgeSignals.outcome(r)
        TeenMode.signalSaysMinor = o == AgeGate.Outcome.TEEN || o == AgeGate.Outcome.UNDER_13
        signalOutcome = o
        phase = when {
            o != null -> { apply(o, "store"); phase }
            r is AgeSignals.Result.VerificationRequired -> "verify"
            else -> "ask"
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(top = 72.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        when (phase) {
            "checking" -> { CircularProgressIndicator(); }
            "verify" -> {
                Title("Confirm your age in Google Play")
                Para("Where you live, app stores share an age range with apps. Open the Play Store to confirm your age, then come back.")
                TeenButton("Open the Play Store") {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=${ctx.packageName}")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                TextButton(onClick = { phase = "ask" }) { Text("Enter my date of birth instead", color = PurpleText) }
            }
            "ask" -> BirthPicker { y, m ->
                val today = LocalDate.now()
                val typed = AgeGate.fromBirth(y, m, today.year, today.monthValue) ?: return@BirthPicker false
                // The signal wins: a minor signal is never overridden by a typed adult date.
                val o = AgeGate.combine(signalOutcome, typed) ?: return@BirthPicker false
                apply(o, "gate")
                true
            }
            "under13" -> {
                Title("HolySteps is for ages 13 and up.")
                Para("Thanks for your interest. When you're older, we'd love to have you.")
                TeenButton("OK", onClick = onClose)
            }
            "teen" -> {
                if (TeenMode.parentDeclined) {
                    Title("A parent hasn't approved this yet")
                    Para("Google Play says a parent or guardian declined this version of HolySteps. Ask them to approve it in Family Link, then open HolySteps again.")
                    TeenButton("OK", onClick = onClose)
                } else {
                    Title("You're all set with Teen Mode.")
                    Para("Teen Mode keeps HolySteps private and focused on you: Bible, prayer, walks, your cycle and topics picked for teens. Some features are for adults, and others need a parent later.")
                    TeenButton("Let's go", onClick = onTeen)
                    var explain by remember { mutableStateOf(false) }
                    TextButton(onClick = { explain = true }) { Text("What's in Teen Mode?", color = PurpleText) }
                    if (explain) Column { TeenExplainerBody() }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(text, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = 28.dp).semantics { heading() })
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun Para(text: String) {
    Text(text, color = TextSecondary, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp, vertical = 6.dp))
}

/** Month and year only, both empty to start. [onSubmit] returns false for an impossible date. */
@Composable
private fun BirthPicker(onSubmit: (Int, Int) -> Boolean) {
    var month by rememberSaveable { mutableStateOf(0) }
    var year by rememberSaveable { mutableStateOf(0) }
    var bad by remember { mutableStateOf(false) }
    val months = remember { (1..12).map { java.time.Month.of(it).getDisplayName(java.time.format.TextStyle.FULL, if (com.holysteps.app.i18n.I18n.spanish) Locale("es") else Locale.US) } }
    Title("Welcome to HolySteps")
    Para("To set things up for you, please enter your date of birth.")
    Row(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        var mOpen by remember { mutableStateOf(false) }
        var yOpen by remember { mutableStateOf(false) }
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { mOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(if (month == 0) "Month ▾" else months[month - 1] + " ▾", color = TextPrimary) }
            DropdownMenu(expanded = mOpen, onDismissRequest = { mOpen = false }) {
                months.forEachIndexed { i, name -> DropdownMenuItem(text = { Text(name) }, onClick = { month = i + 1; mOpen = false; bad = false }) }
            }
        }
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { yOpen = true }, modifier = Modifier.fillMaxWidth()) { Text(if (year == 0) "Year ▾" else "$year ▾", color = TextPrimary) }
            DropdownMenu(expanded = yOpen, onDismissRequest = { yOpen = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                AgeGate.yearChoices(LocalDate.now().year).forEach { y -> DropdownMenuItem(text = { Text("$y") }, onClick = { year = y; yOpen = false; bad = false }) }
            }
        }
    }
    if (bad) Text("Please check the month and year.", color = HarmonyAccent, fontSize = 13.sp)
    TeenButton("Continue", enabled = month != 0 && year != 0) { bad = !onSubmit(year, month) }
    Text("We use this only to set up the right experience, then keep just your age group. Your birth date isn't stored.",
        color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp, vertical = 8.dp))
}

/** "Teen Mode doesn't use an account": a phone signed in to an account signs out to continue (nothing on it is erased). */
@Composable
fun TeenSignOutDialog() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = {},
        title = { Text("Teen Mode doesn't use an account") },
        text = { Text("This phone is signed in to a HolySteps account. To use Teen Mode, sign out of it here. Everything on this phone stays. A parent can ask HolySteps support to delete the old account.") },
        confirmButton = { TextButton(enabled = !busy, onClick = { busy = true; scope.launch { TeenMode.signOutForTeenMode(ctx); busy = false } }) { Text(if (busy) "Signing out…" else "Sign out and continue") } })
}

// ── 2. "What's in Teen Mode?" ───────────────────────────────────────────────

@Composable
private fun TeenExplainerBody() {
    TeenCard("Made for ages 13–17. Private by design.")
    TeenCard("What you get") { Bullets(listOf(
        "Bible, reading plans, devotionals, prayer and teen sermons",
        "Walks, steps, workouts and Form Coach",
        "My Cycle: log your period and symptoms, learn what's normal, and get tips for cramps and PMS",
        "Teen Body & Mind: puberty, your first period, body image, school stress, sleep and friendships",
        "Sleep sounds, music and calm breathing")) }
    TeenCard("How we keep it private") { Bullets(listOf(
        "Your cycle, journal and health notes stay on this phone. We never see them.",
        "No ads. We don't sell or share your information.",
        "You don't need an account, an email or a profile.",
        "Nobody can find you, message you or see your activity.")) }
    TeenCard("What's not in Teen Mode") { Bullets(listOf(
        "Groups, the Testimony & Prayer Wall, leagues, live rooms and duels",
        "AI chat",
        "Sharing your location",
        "Adult topics like pregnancy, fertility and menopause",
        "Buying on our website (plans are available only through the App Store or Google Play, with a parent's OK)")) }
    TeenCard("Need help?", "Talk to a parent, a trusted adult, a school nurse or your doctor. If you're ever in danger, contact local emergency services.")
    Text("When you turn 18, you can choose which adult features to turn on. Nothing changes until you choose.",
        color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
}

@Composable
fun TeenModeScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var raise by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf<String?>(null) }
    DetailScreen("🛡 TEEN MODE", "Teen Mode", null, PurplePrimary, onBack) {
        TeenExplainerBody()
        TextButton(onClick = { raise = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("I've turned 18", color = PurpleText) }
        note?.let { Text(it, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp)) }
    }
    if (raise) AlertDialog(onDismissRequest = { raise = false }, title = { Text("I've turned 18") },
        text = { Column {
            Text("Enter your month and year of birth once more. They're used for this check only and never kept. Adult features stay off until you turn each one on.", fontSize = 14.sp)
            BirthPicker { y, m ->
                raise = false
                scope.launch {
                    note = when (TeenMode.raiseToAdult(ctx, y, m)) {
                        TeenMode.Raise.Adult -> "Done. You're out of Teen Mode. Adult features are off until you turn each one on."
                        TeenMode.Raise.NotYet -> "Teen Mode stays on until the month after your 18th birthday."
                        TeenMode.Raise.Inconsistent -> "That date doesn't match what you entered before. Ask HolySteps support for help."
                        TeenMode.Raise.SignalSaysMinor -> "Google Play still shows you as under 18. Once Play updates your age, try again."
                        TeenMode.Raise.Offline -> "Couldn't reach HolySteps. Try again when you're online."
                    }
                }
                true
            }
        } },
        confirmButton = { TextButton(onClick = { raise = false }) { Text("Cancel") } })
}

// ── 3. Teen Home ────────────────────────────────────────────────────────────

/** The teen's Home tab: today's few things, then "Done for today". No adult cards, no AI, no community. */
@Composable
fun TeenHomeScreen(state: AppState, onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    val today = LocalDate.now()
    var tick by remember { mutableStateOf(0) }
    val days = remember(tick) { TeenLocal.showedUpDays(ctx) }
    val doneToday = today in days
    val streak = TeenLocal.gentleStreak(days, today)
    var hidden by remember { mutableStateOf(TeenLocal.streakHidden(ctx)) }
    val female = state.user.gender != UserGender.MALE
    val faith = state.user.contentMode.isFaith
    val verse = remember { ScriptureWidget.TEEN_VERSES[Math.floorMod(today.toEpochDay().toInt(), ScriptureWidget.TEEN_VERSES.size)] }
    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(top = 48.dp, bottom = 120.dp)) {
        Text(if (state.user.name.isNotBlank()) "Hi, ${state.user.name.trim()}" else "Hi there", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 20.dp).semantics { heading() })
        Text("Teen Mode · private on this phone", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp).clickable { onNavigate("teen_mode") })
        Spacer(Modifier.height(12.dp))
        if (faith) TeenCard("“${verse.text}”", verse.reference, onClick = { onNavigate("teen_pack/${TeenContent.Packs.GRACE}") })
        if (doneToday) {
            TeenCard("You're done for today", "That's today's. Come back tomorrow, or rest. Either way is fine.", "✅")
        } else {
            TeenCard(if (faith) "Today: Grace for Teens" else "Today: a short reset", "3–5 minutes. Then you're done for today.", "🕊", onClick = { onNavigate("teen_pack/${TeenContent.Packs.GRACE}") })
        }
        if (!hidden) TeenCard(if (streak == 1) "1 day showing up" else "$streak days showing up", "Missed a day? Grace days cover it automatically. No repairs to buy, nobody else sees this.", "🌱") {
            Row {
                TextButton(onClick = { TeenLocal.setStreakHidden(ctx, true); hidden = true }) { Text("Hide", color = TextMuted) }
                if (streak in TeenLocal.MILESTONES) TextButton(onClick = { teenShareText(ctx, "I've shown up $streak days in a row with HolySteps. holysteps.org/get") }) { Text("Share", color = PurpleText) }
            }
        }
        if (female) TeenCard("My Cycle", "Log your period and how you feel. Stays on this phone.", "🌸", onClick = { onNavigate("teen_cycle") })
        TeenCard("Teen Body & Mind", "Puberty, your first period, body image, school stress, sleep and friendships.", "💛", onClick = { onNavigate("teen_body") })
        TeenCard(if (faith) "Walk & Pray" else "Walk challenge", "14 days, 15–30 minutes a day.", "👣", onClick = { onNavigate("teen_walk_pray") })
        TeenCard("Seasons", "Back to school, finals, game day, tryouts.", "📅", onClick = { onNavigate("teen_seasons") })
        TeenCard("Phone Fast", "A break from scrolling, with a plan for each day.", "📵", onClick = { onNavigate("teen_phone_fast") })
        TeenCard("Exam Week Calm", "Breathing, sleep and study breaks.", "📚", onClick = { onNavigate("teen_pack/${TeenContent.Packs.EXAM}") })
        TeenCard("Teen Sleep", "Wind down for the 8–10 hours a teen needs.", "🌙", onClick = { onNavigate("teen_pack/${TeenContent.Packs.SLEEP}") })
        if (faith) TeenCard("Teen sermons", "Identity, friendships, anxiety, purpose and more.", "🎙", onClick = { onNavigate("teen_pack/${TeenContent.Packs.SERMONS}") })
        TeenCard("Youth group code", "Got a code from your youth leader? Enter it here.", "🔑", onClick = { onNavigate("teen_youth") })
        TeenCard("Bible", null, "📖", onClick = { onNavigate("bible") })
        TeenCard("Prayer list", null, "🙏", onClick = { onNavigate("prayer_list") })
        TeenCard("Sleep sounds", null, "🎧", onClick = { onNavigate("sleep") })
        if (hidden) TextButton(onClick = { TeenLocal.setStreakHidden(ctx, false); hidden = false }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Show my days", color = TextMuted) }
    }
    LaunchedEffect(Unit) { tick++ }
}

// ── 4. My Cycle (on this phone only) ────────────────────────────────────────

private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeenCycleScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val starts = remember(tick) { TeenLocal.periodStarts(ctx) }
    val notYet = remember(tick) { TeenLocal.notYet(ctx) }
    val hormonal = remember(tick) { TeenLocal.hormonal(ctx) }
    val today = LocalDate.now()
    val view = TeenLocal.cycleView(starts, today, hormonal)
    var symptoms by remember(tick) { mutableStateOf(TeenLocal.symptoms(ctx, today)) }
    var confirmErase by remember { mutableStateOf(false) }
    CycleLockGate {
        DetailScreen("🌸 MY CYCLE", "My Cycle", "Everything here stays on this phone. No backup, no sync, nobody else sees it.", PurplePrimary, onBack) {
            if (starts.isEmpty()) {
                TeenCard(if (notYet) "Before your first period" else "Getting started",
                    if (notYet) "Your first period usually comes between ages 12 and 13, and almost everyone has one by 15. Here's what to expect and what to keep in your bag."
                    else "Log the first day of your period. After two periods, you'll see an honest range for the next one.", "🌱",
                    onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
                TeenButton(if (notYet) "Log my first period" else "My period started today") { TeenLocal.logPeriodStart(ctx, today); tick++ }
                if (!notYet) TextButton(onClick = { TeenLocal.setNotYet(ctx, true); tick++ }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("I haven't had my first period yet", color = PurpleText)
                }
            } else {
                TeenCard("Last period", starts.last().format(DAY_FMT), "🩸")
                when {
                    hormonal -> TeenCard("Next period", "With hormonal medicine, bleeding follows the medicine's schedule, so there's no prediction here.", "📅")
                    view.nextFrom == null -> TeenCard("Next period", "Log one more period to see a range. In the first years after your first period, cycles are often irregular, and that's normal.", "📅")
                    else -> TeenCard("Next period", "Sometime between ${view.nextFrom.format(DAY_FMT)} and ${view.nextTo!!.format(DAY_FMT)}. In the first years after your first period, cycles are often irregular, and that's normal.", "📅")
                }
                TeenButton("My period started today") { TeenLocal.logPeriodStart(ctx, today); tick++ }
                if (view.redFlags.isNotEmpty()) TeenCard("Worth a check", TEEN_HELP_LINE, "💬")
            }
            TeenCard("How I feel today") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    TeenLocal.SYMPTOMS.forEach { s ->
                        FilterChip(selected = s in symptoms, onClick = {
                            symptoms = if (s in symptoms) symptoms - s else symptoms + s
                            TeenLocal.setSymptoms(ctx, today, symptoms)
                        }, label = { Text(symptomLabel(s)) })
                    }
                }
            }
            TeenCard("Period products", "Change a tampon every 4 to 8 hours, never longer than 8, and use the lowest absorbency you need. Use a pad overnight. A cup can stay in 8 to 12 hours. Fever or a rash while using a tampon: take it out and tell a parent or doctor right away.", "🧺")
            TeenCard("Pregnant or think you might be?", "Please talk to a parent, a trusted adult, a school nurse or a doctor.", "💬")
            TeenCard("Hormonal medicine", "Pill, patch, ring, shot, IUD or implant, for cramps, acne or heavy periods.", "💊") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("I take one", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = hormonal, onCheckedChange = { TeenLocal.setHormonal(ctx, it); tick++ })
                }
            }
            TeenCard("Learn more", "Your first period, cycle basics, PMS, cramps and when to talk to a doctor.", "📖", onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
            TextButton(onClick = { confirmErase = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Delete my cycle data on this phone", color = TextMuted) }
        }
    }
    if (confirmErase) AlertDialog(onDismissRequest = { confirmErase = false }, title = { Text("Delete your cycle data?") },
        text = { Text("Every period and symptom you logged in My Cycle is deleted from this phone. This can't be undone.") },
        confirmButton = { TextButton(onClick = { TeenLocal.eraseCycle(ctx); confirmErase = false; tick++ }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Cancel") } })
}

private fun symptomLabel(s: String) = when (s) {
    "cramps" -> "Cramps"; "mood" -> "Mood swings"; "energy" -> "Low energy"; "sleep" -> "Poor sleep"; "skin" -> "Breakouts"
    "headache" -> "Headache"; "bloating" -> "Bloating"; "tender" -> "Tender chest"; else -> s
}

// ── 5. Teen Body & Mind ─────────────────────────────────────────────────────

@Composable
fun TeenBodyScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    DetailScreen("💛 TEEN BODY & MIND", "Teen Body & Mind", "Short, sourced explainers for growing up. No weight or calorie talk.", PurplePrimary, onBack) {
        TeenCard("Puberty and your first period", "Body changes, hygiene, periods and products, for girls and for boys.", "🌱", onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
        TeenCard("Made on Purpose", "Body image, comparison and Psalm 139:14.", "🪞", onClick = { onNavigate("teen_pack/${TeenContent.Packs.BODY_IMAGE}") })
        TeenCard("Exam Week Calm", "Breathing, sleep, study breaks and prayer.", "📚", onClick = { onNavigate("teen_pack/${TeenContent.Packs.EXAM}") })
        TeenCard("Teen Sleep", "Teens need about 8 to 10 hours.", "🌙", onClick = { onNavigate("teen_pack/${TeenContent.Packs.SLEEP}") })
        TeenCard("Breathing pace", null, "🫁", onClick = { onNavigate("breath_pace") })
        TeenCard("Need help?", TEEN_HELP_LINE + " If you're ever in danger, contact local emergency services.", "💬")
    }
}

// ── 6. Content packs ────────────────────────────────────────────────────────

@Composable
fun TeenPackScreen(state: AppState, packId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pack = remember(packId) { TeenContent.pack(ctx, packId) }
    val held = state.user.heldPlans()
    val done = remember(packId) { TeenLocal.done(ctx, packId) }
    val female = state.user.gender != UserGender.MALE
    if (pack == null || pack.entries.isEmpty()) {
        DetailScreen("TEEN MODE", "Coming soon", "This is being written and reviewed. Check back after the next update.", PurplePrimary, onBack) {}
        return
    }
    DetailScreen("TEEN MODE", pack.title, pack.about.ifBlank { null }, PurplePrimary, onBack) {
        if (pack.awaitingReview) Text("Awaiting medical review", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
        val list = pack.entries.filter { it.forWho == "all" || (it.forWho == "girls") == female || it.forWho !in setOf("girls", "boys") }
        val sections = pack.sections.ifEmpty { listOf("") }
        sections.forEach { sec ->
            val inSec = if (sec.isBlank()) list else list.filter { it.section == sec }
            if (sec.isNotBlank() && inSec.isNotEmpty()) Text(sectionLabel(sec), color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 12.dp))
            inSec.forEach { e ->
                val open = TeenContent.open(e, held)
                val label = (if (e.day > 0) "Day ${e.day} · " else "") + e.title + (if (e.id in done) "  ✓" else "") + (if (!open) "  🔒" else "")
                TeenCard(label, e.subtitle.ifBlank { null } ?: if (e.minutes > 0) "${e.minutes} min" else null,
                    onClick = { if (open) onNavigate("teen_item/$packId/${e.id}") else onNavigate("teen_plans") })
            }
        }
        // The other side's basics too: boys get a respectful version of the girls' basics and the other way round.
        val other = pack.entries.filter { it !in list }
        if (other.isNotEmpty()) {
            Text(if (female) "For boys" else "For girls", color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 12.dp))
            other.forEach { e -> TeenCard(e.title, onClick = { onNavigate("teen_item/$packId/${e.id}") }) }
        }
    }
}

private fun sectionLabel(key: String) = when (key) {
    "whats_normal" -> "What's normal"; "cycle_basics" -> "Cycle basics"; "products" -> "Period products"
    "pms_and_cramps" -> "PMS and cramps"; "school_and_sports" -> "School and sports"; "first_years" -> "The first years"
    "when_to_talk" -> "When to talk to a parent or doctor"
    else -> key.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

@Composable
fun TeenItemScreen(state: AppState, packId: String, itemId: String, onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val ctx = LocalContext.current
    val pack = remember(packId) { TeenContent.pack(ctx, packId) }
    val e = pack?.entries?.firstOrNull { it.id == itemId }
    var finished by remember { mutableStateOf(false) }
    if (pack == null || e == null || !TeenContent.open(e, state.user.heldPlans())) { LaunchedEffect(Unit) { onBack() }; return }
    DetailScreen(pack.title.uppercase(), e.title, if (e.day > 0) "Day ${e.day}" else null, PurplePrimary, onBack) {
        if (e.awaitingReview) Text("Awaiting medical review", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp))
        if (e.verses.isNotEmpty()) Text(e.verses.joinToString(" · "), color = PurpleText, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        if (e.extra.isNotBlank()) TeenCard(e.extra, emoji = "🎯")
        // Grace reads the narrated packs (her pack "j_<item id>", like the Bible studies); not recorded yet: the player
        // says "Audio not available yet".
        if (e.narrated) TeenButton("▶  Listen with Grace") {
            com.holysteps.app.data.SanctuaryExternal.register(com.holysteps.app.data.TeenNarration.journey(e))
            onNavigate("sanctuary/${e.id}")
        }
        // Daily prompts: with Faith in Fitness Off, the walk only (no verse, no prayer).
        val faithOn = state.user.contentMode.isFaith && state.user.fitnessFaith != FitnessFaith.OFF
        val text = if (e.prompts.isEmpty()) e.body
            else (if (faithOn) e.prompts else TeenContent.walkOnly(e.prompts)).joinToString("\n\n") { p -> if (p.label.isNotBlank()) "${p.label}: ${p.text}" else p.text }
        text.split(Regex("\n\\s*\n")).filter { it.isNotBlank() }.forEach { para ->
            Text(para.trim(), color = TextPrimary, fontSize = 16.sp, lineHeight = 25.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 7.dp))
        }
        if (e.takeaways.isNotEmpty()) TeenCard("Takeaways") { Bullets(e.takeaways) }
        if (e.sources.isNotEmpty()) Text("Sources: " + e.sources.joinToString("; "), color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
        if (finished) TeenCard("That's today's. You're done.", "Come back tomorrow for the next one.", "✅")
        else TeenButton("Done for today") { TeenLocal.markDone(ctx, packId, e.id); finished = true }
        // Share with a parent: the phone's own share sheet, nothing through HolySteps.
        TextButton(onClick = {
            teenShareText(ctx, "I read \"${e.title}\" in HolySteps (${pack.title}) today. Can we talk about it?" + (e.verses.firstOrNull()?.let { " $it" } ?: ""), "Share with a parent")
        }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Share with a parent", color = PurpleText) }
    }
}

// ── 7. Youth-group codes ────────────────────────────────────────────────────

@Composable
fun TeenYouthScreen(initialCode: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf(initialCode) }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var tick by remember { mutableStateOf(0) }
    val mine = remember(tick) { TeenLocal.youthCodes(ctx) }
    DetailScreen("🔑 YOUTH GROUP", "Youth group code", "Your leader's code gives you the same plan and start date as your group. Your leader never sees your name or progress.", PurplePrimary, onBack) {
        OutlinedTextField(value = code, onValueChange = { code = it.take(20) }, label = { Text("YG-XXXX-XXXX") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        TeenButton(if (busy) "Checking…" else "Use this code", enabled = !busy && TeenLocal.normalizeYouthCode(code) != null) {
            busy = true
            scope.launch {
                msg = when (val r = TeenMode.redeemYouthCode(ctx, code)) {
                    is TeenMode.Youth.Ok -> "Added: ${r.code.title}, starting ${r.code.startDay}."
                    TeenMode.Youth.NotFound -> "That code didn't work. Check it with your leader."
                    TeenMode.Youth.Offline -> "Couldn't reach HolySteps. Try again when you're online."
                }
                busy = false; tick++
            }
        }
        msg?.let { Text(it, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 24.dp)) }
        mine.forEach { y ->
            TeenCard(y.title, listOfNotNull(y.label.ifBlank { null }, "${y.startDay} to ${y.endDay}", y.welcome.ifBlank { null }).joinToString("\n"), "📖",
                onClick = { onNavigate(TeenYouth.routeFor(y.planId)) })
        }
    }
}

/** Where a youth code's plan opens in the app. */
object TeenYouth {
    fun routeFor(planId: String): String = when {
        planId in TeenContent.Packs.ALL -> "teen_pack/$planId"
        planId.startsWith("season_") -> "teen_pack/$planId"
        else -> "teen_pack/${TeenContent.Packs.GRACE}"
    }
}

// ── 8. Walk & Pray ──────────────────────────────────────────────────────────

@Composable
fun TeenWalkPrayScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val pack = remember { TeenContent.pack(ctx, TeenContent.Packs.WALK_PRAY) }
    val faith = state.user.contentMode.isFaith && state.user.fitnessFaith != FitnessFaith.OFF
    val done = remember { TeenLocal.done(ctx, TeenContent.Packs.WALK_PRAY) }
    val days = pack?.entries.orEmpty()
    val next = days.firstOrNull { it.id !in done } ?: days.lastOrNull()
    DetailScreen("👣 WALK & PRAY", if (faith) "Walk & Pray" else "Walk challenge",
        if (faith) "14 days. Walk 15 to 30 minutes and pray for one thing each day." else "14 days. Walk 15 to 30 minutes each day.", PurplePrimary, onBack) {
        if (next != null) {
            TeenCard("Day ${next.day}" + (if (faith) ": ${next.title}" else ""), (if (faith) next.body.split("\n\n").firstOrNull() else null) ?: next.extra.ifBlank { null }, "🚶")
            TeenButton("Start today's walk") {
                // The day's theme stays in the walk's ongoing notification (text only: no map, no place).
                com.holysteps.app.data.WalkForegroundService.walkPrayLine = if (faith) "Day ${next.day}: ${next.title}" else null
                TeenLocal.markDone(ctx, TeenContent.Packs.WALK_PRAY, next.id)
                onNavigate(if (faith) "walk_live?venue=outdoor&prayer=1" else "walk_live?venue=outdoor")
            }
        } else TeenCard("Walk & Pray is on its way", "Check back after the next update.", "🚶")
        Text("When you finish, you can share a card with your steps, minutes and distance. Teen cards never show a map, a route or the time you walked.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        // Faith in Fitness Off: the walk only, with no prayer prompts or verses.
        days.forEach { d -> TeenCard("Day ${d.day} · " + (if (faith) d.title else "Walk") + if (d.id in done) "  ✓" else "",
            onClick = if (faith) ({ onNavigate("teen_item/${TeenContent.Packs.WALK_PRAY}/${d.id}") }) else null) }
    }
}

// ── 9. Phone Fast ───────────────────────────────────────────────────────────

@Composable
fun TeenPhoneFastScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val start = remember(tick) { TeenLocal.phoneFastStart(ctx) }
    val pack = remember { TeenContent.pack(ctx, TeenContent.Packs.PHONE_FAST) }
    val held = state.user.heldPlans()
    DetailScreen("📵 PHONE FAST", "Phone Fast", "A break from scrolling: a media fast for a few days, with a short plan and prayer for each day. Don't skip meals to fast. Talk with a parent first.", PurplePrimary, onBack) {
        if (start == null) TeenButton("Start my Phone Fast") { TeenLocal.startPhoneFast(ctx); tick++ }
        else {
            val day = (java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now()) + 1).toInt()
            TeenCard("Day $day", "Started ${start.format(DAY_FMT)}.", "📵")
            TextButton(onClick = { TeenLocal.stopPhoneFast(ctx); tick++ }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("End my Phone Fast", color = TextMuted) }
        }
        pack?.entries.orEmpty().forEach { d ->
            val open = TeenContent.open(d, held)
            TeenCard("Day ${d.day} · ${d.title}" + if (!open) "  🔒" else "", d.extra.ifBlank { null },
                onClick = { onNavigate(if (open) "teen_item/${TeenContent.Packs.PHONE_FAST}/${d.id}" else "teen_plans") })
        }
        TeenCard("Make it easier", "Turn on Focus or Digital Wellbeing, move social apps off your home screen, and charge your phone outside your room at night.", "💡")
    }
}

// ── 10. Seasons ─────────────────────────────────────────────────────────────

@Composable
fun TeenSeasonsScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val sportsFaithOff = state.user.fitnessFaith == FitnessFaith.OFF
    DetailScreen("📅 SEASONS", "School and sports seasons", "Short challenges that follow your year. The first days are free.", PurplePrimary, onBack) {
        TeenContent.Packs.SEASONS.filter { !(sportsFaithOff && it in TeenContent.Packs.SPORTS) }.forEach { id ->
            val p = remember(id) { TeenContent.pack(ctx, id) }
            TeenCard(p?.title ?: seasonFallback(id), p?.about?.ifBlank { null } ?: "Coming soon", if (id in TeenContent.Packs.SPORTS) "🏅" else "🎒",
                onClick = { onNavigate("teen_pack/$id") })
        }
    }
}

private fun seasonFallback(id: String) = when (id) {
    "season_school_week" -> "First Week of School"; "season_finals_week" -> "Finals Week"; "season_game_day" -> "Game Day"
    "season_tryouts" -> "Tryouts"; "season_team_losses" -> "When the Team Loses"; else -> "Season"
}

// ── 11. Plans for teens: Google Play only, with a parent's OK ───────────────

@Composable
fun TeenPlansScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val viaPlay = WebPayments.viaPlay
    val held = state.user.heldPlans()
    DetailScreen("💳 PLANS", "Plans in Teen Mode", if (viaPlay) "Bought in Google Play. If a parent manages your Google account, Family Link asks them first."
        else "This copy of HolySteps came from our website, so it can't sell plans in Teen Mode. Ask a parent for a Family plan seat code, or install HolySteps from Google Play.", PurplePrimary, onBack) {
        if (viaPlay) {
            Plan.entries.filter { it != Plan.CYCLE || state.user.gender != UserGender.MALE }.forEach { p ->
                val item = WebStore.planItem(p, WebStore.Term.MONTH)
                val price = viewModel.playPlanPrice(item)
                TeenCard(p.displayName + if (p in held) "  ✓" else "", (price?.let { "$it/mo in Google Play" } ?: "Not available in Google Play right now"), p.emoji,
                    onClick = if (p !in held && price != null) ({ viewModel.buyOnWebsite(item) }) else null)
            }
            val complete = WebStore.complete(WebStore.Term.MONTH)
            viewModel.playPlanPrice(complete)?.let { price ->
                TeenCard("Complete", "All four plans · $price/mo in Google Play", "⭐", onClick = { viewModel.buyOnWebsite(complete) })
            }
            state.webCheckoutMessage?.let { Text(it, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 24.dp)) }
            TextButton(onClick = { viewModel.restorePurchases() }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Restore purchases", color = PurpleText) }
        }
        TeenCard("Family plan seat", "A parent's Family plan covers up to 6 people. Enter the seat code they give you.", "👨‍👩‍👧", onClick = { onNavigate("teen_family") })
        TextButton(onClick = {
            teenShareText(ctx, "Could you help me get a HolySteps plan? In Teen Mode I can only get one through Google Play with your OK, or with a seat on a Family plan.", "Ask a parent")
        }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("Ask a parent", color = PurpleText) }
    }
}

// ── 12. Family plan teen seat (+ Parent Companion, off until Phase 2) ───────

@Composable
fun TeenFamilyScreen(onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var code by rememberSaveable { mutableStateOf("") }
    var msg by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    DetailScreen("👨‍👩‍👧 FAMILY PLAN", "Your seat on a Family plan", "Your parent gives you a seat code from their account page or their app. No account or email needed. Reinstalling HolySteps frees the seat; your parent can give it to you again.", PurplePrimary, onBack) {
        OutlinedTextField(value = code, onValueChange = { code = it.take(64) }, label = { Text("Seat code") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        TeenButton(if (busy) "Checking…" else "Use my seat", enabled = !busy && code.isNotBlank()) {
            busy = true
            scope.launch {
                msg = when (val r = TeenMode.familySeat(code)) {
                    is TeenMode.Seat.Applied -> "Your seat is on. 🎉"
                    is TeenMode.Seat.Refused -> when (r.reason) {
                        "not_for_teens" -> "That kind of code isn't for Teen Mode. Ask your parent for a Family plan seat code."
                        "full" -> "Every seat on that plan is taken. Your parent can free one on their account page."
                        "expired" -> "That code has expired."
                        else -> "That code didn't work. Check it with your parent."
                    }
                    TeenMode.Seat.Offline -> "Couldn't reach HolySteps. Try again when you're online."
                }
                busy = false
            }
        }
        msg?.let { Text(it, color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 24.dp)) }
        if (TeenFlags.PARENT_COMPANION) TeenCard("Parent Companion", "Coming later: your parent sees your Teen Mode settings and plan, never your cycle, journal or prayers.", "🤝")
    }
}

// ── 13. Freedom for teens (§4A): gentle, private, no partner, no hotline numbers ──

@Composable
fun TeenFreedomScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val es = com.holysteps.app.i18n.I18n.spanish
    var tick by remember { mutableStateOf(0) }
    val chosen = remember(tick) { TeenFreedom.chosen(ctx) }
    val today = LocalDate.now().toString()
    val steadyToday = remember(tick) { TeenFreedom.steadyToday(ctx, today) }
    val steady = remember(tick) { TeenFreedom.steadyDays(ctx) }
    DetailScreen("🛡️ " + TeenFreedom.title(es).uppercase(), TeenFreedom.title(es), TeenFreedom.about(es), PurplePrimary, onBack) {
        if (chosen == null) {
            Text(TeenFreedom.pick(es), color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            TeenFreedom.Kind.entries.forEach { k ->
                TeenCard(TeenFreedom.label(k, es), onClick = { TeenFreedom.choose(ctx, k); tick++ })
            }
        } else {
            val g = TeenFreedom.guide(chosen, es)
            TeenCard(g.label, g.intro, "🛡️")
            TeenCard(if (es) "Cuando cueste" else "When it's hard") { Bullets(g.tryNow) }
            TeenCard(g.verseRef, "\"${g.verse}\"", "📖")
            TeenCard(if (es) "Una oración" else "A prayer", g.prayer, "🙏")
            if (g.note.isNotBlank()) TeenCard(g.note, emoji = "💬")
            if (steadyToday) TeenCard(TeenFreedom.steadyCount(steady, es), emoji = "✅")
            else TeenButton(TeenFreedom.steady(es)) { TeenFreedom.markSteady(ctx, today); tick++ }
            TeenCard(if (es) "Para respirar" else "Breathe through it", if (es) "Un minuto de respiración lenta." else "A minute of slow breathing.", "🫁",
                onClick = { onNavigate("breath_pace") })
            TextButton(onClick = { TeenFreedom.choose(ctx, null); tick++ }, modifier = Modifier.padding(horizontal = 12.dp)) {
                Text(if (es) "Elegir otra cosa" else "Choose something else", color = PurpleText)
            }
        }
        TeenCard(TeenFreedom.talk(es) + " " + TeenFreedom.danger(es), emoji = "💬")
        TextButton(onClick = { TeenFreedom.erase(ctx); tick++ }, modifier = Modifier.padding(horizontal = 12.dp)) {
            Text(if (es) "Borrar lo que Libertad guarda en este celular" else "Erase what Freedom keeps on this phone", color = TextMuted, fontSize = 13.sp)
        }
    }
}
