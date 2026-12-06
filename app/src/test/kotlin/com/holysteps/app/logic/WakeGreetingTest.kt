package com.holysteps.app.logic

import com.holysteps.app.data.WakeAlarm
import org.junit.Assert.assertEquals
import org.junit.Test

class WakeGreetingTest {
    @Test fun greetsByTimeOfDay() {
        assertEquals("Good morning, Sam ☀️", WakeAlarm.greeting("Sam", 6))
        assertEquals("Good afternoon 🌤️", WakeAlarm.greeting("", 14))
        assertEquals("Good evening, Sam 🌙", WakeAlarm.greeting("Sam", 21))
    }

    @Test fun dropsGoodMorningLineOutsideMorning() {
        val lines = listOf("Good morning. Let's pray.", "Lord, guide me.", "Amen.")
        assertEquals(lines, WakeAlarm.linesForHour(lines, 7))
        assertEquals(lines.drop(1), WakeAlarm.linesForHour(lines, 21))
    }
}
