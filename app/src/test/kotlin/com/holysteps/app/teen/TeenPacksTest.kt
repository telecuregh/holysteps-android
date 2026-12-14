package com.holysteps.app.teen

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.NarrationItem
import com.holysteps.app.data.TeenContent
import com.holysteps.app.data.TeenNarration
import com.holysteps.app.data.TeenProfile
import com.holysteps.app.data.narrationItems
import com.holysteps.app.data.narrationKey
import com.holysteps.app.data.spokenText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The bundled Teen Mode content (assets/teen, copied from audit/teen/content): every pack loads in English and in
 * Spanish, and Grace's teen narration is cut and keyed exactly as the recorder (regenerate_bible_studies.py --teen)
 * records it.
 */
class TeenPacksTest {
    private val dir: File = (File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")).let { File(it, "assets/teen") }

    private fun load(pack: String, lang: String): TeenContent.Pack {
        val f = File(dir, "${pack}_$lang.json")
        assertTrue("${f.name} is bundled", f.isFile)
        val p = TeenContent.parse(f.readText())
        assertNotNull("${f.name} parses", p)
        assertTrue("${f.name} has items", p!!.entries.isNotEmpty())
        return p
    }

    /** Every pack, both languages: same items, Spanish text over English, nothing left in English. */
    @Test fun everyPackLoadsInBothLanguages() {
        assertEquals(13, TeenContent.Packs.ALL.size)
        TeenContent.Packs.ALL.forEach { id ->
            val en = load(id, "en")
            val es = load(id, "es")
            assertEquals("$id: same items in both languages", en.entries.map { it.id }, es.entries.map { it.id })
            assertEquals("$id: same format", en.format, es.format)
            assertTrue(en.entries.all { it.lang == "en" })
            val merged = TeenContent.merge(en, es)!!
            assertEquals(en.entries.map { it.id }, merged.entries.map { it.id })
            assertTrue("$id: every item in Spanish", merged.entries.all { it.lang == "es" })
            assertTrue("$id: Spanish title", merged.title == es.title && merged.title.isNotBlank())
            merged.entries.forEach { e ->
                assertTrue("$id/${e.id}: has text", e.body.isNotBlank())
                assertFalse("$id/${e.id}: no raw JSON in the text", e.body.trimStart().startsWith("{") || e.body.contains("\"kind\""))
            }
        }
        // 26 pack files, nothing else but the README.
        assertEquals(26, dir.listFiles { f -> f.extension == "json" }!!.size)
    }

    /** Daily prompts are read as text, and "Faith in Fitness Off" drops the verse and the prayer. */
    @Test fun dailyPromptsAndWalkOnly() {
        listOf("en", "es").forEach { lang ->
            val walk = load(TeenContent.Packs.WALK_PRAY, lang)
            assertEquals(14, walk.entries.size)
            val d1 = walk.entries.first()
            assertTrue(d1.prompts.map { it.kind }.containsAll(listOf("start", "verse", "end")))
            val off = TeenContent.walkOnly(d1.prompts)
            assertTrue(off.isNotEmpty() && off.none { it.kind == "verse" || it.kind == "prayer" })
            val fast = load(TeenContent.Packs.PHONE_FAST, lang)
            assertEquals(7, fast.entries.size)
            // The "Instead prayer" carries its label (English day 1 has its prayer inside the day's text).
            val prayers = fast.entries.flatMap { e -> e.prompts.filter { it.kind == "prayer" } }
            assertTrue(prayers.size >= 6 && prayers.all { it.label.isNotBlank() })
        }
    }

    /** The narrated packs: every item has a script, opens in the player for teens, and plays Grace's pack "j_<id>". */
    @Test fun narratedPacksPlayGrace() {
        assertEquals(9, TeenNarration.PACKS.size)
        var items = 0
        TeenNarration.PACKS.forEach { pack ->
            listOf("en", "es").forEach { lang ->
                load(pack, lang).entries.forEach { e ->
                    assertTrue("$pack/${e.id} is narrated", e.narrated)
                    assertTrue("${e.id} has the teen id shape", TeenNarration.isTeenId(e.id))
                    assertTrue("${e.id} opens for teens", TeenProfile.allowsSession(e.id))
                    assertFalse(TeenProfile.blocks("sanctuary/${e.id}"))
                    val j = TeenNarration.journey(e)
                    assertEquals(e.id, j.id)
                    assertEquals("j_${e.id}", VoicePacks.journeyPackId(j.id))
                    assertEquals("j_${e.id}", TeenNarration.packId(e.id))
                    assertEquals(if (lang == "es") VoicePacks.SPANISH_NARRATOR else "af_heart", j.narrator)
                    val says = narrationItems(j.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
                    assertTrue("${e.id} has spoken lines", says.size >= 10)
                    assertTrue("${e.id} has pauses", narrationItems(j.segments).any { it is NarrationItem.Silence })
                    val seen = HashMap<String, String>()
                    says.forEach { t -> seen.put(narrationKey(t), spokenText(t))?.let { prior -> assertEquals("key collision in ${e.id}", prior, spokenText(t)) } }
                    if (lang == "en") items++
                }
            }
        }
        assertEquals(70, items)
        // The daily-prompt packs and the guide have no scripts: nothing to narrate.
        listOf(TeenContent.Packs.WALK_PRAY, TeenContent.Packs.PHONE_FAST, TeenContent.Packs.READY, TeenContent.Packs.SERMONS).forEach { p ->
            assertTrue(load(p, "en").entries.none { it.narrated })
            assertFalse(p in TeenNarration.PACKS)
        }
    }

    /**
     * App and recorder cut and key the lines the same way. These keys were printed by the recorder itself
     * (`regenerate_bible_studies.py --teen audit/teen/content --lang both --dry-run --keys`, Dec 9).
     */
    @Test fun appKeysMatchTheRecorder() {
        val golden = listOf(
            listOf("grace_for_teens", "en", "teen_dev_01", "Today's devotional is on one of the most famous lines in the whole Bible.", "8e7548276f437bd7"),
            listOf("grace_for_teens", "en", "teen_dev_01", "You're done for today. This is the end of today's devotional.", "168a2041ad51ffda"),
            listOf("grace_for_teens", "en", "teen_dev_30", "This is the end of today's devotional.", "31a7f312c0552029"),
            listOf("body_image", "en", "teen_body_02", "But God said this. \"for the Lord seeth not as man seeth; for man looketh on the outward appearance, but the LORD looketh on the heart.\"", "ca46632a9d004d6f"),
            listOf("teen_sleep", "en", "teen_sleep_03", "Tonight's session is a Bible story for bedtime.", "79d4eb790684d8b3"),
            listOf("season_game_day", "en", "teen_game_02", "Today's session is on who you're playing for.", "cf279e67243d3bd8"),
            listOf("grace_for_teens", "es", "teen_dev_01", "El devocional de hoy es sobre una de las frases más famosas de toda la Biblia.", "2b9dc8e548821a2a"),
            listOf("grace_for_teens", "es", "teen_dev_30", "El devocional de hoy es el último de esta serie. ¡Treinta días! ¿Lo puedes creer?", "93fd5d94f251782c"),
            listOf("grace_for_teens", "es", "teen_dev_14", "Eso pesa, ¿verdad? Un héroe de la Biblia, sentado bajo un arbusto, queriendo que todo se acabara.", "4911a7b2e994d67f"),
            listOf("body_image", "es", "teen_body_02", "Pero Dios le dijo esto. \"porque Jehová mira no lo que el hombre mira; pues que el hombre mira lo que está delante de sus ojos, mas Jehová mira el corazón.\"", "6c16219c42b85d90"),
            listOf("teen_sleep", "es", "teen_sleep_03", "Este es el final de la sesión de esta noche.", "1c85f767dd39de60"),
            listOf("season_game_day", "es", "teen_game_02", "La sesión de hoy es sobre para quién juegas.", "66296fd92b257446"),
        )
        golden.forEach { (pack, lang, id, line, key) ->
            val e = load(pack, lang).entries.first { it.id == id }
            val says = narrationItems(TeenNarration.journey(e).segments).filterIsInstance<NarrationItem.Say>().map { it.text }
            assertTrue("$lang $id cuts out: $line", line in says)
            assertEquals("$lang $id key of: $line", key, narrationKey(line))
        }
    }

    /** Freedom for teens (§4A): the six choices, both languages, no partner, no hotline numbers; adult screens open it. */
    @Test fun teenFreedom() {
        assertEquals(listOf("SCROLLING", "GAMING", "VAPING", "PORN", "OTHER", "PRIVATE"), com.holysteps.app.data.TeenFreedom.Kind.entries.map { it.name })
        val phone = Regex("""\b\d{3}\b|\d{3}[-. ]\d{4}|\b(988|911|741741)\b""")
        listOf(false, true).forEach { es ->
            com.holysteps.app.data.TeenFreedom.Kind.entries.forEach { k ->
                val g = com.holysteps.app.data.TeenFreedom.guide(k, es)
                val all = listOf(g.label, g.intro, g.verse, g.prayer, g.note) + g.tryNow
                assertTrue(g.tryNow.size >= 3 && g.verse.isNotBlank() && g.prayer.isNotBlank())
                all.forEach { t ->
                    assertFalse("no phone numbers: $t", phone.containsMatchIn(t))
                    assertFalse("no partner: $t", t.contains("partner", true) || t.contains("compañero", true))
                }
            }
            assertFalse(phone.containsMatchIn(com.holysteps.app.data.TeenFreedom.talk(es) + com.holysteps.app.data.TeenFreedom.danger(es)))
        }
        assertEquals(com.holysteps.app.data.TeenFreedom.Kind.OTHER, com.holysteps.app.data.TeenFreedom.fromAdult(com.holysteps.app.data.FreedomKind.ALCOHOL))
        assertEquals(com.holysteps.app.data.TeenFreedom.Kind.OTHER, com.holysteps.app.data.TeenFreedom.fromAdult(com.holysteps.app.data.FreedomKind.GAMBLING))
        assertEquals(com.holysteps.app.data.TeenFreedom.Kind.OTHER, com.holysteps.app.data.TeenFreedom.fromAdult(com.holysteps.app.data.FreedomKind.DRUGS))
        listOf("freedom", "freedom_urge", "freedom_setup", "freedom_block", "freedom_slip").forEach { r ->
            assertTrue(TeenProfile.blocks(r))
            assertEquals("teen_freedom", TeenProfile.replacement(r))
        }
        assertTrue(TeenProfile.blocks("freedom_partner"))
        assertFalse(TeenProfile.blocks("teen_freedom"))
    }

    /** The Faith tab lists no entry Teen Mode hides: every adult route there is behind ok(...) or !teen. */
    @Test fun faithTabListsNoHiddenEntries() {
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val src = File(main, "kotlin/com/holysteps/app/ui/screens/FaithScreen.kt").readText()
        val body = src.substringAfter("fun FaithScreen(").substringBefore("internal fun TraditionPracticeCard")
        val teenTab = body.substringAfter("else -> if (teen) {").substringBefore("} else {")
        Regex("""onNavigate\("([a-z_]+)[^"]*"\)""").findAll(body).map { it.groupValues[1] }.distinct()
            .filter { TeenProfile.blocks(it) }.forEach { route ->
                // Each hidden route is guarded on its own line: ok("route"), or only in the adult Together tab.
                val lines = body.lines().filter { it.contains("onNavigate(\"$route") }
                lines.forEach { line ->
                    assertTrue("Faith tab shows $route to teens: $line",
                        line.contains("ok(\"$route\")") || line.contains("!teen") || (!teenTab.contains(line) && body.substringAfter("} else {\n            ToolSection(\"Community\"").contains(line)))
                }
            }
    }
}
