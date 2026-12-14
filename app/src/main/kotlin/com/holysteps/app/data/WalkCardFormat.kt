package com.holysteps.app.data

import java.util.Locale
import kotlin.math.floor

/**
 * The numbers on a walk share card, formatted the same way everywhere (and on iPhone): distance in the person's unit
 * (miles by default in the US), time as a clock, steps with separators and pace per mile or kilometer. Pure, for tests.
 */
object WalkCardFormat {
    /** "2.4" (tenths, rounded down so a card never claims more than was walked). */
    fun distance(km: Double, unit: DistanceUnit): String {
        val tenths = floor(unit.fromKm(km.coerceAtLeast(0.0)) * 10 + 1e-9).toInt()
        return "${tenths / 10}.${tenths % 10}"
    }

    /** "mi" or "km". */
    fun unitShort(unit: DistanceUnit): String = unit.short

    /** "miles" / "kilometers" under the big number ("mile" for exactly 1.0). */
    fun unitWord(unit: DistanceUnit, distanceText: String): String {
        val one = distanceText == "1.0"
        return when (unit) {
            DistanceUnit.MILES -> if (one) "mile" else "miles"
            DistanceUnit.KILOMETERS -> if (one) "kilometer" else "kilometers"
        }
    }

    /** The walk's length as a clock: "7:05", "42:07", "1:05:12". */
    fun duration(sec: Int): String {
        val s = sec.coerceAtLeast(0)
        val h = s / 3600; val m = (s % 3600) / 60; val r = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, r) else String.format(Locale.US, "%d:%02d", m, r)
    }

    /** Short words for a length of time: "42 min", "1 h 5 min", "2 h". */
    fun durationWords(sec: Int): String {
        val m = sec.coerceAtLeast(0) / 60
        val h = m / 60; val r = m % 60
        return when {
            h == 0 -> "$m min"
            r == 0 -> "$h h"
            else -> "$h h $r min"
        }
    }

    /** "5,230" (US separators on every phone, as the rest of the card). */
    fun steps(n: Int): String = String.format(Locale.US, "%,d", n.coerceAtLeast(0))

    /** Seconds per unit, or null when it can't be a walking pace (too short, standing still, a car ride). */
    fun paceSec(sec: Int, km: Double, unit: DistanceUnit): Int? {
        val units = unit.fromKm(km)
        if (units < 0.05 || sec < 60) return null
        return (sec / units).toInt().takeIf { it in 120..3600 }
    }

    /** Pace as "17:32", or null (see [paceSec]). */
    fun pace(sec: Int, km: Double, unit: DistanceUnit): String? =
        paceSec(sec, km, unit)?.let { String.format(Locale.US, "%d:%02d", it / 60, it % 60) }

    /** "17:32 /mi". */
    fun paceWithUnit(paceText: String, unit: DistanceUnit): String = "$paceText /${unit.short}"

    /** The line about prayer on a Prayer Walk card: places prayed for, or minutes walked in prayer. */
    fun prayerLine(placesPrayed: Int, prayerMinutes: Int): String? = when {
        placesPrayed == 1 -> "Prayed for 1 place"
        placesPrayed > 1 -> "Prayed for $placesPrayed places"
        prayerMinutes == 1 -> "1 minute in prayer"
        prayerMinutes > 1 -> "$prayerMinutes minutes in prayer"
        else -> null
    }

    /** Verses for a Prayer Walk card (each already in the Spanish table), one a day. */
    val VERSES: List<Pair<String, String>> = listOf(
        "The prayer of a righteous person is powerful and effective." to "James 5:16",
        "Your word is a lamp for my feet, a light on my path." to "Psalm 119:105",
        "They will run and not grow weary, they will walk and not be faint." to "Isaiah 40:31",
    )

    fun verseFor(dayOfYear: Int): Pair<String, String> = VERSES[((dayOfYear % VERSES.size) + VERSES.size) % VERSES.size]
}
