package com.holysteps.app.logic

import com.holysteps.app.data.BibleStudies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the Bible studies' content: no study names a church or denomination, and every study written in the
 * "What Scripture says / How Christians understand it / Questions for you" format has all three parts, in order.
 */
class BibleStudiesContentTest {
    private val studies by lazy { BibleStudies.parse(File("src/main/assets/bible_studies.json").readText()) }

    private val churchNames = Regex(
        """\b(churches? of christ|catholics?|(?<!the )baptists?|methodists?|lutherans?|presbyterians?|pentecostals?|orthodox|anglicans?|""" +
            """episcopal(ian)?|adventists?|assemblies of god|mormons?|latter-day|calvinis[mt]s?|arminians?|charismatics?|evangelicals?|""" +
            """jehovah's witness(es)?|quakers?|mennonites?|nazarenes?)\b""",
        RegexOption.IGNORE_CASE,
    )

    @Test fun noStudyNamesAChurch() {
        assertTrue(studies.size >= 60)
        studies.forEach { s ->
            val j = s.journey
            listOf(j.title, j.subtitle, j.script).forEach { text ->
                val hit = churchNames.find(text)
                assertTrue("${j.id} names \"${hit?.value}\"", hit == null)
            }
        }
    }

    @Test fun threePartStudiesHaveEveryPart() {
        val parts = listOf("Part one. What Scripture says.", "Part two. How Christians understand it.", "Part three. Questions for you.")
        val threePart = studies.filter { it.journey.script.contains(parts[0]) }
        assertTrue(threePart.size >= 12)
        threePart.forEach { s ->
            val script = s.journey.script
            val at = parts.map { script.indexOf(it) }
            assertTrue("${s.journey.id} is missing a part", at.all { it >= 0 })
            assertEquals("${s.journey.id} parts out of order", at.sorted(), at)
            val questions = Regex("""^Question (one|two|three|four)\.""", RegexOption.MULTILINE).findAll(script.substring(at[2])).count()
            assertTrue("${s.journey.id} should end with 2 to 4 questions", questions in 2..4)
        }
    }
}
