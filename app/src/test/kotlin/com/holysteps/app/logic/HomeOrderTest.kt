package com.holysteps.app.logic

import com.holysteps.app.data.HomeOrder
import com.holysteps.app.data.HomeOrder.Section
import org.junit.Assert.assertEquals
import org.junit.Test

/** Home follows the day: what fits now is on top, and every section shows exactly once whatever the hour. */
class HomeOrderTest {
    @Test fun morningStartsWithTheVerseAndTodaysSteps() = assertEquals(listOf(Section.VERSE, Section.STEPS), HomeOrder.forHour(7).take(2))
    @Test fun afternoonStartsWithRightNow() = assertEquals(Section.RIGHT_NOW, HomeOrder.forHour(13).first())
    @Test fun eveningStartsWithWindingDown() = assertEquals(Section.SUGGESTIONS, HomeOrder.forHour(19).first())
    @Test fun everySectionOnceAtEveryHour() {
        for (h in 0..23) assertEquals("hour $h", Section.values().toSet(), HomeOrder.forHour(h).toSet())
        for (h in 0..23) assertEquals("hour $h", Section.values().size, HomeOrder.forHour(h).size)
    }
}
