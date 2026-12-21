package com.holysteps.app.data

import java.util.Locale

// ═══════════════════════════════════════════════════════════════════════════════
// The seven paid plans. Each one includes everything in the plans below it, so a person pays for how much of the app
// they use. The free app (Freedom, steps, the guided coach, the Bible to read and hear, one song of each kind, a few AI questions) stays free.
//
// Anyone who already holds the old single Premium (the three legacy Play products), a license code, or an admin grant
// has no tier of their own, and a premium account with no tier counts as MAXIMUM, so nobody loses anything they had.
// Prices shown in the app come from Google Play; the amounts here are only what the plan costs until Play answers.
// ═══════════════════════════════════════════════════════════════════════════════

enum class BillingPeriod(val label: String, val basePlanId: String) {
    MONTHLY("Monthly", "monthly"),
    YEARLY("Yearly", "yearly")
}

enum class PlanTier(
    val rank: Int,
    val displayName: String,
    val emoji: String,
    val tagline: String,
    /** The Play subscription product. It has two base plans, "monthly" and "yearly". */
    val skuId: String,
    val monthlyUsd: Double,
    val yearlyUsd: Double,
    /** What this plan adds on top of the one below it. */
    val adds: List<String>
) {
    BASIC(1, "Basic", "🌱", "A daily rhythm of faith", "holysteps_basic", 1.99, 19.99,
        listOf("Premium Bible journeys for your walks", "Every premium Scripture memory verse", "Prayer walk map: a short prayer for each place you pass")),
    PLUS(2, "Plus", "✨", "Guidance whenever you need it", "holysteps_plus", 3.99, 39.99,
        listOf("Unlimited faith chat", "Lead up to 3 habit circles", "Host live voice rooms and prayer walks in your groups")),
    FAITH(3, "Faith", "🕊️", "Rest, prayer and worship", "holysteps_faith", 5.99, 59.99,
        listOf("The full Audio Sanctuary: every journey and soundscape")),
    FIT(4, "Fit", "👣", "Move with purpose", "holysteps_fit", 7.99, 79.99,
        listOf("Adaptive Coach with deep personalization", "Camera Form Coach for your reps", "Guided walk plans with warm-up and cool-down")),
    WELLNESS(5, "Wellness", "💚", "Know your body and your season", "holysteps_wellness", 9.99, 99.99,
        listOf("Life and Wellness Trends with 90-day charts", "Every cycle phase insight")),
    FAMILY(6, "Family", "👨‍👩‍👧", "Faith together", "holysteps_family", 12.99, 129.99,
        listOf("Family Faith Relay", "Partner coaching", "Commitment challenges", "Custom habit circles, and lead up to 5")),
    MAXIMUM(7, "Maximum", "👑", "Everything, with the deepest guidance", "holysteps_maximum", 14.99, 149.99,
        listOf("Walk check: a written coaching note on every walk", "Lead up to 10 habit circles"));

    val yearlyMonthlyEquivalent: Double get() = yearlyUsd / 12.0

    /** The plan name as shown in the app. Wellness users see "Stillness" where Faith users see "Faith"; every other name is shared. */
    fun nameFor(faith: Boolean): String = if (!faith && this == FAITH) "Stillness" else displayName

    /** The one-line pitch, in the wording for the user's content mode. */
    fun taglineFor(faith: Boolean): String = if (faith) tagline else when (this) {
        BASIC -> "A daily rhythm of wellbeing"
        FAITH -> "Rest, calm and sleep"
        FAMILY -> "Wellness together"
        else -> tagline
    }

    /** What this plan adds, in the wording for the user's content mode. Features that exist only in Faith mode are left out. */
    fun addsFor(faith: Boolean): List<String> = if (faith) adds else when (this) {
        BASIC -> listOf("Premium Walking Journeys for your walks", "Kindness walk map: a good wish for each place you pass")
        PLUS -> listOf("Unlimited coach chat", "Lead up to 3 habit circles", "Host live voice rooms and group walks")
        FAITH -> listOf("The full Stillness library: every session and soundscape")
        FAMILY -> listOf("Partner coaching", "Commitment challenges", "Custom habit circles, and lead up to 5")
        else -> adds
    }

    /** Whole-percent saving of paying yearly instead of 12 monthly payments. */
    val yearlySavingPercent: Int get() = Math.round((1.0 - yearlyUsd / (monthlyUsd * 12)) * 100).toInt()

    fun priceText(period: BillingPeriod): String =
        String.format(Locale.US, "$%.2f", if (period == BillingPeriod.MONTHLY) monthlyUsd else yearlyUsd)

    companion object {
        fun fromSku(sku: String?): PlanTier? = entries.firstOrNull { it.skuId == sku }
        fun fromName(name: String?): PlanTier? = entries.firstOrNull { it.name == name }
        fun fromRank(rank: Int): PlanTier? = entries.firstOrNull { it.rank == rank }
    }
}

// ═══════════════════════════════════════════════════════════════════════════════
// The four plans (1.4.3 on). Faith, Fitness, Cycle and Wellness are each sold on their own on the website; Complete is
// all four, Family is Complete for 6 people, and Church & groups is Complete for 10 or more ($4.99 a person a month,
// billed yearly). Outside the US the Google Play build sells the four plans and Complete through Play Billing
// (billing/PlayPlans.kt), at the same US prices; Play converts them to local currency. Each plan keeps its own end
// date on the account (faithEndsAt, fitnessEndsAt, cycleEndsAt, wellnessEndsAt), and the app reads them alongside the
// older tiers above: a feature opens for its plan, or for the older tier that included it, so nobody who bought a tier
// loses anything. Must match planAccess.ts / storeCore.ts in HolySteps-admin and the plan rules in firestore.rules.
// ═══════════════════════════════════════════════════════════════════════════════

private const val BABY_LINE = "The baby tracker: feeds, sleep, diapers, growth charts, milestones and white noise"
private const val BODY_LINE = "Body & energy: a daily log for menopause, arthritis, thyroid or chronic pain"

enum class Plan(
    /** The key the store, the account and firestore.rules use. */
    val key: String,
    val displayName: String,
    /** The name in Wellness mode, where the app has no faith content. */
    val calmName: String,
    val emoji: String,
    val tagline: String,
    val calmTagline: String,
    val features: List<String>,
    val calmFeatures: List<String>,
    val monthlyUsd: Double,
    val yearlyUsd: Double
) {
    FAITH("faith", "Faith", "Stillness", "🕊️", "Pray, rest and grow in the Word", "Rest, calm and sleep",
        listOf("Prayer walk map: a short prayer for each place you pass", "Bible bedtime stories and night prayers, for you and your kids",
            "The full Audio Sanctuary: every prayer journey and soundscape",
            "Every devotional plan, with each day's full reflection and challenge", "Verse images to share",
            "Every Bible journey for your walks", "Every Scripture memory verse",
            "Every hymn and worship song, and all your own music", "Family Faith Relay"),
        listOf("Kindness walk map: a good wish for each place you pass", "Bedtime stories and wind-downs, for you and your kids",
            "The full Stillness library: every session and soundscape",
            "Every walking journey", "Every guided plan"),
        3.00, 20.99),
    FITNESS("fitness", "Fitness", "Fitness", "👣", "Move with purpose", "Move with purpose",
        listOf("Adaptive Coach that learns your week", "Camera Form Coach for your reps", "Guided walk plans with warm-up and cool-down",
            "Walk check: a coaching note on every walk", "Commitment challenges, backed by your card if you like", "Heart insights from your ring or watch"),
        listOf("Adaptive Coach that learns your week", "Camera Form Coach for your reps", "Guided walk plans with warm-up and cool-down",
            "Walk check: a coaching note on every walk", "Commitment challenges, backed by your card if you like", "Heart insights from your ring or watch"),
        3.00, 22.99),
    CYCLE("cycle", "Women's Wellness", "Women's Wellness", "🌸", "For women — know your body and your season", "For women — know your body and your season",
        listOf("Every cycle phase insight", "Skin journal patterns through your cycle", "Cycle report to share with your doctor", "Partner coaching",
            "Life and Wellness Trends with 90-day charts", "Weekly whole-person report: what really helps you", BABY_LINE, BODY_LINE),
        listOf("Every cycle phase insight", "Skin journal patterns through your cycle", "Cycle report to share with your doctor", "Partner coaching",
            "Life and Wellness Trends with 90-day charts", "Weekly whole-person report: what really helps you", BABY_LINE, BODY_LINE),
        3.00, 20.99),
    WELLNESS("wellness", "Wellness", "Wellness", "💚", "Strength and wellness for every stage", "Strength and wellness for every stage",
        listOf("Your whole men's wellness plan: every move, meal and mindset idea, each day", "Partner coaching: deeper guidance to support your partner through every phase", "Life and Wellness Trends with 90-day charts", "Weekly whole-person report: what really helps you", "Sleep and heart insights from your ring or watch",
            "Calm check, sleep sounds and breathing insights: what calms you most and how your nights compare", BABY_LINE, BODY_LINE),
        listOf("Your whole men's wellness plan: every move, meal and mindset idea, each day", "Partner coaching: deeper guidance to support your partner through every phase", "Life and Wellness Trends with 90-day charts", "Weekly whole-person report: what really helps you", "Sleep and heart insights from your ring or watch",
            "Calm check, sleep sounds and breathing insights: what calms you most and how your nights compare", BABY_LINE, BODY_LINE),
        3.00, 20.99);

    fun nameFor(faith: Boolean): String = if (faith) displayName else calmName
    fun taglineFor(faith: Boolean): String = if (faith) tagline else calmTagline
    fun featuresFor(faith: Boolean): List<String> = if (faith) features else calmFeatures

    companion object {
        fun fromKey(key: String?): Plan? = entries.firstOrNull { it.key == key }
        val ALL: Set<Plan> = entries.toSet()
    }
}

/** What every paid plan gives, even one on its own. */
fun everyPlanPerks(faith: Boolean): List<String> =
    listOf(if (faith) "Unlimited faith chat" else "Unlimited coach chat", "Host live rooms and group walks", "Lead up to 3 habit circles",
        "Your whole journal, not just the last $JOURNAL_FREE_DAYS days", "Start groups of your own")

/** What Complete (and Family and Church, which are Complete for more people) adds on top of the four plans. */
val COMPLETE_EXTRAS = listOf("Custom habit circles, and lead up to 10")

/** When each plan ends (ms since 1970; 0 = the account never had it). */
data class PlanEnds(val faith: Long = 0L, val fitness: Long = 0L, val cycle: Long = 0L, val wellness: Long = 0L) {
    operator fun get(p: Plan): Long = when (p) {
        Plan.FAITH -> faith
        Plan.FITNESS -> fitness
        Plan.CYCLE -> cycle
        Plan.WELLNESS -> wellness
    }

    fun with(p: Plan, end: Long): PlanEnds = when (p) {
        Plan.FAITH -> copy(faith = end)
        Plan.FITNESS -> copy(fitness = end)
        Plan.CYCLE -> copy(cycle = end)
        Plan.WELLNESS -> copy(wellness = end)
    }

    fun active(now: Long): Set<Plan> = Plan.entries.filter { this[it] > now }.toSet()

    /** Only clear the legacy premium flags after an explicit loss and with no other active coverage. */
    fun canClearGrant(now: Long, confirmedEnd: Boolean, hasPlaySubscription: Boolean, playExpiresAt: Long): Boolean =
        confirmedEnd && !hasPlaySubscription && playExpiresAt <= now && active(now).isEmpty()

    fun preservingMissingFrom(saved: PlanEnds): PlanEnds = Plan.entries.fold(this) { result, plan ->
        if (result[plan] == 0L) result.with(plan, saved[plan]) else result
    }

    /** A free week gives access but never represents a purchased subscription. */
    fun ownedForPricing(trialUsedAt: Long, now: Long): Set<Plan> =
        active(now).filterNot { FreeWeek.isFreeWeekEnd(trialUsedAt, this[it]) }.toSet()

    /** The next end still to come, or 0: when the app should look at the plans again. */
    fun nextEnd(now: Long): Long = Plan.entries.map { this[it] }.filter { it > now }.minOrNull() ?: 0L

    /** The latest end among [plans] (0 if none has one). */
    fun latest(plans: Collection<Plan>): Long = plans.maxOfOrNull { this[it] } ?: 0L

    companion object {
        fun of(map: Map<Plan, Long>): PlanEnds = Plan.entries.fold(PlanEnds()) { e, p -> e.with(p, map[p] ?: 0L) }
    }
}

/**
 * What an older tier covers. The tiers included every tier below them: Basic, Plus and Faith (1-3) were faith
 * features, Fit (4) added fitness, and Wellness, Family and Maximum (5-7) had some of every plan. Must match
 * tierPlans in storeCore.ts and firestore.rules. Used only where new time stacks after an older license and for
 * showing what someone has: feature gates use the older tier's own rank, so an older tier opens exactly what it did.
 */
fun tierPlans(rank: Int): Set<Plan> = when (rank) {
    1, 2, 3 -> setOf(Plan.FAITH)
    4 -> setOf(Plan.FAITH, Plan.FITNESS)
    else -> Plan.ALL
}

/**
 * Everything the app can lock. Each feature opens with any one of its [plans] (all four when [needsAll]), or with an
 * older tier from [minTier] up, which is what it took before the four plans.
 */
enum class Feature(val minTier: PlanTier, val plans: Set<Plan>, val label: String, val needsAll: Boolean = false) {
    BIBLE_JOURNEYS(PlanTier.BASIC, setOf(Plan.FAITH), "Premium Bible journeys"),
    VERSES_PREMIUM(PlanTier.BASIC, setOf(Plan.FAITH), "Premium Scripture verses"),
    SANCTUARY_FULL(PlanTier.FAITH, setOf(Plan.FAITH), "Full Audio Sanctuary"),
    /** Any chapter read aloud (the most-read by the narrators); free people hear a two-verse preview. */
    BIBLE_AUDIO(PlanTier.FAITH, setOf(Plan.FAITH), "Listen to the Bible"),
    /** Starting a devotional plan (one already started can always be finished). Free before the four plans, so every older tier has it. */
    DEVOTIONAL_PLANS(PlanTier.BASIC, setOf(Plan.FAITH), "Devotional plans"),
    FAMILY_RELAY(PlanTier.FAMILY, setOf(Plan.FAITH), "Family Faith Relay"),
    /** A prayer (in Wellness mode, a kind wish) for each place you pass on an outdoor walk. */
    PRAYER_WALK_MAP(PlanTier.BASIC, setOf(Plan.FAITH), "Prayer walk map"),
    ADAPTIVE_COACH(PlanTier.FIT, setOf(Plan.FITNESS), "Adaptive Coach personalization"),
    FORM_COACH(PlanTier.FIT, setOf(Plan.FITNESS), "Camera Form Coach"),
    WALK_PLUS(PlanTier.FIT, setOf(Plan.FITNESS), "Guided walk plans and every insight"),
    WALK_AI_CHECK(PlanTier.MAXIMUM, setOf(Plan.FITNESS), "Walk check"),
    REAL_STAKES(PlanTier.FAMILY, setOf(Plan.FITNESS), "Commitment challenges"),
    /** Sleep and heart from a ring or watch. Steps from one stay free. */
    WEARABLE_INSIGHTS(PlanTier.BASIC, setOf(Plan.FITNESS, Plan.WELLNESS), "Sleep and heart insights"),
    CYCLE_INSIGHTS(PlanTier.WELLNESS, setOf(Plan.CYCLE), "Cycle insights"),
    PARTNER_COACHING(PlanTier.FAMILY, setOf(Plan.CYCLE, Plan.WELLNESS), "Partner coaching"),
    TRENDS(PlanTier.WELLNESS, setOf(Plan.CYCLE, Plan.WELLNESS), "Life and Wellness Trends"),
    MENS_HEALTH(PlanTier.BASIC, setOf(Plan.WELLNESS), "The men's wellness plan"),
    /** The full Men's Mental Health audio library (two sessions and two talks stay free). */
    MENS_MIND_AUDIO(PlanTier.BASIC, setOf(Plan.WELLNESS), "Men's Mental Health audio"),
    /** The full Women's Mental Health audio library (two sessions and two talks stay free). */
    WOMEN_MIND_AUDIO(PlanTier.BASIC, setOf(Plan.CYCLE), "Women's Mental Health audio"),
    AI_UNLIMITED(PlanTier.PLUS, Plan.ALL, "Unlimited faith chat"),
    /** Starting or scheduling a live room. Joining one is free. The server checks the same (live.ts). */
    LIVE_ROOMS(PlanTier.PLUS, Plan.ALL, "Host live rooms"),
    HABIT_TEMPLATES(PlanTier.FAMILY, Plan.ALL, "Custom habit circles", needsAll = true),
    // Free in earlier versions: every older tier keeps them (minTier BASIC), and the two trackers stay open on a phone that
    // already held records when they became part of a plan (AppViewModel.legacyTrackers).
    BABY_TRACKER(PlanTier.BASIC, setOf(Plan.CYCLE, Plan.WELLNESS), "The baby tracker"),
    BODY_ENERGY(PlanTier.BASIC, setOf(Plan.CYCLE, Plan.WELLNESS), "The body & energy log"),
    /** Every song. Free plays one worship song, one hymn and one of the person's own. */
    HYMNS(PlanTier.BASIC, setOf(Plan.FAITH), "Every hymn and worship song"),
    /** Adding a highlight, a note or a verse image. Reading the Bible, and the marks already made, stay free. */
    BIBLE_NOTES(PlanTier.BASIC, setOf(Plan.FAITH), "Verse images"),
    /** Journal entries older than [JOURNAL_FREE_DAYS] days. Writing is free, and nothing is ever deleted. */
    JOURNAL_HISTORY(PlanTier.BASIC, Plan.ALL, "Your whole journal"),
    /** Joining or starting a group, and anything done with other people (the prayer wall, circles). Any plan.
     *  Scripture duels are free for everyone. */
    CREATE_GROUP(PlanTier.BASIC, Plan.ALL, "Groups and activities with others"),
    /** Seeing and joining a church: all four plans (Complete, or a Family or Church seat). */
    CHURCH(PlanTier.FAMILY, Plan.ALL, "Your church", needsAll = true)
}

/** Free people see this many days of their journal; the rest waits, untouched, behind any plan. */
const val JOURNAL_FREE_DAYS = 7

/** A free devotional shows every part for this many days; after that the reflection and challenge need the Faith plan. */
const val DEVOTIONAL_FREE_DAYS = 3

/** The journal entries to show: all of them with a plan, otherwise the last [JOURNAL_FREE_DAYS] days. */
fun visibleJournal(entries: List<JournalEntry>, fullHistory: Boolean, now: Long = PlanClock.now()): List<JournalEntry> =
    if (fullHistory) entries else entries.filter { it.timestampMs >= now - JOURNAL_FREE_DAYS * 86_400_000L }

/** True when today's devotional shows its reflection and challenge: with the plan, or in the first free days. */
fun UserProfile.fullDevotional(day: Int, now: Long = PlanClock.now()): Boolean =
    day <= DEVOTIONAL_FREE_DAYS || canUse(Feature.DEVOTIONAL_PLANS, now)

/** The plan to name for this feature: one of the four plans in the website build, the older tier in the Play build. */
fun Feature.planLabel(faith: Boolean, webStore: Boolean = WebPayments.ENABLED): String = when {
    !webStore -> minTier.nameFor(faith)
    needsAll -> "Complete"
    plans.size == Plan.entries.size -> "any plan"
    else -> Plan.entries.filter { it in plans }.joinToString(" or ") { it.nameFor(faith) }
}

/** What the paywall should offer when it opens because of [reason]: the cheapest plan that unlocks it. */
fun PaywallReason.suggestedTier(currentRank: Int = 0): PlanTier? = when (this) {
    PaywallReason.AI_CHAT_LIMIT -> Feature.AI_UNLIMITED.minTier
    PaywallReason.PREMIUM_JOURNEY -> Feature.BIBLE_JOURNEYS.minTier
    PaywallReason.PREMIUM_AUDIO, PaywallReason.SANCTUARY -> Feature.SANCTUARY_FULL.minTier
    PaywallReason.BIBLE_AUDIO -> Feature.BIBLE_AUDIO.minTier
    PaywallReason.PREMIUM_VERSES -> Feature.VERSES_PREMIUM.minTier
    PaywallReason.PRAYER_WALK_MAP -> Feature.PRAYER_WALK_MAP.minTier
    PaywallReason.PREMIUM_DEVOTIONAL -> Feature.DEVOTIONAL_PLANS.minTier
    PaywallReason.TRENDS -> Feature.TRENDS.minTier
    PaywallReason.CYCLE_INSIGHTS, PaywallReason.CYCLE_EXPORT -> Feature.CYCLE_INSIGHTS.minTier
    PaywallReason.ADAPTIVE_COACH -> Feature.ADAPTIVE_COACH.minTier
    PaywallReason.CAMERA_FORM_COACH -> Feature.FORM_COACH.minTier
    PaywallReason.WALK_PLUS -> Feature.WALK_PLUS.minTier
    PaywallReason.WALK_AI_CHECK -> Feature.WALK_AI_CHECK.minTier
    PaywallReason.WEARABLE_INSIGHTS -> Feature.WEARABLE_INSIGHTS.minTier
    PaywallReason.MENS_HEALTH -> Feature.MENS_HEALTH.minTier
    PaywallReason.MENS_MIND_AUDIO -> Feature.MENS_MIND_AUDIO.minTier
    PaywallReason.WOMEN_MIND_AUDIO -> Feature.WOMEN_MIND_AUDIO.minTier
    PaywallReason.REAL_STAKES_CHALLENGE -> Feature.REAL_STAKES.minTier
    PaywallReason.FAMILY_RELAY -> Feature.FAMILY_RELAY.minTier
    PaywallReason.PARTNER_COACHING -> Feature.PARTNER_COACHING.minTier
    PaywallReason.HABIT_CIRCLES -> Feature.HABIT_TEMPLATES.minTier
    PaywallReason.LIVE_ROOMS -> Feature.LIVE_ROOMS.minTier
    // Hitting the circle limit: the next plan that raises it.
    PaywallReason.HABIT_CIRCLE_LIMIT -> when {
        currentRank < PlanTier.PLUS.rank -> PlanTier.PLUS
        currentRank < PlanTier.FAMILY.rank -> PlanTier.FAMILY
        else -> PlanTier.MAXIMUM
    }
    PaywallReason.BABY_TRACKER -> Feature.BABY_TRACKER.minTier
    PaywallReason.BODY_ENERGY -> Feature.BODY_ENERGY.minTier
    PaywallReason.HYMNS -> Feature.HYMNS.minTier
    PaywallReason.BIBLE_NOTES -> Feature.BIBLE_NOTES.minTier
    PaywallReason.CREATE_GROUP -> Feature.CREATE_GROUP.minTier
    PaywallReason.CHURCH -> Feature.CHURCH.minTier
    PaywallReason.JOURNAL_LIMIT -> Feature.JOURNAL_HISTORY.minTier
    PaywallReason.GENERIC -> null
}

/** Which of the four plans the website paywall points at for [reason] (null = Complete, or the reason fits any plan). */
fun PaywallReason.suggestedPlan(user: UserProfile): Plan? = when (this) {
    PaywallReason.PREMIUM_JOURNEY, PaywallReason.PREMIUM_AUDIO, PaywallReason.SANCTUARY, PaywallReason.PREMIUM_VERSES,
    PaywallReason.PREMIUM_DEVOTIONAL, PaywallReason.FAMILY_RELAY, PaywallReason.PRAYER_WALK_MAP, PaywallReason.BIBLE_AUDIO,
    PaywallReason.HYMNS, PaywallReason.BIBLE_NOTES -> Plan.FAITH
    PaywallReason.ADAPTIVE_COACH, PaywallReason.CAMERA_FORM_COACH, PaywallReason.WALK_PLUS, PaywallReason.WALK_AI_CHECK,
    PaywallReason.REAL_STAKES_CHALLENGE -> Plan.FITNESS
    PaywallReason.WEARABLE_INSIGHTS -> if (user.gender == UserGender.MALE) Plan.WELLNESS else Plan.FITNESS
    PaywallReason.CYCLE_INSIGHTS, PaywallReason.CYCLE_EXPORT, PaywallReason.PARTNER_COACHING -> Plan.CYCLE
    PaywallReason.TRENDS -> if (user.gender == UserGender.MALE) Plan.WELLNESS else Plan.CYCLE
    PaywallReason.MENS_HEALTH, PaywallReason.MENS_MIND_AUDIO -> Plan.WELLNESS
    PaywallReason.WOMEN_MIND_AUDIO -> Plan.CYCLE
    PaywallReason.BABY_TRACKER, PaywallReason.BODY_ENERGY -> if (user.gender == UserGender.MALE) Plan.WELLNESS else Plan.CYCLE
    PaywallReason.AI_CHAT_LIMIT, PaywallReason.LIVE_ROOMS, PaywallReason.HABIT_CIRCLES, PaywallReason.HABIT_CIRCLE_LIMIT,
    PaywallReason.CREATE_GROUP, PaywallReason.CHURCH, PaywallReason.JOURNAL_LIMIT, PaywallReason.GENERIC -> null
}

/**
 * The older tier's rank that counts for gating (0 for none): its own rank, or everything (Maximum) for premium with no
 * tier recorded (the old single Premium, an older code, a comp). A license or admin grant counts as the plan it names.
 */
fun effectiveRank(isPremium: Boolean, tier: PlanTier?): Int =
    if (!isPremium) 0 else (tier?.rank ?: PlanTier.MAXIMUM.rank)

/** No plan counts on a changed copy of the app, while the phone is overdue to check in with the server (see PlanClock),
 *  or on a build the server has blocked: the one gate is [EntitlementGate]. */
private val plansClosed: Boolean get() = EntitlementGate.closed

/** A plan's name as this person sees it: "Stillness" for Faith in Wellness mode; every other plan keeps its own name. */
fun UserProfile.nameOf(p: Plan): String =
    p.nameFor(contentMode.isFaith)

fun UserProfile.planRank(): Int = if (plansClosed || !EntitlementGate.legacyTiers) 0 else effectiveRank(isPremium, subscriptionTier)

/** The four plans running on this account now (a free week included). Older tiers aren't in here: see [heldPlans]. */
fun UserProfile.runningPlans(now: Long = PlanClock.now()): Set<Plan> = if (plansClosed) emptySet() else planEnds.active(now)

/** Every plan this person has now, from the four plans or from an older tier, for showing what they have. */
fun UserProfile.heldPlans(now: Long = PlanClock.now()): Set<Plan> =
    runningPlans(now) + (if (planRank() > 0) tierPlans(planRank()) else emptySet())

fun UserProfile.hasAnyPlan(now: Long = PlanClock.now()): Boolean = planRank() > 0 || runningPlans(now).isNotEmpty()

/** True when there is nothing left to unlock: all four plans, the top older tier, a lifetime grant. Such a person never sees an upgrade. */
fun UserProfile.hasAllPlans(now: Long = PlanClock.now()): Boolean =
    planRank() >= PlanTier.MAXIMUM.rank || runningPlans(now).containsAll(Plan.ALL)

/** Free for everyone: the whole Bible to read and to hear (our narrators included), with highlights and notes.
 *  Devotional plans and verse images come with the Faith plan (verse images check hasPaid(BIBLE_NOTES) in the reader). */
val FREE_LIKE_BIBLE_APPS = setOf(Feature.BIBLE_AUDIO, Feature.BIBLE_NOTES)

/** The admin console's "Free or paid" choices (Feature names), loaded by PlanOverridesLoader. They come before the
 *  app's own rules: "free" opens a feature for everyone, "paid" puts a normally free one behind its plan. */
object PlanOverrides {
    @Volatile var free: Set<String> = emptySet()
    @Volatile var paid: Set<String> = emptySet()
}

fun UserProfile.canUse(feature: Feature, now: Long = PlanClock.now()): Boolean =
    feature.name in PlanOverrides.free ||
        // Bible listening is free for everyone, always (owner rule): an admin "paid" override can't lock it.
        feature == Feature.BIBLE_AUDIO ||
        (feature in FREE_LIKE_BIBLE_APPS && feature.name !in PlanOverrides.paid) || hasPaid(feature, now)

/** The plan check alone, ignoring what's free: for things that used to ride along with a now-free feature. */
fun UserProfile.hasPaid(feature: Feature, now: Long = PlanClock.now()): Boolean {
    if (planRank() >= feature.minTier.rank) return true
    val running = runningPlans(now)
    return if (feature.needsAll) running.containsAll(Plan.ALL) else feature.plans.any { it in running }
}

/**
 * Until when [feature] stays open for this person, for things that run later without the app open (a reminder that
 * picks a session): 0 when it isn't open now, Long.MAX_VALUE when it doesn't end on a date (free, an older tier or a
 * grant without one), otherwise the end of the plan (or, for Complete-only features, the plans) that opens it.
 */
fun UserProfile.accessUntil(feature: Feature, now: Long = PlanClock.now()): Long {
    if (!canUse(feature, now)) return 0L
    if (feature.name in PlanOverrides.free || feature == Feature.BIBLE_AUDIO ||
        (feature in FREE_LIKE_BIBLE_APPS && feature.name !in PlanOverrides.paid) || planRank() >= feature.minTier.rank) return Long.MAX_VALUE
    val running = runningPlans(now)
    return if (feature.needsAll) Plan.ALL.minOf { planEnds[it] }
    else feature.plans.filter { it in running }.maxOfOrNull { planEnds[it] } ?: 0L
}

/** Habit circles this person may lead: 1 free; 3 with any plan or Plus; 5 with Family (older tier); 10 with Complete or Maximum. */
fun UserProfile.habitCircleLimit(now: Long = PlanClock.now()): Int {
    val byTier = when {
        planRank() >= PlanTier.MAXIMUM.rank -> HABIT_CIRCLE_PREMIUM_LIMIT
        planRank() >= PlanTier.FAMILY.rank -> HABIT_CIRCLE_FAMILY_LIMIT
        planRank() >= PlanTier.PLUS.rank -> HABIT_CIRCLE_PLUS_LIMIT
        else -> HABIT_CIRCLE_FREE_LIMIT
    }
    val running = runningPlans(now)
    val byPlan = when {
        running.containsAll(Plan.ALL) -> HABIT_CIRCLE_PREMIUM_LIMIT
        running.isNotEmpty() -> HABIT_CIRCLE_PLUS_LIMIT
        else -> HABIT_CIRCLE_FREE_LIMIT
    }
    return maxOf(byTier, byPlan)
}

const val HABIT_CIRCLE_PLUS_LIMIT = 3
const val HABIT_CIRCLE_FAMILY_LIMIT = 5

/** People a walk safety circle can hold: the larger size with the Fitness plan or an older Family tier and up (the server checks the same, safetyCore.circleLimitFor). */
fun UserProfile.safetyCircleLimit(now: Long = PlanClock.now()): Int =
    if (Plan.FITNESS in runningPlans(now)) SAFETY_FAMILY_CIRCLE_MAX else SafetyLogic.circleLimit(planRank())

/** "Complete", "Faith + Cycle", or for an older tier its own name ("Maximum" for old Premium, an older code or a comp). */
fun UserProfile.planName(now: Long = PlanClock.now()): String {
    val running = runningPlans(now)
    val faith = contentMode.isFaith
    return when {
        running.containsAll(Plan.ALL) -> "Complete"
        running.isNotEmpty() && planRank() == 0 -> Plan.entries.filter { it in running && !planIsForOthers(it) }.ifEmpty { Plan.entries.filter { it in running } }.joinToString(" + ") { nameOf(it) }
        planRank() > 0 -> (subscriptionTier ?: PlanTier.MAXIMUM).nameFor(faith)
        else -> "Free"
    }
}

/** Among several active purchases, the one that grants the most: highest rank wins; an old single Premium counts as the top rank. */
fun rankOfProduct(sku: String): Int =
    PlanTier.fromSku(sku)?.rank
        ?: if (SubscriptionPlan.entries.any { it.skuId == sku }) PlanTier.MAXIMUM.rank else 0


// ── Which plans fit this person ──────────────────────────────────────────────────
// Built from what they answered in setup, so the plans offered (after setup, on the paywall, in Plans and pricing)
// match the person: never the women's Cycle plan to a man or the men's Wellness plan to a woman.

/** A plan made for the other sex: not offered to this person on its own (it still comes inside Complete and Family). */
fun UserProfile.planIsForOthers(p: Plan): Boolean =
    (p == Plan.CYCLE && gender == UserGender.MALE) || (p == Plan.WELLNESS && gender == UserGender.FEMALE)

/** The individual plans this person sees, in the order that fits them best (see [fittingPlans]). */
fun UserProfile.plansToOffer(): List<Plan> {
    val fit = fittingPlans()
    return Plan.entries.filterNot { planIsForOthers(it) }.sortedBy { p -> fit.indexOf(p).let { if (it < 0) 99 else it } }
}

/**
 * The plans that match the setup answers, best first:
 *  - their body plan: Cycle for a woman in any season (periods, perimenopause, after menopause), Wellness for a man;
 *  - Faith (Calm in Wellness mode) when they chose Faith, or picked prayer, Bible, peace or sleep goals;
 *  - Fitness when they picked a walking, strength or discipline goal, or set a goal of 10,000 steps or more.
 */
fun UserProfile.fittingPlans(): List<Plan> {
    val g = goals.joinToString(" ").lowercase(Locale.US)
    fun has(vararg w: String) = w.any { it in g }
    val out = mutableListOf<Plan>()
    when (gender) {
        UserGender.FEMALE -> out += Plan.CYCLE
        UserGender.MALE -> out += Plan.WELLNESS
        else -> {}
    }
    if (contentMode.isFaith || has("pray", "bible", "peace", "calm", "anxious", "anxiety", "sleep")) out += Plan.FAITH
    if (has("walk", "stronger", "fitter", "discipline", "fitness") || stepGoal >= 10_000) out += Plan.FITNESS
    if (out.isEmpty()) out += Plan.FITNESS
    return out
}

/** What to put first after setup: Complete when two or more plans fit (all four for about what those plans cost apart; the
 *  setup card says whether it's less, the same or a little more), else the one. */
fun UserProfile.recommendsComplete(): Boolean = fittingPlans().size >= 2


/** The words on a paid feature a person can't use yet: "🔒 Faith plan" (or both plans when either unlocks it).
 *  Paid features show this, grayed out and not tappable, so a person sees what needs a plan before tapping. */
fun Feature.lockLabel(faithMode: Boolean = true): String {
    val shown = if (plans.size >= Plan.ALL.size) "Any plan"
        else plans.joinToString(" or ") { if (faithMode) it.displayName else it.calmName } + " plan"
    return "🔒 " + shown
}
