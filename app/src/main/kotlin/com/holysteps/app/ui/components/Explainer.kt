package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.Explainer
import com.holysteps.app.ui.theme.*

@Composable
fun ExplainerButton(explainer: Explainer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val borderCol = if (harmony) HarmonyGoldEdge.copy(alpha = 0.32f) else NeutralOverlay(0.18f)
    Box(
        modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(BgSurface)
            .border(1.dp, borderCol, CircleShape)
            .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("What is ${explainer.title}?") }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text("ⓘ", color = GoldText, fontSize = 20.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun ExplainerBody(e: Explainer, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(e.emoji, fontSize = 32.sp)
            Text(e.title, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
        }
        Text(e.what, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
        Block("Why it helps", e.why)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("How it works", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            e.how.forEachIndexed { i, step ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${i + 1}.", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(step, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
                }
            }
        }
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HarmonyRingBody.copy(alpha = 0.12f)).padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text("🔒 Privacy", color = GreenText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(e.privacy, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

@Composable
private fun Block(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Text(body, color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplainerSheet(explainer: Explainer, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SolidSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 22.dp).padding(bottom = 28.dp)) {
            ExplainerBody(explainer)
            Spacer(Modifier.height(18.dp))
            Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                Text("Got it", color = if (PremiumDark) HarmonyOnGold else Color.White, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
