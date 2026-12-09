package com.holysteps.app

import com.holysteps.app.data.SleepSounds
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class SleepSoundsTest {
    private val quiet = SleepSounds.Frame(-60.0, 0.05, 0.5)
    private fun cough() = SleepSounds.Frame(-30.0, 0.25, 0.3)
    private fun snore() = SleepSounds.Frame(-40.0, 0.03, 0.85)

    @Test fun frameOfLowToneIsLowAndQuietIsQuiet() {
        val n = SleepSounds.FRAME_SAMPLES
        val low = ShortArray(n) { (8000 * sin(2 * PI * 120 * it / SleepSounds.SAMPLE_RATE)).toInt().toShort() }
        val high = ShortArray(n) { (8000 * sin(2 * PI * 4000 * it / SleepSounds.SAMPLE_RATE)).toInt().toShort() }
        val fl = SleepSounds.frameOf(low); val fh = SleepSounds.frameOf(high)
        assertTrue(fl.lowRatio > 0.8); assertTrue(fh.lowRatio < 0.2)
        assertTrue(fh.zcr > fl.zcr)
        assertEquals(-100.0, SleepSounds.frameOf(ShortArray(n)).db, 0.01)
    }

    @Test fun countsCoughsAndRhythmicSnoresButNotASingleRumble() {
        val start = 1_000_000L
        val d = SleepSounds.Detector(start)
        var t = start
        fun play(f: SleepSounds.Frame, frames: Int) = repeat(frames) { d.feed(t, f); t += 100 }
        play(quiet, 100)
        repeat(3) { play(cough(), 3); play(quiet, 50) }
        // One lonely low rumble: a noise, not a snore.
        play(snore(), 8); play(quiet, 300)
        // Snoring: every 4 seconds for a minute.
        repeat(15) { play(snore(), 10); play(quiet, 30) }
        play(quiet, 60 * 10 * 25)   // 25 quiet minutes
        val night = d.finish(t)
        assertEquals(3, night.coughs)
        assertTrue("snore minutes ${night.snoreMinutes}", night.snoreMinutes in 1..2)
        assertTrue(night.noises >= 1)
        assertNotNull(night.settledAtMs)
    }

    /**
     * Patent design-around P3 (Hyfe US 12,004,851): whether a sound is a cough never depends on how its energy is
     * spread across frequencies, and each event lasts as long as the sound does (no fixed-length snippet).
     */
    @Test fun coughRuleIgnoresTheLowFrequencyShareAndEventsKeepTheirOwnLength() {
        fun night(low: Double): SleepSounds.Night {
            val start = 5_000_000L
            val d = SleepSounds.Detector(start)
            var t = start
            fun play(f: SleepSounds.Frame, frames: Int) = repeat(frames) { d.feed(t, f); t += 100 }
            play(quiet, 100)
            listOf(2, 4, 7).forEach { frames -> play(SleepSounds.Frame(-30.0, 0.25, low), frames); play(quiet, 50) }
            play(quiet, 600)
            return d.finish(t)
        }
        val boomy = night(low = 0.95); val hissy = night(low = 0.05); val usual = night(low = 0.3)
        assertEquals(3, boomy.coughs); assertEquals(3, hissy.coughs); assertEquals(3, usual.coughs)
        assertEquals(usual.log, boomy.log)
        // Variable length: each cough is as long as the sound was (200, 400 and 700 ms), not a fixed clip.
        assertEquals(listOf(200, 400, 700), usual.log.filter { it.kind == SleepSounds.Kind.COUGH }.map { it.durationMs })
        // The rule is the time-domain shape alone.
        assertTrue(SleepSounds.isCough(durationMs = 300, attackMs = 0, peakOverFloorDb = 20.0, zcr = 0.25))
        assertFalse("too long", SleepSounds.isCough(1_100, 0, 20.0, 0.25))
        assertFalse("too slow to peak", SleepSounds.isCough(600, 300, 20.0, 0.25))
        assertFalse("too soft", SleepSounds.isCough(300, 0, 12.0, 0.25))
        assertFalse("snore-like hum", SleepSounds.isCough(300, 0, 20.0, 0.09))
    }

    @Test fun shortSuddenSnoresAreNeverCoughs() {
        val start = 0L
        val d = SleepSounds.Detector(start)
        var t = start
        fun play(f: SleepSounds.Frame, frames: Int) = repeat(frames) { d.feed(t, f); t += 100 }
        play(quiet, 100)
        // Loud, short, sudden rumbles with a snore's low zero-crossing rate, every 4 seconds.
        repeat(10) { play(SleepSounds.Frame(-30.0, 0.09, 0.9), 4); play(quiet, 36) }
        val night = d.finish(t)
        assertEquals(0, night.coughs)
        assertTrue(night.snores >= 8)
    }

    @Test fun ownNarrationIsIgnored() {
        val d = SleepSounds.Detector(0L)
        var t = 0L
        repeat(50) { d.feed(t, quiet); t += 100 }
        repeat(5) { repeat(3) { d.feed(t, cough(), ownAudioPlaying = true); t += 100 }; repeat(20) { d.feed(t, quiet, true); t += 100 } }
        assertEquals(0, d.finish(t).coughs)
    }

    @Test fun roundTripsAndNotes() {
        val base = 1_700_000_000_000L
        val nights = (0 until 6).map { i ->
            SleepSounds.Night(base + i * 86_400_000L, base + i * 86_400_000L + 7 * 3_600_000L, if (i == 5) 20 else 2, 10, 4,
                base + i * 86_400_000L + 1_800_000L, 420, listOf(5, 9), List(420) { it % 30 })
        }
        val back = SleepSounds.parse(SleepSounds.serialize(nights))
        assertEquals(nights, back)
        val notes = SleepSounds.notes(back)
        assertTrue(notes.lines.any { it.contains("coughed more than usual") })
        assertNull(notes.seeDoctor)
        assertTrue(SleepSounds.parse("garbage").isEmpty())
    }

    @Test fun switchedOffSoundsAreNotCountedAtAllAndNightsRememberIt() {
        val s = 1_800_000_000_000L
        val ev = listOf(SleepSounds.Event(SleepSounds.Kind.COUGH, s + 60_000, 300, 20.0),
            SleepSounds.Event(SleepSounds.Kind.SNORE, s + 120_000, 900, 12.0),
            SleepSounds.Event(SleepSounds.Kind.NOISE, s + 180_000, 500, 12.0))
        val noCough = SleepSounds.summarize(s, s + 7 * 3_600_000L, ev, emptyList(), 0L, SleepSounds.Tracking(coughs = false))
        assertEquals(0, noCough.coughs); assertEquals(1, noCough.snoreMinutes); assertEquals(1, noCough.noises)   // not moved to "other sounds"
        assertTrue(noCough.coughMinutes.isEmpty()); assertFalse(noCough.countedCoughs); assertTrue(noCough.countedSnoring)
        val back = SleepSounds.parse(SleepSounds.serialize(listOf(noCough))).single()
        assertFalse(back.countedCoughs); assertTrue(back.countedSnoring)
        assertTrue("older nights counted both", SleepSounds.parse("""[{"s":$s,"e":${s + 7 * 3_600_000L},"c":2}]""").single().let { it.countedCoughs && it.countedSnoring })
        // A night that didn't count coughs is never compared as "fewer coughs than usual".
        val usual = List(4) { SleepSounds.summarize(s, s + 7 * 3_600_000L, List(10) { ev[0] }, emptyList(), 0L) }
        assertTrue(SleepSounds.notes(usual + noCough).lines.none { it.contains("ough") })
    }
}
