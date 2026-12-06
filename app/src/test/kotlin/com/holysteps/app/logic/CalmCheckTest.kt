package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class CalmCheckTest {
    /**
     * A fingertip signal: a dip at each beat (blood arriving), slow drift, noise, and uneven frame times. [sharp] gives
     * the dip the lopsided shape of a real pulse: a quick fall as the blood arrives, a slow recovery, a small second bump.
     */
    private fun signal(
        ibisMs: List<Double>, seconds: Int = 30, noise: Double = 0.15, seed: Int = 1, frameMs: Double = 33.3, sharp: Boolean = false
    ): List<CalmSignal.Sample> {
        val r = Random(seed)
        val beats = ArrayList<Double>(); var t = 300.0; var k = 0
        while (t < seconds * 1000) { beats += t; t += ibisMs[k++ % ibisMs.size] }
        val out = ArrayList<CalmSignal.Sample>()
        var ms = 0.0
        while (ms < seconds * 1000) {
            var v = 180.0 + 4 * sin(ms / 4000.0)                                  // drift
            for (b in beats) {
                val x = ms - b
                if (!sharp) { val d = x / 90.0; if (d > -4 && d < 6) v -= 2.5 * exp(-d * d / 2) }
                else if (x > -150 && x < 700) {
                    v -= 2.5 * (if (x < 0) exp(-(x / 45.0) * (x / 45.0) / 2)
                                else 0.85 * exp(-x / 180.0) + 0.15 * exp(-((x - 280) / 60.0) * ((x - 280) / 60.0) / 2))
                }
            }
            v += (r.nextDouble() - 0.5) * 2 * noise
            out += CalmSignal.Sample(ms.toLong(), v)
            ms += frameMs + (r.nextDouble() - 0.5) * 10                            // 28–38 ms between frames at 30 a second
        }
        return out
    }

    @Test fun readsTheHeartRate() {
        for (bpm in listOf(55, 72, 96, 130)) {
            val r = CalmSignal.analyze(signal(listOf(60_000.0 / bpm))) as? CalmSignal.Result.Reading
            assertNotNull("$bpm bpm", r)
            assertTrue("$bpm read as ${r!!.bpm}", kotlin.math.abs(r.bpm - bpm) <= 2)
            assertTrue("$bpm bpm: rmssd ${r.rmssdMs}", r.rmssdMs <= 10)            // a metronome barely varies
        }
    }

    @Test fun readsTheVariation() {
        val r = CalmSignal.analyze(signal(listOf(800.0, 880.0))) as CalmSignal.Result.Reading
        assertTrue("bpm ${r.bpm}", r.bpm in 68..78)
        assertTrue("rmssd ${r.rmssdMs}", r.rmssdMs in 74..86)                    // alternating 80 ms apart
    }

    /** Beat-to-beat gaps that wander the way a real heart's do, with a known RMSSD. */
    private fun heart(meanMs: Double, rmssd: Double, seed: Int): List<Double> {
        val r = java.util.Random(seed.toLong())
        return List(80) { (meanMs + r.nextGaussian() * rmssd / kotlin.math.sqrt(2.0)).coerceAtLeast(400.0) }
    }

    /**
     * The RMSSD of the beats a 30-second reading uses: the signal's first beat is at 0.3 s, and the reading leaves out
     * the first and last half second. Null when a beat falls right on one of those two lines, where a frame either way
     * decides whether it is in (so there is no single right answer to compare with).
     */
    private fun trueRmssd(ibis: List<Double>, seconds: Int = 30): Double? {
        val all = ArrayList<Double>(); var t = 300.0; var k = 0
        while (t < seconds * 1000) { all += t; t += ibis[k++ % ibis.size] }
        val from = 500.0; val to = seconds * 1000 - 570.0
        if (all.any { kotlin.math.abs(it - from) < 60 || kotlin.math.abs(it - to) < 60 }) return null
        val beats = all.filter { it in from..to }
        val gaps = (1 until beats.size).map { beats[it] - beats[it - 1] }
        val d = (1 until gaps.size).map { gaps[it] - gaps[it - 1] }
        return kotlin.math.sqrt(d.sumOf { it * it } / d.size)
    }

    /**
     * Variability has to be right at the low end, where "stirred up" and "calm" are told apart. Timing beats to the
     * nearest camera frame used to inflate every reading there: on these same signals a true 10 read as 30, a true 19
     * as 32, a true 29 as 39, and a perfectly steady pulse as 18 to 29 (now 12, 21, 29 and about 6).
     */
    @Test fun variabilityIsNotInflatedByTheFrameRate() {
        for (target in listOf(10.0, 15.0, 25.0, 40.0)) {
            val errors = (1..20).mapNotNull { seed ->
                val ibis = heart(850.0, target, seed)
                val truth = trueRmssd(ibis) ?: return@mapNotNull null
                val r = CalmSignal.analyze(signal(ibis, seed = seed)) as CalmSignal.Result.Reading
                r.rmssdMs - truth
            }
            assertTrue("only ${errors.size} readings to judge by", errors.size >= 12)
            val bias = errors.average()
            assertTrue("true RMSSD about $target: off by ${"%.1f".format(bias)} ms on average", kotlin.math.abs(bias) <= 3.0)
            assertTrue("true RMSSD about $target: worst ${errors.maxOf { kotlin.math.abs(it) }}", errors.all { kotlin.math.abs(it) <= 6.0 })
        }
        // A heart that varies a lot now and then has a gap so far from the rest that it is dropped as a missed beat (the
        // usual practice), so single readings can come out low there; on average they are still right.
        val wide = (1..40).mapNotNull { seed ->
            val ibis = heart(850.0, 70.0, seed)
            trueRmssd(ibis)?.let { (CalmSignal.analyze(signal(ibis, seed = seed)) as CalmSignal.Result.Reading).rmssdMs - it }
        }
        assertTrue("true RMSSD about 70: off by ${"%.1f".format(wide.average())} ms on average", kotlin.math.abs(wide.average()) <= 3.0)
        // A camera that only manages 24 frames a second, and the lopsided shape of a real pulse, come out the same.
        var judged = 0
        for (seed in 1..12) {
            val ibis = heart(900.0, 30.0, seed)
            val truth = trueRmssd(ibis) ?: continue
            judged++
            val slow = CalmSignal.analyze(signal(ibis, seed = seed, frameMs = 41.7)) as CalmSignal.Result.Reading
            assertEquals("24 frames a second, seed $seed", truth, slow.rmssdMs.toDouble(), 6.0)
            val real = CalmSignal.analyze(signal(ibis, seed = seed, sharp = true)) as CalmSignal.Result.Reading
            assertEquals("real pulse shape, seed $seed", truth, real.rmssdMs.toDouble(), 6.0)
        }
        assertTrue(judged >= 6)
    }

    @Test fun peaksAreTimedBetweenFrames() {
        // A smooth bump whose top is a third of the way from sample 10 to sample 11.
        val y = DoubleArray(21) { i -> -(i - 10.33) * (i - 10.33) }
        assertEquals(10.33, CalmSignal.peakPosition(y, 10), 0.01)
        assertEquals(0.0, CalmSignal.peakPosition(y, 0), 0.0)                    // nothing to fit at the ends
        assertEquals(5.0, CalmSignal.peakPosition(DoubleArray(11) { 1.0 }, 5), 0.0)   // or on a flat line
    }

    @Test fun refusesWhatIsNotAPulse() {
        assertTrue(CalmSignal.analyze(emptyList()) is CalmSignal.Result.Failed)
        assertTrue(CalmSignal.analyze(signal(listOf(800.0), seconds = 8)) is CalmSignal.Result.Failed)          // too short
        val flat = (0 until 900).map { CalmSignal.Sample(it * 33L, 150.0) }
        assertTrue(CalmSignal.analyze(flat) is CalmSignal.Result.Failed)
        val r = Random(3)
        val noise = (0 until 900).map { CalmSignal.Sample(it * 33L, 150 + r.nextDouble() * 40) }
        val n = CalmSignal.analyze(noise)
        assertTrue("noise read as $n", n is CalmSignal.Result.Failed || (n as CalmSignal.Result.Reading).quality < 0.9f)
        assertFalse(CalmSignal.fingerOn(20.0, 30.0)); assertFalse(CalmSignal.fingerOn(120.0, 3.0)); assertTrue(CalmSignal.fingerOn(120.0, 40.0))
    }

    @Test fun beforeAndAfterPairUp() {
        val t = 1_800_000_000_000L
        val list = listOf(
            CalmReading(t, 82, 30, CalmReading.TAG_BEFORE, "psalm23_sleep"),
            CalmReading(t + 20 * 60_000, 72, 41, CalmReading.TAG_AFTER, "psalm23_sleep"),
            CalmReading(t + 86_400_000, 78, 35, CalmReading.TAG_BEFORE, "psalm23_sleep"),
            CalmReading(t + 86_400_000 + 15 * 60_000, 71, 38, CalmReading.TAG_AFTER, "psalm23_sleep"),
            CalmReading(t + 2 * 86_400_000L, 80, 30, CalmReading.TAG_BEFORE, "breath_box_5"),
            CalmReading(t + 2 * 86_400_000L + 3 * 3_600_000L, 70, 30, CalmReading.TAG_AFTER, "breath_box_5"),   // too long after
            CalmReading(t + 3 * 86_400_000L, 75, 33)
        )
        val back = CalmLog.parse(CalmLog.serialize(list))
        assertEquals(list, back)
        val c = CalmLog.changes(back)
        assertEquals(2, c.size)
        assertEquals(10, c[0].bpmDrop)
        assertTrue(c.all { it.calmer })
        val most = CalmLog.whatCalmsMost(c)
        assertEquals("psalm23_sleep", most.single().sessionId)
        assertEquals(8.5, most.single().avgBpmDrop, 1e-9)
        assertNull(CalmLog.openBefore(back, "psalm23_sleep", t + 86_400_000 + 20 * 60_000))
        assertNotNull(CalmLog.openBefore(back + CalmReading(t + 5 * 86_400_000L, 80, 30, CalmReading.TAG_BEFORE, "x"), "x", t + 5 * 86_400_000L + 60_000))
        assertTrue(CalmLog.parse("nonsense").isEmpty())
        assertFalse(CalmChange("x", 70, 72, 40, 40, 0).calmer)
    }
}
