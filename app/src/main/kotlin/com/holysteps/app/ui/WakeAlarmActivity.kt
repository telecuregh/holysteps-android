package com.holysteps.app.ui

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.WakeAlarmService
import com.holysteps.app.data.spokenText
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.HolyStepsTheme
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Shown over the lock screen while the wake-up alarm plays: the time, the words being spoken, Snooze and "I'm up". */
class WakeAlarmActivity : ComponentActivity() {

    companion object { const val ACTION_UP = "com.holysteps.app.wake.UP" }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) { setShowWhenLocked(true); setTurnScreenOn(true) }
        else @Suppress("DEPRECATION") window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // Back doesn't silence an alarm; only the two buttons do.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() {} })
        if (intent?.action == ACTION_UP) { imUp(); return }

        setContent {
            HolyStepsTheme {
                val r by WakeAlarmService.ringing.collectAsState()
                LaunchedEffect(Unit) {
                    // Opened from the backup ring (no player), or the alarm already ended: nothing to show for long.
                    delay(1500)
                    if (WakeAlarmService.ringing.value == null && !isBackupRinging()) finish()
                }
                WakeScreen(r, onSnooze = { WakeAlarmService.snooze(this); finish() }, onUp = { imUp() })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == ACTION_UP) imUp()
    }

    private fun isBackupRinging(): Boolean =
        runCatching {
            getSystemService(android.app.NotificationManager::class.java)?.activeNotifications
                ?.any { it.id == com.holysteps.app.data.WakeAlarm.NOTIFICATION_ID } == true
        }.getOrDefault(false)

    /** Stops the alarm for today and opens HolySteps (to prayer in Faith mode, morning light in Wellness). */
    private fun imUp() {
        val faith = WakeAlarmService.ringing.value?.faith ?: true
        WakeAlarmService.stop(this)
        val open = (packageManager.getLaunchIntentForPackage(packageName) ?: Intent().setClassName(this, "com.holysteps.app.MainActivity"))
            .putExtra("open_route", if (faith) "faith" else "morning_light")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val km = getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && km?.isKeyguardLocked == true) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { startActivity(open); finish() }
                override fun onDismissCancelled() { finish() }
                override fun onDismissError() { finish() }
            })
        } else {
            startActivity(open); finish()
        }
    }
}

@Composable
private fun WakeScreen(r: com.holysteps.app.audio.WakeRinging?, onSnooze: () -> Unit, onUp: () -> Unit) {
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(10_000) } }
    val sky = Brush.verticalGradient(listOf(Color(0xFF1E1B4B), Color(0xFF7C2D12), Color(0xFFF59E0B)))
    Column(
        Modifier.fillMaxSize().background(sky).padding(horizontal = 28.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(SimpleDateFormat("h:mm", Locale.US).format(now), color = Color.White, fontSize = 72.sp, fontWeight = FontWeight.Light)
        Text(SimpleDateFormat("EEEE, MMMM d", Locale.US).format(now), color = Color(0xFFFDE68A), fontSize = 16.sp)
        Spacer(Modifier.height(10.dp))
        r?.let { Text("${it.style.emoji}  ${it.style.label}", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                .background(Color.Black.copy(alpha = 0.25f), RoundedCornerShape(20.dp)).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val lines = r?.lines ?: listOf("Good morning. Time to get up.")
            lines.forEachIndexed { i, line ->
                val active = r?.speaking == i
                val color by animateColorAsState(if (active) Color.White else Color.White.copy(alpha = 0.6f), label = "line")
                Text(
                    spokenText(line), color = color, fontSize = if (active) 20.sp else 18.sp, lineHeight = 27.sp,
                    textAlign = TextAlign.Start,
                    modifier = if (active) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onUp, modifier = Modifier.fillMaxWidth().height(60.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color(0xFF7C2D12)),
            shape = RoundedCornerShape(30.dp)
        ) { Text(if (r?.faith != false) "I'm up 🙏" else "I'm up ☀️", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF7C2D12)) }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = onSnooze, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp)) {
            Text("Snooze ${r?.snoozeMinutes ?: 9} min", color = Color.White, fontSize = 16.sp)
        }
    }
}
