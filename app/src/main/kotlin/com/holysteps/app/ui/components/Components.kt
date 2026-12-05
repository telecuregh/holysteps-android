package com.holysteps.app.ui.components

import androidx.compose.ui.focus.focusRequester
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    color: Color = BgSurface,
    /** Harmony only: a soft colored light in the top-left corner, like the glow behind each card in the design. */
    glow: Color? = null,
    /** Harmony only: the warm, brighter glass used for the main card on a screen (Today's Harmony). */
    warm: Boolean = false,
    /** Put the [glow] in the top-right corner instead of the top-left. */
    glowAtEnd: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    // One accent: a card's corner glow is always soft gold, whatever tone the screen asked for (the old per-card
    // violet, green, blue and rose glows read as extra accents). A glow given already faded keeps its own soft tone.
    val glow = glow?.let { g -> if (g.alpha < 0.99f) g else HarmonyGoldButton.copy(alpha = 0.55f) }
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val r = when {
        harmony -> 20.dp
        LocalGoldGlass.current || LocalPearlTheme.current -> 22.dp
        IsLightTheme -> 20.dp
        else -> 16.dp
    }
    if (RichLook) {
        // The rich look: deep navy glass (Dark) or warm ivory glass (Light), lit at the top left, with a rim that is
        // brighter at the top and a soft shadow. A warm card has a warm light from the top and the metallic gold frame
        // with a soft gold glow around it.
        val light = IsLightTheme
        val shape = RoundedCornerShape(r)
        val halo = if (warm) Modifier
            .softHalo(if (light) Color(0x066E5528) else Color(0x0F000000), r, spread = 18.dp, dy = 8.dp)
            .softHalo(if (light) Color(0x0CDCAA50) else Color(0x12F0C878), r, spread = 12.dp)
        else Modifier.softHalo(if (light) Color(0x066E5528) else Color(0x0F000000), r, spread = 16.dp, dy = 8.dp)
        Column(
            modifier = modifier
                .then(halo)
                .clip(shape)
                .background(if (warm) richWarmBrush(light) else richGlassBrush(light))
                .drawBehind {
                    if (warm) richWarmLight(light) else richSheen(light)
                    glow?.let {
                        drawRect(Brush.radialGradient(
                            listOf(it.copy(alpha = (if (light) 0.80f else 0.45f) * it.alpha), Color.Transparent),
                            center = Offset(size.width * (if (glowAtEnd) 0.88f else 0.12f), size.height * (if (light) 0.10f else 0.08f)),
                            radius = (size.width * 0.85f).coerceAtLeast(1f)))
                    }
                }
                .border(if (warm) 1.2.dp else 1.dp, if (warm) goldFrameBrush(light) else richRimBrush(light), shape)
                .padding(16.dp),
            content = content
        )
        return
    }
    val edgeColor = when {
        harmony -> HarmonyGoldEdge.copy(alpha = 0.28f)
        LocalGoldGlass.current -> Gold.copy(alpha = LocalGlassEdge.current)
        LocalPearlTheme.current -> Color.White.copy(alpha = 0.95f)
        IsLightTheme -> Color(0xFFE4DCCF)
        else -> NeutralOverlay(0.08f)
    }
    if (LocalHarmonyTheme.current && IsLightTheme && !LocalPearlTheme.current) {
        // Harmony Light: white frosted glass over the blush page, with a vivid colored corner glow.
        val shape = RoundedCornerShape(r)
        Column(
            modifier = modifier
                .clip(shape)
                .background(Color.White.copy(alpha = if (warm) 0.34f else 0.40f))
                .drawBehind {
                    if (warm) {
                        drawRect(Brush.radialGradient(
                            listOf(Color(0xFFE2B48A).copy(alpha = 0.55f), Color.Transparent),
                            center = Offset(size.width * 0.75f, size.height * 0.95f), radius = size.width * 0.6f))
                        drawRect(Brush.radialGradient(
                            listOf(Color(0xFFCDAFD2).copy(alpha = 0.50f), Color.Transparent),
                            center = Offset(size.width * 0.15f, size.height * 0.3f), radius = size.width * 0.5f))
                    }
                    glow?.let {
                        drawRect(Brush.radialGradient(
                            listOf(it.copy(alpha = 0.80f * it.alpha), Color.Transparent),
                            center = Offset(size.width * (if (glowAtEnd) 0.88f else 0.12f), size.height * 0.10f), radius = size.width * 0.85f))
                    }
                    drawRect(Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.30f), Color.Transparent),
                        start = Offset.Zero, end = Offset(size.width * 0.5f, size.height * 0.7f)))
                }
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        if (warm) listOf(Color(0xFFE8CFC4), Color(0xFFD9B49F).copy(alpha = 0.7f))
                        else listOf(Color.White.copy(alpha = 0.95f), Color(0xFFE6D6D6))
                    ),
                    shape
                )
                .padding(16.dp),
            content = content
        )
        return
    }
    if (harmony) {
        // See-through frosted glass: a faint white veil over the page, a sheen from the top-left,
        // an optional colored corner glow, and a hairline edge that is brighter at the top.
        val shape = RoundedCornerShape(r)
        val sea = LocalSeaTheme.current
        Column(
            modifier = modifier
                .clip(shape)
                // Sea: deep slate glass over the rings (a white veil there made the cards too light for colored text).
                .background(if (sea) Color(0xFF1E2A36).copy(alpha = if (warm) 0.70f else 0.64f) else Color.White.copy(alpha = if (warm) 0.08f else 0.065f))
                .drawBehind {
                    if (warm) {
                        drawRect(Brush.radialGradient(
                            listOf(Color(0xFFC89A6E).copy(alpha = 0.30f), Color.Transparent),
                            center = Offset(size.width * 0.5f, 0f), radius = size.width * 0.75f))
                        drawRect(Brush.radialGradient(
                            listOf(Color(0xFFB98A7A).copy(alpha = 0.22f), Color.Transparent),
                            center = Offset(size.width * 0.18f, size.height * 0.75f), radius = size.width * 0.45f))
                    }
                    glow?.let {
                        drawRect(Brush.radialGradient(
                            listOf(it.copy(alpha = 0.45f * it.alpha), Color.Transparent),
                            center = Offset(size.width * (if (glowAtEnd) 0.88f else 0.12f), size.height * 0.08f), radius = size.width * 0.85f))
                    }
                    drawRect(Brush.linearGradient(
                        listOf(Color.White.copy(alpha = 0.07f), Color.Transparent),
                        start = Offset.Zero, end = Offset(size.width * 0.6f, size.height * 0.8f)))
                }
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        if (sea) listOf(Color(0xFFD4BC9E).copy(alpha = if (warm) 0.8f else 0.6f), Color(0xFFD4BC9E).copy(alpha = 0.32f))
                        else if (warm) listOf(Color(0xFFD9B49F).copy(alpha = 0.55f), Color(0xFFD9B49F).copy(alpha = 0.22f))
                        else listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.07f))
                    ),
                    shape
                )
                .padding(16.dp),
            content = content
        )
        return
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(r))
            .background(if (PremiumDark || IsLightTheme) BgSurface else color.adaptDeep())
            .then(
                if (LocalGoldGlass.current) Modifier.background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f))))
                else Modifier
            )
            .then(
                // Pearl: a soft light from the top and a pearly edge (white to lavender to champagne).
                if (LocalPearlTheme.current) Modifier
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent)))
                    .border(1.dp, Brush.linearGradient(listOf(Color.White, Color(0xFFD9CCE8), Color(0xFFE6D2B0))), RoundedCornerShape(r))
                else Modifier.border(1.dp, edgeColor, RoundedCornerShape(r))
            )
            .padding(16.dp),
        content = content
    )
}

@Composable
fun HarmonyIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp
) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val harmonyLight = LocalHarmonyTheme.current && IsLightTheme && !LocalPearlTheme.current
    if (harmonyLight) {
        Box(
            modifier = modifier.size(size).clip(CircleShape)
                // A deep, solid circle so the white icon reads on the light page (a pastel tint left it washed out).
                .background(com.holysteps.app.ui.theme.lightReadable(tint.copy(alpha = 1f)).let { deep -> Brush.radialGradient(listOf(deep.copy(alpha = 0.85f), deep)) })
                .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape),
            contentAlignment = Alignment.Center
        ) { Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(size * 0.55f)) }
        return
    }
    val richDark = RichDark
    val sea = LocalSeaTheme.current
    Box(
        modifier = modifier
            .size(size)
            .then(
                // Rich Dark: a navy disc with a faint gold rim.
                if (richDark) Modifier.richCircle(light = false)
                else Modifier
                    .clip(CircleShape)
                    .background(
                        if (harmony) Brush.radialGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.30f)))
                        else Brush.radialGradient(listOf(tint.copy(alpha = 0.28f), tint.copy(alpha = 0.08f)))
                    )
                    .border(1.dp, if (harmony) Color.White.copy(alpha = 0.14f) else tint.copy(alpha = 0.35f), CircleShape)
            ),
        contentAlignment = Alignment.Center
    ) {
        // Harmony draws every badge icon in gold; the card's corner glow carries the color.
        Icon(icon, contentDescription = null, tint = if (harmony) (if (sea) Color(0xFFE8C79E) else Color(0xFFE8CC93)) else tint, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun GoldPlayBadge(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 32.dp
) {
    Box(
        modifier = modifier
            .size(size)
            .then(
                // Satin gold metal; Sea keeps its champagne gradient.
                if (LocalSeaTheme.current) Modifier.clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFF1D7A8), HarmonyGoldButton, Color(0xFFB98C52))))
                else Modifier.satinGold(CircleShape)
            )
            .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(size * 0.55f))
    }
}

@Composable
fun HarmonyRingsGraphic(
    scorePercent: Int,
    faithProgress: Float,
    bodyProgress: Float,
    mindProgress: Float,
    cycleProgress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 104.dp
) {
    val lightRings = IsLightTheme
    val seaRings = LocalSeaTheme.current
    val arcColors = if (seaRings) listOf(Color(0xFFE8C79E), HarmonyPeachItalic, Color(0xFFD9A98C), Color(0xFFE8C79E))
        else listOf(Color(0xFFF7E3B0), Color(0xFFE8CC93), Color(0xFFD4A960), Color(0xFFF7E3B0))
    val hole = if (seaRings) Color(0xFF1C1820) else Color(0xFF141A2B)
    Box(contentAlignment = Alignment.Center, modifier = modifier.size(size)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val outerR = cx * 0.90f
            val outerStroke = 4.dp.toPx()

            drawCircle(
                color = if (lightRings) Color(0xFFD9CAC4) else Color.White.copy(alpha = 0.10f),
                radius = outerR,
                center = Offset(cx, cy),
                style = Stroke(width = outerStroke)
            )
            val sweep = (scorePercent.coerceIn(0, 100) / 100f) * 360f
            if (sweep > 0f) {
                drawArc(
                    brush = Brush.sweepGradient(arcColors),
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(cx - outerR, cy - outerR),
                    size = androidx.compose.ui.geometry.Size(outerR * 2f, outerR * 2f),
                    style = Stroke(width = outerStroke, cap = StrokeCap.Round)
                )
            }

            val subR = cx * 0.40f
            val offsetDist = cx * 0.23f
            val subStroke = 4.2.dp.toPx()
            val rings = listOf(
                Triple(Offset(cx - offsetDist, cy - offsetDist), HarmonyRingFaith, faithProgress),
                Triple(Offset(cx + offsetDist, cy - offsetDist), HarmonyRingBody, bodyProgress),
                Triple(Offset(cx + offsetDist, cy + offsetDist), HarmonyRingCycle, cycleProgress),
                Triple(Offset(cx - offsetDist, cy + offsetDist), HarmonyRingMind, mindProgress),
            )
            rings.forEach { (center, col, prog) ->
                val alpha = 0.70f + 0.30f * prog.coerceIn(0f, 1f)
                // soft glow under each ring, then the ring
                drawCircle(col.copy(alpha = 0.18f * alpha), radius = subR, center = center, style = Stroke(width = subStroke * 3f))
                drawCircle(col.copy(alpha = alpha), radius = subR, center = center, style = Stroke(width = subStroke))
            }
            drawCircle(if (lightRings) Color.White.copy(alpha = 0.85f) else hole.copy(alpha = 0.92f), radius = cx * 0.27f, center = Offset(cx, cy))
            drawCircle(if (lightRings) Color(0xFFE2D2CC) else Color.White.copy(alpha = 0.16f), radius = cx * 0.27f, center = Offset(cx, cy), style = Stroke(1.dp.toPx()))
        }
        Text(
            text = "$scorePercent%",
            color = TextPrimary,
            fontSize = 18.sp,
            fontWeight = FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
fun HarmonyItalicAccent(
    text: String,
    modifier: Modifier = Modifier,
    fontSize: Int = 20,
    textAlign: TextAlign = TextAlign.Center
) {
    Text(
        text = text,
        color = if (IsLightTheme) Color(0xFF2E2328) else HarmonyPeachItalic,
        fontSize = fontSize.sp,
        fontFamily = HarmonySerif,
        fontStyle = FontStyle.Italic,
        fontWeight = FontWeight.Normal,
        textAlign = textAlign,
        modifier = modifier
    )
}

/**
 * The HolySteps mark where "working together as one" used to be written: three linked rings (faith, body and the
 * day's rhythm, held together) between two fine lines that fade out. Drawn, not an image, so it is sharp at any size;
 * still, with no animation.
 */
@Composable
fun HarmonyMark(modifier: Modifier = Modifier, color: Color? = null, width: Dp = 210.dp) {
    val ink = color ?: if (IsLightTheme) Color(0xFF8A6A2E) else Color(0xFFE8C77A)
    androidx.compose.foundation.Canvas(modifier.width(width).height(26.dp)) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val r = 7.dp.toPx()
        val d = r * 1.22f                       // ring spacing: each ring passes through its neighbour
        val stroke = 1.4.dp.toPx()
        val gap = 7.dp.toPx()
        val leftEnd = cx - d - r - gap
        val rightStart = cx + d + r + gap
        // Fine lines fading out toward the edges.
        drawLine(
            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, ink.copy(alpha = 0.85f)), startX = 0f, endX = leftEnd),
            start = androidx.compose.ui.geometry.Offset(0f, cy), end = androidx.compose.ui.geometry.Offset(leftEnd, cy), strokeWidth = stroke * 0.8f
        )
        drawLine(
            brush = androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(ink.copy(alpha = 0.85f), Color.Transparent), startX = rightStart, endX = size.width),
            start = androidx.compose.ui.geometry.Offset(rightStart, cy), end = androidx.compose.ui.geometry.Offset(size.width, cy), strokeWidth = stroke * 0.8f
        )
        // A small diamond where each line meets the rings.
        val dm = 2.2.dp.toPx()
        for (x in listOf(leftEnd, rightStart)) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, cy - dm); lineTo(x + dm, cy); lineTo(x, cy + dm); lineTo(x - dm, cy); close()
            }
            drawPath(path, ink)
        }
        // The three linked rings; the middle one a touch stronger.
        for ((i, x) in listOf(cx - d, cx, cx + d).withIndex()) {
            drawCircle(
                color = if (i == 1) ink else ink.copy(alpha = 0.8f),
                radius = r, center = androidx.compose.ui.geometry.Offset(x, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (i == 1) stroke * 1.15f else stroke)
            )
        }
    }
}

@Composable
fun GradientBox(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    radius: Dp = 16.dp,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(radius))
            .background(cardBrush(Brush.linearGradient(colors))),
    ) {
        // Text on a dark gradient keeps its own light color in the white theme.
        val dark = colors.isNotEmpty() && colors.map { it.luminance() }.average() < 0.4
        androidx.compose.runtime.CompositionLocalProvider(com.holysteps.app.ui.premium.LocalOnDark provides dark) { content() }
    }
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        if (action != null) {
            TextButton(onClick = onAction) {
                Text(action, color = GoldText, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun StatRing(
    progress: Float,
    size: Dp,
    color: Color,
    value: String,
    label: String,
    strokeWidth: Float = 8f
) {
    val premium = com.holysteps.app.ui.premium.LocalPremium.current
    val ringColor = if (premium && !IsLightTheme) HarmonyPeachItalic else color
    // The rich looks draw every ring in gold metal (light where the light falls, bronze where it doesn't).
    val richRing = premium && RichLook
    val richLightRing = richRing && IsLightTheme
    val ringBrush: Brush? = if (richRing) goldStrokeBrush(richLightRing) else null
    val stroke = if (premium) strokeWidth * 0.45f else strokeWidth
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(size)
    ) {
        val bg = if (richLightRing) Color(0xFF1A1E28).copy(alpha = 0.10f) else if (premium) Color.White.copy(alpha = 0.10f) else color.copy(alpha = 0.15f)
        Canvas(modifier = Modifier.size(size)) {
            val sweep = (progress.coerceIn(0f, 1f) * 360f)
            drawArc(
                color = bg,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
            if (sweep > 0f) {
                if (ringBrush != null) drawArc(
                    brush = ringBrush,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                ) else drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    style = Stroke(stroke, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (premium) {
                val big = (size.value * 0.24f).coerceIn(18f, 52f) * (if (value.length > 6) 6f / value.length else 1f)
                Text(value, color = TextPrimary, fontWeight = FontWeight.Light, fontSize = big.coerceAtLeast(14f).sp, maxLines = 1, softWrap = false,
                    lineHeight = (big * 1.15f).coerceAtLeast(16f).sp)
                Spacer(Modifier.height(2.dp))
                Text(label, color = TextMuted, fontSize = (size.value * 0.085f).coerceIn(11f, 14f).sp, letterSpacing = 0.4.sp, maxLines = 1)
            } else {
                Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(label, color = TextMuted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
fun InsightBubble(text: String, accentColor: Color, modifier: Modifier = Modifier) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val borderCol = if (harmony) HarmonyGoldEdge.copy(alpha = 0.28f) else accentColor.copy(alpha = 0.3f)
    val fillCol = if (harmony) BgSurface else accentColor.copy(alpha = 0.1f)
    val richDark = RichDark
    Row(
        modifier = modifier
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .then(if (richDark) Modifier.background(richGlassBrush(false)) else Modifier.background(fillCol))
            .border(1.dp, borderCol, RoundedCornerShape(16.dp))
            .padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text, color = TextPrimary, fontSize = 13.sp,
            lineHeight = 20.sp, modifier = Modifier.weight(1f)
        )
    }
}

@Composable
fun OfflineBanner(
    modifier: Modifier = Modifier,
    text: String = "You're offline — this will sync once you're back online."
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(AmberCycle.copy(alpha = 0.12f))
            .border(1.dp, AmberCycle.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("📡", fontSize = 16.sp)
        Text(text, color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.weight(1f))
    }
}

@Composable
fun OfflineEmptyState(
    modifier: Modifier = Modifier,
    text: String = "You're offline. This will load as soon as you're back online."
) {
    Column(
        modifier = modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("📡", fontSize = 40.sp)
        Spacer(Modifier.height(12.dp))
        Text(text, color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center, lineHeight = 20.sp)
    }
}

@Composable
fun ProgressBar(
    progress: Float,
    color: Color,
    modifier: Modifier = Modifier,
    trackColor: Color = color.copy(alpha = 0.2f)
) {
    val harmony = LocalHarmonyTheme.current && !IsLightTheme
    val barBrush = if (harmony) {
        Brush.horizontalGradient(listOf(HarmonyRingFaith, HarmonyPeachItalic, HarmonyRingBody))
    } else {
        Brush.horizontalGradient(listOf(color, color.copy(alpha = 0.8f)))
    }
    Box(
        modifier = modifier
            .height(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(if (harmony) NeutralOverlay(0.10f) else trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .clip(RoundedCornerShape(4.dp))
                .background(barBrush)
        )
    }
}

@Composable
fun Modifier.focusOnOpen(): Modifier {
    val fr = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
    val kb = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(300)
        runCatching { fr.requestFocus() }
        kb?.show()
    }
    return this.focusRequester(fr)
}


/**
 * Screens with more than one photo show a different one each day, in turn. Alternates are found by name: beside
 * screen_calm.jpg, any screen_calm_2.jpg, screen_calm_3.jpg… take turns with it. Each alternate is made for that same
 * screen, so a screen only ever shows its own pictures (res/raw/keep.xml keeps them in release builds).
 */
fun dailyScreenPhoto(ctx: android.content.Context, res: Int, epochDay: Long = System.currentTimeMillis() / 86_400_000L): Int {
    val r = ctx.resources
    val name = runCatching { r.getResourceEntryName(res) }.getOrNull() ?: return res
    val all = listOf(res) + (2..9).map { r.getIdentifier("${name}_$it", "drawable", ctx.packageName) }.takeWhile { it != 0 }
    return all[(epochDay % all.size).toInt()]
}

/** A photo across the top of a screen. It fades into the page at the bottom, or sits in a rounded card. */
@Composable
fun ScreenPhoto(res: Int, modifier: Modifier = Modifier, height: Dp = 210.dp, rounded: Boolean = false, fade: Boolean = !rounded, overlap: Dp = if (fade) 84.dp else 0.dp) {
    val shape = RoundedCornerShape(if (rounded) 22.dp else 0.dp)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val shown = androidx.compose.runtime.remember(res) { dailyScreenPhoto(ctx, res) }
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(shown),
        contentDescription = null,
        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        modifier = modifier
            // Take up less room than the photo is tall, so the title below sits up in its faded bottom.
            .then(if (overlap > 0.dp) Modifier.layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                layout(p.width, (p.height - overlap.roundToPx()).coerceAtLeast(0)) { p.place(0, 0) }
            } else Modifier)
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (fade) drawRect(
                    brush = Brush.verticalGradient(0f to Color.Black, 0.6f to Color.Black, 1f to Color.Transparent),
                    blendMode = androidx.compose.ui.graphics.BlendMode.DstIn
                )
            }
    )
}
