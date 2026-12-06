package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Headache and migraine diary for everyone (Cycle, Vitality and Wellness alike): what it felt like, what helped,
 * what the person thinks set it off, and what the phone saw that day (pressure, heat, light, screen time, sleep,
 * steps, water, cycle day). Each save also goes into the simple headache log that the cycle view and "About you"
 * already read, so every pattern in the app sees it. Kept on the phone, encrypted.
 */
object HeadacheTracker {
    enum class Kind(val label: String, val emoji: String) { HEADACHE("Headache", "🤕"), MIGRAINE("Migraine", "⚡") }

    val WHERE = listOf("One side", "Both sides", "Forehead", "Behind the eyes", "Temples", "Back of the head", "Neck and shoulders")
    val SYMPTOMS = listOf("Aura (vision changes)", "Nausea", "Vomiting", "Light hurts", "Sound hurts", "Smells bother me",
        "Dizziness", "Tingling or numbness", "Stiff neck", "Tired or foggy")
    val TRIGGERS = listOf("Stress", "Too little sleep", "Too much sleep", "Skipped a meal", "Not enough water", "Caffeine",
        "Missed my usual caffeine", "Alcohol", "Screens", "Bright light", "Loud noise", "Strong smell", "Weather change",
        "Period", "Hard workout", "Travel", "Certain food", "Posture or neck")
    val STARTED = listOf("Woke up with it", "Morning", "Afternoon", "Evening", "Night")
    val LASTED = listOf("Under 1 hour", "1–4 hours", "4–12 hours", "12–24 hours", "Over a day", "Still going")
    val RELIEF = listOf("No relief", "A little", "Mostly", "Fully gone")

    data class Env(
        val pressureHpa: Double? = null,
        val pressureChange24h: Double? = null,
        val tempC: Double? = null,
        val humidity: Int? = null,
        val lux: Int? = null,
        val screenMin: Int? = null,
        val lateScreenMin: Int? = null,
        val steps: Int? = null,
        val sleepMin: Int? = null,
        val water: Int? = null,
        val cycleDay: Int? = null,
        val noiseDb: Int? = null,
        val nightSnoreMin: Int? = null,
        val nightCoughs: Int? = null,
    )

    data class Entry(
        val date: String,
        val kind: Kind = Kind.HEADACHE,
        val pain: Int = 5,
        val started: String = "",
        val lasted: String = "",
        val where: List<String> = emptyList(),
        val symptoms: List<String> = emptyList(),
        val triggers: List<String> = emptyList(),
        val medicine: String = "",
        val tookMeds: Boolean = false,
        /** Index into [RELIEF], or -1 when no medicine was taken. */
        val relief: Int = -1,
        val note: String = "",
        val env: Env = Env(),
        val loggedAtMs: Long = 0L,
    ) {
        val aura: Boolean get() = SYMPTOMS[0] in symptoms
    }

    private const val PREFS = "headache_tracker"
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()
    private var loaded = false

    fun init(ctx: Context) {
        if (loaded) return
        val p = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _entries.value = parse(LocalCrypto.openString(p.getString("entries", null)))
        loaded = true
    }

    /** One entry per day: saving a day again replaces it. */
    fun save(ctx: Context, e: Entry) {
        init(ctx)
        val list = (_entries.value.filter { it.date != e.date } + e).sortedBy { it.date }
        store(ctx, list)
    }

    fun delete(ctx: Context, date: String) {
        init(ctx)
        store(ctx, _entries.value.filter { it.date != date })
    }

    fun clear(ctx: Context) = store(ctx, emptyList())

    private fun store(ctx: Context, list: List<Entry>) {
        val cut = LocalDate.now().minusDays(730).toString()
        val kept = list.filter { it.date >= cut }
        _entries.value = kept
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("entries", LocalCrypto.sealString(serialize(kept))).apply()
    }

    // ── What goes with the headaches ─────────────────────────────────────────

    /** A factor and how often headaches came on days with it compared with days without it. */
    data class Link(val emoji: String, val label: String, val withRate: Int, val withoutRate: Int, val withDays: Int, val withoutDays: Int, val tip: String) {
        val lift: Double get() = if (withoutRate <= 0) withRate.toDouble() else withRate.toDouble() / withoutRate
    }

    /**
     * Compares headache days with the days around them, factor by factor. Only days since the first logged headache
     * count, and a factor needs at least [MIN_DAYS] days on each side and a clearly higher rate to be shown.
     */
    fun links(
        entries: List<Entry>,
        env: Map<String, EnvLog.Day>,
        sleepByDay: Map<String, Int>,
        checkIns: List<DailyCheckIn>,
        water: Map<String, Int>,
        steps: Map<String, Int>,
        periodWindow: (String) -> Boolean?,
        today: String = LocalDate.now().toString(),
        nights: Map<String, SleepSounds.Night> = emptyMap(),
    ): List<Link> {
        val first = entries.minOfOrNull { it.date } ?: return emptyList()
        val hd = entries.map { it.date }.toSet()
        val dates = generateSequence(LocalDate.parse(first)) { it.plusDays(1) }.map { it.toString() }.takeWhile { it <= today }.toList()
        if (dates.size < 14 || hd.size < 3) return emptyList()
        val sleepRated = checkIns.associate { it.date to it.sleep }
        val stepVals = dates.mapNotNull { steps[it]?.takeIf { s -> s > 0 } }.sorted()
        val lowSteps = if (stepVals.size >= 14) stepVals[stepVals.size / 4] else null
        fun prev(d: String) = LocalDate.parse(d).minusDays(1).toString()

        val factors = listOf(
            F("🌦️", "Days the air pressure fell", "Pressure changes are a common trigger. On falling days, drink more water and keep your medicine close.") { d -> env[d]?.pressureFalling },
            F("😴", "Days after a short or poor night", "Keep the same bedtime every night, even on weekends.") { d -> sleepByDay[d]?.let { it < 360 } ?: sleepRated[d]?.let { if (it == "poor") true else if (it == "great" || it == "okay") false else null } },
            F("💧", "Days with fewer than 4 glasses of water", "Keep a bottle in sight and aim for 6 glasses.") { d -> water[d]?.let { it < 4 } },
            F("📱", "Days with 5+ hours of screen time", "Try the 20-20-20 rule: every 20 minutes, look 20 feet away for 20 seconds.") { d -> env[d]?.heavyScreens },
            F("🌙", "Days after screens late at night", "Put the phone down an hour before bed.") { d -> env[d]?.lateScreens },
            F("🔥", "Hot days (30°C / 86°F or more)", "On hot days, drink more and stay in the shade.") { d -> env[d]?.hot },
            F("💦", "Very humid days", "Keep cool and drink more on muggy days.") { d -> env[d]?.humid },
            F("🩸", "Your period window", "Plan gentler days and keep your treatment ready around your period.") { d -> periodWindow(d) },
            F("🔊", "Loud days", "On loud days, try earplugs or a quiet break.") { d -> env[d]?.loud },
            F("😮‍💨", "Mornings after a lot of snoring", "Snoring can mean poor-quality sleep. If it's most nights, ask your doctor about it.") { d ->
                nights[d]?.takeIf { it.countedSnoring }?.let { it.snoreMinutes >= 30 } },
            F("🤧", "Mornings after a night of coughing", "Rest, fluids and a doctor's visit if the cough won't go away.") { d ->
                nights[d]?.takeIf { it.countedCoughs }?.let { it.coughs >= 10 } },
            F("🌃", "Mornings after a noisy night", "A fan or white noise can cover sounds that wake you.") { d -> nights[d]?.let { it.noises >= 20 } },
            F("🛋️", "Days after you barely moved", "A short walk most days can help.") { d -> lowSteps?.let { lo -> steps[prev(d)]?.takeIf { it > 0 }?.let { it <= lo } } },
        )
        val out = mutableListOf<Link>()
        for (f in factors) {
            val withD = dates.filter { f.get(it) == true }
            val withoutD = dates.filter { f.get(it) == false }
            if (withD.size < MIN_DAYS || withoutD.size < MIN_DAYS) continue
            val wr = withD.count { it in hd } * 100 / withD.size
            val wor = withoutD.count { it in hd } * 100 / withoutD.size
            if (wr - wor >= 15 && wr >= 20) out += Link(f.emoji, f.label, wr, wor, withD.size, withoutD.size, f.tip)
        }
        return out.sortedByDescending { it.withRate - it.withoutRate }
    }

    const val MIN_DAYS = 5

    private class F(val emoji: String, val label: String, val tip: String, val get: (String) -> Boolean?)

    /** How often each trigger was named, most common first. */
    fun namedTriggers(entries: List<Entry>): List<Pair<String, Int>> =
        entries.flatMap { it.triggers }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }

    // ── Today's heads-up ─────────────────────────────────────────────────────

    data class Risk(val level: Int, val reasons: List<String>) {
        val label: String get() = when { level >= 3 -> "Higher"; level == 2 -> "A bit higher"; else -> "Low" }
    }

    fun risk(now: EnvLog.Now?, today: EnvLog.Day?, sleepLastNight: Int?, sleepRated: String?, waterYesterday: Int?, periodWindow: Boolean?, personal: List<Link>,
             lastNight: SleepSounds.Night? = null): Risk {
        val r = mutableListOf<String>()
        var score = 0
        val falling = (now?.change24 ?: 0.0) <= -EnvLog.FALL_HPA || (now?.next12 ?: 0.0) <= -EnvLog.FALL_HPA
        if (falling) { score += if (personal.any { it.emoji == "🌦️" }) 2 else 1; r += "Air pressure is falling" }
        if ((sleepLastNight != null && sleepLastNight < 360) || sleepRated == "poor") { score += if (personal.any { it.emoji == "😴" }) 2 else 1; r += "A short night" }
        if (periodWindow == true) { score += if (personal.any { it.emoji == "🩸" }) 2 else 1; r += "Your period window" }
        if (waterYesterday != null && waterYesterday < 4) { score += 1; r += "Little water yesterday" }
        if (today?.heavyScreens == true) { score += 1; r += "A lot of screen time today" }
        if (today?.lateScreens == true) { score += 1; r += "Screens late last night" }
        if ((now?.tempC ?: 0.0) >= 30.0) { score += 1; r += "A hot day" }
        if (today?.loud == true) { score += if (personal.any { it.emoji == "🔊" }) 2 else 1; r += "A loud day" }
        if (lastNight != null) {
            if (lastNight.countedSnoring && lastNight.snoreMinutes >= 30 && personal.any { it.emoji == "😮‍💨" }) { score += 2; r += "A lot of snoring last night" }
            if (lastNight.countedCoughs && lastNight.coughs >= 10) { score += if (personal.any { it.emoji == "🤧" }) 2 else 1; r += "Coughing last night" }
            if (lastNight.noises >= 20 && personal.any { it.emoji == "🌃" }) { score += 2; r += "A noisy night" }
        }
        return Risk(score, r)
    }

    // ── Storage ──────────────────────────────────────────────────────────────

    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }

    private fun serialize(list: List<Entry>): String = JSONArray().apply {
        list.forEach { e ->
            put(JSONObject().apply {
                put("d", e.date); put("k", e.kind.name); put("p", e.pain); put("st", e.started); put("la", e.lasted)
                put("w", JSONArray(e.where)); put("sy", JSONArray(e.symptoms)); put("tr", JSONArray(e.triggers))
                put("m", e.medicine); put("tm", e.tookMeds); put("re", e.relief); put("n", e.note); put("at", e.loggedAtMs)
                put("env", JSONObject().apply {
                    e.env.pressureHpa?.let { put("p", it) }; e.env.pressureChange24h?.let { put("pc", it) }
                    e.env.tempC?.let { put("t", it) }; e.env.humidity?.let { put("h", it) }; e.env.lux?.let { put("l", it) }
                    e.env.screenMin?.let { put("s", it) }; e.env.lateScreenMin?.let { put("ls", it) }; e.env.steps?.let { put("st", it) }
                    e.env.sleepMin?.let { put("sl", it) }; e.env.water?.let { put("wa", it) }; e.env.cycleDay?.let { put("cd", it) }
                    e.env.noiseDb?.let { put("nz", it) }; e.env.nightSnoreMin?.let { put("sn", it) }; e.env.nightCoughs?.let { put("co", it) }
                })
            })
        }
    }.toString()

    private fun parse(raw: String?): List<Entry> = runCatching {
        val a = JSONArray(raw ?: return emptyList())
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            val v = o.optJSONObject("env") ?: JSONObject()
            fun d(k: String) = if (v.has(k)) v.optDouble(k) else null
            fun i(k: String) = if (v.has(k)) v.optInt(k) else null
            Entry(
                date = o.getString("d"),
                kind = runCatching { Kind.valueOf(o.optString("k")) }.getOrDefault(Kind.HEADACHE),
                pain = o.optInt("p", 5),
                started = o.optString("st"),
                lasted = o.optString("la"),
                where = o.optJSONArray("w")?.strings().orEmpty(),
                symptoms = o.optJSONArray("sy")?.strings().orEmpty(),
                triggers = o.optJSONArray("tr")?.strings().orEmpty(),
                medicine = o.optString("m"),
                tookMeds = o.optBoolean("tm"),
                relief = o.optInt("re", -1),
                note = o.optString("n"),
                env = Env(d("p"), d("pc"), d("t"), i("h"), i("l"), i("s"), i("ls"), i("st"), i("sl"), i("wa"), i("cd"), i("nz"), i("sn"), i("co")),
                loggedAtMs = o.optLong("at"),
            )
        }
    }.getOrDefault(emptyList())
}
