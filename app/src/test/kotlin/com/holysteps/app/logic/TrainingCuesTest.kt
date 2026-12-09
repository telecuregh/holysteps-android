package com.holysteps.app.logic

import com.holysteps.app.data.FormExercise
import com.holysteps.app.data.FREE_WALK
import com.holysteps.app.data.PhaseKind
import com.holysteps.app.data.ProgramStep
import com.holysteps.app.data.Programs
import com.holysteps.app.data.TrainingCues
import com.holysteps.app.data.TrainingCues.FormVoice
import com.holysteps.app.data.WALK_PLANS
import com.holysteps.app.data.walkPlanById
import com.holysteps.app.data.spokenDuration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Training audio must never be the part that fails: every Programs step has something sensible to say, Form Coach counts
 * reps aloud without nagging, and every workout screen goes through the one voice that knows how to recover.
 */
class TrainingCuesTest {

    // ── Numbers ───────────────────────────────────────────────────────────────

    @Test fun repNumbersAreSpokenAsWords() {
        assertEquals("one", TrainingCues.spokenNumber(1))
        assertEquals("twelve", TrainingCues.spokenNumber(12))
        assertEquals("twenty", TrainingCues.spokenNumber(20))
        assertEquals("twenty one", TrainingCues.spokenNumber(21))
        assertEquals("thirty", TrainingCues.spokenNumber(30))
        assertEquals("forty seven", TrainingCues.spokenNumber(47))
        assertEquals("ninety nine", TrainingCues.spokenNumber(99))
        assertEquals("100", TrainingCues.spokenNumber(100))
    }

    // ── Programs ──────────────────────────────────────────────────────────────

    private val allWorkouts: List<List<ProgramStep>> = Programs.ALL.flatMap { p ->
        (1..p.dayCount).flatMap { day -> Programs.Tune.values().map { Programs.workout(p, day, it) } }
    }

    @Test fun everyProgramStepHasAWholeSpokenLine() {
        assertTrue(allWorkouts.isNotEmpty())
        for (steps in allWorkouts) for (i in steps.indices) {
            val line = TrainingCues.programStep(steps, i)
            assertTrue("blank line for $steps[$i]", line.isNotBlank())
            assertTrue("$line must end like a sentence", line.endsWith("."))
            assertTrue("$line should name the move", line.contains(Programs.moveName(steps[i].move)))
            if (!steps[i].rest) assertTrue("$line should say how long", line.contains(spokenDuration(steps[i].seconds)))
        }
    }

    @Test fun aRestAlwaysNamesTheMoveThatReallyComesNext() {
        // A rest step carries the NEXT move; "Next up" is only honest if the step after it is that move.
        for (steps in allWorkouts) for (i in steps.indices) {
            val s = steps[i]
            if (!s.rest) continue
            val next = steps.getOrNull(i + 1)
            assertNotNull("a rest can't be the last step", next)
            assertEquals(next!!.move, s.move)
            assertFalse(next.rest)
            assertEquals("Rest. ${spokenDuration(s.seconds)}. Next up: ${Programs.moveName(s.move)}.", TrainingCues.programStep(steps, i))
        }
    }

    @Test fun aDayStartsWithAWarmUpAndEndsWithACoolDown() {
        val p = Programs.ALL.first()
        val steps = Programs.workout(p, 2)   // day 2: not a rest day
        assertEquals("Warm up. March in place. 1 minute.", TrainingCues.programStep(steps, 0))
        val cool = steps.indexOfLast { it.round > 0 } + 1
        assertTrue(TrainingCues.programStep(steps, cool).startsWith("Cool down. "))
        assertFalse("only the first step after the circuit says it", TrainingCues.programStep(steps, cool + 1).startsWith("Cool down."))
    }

    @Test fun eachRoundIsAnnouncedOnceAndTheLastOneSaysSo() {
        val strong = Programs.ALL.first { p -> Programs.workout(p, 20).any { it.rounds >= 3 } }
        val steps = Programs.workout(strong, 20)
        val rounds = steps.first { it.round > 0 }.rounds
        val said = steps.indices.map { TrainingCues.programStep(steps, it) }
        for (r in 1 until rounds) assertEquals("Round $r of $rounds. should open exactly once", 1, said.count { it.startsWith("Round $r of $rounds. ") })
        assertEquals(1, said.count { it.startsWith("Last round. ") })
    }

    @Test fun aRestDayWalkHasNoWarmUpOrCoolDown() {
        val p = Programs.ALL.first()
        val day = (1..p.dayCount).first { p.isRest(it) }
        val steps = Programs.workout(p, day)
        for (i in steps.indices) {
            val line = TrainingCues.programStep(steps, i)
            assertFalse(line, line.startsWith("Warm up") || line.startsWith("Cool down") || line.startsWith("Round") || line.startsWith("Last round"))
        }
    }

    @Test fun tenSecondsIsCalledOnlyOnLongWorkSteps() {
        assertTrue(TrainingCues.wantsTenSecondCue(ProgramStep("SQUAT", 30)))
        assertTrue(TrainingCues.wantsTenSecondCue(ProgramStep("WALK", 1200)))
        assertFalse(TrainingCues.wantsTenSecondCue(ProgramStep("SQUAT", 29)))
        assertFalse(TrainingCues.wantsTenSecondCue(ProgramStep("SQUAT", 30, rest = true)))
    }

    // ── Form Coach ────────────────────────────────────────────────────────────

    @Test fun aRepIsCountedAloudTheMomentItLands() {
        val v = FormVoice(FormExercise.SQUAT)
        assertEquals(FormVoice.Say("one.", true), v.onFrame(1, 1, true, 1_000))
        assertNull("no new rep, nothing to say", v.onFrame(1, 1, true, 1_100))
        assertEquals(FormVoice.Say("two.", true), v.onFrame(2, 2, true, 3_000))
    }

    @Test fun theFirstSightOfThePersonSaysSoOnceAndWaitsItsTurn() {
        val v = FormVoice(FormExercise.PUSHUP)
        assertEquals(FormVoice.Say(TrainingCues.FORM_READY, false), v.onFrame(0, 0, true, 500))
        assertNull(v.onFrame(0, 0, true, 600))
        assertNull(v.onFrame(0, 0, true, 700))
    }

    @Test fun aShallowRepGetsOneShortCorrectionAndNeverAFlood() {
        val v = FormVoice(FormExercise.SQUAT)
        v.onFrame(0, 0, true, 0)
        // rep 1 counted but not clean: corrected
        assertEquals("one. Go a little deeper.", v.onFrame(1, 0, true, 2_000)!!.text)
        // rep 2 and 3 are shallow too, but within the quiet gap: just the number
        assertEquals("two.", v.onFrame(2, 0, true, 4_000)!!.text)
        assertEquals("three.", v.onFrame(3, 0, true, 6_000)!!.text)
        // after the gap the correction may come again
        assertEquals("four. Go a little deeper.", v.onFrame(4, 0, true, 2_000 + FormVoice.CORRECTION_GAP_MS)!!.text)
    }

    @Test fun everyFifthRepGetsAWordOfEncouragement() {
        val v = FormVoice(FormExercise.BICEP_CURL)
        var good = 0
        var last: FormVoice.Say? = null
        for (r in 1..5) { good++; last = v.onFrame(r, good, true, r * 2_000L) }
        assertEquals("five. Nice work.", last!!.text)
        // a shallow fifth rep is encouraged, not corrected
        val w = FormVoice(FormExercise.BICEP_CURL)
        var g = 0
        for (r in 1..4) { g++; w.onFrame(r, g, true, r * 2_000L) }
        assertEquals("five. Keep going.", w.onFrame(5, g, true, 10_000)!!.text)
    }

    @Test fun theCorrectionFitsTheExercise() {
        assertEquals("Lower your chest a bit more.", TrainingCues.shallowCorrection(FormExercise.PUSHUP))
        assertEquals("Curl a bit higher.", TrainingCues.shallowCorrection(FormExercise.BICEP_CURL))
        assertEquals("Come up a bit higher.", TrainingCues.shallowCorrection(FormExercise.SIT_UP))
        for (e in FormExercise.values()) assertTrue(TrainingCues.shallowCorrection(e).isNotBlank())
    }

    @Test fun losingThePersonIsMentionedGentlyAndNotRepeatedQuickly() {
        val v = FormVoice(FormExercise.LUNGE)
        v.onFrame(0, 0, true, 0)
        assertNull(v.onFrame(0, 0, false, 10_000))
        assertNull("not yet", v.onFrame(0, 0, false, 10_000 + FormVoice.LOST_AFTER_MS - 1))
        assertEquals(FormVoice.Say(TrainingCues.FORM_LOST, false), v.onFrame(0, 0, false, 10_000 + FormVoice.LOST_AFTER_MS))
        assertNull("not again at once", v.onFrame(0, 0, false, 15_000))
        assertNull(v.onFrame(0, 0, false, 10_000 + FormVoice.LOST_AFTER_MS + FormVoice.LOST_REPEAT_MS - 1))
        assertNotNull(v.onFrame(0, 0, false, 10_000 + FormVoice.LOST_AFTER_MS + FormVoice.LOST_REPEAT_MS))
    }

    @Test fun beingSeenAgainResetsTheLostClock() {
        val v = FormVoice(FormExercise.SQUAT)
        v.onFrame(0, 0, true, 0)
        assertNull(v.onFrame(0, 0, false, 1_000))
        assertNull(v.onFrame(0, 0, true, 3_000))                 // back in frame
        assertNull("the clock restarted", v.onFrame(0, 0, false, 5_000))
        assertNull(v.onFrame(0, 0, false, 5_000 + FormVoice.LOST_AFTER_MS - 1))
    }

    @Test fun aResetCounterStartsOverQuietly() {
        val v = FormVoice(FormExercise.SQUAT)
        v.onFrame(3, 3, true, 0)
        assertNull(v.onFrame(0, 0, true, 1_000))
        assertEquals("one.", v.onFrame(1, 1, true, 3_000)!!.text)
    }

    // ── Walk plans ────────────────────────────────────────────────────────────

    /** Walks a plan second by second, the way the walk service does, and collects what would be said and when. */
    private fun spokenDuringPlan(planId: String, paused: (Int) -> Boolean = { false }): List<Pair<Int, String>> {
        val plan = walkPlanById(planId)
        val voice = TrainingCues.WalkPlanVoice()
        val total = plan.phases.sumOf { it.seconds }
        val said = mutableListOf<Pair<Int, String>>()
        for (sec in 0..total + 5) {
            voice.onTick(plan, plan.cursorAt(sec), paused(sec))?.let { said += sec to it }
        }
        return said
    }

    @Test fun aFreeWalkNeverSpeaks() {
        val voice = TrainingCues.WalkPlanVoice()
        for (sec in 0..3600 step 30) assertNull(voice.onTick(FREE_WALK, FREE_WALK.cursorAt(sec), false))
    }

    @Test fun everyPhaseOfEveryPlanIsAnnouncedOnceInOrder() {
        for (plan in WALK_PLANS.filter { it.phases.isNotEmpty() }) {
            val said = spokenDuringPlan(plan.id)
            val starts = said.filter { (_, line) -> !line.startsWith("Ten seconds.") && line != TrainingCues.PLAN_DONE }
            assertEquals("${plan.id}: one start line per phase", plan.phases.size, starts.size)
            var at = 0
            plan.phases.forEachIndexed { i, ph ->
                assertEquals("${plan.id} phase $i is announced the second it starts", at, starts[i].first)
                assertEquals(TrainingCues.phaseStart(ph), starts[i].second)
                at += ph.seconds
            }
            assertEquals("${plan.id}: the plan ends with a word", TrainingCues.PLAN_DONE, said.last().second)
            assertEquals(1, said.count { it.second == TrainingCues.PLAN_DONE })
        }
    }

    @Test fun aPhaseLineSaysWhatToDoForHowLongAndHow() {
        val intervals = walkPlanById("intervals_30")
        assertEquals("Warm up for 5 minutes. ${intervals.phases[0].cue}", TrainingCues.phaseStart(intervals.phases[0]))
        assertEquals("Brisk pace for 3 minutes. ${intervals.phases[1].cue}", TrainingCues.phaseStart(intervals.phases[1]))
        assertEquals("Recover for 2 minutes. ${intervals.phases[2].cue}", TrainingCues.phaseStart(intervals.phases[2]))
        assertTrue(TrainingCues.phaseStart(intervals.phases.last()).startsWith("Cool down for 5 minutes. "))
    }

    @Test fun aTenSecondHeadsUpComesBeforeEachChangeOnPhasesLongEnoughToNeedOne() {
        val plan = walkPlanById("intervals_30")
        val said = spokenDuringPlan(plan.id)
        val warnings = said.filter { it.second.startsWith("Ten seconds.") }
        // every phase but the last has a following phase to announce
        assertEquals(plan.phases.size - 1, warnings.size)
        // the first one comes at the end of the warm-up (300 s), saying what is next
        assertEquals(300 - 10, warnings.first().first)
        assertEquals("Ten seconds. Next: brisk.", warnings.first().second)
        assertEquals("Ten seconds. Next: recover.", warnings[1].second)
        assertEquals("Ten seconds. Next: cool down.", warnings.last().second)
    }

    @Test fun aPausedWalkStaysQuietAndSaysItLaterNotNever() {
        val plan = walkPlanById("easy_20")
        val voice = TrainingCues.WalkPlanVoice()
        val boundary = plan.phases[0].seconds
        voice.onTick(plan, plan.cursorAt(0), false)   // warm-up announced
        assertNull(voice.onTick(plan, plan.cursorAt(boundary), true))
        assertNull(voice.onTick(plan, plan.cursorAt(boundary), true))
        val resumed = voice.onTick(plan, plan.cursorAt(boundary), false)
        assertEquals(TrainingCues.phaseStart(plan.phases[1]), resumed)
    }

    @Test fun theHeadsUpStillComesIfASecondIsSkipped() {
        val plan = walkPlanById("brisk_30")
        val voice = TrainingCues.WalkPlanVoice()
        voice.onTick(plan, plan.cursorAt(0), false)
        // the clock jumped from 285 s straight to 293 s (a late tick): still inside the last ten seconds of the warm-up
        assertNull(voice.onTick(plan, plan.cursorAt(285), false))
        assertEquals("Ten seconds. Next: brisk.", voice.onTick(plan, plan.cursorAt(293), false))
        assertNull("only once", voice.onTick(plan, plan.cursorAt(294), false))
    }

    @Test fun theWalkServiceSpeaksPlanCuesAndStaysOutOfThePrayersWay() {
        val src = source("WalkForegroundService.kt")
        assertTrue(src.contains("TrainingCues.WalkPlanVoice()"))
        assertTrue("it must speak from the tick loop, so a pocketed phone is coached", src.contains("speakPlanCue(snap)"))
        assertTrue("prayers read aloud have the floor", src.contains("if (prayerAloud ||"))
        assertTrue("the voice is released when the walk ends", src.contains("silenceCoach()"))
    }

    // ── Wiring: every workout screen uses the one voice that recovers from a missing or dead speech engine ──

    private fun source(name: String): String {
        val root = listOf(File("src/main/kotlin/com/holysteps/app"), File("app/src/main/kotlin/com/holysteps/app")).first { it.isDirectory }
        return root.walkTopDown().first { it.name == name }.readText()
    }

    @Test fun everyWorkoutScreenUsesTheSharedVoice() {
        for (name in listOf("CoachScreens.kt", "ProgramScreens.kt", "FormCoachScreen.kt")) {
            val src = source(name)
            assertTrue("$name must use rememberTrainingVoice()", src.contains("rememberTrainingVoice()"))
            assertTrue("$name must show why the coach can't be heard", src.contains("TrainingVoiceHint("))
            assertTrue("$name must let the person switch the voice", src.contains("VoiceToggle("))
        }
        assertFalse("the daily coach must not build its own speech engine", source("CoachScreens.kt").contains("TextToSpeech("))
        assertTrue(source("ProgramScreens.kt").contains("TrainingCues.programStep("))
        assertTrue(source("FormCoachScreen.kt").contains("TrainingCues.PacedVoice("))
    }

    @Test fun theVoiceChecksItsLanguageDucksMusicAndTellsWhenItIsMute() {
        // The coach is Grace's recordings now: the phone's text-to-speech is never used.
        val src = source("TrainingVoice.kt")
        assertFalse("the coach must not use the phone's voice", src.contains("TextToSpeech"))
        assertTrue("it must tell when the media volume is off", src.contains("mediaVolumeIsZero"))
        assertTrue("it must duck other audio", source("VoicePacks.kt").contains("AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK"))
    }
}
