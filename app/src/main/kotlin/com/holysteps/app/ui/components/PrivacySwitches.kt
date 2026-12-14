package com.holysteps.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AiDataUse
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.BgSurface
import com.holysteps.app.ui.theme.HarmonyGoldEdge
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary

/**
 * "Use my data with AI" (Profile, under "Use smart features"): off by default. Off, only what the person types in a
 * chat goes to the AI service; on, their profile and activity go too, and the daily notes and walk check are AI-written.
 */
@Composable
fun AiUseMyDataSwitch(on: Boolean, aiOn: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .border(1.dp, if (on && aiOn) HarmonyGoldEdge.copy(alpha = 0.55f) else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable(enabled = aiOn) { onChange(!on) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(AiDataUse.SWITCH_TITLE, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(when { !aiOn -> AiDataUse.SWITCH_AI_OFF; on -> AiDataUse.SWITCH_ON; else -> AiDataUse.SWITCH_OFF },
                color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
        }
        Switch(checked = on && aiOn, enabled = aiOn, onCheckedChange = onChange)
    }
}
