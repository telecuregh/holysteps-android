package com.holysteps.app

import com.holysteps.app.data.Fertility
import org.junit.Assert.*
import org.junit.Test

class FertilityTest {
    @Test fun windowPeaksAroundOvulation() {
        val w = Fertility.window("2026-11-20")
        assertEquals(7, w.size)
        assertEquals("2026-11-15", w.first().date)
        assertEquals(Fertility.Level.PEAK, w.first { it.offset == 0 }.level)
        assertTrue(w.first { it.offset == -1 }.chance > w.first { it.offset == -5 }.chance)
        assertEquals(0.0, Fertility.today("2026-11-20", "2026-11-30").chance, 0.0)
        assertEquals(Fertility.Level.LOW, Fertility.today("2026-11-20", "2026-11-30").level)
    }

    @Test fun ovulationTestMovesEstimateOnlyWhenNear() {
        assertEquals("2026-11-24", Fertility.ovulationFrom("2026-11-20", setOf("2026-11-23")))
        assertEquals("2026-11-20", Fertility.ovulationFrom("2026-11-20", setOf("2026-10-01")))
        assertEquals("2026-11-20", Fertility.ovulationFrom("2026-11-20", emptySet()))
    }
}
