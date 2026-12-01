package com.holysteps.app.logic

import com.holysteps.app.data.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class CalmCheckTest {
    /** A fingertip signal: a dip at each beat (blood arriving), slow drift, noise, and uneven frame times. */
    private fun signal(ibisMs: List<Double>, seconds: Int = 30, noise: Double = 0.15, seed: Int = 1): List<CalmSignal.Sample> {
        val r = Random(seed)
        val beats = ArrayList<Double>(); var t = 300.0; var k = 0
        while (t < seconds * 1000) { beats += t; t += ibisMs[k++ % ibisMs.size] }
        val out = ArrayList<CalmSignal.Sample>()
        var ms = 0.0
        while (ms < seconds * 1000) {
            var v = 180.0 + 4 * sin(ms / 4000.0)                                  // drift
            for (b in beats) { val d = (ms - b) / 90.0; if (d > -4 && d < 6) v -= 2.5 * exp(-d * d / 2) }
            v += (r.nextDouble() - 0.5) * 2 * noise
            out += CalmSignal.Sample(ms.toLong(), v)
            ms += 33.3 + (r.nextDouble() - 0.5) * 10                               // 25–38 ms between frames
        }
        return out
    }

    @Test fun readsTheHeartRate() {
        for (bpm in listOf(55, 72, 96, 130)) {
            val r = CalmSignal.analyze(signal(listOf(60_000.0 / bpm))) as? CalmSignal.Result.Reading
            assertNotNull("$bpm bpm", r)
            assertTrue("$bpm read as ${r!!.bpm}", kotlin.math.abs(r.bpm - bpm) <= 3)
            assertTrue(r.rmssdMs < 25)                                           // a metronome barely varies
        }
    }

    @Test fun readsTheVariation() {
        val r = CalmSignal.analyze(signal(listOf(800.0, 880.0))) as CalmSignal.Result.Reading
        assertTrue("bpm ${r.bpm}", r.bpm in 68..78)
        assertTrue("rmssd ${r.rmssdMs}", r.rmssdMs in 60..100)                   // alternating 80 ms apart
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
