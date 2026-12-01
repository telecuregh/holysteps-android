package com.holysteps.app.data

import com.holysteps.app.blocker.BlockSettings
import com.holysteps.app.blocker.parseBlockSettings
import com.holysteps.app.blocker.toJson
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.TimeZone

// ═══════════════════════════════════════════════════════════════════════════════
// Freedom — private help to break free from a habit or addiction.
//
// The person tells Freedom what they're fighting once, at setup, so everything
// inside can help with that struggle: the guided urge session, Scripture,
// practical steps and the right helpline. It never leaves Freedom: nothing on
// Home, in the Faith tab, in notifications, in the AI coach or on any server
// names it. The data lives only on this phone, encrypted (see FreedomStore).
// The one exception is something the person switches on themselves: sharing a
// few numbers with an accountability partner (see AccountabilityPartner.kt).
// ═══════════════════════════════════════════════════════════════════════════════

/** What someone wants freedom from. [short] reads naturally in "free from …". */
enum class FreedomKind(val label: String, val short: String, val family: UrgeFamily) {
    PORN("Pornography", "pornography", UrgeFamily.EYES),
    GAMBLING("Gambling or betting", "gambling", UrgeFamily.MONEY),
    ALCOHOL("Alcohol", "alcohol", UrgeFamily.SUBSTANCE),
    DRUGS("Drugs or pills", "drugs", UrgeFamily.SUBSTANCE),
    SMOKING("Smoking or vaping", "smoking", UrgeFamily.SUBSTANCE),
    GAMING("Gaming", "gaming", UrgeFamily.SCREEN),
    SCROLLING("Social media or scrolling", "scrolling", UrgeFamily.SCREEN),
    OTHER("Something else", "it", UrgeFamily.GENERAL),
    PRIVATE("I'd rather not say", "what holds you", UrgeFamily.GENERAL)
}

/** The guided urge sessions. All of them share one voice pack ("freedom"), so the
 *  download never reveals which one a person needs. */
enum class UrgeFamily(val journeyId: String, val specific: String) {
    EYES(
        "freedom_urge_eyes",
        "Put some distance between you and the screen right now. Turn the phone face down, or step into a room where other people are. You don't have to look. You can make a covenant with your eyes, and God will help you keep it."
    ),
    MONEY(
        "freedom_urge_money",
        "The win you're imagining isn't real. What's real is your family, your bills and your peace. Close the app, and step away from your money for tonight. Chasing what you lost only loses more."
    ),
    SUBSTANCE(
        "freedom_urge_substance",
        "Put some distance between you and the bottle, the pack, or whatever is calling you. Get up and change rooms. Drink a glass of cold water, slowly. Your body is asking for relief, and there are better ways to give it."
    ),
    SCREEN(
        "freedom_urge_screen",
        "Put the controller or the phone down, and stand up. Look out a window, or step outside for a minute. Your time is a gift from God, and you get to choose what this hour is for."
    ),
    GENERAL(
        "freedom_urge_general",
        "Put some distance between you and whatever is pulling at you. Get up, change rooms, and drink a glass of water. Small movements break the loop."
    )
}

data class FreedomRun(val startMs: Long, val endMs: Long)

data class FreedomStruggle(
    val id: String,
    val kind: FreedomKind,
    /** For [FreedomKind.OTHER]: what it is, in the person's words. */
    val customName: String = "",
    /** Optional private name only they understand ("Goliath", "the habit"). */
    val nickname: String = "",
    val why: String = "",
    val createdMs: Long,
    /** Start of the current clean run. */
    val streakStartMs: Long,
    /** Finished clean runs, oldest first. */
    val pastRuns: List<FreedomRun> = emptyList(),
    /** Milestones (in days) already celebrated, so a slip never takes them back
     *  and backdating can't farm them. */
    val milestonesAwarded: Set<Int> = emptySet(),
    /** The one change they chose after a slip. */
    val focusTip: String = "",
    /** Current day in the 30-day plan (1-based, 0 = not started). */
    val planDay: Int = 0,
    /** ISO date string of the last plan-day read (to gate one read per day). */
    val planLastRead: String = ""
)

enum class DayStatus(val label: String) { FREE("Stayed free"), HELD("Held strong"), SLIPPED("Slipped") }

data class FreedomCheckIn(val date: String, val struggleId: String, val status: DayStatus)

enum class UrgeTrigger(val label: String) {
    TIRED("Tired"), LONELY("Lonely"), STRESSED("Stressed"), ANGRY("Angry"), BORED("Bored"),
    DOWN("Down"), ANXIOUS("Anxious"), CELEBRATING("Celebrating"), OTHER("Something else")
}

enum class UrgeOutcome { RODE_IT_OUT, REACHED_OUT, SLIPPED }

data class UrgeLog(
    val atMs: Long,
    val struggleId: String,
    val intensity: Int,                 // 1..5, 0 = not rated
    val triggers: Set<UrgeTrigger>,
    val outcome: UrgeOutcome
)

data class TrustedPerson(val name: String, val phone: String)

data class FreedomState(
    val struggles: List<FreedomStruggle> = emptyList(),
    val activeId: String = "",
    val checkIns: List<FreedomCheckIn> = emptyList(),
    val urges: List<UrgeLog> = emptyList(),
    val trusted: TrustedPerson? = null,
    val lockEnabled: Boolean = false,
    val showOnHome: Boolean = false,
    /** Evening check-in reminder hour (local time), or -1 for off. */
    val reminderHour: Int = 21,
    /** The onboarding invitation to start Freedom was closed. */
    val inviteDismissed: Boolean = false,
    /** This phone's side of an accountability partnership, if the person chose to set one up. */
    val partner: PartnerLink? = null,
    /** The site filter's settings (see blocker/BlockSettings.kt). Stays on this phone like everything else here. */
    val block: BlockSettings = BlockSettings()
) {
    val isSetUp: Boolean get() = struggles.isNotEmpty()
    val active: FreedomStruggle? get() = struggles.firstOrNull { it.id == activeId } ?: struggles.firstOrNull()
}

const val DAY_MS = 86_400_000L
const val MAX_STRUGGLES = 3
private const val MAX_RUNS = 1000
private const val MAX_CHECKINS = 1100
private const val MAX_URGES = 1500

/** The onboarding goal that invites someone to start Freedom (kept out of the AI coach's context). */
const val FREEDOM_GOAL = "🔓 Break free from a habit"

/** The text a person can send their trusted person — it says nothing about the struggle. */
const val TRUSTED_TEXT = "I'm struggling right now. Can you call me or pray for me?"

// ── Streak math ───────────────────────────────────────────────────────────────

fun FreedomStruggle.cleanMs(nowMs: Long): Long = (nowMs - streakStartMs).coerceAtLeast(0L)

fun FreedomStruggle.currentDays(nowMs: Long): Int = (cleanMs(nowMs) / DAY_MS).toInt()

fun FreedomStruggle.totalCleanDays(nowMs: Long): Int =
    ((pastRuns.sumOf { (it.endMs - it.startMs).coerceAtLeast(0L) } + cleanMs(nowMs)) / DAY_MS).toInt()

fun FreedomStruggle.bestDays(nowMs: Long): Int =
    maxOf(pastRuns.maxOfOrNull { ((it.endMs - it.startMs).coerceAtLeast(0L) / DAY_MS).toInt() } ?: 0, currentDays(nowMs))

/** A slip ends the current run and starts a new one at [atMs]. Totals and best are kept. */
fun FreedomStruggle.slipped(atMs: Long): FreedomStruggle {
    val end = atMs.coerceAtLeast(streakStartMs)
    return copy(pastRuns = (pastRuns + FreedomRun(streakStartMs, end)).takeLast(MAX_RUNS), streakStartMs = end)
}

/** What Freedom calls the struggle on its own screens. */
fun FreedomStruggle.displayName(): String = when {
    nickname.isNotBlank() -> nickname.trim()
    kind == FreedomKind.OTHER && customName.isNotBlank() -> customName.trim()
    else -> kind.short
}

/** "5 hours" on the first day, then "12 days". */
fun freedomCounterLabel(cleanMs: Long): Pair<String, String> {
    val days = (cleanMs / DAY_MS).toInt()
    if (days >= 1) return "$days" to if (days == 1) "day free" else "days free"
    val hours = (cleanMs / 3_600_000L).toInt()
    if (hours >= 1) return "$hours" to if (hours == 1) "hour free" else "hours free"
    val minutes = (cleanMs / 60_000L).toInt().coerceAtLeast(0)
    return "$minutes" to if (minutes == 1) "minute free" else "minutes free"
}

// ── Milestones ────────────────────────────────────────────────────────────────

val FREEDOM_MILESTONES: List<Int> = listOf(1, 3, 7, 14, 30, 60, 90, 180, 365) + (2..30).map { it * 365 }

fun milestoneLabel(days: Int): String = when {
    days == 1 -> "1 day"
    days == 7 -> "1 week"
    days == 14 -> "2 weeks"
    days == 180 -> "6 months"
    days == 365 -> "1 year"
    days > 365 && days % 365 == 0 -> "${days / 365} years"
    else -> "$days days"
}

fun milestonePoints(days: Int): Int = when (days) {
    1 -> 10; 3 -> 15; 7 -> 25; 14 -> 35; 30 -> 50; 60 -> 75; 90 -> 100; 180 -> 150; 365 -> 250
    else -> if (days > 365) 250 else 0
}

fun nextMilestone(days: Int): Int? = FREEDOM_MILESTONES.firstOrNull { it > days }

/** Milestones this run reached since Freedom was set up that haven't been celebrated yet. */
fun FreedomStruggle.dueMilestones(nowMs: Long): List<Int> {
    val days = currentDays(nowMs)
    return FREEDOM_MILESTONES.filter { d ->
        d <= days && d !in milestonesAwarded && streakStartMs + d * DAY_MS > createdMs
    }
}

// ── Check-ins, urges and what they show ──────────────────────────────────────

fun FreedomState.checkInFor(struggleId: String, date: String): FreedomCheckIn? =
    checkIns.firstOrNull { it.struggleId == struggleId && it.date == date }

fun FreedomState.withCheckIn(c: FreedomCheckIn): FreedomState =
    copy(checkIns = (checkIns.filterNot { it.struggleId == c.struggleId && it.date == c.date } + c)
        .sortedBy { it.date }.takeLast(MAX_CHECKINS))

fun FreedomState.withUrge(u: UrgeLog): FreedomState = copy(urges = (urges + u).sortedBy { it.atMs }.takeLast(MAX_URGES))

fun FreedomState.withStruggle(s: FreedomStruggle): FreedomState =
    copy(struggles = struggles.map { if (it.id == s.id) s else it })

/** Every check-in is honest, so every check-in counts (once a day per struggle). */
const val FREEDOM_CHECKIN_POINTS = 5
const val FREEDOM_PLAN_POINTS = 5

data class FreedomInsights(
    val urgeCount: Int,
    val rodeOut: Int,
    /** e.g. "Late at night (9 p.m.–5 a.m.)", when one stretch of the day stands out. */
    val hardestTime: String?,
    val hardestDay: String?,
    val topTriggers: List<UrgeTrigger>
)

internal val TIME_WINDOWS = listOf(
    "Mornings (5 a.m.–noon)" to (5..11),
    "Afternoons (noon–5 p.m.)" to (12..16),
    "Evenings (5–9 p.m.)" to (17..20),
    "Late at night (9 p.m.–5 a.m.)" to ((21..23) + (0..4))
)
internal val WEEKDAYS = listOf("Sundays", "Mondays", "Tuesdays", "Wednesdays", "Thursdays", "Fridays", "Saturdays")

/** What the person's own urge log shows — only patterns with enough behind them. */
fun freedomInsights(urges: List<UrgeLog>, struggleId: String, zone: TimeZone = TimeZone.getDefault()): FreedomInsights? {
    val mine = urges.filter { it.struggleId == struggleId }
    if (mine.size < 3) return null
    val cal = Calendar.getInstance(zone)
    val hours = mine.map { cal.timeInMillis = it.atMs; cal.get(Calendar.HOUR_OF_DAY) }
    val days = mine.map { cal.timeInMillis = it.atMs; cal.get(Calendar.DAY_OF_WEEK) - 1 }
    val window = TIME_WINDOWS.map { (label, range) -> label to hours.count { it in range } }.maxByOrNull { it.second }
    val hardestTime = window?.takeIf { it.second >= 2 && it.second * 10 >= mine.size * 5 }?.first
    val day = days.groupingBy { it }.eachCount().maxByOrNull { it.value }
    val hardestDay = day?.takeIf { it.value >= 3 && it.value * 10 >= mine.size * 3 }?.let { WEEKDAYS[it.key] }
    val triggers = mine.flatMap { it.triggers }.groupingBy { it }.eachCount()
        .filter { it.value >= 2 }.entries.sortedByDescending { it.value }.take(2).map { it.key }
    return FreedomInsights(
        urgeCount = mine.size,
        rodeOut = mine.count { it.outcome != UrgeOutcome.SLIPPED },
        hardestTime = hardestTime, hardestDay = hardestDay, topTriggers = triggers
    )
}

// ── Scripture, practical steps and help, per struggle ────────────────────────
// Scripture from the World English Bible (public domain).

data class FreedomVerse(val text: String, val reference: String)

data class FreedomHelpline(
    val name: String,
    val detail: String,
    val call: String? = null,
    val text: String? = null,
    val web: String? = null
)

data class FreedomProfile(
    val verses: List<FreedomVerse>,
    val tips: List<String>,
    val helplines: List<FreedomHelpline>,
    /** Safety information that must be seen (e.g. withdrawal risks). */
    val safetyNote: String? = null
)

val V_ESCAPE = FreedomVerse(
    "No temptation has taken you except what is common to man. God is faithful, who will not allow you to be tempted above what you are able, but will with the temptation also make the way of escape, that you may be able to endure it.",
    "1 Corinthians 10:13"
)
private val V_COVENANT = FreedomVerse("I made a covenant with my eyes; how then should I look lustfully at a young woman?", "Job 31:1")
private val V_CLEAN_HEART = FreedomVerse("Create in me a clean heart, O God. Renew a right spirit within me.", "Psalm 51:10")
private val V_PURE = FreedomVerse("Blessed are the pure in heart, for they shall see God.", "Matthew 5:8")
private val V_TURN_EYES = FreedomVerse("Turn my eyes away from looking at worthless things. Revive me in your ways.", "Psalm 119:37")
private val V_CONTENT = FreedomVerse(
    "Be free from the love of money, content with such things as you have, for he has said, “I will in no way leave you, neither will I in any way forsake you.”",
    "Hebrews 13:5"
)
private val V_GAIN = FreedomVerse("But godliness with contentment is great gain.", "1 Timothy 6:6")
private val V_SILVER = FreedomVerse("He who loves silver shall not be satisfied with silver; nor he who loves abundance, with increase. This also is vanity.", "Ecclesiastes 5:10")
private val V_SPIRIT = FreedomVerse("Don’t be drunken with wine, in which is dissipation, but be filled with the Spirit.", "Ephesians 5:18")
private val V_SOBER = FreedomVerse("Be sober and self-controlled. Be watchful. Your adversary, the devil, walks around like a roaring lion, seeking whom he may devour.", "1 Peter 5:8")
private val V_MOCKER = FreedomVerse("Wine is a mocker, and beer is a brawler. Whoever is led astray by them is not wise.", "Proverbs 20:1")
private val V_TEMPLE = FreedomVerse("Or don’t you know that your body is a temple of the Holy Spirit which is in you, which you have from God? You are not your own.", "1 Corinthians 6:19")
private val V_STRENGTH = FreedomVerse("I can do all things through Christ, who strengthens me.", "Philippians 4:13")
private val V_REDEEM = FreedomVerse("Therefore watch carefully how you walk, not as unwise, but as wise, redeeming the time, because the days are evil.", "Ephesians 5:15–16")
private val V_COUNT_DAYS = FreedomVerse("So teach us to count our days, that we may gain a heart of wisdom.", "Psalm 90:12")
private val V_NOT_MASTERED = FreedomVerse(
    "“All things are lawful for me,” but not all things are expedient. “All things are lawful for me,” but I will not be brought under the power of anything.",
    "1 Corinthians 6:12"
)
private val V_RENEW = FreedomVerse("Don’t be conformed to this world, but be transformed by the renewing of your mind.", "Romans 12:2")
private val V_STAND_FIRM = FreedomVerse("Stand firm therefore in the liberty by which Christ has made us free, and don’t be entangled again with a yoke of bondage.", "Galatians 5:1")
private val V_FREE_INDEED = FreedomVerse("If therefore the Son makes you free, you will be free indeed.", "John 8:36")
private val V_REFUGE = FreedomVerse("God is our refuge and strength, a very present help in trouble.", "Psalm 46:1")

/** Grace after a slip. */
val FREEDOM_SLIP_VERSES = listOf(
    FreedomVerse("There is therefore now no condemnation to those who are in Christ Jesus.", "Romans 8:1"),
    FreedomVerse("If we confess our sins, he is faithful and righteous to forgive us the sins, and to cleanse us from all unrighteousness.", "1 John 1:9"),
    FreedomVerse("For a righteous man falls seven times, and rises up again.", "Proverbs 24:16"),
    FreedomVerse(
        "It is because of the LORD’s loving kindnesses that we are not consumed, because his mercies don’t fail. They are new every morning. Great is your faithfulness.",
        "Lamentations 3:22–23"
    )
)

const val FREEDOM_SLIP_PRAYER =
    "Lord, I fell again, and I won't pretend I didn't. Thank you that your mercy is bigger than my failure. Forgive me, wash me clean, and give me strength for tomorrow. I'm not giving up, because you haven't given up on me. Amen."

/**
 * The helplines to show on this phone. The US numbers below only connect from the US, so elsewhere the list starts
 * with the local emergency number and Find A Helpline (verified crisis lines by country), and keeps only the entries
 * that work from anywhere (online groups).
 */
fun localHelplines(lines: List<FreedomHelpline>, countryIso: String): List<FreedomHelpline> {
    if (CrisisLine.has988(countryIso)) return lines
    val n = SafetyLogic.defaultEmergencyNumber(countryIso)
    val local = FreedomHelpline(
        "Crisis help where you are",
        "Call $n in an emergency, or find a free, confidential helpline in your country.",
        call = n, web = CrisisLine.DIRECTORY
    )
    return listOf(local) + lines.filter { it.call == null && it.text == null }
}

// US helplines, checked against the official sites.

/** National Domestic Violence Hotline (thehotline.org): call 1-800-799-7233 or text START to 88788, 24/7, English and Spanish. */
val HELP_DOMESTIC_VIOLENCE = FreedomHelpline(
    "National Domestic Violence Hotline",
    "1-800-799-SAFE (1-800-799-7233), or text START to 88788. Free, confidential, 24/7, in English and Spanish. If someone may check your phone, call from a safe phone or use the website's quick exit.",
    call = "18007997233", text = "88788", web = "https://www.thehotline.org"
)

val HELP_CRISIS = FreedomHelpline(
    "988 Suicide & Crisis Lifeline", "If you feel hopeless or unsafe. Call or text 988, free and confidential, 24/7.",
    call = "988", text = "988", web = "https://988lifeline.org"
)
val HELP_SAMHSA = FreedomHelpline(
    "SAMHSA National Helpline", "1-800-662-4357. Free, confidential treatment referrals for alcohol, drugs and mental health, 24/7, in English and Spanish.",
    call = "18006624357", web = "https://www.samhsa.gov/find-help/helplines/national-helpline"
)
val HELP_GAMBLING = FreedomHelpline(
    "National Problem Gambling Helpline", "1-800-MY-RESET (1-800-697-3738). Call, text or chat, free and confidential, 24/7.",
    call = "18006973738", text = "18006973738", web = "https://www.1800myreset.org"
)
val HELP_QUITLINE = FreedomHelpline(
    "Quitline", "1-800-QUIT-NOW (1-800-784-8669). Free coaching to quit smoking or vaping.",
    call = "18007848669"
)
val HELP_CELEBRATE_RECOVERY = FreedomHelpline(
    "Celebrate Recovery", "Christ-centered recovery groups for any hurt, habit or hang-up, at churches near you and online.",
    web = "https://celebraterecovery.com"
)

/** The profile for [kind]. Wellness users get original thoughts instead of Scripture and a secular support group. */
fun freedomProfile(kind: FreedomKind, faith: Boolean = true): FreedomProfile {
    val base = faithFreedomProfile(kind)
    if (faith) return base
    return base.copy(
        verses = wellnessFreedomThoughts(kind),
        helplines = base.helplines.map { if (it === HELP_CELEBRATE_RECOVERY) HELP_SMART else it }
    )
}

private fun faithFreedomProfile(kind: FreedomKind): FreedomProfile = when (kind) {
    FreedomKind.PORN -> FreedomProfile(
        verses = listOf(V_COVENANT, V_ESCAPE, V_CLEAN_HEART, V_PURE, V_TURN_EYES),
        tips = listOf(
            "Charge your phone outside the bedroom at night.",
            "Turn on SafeSearch in your browser and Google, and use your phone's content filters.",
            "Know your danger times — late at night, alone, tired — and plan something else for them.",
            "When an urge hits, change rooms. Moving breaks the loop.",
            "Tell one person you trust. Secrecy feeds this; honesty starves it."
        ),
        helplines = listOf(HELP_CELEBRATE_RECOVERY, HELP_CRISIS)
    )
    FreedomKind.GAMBLING -> FreedomProfile(
        verses = listOf(V_CONTENT, V_GAIN, V_SILVER, V_ESCAPE),
        tips = listOf(
            "Delete betting apps and block gambling sites on your phone.",
            "Sign up for self-exclusion with your state and with any betting apps you've used.",
            "Ask your bank whether it can block gambling transactions.",
            "Let someone you trust help with your money for a season.",
            "Chasing losses never wins them back. The only way to stop losing is to stop."
        ),
        helplines = listOf(HELP_GAMBLING, HELP_CELEBRATE_RECOVERY, HELP_CRISIS)
    )
    FreedomKind.ALCOHOL -> FreedomProfile(
        verses = listOf(V_SPIRIT, V_SOBER, V_MOCKER, V_ESCAPE),
        tips = listOf(
            "Clear the alcohol out of your home.",
            "Plan what you'll drink instead — sparkling water, tea, something you enjoy.",
            "Have your answer ready when someone offers: “No thanks, I'm good.”",
            "Stay away from the places and people you usually drink with, for now.",
            "Evenings are often hardest. Plan a walk, a call or an early night."
        ),
        helplines = listOf(HELP_SAMHSA, HELP_CELEBRATE_RECOVERY, HELP_CRISIS),
        safetyNote = "If you drink heavily every day, talk to a doctor before you stop. Quitting suddenly can cause dangerous withdrawal, including seizures."
    )
    FreedomKind.DRUGS -> FreedomProfile(
        verses = listOf(V_TEMPLE, V_SOBER, V_ESCAPE, V_REFUGE),
        tips = listOf(
            "Get rid of what you use and anything you use it with.",
            "Delete the numbers of people you get it from.",
            "Plan for your hardest hours — who you'll call and where you'll go.",
            "Ask a doctor about treatment. Medicines and counseling can make this much easier."
        ),
        helplines = listOf(HELP_SAMHSA, HELP_CELEBRATE_RECOVERY, HELP_CRISIS),
        safetyNote = "If you've been using every day, talk to a doctor before you stop — withdrawal from some drugs and pills can be dangerous. After a break your tolerance drops, so the amount you used to take can cause an overdose. If opioids are involved, keep naloxone (Narcan) nearby; it's sold without a prescription. If someone may be overdosing, call 911."
    )
    FreedomKind.SMOKING -> FreedomProfile(
        verses = listOf(V_TEMPLE, V_STRENGTH, V_ESCAPE),
        tips = listOf(
            "Cravings usually pass within a few minutes. Ride them out with slow breaths or a glass of water.",
            "Get rid of cigarettes, vapes, lighters and ashtrays.",
            "Change the routines you smoke with, like coffee breaks or the drive home.",
            "Quit coaching and medicines like patches or gum can make it easier — ask your doctor or the Quitline."
        ),
        helplines = listOf(HELP_QUITLINE, HELP_CELEBRATE_RECOVERY, HELP_CRISIS)
    )
    FreedomKind.GAMING -> FreedomProfile(
        verses = listOf(V_REDEEM, V_COUNT_DAYS, V_NOT_MASTERED),
        tips = listOf(
            "Set a daily limit with your phone's or console's screen-time settings.",
            "Move the console or gaming PC out of your bedroom.",
            "Uninstall the one game that pulls you hardest.",
            "Fill those hours on purpose: exercise, friends, something you make with your hands."
        ),
        helplines = listOf(HELP_CELEBRATE_RECOVERY, HELP_CRISIS)
    )
    FreedomKind.SCROLLING -> FreedomProfile(
        verses = listOf(V_TURN_EYES, V_REDEEM, V_RENEW),
        tips = listOf(
            "Turn on app limits for the apps that pull you in.",
            "Move them off your home screen, or delete them for a while.",
            "Keep the first and last hour of your day phone-free.",
            "Switch your screen to grayscale — it makes scrolling less tempting."
        ),
        helplines = listOf(HELP_CELEBRATE_RECOVERY, HELP_CRISIS)
    )
    FreedomKind.OTHER, FreedomKind.PRIVATE -> FreedomProfile(
        verses = listOf(V_ESCAPE, V_STAND_FIRM, V_FREE_INDEED, V_REFUGE),
        tips = listOf(
            "Notice what usually comes right before the urge — a time, a place, a feeling.",
            "Make it harder to reach: remove easy access wherever you can.",
            "Tell one person you trust.",
            "Have a plan for your hardest hour."
        ),
        helplines = listOf(HELP_CELEBRATE_RECOVERY, HELP_SAMHSA, HELP_CRISIS)
    )
}

/** One verse (or, in Wellness, one thought) a day, rotating through the struggle's list. */
fun freedomVerseOfTheDay(kind: FreedomKind, dayOfYear: Int, faith: Boolean = true): FreedomVerse {
    val verses = freedomProfile(kind, faith).verses
    return verses[Math.floorMod(dayOfYear, verses.size)]
}

// ── The guided urge sessions ─────────────────────────────────────────────────

private fun urgeScript(specific: String) = """
You reached for help instead of giving in. That already took courage. I'm right here with you.

[PAUSE 2 SECONDS]

Here is something true about every urge. Like a wave, it rises, it peaks, and then it passes. You don't have to fight it forever. You only have to outlast this one.

[PAUSE 2 SECONDS]

Let's slow your body down first. Breathe in through your nose, and let the breath out slowly, longer than it came in.

[BREATHE CALM 4]

Good. Now notice the urge, without obeying it. Where do you feel it? Your chest, your stomach, your hands? Just notice it, like a wave you're watching from the shore.

[PAUSE 6 SECONDS]

$specific

[PAUSE 4 SECONDS]

Ask yourself what is underneath this. Are you tired? Lonely? Stressed? Angry? Bored? An urge is often a cry for something real. God cares about that need, and he can meet it.

[PAUSE 6 SECONDS]

Hear this promise. "No temptation has taken you except what is common to man. God is faithful, who will not allow you to be tempted above what you are able, but will with the temptation also make the way of escape, that you may be able to endure it."

[PAUSE 4 SECONDS]

Pray with me. Lord, I don't want to do this. Give me strength for the next hour. Be closer to me than this craving. Thank you that you never leave me. Amen.

[PAUSE 4 SECONDS]

Notice how the wave has already changed. It's lower than when you started, and you're still standing.

Now choose your next step. Call someone you trust. Go for a short walk. Or stay here and breathe a little longer. Whatever you choose, you are not alone.
""".trimIndent()

val FREEDOM_URGE_JOURNEYS: List<SanctuaryJourney> = UrgeFamily.values().map { f ->
    SanctuaryJourney(
        id = f.journeyId,
        // Neutral on purpose: this title shows in the playback notification.
        title = "A quiet moment", subtitle = "Ride it out",
        moment = SanctuaryMoment.ANXIOUS, script = urgeScript(f.specific),
        soundscape = Soundscape.SANCTUARY, scene = SceneKind.NIGHT, breath = BreathPattern.CALM
    )
}

fun urgeJourneyFor(kind: FreedomKind?, faith: Boolean = true): SanctuaryJourney {
    val id = (kind?.family ?: UrgeFamily.GENERAL).journeyId
    return (if (faith) FREEDOM_URGE_JOURNEYS else WELLNESS_URGE_JOURNEYS).first { it.id.removePrefix("w") == id }
}

fun isFreedomJourney(id: String): Boolean = id.startsWith("freedom_") || id.startsWith("wfreedom_")

/** Verses (or thoughts) for after a slip, and the closing prayer (or commitment). */
fun freedomSlipVerses(faith: Boolean): List<FreedomVerse> = if (faith) FREEDOM_SLIP_VERSES else WELLNESS_SLIP_THOUGHTS
fun freedomSlipPrayer(faith: Boolean): String = if (faith) FREEDOM_SLIP_PRAYER else WELLNESS_SLIP_COMMITMENT

// ── Storage format (encrypted by FreedomStore) ───────────────────────────────

fun FreedomState.toJson(): String {
    val root = JSONObject()
    root.put("v", 1)
    root.put("activeId", activeId)
    root.put("lock", lockEnabled)
    root.put("home", showOnHome)
    root.put("reminderHour", reminderHour)
    root.put("inviteDismissed", inviteDismissed)
    trusted?.let { root.put("trusted", JSONObject().put("name", it.name).put("phone", it.phone)) }
    partner?.let { root.put("partner", it.toJson()) }
    root.put("block", block.toJson())
    root.put("struggles", JSONArray().apply {
        struggles.forEach { s ->
            put(JSONObject().apply {
                put("id", s.id); put("kind", s.kind.name); put("custom", s.customName); put("nick", s.nickname)
                put("why", s.why); put("created", s.createdMs); put("start", s.streakStartMs); put("focus", s.focusTip)
                put("planDay", s.planDay); put("planLastRead", s.planLastRead)
                put("runs", JSONArray().apply { s.pastRuns.forEach { r -> put(JSONArray().put(r.startMs).put(r.endMs)) } })
                put("awarded", JSONArray().apply { s.milestonesAwarded.sorted().forEach { put(it) } })
            })
        }
    })
    root.put("checkIns", JSONArray().apply {
        checkIns.forEach { c -> put(JSONArray().put(c.date).put(c.struggleId).put(c.status.name)) }
    })
    root.put("urges", JSONArray().apply {
        urges.forEach { u ->
            put(JSONObject().apply {
                put("at", u.atMs); put("s", u.struggleId); put("i", u.intensity); put("o", u.outcome.name)
                put("t", JSONArray().apply { u.triggers.forEach { put(it.name) } })
            })
        }
    })
    return root.toString()
}

private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    if (name == null) null else enumValues<E>().firstOrNull { it.name == name }

fun parseFreedomState(json: String): FreedomState {
    val root = JSONObject(json)
    val struggles = mutableListOf<FreedomStruggle>()
    root.optJSONArray("struggles")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val kind = enumOrNull<FreedomKind>(o.optString("kind")) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            val runs = mutableListOf<FreedomRun>()
            o.optJSONArray("runs")?.let { r ->
                for (j in 0 until r.length()) {
                    val p = r.optJSONArray(j) ?: continue
                    runs += FreedomRun(p.optLong(0), p.optLong(1))
                }
            }
            val awarded = mutableSetOf<Int>()
            o.optJSONArray("awarded")?.let { a -> for (j in 0 until a.length()) awarded += a.optInt(j) }
            struggles += FreedomStruggle(
                id = id, kind = kind, customName = o.optString("custom"), nickname = o.optString("nick"),
                why = o.optString("why"), createdMs = o.optLong("created"), streakStartMs = o.optLong("start"),
                pastRuns = runs, milestonesAwarded = awarded, focusTip = o.optString("focus"),
                planDay = o.optInt("planDay", 0), planLastRead = o.optString("planLastRead", "")
            )
        }
    }
    val checkIns = mutableListOf<FreedomCheckIn>()
    root.optJSONArray("checkIns")?.let { arr ->
        for (i in 0 until arr.length()) {
            val p = arr.optJSONArray(i) ?: continue
            val status = enumOrNull<DayStatus>(p.optString(2)) ?: continue
            checkIns += FreedomCheckIn(p.optString(0), p.optString(1), status)
        }
    }
    val urges = mutableListOf<UrgeLog>()
    root.optJSONArray("urges")?.let { arr ->
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val outcome = enumOrNull<UrgeOutcome>(o.optString("o")) ?: continue
            val triggers = mutableSetOf<UrgeTrigger>()
            o.optJSONArray("t")?.let { t -> for (j in 0 until t.length()) enumOrNull<UrgeTrigger>(t.optString(j))?.let { triggers += it } }
            urges += UrgeLog(o.optLong("at"), o.optString("s"), o.optInt("i").coerceIn(0, 5), triggers, outcome)
        }
    }
    val trusted = root.optJSONObject("trusted")?.let { t ->
        TrustedPerson(t.optString("name"), t.optString("phone")).takeIf { it.phone.isNotBlank() }
    }
    return FreedomState(
        struggles = struggles,
        activeId = root.optString("activeId"),
        checkIns = checkIns,
        urges = urges,
        trusted = trusted,
        lockEnabled = root.optBoolean("lock", false),
        showOnHome = root.optBoolean("home", false),
        reminderHour = root.optInt("reminderHour", 21).let { if (it in 0..23) it else -1 },
        inviteDismissed = root.optBoolean("inviteDismissed", false),
        partner = parsePartnerLink(root.optJSONObject("partner")),
        block = parseBlockSettings(root.optJSONObject("block"))
    )
}
