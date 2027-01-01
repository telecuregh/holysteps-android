package com.holysteps.app.data

import android.annotation.SuppressLint
import android.app.Application
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.AndroidViewModel
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import com.holysteps.app.security.LocationIntegrityChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Records walks with the screen off and the phone in a pocket. It runs in two ways:
 *
 *  - Steps only (the prayer walk screen): keeps the step counter listened to and filed, as it always did.
 *  - Recording ([ACTION_RECORD]): also measures the walk with [WalkAccumulator] (pace bands, plan, GPS route), updates
 *    [WalkLive] every second, and saves the result when it ends. A walk the phone started by itself ("auto") ends by
 *    itself after a few minutes of standing still, or once the phone is in a vehicle, and is only kept if it was a real walk.
 *
 * The step counter is cumulative and counts in hardware, so no steps are lost and no wake lock is needed. Readings go
 * through the same baseline and ledger as the app and the background worker, so the three can never double-count.
 */
class WalkForegroundService : Service(), WalkLive.Controller {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Readings are cumulative, so only the newest matters. A conflated channel with ONE consumer guarantees they
    // are written in order; independent coroutines per reading could finish out of order and double-count.
    private val readings = Channel<Long>(Channel.CONFLATED)

    private var sensorManager: SensorManager? = null
    private var sensorListener: SensorEventListener? = null
    private var sessionBaseline = -1L
    private var lastNotifyAt = 0L
    private var foregroundOk = false

    // Recording
    @Volatile private var acc: WalkAccumulator? = null
    @Volatile private var begun = false
    @Volatile private var finishing = false
    private var auto = false
    private var unit = DistanceUnit.MILES
    private var faithMode = false
    private var startWallMs = 0L
    private var startElapsed = 0L
    @Volatile private var lastStepElapsed = 0L
    private var vehicleSince = 0L
    private var tickJob: Job? = null
    private var fused: FusedLocationProviderClient? = null
    private var fusedCallback: LocationCallback? = null
    private var locationManager: LocationManager? = null
    private var platformListener: LocationListener? = null
    @Volatile private var lastLive = LiveWalk()
    /** When activity recognition last said "still" (0 = it has not, or you have moved since). */
    @Volatile private var stillHintAt = 0L
    /** Judges each GPS fix (mock location is dropped; the rest is noted for the trust report). Made in onCreate. */
    private lateinit var locIntegrity: LocationIntegrityChecker
    /** The motion sensor, read only so [locIntegrity] can tell a moving GPS on a phone that lies still. */
    private var accelListener: SensorEventListener? = null
    /** The prayer walk running with this walk (outdoor, with GPS, when the person turned it on). */
    @Volatile private var prayerSession: PrayerSession? = null
    @Volatile private var latestPrayer: PrayerWalkEngine.Moment? = null
    @Volatile private var latestPrayerAt = 0L
    /** Spoken plan cues (phase starts, a ten-second heads-up, plan done), made on the phone so they work with the screen off. */
    private var planVoice = TrainingCues.WalkPlanVoice()
    private var coachVoice: com.holysteps.app.audio.TrainingVoice? = null
    /** The prayer walk is reading prayers aloud: its voice has the floor, so plan cues stay quiet. */
    @Volatile private var prayerAloud = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        locIntegrity = LocationIntegrityChecker(this)
        locIntegrity.evaluateStaticRisks()
        scope.launch { com.holysteps.app.security.TrustReporter.report(applicationContext, locIntegrity) }
        createChannels(this)
        scope.launch {
            for (total in readings) {
                if (sessionBaseline < 0) sessionBaseline = total
                runCatching { recordStepsToLedger(applicationContext, total, todayString()) }
                val now = SystemClock.elapsedRealtime()
                acc?.let { it.onSteps(total, now); lastStepElapsed = now }
                if (acc == null) updateNotification(null, (total - sessionBaseline).coerceAtLeast(0).toInt())
            }
        }
        // Safety net: nothing here is ever this long. Prevents an orphaned service if the screen never signals the end.
        scope.launch { delay(MAX_SESSION_MS); if (acc != null) finishAndSave() else stopSelf() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                if (acc != null) finishAndSave() else stopSelf()
            }
            ACTION_RECORD -> beginRecording(intent)
            else -> {
                // Every startForegroundService() call must be answered with startForeground(), even when already running.
                if (!ensureForeground(false, buildNotification(null, 0))) { stopSelf(); return START_NOT_STICKY }
                if (sensorListener == null) startListening()
            }
        }
        // Not sticky: restarting from the background is not allowed on modern Android. Nothing is lost: the hardware
        // counter keeps counting and the background worker files the steps.
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (WalkLive.controller === this) WalkLive.controller = null
        silenceCoach()
        prayerSession?.finish(); prayerSession = null
        stopLocation()
        stopListening()
        readings.close()
        scope.cancel()
        val interrupted = acc != null
        if (interrupted) { acc = null; WalkLive.publish(LiveWalk()) }
        // A walk that ended normally already told the circle. One the system cut short must not look like "finished".
        if (interrupted) SafetyManager.onWalkInterrupted() else SafetyManager.onWalkEnded()
        super.onDestroy()
    }

    // ── Recording ────────────────────────────────────────────────────────────

    private fun beginRecording(intent: Intent) {
        if (begun) { ensureForeground(false, buildNotification(lastLive.takeIf { it.started }, 0)); return }
        begun = true
        val venue = WalkVenue.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_VENUE) } ?: WalkVenue.OUTDOOR
        val warmCool = intent.getBooleanExtra(EXTRA_WARM_COOL, true)
        auto = intent.getBooleanExtra(EXTRA_AUTO, false)
        val prayer = intent.getBooleanExtra(EXTRA_PRAYER, false) && !auto && venue == WalkVenue.OUTDOOR
        val plan = walkPlanById(intent.getStringExtra(EXTRA_PLAN)).let { if (warmCool) it else it.withoutWarmCool() }
        // Location: needs the permission, and from the background (an auto start) the all-the-time permission too.
        val wantLocation = venue == WalkVenue.OUTDOOR && WalkRecorder.hasFineLocation(this) &&
            (!auto || WalkRecorder.hasBackgroundLocation(this))
        if (!ensureForeground(wantLocation, buildNotification(null, 0))) { begun = false; stopSelf(); return }
        WalkLive.controller = this
        if (sensorListener == null) startListening()
        scope.launch {
            val prefs = runCatching { holyDataStore.data.first() }.getOrNull()
            // Weight, height, and the step length this person's earlier GPS walks measured.
            val body = WalkBody(
                prefs?.get(PrefKeys.WALK_WEIGHT_KG) ?: 0, prefs?.get(PrefKeys.WALK_HEIGHT_CM) ?: 0,
                runCatching { learnedStepM(parseWalkRecords(prefs?.get(PrefKeys.WALK_RECORDS) ?: "[]")) }.getOrNull() ?: 0.0
            )
            unit = (prefs?.get(PrefKeys.DISTANCE_UNIT))?.let { n -> DistanceUnit.entries.firstOrNull { it.name == n } }
                ?: defaultDistanceUnit(Locale.getDefault().country)
            // Faith in Fitness: prayers and "Was this a prayer walk?" only at Full; Light and Fitness only get the neutral twins.
            // Preferences that can't be read: neutral (never prayers by default).
            faithMode = prefs?.fitnessFaith()?.let { it == FitnessFaith.FULL } ?: false
            startWallMs = System.currentTimeMillis()
            startElapsed = SystemClock.elapsedRealtime(); waterSent.clear()
            lastStepElapsed = startElapsed
            val a = WalkAccumulator(venue, plan, body, startWallMs, startElapsed, auto)
            // With a step counter it may read, footsteps decide whether the walker is moving (GPS alone drifts while
            // standing). Without one, or without Physical activity, the walk falls back to GPS speed (or, indoors, the clock).
            a.stepSensor = runCatching {
                (getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) != null &&
                    WalkRecorder.hasActivityPermission(applicationContext)
            }.getOrDefault(true)
            a.gpsAvailable = wantLocation && startLocation()
            planVoice = TrainingCues.WalkPlanVoice()
            prayerAloud = prayer && a.gpsAvailable && (prefs?.get(PrefKeys.PRAYER_ALOUD) ?: false)
            if (prayer && a.gpsAvailable) {
                val faith = faithMode
                prayerSession = PrayerSession(applicationContext, scope, faith, prefs?.get(PrefKeys.PRAYER_ALOUD) ?: false,
                    seed = (startWallMs xor (startWallMs ushr 32)).toInt()) { m -> onPrayer(m) }
            }
            acc = a
            WalkLive.publish(a.snapshot(startElapsed))
            if (!auto) FeatureUse.count("walk_started")
            tickJob = launch { tickLoop() }
            // Keep walking groups current while the phone is in a pocket: about every 45 seconds, when this walk has
            // new steps. What is sent is the day's count as the step guard credited it (every reading of this walk has
            // been through recordStepsToLedger above), never the walk's own raw count.
            launch {
                var sent = -1
                while (isActive && !finishing) {
                    delay(45_000)
                    val live = lastLive.steps
                    if (live != sent) { runCatching { MissionBackgroundSync.run(applicationContext) }; sent = live }
                }
            }
            SafetyManager.onWalkStarted()
        }
    }

    private val waterSent = mutableSetOf<Int>()

    private suspend fun tickLoop() {
        while (scope.isActive && !finishing) {
            delay(1000)
            val a = acc ?: continue
            val now = SystemClock.elapsedRealtime()
            a.tick(now)
            val snap = a.snapshot(now)
            lastLive = snap
            WalkLive.publish(snap)
            updateNotification(snap, snap.steps)
            speakPlanCue(snap)
            HealthHelper.waterMark(snap.activeSec, waterSent)?.let { m -> waterSent += m; runCatching { HealthHelper.walkWater(applicationContext, m) } }
            if (checkAutoEnd(snap, now)) return
        }
    }

    /** Says what the plan wants next, if anything. Never lets a speech problem touch the walk. */
    private fun speakPlanCue(snap: LiveWalk) {
        runCatching {
            val line = planVoice.onTick(snap.plan, snap.cursor, snap.paused) ?: return
            if (prayerAloud || !com.holysteps.app.audio.TrainingVoice.savedOn(applicationContext)) return
            val voice = coachVoice ?: com.holysteps.app.audio.TrainingVoice(applicationContext).also { coachVoice = it }
            voice.say(line)
        }
    }

    private fun silenceCoach() {
        runCatching { coachVoice?.shutdown() }
        coachVoice = null
    }

    /** True if the walk was ended. A walk the phone started itself also ends itself; a walk someone started does not. */
    private fun checkAutoEnd(snap: LiveWalk, now: Long): Boolean {
        if (!auto) return false
        if (snap.movement == Movement.VEHICLE) {
            if (vehicleSince == 0L) vehicleSince = now
            if (now - vehicleSince >= AUTO_VEHICLE_END_MS) { finishAndSave(); return true }
        } else vehicleSince = 0L
        if (!snap.paused && now - lastStepElapsed >= AUTO_IDLE_END_MS) { finishAndSave(); return true }
        // The phone itself says you've stopped and there have been no footsteps for a while: no need to wait the full time.
        val still = stillHintAt
        if (!snap.paused && still != 0L && now - still >= AUTO_STILL_END_MS && now - lastStepElapsed >= AUTO_STILL_NO_STEPS_MS) { finishAndSave(); return true }
        return false
    }

    private fun finishAndSave() {
        val a = acc ?: run { stopSelf(); return }
        if (finishing) return
        finishing = true
        tickJob?.cancel()
        stopLocation()
        silenceCoach()
        SafetyManager.onWalkEnded()
        val now = SystemClock.elapsedRealtime()
        val wasAuto = auto
        val prayed = prayerSession?.finish().orEmpty()
        prayerSession = null; latestPrayer = null; walkPrayLine = null
        val rec = a.finish(now, System.currentTimeMillis(), "w$startWallMs").copy(prayers = prayed.size)
        val route = a.lastRoute
        acc = null
        val keep = if (wasAuto) shouldKeepAutoWalk(rec.activeSec, rec.distanceM, rec.steps) else rec.activeSec >= 20
        scope.launch {
            if (keep && WalkFiles.save(applicationContext, rec, route, prayed)) {
                if(!wasAuto && rec.activeSec >= 60) AccountActivityCounts.report(applicationContext,"walk_finish")
                if (prayed.isNotEmpty()) runCatching {
                    applicationContext.holyDataStore.edit { it[PrefKeys.PRAYER_PLACES] = (it[PrefKeys.PRAYER_PLACES] ?: 0) + prayed.size }
                }
                WalkLive.publishFinished(WalkLive.Finished(rec.copy(hasRoute = rec.hasRoute && route.size >= 2), route))
                if (wasAuto) notifySaved(rec)
            } else if (wasAuto) {
                runCatching { applicationContext.holyDataStore.edit { it[PrefKeys.AUTO_COOLDOWN_UNTIL_MS] = System.currentTimeMillis() + AUTO_COOLDOWN_MS } }
            }
            WalkLive.publish(LiveWalk())
            begun = false; finishing = false; stillHintAt = 0L
            stopSelf()
        }
    }

    override fun pause() { acc?.let { it.pause(SystemClock.elapsedRealtime()); WalkLive.publish(it.snapshot(SystemClock.elapsedRealtime())) } }
    override fun resume() { acc?.let { it.resume(SystemClock.elapsedRealtime()); lastStepElapsed = SystemClock.elapsedRealtime(); WalkLive.publish(it.snapshot(SystemClock.elapsedRealtime())) } }
    override fun finish() { finishAndSave() }
    override fun discard() {
        if (acc == null || finishing) return
        finishing = true
        tickJob?.cancel(); stopLocation(); acc = null
        silenceCoach()
        prayerSession?.finish(); prayerSession = null; latestPrayer = null; walkPrayLine = null
        SafetyManager.onWalkEnded()
        WalkLive.publish(LiveWalk())
        begun = false; finishing = false; stillHintAt = 0L
        stopSelf()
    }
    override fun hint(m: Movement) {
        stillHintAt = if (m == Movement.STILL) SystemClock.elapsedRealtime() else 0L
        acc?.onMovementHint(m)
    }

    // ── Location ─────────────────────────────────────────────────────────────

    private fun feed(loc: Location) {
        val a = acc ?: return
        // A fix from a mock-location app never reaches the walk. Everything else the checker notices (a jump, a GPS
        // that moves while the phone lies still, a VPN) is only noted for the trust report: honest walks meet those too.
        if (locIntegrity.onLocation(loc).drop) {
            com.holysteps.app.security.TrustReporter.note(applicationContext, "MOCK_LOCATION")   // kept even if this walk ends first
            scope.launch { com.holysteps.app.security.TrustReporter.report(applicationContext, locIntegrity) }   // throttled
            return
        }
        a.onFix(GpsFix(
            loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 99f,
            if (loc.hasSpeed()) loc.speed else null, loc.elapsedRealtimeNanos / 1_000_000L,
            // Altitude for the elevation profile, unless the phone says it's unsure by more than 25 m.
            altM = if (loc.hasAltitude() && !(android.os.Build.VERSION.SDK_INT >= 26 && loc.hasVerticalAccuracy() && loc.verticalAccuracyMeters > 25f)) loc.altitude else null
        ))
        // Prayer walk: not while paused, and never in a vehicle (no reading while driving).
        prayerSession?.let { s ->
            val snap = lastLive
            if (!snap.paused && snap.movement != Movement.VEHICLE) {
                s.onFix(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 99f,
                    if (loc.hasSpeed()) loc.speed else null, loc.elapsedRealtimeNanos / 1_000_000L, System.currentTimeMillis())
            }
        }
        // Walk Safety: while the person shares this walk with their circle, the position goes out too.
        SafetyManager.onFix(loc.latitude, loc.longitude, if (loc.hasAccuracy()) loc.accuracy else 99f, if (loc.hasSpeed()) loc.speed else null)
    }

    @SuppressLint("MissingPermission")
    private fun startLocation(): Boolean {
        if (!WalkRecorder.hasFineLocation(this)) return false
        val gms = runCatching { GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(this) == ConnectionResult.SUCCESS }.getOrDefault(false)
        if (gms) {
            try {
                val client = LocationServices.getFusedLocationProviderClient(this)
                val cb = object : LocationCallback() {
                    override fun onLocationResult(r: LocationResult) { r.locations.forEach { feed(it) } }
                }
                val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 2000L)
                    .setMinUpdateIntervalMillis(1000L).setWaitForAccurateLocation(false).build()
                client.requestLocationUpdates(req, cb, Looper.getMainLooper())
                fused = client; fusedCallback = cb
                return true
            } catch (_: SecurityException) {
                return false
            } catch (_: Exception) { /* fall through to the phone's own GPS */ }
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        val l = object : LocationListener {
            override fun onLocationChanged(location: Location) { feed(location) }
            @Deprecated("Required before Android 11") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }
        return try {
            lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper())
            locationManager = lm; platformListener = l
            true
        } catch (_: Exception) { false }
    }

    private fun stopLocation() {
        runCatching { fusedCallback?.let { fused?.removeLocationUpdates(it) } }
        fusedCallback = null; fused = null
        runCatching { platformListener?.let { locationManager?.removeUpdates(it) } }
        platformListener = null; locationManager = null
    }

    // ── Steps ────────────────────────────────────────────────────────────────

    private fun startListening() {
        val sm = getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: run { if (acc == null) stopSelf(); return }
        val sensor = sm.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) ?: run { if (acc == null) stopSelf(); return }
        sensorManager = sm
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || event.values.isEmpty()) return
                readings.trySend(event.values[0].toLong())
            }
        }
        sensorListener = listener
        sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
        // The motion sensor, about five readings a second: enough to tell a phone lying perfectly still from one on a
        // walking person (LocationIntegrityChecker).
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (accelSensor != null) {
            val al = object : SensorEventListener {
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                override fun onSensorChanged(event: SensorEvent?) {
                    if (event == null || event.values.size < 3) return
                    val x = event.values[0]; val y = event.values[1]; val z = event.values[2]
                    val net = kotlin.math.sqrt((x * x + y * y + z * z).toDouble()).toFloat() - LocationIntegrityChecker.GRAVITY_MS2
                    locIntegrity.onAccelSample(net)
                }
            }
            accelListener = al
            sm.registerListener(al, accelSensor, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun stopListening() {
        sensorListener?.let { sensorManager?.unregisterListener(it) }
        sensorListener = null
        accelListener?.let { sensorManager?.unregisterListener(it) }
        accelListener = null
        sensorManager = null
    }

    // ── Foreground and notifications ─────────────────────────────────────────

    /** Health, plus location when the walk uses it. If the system will not allow location here, health alone still records steps. */
    private fun ensureForeground(withLocation: Boolean, n: Notification): Boolean {
        fun attempt(loc: Boolean): Boolean = runCatching {
            val type = when {
                Build.VERSION.SDK_INT >= 34 ->
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH or (if (loc) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else 0)
                Build.VERSION.SDK_INT >= 29 -> if (loc) ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION else ServiceInfo.FOREGROUND_SERVICE_TYPE_MANIFEST
                else -> 0
            }
            ServiceCompat.startForeground(this, NOTIFICATION_ID, n, type)
        }.isSuccess
        foregroundOk = attempt(withLocation) || (withLocation && attempt(false))
        return foregroundOk
    }

    /** A new prayer: shown in the walk's notification right away (the screen may be off, the phone in a pocket). */
    private fun onPrayer(m: PrayerWalkEngine.Moment) {
        latestPrayer = m
        latestPrayerAt = SystemClock.elapsedRealtime()
        lastNotifyAt = 0L
        updateNotification(lastLive.takeIf { it.started }, lastLive.steps)
    }

    private fun buildNotification(live: LiveWalk?, sessionSteps: Int): Notification {
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 4301,   // its own request code, so other notifications can't overwrite where it opens
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .apply { if (live != null) putExtra("open_route", "walk_live") },
            flags
        )
        val stop = PendingIntent.getService(this, 1, Intent(this, WalkForegroundService::class.java).setAction(ACTION_STOP), flags)
        val title = if (live?.auto == true) "HolySteps · walk detected" else "HolySteps"
        val text = when {
            live != null && live.paused -> "Walk paused"
            live != null && live.autoPaused -> "Paused · not moving"
            live != null -> "${formatClock(live.activeSec)} · ${unit.distanceText(live.distanceM / 1000.0, 2)} · %,d steps".format(live.steps)
            sessionSteps > 0 -> "Recording your walk · %,d steps".format(sessionSteps)
            else -> "Recording your walk"
        }
        // The newest prayer stays in the notification for a few minutes, above the walk's numbers.
        val prayer = latestPrayer?.takeIf { live != null && SystemClock.elapsedRealtime() - latestPrayerAt < PRAYER_SHOWN_MS }
            ?: walkPrayLine?.takeIf { live != null }?.let { line ->
                return NotificationCompat.Builder(this, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_notification)
                    .setContentTitle(com.holysteps.app.i18n.tr("Walk & Pray"))
                    .setContentText(com.holysteps.app.i18n.tr(text))
                    .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(line) + "\n\n" + com.holysteps.app.i18n.tr(text)))
                    .setContentIntent(open).setOngoing(true).setSilent(true).setOnlyAlertOnce(true)
                    .setCategory(NotificationCompat.CATEGORY_WORKOUT)
                    .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
                    .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.holysteps.app.i18n.tr("Finish"), stop)
                    .build()
            }
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(if (prayer != null) "${prayer.kind.emoji} ${prayer.title}" else title))
            .setContentText(com.holysteps.app.i18n.tr(if (prayer != null) prayer.text else text))
            .apply { if (prayer != null) setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr("${prayer.text}\n\n$text"))).setSubText(com.holysteps.app.i18n.tr(title)) }
            .setContentIntent(open)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, com.holysteps.app.i18n.tr(if (live != null) "Finish" else "Stop"), stop)
            .apply {
                // Android 16+: ask to be a "Live Update", pinned on the lock screen with a short chip in the status bar showing
                // the walk time. Phones that don't support it, or where the person turned it off, show the usual notification.
                if (Build.VERSION.SDK_INT >= 36) {
                    val extras = Bundle()
                    extras.putBoolean("android.requestPromotedOngoing", true)
                    if (live != null && !live.paused && !live.autoPaused) extras.putString("android.shortCriticalText", chipClock(live.activeSec))
                    addExtras(extras)
                }
            }
            .build()
    }

    /** "23m" or "1h05m": short enough for the status-bar chip, which shows at most about six characters. */
    private fun chipClock(activeSec: Int): String {
        val m = activeSec / 60
        return if (m < 60) "${m}m" else "${m / 60}h%02dm".format(m % 60)
    }

    /** Refreshes the notification at most every 5 seconds. */
    private fun updateNotification(live: LiveWalk?, sessionSteps: Int) {
        if (!foregroundOk) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastNotifyAt < NOTIFY_INTERVAL_MS) return
        lastNotifyAt = now
        runCatching { getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, buildNotification(live, sessionSteps)) }
    }

    private fun notifySaved(r: WalkRecord) {
        if (!NotificationManagerCompat.from(this).areNotificationsEnabled()) return
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            this, 4302,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", "walk_summary/${r.id}"),
            flags
        )
        val n = NotificationCompat.Builder(this, SAVED_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            // A walk recorded by itself: ask afterward whether it was a prayer walk.
            .setContentTitle(com.holysteps.app.i18n.tr(if (r.auto && faithMode) "Was this a prayer walk?" else "Walk saved"))
            .setContentText(com.holysteps.app.i18n.tr("${formatMinutes(r.activeSec)} · ${unit.distanceText(r.distanceKm, 2)} · ${r.kcal} kcal. Tap to ${if (r.auto && faithMode) "say" else "see it"}."))
            .setContentIntent(open)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .apply {
                // A walk of 1,000+ steps in one go: the creativity line (Oppezzo 2014), once a week at most, teens too.
                com.holysteps.app.data.StepMilestoneNotify.creativityLine(this@WalkForegroundService, r.steps)?.let { line ->
                    setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr("${formatMinutes(r.activeSec)} · ${unit.distanceText(r.distanceKm, 2)} · ${r.kcal} kcal. Tap to ${if (r.auto && faithMode) "say" else "see it"}.") + "\n\n" + line))
                }
            }
            .build()
        runCatching { com.holysteps.app.data.TeenNotify.post(this, SAVED_NOTIFICATION_ID, n, com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) }
    }

    companion object {
        /**
         * Walk & Pray (Teen Mode): the day's theme and prayer, shown in the ongoing notification during the walk (the
         * Android twin of the iPhone's Live Activity). Text only: no map, no place and no health numbers. Cleared when
         * the walk ends.
         */
        @Volatile var walkPrayLine: String? = null
        const val ACTION_STOP = "com.holysteps.app.WALK_STOP"
        const val ACTION_RECORD = "com.holysteps.app.WALK_RECORD"
        const val EXTRA_VENUE = "venue"
        const val EXTRA_PLAN = "plan"
        const val EXTRA_WARM_COOL = "warm_cool"
        const val EXTRA_AUTO = "auto"
        const val EXTRA_PRAYER = "prayer"
        private const val PRAYER_SHOWN_MS = 180_000L

        private const val CHANNEL_ID = "walk_session"
        const val SAVED_CHANNEL_ID = "walk_saved"
        const val SUGGEST_CHANNEL_ID = "walk_detect"
        private const val NOTIFICATION_ID = 7777
        const val SAVED_NOTIFICATION_ID = 7778
        const val SUGGEST_NOTIFICATION_ID = 7779
        private const val NOTIFY_INTERVAL_MS = 5_000L
        private const val MAX_SESSION_MS = 6L * 60 * 60 * 1000
        /** A walk the phone started ends after this long with no footsteps, or this long in a vehicle. */
        const val AUTO_IDLE_END_MS = 180_000L
        const val AUTO_VEHICLE_END_MS = 90_000L
        const val AUTO_STILL_END_MS = 45_000L
        const val AUTO_STILL_NO_STEPS_MS = 20_000L
        /** After the phone started a walk that turned out to be a trip to the kitchen, it waits this long before trying again. */
        const val AUTO_COOLDOWN_MS = 10L * 60 * 1000

        fun createChannels(ctx: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Walk session"), NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shown while a walk is being recorded"; setShowBadge(false); setSound(null, null)
                })
            if (nm.getNotificationChannel(SAVED_CHANNEL_ID) == null) nm.createNotificationChannel(
                NotificationChannel(SAVED_CHANNEL_ID, com.holysteps.app.i18n.tr("Walks saved"), NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Tells you when a walk the phone recorded by itself has been saved"; setShowBadge(false)
                })
            if (nm.getNotificationChannel(SUGGEST_CHANNEL_ID) == null) nm.createNotificationChannel(
                NotificationChannel(SUGGEST_CHANNEL_ID, com.holysteps.app.i18n.tr("Walk detected"), NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Offers to track a walk or run when the phone notices you've started"; setShowBadge(false); setSound(null, null)
                })
        }

        /**
         * Starts step recording only (no map). Never throws: without the activity-recognition permission or if the system
         * refuses, the walk simply runs on the app's own counter and the background worker, exactly as before.
         */
        fun start(context: Context) {
            if (!WalkRecorder.hasActivityPermission(context)) return
            runCatching {
                androidx.core.content.ContextCompat.startForegroundService(context, Intent(context, WalkForegroundService::class.java))
            }
        }

        /** Stops step recording. Never ends a walk that is being recorded; that is finished from its own screen. */
        fun stop(context: Context) {
            if (WalkLive.isRecording) return
            runCatching { context.stopService(Intent(context, WalkForegroundService::class.java)) }
        }
    }
}

/**
 * Lives on the walk screen's back-stack entry: it survives rotation but is cleared when the entry is removed, at
 * which point the walk is over and the recording service must stop.
 */
class WalkSessionGuard(app: Application) : AndroidViewModel(app) {
    override fun onCleared() {
        WalkForegroundService.stop(getApplication())
        super.onCleared()
    }
}
