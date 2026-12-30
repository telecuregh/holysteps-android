package com.holysteps.app.navigation

import com.holysteps.app.data.Persona
import com.holysteps.app.data.Engagement
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.data.canUse
import com.holysteps.app.data.nameOf
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.*
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.RewardEvent
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.isPostMenopause
import com.holysteps.app.data.todayStepTarget
import com.holysteps.app.data.isSabbathToday
import com.holysteps.app.data.weeklyReport
import com.holysteps.app.ui.components.ExplainerButton
import com.holysteps.app.ui.components.ExplainerSheet
import com.holysteps.app.ui.components.GlobalNowPlayingBar
import com.holysteps.app.ui.screens.*
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay

sealed class Screen(val route: String, val label: String) {
    object Home        : Screen("home", "Home")
    object Walk        : Screen("walk", "Fitness")
    object Faith       : Screen("faith", "Faith")
    object WellnessProfile : Screen("wellness_profile", "Wellness")
    object Cycle       : Screen("cycle", "Cycle")
    object MensHealth  : Screen("mens_health", "Men")
    object Chat        : Screen("chat", "Faith Chat")
    object Devotional  : Screen("devotional", "Devotional")
    object Audio       : Screen("audio", "Prayer")
    object Journal     : Screen("journal", "Journal")
    object Rewards     : Screen("rewards", "Rewards")
    object Profile     : Screen("profile", "Profile")
    object Onboarding  : Screen("onboarding", "Setup")
    object PrayerList  : Screen("prayer_list", "Prayer List")
    object Verses      : Screen("verses", "Verse Memory")
    object PrayerWalk  : Screen("prayer_walk", "Prayer Walk")
    object MindfulWalk : Screen("mindful_walk", "Mindful Walk")
    object WalkSession : Screen("walk_session", "Walk")
    object WalkLive    : Screen("walk_live?go={go}&venue={venue}&plan={plan}&prayer={prayer}&mins={mins}&pace={pace}", "Walk")
    object WalkSummary : Screen("walk_summary/{id}", "Walk summary")
    object WalkStats   : Screen("walk_stats", "Activity statistics")
    object Journeys    : Screen("journeys", "Journeys")
    object FormCoach   : Screen("form_coach", "Form Coach")
    object Challenges  : Screen("challenges", "Challenges")
    object Leagues      : Screen("leagues", "Leagues")
    object FaithLeagues : Screen("faith_leagues", "Faith Leagues")
    object Duels        : Screen("duels", "Scripture Duels")
    object FamilyRelay  : Screen("family_relay", "Family Relay")
    object PartnerCoaching : Screen("partner_coaching", "Partner Coaching")
    object CycleCircles : Screen("cycle_circles", "Cycle Circles")
    object TestimonyWall : Screen("testimony_wall", "Testimony & Prayer Wall")
    object Coach        : Screen("coach", "Daily Coach")
    object CoachRoutine : Screen("coach_routine/{id}", "Workout")
    object Trends       : Screen("trends", "Life & Wellness Trends")
    object Vitality     : Screen("vitality", "Vitality")
    object NewParents   : Screen("new_parents", "New parents")
    object HabitCircles : Screen("habit_circles", "Habit Circles")
    object Sanctuary    : Screen("sanctuary/{id}", "Audio Sanctuary")
    object Freedom      : Screen("freedom", "Freedom")
    object FreedomUrge  : Screen("freedom_urge", "Freedom")
    object FreedomSetup : Screen("freedom_setup", "Freedom")
    object FreedomSlip  : Screen("freedom_slip", "Freedom")
    object FreedomSettings : Screen("freedom_settings", "Freedom")
    object FreedomPlan     : Screen("freedom_plan", "Freedom")
    object FreedomInsights : Screen("freedom_insights", "Freedom")
    object FreedomPartner  : Screen("freedom_partner", "Accountability partner")
    object Safety          : Screen("safety", "Safety circle")
    object FreedomBlock    : Screen("freedom_block", "Site blocking")
    object Music           : Screen("music", "Christian music")
    object AppUpdate       : Screen("app_update", "App updates")
    object Legal           : Screen("legal/{doc}", "Legal")
    object HowItWorks      : Screen("how_it_works", "How HolySteps works")
    object LiveRoom        : Screen("live_room?ct={ct}&cid={cid}&rid={rid}", "Live room")
    object HealthConnect   : Screen("health_connect", "Rings & watches")
    object Treadmill       : Screen("treadmill", "Treadmill")
    object BpCuff          : Screen("bp_cuff", "Blood-pressure cuff")
    // Teen Mode's fourth tab: My Cycle for girls, Teen Body & Mind for boys.
    object TeenCycle       : Screen("teen_cycle", "My Cycle")
    object TeenBody        : Screen("teen_body", "Body & Mind")
}

private fun NavHostController.navigateTab(route: String) {
    if (runCatching { popBackStack(route, inclusive = false) }.getOrDefault(false)) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun HolyStepsNavHost(vm: AppViewModel) {
    val state by vm.state.collectAsState()

    if (!state.loaded) {
        Box(Modifier.fillMaxSize().background(BgDark), contentAlignment = Alignment.Center) {
            Text("👣", fontSize = 48.sp)
        }
        return
    }

    // First-run questions (language, age group, setup) are for a NEW install only: FirstRunMigration decides once, from what
    // the person's own actions left on the phone, and an existing install never sees them again.
    val gateCtx0 = androidx.compose.ui.platform.LocalContext.current
    val ageBand by com.holysteps.app.data.TeenMode.band.collectAsState()
    val install = remember {
        com.holysteps.app.data.FirstRun.ensure(gateCtx0, com.holysteps.app.data.FirstRunMigration.Signals(
            onboardingDone = state.hasCompletedOnboarding,
            termsAccepted = state.legalAcceptedVersion.isNotBlank(),
            welcomePassed = state.hasSeenAccountPrompt,
            accountOnPhone = com.holysteps.app.data.Account.username(gateCtx0) != null,
            ageAnswered = com.holysteps.app.data.TeenMode.band.value != null || com.holysteps.app.data.TeenMode.gateDay(gateCtx0) != null,
            backupStepDone = !com.holysteps.app.data.Recovery.needsEmailStep(gateCtx0),
        ))
    }
    // Follow the device language. The explicit picker remains in Settings.
    LaunchedEffect(Unit) {
        if (!com.holysteps.app.i18n.I18n.hasExplicitChoice(gateCtx0))
            com.holysteps.app.i18n.I18n.keepCurrentAsChoice(gateCtx0)
    }

    // Teen Mode (ages 13–17): the neutral age gate blocks a NEW install only. An existing install without a band is never
    // blocked: Play's signal is used silently when it exists, otherwise it is asked once, dismissibly (Home, Profile > Teen
    // Mode), and the adult default stays until answered.
    var ageTick by remember { mutableIntStateOf(0) }
    var ageGateOpen by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(com.holysteps.app.data.FirstRunMigration.blockingAgeGate(install, ageBand != null)) }

    LaunchedEffect(install, ageBand) {
        if (!com.holysteps.app.data.FirstRunMigration.trySilentSignal(install, ageBand != null)) return@LaunchedEffect
        val r = com.holysteps.app.data.AgeSignals.check(gateCtx0, null)
        val o = com.holysteps.app.data.AgeSignals.outcome(r)
        com.holysteps.app.data.TeenMode.parentDeclined = (r as? com.holysteps.app.data.AgeSignals.Result.Range)?.declined == true
        com.holysteps.app.data.TeenMode.signalSaysMinor = o == com.holysteps.app.data.AgeGate.Outcome.TEEN || o == com.holysteps.app.data.AgeGate.Outcome.UNDER_13
        when (com.holysteps.app.data.FirstRunMigration.silentAction(o)) {
            com.holysteps.app.data.FirstRunMigration.Silent.SET_TEEN -> com.holysteps.app.data.TeenMode.setBand(gateCtx0, com.holysteps.app.data.AgeBand.TEEN, "store")
            com.holysteps.app.data.FirstRunMigration.Silent.SET_ADULT -> com.holysteps.app.data.TeenMode.setBand(gateCtx0, com.holysteps.app.data.AgeBand.ADULT, "store")
            com.holysteps.app.data.FirstRunMigration.Silent.BLOCK_UNDER_13 -> { com.holysteps.app.data.TeenMode.blockUnder13(gateCtx0); ageTick++ }
            com.holysteps.app.data.FirstRunMigration.Silent.NOTHING -> Unit
        }
    }
    // Latch the route until restore finishes, even if it updates the onboarding flag first.
    var freshEntry by remember { mutableStateOf(
        install == com.holysteps.app.data.FirstRunMigration.Install.NEW &&
        !state.hasCompletedOnboarding && !state.hasSeenAccountPrompt &&
        com.holysteps.app.data.Account.username(gateCtx0) == null &&
        com.holysteps.app.data.KidsMode.savedKid(gateCtx0) == null &&
        !com.holysteps.app.data.OwnBackup.systemRestored(gateCtx0)
    ) }
    if (freshEntry && ageBand != com.holysteps.app.data.AgeBand.TEEN &&
        !com.holysteps.app.data.TeenMode.under13Blocked(gateCtx0)) {
        val activity = gateCtx0 as? android.app.Activity
        val terms: (@Composable () -> Unit)? = if (state.legalAcceptedVersion != com.holysteps.app.data.LegalText.VERSION)
            {{ com.holysteps.app.ui.screens.ConsentGate(onAccept = { vm.acceptLegal() }, onClose = { activity?.finishAffinity() }) }}
        else null
        val checks: (@Composable () -> Unit)? = when {
            ageGateOpen -> {{ com.holysteps.app.ui.screens.AgeGateScreen(
                onAdult = { ageGateOpen = false }, onTeen = { ageGateOpen = false; freshEntry = false },
                onClose = { activity?.finishAffinity() }) }}
            else -> terms
        }
        SkyGlass { com.holysteps.app.ui.screens.WelcomeAuthScreen(checks = checks, fresh = true,
            onDone = {
                com.holysteps.app.data.PhoneProfiles.restoreAge(gateCtx0)
                if (com.holysteps.app.data.TeenMode.band.value != null) ageGateOpen = false
                vm.dismissAccountPrompt { freshEntry = false }
            }) }
        return
    }
    if (ageGateOpen || ageTick >= 0 && com.holysteps.app.data.TeenMode.under13Blocked(gateCtx0)) {
        val activity = gateCtx0 as? android.app.Activity
        SkyGlass { com.holysteps.app.ui.screens.AgeGateScreen(onAdult = { ageGateOpen = false }, onTeen = { ageGateOpen = false },
            onClose = { activity?.finishAffinity() }) }
        return
    }
    val isTeen = ageBand == com.holysteps.app.data.AgeBand.TEEN
    LaunchedEffect(ageBand) { com.holysteps.app.data.TeenMode.syncBand(gateCtx0) }
    // Whether the teen health guides' clinician sign-off is recorded (they stay hidden until it is).
    LaunchedEffect(ageBand) { if (ageBand == com.holysteps.app.data.AgeBand.TEEN) com.holysteps.app.data.TeenMode.refreshHealthReview(gateCtx0) }
    // A teen's store signal is checked again on each launch (no prompt): a parent can decline Teen Mode in Family Link.
    var teenLocked by remember { mutableStateOf(false) }
    LaunchedEffect(isTeen) {
        if (!isTeen) return@LaunchedEffect
        val r = com.holysteps.app.data.AgeSignals.check(gateCtx0, null)
        if (r is com.holysteps.app.data.AgeSignals.Result.Range) {
            com.holysteps.app.data.TeenMode.signalSaysMinor = (r.upper ?: 18) < 18
            com.holysteps.app.data.TeenMode.parentDeclined = r.declined
            teenLocked = r.declined
        }
    }
    if (isTeen && teenLocked) {
        SkyGlass { com.holysteps.app.ui.screens.AgeGateScreen(onAdult = {}, onTeen = {}, onClose = { (gateCtx0 as? android.app.Activity)?.finishAffinity() }) }
        return
    }
    val teenSignOut by com.holysteps.app.data.TeenMode.needsSignOut.collectAsState()
    if (isTeen && teenSignOut) com.holysteps.app.ui.screens.TeenSignOutDialog()

    if (state.legalAcceptedVersion != com.holysteps.app.data.LegalText.VERSION) {
        val activity = androidx.compose.ui.platform.LocalContext.current as? android.app.Activity
        LaunchedEffect(Unit) { com.holysteps.app.data.AppTelemetry.screenKey("onboarding") }
        SkyGlass { com.holysteps.app.ui.screens.ConsentGate(onAccept = { vm.acceptLegal() }, onClose = { activity?.finishAffinity() }) }
        return
    }

    val gateContext = androidx.compose.ui.platform.LocalContext.current
    // Own backup (OWN-BACKUP-CONTRACT §4): Android's restore brought this person's backup file to this new phone.
    var ownRestoreOffer by remember { mutableStateOf(com.holysteps.app.data.OwnBackup.systemRestored(gateContext)) }
    if (ownRestoreOffer) {
        SkyGlass { com.holysteps.app.ui.screens.SystemRestoreOffer(onDone = { ownRestoreOffer = false }) }
        return
    }
    val accountOnPhone = remember { com.holysteps.app.data.Account.username(gateContext) != null }
    if (!isTeen && com.holysteps.app.data.FirstRunGate.showWelcome(state.hasCompletedOnboarding, state.hasSeenAccountPrompt, accountOnPhone, reopened = state.accountPromptTab.isNotEmpty())) {
        LaunchedEffect(Unit) { com.holysteps.app.data.AppTelemetry.screenKey("signin") }
        SkyGlass { com.holysteps.app.ui.screens.WelcomeAuthScreen(startTab = state.accountPromptTab.ifEmpty { "signin" }, onDone = { vm.dismissAccountPrompt() }) }
        return
    }

    // The welcome form may have been opened while signed out. Its remembered snapshot
    // must not drive any prompts after the session changes.
    val session by com.holysteps.app.data.Account.status.collectAsState()
    val returning = session.signedIn && com.holysteps.app.data.Account.signedInToExisting(gateContext)
    // A one-time, skippable "Back up your data" step: encrypted backup with the recovery code kept on the phone and in
    // Block Store by default. A recovery email (and server escrow of the code) is optional.
    // A week after "Not now", while backup is still off, the step comes back once (never blocks: "Not now" again goes on).
    // Never in front of a child: with a child's space to reopen, this grown-up step waits for the grown-up side.
    var needsEmail by remember { mutableStateOf(!isTeen && com.holysteps.app.data.KidsMode.savedKid(gateContext) == null && (com.holysteps.app.data.Recovery.needsEmailStep(gateContext) ||
        com.holysteps.app.ui.screens.BackupOnboarding.reminderDue(gateContext).also { if (it) com.holysteps.app.ui.screens.BackupOnboarding.reminded(gateContext) })) }
    if (needsEmail && !accountOnPhone && !session.signedIn) {
        LaunchedEffect(Unit) { com.holysteps.app.data.AppTelemetry.screenKey("onboarding") }
        SkyGlass { com.holysteps.app.ui.screens.RecoveryEmailGate(onDone = { needsEmail = false }) }
        return
    }

    // Escrow ended (1.4.392): someone who let an older version keep a copy of their code sees it once, then it's deleted.
    var escrowFarewell by remember { mutableStateOf(com.holysteps.app.data.Recovery.needsEscrowFarewell(gateContext)) }
    LaunchedEffect(Unit) { com.holysteps.app.data.Recovery.retryEscrowDelete(gateContext) }
    if (escrowFarewell && !returning) com.holysteps.app.ui.screens.EscrowFarewellDialog(onDone = { escrowFarewell = false })
    // Own backup (§3): a one-time sheet for people who used HolySteps before this update. Not in UI test runs,
    // and never in front of a child. Never in Teen Mode (no backup in Teen Mode).
    var ownSheet by remember(state.hasCompletedOnboarding) { mutableStateOf(!isTeen && !escrowFarewell && com.holysteps.app.data.KidsMode.savedKid(gateContext) == null &&
        com.holysteps.app.data.OwnBackup.needsUpdateSheet(gateContext, state.hasCompletedOnboarding)) }
    if (ownSheet && !escrowFarewell && !returning) com.holysteps.app.ui.screens.OwnBackupUpdateSheet(onDone = { ownSheet = false })

    val navController = rememberNavController()
    val teenFemale = state.user.gender != UserGender.MALE
    val habitsContext = androidx.compose.ui.platform.LocalContext.current
    val faithForTelemetry by rememberUpdatedState(state.user.contentMode.isFaith)
    DisposableEffect(navController) {
        com.holysteps.app.data.Habits.init(habitsContext)
        val l = androidx.navigation.NavController.OnDestinationChangedListener { ctl, dest, args ->
            // Teen Mode: a hidden screen reached any way at all (a tap, a link, a notification, a screen's own navigate)
            // is left at once for its teen version (TeenProfile). Nothing of it is counted.
            if (com.holysteps.app.data.TeenMode.isTeen && com.holysteps.app.data.TeenProfile.blocks(dest.route) { args?.getString(it) }) {
                val to = com.holysteps.app.data.TeenProfile.replacement(dest.route, teenFemale)
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    runCatching { ctl.popBackStack(); ctl.navigate(to) { launchSingleTop = true } }
                }
                return@OnDestinationChangedListener
            }
            // A child's space: on while it is anywhere in the back stack, off again once it isn't (however it was left).
            com.holysteps.app.data.KidsMode.active = com.holysteps.app.data.KidsMode.active && kidsInStack(ctl)
            com.holysteps.app.data.Habits.noteRoute(dest.route)
            com.holysteps.app.data.FeatureUse.navStarted()   // anonymous counts: the slow-screen clock (nothing is read here)
            // App monitoring: the screen's allowlist key (health screens only ever as "health"), if sharing is on.
            com.holysteps.app.data.AppTelemetry.screen(dest.route, faithForTelemetry) { args?.getString(it) }
            if (dest.route == Screen.CoachRoutine.route && args?.getString("id") == com.holysteps.app.data.MorningStretch.ROUTINE_ID)
                com.holysteps.app.data.MorningStretch.opened(habitsContext)
        }
        navController.addOnDestinationChangedListener(l)
        onDispose { navController.removeOnDestinationChangedListener(l) }
    }

    var resumeCount by remember { mutableIntStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                resumeCount++
                com.holysteps.app.data.AppUpdater.onAppResumed()
                com.holysteps.app.data.BedtimeDnd.onMorning(habitsContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(state.todaySteps, state.prayerStreakDays, state.prayerDone, state.user.stepGoal, state.user.contentMode, state.pacingMode) {
        if (!state.hasCompletedOnboarding) return@LaunchedEffect
        val today = com.holysteps.app.data.todayString()
        val target = state.todayStepTarget()
        com.holysteps.app.data.DayNudges.update(habitsContext, com.holysteps.app.data.DayNudges.Snapshot(
            day = today, steps = state.todaySteps, target = target,
            restDay = target == 0 || state.isSabbathToday(),
            streak = state.prayerStreakDays, prayedToday = state.prayerDone.any { it }, faith = state.user.contentMode.isFaith))
    }

    // Step milestones: today's count as the app sees it (one notification a day at most; see StepMilestoneNotify).
    LaunchedEffect(state.todaySteps, state.user.birthYear, state.user.gender, state.hasCompletedOnboarding) {
        if (!state.hasCompletedOnboarding) return@LaunchedEffect
        runCatching {
            val week = com.holysteps.app.data.StepMilestoneNotify.weekFromStore(habitsContext, state.todaySteps)
            com.holysteps.app.data.StepMilestoneNotify.check(habitsContext, state.todaySteps, state.milestonePerson(), week)
        }
    }

    LaunchedEffect(state.memorizedVerses) { com.holysteps.app.data.VerseReview.init(habitsContext); com.holysteps.app.data.VerseReview.syncWith(state.memorizedVerses) }
    LaunchedEffect(com.holysteps.app.data.todayString(), state.checkIns.size, state.hasCompletedOnboarding) {
        if (!state.hasCompletedOnboarding) return@LaunchedEffect
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            runCatching { com.holysteps.app.data.SundayReflection.remember(habitsContext,
                state.weeklyReport(com.holysteps.app.audio.SleepSoundStore.nights.value ?: emptyList())) }
        }
    }
    val startDest = remember { if (returning || state.hasCompletedOnboarding) Screen.Home.route else Screen.Onboarding.route }

    LaunchedEffect(state.hasCompletedOnboarding) {
        if (state.hasCompletedOnboarding &&
            navController.currentDestination?.route == Screen.Onboarding.route) {
            navController.navigate(Screen.Home.route) {
                popUpTo(Screen.Onboarding.route) { inclusive = true }
            }
        }
    }

    val isMale = state.user.gender == UserGender.MALE
    val postMenopause = state.isPostMenopause()
    val needsProfile = !isTeen && state.user.gender == UserGender.UNSET
    val wellnessScreen = when { needsProfile -> Screen.WellnessProfile; isMale -> Screen.MensHealth; postMenopause -> Screen.Vitality; else -> Screen.Cycle }
    val wellnessIcon = when { needsProfile -> Icons.Outlined.FavoriteBorder; isMale -> Icons.Outlined.FitnessCenter; postMenopause -> Icons.Outlined.Spa; else -> Icons.Outlined.Autorenew }
    val faithMode = state.user.contentMode.isFaith
    val wellnessLabel = when { needsProfile -> "Wellness"; isMale -> "Men"; postMenopause -> "Vitality"; else -> "Cycle" }

    // Teen Mode: My Cycle (girls) or Teen Body & Mind (boys) in place of the adult health tab.
    val teenTab: Screen = if (isMale) Screen.TeenBody else Screen.TeenCycle
    var focus by remember(state.hasCompletedOnboarding, isTeen) {
        mutableStateOf(if (isTeen) Persona.UNSET else Engagement.focus(habitsContext))
    }
    val focusScreen = when (focus) {
        Persona.FITNESS -> Screen.Walk
        Persona.FAITH -> Screen.Faith
        Persona.CYCLE, Persona.MENS_HEALTH -> wellnessScreen
        else -> null
    }
    val bottomItems = listOf(
        Triple(Screen.Home,    Icons.Default.Home,              "Home"),
        Triple(Screen.Faith,   if (faithMode) CrossIcon else Icons.Outlined.SelfImprovement, if (faithMode) "Faith" else "Mind"),
        Triple(Screen.Walk,    Icons.Outlined.DirectionsRun,    "Fitness"),
        if (isTeen) Triple(teenTab, if (isMale) Icons.Outlined.FavoriteBorder else Icons.Outlined.Autorenew, if (isMale) "Body & Mind" else "My Cycle")
        else Triple(wellnessScreen, wellnessIcon,                    wellnessLabel),
        Triple(Screen.Profile, Icons.Outlined.PersonOutline,    "Profile"),
    ).filter { focusScreen == null || it.first == focusScreen || it.first == Screen.Profile }

    val go: (String) -> Unit = { raw ->
        val route0 = when {
            !isTeen && raw == Screen.Cycle.route -> wellnessScreen.route
            needsProfile && (raw == Screen.MensHealth.route || raw == Screen.Vitality.route) -> Screen.WellnessProfile.route
            else -> raw
        }
        // Teen Mode: a hidden screen opens its teen version instead (taps, deep links, search, notifications).
        val route = if (isTeen && com.holysteps.app.data.TeenProfile.blocks(route0)) com.holysteps.app.data.TeenProfile.replacement(route0, !isMale) else route0
        if (bottomItems.any { it.first.route == route }) navController.navigateTab(route)
        else navController.navigate(route) { launchSingleTop = true }
    }

    // A child's space (Kids profile) open anywhere in the back stack: no tab bar or other way out but the parent's PIN.
    val entryForKids by navController.currentBackStackEntryAsState()
    val inKids = remember(entryForKids) { kidsInStack(navController) }
    // Restore an account preference after the local profile is ready. Login and Home never
    // wait for the network. Recheck when reconnecting, switching account or making a choice.
    val canSyncProfile = session.signedIn && !session.needsPassword && !session.pendingUpload &&
        !inKids && ageBand == com.holysteps.app.data.AgeBand.ADULT &&
        state.hasCompletedOnboarding && !state.isOffline
    LaunchedEffect(canSyncProfile, session.username, state.user.gender, if (needsProfile) resumeCount else 0) {
        if (canSyncProfile) {
            try { com.holysteps.app.data.WellnessPreference.sync(gateContext) }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { /* Leave the local profile untouched on a temporary failure. */ }
        }
    }
    // A child's space that was open when the app closed (swiped away, restarted, ended in the background) opens again,
    // and stays the place the app goes until the parent's PIN closes it (KidsMode.leave).
    val kidsCtx = androidx.compose.ui.platform.LocalContext.current
    val kidIds = state.kidsProfiles.map { it.id }.toSet()
    LaunchedEffect(inKids, state.hasCompletedOnboarding, kidIds) {
        if (!state.hasCompletedOnboarding || inKids) return@LaunchedEffect
        val saved = com.holysteps.app.data.KidsMode.savedKid(kidsCtx) ?: return@LaunchedEffect
        val r = com.holysteps.app.data.KidsMode.reopenRoute(saved, inKids, kidIds)
        if (r == null) { com.holysteps.app.data.KidsMode.leave(kidsCtx); return@LaunchedEffect }   // that profile was removed
        repeat(20) {
            if (runCatching { navController.navigate(r) { launchSingleTop = true } }.isSuccess) return@LaunchedEffect
            delay(100)   // the graph isn't attached yet on a cold start
        }
    }
    val pendingRoute by vm.pendingRoute.collectAsState()
    LaunchedEffect(pendingRoute, state.hasCompletedOnboarding, inKids) {
        val r = pendingRoute ?: return@LaunchedEffect
        if (!state.hasCompletedOnboarding) return@LaunchedEffect
        // A link or notification tapped while a child's space is open waits until the parent's PIN closes it.
        if (inKids) return@LaunchedEffect
        vm.consumePendingRoute()
        go(r)
    }
    // A Scripture Duel challenge that came with the install (the /duel page put its code in Google Play's referrer): opened
    // once, after onboarding and the age gate, through the same route a link uses. Read once; never sent anywhere.
    val duelBand by com.holysteps.app.data.TeenMode.band.collectAsState()
    val duelCtx = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(state.hasCompletedOnboarding, duelBand, returning) {
        if (returning || !state.hasCompletedOnboarding || duelBand == null) return@LaunchedEffect
        var tries = 0
        while (true) {
            // A Faith Family token from the install (ft=): offered once ("Did this person bring you?"); never sent anywhere.
            com.holysteps.app.data.InstallAttribution.takeFamilyToken(duelCtx)?.let { com.holysteps.app.data.FaithFamily.offer(duelCtx, it) }
            val code = com.holysteps.app.data.InstallAttribution.takeDuelCode(duelCtx)
            if (code != null) { vm.openRoute("duel_challenge?code=$code"); break }
            // The first launch reads Play's referrer within seconds; wait a little for it, then stop.
            if (!com.holysteps.app.data.InstallAttribution.referrerPending(duelCtx) || tries++ >= 12) break
            kotlinx.coroutines.delay(5_000)
        }
    }
    val showCheckIn by vm.showCheckIn.collectAsState()

    val appContext = androidx.compose.ui.platform.LocalContext.current
    val currentEntry by navController.currentBackStackEntryAsState()
    // Rhythms: each screen opened is one of the things HolySteps learns routines from (on this phone only). A route
    // with arguments ("sanctuary/{id}") is filled in, so each session counts as itself.
    LaunchedEffect(currentEntry) {
        com.holysteps.app.data.AppLock.onRoute(currentEntry?.destination?.route)
        val e = currentEntry ?: return@LaunchedEffect
        var r = e.destination.route ?: return@LaunchedEffect
        Regex("""\{([A-Za-z0-9_]+)\}""").findAll(r).toList().forEach { m -> r = r.replace(m.value, e.arguments?.getString(m.groupValues[1]) ?: "") }
        com.holysteps.app.data.FeatureUse.open(e.destination.route, e.arguments)
        withFrameNanos { }   // the screen's first frame: slower than 1.5 s after the navigation counts as a slow screen
        com.holysteps.app.data.FeatureUse.contentShown()
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { runCatching { com.holysteps.app.data.Rhythms.recordOpen(appContext, r) } }
    }
    val explainerRoute = currentEntry?.destination?.route?.takeUnless {
        (!isTeen && it == Screen.Cycle.route && wellnessScreen != Screen.Cycle) ||
            // Today's prayer already has a session selected. Leave the library tutorial for a library visit.
            (it == Screen.Sanctuary.route && currentEntry?.arguments?.getString("id") == com.holysteps.app.data.TODAY_GRACE_ID)
    }
    val explainer = com.holysteps.app.data.Explainers.forRoute(explainerRoute, state.user.contentMode, state.user.fitnessFaith)
    val secureScreen = currentEntry?.destination?.route.let { it != null && (it.startsWith("freedom") || it == "teen_freedom" || it == "journal" || it == "sermon_notes"
        // The backup and account screens show the 24-character recovery code and the sign-in details in plain
        // text; link_computer shows the pairing QR. None of them were blocked from screenshots or the recents
        // thumbnail before.
        || it == "backup" || it == "account" || it == "link_computer" || it == "bring_data" || it == "np_safety") }
    DisposableEffect(secureScreen) {
        var c: android.content.Context = appContext
        while (c is android.content.ContextWrapper && c !is android.app.Activity) c = c.baseContext
        val window = (c as? android.app.Activity)?.window
        if (secureScreen) window?.addFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE) }
    }
    var explainerOpen by remember { mutableStateOf<com.holysteps.app.data.Explainer?>(null) }
    LaunchedEffect(explainer?.id, state.hasCompletedOnboarding) {
        val e = explainer ?: return@LaunchedEffect
        if (state.hasCompletedOnboarding && !com.holysteps.app.data.ExplainerSeen.has(appContext, e.id)) {
            com.holysteps.app.data.ExplainerSeen.mark(appContext, e.id)
            explainerOpen = e
        }
    }

    // My Faith Family: "Did this person bring you to HolySteps?", after a link's own flow (join, duel) is done.
    if (state.hasCompletedOnboarding && !returning) com.holysteps.app.ui.screens.FaithFamilyOfferHost(currentEntry?.destination?.route)

    Scaffold(
        containerColor = BgDark,
        bottomBar = {
            val route = navController.currentBackStackEntryAsState().value?.destination?.route
            val onCamera = route == Screen.FormCoach.route || route?.startsWith("live_room") == true
            // The plans sheet and explainers cover the whole screen, so the tab bar steps aside for them
            // (otherwise it sits over the sheet's Buy buttons and last lines).
            if (state.hasCompletedOnboarding && !onCamera && !inKids && !state.showPaywall && explainerOpen == null) {
                Column {
                    GlobalNowPlayingBar(onOpen = { r -> navController.navigate(r) { launchSingleTop = true } })
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val current = navBackStackEntry?.destination
                    HolyStepsTabBar(
                        tabs = bottomItems.map { (screen, icon, label) -> Triple(screen.route, icon, label) },
                        isSelected = { tabRoute -> current?.hierarchy?.any { it.route == tabRoute } == true },
                        onSelect = { navController.navigateTab(it) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalBarInset provides innerPadding.calculateBottomPadding()) {
            NavHost(
                navController = navController,
                startDestination = if (state.hasCompletedOnboarding) focusScreen?.route ?: Screen.Home.route else startDest,
                modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
            ) {
                composable(Screen.Onboarding.route)  { SkyGlass { OnboardingScreen(viewModel = vm) } }
                composable(Screen.Home.route)        { PreviewGlass {
                    if (isTeen) com.holysteps.app.ui.screens.TeenHomeScreen(state, onNavigate = go, onToggleVerse = { vm.toggleHighlight(it) })
                    else if (focusScreen != null) {
                        LaunchedEffect(focusScreen) {
                            navController.navigate(focusScreen.route) {
                                popUpTo(Screen.Home.route) { inclusive = true }
                                launchSingleTop = true
                            }
                        }
                    } else HomeScreen(viewModel = vm, state = state, onNavigate = go)
                } }
                // Teen Mode's own screens (TeenScreens.kt).
                composable("teen_mode") { SkyGlass { com.holysteps.app.ui.screens.TeenModeScreen(onBack = { navController.popBackStack() }) } }
                composable("teen_cycle") { SkyGlass { com.holysteps.app.ui.screens.TeenCycleScreen(onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_body") { SkyGlass { com.holysteps.app.ui.screens.TeenBodyScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_pack/{id}") { entry -> SkyGlass { com.holysteps.app.ui.screens.TeenPackScreen(state, entry.arguments?.getString("id").orEmpty(), onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_item/{pack}/{id}") { entry -> SkyGlass { com.holysteps.app.ui.screens.TeenItemScreen(state, entry.arguments?.getString("pack").orEmpty(), entry.arguments?.getString("id").orEmpty(), onBack = { navController.popBackStack() }, onNavigate = go) } }
                composable("teen_youth?code={code}", arguments = listOf(androidx.navigation.navArgument("code") { type = androidx.navigation.NavType.StringType; defaultValue = "" })) { entry ->
                    SkyGlass { com.holysteps.app.ui.screens.TeenYouthScreen(entry.arguments?.getString("code").orEmpty(), onNavigate = go, onBack = { navController.popBackStack() }) }
                }
                composable("teen_walk_pray") { SkyGlass { com.holysteps.app.ui.screens.TeenWalkPrayScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_phone_fast") { SkyGlass { com.holysteps.app.ui.screens.TeenPhoneFastScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_seasons") { SkyGlass { com.holysteps.app.ui.screens.TeenSeasonsScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_plans") { SkyGlass { com.holysteps.app.ui.screens.TeenPlansScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_freedom") { SkyGlass { com.holysteps.app.ui.screens.TeenFreedomScreen(onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("teen_family") { SkyGlass { com.holysteps.app.ui.screens.TeenFamilyScreen(onBack = { navController.popBackStack() }) } }
                composable(Screen.Walk.route)        { SkyGlass { WalkScreen(viewModel = vm, state = state, onNavigate = go) } }
                composable(Screen.Faith.route)       { PreviewGlass {
                    if (!state.user.contentMode.isFaith) MindScreen(
                        viewModel = vm, state = state,
                        onNavigateToChat = { go(Screen.Chat.route) },
                        onNavigateToAudio = { go(Screen.Audio.route) },
                        onNavigateToJournal = { go(Screen.Journal.route) },
                        onNavigate = go
                    ) else FaithScreen(
                        viewModel = vm,
                        state = state,
                        onNavigateToChat = { go(Screen.Chat.route) },
                        onNavigateToDevotional = { go(Screen.Devotional.route) },
                        onNavigateToAudio = { go(Screen.Audio.route) },
                        onNavigateToJournal = { go(Screen.Journal.route) },
                        onNavigate = go
                    )
                } }
                composable(Screen.WellnessProfile.route) {
                    if (isTeen) LaunchedEffect(teenTab) { go(teenTab.route) }
                    else if (needsProfile) SkyGlass { WellnessProfileChoice(vm) }
                    else LaunchedEffect(wellnessScreen) {
                        navController.navigate(wellnessScreen.route) {
                            popUpTo(Screen.WellnessProfile.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                composable(Screen.Cycle.route) {
                    if (!isTeen && wellnessScreen != Screen.Cycle) {
                        LaunchedEffect(wellnessScreen) { go(wellnessScreen.route) }
                    } else SkyGlass { CycleScreen(viewModel = vm, state = state, onNavigate = go) }
                }
                composable(Screen.MensHealth.route)  { SkyGlass { MensHealthScreen(viewModel = vm, state = state, onNavigate = go) } }
                composable("account") { SkyGlass { com.holysteps.app.ui.screens.AccountScreen(onBack = { navController.popBackStack() }, onSignedIn = {
                    navController.navigate(Screen.Home.route) { popUpTo(Screen.Home.route) { inclusive = true }; launchSingleTop = true }
                }) } }
                composable("backup") { SkyGlass { com.holysteps.app.ui.screens.BackupScreen(onBack = { navController.popBackStack() }) } }
                composable("link_computer") { SkyGlass { com.holysteps.app.ui.screens.LinkComputerScreen(onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("bring_data") { SkyGlass { BringDataScreen(viewModel = vm, state = state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("body") { SkyGlass {
                    val legacy by vm.legacyTrackers.collectAsState()
                    when {
                        state.user.canUse(com.holysteps.app.data.Feature.BODY_ENERGY) || legacy?.contains("body") == true ->
                            com.holysteps.app.ui.screens.BodyEnergyScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() })
                        legacy != null -> PlanLockScreen(
                            emoji = "🔋", title = "Body & energy", planLine = "Comes with the Cycle or Wellness plan",
                            points = listOf("A daily log for menopause, arthritis, thyroid or chronic pain",
                                "Rest days on hard days that keep your streak", "Patterns and a 30-day report to share with your doctor",
                                "Anything you've already logged is saved on this phone"),
                            onSeePlans = { vm.showPaywall(com.holysteps.app.data.PaywallReason.BODY_ENERGY) }, onBack = { navController.popBackStack() })
                        else -> {}
                    }
                } }
                composable("baby") { SkyGlass {
                    val legacy by vm.legacyTrackers.collectAsState()
                    when {
                        state.user.canUse(com.holysteps.app.data.Feature.BABY_TRACKER) || legacy?.contains("baby") == true ->
                            com.holysteps.app.ui.screens.BabyScreen(state, onNavigate = go, onBack = { navController.popBackStack() })
                        legacy != null -> PlanLockScreen(
                            emoji = "🍼", title = "Baby tracker", planLine = "Comes with the Cycle or Wellness plan",
                            points = listOf("Feeds, sleep and diapers, with timers", "Growth charts and milestones",
                                "White noise, and sharing with a partner or caregiver", "Anything you've already logged is saved on this phone"),
                            onSeePlans = { vm.showPaywall(com.holysteps.app.data.PaywallReason.BABY_TRACKER) }, onBack = { navController.popBackStack() },
                            free = { com.holysteps.app.ui.screens.BabySafetyGuide(side = 0.dp, onLogTemp = { go("temperature") }) })
                        else -> {}
                    }
                } }
                composable(Screen.NewParents.route) { SkyGlass {
                    PostpartumScreen(state = state, onBack = { navController.popBackStack() }, onSaveCheck = { vm.savePostpartumCheck(it) }, onDeleteChecks = { vm.deletePostpartumChecks() }, onOpenBaby = { go("baby") }, onNavigate = go)
                } }
                composable(Screen.Chat.route)        { SkyGlass { AiChatScreen(viewModel = vm, state = state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable(Screen.Devotional.route)  { SkyGlass { DevotionalScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.Audio.route)       { SkyGlass { AudioPrayerScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onOpenMusic = if (state.user.contentMode.isFaith) ({ go(Screen.Music.route) }) else null,
                    onCalmCheck = { tag, id -> navController.navigate("calm_check?tag=$tag&session=$id") }) } }
                composable(Screen.Journal.route)     { SkyGlass { JournalScreen(viewModel = vm, state = state, onNavigate = go) } }
                composable(Screen.Rewards.route)     { SkyGlass { RewardsScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.Profile.route)     { SkyGlass { ProfileScreen(viewModel = vm, state = state, onNavigate = go, focused = focus, onFocus = {
                    Engagement.setFocus(habitsContext, it)
                    if (it != Persona.UNSET && it != Persona.FAITH) vm.setContentMode(com.holysteps.app.data.ContentMode.WELLNESS)
                    focus = it
                }) } }
                composable(Screen.HowItWorks.route)  { SkyGlass { HowItWorksScreen(onBack = { navController.popBackStack() }) } }
                composable(Screen.AppUpdate.route)   { SkyGlass { AppUpdateScreen(onBack = { navController.popBackStack() }) } }
                composable(Screen.Legal.route) { entry -> SkyGlass {
                    LegalScreen(doc = com.holysteps.app.data.LegalDoc.fromRoute(entry.arguments?.getString("doc")), onBack = { navController.popBackStack() })
                } }
                composable(Screen.PrayerList.route)  { SkyGlass { PrayerListScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.Verses.route)      { SkyGlass { VerseMemoryScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.PrayerWalk.route)  { SkyGlass { PrayerWalkScreen(viewModel = vm, state = state, onDone = { navController.popBackStack() },
                    onRouteWalk = { navController.navigate("walk_live?venue=outdoor&prayer=1") { popUpTo(Screen.PrayerWalk.route) { inclusive = true } } }) } }
                composable(Screen.MindfulWalk.route) { SkyGlass { PrayerWalkScreen(viewModel = vm, state = state, onDone = { navController.popBackStack() }, prayerMode = false, mindful = true,
                    onRouteWalk = { navController.navigate("walk_live?venue=outdoor") { popUpTo(Screen.MindfulWalk.route) { inclusive = true } } }) } }
                composable(Screen.WalkSession.route) {
                    SkyGlass { WalkLiveScreen(vm, state, autoStart = false,
                        onFinished = { id -> navController.navigate("walk_summary/$id") { popUpTo(Screen.WalkSession.route) { inclusive = true } } },
                        onBack = { navController.popBackStack() }, onOpenSafety = { go(Screen.Safety.route) }, onOpenTreadmill = { go(Screen.Treadmill.route) }) }
                }
                composable(
                    Screen.WalkLive.route,
                    arguments = listOf(
                        androidx.navigation.navArgument("go") { type = androidx.navigation.NavType.StringType; defaultValue = "0" },
                        androidx.navigation.navArgument("venue") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("plan") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("prayer") { type = androidx.navigation.NavType.StringType; defaultValue = "0" },
                        // From the Today card: the day's walk in minutes and its pace, shown as the target on the setup screen.
                        androidx.navigation.navArgument("mins") { type = androidx.navigation.NavType.StringType; defaultValue = "0" },
                        androidx.navigation.navArgument("pace") { type = androidx.navigation.NavType.StringType; defaultValue = "" }
                    )
                ) { entry ->
                    SkyGlass { WalkLiveScreen(vm, state, autoStart = entry.arguments?.getString("go") == "1",
                        presetVenue = entry.arguments?.getString("venue").orEmpty(),
                        presetPlan = entry.arguments?.getString("plan").orEmpty(),
                        presetPrayer = entry.arguments?.getString("prayer") == "1",
                        targetMinutes = entry.arguments?.getString("mins")?.toIntOrNull()?.coerceIn(0, 120) ?: 0,
                        targetPace = entry.arguments?.getString("pace").orEmpty(),
                        onFinished = { id -> navController.navigate("walk_summary/$id") { popUpTo(Screen.WalkLive.route) { inclusive = true } } },
                        onBack = { navController.popBackStack() }, onOpenSafety = { go(Screen.Safety.route) }, onOpenTreadmill = { go(Screen.Treadmill.route) }) }
                }
                composable(Screen.WalkSummary.route) { entry -> SkyGlass {
                    WalkSummaryScreen(vm, state, id = entry.arguments?.getString("id").orEmpty(), onBack = { navController.popBackStack() })
                } }
                composable("map_privacy") { SkyGlass {
                    com.holysteps.app.ui.screens.MapPrivacyScreen(onBack = { navController.popBackStack() }, unit = state.user.distanceUnit)
                } }
                composable(Screen.WalkStats.route) { SkyGlass {
                    WalkStatsScreen(vm, state, onBack = { navController.popBackStack() }, onOpenWalk = { go("walk_summary/$it") })
                } }
                composable(Screen.Journeys.route)    { SkyGlass { JourneysScreen(viewModel = vm, state = state, onNavigate = go) } }
                composable("outcome_journey/{id}") { entry -> SkyGlass {
                    OutcomeJourneyScreen(
                        id = entry.arguments?.getString("id").orEmpty(),
                        faith = state.user.contentMode.isFaith,
                        onNavigate = go,
                        onBack = { navController.popBackStack() }
                    )
                } }
                composable("search") { SkyGlass { com.holysteps.app.ui.screens.SearchScreen(state, onNavigate = { r -> navController.popBackStack(); go(r) }, onBack = { navController.popBackStack() }) } }
                composable("sleep") { SkyGlass { com.holysteps.app.ui.screens.SleepScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                // Men's / Women's Mental Health: the hub (sessions, Bible stories) and its talks library. hub = "men" | "women".
                composable("mind/{hub}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.MindHubScreen(vm, state, entry.arguments?.getString("hub") ?: "men", onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("mind_talks/{hub}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.MindTalksScreen(vm, state, entry.arguments?.getString("hub") ?: "men", onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable(
                    "calm_check?tag={tag}&session={session}",
                    arguments = listOf(
                        androidx.navigation.navArgument("tag") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("session") { type = androidx.navigation.NavType.StringType; defaultValue = "" }
                    )
                ) { entry ->
                    SkyGlass { com.holysteps.app.ui.screens.CalmCheckScreen(vm, state, entry.arguments?.getString("tag") ?: "", entry.arguments?.getString("session") ?: "",
                        onBack = { navController.popBackStack() }) }
                }
                composable(
                    "bible?book={book}&ch={ch}",
                    arguments = listOf(
                        androidx.navigation.navArgument("book") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("ch") { type = androidx.navigation.NavType.StringType; defaultValue = "1" }
                    )
                ) { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.BibleReaderScreen(vm, state, entry.arguments?.getString("book") ?: "", entry.arguments?.getString("ch")?.toIntOrNull() ?: 1,
                        onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("kids") { SkyGlass { com.holysteps.app.ui.screens.KidsProfilesScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("kids_mode/{id}") { entry ->
                    SkyGlass { com.holysteps.app.ui.screens.KidsModeScreen(vm, state, entry.arguments?.getString("id") ?: "", onNavigate = go, onExit = { navController.popBackStack() }) }
                }
                composable("bible_highlights") { SkyGlass { com.holysteps.app.ui.screens.BibleHighlightsScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("step_milestone/{id}") { entry -> SkyGlass { com.holysteps.app.ui.screens.StepMilestoneCardScreen(entry.arguments?.getString("id") ?: "", state, onBack = { navController.popBackStack() }) } }
                composable("weekly_report") { SkyGlass { com.holysteps.app.ui.screens.WeeklyReportScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("skin_journal") { SkyGlass { com.holysteps.app.ui.screens.CycleLockGate { com.holysteps.app.ui.screens.SkinJournalScreen(vm, state, onBack = { navController.popBackStack() }) } } }
                composable("wake_alarm") { SkyGlass { com.holysteps.app.ui.screens.WakeAlarmScreen(state, onBack = { navController.popBackStack() }) } }
                composable("pricing") { SkyGlass { com.holysteps.app.ui.screens.PricingScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("join?c={c}&t={t}") { entry ->
                    SkyGlass { com.holysteps.app.ui.screens.JoinInviteScreen(vm, state, entry.arguments?.getString("c").orEmpty(), entry.arguments?.getString("t").orEmpty(),
                        onDone = { r -> navController.navigate(r) { popUpTo("join?c={c}&t={t}") { inclusive = true } } },
                        onBack = { navController.popBackStack() }) }
                }
                composable("reading_together") { SkyGlass { com.holysteps.app.ui.screens.ReadingTogetherScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("reading_together/{id}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.ReadingGroupScreen(vm, state, entry.arguments?.getString("id") ?: "", onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("church") { SkyGlass { com.holysteps.app.ui.screens.ChurchScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("church/{id}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.ChurchDetailScreen(vm, state, entry.arguments?.getString("id") ?: "", onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("pray_about") { SkyGlass { com.holysteps.app.ui.screens.PrayerGuideScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("pray_about/{id}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.PrayerTopicScreen(vm, state, entry.arguments?.getString("id") ?: "", onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("sermon_notes") { SkyGlass { com.holysteps.app.ui.screens.SermonNotesScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("morning_light") { SkyGlass { com.holysteps.app.ui.screens.MorningLightScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("food_water") { SkyGlass { com.holysteps.app.ui.screens.FoodWaterScreen(onBack = { navController.popBackStack() }, gender = state.user.gender, pregnant = state.user.cycleGoal == com.holysteps.app.data.CycleGoal.PREGNANT) } }
                composable("habits") { SkyGlass { com.holysteps.app.ui.screens.HabitsScreen(onBack = { navController.popBackStack() }, gender = state.user.gender, pregnant = state.user.cycleGoal == com.holysteps.app.data.CycleGoal.PREGNANT) } }
                composable("strength_log") { SkyGlass { com.holysteps.app.ui.screens.StrengthLogScreen(onBack = { navController.popBackStack() }) } }
                composable("her_cycle") { SkyGlass { com.holysteps.app.ui.screens.SupportHerCycleScreen(state, onBack = { navController.popBackStack() }) } }
                composable("men_care") { SkyGlass { com.holysteps.app.ui.screens.MenCareScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("women_care") { SkyGlass { com.holysteps.app.ui.screens.WomenCareScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("local_privacy") { SkyGlass { com.holysteps.app.ui.screens.LocalPrivacyScreen(teen = isTeen, faith = state.user.contentMode.isFaith,
                    onSetWellness = { vm.setContentMode(com.holysteps.app.data.ContentMode.WELLNESS) }, onOpenLock = { go("app_lock") }, onBack = { navController.popBackStack() }) } }
                composable("app_lock") { SkyGlass { com.holysteps.app.ui.screens.AppLockSettingsScreen(onBackup = { go("backup") }, onBack = { navController.popBackStack() }) } }
                composable("imprint") { SkyGlass { com.holysteps.app.ui.screens.ImprintScreen(onBack = { navController.popBackStack() }) } }
                composable("trust") { SkyGlass { com.holysteps.app.ui.screens.TrustScreen(onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("preg_tools") { SkyGlass { com.holysteps.app.ui.screens.CycleLockGate { com.holysteps.app.ui.screens.PregnancyToolsScreen(onBack = { navController.popBackStack() }) } } }
                composable("symptom_severity") { SkyGlass { com.holysteps.app.ui.screens.CycleLockGate { com.holysteps.app.ui.screens.SeverityScreen(periodStarts = state.periodStarts + state.user.lastPeriodStart, onBack = { navController.popBackStack() }) } } }
                composable("cycle_log") { SkyGlass { com.holysteps.app.ui.screens.CycleLockGate { com.holysteps.app.ui.screens.CycleLogScreen(onBack = { navController.popBackStack() }) } } }
                composable("men_mood") { SkyGlass { com.holysteps.app.ui.screens.MenMoodScreen(faith = state.user.contentMode.isFaith, onBack = { navController.popBackStack() }, gender = state.user.gender, pregnant = state.user.cycleGoal == com.holysteps.app.data.CycleGoal.PREGNANT, age = state.user.birthYear.takeIf { it > 1900 }?.let { java.time.LocalDate.now().year - it }) } }
                composable(Screen.BpCuff.route) { SkyGlass { com.holysteps.app.ui.screens.BloodPressureCuffScreen(onBack = { navController.popBackStack() }) } }
                composable("blood_pressure") { SkyGlass { com.holysteps.app.ui.screens.BloodPressureScreen(state, onBack = { navController.popBackStack() }, onNavigate = { navController.navigate(it) }) } }
                composable("numbers") { SkyGlass { com.holysteps.app.ui.screens.NumbersScreen(state, onBack = { navController.popBackStack() }) } }
                composable("mind_tracks") { SkyGlass { com.holysteps.app.ui.screens.MindTracksScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("mind_track/{id}") { entry -> SkyGlass { com.holysteps.app.ui.screens.MindTrackScreen(entry.arguments?.getString("id").orEmpty(), state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("np_helpers") { SkyGlass { com.holysteps.app.ui.screens.HelpListScreen(onBack = { navController.popBackStack() }) } }
                composable("np_nights") { SkyGlass { com.holysteps.app.ui.screens.NightShiftScreen(onBack = { navController.popBackStack() }) } }
                composable("np_sessions") { SkyGlass { com.holysteps.app.ui.screens.NpSessionsScreen(onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("np_session/{id}") { entry -> SkyGlass { com.holysteps.app.ui.screens.NpSessionScreen(entry.arguments?.getString("id").orEmpty(), onBack = { navController.popBackStack() }) } }
                composable("np_safety") { SkyGlass { com.holysteps.app.ui.screens.SafetyPlanScreen(onBack = { navController.popBackStack() }, cycleGoal = state.user.cycleGoal, hasPostpartumChecks = state.postpartumChecks.isNotEmpty()) } }
                composable("about_you") { SkyGlass { com.holysteps.app.ui.screens.AboutYouScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("daily_truth") { SkyGlass {
                    com.holysteps.app.ui.screens.DailyTruthScreen(
                        state = state,
                        onBack = { navController.popBackStack() },
                        onAction = { action ->
                            when (action) {
                                com.holysteps.app.data.DailyTruth.Action.CHECK_IN -> vm.openCheckIn()
                                com.holysteps.app.data.DailyTruth.Action.CALM -> go("calm_check")
                                com.holysteps.app.data.DailyTruth.Action.WALK -> go("walk")
                                com.holysteps.app.data.DailyTruth.Action.PRAY -> go("faith")
                                com.holysteps.app.data.DailyTruth.Action.MORNING_LIGHT -> go("morning_light")
                                com.holysteps.app.data.DailyTruth.Action.JOURNAL -> go("journal")
                            }
                        }
                    )
                } }
                composable("fasting") { SkyGlass { com.holysteps.app.ui.screens.FastingScreen(vm, state, onBack = { navController.popBackStack() }) } }
                // The iPhone's Breath prayer and Spatial Sanctuary (Faith → Mind → Calm).
                composable("breath_prayer") { SkyGlass { com.holysteps.app.ui.screens.BreathPrayerScreen(onBack = { navController.popBackStack() }) } }
                composable("spatial_sanctuary") { SkyGlass { com.holysteps.app.ui.screens.SpatialSanctuaryScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("tradition_practice") { SkyGlass { com.holysteps.app.ui.screens.TraditionPracticeScreen(state, onBack = { navController.popBackStack() }) } }
                composable("adaptive_coach") { SkyGlass { com.holysteps.app.ui.screens.AdaptiveCoachScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("walk_tracking") { SkyGlass { com.holysteps.app.ui.screens.WalkTrackingScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("cycle_headaches") { SkyGlass { com.holysteps.app.ui.screens.CycleLockGate { com.holysteps.app.ui.screens.HeadachesScreen(vm, state, onBack = { navController.popBackStack() }) } } }
                composable("breath_pace") { SkyGlass { com.holysteps.app.ui.screens.BreathPaceScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                // Sermons are weekly only: the old sermon lists are no longer offered, so an old shortcut or link to them
                // opens this week's sermon instead.
                composable("bible_sermons") { WeeklySermonRedirect(navController) }
                composable("sermon_topics") { WeeklySermonRedirect(navController) }
                composable("true_stories") { SkyGlass { com.holysteps.app.ui.screens.TrueStoriesScreen(paid = state.user.canUse(com.holysteps.app.data.Feature.SANCTUARY_FULL), onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("rhythms") { SkyGlass { com.holysteps.app.ui.screens.RhythmsScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("temperature") { SkyGlass { com.holysteps.app.ui.screens.TemperatureScreen(state, vm, onBack = { navController.popBackStack() }) } }
                composable("headaches") { SkyGlass { com.holysteps.app.ui.screens.HeadacheScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("my_reminders") { SkyGlass { com.holysteps.app.ui.screens.MyRemindersScreen(onBack = { navController.popBackStack() }, onNavigate = go) } }
                composable("year_review") { SkyGlass { com.holysteps.app.ui.screens.YearReviewScreen(state, onBack = { navController.popBackStack() }) } }
                composable("bible_quiz") { SkyGlass { com.holysteps.app.ui.screens.BibleQuizScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("prayer_garden") { SkyGlass { com.holysteps.app.ui.screens.PrayerGardenScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable("bible_walk") { SkyGlass { com.holysteps.app.ui.screens.BibleWalkScreen(vm, state, onBack = { navController.popBackStack() }, onRead = go) } }
                composable("health_helper") { SkyGlass { com.holysteps.app.ui.screens.HealthHelperScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("programs") { SkyGlass { com.holysteps.app.ui.screens.ProgramsScreen(state, onNavigate = go, onBack = { navController.popBackStack() }) } }
                composable("program/{id}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.ReadinessGate(onBack = { navController.popBackStack() }) {
                        com.holysteps.app.ui.screens.ProgramScreen(vm, state, entry.arguments?.getString("id") ?: "", onNavigate = go, onBack = { navController.popBackStack() })
                    }
                } }
                composable("season/{id}") { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.SeasonWalkScreen(vm, state, entry.arguments?.getString("id") ?: "", onBack = { navController.popBackStack() })
                } }
                composable(Screen.FormCoach.route)   { FormCoachScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) }
                composable(Screen.Challenges.route)  { SkyGlass { ChallengesScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.Leagues.route)        { SkyGlass { LeaguesScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.FaithLeagues.route)   { PreviewGlass { FaithLeaguesScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onNavigate = go) } }
                composable("duel_challenge?code={code}", arguments = listOf(androidx.navigation.navArgument("code") { type = androidx.navigation.NavType.StringType; defaultValue = "" })) { entry ->
                    SkyGlass { com.holysteps.app.ui.screens.DuelChallengeScreen(vm, state, entry.arguments?.getString("code").orEmpty().let { c -> if (com.holysteps.app.data.DuelChallenge.isValidCode(c)) c else "" }, onBack = { navController.popBackStack() }, onNavigate = go) }
                }
                composable("faith_family") { SkyGlass { com.holysteps.app.ui.screens.FaithFamilyScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable(Screen.Duels.route)          { SkyGlass { DuelsScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onNavigate = go) } }
                composable(Screen.FamilyRelay.route)    { SkyGlass { FamilyRelayScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.PartnerCoaching.route) { SkyGlass { PartnerCoachingScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }) } }
                composable(Screen.CycleCircles.route)   { SkyGlass { CycleCirclesScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onNavigate = { navController.navigate(it) }) } }
                composable(Screen.TestimonyWall.route)  { SkyGlass { TestimonyWallScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onNavigate = { navController.navigate(it) }) } }
                composable(Screen.Coach.route) { SkyGlass {
                    CoachScreen(
                        state = state, onBack = { navController.popBackStack() }, onNavigate = go, onCheckIn = { vm.openCheckIn() },
                        onAmen = { vm.markCoachWordRead() }, onUndoAmen = { vm.unmarkCoachWordRead() }, onRefreshNote = { vm.refreshAdaptiveCoachNote() }, viewModel = vm
                    )
                } }
                composable(Screen.CoachRoutine.route) { entry -> SkyGlass {
                    com.holysteps.app.ui.screens.ReadinessGate(onBack = { navController.popBackStack() }) {
                        RoutinePlayerScreen(
                            state = state, routineId = entry.arguments?.getString("id").orEmpty(),
                            onComplete = { vm.completeCoachRoutine(it) },
                            onExit = { navController.popBackStack() },
                            onNavigate = { r -> navController.popBackStack(); go(r) }
                        )
                    }
                } }
                composable(Screen.Trends.route) { SkyGlass {
                    TrendsScreen(state = state, onBack = { navController.popBackStack() }, onCheckIn = { vm.openCheckIn() },
                        onPaywall = { vm.showPaywall(com.holysteps.app.data.PaywallReason.TRENDS) })
                } }
                composable(Screen.Vitality.route) {
                    SkyGlass { VitalityScreen(viewModel = vm, state = state, onNavigate = go, onSymptoms = { vm.updateSymptoms(it) }, onPaywall = { vm.showPaywall(it) }) }
                }
                composable(Screen.HabitCircles.route) { SkyGlass {
                    HabitCirclesScreen(viewModel = vm, state = state, onBack = { navController.popBackStack() }, onNavigate = go)
                } }
                composable(Screen.Sanctuary.route) { entry -> PreviewGlass {
                    AudioPrayerScreen(
                        viewModel = vm, state = state, openJourneyId = entry.arguments?.getString("id"),
                        onBack = { navController.popBackStack() },
                        onCalmCheck = { tag, id -> navController.navigate("calm_check?tag=$tag&session=$id") }
                    )
                } }
                composable(Screen.Freedom.route) { SkyGlass {
                    FreedomScreen(viewModel = vm, state = state, onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable(Screen.FreedomUrge.route) { SkyGlass {
                    FreedomUrgeScreen(
                        state = state,
                        onNavigate = { r -> if (r == Screen.FreedomSlip.route) navController.popBackStack(); go(r) },
                        onBack = { navController.popBackStack() }
                    )
                } }
                composable(Screen.FreedomSetup.route) { SkyGlass {
                    FreedomSetupScreen(onBack = { navController.popBackStack() })
                } }
                composable(Screen.FreedomSlip.route) { SkyGlass {
                    FreedomSlipScreen(viewModel = vm, onBack = { navController.popBackStack() }, onOpenMusic = if (state.user.contentMode.isFaith) ({ go(Screen.Music.route) }) else null)
                } }
                composable(Screen.FreedomSettings.route) { SkyGlass {
                    FreedomSettingsScreen(
                        onNavigate = go, onBack = { navController.popBackStack() },
                        onErased = { navController.popBackStack(Screen.Freedom.route, inclusive = true) }
                    )
                } }
                composable(Screen.FreedomPlan.route) { SkyGlass {
                    FreedomPlanScreen(viewModel = vm, onBack = { navController.popBackStack() })
                } }
                composable(Screen.FreedomInsights.route) { SkyGlass {
                    FreedomInsightsScreen(state = state, onBack = { navController.popBackStack() })
                } }
                composable(Screen.Treadmill.route) { SkyGlass { TreadmillScreen(vm, state, onBack = { navController.popBackStack() }) } }
                composable(Screen.HealthConnect.route) { SkyGlass {
                    HealthConnectScreen(
                        onBack = { navController.popBackStack() }, onSync = { force -> vm.syncHealth(force) },
                        insights = state.user.canUse(com.holysteps.app.data.Feature.WEARABLE_INSIGHTS),
                        onUnlock = { vm.showPaywall(com.holysteps.app.data.PaywallReason.WEARABLE_INSIGHTS) }
                    )
                } }
                composable(Screen.Safety.route) { SkyGlass {
                    SafetyScreen(state = state, onBack = { navController.popBackStack() }, onUpgrade = { vm.showPaywall(com.holysteps.app.data.PaywallReason.FAMILY_RELAY) })
                } }
                composable(Screen.FreedomPartner.route) { SkyGlass {
                    FreedomPartnerScreen(state = state, onBack = { navController.popBackStack() })
                } }
                composable(Screen.FreedomBlock.route) { SkyGlass {
                    FreedomSiteBlockScreen(onBack = { navController.popBackStack() })
                } }
                composable("bible_studies") { SkyGlass {
                    com.holysteps.app.ui.screens.BibleStudiesScreen(state, onBack = { navController.popBackStack() }, onNavigate = { navController.navigate(it) },
                        onPaywall = { vm.showPaywall(com.holysteps.app.data.PaywallReason.SANCTUARY) })
                } }
                composable("bible_hard_days") { SkyGlass {
                    com.holysteps.app.ui.screens.BibleHardDaysScreen(vm, state, onNavigate = go, onBack = { navController.popBackStack() })
                } }
                composable("ancient") { SkyGlass {
                    com.holysteps.app.ui.screens.AncientWritingsScreen(onBack = { navController.popBackStack() })
                } }
                composable(Screen.Music.route) { SkyGlass {
                    MusicScreen(onBack = { navController.popBackStack() }, full = state.user.canUse(com.holysteps.app.data.Feature.HYMNS),
                        onPaywall = { vm.showPaywall(com.holysteps.app.data.PaywallReason.HYMNS) }, mode = "gospel",
                        onOpenMine = { navController.navigate("music_mine") })
                } }
                composable("music_mine") { SkyGlass {
                    MusicScreen(onBack = { navController.popBackStack() }, full = state.user.canUse(com.holysteps.app.data.Feature.HYMNS),
                        onPaywall = { vm.showPaywall(com.holysteps.app.data.PaywallReason.HYMNS) }, mode = "mine")
                } }
                composable("music_hymns") { SkyGlass {
                    MusicScreen(onBack = { navController.popBackStack() }, full = state.user.canUse(com.holysteps.app.data.Feature.HYMNS),
                        onPaywall = { vm.showPaywall(com.holysteps.app.data.PaywallReason.HYMNS) }, mode = "hymns")
                } }
                composable(
                    Screen.LiveRoom.route,
                    arguments = listOf(
                        androidx.navigation.navArgument("ct") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("cid") { type = androidx.navigation.NavType.StringType; defaultValue = "" },
                        androidx.navigation.navArgument("rid") { type = androidx.navigation.NavType.StringType; defaultValue = "" }
                    )
                ) { entry -> SkyGlass {
                    LiveRoomScreen(
                        state = state,
                        ct = entry.arguments?.getString("ct").orEmpty(),
                        cid = entry.arguments?.getString("cid").orEmpty(),
                        rid = entry.arguments?.getString("rid").orEmpty(),
                        onBack = { if (!navController.popBackStack()) go(Screen.Home.route) },
                        onUpgrade = { vm.showPaywall(com.holysteps.app.data.PaywallReason.LIVE_ROOMS) }
                    )
                } }
            }
            }

            val liveUi by com.holysteps.app.live.LiveRoomManager.ui.collectAsState()
            val onLiveScreen = currentEntry?.destination?.route?.startsWith("live_room") == true
            val showLiveBar = liveUi.inRoom && !isTeen && !inKids && !onLiveScreen && state.hasCompletedOnboarding
            if (showLiveBar) {
                PremiumGlass {
                    LiveMiniBar(
                        onOpen = { go("live_room") },
                        modifier = Modifier.align(Alignment.BottomCenter).padding(innerPadding).padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // "Keep competing in leagues?": asked once, for someone who was already playing before leagues were opt-in
            // (LeagueConsent). Their place stays meanwhile, shown as their nickname; the Leagues screen keeps asking.
            val leaguesUi by vm.leagues.collectAsState()
            var keepPromptDone by remember { mutableStateOf(!com.holysteps.app.data.LeagueConsent.keepPromptDue(appContext)) }
            if (leaguesUi.askKeep && !isTeen && state.hasCompletedOnboarding && !keepPromptDone) {
                val close = { keepPromptDone = true; com.holysteps.app.data.LeagueConsent.markKeepPrompted(appContext) }
                AlertDialog(
                    onDismissRequest = { close() },
                    title = { Text(com.holysteps.app.data.LeagueConsent.KEEP_TITLE) },
                    text = { Text(com.holysteps.app.data.LeagueConsent.KEEP_BODY.replace("{0}", leaguesUi.nickname)) },
                    confirmButton = { TextButton(onClick = { close(); vm.joinLeague(showName = false) }) { Text(com.holysteps.app.data.LeagueConsent.KEEP_YES) } },
                    dismissButton = { TextButton(onClick = { close(); vm.leaveLeague() }) { Text(com.holysteps.app.data.LeagueConsent.KEEP_NO) } }
                )
            }

            // Faith information (church spaces, Prayer Wall): asked once, right when it's first needed (FaithDataConsent).
            val faithAsk by vm.faithConsentAsk.collectAsState()
            if (faithAsk != null) {
                AlertDialog(
                    onDismissRequest = { vm.answerFaithConsent(false) },
                    title = { Text(com.holysteps.app.data.FaithDataConsent.TITLE) },
                    text = { Text(com.holysteps.app.data.FaithDataConsent.BODY) },
                    confirmButton = { TextButton(onClick = { vm.answerFaithConsent(true) }) { Text(com.holysteps.app.data.FaithDataConsent.AGREE) } },
                    dismissButton = { TextButton(onClick = { vm.answerFaithConsent(false) }) { Text(com.holysteps.app.data.FaithDataConsent.DECLINE) } }
                )
            }

            // Off unless explicitly enabled from Profile. Never interrupt signup or a plan choice.
            LaunchedEffect(inKids) { com.holysteps.app.data.CrashReports.apply(appContext, kids = inKids) }

            // "Your plan has ended": once per end, on the first open after it. What's locked now, that everything
            // saved is kept, and the way back (PlanLapseNotice).
            if (state.lapsedPlans.isNotEmpty() && state.hasCompletedOnboarding && !inKids) {
                var lapseDownload by remember { mutableStateOf(false) }
                val faithMode = state.user.contentMode.isFaith
                val lapsed = state.lapsedPlans
                val title = when {
                    state.lapsedFreeWeek -> com.holysteps.app.data.PlanLapseNotice.TITLE_FREE_WEEK
                    lapsed.size == 1 -> com.holysteps.app.data.PlanLapseNotice.TITLE_ONE.replace("{0}", state.user.nameOf(lapsed.first()))
                    else -> com.holysteps.app.data.PlanLapseNotice.TITLE_MANY
                }
                if (lapseDownload) com.holysteps.app.ui.screens.DownloadMyDataDialog(onDismiss = { lapseDownload = false; vm.dismissPlanLapse() })
                else AlertDialog(
                    onDismissRequest = { vm.dismissPlanLapse() },
                    title = { Text(title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(com.holysteps.app.data.PlanLapseNotice.LOCKED_NOW, fontWeight = FontWeight.SemiBold)
                            com.holysteps.app.data.PlanLapseNotice.lockedLines(lapsed, faithMode).forEach { line ->
                                Row { Text("•", fontSize = 14.sp); Spacer(Modifier.width(6.dp)); Text(line, fontSize = 14.sp) }
                            }
                            Text(com.holysteps.app.data.PlanLapseNotice.BODY)
                            TextButton(onClick = { lapseDownload = true }, contentPadding = PaddingValues(0.dp)) {
                                Text(com.holysteps.app.data.PlanLapseNotice.DOWNLOAD)
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            vm.dismissPlanLapse()
                            com.holysteps.app.data.PlansSheet.open(com.holysteps.app.data.PaywallReason.GENERIC)
                        }) { Text(com.holysteps.app.data.PlanLapseNotice.SEE_PLANS) }
                    },
                    dismissButton = { TextButton(onClick = { vm.dismissPlanLapse() }) { Text(com.holysteps.app.data.PlanLapseNotice.NOT_NOW) } }
                )
            }

            RewardToast(
                event = state.rewardEvent,
                onDismiss = { vm.dismissRewardEvent() },
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 44.dp)
            )

            if (explainer != null && state.hasCompletedOnboarding && !inKids && explainer.id != "chat" && explainer.id != "form_coach") {
                PremiumGlass {
                    ExplainerButton(
                        explainer, onClick = { explainerOpen = explainer },
                        modifier = Modifier
                            .align(if (explainer.id == "prayer_list") Alignment.BottomStart else Alignment.BottomEnd)
                            .padding(innerPadding).padding(horizontal = 14.dp).padding(bottom = if (showLiveBar) 78.dp else 14.dp)
                    )
                }
            }
            explainerOpen?.let {
                androidx.activity.compose.BackHandler { explainerOpen = null }
                PremiumGlass { ExplainerSheet(it, onDismiss = { explainerOpen = null }) }
            }

            if (state.showPaywall && isTeen) {
                // Teen Mode: Google Play only (Family Link asks a parent), never website prices or checkout.
                androidx.activity.compose.BackHandler { vm.dismissPaywall() }
                PremiumGlass { com.holysteps.app.ui.screens.TeenPlansScreen(vm, state, onNavigate = { vm.dismissPaywall(); go(it) }, onBack = { vm.dismissPaywall() }) }
            } else if (state.showPaywall) {
                LaunchedEffect(Unit) {
                    com.holysteps.app.data.AppTelemetry.screenKey("paywall")
                    com.holysteps.app.data.FeatureUse.paywallShown(state.offer != null || state.paywallReason != com.holysteps.app.data.PaywallReason.GENERIC)
                }
                // The phone's Back button closes the plans sheet instead of leaving it stuck on screen.
                androidx.activity.compose.BackHandler { vm.dismissPaywall() }
                PremiumGlass {
                    PaywallScreen(
                        viewModel = vm,
                        reason = state.paywallReason,
                        onDismiss = { vm.dismissPaywall() }
                    )
                }
            }

            val momentNow = state.momentOffer
            if (momentNow != null && !isTeen && !state.showPaywall && state.hasCompletedOnboarding &&
                bottomItems.any { it.first.route == currentEntry?.destination?.route }) {
                androidx.activity.compose.BackHandler { vm.dismissMoment() }
                PremiumGlass { MomentOfferSheet(momentNow, state, onAccept = { vm.acceptMoment() }, onDismiss = { vm.dismissMoment() }) }
            }

            if (showCheckIn && state.hasCompletedOnboarding && !inKids) {
                PremiumGlass {
                    DailyCheckInSheet(
                        viewModel = vm, state = state,
                        onDismiss = { vm.closeCheckIn() },
                        onOpenTrends = { vm.closeCheckIn(); go(Screen.Trends.route) }
                    )
                }
            }

            if (state.hasCompletedOnboarding) PremiumGlass { SafetyOverlayHost(state) }
            if (state.hasCompletedOnboarding && !inKids && !state.showPaywall) com.holysteps.app.ui.screens.LocalOnlyNotices()
            if (state.hasCompletedOnboarding && !inKids) {
                com.holysteps.app.ui.screens.AreaConsentGate(currentEntry?.destination?.route, teen = isTeen, onLeave = { navController.popBackStack() })
                if (!isTeen) com.holysteps.app.ui.screens.FaithConsentGate(state.user.contentMode.isFaith, onWellness = { vm.setContentMode(com.holysteps.app.data.ContentMode.WELLNESS) })
            }
            com.holysteps.app.ui.screens.StorageNotice()
            com.holysteps.app.ui.screens.AppLockGate(onRestoreBackup = { go("backup") })

            // No paid streak repair in Teen Mode: grace days are automatic and free.
            if (state.showStreakShieldStore && !isTeen) {
                PremiumGlass {
                    StreakShieldStoreSheet(
                        currentBalance = state.streakShieldBalance,
                        viewModel = vm,
                        onDismiss = { vm.dismissStreakShieldStore() }
                    )
                }
            }
        }
    }
}

@Composable
private fun RewardToast(event: RewardEvent?, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf<RewardEvent?>(null) }
    if (event != null) shown = event

    LaunchedEffect(event?.id) {
        if (event != null) {
            delay(if (event.big) 3800 else 2200)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = event != null,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier
    ) {
        val e = shown ?: return@AnimatedVisibility
        val harmony = LocalHarmonyTheme.current && !IsLightTheme
        val bg = when {
            harmony -> listOf(HarmonyPlumTop, HarmonyCardFill)
            e.big -> listOf(Color(0xFFF59E0B), Color(0xFFDB2777), Color(0xFF7C3AED))
            else -> listOf(Color(0xFF2D1B69), BgSurface)
        }
        val borderCol = if (harmony) HarmonyGoldEdge.copy(alpha = 0.42f) else NeutralOverlay(0.25f)
        Row(
            Modifier
                .padding(horizontal = 20.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(bg))
                .border(1.dp, borderCol, RoundedCornerShape(20.dp))
                .clickable { onDismiss() }
                .padding(horizontal = 16.dp, vertical = if (e.big) 16.dp else 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(e.emoji, fontSize = if (e.big) 30.sp else 22.sp)
            Spacer(Modifier.width(12.dp))
            Text(e.title, color = Color.White, fontSize = if (e.big) 15.sp else 14.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (e.points > 0) {
                Box(
                    Modifier
                        .then(
                            if (harmony) Modifier.satinGold(RoundedCornerShape(12.dp))
                            else Modifier.clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.2f))
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        "+${e.points}",
                        color = if (harmony) HarmonyOnGold else Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
internal fun HolyStepsTabBar(
    tabs: List<Triple<String, androidx.compose.ui.graphics.vector.ImageVector, String>>,
    isSelected: (String) -> Boolean,
    onSelect: (String) -> Unit,
) {
    val light = IsLightTheme
    val harmony = LocalHarmonyTheme.current && !light
    // Icons-only Harmony bar for both Dark and Light (Pearl keeps its labelled bar).
    val iconsOnly = LocalHarmonyTheme.current && !LocalPearlTheme.current
    val largeLabels = androidx.compose.ui.platform.LocalDensity.current.fontScale >= 1.3f
    val richDark = RichDark
    val richLight = RichLight
    val rich = richDark || richLight
    // The chosen tab: a soft gold light behind a gold icon in the rich looks (violet elsewhere), and a gold line above it.
    val chosenGlow = if (rich) Color(0xFFE2BE76).copy(alpha = if (richLight) 0.30f else 0.26f) else HarmonyRingFaith.copy(alpha = 0.45f)
    val chosenLine = if (rich) satinGoldBrush(richLight) else androidx.compose.ui.graphics.SolidColor(HarmonyGoldButton.copy(alpha = 0.8f))
    val scrim = BgDark.takeIf { it.alpha > 0f } ?: Color.Black
    val line = when {
        richLight -> Color(0xFFDDD3C2)
        iconsOnly && light -> Color.White.copy(alpha = 0.9f)
        light -> Color(0xFFE4DCCF)
        harmony -> HarmonyGoldEdge.copy(alpha = 0.24f)
        else -> NeutralOverlay(0.10f)
    }
    val bar = when {
        richLight -> Modifier.background(Brush.verticalGradient(listOf(Color(0xFFF6F1E8), Color(0xFFEFE8DC))))
        iconsOnly && light -> Modifier.background(Brush.verticalGradient(listOf(Color(0xE6FBF6F4), Color(0xF2F3EAE8))))
        light -> Modifier.background(Color(0xFFFBF8F3))
        richDark -> Modifier.background(Brush.verticalGradient(listOf(Color(0xFF121828), Color(0xFF0E1322))))
        harmony -> Modifier.background(
            Brush.verticalGradient(listOf(HarmonyPlumMid.copy(alpha = 0.88f), HarmonyPlumBottom.copy(alpha = 0.96f)))
        )
        else -> Modifier.background(Brush.verticalGradient(listOf(scrim.copy(alpha = 0.10f), scrim.copy(alpha = 0.45f))))
    }
    NavigationBar(
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        modifier = bar
            .drawBehind { drawRect(line, size = androidx.compose.ui.geometry.Size(size.width, 1.dp.toPx())) }
    ) {
        tabs.forEach { (route, icon, label) ->
            val selected = isSelected(route)
            NavigationBarItem(
                icon = {
                    if (iconsOnly) {
                        // Harmony: icons only. The chosen tab glows violet behind a peach icon, with a gold line above it.
                        Box(
                            Modifier
                                .size(if (largeLabels) 30.dp else 44.dp)
                                .drawBehind {
                                    if (selected) {
                                        drawCircle(
                                            Brush.radialGradient(listOf(chosenGlow, Color.Transparent), center, size.minDimension / 2),
                                            radius = size.minDimension / 2
                                        )
                                        drawRect(
                                            chosenLine,
                                            topLeft = androidx.compose.ui.geometry.Offset(size.width * 0.15f, -8.dp.toPx()),
                                            size = androidx.compose.ui.geometry.Size(size.width * 0.7f, 1.5.dp.toPx())
                                        )
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) { Icon(icon, contentDescription = label, modifier = Modifier.size(26.dp)) }
                    } else Icon(
                        icon,
                        contentDescription = label,
                        modifier = Modifier.size(22.dp)
                    )
                },
                // Every theme names its tabs under the icons (as on iOS), so people can tell Home, Faith, Fitness apart.
                alwaysShowLabel = true,
                label = {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = if (iconsOnly) 11.sp else MaterialTheme.typography.labelSmall.fontSize,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        // Use the whole label slot for letters before wrapping at larger scales.
                        letterSpacing = 0.sp,
                        lineHeight = 12.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                },
                selected = selected,
                onClick = { onSelect(route) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor   = when {
                        richLight -> Color(0xFF7F5C2B)
                        iconsOnly && light -> Color(0xFF8A6534)
                        light -> Color(0xFF1F1B16)
                        harmony -> HarmonyPeachItalic
                        else -> PurpleLight
                    },
                    selectedTextColor   = when {
                        richLight -> Color(0xFF7F5C2B)
                        iconsOnly && light -> Color(0xFF8A6534)
                        light -> Color(0xFF1F1B16)
                        harmony -> HarmonyPeachItalic
                        else -> PurpleLight
                    },
                    indicatorColor      = when {
                        iconsOnly -> Color.Transparent
                        light -> Color(0xFFEAE3D8)
                        harmony -> Color.Transparent
                        else -> NeutralOverlay(0.12f)
                    },
                    unselectedIconColor = TextMuted,
                    unselectedTextColor = TextMuted
                )
            )
        }
    }
}

/** A thin outline cross for the Faith tab (the Material icon set has no cross). */
private val CrossIcon: androidx.compose.ui.graphics.vector.ImageVector by lazy {
    androidx.compose.ui.graphics.vector.ImageVector.Builder("Cross", 24.dp, 24.dp, 24f, 24f).apply {
        addPath(
            pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString("M12,3 L12,21 M6.5,8.5 L17.5,8.5").toNodes(),
            stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = 1.7f,
            strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round
        )
    }.build()
}

/** True while a child's space ("kids_mode/{id}") is anywhere in the back stack (public API only: getBackStackEntry). */
private fun kidsInStack(nav: androidx.navigation.NavController): Boolean =
    runCatching { nav.getBackStackEntry(KIDS_MODE_ROUTE) }.isSuccess

private const val KIDS_MODE_ROUTE = "kids_mode/{id}"

/** Replaces a retired sermon-list screen: goes straight to this week's sermon. */
@androidx.compose.runtime.Composable
private fun WeeklySermonRedirect(navController: androidx.navigation.NavHostController) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val id = com.holysteps.app.data.SermonWeek.current(ctx).id
        navController.navigate("sanctuary/$id") {
            val here = navController.currentDestination?.id
            if (here != null) popUpTo(here) { inclusive = true }
        }
    }
}
