package com.holysteps.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * One clear row that opens (and closes) the rest of a tab's cards, so a tab stays at four sections (Faith, Cycle and
 * Profile). Nothing is removed: everything behind it is one tap away, and the row says what is there.
 */
@Composable
fun MoreEntry(title: String, sub: String, open: Boolean, modifier: Modifier = Modifier, onToggle: () -> Unit) {
    Row(
        modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(NeutralOverlay(0.05f))
            .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClickLabel = if (open) "Show less" else "Show more") { onToggle() }
            .defaultMinSize(minHeight = 48.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            if (!open) Text(sub, color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
        }
        Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = GoldText)
    }
}
