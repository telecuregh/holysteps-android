package com.holysteps.app

import com.holysteps.app.data.BabyLog
import com.holysteps.app.data.BabyLog.Entry
import com.holysteps.app.data.BabyLog.Kind
import com.holysteps.app.data.BabyLog.Measure
import com.holysteps.app.data.BabyLog.Sex
import com.holysteps.app.data.BabyLog.Side
import com.holysteps.app.data.CdcMilestones
import com.holysteps.app.data.Soundscape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale
import java.util.TimeZone

class BabyLogTest {
    private val zone = TimeZone.getTimeZone("America/New_York")
    private val today = "2026-11-20"
    private val dayStart = BabyLog.dayBounds(today, zone).first
    private val baby = BabyLog.Baby("b1", "Ama", "2026-10-30", Sex.GIRL)
    private val min = 60_000L

    @Test fun breastTimerTracksEachSide() {
        var t = BabyLog.startFeed("b1", Side.LEFT, 0)
        t = BabyLog.switchSide(t, Side.RIGHT, 8 * min)
        t = BabyLog.pause(t, 13 * min)
        assertEquals(8 * min, t.leftNow(20 * min))
        assertEquals(5 * min, t.rightNow(20 * min))
        t = BabyLog.switchSide(t, Side.LEFT, 20 * min)
        val e = BabyLog.finish(t, 22 * min, "e1")!!
        assertEquals(600, e.leftSec)
        assertEquals(300, e.rightSec)
        assertEquals(Side.LEFT, e.firstSide)
        assertEquals(Side.RIGHT, BabyLog.nextSide(listOf(e), "b1"))
        assertNull(BabyLog.finish(BabyLog.startFeed("b1", Side.LEFT, 0), 3_000, "x"))
    }

    @Test fun forgottenTimersAreCapped() {
        val e = BabyLog.finish(BabyLog.startSleep("b1", 0), 40L * 3_600_000, "s")!!
        assertEquals(BabyLog.MAX_TIMER_MS, e.durationMs)
    }

    @Test fun summaryCountsTodayAndSplitsSleepAtMidnight() {
        val entries = listOf(
            Entry("s1", "b1", Kind.SLEEP, dayStart - 60 * min, dayStart + 120 * min),     // 2 h of it today
            Entry("f1", "b1", Kind.BREAST, dayStart + 130 * min, dayStart + 150 * min, leftSec = 600, rightSec = 600, firstSide = Side.LEFT),
            Entry("f2", "b1", Kind.BOTTLE, dayStart + 300 * min, ml = 90, milk = BabyLog.Milk.FORMULA),
            Entry("d1", "b1", Kind.DIAPER, dayStart + 310 * min, diaper = BabyLog.Diaper.BOTH),
            Entry("d2", "b1", Kind.DIAPER, dayStart + 320 * min, diaper = BabyLog.Diaper.WET),
            Entry("p1", "", Kind.PUMP, dayStart + 330 * min, ml = 60, ml2 = 50),
            Entry("o1", "other", Kind.BOTTLE, dayStart + 340 * min, ml = 120),
        )
        val s = BabyLog.summary(entries, "b1", dayStart, dayStart + 86_400_000L)
        assertEquals(2, s.feeds)
        assertEquals(1, s.breastFeeds)
        assertEquals(20, s.breastMinutes)
        assertEquals(90, s.bottleMl)
        assertEquals(110, s.pumpedMl)
        assertEquals(120, s.sleepMinutes)
        assertEquals(2, s.wet)
        assertEquals(1, s.dirty)
        assertEquals(dayStart + 300 * min, s.lastFeed)
        assertEquals(dayStart + 120 * min, s.lastWake)
    }

    @Test fun lowDiaperAndFeedCountsAreFlaggedOnlyWithEnoughLog() {
        val now = dayStart + 20 * 3_600_000L
        val few = listOf(Entry("a", "b1", Kind.DIAPER, now - 30 * 3_600_000L, diaper = BabyLog.Diaper.WET),
            Entry("b", "b1", Kind.DIAPER, now - 3_600_000L, diaper = BabyLog.Diaper.WET),
            Entry("c", "b1", Kind.BREAST, now - 2 * 3_600_000L, leftSec = 600))
        val flags = BabyLog.flags(few, baby, now, today)
        assertTrue(flags.any { it.startsWith("Only 1 wet diaper") })
        assertTrue(flags.any { it.startsWith("1 feed logged") })
        // Under a day of logging: no flags yet.
        assertTrue(BabyLog.flags(few.drop(1), baby, now, today).isEmpty())
    }

    @Test fun zeroDiapersAndFeedsAreNeverSkippedAfterAFullDayOfLogging() {
        val now = dayStart + 20 * 3_600_000L
        val sleepOnly = listOf(
            Entry("old", "b1", Kind.SLEEP, now - 30 * 3_600_000L, end = now - 29 * 3_600_000L),
            Entry("recent", "b1", Kind.SLEEP, now - 3_600_000L, end = now - 2 * 3_600_000L),
        )
        val flags = BabyLog.flags(sleepOnly, baby, now, today)
        assertTrue(flags.any { it.startsWith("No wet diapers logged") })
        assertTrue(flags.any { it.startsWith("No feeds logged") })
    }

    @Test fun whoPercentilesMatchTheTables() {
        // The WHO median is the 50th percentile.
        assertEquals(50.0, BabyLog.percentile(Measure.WEIGHT, Sex.BOY, 0, 3.3464)!!, 0.01)
        assertEquals(50.0, BabyLog.percentile(Measure.WEIGHT, Sex.GIRL, 0, 3.2322)!!, 0.01)
        // WHO boys weight-for-age at birth: -2 SD is 2.459 kg and +2 SD is 4.419 kg (the 2.3rd and 97.7th percentiles).
        assertEquals(2.275, BabyLog.percentile(Measure.WEIGHT, Sex.BOY, 0, 2.459)!!, 0.05)
        assertEquals(97.725, BabyLog.percentile(Measure.WEIGHT, Sex.BOY, 0, 4.419)!!, 0.05)
        // valueAt is the inverse of percentile.
        for (p in listOf(3.0, 15.0, 50.0, 85.0, 97.0)) {
            val v = BabyLog.valueAt(Measure.LENGTH, Sex.GIRL, 200, p)!!
            assertEquals(p, BabyLog.percentile(Measure.LENGTH, Sex.GIRL, 200, v)!!, 0.05)
        }
        // Monotonic in value and growing with age.
        assertTrue(BabyLog.valueAt(Measure.HEAD, Sex.BOY, 365, 50.0)!! > BabyLog.valueAt(Measure.HEAD, Sex.BOY, 30, 50.0)!!)
        assertNull(BabyLog.percentile(Measure.WEIGHT, Sex.UNSET, 10, 4.0))
        assertNull(BabyLog.percentile(Measure.WEIGHT, Sex.BOY, 800, 12.0))
        assertEquals("50th percentile", BabyLog.percentileLabel(50.2))
        assertEquals("1st percentile", BabyLog.percentileLabel(1.2))
        assertEquals("2nd percentile", BabyLog.percentileLabel(2.0))
        assertEquals("11th percentile", BabyLog.percentileLabel(11.0))
        assertEquals("below the 0.1st percentile", BabyLog.percentileLabel(0.01))
        assertNotNull(BabyLog.growthNote(2.0))
        assertNull(BabyLog.growthNote(40.0))
    }

    @Test fun ageAndGuides() {
        assertEquals("Born today", BabyLog.ageLabel(today, today))
        assertEquals("5 days old", BabyLog.ageLabel("2026-11-15", today))
        assertEquals("3 weeks old", BabyLog.ageLabel(baby.birth, today))
        assertEquals("4 months old", BabyLog.ageLabel("2026-07-15", today))
        assertEquals("2 years, 1 month old", BabyLog.ageLabel("2024-10-10", today))
        assertEquals(35, BabyLog.sleepGuide(10).minWake)
        assertEquals(240, BabyLog.sleepGuide(500).minWake)
        val (a, b) = BabyLog.nextSleepWindow(10, 1_000_000L)!!
        assertEquals(1_000_000L + 35 * min, a); assertEquals(1_000_000L + 60 * min, b)
        assertEquals(2, BabyLog.milestoneAge(21).months)
        assertEquals(4, BabyLog.milestoneAge(100).months)
        assertEquals(24, BabyLog.milestoneAge(2000).months)
        assertEquals(100, CdcMilestones.AGES.sumOf { a2 -> a2.groups.sumOf { it.items.size } })
    }

    @Test fun units() {
        assertTrue(BabyLog.defaultImperial(Locale.US))
        assertTrue(!BabyLog.defaultImperial(Locale.UK))
        assertEquals("3 oz", BabyLog.formatVolume(89, true))
        assertEquals("90 ml", BabyLog.formatVolume(90, false))
        assertEquals("7 lb 8 oz", BabyLog.formatWeight(3402, true))
        assertEquals("3.40 kg", BabyLog.formatWeight(3402, false))
        assertEquals("19.7 in", BabyLog.formatLength(500, true))
        assertEquals("1 h 5 min", BabyLog.minutes(65 * min))
        assertEquals("12:05 AM", BabyLog.hourMinute(0, 5))
        assertEquals("1:30 PM", BabyLog.hourMinute(13, 30))
    }

    @Test fun storageRoundTripsAndKeepsGrowth() {
        val e = Entry("e1", "b1", Kind.BOTTLE, 1000, ml = 90, milk = BabyLog.Milk.BREAST_MILK, note = "fussy | then ~ fine")
        val back = BabyLog.parse(BabyLog.serialize(listOf(e))).single()
        assertEquals(e.copy(note = "fussy then fine"), back)
        val g = Entry("g1", "b1", Kind.GROWTH, 500, weightG = 3400, lengthMm = 500, headMm = 345)
        val many = (1..(BabyLog.KEEP_ENTRIES + 10)).map { Entry("d$it", "b1", Kind.DIAPER, 1000L + it, diaper = BabyLog.Diaper.WET) }
        val kept = BabyLog.parse(BabyLog.serialize(many + g))
        assertTrue(kept.any { it.id == "g1" })
        assertEquals(BabyLog.KEEP_ENTRIES + 1, kept.size)
        // Bad rows are dropped.
        assertTrue(BabyLog.parse("zz~1~b1~5|bo~bad id~b1~5~0|bo~ok~b1~-1~0").isEmpty())
        val babies = listOf(baby, BabyLog.Baby("b2", "Kofi | twin", "2026-10-30", Sex.BOY))
        assertEquals(listOf(baby, BabyLog.Baby("b2", "Kofi twin", "2026-10-30", Sex.BOY)), BabyLog.parseBabies(BabyLog.serializeBabies(babies)))
        val timers = listOf(BabyLog.switchSide(BabyLog.startFeed("b1", Side.LEFT, 10), Side.RIGHT, 70), BabyLog.startSleep("b2", 5))
        assertEquals(timers, BabyLog.parseTimers(BabyLog.serializeTimers(timers)))
    }

    @Test fun reportForTheDoctor() {
        val now = dayStart + 12 * 3_600_000L
        val entries = listOf(
            Entry("f1", "b1", Kind.BREAST, now - 3 * 3_600_000L, now - 3 * 3_600_000L + 20 * min, leftSec = 600, rightSec = 600, firstSide = Side.LEFT),
            Entry("g1", "b1", Kind.GROWTH, now - 2 * 3_600_000L, weightG = 4000),
        )
        val r = BabyLog.report(entries, baby, now, today, imperial = false, zone = zone)
        assertTrue(r.startsWith("Ama: last 24 hours (3 weeks old)"))
        assertTrue(r.contains("Next breastfeed: start on the right"))
        assertTrue(r.contains("Weight 4.00 kg,"))
        assertTrue(r.contains("percentile"))
        assertTrue(r.endsWith("Not medical advice."))
    }

    @Test fun babySoundsStayOutOfTheSanctuary() {
        assertTrue(Soundscape.sanctuary.none { it.forBaby })
        assertEquals(listOf(Soundscape.WHITE_NOISE, Soundscape.BROWN_NOISE, Soundscape.SHUSH, Soundscape.HEARTBEAT), Soundscape.baby)
    }

    @Test fun kjvVerses() {
        assertTrue(BabyLog.VERSES.any { it.ref == "Psalm 127:3" && it.text == "Lo, children are an heritage of the LORD: and the fruit of the womb is his reward." })
    }
}
