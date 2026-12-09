package com.holysteps.app

import com.holysteps.app.data.MenstrualMigraine
import com.holysteps.app.data.MenstrualMigraine.Headache
import com.holysteps.app.data.SeasonDates
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MenstrualMigraineTest {
    private val starts = listOf("2026-08-01", "2026-08-29", "2026-09-26", "2026-10-24")

    @Test fun windowIsDayMinus2ToPlus3() {
        assertEquals(MenstrualMigraine.Phase.MENSTRUAL, MenstrualMigraine.phaseOf("2026-09-24", starts, 28))
        assertEquals(MenstrualMigraine.Phase.MENSTRUAL, MenstrualMigraine.phaseOf("2026-09-29", starts, 28))
        assertEquals(MenstrualMigraine.Phase.PREMENSTRUAL, MenstrualMigraine.phaseOf("2026-09-21", starts, 28))
    }

    @Test fun pureMenstrualPattern() {
        val logs = starts.map { Headache(SeasonDates.plusDays(it, 1), 7, 2) }
        val s = MenstrualMigraine.summarize(logs, starts, 28, "2026-11-10")
        assertEquals(MenstrualMigraine.Kind.PURE, s.kind)
        assertEquals(3, s.cyclesChecked)
        assertEquals(3, s.cyclesWithWindowAttack)
    }

    @Test fun relatedWhenAlsoOutside() {
        val logs = starts.map { Headache(SeasonDates.plusDays(it, 0), 7, 2) } + Headache("2026-10-10", 4, 3)
        assertEquals(MenstrualMigraine.Kind.RELATED, MenstrualMigraine.summarize(logs, starts, 28, "2026-11-10").kind)
    }

    @Test fun needsTwoCycles() {
        val logs = listOf(Headache("2026-10-24", 6, 2))
        assertEquals(MenstrualMigraine.Kind.NOT_ENOUGH_DATA, MenstrualMigraine.summarize(logs, starts, 28, "2026-11-10").kind)
    }

    @Test fun headsUpBeforeWindow() {
        val logs = starts.map { Headache(SeasonDates.plusDays(it, 1), 7, 2) }
        val today = "2026-11-18"   // next start 11-21, window opens 11-19
        val s = MenstrualMigraine.summarize(logs, starts, 28, today)
        assertEquals(1, MenstrualMigraine.daysToWindow(s, starts, 28, null, today))
        assertNull(MenstrualMigraine.headsUp(5, true))
    }

    @Test fun roundTrip() {
        val l = listOf(Headache("2026-11-01", 8, 2, true, true))
        assertEquals(l, MenstrualMigraine.parse(MenstrualMigraine.serialize(l)))
    }
}
