package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureSearchTest {
    private val faith = FeatureSearch.catalog(faith = true, female = true)

    @Test fun findsByNameStartFirst() {
        assertEquals("Prayer List", FeatureSearch.search(faith, "prayer l").first().title)
        assertEquals("Sleep", FeatureSearch.search(faith, "sleep").first().title)
    }

    @Test fun findsByKeywordAndAnyCase() {
        assertTrue(FeatureSearch.search(faith, "OURA").any { it.route == "health_connect" })
        assertTrue(FeatureSearch.search(faith, "period").any { it.route == "cycle" })
        assertTrue(FeatureSearch.search(faith, "baby").any { it.route == "new_parents" })
        assertTrue(FeatureSearch.search(faith, "break habit").any { it.route == "journeys" })
    }

    @Test fun findsSessionsAndStories() {
        assertTrue(FeatureSearch.search(faith, "lighthouse").any { it.route.startsWith("sanctuary/") })
    }

    @Test fun respectsModeAndGender() {
        val wellnessMan = FeatureSearch.catalog(faith = false, female = false)
        assertTrue(FeatureSearch.search(wellnessMan, "bible").none { it.route == "bible" })
        assertTrue(FeatureSearch.search(wellnessMan, "cycle").none { it.route == "cycle" })
        assertTrue(FeatureSearch.search(wellnessMan, "men").any { it.route == "mens_health" })
    }

    @Test fun sharedToolsRespectTheSelectedMode() {
        for (female in listOf(true, false)) {
            val wellness = FeatureSearch.catalog(faith = false, female = female, teen = false)
            for (term in listOf("prayer", "faith", "bible", "verse", "scripture")) {
                assertTrue(term, FeatureSearch.search(wellness, term).isEmpty())
                assertTrue(term, FeatureSearch.search(faith, term).isNotEmpty())
            }
            for (route in listOf("audio", "kids", "programs", "journeys", "wake_alarm")) {
                assertTrue(route, wellness.any { it.route == route })
            }
            for (catalog in listOf(wellness, faith)) {
                assertEquals(FeatureSearch.ProfileTarget.WIDGET, FeatureSearch.search(catalog, "widget").first().profileTarget)
                assertEquals(FeatureSearch.ProfileTarget.LANGUAGE, FeatureSearch.search(catalog, "language").first().profileTarget)
            }
        }
    }

    @Test fun aMissingAdultProfileDoesNotDefaultToCycleSearchResults() {
        for (faithOn in listOf(true, false)) {
            val blank = FeatureSearch.catalog(faithOn, UserGender.UNSET, teen = false)
            assertTrue(blank.none { it.female != null })
            assertTrue(blank.any { it.route == "wellness_profile" })
            assertTrue(FeatureSearch.search(blank, "cycle").isEmpty())
            val male = FeatureSearch.catalog(faithOn, UserGender.MALE, teen = false)
            assertTrue(male.none { it.route == "cycle" || it.route.contains("cycle_comfort") })
            val female = FeatureSearch.catalog(faithOn, UserGender.FEMALE, teen = false)
            assertTrue(female.any { it.route == "cycle" })
        }
    }

    @Test fun nothingForBlankOrNonsense() {
        assertTrue(FeatureSearch.search(faith, "   ").isEmpty())
        assertTrue(FeatureSearch.search(faith, "zzqxv").isEmpty())
    }
}
