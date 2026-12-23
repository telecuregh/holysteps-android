package com.holysteps.app

import com.holysteps.app.data.LivingHome
import com.holysteps.app.ui.screens.chooseHolyStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HolyStepCardTest {
    private fun step(kind: LivingHome.StepKind, done: Boolean = false) = LivingHome.Step(
        kind, "", kind.name, "", done, kind.name.lowercase()
    )

    private val four = LivingHome.StepKind.entries.map(::step)
    @Test fun personalProgress() {
        val prayer = four.map { it.copy(done = it.kind == LivingHome.StepKind.FAITH) }
        assert(LivingHome.encouragement(prayer, 82, true).contains("82"))
        assert(!LivingHome.encouragement(prayer, 82, false).contains("prayer"))
        assert(LivingHome.encouragement(four.map { it.copy(done = true) }, 0, false).contains("tomorrow"))
    }

    @Test fun routineUsesOnlyPendingStepsAndRespectsCare() {
        val walk = step(LivingHome.StepKind.MOVE).copy(route = "walk")
        val steps = listOf(step(LivingHome.StepKind.CARE), walk)
        val habits = listOf("move:walk")
        assertEquals(walk, chooseHolyStep(steps, 18, false, habits))
        assertEquals(steps.first(), chooseHolyStep(steps, 8, true, habits))
        assertNull(chooseHolyStep(listOf(walk.copy(done = true)), 8, false, habits))
    }

    @Test fun morningStartsWithFaith() =
        assertEquals(LivingHome.StepKind.FAITH, chooseHolyStep(four, hour = 8, careFirst = false)?.kind)

    @Test fun middayLeadsWithMovement() =
        assertEquals(LivingHome.StepKind.MOVE, chooseHolyStep(four, hour = 13, careFirst = false)?.kind)

    @Test fun aHardDayLeadsWithCare() =
        assertEquals(LivingHome.StepKind.CARE, chooseHolyStep(four, hour = 8, careFirst = true)?.kind)

    @Test fun completedActionsAreSkipped() =
        assertEquals(LivingHome.StepKind.MOVE, chooseHolyStep(four.map { if (it.kind == LivingHome.StepKind.FAITH) it.copy(done = true) else it }, 8, false)?.kind)

    @Test fun nothingIsSuggestedAfterAllFourAreDone() =
        assertNull(chooseHolyStep(four.map { it.copy(done = true) }, 12, false))
}
