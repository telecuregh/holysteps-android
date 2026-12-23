package com.holysteps.app.data
import java.net.URL
import org.junit.Assert.*
import org.junit.Test

class TrainerRequestTest {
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
