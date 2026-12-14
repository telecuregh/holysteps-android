package com.holysteps.app.qa

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA Dec 10: a half-written journal entry or Prayer Wall post was held in plain remember{}, so turning the phone, a
 * theme or font change or the app being closed in the background threw it away; Back while writing left the journal.
 */
class DraftsSurviveRotationTest {
    private fun src(name: String): String = (File("src/main/kotlin/com/holysteps/app/ui/screens/$name").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/ui/screens/$name")).readText()

    @Test fun journalDraftIsSaved() {
        val s = src("JournalScreen.kt")
        assertTrue(s.contains("var showNewEntry by androidx.compose.runtime.saveable.rememberSaveable"))
        assertTrue(s.contains("var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(\"\") }"))
        assertFalse(s.contains("var showNewEntry by remember {"))
        assertTrue(s.contains("BackHandler(enabled = showNewEntry || selectedEntry != null)"))
    }

    @Test fun prayerWallDraftsAreSaved() {
        val s = src("TestimonyWallScreen.kt")
        assertFalse(Regex("""var (text|draft|showCompose|showAnswer) by remember \{""").containsMatchIn(s))
    }
}
