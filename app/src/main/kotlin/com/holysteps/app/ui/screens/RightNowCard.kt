package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * "Right now": one suggestion that fits the time of day and how many minutes the person has (3, 10 or 20).
 * The choice is remembered on the phone only. Routes are existing screens, so nothing new has to be built behind it.
 */
internal object RightNow {
    data class Pick(val emoji: String, val title: String, val subtitle: String, val route: String)

    /** 0 morning (5-11), 1 midday (11-17), 2 evening (17-21), 3 night (21-5). */
    fun part(hour: Int): Int = when (hour) {
        in 5..10 -> 0
        in 11..16 -> 1
        in 17..20 -> 2
        else -> 3
    }

    fun pick(hour: Int, minutes: Int, faith: Boolean): Pick {
        val p = part(hour)
        val m = if (minutes <= 3) 3 else if (minutes <= 10) 10 else 20
        return when (p) {
            0 -> when (m) {
                3 -> if (faith) Pick("📖", "Today's verse", "Read it and make it yours", "verses")
                     else Pick("🌤", "Morning light", "Start the day with daylight", "morning_light")
                10 -> if (faith) Pick("🙏", "Start the day in prayer", "A short guided prayer", "audio")
                      else Pick("🧘", "A short guided session", "Settle in before the day", "audio")
                else -> if (faith) Pick("✝️", "This week's sermon", "Listen while you get ready", "faith")
                        else Pick("🎧", "A longer guided session", "Take your time", "audio")
            }
            1 -> when (m) {
                3 -> Pick("🫶", "A calm check", "Two minutes to reset", "calm_check")
                10 -> Pick("🚶", "A walk", "Walk and clear your head", "walk")
                else -> if (faith) Pick("🎧", "A prayer walk or sermon", "Listen as you move", "audio")
                        else Pick("🚶", "A longer walk", "Steps count automatically", "walk")
            }
            2 -> when (m) {
                3 -> Pick("📝", "Write it down", "One line about your day", "journal")
                10 -> Pick("🚶", "A walk after work", "Let the day go", "walk")
                else -> if (faith) Pick("✝️", "A sermon for the evening", "Settle in and listen", "faith")
                        else Pick("🎧", "A guided session", "Unwind properly", "audio")
            }
            else -> when (m) {
                3 -> Pick("🌙", "Wind down", "A short calm before sleep", "sleep")
                10 -> Pick("🌙", "Night prayer and sounds", "Slow your mind", "sleep")
                else -> Pick("😴", "A sleep story", "Drift off to a long story", "sleep")
            }
        }
    }

    fun greeting(hour: Int): String = when (part(hour)) {
        0 -> "Good morning"
        1 -> "Right now"
        2 -> "Good evening"
        else -> "Before you sleep"
    }
}

@Composable
internal fun RightNowCard(state: AppState, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("right_now", android.content.Context.MODE_PRIVATE) }
    var minutes by remember { mutableStateOf(prefs.getInt("minutes", 10)) }
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val faith = state.user.contentMode.isFaith
    val pick = RightNow.pick(hour, minutes, faith)

    SectionHeader(RightNow.greeting(hour))
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Text("How long do you have?", color = TextMuted, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp, bottom = 10.dp)) {
            for (m in listOf(3, 10, 20)) {
                val on = m == minutes
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) TextPrimary.copy(alpha = 0.18f) else TextMuted.copy(alpha = 0.10f))
                        .clickable {
                            minutes = m
                            prefs.edit().putInt("minutes", m).apply()
                        }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        "$m min",
                        color = if (on) TextPrimary else TextMuted,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().clickable { onNavigate(pick.route) }.padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            com.holysteps.app.ui.components.EmojiLineIcon(pick.emoji, tint = GoldText, size = 22.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(pick.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(pick.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2)
            }
            Text("›", color = TextMuted, fontSize = 20.sp)
        }
    }
}
