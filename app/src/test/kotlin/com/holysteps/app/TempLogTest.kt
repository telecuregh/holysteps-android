package com.holysteps.app

import com.holysteps.app.data.TempLog
import com.holysteps.app.data.TempLog.Age
import com.holysteps.app.data.TempLog.Level
import com.holysteps.app.data.TempLog.Site
import org.junit.Assert.*
import org.junit.Test

class TempLogTest {
    private val h = 3_600_000L
    private fun e(f: Double, site: Site = Site.RECTAL, age: Age = Age.ADULT, at: Long = 100 * h, who: String = TempLog.ME) = TempLog.Entry(at, f, site, age, who)

    @Test fun feverLineDependsOnSite() {
        assertTrue(TempLog.isFever(e(100.4)))
        assertFalse(TempLog.isFever(e(100.3)))
        assertTrue(TempLog.isFever(e(100.0, Site.ORAL)))
        assertTrue(TempLog.isFever(e(99.0, Site.ARMPIT)))
    }

    @Test fun youngBabies() {
        assertEquals(Level.CALL_NOW, TempLog.assess(e(100.4, age = Age.UNDER_3M), emptyList()).level)
        assertEquals(Level.CALL_DOCTOR, TempLog.assess(e(99.2, Site.ARMPIT, Age.UNDER_3M), emptyList()).level)   // re-check rectally
        assertEquals(Level.CALL_NOW, TempLog.assess(e(97.2, age = Age.UNDER_3M), emptyList()).level)            // low temperature
        assertEquals(Level.NORMAL, TempLog.assess(e(98.6, age = Age.UNDER_3M), emptyList()).level)
    }

    @Test fun olderBabiesAndChildren() {
        assertEquals(Level.FEVER, TempLog.assess(e(100.8, age = Age.M3_6), emptyList()).level)
        assertEquals(Level.CALL_DOCTOR, TempLog.assess(e(101.0, age = Age.M3_6), emptyList()).level)
        assertEquals(Level.FEVER, TempLog.assess(e(102.5, age = Age.M6_24), emptyList()).level)
        assertEquals(Level.CALL_DOCTOR, TempLog.assess(e(103.0, age = Age.M6_24), emptyList()).level)
        // Under 2: a fever lasting more than 24 hours.
        val first = e(101.0, age = Age.M6_24, at = 70 * h)
        assertEquals(Level.CALL_DOCTOR, TempLog.assess(e(101.0, age = Age.M6_24), listOf(first)).level)
        // A normal reading in between ends the episode.
        assertEquals(Level.FEVER, TempLog.assess(e(101.0, age = Age.M6_24), listOf(first, e(98.6, age = Age.M6_24, at = 80 * h))).level)
    }

    @Test fun adults() {
        assertEquals(Level.FEVER, TempLog.assess(e(101.5, Site.ORAL), emptyList()).level)
        assertEquals(Level.CALL_DOCTOR, TempLog.assess(e(103.0, Site.ORAL), emptyList()).level)
        assertEquals(Level.CALL_NOW, TempLog.assess(e(94.5, Site.ORAL), emptyList()).level)
        // Pregnant or in the year after birth: any fever is a CDC urgent warning sign.
        assertEquals(Level.CALL_NOW, TempLog.assess(e(100.4, Site.FOREHEAD), emptyList(), pregnantOrRecentBirth = true).level)
        assertEquals(Level.CHECK, TempLog.assess(e(120.0), emptyList()).level)
    }

    @Test fun nightTrend() {
        val base = (1..10).map { "2026-11-%02d".format(it) to 0.1 }
        assertNull(TempLog.trend(base.take(5)))
        assertFalse(TempLog.trend(base)!!.notable)
        assertTrue(TempLog.trend(base + ("2026-11-11" to 1.2))!!.notable)
    }

    @Test fun roundTrip() {
        val list = listOf(e(101.2, Site.EAR, Age.M6_24, who = "Ama"), e(98.4))
        assertEquals(list, TempLog.parse(TempLog.serialize(list)))
    }
}
