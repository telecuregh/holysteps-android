package com.holysteps.app.data

import java.util.Locale

/**
 * How the user wants distances shown. Everything is STORED in kilometers (journeys, stride length, progress);
 * this only changes what is displayed, so switching units never alters progress, rewards or unlocks.
 */
enum class DistanceUnit(val label: String, val short: String) {
    MILES("Miles", "mi"),
    KILOMETERS("Kilometers", "km")
}

const val KM_TO_MILES = 0.621371

/** Countries whose roads are signed in miles. A phone with no region set gets miles (US default). */
private val MILE_COUNTRIES = setOf("US", "GB", "LR", "MM")

/** The unit to start with before the user has chosen one, from the phone's region (e.g. "US", "DE", ""). */
fun defaultDistanceUnit(country: String?): DistanceUnit {
    val c = country?.trim().orEmpty()
    return if (c.isEmpty() || c.uppercase(Locale.US) in MILE_COUNTRIES) DistanceUnit.MILES else DistanceUnit.KILOMETERS
}

/** [km] expressed in this unit. Never negative, never NaN. */
fun DistanceUnit.fromKm(km: Double): Double {
    val safe = if (km.isNaN() || km.isInfinite()) 0.0 else maxOf(0.0, km)
    return if (this == DistanceUnit.MILES) safe * KM_TO_MILES else safe
}

/** Just the number, always US-style ("1.25"), e.g. for a stat card that shows the unit separately. */
fun DistanceUnit.valueText(km: Double, decimals: Int = 1): String =
    String.format(Locale.US, "%.${decimals}f", fromKm(km))

/** Number plus unit, e.g. "3.1 mi" or "5.0 km". */
fun DistanceUnit.distanceText(km: Double, decimals: Int = 1): String = "${valueText(km, decimals)} $short"

/**
 * For fixed route lengths and stop positions: a whole number when it is one ("9 km"), one decimal otherwise
 * ("6.8 mi"), so a converted 11 km never reads as a misleading "7 mi".
 */
fun DistanceUnit.compactText(km: Double): String {
    val v = fromKm(km)
    val whole = Math.rint(v)
    return if (Math.abs(v - whole) < 0.05) String.format(Locale.US, "%.0f %s", whole, short)
    else String.format(Locale.US, "%.1f %s", v, short)
}

/** Distance still to go: never shows "0.0" while something remains, and never goes below zero. */
fun DistanceUnit.remainingText(remainingKm: Double): String {
    val v = fromKm(remainingKm)
    return if (v > 0.0 && v < 0.05) "<0.1 $short" else distanceText(remainingKm)
}
