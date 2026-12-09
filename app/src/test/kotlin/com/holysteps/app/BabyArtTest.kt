package com.holysteps.app

import com.holysteps.app.data.BabyArt
import com.holysteps.app.data.BabyArt.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BabyArtTest {
    private val sha = "a".repeat(64)
    private fun frame(week: Int, tone: String, angle: Int = 0) =
        """{"angle":$angle,"file":"week%02d_%s_%03d.0123456789ab.webp","bytes":1000,"sha256":"$sha"}""".format(week, tone, angle)

    @Test fun parsesOnlyValidFrames() {
        val json = """{"version":"1","tones":{"light":{
          "20":[${frame(20, "light", 45)}, ${frame(20, "light")}, ${frame(21, "light", 90)},
                {"angle":135,"file":"../etc/passwd","bytes":1000,"sha256":"$sha"},
                {"angle":180,"file":"week20_light_180.0123456789ab.webp","bytes":0,"sha256":"$sha"},
                {"angle":225,"file":"week20_light_225.0123456789ab.webp","bytes":10,"sha256":"nothex"},
                ${frame(20, "dark", 270)}],
          "3":[${frame(3, "light")}],
          "40":[${frame(40, "light")}]},
          "purple":{"20":[${frame(20, "light")}]}}}"""
        val idx = BabyArt.parseIndex(json)
        assertEquals(setOf(Tone.LIGHT), idx.tones.keys)
        assertEquals(setOf(20, 40), idx.tones.getValue(Tone.LIGHT).keys)
        assertEquals(listOf(0, 45), idx.frames(Tone.LIGHT, 20)!!.map { it.angle })
        assertTrue(BabyArt.parseIndex("not json").isEmpty())
        assertTrue(BabyArt.parseIndex("""{"tones":{}}""").isEmpty())
    }

    @Test fun aWeekNotDrawnYetShowsTheClosestDrawnWeekInTheSameTone() {
        val medium = listOf(4, 8, 12, 16, 20, 36, 40).joinToString(",") { "\"$it\":[${frame(it, "medium")}]" }
        val light = (4..40).joinToString(",") { "\"$it\":[${frame(it, "light")}]" }
        val idx = BabyArt.parseIndex("""{"tones":{"light":{$light},"medium":{$medium}}}""")
        // A drawn week is itself; the nearest drawn week otherwise, and the earlier one wins a tie.
        assertEquals(12, idx.nearestWeek(Tone.MEDIUM, 12))
        assertEquals(12, idx.nearestWeek(Tone.MEDIUM, 13))
        assertEquals(16, idx.nearestWeek(Tone.MEDIUM, 15))
        assertEquals(12, idx.nearestWeek(Tone.MEDIUM, 14))
        assertEquals(16, idx.nearestWeek(Tone.MEDIUM, 18))
        assertEquals(20, idx.nearestWeek(Tone.MEDIUM, 21))
        assertEquals(36, idx.nearestWeek(Tone.MEDIUM, 30))
        assertEquals(40, idx.nearestWeek(Tone.MEDIUM, 39))
        // Another tone is never used as a stand-in, and a tone with no pictures has no week at all.
        assertEquals(25, idx.nearestWeek(Tone.LIGHT, 25))
        assertNull(idx.nearestWeek(Tone.DARK, 20))
    }

    @Test fun everyToneWithPicturesCanBeChosen() {
        val all = (4..40).joinToString(",") { "\"$it\":[${frame(it, "light")}]" }
        val some = listOf(8, 12, 20).joinToString(",") { "\"$it\":[${frame(it, "dark")}]" }
        val idx = BabyArt.parseIndex("""{"tones":{"light":{$all},"dark":{$some}}}""")
        assertEquals(listOf(Tone.LIGHT), idx.completeTones)
        assertEquals(listOf(Tone.LIGHT, Tone.DARK), idx.offeredTones)
        // The person's choice is kept even while their tone is still being drawn.
        assertEquals(Tone.DARK, BabyArt.toneToShow(idx, Tone.DARK))
        assertEquals(Tone.LIGHT, BabyArt.toneToShow(idx, Tone.MEDIUM))
        assertEquals(Tone.LIGHT, BabyArt.toneToShow(idx, null))
        val darkOnly = BabyArt.parseIndex("""{"tones":{"dark":{$some}}}""")
        assertEquals(Tone.DARK, BabyArt.toneToShow(darkOnly, null))
        assertNull(BabyArt.toneToShow(BabyArt.Index.EMPTY, null))
    }

    @Test fun dragTurnsAndWraps() {
        assertEquals(0, BabyArt.frameAfterDrag(0, 10f, 26f, 8))
        assertEquals(1, BabyArt.frameAfterDrag(0, 26f, 26f, 8))
        assertEquals(7, BabyArt.frameAfterDrag(0, -26f, 26f, 8))
        assertEquals(2, BabyArt.frameAfterDrag(6, 104f, 26f, 8))
        assertEquals(0, BabyArt.frameAfterDrag(3, 500f, 26f, 1))
        assertEquals(4, BabyArt.clampWeek(1)); assertEquals(40, BabyArt.clampWeek(42)); assertEquals(20, BabyArt.clampWeek(20))
    }
}
