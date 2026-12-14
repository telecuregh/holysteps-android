package com.holysteps.app.qa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10: the safety circle's invite code (and a pasted join code) lived in plain `remember`, so a rotation, a dark
 * mode or font-size change, or the system ending the app while the person was in their messages app wiped it. Each new
 * code used up one of the 5 open invites the server allows, and then "You have several unused invites" blocked them.
 */
class SafetyInviteSurvivesRotationTest {
    @Test fun inviteAndJoinTextAreSaveable() {
        val src = (File("src/main/kotlin/com/holysteps/app/ui/screens/SafetyScreens.kt").takeIf { it.exists() }
            ?: File("app/src/main/kotlin/com/holysteps/app/ui/screens/SafetyScreens.kt")).readText()
        for (name in listOf("inviteCode", "inviteExpires", "joinText")) {
            val decl = Regex("""var $name by ([^{]+)\{""").find(src)?.groupValues?.get(1).orEmpty()
            assertTrue("$name: $decl", decl.contains("rememberSaveable"))
        }
        assertFalse(src.contains("var inviteCode by remember {"))
    }
}
