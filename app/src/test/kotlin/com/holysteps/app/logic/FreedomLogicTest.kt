package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class FreedomLogicTest {
    private val now = 1_800_000_000_000L
    private val day = DAY_MS

    private fun struggle(kind: FreedomKind = FreedomKind.GAMBLING, createdDaysAgo: Long, freeDays: Long) =
        FreedomStruggle("s1", kind, createdMs = now - createdDaysAgo * day, streakStartMs = now - freeDays * day)

    @Test fun aSlipRestartsTheCounterButKeepsTotalsAndBest() {
        val s = struggle(createdDaysAgo = 20, freeDays = 20)
        assertEquals(20, s.currentDays(now))
        val slipped = s.slipped(now - 5 * day)
        assertEquals(5, slipped.currentDays(now))
        assertEquals(20, slipped.totalCleanDays(now))
        assertEquals(15, slipped.bestDays(now))
        assertEquals(1, slipped.pastRuns.size)
    }

    @Test fun aSlipCanNeverStartBeforeTheRunItEnds() {
        val s = struggle(createdDaysAgo = 3, freeDays = 3)
        val slipped = s.slipped(now - 10 * day)
        assertEquals(s.streakStartMs, slipped.streakStartMs)
        assertEquals(0L, slipped.pastRuns.single().let { it.endMs - it.startMs })
    }

    @Test fun backdatedStartsDontEarnMilestonesReachedBeforeSetup() {
        val s = struggle(createdDaysAgo = 0, freeDays = 40)
        assertTrue(s.dueMilestones(now).isEmpty())
        assertEquals(listOf(60), s.dueMilestones(now + 20 * day))
    }

    @Test fun milestonesAreCelebratedOnceEvenAfterASlip() {
        val s = struggle(createdDaysAgo = 7, freeDays = 7)
        assertEquals(listOf(1, 3, 7), s.dueMilestones(now))
        val awarded = s.copy(milestonesAwarded = setOf(1, 3, 7))
        assertTrue(awarded.dueMilestones(now).isEmpty())
        val again = awarded.slipped(now).let { it.dueMilestones(now + 8 * day) }
        assertTrue(again.isEmpty())
        assertEquals(listOf(14), awarded.slipped(now).dueMilestones(now + 14 * day))
    }

    @Test fun milestoneWordsAndPoints() {
        assertEquals("1 week", milestoneLabel(7))
        assertEquals("6 months", milestoneLabel(180))
        assertEquals("2 years", milestoneLabel(730))
        assertEquals(14, nextMilestone(7))
        assertEquals(25, milestonePoints(7))
        assertTrue(FREEDOM_MILESTONES.all { milestonePoints(it) > 0 })
    }

    @Test fun theCounterUsesHoursAndMinutesOnTheFirstDay() {
        assertEquals("5" to "hours free", freedomCounterLabel(5 * 3_600_000L))
        assertEquals("1" to "hour free", freedomCounterLabel(3_600_000L))
        assertEquals("12" to "minutes free", freedomCounterLabel(12 * 60_000L))
        assertEquals("1" to "day free", freedomCounterLabel(day))
        assertEquals("12" to "days free", freedomCounterLabel(12 * day + 5))
    }

    @Test fun displayNamePrefersThePrivateNickname() {
        val s = struggle(kind = FreedomKind.PORN, createdDaysAgo = 1, freeDays = 1)
        assertEquals("pornography", s.displayName())
        assertEquals("Goliath", s.copy(nickname = "  Goliath ").displayName())
        assertEquals("overeating", s.copy(kind = FreedomKind.OTHER, customName = "overeating").displayName())
        assertEquals("what holds you", s.copy(kind = FreedomKind.PRIVATE).displayName())
    }

    @Test fun checkInsReplaceTheSameDayAndUrgesAreKept() {
        var fs = FreedomState(struggles = listOf(struggle(createdDaysAgo = 2, freeDays = 2)))
        fs = fs.withCheckIn(FreedomCheckIn("2026-11-10", "s1", DayStatus.FREE))
        fs = fs.withCheckIn(FreedomCheckIn("2026-11-10", "s1", DayStatus.SLIPPED))
        assertEquals(1, fs.checkIns.size)
        assertEquals(DayStatus.SLIPPED, fs.checkInFor("s1", "2026-11-10")?.status)
        assertNull(fs.checkInFor("s1", "2026-11-09"))
    }

    private fun at(hour: Int, dayOffset: Int): Long = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = 0; set(2026, Calendar.NOVEMBER, 6 + dayOffset, hour, 15)
    }.timeInMillis

    @Test fun insightsOnlyAppearWithEnoughData() {
        val utc = TimeZone.getTimeZone("UTC")
        val two = listOf(
            UrgeLog(at(23, 0), "s1", 4, setOf(UrgeTrigger.TIRED), UrgeOutcome.RODE_IT_OUT),
            UrgeLog(at(22, 1), "s1", 3, setOf(UrgeTrigger.TIRED), UrgeOutcome.RODE_IT_OUT)
        )
        assertNull(freedomInsights(two, "s1", utc))
        val logs = two + listOf(
            UrgeLog(at(1, 2), "s1", 5, setOf(UrgeTrigger.TIRED, UrgeTrigger.LONELY), UrgeOutcome.SLIPPED),
            UrgeLog(at(10, 3), "s1", 2, setOf(UrgeTrigger.LONELY), UrgeOutcome.REACHED_OUT),
            UrgeLog(at(23, 3), "other", 2, setOf(UrgeTrigger.BORED), UrgeOutcome.RODE_IT_OUT)
        )
        val i = freedomInsights(logs, "s1", utc)
        assertNotNull(i)
        i!!
        assertEquals(4, i.urgeCount)
        assertEquals(3, i.rodeOut)
        assertEquals("Late at night (9 p.m.–5 a.m.)", i.hardestTime)
        assertEquals(listOf(UrgeTrigger.TIRED, UrgeTrigger.LONELY), i.topTriggers)
        assertNull(i.hardestDay)
    }

    @Test fun everythingSurvivesTheStorageFormat() {
        val s = FreedomStruggle(
            "abc", FreedomKind.OTHER, customName = "overspending", nickname = "the habit", why = "For my kids",
            createdMs = now - 30 * day, streakStartMs = now - 4 * day,
            pastRuns = listOf(FreedomRun(now - 30 * day, now - 4 * day)), milestonesAwarded = setOf(1, 3, 7, 14), focusTip = "Tell one person you trust."
        )
        val fs = FreedomState(
            struggles = listOf(s, s.copy(id = "def", kind = FreedomKind.SMOKING, customName = "", nickname = "")),
            activeId = "def",
            checkIns = listOf(FreedomCheckIn("2026-11-09", "abc", DayStatus.HELD), FreedomCheckIn("2026-11-10", "def", DayStatus.FREE)),
            urges = listOf(UrgeLog(now, "abc", 4, setOf(UrgeTrigger.STRESSED, UrgeTrigger.BORED), UrgeOutcome.REACHED_OUT)),
            trusted = TrustedPerson("Pastor Mike", "+1 555 010 0199"),
            lockEnabled = true, showOnHome = true, reminderHour = 22, inviteDismissed = true
        )
        assertEquals(fs, parseFreedomState(fs.toJson()))
        assertEquals(FreedomState(), parseFreedomState(FreedomState().toJson()))
    }

    @Test fun unknownValuesFromAFutureVersionAreSkippedNotFatal() {
        val json = """{"struggles":[{"id":"x","kind":"SOMETHING_NEW","start":1},{"id":"y","kind":"GAMING","created":5,"start":5}],
            "checkIns":[["2026-11-10","y","MAYBE"]],"urges":[{"at":1,"s":"y","i":9,"o":"RODE_IT_OUT","t":["TIRED","NEW_ONE"]}],"reminderHour":99}"""
        val fs = parseFreedomState(json)
        assertEquals(listOf("y"), fs.struggles.map { it.id })
        assertTrue(fs.checkIns.isEmpty())
        assertEquals(5, fs.urges.single().intensity)
        assertEquals(setOf(UrgeTrigger.TIRED), fs.urges.single().triggers)
        assertEquals(-1, fs.reminderHour)
    }

    @Test fun everyStruggleGetsScriptureStepsAndACrisisLine() {
        FreedomKind.values().forEach { k ->
            val p = freedomProfile(k)
            assertTrue("$k verses", p.verses.isNotEmpty())
            assertTrue("$k tips", p.tips.size >= 4)
            assertTrue("$k crisis line", HELP_CRISIS in p.helplines)
        }
        assertNotNull(freedomProfile(FreedomKind.ALCOHOL).safetyNote)
        // HolySteps is used worldwide, so a safety note points at the reader's own emergency number and never a
        // single country's hotline. This replaces an older assertion that required the US number "911" in this
        // string: that number has since been removed from the app, and NoHotlineNumbersTest now fails the build if
        // any hotline or emergency number reappears in a script or string. The two tests would contradict.
        assertTrue(freedomProfile(FreedomKind.DRUGS).safetyNote!!.contains("local emergency number"))
        // Every struggle carries a recovery group as well as the crisis line.
        FreedomKind.values().forEach { k ->
            assertTrue("$k recovery group", freedomProfile(k).helplines.size >= 2)
        }
        // The crisis line is a directory of lines by country, not a number to call.
        assertEquals(CrisisLine.DIRECTORY, HELP_CRISIS.web)
        assertTrue("crisis line is flagged as emergency", HELP_CRISIS.emergency)
    }

    // ── 30-Day Plan Tests ─────────────────────────────────────────────────────

    @Test fun freedomPlansHaveCorrectStructure() {
        // All four plans exist
        assertEquals(4, FREEDOM_PLANS.size)
        listOf("pure_in_heart", "content", "sober_mind", "free_indeed").forEach { id ->
            val plan = FREEDOM_PLANS[id]
            assertNotNull("plan $id missing", plan)
            assertEquals("plan $id day count", 30, plan!!.days.size)
            plan.days.forEach { d ->
                assertTrue("title blank in $id", d.title.isNotBlank())
                assertTrue("ref blank in $id", d.reference.isNotBlank())
                assertTrue("verse blank in $id", d.verse.isNotBlank())
                assertFalse("verse still JSON in $id", d.verse.startsWith("{"))
                assertTrue("reflection blank in $id", d.reflection.isNotBlank())
                assertTrue("prayer blank in $id", d.prayer.isNotBlank())
                assertTrue("step blank in $id", d.step.isNotBlank())
            }
        }
    }

    @Test fun planIdForMapsKindsCorrectly() {
        assertEquals("pure_in_heart", planIdFor(FreedomKind.PORN))
        assertEquals("content",       planIdFor(FreedomKind.GAMBLING))
        assertEquals("sober_mind",    planIdFor(FreedomKind.ALCOHOL))
        assertEquals("sober_mind",    planIdFor(FreedomKind.DRUGS))
        assertEquals("free_indeed",   planIdFor(FreedomKind.SMOKING))
        assertEquals("free_indeed",   planIdFor(FreedomKind.OTHER))
    }

    @Test fun planProgressStoresAndRoundTrips() {
        val s = FreedomStruggle("p1", FreedomKind.GAMBLING, createdMs = now, streakStartMs = now,
            planDay = 7, planLastRead = "2026-11-10")
        // Roundtrip via FreedomState JSON
        val state = FreedomState(struggles = listOf(s), activeId = "p1")
        val json = state.toJson()
        val restored = parseFreedomState(json)
        val r = restored.struggles.first()
        assertEquals(7, r.planDay)
        assertEquals("2026-11-10", r.planLastRead)
    }

    @Test fun planProgressDefaultsToZero() {
        val s = FreedomStruggle("p2", FreedomKind.PORN, createdMs = now, streakStartMs = now)
        assertEquals(0, s.planDay)
        assertEquals("", s.planLastRead)
    }

    @Test fun urgeSessionsBreatheAndNeverNameTheStruggleInPublicPlaces() {
        assertEquals(UrgeFamily.values().size, FREEDOM_URGE_JOURNEYS.size)
        FREEDOM_URGE_JOURNEYS.forEach { j ->
            assertTrue(isFreedomJourney(j.id))
            assertEquals("A quiet moment", j.title) // shown in the playback notification
            assertTrue(j.segments.any { it is ScriptSegment.Breathe })
            assertTrue(j.estimatedSeconds in 120..300)
        }
        FreedomKind.values().forEach { k -> assertTrue(isFreedomJourney(urgeJourneyFor(k).id)) }
        assertEquals("freedom_urge_general", urgeJourneyFor(null).id)
        val words = listOf("porn", "gambl", "bet", "alcohol", "drink", "drug", "smok", "vap", "gam")
        words.forEach { w -> assertFalse(w, TRUSTED_TEXT.lowercase().contains(w)) }
        assertFalse(isFreedomJourney("anxiety_anchor"))
    }
}
