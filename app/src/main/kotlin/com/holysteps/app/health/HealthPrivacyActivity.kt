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
        /** Shown on Health Connect's "privacy policy" / permission-usage link. One line per data type and the screen that uses it. */
        val POINTS = listOf(
            "HolySteps only reads from Health Connect. It never writes, changes or deletes anything there, and it asks for each kind of data only on the screen that uses it.",
            "Steps (Profile > Rings & watches): your ring or watch's steps count toward your daily goal, streaks and walking journeys when they're higher than your phone's count. They're never added on top.",
            "Workouts (Rings & watches): your last week of workouts from your watch app is listed there, so all your exercise is in one place.",
            "Sleep (Rings & watches): last night's sleep and your 30-night trend are shown on Rings & watches and the Sleep screen.",
            "Heart rate (Rings & watches and the walk summary): today's average heart rate, and your average and highest heart rate during a walk you recorded.",
            "Resting heart rate (Rings & watches): compared with your own usual to suggest an easy or a normal walk today.",
            "Heart rate variability (Faith > Spirit & stress, and Rings & watches): compared with your own usual, and on Spirit & stress your prayer days against your other days.",
            "Blood oxygen (Rings & watches): last night's reading from your ring or watch, shown with your other numbers.",
            "Skin temperature (Temperature > Fever check): your ring or watch's nightly skin temperature change against your usual nights, which can rise before a cold or flu.",
            "Body temperature (Temperature > Fever check): readings from a thermometer app are shown with the ones you log, so you can see when to call the doctor.",
            "Basal body temperature and older history (Cycle > Fertility signs > Bring temperature from my ring or watch): fills in your waking temperatures to sharpen the ovulation estimate.",
            "Menstruation and older history (Profile > Bring your data > Bring period history from Health Connect): brings your past periods in from another tracker, once, when you ask.",
            "Health data stays on your phone. It is not uploaded to HolySteps, sold, or used for ads. Only your daily step total counts in leagues, as it does from the phone.",
            "If you turn on coach insights, sleep, resting heart rate, HRV and workout summaries are used only on this phone and are never sent to AI.",
            "Turn off any kind of data, or disconnect, at any time in Rings & watches or in Health Connect's own settings."
        )
    }
}
