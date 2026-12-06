package com.holysteps.app.logic

import com.holysteps.app.data.BloodPressure
import com.holysteps.app.data.BodyBasics
import com.holysteps.app.data.DoctorSummary
import com.holysteps.app.data.HealthHelper
import com.holysteps.app.data.MensPhase
import com.holysteps.app.data.MensReadiness
import com.holysteps.app.data.Programs
import com.holysteps.app.data.ProgramKind
import com.holysteps.app.data.CyclePhase
import com.holysteps.app.data.SeasonDates
import com.holysteps.app.data.StepGoalAdvice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

/** Men's readiness from his own data, the adaptive step goal, cycle-phase copy and the doctor summary's new sections. */
class HealthFixesTest {
    @Test fun mensModeFollowsHisDataNotTheWeekday() {
        assertEquals(MensPhase.PEAK, MensReadiness.read(MensReadiness.Input(sleepMin = 480, rhr = 55, rhrBaseline = 58)).phase)
        assertEquals(MensPhase.REST, MensReadiness.read(MensReadiness.Input(sleepMin = 320)).phase)
        assertEquals(MensPhase.RESET, MensReadiness.read(MensReadiness.Input(sleepMin = 320, rhr = 66, rhrBaseline = 58)).phase)
        // One engine (Readiness): a big day on its own is a steady day; with a short night it's a rest day.
        assertEquals(MensPhase.BUILD, MensReadiness.read(MensReadiness.Input(stepsYesterday = 18000, stepsAvg7 = 8000)).phase)
        assertEquals(MensPhase.RESET, MensReadiness.read(MensReadiness.Input(stepsYesterday = 18000, stepsAvg7 = 8000, sleepMin = 320)).phase)
        assertEquals(MensPhase.RESET, MensReadiness.read(MensReadiness.Input(hrv = 30, hrvBaseline = 50, sleepRated = "poor")).phase)
        val none = MensReadiness.read(MensReadiness.Input())
        assertEquals(MensPhase.BUILD, none.phase)
        assertFalse(none.hasData)
        val words = MensPhase.values().joinToString(" ") { it.tip + it.label }.lowercase()
        assertFalse("hormone" in words || "testosterone" in words || "in your week" in words)
    }

    @Test fun stepGoalComesFromHerOwnWeekAndStopsAt7000() {
        val today = "2026-12-05"
        fun hist(vararg s: Int) = s.mapIndexed { i, n -> SeasonDates.plusDays(today, -(i + 1)) to n }.toMap()
        assertNull(StepGoalAdvice.advise(hist(4000, 4000, 4000), today, 8000))          // not enough days yet
        val low = StepGoalAdvice.advise(hist(4000, 4200, 3900, 4100, 4050, 3800, 4300), today, 8000)!!
        assertEquals(4050, low.usual)
        assertEquals(5500, low.suggested)                                               // usual + ~1,000, rounded up
        assertEquals(7000, StepGoalAdvice.advise(hist(6500, 6600, 6400, 6700, 6550), today, 10000)!!.suggested)
        assertEquals(9000, StepGoalAdvice.advise(hist(9100, 9300, 9000, 9200, 9400), today, 10000)!!.suggested)
        assertNull(StepGoalAdvice.advise(hist(6500, 6600, 6400, 6700, 6550), today, 7000)) // already the advice
    }

    @Test fun cyclePhaseNeverMakesTheWorkoutHarder() {
        listOf(CyclePhase.FOLLICULAR, CyclePhase.OVULATION).forEach { ph ->
            val (tune, note) = Programs.tuneFor(ProgramKind.STRENGTH, true, ph, premenstrual = false, takeEasy = false)
            assertEquals(Programs.Tune.NORMAL, tune)
            assertFalse(note.orEmpty().contains("strongest"))
        }
    }

    @Test fun summaryHasHomeBloodPressureByProtocol() {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.of(2026, 12, 5, 21, 0).atZone(zone).toInstant().toEpochMilli()
        val readings = (1..7).flatMap { d ->
            val day = LocalDateTime.of(2026, 12, 5, 0, 0).minusDays((d - 1).toLong())
            listOf(
                BloodPressure.Reading(day.withHour(7).atZone(zone).toInstant().toEpochMilli(), 132, 84),
                BloodPressure.Reading(day.withHour(7).withMinute(1).atZone(zone).toInstant().toEpochMilli(), 128, 82),
                BloodPressure.Reading(day.withHour(19).atZone(zone).toInstant().toEpochMilli(), 124, 78),
            )
        }
        val lines = DoctorSummary.bloodPressureLines(readings, emptyList(), emptyList(), now)
        assertTrue(lines.any { it.startsWith("7-day home average: 127/81 mmHg from 14 sittings") })
        assertTrue(lines.any { it.startsWith("Morning average (7 days): 130/83") })
        assertTrue(lines.any { it.startsWith("Evening average (7 days): 124/78") })
        assertTrue(lines.any { it == "Sittings in the last 7 days: 7 of 7 mornings, 7 of 7 evenings" })
        assertTrue(DoctorSummary.bloodPressureLines(emptyList(), emptyList(), emptyList(), now).isEmpty())
    }

    @Test fun summaryNumbersAndDoseLevelAdherence() {
        val nums = DoctorSummary.numberLines(listOf(
            BodyBasics.Reading("2026-11-01", BodyBasics.NumberKind.WEIGHT, 182.0),
            BodyBasics.Reading("2026-12-01", BodyBasics.NumberKind.WEIGHT, 179.5),
            BodyBasics.Reading("2026-11-20", BodyBasics.NumberKind.A1C, 5.9),
        ))
        assertTrue(nums.any { it.startsWith("Weight: 179.5 lb on Dec 1 (down 2.5 since Nov 1)") })
        assertTrue(nums.any { it.startsWith("A1C: 5.9 %") })
        // Twice a day, taken once a day for 10 days: 50%, not "taken every day".
        val med = HealthHelper.Medicine("m1", "Metformin", listOf(8 * 60, 20 * 60))
        val taken = (0 until 10).map { HealthHelper.Taken("m1", SeasonDates.plusDays("2026-11-26", it), 8 * 60) }
        assertTrue(DoctorSummary.adherenceText(med, taken, "2026-11-06", "2026-12-05").startsWith("10 of 20 scheduled doses marked taken (50%)"))
    }

    /** The Men "Today" ring and the Insights readiness card are one engine: same inputs, same answer. */
    @Test fun oneReadinessEngineForTheRingAndTheCard() {
        val inputs = listOf(
            com.holysteps.app.data.Readiness.Input(480, null, 55, 58, 3000, 8000, false, 0, 0, 4),
            com.holysteps.app.data.Readiness.Input(300, null, 66, 58, null, 8000, false, 0, 3, 2),
            com.holysteps.app.data.Readiness.Input(null, "poor", null, null, null, 8000, false, 0, 0, null),
            com.holysteps.app.data.Readiness.Input(420, null, null, null, 9000, 8000, false, 0, 0, 3, hrv = 30, hrvBaseline = 50),
        )
        inputs.forEach { i ->
            val card = com.holysteps.app.data.Readiness.score(i)!!
            val ring = MensReadiness.read(i)
            assertEquals(card.label, ring.phase, com.holysteps.app.data.Readiness.phaseFor(card))
            assertEquals(card.reasons, ring.reasons)
        }
        // Drinks and the phone's own sleep estimate count in both.
        val drank = com.holysteps.app.data.Readiness.score(com.holysteps.app.data.Readiness.Input(480, null, null, null, null, 8000, false, 0, 3, null, sleepEstimated = true))!!
        assertTrue(drank.reasons.any { "3 drinks" in it })
        assertTrue(drank.reasons.any { "estimated" in it })
    }
}
