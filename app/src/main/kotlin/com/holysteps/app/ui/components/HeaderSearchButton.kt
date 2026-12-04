package com.holysteps.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.holysteps.app.ui.theme.IsLightTheme
import com.holysteps.app.ui.theme.RichDark

/**
 * The same round glass search button as Home's header, for the tab headers (Faith, Mind, Fitness, Cycle, Men,
 * Vitality). It opens the app-wide feature search ("search" route). The visible circle is 38dp like Home's;
 * the touch target is 48dp.
 */
@Composable
fun HeaderSearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val light = IsLightTheme
    val richDark = RichDark
    val ink = if (light) Color(0xFF3A3135) else Color.White
    // Rich Dark: navy glass with a fine slate rim (the other dark looks keep their plum glass).
    val chip = if (light) Color.White.copy(alpha = 0.82f) else if (richDark) Color(0xFF1C2230).copy(alpha = 0.86f) else Color(0xFF140C18).copy(alpha = 0.55f)
    val chipEdge = if (light) Color(0xFF3A3135).copy(alpha = 0.18f) else if (richDark) Color(0xFF2E3543) else Color.White.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .semantics { role = Role.Button; contentDescription = com.holysteps.app.i18n.tr("Search") }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(38.dp).clip(CircleShape).background(chip).border(1.dp, chipEdge, CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Outlined.Search, contentDescription = null, tint = ink, modifier = Modifier.size(19.dp)) }
    }
}
