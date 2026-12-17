package com.holysteps.app.health

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt
import kotlin.reflect.KClass

/**
 * Everything that talks to Health Connect. Only used on Android 9 and later (Health Connect doesn't exist before
 * that, and this library needs newer Java time classes), so nothing outside this file touches its classes.
 * Every kind of data is read separately: one the person didn't share, or that fails, never stops the rest.
 */
@RequiresApi(Build.VERSION_CODES.P)
internal object HealthConnectReader {
    private const val TAG = "HealthConnect"

    /**
     * What the Rings & watches screen asks to read, with a name for people. Read-only: HolySteps never writes to Health
     * Connect. Each kind's one-line reason ([REASONS]) is shown on that screen before the system dialog opens.
     */
    val KINDS: List<Pair<String, String>> = listOf(
        HealthPermission.getReadPermission(StepsRecord::class) to "Steps",
        HealthPermission.getReadPermission(ExerciseSessionRecord::class) to "Workouts",
        HealthPermission.getReadPermission(SleepSessionRecord::class) to "Sleep",
        HealthPermission.getReadPermission(HeartRateRecord::class) to "Heart rate",
        HealthPermission.getReadPermission(RestingHeartRateRecord::class) to "Resting heart rate",
        HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class) to "Heart rate variability",
        HealthPermission.getReadPermission(OxygenSaturationRecord::class) to "Blood oxygen"
    )
    val PERMISSIONS: Set<String> = KINDS.map { it.first }.toSet()

    /** Why each kind is read, shown on Rings & watches before Health Connect's dialog (same order as [KINDS]). */
    val REASONS: List<String> = listOf(
        "Steps: your ring or watch's steps count when they're more than your phone's (never added on top).",
        "Workouts: your last week of workouts, listed with your walks.",
        "Sleep: last night and your 30-night trend, for bedtime suggestions.",
        "Heart rate: today's average, and during the walks you record.",
        "Resting heart rate: compared with your usual to suggest an easy or a normal walk.",
        "Heart rate variability: compared with your usual (also used by Spirit & stress).",
        "Blood oxygen: last night's reading from your ring or watch, shown with your other numbers."
    )

    /** Asked for on its own from Faith > Spirit & stress. */
    val HRV_PERMISSION: String = HealthPermission.getReadPermission(HeartRateVariabilityRmssdRecord::class)

    /** Lets HolySteps read while it is closed (Android 14+ with a recent Health Connect; elsewhere never granted). */
    const val BACKGROUND_PERMISSION = "android.permission.health.READ_HEALTH_DATA_IN_BACKGROUND"

    /** Everything the person has allowed HolySteps, including the background permission. */
    suspend fun allGranted(ctx: Context): Set<String> = client(ctx).permissionController.getGrantedPermissions()

    fun status(ctx: Context): Int = HealthConnectClient.getSdkStatus(ctx)

    /**
     * Asked for only when someone chooses to bring their period history in from another app (Bring your data): the
     * periods themselves, and the older history Health Connect otherwise keeps back (it shows an app only the last
     * 30 days until this is allowed; phones that don't know the permission simply don't grant it).
     */
    val PERIOD_PERMISSION: String = HealthPermission.getReadPermission(MenstruationPeriodRecord::class)
    val PERIOD_PERMISSIONS: Set<String> = setOf(PERIOD_PERMISSION, "android.permission.health.READ_HEALTH_DATA_HISTORY")

    /** Periods other apps (Flo, Clue, Samsung Health…) wrote to Health Connect: first day and length in days, oldest first. Null if not allowed. */
    suspend fun periods(ctx: Context): List<Pair<String, Int>>? {
        val c = client(ctx)
        if (PERIOD_PERMISSION !in c.permissionController.getGrantedPermissions()) return null
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val out = ArrayList<Pair<String, Int>>()
        var token: String? = null
        var pages = 0
        do {
            val page = c.readRecords(ReadRecordsRequest(MenstruationPeriodRecord::class, TimeRangeFilter.between(now.minusSeconds(5L * 366 * 86400), now), pageToken = token))
            for (r in page.records) {
                val first = r.startTime.atZone(zone).toLocalDate()
                val last = r.endTime.atZone(zone).toLocalDate()
                out += first.toString() to (java.time.temporal.ChronoUnit.DAYS.between(first, last).toInt() + 1).coerceIn(1, 14)
            }
            token = page.pageToken
        } while (token != null && ++pages < 50)
        return out.sortedBy { it.first }
    }
    /**
     * Asked for only when someone taps "Bring temperature from my ring or watch" in the fertility signs card: waking
     * (basal) and body temperature, and the older history Health Connect otherwise keeps back.
     */
    val TEMP_PERMISSIONS: Set<String> = setOf(
        HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class),
        HealthPermission.getReadPermission(BodyTemperatureRecord::class),
        "android.permission.health.READ_HEALTH_DATA_HISTORY"
    )

    /**
     * Waking temperatures in °F, one per day (date, °F), oldest first, from the last 120 days. A basal reading wins; otherwise
     * the first body-temperature reading before 10 a.m. Anything outside 94-101.5 °F is dropped. Null if neither kind is allowed.
     */
    suspend fun temperatures(ctx: Context): List<Pair<String, Double>>? {
        val c = client(ctx)
        val granted = c.permissionController.getGrantedPermissions()
        val basalOk = HealthPermission.getReadPermission(BasalBodyTemperatureRecord::class) in granted
        val bodyOk = HealthPermission.getReadPermission(BodyTemperatureRecord::class) in granted
        if (!basalOk && !bodyOk) return null
        val zone = ZoneId.systemDefault()
        val now = Instant.now()
        val range = TimeRangeFilter.between(now.minusSeconds(120L * 86400), now)
        val basal = HashMap<String, Double>()
        val body = HashMap<String, Pair<Instant, Double>>()
        if (basalOk) {
            var token: String? = null; var pages = 0
            do {
                val page = c.readRecords(ReadRecordsRequest(BasalBodyTemperatureRecord::class, range, pageToken = token))
                for (r in page.records) { val f = r.temperature.inFahrenheit; if (f in 94.0..101.5) basal.putIfAbsent(r.time.atZone(zone).toLocalDate().toString(), f) }
                token = page.pageToken
            } while (token != null && ++pages < 20)
        }
        if (bodyOk) {
            var token: String? = null; var pages = 0
            do {
                val page = c.readRecords(ReadRecordsRequest(BodyTemperatureRecord::class, range, pageToken = token))
                for (r in page.records) {
                    val local = r.time.atZone(zone); val f = r.temperature.inFahrenheit
                    if (local.hour >= 10 || f !in 94.0..101.5) continue
                    val d = local.toLocalDate().toString()
                    val cur = body[d]
                    if (cur == null || r.time.isBefore(cur.first)) body[d] = r.time to f
                }
                token = page.pageToken
            } while (token != null && ++pages < 20)
        }
        val out = HashMap<String, Double>()
        body.forEach { (d, p) -> out[d] = p.second }
        out.putAll(basal)
        return out.entries.sortedBy { it.key }.map { it.key to Math.round(it.value * 10) / 10.0 }
    }

    private fun client(ctx: Context) = HealthConnectClient.getOrCreate(ctx)

    /**
     * Average heart rate variability (RMSSD, ms) per day for the last [days] days, for Spirit & stress. Empty when
     * Health Connect isn't there or the permission wasn't given; nothing is asked for here.
     */
    suspend fun dailyHrv(ctx: Context, days: Int): Map<String, Double> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return emptyMap()
        if (runCatching { HealthConnectClient.getSdkStatus(ctx) }.getOrDefault(1) != HealthConnectClient.SDK_AVAILABLE) return emptyMap()
        val c = client(ctx)
        if (perm(HeartRateVariabilityRmssdRecord::class) !in c.permissionController.getGrantedPermissions()) return emptyMap()
        val now = Instant.now()
        val zone = ZoneId.systemDefault()
        val recs = try {
            c.readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, TimeRangeFilter.between(now.minusSeconds(days * 86_400L), now))).records
        } catch (e: CancellationException) { throw e } catch (_: Exception) { return emptyMap() }
        return recs.groupBy { it.time.atZone(zone).toLocalDate().toString() }.mapValues { (_, l) -> l.map { it.heartRateVariabilityMillis }.average() }
    }

    suspend fun granted(ctx: Context): Set<String> = client(ctx).permissionController.getGrantedPermissions().intersect(PERMISSIONS)

    suspend fun revokeAll(ctx: Context) = client(ctx).permissionController.revokeAllPermissions()

    private fun perm(k: KClass<out Record>) = HealthPermission.getReadPermission(k)


    // ── Treadmill: a workout the treadmill maker's app wrote to Health Connect ─────────────────────────────
    /** What "From an app" asks to read, only when the person taps it: workouts, their distance and steps, and heart rate. Never written. */
    val WORKOUT_IMPORT_PERMISSIONS: Set<String> = setOf(perm(ExerciseSessionRecord::class), perm(DistanceRecord::class), perm(StepsRecord::class), perm(HeartRateRecord::class))

    /** Walks, runs and treadmill runs of the last [days] days, newest first, with their distance, steps and heart rate when shared. */
    suspend fun treadmillWorkouts(ctx: Context, days: Int): List<ImportableWorkout> {
        val c = client(ctx)
        val g = c.permissionController.getGrantedPermissions()
        if (perm(ExerciseSessionRecord::class) !in g) return emptyList()
        val now = Instant.now()
        val recs = c.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(now.minusSeconds(days * 86400L), now), ascendingOrder = false, pageSize = 50)).records
            .filter { it.exerciseType == 79 || it.exerciseType == 56 || it.exerciseType == 57 }
        return recs.take(20).map { r ->
            val range = TimeRangeFilter.between(r.startTime, r.endTime)
            val origin = setOf(r.metadata.dataOrigin)
            val agg = runCatching {
                val metrics = buildSet {
                    if (perm(DistanceRecord::class) in g) add(DistanceRecord.DISTANCE_TOTAL)
                    if (perm(StepsRecord::class) in g) add(StepsRecord.COUNT_TOTAL)
                    if (perm(HeartRateRecord::class) in g) { add(HeartRateRecord.BPM_AVG); add(HeartRateRecord.BPM_MAX) }
                }
                if (metrics.isEmpty()) null else c.aggregate(AggregateRequest(metrics, range, origin))
            }.getOrNull()
            val (name, _) = HealthLogic.exerciseLabel(r.exerciseType)
            ImportableWorkout(
                key = r.metadata.id, startMs = r.startTime.toEpochMilli(), endMs = r.endTime.toEpochMilli(),
                title = r.title?.takeIf { it.isNotBlank() }?.take(40) ?: name, source = HealthLogic.sourceLabel(r.metadata.dataOrigin.packageName),
                distanceM = agg?.get(DistanceRecord.DISTANCE_TOTAL)?.inMeters?.roundToInt()?.takeIf { it > 0 },
                steps = agg?.get(StepsRecord.COUNT_TOTAL)?.toInt()?.takeIf { it > 0 },
                avgHr = agg?.get(HeartRateRecord.BPM_AVG)?.toInt(), maxHr = agg?.get(HeartRateRecord.BPM_MAX)?.toInt()
            )
        }
    }

    /** Average and highest heart rate between [startMs] and [endMs] (a walk), or null when nothing was recorded. */
    suspend fun heartRateDuring(ctx: Context, startMs: Long, endMs: Long): Pair<Int, Int>? {
        if (perm(HeartRateRecord::class) !in granted(ctx)) return null
        val r = client(ctx).aggregate(
            AggregateRequest(
                setOf(HeartRateRecord.BPM_AVG, HeartRateRecord.BPM_MAX),
                TimeRangeFilter.between(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs)),
            )
        )
        val avg = r[HeartRateRecord.BPM_AVG] ?: return null
        val max = r[HeartRateRecord.BPM_MAX] ?: avg
        return avg.toInt() to maxOf(avg, max).toInt()
    }

    /**
     * Every heart-rate sample between [startMs] and [endMs] as (epoch ms, bpm), oldest first, for heart-rate zones and
     * the walk's Effort score. Empty when not allowed or nothing was recorded. Read on demand; nothing is stored.
     */
    suspend fun heartRateSamples(ctx: Context, startMs: Long, endMs: Long): List<Pair<Long, Int>> {
        if (perm(HeartRateRecord::class) !in granted(ctx)) return emptyList()
        val recs = client(ctx).readRecords(ReadRecordsRequest(HeartRateRecord::class,
            TimeRangeFilter.between(Instant.ofEpochMilli(startMs), Instant.ofEpochMilli(endMs)), pageSize = 1000)).records
        return recs.flatMap { r -> r.samples.map { it.time.toEpochMilli() to it.beatsPerMinute.toInt() } }
            .filter { it.first in startMs..endMs && it.second in 30..230 }.sortedBy { it.first }
    }

    /** One kind of data. [t] counts the parts tried ([0]) and the ones that failed ([1]). */
    private suspend fun <T> part(t: IntArray, name: String, block: suspend () -> T?): T? {
        t[0]++
        return try { block() } catch (e: CancellationException) { throw e } catch (e: Exception) {
            t[1]++; Log.w(TAG, "read $name", e); null
        }
    }

    /** A day's count from the known ring and watch apps as Health Connect adds it up, the step guard's windows it was checked against, and the result. */
    private data class Checked(val sum: Long, val windows: Int, val steps: Long)
    /** Days whose records were gone through, so an unchanged day isn't read again (only [read] touches it, one call at a time). */
    private val checked = HashMap<String, Checked>()
    /** More pages of step records than any ring or watch writes in a week (a page is 1,000). */
    private const val MAX_STEP_PAGES = 60

    /**
     * Asks Health Connect for only the known ring and watch apps' data ([origins]); if it won't take the list (a version
     * that doesn't know one of the apps), asks for everything instead. Which records count is decided record by record
     * either way ([HealthLogic.wearableSteps]), so the list only saves reading what won't be used.
     */
    private suspend fun <T> withOrigins(origins: Set<DataOrigin>, ask: suspend (Set<DataOrigin>) -> T): T =
        try { ask(origins) } catch (e: CancellationException) { throw e } catch (e: Exception) {
            Log.w(TAG, "steps by app list refused, reading all: ${e.javaClass.simpleName}")
            ask(emptySet())
        }

    /** Every step record the known ring and watch apps wrote between [from] and [to]. */
    private suspend fun stepRecords(c: HealthConnectClient, from: Instant, to: Instant, origins: Set<DataOrigin>): List<StepRecordLike> =
        withOrigins(origins) { stepRecordsFrom(c, from, to, it) }

    private suspend fun stepRecordsFrom(c: HealthConnectClient, from: Instant, to: Instant, origins: Set<DataOrigin>): List<StepRecordLike> {
        val out = ArrayList<StepRecordLike>()
        var token: String? = null
        var pages = 0
        do {
            val page = c.readRecords(ReadRecordsRequest(StepsRecord::class, TimeRangeFilter.between(from, to), dataOriginFilter = origins, pageToken = token))
            for (r in page.records) out += StepRecordLike(
                r.startTime.toEpochMilli(), r.endTime.toEpochMilli(), r.count, r.metadata.dataOrigin.packageName,
                manual = r.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY,
                phone = r.metadata.device?.type == Device.TYPE_PHONE
            )
            token = page.pageToken
            if (++pages > MAX_STEP_PAGES) throw IllegalStateException("too many step records")
        } while (token != null)
        return out
    }

    /** [checked]: days gone through record by record (yyyy-MM-dd to steps). [todayShown]: today's number for the screen. */
    private class WearableSteps(val checked: Map<String, Long>, val todayShown: Long?)

    /**
     * The last 8 days of steps from rings, watches and bands: see [HealthLogic.wearableSteps] for what counts.
     * [appSteps] is what HolySteps itself has measured for each day. A day is gone through record by record when the
     * wearable apps hold more than that, and only such days are in the result: a day's sum alone is never something
     * to add steps on (it is only shown). If the records can't be read, nothing is returned for the day.
     */
    private suspend fun wearableStepsByDay(c: HealthConnectClient, zone: ZoneId, today: LocalDate, nowI: Instant, appSteps: Map<String, Int>,
                                           machineWindows: List<Pair<Long, Long>>, sources: MutableSet<String>): WearableSteps {
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val first = today.minusDays(7)
        val origins = HealthLogic.STEP_SOURCE_PACKAGES.map { DataOrigin(it) }.toSet()
        val sums = withOrigins(origins) { only ->
            c.aggregateGroupByPeriod(
                AggregateGroupByPeriodRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(first.atStartOfDay(), LocalDateTime.now(zone)),
                    timeRangeSlicer = Period.ofDays(1),
                    dataOriginFilter = only
                )
            )
        }.mapNotNull { g ->
            g.result[StepsRecord.COUNT_TOTAL]?.takeIf { it > 0 }?.let { n ->
                g.result.dataOrigins.filter { HealthLogic.isStepSource(it.packageName) }.forEach { sources += HealthLogic.sourceLabel(it.packageName) }
                g.startTime.toLocalDate().format(fmt) to n
            }
        }.toMap()
        val windows = machineWindows.hashCode()
        checked.keys.retainAll { it >= first.format(fmt) }
        val need = sums.filter { (day, n) -> n > (appSteps[day] ?: 0) && checked[day]?.let { it.sum == n && it.windows == windows } != true }.keys.sorted()
        if (need.isNotEmpty()) {
            val from = LocalDate.parse(need.first()).atStartOfDay(zone).toInstant().minusSeconds(3600)   // a record may begin before midnight
            val to = minOf(LocalDate.parse(need.last()).plusDays(1).atStartOfDay(zone).toInstant(), nowI.plusSeconds(1))
            val records = stepRecords(c, from, to, origins)
            for (day in need) {
                val d = LocalDate.parse(day)
                val steps = HealthLogic.wearableSteps(records, d.atStartOfDay(zone).toInstant().toEpochMilli(), d.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), machineWindows)
                checked[day] = Checked(sums.getValue(day), windows, steps)
            }
        }
        val result = sums.mapNotNull { (day, n) -> checked[day]?.takeIf { it.sum == n && it.windows == windows }?.let { day to it.steps } }.toMap()
        val todayKey = today.format(fmt)
        return WearableSteps(result, result[todayKey] ?: sums[todayKey])
    }

    /**
     * @param appSteps what HolySteps itself has measured per day (yyyy-MM-dd), so only days a wearable could add to are read in full
     * @param machineWindows stretches of time whose steps the phone's step guard judged machine-made (StepGuard.machineWindows)
     */
    suspend fun read(ctx: Context, granted: Set<String>, now: Long, appSteps: Map<String, Int> = emptyMap(), machineWindows: List<Pair<Long, Long>> = emptyList()): HealthSnapshot {
        val c = client(ctx)
        val zone = ZoneId.systemDefault()
        val nowI = Instant.ofEpochMilli(now)
        val today = LocalDate.now(zone)
        val todayStart = today.atStartOfDay(zone).toInstant()
        val sources = linkedSetOf<String>()
        val t = IntArray(2)
        fun label(pkg: String) = HealthLogic.sourceLabel(pkg)

        val stepSources = linkedSetOf<String>()
        val wearable = if (perm(StepsRecord::class) in granted) part(t, "steps") {
            wearableStepsByDay(c, zone, today, nowI, appSteps, machineWindows, stepSources)
        } else null
        sources += stepSources
        val stepsByDay = wearable?.checked
        val stepsToday = wearable?.todayShown
        val phoneStepsToday = appSteps[today.format(DateTimeFormatter.ISO_LOCAL_DATE)]?.toLong()

        // Other apps that wrote steps today: named on the screen, so nobody wonders why their steps aren't counted.
        val ignored = if (perm(StepsRecord::class) in granted) part(IntArray(2), "other step apps") {
            c.aggregate(AggregateRequest(setOf(StepsRecord.COUNT_TOTAL), TimeRangeFilter.between(todayStart, nowI))).dataOrigins
                .map { it.packageName }.filter { !HealthLogic.isStepSource(it) && !HealthLogic.isPhoneOrigin(it) && it != ctx.packageName }
                .map { HealthLogic.sourceLabel(it, it) }.distinct().take(4)
        } else null

        val dayFmt = DateTimeFormatter.ISO_LOCAL_DATE
        val dayOf = { ms: Long -> Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().format(dayFmt) }

        // The last 30 nights: last night for the numbers, every night for Trends.
        var sleepByDay: Map<String, Int> = emptyMap()
        val sleep = if (perm(SleepSessionRecord::class) in granted) part(t, "sleep") {
            val recs = c.readRecords(ReadRecordsRequest(SleepSessionRecord::class, TimeRangeFilter.between(nowI.minusSeconds(31L * 86400), nowI))).records
            val nights = recs.map { r ->
                SleepSessionLike(r.startTime.toEpochMilli(), r.endTime.toEpochMilli(),
                    r.stages.map { Triple(it.startTime.toEpochMilli(), it.endTime.toEpochMilli(), it.stage) }, label(r.metadata.dataOrigin.packageName))
            }
            sleepByDay = HealthLogic.sleepByWakeDay(nights, dayOf)
            HealthLogic.lastNight(nights, now)?.also { sources += it.source }
        } else null

        // Resting heart rate: the usual is the last 9 days (as before); the last 30 days go to Trends.
        var restingByDay: Map<String, Int> = emptyMap()
        val resting = if (perm(RestingHeartRateRecord::class) in granted) part(t, "resting heart rate") {
            val recs = c.readRecords(ReadRecordsRequest(RestingHeartRateRecord::class, TimeRangeFilter.between(nowI.minusSeconds(30L * 86400), nowI))).records
            recs.lastOrNull()?.let { sources += label(it.metadata.dataOrigin.packageName) }
            val samples = recs.map { it.time.toEpochMilli() to it.beatsPerMinute.toDouble() }
            restingByDay = HealthLogic.lastPerDay(samples, dayOf)
            HealthLogic.latestAndBaseline(samples.filter { it.first >= now - 9 * 86_400_000L })
        } else null

        val hrv = if (perm(HeartRateVariabilityRmssdRecord::class) in granted) part(t, "hrv") {
            val recs = c.readRecords(ReadRecordsRequest(HeartRateVariabilityRmssdRecord::class, TimeRangeFilter.between(nowI.minusSeconds(9 * 86400), nowI))).records
            recs.lastOrNull()?.let { sources += label(it.metadata.dataOrigin.packageName) }
            HealthLogic.latestAndBaseline(recs.map { it.time.toEpochMilli() to it.heartRateVariabilityMillis })
        } else null

        val spo2 = if (perm(OxygenSaturationRecord::class) in granted) part(t, "blood oxygen") {
            c.readRecords(ReadRecordsRequest(OxygenSaturationRecord::class, TimeRangeFilter.between(nowI.minusSeconds(2 * 86400), nowI))).records
                .maxByOrNull { it.time }?.percentage?.value
        } else null

        val avgHr = if (perm(HeartRateRecord::class) in granted) part(t, "heart rate") {
            c.aggregate(AggregateRequest(setOf(HeartRateRecord.BPM_AVG), TimeRangeFilter.between(todayStart, nowI)))[HeartRateRecord.BPM_AVG]
        } else null

        val workouts = if (perm(ExerciseSessionRecord::class) in granted) part(t, "workouts") {
            c.readRecords(ReadRecordsRequest(ExerciseSessionRecord::class, TimeRangeFilter.between(nowI.minusSeconds(7 * 86400), nowI), ascendingOrder = false, pageSize = 30)).records
                .map { r ->
                    val (name, emoji) = HealthLogic.exerciseLabel(r.exerciseType)
                    val src = label(r.metadata.dataOrigin.packageName).also { sources += it }
                    WorkoutSummary(r.exerciseType, r.title?.takeIf { it.isNotBlank() }?.take(40) ?: name, emoji, r.startTime.toEpochMilli(),
                        ((r.endTime.toEpochMilli() - r.startTime.toEpochMilli()) / 60_000L).toInt().coerceAtLeast(0), src)
                }.sortedByDescending { it.startMs }.take(10)
        } else null

        // Every read refused (most often: the app went to the background mid-read). Keep the last good reading.
        if (t[0] > 0 && t[1] == t[0]) throw IllegalStateException("Health Connect refused every read")
        return HealthSnapshot(
            at = now,
            phoneStepsToday = phoneStepsToday,
            stepsToday = stepsToday,
            stepsByDay = stepsByDay.orEmpty(),
            sleep = sleep,
            restingHr = resting?.first?.roundToInt(),
            restingHrBaseline = resting?.second?.roundToInt(),
            hrvMs = hrv?.first?.roundToInt(),
            hrvBaseline = hrv?.second?.roundToInt(),
            spo2 = spo2,
            avgHrToday = avgHr?.toInt(),
            workouts = workouts.orEmpty(),
            sources = sources.filter { it != "another app" || sources.size == 1 }.distinct(),
            stepSources = stepSources.toList(),
            sleepByDay = sleepByDay,
            restingHrByDay = restingByDay,
            stepSourcesIgnored = ignored.orEmpty()
        )
    }
}
