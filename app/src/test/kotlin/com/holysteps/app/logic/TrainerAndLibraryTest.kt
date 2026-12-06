package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutLibraryTest {
    private val woman = UserGender.FEMALE to LifeStage.CYCLING

    @Test fun everyWorkoutSaysWhereItIsDone() {
        assertTrue(ROUTINES.any { it.venue == Venue.INDOOR })
        assertTrue(ROUTINES.any { it.venue == Venue.OUTDOOR })
        assertTrue(ROUTINES.any { it.venue == Venue.EITHER })
        assertEquals(ROUTINES.map { it.id }.size, ROUTINES.map { it.id }.toSet().size)
    }

    @Test fun walksOpenTheRecorderWithTheRightPlaceAndPlan() {
        val ids = listOf("easy_walk", "heart_walk", "outdoor_power_walk", "treadmill_walk")
        ids.forEach { id ->
            val r = routineById(id)!!
            val route = r.externalRoute!!
            assertTrue("$id: $route", Regex("^walk_live\\?venue=(indoor|outdoor)&plan=[a-z0-9_]{1,20}$").matches(route))
            val plan = route.substringAfter("plan=")
            assertTrue("$id uses an unknown walk plan $plan", WALK_PLANS.any { it.id == plan })
            val venue = route.substringAfter("venue=").substringBefore("&")
            assertEquals(id, if (venue == "indoor") Venue.INDOOR else Venue.OUTDOOR, r.venue)
        }
    }

    @Test fun indoorAndOutdoorFiltersShowTheRightWorkouts() {
        val indoor = libraryRoutines(Venue.INDOOR, woman.first, woman.second)
        val outdoor = libraryRoutines(Venue.OUTDOOR, woman.first, woman.second)
        assertTrue(indoor.all { it.venue == Venue.INDOOR || it.venue == Venue.EITHER })
        assertTrue(outdoor.all { it.venue == Venue.OUTDOOR || it.venue == Venue.EITHER })
        assertTrue("outdoor list has the outdoor-only sessions", outdoor.any { it.id == "park_bench_circuit" } && outdoor.any { it.id == "hill_stair_intervals" })
        assertFalse("outdoor-only sessions are not offered as indoor", indoor.any { it.id == "park_bench_circuit" || it.id == "outdoor_power_walk" })
        assertTrue(indoor.any { it.id == "treadmill_walk" })
        // The ones made for the place come first.
        assertEquals(Venue.OUTDOOR, outdoor.first().venue)
        assertEquals(Venue.INDOOR, indoor.first().venue)
        assertEquals(ROUTINES.size, libraryRoutines(null, woman.first, woman.second).size)
    }

    @Test fun periodReliefIsOnlyOfferedToWomenWhoHavePeriods() {
        fun has(g: UserGender, s: LifeStage) = libraryRoutines(null, g, s).any { it.id == "cramp_relief" }
        assertTrue(has(UserGender.FEMALE, LifeStage.CYCLING))
        assertFalse(has(UserGender.FEMALE, LifeStage.POSTMENOPAUSE))
        assertFalse(has(UserGender.MALE, LifeStage.CYCLING))
    }

    @Test fun theDailyPlanStillPicksFromTheSameCandidates() {
        // New outdoor workouts live in the library; they never replace the coach's cycle- and energy-aware pick.
        EnergyZone.values().forEach { z ->
            val c = listOf(UserGender.FEMALE to LifeStage.CYCLING, UserGender.MALE to LifeStage.CYCLING, UserGender.FEMALE to LifeStage.POSTMENOPAUSE).flatMap { (g, st) ->
                routineCandidates(z, CoachInput(g, st, null, 8, 28, MensPhase.PEAK, java.util.Calendar.MONDAY, 9, null, emptySet(), daySeed = 20_000))
            }
            assertTrue(c.none { it.id in setOf("park_bench_circuit", "hill_stair_intervals", "outdoor_power_walk", "treadmill_walk") })
        }
    }
}

class TrainerCatalogTest {
    private fun cat(vararg items: String) = """{"items":[${items.joinToString(",")}]}"""

    @Test fun readsTheServersCatalog() {
        val m = parseTrainerCatalog(cat(
            """{"routineId":"hiit_power","trainer":"Coach Dana","title":"HIIT with Dana","credit":"Photo: Dana","photo":"https://holysteps.org/holysteps/media/trainer/hiit_power-p-0a1b2c3d.jpg","video":"https://holysteps.org/holysteps/media/trainer/hiit_power-v-0a1b2c3d.mp4"}""",
            """{"routineId":"easy_20","trainer":"","title":"","credit":"","photo":"","video":"https://cdn.example.com/walk/easy.m3u8"}"""
        ))
        assertEquals(setOf("hiit_power", "easy_20"), m.keys)
        val a = m.getValue("hiit_power")
        assertEquals("Coach Dana", a.trainer); assertTrue(a.hasPhoto && a.hasVideo)
        val b = m.getValue("easy_20")
        assertFalse(b.hasPhoto); assertTrue(b.hasVideo)
    }

    @Test fun refusesUnsafeOrMalformedEntries() {
        val bad = cat(
            """{"routineId":"Bad Id","photo":"https://cdn.example.com/a.jpg"}""",
            """{"routineId":"x1","photo":"http://cdn.example.com/a.jpg","video":""}""",
            """{"routineId":"x2","photo":"https://127.0.0.1/a.jpg"}""",
            """{"routineId":"x3","photo":"https://user:pw@cdn.example.com/a.jpg"}""",
            """{"routineId":"x4","photo":"https://cdn.example.com:8443/a.jpg"}""",
            """{"routineId":"x5","photo":"javascript:alert(1)"}""",
            """{"routineId":"x6","photo":"https://cdn.example.com/a.apk","video":"https://cdn.example.com/a.jpg"}""",
            """{"routineId":"x7"}""",
            "42", "null"
        )
        assertTrue(parseTrainerCatalog(bad).isEmpty())
        assertTrue(parseTrainerCatalog("not json").isEmpty())
        assertTrue(parseTrainerCatalog("").isEmpty())
        assertTrue(parseTrainerCatalog("""{"items":"nope"}""").isEmpty())
    }

    @Test fun mediaLinksAreCheckedByKind() {
        assertEquals("https://cdn.example.com/a/b.JPG", safeMediaUrl("https://cdn.example.com/a/b.JPG", false))
        assertEquals("", safeMediaUrl("https://cdn.example.com/a/b.mp4", false))
        assertEquals("", safeMediaUrl("https://cdn.example.com/a/b.jpg", true))
        assertEquals("https://cdn.example.com/x/list.m3u8?sig=abc", safeMediaUrl("https://cdn.example.com/x/list.m3u8?sig=abc", true))
        assertEquals("", safeMediaUrl("https://box.local/a.jpg", false))
        assertEquals("", safeMediaUrl("https://localhost/a.jpg", false))
        assertEquals("", safeMediaUrl("https://cdn.example.com/" + "a".repeat(600) + ".jpg", false))
        assertEquals("", safeMediaUrl(null, false))
    }

    @Test fun textIsCleanedAndBounded() {
        val m = parseTrainerCatalog(cat("""{"routineId":"a_1","trainer":"  ${"N".repeat(200)}\u0007 ","photo":"https://cdn.example.com/a.png"}"""))
        assertEquals(80, m.getValue("a_1").trainer.length)
        assertFalse(m.getValue("a_1").trainer.contains('\u0007'))
    }
}
