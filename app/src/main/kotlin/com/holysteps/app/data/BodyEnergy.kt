package com.holysteps.app.data

import kotlin.math.roundToInt

/**
 * Body & energy: one daily log for long-term conditions that change how much a person can walk from day to day:
 * perimenopause and menopause, arthritis and autoimmune conditions, thyroid conditions, and chronic pain,
 * fibromyalgia or ME/CFS. The same five-second check (energy, pain, sleep, mood, a flare) feeds everything else:
 * on a flare or a very low-energy day the step goal becomes rest and the walking streak rests too; on a low day the
 * goal eases off. Condition chips, hot flashes, morning stiffness and a daily dose are extras for the right people.
 *
 * Everything stays on the phone. Nothing here diagnoses, treats or replaces a doctor.
 */
object BodyEnergy {

    data class Symptom(val id: String, val label: String)

    enum class Condition(val id: String, val label: String, val short: String, val emoji: String, val symptoms: List<Symptom>) {
        MENOPAUSE("menopause", "Perimenopause or menopause", "Menopause", "🌸", listOf(
            Symptom("hot_flash", "Hot flashes"), Symptom("night_sweat", "Night sweats"), Symptom("poor_sleep", "Poor sleep"),
            Symptom("brain_fog", "Brain fog"), Symptom("joint_ache", "Joint aches"), Symptom("low_mood", "Low mood"),
            Symptom("anxious", "Anxious"), Symptom("racing_heart", "Racing heart"), Symptom("headache", "Headache"),
            Symptom("irregular_period", "Irregular period"), Symptom("dryness", "Dryness"),
        )),
        ARTHRITIS("arthritis", "Arthritis or autoimmune (RA, OA, lupus, psoriatic)", "Arthritis", "🦴", listOf(
            Symptom("joint_pain", "Joint pain"), Symptom("swelling", "Swelling"), Symptom("stiffness", "Stiffness"),
            Symptom("fatigue", "Fatigue"), Symptom("hands", "Hands"), Symptom("knees", "Knees"), Symptom("hips", "Hips"),
            Symptom("feet", "Feet or ankles"), Symptom("back", "Back pain"), Symptom("rash", "Rash"), Symptom("low_fever", "Feeling feverish"),
        )),
        THYROID("thyroid", "Thyroid (underactive or overactive)", "Thyroid", "🦋", listOf(
            Symptom("tired", "Tired"), Symptom("cold", "Feeling cold"), Symptom("hot", "Feeling hot"),
            Symptom("racing_heart", "Racing heart"), Symptom("brain_fog", "Brain fog"), Symptom("shaky", "Shaky"),
            Symptom("low_mood", "Low mood"), Symptom("hair", "Hair shedding"), Symptom("constipation", "Constipation"),
            Symptom("weight", "Weight change"),
        )),
        CHRONIC_PAIN("chronic_pain", "Chronic pain, fibromyalgia or ME/CFS", "Chronic pain", "🔋", listOf(
            Symptom("widespread_pain", "Widespread pain"), Symptom("crash", "Crash after activity"), Symptom("brain_fog", "Brain fog"),
            Symptom("unrefreshing_sleep", "Unrefreshing sleep"), Symptom("headache", "Headache"),
            Symptom("dizzy_standing", "Dizzy on standing"), Symptom("sore_muscles", "Sore muscles"),
        ));

        companion object {
            fun of(id: String): Condition? = values().firstOrNull { it.id == id }
        }
    }

    /**
     * One day's log. Energy, sleep and mood are 1 (very low) … 5 (great); pain is 1 (none) … 5 (severe); 0 = not
     * rated. [hotFlashes] and [stiffMinutes] are -1 when not logged; [dose] is null when not logged.
     */
    data class Day(
        val date: String,
        val energy: Int = 0,
        val pain: Int = 0,
        val sleep: Int = 0,
        val mood: Int = 0,
        val flare: Boolean = false,
        val symptoms: Set<String> = emptySet(),
        val hotFlashes: Int = -1,
        val stiffMinutes: Int = -1,
        val dose: Boolean? = null,
        val note: String = "",
    ) {
        val rated: Boolean get() = energy > 0 || pain > 0 || sleep > 0 || mood > 0 || flare
    }

    const val MAX_NOTE = 240
    const val MAX_HOT_FLASHES = 60
    const val MAX_STIFF_MINUTES = 600
    private const val KEEP_DAYS = 730
    private const val PUSH = 1.3

    val ENERGY_LABELS = listOf("Empty", "Low", "Okay", "Good", "Full of energy")
    val PAIN_LABELS = listOf("None", "Mild", "Moderate", "Bad", "Severe")
    val SLEEP_LABELS = listOf("Awful", "Poor", "Okay", "Good", "Great")
    val MOOD_LABELS = listOf("Very low", "Low", "Okay", "Good", "Great")

    // ── Today's plan ────────────────────────────────────────────────────────

    /** How today's log changes the step goal: [multiplier] of the usual goal (0 = rest), and why. */
    data class Adjust(val multiplier: Double, val rest: Boolean, val reasons: List<String>) {
        companion object { val NONE = Adjust(1.0, false, emptyList()) }
    }

    fun isRest(d: Day?): Boolean = d != null && (d.flare || d.energy == 1 || d.pain == 5)

    fun adjust(d: Day?): Adjust {
        if (d == null || !d.rated) return Adjust.NONE
        if (d.flare) return Adjust(0.0, true, listOf("A flare day. Rest is the plan today, and your streak is safe."))
        if (d.pain == 5) return Adjust(0.0, true, listOf("Severe pain this morning. Rest today; your streak is safe."))
        if (d.energy == 1) return Adjust(0.0, true, listOf("Your energy is empty today. Rest is the plan, and your streak is safe."))
        var m = 1.0
        val reasons = mutableListOf<String>()
        when (d.energy) {
            2 -> { m *= 0.6; reasons += "Low energy today: your goal is 40% lower." }
            3 -> { m *= 0.85; reasons += "Okay energy today: your goal is 15% lower." }
        }
        if (d.pain == 4 && m > 0.6) { m = 0.6; reasons += "Bad pain today: your goal is 40% lower." }
        if (d.sleep == 1 && m > 0.85) { m = 0.85; reasons += "An awful night: your goal is 15% lower." }
        return Adjust(m, false, reasons)
    }

    /** Days that count as rest for the walking streak: flares, empty-energy days and severe-pain days. */
    fun restDays(days: List<Day>): Set<String> = days.filter { isRest(it) }.map { it.date }.toSet()

    // ── Trends ──────────────────────────────────────────────────────────────

    data class Trend(
        val days: Int,
        val logged: Int,
        val energy: Double?,
        val pain: Double?,
        val sleep: Double?,
        val mood: Double?,
        val flareDays: Int,
        val hotFlashesPerDay: Double?,
        val stiffMinutes: Double?,
        val doseLogged: Int,
        val doseTaken: Int,
        val topSymptoms: List<Pair<String, Int>>,
    )

    fun window(days: List<Day>, today: String, n: Int): List<Day> {
        val from = SeasonDates.plusDays(today, -(n - 1))
        return days.filter { it.date in from..today }
    }

    fun trend(days: List<Day>, today: String, n: Int = 30, conditions: Set<Condition> = Condition.values().toSet()): Trend {
        val w = window(days, today, n).filter { it.rated || it.hotFlashes >= 0 || it.stiffMinutes >= 0 || it.dose != null }
        fun avg(sel: (Day) -> Int): Double? = w.map(sel).filter { it > 0 }.takeIf { it.isNotEmpty() }?.average()
        val labels = conditions.flatMap { it.symptoms }.associate { it.id to it.label }
        val counts = w.flatMap { it.symptoms }.filter { it in labels }.groupingBy { it }.eachCount()
        return Trend(
            days = n,
            logged = w.size,
            energy = avg { it.energy }, pain = avg { it.pain }, sleep = avg { it.sleep }, mood = avg { it.mood },
            flareDays = w.count { it.flare },
            hotFlashesPerDay = w.filter { it.hotFlashes >= 0 }.map { it.hotFlashes }.takeIf { it.isNotEmpty() }?.average(),
            stiffMinutes = w.filter { it.stiffMinutes >= 0 }.map { it.stiffMinutes }.takeIf { it.isNotEmpty() }?.average(),
            doseLogged = w.count { it.dose != null },
            doseTaken = w.count { it.dose == true },
            topSymptoms = counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .take(5).map { (labels[it.key] ?: it.key) to it.value },
        )
    }

    /** A value for each of the last [n] days, oldest first (0 = not logged), for a small chart. */
    fun series(days: List<Day>, today: String, n: Int, sel: (Day) -> Int): List<Int> {
        val by = days.associateBy { it.date }
        return (n - 1 downTo 0).map { back -> by[SeasonDates.plusDays(today, -back)]?.let(sel) ?: 0 }
    }

    // ── Patterns ────────────────────────────────────────────────────────────

    /** Plain-words patterns found in the person's own log (only once there are enough days on both sides). */
    fun patterns(days: List<Day>, stepHistory: Map<String, Int>, today: String): List<String> {
        val out = mutableListOf<String>()
        val past = days.filter { it.date < today || it.date == today }
        val by = past.associateBy { it.date }

        // 1. Hot flashes and sleep (the sleep rated the next morning, after that day and night).
        run {
            val pairs = past.filter { it.hotFlashes >= 0 }.mapNotNull { d ->
                val next = by[SeasonDates.plusDays(d.date, 1)]?.sleep ?: 0
                if (next > 0) d.hotFlashes to next else null
            }
            val many = pairs.filter { it.first >= 4 }.map { it.second }
            val few = pairs.filter { it.first < 4 }.map { it.second }
            if (many.size >= 3 && few.size >= 3) {
                val a = many.average(); val b = few.average()
                if (kotlin.math.abs(a - b) >= 0.5) out += "After days with 4 or more hot flashes, you rated your sleep ${one(a)} out of 5, vs ${one(b)} after calmer days."
            }
        }

        // 2. Flares after big step days.
        val steps = stepHistory.filterKeys { it < today }.filterValues { it > 0 }
        val median = median(steps.values.toList())
        if (median > 0) {
            var big = 0; var bigFlare = 0; var other = 0; var otherFlare = 0
            for ((date, s) in steps) {
                val next = (1..2).map { by[SeasonDates.plusDays(date, it)] }
                if (next.all { it == null || !it.rated }) continue
                val flared = next.any { it != null && (it.flare || it.pain >= 4) }
                if (s > median * PUSH) { big++; if (flared) bigFlare++ } else { other++; if (flared) otherFlare++ }
            }
            if (big >= 3 && other >= 3) {
                val a = bigFlare * 100.0 / big; val b = otherFlare * 100.0 / other
                if (a - b >= 15) out += "A flare or bad pain followed ${a.roundToInt()}% of your big walking days within 2 days, vs ${b.roundToInt()}% of steadier days. Spreading steps out may help."
                else if (b - a >= 15) out += "Your bigger walking days weren't followed by more flares (${a.roundToInt()}% vs ${b.roundToInt()}% after steadier days)."
            }

            // 3. Next-day energy after walking more than usual.
            val more = mutableListOf<Int>(); val less = mutableListOf<Int>()
            for ((date, s) in steps) {
                val e = by[SeasonDates.plusDays(date, 1)]?.energy ?: 0
                if (e <= 0) continue
                if (s >= median) more += e else less += e
            }
            if (more.size >= 4 && less.size >= 4) {
                val a = more.average(); val b = less.average()
                if (kotlin.math.abs(a - b) >= 0.4) out += "The day after walking %,d steps or more, your energy was ${one(a)} out of 5, vs ${one(b)} after quieter days.".format(median)
            }
        }

        // 4. Sleep and energy the same day.
        run {
            val good = past.filter { it.sleep >= 4 && it.energy > 0 }.map { it.energy }
            val poor = past.filter { it.sleep in 1..2 && it.energy > 0 }.map { it.energy }
            if (good.size >= 3 && poor.size >= 3) {
                val a = good.average(); val b = poor.average()
                if (a - b >= 0.5) out += "After a good night your energy was ${one(a)} out of 5, vs ${one(b)} after a poor one. Protecting sleep may be your best lever."
            }
        }
        return out
    }

    // ── Report for a doctor ─────────────────────────────────────────────────

    fun report(days: List<Day>, conditions: Set<Condition>, stepHistory: Map<String, Int>, today: String, n: Int = 30, name: String = ""): String {
        val t = trend(days, today, n, conditions)
        val from = SeasonDates.plusDays(today, -(n - 1))
        val w = window(days, today, n)
        fun f(v: Double?, suffix: String = " / 5") = if (v == null) "not logged" else "${one(v)}$suffix"
        val walked = (0 until n).mapNotNull { stepHistory[SeasonDates.plusDays(today, -it)]?.takeIf { s -> s > 0 } }
        return buildString {
            appendLine("Body & energy log${if (name.isNotBlank()) " for ${name.trim()}" else ""}")
            appendLine("$from to $today (${t.logged} of $n days logged)")
            if (conditions.isNotEmpty()) appendLine("Tracking: ${conditions.joinToString { it.short }}")
            appendLine()
            appendLine("Averages (energy, sleep and mood 1 = very low … 5 = great; pain 1 = none … 5 = severe)")
            appendLine("• Energy: ${f(t.energy)}")
            appendLine("• Pain: ${f(t.pain)}")
            appendLine("• Sleep: ${f(t.sleep)}")
            appendLine("• Mood: ${f(t.mood)}")
            appendLine("• Flare days: ${t.flareDays}")
            t.hotFlashesPerDay?.let { appendLine("• Hot flashes: ${one(it)} a day on average") }
            t.stiffMinutes?.let { appendLine("• Morning stiffness: ${it.roundToInt()} minutes on average") }
            if (t.doseLogged > 0) appendLine("• Daily dose: taken on ${t.doseTaken} of ${t.doseLogged} days logged")
            if (walked.isNotEmpty()) appendLine("• Steps: %,d a day on average (%d days with steps)".format(walked.average().roundToInt(), walked.size))
            if (t.topSymptoms.isNotEmpty()) {
                appendLine()
                appendLine("Most logged symptoms")
                t.topSymptoms.forEach { (label, c) -> appendLine("• $label: $c day${if (c == 1) "" else "s"}") }
            }
            val pats = patterns(days, stepHistory, today)
            if (pats.isNotEmpty()) {
                appendLine()
                appendLine("Patterns in this log")
                pats.forEach { appendLine("• $it") }
            }
            val notes = w.filter { it.note.isNotBlank() }.takeLast(10)
            if (notes.isNotEmpty()) {
                appendLine()
                appendLine("Notes")
                notes.forEach { appendLine("• ${it.date}: ${it.note}") }
            }
            appendLine()
            append("Logged by the person in the HolySteps app. Not a medical record or a diagnosis.")
        }
    }

    // ── Storage ─────────────────────────────────────────────────────────────

    fun cleanNote(s: String): String = s.replace(Regex("[|~^\\r\\n\\t]"), " ").replace(Regex(" {2,}"), " ").trim().take(MAX_NOTE)

    fun parseConditions(raw: String?): Set<Condition> =
        (raw ?: "").split(",").mapNotNull { Condition.of(it.trim()) }.toSet()

    fun serializeConditions(c: Set<Condition>): String = Condition.values().filter { it in c }.joinToString(",") { it.id }

    // "date~energy~pain~sleep~mood~flare~sym,sym~hot~stiff~dose~note|…"; dose is "", "0" or "1".
    fun parse(raw: String?): List<Day> = (raw ?: "").split("|").mapNotNull { row ->
        val p = row.split("~")
        if (p.size < 6 || !Regex("""\d{4}-\d{2}-\d{2}""").matches(p[0])) return@mapNotNull null
        fun r(i: Int) = p.getOrNull(i)?.toIntOrNull()?.coerceIn(0, 5) ?: 0
        Day(
            date = p[0], energy = r(1), pain = r(2), sleep = r(3), mood = r(4), flare = p[5] == "1",
            symptoms = p.getOrNull(6).orEmpty().split(",").map { it.trim() }.filter { Regex("[a-z_]{1,30}").matches(it) }.toSet(),
            hotFlashes = p.getOrNull(7)?.toIntOrNull()?.coerceIn(-1, MAX_HOT_FLASHES) ?: -1,
            stiffMinutes = p.getOrNull(8)?.toIntOrNull()?.coerceIn(-1, MAX_STIFF_MINUTES) ?: -1,
            dose = when (p.getOrNull(9)) { "1" -> true; "0" -> false; else -> null },
            note = cleanNote(p.getOrNull(10).orEmpty()),
        )
    }.sortedBy { it.date }.distinctBy { it.date }

    fun serialize(days: List<Day>): String =
        days.sortedBy { it.date }.distinctBy { it.date }.takeLast(KEEP_DAYS).joinToString("|") { d ->
            listOf(
                d.date, d.energy.coerceIn(0, 5), d.pain.coerceIn(0, 5), d.sleep.coerceIn(0, 5), d.mood.coerceIn(0, 5),
                if (d.flare) 1 else 0, d.symptoms.filter { Regex("[a-z_]{1,30}").matches(it) }.sorted().joinToString(","),
                d.hotFlashes.coerceIn(-1, MAX_HOT_FLASHES), d.stiffMinutes.coerceIn(-1, MAX_STIFF_MINUTES),
                when (d.dose) { true -> "1"; false -> "0"; null -> "" }, cleanNote(d.note),
            ).joinToString("~")
        }

    /** "HH:MM" → (hour, minute), or null when the reminder is off or the value is malformed. */
    fun parseTime(raw: String?): Pair<Int, Int>? {
        val m = Regex("""^(\d{1,2}):(\d{2})$""").find(raw ?: "") ?: return null
        val h = m.groupValues[1].toInt(); val min = m.groupValues[2].toInt()
        return if (h in 0..23 && min in 0..59) h to min else null
    }

    fun formatTime(h: Int, m: Int): String = "%02d:%02d".format(h.coerceIn(0, 23), m.coerceIn(0, 59))

    private fun median(v: List<Int>): Int {
        if (v.isEmpty()) return 0
        val s = v.sorted()
        return if (s.size % 2 == 1) s[s.size / 2] else (s[s.size / 2 - 1] + s[s.size / 2]) / 2
    }

    private fun one(v: Double): String = "%.1f".format(java.util.Locale.US, v)

    // ── Care notes, verses and reflections ──────────────────────────────────

    /** Practical, widely agreed self-care notes for each condition. Not medical advice. */
    fun tips(c: Condition): List<String> = when (c) {
        Condition.MENOPAUSE -> listOf(
            "Slow, paced breathing (in 5, out 5) as a hot flash starts can take the edge off. It's in Breath pace.",
            "Layers you can take off, a cool bedroom and a fan by the bed help with night sweats.",
            "Strength work twice a week protects bones and muscle, which both thin after menopause. Walking counts toward bones too.",
            "Morning daylight and a steady bedtime help sleep that hot flashes keep breaking.",
            "Hormone therapy and non-hormone treatments both help many women. Ask your doctor which suits you; bring this log.",
        )
        Condition.ARTHRITIS -> listOf(
            "Gentle movement keeps joints working: short walks spread through the day are often easier than one long one.",
            "A warm shower or a warm pack eases morning stiffness before you set out.",
            "On a flare day, rest the sore joints and move them gently through their range a few times.",
            "Cushioned, supportive shoes and flat routes ease knees, hips and feet.",
            "If one joint suddenly becomes hot, red and very swollen, especially with a fever, get medical help the same day.",
        )
        Condition.THYROID -> listOf(
            "Take your tablet the way your prescription label says. Many thyroid tablets are taken on an empty stomach, 30 to 60 minutes before breakfast, and apart from calcium or iron.",
            "Taking it at the same time every day keeps your levels steady. The dose reminder can help.",
            "Tiredness, feeling cold, a racing heart or shakiness that's new or worse is worth a blood test; ask your doctor.",
            "Walking helps energy and mood with an underactive thyroid. With an overactive one, keep walks easy until your doctor says your levels are settled.",
        )
        Condition.CHRONIC_PAIN -> listOf(
            "Pacing helps most: keep good days close to your usual so they don't turn into a crash a day or two later.",
            "Pacing mode learns your own safe step level from your mornings and lowers the goal after a push.",
            "Break walks into short pieces with rests in between, and stop before you feel spent.",
            "A flare is a rest day, not a failure. Your streak stays safe.",
        )
    }

    /** When to get help: shown for everyone using the tracker. */
    val URGENT = listOf(
        "Chest pain, trouble breathing, or fainting: call emergency services.",
        "A sudden, severe headache, weakness on one side, or trouble speaking: call emergency services.",
        "A hot, red, very swollen joint with a fever: see a doctor the same day.",
        "Pain, tiredness or low mood that's getting worse week by week: book a visit with your doctor.",
    )

    data class Word(val ref: String, val text: String)

    /** King James Version, exactly as written. */
    val VERSES = listOf(
        Word("Isaiah 40:31", "But they that wait upon the LORD shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint."),
        Word("2 Corinthians 12:9", "And he said unto me, My grace is sufficient for thee: for my strength is made perfect in weakness."),
        Word("Matthew 11:28", "Come unto me, all ye that labour and are heavy laden, and I will give you rest."),
        Word("Psalm 73:26", "My flesh and my heart faileth: but God is the strength of my heart, and my portion for ever."),
        Word("Psalm 139:14", "I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well."),
        Word("Isaiah 46:4", "And even to your old age I am he; and even to hoar hairs will I carry you: I have made, and I will bear; even I will carry, and deliver you."),
        Word("Psalm 4:8", "I will both lay me down in peace, and sleep: for thou, LORD, only makest me dwell in safety."),
        Word("Lamentations 3:22-23", "It is of the LORD's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness."),
    )

    val PRAYERS = listOf(
        "Lord, You know this body better than I do. Give me strength for what today asks, and peace to rest when it asks for rest.",
        "Father, on the days I can't do much, remind me that Your love for me isn't measured in steps.",
        "Jesus, You touched the sick and gave rest to the weary. Be near me in the pain, and guide the hands of those who care for me.",
    )

    val REFLECTIONS = listOf(
        "Your body isn't failing a test. It's telling you what today can hold. Listening is strength.",
        "Rest is part of the plan, not a break from it.",
        "Small and steady beats big and then wiped out.",
        "Notice one thing your body did for you today, even on a hard day.",
        "You can't control every symptom, but you can keep showing up gently.",
    )

    fun verseFor(today: String): Word = VERSES[Math.floorMod(today.hashCode(), VERSES.size)]
    fun prayerFor(today: String): String = PRAYERS[Math.floorMod(today.hashCode() / 7, PRAYERS.size)]
    fun reflectionFor(today: String): String = REFLECTIONS[Math.floorMod(today.hashCode(), REFLECTIONS.size)]
}

/** The person tracks at least one condition in Body & energy. */
val AppState.bodyTrackerOn: Boolean get() = bodyConditions.isNotEmpty()

/** Today's Body & energy log (null when not logged). */
fun AppState.bodyToday(today: String = todayString()): BodyEnergy.Day? = bodyDays.lastOrNull { it.date == today }

/** How today's Body & energy log changes the step goal (no change when the tracker is off or today isn't logged). */
fun AppState.bodyAdjust(today: String = todayString()): BodyEnergy.Adjust =
    if (bodyTrackerOn) BodyEnergy.adjust(bodyToday(today)) else BodyEnergy.Adjust.NONE
