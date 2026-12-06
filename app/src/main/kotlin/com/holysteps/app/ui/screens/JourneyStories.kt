package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.widget.Toast
import com.holysteps.app.audio.GraceExtras
import com.holysteps.app.audio.GraceReader
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.BibleJourney
import com.holysteps.app.data.JourneyStop
import com.holysteps.app.data.STEP_LENGTH_KM
import com.holysteps.app.ui.theme.*

/** Reads a journey story aloud in Grace's voice (her recordings, never the phone's). Shut down when the screen leaves. */
class StorySpeaker(private val ctx: Context, private val scope: CoroutineScope) {
    var speaking by mutableStateOf(false)
        private set
    private var job: Job? = null

    fun toggle(text: String) {
        if (speaking) { stop(); return }
        speaking = true
        job = scope.launch {
            try {
                if (!GraceReader.read(ctx, GraceExtras.STORIES, listOf(text))) {
                    Toast.makeText(ctx, "Grace's recording couldn't be loaded. Check your connection and try again.", Toast.LENGTH_SHORT).show()
                }
            } finally { speaking = false }
        }
    }

    fun stop() { job?.cancel(); speaking = false }
    fun shutdown() = stop()
}

@Composable
fun rememberStorySpeaker(): StorySpeaker {
    val ctx = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val s = remember { StorySpeaker(ctx, scope) }
    DisposableEffect(Unit) { onDispose { s.shutdown() } }
    return s
}

/** The words read aloud for a stop. */
fun stopNarration(stop: JourneyStop): String = "${stop.name}. ${stop.story} ${stop.reference.replace("-", " to ").replace(":", ", verse ")}."

/** "Luke 24:32" → the in-app Bible route for that chapter, or null when the reference isn't a single chapter. */
fun stopBibleRoute(reference: String): String? {
    val m = Regex("""^(.+?) (\d{1,3})(?::.*)?$""").find(reference.trim()) ?: return null
    val book = m.groupValues[1].let { if (it == "Psalm") "Psalms" else it }
    return "bible?book=${android.net.Uri.encode(book)}&ch=${m.groupValues[2]}"
}

/** Stops passed but not yet shown, as "journeyId:index" keys (the starting point never pops up). */
fun unseenStops(journey: BibleJourney, steps: Long, seen: Set<String>): List<Pair<String, JourneyStop>> {
    val km = steps * STEP_LENGTH_KM
    return journey.stops.mapIndexed { i, s -> "${journey.id}:$i" to s }
        .filter { (key, s) -> s.atKm > 0.0 && km >= s.atKm && key !in seen }
}

/** The card for a stop just reached: its story, the verse, and a way to hear it and read it. */
@Composable
fun StopReachedDialog(stop: JourneyStop, speaker: StorySpeaker, onRead: (() -> Unit)?, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = { speaker.stop(); onDone() },
        title = { Text("📍 You reached ${stop.name}", fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(stop.story, fontSize = 15.sp, lineHeight = 22.sp)
                if (stop.reference.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(stop.reference, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { speaker.toggle(stopNarration(stop)) }) { Text(if (speaker.speaking) "⏹ Stop" else "🔊 Listen") }
                    if (onRead != null) TextButton(onClick = { speaker.stop(); onRead() }) { Text("📖 Read the chapter") }
                }
            }
        },
        confirmButton = { TextButton(onClick = { speaker.stop(); onDone() }) { Text("Keep walking") } }
    )
}
