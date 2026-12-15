package com.holysteps.app.teen

import com.holysteps.app.data.ScriptureWidget
import com.holysteps.app.data.TeenContent
import com.holysteps.app.data.TeenHome
import com.holysteps.app.data.TeenHome.Tile
import com.holysteps.app.data.TeenProfile
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The teen Home's layout (the owner's design of Dec 10 2026): the grid for girl/boy × Faith on/off, the chips, the words. */
class TeenHomeTest {

    @Test fun girlWithFaithGetsTheDesignedGrid() {
        assertEquals(listOf(Tile.CYCLE, Tile.BODY, Tile.SLEEP, Tile.SERMONS), TeenHome.grid(female = true, faith = true))
        assertEquals(listOf(Tile.WALK, Tile.PHONE_FAST, Tile.SEASONS, Tile.EXAM), TeenHome.more(TeenHome.grid(true, true)))
    }

    @Test fun girlWithFaithOffSwapsSermonsForTheWalk() {
        val g = TeenHome.grid(female = true, faith = false)
        assertEquals(listOf(Tile.CYCLE, Tile.BODY, Tile.SLEEP, Tile.WALK), g)
        assertEquals("Walk challenge", TeenHome.title(Tile.WALK, faith = false))
        assertEquals(listOf(Tile.PHONE_FAST, Tile.SEASONS, Tile.EXAM), TeenHome.more(g))
    }

    @Test fun boyWithFaithGetsWalkAndPrayInPlaceOfMyCycle() {
        val g = TeenHome.grid(female = false, faith = true)
        assertEquals(listOf(Tile.WALK, Tile.BODY, Tile.SLEEP, Tile.SERMONS), g)
        assertEquals("Walk & Pray", TeenHome.title(Tile.WALK, faith = true))
        assertEquals(listOf(Tile.PHONE_FAST, Tile.SEASONS, Tile.EXAM), TeenHome.more(g))
    }

    @Test fun boyWithFaithOffGetsWalkAndPhoneFast() {
        val g = TeenHome.grid(female = false, faith = false)
        assertEquals(listOf(Tile.WALK, Tile.BODY, Tile.SLEEP, Tile.PHONE_FAST), g)
        assertEquals(listOf(Tile.SEASONS, Tile.EXAM), TeenHome.more(g))
    }

    @Test fun gridIsAlwaysFullAndNothingFromTheOldHomeIsLost() {
        for (female in listOf(true, false)) for (faith in listOf(true, false)) {
            val g = TeenHome.grid(female, faith)
            assertEquals(4, g.size)
            assertEquals("no tile twice", 4, g.toSet().size)
            assertFalse("My Cycle is for girls only", !female && Tile.CYCLE in g)
            assertFalse("Teen Sermons only with Faith on", !faith && Tile.SERMONS in g)
            val shown = g + TeenHome.more(g)
            // Everything the old Home listed (minus My Cycle for boys and sermons with Faith off) is a tile or a chip.
            val expected = Tile.entries.filter { (it != Tile.CYCLE || female) && (it != Tile.SERMONS || faith) }
            assertEquals(expected.toSet(), shown.toSet())
            assertTrue("chips never repeat a tile", TeenHome.more(g).none { it in g })
        }
    }

    @Test fun everyTileOpensATeenRoute() {
        Tile.entries.forEach { assertFalse(it.route, TeenProfile.blocks(it.route)) }
        assertEquals("teen_pack/${TeenContent.Packs.SLEEP}", Tile.SLEEP.route)
        assertEquals("teen_pack/${TeenContent.Packs.SERMONS}", Tile.SERMONS.route)
        listOf("bible", "prayer_list", "sleep", "teen_youth", "teen_mode", "teen_pack/${TeenContent.Packs.GRACE}")
            .forEach { assertFalse(it, TeenProfile.blocks(it)) }
    }

    @Test fun streakText() {
        // Teen Mode: a monthly count, never "in a row" (contract 9a(5)).
        assertEquals("Days you showed up this month: 0", TeenHome.streakText(0))
        assertEquals("Days you showed up this month: 12", TeenHome.streakText(12))
        assertEquals("Days you showed up this month: 0", TeenHome.streakText(-3))
        assertFalse(TeenHome.streakText(5).contains("row"))
        assertEquals("I spent time with God 4 days this month. holysteps.org/get", TeenHome.monthShareText(4, true))
        val t = java.time.LocalDate.of(2026, 12, 15)
        assertEquals(3, com.holysteps.app.data.TeenLocal.daysThisMonth(listOf(t, t, t.minusDays(1), t.minusDays(10), t.minusDays(20), t.plusDays(1)), t))
    }

    @Test fun todayWords() {
        assertEquals("Today: Grace for Teens", TeenHome.todayTitle(faith = true))
        assertEquals("Today: A short reset", TeenHome.todayTitle(faith = false))
        assertEquals("3–5 minutes. Then you're done for today.", TeenHome.TODAY_LINE)
    }

    @Test fun verseOfTheDayIsATeenVerseAndEveryOneCanBeSaved() {
        assertEquals(ScriptureWidget.TEEN_VERSES[0], TeenHome.verseOfDay(0))
        assertEquals(ScriptureWidget.TEEN_VERSES.last(), TeenHome.verseOfDay(-1))
        ScriptureWidget.TEEN_VERSES.forEach { assertNotNull(it.reference, TeenHome.place(it.reference)) }
        assertEquals(TeenHome.Place("Psalms", 139, 14), TeenHome.place("Psalm 139:14"))
        assertEquals(TeenHome.Place("1 Timothy", 4, 12), TeenHome.place("1 Timothy 4:12"))
        assertEquals(TeenHome.Place("Proverbs", 17, 17), TeenHome.place("Proverbs 17:17"))
        assertEquals(null, TeenHome.place("Proverbs 3:5–6"))
    }

    @Test fun resetLineChangesDailyAndHasNoScripture() {
        assertEquals(TeenHome.RESETS.size, (0L until TeenHome.RESETS.size).map { TeenHome.resetOfDay(it) }.toSet().size)
        TeenHome.RESETS.forEach { assertFalse(it, Regex("""\b(God|Lord|LORD|pray|Jesus|Christ)\b""").containsMatchIn(it)) }
    }

    /** Every word the new Home shows has Spanish, teen verses included (Reina-Valera 1909). */
    @Test fun everyHomeLineHasSpanish() {
        val es = JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())
        val lines = buildList {
            Tile.entries.forEach { add(TeenHome.title(it, true)); add(TeenHome.title(it, false)); add(TeenHome.subtitle(it)) }
            addAll(listOf(TeenHome.todayTitle(true), TeenHome.todayTitle(false), TeenHome.TODAY_LINE, TeenHome.DONE_TITLE, TeenHome.DONE_LINE,
                TeenHome.START, TeenHome.GRACE_LINE, TeenHome.RESET_LABEL, "{0} days showing up", "1 day showing up", "Hi, {0}", "Hi there",
                "Teen Mode • private on this phone", "Save this verse", "Remove from saved verses", "Bible", "Prayer List", "Sleep Sounds",
                "Youth Group Code", "Got a code from your youth leader? Enter it here.", "More for you", "Hide", "Share", "Show my days"))
            addAll(TeenHome.RESETS)
            ScriptureWidget.TEEN_VERSES.forEach { add(it.text) }
        }
        val missing = lines.distinct().filter { !es.has(it) }
        assertTrue("no Spanish for $missing", missing.isEmpty())
    }
}
