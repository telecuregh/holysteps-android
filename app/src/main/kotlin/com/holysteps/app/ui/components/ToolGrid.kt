package com.holysteps.app.ui.components

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*

data class ToolItem(
    val icon: ImageVector,
    val color: Color,
    val title: String,
    val sub: String,
    val badge: String? = null,
    /** Set to the plan words ("🔒 Faith plan") when this is a paid feature the person can't use yet: the tile shows
     *  grayed out with that label and can't be tapped. */
    val locked: String? = null,
    val onClick: () -> Unit
) {
    /** The older positional form: (icon, color, title, sub, badge, onClick). */
    constructor(icon: ImageVector, color: Color, title: String, sub: String, badge: String?, onClick: () -> Unit, @Suppress("UNUSED_PARAMETER") positional: Unit = Unit)
        : this(icon, color, title, sub, badge, null, onClick)
}

@Composable
fun ToolSection(title: String, items: List<ToolItem>, modifier: Modifier = Modifier, subtitle: String? = null, visible: Int = 4) {
    if (items.isEmpty()) return
    var all by remember(title) { mutableStateOf(false) }
    val shown = if (all || items.size <= visible) items else items.take(visible - (visible % 2))
    Column(modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, modifier = Modifier.semantics { heading() })
                if (subtitle != null) Text(subtitle, color = TextMuted, fontSize = 12.sp)
            }
            if (items.size > visible) Text(
                if (all) "Show less" else "See all ${items.size}", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { all = !all }.padding(6.dp)
            )
        }
        Spacer(Modifier.height(10.dp))
        shown.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { ToolTile(it, Modifier.weight(1f).fillMaxHeight()) }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun ToolTile(item: ToolItem, modifier: Modifier = Modifier) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val rich = RichLook
    val light = IsLightTheme
    val r = if (harmony) 20.dp else 16.dp
    val edge = when {
        rich && light -> Color(0xFFD9CBB2)
        harmony -> HarmonyGoldEdge.copy(alpha = 0.26f)
        LocalGoldGlass.current -> Gold.copy(alpha = LocalGlassEdge.current)
        IsLightTheme -> Color(0xFFE4DCCF)
        else -> NeutralOverlay(0.07f)
    }
    Column(
        modifier
            .clip(RoundedCornerShape(r))
            .then(
                // The rich looks: navy (Dark) or warm ivory (Light) glass, lit at the top left.
                if (rich) Modifier.background(richGlassBrush(light)).drawBehind { richSheen(light) }
                else Modifier.background(BgSurface)
            )
            .then(
                if (harmony && !rich) Modifier.background(Brush.verticalGradient(listOf(HarmonyCardTopSheen, Color.Transparent)))
                else Modifier
            )
            .border(1.dp, edge, RoundedCornerShape(r))
            .then(if (item.locked != null) Modifier.lockedLook()
                  else Modifier.clickable(role = Role.Button, onClickLabel = "Open ${item.title}", onClick = item.onClick))
            .padding(14.dp)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            if (harmony) {
                HarmonyIconBadge(icon = item.icon, tint = item.color, size = 36.dp)
            } else {
                Box(
                    Modifier.size(38.dp).background(item.color.copy(alpha = 0.15f), RoundedCornerShape(11.dp)),
                    contentAlignment = Alignment.Center
                ) { Icon(item.icon, contentDescription = null, tint = item.color, modifier = Modifier.size(20.dp)) }
            }
            Spacer(Modifier.weight(1f))
            (item.locked ?: item.badge)?.let {
                Text(
                    it, color = if (harmony) HarmonyPeachItalic else item.color.readable(), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                    modifier = Modifier.background(if (harmony) NeutralOverlay(0.08f) else item.color.copy(alpha = 0.12f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(item.title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
        Spacer(Modifier.height(3.dp))
        Text(item.sub, color = TextMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp)
    }
}


/** A paid feature the person can't use yet: grayed out, not tappable, and read out as unavailable. */
fun Modifier.lockedLook(): Modifier = this.alpha(0.45f).semantics { disabled() }

/** A small "🔒 Faith plan" tag for rows and cards whose feature needs a plan. */
@Composable
fun LockTag(text: String, modifier: Modifier = Modifier) {
    Text(text, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
        modifier = modifier.background(NeutralOverlay(0.08f), CircleShape).padding(horizontal = 8.dp, vertical = 3.dp))
}
