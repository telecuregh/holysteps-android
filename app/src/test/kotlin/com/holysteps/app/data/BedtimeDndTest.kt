package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

class BedtimeDndTest {
    @Test fun onlyAtNight() {
        assertTrue(BedtimeDnd.isNight(LocalTime.of(22, 30)))
        assertTrue(BedtimeDnd.isNight(LocalTime.of(2, 0)))
        assertFalse(BedtimeDnd.isNight(LocalTime.of(15, 0)))
        assertFalse(BedtimeDnd.isNight(LocalTime.of(6, 0)))
    }

    @Test fun switchesOffBy730NextMorning() {
        assertEquals(Duration.ofHours(9), BedtimeDnd.untilMorning(LocalDateTime.of(2026, 11, 12, 22, 30)))
        assertEquals(Duration.ofMinutes(330), BedtimeDnd.untilMorning(LocalDateTime.of(2026, 11, 13, 2, 0)))
    }
}
