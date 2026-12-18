package com.holysteps.app.data

/**
 * The words of the Today card, by the fixed ids [TodayPlan.buildToday] gives. English here; every line has its Spanish,
 * German and Italian in the language packs (TodayContentTest checks all of them are there).
 *
 * Care tips are general wellness ideas, never medical advice: no condition is named, nothing is promised, and there are
 * no phone numbers. The tips and the thoughts carry no faith wording, so the same lines serve Wellness mode. A teen's
 * cycle tips are a list of their own and never speak about fertility.
 */
object TodayContent {
    const val TITLE = "Today"
    const val WORD = "Word"
    const val THOUGHT = "Thought"
    const val WALK = "Walk"
    const val CARE = "Care"
    const val DAY_COMPLETE = "Day complete"
    const val VERSE_LINE = "Today's verse"
    const val LISTEN = "Listen"
    const val SUNDAY_SAMPLE = "Sunday sample"
    const val ADAPTIVE_LINE = "Set from your last 7 days"
    const val SEE_PLANS = "See plans"
    const val TODAYS_WALK = "Today's walk"
    const val EASY_PACE = "Easy pace"
    const val STEADY_PACE = "Steady pace"
    const val FEWER_MINUTES = "Fewer minutes"
    const val MORE_MINUTES = "More minutes"
    /** Always shown under the Care step (spec, change 4). */
    const val CARE_NOTE = "General wellness tips, not medical advice. Check with a doctor about health concerns."
    const val MARK_DONE = "Mark done"
    const val DONE = "Done"

    /** "Word" with Faith on, "Thought" in Wellness mode (where the card has no faith wording at all). */
    fun wordLabel(faith: Boolean): String = if (faith) WORD else THOUGHT

    /** "1 day in a row", "5 days in a row". */
    fun streakLine(days: Int): String = if (days == 1) "1 day in a row" else "$days days in a row"

    /** "2 of 3 done". */
    fun progressLine(done: Int): String = "$done of 3 done"

    /** "Suggested: 20 min": the walk is a suggestion the person can change, never a score. */
    fun suggestedLine(minutes: Int): String = "Suggested: $minutes min"

    /** "Your choice: 25 min", once the person has changed today's minutes. */
    fun chosenLine(minutes: Int): String = "Your choice: $minutes min"

    /** The walk's line: the suggestion, or the person's own minutes ([chosen] > 0). */
    fun walkLine(suggested: Int, chosen: Int = 0): String = if (chosen > 0 && chosen != suggested) chosenLine(chosen) else suggestedLine(suggested)

    /** "Easy pace" or "Steady pace". Why a day is easy is never shown. */
    fun paceLine(pace: String): String = if (pace == "easy") EASY_PACE else STEADY_PACE

    /** The line under "Word" for a reading in progress ([kind] "plan" or "devotional"). */
    fun readingLine(kind: String, day: Int): String =
        if (kind == "devotional") "Day $day of your devotional" else "Day $day of your reading plan"

    private val GENERAL = listOf(
        "Drink a glass of water before your next coffee or tea.",
        "Step outside for two minutes of daylight this morning.",
        "Roll your shoulders back and take five slow breaths.",
        "Add one fruit or vegetable to your next meal.",
        "Stand up and stretch for a minute every hour you sit.",
        "Put your phone down for the first ten minutes of a meal.",
        "Pick a time to wind down tonight and set it now.",
        "Send a short, kind message to someone you care about.",
        "Take the stairs once today if they are an option for you.",
        "Write down one thing that went well today.",
        "Loosen your jaw, drop your shoulders and unclench your hands.",
        "Eat one meal today slowly, without a screen.",
        "Tidy one small spot: a desk, a bag or a shelf.",
        "Spend five quiet minutes with no screen before bed.",
    )

    private val SLEEP = listOf(
        "Short night? Keep today gentle and give yourself an early night.",
        "After a short night, get some daylight early and skip caffeine late in the day.",
        "Tired today? Take a short walk and wind down early tonight.",
    )

    private val CYCLE = mapOf(
        "menstrual" to listOf(
            "Period days: go easy, keep warm and drink water through the day.",
            "Rest counts today. A slow walk or a light stretch is plenty.",
            "Keep meals simple and regular today, and give yourself an early night.",
        ),
        "follicular" to listOf(
            "A good week to try something a little new.",
            "Feeling brighter? Plan this week's walks while the energy is here.",
            "A good week to build a routine: the same walk time, three days running.",
        ),
        "ovulation" to listOf(
            "Mid-cycle: enjoy a longer walk today if it feels good.",
            "Drink water through the day, and move in a way you enjoy.",
            "A good day to connect: walk with a friend or call someone.",
        ),
        "luteal" to listOf(
            "The days before a period can feel heavier. Keep plans light and be kind to yourself.",
            "Regular meals and an easy walk are a good fit for these days.",
            "Wind down a little earlier tonight. Rest is part of the plan.",
        ),
    )

    private val TEEN_CYCLE = mapOf(
        "menstrual" to listOf(
            "Period days: take it easy, keep warm and drink water. If they are hard, tell a trusted adult.",
            "A slow walk or a light stretch is enough today.",
            "Keep what you use for your period in your bag, and get an early night.",
        ),
        "follicular" to listOf(
            "A good week for sport or a longer walk. Questions about your cycle? Ask a trusted adult.",
            "Feeling good? Try something new this week, or walk with a friend.",
            "A good week for a simple routine: water, a walk and a regular bedtime.",
        ),
        "ovulation" to listOf(
            "Mid-cycle: move in a way you enjoy. A trusted adult is a good person to ask about changes.",
            "Drink water through the day and eat regular meals.",
            "A good day to get outside with a friend.",
        ),
        "luteal" to listOf(
            "The days before a period can feel heavier. That is common. Go gently.",
            "Feeling low or tired before a period? Talk to a trusted adult and rest a bit more.",
            "Wind down early tonight: screens off, lights low.",
        ),
    )

    private val THOUGHTS = listOf(
        "Small steps, taken daily, go a long way.",
        "You don't have to do it all today. Just the next thing.",
        "A short walk can change the shape of a whole day.",
        "Rest is not time lost. It is part of the work.",
        "Begin where you are, with what you have.",
        "Progress is quiet. Notice it anyway.",
        "One slow breath is a good place to start.",
        "Be as patient with yourself as you are with a friend.",
        "What you do most days matters more than what you do some days.",
        "Slow is still forward.",
        "Today is a fresh page. Write one good line.",
        "You can start again at any hour.",
        "Give your attention to one thing at a time.",
        "A calm morning is built the night before.",
        "Kind words cost little and carry far.",
        "Look up from the screen. The day is bigger than it.",
        "Done gently is still done.",
        "Energy follows movement. Take the first step.",
        "You are allowed to go at your own pace.",
        "Notice one good thing before the day ends.",
        "A habit is a promise kept in small pieces.",
        "The best plan is the one you will keep.",
        "Make room for quiet today, even five minutes.",
        "Strong days are built on ordinary ones.",
        "Ask for help early. It is a strength.",
        "Let today be enough.",
        "Fresh air is a good reset.",
        "Finish one small thing and let that be a win.",
        "Your body carries you every day. Thank it with a walk.",
        "A restful night is a gift to tomorrow.",
    )

    private val UPSELL = mapOf(
        "walk-adapts" to "Fitness sets your walk from your own week.",
        "word-audio" to "With Faith, listen to each day's passage right here.",
        "care-matches" to "Women's Wellness adds phase-matched care.",
        "all-three" to "Complete fits all three steps to you.",
    )

    /** The tip for [tipId] ("general-3", "sleep-1", "cycle-luteal-2", "teen-cycle-menstrual-0"); a general tip for an id it doesn't know. */
    fun tip(tipId: String): String {
        val n = tipId.substringAfterLast('-').toIntOrNull() ?: 0
        val found = when {
            tipId.startsWith("general-") -> GENERAL.getOrNull(n)
            tipId.startsWith("sleep-") -> SLEEP.getOrNull(n)
            tipId.startsWith("teen-cycle-") -> TEEN_CYCLE[tipId.removePrefix("teen-cycle-").substringBeforeLast('-')]?.getOrNull(n)
            tipId.startsWith("cycle-") -> CYCLE[tipId.removePrefix("cycle-").substringBeforeLast('-')]?.getOrNull(n)
            else -> null
        }
        return found ?: GENERAL[Math.floorMod(n, GENERAL.size)]
    }

    /** The thought for "thought-<n>" (Wellness mode). */
    fun thought(refId: String): String =
        THOUGHTS[Math.floorMod(refId.substringAfterLast('-').toIntOrNull() ?: 0, THOUGHTS.size)]

    /** The line after a free week has ended, or null for an id it doesn't know. No price and no link: the tap opens the plans. */
    fun upsellLine(lineId: String): String? = UPSELL[lineId]

    /** Every fixed line of the card, for the language-pack check. */
    fun allLines(): List<String> = listOf(TITLE, WORD, THOUGHT, WALK, CARE, DAY_COMPLETE, VERSE_LINE, LISTEN, SUNDAY_SAMPLE, ADAPTIVE_LINE,
        SEE_PLANS, TODAYS_WALK, MARK_DONE, DONE, "1 day in a row", EASY_PACE, STEADY_PACE, FEWER_MINUTES, MORE_MINUTES, CARE_NOTE) +
        GENERAL + SLEEP + CYCLE.values.flatten() + TEEN_CYCLE.values.flatten() + THOUGHTS + UPSELL.values

    /** The lines with a number in them, as the language packs hold them. */
    val TEMPLATES: List<String> = listOf("{0} days in a row", "{0} of 3 done", "Suggested: {0} min", "Your choice: {0} min",
        "Day {0} of your devotional", "Day {0} of your reading plan")
}
