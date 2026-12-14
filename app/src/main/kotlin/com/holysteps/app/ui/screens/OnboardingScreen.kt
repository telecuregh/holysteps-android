package com.holysteps.app.ui.screens

import kotlinx.coroutines.launch
import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyMark
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * First-run setup, at most four pages (with the consent, welcome/account and backup screens before it, seven at most):
 * START (Faith or Wellness, what brings you here), YOU (who you are, your name, your season; faith walk and tradition
 * in Faith mode), CYCLE (women who still have periods: last period, cycle and what matters most) and READY (activity,
 * goals and reminder, then the plan). The consent screen before setup is unchanged.
 */
private enum class OnboardingStep { START, YOU, CYCLE, READY }

private val PINK = Color(0xFFEC4899)

@Composable
fun OnboardingScreen(viewModel: AppViewModel) {
    var step by remember { mutableStateOf(OnboardingStep.START) }
    var bringData by remember { mutableStateOf(false) }
    var contentMode by remember { mutableStateOf<ContentMode?>(null) }
    val faith = (contentMode ?: ContentMode.FAITH).isFaith
    var selectedGender by remember { mutableStateOf<UserGender?>(null) }
    var name by remember { mutableStateOf("") }
    var selectedGoals by remember { mutableStateOf(setOf<String>()) }
    // Optional, after goals: how much faith shows in walks and workouts (Full unless they pick otherwise).
    var fitnessFaith by remember { mutableStateOf(FitnessFaith.FULL) }
    // Everything they came for, in the order picked (several allowed). The first pick decides the opening tab.
    var personas by remember { mutableStateOf<List<Persona>>(emptyList()) }
    val personaCtx = androidx.compose.ui.platform.LocalContext.current

    // Ask explicitly once. The suggested selection follows the phone, but saving a concrete choice means a later
    // phone-language change never silently changes sensitive health or faith wording.
    if (!com.holysteps.app.i18n.I18n.hasExplicitChoice(personaCtx)) {
        FirstRunLanguageScreen()
        return
    }

    // Women's cycle answers
    var lastPeriod by remember { mutableStateOf("") }          // "" = don't remember
    var periodAnswered by remember { mutableStateOf(false) }
    var cycleLen by remember { mutableStateOf(28) }
    var periodLen by remember { mutableStateOf(5) }
    var regularity by remember { mutableStateOf(CycleRegularity.REGULAR) }
    var cycleGoal by remember { mutableStateOf<CycleGoal?>(null) }
    var lifeStage by remember { mutableStateOf<LifeStage?>(null) }

    // Everyone
    var faithStage by remember { mutableStateOf<FaithStage?>(null) }
    var faithTradition by remember { mutableStateOf<FaithTradition?>(null) }
    var stepGoal by remember { mutableStateOf(7000) }
    var reminder by remember { mutableStateOf(ReminderTime.MORNING) }

    val isFemale = selectedGender == UserGender.FEMALE
    // Teen Mode: no life-stage or cycle-goal questions (teens are always cycling; My Cycle asks nothing up front), no
    // sign-in or restore buttons (Phase 1 teens have no account).
    val teen by com.holysteps.app.data.TeenMode.band.collectAsState()
    val isTeen = teen == com.holysteps.app.data.AgeBand.TEEN
    val postMenopause = isFemale && lifeStage == LifeStage.POSTMENOPAUSE && !isTeen
    val flow = remember(isFemale, postMenopause, isTeen) {
        OnboardingStep.values().filter { it != OnboardingStep.CYCLE || (isFemale && !postMenopause && !isTeen) }
    }
    fun next() { val i = flow.indexOf(step); if (i in 0 until flow.size - 1) step = flow[i + 1] }
    // Back on the first step returns to the welcome screen (create an account or sign in) instead of leaving the app.
    fun back() { FirstRunGate.previousStep(flow, step)?.let { step = it } ?: run { if (!isTeen) viewModel.reopenAccountPrompt(signIn = false) } }
    androidx.activity.compose.BackHandler { back() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        Column(Modifier.fillMaxSize()) {
            // Back + progress bar, and on every step a way to sign in instead (the welcome screen's sign-in).
            Row(
                Modifier.fillMaxWidth().padding(top = 44.dp, start = 12.dp, end = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step != OnboardingStep.START) {
                    TextButton(onClick = { back() }) { Text("←", color = TextMuted, fontSize = 20.sp) }
                    val progress = flow.indexOf(step).toFloat() / (flow.size - 1)
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(NeutralOverlay(0.1f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progress)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(HarmonyRingFaith, HarmonyPeachItalic, HarmonyRingBody))))
                    }
                } else Spacer(Modifier.weight(1f))
                if (!isTeen) TextButton(onClick = { viewModel.reopenAccountPrompt(signIn = true) }) {
                    Text("Sign in", color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                }
            }

            val stillMotion = reduceMotion()
            AnimatedContent(
                targetState = step,
                transitionSpec = {
                    if (stillMotion) EnterTransition.None togetherWith ExitTransition.None
                    else (slideInHorizontally { it / 2 } + fadeIn()) togetherWith (slideOutHorizontally { -it / 2 } + fadeOut())
                },
                label = "onboarding_step",
                modifier = Modifier.weight(1f)
            ) { current ->
                when (current) {
                    OnboardingStep.START -> WelcomeStep(faith = faith, canContinue = contentMode != null, onNext = { next() }) {
                        SetupHeading("How would you like HolySteps?", "Both have the same walking, fitness and wellness tools. You can switch any time in Profile.")
                        ContentMode.values().forEach { m ->
                            OptionRow(m.emoji, m.label, m.blurb, contentMode == m, PurplePrimary) { contentMode = m }
                        }
                        // UNSET is "not answered", never a choice (it showed as an empty last card).
                        val opts = Persona.values().filter { it != Persona.UNSET && (it != Persona.FAITH || faith) }
                        SetupHeading("What brings you here?", "Choose all that apply. We'll open HolySteps at your first choice; everything else is one tap away.")
                        opts.forEach { p ->
                            OptionRow(p.emoji, p.label, p.blurb, p in personas, PurplePrimary) { personas = if (p in personas) personas - p else personas + p }
                        }
                    }
                    OnboardingStep.YOU -> StepScaffold(
                        "About you",
                        if (faith) "We'll personalize your devotionals, wellness tracking and prayer content just for you."
                        else "We'll personalize your fitness, wellness tracking and coaching just for you.",
                        "Continue",
                        buttonEnabled = selectedGender != null && (selectedGender != UserGender.FEMALE || lifeStage != null || isTeen),
                        onButton = { next() }
                    ) {
                        GenderCards(faith = faith, selected = selectedGender, onSelect = { selectedGender = it })
                        Spacer(Modifier.height(8.dp))
                        Text("This can't be changed later, because your plan and content are built around it.",
                            color = TextSubtle, fontSize = 12.sp, textAlign = TextAlign.Center)
                        SetupHeading("What's your name?", if (faith) "We'll use it to greet you each day. Optional." else "We'll use it to greet you each day. Optional.")
                        NameField(name = name, onNameChange = { name = it })
                        if (isFemale && !isTeen) {
                            SetupHeading("Which season are you in?", "Your plan changes with it, and you can update it anytime in Profile.")
                            LifeStageOptions(selected = lifeStage, onSelect = { lifeStage = it })
                        }
                        if (faith) {
                            SetupHeading("Where are you in your faith walk?", "No wrong answers. Faith Chat and devotionals will meet you right here.")
                            FaithStage.values().forEach { f ->
                                OptionRow(f.emoji, f.label, f.description, faithStage == f, PurplePrimary) { faithStage = f }
                            }
                            SetupHeading("Which tradition feels like home?", "Your Rosary, Jesus Prayer, or scripture-first content will follow this. Change it anytime in Profile.")
                            FaithTradition.values().forEach { t ->
                                OptionRow(t.emoji, t.label, t.description, faithTradition == t, PurplePrimary) { faithTradition = t }
                            }
                        }
                    }
                    OnboardingStep.CYCLE -> StepScaffold(
                        "Your cycle",
                        "This powers your phase, predictions and daily tips. Not sure? Keep the defaults: HolySteps learns your real cycle as you log.",
                        "Continue", buttonEnabled = periodAnswered && cycleGoal != null, onButton = { next() }
                    ) {
                        SetupHeading("When did your last period start?", "Pick the first day of your most recent period.")
                        PeriodStartPicker(selected = lastPeriod, answered = periodAnswered, onSelect = { lastPeriod = it; periodAnswered = true })
                        SetupHeading("Tell us about your cycle", "")
                        CycleDetailsFields(
                            cycleLen = cycleLen, periodLen = periodLen, regularity = regularity,
                            onCycleLen = { cycleLen = it }, onPeriodLen = { periodLen = it }, onRegularity = { regularity = it }
                        )
                        SetupHeading("What matters most for your cycle?", "We'll shape your insights and daily tips around this.")
                        CycleGoal.values().forEach { g ->
                            OptionRow(g.emoji, g.label, "", cycleGoal == g, PINK) { cycleGoal = g }
                        }
                    }
                    OnboardingStep.READY -> ReadyStep(
                        faith = faith,
                        name = name.trim(),
                        gender = selectedGender ?: UserGender.UNSET,
                        stepGoal = stepGoal,
                        faithStage = faithStage ?: FaithStage.GROWING,
                        faithTradition = faithTradition ?: FaithTradition.NON_DENOMINATIONAL,
                        lastPeriod = if (postMenopause) "" else lastPeriod,
                        cycleLen = cycleLen,
                        periodLen = periodLen,
                        reminder = reminder,
                        lifeStage = if (isFemale) lifeStage ?: LifeStage.CYCLING else LifeStage.CYCLING,
                        goals = selectedGoals,
                        contentMode = contentMode ?: ContentMode.FAITH,
                        bringData = bringData,
                        onToggleBringData = { bringData = !bringData },
                        teen = isTeen,
                        choices = {
                            SetupHeading("How active are you right now?", "This sets your starting step goal. After a week, HolySteps suggests one from your own steps. About 7,000 a day is enough for most of the health benefit.")
                            listOf(
                                Triple("🪑", "Getting started", 5000), Triple("🚶", "Lightly active", 7000),
                                Triple("🏃", "Active", 10000), Triple("⚡", "Very active", 12500)
                            ).forEach { (e, label, goal) ->
                                OptionRow(e, label, "%,d steps a day".format(goal), stepGoal == goal, GreenPrimary) { stepGoal = goal }
                            }
                            SetupHeading("What are your goals?", "Choose all that matter to you.")
                            GoalsOptions(faith = faith, gender = selectedGender ?: UserGender.UNSET, selectedGoals = selectedGoals,
                                onToggle = { g -> selectedGoals = if (g in selectedGoals) selectedGoals - g else selectedGoals + g })
                            if (faith) {
                                SetupHeading("Faith in your workouts?", "Optional. Your Faith tab stays the same either way, and you can change this anytime in Profile.")
                                FitnessFaith.entries.forEach { f ->
                                    OptionRow(when (f) { FitnessFaith.FULL -> "✝️"; FitnessFaith.LIGHT -> "📖"; FitnessFaith.OFF -> "👟" },
                                        f.label, f.blurb, fitnessFaith == f, PurplePrimary) { fitnessFaith = f }
                                }
                            }
                            SetupHeading(if (faith) "When should we nudge you to pray?" else "When should we remind you to move?",
                                if (faith) "A gentle daily reminder with your verse and streak." else "A gentle daily reminder with your steps and your reflection.")
                            ReminderTime.values().forEach { r ->
                                OptionRow(r.emoji, r.label, "", reminder == r, PurplePrimary) { reminder = r }
                            }
                            Spacer(Modifier.height(8.dp))
                        },
                        onFinish = {
                            // Coming from another app: open "Bring your data" as soon as setup is done.
                            val chosen = personas.firstOrNull() ?: Persona.UNSET
                            Engagement.setPersonas(personaCtx, personas)
                            // Coming from another app: "Bring your data" wins. Otherwise open the tab they came for.
                            if (bringData) viewModel.openRoute("bring_data")
                            else chosen.openingRoute(selectedGender == UserGender.MALE)?.let { viewModel.openRoute(it) }
                            viewModel.completeOnboarding(
                                name = name.trim().ifBlank {
                                    if (!faith) "Friend" else if (selectedGender == UserGender.MALE) "Brother" else "Sister"
                                },
                                gender = selectedGender ?: UserGender.UNSET,
                                cycleLen = cycleLen,
                                periodLen = periodLen,
                                lastPeriod = if (postMenopause) "" else lastPeriod,
                                stepGoal = stepGoal,
                                faithStage = faithStage ?: FaithStage.GROWING,
                                goals = selectedGoals,
                                cycleRegularity = regularity,
                                cycleGoal = cycleGoal ?: CycleGoal.WELLNESS,
                                reminderTime = reminder,
                                faithTradition = faithTradition ?: FaithTradition.NON_DENOMINATIONAL,
                                lifeStage = if (isFemale) lifeStage ?: LifeStage.CYCLING else LifeStage.CYCLING,
                                contentMode = contentMode ?: ContentMode.FAITH
                            )
                            if (faith && fitnessFaith != FitnessFaith.FULL) viewModel.setFitnessFaith(fitnessFaith)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FirstRunLanguageScreen() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val suggested = remember { com.holysteps.app.i18n.I18n.suggestedChoice() }
    var selected by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(suggested) }
    val choices = remember { com.holysteps.app.i18n.I18n.selectableChoices.filter { it != com.holysteps.app.i18n.I18n.Choice.SYSTEM } }
    Column(
        Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HarmonyMark(width = 140.dp)
        Spacer(Modifier.height(20.dp))
        Text("Choose your language", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(
            "Your phone suggests ${suggested.label}. You can choose another language and change it later in Profile.",
            color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp)
        )
        choices.forEach { choice ->
            val selectedNow = selected == choice
            Column(
                Modifier.fillMaxWidth().padding(bottom = 9.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (selectedNow) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                    .border(1.dp, if (selectedNow) PurplePrimary else NeutralOverlay(0.12f), RoundedCornerShape(16.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) { selected = choice }
                    .padding(horizontal = 16.dp, vertical = 13.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = selectedNow, onClick = { selected = choice })
                    Text(choice.label, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    if (choice == suggested) Text("  Suggested", color = PurpleText, fontSize = 12.sp)
                }
            }
        }
        Button(
            onClick = {
                com.holysteps.app.i18n.I18n.setChoice(ctx, selected)
                (ctx as? android.app.Activity)?.recreate()
            },
            modifier = Modifier.fillMaxWidth().height(54.dp).padding(top = 6.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)
        ) { Text("Continue", color = Color.White, fontWeight = FontWeight.Bold) }
    }
}

/** A question inside a setup page (a page holds several of them). */
@Composable
private fun SetupHeading(title: String, subtitle: String) {
    Spacer(Modifier.height(20.dp))
    Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth())
    if (subtitle.isNotBlank()) Text(subtitle, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.fillMaxWidth())
    Spacer(Modifier.height(8.dp))
}

// ─────────────────────────────────────────────
// Shared pieces
// ─────────────────────────────────────────────

@Composable
private fun StepScaffold(
    title: String,
    subtitle: String,
    buttonText: String,
    buttonEnabled: Boolean = true,
    onButton: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp).navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(24.dp))
            Text(title, color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center, lineHeight = 34.sp)
            Spacer(Modifier.height(10.dp))
            Text(subtitle, color = TextMuted, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(28.dp))
            content()
            Spacer(Modifier.height(16.dp))
        }
        Button(
            onClick = onButton,
            enabled = buttonEnabled,
            modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) {
            Text(buttonText, color = HarmonyOnGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun OptionRow(emoji: String, title: String, desc: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 24.sp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (desc.isNotBlank()) Text(desc, color = TextMuted, fontSize = 12.sp)
        }
        if (selected) Text("✓", color = HarmonyAccent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ChoiceStep(
    title: String, subtitle: String,
    options: List<Triple<String, String, String>>,
    selectedIndex: Int, accent: Color,
    onSelect: (Int) -> Unit, onNext: () -> Unit
) {
    StepScaffold(title, subtitle, "Continue", buttonEnabled = selectedIndex >= 0, onButton = onNext) {
        options.forEachIndexed { i, (emoji, label, desc) ->
            OptionRow(emoji, label, desc, i == selectedIndex, accent) { onSelect(i) }
        }
    }
}

/** Like [ChoiceStep], but any number of options can be picked (tap again to unpick). */
@Composable
private fun MultiChoiceStep(
    title: String, subtitle: String,
    options: List<Triple<String, String, String>>,
    selected: Set<Int>, accent: Color,
    onToggle: (Int) -> Unit, onNext: () -> Unit
) {
    StepScaffold(title, subtitle, "Continue", buttonEnabled = selected.isNotEmpty(), onButton = onNext) {
        options.forEachIndexed { i, (emoji, label, desc) ->
            OptionRow(emoji, label, desc, i in selected, accent) { onToggle(i) }
        }
    }
}

// ─────────────────────────────────────────────
// Welcome
// ─────────────────────────────────────────────

@Composable
private fun WelcomeStep(faith: Boolean, canContinue: Boolean, onNext: () -> Unit, extra: @Composable ColumnScope.() -> Unit) {
    var restoring by remember { mutableStateOf(false) }
    var signingIn by remember { mutableStateOf(false) }
    // The content scrolls and the button stays pinned at the bottom, so it is always on screen, whatever the
    // phone's size or text size (it used to be centred with no scroll, which pushed the button off the screen).
    Column(Modifier.fillMaxSize().padding(horizontal = 28.dp).navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))
            com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.welcome_path, height = 190.dp, rounded = true)
            Spacer(Modifier.height(14.dp))
            Text("HolySteps", color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Light)
            HarmonyMark(Modifier.padding(top = 6.dp))
            Spacer(Modifier.height(8.dp))
            Text(
                if (faith) "Walk in faith, track your wellness,\ngrow in God every day."
                else "Walk more, feel better,\nbuild habits that last.",
                color = TextMuted, fontSize = 15.sp, lineHeight = 23.sp, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            (if (faith) listOf(
                "🛤️  Walk real Bible journeys with your steps",
                "✝️  Faith Chat & guided Prayer",
                "📝  Prayer list — watch God answer",
                "📓  Faith Journal + Reflections",
                "🌸  Cycle-synced faith & wellness"
            ) else listOf(
                "🗺️  Walk famous routes with your steps",
                "🧭  A daily coach for workouts and calm",
                "🎧  Guided breathing, sleep and focus sessions",
                "📓  A journal with a fresh prompt each day",
                "🌸  Cycle-synced fitness & wellness"
            )).take(3).forEach { feature ->
                Row(
                    modifier = Modifier
                        .padding(vertical = 4.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(BgSurface)
                        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .padding(horizontal = 16.dp, vertical = 11.dp)
                ) {
                    Text(feature, color = TextPrimary, fontSize = 14.sp)
                }
            }
            extra()
            Spacer(Modifier.height(12.dp))
            // A new phone: bring an encrypted backup back with the recovery code instead of starting over.
            val teenHere = com.holysteps.app.data.TeenMode.isTeen
            if (!teenHere) TextButton(onClick = { restoring = true }) { Text("New phone? Restore your backup", color = HarmonyAccent, fontSize = 14.sp) }
            // Have a HolySteps account: sign in and bring everything back (optional; the app works fully without one).
            if (!teenHere) TextButton(onClick = { signingIn = true }) { Text("Have an account? Sign in", color = HarmonyAccent, fontSize = 14.sp) }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = onNext,
            enabled = canContinue,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) {
            Text(if (canContinue) "Get Started" else "Choose Faith or Wellness above", color = HarmonyOnGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Text("Takes about 1 minute", color = TextSubtle, fontSize = 12.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 20.dp))
    }
    if (restoring) RestoreDialog(onDismiss = { restoring = false })
    if (signingIn) androidx.compose.ui.window.Dialog(onDismissRequest = { signingIn = false },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false)) {
        // The dialog is its own window and the glass themes paint BgDark transparent: give it a solid page.
        val screenBg = (if (BgDark.alpha < 1f) SolidSurface else BgDark).copy(alpha = 1f)
        Box(Modifier.fillMaxSize().background(screenBg)) {
            AccountScreen(onBack = { signingIn = false }, startWithSignIn = true)
        }
    }
}

// ─────────────────────────────────────────────
// Gender
// ─────────────────────────────────────────────

@Composable
private fun GenderCards(faith: Boolean, selected: UserGender?, onSelect: (UserGender) -> Unit) {
    Column {
        GenderCard(
            emoji = "🌸", title = "I'm a Woman",
            description = if (faith) "Women's devotionals, cycle wellness tracking, and faith for every phase of life."
            else "Cycle tracking, fitness and wellness coaching for every phase of life.",
            isSelected = selected == UserGender.FEMALE,
            gradientColors = listOf(Color(0xFF2D0A28), Color(0xFF1A0A18)),
            borderColor = PINK,
            onClick = { onSelect(UserGender.FEMALE) }
        )
        Spacer(Modifier.height(16.dp))
        GenderCard(
            emoji = "⚔️", title = "I'm a Man",
            description = if (faith) "Men's devotionals, purpose-driven wellness, and faith for the man God called you to be."
            else "Strength, focus and purpose-driven wellness coaching for men.",
            isSelected = selected == UserGender.MALE,
            gradientColors = listOf(Color(0xFF0A1B2D), Color(0xFF0A1018)),
            borderColor = Color(0xFF3B82F6),
            onClick = { onSelect(UserGender.MALE) }
        )
    }
}

@Composable
private fun GenderCard(
    emoji: String, title: String, description: String, isSelected: Boolean,
    gradientColors: List<Color>, borderColor: Color, onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        glow = borderColor,
        warm = isSelected
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .background(borderColor.copy(alpha = 0.18f), RoundedCornerShape(16.dp))
                    .border(1.dp, if (isSelected) HarmonyGoldEdge else borderColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) { Text(emoji, fontSize = 28.sp) }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(description, color = TextMuted, fontSize = 13.sp, lineHeight = 20.sp)
            }
            if (isSelected) Text("✓", color = HarmonyAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }
    }
}

// ─────────────────────────────────────────────
// Name
// ─────────────────────────────────────────────

@Composable
private fun NameField(name: String, onNameChange: (String) -> Unit) {
    run {
        OutlinedTextField(
            value = name,
            onValueChange = { if (it.length <= 30) onNameChange(it) },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Your first name", color = TextMuted) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PurplePrimary,
                unfocusedBorderColor = NeutralOverlay(0.1f),
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary,
                cursorColor = PurpleLight,
                focusedContainerColor = BgSurface,
                unfocusedContainerColor = BgSurface
            ),
            textStyle = LocalTextStyle.current.copy(fontSize = 18.sp, textAlign = TextAlign.Center),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, capitalization = KeyboardCapitalization.Words)
        )
    }
}

// ─────────────────────────────────────────────
// Women: when did your last period start?
// ─────────────────────────────────────────────

@Composable
private fun PeriodStartPicker(selected: String, answered: Boolean, onSelect: (String) -> Unit) {
    val ymd = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val monFmt = remember { SimpleDateFormat("MMM", Locale.getDefault()) }
    val days = remember {
        (0 until 45).map { i ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
            Triple(ymd.format(c.time), c, i)
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            items(days) { (key, cal, ago) ->
                val isSel = key == selected
                Column(
                    Modifier
                        .width(62.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSel) HarmonyGoldButton.copy(alpha = 0.24f) else BgSurface)
                        .border(if (isSel) 1.5.dp else 1.dp, if (isSel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                        .clickable { onSelect(key) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(if (ago == 0) "Today" else dayFmt.format(cal.time), color = if (isSel) PINK else TextMuted, fontSize = 11.sp)
                    Text("${cal.get(Calendar.DAY_OF_MONTH)}", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(monFmt.format(cal.time), color = TextMuted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("← swipe for earlier dates", color = TextSubtle, fontSize = 11.sp)
        Spacer(Modifier.height(20.dp))
        OptionRow("🤔", "I don't remember", "You can log it later from the Cycle tab",
            selected = answered && selected.isBlank(), accent = PINK) { onSelect("") }
        if (selected.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            val ago = days.firstOrNull { it.first == selected }?.third ?: 0
            Text(
                if (ago == 0) "Started today — we'll take gentle care of you 🌹"
                else "That's $ago day${if (ago == 1) "" else "s"} ago — you're on cycle day ${ago + 1}",
                color = PINK.readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
            )
        }
    }
}

// ─────────────────────────────────────────────
// Women: cycle length, period length, regularity
// ─────────────────────────────────────────────

@Composable
private fun CycleDetailsFields(
    cycleLen: Int, periodLen: Int, regularity: CycleRegularity,
    onCycleLen: (Int) -> Unit, onPeriodLen: (Int) -> Unit, onRegularity: (CycleRegularity) -> Unit
) {
    Column {
        Stepper("Cycle length", "From the first day of one period to the next", cycleLen, "days", 21..45, onCycleLen)
        Spacer(Modifier.height(14.dp))
        Stepper("Period length", "How many days you usually bleed", periodLen, "days", 2..10, onPeriodLen)
        Spacer(Modifier.height(20.dp))
        Text("How regular is it?", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(6.dp))
        CycleRegularity.values().forEach { r ->
            OptionRow(
                when (r) { CycleRegularity.REGULAR -> "📆"; CycleRegularity.IRREGULAR -> "🌀"; CycleRegularity.UNSURE -> "🤷‍♀️" },
                r.label, "", r == regularity, PINK
            ) { onRegularity(r) }
        }
    }
}

@Composable
private fun Stepper(title: String, desc: String, value: Int, unit: String, range: IntRange, onChange: (Int) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        }
        RoundButton("−", enabled = value > range.first) { onChange(value - 1) }
        Column(Modifier.width(58.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("$value", color = PINK.readable(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(unit, color = TextMuted, fontSize = 11.sp)
        }
        RoundButton("+", enabled = value < range.last) { onChange(value + 1) }
    }
}

@Composable
private fun RoundButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(if (enabled) HarmonyGoldButton.copy(alpha = 0.24f) else NeutralOverlay(0.04f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (enabled) TextPrimary else TextSubtle, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

// ─────────────────────────────────────────────
// Goals
// ─────────────────────────────────────────────

@Composable
private fun GoalsOptions(faith: Boolean, gender: UserGender, selectedGoals: Set<String>, onToggle: (String) -> Unit) {
    val goals = if (!faith) listOf(
        "👣 Walk more every day",
        "💪 Get stronger and fitter",
        if (gender == UserGender.MALE) "🧠 Build discipline and focus" else "🌸 Understand my body and wellness",
        "😴 Sleep better",
        "🕊️ Feel calmer and less anxious",
        "🎯 Build habits that last",
        FREEDOM_GOAL
    ) else if (gender == UserGender.MALE) listOf(
        "🙏 Deepen my prayer life",
        "📖 Read the Bible consistently",
        "💪 Build discipline in faith and fitness",
        "👨‍👩‍👧 Lead my family with faith",
        "🤝 Find accountability with other men",
        "⚔️ Become the man God called me to be",
        FREEDOM_GOAL
    ) else listOf(
        "🙏 Deepen my prayer life",
        "📖 Read the Bible consistently",
        "🌸 Understand my body and wellness",
        "💪 Build daily faith habits",
        "🕊️ Find peace from anxiety",
        "✨ Walk in my God-given purpose",
        FREEDOM_GOAL
    )
    Column {
        goals.forEach { goal ->
            val emoji = goal.substringBefore(" ")
            OptionRow(emoji, goal.substringAfter(" "), "", goal in selectedGoals, PurplePrimary) { onToggle(goal) }
        }
    }
}

// ─────────────────────────────────────────────
// Ready — personalized plan summary
// ─────────────────────────────────────────────

@Composable
private fun ReadyStep(
    faith: Boolean,
    name: String, gender: UserGender, stepGoal: Int, faithStage: FaithStage,
    faithTradition: FaithTradition,
    lastPeriod: String, cycleLen: Int, periodLen: Int, reminder: ReminderTime,
    lifeStage: LifeStage = LifeStage.CYCLING,
    goals: Set<String> = emptySet(),
    contentMode: ContentMode = ContentMode.FAITH,
    bringData: Boolean = false,
    onToggleBringData: () -> Unit = {},
    choices: @Composable ColumnScope.() -> Unit = {},
    teen: Boolean = false,
    onFinish: () -> Unit
) {
    val isFemale = gender == UserGender.FEMALE
    val cycleDay = if (lastPeriod.isNotBlank()) (daysBetween(lastPeriod, todayString()).coerceAtLeast(0) % cycleLen) + 1 else 0
    val phase = if (cycleDay > 0) cyclePhaseFor(cycleDay, periodLen, cycleLen) else null
    val daysToNext = if (cycleDay > 0) cycleLen - cycleDay + 1 else 0

    StepScaffold(
        if (name.isBlank()) "Your plan is ready" else "$name, your plan\nis ready",
        "Here's how HolySteps will walk with you every day.",
        if (faith) "Start My Journey 🙏" else "Start My Journey 🌿", onButton = onFinish
    ) {
        // The last choices (activity, goals, reminder) sit at the top of this page, then the plan they make.
        choices()
        SetupHeading("Your plan", "")
        val reminderText = if (reminder == ReminderTime.OFF) "off" else reminder.label.substringBefore(" ·").lowercase()
        val unit = defaultDistanceUnit(Locale.getDefault().country)
        val cycleRows = buildList {
            if (isFemale && lifeStage == LifeStage.POSTMENOPAUSE) {
                add(ReadyRow("🌿", "Vitality plan", "Strength, balance and heart days built for this season — no cycle tracking"))
                add(ReadyRow("🎧", "Menopause care", if (faith) "Guided calm for hot flashes and night sweats in the Audio Sanctuary" else "Guided calm for hot flashes and night sweats in Stillness sessions"))
            } else if (isFemale) {
                if (phase != null) add(ReadyRow(phase.emoji, "You're in your ${phase.label} phase", "Cycle day $cycleDay · next period in about $daysToNext days"))
                else add(ReadyRow("🌸", "Cycle tracking", "Log your period anytime to unlock predictions"))
                if (lifeStage == LifeStage.PERIMENOPAUSE) add(ReadyRow("🌗", "Perimenopause support", "Track hot flashes, sleep and changing cycles alongside your plan"))
            }
        }
        readyRows(faith = faith, teen = teen, gender = gender, stepGoal = stepGoal, faithStage = faithStage, faithTradition = faithTradition,
            reminderText = reminderText, emmausDistance = unit.compactText(11.0), parkDistance = unit.compactText(10.0), cycleRows = cycleRows)
            .forEach { PlanRow(it.emoji, it.title, it.desc) }
        Spacer(Modifier.height(10.dp))
        if (readyShowsPlansCard(teen)) {
            PlansForYouCard(UserProfile(gender = gender, goals = goals, stepGoal = stepGoal, contentMode = contentMode, lifeStage = lifeStage))
        } else {
            // Teen Mode: no website prices and no plans card (TEEN-CONTRACT), and no backup to offer, so it says so.
            Text(TEEN_STAYS_ON_PHONE, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(horizontal = 4.dp))
        }
        // Optional extras behind one entry, so the page has one main action: Start.
        Spacer(Modifier.height(10.dp))
        var extras by remember { mutableStateOf(false) }
        com.holysteps.app.ui.components.MoreEntry(
            title = if (extras) "Show less" else "More options (optional)",
            sub = if (teen) "How you heard about us, and bringing data from another app" else "How you heard about us, bringing data from another app, and backup",
            open = extras, modifier = Modifier.padding(horizontal = 0.dp)
        ) { extras = !extras }
        if (extras) {
        Spacer(Modifier.height(10.dp))
        HeardFromPicker()
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(GoldPrimary.copy(alpha = 0.12f))
                .border(1.dp, GoldPrimary.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Text("🎁  Welcome gift: 25 points + 1 Streak Shield to protect your first streak",
                color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(10.dp))
        // Someone switching from another app can bring their history: it opens right after setup, and is always in Profile.
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(PurplePrimary.copy(alpha = if (bringData) 0.28f else 0.12f))
                .border(1.dp, PurplePrimary.copy(alpha = if (bringData) 0.9f else 0.4f), RoundedCornerShape(14.dp))
                .clickable(onClick = onToggleBringData)
                .padding(14.dp)
        ) {
            Text(
                if (bringData) "✓  We'll help you bring your data from your other app right after this"
                else if (isFemale && lifeStage == LifeStage.CYCLING) "📦  Coming from another app? Tap to bring your periods, journal, baby log or streak with you"
                else "📦  Coming from another app? Tap to bring your journal, health notes or streak with you",
                color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
            )
        }
        if (readyShowsPlansCard(teen)) {
            Spacer(Modifier.height(10.dp))
            BackupOptIn()
        }
        }
    }
}

/** A row of the setup summary. */
internal data class ReadyRow(val emoji: String, val title: String, val desc: String)

/** Teen Mode's line under the setup summary: nothing of a teen's leaves the phone, and there is no backup (TeenProfile). */
internal const val TEEN_STAYS_ON_PHONE = "In Teen Mode, everything stays on this phone only and isn't backed up. If you reset or change phones, Teen Mode starts fresh."

/**
 * The setup summary's rows. A teen gets no Faith Chat or Coach chat row (AI is off in Teen Mode) and no plans card
 * with website prices (TEEN-CONTRACT); [cycleRows] go in after the journey rows. Pure, unit-tested (TeenSetupRowsTest).
 */
internal fun readyRows(
    faith: Boolean, teen: Boolean, gender: UserGender, stepGoal: Int, faithStage: FaithStage, faithTradition: FaithTradition,
    reminderText: String, emmausDistance: String, parkDistance: String, cycleRows: List<ReadyRow> = emptyList()
): List<ReadyRow> = buildList {
    if (faith) {
        add(ReadyRow("🙏", "Daily prayer", "4 guided moments · reminder $reminderText"))
        add(ReadyRow("📖", "Devotional plan", if (gender == UserGender.MALE) "30 days of strength for men" else "30 days of strength for women"))
    } else {
        add(ReadyRow("🧘", "Daily mind practice", "4 small moments · reminder $reminderText"))
        add(ReadyRow("💭", "Daily reflection", "A fresh thought and a journal prompt every day"))
    }
    add(ReadyRow("👣", "Step goal", "%,d steps a day".format(stepGoal)))
    if (faith) {
        add(ReadyRow("🛤️", "First Bible Journey", "Road to Emmaus · $emmausDistance with Jesus"))
        if (!teen) add(ReadyRow(faithStage.emoji, "Faith Chat tuned for you", faithStage.label))
        add(ReadyRow(faithTradition.emoji, "Your tradition", faithTradition.label))
    } else {
        add(ReadyRow("🗺️", "First Walking Journey", "Central Park Grand Loop · $parkDistance of landmarks"))
        if (!teen) add(ReadyRow("💬", "Coach chat", "Ask about workouts, sleep, habits and stress any time"))
    }
    addAll(cycleRows)
    add(ReadyRow("🧭", "Daily coach", if (faith) "A workout, a word and a moment of calm — tuned to how you feel each day" else "A workout, a reflection and a moment of calm — tuned to how you feel each day"))
}

/** Teen Mode shows no plans card (no website prices) and no backup offer in setup (a teen's data isn't backed up). */
internal fun readyShowsPlansCard(teen: Boolean): Boolean = !teen

/** Setup's opt-in for the encrypted backup: off unless the person turns it on here or later in Profile. */
@Composable
private fun BackupOptIn() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var on by remember { mutableStateOf(com.holysteps.app.data.Backup.recoveryCode(context) != null) }
    var newCode by remember { mutableStateOf<String?>(null) }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(GreenPrimary.copy(alpha = if (on) 0.24f else 0.10f))
            .border(1.dp, GreenPrimary.copy(alpha = if (on) 0.9f else 0.4f), RoundedCornerShape(14.dp))
            .clickable(enabled = !on) { newCode = com.holysteps.app.data.Vault.newRecoveryCode() }
            .padding(14.dp)
    ) {
        Text(
            if (on) "Backup is on. Your data is saved every day and comes back on a new phone with your recovery code."
            else "Lost or new phone? Tap to keep a locked backup on our server so your data can come back.",
            color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold
        )
        if (!on) {
            Spacer(Modifier.height(4.dp))
            Text("Optional. It is locked with a code only you have, so we can't read it. You can turn it on or off any time in Profile.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
    }
    newCode?.let { code ->
        NewCodeDialog(code, onCancel = { newCode = null }, onSaved = {
            newCode = null
            on = true
            // The first upload may wait for sign-in; the daily backup picks it up either way.
            scope.launch { com.holysteps.app.data.Backup.turnOn(context, code) }
        })
    }
}

@Composable
private fun LifeStageOptions(selected: LifeStage?, onSelect: (LifeStage) -> Unit) {
    Column {
        LifeStage.values().forEach { stage ->
            val sel = stage == selected
            // A real woman in each season, so the choice reads at a glance.
            val photo = when (stage) {
                LifeStage.CYCLING -> com.holysteps.app.R.drawable.season_cycling
                LifeStage.PERIMENOPAUSE -> com.holysteps.app.R.drawable.season_perimenopause
                LifeStage.POSTMENOPAUSE -> com.holysteps.app.R.drawable.season_postmenopause
            }
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (sel) HarmonyGoldButton.copy(alpha = 0.20f) else BgSurface)
                    .border(if (sel) 1.5.dp else 1.dp, if (sel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                    .clickable { onSelect(stage) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.foundation.Image(
                    painter = androidx.compose.ui.res.painterResource(photo),
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.size(width = 84.dp, height = 104.dp)
                )
                Column(Modifier.weight(1f).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text("${stage.emoji} ${stage.label}", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(stage.description, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun PlanRow(emoji: String, title: String, desc: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 22.sp)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(desc, color = TextMuted, fontSize = 12.sp)
        }
    }
}


/**
 * The plans that fit these answers (see Plans.kt fittingPlans): their body plan, Faith or Calm, Fitness. Shown at the
 * end of setup so what they are offered later matches what they told us; nothing is charged here.
 */
@Composable
private fun PlansForYouCard(profile: UserProfile) {
    val faith = profile.contentMode.isFaith
    val fits = profile.fittingPlans()
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        glow = HarmonyRingFaith
    ) {
        Text("👑 Plans made for you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("From your answers. Everything above is yours free; these add more.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(8.dp))
        fits.forEach { p ->
            val year = WebStore.planItem(p, WebStore.Term.YEAR)
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(p.emoji, fontSize = 18.sp, modifier = Modifier.width(30.dp))
                Column(Modifier.weight(1f)) {
                    // "Cycle" reads wrong once periods have changed or stopped; the plan is the same, the name fits her season.
                    Text(profile.nameOf(p), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Text(p.taglineFor(faith), color = TextMuted, fontSize = 12.sp)
                }
                Text(year.priceText + "/yr", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (profile.recommendsComplete()) {
            val complete = WebStore.complete(WebStore.Term.YEAR)
            val apart = fits.sumOf { WebStore.planItem(it, WebStore.Term.YEAR).priceUsd }
            Spacer(Modifier.height(6.dp))
            Text(completeVsApart(complete.priceUsd, apart, fits.size),
                color = GoldText, fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold
            )
        }
        Text("Nothing is charged now. You can try them right after this, or anytime in Profile.", color = TextSubtle, fontSize = 11.sp,
            modifier = Modifier.padding(top = 6.dp))
    }
}

/**
 * The setup card's Complete line, from the prices now: how much less all four cost than the [count] plans that fit
 * ([apartUsd] together), the same, or how much more. Each plan has its own price, so any of the three can be true.
 */
internal fun completeVsApart(completeUsd: Double, apartUsd: Double, count: Int): String {
    val c = String.format(java.util.Locale.US, "$%,.2f", completeUsd)
    val diff = String.format(java.util.Locale.US, "$%,.2f", kotlin.math.abs(apartUsd - completeUsd))
    return when {
        apartUsd - completeUsd > 0.004 -> "Or all four as Complete for $c a year, $diff less than these $count on their own."
        completeUsd - apartUsd <= 0.004 -> "Or all four as Complete for $c a year, the same as these $count on their own."
        else -> "Or all four as Complete for $c a year, just $diff more than these $count."
    }
}

/** Optional: "How did you hear about HolySteps?" One tap saves it (sent with the install attribution); skipping is fine. */
@Composable
private fun HeardFromPicker() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var picked by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxWidth()) {
        Text("How did you hear about HolySteps? (optional)", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        com.holysteps.app.data.InstallAttribution.HEARD_FROM.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (label, key) ->
                    val on = picked == key
                    Box(
                        Modifier.weight(1f).heightIn(min = 44.dp).clip(RoundedCornerShape(12.dp))
                            .background(if (on) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .border(1.dp, if (on) accentFill(PurplePrimary) else NeutralOverlay(0.12f), RoundedCornerShape(12.dp))
                            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton) {
                                picked = key
                                com.holysteps.app.data.InstallAttribution.setHeardFrom(ctx, key)
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = if (on) onAccent(PurplePrimary) else TextPrimary, fontSize = 13.sp, textAlign = TextAlign.Center) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}
