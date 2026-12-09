package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class ActivityLogTest {
    private val now = 1_800_000_000_000L
    private fun ev(k: DetectedKind?, enter: Boolean, at: Long) = TransitionEvent(k, enter, at)

    @Test fun walkingThenDriving() {
        var log = applyTransitions(emptyList(), listOf(ev(DetectedKind.WALKING, true, now)), 1000, now)
        assertEquals(1, log.size); assertTrue(log[0].isOpen)
        // Driving starts: the walk ends at that moment, and a drive begins.
        log = applyTransitions(log, listOf(ev(DetectedKind.WALKING, false, now + 600_000), ev(DetectedKind.DRIVING, true, now + 610_000)), 1800, now + 620_000)
        assertEquals(2, log.size)
        assertEquals(DetectedKind.WALKING, log[0].kind)
        assertEquals(now + 600_000, log[0].endMs)
        assertEquals(800, log[0].steps)
        assertTrue(log[1].isOpen && log[1].kind == DetectedKind.DRIVING)
        // Standing still ends the drive.
        log = applyTransitions(log, listOf(ev(null, true, now + 1_800_000)), 1810, now + 1_900_000)
        assertFalse(log[1].isOpen)
        assertEquals(10, log[1].steps)
    }

    @Test fun enteringTwiceDoesNotDuplicateAndExitWithoutEnterIsIgnored() {
        var log = applyTransitions(emptyList(), listOf(ev(DetectedKind.RUNNING, true, now), ev(DetectedKind.RUNNING, true, now + 1000)), 5, now + 2000)
        assertEquals(1, log.size)
        log = applyTransitions(log, listOf(ev(DetectedKind.WALKING, false, now + 3000)), 6, now + 4000)
        assertEquals(1, log.size); assertTrue(log[0].isOpen)
    }

    @Test fun enteringANewActivityClosesTheOldOne() {
        val log = applyTransitions(emptyList(), listOf(ev(DetectedKind.WALKING, true, now), ev(DetectedKind.RUNNING, true, now + 300_000)), 100, now + 400_000)
        assertEquals(2, log.size)
        assertFalse(log[0].isOpen)
        assertTrue(log[1].isOpen)
        assertEquals(now + 300_000, log[0].endMs)
    }

    @Test fun eventsAreAppliedInTimeOrder() {
        val log = applyTransitions(emptyList(), listOf(ev(DetectedKind.WALKING, false, now + 500_000), ev(DetectedKind.WALKING, true, now)), 0, now + 600_000)
        assertEquals(1, log.size); assertFalse(log[0].isOpen)
    }

    @Test fun anEpisodeNobodyClosedIsCutOff() {
        val log = applyTransitions(listOf(ActivityEpisode(DetectedKind.DRIVING, now - 10 * 3_600_000L, 0L, 1, -1)), emptyList(), 50, now)
        assertFalse(log[0].isOpen)
        assertEquals(now - 10 * 3_600_000L + 6 * 3_600_000L, log[0].endMs)
        assertEquals(0, log[0].steps)             // no closing reading: no step guess
    }

    @Test fun oldEpisodesAreForgottenAndTheLogIsBounded() {
        val old = ActivityEpisode(DetectedKind.WALKING, now - 40 * 86_400_000L, now - 40 * 86_400_000L + 600_000, 0, 100)
        val log = applyTransitions(listOf(old), emptyList(), 0, now)
        assertTrue(log.isEmpty())
        val many = (1..300).map { ActivityEpisode(DetectedKind.WALKING, now - it * 60_000L, now - it * 60_000L + 30_000, 0, 10) }
        assertEquals(200, applyTransitions(many, emptyList(), 0, now).size)
    }

    @Test fun counterGoingBackwardsIsNotTrusted() {
        val log = applyTransitions(
            listOf(ActivityEpisode(DetectedKind.WALKING, now, 0L, 5000, -1)),
            listOf(ev(DetectedKind.WALKING, false, now + 600_000)), 40, now + 700_000       // phone rebooted
        )
        assertEquals(0, log[0].steps)
    }

    @Test fun roundTrip() {
        val list = listOf(
            ActivityEpisode(DetectedKind.WALKING, 1000, 2000, 5, 9),
            ActivityEpisode(DetectedKind.DRIVING, 3000, 0L, -1, -1)
        )
        assertEquals(list, parseEpisodes(serializeEpisodes(list)))
        assertTrue(parseEpisodes("").isEmpty())
        assertTrue(parseEpisodes("junk|WALKING,1,2").isEmpty())
        assertEquals(1, parseEpisodes("NOPE,1,2,3,4|WALKING,1,2,3,4").size)
    }

    @Test fun dayView() {
        val dayStart = now - now % 86_400_000L
        val a = ActivityEpisode(DetectedKind.WALKING, dayStart + 3_600_000, dayStart + 3_600_000 + 900_000, 0, 1200)
        val blip = ActivityEpisode(DetectedKind.RUNNING, dayStart + 7_200_000, dayStart + 7_200_000 + 30_000, 0, 20)
        val other = ActivityEpisode(DetectedKind.DRIVING, dayStart - 7_200_000, dayStart - 3_600_000, 0, 0)
        val got = episodesOnDay(listOf(other, blip, a), dayStart, dayStart + 40_000_000)
        assertEquals(listOf(a), got)
        assertEquals(900, a.durationSec(0))
    }

    private val prefs = AutoPrefs()

    @Test fun suggestionRules() {
        val t = now
        assertTrue(shouldSuggestTracking(DetectedKind.WALKING, prefs, false, t, 0L, 0, 9))
        assertFalse(shouldSuggestTracking(DetectedKind.DRIVING, prefs, false, t, 0L, 0, 9))        // never for a drive
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs, true, t, 0L, 0, 9))         // already tracking
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs, false, t, 0L, 0, 3))        // asleep
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs, false, t, 0L, 0, 22))
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs, false, t, t - 10 * 60_000L, 0, 9))  // just asked
        assertTrue(shouldSuggestTracking(DetectedKind.RUNNING, prefs, false, t, t - 31 * 60_000L, 2, 9))
        assertFalse(shouldSuggestTracking(DetectedKind.RUNNING, prefs, false, t, 0L, 3, 9))        // daily cap
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs.copy(suggest = false), false, t, 0L, 0, 9))
        assertFalse(shouldSuggestTracking(DetectedKind.WALKING, prefs.copy(detect = false), false, t, 0L, 0, 9))
    }

    @Test fun autoTrackRules() {
        assertTrue(shouldAutoTrack(DetectedKind.WALKING, prefs, false))
        assertTrue(shouldAutoTrack(DetectedKind.RUNNING, prefs, false))
        assertFalse(shouldAutoTrack(DetectedKind.DRIVING, prefs, false))
        assertFalse(shouldAutoTrack(DetectedKind.CYCLING, prefs, false))
        assertFalse(shouldAutoTrack(DetectedKind.WALKING, prefs, true))
        assertFalse(shouldAutoTrack(DetectedKind.WALKING, prefs.copy(autoTrack = false), false))
        assertFalse(shouldAutoTrack(DetectedKind.WALKING, prefs.copy(detect = false), false))
        assertFalse(shouldAutoTrack(DetectedKind.WALKING, prefs, false, nowMs = 1000L, cooldownUntilMs = 5000L))   // cooling down
        assertTrue(shouldAutoTrack(DetectedKind.WALKING, prefs, false, nowMs = 5000L, cooldownUntilMs = 5000L))
    }

    @Test fun keepOnlyRealAutoWalks() {
        assertTrue(shouldKeepAutoWalk(600, 800, 900))
        assertTrue(shouldKeepAutoWalk(200, 150, 320))
        assertFalse(shouldKeepAutoWalk(120, 500, 600))                // too short
        assertFalse(shouldKeepAutoWalk(900, 50, 100))                 // barely moved
    }

    @Test fun dailySuggestionCounter() {
        assertEquals(0, suggestionsToday("", "2026-11-11"))
        assertEquals(0, suggestionsToday("2026-11-10:2", "2026-11-11"))
        assertEquals(2, suggestionsToday("2026-11-11:2", "2026-11-11"))
        assertEquals("2026-11-11:1", bumpSuggestions("2026-11-10:3", "2026-11-11"))
        assertEquals("2026-11-11:3", bumpSuggestions("2026-11-11:2", "2026-11-11"))
    }

    @Test fun kindsMapToMovement() {
        assertEquals(Movement.WALKING, DetectedKind.WALKING.toMovement())
        assertEquals(Movement.VEHICLE, DetectedKind.CYCLING.toMovement())
        assertEquals(Movement.VEHICLE, DetectedKind.DRIVING.toMovement())
        assertFalse(DetectedKind.DRIVING.onFoot); assertTrue(DetectedKind.RUNNING.onFoot)
    }
}
