package com.holysteps.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.collectAsState
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.ActivityDetector
import com.holysteps.app.data.StepSyncScheduler
import com.holysteps.app.data.ReminderScheduler
import com.holysteps.app.navigation.HolyStepsNavHost
import com.holysteps.app.ui.theme.HolyStepsTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle

class MainActivity : ComponentActivity(), SensorEventListener {

    private val vm: AppViewModel by viewModels()
    private var sensorManager: SensorManager? = null
    private var stepSensor: Sensor? = null
    private var permissionsAsked = false

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
            vm.setStepPermission(hasStepPermission())
            registerStepSensor()
            ReminderScheduler.schedule(this, vm.state.value.user.reminderTime)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Draw into the camera-cutout area so a landscape phone has no black bar on the notch side; the app is already
        // edge-to-edge and every screen keeps its own insets padding, so content stays clear of the status bar.
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode = android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        ReminderScheduler.ensureChannel(this)
        com.holysteps.app.audio.VoicePace.init(this)
        com.holysteps.app.data.PlanOverridesLoader.init(this)   // the admin console: Free or paid
        com.holysteps.app.data.PlayUpdates.attach(this)   // Google Play build: offers and installs new versions
        runCatching { com.holysteps.app.audio.SleepSoundStore.load(this) }   // last night's sleep sounds, for today's plan
        com.holysteps.app.data.InstallAttribution.start(this)   // anonymous install count (campaign, "how did you hear"), once per install
        com.holysteps.app.billing.PurchaseRegion.init(this)
        if (com.holysteps.app.data.WebPayments.viaPlay) {
            // Billing needs the foreground Activity too. External checkout remains disabled for Play releases.
            com.holysteps.app.billing.PlayLinkOut.attach(this)
            if (com.holysteps.app.data.WebPayments.PLAY_LINK_OUT) com.holysteps.app.billing.PlayLinkOut.init(this)
        }

        sensorManager = getSystemService(SENSOR_SERVICE) as? SensorManager
        stepSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        vm.setHasStepSensor(stepSensor != null)

        // Ask for step + notification permissions once onboarding is done
        lifecycleScope.launchWhenStarted {
            vm.state.first { it.hasCompletedOnboarding }
            requestPermissionsIfNeeded()
        }

        // While HolySteps is on screen, read the ring or watch every 3 minutes, so a walk with the phone set down shows up
        // as the ring app passes its steps to Health Connect. (Does nothing when no ring or watch is connected.)
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    kotlinx.coroutines.delay(3 * 60_000L)
                    vm.syncHealth(force = true)
                }
            }
        }

        if (savedInstanceState == null) vm.openRoute(safeRoute(intent))
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                while (true) {
                    if (com.holysteps.app.data.FirebaseGate.currentUser(applicationContext) != null)
                        runCatching { com.holysteps.app.data.AccountPass.refresh(applicationContext, watch = true) }
                    kotlinx.coroutines.delay(15_000L)
                }
            }
        }

        // Weather, air pressure, light and screen time for the headache diary: now, and every 3 hours in the background.
        com.holysteps.app.data.EnvLog.schedule(this)
        lifecycleScope.launch {
            repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
                runCatching { com.holysteps.app.data.EnvLog.record(applicationContext, foreground = true) }
            }
        }

        setContent {
            val state by vm.state.collectAsState()
            // Dark clock and battery icons on the light themes, light ones on the rest, whatever the phone's own mode.
            val lightBars = state.themeMode == com.holysteps.app.data.ThemeMode.LIGHT || state.themeMode == com.holysteps.app.data.ThemeMode.PEARL || state.themeMode == com.holysteps.app.data.ThemeMode.CANVAS_LIGHT
            androidx.compose.runtime.LaunchedEffect(lightBars) {
                androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = lightBars
                    isAppearanceLightNavigationBars = lightBars
                }
            }
            // Play in-app review: after a 7-day walk or prayer streak, at most once every 90 days (ReviewPrompt).
            val goodMoment = state.user.walkStreak >= com.holysteps.app.data.ReviewPrompt.STREAK_DAYS || state.user.prayerStreak >= com.holysteps.app.data.ReviewPrompt.STREAK_DAYS
            androidx.compose.runtime.LaunchedEffect(goodMoment) {
                if (goodMoment) {
                    kotlinx.coroutines.delay(4_000)
                    com.holysteps.app.data.ReviewPrompt.maybeAsk(this@MainActivity, vm.state.value.user.walkStreak, vm.state.value.user.prayerStreak)
                }
            }
            // Patent design-around P2: walking-streak badges and step-goal pledges already earned stay earned (noted once).
            androidx.compose.runtime.LaunchedEffect(state.loaded) {
                if (state.loaded) runCatching { com.holysteps.app.data.LegacyStreakBadges.snapshotOnce(applicationContext, vm.state.value) }
            }
            HolyStepsTheme(themeMode = state.themeMode) {
                androidx.compose.runtime.CompositionLocalProvider(
                    com.holysteps.app.data.LocalContentMode provides state.user.contentMode,
                    com.holysteps.app.data.LocalFitnessFaith provides com.holysteps.app.data.effectiveFitnessFaith(state.user.contentMode, state.user.fitnessFaith)
                ) {
                    TabletFrame { HolyStepsNavHost(vm) }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        vm.openRoute(safeRoute(intent))
    }

    /** Only in-app destinations we expect from our own notifications are honored. Every screen "Your rhythms" can learn
     *  (FeatureSearch's catalog) is listed, so a routine reminder opens its screen; none of these act on arrival. */
    private fun safeRoute(intent: Intent?): String? {
        // An address (holysteps://…, from the website after paying): only AppLinks' own routes, never the extras, so a
        // web page can't steer the app anywhere else.
        intent?.data?.let { uri ->
            // HolySteps Link: the computer's code is in the address's fragment (never sent to any server). It only fills
            // in the confirm screen; nothing is sent until the person taps Send there.
            if (com.holysteps.app.data.LinkCode.isLinkAddress(uri.scheme, uri.host, uri.path)) {
                val code = (com.holysteps.app.data.LinkCode.parseFragment(uri.encodedFragment) as? com.holysteps.app.data.LinkCode.Parsed.Ok)?.code
                if (code != null) com.holysteps.app.data.ComputerLink.offer(code)
                return "link_computer"
            }
            val route = com.holysteps.app.data.AppLinks.route(uri.scheme, uri.host, uri.path, uri.encodedQuery, uri.encodedFragment)
            // A Faith Family token on a group, safety, partner or duel invite (ft=): offered after that flow, never sent.
            com.holysteps.app.data.AppLinks.familyToken(uri.scheme, uri.host, uri.path, uri.encodedFragment)
                ?.let { runCatching { com.holysteps.app.data.FaithFamily.offer(this, it) } }
            return route
        }
        val raw = intent?.getStringExtra("open_route") ?: return null
        // A route that acts on arrival needs this app's own seal; without one it only opens the screen (or nothing).
        val r = if (com.holysteps.app.data.RouteSeal.needsSeal(raw) && !com.holysteps.app.data.RouteSeal.valid(this, raw, intent?.getStringExtra(com.holysteps.app.data.RouteSeal.EXTRA)))
            (if (raw == "walk_live?go=1") "walk_live" else return null) else raw
        return r.takeIf { Regex("""^(bring_data|faith_family|calm_check|challenges|cycle_circles|cycle_log|duels|duel_challenge(\?code=[A-HJ-NP-Z2-9]{12})?|faith_leagues|family_relay|form_coach|health_connect|how_it_works|leagues|legal/(privacy|terms)|mens_health|partner_coaching|pray_about|preg_tools|profile|rewards|symptom_severity|testimony_wall|walk|breath_prayer|spatial_sanctuary|adaptive_coach|fasting|about_you|strength_log|mind_tracks|true_stories|app_update|plans|faith|audio|coach|trends|health_helper|programs|vitality|cycle|habit_circles|devotional|journal|chat|prayer_list|prayer_garden|headaches|backup|temperature|rhythms|sermon_topics|bible_sermons|men_care|women_care|men_mood|her_cycle|bible_quiz|year_review|my_reminders|food_water|verses|journeys|outcome_journey/[a-z0-9_]{1,40}|prayer_walk|mindful_walk|walk_session|breath_pace|bible_walk|bible_highlights|kids|skin_journal|new_parents|baby|body|freedom|freedom_urge|freedom_partner|freedom_block|safety|music|sleep|weekly_report|morning_light|wake_alarm|blood_pressure|bible(\?book=[A-Za-z0-9%]{1,60}&ch=\d{1,3})?|ancient|bible_highlights|pricing|reading_together|reading_together/[A-Za-z0-9]{6,40}|church|church/[A-Za-z0-9]{6,40}|sermon_notes|sanctuary/[a-z0-9_]{1,40}|season/[a-z0-9_]{1,40}|walk_live(\?go=1)?|treadmill|walk_summary/[a-z0-9_]{1,40}|walk_stats|step_milestone/(m2500|m4000|m4400|m5000|m7000|mAge|m9800|m8200avg)|coach_routine/[a-z0-9_]{1,40}|live_room(\?ct=(sg-)?(habit|cycle|family|faith)&cid=[A-Za-z0-9_-]{6,64}&rid=[A-Za-z0-9_-]{6,64})?)$""").matches(it) }
    }

    private fun requestPermissionsIfNeeded() {
        if (permissionsAsked) return
        permissionsAsked = true
        val needed = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED
        ) needed += Manifest.permission.ACTIVITY_RECOGNITION
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) needed += Manifest.permission.POST_NOTIFICATIONS
        if (needed.isEmpty()) {
            registerStepSensor()
            ReminderScheduler.schedule(this, vm.state.value.user.reminderTime)
        } else {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    private fun hasStepPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED

    private fun registerStepSensor() {
        val s = stepSensor ?: return
        if (!hasStepPermission()) return
        sensorManager?.unregisterListener(this)
        sensorManager?.registerListener(this, s, SensorManager.SENSOR_DELAY_UI)
        // Background step capture so steps walked while the app is closed land on the right day.
        StepSyncScheduler.schedule(applicationContext)
        // And let the phone wake the app when you start walking, running or driving.
        ActivityDetector.syncAsync(applicationContext)
    }

    // The calendar day can change while the app is open (midnight, time zone, manual clock change).
    private val dayChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) { vm.refreshDay() }
    }
    private var dayReceiverRegistered = false

    override fun onStart() {
        super.onStart()
        com.holysteps.app.data.FeatureUse.appForeground()   // anonymous daily counts (no id), sent once a day
        com.holysteps.app.data.AppLock.onForeground(this)  // the optional app lock (Profile → Privacy)
        vm.setStepPermission(hasStepPermission())   // re-checked every time: the user may have changed it in Settings
        registerStepSensor()
        vm.refreshDay()
        vm.showPaymentMessages(this)   // Google Play's own "fix your payment" message during grace or an account hold
        vm.syncHealth()          // rings and watches through Health Connect (throttled; does nothing if not connected)
        com.holysteps.app.data.FaithFamilySync.onForeground(this)   // sealed family counts, once a day (no account, no id)
        if (!dayReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(Intent.ACTION_DATE_CHANGED)
                addAction(Intent.ACTION_TIME_CHANGED)
                addAction(Intent.ACTION_TIMEZONE_CHANGED)
            }
            ContextCompat.registerReceiver(this, dayChangeReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            dayReceiverRegistered = true
        }
    }

    override fun onStop() {
        super.onStop()
        if (dayReceiverRegistered) {
            runCatching { unregisterReceiver(dayChangeReceiver) }
            dayReceiverRegistered = false
        }
        sensorManager?.unregisterListener(this)
        com.holysteps.app.data.FeatureUse.appBackground()
        com.holysteps.app.data.AppLock.onBackground()
        // Flush the newest reading so steps taken since the last throttled update aren't lost when the
        // app goes to the background.
        if (latestSensorTotal > lastForwardedSteps) {
            lastForwardedSteps = latestSensorTotal
            lastForwardedAt = System.currentTimeMillis()
            vm.onStepSensor(latestSensorTotal)
        }
    }

    // Throttle: forward every 10 steps or 15 s, not every single step (saves battery + storage writes)
    private var lastForwardedSteps = -1L
    private var lastForwardedAt = 0L
    private var latestSensorTotal = -1L

    override fun onSensorChanged(event: SensorEvent?) {
        if (event?.sensor?.type != Sensor.TYPE_STEP_COUNTER) return
        val total = event.values[0].toLong()
        latestSensorTotal = total
        val now = System.currentTimeMillis()
        if (lastForwardedSteps < 0 || total - lastForwardedSteps >= 10 || total < lastForwardedSteps ||
            now - lastForwardedAt >= 15_000) {
            lastForwardedSteps = total
            lastForwardedAt = now
            vm.onStepSensor(total)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

/**
 * Tablets, foldables and landscape: the app is designed for a phone-width column, so on wide screens it stays that
 * width, centered, instead of stretching cards and lines of text across the whole screen.
 */
@androidx.compose.runtime.Composable
internal fun TabletFrame(content: @androidx.compose.runtime.Composable () -> Unit) {
    // A real tablet (smallest dimension >= 600dp) reads better as a centered column than as full-width stretched content.
    // A phone is never a tablet by this test, so it fills the whole screen in BOTH portrait and landscape — in landscape
    // the width tops 600dp, but keying off smallestScreenWidthDp (orientation-independent) keeps the phone edge-to-edge
    // instead of clamping it to a narrow column with dark bars on the sides.
    val isTablet = androidx.compose.ui.platform.LocalConfiguration.current.smallestScreenWidthDp >= 600
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxSize().background(com.holysteps.app.ui.theme.BgDark)
    ) {
        if (!isTablet) content()
        else androidx.compose.foundation.layout.Box(
            Modifier.align(androidx.compose.ui.Alignment.TopCenter)
                .width(TABLET_MAX_WIDTH).fillMaxHeight()
        ) { content() }
    }
}

/** The widest the app's reading column gets on a tablet. */
internal val TABLET_MAX_WIDTH = 600.dp

