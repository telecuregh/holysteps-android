package com.holysteps.app.data
import org.junit.Assert.*
import org.junit.Test
class CoachNextStepTest {
    @Test fun changesWithCheckIn() {
        assertEquals("base", coachNextStep("", 0, "base"))
        assertFalse(coachNextStep("poor", 0, "base").contains("base"))
        assertNotEquals(coachNextStep("great", 0, "base"), coachNextStep("great", 1, "base"))
        assertNotEquals(coachNextStep("okay", 1, "base"), coachNextStep("okay", 2, "base"))
    }
}
