package com.holysteps.app.logic

import com.holysteps.app.data.Experts
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Prevent wellness education from drifting back into professional impersonation or treatment claims. */
class WellnessBoundaryContentTest {
    private fun main(): File = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")

    @Test fun shippedContentDoesNotMakeHighRiskTreatmentOrTimelineClaims() {
        val forbidden = listOf(
            Regex("exercise (?:equals|is (?:significantly )?more effective than) antidepressants", RegexOption.IGNORE_CASE),
            Regex("3[–-]5 years before heart disease", RegexOption.IGNORE_CASE),
            Regex("1200 milligrams per day", RegexOption.IGNORE_CASE),
            Regex("compatible with pregnancy, especially", RegexOption.IGNORE_CASE),
            Regex("sleep restriction therapy, the core", RegexOption.IGNORE_CASE),
        )
        val files = main().walkTopDown().filter { it.isFile && it.extension in setOf("kt", "json") }.toList()
        assertTrue("no app sources found", files.size > 100)
        val hits = files.flatMap { f ->
            val text = f.readText()
            forbidden.mapNotNull { re -> re.find(text)?.let { "${f.name}: ${it.value}" } }
        }
        assertTrue("unsafe wellness claims returned:\n${hits.joinToString("\n")}", hits.isEmpty())
    }

    @Test fun aiTopicContextDoesNotImpersonateHealthProfessionals() {
        val prompt = Experts.Specialist.values().joinToString("\n") { topic ->
            val example = topic.words.firstOrNull().orEmpty()
            Experts.forQuestion(example, faith = true)
        }
        val impersonation = Regex(
            "(?:as|like|the way) (?:an? )?(?:ACSM-certified personal trainer|women's health nurse practitioner|sleep specialist|registered dietitian|men's health physician|pediatric nurse|pharmacist)",
            RegexOption.IGNORE_CASE,
        )
        assertFalse("AI topic context must remain educational, not a professional persona", impersonation.containsMatchIn(prompt))
        assertTrue(prompt.contains("You are an AI, not a person"))
        assertTrue(prompt.contains("Never diagnose"))
    }
}
