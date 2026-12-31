package com.holysteps.app.ui.screens

import com.holysteps.app.data.Persona
import com.holysteps.app.data.FeatureSearch.ProfileTarget
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.SupportLinks
import com.holysteps.app.data.AccountDeletion
import com.holysteps.app.data.holyDataStore
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import com.holysteps.app.data.AppState
import com.holysteps.app.data.seasonsOffered
import com.holysteps.app.data.season
import com.holysteps.app.data.HealthProfile
import com.holysteps.app.data.bibleTranslationId
import com.holysteps.app.data.runningPlans
import com.holysteps.app.data.nameOf
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.BillingPeriod
import com.holysteps.app.data.Plan
import com.holysteps.app.data.PlanTier
import com.holysteps.app.data.WebStore
import com.holysteps.app.data.planName
import com.holysteps.app.data.planIsForOthers
import com.holysteps.app.data.planRank
import com.holysteps.app.data.stepsFromSensor
import com.holysteps.app.data.DistanceUnit
import com.holysteps.app.data.normalizeLicenseCode
import com.holysteps.app.data.PaywallReason
import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.FaithStage
import com.holysteps.app.data.FaithTradition
import com.holysteps.app.data.GynCondition
import com.holysteps.app.data.ReminderTime
import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.audio.narratorVoice
import com.holysteps.app.audio.SanctuaryEngine
import com.holysteps.app.data.ThemeMode
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.levelFor
import com.holysteps.app.ui.components.*
import com.holysteps.app.navigation.Screen
import com.holysteps.app.ui.theme.*

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
fun ProfileScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit = {}, focused: Persona = Persona.UNSET, onFocus: (Persona) -> Unit = {}) {
    // Settings in four tabs, so the screen isn't one long list: Plan & account, You, App, Help.
    var profileTab by androidx.compose.runtime.saveable.rememberSaveable { mutableIntStateOf(0) }
    val profileTarget = SubTabRequest.profileTarget
    LaunchedEffect(profileTarget) {
        when (profileTarget) {
            ProfileTarget.WIDGET -> profileTab = 2
            ProfileTarget.LANGUAGE -> profileTab = 0
            null -> Unit
        }
    }
    LaunchedEffect(SubTabRequest.profile) { SubTabRequest.profile?.let { profileTab = it; SubTabRequest.profile = null } }
    val scrollState = rememberScrollState()
    val isMale = state.user.gender == UserGender.MALE
    val name = state.user.name.ifBlank { if (!state.user.contentMode.isFaith) "Friend" else if (isMale) "Brother" else "Sister" }
    val initials = name.take(1).uppercase()

    // Edit dialogs
    var showStepGoalDialog   by remember { mutableStateOf(false) }
    var showDistanceDialog   by remember { mutableStateOf(false) }
    var showCycleLenDialog   by remember { mutableStateOf(false) }
    var showPeriodLenDialog  by remember { mutableStateOf(false) }
    var showReminderDialog   by remember { mutableStateOf(false) }
    var showFaithDialog      by remember { mutableStateOf(false) }
    var showTraditionDialog  by remember { mutableStateOf(false) }
    var showLifeStageDialog  by remember { mutableStateOf(false) }
    var showBirthYearDialog  by remember { mutableStateOf(false) }
    var showGenderDialog     by remember { mutableStateOf(false) }
    var showGenderLocked     by remember { mutableStateOf(false) }
    var showBibleLangDialog  by remember { mutableStateOf(false) }
    var showRoutinesDialog   by remember { mutableStateOf(false) }
    var showNarratorDialog   by remember { mutableStateOf(false) }
    var showSermonDialog     by remember { mutableStateOf(false) }
    val routinesOn by com.holysteps.app.data.Habits.enabled.collectAsState()
    val routineCount by com.holysteps.app.data.Habits.uses.collectAsState()
    val routineNudges by com.holysteps.app.data.Habits.nudges.collectAsState()
    val morningStretchOn by com.holysteps.app.data.MorningStretch.enabled.collectAsState()
    val profileContext = androidx.compose.ui.platform.LocalContext.current
    val dndOn by com.holysteps.app.data.BedtimeDnd.enabled.collectAsState()
    val autoListenOn by com.holysteps.app.data.NightSession.autoListen.collectAsState()
    // Turning overnight listening on explains the microphone and asks for it; it stays off if the person declines.
    val requestSleepMic = rememberSleepMicRequest { ok ->
        com.holysteps.app.data.NightSession.setAutoListen(ok)
        if (!ok) android.widget.Toast.makeText(profileContext, com.holysteps.app.i18n.tr("Sleep sounds stay off without the microphone."), android.widget.Toast.LENGTH_SHORT).show()
    }
    val dayNudgesOn by com.holysteps.app.data.DayNudges.enabled.collectAsState()
    val stepMilestonesOn by com.holysteps.app.data.StepMilestoneNotify.enabled.collectAsState()
    val mealWalk by com.holysteps.app.data.MealWalk.settings.collectAsState()
    var showMealWalk by remember { mutableStateOf(false) }
    val sundayOn by com.holysteps.app.data.SundayReflection.enabled.collectAsState()
    // Re-read Android's permission each time the screen comes back (after the person visits Settings).
    var resumeTick by remember { mutableIntStateOf(0) }
    val profileLifecycle = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(profileLifecycle) {
        val o = androidx.lifecycle.LifecycleEventObserver { _, e -> if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) resumeTick++ }
        profileLifecycle.lifecycle.addObserver(o)
        onDispose { profileLifecycle.lifecycle.removeObserver(o) }
    }
    val dndAccess = remember(resumeTick) { com.holysteps.app.data.BedtimeDnd.hasAccess(profileContext) }
    var showHealthDialog     by remember { mutableStateOf(false) }
    var showNameDialog       by remember { mutableStateOf(false) }
    var showRedeemDialog     by remember { mutableStateOf(false) }
    var showScanInvite       by remember { mutableStateOf(false) }
    var redeemPrefill        by remember { mutableStateOf("") }
    var showDeleteDialog     by remember { mutableStateOf(false) }
    val deleteScope = androidx.compose.runtime.rememberCoroutineScope()
    var showSupportReport    by remember { mutableStateOf(false) }
    if (showSupportReport) SupportReportDialog(state) { showSupportReport = false }
    val deletion by AccountDeletion.status.collectAsState()

    if (showDeleteDialog) {
        DeleteAccountDialog(
            status = deletion,
            // The linked usage ID is deleted on the server first (up to 4 seconds, then it carries on).
            onConfirm = { deleteScope.launch { com.holysteps.app.data.LinkedUsage.forgetAndWait(profileContext); AccountDeletion.request(state.firebaseUid) } },
            onDismiss = { showDeleteDialog = false; AccountDeletion.clearError() },
            onManageSubscriptions = {
                runCatching { profileContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(AccountDeletion.PLAY_SUBSCRIPTIONS_URL))) }
            },
            // Once the server has taken it (already signed out, account pass forgotten): HolySteps' data on this phone
            // is erased (the app closes).
            onErase = { com.holysteps.app.data.Account.signOutAndErase(profileContext) }
        )
    }

    if (showRedeemDialog) {
        RedeemCodeDialog(viewModel, state, onDismiss = { showRedeemDialog = false; redeemPrefill = "" }, initialCode = redeemPrefill)
    }
    if (showScanInvite) {
        ScanInviteDialog(
            onRoute = { r -> showScanInvite = false; onNavigate(r) },
            onGiftCode = { c -> showScanInvite = false; redeemPrefill = c; showRedeemDialog = true },
            onDismiss = { showScanInvite = false }
        )
    }

    val reminderCtx = androidx.compose.ui.platform.LocalContext.current
    if (showReminderDialog) {
        ChoiceDialog(
            title = "Daily reminder",
            options = ReminderTime.values().map { "${it.emoji}  ${it.label}" },
            selected = state.user.reminderTime.ordinal,
            onPick = {
                val t = ReminderTime.values()[it]
                viewModel.updateReminderTime(t); showReminderDialog = false
                // Turning the reminder on with notifications off would be silent: open the setting that fixes it.
                if (t != ReminderTime.OFF && !com.holysteps.app.ui.components.notificationsAllowed(reminderCtx)) com.holysteps.app.ui.components.openNotificationSettings(reminderCtx)
            },
            onDismiss = { showReminderDialog = false }
        )
    }
    if (showFaithDialog) {
        ChoiceDialog(
            title = "Your faith walk",
            options = FaithStage.values().map { "${it.emoji}  ${it.label} — ${it.description}" },
            selected = state.user.faithStage.ordinal,
            onPick = { viewModel.updateFaithStage(FaithStage.values()[it]); showFaithDialog = false },
            onDismiss = { showFaithDialog = false }
        )
    }
    if (showDistanceDialog) {
        ChoiceDialog(
            title = "Distance units",
            options = DistanceUnit.values().map { "${it.label} (${it.short})" },
            selected = state.user.distanceUnit.ordinal,
            onPick = { viewModel.setDistanceUnit(DistanceUnit.values()[it]); showDistanceDialog = false },
            onDismiss = { showDistanceDialog = false }
        )
    }
    if (showBibleLangDialog) {
        val catholic = state.user.faithTradition == FaithTradition.CATHOLIC
        val langs = com.holysteps.app.data.Bible.languages(com.holysteps.app.data.Bible.KNOWN)
        val currentLang = com.holysteps.app.data.Bible.KNOWN.firstOrNull { it.id == state.bibleTranslationId() }?.lang ?: "en"
        ChoiceDialog(
            title = "Bible language",
            options = langs.map { (code, name) ->
                val n = com.holysteps.app.data.Bible.KNOWN.count { it.lang == code }
                "$name  ·  $n ${if (n == 1) "Bible" else "Bibles"}"
            },
            selected = langs.indexOfFirst { it.first == currentLang }.coerceAtLeast(0),
            onPick = { i ->
                viewModel.setBibleTranslation(com.holysteps.app.data.Bible.defaultId(langs[i].first, catholic))
                showBibleLangDialog = false
            },
            onDismiss = { showBibleLangDialog = false }
        )
    }
    if (showRoutinesDialog) {
        ChoiceDialog(
            title = "Learn my routines",
            options = listOf(
                "On, with one gentle reminder a day at my usual time",
                "On, no reminders: just show them on Home",
                "Off: stop learning and forget what was learned",
                "Keep on, but forget what was learned so far",
            ),
            selected = if (!routinesOn) 2 else if (routineNudges) 0 else 1,
            onPick = { i ->
                when (i) {
                    0 -> { com.holysteps.app.data.Habits.setEnabled(true); com.holysteps.app.data.Habits.setNudges(true) }
                    1 -> { com.holysteps.app.data.Habits.setEnabled(true); com.holysteps.app.data.Habits.setNudges(false) }
                    2 -> com.holysteps.app.data.Habits.setEnabled(false)
                    else -> com.holysteps.app.data.Habits.clear()
                }
                showRoutinesDialog = false
            },
            onDismiss = { showRoutinesDialog = false }
        )
    }
    if (showLifeStageDialog) {
        ChoiceDialog(
            title = "Your season",
            options = state.seasonsOffered().map { "${it.emoji}  ${it.label} — ${it.description}" },
            selected = state.seasonsOffered().indexOf(state.season()),
            onPick = { viewModel.setSeason(state.seasonsOffered()[it]); showLifeStageDialog = false },
            onDismiss = { showLifeStageDialog = false }
        )
    }
    if (showTraditionDialog) {
        ChoiceDialog(
            title = "Your faith tradition",
            options = FaithTradition.values().map { "${it.emoji}  ${it.label} — ${it.description}" },
            selected = state.user.faithTradition.ordinal,
            onPick = { viewModel.updateFaithTradition(FaithTradition.values()[it]); showTraditionDialog = false },
            onDismiss = { showTraditionDialog = false }
        )
    }
    if (showGenderLocked) {
        AlertDialog(
            onDismissRequest = { showGenderLocked = false },
            title = { Text("Set when you signed up", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text("This can't be changed in the app. If it was set by mistake, email support@holysteps.org and we'll fix it.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { showGenderLocked = false }) { Text("OK", color = PurplePrimary.readable(), fontWeight = FontWeight.Bold) } }
        )
    }
    // Only an account that never chose (older installs) gets to pick, once. After that it's fixed.
    if (showGenderDialog && state.user.gender == UserGender.UNSET) {
        ChoiceDialog(
            title = "I am",
            options = listOf("👩  A woman", "👨  A man"),
            selected = -1,
            onPick = { viewModel.updateGender(if (it == 1) UserGender.MALE else UserGender.FEMALE); showGenderDialog = false },
            onDismiss = { showGenderDialog = false }
        )
    }
    if (showBirthYearDialog) {
        val thisYear = java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
        NumberEditDialog(
            title = "Birth Year",
            current = if (state.user.birthYear > 0) state.user.birthYear else thisYear - 30,
            // HolySteps accounts are 18+ (Terms, and the consent gate), so the youngest selectable birth year is
            // 18 years ago. Offering 13 contradicted the age the same app asks people to confirm.
            range = (thisYear - 100)..(thisYear - 18),
            step = 1,
            suffix = "",
            onConfirm = { viewModel.updateBirthYear(it); showBirthYearDialog = false },
            onDismiss = { showBirthYearDialog = false }
        )
    }
    if (showHealthDialog) {
        MultiChoiceDialog(
            title = "Wellness profile",
            subtitle = "Optional. It adds matching symptoms to your log, tips and gentler workouts where they help. Kept on this phone only, never shared, and never a diagnosis.",
            options = HealthProfile.offered(state.user.gender).map { "${it.emoji}  ${it.label} — ${it.description}" },
            selected = HealthProfile.offered(state.user.gender).withIndex().filter { it.value in state.user.cycleConditions }.map { it.index }.toSet(),
            onToggle = { i ->
                val cond = HealthProfile.offered(state.user.gender)[i]
                val current = state.user.cycleConditions
                viewModel.updateCycleConditions(if (cond in current) current - cond else current + cond)
            },
            onDismiss = { showHealthDialog = false }
        )
    }
    if (showNameDialog) {
        var draft by remember { mutableStateOf(state.user.name) }
        AlertDialog(
            onDismissRequest = { showNameDialog = false },
            containerColor = SolidSurface,
            title = { Text("Your name", color = TextPrimary) },
            text = {
                OutlinedTextField(value = draft, onValueChange = { draft = it.take(30) }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PurplePrimary))
            },
            confirmButton = { TextButton(onClick = { viewModel.updateName(draft); showNameDialog = false }) { Text("Save", color = PurplePrimary.readable(), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { showNameDialog = false }) { Text("Cancel", color = TextMuted) } }
        )
    }

    if (showStepGoalDialog) {
        NumberEditDialog(
            title = "Daily Step Goal",
            current = state.user.stepGoal,
            range = 1000..30000,
            step = 500,
            suffix = "steps",
            onConfirm = { viewModel.updateStepGoal(it); showStepGoalDialog = false },
            onDismiss = { showStepGoalDialog = false }
        )
    }
    if (showCycleLenDialog) {
        NumberEditDialog(
            title = "Cycle Length",
            current = state.user.cycleLength,
            range = 21..45,
            step = 1,
            suffix = "days",
            onConfirm = { viewModel.updateCycleLength(it); showCycleLenDialog = false },
            onDismiss = { showCycleLenDialog = false }
        )
    }
    if (showPeriodLenDialog) {
        NumberEditDialog(
            title = "Period Length",
            current = state.user.periodLength,
            range = 2..10,
            step = 1,
            suffix = "days",
            onConfirm = { viewModel.updatePeriodLength(it); showPeriodLenDialog = false },
            onDismiss = { showPeriodLenDialog = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .verticalScroll(scrollState)
    ) {
        // Header — Harmony warm frosted hero card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)
        ) {
            // The photo is the card: the flowered meadow at sunrise, for everyone.
            val cardShape = RoundedCornerShape(24.dp)
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(com.holysteps.app.R.drawable.profile_bg_meadow),
                contentDescription = null,
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                alignment = Alignment.TopCenter,
                modifier = Modifier.matchParentSize().clip(cardShape)
            )
            // A soft shade, deeper toward the bottom, so the name and numbers read on any photo.
            Box(
                Modifier.matchParentSize().clip(cardShape).background(
                    Brush.verticalGradient(listOf(Color(0x38140C18), Color(0x66140C18), Color(0xB3140C18)))
                ).border(1.5.dp, Brush.linearGradient(listOf(HarmonyRingFaith, HarmonyGoldEdge, HarmonyRingFaith)), cardShape)
            )
            Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 22.dp)) { androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides true) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    // Avatar
                    Box(
                        modifier = Modifier
                            .size(80.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(0xFFF1D7A8), HarmonyGoldButton, Color(0xFFB98C52))))
                            .border(1.5.dp, HarmonyGoldEdge, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(initials, color = HarmonyOnGold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(name + "  ✏️", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xD9000000), androidx.compose.ui.geometry.Offset(0f, 2f), 10f)),
                        modifier = Modifier.clickable { showNameDialog = true })
                    val lvl = levelFor(state.user.lifetimePoints, state.user.contentMode)
                    Text("${lvl.emoji} Level ${lvl.number} · ${lvl.title}", color = HarmonyPeachItalic, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xD9000000), androidx.compose.ui.geometry.Offset(0f, 2f), 10f)))
                    if (state.planSponsor.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text("🎁 Your plan is a gift from ${state.planSponsor}", color = HarmonyPeachItalic, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }

                    // ── Subscription badge ────────────────────────────────────
                    val isPremium = state.user.isPremium || state.user.runningPlans().isNotEmpty()
                    if (isPremium) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(HarmonyGoldButton.copy(alpha = 0.22f))
                                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.6f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Text(
                                "✨ ${state.sharedPlan?.title ?: "${state.user.planName()} plan"}",
                                color = HarmonyPeachItalic,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text("Free Plan", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp, style = androidx.compose.material3.LocalTextStyle.current.copy(shadow = androidx.compose.ui.graphics.Shadow(Color(0xD9000000), androidx.compose.ui.geometry.Offset(0f, 2f), 10f)))
                    }

                    Spacer(Modifier.height(16.dp))

                    // Stats row: reserve equal space for each value and its full label.
                    BoxWithConstraints(Modifier.fillMaxWidth()) {
                        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
                        val columns = if (maxWidth >= 336.dp * scale.coerceAtLeast(1f)) 4 else 2
                        val stats = listOf(
                            Triple("👣", com.holysteps.app.i18n.I18n.number(state.user.totalSteps), "Total steps"),
                            Triple("🔥", "${state.prayerStreakDays}", "Streak"),
                            Triple("🌟", "${state.perfectDaysTotal}", "Perfect days"),
                            if (state.user.contentMode.isFaith) Triple("🙌", "${state.prayerRequests.count { it.answered }}", "Answered")
                            else Triple("🚶", com.holysteps.app.i18n.I18n.number(state.walkRecords.size.toLong()), "Walks")
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            stats.chunked(columns).forEach { cells ->
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    cells.forEach { (emoji, value, label) ->
                                        ProfileStat(emoji, value, label, Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }}
        }

        // Clear Rewards entry near the top (Rewards is no longer in the bottom bar)
        val rewardsLvl = levelFor(state.user.lifetimePoints, state.user.contentMode)
        GlassCard(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clickable { onNavigate(Screen.Rewards.route) },
            glow = HarmonyGoldButton
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(HarmonyGoldButton.copy(alpha = 0.22f))
                            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.5f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("🏆", fontSize = 19.sp)
                    }
                    Column {
                        Text("Rewards & Achievements", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${state.user.rewardPoints} pts · Level ${rewardsLvl.number} ${rewardsLvl.title} · ${state.streakShieldBalance} shield${if (state.streakShieldBalance == 1) "" else "s"}",
                            color = TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                }
                Text("›", color = HarmonyAccent, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        Spacer(Modifier.height(8.dp))

        // Settings sections
        // Ordered by how often people need each thing: the plan and the account first, then how the app looks,
        // who you are, what you aim for, what it shows and says, when it reminds you, people, devices, and help.
        // ── Subscription section ──────────────────────────────────────────
        com.holysteps.app.ui.components.SubTabs(listOf("Plan & account", "You", "App", "Help"), profileTab, { profileTab = it })
        Spacer(Modifier.height(8.dp))
        if (profileTab == 0) {
        SectionHeader("Your plan")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val planNow = remember(state.planClock) { System.currentTimeMillis() }
            val running = state.user.runningPlans(planNow)
            val lifetime = PlanPresentation.lifetimeGrant(state.planAccount)
            val hasOpenEnd = PlanPresentation.hasOpenEnd(state.planAccount, running, state.user.planEnds)
            // The free week, named and dated while it runs (never "trial", never "your plan").
            val freeWeekEnd = com.holysteps.app.data.FreeWeek.runningEnd(state.user, planNow)
            if (freeWeekEnd > 0L) FreeWeekBadge(freeWeekEnd, Modifier.padding(start = 4.dp))
            PlanEndItems(state, running, planNow, onRenew = { viewModel.showPaywall(PaywallReason.GENERIC) })
            if (!state.user.isPremium && running.isNotEmpty()) {
                val allRunning = running.containsAll(Plan.ALL)
                val browse = hasOpenEnd || freeWeekEnd > 0L
                SettingsItem(
                    emoji = if (browse) "👑" else "🔁",
                    title = if (browse) "See plans" else if (allRunning) "Subscribe" else "Subscribe to more plans",
                    value = when {
                        freeWeekEnd > 0L -> PlanPresentation.FREE_WEEK
                        hasOpenEnd -> if (allRunning) "" else "See what the other plans add"
                        else -> "A subscription renews until you cancel"
                    },
                    accentColor = PurpleLight,
                    onClick = { viewModel.showPaywall(PaywallReason.GENERIC) }
                )
                SettingsItem(
                    emoji = "🛡️",
                    title = "Streak Shields",
                    value = "${state.streakShieldBalance} remaining",
                    accentColor = PurpleLight,
                    onClick = { viewModel.showStreakShieldStore() }
                )
            } else if (state.user.isPremium) {
                val plan = state.user.subscriptionPlan
                val now = System.currentTimeMillis()
                val term = !lifetime && WebStore.termRunning(state.planAccount, now)
                SettingsItem(
                    emoji = "✨",
                    title = if (lifetime && state.user.planRank() >= PlanTier.MAXIMUM.rank) "All plans included" else "${state.user.planName()} plan",
                    value = when {
                        term -> PlanPresentation.profileDetail(state.planAccount.premiumExpiresAt, now)
                        lifetime -> PlanPresentation.NO_END
                        state.user.subscriptionPlan != null || state.user.subscriptionTier != null -> "Billed through Google Play"
                        else -> plan?.billingPeriod ?: "Full access"
                    },
                    accentColor = if (term && PlanPresentation.endingSoon(state.planAccount.premiumExpiresAt, now)) Warning else GoldPrimary,
                    onClick = { if (term) viewModel.showPaywall(PaywallReason.GENERIC) }
                )
                if (state.user.planRank() < PlanTier.MAXIMUM.rank || term) {
                    SettingsItem(
                        emoji = if (term) "🔁" else "⬆️",
                        title = if (term) "Subscribe or change plan" else "Change or upgrade plan",
                        value = if (term) "A subscription renews until you cancel" else "See what the other plans add",
                        accentColor = PurpleLight,
                        onClick = { viewModel.showPaywall(PaywallReason.GENERIC) }
                    )
                }
                SettingsItem(
                    emoji = "🛡️",
                    title = "Streak Shields",
                    value = "${state.streakShieldBalance} remaining",
                    accentColor = PurpleLight,
                    onClick = { viewModel.showStreakShieldStore() }
                )
                if (!WebStore.isLifetime(state.planAccount)) {
                    val playBilled = state.user.subscriptionPlan != null || state.user.subscriptionTier != null
                    SettingsItem(
                        emoji = "⚙️",
                        title = "Manage or cancel subscription",
                        value = if (playBilled) "Opens Google Play subscriptions" else "Opens holysteps.org/manage",
                        accentColor = PurpleLight,
                        onClick = {
                            val url = if (playBilled) "https://play.google.com/store/account/subscriptions" else "https://holysteps.org/manage"
                            profileContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
                        }
                    )
                }
            } else {
                // Free user — upgrade CTA
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { viewModel.showPaywall(PaywallReason.GENERIC) },
                    glow = HarmonyRingFaith
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("Choose a plan", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                if (com.holysteps.app.data.WebPayments.viaPlay) {
                                    com.holysteps.app.data.WebPayments.PLAY_HOW_TO_BUY
                                } else if (com.holysteps.app.data.WebPayments.ENABLED) {
                                    "Plans from ${com.holysteps.app.data.WebStore.lowestMonthly().shortText} a month, or all four in Complete"
                                } else "7 plans from ${PlanTier.BASIC.priceText(BillingPeriod.MONTHLY)} a month · pick what you use",
                                color = TextMuted, fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(HarmonyGoldButton)
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Text("See Plans", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                SettingsItem(
                    emoji = "🛡️",
                    title = "Streak Shields",
                    value = "Get shields to protect your streak",
                    accentColor = PurpleLight,
                    onClick = { viewModel.showStreakShieldStore() }
                )
            }
            if (com.holysteps.app.data.WebPayments.ENABLED && !hasOpenEnd && freeWeekEnd == 0L) {
                Text(
                    "A plan you subscribe to renews automatically until you cancel — cancel anytime and it stays active to the end of the period you've paid for. A plan from a code or gift runs for its set time and doesn't renew; Google Play subscriptions are cancelled in Google Play.",
                    color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
            SettingsItem(
                emoji = "📷",
                title = "Scan or enter an invite",
                value = "Got a QR code or invite code? We'll take you to the right place",
                accentColor = PurpleLight,
                onClick = { showScanInvite = true }
            )
            // Codes redeem onto the HolySteps account (Teen Mode too); never in a Kids Profile.
            if (com.holysteps.app.data.RedeemEntry.shown(kids = com.holysteps.app.data.KidsMode.active)) SettingsItem(
                emoji = "🎁",
                title = "Redeem a code",
                value = "Gift or access code",
                accentColor = PurpleLight,
                onClick = { showRedeemDialog = true }
            )
            // The account this phone is signed in to. An admin needs it to give access to the right account (a
            // reinstall starts a new one), so it can be read here and copied in one tap.
            if (state.accountUid.isNotBlank() && !com.holysteps.app.data.KidsMode.active) {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                SettingsItem(
                    emoji = "🆔",
                    title = "Account ID",
                    value = state.accountUid.take(12) + "… · tap to copy",
                    accentColor = TextMuted,
                    onClick = {
                        runCatching {
                            ctx.getSystemService(android.content.ClipboardManager::class.java)
                                ?.setPrimaryClip(android.content.ClipData.newPlainText("HolySteps account ID", state.accountUid))
                            android.widget.Toast.makeText(ctx, com.holysteps.app.i18n.tr("Account ID copied. Send it to HolySteps to have access added to this account."), android.widget.Toast.LENGTH_LONG).show()
                        }
                    }
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("💳", "Plans and pricing", "What's free, what each plan adds, and how paying works", PurplePrimary, onClick = { onNavigate("pricing") })
        }
        // "Give 30 days, get 30 days": the referral link (server: growth.ts).
        Spacer(Modifier.height(6.dp))
        ReferralCard(signedIn = state.firebaseUid.isNotBlank(), onOpenFamily = if (state.user.contentMode.isFaith) ({ onNavigate("faith_family") }) else null)
        // My Faith Family (teens: "My groups"); hidden in a Kids profile and when the owner's switch is off.
        if (com.holysteps.app.data.FaithFamilyFlag.on && !com.holysteps.app.data.KidsMode.active &&
            (state.user.contentMode.isFaith || com.holysteps.app.data.TeenMode.isTeen)) {
            Spacer(Modifier.height(8.dp))
            Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                SettingsItem("👪", if (com.holysteps.app.data.TeenMode.isTeen) "My groups" else "My Faith Family", "", PurplePrimary, onClick = { onNavigate("faith_family") })
            }
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 0) {
        SectionHeader("Account")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Teen Mode: no account and no HolySteps backup (Phase 1). What Teen Mode is, and plans with a parent's OK.
            if (com.holysteps.app.data.TeenMode.isTeen) {
                SettingsItem("🛡", "Teen Mode", "What's in Teen Mode, and how we keep it private", PurplePrimary, onClick = { onNavigate("teen_mode") })
                SettingsItem("💳", "Plans", "Through Google Play, with a parent's OK, or a Family plan seat", PurplePrimary, onClick = { onNavigate("teen_plans") })
            } else run {
                val acct by com.holysteps.app.data.Account.status.collectAsState()
                val ctx = androidx.compose.ui.platform.LocalContext.current
                LaunchedEffect(Unit) { com.holysteps.app.data.Account.refresh(ctx) }
                // Accounts are made automatically (owner decision, Dec 17); username sign-in isn't offered in this
                // version, so the row shows only for a username an older version left on this phone.
                if (acct.signedIn || acct.sessionEnded) SettingsItem("👤", "Account & sign out",
                    when {
                        acct.signedIn -> "Signed in as ${acct.username}"
                        acct.sessionEnded -> "Signed out. Tap to sign in again"
                        else -> "Sign in to bring your data to any phone, still private"
                    }, PurplePrimary, onClick = { onNavigate("account") })
            }
            run {
                val band by com.holysteps.app.data.TeenMode.band.collectAsState()
                var showAge by rememberSaveable { mutableStateOf(false) }
                if (band == null && com.holysteps.app.data.FirstRun.install(androidx.compose.ui.platform.LocalContext.current) == com.holysteps.app.data.FirstRunMigration.Install.EXISTING)
                    SettingsItem("🛡", "Age group", "Set it once so HolySteps fits you. Only your age group is kept", PurplePrimary, onClick = { showAge = true })
                if (showAge) AgeGroupDialog(onDone = { showAge = false })
            }
            if (!com.holysteps.app.data.TeenMode.isTeen) SettingsItem("🔒", "Backup & restore", "On this phone and in your own cloud, locked with your recovery code", PurplePrimary, onClick = { onNavigate("backup") })

            SettingsItem("💻", "Link a computer", "See your HolySteps in your computer's browser. Your data goes straight there, not through our server", PurplePrimary, onClick = { onNavigate("link_computer") })
            SettingsItem("📦", "Bring your data", "Coming from another app? Bring your periods, journal, baby log or streak with you", PurplePrimary, onClick = { onNavigate("bring_data") })
            run {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                var showLang by rememberSaveable { mutableStateOf(false) }
                LaunchedEffect(profileTarget) {
                    if (profileTarget == ProfileTarget.LANGUAGE) {
                        showLang = true
                        SubTabRequest.profileTarget = null
                    }
                }
                val choice = remember(showLang) { com.holysteps.app.i18n.I18n.choice(ctx) }
                SettingsItem("🌐", "Language", choice.label, PurplePrimary, onClick = { showLang = true })
                if (showLang) {
                    val choices = com.holysteps.app.i18n.I18n.selectableChoices
                    ChoiceDialog(
                        title = "Language",
                        options = choices.map {
                            when {
                                it == com.holysteps.app.i18n.I18n.Choice.SYSTEM -> "Automatic (the phone's language)"
                                else -> it.label
                            }
                        },
                        selected = choices.indexOf(choice),
                        onPick = { i ->
                            showLang = false
                            val picked = choices[i]
                            if (picked != choice) {
                                com.holysteps.app.i18n.I18n.setChoice(ctx, picked)
                                // Bible/content language is a separate choice below; never overwrite it when UI language changes.
                                (ctx as? android.app.Activity)?.recreate()
                            }
                        },
                        onDismiss = { showLang = false }
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // ── Appearance — light/dark theme switch ───────────────────────────
        }
        if (profileTab == 2) {
        SectionHeader("Appearance")
        Column(modifier = Modifier.padding(horizontal = 20.dp)) {
            ThemeModeToggle(current = state.themeMode, onSelect = { viewModel.setThemeMode(it) })
            Spacer(Modifier.height(14.dp))
            VoicePaceToggle(state.user.contentMode.isFaith)
        }
        Spacer(Modifier.height(10.dp))
        if (!com.holysteps.app.data.TeenMode.isTeen) {
            var choosingArea by remember { mutableStateOf(false) }
            fun areaName(area: Persona) = when {
                area == Persona.UNSET -> "All tabs"
                area == Persona.MENS_HEALTH || area == Persona.CYCLE -> when (state.user.gender) {
                    UserGender.UNSET -> "Wellness"
                    UserGender.MALE -> Persona.MENS_HEALTH.label + " only"
                    UserGender.FEMALE -> Persona.CYCLE.label + " only"
                }
                else -> area.label + " only"
            }
            SettingsItem("📱", "Show in the app", areaName(focused), PurplePrimary, onClick = { choosingArea = !choosingArea })
            EditHomeButton(state.user.contentMode.isFaith, focused != Persona.UNSET)
            if (choosingArea) {
                val health = if (state.user.gender == com.holysteps.app.data.UserGender.MALE) Persona.MENS_HEALTH else Persona.CYCLE
                listOfNotNull(Persona.UNSET, Persona.FITNESS, health, Persona.FAITH.takeIf { state.user.contentMode.isFaith }).forEach { area ->
                    SettingsItem(if (focused == area) "✓" else "○", areaName(area), "", PurplePrimary, onClick = { choosingArea = false; onFocus(area) })
                }
            }
        }
        val widgetFaith = state.user.contentMode.isFaith && com.holysteps.app.data.Plan.FAITH in state.user.runningPlans()
        val widgetAnchor = remember { BringIntoViewRequester() }
        Column(Modifier.fillMaxWidth().bringIntoViewRequester(widgetAnchor)) {
            SectionHeader("Phone widgets")
            HomeWidgetSwitch(faith = widgetFaith)
        }
        LaunchedEffect(profileTarget) {
            if (profileTarget == ProfileTarget.WIDGET) {
                androidx.compose.runtime.withFrameNanos { }
                widgetAnchor.bringIntoView()
                SubTabRequest.profileTarget = null
            }
        }
        if (state.user.contentMode.isFaith && !com.holysteps.app.data.TeenMode.isTeen) FaithWidgetStudio(com.holysteps.app.data.Plan.FAITH in state.user.runningPlans()) { viewModel.showUpgrade(com.holysteps.app.data.UpgradeChoice.Widget) }
        Spacer(Modifier.height(10.dp))
        MotivationSetting(faith = widgetFaith)

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 1) {
        SectionHeader("Personal goals")
        Column(Modifier.padding(horizontal = 20.dp)) {
            VisionBoardLauncher(state) { show ->
                SettingsItem("🎯", "Vision Board", "View your goals", Color(0xFF8B5CF6), onClick = show)
            }
            VisionPinSwitch()
        }
        SectionHeader("About you")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem(if (isMale) "👨" else if (state.user.gender == UserGender.FEMALE) "👩" else "👤", "I am", if (isMale) "A man" else if (state.user.gender == UserGender.FEMALE) "A woman" else "Tap to choose",
                Color(0xFF14B8A6), onClick = { if (state.user.gender == UserGender.UNSET) showGenderDialog = true else showGenderLocked = true })
            SettingsItem("🎂", "Birth Year", if (state.user.birthYear > 0) "${state.user.birthYear}" else "Optional — helps pick content for your age",
                Color(0xFF14B8A6), onClick = { showBirthYearDialog = true })
            if (state.user.gender == UserGender.FEMALE) {
                SettingsItem(state.season().emoji, "Life Stage", state.season().label, Color(0xFF14B8A6),
                    onClick = { showLifeStageDialog = true })
            }
            if (state.user.gender == UserGender.FEMALE && state.user.lifeStage != com.holysteps.app.data.LifeStage.POSTMENOPAUSE) {
                SettingsItem("🌸", "Cycle Length", "${state.user.cycleLength} days", Color(0xFFEC4899),
                    onClick = { showCycleLenDialog = true })
                SettingsItem("📆", "Period Length", "${state.user.periodLength} days", Color(0xFFEC4899),
                    onClick = { showPeriodLenDialog = true })
            }
            val conditions = state.user.cycleConditions
            SettingsItem("🩺", "Wellness Profile",
                if (conditions.isEmpty()) "Optional — conditions you live with" else conditions.joinToString(", ") { it.label },
                Color(0xFFEC4899), onClick = { showHealthDialog = true })
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).defaultMinSize(minHeight = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Show all topics", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text("Ignore my age and life stage when choosing what to show", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
                Switch(checked = state.user.showAllContent, onCheckedChange = { viewModel.setShowAllContent(it) })
            }
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 1) {
        SectionHeader("Goals")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("👣", "Daily Step Goal", "${state.user.stepGoal} steps", PurplePrimary,
                onClick = { showStepGoalDialog = true })
            SettingsItem("📏", "Distance Units", "${state.user.distanceUnit.label} (${state.user.distanceUnit.short})", Color(0xFF06B6D4),
                onClick = { showDistanceDialog = true })
            // A weekly day of rest: streaks and the step goal rest too. Tapping steps through Off, Sunday, Saturday.
            val faithMode = state.user.contentMode.isFaith
            SettingsItem(
                if (faithMode) "🕊️" else "🌿", if (faithMode) "Sabbath Rest" else "Weekly Rest Day",
                when (state.user.sabbathDay) {
                    com.holysteps.app.data.DayPlan.SUNDAY -> "Sundays: streaks and the step goal rest"
                    com.holysteps.app.data.DayPlan.SATURDAY -> "Saturdays: streaks and the step goal rest"
                    else -> "Off · tap to choose Sunday or Saturday"
                },
                Color(0xFF8B5CF6),
                onClick = {
                    viewModel.setSabbathDay(when (state.user.sabbathDay) {
                        com.holysteps.app.data.DayPlan.SABBATH_OFF -> com.holysteps.app.data.DayPlan.SUNDAY
                        com.holysteps.app.data.DayPlan.SUNDAY -> com.holysteps.app.data.DayPlan.SATURDAY
                        else -> com.holysteps.app.data.DayPlan.SABBATH_OFF
                    })
                }
            )
            SettingsItem("💪", "Step Counter", if (state.stepsFromSensor) "Phone sensor" else if (state.hasStepSensor) "Off · allow Physical activity" else "Manual logging", GreenPrimary)
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 2) {
        SectionHeader("Faith and content")
        FaithContentSwitch(faithOn = state.user.contentMode.isFaith, onChange = { on ->
            viewModel.setContentMode(if (on) ContentMode.FAITH else ContentMode.WELLNESS)
        })
        Spacer(Modifier.height(10.dp))
        // Faith in Fitness: faith in walks and workouts only (Faith mode; Wellness already has none). Never locked.
        if (state.user.contentMode.isFaith) {
            FitnessFaithSetting(state.user.fitnessFaith) { viewModel.setFitnessFaith(it) }
            Spacer(Modifier.height(10.dp))
        }
        AiFeaturesSwitch(on = state.aiFeaturesOn, faith = state.user.contentMode.isFaith, onChange = { viewModel.setAiFeatures(it) })
        Spacer(Modifier.height(10.dp))
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.user.contentMode.isFaith) {
                val bibleNow = com.holysteps.app.data.Bible.KNOWN.firstOrNull { it.id == state.bibleTranslationId() }
                SettingsItem("📖", "Bible language", bibleNow?.let { "${it.language} · ${it.id}" } ?: "English", Color(0xFF0EA5E9),
                    onClick = { showBibleLangDialog = true })
                SettingsItem(state.user.faithStage.emoji, "Faith Walk", state.user.faithStage.label, Color(0xFFF59E0B),
                    onClick = { showFaithDialog = true })
                SettingsItem(state.user.faithTradition.emoji, "Faith Tradition", state.user.faithTradition.label, PurplePrimary,
                    onClick = { showTraditionDialog = true })
            }
            val currentVoiceId = state.narratorVoice()
            val currentVoiceName = VoicePacks.voiceById(currentVoiceId)?.name
                ?: "Grace"
            SettingsItem("🎙️", "Narrator", currentVoiceName, PurplePrimary, onClick = { showNarratorDialog = true })
            // Same row as the iPhone's Profile: the weekly sermon's day and its reminder.
            if (state.user.contentMode.isFaith) {
                val sermonSaved by com.holysteps.app.data.SermonWeek.settings.collectAsState()
                val sermon = sermonSaved ?: remember { com.holysteps.app.data.SermonWeek.load(profileContext) }
                val dayNames = listOf("Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays", "Sundays")
                SettingsItem("🎤", "Weekly sermon", "${dayNames[(sermon.day - 1).coerceIn(0, 6)]} · ${if (sermon.remind) "reminder on" else "no reminder"}",
                    PurplePrimary, onClick = { showSermonDialog = true })
                if (showSermonDialog) {
                    AlertDialog(
                        onDismissRequest = { showSermonDialog = false },
                        containerColor = SolidSurface,
                        title = { Text("Weekly sermon", color = TextPrimary) },
                        text = {
                            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                                Text("A new sermon comes each week on your sermon day.", color = TextMuted, fontSize = 13.sp)
                                Spacer(Modifier.height(8.dp))
                                dayNames.forEachIndexed { i, label ->
                                    val on = sermon.day == i + 1
                                    Row(
                                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                                            .background(if (on) PurplePrimary.copy(alpha = 0.2f) else Color.Transparent)
                                            .clickable { com.holysteps.app.data.SermonWeek.save(profileContext, sermon.copy(day = i + 1)) }
                                            .padding(12.dp)
                                    ) {
                                        Text(label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                        if (on) Text("✓", color = PurpleText, fontWeight = FontWeight.Bold)
                                    }
                                }
                                Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Remind me on my sermon day", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                                    Switch(checked = sermon.remind, onCheckedChange = { com.holysteps.app.data.SermonWeek.save(profileContext, sermon.copy(remind = it)) })
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showSermonDialog = false }) { Text("Close", color = TextMuted) } }
                    )
                }
            }
        }

        if (showNarratorDialog) {
            val currentVoiceId = state.narratorVoice()
            AlertDialog(
                onDismissRequest = { showNarratorDialog = false },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showNarratorDialog = false }) { Text("Close") }
                },
                title = { Text("Narrator voice", fontWeight = FontWeight.SemiBold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Applies to prayers, meditations, reflections, and Bible listening.",
                            color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(bottom = 4.dp))
                        VoicePacks.availableNarrators().forEach { v ->
                            val sel = currentVoiceId == v.id
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (sel) PurplePrimary.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable {
                                        viewModel.setSanctuaryVoice(v.id)
                                        SanctuaryEngine.setVoice(v.id)
                                        showNarratorDialog = false
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(v.name, color = if (sel) PurpleText else TextPrimary, fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal, fontSize = 14.sp)
                                    Text(v.description, color = TextMuted, fontSize = 12.sp)
                                }
                                if (sel) Text("✓", color = PurplePrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }
                    }
                }
            )
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 2) {
        SectionHeader("Reminders and routines")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("🔔", "Daily Reminder", state.user.reminderTime.label, PurplePrimary,
                onClick = { showReminderDialog = true })
            SettingsItem("⏰", "My reminders", "Drink water, move, bedtime and medicine", PurplePrimary,
                onClick = { onNavigate("my_reminders") })
            SettingsItem("🌙", "Learn my routines",
                if (!routinesOn) "Off" else (if (routineNudges) "On · reminders" else "On") + " · stays on this phone" + if (routineCount.isEmpty()) "" else " · ${routineCount.size} moments",
                PurplePrimary, onClick = { showRoutinesDialog = true })
            SettingsItem("🌙", "Do Not Disturb at bedtime",
                when { !dndOn -> "Off"; !dndAccess -> "On · tap to allow in Android settings"; else -> "On · with a sleep story at night, off in the morning" },
                PurplePrimary, onClick = {
                    when {
                        !dndOn -> { com.holysteps.app.data.BedtimeDnd.setEnabled(profileContext, true)
                            if (!dndAccess) runCatching { profileContext.startActivity(com.holysteps.app.data.BedtimeDnd.accessIntent()) } }
                        !dndAccess -> runCatching { profileContext.startActivity(com.holysteps.app.data.BedtimeDnd.accessIntent()) }
                        else -> com.holysteps.app.data.BedtimeDnd.setEnabled(profileContext, false)
                    }
                })
            SettingsItem("🎙️", "Sleep sounds with stories",
                if (autoListenOn) "On · logs snoring, talking and loud noises overnight when a sleep story starts · stays on this phone" else "Off",
                PurplePrimary, onClick = { if (autoListenOn) com.holysteps.app.data.NightSession.setAutoListen(false) else requestSleepMic() })
            SettingsItem("👣", "Step & streak nudges",
                if (dayNudgesOn) "On · at most one of each a day, never on rest days" else "Off",
                PurplePrimary, onClick = { com.holysteps.app.data.DayNudges.setEnabled(profileContext, !dayNudgesOn) })
            SettingsItem("🏅", "Step milestones",
                if (stepMilestonesOn) "On · at most one a day, with the research behind it" else "Off",
                PurplePrimary, onClick = { com.holysteps.app.data.StepMilestoneNotify.setEnabled(profileContext, !stepMilestonesOn) })
            SettingsItem("🍽️", "Walk after meals",
                if (mealWalk.enabled && mealWalk.activeMinutes().isNotEmpty()) "On · a short walk tip at the times you pick" else "Off",
                PurplePrimary, onClick = { showMealWalk = true })
            if (showMealWalk) MealWalkDialog(onDismiss = { showMealWalk = false })
            SettingsItem("📊", "Sunday reflection",
                if (sundayOn) "On · your week in one line, Sunday evening" else "Off",
                PurplePrimary, onClick = { com.holysteps.app.data.SundayReflection.setEnabled(profileContext, !sundayOn) })
            SettingsItem("🌅", "Morning stretch",
                if (morningStretchOn) "On · offered when you start moving in the morning" else "Off",
                PurplePrimary, onClick = { com.holysteps.app.data.MorningStretch.setEnabled(profileContext, !morningStretchOn) })
        }

        Spacer(Modifier.height(16.dp))

        }
        // Teen Mode (TEEN-CONTRACT §3): the safety circle, partner links and the site blocker are hidden, not offered and
        // then refused; a teen has no community, so there are no hidden people either.
        if (profileTab == 2 && !com.holysteps.app.data.TeenMode.isTeen) {
        SectionHeader("People and safety")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("🛡️", "Safety circle", "Family and friends can follow your walk and get your SOS", PurplePrimary, onClick = { onNavigate("safety") })
            SettingsItem("🤝", "Accountability partner", "Someone to look out for you, and you for them", PurplePrimary, onClick = { onNavigate("freedom_partner") })
            if (com.holysteps.app.blocker.SiteBlocker.available) {
                SettingsItem("🛡️", "Site blocking", "Make harmful sites harder to reach on this phone", PurplePrimary, onClick = { onNavigate("freedom_block") })
            }
            if (state.hiddenPeople.isNotEmpty()) {
                var showHidden by rememberSaveable { mutableStateOf(false) }
                SettingsItem("🙈", "Hidden people (${state.hiddenPeople.size})", "People whose posts you chose not to see", PurplePrimary, onClick = { showHidden = true })
                if (showHidden) com.holysteps.app.ui.components.HiddenPeopleDialog(state.hiddenPeople, onShowAgain = { viewModel.showPersonAgain(it) }, onDismiss = { showHidden = false })
            }
        }

        Spacer(Modifier.height(16.dp))

        }
        // Rings and watches sit with "You" (about you, goals): each Profile tab keeps to at most four sections.
        if (profileTab == 1) {
        SectionHeader("Devices")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("⌚", "Rings & watches", "Oura, Galaxy Watch, Garmin, Pixel Watch, Fitbit and more", PurplePrimary, onClick = { onNavigate("health_connect") })
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 3) {
        // Getting help (WCAG 3.2.6: in the same place every time): the help center, an email, and the encrypted report.
        // There is no phone line, so nothing here says "call".
        SectionHeader("Help & support")
        val diagScope = androidx.compose.runtime.rememberCoroutineScope()
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("❓", SupportLinks.HELP_CENTER, SupportLinks.HELP_CENTER_SUB, PurplePrimary, onClick = {
                runCatching { profileContext.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(SupportLinks.HELP_CENTER_URL))) }
            })
            SettingsItem("✉️", SupportLinks.EMAIL, com.holysteps.app.data.SupportDiagnostics.EMAIL_SUB, PurplePrimary, onClick = {
                diagScope.launch {
                    val text = com.holysteps.app.data.SupportDiagnostics.summary(com.holysteps.app.data.SupportDiagnostics.collect(profileContext))
                    val ok = runCatching { profileContext.startActivity(com.holysteps.app.data.SupportDiagnostics.emailIntent(text)) }.isSuccess
                    if (!ok) android.widget.Toast.makeText(profileContext, com.holysteps.app.i18n.tr(SupportLinks.NO_MAIL_APP), android.widget.Toast.LENGTH_LONG).show()
                }
            })
            SettingsItem("📋", com.holysteps.app.data.SupportDiagnostics.COPY, com.holysteps.app.data.SupportDiagnostics.COPY_SUB, PurplePrimary, onClick = {
                diagScope.launch {
                    val text = com.holysteps.app.data.SupportDiagnostics.summary(com.holysteps.app.data.SupportDiagnostics.collect(profileContext))
                    val cm = profileContext.getSystemService(android.content.ClipboardManager::class.java)
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("HolySteps diagnostic summary", text))
                    android.widget.Toast.makeText(profileContext, com.holysteps.app.i18n.tr(com.holysteps.app.data.SupportDiagnostics.COPIED), android.widget.Toast.LENGTH_LONG).show()
                }
            })
            SettingsItem("🛟", "Share with support", SupportLinks.REPORT_SUB, PurplePrimary, onClick = { showSupportReport = true })
            // Support ID (linked usage details): only while it is on. Tapping copies it without spaces.
            val linkedSupportId by com.holysteps.app.data.LinkedUsage.supportId.collectAsState()
            linkedSupportId?.let { sid ->
                SettingsItem("🆔", com.holysteps.app.ui.screens.LinkedUsageText.SUPPORT_ID + ": " + sid, com.holysteps.app.ui.screens.LinkedUsageText.SUPPORT_ID_SUB, PurplePrimary, onClick = {
                    val cm = profileContext.getSystemService(android.content.ClipboardManager::class.java)
                    cm?.setPrimaryClip(android.content.ClipData.newPlainText("HolySteps support ID", sid.replace(" ", "")))
                    android.widget.Toast.makeText(profileContext, com.holysteps.app.i18n.tr(com.holysteps.app.ui.screens.LinkedUsageText.COPIED), android.widget.Toast.LENGTH_LONG).show()
                })
            }
        }
        Spacer(Modifier.height(16.dp))
        SectionHeader("Talking with HolySteps support?")
        SupportCodeCard()
        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 3) {
        SectionHeader("About")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("💡", "How HolySteps works", "Every feature explained", PurplePrimary, onClick = { onNavigate(Screen.HowItWorks.route) })
            UpdateButton(onClick = { onNavigate(Screen.AppUpdate.route) })
            SettingsItem("🤝", "Our promises to you", "Billing and cancelling in plain words", PurplePrimary, onClick = { onNavigate("trust") })
            SettingsItem("📋", "Terms of Service", "", TextMuted, onClick = { onNavigate("legal/terms") })
            SettingsItem("🔒", "Privacy Policy", "", TextMuted, onClick = { onNavigate("legal/privacy") })
            SettingsItem("🏛️", "Imprint", "Legal notice (Impressum)", TextMuted, onClick = { onNavigate("imprint") })
        }

        Spacer(Modifier.height(16.dp))

        }
        if (profileTab == 0) {
        SectionHeader("Your data")
        Column(modifier = Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsItem("🛡️", "Privacy", "Consents, usage counts and the app lock", PurplePrimary, onClick = { onNavigate("local_privacy") })
            // Download my data (OWN-BACKUP-CONTRACT §6): a readable zip made on this phone, saved or shared where they choose.
            var movingPhone by androidx.compose.runtime.remember { mutableStateOf(false) }
            if (!com.holysteps.app.data.TeenMode.isTeen) SettingsItem("📲", "Transfer between phones", "Copy data by QR code on the same Wi-Fi", PurplePrimary, onClick = { movingPhone = true })
            if (movingPhone) PhoneMoveDialog { movingPhone = false }
            var showDownload by rememberSaveable { mutableStateOf(false) }
            SettingsItem("📥", OwnBackupText.DOWNLOAD, "Spreadsheets and JSON of what HolySteps keeps on this phone", PurplePrimary, onClick = { showDownload = true })
            if (showDownload) DownloadMyDataDialog(onDismiss = { showDownload = false })
            SettingsItem("📈", "Your rhythms", "What HolySteps has learned about your days, on this phone, and your controls", PurplePrimary, onClick = { onNavigate("rhythms") })
            SettingsItem("🗺️", "Map privacy", "Hide the start, end and private places on walks you share", PurplePrimary, onClick = { onNavigate("map_privacy") })
            CrashReportsSwitch()
            FaithConsentSetting()
            SettingsItem(
                "🗑️", "Delete my account",
                if (deletion is AccountDeletion.Status.Done) "Account deleted" else "Erase my data from HolySteps",
                Warning, onClick = { showDeleteDialog = true }
            )
        }

        }
        Spacer(Modifier.height(100.dp))
    }
}

@Composable
private fun ProfileStat(emoji: String, value: String, label: String, modifier: Modifier) {
    // Sits on the photo card: the icon and number in a small frosted tile, the label under it.
    Column(modifier.semantics(mergeDescendants = true) {}, horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x59140C18))
                .border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(emoji, fontSize = 18.sp, color = Color(0xFFF1D7A8))
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun NumberEditDialog(
    title: String,
    current: Int,
    range: IntRange,
    step: Int,
    suffix: String,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var value by remember { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("$value $suffix", color = PurpleText, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (value - step >= range.first) value -= step }) {
                        Text("−", color = PurplePrimary.readable(), fontSize = 24.sp)
                    }
                    Slider(
                        value = value.toFloat(),
                        onValueChange = { value = (it / step).toInt() * step },
                        valueRange = range.first.toFloat()..range.last.toFloat(),
                        steps = (range.last - range.first) / step - 1,
                        colors = SliderDefaults.colors(thumbColor = PurplePrimary, activeTrackColor = PurplePrimary),
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { if (value + step <= range.last) value += step }) {
                        Text("+", color = PurplePrimary.readable(), fontSize = 24.sp)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }) {
                Text("Save", color = PurplePrimary.readable(), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextMuted)
            }
        },
        containerColor = SolidSurface
    )
}

@Composable
private fun ThemeModeToggle(current: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
            .padding(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ThemeModeOption("🌙", "Dark", ThemeMode.DARK, current, onSelect)
            ThemeModeOption("🌊", "Sea", ThemeMode.SEA, current, onSelect)
        }
        // Flagship Executive Redesign — Canvas themes (replaces the retired Light and Pearl)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ThemeModeOption("🖤", "Canvas Dark", ThemeMode.CANVAS_DARK, current, onSelect)
            ThemeModeOption("🤍", "Canvas Light", ThemeMode.CANVAS_LIGHT, current, onSelect)
        }
    }
}

@Composable
private fun RowScope.ThemeModeOption(
    emoji: String,
    label: String,
    mode: ThemeMode,
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val selected = mode == current
    Row(
        modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) HarmonyGoldButton else Color.Transparent)
            .clickable { onSelect(mode) }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(emoji, fontSize = 13.sp)
        Spacer(Modifier.width(4.dp))
        Text(
            label,
            color = if (selected) HarmonyOnGold else TextMuted,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/** The on/off switch for Faith content. Flipping it never deletes anything: streaks, journal entries and plans are kept. */
@Composable
private fun FaithContentSwitch(faithOn: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BgSurface)
                .border(1.dp, if (faithOn) HarmonyGoldEdge.copy(alpha = 0.55f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable { onChange(!faithOn) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(if (faithOn) "✝️" else "🌿", fontSize = 24.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Faith content", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (faithOn) "On: Bible journeys, prayer, Christian music and faith coaching."
                    else "Off: no Bible, prayer or Christian content anywhere in the app.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            Switch(checked = faithOn, onCheckedChange = onChange)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Switching never deletes anything. Your streaks, journal and plans are kept and come back if you switch again.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp
        )
    }
}

@Composable
private fun SettingsItem(emoji: String, title: String, value: String, accentColor: Color, onClick: () -> Unit = {}) {
    // A short value (a number, a setting) sits on the right; a description sits under the title,
    // so long text never squeezes the title or wraps into the middle of the row.
    val asSubtitle = value.length > 18
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .background(HarmonyGoldButton.copy(alpha = 0.10f), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            // One accent: a gold line icon in place of the emoji.
            com.holysteps.app.ui.components.EmojiLineIcon(emoji, tint = GoldText, size = 18.dp)
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp)
            if (asSubtitle) Text(value, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
        if (!asSubtitle && value.isNotEmpty()) Text(value, color = TextMuted, fontSize = 12.sp, maxLines = 1)
        Text("›", color = TextMuted, fontSize = 18.sp)
    }
}


/**
 * "Delete my account": immediate and permanent (AccountDeletion). Before it's confirmed, a reminder that a Google Play
 * subscription must be canceled in Google Play, with a link there. Once the request is on record this phone is signed
 * out and its data erased: when the person taps OK, or by itself a few seconds later.
 */
@Composable
private fun DeleteAccountDialog(
    status: AccountDeletion.Status,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    onManageSubscriptions: () -> Unit,
    onErase: () -> Unit,
) {
    val done = status as? AccountDeletion.Status.Done
    val erases = done != null && AccountDeletion.signsOut(done.outcome)
    if (erases) LaunchedEffect(done) { kotlinx.coroutines.delay(6_000); onErase() }
    AlertDialog(
        onDismissRequest = { if (erases) onErase() else onDismiss() },
        containerColor = SolidSurface,
        title = { Text(if (done == null) "Delete my account?" else if (done.outcome == AccountDeletion.Outcome.RECORDED) "Request received" else "Account deleted", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (done != null) {
                    Text(AccountDeletion.message(done.outcome), color = TextMuted, fontSize = 14.sp)
                } else {
                    Text("Your account is deleted right away and this can't be undone: your profile, posts, group memberships, encrypted backups and redeemed-code links are erased from our servers, and this phone is signed out and its HolySteps data erased. Payment records the law requires us to keep stay, without your name or email.", color = TextMuted, fontSize = 14.sp)
                    Text("Deleting your account doesn't cancel a Google Play subscription. Cancel it first in Google Play → Payments & subscriptions.", color = TextMuted, fontSize = 13.sp)
                    TextButton(onClick = onManageSubscriptions, contentPadding = PaddingValues(0.dp)) {
                        Text("Manage subscriptions in Google Play", color = PurpleText, fontWeight = FontWeight.SemiBold)
                    }
                    if (status is AccountDeletion.Status.Failed) Text(status.message, color = Warning, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            if (erases) TextButton(onClick = onErase) { Text("Done", color = PurpleText) }
            else TextButton(onClick = onConfirm, enabled = status !is AccountDeletion.Status.Sending) {
                Text(if (status is AccountDeletion.Status.Sending) "Deleting your account…" else "Delete now", color = Warning, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { if (!erases) TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun ChoiceDialog(title: String, options: List<String>, selected: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            // Long lists (30 Bible languages) scroll inside the dialog.
            Column(Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState())) {
                options.forEachIndexed { i, label ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (i == selected) PurplePrimary.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { onPick(i) }
                            .padding(12.dp)
                    ) {
                        Text(label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        if (i == selected) Text("✓", color = PurpleText, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) } }
    )
}

/** Multi-select variant of ChoiceDialog — options can be toggled independently
 *  rather than being mutually exclusive (conditions commonly co-occur). */
@Composable
private fun MultiChoiceDialog(
    title: String, subtitle: String? = null, options: List<String>, selected: Set<Int>,
    onToggle: (Int) -> Unit, onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column {
                if (subtitle != null) {
                    Text(subtitle, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                    Spacer(Modifier.height(10.dp))
                }
                options.forEachIndexed { i, label ->
                    val isSel = i in selected
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                            .background(if (isSel) PurplePrimary.copy(alpha = 0.2f) else Color.Transparent)
                            .clickable { onToggle(i) }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text(if (isSel) "✓" else "", color = PurpleText, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done", color = PurplePrimary.readable(), fontWeight = FontWeight.Bold) } }
    )
}

/** Entry point for an admin-issued comp/gift code (see FirebaseRepository.
 *  redeemLicenseCode) — typed or scanned, matching JoinByCodeDialog's own
 *  "Scan QR code instead" pattern for the group invite codes. Closes itself
 *  shortly after a successful redemption; stays open on any failure so the
 *  person can fix a typo or try a different code. */
@Composable
internal fun RedeemCodeDialog(viewModel: AppViewModel, state: AppState, onDismiss: () -> Unit, initialCode: String = "") {
    var code by remember { mutableStateOf(initialCode) }
    var showScanner by remember { mutableStateOf(false) }
    val succeeded = state.licenseRedeemMessage == "Full access unlocked! 🎉"

    // Never leave a stale "unlocked" / error line behind for the next time this dialog opens, even when the
    // dialog disappears abruptly (e.g. the paywall that hosts it closes the moment access is granted).
    DisposableEffect(Unit) { onDispose { viewModel.clearLicenseRedeemMessage() } }

    LaunchedEffect(succeeded) {
        if (succeeded) {
            kotlinx.coroutines.delay(1100)
            viewModel.clearLicenseRedeemMessage()
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = { viewModel.clearLicenseRedeemMessage(); onDismiss() },
        containerColor = SolidSurface,
        title = { Text("Redeem a code", color = TextPrimary) },
        text = {
            Column {
                Text("Have a license key or QR code from HolySteps? Type the key, or scan the QR code.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(modifier = Modifier.focusOnOpen(), 
                    value = code,
                    onValueChange = { code = it.uppercase(); viewModel.clearLicenseRedeemMessage() },
                    label = { Text("License key") },
                    placeholder = { Text("GIFT-XXXXXXXXXXXX", color = TextMuted) },
                    singleLine = true,
                    enabled = !state.licenseRedeeming,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
                TextButton(onClick = { showScanner = true }, enabled = !state.licenseRedeeming) {
                    Text("Scan QR code instead", color = PurpleText, fontSize = 13.sp)
                }
                state.licenseRedeemMessage?.let { msg ->
                    Spacer(Modifier.height(4.dp))
                    Text(msg, color = if (succeeded) Color(0xFF34D399) else Color(0xFFFCD34D), fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (code.isNotBlank()) viewModel.redeemLicenseCode(code) },
                enabled = !state.licenseRedeeming && code.isNotBlank()
            ) {
                Text(if (state.licenseRedeeming) "Checking…" else "Redeem", color = PurpleText, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.clearLicenseRedeemMessage(); onDismiss() }) { Text("Cancel", color = TextMuted) }
        }
    )
    if (showScanner) {
        QrScannerDialog(
            // Scanning is a deliberate act, so a scanned key is redeemed straight away (typing still needs the button).
            onResult = { scanned ->
                val key = normalizeLicenseCode(scanned)
                code = key
                showScanner = false
                viewModel.redeemLicenseCode(key)
            },
            onDismiss = { showScanner = false },
            hint = "Point your camera at the license QR code"
        )
    }
}

/** Each of the four plans that is running, with its end date (Complete as one line when all four end together). */
@Composable
private fun PlanEndItems(state: AppState, running: Set<com.holysteps.app.data.Plan>, now: Long, onRenew: () -> Unit) {
    if (running.isEmpty()) return
    val context = androidx.compose.ui.platform.LocalContext.current
    // A Couple, Family or Church plan: its name, how many places are used, and the code to share with the others.
    state.sharedPlan?.let { sp ->
        SettingsItem(
            emoji = if (sp.seats == 2) "💞" else "👨‍👩‍👧",
            title = sp.title,
            value = "${sp.seatsUsed} of ${sp.seats} places used" + if (sp.placesLeft > 0) " · tap to share the code" else "",
            accentColor = GoldPrimary,
            onClick = {
                if (sp.placesLeft > 0) context.startActivity(android.content.Intent.createChooser(
                    android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain").putExtra(android.content.Intent.EXTRA_TEXT,
                        com.holysteps.app.i18n.tr("Here's our HolySteps ${sp.name} plan code: ${sp.code}\nOpen HolySteps, go to Profile → Redeem a code, and enter it.\nGet the app: ${com.holysteps.app.data.AppLinks.shareUrl("plan_code")}")),
                    null)) else onRenew()
            }
        )
    }
    val ends = state.user.planEnds
    val all = Plan.entries
    // A plan granted to the account (admin console or a license code) says "Gift", never that it was paid for.
    val acct = remember(ends) { runCatching { com.holysteps.app.data.LocalAccount.read(context) }.getOrNull() }
    fun gift(p: com.holysteps.app.data.Plan) = acct != null && com.holysteps.app.data.AccountPass.isGift(acct, p)
    @Composable
    fun color(end: Long) = if (PlanPresentation.endingSoon(end, now)) Warning else GoldPrimary
    val end = PlanPresentation.completeEnd(running, ends)
    if (end != null) {
        val trial = com.holysteps.app.data.FreeWeek.isFreeWeekEnd(state.user.trialUsedAt, end)
        SettingsItem(emoji = "👑", title = if (trial) "Free week: all four plans" else "Complete: all four plans", value = PlanPresentation.profileDetail(end, now, !trial && all.all { gift(it) }), accentColor = color(end), onClick = onRenew)
    } else {
        // The other spouse's plan (Cycle for him, Wellness for her) isn't listed: it's theirs to use.
        all.filter { it in running && !state.user.planIsForOthers(it) }.forEach { p ->
            val trial = com.holysteps.app.data.FreeWeek.isFreeWeekEnd(state.user.trialUsedAt, ends[p])
            val detail = if (trial) com.holysteps.app.data.FreeWeek.badge(ends[p]) else PlanPresentation.profileDetail(ends[p], now, gift(p))
            SettingsItem(emoji = p.emoji, title = "${state.user.nameOf(p)} plan", value = detail, accentColor = color(ends[p]), onClick = onRenew)
        }
    }
}

/** Home-screen widget on/off. On also offers to place it; off removes it from the home screen. Follows Faith mode on its own. */
@Composable
private fun HomeWidgetSwitch(faith: Boolean) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val on by remember { context.holyDataStore.data.map { com.holysteps.app.data.ScriptureWidget.isEnabled(it) } }.collectAsState(initial = true)
    var placed by remember { mutableIntStateOf(com.holysteps.app.data.ScriptureWidget.placedCount(context)) }
    var note by remember { mutableStateOf<String?>(null) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val o = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) placed = com.holysteps.app.data.ScriptureWidget.placedCount(context)
        }
        lifecycle.addObserver(o); onDispose { lifecycle.removeObserver(o) }
    }
    fun set(v: Boolean) = scope.launch {
        val offered = com.holysteps.app.data.ScriptureWidget.setEnabled(context, v)
        placed = com.holysteps.app.data.ScriptureWidget.placedCount(context)
        note = when {
            !v -> null
            offered -> null
            placed == 0 -> "To add it: touch and hold an empty spot on your home screen, tap Widgets, and choose HolySteps."
            else -> null
        }
    }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BgSurface)
                .border(1.dp, if (on) HarmonyGoldEdge.copy(alpha = 0.55f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable { set(!on) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📱", fontSize = 24.sp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Home screen widget", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    (if (faith) "A verse for your morning, afternoon and evening." else "A reflection for your morning, afternoon and evening.") +
                        when { !on -> " Off." ; placed > 0 -> " On your home screen." ; else -> " Not placed yet." },
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            Switch(checked = on, onCheckedChange = { set(it) })
        }
        if (on && placed == 0) {
            Spacer(Modifier.height(6.dp))
            Text(
                note ?: "Tap to add it to your home screen.",
                color = PurplePrimary.readable(), fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.clickable { if (!com.holysteps.app.data.ScriptureWidget.requestPin(context)) note = "To add it: touch and hold an empty spot on your home screen, tap Widgets, and choose HolySteps." }
            )
        }
        Spacer(Modifier.height(6.dp))
        if (faith) Text(
            "It follows your Faith content setting by itself: with Faith off it shows reflections, never Bible text.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp
        )
    }
}

/** "Use AI features": one switch for everything an AI writes, with plain words about what it covers. */
/** The faith-information consent (Connecticut, FaithDataConsent): shows whether it's given, and takes it back. */
@Composable
private fun FaithConsentSetting() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var given by remember { mutableStateOf(com.holysteps.app.data.FaithDataConsent.given(ctx)) }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .clickable(enabled = given) { com.holysteps.app.data.FaithDataConsent.withdraw(ctx); given = false }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(com.holysteps.app.data.FaithDataConsent.SETTING, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(if (given) com.holysteps.app.data.FaithDataConsent.SETTING_ON else com.holysteps.app.data.FaithDataConsent.SETTING_OFF,
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

/** "Send crash reports" (Your data): off unless the person turns it on; always off in Teen Mode (CrashReports). */
@Composable
private fun CrashReportsSwitch() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val teen = com.holysteps.app.data.TeenMode.isTeen
    var on by remember { mutableStateOf(com.holysteps.app.data.CrashReports.choice(ctx) == true) }
    var confirming by remember { mutableStateOf(false) }
    fun change(value: Boolean) {
        if (teen) return
        if (value) confirming = true
        else {
            on = false
            com.holysteps.app.data.CrashReports.set(ctx, false)
        }
    }
    if (confirming && !teen) AlertDialog(
        onDismissRequest = { confirming = false },
        title = { Text(com.holysteps.app.data.CrashReports.TITLE) },
        text = { Text(com.holysteps.app.data.CrashReports.BODY) },
        confirmButton = { TextButton(onClick = {
            confirming = false
            com.holysteps.app.data.CrashReports.set(ctx, true)
            on = true
        }) { Text(com.holysteps.app.data.CrashReports.YES) } },
        dismissButton = { TextButton(onClick = { confirming = false }) { Text(com.holysteps.app.data.CrashReports.NO) } }
    )
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .clickable(enabled = !teen) { change(!on) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(com.holysteps.app.data.CrashReports.SETTING, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(when { teen -> com.holysteps.app.data.CrashReports.SETTING_TEEN; on -> com.holysteps.app.data.CrashReports.SETTING_ON; else -> com.holysteps.app.data.CrashReports.SETTING_OFF },
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Switch(checked = on && !teen, enabled = !teen, onCheckedChange = { change(it) })
    }
}

@Composable
private fun AiFeaturesSwitch(on: Boolean, faith: Boolean, onChange: (Boolean) -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(BgSurface)
                .border(1.dp, if (on) HarmonyGoldEdge.copy(alpha = 0.55f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                .clickable { onChange(!on) }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Use smart features", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    if (on) (if (faith) "On: Faith Chat answers what you type (with a plan). The daily reflection, coach notes and walk check are always written on your phone." else "On: Coach Chat answers what you type (with a plan). The daily insight, coach notes and walk check are always written on your phone.")
                    else "Off: chat doesn't run, and nothing you write is sent to the service. Reflections are written on your phone either way.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
            Switch(checked = on, onCheckedChange = onChange)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Grace and Michael, the narrators, are computer voices.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp
        )
    }
}




/**
 * For support by email: a one-time 6-digit code (with the member number) the person gives HolySteps support, so the
 * admin can find their account and know the person really has this phone. Lasts 15 minutes and works once. There is
 * no phone line, so nothing here says "call".
 */
@Composable
private fun SupportCodeCard() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf<com.holysteps.app.data.WebCheckout.SupportCode?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        val c = code
        if (c != null && c.expiresAt > System.currentTimeMillis()) {
            Text("Give this code to the person helping you:", color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(c.code.chunked(3).joinToString(" "), color = TextPrimary, fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
            Text("Works once, until ${java.text.SimpleDateFormat("h:mm a", java.util.Locale.US).format(java.util.Date(c.expiresAt))}. HolySteps will never ask for your password.",
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 6.dp))
        } else {
            Text("Get a one-time code to give HolySteps support, so we know it's really you.", color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        }
        error?.let { Text(it, color = Color(0xFFEF4444), fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp)) }
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(PurplePrimary.copy(alpha = 0.16f))
                .clickable(enabled = !busy) {
                    busy = true; error = null
                    scope.launch {
                        val r = com.holysteps.app.data.WebCheckout.supportCode()
                        if (r != null) code = r else error = "Couldn't get a code. Check you're online and try again."
                        busy = false
                    }
                }.heightIn(min = 46.dp).padding(12.dp),
            contentAlignment = Alignment.Center
        ) { Text(if (busy) "Getting a code…" else if (code != null) "Get a new code" else "Get a support code", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
    }
}

/** The Update control in Profile: a real button, filled and gold when a new version is waiting, so it's seen. */
@Composable
private fun UpdateButton(onClick: () -> Unit) {
    val status by com.holysteps.app.data.AppUpdater.status.collectAsState()
    val ready = status is com.holysteps.app.data.UpdateStatus.Available || status is com.holysteps.app.data.UpdateStatus.ViaPlayStore ||
        status is com.holysteps.app.data.UpdateStatus.Downloading || status is com.holysteps.app.data.UpdateStatus.Verifying ||
        status is com.holysteps.app.data.UpdateStatus.NeedsInstallPermission || status is com.holysteps.app.data.UpdateStatus.ReadyToInstall
    val label = if (ready) "Update now" else "Check for updates"
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(14.dp),
        colors = if (ready) ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
            else ButtonDefaults.buttonColors(containerColor = BgSurface, contentColor = TextPrimary),
        border = if (ready) null else androidx.compose.foundation.BorderStroke(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f))
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(updateRowSummary(), fontSize = 12.sp, color = LocalContentColor.current.copy(alpha = 0.85f))
        }
    }
}


/** Profile: how fast Grace and the other recorded voices speak (the Bible reader has its own speed). */
@Composable
private fun VoicePaceToggle(faith: Boolean) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var chosen by remember { mutableStateOf(com.holysteps.app.audio.VoicePace.choice) }
    val rate = com.holysteps.app.audio.VoicePace.current
    Text("Voice pace", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    if (faith) Text("How fast Grace and the other voices speak. The Bible reader has its own speed.", color = TextMuted, fontSize = 12.sp)
    Spacer(Modifier.height(8.dp))
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.24f), RoundedCornerShape(16.dp)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        com.holysteps.app.audio.VoicePace.Choice.entries.forEach { c ->
            val on = chosen == c || (chosen == null && kotlin.math.abs(rate - c.rate) < 0.01f)
            Box(
                Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (on) HarmonyGoldButton else Color.Transparent)
                    .clickable { chosen = c; com.holysteps.app.audio.VoicePace.set(ctx, c) }.padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) { Text(c.label, color = if (on) HarmonyOnGold else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}
