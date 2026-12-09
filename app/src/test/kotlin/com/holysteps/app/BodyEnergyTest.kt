package com.holysteps.app

import com.holysteps.app.data.AppState
import com.holysteps.app.data.BodyEnergy
import com.holysteps.app.data.BodyEnergy.Condition
import com.holysteps.app.data.BodyEnergy.Day
import com.holysteps.app.data.SeasonDates
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.bodyAdjust
import com.holysteps.app.data.todayStepTarget
import com.holysteps.app.data.todayString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BodyEnergyTest {
    private val today = "2026-11-20"
    private fun d(back: Int) = SeasonDates.plusDays(today, -back)

    @Test fun flareEmptyEnergyAndSeverePainAreRestDays() {
        assertTrue(BodyEnergy.adjust(Day(today, flare = true)).rest)
        assertTrue(BodyEnergy.adjust(Day(today, energy = 1)).rest)
        assertTrue(BodyEnergy.adjust(Day(today, energy = 4, pain = 5)).rest)
        assertEquals(setOf(d(1), d(3)), BodyEnergy.restDays(listOf(Day(d(1), flare = true), Day(d(2), energy = 3), Day(d(3), energy = 1))))
    }

    @Test fun lowDaysEaseTheGoalAndGoodDaysDoNot() {
        assertEquals(0.6, BodyEnergy.adjust(Day(today, energy = 2)).multiplier, 1e-9)
        assertEquals(0.85, BodyEnergy.adjust(Day(today, energy = 3)).multiplier, 1e-9)
        assertEquals(1.0, BodyEnergy.adjust(Day(today, energy = 4, pain = 2, sleep = 4)).multiplier, 1e-9)
        assertEquals(0.6, BodyEnergy.adjust(Day(today, energy = 4, pain = 4)).multiplier, 1e-9)
        assertEquals(0.85, BodyEnergy.adjust(Day(today, energy = 5, sleep = 1)).multiplier, 1e-9)
        // Bad pain on a low-energy day doesn't stack below 60%.
        assertEquals(0.6, BodyEnergy.adjust(Day(today, energy = 2, pain = 4)).multiplier, 1e-9)
        assertEquals(BodyEnergy.Adjust.NONE, BodyEnergy.adjust(null))
        assertEquals(BodyEnergy.Adjust.NONE, BodyEnergy.adjust(Day(today)))
    }

    @Test fun stepGoalFollowsTodaysLog() {
        val t = todayString()
        val base = AppState(user = UserProfile(stepGoal = 8000), bodyConditions = setOf(Condition.ARTHRITIS))
        val normal = base.todayStepTarget()
        val flare = base.copy(bodyDays = listOf(Day(t, flare = true)))
        assertEquals(0, flare.todayStepTarget())
        val low = base.copy(bodyDays = listOf(Day(t, energy = 2)))
        assertTrue(low.todayStepTarget() < normal)
        // Tracker off: the log is ignored.
        val off = flare.copy(bodyConditions = emptySet())
        assertFalse(off.bodyAdjust().rest)
        assertEquals(normal, off.todayStepTarget())
    }

    @Test fun roundTripsAndCleansStorage() {
        val day = Day(today, 3, 2, 4, 5, true, setOf("hot_flash", "joint_pain"), 6, 30, true, "Bad night | woke ~3\nam")
        val back = BodyEnergy.parse(BodyEnergy.serialize(listOf(day))).single()
        assertEquals(day.copy(note = "Bad night woke 3 am"), back)
        val none = BodyEnergy.parse(BodyEnergy.serialize(listOf(Day(today, energy = 2)))).single()
        assertEquals(-1, none.hotFlashes); assertEquals(-1, none.stiffMinutes); assertNull(none.dose)
        // Junk rows, bad dates and bad symptom ids are dropped; one entry per day.
        val parsed = BodyEnergy.parse("junk|2026-1-1~1~1~1~1~0|$today~9~9~9~9~1~ok,BAD ID,<x>~999~-5~1~x|$today~1~1~1~1~0")
        assertEquals(1, parsed.size)
        assertEquals(5, parsed[0].energy)
        assertEquals(setOf("ok"), parsed[0].symptoms)
        assertEquals(BodyEnergy.MAX_HOT_FLASHES, parsed[0].hotFlashes)
        assertEquals(-1, parsed[0].stiffMinutes)
        assertEquals(setOf(Condition.THYROID, Condition.MENOPAUSE), BodyEnergy.parseConditions("thyroid,nope,menopause"))
        assertEquals("menopause,thyroid", BodyEnergy.serializeConditions(setOf(Condition.THYROID, Condition.MENOPAUSE)))
    }

    @Test fun doseTime() {
        assertEquals(7 to 5, BodyEnergy.parseTime("07:05"))
        assertNull(BodyEnergy.parseTime("24:00"))
        assertNull(BodyEnergy.parseTime(""))
        assertEquals("21:30", BodyEnergy.formatTime(21, 30))
    }

    @Test fun trendAveragesOnlyRatedValues() {
        val days = listOf(Day(d(0), energy = 2, pain = 4, symptoms = setOf("hot_flash"), hotFlashes = 6, dose = true),
            Day(d(1), energy = 4, pain = 0, flare = true, symptoms = setOf("hot_flash", "night_sweat"), hotFlashes = 2, dose = false),
            Day(d(40), energy = 1))
        val t = BodyEnergy.trend(days, today, 30, setOf(Condition.MENOPAUSE))
        assertEquals(2, t.logged)
        assertEquals(3.0, t.energy!!, 1e-9)
        assertEquals(4.0, t.pain!!, 1e-9)
        assertNull(t.sleep)
        assertEquals(1, t.flareDays)
        assertEquals(4.0, t.hotFlashesPerDay!!, 1e-9)
        assertEquals(2, t.doseLogged); assertEquals(1, t.doseTaken)
        assertEquals("Hot flashes" to 2, t.topSymptoms.first())
        assertEquals(listOf(0, 4, 2), BodyEnergy.series(days, today, 3) { it.energy })
    }

    @Test fun findsHotFlashSleepPattern() {
        val days = (1..12).map { back ->
            val many = back % 2 == 0
            Day(d(back), sleep = 0, hotFlashes = if (many) 7 else 1)
        }.map { day ->
            // The next morning's sleep is poor after a day with many hot flashes.
            day
        } + (0..11).map { back -> Day(d(back), sleep = if ((back + 1) % 2 == 0) 2 else 4) }
        val merged = days.groupBy { it.date }.map { (_, v) -> v.reduce { a, b -> a.copy(sleep = maxOf(a.sleep, b.sleep), hotFlashes = maxOf(a.hotFlashes, b.hotFlashes)) } }
        val p = BodyEnergy.patterns(merged, emptyMap(), today)
        assertTrue(p.joinToString(), p.any { it.startsWith("After days with 4 or more hot flashes") && it.contains("2.0") && it.contains("4.0") })
    }

    @Test fun findsFlaresAfterBigDays() {
        val steps = mutableMapOf<String, Int>()
        val days = mutableListOf<Day>()
        for (back in 3..40) {
            val big = back % 5 == 0
            steps[d(back)] = if (big) 12000 else 5000
            days += Day(d(back), energy = 3, pain = 2)
        }
        // Each big day is followed by a flare the next day.
        val withFlares = days.map { day -> if (steps[SeasonDates.plusDays(day.date, -1)] == 12000) day.copy(flare = true) else day }
        val p = BodyEnergy.patterns(withFlares, steps, today)
        assertTrue(p.joinToString(), p.any { it.startsWith("A flare or bad pain followed 100%") })
        val report = BodyEnergy.report(withFlares, setOf(Condition.CHRONIC_PAIN), steps, today, 30, "Ama")
        assertTrue(report.startsWith("Body & energy log for Ama"))
        assertTrue(report.contains("Tracking: Chronic pain"))
        assertTrue(report.contains("Patterns in this log"))
        assertTrue(report.endsWith("Not a medical record or a diagnosis."))
    }

    @Test fun everyConditionHasTipsAndChipsAndVersesAreKjv() {
        Condition.values().forEach { c ->
            assertTrue(BodyEnergy.tips(c).isNotEmpty())
            assertTrue(c.symptoms.isNotEmpty())
            assertEquals(c.symptoms.size, c.symptoms.map { it.id }.toSet().size)
            c.symptoms.forEach { assertTrue(it.id, Regex("[a-z_]{1,30}").matches(it.id)) }
        }
        assertTrue(BodyEnergy.VERSES.any { it.ref == "Isaiah 40:31" && it.text.endsWith("they shall walk, and not faint.") })
        assertTrue(BodyEnergy.VERSES.all { it.text.isNotBlank() })
    }
}
