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

    @Test fun optInIsOfferedOnlyFromProfile() {
        val nav = src("navigation/Navigation.kt")
        assertFalse(nav.contains("CrashReports.TITLE"))
        assertFalse(nav.contains("CrashReports.set("))
        val profile = src("ui/screens/ProfileScreen.kt")
        assertTrue(profile.contains("if (confirming && !teen) AlertDialog("))
        assertTrue(profile.contains("if (value) confirming = true"))
        assertTrue(profile.contains("CrashReports.BODY"))
        assertTrue(profile.contains("CrashReports.YES") && profile.contains("CrashReports.NO"))
    }

    @Test fun theManifestTurnsAutomaticCollectionOffAndTheAppAppliesTheChoice() {
        val manifest = File(main(), "AndroidManifest.xml").readText()
        assertTrue(Regex("""firebase_crashlytics_collection_enabled"\s*android:value="false"""").containsMatchIn(manifest))
        assertTrue(src("HolyStepsApp.kt").contains("CrashReports.apply(this)"))
        val nav = src("navigation/Navigation.kt")
        assertTrue(nav.contains("CrashReports.apply(appContext, kids = inKids)"))
        assertTrue(src("ui/screens/ProfileScreen.kt").contains("CrashReportsSwitch()"))
        // Reports recorded while it was off are deleted, never sent later.
        assertTrue(src("data/CrashReports.kt").contains("c.deleteUnsentReports()"))
        assertFalse(CrashReports.BODY.contains("trial", ignoreCase = true))
        assertTrue(CrashReports.BODY.contains("No name, account ID, health or faith information"))
        assertTrue(com.holysteps.app.data.LegalText.privacy.flatMap { it.body }.contains(CrashReports.LEGAL))
    }
}
