package com.holysteps.app

import com.holysteps.app.data.*
import com.holysteps.app.ui.screens.chipLabel
import com.holysteps.app.ui.screens.confirmsSwitch
import org.junit.Assert.*
import org.junit.Test

/** The Cycle tab's mode chips: labels, which switches ask first, and that the current mode maps back from settings. */
class CycleModeChipsTest {

    @Test fun onlyPregnantAndPostpartumAskFirst() {
        assertEquals(setOf(Season.PREGNANT, Season.POSTPARTUM), Season.values().filter { it.confirmsSwitch }.toSet())
    }

    @Test fun chipLabelsAreShortAndDistinct() {
        val labels = Season.values().map { it.chipLabel() }
        assertEquals(labels.size, labels.toSet().size)
        labels.forEach { assertTrue("Label too long for a chip: $it", it.length <= 20) }
        assertEquals("Trying to conceive", Season.CONCEIVE.chipLabel())
        assertEquals("Postpartum", Season.POSTPARTUM.chipLabel())
    }

    @Test fun currentModeComesFromTheSameSettingsAsProfile() {
        fun st(goal: CycleGoal, stage: LifeStage = LifeStage.CYCLING) = AppState(user = UserProfile(cycleGoal = goal, lifeStage = stage))
        assertEquals(Season.PREGNANT, st(CycleGoal.PREGNANT).season())
        assertEquals(Season.POSTPARTUM, st(CycleGoal.POSTPARTUM).season())
        assertEquals(Season.CONCEIVE, st(CycleGoal.CONCEIVE).season())
        assertEquals(Season.PERIODS, st(CycleGoal.SYMPTOMS).season())
        assertEquals(Season.PERIMENOPAUSE, st(CycleGoal.SYMPTOMS, LifeStage.PERIMENOPAUSE).season())
    }

    @Test fun pregnancyAndPostpartumNeverDescribeAMenstrualPhase() {
        fun st(goal: CycleGoal) = AppState(
            user = UserProfile(
                gender = UserGender.FEMALE,
                cycleGoal = goal,
                lastPeriodStart = "2026-11-01"
            )
        )

        assertTrue(st(CycleGoal.PREGNANT).bodyRhythmLabel().startsWith("Pregnancy"))
        assertEquals("Postpartum recovery", st(CycleGoal.POSTPARTUM).bodyRhythmLabel())
        assertFalse(st(CycleGoal.PREGNANT).bodyRhythmLabel().contains("phase", ignoreCase = true))
        assertFalse(st(CycleGoal.POSTPARTUM).bodyRhythmLabel().contains("phase", ignoreCase = true))
    }
}
