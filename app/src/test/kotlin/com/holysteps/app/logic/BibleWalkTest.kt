package com.holysteps.app.logic

import com.holysteps.app.data.BibleWalk
import com.holysteps.app.data.STEP_LENGTH_KM
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.*
import org.junit.Test

class BibleWalkTest {
    private val perKm = (1.0 / STEP_LENGTH_KM).toInt() + 1        // steps that surely cover a kilometer

    @Test fun theWholeBible() {
        assertEquals(66, BibleWalk.BOOKS.size)
        assertEquals(1189, BibleWalk.TOTAL)
        assertEquals(929, BibleWalk.BOOKS.filter { it.testament == "Old Testament" }.sumOf { it.chapters })
        assertEquals(260, BibleWalk.BOOKS.filter { it.testament == "New Testament" }.sumOf { it.chapters })
        assertEquals("Genesis 1", BibleWalk.label(1))
        assertEquals("Genesis 50", BibleWalk.label(50))
        assertEquals("Exodus 1", BibleWalk.label(51))
        assertEquals("Malachi 4", BibleWalk.label(929))
        assertEquals("Matthew 1", BibleWalk.label(930))
        assertEquals("Revelation 22", BibleWalk.label(1189))
        assertEquals("Revelation 22", BibleWalk.label(5000))
        assertEquals("Genesis 1", BibleWalk.label(0))
        val psalm23 = BibleWalk.BOOKS.takeWhile { it.name != "Psalms" }.sumOf { it.chapters } + 23
        assertEquals("Psalm 23", BibleWalk.label(psalm23))
    }

    @Test fun booksAndMilestones() {
        assertEquals(0, BibleWalk.booksDone(49))
        assertEquals(1, BibleWalk.booksDone(50))
        assertEquals(39, BibleWalk.booksDone(929))
        assertEquals(66, BibleWalk.booksDone(1189))
        assertEquals("You finished Genesis!", BibleWalk.milestone(50))
        assertNull(BibleWalk.milestone(49))
        assertNull(BibleWalk.milestone(0))
        assertEquals("You walked through the Law, Genesis to Deuteronomy!", BibleWalk.milestone(187))
        assertEquals("You walked through the whole Old Testament!", BibleWalk.milestone(929))
        assertEquals("You walked through the whole Bible, Genesis to Revelation!", BibleWalk.milestone(1189))
        assertEquals("https://www.biblegateway.com/passage/?search=1+Samuel+3&version=KJV", BibleWalk.readUrl(BibleWalk.BOOKS.takeWhile { it.name != "1 Samuel" }.sumOf { it.chapters } + 3))
    }

    @Test fun walkingOpensChapters() {
        val start = "2026-11-01"; val today = "2026-11-03"
        val notYet = BibleWalk.progress("", "", 0, 0, emptyMap(), 0, today)
        assertFalse(notYet.started)
        val h = mapOf("2026-10-31" to 50_000, "2026-11-01" to perKm * 2, "2026-11-02" to perKm, "2026-11-03" to 100)
        val p = BibleWalk.progress(start, "", 0, 9, h, perKm, today)        // today: the live count is higher
        assertTrue(p.started)
        assertEquals(4, p.unlocked)                                           // the day before starting doesn't count
        assertEquals(4, p.read)                                               // never more read than opened
        assertEquals(0, p.waiting)
        assertTrue(p.stepsToNext in 1..BibleWalk.stepsPerChapter())
        val all = BibleWalk.progress(start, "", 2_000_000L, 0, emptyMap(), 0, today)
        assertTrue(all.finished)
        assertEquals(0, all.stepsToNext)
        assertEquals(1189, all.unlocked)
        // Starting in the future (clock changed): nothing yet.
        assertFalse(BibleWalk.progress("2026-12-01", "", 0, 0, h, 0, today).started)
    }

    @Test fun oldDaysAreBankedNotLost() {
        val start = "2025-01-01"
        val today = "2026-11-12"
        val h = HashMap<String, Int>()
        var d = start
        while (d <= today) { h[d] = perKm; d = SeasonDates.plusDays(d, 1) }
        val before = BibleWalk.progress(start, "", 0, 0, h, 0, today)
        val (to, bank) = BibleWalk.rebank(start, "", 0, h, today)!!
        assertEquals(SeasonDates.plusDays(today, -BibleWalk.BANK_AFTER_DAYS), to)
        // The history now forgets everything before the cutoff: the total stays the same.
        val trimmed = h.filterKeys { it >= to }
        val after = BibleWalk.progress(start, to, bank, 0, trimmed, 0, today)
        assertEquals(before.unlocked, after.unlocked)
        assertEquals(before.km, after.km, 1e-6)
        assertNull(BibleWalk.rebank(start, to, bank, trimmed, today))         // nothing more to move today
        assertNull(BibleWalk.rebank("", "", 0, h, today))
    }
}
