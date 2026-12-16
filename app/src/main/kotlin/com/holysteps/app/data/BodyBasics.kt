package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.roundToInt

// ════════════════════════════════════════════════════════════════════════════
// Body basics: the everyday things big single-purpose apps track, in one place
// and joined up with the rest of HolySteps (About you reads all of it).
//
//   • Food & water — glasses of water, protein servings, and each meal as a quick
//     "how good / how full" tap (no calorie database: fast, offline, private).
//   • Strength log — sets, reps and weight per exercise, personal bests, and the
//     next target (double progression: reach the top of the rep range, then add weight).
//   • Readiness — one morning word (no number shown) from sleep, resting heart rate, yesterday's load,
//     last night's drinks and today's check-in, with the reasons and what to do.
//   • Know your numbers — weight, waist, blood pressure, resting heart rate,
//     cholesterol, blood sugar, A1C, each with its usual range, plus age-based
//     check-up reminders from US Preventive Services Task Force guidance.
//   • Habits — drinks, late caffeine, late screens, smoking or vaping.
//   • Mind tracks — short 7-day tracks (work pressure, anger, becoming a dad, purpose).
//
// Everything is kept on the phone, encrypted with the device key (LocalCrypto),
// like Health helper. None of it diagnoses anything.
// ════════════════════════════════════════════════════════════════════════════

object BodyBasics {

    // ── Records ──────────────────────────────────────────────────────────────
    enum class MealKind(val label: String) { BREAKFAST("Breakfast"), LUNCH("Lunch"), DINNER("Dinner"), SNACK("Snack") }

    /** quality: 1 mostly processed, 2 mixed, 3 mostly whole food. full: 1 still hungry, 2 just right, 3 too full. */
    data class Meal(val atMs: Long, val kind: MealKind, val quality: Int, val full: Int)

    data class FoodDay(val date: String, val water: Int = 0, val protein: Int = 0, val meals: List<Meal> = emptyList())

    data class HabitDay(
        val date: String,
        val drinks: Int = 0,             // alcoholic drinks
        val lateCaffeine: Boolean = false, // caffeine after 2 pm
        val lateScreens: Boolean = false,  // screens in the last hour before bed
        val smoked: Boolean = false,       // smoked or vaped
    )

    data class LiftSet(val reps: Int, val lb: Double)
    data class Lift(val atMs: Long, val date: String, val exercise: String, val sets: List<LiftSet>)

    enum class NumberKind(val label: String, val unit: String) {
        WEIGHT("Weight", "lb"), WAIST("Waist", "in"), BP("Blood pressure", "mmHg"), RHR("Resting heart rate", "bpm"),
        CHOL_TOTAL("Total cholesterol", "mg/dL"), LDL("LDL cholesterol", "mg/dL"), HDL("HDL cholesterol", "mg/dL"),
        GLUCOSE("Fasting blood sugar", "mg/dL"), A1C("A1C", "%"),
    }

    /** value2 is the lower blood pressure number (diastolic); null for everything else. */
    data class Reading(val date: String, val kind: NumberKind, val value: Double, val value2: Double? = null)

    // ── State ────────────────────────────────────────────────────────────────
    private const val PREFS = "body_basics"
    private val _food = MutableStateFlow<Map<String, FoodDay>>(emptyMap())
    val food: StateFlow<Map<String, FoodDay>> = _food.asStateFlow()
    private val _habits = MutableStateFlow<Map<String, HabitDay>>(emptyMap())
    val habits: StateFlow<Map<String, HabitDay>> = _habits.asStateFlow()
    private val _lifts = MutableStateFlow<List<Lift>>(emptyList())
    val lifts: StateFlow<List<Lift>> = _lifts.asStateFlow()
    private val _numbers = MutableStateFlow<List<Reading>>(emptyList())
    val numbers: StateFlow<List<Reading>> = _numbers.asStateFlow()
    /** track id -> days done (1..7). */
    private val _tracks = MutableStateFlow<Map<String, Set<Int>>>(emptyMap())
    val tracks: StateFlow<Map<String, Set<Int>>> = _tracks.asStateFlow()
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        if (loaded) return
        val p = prefs(ctx)
        fun arr(key: String) = runCatching { JSONArray(LocalCrypto.openString(p.getString(key, null)) ?: "[]") }.getOrElse { JSONArray() }
        _food.value = arr("food").objects().mapNotNull { o -> runCatching {
            FoodDay(o.getString("d"), o.optInt("w"), o.optInt("p"), o.optJSONArray("m").objects().map { m ->
                Meal(m.getLong("t"), MealKind.valueOf(m.getString("k")), m.optInt("q", 2), m.optInt("f", 2)) })
        }.getOrNull() }.associateBy { it.date }
        _habits.value = arr("habits").objects().mapNotNull { o -> runCatching {
            HabitDay(o.getString("d"), o.optInt("a"), o.optBoolean("c"), o.optBoolean("s"), o.optBoolean("k"))
        }.getOrNull() }.associateBy { it.date }
        _lifts.value = arr("lifts").objects().mapNotNull { o -> runCatching {
            Lift(o.getLong("t"), o.getString("d"), o.getString("e"), o.optJSONArray("s").objects().map { s -> LiftSet(s.getInt("r"), s.getDouble("w")) })
        }.getOrNull() }
        _numbers.value = arr("numbers").objects().mapNotNull { o -> runCatching {
            Reading(o.getString("d"), NumberKind.valueOf(o.getString("k")), o.getDouble("v"), if (o.has("v2")) o.getDouble("v2") else null)
        }.getOrNull() }
        _tracks.value = runCatching {
            val o = JSONObject(LocalCrypto.openString(p.getString("tracks", null)) ?: "{}")
            o.keys().asSequence().associateWith { k -> o.getJSONArray(k).let { a -> (0 until a.length()).map { a.getInt(it) }.toSet() } }
        }.getOrElse { emptyMap() }
        loaded = true
        // One blood pressure store: readings older versions kept here move to BloodPressure (averaged by sitting and
        // by week there). Moved first, then taken off this list, so a crash in between only leaves a duplicate that
        // the next start skips.
        val oldBp = _numbers.value.filter { it.kind == NumberKind.BP }
        if (oldBp.isNotEmpty()) runCatching {
            BloodPressure.importLegacy(ctx, oldBp.map { Triple(it.date, it.value.roundToInt(), (it.value2 ?: 0.0).roundToInt()) })
            _numbers.value = _numbers.value - oldBp.toSet()
            save(ctx)
        }
    }

    private fun save(ctx: Context) {
        val food = JSONArray(); _food.value.values.forEach { f ->
            food.put(JSONObject().put("d", f.date).put("w", f.water).put("p", f.protein).put("m", JSONArray().apply {
                f.meals.forEach { put(JSONObject().put("t", it.atMs).put("k", it.kind.name).put("q", it.quality).put("f", it.full)) } }))
        }
        val habits = JSONArray(); _habits.value.values.forEach { h ->
            habits.put(JSONObject().put("d", h.date).put("a", h.drinks).put("c", h.lateCaffeine).put("s", h.lateScreens).put("k", h.smoked))
        }
        val lifts = JSONArray(); _lifts.value.forEach { l ->
            lifts.put(JSONObject().put("t", l.atMs).put("d", l.date).put("e", l.exercise).put("s", JSONArray().apply {
                l.sets.forEach { put(JSONObject().put("r", it.reps).put("w", it.lb)) } }))
        }
        val numbers = JSONArray(); _numbers.value.forEach { r ->
            numbers.put(JSONObject().put("d", r.date).put("k", r.kind.name).put("v", r.value).apply { r.value2?.let { put("v2", it) } })
        }
        val tracks = JSONObject(); _tracks.value.forEach { (k, v) -> tracks.put(k, JSONArray(v.sorted())) }
        prefs(ctx).edit()
            .putString("food", LocalCrypto.sealString(food.toString()))
            .putString("habits", LocalCrypto.sealString(habits.toString()))
            .putString("lifts", LocalCrypto.sealString(lifts.toString()))
            .putString("numbers", LocalCrypto.sealString(numbers.toString()))
            .putString("tracks", LocalCrypto.sealString(tracks.toString()))
            .apply()
    }

    /** Clears everything kept here (part of Health helper → Clear). */
    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _food.value = emptyMap(); _habits.value = emptyMap(); _lifts.value = emptyList(); _numbers.value = emptyList(); _tracks.value = emptyMap()
    }

    // ── Changes ──────────────────────────────────────────────────────────────
    private fun today() = todayString()
    private fun foodToday() = _food.value[today()] ?: FoodDay(today())
    private fun putFood(ctx: Context, f: FoodDay) { _food.value = _food.value + (f.date to f); save(ctx) }

    fun addWater(ctx: Context, delta: Int) = foodToday().let { putFood(ctx, it.copy(water = (it.water + delta).coerceIn(0, 30))) }
    fun addProtein(ctx: Context, delta: Int) = foodToday().let { putFood(ctx, it.copy(protein = (it.protein + delta).coerceIn(0, 15))) }
    fun addMeal(ctx: Context, kind: MealKind, quality: Int, full: Int) =
        foodToday().let { putFood(ctx, it.copy(meals = it.meals + Meal(System.currentTimeMillis(), kind, quality.coerceIn(1, 3), full.coerceIn(1, 3)))) }
    fun removeMeal(ctx: Context, atMs: Long) = foodToday().let { putFood(ctx, it.copy(meals = it.meals.filterNot { m -> m.atMs == atMs })) }

    fun setHabits(ctx: Context, h: HabitDay) { _habits.value = _habits.value + (h.date to h); save(ctx) }
    fun habitsToday(): HabitDay = _habits.value[today()] ?: HabitDay(today())

    fun addLift(ctx: Context, exercise: String, sets: List<LiftSet>) {
        if (exercise.isBlank() || sets.isEmpty()) return
        _lifts.value = _lifts.value + Lift(System.currentTimeMillis(), today(), exercise.trim(), sets); save(ctx)
    }
    fun removeLift(ctx: Context, atMs: Long) { _lifts.value = _lifts.value.filterNot { it.atMs == atMs }; save(ctx) }

    /** Blood pressure goes to the one blood pressure store ([BloodPressure]); every other number is kept here. */
    fun addReading(ctx: Context, r: Reading) {
        if (r.kind == NumberKind.BP) {
            BloodPressure.add(ctx, BloodPressure.Reading(BloodPressure.timeForDay(r.date), r.value.roundToInt(), (r.value2 ?: 0.0).roundToInt()))
            return
        }
        _numbers.value = _numbers.value + r; save(ctx)
    }
    fun removeReading(ctx: Context, r: Reading) { _numbers.value = _numbers.value - r; save(ctx) }

    fun markTrackDay(ctx: Context, trackId: String, day: Int) {
        _tracks.value = _tracks.value + (trackId to ((_tracks.value[trackId] ?: emptySet()) + day)); save(ctx)
    }
    /** Un-marks a track day marked done by mistake. */
    fun unmarkTrackDay(ctx: Context, trackId: String, day: Int) {
        _tracks.value = _tracks.value + (trackId to ((_tracks.value[trackId] ?: emptySet()) - day)); save(ctx)
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }
}

// ════════════════════════════════════════════════════════════════════════════
// Pure logic (no Android), unit-tested.
// ════════════════════════════════════════════════════════════════════════════

/**
 * The ONE morning readiness engine. Both the Insights "Readiness today" card and the men's daily mode (MensReadiness,
 * the Men "Today" ring and the daily coach) read this, so they can never disagree. Inputs: sleep (ring or watch, else
 * this phone's own estimate, marked "estimated", else the check-in rating), resting heart rate and HRV against the
 * person's own usual, yesterday's load against their usual steps (or step goal), last night's drinks, and today's energy.
 */
object Readiness {
    data class Input(
        val sleepMin: Int?,            // last night, from a ring or watch (or this phone, see sleepEstimated)
        val sleepRated: String?,       // "poor" | "okay" | "great", from today's check-in
        val rhrToday: Int?,
        val rhrBaseline: Int?,         // their usual, the median of the last weeks
        val stepsYesterday: Int?,
        val stepGoal: Int,
        val workedOutYesterday: Boolean,
        val liftSetsYesterday: Int,
        val drinksLastNight: Int,
        val energyToday: Int?,         // 1..5 from today's check-in
        val hrv: Int? = null,
        val hrvBaseline: Int? = null,
        /** Their usual daily steps (7-day average); when known, "a big day" is judged against it rather than the goal. */
        val stepsUsual: Int? = null,
        /** [sleepMin] is this phone's own estimate (no ring or watch): said so in the reasons. */
        val sleepEstimated: Boolean = false,
    )

    /**
     * [score] only picks one of the four bands (and the men's mode) and is never shown, sent or stored: readiness is a
     * word, never a number (patent guardrail P4, audit report 11 §3.1). This engine reads no heart-rate effort (TRIMP)
     * score, sets no sleep need or time-in-bed target, and doesn't use the cycle.
     */
    data class Result(val score: Int, val label: String, val advice: String, val reasons: List<String>)

    fun score(i: Input): Result? {
        val reasons = ArrayList<String>()
        var s = 70.0
        var known = 0
        if (i.sleepMin != null && i.sleepMin in 60..960) {
            known++
            val h = i.sleepMin / 60.0
            s += when { h >= 7.5 -> 15.0; h >= 6.5 -> 5.0; h >= 5.5 -> -10.0; else -> -25.0 }
            reasons += (if (i.sleepEstimated) "You slept about ${i.sleepMin / 60}h ${i.sleepMin % 60}m (estimated by your phone)" else "You slept ${i.sleepMin / 60}h ${i.sleepMin % 60}m") +
                when { h >= 7.5 -> ", a full night."; h >= 6.5 -> "."; else -> ", less than you need." }
        } else if (i.sleepRated != null && i.sleepRated.isNotBlank()) {
            known++
            when (i.sleepRated) { "great" -> { s += 10; reasons += "You said you slept well." }; "poor" -> { s -= 20; reasons += "You said you slept poorly." }; else -> reasons += "You said you slept okay." }
        }
        if (i.rhrToday != null && i.rhrBaseline != null && i.rhrBaseline > 0) {
            known++
            val d = i.rhrToday - i.rhrBaseline
            when {
                d >= 6 -> { s -= 20; reasons += "Your resting heart rate is $d bpm above your normal, a sign your body is under strain." }
                d >= 3 -> { s -= 10; reasons += "Your resting heart rate is $d bpm above your normal." }
                d <= -2 -> { s += 5; reasons += "Your resting heart rate is below your normal: well recovered." }
            }
        }
        if (i.hrv != null && i.hrvBaseline != null && i.hrvBaseline > 0 && i.hrv > 0) {
            known++
            when {
                i.hrv <= i.hrvBaseline * 0.7 -> { s -= 20; reasons += "Your heart rate variability is well below your usual, a sign your body is under strain." }
                i.hrv <= i.hrvBaseline * 0.85 -> { s -= 10; reasons += "Your heart rate variability is below your usual." }
                i.hrv >= i.hrvBaseline -> { s += 5; reasons += "Your heart rate variability is at or above your usual." }
            }
        }
        val usual = i.stepsUsual?.takeIf { it > 0 } ?: i.stepGoal
        val big = (i.stepsYesterday != null && usual > 0 && i.stepsYesterday >= usual * 1.5) || (i.workedOutYesterday && i.liftSetsYesterday >= 12)
        val rest = i.stepsYesterday != null && usual > 0 && i.stepsYesterday < usual * 0.5 && !i.workedOutYesterday && i.liftSetsYesterday == 0
        if (i.stepsYesterday != null || i.workedOutYesterday || i.liftSetsYesterday > 0) {
            known++
            if (big) { s -= 10; reasons += "Yesterday was a big day for your body." }
            else if (rest) { s += 5; reasons += "Yesterday was a rest day." }
        }
        if (i.drinksLastNight >= 2) { s -= 10; reasons += "You had ${i.drinksLastNight} drinks last night, which lowers sleep quality." }
        else if (i.drinksLastNight == 1) s -= 3
        if (i.energyToday != null && i.energyToday in 1..5) {
            known++
            if (i.energyToday >= 4) { s += 5; reasons += "You said your energy is good." }
            else if (i.energyToday <= 2) { s -= 10; reasons += "You said your energy is low." }
        }
        if (known == 0) return null
        val score = s.roundToInt().coerceIn(0, 100)
        val (label, advice) = when {
            score >= 80 -> "Ready to push" to "A good day for your hardest workout or a longer walk."
            score >= 60 -> "Steady" to "A normal day: your usual workout is fine."
            score >= 40 -> "Go easy" to "Keep it light today: a walk or stretching, not a hard session, and an earlier night."
            else -> "Rest and recover" to "Your body needs rest. Take a gentle walk at most, drink water, and protect your sleep tonight."
        }
        return Result(score, label, advice, reasons)
    }

    /** The men's daily mode for a readiness result: the same four bands as the card's labels. No data: a normal day. */
    fun phaseFor(r: Result?): MensPhase = when {
        r == null -> MensPhase.BUILD
        r.score >= 80 -> MensPhase.PEAK
        r.score >= 60 -> MensPhase.BUILD
        r.score >= 40 -> MensPhase.REST
        else -> MensPhase.RESET
    }

    /**
     * Today's input from everything on the phone: the ring or watch (sleep, resting heart rate and HRV with their
     * baselines), this phone's sleep estimate when there's no wearable night, today's check-in, yesterday's steps,
     * workouts and lifts, and last night's drinks. [wear] is the latest ring or watch reading (none when nothing is connected).
     */
    fun gather(
        ctx: Context?, today: String, stepHistory: Map<String, Int>, stepGoal: Int, checkIn: DailyCheckIn?,
        sleepQualityToday: String = "", workedOutYesterday: Boolean = false,
        wear: com.holysteps.app.health.HealthSnapshot? = runCatching { com.holysteps.app.health.HealthSync.ui.value.snapshot }.getOrNull(),
    ): Input {
        val yday = SeasonDates.plusDays(today, -1)
        val watch = ctx?.let { runCatching { WholeYou.watchHistory(it) }.getOrNull() } ?: (emptyMap<String, Int>() to emptyMap())
        val (sleepHist, rhrHist) = watch
        val monthAgo = SeasonDates.plusDays(today, -28)
        val rhrBase = median(rhrHist.filterKeys { it < today && it >= monthAgo }.values) ?: wear?.restingHrBaseline
        val wearSleep = sleepHist[today] ?: wear?.sleepByDay?.get(today) ?: wear?.sleep?.minutes?.takeIf { wear.sleepByDay.isEmpty() }
        val phoneSleep = if (wearSleep == null) phoneSleepLastNight(today) else null
        val week = (2..8).mapNotNull { stepHistory[SeasonDates.plusDays(today, -it)] }.filter { it > 0 }
        return Input(
            sleepMin = wearSleep ?: phoneSleep,
            sleepRated = checkIn?.sleep?.takeIf { it.isNotBlank() } ?: sleepQualityToday.takeIf { it.isNotBlank() },
            rhrToday = rhrHist[today] ?: wear?.restingHr, rhrBaseline = rhrBase,
            stepsYesterday = stepHistory[yday]?.takeIf { it > 0 }, stepGoal = stepGoal,
            workedOutYesterday = workedOutYesterday,
            liftSetsYesterday = BodyBasics.lifts.value.filter { it.date == yday }.sumOf { it.sets.size },
            drinksLastNight = BodyBasics.habits.value[yday]?.drinks ?: 0,
            energyToday = checkIn?.energy?.takeIf { it in 1..5 },
            hrv = wear?.hrvMs, hrvBaseline = wear?.hrvBaseline,
            stepsUsual = week.takeIf { it.size >= 3 }?.average()?.toInt(),
            sleepEstimated = wearSleep == null && phoneSleep != null,
        )
    }

    /** Minutes of the phone's sleep estimate for the night that ended on [today], or null. */
    private fun phoneSleepLastNight(today: String): Int? = runCatching {
        PhoneSleep.nights.value.lastOrNull {
            java.time.Instant.ofEpochMilli(it.endMs).atZone(java.time.ZoneId.systemDefault()).toLocalDate().toString() == today
        }?.minutes?.takeIf { it in 60..960 }
    }.getOrNull()

    fun median(values: Collection<Int>): Int? = values.sorted().takeIf { it.isNotEmpty() }?.let { it[it.size / 2] }
}

/** Strength: personal bests and the next target. */
object Strength {
    val COMMON = listOf("Bench press", "Squat", "Deadlift", "Overhead press", "Barbell row", "Pull-up", "Push-up",
        "Dumbbell curl", "Lunge", "Leg press", "Lat pulldown", "Plank (seconds)")
    const val REP_LOW = 8
    const val REP_HIGH = 12

    /** Estimated one-rep max (Epley). Bodyweight moves (0 lb) use reps, so a best is still a best. */
    fun estMax(s: BodyBasics.LiftSet): Double = if (s.lb <= 0) s.reps.toDouble() else s.lb * (1 + s.reps / 30.0)

    fun best(history: List<BodyBasics.Lift>, exercise: String): Double? =
        history.filter { it.exercise.equals(exercise, true) }.flatMap { it.sets }.maxOfOrNull(::estMax)

    /** True when [lift] beat every earlier session of the same exercise. */
    fun isBest(history: List<BodyBasics.Lift>, lift: BodyBasics.Lift): Boolean {
        val before = history.filter { it.exercise.equals(lift.exercise, true) && it.atMs < lift.atMs }
        if (before.isEmpty()) return false
        val prev = before.flatMap { it.sets }.maxOfOrNull(::estMax) ?: return false
        return (lift.sets.maxOfOrNull(::estMax) ?: 0.0) > prev
    }

    /** Next session's target, from the last one: every set at the top of the range means add weight; else add reps. */
    fun nextTarget(history: List<BodyBasics.Lift>, exercise: String): String? {
        val last = history.filter { it.exercise.equals(exercise, true) }.maxByOrNull { it.atMs } ?: return null
        val top = last.sets.maxByOrNull { it.lb } ?: return null
        if (top.lb <= 0) return "Last time: ${last.sets.joinToString(", ") { "${it.reps}" }} reps. Next: try one more rep on each set."
        val step = if (Regex("curl|raise|press|fly", RegexOption.IGNORE_CASE).containsMatchIn(exercise) && !exercise.contains("leg", true) && !exercise.contains("bench", true)) 2.5 else 5.0
        val atWeight = last.sets.filter { it.lb == top.lb }
        return if (atWeight.all { it.reps >= REP_HIGH })
            "You hit $REP_HIGH reps on every set at ${fmtLb(top.lb)}. Next: ${fmtLb(top.lb + step)} for $REP_LOW reps."
        else "Next: stay at ${fmtLb(top.lb)} and add a rep, working up to $REP_HIGH on every set."
    }

    fun fmtLb(lb: Double) = if (lb % 1.0 == 0.0) "${lb.toInt()} lb" else "%.1f lb".format(Locale.US, lb)
}

/** Usual ranges for health numbers. Education, never a diagnosis. */
object Numbers {
    enum class Band { GOOD, WATCH, HIGH, URGENT }
    data class Verdict(val band: Band, val words: String)

    /**
     * [perinatal]: pregnant, or gave birth within the last year. Then blood pressure follows the pregnancy rules
     * (ACOG; AHA; CDC Hear Her): 160/110 or higher is severe and needs a call now, 140/90 or higher a call today,
     * because preeclampsia can start late in pregnancy and up to 6 weeks (rarely longer) after birth.
     */
    fun judge(kind: BodyBasics.NumberKind, v: Double, v2: Double? = null, male: Boolean = true, heightCm: Int = 0, perinatal: Boolean = false): Verdict? = when (kind) {
        BodyBasics.NumberKind.BP -> {
            val sys = v; val dia = v2 ?: 0.0
            when {
                perinatal && (sys >= 160 || dia >= 110) -> Verdict(Band.URGENT, "Very high for pregnancy or after birth. Call your doctor, midwife or labor and delivery now. Call your local emergency number if you also have a severe headache, vision changes, chest pain, trouble breathing, confusion or a seizure.")
                perinatal && (sys >= 140 || dia >= 90) -> Verdict(Band.HIGH, "High for pregnancy or after birth. Call your doctor or midwife today, and sooner if you have a headache, vision changes, belly pain or swelling of the face or hands.")
                sys > 180 || dia > 120 -> Verdict(Band.URGENT, "Very high. If you also have chest pain, shortness of breath, weakness or trouble speaking, call your local emergency number. Otherwise, wait a few minutes, check again, and call your doctor today.")
                sys >= 140 || dia >= 90 -> Verdict(Band.HIGH, "In the 140/90-or-higher reference range. See your doctor soon.")
                sys >= 130 || dia >= 80 -> Verdict(Band.HIGH, "In the 130/80-or-higher reference range. Worth talking to your doctor.")
                sys >= 120 -> Verdict(Band.WATCH, "In the 120–129 reference range. Walking, less salt and less alcohol help.")
                else -> Verdict(Band.GOOD, "Under 120/80.")
            }
        }
        BodyBasics.NumberKind.RHR -> when {
            v > 100 -> Verdict(Band.HIGH, "Above the usual range (60 to 100). Mention it to your doctor if it stays there.")
            v < 50 -> Verdict(Band.WATCH, "Low. Common in fit people; see a doctor if you feel dizzy or faint.")
            else -> Verdict(Band.GOOD, "In the usual range.")
        }
        BodyBasics.NumberKind.CHOL_TOTAL -> when { v >= 240 -> Verdict(Band.HIGH, "High."); v >= 200 -> Verdict(Band.WATCH, "Borderline high."); else -> Verdict(Band.GOOD, "Desirable.") }
        BodyBasics.NumberKind.LDL -> when {
            v >= 190 -> Verdict(Band.HIGH, "Very high. Talk to your doctor."); v >= 160 -> Verdict(Band.HIGH, "High.")
            v >= 130 -> Verdict(Band.WATCH, "Borderline high."); v >= 100 -> Verdict(Band.WATCH, "Near optimal."); else -> Verdict(Band.GOOD, "Optimal.")
        }
        BodyBasics.NumberKind.HDL -> when {
            v >= 60 -> Verdict(Band.GOOD, "Good: this is the protective kind.")
            v < (if (male) 40 else 50) -> Verdict(Band.WATCH, "Low. Exercise is one of the best ways to raise it.")
            else -> Verdict(Band.GOOD, "Fine.")
        }
        BodyBasics.NumberKind.GLUCOSE -> when { v >= 126 -> Verdict(Band.HIGH, "In the diabetes range. See your doctor."); v >= 100 -> Verdict(Band.WATCH, "In the prediabetes range. Walking after meals helps."); else -> Verdict(Band.GOOD, "Under 120/80.") }
        BodyBasics.NumberKind.A1C -> when { v >= 6.5 -> Verdict(Band.HIGH, "In the diabetes range. See your doctor."); v >= 5.7 -> Verdict(Band.WATCH, "In the prediabetes range."); else -> Verdict(Band.GOOD, "Under 120/80.") }
        BodyBasics.NumberKind.WAIST -> if (v > (if (male) 40 else 35)) Verdict(Band.WATCH, "Above ${if (male) 40 else 35} inches, which raises heart and diabetes risk.") else Verdict(Band.GOOD, "In a healthy range.")
        BodyBasics.NumberKind.WEIGHT -> bmi(v, heightCm)?.let { b ->
            val t = "%.1f".format(Locale.US, b)
            when { b >= 30 -> Verdict(Band.WATCH, "BMI $t (obesity range)."); b >= 25 -> Verdict(Band.WATCH, "BMI $t (overweight range)."); b < 18.5 -> Verdict(Band.WATCH, "BMI $t (underweight range)."); else -> Verdict(Band.GOOD, "BMI $t (healthy range).") }
        }
    }

    fun bmi(lb: Double, heightCm: Int): Double? = if (heightCm !in 100..230 || lb <= 0) null else (lb * 0.45359237) / ((heightCm / 100.0) * (heightCm / 100.0))

    // Which check-ups are due comes from MenCareRules (one table, with sources and a date), not a second list here.
}

/** Short 7-day mind tracks: a thought, one thing to do, one question to write about. */
object MindTracks {
    data class Day(val title: String, val read: String, val doThis: String, val write: String, val ref: String)
    data class Track(val id: String, val title: String, val blurb: String, val days: List<Day>, val forWomen: Boolean = false)

    val ALL = listOf(
        Track("work_pressure", "Pressure at work", "When work follows you home and won't let go.", listOf(
            Day("Name it", "Pressure gets heavier when it stays vague. Most of the weight comes from a few specific things, not \"everything.\"", "Write down the three things at work that are pressing on you most.", "Which of the three can you actually change this week?", "Matthew 11:28-30"),
            Day("Your sphere", "Some of it is yours to carry and some isn't. Carrying what isn't yours is where the exhaustion comes from.", "Take one thing off your list that belongs to someone else, and hand it back.", "What are you carrying that isn't yours?", "Philippians 4:6-7"),
            Day("One hard thing first", "Dread grows the longer a task waits. Doing it early takes the air out of it.", "Do your hardest task in the first hour tomorrow.", "How did the rest of the day feel after?", "Colossians 3:23"),
            Day("Clock out", "Your mind needs a clear end to the workday, or it never really stops.", "Pick a time to stop tonight. Close the laptop and silence work alerts.", "What did you do with the time you got back?", "Psalm 127:2"),
            Day("Talk to someone", "Men often hold pressure in until it comes out sideways, at home or in the body.", "Tell one person you trust how work is really going.", "What changed when you said it out loud?", "Galatians 6:2"),
            Day("Move it out", "Stress is a body thing as much as a mind thing. Movement burns it off.", "Take a 20-minute walk after work, before you walk in the door.", "How did you feel walking in after?", "1 Kings 19:5-8"),
            Day("Who you are", "Your job is what you do, not who you are. A bad week at work isn't a verdict on you.", "Write one sentence about who you are that has nothing to do with work.", "What would you want your kids or friends to say about you?", "Ephesians 2:10"),
        )),
        Track("anger", "Anger and patience", "For when your fuse is shorter than you want it to be.", listOf(
            Day("Anger is a signal", "Anger usually sits on top of something else: being tired, disrespected, afraid, or hurt.", "Next time you feel it rise, ask: what's under this?", "What was under your last flash of anger?", "Ephesians 4:26"),
            Day("Your early warnings", "Before you snap, your body tells you: jaw, shoulders, heat in the chest, a faster heartbeat.", "Notice where anger shows up first in your body today.", "Where did you feel it, and how early?", "James 1:19-20"),
            Day("The 90-second pause", "The first surge passes in about a minute and a half if you don't feed it.", "When it rises, step away and breathe slowly for 90 seconds before you answer.", "What happened when you paused?", "Proverbs 15:1"),
            Day("Tired and hungry", "A short fuse is often just low sleep, low food or too much caffeine.", "Eat a real lunch and get to bed 30 minutes earlier tonight.", "Was your patience different the next day?", "Psalm 4:4"),
            Day("Say it straight", "Swallowing anger doesn't work either. It comes out later, bigger.", "Tell someone calmly what bothered you, using \"I felt\" instead of \"you always.\"", "How did they respond?", "Proverbs 29:11"),
            Day("Repair", "Everyone loses it sometimes. What matters is coming back and making it right.", "Go back to someone you snapped at and own your part.", "What did repairing it cost you, and what did it give back?", "Matthew 5:23-24"),
            Day("Patience is a muscle", "You get more patient the same way you get stronger: small reps, every day.", "Pick one daily moment that tests you, and plan how you'll meet it.", "What's your plan, in one line?", "Galatians 5:22-23"),
        )),
        Track("new_dad", "Becoming a dad", "The first weeks and months, for you, not just the baby.", listOf(
            Day("It's a lot", "New dads get less sleep, less time and more worry, and are rarely asked how they are. About 1 in 10 get depressed after a birth.", "Tell your partner or a friend one honest thing about how you're doing.", "How are you, really?", "Isaiah 40:29-31"),
            Day("Your part", "Babies bond with whoever shows up: bathing, changing, rocking, holding them on your chest.", "Take one feed, bath or bedtime on your own today.", "What did you notice about your baby?", "Psalm 127:3"),
            Day("Care for her", "Her body is healing and her hormones are crashing. What she needs most is rest and to be asked.", "Ask her: what's one thing I can take off your plate today? Then do it.", "What did she ask for?", "Ephesians 5:25"),
            Day("Sleep in shifts", "Two exhausted parents are worse than one rested one. Taking turns protects you both.", "Agree a night shift plan so each of you gets one long stretch of sleep.", "Did it work? What would you change?", "Psalm 4:8"),
            Day("Stay connected", "Couples drift in the baby months without noticing. Ten minutes a day keeps you close.", "Spend ten minutes together tonight without phones or baby talk.", "What did you talk about?", "Ecclesiastes 4:9-10"),
            Day("Your body too", "Dads stop moving, eat whatever and sleep badly. Small habits keep you able to show up.", "Get a 15-minute walk in today, with the baby if you can.", "How did you feel after?", "1 Corinthians 6:19-20"),
            Day("The dad you want to be", "You're already writing the story your kids will tell about you.", "Write three words you want your kids to use about you one day.", "What's one thing you can do this week that fits those words?", "Proverbs 20:7"),
        )),
        Track("purpose", "Purpose", "For when you're going through the motions and want more.", listOf(
            Day("Running on empty", "Feeling flat isn't failure. It's often a sign you've drifted from what matters to you.", "Write down when you last felt fully alive. What were you doing?", "What made that moment different?", "Psalm 42:5"),
            Day("What you care about", "Purpose starts with what you already care about, not something you have to invent.", "List five things you care about deeply.", "Which one gets the least of your time right now?", "Matthew 6:21"),
            Day("Your strengths", "You're probably good at something you take for granted, because it comes easily.", "Ask two people what they come to you for.", "Did their answers surprise you?", "1 Peter 4:10"),
            Day("Serve someone", "Purpose shows up fastest when you use what you have for someone else.", "Do one useful thing for someone today, without being asked.", "How did it feel?", "Mark 10:45"),
            Day("Small and daily", "Purpose isn't one big decision. It's a daily direction you keep choosing.", "Pick one small daily action that moves you toward what you care about.", "What's your action?", "Zechariah 4:10"),
            Day("Cut one thing", "There's only so much room. Something has to go to make space.", "Drop or cut back one thing that drains you and gives nothing back.", "What did you cut?", "Hebrews 12:1"),
            Day("Your sentence", "A short sentence can steer a whole life.", "Finish this: I'm here to...", "Read it again. Does it sound like you?", "Jeremiah 29:11"),
        )),
        Track("mental_load", "Carrying everything", "When you're the one who remembers it all, and you're worn out.", listOf(
            Day("See the load", "A lot of what tires you is invisible: remembering, planning, noticing, reminding. It counts as work even when nobody sees it.", "Write down everything you kept track of today, for everyone. Don't leave anything out.", "What on the list surprised you?", "Luke 10:38-42"),
            Day("Not all yours", "Some of it landed on you because you were the one who noticed. That doesn't make it yours forever.", "Circle three things on your list that someone else could own completely.", "Who could take each one?", "Exodus 18:17-18"),
            Day("Hand one over", "Handing over means the whole job, including remembering it. If you still have to remind, you still carry it.", "Give one task away today, start to finish. Then don't check on it.", "What was hard about letting go?", "Galatians 6:2"),
            Day("Good enough", "Done differently than you would do it is still done. Perfect is what keeps the load on your back.", "Let one thing today be good enough, and leave it that way.", "What happened when you left it?", "Ecclesiastes 4:6"),
            Day("Ask plainly", "People close to you often can't see what you need. Hints don't work. Clear asks do.", "Ask for one specific thing today: what, and by when.", "How did they respond?", "Matthew 7:7"),
            Day("Rest without earning it", "Rest isn't a prize for finishing. The list never finishes, so you'd never get any.", "Take 20 minutes today for yourself with things still undone.", "What did the guilt say, and was it true?", "Mark 6:31"),
            Day("A lighter week", "You can't drop everything, but you can change what a normal week holds.", "Pick one thing to stop, one to share and one to keep. Tell someone your plan.", "What will next week look like?", "Matthew 11:28-30"),
        ), forWomen = true),
        Track("comparison", "Comparison and enough", "For when everyone else seems to be doing it better.", listOf(
            Day("Notice it", "Comparison is quick and quiet. You see a photo, a house, a body or a kid's report card, and you feel smaller.", "Count how many times you compare yourself today. Just count.", "When did it happen most?", "Galatians 6:4"),
            Day("Highlights only", "You're comparing your whole life to the best minutes of someone else's. Nobody posts the hard parts.", "Mute or unfollow three accounts that leave you feeling worse.", "How did your day feel without them?", "2 Corinthians 10:12"),
            Day("Your own lane", "Her life has costs you can't see, and yours has good in it that she doesn't have.", "Write five good things in your life you wouldn't trade.", "Which one do you overlook most?", "Psalm 16:5-6"),
            Day("The mirror", "Most women talk to themselves in a way they'd never talk to a friend.", "Catch one harsh thought about your body or looks today, and say what you'd say to a friend.", "What did you say instead?", "Psalm 139:13-14"),
            Day("Be glad for her", "Someone else doing well takes nothing from you. Being glad for her breaks comparison faster than anything.", "Tell one woman something you honestly admire about her.", "How did it feel to say it?", "Romans 12:15"),
            Day("Enough for today", "You'll never get to the end of 'more.' Enough is something you decide, not something you reach.", "Write down what enough looks like for you today, in one line.", "Did you reach it?", "Philippians 4:11-12"),
            Day("Who you are", "Your worth was settled before you did anything. It doesn't go up on good days or down on bad ones.", "Write three things that are true about you that have nothing to do with how you look or what you get done.", "Which one is hardest to believe?", "1 Samuel 16:7"),
        ), forWomen = true),
        Track("new_mom", "Becoming a mom", "The first weeks and months, for you, not just the baby.", listOf(
            Day("It's a lot", "Your body is healing, your sleep is broken and your whole life just changed. About 1 in 8 moms get depressed after a birth. If you feel low most days for two weeks, tell your doctor.", "Tell one person an honest sentence about how you're doing.", "How are you, really?", "Isaiah 40:11"),
            Day("You're learning", "Nobody knows how to do this at the start. You and your baby are learning each other, and it takes time.", "Write one thing you can do now that you couldn't do a week ago.", "What are you getting better at?", "James 1:5"),
            Day("Accept help", "When someone offers help, most new moms say they're fine. Help only works if you take it.", "Say yes to one offer today, or ask for one specific thing.", "What did you ask for?", "Exodus 17:12"),
            Day("Feed yourself too", "You can't pour from empty. Food, water and a shower are part of caring for your baby.", "Eat a real meal sitting down today, and keep water where you feed the baby.", "What helped you most today?", "1 Kings 19:5-8"),
            Day("Still you", "You became a mother, and you're also still the person you were. She needs a little room too.", "Do one small thing today that is only for you, even for ten minutes.", "What did you choose?", "Psalm 139:14"),
            Day("Other moms", "The loneliest part is thinking you're the only one finding it hard. You aren't.", "Send one message to another mom and tell her something true.", "What did she say back?", "Ecclesiastes 4:9-10"),
            Day("The mom you want to be", "Your child won't remember a clean house. They'll remember how it felt to be with you.", "Write three words you hope your child will use about you one day.", "What's one small thing that fits those words?", "Proverbs 31:25-28"),
        ), forWomen = true),
        Track("boundaries", "Saying no without guilt", "For when you say yes to everyone and have nothing left.", listOf(
            Day("Where your yes goes", "Every yes is paid for with time and energy you could have spent somewhere else.", "List everything you said yes to this week. Mark the ones you didn't want to.", "What did those yeses cost you?", "Proverbs 4:23"),
            Day("Why it's hard", "Saying no can feel unkind or selfish. Often it's a fear of letting people down or being thought less of.", "Finish this sentence three times: If I say no, I'm afraid that...", "Which fear is the loudest?", "Galatians 1:10"),
            Day("A small no", "You build this the way you build any strength: start light.", "Say no to one small thing today. No long reasons.", "How did the other person take it?", "Matthew 5:37"),
            Day("Buy time", "You don't have to answer on the spot. A pause protects you from a yes you'll regret.", "Next time you're asked, say: let me check and get back to you.", "What did you decide once you had time?", "Proverbs 19:2"),
            Day("Guilt isn't proof", "Feeling guilty doesn't mean you did wrong. It often just means you did something new.", "When guilt shows up after a no, write down what you actually did wrong, if anything.", "Was there anything on the list?", "Romans 8:1"),
            Day("Limits are human", "Nobody can be available to everyone all the time. The people who last are the ones who step away to rest.", "Block one hour this week that belongs to nobody else.", "What will you do with it?", "Luke 5:15-16"),
            Day("Your best yes", "A no to one thing is a yes to something that matters more.", "Write the three things you most want to say yes to this season.", "What needs a no so those can have a yes?", "Luke 10:41-42"),
        ), forWomen = true),
    )

    /** Men see the men's tracks, women the women's; anyone who hasn't said sees them all. */
    fun forGender(g: UserGender): List<Track> = when (g) {
        UserGender.MALE -> ALL.filter { !it.forWomen }
        UserGender.FEMALE -> ALL.filter { it.forWomen }
        else -> ALL
    }

    fun byId(id: String) = ALL.firstOrNull { it.id == id }
}
