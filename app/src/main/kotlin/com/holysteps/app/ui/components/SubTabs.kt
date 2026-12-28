package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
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
    Layout(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (richLight) Color(0xFFE9E0CF) else if (IsLightTheme) Color(0xFFEAE3D8) else BgSurface)
            .border(1.dp, containerBorder, RoundedCornerShape(16.dp))
            .padding(4.dp)
            .horizontalScroll(rememberScrollState()),
        content = {
            tabs.forEachIndexed { i, label ->
                val on = i == selected
                Box(
                    Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) selectedFill else Color.Transparent)
                        .then(if (on && harmony) Modifier.border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(12.dp)) else Modifier)
                        .semantics { this.selected = on }
                        .clickable(role = Role.Tab, onClickLabel = "Show $label") { onSelect(i) }
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        color = if (on) (if (harmony) HarmonyPeachItalic else TextPrimary) else TextMuted,
                        fontSize = 13.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        lineHeight = 15.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    ) { items, constraints ->
        // Scrolling keeps the viewport minimum and lets translated labels grow beyond it.
        val gap = 4.dp.roundToPx()
        val widths = items.map { it.maxIntrinsicWidth(Constraints.Infinity) }
        val natural = widths.sum() + gap * (items.size - 1).coerceAtLeast(0)
        val width = maxOf(constraints.minWidth, natural)
        val spare = width - natural
        val children = items.mapIndexed { index, item ->
            val extra = spare / items.size + if (index < spare % items.size) 1 else 0
            val tabWidth = widths[index] + extra
            item.measure(constraints.copy(minWidth = tabWidth, maxWidth = tabWidth))
        }
        val height = children.maxOfOrNull { it.height } ?: constraints.minHeight
        layout(width, height) {
            var x = 0
            children.forEach { child ->
                child.placeRelative(x, (height - child.height) / 2)
                x += child.width + gap
            }
        }
    }
}
