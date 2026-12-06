package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

class FreedomLifeInsightsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private val now0 = 1_800_000_000_000L
    private val midnight = now0 - now0 % DAY_MS
    private val hour = 3_600_000L
    private val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { timeZone = utc }

    private fun at(daysAgo: Int, h: Int) = midnight - daysAgo * DAY_MS + h * hour
    private fun nowAt(h: Int) = midnight + h * hour
    private fun date(daysAgo: Int) = fmt.format(java.util.Date(at(daysAgo, 12)))

    private fun struggle(createdDaysAgo: Int = 200, freeDays: Int = 10, runs: List<FreedomRun> = emptyList()) =
        FreedomStruggle("s1", FreedomKind.PORN, createdMs = midnight - createdDaysAgo * DAY_MS, streakStartMs = midnight - freeDays * DAY_MS, pastRuns = runs)

    private fun urge(daysAgo: Int, h: Int, outcome: UrgeOutcome = UrgeOutcome.RODE_IT_OUT, triggers: Set<UrgeTrigger> = emptySet(), intensity: Int = 3) =
        UrgeLog(at(daysAgo, h), "s1", intensity, triggers, outcome)

    private fun report(
        s: FreedomStruggle = struggle(), urges: List<UrgeLog> = emptyList(), checkIns: List<FreedomCheckIn> = emptyList(),
        now: Long = nowAt(10), signals: LifeSignals = LifeSignals()
    ) = lifeInsightReport(FreedomState(struggles = listOf(s), activeId = s.id, urges = urges, checkIns = checkIns), s.id, now, signals, utc)

    private fun LifeInsightReport.ids() = insights.map { it.id }

    @Test fun withTooLittleLoggedItSaysNothing() {
        val r = report(urges = listOf(urge(1, 22), urge(2, 22)))
        assertTrue(r.insights.isEmpty())
        assertNull(r.riskMap)
        assertFalse(r.enoughData)
        assertEquals(8, r.weeks.size)
    }

    @Test fun anUnknownStruggleGivesAnEmptyReport() {
        val r = lifeInsightReport(FreedomState(), "nope", nowAt(10), zone = utc)
        assertTrue(r.insights.isEmpty())
        assertNull(r.riskMap)
    }

    @Test fun headsUpOnlyWhenTheHardStretchIsNowOrAboutToStart() {
        val urges = (1..6).map { urge(it, if (it % 2 == 0) 22 else 23) }
        val inIt = report(urges = urges, now = nowAt(22)).insights.first { it.id == "heads_up" }
        assertEquals(InsightTone.HEADS_UP, inIt.tone)
        assertTrue(inIt.title.contains("in one of your harder stretches"))
        val soon = report(urges = urges, now = nowAt(19)).insights.first { it.id == "heads_up" }
        assertTrue(soon.title.contains("coming up"))
        assertFalse("heads_up" in report(urges = urges, now = nowAt(10)).ids())
        assertFalse("heads_up" in report(urges = urges, now = nowAt(14)).ids())
    }

    @Test fun headsUpHandlesTheStretchThatCrossesMidnight() {
        val urges = (1..6).map { urge(it, 23) }
        assertTrue("heads_up" in report(urges = urges, now = nowAt(2)).ids())
    }

    @Test fun slipsThatClusterAtOneTimeOfDayAreNamed() {
        val urges = listOf(
            urge(2, 23, UrgeOutcome.SLIPPED), urge(5, 0, UrgeOutcome.SLIPPED), urge(9, 22, UrgeOutcome.SLIPPED),
            urge(3, 10), urge(4, 14)
        )
        val i = report(urges = urges).insights.first { it.id == "slip_window" }
        assertTrue(i.title.contains("late at night"))
        assertTrue(i.body.startsWith("3 of your 3 slips"))
    }

    @Test fun aSlipRecordedTwoWaysCountsOnce() {
        val run = FreedomRun(at(30, 8), at(5, 23))
        val r = report(s = struggle(runs = listOf(run)), urges = listOf(urge(5, 22, UrgeOutcome.SLIPPED)))
        assertEquals(1, r.hardMoments)
        val other = FreedomRun(at(60, 8), at(40, 9))
        assertEquals(2, report(s = struggle(runs = listOf(run, other)), urges = listOf(urge(5, 22, UrgeOutcome.SLIPPED))).hardMoments)
    }

    @Test fun triggerThatKeepsEndingInSlipsAndOneThatNeverDoes() {
        val lonely = Triple(UrgeTrigger.LONELY, listOf(UrgeOutcome.SLIPPED, UrgeOutcome.SLIPPED, UrgeOutcome.RODE_IT_OUT), 0)
        val urges = buildList {
            var d = 1
            lonely.second.forEach { add(urge(d++, 11, it, setOf(UrgeTrigger.LONELY))) }
            repeat(4) { add(urge(d++, 15, UrgeOutcome.RODE_IT_OUT, setOf(UrgeTrigger.TIRED))) }
            repeat(3) { add(urge(d++, 9, UrgeOutcome.RODE_IT_OUT, setOf(UrgeTrigger.BORED))) }
        }
        val ins = report(urges = urges).insights
        val hard = ins.first { it.id == "trigger_hard" }
        assertEquals("Feeling lonely is your hardest trigger", hard.title)
        assertTrue(hard.body.startsWith("You slipped on 2 of 3 urges"))
        assertEquals("You hold up well when you're tired", ins.first { it.id == "trigger_strong" }.title)
    }

    @Test fun twoWeeksAgainstTheTwoBefore() {
        val s = struggle(createdDaysAgo = 100)
        val fewer = report(s = s, urges = listOf(urge(15, 10), urge(17, 10), urge(20, 10), urge(25, 10), urge(3, 10)))
        assertTrue("fewer" in fewer.ids())
        val more = report(s = s, urges = listOf(urge(20, 10), urge(2, 10), urge(4, 10), urge(6, 10), urge(8, 10)))
        assertTrue("more" in more.ids())
        // Too new to compare two fortnights.
        assertFalse("fewer" in report(s = struggle(createdDaysAgo = 20), urges = listOf(urge(15, 10), urge(17, 10), urge(20, 10), urge(25, 10), urge(3, 10))).ids())
    }

    @Test fun nearWhereRunsUsuallyEndVersusPastIt() {
        fun runs() = listOf(
            FreedomRun(at(60, 8), at(57, 8)), FreedomRun(at(50, 8), at(47, 8)), FreedomRun(at(40, 8), at(36, 8))
        )
        val near = report(s = struggle(freeDays = 3, runs = runs()))
        assertEquals(InsightTone.HEADS_UP, near.insights.first { it.id == "near_wall" }.tone)
        val past = report(s = struggle(freeDays = 8, runs = runs()))
        assertTrue("past_wall" in past.ids())
        assertFalse("near_wall" in past.ids())
        assertFalse("near_wall" in report(s = struggle(freeDays = 1, runs = runs())).ids())
    }

    @Test fun runsGettingLonger() {
        val lens = listOf(1, 2, 1, 6, 7, 8)
        var cursor = 100
        val runs = lens.map { l -> FreedomRun(at(cursor, 8), at(cursor - l, 8)).also { cursor -= l + 2 } }
        assertTrue("longer_runs" in report(s = struggle(freeDays = 0, runs = runs)).ids())
    }

    @Test fun goingQuietBeforeSlips() {
        val history = (30..40).map { FreedomCheckIn(date(it), "s1", DayStatus.FREE) }
        val urges = listOf(urge(20, 12, UrgeOutcome.SLIPPED), urge(15, 12, UrgeOutcome.SLIPPED), urge(10, 12, UrgeOutcome.SLIPPED))
        assertTrue("quiet" in report(urges = urges, checkIns = history).ids())
        // The same slips, each after two days of checking in, are not the pattern.
        val steady = history + listOf(11, 12, 16, 17, 21, 22).map { FreedomCheckIn(date(it), "s1", DayStatus.FREE) }
        assertFalse("quiet" in report(urges = urges, checkIns = steady).ids())
        // Slips from before the person ever checked in can't be judged.
        assertFalse("quiet" in report(urges = urges, checkIns = emptyList()).ids())
    }

    private fun lifeDays(hardOn: Set<Int>) = (1..12).map { FreedomCheckIn(date(it), "s1", DayStatus.FREE) } to
        hardOn.map { urge(it, 12) }

    @Test fun poorSleepLiningUpWithHardDays() {
        val (checkIns, urges) = lifeDays(setOf(1, 2, 3, 4, 6))
        val sleep = (1..12).associate { date(it) to if (it <= 5) "poor" else "okay" }
        val r = report(urges = urges, checkIns = checkIns, signals = LifeSignals(sleepByDate = sleep))
        val i = r.insights.first { it.id == "sleep" }
        assertTrue(i.body.contains("80%"))
        assertTrue(i.body.contains("14%"))
        // No difference, no insight.
        val flat = (1..12).associate { date(it) to "okay" }
        assertFalse("sleep" in report(urges = urges, checkIns = checkIns, signals = LifeSignals(sleepByDate = flat)).ids())
        // Too few poor nights to say anything.
        val few = (1..12).associate { date(it) to if (it <= 2) "poor" else "okay" }
        assertFalse("sleep" in report(urges = urges, checkIns = checkIns, signals = LifeSignals(sleepByDate = few)).ids())
    }

    @Test fun lowMoodLiningUpWithHardDays() {
        val (checkIns, urges) = lifeDays(setOf(1, 2, 3, 4))
        val mood = (1..12).associate { date(it) to if (it <= 5) 2 else 4 }
        assertTrue("mood" in report(urges = urges, checkIns = checkIns, signals = LifeSignals(moodByDate = mood)).ids())
    }

    @Test fun stillDaysAgainstActiveDays() {
        val (checkIns, urges) = lifeDays(setOf(1, 2, 3, 4, 5, 6))
        val steps = (1..12).associate { date(it) to if (it <= 6) 2000 else 9000 }
        val i = report(urges = urges, checkIns = checkIns, signals = LifeSignals(stepsByDate = steps)).insights.first { it.id == "steps" }
        assertTrue(i.body.contains("5,500"))
        // The opposite pattern (more steps, harder days) is not reported as a finding.
        val reversed = (1..12).associate { date(it) to if (it <= 6) 9000 else 2000 }
        assertFalse("steps" in report(urges = urges, checkIns = checkIns, signals = LifeSignals(stepsByDate = reversed)).ids())
    }

    @Test fun todayIsNeverJudgedBecauseItIsStillHappening() {
        val checkIns = (0..11).map { FreedomCheckIn(date(it), "s1", DayStatus.FREE) }
        val urges = (0..4).map { urge(it, 11) }
        val sleep = (0..11).associate { date(it) to if (it <= 4) "poor" else "okay" }
        // Poor-sleep days are 0..4, but day 0 (today) is dropped, leaving 4 flagged days.
        val r = report(urges = urges, checkIns = checkIns, now = nowAt(13), signals = LifeSignals(sleepByDate = sleep))
        assertTrue("sleep" in r.ids())
        val tight = (0..11).associate { date(it) to if (it <= 3) "poor" else "okay" }
        assertFalse("sleep" in report(urges = (0..3).map { urge(it, 11) }, checkIns = checkIns, now = nowAt(13), signals = LifeSignals(sleepByDate = tight)).ids())
    }

    @Test fun strengthsAreNamedToo() {
        val urges = listOf(
            urge(1, 10, UrgeOutcome.REACHED_OUT, intensity = 5), urge(2, 10, UrgeOutcome.REACHED_OUT, intensity = 4),
            urge(3, 10, UrgeOutcome.RODE_IT_OUT, intensity = 5), urge(4, 10, UrgeOutcome.SLIPPED, intensity = 4)
        )
        val checkIns = (1..10).map { FreedomCheckIn(date(it), "s1", DayStatus.FREE) }
        val ids = report(urges = urges, checkIns = checkIns).ids()
        assertTrue("reached_out" in ids)
        assertTrue("intense_held" in ids)
        assertTrue("steady" in ids)
    }

    @Test fun theMapAndTheWeeksAddUp() {
        val urges = listOf(urge(1, 12), urge(2, 12), urge(3, 12), urge(10, 22), urge(20, 6))
        val r = report(urges = urges, now = nowAt(13))
        val map = r.riskMap!!
        assertEquals(5, map.total)
        assertEquals(5, map.cells.sumOf { it.sum() })
        assertEquals(listOf(0, 0, 0, 0, 0, 1, 1, 3), r.weeks.map { it.hard })
        assertEquals(1, r.weeks[6].hard)
        assertEquals(3, r.weeks[7].hard)
        assertTrue(r.enoughData)
    }

    @Test fun insightsAreOrderedHeadsUpThenPatternsThenStrengths() {
        val urges = (1..6).map { urge(it, 22, UrgeOutcome.REACHED_OUT) }
        val r = report(urges = urges, now = nowAt(22))
        val tones = r.insights.map { it.tone }
        assertEquals(tones.sortedBy { it.ordinal }, tones)
        assertEquals(InsightTone.HEADS_UP, tones.first())
    }
}
