package com.holysteps.app.logic

import com.holysteps.app.data.PrayerGarden
import com.holysteps.app.data.PrayerGarden.Scene
import com.holysteps.app.data.PrayerGarden.Stage
import com.holysteps.app.data.PrayerRequest
import org.junit.Assert.*
import org.junit.Test

class PrayerGardenTest {
    private fun req(days: Int, answered: Boolean = false, who: String = "", bed: Int = 0, at: Long = days.toLong()) =
        PrayerRequest("id$days$who$at", "p", who, at, answeredMs = if (answered) 1L else 0L, daysPrayed = days, bed = bed)

    @Test fun growsByDaysAndOnlyBloomsWhenAnswered() {
        assertEquals(Stage.SPROUT, PrayerGarden.stage(req(1)))
        assertEquals(Stage.SPROUT, PrayerGarden.stage(req(2)))
        assertEquals(Stage.STEM, PrayerGarden.stage(req(3)))
        assertEquals(Stage.BUD, PrayerGarden.stage(req(7)))
        assertEquals(Stage.BUD, PrayerGarden.stage(req(400)))
        assertEquals(Stage.BLOOM, PrayerGarden.stage(req(1, answered = true)))
    }

    @Test fun daysToNext() {
        assertEquals(2, PrayerGarden.daysToNext(req(1)))
        assertEquals(4, PrayerGarden.daysToNext(req(3)))
        assertNull(PrayerGarden.daysToNext(req(7)))
        assertNull(PrayerGarden.daysToNext(req(2, answered = true)))
    }

    @Test fun whoItIsFor() {
        assertTrue(PrayerGarden.forOthers(req(1, who = "Mom")))
        assertFalse(PrayerGarden.forOthers(req(1, who = "")))
        assertFalse(PrayerGarden.forOthers(req(1, who = "Myself")))
    }

    @Test fun scenes() {
        fun six(days: Int, answered: Boolean = false) = (1..6).map { req(days, answered, at = it.toLong()) }
        assertEquals(Scene.EMPTY, PrayerGarden.scene(emptyList()))
        assertEquals(Scene.SEEDS, PrayerGarden.scene(listOf(req(1), req(1, at = 9))))
        assertEquals(Scene.SPROUTS, PrayerGarden.scene(six(2)))
        assertEquals(Scene.SEEDLINGS, PrayerGarden.scene(six(3).take(3) + six(2).take(3)))
        assertEquals(Scene.STEMS, PrayerGarden.scene(six(3)))
        assertEquals(Scene.BUDS, PrayerGarden.scene(six(8)))
        assertEquals(Scene.BLOOM, PrayerGarden.scene(six(2, answered = true)))
        // One answered prayer on its own is one flower, not a full garden.
        assertEquals(Scene.SEEDLINGS, PrayerGarden.scene(listOf(req(2, answered = true))))
        assertEquals(listOf(Scene.BUDS, Scene.STEMS, Scene.SEEDLINGS, Scene.SPROUTS, Scene.SEEDS), PrayerGarden.fallbacks(Scene.BUDS))
        assertEquals(listOf(Scene.EMPTY), PrayerGarden.fallbacks(Scene.EMPTY))
        assertEquals(listOf(Scene.SEEDS, Scene.SPROUTS), PrayerGarden.fallbacks(Scene.SEEDS))
    }

    @Test fun bedsAndSpots() {
        val all = listOf(req(1, bed = 0), req(2, bed = 1), req(3, answered = true, bed = 0))
        assertEquals(2, PrayerGarden.plants(all, 0).size)
        assertEquals(listOf(0), PrayerGarden.pastBeds(all, 1).map { it.first })
        (0 until PrayerGarden.BED_SIZE).forEach { i ->
            val (x, y, s) = PrayerGarden.spot(i)
            assertTrue("x $i", x in 0.02f..0.98f)
            assertTrue("y $i", y in 0.6f..0.95f)
            assertTrue("s $i", s in 0.6f..1f)
        }
        // No two plants share a spot.
        assertEquals(PrayerGarden.BED_SIZE, (0 until PrayerGarden.BED_SIZE).map { PrayerGarden.spot(it).let { (x, y) -> (x * 100).toInt() to (y * 100).toInt() } }.toSet().size)
    }
}
