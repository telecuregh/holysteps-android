package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SermonWeekLogicTest {
    private val L = SermonWeekLogic
    // 2026-11-15 is a Sunday.
    private val sun = java.time.LocalDate.of(2026, 11, 15).toEpochDay().toInt()

    @Test fun dayOfWeekMatchesJavaTime() {
        for (d in sun - 30..sun + 30) assertEquals(java.time.LocalDate.ofEpochDay(d.toLong()).dayOfWeek.value, L.dayOfWeek(d))
    }

    @Test fun sermonChangesOnlyOnTheChosenDay() {
        for (chosen in 1..7) {
            var changes = 0
            for (d in sun - 60 until sun + 60) {
                val a = L.index(d, chosen, 60); val b = L.index(d + 1, chosen, 60)
                if (a != b) { changes++; assertEquals(chosen, L.dayOfWeek(d + 1)) }
            }
            assertTrue(changes in 16..18)
        }
    }

    @Test fun daysUntil() {
        assertEquals(0, L.daysUntil(sun, 7)); assertEquals(1, L.daysUntil(sun, 1)); assertEquals(6, L.daysUntil(sun + 1, 7))
    }
}
