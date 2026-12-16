package com.holysteps.app.logic

import com.holysteps.app.data.FaithDataConsent
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Privacy review H4 (Dec 15): consent before religious-belief data HolySteps can read (church spaces, Prayer Wall). */
class FaithDataConsentTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()

    @Test fun nothingGoesAheadWithoutConsent() {
        assertFalse(FaithDataConsent.allowed(0L))
        assertTrue(FaithDataConsent.allowed(1_765_000_000_000L))
        assertTrue(FaithDataConsent.BODY.contains("church membership") && FaithDataConsent.BODY.contains("Prayer Wall"))
        assertTrue(FaithDataConsent.BODY.contains("never sell them"))
    }

    @Test fun churchJoinsAndPrayerWallPostsAskFirst() {
        val vm = src("data/AppViewModel.kt")
        fun fn(name: String): String { val i = vm.indexOf("fun $name("); return vm.substring(i, i + 1200) }
        for (f in listOf("createChurch", "joinChurchByCode")) assertTrue(f, fn(f).contains("if (!requireFaithConsent()) return null"))
        // Local-only: the first Prayer Wall post asks the B4 consent (public wall, shows your faith) before anything is written.
        fn("postTestimony").let { b -> assertTrue(b.contains("Consents.allowed(getApplication(), Consents.WALL)")) }
        for (f in listOf("postTestimonyComment")) {
            val body = fn(f)
            assertTrue(f, body.contains("FaithDataConsent.given(getApplication())") && body.contains("requireFaithConsent()"))
            // The consent comes before anything is written.
            assertTrue(f, body.indexOf("requireFaithConsent()") < body.indexOf("viewModelScope.launch {\n            try"))
        }
        assertTrue(src("navigation/Navigation.kt").contains("vm.answerFaithConsent(true)"))
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("FaithDataConsent.withdraw(ctx)"))
    }
}
