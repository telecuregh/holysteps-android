package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class SleepStoriesTest {
    private val all = SleepLibrary.FAITH_ALL + SleepLibrary.CALM_ALL

    @Test fun theLibraryIsComplete() {
        assertEquals(32, SleepLibrary.FAITH_STORIES.size)
        assertEquals(28, SleepLibrary.FAITH_KIDS.size)
        assertEquals(63, SleepLibrary.FAITH_NIGHT.size)
        assertEquals(14, SleepLibrary.CALM_STORIES.size)
        assertEquals(12, SleepLibrary.CALM_KIDS.size)
        assertEquals(63, SleepLibrary.CALM_NIGHT.size)
        val ids = all.map { it.id } + SANCTUARY_JOURNEYS.filter { it.narrator == null }.map { it.id } + WELLNESS_SESSIONS.map { it.id }
        assertEquals("ids are unique", ids.size, ids.toSet().size)
        assertTrue(all.all { it.narrator == SLEEP_NARRATOR })
        for (id in SleepLibrary.FREE_IDS) assertNotNull(id, SleepLibrary.byId(id))
        assertTrue(all.filter { it.id in SleepLibrary.FREE_IDS }.none { it.premium })
        assertTrue(all.filter { it.id !in SleepLibrary.FREE_IDS }.all { it.premium })
        // Reachable the usual ways.
        for (j in SleepLibrary.FAITH_ALL) assertEquals(j, sanctuaryJourneyById(j.id))
        for (j in SleepLibrary.CALM_ALL) assertEquals(j, sanctuaryJourneyById(j.id))
        assertTrue(SleepLibrary.FAITH_ALL.all { it in sessionsFor(ContentMode.FAITH) })
        assertTrue(SleepLibrary.CALM_ALL.all { it in sessionsFor(ContentMode.WELLNESS) })
    }

    @Test fun lengthsSuitBedtime() {
        for (j in SleepLibrary.FAITH_STORIES + SleepLibrary.CALM_STORIES) assertTrue("${j.id} ${j.estimatedSeconds / 60} min", j.estimatedSeconds in 2 * 60..30 * 60)
        for (j in SleepLibrary.FAITH_KIDS + SleepLibrary.CALM_KIDS) assertTrue("${j.id} ${j.estimatedSeconds / 60} min", j.estimatedSeconds in 1 * 60..9 * 60)
        for (j in SleepLibrary.FAITH_NIGHT + SleepLibrary.CALM_NIGHT) assertTrue("${j.id} ${j.estimatedSeconds / 60} min", j.estimatedSeconds in 1 * 60..12 * 60)
        for (j in all) {
            assertTrue(j.id, j.segments.isNotEmpty())
            assertFalse("no stage directions left in ${j.id}", narrationItems(j.segments).filterIsInstance<NarrationItem.Say>().any { it.text.contains("[") })
        }
    }

    @Test fun wellnessHasNoFaithWords() {
        for (j in SleepLibrary.CALM_ALL) {
            val texts = listOf(j.title, j.subtitle) + narrationItems(j.segments).filterIsInstance<NarrationItem.Say>().map { it.text }
            for (t in texts) assertNull("${j.id}: $t", firstFaithWord(t))
        }
        for (id in SleepLibrary.FAITH_ALL.map { it.id }) {
            val calm = sessionIdFor(id, ContentMode.WELLNESS)
            assertNotNull("$id has a Wellness counterpart", SleepLibrary.CALM_ALL.firstOrNull { it.id == calm })
        }
    }

    @Test fun nightsAreFiledByTheMorningAfter() {
        assertEquals("2026-11-13", SleepLibrary.wakeDayFor("2026-11-12", 22))
        assertEquals("2026-11-12", SleepLibrary.wakeDayFor("2026-11-12", 1))
        assertEquals("2027-01-01", SleepLibrary.wakeDayFor("2026-12-31", 21))
    }

    @Test fun sleepWithAndWithoutAStory() {
        val today = "2026-11-12"
        val sleep = (1..10).associate { SeasonDates.plusDays(today, -it + 1) to if (it % 2 == 0) 450 else 400 }
        val listened = sleep.keys.filterIndexed { i, _ -> i % 2 == 1 }.toSet()
        val i = SleepLibrary.insight(sleep, listened, today)
        assertNotNull(i); i!!
        assertEquals(5, i.withNights); assertEquals(5, i.withoutNights)
        assertEquals(50, i.diffMin)
        assertNull(SleepLibrary.insight(sleep, setOf(today), today))                        // too few nights with a story
        assertNull(SleepLibrary.insight(mapOf(today to 30), emptySet(), today))
        assertEquals("7h 05m", hoursMinutes(425))
    }
}
