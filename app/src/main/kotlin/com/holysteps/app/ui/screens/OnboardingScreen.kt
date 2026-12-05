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

private enum class OnboardingStep {
    MODE, WELCOME, PERSONA, GENDER, NAME, LIFE_STAGE, PERIOD_START, CYCLE_DETAILS, CYCLE_GOAL, FAITH, TRADITION, ACTIVITY, GOALS, REMINDER, READY
}

private val PINK = Color(0xFFEC4899)

@Composable
fun OnboardingScreen(viewModel: AppViewModel) {
    var step by remember { mutableStateOf(OnboardingStep.MODE) }
    var bringData by remember { mutableStateOf(false) }
    var contentMode by remember { mutableStateOf<ContentMode?>(null) }
    val faith = (contentMode ?: ContentMode.FAITH).isFaith
    var selectedGender by remember { mutableStateOf<UserGender?>(null) }
    var name by remember { mutableStateOf("") }
    var selectedGoals by remember { mutableStateOf(setOf<String>()) }
    // Everything they came for, in the order picked (several allowed). The first pick decides the opening tab.
    var personas by remember { mutableStateOf<List<Persona>>(emptyList()) }
    val personaCtx = androidx.compose.ui.platform.LocalContext.current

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
    val postMenopause = isFemale && lifeStage == LifeStage.POSTMENOPAUSE
    val flow = remember(isFemale, postMenopause, faith) {
        val cycleSteps = setOf(OnboardingStep.PERIOD_START, OnboardingStep.CYCLE_DETAILS, OnboardingStep.CYCLE_GOAL)
        val faithSteps = setOf(OnboardingStep.FAITH, OnboardingStep.TRADITION)
        OnboardingStep.values().filter {
            when {
                !faith && it in faithSteps -> false   // Wellness: no faith questions at all
                !isFemale -> it !in cycleSteps && it != OnboardingStep.LIFE_STAGE
                postMenopause -> it !in cycleSteps   // no cycle to track — Vitality instead
                else -> true
            }
        }
    }
    fun next() { val i = flow.indexOf(step); if (i in 0 until flow.size - 1) step = flow[i + 1] }
    // Back on the first step returns to the welcome screen (create an account or sign in) instead of leaving the app.
    fun back() { FirstRunGate.previousStep(flow, step)?.let { step = it } ?: viewModel.reopenAccountPrompt(signIn = false) }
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
                if (step != OnboardingStep.MODE) {
                    TextButton(onClick = { back() }) { Text("←", color = TextMuted, fontSize = 20.sp) }
                    val progress = flow.indexOf(step).toFloat() / (flow.size - 1)
                    Box(Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)).background(NeutralOverlay(0.1f))) {
                        Box(Modifier.fillMaxHeight().fillMaxWidth(progress)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(HarmonyRingFaith, HarmonyPeachItalic, HarmonyRingBody))))
                    }
                } else Spacer(Modifier.weight(1f))
                TextButton(onClick = { viewModel.reopenAccountPrompt(signIn = true) }) {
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
                    OnboardingStep.MODE -> ChoiceStep(
                        title = "How would you like\nHolySteps?",
                        subtitle = "Both have the same walking, fitness and wellness tools. You can switch any time in Profile.",
                        options = ContentMode.values().map { Triple(it.emoji, it.label, it.blurb) },
                        selectedIndex = contentMode?.ordinal ?: -1,
                        accent = PurplePrimary,
                        onSelect = { contentMode = ContentMode.values()[it] },
                        onNext = { next() }
                    )
                    OnboardingStep.WELCOME -> WelcomeStep(faith = faith, onNext = { next() })
                    OnboardingStep.PERSONA -> {
                        // UNSET is "not answered", never a choice (it showed as an empty last card).
                        val opts = Persona.values().filter { it != Persona.UNSET && (it != Persona.FAITH || faith) }
                        MultiChoiceStep(
                            title = "What brings you here?",
                            subtitle = "Choose all that apply. We'll open HolySteps at your first choice; everything else is one tap away.",
                            options = opts.map { Triple(it.emoji, it.label, it.blurb) },
                            selected = personas.map { opts.indexOf(it) }.filter { it >= 0 }.toSet(),
                            accent = PurplePrimary,
                            onToggle = { i -> val p = opts[i]; personas = if (p in personas) personas - p else personas + p },
                            onNext = { next() }
                        )
                    }
                    OnboardingStep.GENDER -> GenderStep(
                        faith = faith,
                        selected = selectedGender,
                        onSelect = { selectedGender = it },
                        onNext = { next() }
                    )
                    OnboardingStep.NAME -> NameStep(
                        faith = faith,
                        name = name,
                        gender = selectedGender ?: UserGender.UNSET,
                        onNameChange = { name = it },
                        onNext = { next() }
                    )
                    OnboardingStep.LIFE_STAGE -> LifeStageStep(
                        selected = lifeStage,
                        onSelect = { lifeStage = it },
                        onNext = { next() }
                    )
                    OnboardingStep.PERIOD_START -> PeriodStartStep(
                        selected = lastPeriod,
                        answered = periodAnswered,
                        onSelect = { lastPeriod = it; periodAnswered = true },
                        onNext = { next() }
                    )
                    OnboardingStep.CYCLE_DETAILS -> CycleDetailsStep(
                        cycleLen = cycleLen, periodLen = periodLen, regularity = regularity,
                        onCycleLen = { cycleLen = it }, onPeriodLen = { periodLen = it },
                        onRegularity = { regularity = it },
                        onNext = { next() }
                    )
                    OnboardingStep.CYCLE_GOAL -> ChoiceStep(
                        title = "What matters most\nfor your cycle?",
                        subtitle = "We'll shape your insights and daily tips around this.",
                        options = CycleGoal.values().map { Triple(it.emoji, it.label, "") },
                        selectedIndex = cycleGoal?.ordinal ?: -1,
                        accent = PINK,
                        onSelect = { cycleGoal = CycleGoal.values()[it] },
                        onNext = { next() }
                    )
                    OnboardingStep.FAITH -> ChoiceStep(
                        title = "Where are you\nin your faith walk?",
                        subtitle = "No wrong answers — Faith Chat and devotionals will meet you right here.",
                        options = FaithStage.values().map { Triple(it.emoji, it.label, it.description) },
                        selectedIndex = faithStage?.ordinal ?: -1,
                        accent = PurplePrimary,
                        onSelect = { faithStage = FaithStage.values()[it] },
                        onNext = { next() }
                    )
                    OnboardingStep.TRADITION -> ChoiceStep(
                        title = "Which tradition\nfeels like home?",
                        subtitle = "Your Rosary, Jesus Prayer, or scripture-first content will follow this — change it anytime in Profile.",
                        options = FaithTradition.values().map { Triple(it.emoji, it.label, it.description) },
                        selectedIndex = faithTradition?.ordinal ?: -1,
                        accent = PurplePrimary,
                        onSelect = { faithTradition = FaithTradition.values()[it] },
                        onNext = { next() }
                    )
                    OnboardingStep.ACTIVITY -> ChoiceStep(
                        title = "How active are you\nright now?",
                        subtitle = "This sets your starting step goal. After a week, HolySteps suggests one from your own steps. About 7,000 a day is enough for most of the health benefit.",
                        options = listOf(
                            Triple("🪑", "Getting started", "5,000 steps a day"),
                            Triple("🚶", "Lightly active", "7,000 steps a day"),
                            Triple("🏃", "Active", "10,000 steps a day"),
                            Triple("⚡", "Very active", "12,500 steps a day")
                        ),
                        selectedIndex = listOf(5000, 7000, 10000, 12500).indexOf(stepGoal),
                        accent = GreenPrimary,
                        onSelect = { stepGoal = listOf(5000, 7000, 10000, 12500)[it] },
                        onNext = { next() }
                    )
                    OnboardingStep.GOALS -> GoalsStep(
                        faith = faith,
                        gender = selectedGender ?: UserGender.UNSET,
                        selectedGoals = selectedGoals,
                        onToggle = { g -> selectedGoals = if (g in selectedGoals) selectedGoals - g else selectedGoals + g },
                        onNext = { next() }
                    )
                    OnboardingStep.REMINDER -> ChoiceStep(
                        title = if (faith) "When should we\nnudge you to pray?" else "When should we\nremind you to move?",
                        subtitle = if (faith) "A gentle daily reminder with your verse and streak. People with a reminder are far more likely to build the habit."
                                   else "A gentle daily reminder with your steps and your reflection. People with a reminder are far more likely to build the habit.",
                        options = ReminderTime.values().map { Triple(it.emoji, it.label, "") },
                        selectedIndex = reminder.ordinal,
                        accent = PurplePrimary,
                        onSelect = { reminder = ReminderTime.values()[it] },
                        onNext = { next() }
                    )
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
                        }
                    )
                }
            }
        }
    }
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
private fun WelcomeStep(faith: Boolean, onNext: () -> Unit) {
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
            )).forEach { feature ->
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
            Spacer(Modifier.height(12.dp))
            // A new phone: bring an encrypted backup back with the recovery code instead of starting over.
            TextButton(onClick = { restoring = true }) { Text("New phone? Restore your backup", color = HarmonyAccent, fontSize = 14.sp) }
            // Have a HolySteps account: sign in and bring everything back (optional; the app works fully without one).
            TextButton(onClick = { signingIn = true }) { Text("Have an account? Sign in", color = HarmonyAccent, fontSize = 14.sp) }
            Spacer(Modifier.height(8.dp))
        }
        Button(
            onClick = onNext,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(54.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) {
            Text("Get Started", color = HarmonyOnGold, fontSize = 16.sp, fontWeight = FontWeight.Bold)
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
private fun GenderStep(faith: Boolean, selected: UserGender?, onSelect: (UserGender) -> Unit, onNext: () -> Unit) {
    StepScaffold(
        "Who are you?",
        if (faith) "We'll personalize your devotionals, wellness tracking, and prayer content just for you."
        else "We'll personalize your fitness, wellness tracking and coaching just for you.",
        "Continue", buttonEnabled = selected != null, onButton = onNext
    ) {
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
private fun NameStep(faith: Boolean, name: String, gender: UserGender, onNameChange: (String) -> Unit, onNext: () -> Unit) {
    val salutation = if (gender == UserGender.MALE) "brother" else "sister"
    StepScaffold(
        "What's your name?",
        if (faith) "We'll use it to greet you each day, $salutation." else "We'll use it to greet you each day.",
        if (name.isBlank()) "Skip" else "Continue", onButton = onNext
    ) {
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
private fun PeriodStartStep(selected: String, answered: Boolean, onSelect: (String) -> Unit, onNext: () -> Unit) {
    val ymd = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
    val dayFmt = remember { SimpleDateFormat("EEE", Locale.getDefault()) }
    val monFmt = remember { SimpleDateFormat("MMM", Locale.getDefault()) }
    val days = remember {
        (0 until 45).map { i ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -i) }
            Triple(ymd.format(c.time), c, i)
        }
    }
    StepScaffold(
        "When did your last\nperiod start?",
        "Pick the first day of your most recent period. This powers your phase, predictions, and daily tips.",
        "Continue", buttonEnabled = answered, onButton = onNext
    ) {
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
private fun CycleDetailsStep(
    cycleLen: Int, periodLen: Int, regularity: CycleRegularity,
    onCycleLen: (Int) -> Unit, onPeriodLen: (Int) -> Unit, onRegularity: (CycleRegularity) -> Unit,
    onNext: () -> Unit
) {
    StepScaffold(
        "Tell us about\nyour cycle",
        "Not sure? Keep the defaults — HolySteps learns your real cycle length each time you log a period.",
        "Continue", onButton = onNext
    ) {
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
private fun GoalsStep(faith: Boolean, gender: UserGender, selectedGoals: Set<String>, onToggle: (String) -> Unit, onNext: () -> Unit) {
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
    StepScaffold(
        "What are your goals?",
        "Choose all that matter to you.",
        "Continue", buttonEnabled = selectedGoals.isNotEmpty(), onButton = onNext
    ) {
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
        com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.welcome_shoes, height = 150.dp, rounded = true)
        Spacer(Modifier.height(12.dp))
        val reminderText = if (reminder == ReminderTime.OFF) "off" else reminder.label.substringBefore(" ·").lowercase()
        if (faith) {
            PlanRow("🙏", "Daily prayer", "4 guided moments · reminder $reminderText")
            PlanRow("📖", "Devotional plan", if (gender == UserGender.MALE) "30 days of strength for men" else "30 days of strength for women")
        } else {
            PlanRow("🧘", "Daily mind practice", "4 small moments · reminder $reminderText")
            PlanRow("💭", "Daily reflection", "A fresh thought and a journal prompt every day")
        }
        PlanRow("👣", "Step goal", "%,d steps a day".format(stepGoal))
        if (faith) {
            PlanRow("🛤️", "First Bible Journey", "Road to Emmaus · ${defaultDistanceUnit(Locale.getDefault().country).compactText(11.0)} with Jesus")
            PlanRow(faithStage.emoji, "Faith Chat tuned for you", faithStage.label)
            PlanRow(faithTradition.emoji, "Your tradition", faithTradition.label)
        } else {
            PlanRow("🗺️", "First Walking Journey", "Central Park Grand Loop · ${defaultDistanceUnit(Locale.getDefault().country).compactText(10.0)} of landmarks")
            PlanRow("💬", "Coach chat", "Ask about workouts, sleep, habits and stress any time")
        }
        if (isFemale && lifeStage == LifeStage.POSTMENOPAUSE) {
            PlanRow("🌿", "Vitality plan", "Strength, balance and heart days built for this season — no cycle tracking")
            PlanRow("🎧", "Menopause care", if (faith) "Guided calm for hot flashes and night sweats in the Audio Sanctuary" else "Guided calm for hot flashes and night sweats in the Calm Sessions")
        } else if (isFemale) {
            if (phase != null) PlanRow(phase.emoji, "You're in your ${phase.label} phase",
                "Cycle day $cycleDay · next period in about $daysToNext days")
            else PlanRow("🌸", "Cycle tracking", "Log your period anytime to unlock predictions")
            if (lifeStage == LifeStage.PERIMENOPAUSE) PlanRow("🌗", "Perimenopause support", "Track hot flashes, sleep and changing cycles alongside your plan")
        }
        PlanRow("🧭", "Daily coach", if (faith) "A workout, a word and a moment of calm — tuned to how you feel each day" else "A workout, a reflection and a moment of calm — tuned to how you feel each day")
        Spacer(Modifier.height(10.dp))
        PlansForYouCard(UserProfile(gender = gender, goals = goals, stepGoal = stepGoal, contentMode = contentMode, lifeStage = lifeStage))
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
        Spacer(Modifier.height(10.dp))
        BackupOptIn()
    }
}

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
private fun LifeStageStep(selected: LifeStage?, onSelect: (LifeStage) -> Unit, onNext: () -> Unit) {
    StepScaffold(
        "Which season\nare you in?",
        "Your plan changes with it — and you can update it anytime in Profile.",
        "Continue", buttonEnabled = selected != null, onButton = onNext
    ) {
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
