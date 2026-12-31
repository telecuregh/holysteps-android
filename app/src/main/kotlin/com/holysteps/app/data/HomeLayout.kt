package com.holysteps.app.data

/** Persist stable IDs only. Never navigate to a route supplied by preferences. */
internal enum class HomeBlock(val title: String, val route: String? = null, val faithOnly: Boolean = false) {
    SHORTCUTS("Your usual"), PLAN("Your day so far"), WEEK("This week"),
    VERSE("Today's Verse", faithOnly = true), WELLNESS("Wellness", "cycle"),
    DEVOTION("Devotional", "devotional", true), BIBLE("Bible", "bible", true),
    PRAYER("Prayer list", "prayer_list", true), WALK("Start a walk", "walk_session"),
    FITNESS("Fitness", "walk"), JOURNAL("Journal", "journal"), SLEEP("Sleep", "sleep"),
    CHECK_IN("Check in"), RINGS("Progress rings"), SEASON("Seasonal walk", faithOnly = true);

    companion object {
        val defaults = listOf(SHORTCUTS, PLAN, WEEK)
        fun available(faith: Boolean) = values().filter { faith || !it.faithOnly }
        fun read(raw: String?, faith: Boolean): List<HomeBlock> {
            val choices = available(faith).associateBy { it.name }
            return raw.orEmpty().split(',').mapNotNull { choices[it] }.distinct().ifEmpty { defaults }
        }
        fun move(items: List<HomeBlock>, index: Int, delta: Int): List<HomeBlock> {
            if (index !in items.indices || index + delta !in items.indices) return items
            return items.toMutableList().apply { add(index + delta, removeAt(index)) }
        }
    }
}
