package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*

@Composable
fun SubTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    accent: Color = PurplePrimary,
    modifier: Modifier = Modifier
) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val richLight = RichLight
    val containerBorder = if (harmony) HarmonyGoldEdge.copy(alpha = 0.24f) else if (richLight) Color(0xFFD9CBB2) else if (IsLightTheme) Color.Transparent else NeutralOverlay(0.08f)
    val selectedFill = when {
        harmony -> HarmonyGoldButton.copy(alpha = 0.22f)
        richLight -> Color(0xFFFCF9F3)
        IsLightTheme -> Color(0xFFFBF8F3)
        else -> accent.copy(alpha = 0.22f)
    }
    // Up to four sections share the row, each as wide as its label needs ("Pray & Listen" gets more than "Bible"),
    // so no label is cut off; more than four scroll sideways.
    val scrolls = tabs.size > 4
    Row(
        modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (richLight) Color(0xFFE9E0CF) else if (IsLightTheme) Color(0xFFEAE3D8) else BgSurface)
            .border(1.dp, containerBorder, RoundedCornerShape(16.dp))
            .padding(4.dp)
            .then(if (scrolls) Modifier.horizontalScroll(androidx.compose.foundation.rememberScrollState()) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                (if (scrolls) Modifier else Modifier.weight((com.holysteps.app.i18n.tr(label).length.coerceAtLeast(6) + 2).toFloat()))
                    .heightIn(min = 40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (on) selectedFill else Color.Transparent)
                    .then(if (on && harmony) Modifier.border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(12.dp)) else Modifier)
                    .semantics { this.selected = on }
                    .clickable(role = Role.Tab, onClickLabel = "Show $label") { onSelect(i) }
                    .padding(horizontal = if (scrolls) 12.dp else 4.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label,
                    color = if (on) (if (harmony) HarmonyPeachItalic else TextPrimary) else TextMuted,
                    fontSize = 13.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 2,   // a very large font size wraps rather than hiding a word
                    lineHeight = 15.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
