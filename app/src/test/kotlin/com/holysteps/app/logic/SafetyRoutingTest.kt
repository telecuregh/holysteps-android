package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

/**
 * Workout safety by age (CDC / WHO 2020) and in pregnancy (ACOG), the cycle never forcing intensity, the weekly
 * guideline numbers, sex-specific drink limits and the back-dated checkup "Done".
 */
class SafetyRoutingTest {
    private fun input(
        gender: UserGender = UserGender.MALE, stage: LifeStage = LifeStage.CYCLING, age: Int? = null, dow: Int = Calendar.MONDAY,
        phase: CyclePhase? = null, day: Int = 8, mens: MensPhase = MensPhase.PEAK, checkIn: DailyCheckIn? = null,
        pregnancyWeek: Int? = null, sabbath: Boolean = false
    ) = CoachInput(gender, stage, phase, day, 28, mens, dow, 9, checkIn, emptySet(), daySeed = 20_000,
        sabbath = sabbath, pregnancyWeek = pregnancyWeek, age = age)

    private fun ci(energy: Int) = DailyCheckIn("2026-12-05", 4, energy, 4, 4)
    private val week = Calendar.SUNDAY..Calendar.SATURDAY

    // ── Age ─────────────────────────────────────────────────────────────────────

    @Test fun at65AndOverNoJumpingOrSprintsEverywhere() {
        for (g in listOf(UserGender.MALE to LifeStage.CYCLING, UserGender.FEMALE to LifeStage.POSTMENOPAUSE, UserGender.FEMALE to LifeStage.CYCLING))
            for (z in EnergyZone.values()) for (d in week) {
                val c = routineCandidates(z, input(g.first, g.second, age = 72, dow = d))
                assertTrue("$g $z $d", c.isNotEmpty())
                assertTrue("$g $z $d: ${c.map { it.id }}", c.none { it.id in HIGH_IMPACT_ROUTINES })
                assertTrue(c.all { z in it.zones })
            }
        // A "peak" day for a 72-year-old man still never picks HIIT or sprints.
        for (d in week) for (e in 1..5) {
            val p = buildDailyCoachPlan(input(age = 72, dow = d, checkIn = ci(e)))
            assertFalse(p.routine.id in HIGH_IMPACT_ROUTINES)
            assertTrue(p.zone in p.routine.zones)
            p.stronger?.let { assertFalse(it.id in HIGH_IMPACT_ROUTINES) }
        }
    }

    @Test fun at65AndOverBalanceWorkThreeDaysAWeek() {
        val man = week.map { buildDailyCoachPlan(input(age = 70, dow = it)).routine.id }
        assertEquals(3, man.count { it == "balance_drills" })
        assertEquals("balance_drills", buildDailyCoachPlan(input(age = 70, dow = Calendar.MONDAY)).routine.id)
        // After menopause the strength days stay (Mon, Thu) and balance moves to Tue, Wed, Sat.
        val her = week.associateWith { buildDailyCoachPlan(input(UserGender.FEMALE, LifeStage.POSTMENOPAUSE, age = 70, dow = it)).routine }
        assertEquals(3, her.values.count { it.id == "balance_drills" })
        assertEquals(MoveKind.STRENGTH, her.getValue(Calendar.MONDAY).kind)
        assertEquals(MoveKind.STRENGTH, her.getValue(Calendar.THURSDAY).kind)
        // Not on the Sabbath, and not under 65.
        assertFalse(isBalanceDay(input(age = 70, dow = Calendar.MONDAY, sabbath = true)))
        assertFalse(isBalanceDay(input(age = 64, dow = Calendar.MONDAY)))
    }

    @Test fun from50TheDefaultsAreLowImpactAndYoungerAdultsKeepHiit() {
        val fifty = routineCandidates(EnergyZone.HIGH, input(age = 55))
        assertTrue(fifty.none { it.id in HIGH_IMPACT_ROUTINES })
        assertTrue(fifty.any { it.id == "gentle_intervals" })
        assertTrue(routineCandidates(EnergyZone.HIGH, input(age = 30)).any { it.id == "hiit_power" })
        assertTrue(routineCandidates(EnergyZone.HIGH, input(age = null)).any { it.id == "hiit_power" })
    }

    @Test fun programsGoLowImpactByAgeAndInPregnancy() {
        val strength = Programs.ALL.first { it.kind == ProgramKind.STRENGTH }
        val base = Programs.Tune.NORMAL to null
        assertEquals(Programs.Tune.LIGHTER, Programs.safeTune(base, strength, 1, 70, null).first)
        assertEquals(Programs.Tune.LIGHTER, Programs.safeTune(base, strength, 1, 30, 20).first)
        // Week 3 has squat jumps: lighter from 50; week 1 has none, so it stays as it was.
        assertTrue(Programs.hasJumps(strength, 15))
        assertEquals(Programs.Tune.LIGHTER, Programs.safeTune(base, strength, 15, 55, null).first)
        assertEquals(base, Programs.safeTune(base, strength, 1, 55, null))
        assertEquals(base, Programs.safeTune(base, strength, 15, 30, null))
        // The lighter version has no jumping moves left.
        val jumps = setOf("JUMP_JACK", "HIGH_KNEES", "SQUAT_JUMP", "BURPEE_DOWN", "SKATER")
        Programs.ALL.forEach { p -> (1..p.dayCount).forEach { d -> assertTrue(Programs.workout(p, d, Programs.Tune.LIGHTER).none { it.move in jumps }) } }
    }

    // ── Pregnancy ────────────────────────────────────────────────────────────────

    @Test fun pregnancyIsModerateNeverAllOutAndCarriesTheStopSigns() {
        val her = { e: Int?, w: Int -> buildDailyCoachPlan(input(UserGender.FEMALE, pregnancyWeek = w, checkIn = e?.let { ci(it) })) }
        assertEquals(EnergyZone.STEADY, her(null, 20).zone)           // about 150 moderate minutes a week (ACOG)
        assertEquals(EnergyZone.STEADY, her(5, 20).zone)              // lots of energy still stays moderate
        assertEquals(EnergyZone.LOW, her(2, 20).zone)                 // how she feels can make it gentler
        assertNull(her(null, 20).stronger)
        assertEquals(PREGNANCY_STOP_SIGNS, her(null, 20).routine.caution)
        listOf("bleeding", "fluid", "contractions", "dizziness", "chest pain", "calf").forEach { assertTrue(it, it in PREGNANCY_STOP_SIGNS) }
    }

    @Test fun afterWeek13NothingSupineHeavyAndNeverHighImpact() {
        assertTrue(supineSeconds(routineById("pilates_core")!!) > 60)
        assertTrue(supineSeconds(routineById("steady_strength")!!) > 60)
        assertEquals(0, supineSeconds(routineById("gentle_intervals")!!))
        for (w in listOf(8, 13, 14, 20, 36)) for (z in EnergyZone.values()) {
            val c = routineCandidates(z, input(UserGender.FEMALE, pregnancyWeek = w))
            assertTrue("$w $z", c.isNotEmpty() && c.all { z in it.zones })
            assertTrue(c.none { it.id in HIGH_IMPACT_ROUTINES })
            if (w > PREGNANCY_SUPINE_AFTER_WEEK) assertTrue("$w $z ${c.map { it.id }}", c.all { supineSeconds(it) <= 60 })
        }
        // First trimester: floor strength is still fine.
        assertTrue(routineCandidates(EnergyZone.STEADY, input(UserGender.FEMALE, pregnancyWeek = 10)).any { it.id == "steady_strength" })
        // The library follows the same rule.
        val lib = libraryRoutines(null, UserGender.FEMALE, LifeStage.CYCLING, pregnancyWeek = 20).map { it.id }
        assertFalse("pilates_core" in lib || "hiit_power" in lib || "hill_stair_intervals" in lib || "cramp_relief" in lib)
        assertTrue("gentle_intervals" in lib)
        assertEquals(ROUTINES.size, libraryRoutines(null, UserGender.FEMALE, LifeStage.CYCLING).size)
    }

    // ── The cycle ────────────────────────────────────────────────────────────────

    @Test fun theCycleNeverForcesIntensity() {
        for (ph in CyclePhase.values()) for (d in listOf(1, 2, 8, 14, 20, 26, 28)) {
            val z = buildDailyCoachPlan(input(UserGender.FEMALE, phase = ph, day = d)).zone
            assertTrue("$ph day $d: $z", z == EnergyZone.STEADY || z == EnergyZone.LOW)
        }
        // Period day 1 is no longer a forced rest day, and feeling good on it makes it a steady day.
        assertEquals(EnergyZone.LOW, buildDailyCoachPlan(input(UserGender.FEMALE, phase = CyclePhase.MENSTRUAL, day = 1)).zone)
        assertEquals(EnergyZone.STEADY, buildDailyCoachPlan(input(UserGender.FEMALE, phase = CyclePhase.MENSTRUAL, day = 1, checkIn = ci(4))).zone)
        assertEquals(EnergyZone.HIGH, buildDailyCoachPlan(input(UserGender.FEMALE, phase = CyclePhase.FOLLICULAR, day = 8, checkIn = ci(5))).zone)
    }

    // ── Weekly guideline numbers ─────────────────────────────────────────────────

    @Test fun workoutsCountTowardActiveMinutesAndStrengthDaysAreTracked() {
        val today = "2026-12-05" // a Saturday
        val dates = weekDatesSoFar(today)
        assertEquals(6, dates.size)
        assertTrue("2026-11-30" in dates && "2026-11-29" !in dates)
        val log = listOf(
            CoachSession("2026-12-01", "hiit_power", MoveKind.HIIT, 20, 0),
            CoachSession("2026-12-02", "strength_builder", MoveKind.STRENGTH, 30, 0),
            CoachSession("2026-12-03", "brisk_prayer_walk", MoveKind.WALK, 25, 0),   // minutes come from the recorded walk
            CoachSession("2026-12-04", "gentle_yoga", MoveKind.YOGA, 12, 0),
            CoachSession("2026-11-28", "strength_builder", MoveKind.STRENGTH, 30, 0)  // last week
        )
        assertEquals(50, workoutActiveMinutes(log, dates))
        assertEquals(1, strengthDays(log, emptySet(), emptyList(), emptyList(), dates))
        assertEquals(3, strengthDays(log, setOf("2026-12-02", "2026-12-04"), listOf("2026-12-05"), emptyList(), dates))
        val report = WeeklyReport.build(WeeklyReport.Input(today, false, 8000, mapOf(today to 9000), emptyList(), emptySet(), activeMinutes = 160, strengthDays = 1))
        val body = report.sections.first { it.title == "Body" }.lines
        assertTrue(body.any { it.startsWith("Active minutes: 160") })
        assertTrue(body.contains("Strength days: 1 of $WEEKLY_STRENGTH_TARGET_DAYS."))
    }

    // ── Drinks and water ─────────────────────────────────────────────────────────

    @Test fun drinkLimitsAreBySexAndWaterGoalsToo() {
        val eight = listOf(2, 1, 1, 1, 1, 1, 1)
        assertNotNull(DrinkLimits.warning(eight, UserGender.FEMALE))
        assertNull(DrinkLimits.warning(eight, UserGender.MALE))
        assertNotNull(DrinkLimits.warning(eight, UserGender.UNSET))                  // unknown: the lower limit
        assertNotNull(DrinkLimits.warning(listOf(3, 3, 3, 3, 2, 1, 0), UserGender.MALE)) // 15 a week
        assertNotNull(DrinkLimits.warning(listOf(4, 0, 0, 0, 0, 0, 0), UserGender.FEMALE)) // more than 3 on one day
        assertNull(DrinkLimits.warning(listOf(4, 0, 0, 0, 0, 0, 0), UserGender.MALE))
        assertNotNull(DrinkLimits.warning(listOf(1, 0, 0, 0, 0, 0, 0), UserGender.FEMALE, pregnant = true))
        assertNull(DrinkLimits.warning(List(7) { 0 }, UserGender.FEMALE, pregnant = true))
        assertEquals(13, SelfCareReminders.waterGoalFor(UserGender.MALE))
        assertEquals(9, SelfCareReminders.waterGoalFor(UserGender.FEMALE))
        assertEquals(9, SelfCareReminders.waterGoalFor(UserGender.UNSET))
        assertEquals(10, SelfCareReminders.waterGoalFor(UserGender.FEMALE, pregnant = true))
    }

    // ── Checkups: "Done" on the day it was really done ───────────────────────────

    @Test fun backDatedCheckupsAreDueFromTheDayTheyWereDone() {
        val today = java.time.LocalDate.of(2026, 12, 5).toEpochDay()
        val p = MenCareRules.Profile(56, false, false, false)
        val colon = MenCareRules.ALL.first { it.id == "colon" }
        // Colonoscopy 6 years ago: next one in about 4 years, not 10.
        val sixYearsAgo = java.time.LocalDate.of(2020, 12, 5).toEpochDay()
        val done = MenCareRules.doneDay(sixYearsAgo, today)
        assertEquals(sixYearsAgo, done)
        val next = MenCareRules.nextDue(colon, p, done, today)!!
        assertTrue(next - today in (3 * 365L)..(4 * 365L + 2))
        assertEquals(MenCareRules.Status.OK, MenCareRules.status(next, today))
        // Done 11 years ago: due now.
        val elevenYearsAgo = java.time.LocalDate.of(2015, 12, 5).toEpochDay()
        assertEquals(MenCareRules.Status.DUE, MenCareRules.status(MenCareRules.nextDue(colon, p, MenCareRules.doneDay(elevenYearsAgo, today), today), today))
        // A yearly flu shot done 11 months ago is due soon.
        val flu = MenCareRules.ALL.first { it.id == "flu" }
        val elevenMonths = java.time.LocalDate.of(2026, 1, 5).toEpochDay()
        assertEquals(MenCareRules.Status.SOON, MenCareRules.status(MenCareRules.nextDue(flu, p, MenCareRules.doneDay(elevenMonths, today), today), today))
        // Past dates only: a future date (or none) means today; nothing older than the picker allows.
        assertEquals(today, MenCareRules.doneDay(today + 30, today))
        assertEquals(today, MenCareRules.doneDay(null, today))
        assertEquals(today - MenCareRules.EARLIEST_DONE_YEARS * 366L, MenCareRules.doneDay(0L, today))
    }
}
