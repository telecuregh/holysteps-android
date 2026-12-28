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
import androidx.compose.runtime.saveable.rememberSaveable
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

    private data class Step(val name: Prayers.Line, val seconds: Int, val cue: Prayers.Line, val rest: Boolean = false)
    private data class Routine(val title: Prayers.Line, val summary: Prayers.Line, val steps: List<Step>)

    private fun rest(s: Int = 20) = Step(WearExtras.REST, s, WearExtras.REST_CUE, rest = true)

    /** Faith in Fitness Full on the phone: the closing breath thanks God; otherwise a neutral line. */
    private var faith = false
    private var lang = "en"

    private val routines get() = listOf(
        Routine(
            Prayers.Line("Walk and run", "Caminar y correr"),
            Prayers.Line("10 min · 5 rounds", "10 min · 5 rondas"),
            List(5) {
                listOf(
                    Step(Prayers.Line("Walk", "Camina"), 80, Prayers.Line("At your own pace", "A tu ritmo")),
                    Step(Prayers.Line("Jog or walk", "Trota o camina"), 40, Prayers.Line("Stay comfortable", "Sin forzar"))
                )
            }.flatten()
        ),
        Routine(
            WearExtras.QUICK_STRENGTH, WearExtras.QUICK_STRENGTH_SUM,
            listOf(
                Step(WearExtras.MARCH, 45, WearExtras.MARCH_CUE),
                Step(WearExtras.SQUATS, 40, WearExtras.SQUATS_CUE), rest(),
                Step(WearExtras.PUSHUPS, 40, WearExtras.PUSHUPS_CUE), rest(),
                Step(WearExtras.BRIDGE, 40, WearExtras.BRIDGE_CUE), rest(),
                Step(WearExtras.PLANK, 30, WearExtras.PLANK_CUE), rest(),
                Step(WearExtras.FOLD, 40, WearExtras.FOLD_CUE),
                Step(WearExtras.BREATHS, 25, WearExtras.breathsCue(faith))
            )
        ),
        Routine(
            WearExtras.EASY_STRETCH, WearExtras.EASY_STRETCH_SUM,
            listOf(
                Step(WearExtras.SLOW_WALK, 45, WearExtras.SLOW_WALK_CUE),
                Step(WearExtras.FOLD, 40, WearExtras.FOLD_CUE),
                Step(WearExtras.STRETCH_LEFT, 35, WearExtras.STRETCH_LEFT_CUE),
                Step(WearExtras.STRETCH_RIGHT, 35, WearExtras.STRETCH_RIGHT_CUE),
                Step(WearExtras.BREATHS, 25, WearExtras.breathsCue(faith))
            )
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        faith = WearFaith.faith(this)
        lang = WearFaith.lang(this)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)   // the screen stays on during a workout
        setContent {
            MaterialTheme {
                var chosen by rememberSaveable { mutableIntStateOf(-1) }
                val list = remember { routines }
                val r = list.getOrNull(chosen)
                if (r == null) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(WearExtras.WORKOUT.of(lang), fontSize = 15.sp, color = Color(0xFFFBBF24))
                        Text(WearExtras.WORKOUT_INTRO.of(lang), fontSize = 11.sp, textAlign = TextAlign.Center, color = Color.LightGray)
                        Spacer(Modifier.height(8.dp))
                        list.forEach { rt ->
                            Button(onClick = { chosen = list.indexOf(rt) }, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(rt.title.of(lang), fontSize = 13.sp)
                                    Text(rt.summary.of(lang), fontSize = 9.sp, textAlign = TextAlign.Center, color = Color.LightGray)
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            WearExtras.WORKOUT_CAUTION.of(lang),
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
        var index by rememberSaveable { mutableIntStateOf(0) }
        var left by rememberSaveable { mutableIntStateOf(r.steps[0].seconds) }
        var paused by rememberSaveable { mutableStateOf(false) }
        var done by rememberSaveable { mutableStateOf(false) }

        var seconds by rememberSaveable { mutableIntStateOf(0) }
        // Step changes: the tap pattern for the new step.
        LaunchedEffect(index) {
            if (!done) tap(ctx, if (r.steps[index].rest) Tap.REST else Tap.MOVE)
        }
        // The clock: one second at a time; stops while paused.
        LaunchedEffect(index, paused, done) {
            while (!paused && !done) {
                delay(1000)
                seconds += 1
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
                Text(WearExtras.WELL_DONE.of(lang), fontSize = 18.sp, color = Color(0xFFFBBF24))
                Text("%d:%02d".format(seconds / 60, seconds % 60), fontSize = 14.sp)
                Spacer(Modifier.height(10.dp))
                Button(onClick = { finish() }, colors = ButtonDefaults.buttonColors(backgroundColor = Color(0xFFFBBF24))) { Text(WearExtras.DONE.of(lang), color = Color.Black) }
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
                Text(s.name.of(lang), fontSize = 15.sp, textAlign = TextAlign.Center, color = Color(0xFFFDE68A))
                Text("$left", fontSize = 30.sp)
                Text(s.cue.of(lang), fontSize = 10.sp, textAlign = TextAlign.Center, color = Color.LightGray, maxLines = 3)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { paused = !paused }, modifier = Modifier.height(30.dp)) { Text((if (paused) WearExtras.GO else WearExtras.PAUSE).of(lang), fontSize = 11.sp) }
                    Button(onClick = {
                        if (index + 1 >= r.steps.size) { done = true; tap(ctx, Tap.FINISH) } else { index += 1; left = r.steps[index].seconds }
                    }, modifier = Modifier.height(30.dp)) { Text(WearExtras.SKIP.of(lang), fontSize = 11.sp) }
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
