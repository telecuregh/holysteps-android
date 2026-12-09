package com.holysteps.app.logic

import com.holysteps.app.audio.AmbientSynth
import com.holysteps.app.data.Soundscape
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile
import kotlin.math.abs
import kotlin.math.sqrt

class AmbientSynthTest {
    private fun writeWav(file: File, samples: FloatArray, sr: Int = 22_050) {
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { f ->
            f.setLength(0)
            val data = samples.size * 2
            fun i32(v: Int) { f.write(byteArrayOf(v.toByte(), (v shr 8).toByte(), (v shr 16).toByte(), (v shr 24).toByte())) }
            fun i16(v: Int) { f.write(byteArrayOf(v.toByte(), (v shr 8).toByte())) }
            f.writeBytes("RIFF"); i32(36 + data); f.writeBytes("WAVEfmt "); i32(16); i16(1); i16(1); i32(sr); i32(sr * 2); i16(2); i16(16)
            f.writeBytes("data"); i32(data)
            val buf = ByteArray(data)
            samples.forEachIndexed { i, x -> val v = (x * 32000).toInt().coerceIn(-32768, 32767); buf[2 * i] = v.toByte(); buf[2 * i + 1] = (v shr 8).toByte() }
            f.write(buf)
        }
    }

    @Test fun everySoundscapeIsAudibleCleanAndNeverClips() {
        val out = File(System.getProperty("java.io.tmpdir"), "holysteps-ambience")
        Soundscape.values().forEach { s ->
            val x = AmbientSynth.renderOffline(s, 20, chimeAtSecond = 2)
            assertTrue("$s produced NaN", x.none { it.isNaN() })
            val peak = x.maxOf { abs(it) }
            val rms = sqrt(x.map { it * it }.average()).toFloat()
            println("$s peak=%.3f rms=%.4f".format(peak, rms))
            assertTrue("$s clips ($peak)", peak < 0.98f)
            if (s != Soundscape.NONE) assertTrue("$s is near-silent (rms $rms)", rms > 0.01f)
            writeWav(File(out, "${s.name.lowercase()}.wav"), x)
        }
    }
}
