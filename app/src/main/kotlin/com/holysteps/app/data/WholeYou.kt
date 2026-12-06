package com.holysteps.app.data

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import kotlin.math.abs

// ════════════════════════════════════════════════════════════════════════════
// Whole you: one daily table built from everything the person logs across the
// app (steps, walks, workouts, prayer or practice, calm sessions, journaling,
// check-ins, watch sleep and resting heart rate, cycle phase, headaches, body &
// energy pain and flares, medicines) and a set of tested questions that join
// those areas up: "what goes with my better days, my headaches, my flares, my
// sleep?" A one-topic app only sees one column; this sees them side by side.
//
// Accuracy rules: a finding needs at least 5 days on each side, a difference
// big enough to matter, and the same direction in the earlier and the later
// half of their history (so one odd week can't make it). It says how many days
// it rests on, never claims cause, and never diagnoses. Everything is computed
// on the phone.
// ════════════════════════════════════════════════════════════════════════════

object WholeYou {

    data class Row(
        val date: String,
        val steps: Int? = null,
        val morningWalk: Boolean = false,
        val workout: Boolean = false,
        val prayed: Boolean = false,
        val calm: Boolean = false,
        val journaled: Boolean = false,
        val mood: Int? = null,
        val energy: Int? = null,
        val peace: Int? = null,
        val sleepRated: Int? = null,          // 1 poor, 2 okay, 3 great (the night before this date)
        val sleepMin: Int? = null,            // watch, the night ending on this date
        val rhr: Int? = null,
        val headache: Boolean? = null,        // known only when they log headaches
        val pain: Int? = null,                // body & energy, 1..5
        val flare: Boolean? = null,
        val phase: CyclePhase? = null,
        val premenstrual: Boolean = false,
        val medsAllTaken: Boolean? = null,
        // Body basics (null on days they didn't log it)
        val water: Int? = null,               // glasses
        val drinks: Int? = null,              // alcoholic drinks
        val lateScreens: Boolean? = null,
        val wholeFood: Boolean? = null,       // most meals marked mostly whole food
        // What the phone saw (EnvLog): air pressure, heat, screen time. Null when not measured that day.
        val pressureFalling: Boolean? = null,
        val hotDay: Boolean? = null,
        val heavyScreens: Boolean? = null,
        val phoneLateScreens: Boolean? = null,  // screen on after 10 pm the night before
        val loudDay: Boolean? = null,
        // Sleep sounds, for the night ending on this date (null when not listened or not counted)
        val snoredALot: Boolean? = null,
        val coughedAtNight: Boolean? = null,
        // More of what the app logs by date (Living Home): reading, listening, light, walks, service, gratitude.
        val bibleRead: Boolean = false,
        val devotional: Boolean = false,
        val listened: Boolean = false,          // a sermon or Sanctuary session
        val morningLight: Boolean = false,
        val sleepSounds: Boolean = false,       // a sleep story or sound the night ending on this date
        val prayerWalk: Boolean = false,
        val served: Boolean = false,            // an act of service logged
        val gratitude: Boolean? = null,         // known only on check-in days
    ) {
        val sleptWell: Boolean? get() = sleepMin?.let { it >= 420 } ?: sleepRated?.let { if (it == 2) null else it == 3 }
    }

    enum class Confidence(val label: String) { STRONG("Strong pattern"), CLEAR("Clear pattern") }

    data class Finding(
        val id: String,
        val emoji: String,
        val title: String,
        val detail: String,
        val evidence: String,
        val confidence: Confidence,
        val suggestion: String?,
        val lever: Boolean,      // something they can choose to do more of
        val score: Double,
        val areas: List<String>,
    )

    // ── Watch history (Health Connect reads only the last week; keep 120 days here, on the phone) ──
    private const val PREFS = "whole_you"

    fun keepWatchHistory(ctx: Context, s: com.holysteps.app.health.HealthSnapshot) {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val sleep = parseMap(LocalCrypto.openString(p.getString("sleep", null))) + s.sleepByDay.filterValues { it > 0 }
        val rhr = parseMap(LocalCrypto.openString(p.getString("rhr", null))) + s.restingHrByDay.filterValues { it in 30..150 }
        val cut = LocalDate.now().minusDays(120).toString()
        p.edit().putString("sleep", LocalCrypto.sealString(serializeMap(sleep.filterKeys { it >= cut })))
            .putString("rhr", LocalCrypto.sealString(serializeMap(rhr.filterKeys { it >= cut }))).apply()
    }

    fun watchHistory(ctx: Context): Pair<Map<String, Int>, Map<String, Int>> {
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return parseMap(LocalCrypto.openString(p.getString("sleep", null))) to parseMap(LocalCrypto.openString(p.getString("rhr", null)))
    }

    fun clear(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()

    private fun parseMap(raw: String?): Map<String, Int> = raw.orEmpty().split("|").mapNotNull {
        val i = it.indexOf('='); if (i <= 0) null else it.substring(i + 1).toIntOrNull()?.let { v -> it.substring(0, i) to v }
    }.toMap()

    private fun serializeMap(m: Map<String, Int>) = m.entries.sortedBy { it.key }.joinToString("|") { "${it.key}=${it.value}" }

    // ── The daily table ──────────────────────────────────────────────────────
    fun rows(
        s: AppState,
        watchSleep: Map<String, Int>,
        watchRhr: Map<String, Int>,
        meds: List<HealthHelper.Medicine>,
        taken: List<HealthHelper.Taken>,
        today: String = todayString(),
        days: Int = 90,
        food: Map<String, BodyBasics.FoodDay> = emptyMap(),
        habits: Map<String, BodyBasics.HabitDay> = emptyMap(),
        env: Map<String, EnvLog.Day> = emptyMap(),
        nights: Map<String, SleepSounds.Night> = emptyMap(),
        /** Days each learned screen was opened (Rhythms keys such as "open:bible" to dates). */
        opens: Map<String, Set<String>> = emptyMap(),
    ): List<Row> {
        val zone = ZoneId.systemDefault()
        fun dayOf(ms: Long) = java.time.Instant.ofEpochMilli(ms).atZone(zone).toLocalDate().toString()
        val morning = s.walkRecords.filter { r ->
            LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(r.startMs), zone).hour < 12 && r.activeSec >= 10 * 60
        }.map { dayOf(it.startMs) }.toSet()
        val workouts = s.coachLog.map { it.date }.toSet() + s.programDates
        val calmDays = s.sanctuaryLog.map { it.first }.toSet() + s.calmChecks.map { dayOf(it.atMs) }
        val journalDays = s.journalEntries.map { it.dateKey }.toSet()
        val checks = s.checkIns.associateBy { it.date }
        val logsHeadaches = s.headaches.size >= 3
        val headacheDays = s.headaches.map { it.date }.toSet()
        val body = s.bodyDays.associateBy { it.date }
        val starts = s.periodStarts.mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() }.sorted()
        val tracksCycle = HealthToday.tracksCycle(s)
        val firstHeadache = s.headaches.minOfOrNull { it.date }
        val medTimes = meds.sumOf { it.times.size }
        val takenByDay = taken.groupBy { it.date }.mapValues { it.value.size }
        val firstTaken = taken.minOfOrNull { it.date }
        val bibleDays = opens["open:bible"].orEmpty()
        val devotionalDays = opens["open:devotional"].orEmpty()
        val listenDays = s.sanctuaryLog.map { it.first }.toSet()
        val prayerWalkDays = s.walkRecords.filter { it.prayers > 0 }.map { dayOf(it.startMs) }.toSet()
        val serviceDays = s.serviceLog.map { dayOf(it.loggedMs) }.toSet()

        return (days - 1 downTo 0).map { back ->
            val d = shiftDate(today, -back)
            val c = checks[d]
            val phaseInfo: Pair<CyclePhase, Boolean>? = if (!tracksCycle) null else run {
                val x = runCatching { LocalDate.parse(d) }.getOrNull() ?: return@run null
                val start = starts.lastOrNull { !it.isAfter(x) } ?: return@run null
                val day = (x.toEpochDay() - start.toEpochDay()).toInt() + 1
                if (day > s.user.cycleLength + 10) null
                else {
                    // The current cycle uses the forecast's ovulation; earlier ones her learned luteal length (CycleModel).
                    val ov = if (start.toString() == s.user.lastPeriodStart) s.cyclePrediction?.let { CycleModel.ovulationDay(s.user.lastPeriodStart, it.ovulationDate) } else null
                    cyclePhaseFor(day, s.user.periodLength, s.user.cycleLength, ov, s.cyclePrediction?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL,
                        CycleModel.hormonal(s.birthControl)) to CareSignals.isPremenstrual(day, s.user.cycleLength)
                }
            }
            Row(
                date = d,
                steps = s.stepHistory[d],
                morningWalk = d in morning,
                workout = d in workouts,
                prayed = d in s.activeDays,
                calm = d in calmDays,
                journaled = d in journalDays,
                mood = c?.mood?.takeIf { it in 1..5 },
                energy = c?.energy?.takeIf { it in 1..5 },
                peace = c?.peace?.takeIf { it in 1..5 },
                sleepRated = when (c?.sleep) { "great" -> 3; "okay" -> 2; "poor" -> 1; else -> null },
                sleepMin = watchSleep[d]?.takeIf { it in 60..960 },
                rhr = watchRhr[d],
                headache = if (logsHeadaches && firstHeadache != null && d >= firstHeadache) d in headacheDays else null,
                pain = body[d]?.pain?.takeIf { it in 1..5 },
                flare = body[d]?.let { if (it.energy > 0 || it.pain > 0) it.flare else null },
                phase = phaseInfo?.first,
                premenstrual = phaseInfo?.second == true,
                medsAllTaken = if (medTimes == 0 || firstTaken == null || d < firstTaken || d == today) null else (takenByDay[d] ?: 0) >= medTimes,
                water = food[d]?.water?.takeIf { it > 0 },
                drinks = habits[d]?.drinks,
                lateScreens = habits[d]?.lateScreens,
                wholeFood = food[d]?.meals?.takeIf { it.size >= 2 }?.let { m -> m.count { it.quality == 3 } * 2 > m.size },
                pressureFalling = env[d]?.pressureFalling,
                hotDay = env[d]?.hot,
                heavyScreens = env[d]?.heavyScreens,
                phoneLateScreens = env[d]?.lateScreens,
                loudDay = env[d]?.loud,
                snoredALot = nights[d]?.takeIf { it.countedSnoring }?.let { it.snoreMinutes >= 30 },
                coughedAtNight = nights[d]?.takeIf { it.countedCoughs }?.let { it.coughs >= 10 },
                bibleRead = d in bibleDays || (d == today && s.bibleReadToday),
                devotional = d in devotionalDays || (d == today && s.devotionalReadToday),
                listened = d in listenDays,
                morningLight = d in s.morningLightDays,
                sleepSounds = d in s.sleepListenDays,
                prayerWalk = d in prayerWalkDays,
                served = d in serviceDays,
                gratitude = c?.let { it.gratitude.isNotBlank() },
            )
        }
    }

    // ── Tested questions ─────────────────────────────────────────────────────
    private enum class Kind { SCALE, MINUTES, BPM, STEPS, YESNO }

    private class Outcome(val label: String, val kind: Kind, val higherIsBetter: Boolean, val area: String, val get: (Row) -> Double?)
    private class Factor(val with: String, val without: String, val lever: Boolean, val area: String, val tip: String?, val get: (Row) -> Boolean?)

    private fun b(x: Boolean?) = x?.let { if (it) 1.0 else 0.0 }

    private val MOOD = Outcome("mood", Kind.SCALE, true, "Mood") { it.mood?.toDouble() }
    private val ENERGY = Outcome("energy", Kind.SCALE, true, "Energy") { it.energy?.toDouble() }
    private val PEACE = Outcome("sense of peace", Kind.SCALE, true, "Faith") { it.peace?.toDouble() }
    private val SLEEP_MIN = Outcome("sleep", Kind.MINUTES, true, "Sleep") { it.sleepMin?.toDouble() }
    private val SLEEP_RATED = Outcome("sleep rating", Kind.SCALE, true, "Sleep") { it.sleepRated?.toDouble() }
    private val RHR = Outcome("resting heart rate", Kind.BPM, false, "Heart") { it.rhr?.toDouble() }
    private val HEADACHE = Outcome("headaches", Kind.YESNO, false, "Headaches") { b(it.headache) }
    private val PAIN = Outcome("pain", Kind.SCALE, false, "Pain") { it.pain?.toDouble() }
    private val FLARE = Outcome("flares", Kind.YESNO, false, "Flares") { b(it.flare) }
    private val STEPS = Outcome("steps", Kind.STEPS, true, "Steps") { it.steps?.takeIf { s -> s > 0 }?.toDouble() }

    /** Each question: a factor (on the same day, or the day before) and an outcome. */
    private data class Q(val id: String, val factor: Factor, val lagDays: Int, val outcome: Outcome)

    private fun questions(rows: List<Row>, faith: Boolean): List<Q> {
        val steps = rows.mapNotNull { it.steps?.takeIf { s -> s > 0 } }.sorted()
        val hi = if (steps.size >= 15) steps[steps.size * 2 / 3] else Int.MAX_VALUE
        val lo = if (steps.size >= 15) steps[steps.size / 3] else Int.MIN_VALUE
        val active = Factor("more active days", "less active days", true, "Steps", "Add one extra walk on the days you usually move least.") { r ->
            r.steps?.let { if (it >= hi) true else if (it <= lo) false else null } }
        val activePrev = Factor("the day after a more active day", "the day after a less active day", true, "Steps", "Add one extra walk on the days you usually move least.") { r ->
            r.steps?.let { if (it >= hi) true else if (it <= lo) false else null } }
        val bigDay = Factor("the day after one of your biggest step days", "the day after a steadier day", false, "Steps",
            "On good days, stop a little before you feel spent, so the next day doesn't pay for it.") { r ->
            r.steps?.let { if (it >= hi) true else if (it <= lo) false else null } }
        val morning = Factor("nights after a walk before noon", "nights after days without one", true, "Walks", "Try a walk before noon on two more days this week.") { it.morningWalk }
        val workout = Factor("the day after a workout", "the day after no workout", true, "Workouts", "Keep two or three workouts a week, with rest days between.") { it.workout }
        val workoutSame = Factor("workout days", "days without one", true, "Workouts", "Keep two or three workouts a week, with rest days between.") { it.workout }
        val prayed = Factor(if (faith) "days you prayed" else "days you did your daily practice", "days you didn't", true, if (faith) "Faith" else "Practice",
            if (faith) "Keep a few minutes with God early in the day, before it fills up." else "Keep a few minutes of practice early in the day, before it fills up.") { it.prayed }
        val calm = Factor("days with a calm or prayer session", "days without one", true, "Calm", "Try a 10-minute calm session on a busy day this week.") { it.calm }
        val journal = Factor("days you wrote in your journal", "days you didn't", true, "Journal", "Write a few lines on the evenings that feel heavy.") { it.journaled }
        val slept = Factor("days after a good night's sleep", "days after a short or poor night", true, "Sleep", "Protect your bedtime: same time each night, screens down 30 minutes before.") { it.sleptWell }
        val pre = Factor("the days before your period", "the rest of your cycle", false, "Cycle", "Plan lighter days and an earlier night for the days before your period.") { r ->
            if (r.phase == null) null else r.premenstrual }
        val period = Factor("period days", "the rest of your cycle", false, "Cycle", "Plan gentler days around your period and keep your usual treatment ready.") { r ->
            r.phase?.let { it == CyclePhase.MENSTRUAL } }
        val meds = Factor("the day after you took every medicine on time", "the day after you missed one", true, "Medicines",
            "Keep the Taken reminders on; they seem to matter for you.") { it.medsAllTaken }

        val drank = Factor("the day after 2 or more drinks", "the day after none", false, "Alcohol",
            "Skip drinks on nights before days that matter, and see how you sleep.") { r -> r.drinks?.let { if (it >= 2) true else if (it == 0) false else null } }
        val screens = Factor("nights with screens in the last hour", "nights without", false, "Screens",
            "Put the phone down an hour before bed and charge it outside the bedroom.") { it.lateScreens }
        val water = Factor("days you drank 6 or more glasses of water", "days you drank less", true, "Water",
            "Keep a water bottle in sight and aim for 6 glasses.") { r -> r.water?.let { it >= 6 } }
        val food = Factor("days you ate mostly whole food", "days you didn't", true, "Food",
            "Plan one whole-food meal for tomorrow before you go to bed.") { it.wholeFood }
        val pressure = Factor("days the air pressure fell", "steadier days", false, "Weather",
            "On days the pressure falls, drink more water, eat on time and keep your medicine close.") { it.pressureFalling }
        val hot = Factor("hot days", "cooler days", false, "Weather", "On hot days, drink more and stay in the shade.") { it.hotDay }
        val heavy = Factor("days with 5+ hours of screen time", "lighter screen days", false, "Screens",
            "Every 20 minutes, look 20 feet away for 20 seconds, and take a real break each hour.") { it.heavyScreens }
        val lateNight = Factor("days after screens late at night", "days after a screen-free night", false, "Screens",
            "Put the phone down an hour before bed.") { it.phoneLateScreens }
        val loud = Factor("loud days", "quieter days", false, "Noise", "On loud days, try earplugs or a quiet break.") { it.loudDay }
        val snored = Factor("mornings after a lot of snoring", "mornings after quieter nights", false, "Sleep",
            "If you snore most nights, ask your doctor about it; it can mean poor-quality sleep.") { it.snoredALot }
        val coughed = Factor("mornings after a night of coughing", "mornings after a night without", false, "Sleep",
            "Rest and fluids, and see a doctor if the cough won't go away.") { it.coughedAtNight }
        // Living Home: every other activity the app logs by date.
        val bible = Factor("days you read your Bible", "days you didn't", true, "Bible", "Read a chapter early in the day, even a short one.") { it.bibleRead }
        val devotional = Factor("days you read your devotional", "days you didn't", true, "Devotional", "Keep your devotional with your morning coffee.") { it.devotional }
        val listened = Factor(if (faith) "nights after a sermon or session" else "nights after a listening session", "nights after days without one", true, "Listening",
            "Listen to one short session in the evening this week.") { it.listened }
        val light = Factor("days with morning daylight", "days without", true, "Light", "Step outside for 10 minutes of morning light.") { it.morningLight }
        val lightNext = Factor("nights after a morning with daylight", "nights after mornings without", true, "Light", "Step outside for 10 minutes of morning light.") { it.morningLight }
        val sounds = Factor("nights with a sleep story or sound", "nights without", true, "Sleep sounds", "Put on a sleep story or sound at bedtime this week.") { it.sleepSounds }
        val prayerWalk = Factor("days with a prayer walk", "days without one", true, "Prayer walks", "Take one prayer walk this week, even around the block.") { it.prayerWalk }
        val served = Factor(if (faith) "days you served someone" else "days you helped someone", "days you didn't", true, "Service", "Do one small kind thing for someone this week.") { it.served }
        val grateful = Factor("the day after you wrote what you're grateful for", "the day after you didn't", true, "Gratitude",
            "Add one thing you're grateful for when you check in.") { it.gratitude }
        return buildList {
            add(Q("loud_headache", loud, 0, HEADACHE)); add(Q("loud_mood", loud, 0, MOOD))
            add(Q("snore_headache", snored, 0, HEADACHE)); add(Q("snore_energy", snored, 0, ENERGY)); add(Q("snore_mood", snored, 0, MOOD))
            add(Q("cough_headache", coughed, 0, HEADACHE)); add(Q("cough_energy", coughed, 0, ENERGY))
            add(Q("pressure_headache", pressure, 0, HEADACHE)); add(Q("pressure_pain", pressure, 0, PAIN)); add(Q("pressure_mood", pressure, 0, MOOD))
            add(Q("hot_headache", hot, 0, HEADACHE)); add(Q("hot_energy", hot, 0, ENERGY))
            add(Q("heavy_headache", heavy, 0, HEADACHE)); add(Q("heavy_mood", heavy, 0, MOOD)); add(Q("heavy_sleep", heavy, 1, SLEEP_MIN))
            add(Q("late_headache", lateNight, 0, HEADACHE)); add(Q("late_energy", lateNight, 0, ENERGY))
            add(Q("drinks_sleep", drank, 1, SLEEP_MIN)); add(Q("drinks_sleep_rated", drank, 1, SLEEP_RATED)); add(Q("drinks_energy", drank, 1, ENERGY))
            add(Q("screens_sleep", screens, 1, SLEEP_MIN)); add(Q("screens_sleep_rated", screens, 1, SLEEP_RATED))
            add(Q("water_energy", water, 0, ENERGY)); add(Q("water_headache", water, 0, HEADACHE))
            add(Q("food_energy", food, 0, ENERGY)); add(Q("food_mood", food, 0, MOOD))
            add(Q("active_mood", active, 0, MOOD)); add(Q("active_energy_next", activePrev, 1, ENERGY))
            add(Q("active_sleep", activePrev, 1, SLEEP_MIN)); add(Q("active_sleep_rated", activePrev, 1, SLEEP_RATED))
            add(Q("morning_sleep", morning, 1, SLEEP_MIN)); add(Q("morning_sleep_rated", morning, 1, SLEEP_RATED))
            add(Q("workout_energy", workout, 1, ENERGY)); add(Q("workout_mood", workoutSame, 0, MOOD))
            add(Q("prayed_mood", prayed, 0, MOOD)); if (faith) add(Q("prayed_peace", prayed, 0, PEACE))
            add(Q("prayed_rhr", prayed, 0, RHR))
            add(Q("calm_mood", calm, 0, MOOD)); add(Q("calm_rhr", calm, 0, RHR))
            add(Q("journal_mood_next", Factor("the day after you journaled", "the day after you didn't", true, "Journal", "Write a few lines on the evenings that feel heavy.") { it.journaled }, 1, MOOD))
            add(Q("sleep_mood", slept, 0, MOOD)); add(Q("sleep_energy", slept, 0, ENERGY)); add(Q("sleep_steps", slept, 0, STEPS))
            add(Q("sleep_headache", slept, 0, HEADACHE)); add(Q("sleep_pain", slept, 0, PAIN)); add(Q("sleep_rhr", slept, 0, RHR))
            add(Q("bigday_flare", bigDay, 1, FLARE)); add(Q("bigday_pain", bigDay, 1, PAIN))
            add(Q("pre_mood", pre, 0, MOOD)); add(Q("pre_energy", pre, 0, ENERGY)); add(Q("pre_sleep", pre, 0, SLEEP_RATED))
            add(Q("pre_headache", pre, 0, HEADACHE)); add(Q("period_headache", period, 0, HEADACHE)); add(Q("period_pain", period, 0, PAIN))
            add(Q("meds_pain", meds, 1, PAIN)); add(Q("meds_mood", meds, 1, MOOD)); add(Q("meds_headache", meds, 1, HEADACHE))
            // Living Home: reading, listening, light, sleep sounds, prayer walks, service and gratitude.
            if (faith) {
                add(Q("bible_mood", bible, 0, MOOD)); add(Q("bible_peace", bible, 0, PEACE))
                add(Q("devotional_mood", devotional, 0, MOOD)); add(Q("devotional_peace", devotional, 0, PEACE))
                add(Q("prayerwalk_mood", prayerWalk, 0, MOOD)); add(Q("prayerwalk_peace", prayerWalk, 0, PEACE)); add(Q("prayerwalk_rhr", prayerWalk, 0, RHR))
                add(Q("service_peace", served, 0, PEACE))
            }
            add(Q("listen_sleep", listened, 1, SLEEP_MIN)); add(Q("listen_sleep_rated", listened, 1, SLEEP_RATED))
            add(Q("light_mood", light, 0, MOOD)); add(Q("light_energy", light, 0, ENERGY))
            add(Q("light_sleep", lightNext, 1, SLEEP_MIN)); add(Q("light_sleep_rated", lightNext, 1, SLEEP_RATED))
            add(Q("sounds_sleep", sounds, 0, SLEEP_MIN)); add(Q("sounds_sleep_rated", sounds, 0, SLEEP_RATED)); add(Q("sounds_energy", sounds, 0, ENERGY))
            add(Q("service_mood", served, 0, MOOD))
            add(Q("gratitude_mood", grateful, 1, MOOD))
        }
    }

    private fun threshold(k: Kind) = when (k) { Kind.SCALE -> 0.5; Kind.MINUTES -> 25.0; Kind.BPM -> 3.0; Kind.STEPS -> 0.15; Kind.YESNO -> 0.15 }

    /** Difference between the two groups in the outcome's own units (steps as a share; yes/no as a rate). */
    private fun effect(k: Kind, yes: List<Double>, no: List<Double>): Double {
        val a = yes.average(); val c = no.average()
        return if (k == Kind.STEPS) (if (c <= 0) 0.0 else (a - c) / c) else a - c
    }

    const val MIN_EACH = 5

    fun findings(rows: List<Row>, faith: Boolean): List<Finding> {
        if (rows.size < 14) return emptyList()
        val byDate = rows.associateBy { it.date }
        val out = mutableListOf<Finding>()
        for (q in questions(rows, faith)) {
            val pairs = rows.mapNotNull { r ->
                val src = if (q.lagDays == 0) r else byDate[shiftDate(r.date, -q.lagDays)] ?: return@mapNotNull null
                val f = q.factor.get(src) ?: return@mapNotNull null
                val o = q.outcome.get(r) ?: return@mapNotNull null
                Triple(r.date, f, o)
            }
            val yes = pairs.filter { it.second }.map { it.third }
            val no = pairs.filter { !it.second }.map { it.third }
            if (yes.size < MIN_EACH || no.size < MIN_EACH) continue
            val k = q.outcome.kind
            val e = effect(k, yes, no)
            val t = threshold(k)
            if (abs(e) < t) continue
            if (k == Kind.YESNO) { val r0 = no.average(); val r1 = yes.average(); if (maxOf(r0, r1) < 0.15 || (minOf(r0, r1) > 0 && maxOf(r0, r1) / minOf(r0, r1) < 1.5)) continue }
            // Both halves of their history must point the same way.
            val mid = pairs.sortedBy { it.first }.let { it[it.size / 2].first }
            val halvesOk = listOf(pairs.filter { it.first < mid }, pairs.filter { it.first >= mid }).all { h ->
                val y = h.filter { it.second }.map { it.third }; val n = h.filter { !it.second }.map { it.third }
                y.size >= 2 && n.size >= 2 && effect(k, y, n).let { it * e > 0 && abs(it) >= t * 0.4 }
            }
            if (!halvesOk) continue
            val strong = yes.size >= 10 && no.size >= 10 && abs(e) >= t * 1.5
            val better = (e > 0) == q.outcome.higherIsBetter
            out += describe(q, yes, no, e, strong, better)
        }
        // The same thing said two ways (a watch number and a rating): keep the stronger one.
        return out.groupBy { it.id.substringBefore("_rated") }.map { (_, v) -> v.maxBy { it.score } }
            .sortedByDescending { it.score }
    }

    private fun fmt(k: Kind, v: Double): String = when (k) {
        Kind.SCALE -> "%.1f".format(java.util.Locale.US, v)
        Kind.MINUTES -> com.holysteps.app.health.HealthLogic.formatMinutes(v.toInt())
        Kind.BPM -> "${v.toInt()} bpm"
        Kind.STEPS -> "%,d".format(java.util.Locale.US, v.toInt())
        Kind.YESNO -> "${(v * 100).toInt()}%"
    }

    private fun describe(q: Q, yes: List<Double>, no: List<Double>, e: Double, strong: Boolean, better: Boolean): Finding {
        val k = q.outcome.kind
        val a = fmt(k, yes.average()); val c = fmt(k, no.average())
        val o = q.outcome.label
        val area = q.outcome.area; val w = q.factor.with
        val title = when {
            k == Kind.YESNO && e > 0 -> "$area: more likely on $w"
            k == Kind.YESNO -> "$area: less likely on $w"
            e > 0 -> "$area: higher on $w"
            else -> "$area: lower on $w"
        }
        val detail = when (k) {
            Kind.YESNO -> "You had $o on $a of ${q.factor.with}, vs $c of ${q.factor.without}."
            Kind.STEPS -> "You average $a steps on ${q.factor.with}, vs $c on ${q.factor.without}."
            else -> "Your $o averages $a on ${q.factor.with}, vs $c on ${q.factor.without}."
        }
        val emoji = when (q.outcome.area) {
            "Mood" -> "🙂"; "Energy" -> "⚡"; "Faith" -> "🕊️"; "Sleep" -> "🌙"; "Heart" -> "❤️"; "Headaches" -> "🧠"; "Pain" -> "🩹"
            "Flares" -> "🔥"; "Steps" -> "👣"; "Alcohol" -> "🍷"; "Screens" -> "📱"; "Noise" -> "🔊"; "Water" -> "💧"; "Food" -> "🥗"; else -> "🔎"
        }
        val tip = when {
            q.factor.lever && better -> q.factor.tip
            !q.factor.lever && !better -> q.factor.tip
            else -> null
        }
        val size = abs(e) / threshold(k)
        return Finding(
            id = q.id, emoji = emoji, title = title, detail = detail,
            evidence = "From ${yes.size} and ${no.size} of your days, and it held in both your earlier and later weeks.",
            confidence = if (strong) Confidence.STRONG else Confidence.CLEAR,
            suggestion = tip, lever = q.factor.lever && better,
            score = size * (if (strong) 1.5 else 1.0) * minOf(yes.size, no.size).coerceAtMost(20) / 20.0 + (if (q.factor.lever && better) 0.3 else 0.0),
            areas = listOf(q.factor.area, q.outcome.area).distinct(),
        )
    }

    // ── By cycle phase ───────────────────────────────────────────────────────
    data class PhaseRow(val phase: CyclePhase, val days: Int, val mood: Double?, val energy: Double?, val sleep: Double?, val headacheRate: Int?)

    fun byPhase(rows: List<Row>): List<PhaseRow> {
        val g = rows.filter { it.phase != null }.groupBy { it.phase!! }
        val out = CyclePhase.values().mapNotNull { ph ->
            val r = g[ph] ?: return@mapNotNull null
            fun avg(f: (Row) -> Int?) = r.mapNotNull(f).takeIf { it.size >= 3 }?.average()
            val h = r.mapNotNull { it.headache }.takeIf { it.size >= 3 }
            PhaseRow(ph, r.size, avg { it.mood }, avg { it.energy }, avg { it.sleepRated }, h?.let { it.count { x -> x } * 100 / it.size })
        }
        return if (out.count { it.mood != null || it.energy != null } >= 2) out else emptyList()
    }

    /** What's in the table, so the screen can say what's being looked at and what's missing. */
    data class Coverage(val days: Int, val checkIns: Int, val watchNights: Int, val headaches: Boolean, val body: Boolean, val cycle: Boolean, val meds: Boolean)

    fun coverage(rows: List<Row>) = Coverage(
        days = rows.count { it.steps != null || it.mood != null },
        checkIns = rows.count { it.mood != null },
        watchNights = rows.count { it.sleepMin != null },
        headaches = rows.any { it.headache != null },
        body = rows.any { it.pain != null },
        cycle = rows.any { it.phase != null },
        meds = rows.any { it.medsAllTaken != null },
    )

    /** A rating (1..5) in everyday words, for screens that speak to the person rather than show a score. */
    fun word(v: Double): String = when { v >= 4.5 -> "great"; v >= 3.6 -> "good"; v >= 2.6 -> "okay"; v >= 1.8 -> "low"; else -> "very low" }

    /**
     * This week in two to four plain sentences, drawn from every column of the table at once: prayer, steps, journal,
     * workouts, mood and sleep, compared with the week before, ending with the clearest pattern found. Never a
     * diagnosis; it only retells what the person logged.
     */
    fun story(rows: List<Row>, faith: Boolean, top: Finding?): List<String> {
        val byDate = rows.sortedBy { it.date }
        val week = byDate.takeLast(7); val prev = byDate.dropLast(7).takeLast(7)
        val out = ArrayList<String>()
        val did = ArrayList<String>()
        week.count { it.prayed }.takeIf { it > 0 }?.let { did += "${if (faith) "prayed" else "did your practice"} on $it day${if (it == 1) "" else "s"}" }
        val st = week.mapNotNull { it.steps?.takeIf { s -> s > 0 } }; val stP = prev.mapNotNull { it.steps?.takeIf { s -> s > 0 } }
        if (st.size >= 3) {
            val a = st.average().toInt()
            val d = if (stP.size >= 3) a - stP.average().toInt() else 0
            did += "walked about ${"%,d".format(java.util.Locale.US, a)} steps a day" +
                (if (abs(d) >= 500) ", ${if (d > 0) "up" else "down"} ${"%,d".format(java.util.Locale.US, abs(d))} from last week" else "")
        }
        week.count { it.workout }.takeIf { it > 0 }?.let { did += "worked out $it time${if (it == 1) "" else "s"}" }
        week.count { it.journaled }.takeIf { it > 0 }?.let { did += "journaled $it time${if (it == 1) "" else "s"}" }
        if (did.isNotEmpty()) out += "This week you " + when (did.size) {
            1 -> did[0]; 2 -> "${did[0]} and ${did[1]}"; else -> did.dropLast(1).joinToString(", ") + ", and " + did.last()
        } + "."
        val m = week.mapNotNull { it.mood }; val mP = prev.mapNotNull { it.mood }
        if (m.size >= 3) {
            val base = "Your mood has mostly been ${word(m.average())}"
            out += if (mP.size >= 3 && abs(m.average() - mP.average()) >= 0.5) "$base, ${if (m.average() > mP.average()) "better" else "lower"} than last week." else "$base."
        }
        val poor = week.count { it.sleptWell == false }
        if (poor >= 3) out += "You've had $poor short or rough nights, so go easy on yourself."
        week.lastOrNull()?.phase?.let { ph ->
            if (week.lastOrNull()?.premenstrual == true) out += "You're in the days before your period, when many people feel lower or more tired."
            else if (ph == CyclePhase.MENSTRUAL) out += "You're on your period, so rest counts as progress."
        }
        top?.let { f ->
            val area = f.title.substringBefore(": ").lowercase()
            val verb = if (area.endsWith("s")) "are" else "is"
            out += "The clearest link in your days: your $area $verb ${f.title.substringAfter(": ")}."
        }
        if (out.isEmpty()) out += "Check in each day and use the app as you normally would. In a week or two, this page will start connecting the dots for you."
        return out
    }

    /** This week's story for one person, from the app state. */
    fun storyFor(ctx: Context, s: AppState, top: Finding?): List<String> {
        val (sleep, rhr) = watchHistory(ctx)
        HealthHelper.init(ctx)
        BodyBasics.init(ctx)
        return story(rows(s, sleep, rhr, HealthHelper.meds.value, HealthHelper.taken.value, days = 14,
            food = BodyBasics.food.value, habits = BodyBasics.habits.value), s.user.contentMode.isFaith, top)
    }

    /** All of it, for one person, from the app state (cheap enough for a screen; call off the main thread if it grows). */
    fun analyze(ctx: Context, s: AppState): Triple<List<Finding>, List<PhaseRow>, Coverage> {
        val (sleep, rhr) = watchHistory(ctx)
        HealthHelper.init(ctx)
        BodyBasics.init(ctx)
        EnvLog.init(ctx)
        val opens = runCatching { LivingHome.openDays(Rhythms.events(ctx), setOf("open:bible", "open:devotional")) }.getOrDefault(emptyMap())
        val rows = rows(s, sleep, rhr, HealthHelper.meds.value, HealthHelper.taken.value, food = BodyBasics.food.value, habits = BodyBasics.habits.value,
            env = EnvLog.days.value, nights = EnvLog.nightsByDay(ctx), opens = opens)
        return Triple(findings(rows, s.user.contentMode.isFaith), byPhase(rows), coverage(rows))
    }
}
