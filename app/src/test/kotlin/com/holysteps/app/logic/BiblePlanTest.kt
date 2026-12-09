package com.holysteps.app.logic

import com.holysteps.app.data.BiblePlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiblePlanTest {
    @Test fun wholeBibleIsCovered() {
        assertEquals(1189, BiblePlan.TOTAL_CHAPTERS)
        assertEquals(1189, (1..BiblePlan.DAYS).sumOf { BiblePlan.chapterCount(it) })
    }

    @Test fun startsAtGenesisOneAndEndsAtRevelation() {
        assertEquals("Genesis 1-3", BiblePlan.reading(1))
        assertEquals("Revelation" to 22, BiblePlan.chapters(365).last())
        assertTrue(BiblePlan.reading(365).startsWith("Revelation"))
    }

    @Test fun everyDayHasThreeOrFourChapters() {
        (1..BiblePlan.DAYS).forEach { assertTrue(BiblePlan.chapterCount(it) in 3..4) }
    }

    @Test fun dayAfterAYearStartsAgain() {
        assertEquals(BiblePlan.reading(1), BiblePlan.reading(366))
    }
}
