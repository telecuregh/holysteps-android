package com.holysteps.app.qa

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Owner decision Dec 10: six screens had no on-screen back control (only the phone's Back). */
class ScreenBackButtonTest {
    private fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()

    @Test fun theStandardBackArrowIsSpokenAsBack() {
        val c = src("ui/components/ScreenBackButton.kt")
        assertTrue(c.contains("Icons.AutoMirrored.Filled.ArrowBack"))
        assertTrue(c.contains("contentDescription = com.holysteps.app.i18n.tr(\"Back\")"))
        assertTrue(src("ui/screens/WellbeingScreens.kt").contains("ArrowBack, com.holysteps.app.i18n.tr(\"Back\")"))
    }

    @Test fun everyOneOfTheSixScreensShowsItAndNavigationWiresIt() {
        for (f in listOf("DevotionalScreen.kt", "RewardsScreen.kt", "AiChatScreen.kt", "SignatureScreens.kt"))
            assertTrue(f, src("ui/screens/$f").contains("onBack?.let { com.holysteps.app.ui.components.ScreenBackButton(it"))
        assertTrue(Regex("""onBack\?\.let \{ com\.holysteps\.app\.ui\.components\.ScreenBackButton""").findAll(src("ui/screens/SignatureScreens.kt")).count() == 2)
        val nav = src("navigation/Navigation.kt")
        for (call in listOf("AiChatScreen(viewModel = vm, state = state, onNavigate = go, onBack =", "DevotionalScreen(viewModel = vm, state = state, onBack =",
                "AudioPrayerScreen(viewModel = vm, state = state, onBack =", "RewardsScreen(viewModel = vm, state = state, onBack =",
                "PrayerListScreen(viewModel = vm, state = state, onBack =", "VerseMemoryScreen(viewModel = vm, state = state, onBack ="))
            assertTrue(call, nav.contains(call))
    }
}
