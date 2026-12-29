package com.holysteps.app

import com.holysteps.app.data.*
import com.holysteps.app.ui.screens.asksCycleInSetup
import com.holysteps.app.ui.screens.setupPlans
import org.junit.Assert.*
import org.junit.Test

class SetupInterestTest {
    @Test fun onlyAskRelevantQuestions() {
        for (interests in listOf(listOf(Persona.FITNESS), listOf(Persona.FAITH), listOf(Persona.FITNESS, Persona.FAITH))) {
            assertFalse(asksCycleInSetup(UserGender.FEMALE, interests, false))
        }
        val both = listOf(Persona.CYCLE, Persona.FITNESS)
        assertTrue(asksCycleInSetup(UserGender.FEMALE, both, false))
        assertFalse(asksCycleInSetup(UserGender.FEMALE, both, true))
        assertFalse(asksCycleInSetup(UserGender.MALE, both, false))
        assertFalse(asksCycleInSetup(null, both, false))
    }
    @Test fun respectExplicitFocusAndOrder() {
        for (gender in listOf(UserGender.FEMALE, UserGender.MALE)) {
            val profile = UserProfile(gender = gender, contentMode = ContentMode.WELLNESS)
            assertEquals(listOf(Plan.FITNESS), profile.setupPlans(listOf(Persona.FITNESS)))
            assertEquals(listOf(Plan.FITNESS), profile.setupPlans(listOf(Persona.FAITH, Persona.FITNESS)))
            val both = listOf(Persona.FITNESS, Persona.CYCLE, Persona.MENS_HEALTH)
            assertEquals(listOf(Plan.FITNESS, if (gender == UserGender.FEMALE) Plan.CYCLE else Plan.WELLNESS), profile.setupPlans(both))
        }
    }
}
