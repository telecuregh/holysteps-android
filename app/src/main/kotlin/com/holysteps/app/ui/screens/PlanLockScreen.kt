package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.HarmonyItalicAccent
import com.holysteps.app.ui.theme.*

/**
 * What a whole screen shows when it needs a plan the person doesn't have: what the feature is, what it does, and a way
 * to see the plans. Used for screens that were free in earlier versions (the baby tracker, the body & energy log, hymns).
 */
@Composable
fun PlanLockScreen(emoji: String, title: String, planLine: String, points: List<String>, onSeePlans: () -> Unit, onBack: () -> Unit, free: @Composable ColumnScope.() -> Unit = {}) {
    // Anonymous counts: a plan lock was shown on this feature's screen (once per screen open; nothing in Teen Mode / Kids).
    androidx.compose.runtime.LaunchedEffect(Unit) { com.holysteps.app.data.FeatureUse.lock() }
    Column(
        Modifier.fillMaxSize().background(BgDark).verticalScroll(rememberScrollState())
            .padding(top = 48.dp, start = 20.dp, end = 20.dp, bottom = 40.dp)
    ) {
        Text("← Back", color = TextMuted, fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
        Spacer(Modifier.height(16.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glow = HarmonyGoldButton,
            warm = true
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(emoji, fontSize = 48.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Text(title, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Light, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().semantics { heading() })
                Spacer(Modifier.height(4.dp))
                HarmonyItalicAccent(
                    text = "included with a plan",
                    fontSize = 18,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text("👑 $planLine", color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.height(16.dp))
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glow = HarmonyRingFaith
        ) {
            points.forEach { line ->
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
                    Text("✓", color = HarmonyAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(24.dp))
                    Text(line, color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onSeePlans,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text("See plans", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        Spacer(Modifier.height(24.dp))
        free()
    }
}
