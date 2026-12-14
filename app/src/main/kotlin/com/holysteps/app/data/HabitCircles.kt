package com.holysteps.app.data

import kotlin.math.ceil

// ═══════════════════════════════════════════════════════════════════════════════
// Habit Circles — small accountability groups (max 20) sharing one daily habit.
//
// Everyone checks in once a day; the circle keeps a GROUP streak that only grows
// when enough members show up (most of the circle, never fewer than two). Where
// the app can see the habit happen — steps, a workout, prayer, Scripture, a
// Sanctuary session — the check-in is verified (✓) and can happen automatically.
// ═══════════════════════════════════════════════════════════════════════════════

const val HABIT_CIRCLE_MAX_MEMBERS = 20
const val HABIT_CIRCLE_FREE_LIMIT = 1        // circles a free user can START (joining is always free)
const val HABIT_CIRCLE_PREMIUM_LIMIT = 10
const val HABIT_CHECKIN_WINDOW_DAYS = 120
const val PRAY_WALK_HEAL_40_ID = "pray_walk_heal_40"

/** How a check-in is proven. Everything except MANUAL can be verified from in-app data. */
enum class HabitProof(val needs: String) {
    MANUAL("Check in when you've done it"),
    STEP_GOAL("Reach your daily step goal"),
    PRAYER("Log a prayer in HolySteps"),
    WORKOUT("Finish a guided workout or walk"),
    SCRIPTURE("Read today's word or devotional"),
    CHECKIN("Do your daily check-in with a gratitude"),
    SANCTUARY("Finish a Sanctuary session"),
    PRAY_AND_MOVE("Log a prayer and move (workout, walk, or 2,000+ steps)"),
    PRAY_OR_READ("Pray or read the Bible in HolySteps")
}

/** What a check-in needs, in the wording for the user's content mode. */
fun HabitProof.needsFor(faith: Boolean): String = if (faith) needs else when (this) {
    HabitProof.PRAYER -> "Complete a daily practice in HolySteps"
    HabitProof.SCRIPTURE -> "Read today's reflection"
    HabitProof.SANCTUARY -> "Finish a calm session"
    HabitProof.PRAY_AND_MOVE -> "Complete a daily practice and move (workout, walk, or 2,000+ steps)"
    HabitProof.PRAY_OR_READ -> "Complete a daily practice or read today's reflection"
    else -> needs
}

data class HabitTemplate(
    val id: String,
    val title: String,
    val emoji: String,
    val habit: String,
    val days: Int,
    val proof: HabitProof,
    val blurb: String,
    val scene: SceneKind,
    val premium: Boolean = false
)

val HABIT_TEMPLATES = listOf(
    HabitTemplate(
        PRAY_WALK_HEAL_40_ID, "40 Days: Pray. Walk. Heal.", "🌿",
        "Pray, then walk or move every day", 40,
        HabitProof.PRAY_AND_MOVE,
        "A simple daily rhythm for your faith, body and healing — together.",
        SceneKind.MEADOW
    ),
    // One single, unmistakable thing a day — just pray — for a circle that doesn't want a combined habit.
    HabitTemplate(
        "daily_prayer", "Daily Prayer", "🕊️", "Pray every day", 30,
        HabitProof.PRAYER, "Just that: log one prayer a day, together.", SceneKind.DAWN
    ),
    HabitTemplate(
        "morning_prayer_move", "30 Days of Morning Prayer & Movement", "🌅", "Pray, then move for 10+ minutes", 30,
        HabitProof.PRAY_AND_MOVE, "Start every day with God and your body — together.", SceneKind.DAWN
    ),
    HabitTemplate(
        "step_squad", "Step Goal Squad", "👟", "Hit your daily step goal", 30,
        HabitProof.STEP_GOAL, "Everyone walks, everyone counts — verified by your step counter.", SceneKind.MEADOW
    ),
    HabitTemplate(
        "daily_word", "Daily Word Together", "📖", "Read today's Scripture", 21,
        HabitProof.SCRIPTURE, "One passage a day, read side by side.", SceneKind.FOREST
    ),
    HabitTemplate(
        "move_every_day", "Move Every Day", "💪", "Finish any workout or walk", 30,
        HabitProof.WORKOUT, "Any guided workout or prayer walk counts.", SceneKind.DAY
    ),
    HabitTemplate(
        "gratitude_circle", "Gratitude Circle", "🙏", "Check in with one gratitude", 21,
        HabitProof.CHECKIN, "Name one good gift every day.", SceneKind.MOUNTAIN
    ),
    HabitTemplate(
        "evening_peace", "Evening Peace", "🌙", "Finish a Sanctuary session", 14,
        HabitProof.SANCTUARY, "Wind down together with guided audio.", SceneKind.NIGHT
    ),
    HabitTemplate(
        "custom", "Your own habit", "✨", "", 30,
        HabitProof.MANUAL, "Name any daily habit and invite your people.", SceneKind.STREAM, premium = true
    )
)

fun habitTemplateById(id: String): HabitTemplate? =
    if (id == FRIEND_STREAK_ID) FRIEND_STREAK_TEMPLATE else HABIT_TEMPLATES.firstOrNull { it.id == id }

// ── Friend streaks ───────────────────────────────────────────────────────────
// Two people keep one streak alive: it grows only on days you BOTH pray or read in HolySteps. It's a two-person
// habit circle (so check-ins, cheers and auto check-in all come for free), free on every plan (firestore.rules).
const val FRIEND_STREAK_ID = "friend_streak"
const val FRIEND_STREAK_MAX = 5            // friend streaks one person can start

val FRIEND_STREAK_TEMPLATE = HabitTemplate(
    FRIEND_STREAK_ID, "Two by Two", "🔥", "Pray or read the Bible every day, both of you", 0,
    HabitProof.PRAY_OR_READ, "Keep a streak alive together. It only grows on days you both show up.", SceneKind.DAWN
)

val HabitCircleDoc.isFriendStreak: Boolean get() = templateId == FRIEND_STREAK_ID

/** The circle templates offered in [mode]. Wellness drops the Scripture circle and rewords the faith ones; ids stay the same. */
fun habitTemplatesFor(mode: ContentMode): List<HabitTemplate> {
    if (mode.isFaith) return HABIT_TEMPLATES
    return HABIT_TEMPLATES.filter { it.id != "daily_word" }.map {
        when (it.id) {
            PRAY_WALK_HEAL_40_ID -> it.copy(
                title = "40 Days: Breathe. Walk. Heal.",
                habit = "Pause, then walk or move every day",
                blurb = "A simple daily rhythm for your mind, body and healing — together."
            )
            "daily_prayer" -> it.copy(
                title = "Daily Practice", habit = "Do your practice every day",
                blurb = "Just that: one practice a day, together."
            )
            "morning_prayer_move" -> it.copy(
                title = "30 Days of Morning Practice & Movement", habit = "Do your morning practice, then move for 10+ minutes",
                blurb = "Start every day with a calm intention and your body, together."
            )
            "move_every_day" -> it.copy(blurb = "Any guided workout or walk counts.")
            "gratitude_circle" -> it.copy(emoji = "🌼")
            "evening_peace" -> it.copy(habit = "Finish a calm session")
            else -> it
        }
    }
}

/** Campaign-specific copy and milestone rules, kept pure so growth behavior is deterministic and unit-tested. */
object HabitCircleCampaign {
    val milestones: Set<Int> = setOf(1, 7, 14, 21, 30, 40)
    const val ANALYTICS_STARTED = "pwh40_started"
    const val ANALYTICS_INVITE_SHARED = "pwh40_invite_shared"
    const val ANALYTICS_JOINED = "pwh40_joined"
    const val ANALYTICS_MILESTONE_SHARED = "pwh40_milestone_shared"
    const val ANALYTICS_DAY_7 = "pwh40_day7"

    fun isFortyDayCampaign(templateId: String): Boolean = templateId == PRAY_WALK_HEAL_40_ID

    /** A milestone is shareable only after this member has completed their part on that exact campaign day. */
    fun shareableMilestone(templateId: String, dayNumber: Int?, checkedIn: Boolean): Int? =
        dayNumber?.takeIf { isFortyDayCampaign(templateId) && checkedIn && it in milestones }

    fun completedDaySeven(templateId: String, dayNumber: Int?, newlyCreated: Boolean): Boolean =
        isFortyDayCampaign(templateId) && dayNumber == 7 && newlyCreated

    fun inviteLead(faith: Boolean): String =
        if (faith) "Take 40 days to pray, walk and heal with me."
        else "Take 40 days to breathe, walk and heal with me."

    fun milestoneTitle(day: Int): String = "Day $day of 40"

    fun milestoneMessage(day: Int, faith: Boolean): String =
        if (faith) "Day $day of 40 complete: I prayed, moved and kept showing up."
        else "Day $day of 40 complete: I paused, moved and kept showing up."
}

// ── Firestore documents ──────────────────────────────────────────────────────

data class HabitCircleDoc(
    val name: String = "",
    val templateId: String = "",
    val habit: String = "",
    val emoji: String = "",
    val proof: String = HabitProof.MANUAL.name,
    val days: Int = 30,            // 0 = ongoing
    val startDate: String = "",    // yyyy-MM-dd (creator's local day)
    val memberUids: List<String> = emptyList(),
    val inviteCode: String = "",
    val ownerUid: String = "",
    val createdAt: Long = 0L
) {
    // Computed helpers — excluded so Firestore never writes them back as fields.
    @get:com.google.firebase.firestore.Exclude
    val proofType: HabitProof get() = HabitProof.values().firstOrNull { it.name == proof } ?: HabitProof.MANUAL
    @get:com.google.firebase.firestore.Exclude
    val scene: SceneKind get() = habitTemplateById(templateId)?.scene ?: SceneKind.MEADOW
}

data class HabitMemberDoc(
    val displayName: String = "",
    val joinedAt: Long = 0L,
    /** Picks this member's illustrated figure, so the group portrait is varied. */
    val figure: Int = 0
)

data class HabitCheckinDoc(
    val uid: String = "",
    val name: String = "",
    val date: String = "",
    val verified: Boolean = false,
    val note: String = "",
    val createdAt: Long = 0L
)

data class HabitCheerDoc(
    val fromUid: String = "",
    val fromName: String = "",
    val toUid: String = "",
    val emoji: String = "",
    val date: String = "",
    val createdAt: Long = 0L
)

/** How far along a member is today, shared with the circle: a percentage only, never a step count or what they did. */
data class HabitProgressDoc(
    val date: String = "",
    val percent: Int = 0,
    val updatedAt: Long = 0L
)

/** Today's progress toward a circle's habit, 0-100, or null for an on-your-honor habit the app can't see. */
fun habitProgressPercent(proof: HabitProof, state: AppState, today: String = todayString()): Int? {
    // A guided Daily Coach routine isn't the only way to move: a real finished walk, a Program day, or a
    // Form Coach camera set are just as genuine a workout — iOS's HabitCircles already unions `.workoutSet`
    // and `.walk`, so "Move Every Day" and the WORKOUT/PRAY_AND_MOVE proofs must see all of them too, or
    // the app's own promise ("Finish a guided workout or walk" / "Any guided workout or prayer walk counts")
    // silently never auto-verifies for anyone who walks, follows a Program, or uses Form Coach.
    val moved = state.coachLog.any { it.date == today } || today in state.programDates ||
        state.walkRecords.any { recordDate(it) == today } ||
        state.formCoachLog.any { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it.loggedMs)) == today }
    val prayed = state.prayerDone.any { it }
    return when (proof) {
        HabitProof.MANUAL -> null
        HabitProof.STEP_GOAL -> if (state.user.stepGoal <= 0) 0 else (state.todaySteps * 100L / state.user.stepGoal).toInt().coerceIn(0, 100)
        HabitProof.PRAY_AND_MOVE -> (if (prayed) 50 else 0) + (if (moved || state.todaySteps >= 2_000) 50 else (state.todaySteps * 50L / 2_000).toInt().coerceIn(0, 49))
        else -> if (habitProofMet(proof, state, today) == true) 100 else 0
    }
}

/** Cheers received per member, most first; ties go to whoever was cheered most recently. Only current members count. */
fun cheerRanking(cheers: List<HabitCheerDoc>, memberUids: List<String>): List<Pair<String, Int>> =
    cheers.filter { it.toUid in memberUids }.groupBy { it.toUid }
        .map { (uid, list) -> Triple(uid, list.size, list.maxOf { it.createdAt }) }
        .sortedWith(compareByDescending<Triple<String, Int, Long>> { it.second }.thenByDescending { it.third })
        .map { it.first to it.second }

/** A progress change worth sending: the first one of the day, reaching 100, or a move of 5 points or more. */
fun habitProgressWorthSending(lastDate: String, lastPercent: Int, today: String, percent: Int): Boolean =
    lastDate != today || (percent != lastPercent && (percent == 100 || kotlin.math.abs(percent - lastPercent) >= 5))

data class HabitCircleUiState(
    val loading: Boolean = true,
    val myCircles: List<Pair<String, HabitCircleDoc>> = emptyList(),
    val selectedId: String = "",
    val members: Map<String, HabitMemberDoc> = emptyMap(),
    val checkins: List<HabitCheckinDoc> = emptyList(),
    val cheers: List<HabitCheerDoc> = emptyList(),
    /** Every cheer in the circle over the last 7 days (today's included). */
    val weekCheers: List<HabitCheerDoc> = emptyList(),
    /** Each member's progress today, by member id. */
    val progress: Map<String, HabitProgressDoc> = emptyMap(),
    val busy: Boolean = false,
    val message: String? = null
) {
    val selected: HabitCircleDoc? get() = myCircles.firstOrNull { it.first == selectedId }?.second
}

const val CHEER_EMOJIS = "👏🔥🙏💪❤️"

// ── Group streak math (pure, unit-tested) ────────────────────────────────────

/** Members who must check in for a day to count toward the group streak:
 *  60% of the circle, never fewer than two (a solo circle needs just you). */
fun groupThreshold(memberCount: Int): Int =
    if (memberCount <= 1) 1 else maxOf(2, ceil(memberCount * 0.6).toInt()).coerceAtMost(memberCount)

private fun distinctByDate(checkins: List<HabitCheckinDoc>): Map<String, Int> =
    checkins.groupBy { it.date }.mapValues { (_, list) -> list.map { it.uid }.toSet().size }

/** Consecutive qualifying days ending today — or yesterday, while today is still open. */
fun groupStreak(checkins: List<HabitCheckinDoc>, memberCount: Int, today: String): Int {
    val byDate = distinctByDate(checkins)
    val need = groupThreshold(memberCount)
    var day = if ((byDate[today] ?: 0) >= need) today else shiftDate(today, -1)
    var n = 0
    while ((byDate[day] ?: 0) >= need) { n++; day = shiftDate(day, -1) }
    return n
}

/** Longest run of qualifying days in the loaded history. */
fun bestGroupStreak(checkins: List<HabitCheckinDoc>, memberCount: Int): Int {
    val need = groupThreshold(memberCount)
    val good = distinctByDate(checkins).filter { it.value >= need }.keys.sorted()
    var best = 0; var run = 0; var prev: String? = null
    for (d in good) {
        run = if (prev != null && shiftDate(prev, 1) == d) run + 1 else 1
        best = maxOf(best, run); prev = d
    }
    return best
}

/** One member's own consecutive days in this circle. */
fun memberStreak(checkins: List<HabitCheckinDoc>, uid: String, today: String): Int {
    val days = checkins.filter { it.uid == uid }.map { it.date }.toSet()
    var day = if (today in days) today else shiftDate(today, -1)
    var n = 0
    while (day in days) { n++; day = shiftDate(day, -1) }
    return n
}

/** Day N of the challenge (1-based), or null before it starts. */
fun circleDayNumber(startDate: String, today: String): Int? {
    if (startDate.isBlank() || today < startDate) return null
    var n = 1; var d = startDate
    while (d < today && n < 10_000) { d = shiftDate(d, 1); n++ }
    return n
}

/** Share of possible member-days completed since the start (0..1). */
fun circleCompletion(checkins: List<HabitCheckinDoc>, memberCount: Int, startDate: String, today: String): Double {
    val days = circleDayNumber(startDate, today) ?: return 0.0
    if (memberCount <= 0) return 0.0
    val done = checkins.filter { it.date >= startDate && it.date <= today }.map { it.date + "|" + it.uid }.toSet().size
    return (done.toDouble() / (days * memberCount)).coerceIn(0.0, 1.0)
}

// ── Proof from the user's own in-app activity ────────────────────────────────

/** True/false when the app can see whether today's habit happened; null for MANUAL. */
fun habitProofMet(proof: HabitProof, state: AppState, today: String = todayString()): Boolean? {
    // A guided Daily Coach routine isn't the only way to move: a real finished walk, a Program day, or a
    // Form Coach camera set are just as genuine a workout — iOS's HabitCircles already unions `.workoutSet`
    // and `.walk`, so "Move Every Day" and the WORKOUT/PRAY_AND_MOVE proofs must see all of them too, or
    // the app's own promise ("Finish a guided workout or walk" / "Any guided workout or prayer walk counts")
    // silently never auto-verifies for anyone who walks, follows a Program, or uses Form Coach.
    val moved = state.coachLog.any { it.date == today } || today in state.programDates ||
        state.walkRecords.any { recordDate(it) == today } ||
        state.formCoachLog.any { java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date(it.loggedMs)) == today }
    val prayed = state.prayerDone.any { it }
    return when (proof) {
        HabitProof.MANUAL -> null
        HabitProof.STEP_GOAL -> state.todaySteps >= state.user.stepGoal
        HabitProof.PRAYER -> prayed
        HabitProof.WORKOUT -> moved
        HabitProof.SCRIPTURE -> state.coachWordDoneToday || state.devotionalReadToday
        HabitProof.CHECKIN -> state.checkIns.any { it.date == today && it.gratitude.isNotBlank() }
        HabitProof.SANCTUARY -> state.sanctuaryLog.any { it.first == today }
        HabitProof.PRAY_AND_MOVE -> prayed && (moved || state.todaySteps >= 2_000)
        HabitProof.PRAY_OR_READ -> prayed || state.bibleReadToday || state.devotionalReadToday || state.coachWordDoneToday
    }
}

/** Whether an unverified "I did it" check-in is allowed — for habits that can
 *  honestly happen outside the app (a paper Bible, the gym, praying aloud). Steps
 *  need the sensor unless this phone has none. */
fun honorCheckInAllowed(proof: HabitProof, state: AppState): Boolean = when (proof) {
    HabitProof.STEP_GOAL -> !state.stepsFromSensor
    HabitProof.CHECKIN, HabitProof.SANCTUARY -> false
    else -> true
}

/** Screen that helps complete a habit's proof. */
fun habitProofRoute(proof: HabitProof): String? = when (proof) {
    HabitProof.STEP_GOAL -> "walk"
    HabitProof.PRAYER, HabitProof.PRAY_AND_MOVE, HabitProof.PRAY_OR_READ -> "faith"
    HabitProof.WORKOUT -> "coach"
    HabitProof.SCRIPTURE -> "coach"
    HabitProof.SANCTUARY -> "audio"
    HabitProof.CHECKIN, HabitProof.MANUAL -> null
}

/** What the friend streak card shows for one streak. [friendUid] is blank until the friend joins. */
data class FriendStreakInfo(
    val circleId: String,
    val inviteCode: String,
    val friendUid: String,
    val friendName: String,
    val streak: Int,
    val best: Int,
    val meToday: Boolean,
    val friendToday: Boolean,
    /** I started this streak (and hold its invite code). */
    val mine: Boolean = true
) {
    val waitingForFriend: Boolean get() = friendUid.isBlank()
    /** The friend who started it has ended it: only I am left, with a code I can't share. */
    val endedByFriend: Boolean get() = waitingForFriend && !mine
    /** Today still counts if both show up before midnight; it breaks only after a day one of you missed. */
    val atRisk: Boolean get() = !waitingForFriend && streak > 0 && !(meToday && friendToday)
}

fun friendStreakInfo(
    circleId: String, c: HabitCircleDoc, myUid: String,
    members: Map<String, HabitMemberDoc>, checkins: List<HabitCheckinDoc>, today: String
): FriendStreakInfo {
    val friendUid = c.memberUids.firstOrNull { it != myUid }.orEmpty()
    val two = 2
    return FriendStreakInfo(
        circleId = circleId,
        inviteCode = c.inviteCode,
        friendUid = friendUid,
        friendName = members[friendUid]?.displayName?.ifBlank { null } ?: "your friend",
        streak = if (friendUid.isBlank()) 0 else groupStreak(checkins, two, today),
        best = if (friendUid.isBlank()) 0 else bestGroupStreak(checkins, two),
        meToday = checkins.any { it.uid == myUid && it.date == today },
        friendToday = friendUid.isNotBlank() && checkins.any { it.uid == friendUid && it.date == today },
        mine = c.ownerUid == myUid
    )
}
