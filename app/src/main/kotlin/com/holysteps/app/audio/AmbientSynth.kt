package com.holysteps.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Process
import com.holysteps.app.data.Soundscape
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Live, procedurally generated ambience for the Audio Sanctuary — rain, ocean,
 * a forest stream, a summer night, or a warm sanctuary pad — plus bells and
 * soft breath chimes mixed on top.
 *
 * Everything is synthesized in real time on one audio thread (22.05 kHz mono,
 * 16-bit), so there are no audio files to license or download, the APK stays
 * small, and a soundscape never loops audibly. Changing soundscape crossfades;
 * volume changes are ramped so nothing clicks.
 */
/** One-pole low-pass coefficient for a cutoff of [fc] Hz. */
private fun lpCoef(fc: Float, sr: Int): Float = (1.0 - kotlin.math.exp(-2.0 * PI * fc / sr)).toFloat()

class AmbientSynth {

    enum class Chime { BELL, SOFT, LOW }

    private val sampleRate = 22_050
    private val block = 1_024

    @Volatile private var target: Soundscape = Soundscape.NONE
    @Volatile private var targetVolume = 0.08f
    @Volatile private var running = false
    @Volatile private var fadeOutSamples = 0
    @Volatile private var fadeOutRemaining = -1
    /** Bumped on every start/stop so a render thread that outlives stop() can never keep playing. */
    @Volatile private var generation = 0

    private var thread: Thread? = null
    private val chimeQueue = ConcurrentLinkedQueue<Chime>()

    val isRunning: Boolean get() = running

    fun start(soundscape: Soundscape, volume: Float) {
        target = soundscape
        targetVolume = volume.coerceIn(0f, 1f)
        fadeOutRemaining = -1
        if (running) return
        running = true
        val gen = ++generation
        thread = Thread({ renderLoop(gen) }, "SanctuaryAmbient").apply { start() }
    }

    fun setSoundscape(soundscape: Soundscape) { target = soundscape }

    fun setVolume(volume: Float) { targetVolume = volume.coerceIn(0f, 1f) }

    fun chime(kind: Chime) { if (running) chimeQueue.add(kind) }

    /** Fades everything to silence over [millis], then stops the thread. */
    fun fadeOutAndStop(millis: Long) {
        if (!running) return
        fadeOutSamples = (sampleRate * millis / 1000).toInt().coerceAtLeast(1)
        fadeOutRemaining = fadeOutSamples
    }

    fun stop() {
        running = false
        generation++
        thread?.let { runCatching { it.join(400) } }
        thread = null
        chimeQueue.clear()
    }

    // ── Render thread ─────────────────────────────────────────────────────────

    private fun renderLoop(gen: Int) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val minBuf = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(sampleRate)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(maxOf(minBuf, block * 4))
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (_: Exception) {
            if (gen == generation) running = false
            return
        }
        val out = ShortArray(block)
        val mix = FloatArray(block)
        var current = target
        var previous: Soundscape? = null
        var crossfade = 1f
        val gens = HashMap<Soundscape, Generator>()
        var volume = 0f
        val bells = ArrayList<Bell>()

        try {
            track.play()
            while (running && gen == generation) {
                if (target != current) {
                    previous = current; current = target; crossfade = 0f
                }
                val genNow = gens.getOrPut(current) { generatorFor(current) }
                val genPrev = previous?.let { gens.getOrPut(it) { generatorFor(it) } }
                while (true) {
                    val c = chimeQueue.poll() ?: break
                    bells += Bell.of(c, sampleRate)
                }
                for (i in 0 until block) {
                    // Ramp master volume (≈ 0.4 s to settle) and the soundscape crossfade (≈ 3 s).
                    volume += (targetVolume - volume) * 0.00025f
                    var s = genNow.next()
                    if (genPrev != null && crossfade < 1f) {
                        crossfade = (crossfade + 1f / (sampleRate * 3f)).coerceAtMost(1f)
                        s = s * crossfade + genPrev.next() * (1f - crossfade)
                        if (crossfade >= 1f) previous = null
                    }
                    var v = s * volume
                    if (bells.isNotEmpty()) {
                        var b = 0f
                        val it = bells.iterator()
                        while (it.hasNext()) { val bell = it.next(); b += bell.next(); if (bell.done) it.remove() }
                        v += b * 0.55f
                    }
                    if (fadeOutRemaining >= 0) {
                        v *= fadeOutRemaining.toFloat() / fadeOutSamples
                        fadeOutRemaining--
                        if (fadeOutRemaining <= 0) running = false
                    }
                    mix[i] = tanh(v * 1.1f) // soft limiter — never clips harshly
                }
                for (i in 0 until block) out[i] = (mix[i] * 32_000f).toInt().coerceIn(-32_768, 32_767).toShort()
                track.write(out, 0, block)
            }
        } catch (_: Exception) {
            // Audio device lost (e.g. output changed mid-write): stop quietly.
        } finally {
            if (gen == generation) running = false
            runCatching { track.pause(); track.flush() }
            runCatching { track.stop() }
            track.release()
        }
    }

    companion object {
        /** Renders [seconds] of a soundscape offline with the same generators and limiter
         *  used for playback (unit tests and previews). Samples are in [-1, 1]. */
        internal fun renderOffline(s: Soundscape, seconds: Int, volume: Float = 0.6f, chimeAtSecond: Int = -1): FloatArray {
            val synth = AmbientSynth()
            val g = synth.generatorFor(s)
            val sr = synth.sampleRate
            val bell = if (chimeAtSecond >= 0) Bell.of(Chime.BELL, sr) else null
            return FloatArray(sr * seconds) { i ->
                var v = g.next() * volume
                if (bell != null && i >= chimeAtSecond * sr && !bell.done) v += bell.next() * 0.55f
                tanh(v * 1.1f)
            }
        }
    }

    private fun generatorFor(s: Soundscape): Generator = when (s) {
        Soundscape.NONE -> Silence
        Soundscape.RAIN -> Rain(sampleRate)
        Soundscape.OCEAN -> Ocean(sampleRate)
        Soundscape.STREAM -> Stream(sampleRate)
        Soundscape.NIGHT -> Night(sampleRate)
        Soundscape.SANCTUARY -> Pad(sampleRate)
        Soundscape.WHITE_NOISE -> WhiteNoise(sampleRate)
        Soundscape.BROWN_NOISE -> BrownNoise(sampleRate)
        Soundscape.SHUSH -> Shush(sampleRate)
        Soundscape.HEARTBEAT -> Heartbeat(sampleRate)
        Soundscape.THUNDER -> Thunder(sampleRate)
        Soundscape.FIRE -> Fire(sampleRate)
        Soundscape.WIND -> Wind(sampleRate)
        Soundscape.FAN -> Fan(sampleRate)
        Soundscape.PINK_NOISE -> PinkNoise(sampleRate)
        Soundscape.TENT_RAIN -> TentRain(sampleRate)
    }

    // ── Generators ────────────────────────────────────────────────────────────

    private interface Generator { fun next(): Float }

    private object Silence : Generator { override fun next() = 0f }

    /** Fast xorshift white noise in [-1, 1). */
    private class Noise(seed: Int) {
        private var x = seed or 1
        fun white(): Float {
            x = x xor (x shl 13); x = x xor (x ushr 17); x = x xor (x shl 5)
            return (x and 0xFFFFFF) / 8_388_608f - 1f
        }
        // Paul Kellet's economy pink filter.
        private var b0 = 0f; private var b1 = 0f; private var b2 = 0f
        fun pink(): Float {
            val w = white()
            b0 = 0.99765f * b0 + w * 0.0990460f
            b1 = 0.96300f * b1 + w * 0.2965164f
            b2 = 0.57000f * b2 + w * 1.0526913f
            return (b0 + b1 + b2 + w * 0.1848f) * 0.18f
        }
        private var brown = 0f
        fun brown(): Float {
            brown = (brown + white() * 0.02f) * 0.998f
            return brown * 3.2f
        }
        fun chance(p: Float) = (white() + 1f) * 0.5f < p
        fun uniform(a: Float, b: Float) = a + (white() + 1f) * 0.5f * (b - a)
    }

    private class OnePoleLow(private var a: Float) { private var y = 0f; fun f(x: Float): Float { y += a * (x - y); return y } }
    private class OnePoleHigh(a: Float) { private val lp = OnePoleLow(a); fun f(x: Float) = x - lp.f(x) }

    /** Short decaying sine, used for droplets, bubbles and crickets. */
    private class Blip(val freq: Float, val glide: Float, val amp: Float, val decay: Float, sr: Int) {
        private var phase = 0f
        private var f = freq
        private var a = amp
        private val inc = (2 * PI / sr).toFloat()
        private val k = exp(-1f / (decay * sr))
        val done get() = a < 0.0005f
        fun next(): Float { phase += f * inc; f *= glide; a *= k; return sin(phase) * a }
    }

    // ── Baby sleep sounds: steady, no surprises, nothing that could startle ──

    /** Broadband noise with the harshest top end softened, like a fan or a white-noise machine. */
    private class WhiteNoise(sr: Int) : Generator {
        private val n = Noise(41)
        private val lp = OnePoleLow(lpCoef(6000f, sr))
        override fun next(): Float = lp.f(n.white()) * 0.42f
    }

    /** Deep, low noise (like a car ride or a hair dryer down the hall). */
    private class BrownNoise(sr: Int) : Generator {
        private val n = Noise(53)
        private val hp = OnePoleHigh(lpCoef(25f, sr))   // no DC drift
        override fun next(): Float = hp.f(n.brown()) * 0.55f + n.pink() * 0.05f
    }

    /** A soft "shhh" that rises and falls about once every 1.6 seconds, as a parent shushes. */
    private class Shush(private val sr: Int) : Generator {
        private val n = Noise(67)
        private val hp = OnePoleHigh(lpCoef(1500f, sr))
        private val lp = OnePoleLow(lpCoef(7000f, sr))
        private var t = 0
        override fun next(): Float {
            t++
            val phase = (t % (sr * 1.6f).toInt()) / (sr * 1.6f)
            val env = 0.35f + 0.65f * sin((PI * phase).toFloat()).let { it * it }
            return lp.f(hp.f(n.white())) * env * 0.75f + n.pink() * 0.04f
        }
    }

    /** A slow "lub-dub" at about 66 beats a minute over a quiet hum, like the sound in the womb. */
    private class Heartbeat(private val sr: Int) : Generator {
        private val n = Noise(79)
        private val bed = OnePoleLow(lpCoef(300f, sr))
        private val beat = (sr * 60f / 66f).toInt()
        private val inc = (2 * PI / sr).toFloat()
        private var t = 0
        private var phase = 0f
        override fun next(): Float {
            t++
            val pos = t % beat
            // "lub" at the start of the beat, a softer "dub" 0.28 s later.
            fun thump(start: Int, amp: Float): Float {
                val d = pos - start
                if (d < 0 || d > sr / 6) return 0f
                val x = d.toFloat() / sr
                return amp * exp(-x * 28f) * (1f - exp(-x * 400f))
            }
            val env = thump(0, 1f) + thump((sr * 0.28f).toInt(), 0.7f)
            phase += 55f * inc
            if (phase > 2 * PI) phase -= (2 * PI).toFloat()
            return sin(phase) * env * 0.8f + bed.f(n.brown()) * 0.25f
        }
    }

    // ── Sleep sounds for grown-ups: steady, with only slow, soft changes ──

    /** Rain with far-off thunder now and then: a slow, low roll with no sharp crack, so it soothes rather than startles. */
    private class Thunder(private val sr: Int) : Generator {
        private val rain = Rain(sr)
        private val n = Noise(97)
        private val roll = OnePoleLow(lpCoef(90f, sr))
        private val rollHp = OnePoleHigh(lpCoef(22f, sr))
        private var t = 0
        private var nextAt = sr * 12
        private var start = -1
        private var length = sr * 6
        override fun next(): Float {
            t++
            var s = rain.next() * 0.9f
            if (start < 0 && t >= nextAt) { start = t; length = (n.uniform(5f, 9f) * sr).toInt() }
            if (start >= 0) {
                val x = (t - start).toFloat() / length
                if (x >= 1f) { start = -1; nextAt = t + (n.uniform(25f, 60f) * sr).toInt() }
                else {
                    // Swells in over a second, rumbles, and dies away slowly; a few slow surges inside it.
                    val env = (if (x < 0.15f) x / 0.15f else exp(-(x - 0.15f) * 3.2f)) *
                        (0.7f + 0.3f * sin((x * 7f * PI).toFloat()))
                    s += rollHp.f(roll.f(n.brown())) * env * 2.4f
                }
            }
            return s
        }
    }

    /** A fireplace: a warm low roar with soft pops and crackles. */
    private class Fire(private val sr: Int) : Generator {
        private val n = Noise(101)
        private val roar = OnePoleLow(lpCoef(500f, sr))
        private val roarHp = OnePoleHigh(lpCoef(50f, sr))
        private val flicker = OnePoleLow(lpCoef(1.5f, sr))
        private val crackHp = OnePoleHigh(lpCoef(1200f, sr))
        private var crack = 0f
        private var crackAmp = 0f
        private val pops = ArrayList<Blip>()
        override fun next(): Float {
            val mod = 0.6f + 0.4f * abs(flicker.f(n.white() * 30f)).coerceAtMost(1f)
            var s = roarHp.f(roar.f(n.brown())) * 0.9f * mod
            // Crackles: short bursts of bright noise that die in a few milliseconds.
            if (crackAmp < 0.001f && n.chance(0.0009f)) crackAmp = n.uniform(0.08f, 0.25f)
            if (crackAmp > 0.0005f) { crack = crackHp.f(n.white()) * crackAmp; crackAmp *= 0.996f; s += crack }
            if (n.chance(0.00012f) && pops.size < 4) pops += Blip(n.uniform(180f, 420f), 0.9997f, n.uniform(0.08f, 0.16f), 0.02f, sr)
            if (pops.isNotEmpty()) {
                val it = pops.iterator()
                while (it.hasNext()) { val p = it.next(); s += p.next(); if (p.done) it.remove() }
            }
            return s * 0.8f
        }
    }

    /** Soft wind through trees: noise whose brightness and loudness rise and fall in slow gusts. */
    private class Wind(private val sr: Int) : Generator {
        private val n = Noise(107)
        private val gust = OnePoleLow(lpCoef(0.08f, sr))
        private val hp = OnePoleHigh(lpCoef(80f, sr))
        private var body = 0f
        private var cutoff = lpCoef(400f, sr)
        private var t = 0
        override fun next(): Float {
            t++
            val g = (0.5f + abs(gust.f(n.white() * 60f))).coerceIn(0.25f, 1.2f)
            if (t and 31 == 0) cutoff = lpCoef(250f + 900f * g, sr)
            body += cutoff * (n.pink() - body)
            return hp.f(body) * (0.5f + 0.9f * g) * 1.4f
        }
    }

    /** A box fan: steady airy noise with a gentle hum and the faint beat of the blades. */
    private class Fan(private val sr: Int) : Generator {
        private val n = Noise(109)
        private val air = OnePoleLow(lpCoef(2500f, sr))
        private val airHp = OnePoleHigh(lpCoef(120f, sr))
        private val inc = (2 * PI / sr).toFloat()
        private var hum = 0f
        private var blade = 0f
        override fun next(): Float {
            hum += 60f * inc; if (hum > 6.2831855f) hum -= 6.2831855f
            blade += 9f * inc; if (blade > 6.2831855f) blade -= 6.2831855f
            val beat = 0.88f + 0.12f * sin(blade)
            return airHp.f(air.f(n.white())) * 0.38f * beat + sin(hum) * 0.025f
        }
    }

    /** Pink noise: softer than white noise, even across low and high, a favorite for steady sleep. */
    private class PinkNoise(sr: Int) : Generator {
        private val n = Noise(113)
        private val hp = OnePoleHigh(lpCoef(30f, sr))
        override fun next(): Float = hp.f(n.pink()) * 1.1f
    }

    /** Rain pattering on a tent: lots of soft close taps over a hush. */
    private class TentRain(private val sr: Int) : Generator {
        private val n = Noise(127)
        private val hush = OnePoleLow(lpCoef(1800f, sr))
        private val hushHp = OnePoleHigh(lpCoef(200f, sr))
        private val taps = ArrayList<Blip>()
        override fun next(): Float {
            var s = hushHp.f(hush.f(n.pink())) * 0.45f
            if (n.chance(0.006f) && taps.size < 24) taps += Blip(n.uniform(700f, 1600f), 0.9995f, n.uniform(0.03f, 0.08f), n.uniform(0.003f, 0.008f), sr)
            if (taps.isNotEmpty()) {
                val it = taps.iterator()
                while (it.hasNext()) { val d = it.next(); s += d.next(); if (d.done) it.remove() }
            }
            return s * 0.85f
        }
    }

    private class Rain(private val sr: Int) : Generator {
        private val n = Noise(17)
        private val hp = OnePoleHigh(0.05f)
        private val lp = OnePoleLow(0.35f)
        private val rumble = OnePoleLow(0.004f)
        private val drops = ArrayList<Blip>()
        private var t = 0
        override fun next(): Float {
            t++
            // Steady hiss with a slow swell, plus a soft low rumble.
            val swell = 0.8f + 0.2f * sin(t * (2 * PI / (sr * 23.0)).toFloat())
            var s = lp.f(hp.f(n.pink())) * 0.9f * swell + rumble.f(n.white()) * 1.6f
            if (n.chance(0.0016f) && drops.size < 12) {
                drops += Blip(n.uniform(1800f, 4800f), 0.99992f, n.uniform(0.03f, 0.09f), n.uniform(0.004f, 0.012f), sr)
            }
            if (drops.isNotEmpty()) {
                val it = drops.iterator()
                while (it.hasNext()) { val d = it.next(); s += d.next(); if (d.done) it.remove() }
            }
            return s * 0.8f
        }
    }

    private class Ocean(private val sr: Int) : Generator {
        private val n = Noise(29)
        private val bodyLp = OnePoleLow(lpCoef(180f, sr))
        private val bodyHp = OnePoleHigh(lpCoef(40f, sr))      // no sub-bass rumble or DC drift
        private val washHp = OnePoleHigh(lpCoef(90f, sr))
        private var wash = 0f
        private var period = 10.5f * sr
        private var phase = 0f
        private var t = 0
        override fun next(): Float {
            t++
            phase += 1f / period
            if (phase >= 1f) { phase -= 1f; period = n.uniform(8.5f, 13f) * sr }
            // Asymmetric swell: slow build, faster break, long hiss as the wave draws back.
            val p = phase
            val env = if (p < 0.62f) (p / 0.62f).let { it * it } else exp(-(p - 0.62f) * 6f)
            // The wash is pink noise through a low-pass that opens as the wave breaks —
            // the "whoosh" — and closes as it draws back. Coefficient updated every 32 samples.
            if (t and 31 == 0) cutoff = lpCoef(260f + 2_800f * env * env, sr)
            wash += cutoff * (n.pink() - wash)
            val body = bodyHp.f(bodyLp.f(n.brown())) * (0.35f + 0.65f * env)
            return washHp.f(wash) * (0.25f + 1.0f * env) * 1.25f + body * 0.3f
        }
        private var cutoff = lpCoef(300f, sr)
    }

    private class Stream(private val sr: Int) : Generator {
        private val n = Noise(43)
        private val hp = OnePoleHigh(0.06f)
        private val lp = OnePoleLow(0.22f)
        private val flutter = OnePoleLow(0.0009f)
        private val bubbles = ArrayList<Blip>()
        override fun next(): Float {
            val mod = 0.55f + 0.45f * abs(flutter.f(n.white() * 40f)).coerceAtMost(1f)
            var s = lp.f(hp.f(n.pink())) * 1.25f * mod
            if (n.chance(0.0022f) && bubbles.size < 10) {
                bubbles += Blip(n.uniform(320f, 900f), 1.00005f, n.uniform(0.03f, 0.08f), n.uniform(0.015f, 0.04f), sr)
            }
            if (bubbles.isNotEmpty()) {
                val it = bubbles.iterator()
                while (it.hasNext()) { val b = it.next(); s += b.next(); if (b.done) it.remove() }
            }
            return s * 0.75f
        }
    }

    private class Night(private val sr: Int) : Generator {
        private val n = Noise(61)
        private val air = OnePoleLow(lpCoef(450f, sr))       // soft, distant night air
        private val airHp = OnePoleHigh(lpCoef(60f, sr))
        private val chirps = ArrayList<Blip>()
        private var next1 = sr / 2
        private var next2 = sr * 2
        private var pulses1 = 0
        private var pulses2 = 0
        private var t = 0
        override fun next(): Float {
            t++
            var s = airHp.f(air.f(n.pink())) * 0.55f
            // Two crickets at different pitches, each singing trains of 3–4 pulses.
            if (t >= next1) {
                chirps += Blip(4_350f, 1f, 0.07f, 0.006f, sr)
                if (++pulses1 >= 4) { pulses1 = 0; next1 = t + (n.uniform(0.45f, 0.9f) * sr).toInt() } else next1 = t + (0.032f * sr).toInt()
            }
            if (t >= next2) {
                chirps += Blip(3_900f, 1f, 0.035f, 0.007f, sr)
                if (++pulses2 >= 3) { pulses2 = 0; next2 = t + (n.uniform(1.1f, 2.4f) * sr).toInt() } else next2 = t + (0.04f * sr).toInt()
            }
            if (chirps.isNotEmpty()) {
                val it = chirps.iterator()
                while (it.hasNext()) { val c = it.next(); s += c.next(); if (c.done) it.remove() }
            }
            return s
        }
    }

    /** Warm, slowly breathing pad: two chords (D add9 ↔ G add9/D) crossfading over ~40 s. */
    private class Pad(private val sr: Int) : Generator {
        private val chordA = floatArrayOf(146.83f, 220.00f, 293.66f, 369.99f, 440.00f, 659.25f)
        private val chordB = floatArrayOf(146.83f, 196.00f, 293.66f, 392.00f, 493.88f, 587.33f)
        private val phases = FloatArray(24)
        private val lfo = FloatArray(12) { 0.07f + it * 0.013f }
        private val inc = (2 * PI / sr).toFloat()
        private val n = Noise(83)
        private val air = OnePoleLow(0.02f)
        private var t = 0
        override fun next(): Float {
            t++
            val sec = t.toFloat() / sr
            val morph = 0.5f - 0.5f * sin(sec * (2 * PI / 40.0).toFloat())
            var s = 0f
            for (i in 0 until 6) {
                val gainA = (1f - morph); val gainB = morph
                val swell = 0.6f + 0.4f * sin(sec * lfo[i] * 2f * PI.toFloat() + i)
                // Two slightly detuned voices per note for a gentle chorus.
                for (d in 0..1) {
                    val detune = if (d == 0) 0.9985f else 1.0015f
                    val ia = i * 4 + d
                    val ib = i * 4 + 2 + d
                    phases[ia] += chordA[i] * detune * inc
                    phases[ib] += chordB[i] * detune * inc
                    if (phases[ia] > 6.2831855f) phases[ia] -= 6.2831855f
                    if (phases[ib] > 6.2831855f) phases[ib] -= 6.2831855f
                    s += (sin(phases[ia]) * gainA + sin(phases[ib]) * gainB) * swell * (if (i < 2) 0.11f else 0.07f)
                }
            }
            s += air.f(n.pink()) * 0.25f
            return s * 0.75f
        }
    }

    /** Bell: inharmonic partials with individual decays. */
    private class Bell(private val partials: FloatArray, private val amps: FloatArray, decays: FloatArray, sr: Int) {
        private val inc = (2 * PI / sr).toFloat()
        private val phases = FloatArray(partials.size)
        private val levels = amps.copyOf()
        private val k = FloatArray(decays.size) { exp(-1f / (decays[it] * sr)) }
        private var attack = 0
        val done get() = levels.all { it < 0.0004f }
        fun next(): Float {
            attack++
            val a = (attack / 90f).coerceAtMost(1f) // ~4 ms attack — no click
            var s = 0f
            for (i in partials.indices) {
                phases[i] += partials[i] * inc
                if (phases[i] > 6.2831855f) phases[i] -= 6.2831855f
                s += sin(phases[i]) * levels[i]
                levels[i] *= k[i]
            }
            return s * a
        }
        companion object {
            fun of(kind: Chime, sr: Int): Bell = when (kind) {
                Chime.BELL -> Bell(floatArrayOf(528f, 1056f, 1457f, 2851f), floatArrayOf(0.30f, 0.12f, 0.08f, 0.04f), floatArrayOf(3.2f, 2.0f, 1.2f, 0.6f), sr)
                Chime.SOFT -> Bell(floatArrayOf(659.25f, 1318.5f), floatArrayOf(0.10f, 0.025f), floatArrayOf(0.9f, 0.4f), sr)
                Chime.LOW -> Bell(floatArrayOf(392f, 784f), floatArrayOf(0.10f, 0.025f), floatArrayOf(1.1f, 0.5f), sr)
            }
        }
    }
}
