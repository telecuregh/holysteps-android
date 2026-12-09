package com.holysteps.app.logic

import com.holysteps.app.data.PhoneSleepLogic
import com.holysteps.app.data.PhoneSleepLogic.Night
import com.holysteps.app.data.PhoneSleepLogic.Reading
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PhoneSleepTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val t0 = 1_800_000_000_000L

    /** One reading every ten minutes: [awakeBefore] awake, then [asleep] asleep, then [awakeAfter] awake. */
    private fun night(awakeBefore: Int, asleep: Int, awakeAfter: Int, from: Long = t0): List<Reading> {
        val out = ArrayList<Reading>()
        var t = from
        repeat(awakeBefore) { out += Reading(t, 10); t += 10 * min }
        repeat(asleep) { out += Reading(t, 90); t += 10 * min }
        repeat(awakeAfter) { out += Reading(t, 5); t += 10 * min }
        return out
    }

    @Test fun aNightIsFoundFromTheReadings() {
        val n = PhoneSleepLogic.fromReadings(night(awakeBefore = 6, asleep = 43, awakeAfter = 6))
        assertNotNull(n)
        assertEquals(t0 + 60 * min, n!!.startMs)
        assertEquals(7 * 60, n.minutes)            // 43 readings, ten minutes apart
        assertEquals(PhoneSleepLogic.SRC_READINGS, n.source)
    }

    @Test fun aShortNapIsNotANight() {
        assertNull(PhoneSleepLogic.fromReadings(night(awakeBefore = 3, asleep = 6, awakeAfter = 3)))
        assertNull(PhoneSleepLogic.fromReadings(emptyList()))
    }

    @Test fun turningOverDoesNotEndTheNight() {
        val readings = night(0, 20, 0) + Reading(t0 + 200 * min, 20) + night(0, 20, 6, from = t0 + 210 * min)
        val n = PhoneSleepLogic.fromReadings(readings)!!
        assertEquals(t0, n.startMs)
        assertEquals(t0 + 400 * min, n.endMs)
    }

    @Test fun beingUpForAWhileEndsTheNight() {
        // Three awake readings in a row: the longer half is the night.
        val readings = night(0, 30, 3) + night(0, 14, 2, from = t0 + 330 * min)
        val n = PhoneSleepLogic.fromReadings(readings)!!
        assertEquals(t0, n.startMs)
        assertEquals(290, n.minutes)
    }

    @Test fun aLongSilenceSplitsTheStretch() {
        val readings = night(0, 13, 0) + night(0, 13, 0, from = t0 + 5 * hour)
        val n = PhoneSleepLogic.fromReadings(readings)
        assertEquals(120, n!!.minutes)
    }

    @Test fun theReportedNightWinsOverTheWorkedOutOne() {
        val reported = Night(t0, t0 + 7 * hour, PhoneSleepLogic.SRC_API)
        val worked = Night(t0 + 20 * min, t0 + 6 * hour, PhoneSleepLogic.SRC_READINGS)
        assertEquals(listOf(reported), PhoneSleepLogic.merge(listOf(reported), worked))
        assertEquals(listOf(reported), PhoneSleepLogic.merge(listOf(worked), reported))
    }

    @Test fun nightsOnDifferentDaysAreBothKept() {
        val a = Night(t0, t0 + 7 * hour, PhoneSleepLogic.SRC_API)
        val b = Night(t0 + 24 * hour, t0 + 30 * hour, PhoneSleepLogic.SRC_READINGS)
        assertEquals(listOf(a, b), PhoneSleepLogic.merge(listOf(a), b))
        assertEquals(listOf(a), PhoneSleepLogic.merge(listOf(a), Night(t0 + 40 * hour, t0 + 41 * hour, PhoneSleepLogic.SRC_API)))
    }

    @Test fun lastNightAndTheUsual() {
        val nights = (0 until 4).map { Night(t0 + it * 24 * hour, t0 + it * 24 * hour + (6 + it) * hour, PhoneSleepLogic.SRC_API) }
        val now = nights.last().endMs + 2 * hour
        assertEquals(nights.last(), PhoneSleepLogic.lastNight(nights, now))
        assertNull(PhoneSleepLogic.lastNight(nights, now + 30 * hour))
        assertEquals(450, PhoneSleepLogic.average(nights))     // 6, 7, 8 and 9 hours
        assertNull(PhoneSleepLogic.average(nights.take(2)))
    }

    @Test fun nightsAndReadingsSurviveBeingSaved() {
        val nights = listOf(Night(t0, t0 + 7 * hour, PhoneSleepLogic.SRC_API), Night(t0 + 24 * hour, t0 + 31 * hour, PhoneSleepLogic.SRC_READINGS))
        assertEquals(nights, PhoneSleepLogic.parse(PhoneSleepLogic.serialize(nights)))
        assertEquals(emptyList<Night>(), PhoneSleepLogic.parse(null))
        assertEquals(emptyList<Night>(), PhoneSleepLogic.parse("rubbish;5,2"))
        val readings = night(1, 2, 1)
        assertEquals(readings, PhoneSleepLogic.parseReadings(PhoneSleepLogic.serializeReadings(readings)))
    }

    @Test fun oldReadingsAreDropped() {
        val now = t0 + 40 * hour
        val kept = PhoneSleepLogic.trimReadings(listOf(Reading(t0, 90), Reading(t0 + 10 * hour, 90), Reading(now + hour, 90)), now)
        assertEquals(listOf(Reading(t0 + 10 * hour, 90)), kept)
    }
}
