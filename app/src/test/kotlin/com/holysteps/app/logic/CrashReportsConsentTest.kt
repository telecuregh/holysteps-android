package com.holysteps.app.logic

import com.holysteps.app.data.CrashReports
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Privacy review H3/M7 (Dec 15): Crashlytics only after an opt-in, default off, never in Teen Mode or Kids profiles. */
class CrashReportsConsentTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
    private fun src(path: String): String = File(main(), "kotlin/com/holysteps/app/$path").readText()

    @Test fun offUntilThePersonSaysYes() {
        assertFalse(CrashReports.enabled(choice = null, teen = false, kids = false))
        assertFalse(CrashReports.enabled(choice = false, teen = false, kids = false))
        assertTrue(CrashReports.enabled(choice = true, teen = false, kids = false))
        assertFalse(CrashReports.enabled(choice = true, teen = true, kids = false))
        assertFalse(CrashReports.enabled(choice = true, teen = false, kids = true))
    }

    @Test fun askedOnceAfterOnboardingNeverInTeenModeOrKids() {
        assertTrue(CrashReports.shouldAsk(null, teen = false, kids = false, onboarded = true))
        assertFalse(CrashReports.shouldAsk(true, false, false, true))
        assertFalse(CrashReports.shouldAsk(false, false, false, true))
        assertFalse(CrashReports.shouldAsk(null, false, false, onboarded = false))
        assertFalse(CrashReports.shouldAsk(null, teen = true, kids = false, onboarded = true))
        assertFalse(CrashReports.shouldAsk(null, teen = false, kids = true, onboarded = true))
    }

    @Test fun theManifestTurnsAutomaticCollectionOffAndTheAppAppliesTheChoice() {
        val manifest = File(main(), "AndroidManifest.xml").readText()
        assertTrue(Regex("""firebase_crashlytics_collection_enabled"\s*android:value="false"""").containsMatchIn(manifest))
        assertTrue(src("HolyStepsApp.kt").contains("CrashReports.apply(this)"))
        val nav = src("navigation/Navigation.kt")
        assertTrue(nav.contains("CrashReports.apply(appContext, kids = inKids)"))
        assertTrue(nav.contains("CrashReports.YES") && nav.contains("CrashReports.NO"))
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("CrashReportsSwitch()"))
        // Reports recorded while it was off are deleted, never sent later.
        assertTrue(src("data/CrashReports.kt").contains("c.deleteUnsentReports()"))
        assertFalse(CrashReports.BODY.contains("trial", ignoreCase = true))
        assertTrue(CrashReports.BODY.contains("No name, account ID, health or faith information"))
        assertTrue(com.holysteps.app.data.LegalText.privacy.flatMap { it.body }.contains(CrashReports.LEGAL))
    }
}
