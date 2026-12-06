package com.holysteps.app.logic

import com.holysteps.app.data.NightSession
import com.holysteps.app.data.SleepSounds
import com.holysteps.app.data.SleepSounds.Frame
import com.holysteps.app.data.SleepSounds.Kind
import org.junit.Assert.*
import org.junit.Test

/** Overnight sound detection: adaptive floor, event kinds (snore/talk/loud/cough), event log, battery saver, autoListen. */
class SleepSoundDetectionTest {
    private val quiet = Frame(-60.0, 0.05, 0.5)
    private val cough = Frame(-30.0, 0.25, 0.3)
    private val snore = Frame(-40.0, 0.03, 0.85)
    private val bang = Frame(-25.0, 0.15, 0.5)        // 35 dB over a -60 floor
    private val rustle = Frame(-47.0, 0.15, 0.5)      // 13 dB over the floor, steady

    private class Feeder(start: Long = 0L, tracking: SleepSounds.Tracking = SleepSounds.Tracking()) {
        val d = SleepSounds.Detector(start, tracking)
        var t = start
        fun play(f: Frame, frames: Int) = repeat(frames) { d.feed(t, f); t += SleepSounds.FRAME_MS }
        fun events() = d.events.toList()
    }

    /** Speech-like: mid pitch, alternating syllable loudness (7 dB swings), for [frames] tenths of a second. */
    private fun Feeder.talk(frames: Int, loud: Double = -35.0, soft: Double = -42.0) = repeat(frames) { i ->
        d.feed(t, Frame(if (i % 2 == 0) loud else soft, 0.12, 0.45)); t += SleepSounds.FRAME_MS
    }

    @Test fun quietRoomLogsNothing() {
        val f = Feeder(); f.play(quiet, 6000)
        val n = f.d.finish(f.t)
        assertTrue(f.events().isEmpty())
        assertEquals(0, n.noises); assertEquals(0, n.talks); assertTrue(n.log.isEmpty())
    }

    @Test fun floorAdaptsToASteadyFanSoItIsNotAnEndlessEvent() {
        val f = Feeder()
        f.play(quiet, 50)
        // A fan comes on 8 dB above the room and stays: under the open threshold, so the floor rises to meet it.
        f.play(Frame(-52.0, 0.1, 0.5), 3000)
        assertEquals(-52.0, f.d.floorDb, 0.5)
        // Snoring then stands out from the new, higher floor.
        repeat(10) { f.play(Frame(-38.0, 0.03, 0.85), 10); f.play(Frame(-52.0, 0.1, 0.5), 30) }
        val n = f.d.finish(f.t)
        assertTrue("snores ${n.snores}", n.snores >= 8)
    }

    @Test fun floorFollowsQuietDownImmediately() {
        val f = Feeder()
        f.play(Frame(-45.0, 0.1, 0.5), 10)
        f.play(Frame(-65.0, 0.1, 0.5), 1)
        assertEquals(-65.0, f.d.floorDb, 0.01)
    }

    @Test fun detectsSleepTalkingAsOneEvent() {
        val f = Feeder(); f.play(quiet, 100)
        f.talk(20); f.play(quiet, 5); f.talk(15)        // two phrases with a half-second pause: one bit of talking
        f.play(quiet, 300)
        val n = f.d.finish(f.t)
        assertEquals(1, n.talks)
        val e = n.log.single()
        assertEquals(Kind.TALK, e.kind)
        assertEquals(10_000L, e.atMs)
        assertEquals(4_000, e.durationMs)
        assertEquals(0, n.coughs); assertEquals(0, n.snores)
    }

    @Test fun talkingIsCountedOnceItStopsEvenBeforeTheNightEnds() {
        val f = Feeder(); f.play(quiet, 100); f.talk(20); f.play(quiet, 50)
        assertEquals(listOf(Kind.TALK), f.events().map { it.kind })
    }

    @Test fun aBriefMurmurIsANoiseNotTalking() {
        // Half a second, softly (a louder, sudden half second has the shape of a cough).
        val f = Feeder(); f.play(quiet, 100); f.talk(5, loud = -46.0, soft = -51.0); f.play(quiet, 300)
        val n = f.d.finish(f.t)
        assertEquals(0, n.talks); assertEquals(1, n.noises)
    }

    @Test fun talkingNotCountedWhenSwitchedOff() {
        val f = Feeder(tracking = SleepSounds.Tracking(talking = false)); f.play(quiet, 100); f.talk(30); f.play(quiet, 300)
        val n = f.d.finish(f.t)
        assertEquals(0, n.talks); assertFalse(n.countedTalking); assertTrue(n.log.isEmpty())
    }

    @Test fun loudNoiseIsLoggedAndSmallOnesOnlyCounted() {
        val f = Feeder(); f.play(quiet, 100)
        f.play(bang, 15); f.play(quiet, 100)            // a door slam: 1.5 s, 35 dB over the floor
        f.play(rustle, 15); f.play(quiet, 100)          // a rustle: counted, not listed
        val n = f.d.finish(f.t)
        assertEquals(1, n.loudNoises)
        assertEquals(2, n.noises)
        assertEquals(listOf(Kind.LOUD), n.log.map { it.kind })
        assertEquals(35.0, n.log[0].peakOverFloorDb, 1.01)     // the floor creeps up slowly in a quiet room
        assertEquals(-60.0, n.log[0].floorDb, 1.01)
    }

    @Test fun aClickIsTooShortToCount() {
        val f = Feeder(); f.play(quiet, 100); f.play(rustle, 1); f.play(quiet, 100)
        assertTrue(f.d.finish(f.t).let { it.noises == 0 && it.log.isEmpty() })
    }

    @Test fun anEventNeedsToRiseAboveTheOpenThreshold() {
        val f = Feeder(); f.play(quiet, 100)
        f.play(Frame(-51.0, 0.15, 0.5), 20)             // 9 dB over: below OPEN_DB
        assertTrue(f.events().isEmpty())
    }

    @Test fun pauseClosesAnOpenSoundForTheBatterySaver() {
        val f = Feeder(); f.play(quiet, 100); f.play(bang, 5)
        f.d.pause(f.t)
        f.t += 30_000
        f.play(quiet, 50)
        assertEquals(1, f.events().size)
        assertEquals(500, f.events()[0].durationMs)
    }

    @Test fun snoringIsOneStretchInTheLog() {
        val f = Feeder(); f.play(quiet, 100)
        repeat(30) { f.play(snore, 10); f.play(quiet, 30) }   // 2 minutes, a snore every 4 s
        f.play(quiet, 6000)                                    // 10 quiet minutes
        repeat(10) { f.play(snore, 10); f.play(quiet, 30) }
        val n = f.d.finish(f.t)
        assertTrue(n.snores >= 35)
        val stretches = n.log.filter { it.kind == Kind.SNORE }
        assertEquals(2, stretches.size)
        assertTrue(stretches[0].durationMs in 110_000..125_000)
    }

    @Test fun eventLogIsChronologicalAndCappedKeepingTheLoudest() {
        val many = (0 until SleepSounds.MAX_LOG + 50).map { i -> SleepSounds.Event(Kind.LOUD, i * 120_000L, 500, (i % 40).toDouble()) }
        val log = SleepSounds.eventLog(many.shuffled(java.util.Random(1)))
        assertEquals(SleepSounds.MAX_LOG, log.size)
        assertEquals(log.sortedBy { it.atMs }, log)
        assertTrue(log.minOf { it.peakOverFloorDb } >= 5.0)
        assertTrue(SleepSounds.eventLog(listOf(SleepSounds.Event(Kind.NOISE, 0, 300, 12.0))).isEmpty())
    }

    @Test fun eventLogSurvivesSavingAndLoading() {
        val f = Feeder(start = 1_700_000_000_000L); f.play(quiet, 100); f.talk(20); f.play(quiet, 100); f.play(bang, 15)
        f.play(quiet, 60 * 10 * 61)                      // a bit over an hour
        val n = f.d.finish(f.t)
        assertEquals(2, n.log.size)
        val back = SleepSounds.parse(SleepSounds.serialize(listOf(n))).single()
        assertEquals(n, back)
    }

    @Test fun olderSavedNightsStillLoad() {
        val old = """[{"s":1000,"e":3601000,"c":2,"sn":5,"n":3,"st":0,"h":60,"cm":[1],"ml":[0,1],"tc":true,"ts":true}]"""
        val n = SleepSounds.parse(old).single()
        assertEquals(0, n.talks); assertTrue(n.log.isEmpty()); assertTrue(n.countedTalking)
        assertTrue(SleepSounds.parse("""[{"s":1,"e":9,"lg":[["NOPE",0,1,1,1],["COUGH",-5,1,1,1],["TALK",3,1200,14,-55]]}]""").single().log.size == 1)
    }

    @Test fun ownNarrationNeverBecomesTalking() {
        val f = Feeder(); f.play(quiet, 50)
        repeat(40) { i -> f.d.feed(f.t, Frame(if (i % 2 == 0) -35.0 else -42.0, 0.12, 0.45), ownAudioPlaying = true); f.t += 100 }
        assertEquals(0, f.d.finish(f.t).talks)
    }

    @Test fun batterySaverListensFullyWhenChargingEarlyOrAfterASound() {
        val start = 0L
        val late = 3 * 3_600_000L
        val onWindow = late                               // start of a minute: in the on half
        val offWindow = late + 45_000                     // second half of the minute
        assertTrue(SleepSounds.listenNow(offWindow, start, lastSoundMs = 0, charging = true))
        assertTrue(SleepSounds.listenNow(20 * 60_000L + 45_000, start, 0, charging = false))     // first half hour
        assertTrue(SleepSounds.listenNow(offWindow, start, lastSoundMs = late - 5 * 60_000L, charging = false))
        assertTrue(SleepSounds.listenNow(onWindow, start, 0, charging = false))
        assertFalse(SleepSounds.listenNow(offWindow, start, 0, charging = false))
        // Over a quiet hour on battery, it listens about half the time.
        val on = (0 until 3600).count { s -> SleepSounds.listenNow(late + s * 1000L, start, 0, false) }
        assertEquals(1800, on)
    }

    @Test fun autoListenStartsOnlyWhenOnAllowedAtNightAndNotAlreadyListening() {
        assertTrue(NightSession.shouldAutoListen(enabled = true, micAllowed = true, alreadyListening = false, isNight = true))
        assertFalse(NightSession.shouldAutoListen(false, true, false, true))
        assertFalse(NightSession.shouldAutoListen(true, false, false, true))
        assertFalse(NightSession.shouldAutoListen(true, true, true, true))
        assertFalse(NightSession.shouldAutoListen(true, true, false, false))
    }

    @Test fun trackingKeepsLoudNoisesAlways() {
        val off = SleepSounds.Tracking(coughs = false, snoring = false, wheezing = false, talking = false)
        assertTrue(off.keeps(Kind.LOUD)); assertTrue(off.keeps(Kind.NOISE)); assertFalse(off.keeps(Kind.TALK))
    }
}
