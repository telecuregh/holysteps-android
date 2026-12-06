package com.holysteps.app.logic

import com.holysteps.app.data.*
import com.holysteps.app.health.HealthSnapshot
import com.holysteps.app.health.SleepSummary
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

/** The parts that tie the app together: the Sabbath, the day's step target, the ring or watch in the coach, comfort words, Trends. */
class WorksTogetherTest {
    private val now = 1_794_430_000_000L
    private fun night(min: Int) = SleepSummary(now - min * 60_000L, now, min)
    private fun input(phase: CyclePhase? = CyclePhase.FOLLICULAR, day: Int = 9, wear: HealthSnapshot? = null, sabbath: Boolean = false, checkIn: DailyCheckIn? = null) =
        CoachInput(UserGender.FEMALE, LifeStage.CYCLING, phase, day, 28, MensPhase.PEAK, Calendar.WEDNESDAY, 9, checkIn, emptySet(), 3,
            wear = wear, sabbath = sabbath)

    @Test fun weekdaysAndTheSabbath() {
        assertEquals(DayPlan.SUNDAY, DayPlan.weekday("2026-11-29"))
        assertEquals(DayPlan.SATURDAY, DayPlan.weekday("2026-11-28"))
        assertEquals(Calendar.THURSDAY, DayPlan.weekday("1970-01-01"))
        assertTrue(DayPlan.isSabbath("2026-11-29", DayPlan.SUNDAY))
        assertFalse(DayPlan.isSabbath("2026-11-29", DayPlan.SABBATH_OFF))
        assertFalse(DayPlan.isSabbath("2026-11-28", DayPlan.SUNDAY))
    }

    @Test fun restingOnTheSabbathNeverBreaksAStreak() {
        // Saturday to Monday with Sunday as the Sabbath: one day as a streak counts it.
        assertEquals(1, DayPlan.streakGap("2026-11-28", "2026-11-30", DayPlan.SUNDAY))
        assertEquals(2, DayPlan.streakGap("2026-11-28", "2026-11-30", DayPlan.SABBATH_OFF))
        // A real missed weekday still counts.
        assertEquals(2, DayPlan.streakGap("2026-11-27", "2026-11-30", DayPlan.SUNDAY))
        // Two weeks of only Sabbaths in between: each one skipped.
        assertEquals(DayPlan.streakGap("2026-11-21", "2026-11-23", DayPlan.SUNDAY), 1)
        assertEquals(-1, DayPlan.streakGap("", "2026-11-30", DayPlan.SUNDAY))
        assertEquals(0, DayPlan.streakGap("2026-11-30", "2026-11-30", DayPlan.SUNDAY))
    }

    @Test fun theStepTargetIsGentlerOnGentleDaysNeverHarderAndNoneOnTheSabbath() {
        assertEquals(8000, DayPlan.stepTarget(8000, 1.15, false))
        assertEquals(8000, DayPlan.stepTarget(8000, 1.0, false))
        assertEquals(6400, DayPlan.stepTarget(8000, 0.8, false))
        assertEquals(4800, DayPlan.stepTarget(8000, 0.6, false))
        assertEquals(0, DayPlan.stepTarget(8000, 0.6, true))
        assertEquals(500, DayPlan.stepTarget(600, 0.6, false))
        assertEquals(300, DayPlan.stepTarget(300, 0.6, false))
    }

    @Test fun aRingOrWatchShapesTheDay() {
        // The cycle explains the day but never sets it harder — baseZone cites McNulty 2020 and Colenso-Semple 2023
        // for at most a small, inconsistent performance difference across the cycle — so follicular is a steady day.
        // This assertion previously expected HIGH, from before that forced intensity was removed.
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input()).zone)
        // A short night takes a steady day down to gentle, and says where that came from.
        val short = buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(4 * 60 + 20))))
        assertEquals(EnergyZone.LOW, short.zone)
        assertTrue(short.reasons.any { it.contains("ring or watch") && it.contains("4h 20m") })
        // Between five and six hours there is nothing to lower on a steady day, so it holds — and says nothing,
        // because that branch only fires above steady.
        val fiveish = buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(5 * 60 + 30))))
        assertEquals(EnergyZone.STEADY, fiveish.zone)
        assertEquals(EnergyZone.LOW, buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(4 * 60)))).zone)
        // Resting heart rate well above the person's own usual.
        val hr = buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, restingHr = 66, restingHrBaseline = 58)))
        assertEquals(EnergyZone.LOW, hr.zone)
        assertTrue(hr.reasons.any { it.contains("66") && it.contains("58") })
        // A sleep rating the person gave wins over the watch: the same 4h 20m night no longer lowers the day.
        val rated = DailyCheckIn("2026-11-11", mood = 4, energy = 4, clarity = 4, peace = 4, sleep = "great")
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(4 * 60 + 20)), checkIn = rated)).zone)
        // A good night changes nothing, so the day stays the steady one the rhythm set. (This expected HIGH while
        // the follicular phase forced a hard day; the assertion is the same point, against the current base.)
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(8 * 60), restingHr = 57, restingHrBaseline = 58))).zone)
        // The gentle day lowers the step target the same way everywhere.
        assertTrue(buildDailyCoachPlan(input(wear = HealthSnapshot(at = now, sleep = night(4 * 60)))).stepTargetMultiplier < 1.0)
    }

    @Test fun theSabbathPlanIsAboutRest() {
        val p = buildDailyCoachPlan(input(sabbath = true))
        assertTrue(p.zone.rank <= EnergyZone.LOW.rank)
        assertTrue(p.reasons.any { it.contains("Sabbath") })
        assertTrue(devotionalPoolFor(EnergyZone.RECOVER).any { it.id == p.devotional.id })
    }

    private fun cycleState(phase: CyclePhase, day: Int, symptoms: Set<String> = emptySet()) = AppState(
        user = UserProfile(gender = UserGender.FEMALE, lastPeriodStart = "2026-11-01", cycleLength = 28),
        cyclePhase = phase, currentCycleDay = day, symptomsToday = symptoms
    )

    @Test fun comfortFollowsTheWeekOfTheCycleAndWhatTodayIsLike() {
        assertEquals(ComfortMoment.PERIOD, ComfortWords.forCycle(cycleState(CyclePhase.MENSTRUAL, 2), null))
        assertEquals(ComfortMoment.PERIOD_PAIN, ComfortWords.forCycle(cycleState(CyclePhase.MENSTRUAL, 2, setOf("😣 Cramps")), null))
        assertEquals(ComfortMoment.FRESH_START, ComfortWords.forCycle(cycleState(CyclePhase.FOLLICULAR, 8), null))
        assertEquals(ComfortMoment.STRONG, ComfortWords.forCycle(cycleState(CyclePhase.OVULATION, 14), null))
        assertEquals(ComfortMoment.LUTEAL, ComfortWords.forCycle(cycleState(CyclePhase.LUTEAL, 18), null))
        assertEquals(ComfortMoment.LATE_LUTEAL, ComfortWords.forCycle(cycleState(CyclePhase.LUTEAL, 26), null))
        // A headache mid-cycle isn't period pain; a short night says more about today.
        assertEquals(ComfortMoment.SHORT_SLEEP, ComfortWords.forCycle(cycleState(CyclePhase.FOLLICULAR, 8, setOf("Headache")), HealthSnapshot(at = now, sleep = night(300))))
        assertEquals(ComfortMoment.SABBATH, ComfortWords.forFitness(EnergyZone.HIGH, sabbath = true, wear = null))
        assertEquals(ComfortMoment.TIRED, ComfortWords.forFitness(EnergyZone.LOW, false, null))
        assertEquals(ComfortMoment.STRONG_DAY, ComfortWords.forFitness(EnergyZone.HIGH, false, null))
        val man = AppState(user = UserProfile(gender = UserGender.MALE), mensPhase = MensPhase.REST)
        assertEquals(ComfortMoment.MEN_REST, ComfortWords.forWellness(man, null))
        val later = AppState(user = UserProfile(gender = UserGender.FEMALE, lifeStage = LifeStage.POSTMENOPAUSE))
        assertEquals(ComfortMoment.LATER_LIFE, ComfortWords.forWellness(later, null))
    }

    @Test fun everyMomentHasAVerseAndAPlainLine() {
        ComfortMoment.entries.forEach { m ->
            val w = ComfortWords.word(m, 5)
            assertNotNull(m.name, w.verse)
            assertTrue(m.name, ComfortWords.hasLine(m))
            assertTrue(w.text(faith = false).isNotBlank())
        }
        ComfortWords.allVerses().forEach { v -> assertTrue(v.reference, v.verse.length > 15 && v.note.isNotBlank()) }
        // Wellness-mode lines never carry Scripture or faith words.
        ComfortMoment.entries.forEach { m -> assertFalse(Regex("(?i)\\b(god|lord|pray|faith|scripture|sabbath)\\b").containsMatchIn(ComfortWords.word(m, 0).text(false))) }
        // Same day, same word.
        assertEquals(ComfortWords.word(ComfortMoment.TIRED, 7), ComfortWords.word(ComfortMoment.TIRED, 7))
    }

    @Test fun ringOrWatchFindingsNeedEnoughNightsAndARealDifference() {
        val sleep = mutableMapOf<String, Int>(); val steps = mutableMapOf<String, Int>()
        for (i in 1..12) {
            val wake = shiftDate("2026-11-30", -i)
            val walked = i % 2 == 0
            steps[shiftDate(wake, -1)] = if (walked) 9000 else 3000
            sleep[wake] = if (walked) 450 else 405
        }
        val found = wearInsights(sleep, steps, 8000, emptyList())
        assertEquals(1, found.size)
        assertTrue(found[0].text.contains("longer") && found[0].text.contains("45m"))
        // Too few nights, or too small a difference: nothing.
        assertTrue(wearInsights(sleep.entries.take(5).associate { it.toPair() }, steps, 8000, emptyList()).isEmpty())
        assertTrue(wearInsights(sleep.mapValues { 420 }, steps, 8000, emptyList()).isEmpty())
        assertEquals("poor", DayPlan.sleepQualityFrom(320))
        assertEquals("okay", DayPlan.sleepQualityFrom(400))
        assertEquals("great", DayPlan.sleepQualityFrom(480))
        assertNull(DayPlan.sleepQualityFrom(null))
    }
}
