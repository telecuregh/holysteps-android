package com.holysteps.app.ui.components

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.stepsFromSensor
import com.holysteps.app.ui.theme.*

/**
 * Tells the person plainly when this phone can't count their steps, so their walking isn't silently missed
 * (on Home and in group missions): a phone without a step sensor (connect a watch or ring, or log walks), or
 * step counting not allowed (turn on Physical activity). Shows nothing when steps are counted.
 */
@Composable
fun StepTrackingNotice(state: AppState, onNavigate: (String) -> Unit, modifier: Modifier = Modifier, forGroup: Boolean = false) {
    if (state.stepsFromSensor) return
    val ctx = LocalContext.current
    val amber = Color(0xFFF59E0B)
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(amber.copy(alpha = 0.10f))
            .border(1.dp, amber.copy(alpha = 0.40f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("👣", fontSize = 18.sp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                if (!state.hasStepSensor) {
                    Text("This phone can't count steps", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        if (forGroup) "It can't count steps on its own, so your walking won't add to the group by itself. Connect a watch or ring, or log your walks."
                        else "It can't count steps on its own. Connect a watch or ring to count your steps, or log your walks by hand.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                } else {
                    Text("Step counting is off", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text(
                        if (forGroup) "Your walking won't add to the group until you allow Physical activity for HolySteps."
                        else "Allow Physical activity for HolySteps so your walking is counted.",
                        color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!state.hasStepSensor) {
                TextButton(onClick = { onNavigate("health_connect") }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Connect a watch", color = GoldText, fontWeight = FontWeight.SemiBold) }
                TextButton(onClick = { onNavigate("walk") }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Log a walk", color = GoldText, fontWeight = FontWeight.SemiBold) }
            } else {
                TextButton(onClick = {
                    runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Allow step counting", color = GoldText, fontWeight = FontWeight.SemiBold) }
            }
        }
    }
}
