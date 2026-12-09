package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.holysteps.app.ui.theme.PurplePrimary
import com.holysteps.app.ui.theme.TextPrimary
import com.holysteps.app.ui.theme.TextSecondary
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.readable

/** The explanation shown before Android's microphone prompt for overnight sleep sounds. */
internal const val SLEEP_MIC_RATIONALE =
    "To log snoring, sleep talking and loud noises overnight, HolySteps listens with the microphone while you sleep. " +
        "Sound is turned into times and loudness levels on your phone. Nothing is uploaded or shared, and short clips are " +
        "kept on your phone only if you turn on saving recordings. A notification shows whenever it's listening, and you can stop it from there at any time."

/**
 * Asks for the microphone for overnight listening: explains why first (in our own words), then shows Android's
 * prompt. Calls [onResult] with true at once if the microphone is already allowed. Returns the function to call.
 */
@Composable
internal fun rememberSleepMicRequest(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val latest by rememberUpdatedState(onResult)
    var explain by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> latest(ok) }
    if (explain) {
        AlertDialog(
            onDismissRequest = { explain = false; latest(false) },
            title = { Text("Listen while you sleep?", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = { Text(SLEEP_MIC_RATIONALE, color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = { explain = false; launcher.launch(Manifest.permission.RECORD_AUDIO) }) {
                    Text("Continue", color = PurplePrimary.readable(), fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = { TextButton(onClick = { explain = false; latest(false) }) { Text("Not now", color = TextMuted) } }
        )
    }
    return remember(context) {
        {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) latest(true)
            else explain = true
        }
    }
}
