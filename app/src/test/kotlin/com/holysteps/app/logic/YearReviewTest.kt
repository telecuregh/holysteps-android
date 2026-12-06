package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class YearReviewTest {
    private fun ms(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { set(y, m - 1, d, 12, 0, 0) }.timeInMillis

    @Test fun window() {
        assertNull(YearReview.reviewYear("2026-11-20"))
        assertNull(YearReview.reviewYear("2026-12-14"))
        assertEquals(2026, YearReview.reviewYear("2026-12-15"))
        assertEquals(2026, YearReview.reviewYear("2027-01-31"))
        assertNull(YearReview.reviewYear("2027-02-01"))
    }

    @Test fun countsOnlyTheYear() {
        val state = AppState(
            activeDays = setOf("2026-03-01", "2026-03-02", "2025-12-31"),
            stepHistory = mapOf("2026-05-01" to 10_000, "2026-05-02" to 4_000, "2025-12-31" to 99_999),
            prayerRequests = listOf(
                PrayerRequest("a", "Mom's surgery", "Mom", ms(2026, 2, 1), answeredMs = ms(2026, 2, 10), testimony = "Home in two days"),
                PrayerRequest("b", "New job", "", ms(2026, 6, 1), answeredMs = ms(2026, 7, 1)),
                PrayerRequest("c", "Old one", "", ms(2025, 6, 1), answeredMs = ms(2025, 7, 1))
            ),
            quizLog = mapOf("2026-12-01" to 3, "2026-12-02" to 2, "2025-12-30" to 3),
            seasonDoors = setOf("advent_2026:1", "advent_2026:2", "lent_2027:1")
        )
        val s = YearReview.compute(state, 2026)
        assertEquals(2, s.prayerDays)
        assertEquals(14_000L, s.steps)
        assertEquals("2026-05-01" to 10_000, s.bestStepDay)
        assertEquals(2, s.prayersPlanted)
        assertEquals(2, s.prayersAnswered)
        assertEquals("a", s.answeredExample?.id)          // the one with a story
        assertEquals(5, s.quizCorrect)
        assertEquals(2, s.quizDays)
        assertEquals(2, s.adventDoors)
        assertTrue(s.worthShowing)
        assertFalse(YearReview.compute(AppState(), 2026).worthShowing)
    }
}
