package com.holysteps.app.data

/** What a batch of newly counted steps earns on the user's current Bible Journey. */
internal data class JourneyAward(val points: Int, val completesJourney: Boolean, val lastStopName: String)

/**
 * Works out the Bible Journey reward for [stepsAdded] new steps, where [lifetimeAfter] is the lifetime step total
 * AFTER they were added. Every stop crossed by this batch is rewarded, not only the last one: steps credited in
 * bulk (a day recorded in the background, filed when the app next opens) can cross several stops at once, and the
 * first journey's stops are only about 4,000 steps apart. Crossing the final stop completes the journey.
 * Returns null when nothing was crossed, the journey is already completed, or there are no new steps.
 */
internal fun journeyAward(
    journey: BibleJourney,
    alreadyCompleted: Boolean,
    startTotal: Long,
    lifetimeAfter: Long,
    stepsAdded: Long
): JourneyAward? {
    if (alreadyCompleted || stepsAdded <= 0) return null
    val beforeKm = (lifetimeAfter - stepsAdded - startTotal).coerceAtLeast(0L) * STEP_LENGTH_KM
    val afterKm = (lifetimeAfter - startTotal).coerceAtLeast(0L) * STEP_LENGTH_KM
    val crossed = journey.stops.filter { it.atKm > 0.0 && it.atKm > beforeKm && it.atKm <= afterKm }
    if (crossed.isEmpty()) return null
    val finalStop = journey.stops.last()
    val completes = crossed.any { it == finalStop }
    val middleStops = crossed.count { it != finalStop }
    return JourneyAward(
        points = middleStops * 10 + if (completes) 100 else 0,
        completesJourney = completes,
        lastStopName = crossed.last().name
    )
}

// ── Daily caps on repeatable point awards ───────────────────────────────────────────────────────────────
// Points can be redeemed (streak shields, AI chat questions), so an action that can be repeated without limit
// (adding prayer requests, tapping "pray", chatting) must not pay out without limit.
// Stored as "yyyy-MM-dd|key:count,key:count"; counts reset when the date changes.

internal fun parseAwardCounts(raw: String, today: String): Map<String, Int> {
    val date = raw.substringBefore('|', "")
    if (date != today) return emptyMap()
    return raw.substringAfter('|', "").split(',').mapNotNull {
        val p = it.split(':')
        val n = if (p.size == 2) p[1].toIntOrNull() else null
        if (n != null && n > 0 && p[0].isNotBlank()) p[0] to n else null
    }.toMap()
}

/**
 * Takes one of today's [perDay] awards under [key]. Returns the new stored string, or null when today's limit is
 * already used up (the action still works; it just stops paying points).
 */
/** Gives back one of today's awards under [key] (a tap taken back); null when none was used today. */
internal fun returnDailyAward(raw: String, today: String, key: String): String? {
    val counts = parseAwardCounts(raw, today).toMutableMap()
    val used = counts[key] ?: 0
    if (used <= 0) return null
    if (used == 1) counts.remove(key) else counts[key] = used - 1
    return today + "|" + counts.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
}

internal fun takeDailyAward(raw: String, today: String, key: String, perDay: Int): String? {
    val counts = parseAwardCounts(raw, today).toMutableMap()
    val used = counts[key] ?: 0
    if (used >= perDay) return null
    counts[key] = used + 1
    return today + "|" + counts.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value}" }
}
