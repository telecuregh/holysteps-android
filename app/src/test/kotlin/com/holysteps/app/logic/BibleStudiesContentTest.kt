package com.holysteps.app.logic

import com.holysteps.app.data.BibleStudies
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the Bible studies' content: no study names a church or denomination, and every study gives the listener
 * pauses to think.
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

    /**
     * Dec 9 rewrite: the studies are now one conversational piece each (no "Part one / Question one" headings). The
     * number of "[PAUSE n]" lines and questions may vary from study to study; each study still gives the listener room
     * to think (at least one pause) and every pause is a short one the player understands.
     */
    @Test fun everyStudyHasShortPauses() {
        studies.forEach { s ->
            val pauses = Regex("""^\[\s*PAUSE\s+(\d+)\s*]$""", RegexOption.MULTILINE).findAll(s.journey.script).map { it.groupValues[1].toInt() }.toList()
            assertTrue("${s.journey.id} has no pause", pauses.isNotEmpty())
            pauses.forEach { assertTrue("${s.journey.id} pause $it", it in 1..120) }
        }
    }
}
