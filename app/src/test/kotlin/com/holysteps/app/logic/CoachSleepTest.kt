package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

/** The sleep answer on the Adaptive Coach screen has to change the plan, not only the wording around it. */
class CoachSleepTest {
    private fun input(sleepRated: String) = CoachInput(
        gender = UserGender.MALE, lifeStage = LifeStage.CYCLING, cyclePhase = null, cycleDay = 1, cycleLength = 28,
        mensPhase = MensPhase.entries.first(), dayOfWeek = Calendar.TUESDAY, hour = 9, checkIn = null,
        symptomsToday = emptySet(), daySeed = 1, sleepRated = sleepRated
    )

    @Test fun poorSleepOnTheCoachScreenTurnsAHighDayDownToSteady() {
        val (zone, reasons) = adjustedZone(EnergyZone.HIGH, input("poor"))
        assertEquals(EnergyZone.STEADY, zone)
        assertTrue(reasons.any { it.contains("Poor sleep") })
    }

    @Test fun okayOrGreatSleepLeavesTheDayAlone() {
        assertEquals(EnergyZone.HIGH, adjustedZone(EnergyZone.HIGH, input("okay")).first)
        assertEquals(EnergyZone.HIGH, adjustedZone(EnergyZone.HIGH, input("great")).first)
        assertEquals(EnergyZone.HIGH, adjustedZone(EnergyZone.HIGH, input("")).first)
    }

    @Test fun poorSleepNeverTurnsAGentleDayUp() {
        assertEquals(EnergyZone.LOW, adjustedZone(EnergyZone.LOW, input("poor")).first)
    }
}
