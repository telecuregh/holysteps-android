package com.holysteps.app.logic

import com.holysteps.app.data.StepRules
import com.holysteps.app.data.StepRules.Bucket
import com.holysteps.app.data.StepRules.Pattern
import com.holysteps.app.data.StepRules.State
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * Which counted steps are a person's (StepRules): the rate limit, a machine's even rhythm against a person's, pauses,
 * and what is taken back. All on plain numbers: no phone needed.
 */
class StepGuardTest {
    private val min = 60_000L
    private val hour = 60 * min
    private val day = "2026-11-16"
    private val noon = 1_794_830_400_000L          // a wall-clock time; only differences matter
    private val never: (Long) -> Boolean = { false }

    /** [n] quarter-hours at [perSecond] steps a second, each off by up to [jitter] (a fraction), ending at [end]. */
    private fun buckets(n: Int, perSecond: Double, jitter: Double, seed: Long = 7, charging: Boolean = false, end: Long = noon, durMs: Long = 15 * min): List<Bucket> {
        val rnd = Random(seed)
        return (0 until n).map { i ->
            val rate = perSecond * (1 + (rnd.nextDouble() * 2 - 1) * jitter)
            val steps = Math.round(rate * durMs / 1000).toInt()
            Bucket(end - (n - 1 - i) * durMs, durMs, steps, steps, charging, day)
        }
    }

    // ── Rate ──

    @Test fun allowanceIsASprintForSecondsAndARunForMinutes() {
        assertEquals(29, StepRules.allowance(1_000))             // 25 + 4.5
        assertEquals(29, StepRules.allowance(0))                 // never less than a second's worth
        assertEquals(70, StepRules.allowance(10_000))            // 25 + 45 (the sprint limit binds)
        assertEquals(288, StepRules.allowance(60_000))           // 90 + 198 (the sustained limit binds)
        assertEquals(3_060, StepRules.allowance(15 * min))       // 204 a minute for a quarter of an hour
    }

    @Test fun readingTheCounterMoreOftenEarnsNothingExtra() {
        // 20 steps arriving every second (no legs do that): only about 4.5 a second get through, then 3.3.
        var s = StepRules.step(State(), 0, 0, noon, day, false, never).state
        var credited = 0
        for (sec in 1..60) { val o = StepRules.step(s, 20, sec * 1_000L, noon + sec * 1_000L, day, false, never); s = o.state; credited += o.credit }
        assertTrue("credited $credited in a minute", credited in 250..300)
        for (sec in 61..900) { val o = StepRules.step(s, 20, sec * 1_000L, noon + sec * 1_000L, day, false, never); s = o.state; credited += o.credit }
        assertTrue("credited $credited in a quarter of an hour", credited <= StepRules.allowance(15 * min))
    }

    @Test fun anHonestWalkPassesWhole() {
        // Two steps a second, read every second, then a sprint of four a second for twenty seconds.
        var s = StepRules.step(State(), 0, 0, noon, day, false, never).state
        var asked = 0; var credited = 0; var rejected = 0
        for (sec in 1..600) { val o = StepRules.step(s, 2, sec * 1_000L, noon, day, false, never); s = o.state; asked += 2; credited += o.credit; rejected += o.rejected }
        for (sec in 601..620) { val o = StepRules.step(s, 4, sec * 1_000L, noon, day, false, never); s = o.state; asked += 4; credited += o.credit; rejected += o.rejected }
        assertEquals(asked, credited); assertEquals(0, rejected)
    }

    @Test fun aLongGapAllowsWhatThatMuchTimeCouldHold() {
        // The app was closed for two hours and the background worker didn't run: a morning's walk arrives at once.
        val s = StepRules.step(State(), 0, 0, noon, day, false, never).state
        val walk = StepRules.step(s, 9_000, 2 * hour, noon + 2 * hour, day, false, never)
        assertEquals(9_000, walk.credit); assertEquals(0, walk.rejected)
        // A dump no two hours can hold is cut to what they can, and the rest is counted as dropped.
        val dump = StepRules.step(s, 39_000, 2 * hour, noon + 2 * hour, day, false, never)
        assertEquals(90 + (3.3 * 7_200).toInt(), dump.credit)
        assertEquals(39_000 - dump.credit, dump.rejected)
    }

    @Test fun afterARestartTheTimeSinceItIsTheWindow() {
        val before = StepRules.step(State(), 0, 50 * hour, noon, day, false, never).state
        // The clock began again 10 minutes ago; the counter holds the steps since then.
        val o = StepRules.step(before, 900, 10 * min, noon + hour, day, false, never)
        assertEquals(900, o.credit)
        assertEquals(10 * min, o.state.lastAt)
    }

    @Test fun nothingCountedAndNegativesPassThrough() {
        val s = StepRules.step(State(), 0, 0, noon, day, false, never).state
        assertEquals(0, StepRules.step(s, 0, 1_000, noon, day, false, never).credit)
        assertEquals(-5, StepRules.step(s, -5, 1_000, noon, day, false, never).credit)
        assertEquals(0, StepRules.step(s, -5, 1_000, noon, day, false, never).rejected)
    }

    // ── Rhythm ──

    @Test fun aPersonsCadenceWandersAndIsNeverAMachine() {
        for (seed in 1L..200L) {
            // Six hours of walking without one stop, quarter-hour to quarter-hour within 5 %, judged after every
            // quarter-hour the way the phone does: steadier than a person walks outdoors, and still not a rhythm.
            val walk = buckets(24, 1.8, 0.05, seed)
            for (n in 1..walk.size) {
                val v = StepRules.analyze(walk.take(n), never)
                assertEquals("seed $seed after $n", Pattern.NONE, v.pattern)
            }
        }
    }

    @Test fun aTreadmillIsNeverCalledAMachine() {
        for (seed in 1L..200L) {
            // Five hours on a treadmill without stepping off, within 2 %, some of it at night: at most "noted".
            val walk = buckets(20, 1.9, 0.02, seed)
            for (n in 1..walk.size) {
                val v = StepRules.analyze(walk.take(n), { true })
                assertFalse("seed $seed after $n", v.pattern == Pattern.MACHINE || "MACHINE_MOTION" in StepRules.flags(v))
            }
        }
    }

    @Test fun aShakerIsCaughtInTwoHoursOvernightOnAChargerAndInFourAnywhere() {
        val even = 0.001   // a pendulum: a tenth of a percent
        val overnight = StepRules.analyze(buckets(8, 1.6, even, charging = true), { true })
        assertEquals(Pattern.MACHINE, overnight.pattern); assertEquals(8, overnight.evenRun); assertTrue(overnight.machine)
        // One of the two signs alone, or neither: noted, not yet called a machine.
        for (v in listOf(StepRules.analyze(buckets(8, 1.6, even, charging = true), never), StepRules.analyze(buckets(8, 1.6, even), { true }), StepRules.analyze(buckets(8, 1.6, even), never))) {
            assertEquals(Pattern.STEADY, v.pattern); assertFalse(v.machine)
            assertTrue("STEADY_CADENCE" in StepRules.flags(v)); assertFalse("MACHINE_MOTION" in StepRules.flags(v))
        }
        assertEquals(Pattern.NONE, StepRules.analyze(buckets(7, 1.6, even, charging = true), { true }).pattern)
        val fourHours = StepRules.analyze(buckets(16, 1.6, even), never)
        assertEquals(Pattern.MACHINE, fourHours.pattern); assertEquals(16, fourHours.evenRun)
        assertTrue("MACHINE_MOTION" in StepRules.flags(fourHours))
    }

    @Test fun aSloppierMachineTakesLonger() {
        val sloppy = 0.008   // within 0.8 % either way: a spread of about half a percent
        assertEquals(Pattern.NONE, StepRules.analyze(buckets(11, 1.6, sloppy), never).pattern)
        assertEquals(Pattern.STEADY, StepRules.analyze(buckets(12, 1.6, sloppy), never).pattern)
        assertEquals(Pattern.MACHINE, StepRules.analyze(buckets(24, 1.6, sloppy), never).pattern)
    }

    @Test fun aRestOrALongGapBreaksTheRun() {
        val a = buckets(16, 1.6, 0.001, end = noon - 30 * min)
        assertEquals(Pattern.MACHINE, StepRules.analyze(a, never).pattern)
        val rest = Bucket(noon - 15 * min, 15 * min, 40, 40, false, day)
        val b = buckets(1, 1.6, 0.001)
        assertEquals(Pattern.NONE, StepRules.analyze(a + rest + b, never).pattern)
        val gap = Bucket(noon - 15 * min, 3 * hour, (1.6 * 3 * 3600).toInt(), 0, false, day)     // the phone slept through it
        assertEquals(Pattern.NONE, StepRules.analyze(a + gap + b, never).pattern)
        // Uneven window lengths don't hide a machine: it is the pace that is compared.
        val mixed = buckets(8, 1.6, 0.001, end = noon - 4 * hour, durMs = 16 * min) + buckets(8, 1.6, 0.001, seed = 9, durMs = 30 * min)
        assertEquals(Pattern.MACHINE, StepRules.analyze(mixed, never).pattern)
    }

    // ── Pauses ──

    @Test fun eightHoursWithoutOnePauseIsNotedAndTwelveStopTheCrediting() {
        // An uneven shaker: the pace wanders by 5 %, so no rhythm verdict, but it never once stops.
        val eight = StepRules.analyze(buckets(32, 1.5, 0.05), never)
        assertEquals(Pattern.NONE, eight.pattern)
        assertEquals(8 * hour, eight.noRestMs); assertFalse(eight.machine)
        assertEquals(setOf("NO_REST"), StepRules.flags(eight))
        val twelve = StepRules.analyze(buckets(48, 1.5, 0.05), never)
        assertEquals(12 * hour, twelve.noRestMs); assertTrue(twelve.machine)
    }

    @Test fun aDayOnFootWithStopsIsNotNoRest() {
        // Nine hours on a trail. Every hour or so a quarter-hour has a few minutes' stop in it: fewer steps than the
        // ones beside it, though still plenty. That is a pause.
        val walk = buckets(36, 1.75, 0.04).mapIndexed { i, b -> if (i % 5 == 4) b.copy(steps = (b.steps * 0.75).toInt()) else b }
        val v = StepRules.analyze(walk, never)
        assertTrue("no pause for ${v.noRestMs / min} min", v.noRestMs <= hour + 15 * min)
        assertTrue(StepRules.flags(v).isEmpty())
        // A real rest (lunch) ends it outright.
        val lunch = buckets(20, 1.75, 0.04, end = noon - 30 * min) + Bucket(noon - 15 * min, 15 * min, 60, 60, false, day) + buckets(1, 1.75, 0.04)
        assertEquals(15 * min, StepRules.noRestMs(lunch))
    }

    @Test fun stepsOnAChargerAreOnlyNoted() {
        val v = StepRules.analyze(buckets(6, 1.7, 0.05, charging = true), never)
        assertEquals(Pattern.NONE, v.pattern); assertFalse(v.machine)
        assertEquals(6, v.chargingBuckets)
        assertEquals(setOf("CHARGING_STEPS"), StepRules.flags(v))
    }

    // ── The whole guard, reading by reading ──

    /** Feeds [quarters] quarter-hours of a machine's steps, read every 15 minutes (the background worker). */
    private fun runMachine(start: State, quarters: Int, perQuarter: Int, charging: Boolean, from: Int = 1): Triple<State, Int, Map<String, Int>> {
        var s = start; var credited = 0; val back = HashMap<String, Int>()
        for (q in from until from + quarters) {
            val o = StepRules.step(s, perQuarter, q * 15 * min, noon + q * 15 * min, day, charging, never)
            s = o.state; credited += o.credit
            o.clawback.forEach { (d, n) -> back[d] = (back[d] ?: 0) + n }
        }
        return Triple(s, credited, back)
    }

    @Test fun aMachinesStepsAreTakenBackAndNoMoreAreCreditedUntilItStops() {
        val first = StepRules.step(State(), 0, 0, noon, day, false, never).state
        // Fifteen quarter-hours of the same pace: noted along the way, everything credited so far.
        val (s15, c15, back15) = runMachine(first, 15, 1_440, charging = false)
        assertEquals(15 * 1_440, c15); assertTrue(back15.isEmpty()); assertFalse(s15.withhold)
        // The sixteenth makes four hours: all sixteen are taken back.
        val o16 = StepRules.step(s15, 1_440, 16 * 15 * min, noon + 16 * 15 * min, day, false, never)
        assertEquals(mapOf(day to 16 * 1_440), o16.clawback)
        assertTrue("MACHINE_MOTION" in o16.flags); assertTrue(o16.state.withhold)
        assertEquals(listOf(noon to noon + 4 * hour), o16.state.windows)
        // While it runs on, nothing is credited, nothing is taken back twice, and the stretch grows.
        val (s20, c20, back20) = runMachine(o16.state, 4, 1_440, charging = false, from = 17)
        assertEquals(0, c20); assertTrue(back20.isEmpty())
        assertEquals(listOf(noon to noon + 5 * hour), s20.windows)
        // It stops. The next quarter-hour is a rest, and steps count again after it.
        val rest = StepRules.step(s20, 0, 21 * 15 * min, noon + 21 * 15 * min, day, false, never)
        assertFalse(rest.state.withhold)
        val walk = StepRules.step(rest.state, 300, 21 * 15 * min + 5 * min, noon + 21 * 15 * min + 5 * min, day, false, never)
        assertEquals(300, walk.credit)
    }

    @Test fun overnightOnAChargerTwoHoursAreEnough() {
        val first = StepRules.step(State(), 0, 0, noon, day, true, { true }).state
        var s = first; var back = emptyMap<String, Int>(); var credited = 0
        for (q in 1..8) { val o = StepRules.step(s, 1_440, q * 15 * min, noon + q * 15 * min, day, true, { true }); s = o.state; credited += o.credit; if (o.clawback.isNotEmpty()) back = o.clawback }
        assertEquals(8 * 1_440, credited)
        assertEquals(mapOf(day to 8 * 1_440), back); assertTrue(s.withhold)
    }

    @Test fun anHonestDayIsCreditedInFullWithNothingReported() {
        val rnd = Random(3)
        var s = StepRules.step(State(), 0, 0, noon, day, false, never).state
        var asked = 0; var credited = 0; val flags = HashSet<String>(); var back = 0
        // A day read every 15 minutes: walking, sitting, a run, a long sit.
        for (q in 1..64) {
            val steps = when { q % 16 in 0..2 -> 0; q in 20..24 -> 2_300 + rnd.nextInt(200); else -> rnd.nextInt(1_500) }
            val o = StepRules.step(s, steps, q * 15 * min, noon + q * 15 * min, day, q % 7 == 0, never)
            s = o.state; asked += steps; credited += o.credit; flags += o.flags; back += o.clawback.values.sum()
        }
        assertEquals(asked, credited); assertEquals(0, back)
        assertTrue(flags.isEmpty()); assertTrue(s.windows.isEmpty())
    }

    // ── What is kept ──

    @Test fun windowsSurviveBeingWrittenDownAndGarbageIsDropped() {
        val b = buckets(5, 1.6, 0.02, charging = true)
        assertEquals(b, StepRules.decode(StepRules.encode(b)))
        assertTrue(StepRules.decode("").isEmpty())
        assertTrue(StepRules.decode("1,2,3;x,y;1,0,5,5,1,2026-11-16;1,900000,5,5,1,nope").isEmpty())
        assertEquals(StepRules.KEEP, StepRules.decode(StepRules.encode(buckets(100, 1.0, 0.1))).size)
        val w = listOf(1_000L to 2_000L, 5_000L to 9_000L)
        assertEquals(w, StepRules.decodeWindows(StepRules.encodeWindows(w)))
        assertTrue(StepRules.decodeWindows("9,1;a,b;").isEmpty())
        assertNull(StepRules.windowOf(emptyList(), 3))
    }

    @Test fun stretchesThatTouchBecomeOneAndOldOnesAreForgotten() {
        val now = noon + 30 * hour
        val a = StepRules.addWindow(emptyList(), noon to noon + hour, now)
        val b = StepRules.addWindow(a, noon + hour to noon + 2 * hour, now)              // touches: one stretch
        assertEquals(listOf(noon to noon + 2 * hour), b)
        val c = StepRules.addWindow(b, noon + 5 * hour to noon + 6 * hour, now)          // apart: two
        assertEquals(2, c.size)
        val d = StepRules.addWindow(c, noon + hour to noon + 5 * hour + 1, now)          // bridges both: one again
        assertEquals(listOf(noon to noon + 6 * hour), d)
        val later = now + StepRules.KEEP_WINDOWS_MS
        assertEquals(listOf(later - hour to later), StepRules.addWindow(d, later - hour to later, later))
    }
}
