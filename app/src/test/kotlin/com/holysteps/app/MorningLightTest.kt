package com.holysteps.app

import com.holysteps.app.data.MorningLight
import org.junit.Assert.assertEquals
import org.junit.Test

class MorningLightTest {
    @Test fun levels() {
        assertEquals(MorningLight.Level.INDOOR, MorningLight.levelFor(400f))
        assertEquals(MorningLight.Level.DIM, MorningLight.levelFor(5_000f))
        assertEquals(MorningLight.Level.BRIGHT, MorningLight.levelFor(20_000f))
        assertEquals(MorningLight.Level.SUN, MorningLight.levelFor(80_000f))
    }

    @Test fun streakAndWakeDays() {
        val days = setOf("2026-11-10", "2026-11-11", "2026-11-12")
        assertEquals(3, MorningLight.streak(days, "2026-11-12"))
        assertEquals(3, MorningLight.streak(days, "2026-11-13"))
        assertEquals(0, MorningLight.streak(days, "2026-11-15"))
        assertEquals(setOf("2026-11-11", "2026-11-12", "2026-11-13"), MorningLight.wakeDaysAfter(days))
    }
}
