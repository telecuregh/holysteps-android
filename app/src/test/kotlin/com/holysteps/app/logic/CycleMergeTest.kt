package com.holysteps.app.logic

import com.holysteps.app.data.CycleSigns
import org.junit.Assert.assertEquals
import org.junit.Test

/** Logging "period start" again on day 2, 3… of a period keeps it one period (it used to start over at Day 1). */
class CycleMergeTest {
    @Test fun daysOfOnePeriodStayOnePeriod() {
        assertEquals(listOf("2026-12-01"), CycleSigns.mergeStarts(listOf("2026-12-01", "2026-12-02", "2026-12-04")))
    }

    @Test fun anEarlierDayMovesTheStartBack() {
        assertEquals(listOf("2026-11-29"), CycleSigns.mergeStarts(listOf("2026-12-01", "2026-11-29")))
    }

    @Test fun aNewCycleIsStillANewPeriod() {
        assertEquals(listOf("2026-11-03", "2026-12-01"), CycleSigns.mergeStarts(listOf("2026-11-03", "2026-11-05", "2026-12-01", "2026-12-03")))
    }

    @Test fun currentStartRepairsAPeriodLoggedTwice() {
        // The bug's saved data: day 2 logged as a new start.
        assertEquals("2026-12-01", CycleSigns.currentStart("2026-12-02", "2026-11-03|2026-12-01|2026-12-02"))
        assertEquals("", CycleSigns.currentStart("", ""))
        assertEquals(28, CycleSigns.predictedCycleLength(CycleSigns.mergeStarts(listOf("2026-11-03", "2026-12-01", "2026-12-02")), 28))
    }
}
