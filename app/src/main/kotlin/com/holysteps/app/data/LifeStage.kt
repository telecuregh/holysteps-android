package com.holysteps.app.data

import java.util.Calendar

// ═══════════════════════════════════════════════════════════════════════════════
// Life stage — decides whether the cycle tracker applies at all.
//
// A woman who has been through menopause has no cycle to track, so showing her
// period predictions, a fertile window and "luteal phase" tips is both useless
// and alienating. POSTMENOPAUSE replaces the Cycle tab with the Vitality tab
// (strength, bone and heart health, balance, sleep, and a faith track for this
// season). PERIMENOPAUSE keeps cycle tracking — periods still happen — but adds
// perimenopause symptoms and is honest that predictions are less reliable.
// Men are unaffected: they never see the cycle tracker.
// ═══════════════════════════════════════════════════════════════════════════════

enum class LifeStage(val label: String, val emoji: String, val description: String) {
    CYCLING(
        "I have periods", "🌸",
        "Regular or irregular — your plan syncs to your cycle"
    ),
    PERIMENOPAUSE(
        "My periods are changing", "🌗",
        "Perimenopause — cycles shifting, maybe hot flashes or poorer sleep"
    ),
    POSTMENOPAUSE(
        "My periods have stopped", "🌿",
        "Menopause — 12 months or more without a period. No cycle tracking; a plan built for this season instead"
    )
}

/** True for women who still have a cycle to track (cycling or perimenopause). */
fun AppState.tracksCycle(): Boolean =
    user.gender == UserGender.FEMALE && user.lifeStage != LifeStage.POSTMENOPAUSE

/** True when the cycle tracker applies AND a period start has been logged, so the
 *  computed phase is real rather than the placeholder day-1 default. */
fun AppState.hasCycleData(): Boolean = tracksCycle() && user.lastPeriodStart.isNotBlank()

fun AppState.isPostMenopause(): Boolean =
    user.gender == UserGender.FEMALE && user.lifeStage == LifeStage.POSTMENOPAUSE

fun AppState.isPerimenopause(): Boolean =
    user.gender == UserGender.FEMALE && user.lifeStage == LifeStage.PERIMENOPAUSE

/**
 * One honest line describing the user's current body rhythm, for AI prompts and
 * anywhere a single label is needed. Never claims a cycle phase the app doesn't
 * actually know (no period logged yet) or one that doesn't exist (post-menopause).
 */
fun AppState.bodyRhythmLabel(): String = bodyRhythmLabelOrNull() ?: "Not set"

internal fun AppState.bodyRhythmLabelOrNull(): String? = when {
    user.gender == UserGender.MALE -> "${mensPhase.label} (today's readiness from his own sleep and activity)"
    isPostMenopause() -> "Post-menopause — ${vitalityFocusFor(todayDayOfWeek()).label} day"
    user.cycleGoal == CycleGoal.PREGNANT -> pregnancyDue.takeIf { it.length == 10 }
        ?.let { runCatching { CycleSigns.weekFromDue(it, todayString()) }.getOrNull() }
        ?.let { "Pregnancy — week $it" } ?: "Pregnancy"
    user.cycleGoal == CycleGoal.POSTPARTUM -> "Postpartum recovery"
    // Says nothing about why: this line can reach the smart features.
    PregnancyLoss.pausing -> "Cycle tracking paused — keep today gentle"
    hasCycleData() -> buildString {
        append("${cyclePhase.label} phase, cycle day $currentCycleDay")
        if (isPerimenopause()) append(" (perimenopause — cycles may be irregular)")
    }
    user.gender == UserGender.FEMALE -> "Cycle not logged yet"
    else -> null
}

/** A one-line, rhythm-appropriate movement tip for AI context. */
fun AppState.bodyRhythmTip(): String = when {
    user.gender == UserGender.MALE -> mensPhase.tip
    isPostMenopause() -> vitalityFocusFor(todayDayOfWeek()).description
    user.cycleGoal == CycleGoal.PREGNANT -> "Use pregnancy-safe movement cleared by your prenatal care team and go by how you feel today."
    user.cycleGoal == CycleGoal.POSTPARTUM -> "Recovery comes first: rest, short easy walks when comfortable, and follow your postpartum care team's advice."
    PregnancyLoss.pausing -> "Rest first. Short, easy walks when you feel ready."
    hasCycleData() -> phasePlan(cyclePhase).move
    else -> "Steady, moderate movement — log a period start to sync the plan to the cycle."
}

fun todayDayOfWeek(): Int = Calendar.getInstance().get(Calendar.DAY_OF_WEEK)

// ── Post-menopause weekly rhythm ─────────────────────────────────────────────
// Without a hormonal cycle to follow, the plan follows a weekly training rhythm
// built on the US Physical Activity Guidelines for adults: muscle-strengthening
// on 2+ days, ~150 minutes of moderate aerobic activity a week, and balance
// training for fall prevention — plus a proper rest day.
enum class VitalityFocus(val label: String, val emoji: String, val description: String) {
    STRENGTH("Strength", "🏋️",
        "Strength day — muscle and bone respond to regular, progressive loading."),
    CARDIO("Heart", "❤️",
        "Heart day — a steady brisk walk or ride counts toward your 150 weekly minutes."),
    BALANCE("Balance", "🦩",
        "Balance day — short balance drills are one of the best ways to prevent falls."),
    INTERVALS("Intervals", "⚡",
        "Interval day — short bursts of brisk effort with easy recovery between."),
    NATURE("Outdoors", "🌳",
        "Outdoor day — a longer, easy walk in daylight helps sleep, mood and bones."),
    RESTORE("Restore", "🌙",
        "Rest day — gentle stretching and real rest so you recover and come back stronger.")
}

fun vitalityFocusFor(dayOfWeek: Int): VitalityFocus = when (dayOfWeek) {
    Calendar.MONDAY, Calendar.THURSDAY -> VitalityFocus.STRENGTH
    Calendar.TUESDAY -> VitalityFocus.CARDIO
    Calendar.WEDNESDAY -> VitalityFocus.BALANCE
    Calendar.FRIDAY -> VitalityFocus.INTERVALS
    Calendar.SATURDAY -> VitalityFocus.NATURE
    else -> VitalityFocus.RESTORE
}

const val VITALITY_STRENGTH_TARGET = 2        // muscle-strengthening days / week
const val VITALITY_BALANCE_TARGET = 3         // balance sessions / week
const val VITALITY_ACTIVE_MINUTES_TARGET = 150 // moderate aerobic minutes / week

// ── Symptoms ───────────────────────────────────────────────────────────────────
const val POSTMENOPAUSE_BLEEDING = "🩸 Bleeding or spotting"

val MENOPAUSE_SYMPTOMS = listOf(
    "🔥 Hot flashes", "💦 Night sweats", "🌙 Poor sleep", "🦴 Joint aches",
    "🌫️ Brain fog", "😰 Anxious", "😢 Low mood", "😤 Irritable",
    "😴 Fatigue", "🤕 Headache", "💓 Racing heart", "🚻 Bladder leaks",
    "🌵 Dryness / discomfort", "⚖️ Weight changes", "✨ Feeling good", "😊 Calm & steady"
)

/** Added to the regular cycle symptom list for women in perimenopause. */
val PERIMENOPAUSE_SYMPTOMS = listOf(
    "🔥 Hot flashes", "💦 Night sweats", "🌫️ Brain fog", "🦴 Joint aches",
    "🩸 Heavier or longer period", "🔵 Skipped or late period"
)

/**
 * Practical, non-diagnostic care for a logged menopause / perimenopause symptom.
 * Every tip that touches a warning sign says plainly when to see a doctor.
 */
fun menopauseSymptomCare(symptom: String, faith: Boolean = true): String? = when {
    "Bleeding" in symptom ->
        "Any bleeding after menopause should be checked by a doctor — it's usually something simple, but it always needs a look. Please call your doctor's office this week."
    "Hot flashes" in symptom ->
        "Dress in layers, keep cold water nearby, and notice triggers (alcohol, caffeine, spicy food, hot drinks, stress). Slow breathing — about 6 breaths a minute — can take the edge off. If they're disrupting life, ask your doctor about treatment options."
    "Night sweats" in symptom ->
        "Keep the bedroom cool, use breathable sheets, and have a change of nightclothes ready. Skipping alcohol in the evening often helps."
    "Poor sleep" in symptom ->
        "Same wake time every day, daylight early, caffeine before noon only, and a cool dark room. Try the Night Sweats Sleep Reset in ${if (faith) "Sanctuary" else "Stillness sessions"} tonight."
    "Joint aches" in symptom ->
        "Gentle movement usually helps more than rest — try today's mobility or a warm shower first. See your doctor if a joint is swollen, red, or hot."
    "Brain fog" in symptom ->
        "Very common in this transition and often improves. Sleep, movement, and writing things down help. Talk to your doctor if it's getting steadily worse."
    "Racing heart" in symptom ->
        "Palpitations can come with hot flashes, but get new or frequent ones checked. Chest pain, fainting, or shortness of breath means call your local emergency number."
    "Bladder leaks" in symptom ->
        "Very common and very treatable: daily pelvic floor exercises help most women within a few months. A pelvic floor physical therapist can make a big difference."
    "Dryness" in symptom ->
        "Common, and nothing to be embarrassed about — over-the-counter moisturizers help, and your doctor has effective treatments."
    "Low mood" in symptom || "Anxious" in symptom ->
        "Hormone shifts can affect mood. Reach out to someone you trust and get outside today. If it lasts two weeks or more, talk to your doctor — and if you ever feel unsafe, call your local emergency number or a crisis line where you live."
    "Fatigue" in symptom ->
        "Short daylight walks and protein at breakfast help steady energy. Fatigue that doesn't lift with rest is worth a check-up (thyroid and iron are easy tests)."
    "Weight changes" in symptom ->
        "Muscle loss slows metabolism in this season — strength training twice a week and protein at every meal are the two biggest levers."
    else -> null
}

// ── Vitality pillars (rotating daily tips) ───────────────────────────────────
data class VitalityPillar(val title: String, val emoji: String, val why: String, val tips: List<String>)

val VITALITY_PILLARS = listOf(
    VitalityPillar(
        "Bone strength", "🦴",
        "Bone loss speeds up in the years around menopause as estrogen falls. Loading your bones is how you push back.",
        listOf(
            "Strength-train twice a week — your bones respond to load, not just movement.",
            "Weight-bearing beats seated: walking, stairs, and step-ups all count.",
            "Calcium from food first — yogurt, milk, sardines, tofu, leafy greens.",
            "Vitamin D matters for absorbing calcium — ask your doctor whether you need a test.",
            "Protein at every meal helps protect the muscle that protects your bones.",
            "Ask your doctor if a bone density scan (DEXA) is right for you."
        )
    ),
    VitalityPillar(
        "Heart health", "❤️",
        "Heart disease risk rises after menopause. Regular moderate activity is one of the most protective habits there is.",
        listOf(
            "Aim for 150 minutes of brisk activity a week — 30 minutes, 5 days, or whatever fits.",
            "Brisk means you can talk but not sing.",
            "Know your numbers: blood pressure, cholesterol, and blood sugar.",
            "Fill half your plate with vegetables and fruit.",
            "Swap one salty snack for nuts or fruit today."
        )
    ),
    VitalityPillar(
        "Balance & mobility", "🦩",
        "Balance is a skill that fades without practice — and practicing it is one of the best ways to prevent falls.",
        listOf(
            "Stand on one foot while brushing your teeth (hold the counter).",
            "Walk heel-to-toe down the hallway once a day.",
            "Rise from a chair without using your hands — slowly.",
            "Keep floors clear and add night lights on the path to the bathroom.",
            "Ankle circles and calf raises keep the base of your balance strong."
        )
    ),
    VitalityPillar(
        "Sleep", "🌙",
        "Night sweats and early waking are common. A few habits make a real difference.",
        listOf(
            "Keep the bedroom cool — around 65°F is a good starting point.",
            "Same wake-up time every day, even after a rough night.",
            "Get daylight within an hour of waking.",
            "Caffeine before noon only; skip alcohol in the evening.",
            "Can't sleep after 20 minutes? Get up, read something calm, and try again."
        )
    ),
    VitalityPillar(
        "Mind & purpose", "🧠",
        "This season brings wisdom worth sharing. Purpose and connection are good for the brain and the heart.",
        listOf(
            "Learn something new this week — a language, an instrument, a recipe.",
            "Call a friend instead of texting.",
            "Who could you encourage or mentor this month?",
            "Write down one thing you know now that you wish you'd known at 30.",
            "Volunteer an hour — service is good medicine."
        )
    )
)

val VITALITY_NOURISH = listOf(
    "Protein at breakfast — eggs, Greek yogurt, or cottage cheese — steadies energy all morning.",
    "Add a calcium food to lunch: yogurt, cheese, tofu, or a glass of milk.",
    "Salmon or sardines twice a week give you protein, omega-3s, and vitamin D.",
    "Beans and lentils: fiber, protein, and they keep blood sugar steady.",
    "A handful of nuts beats chips — heart-healthy fats and protein.",
    "Leafy greens tonight — kale, collards, or bok choy bring calcium too.",
    "Drink water through the day; hot flashes and night sweats use up fluid.",
    "Go easy on alcohol — it worsens hot flashes and sleep for many women."
)

// ── Wisdom Season: a faith track for this stage of life (WEB, public domain) ──
/** [paraphrase] = true when [verse] summarizes a passage rather than quoting it —
 *  the UI must not show those in quotation marks. Quotations are WEB (public domain). */
data class WisdomReflection(
    val reference: String,
    val verse: String,
    val reflection: String,
    val prompt: String,
    val paraphrase: Boolean = false
)

val WISDOM_SEASON = listOf(
    WisdomReflection(
        "Psalm 92:14", "They will still produce fruit in old age. They will be full of sap and green,",
        "God does not retire you. The fruit of this season — patience, perspective, a steady faith tested by years — is fruit younger believers are hungry for.",
        "What fruit is God growing in me in this season?"
    ),
    WisdomReflection(
        "Isaiah 46:4", "Even to old age I am he, and even to gray hairs I will carry you. I have made, and I will bear. Yes, I will carry, and will deliver.",
        "The God who carried you through every earlier season has not changed His grip. Your body is changing; His faithfulness isn't.",
        "Where has God carried me that I can thank Him for today?"
    ),
    WisdomReflection(
        "Psalm 71:18", "Yes, even when I am old and gray-haired, God, don't forsake me, until I have declared your strength to the next generation, your might to everyone who is to come.",
        "Your story of God's faithfulness is meant to be passed on. Someone younger needs to hear how you got through.",
        "Who in the next generation could I share my story with this week?"
    ),
    WisdomReflection(
        "Proverbs 31:25", "Strength and dignity are her clothing. She laughs at the time to come.",
        "Not fear of the future — laughter. Strength and dignity aren't about a younger body; they're what you wear when you trust God with what's ahead.",
        "What about the future can I hand to God today so I can laugh instead of worry?"
    ),
    WisdomReflection(
        "2 Corinthians 4:16", "Therefore we don't faint, but though our outward person is decaying, yet our inward person is renewed day by day.",
        "Paul is honest that the body ages. He's just as honest that the inner life can grow stronger every single day.",
        "How has my inner life grown even as my body has changed?"
    ),
    WisdomReflection(
        "Ecclesiastes 3:1", "For everything there is a season, and a time for every purpose under heaven:",
        "This season has its own purposes — not a lesser version of the last one. Ask God what this one is for.",
        "What might God's purpose be for this particular season of my life?"
    ),
    WisdomReflection(
        "Titus 2:3–5", "Older women are called to teach what is good and to encourage the younger women.",
        "Scripture gives the women of this season a calling: to encourage and train the next generation. Your experience is a ministry.",
        "Is there a younger woman I could encourage, pray for, or invite for coffee?",
        paraphrase = true
    ),
    WisdomReflection(
        "Luke 2:36–38", "Anna, a prophetess of great age, never left the temple, serving God with fasting and prayer night and day.",
        "Anna was among the first to recognize Jesus — after decades of faithful prayer. Long faithfulness sees what others miss.",
        "What have I been faithfully praying about for years — and can I keep going?",
        paraphrase = true
    )
)

// ── Partner coaching tips without a cycle ────────────────────────────────────
// Only this derived sentence is ever shared with a partner — never symptoms.
val MENOPAUSE_PARTNER_TIPS = listOf(
    "Sleep can be rough in this season — let her sleep in when you can, and keep the bedroom cool.",
    "If she seems warm or flushed, a fan or a cold glass of water says \"I see you\" without a word.",
    "Ask her to join you for a walk — movement helps mood and sleep, and the company helps more.",
    "Strength training matters a lot for her bones now. Offer to be her workout partner this week.",
    "Mood can swing with hormone changes. Listening without fixing is the most helpful thing today.",
    "Plan something to look forward to together — a trip, a class, a new restaurant.",
    "Tell her one specific thing you admire about who she's become. It lands more than you'd think."
)

val GENERAL_PARTNER_TIPS = listOf(
    "Ask her how her day is really going — and put your phone down while she answers.",
    "Take one thing off her plate today without being asked.",
    "Suggest a short walk together after dinner.",
    "Pray for her by name today, and tell her you did.",
    "Notice something she did well this week and say it out loud."
)

// ── Check-in symptom options per person ───────────────────────────────────────
val CYCLE_CHECKIN_SYMPTOMS = listOf(
    "😣 Cramps", "😴 Tired", "🌊 Bloating", "🤕 Headache", "😤 Irritable", "😢 Low mood",
    "😰 Anxious", "🍫 Cravings", "💧 Acne", "🌸 Tender breasts", "🔙 Back pain", "😵 Nausea",
    "🌙 Poor sleep", "✨ Energetic", "😊 Happy", "💗 High libido"
)

val MEN_CHECKIN_SYMPTOMS = listOf(
    "😴 Tired", "🤕 Headache", "🔙 Back pain", "💪 Sore muscles", "😰 Stressed",
    "😤 Irritable", "🌙 Poor sleep", "🤒 Run down", "✨ Energetic", "😊 Happy"
)

/** The symptom chips that make sense for this person in the daily check-in. */
fun AppState.checkInSymptomOptions(): List<String> = when {
    user.gender == UserGender.MALE -> MEN_CHECKIN_SYMPTOMS
    isPostMenopause() -> MENOPAUSE_SYMPTOMS + POSTMENOPAUSE_BLEEDING
    isPerimenopause() -> (CYCLE_CHECKIN_SYMPTOMS + PERIMENOPAUSE_SYMPTOMS).distinct()
    user.gender == UserGender.FEMALE -> CYCLE_CHECKIN_SYMPTOMS
    else -> MEN_CHECKIN_SYMPTOMS
}

/** Human label for a stored rhythm key (CyclePhase / MensPhase / VitalityFocus name). */
fun rhythmDisplay(key: String): Pair<String, String> {
    CyclePhase.values().firstOrNull { it.name == key }?.let { return it.emoji to "${it.label} phase" }
    MensPhase.values().firstOrNull { it.name == key }?.let { return it.emoji to it.label }
    VitalityFocus.values().firstOrNull { it.name == key }?.let { return it.emoji to "${it.label} day" }
    return "•" to key
}


// ── Her season: one picker for life stage and cycle goal, plus age-aware content ─────────

/** What a woman picks in Profile › Life stage. Each maps to the life stage and, where it matters, the cycle goal. */
enum class Season(val label: String, val emoji: String, val description: String, val stage: LifeStage, val goal: CycleGoal?) {
    PERIODS("I have periods", "🌸", "Regular or irregular — your plan follows your cycle", LifeStage.CYCLING, CycleGoal.TRACK),
    CONCEIVE("Trying to get pregnant", "👶", "Fertile-window tracking and encouragement while you wait", LifeStage.CYCLING, CycleGoal.CONCEIVE),
    PREGNANT("Pregnant", "🤰", "Week-by-week notes and pregnancy-safe movement; no period predictions", LifeStage.CYCLING, CycleGoal.PREGNANT),
    POSTPARTUM("Just had a baby", "🍼", "Gentle recovery, rest and mood check-ins for the months after birth", LifeStage.CYCLING, CycleGoal.POSTPARTUM),
    PERIMENOPAUSE("My periods are changing", "🌗", "Perimenopause — shifting cycles, hot flashes or poorer sleep", LifeStage.PERIMENOPAUSE, null),
    MENOPAUSE("My periods have stopped", "🌿", "Menopause — no cycle tracking; a plan built for this season", LifeStage.POSTMENOPAUSE, null);

    val isMenopause: Boolean get() = stage != LifeStage.CYCLING
}

fun AppState.season(): Season = when {
    user.lifeStage == LifeStage.POSTMENOPAUSE -> Season.MENOPAUSE
    user.lifeStage == LifeStage.PERIMENOPAUSE -> Season.PERIMENOPAUSE
    user.cycleGoal == CycleGoal.CONCEIVE -> Season.CONCEIVE
    user.cycleGoal == CycleGoal.PREGNANT -> Season.PREGNANT
    user.cycleGoal == CycleGoal.POSTPARTUM -> Season.POSTPARTUM
    else -> Season.PERIODS
}

/** Age from the optional birth year; null when it wasn't given. */
fun AppState.age(): Int? = user.birthYear.takeIf { it > 1900 }?.let { Calendar.getInstance().get(Calendar.YEAR) - it }

/** Age-aware: menopause topics stay out of the way for younger women unless she picked them or asked to see everything. */
fun AppState.showsMenopauseContent(): Boolean =
    user.showAllContent || isPerimenopause() || isPostMenopause() || (age()?.let { it >= MENOPAUSE_TOPICS_FROM_AGE } ?: true)

/** Perimenopause can start in the late 30s; under 35 it is rare, so the topics wait until she asks for them. */
const val MENOPAUSE_TOPICS_FROM_AGE = 35

/** The seasons offered to her in the picker: menopause seasons are kept back under 35 unless already chosen. */
fun AppState.seasonsOffered(): List<Season> =
    Season.values().filter { !it.isMenopause || showsMenopauseContent() || season() == it }
