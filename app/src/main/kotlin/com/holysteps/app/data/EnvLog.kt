package com.holysteps.app.data

import android.Manifest
import android.app.AppOpsManager
import android.app.PendingIntent
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.os.Build
import android.os.Process
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * What the phone can tell about the world around a headache, kept one row per day on the phone:
 * air pressure (from the phone's barometer when it has one, and from the local forecast), heat and humidity,
 * how bright it was, and screen time (only when the person allows usage access). Nothing here leaves the phone
 * except a rounded location (about 10 km) sent to the free Open-Meteo forecast, and only when location is allowed.
 */
object EnvLog {
    /** One day. [drop24] is the biggest fall in air pressure over 24 hours during the day, in hPa (positive = falling). */
    data class Day(
        val date: String,
        val pMin: Double? = null,
        val pMax: Double? = null,
        val drop24: Double? = null,
        val tempMax: Double? = null,
        val humidity: Int? = null,
        val luxMax: Int? = null,
        val screenMin: Int? = null,
        val lateScreenMin: Int? = null,
        /** Loudest few seconds measured that day, roughly in dB (phone microphones aren't calibrated). */
        val noiseMax: Int? = null,
    ) {
        val loud: Boolean? get() = noiseMax?.let { it >= LOUD_DB }
        val pressureFalling: Boolean? get() = drop24?.let { it >= FALL_HPA }
        val hot: Boolean? get() = tempMax?.let { it >= 30.0 }
        val humid: Boolean? get() = humidity?.let { it >= 85 }
        val heavyScreens: Boolean? get() = screenMin?.let { it >= 5 * 60 }
        val lateScreens: Boolean? get() = lateScreenMin?.let { it >= 30 }
    }

    /** Right now: pressure, its change over the last 24 hours, and the forecast change over the next 12 hours. */
    data class Now(
        val pressure: Double? = null,
        val change24: Double? = null,
        val next12: Double? = null,
        val tempC: Double? = null,
        val humidity: Int? = null,
        val lux: Int? = null,
        val noise: Int? = null,
        val fromForecast: Boolean = false,
        val hasBarometer: Boolean = false,
        val atMs: Long = 0L,
    )

    /** A fall of this many hPa in a day is the size often reported before weather-linked headaches. */
    const val FALL_HPA = 5.0
    /** About the level of a busy restaurant or heavy traffic. */
    const val LOUD_DB = 70
    private const val PREFS = "env_log"
    private const val WORK = "env_log_every_3h"
    private const val KEEP_DAYS = 400L

    private val _days = MutableStateFlow<Map<String, Day>>(emptyMap())
    val days: StateFlow<Map<String, Day>> = _days.asStateFlow()
    private val _now = MutableStateFlow<Now?>(null)
    val now: StateFlow<Now?> = _now.asStateFlow()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _days.value = parseDays(LocalCrypto.openString(p.getString("days", null)))
        loaded = true
    }

    /** Runs every 3 hours in the background, so pressure changes are caught even when the app is closed. */
    fun schedule(ctx: Context) {
        val wm = runCatching { WorkManager.getInstance(ctx.applicationContext) }.getOrNull() ?: return
        wm.enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<EnvWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.NOT_REQUIRED).build())
                .build()
        )
    }

    // ── Permissions ──────────────────────────────────────────────────────────

    fun hasLocation(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    fun hasUsageAccess(ctx: Context): Boolean {
        val ops = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = runCatching {
            if (Build.VERSION.SDK_INT >= 29) ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
            else @Suppress("DEPRECATION") ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }.getOrDefault(AppOpsManager.MODE_ERRORED)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun hasBarometer(ctx: Context): Boolean =
        (ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_PRESSURE) != null

    // ── Recording ────────────────────────────────────────────────────────────

    /** Reads everything it can now, folds it into today's row (and yesterday's, from the forecast), and saves. */
    suspend fun record(ctx: Context, foreground: Boolean = false): Now = withContext(Dispatchers.IO) {
        try { recordInner(ctx, foreground) } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
            // Say what broke on screen: release builds keep no logs.
            _forecastProblem.value = "Update failed (${e.javaClass.simpleName}: ${e.message?.take(80)})"
            throw e
        }
    }

    private suspend fun recordInner(ctx: Context, foreground: Boolean): Now {
        init(ctx)
        val app = ctx.applicationContext
        // A 3-second loudness check, only while the app is open, only if the person turned it on.
        val noise = if (foreground) runCatching { sampleNoise(app) }.getOrNull() else null
        val today = LocalDate.now().toString()
        val sensorP = readSensor(app, Sensor.TYPE_PRESSURE)?.toDouble()?.takeIf { it in 300.0..1100.0 }
        val lux = readSensor(app, Sensor.TYPE_LIGHT)?.toInt()?.takeIf { it >= 0 }
        if (sensorP != null) addSample(app, System.currentTimeMillis(), sensorP)
        // The forecast changes slowly: fetch it at most every 30 minutes.
        val forecast = cachedForecast?.takeIf { System.currentTimeMillis() - cachedAt < 30 * 60_000L }
            ?: runCatching { forecast(app) }
                .onFailure { e ->
                    _forecastProblem.value = when (e) {
                        is java.net.UnknownHostException, is java.net.ConnectException, is java.net.SocketTimeoutException -> "No internet right now"
                        is javax.net.ssl.SSLException -> "Secure connection to the weather service failed"
                        else -> "Weather couldn't load (${e.javaClass.simpleName}: ${e.message?.take(60)})"
                    }
                }
                .getOrNull()?.also { cachedForecast = it; cachedAt = System.currentTimeMillis(); _forecastProblem.value = null }
        val samples = samples(app)
        val sensorChange = sensorP?.let { p -> sampleAt(samples, System.currentTimeMillis() - 24 * 3_600_000L)?.let { p - it } }

        val days = _days.value.toMutableMap()
        forecast?.days?.forEach { (d, f) ->
            val old = days[d] ?: Day(d)
            days[d] = old.copy(pMin = f.pMin, pMax = f.pMax, drop24 = f.drop24, tempMax = f.tempMax, humidity = f.humidity)
        }
        val old = days[today] ?: Day(today)
        val sensorToday = samples.filter { dateOf(it.first) == today }.map { it.second }
        var t = old
        if (forecast == null && sensorToday.isNotEmpty()) {
            val drop = sensorChange?.let { -it }?.coerceAtLeast(0.0)
            t = t.copy(pMin = sensorToday.min(), pMax = sensorToday.max(), drop24 = maxOf(t.drop24 ?: 0.0, drop ?: 0.0).takeIf { drop != null || t.drop24 != null })
        }
        if (lux != null) t = t.copy(luxMax = maxOf(t.luxMax ?: 0, lux))
        if (noise != null) t = t.copy(noiseMax = maxOf(t.noiseMax ?: 0, noise))
        if (hasUsageAccess(app)) {
            val start = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val lateFrom = start - 2 * 3_600_000L          // 10 pm last night
            val lateTo = start + 4 * 3_600_000L            // 4 am
            screenMinutes(app, start, System.currentTimeMillis())?.let { t = t.copy(screenMin = it) }
            screenMinutes(app, lateFrom, minOf(lateTo, System.currentTimeMillis()))?.let { t = t.copy(lateScreenMin = it) }
        }
        days[today] = t
        val cut = LocalDate.now().minusDays(KEEP_DAYS).toString()
        val kept = days.filterKeys { it >= cut }
        _days.value = kept
        app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("days", LocalCrypto.sealString(serializeDays(kept))).apply()

        val now = Now(
            pressure = forecast?.pressureNow ?: sensorP,
            change24 = forecast?.change24 ?: sensorChange,
            next12 = forecast?.next12,
            tempC = forecast?.tempNow,
            humidity = forecast?.humidityNow,
            lux = lux,
            noise = noise ?: _now.value?.noise,
            fromForecast = forecast != null,
            hasBarometer = hasBarometer(app),
            atMs = System.currentTimeMillis(),
        )
        _now.value = now
        if (forecast == null && _forecastProblem.value == null) _forecastProblem.value = "Weather didn't load (no reason given)"
        return now
    }

    /** What to save with a headache: the weather now plus the person's own day so far. */
    suspend fun snapshot(ctx: Context, s: AppState): HeadacheTracker.Env {
        val now = runCatching { record(ctx, foreground = true) }.getOrNull()
        val today = LocalDate.now().toString()
        val night = lastNight(ctx)
        val day = _days.value[today]
        val sleep = runCatching { WholeYou.watchHistory(ctx).first[today] }.getOrNull()
        BodyBasics.init(ctx)
        val water = BodyBasics.food.value[today]?.water?.takeIf { it > 0 }
        val cycleDay = if (HealthToday.tracksCycle(s)) s.currentCycleDay else null
        return HeadacheTracker.Env(
            pressureHpa = now?.pressure?.let { Math.round(it * 10) / 10.0 },
            pressureChange24h = now?.change24?.let { Math.round(it * 10) / 10.0 },
            tempC = now?.tempC,
            humidity = now?.humidity,
            lux = now?.lux,
            screenMin = day?.screenMin,
            lateScreenMin = day?.lateScreenMin,
            steps = s.todaySteps.takeIf { it > 0 },
            sleepMin = sleep,
            water = water,
            cycleDay = cycleDay,
            noiseDb = day?.noiseMax,
            nightSnoreMin = night?.takeIf { it.countedSnoring }?.snoreMinutes,
            nightCoughs = night?.takeIf { it.countedCoughs }?.coughs,
        )
    }

    // ── Overnight sounds (the Sleep screen's listener) ───────────────────────

    /** Nights by the morning they ended on. */
    fun nightsByDay(ctx: Context): Map<String, SleepSounds.Night> = runCatching {
        com.holysteps.app.audio.SleepSoundStore.load(ctx.applicationContext).associateBy { dateOf(it.endMs) }
    }.getOrDefault(emptyMap())

    fun lastNight(ctx: Context): SleepSounds.Night? = nightsByDay(ctx)[LocalDate.now().toString()]

    // ── Noise around you (opt-in) ────────────────────────────────────────────

    fun noiseOn(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("noise_on", false)
    fun setNoiseOn(ctx: Context, on: Boolean) { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("noise_on", on).apply() }

    /**
     * Listens for 3 seconds and keeps one number: the loudest tenth of a second, roughly in dB. Nothing is recorded or
     * saved. At most once an hour, and only while HolySteps is open (Android shows its microphone dot while it runs).
     */
    private fun sampleNoise(ctx: Context, force: Boolean = false): Int? {
        if (!noiseOn(ctx)) return null
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return null
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val last = p.getLong("noise_at", 0L)
        if (!force && System.currentTimeMillis() - last < 60 * 60_000L) return null
        val rate = SleepSounds.SAMPLE_RATE
        val minBuf = android.media.AudioRecord.getMinBufferSize(rate, android.media.AudioFormat.CHANNEL_IN_MONO, android.media.AudioFormat.ENCODING_PCM_16BIT)
        if (minBuf <= 0) return null
        val rec = try {
            android.media.AudioRecord(android.media.MediaRecorder.AudioSource.MIC, rate, android.media.AudioFormat.CHANNEL_IN_MONO,
                android.media.AudioFormat.ENCODING_PCM_16BIT, maxOf(minBuf, SleepSounds.FRAME_SAMPLES * 2) * 2)
        } catch (_: SecurityException) { return null } catch (_: Exception) { return null }
        if (rec.state != android.media.AudioRecord.STATE_INITIALIZED) { rec.release(); return null }
        var loudest = -100.0
        try {
            rec.startRecording()
            val buf = ShortArray(SleepSounds.FRAME_SAMPLES)
            repeat(30) {
                var got = 0
                while (got < buf.size) { val n = rec.read(buf, got, buf.size - got); if (n <= 0) break; got += n }
                if (got > 0) loudest = maxOf(loudest, SleepSounds.frameOf(buf, got).db)
            }
        } catch (_: Exception) { return null } finally {
            runCatching { rec.stop() }; rec.release()
        }
        p.edit().putLong("noise_at", System.currentTimeMillis()).apply()
        // dBFS to a rough sound level: phone mics clip near 90-100 dB, so full scale is taken as 94 dB.
        return (loudest + 94).toInt().coerceIn(20, 110)
    }

    /** A check right now, for the "measure now" button. */
    suspend fun noiseNow(ctx: Context): Int? = withContext(Dispatchers.IO) {
        val v = runCatching { sampleNoise(ctx.applicationContext, force = true) }.getOrNull() ?: return@withContext null
        init(ctx)
        val today = LocalDate.now().toString()
        val days = _days.value.toMutableMap()
        val d = days[today] ?: Day(today)
        days[today] = d.copy(noiseMax = maxOf(d.noiseMax ?: 0, v))
        _days.value = days
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("days", LocalCrypto.sealString(serializeDays(days))).apply()
        _now.value = (_now.value ?: Now()).copy(noise = v)
        v
    }

    // ── Sensors ──────────────────────────────────────────────────────────────

    private suspend fun readSensor(ctx: Context, type: Int): Float? {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return null
        val sensor = sm.getDefaultSensor(type) ?: return null
        return withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine<Float?> { cont ->
                val listener = object : SensorEventListener {
                    override fun onSensorChanged(event: SensorEvent) {
                        sm.unregisterListener(this)
                        if (cont.isActive) cont.resume(event.values.firstOrNull())
                    }
                    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
                }
                val ok = sm.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                if (!ok && cont.isActive) cont.resume(null)
                cont.invokeOnCancellation { sm.unregisterListener(listener) }
            }
        }
    }

    // Barometer samples (time, hPa) for the last 3 days, used when there's no forecast.
    private fun samples(ctx: Context): List<Pair<Long, Double>> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("samples", null).orEmpty()
        return raw.split("|").mapNotNull { s ->
            val i = s.indexOf(','); if (i <= 0) null else {
                val t = s.substring(0, i).toLongOrNull(); val v = s.substring(i + 1).toDoubleOrNull()
                if (t == null || v == null) null else t to v
            }
        }
    }

    private fun addSample(ctx: Context, atMs: Long, hpa: Double) {
        val cut = atMs - 3 * 24 * 3_600_000L
        val list = (samples(ctx) + (atMs to hpa)).filter { it.first >= cut }.takeLast(200)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("samples", list.joinToString("|") { "${it.first},${"%.2f".format(java.util.Locale.US, it.second)}" }).apply()
    }

    /** The sample closest to [atMs], if one is within 3 hours of it. */
    private fun sampleAt(list: List<Pair<Long, Double>>, atMs: Long): Double? =
        list.minByOrNull { kotlin.math.abs(it.first - atMs) }?.takeIf { kotlin.math.abs(it.first - atMs) <= 3 * 3_600_000L }?.second

    private fun dateOf(ms: Long): String = java.time.Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().toString()

    // ── Screen time (only with usage access) ─────────────────────────────────

    private fun screenMinutes(ctx: Context, fromMs: Long, toMs: Long): Int? {
        if (Build.VERSION.SDK_INT < 28 || toMs <= fromMs) return null
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        return runCatching {
            val events = usm.queryEvents(fromMs - 12 * 3_600_000L, toMs)
            val e = UsageEvents.Event()
            var onSince: Long? = null
            var total = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(e)
                when (e.eventType) {
                    UsageEvents.Event.SCREEN_INTERACTIVE -> if (onSince == null) onSince = e.timeStamp
                    UsageEvents.Event.SCREEN_NON_INTERACTIVE -> onSince?.let { s ->
                        total += (minOf(e.timeStamp, toMs) - maxOf(s, fromMs)).coerceAtLeast(0L)
                        onSince = null
                    }
                }
            }
            onSince?.let { s -> total += (toMs - maxOf(s, fromMs)).coerceAtLeast(0L) }
            (total / 60_000L).toInt()
        }.getOrNull()
    }

    // ── Forecast (Open-Meteo, free, no account) ──────────────────────────────

    /** Why the forecast is missing, in plain words (shown small on the headache screen), or null when it worked. */
    private val _forecastProblem = MutableStateFlow<String?>(null)
    val forecastProblem: StateFlow<String?> = _forecastProblem.asStateFlow()

    @Volatile private var cachedForecast: Forecast? = null
    @Volatile private var cachedAt = 0L

    private class Forecast(
        val pressureNow: Double?, val change24: Double?, val next12: Double?, val tempNow: Double?, val humidityNow: Int?,
        val days: Map<String, DayF>,
    )
    private class DayF(val pMin: Double?, val pMax: Double?, val drop24: Double?, val tempMax: Double?, val humidity: Int?)

    @android.annotation.SuppressLint("MissingPermission")
    private suspend fun place(ctx: Context): Pair<Double, Double>? {
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (hasLocation(ctx)) {
            val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            var best: android.location.Location? = runCatching {
                lm?.getProviders(true).orEmpty().mapNotNull { pr ->
                    try { lm?.getLastKnownLocation(pr) } catch (_: SecurityException) { null }
                }.maxByOrNull { it.time }
            }.getOrNull()
            // No recent position on the phone (often right after location is first allowed): ask for a rough one now.
            if (best == null || System.currentTimeMillis() - best.time > 6 * 3_600_000L) {
                val fresh = try {
                    val client = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(ctx)
                    val cts = com.google.android.gms.tasks.CancellationTokenSource()
                    try {
                        withTimeoutOrNull(8_000L) {
                            client.getCurrentLocation(com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                        } ?: withTimeoutOrNull(2_000L) { client.lastLocation.await() }
                    } finally { cts.cancel() }
                } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { null }
                if (fresh != null) best = fresh
            }
            if (best != null) {
                // Rounded to about 10 km: enough for the weather, not enough to find a home.
                val lat = Math.round(best.latitude * 10) / 10.0
                val lon = Math.round(best.longitude * 10) / 10.0
                p.edit().putString("place", "$lat,$lon").apply()
                return lat to lon
            }
        }
        val saved = p.getString("place", null)?.split(",") ?: return null
        val lat = saved.getOrNull(0)?.toDoubleOrNull(); val lon = saved.getOrNull(1)?.toDoubleOrNull()
        return if (lat != null && lon != null) lat to lon else null
    }

    private suspend fun forecast(ctx: Context): Forecast? {
        val (lat, lon) = place(ctx) ?: run {
            _forecastProblem.value = if (hasLocation(ctx)) "Waiting for your location" else "Allow location for the local forecast"
            return null
        }
        val url = URL("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&hourly=pressure_msl,temperature_2m,relative_humidity_2m&past_days=2&forecast_days=2&timezone=auto")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 8_000; readTimeout = 8_000
            // The weather service refuses Android's default "Dalvik/…" identity (403); a named one is accepted.
            setRequestProperty("User-Agent", "HolySteps/${com.holysteps.app.BuildConfig.VERSION_NAME} (Android)")
            setRequestProperty("Accept", "application/json")
        }
        val body = try {
            if (conn.responseCode != 200) { _forecastProblem.value = "Weather service answered ${conn.responseCode}"; return null }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
        val h = JSONObject(body).getJSONObject("hourly")
        val time = h.getJSONArray("time")
        fun arr(name: String): List<Double?> = h.optJSONArray(name)?.let { a -> (0 until a.length()).map { if (a.isNull(it)) null else a.optDouble(it) } } ?: emptyList()
        val p = arr("pressure_msl"); val temp = arr("temperature_2m"); val hum = arr("relative_humidity_2m")
        val times = (0 until time.length()).map { time.getString(it) }
        val nowKey = LocalDateTime.now().truncatedTo(ChronoUnit.HOURS).toString().take(16)
        // The forecast's hours are in the place's own time zone; if this hour isn't listed, use the closest earlier one.
        val i = times.indexOf(nowKey).takeIf { it >= 0 } ?: times.indexOfLast { it <= nowKey }.takeIf { it >= 0 }
            ?: run { _forecastProblem.value = "Weather data had no hour for now ($nowKey, first ${times.firstOrNull()})"; return null }
        fun at(list: List<Double?>, k: Int) = list.getOrNull(k)
        val change24 = at(p, i)?.let { a -> at(p, i - 24)?.let { b -> a - b } }
        val next12 = at(p, i)?.let { a -> at(p, i + 12)?.let { b -> b - a } }
        val byDay = times.indices.groupBy { times[it].take(10) }
        val today = LocalDate.now()
        val days = byDay.filterKeys { it <= today.toString() && it >= today.minusDays(1).toString() }.mapValues { (_, idx) ->
            val ps = idx.mapNotNull { at(p, it) }
            val drops = idx.mapNotNull { k -> at(p, k - 24)?.let { b -> at(p, k)?.let { a -> b - a } } }
            DayF(ps.minOrNull(), ps.maxOrNull(), drops.maxOrNull()?.coerceAtLeast(0.0), idx.mapNotNull { at(temp, it) }.maxOrNull(),
                idx.mapNotNull { at(hum, it) }.maxOrNull()?.toInt())
        }
        return Forecast(at(p, i), change24, next12, at(temp, i), at(hum, i)?.toInt(), days)
    }

    // ── Storage ──────────────────────────────────────────────────────────────

    private fun serializeDays(m: Map<String, Day>): String = JSONArray().apply {
        m.values.sortedBy { it.date }.forEach { d ->
            put(JSONObject().apply {
                put("d", d.date)
                d.pMin?.let { put("pn", it) }; d.pMax?.let { put("px", it) }; d.drop24?.let { put("dr", it) }
                d.tempMax?.let { put("t", it) }; d.humidity?.let { put("h", it) }; d.luxMax?.let { put("l", it) }
                d.screenMin?.let { put("s", it) }; d.lateScreenMin?.let { put("ls", it) }; d.noiseMax?.let { put("nz", it) }
            })
        }
    }.toString()

    private fun parseDays(raw: String?): Map<String, Day> = runCatching {
        val a = JSONArray(raw ?: return emptyMap())
        (0 until a.length()).map { a.getJSONObject(it) }.associate { o ->
            fun d(k: String) = if (o.has(k)) o.optDouble(k) else null
            fun i(k: String) = if (o.has(k)) o.optInt(k) else null
            val date = o.getString("d")
            date to Day(date, d("pn"), d("px"), d("dr"), d("t"), i("h"), i("l"), i("s"), i("ls"), i("nz"))
        }
    }.getOrDefault(emptyMap())

    fun clear(ctx: Context) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
        _days.value = emptyMap(); _now.value = null
    }

    // ── Heads-up when the pressure is falling fast ───────────────────────────

    /** At most once a day, and only for someone who has logged at least 2 headaches. */
    fun maybeWarn(ctx: Context, now: Now) {
        HeadacheTracker.init(ctx)
        if (HeadacheTracker.entries.value.size < 2) return
        val falling = (now.change24 ?: 0.0) <= -FALL_HPA || (now.next12 ?: 0.0) <= -FALL_HPA
        if (!falling) return
        val p = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = LocalDate.now().toString()
        if (p.getString("warned", null) == today) return
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        ReminderScheduler.ensureChannel(ctx, true)
        val open = PendingIntent.getActivity(ctx, 3301,
            Intent(ctx, com.holysteps.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("open_route", "headaches"), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val title = com.holysteps.app.i18n.tr("🌦️ Air pressure is falling")
        val text = com.holysteps.app.i18n.tr("Pressure changes often come before headaches. Drink water, take screen breaks and keep your medicine close today.")
        val n = NotificationCompat.Builder(ctx, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(com.holysteps.app.R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        try { com.holysteps.app.data.TeenNotify.post(ctx, 3301, n, com.holysteps.app.data.TeenProfile.NoteKind.ENGAGEMENT) } catch (_: SecurityException) { }
        p.edit().putString("warned", today).apply()
    }
}

class EnvWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val now = runCatching { EnvLog.record(applicationContext) }.getOrNull() ?: return Result.success()
        runCatching { EnvLog.maybeWarn(applicationContext, now) }
        return Result.success()
    }
}
