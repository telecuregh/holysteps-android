package com.holysteps.app.audio

import java.io.OutputStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

// ═══════════════════════════════════════════════════════════════════════════════
// Plays a hymn with three soft voices and a little room: a harp-like voice for the tune, an organ-like pad for the
// chord, and a low note under it. All of it is generated, so there is nothing to download or license. Pure Kotlin
// (no Android), so it is tested offline and renders in about a second on a phone.
// ═══════════════════════════════════════════════════════════════════════════════

const val HYMN_SAMPLE_RATE = 22_050

private fun midiToHz(m: Int): Double = 440.0 * 2.0.pow((m - 69) / 12.0)

/** A sine oscillator that needs one multiply per sample instead of a sin() call. */
private class Osc(hz: Double, sampleRate: Int, phase: Double = 0.0) {
    private val c = 2.0 * cos(2.0 * PI * hz / sampleRate)
    private var y1 = sin(phase - 2.0 * PI * hz / sampleRate)
    private var y2 = sin(phase - 4.0 * PI * hz / sampleRate)
    fun next(): Double { val y = c * y1 - y2; y2 = y1; y1 = y; return y }
}

/** Adds a harp-like note to [out]: bright at first, softening as it rings. */
private fun addTune(out: FloatArray, midi: Int, start: Int, lengthSamples: Int, sr: Int, level: Double) {
    val hz = midiToHz(midi)
    val partials = doubleArrayOf(1.0, 2.0, 3.0, 4.0, 5.0)
    val amps = doubleArrayOf(1.0, 0.42, 0.20, 0.09, 0.04)
    val taus = doubleArrayOf(2.4, 1.3, 0.8, 0.5, 0.3)              // seconds: higher partials fade faster
    val tail = (sr * 0.35).toInt()                                    // ring on after the note ends
    val total = lengthSamples + tail
    val oscs = Array(partials.size) { Osc(hz * partials[it], sr) }
    val k = DoubleArray(partials.size) { exp(-1.0 / (taus[it] * sr)) }
    val env = DoubleArray(partials.size) { amps[it] }
    val attack = (sr * 0.012).toInt().coerceAtLeast(1)
    for (i in 0 until total) {
        val idx = start + i
        if (idx >= out.size) break
        var s = 0.0
        for (p in partials.indices) { s += oscs[p].next() * env[p]; env[p] *= k[p] }
        val a = if (i < attack) i / attack.toDouble() else 1.0
        // After the written length the note is damped quickly, like lifting a finger.
        val r = if (i < lengthSamples) 1.0 else exp(-(i - lengthSamples) / (0.09 * sr))
        out[idx] += (s * a * r * level).toFloat()
    }
}

/** Adds a soft organ-like note held for [lengthSamples] plus a gentle release. */
private fun addPad(out: FloatArray, midi: Int, start: Int, lengthSamples: Int, sr: Int, level: Double, attackSec: Double, releaseSec: Double) {
    val hz = midiToHz(midi)
    val amps = doubleArrayOf(1.0, 0.45, 0.2, 0.08)
    val oscs = Array(amps.size * 2) { j ->
        val p = j / 2 + 1
        val detune = if (j % 2 == 0) 1.0008 else 0.9992              // two slightly different pitches make it shimmer
        Osc(hz * p * detune, sr, phase = j * 0.7)
    }
    val attack = (sr * attackSec).toInt().coerceAtLeast(1)
    val release = (sr * releaseSec).toInt().coerceAtLeast(1)
    val total = lengthSamples + release
    for (i in 0 until total) {
        val idx = start + i
        if (idx >= out.size) break
        var s = 0.0
        for (j in oscs.indices) s += oscs[j].next() * amps[j / 2]
        val a = if (i < attack) i / attack.toDouble() else 1.0
        val r = if (i < lengthSamples) 1.0 else 1.0 - (i - lengthSamples) / release.toDouble()
        out[idx] += (s * 0.5 * a * r * level).toFloat()
    }
}

/** A small, fixed room: parallel combs into two all-passes. Deterministic, so a hymn always renders the same. */
private fun addRoom(dry: FloatArray, sr: Int, wet: Double): FloatArray {
    val combMs = doubleArrayOf(29.7, 37.1, 41.1, 43.7)
    val combFb = doubleArrayOf(0.80, 0.78, 0.76, 0.74)
    val out = FloatArray(dry.size)
    val acc = FloatArray(dry.size)
    for (c in combMs.indices) {
        val d = (combMs[c] * sr / 1000).toInt()
        val buf = FloatArray(d)
        var p = 0
        val fb = combFb[c].toFloat()
        for (i in dry.indices) {
            val y = buf[p]
            buf[p] = dry[i] + y * fb
            p = if (p + 1 == d) 0 else p + 1
            acc[i] += y * 0.25f
        }
    }
    for ((delayMs, g) in listOf(5.0 to 0.7f, 1.7 to 0.7f)) {
        val d = (delayMs * sr / 1000).toInt()
        val buf = FloatArray(d)
        var p = 0
        for (i in acc.indices) {
            val x = acc[i]
            val y = buf[p]
            val v = -g * x + y
            buf[p] = x + g * v
            p = if (p + 1 == d) 0 else p + 1
            acc[i] = v
        }
    }
    for (i in dry.indices) out[i] = (dry[i] + acc[i] * wet.toFloat())
    return out
}

/** Renders [hymn] to mono samples in -1..1 at [HYMN_SAMPLE_RATE]. */
fun renderHymnSamples(hymn: Hymn): FloatArray {
    val sr = HYMN_SAMPLE_RATE
    val score = parseScore(hymn.notation, hymn.key)
    val chords = arrange(score, hymn.key)
    val samplesPerTick = sr * 60.0 / hymn.bpm / TICKS_PER_QUARTER
    val lead = (sr * 0.5).toInt()
    val tailRoom = (sr * 3.5).toInt()
    val n = lead + (score.totalTicks * samplesPerTick).toInt() + tailRoom
    val dry = FloatArray(n)

    for (note in score.notes) {
        val start = lead + (note.startTick * samplesPerTick).toInt()
        val len = (note.lengthTicks * samplesPerTick).toInt()
        // The tune sits a little above the chords; the closing note gets a gentle swell of extra ring.
        val last = note === score.notes.last()
        addTune(dry, note.midi, start, if (last) len + (sr * 1.2).toInt() else len, sr, 0.30)
    }
    for ((i, chord) in chords.withIndex()) {
        val start = lead + (chord.startTick * samplesPerTick).toInt()
        val end = lead + (chord.endTick * samplesPerTick).toInt()
        val isLast = i == chords.size - 1
        val len = (end - start) + if (isLast) (sr * 1.6).toInt() else (sr * 0.12).toInt()
        val root = 48 + ((chord.rootPc - 48 % 12) + 12) % 12                          // root in C3..B3
        val third = root + if (chord.minor) 3 else 4
        val fifth = root + 7
        for (m in intArrayOf(root, third, fifth)) addPad(dry, m, start, len, sr, 0.085, attackSec = 0.30, releaseSec = 0.45)
        val bass = 36 + ((chord.rootPc - 36 % 12) + 12) % 12                          // bass in C2..B2
        addPad(dry, bass, start, len, sr, 0.16, attackSec = 0.18, releaseSec = 0.5)
    }

    val wetMix = addRoom(dry, sr, wet = 0.30)
    var peak = 0f
    for (v in wetMix) peak = max(peak, abs(v))
    val gain = if (peak > 0f) 0.85f / peak else 1f
    // Fade the very start and end so a looped or queued hymn never clicks.
    val fadeIn = (sr * 0.02).toInt()
    val fadeOut = (sr * 0.4).toInt()
    for (i in wetMix.indices) {
        var g = gain
        if (i < fadeIn) g *= i / fadeIn.toFloat()
        val fromEnd = wetMix.size - 1 - i
        if (fromEnd < fadeOut) g *= fromEnd / fadeOut.toFloat()
        wetMix[i] *= g
    }
    return wetMix
}

/** The length in seconds of [hymn] as rendered. */
fun hymnSeconds(hymn: Hymn): Double {
    val score = parseScore(hymn.notation, hymn.key)
    return 0.5 + score.totalTicks * 60.0 / hymn.bpm / TICKS_PER_QUARTER + 3.5
}

/** Writes 16-bit mono PCM [samples] as a WAV file. */
fun writeWav(out: OutputStream, samples: FloatArray, sampleRate: Int = HYMN_SAMPLE_RATE) {
    val dataBytes = samples.size * 2
    val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray()).putInt(36 + dataBytes).put("WAVE".toByteArray())
    header.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(sampleRate).putInt(sampleRate * 2).putShort(2).putShort(16)
    header.put("data".toByteArray()).putInt(dataBytes)
    out.write(header.array())
    val chunk = java.nio.ByteBuffer.allocate(8192).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    for (v in samples) {
        if (chunk.remaining() < 2) { out.write(chunk.array(), 0, chunk.position()); chunk.clear() }
        chunk.putShort((v * 32_000f).toInt().coerceIn(-32_768, 32_767).toShort())
    }
    if (chunk.position() > 0) out.write(chunk.array(), 0, chunk.position())
    out.flush()
}
