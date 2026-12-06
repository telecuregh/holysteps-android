package com.holysteps.app.logic

import com.holysteps.app.data.ROUTINES
import com.holysteps.app.ui.art.Moves
import com.holysteps.app.ui.art.motionForStep
import com.holysteps.app.ui.art.recordedVideoKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Rule: an exercise with no recorded trainer video is not offered in any workout. */
class TrainerVideoRuleTest {
    @Test fun everyWorkoutStepHasARecordedVideo() {
        val without = ROUTINES.flatMap { r -> r.steps.filter { recordedVideoKey(it.name, it.isRest) == null }.map { "${r.id}: ${it.name}" } }
        assertTrue("Steps with no recorded video (remove them or record the clip): $without", without.isEmpty())
    }

    @Test fun standingTwistIsTheStandingMove() {
        assertEquals(Moves.TORSO_TWIST, motionForStep("Standing twist — left"))
        assertEquals(Moves.TORSO_TWIST, motionForStep("Standing twist"))
        assertEquals(Moves.SUPINE_TWIST, motionForStep("Lying twist"))
    }
}
