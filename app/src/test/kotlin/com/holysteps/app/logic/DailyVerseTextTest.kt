package com.holysteps.app.logic

import com.holysteps.app.data.Bible
import com.holysteps.app.data.DAILY_VERSES
import com.holysteps.app.data.DailyVerse
import com.holysteps.app.data.DailyVerseText
import com.holysteps.app.data.WebCheckout
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The verse of the day in the user's translation, its Spanish lines, and the church plan answer from the server. */
class DailyVerseTextTest {
    private fun bible(id: String, psalm46: List<String>, local: Map<String, String> = emptyMap()) =
        Bible.Text(id, id, listOf("Psalms" to List(46) { i -> if (i == 45) psalm46 else listOf("x") }), local)

    @Test fun picksTheVerseInTheTranslationWithItsBookName() {
        val es = bible("RVES", List(11) { "v${it + 1}" }.toMutableList().also { it[9] = "Estad quietos, y conoced que yo soy Dios: ensalzado he de ser entre las gentes, ensalzado seré en la tierra." },
            mapOf("Psalms" to "Salmos"))
        val v = DailyVerseText.pick(es, "Reina-Valera 1909", "es", DailyVerse("Be still, and know that I am God", "Psalm 46:10"))
        assertNotNull(v)
        assertTrue(v!!.text.startsWith("Estad quietos"))
        assertEquals("Salmos 46:10 · Reina-Valera 1909", v.reference)
    }

    @Test fun differentNumberingFallsBackToKjv() {
        // Psalm 46 with 12 verses (its title counted as verse 1): not the same verse 10, so no answer.
        val de = bible("LUTDE", List(12) { "v${it + 1}" })
        assertNull(DailyVerseText.pick(de, "Luther", "de", DailyVerse("Be still", "Psalm 46:10")))
    }

    @Test fun psalmTitlesAreDroppedOnlyFromTheReinaValera() {
        val title = "Al Músico principal: de los hijos de Coré: Salmo sobre Alamoth. DIOS es nuestro amparo y fortaleza, nuestro pronto auxilio en las tribulaciones."
        val es = bible("RVES", List(11) { if (it == 0) title else "v" })
        val v = DailyVerseText.pick(es, "Reina-Valera 1909", "es", DailyVerse("God is our refuge and strength", "Psalm 46:1"))
        assertEquals("Dios es nuestro amparo y fortaleza, nuestro pronto auxilio en las tribulaciones.", v?.text)
        val other = bible("SVSE", List(11) { if (it == 0) "För sångmästaren; av Koras söner. Gud är vår tillflykt" else "v" })
        assertNull(DailyVerseText.pick(other, "Bibeln 1917", "sv", DailyVerse("God is our refuge and strength", "Psalm 46:1")))
    }

    @Test fun oldSpanishSpellingIsWrittenAsToday() {
        assertEquals("En el principio creó Dios", DailyVerseText.tidy("EN el principio creó Dios", dropTitle = false, spanish1909 = true))
        assertEquals("Venid a mí todos, y fue la luz e hizo", DailyVerseText.tidy("Venid á mí todos, y fué la luz é hizo", dropTitle = false, spanish1909 = true))
        assertEquals("Él dijo: sí, tú", DailyVerseText.tidy("Él dijo: sí, tú", dropTitle = false, spanish1909 = true))
    }

    @Test fun everyDailyVerseHasSpanishAndNoPsalmTitle() {
        val es = JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())
        assertEquals(365, DAILY_VERSES.size)
        DAILY_VERSES.forEach { v ->
            assertTrue("no Spanish for ${v.reference}", es.has(v.text))
            assertTrue("no Spanish reference for ${v.reference}", es.has(v.reference))
            assertTrue("${v.reference} still has its Psalm title", !Regex("""^(To the chief Musician|A Psalm|A Song)""").containsMatchIn(v.text))
            val m = Regex("""^(.+) (\d+):\d+$""").find(v.reference)!!
            val book = m.groupValues[1].let { if (it == "Psalm") "Psalms" else it }
            assertNotNull("no KJV verse count for ${v.reference}", DailyVerseText.KJV_CHAPTER_VERSES["$book ${m.groupValues[2]}"])
        }
    }

    @Test fun churchPlanFromTheServer() {
        assertNull(WebCheckout.churchPlanFrom(JSONObject("""{"linked":false}""")))
        val member = WebCheckout.churchPlanFrom(JSONObject("""{"linked":true,"label":"Church plan (50)","seats":50,"seatsUsed":12,"revoked":false,"iHaveSeat":true,"sponsorName":"Grace Chapel"}"""))!!
        assertEquals("", member.code)
        assertEquals(38, member.seatsLeft)
        assertTrue(member.iHaveSeat)
        val leader = WebCheckout.churchPlanFrom(JSONObject("""{"linked":true,"seats":10,"seatsUsed":1,"code":"ABCD-1234"}"""))!!
        assertEquals("ABCD-1234", leader.code)
        assertEquals("Church plan", leader.label)
    }
}
