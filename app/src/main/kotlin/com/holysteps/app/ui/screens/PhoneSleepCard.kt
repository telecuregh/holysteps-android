package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.audio.SleepSoundStore
import com.holysteps.app.data.PhoneSleep
import com.holysteps.app.data.PhoneSleepLogic
import com.holysteps.app.data.hoursMinutes
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Sleep from this phone: the hours of each night for people without a ring or watch. Free for everyone. Off until
 * switched on here. When overnight listening ran on the same night, its coughs and snoring are shown alongside.
 */
@Composable
internal fun PhoneSleepCard() {
    val context = LocalContext.current
    val on by PhoneSleep.on.collectAsState()
    val nights by PhoneSleep.nights.collectAsState()
    val failed by PhoneSleep.failed.collectAsState()
    val available = remember { PhoneSleep.available(context) }
    var permitted by remember { mutableStateOf(PhoneSleep.permitted(context)) }
    var denied by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permitted = ok
        denied = !ok
        if (ok) PhoneSleep.setOn(context, true)
    }
    LaunchedEffect(on) { if (on) PhoneSleep.catchUp(context) }
    val soundsSaved by SleepSoundStore.nights.collectAsState()
    val sounds = soundsSaved ?: remember { SleepSoundStore.load(context) }
    val time = remember { SimpleDateFormat("h:mm a", Locale.US) }
    val day = remember { SimpleDateFormat("EEE MMM d", Locale.US) }

    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth(), color = Color(0xFF818CF8).copy(alpha = 0.10f)) {
        Text("📱 Sleep from this phone", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(4.dp))
        if (!available) {
            Text("This needs Android 10 or newer with Google Play services.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            return@GlassCard
        }
        Text("No ring or watch needed. Your phone works out when you fell asleep and when you woke.",
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable {
                if (on) PhoneSleep.setOn(context, false)
                else if (permitted) PhoneSleep.setOn(context, true)
                else launcher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            }.padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Estimate my sleep", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
            androidx.compose.material3.Switch(checked = on, onCheckedChange = { want ->
                if (!want) PhoneSleep.setOn(context, false)
                else if (permitted) PhoneSleep.setOn(context, true)
                else launcher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
            })
        }
        if (denied) Text("HolySteps needs the Physical activity permission for this. Allow it in Settings → Apps → HolySteps → Permissions.",
            color = Color(0xFFFBBF24), fontSize = 12.sp, lineHeight = 16.sp)
        if (on && failed) Text("Sleep updates could not start on this phone. Check that Google Play services is up to date, then switch this off and on again.",
            color = Color(0xFFFBBF24), fontSize = 12.sp, lineHeight = 16.sp)

        val last = nights.lastOrNull()
        if (last != null) {
            Spacer(Modifier.height(12.dp))
            Text(day.format(Date(last.endMs)), color = TextMuted, fontSize = 12.sp)
            Text("Asleep about ${time.format(Date(last.startMs))} to ${time.format(Date(last.endMs))}", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(hoursMinutes(last.minutes), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 26.sp)
            PhoneSleepLogic.average(nights)?.let {
                Text("Your usual lately: ${hoursMinutes(it)}", color = TextSecondary, fontSize = 13.sp)
            }
            // Coughs and snoring, when overnight listening ran during the same hours.
            sounds.lastOrNull { it.startMs < last.endMs && last.startMs < it.endMs }?.let { s ->
                val parts = listOfNotNull(
                    if (s.countedCoughs) "Coughs ${s.coughs}" else null,
                    if (s.countedSnoring) "snoring about ${s.snoreMinutes} min" else null,
                    "other sounds ${s.noises}",
                )
                Text(parts.joinToString(" · "), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
            }
        } else if (on) {
            Spacer(Modifier.height(8.dp))
            Text("Your first night shows up tomorrow morning. Keep your phone near your bed tonight.", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
        }

        Spacer(Modifier.height(8.dp))
        Text("An estimate, not a medical test. It shows hours of sleep, not sleep stages, and stays on this phone.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp)
        if (nights.isNotEmpty()) {
            Text(if (confirmClear) "Tap again to delete all phone sleep nights (this can't be undone)" else "Clear phone sleep history",
                color = TextMuted, fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(6.dp)).clickable {
                    if (confirmClear) { PhoneSleep.clear(context); confirmClear = false } else confirmClear = true
                }.padding(vertical = 4.dp))
        }
    }
}
