package com.holysteps.app.logic

import com.holysteps.app.data.CoachPacedSet
import com.holysteps.app.data.CoachPacedSet.Call
import com.holysteps.app.data.CoachPacedSet.Check
import com.holysteps.app.data.CoachPacedSet.Reading
import com.holysteps.app.data.FormCoachMode
import com.holysteps.app.data.FormExercise
import com.holysteps.app.data.TrainingCues
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Form Coach's coach-paced reps (data/CoachPacedReps.kt), the patent design-around P1 for Kaia/Sword US 11,282,298
 * and 11,328,534: the coach calls every rep on its own tempo, and the camera only checks the position at each hold.
 * These fail if a rep is ever detected or counted from the body's motion again, or automatic counting comes back.
 */
class CoachPacedRepsTest {
    private val inPosition = Reading(bodyInView = true, angle = 95)     // squat: at or below 110 is in position
    private val shallow = Reading(bodyInView = true, angle = 140)
    private val standing = Reading(bodyInView = true, angle = 170)
    private val nobody = Reading(bodyInView = false, angle = null)

    /** Runs the set from 0 ms to [untilMs] in 100 ms ticks, feeding [reading] (by time) every tick, and collects the calls with their times. */
    private fun run(set: CoachPacedSet, untilMs: Long, startAt: Long = 0, reading: (Long) -> Reading?): List<Pair<Long, Call>> {
        val out = ArrayList<Pair<Long, Call>>()
        var t = startAt
        while (t <= untilMs) {
            reading(t)?.let { set.onReading(it, t) }
            set.tick(t).forEach { out += t to it }
            t += 100
        }
        return out
    }

    @Test fun automaticCameraCountingIsOffAndUnreachable() {
        assertFalse("pending attorney review", FormCoachMode.AUTO_COUNT_ENABLED)
        val analyzer = src("com/holysteps/app/vision/FormCoachAnalyzer.kt")
        assertTrue(analyzer.contains("if (FormCoachMode.AUTO_COUNT_ENABLED) countAutomatically(pose) else readPosition(pose)"))
        // The position reader never counts: every frame it sends carries 0 reps.
        val reader = analyzer.substringAfter("private fun readPosition(").substringBefore("private fun countAutomatically(")
        assertFalse(reader.contains("reps +="))
        assertFalse(reader.contains("MIN_REP_MS"))
        assertTrue(Regex("""FormCoachFrame\((?!0, 0)""").findAll(reader).none())
        // The screen counts only the coach's calls, never the analyzer's frame.reps, and offers no automatic mode.
        val screen = src("com/holysteps/app/ui/screens/FormCoachScreen.kt")
        assertFalse(screen.contains("frame.reps"))
        assertFalse(screen.contains("FormVoice("))
        assertTrue(screen.contains("reps = p.calledReps"))
        // No text says the camera counts reps any more.
        for (path in listOf("com/holysteps/app/ui/screens/FormCoachScreen.kt", "com/holysteps/app/data/TrainingCues.kt")) {
            val code = src(path).lines().filterNot { it.trim().startsWith("*") || it.trim().startsWith("//") }.joinToString("\n")
            assertFalse(path, Regex("(?i)camera (counts|to count)").containsMatchIn(code))
        }
    }

    @Test fun theCoachCallsEveryRepOnItsOwnTempo() {
        val set = CoachPacedSet(FormExercise.SQUAT, CoachPacedSet.Tempo.STEADY, targetReps = 3)
        set.start(0)
        val calls = run(set, 20_000) { inPosition }
        val tempo = CoachPacedSet.Tempo.STEADY
        val ready = CoachPacedSet.GET_READY_SECONDS * 1_000L
        assertEquals(listOf(0L to Call.GetReady(3), 1_000L to Call.GetReady(2), 2_000L to Call.GetReady(1)), calls.take(3))
        for (rep in 1..3) {
            val down = ready + (rep - 1) * tempo.repMs
            assertTrue("down $rep", (down to Call.Down(rep)) in calls)
            assertTrue("hold $rep", (down + tempo.downMs to Call.Hold(rep)) in calls)
            assertTrue("rep $rep", (down + tempo.downMs + tempo.holdMs to Call.Rep(rep, Check.PASS)) in calls)
        }
        assertEquals(Call.SetDone, calls.last().second)
        assertEquals(3, set.calledReps); assertEquals(3, set.passes)
        assertEquals(CoachPacedSet.Phase.DONE, set.phase)
        // Done means done: the coach says nothing more until "Keep going".
        assertTrue(set.tick(60_000).isEmpty())
        set.keepGoing(60_000)
        assertTrue(run(set, 70_000, startAt = 60_000) { inPosition }.any { it.second == Call.Rep(4, Check.PASS) })
    }

    @Test fun movementNeverStartsEndsOrCountsARep() {
        // One person bobs up and down three times a second (what an automatic counter would count as reps), another
        // stands still in the target position. The coach calls exactly the same reps at exactly the same times.
        fun calls(reading: (Long) -> Reading) = CoachPacedSet(FormExercise.SQUAT, targetReps = null).let { s ->
            s.start(0); run(s, 15_000, reading = reading).filter { it.second !is Call.GetReady } to s
        }
        val (bobbing, bobSet) = calls { t -> if ((t / 150) % 2 == 0L) standing else inPosition }
        val (still, stillSet) = calls { inPosition }
        assertEquals(still.map { it.first to it.second::class }, bobbing.map { it.first to it.second::class })
        assertEquals(stillSet.calledReps, bobSet.calledReps)
        // 3 s countdown, then a rep called every 4.5 s (at 6, 10.5 and 15 s), whatever the body did (about 40 "dips").
        assertEquals(3, stillSet.calledReps)
        // Nothing at all in the picture between holds doesn't stop or change the calls either.
        val (gaps, _) = calls { t -> val inRep = (t - 3_000).mod(4_500L); if (inRep in 2_000L..2_999L) inPosition else nobody }
        assertEquals(still, gaps)
    }

    @Test fun theCameraOnlyAnswersAtTheHold() {
        val set = CoachPacedSet(FormExercise.SQUAT, targetReps = 3)
        set.start(0)
        val tempo = set.tempo
        val holdStart = 3_000 + tempo.downMs
        // Rep 1: deep before the hold, shallow during it -> try again. Rep 2: in position during the hold -> pass.
        // Rep 3: nobody during the hold -> not seen.
        val calls = run(set, 20_000) { t ->
            val inRep = (t - 3_000).mod(tempo.repMs); val rep = (t - 3_000) / tempo.repMs + 1
            val holding = t >= 3_000 && inRep >= tempo.downMs && inRep < tempo.downMs + tempo.holdMs
            when {
                !holding -> inPosition
                rep == 1L -> shallow
                rep == 2L -> inPosition
                else -> nobody
            }
        }
        assertEquals(listOf(Check.TRY_AGAIN, Check.PASS, Check.NOT_SEEN), set.results)
        assertTrue((holdStart + tempo.holdMs to Call.Rep(1, Check.TRY_AGAIN)) in calls)
        assertEquals(3, set.calledReps); assertEquals(1, set.passes)
    }

    @Test fun twoHoldsWithNobodyPauseTheCoachUntilResume() {
        val set = CoachPacedSet(FormExercise.PUSHUP, targetReps = null)
        set.start(0)
        val calls = run(set, 30_000) { nobody }
        assertEquals(listOf(Check.NOT_SEEN, Check.NOT_SEEN), set.results)
        assertEquals(Call.Paused(lost = true), calls.last().second)
        assertEquals(CoachPacedSet.Phase.PAUSED, set.phase)
        // Paused time doesn't run the clock.
        assertTrue(set.tick(90_000).isEmpty())
        set.resume(90_000)
        val after = run(set, 100_000, startAt = 90_000) { Reading(true, 80) }
        assertEquals(90_000L to Call.GetReady(3), after.first())
        assertTrue(after.any { it.second == Call.Down(3) })
        assertTrue(after.any { it.second == Call.Rep(3, Check.PASS) })
    }

    @Test fun pausingMidRepCallsThatRepAgainAfterResume() {
        val set = CoachPacedSet(FormExercise.SQUAT, targetReps = null)
        set.start(0)
        run(set, 4_000) { inPosition }          // countdown, then "Down." for rep 1 at 3 s
        set.pause(4_000)
        assertEquals(0, set.calledReps)
        set.resume(50_000)
        val after = run(set, 60_000, startAt = 50_000) { inPosition }
        assertEquals(Call.Down(1), after.first { it.second is Call.Down }.second)
        assertEquals(53_000L + set.tempo.downMs + set.tempo.holdMs, after.first { it.second is Call.Rep }.first)
    }

    @Test fun squatsAndLungesNeedTheHipsReallyDown() {
        val set = CoachPacedSet(FormExercise.SQUAT, targetReps = 1)
        set.start(0)
        // Standing tall the thighs read 1.0; at the hold the knee angle reads deep but the hips stayed up (a misread).
        run(set, 10_000) { t -> if (t < 4_000) Reading(true, 170, thigh = 1.0f) else Reading(true, 95, thigh = 0.95f) }
        assertEquals(listOf(Check.TRY_AGAIN), set.results)
        val real = CoachPacedSet(FormExercise.SQUAT, targetReps = 1)
        real.start(0)
        run(real, 10_000) { t -> if (t < 4_000) Reading(true, 170, thigh = 1.0f) else Reading(true, 95, thigh = 0.3f) }
        assertEquals(listOf(Check.PASS), real.results)
    }

    @Test fun everyExerciseHasATargetAndWords() {
        for (e in FormExercise.values()) {
            val t = CoachPacedSet.targetFor(e)
            assertTrue(e.name, t.inPositionAt < t.startAt)
            assertTrue(CoachPacedSet.moveWord(e).isNotBlank() && CoachPacedSet.returnWord(e).isNotBlank())
            val set = CoachPacedSet(e)
            assertEquals(Check.PASS, set.judge(listOf(Reading(true, t.inPositionAt))))
            assertEquals(Check.TRY_AGAIN, set.judge(listOf(Reading(true, t.inPositionAt + 1))))
            assertEquals(Check.NOT_SEEN, set.judge(listOf(Reading(false, null))))
        }
    }

    @Test fun theVoiceUsesTheLinesGraceRecorded() {
        val v = TrainingCues.PacedVoice(FormExercise.SQUAT)
        assertEquals("Go down.", v.onCall(Call.Down(1), 0)?.text)
        assertEquals("Hold.", v.onCall(Call.Hold(1), 0)?.text)
        assertEquals("one.", v.onCall(Call.Rep(1, Check.PASS), 0)?.text)
        assertEquals("two. Go a little deeper.", v.onCall(Call.Rep(2, Check.TRY_AGAIN), 1_000)?.text)
        assertEquals("three.", v.onCall(Call.Rep(3, Check.TRY_AGAIN), 2_000)?.text)   // no second correction so soon
        assertEquals("four.", v.onCall(Call.Rep(4, Check.NOT_SEEN), 30_000)?.text)    // not seen: no correction
        assertEquals("five. Nice work.", v.onCall(Call.Rep(5, Check.PASS), 31_000)?.text)
        assertEquals("ten. Keep going.", v.onCall(Call.Rep(10, Check.TRY_AGAIN), 40_000)?.text)
        assertNull(v.onCall(Call.GetReady(3), 0))
        assertEquals(TrainingCues.FORM_LOST, v.onCall(Call.Paused(lost = true), 0)?.text)
        assertEquals(TrainingCues.FORM_READY, v.onSeen(true)?.text)
        assertNull(v.onSeen(true))
        // Every line it can say is in Grace's coaching pack list, so the recordings can be made.
        val pack = graceCoachCueLines().toSet()
        for (line in TrainingCues.pacedLines()) assertTrue(line, line in pack)
        for (e in FormExercise.values()) for (n in 1..30) for (c in Check.values()) {
            val text = TrainingCues.PacedVoice(e).onCall(Call.Rep(n, c), 0)!!.text
            assertTrue(text, text in pack)
        }
    }

    @Test fun peopleWhoHadFormCoachGetAOneTimeNoteAndKeepTheirHistory() {
        val screen = src("com/holysteps/app/ui/screens/FormCoachScreen.kt")
        assertTrue(screen.contains("FormCoachWhatChanged()"))
        assertTrue(screen.contains("putBoolean(FormCoachMode.WHAT_CHANGED_SEEN_KEY, true)"))
        assertTrue(FormCoachMode.WHAT_CHANGED.contains("past sets and badges are all still here"))
        // Sets still go into the same lifetime totals and log, so history and badges ("50 Form Coach Sets") keep counting.
        val vm = src("com/holysteps/app/data/AppViewModel.kt").substringAfter("fun completeFormCoachSet(").substringBefore("fun undoLastFormCoachSet")
        assertTrue(vm.contains("prefs[PrefKeys.FORM_COACH_SETS] = (prefs[PrefKeys.FORM_COACH_SETS] ?: 0) + 1"))
        assertTrue(vm.contains("prefs[PrefKeys.FORM_COACH_REPS] = (prefs[PrefKeys.FORM_COACH_REPS] ?: 0) + reps"))
    }

    private fun src(path: String): String =
        listOf(File("src/main/kotlin/$path"), File("app/src/main/kotlin/$path")).first { it.exists() }.readText()
}
