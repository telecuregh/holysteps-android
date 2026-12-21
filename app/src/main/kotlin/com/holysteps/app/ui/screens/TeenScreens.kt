package com.holysteps.app.ui.screens

import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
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
import com.holysteps.app.ui.components.*
import com.holysteps.app.R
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
fun AgeGateScreen(onAdult: () -> Unit, onTeen: () -> Unit, onClose: () -> Unit, onExistingAccount: () -> Unit = {}) {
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
                TextButton(onClick = onExistingAccount) { Text("Already have an account? Sign in", color = PurpleText) }
            }
            "ask" -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BirthPicker { y, m ->
                    val today = LocalDate.now()
                    val typed = AgeGate.fromBirth(y, m, today.year, today.monthValue) ?: return@BirthPicker false
                    // The signal wins: a minor signal is never overridden by a typed adult date.
                    val o = AgeGate.combine(signalOutcome, typed) ?: return@BirthPicker false
                    apply(o, "gate")
                    true
                }
                TextButton(onClick = onExistingAccount) { Text("Already have an account? Sign in", color = PurpleText) }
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
internal fun BirthPicker(onSubmit: (Int, Int) -> Boolean) {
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

/**
 * For an existing install that never answered the age question (it updated from a version before Teen Mode): a card, never a
 * blocking screen. "Not now" dismisses it for good; Profile keeps an "Age group" entry. Until answered the adult default stays.
 */
@Composable
fun AgeGroupHomeCard(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val band by TeenMode.band.collectAsState()
    var dismissed by remember { mutableStateOf(FirstRun.ageCardDismissed(ctx)) }
    var open by remember { mutableStateOf(false) }
    if (!FirstRunMigration.ageCardDue(FirstRun.install(ctx) ?: FirstRunMigration.Install.NEW, band != null, dismissed)) return
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(NeutralOverlay(0.06f)).padding(16.dp)) {
        Text("Set your age group", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text("So HolySteps fits you. We keep only your age group, never your birth date.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { open = true }) { Text("Set it") }
            TextButton(onClick = { FirstRun.dismissAgeCard(ctx); dismissed = true }) { Text("Not now", color = PurpleText) }
        }
    }
    if (open) AgeGroupDialog(onDone = { open = false })
}

/** Month and year, combined with Play's age signal when there is one (the signal wins), then only the age group is kept. */
@Composable
fun AgeGroupDialog(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var note by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = onDone, title = { Text("Your age group") },
        text = { Column {
            BirthPicker { y, m ->
                val today = LocalDate.now()
                val typed = AgeGate.fromBirth(y, m, today.year, today.monthValue) ?: return@BirthPicker false
                scope.launch {
                    val r = AgeSignals.check(ctx, null)
                    val signal = AgeSignals.outcome(r)
                    TeenMode.signalSaysMinor = signal == AgeGate.Outcome.TEEN || signal == AgeGate.Outcome.UNDER_13
                    when (val o = AgeGate.combine(signal, typed)) {
                        AgeGate.Outcome.UNDER_13 -> { TeenMode.blockUnder13(ctx); (ctx as? android.app.Activity)?.recreate() }
                        AgeGate.Outcome.TEEN -> { TeenMode.setBand(ctx, AgeBand.TEEN, "gate"); onDone() }
                        AgeGate.Outcome.ADULT -> { TeenMode.setBand(ctx, AgeBand.ADULT, "gate"); onDone() }
                        null -> note = "Please check the month and year."
                    }
                }
                true
            }
            note?.let { Text(it, fontSize = 13.sp) }
        } },
        confirmButton = { TextButton(onClick = onDone) { Text("Cancel") } })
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
    TeenCard("What you get") { TeenBullets(listOf(
        "Bible, reading plans, devotionals, prayer and teen sermons",
        "Walks, steps, workouts and Form Coach",
        "My Cycle: log your period and symptoms, learn what's normal, and get tips for cramps and PMS",
        "Teen Body & Mind: puberty, your first period, body image, school stress, sleep and friendships",
        "Sleep sounds, music and calm breathing")) }
    TeenCard("How we keep it private") { TeenBullets(listOf(
        "Your cycle, journal and health notes stay on this phone. We never see them.",
        "We don't sell or share your information.",
        "You don't need an account, an email or a profile.",
        "Nobody can find you, message you or see your activity.")) }
    TeenCard("What's not in Teen Mode") { TeenBullets(listOf(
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
    TeenScaffold("🛡 TEEN MODE", "Teen Mode", null, onBack) {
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

/**
 * The teen's Home tab (the owner's design, Dec 10 2026): "Hi, {name}" and the Teen Mode pill; the day's verse in a gold
 * frame (a reset line with Faith off); Today's one step; the gentle streak; a 2×2 grid of tiles; Bible, Prayer List and
 * Sleep Sounds; the youth-group code; and "More for you" for the rest. No adult cards, no AI, no community. Saving the
 * verse uses the Bible's own highlights (Highlights and notes), kept on this phone.
 */
@Composable
fun TeenHomeScreen(state: AppState, onNavigate: (String) -> Unit, onToggleVerse: (Bible.Highlight) -> Unit = {}) {
    val ctx = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val today = LocalDate.now()
    var tick by remember { mutableStateOf(0) }
    val days = remember(tick) { TeenLocal.showedUpDays(ctx) }
    val doneToday = today in days
    val streak = TeenLocal.daysThisMonth(days, today)
    var hidden by remember { mutableStateOf(TeenLocal.streakHidden(ctx)) }
    val female = state.user.gender != UserGender.MALE
    val faith = state.user.contentMode.isFaith
    val name = state.user.name.trim()
    val grid = TeenHome.grid(female, faith, guides = TeenMode.healthGuidesSignedOff)
    val open: (TeenHome.Tile) -> Unit = { onNavigate(it.route) }
    TeenHomeBackdrop {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            TeenHomeHeader(if (name.isNotBlank()) "Hi, $name" else "Hi there", onTeenMode = { onNavigate("teen_mode") })
            // Today's three steps, with the teen tip list. No plans line in Teen Mode (TodayPlan.buildToday), so nothing to buy.
            TodayPlanCard(state, onNavigate, onSeePlans = {})
            if (faith) {
                val verse = TeenHome.verseOfDay(today.toEpochDay())
                val place = TeenHome.place(verse.reference)
                val held = place?.let { p -> state.bibleHighlights.firstOrNull { it.book == p.book && it.ch == p.ch && it.v == p.v } }
                TeenVerseHero("\"${verse.text}\"", verse.reference, serif = true, saved = if (place == null) null else held?.isHighlighted == true) {
                    if (place == null) return@TeenVerseHero
                    haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress)
                    // Spanish shows the Reina-Valera 1909 words; the saved verse keeps the words the teen saw.
                    val es = com.holysteps.app.i18n.I18n.spanish && tr(verse.text) != verse.text
                    onToggleVerse(Bible.Highlight(place.book, place.ch, place.v, held?.color ?: Bible.Color.GOLD,
                        if (es) tr(verse.text) else verse.text, if (es) "RVES" else "KJV", System.currentTimeMillis()))
                }
            } else TeenVerseHero(TeenHome.resetOfDay(today.toEpochDay()), TeenHome.RESET_LABEL, serif = true, saved = null) {}
            TeenTodayCard(if (doneToday) TeenHome.DONE_TITLE else TeenHome.todayTitle(faith), if (doneToday) TeenHome.DONE_LINE else TeenHome.TODAY_LINE,
                doneToday, onStart = { onNavigate("teen_pack/${TeenContent.Packs.GRACE}") })
            if (!hidden) TeenStreakRow(streak, onHide = { TeenLocal.setStreakHidden(ctx, true); hidden = true },
                onShare = if (streak > 0) ({ teenShareText(ctx, TeenHome.monthShareText(streak, faith)) }) else null)
            TeenTileGrid(grid, faith, open)
            TeenToolRow(onNavigate)
            TeenYouthCard(onOpen = { onNavigate("teen_youth") })
            TeenMoreChips(TeenHome.more(grid), faith, open)
            if (hidden) TextButton(onClick = { TeenLocal.setStreakHidden(ctx, false); hidden = false }, modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 48.dp)) {
                Text(TeenHome.SHOW_COUNT, color = TextMuted)
            }
        }
    }
    LaunchedEffect(Unit) { tick++ }
}

// ── 4. My Cycle (on this phone only) ────────────────────────────────────────

private val DAY_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)

@Composable
fun TeenCycleScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val starts = remember(tick) { TeenLocal.periodStarts(ctx) }
    val notYet = remember(tick) { TeenLocal.notYet(ctx) }
    val hormonal = remember(tick) { TeenLocal.hormonal(ctx) }
    val today = LocalDate.now()
    val view = TeenLocal.cycleView(starts, today, hormonal)
    val hero = TeenCycleHero.state(starts, notYet, today)
    var symptoms by remember(tick) { mutableStateOf(TeenLocal.symptoms(ctx, today)) }
    var confirmErase by remember { mutableStateOf(false) }
    val rose = ChartRose
    CycleLockGate {
        TeenScaffold("🌸 MY CYCLE", "My Cycle", "Everything here stays on this phone. No backup, no sync, nobody else sees it.", onBack, photo = R.drawable.screen_calm) {
            // The hero: the same warm glass card, ring and gold button as the adult Cycle.
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = rose.copy(alpha = 0.32f), warm = true) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    when (hero) {
                        is TeenCycleHero.State.Waiting -> {
                            Box(Modifier.size(88.dp).clip(RoundedCornerShape(50)).border(1.dp, rose.copy(alpha = 0.55f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Outlined.LocalFlorist, contentDescription = null, tint = rose, modifier = Modifier.size(38.dp))
                            }
                            Spacer(Modifier.height(12.dp))
                            Text(tr(TeenCycleHero.title(hero)), color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
                            Spacer(Modifier.height(4.dp))
                            Text(if (hero.before) "Your first period usually comes between ages 12 and 13, and almost everyone has one by 15. Here's what to expect and what to keep in your bag."
                                else "Log the first day of your period. After two periods, you'll see an honest range for the next one.",
                                color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                        }
                        is TeenCycleHero.State.Day -> {
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.semantics(mergeDescendants = true) { contentDescription = tr(TeenCycleHero.title(hero)) }) {
                                StatRing(progress = hero.progress, size = 150.dp, color = HarmonyRingCycle,
                                    value = "Day ${hero.day}", label = TeenCycleHero.ringSub(hero, hormonal), strokeWidth = 14f)
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(tr(TeenCycleHero.title(hero)), color = HarmonyAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(onClick = { TeenLocal.logPeriodStart(ctx, today); tick++ }, shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                        Icon(Icons.Outlined.WaterDrop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(tr(if (starts.isEmpty() && notYet) "Log my first period" else "My period started today"), fontWeight = FontWeight.Bold, color = HarmonyOnGold)
                    }
                    if (starts.isEmpty() && !notYet) TextButton(onClick = { TeenLocal.setNotYet(ctx, true); tick++ }) {
                        Text(tr("I haven't had my first period yet"), color = PurpleText)
                    }
                }
            }
            if (starts.isEmpty()) {
                // The Ready guide only once its clinician sign-off is recorded (TeenContent.shows).
                if (TeenContent.shows(TeenContent.Packs.READY)) {
                    Spacer(Modifier.height(6.dp))
                    TeenCard(if (notYet) "What to expect" else "Getting started", "Your first period, what's normal and what to keep in your bag.", "🌱",
                        onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
                }
            } else {
                // ── Predictions: always a range, with the "irregular is normal" note ──
                SectionHeader("Predictions")
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PredCard(Icons.Outlined.WaterDrop, "Last period", starts.last().format(DAY_FMT), null, Modifier.weight(1f))
                    val from = view.nextFrom; val to = view.nextTo
                    when {
                        hormonal -> PredCard(Icons.Outlined.CalendarMonth, "Next period", "Your medicine's schedule", "No prediction", Modifier.weight(1f), valueSp = 15)
                        from == null || to == null -> PredCard(Icons.Outlined.CalendarMonth, "Next period", "One more to go", "Log one more period", Modifier.weight(1f), valueSp = 15)
                        else -> PredCard(Icons.Outlined.CalendarMonth, "Next period", TeenCycleHero.rangeText(from, to), "Likely sometime in this range", Modifier.weight(1f), valueSp = 17)
                    }
                }
                Spacer(Modifier.height(10.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.Top) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = GoldText, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(when {
                            hormonal -> "With hormonal medicine, bleeding follows the medicine's schedule, so there's no prediction here."
                            view.nextFrom == null -> "Log one more period to see a range. In the first years after your first period, cycles are often irregular, and that's normal."
                            else -> "Sometime between ${view.nextFrom.format(DAY_FMT)} and ${view.nextTo!!.format(DAY_FMT)}. In the first years after your first period, cycles are often irregular, and that's normal."
                        }, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                }
                if (view.redFlags.isNotEmpty()) { Spacer(Modifier.height(6.dp)); TeenCard("Worth a check", TEEN_HELP_LINE, "💬") }
                // ── Cycle strip: period days and the other days ──
                (hero as? TeenCycleHero.State.Day)?.let { h ->
                    SectionHeader("Your cycle map")
                    val periodCol = Color(android.graphics.Color.parseColor(CyclePhase.MENSTRUAL.colorHex))
                    val otherCol = Color(android.graphics.Color.parseColor(CyclePhase.FOLLICULAR.colorHex))
                    val cells = remember(h.length) { TeenCycleHero.stripPeriodCells(h.length) }
                    Box(Modifier.semantics(mergeDescendants = true) { contentDescription = tr("Your cycle map") + ": " + tr(TeenCycleHero.title(h)) }) {
                        Column {
                            CycleStripBars(length = cells.size, todayDay = if (h.day <= cells.size) h.day else 0,
                                colorFor = { d -> if (cells[d - 1]) periodCol else otherCol },
                                legend = listOf(periodCol to tr("Period"), otherCol to tr("Other days")))
                        }
                    }
                }
                // ── History chart once there are two periods ──
                val cycles = remember(starts) { Insights.cycleLengths(starts.map { it.toString() }) }
                if (starts.size >= 2 && cycles.isNotEmpty()) {
                    SectionHeader("Your cycle history")
                    HistoryCard(label = "Average cycle", lengths = cycles, line = "Your last cycle was ${cycles.last().days} days",
                        description = "Cycle lengths, average {0} days")
                    Spacer(Modifier.height(4.dp))
                }
            }
            SectionHeader("How I feel today")
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                TeenSymptomChips(TeenLocal.SYMPTOMS, symptoms) { s ->
                    symptoms = if (s in symptoms) symptoms - s else symptoms + s
                    TeenLocal.setSymptoms(ctx, today, symptoms)
                }
            }
            Spacer(Modifier.height(6.dp))
            TeenCard("Period products", "Change a tampon every 4 to 8 hours, never longer than 8, and use the lowest absorbency you need. Use a pad overnight. A cup can stay in 8 to 12 hours. Fever or a rash while using a tampon: take it out and tell a parent or doctor right away.", "🧺")
            TeenCard("Pregnant or think you might be?", "Please talk to a parent, a trusted adult, a school nurse or a doctor.", "💬")
            TeenCard("Hormonal medicine", "Pill, patch, ring, shot, IUD or implant, for cramps, acne or heavy periods.", "💊") {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
                    Text(tr("I take one"), color = TextSecondary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                    Switch(checked = hormonal, onCheckedChange = { TeenLocal.setHormonal(ctx, it); tick++ })
                }
            }
            if (TeenContent.shows(TeenContent.Packs.READY)) {
                TeenCard("Learn more", "Your first period, cycle basics, PMS, cramps and when to talk to a doctor.", "📖", onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
            }
            TextButton(onClick = { confirmErase = true }, modifier = Modifier.padding(horizontal = 12.dp)) { Text(tr("Delete my cycle data on this phone"), color = TextMuted) }
        }
    }
    if (confirmErase) AlertDialog(onDismissRequest = { confirmErase = false }, containerColor = SolidSurface, title = { Text("Delete your cycle data?", color = TextPrimary) },
        text = { Text("Every period and symptom you logged in My Cycle is deleted from this phone. This can't be undone.", color = TextSecondary) },
        confirmButton = { TextButton(onClick = { TeenLocal.eraseCycle(ctx); confirmErase = false; tick++ }) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmErase = false }) { Text("Cancel") } })
}

// ── 5. Teen Body & Mind ─────────────────────────────────────────────────────

@Composable
fun TeenBodyScreen(state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    // The health guides (puberty, body image, sleep) only once their clinician sign-off is recorded (TeenContent.shows).
    val guides = TeenMode.healthGuidesSignedOff
    TeenScaffold("💛 TEEN BODY & MIND", "Teen Body & Mind", if (guides) "Short, sourced explainers for growing up. No weight or calorie talk." else null, onBack, photo = R.drawable.screen_calm) {
        if (guides) TeenCard("Puberty and your first period", "Body changes, hygiene, periods and products, for girls and for boys.", "🌱", onClick = { onNavigate("teen_pack/${TeenContent.Packs.READY}") })
        if (guides) TeenCard("Made on Purpose", "Body image, comparison and Psalm 139:14.", "🪞", onClick = { onNavigate("teen_pack/${TeenContent.Packs.BODY_IMAGE}") })
        TeenCard("Exam Week Calm", "Breathing, sleep, study breaks and prayer.", "📚", onClick = { onNavigate("teen_pack/${TeenContent.Packs.EXAM}") })
        if (guides) TeenCard("Teen Sleep", "Teens need about 8 to 10 hours.", "🌙", onClick = { onNavigate("teen_pack/${TeenContent.Packs.SLEEP}") })
        TeenCard("Breathing pace", null, "🫁", onClick = { onNavigate("breath_pace") })
        TeenCard("Need help?", TEEN_HELP_LINE + " If you're ever in danger, contact local emergency services.", "💬")
    }
}

// ── 6. Content packs ────────────────────────────────────────────────────────

@Composable
fun TeenPackScreen(state: AppState, packId: String, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    // A health guide waiting for its clinician sign-off is not shown, even from an old link: straight back.
    if (!TeenContent.shows(packId)) { LaunchedEffect(Unit) { onBack() }; return }
    val pack = remember(packId) { TeenContent.pack(ctx, packId) }
    val held = state.user.heldPlans()
    val done = remember(packId) { TeenLocal.done(ctx, packId) }
    val female = state.user.gender != UserGender.MALE
    if (pack == null || pack.entries.isEmpty()) {
        TeenScaffold("TEEN MODE", "Coming soon", "This is being written and reviewed. Check back after the next update.", onBack) {}
        return
    }
    TeenScaffold("📖 TEEN MODE", pack.title, pack.about.ifBlank { null }, onBack, photo = if (pack.id.startsWith("season_")) R.drawable.screen_fitness else R.drawable.screen_faith) {
        val list = pack.entries.filter { it.forWho == "all" || (it.forWho == "girls") == female || it.forWho !in setOf("girls", "boys") }
        val sections = pack.sections.ifEmpty { listOf("") }
        sections.forEach { sec ->
            val inSec = if (sec.isBlank()) list else list.filter { it.section == sec }
            if (sec.isNotBlank() && inSec.isNotEmpty()) TeenGroupLabel(sectionLabel(sec))
            inSec.forEach { e ->
                val open = TeenContent.open(e, held)
                val label = (if (e.day > 0) "Day ${e.day} · " else "") + e.title
                TeenCard(label, e.subtitle.ifBlank { null } ?: if (e.minutes > 0) "${e.minutes} min" else null, if (e.narrated) "🎧" else "📖",
                    done = e.id in done, locked = !open,
                    onClick = { if (open) onNavigate("teen_item/$packId/${e.id}") else onNavigate("teen_plans") })
            }
        }
        // The other side's basics too: boys get a respectful version of the girls' basics and the other way round.
        val other = pack.entries.filter { it !in list }
        if (other.isNotEmpty()) {
            TeenGroupLabel(if (female) "For boys" else "For girls")
            other.forEach { e -> TeenCard(e.title, null, "📖", onClick = { onNavigate("teen_item/$packId/${e.id}") }) }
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
    if (pack == null || e == null || !TeenContent.open(e, state.user.heldPlans()) || !TeenContent.shows(packId)) { LaunchedEffect(Unit) { onBack() }; return }
    TeenScaffold(pack.title.uppercase(), e.title, if (e.day > 0) "Day ${e.day}" else null, onBack) {
        if (e.verses.isNotEmpty()) Text(e.verses.joinToString(" · "), color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp))
        if (e.extra.isNotBlank()) TeenCard(e.extra, emoji = "🎯")
        // Grace reads the narrated packs (her pack "j_<item id>", like the Bible studies). The button shows only once her
        // recording is on the phone or on the server: not recorded yet (or no way to know: offline, server down), the
        // text below is the whole item and nothing leads to a silent player.
        val voice = state.narratorVoice()
        val canListen by androidx.compose.runtime.produceState(false, e.id, voice) {
            value = e.narrated && com.holysteps.app.audio.VoicePacks.recorded(ctx, voice, com.holysteps.app.data.TeenNarration.packId(e.id))
        }
        if (e.narrated && canListen) TeenButton("Listen with Grace", icon = Icons.Outlined.PlayArrow) {
            com.holysteps.app.data.SanctuaryExternal.register(com.holysteps.app.data.TeenNarration.journey(e))
            onNavigate("sanctuary/${e.id}")
        }
        // Daily prompts: with Faith in Fitness Off, the walk only (no verse, no prayer).
        val faithOn = state.user.contentMode.isFaith && state.user.fitnessFaith != FitnessFaith.OFF
        val text = if (e.prompts.isEmpty()) e.body
            else (if (faithOn) e.prompts else TeenContent.walkOnly(e.prompts)).joinToString("\n\n") { p -> if (p.label.isNotBlank()) "${p.label}: ${p.text}" else p.text }
        text.split(Regex("\n\\s*\n")).filter { it.isNotBlank() }.forEach { para ->
            Text(para.trim(), color = TextPrimary, fontSize = 16.sp, lineHeight = 25.sp, fontWeight = FontWeight.Light, modifier = Modifier.padding(horizontal = 24.dp, vertical = 7.dp))
        }
        if (e.takeaways.isNotEmpty()) TeenCard("Takeaways") { TeenBullets(e.takeaways) }
        if (e.sources.isNotEmpty()) Text("Sources: " + e.sources.joinToString("; "), color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
        if (finished) TeenCard("That's today's. You're done.", "Come back tomorrow for the next one.", "✅")
        else TeenButton("Done for today", icon = Icons.Outlined.CheckCircle) { TeenLocal.markDone(ctx, packId, e.id); finished = true }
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
    TeenScaffold("🔑 YOUTH GROUP", "Youth group code", "Your leader's code gives you the same plan and start date as your group. Your leader never sees your name or progress.", onBack) {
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
    TeenScaffold("👣 WALK & PRAY", if (faith) "Walk & Pray" else "Walk challenge",
        if (faith) "14 days. Walk 15 to 30 minutes and pray for one thing each day." else "14 days. Walk 15 to 30 minutes each day.", onBack, photo = R.drawable.screen_fitness) {
        if (next != null) {
            TeenCard("Day ${next.day}" + (if (faith) ": ${next.title}" else ""), (if (faith) next.body.split("\n\n").firstOrNull() else null) ?: next.extra.ifBlank { null }, "🚶")
            TeenButton("Start today's walk", icon = Icons.Outlined.DirectionsWalk) {
                // The day's theme stays in the walk's ongoing notification (text only: no map, no place).
                com.holysteps.app.data.WalkForegroundService.walkPrayLine = if (faith) "Day ${next.day}: ${next.title}" else null
                TeenLocal.markDone(ctx, TeenContent.Packs.WALK_PRAY, next.id)
                onNavigate(if (faith) "walk_live?venue=outdoor&prayer=1" else "walk_live?venue=outdoor")
            }
        } else TeenCard("Walk & Pray is on its way", "Check back after the next update.", "🚶")
        Text("When you finish, you can share a card with your steps, minutes and distance. Teen cards never show a map, a route or the time you walked.",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
        // Faith in Fitness Off: the walk only, with no prayer prompts or verses.
        days.forEach { d -> TeenCard("Day ${d.day} · " + (if (faith) d.title else "Walk"), null, "👣", done = d.id in done,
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
    TeenScaffold("📵 PHONE FAST", "Phone Fast", "A break from scrolling: a media fast for a few days, with a short plan and prayer for each day. Don't skip meals to fast. Talk with a parent first.", onBack, photo = R.drawable.screen_calm) {
        if (start == null) TeenButton("Start my Phone Fast", icon = Icons.Outlined.PhoneDisabled) { TeenLocal.startPhoneFast(ctx); tick++ }
        else {
            val day = (java.time.temporal.ChronoUnit.DAYS.between(start, LocalDate.now()) + 1).toInt()
            TeenCard("Day $day", "Started ${start.format(DAY_FMT)}.", "📵")
            TextButton(onClick = { TeenLocal.stopPhoneFast(ctx); tick++ }, modifier = Modifier.padding(horizontal = 12.dp)) { Text("End my Phone Fast", color = TextMuted) }
        }
        pack?.entries.orEmpty().forEach { d ->
            val open = TeenContent.open(d, held)
            TeenCard("Day ${d.day} · ${d.title}", d.extra.ifBlank { null }, "📵", locked = !open,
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
    TeenScaffold("📅 SEASONS", "School and sports seasons", "Short challenges that follow your year. The first days are free.", onBack, photo = R.drawable.screen_fitness) {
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
    TeenScaffold("💳 PLANS", "Plans in Teen Mode", if (viaPlay) "Bought in Google Play. If a parent manages your Google account, Family Link asks them first."
        else "This copy of HolySteps came from our website, so it can't sell plans in Teen Mode. Ask a parent for a Family plan seat code, or install HolySteps from Google Play.", onBack) {
        if (viaPlay) {
            Plan.entries.filter { it != Plan.CYCLE || state.user.gender != UserGender.MALE }.forEach { p ->
                val item = WebStore.planItem(p, WebStore.Term.MONTH)
                val price = viewModel.playPlanPrice(item)
                TeenCard(p.displayName, (price?.let { "$it/mo in Google Play" } ?: "Not available in Google Play right now"), p.emoji, done = p in held,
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
    TeenScaffold("👨‍👩‍👧 FAMILY PLAN", "Your seat on a Family plan", "Your parent gives you a seat code from their account page or their app. No account or email needed. Reinstalling HolySteps frees the seat; your parent can give it to you again.", onBack) {
        OutlinedTextField(value = code, onValueChange = { code = it.take(64) }, label = { Text("Seat code") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp))
        TeenButton(if (busy) "Checking…" else "Use my seat", enabled = !busy && code.isNotBlank()) {
            busy = true
            scope.launch {
                msg = when (val r = TeenMode.familySeat(code)) {
                    is TeenMode.Seat.Applied -> "Your seat is on."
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
    TeenScaffold("🛡️ " + TeenFreedom.title(es).uppercase(), TeenFreedom.title(es), TeenFreedom.about(es), onBack) {
        if (chosen == null) {
            Text(TeenFreedom.pick(es), color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp))
            TeenFreedom.Kind.entries.forEach { k ->
                TeenCard(TeenFreedom.label(k, es), onClick = { TeenFreedom.choose(ctx, k); tick++ })
            }
        } else {
            val g = TeenFreedom.guide(chosen, es)
            TeenCard(g.label, g.intro, "🛡️")
            TeenCard(if (es) "Cuando cueste" else "When it's hard") { TeenBullets(g.tryNow) }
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
