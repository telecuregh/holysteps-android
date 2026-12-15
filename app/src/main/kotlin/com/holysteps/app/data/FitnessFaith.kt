package com.holysteps.app.data

import androidx.compose.runtime.compositionLocalOf
import androidx.datastore.preferences.core.Preferences

/**
 * How much faith shows up in the Fitness and Walk part of the app, separate from the whole-app [ContentMode].
 * Someone in Faith mode keeps the Faith tab exactly as it is and picks how their walks and workouts feel:
 *
 *  - [FULL]  the way HolySteps has always been: prayer walks, scripture cues, faith challenges and verses.
 *  - [LIGHT] plain fitness while moving; a verse only at the finish of a walk or workout. No faith challenge promotion.
 *  - [OFF]   "Fitness only": neutral twins everywhere in Fitness (a kind-wish walk for the prayer walk, encouragement
 *            for a verse). Nothing goes silent: every faith cue is swapped, not dropped.
 *
 * Wellness mode already has no faith anywhere, so there the effective level is always [OFF] ([effectiveFitnessFaith]).
 * Never paywalled. Church step cups the person joined stay; they are just not promoted when Off.
 */
enum class FitnessFaith(val label: String, val blurb: String) {
    FULL("Full", "Prayer walks, scripture cues and faith challenges in your walks and workouts."),
    LIGHT("Light", "Plain fitness while you move, with a verse at the finish."),
    OFF("Fitness only", "Walks and workouts with no faith content. Your Faith tab stays the same. Turn it back on anytime.");

    /** The label on screen: "Full"/"Light" have keys of their own (mode.full, mode.light) apart from the pad fill and daylight. */
    val shown: String get() = when (this) { FULL -> com.holysteps.app.i18n.trKey("mode.full", label); LIGHT -> com.holysteps.app.i18n.trKey("mode.light", label); OFF -> label }

    companion object {
        fun fromName(name: String?): FitnessFaith = entries.firstOrNull { it.name == name } ?: FULL
    }
}

/** The level that actually applies: Wellness mode means no faith in Fitness, whatever the setting says. */
fun effectiveFitnessFaith(mode: ContentMode, setting: FitnessFaith): FitnessFaith =
    if (mode.isFaith) setting else FitnessFaith.OFF

/** The effective Faith in Fitness level for this person. */
fun AppState.fitnessFaith(): FitnessFaith = effectiveFitnessFaith(user.contentMode, user.fitnessFaith)

/**
 * True when faith wording may appear anywhere in Fitness: the finish of a walk or workout, the walk summary and the
 * walk share card's line (Full or Light). False means use the neutral twin. Shared with the walk share sheet.
 */
fun fitnessFaithOn(state: AppState): Boolean = state.fitnessFaith() != FitnessFaith.OFF

/**
 * True only at Full: faith content during a walk or workout (prayer walk prompts, scripture cues, faith coach lines),
 * on the Fitness tab's cards and tools, in fitness notifications, and faith challenges in lists.
 */
fun fitnessFaithFull(state: AppState): Boolean = state.fitnessFaith() == FitnessFaith.FULL

/** The same two checks for code that only has the stored preferences (the walk recorder, notifications). */
fun Preferences.fitnessFaith(): FitnessFaith =
    effectiveFitnessFaith(contentMode(), FitnessFaith.fromName(this[PrefKeys.FITNESS_FAITH]))

/** Read by Fitness screens; provided once at the app root next to [LocalContentMode]. */
val LocalFitnessFaith = compositionLocalOf { FitnessFaith.FULL }

/**
 * Neutral twins for the faith lines Fitness uses. Each pair is (faith, neutral), and [pick] chooses by level, so a
 * line is always replaced rather than removed.
 */
object FitnessWords {
    /** The finish of a walk or a workout: a verse at Full or Light, encouragement when Off. */
    data class Finish(val text: String, val reference: String)

    private val VERSES = listOf(
        Finish("They shall run, and not be weary; and they shall walk, and not faint.", "Isaiah 40:31"),
        Finish("I can do all things through Christ which strengtheneth me.", "Philippians 4:13"),
        Finish("This is the day which the LORD hath made; we will rejoice and be glad in it.", "Psalm 118:24"),
        Finish("Thy word is a lamp unto my feet, and a light unto my path.", "Psalm 119:105"),
        Finish("The LORD is my strength and my shield; my heart trusted in him, and I am helped.", "Psalm 28:7"),
        Finish("Let us run with patience the race that is set before us.", "Hebrews 12:1"),
        Finish("He giveth power to the faint; and to them that have no might he increaseth strength.", "Isaiah 40:29"),
    )

    private val ENCOURAGEMENT = listOf(
        Finish("Every step today was a choice you made for yourself.", ""),
        Finish("Done is better than perfect. You showed up.", ""),
        Finish("Small, steady moves add up to big change.", ""),
        Finish("You moved your body and cleared your head. Well done.", ""),
        Finish("Consistency beats intensity. See you next time.", ""),
        Finish("Strong legs, steady breath, a clearer mind.", ""),
        Finish("One more walk in the books. Be proud of it.", ""),
    )

    /** The line shown at the end of a walk or workout. [seed] keeps it the same for the same walk. */
    fun finish(level: FitnessFaith, seed: Int): Finish {
        val list = if (level == FitnessFaith.OFF) ENCOURAGEMENT else VERSES
        return list[Math.floorMod(seed, list.size)]
    }

    /** The walk share card's closing line. */
    fun shareLine(level: FitnessFaith): String =
        if (level == FitnessFaith.OFF) "One step at a time." else "Walking with God, one step at a time."

    /** A line said during a walk or a workout: faith only at Full. */
    fun live(level: FitnessFaith, faith: String, neutral: String): String = if (level == FitnessFaith.FULL) faith else neutral

    /** Added to the AI coach note's instructions: below Full the coach is told to leave faith out entirely. */
    fun coachRule(level: FitnessFaith): String =
        if (level == FitnessFaith.FULL) "" else "\n- Do not mention God, prayer, faith, church, worship or Scripture, and do not quote the Bible."
}

/**
 * The words on a shared walk (summary share, map share card and its message). "Prayer walk" and 🙏 only when the person
 * is at Faith in Fitness = Full and the walk was a prayer walk; a kindness walk (Light, Fitness only, Wellness mode) also
 * logs places, and it is always shared as a plain walk.
 */
object WalkShareWords {
    fun isPrayerWalk(level: FitnessFaith, answeredPrayed: Boolean, placesLogged: Boolean): Boolean =
        level == FitnessFaith.FULL && (answeredPrayed || placesLogged)

    fun kicker(prayerWalk: Boolean): String = if (prayerWalk) "Prayer walk" else "Walk done"
    fun emoji(prayerWalk: Boolean): String = if (prayerWalk) "🙏" else "👣"
    fun message(prayerWalk: Boolean, distance: String): String =
        if (prayerWalk) "I just finished a $distance prayer walk on HolySteps." else "I just walked $distance with HolySteps."
}
