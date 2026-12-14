package com.holysteps.app.teen

import com.holysteps.app.data.TeenContent
import com.holysteps.app.data.TeenHome
import com.holysteps.app.data.TeenHome.Tile
import com.holysteps.app.data.TeenMode
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The teen health guides (the Ready puberty and first-period guide, body image, Teen Sleep) stay out of Teen Mode until
 * the owner records a clinician's sign-off in the console, and no "Awaiting medical review" label is shown anywhere.
 * One switch: TeenMode.healthGuidesSignedOff, read from GET /teen/content (TeenContent.signedOff).
 */
class TeenHealthGuideTest {
    private fun profile(reviewer: Boolean, vararg statuses: String): String {
        val items = statuses.mapIndexed { i, s -> """{"id":"teen.item$i","title":"Item","status":"$s","reviewedOn":"2026-12-10"}""" }
        val who = if (reviewer) """{"name":"A. Clinician","credential":"MD"}""" else "null"
        return """{"v":1,"health":{"reviewer":$who,"items":[${items.joinToString(",")}]}}"""
    }

    @Test fun signedOffOnlyWithANamedReviewerAndEveryItemReviewed() {
        assertFalse("nothing read yet", TeenContent.signedOff(null))
        assertFalse(TeenContent.signedOff("not json"))
        assertFalse(TeenContent.signedOff(profile(false, "awaiting_medical_review", "awaiting_medical_review")))
        assertFalse("one item left", TeenContent.signedOff(profile(true, "reviewed", "awaiting_medical_review")))
        assertFalse("no items listed", TeenContent.signedOff(profile(true)))
        assertTrue(TeenContent.signedOff(profile(true, "reviewed", "reviewed")))
    }

    @Test fun guidesAreHiddenUntilTheSignOffAndOtherPacksStay() {
        assertFalse("off until the server says so", TeenMode.healthGuidesSignedOff)
        assertEquals(setOf(TeenContent.Packs.READY, TeenContent.Packs.BODY_IMAGE, TeenContent.Packs.SLEEP), TeenContent.HEALTH_GUIDE_PACKS)
        TeenContent.HEALTH_GUIDE_PACKS.forEach { assertFalse(it, TeenContent.shows(it)) }
        (TeenContent.Packs.ALL - TeenContent.HEALTH_GUIDE_PACKS).forEach { assertTrue(it, TeenContent.shows(it)) }
    }

    @Test fun homeWithoutTheGuidesStaysFullWithNoTeenSleep() {
        for (female in listOf(true, false)) for (faith in listOf(true, false)) {
            val g = TeenHome.grid(female, faith, guides = false)
            assertFalse("Teen Sleep waits for the sign-off", Tile.SLEEP in g)
            assertEquals(4, g.size)
            assertEquals("no tile twice", 4, g.toSet().size)
            assertTrue("chips never repeat a tile", TeenHome.more(g).none { it in g })
        }
        assertFalse(TeenHome.subtitle(Tile.BODY, guides = false).contains("Puberty"))
        val es = JSONObject((File("src/main/assets/i18n/es.json").takeIf { it.exists() } ?: File("app/src/main/assets/i18n/es.json")).readText())
        assertTrue(es.has(TeenHome.subtitle(Tile.BODY, guides = false)))
    }

    @Test fun noScreenShowsAnAwaitingReviewLabel() {
        val dir = File("src/main/kotlin").takeIf { it.isDirectory } ?: File("app/src/main/kotlin")
        val hits = dir.walkTopDown().filter { it.isFile && it.extension == "kt" }
            .filter { f -> f.readLines().any { "\"Awaiting medical review\"" in it && !it.trimStart().startsWith("//") && !it.trimStart().startsWith("*") } }
            .map { it.name }.toList()
        assertTrue("shown in $hits", hits.isEmpty())
    }
}
