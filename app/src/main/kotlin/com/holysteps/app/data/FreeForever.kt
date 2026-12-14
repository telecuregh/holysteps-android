package com.holysteps.app.data

/**
 * What is free forever, in one sentence: the plans screen says it, and holysteps.org lists the same things in the
 * same words (public-site holysteps.html "A lot is free for good", es.html "Gratis para siempre", and FREE_FOREVER in
 * the server's planInfo.ts). Each item was checked against [Feature] and [canUse]: none is behind a plan (FreeForeverTest).
 * The longer list on Plans and pricing is [com.holysteps.app.ui.screens.freeFeatures].
 */
object FreeForever {
    /** Mid-sentence form; a list shows each with its first letter capitalized. */
    fun items(faith: Boolean): List<String> = buildList {
        add("steps and walks with stats by week, month and year")
        add("map sharing that hides your home")
        if (faith) {
            add("the Faith in Fitness setting")
            add("the whole Bible to read and listen to with highlights and notes")
            add("a recorded sermon every week")
            add("the daily verse and the daily devotional's Scripture and prayer")
            add("reading the prayer wall")
            add("Scripture Duels")
        }
        add("period tracking")
        add("baby safety guidance")
        add("Freedom support")
        add("the safety circle with SOS")
        add("your data export")
    }

    /** "Free forever: steps and walks …; and your data export." Each mode's sentence has its Spanish in the table. */
    fun sentence(faith: Boolean): String {
        val i = items(faith)
        return "Free forever: " + i.dropLast(1).joinToString("; ") + "; and " + i.last() + "."
    }

    /** The items as a list shows them ("Steps and walks …"). */
    fun listItems(faith: Boolean): List<String> = items(faith).map { it.replaceFirstChar(Char::uppercaseChar) }
}
