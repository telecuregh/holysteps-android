package com.holysteps.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId

/** The Living Home decision rules (data/LivingHome.kt): first match wins, and the words fit the person. */
class LivingHomeTest {
    private val day = "2026-12-04"   // a Friday
    private fun check(mood: Int = 4, peace: Int = 4, energy: Int = 4, date: String = day) =
        DailyCheckIn(date = date, mood = mood, energy = energy, clarity = 3, peace = peace)
    private fun t(hour: Int = 15, faith: Boolean = true) = LivingHome.Today(today = day, hour = hour, faith = faith)

    // ── 1. Hero line ──

    @Test fun careComesFirst() {
        val busy = t().copy(sleepMin = 300, perfectDayYesterday = true, prayerStreak = 7, leverFindingId = "morning_sleep")
        assertEquals("Short night. Today's goal is gentler.", LivingHome.heroLine(busy))
        assertEquals("Your heart is working harder today. Go easy.", LivingHome.heroLine(t().copy(restingHr = 66, restingHrUsual = 60)))
        assertEquals("A heavy start. Be gentle with yourself.", LivingHome.heroLine(t().copy(checkIn = check(mood = 2))))
        assertEquals("A rest day. Your streak is safe.", LivingHome.heroLine(t().copy(bodyRest = true)))
        // A heart rate only a little above usual is not a care day.
        assertFalse(LivingHome.heroLine(t().copy(restingHr = 63, restingHrUsual = 60)).contains("heart"))
    }

    @Test fun peaceOnlyCountsInFaithMode() {
        assertEquals("A heavy start. Be gentle with yourself.", LivingHome.heroLine(t().copy(checkIn = check(peace = 1))))
        assertFalse(LivingHome.heroLine(t(faith = false).copy(checkIn = check(peace = 1))).startsWith("A heavy start"))
    }

    @Test fun winsThenPatternsThenRhythm() {
        assertEquals("Perfect Day yesterday. Keep it going.", LivingHome.heroLine(t().copy(perfectDayYesterday = true, prayerStreak = 7)))
        assertEquals("7 days of prayer in a row.", LivingHome.heroLine(t().copy(prayerStreak = 7)))
        assertEquals("7 days of practice in a row.", LivingHome.heroLine(t(faith = false).copy(prayerStreak = 7)))
        // 8 is not a milestone. A walking-streak "milestone" gets no line at all (patent design-around P2): the next rule speaks.
        assertEquals("You hit your step goal yesterday.", LivingHome.heroLine(t().copy(prayerStreak = 8, walkStreak = 14, stepsYesterday = 9000, stepGoal = 8000)))
        for (n in LivingHome.MILESTONES) assertFalse(LivingHome.heroLine(t().copy(walkStreak = n)).contains("walking in a row"))
        assertEquals("You hit your step goal yesterday.", LivingHome.heroLine(t().copy(stepsYesterday = 9000, stepGoal = 8000)))
        assertEquals("You sleep better after morning walks.", LivingHome.heroLine(t().copy(leverFindingId = "morning_sleep", cycleDay = 2)))
        // A finding without a plain sentence falls through to the next rule.
        assertEquals("Period day 2. Go gently.", LivingHome.heroLine(t().copy(leverFindingId = "pressure_headache", cycleDay = 2)))
    }

    @Test fun cycleAndSeason() {
        assertEquals("Your period is about 2 days away.", LivingHome.heroLine(t().copy(cycleDay = 27, cycleLength = 28)))
        assertEquals("Your period is about 1 day away.", LivingHome.heroLine(t().copy(cycleDay = 28, cycleLength = 28)))
        assertEquals("Period day 3. Go gently.", LivingHome.heroLine(t().copy(cycleDay = 3, periodLength = 5)))
        assertEquals("A lighter day. Recovery counts.", LivingHome.heroLine(t().copy(male = true, mensPhase = MensPhase.REST)))
        assertEquals("Sabbath rest today.", LivingHome.heroLine(t().copy(sabbath = true)))
        assertEquals("A rest day today.", LivingHome.heroLine(t(faith = false).copy(sabbath = true)))
        // Men never get period lines, even with a cycle day set.
        assertFalse(LivingHome.heroLine(t().copy(male = true, cycleDay = 2)).contains("Period"))
    }

    @Test fun progressOtherwise() {
        assertEquals("Start with a short prayer.", LivingHome.heroLine(t(hour = 8)))
        assertEquals("Start with a morning intention.", LivingHome.heroLine(t(hour = 8, faith = false)))
        assertEquals("2 of 4 done · 4,120 steps so far", LivingHome.heroLine(t().copy(doneCount = 2, stepsToday = 4120)))
        // Nothing done yet: a welcoming next step, never "0 of 4".
        assertEquals("Begin today with one short prayer.", LivingHome.heroLine(t(hour = 14)))
        assertEquals("Begin today with one small step.", LivingHome.heroLine(t(hour = 14, faith = false)))
        assertEquals("3,200 steps so far today", LivingHome.heroLine(t(hour = 14).copy(stepsToday = 3200)))
        assertEquals("1 of 4 done today", LivingHome.heroLine(t(hour = 14).copy(doneCount = 1)))
    }

    @Test fun everyHeroLineFitsOneLineAndNonFaithHasNoFaithWords() {
        val ids = listOf("morning_sleep", "active_sleep", "active_mood", "active_energy_next", "workout_energy", "workout_mood", "prayed_mood",
            "prayed_peace", "prayed_rhr", "calm_mood", "calm_rhr", "journal_mood_next", "sleep_mood", "sleep_energy", "sleep_steps",
            "sleep_headache", "water_energy", "food_energy", "food_mood", "bible_mood", "bible_peace", "devotional_mood", "devotional_peace",
            "listen_sleep", "light_mood", "light_energy", "light_sleep", "sounds_sleep", "sounds_energy", "prayerwalk_mood",
            "prayerwalk_peace", "service_mood", "service_peace", "gratitude_mood")
        val faithWords = Regex("(?i)\\b(pray|prayer|god|bible|devotional|sabbath|church|lord)\\b")
        for (faith in listOf(true, false)) for (id in ids) {
            val line = LivingHome.patternLine(id, faith) ?: continue
            assertTrue("$id: $line", line.length <= LivingHome.HERO_MAX)
            if (!faith) assertFalse("$id: $line", faithWords.containsMatchIn(line))
        }
        val samples = listOf(
            t().copy(restingHr = 70, restingHrUsual = 60), t().copy(prayerStreak = 100), t(faith = false).copy(prayerStreak = 100),
            t().copy(walkStreak = 100), t().copy(cycleDay = 26), t().copy(male = true, mensPhase = MensPhase.RESET),
            t().copy(doneCount = 3, stepsToday = 99_999),
        )
        for (s in samples) assertTrue(LivingHome.heroLine(s), LivingHome.heroLine(s).length <= LivingHome.HERO_MAX)
        for (s in samples.map { it.copy(faith = false) }) assertFalse(LivingHome.heroLine(s), faithWords.containsMatchIn(LivingHome.heroLine(s)))
    }

    // ── 2. Feeling order ──

    private val feelings = listOf("Anxious", "Overwhelmed", "Need strength", "Hurting in a relationship", "Just worked out", "Period days")
    private val utc = ZoneId.of("UTC")
    private val noon = java.time.LocalDateTime.of(2026, 12, 4, 12, 0).atZone(utc).toInstant().toEpochMilli()

    @Test fun defaultOrderWhenNothingIsKnown() {
        assertEquals(feelings, LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(hour = 12), emptyList(), noon, utc))
    }

    @Test fun todayLiftsTheFittingFeelings() {
        val heavy = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(heavy = true, hour = 12), emptyList(), noon, utc)
        assertEquals(listOf("Anxious", "Overwhelmed"), heavy.take(2))
        val workout = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(workedOut = true, hour = 12), emptyList(), noon, utc)
        assertEquals("Just worked out", workout.first())
        val period = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(periodNear = true, workedOut = true, hour = 12), emptyList(), noon, utc)
        // A tie (+3 each) keeps the default order.
        assertEquals(listOf("Just worked out", "Period days"), period.take(2))
        val late = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(hour = 22), emptyList(), noon, utc)
        assertEquals("Overwhelmed", late.first())
    }

    @Test fun ownTapsAtThisTimeOfDayCount() {
        val hour = 3_600_000L
        // Six taps on "Need strength" around midday over the last weeks (+3), two in the evening (another window: ignored).
        val taps = (1..6).map { LivingHome.FeelingTap(noon - it * 86_400_000L, "Need strength") } +
            (1..2).map { LivingHome.FeelingTap(noon - it * 86_400_000L + 7 * hour, "Period days") } +
            // Too old to count.
            (1..6).map { LivingHome.FeelingTap(noon - (40 + it) * 86_400_000L, "Anxious") }
        val order = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(hour = 12), taps, noon, utc)
        assertEquals("Need strength", order.first())
        assertEquals("Anxious", order[1])
        // The habit boost is capped at +3, so a heavy check-in (+3, first in order) still leads.
        val heavy = LivingHome.feelingOrder(feelings, LivingHome.FeelingContext(heavy = true, hour = 12), taps + taps, noon, utc)
        assertEquals("Anxious", heavy.first())
    }

    // ── 3. The four steps ──

    private fun steps(i: LivingHome.StepsInput) = LivingHome.steps(i).associateBy { it.kind }
    private val base = LivingHome.StepsInput(today = day, faith = true)

    @Test fun fourRowsInAFixedOrder() {
        assertEquals(LivingHome.StepKind.values().toList(), LivingHome.steps(base).map { it.kind })
        assertEquals(LivingHome.StepKind.values().toList(), LivingHome.steps(base.copy(faith = false, programDay = Triple("p", 3, false))).map { it.kind })
    }

    @Test fun faithRowUsesTheRoutineAndTheStreak() {
        assertEquals("You usually pray around 7:10 AM", steps(base.copy(usualPrayMinute = 7 * 60 + 10)).getValue(LivingHome.StepKind.FAITH).subtitle)
        assertEquals("Prayer logged · 7 days in a row", steps(base.copy(prayedToday = true, prayerStreak = 7)).getValue(LivingHome.StepKind.FAITH).subtitle)
        val practice = steps(base.copy(faith = false, prayedToday = true, prayerStreak = 3)).getValue(LivingHome.StepKind.FAITH)
        assertEquals("Practice", practice.title)
        assertEquals("Practice logged · 3 days in a row", practice.subtitle)
    }

    @Test fun learnRowFollowsTheHabitTheyKeep() {
        val learn = { i: LivingHome.StepsInput -> steps(i).getValue(LivingHome.StepKind.LEARN) }
        assertEquals("Devotional", learn(base).title)                                  // no habit yet
        assertEquals("Devotional", learn(base.copy(devotionalDays = 3, bibleDays = 9)).title)
        val bible = learn(base.copy(bibleDays = 4, bibleLast = "Song of Solomon|2"))
        assertEquals("Bible reading", bible.title)
        assertEquals("Continue Song of Solomon 2", bible.subtitle)
        assertEquals("bible?book=Song%20of%20Solomon&ch=2", bible.route)
        val journal = learn(base.copy(journalDays = 5))
        assertEquals("Journal", journal.title)
        assertEquals("A few lines about today", journal.subtitle)
        assertEquals("Written today · 5 of the last 14 days", learn(base.copy(journalDays = 5, journaledToday = true)).subtitle)
        assertEquals("Journal", learn(base.copy(faith = false, devotionalDays = 9)).title)
    }

    @Test fun moveRowSaysWhyTheGoalIsGentler() {
        val move = { i: LivingHome.StepsInput -> steps(i).getValue(LivingHome.StepKind.MOVE) }
        assertEquals("3,200 to go · a gentler goal after a short night", move(base.copy(steps = 1800, stepTarget = 5000, stepGoal = 8000, shortNight = true)).subtitle)
        assertEquals("3,200 to go · a gentler goal for period days", move(base.copy(steps = 1800, stepTarget = 5000, periodDay = true)).subtitle)
        assertEquals("6,000 to go of 8,000", move(base.copy(steps = 2000)).subtitle)
        assertEquals("Goal met · 3 days in a row", move(base.copy(steps = 9000, walkStreak = 3)).subtitle)
        assertEquals("Goal met · 1,500 more than yesterday", move(base.copy(steps = 9000, stepsYesterday = 7500)).subtitle)
        assertEquals("Sabbath rest: no step goal today", move(base.copy(sabbath = true, stepTarget = 0)).subtitle)
        val workout = move(base.copy(programDay = Triple("strong_start", 3, false)))
        assertEquals("Workout", workout.title)
        assertEquals("Day 3 of your program", workout.subtitle)
        assertEquals("program/strong_start", workout.route)
    }

    @Test fun careRowComparesWithYesterday() {
        val care = { i: LivingHome.StepsInput -> steps(i).getValue(LivingHome.StepKind.CARE) }
        assertEquals("checkin", care(base).route)
        val period = care(base.copy(periodDay = true))
        assertEquals("Log today's flow and how you feel", period.subtitle)
        assertEquals("cycle", period.route)
        assertEquals("checkin", care(base.copy(periodDay = true, male = true)).route)
        val up = care(base.copy(wellnessDone = true, checkIn = check(mood = 4), yesterdayCheckIn = check(mood = 3, date = "2026-12-03")))
        assertEquals("Logged · mood up from yesterday", up.subtitle)
        assertEquals("trends", up.route)
        assertEquals("Logged — see your trends", care(base.copy(wellnessDone = true)).subtitle)
    }

    @Test fun daysInCountsTheLastTwoWeeks() {
        val dates = setOf(day, "2026-12-01", "2026-11-21", "2026-11-20")
        assertEquals(3, LivingHome.daysIn(dates, day))   // 11-20 is 14 days back: outside
    }

    // ── 4. Verse ──

    @Test fun verseNeedFirstMatchWins() {
        assertEquals(LivingHome.Need.COMFORT, LivingHome.verseNeed(true, true, false, true, true, true, true))
        assertEquals(LivingHome.Need.REST, LivingHome.verseNeed(false, false, true, true, false, false, false))
        assertEquals(LivingHome.Need.STRENGTH, LivingHome.verseNeed(false, false, false, true, true, false, false))
        assertEquals(LivingHome.Need.GENTLE, LivingHome.verseNeed(false, false, false, false, true, true, false))
        assertEquals(LivingHome.Need.WORSHIP, LivingHome.verseNeed(false, false, false, false, false, true, true))
        assertEquals(LivingHome.Need.JOY, LivingHome.verseNeed(false, false, false, false, false, false, true))
        assertNull(LivingHome.verseNeed(false, false, false, false, false, false, false))
    }

    @Test fun versesAreTaggedStableAndFindable() {
        for (need in LivingHome.Need.values()) {
            val list = LivingHome.TAGGED_VERSES.getValue(need)
            assertTrue(need.name, list.size >= 8)
            assertEquals(LivingHome.verseFor(need, 20_000L), LivingHome.verseFor(need, 20_000L))
            assertEquals(list[0], LivingHome.verseFor(need, list.size.toLong()))
            list.forEach { assertEquals(it, LivingHome.verseByRef(it.reference)) }
        }
        assertEquals("2 Corinthians 12:9", LivingHome.TAGGED_VERSES.getValue(LivingHome.Need.STRENGTH).first().reference)
        assertNull(LivingHome.reflectionFor(null, 1L))
    }

    // ── 5. This week ──

    @Test fun weekLineShowsOnlyWhatHasData() {
        assertEquals("Your first week is filling in", LivingHome.weekLine(true, emptySet(), emptyMap(), day))
        val week = (0..6).map { shiftDate(day, -it) }
        val before = (7..13).map { shiftDate(day, -it) }
        val steps = week.associateWith { 5000 } + before.associateWith { 4000 } + mapOf("2026-12-01" to 9000)   // Tuesday
        val line = LivingHome.weekLine(true, week.take(6).toSet(), steps, day)
        assertEquals("Prayed 6 of 7 days · 39,000 steps, up 39% · best day Tuesday", line)
        assertEquals("Practice on 6 of 7 days", LivingHome.weekLine(false, week.take(6).toSet(), emptyMap(), day))
    }

    // ── 6. What your days show: the new questions ──

    @Test fun bibleDaysCanBeAPattern() {
        val rows = (59 downTo 0).map { shiftDate(day, -it) }.mapIndexed { i, d ->
            val read = i % 2 == 0
            WholeYou.Row(date = d, steps = 6000, bibleRead = read, mood = if (read) 4 else 3)
        }
        val f = WholeYou.findings(rows, faith = true)
        assertTrue(f.map { it.id }.toString(), f.any { it.id == "bible_mood" && it.lever })
        // Faith-only questions are not asked in non-faith mode.
        assertFalse(WholeYou.findings(rows, faith = false).any { it.id.startsWith("bible") })
        assertEquals("Your mood is better on Bible days.", LivingHome.patternLine("bible_mood", true))
        assertNull(LivingHome.patternLine("bible_mood", false))
    }
}
