package com.holysteps.app.logic

import com.holysteps.app.data.SelfCareReminders
import com.holysteps.app.data.SelfCareReminders.Kind
import com.holysteps.app.data.SelfCareReminders.Setting
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class SelfCareRemindersTest {
    private fun at(day: Int, h: Int, m: Int = 0) = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, day, h, m, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    private fun hourOf(ms: Long) = Calendar.getInstance().apply { timeInMillis = ms }.let { it.get(Calendar.DAY_OF_MONTH) to it.get(Calendar.HOUR_OF_DAY) }

    @Test fun waterEveryTwoHoursInsideTheWindow() {
        val s = Setting(true, 2, 9, 21)
        assertEquals(20 to 9, hourOf(SelfCareReminders.nextAt(at(20, 7), Kind.WATER, s)!!))
        assertEquals(20 to 13, hourOf(SelfCareReminders.nextAt(at(20, 11, 30), Kind.WATER, s)!!))
        assertEquals(20 to 21, hourOf(SelfCareReminders.nextAt(at(20, 20, 5), Kind.WATER, s)!!))
        assertEquals(21 to 9, hourOf(SelfCareReminders.nextAt(at(20, 21, 30), Kind.WATER, s)!!))   // after the window: tomorrow
    }

    @Test fun bedOnceANightAndOffMeansNothing() {
        val s = Setting(true, 1, 22, 22)
        assertEquals(20 to 22, hourOf(SelfCareReminders.nextAt(at(20, 18), Kind.BED, s)!!))
        assertEquals(21 to 22, hourOf(SelfCareReminders.nextAt(at(20, 22, 10), Kind.BED, s)!!))
        assertNull(SelfCareReminders.nextAt(at(20, 18), Kind.WATER, s.copy(on = false)))
    }

    @Test fun savedSettingsRoundTrip() {
        val s = Setting(true, 3, 8, 20)
        assertEquals(s, SelfCareReminders.parse(SelfCareReminders.encode(s), Kind.WATER))
        assertEquals(SelfCareReminders.default(Kind.MOVE), SelfCareReminders.parse(null, Kind.MOVE))
        assertEquals(SelfCareReminders.default(Kind.MOVE), SelfCareReminders.parse("junk", Kind.MOVE))
        assertFalse(SelfCareReminders.default(Kind.WATER).on)
    }
}
