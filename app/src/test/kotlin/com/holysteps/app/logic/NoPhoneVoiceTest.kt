package com.holysteps.app.logic

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The owner's rule: Grace (Kokoro recordings) reads everything; the phone's own text-to-speech is never used anywhere in
 * HolySteps. This fails the build if Android's speech engine comes back into the app's code or manifest.
 */
class NoPhoneVoiceTest {

    private val moduleDir: File = listOf(File("."), File("app")).first { File(it, "src/main").isDirectory }

    /** Every source and manifest file of the phone app (and the watch app, when it is next to it). */
    private fun appFiles(): List<File> {
        val roots = listOf(File(moduleDir, "src/main"), File(moduleDir, "../wear/src/main")).filter { it.isDirectory }
        return roots.flatMap { r -> r.walkTopDown().filter { it.isFile && it.extension in setOf("kt", "java", "xml") }.toList() }
    }

    @Test fun thePhonesSpeechEngineIsNeverUsed() {
        val files = appFiles()
        assertTrue("found the app's sources", files.any { it.name == "TrainingVoice.kt" })
        val banned = listOf(
            Regex("""android\.speech\.tts"""),
            Regex("""\bTextToSpeech\b"""),
            Regex("""\bUtteranceProgressListener\b"""),
            Regex("""TTS_SERVICE""")
        )
        val hits = files.flatMap { f ->
            f.readLines().mapIndexedNotNull { i, line ->
                if (banned.any { it.containsMatchIn(line) }) "${f.path}:${i + 1}: ${line.trim()}" else null
            }
        }
        assertTrue("The phone's text-to-speech must never be used (Grace's recordings only):\n" + hits.joinToString("\n"), hits.isEmpty())
    }

    @Test fun aCoachLineWithNoRecordingBeepsInsteadOfStayingSilent() {
        val src = appFiles().first { it.name == "TrainingVoice.kt" }.readText()
        assertTrue("a missing recording gives a short tone", src.contains("cueTone()") && src.contains("Beep.CUE"))
    }
}
