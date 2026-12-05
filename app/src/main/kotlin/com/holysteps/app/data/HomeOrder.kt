package com.holysteps.app.data

/**
 * Home follows the day: what fits this part of the day sits at the top, and as the day moves on the cards move with
 * it (no animation; Home just redraws in the new order when the hour changes). A new person's first-week card always
 * comes first, and the week and the help footer always end the page. Same order on the iPhone (HomeOrder.swift).
 *
 *  Morning   (5-10):  today's verse, today's four steps, right now, how are you, suggestions, rings, shortcuts
 *  Afternoon (11-16): right now, today's steps, how are you, suggestions, shortcuts, rings, verse
 *  Evening   (17-20): suggestions (wind-down, reflection), how are you, rings (how today went), steps, right now, shortcuts, verse
 *  Night     (21-4, "show everything"): suggestions (sleep), how are you, rings, verse, steps, right now, shortcuts
 */
object HomeOrder {
    enum class Section { VERSE, STEPS, RIGHT_NOW, FEELING, SUGGESTIONS, RINGS, SHORTCUTS }

    fun forWindow(w: Habits.Window): List<Section> = when (w) {
        Habits.Window.MORNING -> listOf(Section.VERSE, Section.STEPS, Section.RIGHT_NOW, Section.FEELING, Section.SUGGESTIONS, Section.RINGS, Section.SHORTCUTS)
        Habits.Window.AFTERNOON -> listOf(Section.RIGHT_NOW, Section.STEPS, Section.FEELING, Section.SUGGESTIONS, Section.SHORTCUTS, Section.RINGS, Section.VERSE)
        Habits.Window.EVENING -> listOf(Section.SUGGESTIONS, Section.FEELING, Section.RINGS, Section.STEPS, Section.RIGHT_NOW, Section.SHORTCUTS, Section.VERSE)
        Habits.Window.NIGHT -> listOf(Section.SUGGESTIONS, Section.FEELING, Section.RINGS, Section.VERSE, Section.STEPS, Section.RIGHT_NOW, Section.SHORTCUTS)
    }

    fun forHour(hour: Int): List<Section> = forWindow(Habits.windowOf(hour))
}
