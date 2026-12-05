package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

class WellbeingLogicTest {
    private fun ci(date: String, peace: Int, energy: Int = 3, sleep: String = "", symptoms: Set<String> = emptySet(), gratitude: String = "") =
        DailyCheckIn(date, mood = 3, energy = energy, clarity = 3, peace = peace, sleep = sleep, symptoms = symptoms, gratitude = gratitude)

    @Test fun streakCountsConsecutiveDaysEndingTodayOrYesterday() {
        val list = listOf(ci("2026-11-08", 3), ci("2026-11-09", 3), ci("2026-11-10", 3), ci("2026-11-05", 3))
        assertEquals(3, checkInStreak(list, "2026-11-10"))
        assertEquals(3, checkInStreak(list.filter { it.date != "2026-11-10" } + ci("2026-11-07", 3), "2026-11-10"))
        assertEquals(0, checkInStreak(emptyList(), "2026-11-10"))
    }

    @Test fun upsertReplacesSameDay() {
        val a = upsertCheckIn(listOf(ci("2026-11-10", 2)), ci("2026-11-10", 5))
        assertEquals(1, a.size); assertEquals(5, a[0].peace)
    }

    @Test fun serializationRoundTrips() {
        val list = listOf(ci("2026-11-09", 4, symptoms = setOf("😣 Cramps"), gratitude = "Sun \"light\""), ci("2026-11-10", 2, sleep = "poor"))
        assertEquals(list.map { it.copy(savedMs = 0) }, parseCheckIns(serializeCheckIns(list)).map { it.copy(savedMs = 0) })
    }

    @Test fun prayerInsightNeedsEnoughDaysAndARealDifference() {
        val days = (1..8).map { "2026-11-%02d".format(it) }
        val checkIns = days.mapIndexed { i, d -> ci(d, peace = if (i % 2 == 0) 5 else 2) }
        val signals = days.mapIndexed { i, d -> d to DaySignals(prayed = i % 2 == 0) }.toMap()
        val insights = computeTrendInsights(checkIns, signals)
        val prayer = insights.firstOrNull { it.metric == WellMetric.PEACE && "pray" in it.text }
        assertNotNull(prayer)
        assertEquals(4, prayer!!.withDays); assertEquals(4, prayer.withoutDays)
        assertEquals(3.0, prayer.delta, 0.001)
        // Too few days → nothing invented.
        assertTrue(computeTrendInsights(checkIns.take(4), signals).none { "pray" in it.text })
    }

    @Test fun unknownStepDaysAreLeftOutOfStepComparisons() {
        val days = (1..8).map { "2026-11-%02d".format(it) }
        val checkIns = days.map { ci(it, 3, energy = 3) }
        val signals = days.associateWith { DaySignals(stepGoalMet = null) }
        assertTrue(computeTrendInsights(checkIns, signals).none { "step" in it.text })
    }

    @Test fun symptomWordsStripsOnlyEmojiPrefixes() {
        assertEquals("Cramps", symptomWords("😣 Cramps"))
        assertEquals("Mood swings", symptomWords("Mood swings"))
        assertEquals("Bleeding or spotting", symptomWords(POSTMENOPAUSE_BLEEDING))
    }

    @Test fun lastNDatesAndShiftCrossMonthAndYear() {
        assertEquals(listOf("2026-12-30", "2026-12-31", "2027-01-01"), lastNDates("2027-01-01", 3))
        assertEquals("2028-02-29", shiftDate("2028-02-28", 1))
    }
}

class HabitCirclesLogicTest {
    private fun c(date: String, uid: String) = HabitCheckinDoc(uid = uid, date = date)

    @Test fun thresholdIsMostOfTheCircleButNeverBelowTwo() {
        assertEquals(1, groupThreshold(1)); assertEquals(2, groupThreshold(2)); assertEquals(2, groupThreshold(3))
        assertEquals(3, groupThreshold(5)); assertEquals(6, groupThreshold(10)); assertEquals(12, groupThreshold(20))
    }

    @Test fun groupStreakWaitsForTodayToClose() {
        val list = listOf(
            c("2026-11-08", "a"), c("2026-11-08", "b"),
            c("2026-11-09", "a"), c("2026-11-09", "b"),
            c("2026-11-10", "a")                       // today: only 1 of 3 so far
        )
        assertEquals(2, groupStreak(list, 3, "2026-11-10"))
        assertEquals(3, groupStreak(list + c("2026-11-10", "c"), 3, "2026-11-10"))
        // Duplicate check-ins from one person don't count twice.
        assertEquals(0, groupStreak(listOf(c("2026-11-10", "a"), c("2026-11-10", "a")), 3, "2026-11-10"))
    }

    @Test fun bestStreakAndMemberStreak() {
        val list = listOf("2026-11-01", "2026-11-02", "2026-11-03", "2026-11-06", "2026-11-07").flatMap { listOf(c(it, "a"), c(it, "b")) }
        assertEquals(3, bestGroupStreak(list, 2))
        assertEquals(2, memberStreak(list, "a", "2026-11-08"))
        assertEquals(0, memberStreak(list, "z", "2026-11-08"))
    }

    @Test fun dayNumberAndCompletion() {
        assertEquals(1, circleDayNumber("2026-11-10", "2026-11-10"))
        assertEquals(31, circleDayNumber("2026-10-31", "2026-11-30"))
        assertNull(circleDayNumber("2026-11-11", "2026-11-10"))
        val list = listOf(c("2026-11-09", "a"), c("2026-11-09", "b"), c("2026-11-10", "a"))
        assertEquals(0.75, circleCompletion(list, 2, "2026-11-09", "2026-11-10"), 0.0001)
    }

    @Test fun proofFromInAppActivity() {
        val today = "2026-11-10"
        val base = AppState(todaySteps = 9000, user = UserProfile(stepGoal = 8000))
        assertEquals(true, habitProofMet(HabitProof.STEP_GOAL, base, today))
        assertEquals(false, habitProofMet(HabitProof.WORKOUT, base, today))
        assertNull(habitProofMet(HabitProof.MANUAL, base, today))
        val prayedAndWalked = base.copy(prayerDone = listOf(true, false, false, false))
        assertEquals(true, habitProofMet(HabitProof.PRAY_AND_MOVE, prayedAndWalked, today))
        assertFalse(honorCheckInAllowed(HabitProof.STEP_GOAL, base))
        assertTrue(honorCheckInAllowed(HabitProof.STEP_GOAL, base.copy(hasStepSensor = false)))
    }
}

class SanctuaryLogicTest {
    @Test fun parsesPausesAndBreathMarkup() {
        val segs = parseScript("Hello there.\n\n[PAUSE 5 SECONDS]\n\n[BREATHE BOX 3]\n\nAmen.")
        assertEquals(4, segs.size)
        assertTrue(segs[1] is ScriptSegment.Pause && (segs[1] as ScriptSegment.Pause).seconds == 5)
        val b = segs[2] as ScriptSegment.Breathe
        assertEquals(BreathPattern.BOX, b.pattern); assertEquals(3, b.cycles)
    }

    @Test fun everyJourneyParsesCleanly() {
        assertTrue(SANCTUARY_JOURNEYS.size >= 27)
        assertEquals(SANCTUARY_JOURNEYS.size, SANCTUARY_JOURNEYS.map { it.id }.toSet().size)
        SANCTUARY_JOURNEYS.forEach { j ->
            assertTrue("${j.id} has no content", j.segments.isNotEmpty())
            j.segments.filterIsInstance<ScriptSegment.Speech>().forEach { s ->
                assertFalse("${j.id}: markup leaked into narration: ${s.text.take(60)}", s.text.contains("[") || s.text.contains("]"))
                assertFalse("${j.id}: uses the divine name", s.text.contains("Yahweh"))
            }
            assertTrue("${j.id} is implausibly short", j.estimatedSeconds >= 60)
        }
    }

    @Test fun breathSessionsRebuildFromTheirId() {
        val j = breathJourney(BreathPattern.CALM, 5)
        val again = sanctuaryJourneyById(j.id)
        assertNotNull(again); assertEquals(j.script, again!!.script)
        assertNull(sanctuaryJourneyById("breath_nope_5"))
        assertNull(sanctuaryJourneyById("breath_box_999"))
    }
}

class CoachLogicTest {
    private fun input(
        gender: UserGender = UserGender.FEMALE, stage: LifeStage = LifeStage.CYCLING, phase: CyclePhase? = CyclePhase.FOLLICULAR,
        day: Int = 8, dow: Int = Calendar.MONDAY, checkIn: DailyCheckIn? = null, symptoms: Set<String> = emptySet()
    ) = CoachInput(gender, stage, phase, day, 28, MensPhase.PEAK, dow, 9, checkIn, symptoms, daySeed = 20_000)

    private fun ci(energy: Int, sleep: String = "", mood: Int = 3) = DailyCheckIn("2026-11-10", mood, energy, 3, 3, sleep)

    @Test fun checkInTunesTheZone() {
        // The cycle phase never sets the day harder: follicular is a steady day until she says she feels great.
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input()).zone)
        assertEquals(EnergyZone.HIGH, buildDailyCoachPlan(input(checkIn = ci(5))).zone)
        assertEquals(EnergyZone.RECOVER, buildDailyCoachPlan(input(checkIn = ci(1))).zone)
        assertEquals(EnergyZone.LOW, buildDailyCoachPlan(input(checkIn = ci(2))).zone)
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input(checkIn = ci(4, sleep = "poor"))).zone)
        assertEquals(EnergyZone.LOW, buildDailyCoachPlan(input(symptoms = setOf("😣 Cramps"))).zone)
        assertTrue(buildDailyCoachPlan(input()).needsCheckIn)
        assertFalse(buildDailyCoachPlan(input(checkIn = ci(3))).needsCheckIn)
    }

    @Test fun planRoutineAlwaysFitsItsZone() {
        for (phase in CyclePhase.values()) for (e in 1..5) for (dow in Calendar.SUNDAY..Calendar.SATURDAY) {
            val plan = buildDailyCoachPlan(input(phase = phase, day = 3, dow = dow, checkIn = ci(e)))
            assertTrue("${plan.routine.id} not for ${plan.zone}", plan.zone in plan.routine.zones)
        }
    }

    @Test fun postMenopauseFollowsTheVitalityWeekWithoutCycleLanguage() {
        val monday = buildDailyCoachPlan(input(stage = LifeStage.POSTMENOPAUSE, phase = null, dow = Calendar.MONDAY))
        assertEquals(MoveKind.STRENGTH, monday.routine.kind)
        val wednesday = buildDailyCoachPlan(input(stage = LifeStage.POSTMENOPAUSE, phase = null, dow = Calendar.WEDNESDAY))
        assertEquals(MoveKind.BALANCE, wednesday.routine.kind)
        listOf(monday, wednesday).forEach { p ->
            val text = (p.reasons + p.rhythmLabel).joinToString(" ").lowercase()
            assertFalse(text, "period" in text || "cycle" in text || "luteal" in text)
        }
    }

    @Test fun everyRoutineIsCompleteAndDemonstrable() {
        ROUTINES.forEach { r ->
            if (r.externalRoute == null) {
                assertTrue("${r.id} has no steps", r.steps.isNotEmpty())
                assertTrue("${r.id} is ${r.minutes} min", r.minutes in (if (r.id == com.holysteps.app.data.MorningStretch.ROUTINE_ID) 3..3 else 5..45))
            }
            r.steps.forEach { s -> assertTrue("${r.id}/${s.name}", s.seconds in 5..600) }
        }
    }
}

class DemoMappingTest {
    @Test fun everyStepHasItsOwnDemonstration() {
        val unmatched = ROUTINES.flatMap { r -> r.steps.filter { !it.isRest }.map { r.id to it.name } }
            .filter { (_, name) ->
                com.holysteps.app.ui.art.motionForStep(name) == com.holysteps.app.ui.art.Moves.MARCH && !name.contains("march", ignoreCase = true)
            }
        assertTrue("Steps falling back to the generic march demo: $unmatched", unmatched.isEmpty())
    }
}
