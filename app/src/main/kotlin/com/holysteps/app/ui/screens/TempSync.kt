package com.holysteps.app.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.holysteps.app.data.AppState
import com.holysteps.app.data.CycleSigns
import com.holysteps.app.health.HealthSync
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * "Bring temperature from my ring or watch": reads waking temperatures that a ring or watch app shared with Health
 * Connect and fills the days that have none yet. Days the person typed in are never changed. Shown only where Health
 * Connect exists; kept in its own file so its classes load only on phones that have it.
 */
@Composable
fun TempFromHealthConnect(state: AppState, onLog: (CycleSigns.Day) -> Unit) {
    val ctx = LocalContext.current
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !HealthSync.ready(ctx)) return
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { _ ->
        scope.launch {
            val got = HealthSync.temperatures(ctx)
            msg = when {
                got == null -> "HolySteps wasn't allowed to read temperature in Health Connect."
                got.isEmpty() -> "Health Connect has no waking temperatures yet. Turn on temperature sharing in your ring or watch app first."
                else -> {
                    var added = 0
                    got.forEach { (d, f) ->
                        val have = state.cycleSigns[d]
                        if (have?.bbtF == null) { onLog((have ?: CycleSigns.Day(d)).copy(bbtF = f)); added++ }
                    }
                    if (added == 0) "Your temperatures are already up to date." else "Added $added days of temperature."
                }
            }
        }
    }
    TextButton(onClick = { try { request.launch(HealthSync.temperaturePermissions()) } catch (_: Exception) { msg = "Health Connect couldn't be opened on this phone." } }) {
        Text("🔗 Bring temperature from my ring or watch", fontSize = 12.sp)
    }
    if (msg.isNotBlank()) Text(msg, color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(start = 12.dp))
}
