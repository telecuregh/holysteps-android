package com.holysteps.app.vision

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SquatDepthTest {
    @Test fun standingThighIsAboutTorsoLength() {
        assertEquals(0.9f, SquatDepth.ratio(100f, 300f, 480f)!!, 0.001f)
    }

    @Test fun steppingCloserKeepsTheSameRatio() {
        val far = SquatDepth.ratio(100f, 300f, 480f)!!
        val near = SquatDepth.ratio(150f, 450f, 720f)!! // same body, 1.5x bigger and lower in the picture
        assertEquals(far, near, 0.001f)
        assertFalse(SquatDepth.folded(far, near))
    }

    @Test fun realSquatFoldsTheThigh() {
        val standing = SquatDepth.ratio(100f, 300f, 480f)!!
        val bottom = SquatDepth.ratio(220f, 420f, 470f)!! // hips came down near knee height
        assertTrue(SquatDepth.folded(standing, bottom))
    }

    @Test fun fidgetDoesNotCount() {
        assertFalse(SquatDepth.folded(0.9f, 0.75f))
    }

    @Test fun badReadingsAreIgnored() {
        assertNull(SquatDepth.ratio(300f, 100f, 480f))
        assertFalse(SquatDepth.folded(Float.NaN, 0.1f))
        assertFalse(SquatDepth.folded(0.1f, 0.0f))
    }
}
