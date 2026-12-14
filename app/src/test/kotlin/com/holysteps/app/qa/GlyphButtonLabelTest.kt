package com.holysteps.app.qa

import com.holysteps.app.ui.premium.glyphLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** QA Dec 10: back and close buttons drawn as a bare "‹" or "✕" had no spoken name for TalkBack. */
class GlyphButtonLabelTest {
    @Test fun backGlyphsAreNamedBack() {
        assertEquals("Back", glyphLabel("‹"))
        assertEquals("Back", glyphLabel(" ← "))
        assertNull(glyphLabel("‹ Programs"))   // already says where it goes
        assertNull(glyphLabel("Back"))
    }

    @Test fun everyBareCrossButtonNamesItself() {
        val root = File("src/main/kotlin").takeIf { it.exists() } ?: File("app/src/main/kotlin")
        val unnamed = root.walkTopDown().filter { it.extension == "kt" }.flatMap { f ->
            val lines = f.readLines()
            lines.indices.filter { i -> lines[i].contains("Text(\"✕\"") &&
                lines.subList(maxOf(0, i - 2), minOf(lines.size, i + 3)).none { it.contains("contentDescription") || it.contains("onClickLabel") } }
                .map { i -> "${f.name}:${i + 1}" }
        }.toList()
        assertTrue("✕ buttons without a spoken name: $unnamed", unnamed.isEmpty())
    }
}
