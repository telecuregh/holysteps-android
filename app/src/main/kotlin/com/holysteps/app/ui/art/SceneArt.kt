package com.holysteps.app.ui.art

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.holysteps.app.data.SceneKind
import kotlin.math.PI
import kotlin.math.sin

// ═══════════════════════════════════════════════════════════════════════════════
// Scene art — illustrated landscapes drawn in code.
//
// Every hero image in Sanctuary, the coach, Vitality and Circles is painted here
// with layered gradients and paths (sky, sun or moon, stars, clouds, hills,
// mountains, pines, water, rain). Drawn at runtime, so it's sharp at any size,
// adapts to any screen, costs almost nothing in APK size, and needs no licensed
// photography. [animate] adds slow, calm motion (drifting clouds, twinkling
// stars, moving water, falling rain); pass false for list thumbnails.
// ═══════════════════════════════════════════════════════════════════════════════

private data class Palette(
    val sky: List<Color>,
    val hills: List<Color>,
    val glow: Color,
    val accent: Color = Color.White
)

private fun paletteFor(kind: SceneKind): Palette = when (kind) {
    SceneKind.DAWN -> Palette(
        listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9), Color(0xFFF97316), Color(0xFFFCD34D)),
        listOf(Color(0xFF7C3AED), Color(0xFF4C1D95), Color(0xFF2E1065)),
        Color(0xFFFDE68A)
    )
    SceneKind.DAY -> Palette(
        listOf(Color(0xFF0369A1), Color(0xFF38BDF8), Color(0xFFBAE6FD), Color(0xFFE0F2FE)),
        listOf(Color(0xFF4ADE80), Color(0xFF16A34A), Color(0xFF14532D)),
        Color(0xFFFFF7AE)
    )
    SceneKind.DUSK -> Palette(
        listOf(Color(0xFF1E1B4B), Color(0xFF831843), Color(0xFFEA580C), Color(0xFFFBBF24)),
        listOf(Color(0xFF6B21A8), Color(0xFF3B0764), Color(0xFF1E1035)),
        Color(0xFFFFB86B)
    )
    SceneKind.NIGHT -> Palette(
        listOf(Color(0xFF020617), Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF312E81)),
        listOf(Color(0xFF1E293B), Color(0xFF111827), Color(0xFF030712)),
        Color(0xFFE0E7FF)
    )
    SceneKind.OCEAN -> Palette(
        listOf(Color(0xFF1E1B4B), Color(0xFF9D174D), Color(0xFFF472B6), Color(0xFFFDBA74)),
        listOf(Color(0xFF1D4ED8), Color(0xFF1E3A8A), Color(0xFF0C1E4A)),
        Color(0xFFFFD6A5)
    )
    SceneKind.RAIN -> Palette(
        listOf(Color(0xFF1E293B), Color(0xFF334155), Color(0xFF475569), Color(0xFF64748B)),
        listOf(Color(0xFF334155), Color(0xFF1F2937), Color(0xFF0B1220)),
        Color(0xFFCBD5E1)
    )
    SceneKind.FOREST -> Palette(
        listOf(Color(0xFF022C22), Color(0xFF065F46), Color(0xFF34D399), Color(0xFFD1FAE5)),
        listOf(Color(0xFF047857), Color(0xFF064E3B), Color(0xFF022C22)),
        Color(0xFFECFDF5)
    )
    SceneKind.MEADOW -> Palette(
        listOf(Color(0xFF0284C7), Color(0xFF7DD3FC), Color(0xFFFDE68A), Color(0xFFFEF3C7)),
        listOf(Color(0xFF86EFAC), Color(0xFF22C55E), Color(0xFF166534)),
        Color(0xFFFFF7D6), Color(0xFFF9A8D4)
    )
    SceneKind.MOUNTAIN -> Palette(
        listOf(Color(0xFF172554), Color(0xFF4338CA), Color(0xFFC084FC), Color(0xFFFBCFE8)),
        listOf(Color(0xFF6366F1), Color(0xFF3730A3), Color(0xFF1E1B4B)),
        Color(0xFFFFE4E6)
    )
    SceneKind.STREAM -> Palette(
        listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF5EEAD4), Color(0xFFCCFBF1)),
        listOf(Color(0xFF0D9488), Color(0xFF115E59), Color(0xFF042F2E)),
        Color(0xFFF0FDFA)
    )
}

/** Who appears in a scene. Backlit scenes draw silhouettes; bright scenes draw people in color. */
enum class ScenePeople { NONE, PRAYER, PRAISE, WALKER, RUNNER, YOGA, SITTER, STARGAZER, JOURNALER, LIFTER, GROUP }

@Composable
fun SceneArt(
    kind: SceneKind,
    modifier: Modifier = Modifier,
    animate: Boolean = true,
    seed: Int = kind.ordinal * 7919,
    people: ScenePeople = ScenePeople.NONE,
    style: FigureStyle = FigureStyle.WOMAN_A,
    groupStyles: List<FigureStyle> = listOf(FigureStyle.WOMAN_A, FigureStyle.MAN_A, FigureStyle.WOMAN_B, FigureStyle.MATURE_WOMAN),
    /** Horizontal position (0..1) of the person (or the group's center). Null = the scene's
     *  natural spot. Cards with a title on the left pass ~0.78 so text never covers anyone. */
    peopleAt: Float? = null
) {
    // Premium look (the main tabs): no cartoon scene, just a quiet dusk wash the card's text sits on.
    if (com.holysteps.app.ui.premium.LocalPremium.current) {
        androidx.compose.foundation.Canvas(modifier) {
            // A quiet dusk: soft gradient, a warm glow, and two faint hill lines for depth. No colour pictures.
            drawRect(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF35303D), Color(0xFF26222C), Color(0xFF19171E))))
            drawRect(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x40C29E82), Color.Transparent),
                center = androidx.compose.ui.geometry.Offset(size.width * 0.72f, size.height * 0.35f), radius = size.width * 0.6f))
            val w = size.width; val h = size.height
            fun hill(y0: Float, amp: Float, alpha: Float) {
                val path = androidx.compose.ui.graphics.Path().apply {
                    moveTo(0f, h * y0)
                    cubicTo(w * 0.3f, h * (y0 - amp), w * 0.6f, h * (y0 + amp * 0.6f), w, h * (y0 - amp * 0.4f))
                    lineTo(w, h); lineTo(0f, h); close()
                }
                drawPath(path, Color.White.copy(alpha = alpha))
            }
            hill(0.72f, 0.10f, 0.035f)
            hill(0.84f, 0.06f, 0.05f)
            drawCircle(Color(0x33F3EEE8), radius = minOf(w, h) * 0.06f, center = androidx.compose.ui.geometry.Offset(w * 0.72f, h * 0.32f))
        }
        return
    }
    val palette = remember(kind) { paletteFor(kind) }
    // Wellness users never see a kneeling or praising figure; the calm equivalents stand in.
    val faithful = com.holysteps.app.data.LocalContentMode.current.isFaith
    val people = if (faithful) people else when (people) {
        ScenePeople.PRAYER -> ScenePeople.SITTER
        ScenePeople.PRAISE -> ScenePeople.YOGA
        else -> people
    }
    val stars = remember(seed) { seededPoints(seed, 70) }
    val clouds = remember(seed) { seededPoints(seed + 11, 5) }
    val drops = remember(seed) { seededPoints(seed + 23, 90) }

    val t: Float = if (animate) {
        val transition = rememberInfiniteTransition(label = "scene")
        val v by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(36_000, easing = LinearEasing), RepeatMode.Restart),
            label = "sceneTime"
        )
        v
    } else 0.18f

    Canvas(modifier) {
        drawSky(palette)
        when (kind) {
            SceneKind.NIGHT -> {
                drawStars(stars, t, alphaScale = 1f)
                drawMoon(Offset(size.width * 0.76f, size.height * 0.24f), size.minDimension * 0.085f, palette.glow)
                drawClouds(clouds, t, Color(0xFF94A3B8), alpha = 0.10f, yBand = 0.30f)
                drawHills(palette.hills, seed, peaks = false)
            }
            SceneKind.DAWN -> {
                drawStars(stars.take(25), t, alphaScale = 0.45f, maxY = 0.35f)
                drawSun(Offset(size.width * 0.5f, size.height * 0.70f), size.minDimension * 0.13f, palette.glow)
                drawClouds(clouds, t, Color(0xFFFDE68A), alpha = 0.22f, yBand = 0.38f)
                drawHills(palette.hills, seed, peaks = false)
            }
            SceneKind.DAY -> {
                drawSun(Offset(size.width * 0.22f, size.height * 0.24f), size.minDimension * 0.09f, palette.glow)
                drawClouds(clouds, t, Color.White, alpha = 0.55f, yBand = 0.30f)
                drawHills(palette.hills, seed, peaks = false)
            }
            SceneKind.DUSK -> {
                drawStars(stars.take(30), t, alphaScale = 0.5f, maxY = 0.3f)
                drawSun(Offset(size.width * 0.62f, size.height * 0.66f), size.minDimension * 0.15f, palette.glow)
                drawClouds(clouds, t, Color(0xFFFDA4AF), alpha = 0.25f, yBand = 0.40f)
                drawHills(palette.hills, seed, peaks = false)
            }
            SceneKind.OCEAN -> {
                val horizon = size.height * 0.60f
                drawSun(Offset(size.width * 0.5f, horizon - size.minDimension * 0.02f), size.minDimension * 0.14f, palette.glow)
                drawClouds(clouds, t, Color(0xFFFBCFE8), alpha = 0.25f, yBand = 0.32f)
                drawOcean(palette, horizon, t)
            }
            SceneKind.RAIN -> {
                drawClouds(clouds, t, Color(0xFF94A3B8), alpha = 0.55f, yBand = 0.22f, scale = 1.6f)
                drawHills(palette.hills, seed, peaks = false)
                drawRain(drops, t)
            }
            SceneKind.FOREST -> {
                drawSun(Offset(size.width * 0.70f, size.height * 0.30f), size.minDimension * 0.08f, palette.glow)
                drawMist(0.45f, palette.sky.last())
                drawPineRidges(palette.hills, seed)
            }
            SceneKind.MEADOW -> {
                drawSun(Offset(size.width * 0.80f, size.height * 0.22f), size.minDimension * 0.09f, palette.glow)
                drawClouds(clouds, t, Color.White, alpha = 0.6f, yBand = 0.26f)
                drawHills(palette.hills, seed, peaks = false)
                drawFlowers(seed, palette.accent)
            }
            SceneKind.MOUNTAIN -> {
                drawStars(stars.take(20), t, alphaScale = 0.4f, maxY = 0.25f)
                drawSun(Offset(size.width * 0.28f, size.height * 0.40f), size.minDimension * 0.07f, palette.glow)
                drawMountains(palette.hills, seed)
            }
            SceneKind.STREAM -> {
                drawMist(0.40f, palette.sky.last())
                drawPineRidges(palette.hills, seed)
                drawRiver(palette, t)
            }
        }
        if (people != ScenePeople.NONE) drawScenePeople(kind, palette, seed, people, style, groupStyles, t, peopleAt)
        // Soft bottom fade so text laid over the art stays readable.
        drawRect(
            Brush.verticalGradient(
                0.55f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.45f)
            )
        )
    }
}

// ── Helpers ─────────────────────────────────────────────────────────────────────

/** Deterministic pseudo-random points in [0,1]² plus a third value for size/phase. */
private fun seededPoints(seed: Int, count: Int): List<Triple<Float, Float, Float>> {
    val r = java.util.Random(seed.toLong())
    return List(count) { Triple(r.nextFloat(), r.nextFloat(), r.nextFloat()) }
}

private fun DrawScope.drawSky(p: Palette) {
    drawRect(Brush.verticalGradient(p.sky))
}

private fun DrawScope.drawSun(center: Offset, radius: Float, glow: Color) {
    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), glow.copy(alpha = 0.0f)), center, radius * 3.2f), radius * 3.2f, center)
    drawCircle(Brush.radialGradient(listOf(Color.White, glow), center, radius), radius, center)
}

private fun DrawScope.drawMoon(center: Offset, radius: Float, glow: Color) {
    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.35f), Color.Transparent), center, radius * 3.5f), radius * 3.5f, center)
    drawCircle(Color(0xFFF8FAFC), radius, center)
    // Crescent: overlap a sky-colored disc offset toward the upper right.
    drawCircle(Color(0xFF0F172A).copy(alpha = 0.92f), radius * 0.92f, center + Offset(radius * 0.42f, -radius * 0.18f))
}

private fun DrawScope.drawStars(points: List<Triple<Float, Float, Float>>, t: Float, alphaScale: Float, maxY: Float = 0.62f) {
    points.forEach { (x, y, z) ->
        val twinkle = 0.55f + 0.45f * sin((t * 2f * PI * (2 + (z * 5).toInt()) + z * 10).toFloat())
        val center = Offset(x * size.width, y * size.height * maxY)
        drawCircle(Color.White.copy(alpha = (0.25f + 0.75f * twinkle) * alphaScale * (0.4f + z * 0.6f)), 0.6f + z * 1.8f, center)
    }
}

private fun DrawScope.drawClouds(
    points: List<Triple<Float, Float, Float>>, t: Float, color: Color,
    alpha: Float, yBand: Float, scale: Float = 1f
) {
    points.forEachIndexed { i, (x, y, z) ->
        val speed = 0.4f + z * 0.6f
        val cx = (((x + t * speed) % 1.25f) - 0.12f) * size.width
        val cy = (0.06f + y * yBand) * size.height
        val w = size.width * (0.16f + z * 0.14f) * scale
        val h = w * 0.36f
        val c = color.copy(alpha = alpha * (0.6f + 0.4f * ((i % 3) / 2f)))
        drawOval(c, Offset(cx - w / 2, cy - h / 2), Size(w, h))
        drawOval(c, Offset(cx - w * 0.15f, cy - h * 0.95f), Size(w * 0.55f, h * 1.1f))
        drawOval(c, Offset(cx - w * 0.45f, cy - h * 0.7f), Size(w * 0.5f, h * 0.9f))
    }
}

/** Smooth rolling hill bands, back to front, each a little darker. */
private fun DrawScope.drawHills(colors: List<Color>, seed: Int, peaks: Boolean) {
    colors.forEachIndexed { layer, color ->
        val baseY = size.height * (0.62f + layer * 0.12f)
        val amp = size.height * (0.07f - layer * 0.012f) * (if (peaks) 2.2f else 1f)
        val r = java.util.Random((seed + layer * 101).toLong())
        val phase = r.nextFloat() * 6f
        val freq = 1.2f + r.nextFloat() * 1.3f
        val path = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, baseY)
            val steps = 48
            for (i in 0..steps) {
                val x = size.width * i / steps
                val nx = i.toFloat() / steps
                val y = baseY - amp * (sin(nx * freq * PI.toFloat() * 2f + phase) * 0.6f +
                    sin(nx * freq * PI.toFloat() * 4.3f + phase * 1.7f) * 0.25f)
                lineTo(x, y)
            }
            lineTo(size.width, size.height)
            close()
        }
        drawPath(path, Brush.verticalGradient(listOf(color, color.copy(alpha = 1f).darken(0.25f)), startY = baseY - amp, endY = size.height))
    }
}

private fun DrawScope.drawMountains(colors: List<Color>, seed: Int) {
    colors.forEachIndexed { layer, color ->
        val r = java.util.Random((seed + layer * 37).toLong())
        val baseY = size.height * (0.70f + layer * 0.11f)
        val peakCount = 3 + layer
        val stepW = size.width / peakCount
        val peaks = mutableListOf<Offset>()
        val path = Path().apply {
            moveTo(0f, size.height); lineTo(0f, baseY)
            var x = 0f
            repeat(peakCount) {
                val peakX = x + stepW * (0.35f + r.nextFloat() * 0.3f)
                val peakY = baseY - size.height * (0.22f + r.nextFloat() * 0.18f) * (1f - layer * 0.22f)
                peaks += Offset(peakX, peakY)
                lineTo(peakX, peakY)
                x += stepW
                lineTo(x, baseY - size.height * 0.04f * r.nextFloat())
            }
            lineTo(size.width, size.height); close()
        }
        drawPath(path, Brush.verticalGradient(listOf(color.lighten(0.15f), color.darken(0.3f)), startY = size.height * 0.3f, endY = size.height))
        if (layer == 0) {
            // Snow caps on the farthest range, anchored to the actual peaks.
            peaks.forEach { p ->
                val capH = size.height * 0.055f
                val cap = Path().apply {
                    moveTo(p.x, p.y)
                    lineTo(p.x - capH * 0.95f, p.y + capH)
                    lineTo(p.x - capH * 0.35f, p.y + capH * 0.72f)
                    lineTo(p.x + capH * 0.10f, p.y + capH * 1.05f)
                    lineTo(p.x + capH * 0.55f, p.y + capH * 0.78f)
                    lineTo(p.x + capH * 0.95f, p.y + capH)
                    close()
                }
                drawPath(cap, Color.White.copy(alpha = 0.88f))
            }
        }
    }
}

private fun DrawScope.drawPineRidges(colors: List<Color>, seed: Int) {
    colors.forEachIndexed { layer, color ->
        val r = java.util.Random((seed + layer * 53).toLong())
        val baseY = size.height * (0.66f + layer * 0.12f)
        drawRect(color, Offset(0f, baseY), Size(size.width, size.height - baseY))
        val treeH = size.height * (0.16f + layer * 0.07f)
        val count = 10 + layer * 4
        repeat(count) { i ->
            val x = size.width * (i + r.nextFloat() * 0.7f) / count
            val h = treeH * (0.7f + r.nextFloat() * 0.5f)
            val w = h * 0.42f
            val tree = Path().apply {
                moveTo(x, baseY - h)
                lineTo(x - w * 0.35f, baseY - h * 0.62f); lineTo(x - w * 0.18f, baseY - h * 0.62f)
                lineTo(x - w * 0.45f, baseY - h * 0.30f); lineTo(x - w * 0.22f, baseY - h * 0.30f)
                lineTo(x - w * 0.55f, baseY + 2f); lineTo(x + w * 0.55f, baseY + 2f)
                lineTo(x + w * 0.22f, baseY - h * 0.30f); lineTo(x + w * 0.45f, baseY - h * 0.30f)
                lineTo(x + w * 0.18f, baseY - h * 0.62f); lineTo(x + w * 0.35f, baseY - h * 0.62f)
                close()
            }
            drawPath(tree, color)
        }
    }
}

private fun DrawScope.drawMist(atY: Float, color: Color) {
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent,
            atY to color.copy(alpha = 0.35f),
            (atY + 0.25f).coerceAtMost(1f) to Color.Transparent
        )
    )
}

private fun DrawScope.drawOcean(p: Palette, horizon: Float, t: Float) {
    drawRect(
        Brush.verticalGradient(listOf(p.hills[0], p.hills[1], p.hills[2]), startY = horizon, endY = size.height),
        Offset(0f, horizon), Size(size.width, size.height - horizon)
    )
    // Sun reflection column.
    val cx = size.width * 0.5f
    for (i in 0 until 14) {
        val y = horizon + (size.height - horizon) * (i / 14f)
        val w = size.width * (0.05f + 0.16f * (i / 14f)) * (0.7f + 0.3f * sin((t * 2f * PI * 3 + i).toFloat()))
        drawLine(p.glow.copy(alpha = 0.55f * (1f - i / 16f)), Offset(cx - w / 2, y), Offset(cx + w / 2, y), strokeWidth = 2.2f, cap = StrokeCap.Round)
    }
    // Rolling wave lines.
    for (row in 0 until 6) {
        val y0 = horizon + (size.height - horizon) * (0.12f + row * 0.15f)
        val path = Path()
        val amp = 2f + row * 1.6f
        val steps = 40
        for (i in 0..steps) {
            val x = size.width * i / steps
            val y = y0 + amp * sin((i / steps.toFloat()) * PI.toFloat() * (6 + row) + t * 2f * PI.toFloat() * (1 + row * 0.2f))
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, Color.White.copy(alpha = 0.10f + row * 0.02f), style = Stroke(width = 1.4f + row * 0.3f))
    }
}

private fun DrawScope.drawRain(drops: List<Triple<Float, Float, Float>>, t: Float) {
    drops.forEach { (x, y, z) ->
        val fall = ((y + t * (6f + z * 4f)) % 1f)
        val sx = x * size.width + fall * size.height * 0.12f
        val sy = fall * size.height
        val len = 10f + z * 16f
        drawLine(Color(0xFFCBD5E1).copy(alpha = 0.18f + z * 0.25f), Offset(sx, sy), Offset(sx + len * 0.25f, sy + len), strokeWidth = 1f + z * 0.8f, cap = StrokeCap.Round)
    }
}

private fun DrawScope.drawFlowers(seed: Int, accent: Color) {
    val r = java.util.Random((seed + 7).toLong())
    val colors = listOf(accent, Color(0xFFFDE047), Color.White, Color(0xFFFB7185))
    repeat(60) {
        val x = r.nextFloat() * size.width
        val y = size.height * (0.80f + r.nextFloat() * 0.2f)
        drawCircle(colors[it % colors.size].copy(alpha = 0.85f), 1.5f + r.nextFloat() * 2.2f, Offset(x, y))
    }
}

private fun DrawScope.drawRiver(p: Palette, t: Float) {
    val path = Path().apply {
        moveTo(size.width * 0.46f, size.height * 0.70f)
        cubicTo(size.width * 0.30f, size.height * 0.80f, size.width * 0.70f, size.height * 0.86f, size.width * 0.22f, size.height)
        lineTo(size.width * 0.78f, size.height)
        cubicTo(size.width * 0.95f, size.height * 0.88f, size.width * 0.45f, size.height * 0.80f, size.width * 0.54f, size.height * 0.70f)
        close()
    }
    drawPath(path, Brush.verticalGradient(listOf(p.sky[2].copy(alpha = 0.9f), p.sky[1]), startY = size.height * 0.7f, endY = size.height))
    for (i in 0 until 7) {
        val y = size.height * (0.74f + i * 0.04f)
        val shift = sin((t * 2f * PI * 2 + i).toFloat()) * size.width * 0.02f
        drawLine(Color.White.copy(alpha = 0.22f), Offset(size.width * (0.42f + i * 0.01f) + shift, y), Offset(size.width * (0.52f + i * 0.015f) + shift, y), strokeWidth = 1.4f, cap = StrokeCap.Round)
    }
}

private fun Color.darken(f: Float) = Color(red * (1 - f), green * (1 - f), blue * (1 - f), alpha)
private fun Color.lighten(f: Float) = Color(red + (1 - red) * f, green + (1 - green) * f, blue + (1 - blue) * f, alpha)


// ── People in scenes ───────────────────────────────────────────────────────────

/** Height of the middle hill ridge at horizontal fraction [nx] — where people stand. */
private fun DrawScope.ridgeY(seed: Int, layer: Int, nx: Float, peaks: Boolean = false): Float {
    val baseY = size.height * (0.62f + layer * 0.12f)
    val amp = size.height * (0.07f - layer * 0.012f) * (if (peaks) 2.2f else 1f)
    val r = java.util.Random((seed + layer * 101).toLong())
    val phase = r.nextFloat() * 6f
    val freq = 1.2f + r.nextFloat() * 1.3f
    return baseY - amp * (sin(nx * freq * PI.toFloat() * 2f + phase) * 0.6f +
        sin(nx * freq * PI.toFloat() * 4.3f + phase * 1.7f) * 0.25f)
}

private fun backlit(kind: SceneKind) = kind in setOf(SceneKind.DAWN, SceneKind.DUSK, SceneKind.NIGHT, SceneKind.OCEAN, SceneKind.MOUNTAIN, SceneKind.RAIN)

private fun DrawScope.drawScenePeople(
    kind: SceneKind, palette: Palette, seed: Int, people: ScenePeople,
    style: FigureStyle, groupStyles: List<FigureStyle>, t: Float, at: Float? = null
) {
    val silColor = palette.hills.last().copy(alpha = 1f).let { Color(it.red * 0.55f, it.green * 0.55f, it.blue * 0.6f, 1f) }
    val look = if (backlit(kind)) FigureStyle.silhouette(silColor, style.hairStyle) else style
    val h = size.height
    // Beach strip for the ocean so people have somewhere to stand.
    if (kind == SceneKind.OCEAN) {
        drawRect(Brush.verticalGradient(listOf(Color(0xFF3B2A4A), Color(0xFF1C1424)), startY = h * 0.84f, endY = h), Offset(0f, h * 0.84f), Size(size.width, h * 0.16f))
    }
    fun groundAt(nx: Float): Float = when (kind) {
        SceneKind.OCEAN -> h * 0.865f
        SceneKind.FOREST, SceneKind.STREAM -> h * 0.80f
        SceneKind.MOUNTAIN -> h * 0.93f
        else -> ridgeY(seed, 1, nx)
    }
    // People are sized from the shorter side, so a full-screen portrait scene gets a
    // person in proportion to the landscape instead of a giant in the foreground.
    val personBase = minOf(h, size.width * 0.62f)
    fun place(motion: FigureMotion, figStyle: FigureStyle, nx: Float, heightFrac: Float, wide: Float = 0.75f, phase: Float = t) {
        val boxH = personBase * heightFrac
        val boxW = boxH * wide
        val ground = groundAt(nx)
        val cx = size.width * nx
        drawFigureIn(motion, figStyle, phase, Offset(cx - boxW / 2f, ground - boxH * 0.965f), Size(boxW, boxH))
    }
    val slow = (sin(t * 2f * PI.toFloat() * 6f) + 1f) / 2f
    val stride = (sin(t * 2f * PI.toFloat() * 40f) + 1f) / 2f
    when (people) {
        ScenePeople.PRAYER -> place(Moves.KNEEL_PRAY, look, at ?: 0.30f, 0.30f, phase = slow)
        ScenePeople.PRAISE -> place(Moves.PRAISE, look, at ?: 0.32f, 0.36f, phase = slow)
        ScenePeople.WALKER -> place(Moves.WALK, look, at ?: 0.34f, 0.34f, phase = stride)
        ScenePeople.RUNNER -> place(Moves.RUN, look, at ?: 0.36f, 0.34f, phase = stride)
        ScenePeople.YOGA -> place(Moves.TREE_POSE, look, at ?: 0.30f, 0.38f, phase = slow)
        ScenePeople.SITTER -> place(Moves.SIT_HUG_KNEES, look, at ?: 0.30f, 0.24f, wide = 1.1f, phase = slow)
        ScenePeople.STARGAZER -> place(Moves.STARGAZE, look, at ?: 0.34f, 0.18f, wide = 2.6f, phase = 0f)
        ScenePeople.JOURNALER -> place(Moves.JOURNAL, look, at ?: 0.30f, 0.26f, wide = 1.2f, phase = slow)
        ScenePeople.LIFTER -> place(Moves.OVERHEAD_PRESS, look, at ?: 0.32f, 0.44f, phase = slow)
        ScenePeople.GROUP -> {
            val n = groupStyles.size.coerceIn(2, 5)
            for (i in 0 until n) {
                val gs = if (backlit(kind)) FigureStyle.silhouette(silColor, groupStyles[i].hairStyle) else groupStyles[i]
                val heightFrac = 0.36f - (i % 2) * 0.025f
                val motion = when (i) { 0 -> Moves.ARM_IN_ARM_LEFT_END; n - 1 -> Moves.ARM_IN_ARM_RIGHT_END; else -> Moves.ARM_IN_ARM }
                place(motion, gs, (at ?: 0.5f) + (i - (n - 1) / 2f) * 0.085f, heightFrac, phase = slow)
            }
        }
        ScenePeople.NONE -> {}
    }
}
