package com.holysteps.app

import com.holysteps.app.data.SkinJournal
import org.junit.Assert.*
import org.junit.Test

class SkinJournalTest {
    @Test fun roundTripAndOnePerDay() {
        val a = SkinJournal.Entry("2026-11-01", SkinJournal.fileFor("2026-11-01"), setOf("Breakout", "Bogus"), 24)
        val list = SkinJournal.upsert(SkinJournal.upsert(emptyList(), a), a.copy(tags = setOf("Clear")))
        assertEquals(1, list.size)
        val back = SkinJournal.parse(SkinJournal.serialize(list))
        assertEquals(setOf("Clear"), back.single().tags)
        assertTrue(SkinJournal.parse("""[{"d":"2026-11-01","f":"../../etc/passwd"}]""").isEmpty())
    }

    @Test fun findsBreakoutsBeforePeriod() {
        val e = listOf(24, 25, 27, 9).mapIndexed { i, c -> SkinJournal.Entry("2026-10-0${i + 1}", SkinJournal.fileFor("2026-10-0${i + 1}"), setOf("Breakout"), c) }
        val p = SkinJournal.patterns(e, 28).single()
        assertEquals(SkinJournal.Stretch.BEFORE, p.stretch)
        assertEquals(3, p.times); assertEquals(4, p.of)
        assertTrue(SkinJournal.patterns(e.take(2), 28).isEmpty())
    }
}
