package com.holysteps.app.data

/**
 * The teen Home's layout as plain data (the owner's design of Dec 10 2026): the day's verse or reset line, the Today
 * card's words, the streak line, the four tiles of the 2×2 grid and the "More for you" chips. Pure, so it is unit-tested
 * (TeenHomeTest). Every place a teen could open from the old Home is still here: what isn't in the grid is a chip.
 */
object TeenHome {

    /** A Home tile or chip: where it opens. Titles and lines are in [title] and [subtitle]. */
    enum class Tile(val route: String) {
        CYCLE("teen_cycle"),
        BODY("teen_body"),
        SLEEP("teen_pack/${TeenContent.Packs.SLEEP}"),
        SERMONS("teen_pack/${TeenContent.Packs.SERMONS}"),
        WALK("teen_walk_pray"),
        PHONE_FAST("teen_phone_fast"),
        SEASONS("teen_seasons"),
        EXAM("teen_pack/${TeenContent.Packs.EXAM}"),
    }

    fun title(t: Tile, faith: Boolean): String = when (t) {
        Tile.CYCLE -> "My Cycle"
        Tile.BODY -> "Teen Body & Mind"
        Tile.SLEEP -> "Teen Sleep"
        Tile.SERMONS -> "Teen Sermons"
        Tile.WALK -> if (faith) "Walk & Pray" else "Walk challenge"
        Tile.PHONE_FAST -> "Phone Fast"
        Tile.SEASONS -> "Seasons"
        Tile.EXAM -> "Exam Week Calm"
    }

    /** [guides]: the teen health guides are shown (see [grid]). */
    fun subtitle(t: Tile, guides: Boolean = true): String = when (t) {
        Tile.CYCLE -> "Log period & mood • On-device"
        Tile.BODY -> if (guides) "Puberty, stress, sleep & friends" else "Exam calm & who to talk to"
        Tile.SLEEP -> "Wind down for 8–10 hours"
        Tile.SERMONS -> "Identity, anxiety & purpose"
        Tile.WALK -> "14 days, 15–30 minutes"
        Tile.PHONE_FAST -> "A break from scrolling"
        Tile.SEASONS -> "Back to school, finals, game day, tryouts."
        Tile.EXAM -> "Breathing, sleep and study breaks."
    }

    /**
     * The 2×2 grid, in reading order: My Cycle (girls), Teen Body & Mind, Teen Sleep, Teen Sermons (Faith on). A slot
     * that doesn't apply is filled in place, first with Walk & Pray (Walk challenge with Faith off), then Phone Fast,
     * then Exam Week Calm, so the grid is always full. Teen Sleep is a health guide: it is a tile only once the
     * clinician sign-off is recorded ([guides], [TeenMode.healthGuidesSignedOff]).
     */
    fun grid(female: Boolean, faith: Boolean, guides: Boolean = true): List<Tile> {
        val fill = ArrayDeque(listOf(Tile.WALK, Tile.PHONE_FAST, Tile.EXAM))
        return listOf(Tile.CYCLE.takeIf { female }, Tile.BODY, Tile.SLEEP.takeIf { guides }, Tile.SERMONS.takeIf { faith })
            .map { it ?: fill.removeFirst() }
    }

    /** "More for you": Walk & Pray and Phone Fast when the grid doesn't have them, then Seasons and Exam Week Calm. */
    fun more(grid: List<Tile>): List<Tile> = listOf(Tile.WALK, Tile.PHONE_FAST, Tile.SEASONS, Tile.EXAM).filter { it !in grid }

    /** The info row's gold part: "1 day showing up", "0 days showing up", "12 days showing up". */
    /** Teen Mode's count (CT PA 25-113, contract 9a(5)): days this month, never "in a row", never reset on a missed day. */
    fun streakText(days: Int): String = "Days you showed up this month: ${days.coerceAtLeast(0)}"

    /** The share line a teen sends themselves (no milestone pop-up). */
    fun monthShareText(days: Int, faith: Boolean): String =
        if (faith) "I spent time with God $days days this month. holysteps.org/get" else "I showed up $days days this month with HolySteps. holysteps.org/get"

    const val SHOW_COUNT = "Show my monthly count"

    const val GRACE_LINE = "Grace days active"

    fun todayTitle(faith: Boolean): String = if (faith) "Today: Grace for Teens" else "Today: A short reset"
    const val TODAY_LINE = "3–5 minutes. Then you're done for today."
    const val DONE_TITLE = "You're done for today"
    const val DONE_LINE = "That's today's. Come back tomorrow, or rest. Either way is fine."
    const val START = "Start • 3–5 min"

    /** The day's teen verse (KJV), one a day through [ScriptureWidget.TEEN_VERSES]. */
    fun verseOfDay(epochDay: Long): WidgetWord =
        ScriptureWidget.TEEN_VERSES[Math.floorMod(epochDay, ScriptureWidget.TEEN_VERSES.size.toLong()).toInt()]

    /** With Faith off, the hero card shows one short reset line a day instead of Scripture (no time-of-day words). */
    val RESETS = listOf(
        "Progress, not perfection.",
        "A steady day beats a perfect day.",
        "Unclench your jaw, drop your shoulders, and breathe.",
        "You've already done more today than you think.",
        "Pause before you react. The space between is where calm lives.",
        "Be kind to the first person you meet today, including yourself.",
        "Notice one thing that's going well right now.",
        "Keep going. Steady steps add up.",
        "Drink some water. Tired is often thirsty.",
        "You don't have to feel ready to begin. Beginning is what makes you ready.",
        "Let your shoulders fall and your breathing slow.",
        "If it can't be fixed today, set it down until tomorrow.",
    )
    const val RESET_LABEL = "A thought for today"

    fun resetOfDay(epochDay: Long): String = RESETS[Math.floorMod(epochDay, RESETS.size.toLong()).toInt()]

    /** Where a single-verse reference is in the Bible, as the highlights store keys it: "Psalm 139:14" → Psalms 139:14. */
    data class Place(val book: String, val ch: Int, val v: Int)

    fun place(reference: String): Place? {
        val m = Regex("""^((?:[1-3] )?[A-Za-z][A-Za-z ]*?) (\d{1,3}):(\d{1,3})$""").matchEntire(reference.trim()) ?: return null
        val book = m.groupValues[1].let { if (it == "Psalm") "Psalms" else it }
        return Place(book, m.groupValues[2].toInt(), m.groupValues[3].toInt())
    }
}
