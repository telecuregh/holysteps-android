package com.holysteps.app.data

/**
 * Morning light: daylight in the first hours after waking helps set the body clock, so sleep comes easier at night
 * and mornings feel brighter. The phone's light sensor shows how bright it really is where you are, and how long to
 * stay out for a good dose.
 */
object MorningLight {
    /** Mornings count from 5 to 11. */
    fun isMorning(hour: Int) = hour in 5..10

    enum class Level(val label: String, val emoji: String, val minutes: Int, val advice: String) {
        INDOOR("Indoor light", "💡", 0, "Even a bright room is far dimmer than outdoors. Step outside, or stand right by a window."),
        DIM("Dim daylight", "🌥️", 30, "Overcast or shade. About 30 minutes outside gives you a good morning dose."),
        BRIGHT("Bright daylight", "⛅", 15, "Bright outside. About 15 minutes is enough."),
        SUN("Full sun", "☀️", 10, "Full sun. About 10 minutes does it. Don't look straight at the sun.");
    }

    /** Lux to level: indoor rooms are under ~1,000 lux; overcast days 1,000–10,000; bright days 10,000–30,000; sun above. */
    fun levelFor(lux: Float): Level = when {
        lux < 1_000f -> Level.INDOOR
        lux < 10_000f -> Level.DIM
        lux < 30_000f -> Level.BRIGHT
        else -> Level.SUN
    }

    /** The morning a light day helps is the night after it, which a ring or watch records on the next day. */
    fun wakeDaysAfter(lightDays: Set<String>): Set<String> = lightDays.map { SeasonDates.plusDays(it, 1) }.toSet()

    /** Mornings in a row with light, counting back from today (or yesterday, if today's isn't done yet). */
    fun streak(lightDays: Set<String>, today: String): Int {
        var d = if (today in lightDays) today else SeasonDates.plusDays(today, -1)
        var n = 0
        while (d in lightDays) { n++; d = SeasonDates.plusDays(d, -1) }
        return n
    }
}
