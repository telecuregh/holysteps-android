package com.holysteps.app.qa

import com.holysteps.app.data.KidsMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** QA Dec 10: a child could leave a Kids profile through the tab bar (no PIN), and the switch then stayed on. */
class KidsSpaceTest {
    @Test fun kidsSpaceAnywhereInTheBackStackCounts() {
        assertTrue(KidsMode.inKidsSpace(listOf("home", "profile", "kids", "kids_mode/{id}")))
        // A bedtime story opened from the child's space is still inside it.
        assertTrue(KidsMode.inKidsSpace(listOf("home", "kids", "kids_mode/{id}", "sanctuary/{id}")))
        assertFalse(KidsMode.inKidsSpace(listOf("home", "kids", "sanctuary/{id}")))
        assertFalse(KidsMode.inKidsSpace(listOf(null, "home")))
        assertFalse(KidsMode.inKidsSpace(emptyList()))
    }

    @Test fun switchTurnsOffOnceTheChildsSpaceIsGone() {
        assertTrue(KidsMode.afterNavigation(true, listOf("home", "kids_mode/{id}", "sanctuary/{id}")))
        assertFalse(KidsMode.afterNavigation(true, listOf("home", "kids")))
        // Never turned on by navigation alone: the child's screen does that.
        assertFalse(KidsMode.afterNavigation(false, listOf("home", "kids_mode/{id}")))
    }

    @Test fun navigationHidesEveryWayOutWhileInTheChildsSpace() {
        val nav = (File("src/main/kotlin/com/holysteps/app/navigation/Navigation.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/navigation/Navigation.kt")).readText()
        assertTrue(nav.contains("!onCamera && !inKids"))            // tab bar and now-playing bar
        assertTrue(nav.contains("if (inKids) return@LaunchedEffect")) // links and notifications wait
        assertTrue(nav.contains("KidsMode.active && kidsInStack(ctl)"))  // the switch heals itself
        assertTrue(nav.contains("composable(\"kids_mode/{id}\")") && nav.contains("KIDS_MODE_ROUTE = \"kids_mode/{id}\""))
    }
}

/** Owner, Dec 10: closing and reopening the app must not leave a child's space; only the parent's PIN does. */
class KidsSpaceReopenTest {
    @Test fun aSavedChildsSpaceReopensUntilThePinClosesIt() {
        val kids = setOf("k1", "k2")
        assertEquals("kids_mode/k1", KidsMode.reopenRoute("k1", inKids = false, kidIds = kids))
        // Already open (rotation, a story on top): nothing to do.
        assertNull(KidsMode.reopenRoute("k1", inKids = true, kidIds = kids))
        // The PIN closed it: nothing saved, nothing reopens.
        assertNull(KidsMode.reopenRoute(null, inKids = false, kidIds = kids))
        assertNull(KidsMode.reopenRoute("", inKids = false, kidIds = kids))
        // The profile was removed: nothing to reopen (the app then forgets it).
        assertNull(KidsMode.reopenRoute("gone", inKids = false, kidIds = kids))
    }

    @Test fun theScreenSavesItAndOnlyThePinOrAMissingProfileForgetsIt() {
        fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() } ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()
        val kids = src("ui/screens/KidsScreens.kt")
        assertTrue(kids.contains("KidsMode.enter(kidsCtx, kidId)"))
        // The PIN, the phone's own screen lock ("Forgot the PIN?", CX Dec 10), and a removed profile.
        assertEquals(3, Regex("""KidsMode\.leave\(""").findAll(kids).count())
        assertTrue(kids.contains("fun leave() { newPinAfterUnlock = false; newPinError = null; com.holysteps.app.data.KidsMode.leave(kidsCtx); onExit() }"))
        assertTrue(kids.contains("onSuccess = { viewModel.kidsScreenLockConfirmed(); askPin = false; pinError = null; newPinAfterUnlock = true }"))
        assertTrue(kids.contains("checkKidsPin(pin)) { askPin = false; com.holysteps.app.data.KidsMode.leave(kidsCtx)"))
        val nav = src("navigation/Navigation.kt")
        assertTrue(nav.contains("KidsMode.reopenRoute(saved, inKids, kidIds)"))
        // Nothing else in the app forgets the saved space.
        val others = (File("src/main/kotlin").takeIf { it.exists() } ?: File("app/src/main/kotlin")).walkTopDown()
            .filter { it.extension == "kt" && it.name != "KidsScreens.kt" && it.name != "Navigation.kt" && it.name != "KidsMode.kt" }
            .filter { it.readText().contains("KidsMode.leave(") }.map { it.name }.toList()
        assertTrue("$others", others.isEmpty())
    }
}
