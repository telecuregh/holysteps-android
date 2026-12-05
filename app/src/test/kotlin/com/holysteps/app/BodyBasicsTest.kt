package com.holysteps.app

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test

class BodyBasicsTest {

    private fun input(
        sleepMin: Int? = null, sleepRated: String? = null, rhr: Int? = null, base: Int? = null,
        steps: Int? = null, workout: Boolean = false, sets: Int = 0, drinks: Int = 0, energy: Int? = null,
    ) = Readiness.Input(sleepMin, sleepRated, rhr, base, steps, 8000, workout, sets, drinks, energy)

    @Test fun readinessNeedsSomethingToGoOn() {
        assertNull(Readiness.score(input()))
    }

    @Test fun aFullNightAndCalmHeartMeansReady() {
        val r = Readiness.score(input(sleepMin = 8 * 60, rhr = 55, base = 58, steps = 3000, energy = 4))!!
        assertTrue(r.score >= 80)
        assertEquals("Ready to push", r.label)
    }

    @Test fun shortSleepHighHeartRateAndDrinksMeansRest() {
        val r = Readiness.score(input(sleepMin = 5 * 60, rhr = 66, base = 58, drinks = 3, energy = 2))!!
        assertTrue("was ${r.score}", r.score < 40)
        assertEquals("Rest and recover", r.label)
        assertTrue(r.reasons.any { it.contains("3 drinks") })
    }

    @Test fun ratedSleepWorksWithoutAWatch() {
        val r = Readiness.score(input(sleepRated = "poor"))!!
        assertEquals(50, r.score)
        assertEquals("Go easy", r.label)
    }

    @Test fun strengthAddsWeightOnlyAtTheTopOfTheRange() {
        val l1 = BodyBasics.Lift(1, "2026-11-01", "Squat", listOf(BodyBasics.LiftSet(12, 135.0), BodyBasics.LiftSet(12, 135.0)))
        assertTrue(Strength.nextTarget(listOf(l1), "squat")!!.contains("140 lb"))
        val l2 = BodyBasics.Lift(2, "2026-11-03", "Squat", listOf(BodyBasics.LiftSet(12, 140.0), BodyBasics.LiftSet(9, 140.0)))
        assertTrue(Strength.nextTarget(listOf(l1, l2), "Squat")!!.startsWith("Next: stay at 140 lb"))
    }

    @Test fun aHeavierSetIsANewBest() {
        val a = BodyBasics.Lift(1, "2026-11-01", "Bench press", listOf(BodyBasics.LiftSet(8, 135.0)))
        val b = BodyBasics.Lift(2, "2026-11-04", "Bench press", listOf(BodyBasics.LiftSet(8, 145.0)))
        assertFalse(Strength.isBest(listOf(a), a))
        assertTrue(Strength.isBest(listOf(a, b), b))
    }

    @Test fun bloodPressureBands() {
        assertEquals(Numbers.Band.GOOD, Numbers.judge(BodyBasics.NumberKind.BP, 115.0, 75.0)!!.band)
        assertEquals(Numbers.Band.WATCH, Numbers.judge(BodyBasics.NumberKind.BP, 125.0, 78.0)!!.band)
        assertEquals(Numbers.Band.HIGH, Numbers.judge(BodyBasics.NumberKind.BP, 132.0, 79.0)!!.band)
        assertEquals(Numbers.Band.URGENT, Numbers.judge(BodyBasics.NumberKind.BP, 185.0, 100.0)!!.band)
    }

    @Test fun bmiNeedsHeight() {
        assertNull(Numbers.judge(BodyBasics.NumberKind.WEIGHT, 180.0, heightCm = 0))
        assertTrue(Numbers.judge(BodyBasics.NumberKind.WEIGHT, 180.0, heightCm = 180)!!.words.startsWith("BMI 25.2"))
    }

    @Test fun checkupsFollowAgeAndSex() {
        val man60 = MenCareRules.checkupsFor(MenCareRules.Profile(60, false, false, false), women = false).map { it.id }
        assertTrue("psa" in man60)
        assertTrue("colon" in man60)
        assertFalse("w_breast" in man60)
        val woman30 = MenCareRules.checkupsFor(MenCareRules.Profile(30, false, false, false), women = true).map { it.id }
        assertTrue("w_cervix" in woman30)
        assertFalse("colon" in woman30)
        assertTrue(MenCareRules.checkupsFor(MenCareRules.Profile(30, false, false, false), women = true).none { it.vaccine })
    }

    @Test fun colonIntervalFollowsTheChosenTest() {
        val colon = MenCareRules.ALL.first { it.id == "colon" }
        val done = 20_000L
        assertEquals(done + 365, MenCareRules.nextDue(colon, MenCareRules.Profile(50, false, false, false, colonEvery = 1), done, done + 10))
        assertEquals(done + 3650, MenCareRules.nextDue(colon, MenCareRules.Profile(50, false, false, false), done, done + 10))
        val psa = MenCareRules.ALL.first { it.id == "psa" }
        assertTrue("55–69" in psa.what && "decision" in psa.what)
    }

    @Test fun everyMindTrackHasSevenFullDays() {
        assertEquals(8, MindTracks.ALL.size)
        assertEquals(4, MindTracks.forGender(UserGender.MALE).size)
        assertEquals(4, MindTracks.forGender(UserGender.FEMALE).size)
        assertEquals(8, MindTracks.forGender(UserGender.UNSET).size)
        MindTracks.ALL.forEach { t ->
            assertEquals(t.id, 7, t.days.size)
            t.days.forEach { d -> assertTrue(d.read.isNotBlank() && d.doThis.isNotBlank() && d.write.isNotBlank() && d.ref.isNotBlank()) }
        }
    }

    @Test fun drinksShowUpInWholeYou() {
        val days = (0 until 30).map { shiftDate("2026-11-14", -(29 - it)) }
        val habits = days.mapIndexed { i, d -> d to BodyBasics.HabitDay(d, drinks = if (i % 2 == 0) 3 else 0) }.toMap()
        val rows = days.mapIndexed { i, d ->
            // Poor sleep the morning after a drinking day, good otherwise.
            WholeYou.Row(date = d, sleepRated = if (i > 0 && (i - 1) % 2 == 0) 1 else 3, drinks = habits[d]?.drinks)
        }
        val f = WholeYou.findings(rows, faith = true)
        assertTrue(f.map { it.id }.toString(), f.any { it.id.startsWith("drinks_sleep") })
    }
}
