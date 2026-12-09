package com.holysteps.app.logic

import androidx.compose.ui.graphics.Color
import com.holysteps.app.ui.screens.BandColorsNight
import com.holysteps.app.ui.screens.bandColor
import com.holysteps.app.ui.screens.nightMapMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * On the night sky the map is the ordinary OpenStreetMap picture drawn through a colour matrix: dark ground, blue water,
 * green parks, streets and their outlines still readable. These check the matrix on the colours a tile actually uses,
 * and that the five pace colours stay tellable apart once the sky has softened them.
 */
class NightMapTest {
    private fun apply(m: FloatArray, rgb: Int): FloatArray {
        val c = floatArrayOf(((rgb shr 16) and 255).toFloat(), ((rgb shr 8) and 255).toFloat(), (rgb and 255).toFloat())
        return FloatArray(3) { i -> (m[i * 5] * c[0] + m[i * 5 + 1] * c[1] + m[i * 5 + 2] * c[2] + m[i * 5 + 4]).coerceIn(0f, 255f) }
    }

    private fun lum(c: FloatArray) = 0.213f * c[0] + 0.715f * c[1] + 0.072f * c[2]
    private val m = nightMapMatrix()

    @Test fun theMatrixIsFourByFiveAndLeavesAlphaAlone() {
        assertEquals(20, m.size)
        for (j in 0..4) assertEquals(if (j == 3) 1f else 0f, m[15 + j], 0f)
    }

    @Test fun daytimeGroundBecomesDarkGround() {
        val land = apply(m, 0xF2EFE9)          // OpenStreetMap's land
        assertTrue("land should be dark, was ${lum(land)}", lum(land) in 25f..60f)
        val building = apply(m, 0xD9D0C9)
        assertTrue(lum(building) > lum(land))   // buildings still stand off the ground
    }

    @Test fun streetsKeepTheirOutlines() {
        val land = lum(apply(m, 0xF2EFE9))
        val outline = lum(apply(m, 0xBBBBBB))   // the grey outline of an ordinary street
        assertTrue("street outlines must be lighter than the ground ($outline vs $land)", outline > land + 30f)
        // A white street is the darkest thing on the map, equal to the lift (so it reads as a channel between outlines).
        val road = apply(m, 0xFFFFFF)
        for (v in road) assertEquals(20f, v, 0.5f)
    }

    @Test fun waterStaysBlueAndParksStayGreen() {
        val water = apply(m, 0xAAD3DF)
        assertTrue("water blue ${water.toList()}", water[2] > water[0] + 25f && water[2] >= water[1])
        val park = apply(m, 0xC8FACC)
        assertTrue("park green ${park.toList()}", park[1] > park[0] + 25f && park[1] > park[2] + 25f)
    }

    @Test fun everyLightTileColourComesOutDark() {
        // Anything the day map paints light (above 200 in all three) must come out dark; that is the whole point.
        for (c in listOf(0xFFFFFF, 0xF2EFE9, 0xEEEEEE, 0xE5E7EB, 0xDDDDDD, 0xC8FACC, 0xAAD3DF)) {
            assertTrue("0x${c.toString(16)} should come out dark", lum(apply(m, c)) < 110f)
        }
    }

    @Test fun thePaceColoursStayTellableApartOnTheNightSky() {
        // The sky draws everything through a 0.35-saturation filter; the five paces must still differ clearly.
        fun soft(c: Color): FloatArray {
            val r = c.red * 255f; val g = c.green * 255f; val b = c.blue * 255f
            val l = 0.213f * r + 0.715f * g + 0.072f * b
            return floatArrayOf(l + 0.35f * (r - l), l + 0.35f * (g - l), l + 0.35f * (b - l))
        }
        fun dist(a: FloatArray, b: FloatArray) = sqrt((0..2).sumOf { ((a[it] - b[it]) * (a[it] - b[it])).toDouble() }).toFloat()
        val soft = BandColorsNight.map(::soft)
        for (i in soft.indices) for (j in i + 1 until soft.size) {
            assertTrue("pace $i and $j too alike after the sky filter (${dist(soft[i], soft[j])})", dist(soft[i], soft[j]) >= 30f)
        }
        // And by day nothing changed.
        assertEquals(bandColor(2), bandColor(2, night = false))
        assertTrue(bandColor(2, night = true) != bandColor(2, night = false))
        // Every pace has a night colour.
        for (i in 0 until 5) assertTrue(abs(bandColor(i, true).alpha - 1f) < 0.001f)
    }
}
