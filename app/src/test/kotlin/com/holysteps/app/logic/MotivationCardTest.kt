package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** The Home card uses the widget's content and engine: same topics, Wellness mode, Teen Mode, one message a day, hidden for the day. */
class MotivationCardTest {
    private fun file(path: String) = File(path).takeIf { it.exists() } ?: File("app/$path")
    private val content = MotivationContent.parse(file("src/main/assets/motivation/motivation_v1.json").readText())
    private val faithWords = Regex("\\b(god|lord|jesus|christ|bible|scripture|pray|prayer|amen)\\b", RegexOption.IGNORE_CASE)

    private fun msg(on: Boolean = true, chosen: Set<String> = setOf("strength", "hope"), faith: Boolean = true, teen: Boolean = false,
                    kids: Boolean = false, day: Int = 20_000, dismissed: Int? = null) =
        Motivation.cardMessage(content, on, chosen, faith, teen, kids, day, dismissed)

    @Test fun offMeansNoCard() {
        assertNull(msg(on = false)); assertNull(msg(chosen = emptySet())); assertNull(Motivation.cardMessage(null, true, setOf("hope"), true, false, false, 1, null))
    }

    @Test fun oneMessageADayFromTheChosenTopicsAndTheSameOnEveryPhone() {
        val a = msg(day = 20_000)!!
        assertEquals(a, msg(day = 20_000)); assertTrue(a.topic in setOf("strength", "hope"))
        val seen = (20_000 until 20_040).map { msg(day = it)!!.id }.toSet()
        assertTrue("messages change from day to day", seen.size > 10)
        assertTrue((20_000 until 20_040).all { msg(day = it)!!.topic in setOf("strength", "hope") })
    }

    @Test fun hiddenForTheDayAndBackTomorrow() {
        assertNull(msg(day = 20_000, dismissed = 20_000))
        assertNotNull(msg(day = 20_001, dismissed = 20_000))
    }

    @Test fun wellnessModeNeverShowsFaithTopicsOrFaithWording() {
        assertNull("only faith topics chosen, Faith off", msg(chosen = setOf("faith", "scripture"), faith = false))
        for (day in 20_000 until 20_200) {
            val m = msg(chosen = setOf("faith", "scripture", "rest", "gratitude"), faith = false, day = day)!!
            assertNull(m.ref)
            assertFalse(content.topic(m.topic)!!.faith)
            for (l in MotivationContent.LANGS) assertFalse("$l ${m.id}", faithWords.containsMatchIn(MotivationContent.text(m.text, l)))
        }
    }

    @Test fun teenModeAndChildSpacesKeepTheirOwnHome() {
        assertNull(msg(teen = true)); assertNull(msg(kids = true))
    }
}
