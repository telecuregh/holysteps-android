package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.TrainingVoice
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.NeutralOverlay
import com.holysteps.app.ui.theme.TextMuted
import kotlinx.coroutines.delay

/** One [TrainingVoice] for the life of a workout screen; its player and tones are released when the screen goes. */
@Composable
fun rememberTrainingVoice(): TrainingVoice {
    val context = LocalContext.current
    val voice = remember { TrainingVoice(context) }
    DisposableEffect(voice) { onDispose { voice.shutdown() } }
    return voice
}

/** The speaker button every workout screen shows. It switches spoken coaching only; the countdown beeps stay. */
@Composable
fun VoiceToggle(on: Boolean, onToggle: () -> Unit, tint: Color = TextMuted) {
    IconButton(onClick = onToggle) {
        Icon(
            if (on) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
            if (on) "Spoken coaching on" else "Spoken coaching off",
            tint = tint
        )
    }
}

/**
 * Says why the coach can't be heard, when that is the reason: Grace's coaching recordings couldn't be loaded, or the
 * media volume turned all the way down. Shows nothing when all is well or when the person turned coaching off.
 */
@Composable
fun TrainingVoiceHint(
    voice: TrainingVoice,
    on: Boolean,
    modifier: Modifier = Modifier,
    /** Over a camera picture the usual faint backdrop is too weak; pass the screen's own glass and text colours. */
    backdrop: Color = Color.Unspecified,
    tint: Color = Color.Unspecified
) {
    if (!on) return
    val context = LocalContext.current
    val status by voice.status.collectAsState()
    var quiet by remember { mutableStateOf(false) }
    // People turn the volume up with the side keys, so look again every few seconds.
    LaunchedEffect(Unit) {
        while (true) {
            quiet = voice.mediaVolumeIsZero()
            delay(2_000)
        }
    }
    val noVoice = status == TrainingVoice.Status.NO_VOICE
    if (!noVoice && !quiet) return
    val shape = RoundedCornerShape(12.dp)
    Text(
        if (noVoice) "Grace's coaching recordings couldn't be loaded yet. Connect to the internet once to save them. The beeps still count you down."
        else "Your media volume is off. Turn it up to hear the coach.",
        color = if (tint == Color.Unspecified) TextMuted else tint, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 16.sp,
        modifier = modifier.fillMaxWidth().clip(shape).background(if (backdrop == Color.Unspecified) NeutralOverlay(0.08f) else backdrop)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    )
}
