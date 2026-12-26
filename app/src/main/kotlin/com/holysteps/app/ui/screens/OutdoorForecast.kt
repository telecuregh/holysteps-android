package com.holysteps.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.holysteps.app.data.TeenMode
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.round

private suspend fun areaForecast(lat: Double, lon: Double): JSONObject = withContext(Dispatchers.IO) {
    val url = URL("https://holysteps.org/holysteps/api/outdoor-forecast")
    val request = url.openConnection() as HttpURLConnection
    try {
        request.requestMethod = "POST"
        request.instanceFollowRedirects = false
        request.doOutput = true
        request.connectTimeout = 5000
        request.readTimeout = 9500
        request.setRequestProperty("Content-Type", "application/json")
        val json = JSONObject().put("lat", round(lat * 10) / 10).put("lon", round(lon * 10) / 10)
        request.outputStream.use { it.write(json.toString().toByteArray()) }
        check(request.responseCode == 200)
        JSONObject(request.inputStream.bufferedReader().use { it.readText() })
    } finally { request.disconnect() }
}

@Composable
internal fun OutdoorForecast() {
    if (TeenMode.isTeen) return
    val ctx = LocalContext.current
    var enabled by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var caution by remember { mutableStateOf(false) }
    val permission = Manifest.permission.ACCESS_COARSE_LOCATION
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { approved ->
        enabled = approved
        if (!approved) text = "Location off. Check local alerts."
    }
    LaunchedEffect(enabled) {
        while (enabled && isActive) {
            text = "Checking nearby forecast…"
            try {
                check(ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED)
                val cancel = CancellationTokenSource()
                val fix = try {
                    withTimeoutOrNull(18000) {
                        LocationServices.getFusedLocationProviderClient(ctx)
                            .getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cancel.token).await()
                    }
                } finally { cancel.cancel() }
                check(fix != null && kotlin.math.abs(System.currentTimeMillis() - fix.time) < 600000 && fix.accuracy < 20000)
                val result = areaForecast(fix.latitude, fix.longitude)
                val remaining = result.getLong("validUntil") - System.currentTimeMillis()
                check(remaining > 0)
                caution = result.getBoolean("caution")
                text = listOf("summary","advice","source").joinToString("\n") { result.getString(it) }
                delay(remaining.coerceIn(1000L, 900000L))
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                text = "Weather unavailable. Check location access and local alerts."
                enabled = false
            }
        }
    }
    Column {
        TextButton(onClick = {
            if (enabled) { enabled = false; text = "" }
            else if (ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED) enabled = true
            else launcher.launch(permission)
        }) { Text(if (enabled) "Weather on · Stop" else "Check weather · approximate location") }
        if (text.isNotEmpty()) Text(text, color = if (caution) Color(0xFFFFBE78) else Color(0xFFE2E8F0), fontSize = 13.sp)
    }
}
