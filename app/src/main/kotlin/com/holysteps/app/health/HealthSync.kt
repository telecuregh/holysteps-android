package com.holysteps.app.health

import com.holysteps.app.data.sealedPrefs
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * The connection to Health Connect, for the whole app: whether it's there, what the person shared, the latest
 * reading, and their two choices (use the wearable's steps; let the AI coach see the numbers). Readings are kept on
 * the phone only. Callers never touch Health Connect classes directly (see HealthConnectReader).
 */
/** A walk or run another app wrote to Health Connect, ready to be turned into a session. [key] is Health Connect's own id for it. */
data class ImportableWorkout(
    val key: String, val startMs: Long, val endMs: Long, val title: String, val source: String,
    val distanceM: Int?, val steps: Int?, val avgHr: Int?, val maxHr: Int?
)

object HealthSync {
    private const val TAG = "HealthSync"
    private const val FILE = "health_connect"
    const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    private const val MIN_GAP_MS = 10 * 60_000L

    enum class Support { NOT_SUPPORTED, NEEDS_APP, AVAILABLE }

    data class Ui(
        val support: Support = Support.NOT_SUPPORTED,
        val granted: Set<String> = emptySet(),
        val snapshot: HealthSnapshot? = null,
        val syncing: Boolean = false,
        val lastSyncAt: Long = 0L,
        val error: String? = null,
        val useSteps: Boolean = true,
        val coachUse: Boolean = false,
        val checked: Boolean = false,
        /** The person let HolySteps read the ring or watch while the app is closed. */
        val background: Boolean = false
    ) {
        val connected: Boolean get() = support == Support.AVAILABLE && granted.isNotEmpty()
    }

    private val _ui = MutableStateFlow(Ui())
    val ui: StateFlow<Ui> = _ui.asStateFlow()
    private val lock = Mutex()
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(FILE)

    /** Health Connect exists from Android 9; on 9–13 it is a separate app, on 14 and later part of Android. */
    @get:androidx.annotation.ChecksSdkIntAtLeast(api = Build.VERSION_CODES.P)
    val osSupported: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    /**
     * What the Rings & watches "Connect" button asks for: only that screen's data types. The background permission is
     * never bundled in here; it is asked for on its own, from its own card, and only in builds that declare it.
     */
    fun permissions(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.PERMISSIONS else emptySet()

    /** Just the "while HolySteps is closed" permission, for asking on its own. */
    fun backgroundPermission(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setOf(HealthConnectReader.BACKGROUND_PERMISSION) else emptySet()

    /**
     * Whether this build's manifest declares the background permission. The Google Play build removes it
     * (src/play/AndroidManifest.xml), so there the "Keep counting while HolySteps is closed" card is not shown at all:
     * asking Health Connect for an undeclared permission would fail the whole request.
     */
    fun backgroundDeclared(ctx: Context): Boolean = runCatching {
        @Suppress("DEPRECATION")
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, android.content.pm.PackageManager.GET_PERMISSIONS)
        info.requestedPermissions?.contains(HealthConnectReader.BACKGROUND_PERMISSION) == true
    }.getOrDefault(false)

    /** True when this phone has Health Connect ready to use. */
    fun ready(ctx: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && runCatching { HealthConnectReader.status(ctx) }.getOrDefault(1) == 3   // SDK_AVAILABLE

    /** What to ask for to bring period history in from another app (see HealthConnectReader.PERIOD_PERMISSIONS). */
    fun periodPermissions(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.PERIOD_PERMISSIONS else emptySet()

    /** Period history other apps wrote to Health Connect (first day, days), or null when it isn't allowed or can't be read. */
    suspend fun periods(ctx: Context): List<Pair<String, Int>>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try { HealthConnectReader.periods(ctx.applicationContext) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("HealthSync", "periods: ${e.javaClass.simpleName}"); null }
    }
    /** What to ask for to bring waking temperatures in from a ring or watch app. */
    fun temperaturePermissions(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.TEMP_PERMISSIONS else emptySet()

    /** Waking temperatures (date, °F) other apps wrote to Health Connect, or null when it isn't allowed or can't be read. */
    suspend fun temperatures(ctx: Context): List<Pair<String, Double>>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try { HealthConnectReader.temperatures(ctx.applicationContext) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("HealthSync", "temperatures: ${e.javaClass.simpleName}"); null }
    }
    /** What the Treadmill screen's "From an app" card asks to read (workouts, distance, steps, heart rate): read only. */
    fun workoutImportPermissions(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.WORKOUT_IMPORT_PERMISSIONS else emptySet()

    /** Walks and runs other apps wrote to Health Connect, newest first; null when it isn't allowed or can't be read. */
    suspend fun treadmillWorkouts(ctx: Context, days: Int = 14): List<ImportableWorkout>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try { HealthConnectReader.treadmillWorkouts(ctx.applicationContext, days) }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { Log.w("HealthSync", "treadmillWorkouts: ${e.javaClass.simpleName}"); null }
    }

    /** One-line reason per kind in [kinds], shown before Health Connect's dialog. */
    fun reasons(): List<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.REASONS else emptyList()

    /** Heart rate variability alone, asked for from Faith > Spirit & stress. */
    fun hrvPermission(): Set<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) setOf(HealthConnectReader.HRV_PERMISSION) else emptySet()

    fun kinds(): List<Pair<String, String>> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) HealthConnectReader.KINDS else emptyList()

    private fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        val p = prefs(ctx)
        _ui.update {
            it.copy(
                useSteps = p.getBoolean("use_steps", true),
                coachUse = p.getBoolean("coach_use", false),
                lastSyncAt = p.getLong("last_sync", 0L),
                // Encrypted like the rest of her health data; an older plain copy still reads, and one that can't be
                // opened is simply read again from Health Connect on the next sync.
                snapshot = com.holysteps.app.data.LocalCrypto.openString(p.getString("snapshot", null))?.let { s -> runCatching { decode(s) }.getOrNull() }
            )
        }
    }

    /** Re-checks whether Health Connect is there and what the person has allowed (they may have changed it in Settings). */
    suspend fun refresh(ctx: Context) {
        load(ctx)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) { _ui.update { it.copy(support = Support.NOT_SUPPORTED, granted = emptySet(), checked = true) }; return }
        val status = runCatching { HealthConnectReader.status(ctx) }.getOrDefault(1)
        val support = when (status) {
            3 -> Support.AVAILABLE           // SDK_AVAILABLE
            2 -> Support.NEEDS_APP           // SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
            else -> Support.NOT_SUPPORTED
        }
        var known = false
        var background = false
        val granted = if (support == Support.AVAILABLE) try {
            HealthConnectReader.allGranted(ctx).let { all ->
                background = HealthConnectReader.BACKGROUND_PERMISSION in all
                all.intersect(HealthConnectReader.PERMISSIONS)
            }.also { known = true }
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "granted", e); emptySet()
        } else emptySet()
        val before = _ui.value.granted
        if (known && granted.isEmpty() && _ui.value.snapshot != null) {
            // Access was taken away in Health Connect itself: forget the last reading, as Disconnect would.
            prefs(ctx).edit().remove("snapshot").remove("last_sync").apply()
            _ui.update { it.copy(snapshot = null, lastSyncAt = 0L) }
            com.holysteps.app.data.WholeYou.clear(ctx)
        } else if (known && before.isNotEmpty() && !granted.containsAll(before)) {
            // Something was taken away: read again next time instead of showing what is no longer allowed.
            prefs(ctx).edit().remove("last_sync").apply()
            _ui.update { it.copy(lastSyncAt = 0L) }
        }
        _ui.update { it.copy(support = support, granted = granted, checked = true, background = background) }
    }

    /**
     * Run by the background step worker about every 15 minutes: when the person allowed reading while HolySteps is
     * closed and keeps "use steps from my ring or watch" on, reads Health Connect and returns today's ring or watch
     * steps (null otherwise). Nothing is added to the day here: the app does that, with its usual "the higher count,
     * never both" rule, the next time it opens. The number only keeps group goals current meanwhile.
     */
    suspend fun backgroundStepsToday(ctx: Context): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        refresh(ctx)
        val u = _ui.value
        if (!u.connected || !u.background || !u.useSteps) return null
        return sync(ctx, force = true)?.stepsToday?.takeIf { it > 0 && it <= HealthLogic.MAX_DAILY_STEPS }
    }

    /**
     * Reads the latest from Health Connect (at most every 10 minutes unless [force]). Returns the reading, or null.
     * [appSteps]: what HolySteps itself has counted per day (yyyy-MM-dd), which decides the days a ring or watch could
     * add steps to (see HealthConnectReader).
     */
    suspend fun sync(ctx: Context, force: Boolean, appSteps: Map<String, Int> = emptyMap()): HealthSnapshot? = lock.withLock {
        refresh(ctx)
        val u = _ui.value
        if (!u.connected || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return@withLock null
        val now = System.currentTimeMillis()
        // A reading is good for ten minutes, unless the phone's step guard has judged a stretch machine-made since: the
        // steps in it were worked out before that verdict.
        val machineWindows = com.holysteps.app.data.StepGuard.machineWindows(ctx)
        val sameVerdicts = prefs(ctx).getInt("guard_windows", 0) == machineWindows.hashCode()
        if (!force && u.snapshot != null && sameVerdicts && now - u.lastSyncAt < MIN_GAP_MS) {
            // A background read has no phone count. Attach the current on-phone count without re-reading Health
            // Connect, so the receipt always explains the same total the app is actually showing.
            val phoneNow = appSteps[LocalDate.now().toString()]?.toLong()
            val current = if (phoneNow != null && u.snapshot.phoneStepsToday != phoneNow) u.snapshot.copy(phoneStepsToday = phoneNow) else u.snapshot
            if (current !== u.snapshot) _ui.update { it.copy(snapshot = current) }
            return@withLock current
        }
        _ui.update { it.copy(syncing = true, error = null) }
        try {
            val s = HealthConnectReader.read(ctx, u.granted, now, appSteps, machineWindows)
            prefs(ctx).edit().putString("snapshot", com.holysteps.app.data.LocalCrypto.sealString(encode(s))).putLong("last_sync", now)
                .putInt("guard_windows", machineWindows.hashCode()).apply()
            runCatching { com.holysteps.app.data.WholeYou.keepWatchHistory(ctx, s) }
            _ui.update { it.copy(snapshot = s, lastSyncAt = now, syncing = false) }
            s
        } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "sync", e)
            _ui.update { it.copy(syncing = false, error = "Couldn't read from Health Connect. Try again in a moment.") }
            null
        }
    }

    /**
     * Heart rate during one walk, read straight from Health Connect when the summary opens. Nothing is stored.
     * Null when not connected, on older Android, or when the ring or watch recorded nothing then.
     */
    suspend fun heartRateDuring(ctx: Context, startMs: Long, endMs: Long): Pair<Int, Int>? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || endMs <= startMs || !_ui.value.connected) return null
        return try { HealthConnectReader.heartRateDuring(ctx, startMs, endMs) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "walk heart rate", e); null
        }
    }

    /** Heart-rate samples during one walk (epoch ms, bpm), for zones and Effort. Empty when not connected. Nothing is stored. */
    suspend fun heartRateSamples(ctx: Context, startMs: Long, endMs: Long): List<Pair<Long, Int>> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || endMs <= startMs || !_ui.value.connected) return emptyList()
        return try { HealthConnectReader.heartRateSamples(ctx, startMs, endMs) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "walk heart rate samples", e); emptyList()
        }
    }

    fun setUseSteps(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("use_steps", on).apply(); _ui.update { it.copy(useSteps = on) } }
    fun setCoachUse(ctx: Context, on: Boolean) { prefs(ctx).edit().putBoolean("coach_use", on).apply(); _ui.update { it.copy(coachUse = on) } }

    /** Stops reading: revokes everything HolySteps was allowed and forgets the last reading. */
    suspend fun disconnect(ctx: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && _ui.value.support == Support.AVAILABLE) {
            try { HealthConnectReader.revokeAll(ctx) } catch (e: CancellationException) { throw e } catch (e: Exception) { Log.w(TAG, "revoke", e) }
        }
        prefs(ctx).edit().remove("snapshot").remove("last_sync").apply()
        _ui.update { it.copy(granted = emptySet(), snapshot = null, lastSyncAt = 0L) }
        com.holysteps.app.data.WholeYou.clear(ctx)
        refresh(ctx)
    }

    /** Opens the Play Store page to install or update Health Connect (Android 9–13). */
    fun openInstall(ctx: Context) {
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding"))
            .setPackage("com.android.vending").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { ctx.startActivity(market) } catch (_: ActivityNotFoundException) {
            runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$PROVIDER_PACKAGE")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    /** Opens Health Connect's own settings, where the person manages every app's access. */
    fun openSettings(ctx: Context) {
        val action = if (Build.VERSION.SDK_INT >= 34) "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS" else "androidx.health.ACTION_HEALTH_CONNECT_SETTINGS"
        val i = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) i.putExtra(Intent.EXTRA_PACKAGE_NAME, ctx.packageName)
        try { ctx.startActivity(i) } catch (_: Exception) {
            runCatching { ctx.startActivity(Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    // ── The last reading, kept on the phone ─────────────────────────────────

    /** Marks a kept reading whose steps are a ring's or watch's own (HealthLogic.wearableSteps), not everything any app wrote. */
    private const val STEPS_CHECKED = 2

    internal fun encode(s: HealthSnapshot): String = JSONObject().apply {
        put("at", s.at)
        put("sv", STEPS_CHECKED)
        s.phoneStepsToday?.let { put("phoneStepsToday", it) }
        s.stepsToday?.let { put("stepsToday", it) }
        put("stepsByDay", JSONObject().also { o -> s.stepsByDay.forEach { (k, v) -> o.put(k, v) } })
        s.sleep?.let { z -> put("sleep", JSONObject().put("s", z.startMs).put("e", z.endMs).put("m", z.minutes).put("d", z.deepMin).put("r", z.remMin).put("l", z.lightMin).put("a", z.awakeMin).put("src", z.source)) }
        s.restingHr?.let { put("rhr", it) }; s.restingHrBaseline?.let { put("rhrB", it) }
        s.hrvMs?.let { put("hrv", it) }; s.hrvBaseline?.let { put("hrvB", it) }
        s.spo2?.let { put("spo2", it) }; s.avgHrToday?.let { put("hr", it) }
        put("workouts", JSONArray().also { a -> s.workouts.forEach { w -> a.put(JSONObject().put("t", w.type).put("n", w.label).put("e", w.emoji).put("s", w.startMs).put("m", w.minutes).put("src", w.source)) } })
        put("sources", JSONArray(s.sources))
        put("stepSources", JSONArray(s.stepSources))
        put("sleepByDay", JSONObject().also { o -> s.sleepByDay.forEach { (k, v) -> o.put(k, v) } })
        put("rhrByDay", JSONObject().also { o -> s.restingHrByDay.forEach { (k, v) -> o.put(k, v) } })
        if (s.stepSourcesIgnored.isNotEmpty()) put("stepsIgnored", JSONArray(s.stepSourcesIgnored))
    }.toString()

    internal fun decode(text: String): HealthSnapshot? = try {
        val j = JSONObject(text)
        fun optInt(k: String) = if (j.has(k)) j.getInt(k) else null
        // A reading kept by an earlier version counted steps from any app: its steps are not used again.
        val stepsOk = j.optInt("sv") >= STEPS_CHECKED
        val byDay = j.optJSONObject("stepsByDay")?.takeIf { stepsOk }?.let { o -> o.keys().asSequence().associateWith { o.getLong(it) } }.orEmpty()
        val sl = j.optJSONObject("sleep")?.let { z -> SleepSummary(z.getLong("s"), z.getLong("e"), z.getInt("m"), z.optInt("d"), z.optInt("r"), z.optInt("l"), z.optInt("a"), z.optString("src")) }
        val w = j.optJSONArray("workouts")?.let { a -> (0 until a.length()).map { i -> a.getJSONObject(i).let { o -> WorkoutSummary(o.getInt("t"), o.getString("n"), o.getString("e"), o.getLong("s"), o.getInt("m"), o.optString("src")) } } }.orEmpty()
        val src = j.optJSONArray("sources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        val stepSrc = j.optJSONArray("stepSources")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        fun intMap(k: String) = j.optJSONObject(k)?.let { o -> o.keys().asSequence().associateWith { o.getInt(it) } }.orEmpty()
        HealthSnapshot(
            at = j.getLong("at"), phoneStepsToday = if (j.has("phoneStepsToday")) j.getLong("phoneStepsToday") else null,
            stepsToday = if (stepsOk && j.has("stepsToday")) j.getLong("stepsToday") else null, stepsByDay = byDay, sleep = sl,
            restingHr = optInt("rhr"), restingHrBaseline = optInt("rhrB"), hrvMs = optInt("hrv"), hrvBaseline = optInt("hrvB"),
            spo2 = if (j.has("spo2")) j.getDouble("spo2") else null, avgHrToday = optInt("hr"), workouts = w, sources = src, stepSources = stepSrc,
            sleepByDay = intMap("sleepByDay"), restingHrByDay = intMap("rhrByDay"),
            stepSourcesIgnored = j.optJSONArray("stepsIgnored")?.let { a -> (0 until a.length()).map { a.getString(it) } }.orEmpty()
        )
    } catch (_: Exception) { null }
}
