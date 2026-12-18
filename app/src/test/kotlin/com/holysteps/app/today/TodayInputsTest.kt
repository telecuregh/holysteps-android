package com.holysteps.app.today

import com.holysteps.app.data.AppState
import com.holysteps.app.data.ContentMode
import com.holysteps.app.data.FREE_WALK
import com.holysteps.app.data.PlanEnds
import com.holysteps.app.data.TodayInputs
import com.holysteps.app.data.TodayPlan
import com.holysteps.app.data.UserGender
import com.holysteps.app.data.UserProfile
import com.holysteps.app.data.WalkRecord
import com.holysteps.app.data.WalkVenue
import com.holysteps.app.data.WebStore
import com.holysteps.app.data.todayInput
import com.holysteps.app.ui.screens.TodayCardRoutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.util.TimeZone

/** Where the card's inputs come from on the phone, and where its steps open. */
class TodayInputsTest {
    private val utc = TimeZone.getTimeZone("UTC")
    private fun ms(date: String, hour: Int = 12) = LocalDate.parse(date).toEpochDay() * 86_400_000L + hour * 3_600_000L
    private fun walk(id: String, date: String, minutes: Int, hour: Int = 12) = WalkRecord(
        id = id, startMs = ms(date, hour), endMs = ms(date, hour) + minutes * 60_000L, venue = WalkVenue.OUTDOOR, planId = FREE_WALK.id,
        activeSec = minutes * 60, stillSec = 0, distanceM = minutes * 80, steps = minutes * 100, bandSec = emptyList(), avgKmh = 4.8,
        adherence = null, warmUpDone = null, coolDownDone = null, kcal = 0, hasRoute = false, aiCheck = "")

    @Test fun walkingMinutesComeFromFinishedWalks_bySevenDaysBeforeToday() {
        val days = TodayInputs.last7("2026-12-18")
        assertEquals(listOf("2026-12-11", "2026-12-12", "2026-12-13", "2026-12-14", "2026-12-15", "2026-12-16", "2026-12-17"), days)
        val records = listOf(walk("a", "2026-12-11", 20), walk("b", "2026-12-13", 10), walk("c", "2026-12-13", 20, hour = 18), walk("d", "2026-12-17", 20),
            walk("today", "2026-12-18", 50), walk("old", "2026-12-01", 90))
        assertEquals(listOf(20.0, 0.0, 30.0, 0.0, 0.0, 0.0, 20.0), TodayInputs.walkMinutes(records, days, utc))
        assertEquals(listOf(50.0), TodayInputs.walkMinutes(records, listOf("2026-12-18"), utc))
        assertEquals(List(7) { 0.0 }, TodayInputs.walkMinutes(emptyList(), days, utc))
    }

    @Test fun freeWeekEnded() {
        val start = 1_000_000L; val week = WebStore.TRIAL_DAYS * WebStore.DAY_MS
        assertFalse("never had one", TodayInputs.freeWeekEnded(0L, running = false, now = start + week * 5))
        assertFalse("still running", TodayInputs.freeWeekEnded(start, running = true, now = start + 1))
        assertFalse(TodayInputs.freeWeekEnded(start, running = false, now = start + week - 1))
        assertTrue(TodayInputs.freeWeekEnded(start, running = false, now = start + week))
    }

    @Test fun readingInProgress() {
        assertNull("nothing started", TodayInputs.reading(1, false, "women_strength_30", 1, false, 30))
        assertEquals(TodayPlan.Reading("plan", "bible_365", 12), TodayInputs.reading(12, false, "p", 1, false, 30))
        assertEquals("read today: still today's day", TodayPlan.Reading("plan", "bible_365", 11), TodayInputs.reading(12, true, "p", 1, false, 30))
        assertEquals(TodayPlan.Reading("devotional", "women_strength_30", 4), TodayInputs.reading(1, false, "women_strength_30", 4, false, 30))
        assertEquals(TodayPlan.Reading("devotional", "women_strength_30", 3), TodayInputs.reading(1, false, "women_strength_30", 4, true, 30))
        assertNull("a finished devotional is not in progress", TodayInputs.reading(1, false, "women_strength_30", 31, false, 30))
    }

    @Test fun cyclePhaseComesOnlyFromLoggedDates() {
        assertEquals("menstrual", TodayInputs.loggedPhase("2026-12-16", 5, 28, "2026-12-18"))
        assertEquals("follicular", TodayInputs.loggedPhase("2026-12-10", 5, 28, "2026-12-18"))
        assertEquals("luteal", TodayInputs.loggedPhase("2026-11-25", 5, 28, "2026-12-18"))
        assertNull("no date logged", TodayInputs.loggedPhase("", 5, 28, "2026-12-18"))
        assertNull("past her usual length: not guessed", TodayInputs.loggedPhase("2026-10-01", 5, 28, "2026-12-18"))
        assertNull("a date in the future", TodayInputs.loggedPhase("2026-12-25", 5, 28, "2026-12-18"))
        // The card's inputs never read a body sensor, and never the forecast (which may use a temperature shift).
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        for (name in listOf("data/TodayInputs.kt", "data/TodayPlan.kt", "ui/screens/TodayPlanCard.kt", "data/TodayStore.kt")) {
            val code = File(main, "kotlin/com/holysteps/app/$name").readLines().filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") || it.trim().startsWith("/**") }.joinToString("\n")
            for (banned in listOf("restingHr", "hrv", "Hrv", "spo2", "TempLog", "TemperatureReader", "cyclePrediction", "CycleForecast", "ovulationDate", "breath", "Readiness", "readiness(", "HealthConnectReader", "requestPermission", "Manifest.permission"))
                assertFalse("$name reads $banned", code.contains(banned))
        }
    }

    @Test fun teenPhaseFromHerOwnLog() {
        val today = LocalDate.parse("2026-12-18")
        assertNull(TodayInputs.teenPhase(emptyList(), notYet = true, hormonal = false, today = today))
        assertEquals("menstrual", TodayInputs.teenPhase(listOf(today.minusDays(2)), false, false, today))
        assertNull("past the usual length", TodayInputs.teenPhase(listOf(today.minusDays(60)), false, false, today))
    }

    @Test fun inputsFromTheAppState() {
        val now = 2_000_000_000_000L
        val free = AppState().todayInput(today = "2026-12-18", now = now, teen = false, kids = false)
        assertEquals(352, free.dayOfYear); assertEquals("faith", free.mode); assertTrue(free.access.isEmpty())
        assertFalse(free.freeWeek); assertFalse(free.freeWeekEnded); assertNull(free.cyclePhase); assertNull(free.sleepHours)
        assertEquals(List(7) { 0.0 }, free.walkMinutesLast7)

        val wellness = AppState(user = UserProfile(contentMode = ContentMode.WELLNESS), bibleReadingDay = 9).todayInput(today = "2026-12-18", now = now, teen = false, kids = false)
        assertEquals("wellness", wellness.mode); assertNull("no reading in Wellness mode", wellness.readingInProgress)

        // A running free week opens all four; once over, it has ended.
        val week = WebStore.TRIAL_DAYS * WebStore.DAY_MS
        val end = now + 3 * WebStore.DAY_MS
        val running = AppState(user = UserProfile(trialUsedAt = end - week, planEnds = PlanEnds(end, end, end, end))).todayInput(today = "2026-12-18", now = now, teen = false, kids = false)
        assertTrue(running.freeWeek); assertFalse(running.freeWeekEnded); assertEquals(TodayPlan.ALL_PLANS, running.access)
        val over = AppState(user = UserProfile(trialUsedAt = end - week, planEnds = PlanEnds(end, end, end, end))).todayInput(today = "2026-12-18", now = end + 1, teen = false, kids = false)
        assertFalse(over.freeWeek); assertTrue(over.freeWeekEnded); assertTrue(over.access.isEmpty())
        assertEquals(TodayPlan.Upsell("fitness", "walk-adapts"), TodayPlan.buildToday(over)!!.upsell)
        assertNull(TodayPlan.buildToday(over.copy(teen = true))!!.upsell)

        // A woman who uses Cycle with a period logged: the phase from her dates.
        val her = AppState(user = UserProfile(gender = UserGender.FEMALE, lastPeriodStart = "2026-12-17"))
        assertEquals("menstrual", her.todayInput(today = "2026-12-18", now = now, teen = false, kids = false).cyclePhase)
        assertNull("a man has no cycle phase", AppState(user = UserProfile(gender = UserGender.MALE, lastPeriodStart = "2026-12-17")).todayInput(today = "2026-12-18", now = now, teen = false, kids = false).cyclePhase)

        // Teen Mode: cycle and sleep tips wait for the health-guide sign-off; Kids Profile: no card.
        val teenWaiting = her.todayInput(today = "2026-12-18", now = now, teen = true, kids = false, teenPhase = "luteal", teenGuides = false)
        assertNull(teenWaiting.cyclePhase); assertNull(teenWaiting.sleepHours)
        assertEquals("luteal", her.todayInput(today = "2026-12-18", now = now, teen = true, kids = false, teenPhase = "luteal", teenGuides = true).cyclePhase)
        assertNull(TodayPlan.buildToday(AppState().todayInput(today = "2026-12-18", now = now, teen = false, kids = true)))
    }

    @Test fun stepsOpenScreensTheAppAlreadyHas() {
        assertEquals("bible?book=John&ch=3", TodayCardRoutes.verse("John 3:16"))
        assertEquals("bible?book=Psalms&ch=23", TodayCardRoutes.verse("Psalm 23:1"))
        assertEquals("bible?book=1%20Corinthians&ch=13", TodayCardRoutes.verse("1 Corinthians 13:4"))
        assertEquals("faith", TodayCardRoutes.verse("not a reference"))
        assertEquals("devotional", TodayCardRoutes.reading(TodayPlan.Reading("devotional", "women_strength_30", 3)))
        assertEquals("bible?book=Genesis&ch=1", TodayCardRoutes.reading(TodayPlan.Reading("plan", "bible_365", 1)))
        assertEquals("day 366 starts again", "bible?book=Genesis&ch=1", TodayCardRoutes.reading(TodayPlan.Reading("plan", "bible_365", 366)))
        assertEquals("walk_live?mins=20&pace=easy", TodayCardRoutes.walk(20, "easy"))
        assertEquals("cycle", TodayCardRoutes.care("cycle", teen = false)); assertEquals("teen_cycle", TodayCardRoutes.care("cycle", teen = true))
        assertEquals("sleep", TodayCardRoutes.care("sleep", teen = false)); assertNull(TodayCardRoutes.care("general", teen = false))
        assertEquals("audio", TodayCardRoutes.audio(faith = false, wordRoute = null))
        // Teen Mode may open every one of them.
        for (r in listOf("bible?book=John&ch=3", "devotional", "walk_live?mins=20&pace=easy", "teen_cycle", "sleep", "audio", "faith"))
            assertFalse(r, com.holysteps.app.data.TeenProfile.blocks(r))
        // The walk target is a route argument of the existing start-a-walk screen.
        val main = File("src/main").takeIf { it.isDirectory } ?: File("app/src/main")
        val nav = File(main, "kotlin/com/holysteps/app/navigation/Navigation.kt").readText()
        assertTrue(nav.contains("&mins={mins}&pace={pace}") && nav.contains("targetMinutes = "))
    }
}
