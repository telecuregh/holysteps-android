package com.holysteps.app.logic

import com.holysteps.app.audio.*
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.math.abs

class HymnTest {
    private fun score(h: Hymn) = parseScore(h.notation, h.key)

    @Test fun parsesPitchesLengthsAndKeySignatures() {
        val s = parseScore("C12 d6 ^F6 z12 _B12 =F12 G,12 c'12", "G")
        assertEquals(listOf(60, 74, 66, 70, 65, 55, 84), s.notes.map { it.midi })    // F is sharp in G, but ^F/=F override
        assertEquals(listOf(0, 12, 18, 36, 48, 60, 72), s.notes.map { it.startTick })
        assertEquals(84, s.totalTicks)
        // Key signature flats apply to plain letters.
        assertEquals(listOf(70, 63, 68), parseScore("B12 E12 A12", "Eb").notes.map { it.midi })
        assertEquals(listOf(61, 66), parseScore("C12 F12", "D").notes.map { it.midi })
    }

    @Test fun tiedNotesJoinAcrossBarLines() {
        val s = parseScore("d36- | d12 z12 B12", "G")
        assertEquals(2, s.notes.size)                               // the held D and the B (the rest is not a note)
        assertEquals(48, s.notes[0].lengthTicks)
        assertEquals(listOf(0, 36), s.bars.map { it.startTick })     // the bar line still falls where it was written
        assertEquals(1, s.bars[1].notes.size)
    }

    @Test fun refusesNotationItDoesNotUnderstand() {
        listOf("H12", "C", "C0", "z", "C12x", "^12").forEach {
            try { parseScore(it, "C"); throw AssertionError("'$it' should be refused") } catch (_: IllegalArgumentException) { }
        }
        try { parseScore("C12", "F#"); throw AssertionError() } catch (_: IllegalArgumentException) { }
    }

    @Test fun everyHymnIsWellFormed() {
        assertTrue(HYMNS.size >= 4)
        assertEquals(HYMNS.size, HYMNS.map { it.id }.toSet().size)
        for (h in HYMNS) {
            val s = score(h)
            assertTrue("${h.id} has notes", s.notes.size > 20)
            // Every full bar adds up to the same length (a short first bar is a pickup, the last may be short).
            val full = s.bars.drop(1).dropLast(1).map { it.endTick - it.startTick }.toSet()
            assertEquals("${h.id} has bars of different lengths: $full", 1, full.size)
            val barLen = full.first()
            assertTrue("${h.id} pickup too long", s.bars.first().let { it.endTick - it.startTick } <= barLen)
            assertTrue("${h.id} last bar too long", s.bars.last().let { it.endTick - it.startTick } <= barLen * 2)
            // A singable range: within an octave and a fifth.
            val lo = s.notes.minOf { it.midi }; val hi = s.notes.maxOf { it.midi }
            assertTrue("${h.id} range $lo..$hi", hi - lo <= 19 && lo >= 55 && hi <= 80)
            // Hymns end on the tonic.
            assertEquals("${h.id} should end on its tonic", tonicPitchClass(h.key), s.notes.last().midi % 12)
            assertTrue(h.blurb.isNotBlank() && h.title.isNotBlank() && h.bpm in 40..140)
        }
    }

    @Test fun knownMelodiesStartAndEndAsExpected() {
        val grace = score(hymnById("amazing_grace")!!)
        assertEquals(listOf(62, 67, 71, 67, 71, 69, 67, 64, 62), grace.notes.take(9).map { it.midi })   // D G B G B A G E D
        val joy = score(hymnById("joy_to_the_world")!!)
        assertEquals(listOf(74, 73, 71, 69, 67, 66, 64, 62), joy.notes.take(8).map { it.midi })        // the falling scale
        val ode = score(hymnById("ode_to_joy")!!)
        assertEquals(listOf(66, 66, 67, 69, 69, 67, 66, 64, 62), ode.notes.take(9).map { it.midi })
        val eventide = score(hymnById("abide_with_me")!!)
        assertEquals(listOf(67, 67, 65, 63, 70), eventide.notes.take(5).map { it.midi })               // G G F Eb Bb
    }

    @Test fun chordsFollowTheMelodyAndRestOnTheTonic() {
        val h = hymnById("amazing_grace")!!
        val s = score(h)
        val chords = arrange(s, h.key)
        // The pickup shares the first bar's chord, and every bar after has one.
        assertEquals(s.bars.size - 1, chords.size)
        assertEquals(0, chords.first().startTick)
        // Contiguous, covering the tune.
        chords.zipWithNext().forEach { (a, b) -> assertEquals(a.endTick, b.startTick) }
        assertEquals(s.totalTicks, chords.last().endTick)
        // Opening and closing chords are G major.
        assertEquals(7, chords.first().rootPc); assertFalse(chords.first().minor)
        assertEquals(7, chords.last().rootPc); assertFalse(chords.last().minor)
        // Most notes belong to the chord under them.
        var inChord = 0
        for (n in s.notes) {
            val c = chords.first { n.startTick >= it.startTick && n.startTick < it.endTick }
            if (n.midi % 12 in c.pitchClasses) inChord++
        }
        assertTrue("only $inChord of ${s.notes.size} notes fit their chord", inChord >= s.notes.size * 0.8)
    }

    @Test fun everyHymnIsArrangedInItsOwnKeyOnly() {
        for (h in HYMNS) {
            val inKey = (0..6).map { (tonicPitchClass(h.key) + intArrayOf(0, 2, 4, 5, 7, 9, 11)[it]) % 12 }.toSet()
            arrange(score(h), h.key).forEach { c -> assertTrue("${h.id}: ${c.pitchClasses.toList()}", c.pitchClasses.all { it in inKey }) }
        }
    }

    @Test fun aHymnRendersToQuietCleanAudio() {
        val h = hymnById("ode_to_joy")!!
        val samples = renderHymnSamples(h)
        assertEquals((hymnSeconds(h) * HYMN_SAMPLE_RATE).toInt().toDouble(), samples.size.toDouble(), 5.0)
        val peak = samples.maxOf { abs(it) }
        assertTrue("peak $peak", peak in 0.5f..0.9f)
        assertTrue("not silent", samples.count { abs(it) > 0.05f } > samples.size / 4)
        assertTrue("starts and ends silent so it never clicks", abs(samples.first()) < 0.01f && abs(samples.last()) < 0.01f)
        assertFalse(samples.any { it.isNaN() || it.isInfinite() })
        // Deterministic: the same hymn always renders the same.
        assertTrue(samples.contentEquals(renderHymnSamples(h)))
    }

    @Test fun theTuneIsAudibleAtItsPitch() {
        // A single sustained note: the strongest frequency should be the note's pitch (D4 = 293.7 Hz).
        val h = Hymn("t", "t", "t", "t", "1800", "D", 60, "t", "D48")
        val s = renderHymnSamples(h)
        val sr = HYMN_SAMPLE_RATE
        // Correlate against candidate sines over a one-second window in the middle.
        fun power(hz: Double): Double {
            var re = 0.0; var im = 0.0
            for (i in sr until 2 * sr) { val t = i / sr.toDouble(); re += s[i] * kotlin.math.cos(2 * Math.PI * hz * t); im += s[i] * kotlin.math.sin(2 * Math.PI * hz * t) }
            return re * re + im * im
        }
        assertTrue(power(293.66) > power(261.63) * 3)
        assertTrue(power(293.66) > power(329.63) * 3)
    }

    @Test fun wavFilesHaveAProperHeader() {
        val out = ByteArrayOutputStream()
        val samples = FloatArray(1000) { (it % 50) / 100f }
        writeWav(out, samples)
        val b = out.toByteArray()
        assertEquals(44 + 2000, b.size)
        assertEquals("RIFF", String(b, 0, 4)); assertEquals("WAVE", String(b, 8, 4)); assertEquals("data", String(b, 36, 4))
        val bb = java.nio.ByteBuffer.wrap(b).order(java.nio.ByteOrder.LITTLE_ENDIAN)
        assertEquals(2036, bb.getInt(4)); assertEquals(HYMN_SAMPLE_RATE, bb.getInt(24)); assertEquals(2000, bb.getInt(40))
    }
}
