package com.holysteps.app.ui.theme

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object GoldLook {
    const val PREFS = "appearance_prefs"
    private const val K_GOLD = "gold_glass"
    private val _on = MutableStateFlow<Boolean?>(null)
    val on: StateFlow<Boolean?> = _on.asStateFlow()
    fun isOn(ctx: Context): Boolean = _on.value ?: ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getBoolean(K_GOLD, false).also { _on.value = it }
    fun set(ctx: Context, value: Boolean) {
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_GOLD, value).apply()
        _on.value = value
    }
}

val LocalGoldGlass = staticCompositionLocalOf { false }
val LocalNavyTheme = staticCompositionLocalOf { false }
val LocalBronzeTheme = staticCompositionLocalOf { false }
val LocalPearlTheme = staticCompositionLocalOf { false }

internal fun androidx.compose.ui.graphics.drawscope.DrawScope.pearlBackdrop() {
    drawRect(Brush.verticalGradient(listOf(Color(0xFFF3F1EC), Color(0xFFEEEAE2), Color(0xFFE9E5DC))))
    fun x(v: Float) = v / 390f * size.width
    fun y(v: Float) = v / 844f * size.height
    drawRect(Brush.radialGradient(listOf(Color(0xB3F6DDA8), Color.Transparent), center = Offset(x(150f), y(250f)), radius = size.width * 0.55f))
    drawRect(Brush.radialGradient(listOf(Color(0xBFF3D598), Color.Transparent), center = Offset(x(300f), y(610f)), radius = size.width * 0.65f))
    drawRect(Brush.radialGradient(listOf(Color(0x99F8E6C0), Color.Transparent), center = Offset(x(60f), y(700f)), radius = size.width * 0.45f))
    val panes = listOf(
        listOf(80f to 0f, 250f to 0f, 250f to 300f, 80f to 240f),
        listOf(-20f to 210f, 110f to 270f, 110f to 420f, -20f to 370f),
        listOf(280f to 230f, 410f to 160f, 410f to 420f, 280f to 360f),
        listOf(0f to 430f, 190f to 310f, 400f to 420f, 215f to 570f),
        listOf(-20f to 500f, 90f to 560f, 90f to 680f, -20f to 660f),
        listOf(225f to 660f, 400f to 540f, 400f to 760f),
        listOf(-10f to 760f, 210f to 690f, 210f to 860f, -10f to 860f),
    )
    val edge = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx())
    panes.forEach { pts ->
        val p = androidx.compose.ui.graphics.Path().apply {
            moveTo(x(pts[0].first), y(pts[0].second))
            pts.drop(1).forEach { lineTo(x(it.first), y(it.second)) }
            close()
        }
        val top = y(pts.minOf { it.second }); val bottom = y(pts.maxOf { it.second })
        drawPath(p, Brush.verticalGradient(listOf(Color(0xD9FFFFFF), Color(0x40FFFFFF)), startY = top, endY = bottom))
        drawPath(p, Color.White, style = edge)
    }
    // Mother-of-pearl: soft lavender, aqua and rose sheens over the glass, and one diagonal band of light (iPhone: PearlBackdrop).
    drawRect(Brush.radialGradient(listOf(Color(0x33C9B8E8), Color.Transparent), center = Offset(x(340f), y(90f)), radius = size.width * 0.6f))
    drawRect(Brush.radialGradient(listOf(Color(0x2EA8DCD9), Color.Transparent), center = Offset(x(40f), y(470f)), radius = size.width * 0.55f))
    drawRect(Brush.radialGradient(listOf(Color(0x2EF0C4CF), Color.Transparent), center = Offset(x(330f), y(800f)), radius = size.width * 0.6f))
    drawRect(Brush.linearGradient(listOf(Color.Transparent, Color(0x33FFFFFF), Color.Transparent),
        start = Offset(0f, y(180f)), end = Offset(size.width, y(520f))))
}

val LocalGlassEdge = staticCompositionLocalOf { 0.28f }

val Gold = Color(0xFFE8C77A)
val GoldDeep = Color(0xFFC9A14A)
val OnGold = Color(0xFF1A1405)

@Composable
fun PreviewGlass(content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val flow by GoldLook.on.collectAsState()
    val on = flow ?: remember { GoldLook.isOn(ctx) }
    SkyGlass(content)
}

private fun goldPalette(base: HolyStepsColors) = base.copy(
    bgDark = Color.Transparent,
    bgSurface = Color(0x8C1C1813),
    bgCard = Color(0x8C1C1813),
    textPrimary = Color(0xFFFBF6EC),
    textSecondary = Color(0xFFE6DDCB),
    textMuted = Color(0xFFCFC5B0),
    textSubtle = Color(0xFFB5AA92),
    purpleText = Gold, greenText = Color(0xFFE9DDB8), goldText = Gold,
)

private fun navyPalette(base: HolyStepsColors) = goldPalette(base).copy(
    bgSurface = Color(0x17FFFFFF),
    bgCard = Color(0x17FFFFFF),
)

private fun androidx.compose.ui.graphics.drawscope.DrawScope.navyBackdrop() {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF050A18), Color(0xFF040817), Color(0xFF02050D))))
    drawRect(Brush.radialGradient(listOf(Color(0xC7244280), Color.Transparent), center = Offset(size.width * 0.55f, size.height * 0.36f), radius = size.width * 1.05f))
    drawRect(Brush.radialGradient(listOf(Color(0x99162E68), Color.Transparent), center = Offset(size.width * 0.45f, size.height * 0.86f), radius = size.width * 0.9f))
    val w = size.width
    val h = w * 300f / 390f
    val top = size.height * 0.18f
    fun x(v: Float) = v / 390f * w
    fun y(v: Float) = top + v / 300f * h
    fun androidx.compose.ui.graphics.Path.curve(a: Float, b: Float, c: Float, d: Float, e: Float, f: Float) = cubicTo(x(a), y(b), x(c), y(d), x(e), y(f))
    val upper = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(-10f), y(150f)); curve(70f, 240f, 140f, 250f, 215f, 170f); curve(275f, 106f, 330f, 96f, 400f, 150f)
    }
    val lower = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(-10f), y(215f)); curve(70f, 290f, 150f, 310f, 230f, 222f); curve(285f, 160f, 330f, 150f, 400f, 205f)
    }
    val far = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(-10f), y(110f)); curve(60f, 190f, 120f, 205f, 190f, 150f); curve(255f, 98f, 320f, 60f, 400f, 84f)
    }
    val band = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(-10f), y(150f)); curve(70f, 240f, 140f, 250f, 215f, 170f); curve(275f, 106f, 330f, 96f, 400f, 150f)
        lineTo(x(400f), y(205f)); curve(330f, 150f, 285f, 160f, 230f, 222f); curve(150f, 310f, 70f, 290f, -10f, 215f); close()
    }
    drawPath(band, Brush.verticalGradient(listOf(Color(0x339DB6EC), Color(0x0A3A5CA8)), startY = top, endY = top + h))
    val edge = Brush.horizontalGradient(0f to Color(0x26C9A066), 0.5f to Color(0xF2F0D6A6), 1f to Color(0x40C9A066))
    val line = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2.dp.toPx())
    drawPath(upper, edge, style = line)
    drawPath(lower, edge, style = line)
    drawPath(far, edge, alpha = 0.55f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 0.8.dp.toPx()))
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.bronzeBackdrop() {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0B0806), Color(0xFF080605), Color(0xFF050403))))
    drawRect(Brush.radialGradient(listOf(Color(0x735C402E), Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.45f), radius = size.width * 1.0f))
    fun x(v: Float) = v / 390f * size.width
    fun y(v: Float) = v / 844f * size.height
    fun fold(dx: Float, dy: Float) = androidx.compose.ui.graphics.Path().apply {
        moveTo(x(10f + dx), y(50f + dy))
        cubicTo(x(60f + dx), y(280f + dy), x(170f + dx), y(320f + dy), x(228f + dx), y(405f + dy))
        cubicTo(x(290f + dx), y(500f + dy), x(350f + dx), y(560f + dy), x(410f + dx), y(760f + dy))
    }
    val light = fold(0f, 0f)
    val layers = 16
    for (i in 0 until layers) {
        val t = i / (layers - 1f)
        val width = (150f - 138f * t).dp.toPx()
        val tone = androidx.compose.ui.graphics.lerp(Color(0xFF4A3426), Color(0xFFE6C4A4), t)
        drawPath(light, tone, alpha = 0.035f + 0.03f * t, style = androidx.compose.ui.graphics.drawscope.Stroke(width = width, cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
    val shade = fold(-34f, 26f)
    for (i in 0 until 8) {
        val t = i / 7f
        drawPath(shade, Color.Black, alpha = 0.07f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = (64f - 46f * t).dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    }
}

private fun goldScheme(cs: ColorScheme) = cs.copy(
    primary = Gold, onPrimary = OnGold, secondary = Color(0xFFD9C79C),
    primaryContainer = Color(0xFF3A2F16), onPrimaryContainer = Color(0xFFFBF6EC)
)

@Composable
fun GoldGlass(content: @Composable () -> Unit) {
    if (com.holysteps.app.ui.premium.LocalPremium.current) { content(); return }
    val base = LocalHolyStepsColors.current
    val navy = LocalNavyTheme.current
    val bronze = LocalBronzeTheme.current
    val warm = remember { Paint().apply {
        colorFilter = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
            0.590f, 1.154f, 0.284f, 0f, -107f,
            0.524f, 1.029f, 0.252f, 0f, -107f,
            0.408f, 0.801f, 0.197f, 0f, -107f,
            0f, 0f, 0f, 1f, 0f
        )))
    } }
    Box(
        Modifier.fillMaxSize().drawBehind {
            if (navy) { navyBackdrop(); return@drawBehind }
            if (bronze) { bronzeBackdrop(); return@drawBehind }
            drawRect(Brush.verticalGradient(listOf(Color(0xFF0B0A08), Color(0xFF110E09), Color(0xFF0A0907))))
            drawRect(Brush.radialGradient(listOf(Color(0x806B5420), Color.Transparent), center = Offset(size.width * 0.12f, size.height * 0.08f), radius = size.width * 0.95f))
            drawRect(Brush.radialGradient(listOf(Color(0x5C4A3A16), Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.45f), radius = size.width * 0.8f))
            drawRect(Brush.radialGradient(listOf(Color(0x47594418), Color.Transparent), center = Offset(size.width * 0.35f, size.height * 1.02f), radius = size.width * 1.0f))
        }.drawWithContent {
            drawIntoCanvas { c ->
                c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), warm)
                drawContent()
                c.restore()
            }
        }
    ) {
        CompositionLocalProvider(
            LocalHolyStepsColors provides if (navy) navyPalette(base) else goldPalette(base),
            LocalSolidSurface provides if (navy) Color(0xFF14161C) else Color(0xFF1C1812),
            LocalGlassEdge provides if (navy) 0.42f else if (bronze) 0.34f else 0.22f,
            com.holysteps.app.ui.premium.LocalPremium provides true,
            LocalGoldGlass provides true,
        ) {
            MaterialTheme(colorScheme = goldScheme(MaterialTheme.colorScheme).let { (if (navy) Color(0xFF14161C) else Color(0xFF1C1812)).let { c -> it.copy(surfaceContainerLowest = c, surfaceContainerLow = c, surfaceContainer = c, surfaceContainerHigh = c, surfaceContainerHighest = c) } }) {
                val inset = LocalBarInset.current
                Box(Modifier.fillMaxSize().padding(bottom = inset).consumeWindowInsets(androidx.compose.foundation.layout.PaddingValues(bottom = inset))) {
                    CompositionLocalProvider(LocalBarInset provides 0.dp) { content() }
                }
            }
        }
    }
}
