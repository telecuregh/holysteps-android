package com.holysteps.app.wear

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.health.services.client.HealthServices
import androidx.health.services.client.MeasureCallback
import androidx.health.services.client.data.Availability
import androidx.health.services.client.data.DataPointContainer
import androidx.health.services.client.data.DataType
import androidx.health.services.client.data.DeltaDataType
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlin.math.cos
import kotlin.math.roundToInt

/**
 * Breathing on the wrist (a breathing prayer only when the phone's Faith in Fitness is Full). The watch pulses softly as you breathe in (growing), stays still on a hold and fades as you
 * breathe out, so the eyes can stay closed. With the heart-rate permission it shows your heart rate at the start and the end,
 * so you can see the slow breathing settle it. Heart rate is read for the session only and is not stored or sent anywhere.
 */
class BreatheActivity : ComponentActivity() {

    private data class Pattern(val label: Prayers.Line, val inhale: Int, val hold: Int, val exhale: Int, val holdAfter: Int)

    private val patterns = listOf(
        Pattern(WearExtras.CALMING, 4, 0, 6, 0),   // in 4, out 6: a longer breath out slows the heart
        Pattern(WearExtras.BOX, 4, 4, 4, 4),
        Pattern(WearExtras.SLEEP_478, 4, 7, 8, 0),
        Pattern(WearExtras.PACED, 5, 0, 5, 0)
    )
    private var faith = false
    private var lang = "en"

    private var hrCallback: MeasureCallback? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        faith = WearFaith.faith(this)
        lang = WearFaith.lang(this)
        setContent {
            MaterialTheme {
                var pattern by remember { mutableStateOf<Pattern?>(null) }
                var finished by remember { mutableStateOf(false) }
                var hrStart by remember { mutableStateOf<Int?>(null) }
                var hrNow by remember { mutableStateOf<Int?>(null) }
                var hrEnd by remember { mutableStateOf<Int?>(null) }
                var allowed by remember { mutableStateOf(hasHeartPermission()) }
                val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed = it }

                // Heart rate only while a session runs.
                DisposableEffect(pattern, allowed) {
                    if (pattern != null && allowed) startHeartRate { bpm ->
                        hrNow = bpm
                        if (hrStart == null) hrStart = bpm
                    }
                    onDispose { stopHeartRate() }
                }

                val p = pattern
                when {
                    finished -> Column(
                        Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                    ) {
                        Text(WearExtras.finished(faith, lang), fontSize = 18.sp, color = Color(0xFFFBBF24))
                        val a = hrStart; val b = hrEnd ?: hrNow
                        if (a != null && b != null) {
                            Spacer(Modifier.height(6.dp))
                            Text(WearExtras.heartRate(a, b, lang), fontSize = 14.sp, textAlign = TextAlign.Center)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { finish() }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFFBBF24))) { Text(WearExtras.DONE.of(lang), color = Color.Black) }
                    }
                    p == null -> Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(WearExtras.BREATHE.of(lang), fontSize = 15.sp, color = Color(0xFFFBBF24))
                        Text(WearExtras.BREATHE_INTRO.of(lang), fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.LightGray)
                        Spacer(Modifier.height(8.dp))
                        patterns.forEach { pt ->
                            Button(
                                onClick = { pattern = pt; hrStart = null; hrNow = null; hrEnd = null },
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                            ) { Text(pt.label.of(lang), fontSize = 13.sp) }
                        }
                        if (!allowed) {
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = { ask.launch(Manifest.permission.BODY_SENSORS) }, modifier = Modifier.fillMaxWidth()) {
                                Text(WearExtras.SHOW_HEART.of(lang), fontSize = 12.sp)
                            }
                        }
                    }
                    else -> BreathSession(p, hrNow) { hrEnd = hrNow; finished = true }
                }
            }
        }
    }

    @Composable
    private fun BreathSession(p: Pattern, bpm: Int?, onDone: () -> Unit) {
        val ctx = this
        val phases = listOf(
            Triple(WearExtras.BREATHE_IN.of(lang), p.inhale, 1), Triple(WearExtras.HOLD.of(lang), p.hold, 0),
            Triple(WearExtras.BREATHE_OUT.of(lang), p.exhale, -1), Triple(WearExtras.HOLD.of(lang), p.holdAfter, 0)
        ).filter { it.second > 0 }
        val cycleSeconds = phases.sumOf { it.second }
        val cycles = (120 / cycleSeconds).coerceAtLeast(3)
        var label by remember { mutableStateOf(WearExtras.GET_READY.of(lang)) }
        var scale by remember { mutableFloatStateOf(0.45f) }
        var left by remember { mutableIntStateOf(0) }
        var round by remember { mutableIntStateOf(1) }

        LaunchedEffect(Unit) {
            try {
                for (c in 1..cycles) {
                    round = c
                    for ((name, secs, dir) in phases) {
                        label = name
                        pulse(ctx, dir, secs)
                        val start = System.nanoTime()
                        val from = scale
                        val to = when (dir) { 1 -> 1f; -1 -> 0.45f; else -> from }
                        while (true) {
                            val t = ((System.nanoTime() - start) / 1e9 / secs).toFloat()
                            if (t >= 1f) break
                            val eased = (1f - cos(t * Math.PI.toFloat())) / 2f
                            scale = from + (to - from) * eased
                            left = secs - (t * secs).toInt()
                            androidx.compose.runtime.withFrameMillis { }
                        }
                        scale = to
                    }
                }
            } finally {
                vibrator(ctx)?.cancel()
            }
            onDone()
        }

        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(14.dp)) {
                val r = size.minDimension / 2f
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFDE68A), Color(0xFFB45309)), Offset(center.x, center.y), r * scale), r * scale, center)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, fontSize = 15.sp, color = Color.Black)
                if (left > 0) Text("$left", fontSize = 22.sp, color = Color.Black)
            }
            Text(WearExtras.round(round, cycles, lang), fontSize = 10.sp, color = Color.LightGray, modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp))
            if (bpm != null) Text("♥ $bpm", fontSize = 11.sp, color = Color(0xFFFCA5A5), modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp))
        }
    }

    private fun vibrator(ctx: Context): Vibrator? = (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.takeIf { it.hasVibrator() }

    /** Soft pulses: stronger through the in-breath, fainter through the out-breath, still on a hold. */
    private fun pulse(ctx: Context, dir: Int, seconds: Int) = runCatching {
        val v = vibrator(ctx) ?: return@runCatching
        v.cancel()
        if (dir == 0) return@runCatching
        val step = 250L
        val n = (seconds * 1000L / step).toInt().coerceIn(2, 40)
        val timings = LongArray(n * 2); val amps = IntArray(n * 2)
        for (i in 0 until n) {
            val f = i / (n - 1f)
            val s = if (dir > 0) f else 1f - f
            val on = (18 + 42 * s).toLong()
            timings[i * 2] = on; timings[i * 2 + 1] = step - on
            amps[i * 2] = (40 + 140 * s).toInt().coerceIn(1, 255); amps[i * 2 + 1] = 0
        }
        v.vibrate(if (v.hasAmplitudeControl()) VibrationEffect.createWaveform(timings, amps, -1) else VibrationEffect.createWaveform(timings, -1))
    }

    private fun hasHeartPermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.BODY_SENSORS) == PackageManager.PERMISSION_GRANTED

    private fun startHeartRate(onBpm: (Int) -> Unit) {
        runCatching {
            val cb = object : MeasureCallback {
                override fun onAvailabilityChanged(dataType: DeltaDataType<*, *>, availability: Availability) {}
                override fun onDataReceived(data: DataPointContainer) {
                    val v = data.getData(DataType.HEART_RATE_BPM).lastOrNull()?.value ?: return
                    runOnUiThread { onBpm(v.roundToInt()) }
                }
            }
            hrCallback = cb
            HealthServices.getClient(this).measureClient.registerMeasureCallback(DataType.HEART_RATE_BPM, cb)
        }
    }

    private fun stopHeartRate() {
        val cb = hrCallback ?: return
        hrCallback = null
        runCatching { HealthServices.getClient(this).measureClient.unregisterMeasureCallbackAsync(DataType.HEART_RATE_BPM, cb) }
    }

    override fun onDestroy() { stopHeartRate(); super.onDestroy() }
}
