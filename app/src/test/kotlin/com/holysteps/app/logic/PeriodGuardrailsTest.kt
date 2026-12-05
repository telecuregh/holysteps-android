package com.holysteps.app.logic

import com.holysteps.app.data.PeriodDays
import com.holysteps.app.data.PeriodDays.Draft
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * The period calendar's save path, step by step as the app runs it (AppViewModel.writePeriodDays and the state load):
 * the legacy starts are worked out from what's stored, the calendar's draft is saved through PeriodDays.derive, and the
 * day shown is PeriodDays.cycleDay from LAST_PERIOD as written (never folded again).
 */
class PeriodGuardrailsTest {
    /** What the phone stores for periods (PERIOD_DAYS, PERIOD_NEW_STARTS, PERIOD_STARTS, LAST_PERIOD, lengths). */
    data class Store(val days: Map<String, String> = emptyMap(), val conf: Set<String> = emptySet(), val starts: List<String> = emptyList(),
                     val last: String = "", val cyc: Int = 28, val pl: Int = 5) {
        fun stored() = starts + listOfNotNull(last.takeIf { it.isNotEmpty() })
        fun legacy() = PeriodDays.legacyStarts(stored(), days, conf)
        fun draft() = Draft(days, newStarts = conf)
        fun save(d: Draft, today: String, legacy: List<String> = legacy()): Store {
            val r = PeriodDays.derive(d.days, legacy - d.converted, d.newStarts, today, PeriodDays.mergeKeeping(stored(), conf), cyc, pl)
            return Store(r.days, r.confirmed, r.starts, r.lastPeriod, r.cycleLength, r.periodLength)
        }
        fun day(today: String) = PeriodDays.cycleDay(last, cyc, today)
    }

    private val today = "2026-12-05"
    private fun shown(s: Store, d: Draft = s.draft()) = PeriodDays.shownLegacy(s.legacy().filter { it !in d.converted }, d.days, d.newStarts, s.pl, today).keys

    /** CycleScreen → calendar → tap the start day (and the days after it fill in) → Save → the day shown. */
    private fun markAndSave(s: Store, start: String, answerNew: Boolean? = null): Store {
        var d = s.draft()
        val fold = PeriodDays.foldsInto(d.days, s.legacy(), d.newStarts, shown(s, d), start)
        d = if (fold != null) {
            assertNotNull("expected the question", answerNew)
            if (answerNew == true) PeriodDays.tapNewPeriod(d, start, PeriodDays.MEDIUM, s.pl, today)
            else PeriodDays.tap(d, s.legacy(), start, PeriodDays.MEDIUM, s.pl, today)
        } else PeriodDays.tap(d, s.legacy(), start, PeriodDays.MEDIUM, s.pl, today)
        // The days after it up to today, as she marks them (prefill already did; tapping a marked one would unmark it).
        var x = start
        while (x < today) { x = SeasonDates.plusDays(x, 1); if (x !in d.days) d = PeriodDays.tap(d, s.legacy(), x, PeriodDays.MEDIUM, s.pl, today) }
        return s.save(d, today)
    }

    // ── Acceptance: after Save, Day = N + 1 from the earliest marked day ──

    @Test fun freshStartNDaysAgo() = assertEquals(5, markAndSave(Store(), "2026-12-01").day(today))

    @Test fun anOldOnboardingGuessDoesNotHoldTheDay() {
        val s = Store(last = "2026-11-10")                       // the setup guess, 25 days ago
        assertEquals(5, markAndSave(s, "2026-12-01").day(today))
        assertEquals(5, markAndSave(Store(last = "2026-11-21"), "2026-12-01").day(today))   // 10 days before: simply a new period
    }

    @Test fun aGuessTwoToNineDaysBeforeAsks() {
        val s = Store(last = "2026-11-27")
        assertEquals(5, markAndSave(s, "2026-12-01", answerNew = true).day(today))
        assertEquals(9, markAndSave(s, "2026-12-01", answerNew = false).day(today))
    }

    @Test fun realDaysAWeekBeforeAsk() {
        val s = Store().save(Draft(sortedMapOf("2026-11-26" to "medium", "2026-11-27" to "light")), today)
        assertEquals(10, s.day(today))
        assertEquals(3, markAndSave(s, "2026-12-03", answerNew = true).day(today))
    }

    @Test fun backdatingMovesTheDayUp() {
        val real = markAndSave(Store(), "2026-12-03")
        assertEquals(3, real.day(today))
        assertEquals(6, markAndSave(real, "2026-11-30").day(today))
        // The same with a start logged earlier (start only) on Dec 3.
        assertEquals(6, markAndSave(Store(last = "2026-12-03"), "2026-11-30").day(today))
    }

    @Test fun tappingTheLighterStartDayKeepsIt() {
        val s = Store(last = "2026-12-01")
        assertEquals(5, s.day(today))
        val d = PeriodDays.tap(s.draft(), s.legacy(), "2026-12-01", PeriodDays.MEDIUM, s.pl, today)
        assertEquals(5, s.save(d, today).day(today))
    }

    @Test fun aLongGapKeepsCountingAndPredictsNothing() {
        assertEquals(121, PeriodDays.cycleDay("2026-08-07", 28, today))
        assertTrue(PeriodDays.longGap("2026-08-07", 28, today))
        assertTrue(!PeriodDays.longGap("2026-11-01", 28, today))
    }

    // ── Invariants under random edits ──

    private fun check(s: Store, before: Store?, step: String) {
        val from = SeasonDates.plusDays(today, -PeriodDays.MAX_BACK_DAYS)
        assertEquals(step, s.starts.sorted().distinct(), s.starts)
        s.starts.zipWithNext().forEach { (a, b) ->
            assertTrue("$step: $a $b too close", SeasonDates.daysBetween(a, b) >= 10 || b in s.conf)
        }
        assertTrue(step, s.starts.all { it in from..today })
        assertTrue(step, s.days.keys.all { it in from..today } && s.days.values.all { it in PeriodDays.FLOWS })
        assertTrue("$step: orphan confirmation", s.conf.all { PeriodDays.isBleeding(s.days[it]) })
        assertEquals(step, s.starts.lastOrNull() ?: "", s.last)
        assertTrue(step, s.cyc in 15..90 && s.pl in 2..10)
        if (before != null && PeriodDays.mergeKeeping(before.stored(), s.conf).takeLast(24) == s.starts) assertEquals("$step: cycle length moved", before.cyc, s.cyc)
        val day = s.day(today)
        assertTrue(step, day >= 1)
        if (s.last.isNotEmpty()) assertEquals(step, SeasonDates.daysBetween(s.last, today) + 1, day)
        // Saving the same again changes nothing.
        assertEquals("$step: not idempotent", s, s.save(s.draft(), today))
    }

    @Test fun invariantsHoldWhateverSheDoes() {
        val flows = PeriodDays.FLOWS
        repeat(500) { seed ->
            val r = Random(seed)
            fun day(back: Int = 120) = SeasonDates.plusDays(today, -r.nextInt(back))
            var s = Store(last = if (r.nextBoolean()) day(200) else "", starts = List(r.nextInt(3)) { day(300) }.sorted())
            s = s.save(s.draft(), today)
            check(s, null, "seed $seed start")
            var edit = PeriodDays.Edit(s.draft())
            repeat(30) { i ->
                val step = "seed $seed step $i"
                val prev = s
                when (r.nextInt(11)) {
                    0, 1 -> {                                   // tap / untap in the calendar (re-tap restores exactly)
                        val d = day()
                        val before = edit.draft
                        edit = PeriodDays.retap(edit, d) { PeriodDays.tap(it, s.legacy().filter { l -> l !in it.converted }, d, flows[r.nextInt(4)], s.pl, today) }
                        if (r.nextInt(4) == 0) { edit = PeriodDays.retap(edit, d) { it }; assertEquals("$step: re-tap", before, edit.draft) }
                        s = s.save(edit.draft, today); edit = PeriodDays.Edit(s.draft())
                    }
                    2 -> s.days.keys.randomOrNull(r)?.let { d -> s = s.save(PeriodDays.setFlow(s.draft(), d, flows[r.nextInt(4)]), today) }
                    3 -> {                                      // "Is this a new period?" → Yes (or No)
                        val d = day()
                        val fold = PeriodDays.foldsInto(s.days, s.legacy(), s.conf, shown(s), d)
                        val nd = if (fold != null && r.nextBoolean()) PeriodDays.tapNewPeriod(s.draft(), d, PeriodDays.MEDIUM, s.pl, today)
                            else PeriodDays.tap(s.draft(), s.legacy(), d, PeriodDays.MEDIUM, s.pl, today)
                        s = s.save(nd, today)
                        // A confirmed new start that is the latest is day 1 + days since it.
                        if (fold != null && d in nd.newStarts && s.last == d) assertEquals(step, 1 + SeasonDates.daysBetween(d, today), s.day(today))
                    }
                    4 -> s.legacy().randomOrNull(r)?.let { l -> s = s.save(PeriodDays.removeLegacy(s.draft(), l), today); assertTrue(step, l !in s.starts) }
                    5 -> s.starts.randomOrNull(r)?.let { st ->           // remove a period (Logged periods → Remove)
                        val nd = PeriodDays.removePeriod(s.days, st, s.conf)
                        s = s.save(Draft(nd, newStarts = s.conf), today, s.legacy().filter { it != st })
                        assertTrue("$step: removed start came back", st !in s.starts)
                    }
                    6 -> {                                      // the Flow today slider
                        val f = flows[r.nextInt(4)]
                        val legacy = s.legacy()
                        val fold = PeriodDays.foldsInto(s.days, legacy, s.conf, shown(s), today)
                        s = if (fold != null && PeriodDays.isBleeding(f) && r.nextBoolean()) {
                            val d = PeriodDays.tapNewPeriod(s.draft(), today, f, s.pl, today); s.save(d, today, legacy)
                        } else { val d = PeriodDays.logFlow(Draft(s.days, newStarts = s.conf), legacy, today, f, s.pl, today); s.save(d, today, legacy) }
                    }
                    7 -> { val d = PeriodDays.logStart(s.draft(), s.legacy(), day(), s.pl, today); s = s.save(d, today) }   // imports
                    8 -> if (r.nextInt(5) == 0) { s = Store(); check(s, null, step); return@repeat }   // delete all cycle data
                    9 -> {                                      // a future day can't be marked; a day over 2 years back is ignored
                        val fut = SeasonDates.plusDays(today, 1 + r.nextInt(30))
                        assertEquals(step, s.draft(), PeriodDays.tap(s.draft(), s.legacy(), fut, "medium", s.pl, today))
                        val old = SeasonDates.plusDays(today, -(PeriodDays.MAX_BACK_DAYS + 1 + r.nextInt(50)))
                        assertTrue(step, old !in s.save(Draft(s.days + (old to "heavy"), newStarts = s.conf), today).days)
                    }
                    else -> s = s.save(s.draft(), today)        // Save twice
                }
                if (s == Store()) assertEquals(step, 1, s.day(today))
                check(s, prev, step)
            }
        }
    }

    @Test fun corruptedTextNeverThrows() {
        val r = Random(7)
        repeat(2000) {
            val junk = String(CharArray(r.nextInt(80)) { "0123456789-:|#abcdhlmsy~;, ".random(r) })
            PeriodDays.parse(junk); PeriodDays.parseStarts(junk)
            PeriodDays.cycleDay(junk, 28, today)
        }
        assertTrue(PeriodDays.parse("2026-13-40:medium|2026-12-01:medium").keys == setOf("2026-12-01"))
        assertNull(PeriodDays.foldsInto(emptyMap(), emptyList(), emptySet(), emptySet(), "not a date"))
    }
}
