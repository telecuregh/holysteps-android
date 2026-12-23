package com.holysteps.app.data

import android.content.Context
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

// ════════════════════════════════════════════════════════════════════════════
// Living Home: every part of Home says something about this person's own day.
//
// Each time Home opens is a decision point (just-in-time adaptive interventions,
// Nahum-Shani et al., Annals of Behavioral Medicine 2018). The tailoring variables
// are the person's own data: today's check-in, last night's sleep and resting heart
// rate, steps, cycle, streaks, routines and the patterns in "What your days show".
// Each part below has written decision rules, first match wins, and "nothing
// special" is always allowed. Sections never move or reorder (adaptive screens must
// stay predictable, Gajos et al. 2008): only what they say changes.
//
// Pure functions over plain values, so every rule is unit tested. The only state
// kept is in [LivingHomeStore] (on this phone): feeling taps, today's verse, and the
// days Home saw a Perfect Day. Nothing is sent anywhere. Plain US English; no
// medical claims, never "caused"; non-faith mode never uses prayer or God words.
// ════════════════════════════════════════════════════════════════════════════

object LivingHome {

    /** Prayer (or practice) streak lengths worth a word on Home. Never used for the walking streak (P2). */
    val MILESTONES = setOf(3, 7, 14, 21, 30, 40, 50, 100)

    /** The hero line never runs longer than this. */
    const val HERO_MAX = 44

    // ── 1. The hero's live line ──────────────────────────────────────────────

    /** What the hero line can look at, gathered once when Home opens. */
    data class Today(
        val today: String,
        val hour: Int,
        val faith: Boolean,
        val male: Boolean = false,
        /** Last night's sleep from a ring or watch, in minutes (null without one). */
        val sleepMin: Int? = null,
        val restingHr: Int? = null,
        val restingHrUsual: Int? = null,
        val checkIn: DailyCheckIn? = null,
        /** Body & energy (or pacing) made today a rest day. */
        val bodyRest: Boolean = false,
        val sabbath: Boolean = false,
        val perfectDayYesterday: Boolean = false,
        val prayerStreak: Int = 0,
        val walkStreak: Int = 0,
        val stepsYesterday: Int? = null,
        val stepGoal: Int = 8000,
        /** The id of the strongest "What your days show" finding the person can act on, if any. */
        val leverFindingId: String? = null,
        /** Today's cycle day, only for women who track a cycle and have logged a period. */
        val cycleDay: Int? = null,
        val cycleLength: Int = 28,
        val periodLength: Int = 5,
        val mensPhase: MensPhase? = null,
        val doneCount: Int = 0,
        val stepsToday: Int = 0,
    )

    /** One plain line about today for the hero, under the greeting. The first rule that matches wins. */
    fun heroLine(t: Today): String {
        careLine(t)?.let { return it }
        winLine(t)?.let { return it }
        t.leverFindingId?.let { patternLine(it, t.faith) }?.let { return it }
        rhythmLine(t)?.let { return it }
        return progressLine(t)
    }

    /** Rule 1: care today. */
    internal fun careLine(t: Today): String? = when {
        t.sleepMin != null && t.sleepMin in 1 until 6 * 60 -> "Short night. Today's goal is gentler."
        t.restingHr != null && t.restingHrUsual != null && t.restingHr - t.restingHrUsual >= 5 -> "Your heart is working harder today. Go easy."
        t.checkIn != null && (t.checkIn.mood in 1..2 || (t.faith && t.checkIn.peace in 1..2)) -> "A heavy start. Be gentle with yourself."
        t.bodyRest -> "A rest day. Your streak is safe."
        else -> null
    }

    /** Rule 2: a win to keep going. */
    internal fun winLine(t: Today): String? = when {
        t.perfectDayYesterday -> "Perfect Day yesterday. Keep it going."
        t.prayerStreak in MILESTONES -> if (t.faith) "${t.prayerStreak} days of prayer in a row." else "${t.prayerStreak} days of practice in a row."
        // No line for walking-streak milestones (patent design-around P2, see StreakRewards): the walking streak is a
        // plain counter, and yesterday's goal is said as a daily fact below.
        t.stepsYesterday != null && t.stepGoal > 0 && t.stepsYesterday >= t.stepGoal -> "You hit your step goal yesterday."
        else -> null
    }

    /** Rule 3: the person's own clearest pattern, said as a short plain sentence (only ones that read well). */
    fun patternLine(findingId: String, faith: Boolean): String? = when (findingId) {
        "morning_sleep", "morning_sleep_rated" -> "You sleep better after morning walks."
        "active_sleep", "active_sleep_rated" -> "You sleep better after active days."
        "active_mood" -> "Your mood is better on active days."
        "active_energy_next" -> "More energy for you after active days."
        "workout_energy" -> "You have more energy after a workout."
        "workout_mood" -> "Your mood is better on workout days."
        "prayed_mood" -> if (faith) "Your mood is better on days you pray." else "Your mood is better on practice days."
        "prayed_peace" -> if (faith) "You feel more peace on days you pray." else null
        "prayed_rhr" -> if (faith) "Your heart rests easier on prayer days." else "Your heart rests easier on practice days."
        "calm_mood" -> "Your mood is better on calm-session days."
        "calm_rhr" -> "Your heart rests easier on calm days."
        "journal_mood_next" -> "Journaling goes with a better next day."
        "sleep_mood" -> "A good night goes with a better mood."
        "sleep_energy" -> "A good night goes with more energy."
        "sleep_steps" -> "You move more after a good night."
        "sleep_headache" -> "Good nights mean fewer headaches for you."
        "water_energy" -> "More water goes with more energy for you."
        "food_energy" -> "Whole food goes with more energy for you."
        "food_mood" -> "Your mood is better on whole-food days."
        "bible_mood" -> if (faith) "Your mood is better on Bible days." else null
        "bible_peace" -> if (faith) "You feel more peace on Bible days." else null
        "devotional_mood" -> if (faith) "Your mood is better on devotional days." else null
        "devotional_peace" -> if (faith) "You feel more peace on devotional days." else null
        "listen_sleep" -> "You sleep better after a listening day."
        "light_mood" -> "Morning light goes with a better mood."
        "light_energy" -> "Morning light goes with more energy."
        "light_sleep" -> "You sleep better after morning light."
        "sounds_sleep" -> "Sleep sounds go with longer nights for you."
        "sounds_energy" -> "Sleep sounds go with more energy next day."
        "prayerwalk_mood" -> if (faith) "Prayer walks go with a better mood." else null
        "prayerwalk_peace" -> if (faith) "You feel more peace after prayer walks." else null
        "service_mood" -> "Helping others goes with a better mood."
        "service_peace" -> if (faith) "Helping others goes with more peace." else null
        "gratitude_mood" -> "Gratitude goes with a better next day."
        else -> null
    }

    /** Rule 4: the cycle, men's phase, or the Sabbath. */
    internal fun rhythmLine(t: Today): String? {
        val day = t.cycleDay
        if (!t.male && day != null && day > 0) {
            val until = t.cycleLength - day + 1
            if (until in 1..3) return if (until == 1) "Your period is about 1 day away." else "Your period is about $until days away."
            if (day <= t.periodLength) return "Period day $day. Go gently."
        }
        if (t.male) when (t.mensPhase) {
            MensPhase.PEAK -> return "A peak-energy day. Make it count."
            MensPhase.BUILD -> return "A building day. Keep it steady."
            MensPhase.REST -> return "A lighter day. Recovery counts."
            MensPhase.RESET -> return "A reset day. Rest and plan ahead."
            null -> {}
        }
        if (t.sabbath) return if (t.faith) "Sabbath rest today." else "A rest day today."
        return null
    }

    /** Rule 5: where today stands. Nothing done yet is never shown as a zero: it is a welcoming next step. */
    internal fun progressLine(t: Today): String = when {
        t.doneCount == 0 && t.hour < 12 -> if (t.faith) "Start with a short prayer." else "Start with a morning intention."
        t.doneCount == 0 && t.stepsToday > 0 -> "${"%,d".format(Locale.US, t.stepsToday)} steps so far today"
        t.doneCount == 0 -> if (t.faith) "Begin today with one short prayer." else "Begin today with one small step."
        t.stepsToday > 0 -> "${t.doneCount} of 4 done · ${"%,d".format(Locale.US, t.stepsToday)} steps so far"
        else -> "${t.doneCount} of 4 done today"
    }

    // ── 2. "How are you feeling?" orders itself ──────────────────────────────

    data class FeelingTap(val atMs: Long, val label: String)

    /** What today says about how the person may feel. */
    data class FeelingContext(
        val heavy: Boolean = false,          // today's check-in mood or peace at 2 or lower
        val workedOut: Boolean = false,
        val periodNear: Boolean = false,     // period days, or 1 to 3 days before
        val menopause: Boolean = false,
        val hour: Int = 12,
    )

    /**
     * The feelings in the order that fits now: a boost from today plus the person's own habit (how often they tapped
     * each one in the last 28 days at this part of the day: +1 per 2 taps, at most +3). Ties keep the default order.
     * Decided once when Home opens, so nothing jumps while the person looks at it.
     */
    fun feelingOrder(labels: List<String>, c: FeelingContext, taps: List<FeelingTap>, now: Long, zone: ZoneId = ZoneId.systemDefault()): List<String> {
        val window = Habits.windowOf(c.hour)
        val cut = now - 28 * 86_400_000L
        val counts = taps.filter { it.atMs in cut..now && Habits.windowOf(LocalDateTime.ofInstant(Instant.ofEpochMilli(it.atMs), zone).hour) == window }
            .groupingBy { it.label }.eachCount()
        fun score(label: String): Int {
            var s = 0
            if (c.heavy && label == "Anxious") s += 3
            if (c.heavy && label == "Overwhelmed") s += 2
            if (c.workedOut && label == "Just worked out") s += 3
            if (c.periodNear && label == "Period days") s += 3
            if (c.menopause && label == "Menopause symptoms") s += 2
            if ((c.hour >= 21 || c.hour < 5) && label == "Overwhelmed") s += 1
            s += ((counts[label] ?: 0) / 2).coerceAtMost(3)
            return s
        }
        return labels.withIndex()
            .sortedWith(compareByDescending<IndexedValue<String>> { score(it.value) }.thenBy { it.index })
            .map { it.value }
    }

    // ── 3. Today's four steps ────────────────────────────────────────────────

    enum class StepKind { FAITH, LEARN, MOVE, CARE }

    data class Step(val kind: StepKind, val emoji: String, val title: String, val subtitle: String, val done: Boolean, val route: String)

    /** Everything the four rows need. */
    data class StepsInput(
        val today: String,
        val faith: Boolean,
        val male: Boolean = false,
        // Faith
        val prayedToday: Boolean = false,
        val prayerStreak: Int = 0,
        /** The usual time (minutes after midnight) they pray or practice, when a routine is known. */
        val usualPrayMinute: Int? = null,
        // Learn: how many of the last 14 days (today included) they used each
        val devotionalDays: Int = 0,
        val bibleDays: Int = 0,
        val journalDays: Int = 0,
        val devotionalDay: Int = 1,
        val devotionalReadToday: Boolean = false,
        val bibleReadToday: Boolean = false,
        /** Where the Bible reader stopped, "John|3" ("" when never). */
        val bibleLast: String = "",
        val journaledToday: Boolean = false,
        // Move
        val steps: Int = 0,
        val stepsYesterday: Int? = null,
        val stepGoal: Int = 8000,
        val stepTarget: Int = 8000,
        val walkStreak: Int = 0,
        val sabbath: Boolean = false,
        val bodyRest: Boolean = false,
        val pacingMode: Boolean = false,
        val shortNight: Boolean = false,
        val lowEnergy: Boolean = false,
        val periodDay: Boolean = false,
        /** A workout program day: (program id, day number, done today), or null. */
        val programDay: Triple<String, Int, Boolean>? = null,
        // Care
        val wellnessDone: Boolean = false,
        val checkIn: DailyCheckIn? = null,
        val yesterdayCheckIn: DailyCheckIn? = null,
    )

    /** The four rows, always in this order: faith, learn, move, care. */
    fun encouragement(plan: List<Step>, steps: Int, faith: Boolean): String {
        val done = plan.filter { it.done }.map { it.kind }
        val practice = if (faith) "prayer" else "your practice"
        return when {
            done.size == 4 -> "You made time for every part of your day. Which moment would you like to repeat tomorrow?"
            StepKind.FAITH in done && steps > 0 -> "You made time for $practice and took %,d steps. What stayed with you?".format(steps)
            StepKind.LEARN in done && StepKind.CARE in done -> "You paused to reflect and checked in with yourself. What did you notice?"
            StepKind.FAITH in done -> "You made time for $practice. Carry that quiet moment into the rest of your day."
            StepKind.LEARN in done -> "You took time to reflect. What’s one idea you want to keep?"
            StepKind.CARE in done -> "You checked in with yourself. Let how you feel guide what comes next."
            steps > 0 -> "You’ve taken %,d steps today. Where did they take you?".format(steps)
            else -> "What would feel good to make time for today? Pick any activity below."
        }
    }

    fun steps(i: StepsInput): List<Step> = listOf(faithStep(i), learnStep(i), moveStep(i), careStep(i))

    internal fun faithStep(i: StepsInput): Step {
        val f = i.faith
        val sub = when {
            i.prayedToday && i.prayerStreak >= 2 -> "${if (f) "Prayer" else "Practice"} logged · ${i.prayerStreak} days in a row"
            i.prayedToday -> if (f) "Prayer logged" else "Practice logged"
            i.usualPrayMinute != null -> "You usually ${if (f) "pray" else "practice"} around ${RhythmsLogic.clock(i.usualPrayMinute)}"
            else -> if (f) "Start with a short prayer" else "Start with a morning intention"
        }
        return Step(StepKind.FAITH, if (f) "🙏" else "🌅", if (f) "Pray" else "Practice", sub, i.prayedToday, "faith")
    }

    /** The reading habit they actually keep: devotional, then Bible, then journal (devotional when none is a habit yet). */
    internal fun learnStep(i: StepsInput): Step {
        fun ofDays(n: Int) = "$n of the last 14 days"
        if (!i.faith) {
            return Step(StepKind.LEARN, "📓", "Journal",
                if (i.journaledToday) "Written today · ${ofDays(i.journalDays)}" else "A minute with today's prompt", i.journaledToday, "journal")
        }
        val habit = 3
        return when {
            i.devotionalDays < habit && i.bibleDays >= habit -> {
                val (book, ch) = i.bibleLast.split('|').let { (it.getOrNull(0).orEmpty()) to (it.getOrNull(1)?.toIntOrNull()) }
                val sub = when {
                    i.bibleReadToday -> "Read today · ${ofDays(i.bibleDays)}"
                    book.isNotBlank() && ch != null -> "Continue $book $ch"
                    else -> "Pick up where you left off"
                }
                val route = if (book.isNotBlank() && ch != null)
                    "bible?book=${java.net.URLEncoder.encode(book, "UTF-8").replace("+", "%20")}&ch=$ch" else "bible"
                Step(StepKind.LEARN, "📖", "Bible reading", sub, i.bibleReadToday, route)
            }
            i.devotionalDays < habit && i.journalDays >= habit ->
                Step(StepKind.LEARN, "📓", "Journal", if (i.journaledToday) "Written today · ${ofDays(i.journalDays)}" else "A few lines about today", i.journaledToday, "journal")
            else -> {
                val day = if (i.devotionalReadToday) (i.devotionalDay - 1).coerceAtLeast(1) else i.devotionalDay
                val sub = if (i.devotionalReadToday && i.devotionalDays >= 2) "Day $day read · ${ofDays(i.devotionalDays)}" else "Day $day of your plan"
                Step(StepKind.LEARN, "📖", "Devotional", sub, i.devotionalReadToday, "devotional")
            }
        }
    }

    internal fun moveStep(i: StepsInput): Step {
        i.programDay?.let { (id, day, done) ->
            return Step(StepKind.MOVE, "💪", "Workout", if (done) "Day $day done · day ${day + 1} is next" else "Day $day of your program", done, "program/$id")
        }
        val fmt = { n: Int -> "%,d".format(Locale.US, n) }
        val restDay = i.sabbath || i.bodyRest || (i.pacingMode && i.stepTarget == 0)
        val done = i.steps >= i.stepTarget
        val toGo = (i.stepTarget - i.steps).coerceAtLeast(0)
        val sub = when {
            i.sabbath -> if (i.faith) "Sabbath rest: no step goal today" else "Rest day: no step goal today"
            i.bodyRest -> "A rest day for your body: your streak is safe"
            restDay -> "Pacing rest day: your streak is safe"
            done && i.walkStreak >= 2 -> "Goal met · ${i.walkStreak} days in a row"
            done && i.stepsYesterday != null && i.steps - i.stepsYesterday >= 500 -> "Goal met · ${fmt(i.steps - i.stepsYesterday)} more than yesterday"
            done -> "Goal met · ${fmt(i.steps)} steps"
            i.pacingMode -> "${fmt(toGo)} to go · your pacing budget"
            i.stepTarget < i.stepGoal -> "${fmt(toGo)} to go · " + when {
                i.shortNight -> "a gentler goal after a short night"
                i.lowEnergy -> "a gentler goal for a low-energy day"
                i.periodDay -> "a gentler goal for period days"
                else -> "a gentler goal today"
            }
            else -> "${fmt(toGo)} to go of ${fmt(i.stepTarget)}"
        }
        val emoji = if (i.sabbath) "🕊️" else if (restDay) "🛋️" else "👣"
        return Step(StepKind.MOVE, emoji, "Walk", sub, done, "walk")
    }

    internal fun careStep(i: StepsInput): Step {
        val emoji = if (i.male) "⚡" else "🌸"
        if (i.wellnessDone) {
            val now = i.checkIn; val before = i.yesterdayCheckIn
            val sub = when {
                now != null && before != null && now.mood > before.mood -> "Logged · mood up from yesterday"
                now != null && before != null && now.mood == before.mood -> "Logged · same mood as yesterday"
                now != null && before != null -> "Logged · mood lower than yesterday"
                else -> "Logged — see your trends"
            }
            return Step(StepKind.CARE, emoji, "Check in", sub, true, "trends")
        }
        if (!i.male && i.periodDay) return Step(StepKind.CARE, emoji, "Check in", "Log today's flow and how you feel", false, "cycle")
        return Step(StepKind.CARE, emoji, "Check in", "10 seconds: mood, energy, peace", false, "checkin")
    }

    /** How many of the last [n] days (ending today) are in [dates]. */
    fun daysIn(dates: Set<String>, today: String, n: Int = 14): Int = (0 until n).count { shiftDate(today, -it) in dates }

    /** The dates each learned key was used on (from Rhythms events), for the learn row. */
    fun usedDays(events: List<RhythmsLogic.Event>, keys: Set<String>, zone: ZoneId = ZoneId.systemDefault()): Set<String> =
        events.filter { it.key in keys }.map { Instant.ofEpochMilli(it.ms).atZone(zone).toLocalDate().toString() }.toSet()

    /** The dates each of [keys] was used on (from Rhythms events), one set per key. */
    fun openDays(events: List<RhythmsLogic.Event>, keys: Set<String>, zone: ZoneId = ZoneId.systemDefault()): Map<String, Set<String>> =
        events.filter { it.key in keys }.groupBy({ it.key }, { Instant.ofEpochMilli(it.ms).atZone(zone).toLocalDate().toString() })
            .mapValues { it.value.toSet() }

    /** A workout program the person is following today: (id, day, done today), or null. */
    fun programDay(programDone: Set<String>, programDates: Set<String>, today: String): Triple<String, Int, Boolean>? {
        val active = Programs.ALL.firstOrNull { p -> Programs.doneDays(p, programDone) in 1 until p.dayCount } ?: return null
        val doneToday = today in programDates
        // Only while they are actually following it: a session today or yesterday.
        if (!doneToday && shiftDate(today, -1) !in programDates) return null
        val next = Programs.nextDay(active, programDone)
        val day = if (doneToday) (next - 1).coerceAtLeast(1) else next
        if (!doneToday && active.isRest(day)) return null
        return Triple(active.id, day, doneToday)
    }

    // ── 4. Today's verse, chosen for the day ─────────────────────────────────

    enum class Need(val faithReason: String, val reason: String) {
        COMFORT("For a heavy heart", "For a heavy day"),
        REST("For a tired day", "For a tired day"),
        STRENGTH("For strength in weakness", "For a hard body day"),
        GENTLE("For gentle days", "For gentle days"),
        WORSHIP("For your Sabbath", "For your rest day"),
        JOY("For a grateful heart", "For a good streak"),
    }

    /** What today needs, first match wins; null is the normal rotation (no reason line). */
    fun verseNeed(
        heavy: Boolean, shortNight: Boolean, takeItEasy: Boolean, flareOrPain: Boolean,
        periodDay: Boolean, sabbath: Boolean, winYesterday: Boolean,
    ): Need? = when {
        heavy -> Need.COMFORT
        shortNight || takeItEasy -> Need.REST
        flareOrPain -> Need.STRENGTH
        periodDay -> Need.GENTLE
        sabbath -> Need.WORSHIP
        winYesterday -> Need.JOY
        else -> null
    }

    /** The verse for [need] on [epochDay] (the same one all day). */
    fun verseFor(need: Need, epochDay: Long): DailyVerse {
        val list = TAGGED_VERSES.getValue(need)
        return list[Math.floorMod(epochDay, list.size.toLong()).toInt()]
    }

    /** A tagged verse by its reference, for a verse already chosen earlier today. */
    fun verseByRef(ref: String): DailyVerse? = TAGGED_VERSES.values.flatten().firstOrNull { it.reference == ref }

    /** Non-faith: the reflection of the day, from the pool that fits the need (null: the normal rotation). */
    fun reflectionFor(need: Need?, epochDay: Long): Reflection? {
        val zone = when (need) {
            null -> return null
            Need.COMFORT, Need.STRENGTH -> EnergyZone.LOW
            Need.REST, Need.GENTLE, Need.WORSHIP -> EnergyZone.RECOVER
            Need.JOY -> EnergyZone.HIGH
        }
        val pool = WELLNESS_REFLECTIONS[zone].orEmpty()
        if (pool.isEmpty()) return null
        return pool[Math.floorMod(epochDay, pool.size.toLong()).toInt()]
    }

    /** King James Version (public domain), about eight for each need. */
    val TAGGED_VERSES: Map<Need, List<DailyVerse>> = mapOf(
        Need.COMFORT to listOf(
            DailyVerse("The Lord is nigh unto them that are of a broken heart; and saveth such as be of a contrite spirit.", "Psalm 34:18"),
            DailyVerse("Blessed are they that mourn: for they shall be comforted.", "Matthew 5:4"),
            DailyVerse("He healeth the broken in heart, and bindeth up their wounds.", "Psalm 147:3"),
            DailyVerse("Fear thou not; for I am with thee: be not dismayed; for I am thy God: I will strengthen thee; yea, I will help thee; yea, I will uphold thee with the right hand of my righteousness.", "Isaiah 41:10"),
            DailyVerse("Casting all your care upon him; for he careth for you.", "1 Peter 5:7"),
            DailyVerse("For his anger endureth but a moment; in his favour is life: weeping may endure for a night, but joy cometh in the morning.", "Psalm 30:5"),
            DailyVerse("God is our refuge and strength, a very present help in trouble.", "Psalm 46:1"),
            DailyVerse("And the Lord, he it is that doth go before thee; he will be with thee, he will not fail thee, neither forsake thee: fear not, neither be dismayed.", "Deuteronomy 31:8"),
        ),
        Need.REST to listOf(
            DailyVerse("Come unto me, all ye that labour and are heavy laden, and I will give you rest.", "Matthew 11:28"),
            DailyVerse("I will both lay me down in peace, and sleep: for thou, Lord, only makest me dwell in safety.", "Psalm 4:8"),
            DailyVerse("It is vain for you to rise up early, to sit up late, to eat the bread of sorrows: for so he giveth his beloved sleep.", "Psalm 127:2"),
            DailyVerse("He maketh me to lie down in green pastures: he leadeth me beside the still waters.", "Psalm 23:2"),
            DailyVerse("And he said, My presence shall go with thee, and I will give thee rest.", "Exodus 33:14"),
            DailyVerse("When thou liest down, thou shalt not be afraid: yea, thou shalt lie down, and thy sleep shall be sweet.", "Proverbs 3:24"),
            DailyVerse("Return unto thy rest, O my soul; for the Lord hath dealt bountifully with thee.", "Psalm 116:7"),
            DailyVerse("And he said unto them, Come ye yourselves apart into a desert place, and rest a while: for there were many coming and going, and they had no leisure so much as to eat.", "Mark 6:31"),
        ),
        Need.STRENGTH to listOf(
            DailyVerse("And he said unto me, My grace is sufficient for thee: for my strength is made perfect in weakness. Most gladly therefore will I rather glory in my infirmities, that the power of Christ may rest upon me.", "2 Corinthians 12:9"),
            DailyVerse("He giveth power to the faint; and to them that have no might he increaseth strength.", "Isaiah 40:29"),
            DailyVerse("I can do all things through Christ which strengtheneth me.", "Philippians 4:13"),
            DailyVerse("My flesh and my heart faileth: but God is the strength of my heart, and my portion for ever.", "Psalm 73:26"),
            DailyVerse("The Lord is my strength and my shield; my heart trusted in him, and I am helped: therefore my heart greatly rejoiceth; and with my song will I praise him.", "Psalm 28:7"),
            DailyVerse("But they that wait upon the Lord shall renew their strength; they shall mount up with wings as eagles; they shall run, and not be weary; and they shall walk, and not faint.", "Isaiah 40:31"),
            DailyVerse("For which cause we faint not; but though our outward man perish, yet the inward man is renewed day by day.", "2 Corinthians 4:16"),
            DailyVerse("Behold, God is my salvation; I will trust, and not be afraid: for the Lord JEHOVAH is my strength and my song; he also is become my salvation.", "Isaiah 12:2"),
        ),
        Need.GENTLE to listOf(
            DailyVerse("He shall feed his flock like a shepherd: he shall gather the lambs with his arm, and carry them in his bosom, and shall gently lead those that are with young.", "Isaiah 40:11"),
            DailyVerse("Take my yoke upon you, and learn of me; for I am meek and lowly in heart: and ye shall find rest unto your souls.", "Matthew 11:29"),
            DailyVerse("Like as a father pitieth his children, so the Lord pitieth them that fear him. For he knoweth our frame; he remembereth that we are dust.", "Psalm 103:13-14"),
            DailyVerse("I will praise thee; for I am fearfully and wonderfully made: marvellous are thy works; and that my soul knoweth right well.", "Psalm 139:14"),
            DailyVerse("A bruised reed shall he not break, and the smoking flax shall he not quench: he shall bring forth judgment unto truth.", "Isaiah 42:3"),
            DailyVerse("It is of the Lord's mercies that we are not consumed, because his compassions fail not. They are new every morning: great is thy faithfulness.", "Lamentations 3:22-23"),
            DailyVerse("The Lord thy God in the midst of thee is mighty; he will save, he will rejoice over thee with joy; he will rest in his love, he will joy over thee with singing.", "Zephaniah 3:17"),
            DailyVerse("Thou hast also given me the shield of thy salvation: and thy right hand hath holden me up, and thy gentleness hath made me great.", "Psalm 18:35"),
        ),
        Need.WORSHIP to listOf(
            DailyVerse("O come, let us worship and bow down: let us kneel before the Lord our maker.", "Psalm 95:6"),
            DailyVerse("Remember the sabbath day, to keep it holy.", "Exodus 20:8"),
            DailyVerse("Serve the Lord with gladness: come before his presence with singing.", "Psalm 100:2"),
            DailyVerse("Let every thing that hath breath praise the Lord. Praise ye the Lord.", "Psalm 150:6"),
            DailyVerse("I was glad when they said unto me, Let us go into the house of the Lord.", "Psalm 122:1"),
            DailyVerse("There remaineth therefore a rest to the people of God.", "Hebrews 4:9"),
            DailyVerse("God is a Spirit: and they that worship him must worship him in spirit and in truth.", "John 4:24"),
            DailyVerse("And God blessed the seventh day, and sanctified it: because that in it he had rested from all his work which God created and made.", "Genesis 2:3"),
        ),
        Need.JOY to listOf(
            DailyVerse("This is the day which the Lord hath made; we will rejoice and be glad in it.", "Psalm 118:24"),
            DailyVerse("In every thing give thanks: for this is the will of God in Christ Jesus concerning you.", "1 Thessalonians 5:18"),
            DailyVerse("Enter into his gates with thanksgiving, and into his courts with praise: be thankful unto him, and bless his name.", "Psalm 100:4"),
            DailyVerse("O give thanks unto the Lord, for he is good: for his mercy endureth for ever.", "Psalm 107:1"),
            DailyVerse("Rejoice in the Lord alway: and again I say, Rejoice.", "Philippians 4:4"),
            DailyVerse("Every good gift and every perfect gift is from above, and cometh down from the Father of lights, with whom is no variableness, neither shadow of turning.", "James 1:17"),
            DailyVerse("Thou wilt shew me the path of life: in thy presence is fulness of joy; at thy right hand there are pleasures for evermore.", "Psalm 16:11"),
            DailyVerse("The Lord hath done great things for us; whereof we are glad.", "Psalm 126:3"),
        ),
    )

    // ── 5. "This week" shows the week ────────────────────────────────────────

    /** The last 7 days (ending today) against the 7 before, in one line; only the parts with data. */
    fun weekLine(faith: Boolean, prayedDays: Set<String>, stepHistory: Map<String, Int>, today: String): String {
        val week = (6 downTo 0).map { shiftDate(today, -it) }
        val before = (13 downTo 7).map { shiftDate(today, -it) }
        val parts = ArrayList<String>()
        val prayed = week.count { it in prayedDays }
        if (prayed > 0) parts += "${if (faith) "Prayed" else "Practice on"} $prayed of 7 days"
        val steps = week.sumOf { stepHistory[it] ?: 0 }
        val prev = before.sumOf { stepHistory[it] ?: 0 }
        if (steps > 0) {
            var s = "${"%,d".format(Locale.US, (steps / 100.0).roundToInt() * 100)} steps"
            if (prev > 0) {
                val pct = ((steps - prev) * 100.0 / prev).roundToInt()
                if (abs(pct) >= 5) s += ", ${if (pct > 0) "up" else "down"} ${abs(pct)}%"
            }
            parts += s
            val stepDays = week.filter { (stepHistory[it] ?: 0) > 0 }
            if (stepDays.size >= 3) {
                val best = stepDays.maxBy { stepHistory[it] ?: 0 }
                runCatching { LocalDate.parse(best).dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US) }.getOrNull()?.let { parts += "best day $it" }
            }
        }
        return if (parts.isEmpty()) "Your first week is filling in" else parts.joinToString(" · ")
    }
}

/**
 * What Living Home keeps on this phone: the feelings tapped (28 days), today's verse (so it stays the same all day),
 * and the days Home saw a Perfect Day (for "Perfect Day yesterday").
 */
object LivingHomeStore {
    private const val PREFS = "living_home"
    private const val KEEP_MS = 28 * 86_400_000L

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    fun feelingTaps(ctx: Context): List<LivingHome.FeelingTap> = prefs(ctx).getString("feel", null).orEmpty().lineSequence().mapNotNull { line ->
        val i = line.indexOf('|'); if (i <= 0) null else line.substring(0, i).toLongOrNull()?.let { LivingHome.FeelingTap(it, line.substring(i + 1)) }
    }.toList()

    fun recordFeeling(ctx: Context, label: String, now: Long = System.currentTimeMillis()) {
        val kept = feelingTaps(ctx).filter { now - it.atMs in 0..KEEP_MS } + LivingHome.FeelingTap(now, label)
        prefs(ctx).edit().putString("feel", kept.takeLast(500).joinToString("\n") { "${it.atMs}|${it.label}" }).apply()
    }

    /** Today's chosen verse reference and need ("" need = the normal rotation), or null when none chosen yet today. */
    fun verseToday(ctx: Context, today: String): Pair<String, String>? {
        val raw = prefs(ctx).getString("verse", null) ?: return null
        val p = raw.split('|')
        return if (p.size == 3 && p[0] == today) p[2] to p[1] else null
    }

    fun keepVerse(ctx: Context, today: String, need: LivingHome.Need?, reference: String) {
        prefs(ctx).edit().putString("verse", "$today|${need?.name.orEmpty()}|$reference").apply()
    }

    fun notePerfectDay(ctx: Context, today: String) {
        val p = prefs(ctx)
        val days = p.getString("perfect", null).orEmpty().split(',').filter { it.isNotBlank() }.toMutableSet()
        if (today in days) return
        days += today
        p.edit().putString("perfect", days.sorted().takeLast(14).joinToString(",")).apply()
    }

    fun perfectDays(ctx: Context): Set<String> = prefs(ctx).getString("perfect", null).orEmpty().split(',').filter { it.isNotBlank() }.toSet()
}
