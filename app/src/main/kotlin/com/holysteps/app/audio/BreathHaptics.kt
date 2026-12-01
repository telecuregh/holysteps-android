package com.holysteps.app.audio

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import com.holysteps.app.data.BreathPhase

/**
 * Lets a breathing session be felt with the eyes closed: soft pulses that swell through the in-breath, go still on a hold,
 * and fade through the out-breath. Off with one switch (kept on the phone). Every call is safe on phones without a vibrator.
 */
object BreathHaptics {
    private const val PREFS = "breath_haptics"
    private const val KEY = "on"
    private const val STEP_MS = 250L

    fun enabled(ctx: Context): Boolean =
        runCatching { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY, true) }.getOrDefault(true)

    fun setEnabled(ctx: Context, on: Boolean) {
        runCatching { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY, on).apply() }
        if (!on) stop(ctx)
    }

    private fun vibrator(ctx: Context): Vibrator? =
        (ctx.applicationContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.takeIf { it.hasVibrator() }

    /** Starts the feel of one breath phase. A hold, and a phase of under a second, stay still. */
    fun start(ctx: Context, phase: BreathPhase, seconds: Int) = runCatching {
        if (!enabled(ctx)) return@runCatching
        val v = vibrator(ctx) ?: return@runCatching
        v.cancel()
        val rising = phase == BreathPhase.INHALE
        val falling = phase == BreathPhase.EXHALE
        if ((!rising && !falling) || seconds < 1) return@runCatching
        if (Build.VERSION.SDK_INT < 26) return@runCatching
        val pulses = (seconds * 1000L / STEP_MS).toInt().coerceIn(2, 80)
        val timings = LongArray(pulses * 2)
        val amps = IntArray(pulses * 2)
        for (i in 0 until pulses) {
            val f = if (pulses == 1) 1f else i / (pulses - 1f)
            val strength = if (rising) f else 1f - f                       // 0 = faintest, 1 = strongest
            val onMs = (18 + 42 * strength).toLong()                       // longer pulses feel stronger on phones with one fixed level
            timings[i * 2] = onMs
            timings[i * 2 + 1] = STEP_MS - onMs
            amps[i * 2] = (40 + 140 * strength).toInt().coerceIn(1, 255)   // and a higher level where the phone can set it
            amps[i * 2 + 1] = 0
        }
        val effect = if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amps, -1)
                     else VibrationEffect.createWaveform(timings, -1)
        v.vibrate(effect)
    }

    fun stop(ctx: Context) {
        runCatching { vibrator(ctx)?.cancel() }
    }
}
