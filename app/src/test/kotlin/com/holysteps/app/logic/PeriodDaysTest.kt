package com.holysteps.app.logic

import com.holysteps.app.data.PeriodDays
import com.holysteps.app.data.PeriodDays.Draft
import com.holysteps.app.data.PeriodDays.HEAVY
import com.holysteps.app.data.PeriodDays.LIGHT
import com.holysteps.app.data.PeriodDays.MEDIUM
import com.holysteps.app.data.PeriodDays.SPOTTING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Period days, as Flo, Clue and Natural Cycles keep them (see PeriodDays). */
class PeriodDaysTest {
    private fun days(vararg pairs: Pair<String, String>) = sortedMapOf(*pairs)

    @Test fun parseAndSerializeRoundTrip() {
        val raw = "2026-12-01:medium|2026-12-02:heavy|2026-11-30:spotting|2026-02-30:medium|bad|2026-12-03:gushing|2026-12-04:LIGHT"
        val d = PeriodDays.parse(raw)
        assertEquals(listOf("2026-11-30", "2026-12-01", "2026-12-02", "2026-12-04"), d.keys.toList())
        assertEquals(LIGHT, d["2026-12-04"])
        assertEquals("2026-11-30:spotting|2026-12-01:medium|2026-12-02:heavy|2026-12-04:light", PeriodDays.serialize(d))
        assertEquals(d, PeriodDays.parse(PeriodDays.serialize(d)))
        assertTrue(PeriodDays.parse(null).isEmpty())
        assertTrue(PeriodDays.parse("").isEmpty())
    }

    @Test fun day2And3StayOnePeriod() {
        val d = days("2026-12-01" to MEDIUM, "2026-12-02" to MEDIUM, "2026-12-03" to HEAVY)
        val p = PeriodDays.periods(d)
        assertEquals(1, p.size)
        assertEquals(PeriodDays.Period("2026-12-01", "2026-12-03", 3, 3), p[0])
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(d, emptyList()))

        // Logging "period start" again on day 2 and day 3 keeps the first day as the start.
        var draft = PeriodDays.logStart(Draft(emptyMap()), emptyList(), "2026-12-01", 5, "2026-12-01")
        draft = PeriodDays.logStart(draft, emptyList(), "2026-12-02", 5, "2026-12-02")
        draft = PeriodDays.logStart(draft, emptyList(), "2026-12-03", 5, "2026-12-03")
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-03"), draft.days.keys.toList())
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(draft.days, emptyList()))
    }

    @Test fun spottingBeforeFlowDoesNotStartThePeriod() {
        val d = days("2026-11-29" to SPOTTING, "2026-11-30" to SPOTTING, "2026-12-01" to LIGHT, "2026-12-02" to MEDIUM)
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(d, emptyList()))
        assertEquals("2026-12-01", PeriodDays.periods(d).single().start)
        // Spotting alone is no period, and spotting never extends one.
        assertTrue(PeriodDays.periods(days("2026-12-01" to SPOTTING)).isEmpty())
        val after = days("2026-12-01" to MEDIUM, "2026-12-02" to MEDIUM, "2026-12-03" to SPOTTING, "2026-12-04" to SPOTTING)
        assertEquals("2026-12-02", PeriodDays.periods(after).single().lastDay)
        // Marking spotting in the calendar never fills in a period.
        val tapped = PeriodDays.tap(Draft(emptyMap()), emptyList(), "2026-12-01", SPOTTING, 5, "2026-12-05")
        assertEquals(mapOf("2026-12-01" to SPOTTING), tapped.days)
    }

    @Test fun aOneDayGapEndsAPeriodAndBleeding12DaysLaterIsANewOne() {
        val d = days(
            "2026-11-01" to MEDIUM, "2026-11-02" to HEAVY, "2026-11-03" to MEDIUM, "2026-11-04" to LIGHT,
            // 2026-11-05: no bleeding, so the period ended on the 4th.
            "2026-11-13" to LIGHT, "2026-11-14" to MEDIUM,
        )
        val p = PeriodDays.periods(d)
        assertEquals(2, p.size)
        assertEquals(PeriodDays.Period("2026-11-01", "2026-11-04", 4, 4), p[0])
        assertEquals("2026-11-13", p[1].start)
        assertEquals(listOf("2026-11-01", "2026-11-13"), PeriodDays.starts(d, emptyList()))
    }

    @Test fun aRun6DaysAfterAStartFoldsIntoIt() {
        val d = days("2026-11-01" to MEDIUM, "2026-11-02" to MEDIUM, "2026-11-03" to LIGHT, "2026-11-07" to LIGHT, "2026-11-08" to LIGHT)
        val p = PeriodDays.periods(d).single()
        assertEquals("2026-11-01", p.start)
        assertEquals("2026-11-08", p.lastDay)
        assertEquals(8, p.lengthDays)
        assertEquals(5, p.loggedDays)
        assertEquals(listOf("2026-11-01"), PeriodDays.starts(d, emptyList()))
    }

    @Test fun learnedPeriodLengthIsTheAverageOfTheLast6() {
        fun period(start: String, len: Int) = PeriodDays.Period(start, start, len, len)
        val ps = listOf(
            period("2026-01-01", 10),   // the 7th from the end: left out
            period("2026-02-01", 4), period("2026-03-01", 4), period("2026-04-01", 5),
            period("2026-05-01", 5), period("2026-06-01", 6), period("2026-07-01", 6),
        )
        assertEquals(5, PeriodDays.learnedPeriodLength(ps, 7))
        // Periods with a single logged day don't teach a length; none at all keeps the fallback.
        assertEquals(7, PeriodDays.learnedPeriodLength(listOf(PeriodDays.Period("2026-07-01", "2026-07-01", 1, 1)), 7))
        assertEquals(7, PeriodDays.learnedPeriodLength(emptyList(), 7))
        // Kept to 2..10 days.
        assertEquals(10, PeriodDays.learnedPeriodLength(listOf(PeriodDays.Period("2026-07-01", "2026-07-14", 14, 14)), 5))
        // A period that may still be going on doesn't pull the average down.
        val now = listOf(PeriodDays.Period("2026-11-01", "2026-11-06", 6, 6), PeriodDays.Period("2026-12-01", "2026-12-02", 2, 2))
        assertEquals(6, PeriodDays.learnedPeriodLength(now, 5, today = "2026-12-03"))
        assertEquals(4, PeriodDays.learnedPeriodLength(now, 5))
        // Learned from real days.
        val d = days("2026-10-01" to MEDIUM, "2026-10-02" to MEDIUM, "2026-10-03" to MEDIUM, "2026-10-04" to LIGHT,
            "2026-11-01" to HEAVY, "2026-11-02" to MEDIUM, "2026-11-03" to MEDIUM, "2026-11-04" to MEDIUM, "2026-11-05" to LIGHT, "2026-11-06" to LIGHT)
        assertEquals(5, PeriodDays.learnedPeriodLength(PeriodDays.periods(d), 7, "2026-12-05"))
    }

    @Test fun prefillNeverGoesPastToday() {
        assertEquals(listOf("2026-12-03", "2026-12-04", "2026-12-05"), PeriodDays.prefill("2026-12-03", 5, "2026-12-05"))
        assertEquals(listOf("2026-12-05"), PeriodDays.prefill("2026-12-05", 5, "2026-12-05"))
        assertEquals(listOf("2026-11-28", "2026-11-29", "2026-11-30", "2026-12-01", "2026-12-02"), PeriodDays.prefill("2026-11-28", 5, "2026-12-05"))
        assertTrue(PeriodDays.prefill("2026-12-06", 5, "2026-12-05").isEmpty())
        // Tapping a new period's first day marks her usual length, never a future day; untapping a day removes only it.
        var draft = PeriodDays.tap(Draft(emptyMap()), emptyList(), "2026-12-03", MEDIUM, 5, "2026-12-05")
        assertEquals(listOf("2026-12-03", "2026-12-04", "2026-12-05"), draft.days.keys.toList())
        draft = PeriodDays.tap(draft, emptyList(), "2026-12-05", MEDIUM, 5, "2026-12-05")
        assertEquals(listOf("2026-12-03", "2026-12-04"), draft.days.keys.toList())
        // A future day can't be marked.
        assertEquals(draft, PeriodDays.tap(draft, emptyList(), "2026-12-06", MEDIUM, 5, "2026-12-05"))
        // A day inside a period already marked is marked alone (day 2, 3…), not as a new period.
        val inside = PeriodDays.tap(Draft(days("2026-11-01" to MEDIUM)), emptyList(), "2026-11-03", HEAVY, 5, "2026-12-05")
        assertEquals(mapOf("2026-11-01" to MEDIUM, "2026-11-03" to HEAVY), inside.days)
        assertEquals(listOf("2026-11-01"), PeriodDays.starts(inside.days, emptyList()))
    }

    @Test fun legacyStartsAreKept() {
        // Periods logged before days were kept stay as starts; nothing is invented for them.
        val d = days("2026-12-01" to MEDIUM, "2026-12-02" to MEDIUM)
        assertEquals(listOf("2026-10-02", "2026-11-01", "2026-12-01"), PeriodDays.starts(d, listOf("2026-11-01", "2026-10-02")))
        assertEquals(listOf("2026-10-02", "2026-11-01"), PeriodDays.starts(emptyMap(), listOf("2026-11-01", "2026-10-02")))
        // Saved starts the days don't explain are the legacy ones.
        assertEquals(listOf("2026-10-02", "2026-11-01"), PeriodDays.legacyStarts(listOf("2026-10-02", "2026-11-01", "2026-12-01"), d))
        // The old bug's data (day 2 saved as a start) folds into one legacy start.
        assertEquals(listOf("2026-11-01"), PeriodDays.legacyStarts(listOf("2026-11-01", "2026-11-02"), emptyMap()))
        // Shown as start + her usual length, never past today and never into the next period.
        assertEquals(listOf("2026-11-01", "2026-11-02", "2026-11-03"), PeriodDays.legacyDays("2026-11-01", 5, "2026-12-05", listOf("2026-11-01", "2026-11-04")))
        assertEquals(listOf("2026-12-04", "2026-12-05"), PeriodDays.legacyDays("2026-12-04", 5, "2026-12-05", listOf("2026-12-04")))
    }

    @Test fun editingALegacyPeriodKeepsItsStart() {
        val legacy = listOf("2026-12-01")
        // Flow logged on day 3 of a period logged earlier: it stays that period, from its first day.
        val flow = PeriodDays.logFlow(Draft(emptyMap()), legacy, "2026-12-03", HEAVY, 5, "2026-12-03")
        assertEquals(mapOf("2026-12-01" to MEDIUM, "2026-12-02" to MEDIUM, "2026-12-03" to HEAVY), flow.days)
        assertEquals(setOf("2026-12-01"), flow.converted)
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(flow.days, legacy - flow.converted))
        // Spotting changes no period.
        val spot = PeriodDays.logFlow(Draft(emptyMap()), legacy, "2026-12-03", SPOTTING, 5, "2026-12-03")
        assertEquals(mapOf("2026-12-03" to SPOTTING), spot.days)
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(spot.days, legacy))
        // "Log period start" again on day 2 of a period logged earlier.
        val again = PeriodDays.logStart(Draft(emptyMap()), legacy, "2026-12-02", 5, "2026-12-02")
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(again.days, legacy - again.converted))
        // Tapping a lighter day of a legacy period makes the period real days; its start stays (it used to unmark the day).
        val tapLight = PeriodDays.tap(Draft(emptyMap()), legacy, "2026-12-01", MEDIUM, 4, "2026-12-10")
        assertEquals(listOf("2026-12-01", "2026-12-02", "2026-12-03", "2026-12-04"), tapLight.days.keys.toList())
        assertEquals(listOf("2026-12-01"), PeriodDays.starts(tapLight.days, legacy - tapLight.converted))
        // Tapping it again (now a real day) unmarks it, which moves the start to the next day.
        val untap = PeriodDays.tap(tapLight, legacy, "2026-12-01", MEDIUM, 4, "2026-12-10")
        assertEquals(listOf("2026-12-02"), PeriodDays.starts(untap.days, legacy - untap.converted))
        // A day logged earlier than a legacy start moves the start back.
        val earlier = PeriodDays.logStart(Draft(emptyMap()), legacy, "2026-11-29", 5, "2026-12-05")
        assertEquals(listOf("2026-11-29"), PeriodDays.starts(earlier.days, legacy - earlier.converted))
    }

    @Test fun removingAPeriodRemovesItsDays() {
        val d = days("2026-10-31" to SPOTTING, "2026-11-01" to MEDIUM, "2026-11-02" to SPOTTING, "2026-11-03" to LIGHT, "2026-12-01" to MEDIUM)
        val left = PeriodDays.removePeriod(d, "2026-11-01")
        assertEquals(mapOf("2026-10-31" to SPOTTING, "2026-12-01" to MEDIUM), left)
        assertEquals(d, PeriodDays.removePeriod(d, "2026-09-01"))
        assertFalse(PeriodDays.startsNewPeriod(d, "2026-11-05"))
        assertTrue(PeriodDays.startsNewPeriod(d, "2026-11-20"))
    }

    // ── "Is this a new period?" ──

    @Test fun aConfirmedStartAfterALegacyGuessIsDayOne() {
        // Onboarding guessed Nov 28; her period really started Dec 5 (7 days later) and she said "Yes, a new period".
        val legacy = listOf("2026-11-28")
        val shown = PeriodDays.shownLegacy(legacy, emptyMap(), emptySet(), 5, "2026-12-05").keys
        val fold = PeriodDays.foldsInto(emptyMap(), legacy, emptySet(), shown, "2026-12-05")
        assertEquals(PeriodDays.Fold("2026-11-28", 7), fold)
        val draft = PeriodDays.tapNewPeriod(Draft(emptyMap()), "2026-12-05", MEDIUM, 5, "2026-12-05")
        assertEquals(setOf("2026-12-05"), draft.newStarts)
        val starts = PeriodDays.starts(draft.days, legacy, draft.newStarts)
        assertEquals(listOf("2026-12-05"), starts)                        // the guess is dropped
        assertEquals(1, com.holysteps.app.data.SeasonDates.daysBetween(starts.last(), "2026-12-05") + 1)
        // Saved and read back, the guess isn't a legacy start any more either.
        assertTrue(PeriodDays.legacyStarts(starts + legacy, draft.days, draft.newStarts).isEmpty())
    }

    @Test fun aConfirmedStartAfterRealDaysIsASecondPeriod() {
        val logged = days("2026-11-27" to MEDIUM, "2026-11-28" to MEDIUM, "2026-11-29" to LIGHT)
        val fold = PeriodDays.foldsInto(logged, emptyList(), emptySet(), emptySet(), "2026-12-05")
        assertEquals(PeriodDays.Fold("2026-11-27", 8), fold)
        val draft = PeriodDays.tapNewPeriod(Draft(logged), "2026-12-05", HEAVY, 5, "2026-12-05")
        val ps = PeriodDays.periods(draft.days, draft.newStarts)
        assertEquals(2, ps.size)
        assertEquals("2026-11-29", ps[0].lastDay)                          // the earlier period ends at its last bleeding day
        assertEquals(listOf("2026-11-27", "2026-12-05"), PeriodDays.starts(draft.days, emptyList(), draft.newStarts))
        // Not folded back when the saved starts are merged again.
        assertEquals(listOf("2026-11-27", "2026-12-05"), PeriodDays.mergeKeeping(listOf("2026-11-27", "2026-12-05"), draft.newStarts))
    }

    @Test fun answeringNoKeepsOnePeriod() {
        val logged = days("2026-11-27" to MEDIUM, "2026-11-28" to MEDIUM)
        val no = PeriodDays.tap(Draft(logged), emptyList(), "2026-12-03", MEDIUM, 5, "2026-12-05")
        assertEquals(listOf("2026-11-27"), PeriodDays.starts(no.days, emptyList(), no.newStarts))
        assertEquals(1, PeriodDays.periods(no.days).size)
        // No question for a day 2 (the day before bled) or for a day far from any period.
        assertNull(PeriodDays.foldsInto(logged, emptyList(), emptySet(), emptySet(), "2026-11-29"))
        assertNull(PeriodDays.foldsInto(logged, emptyList(), emptySet(), emptySet(), "2026-12-20"))
        // Untapping a confirmed start forgets it.
        val yes = PeriodDays.tapNewPeriod(Draft(logged), "2026-12-03", MEDIUM, 5, "2026-12-05")
        assertTrue(PeriodDays.tap(yes, emptyList(), "2026-12-03", MEDIUM, 5, "2026-12-05").newStarts.isEmpty())
    }

    @Test fun aLegacyPeriodCanBeRemoved() {
        val legacy = listOf("2026-10-01", "2026-11-01")
        val d = PeriodDays.removeLegacy(Draft(emptyMap()), "2026-11-01")
        assertEquals(listOf("2026-10-01"), PeriodDays.starts(d.days, legacy - d.converted, d.newStarts))
        assertEquals(setOf("2026-11-01", "2026-11-02"), PeriodDays.shownLegacy(listOf("2026-11-01"), emptyMap(), emptySet(), 2, "2026-12-05").keys)
    }

    @Test fun confirmedStartsRoundTrip() {
        val s = setOf("2026-12-05", "2026-11-02")
        assertEquals(s, PeriodDays.parseStarts(PeriodDays.serializeStarts(s)))
        assertEquals("2026-11-02|2026-12-05", PeriodDays.serializeStarts(s + "bad"))
    }
}
