package com.holysteps.app

import com.holysteps.app.data.*
import com.holysteps.app.ui.screens.asksCycleInSetup
import com.holysteps.app.ui.screens.setupPlans
import com.holysteps.app.ui.screens.forProfile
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
    @Test fun explicitProfileKeepsTheChosenWellnessFocusConsistent() {
        val women = listOf(Persona.FITNESS, Persona.CYCLE)
        val men = listOf(Persona.FITNESS, Persona.MENS_HEALTH)
        assertEquals(women, men.forProfile(UserGender.FEMALE))
        assertEquals(men, women.forProfile(UserGender.MALE))
        assertEquals(men, men.forProfile(null))
        assertEquals(women, (women + Persona.MENS_HEALTH).forProfile(UserGender.FEMALE))
        assertTrue(asksCycleInSetup(UserGender.FEMALE, men.forProfile(UserGender.FEMALE), false))
        assertFalse(asksCycleInSetup(UserGender.MALE, women.forProfile(UserGender.MALE), false))
        val other = listOf(Persona.FITNESS, Persona.FAITH)
        assertEquals(other, other.forProfile(UserGender.FEMALE))
        assertEquals(other, other.forProfile(UserGender.MALE))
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
