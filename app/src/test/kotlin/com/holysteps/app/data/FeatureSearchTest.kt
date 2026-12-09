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

    @Test fun nothingForBlankOrNonsense() {
        assertTrue(FeatureSearch.search(faith, "   ").isEmpty())
        assertTrue(FeatureSearch.search(faith, "zzqxv").isEmpty())
    }
}
