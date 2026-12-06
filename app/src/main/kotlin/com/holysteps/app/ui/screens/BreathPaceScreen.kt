package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.delay
import java.util.Locale

private val Sky = Color(0xFF7DD3FC)

private sealed class PacePhase {
    object Ready : PacePhase()
    object Countdown : PacePhase()
    object Measuring : PacePhase()
    data class Done(val r: BreathPace.Result.Reading) : PacePhase()
    data class Failed(val reason: String) : PacePhase()
}

/** Breathing pace: phone on the chest for a minute, then an invitation to slow down to about six breaths a minute. */
@Composable
fun BreathPaceScreen(viewModel: AppViewModel, state: AppState, onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val hasSensor = remember { (context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager)?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null }
    var phase by remember { mutableStateOf<PacePhase>(PacePhase.Ready) }

    Column(Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Column(Modifier.fillMaxWidth().padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 12.dp)) {
            Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(10.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                glow = HarmonyRingMind,
                warm = true
            ) {
                Text("🌬️ BREATHING PACE", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.4.sp)
                Spacer(Modifier.height(4.dp))
                Text("How fast are you breathing?", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light, modifier = Modifier.semantics { heading() })
                HarmonyItalicAccent(
                    text = "slow the tide, settle the mind",
                    fontSize = 18,
                    textAlign = TextAlign.Start
                )
                Spacer(Modifier.height(8.dp))
                Text("Lie back and rest your phone on your chest or belly, screen up. Breathe normally for one minute; the phone feels each breath rise and fall. It buzzes when it's done.",
                    color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }

        when (val p = phase) {
            PacePhase.Ready -> GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Sky.copy(alpha = 0.08f)) {
                if (!hasSensor) Text("This phone can't follow your breathing.", color = TextSecondary, fontSize = 13.sp)
                else {
                    Text("You'll have 5 seconds to lie back before it starts.", color = TextSecondary, fontSize = 13.sp)
                    Spacer(Modifier.height(12.dp))
                    PacePill("Start") { phase = PacePhase.Countdown }
                }
            }
            PacePhase.Countdown -> {
                var n by remember { mutableIntStateOf(5) }
                LaunchedEffect(Unit) { while (n > 0) { delay(1000); n-- }; phase = PacePhase.Measuring }
                GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Sky.copy(alpha = 0.08f)) {
                    Text("Lie back… starting in $n", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }, textAlign = TextAlign.Center)
                }
            }
            PacePhase.Measuring -> PaceMeasure(onDone = { r ->
                buzz(context)
                if (r is BreathPace.Result.Reading) { viewModel.addBreathReading(BreathPace.Reading(System.currentTimeMillis(), r.perMinute)); phase = PacePhase.Done(r) }
                else if (r is BreathPace.Result.Failed) phase = PacePhase.Failed(r.reason)
            }, onCancel = { phase = PacePhase.Ready })
            is PacePhase.Done -> GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Sky.copy(alpha = 0.10f)) {
                Text("${"%.0f".format(Locale.US, p.r.perMinute)} breaths a minute", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(6.dp))
                Text(BreathPace.words(p.r.perMinute), color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
                Spacer(Modifier.height(14.dp))
                if (p.r.perMinute > 8) {
                    PacePill(if (faith) "Breathe slowly with a prayer (3 min)" else "Slow your breathing (3 min)") {
                        onNavigate("sanctuary/${if (faith) "" else "w"}breath_paced_3")
                    }
                    Spacer(Modifier.height(8.dp))
                }
                Text("Check again", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { phase = PacePhase.Ready }.padding(6.dp))
            }
            is PacePhase.Failed -> GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Color(0xFFF59E0B).copy(alpha = 0.10f)) {
                Text(p.reason, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(12.dp))
                PacePill("Try again") { phase = PacePhase.Ready }
            }
        }

        val list = state.breathReadings
        if (list.isNotEmpty()) {
            GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = NeutralOverlay(0.04f)) {
                Text("Your recent pace", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Spacer(Modifier.height(4.dp))
                Text(list.takeLast(8).joinToString(" · ") { "%.0f".format(Locale.US, it.perMinute) } + " breaths a minute", color = TextSecondary, fontSize = 13.sp)
                val ch = remember(list) { BreathPace.weekChange(list, System.currentTimeMillis()) }
                if (ch != null && state.user.canUse(Feature.WEARABLE_INSIGHTS)) {
                    Text("This week ${"%.1f".format(Locale.US, ch.first)}, last week ${"%.1f".format(Locale.US, ch.second)}.", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
        Text("For relaxation and awareness only, not a medical device. If you're short of breath, have chest pain or breathing feels hard, get medical help.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 16.sp, modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp))
    }
}

private fun buzz(context: Context) {
    runCatching {
        @Suppress("DEPRECATION")
        val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        if (Build.VERSION.SDK_INT >= 26) v.vibrate(VibrationEffect.createOneShot(300, VibrationEffect.DEFAULT_AMPLITUDE)) else @Suppress("DEPRECATION") v.vibrate(300)
    }
}

@Composable
private fun PacePill(label: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(22.dp)).background(HarmonyGoldButton).clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 11.dp)) {
        Text(label, color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
private fun PaceMeasure(onDone: (BreathPace.Result) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val view = LocalView.current
    val samples = remember { ArrayList<BreathPace.Sample>() }
    var elapsed by remember { mutableFloatStateOf(0f) }
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val acc = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        var startNs = 0L
        var finished = false
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                if (finished) return
                if (startNs == 0L) startNs = e.timestamp
                val t = (e.timestamp - startNs) / 1_000_000L
                samples += BreathPace.Sample(t, e.values[0], e.values[1], e.values[2])
                elapsed = t / 1000f
                if (t >= BreathPace.SECONDS * 1000L) { finished = true; onDone(BreathPace.analyze(samples.toList())) }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        if (acc != null) sm.registerListener(l, acc, SensorManager.SENSOR_DELAY_GAME)
        onDispose { finished = true; sm?.unregisterListener(l); view.keepScreenOn = false }
    }
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Sky.copy(alpha = 0.08f)) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { (elapsed / BreathPace.SECONDS).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxSize(), color = Sky, trackColor = Sky.copy(alpha = 0.15f), strokeWidth = 8.dp)
                Text("${(BreathPace.SECONDS - elapsed.toInt()).coerceAtLeast(0)}", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.ExtraBold)
            }
            Spacer(Modifier.height(10.dp))
            Text("Breathe normally and stay still.", color = TextSecondary, fontSize = 14.sp)
            Text("Cancel", color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp).clip(RoundedCornerShape(10.dp)).clickable(onClick = onCancel).padding(6.dp))
        }
    }
}
