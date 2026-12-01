package com.holysteps.app.health

import com.holysteps.app.ui.premium.Text
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.BgDark
import com.holysteps.app.ui.theme.HolyStepsTheme
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary

/**
 * Shown by Android's Health Connect screens when someone taps "privacy policy" for HolySteps (Health Connect requires
 * every app that reads health data to provide this). Plain words on what HolySteps reads and why, with a link to the
 * full Privacy Policy.
 */
class HealthPrivacyActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HolyStepsTheme {
                Column(
                    Modifier.fillMaxSize().background(BgDark).systemBarsPadding().verticalScroll(rememberScrollState()).padding(24.dp)
                ) {
                    Text("How HolySteps uses your health data", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(14.dp))
                    for (p in POINTS) {
                        Text("• $p", color = TextMuted, fontSize = 15.sp, lineHeight = 21.sp)
                        Spacer(Modifier.height(8.dp))
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = {
                        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://holysteps.org/privacy"))) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Read the full Privacy Policy") }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { finish() }, modifier = Modifier.fillMaxWidth()) { Text("Close") }
                }
            }
        }
    }

    companion object {
        val POINTS = listOf(
            "HolySteps only reads from Health Connect. It never writes, changes or deletes anything there.",
            "It reads steps, workouts, sleep, heart rate, resting heart rate, heart rate variability and blood oxygen, only the kinds you allow.",
            "Steps from your ring or watch count toward your daily goal, streaks and journeys when they're higher than your phone's count. They're never added on top.",
            "Sleep and heart numbers are shown to you and used for the walk suggestion on your phone. They stay on your phone and are not uploaded to HolySteps.",
            "The AI coach sees these numbers only if you turn that on in Rings & watches, and then only a short summary.",
            "Your daily step total already counts in leagues, as it does from the phone. Nothing else from Health Connect is shared with other people.",
            "Turn off any kind of data, or disconnect, at any time in Rings & watches or in Health Connect's own settings."
        )
    }
}
