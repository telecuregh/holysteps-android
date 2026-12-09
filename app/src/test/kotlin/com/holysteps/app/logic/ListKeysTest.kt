package com.holysteps.app.logic

import com.holysteps.app.data.Bible
import com.holysteps.app.data.BibleWalk
import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.Explainers
import com.holysteps.app.data.FeatureSearch
import com.holysteps.app.data.Kids
import com.holysteps.app.data.MEMORY_VERSES
import com.holysteps.app.data.Programs
import com.holysteps.app.data.SANCTUARY_JOURNEYS
import com.holysteps.app.data.SleepKind
import com.holysteps.app.data.SleepLibrary
import com.holysteps.app.data.sessionsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lists on screen are keyed by an id or a title, and Compose throws (and the whole app closes) if two rows share a
 * key. Tests and lint don't catch that, so every list that is keyed is checked here: static content for repeats, and
 * saved data (which a restored backup or an older version could have left damaged) for repeats being cleaned on load.
 */
class ListKeysTest {
    private fun assertUnique(what: String, keys: List<String>) {
        val repeats = keys.groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue("$what has repeated keys: $repeats", repeats.isEmpty())
        assertTrue("$what is empty", keys.isNotEmpty())
    }

    @Test fun searchResultsAreUniqueForEveryone() {
        for (faith in listOf(true, false)) for (female in listOf(true, false)) {
            assertUnique("search catalog (faith=$faith, female=$female)", FeatureSearch.catalog(faith, female).map { it.route + it.title })
        }
    }

    @Test fun kidsListsAreUnique() {
        assertUnique("kids stories", Kids.STORIES.map { it.title })
        for (age in 0..17) assertUnique("kids prayers at $age", Kids.prayersFor(age).map { it.title })
        for (faith in listOf(true, false)) assertUnique("kids bedtime (faith=$faith)", SleepLibrary.list(SleepKind.KIDS, faith).map { it.id })
    }

    @Test fun sleepLibraryIsUnique() {
        for (kind in SleepKind.values()) for (faith in listOf(true, false)) {
            assertUnique("sleep $kind faith=$faith", SleepLibrary.list(kind, faith).map { it.id })
        }
    }

    @Test fun audioSessionsAreUniqueInBothModes() {
        assertUnique("every Sanctuary journey", SANCTUARY_JOURNEYS.map { it.id })
        for (mode in ContentMode.values()) assertUnique("sessions in $mode", sessionsFor(mode).map { it.id })
    }

    @Test fun contentListsAreUnique() {
        assertUnique("memory verses", MEMORY_VERSES.map { it.id })
        assertUnique("programs", Programs.ALL.map { it.id })
        for (mode in ContentMode.values()) assertUnique("explainers in $mode", Explainers.allFor(mode).map { it.id })
        assertUnique("Bible books", BibleWalk.BOOKS.map { it.name })
    }

    // ── Saved data is cleaned when it is loaded ──────────────────────────────

    private fun highlights(vararg verses: Triple<String, Int, Int>, note: (Int) -> String = { "" }): String =
        org.json.JSONArray().also { a ->
            verses.forEachIndexed { i, (b, c, v) ->
                a.put(org.json.JSONObject().put("b", b).put("c", c).put("v", v).put("k", "GOLD").put("t", "text $i").put("tr", "KJV").put("at", 1000L + i).put("n", note(i)))
            }
        }.toString()

    @Test fun aRepeatedHighlightKeepsTheNewestOne() {
        val raw = highlights(Triple("John", 3, 16), Triple("Psalms", 23, 1), Triple("John", 3, 16))
        val list = Bible.parseHighlights(raw)
        assertEquals(2, list.size)
        assertEquals(listOf("Psalms|23|1", "John|3|16"), list.map { it.key })
        assertEquals("text 2", list.last().text)
        assertUnique("highlights", list.map { it.key })
    }

    @Test fun highlightsWithoutRepeatsAreLeftAlone() {
        val raw = highlights(Triple("John", 3, 16), Triple("Psalms", 23, 1), Triple("Genesis", 1, 1))
        assertEquals(listOf("John|3|16", "Psalms|23|1", "Genesis|1|1"), Bible.parseHighlights(raw).map { it.key })
        assertTrue(Bible.parseHighlights(null).isEmpty())
        assertTrue(Bible.parseHighlights("not json").isEmpty())
    }

    @Test fun twoChildrenNeverShareAnId() {
        val raw = org.json.JSONArray()
            .put(org.json.JSONObject().put("id", "kid-a").put("n", "Ada").put("a", 5).put("e", "🦁"))
            .put(org.json.JSONObject().put("id", "kid-a").put("n", "Ben").put("a", 7).put("e", "🐑"))
            .put(org.json.JSONObject().put("n", "Cal").put("a", 9).put("e", "🐻"))
            .put(org.json.JSONObject().put("n", "Dee").put("a", 3).put("e", "🦊"))
            .toString()
        val kids = Kids.parse(raw)
        assertEquals(listOf("Ada", "Ben", "Cal", "Dee"), kids.map { it.name })
        assertUnique("kids profiles", kids.map { it.id })
        assertEquals("kid-a", kids[0].id)
    }

    @Test fun kidsWithGoodIdsKeepThem() {
        val raw = org.json.JSONArray()
            .put(org.json.JSONObject().put("id", "one").put("n", "Ada").put("a", 5).put("e", "🦁"))
            .put(org.json.JSONObject().put("id", "two").put("n", "Ben").put("a", 7).put("e", "🐑"))
            .toString()
        assertEquals(listOf("one", "two"), Kids.parse(raw).map { it.id })
    }
}
