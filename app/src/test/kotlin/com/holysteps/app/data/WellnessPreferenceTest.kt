package com.holysteps.app.data

import org.junit.Assert.*
import org.junit.Test

class WellnessPreferenceTest {
    private val code = "0123456789ABCDEFGHJKMNPQ"
    @Test fun noProfileNeverSendsADefault() {
        assertNull(WellnessPreference.encode("test-1", code, UserGender.UNSET))
        assertNull(WellnessPreference.decode("test-1", code, ""))
    }

    @Test fun restoresOnlyTheMatchingAccountChoice() {
        for (gender in listOf(UserGender.MALE, UserGender.FEMALE)) {
            val encoded = requireNotNull(WellnessPreference.encode("test-1", code, gender))
            assertEquals(44, encoded.length)
            assertEquals(gender, WellnessPreference.decode("test-1", code, encoded))
            assertNull(WellnessPreference.decode("test-2", code, encoded))
            assertNull(WellnessPreference.decode("test-1", code.reversed(), encoded))
        }
    }
}
