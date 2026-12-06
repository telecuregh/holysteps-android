package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.WorkoutReadiness
import com.holysteps.app.ui.theme.*

/**
 * Shows the 7-question readiness check before the first workout or program (and once a year after), then [content].
 * Any "yes" shows "Talk to your doctor first"; the person can go back, or continue once their doctor has said it's OK.
 */
@Composable
fun ReadinessGate(onBack: () -> Unit, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var ready by remember { mutableStateOf(WorkoutReadiness.mayStart(ctx)) }
    if (ready) { content(); return }
    val answers = remember { mutableStateListOf<Boolean?>(*arrayOfNulls(WorkoutReadiness.QUESTIONS.size)) }
    var seeDoctor by remember { mutableStateOf(WorkoutReadiness.status(ctx) == WorkoutReadiness.Status.SEE_DOCTOR) }

    Column(
        Modifier.fillMaxSize().background(BgDark).statusBarsPadding().navigationBarsPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        if (seeDoctor) {
            Text(WorkoutReadiness.DOCTOR_FIRST, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(WorkoutReadiness.DOCTOR_FIRST_BODY, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
            Spacer(Modifier.height(18.dp))
            Button(onClick = { WorkoutReadiness.save(ctx, WorkoutReadiness.Status.DOCTOR_OK); ready = true }, modifier = Modifier.fillMaxWidth()) {
                Text("My doctor said it's OK")
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Go back") }
            TextButton(onClick = { answers.indices.forEach { answers[it] = null }; seeDoctor = false }, modifier = Modifier.fillMaxWidth()) {
                Text("Answer the questions again", color = TextMuted)
            }
            return@Column
        }
        Text(WorkoutReadiness.TITLE, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(WorkoutReadiness.INTRO, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 6.dp))
        Spacer(Modifier.height(14.dp))
        WorkoutReadiness.QUESTIONS.forEachIndexed { i, q ->
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface).padding(12.dp)) {
                Text("${i + 1}. $q", color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(true to "Yes", false to "No").forEach { (v, label) ->
                        val on = answers[i] == v
                        Box(
                            Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                                .background(if (on) PurplePrimary.copy(alpha = 0.35f) else NeutralOverlay(0.06f))
                                .clickable { answers[i] = v }.padding(vertical = 10.dp),
                            contentAlignment = androidx.compose.ui.Alignment.Center
                        ) { Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal) }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        Text(WorkoutReadiness.PREGNANT_NOTE, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(12.dp))
        val all = answers.all { it != null }
        Button(enabled = all, onClick = {
            val s = WorkoutReadiness.outcome(answers.map { it == true })
            WorkoutReadiness.save(ctx, s)
            if (s == WorkoutReadiness.Status.CLEAR) ready = true else seeDoctor = true
        }, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("Not now", color = TextMuted) }
    }
}
