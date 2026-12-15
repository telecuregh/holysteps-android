package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.FitnessFaith
import com.holysteps.app.data.FitnessWords
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

// Faith in Fitness on screen: the Profile row and its picker, and the line at the finish of a walk.

/** Profile > App > Faith and content: "Faith in Fitness" with Full, Light and Fitness only. Faith mode only; never locked. */
@Composable
internal fun FitnessFaithSetting(level: FitnessFaith, onChange: (FitnessFaith) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp)).background(BgSurface)
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
            .clickable { open = true }.padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(36.dp).background(HarmonyGoldButton.copy(alpha = 0.10f), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
            com.holysteps.app.ui.components.EmojiLineIcon("👟", tint = GoldText, size = 18.dp)
        }
        Column(Modifier.weight(1f)) {
            Text("Faith in Fitness", color = TextPrimary, fontSize = 14.sp)
            Text("${level.label} · ${level.blurb}", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Text("›", color = TextMuted, fontSize = 18.sp)
    }
    if (open) AlertDialog(
        onDismissRequest = { open = false },
        containerColor = SolidSurface,
        title = { Text("Faith in Fitness", color = TextPrimary) },
        text = {
            Column {
                Text("Choose how much faith shows up in your walks and workouts. Your Faith tab stays the same.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
                Spacer(Modifier.height(10.dp))
                FitnessFaith.entries.forEach { f ->
                    val on = f == level
                    Column(
                        Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(10.dp))
                            .background(if (on) HarmonyGoldButton.copy(alpha = 0.18f) else Color.Transparent)
                            .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                            .clickable { onChange(f); open = false }.padding(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(f.shown, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            if (on) Text("✓", color = GoldText, fontWeight = FontWeight.Bold)
                        }
                        Text(f.blurb, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("Free for everyone. Turn it back on anytime.", color = TextSubtle, fontSize = 11.sp)
            }
        },
        confirmButton = { TextButton(onClick = { open = false }) { Text("Done", color = GoldText) } }
    )
}

/** The line at the end of a walk: a verse at Full or Light, encouragement with Fitness only. Never empty. */
@Composable
internal fun FitnessFinishCard(level: FitnessFaith, seed: Int, modifier: Modifier = Modifier) {
    val line = remember(level, seed) { FitnessWords.finish(level, seed) }
    GlassCard(modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
        Text(if (line.reference.isNotBlank()) "“${line.text}”" else line.text, color = TextPrimary, fontSize = 14.sp,
            lineHeight = 20.sp, fontStyle = if (line.reference.isNotBlank()) FontStyle.Italic else FontStyle.Normal)
        if (line.reference.isNotBlank()) Text("— ${line.reference} (KJV)", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
    }
}
