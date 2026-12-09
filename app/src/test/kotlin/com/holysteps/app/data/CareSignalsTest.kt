package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class CareSignalsTest {
    private val zone = ZoneId.of("America/New_York")
    private fun ms(m: Int, d: Int, h: Int) = LocalDateTime.of(2026, m, d, h, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun premenstrualWindow() {
        assertTrue(CareSignals.isPremenstrual(25, 28))
        assertTrue(CareSignals.isPremenstrual(28, 28))
        assertFalse(CareSignals.isPremenstrual(20, 28))
        assertFalse(CareSignals.isPremenstrual(0, 28))
    }

    @Test fun learnsWhatHelpedBeforePastPeriods() {
        val starts = listOf("2026-09-10", "2026-10-08", "2026-11-05")
        val uses = listOf(
            Habits.Use(ms(9, 8, 21), "route:breath_pace"), Habits.Use(ms(10, 6, 21), "route:breath_pace"),
            Habits.Use(ms(10, 5, 22), "play:calm"), Habits.Use(ms(9, 20, 10), "route:journal"), Habits.Use(ms(10, 20, 10), "route:journal"))
        assertEquals(listOf("route:breath_pace"), CareSignals.premenstrualKeys(uses, starts, zone))
    }

    private fun ep(m: Int, d: Int, h: Int) = ActivityEpisode(DetectedKind.WALKING, ms(m, d, h), ms(m, d, h) + 120_000)

    @Test fun parentCheckWhenNightsSuddenlyGetBusy() {
        val now = ms(11, 13, 12)
        val busy = listOf(ep(11, 8, 3), ep(11, 10, 2), ep(11, 12, 4))
        assertTrue(CareSignals.offerParentCheck(busy, "2026-11-01", null, now, zone))
        assertFalse(CareSignals.offerParentCheck(busy, null, null, now, zone))                 // not using the new-parents check
        assertFalse(CareSignals.offerParentCheck(busy, "2026-11-11", null, now, zone))         // checked in recently
        assertFalse(CareSignals.offerParentCheck(busy, "2026-11-01", "2026-11-10", now, zone)) // put off this week
        val always = busy + listOf(ep(10, 25, 3), ep(10, 27, 2), ep(10, 29, 3), ep(11, 1, 2), ep(11, 3, 3))
        assertFalse(CareSignals.offerParentCheck(always, "2026-11-01", null, now, zone))      // no jump: nights were like this before
    }
}
