package com.holysteps.app.logic

import com.holysteps.app.data.DistanceUnit
import com.holysteps.app.data.SharedWalkStats
import com.holysteps.app.data.WalkCardFormat
import com.holysteps.app.ui.screens.WalkSharePicture
import com.holysteps.app.ui.screens.WalkShareStyle
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The numbers on the walk share card: miles or kilometers, clock-style time, steps, pace, and faith content rules. */
class WalkCardFormatTest {

    @Test fun distanceInTheChosenUnitRoundedDown() {
        assertEquals("3.1", WalkCardFormat.distance(5.0, DistanceUnit.MILES))       // 3.107 mi
        assertEquals("5.0", WalkCardFormat.distance(5.0, DistanceUnit.KILOMETERS))
        assertEquals("1.0", WalkCardFormat.distance(1.61, DistanceUnit.MILES))
        assertEquals("0.9", WalkCardFormat.distance(0.99, DistanceUnit.KILOMETERS)) // never rounded up
        assertEquals("0.0", WalkCardFormat.distance(-2.0, DistanceUnit.MILES))
        assertEquals("mi", WalkCardFormat.unitShort(DistanceUnit.MILES))
        assertEquals("km", WalkCardFormat.unitShort(DistanceUnit.KILOMETERS))
        assertEquals("mile", WalkCardFormat.unitWord(DistanceUnit.MILES, "1.0"))
        assertEquals("miles", WalkCardFormat.unitWord(DistanceUnit.MILES, "2.4"))
        assertEquals("kilometers", WalkCardFormat.unitWord(DistanceUnit.KILOMETERS, "0.5"))
    }

    @Test fun durationsReadLikeAClock() {
        assertEquals("0:00", WalkCardFormat.duration(0))
        assertEquals("0:59", WalkCardFormat.duration(59))
        assertEquals("7:05", WalkCardFormat.duration(425))
        assertEquals("42:07", WalkCardFormat.duration(42 * 60 + 7))
        assertEquals("1:00:00", WalkCardFormat.duration(3600))
        assertEquals("1:05:12", WalkCardFormat.duration(3912))
        assertEquals("0:00", WalkCardFormat.duration(-5))
        assertEquals("42 min", WalkCardFormat.durationWords(42 * 60 + 50))
        assertEquals("1 h 5 min", WalkCardFormat.durationWords(3912))
        assertEquals("2 h", WalkCardFormat.durationWords(7200))
    }

    @Test fun stepsAndPace() {
        assertEquals("5,230", WalkCardFormat.steps(5230))
        assertEquals("12,000,000", WalkCardFormat.steps(12_000_000))
        assertEquals("0", WalkCardFormat.steps(-1))
        // 30 minutes for 3 km: 10:00 /km, or 16:06 /mi.
        assertEquals("10:00", WalkCardFormat.pace(1800, 3.0, DistanceUnit.KILOMETERS))
        assertEquals("16:05", WalkCardFormat.pace(1800, 3.0, DistanceUnit.MILES))
        assertEquals("16:05 /mi", WalkCardFormat.paceWithUnit("16:05", DistanceUnit.MILES))
        // Not a walking pace: too short, standing still, or a car ride.
        assertNull(WalkCardFormat.pace(30, 1.0, DistanceUnit.MILES))
        assertNull(WalkCardFormat.pace(1800, 0.01, DistanceUnit.MILES))
        assertNull(WalkCardFormat.pace(600, 20.0, DistanceUnit.KILOMETERS))
        assertNull(WalkCardFormat.pace(7200, 0.5, DistanceUnit.KILOMETERS))
    }

    @Test fun prayerLines() {
        assertEquals("Prayed for 1 place", WalkCardFormat.prayerLine(1, 30))
        assertEquals("Prayed for 4 places", WalkCardFormat.prayerLine(4, 30))
        assertEquals("1 minute in prayer", WalkCardFormat.prayerLine(0, 1))
        assertEquals("22 minutes in prayer", WalkCardFormat.prayerLine(0, 22))
        assertNull(WalkCardFormat.prayerLine(0, 0))
        val verses = (0..6).map { WalkCardFormat.verseFor(it) }.toSet()
        assertEquals(WalkCardFormat.VERSES.toSet(), verses)
        assertEquals(WalkCardFormat.verseFor(-1), WalkCardFormat.verseFor(2))
    }

    @Test fun faithInFitnessOffMeansNoFaithContent() {
        assertEquals(null to null, WalkSharePicture.faithExtras(prayerWalk = true, faith = false, placesPrayed = 3, prayerMinutes = 20, dayOfYear = 10))
        assertEquals(null to null, WalkSharePicture.faithExtras(prayerWalk = false, faith = true, placesPrayed = 3, prayerMinutes = 20, dayOfYear = 10))
        val (line, verse) = WalkSharePicture.faithExtras(prayerWalk = true, faith = true, placesPrayed = 0, prayerMinutes = 20, dayOfYear = 10)
        assertEquals("20 minutes in prayer", line)
        assertNotNull(verse)
        // A no-route card with faith off: plain walk words, no verse, no prayer line.
        val p = WalkSharePicture.noRoute(sec = 1500, steps = 2600, km = null, unit = DistanceUnit.MILES, showPace = true,
            prayerWalk = false, faith = false, startMs = 1_765_000_000_000L)
        assertNull(p.prayerLine); assertNull(p.verse)
        assertEquals("One step at a time.", p.line)
        assertEquals("Walk done", p.kicker)
        assertEquals(WalkShareStyle.STATS, p.style)
        assertTrue(p.pieces.isEmpty())
    }

    @Test fun noRouteCardNumbers() {
        val p = WalkSharePicture.noRoute(sec = 1830, steps = 3000, km = 2.5, unit = DistanceUnit.MILES, showPace = true,
            prayerWalk = true, faith = true, startMs = 1_765_000_000_000L)
        assertEquals("1.5", p.stats.distanceText)                 // 2.5 km = 1.55 mi, rounded down
        assertEquals(1830, p.stats.seconds)
        assertEquals("30:30", WalkCardFormat.duration(p.stats.seconds))
        assertEquals(DistanceUnit.MILES, p.stats.unit)
        assertNotNull(p.stats.paceText)
        assertEquals("30 minutes in prayer", p.prayerLine)
        // Pace off: none on the card. Distance from steps when there is no GPS.
        val q = WalkSharePicture.noRoute(sec = 1830, steps = 3000, km = null, unit = DistanceUnit.KILOMETERS, showPace = false,
            prayerWalk = false, faith = true, startMs = 0L)
        assertNull(q.stats.paceText)
        assertEquals("2.2", q.stats.distanceText)                 // 3,000 x 0.762 m
        assertEquals(SharedWalkStats(5, 1, 10, null, false, DistanceUnit.MILES).seconds, 60)
    }

    @Test fun cardWordsHaveSpanish() {
        val es = JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())
        val words = listOf("Share card", "Your route on a quiet map with no street names", "Start and end hidden for privacy", "Time", "Steps",
            "Pace", "Prayed for 1 place", "Prayed for {0} places", "1 minute in prayer", "{0} minutes in prayer", "Get HolySteps free:",
            "Walking outside? Record your route for a map card →", "Prayer walk", "Walk done", "Ambience playing · tap Stop to end it",
            "Now playing", "Stop", "One step at a time.", "Walking with God, one step at a time.") +
            WalkCardFormat.VERSES.flatMap { listOf(it.first, it.second) }
        val missing = words.filter { !es.has(it) }
        assertTrue("no Spanish for $missing", missing.isEmpty())
    }
}
