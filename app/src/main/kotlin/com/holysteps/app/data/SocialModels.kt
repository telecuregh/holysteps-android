package com.holysteps.app.data

/**
 * Data models for the Firebase-backed social/competitive features (Phase 2/3 of
 * the roadmap): Leagues, Faith Leagues, Scripture Memory Duels, Family Faith
 * Relay, Active Partner Coaching, and Cycle Circles.
 *
 * There is no backend server or Cloud Functions layer (Spark/free plan only) —
 * every write is issued directly by a client and shaped by Firestore security
 * rules (see app/firestore.rules). The `*Doc` classes below are the literal
 * Firestore document shape: field names here MUST match the rules exactly, and
 * every property needs a default so the Firestore SDK's reflection-based
 * `toObject()` can construct one with its generated no-arg constructor.
 */

// ════════════════════════════════════════════════════════════════════════════
// Shared
// ════════════════════════════════════════════════════════════════════════════

/** Minimal public gamification profile synced to /users/{uid}. Never holds
 *  cycle/health data — that stays local to the device via DataStore.
 *
 *  [isPremium]/[subscriptionPlan]/[premiumSince] are synced here (by the
 *  client itself, right after Google Play Billing confirms a purchase/
 *  restore — see BillingManager) purely so the admin console has something
 *  to read; there is no backend receipt verification (Spark plan, no Cloud
 *  Functions), so this carries the same trust level as the on-device
 *  `AppState.isPremium` flag it mirrors, not a stronger one.
 *
 *  [banned] is admin-only: firestore.rules forbids the client from ever
 *  writing this field on its own /users/{uid} doc, so it can only be set
 *  from the admin console (which uses the Admin SDK and bypasses rules). */
data class PublicUserDoc(
    val displayName: String = "",
    val prayerStreak: Int = 0,
    val weeklySteps: Long = 0L,
    val duelRating: Int = 1000,
    val lastActiveAt: Long = 0L,
    /** The installed app's versionName (BuildConfig.VERSION_NAME), refreshed
     *  every time the identity-bootstrap profile sync runs (roughly once per
     *  app open). Purely informational — lets the admin console's "Updates"
     *  view show real version adoption across the install base instead of
     *  guessing from APK download counts. */
    val appVersion: String = "",
    /** Privacy-preserving self-attestation used only to gate public community posting and live voice. */
    val adultConfirmed: Boolean = false,
    val isPremium: Boolean = false,
    val subscriptionPlan: String = "",
    val premiumSince: Long = 0L,
    val banned: Boolean = false,
    /** Admin-only, like [banned]: set from the admin console (Admin SDK) when
     *  an admin comps a user full access without a Play Billing purchase.
     *  firestore.rules forbids the client from writing this on its own doc.
     *  When true, [isPremium] is true "because of this grant" rather than a
     *  subscription, and the app must not let a billing "no entitlement"
     *  result clear isPremium while this stays true — see
     *  AppViewModel's BillingManager.PurchaseEvent.NoActiveEntitlement
     *  handling and observeOwnPremiumGrant(). */
    val adminGrantedPremium: Boolean = false,
    /** The /licenses/{code} doc id this account redeemed, if any — purely
     *  informational (admin support/debugging) and the anchor firestore.rules
     *  uses to verify a redemption write; see LicenseDoc and
     *  FirebaseRepository.redeemLicenseCode. */
    val redeemedLicenseCode: String = "",
    /** When this account's current premium grant stops being valid — 0 means
     *  "no expiry" (a comp code, or a Play Billing subscription, which is
     *  tracked by Play itself, not this field). Set only by
     *  [FirebaseRepository.redeemLicenseCode] when the redeemed license
     *  carries a [LicenseDoc.premiumDurationDays] (i.e. a *purchased*
     *  1-year/2-year license, never a lifetime grant — see firestore.rules'
     *  isValidLicenseRedemption, which checks this value actually matches
     *  the license's own declared term). HolySteps-admin's background sweep
     *  (see index.ts) downgrades any account past this timestamp back to
     *  the free tier — there's no Cloud Functions backend to do it exactly
     *  on expiry, so this is checked periodically instead. The app also
     *  checks it itself (WebStore.grantActive), so access ends on time even offline. */
    val premiumExpiresAt: Long = 0L,
    /** The plan (1-7, PlanTier.rank) a license or a Play subscription switched on; 0 = none recorded (with
     *  isPremium, that counts as everything). Written by redeemLicenseCode, the web store and billing sync. */
    val subscriptionTier: Int = 0,
    /** When an older Google Play subscription ends (written by HolySteps-admin's billing sync). */
    val playExpiresAt: Long = 0L,
    /** When each of the four plans ends (0 = never had it). Written by a code redeemed here (firestore.rules checks
     *  the dates), the web store, Family and Church seats, and the free week. */
    val faithEndsAt: Long = 0L,
    val fitnessEndsAt: Long = 0L,
    val cycleEndsAt: Long = 0L,
    val wellnessEndsAt: Long = 0L,
    /** The last code redeemed onto the four plans' dates (the anchor firestore.rules checks). */
    val planLicenseCode: String = "",
    /** When this account's free week started (0 = never). Only the server writes it. */
    val trialUsedAt: Long = 0L,
    /** What Google Play and the App Store each contributed to a plan's end (plan key → ms). Server-written only. */
    val playEnds: Map<String, Any?> = emptyMap(),
    val appleEnds: Map<String, Any?> = emptyMap(),
    /** Plans whose subscription renews by itself (plan key → true), from Play, Apple or Stripe. Server-written only. */
    val renewsPlans: Map<String, Any?> = emptyMap()
) {
    fun planEnds(): PlanEnds = PlanEnds(faithEndsAt, fitnessEndsAt, cycleEndsAt, wellnessEndsAt)
}

/** An admin-issued comp/gift access code (/licenses/{code}, doc id == code).
 *  Created only from the admin console (Admin SDK, bypasses firestore.rules)
 *  and never sold or exposed as an in-app purchase — so, unlike a Play
 *  Billing subscription, it carries no Play Store policy exposure. A code
 *  can be single-use (maxRedemptions = 1, e.g. one gifted friend) or shared
 *  by a whole group (e.g. 50, for a church's giveaway), and can be left to
 *  never expire (expiresAt = 0) or capped to a date. firestore.rules is the
 *  only thing enforcing redemption limits — there's no Cloud Functions
 *  backend — so [redemptionCount]/[redeemedByUids] must only ever change via
 *  the exact increment-by-one-and-append-self shape those rules allow. */
data class LicenseDoc(
    val code: String = "",
    val createdBy: String = "",       // admin console email, for provenance
    val createdAt: Long = 0L,
    val note: String = "",            // admin's own label, e.g. "Youth group Nov giveaway"
    val maxRedemptions: Int = 1,
    val redemptionCount: Int = 0,
    val redeemedByUids: List<String> = emptyList(),
    val expiresAt: Long = 0L,         // 0 = never expires
    val revoked: Boolean = false,
    /** The church or person who paid for a church plan, shown to members. */
    val sponsorName: String = "",
    /** "comp" (admin-issued gift/press/giveaway code, the original use of
     *  this collection) or "purchase" (minted by HolySteps-admin's
     *  issue-purchase-license endpoint right after amdan confirms a Stripe
     *  payment). Purely informational — redemption rules and logic are
     *  identical either way. Missing/blank on older comp codes predating
     *  this field; the admin console treats that the same as "comp". */
    val source: String = "",
    /** Which SubscriptionPlan this purchase was for (e.g. "annual",
     *  "two_year") — blank for comp codes. Lets the admin console report
     *  real purchase mix without re-deriving it from price. */
    val planId: String = "",
    /** The buyer's email from Stripe checkout — blank for comp codes (those
     *  use [createdBy], the *admin's* email, for a different purpose: who
     *  issued it, not who it's for). Used for support lookups ("what did I
     *  buy?") and is where the code + QR email gets sent. */
    val buyerEmail: String = "",
    /** The plan (1-7, PlanTier.rank) a purchased license switches on. 0 on older purchases and comp codes: everything. */
    val tier: Int = 0,
    /** The Stripe PaymentIntent id this code was minted for — blank for comp
     *  codes. amdan's checkout-confirm handler uses this as an idempotency
     *  key (refuses to mint a second license for the same payment) the same
     *  way the existing Vigil checkout flow already does. */
    val stripePaymentIntentId: String = "",
    /** How many days of premium this code grants on redemption — 0 means
     *  "forever" (every comp/gift code up to now, and still the default for
     *  new ones unless an admin sets this). A *purchased* license (source
     *  == "purchase") always has this set by HolySteps-admin's
     *  issue-purchase-license endpoint, derived from the plan actually
     *  paid for (365 for the 1-Year plan, 730 for the 2-Year plan) — the
     *  whole point of removing the old Lifetime plan was that a one-time
     *  payment should never grant permanent access, so this is what makes
     *  that real instead of just a UI label. See
     *  FirebaseRepository.redeemLicenseCode and PublicUserDoc.premiumExpiresAt. */
    val premiumDurationDays: Long = 0L,
    /** When not blank, ONLY this account (Firebase uid) may redeem the key — set by the admin console's
     *  per-user "Access key + QR". The app checks it for a friendly message and firestore.rules enforces it. */
    val intendedUid: String = "",
    /** The plans it gives (1.4.3 on: "faith", "fitness", "cycle", "wellness"); null on a license from before the four
     *  plans, which gives what its [tier] covered. */
    val plans: List<String>? = null,
    val planLabel: String = "",
    /** Bought as a gift: never switched on for the buyer. */
    val gift: Boolean = false
)

/** code -> group lookup, so a client can resolve a shared invite code to a
 *  Firestore document id without a Cloud Function. */
data class InviteCodeDoc(
    val type: String = "",      // "faithLeague" | "familyRelay" | "partnerLink" | "cycleCircle"
    val targetId: String = "",
    val createdBy: String = "",
    val createdAt: Long = 0L
)

/** Monday (yyyy-MM-dd) of the current ISO week, used as every feature's weekStart key. */
fun currentWeekStart(): String {
    val cal = java.util.Calendar.getInstance()
    cal.firstDayOfWeek = java.util.Calendar.MONDAY
    val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
    val deltaFromMonday = (dow - java.util.Calendar.MONDAY + 7) % 7
    cal.add(java.util.Calendar.DAY_OF_YEAR, -deltaFromMonday)
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(cal.time)
}

/** Short, shareable, human-typeable invite code (e.g. "FAITH-7K2Q"). */
/**
 * A share code for a group. Ten characters from a secure random source: anyone signed in can look a code up, so a
 * short or predictable code could be found by guessing and let a stranger into a private group.
 */
fun generateInviteCode(prefix: String): String {
    val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O/1/I ambiguity
    val rnd = java.security.SecureRandom()
    val suffix = (1..10).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
    return "$prefix-$suffix"
}

// ════════════════════════════════════════════════════════════════════════════
// Leagues — random-cohort step/workout leagues (Duolingo-style weekly promotion)
// ════════════════════════════════════════════════════════════════════════════

data class LeagueDoc(
    val tier: Int = DEFAULT_LEAGUE_TIER,
    val weekStart: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Long = 0L
)

/** What other players can see of an account: a display name and a duel rating. See firestore.rules /publicProfiles. */
data class PublicProfileDoc(
    val displayName: String = "",
    val duelRating: Int = 1000
)

/** One account's row in a weekly league. (The stored row can also hold "sig", the app's signature: see StepTrust.) */
@com.google.firebase.firestore.IgnoreExtraProperties
data class LeagueMemberDoc(
    val displayName: String = "",
    val steps: Long = 0L,
    val workouts: Int = 0,
    val joinedAt: Long = 0L
)

const val DEFAULT_LEAGUE_TIER = 5          // 1 = top (Sapphire), higher = lower
const val MIN_LEAGUE_TIER = 1
const val LEAGUE_CAPACITY = 20
const val LEAGUE_PROMOTE_COUNT = 3
const val LEAGUE_DEMOTE_COUNT = 3

val LEAGUE_TIER_NAMES = mapOf(
    1 to "Sapphire", 2 to "Diamond", 3 to "Gold", 4 to "Silver", 5 to "Bronze",
    6 to "Wood"
)

/** Faith mode's ladder: growing from good soil to a cedar of Lebanon (Psalm 92:12). Newcomers start at Mustard Seed. */
val FAITH_LEAGUE_TIER_NAMES = mapOf(
    1 to "Cedar of Lebanon", 2 to "Olive Tree", 3 to "Fig Tree", 4 to "Lily of the Field", 5 to "Mustard Seed",
    6 to "Good Soil"
)
private val FAITH_LEAGUE_TIER_EMOJI = mapOf(1 to "🌲", 2 to "🫒", 3 to "🍃", 4 to "🌸", 5 to "🌱", 6 to "🌾")
private val LEAGUE_TIER_EMOJI = mapOf(1 to "💎", 2 to "💠", 3 to "🥇", 4 to "🥈", 5 to "🥉", 6 to "🪵")

fun leagueTierName(tier: Int, faith: Boolean = false): String =
    (if (faith) FAITH_LEAGUE_TIER_NAMES else LEAGUE_TIER_NAMES)[tier.coerceIn(1, 6)] ?: "Bronze"

/** One word per tier, for the ladder. */
fun leagueTierShort(tier: Int, faith: Boolean = false): String =
    if (faith) mapOf(1 to "Cedar", 2 to "Olive", 3 to "Fig", 4 to "Lily", 5 to "Mustard", 6 to "Soil")[tier.coerceIn(1, 6)] ?: ""
    else leagueTierName(tier)

fun leagueTierEmoji(tier: Int, faith: Boolean = false): String =
    (if (faith) FAITH_LEAGUE_TIER_EMOJI else LEAGUE_TIER_EMOJI)[tier.coerceIn(1, 6)] ?: ""

data class LeagueStanding(val uid: String, val displayName: String, val steps: Long, val workouts: Int, val isSelf: Boolean) {
    val score: Long get() = steps + workouts * 1500L
}

data class LeagueUiState(
    val loading: Boolean = true,
    val leagueId: String = "",
    val tier: Int = DEFAULT_LEAGUE_TIER,
    val weekStart: String = "",
    val standings: List<LeagueStanding> = emptyList(),
    val lastResult: String = "",   // "Promoted to Silver!" shown once after a rollover, then cleared
    /** The person chose to join (LeagueConsent); leagues are opt-in. */
    val joined: Boolean = false,
    /** An earlier player who hasn't answered "Keep competing in leagues?" yet: in their league, shown as the nickname. */
    val askKeep: Boolean = false,
    /** Their name shows instead of [nickname]. */
    val showName: Boolean = false,
    val nickname: String = ""
)

// ════════════════════════════════════════════════════════════════════════════
// Faith Leagues — real small group / family / church, rotating weekly MVP
// ════════════════════════════════════════════════════════════════════════════

enum class FaithLeagueType(val label: String, val emoji: String) {
    FAMILY("Family", "👪"), SMALL_GROUP("Small Group", "🤝"), CHURCH("Church", "⛪")
}

data class FaithLeagueDoc(
    val name: String = "",
    val type: String = FaithLeagueType.SMALL_GROUP.name,
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val createdBy: String = "",
    val weekStart: String = "",
    val mvpUid: String = "",
    val createdAt: Long = 0L,
    /** A step goal for a mission, set by the group's creator: walk [missionKm] together from [missionStart]. Blank = none. */
    val missionName: String = "",
    val missionKm: Int = 0,
    val missionWhy: String = "",
    val missionStart: String = ""
)

/**
 * One member's steps toward the group's mission, counted from the mission's [start] (yyyy-MM-dd). (The stored document
 * can also hold "sig", the app's signature: see StepTrust.)
 */
@com.google.firebase.firestore.IgnoreExtraProperties
data class MissionStepDoc(
    val displayName: String = "",
    val steps: Long = 0L,
    val start: String = "",
    /** The member chose to show their own numbers to their groups (off unless they turn it on). */
    val shared: Boolean = false
)

/** Where a group's mission stands: every member's part, for the current mission only. */
data class MissionStanding(val uid: String, val name: String, val km: Double, val isSelf: Boolean, val shared: Boolean = false)

object Missions {
    const val NAME_MAX = 60
    const val WHY_MAX = 200
    const val MAX_KM = 100_000
    val PRESETS_KM = listOf(100, 250, 500, 1000, 5000)

    /** Steps since [start] (yyyy-MM-dd) from the step history, with today's live count. */
    fun stepsSince(start: String, stepHistory: Map<String, Int>, todaySteps: Int, today: String): Long {
        if (start.isBlank() || start > today) return 0L
        var steps = 0L
        for ((d, n) in stepHistory) if (d >= start && d < today) steps += n.coerceIn(0, StepRules.DAY_MAX)
        return steps + maxOf(stepHistory[today] ?: 0, todaySteps).coerceIn(0, StepRules.DAY_MAX)
    }

    /** Members' parts of the current mission, biggest first (docs from an earlier mission are left out). */
    fun standings(doc: FaithLeagueDoc, steps: List<Pair<String, MissionStepDoc>>, selfUid: String, strideKm: Double = STEP_LENGTH_KM): List<MissionStanding> =
        steps.filter { (uid, s) -> s.start == doc.missionStart && doc.missionStart.isNotBlank() && uid in doc.memberUids }
            .map { (uid, s) -> MissionStanding(uid, s.displayName.ifBlank { "A member" }, s.steps.coerceAtLeast(0) * strideKm, uid == selfUid, s.shared) }
            .sortedByDescending { it.km }
}

data class FaithLeagueWeeklyStatDoc(
    val displayName: String = "",
    val serviceActs: Int = 0,
    val prayerCount: Int = 0,
    val devotionalCount: Int = 0,
    val verseCount: Int = 0,
    /** The member chose to show their own numbers to their groups (off unless they turn it on). */
    val shared: Boolean = false
) {
    // Worked out from the counts, never stored: the security rules accept only the counts themselves.
    @get:com.google.firebase.firestore.Exclude
    val totalScore: Int get() = serviceActs * 3 + prayerCount + devotionalCount + verseCount
}

data class FaithLeagueSummary(val id: String, val name: String, val type: String, val memberCount: Int)

data class FaithLeagueStanding(val uid: String, val stat: FaithLeagueWeeklyStatDoc, val isSelf: Boolean, val isMvp: Boolean)

data class FaithLeagueUiState(
    val loading: Boolean = true,
    val myGroups: List<FaithLeagueSummary> = emptyList(),
    val selectedGroupId: String = "",
    val doc: FaithLeagueDoc? = null,
    val standings: List<FaithLeagueStanding> = emptyList(),
    val missionSteps: List<Pair<String, MissionStepDoc>> = emptyList(),
    /** Member uid → when their step count last went up while this group was open. */
    val walkingNow: Map<String, Long> = emptyMap()
)

// ════════════════════════════════════════════════════════════════════════════
// Scripture Memory Duels — real-time head-to-head verse-recall matches
// ════════════════════════════════════════════════════════════════════════════

const val DUEL_ROUNDS = 3
const val DUEL_BLANKS_PER_VERSE = 3

data class DuelQueueDoc(
    val uid: String = "",
    val displayName: String = "",
    val rating: Int = 1000,
    val queuedAt: Long = 0L,
    /** Set by the player who started a duel: "I started [duelId] with [matchedUid]". The other searcher reads the
     *  queue anyway, so this is how it learns which duel to open. */
    val duelId: String = "",
    val matchedUid: String = "",
    /** Who this searcher has picked (or accepted). Two searchers are paired once each names the other. */
    val pairedUid: String = "",
    /** This searcher tapped Start duel for the pairing above. */
    val ready: Boolean = false,
    /** The kind of duel this searcher wants (DuelMode.id); blank on older apps, which only play Fill the Gap.
     *  While searching for any other kind, duelId holds "~" + the kind, so older apps (which only match entries
     *  with a blank duelId) never pick them. */
    val mode: String = "",
    /** DuelContent.VERSION: 3 on Android apps with the duel verse list, 2 on iPhone (which has it) and on older Android
     *  apps (which don't), 0 on apps before the duel kinds. */
    val v: Int = 0
)

/** ABANDONED: a player left before the end (or the other never answered). No winner and no rating change. */
enum class DuelStatus { SEARCHING, ACTIVE, COMPLETED, ABANDONED }

data class DuelRoundDoc(
    val verseId: String = "",
    val blankedWords: List<String> = emptyList(),   // the words removed from the verse, in order (a choice round: its answer)
    val player1AnswerMs: Long = 0L,                 // Fill the Gap: when the answer was sent; a choice round: ms taken
    val player1Correct: Int = -1,                   // -1 = not yet answered
    val player2AnswerMs: Long = 0L,
    val player2Correct: Int = -1,
    /** "" (Fill the Gap) or a choice round: "where", "finish", "quiz" or "books" (DuelContent). */
    val kind: String = "",
    /** A quiz question or a books question, in English (each phone shows it in its own language). */
    val prompt: String = "",
    /** A choice round's four answers: verse ids (where, finish), English answers (quiz) or book names (books). */
    val options: List<String> = emptyList()
)

data class DuelDoc(
    val player1Uid: String = "",
    val player1Name: String = "",
    val player2Uid: String = "",
    val player2Name: String = "",
    val status: String = DuelStatus.ACTIVE.name,
    val currentRound: Int = 0,
    val player1Score: Int = 0,
    val player2Score: Int = 0,
    val winnerUid: String = "",
    val createdAt: Long = 0L,
    /** Who left an ABANDONED duel. */
    val endedBy: String = "",
    /** The kind of duel (DuelMode.id); blank on duels started by older apps (Fill the Gap). */
    val mode: String = "",
    /** How many rounds: 3 for Fill the Gap, 5 for the choice kinds. */
    val rounds: Int = DUEL_ROUNDS
)

data class DuelUiState(
    val loading: Boolean = false,
    val searching: Boolean = false,
    val duelId: String = "",
    val doc: DuelDoc? = null,
    val rounds: List<DuelRoundDoc> = emptyList(),
    val myRating: Int = 1000,
    val lastRatingDelta: Int = 0,
    /** Matchmaking: an opponent was found and both must tap Start. */
    val paired: Boolean = false,
    val opponentName: String = "",
    val opponentRating: Int = 0,
    val iAmReady: Boolean = false,
    val opponentReady: Boolean = false,
    /** A short line for the searching screen, e.g. that the last opponent left. */
    val notice: String = "",
    val recentOpponents: List<String> = emptyList(),
    /** The kind of duel picked on the duel screen (DuelMode.id); kept between duels. */
    val mode: String = "blanks"
)

// ════════════════════════════════════════════════════════════════════════════
// Family Faith Relay — shared household streak, baton passed between members
// ════════════════════════════════════════════════════════════════════════════

data class FamilyRelayDoc(
    val name: String = "",
    val memberUids: List<String> = emptyList(),     // order = baton order
    val memberNames: List<String> = emptyList(),
    val inviteCode: String = "",
    val createdBy: String = "",
    val currentHolderIndex: Int = 0,
    val streakDays: Int = 0,
    val lastBatonPassAt: Long = 0L,
    val lastBatonPassDate: String = "",              // yyyy-MM-dd, for daily-gap detection
    val createdAt: Long = 0L
) {
    val currentHolderUid: String get() = memberUids.getOrNull(currentHolderIndex.mod(memberUids.size.coerceAtLeast(1))) ?: ""
}

data class BatonLogEntryDoc(
    val uid: String = "",
    val displayName: String = "",
    val stepsContributed: Long = 0L,
    val faithComplete: Boolean = false,
    val passedAt: Long = 0L
)

data class FamilyRelayUiState(
    val loading: Boolean = true,
    val familyId: String = "",
    val doc: FamilyRelayDoc? = null,
    val recentLog: List<BatonLogEntryDoc> = emptyList(),
    val isMyTurn: Boolean = false,
    val canPassToday: Boolean = false
)

// ════════════════════════════════════════════════════════════════════════════
// Active Partner Coaching — consent-based daily "how to support her" tips
// ════════════════════════════════════════════════════════════════════════════

/** ACCEPTED: someone entered her code and is waiting for her to confirm it's really her partner. Nothing is shared until then. */
enum class PartnerLinkStatus { PENDING, ACCEPTED, ACTIVE, PAUSED, REVOKED }

data class PartnerLinkDoc(
    val ownerUid: String = "",       // her — the one whose cycle data informs tips
    val ownerName: String = "",
    val partnerUid: String = "",
    val partnerName: String = "",
    val status: String = PartnerLinkStatus.PENDING.name,
    val inviteCode: String = "",
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

/** Only ever the derived, coarse tip text + phase label — never raw symptom,
 *  mood, or date data. Generated on her device, written by her client. */
data class PartnerDailyTipDoc(
    val tipText: String = "",
    val cyclePhaseLabel: String = "",
    val generatedAt: Long = 0L,
    /** She chose to share her predictions: days to her period, today's fertility level, or her pregnancy week. */
    val sharePredictions: Boolean = false,
    val daysToPeriod: Int = -1,
    val fertileLevel: String = "",
    val pregnancyWeek: Int = 0
)

data class PartnerCoachingUiState(
    val loading: Boolean = true,
    val linkId: String = "",
    val doc: PartnerLinkDoc? = null,
    val isOwner: Boolean = false,
    val todayTip: PartnerDailyTipDoc? = null,
    val tipHistory: List<PartnerDailyTipDoc> = emptyList()
)

// ════════════════════════════════════════════════════════════════════════════
// Cycle Circles — moderated small groups (max 12)
// ════════════════════════════════════════════════════════════════════════════

const val CYCLE_CIRCLE_MAX_MEMBERS = 12

data class CycleCircleDoc(
    val name: String = "",
    val memberUids: List<String> = emptyList(),
    val memberNames: List<String> = emptyList(),
    val inviteCode: String = "",
    val moderatorUid: String = "",
    val createdAt: Long = 0L
)

data class CycleCirclePostDoc(
    /** Blank on anonymous posts: those carry only [pseudonym]; who wrote one is in posts' postOwners/{postId}. */
    val authorUid: String = "",
    val authorName: String = "",
    /** A random id per circle per person, the same on iPhone and Android, never the account id. */
    val pseudonym: String = "",
    val text: String = "",
    val createdAt: Long = 0L,
    val flagged: Boolean = false,
    val hidden: Boolean = false
)

data class CycleCircleUiState(
    val loading: Boolean = true,
    val myCircles: List<FaithLeagueSummary> = emptyList(),   // reused shape: id/name/type("circle")/memberCount
    val selectedCircleId: String = "",
    val doc: CycleCircleDoc? = null,
    val posts: List<Pair<String, CycleCirclePostDoc>> = emptyList()  // (postId, post)
)

/** Very small client-side moderation pass — real moderation (not a stub), just
 *  conservative in scope for v1: flags a post for the moderator's attention
 *  rather than silently blocking it, since false positives on a support forum
 *  are worse than a moderator seeing one extra post. Uses the app's one shared
 *  crisis list ([CrisisWords]), the same as the AI chat and the journal, for
 *  Cycle Circle posts and Testimony Wall posts and comments alike. */
fun circlePostNeedsFlag(text: String): Boolean = CrisisWords.matches(text)

/**
 * A community post or comment with crisis words, held on the phone while the private crisis card shows. The card comes
 * first for everyone, free or paid, before any plan check; [publish] runs only if the person then chooses to share it
 * (and that path still needs a plan, like any post).
 */
class CommunityCrisisHold(internal val publish: () -> Unit)

// ── Testimony & Prayer Wall (public feed — Instagram-style cards) ────────────
// Text + reactions only, deliberately no photo/video upload: that would need
// Firebase Storage, and new Firebase projects can only enable Storage on the
// paid Blaze plan — so this stays text-only unless/until the user opts into
// that upgrade. "Praying" is a toggleable reaction (like a like); comments
// are a lazily-loaded subcollection so the main feed only pays for one read
// per post, not one per comment. A prayer request flagged by the same
// keyword pass as Cycle Circles is never hidden — community support is the
// point — but the UI shows a gentle crisis-resource note alongside it.
enum class TestimonyType(val label: String, val emoji: String) {
    TESTIMONY("Testimony", "🎉"),
    PRAYER_REQUEST("Prayer Request", "🙏"),
    /** An answer to the day's discussion question (see DailyQuestion). */
    DISCUSSION("Today's question", "💬")
}

enum class TestimonyFilter(val label: String) {
    ALL("All"), QUESTION("Today's question"), TESTIMONIES("Testimonies"), PRAYER_REQUESTS("Prayer Requests"), MINE("Mine")
}

data class TestimonyPostDoc(
    /** A per-account wall key (not the account id), so posts and comments can't be traced back to a person. */
    val authorKey: String = "",
    val authorName: String = "",
    val anonymous: Boolean = false,
    val type: String = TestimonyType.TESTIMONY.name,
    val text: String = "",
    val createdAt: Long = 0L,
    val prayingCount: Long = 0L,
    val commentCount: Long = 0L,
    val lastCommentId: String = "",
    val reportCount: Long = 0L,
    val flagged: Boolean = false,
    val answered: Boolean = false,
    val answeredNote: String = ""
) {
    /** Display name respecting the author's anonymous choice at post time. */
    fun displayName(): String = if (anonymous) "Anonymous" else authorName.ifBlank { "A believer" }
}

data class TestimonyCommentDoc(
    val authorKey: String = "",
    val authorName: String = "",
    val anonymous: Boolean = false,
    val text: String = "",
    val createdAt: Long = 0L,
    /** Crisis words (see CrisisWords): never hidden, but listed in the admin moderation queue. */
    val flagged: Boolean = false
) {
    fun displayName(): String = if (anonymous) "Anonymous" else authorName.ifBlank { "A believer" }
}

data class TestimonyUiState(
    val loading: Boolean = true,
    val posts: List<Pair<String, TestimonyPostDoc>> = emptyList(),
    val filter: TestimonyFilter = TestimonyFilter.ALL,
    val openPostId: String = "",
    val commentsLoading: Boolean = false,
    val comments: List<Pair<String, TestimonyCommentDoc>> = emptyList(),
    /** Posts this account wrote, posts it is praying for, and its comments on the open post (kept privately, by id). */
    val myPostIds: Set<String> = emptySet(),
    val prayingIds: Set<String> = emptySet(),
    val myCommentIds: Set<String> = emptySet()
)

/** A post is hidden from general view once enough independent viewers report
 *  it — there's no per-collection moderator for a public feed, so this (plus
 *  self-serve author delete) is the whole moderation story for v1. The
 *  author can still see and delete their own reported post. */
const val TESTIMONY_REPORT_HIDE_THRESHOLD = 3
