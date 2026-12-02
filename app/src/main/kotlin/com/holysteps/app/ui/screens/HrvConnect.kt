package com.holysteps.app.ui.screens

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.health.connect.client.PermissionController
import com.holysteps.app.health.HealthSync
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * Spirit & stress: asks Health Connect for heart rate variability only, from this card, with its reason shown first.
 * Hidden when Health Connect isn't on this phone or HRV is already allowed. Kept in its own file so Health Connect's
 * classes load only on phones that have it.
 */
@Composable
fun HrvFromHealthConnect(granted: Boolean, onResult: () -> Unit) {
    val ctx = LocalContext.current
    if (granted || Build.VERSION.SDK_INT < Build.VERSION_CODES.P || !HealthSync.ready(ctx)) return
    var msg by remember { mutableStateOf("") }
    val request = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { _ -> onResult() }
    Text("Why: your ring or watch's heart rate variability (a common stress signal) lets HolySteps compare prayer days with other days.",
        color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 8.dp))
    TextButton(onClick = { try { request.launch(HealthSync.hrvPermission()) } catch (_: Exception) { msg = "Health Connect couldn't be opened on this phone." } }) {
        Text("⌚ Allow heart rate variability", fontSize = 12.sp)
    }
    if (msg.isNotBlank()) Text(msg, color = TextMuted, fontSize = 11.sp)
}
