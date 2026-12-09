package com.holysteps.app

import com.holysteps.app.data.BreathPace
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

class BreathPaceTest {
    private fun breathing(perMinute: Double, seconds: Int = 60, amp: Double = 0.05, noise: Double = 0.005, seed: Int = 1): List<BreathPace.Sample> {
        val r = Random(seed)
        return (0 until seconds * 50).map { i ->
            val t = i * 20L
            val b = amp * sin(2 * PI * perMinute / 60.0 * t / 1000.0)
            BreathPace.Sample(t, (0.3 * b + noise * r.nextDouble(-1.0, 1.0)).toFloat(), (0.6 * b).toFloat(), (9.8 + b + noise * r.nextDouble(-1.0, 1.0)).toFloat())
        }
    }

    @Test fun readsNormalAndSlowBreathing() {
        for (rate in listOf(6.0, 12.0, 18.0)) {
            val r = BreathPace.analyze(breathing(rate))
            assertTrue("rate $rate gave $r", r is BreathPace.Result.Reading)
            assertEquals(rate, (r as BreathPace.Result.Reading).perMinute, 1.0)
        }
    }

    @Test fun failsWhenStillOrShaking() {
        assertTrue(BreathPace.analyze(breathing(12.0, amp = 0.0, noise = 0.0)) is BreathPace.Result.Failed)
        assertTrue(BreathPace.analyze(breathing(12.0, amp = 3.0)) is BreathPace.Result.Failed)
        assertTrue(BreathPace.analyze(breathing(12.0, seconds = 10)) is BreathPace.Result.Failed)
    }

    @Test fun keepsReadings() {
        val list = listOf(BreathPace.Reading(1L, 12.5), BreathPace.Reading(2L, 7.0))
        assertEquals(list, BreathPace.parse(BreathPace.serialize(list)))
        assertTrue(BreathPace.parse("{").isEmpty())
        val day = 86_400_000L
        val ch = BreathPace.weekChange(listOf(BreathPace.Reading(1 * day, 16.0), BreathPace.Reading(10 * day, 12.0)), 11 * day)
        assertEquals(12.0 to 16.0, ch)
    }
}
