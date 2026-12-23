package com.holysteps.app

import com.holysteps.app.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class VisionBookTest {
    @Test fun progressAndYearRollover() {
        val g = VisionGoal(2026, title="My plan", milestones=listOf("Start","Finish"),
            checked=setOf("Start","removed"), photo="abc", memory="Story")
        assertEquals(1,g.progress(999))
        val next = g.nextYear()
        assertEquals(2027,next.year)
        assertEquals(listOf("Finish"),next.milestones)
        assertEquals(g.id,next.origin)
        assertEquals("",next.memory)
        assertEquals(0,next.progress(500))
        val b = VisionBook(listOf(g,next),mapOf(2026 to "Thankful"))
        assertEquals(b,VisionBook.decode(b.encode()))
        assertEquals(2,b.put(g.copy(title="Updated")).goals.size)
    }

    @Test fun activityNeverCountsAnotherYearTomorrowOrTodayTwice() {
        val state = AppState(todaySteps=600, stepHistory=mapOf("2025-12-31" to 500,"2026-01-01" to 200,
            "2026-01-02" to 400, "2026-01-03" to 100), activeDays=setOf("2025-12-31","2026-01-02"),
            visionReadDays=setOf("2026-01-01","2026-01-02"), programDates=setOf("2026-01-02"))
        val counts = VisionBook.counts(state,2026,"2026-01-02")
        assertEquals(800,counts["Steps"])
        assertEquals(2,counts["Bible reading days"])
        assertEquals(1,counts["Workout days"])
        assertEquals(1,counts["Prayer days"])
        assertEquals(0,VisionBook.counts(state,2027,"2026-01-02")["Steps"])
    }

    @Test fun privateBoardDoesNotTravelWithWebLink() {
        val source = JSONObject().put("shared",JSONObject().put(VisionBook.FILE,"private"))
        assertFalse(LinkPayload.forComputer(source).getJSONObject("shared").has(VisionBook.FILE))
        assertTrue(source.getJSONObject("shared").has(VisionBook.FILE))
        assertTrue(VisionBook.FILE in Backup.SHARED_FILES)
    }
}
