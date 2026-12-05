package com.holysteps.app.data

// ── Gender ────────────────────────────────────────────────────────────────────
enum class UserGender { FEMALE, MALE, UNSET }

// ── Display theme — persisted preference, read by HolyStepsTheme at the root ──
/** GOLD is the dark theme dressed in black-and-gold glass. NAVY is the same glass over deep navy, with a gold ribbon.
 *  BRONZE is smoky glass over warm black, with a soft bronze fold.
 *  PEARL is the light theme with white glass cards over pearl panes and a warm glow. */
enum class ThemeMode {
    DARK, LIGHT, GOLD, NAVY, BRONZE, PEARL, SEA,
    /** Flagship Executive Redesign — Dark Canvas v4.0 (deep navy #131B2B + frosted glass + gold). */
    CANVAS_DARK,
    /** Flagship Executive Redesign — Light Canvas v4.5 (soft cool ivory + white frosted glass). */
    CANVAS_LIGHT,
}

// ── Men's daily modes, set by MensReadiness from his own sleep, heart and steps (no weekday or hormone rule) ──
enum class MensPhase(
    val label: String,
    val emoji: String,
    val colorHex: String,
    val tip: String,
    /** Larger content pools — [moveIdeasToday]/[nourishTipsToday]/[mindsetTipToday]
     *  rotate a fresh daily slice so the Move/Nourish card doesn't feel static. */
    val moveIdeasPool: List<String>,
    val nourishTipsPool: List<String>,
    val mindsetTipPool: List<String>
) {
    PEAK(
        "Peak Drive", "⚡", "#10B981",
        "Your sleep and recovery look good: a fine day for a harder workout, a longer walk or your biggest task.",
        moveIdeasPool = listOf(
            "Heaviest lifting session of the week",
            "Push for your longest or fastest walk/run",
            "Interval training: a good day for your hardest session",
            "Tackle the physically demanding task you've been putting off",
            "A sport or activity that pushes your top-end speed",
            "Add an extra set or rep to your usual routine today",
            "Race a personal best — pace, distance, or weight"
        ),
        nourishTipsPool = listOf(
            "Protein with every meal to support harder training",
            "Don't skimp on carbs — you need the fuel for intensity",
            "Hydrate well before and after harder sessions",
            "A real breakfast today — you'll need the fuel early",
            "Electrolytes if today's session runs long or hot",
            "Don't let a big training day turn into a big skipped-meal day"
        ),
        mindsetTipPool = listOf(
            "Use today's good energy for the task you'd normally avoid.",
            "Spend today's energy on your hardest priority, not just your busiest one.",
            "This is the day to have the conversation you've been putting off.",
            "Peak energy doesn't last — use it on purpose, not just on autopilot."
        )
    ),
    BUILD(
        "Build Mode", "💪", "#F59E0B",
        "A steady day. Keep your usual routine, build your step streak and repeat what worked yesterday.",
        moveIdeasPool = listOf(
            "Repeat a workout that worked well earlier this week",
            "Steady-pace walk or run — consistency over intensity",
            "Moderate strength session at the same weights as last time",
            "Stack one small new habit on top of an existing one",
            "A workout that's easy to repeat tomorrow, not just today",
            "Keep today's session short but don't skip it",
            "Trade intensity for consistency — show up at the same time as usual"
        ),
        nourishTipsPool = listOf(
            "Keep meals consistent and simple — repeatable beats perfect",
            "Batch-prep something today to make tomorrow easier",
            "Steady hydration through the day, not just around workouts",
            "Same meal times as yesterday — rhythm matters more than variety this phase",
            "Keep a protein source on hand for when you don't feel like cooking",
            "Don't let a busy day turn into a skipped-meal day"
        ),
        mindsetTipPool = listOf(
            "This is a maintenance phase — discipline matters more than intensity.",
            "Boring and consistent beats exciting and occasional.",
            "Repeat what worked yesterday instead of reinventing today.",
            "Small, steady reps build the week — don't overthink it."
        )
    ),
    REST(
        "Active Rest", "🌙", "#8B5CF6",
        "Your body shows some strain (short sleep, a higher resting heart rate or a big day yesterday). Keep it easy: gentle walks, mobility, good sleep.",
        moveIdeasPool = listOf(
            "Easy walk, no pace targets",
            "Mobility work — hips, shoulders, lower back",
            "Light stretching or foam rolling before bed",
            "An extra rest day is a win today, not a loss",
            "A slow bike ride or swim instead of a hard session",
            "Gentle yoga or breathing work to wind the week down",
            "Just move enough to stay loose — nothing performance-driven"
        ),
        nourishTipsPool = listOf(
            "Prioritize sleep-supporting foods — skip heavy, late meals",
            "Protein and carbs after training help your muscles recover",
            "Ease off caffeine later in the day",
            "Hydrate well — recovery runs on water as much as rest",
            "A lighter dinner tonight if you're winding down",
            "Protein still matters on rest days — don't skip it entirely"
        ),
        mindsetTipPool = listOf(
            "Recovery is training too — protect your sleep tonight.",
            "Listen more than you speak today.",
            "A quiet night in is a legitimate plan, not a consolation prize.",
            "Give yourself permission to do less today — it's part of the plan."
        )
    ),
    RESET(
        "Reset Day", "🔄", "#F43F5E",
        "Several signs point to rest. Prioritize sleep, keep movement gentle, and spend time with people you love.",
        moveIdeasPool = listOf(
            "Walk with no goal other than being outside",
            "Play — a sport or game that doesn't feel like training",
            "A full rest day if your body is asking for it",
            "Light movement with family or friends over solo training",
            "A hike or outdoor activity with no pace pressure",
            "Stretch and reset before the week ahead",
            "Whatever movement sounds fun today — let that decide it"
        ),
        nourishTipsPool = listOf(
            "Cook something you enjoy, not just something efficient",
            "Share a meal with people you care about if you can",
            "Don't overthink food today — keep it low-pressure",
            "Prep one thing today that makes Monday easier",
            "Hydrate well heading into the new week",
            "A relaxed, unhurried meal beats a rushed, perfect one"
        ),
        mindsetTipPool = listOf(
            "Plan next week's priorities today, while your mind is clear.",
            "Real rest today pays off as better energy in the days ahead.",
            "Reflect before you plan — what actually worked this week?",
            "Protect today's downtime; the week will ask for output again soon enough."
        )
    );

}

/**
 * Today's mode for men, from his own data, never from the weekday: last night's sleep (watch, or how he rated it in
 * the check-in), resting heart rate and heart rate variability against his own usual (when a ring or watch shares
 * them), yesterday's steps against his own 7-day average, and today's energy. Men have no weekly hormone cycle, so
 * nothing here claims one. With no data at all it says so and stays on a steady day. Pure, unit-tested.
 */
object MensReadiness {
    data class Input(
        val sleepMin: Int? = null, val sleepRated: String? = null, val energy: Int? = null,
        val rhr: Int? = null, val rhrBaseline: Int? = null, val hrv: Int? = null, val hrvBaseline: Int? = null,
        val stepsYesterday: Int? = null, val stepsAvg7: Int? = null,
    )
    data class Read(val phase: MensPhase, val reasons: List<String>, val hasData: Boolean)

    fun read(i: Input): Read {
        val strain = ArrayList<String>(); val good = ArrayList<String>()
        when {
            i.sleepMin != null && i.sleepMin in 60..960 -> when {
                i.sleepMin < 6 * 60 -> strain += "Short sleep last night (${i.sleepMin / 60}h ${i.sleepMin % 60}m)."
                i.sleepMin >= 7 * 60 -> good += "A full night's sleep (${i.sleepMin / 60}h ${i.sleepMin % 60}m)."
            }
            i.sleepRated == "poor" -> strain += "You said you slept poorly."
            i.sleepRated == "great" -> good += "You said you slept well."
        }
        if (i.rhr != null && i.rhrBaseline != null && i.rhrBaseline > 0) {
            if (i.rhr >= i.rhrBaseline + 5) strain += "Resting heart rate ${i.rhr - i.rhrBaseline} bpm above your usual."
            else if (i.rhr <= i.rhrBaseline) good += "Resting heart rate at or below your usual."
        }
        if (i.hrv != null && i.hrvBaseline != null && i.hrvBaseline > 0) {
            if (i.hrv <= i.hrvBaseline * 0.85) strain += "Heart rate variability below your usual."
            else if (i.hrv >= i.hrvBaseline) good += "Heart rate variability at or above your usual."
        }
        val bigDay = i.stepsYesterday != null && i.stepsAvg7 != null && i.stepsAvg7 > 0 && i.stepsYesterday >= i.stepsAvg7 * 1.5
        if (bigDay) strain += "Yesterday was a big day: ${i.stepsYesterday} steps, well above your usual."
        if (i.energy != null) { if (i.energy <= 2) strain += "You said your energy is low."; if (i.energy >= 4) good += "You said your energy is good." }
        val has = strain.isNotEmpty() || good.isNotEmpty() || i.sleepMin != null || i.rhr != null || i.stepsYesterday != null || i.energy != null
        val phase = when {
            strain.size >= 2 -> MensPhase.RESET
            strain.size == 1 -> MensPhase.REST
            good.size >= 2 -> MensPhase.PEAK
            else -> MensPhase.BUILD
        }
        val reasons = (strain + good).ifEmpty {
            listOf(if (has) "Nothing stands out today." else "Check in, or connect a ring or watch, and today's mode will follow your own sleep, heart and steps.")
        }
        return Read(phase, reasons, has)
    }

    /** From the app's own logs and (if connected) the ring or watch. */
    fun today(stepHistory: Map<String, Int>, checkIns: List<DailyCheckIn>, today: String): Read {
        val w = runCatching { com.holysteps.app.health.HealthSync.ui.value.snapshot }.getOrNull()
        val ci = checkIns.lastOrNull { it.date == today }
        val yesterday = SeasonDates.plusDays(today, -1)
        val week = (2..8).mapNotNull { stepHistory[SeasonDates.plusDays(today, -it)] }.filter { it > 0 }
        return read(Input(
            sleepMin = w?.sleepByDay?.get(today) ?: w?.sleep?.minutes?.takeIf { w.sleepByDay.isEmpty() },
            sleepRated = ci?.sleep?.takeIf { it.isNotBlank() }, energy = ci?.energy?.takeIf { it in 1..5 },
            rhr = w?.restingHr, rhrBaseline = w?.restingHrBaseline, hrv = w?.hrvMs, hrvBaseline = w?.hrvBaseline,
            stepsYesterday = stepHistory[yesterday]?.takeIf { it > 0 }, stepsAvg7 = week.takeIf { it.size >= 3 }?.average()?.toInt(),
        ))
    }
}

/** Today's rotated slice of this phase's move ideas — see [dailyRotation]. */
fun MensPhase.moveIdeasToday(daySeed: Int = todayEpochDay()): List<String> = dailyRotation(moveIdeasPool, 4, daySeed)
/** Today's rotated slice of this phase's nourish tips — see [dailyRotation]. */
fun MensPhase.nourishTipsToday(daySeed: Int = todayEpochDay()): List<String> = dailyRotation(nourishTipsPool, 3, daySeed)
/** Today's single rotated mindset tip for this phase — see [dailyPick]. */
fun MensPhase.mindsetTipToday(daySeed: Int = todayEpochDay()): String = dailyPick(mindsetTipPool, daySeed)

// ── Subscription plans ────────────────────────────────────────────────────────
enum class SubscriptionPlan(
    val displayName: String,
    val billingPeriod: String,
    val savingsBadge: String,
    val skuId: String
) {
    MONTHLY(
        displayName    = "Monthly",
        billingPeriod  = "Billed monthly",
        savingsBadge   = "",
        skuId          = "holysteps_premium_monthly"
    ),
    ANNUAL(
        displayName    = "1 Year",
        billingPeriod  = "Billed yearly · Save 17%",
        savingsBadge   = "POPULAR",
        skuId          = "holysteps_premium_annual"
    ),
    TWO_YEAR(
        displayName    = "2 Years",
        billingPeriod  = "Billed every 2 years · Save 32%",
        savingsBadge   = "BEST VALUE",
        skuId          = "holysteps_premium_2yr"
    )
}

// ── Paywall trigger reason ────────────────────────────────────────────────────
enum class PaywallReason {
    AI_CHAT_LIMIT,
    PREMIUM_DEVOTIONAL,
    PREMIUM_AUDIO,
    JOURNAL_LIMIT,
    CYCLE_EXPORT,
    PREMIUM_JOURNEY,
    PREMIUM_VERSES,
    CYCLE_INSIGHTS,
    ADAPTIVE_COACH,
    CAMERA_FORM_COACH,
    REAL_STAKES_CHALLENGE,
    FAMILY_RELAY,
    PARTNER_COACHING,
    TRENDS,
    HABIT_CIRCLES,
    HABIT_CIRCLE_LIMIT,
    SANCTUARY,
    WALK_PLUS,
    WALK_AI_CHECK,
    LIVE_ROOMS,
    /** Sleep and heart from a ring or watch (steps from one are free). */
    WEARABLE_INSIGHTS,
    MENS_HEALTH,
    /** The rest of the Men's / Women's Mental Health audio (sessions, Bible stories, talks). */
    MENS_MIND_AUDIO,
    WOMEN_MIND_AUDIO,
    /** A prayer (or kind wish) for each place you pass. */
    PRAYER_WALK_MAP,
    /** Listening to the Bible read aloud (after the free two-verse preview). */
    BIBLE_AUDIO,
    /** The baby tracker, for someone with no baby records on this phone yet. */
    BABY_TRACKER,
    /** The body & energy log, for someone who hasn't started one yet. */
    BODY_ENERGY,
    HYMNS,
    /** Highlighting a verse, writing a note on one, or making a verse image. */
    BIBLE_NOTES,
    /** Joining or starting a group, or anything done with other people: any plan. */
    CREATE_GROUP,
    /** A church: Complete (all four plans), or a seat on a church's plan. */
    CHURCH,
    GENERIC
}

// ── Chat ──────────────────────────────────────────────────────────────────────
data class ChatMessage(
    val id: String,
    val role: String,          // "user" or "assistant"
    val content: String,
    val timestampMs: Long = System.currentTimeMillis()
)

// ── Adaptive Coach memory ──────────────────────────────────────────────────────
// A specific stressor the user has personally named to their coach (free text,
// "exam next week", "new job stress") — this is what makes the plan adaptive
// instead of a canned script. Kept short-lived (last few only); the user can
// remove any entry.
data class NamedStressor(val id: String, val text: String, val loggedMs: Long)

// ── Journal ───────────────────────────────────────────────────────────────────
data class JournalEntry(
    val id: String,
    val dateKey: String,       // "yyyy-MM-dd"
    val text: String,
    val aiReflection: String,  // AI-generated scripture + encouragement
    val timestampMs: Long = System.currentTimeMillis()
)

// ── Devotional ────────────────────────────────────────────────────────────────
data class DevotionalDay(
    val day: Int,
    val title: String,
    val scripture: String,
    val reference: String,
    val body: String,
    val prayer: String,
    val challenge: String
)

// ── Audio Prayer ──────────────────────────────────────────────────────────────
data class AudioSession(
    val id: String,
    val title: String,
    val durationSeconds: Int,
    val scriptText: String,     // Rendered as TTS or displayed in UI
    val category: String        // "Morning", "Evening", "Sleep", "Crisis"
)

// ── User profile ──────────────────────────────────────────────────────────────
data class UserProfile(
    val name: String = "",
    val gender: UserGender = UserGender.UNSET,
    val cycleLength: Int = 28,
    val periodLength: Int = 5,
    val lastPeriodStart: String = "",
    val stepGoal: Int = 8000,
    val prayerStreak: Int = 0,
    val walkStreak: Int = 0,
    val totalSteps: Long = 0L,
    val rewardPoints: Int = 0,
    val isPremium: Boolean = false,
    val subscriptionPlan: SubscriptionPlan? = null,
    /** Which of the seven plans a Play subscription is for. Null with [isPremium] true = the old single Premium, a code or a grant, which count as the top plan (see [effectiveRank]). */
    val subscriptionTier: PlanTier? = null,
    /** True while an admin has granted this account full access from the admin
     *  console (comp/gift access, not a Play Billing purchase). When set, the
     *  billing layer's "no active entitlement" result must not clear [isPremium] —
     *  see AppViewModel's BillingManager.PurchaseEvent.NoActiveEntitlement handling. */
    val adminGrantedPremium: Boolean = false,
    /** When each of the four plans ends on this account (see Plans.kt). Kept on the phone too, so plans work offline. */
    val planEnds: PlanEnds = PlanEnds(),
    /** When this account's free week started (0 = never), from the server. */
    val trialUsedAt: Long = 0L,
    /** The weekly day of rest the person chose (DayPlan.SUNDAY or SATURDAY), when streaks and the step goal rest
     *  too; DayPlan.SABBATH_OFF for none. */
    val sabbathDay: Int = 0,
    val streakShields: Int = 0,
    val lifetimePoints: Int = 0,
    val faithStage: FaithStage = FaithStage.GROWING,
    val goals: Set<String> = emptySet(),
    val cycleRegularity: CycleRegularity = CycleRegularity.REGULAR,
    val cycleGoal: CycleGoal = CycleGoal.WELLNESS,
    val reminderTime: ReminderTime = ReminderTime.MORNING,
    val faithTradition: FaithTradition = FaithTradition.NON_DENOMINATIONAL,
    val cycleConditions: Set<GynCondition> = emptySet(),
    /** Optional; 0 = not given. Only used on this phone, to suggest which content fits (see LifeStage.kt). */
    val birthYear: Int = 0,
    /** Show every topic, whatever the age and life stage say. */
    val showAllContent: Boolean = false,
    /** Women only: decides whether the cycle tracker applies (see LifeStage.kt). */
    val lifeStage: LifeStage = LifeStage.CYCLING,
    /** Miles or kilometers for every distance shown (data is stored in km either way). */
    val distanceUnit: DistanceUnit = defaultDistanceUnit(java.util.Locale.getDefault().country),
    /** Faith (Bible, prayer, Christian music) or Wellness (the same app with none of it). See ContentMode.kt. */
    val contentMode: ContentMode = ContentMode.FAITH
)

// ── Cycle phase (women) ───────────────────────────────────────────────────────
enum class CyclePhase(val label: String, val emoji: String, val colorHex: String) {
    MENSTRUAL("Menstrual", "🌹", "#F43F5E"),
    FOLLICULAR("Follicular", "🌱", "#10B981"),
    OVULATION("Ovulation", "✨", "#F59E0B"),
    LUTEAL("Luteal", "🌙", "#8B5CF6")
}

/**
 * Phase for a given cycle day. Ovulation is anchored ~14 days before the next
 * period (the luteal phase is the most stable part of the cycle), so it shifts
 * correctly for short and long cycles instead of always landing mid-cycle.
 */
fun cyclePhaseFor(day: Int, periodLen: Int, cycleLen: Int): CyclePhase {
    val ovDay = (cycleLen - 14).coerceAtLeast(periodLen + 2)
    return when {
        day <= periodLen  -> CyclePhase.MENSTRUAL
        day < ovDay - 1   -> CyclePhase.FOLLICULAR
        day <= ovDay + 1  -> CyclePhase.OVULATION
        else              -> CyclePhase.LUTEAL
    }
}

// ── Onboarding answers ────────────────────────────────────────────────────────
enum class FaithStage(val label: String, val emoji: String, val description: String) {
    NEW("New to faith", "🌱", "I'm just starting to explore"),
    RETURNING("Coming back", "🕊️", "I'm returning to God after time away"),
    GROWING("Growing", "🌿", "I believe and want to go deeper"),
    ROOTED("Rooted", "🌳", "Faith is central to my daily life")
}

enum class CycleRegularity(val label: String) {
    REGULAR("Regular — about the same each month"),
    IRREGULAR("Irregular — it varies a lot"),
    UNSURE("I'm not sure")
}

enum class CycleGoal(val label: String, val emoji: String) {
    TRACK("Track my period", "📅"),
    SYMPTOMS("Manage symptoms & mood", "🌊"),
    CONCEIVE("Trying to conceive", "👶"),
    PREGNANT("I'm pregnant", "🤰"),
    POSTPARTUM("Just had a baby", "🍼"),
    WELLNESS("Understand my body", "🌸")
}

/**
 * Self-reported conditions a user may opt in to track for. Not a diagnosis —
 * purely unlocks extra, condition-relevant symptom options and pattern
 * observations in the Cycle tab. A person can select both at once since the
 * two conditions commonly co-occur.
 */
/** The health profile: opt-in, kept on this phone, never a diagnosis. [womenOnly] items show only for women. */
enum class GynCondition(val label: String, val emoji: String, val description: String, val womenOnly: Boolean = true) {
    PCOS("PCOS", "🔄", "Adds PCOS-related symptoms and pattern tracking to your cycle log"),
    ENDOMETRIOSIS("Endometriosis", "🎗️", "Adds endometriosis-related symptoms and pain-pattern tracking"),
    PMDD("PMDD (severe PMS)", "🌧️", "Tracks mood before your period and flags the days to plan gently"),
    FIBROIDS("Fibroids", "🩸", "Tracks heavy bleeding, pressure and tiredness"),
    IRREGULAR("Irregular periods", "📉", "Treats predictions as rough guides and tracks what changes"),
    THYROID("Thyroid condition", "🦋", "Tracks energy, cold or heat, and mood swings", womenOnly = false),
    ANEMIA("Low iron (anemia)", "🫀", "Tracks tiredness and dizziness; gentler workouts on low days", womenOnly = false),
    MIGRAINE("Migraines", "⚡", "Tracks headaches and what comes before them", womenOnly = false),
    DIABETES("Diabetes", "🩺", "Movement tips that help blood sugar, and reminders to check before hard workouts", womenOnly = false),
    HIGH_BP("High blood pressure", "❤️", "Favors steady cardio over heavy straining lifts", womenOnly = false)
}

/** Pregnancy and the months after a birth have no cycle to predict. */
val CycleGoal.pausesPredictions: Boolean get() = this == CycleGoal.PREGNANT || this == CycleGoal.POSTPARTUM || PregnancyLoss.pausing || CyclePause.on

/** Predictions paused by her choice (PrefKeys.PREDICTIONS_PAUSED), mirrored here for [pausesPredictions], which has no Context. */
object CyclePause { @Volatile var on: Boolean = false }

enum class ReminderTime(val label: String, val emoji: String, val hour: Int) {
    MORNING("Morning · 7:00 AM", "🌅", 7),
    MIDDAY("Midday · 12:30 PM", "☀️", 12),
    EVENING("Evening · 8:00 PM", "🌙", 20),
    OFF("No reminders", "🔕", -1)
}

// ── Levels (based on lifetime points, never go down when redeeming) ───────────
data class FaithLevel(val number: Int, val title: String, val emoji: String, val minPoints: Int)

val FAITH_LEVELS = listOf(
    FaithLevel(1, "Seeker",    "🌱", 0),
    FaithLevel(2, "Believer",  "🌿", 100),
    FaithLevel(3, "Disciple",  "📖", 300),
    FaithLevel(4, "Faithful",  "🕊️", 700),
    FaithLevel(5, "Steward",   "🌳", 1500),
    FaithLevel(6, "Light",     "🕯️", 3000),
    FaithLevel(7, "Shepherd",  "🐑", 5500),
    FaithLevel(8, "Pillar",    "🏛️", 9000),
    FaithLevel(9, "Overcomer", "👑", 14000)
)

/** The same nine levels and point thresholds with titles that carry no faith meaning, for Wellness users. */
val WELLNESS_LEVELS = listOf(
    FaithLevel(1, "Beginner",   "🌱", 0),
    FaithLevel(2, "Mover",      "🌿", 100),
    FaithLevel(3, "Regular",    "👟", 300),
    FaithLevel(4, "Consistent", "🔥", 700),
    FaithLevel(5, "Builder",    "🌳", 1500),
    FaithLevel(6, "Beacon",     "💡", 3000),
    FaithLevel(7, "Guide",      "🧭", 5500),
    FaithLevel(8, "Pillar",     "🏛️", 9000),
    FaithLevel(9, "Champion",   "👑", 14000)
)

fun levelsFor(mode: ContentMode): List<FaithLevel> = if (mode.isFaith) FAITH_LEVELS else WELLNESS_LEVELS

fun levelFor(lifetimePoints: Int, mode: ContentMode = ContentMode.FAITH): FaithLevel =
    levelsFor(mode).last { lifetimePoints >= it.minPoints }

fun nextLevelFor(lifetimePoints: Int, mode: ContentMode = ContentMode.FAITH): FaithLevel? =
    levelsFor(mode).firstOrNull { it.minPoints > lifetimePoints }

/** 0..1 progress from the current level to the next. */
fun levelProgress(lifetimePoints: Int, mode: ContentMode = ContentMode.FAITH): Float {
    val cur = levelFor(lifetimePoints, mode)
    val next = nextLevelFor(lifetimePoints, mode) ?: return 1f
    return ((lifetimePoints - cur.minPoints).toFloat() / (next.minPoints - cur.minPoints)).coerceIn(0f, 1f)
}

// ── Celebration toast shown when points are earned ────────────────────────────
data class RewardEvent(
    val id: Long = System.nanoTime(),
    val points: Int,
    val title: String,
    val emoji: String = "✨",
    val big: Boolean = false     // streak milestones / level ups / perfect day
)

// ── Daily verse ───────────────────────────────────────────────────────────────
data class DailyVerse(val text: String, val reference: String)

// ── Cycle prediction ──────────────────────────────────────────────────────────
data class CyclePrediction(
    val nextPeriodDate: String,     // "yyyy-MM-dd"
    val fertileWindowStart: String,
    val fertileWindowEnd: String,
    val ovulationDate: String,
    val daysUntilNextPeriod: Int,
    val confidenceScore: Float,     // 0.1–0.95, from the width of the predicted window (PredictionRange.score)
    val daysLate: Int = 0,          // days past the expected start with no period logged (0 = not late)
    val ovulationSource: String = CycleSigns.Source.CALENDAR.name,   // what placed ovulation (CycleSigns.Source)
    val lutealDays: Int = CycleForecast.DEFAULT_LUTEAL               // her usual luteal length, learned (10–16)
) {
    val source: CycleSigns.Source get() = CycleSigns.Source.values().firstOrNull { it.name == ovulationSource } ?: CycleSigns.Source.CALENDAR
    /** Ovulation was confirmed this cycle, so the next period is counted from it. */
    val ovulationConfirmed: Boolean get() = source.confirms
}

// ── Root app state ────────────────────────────────────────────────────────────
data class AppState(
    val user: UserProfile = UserProfile(),
    val todaySteps: Int = 0,
    val currentCycleDay: Int = 1,
    val cyclePhase: CyclePhase = CyclePhase.FOLLICULAR,
    val mensPhase: MensPhase = MensPhase.PEAK,
    val prayerStreakDays: Int = 0,
    val bibleReadingDay: Int = 1,
    val dailyVerse: DailyVerse = DAILY_VERSES[0],
    val hasCompletedOnboarding: Boolean = false,
    /** True once the first-launch "create an account or sign in" screen has been handled (created, signed in, or
     *  skipped). Shown once per new install, before onboarding, unless the phone already holds an account. */
    val hasSeenAccountPrompt: Boolean = false,
    /** The welcome screen's tab when setup sent the person back to it ("signin" or "create"); "" = first launch. */
    val accountPromptTab: String = "",
    val loaded: Boolean = false,               // true once DataStore has been read
    /** The [LegalText.VERSION] of the Terms + Privacy Policy this person accepted on this device ("" = never). */
    val legalAcceptedVersion: String = "",

    // Prayer / bible
    val prayerDone: List<Boolean> = listOf(false, false, false, false),
    val bibleReadToday: Boolean = false,
    val symptomsToday: Set<String> = emptySet(),

    // Feature 1 — AI Faith Chat
    val chatHistory: List<ChatMessage> = emptyList(),
    val chatLoading: Boolean = false,
    val freeAiQueriesLeft: Int = 3,

    // Feature 2 — Devotional plans
    val activeDevotionalPlanId: String = "women_strength_30",
    val devotionalDay: Int = 1,
    val devotionalReadToday: Boolean = false,

    // Feature 3 — AI cycle predictions
    val cyclePrediction: CyclePrediction? = null,

    // Feature 4 — Audio prayer
    val audioSessionCompleted: Set<String> = emptySet(), // ids completed today

    // Feature 5 — Journal
    val journalEntries: List<JournalEntry> = emptyList(),
    val journalLoading: Boolean = false,

    // Premium gate
    val showPaywall: Boolean = false,
    val paywallReason: PaywallReason = PaywallReason.GENERIC,

    // Consumable IAP — streak shields
    val streakShieldBalance: Int = 0,
    val showStreakShieldStore: Boolean = false,

    // Engagement
    val streakAtRisk: Boolean = false,          // streak alive but nothing done today yet
    val walkStreakDays: Int = 0,
    val perfectDayToday: Boolean = false,
    val perfectDaysTotal: Int = 0,
    val checkInDoneToday: Boolean = false,
    /** Energy from today's check-in (0 = none). Wellness → Today stores 1..5 Low..On Fire; the full check-in stores its own 1..5. */
    val checkInEnergyToday: Int = 0,      // men's wellness check-in
    val journaledToday: Boolean = false,
    val activeDays: Set<String> = emptySet(),   // yyyy-MM-dd days with prayer done
    val stepHistory: Map<String, Int> = emptyMap(), // yyyy-MM-dd -> steps
    /** Steps in [stepHistory] that this app didn't measure for this account (typed in, or brought in): see GroupSteps. */
    val uncountedSteps: Map<String, Int> = emptyMap(),
    /** Season walk days prayed, as "walkId:day" (see SeasonWalks). */
    val seasonRead: Set<String> = emptySet(),
    /** Season calendar doors opened, as "walkId:day". */
    val seasonDoors: Set<String> = emptySet(),
    /** The day the daily surprise was last opened, and what was in it (DailySurprise.Gift.encode). */
    val surpriseDate: String = "",
    val surpriseGift: String = "",
    /** Daily Bible quiz results by date: correct answers out of BibleQuiz.PER_DAY. */
    val quizLog: Map<String, Int> = emptyMap(),
    /** Journey stops whose story card was already shown, as "journeyId:index". */
    val journeyStopsSeen: Set<String> = emptySet(),
    val programDone: Set<String> = emptySet(),
    val programDates: Set<String> = emptySet(),
    /** Sleep (see SleepLibrary): the sleep timer last chosen, and mornings after a night with a sleep story. */
    val sleepTimerMinutes: Int = 0,
    val sleepListenDays: Set<String> = emptySet(),
    /** Camera calm checks (fingertip pulse), newest last. Kept on this phone only. */
    val calmChecks: List<CalmReading> = emptyList(),
    /** Breathing pace checks (phone on the chest), newest last. */
    val breathReadings: List<BreathPace.Reading> = emptyList(),
    /** Mornings (yyyy-MM-dd) with a dose of daylight. */
    val morningLightDays: Set<String> = emptySet(),
    /** Days with a positive ovulation (LH) test. */
    val lhPositiveDays: Set<String> = emptySet(),
    /** The Bible reader: chosen translation, highlights, and where you stopped ("John|3"). */
    val bibleTranslation: String = "",
    val bibleHighlights: List<Bible.Highlight> = emptyList(),
    val bibleLast: String = "",
    /** Kids profiles, and whether a parent PIN is set (the PIN itself is only kept hashed). */
    val kidsProfiles: List<Kids.Profile> = emptyList(),
    val kidsPinSet: Boolean = false,
    /** Fertility signs by day, period starts (oldest first), a due date when pregnant, and partner sharing. */
    val cycleSigns: Map<String, CycleSigns.Day> = emptyMap(),
    val periodStarts: List<String> = emptyList(),
    /** Every day she bled, with its flow (see PeriodDays), and the starts logged before days were kept ("legacy"):
     *  those are shown as start + her period length until she edits one. */
    val periodDays: Map<String, String> = emptyMap(),
    val legacyPeriodStarts: List<String> = emptyList(),
    /** Days she confirmed as new periods ("Is this a new period?" → Yes). */
    val confirmedPeriodStarts: Set<String> = emptySet(),
    /** Long past the latest start (see PeriodDays.longGap): predictions are hidden and the app asks her to log or pause. */
    val cycleLongGap: Boolean = false,
    /** She paused period predictions. */
    val predictionsPaused: Boolean = false,
    /** Steps of each walk added by hand today that can still be taken back (newest last). */
    val manualWalksToday: List<Int> = emptyList(),
    /** Pacing mode (see Pacing): adaptive step goal from pain and fatigue, rest days keep the streak. */
    val pacingMode: Boolean = false,
    val pacingDays: List<Pacing.Day> = emptyList(),
    /** Body & energy (see BodyEnergy): conditions tracked, the daily log, and the dose reminder time ("HH:MM", "" = off). */
    val bodyConditions: Set<BodyEnergy.Condition> = emptySet(),
    val bodyDays: List<BodyEnergy.Day> = emptyList(),
    val bodyDoseTime: String = "",
    /** Headache log for the menstrual-migraine view (see MenstrualMigraine). */
    val headaches: List<MenstrualMigraine.Headache> = emptyList(),
    val pregnancyDue: String = "",
    /** New-parents mood check-ins (PHQ-9 + GAD-2), on this phone only. */
    val postpartumChecks: List<Postpartum.Check> = emptyList(),
    val partnerSharePredictions: Boolean = false,
    /** Walk through the Bible (see BibleWalk): started on, banked steps, chapters read. */
    val bibleWalkStart: String = "",
    val bibleWalkBankedTo: String = "",
    val bibleWalkBank: Long = 0L,
    val bibleWalkRead: Int = 0,
    /** The latest ring or watch reading (Health Connect), when one is connected. Use [wearForInsights] to read it
     *  for anything beyond steps: sleep and heart insights come with the Fitness or Wellness plan. */
    val health: com.holysteps.app.health.HealthSnapshot? = null,
    val periodFlowToday: String = "",
    val symptomHistory: List<SymptomLog> = emptyList(),
    val rewardEvent: RewardEvent? = null,
    val hasStepSensor: Boolean = true,
    /** False when the user has not allowed "Physical activity", so the phone cannot give us step counts. */
    val stepPermissionGranted: Boolean = true,

    // Signature features
    val activeJourneyId: String = "emmaus",
    val journeyStepsDone: Long = 0L,            // steps walked since the journey started
    val completedJourneys: Set<String> = emptySet(),
    val prayerRequests: List<PrayerRequest> = emptyList(),
    /** The prayer garden's current bed (older beds are kept as keepsakes). */
    val gardenBed: Int = 0,
    val memorizedVerses: Set<String> = emptySet(),
    val fastStartMs: Long = 0L,                 // 0 = not fasting
    val fastGoalHours: Int = 0,
    val fastsCompleted: Int = 0,
    val prayerWalksCompleted: Int = 0,

    // Real Google Play Billing
    val billingMessage: String? = null,         // one-shot snackbar text (purchase failed, restored, etc.)
    val billingRestoring: Boolean = false,      // true while an explicit "Restore Purchases" check is running

    // Admin-issued license/comp-access codes (see FirebaseRepository.redeemLicenseCode)
    val licenseRedeeming: Boolean = false,
    val licenseRedeemMessage: String? = null,   // one-shot feedback for the Redeem a Code dialog
    /** The account's plan fields as the server last said: what a website purchase would do, and when a term ends. */
    val planAccount: WebStore.Account = WebStore.Account(),
    /** Who gave this account its plan, when a church did ("Grace Chapel"); from the redeemed code. */
    val planSponsor: String = "",
    /** A plan bought for more than one person (Couple, Family, Church) that this account switched on with its code. */
    val sharedPlan: SharedPlanInfo? = null,
    /** When the plans were last looked at; changes whenever a plan starts or ends, so every screen redraws on time. */
    val planClock: Long = 0L,
    val trialBusy: Boolean = false,
    val trialMessage: String? = null,
    /** Why the free week can't start on this phone/account (from the server), or null when it can. */
    val trialBlocked: String? = null,
    /** The server has answered whether the free week can start for this account on this phone ([trialBlocked] says why
     *  not). Until it has, no free-week offer shows. */
    val trialChecked: Boolean = false,
    /** An upgrade card waiting to show (a streak, a promotion, setup just finished), or null. */
    val momentOffer: UpgradeMoment? = null,
    val webCheckoutBusy: Boolean = false,
    val webCheckoutMessage: String? = null,
    /** Google Play build: the one-time code to type on the website (it opens no checkout itself). */
    val webCheckoutCode: WebCheckout.Code? = null,
    /** Google Play build: the plan being bought on the website, while its "Finish on our website" sheet is open. */
    val playCheckout: PlayCheckout? = null,
    /** The email last used for a checkout link, kept on this phone to fill in next time. */
    val checkoutEmail: String = "",

    // Living Faith Graph — today's AI-personalized devotional reflection (cached per day)
    val livingFaithMessage: String = "",
    val livingFaithDate: String = "",
    val livingFaithLoading: Boolean = false,

    // Adaptive AI Coach — basic tier free (score + phase), deep tier Premium
    // (adds named stressors, today's sleep quality, journal tone)
    val namedStressors: List<NamedStressor> = emptyList(),
    val sleepQualityToday: String = "",         // "poor" | "okay" | "great", today only
    val coachNoteMessage: String = "",
    val coachNoteDate: String = "",
    val coachNoteLoading: Boolean = false,

    // Streak repair through service — true for exactly the one-missed-day grace
    // window a purchased Streak Shield would otherwise cover, when no shield is
    // available. Logging an act of service repairs it for free instead.
    val prayerStreakRepairable: Boolean = false,
    val walkStreakRepairable: Boolean = false,
    /** An open comeback for a broken prayer (or practice) streak and walking streak (see StreakComeback), or null. */
    val prayerComeback: StreakComeback.Pending? = null,
    val walkComeback: StreakComeback.Pending? = null,
    val serviceLog: List<ServiceAct> = emptyList(),

    // Camera form coach — on-device CameraX + ML Kit Pose Detection rep counting.
    // Premium-gated. formCoachSets/Reps are lifetime totals; formCoachLog is a
    // short recent history for the user's own progress view.
    val formCoachSets: Int = 0,
    val formCoachReps: Int = 0,
    val formCoachLog: List<FormCoachSet> = emptyList(),

    // Real-stakes challenges — pledge tracking only, see the comment on Challenge.
    val challenges: List<Challenge> = emptyList(),

    // Firebase identity — anonymous per-install UID (no email/password), used
    // for every social feature in SocialModels.kt. displayName is local-only
    // unless the user opts into a social feature, at which point it's mirrored
    // to the public /users/{uid} profile (gamification fields only — never
    // cycle/health data). duelRating is the local cache of the Scripture
    // Memory Duels Elo-style rating; the authoritative copy lives in Firestore.
    val firebaseUid: String = "",
    val firebaseDisplayName: String = "",
    val duelRating: Int = 1000,
    val leagueTier: Int = DEFAULT_LEAGUE_TIER,

    // Display theme — see ThemeMode
    val themeMode: ThemeMode = ThemeMode.DARK,

    // Offline support — mirrors the device's live network reachability so the UI
    // can show an honest "offline — will sync" state instead of a stuck spinner.
    val isOffline: Boolean = false,

    // Daily check-in + Life & Health Trends (see Wellbeing.kt) — full local history
    val checkIns: List<DailyCheckIn> = emptyList(),
    val lastCheckInInsight: String = "",        // one-line instant insight after saving today's check-in

    // Daily Coach (see DailyCoach.kt) — finished guided sessions + today's scripture marked read
    val coachLog: List<CoachSession> = emptyList(),
    val coachWordDoneToday: Boolean = false,

    // Audio Sanctuary — listening history (date to journeyId) + saved player preferences
    val sanctuaryLog: List<Pair<String, String>> = emptyList(),
    val sanctuaryVoice: String = "",            // TextToSpeech voice name ("" = best available)
    /** "Use AI features" (Profile). Off: no chat, no AI-written notes, nothing sent to the AI service. */
    val aiFeaturesOn: Boolean = true,
    /** People whose posts this person hid (uid → name), on this phone only. */
    val hiddenPeople: Map<String, String> = emptyMap(),
    val sanctuarySoundscape: String = "",       // Soundscape.name ("" = the journey's default)
    val sanctuaryAmbientVolume: Float = 0.08f,   // soft by default: the voice leads, the ambience sits far underneath

    // Walks: finished walks, what the phone noticed (walking/running/driving), and how much it may do by itself
    val walkRecords: List<WalkRecord> = emptyList(),
    val activityLog: List<ActivityEpisode> = emptyList(),
    val autoPrefs: AutoPrefs = AutoPrefs(),
    val walkBody: WalkBody = WalkBody(),
    val walkWarmCool: Boolean = true,
    /** Prayer walk map on for outdoor walks (the last choice), prayers read aloud, and places prayed for so far. */
    val walkPrayer: Boolean = false,
    val prayerAloud: Boolean = false,
    val prayerPlacesTotal: Int = 0,
    val walkVenue: WalkVenue = WalkVenue.OUTDOOR,
    val walkPlanId: String = FREE_WALK.id,
    val sanctuaryAfterglowMinutes: Int = -1,    // -1 = automatic (30 for sleep/evening journeys)
) {
    val todayCheckIn: DailyCheckIn? get() = checkIns.lastOrNull { it.date == todayString() }
}

// ── Symptom log (kept across cycles for pattern insights) ─────────────────────
data class SymptomLog(val date: String, val cycleDay: Int, val symptoms: Set<String>)

// ── Prayer requests (personal prayer list with answered tracking) ─────────────
// `testimony` is the later life event the user records when marking a request
// answered — the "Prayer Answered Timeline" turns these into a visual log of
// specific answers, not just a date stamp.
data class PrayerRequest(
    val id: String,
    val text: String,
    val forWhom: String,
    val createdMs: Long,
    val answeredMs: Long = 0L,
    val timesPrayed: Int = 0,
    val testimony: String = "",
    /** Different days this was prayed for (the prayer garden grows on days, not taps). */
    val daysPrayed: Int = 0,
    val lastPrayedDay: String = "",
    /** Which prayer-garden bed this belongs to. */
    val bed: Int = 0
) { val answered: Boolean get() = answeredMs > 0L }

// ── Streak repair through service ──────────────────────────────────────────────
// A logged act of service or generosity — the free, cross-tab alternative to
// spending a purchased Streak Shield. Kept as a short running log so a user can
// look back on their own record of generosity, not just a one-off action.
data class ServiceAct(val id: String, val text: String, val loggedMs: Long)

// ── Camera form coach ───────────────────────────────────────────────────────────
// Bodyweight exercises the on-device pose analyzer can count and coach for v1.
enum class FormExercise(val label: String, val emoji: String, val instructions: String) {
    SQUAT("Squats", "🏋️", "Stand sideways-on to the phone, about 6 feet back, full body in frame."),
    PUSHUP("Push-ups", "💪", "Set the phone low and sideways-on, full body in frame."),
    LUNGE("Lunges", "🦵", "Stand sideways-on to the phone, about 6 feet back, full body in frame."),
    BICEP_CURL("Bicep Curls", "💪", "Stand facing the phone slightly sideways, holding a weight (or just your arm), full body in frame."),
    SIT_UP("Sit-ups", "🔥", "Lie down sideways-on to the phone, far enough back that your knees and shoulders are both in frame.")
}

// One completed set, as counted on-device by the pose-detection analyzer.
data class FormCoachSet(
    val id: String,
    val exercise: String,      // FormExercise.name
    val reps: Int,
    val goodFormReps: Int,
    val loggedMs: Long
)

// ── Real-stakes challenges ──────────────────────────────────────────────────────
// A challenge is a pledge the person tracks for themselves. They can also back it with real money (WebStakes): the
// card is saved by Stripe on the website and charged only if the challenge is missed. No money is held or paid out.
enum class ChallengeMetric(val label: String, val emoji: String, val description: String) {
    STEP_GOAL("Daily step goal", "👟", "Counts each day you reach your step goal."),
    PRAYER("Daily prayer", "🙏", "Counts each day you complete at least one prayer.");

    /** Wellness users see "Daily practice": the same four daily slots, with no prayer wording. The stored name stays PRAYER. */
    fun labelFor(faith: Boolean): String = if (faith || this != PRAYER) label else "Daily practice"
    fun emojiFor(faith: Boolean): String = if (faith || this != PRAYER) emoji else "🌅"
    fun descriptionFor(faith: Boolean): String =
        if (faith || this != PRAYER) description else "Counts each day you complete at least one daily practice."
}

enum class ChallengeStatus { ACTIVE, SUCCEEDED, FAILED, CANCELLED }

data class Challenge(
    val id: String,
    val metric: ChallengeMetric,
    val durationDays: Int,
    val stakeCents: Long,          // what the user pledged to themselves — tracked only, never charged
    val bonusPercent: Int,         // the bonus % they'd want back on success — display-only
    val startDate: String,         // yyyy-MM-dd
    val daysHit: Int = 0,
    val lastCreditedDate: String = "",
    val status: ChallengeStatus = ChallengeStatus.ACTIVE,
    val endedDate: String = "",
    /** Real money on it (see WebStakes): the server's stake id and its last known status. */
    val stakeId: String = "",
    val stakeStatus: String = "",
    val realStakeCents: Long = 0L
)

// ── Bible Journeys — walk real biblical routes with your daily steps ──────────
data class JourneyStop(val atKm: Double, val name: String, val story: String, val reference: String)

data class BibleJourney(
    val id: String,
    val title: String,
    val emoji: String,
    val subtitle: String,
    val distanceKm: Double,
    val premium: Boolean,
    val stops: List<JourneyStop>
) {
    /** Average stride ≈ 0.762 m → steps needed to finish. */
    val totalSteps: Long get() = (distanceKm * 1000 / 0.762).toLong()
}

const val STEP_LENGTH_KM = 0.000762

val BIBLE_JOURNEYS = listOf(
    BibleJourney(
        id = "emmaus", title = "Road to Emmaus", emoji = "🛤️",
        subtitle = "Walk with the risen Christ · Luke 24", distanceKm = 11.0, premium = false,
        stops = listOf(
            JourneyStop(0.0, "Jerusalem", "Two disciples leave the city, hearts heavy after the crucifixion.", "Luke 24:13"),
            JourneyStop(3.0, "A Stranger Joins", "Jesus draws near and walks with them, though they do not recognize Him.", "Luke 24:15-16"),
            JourneyStop(6.0, "Scripture Opened", "Beginning with Moses, He explains everything written about Himself.", "Luke 24:27"),
            JourneyStop(9.0, "Hearts Burning", "\"Were not our hearts burning within us while He talked with us?\"", "Luke 24:32"),
            JourneyStop(11.0, "Emmaus", "He breaks the bread — and their eyes are opened. He is risen!", "Luke 24:30-31")
        )
    ),
    BibleJourney(
        id = "nazareth_bethlehem", title = "Nazareth to Bethlehem", emoji = "⭐",
        subtitle = "Mary & Joseph's journey · Luke 2", distanceKm = 145.0, premium = false,
        stops = listOf(
            JourneyStop(0.0, "Nazareth", "A decree goes out from Caesar. Joseph and a pregnant Mary set out.", "Luke 2:1-5"),
            JourneyStop(35.0, "Jezreel Valley", "Where Gideon once trusted God with only 300 men.", "Judges 7:7"),
            JourneyStop(75.0, "Jordan Valley", "The river where Jesus would one day be baptized.", "Matthew 3:16"),
            JourneyStop(120.0, "Jerusalem", "The holy city, just a few miles from the promised birthplace.", "Micah 5:2"),
            JourneyStop(145.0, "Bethlehem", "No room at the inn — and the Savior is born in a manger.", "Luke 2:7")
        )
    ),
    BibleJourney(
        id = "exodus", title = "The Exodus", emoji = "🌊",
        subtitle = "Egypt to Mount Sinai · Exodus 12–19", distanceKm = 400.0, premium = true,
        stops = listOf(
            JourneyStop(0.0, "Rameses, Egypt", "Israel leaves Egypt after 430 years — free at last.", "Exodus 12:37"),
            JourneyStop(60.0, "The Red Sea", "The waters part. Israel walks through on dry ground.", "Exodus 14:21-22"),
            JourneyStop(130.0, "Marah", "Bitter water is made sweet. \"I am the Lord who heals you.\"", "Exodus 15:26"),
            JourneyStop(180.0, "Elim", "Twelve springs and seventy palm trees — rest after hardship.", "Exodus 15:27"),
            JourneyStop(280.0, "Wilderness of Sin", "Manna from heaven, new every morning.", "Exodus 16:4"),
            JourneyStop(350.0, "Rephidim", "Moses' hands are held up and Israel prevails.", "Exodus 17:12"),
            JourneyStop(400.0, "Mount Sinai", "God meets His people and gives His covenant.", "Exodus 19:20")
        )
    ),
    BibleJourney(
        id = "paul_first", title = "Paul's First Mission", emoji = "⛵",
        subtitle = "Antioch through Asia Minor · Acts 13–14", distanceKm = 1100.0, premium = true,
        stops = listOf(
            JourneyStop(0.0, "Antioch", "The Spirit says, \"Set apart for me Barnabas and Saul.\"", "Acts 13:2"),
            JourneyStop(200.0, "Cyprus", "The proconsul believes after Elymas is struck blind.", "Acts 13:12"),
            JourneyStop(450.0, "Pisidian Antioch", "Paul preaches and the word spreads through the region.", "Acts 13:49"),
            JourneyStop(650.0, "Iconium", "Signs and wonders done through their hands.", "Acts 14:3"),
            JourneyStop(800.0, "Lystra", "Paul is stoned, gets up, and goes back into the city.", "Acts 14:19-20"),
            JourneyStop(1100.0, "Back to Antioch", "They report all God has done — a door of faith opened.", "Acts 14:27")
        )
    )
)

fun journeyById(id: String): BibleJourney = ALL_JOURNEYS.firstOrNull { it.id == id } ?: BIBLE_JOURNEYS[0]

// ── Verse memory deck ─────────────────────────────────────────────────────────
data class MemoryVerse(val id: String, val reference: String, val text: String, val premium: Boolean = false)

val MEMORY_VERSES = listOf(
    MemoryVerse("jn316", "John 3:16", "For God so loved the world, that he gave his only begotten Son, that whosoever believeth in him should not perish, but have everlasting life."),
    MemoryVerse("ph413", "Philippians 4:13", "I can do all things through Christ which strengtheneth me."),
    MemoryVerse("pr35", "Proverbs 3:5-6", "Trust in the Lord with all thine heart; and lean not unto thine own understanding. In all thy ways acknowledge him, and he shall direct thy paths."),
    MemoryVerse("is4031", "Isaiah 40:31", "But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint."),
    MemoryVerse("ro828", "Romans 8:28", "And we know that all things work together for good to them that love God, to them who are the called according to his purpose."),
    MemoryVerse("ps231", "Psalm 23:1", "The Lord is my shepherd; I shall not want."),
    MemoryVerse("js19", "Joshua 1:9", "Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the Lord thy God is with thee whithersoever thou goest.", premium = true),
    MemoryVerse("ph467", "Philippians 4:6-7", "Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God. And the peace of God, which passeth all understanding, shall keep your hearts and minds through Christ Jesus.", premium = true),
    MemoryVerse("mt633", "Matthew 6:33", "But seek ye first the kingdom of God, and his righteousness; and all these things shall be added unto you.", premium = true),
    MemoryVerse("ga522", "Galatians 5:22-23", "But the fruit of the Spirit is love, joy, peace, longsuffering, gentleness, goodness, faith, Meekness, temperance: against such there is no law.", premium = true),
    MemoryVerse("2co517", "2 Corinthians 5:17", "Therefore if any man be in Christ, he is a new creature: old things are passed away; behold, all things are become new.", premium = true),
    MemoryVerse("he111", "Hebrews 11:1", "Now faith is the substance of things hoped for, the evidence of things not seen.", premium = true),
    // ── Expanded deck (Nov 2026) — free tier, keeps Scripture Duels from repeating the same few verses ──
    MemoryVerse("ps461", "Psalm 46:1", "God is our refuge and strength, a very present help in trouble."),
    MemoryVerse("ps271", "Psalm 27:1", "The Lord is my light and my salvation; whom shall I fear? the Lord is the strength of my life; of whom shall I be afraid?"),
    MemoryVerse("dt316", "Deuteronomy 31:6", "Be strong and of a good courage, fear not, nor be afraid of them: for the Lord thy God, he it is that doth go with thee; he will not fail thee, nor forsake thee."),
    MemoryVerse("ps3418", "Psalm 34:18", "The Lord is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit."),
    MemoryVerse("pr1810", "Proverbs 18:10", "The name of the Lord is a strong tower: the righteous runneth into it, and is safe."),
    MemoryVerse("ps1211", "Psalm 121:1-2", "I will lift up mine eyes unto the hills, from whence cometh my help. My help cometh from the Lord, which made heaven and earth."),
    MemoryVerse("mt1128", "Matthew 11:28", "Come unto me, all ye that labour and are heavy laden, and I will give you rest."),
    MemoryVerse("jn1427", "John 14:27", "Peace I leave with you, my peace I give unto you: not as the world giveth, give I unto you. Let not your heart be troubled, neither let it be afraid."),
    MemoryVerse("ps374", "Psalm 37:4", "Delight thyself also in the Lord; and he shall give thee the desires of thine heart."),
    MemoryVerse("is4110", "Isaiah 41:10", "Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee; yea, I will uphold thee with the right hand of my righteousness."),
    MemoryVerse("ps563", "Psalm 56:3", "What time I am afraid, I will trust in thee."),
    MemoryVerse("2ti17", "2 Timothy 1:7", "For God hath not given us the spirit of fear; but of power, and of love, and of a sound mind."),
    MemoryVerse("na17", "Nahum 1:7", "The Lord is good, a strong hold in the day of trouble; and he knoweth them that trust in him."),
    MemoryVerse("ps5522", "Psalm 55:22", "Cast thy burden upon the Lord, and he shall sustain thee: he shall never suffer the righteous to be moved."),
    MemoryVerse("1pe57", "1 Peter 5:7", "Casting all your care upon him; for he careth for you."),
    // ── Expanded deck (Nov 2026) — premium tier ──
    MemoryVerse("ps1611", "Psalm 16:11", "Thou wilt shew me the path of life: in thy presence is fulness of joy; at thy right hand there are pleasures for evermore.", premium = true),
    MemoryVerse("la322", "Lamentations 3:22-23", "It is of the Lord’s mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness.", premium = true),
    MemoryVerse("ps11824", "Psalm 118:24", "This is the day which the Lord hath made; we will rejoice and be glad in it.", premium = true),
    MemoryVerse("ep28", "Ephesians 2:8-9", "For by grace are ye saved through faith; and that not of yourselves: it is the gift of God: Not of works, lest any man should boast.", premium = true),
    MemoryVerse("1jn418", "1 John 4:18", "There is no fear in love; but perfect love casteth out fear: because fear hath torment. He that feareth is not made perfect in love.", premium = true),
    MemoryVerse("ps13914", "Psalm 139:14", "I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well.", premium = true),
    MemoryVerse("mi68", "Micah 6:8", "He hath shewed thee, O man, what is good; and what doth the Lord require of thee, but to do justly, and to love mercy, and to walk humbly with thy God?", premium = true),
    MemoryVerse("ps328", "Psalm 32:8", "I will instruct thee and teach thee in the way which thou shalt go: I will guide thee with mine eye.", premium = true),
    MemoryVerse("pr163", "Proverbs 16:3", "Commit thy works unto the Lord, and thy thoughts shall be established.", premium = true),
    MemoryVerse("hk319", "Habakkuk 3:19", "The Lord God is my strength, and he will make my feet like hinds’ feet, and he will make me to walk upon mine high places. To the chief singer on my stringed instruments.", premium = true),
    MemoryVerse("jm117", "James 1:17", "Every good gift and every perfect gift is from above, and cometh down from the Father of lights, with whom is no variableness, neither shadow of turning.", premium = true),
    MemoryVerse("ps1473", "Psalm 147:3", "He healeth the broken in heart, and bindeth up their wounds.", premium = true),
    MemoryVerse("ro122", "Romans 12:2", "And be not conformed to this world: but be ye transformed by the renewing of your mind, that ye may prove what is that good, and acceptable, and perfect, will of God.", premium = true),
    MemoryVerse("ps908", "Psalm 90:12", "So teach us to number our days, that we may apply our hearts unto wisdom.", premium = true),
    MemoryVerse("1co134", "1 Corinthians 13:4", "Charity suffereth long, and is kind; charity envieth not; charity vaunteth not itself, is not puffed up.", premium = true)
)

// ── Faith Journal prompts (tap "refresh" to get a new one) ───────────────────
val JOURNAL_PROMPTS = listOf(
    "What is God showing you today?",
    "Where did you see God at work this week?",
    "What are you grateful for right now?",
    "What challenge are you asking God to help with?",
    "What verse or truth has been on your heart?",
    "What's one thing you're carrying that you haven't given to God yet?",
    "Where do you need more patience right now?",
    "Who in your life needs your prayers today?",
    "What fear do you want to surrender today?",
    "What is one way God has provided for you recently?",
    "What would it look like to trust God more in this season?",
    "What struggle do you want to confess and release?",
    "How have you grown in your faith this past month?",
    "What's a prayer that hasn't been answered yet — how do you feel about that?",
    "Who has shown you God's love recently?",
    "What's one way you can serve someone this week?",
    "Where do you see your own pride getting in the way?",
    "What does rest look like for you right now, spiritually?",
    "What's a promise of God you need to remember today?",
    "How is God stretching you right now?",
    "What are you holding onto that you need to let go of?",
    "What would change if you fully believed God was for you?",
    "Where have you felt distant from God lately, and why?",
    "What's one way your faith has shaped a decision this week?",
    "What are you hoping for that feels impossible right now?",
    "How did you see God's faithfulness today, even in something small?",
    "What's a question about faith you're wrestling with?",
    "Who do you need to forgive — and what's holding you back?",
    "What's one thing you want to thank God for before you forget it?",
    "If God spoke to you right now, what do you think He'd say?"
)

// ── Prayer walk prompts (rotate every few minutes during a guided walk) ───────
val PRAYER_WALK_PROMPTS = listOf(
    "🙌 Praise — Thank God for one thing you can see right now.",
    "💔 Confess — Is there anything you need to lay down before Him?",
    "🏠 Family — Pray for each person in your home by name.",
    "🤝 Friends — Who is struggling? Lift them up as you walk.",
    "🌍 Your city — Pray for the streets and homes you pass.",
    "⛪ Church — Pray for your pastor and your church family.",
    "🧭 Guidance — Ask God for wisdom in one decision you face.",
    "💪 Strength — Ask for strength for what's ahead this week.",
    "🕊️ Peace — Breathe deeply. \"Be still, and know that I am God.\"",
    "❤️ Love — Ask God to help you love someone who is hard to love."
)

// ── Walk coaching tips (fitness walk session) ────────────────────────────────
val WALK_COACH_PROMPTS = listOf(
    "🚶 Warm up — start easy for the first few minutes.",
    "🫁 Breathe in through your nose for 3 steps, out for 3 steps.",
    "⬆️ Posture — chin up, shoulders back and relaxed.",
    "💪 Swing your arms to pick up the pace.",
    "⚡ Brisk interval — walk fast for the next minute.",
    "😌 Ease back to a comfortable pace.",
    "💧 Hydration check — sip some water when you can.",
    "🦵 Push off with your toes for a longer stride.",
    "🎯 Hold a pace where you can talk, but not sing.",
    "🧘 Cool down — slow it down for the last few minutes."
)

// ── Daily rotation helpers (so phase-synced content doesn't feel static) ──────
/** Epoch day number — increments once every 24h, used to seed daily rotation. */
fun todayEpochDay(): Int {
    // Local calendar day (not UTC), so "today's" rotations change at the user's own
    // midnight instead of mid-evening in US time zones.
    val now = System.currentTimeMillis()
    return ((now + java.util.TimeZone.getDefault().getOffset(now)) / 86_400_000L).toInt()
}

/** Deterministically picks `count` items from `pool`, starting at an offset that
 *  advances by one each day, so a multi-day phase shows fresh items instead of
 *  repeating the same ones every time the screen is opened. Wraps around once
 *  the pool is exhausted. */
fun <T> dailyRotation(pool: List<T>, count: Int, daySeed: Int = todayEpochDay()): List<T> {
    if (pool.isEmpty()) return emptyList()
    val n = pool.size
    val start = ((daySeed % n) + n) % n
    return (0 until count.coerceAtMost(n)).map { pool[(start + it) % n] }
}

/** Deterministically picks a single item from `pool` for today. */
fun <T> dailyPick(pool: List<T>, daySeed: Int = todayEpochDay()): T = dailyRotation(pool, 1, daySeed).first()

// ── Cycle Circles conversation starters (rotates daily, varies per circle) ───
val CIRCLE_PROMPTS = listOf(
    "What's one thing that helped you feel better today?",
    "How are you really doing this week — be honest.",
    "What's something you wish people understood about your cycle?",
    "Share a small win from today, no matter how small.",
    "What's helping you cope with symptoms this week?",
    "What do you need more of right now — rest, support, grace?",
    "Share a product, food, or habit that's been helping you lately.",
    "What's one thing you're grateful for today?",
    "How do you usually comfort yourself on hard days?",
    "What would you tell someone just starting to track their cycle?",
    "Share a song, show, or book that's been getting you through.",
    "What's your go-to comfort meal this week?",
    "Who in your life has been a good support for you lately?",
    "What boundary have you set, or want to set, for yourself this cycle?",
    "Share something kind someone said or did for you recently.",
    "What's one myth about periods you wish would just go away?",
    "How has your energy been this week — any patterns you've noticed?",
    "What's a small ritual that helps you through tough days?",
    "Share a question you've always wanted to ask but felt embarrassed to.",
    "What's one thing you're looking forward to this week?",
    "How do you talk to the people in your life about what you're going through?",
    "What's helped you sleep better during rough weeks?",
    "Share one piece of advice you'd give your younger self about this.",
    "What does feeling supported look like for you?"
)

/** Today's conversation starter for a circle — seeded by day + circle id so
 *  different circles see different prompts instead of the exact same line. */
fun circlePromptToday(circleId: String, name: String = ""): String =
    // A circle named for new parents (moms, dads, baby…) gets new-parent prompts instead of cycle ones.
    dailyPick(if (NEW_PARENT_CIRCLE.containsMatchIn(name)) NewParentCare.CIRCLE_PROMPTS else CIRCLE_PROMPTS,
        daySeed = todayEpochDay() + circleId.hashCode())

private val NEW_PARENT_CIRCLE = Regex("parent|mom|mum|mama|dad|papa|baby|newborn|postpartum", RegexOption.IGNORE_CASE)

// ── Cycle-synced plans (move · nourish · mind) ────────────────────────────────
data class PhasePlan(
    /** Short "why you feel this way" explainer shown at the top of the phase card. */
    val whyFeel: String,
    /** Short one-line summary — kept for AI-coach context and anywhere a single line is needed. */
    val move: String,
    /** Concrete, varied activity suggestions for this phase — rotates daily. */
    val moveIdeas: List<String>,
    val nourish: String,
    /** Foods/categories to favor this phase — rotates daily. */
    val eatMore: List<String>,
    /** Things to ease up on this phase — rotates daily. */
    val limitFoods: List<String>,
    /** One concrete meal/snack idea that fits the phase — rotates daily. */
    val mealIdea: String,
    val mind: String,
    /** Reflection/journal prompts for this phase — rotates daily. */
    val journalPrompts: List<String>,
    val mindsetTip: String,
    val stepTarget: Double
)

/** The full, larger content pool behind one cycle phase. [phasePlan] rotates a
 *  fresh slice of each list every day so a 5-day phase doesn't show the exact
 *  same bullets on day 1 and day 5. */
private class PhasePool(
    val whyFeelPool: List<String>,
    val move: String,
    val moveIdeasPool: List<String>,
    val nourish: String,
    val eatMorePool: List<String>,
    val limitPool: List<String>,
    val mealIdeaPool: List<String>,
    val mind: String,
    val journalPool: List<String>,
    val mindsetTipPool: List<String>,
    val stepTarget: Double
)

private fun phasePool(phase: CyclePhase): PhasePool = when (phase) {
    CyclePhase.MENSTRUAL -> PhasePool(
        whyFeelPool = listOf(
            "Estrogen and progesterone are both at their lowest — it's normal to feel low-energy, introspective, or a little tender these first few days.",
            "Your body is doing real work right now. Many women feel more tired on period days, especially with cramps or heavy bleeding, so it's fine to go easier.",
            "If you feel like slowing down, this is a good time to. If you feel fine, normal training is safe during your period."
        ),
        move = "Gentle movement only — this is a recovery phase, not a push phase.",
        moveIdeasPool = listOf(
            "15–20 min easy walk, ideally outdoors",
            "Restorative or yin yoga — hips and lower back",
            "Gentle stretching before bed to ease cramps",
            "A warm bath or heating pad instead of a workout, if today calls for it",
            "Slow, mindful walk with no pace or distance goal",
            "Light foam rolling for lower back and hip tension",
            "A few minutes of deep breathing or seated stretches if even walking feels like too much"
        ),
        nourish = "Iron-rich foods (lentils, spinach, red meat), warm soups, ginger tea for cramps.",
        eatMorePool = listOf(
            "Iron-rich foods — lentils, spinach, red meat",
            "Warm, cooked meals over raw or cold foods",
            "Ginger or chamomile tea for cramping",
            "A little dark chocolate if you're craving it, ideally with some nuts",
            "Bone broth or soup for easy-to-digest warmth",
            "Water with lemon — hydration helps with bloating too"
        ),
        limitPool = listOf(
            "Excess caffeine — it can tighten cramping",
            "Very salty foods — can worsen bloating",
            "Alcohol — it can intensify cramping and disrupt sleep this week",
            "Skipping meals — low blood sugar makes cramps and fatigue feel worse"
        ),
        mealIdeaPool = listOf(
            "Lentil soup with spinach and a squeeze of lemon — iron plus vitamin C to help absorb it.",
            "Warm oatmeal with banana and a spoon of almond butter.",
            "Ginger tea and a square of dark chocolate for an easy afternoon reset.",
            "Beef and vegetable stew — iron-rich and gentle on the stomach."
        ),
        mind = "Rest is productive. Lower your to-do list, sleep early, and say no without guilt.",
        journalPool = listOf(
            "What can I take off my plate this week without guilt?",
            "Where do I need to ask for help instead of pushing through?",
            "What's one thing from this past cycle I'm proud of?",
            "What would \"enough\" look like today, not \"more\"?",
            "What does my body actually need from me right now?",
            "What's one thing I can let go of until next week?",
            "Who could I lean on a little more this week?"
        ),
        mindsetTipPool = listOf(
            "Lower the bar on purpose this week — showing up gently still counts.",
            "Rest isn't falling behind — it's part of the same cycle that gives you your strongest week later.",
            "You don't owe anyone your usual pace today.",
            "Small and slow still counts as moving forward."
        ),
        stepTarget = 0.7)
    CyclePhase.FOLLICULAR -> PhasePool(
        whyFeelPool = listOf(
            "Estrogen is climbing, bringing rising energy, sharper focus, and more motivation day by day.",
            "Your body is rebuilding energy reserves right now — this is often the clearest-headed stretch of your whole cycle.",
            "As estrogen rises, many women feel more up for new, harder or more social things. Notice whether that's true for you."
        ),
        move = "Energy is rising — try a brisk walk, cardio, or something new.",
        moveIdeasPool = listOf(
            "Brisk walk or light jog, building pace through the week",
            "Try a new class or activity you've been curious about",
            "Strength training — a good window to progress your weights",
            "A longer walk outdoors to match your rising energy",
            "Add a second, shorter walk later in the day if energy allows",
            "Dance, cycling, or anything playful that doesn't feel like \"exercise\"",
            "Set a small personal challenge for this week while motivation is rising"
        ),
        nourish = "Fresh, light foods: leafy greens, citrus, fermented foods, lean protein.",
        eatMorePool = listOf(
            "Leafy greens and fresh vegetables",
            "Citrus and other vitamin-C-rich fruit",
            "Fermented foods — yogurt, kimchi, sauerkraut",
            "Lean protein to support your activity",
            "Fresh herbs and lighter dressings over heavy sauces",
            "Nuts and seeds for steady energy between meals"
        ),
        limitPool = listOf(
            "Heavy, greasy meals that weigh you down",
            "Relying on caffeine instead of food for energy",
            "Skipping breakfast — your appetite is usually more reliable this week, use it",
            "Overloading on sugar just because energy feels high"
        ),
        mealIdeaPool = listOf(
            "A big veggie-forward salad with grilled chicken or chickpeas and a citrus dressing.",
            "Greek yogurt with berries, seeds, and a drizzle of honey.",
            "Stir-fried vegetables with tofu or shrimp and a light soy-ginger sauce.",
            "A fresh herb and citrus grain salad — quinoa, parsley, orange segments."
        ),
        mind = "Great time to plan, learn something new, and start projects.",
        journalPool = listOf(
            "What's one goal I want to make real progress on this week?",
            "What new thing do I want to try before this window passes?",
            "Where am I feeling the most momentum right now?",
            "What habit do I want to lock in while motivation is high?",
            "What's one idea I've been sitting on that I could finally start?",
            "Who do I want to reach out to while my energy is up?",
            "What would I do this week if I weren't afraid of starting badly?"
        ),
        mindsetTipPool = listOf(
            "Use this rising energy to start — the follicular phase rewards new beginnings.",
            "Momentum is easiest to build right now — stack one small win on another.",
            "This is a good week to say yes to something you'd normally hesitate on.",
            "Plant the seeds now; your ovulation-week energy will carry them further."
        ),
        stepTarget = 1.1)
    CyclePhase.OVULATION -> PhasePool(
        whyFeelPool = listOf(
            "Estrogen peaks and a short LH surge triggers ovulation — energy, confidence, and sociability often peak right alongside it.",
            "For many women this is one of the best-feeling weeks of the cycle, though it varies from person to person.",
            "Testosterone also ticks up briefly around ovulation, which is part of why drive and confidence often feel sharper right now."
        ),
        move = "Peak power — your strongest workouts and longest walks.",
        moveIdeasPool = listOf(
            "Your hardest workout of the week — intervals, heavy lifting, a long run",
            "A longer or faster walk than usual",
            "Group or partnered activity — energy and confidence are high",
            "Go for a personal best if you've been building toward one",
            "Try the workout you've been putting off because it felt too hard",
            "A competitive activity — a class, a sport, a challenge with a friend",
            "Push your longest walk of the month today if your schedule allows"
        ),
        nourish = "Fiber and antioxidants: berries, vegetables, whole grains, plenty of water.",
        eatMorePool = listOf(
            "Berries and other antioxidant-rich fruit",
            "Plenty of water — hydration needs rise with intensity",
            "Whole grains for sustained energy",
            "Healthy fats — avocado, nuts, olive oil",
            "A protein-rich breakfast to match your activity level",
            "Electrolytes if you're training harder than usual today"
        ),
        limitPool = listOf(
            "Skipping meals before a hard workout — this isn't the phase to under-fuel",
            "Under-hydrating on a high-intensity day",
            "Overcommitting your whole week on this one high-energy day",
            "Ignoring real fatigue signals just because you \"should\" feel great"
        ),
        mealIdeaPool = listOf(
            "A hearty grain bowl — quinoa, roasted vegetables, avocado, and a protein of your choice.",
            "Salmon with sweet potato and steamed greens — protein and antioxidants together.",
            "A berry-and-spinach smoothie with protein powder before a hard session.",
            "A big mixed-bean chili — fiber, protein, and plenty of color."
        ),
        mind = "Confidence and communication peak — schedule big conversations and social plans now.",
        journalPool = listOf(
            "What conversation have I been putting off that I could have today?",
            "Where do I feel most confident right now, and why?",
            "What social connection do I want to invest in this week?",
            "What's one bold ask I could make while I'm feeling this strong?",
            "What would I attempt if I were certain I'd succeed?",
            "Who in my life would benefit from hearing from me today?",
            "What's one thing I've been afraid to say out loud?"
        ),
        mindsetTipPool = listOf(
            "Schedule the hard conversation or the big ask now — your confidence is working with you this week.",
            "This is your highest-leverage week — spend it on what matters most.",
            "Say the bold thing today; you're less likely to talk yourself out of it than usual.",
            "Peak energy is a resource — spend it deliberately, not just busily."
        ),
        stepTarget = 1.25)
    CyclePhase.LUTEAL -> PhasePool(
        whyFeelPool = listOf(
            "Progesterone rises then falls — it's common to feel more inward, hungrier, or more sensitive to stress as the phase goes on.",
            "Your body temperature and resting heart rate rise a little this week, and many women feel more tired. A dip in energy is common and not a failure of willpower.",
            "As progesterone falls late in this phase, mood and patience can dip — that's physiology, not a character flaw."
        ),
        move = "Steady, moderate movement. Walks and strength over intensity.",
        moveIdeasPool = listOf(
            "Walks and steady-state cardio over high-intensity intervals",
            "Strength training at a moderate, sustainable effort",
            "Pilates or yoga to support mood and lower-back comfort",
            "Build in an extra rest day if you're feeling drained",
            "Shorter, more frequent walks instead of one long session",
            "Swimming or cycling if impact feels like too much today",
            "A slow, unhurried walk outside to help with mood, even on a low day"
        ),
        nourish = "Complex carbs, magnesium (dark chocolate, nuts), reduce caffeine & salt.",
        eatMorePool = listOf(
            "Complex carbs — oats, sweet potato, brown rice",
            "Magnesium-rich foods — dark chocolate, nuts, pumpkin seeds",
            "Protein with every meal to help blunt cravings",
            "Fiber-rich foods to help with bloating",
            "Warm, comforting meals that still have real nutrients in them",
            "Herbal tea instead of a second coffee in the afternoon"
        ),
        limitPool = listOf(
            "Excess caffeine and salt — both can worsen bloating and irritability late in this phase",
            "Restricting food to fight cravings — eating enough actually reduces them",
            "Alcohol — it tends to hit harder and disrupt sleep more this week",
            "Packing your calendar as tightly as during your highest-energy week"
        ),
        mealIdeaPool = listOf(
            "Baked sweet potato with a pumpkin-seed topping and a side of Greek yogurt.",
            "Oatmeal with dark chocolate chips and a spoon of almond butter.",
            "A warm grain bowl — brown rice, roasted vegetables, and a soft-boiled egg.",
            "Dark chocolate and a handful of walnuts if a craving hits mid-afternoon."
        ),
        mind = "Turn inward. Finish tasks, journal, and give yourself extra margin for mood changes.",
        journalPool = listOf(
            "What's weighing on me that I haven't said out loud?",
            "What unfinished task would feel good to close out before my next period?",
            "Where do I need extra margin or patience with myself this week?",
            "What boundary do I need to protect right now?",
            "What's one thing I can simplify instead of pushing through?",
            "Where have I been harder on myself than I'd be on a friend?",
            "What does rest look like for me this week, specifically?"
        ),
        mindsetTipPool = listOf(
            "Expect lower patience this week — build in margin instead of fighting it.",
            "Cravings and lower mood here are physiology, not a lack of discipline.",
            "Protect one evening this week with nothing on the calendar.",
            "Finishing small things now will feel better than starting big things."
        ),
        stepTarget = 0.9)
}

/** Resolves today's phase plan: a fresh daily slice of each content pool, so a
 *  multi-day phase shows real variety instead of the same static card every day. */
fun phasePlan(phase: CyclePhase, daySeed: Int = todayEpochDay()): PhasePlan {
    val p = phasePool(phase)
    return PhasePlan(
        whyFeel = dailyPick(p.whyFeelPool, daySeed),
        move = p.move,
        moveIdeas = dailyRotation(p.moveIdeasPool, 4, daySeed),
        nourish = p.nourish,
        eatMore = dailyRotation(p.eatMorePool, 4, daySeed),
        limitFoods = dailyRotation(p.limitPool, 2, daySeed),
        mealIdea = dailyPick(p.mealIdeaPool, daySeed),
        mind = p.mind,
        journalPrompts = dailyRotation(p.journalPool, 4, daySeed),
        mindsetTip = dailyPick(p.mindsetTipPool, daySeed),
        stepTarget = p.stepTarget
    )
}

// ── Daily verses (expanded for 30-day rotation) ───────────────────────────────
val DAILY_VERSES = listOf(
    DailyVerse("Be still, and know that I am God: I will be exalted among the heathen, I will be exalted in the earth.", "Psalm 46:10"),
    DailyVerse("I can do all things through Christ which strengtheneth me.", "Philippians 4:13"),
    DailyVerse("The Lord is my shepherd; I shall not want.", "Psalm 23:1"),
    DailyVerse("Trust in the Lord with all thine heart; and lean not unto thine own understanding.", "Proverbs 3:5"),
    DailyVerse("For I know the thoughts that I think toward you, saith the Lord, thoughts of peace, and not of evil, to give you an expected end.", "Jeremiah 29:11"),
    DailyVerse("Casting all your care upon him; for he careth for you.", "1 Peter 5:7"),
    DailyVerse("The Lord thy God in the midst of thee is mighty; he will save, he will rejoice over thee with joy; he will rest in his love, he will joy over thee with singing.", "Zephaniah 3:17"),
    DailyVerse("Strength and honour are her clothing; and she shall rejoice in time to come.", "Proverbs 31:25"),
    DailyVerse("Come unto me, all ye that labour and are heavy laden, and I will give you rest.", "Matthew 11:28"),
    DailyVerse("The joy of the Lord is your strength.", "Nehemiah 8:10"),
    DailyVerse("I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well.", "Psalm 139:14"),
    DailyVerse("Let your light so shine before men, that they may see your good works, and glorify your Father which is in heaven.", "Matthew 5:16"),
    DailyVerse("Be careful for nothing; but in every thing by prayer and supplication with thanksgiving let your requests be made known unto God.", "Philippians 4:6"),
    DailyVerse("He giveth power to the faint; and to them that have no might he increaseth strength.", "Isaiah 40:29"),
    DailyVerse("Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the Lord thy God is with thee whithersoever thou goest.", "Joshua 1:9"),
    DailyVerse("The Lord is my light and my salvation; whom shall I fear? the Lord is the strength of my life; of whom shall I be afraid?", "Psalm 27:1"),
    DailyVerse("Delight thyself also in the Lord; and he shall give thee the desires of thine heart.", "Psalm 37:4"),
    DailyVerse("And whatsoever ye do, do it heartily, as to the Lord, and not unto men.", "Colossians 3:23"),
    DailyVerse("Two are better than one; because they have a good reward for their labour.", "Ecclesiastes 4:9"),
    DailyVerse("Have not I commanded thee? Be strong and of a good courage; be not afraid, neither be thou dismayed: for the Lord thy God is with thee whithersoever thou goest.", "Joshua 1:9"),
    DailyVerse("Walk worthy of the vocation wherewith ye are called.", "Ephesians 4:1"),
    DailyVerse("Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105"),
    DailyVerse("But seek ye first the kingdom of God, and his righteousness; and all these things shall be added unto you.", "Matthew 6:33"),
    DailyVerse("Greater love hath no man than this, that a man lay down his life for his friends.", "John 15:13"),
    DailyVerse("I press toward the mark for the prize of the high calling of God in Christ Jesus.", "Philippians 3:14"),
    DailyVerse("Therefore if any man be in Christ, he is a new creature: old things are passed away; behold, all things are become new.", "2 Corinthians 5:17"),
    DailyVerse("And let us not be weary in well doing: for in due season we shall reap, if we faint not.", "Galatians 6:9"),
    DailyVerse("Now faith is the substance of things hoped for, the evidence of things not seen.", "Hebrews 11:1"),
    DailyVerse("Being confident of this very thing, that he which hath begun a good work in you will perform it until the day of Jesus Christ.", "Philippians 1:6"),
    DailyVerse("And be not conformed to this world: but be ye transformed by the renewing of your mind, that ye may prove what is that good, and acceptable, and perfect, will of God.", "Romans 12:2"),
)

// ── Whole-Person Daily Score (cross-tab) ───────────────────────────────────────
// One number each morning blending spiritual, physical, and body-rhythm signals —
// the cross-tab metric no single-purpose app (Hallow, Duolingo, Flo) can compute,
// because none of them see prayer, steps, and cycle/wellness data for the same user.
data class DailyScoreBreakdown(
    val spiritual: Int,   // 0-100: today's prayer / devotional / journal completion
    val physical: Int,    // 0-100: steps vs. a phase-adjusted target
    val rhythm: Int,      // 0-100: body check-in today (cycle log or men's wellness check-in)
    val overall: Int,     // 0-100: weighted blend of the three
    val label: String,    // "Thriving" / "Steady" / "Gentle Day" / "Rest & Reset"
    val focus: String      // one short line naming today's single best next move
)

fun computeDailyScore(state: AppState): DailyScoreBreakdown {
    val user = state.user
    val isMale = user.gender == UserGender.MALE

    // Spiritual: today's prayer slots, devotional, and journal — the three habit loops.
    val prayerFrac = if (state.prayerDone.isNotEmpty())
        state.prayerDone.count { it }.toFloat() / state.prayerDone.size else 0f
    var spiritual = (prayerFrac * 55).toInt()
    // Wellness mode has no devotional; a calm session completed today counts in its place.
    if (if (user.contentMode.isFaith) state.devotionalReadToday else state.audioSessionCompleted.isNotEmpty()) spiritual += 25
    if (state.journaledToday) spiritual += 20
    spiritual = spiritual.coerceIn(0, 100)

    // Physical: steps measured against a target the current body rhythm actually calls for,
    // not a flat number — so a rest day scores fairly instead of looking like a failure.
    // Same zone the Daily Coach uses (rhythm + today's check-in), so the score and the
    // plan never disagree about what kind of day this is.
    val stepTargetMultiplier = buildDailyCoachPlan(coachInputFrom(state)).stepTargetMultiplier
    val pacing = if (state.pacingMode) state.pacingPlan() else null
    // Body & energy: a flare or empty day is a rest day; a low day lowers the bar the same way the goal does.
    val body = state.bodyAdjust()
    val effectiveGoal = (pacing?.target?.takeIf { it > 0 }?.let { minOf(it.toDouble(), user.stepGoal * stepTargetMultiplier) }
        ?: (user.stepGoal * stepTargetMultiplier).coerceAtLeast(1.0)) * (if (body.rest) 1.0 else body.multiplier)
    // In pacing mode a rest day is the plan, so keeping to it scores full marks; going far over the budget doesn't.
    val physical = when {
        pacing?.rest == true || body.rest -> if (Pacing.status(state.todaySteps, 0) == Pacing.Status.OVER) 60 else 100
        pacing != null && Pacing.status(state.todaySteps, pacing.target) == Pacing.Status.OVER -> 80
        else -> ((state.todaySteps / effectiveGoal.coerceAtLeast(1.0)) * 100).toInt().coerceIn(0, 100)
    }

    // Rhythm: did they check in with their body today at all?
    val checkedInToday = state.todayCheckIn != null || if (isMale) state.checkInDoneToday
        else (state.symptomsToday.isNotEmpty() || state.periodFlowToday.isNotBlank() || state.journaledToday)
    val rhythm = if (checkedInToday) 90 else 40

    val overall = (spiritual * 0.40 + physical * 0.35 + rhythm * 0.25).toInt().coerceIn(0, 100)

    val label = when {
        overall >= 80 -> "Thriving"
        overall >= 60 -> "Steady"
        overall >= 40 -> "Gentle Day"
        else          -> "Rest & Reset"
    }

    val weakest = listOf("spiritual" to spiritual, "physical" to physical, "rhythm" to rhythm)
        .minByOrNull { it.second }!!.first
    val focus = when {
        overall >= 80        -> "You're in a strong rhythm today — keep it going."
        weakest == "spiritual" -> if (user.contentMode.isFaith) "Start with a short prayer — it lifts everything else today."
                                  else "Start with a morning intention. It lifts everything else today."
        weakest == "physical"  -> "A short walk today, even 10 minutes, will move the needle most."
        else -> if (isMale) "Log today's energy check-in — it's the quickest win available."
                else "Check in with how your body feels today."
    }

    return DailyScoreBreakdown(spiritual, physical, rhythm, overall, label, focus)
}

// ── Denominational content tracks ───────────────────────────────────────────────
// Picked once in onboarding (changeable later in Profile). Each tradition gets its
// own prayer structure and saint content — no single prayer app serves all four.
enum class FaithTradition(val label: String, val emoji: String, val description: String) {
    CATHOLIC(
        "Catholic", "✝️",
        "Daily Rosary mystery, saints, and the Hail Mary / Glory Be."
    ),
    PROTESTANT(
        "Protestant", "📖",
        "Scripture-first prayer with the ACTS model — Adoration, Confession, Thanksgiving, Supplication."
    ),
    ORTHODOX(
        "Orthodox", "☦️",
        "The Jesus Prayer, the Trisagion, and the saints of the Church."
    ),
    NON_DENOMINATIONAL(
        "Non-denominational", "🙏",
        "A simple, broadly Christian daily walk with God."
    )
}

data class Saint(val name: String, val title: String, val fact: String)

/** Rotates by day-of-year — a "Saint Spotlight," not a liturgical feast-day claim. */
fun saintOfTheDay(saints: List<Saint>): Saint {
    val dayOfYear = java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR)
    return saints[dayOfYear % saints.size]
}

val CATHOLIC_SAINTS = listOf(
    Saint("St. Francis of Assisi", "Patron of Animals & Ecology", "Founded the Franciscan order and lived a radical, joyful simplicity in love of all creation."),
    Saint("St. Teresa of Calcutta", "Missionaries of Charity", "Founded the Missionaries of Charity and served the poorest of the poor in the streets of Kolkata."),
    Saint("St. Thérèse of Lisieux", "The Little Flower", "Taught the \"Little Way\" — finding holiness in small, hidden acts of love."),
    Saint("St. Augustine of Hippo", "Doctor of the Church", "A skeptic turned bishop whose \"Confessions\" remain one of the most honest accounts of conversion ever written."),
    Saint("St. Thomas Aquinas", "Doctor of the Church", "A Dominican friar whose Summa Theologica still shapes how the Church reasons about faith."),
    Saint("St. Joan of Arc", "Maid of Orléans", "Led the French army as a teenager, trusting visions she believed came from God, and was martyred for her faith."),
    Saint("St. Ignatius of Loyola", "Founder of the Jesuits", "Wrote the Spiritual Exercises, still used today to discern God's will in daily life."),
    Saint("St. Padre Pio", "Capuchin Friar", "Known for his devotion to the Eucharist and for spending hours each day hearing confessions."),
    Saint("St. Monica", "Mother of St. Augustine", "Prayed for her son's conversion for nearly two decades before seeing it answered."),
    Saint("St. John Paul II", "Pope for 27 Years", "Traveled further than any pope before him, carrying the Gospel across the globe."),
    Saint("St. Maximilian Kolbe", "Martyr of Charity", "A Polish friar who offered his own life in a Nazi camp so a stranger with a family could live."),
    Saint("St. Catherine of Siena", "Doctor of the Church", "A mystic who fearlessly counseled popes and kings to pursue peace and reform."),
    Saint("St. Benedict of Nursia", "Father of Western Monasticism", "His Rule of balanced prayer and work still shapes monastic life 1,500 years later."),
    Saint("St. Bernadette Soubirous", "Visionary of Lourdes", "A poor, sickly teenager whose reported visions of Mary made Lourdes a place of healing pilgrimage."),
    Saint("St. Faustina Kowalska", "Apostle of Divine Mercy", "Spread devotion to the boundless mercy of God through her diary and the Divine Mercy image."),
    Saint("St. Rose of Lima", "First Saint of the Americas", "Devoted her life to prayer and care for the poor and sick in colonial Peru.")
)

val ORTHODOX_SAINTS = listOf(
    Saint("St. John Chrysostom", "The Golden-Mouthed", "An Archbishop of Constantinople so famed for his preaching that the Church's main Divine Liturgy bears his name."),
    Saint("St. Basil the Great", "Bishop of Caesarea", "Wrote a Divine Liturgy still served today and shaped the monastic rules of the Eastern Church."),
    Saint("St. Gregory the Theologian", "Archbishop of Constantinople", "Defended the doctrine of the Trinity with such clarity that the Church calls him simply \"the Theologian.\""),
    Saint("St. Nicholas of Myra", "Wonderworker", "A bishop so famed for quiet generosity that his legend became the basis for Santa Claus."),
    Saint("St. Mary of Egypt", "Penitent of the Desert", "Left a life of excess to spend decades alone in the desert in radical repentance and prayer."),
    Saint("St. Seraphim of Sarov", "Russian Wonderworker", "A monk known for his hesychastic prayer and the gentle counsel, \"Acquire a peaceful spirit.\""),
    Saint("St. Xenia of St. Petersburg", "Fool for Christ", "Gave away everything after her husband's sudden death and spent decades in humble, hidden service."),
    Saint("St. Sergius of Radonezh", "Abbot of All Russia", "Founded the Holy Trinity Lavra and became one of the most beloved spiritual fathers of Russia."),
    Saint("St. Herman of Alaska", "Enlightener of North America", "A missionary monk who defended and served the native peoples of Alaska with tireless love."),
    Saint("St. Anthony the Great", "Father of Monks", "Withdrew into the Egyptian desert to pray, becoming the model for Christian monasticism."),
    Saint("St. Mary Magdalene", "Equal to the Apostles", "The first witness of the Resurrection, honored as the \"Apostle to the Apostles.\""),
    Saint("St. Nektarios of Aegina", "Wonderworker of Aegina", "A bishop known for deep humility and for miracles of healing attributed to his intercession."),
    Saint("St. Paisios of Mount Athos", "Elder of Athos", "A 20th-century monk whose plain, practical spiritual counsel continues to guide pilgrims today."),
    Saint("St. Catherine of Alexandria", "Great Martyr", "An early martyr remembered for her wisdom and unshaken faith under persecution.")
)

data class RosaryMystery(val name: String, val meditations: List<String>)

val ROSARY_MYSTERIES = mapOf(
    "Joyful" to RosaryMystery("Joyful Mysteries", listOf(
        "The Annunciation", "The Visitation", "The Nativity",
        "The Presentation in the Temple", "The Finding in the Temple"
    )),
    "Sorrowful" to RosaryMystery("Sorrowful Mysteries", listOf(
        "The Agony in the Garden", "The Scourging at the Pillar", "The Crowning with Thorns",
        "The Carrying of the Cross", "The Crucifixion"
    )),
    "Glorious" to RosaryMystery("Glorious Mysteries", listOf(
        "The Resurrection", "The Ascension", "The Descent of the Holy Spirit",
        "The Assumption of Mary", "The Coronation of Mary"
    )),
    "Luminous" to RosaryMystery("Luminous Mysteries", listOf(
        "The Baptism in the Jordan", "The Wedding at Cana", "The Proclamation of the Kingdom",
        "The Transfiguration", "The Institution of the Eucharist"
    ))
)

/** Standard daily mystery schedule: Joyful Mon/Sat, Sorrowful Tue/Fri, Glorious Wed/Sun, Luminous Thu. */
fun rosaryMysteryForToday(): RosaryMystery {
    val key = when (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)) {
        java.util.Calendar.MONDAY, java.util.Calendar.SATURDAY -> "Joyful"
        java.util.Calendar.TUESDAY, java.util.Calendar.FRIDAY  -> "Sorrowful"
        java.util.Calendar.WEDNESDAY, java.util.Calendar.SUNDAY -> "Glorious"
        else -> "Luminous" // Thursday
    }
    return ROSARY_MYSTERIES[key]!!
}

const val HAIL_MARY = "Hail Mary, full of grace, the Lord is with thee. Blessed art thou among women, and blessed is the fruit of thy womb, Jesus. Holy Mary, Mother of God, pray for us sinners, now and at the hour of our death. Amen."
const val GLORY_BE = "Glory be to the Father, and to the Son, and to the Holy Spirit. As it was in the beginning, is now, and ever shall be, world without end. Amen."
const val JESUS_PRAYER = "Lord Jesus Christ, Son of God, have mercy on me, a sinner."
const val TRISAGION = "Holy God, Holy Mighty, Holy Immortal, have mercy on us."

data class ActsStep(val letter: String, val title: String, val prompt: String)

val ACTS_PRAYER_STEPS = listOf(
    ActsStep("A", "Adoration", "Praise God for who He is — His character, His goodness, His worth, apart from anything He gives."),
    ActsStep("C", "Confession", "Be honest with God about where you've fallen short today. He already knows — naming it brings freedom."),
    ActsStep("T", "Thanksgiving", "Thank Him for three specific things from the last day — ordinary or extraordinary."),
    ActsStep("S", "Supplication", "Bring your real requests to Him — for yourself and for others who are on your heart.")
)

/** Steps can come from the phone only if it has a step sensor AND the app may read it. Otherwise: manual logging. */
val AppState.stepsFromSensor: Boolean get() = hasStepSensor && stepPermissionGranted

/**
 * Steps per day that count in leagues, group missions and church totals (today included): what this app measured for
 * this account. Steps typed in or brought in from a backup or another account show in your own day only (GroupSteps).
 */
val AppState.groupStepHistory: Map<String, Int> get() = GroupSteps.counted(stepHistory, uncountedSteps)


/**
 * The reader's translation: the one chosen, or else one in the phone's language (a Catholic one for Catholics when there
 * is one), falling back to Douay-Rheims for Catholics and King James for everyone else.
 */
// King James first for everyone; anyone can change it in the reader or in Profile.
fun AppState.bibleTranslationId(): String = bibleTranslation.ifBlank { "KJV" }

/** Google Play build: [itemId] is being bought on the website; [sentTo] is set once the link is emailed. */
data class PlayCheckout(val itemId: String, val gift: Boolean, val sentTo: String = "")


/** A plan for several people, from the code this account redeemed: its name, the code to share, and places used. */
data class SharedPlanInfo(val label: String, val code: String, val seats: Int, val seatsUsed: Int, val planId: String = "") {
    val placesLeft: Int get() = (seats - seatsUsed).coerceAtLeast(0)
    /** "Couple", "Family", "Church · 25 people": the plan's own name, without the term ("· 1 Year"). */
    val name: String get() = (if (label.count { it == '·' } >= 1) label.substringBeforeLast(" ·") else label).removeSuffix(" plan").ifBlank { "Shared" }
    /** "Couple plan", "Family plan", "Church · 25 people". */
    val title: String get() = if ('·' in name) name else "$name plan"
}

/**
 * Whether to offer the free week at all: never used on this account, no plan running, and the server has said this
 * account on this phone can still start it (once per account and once per phone). Someone who already had it, or whose
 * phone already had it, sees no free-week offer anywhere: just the plans.
 */
fun AppState.trialOffered(now: Long = System.currentTimeMillis()): Boolean =
    user.trialUsedAt == 0L && !user.hasAnyPlan(now) && !user.isPremium && trialChecked && trialBlocked == null
