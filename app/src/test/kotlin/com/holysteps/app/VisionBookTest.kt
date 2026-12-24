package com.holysteps.app

import com.holysteps.app.data.*
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class VisionBookTest {
    @Test fun progressAndYearRollover() {
        val g = VisionGoal(2026, title="My plan", milestones=listOf("Start","Finish"),
            checked=setOf("Start","removed"), photo="abc", memory="Story")
        assertEquals(1,g.progress(999))
        val next = g.nextYear()
        assertEquals(2027,next.year)
        assertEquals(listOf("Finish"),next.milestones)
        assertEquals(g.id,next.origin)
        assertEquals("",next.memory)
        assertEquals(0,next.progress(500))
        val b = VisionBook(listOf(g,next),mapOf(2026 to "Thankful"))
        assertEquals(b,VisionBook.decode(b.encode()))
        assertEquals(2,b.put(g.copy(title="Updated")).goals.size)
    }

    @Test fun activityNeverCountsAnotherYearTomorrowOrTodayTwice() {
        val state = AppState(todaySteps=600, stepHistory=mapOf("2025-12-31" to 500,"2026-01-01" to 200,
            "2026-01-02" to 400, "2026-01-03" to 100),
            programDates=setOf("2026-01-02"))
        val counts = VisionBook.counts(state,2026,"2026-01-02")
        assertEquals(800,counts["Steps"])
        assertFalse("Bible reading days" in counts)
        assertEquals(1,counts["Workout days"])
        assertFalse("Prayer days" in counts)
        assertEquals(0,VisionBook.counts(state,2027,"2026-01-02")["Steps"])
    }

    @Test fun adaptiveRoadmapAndLegacyGoals() {
        val day = java.time.LocalDate.of(2028,2,20)
        val initial = VisionRoute("pages",2,10)
        assertEquals(10,initial.days(2028,day))
        assertEquals(70,initial.pace(110,2028,day,7))
        assertEquals(11,initial.milestone(110))
        val logged = initial.copy(entries=mapOf(day.toString() to 50))
        assertEquals(50,logged.lastWeek(day))
        assertEquals(0,logged.lastWeek(day.plusDays(7)))
        assertEquals(35,logged.pace(110,2028,day,7))
        assertEquals(50,logged.pace(110,2028,day,30))
        assertEquals(0,logged.days(2028,day.plusDays(10)))
        val goal = VisionGoal(2028,metric="Roadmap",target=110,route=logged)
        assertEquals(60,goal.nextYear().progress(0))
        assertTrue(goal.nextYear().route!!.entries.isEmpty())
        assertEquals(goal, VisionGoal.from(goal.json()))
        val old = VisionGoal(2027,category="Faith",metric="Prayer days",title="Old goal")
        assertEquals(old.copy(category="Personal",metric="Manual"),VisionGoal.from(old.json()))
    }

    @Test fun guidedActions() {
        val g=VisionGoal(2027,title="Buy my first home",pending=true)
        val actions=g.suggestedActions
        assertEquals(4,actions.size)
        assertTrue(actions.first().contains("home"))
        val started=g.toggleAction(actions.first())
        assertFalse(started.pending)
        assertEquals(0,started.progress(0))
        val revised=started.editAction(actions.first(),"Compare neighborhoods").editAction(null,"Check bus routes")
        assertEquals(revised,VisionGoal.from(revised.json()))
        assertEquals(revised,revised.editAction(null,"Check bus routes"))
        assertTrue("Compare neighborhoods" in revised.guideChecks)
        assertTrue(revised.editAction("Compare neighborhoods","").guideChecks.isEmpty())
        val complete=actions.fold(g){goal,item->goal.toggleAction(item)}
        assertEquals(4,complete.guideChecks.size)
        assertFalse(complete.finished)
        assertEquals(4,complete.nextYear().guideChecks.size)
        val hidden=actions.fold(g){goal,item->goal.editAction(item,"")}
        assertTrue(VisionGoal.from(hidden.json()).suggestedActions.isEmpty())
        assertTrue(g.copy(title="Learn Spanish").suggestedActions.any { it.contains("phrases") })
    }

    @Test fun goalIdeas() {
        val goal=VisionGoal(2027,title="Buy my first home")
        assertTrue(goal.ideas(false,"2027-01-01").first().contains("neighborhoods"))
        assertTrue(goal.copy(title="Study Spanish").ideas(false,"2027-01-01").first().contains("phrase"))
        assertTrue(goal.copy(title="My goal",category="Career").ideas(false,"2027-01-01").first().contains("job"))
        assertTrue(goal.ideas(true,"2027-01-01").first().contains("lesson"))
        assertTrue(goal.copy(due="2027-01-01").ideas(false,"2027-01-02").last().contains("date has passed"))
    }

    @Test fun titleOnlyBoard() {
        val goal=VisionGoal(2027,title="Travel",pending=true)
        assertTrue(goal.milestones.isEmpty())
        assertNull(goal.route)
        assertEquals(0,goal.progress(0))
        val dated=goal.copy(due="2027-12-14",memory="A note")
        val achieved=dated.marked(true,"2027-11-12")
        assertFalse(achieved.pending)
        assertEquals(achieved.total,achieved.progress(0))
        assertEquals(achieved,VisionGoal.from(achieved.json()))
        assertEquals("",achieved.marked(false,"2027-11-13").achievedOn)
        assertEquals("",achieved.nextYear().due)
        assertEquals("",achieved.nextYear().achievedOn)
        val old=goal.json().apply { remove("pending");remove("due");remove("achievedOn") }
        assertEquals(goal.copy(pending=false),VisionGoal.from(old))
    }

    @Test fun privateBoardDoesNotTravelWithWebLink() {
        val source = JSONObject().put("shared",JSONObject().put(VisionBook.FILE,"private"))
        assertFalse(LinkPayload.forComputer(source).getJSONObject("shared").has(VisionBook.FILE))
        assertTrue(source.getJSONObject("shared").has(VisionBook.FILE))
        assertTrue(VisionBook.FILE in Backup.SHARED_FILES)
    }
}
