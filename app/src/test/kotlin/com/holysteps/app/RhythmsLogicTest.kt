package com.holysteps.app

import com.holysteps.app.data.RhythmsLogic
import com.holysteps.app.data.RhythmsLogic.Event
import com.holysteps.app.data.RhythmsLogic.Pattern
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class RhythmsLogicTest {
    private val zone = ZoneId.of("America/New_York")
    private val today = LocalDate.of(2026, 11, 21)   // a Saturday
    private fun at(daysAgo: Int, h: Int, m: Int) = today.minusDays(daysAgo.toLong()).atStartOfDay(zone).plusMinutes((h * 60 + m).toLong()).toInstant().toEpochMilli()
    private val now = at(0, 17, 50)

    @Test fun circularMeanAcrossMidnight() {
        // 11:30 PM and 12:30 AM average to midnight, not noon.
        val (m, r) = RhythmsLogic.circularMean(listOf(23 * 60 + 30, 30))
        assertEquals(0, RhythmsLogic.circDist(m, 0))
        assertTrue(r > 0.99)
        assertEquals(60, RhythmsLogic.circDist(23 * 60 + 30, 30))
    }

    @Test fun findsAnEveningWalk() {
        val ev = (1..20).map { Event("move:walk", at(it, 18, (it % 5) * 4)) }
        val r = RhythmsLogic.routines(ev, now, zone).single()
        assertTrue(RhythmsLogic.circDist(r.minute, 18 * 60 + 8) <= 10)
        assertEquals(20, r.days)
        assertTrue(r.spreadMin < 20)
        assertEquals(Pattern.EVERY_DAY, r.pattern)
    }

    @Test fun tooFewDaysOrTooScatteredIsNotARoutine() {
        assertTrue(RhythmsLogic.routines((1..5).map { Event("open:journal", at(it, 21, 0)) }, now, zone).isEmpty())
        val scattered = (1..20).map { Event("open:journal", at(it, (it * 7) % 24, 0)) }
        assertTrue(RhythmsLogic.routines(scattered, now, zone).isEmpty())
    }

    @Test fun morningAndEveningAreTwoRoutines() {
        val ev = (1..14).flatMap { listOf(Event("open:prayer_list", at(it, 6, 45)), Event("open:prayer_list", at(it, 21, 30))) }
        val rs = RhythmsLogic.routines(ev, now, zone)
        assertEquals(2, rs.size)
        assertTrue(rs.any { RhythmsLogic.circDist(it.minute, 6 * 60 + 45) <= 5 })
        assertTrue(rs.any { RhythmsLogic.circDist(it.minute, 21 * 60 + 30) <= 5 })
    }

    @Test fun weekdayRoutines() {
        val ev = (1..27).filter { today.minusDays(it.toLong()).dayOfWeek.value <= 5 }.map { Event("open:devotional", at(it, 7, 15)) }
        assertEquals(Pattern.WEEKDAYS, RhythmsLogic.routines(ev, now, zone).single().pattern)
    }

    @Test fun suggestsWhatsDueAndNotDone() {
        val ev = (1..20).map { Event("move:walk", at(it, 18, 0)) }
        val rs = RhythmsLogic.routines(ev, now, zone)
        assertEquals(1, RhythmsLogic.now(rs, ev, now, emptySet(), zone).size)                       // 5:50 PM, walk usually 6
        assertTrue(RhythmsLogic.now(rs, ev + Event("move:walk", at(0, 17, 40)), now, emptySet(), zone).isEmpty())   // already walked
        assertTrue(RhythmsLogic.now(rs, ev, at(0, 9, 0), emptySet(), zone).isEmpty())              // morning: not yet
        assertTrue(RhythmsLogic.now(rs, ev, now, setOf(rs.single().id), zone).isEmpty())          // forgotten
    }

    @Test fun sleepAndRoundTrip() {
        val nights = (1..10).map { at(it, 23, 30) to at(it - 1, 6, 50) }
        val s = RhythmsLogic.sleep(nights, now, zone)!!
        assertTrue(RhythmsLogic.circDist(s.bedMinute, 23 * 60 + 30) <= 1)
        assertTrue(RhythmsLogic.circDist(s.wakeMinute, 6 * 60 + 50) <= 1)
        val ev = listOf(Event("open:sanctuary/psalm_23", 5L), Event("move:walk", 9L))
        assertEquals(ev, RhythmsLogic.parse(RhythmsLogic.serialize(ev)))
        assertEquals("6:05 PM", RhythmsLogic.clock(18 * 60 + 5))
        assertEquals("12:00 AM", RhythmsLogic.clock(0))
    }
}
