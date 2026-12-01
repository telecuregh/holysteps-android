package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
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
 * "Your first week": today's one step during the 7-day free week, with a row of seven dots. Shown only while the
 * free week runs and until the person closes it. Closing it is remembered on the phone only.
 */
@Composable
internal fun FirstWeekCard(state: AppState, wellnessRoute: String, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("first_week", android.content.Context.MODE_PRIVATE) }
    var closed by remember { mutableStateOf(prefs.getBoolean("closed", false)) }
    if (closed) return
    val day = FirstWeek.dayOf(state.user.trialUsedAt, PlanClock.now())
    if (day == 0) return
    val faith = state.user.contentMode.isFaith
    val step = FirstWeek.stepFor(day, faith, wellnessRoute) ?: return

    SectionHeader("Your first week")
    GlassCard(
        modifier = Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Day $day of ${FirstWeek.DAYS}", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("Not now", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clickable {
                prefs.edit().putBoolean("closed", true).apply()
                closed = true
            }.padding(4.dp))
        }
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp).clickable { onNavigate(step.route) },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(step.emoji, color = TextSecondary, fontSize = 22.sp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(step.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(step.subtitle, color = TextMuted, fontSize = 12.sp, maxLines = 2)
            }
            Text("›", color = TextMuted, fontSize = 20.sp)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
            for (d in 1..FirstWeek.DAYS) {
                Box(
                    Modifier
                        .size(if (d == day) 10.dp else 8.dp)
                        .clip(CircleShape)
                        .background(if (d <= day) TextPrimary.copy(alpha = if (d == day) 1f else 0.5f) else TextMuted.copy(alpha = 0.3f))
                )
            }
        }
        if (day == FirstWeek.DAYS) {
            Text(
                "Your free week ends soon. The free plan keeps your Bible reading and listening; paid plans add the rest. Plans are on holysteps.org.",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}
