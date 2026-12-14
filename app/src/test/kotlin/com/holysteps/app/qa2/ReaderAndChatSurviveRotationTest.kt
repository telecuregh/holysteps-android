package com.holysteps.app.qa2

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA round 2: what someone is typing in Faith Chat, a verse note being written (up to 2,000 characters) and the chapter
 * the reader moved to were held in plain remember{}: turning the phone, a dark-mode or font change, or Android closing
 * the app in the background threw them away (the reader went back to the chapter a plan or link opened it at).
 */
class ReaderAndChatSurviveRotationTest {
    private fun src(name: String): String = (File("src/main/kotlin/com/holysteps/app/ui/screens/$name").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/ui/screens/$name")).readText()

    @Test fun chatInputIsSaved() {
        val s = src("AiChatScreen.kt")
        assertTrue(s.contains("var inputText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(\"\") }"))
        assertFalse(s.contains("var inputText by remember {"))
    }

    @Test fun readerPlaceAndNoteAreSaved() {
        val s = src("BibleReaderScreen.kt")
        listOf("var book by", "var ch by", "var noteFor by").forEach { v ->
            assertTrue(v, s.contains("$v androidx.compose.runtime.saveable.rememberSaveable"))
        }
        assertTrue(s.contains("var note by androidx.compose.runtime.saveable.rememberSaveable(ref) { mutableStateOf(initial) }"))
        assertFalse(s.contains("var note by remember(ref)"))
    }
}
