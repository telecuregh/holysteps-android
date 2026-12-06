package com.holysteps.app.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// ── The rich look: the Flagship colors on the existing layouts ─────────────────
// Harmony Dark: a deep navy page, rich navy glass, satin gold metal. Harmony Light (Canvas Light, which Light and Pearl
// now open as): a warm alabaster page, warm ivory glass, deeper polished gold. Sea, Canvas Dark and the retired Gold,
// Navy and Bronze looks keep their own glass. Every colored surface is lit from the top left and deeper toward the
// bottom right. Nothing here moves.

/** Harmony Dark with the rich navy look (not Sea, Canvas Dark or the gold-glass looks). */
val RichDark: Boolean
    @Composable get() = LocalHarmonyTheme.current && !IsLightTheme && !LocalSeaTheme.current &&
        !LocalCanvasTheme.current && !LocalGoldGlass.current

/** Harmony Light with the warm ivory look. */
val RichLight: Boolean
    @Composable get() = LocalHarmonyTheme.current && IsLightTheme && !LocalPearlTheme.current

/** Either rich look. */
val RichLook: Boolean
    @Composable get() = RichDark || RichLight

/** Satin gold: bright where the light lands (upper left), bronze toward the lower right. Light: a polished bar,
 *  brightest down the middle. */
fun satinGoldBrush(light: Boolean): Brush = if (light) Brush.horizontalGradient(
    0f to Color(0xFFBF9443), 0.18f to Color(0xFFDCB765), 0.48f to Color(0xFFF7E5A8), 0.76f to Color(0xFFE4C172), 1f to Color(0xFFBE9248)
) else Brush.linearGradient(
    0f to Color(0xFFF7E3B0), 0.38f to Color(0xFFEBC984), 0.72f to Color(0xFFD4A960), 1f to Color(0xFFBD914C)
)

/** Gold rings and gold strokes (progress arcs). */
fun goldStrokeBrush(light: Boolean): Brush = if (light)
    Brush.linearGradient(listOf(Color(0xFFE6C072), Color(0xFFC8973E), Color(0xFF94692A)))
else Brush.linearGradient(0f to Color(0xFFF7E3B0), 0.45f to Color(0xFFE7C27A), 1f to Color(0xFFB98D48))

/** The metallic gold frame: pale gold that turns near-white where the light catches it and bronze between
 *  (the web's conic gold frame, turned to start where Compose's sweep starts). */
fun goldFrameBrush(light: Boolean): Brush = if (light) Brush.sweepGradient(
    0f to Color(0xFFBA8C43), 0.1056f to Color(0xFF93702F), 0.2256f to Color(0xFFD7AD62), 0.3056f to Color(0xFFD9AE5E),
    0.3956f to Color(0xFFFFF0C4), 0.5056f to Color(0xFFC99A4E), 0.6356f to Color(0xFF9E763A), 0.7856f to Color(0xFFE2BB6E),
    0.8656f to Color(0xFFFFF4D2), 0.9856f to Color(0xFFBF9046), 1f to Color(0xFFBA8C43)
) else Brush.sweepGradient(
    0f to Color(0xFFC3964C), 0.1056f to Color(0xFF9E763A), 0.2256f to Color(0xFFDDB46C), 0.3056f to Color(0xFFE2BE76),
    0.3956f to Color(0xFFFFF0C4), 0.5056f to Color(0xFFD3A55A), 0.6356f to Color(0xFFA9803F), 0.7856f to Color(0xFFE9C67E),
    0.8656f to Color(0xFFFFF4D2), 0.9856f to Color(0xFFC89A4F), 1f to Color(0xFFC3964C)
)

/** Glass card fill: rich navy (Dark) or warm ivory (Light), deeper toward the bottom. */
fun richGlassBrush(light: Boolean): Brush = if (light)
    Brush.verticalGradient(0f to Color(0xFFFCF9F3), 0.6f to Color(0xFFF3ECE0), 1f to Color(0xFFEEE5D6))
else Brush.verticalGradient(0f to Color(0xFF1C2540), 0.6f to Color(0xFF141B2E), 1f to Color(0xFF10172A))

/** The warm card's fill (Today's Harmony and every warm = true card). */
fun richWarmBrush(light: Boolean): Brush = if (light)
    Brush.verticalGradient(0f to Color(0xFFFFF8EC), 0.6f to Color(0xFFF4EBDB), 1f to Color(0xFFEFE4D1))
else Brush.verticalGradient(0f to Color(0xFF252131), 0.6f to Color(0xFF191C2C), 1f to Color(0xFF141829))

/** A glass card's rim: brighter at the top. */
fun richRimBrush(light: Boolean): Brush = if (light)
    Brush.verticalGradient(listOf(Color.White, Color(0xFFD9CBB2)))
else Brush.verticalGradient(listOf(Color(0x4796AFEB), Color(0x1A5A6EA0)))

/** A faint light across the top left of a glass card (cool on navy, white on ivory). */
fun DrawScope.richSheen(light: Boolean) {
    drawRect(Brush.linearGradient(
        0f to (if (light) Color.White.copy(alpha = 0.7f) else Color(0x1A7896DC)), 0.55f to Color.Transparent,
        start = Offset.Zero, end = Offset(size.width, size.height)
    ))
}

/** The warm card's light: a warm glow from the top middle and a softer one low on the left. */
fun DrawScope.richWarmLight(light: Boolean) {
    val w = size.width
    val h = size.height
    drawRect(Brush.radialGradient(
        listOf(if (light) Color(0xBFFFDEA0) else Color(0x61D6A05A), Color.Transparent),
        center = Offset(w * 0.5f, 0f), radius = (w * 0.75f).coerceAtLeast(1f)
    ))
    drawRect(Brush.radialGradient(
        listOf(if (light) Color(0x80E6C4A0) else Color(0x40AA6E5A), Color.Transparent),
        center = Offset(w * (if (light) 0.15f else 0.18f), h * (if (light) 0.85f else 0.8f)), radius = (w * 0.5f).coerceAtLeast(1f)
    ))
}

/** A done check: a satin gold gem, lit at the upper left (gold is the app's one accent). */
fun DrawScope.drawRichCheck(light: Boolean) {
    val stops = if (light) arrayOf(0f to Color(0xFFE9C77E), 0.6f to Color(0xFFB98D48), 1f to Color(0xFF8A6A2E))
        else arrayOf(0f to Color(0xFFF7E3B0), 0.6f to Color(0xFFE2BE76), 1f to Color(0xFFB98D48))
    drawCircle(Brush.radialGradient(
        *stops,
        center = Offset(size.width * 0.35f, size.height * 0.3f), radius = (size.minDimension * 0.8f).coerceAtLeast(1f)
    ))
}

/**
 * A soft light or shadow around a rounded card: filled layers that grow outward, each faint, so it fades out
 * smoothly (no blur, no motion). Draw it before the card's clip; the card's own fill covers the inside.
 */
fun Modifier.softHalo(color: Color, radius: Dp, spread: Dp, layers: Int = 8, dy: Dp = 0.dp): Modifier = this.drawBehind {
    val r = radius.toPx()
    val s = spread.toPx()
    val y = dy.toPx()
    for (i in 1..layers) {
        val d = s * i / layers
        drawRoundRect(
            color = color,
            topLeft = Offset(-d, y - d),
            size = Size(size.width + 2f * d, size.height + 2f * d),
            cornerRadius = CornerRadius(r + d)
        )
    }
}

/**
 * A gold fill as satin metal (buttons, gold pills, badges, the gold dot): the satin gradient with a thin light line
 * along the top edge and a darker one along the bottom. Sea keeps its flat champagne.
 */
@Composable
fun Modifier.satinGold(shape: Shape = RectangleShape): Modifier {
    if (LocalSeaTheme.current) return this.clip(shape).background(HarmonyGoldButton)
    val light = IsLightTheme
    return this.clip(shape).background(satinGoldBrush(light)).drawBehind {
        if (light) drawRect(Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.38f), 0.42f to Color.Transparent, 1f to Color(0xFF785014).copy(alpha = 0.14f)
        ))
        val line = 1.dp.toPx()
        drawRect(Color(0xFFFFF8E4).copy(alpha = if (light) 0.85f else 0.6f), size = Size(size.width, line))
        drawRect(
            Color(0xFF6E4C1E).copy(alpha = if (light) 0.2f else 0.35f),
            topLeft = Offset(0f, size.height - line), size = Size(size.width, line)
        )
    }
}

/** A pill or secondary button in the rich look: navy (Dark) or warm sand (Light) with a fine rim. */
fun Modifier.richPill(shape: Shape, light: Boolean): Modifier = this.clip(shape)
    .background(
        if (light) Brush.verticalGradient(listOf(Color(0xFFF2EADC), Color(0xFFE8DECD)))
        else Brush.verticalGradient(listOf(Color(0xFF26304A), Color(0xFF1D253B)))
    )
    .border(1.dp, if (light) Color(0xFFD2C3A8) else Color(0xFF3A4766), shape)

/** A list row inside a card; a done row is warm gold-on-navy (Dark) or soft gold sand (Light). */
fun Modifier.richRow(shape: Shape, light: Boolean, done: Boolean): Modifier {
    val fill = when {
        light && done -> Brush.horizontalGradient(listOf(Color(0xFFF4E6C6), Color(0xFFEEDCB4)))
        light -> Brush.horizontalGradient(listOf(Color(0xFFF1E9DC), Color(0xFFEAE1D1)))
        done -> Brush.horizontalGradient(0f to Color(0xFF2E2D33), 0.7f to Color(0xFF242436), 1f to Color(0xFF1D2034))
        else -> Brush.horizontalGradient(listOf(Color(0xFF1F2944), Color(0xFF19213A)))
    }
    val rim = when {
        light && done -> Color(0xFFD2B57A)
        light -> Color(0xFFDCCFB8)
        done -> Color(0x73E2BE76)
        else -> Color(0x297891D2)
    }
    return this.clip(shape).background(fill).border(1.dp, rim, shape)
}

/** A small round icon holder (shortcuts, badges): navy or warm sand, with a faint gold rim. */
fun Modifier.richCircle(light: Boolean): Modifier = this.clip(CircleShape)
    .background(
        if (light) Brush.linearGradient(listOf(Color(0xFFF6EEDF), Color(0xFFE9DDC8)))
        else Brush.linearGradient(listOf(Color(0xFF26304A), Color(0xFF19213A)))
    )
    .border(1.dp, if (light) Color(0x73B98C3C) else Color(0x4DE2BE76), CircleShape)

/** Text on a rich done row in Dark: a warm pale gold, lighter than muted so it reads on the row. */
val RichDoneSubtext = Color(0xFFE9DCC0)
