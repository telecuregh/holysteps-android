package com.holysteps.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

// ════════════════════════════════════════════════════════════════════════════
// Day-to-day help for new moms, dads and partners, between the two-weekly
// self-checks (Postpartum): a one-tap daily mood, how mood follows the baby's
// nights, a help list, a night-shift plan, five-minute one-handed sessions,
// a private safety plan, the baby's checkups (when US pediatricians screen moms),
// and a summary to show the doctor.
//
// Kept on this phone only, encrypted with the device key, and — like the
// self-checks — not put in backups. Never a diagnosis.
// ════════════════════════════════════════════════════════════════════════════

object NewParentCare {

    data class Helper(val name: String, val tasks: Set<String>)

    /** The safety plan's sections, in the order crisis services use (Stanley-Brown). */
    val SAFETY_SECTIONS = listOf(
        "signs" to "My warning signs (thoughts, feelings, situations that come before a crisis)",
        "coping" to "Things I can do on my own to feel a little better",
        "places" to "People and places that take my mind off things",
        "people" to "People I can ask for help (names and numbers)",
        "pros" to "My doctor, midwife or therapist",
        "safe" to "How I'll make home safer (for example, someone else holds medicines)",
        "reason" to "My reasons to keep going",
    )

    // The safety plan is for everyone (it opens from the AI chat, the journal, check-ins and community posts). Only
    // people in the new-parent season see the baby and midwife wording. Same keys, so a saved plan stays put.
    const val SAFETY_WARNING_GENERAL = "If you might act on thoughts of suicide or of hurting yourself, call your local emergency number now, or reach out to a crisis line where you live."
    const val SAFETY_WARNING_NEW_PARENT = "If you might act on thoughts of suicide or of hurting yourself or your baby, call your local emergency number now, or reach out to a crisis line where you live."

    /** The plan's sections; [newParent] uses the new-parent wording (midwife). */
    fun safetySections(newParent: Boolean): List<Pair<String, String>> =
        if (newParent) SAFETY_SECTIONS
        else SAFETY_SECTIONS.map { (k, t) -> k to if (k == "pros") "My doctor, therapist or counselor" else t }

    fun safetyWarning(newParent: Boolean): String = if (newParent) SAFETY_WARNING_NEW_PARENT else SAFETY_WARNING_GENERAL

    /**
     * In the new-parent season: just had a baby (Cycle goal), has done a mom/dad/supporter check-in, or has logged a
     * new-parent daily mood. Pregnant-only and everyone else get the general plan.
     */
    fun safetyPlanIsForNewParent(cycleGoal: CycleGoal, hasPostpartumChecks: Boolean, hasNewParentMoods: Boolean): Boolean =
        cycleGoal == CycleGoal.POSTPARTUM || hasPostpartumChecks || hasNewParentMoods

    private const val PREFS = "new_parent_care"
    private val _moods = MutableStateFlow<Map<String, Int>>(emptyMap())
    val moods: StateFlow<Map<String, Int>> = _moods.asStateFlow()
    private val _helpers = MutableStateFlow<List<Helper>>(emptyList())
    val helpers: StateFlow<List<Helper>> = _helpers.asStateFlow()
    private val _plan = MutableStateFlow<Map<String, String>>(emptyMap())
    val plan: StateFlow<Map<String, String>> = _plan.asStateFlow()
    @Volatile private var loaded = false

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun init(ctx: Context) {
        if (loaded) return
        val p = prefs(ctx)
        fun obj(k: String) = runCatching { JSONObject(LocalCrypto.openString(p.getString(k, null)) ?: "{}") }.getOrElse { JSONObject() }
        _moods.value = obj("moods").let { o -> o.keys().asSequence().associateWith { o.optInt(it) }.filterValues { it in 1..5 } }
        _plan.value = obj("plan").let { o -> o.keys().asSequence().associateWith { o.optString(it) } }
        _helpers.value = runCatching {
            val a = JSONArray(LocalCrypto.openString(p.getString("helpers", null)) ?: "[]")
            (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { o ->
                Helper(o.optString("n"), o.optJSONArray("t")?.let { t -> (0 until t.length()).map { t.optString(it) }.toSet() } ?: emptySet())
            }.filter { it.name.isNotBlank() }
        }.getOrElse { emptyList() }
        loaded = true
    }

    private fun save(ctx: Context) {
        val moods = JSONObject(); _moods.value.forEach { (k, v) -> moods.put(k, v) }
        val plan = JSONObject(); _plan.value.forEach { (k, v) -> plan.put(k, v) }
        val helpers = JSONArray(); _helpers.value.forEach { h -> helpers.put(JSONObject().put("n", h.name).put("t", JSONArray(h.tasks.toList()))) }
        prefs(ctx).edit()
            .putString("moods", LocalCrypto.sealString(moods.toString()))
            .putString("plan", LocalCrypto.sealString(plan.toString()))
            .putString("helpers", LocalCrypto.sealString(helpers.toString()))
            .apply()
    }

    fun clear(ctx: Context) {
        prefs(ctx).edit().clear().apply()
        _moods.value = emptyMap(); _helpers.value = emptyList(); _plan.value = emptyMap()
    }

    fun setMood(ctx: Context, mood: Int) {
        // Keep about four months: enough for a trend, not a permanent record.
        val cut = SeasonDates.plusDays(todayString(), -120)
        _moods.value = (_moods.value + (todayString() to mood.coerceIn(1, 5))).filterKeys { it >= cut }; save(ctx)
    }
    fun setPlan(ctx: Context, key: String, text: String) { _plan.value = _plan.value + (key to text.take(800)); save(ctx) }
    fun addHelper(ctx: Context, name: String) {
        val n = name.trim().take(40); if (n.isBlank() || _helpers.value.any { it.name.equals(n, true) }) return
        _helpers.value = _helpers.value + Helper(n, emptySet()); save(ctx)
    }
    fun removeHelper(ctx: Context, name: String) { _helpers.value = _helpers.value.filterNot { it.name == name }; save(ctx) }
    fun toggleTask(ctx: Context, name: String, task: String) {
        _helpers.value = _helpers.value.map { h -> if (h.name != name) h else h.copy(tasks = if (task in h.tasks) h.tasks - task else h.tasks + task) }; save(ctx)
    }

    // ── Pure logic (unit-tested) ─────────────────────────────────────────────

    val MOOD_WORDS = listOf("", "Really struggling", "Low", "Okay", "Good", "Great")

    /**
     * Times the baby woke the house in the night that ended on [date]: feeds and sleep-ends logged between
     * 10 pm the evening before and 6 am that morning. Null when nothing at all was logged that night.
     */
    fun nightWakes(entries: List<BabyLog.Entry>, date: String, zone: java.util.TimeZone = java.util.TimeZone.getDefault()): Int? {
        val cal = java.util.Calendar.getInstance(zone)
        val (y, m, d) = date.split("-").map { it.toInt() }
        cal.clear(); cal.set(y, m - 1, d, 6, 0, 0)
        val end = cal.timeInMillis
        val start = end - 8 * 3_600_000L
        val feeds = entries.filter { (it.kind == BabyLog.Kind.BREAST || it.kind == BabyLog.Kind.BOTTLE) && it.start in start until end }.map { it.start }
        val wakes = entries.filter { it.kind == BabyLog.Kind.SLEEP && it.end in start until end }.map { it.end }
        val anyLogged = entries.any { it.start in start until end || it.end in start until end }
        if (!anyLogged) return null
        // A feed straight after waking is the same wake-up: count moments at least 30 minutes apart.
        var n = 0; var last: Long? = null
        (feeds + wakes).sorted().forEach { t -> if (last == null || t - last!! >= 30 * 60_000L) { n++; last = t } }
        return n
    }

    /** "Your mood is lower after rough nights": the person's own days, compared. Null until there's enough to say. */
    fun nightsInsight(moods: Map<String, Int>, wakesByDate: Map<String, Int>): String? {
        val rough = moods.filterKeys { (wakesByDate[it] ?: -1) >= 4 }.values
        val easier = moods.filterKeys { (wakesByDate[it] ?: 99) <= 2 }.values
        if (rough.size < 3 || easier.size < 3) return null
        val diff = easier.average() - rough.average()
        return when {
            diff >= 0.7 -> "Your mood is clearly lower after nights with 4 or more wake-ups. That's exhaustion, not failure: protecting one long stretch of sleep is likely to help you most."
            diff <= -0.5 -> "Rough nights don't seem to be what brings your mood down. If you're struggling, it's worth talking to someone about what is."
            else -> null
        }
    }

    /** How many of the last 14 days were "low" or worse, and whether that's worth acting on. */
    fun lowStreak(moods: Map<String, Int>, today: String): Int =
        (0 until 14).count { (moods[SeasonDates.plusDays(today, -it)] ?: 5) <= 2 }

    data class Shift(val who: String, val from: String, val to: String, val job: String)

    /**
     * Splits the night so each parent gets one protected stretch of about half the night. With breastfeeding, the
     * partner covers settling, diapers and bringing the baby, and a pumped or formula bottle covers one feed if
     * that's possible for them.
     */
    fun nightShifts(bedMin: Int, wakeMin: Int, breastfeeding: Boolean, me: String = "You", partner: String = "Your partner"): List<Shift> {
        val total = ((wakeMin - bedMin) + 1440) % 1440
        if (total < 240) return emptyList()
        val mid = (bedMin + total / 2) % 1440
        fun t(m: Int): String { val h = (m / 60) % 24; val mm = m % 60; return "%d:%02d %s".format(Locale.US, if (h % 12 == 0) 12 else h % 12, mm, if (h < 12) "am" else "pm") }
        return if (breastfeeding) listOf(
            Shift(partner, t(bedMin), t(mid), "Settles the baby and changes diapers; brings the baby to you only to feed (or gives a pumped bottle). You sleep."),
            Shift(me, t(mid), t(wakeMin), "Feeds and settles. Your partner sleeps, with earplugs if needed."),
        ) else listOf(
            Shift(me, t(bedMin), t(mid), "Every feed and diaper. Your partner sleeps in another room if possible."),
            Shift(partner, t(mid), t(wakeMin), "Every feed and diaper. You sleep, with the door closed."),
        )
    }

    /** The baby's well-child visits in the first six months, when US pediatricians screen mothers for depression (AAP). */
    fun nextCheckup(birth: String, today: String): Pair<String, Int>? {
        val age = runCatching { BabyLog.ageDays(birth, today) }.getOrNull() ?: return null
        if (age < 0) return null
        val visits = listOf("1-month" to 30, "2-month" to 61, "4-month" to 122, "6-month" to 183)
        return visits.firstOrNull { (_, d) -> d >= age - 7 }?.let { (label, d) -> label to (d - age) }
    }

    /** A plain summary of the self-checks and daily moods, for the person to show their doctor if they choose. */
    fun doctorSummary(checks: List<Postpartum.Check>, moods: Map<String, Int>, today: String): String = buildString {
        appendLine("HolySteps — how I've been feeling (self-reported, for my doctor)")
        appendLine()
        if (checks.isNotEmpty()) {
            appendLine("Mood self-checks (PHQ-9 depression, GAD-2 anxiety):")
            checks.sortedBy { it.date }.takeLast(8).forEach { c ->
                appendLine("• ${c.date}: PHQ-9 ${c.depression}/27, GAD-2 ${c.anxiety}/6" + if (c.selfHarm) " — answered above 'not at all' on the self-harm question" else "")
            }
            appendLine()
        }
        val recent = (0 until 28).mapNotNull { moods[SeasonDates.plusDays(today, -it)] }
        if (recent.isNotEmpty()) {
            appendLine("Daily mood, last 4 weeks (${recent.size} days logged): ${recent.count { it <= 2 }} days low or very low, ${recent.count { it >= 4 }} days good or great.")
        }
        if (checks.isEmpty() && recent.isEmpty()) appendLine("Nothing logged yet.")
    }

    // ── Content ──────────────────────────────────────────────────────────────

    val TASKS = listOf("Bring a meal", "Do a load of laundry", "Hold the baby so I can sleep", "Do a grocery run", "Clean up", "Drive to an appointment", "Sit with me", "Check in by text")

    fun askMessage(name: String, task: String): String =
        "Hi $name, I could really use a hand right now. Would you be able to ${task.replaceFirstChar { it.lowercase() }} this week? It would mean a lot."

    fun partnerMessage(role: Postpartum.Role): String = if (role == Postpartum.Role.MOM)
        "I'm having a really hard time and I don't want to keep it to myself. Can we talk tonight, just us?"
    else "I'm struggling more than I've let on since the baby came. Can we talk tonight?"

    /** How depression often looks in new dads and partners — rarely just "sad". */
    val DAD_SIGNS = listOf(
        "Snapping at people, short temper, or anger that feels out of proportion",
        "Working late, staying in the car, or finding reasons not to be home",
        "Drinking more, gaming or scrolling for hours to switch off",
        "Feeling numb, cut off, or like the baby isn't really yours to bond with",
        "Aches, headaches or stomach trouble with no clear cause",
        "Taking risks you wouldn't normally take",
    )
    const val DAD_NOTE = "About 1 in 10 new dads get depressed, and it's most likely 3 to 6 months after the birth, or when mom is struggling too. It's treatable, and getting help makes you a better dad, not a weaker one."

    data class Session(val id: String, val title: String, val blurb: String, val steps: List<String>)

    /** Five-minute sessions written to be read one-handed during a feed: one short step per screen. */
    val SESSIONS = listOf(
        Session("calm", "Calm in five", "Slow your body down, even with a baby in your arms.", listOf(
            "Let your shoulders drop. You don't have to fix anything in the next five minutes.",
            "Breathe in through your nose for a count of four.",
            "Breathe out slowly through your mouth for a count of six. A long breath out tells your body it's safe.",
            "Do that five more times. Count them on the baby's fingers if that helps.",
            "Notice the weight of the baby against you, and the warmth.",
            "Name one thing you can see, one you can hear, and one you can feel.",
            "You got through the last five minutes. That's enough for right now.",
        )),
        Session("bad_parent", "\"Am I a bad parent?\"", "For the guilt that shows up at 3 am.", listOf(
            "The fact that you're worried about being a good parent is a sign that you care. Bad parents don't ask this question.",
            "Notice the thought word for word. Maybe: \"I'm failing at this.\"",
            "Now add four words in front of it: \"I'm having the thought that I'm failing at this.\" It's a thought, not a fact.",
            "Ask: what would I say to a friend who was this tired and doing this much?",
            "Say that to yourself, out loud or in your head.",
            "Babies need a parent who is good enough, not perfect. Feeding, holding and showing up is good enough.",
        )),
        Session("scary_thoughts", "Scary thoughts", "Frightening thoughts about the baby getting hurt are very common.", listOf(
            "Many new parents get sudden, horrible thoughts: dropping the baby, the baby drowning, even hurting them. Most never say it out loud.",
            "These are called intrusive thoughts. They're common, and they scare you precisely because they're the opposite of what you want.",
            "Having the thought doesn't mean you'll act on it. People with these thoughts are usually extra careful.",
            "Don't argue with it or push it away hard. Notice it — \"there's that scary thought again\" — and let it pass, like a car going by.",
            "If they come often, upset you a lot, or you start avoiding the baby because of them, tell your doctor. It's very treatable.",
            "If you ever feel you might act on a thought, or you're seeing or hearing things others don't, call your local emergency number now.",
        )),
        Session("ground", "Right here, right now", "When everything feels like too much.", listOf(
            "Put both feet flat on the floor.",
            "Name five things you can see.",
            "Four things you can feel: the chair, your clothes, the baby's skin.",
            "Three things you can hear.",
            "Two things you can smell.",
            "One slow breath in, and a longer one out.",
            "This moment is hard, and it will pass. You don't have to get through the whole week right now, just this hour.",
        )),
    )

    fun session(id: String) = SESSIONS.firstOrNull { it.id == id }

    val CIRCLE_PROMPTS = listOf(
        "What's one thing that got you through this week?",
        "What's the hardest time of day for you right now?",
        "What do you wish someone had told you before the baby came?",
        "How are you sleeping, honestly?",
        "What's one small thing someone did that really helped?",
        "What do you miss about life before the baby, and is it okay to say that?",
        "Who do you talk to when it gets hard?",
        "What's one thing you're proud of this week, however small?",
        "How has your relationship with your partner changed since the baby?",
        "What's something you need but haven't asked for?",
        "What's a moment with your baby you want to remember?",
        "What helps you feel like yourself again, even for ten minutes?",
    )
}
