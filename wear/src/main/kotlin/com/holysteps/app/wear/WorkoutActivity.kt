package com.holysteps.app.wear

import android.content.Context
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text
import kotlinx.coroutines.delay

/**
 * A guided workout on the wrist. The watch taps when each move starts (two taps), when a rest starts (one long soft buzz),
 * counts the last three seconds, and buzzes when you finish, so you can work out without looking at the screen.
 * Moves and wording match the phone app's low-impact routines. Tap the middle to pause, "Skip" to move on.
 */
class WorkoutActivity : ComponentActivity() {

    private data class Step(val name: String, val seconds: Int, val cue: String, val rest: Boolean = false)
    private data class Routine(val title: String, val summary: String, val steps: List<Step>)

    private fun rest(s: Int = 20) = Step("Rest", s, "Breathe. Shake it out. Next one's coming.", rest = true)

    private val routines = listOf(
        Routine(
            "Quick strength", "About 7 minutes. No equipment, low impact.",
            listOf(
                Step("March in place", 45, "Drive your knees up and swing your arms. Warm, not winded."),
                Step("Squats", 40, "Sit back like into a chair, chest tall, easy pace."), rest(),
                Step("Push-ups", 40, "Knees down is perfectly fine. Keep one straight line from head to knees."), rest(),
                Step("Glute bridge", 40, "Lie back, feet flat, lift your hips and squeeze. Lower slowly."), rest(),
                Step("Plank", 30, "Forearms down, one straight line. Knees down if you need to."), rest(),
                Step("Forward fold", 40, "Soft knees. Let your head hang heavy."),
                Step("Three deep breaths", 25, "In through the nose, long slow exhale. Thank God for this body.")
            )
        ),
        Routine(
            "Easy stretch", "About 4 minutes. Slow and gentle.",
            listOf(
                Step("Slow walk in place", 45, "Let your breathing settle."),
                Step("Forward fold", 40, "Soft knees. Let your head hang heavy."),
                Step("Stretch, left", 35, "Lunge, left hand down, right arm reaches to the sky. Open through your chest."),
                Step("Stretch, right", 35, "Switch sides."),
                Step("Three deep breaths", 25, "In through the nose, long slow exhale. Thank God for this body.")
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)   // the screen stays on during a workout
        setContent {
            MaterialTheme {
                var chosen by remember { mutableStateOf<Routine?>(null) }
                val r = chosen
                if (r == null) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("Workout", fontSize = 15.sp, color = Color(0xFFFBBF24))
                        Text("Feel each move start. No need to look.", fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.LightGray)
                        Spacer(Modifier.height(8.dp))
                        routines.forEach { rt ->
                            Button(onClick = { chosen = rt }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(rt.title, fontSize = 13.sp)
                                    Text(rt.summary, fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.LightGray)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Skip any move that hurts. If you are pregnant or have joint or bone problems, check with your doctor first.",
                            fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.LightGray
                        )
                    }
                } else Player(r)
            }
        }
    }

    @Composable
    private fun Player(r: Routine) {
        val ctx = this
        var index by remember { mutableIntStateOf(0) }
        var left by remember { mutableIntStateOf(r.steps[0].seconds) }
        var paused by remember { mutableStateOf(false) }
        var done by remember { mutableStateOf(false) }

        // Step changes: the tap pattern for the new step.
        LaunchedEffect(index) {
            if (!done) tap(ctx, if (r.steps[index].rest) Tap.REST else Tap.MOVE)
        }
        // The clock: one second at a time; stops while paused.
        LaunchedEffect(index, paused, done) {
            while (!paused && !done) {
                delay(1000)
                left -= 1
                if (left in 1..3) tap(ctx, Tap.TICK)
                if (left <= 0) {
                    if (index + 1 >= r.steps.size) { done = true; tap(ctx, Tap.FINISH) }
                    else { index += 1; left = r.steps[index].seconds }
                    break
                }
            }
        }
        DisposableEffect(Unit) { onDispose { vibrator(ctx)?.cancel() } }

        if (done) {
            Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text("Well done 🙌", fontSize = 18.sp, color = Color(0xFFFBBF24))
                Spacer(Modifier.height(10.dp))
                Button(onClick = { finish() }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFFBBF24))) { Text("Done", color = Color.Black) }
            }
            return
        }
        val s = r.steps[index]
        val progress = left.toFloat() / s.seconds
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize().padding(6.dp)) {
                val w = 5.dp.toPx()
                drawArc(Color(0x33FFFFFF), -90f, 360f, false, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w))
                drawArc(if (s.rest) Color(0xFF67E8F9) else Color(0xFFFBBF24), -90f, 360f * progress, false,
                    topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2), size = Size(size.width - w, size.height - w), style = Stroke(w, cap = StrokeCap.Round))
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = 26.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Text(s.name, fontSize = 15.sp, textAlign = TextAlign.Center, color = Color(0xFFFDE68A))
                Text("$left", fontSize = 30.sp)
                Text(s.cue, fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.LightGray, maxLines = 3)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { paused = !paused }, modifier = Modifier.height(30.dp)) { Text(if (paused) "Go" else "Pause", fontSize = 11.sp) }
                    Button(onClick = {
                        if (index + 1 >= r.steps.size) { done = true; tap(ctx, Tap.FINISH) } else { index += 1; left = r.steps[index].seconds }
                    }, modifier = Modifier.height(30.dp)) { Text("Skip", fontSize = 11.sp) }
                }
            }
        }
    }

    private enum class Tap { MOVE, REST, TICK, FINISH }

    private fun vibrator(ctx: Context): Vibrator? = (ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator)?.takeIf { it.hasVibrator() }

    private fun tap(ctx: Context, kind: Tap) {
        runCatching {
            val v = vibrator(ctx) ?: return
            val effect = when (kind) {
                Tap.MOVE -> VibrationEffect.createWaveform(longArrayOf(0, 60, 90, 60), -1)          // two taps: go
                Tap.REST -> VibrationEffect.createWaveform(longArrayOf(0, 350), -1)                 // one long soft buzz: rest
                Tap.TICK -> VibrationEffect.createOneShot(25, VibrationEffect.DEFAULT_AMPLITUDE)    // last three seconds
                Tap.FINISH -> VibrationEffect.createWaveform(longArrayOf(0, 120, 100, 120, 100, 400), -1)
            }
            v.vibrate(effect)
        }
    }
}
