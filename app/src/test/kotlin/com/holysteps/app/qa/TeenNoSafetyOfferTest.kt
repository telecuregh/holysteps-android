package com.holysteps.app.qa

import com.holysteps.app.data.TeenProfile
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * QA2 Dec 10: Teen Mode refuses Walk Safety and partner links (TEEN-CONTRACT §3: "the UI should never have offered
 * it"), but a teen still saw "Set up my safety circle" on the walk screens and "Safety circle", "Accountability partner"
 * and "Site blocking" in Profile. A tap landed on "What's in Teen Mode?".
 */
class TeenNoSafetyOfferTest {
    private fun src(p: String) = (File("src/main/kotlin/com/holysteps/app/$p").takeIf { it.exists() }
        ?: File("app/src/main/kotlin/com/holysteps/app/$p")).readText()

    private val GUARD = "!com.holysteps.app.data.TeenMode.isTeen"

    private val TEEN_IF = "if (com.holysteps.app.data.TeenMode.isTeen)"

    /** Index of the `{` that the `}` at [close] closes. */
    private fun openerOf(text: String, close: Int): Int {
        var depth = 0
        var i = close - 1
        while (i >= 0) {
            when (text[i]) { '}' -> depth++; '{' -> if (depth == 0) return i else depth-- }
            i--
        }
        return -1
    }

    /**
     * True when the text at [at] sits inside a block (or on a line) guarded by "not a teen": `if (!…isTeen)`, or the
     * `else` of `if (…isTeen) { … } else …`.
     */
    private fun guarded(text: String, at: Int): Boolean {
        val lineStart = text.lastIndexOf('\n', at - 1) + 1
        if (text.substring(lineStart, text.indexOf('\n', at).let { if (it < 0) text.length else it }).contains(GUARD)) return true
        var depth = 0
        var i = at - 1
        while (i >= 0) {
            when (text[i]) {
                '}' -> depth++
                '{' -> if (depth == 0) {
                    val ls = text.lastIndexOf('\n', i - 1) + 1
                    val line = text.substring(ls, i + 1)
                    if (line.contains(GUARD)) return true
                    if (line.trimStart().startsWith("} else")) {
                        val opener = openerOf(text, ls + line.indexOf('}'))
                        if (opener >= 0 && text.substring(text.lastIndexOf('\n', opener - 1) + 1, opener + 1).contains(TEEN_IF)) return true
                    }
                } else depth--
            }
            i--
        }
        return false
    }

    @Test fun profileOffersNoTeenRefusedScreenWithoutATeenVersion() {
        val profile = src("ui/screens/ProfileScreen.kt")
        val bad = Regex("""onNavigate\("([a-z_]+)"\)""").findAll(profile).filter { m ->
            val route = m.groupValues[1]
            // Hidden for teens with no teen version of its own: a tap would only land on "What's in Teen Mode?".
            TeenProfile.blocks(route) && TeenProfile.replacement(route) == "teen_mode" && !guarded(profile, m.range.first)
        }.map { it.groupValues[1] }.toList()
        assertTrue("offered to teens: $bad", bad.isEmpty())
    }

    @Test fun walkScreensHideWalkSafetyForTeens() {
        val walk = src("ui/screens/WalkLiveScreens.kt")
        for (card in listOf("ShareNextWalkCard(onOpenSafety)", "WalkSafetyCard(onOpenSafety)")) {
            val at = walk.indexOf(card)
            assertTrue("$card is on the walk screen", at > 0)
            assertTrue("$card is hidden in Teen Mode", guarded(walk, at))
        }
    }

    @Test fun theGuardCheckerWorks() {
        val t = "if (x) {\n  if (!com.holysteps.app.data.TeenMode.isTeen) {\n    a()\n  }\n  b()\n}\n"
        assertTrue(guarded(t, t.indexOf("a()")))
        assertTrue(!guarded(t, t.indexOf("b()")))
        val e = "if (com.holysteps.app.data.TeenMode.isTeen) {\n  t()\n} else run {\n  x { c() }\n}\nd()\n"
        assertTrue(guarded(e, e.indexOf("c()")))
        assertTrue(!guarded(e, e.indexOf("t()")))
        assertTrue(!guarded(e, e.indexOf("d()")))
    }
}
