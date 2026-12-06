package com.holysteps.app.logic

import com.holysteps.app.data.SeasonDates
import com.holysteps.app.data.SeasonWalks
import com.holysteps.app.data.STEP_LENGTH_KM
import org.junit.Assert.*
import org.junit.Test

class SeasonWalksTest {
    private val advent = SeasonWalks.ADVENT_2026

    @Test fun adventRunsFromTheFirstSundayOfAdventToChristmasEve() {
        assertEquals("2026-11-29", advent.start)
        assertEquals("2026-12-24", advent.end)
        assertEquals(26, advent.dayCount)
        assertEquals("Sunday, November 29", SeasonDates.longDay(advent.start))
        assertEquals("Thursday, December 24", SeasonDates.longDay(advent.end))
        // Each Sunday of Advent starts a new week: hope, peace, joy, love.
        assertEquals(listOf("2026-12-06", "2026-12-13", "2026-12-20"), listOf(8, 15, 22).map { advent.dateOf(it) })
        assertTrue(listOf(1, 8, 15, 22).all { SeasonDates.longDay(advent.dateOf(it)).startsWith("Sunday") })
        assertEquals("Luke 2:11", advent.days.last().reference)
        assertTrue(advent.days.all { it.verse.length > 20 && it.reflection.isNotBlank() && it.prayer.endsWith("Amen.") && it.walk.isNotBlank() })
        assertEquals(advent.days.size, advent.days.map { it.reference }.toSet().size)
    }

    @Test fun datesWorkAcrossMonthsAndYears() {
        assertEquals("2026-12-01", SeasonDates.plusDays("2026-11-30", 1))
        assertEquals("2027-01-01", SeasonDates.plusDays("2026-12-31", 1))
        assertEquals("2028-02-29", SeasonDates.plusDays("2028-02-28", 1))
        assertEquals(0L, SeasonDates.epochDay("1970-01-01"))
        assertEquals(366, SeasonDates.daysBetween("2027-12-31", "2028-12-31"))
        for (d in listOf("2026-11-29", "2027-02-10", "1999-12-31")) assertEquals(d, SeasonDates.ofEpochDay(SeasonDates.epochDay(d)))
    }

    @Test fun itShowsThreeWeeksBeforeAndTwoAfter() {
        assertNull(SeasonWalks.current("2026-11-07"))
        assertEquals(advent, SeasonWalks.current("2026-11-08"))
        // Advent's own window: three weeks' notice, and about two weeks after Christmas Eve.
        assertFalse(advent.visible("2026-11-07"))
        assertTrue(advent.visible("2026-11-08"))
        assertTrue(advent.visible("2027-01-06"))
        assertFalse(advent.visible("2027-01-07"))
        // Home shows one walk: from Christmas Day the New Year walk (Jan 1-21) is coming, and a walk coming comes
        // before one that has ended.
        assertEquals(advent, SeasonWalks.current("2026-12-24"))
        assertEquals(SeasonWalks.NEW_YEAR_2027, SeasonWalks.current("2026-12-25"))
        assertEquals(0, advent.dayNumber("2026-11-28"))
        assertEquals(1, advent.dayNumber("2026-11-29"))
        assertEquals(26, advent.dayNumber("2026-12-24"))
    }

    @Test fun progressCountsOnlyTheSeasonsDaysOnce() {
        val history = mapOf("2026-11-28" to 20_000, "2026-11-29" to 8_000, "2026-11-30" to 5_000, "2026-12-01" to 3_000)
        val p = SeasonWalks.progress(advent, history, todaySteps = 4_000, today = "2026-12-01")
        // The day before doesn't count; today counts once, the larger of the two numbers.
        assertEquals((8_000 + 5_000 + 4_000) * STEP_LENGTH_KM, p.km, 1e-9)
        assertEquals(4_000 * STEP_LENGTH_KM, p.todayKm, 1e-9)
        assertEquals(3, p.dayNumber)
        assertEquals("Little Bethlehem", p.today?.title)
        assertEquals(advent.dailyKm * 3, p.plannedKm, 1e-9)
        assertEquals("Nazareth", p.near.name)
        assertFalse(p.arrived)
        val before = SeasonWalks.progress(advent, history, 9_000, "2026-11-20")
        assertEquals(0.0, before.km, 0.0)
        assertFalse(before.started)
    }

    @Test fun walkingTheWholeRoadArrivesInBethlehem() {
        val perDay = (advent.dailyKm / STEP_LENGTH_KM).toInt() + 50
        val history = (1..26).associate { advent.dateOf(it) to perDay }
        val p = SeasonWalks.progress(advent, history, 0, "2026-12-26")
        assertTrue(p.arrived && p.ended)
        assertEquals("Bethlehem", p.near.name)
        assertNull(p.next)
        assertEquals(1f, p.fraction)
    }

    @Test fun lentRunsFromAshWednesdayToHolySaturday() {
        val l = SeasonWalks.LENT_2027
        assertEquals(46, l.dayCount)
        assertEquals("2027-02-10", l.start)
        assertEquals("2027-03-27", l.end)
        assertEquals("Wednesday, February 10", SeasonDates.longDay(l.start))
        assertEquals("Palm Sunday", l.days[l.dayNumber("2027-03-21") - 1].title)
        assertEquals("Good Friday", l.days[l.dayNumber("2027-03-26") - 1].title)
        assertEquals("Sunday, March 21", SeasonDates.longDay("2027-03-21"))
        val e = SeasonWalks.EASTER_2027
        assertEquals(SeasonDates.plusDays(l.end, 1), e.start)
        assertEquals("Sunday, March 28", SeasonDates.longDay(e.start))
        assertEquals(7, e.dayCount)
        assertEquals("Jerusalem", l.stops.last().name)
        assertEquals(l.routeKm, l.stops.last().atKm, 0.0)
        assertEquals(e.routeKm, e.stops.last().atKm, 0.0)
    }

    @Test fun theRightWalkShowsThroughTheYear() {
        fun at(d: String) = SeasonWalks.current(d)?.id
        assertNull(at("2026-11-07"))
        assertEquals("advent_2026", at("2026-11-08"))            // three weeks' notice
        assertEquals("advent_2026", at("2026-12-01"))
        assertEquals("advent_2026", at("2026-12-24"))
        assertEquals("newyear_2027", at("2026-12-25"))           // coming next, announced since December 11
        assertEquals("newyear_2027", at("2027-01-01"))
        assertEquals("newyear_2027", at("2027-01-06"))           // under way beats Advent's celebration days
        assertEquals("newyear_2027", at("2027-01-21"))
        assertEquals("stress_week_2027", at("2027-01-22"))       // the nearer of the two coming (Lent is announced from Jan 20)
        assertEquals("stress_week_2027", at("2027-01-25"))
        assertEquals("stress_week_2027", at("2027-01-31"))
        assertEquals("lent_2027", at("2027-02-01"))
        assertEquals("lent_2027", at("2027-02-10"))
        assertEquals("lent_2027", at("2027-03-27"))
        assertEquals("easter_2027", at("2027-03-28"))
        assertEquals("easter_2027", at("2027-04-03"))
        assertEquals("easter_2027", at("2027-04-16"))            // two weeks to celebrate
        assertNull(at("2027-04-17"))
    }

    @Test fun theNewYearWalkAndStressToPeaceWeek() {
        val ny = SeasonWalks.NEW_YEAR_2027
        assertEquals("2027-01-01", ny.start)
        assertEquals("2027-01-21", ny.end)
        assertEquals(21, ny.dayCount)
        assertTrue(ny.visible("2026-12-11")); assertFalse(ny.visible("2026-12-10")); assertFalse(ny.visible("2027-01-22"))
        val sw = SeasonWalks.STRESS_WEEK_2027
        assertEquals("2027-01-25", sw.start)
        assertEquals("2027-01-31", sw.end)
        assertEquals(7, sw.dayCount)
        assertEquals("Monday, January 25", SeasonDates.longDay(sw.start))
        assertFalse(sw.visible("2027-02-01"))
        assertEquals(listOf("advent_2026", "newyear_2027", "stress_week_2027", "lent_2027", "easter_2027"), SeasonWalks.ALL.map { it.id })
    }

    @Test fun everyDayIsComplete() {
        for (w in SeasonWalks.ALL) {
            assertTrue(w.destination.isNotBlank() && w.fromTo.isNotBlank() && w.pitch.isNotBlank() && w.arriveBy.isNotBlank() && w.celebrate.isNotBlank())
            assertEquals(w.stops.map { it.atKm }.sorted(), w.stops.map { it.atKm })
            for ((i, d) in w.days.withIndex()) {
                val where = "${w.id} day ${i + 1}"
                assertTrue(where, d.title.isNotBlank() && d.reference.isNotBlank() && d.verse.isNotBlank() && d.reflection.isNotBlank() && d.prayer.isNotBlank() && d.walk.isNotBlank())
                assertTrue(where, d.prayer.trimEnd().endsWith("Amen."))
                assertFalse(where, d.reflection.contains("neighbour") || d.walk.contains("travelling"))
            }
            assertEquals(w.days.size, w.days.map { it.title }.toSet().size)
        }
    }

    @Test fun easterIsWorkedOutForEveryYear() {
        val western = mapOf(2026 to "2026-04-05", 2027 to "2027-03-28", 2028 to "2028-04-16", 2029 to "2029-04-01", 2030 to "2030-04-21", 2035 to "2035-03-25", 2038 to "2038-04-25")
        western.forEach { (y, d) -> assertEquals(d, com.holysteps.app.data.Liturgical.westernEaster(y)) }
        val orthodox = mapOf(2026 to "2026-04-12", 2027 to "2027-05-02", 2028 to "2028-04-16", 2029 to "2029-04-08", 2030 to "2030-04-28")
        orthodox.forEach { (y, d) -> assertEquals(d, com.holysteps.app.data.Liturgical.orthodoxEaster(y)) }
        assertEquals("2027-02-10", com.holysteps.app.data.Liturgical.lentStart(2027))
        assertEquals("2028-03-01", com.holysteps.app.data.Liturgical.lentStart(2028))
        assertEquals("2027-03-15", com.holysteps.app.data.Liturgical.lentStart(2027, orthodox = true))
        assertEquals("2027-05-16", com.holysteps.app.data.Liturgical.pentecost(2027))
        assertEquals("2026-11-29", com.holysteps.app.data.Liturgical.adventSunday(2026))
        assertEquals("2027-11-28", com.holysteps.app.data.Liturgical.adventSunday(2027))
        assertEquals("2028-12-03", com.holysteps.app.data.Liturgical.adventSunday(2028))
        assertEquals("2033-11-27", com.holysteps.app.data.Liturgical.adventSunday(2033))
    }

    @Test fun seasonsRunPastEaster2027() {
        for (y in 2027..2040) {
            val a = SeasonWalks.advent(y)
            assertEquals("$y-12-24", a.end)
            assertEquals("Born This Day", a.days.last().title)
            val l = SeasonWalks.lent(y)
            assertEquals(46, l.dayCount)
            assertEquals(SeasonDates.plusDays(com.holysteps.app.data.Liturgical.westernEaster(y), -1), l.end)
            assertEquals("Palm Sunday", l.days[39].title)
            val o = SeasonWalks.lent(y, orthodox = true)
            assertEquals(SeasonDates.plusDays(com.holysteps.app.data.Liturgical.orthodoxEaster(y), -1), o.end)
            assertEquals("Palm Sunday", o.days[41].title)
            assertEquals(SeasonDates.plusDays(o.end, 1), SeasonWalks.easter(y, orthodox = true).start)
            for (w in listOf(a, l, o, SeasonWalks.easter(y), SeasonWalks.newYear(y), SeasonWalks.stressWeek(y)))
                assertEquals(w, SeasonWalks.byId(w.id))
        }
        assertEquals("lent_2028", SeasonWalks.current("2028-03-10")?.id)
        assertEquals("advent_2027", SeasonWalks.current("2027-12-05")?.id)
        assertEquals("lent_orthodox_2027", SeasonWalks.current("2027-03-20", orthodox = true)?.id)
        assertEquals(SeasonWalks.ADVENT_2026.days.size, 26)
    }

    @Test fun threeHundredSixtyFiveDifferentVerses() {
        val v = com.holysteps.app.data.DAILY_VERSES
        assertEquals(365, v.size)
        assertEquals(365, v.map { it.reference }.toSet().size)
        assertEquals(365, v.map { it.text }.toSet().size)
        assertTrue(v.all { it.text.isNotBlank() && Regex("""^[1-3]? ?[A-Za-z ]+ \d+:\d+$""").matches(it.reference) })
    }
}
