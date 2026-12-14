package com.holysteps.app.teen

import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.KidsMode
import com.holysteps.app.data.TeenContent
import com.holysteps.app.data.TeenLocal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** My Cycle, the gentle streak, youth codes, content packs and the Kids/AI legal must-fixes. */
class TeenLocalTest {
    private val d = LocalDate.of(2026, 12, 9)

    @Test fun noPredictionUntilTwoPeriodsThenAnHonestRange() {
        assertNull(TeenLocal.cycleView(listOf(d.minusDays(10)), d).nextFrom)
        val v = TeenLocal.cycleView(listOf(d.minusDays(60), d.minusDays(30)), d)
        assertEquals(d.minusDays(30).plusDays(30), v.nextFrom)
        assertTrue("never narrower than a week", v.nextTo!! >= v.nextFrom!!.plusDays(6))
        assertNull("hormonal medicine: no prediction", TeenLocal.cycleView(listOf(d.minusDays(60), d.minusDays(30)), d, hormonal = true).nextFrom)
    }

    @Test fun redFlagsFromACOG() {
        assertTrue("short" in TeenLocal.cycleView(listOf(d.minusDays(30), d.minusDays(15)), d).redFlags)
        assertTrue("long" in TeenLocal.cycleView(listOf(d.minusDays(200), d.minusDays(100)), d).redFlags)
        assertTrue("late90" in TeenLocal.cycleView(listOf(d.minusDays(120)), d).redFlags)
        assertTrue(TeenLocal.cycleView(listOf(d.minusDays(58), d.minusDays(29)), d).redFlags.isEmpty())
    }

    @Test fun noFertilityOrSexFieldsExist() {
        TeenLocal.SYMPTOMS.forEach { assertFalse(it, it.contains("sex") || it.contains("mucus") || it.contains("temp") || it.contains("ovul")) }
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val s = File(main, "kotlin/com/holysteps/app/data/TeenLocal.kt").readText() + File(main, "kotlin/com/holysteps/app/ui/screens/TeenScreens.kt").readText()
        listOf("fertile", "ovulation day", "Fertility").forEach { assertFalse(it, s.contains(it)) }
    }

    @Test fun gentleStreakHasGraceDaysAndNoLossScreen() {
        assertEquals(0, TeenLocal.gentleStreak(emptyList(), d))
        assertEquals(3, TeenLocal.gentleStreak(listOf(d.minusDays(2), d.minusDays(1), d), d))
        // A missed day is covered by grace, automatically (as on iOS).
        assertEquals(3, TeenLocal.gentleStreak(listOf(d.minusDays(4), d.minusDays(2), d), d))
        assertEquals(2, TeenLocal.gentleStreak(listOf(d.minusDays(3), d.minusDays(2)), d.minusDays(1).plusDays(1)))
        // Two missed in a row quietly start again; a long break too.
        assertEquals(1, TeenLocal.gentleStreak(listOf(d.minusDays(6), d.minusDays(3), d), d))
        assertEquals(1, TeenLocal.gentleStreak(listOf(d.minusDays(30), d), d))
        assertEquals(0, TeenLocal.gentleStreak(listOf(d.minusDays(5), d.minusDays(3)), d))
    }

    @Test fun youthCodes() {
        assertEquals("YG-AB12-CD34", TeenLocal.normalizeYouthCode("yg-ab12 cd34"))
        assertEquals("YG-AB12-CD34", TeenLocal.normalizeYouthCode("AB12CD34"))
        assertNull(TeenLocal.normalizeYouthCode("YG-123"))
        assertEquals("YG-AB12-CD34", AppLinks.youthCode("x=1&y=YG-AB12-CD34"))
        assertNull(AppLinks.youthCode("c=ABCDEF"))
    }

    @Test fun contentPacksParse() {
        val narrated = """{"pack":"grace_for_teens","format":"narrated_script_v2","plan_when_locked":"faith","title":"Grace for Teens","about":"x",
            "studies":[{"id":"g1","title":"Day 1","day":1,"free":true,"plan":null,"script":"Hello.\n\nAmen.","verses":["Psalm 139:14"]},
                       {"id":"g8","title":"Day 8","day":8,"free":false,"plan":"faith","script":"…"}]}"""
        val p = TeenContent.parse(narrated)!!
        assertEquals(2, p.entries.size)
        assertTrue(TeenContent.open(p.entries[0], emptySet()))
        assertFalse(TeenContent.open(p.entries[1], emptySet()))
        assertTrue(TeenContent.open(p.entries[1], setOf(com.holysteps.app.data.Plan.FAITH)))
        val cards = """{"pack":"ready","format":"cards_v1","review":"awaiting_medical_review","sections":["Your first period"],
            "cards":[{"id":"c1","section":"Your first period","title":"What to expect","for":"girls","body":"Text","sources":["ACOG CO 651"]}]}"""
        val c = TeenContent.parse(cards)!!
        assertTrue(c.awaitingReview); assertEquals("girls", c.entries[0].forWho)
        assertNull(TeenContent.parse("not json"))
    }

    /** Every bundled pack parses and has items, in English and in Spanish where present. */
    @Test fun bundledPacksParse() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val dir = File(main, "assets/teen")
        dir.listFiles { f -> f.extension == "json" }.orEmpty().forEach { f ->
            val p = TeenContent.parse(f.readText())
            assertTrue("${f.name} parses", p != null && p.entries.isNotEmpty())
        }
    }

    /** Kids Profiles: nothing streams (only files on the phone play) and nothing is counted (COPPA, legal package §4.1). */
    @Test fun kidsModeStreamsNothing() {
        assertTrue(KidsMode.mayPlay("https://holysteps.org/a.mp3", kids = false))
        assertFalse(KidsMode.mayPlay("https://holysteps.org/a.mp3", kids = true))
        assertTrue(KidsMode.mayPlay("file:///data/user/0/x/a.mp3", kids = true))
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val fu = File(main, "kotlin/com/holysteps/app/data/FeatureUse.kt").readText()
        assertTrue(fu.contains("if (r.startsWith(\"kids_mode\")) return"))
        assertTrue(Regex("""fun use\(key: String\) \{\s+val c = app \?: return\s+if \(!flagOn \|\| quiet\) return""").containsMatchIn(fu))
        assertTrue(fu.contains("private val quiet: Boolean get() = KidsMode.active || TeenMode.isTeen"))
        val vp = File(main, "kotlin/com/holysteps/app/audio/VoicePacks.kt").readText()
        assertTrue(vp.contains("if (com.holysteps.app.data.KidsMode.active) {"))
        assertFalse(com.holysteps.app.data.ScreenKeys.ALLOWLIST.contains("kids"))
    }

    /** Adult AI chat keeps no memory between chats (legal package §4.2, TEEN-CONTRACT §2.8). */
    @Test fun aiChatKeepsNoMemory() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val vm = File(main, "kotlin/com/holysteps/app/data/AppViewModel.kt").readText()
        assertFalse("chat is never written", vm.contains("prefs[prefs.chatKey()] = serializeChatHistory"))
        assertFalse("chat is never read back", vm.contains("parseChatHistory(chatJson)"))
        assertTrue("old chats are deleted", vm.contains("p.remove(PrefKeys.CHAT_HISTORY)"))
        val screen = File(main, "kotlin/com/holysteps/app/ui/screens/AiChatScreen.kt").readText()
        assertTrue("each chat starts empty", screen.contains("viewModel.clearChatHistory()"))
    }

    /** A teen walk card never has a map, a route or a time of day. */
    @Test fun teenWalkCardHasNoMap() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val s = File(main, "kotlin/com/holysteps/app/ui/screens/WalkShareScreens.kt").readText()
        assertTrue(s.contains("p.copy(style = WalkShareStyle.STATS, pieces = emptyList(), dateLine = p.dateLine.substringBefore(\" · \"))"))
        assertTrue(s.contains("val offered: Boolean get() = !com.holysteps.app.data.TeenMode.isTeen || this == STATS"))
    }
}
