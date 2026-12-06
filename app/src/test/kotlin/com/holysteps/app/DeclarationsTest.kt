package com.holysteps.app.data

import com.holysteps.app.audio.VoicePacks
import com.holysteps.app.data.DeclarationPlanner.Slot.BEDTIME
import com.holysteps.app.data.DeclarationPlanner.Slot.MIDDAY
import com.holysteps.app.data.DeclarationPlanner.Slot.MORNING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Faith Declarations (data/Declarations.kt, the generated DeclarationsData.kt, DeclarationPlanner.kt). The checks on the
 * data run over every item, so they hold for a regenerated DeclarationsData.kt too.
 */
class DeclarationsTest {
    private val samples = listOf("decl_morning_01", "decl_midday_01", "decl_bedtime_01")

    private fun d(id: String, slot: String, mode: String = "FAITH", premium: Boolean = false) =
        Declaration(id, slot, mode, "Title $id", premium, "Say this line for $id.\n\n[PAUSE 5 SECONDS]\n\nAnd this one.")

    private fun spokenLines(script: String): List<String> =
        narrationItems(parseScript(script)).filterIsInstance<NarrationItem.Say>().map { it.text }

    // ── The data ──

    @Test fun everyDeclarationIsWellFormed() {
        val items = Declarations.ITEMS
        assertTrue(items.isNotEmpty())
        assertEquals("ids are unique", items.size, items.map { it.id }.toSet().size)
        items.forEach { x ->
            // The voice pack is "j_<id>", and the server only serves names like that (^[a-z0-9_]{1,80}$).
            assertTrue("id ${x.id}", Regex("^w?decl_[a-z0-9_]{1,73}$").matches(x.id))
            assertNotNull("slot '${x.slot}' of ${x.id}", DeclarationPlanner.Slot.of(x.slot))
            assertTrue("mode '${x.mode}' of ${x.id}", x.mode == Declarations.FAITH || x.mode == Declarations.WELLNESS)
            assertTrue("title of ${x.id}", x.title.isNotBlank())
            // Wellness promises no faith wording anywhere: not in the title, not in a spoken line.
            if (x.mode == Declarations.WELLNESS)
                assertNull("faith word in Wellness ${x.id}", firstFaithWord(x.title + "\n" + spokenLines(x.script).joinToString("\n")))
        }
        samples.forEach { id -> assertFalse("$id is free", Declarations.declaration(id)!!.premium) }
    }

    @Test fun everyScriptSpeaksItsLinesAndNeverTheNotes() {
        // The samples carry "[Rests on Psalm 118:24]" notes: lines in brackets that are not a pause or a breath are silent.
        assertTrue(Declarations.ITEMS.any { it.script.contains("[Rests on ") })
        Declarations.ITEMS.forEach { x ->
            val segments = parseScript(x.script)
            val says = spokenLines(x.script)
            assertTrue("nothing to say in ${x.id}", says.isNotEmpty())
            says.forEach { line ->
                assertFalse("bracket text spoken in ${x.id}: $line", line.contains('[') || line.contains(']'))
                assertFalse("a note spoken in ${x.id}: $line", line.contains("Rests on"))
            }
            // Every [PAUSE n SECONDS] and [BREATHE X n] became a silence or a breathing block (a misspelled one would be
            // skipped without a word).
            val lines = x.script.lines().map { it.trim() }
            assertEquals("pauses in ${x.id}", lines.count { it.startsWith("[PAUSE", ignoreCase = true) }, segments.count { it is ScriptSegment.Pause })
            assertEquals("breaths in ${x.id}", lines.count { it.startsWith("[BREATHE", ignoreCase = true) }, segments.count { it is ScriptSegment.Breathe })
            // Narrated the normal way (sentence groups), not a sermon's or a Mind session's whole paragraphs.
            assertFalse(x.id.startsWith("sermon_"))
            assertNull(MindLibrary.byId(x.id))
        }
        val bedtime = parseScript(Declarations.declaration("decl_bedtime_01")!!.script)
        assertTrue(bedtime.any { it is ScriptSegment.Breathe && it.pattern == BreathPattern.SLEEP && it.cycles == 3 })
    }

    // ── Playing them ──

    @Test fun theSanctuaryPlayerFindsThemById() {
        Declarations.ITEMS.forEach { x ->
            val j = sanctuaryJourneyById(x.id)
            assertNotNull(x.id, j)
            val slot = DeclarationPlanner.Slot.of(x.slot)!!
            assertSame(Declarations.byId(x.id), j)
            assertEquals(x.title, j!!.title)
            assertEquals(x.premium, j.premium)
            assertEquals("af_heart", j.narrator)
            assertEquals(slot.moment, j.moment)
            assertEquals(slot.soundscape, j.soundscape)
            assertEquals(slot.scene, j.scene)
            assertEquals(slot, Declarations.slotOf(x.id))
            assertEquals("j_${x.id}", VoicePacks.journeyPackId(x.id))
            assertEquals(x.premium, VoicePacks.journeyPackId(x.id) in paidJourneyPackIds())
        }
        listOf(
            Triple("decl_morning_01", SanctuaryMoment.MORNING, Soundscape.STREAM to SceneKind.DAWN),
            Triple("decl_midday_01", SanctuaryMoment.MIDDAY, Soundscape.SANCTUARY to SceneKind.DAY),
            Triple("decl_bedtime_01", SanctuaryMoment.SLEEP, Soundscape.RAIN to SceneKind.NIGHT),
        ).forEach { (id, moment, look) ->
            val j = sanctuaryJourneyById(id)!!
            assertEquals(moment, j.moment)
            assertEquals(look.first, j.soundscape)
            assertEquals(look.second, j.scene)
        }
        // No other library uses a declaration's id (one would hide the other).
        val others = (SANCTUARY_JOURNEYS + WELLNESS_SESSIONS + SleepLibrary.CALM_ALL + MindLibrary.ALL.map { it.journey }).map { it.id }.toSet()
        assertTrue(Declarations.ITEMS.none { it.id in others })
        assertNull(Declarations.byId("bold_morning"))
        assertFalse(Declarations.isDeclaration("bold_morning"))
        assertEquals(SanctuaryMoment.MORNING, sanctuaryJourneyById("bold_morning")!!.moment)
    }

    // ── Choosing ──

    @Test fun poolKeepsToTheModeAndThePlan() {
        val items = listOf(
            d("decl_morning_01", "morning"), d("decl_morning_02", "morning", premium = true), d("decl_morning_03", "morning", premium = true),
            d("decl_midday_01", "midday"),
            d("decl_w_morning_01", "morning", "WELLNESS", premium = true), d("decl_w_morning_02", "morning", "WELLNESS", premium = true),
        )
        fun ids(slot: String, faith: Boolean, premiumOk: Boolean) = Declarations.poolFrom(items, slot, faith, premiumOk).map { it.id }.toSet()
        assertEquals(setOf("decl_morning_01", "decl_morning_02", "decl_morning_03"), ids("morning", faith = true, premiumOk = true))
        assertEquals(setOf("decl_morning_01"), ids("morning", faith = true, premiumOk = false))                   // no plan: the free ones
        assertEquals(setOf("decl_w_morning_01", "decl_w_morning_02"), ids("morning", faith = false, premiumOk = false)) // none free: all
        assertEquals(setOf("decl_midday_01"), ids("midday", faith = true, premiumOk = false))
        assertTrue(ids("midday", faith = false, premiumOk = true).isEmpty())
        assertTrue(ids("bedtime", faith = true, premiumOk = true).isEmpty())

        // The shipped data follows the same rules.
        for (slot in DeclarationPlanner.Slot.values()) for (faith in listOf(true, false)) {
            val mine = Declarations.ITEMS.filter { it.slot == slot.key && it.mode == (if (faith) "FAITH" else "WELLNESS") }
            assertEquals(mine.map { it.id }.toSet(), Declarations.pool(slot.key, faith, premiumOk = true).map { it.id }.toSet())
            assertEquals(mine.filter { !it.premium }.ifEmpty { mine }.map { it.id }.toSet(), Declarations.pool(slot.key, faith, premiumOk = false).map { it.id }.toSet())
        }
        assertTrue(Declarations.pool("morning", faith = true, premiumOk = false).any { it.id == "decl_morning_01" })
        assertTrue(Declarations.pool("morning", faith = false, premiumOk = true).none { Declarations.declaration(it.id)!!.mode == "FAITH" })
    }

    @Test fun rotationNeverRepeatsARecentOne() {
        val pool = (1..7).map { Declarations.journeyOf(d("decl_morning_%02d".format(it), "morning")) }
        val bedtime = Declarations.journeyOf(d("decl_bedtime_01", "bedtime"))
        var recent = listOf<String>()
        val seen = HashMap<String, Int>()
        val start = LocalDate.of(2026, 12, 4).toEpochDay()
        for (day in 0 until 70) {
            val pick = DeclarationPlanner.choose(pool, recent, start + day)!!
            val heardLately = recent.filter { id -> pool.any { it.id == id } }.takeLast(pool.size - 1)
            assertFalse("day $day: ${pick.id} was heard lately", pick.id in heardLately)
            seen[pick.id] = (seen[pick.id] ?: 0) + 1
            // Heard it, and a bedtime one too: plays from another part of the day never count against this one.
            recent = (recent.filter { it != pick.id && it != bedtime.id } + pick.id + bedtime.id).takeLast(60)
        }
        assertEquals("every one comes around", pool.size, seen.size)
        assertTrue("each as often: $seen", seen.values.all { it == 10 })
        // A rotation day by day, even with nothing heard.
        assertTrue((0 until 7).map { DeclarationPlanner.choose(pool, emptyList(), start + it)!!.id }.toSet().size == 7)
        // A pool of one still has today's declaration; an empty pool has none.
        val one = listOf(Declarations.journeyOf(d("decl_morning_01", "morning")))
        assertEquals("decl_morning_01", DeclarationPlanner.choose(one, listOf("decl_morning_01"), start)!!.id)
        assertNull(DeclarationPlanner.choose(emptyList(), emptyList(), start))
        assertNotNull(DeclarationPlanner.choose(Declarations.pool("bedtime", faith = true, premiumOk = false), emptyList(), start))
    }

    // ── When ──

    @Test fun slotsWindowsAndWhatIsDueOnHome() {
        fun at(h: Int, m: Int = 0) = h * 60 + m
        assertEquals(listOf(at(7), at(12, 30), at(21, 30)), DeclarationPlanner.Slot.values().map { it.defaultMinute })
        assertEquals(listOf("Morning declarations", "Afternoon declarations", "Bedtime declarations"), DeclarationPlanner.Slot.values().map { it.label })
        assertEquals(MORNING, DeclarationPlanner.slotAt(at(5)))
        assertEquals(MORNING, DeclarationPlanner.slotAt(at(11)))
        assertEquals(MIDDAY, DeclarationPlanner.slotAt(at(12, 30)))
        assertEquals(MIDDAY, DeclarationPlanner.slotAt(at(17)))
        assertEquals(BEDTIME, DeclarationPlanner.slotAt(at(19)))
        assertEquals(BEDTIME, DeclarationPlanner.slotAt(at(23, 59)))
        assertNull(DeclarationPlanner.slotAt(at(18)))
        assertNull(DeclarationPlanner.slotAt(at(2)))

        val yes = { _: DeclarationPlanner.Slot -> true }
        val no = { _: DeclarationPlanner.Slot -> false }
        assertEquals(MORNING, DeclarationPlanner.dueSlot(at(8), active = yes, heard = no))
        assertNull(DeclarationPlanner.dueSlot(at(8), active = yes, heard = yes))    // already heard today
        assertNull(DeclarationPlanner.dueSlot(at(8), active = no, heard = no))      // off, and not a habit
        assertNull(DeclarationPlanner.dueSlot(at(18), active = yes, heard = no))    // between windows
        assertEquals(BEDTIME, DeclarationPlanner.dueSlot(at(21, 45), active = { it == BEDTIME }, heard = no))
        assertNull(DeclarationPlanner.dueSlot(at(21, 45), active = { it == MORNING }, heard = no))
    }

    // ── Spanish ──

    @After fun english() = com.holysteps.app.i18n.I18n.useForTest(null, "en")

    @Test fun everyNewLineHasSpanish() {
        val es = File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")
        com.holysteps.app.i18n.I18n.useForTest(es.readText(), "es")
        val tr = com.holysteps.app.i18n.I18n::tr
        val lines = listOf("Faith Declarations", "Declarations", "Short, bold words for your day. Grace says each line; you say it back.",
            "Hear today's declaration", "Daily declarations", "Your morning, afternoon and bedtime declarations, at the times you chose") +
            DeclarationPlanner.Slot.values().flatMap { listOf(it.label, it.notifyTitle) }
        lines.forEach { assertTrue("no Spanish for: $it", tr(it) != it) }
        assertEquals("Todos los días a las 9:30 PM · toca para cambiar", tr("Every day at 9:30 PM · tap to change"))
    }

    @Test fun heardHabitAndLearnedTimeCountOnlyDeclarations() {
        val zone = ZoneId.of("UTC")
        fun ms(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, day, h, m).atZone(zone).toInstant().toEpochMilli()
        val now = ms(4, 9)
        val declaration = Habits.Use(ms(4, 7, 10), "play:decl_morning_01")
        val session = Habits.Use(ms(4, 8), "play:bold_morning")
        assertTrue(DeclarationPlanner.heardIn(MORNING, listOf(declaration), now, zone))
        assertFalse(DeclarationPlanner.heardIn(BEDTIME, listOf(declaration), now, zone))
        assertFalse(DeclarationPlanner.heardIn(MORNING, listOf(session), now, zone))
        assertFalse(DeclarationPlanner.heardIn(MORNING, listOf(Habits.Use(ms(3, 7), "play:decl_morning_01")), now, zone))  // yesterday
        // The morning declarations are not the morning session, for the session's rhythm either.
        assertFalse(ListenPlanner.listenedToday(ListenPlanner.Slot.MORNING, listOf(declaration), now, zone))
        assertTrue(ListenPlanner.listenedToday(ListenPlanner.Slot.MORNING, listOf(declaration, session), now, zone))

        // A habit from the fourth day; then the reminder comes 5 minutes before the usual time (within 90 of the choice).
        val days = (1..4).map { Habits.Use(ms(it, 6, 20), "play:decl_morning_01") }
        assertFalse(DeclarationPlanner.isHabit(MORNING, days.take(3), now, zone))
        assertTrue(DeclarationPlanner.isHabit(MORNING, days, now, zone))
        assertEquals(7 * 60, DeclarationPlanner.reminderMinute(MORNING, 7 * 60, days.take(3), now, zone))
        assertEquals(6 * 60 + 15, DeclarationPlanner.reminderMinute(MORNING, 7 * 60, days, now, zone))
        // Morning sessions never teach the declarations' time, and declarations never make the session a habit.
        val sessions = (1..4).map { Habits.Use(ms(it, 6, 20), "play:bold_morning") }
        assertEquals(7 * 60, DeclarationPlanner.reminderMinute(MORNING, 7 * 60, sessions, now, zone))
        assertFalse(DeclarationPlanner.isHabit(MORNING, sessions, now, zone))
        assertFalse(ListenPlanner.isHabit(ListenPlanner.Slot.MORNING, days, now, zone))
        assertEquals(7 * 60, ListenPlanner.reminderMinute(ListenPlanner.Slot.MORNING, 7 * 60, days, now, zone))
    }
}
