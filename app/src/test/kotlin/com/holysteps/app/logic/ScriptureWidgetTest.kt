package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ScriptureWidgetTest {
    private val ny = TimeZone.getTimeZone("America/New_York")
    private fun at(h: Int, m: Int = 0, d: Int = 13) = Calendar.getInstance(ny).apply { clear(); set(2026, 10, d, h, m) }.timeInMillis
    private fun hourOf(ms: Long) = Calendar.getInstance(ny).apply { timeInMillis = ms }.get(Calendar.HOUR_OF_DAY)

    @Test fun slotsByHour() {
        assertEquals(DaySlot.EVENING, DaySlot.at(4)); assertEquals(DaySlot.MORNING, DaySlot.at(5))
        assertEquals(DaySlot.MORNING, DaySlot.at(11)); assertEquals(DaySlot.AFTERNOON, DaySlot.at(12))
        assertEquals(DaySlot.AFTERNOON, DaySlot.at(16)); assertEquals(DaySlot.EVENING, DaySlot.at(17)); assertEquals(DaySlot.EVENING, DaySlot.at(23))
    }

    @Test fun eveningKeepsItsVerseAfterMidnight() {
        val (s1, d1) = ScriptureWidget.slotNow(at(23), ny)
        val (s2, d2) = ScriptureWidget.slotNow(at(1, d = 14), ny)
        assertEquals(s1, s2); assertEquals(d1, d2)
        assertEquals(ScriptureWidget.wordFor(s1, true, d1), ScriptureWidget.wordFor(s2, true, d2))
    }

    @Test fun refreshesAtTheNextSlotChange() {
        assertEquals(12, hourOf(ScriptureWidget.nextSlotChange(at(9), ny)))
        assertEquals(17, hourOf(ScriptureWidget.nextSlotChange(at(12), ny)))
        assertEquals(5, hourOf(ScriptureWidget.nextSlotChange(at(20), ny)))
        assertEquals(5, hourOf(ScriptureWidget.nextSlotChange(at(2, d = 14), ny)))
    }

    @Test fun changesDailyAndSlotsDiffer() {
        for (day in 20000..20030) {
            val m = ScriptureWidget.wordFor(DaySlot.MORNING, true, day)
            assertNotEquals(m, ScriptureWidget.wordFor(DaySlot.MORNING, true, day + 1))
            assertNotEquals(m.text, ScriptureWidget.wordFor(DaySlot.AFTERNOON, true, day).text)
        }
    }

    @Test fun wellnessModeShowsNoFaithText() {
        val words = Regex("\\b(god|lord|jesus|christ|amen|pray|prayer|scripture|bible|psalm|holy spirit)\\b", RegexOption.IGNORE_CASE)
        (ScriptureWidget.MORNING_REFLECTIONS + ScriptureWidget.AFTERNOON_REFLECTIONS + ScriptureWidget.EVENING_REFLECTIONS).forEach {
            assertFalse("faith word in wellness widget: $it", words.containsMatchIn(it.text + " " + it.reference))
        }
        for (slot in DaySlot.values()) for (day in 0..40) {
            val w = ScriptureWidget.wordFor(slot, faith = false, slotDay = day)
            assertFalse(words.containsMatchIn(w.text))
        }
    }

    @Test fun versesFitAWidget() {
        (ScriptureWidget.MORNING_VERSES + ScriptureWidget.AFTERNOON_VERSES + ScriptureWidget.EVENING_VERSES).forEach {
            assertTrue("too long for the widget: ${it.reference}", it.text.length <= 190)
            assertTrue(it.reference.isNotBlank())
        }
    }
}
