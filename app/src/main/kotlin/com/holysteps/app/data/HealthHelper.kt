package com.holysteps.app.data

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.holysteps.app.MainActivity
import com.holysteps.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import kotlin.math.abs

// ════════════════════════════════════════════════════════════════════════════
// Health helper: things the app learns from the person's own days and uses to
// help, all kept on the phone. None of it diagnoses anything.
//  - Take it easy: a few rough days in a row (short sleep, resting heart rate up,
//    low energy, far fewer steps) → suggest an easy day; programs go lighter.
//  - Patterns: what tends to go with better days, from their own check-ins.
//  - Headache patterns: what tends to come before their logged headaches.
//  - Low-mood watch: low check-ins for a week or more → a gentle card, and real
//    help if it keeps going. Never a notification, never sent anywhere.
//  - Medicine reminders, sitting breaks, a wind-down reminder before their usual
//    bedtime, and water reminders on long walks.
// ════════════════════════════════════════════════════════════════════════════

object HealthHelper {
    private const val PREFS = "health_helper"
    const val CHANNEL_ID = "health_helper"

    // ── Settings ─────────────────────────────────────────────────────────────
    data class Settings(
        val sitBreaks: Boolean = false,
        val water: Boolean = true,
        val windDown: Boolean = false,
        val moodWatch: Boolean = true,
        val takeEasy: Boolean = true,
    )

    private val _settings = MutableStateFlow(Settings())
    val settings: StateFlow<Settings> = _settings.asStateFlow()
    private val _meds = MutableStateFlow<List<Medicine>>(emptyList())
    val meds: StateFlow<List<Medicine>> = _meds.asStateFlow()
    private val _taken = MutableStateFlow<List<Taken>>(emptyList())
    val taken: StateFlow<List<Taken>> = _taken.asStateFlow()

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        val p = prefs(ctx)
        _settings.value = Settings(
            sitBreaks = p.getBoolean("sit", false), water = p.getBoolean("water", true), windDown = p.getBoolean("wind", false),
            moodWatch = p.getBoolean("mood", true), takeEasy = p.getBoolean("easy", true),
        )
        _meds.value = parseMeds(LocalCrypto.openString(p.getString("meds", null)))
        _taken.value = parseTaken(LocalCrypto.openString(p.getString("taken", null)))
    }

    fun update(ctx: Context, s: Settings) {
        _settings.value = s
        prefs(ctx).edit().putBoolean("sit", s.sitBreaks).putBoolean("water", s.water).putBoolean("wind", s.windDown)
            .putBoolean("mood", s.moodWatch).putBoolean("easy", s.takeEasy).apply()
        schedule(ctx)
    }

    /** Clears everything kept here (Profile → clear). */
    fun clearAll(ctx: Context) {
        _meds.value.forEach { MedAlarm.cancelAll(ctx, it) }
        prefs(ctx).edit().clear().apply()
        WholeYou.clear(ctx)
        BodyBasics.clear(ctx)
        NewParentCare.clear(ctx)
        init(ctx)
        schedule(ctx)
    }

    // ── Take it easy ─────────────────────────────────────────────────────────
    data class Easy(val reasons: List<String>, val days: Int)

    /**
     * Rough days: a day counts when at least one of these is true for it: under 6 hours of sleep (watch or check-in
     * "poor"), resting heart rate 5+ above their own usual, energy 1–2 in the check-in, or under half their usual steps.
     * Two or more rough days in the last three (including today or yesterday) → suggest taking it easy.
     */
    fun takeItEasy(
        today: String,
        stepHistory: Map<String, Int>,
        checkIns: List<DailyCheckIn>,
        sleepByDay: Map<String, Int>,
        restingHrByDay: Map<String, Int>,
        restingHrBaseline: Int?,
    ): Easy? {
        val past = (8..28).mapNotNull { stepHistory[shiftDate(today, -it)] }.filter { it > 0 }.sorted()
        val usualSteps = if (past.size >= 7) past[past.size / 2] else null
        val byDate = checkIns.associateBy { it.date }
        val reasonsAll = linkedSetOf<String>()
        var rough = 0
        var recentRough = false
        for (back in 0..2) {
            val d = shiftDate(today, -back)
            val r = mutableListOf<String>()
            val c = byDate[d]
            val slept = sleepByDay[d]
            if ((slept != null && slept in 1 until 360) || c?.sleep == "poor") r += "Short or poor sleep"
            val rhr = restingHrByDay[d]
            if (rhr != null && restingHrBaseline != null && rhr - restingHrBaseline >= 5) r += "Resting heart rate higher than usual"
            if (c != null && c.energy in 1..2) r += "Low energy"
            // Today's steps aren't finished, so only past days count for steps.
            val steps = stepHistory[d]
            if (back > 0 && usualSteps != null && steps != null && usualSteps >= 2000 && steps < usualSteps / 2) r += "Far fewer steps than usual"
            if (r.isNotEmpty()) { rough++; reasonsAll += r; if (back <= 1) recentRough = true }
        }
        return if (rough >= 2 && recentRough) Easy(reasonsAll.toList(), rough) else null
    }

    // ── Low-mood watch ───────────────────────────────────────────────────────
    enum class MoodLevel { NONE, GENTLE, HELP }

    /** GENTLE: 4+ low check-ins (mood 1–2) in the last 7 days. HELP: 8+ in the last 14, or a 1 on 3+ days of the last 7. */
    fun moodLevel(checkIns: List<DailyCheckIn>, today: String): MoodLevel {
        val last7 = (0..6).map { shiftDate(today, -it) }.toSet()
        val last14 = (0..13).map { shiftDate(today, -it) }.toSet()
        val low7 = checkIns.count { it.date in last7 && it.mood in 1..2 }
        val low14 = checkIns.count { it.date in last14 && it.mood in 1..2 }
        val veryLow7 = checkIns.count { it.date in last7 && it.mood == 1 }
        return when {
            low14 >= 8 || veryLow7 >= 3 -> MoodLevel.HELP
            low7 >= 4 -> MoodLevel.GENTLE
            else -> MoodLevel.NONE
        }
    }

    // ── Patterns: what goes with better days ─────────────────────────────────
    /**
     * Extra comparisons beyond the check-in trends: a walk before noon and the next night's sleep, and a program
     * workout and next-day energy. Same rule as the trends: 3+ days in each group and a real difference.
     */
    fun extraPatterns(
        checkIns: List<DailyCheckIn>,
        morningWalkDays: Set<String>,
        anyStepDays: Set<String>,
        programDays: Set<String>,
        minPerGroup: Int = 3,
    ): List<TrendInsight> {
        val out = mutableListOf<TrendInsight>()
        fun score(s: String) = when (s) { "great" -> 3.0; "okay" -> 2.0; "poor" -> 1.0; else -> null }
        // Sleep is rated the morning after, so a walk on day D goes with the check-in of D+1.
        val sleepPairs = checkIns.mapNotNull { c ->
            val s = score(c.sleep) ?: return@mapNotNull null
            val prev = shiftDate(c.date, -1)
            if (prev !in anyStepDays && prev !in morningWalkDays) return@mapNotNull null
            (prev in morningWalkDays) to s
        }
        val yes = sleepPairs.filter { it.first }.map { it.second }
        val no = sleepPairs.filter { !it.first }.map { it.second }
        if (yes.size >= minPerGroup && no.size >= minPerGroup) {
            val a = yes.average(); val b = no.average()
            val greatYes = yes.count { it >= 3.0 } * 100 / yes.size
            val greatNo = no.count { it >= 3.0 } * 100 / no.size
            if (abs(a - b) >= 0.35) out += TrendInsight(
                text = if (a > b) "🌙 You rate your sleep \"great\" $greatYes% of the time after a walk before noon, and $greatNo% after days without one (${yes.size} vs ${no.size} nights)."
                else "🌙 Your sleep has been rated a little lower after morning walks ($greatYes% \"great\" vs $greatNo%). Try walking later in the day and see.",
                metric = WellMetric.ENERGY, delta = a - b, withDays = yes.size, withoutDays = no.size,
            )
        }
        val energyPairs = checkIns.mapNotNull { c ->
            val prev = shiftDate(c.date, -1)
            if (c.energy !in 1..5 || prev !in anyStepDays) return@mapNotNull null
            (prev in programDays) to c.energy.toDouble()
        }
        val ey = energyPairs.filter { it.first }.map { it.second }
        val en = energyPairs.filter { !it.first }.map { it.second }
        if (ey.size >= minPerGroup && en.size >= minPerGroup && abs(ey.average() - en.average()) >= 0.4) {
            val a = ey.average(); val b = en.average()
            out += TrendInsight(
                text = "⚡ The day after a program workout your energy averages ${"%.1f".format(java.util.Locale.US, a)}, vs ${"%.1f".format(java.util.Locale.US, b)} otherwise (${ey.size} vs ${en.size} days).",
                metric = WellMetric.ENERGY, delta = a - b, withDays = ey.size, withoutDays = en.size,
            )
        }
        return out
    }

    /** One pattern a week: the same one all week, changing each Monday, so it reads as a weekly finding. */
    fun patternOfTheWeek(all: List<TrendInsight>, today: String): TrendInsight? {
        val helpful = all.filter { it.delta > 0 }.ifEmpty { all }
        if (helpful.isEmpty()) return null
        val week = runCatching { LocalDate.parse(today).let { it.toEpochDay() / 7 } }.getOrDefault(0L)
        return helpful.sortedByDescending { abs(it.delta) }.take(5).let { it[(week % it.size).toInt()] }
    }

    // ── Headache patterns ────────────────────────────────────────────────────
    data class HeadacheFactor(val text: String, val withRate: Int, val baseRate: Int)

    /**
     * What tends to come before their logged headaches, compared with all their other days that have the same data:
     * a short or poor night, a low-step day before, a low-mood or low-energy day before, and (for cycles) the days
     * around a period. Needs 4+ headaches; a factor shows when it's seen before a headache 1.5× as often as on other
     * days and at least twice.
     */
    fun headacheFactors(
        headaches: List<MenstrualMigraine.Headache>,
        checkIns: List<DailyCheckIn>,
        stepHistory: Map<String, Int>,
        sleepByDay: Map<String, Int>,
        periodStarts: List<String>,
        today: String,
    ): List<HeadacheFactor> {
        val hDays = headaches.map { it.date }.toSet()
        if (hDays.size < 4) return emptyList()
        val days = (0..89).map { shiftDate(today, -it) }
        val byDate = checkIns.associateBy { it.date }
        val past = days.mapNotNull { stepHistory[it] }.filter { it > 0 }.sorted()
        val usual = if (past.size >= 7) past[past.size / 2] else null
        val starts = periodStarts.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }

        fun poorNight(d: String): Boolean? = sleepByDay[d]?.let { it in 1 until 360 } ?: byDate[d]?.sleep?.takeIf { it.isNotBlank() }?.let { it == "poor" }
        fun lowSteps(d: String): Boolean? { val p = shiftDate(d, -1); val s = stepHistory[p] ?: return null; val u = usual ?: return null; return s < u * 0.6 }
        fun lowMoodBefore(d: String): Boolean? = byDate[shiftDate(d, -1)]?.let { it.mood in 1..2 || it.energy in 1..2 }
        fun nearPeriod(d: String): Boolean? {
            if (starts.size < 2) return null
            val x = runCatching { LocalDate.parse(d) }.getOrNull() ?: return null
            return starts.any { s -> val diff = x.toEpochDay() - s.toEpochDay(); diff in -2..3 }
        }

        val checks = listOf<Pair<String, (String) -> Boolean?>>(
            "A short or poor night's sleep" to ::poorNight,
            "A day with far fewer steps than usual the day before" to ::lowSteps,
            "A low-mood or low-energy day before" to ::lowMoodBefore,
            "The days around the start of a period" to ::nearPeriod,
        )
        val out = mutableListOf<HeadacheFactor>()
        for ((label, f) in checks) {
            val h = hDays.mapNotNull { f(it) }
            val other = days.filter { it !in hDays }.mapNotNull { f(it) }
            if (h.size < 3 || other.size < 7) continue
            val hRate = h.count { it } * 100 / h.size
            val oRate = other.count { it } * 100 / other.size
            if (h.count { it } >= 2 && hRate >= 25 && hRate >= oRate * 1.5) out += HeadacheFactor(label, hRate, oRate)
        }
        return out.sortedByDescending { it.withRate - it.baseRate }
    }

    // ── Medicines ────────────────────────────────────────────────────────────
    data class Medicine(val id: String, val name: String, val times: List<Int>)   // minutes after midnight
    data class Taken(val medId: String, val date: String, val minute: Int)

    fun parseMeds(raw: String?): List<Medicine> = runCatching {
        val a = JSONArray(raw ?: return emptyList())
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); val t = o.getJSONArray("t")
            Medicine(o.getString("id"), o.getString("n"), (0 until t.length()).map { t.getInt(it) })
        }
    }.getOrDefault(emptyList())

    private fun serializeMeds(list: List<Medicine>) = JSONArray().apply {
        list.forEach { m -> put(JSONObject().put("id", m.id).put("n", m.name).put("t", JSONArray(m.times))) }
    }.toString()

    fun parseTaken(raw: String?): List<Taken> = (raw ?: "").split("|").mapNotNull {
        val p = it.split("~"); if (p.size != 3) null else p[2].toIntOrNull()?.let { m -> Taken(p[0], p[1], m) }
    }

    private fun serializeTaken(list: List<Taken>) = list.takeLast(500).joinToString("|") { "${it.medId}~${it.date}~${it.minute}" }

    fun saveMedicine(ctx: Context, m: Medicine) {
        val clean = m.copy(name = m.name.trim().take(60), times = m.times.distinct().sorted().take(6))
        if (clean.name.isEmpty() || clean.times.isEmpty()) return
        _meds.value.firstOrNull { it.id == clean.id }?.let { MedAlarm.cancelAll(ctx, it) }
        val list = _meds.value.filter { it.id != clean.id } + clean
        _meds.value = list.take(12)
        prefs(ctx).edit().putString("meds", LocalCrypto.sealString(serializeMeds(_meds.value))).apply()
        MedAlarm.armAll(ctx, clean)
    }

    fun deleteMedicine(ctx: Context, id: String) {
        _meds.value.firstOrNull { it.id == id }?.let { MedAlarm.cancelAll(ctx, it) }
        _meds.value = _meds.value.filter { it.id != id }
        _taken.value = _taken.value.filter { it.medId != id }
        prefs(ctx).edit().putString("meds", LocalCrypto.sealString(serializeMeds(_meds.value))).putString("taken", LocalCrypto.sealString(serializeTaken(_taken.value))).apply()
    }

    fun markTaken(ctx: Context, medId: String, now: LocalDateTime = LocalDateTime.now()) {
        val t = Taken(medId, now.toLocalDate().toString(), now.hour * 60 + now.minute)
        _taken.value = _taken.value + t
        prefs(ctx).edit().putString("taken", LocalCrypto.sealString(serializeTaken(_taken.value))).apply()
    }

    /** Takes back the last dose of [medId] marked taken on [date] (in the app or from the reminder's Taken button). */
    fun undoTaken(ctx: Context, medId: String, date: String = LocalDateTime.now().toLocalDate().toString()) {
        val next = withoutLastTaken(_taken.value, medId, date)
        if (next.size == _taken.value.size) return
        _taken.value = next
        prefs(ctx).edit().putString("taken", LocalCrypto.sealString(serializeTaken(_taken.value))).apply()
    }

    /** [list] without the latest dose of [medId] on [date] (by time of day, then the order it was logged). */
    fun withoutLastTaken(list: List<Taken>, medId: String, date: String): List<Taken> {
        val i = list.indices.filter { list[it].medId == medId && list[it].date == date }.maxWithOrNull(compareBy({ list[it].minute }, { it })) ?: return list
        return list.filterIndexed { j, _ -> j != i }
    }

    /** How many times this medicine was marked taken today. */
    fun takenToday(medId: String, today: String) = _taken.value.count { it.medId == medId && it.date == today }

    /**
     * When they actually take it, learned: for a reminder time, the median of the taken times within 3 hours of it
     * over the last 21 days. Suggested only when it's 20+ minutes off and seen on 5+ days.
     */
    fun learnedTime(m: Medicine, reminder: Int, taken: List<Taken>, today: String): Int? {
        val from = shiftDate(today, -21)
        val near = taken.filter { it.medId == m.id && it.date >= from && abs(it.minute - reminder) <= 180 }
            .groupBy { it.date }.map { (_, v) -> v.minByOrNull { abs(it.minute - reminder) }!!.minute }.sorted()
        if (near.size < 5) return null
        val med = near[near.size / 2]
        val rounded = (med + 2) / 5 * 5
        return if (abs(rounded - reminder) >= 20) rounded else null
    }

    fun timeText(minute: Int): String {
        val h = minute / 60 % 24; val m = minute % 60
        val h12 = if (h % 12 == 0) 12 else h % 12
        return "%d:%02d %s".format(java.util.Locale.US, h12, m, if (h < 12) "AM" else "PM")
    }

    // ── Sitting breaks (pure) ────────────────────────────────────────────────
    const val SIT_WINDOW_MIN = 90
    const val SIT_MAX_STEPS = 150
    const val SIT_MAX_PER_DAY = 4

    /** Whether to suggest a break now, from step-counter samples (time, counter) over the last [SIT_WINDOW_MIN]. */
    fun shouldBreak(samples: List<Pair<Long, Long>>, now: Long, hour: Int, lastSent: Long, sentToday: Int, vehicleUntil: Long): Boolean {
        if (hour < 9 || hour >= 19) return false
        if (sentToday >= SIT_MAX_PER_DAY || now - lastSent < 2 * 3_600_000L) return false
        if (vehicleUntil > now - 20 * 60_000L) return false
        val from = now - SIT_WINDOW_MIN * 60_000L
        val oldest = samples.filter { it.first <= from + 10 * 60_000L && it.first >= from - 30 * 60_000L }.minByOrNull { it.first } ?: return false
        val newest = samples.maxByOrNull { it.first } ?: return false
        if (now - newest.first > 10 * 60_000L || newest.second < oldest.second) return false
        return newest.second - oldest.second < SIT_MAX_STEPS
    }

    internal fun noteVehicle(ctx: Context, events: List<TransitionEvent>) {
        val p = prefs(ctx)
        events.filter { it.kind == DetectedKind.DRIVING }.maxByOrNull { it.atMs }?.let { e ->
            p.edit().putLong("vehicle_until", if (e.enter) Long.MAX_VALUE / 2 else e.atMs).apply()
        }
    }

    internal suspend fun sitCheck(ctx: Context) {
        val p = prefs(ctx)
        if (!p.getBoolean("sit", false)) return
        val now = System.currentTimeMillis()
        val counter = readStepSensorOnce(ctx, 4_000L) ?: return
        val samples = p.getString("sit_samples", "").orEmpty().split("|").mapNotNull {
            val a = it.split(","); if (a.size == 2) a[0].toLongOrNull()?.let { t -> a[1].toLongOrNull()?.let { c -> t to c } } else null
        }.filter { now - it.first < 3 * 3_600_000L } + (now to counter)
        p.edit().putString("sit_samples", samples.takeLast(20).joinToString("|") { "${it.first},${it.second}" }).apply()
        val today = LocalDate.now().toString()
        val sentToday = if (p.getString("sit_day", null) == today) p.getInt("sit_count", 0) else 0
        val hour = LocalDateTime.now().hour
        if (WalkLive.isRecording) return
        if (!shouldBreak(samples, now, hour, p.getLong("sit_last", 0L), sentToday, p.getLong("vehicle_until", 0L))) return
        val faith = runCatching { ctx.holyDataStore.data.first().contentMode().isFaith }.getOrDefault(true)
        post(ctx, 1601, "Time to stand up for a minute",
            if (faith) "You've been still a while. A 2-minute walk or stretch helps your back and heart. Maybe pray as you go."
            else "You've been still a while. A 2-minute walk or stretch helps your back and heart.", "walk_session")
        p.edit().putLong("sit_last", now).putString("sit_day", today).putInt("sit_count", sentToday + 1).apply()
    }

    // ── Wind-down ────────────────────────────────────────────────────────────
    /** 45 minutes before their usual bedtime (from their watch, else from when their night in the app starts). */
    fun windDownMinute(watchBedMinute: Int?, firstNight: Int?): Int {
        val bed = watchBedMinute ?: firstNight?.plus(30) ?: (22 * 60 + 30)
        return (bed - 45).coerceIn(20 * 60, 23 * 60 + 30)
    }

    // ── Water on walks ───────────────────────────────────────────────────────
    /** During a walk: a reminder at 30 and 60 active minutes. Returns the minute mark to remind at, or null. */
    fun waterMark(activeSec: Int, alreadySent: Set<Int>): Int? =
        listOf(30, 60).firstOrNull { activeSec >= it * 60 && it !in alreadySent }

    fun walkWater(ctx: Context, minuteMark: Int) {
        if (!prefs(ctx).getBoolean("water", true)) return
        post(ctx, 1603, "Time for a sip of water 💧",
            if (minuteMark >= 60) "An hour in. Drink a little now, and more if it's warm." else "Half an hour in. A few sips now keeps you going.", null)
    }

    // ── Scheduling ───────────────────────────────────────────────────────────
    private const val WORK_SIT = "hh_sit"
    private const val WORK_WIND = "hh_wind"

    fun schedule(ctx: Context, now: LocalDateTime = LocalDateTime.now()) {
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull() ?: return
        val p = prefs(ctx)
        if (p.getBoolean("sit", false)) {
            wm.enqueueUniquePeriodicWork(WORK_SIT, ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<HealthHelperWorker>(30, TimeUnit.MINUTES).setInputData(Data.Builder().putString("kind", "sit").build()).build())
        } else wm.cancelUniqueWork(WORK_SIT)
        if (p.getBoolean("wind", false)) {
            Habits.init(ctx)
            val watchBed = runCatching {
                com.holysteps.app.health.HealthSync.ui.value.snapshot?.sleep?.startMs?.let {
                    val t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(it), ZoneId.systemDefault())
                    (t.hour * 60 + t.minute).let { m -> if (m < 5 * 60) m + 1440 else m }
                }
            }.getOrNull()?.let { if (it in (20 * 60)..(26 * 60)) it.coerceAtMost(24 * 60 + 15) else null }
            val minute = windDownMinute(watchBed, Habits.firstNightMinute(Habits.uses.value, System.currentTimeMillis()))
            JobAlarm.set(ctx, WORK_WIND, ReminderClock.nextDailyMs(now, minute, java.time.Duration.ofMinutes(1)))
        } else JobAlarm.cancel(ctx, WORK_WIND)
    }

    internal suspend fun windFire(ctx: Context) {
        val p = prefs(ctx)
        val today = LocalDate.now().toString()
        if (!p.getBoolean("wind", false) || p.getString("wind_day", null) == today) return
        val faith = runCatching { ctx.holyDataStore.data.first().contentMode().isFaith }.getOrDefault(true)
        post(ctx, 1602, "Time to start winding down 🌙",
            if (faith) "Screens down soon. A night prayer or a sleep story helps you get to bed on time." else "Screens down soon. A wind-down or a sleep story helps you get to bed on time.", "sleep")
        p.edit().putString("wind_day", today).apply()
    }

    internal fun post(ctx: Context, id: Int, title: String, body: String, route: String?, actions: List<Pair<String, PendingIntent>> = emptyList()) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) ctx.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, com.holysteps.app.i18n.tr("Wellness helper"), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = com.holysteps.app.i18n.tr("Medicine, sitting, wind-down and water reminders you turned on") })
        val b = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(com.holysteps.app.i18n.tr(title)).setContentText(com.holysteps.app.i18n.tr(body))
            .setStyle(NotificationCompat.BigTextStyle().bigText(com.holysteps.app.i18n.tr(body)))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setAutoCancel(true)
        if (route != null) b.setContentIntent(PendingIntent.getActivity(ctx, id,
            Intent(ctx, MainActivity::class.java).setAction(Intent.ACTION_VIEW).putExtra("open_route", route)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        actions.forEach { (label, pi) -> b.addAction(0, com.holysteps.app.i18n.tr(label), pi) }
        try { com.holysteps.app.data.TeenNotify.post(ctx, id, b.build(), com.holysteps.app.data.TeenProfile.NoteKind.REMINDER) } catch (_: SecurityException) { }
    }
}

class HealthHelperWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        HealthHelper.init(applicationContext)
        when (inputData.getString("kind")) {
            "sit" -> runCatching { HealthHelper.sitCheck(applicationContext) }
            "wind" -> {
                runCatching { HealthHelper.windFire(applicationContext) }
                HealthHelper.schedule(applicationContext, LocalDateTime.now().plusMinutes(2))
            }
        }
        return Result.success()
    }
}

/** One exact daily alarm per medicine time; each firing re-arms the next day. Names never leave the phone. */
internal object MedAlarm {
    const val ACTION_FIRE = "com.holysteps.app.alarm.MED"
    const val ACTION_TAKEN = "com.holysteps.app.alarm.MED_TAKEN"

    /** The request code older versions used: two times within about 45 minutes shared one alarm. Only for cancelling those. */
    private fun oldCode(m: HealthHelper.Medicine, minute: Int) = 40_000 + (m.id.hashCode() and 0x7ff) * 32 + (minute / 45)

    /** Each dose time has its own address (holysteps://med/<id>/<minute>), so no two share an alarm. */
    private fun pending(ctx: Context, m: HealthHelper.Medicine, minute: Int): PendingIntent =
        PendingIntent.getBroadcast(ctx, 0,
            Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE)
                .setData(android.net.Uri.parse(ReminderIds.alarmUri("med", m.id, minute))).putExtra("med", m.id).putExtra("min", minute),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)

    /** Exact when allowed (else within 10 minutes): a medicine reminder an hour late is no use. */
    fun arm(ctx: Context, m: HealthHelper.Medicine, minute: Int) {
        val at = nextTriggerMillis(System.currentTimeMillis(), minute / 60, minute % 60)
        WomenAlarms.set(ctx, at, pending(ctx, m, minute))
    }

    fun armAll(ctx: Context, m: HealthHelper.Medicine) = m.times.forEach { arm(ctx, m, it) }

    fun cancelAll(ctx: Context, m: HealthHelper.Medicine) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        m.times.forEach {
            runCatching { am.cancel(pending(ctx, m, it)) }
            PendingIntent.getBroadcast(ctx, oldCode(m, it), Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_FIRE),
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)?.let { pi -> runCatching { am.cancel(pi) } }
        }
    }

    fun rearm(ctx: Context) { HealthHelper.init(ctx); HealthHelper.meds.value.forEach { armAll(ctx, it) } }

    fun fire(ctx: Context, medId: String, minute: Int) {
        HealthHelper.init(ctx)
        val m = HealthHelper.meds.value.firstOrNull { it.id == medId } ?: return
        // The next one is armed first, so a failure while posting never costs it.
        if (minute in m.times) arm(ctx, m, minute) else return
        val taken = PendingIntent.getBroadcast(ctx, 0,
            Intent(ctx, ReminderReceiver::class.java).setAction(ACTION_TAKEN)
                .setData(android.net.Uri.parse(ReminderIds.alarmUri("med-taken", m.id))).putExtra("med", m.id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // The name stays off the lock screen (private visibility) and out of everything else.
        HealthHelper.post(ctx, ReminderIds.medicine(m.id), "Time for ${m.name} 💊", "Tap Taken once you've had it.", "health_helper",
            listOf("Taken" to taken))
    }

    fun taken(ctx: Context, medId: String) {
        HealthHelper.init(ctx)
        HealthHelper.markTaken(ctx, medId)
        NotificationManagerCompat.from(ctx).cancel(ReminderIds.medicine(medId))
    }
}

/** The health helper's view of today, from the app's state and (if connected) the watch. */
object HealthToday {
    private fun snap() = runCatching { com.holysteps.app.health.HealthSync.ui.value.snapshot }.getOrNull()

    fun easy(s: AppState, today: String = todayString()): HealthHelper.Easy? {
        if (!HealthHelper.settings.value.takeEasy) return null
        val w = snap()
        return HealthHelper.takeItEasy(today, s.stepHistory, s.checkIns, w?.sleepByDay.orEmpty(), w?.restingHrByDay.orEmpty(), w?.restingHrBaseline)
    }

    fun tracksCycle(s: AppState) = s.user.gender == UserGender.FEMALE && s.user.lifeStage == LifeStage.CYCLING && s.periodStarts.isNotEmpty()

    /** Today's tune for [day] of [p]: the cycle and how the last days went, then the age and pregnancy limits. */
    fun tune(p: Program, s: AppState, day: Int = 1): Pair<Programs.Tune, String?> = Programs.safeTune(
        Programs.tuneFor(p.kind, tracksCycle(s), s.cyclePhase, CareSignals.isPremenstrual(s.currentCycleDay, s.user.cycleLength), easy(s) != null),
        p, day, s.age(), s.pregnancyWeekOrNull())

    fun mood(s: AppState, today: String = todayString()): HealthHelper.MoodLevel =
        if (!HealthHelper.settings.value.moodWatch) HealthHelper.MoodLevel.NONE else HealthHelper.moodLevel(s.checkIns, today)

    /** Days with a walk that started before noon, and days with any steps recorded. */
    private fun walkDays(s: AppState): Pair<Set<String>, Set<String>> {
        val zone = ZoneId.systemDefault()
        val morning = s.walkRecords.mapNotNull { r ->
            val t = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(r.startMs), zone)
            if (t.hour < 12 && r.activeSec >= 10 * 60) t.toLocalDate().toString() else null
        }.toSet()
        return morning to s.stepHistory.filterValues { it > 0 }.keys
    }

    fun patterns(s: AppState): List<TrendInsight> {
        val dates = s.checkIns.map { it.date }
        val signals = buildDaySignals(dates, s.activeDays, s.stepHistory, s.user.stepGoal, s.coachLog, s.sanctuaryLog)
            .mapValues { (d, v) -> if (d in s.programDates) v.copy(workedOut = true) else v }
        val (morning, any) = walkDays(s)
        return (computeTrendInsights(s.checkIns, signals, faith = s.user.contentMode.isFaith) +
            HealthHelper.extraPatterns(s.checkIns, morning, any, s.programDates)).sortedByDescending { abs(it.delta) }
    }

    fun headaches(s: AppState): List<HealthHelper.HeadacheFactor> =
        HealthHelper.headacheFactors(s.headaches, s.checkIns, s.stepHistory, snap()?.sleepByDay.orEmpty(), s.periodStarts, todayString())
}
