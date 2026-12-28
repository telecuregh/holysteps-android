package com.holysteps.app.data
import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class TrainerRequestTest {
    @Test fun trainerSelectionUsesOnlyMatchingAssets() {
        assertTrue(Programs.loop(Programs.photo("SQUAT", UserGender.UNSET))!!.endsWith("/woman_3d/SQUAT.mp4"))
        assertTrue(Programs.loop(Programs.photo("PUSH_UP", UserGender.UNSET))!!.endsWith("/man_3d/PUSH_UP.mp4"))
        assertNull(Programs.photo("UNKNOWN", UserGender.UNSET))
        assertNull(Programs.loop(Programs.photo("PUSH_UP_DOWN", UserGender.MALE)))
        assertTrue(Programs.photo("CRUNCH", UserGender.MALE)!!.endsWith("/man_b/CRUNCH.jpg"))
        assertNull(Programs.loop(Programs.photo("CRUNCH", UserGender.MALE)))
        assertNull(Programs.photo("UNKNOWN", UserGender.FEMALE))
        val still = Programs.photo("PUSH_UP", UserGender.FEMALE)
        assertTrue(still!!.endsWith("/woman_a/PUSH_UP.jpg"))
        assertNull(Programs.loop(still))
        assertTrue(Programs.loop(Programs.photo("SQUAT", UserGender.FEMALE))!!.endsWith("/woman_3d/SQUAT.mp4"))
        assertTrue(Programs.loop(Programs.photo("SQUAT", UserGender.MALE))!!.endsWith("/man_3d/SQUAT.mp4"))
    }

    @Test fun onlyPrivateHolyStepsTrainerRequestsReceiveCredentials() {
        val url = "https://holysteps.org/holysteps/trainers/woman_3d/SQUAT.mp4"
        assertTrue(isTrainerRequest(URL(url)))
        assertTrue(isTrainerRequest(URL(TRAINER_CATALOG_URL)))
        assertTrue(isTrainerRequest(URL(url.replace(".mp4", ".jpg"))))
        for (bad in listOf(url.replace("https:", "http:"), url.replace(".org", ".org.example.com"),
            url.replace("SQUAT", "../SQUAT"), "$url?next=other", url.replace("trainers", "library"))) {
            assertFalse(isTrainerRequest(URL(bad)))
        }
    }
}
