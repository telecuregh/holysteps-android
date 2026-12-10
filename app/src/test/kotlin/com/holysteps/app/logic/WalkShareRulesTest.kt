package com.holysteps.app.logic

import com.holysteps.app.data.WalkShareRules
import com.holysteps.app.ui.ShareStamp
import com.holysteps.app.ui.screens.WalkShareStyle
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.hypot

/** Home-safe share pictures: faded ends instead of start/finish dots, the label-free map as the default, no referral code on walks. */
class WalkShareRulesTest {
    private fun close(a: Pair<Float, Float>, b: Pair<Float, Float>) = hypot(a.first - b.first, a.second - b.second) < 0.01f

    @Test fun visibleEndsFadeOutInsteadOfEndingInADot() {
        val line = listOf(0f to 0f, 1000f to 0f)
        val strokes = WalkShareRules.fadedStrokes(line, fadeLen = 60f)
        // The very first and last bits are almost invisible: nothing marks where the hidden part begins.
        assertTrue(close(strokes.first().points.first(), 0f to 0f))
        assertTrue(close(strokes.last().points.last(), 1000f to 0f))
        assertTrue(strokes.first().alpha < 0.1f && strokes.last().alpha < 0.1f)
        // One solid middle, from the end of one fade to the start of the other.
        val solid = strokes.filter { it.alpha == 1f }
        assertEquals(1, solid.size)
        assertTrue(close(solid.single().points.first(), 60f to 0f) && close(solid.single().points.last(), 940f to 0f))
        // Fading in gets steadily stronger, and the strokes join up end to end with nothing lost.
        val fadeIn = strokes.takeWhile { it.alpha < 1f }
        assertEquals(WalkShareRules.FADE_STEPS, fadeIn.size)
        assertTrue(fadeIn.zipWithNext().all { (a, b) -> a.alpha < b.alpha })
        assertTrue(strokes.zipWithNext().all { (a, b) -> close(a.points.last(), b.points.first()) })
        assertEquals(1000f, strokes.sumOf { WalkShareRules.length(it.points).toDouble() }.toFloat(), 0.05f)
    }

    @Test fun shortPiecesFadeBothWaysAndCornersKeepTheirShape() {
        val short = WalkShareRules.fadedStrokes(listOf(0f to 0f, 50f to 0f), fadeLen = 60f)
        assertTrue(short.none { it.alpha == 1f })
        assertTrue(short.first().alpha < 0.1f && short.last().alpha < 0.1f)
        assertEquals(50f, short.sumOf { WalkShareRules.length(it.points).toDouble() }.toFloat(), 0.05f)
        // An L-shaped route: the corner point is kept inside whichever stroke crosses it.
        val l = listOf(0f to 0f, 300f to 0f, 300f to 300f)
        val st = WalkShareRules.fadedStrokes(l, fadeLen = 30f)
        assertEquals(600f, st.sumOf { WalkShareRules.length(it.points).toDouble() }.toFloat(), 0.05f)
        assertTrue(st.any { s -> s.points.any { close(it, 300f to 0f) } })
        // The fade is 6% of all the visible line; a lone point or an empty piece draws nothing.
        assertEquals(36f, WalkShareRules.fadeLength(listOf(l)), 0.01f)
        assertTrue(WalkShareRules.fadedStrokes(listOf(5f to 5f), 30f).isEmpty())
        assertEquals(listOf(100f to 0f, 200f to 0f), WalkShareRules.slice(listOf(0f to 0f, 1000f to 0f), 100f, 200f))
    }

    @Test fun walkSharesCarryNoReferralCode() {
        assertFalse(WalkShareRules.carriesRef("walk"))
        assertFalse(WalkShareRules.carriesRef("walk_map"))
        assertFalse(WalkShareRules.carriesRef("Walk_Map"))
        assertTrue(WalkShareRules.carriesRef("verse"))
        assertTrue(WalkShareRules.carriesRef("year_steps"))
        assertEquals("holysteps.org/get", ShareStamp.shortLinkFor(""))
    }

    @Test fun theLabelFreeMapIsOfferedAndIsTheDefault() {
        val offered = WalkShareStyle.entries.filter { it.offered }
        // The map came back once it had no labels at all (LabelFreeMapTest): it is first and the default.
        assertEquals(WalkShareStyle.MAP, WalkShareStyle.DEFAULT)
        assertEquals(listOf(WalkShareStyle.MAP, WalkShareStyle.ROUTE, WalkShareStyle.STICKER, WalkShareStyle.STATS), offered)
        assertFalse(WalkShareStyle.STATS.showsRoute)
        assertTrue(WalkShareStyle.MAP.showsRoute && WalkShareStyle.ROUTE.showsRoute && WalkShareStyle.STICKER.showsRoute)
    }
}
