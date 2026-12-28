package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.PregnantWoman
import androidx.compose.material.icons.outlined.TripOrigin
import androidx.compose.material3.*
import kotlinx.coroutines.launch
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val ALL_SYMPTOMS = listOf(
    "😣 Cramps", "😴 Tired", "🌊 Bloating", "🤕 Headache", "😤 Irritable", "😢 Low mood",
    "😰 Anxious", "🍫 Cravings", "💧 Acne", "🌸 Tender breasts", "🔙 Back pain", "😵 Nausea",
    "🌙 Poor sleep", "✨ Energetic", "😊 Happy", "💗 High libido"
)

// More symptoms, by kind (with the common list above, 70+ in all). Tap "More symptoms" to see them.
private val MORE_SYMPTOMS = linkedMapOf(
    "Pain" to listOf("🦵 Leg aches", "🤕 Migraine", "💢 Joint pain", "🫄 Lower belly pain", "🦴 Hip pain", "🌡️ Ovulation pain"),
    "Mood" to listOf("😐 Mood swings", "😠 Angry", "🥹 Sensitive", "😶 Numb", "😌 Calm", "🤩 Confident", "😟 Worried", "😔 Lonely"),
    "Mind" to listOf("🌫️ Brain fog", "🎯 Focused", "🌀 Can't concentrate", "💭 Forgetful", "🧠 Creative"),
    "Body" to listOf("🌡️ Hot flashes", "🥶 Chills", "💦 Night sweats", "🫀 Racing heart", "😵‍💫 Dizzy", "💧 Water retention", "⚖️ Weight up", "🦶 Swollen feet", "👐 Swollen hands"),
    "Skin & hair" to listOf("🧴 Dry skin", "✨ Glowing skin", "🌋 Breakout", "🔴 Redness", "💇 Oily hair", "🪮 Hair shedding"),
    "Digestion" to listOf("🚽 Constipation", "💩 Diarrhea", "🔥 Heartburn", "🫃 Gas", "🍽️ Big appetite", "🙅 No appetite", "🧂 Salt cravings", "🍬 Sweet cravings"),
    "Sleep & energy" to listOf("😪 Trouble falling asleep", "🌜 Woke up at night", "😴 Slept well", "🔋 Low energy", "⚡ High energy", "🥱 Sleepy all day"),
    "Discharge & sex" to listOf("💧 Light spotting", "🩸 Heavy flow", "🧊 Clots", "🤍 Discharge", "💔 Low libido", "💞 Felt close"),
    "Breasts" to listOf("🌸 Breast swelling", "⚡ Breast pain", "💗 Sensitive nipples"),
    "Other" to listOf("🤧 Cold or flu", "😷 Sore throat", "🤒 Fever", "🏃 Worked out", "🍷 Had alcohol", "✈️ Travel", "💊 Took pain relief")
)

// Extra, opt-in symptom options for people tracking PCOS or endometriosis
// (Profile → Health Profile). Self-reported only — never diagnostic.
private val PCOS_SYMPTOMS = listOf(
    "💇 Hair thinning", "🌾 Extra hair growth", "⚖️ Weight shift",
    "🍬 Sugar cravings", "🔵 Skipped cycle", "💧 Oily skin/cystic acne"
)
private val ENDO_SYMPTOMS = listOf(
    "🔥 Pelvic pain (non-period)", "💥 Pain during intimacy", "🚽 Pain with bowel movements",
    "🩸 Heavy clotting", "🦵 Pain down the leg", "🤢 Period-time GI upset"
)

/** Shared two-per-row tappable symptom chip grid, used for the general list
 *  and for the opt-in PCOS/endometriosis extras. */
@Composable
private fun SymptomChipRows(symptoms: List<String>, selected: Set<String>, phaseColor: Color, onToggle: (String) -> Unit) {
    symptoms.chunked(2).forEach { row ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { symptom ->
                val isSel = symptom in selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isSel) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
                        .border(1.dp, if (isSel) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .clickable { onToggle(symptom) }
                        .padding(vertical = 11.dp, horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text((if (isSel) "✓ " else "") + symptom, color = if (isSel) TextPrimary else TextSecondary, fontSize = 12.sp)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Renders a short list of plan suggestions (move ideas, foods, journal prompts) as
 *  dot-bulleted rows, used throughout the phase-synced plan card. */
@Composable
private fun PlanBulletList(items: List<String>, dotColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { item ->
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = HarmonyAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(item, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
    }
}

/** Days of logging that unlock "your first cycle report". */
private const val FIRST_REPORT_DAYS = 14

/**
 * A small challenge for new trackers: log how you feel for 14 days and your first cycle report is ready. The 30-day
 * summary for a doctor is free for everyone; every phase insight and the 90-day report come with the Cycle plan.
 */
@Composable
private fun FirstCycleReportCard(viewModel: AppViewModel, state: AppState) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val logged = state.symptomHistory.map { it.date }.distinct().size
    val ready = logged >= FIRST_REPORT_DAYS
    val hasPlan = state.user.canUse(Feature.CYCLE_INSIGHTS)
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = HarmonyRingCycle) {
        Text("🌸 YOUR FIRST CYCLE REPORT", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        if (!ready) {
            Text("Log how you feel for $FIRST_REPORT_DAYS days", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("$logged of $FIRST_REPORT_DAYS days logged. When you get there, you can share a summary with your doctor and see which patterns show up in your cycle.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (logged.toFloat() / FIRST_REPORT_DAYS).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = HarmonyGoldButton, trackColor = BgSurface
            )
        } else {
            Text("Your first report is ready", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text("You logged $logged days. Share a summary with your doctor, made on your phone, shared only with the app you pick." +
                (if (hasPlan) "" else " The Women's Wellness plan adds every phase insight and a 90-day report."),
                color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { runCatching { DoctorSummary.share(ctx, state, 30) } },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            ) { Text("Share my cycle summary", color = HarmonyOnGold, fontWeight = FontWeight.Bold) }
            if (!hasPlan) {
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { viewModel.showPaywall(PaywallReason.CYCLE_INSIGHTS) },
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("See every pattern with the Women's Wellness plan") }
            }
        }
    }
}


@Composable
fun CycleScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}) {
    if (state.isPostMenopause()) {
        VitalityScreen(
            viewModel = viewModel, state = state, onNavigate = onNavigate,
            onSymptoms = { viewModel.updateSymptoms(it) }, onPaywall = { viewModel.showPaywall(it) }
        )
        return
    }
    CycleLockGate { CycleScreenBody(viewModel, state, onNavigate) }
}

@Composable
private fun CycleScreenBody(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    val scrollState = rememberScrollState()
    val hasData = state.user.lastPeriodStart.isNotBlank()
    val phaseColor = Color(android.graphics.Color.parseColor(state.cyclePhase.colorHex))
    val selected = state.symptomsToday
    // The period calendar (see PeriodDaysEditor). From "Log period" while she isn't on her period, today comes pre-marked.
    var showEditor by rememberSaveable { mutableStateOf(false) }
    var premarkToday by rememberSaveable { mutableStateOf(false) }
    val lossCtx = androidx.compose.ui.platform.LocalContext.current
    val lossSince by PregnancyLoss.since.collectAsState()
    val lossPaused by PregnancyLoss.paused.collectAsState()
    val onPeriodNow = hasData && state.cyclePhase == CyclePhase.MENSTRUAL
    val seasonSubtitle = when (state.season()) {
        Season.CONCEIVE -> "fertility & support"
        Season.PREGNANT -> "your pregnancy & support"
        Season.POSTPARTUM -> "recovery & new-parent support"
        Season.PERIMENOPAUSE -> "your changing rhythm"
        else -> "your rhythm & season"
    }

    if (showEditor) {
        PeriodDaysEditor(
            state = state, premarkToday = premarkToday,
            onSave = { days, converted, newStarts ->
                viewModel.savePeriodDays(days, converted, newStarts)
                // A period logged after a pregnancy loss brings predictions back, as logging one always did.
                PeriodDays.starts(days, state.legacyPeriodStarts - converted, newStarts).lastOrNull()?.let { PregnancyLoss.periodLogged(lossCtx, it) }
            },
            onClose = { showEditor = false }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().background(BgDark).verticalScroll(scrollState)
    ) {
        if (state.signatureLook) {
            SignatureHeader(com.holysteps.app.R.drawable.prem_bloom, "Women’s Wellness", seasonSubtitle, onNavigate)
        } else {
            com.holysteps.app.ui.components.ScreenPhoto(com.holysteps.app.R.drawable.screen_cycle)
            Box(Modifier.fillMaxWidth().padding(top = 40.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
                Column {
                    Text("Cycle", color = TextPrimary, fontWeight = FontWeight.Light, fontSize = 28.sp)
                    HarmonyItalicAccent(
                        text = seasonSubtitle,
                        fontSize = 19,
                        textAlign = TextAlign.Start
                    )
                }
                // Same search button as Home: opens the app-wide feature search.
                com.holysteps.app.ui.components.HeaderSearchButton(onClick = { onNavigate("search") }, modifier = Modifier.align(Alignment.TopEnd))
            }
        }
        // ── Mode: period, trying to conceive, pregnant, postpartum, perimenopause ─────
        // Same Season and setSeason as Profile › Your season, so both always show the same mode.
        CycleModeChips(state, onPick = { season ->
            viewModel.setSeason(season)
        })
        var tab by rememberSaveable { mutableIntStateOf(0) }
        // Four tabs, each with at most four sections; Mental Health opens from More (its own screen, "mind/women").
        val seasonTabs = when (state.season()) {
            Season.PREGNANT -> listOf("Today", "Plan", "Pregnancy", "More")
            Season.POSTPARTUM -> listOf("Today", "Plan", "Recovery", "More")
            else -> listOf("Today", "Plan", "Insights", "More")
        }
        SubTabs(seasonTabs, tab.coerceIn(0, 3), { tab = it }, accent = HarmonyAccent)
        // Back to the top only when the sub-tab really changes: an effect keyed on the tab alone also ran each time the
        // screen came back (after a workout, a walk or any screen opened from here) and threw away where you were.
        var scrolledTab by rememberSaveable { mutableIntStateOf(tab) }
        LaunchedEffect(tab) { if (tab != scrolledTab) { scrolledTab = tab; scrollState.scrollTo(0) } }
        val coachPlan = rememberCoachPlan(state)
        when (tab.coerceIn(0, 3)) {
        0 -> {
            if (lossSince.isEmpty()) WellnessFocus(state, state.season().name)
            Spacer(Modifier.height(12.dp))
            Spacer(Modifier.height(10.dp))
            if (lossSince.isNotEmpty()) {
                PregnancyLossCard(since = lossSince, paused = lossPaused, faith = state.user.contentMode.isFaith,
                    onResume = { PregnancyLoss.resume(lossCtx) }, onLeave = { PregnancyLoss.clear(lossCtx) })
                Spacer(Modifier.height(12.dp))
            }
            GlassCard(
                modifier = Modifier
                    .padding(horizontal = 20.dp)
                    .fillMaxWidth(),
                // Soft gold; on period days only, a very faint rose (a faded glow keeps its own tone in GlassCard).
                glow = if (onPeriodNow) com.holysteps.app.ui.components.ChartRose.copy(alpha = 0.32f) else HarmonyGoldButton.copy(alpha = 0.45f),
                warm = true
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    if (state.user.cycleGoal == CycleGoal.PREGNANT && state.pregnancyDue.length != 10) {
                        Text("🤰", fontSize = 56.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Pregnancy mode", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Add your due date for week-by-week notes and pregnancy-safe movement. Period predictions stay off.",
                            color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    } else if (state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                        Text("🍼", fontSize = 56.sp)
                        Spacer(Modifier.height(8.dp))
                        Text("Postpartum recovery", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text("Gentle recovery, rest, mood check-ins and new-parent support. Period predictions stay off until you log that they returned.",
                            color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    } else if (!hasData && state.user.cycleGoal != CycleGoal.PREGNANT) {
                        Text("🌸", fontSize = 56.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(if (state.user.cycleGoal == CycleGoal.CONCEIVE) "Set up fertility tracking" else "Let's set up your cycle",
                            color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (state.user.cycleGoal == CycleGoal.CONCEIVE)
                                "Log the first day of your last period to estimate your fertile window and begin recording fertility signs."
                            else "Log the first day of your last period to unlock your phase, predictions, and daily wellness plan.",
                            color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    } else if (state.user.cycleGoal == CycleGoal.PREGNANT && state.pregnancyDue.length == 10) {
                        // Pregnant: no period phases or "next period" here; lead with how far along she is.
                        val daysLeft = SeasonDates.daysBetween(todayString(), state.pregnancyDue)
                        val daysIn = (280 - daysLeft).coerceIn(0, 300)
                        StatRing(
                            progress = (daysIn / 280f).coerceIn(0f, 1f), size = 150.dp, color = HarmonyRingCycle,
                            value = "${daysIn / 7}w ${daysIn % 7}d", label = "of 40 weeks", strokeWidth = 14f
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("Pregnancy", color = HarmonyAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(if (daysLeft >= 0) "Due ${prettyDate(state.pregnancyDue)} · $daysLeft days to go" else "Due ${prettyDate(state.pregnancyDue)} · ${-daysLeft} days past",
                            color = TextSecondary, fontSize = 14.sp)
                    } else {
                        val pred = state.cyclePrediction
                        val onPeriod = state.cyclePhase == CyclePhase.MENSTRUAL
                        val peri = state.isPerimenopause()
                        // Perimenopause: cycles shift, so the screen leads with the life stage, not a confident phase.
                        // On a hormonal method there's no ovulation, so no follicular/ovulation/luteal phase is named (CycleModel).
                        val onHormones = CycleModel.hormonal(state.birthControl)
                        // The phase ring, from her own cycle model: only while predictions run (not paused, postpartum,
                        // after a loss, a long gap or perimenopause) and today still falls inside her usual length.
                        val ring = remember(state.currentCycleDay, state.user.cycleLength, state.user.periodLength, state.cyclePhase,
                            pred, state.user.lastPeriodStart, state.birthControl, peri, lossPaused, state.cycleLongGap, state.predictionsPaused, state.user.cycleGoal) {
                            if (peri || lossPaused || state.cycleLongGap || state.predictionsPaused || state.user.cycleGoal.pausesPredictions) null
                            else {
                                val p = pred?.takeIf { CycleModel.showsOvulation(state.birthControl) }
                                com.holysteps.app.data.Insights.cycleRing(state.currentCycleDay, state.user.cycleLength, state.user.periodLength, state.cyclePhase,
                                    state.user.lastPeriodStart, p?.fertileWindowStart, p?.fertileWindowEnd, p?.ovulationDate, phases = !onHormones)
                            }
                        }
                        if (ring != null) {
                            val phaseWord = when {
                                onHormones && onPeriod -> "of ${ring.length} · bleeding days"
                                onHormones -> "of ${ring.length}"
                                else -> when (state.cyclePhase) {
                                    CyclePhase.MENSTRUAL -> "of ${ring.length} · menstrual"
                                    CyclePhase.FOLLICULAR -> "of ${ring.length} · follicular"
                                    CyclePhase.OVULATION -> "of ${ring.length} · ovulation"
                                    CyclePhase.LUTEAL -> "of ${ring.length} · luteal"
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(contentAlignment = Alignment.Center) {
                                if (state.signatureLook) SignaturePetals()
                                com.holysteps.app.ui.components.CycleTodayRing(ring, phaseWord)
                            }
                            Spacer(Modifier.height(16.dp))
                        } else {
                        StatRing(
                            progress = (state.currentCycleDay.toFloat() / state.user.cycleLength.coerceAtLeast(1)).coerceIn(0f, 1f),
                            size = 150.dp, color = HarmonyRingCycle,
                            // Short enough to fit one line inside the ring; the phase is named just below it.
                            value = "Day ${state.currentCycleDay}",
                            label = if (onPeriod) "period · of ${state.user.cycleLength}" else "of ${state.user.cycleLength}", strokeWidth = 14f
                        )
                        Spacer(Modifier.height(10.dp))
                        }
                        Text(when {
                                peri -> "Perimenopause"
                                onHormones && state.cyclePhase == CyclePhase.MENSTRUAL -> "Bleeding days"
                                onHormones -> "On birth control"
                                else -> "${state.cyclePhase.label} phase"
                            },
                            color = HarmonyAccent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        if (peri) Text("Day ${state.currentCycleDay} since your last period · cycles can shift now, so dates are a rough guide",
                            color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 12.dp))
                        if (state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                            Text("After a birth, periods can take weeks or months to come back, especially while breastfeeding. You can get pregnant before your first period returns.",
                                color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 12.dp))
                        } else if (lossPaused) {
                            Text("Predictions are paused while you heal. Log your period when it returns.",
                                color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 12.dp))
                        } else if (state.cycleLongGap) {
                            Text("Day ${state.currentCycleDay} since your last period", color = TextSecondary, fontSize = 14.sp)
                        } else if (pred != null && !peri) {
                            Text(
                                when {
                                    // An irregular cycle's due date is a rough guess, so it isn't called "late" (Clue lets
                                    // people with irregular cycles hide predictions for the same reason).
                                    pred.daysLate > 0 && CycleModel.irregular(state.user.cycleRegularity, state.user.cycleConditions) ->
                                        "Day ${state.currentCycleDay} since your last period. Log it when it starts"
                                    pred.daysLate == 1 -> "Period is 1 day late. Log it when it starts"
                                    pred.daysLate > 1 -> "Period is ${pred.daysLate} days late. Log it when it starts" +
                                        if (pred.daysLate >= 7) ", or consider a pregnancy test" else ""
                                    pred.daysUntilNextPeriod == 0 -> "Period expected today"
                                    pred.daysUntilNextPeriod == 1 -> "Period expected tomorrow"
                                    else -> "Next period in ${pred.daysUntilNextPeriod} days"
                                },
                                color = TextSecondary, fontSize = 14.sp
                            )
                        }
                    }
                    if (state.user.cycleGoal != CycleGoal.PREGNANT) {
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { premarkToday = hasData && !onPeriodNow; showEditor = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
                    ) { Text(when {
                            state.user.cycleGoal == CycleGoal.POSTPARTUM || lossPaused -> "🌹 Log when your period returns"
                            !hasData -> "🌹 Log my last period"
                            onPeriodNow -> "🌹 Edit period days"
                            else -> "🌹 Log period"
                        }, fontWeight = FontWeight.Bold, color = HarmonyOnGold) }
                    }
                }
            }
            // Saved a moment ago: Undo for 10 seconds puts the period days back exactly as they were.
            val undoUntil by viewModel.periodUndoUntil.collectAsState()
            var undoNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(undoUntil) { while (System.currentTimeMillis() < undoUntil) { kotlinx.coroutines.delay(500); undoNow = System.currentTimeMillis() } ; undoNow = System.currentTimeMillis() }
            if (undoNow < undoUntil) {
                Spacer(Modifier.height(10.dp))
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(SolidSurface).padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("Period days saved", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { viewModel.undoPeriodSave() }) { Text("Undo", color = HarmonyAccent, fontWeight = FontWeight.Bold) }
                }
            }
            // A long gap since the last period: no dates are guessed; log it or pause predictions.
            if (hasData && (state.cycleLongGap || state.predictionsPaused) && !(state.user.cycleGoal == CycleGoal.PREGNANT || state.user.cycleGoal == CycleGoal.POSTPARTUM)) {
                Spacer(Modifier.height(12.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = HarmonyRingCycle) {
                    if (state.predictionsPaused) {
                        Text("Predictions are paused", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("They come back when you log your next period.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { premarkToday = false; showEditor = true }) { Text("Log my period", color = TextPrimary) }
                            TextButton(onClick = { viewModel.setPredictionsPaused(false) }) { Text("Turn predictions back on", color = HarmonyAccent) }
                        }
                    } else {
                        Text("It's been a while", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                        Text("It's been a while. Log your last period, or pause predictions.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                        // Over 90 days since the last period: a gentle nudge to a doctor (ACOG), never an alarm.
                        if (state.currentCycleDay > CycleSigns.LONG_CYCLE_DAYS) Text(CycleSigns.LONG_CYCLE_NOTE, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { premarkToday = false; showEditor = true }, shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                                Text("Log my period", color = HarmonyOnGold, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(onClick = { viewModel.setPredictionsPaused(true) }) { Text("Pause predictions", color = TextPrimary) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            if (state.isPerimenopause()) {
                PeriStageCard(state.periodStarts, onVitality = { viewModel.updateLifeStage(LifeStage.POSTMENOPAUSE) })
                Spacer(Modifier.height(12.dp))
                PerimenopauseFocusCard(faith = state.user.contentMode.isFaith, onOpenBody = { onNavigate("body") })
                Spacer(Modifier.height(12.dp))
            }
            if (state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                PostpartumCard(onOpen = { onNavigate(com.holysteps.app.navigation.Screen.NewParents.route) })
                Spacer(Modifier.height(12.dp))
            }
            if (state.user.cycleGoal == CycleGoal.PREGNANT) {
                PregnancyCard(state, onSetDue = { viewModel.setPregnancyDue(it) })
                Spacer(Modifier.height(8.dp))
                GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth().clickable { onNavigate("preg_tools") }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PregnantWoman, contentDescription = null, tint = GoldText, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pregnancy tools", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text("Kick counter, contraction timer and your appointments", color = TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                NewParentsEntryCard(
                    title = "After the birth",
                    subtitle = "Baby blues or postpartum depression? A private check-in, tips for you and your partner, and free 24/7 help",
                    onOpen = { onNavigate("new_parents") }
                )
                Spacer(Modifier.height(12.dp))
            }
            // ── Flow (during period) ────────────────────────────────────────────
            if (hasData && state.cyclePhase == CyclePhase.MENSTRUAL && !state.user.cycleGoal.pausesPredictions) {
                SectionHeader("Flow today")
                var flowAsk by remember { mutableStateOf<Pair<String, PeriodDays.Fold>?>(null) }
                flowAsk?.let { (f, fold) ->
                    AlertDialog(
                        onDismissRequest = { flowAsk = null }, containerColor = SolidSurface,
                        title = { Text("Is this a new period?", color = TextPrimary) },
                        text = { Text("It's ${fold.gap} days after the period that started ${prettyDate(fold.start)}.", color = TextSecondary) },
                        confirmButton = { TextButton(onClick = { flowAsk = null; viewModel.logFlow(f, newPeriod = true); PregnancyLoss.periodLogged(lossCtx, todayString()) }) {
                            Text("Yes, a new period", color = HarmonyAccent, fontWeight = FontWeight.Bold) } },
                        dismissButton = { TextButton(onClick = { flowAsk = null; viewModel.logFlow(f) }) { Text("No, day ${fold.gap + 1} of that one", color = TextMuted) } }
                    )
                }
                // None, Spotting, Light, Medium, Heavy, Very heavy (PeriodDays.SLIDER_LABELS). "None" takes today's mark off.
                val flows = PeriodDays.SLIDER_LABELS
                val maxIdx = flows.size - 1
                val flowIdx = flows.indexOf(state.periodFlowToday)
                var slide by remember(state.periodFlowToday) { mutableStateOf(if (flowIdx < 0) 2f else flowIdx.toFloat()) }
                val ctxFlow = androidx.compose.ui.platform.LocalContext.current
                PeriodCare.version.collectAsState().value
                val counts = PeriodCare.todayChanges(ctxFlow).groupingBy { it.product }.eachCount()
                GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row {
                            val drops = (slide.toInt() - 1).coerceIn(0, 4)
                            if (drops == 0) Icon(Icons.Filled.WaterDrop, null, tint = Color(0xFFF43F5E).copy(alpha = 0.4f), modifier = Modifier.size(12.dp))
                            else repeat(drops) { Icon(Icons.Filled.WaterDrop, null, tint = Color(0xFFF43F5E), modifier = Modifier.size(18.dp)) }
                        }
                        Spacer(Modifier.width(8.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (flowIdx < 0) "Slide to log your flow" else flows[slide.toInt().coerceIn(0, maxIdx)],
                                color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                            Text("Day ${state.currentCycleDay} of about ${state.user.periodLength}", color = TextMuted, fontSize = 11.sp)
                        }
                    }
                    Slider(
                        value = slide,
                        onValueChange = { slide = it },
                        onValueChangeFinished = {
                            val f = flows[slide.toInt().coerceIn(0, maxIdx)]
                            // Real flow today, a few days after a period started and with a gap before it: ask first.
                            val today = todayString()
                            val fold = if (PeriodDays.isBleeding(PeriodDays.fromLabel(f))) PeriodDays.foldsInto(state.periodDays, state.legacyPeriodStarts,
                                state.confirmedPeriodStarts, PeriodDays.shownLegacy(state.legacyPeriodStarts, state.periodDays, state.confirmedPeriodStarts,
                                    state.user.periodLength, today).keys, today) else null
                            if (fold != null) flowAsk = f to fold else viewModel.logFlow(f)
                        },
                        valueRange = 0f..maxIdx.toFloat(), steps = maxIdx - 1,
                        colors = SliderDefaults.colors(thumbColor = HarmonyGoldEdge, activeTrackColor = Color(0xFFF43F5E), inactiveTrackColor = HarmonyGoldEdge.copy(alpha = 0.22f))
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        flows.forEach { Text(it, color = TextMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f)) }
                    }
                    // Today's flow can always be taken back: Undo for 10 seconds after a change (the same Undo as the calendar).
                    val flowUndoUntil by viewModel.periodUndoUntil.collectAsState()
                    var flowNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
                    LaunchedEffect(flowUndoUntil) { while (System.currentTimeMillis() < flowUndoUntil) { kotlinx.coroutines.delay(500); flowNow = System.currentTimeMillis() }; flowNow = System.currentTimeMillis() }
                    if (flowNow < flowUndoUntil) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Flow saved", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        TextButton(onClick = { viewModel.undoPeriodSave() }) { Text("Undo", color = HarmonyAccent, fontWeight = FontWeight.Bold) }
                    }
                    if (counts.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            counts.entries.sortedBy { PeriodProduct.ALL.indexOf(it.key) }.forEach { (p, n) ->
                                Box(Modifier.clip(RoundedCornerShape(10.dp)).background(BgSurface).padding(horizontal = 10.dp, vertical = 5.dp)) {
                                    Text("${com.holysteps.app.i18n.tr(PeriodProduct.label(p))} · $n× ${com.holysteps.app.i18n.tr(PeriodProduct.verb(p)).lowercase()}", color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                PeriodProductsCard(periodDay = state.currentCycleDay, flowToday = state.periodFlowToday)
            }
            // Pregnancy and postpartum use their dedicated check-ins and safety flows above. Cycle symptom and
            // birth-control cards would be misleading in those seasons, so they are not merely pushed farther down.
            if (state.user.cycleGoal != CycleGoal.PREGNANT && state.user.cycleGoal != CycleGoal.POSTPARTUM) {
            // ── Symptoms ────────────────────────────────────────────────────────
            SectionHeader("How do you feel today?")
            Text(
                if (selected.isEmpty()) "Tap everything that applies — first log of the day earns +5 pts"
                else "${selected.size} logged for today · saved to your history",
                color = if (selected.isEmpty()) TextMuted else GoldText, fontSize = 12.sp,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                if (state.isPerimenopause()) {
                    Text("🌗 Perimenopause", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    SymptomChipRows(PERIMENOPAUSE_SYMPTOMS, selected, phaseColor) { symptom ->
                        viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                    }
                    selected.filter { it in PERIMENOPAUSE_SYMPTOMS }.mapNotNull { menopauseSymptomCare(it, state.user.contentMode.isFaith) }.distinct().forEach { care ->
                        Spacer(Modifier.height(6.dp))
                        Text("💡 $care", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("Everything else", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                }
                SymptomChipRows(ALL_SYMPTOMS, selected, phaseColor) { symptom ->
                    viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                }
                // Picked "Headache": one tap to log it properly, so it joins the headache diary and its patterns.
                if (selected.any { it.contains("Headache") || it.contains("Migraine") } && state.headaches.none { it.date == todayString() }) {
                    Spacer(Modifier.height(8.dp))
                    HeadacheCheckInRow(viewModel, state, inset = false)
                }
                var more by remember { mutableStateOf(false) }
                Text(if (more) "Fewer symptoms ▴" else "More symptoms (${MORE_SYMPTOMS.values.sumOf { it.size }}) ▾", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 8.dp).clip(RoundedCornerShape(8.dp)).clickable { more = !more }.padding(vertical = 4.dp))
                if (more) MORE_SYMPTOMS.forEach { (kind, list) ->
                    Text(kind, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp))
                    SymptomChipRows(list, selected, phaseColor) { symptom ->
                        viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                    }
                }

                if (state.isPerimenopause()) {
                    Text(
                        "Cycle predictions are less certain while periods are changing. Once you've gone 12 months without a period, switch your life stage in Profile to get the Vitality plan.",
                        color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp,
                        modifier = Modifier.clickable { onNavigate("profile") }
                    )
                }

                val conditions = state.user.cycleConditions
                if (GynCondition.PCOS in conditions) {
                    Spacer(Modifier.height(10.dp))
                    Text("🔄 PCOS-related", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    SymptomChipRows(PCOS_SYMPTOMS, selected, phaseColor) { symptom ->
                        viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                    }
                }
                if (GynCondition.ENDOMETRIOSIS in conditions) {
                    Spacer(Modifier.height(10.dp))
                    Text("🎗️ Endometriosis-related", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    SymptomChipRows(ENDO_SYMPTOMS, selected, phaseColor) { symptom ->
                        viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                    }
                }
                HealthProfile.SYMPTOMS.filterKeys { it in conditions }.forEach { (cond, list) ->
                    Spacer(Modifier.height(10.dp))
                    Text("${cond.emoji} ${cond.label}", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    SymptomChipRows(list, selected, phaseColor) { symptom ->
                        viewModel.updateSymptoms(if (symptom in selected) selected - symptom else selected + symptom)
                    }
                }
                if (conditions.isEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Living with PCOS, endometriosis, PMDD, thyroid or another condition? Personalize your tracker in Profile → Wellness Profile.",
                        color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp,
                        modifier = Modifier.clickable { onNavigate("profile") }
                    )
                }
            }

            // Instant relief for what was just logged
            val reliefFor = selected.filter { symptomRelief(it) != null }
            if (reliefFor.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                GlassCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(),
                    glow = HarmonyRingCycle
                ) {
                    Text("💗 Care for today", color = HarmonyAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    reliefFor.forEach { s ->
                        val tip = symptomRelief(s)!!
                        Spacer(Modifier.height(10.dp))
                        Text(s, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text(tip, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
                    }
                }
            }

            // ── The rest of today, behind one entry: about you, headaches, your health profile, birth control ──
            Spacer(Modifier.height(12.dp))
            var moreToday by rememberSaveable { mutableStateOf(false) }
            MoreEntry(
                title = if (moreToday) "Show less" else "More for today",
                sub = "About you, headaches, your wellness profile and birth control",
                open = moreToday,
            ) { moreToday = !moreToday }
            if (moreToday) {
                Spacer(Modifier.height(12.dp))
                AboutYouCard(state, onNavigate)
                Spacer(Modifier.height(12.dp))
                HeadacheEntryCard(state, onNavigate)
                Spacer(Modifier.height(12.dp))
                HealthProfileCareCard(state.user.cycleConditions)
                // ── Birth control ───────────────────────────────────────────────────
                if (!state.user.cycleGoal.pausesPredictions && state.user.cycleGoal != CycleGoal.CONCEIVE) {
                    BirthControlCard(); BirthControlCycleNote(state.birthControl)
                }
            }
            }

            Spacer(Modifier.height(8.dp))
        }
        1 -> {
            Spacer(Modifier.height(16.dp))
            if (state.user.cycleGoal == CycleGoal.PREGNANT || state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                PerinatalPlanTab(state.user.cycleGoal, state.user.contentMode.isFaith, onNavigate)
            } else {
            // ── Cycle-synced plan ───────────────────────────────────────────────
            val plan = phasePlan(state.cyclePhase)
            var planTab by remember { mutableStateOf(0) }
            SectionHeader(if (CycleModel.hormonal(state.birthControl) && state.cyclePhase != CyclePhase.MENSTRUAL) "Your plan for today" else "Your ${state.cyclePhase.label} plan")
            GlassCard(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().animateContentSize(),
                glow = HarmonyRingCycle
            ) {
                Text(plan.whyFeel, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Move", "Nourish", "Mind").forEachIndexed { i, label ->
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (planTab == i) HarmonyGoldButton.copy(alpha = 0.25f) else NeutralOverlay(0.04f))
                                .border(1.dp, if (planTab == i) HarmonyGoldEdge else Color.Transparent, RoundedCornerShape(10.dp))
                                .clickable { planTab = i }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) { Text(label, color = if (planTab == i) HarmonyAccent else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                    }
                }
                Spacer(Modifier.height(12.dp))
                when (planTab) {
                    0 -> {
                        Text(plan.move, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        PlanBulletList(plan.moveIdeas, phaseColor)
                        Spacer(Modifier.height(12.dp))
                        // The same target as Home and the step goal: the phase, today's check-in, the ring or watch, the Sabbath.
                        val target = state.todayStepTarget()
                        Text(if (target == 0) (if (!state.isSabbathToday() && state.bodyAdjust().rest) "Body & energy rest day: no step goal today" else if (!state.isSabbathToday() && state.pacingMode) "Pacing rest day: no step goal today" else if (state.user.contentMode.isFaith) "Sabbath rest: no step goal today" else "Rest day: no step goal today") else "Suggested steps today: %,d".format(target),
                            color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        Text("Start a walk →", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.clickable { onNavigate("walk_session") })
                    }
                    1 -> {
                        Text(plan.nourish, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Text("Eat more", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        PlanBulletList(plan.eatMore, phaseColor)
                        if (plan.limitFoods.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            Text("Ease up on", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            PlanBulletList(plan.limitFoods, TextMuted)
                        }
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(NeutralOverlay(0.05f)).padding(10.dp)
                        ) {
                            Text("🍽️ Try: ${plan.mealIdea}", color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                    else -> {
                        Text(plan.mind, color = TextPrimary, fontSize = 14.sp, lineHeight = 21.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(10.dp))
                        Text("Reflect on", color = HarmonyAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        PlanBulletList(plan.journalPrompts, phaseColor)
                        Spacer(Modifier.height(12.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(NeutralOverlay(0.05f)).padding(10.dp)
                        ) {
                            Text("💡 ${plan.mindsetTip}", color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))


            // ── This week: a word, the ring or watch next to the rhythm, today's devotional ──
            SectionHeader("This week")
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ComfortCard(ComfortWords.word(ComfortWords.forCycle(state, state.wearForInsights()), todayEpochDay()), state.user.contentMode.isFaith)
                BodyTodayCard(state, onUnlock = { viewModel.showPaywall(PaywallReason.WEARABLE_INSIGHTS) })
                if (state.user.contentMode.isFaith) {
                    PhaseDevotionalRow(
                        coachPlan,
                        if (state.hasCycleData()) "Today's devotional for your ${state.cyclePhase.label.lowercase()} week" else "Today's devotional",
                        onOpen = { onNavigate("coach") }
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            }
        }
        2 -> {
            Spacer(Modifier.height(16.dp))
            if (state.user.cycleGoal == CycleGoal.PREGNANT || state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                PerinatalFocusTab(viewModel, state, onNavigate)
            } else {
            // ── Predictions ─────────────────────────────────────────────────────
            val pred = state.cyclePrediction
            if (hasData && pred != null && !state.user.cycleGoal.pausesPredictions) {
                SectionHeader("Predictions")
                val ttc = state.user.cycleGoal == CycleGoal.CONCEIVE
                // A hormonal method: no ovulation date or fertile window, and a kind word on why (CycleModel).
                val showOv = CycleModel.showsOvulation(state.birthControl)
                Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    val range = remember(state.periodStarts, pred, state.user.cycleRegularity, state.user.cycleConditions, state.user.lifeStage) {
                        PredictionRange.forNext(state.periodStarts, pred.nextPeriodDate, CycleModel.irregular(state.user.cycleRegularity, state.user.cycleConditions),
                            state.user.lifeStage == LifeStage.PERIMENOPAUSE, pred.source.takeIf { it.confirms }, pred.lutealDays)
                    }
                    // As on iPhone: a small gold icon and label, the date, and the likely days under it.
                    PredCard(androidx.compose.material.icons.Icons.Filled.WaterDrop, CycleModel.bleedLabel(state.birthControl), prettyDate(pred.nextPeriodDate),
                        range?.let { com.holysteps.app.i18n.I18n.tr("Likely {0}").replace("{0}", dayRange(it.earliest, it.latest)) }, Modifier.weight(1f))
                    if (showOv) PredCard(androidx.compose.material.icons.Icons.Outlined.TripOrigin, "Ovulation", prettyDate(pred.ovulationDate),
                        com.holysteps.app.i18n.I18n.tr("Fertile {0}").replace("{0}", dayRange(pred.fertileWindowStart, pred.fertileWindowEnd)), Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                PredictionRangeCard(state, pred.nextPeriodDate)
                BirthControlCycleNote(state.birthControl)
                if (showOv) GlassCard(
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                    glow = if (ttc) HarmonyRingBody else HarmonyRingCycle
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🌿", fontSize = 22.sp)
                        Spacer(Modifier.width(12.dp))
                        // HolySteps never marks days as safe or "careful" for avoiding pregnancy: that is a contraceptive
                        // claim the FDA regulates as a medical device (Natural Cycles, Clue Birth Control). Estimate only.
                        Column(Modifier.weight(1f)) {
                            Text("Fertile window (estimate)", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text("${prettyDate(pred.fertileWindowStart)} – ${prettyDate(pred.fertileWindowEnd)}", color = TextSecondary, fontSize = 13.sp)
                            if (ttc) Text("Your most fertile days are the 2 days before ovulation and ovulation day itself.",
                                color = HarmonyRingBody.readable(), fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    (if (state.user.cycleRegularity == CycleRegularity.IRREGULAR) "Your cycle varies, so treat dates as rough estimates. " else "") +
                        "Estimates get better each time you log a period. Not a method of birth control.",
                    color = TextSubtle, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 24.dp), lineHeight = 14.sp
                )
                Spacer(Modifier.height(8.dp))
            }

            // ── Your cycle history: charts once two periods are logged, a welcoming line before that ──
            CycleHistorySection(state, onLog = { premarkToday = hasData && !onPeriodNow; showEditor = true })

            var moreInsights by rememberSaveable { mutableStateOf(state.user.cycleGoal == CycleGoal.CONCEIVE) }
            MoreEntry(
                title = if (moreInsights) "Show less" else "Signs, history and cycle facts",
                sub = "Fertility signs, your period history, what's normal, and cycle facts",
                open = moreInsights,
            ) { moreInsights = !moreInsights }
            Spacer(Modifier.height(12.dp))
            if (moreInsights && hasData && pred != null && pred.ovulationDate.length == 10) {
                if (CycleModel.showsOvulation(state.birthControl)) {
                    FertilityCard(state, pred.ovulationDate, onToggleLh = { viewModel.toggleLhPositive() })
                    Spacer(Modifier.height(12.dp))
                }
                SignsCard(state, onLog = { viewModel.logCycleSign(it) })
                Spacer(Modifier.height(12.dp))
                NormalCard(state)
                PeriodHistoryCard(state, onRemove = { viewModel.removePeriodStart(it) }, onEdit = { premarkToday = false; showEditor = true })
                Spacer(Modifier.height(12.dp))
            }
            if (moreInsights) {
                CycleFactsCard()
                Spacer(Modifier.height(12.dp))
            }
            // ── Cycle calendar strip ────────────────────────────────────────────
            if (hasData) {
                SectionHeader("Your cycle map")
                CycleStrip(state)
                Spacer(Modifier.height(8.dp))
            }
            // ── First Cycle Report: a goal for the first two weeks of logging ──────────
            FirstCycleReportCard(viewModel, state)
            Spacer(Modifier.height(16.dp))
            // ── Pattern insights ────────────────────────────────────────────────
            SectionHeader("Your patterns 📊")
            if (state.user.canUse(Feature.CYCLE_INSIGHTS))
                CheckInComparison(state, ALL_SYMPTOMS + MORE_SYMPTOMS.values.flatten() + PERIMENOPAUSE_SYMPTOMS)
            val insights = remember(state.symptomHistory, state.user.cycleConditions) {
                buildInsights(state.symptomHistory, state.user.cycleConditions, state.user.periodLength)
            }
            GlassCard(
                modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
                glow = HarmonyRingCycle
            ) {
                Text("${state.symptomHistory.size} days logged", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                if (insights.isEmpty()) {
                    Text("Log how you feel for a few days and HolySteps will show which symptoms show up in which part of your cycle — so you can plan ahead.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                } else {
                    val visible = if (state.user.canUse(Feature.CYCLE_INSIGHTS)) insights else insights.take(1)
                    visible.forEach { line ->
                        Row(Modifier.padding(vertical = 4.dp)) {
                            Text("•", color = HarmonyAccent, fontSize = 14.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(line, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
                        }
                    }
                    if (!state.user.canUse(Feature.CYCLE_INSIGHTS) && insights.size > 1) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                .background(HarmonyGoldButton.copy(alpha = 0.18f))
                                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.4f), RoundedCornerShape(10.dp))
                                .clickable { viewModel.showPaywall(PaywallReason.CYCLE_INSIGHTS) }
                                .padding(12.dp)
                        ) {
                            Text("👑 ${insights.size - 1} more insight${if (insights.size == 2) "" else "s"} with Premium →",
                                color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            // ── Recent history ──────────────────────────────────────────────────
            if (state.symptomHistory.isNotEmpty()) {
                // Part of "Your patterns" (no section of its own).
                Spacer(Modifier.height(12.dp))
                Text("Recent logs", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 20.dp))
                Column(Modifier.padding(horizontal = 20.dp)) {
                    state.symptomHistory.sortedByDescending { it.date }.take(7).forEach { log ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(10.dp)).background(BgSurface).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.width(64.dp)) {
                                Text(prettyDate(log.date), color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text("Day ${log.cycleDay}", color = TextMuted, fontSize = 11.sp)
                            }
                            Text(log.symptoms.joinToString("  "), color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            }
        }
        else -> {
            if (state.user.cycleGoal == CycleGoal.CONCEIVE || state.user.cycleGoal == CycleGoal.PREGNANT || state.user.cycleGoal == CycleGoal.POSTPARTUM) {
                SeasonMoreTab(viewModel, state, onNavigate)
            } else {
            // Progressive disclosure (same rules as iOS): a few tools appear as she uses the app, the rest sit behind
            // "N more tools" so the first visit isn't a wall of cards.
            val engCtx = androidx.compose.ui.platform.LocalContext.current
            var showAllTools by rememberSaveable { mutableStateOf(false) }
            val periodCount = state.periodStarts.size
            val moodCount = remember(engCtx) { CycleLog.moods(engCtx).size }
            val severityCondition = state.user.cycleConditions.any { it == GynCondition.PCOS || it == GynCondition.ENDOMETRIOSIS || it == GynCondition.PMDD }
            val showSeverity = showAllTools || severityCondition || periodCount >= 3
            val showPartner = showAllTools || periodCount >= 7
            val showCircles = showAllTools || moodCount >= 5
            val showSkin = showAllTools || periodCount >= 10
            val hiddenToolCount = listOf(showSeverity, showPartner, showCircles, showSkin).count { !it }
            Spacer(Modifier.height(16.dp))
            // ── More, in three clear groups: your cycle, your body, and support ──
            ToolSection("Your cycle", listOf(
                *(if (showSkin) arrayOf(ToolItem(Icons.Default.Face, Color(0xFFF9A8D4), "Skin Journal", "A private photo a day, matched to your cycle") { onNavigate("skin_journal") }) else emptyArray()),
                ToolItem(Icons.Default.Psychology, Color(0xFFF472B6), "Headaches", "See if they line up with your period") { onNavigate("cycle_headaches") },
                *(if (showSeverity)
                    arrayOf(ToolItem(Icons.Default.MonitorHeart, PinkCycle, "Symptom severity", "Rate pain and mood daily, and compare the week before your period") { onNavigate("symptom_severity") }) else emptyArray()),
                ToolItem(Icons.Default.Favorite, PinkCycle, "Mood and tests", "A daily mood scale and a pregnancy-test log") { onNavigate("cycle_log") },
                ToolItem(Icons.Default.Checklist, Color(0xFFF9A8D4), "Medicines & supplements", "Reminders for pills, vitamins and supplements") { onNavigate("health_helper") }
            ))
            Spacer(Modifier.height(14.dp))
            ToolSection("Body and health", listOf(
                ToolItem(Icons.Default.HealthAndSafety, PinkCycle, "Checkups & self-checks", "Screenings and vaccines for your age", null) { onNavigate("women_care") },
                ToolItem(Icons.Default.Favorite, HarmonyRingCycle, "Blood pressure", "Log, trends, reminders and warning signs") { onNavigate("blood_pressure") },
                ToolItem(Icons.Default.MonitorHeart, PinkCycle, "Know your numbers", "Blood pressure, weight and check-ups") { onNavigate("numbers") },
                ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Water, protein and real food") { onNavigate("food_water") },
                ToolItem(Icons.Default.Checklist, PurplePrimary, "Habits", "Drinks, caffeine, screens and smoking") { onNavigate("habits") }
            ))
            Spacer(Modifier.height(14.dp))
            ToolSection("Support", listOf(
                ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Mental health", "Sessions, talks and Bible stories for what you're carrying") { onNavigate("mind/women") },
                *(if (showPartner) arrayOf(ToolItem(Icons.Default.Favorite, Color(0xFFF472B6), "Partner Coaching", "Daily tips for your partner, no raw data",
                    null, locked = if (state.user.canUse(Feature.PARTNER_COACHING)) null else Feature.PARTNER_COACHING.lockLabel(), lockedFor = Feature.PARTNER_COACHING) { onNavigate("partner_coaching") }) else emptyArray()),
                *(if (showCircles) arrayOf(ToolItem(Icons.Default.Groups, PinkCycle, "Cycle Circles", "A small, moderated support group") { onNavigate("cycle_circles") }) else emptyArray()),
                ToolItem(Icons.Default.SelfImprovement, Color(0xFFA78BFA), "Mind tracks", "Carrying everything, comparison, becoming a mom, saying no") { onNavigate("mind_tracks") }
            ))
            if (hiddenToolCount > 0) {
                Spacer(Modifier.height(12.dp))
                Text("$hiddenToolCount more tools", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(NeutralOverlay(0.06f)).clickable { showAllTools = true }.padding(vertical = 12.dp),
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
            Spacer(Modifier.height(20.dp))
            // ── New parents, sharing with your partner, pregnancy loss: behind one entry; privacy stays in view ──
            var moreSupport by rememberSaveable { mutableStateOf(false) }
            MoreEntry(
                title = if (moreSupport) "Show less" else "New parents, sharing and loss",
                sub = "After a birth, sharing with your partner, and support after a pregnancy loss",
                open = moreSupport,
            ) { moreSupport = !moreSupport }
            Spacer(Modifier.height(16.dp))
            if (moreSupport) {
            if (!state.user.cycleGoal.pausesPredictions) {
                NewParentsEntryCard(
                    title = "Had a baby this year?",
                    subtitle = "Postpartum depression and anxiety: a private check-in, tips, and help for you and your partner",
                    onOpen = { onNavigate("new_parents") }
                )
                Spacer(Modifier.height(16.dp))
            }
            Spacer(Modifier.height(16.dp))
            InsightBubble(
                text = "Your cycle is a vital sign. Tracking it helps you understand your energy, mood and health — and gives your doctor useful information.",
                accentColor = phaseColor
            )
            Spacer(Modifier.height(16.dp))
            if (!state.user.cycleGoal.pausesPredictions) SharePartnerCycleCard(state)
            if (lossSince.isEmpty()) {
                PregnancyLossEntry(onStart = { date ->
                    PregnancyLoss.start(lossCtx, date)
                    viewModel.endPregnancyAfterLoss()
                })
                Spacer(Modifier.height(12.dp))
            }
            }
            CyclePrivacyCard(viewModel, state, onNavigate)
            }
        }
        }
        Spacer(Modifier.height(100.dp))
    }
}

/** A plan for the selected perinatal season. Pregnancy and postpartum never fall back to a menstrual-phase plan. */
@Composable
private fun PerinatalPlanTab(goal: CycleGoal, faith: Boolean, onNavigate: (String) -> Unit) {
    val pregnant = goal == CycleGoal.PREGNANT
    val title = if (pregnant) "Your pregnancy plan" else "Your postpartum recovery plan"
    val intro = if (pregnant)
        "Built around pregnancy-safe movement, steady nourishment and support — not period phases."
    else "Built around healing, protected rest and mood support — not period predictions."
    val sections = if (pregnant) listOf(
        Triple("🤰 Move", "Choose gentle movement your prenatal clinician has cleared.", "Walking, mobility and light strength can be enough. Stop and get medical advice for pain, bleeding, dizziness, fluid leakage, chest pain or trouble breathing."),
        Triple("🥗 Nourish", "Follow your prenatal clinician's vitamin and food-safety advice.", "Keep water and simple balanced meals within reach. Use Food & water for practical reminders, not calorie pressure."),
        Triple("🧠 Mind", "Notice stress, mood and sleep without judging the day.", "Ask for practical help early. Persistent anxiety, low mood or frightening thoughts deserve prompt professional support."),
    ) else listOf(
        Triple("🌿 Recover", "Healing comes before a streak or workout target.", "Start with rest, breathing and short walks when comfortable. Follow your clinician's advice before returning to harder exercise."),
        Triple("🥗 Refill", "Regular food and water matter when sleep is broken.", "Put easy meals, water and medicines where support people can help you keep up with them."),
        Triple("🧠 Check in", "Your mood and sense of safety are part of recovery.", "Use the private new-parent check-in. If you might harm yourself or the baby, call emergency help now and tell someone you trust."),
    )
    SectionHeader(title)
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), glow = HarmonyRingCycle) {
        Text(intro, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        sections.forEach { (label, lead, detail) ->
            Spacer(Modifier.height(14.dp))
            Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(lead, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(detail, color = TextSecondary, fontSize = 12.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(14.dp))
        Button(
            onClick = { onNavigate(if (pregnant) "preg_tools" else "new_parents") },
            modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text(if (pregnant) "Open pregnancy tools" else "Open new-parent support", fontWeight = FontWeight.Bold) }
        if (faith) Text("Your devotional and prayer tools stay available without changing this wellness guidance.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 10.dp))
    }
    Text("General wellness education only. Your obstetric, midwifery or postpartum care team should guide medical decisions.",
        color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 10.dp))
}

/** The third tab follows the selected season instead of leaking cycle-history cards into pregnancy or postpartum. */
@Composable
private fun PerinatalFocusTab(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    if (state.user.cycleGoal == CycleGoal.PREGNANT) {
        SectionHeader("Your pregnancy")
        PregnancyCard(state, onSetDue = { viewModel.setPregnancyDue(it) })
        Spacer(Modifier.height(12.dp))
        ToolSection("This season", listOf(
            ToolItem(Icons.Outlined.PregnantWoman, PinkCycle, "Pregnancy tools", "Kick counter, contraction timer and appointments") { onNavigate("preg_tools") },
            ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Hydration and simple meal reminders") { onNavigate("food_water") },
            ToolItem(Icons.Default.Checklist, Color(0xFFF9A8D4), "Medicines & supplements", "Keep prenatal vitamins and medicines on schedule") { onNavigate("health_helper") },
            ToolItem(Icons.Default.SelfImprovement, Color(0xFFA78BFA), "Mental health", "Support for worry, change and asking for help") { onNavigate("mind/women") },
        ))
        Spacer(Modifier.height(12.dp))
        NewParentsEntryCard("Prepare for after the birth", "Set up support, night shifts and a private postpartum check-in before you need them") { onNavigate("new_parents") }
    } else {
        SectionHeader("Your recovery")
        PostpartumCard(onOpen = { onNavigate("new_parents") })
        Spacer(Modifier.height(12.dp))
        ToolSection("New-parent support", listOf(
            ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Private check-in", "Mood, anxiety, safety and practical next steps") { onNavigate("new_parents") },
            ToolItem(Icons.Default.ChildCare, Color(0xFF38BDF8), "Baby log", "Feeds, sleep, diapers and growth") { onNavigate("baby") },
            ToolItem(Icons.Default.Groups, PinkCycle, "Help list", "Turn offers of help into meals, chores and rest") { onNavigate("np_helpers") },
            ToolItem(Icons.Default.Bedtime, Color(0xFF818CF8), "Night shifts", "Plan protected sleep with a partner or helper") { onNavigate("np_nights") },
        ))
    }
}

/** Season-specific tool shelves. These deliberately omit period-only tools in pregnancy/postpartum and omit baby tools
 * while trying to conceive, so changing the season changes the actual product experience. */
@Composable
private fun SeasonMoreTab(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    Spacer(Modifier.height(16.dp))
    when (state.user.cycleGoal) {
        CycleGoal.CONCEIVE -> {
            ToolSection("Trying to conceive", listOf(
                ToolItem(Icons.Default.Favorite, PinkCycle, "Mood and tests", "Pregnancy-test and mood log") { onNavigate("cycle_log") },
                ToolItem(Icons.Default.MonitorHeart, PinkCycle, "Fertility signs", "Temperature, mucus and ovulation-test patterns") { onNavigate("cycle") },
                ToolItem(Icons.Default.Checklist, Color(0xFFF9A8D4), "Medicines & supplements", "Reminders for prenatal vitamins and medicines") { onNavigate("health_helper") },
                ToolItem(Icons.Default.HealthAndSafety, PinkCycle, "Preconception checkups", "Screenings, vaccines and questions for your clinician") { onNavigate("women_care") },
            ))
            Spacer(Modifier.height(14.dp))
            ToolSection("Body and support", listOf(
                ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Hydration, protein and regular meals") { onNavigate("food_water") },
                ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Mental health", "Support for waiting, worry and disappointment") { onNavigate("mind/women") },
                ToolItem(Icons.Default.Favorite, Color(0xFFF472B6), "Partner Coaching", "Share useful context without raw private data",
                    locked = if (state.user.canUse(Feature.PARTNER_COACHING)) null else Feature.PARTNER_COACHING.lockLabel(),
                    lockedFor = Feature.PARTNER_COACHING) { onNavigate("partner_coaching") },
                ToolItem(Icons.Default.Bloodtype, HarmonyRingCycle, "Blood pressure", "Log readings, trends and warning signs") { onNavigate("blood_pressure") },
            ))
        }
        CycleGoal.PREGNANT -> {
            ToolSection("Pregnancy", listOf(
                ToolItem(Icons.Outlined.PregnantWoman, PinkCycle, "Pregnancy tools", "Kick counter, contraction timer and appointments") { onNavigate("preg_tools") },
                ToolItem(Icons.Default.Checklist, Color(0xFFF9A8D4), "Medicines & supplements", "Prenatal vitamin and medicine reminders") { onNavigate("health_helper") },
                ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Hydration and regular meal support") { onNavigate("food_water") },
                ToolItem(Icons.Default.HealthAndSafety, PinkCycle, "Checkups", "Age-aware preventive care alongside prenatal care") { onNavigate("women_care") },
            ))
            Spacer(Modifier.height(14.dp))
            ToolSection("Prepare and feel supported", listOf(
                ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Mental health", "Support for worry, sleep and big changes") { onNavigate("mind/women") },
                ToolItem(Icons.Default.Groups, PinkCycle, "New-parent support", "Prepare help, nights and postpartum check-ins") { onNavigate("new_parents") },
                ToolItem(Icons.Default.Bedtime, Color(0xFF818CF8), "Plan night shifts", "Agree how protected sleep will work") { onNavigate("np_nights") },
                ToolItem(Icons.Default.ChildCare, Color(0xFF38BDF8), "Baby log", "Ready for feeds, sleep and diapers after birth") { onNavigate("baby") },
            ))
        }
        CycleGoal.POSTPARTUM -> {
            ToolSection("Recovery and support", listOf(
                ToolItem(Icons.Default.Psychology, Color(0xFFA78BFA), "Private check-in", "Mood, anxiety, safety and practical next steps") { onNavigate("new_parents") },
                ToolItem(Icons.Default.Groups, PinkCycle, "Help list", "Meals, chores and protected rest") { onNavigate("np_helpers") },
                ToolItem(Icons.Default.Bedtime, Color(0xFF818CF8), "Night shifts", "Share overnight care so both adults sleep") { onNavigate("np_nights") },
                ToolItem(Icons.Default.SelfImprovement, HarmonyRingMind, "Five minutes for you", "Short one-handed sessions, even mid-feed") { onNavigate("np_sessions") },
            ))
            Spacer(Modifier.height(14.dp))
            ToolSection("Baby and body", listOf(
                ToolItem(Icons.Default.ChildCare, Color(0xFF38BDF8), "Baby log", "Feeds, sleep, diapers and growth") { onNavigate("baby") },
                ToolItem(Icons.Default.Thermostat, Color(0xFFF97316), "Temperature log", "A private log, with when to call the doctor") { onNavigate("temperature") },
                ToolItem(Icons.Default.Restaurant, GreenPrimary, "Food & water", "Hydration and regular meals during recovery") { onNavigate("food_water") },
                ToolItem(Icons.Default.Checklist, Color(0xFFF9A8D4), "Medicines & supplements", "Keep recovery medicines and vitamins on schedule") { onNavigate("health_helper") },
            ))
        }
        else -> Unit
    }
    Spacer(Modifier.height(16.dp))
    CyclePrivacyCard(viewModel, state, onNavigate)
}

/**
 * Where cycle data lives, in plain words, with export and delete. Each line matches what the app does: records stay in
 * this phone's storage (left out of Android backups and transfers), Partner Coaching shares only what's listed, and the
 * AI-written reflection uses the phase name only while AI features are on.
 */
@Composable
private fun CyclePrivacyCard(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var confirmDelete by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text(when (state.user.cycleGoal) {
            CycleGoal.PREGNANT -> "🔒 Where your pregnancy data lives"
            CycleGoal.POSTPARTUM -> "🔒 Where your postpartum data lives"
            else -> "🔒 Where your cycle data lives"
        }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(8.dp))
        // Says exactly what the backup does with cycle records right now (Backup.cyclePrivacyLine, Backup.snapshot).
        val backupOn = Backup.status.collectAsState().value.on
        val (whereTitle, whereBody) = remember(backupOn) { Backup.cyclePrivacyLine(Backup.cloudOn(context), Recovery.escrowOn(context)) }
        PrivacyLine("📱", whereTitle, whereBody)
        PrivacyLine("🤝", "Shared only if you choose", "Partner Coaching sends your partner a daily tip and your phase name. With predictions turned on, it also sends days until your period, your pregnancy week, or, only while you're trying to conceive, your fertile days. It never sends your dates or which symptoms you logged. Cycle Circle posts are seen by your circle.")
        PrivacyLine("💬", "Smart features", if (state.aiFeaturesOn) "Smart features are on, so the daily reflection, coach note and chats get your phase and cycle day (like\u201cLuteal phase, day 22\u201d), never your dates or symptoms. Turn smart features off in Profile to stop it." else "Smart features are off, so nothing about your cycle is sent to the service.")
        Spacer(Modifier.height(8.dp))
        var lockOn by remember { mutableStateOf(CycleLock.enabled(context)) }
        var discreet by remember { mutableStateOf(CycleLock.discreetIcon(context)) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Lock the Cycle tab", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text(if (CycleLock.deviceSecure(context)) "Asks for your fingerprint, face or screen lock, and hides this screen from screenshots." else "Set a screen lock on your phone first (Settings, Security) so there is something to ask for.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(checked = lockOn, onCheckedChange = { want -> if (!want || CycleLock.deviceSecure(context)) { CycleLock.setEnabled(context, want); lockOn = want } })
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Discreet home-screen icon", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Shows HolySteps as a plain \"Notepad\" app on your home screen. It can take a few seconds to change, and you may need to add the new icon to your home screen again. Notifications and Settings still say HolySteps.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(checked = discreet, onCheckedChange = { want -> CycleLock.setDiscreetIcon(context, want); discreet = want })
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                scope.launch {
                    val json = viewModel.cycleDataExport()
                    val ok = runCatching {
                        val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
                        val f = java.io.File(dir, "holysteps-cycle-data-${todayString()}.json").apply { writeText(json) }
                        val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                        context.startActivity(android.content.Intent.createChooser(
                            android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/json")
                                .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                            com.holysteps.app.i18n.tr("Save or send your cycle data")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }.isSuccess
                    status = if (ok) null else "Couldn't open sharing on this phone."
                }
            }) { Text("Download my data", fontSize = 13.sp) }
            OutlinedButton(onClick = {
                val ok = runCatching {
                    val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
                    val f = java.io.File(dir, "holysteps-cycle-${todayString()}.csv").apply { writeText(com.holysteps.app.data.CycleExport.csv(state, context)) }
                    val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
                    context.startActivity(android.content.Intent.createChooser(
                        android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/csv")
                            .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        com.holysteps.app.i18n.tr("Save or send your cycle spreadsheet")).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                }.isSuccess
                status = if (ok) null else "Couldn't open sharing on this phone."
            }) { Text("Spreadsheet (CSV)", fontSize = 13.sp) }
            OutlinedButton(onClick = { confirmDelete = true }) { Text("Delete my data", color = Color(0xFFFCA5A5), fontSize = 13.sp) }
        }
        status?.let { Text(it, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false }, containerColor = SolidSurface,
        title = { Text("Delete your cycle data?", color = TextPrimary) },
        text = {
            Text("This removes every period date, flow and symptom log, sign, headache log, prediction and pregnancy detail, your birth control and period product logs (and their reminders) and fertility settings from this phone. It can't be undone. Download a copy first if you might want it. To stop what Partner Coaching shares, end Partner Coaching too.",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        },
        confirmButton = { TextButton(onClick = { viewModel.deleteCycleData(); CycleLog.clear(context); PregTools.clear(context); SeverityLog.clear(context); PregnancyLoss.clear(context); confirmDelete = false; status = "Your cycle data was deleted from this phone." }) { Text("Delete", color = Color(0xFFFCA5A5)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
    )
}

@Composable
private fun PrivacyLine(emoji: String, title: String, body: String) {
    Row(Modifier.padding(vertical = 5.dp)) {
        com.holysteps.app.ui.components.EmojiLineIcon(emoji, tint = GoldText, size = 18.dp)
        Spacer(Modifier.width(10.dp))
        Column {
            Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(body, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

/** A short month for a chart label ("Oct"), in the app's language. */
internal fun monthShort(ymd: String): String = runCatching {
    val loc = if (com.holysteps.app.i18n.I18n.spanish) Locale("es") else Locale.US
    java.time.LocalDate.parse(ymd).month.getDisplayName(java.time.format.TextStyle.SHORT, loc).trimEnd('.').replaceFirstChar { it.uppercase() }
}.getOrDefault("")

/**
 * Cycle › Insights: cycle lengths and period lengths as rounded bars (the latest gold), each with one big number (the
 * average), one label and one short line. Worked out on this phone from her logged days; nothing is sent.
 */
@Composable
private fun CycleHistorySection(state: AppState, onLog: () -> Unit) {
    val today = todayString()
    val cycles = remember(state.periodStarts, state.user.lastPeriodStart) {
        com.holysteps.app.data.Insights.cycleLengths(state.periodStarts + listOfNotNull(state.user.lastPeriodStart.takeIf { it.length == 10 }))
    }
    val periods = remember(state.periodDays, state.confirmedPeriodStarts, today) {
        com.holysteps.app.data.Insights.periodLengths(PeriodDays.periods(state.periodDays, state.confirmedPeriodStarts), today)
    }
    SectionHeader("Your cycle history")
    if (cycles.isEmpty()) {
        // Designed empty state: one quiet icon, one line, one action.
        GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                com.holysteps.app.ui.components.EmojiLineIcon("🗓", tint = com.holysteps.app.ui.components.ChartGold, size = 28.dp)
                Spacer(Modifier.height(12.dp))
                Text("Log two periods and your cycle history appears here", color = TextSecondary, fontSize = 14.sp,
                    lineHeight = 20.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onLog) { Text("Log period", color = HarmonyAccent, fontWeight = FontWeight.SemiBold) }
            }
        }
        Spacer(Modifier.height(16.dp))
        return
    }
    HistoryCard(
        label = "Average cycle", lengths = cycles,
        line = "Your last cycle was ${cycles.last().days} days",
        description = "Cycle lengths, average {0} days"
    )
    if (periods.size >= 2) {
        Spacer(Modifier.height(8.dp))
        HistoryCard(
            label = "Average period", lengths = periods,
            line = "Your last period was ${periods.last().days} days",
            description = "Period lengths, average {0} days"
        )
    }
    Spacer(Modifier.height(16.dp))
}

@Composable
internal fun HistoryCard(label: String, lengths: List<com.holysteps.app.data.Insights.Length>, line: String, description: String) {
    val avg = com.holysteps.app.data.Insights.averageDays(lengths)
    val tnum = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text(com.holysteps.app.i18n.I18n.tr(label).uppercase(), color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
        Spacer(Modifier.height(4.dp))
        Text("$avg days", color = TextPrimary, fontSize = 28.sp, fontWeight = FontWeight.Light, style = tnum)
        Spacer(Modifier.height(16.dp))
        com.holysteps.app.ui.components.HistoryBarsChart(
            values = lengths.map { it.days }, labels = lengths.map { monthShort(it.start) }, average = avg,
            description = com.holysteps.app.i18n.I18n.tr(description).replace("{0}", "$avg"), modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Text(line, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
internal fun PredCard(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, sub: String?, modifier: Modifier = Modifier, valueSp: Int = 22) {
    // One small gold icon and label, one big date, one small line of likely days.
    val tnum = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")
    GlassCard(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.material3.Icon(icon, contentDescription = null, tint = HarmonyAccent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, color = TextMuted, fontSize = 12.sp, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        Text(value, color = TextPrimary, fontSize = valueSp.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, style = tnum)
        if (sub != null) Text(sub, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, maxLines = if (valueSp < 22) 2 else 1, style = tnum)
    }
}

/** "Mar 3–7", or "Mar 30 – Apr 3" across months (and in Spanish, where the day comes first). */
private fun dayRange(a: String, b: String): String =
    if (!com.holysteps.app.i18n.I18n.spanish && a.length == 10 && b.length == 10 && a.substring(0, 7) == b.substring(0, 7))
        prettyDate(a) + "–" + b.substring(8, 10).trimStart('0')
    else prettyDate(a) + " – " + prettyDate(b)

@Composable
private fun CycleStrip(state: AppState) {
    val len = state.user.cycleLength
    // The same ovulation as the forecast and the phase badge (CycleModel), not a fixed day 14.
    val pred = state.cyclePrediction
    val ovDay = pred?.let { CycleModel.ovulationDay(state.user.lastPeriodStart, it.ovulationDate) }
    val luteal = pred?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL
    val onHormones = CycleModel.hormonal(state.birthControl)
    fun colorOf(p: CyclePhase) = Color(android.graphics.Color.parseColor(p.colorHex))
    CycleStripBars(
        length = len, todayDay = state.currentCycleDay,
        colorFor = { day -> colorOf(cyclePhaseFor(day, state.user.periodLength, len, ovDay, luteal, onHormones)) },
        legend = (if (onHormones) listOf(CyclePhase.MENSTRUAL) else CyclePhase.values().toList()).map { colorOf(it) to it.label }
    )
}

/** The cycle strip itself: one bar per day (today taller, with a ring), then a short color legend. Shared with Teen Mode. */
@Composable
internal fun CycleStripBars(length: Int, todayDay: Int, colorFor: (Int) -> Color, legend: List<Pair<Color, String>>) {
    Row(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (day in 1..length) {
            val pColor = colorFor(day)
            val isToday = day == todayDay
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(if (isToday) 34.dp else 22.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (isToday) pColor else pColor.copy(alpha = 0.4f))
                    .then(if (isToday) Modifier.border(1.dp, PurplePrimary, RoundedCornerShape(3.dp)) else Modifier)
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        legend.forEach { (c, label) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(c))
                Spacer(Modifier.width(4.dp))
                Text(label, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

private fun prettyDate(ymd: String): String = try {
    val d = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(ymd)!!
    SimpleDateFormat("MMM d", Locale.getDefault()).format(d)
} catch (_: Exception) { "—" }

/** Turns symptom history into plain-language pattern lines. */
internal fun buildInsights(
    history: List<SymptomLog>,
    conditions: Set<GynCondition> = emptySet(),
    periodLength: Int = 5
): List<String> {
    if (history.size < 3) return emptyList()
    val bySymptom = mutableMapOf<String, MutableList<Int>>()
    history.forEach { log -> log.symptoms.forEach { s -> bySymptom.getOrPut(s) { mutableListOf() }.add(log.cycleDay) } }
    val general = bySymptom.entries
        .filter { it.value.size >= 2 }
        .sortedByDescending { it.value.size }
        .map { (symptom, days) ->
            val sorted = days.sorted()
            val lo = sorted[sorted.size / 4]
            val hi = sorted[(sorted.size * 3) / 4]
            val range = if (lo == hi) "day $lo" else "days $lo–$hi"
            "$symptom shows up most around cycle $range (logged ${days.size}×)."
        }

    // Condition-aware pattern flags — observational only, never diagnostic,
    // and always pointed at "worth discussing with a doctor" rather than a verdict.
    val conditionInsights = mutableListOf<String>()
    if (GynCondition.ENDOMETRIOSIS in conditions) {
        val painOutsidePeriod = history.count { log ->
            log.cycleDay > periodLength + 2 &&
                log.symptoms.any { "Pelvic pain" in it || "intimacy" in it || "bowel movements" in it || "Cramps" in it }
        }
        if (painOutsidePeriod >= 3) {
            conditionInsights += "Pelvic pain has shown up outside your period in $painOutsidePeriod of your logs — a pattern worth raising with your doctor."
        }
    }
    if (GynCondition.PCOS in conditions) {
        val pcosSignals = history.count { log -> log.symptoms.any { it in PCOS_SYMPTOMS } }
        if (pcosSignals >= 3) {
            conditionInsights += "PCOS-related symptoms have appeared in $pcosSignals of your logs — worth bringing up at your next doctor visit."
        }
    }
    return conditionInsights + general
}

/** Gentle, practical care tips for common symptoms. Null for positive feelings. */
private fun symptomRelief(symptom: String): String? = when {
    "Cramps" in symptom -> "Heat on your lower belly and a gentle walk can ease cramps. An over-the-counter pain reliever like ibuprofen, taken as the label says, helps many people."
    "Tired" in symptom -> "Prioritize an earlier bedtime and short daylight walks. Iron and hydration help."
    "Bloating" in symptom -> "Drink more water, go easy on salt, and try peppermint or ginger tea."
    "Headache" in symptom -> "Hydrate, rest your eyes from screens, and try a cool cloth on your forehead."
    "Irritable" in symptom -> "Give yourself extra margin today. A slow walk and deep breaths reset the nervous system."
    "Low mood" in symptom -> "Reach out to someone you trust and get some sunlight. If low mood lasts for weeks, talk to a doctor."
    "Anxious" in symptom -> "Try box breathing: in 4, hold 4, out 4, hold 4. Repeat 4 times."
    "Cravings" in symptom -> "Pair sweets with protein or fiber, like dark chocolate with nuts or fruit with yogurt, to keep energy steadier."
    "Acne" in symptom -> "Gentle cleansing, no picking, and plenty of water. Hormonal breakouts usually pass with the phase."
    "Tender" in symptom -> "A supportive bra and less caffeine can help."
    "Back pain" in symptom -> "Heat, gentle stretching (child's pose, cat-cow), and an easy walk."
    "Nausea" in symptom -> "Small, plain meals, ginger, and fresh air. Sip water slowly."
    "Poor sleep" in symptom -> "Keep your room cool and dark and put the phone away 30 minutes before bed."
    // Condition-specific extras (PCOS / endometriosis) — always steer toward a doctor for anything persistent.
    "Pelvic pain" in symptom -> "A heating pad, slow movement, and resting in a position that eases pressure can help. If it's severe or new, check with your doctor."
    "intimacy" in symptom -> "A warm bath beforehand and open communication with your partner can help. Pain here is worth discussing with your doctor."
    "bowel movements" in symptom -> "Gentle movement, hydration, and a fiber-rich meal may ease this. If it keeps happening, mention it to your doctor."
    "clotting" in symptom -> "Track how often this happens — heavy clotting most cycles is worth discussing with your doctor."
    "down the leg" in symptom -> "Rest and gentle stretching may help short-term. Pain radiating down the leg is worth raising with your doctor."
    "GI upset" in symptom -> "Bland, small meals and ginger tea may settle this. Let your doctor know if it happens most cycles."
    "Hair thinning" in symptom -> "Gentle hair care and a balanced diet support hair health. If it continues, it's worth a conversation with your doctor."
    "hair growth" in symptom -> "This is common and manageable — your doctor can talk through options if it bothers you."
    "Weight shift" in symptom -> "Focus on consistent movement and whole foods over quick fixes. A doctor can help if changes feel outside your control."
    "Skipped cycle" in symptom -> "One skipped cycle usually isn't urgent, but a pattern of skipped cycles is worth bringing to your doctor."
    else -> null
}


/** What her birth control means for the Cycle tab, kindly and in plain words (CycleModel.methodNote); nothing without a method. */
@Composable
internal fun BirthControlCycleNote(m: BcMethod) {
    val note = CycleModel.methodNote(m) ?: return
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("💊 Your cycle and your birth control", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
        Text(note, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
        CycleModel.methodCheck(m)?.let { Text(it, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp)) }
    }
    Spacer(Modifier.height(10.dp))
}

/** Fertility day by day around ovulation, with the ovulation-test log; for trying to conceive, the best days to try. */
@Composable
private fun FertilityCard(state: AppState, predictedOvulation: String, onToggleLh: () -> Unit) {
    val today = todayString()
    val ttc = state.user.cycleGoal == CycleGoal.CONCEIVE
    // Chances of pregnancy only while trying to conceive with no method: for anyone else a "lower chance" day reads as
    // a safe day, which no calendar can promise (see CycleModel).
    val chances = CycleModel.showsFertilityChances(state.user.cycleGoal, state.birthControl)
    // The same estimate as the Predictions card (CycleForecast): one ovulation date on the whole tab.
    val source = state.cyclePrediction?.source ?: CycleSigns.Source.CALENDAR
    val ov = predictedOvulation
    val now = Fertility.today(ov, today)
    val days = remember(ov) { Fertility.window(ov) }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val green = Color(0xFF10B981)
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingBody
    ) {
        Text(if (ttc) "👶 Best days to try" else "🌿 Fertility signs", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        if (!ttc) {
            // No "avoiding pregnancy" mode: HolySteps can't tell anyone which days are safe (an FDA-regulated contraceptive claim).
            Text(Fertility.AVOIDING_NOTE, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(4.dp))
        if (chances) {
        Text(
            if (now.chance > 0) "Today: ${now.level.label.lowercase()} fertility (about ${(now.chance * 100).toInt()}% chance of pregnancy from sex today, in studies of couples trying)."
            else "Today is outside your most fertile days. Pregnancy is still possible, because ovulation can move.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        } else {
            Text("Estimated fertile window: ${prettyDate(days.first().date)} – ${prettyDate(days.last().date)}. Dates alone can't tell you that any day is safe.",
                color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(10.dp))
        if (chances) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            days.forEach { d ->
                val c = when (d.level) { Fertility.Level.PEAK -> green; Fertility.Level.HIGH -> green.copy(alpha = 0.7f); Fertility.Level.MEDIUM -> green.copy(alpha = 0.4f); else -> NeutralOverlay(0.08f) }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(c.copy(alpha = if (d.date == today) 1f else c.alpha * 0.8f))
                        .border(if (d.date == today) 2.dp else 0.dp, if (d.date == today) Color.White else Color.Transparent, RoundedCornerShape(8.dp))
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(prettyDate(d.date).substringAfter(" ").ifBlank { d.date.takeLast(2) }, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("${(d.chance * 100).toInt()}%", color = Color.White, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (ttc) Text("Sex every day or every other day from 5 days before ovulation through ovulation day gives the best chance. Peak days are the 2 days before ovulation and the day itself.",
            color = Color(0xFF6EE7B7).readable(), fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(8.dp))
        val lhToday = today in state.lhPositiveDays
        Text(
            if (lhToday) "✓ Positive ovulation test today (tap to undo)" else "🧪 Got a positive ovulation test today? Tap to log it",
            color = if (lhToday) green else PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onToggleLh).padding(vertical = 4.dp)
        )
        if (source != CycleSigns.Source.CALENDAR) Text(
            if (source.confirms) "Ovulation ${prettyDate(ov)}, confirmed by ${source.label}. Your next period is counted from it."
            else "Ovulation estimate: ${prettyDate(ov)}, from ${source.label}.", color = TextMuted, fontSize = 11.sp)
        Spacer(Modifier.height(8.dp))
        if (ttc) Text(Fertility.BOY_OR_GIRL, color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        Text(Fertility.NOT_CONTRACEPTION, color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp))
        if (ttc) Text("Trying for 12 months (6 if you're 35 or older) without a pregnancy? It's a good time to see a doctor.", color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 4.dp))
    }
}


/** Short US English chip labels for the Cycle tab's mode switch (Profile keeps the longer Season labels). */
internal fun Season.chipLabel(): String = when (this) {
    Season.PERIODS -> "Period"
    Season.CONCEIVE -> "Trying to conceive"
    Season.PREGNANT -> "Pregnant"
    Season.POSTPARTUM -> "Postpartum"
    Season.PERIMENOPAUSE -> "Perimenopause"
    Season.MENOPAUSE -> "Menopause"
}

/** Switching into these changes predictions (they pause), so the chip asks first. */
internal val Season.confirmsSwitch: Boolean get() = this == Season.PREGNANT || this == Season.POSTPARTUM

/**
 * One-tap mode switch at the top of the Cycle tab. Shows the current mode and persists through
 * [AppViewModel.setSeason], the same path Profile › Your season uses. Pregnant and Postpartum ask first.
 */
@Composable
private fun CycleModeChips(state: AppState, onPick: (Season) -> Unit) {
    if (state.isPostMenopause()) return
    val current = state.season()
    // Age-aware: Perimenopause stays back for women under 35 unless already chosen (seasonsOffered handles that).
    val options = state.seasonsOffered().filter { it != Season.MENOPAUSE }
    var confirm by remember { mutableStateOf<Season?>(null) }
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .padding(horizontal = 20.dp).padding(bottom = 8.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        options.forEach { season ->
            val on = season == current
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (on) HarmonyGoldButton.copy(alpha = 0.24f) else BgSurface)
                    .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(24.dp))
                    .selectable(selected = on, role = Role.RadioButton) {
                        if (!on) { if (season.confirmsSwitch) confirm = season else onPick(season) }
                    }
                    .semantics(mergeDescendants = true) { contentDescription = com.holysteps.app.i18n.tr("${season.chipLabel()} mode") }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("${season.emoji} ${season.chipLabel()}", color = if (on) HarmonyAccent else TextSecondary,
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.clearAndSetSemantics { })
            }
        }
    }
    confirm?.let { target ->
        val pregnant = target == Season.PREGNANT
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (pregnant) "Switch to pregnancy mode?" else "Switch to postpartum mode?") },
            text = {
                Text(
                    if (pregnant) "Period and fertile-window predictions will pause, and this tab will show your week-by-week " +
                        "pregnancy guide instead. Your logs are kept, and you can switch back anytime."
                    else "Period predictions will pause until your period returns, and this tab will focus on recovery after birth. " +
                        "Your logs are kept, and you can switch back anytime."
                )
            },
            confirmButton = { TextButton(onClick = { onPick(target); confirm = null }) { Text("Switch") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PregnancyCard(state: AppState, onSetDue: (String) -> Unit) {
    val today = todayString()
    val week = CycleSigns.weekFromDue(state.pregnancyDue, today)
    var picking by remember { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        if (week == null) {
            Text("Pregnancy", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text("Set your due date to see your week-by-week guide.", color = TextSecondary, fontSize = 13.sp)
        } else {
            val w = CycleSigns.week(week)
            val daysLeft = SeasonDates.daysBetween(today, state.pregnancyDue)
            // Gestational age the way doctors say it: completed weeks and days (the due date is 40 weeks, 0 days).
            val daysIn = (280 - daysLeft).coerceAtLeast(0)
            val wk = daysIn / 7; val dy = daysIn % 7
            Text(when {
                    wk == 0 -> "$dy days"
                    dy == 0 -> "$wk weeks"
                    else -> "$wk weeks, $dy days"
                }, color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
            Text("Baby is about the size of ${w.size} · ${if (daysLeft >= 0) "$daysLeft days to your due date" else "${-daysLeft} days past your due date"}",
                color = HarmonyAccent, fontSize = 13.sp)
            Spacer(Modifier.height(8.dp))
            BabyArtView(currentWeek = week, modifier = Modifier.padding(bottom = 10.dp))
            Text("👶 ${w.baby}", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            Text("💗 ${w.you}", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
            LinearProgressIndicator(progress = { (week / 40f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = Color(0xFFF472B6), trackColor = NeutralOverlay(0.08f))
        }
        Text(if (week == null) "Set due date ›" else "Change due date (${prettyDate(state.pregnancyDue)}) ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(6.dp)).clickable { picking = true }.padding(vertical = 4.dp))
        Text(CycleSigns.PREGNANCY_WARNING, color = Color(0xFFFCA5A5), fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
    }
    if (picking) {
        val ps = rememberDatePickerState(initialSelectedDateMillis = runCatching { SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.parse(state.pregnancyDue)?.time }.getOrNull())
        DatePickerDialog(onDismissRequest = { picking = false },
            confirmButton = { TextButton(onClick = {
                ps.selectedDateMillis?.let { onSetDue(SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = java.util.TimeZone.getTimeZone("UTC") }.format(java.util.Date(it))) }
                picking = false
            }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } }) { DatePicker(state = ps) }
    }
}

/** Today's temperature, mucus and sex, logged in a tap or two. */
@Composable
private fun SignsCard(state: AppState, onLog: (CycleSigns.Day) -> Unit) {
    val today = todayString()
    val day = state.cycleSigns[today] ?: CycleSigns.Day(today)
    var temp by remember(day.bbtF) { mutableStateOf(day.bbtF?.let { "%.1f".format(Locale.US, it) } ?: "") }
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        Text("🌡️ Fertility signs today", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Temperature on waking, before getting up. Your signs sharpen the ovulation estimate.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(temp, { temp = it.filter { c -> c.isDigit() || c == '.' }.take(5) }, label = { Text("°F") }, singleLine = true, modifier = Modifier.width(110.dp),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            Spacer(Modifier.width(10.dp))
            TextButton(onClick = { onLog(day.copy(bbtF = temp.toDoubleOrNull()?.takeIf { it in 94.0..101.5 })) }) { Text("Save temp") }
        }
        TempFromHealthConnect(state, onLog)
        Text("Cervical mucus", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CycleSigns.Mucus.values().forEach { m ->
                val on = day.mucus == m
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Color(0xFF10B981).copy(alpha = 0.3f) else NeutralOverlay(0.05f))
                    .clickable { onLog(day.copy(mucus = if (on) null else m)) }.padding(horizontal = 10.dp, vertical = 6.dp)) { Text(m.label, color = TextPrimary, fontSize = 12.sp) }
            }
        }
        Text("Sex", color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            CycleSigns.Sex.values().forEach { x ->
                val on = day.sex == x
                Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Color(0xFFF472B6).copy(alpha = 0.3f) else NeutralOverlay(0.05f))
                    .clickable { onLog(day.copy(sex = if (on) null else x)) }.padding(horizontal = 10.dp, vertical = 6.dp)) { Text(x.label, color = TextPrimary, fontSize = 12.sp) }
            }
        }
        val temps = state.cycleSigns.values.filter { it.bbtF != null }.sortedBy { it.date }.takeLast(30)
        if (temps.size >= 2) {
            Spacer(Modifier.height(8.dp))
            val lo = temps.minOf { it.bbtF!! } - 0.1; val hi = temps.maxOf { it.bbtF!! } + 0.1
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(60.dp)) {
                val dx = size.width / (temps.size - 1)
                for (i in 1 until temps.size) {
                    fun y(t: Double) = (size.height * (1 - (t - lo) / (hi - lo))).toFloat()
                    drawLine(Color(0xFFF472B6), androidx.compose.ui.geometry.Offset((i - 1) * dx, y(temps[i - 1].bbtF!!)), androidx.compose.ui.geometry.Offset(i * dx, y(temps[i].bbtF!!)), strokeWidth = 4f)
                }
            }
            Text("Last ${temps.size} temperatures", color = TextSubtle, fontSize = 11.sp)
        }
    }
}

/** The period starts she has logged, newest first, each removable if it was logged by mistake. */
@Composable
private fun PeriodHistoryCard(state: AppState, onRemove: (String) -> Unit, onEdit: () -> Unit) {
    val starts = remember(state.periodStarts, state.user.lastPeriodStart) {
        (state.periodStarts + listOfNotNull(state.user.lastPeriodStart.takeIf { it.length == 10 })).distinct().sortedDescending()
    }
    if (starts.isEmpty()) return
    var showAll by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    Spacer(Modifier.height(12.dp))
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        Text("🗓 Logged periods", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text("Predictions learn from these. Remove one if it was logged by mistake.", color = TextMuted, fontSize = 12.sp)
        val fmt = remember { java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US) }
        val parse = remember { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US) }
        (if (showAll) starts else starts.take(6)).forEachIndexed { i, d ->
            val gap = starts.getOrNull(i + 1)?.let { prev -> daysBetween(prev, d) }?.takeIf { it > 0 }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(runCatching { fmt.format(parse.parse(d)!!) }.getOrDefault(d), color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    if (gap != null) Text("$gap-day cycle", color = TextMuted, fontSize = 11.sp)
                }
                TextButton(onClick = { confirm = d }) { Text("Remove", color = TextMuted, fontSize = 12.sp) }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (starts.size > 6) TextButton(onClick = { showAll = !showAll }) { Text(if (showAll) "Show fewer" else "Show all ${starts.size}") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onEdit) { Text("Edit period days", color = HarmonyAccent, fontWeight = FontWeight.SemiBold) }
        }
    }
    confirm?.let { d ->
        AlertDialog(
            onDismissRequest = { confirm = null }, containerColor = SolidSurface,
            title = { Text("Remove this period?", color = TextPrimary) },
            text = { Text("Your predictions will be worked out again without it.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { onRemove(d); confirm = null }) { Text("Remove") } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Keep") } }
        )
    }
}

/** "Is this normal?": her numbers beside the ranges doctors use. */
@Composable
private fun NormalCard(state: AppState) {
    val age = CycleSigns.ageFrom(state.user.birthYear, todayString())
    val rows = remember(state.periodStarts, state.user.periodLength, state.user.cycleLength, age) {
        CycleSigns.normals(state.periodStarts, state.user.periodLength, state.user.cycleLength, age)
    }
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        Text("🩺 Is this normal?", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        rows.forEach { r ->
            Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
                Text(if (r.ok) "✅" else "⚠️", fontSize = 14.sp)
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("${r.label}: ${r.value}  ·  typical ${r.typical}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(r.note, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
        Text(if (age != null && age < 18) "Ranges for teens from ACOG. Log each period start for a better picture. Not a diagnosis."
            else "Ranges for adults from ACOG and the NIH. Log each period start for a better picture. Not a diagnosis.", color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
    }
}


/** What helps most in perimenopause, kept short and practical, with the detailed daily log one tap away. */
@Composable
private fun PerimenopauseFocusCard(faith: Boolean, onOpenBody: () -> Unit) {
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text("🌗 Your perimenopause focus", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        listOf(
            "💪 Strength work 2 days a week protects bone and muscle as estrogen drops.",
            "🔥 Hot flashes: dress in layers, keep the bedroom cool, and note what sets them off (alcohol, caffeine, spicy food, stress).",
            "😴 Sleep: a steady bedtime and a cool, dark room help most. Night sweats count, so log them.",
            "🩺 See your doctor for very heavy bleeding, periods closer than 21 days apart, or bleeding after sex."
        ).forEach { Text(it, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(vertical = 3.dp)) }
        if (faith) Text("“Even to your old age and gray hairs I am he, I am he who will sustain you.” Isaiah 46:4",
            color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
        TextButton(onClick = onOpenBody, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
            Text("Track hot flashes, sleep and energy →", color = PurpleText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun PostpartumCard(onOpen: () -> Unit) {
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        Text("🍼 The months after birth", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            "Your body is healing, so period predictions are paused. Rest when you can, eat and drink well, and start with short walks. " +
                "Wait for your doctor's okay before harder exercise. Periods often take weeks or months to return, especially while breastfeeding.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Feeling low, anxious or not like yourself for more than two weeks is common and treatable. Talk to your doctor or midwife. If you ever think about harming yourself or your baby, call your local emergency number now, or reach out to a crisis line where you live.",
            color = TextPrimary, fontSize = 12.sp, lineHeight = 17.sp
        )
        Spacer(Modifier.height(8.dp))
        Text("Open the new-parents check-in →", color = Color(0xFFF472B6), fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { onOpen() }.padding(vertical = 6.dp))
    }
}

@Composable
private fun HealthProfileCareCard(conditions: Set<GynCondition>) {
    val notes = conditions.mapNotNull { c -> HealthProfile.care(c)?.let { c to it } }
    if (notes.isEmpty()) return
    GlassCard(
        modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth(),
        glow = HarmonyRingCycle
    ) {
        Text("🩺 For your wellness profile", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        notes.forEach { (c, note) ->
            Spacer(Modifier.height(8.dp))
            Text("${c.emoji} ${c.label}", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Text(note, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text("General guidance, not medical advice. Your doctor knows your situation best.", color = TextMuted, fontSize = 11.sp)
    }
    Spacer(Modifier.height(12.dp))
}
