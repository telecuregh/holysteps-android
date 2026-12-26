package com.holysteps.app.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.imageResource
import com.holysteps.app.data.ThemeMode

// ── Brand accents ─────────────────────────────────────────────────────────────
// One accent: gold on deep navy. The old purple, green and amber names are kept (hundreds of screens use them) but
// now all resolve to the gold family, so nothing off-brand shows as chrome. Deep gold (white text reads at about 5:1)
// for fills on the light page; satin gold for lines and text on navy. Rose stays for period days only.
val PurplePrimary = Color(0xFF8A6A2E)
val PurpleLight = Color(0xFFE2BE76)
val PurpleDark = Color(0xFF6B4F22)
val GreenPrimary = Color(0xFF8A6A2E)
val GreenLight = Color(0xFFE8CC93)
val GreenDark = Color(0xFF3A2C12)
val PinkCycle = Color(0xFFE57A9E)
val GreenCycle = Color(0xFF8FA6D6)
val AmberCycle = Color(0xFFE2BE76)
val PurpleCycle = Color(0xFFC9B48A)
val GoldPrimary = Color(0xFFD9AE5E)
val GoldLight = Color(0xFFE8CC93)

// ── Harmony Design System Tokens (matches design-target.jpg) ──────────────────
/** True while the Sea theme is chosen: the Harmony tokens below turn to slate and champagne (set by HolyStepsTheme). */
internal val SeaActive = androidx.compose.runtime.mutableStateOf(false)
// Harmony Dark is the deep navy page of the Flagship design (no plum); Sea keeps its slate.
val HarmonyPlumTop: Color get() = if (SeaActive.value) Color(0xFF1A2530) else Color(0xFF111612)
val HarmonyPlumMid: Color get() = if (SeaActive.value) Color(0xFF141D27) else Color(0xFF0C100F)
val HarmonyPlumBottom: Color get() = if (SeaActive.value) Color(0xFF0E151D) else Color(0xFF090C0B)
val HarmonyGlow = Color(0x0D3A4A70)        // the faintest cool light (no warm horizon glow)
val HarmonyHalo = Color(0x33E2BE76)        // subtle portrait/hero halo ring, gold
val HarmonyCardFill: Color get() = if (SeaActive.value) Color(0xA81E2A36) else Color(0xEB161E33)    // rich navy glass (slate glass in Sea)
val HarmonyCardTopSheen = Color(0x18F7E3D4)
val HarmonyGoldEdge: Color get() = if (SeaActive.value) Color(0xFFD4BC9E) else Color(0xFFE7CA97)    // thin pale-gold rim (champagne in Sea)
val HarmonyPeachItalic: Color get() = if (SeaActive.value) Color(0xFFECDDC4) else Color(0xFFE8CC93) // gold text: accent lines, references, links
val HarmonyGoldButton: Color get() = if (SeaActive.value) Color(0xFFD4BC9E) else Color(0xFFE2BE76)  // gold as one color (fills use satinGold where they can)
val HarmonyOnGold = Color(0xFF2B2110)

// Four-pillar ring palette, toned to the navy and gold system: two golds, a muted navy blue, and rose for the cycle.
val HarmonyRingFaith = Color(0xFFE8CC93)   // pale gold
val HarmonyRingBody = Color(0xFFE2BE76)    // satin gold
val HarmonyRingMind = Color(0xFF8FA6D6)    // muted navy blue
val HarmonyRingCycle = Color(0xFFE57A9E)   // rose

data class HolyStepsColors(
    val bgDark: Color,
    val bgSurface: Color,
    val bgCard: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val textSubtle: Color,
    val warning: Color,
    val isLight: Boolean,
    val purpleText: Color,
    val greenText: Color,
    val goldText: Color,
    /** The color of faint fills and lines (NeutralOverlay). Unspecified keeps the plain white (dark) or ink (light) veil;
     *  the rich looks tint it so pills and rows read as navy or warm sand instead of gray. */
    val overlayTint: Color = Color.Unspecified,
) {
    fun overlay(alpha: Float): Color = when {
        overlayTint != Color.Unspecified && isLight -> overlayTint.copy(alpha = (alpha * 1.3f).coerceAtMost(1f))
        overlayTint != Color.Unspecified -> overlayTint.copy(alpha = (alpha * 1.15f).coerceAtMost(1f))
        isLight -> Color(0xFF1F1B16).copy(alpha = (alpha * 1.3f).coerceAtMost(1f))
        else -> Color.White.copy(alpha = alpha)
    }
}

/** NeutralOverlay's tint in the rich looks: a cool blue-white on navy, a warm brown on ivory. */
private val RichOverlayDark = Color(0xFF9AB0E8)
private val RichOverlayLight = Color(0xFF5A4218)

private val DarkPalette = HolyStepsColors(
    bgDark = Color(0xFF0C100F),
    bgSurface = Color(0xFF1C201D),
    bgCard = Color(0xFF1C201D),
    textPrimary = Color(0xFFFAF6F2),
    textSecondary = Color(0xFFE6DDD5),
    textMuted = Color(0xFFAEB6C6),
    textSubtle = Color(0xFF9AA3B2),
    warning = Color(0xFFFCA5A5),
    isLight = false,
    purpleText = HarmonyRingFaith,
    greenText = HarmonyRingBody,
    goldText = Color(0xFFE8CC93),
    overlayTint = RichOverlayDark,
)

/** Sea: the slate ring-pattern page, slate glass cards and champagne metal. Dark-family, so everything dark-only still applies. */
private val SeaPalette = DarkPalette.copy(
    bgDark = Color(0xFF0E151D),
    bgSurface = Color(0xFF1F2A35),
    bgCard = Color(0xFF1F2A35),
    textPrimary = Color(0xFFF3EDE4),
    textSecondary = Color(0xFFE2DACE),
    textMuted = Color(0xFFD2C9BC),
    textSubtle = Color(0xFFB4BAC0),
    goldText = Color(0xFFECDDC4),
    overlayTint = Color.Unspecified,
)

/** Harmony Light: warm alabaster page, warm ivory glass, warm ink text (the rich light look). */
private val LightPalette = HolyStepsColors(
    bgDark = Color(0xFFEDE7DC),
    bgSurface = Color(0xF5FCF9F3),
    bgCard = Color(0xF5FCF9F3),
    textPrimary = Color(0xFF17140F),
    textSecondary = Color(0xFF3A332A),
    textMuted = Color(0xFF5A5348),
    textSubtle = Color(0xFF6B6458),
    warning = Color(0xFFA4281B),
    isLight = true,
    purpleText = Color(0xFF7F5C2B),
    greenText = Color(0xFF6E5427),
    goldText = Color(0xFF7F5C2B),
    overlayTint = RichOverlayLight,
)

/** Flagship Dark Canvas v4.0 — deep navy #131B2B, frosted glass, warm gold (does not replace DARK). */
private val CanvasDarkPalette = HolyStepsColors(
    bgDark = Color(0xFF131B2B),
    bgSurface = Color(0xFF1A2233),
    bgCard = Color(0xFF1A2233),
    textPrimary = Color(0xFFF5F0E8),
    textSecondary = Color(0xFFD9D0C4),
    textMuted = Color(0xFFA89F93),
    textSubtle = Color(0xFF7A736A),
    warning = Color(0xFFFCA5A5),
    isLight = false,
    purpleText = HarmonyRingFaith,
    greenText = HarmonyRingBody,
    goldText = Color(0xFFE8D4B0),
)

/** Flagship Light Canvas v4.5, now the one light theme (Light and Pearl open as it): the rich light look, a warm
 *  alabaster page, warm ivory glass, warm ink text and deep polished gold. */
private val CanvasLightPalette = HolyStepsColors(
    bgDark = Color(0xFFEDE7DC),
    bgSurface = Color(0xF5FCF9F3),
    bgCard = Color(0xF5FCF9F3),
    textPrimary = Color(0xFF17140F),
    textSecondary = Color(0xFF3A332A),
    textMuted = Color(0xFF5A5348),
    textSubtle = Color(0xFF6B6458),
    warning = Color(0xFFA4281B),
    isLight = true,
    purpleText = Color(0xFF7F5C2B),
    greenText = Color(0xFF6E5427),
    goldText = Color(0xFF7F5C2B),
    overlayTint = RichOverlayLight,
)

val LinenSerif = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.fraunces_medium, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.fraunces_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.fraunces_italic, androidx.compose.ui.text.font.FontWeight.Normal, androidx.compose.ui.text.font.FontStyle.Italic),
)
/** The elegant serif italic used for Harmony accent lines ("working together as one"). Playfair Display, SIL Open Font License. */
val HarmonySerif = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.playfair_italic, androidx.compose.ui.text.font.FontWeight.Normal, androidx.compose.ui.text.font.FontStyle.Italic)
)
val LinenSans = androidx.compose.ui.text.font.FontFamily(
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.inter_regular, androidx.compose.ui.text.font.FontWeight.Normal),
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.inter_medium, androidx.compose.ui.text.font.FontWeight.Medium),
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.inter_semibold, androidx.compose.ui.text.font.FontWeight.SemiBold),
    androidx.compose.ui.text.font.Font(com.holysteps.app.R.font.inter_bold, androidx.compose.ui.text.font.FontWeight.Bold),
)

val LocalHolyStepsColors = staticCompositionLocalOf { DarkPalette }

val BgDark: Color @Composable get() = LocalHolyStepsColors.current.bgDark
val BgSurface: Color @Composable get() = LocalHolyStepsColors.current.bgSurface
val BgCard: Color @Composable get() = LocalHolyStepsColors.current.bgCard
val TextPrimary: Color @Composable get() = LocalHolyStepsColors.current.textPrimary
val TextSecondary: Color @Composable get() = LocalHolyStepsColors.current.textSecondary
val TextMuted: Color @Composable get() = LocalHolyStepsColors.current.textMuted
val TextSubtle: Color @Composable get() = LocalHolyStepsColors.current.textSubtle
val Warning: Color @Composable get() = LocalHolyStepsColors.current.warning
val IsLightTheme: Boolean @Composable get() = LocalHolyStepsColors.current.isLight

val PurpleText: Color @Composable get() = LocalHolyStepsColors.current.purpleText
val GreenText: Color @Composable get() = LocalHolyStepsColors.current.greenText
val GoldText: Color @Composable get() = LocalHolyStepsColors.current.goldText

private fun hueOf(c: Color): Float {
    val r = c.red; val g = c.green; val b = c.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b); val d = max - min
    if (d < 1e-4f) return 0f
    val h = when (max) {
        r -> ((g - b) / d) % 6f
        g -> (b - r) / d + 2f
        else -> (r - g) / d + 4f
    } * 60f
    return if (h < 0f) h + 360f else h
}

@Composable
fun Color.adaptDeep(): Color {
    if (!IsLightTheme || this.luminance() > 0.22f || this.alpha < 0.99f) return this
    return Color.hsl(hueOf(this), 0.78f, 0.91f)
}

@Composable
fun Deep(argb: Long): Color = Color(argb).adaptDeep()

@Composable
fun NeutralOverlay(alpha: Float): Color = LocalHolyStepsColors.current.overlay(alpha)

/** Every Material container (AlertDialog, DropdownMenu, DatePicker, bottom sheet) paints this
 *  opaque color, so no popup ever shows the screen behind it. */
private fun ColorScheme.solidContainers(solid: Color): ColorScheme = solid.copy(alpha = 1f).let { c ->
    copy(
        surfaceContainerLowest = c, surfaceContainerLow = c, surfaceContainer = c,
        surfaceContainerHigh = c, surfaceContainerHighest = c,
    )
}

private fun colorScheme(p: HolyStepsColors) = colorSchemeBase(p).solidContainers(if (p.isLight) Color(0xFFFBF7F0) else p.bgSurface)

private fun colorSchemeBase(p: HolyStepsColors) = if (p.isLight) {
    lightColorScheme(
        // Deep polished gold (white text on it reads at 5:1).
        primary = Color(0xFF7F5C2B),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF6E5427),
        onSecondary = Color(0xFFFBF8F3),
        background = p.bgDark,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        tertiary = Color(0xFF6E5427),
        outline = Color(0xFFE4DCCF),
        surfaceVariant = Color(0xFFEAE3D8),
        onSurfaceVariant = p.textMuted,
    )
} else {
    darkColorScheme(
        primary = HarmonyGoldButton,
        onPrimary = HarmonyOnGold,
        secondary = HarmonyPeachItalic,
        onSecondary = HarmonyOnGold,
        background = p.bgDark,
        onBackground = p.textPrimary,
        surface = p.bgSurface,
        onSurface = p.textPrimary,
        tertiary = HarmonyRingBody,
    )
}

private fun linenTypography(): Typography {
    val t = Typography()
    fun androidx.compose.ui.text.TextStyle.inter() = copy(fontFamily = LinenSans)
    return t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = LinenSerif), displayMedium = t.displayMedium.copy(fontFamily = LinenSerif),
        displaySmall = t.displaySmall.copy(fontFamily = LinenSerif), headlineLarge = t.headlineLarge.copy(fontFamily = LinenSerif),
        headlineMedium = t.headlineMedium.copy(fontFamily = LinenSerif), headlineSmall = t.headlineSmall.copy(fontFamily = LinenSerif),
        titleLarge = t.titleLarge.inter(), titleMedium = t.titleMedium.inter(), titleSmall = t.titleSmall.inter(),
        bodyLarge = t.bodyLarge.inter(), bodyMedium = t.bodyMedium.inter(), bodySmall = t.bodySmall.inter(),
        labelLarge = t.labelLarge.inter(), labelMedium = t.labelMedium.inter(), labelSmall = t.labelSmall.inter(),
    )
}

/** True when Harmony is the active theme (default). */
val LocalHarmonyTheme = staticCompositionLocalOf { true }

/** Accent text in Harmony: soft peach on Dark, warm ink on Light (peach would vanish on a light page). */
val HarmonyAccent: Color @Composable get() = if (IsLightTheme) Color(0xFF3A2F33) else HarmonyPeachItalic

/** True when the person picked Sea in Profile › Appearance. */
val LocalSeaTheme = staticCompositionLocalOf { false }

/** True when the person picked Gold, Navy, or Bronze in Profile › Appearance. */
val LocalGoldTheme = staticCompositionLocalOf { false }

/** True when Flagship Canvas Dark or Canvas Light is active. */
val LocalCanvasTheme = staticCompositionLocalOf { false }

@Composable
fun HolyStepsTheme(themeMode: ThemeMode = ThemeMode.DARK, content: @Composable () -> Unit) {
    // Gold, Navy and Bronze were retired: anyone still on one gets Dark.
    // Light and Pearl were retired in favor of Canvas Light: anyone still on one gets Canvas Light.
    val mode = when (themeMode) {
        ThemeMode.GOLD, ThemeMode.NAVY, ThemeMode.BRONZE -> ThemeMode.DARK
        ThemeMode.LIGHT, ThemeMode.PEARL -> ThemeMode.CANVAS_LIGHT
        else -> themeMode
    }
    val sea = mode == ThemeMode.SEA
    if (SeaActive.value != sea) SeaActive.value = sea
    val isCanvas = mode == ThemeMode.CANVAS_DARK || mode == ThemeMode.CANVAS_LIGHT
    val palette = when {
        mode == ThemeMode.CANVAS_DARK -> CanvasDarkPalette
        mode == ThemeMode.CANVAS_LIGHT -> CanvasLightPalette
        mode == ThemeMode.LIGHT || mode == ThemeMode.PEARL -> LightPalette
        sea -> SeaPalette
        else -> DarkPalette
    }
    val isGoldFamily = mode == ThemeMode.GOLD || mode == ThemeMode.NAVY || mode == ThemeMode.BRONZE
    // Harmony is the look of Dark, Light, Sea, and the new Canvas themes.
    val isHarmony = mode == ThemeMode.DARK || mode == ThemeMode.LIGHT || sea || isCanvas
    CompositionLocalProvider(
        LocalHolyStepsColors provides palette,
        LocalHarmonyTheme provides isHarmony,
        LocalGoldTheme provides isGoldFamily,
        LocalNavyTheme provides (mode == ThemeMode.NAVY),
        LocalBronzeTheme provides (mode == ThemeMode.BRONZE),
        LocalPearlTheme provides (mode == ThemeMode.PEARL),
        LocalSeaTheme provides sea,
        LocalCanvasTheme provides isCanvas,
    ) {
        MaterialTheme(
            colorScheme = colorScheme(palette),
            typography = if (palette.isLight && !isHarmony) linenTypography() else Typography(),
            content = content
        )
    }
}

private fun contrastOnWhite(c: Color): Float = 1.05f / (c.luminance() + 0.05f)

@Composable
fun Color.readable(): Color = if (IsLightTheme) lightReadable(this) else this

fun lightReadable(c: Color): Color {
    if (c == Color.Unspecified) return c
    val r = c.red; val g = c.green; val b = c.blue
    val max = maxOf(r, g, b); val min = minOf(r, g, b)
    val l0 = (max + min) / 2f
    val s = if (max == min) 0f else (max - min) / (1f - kotlin.math.abs(2f * l0 - 1f))
    if (s < 0.3f || contrastOnWhite(c) >= 5.6f) return c
    val h = hueOf(c)
    var l = l0
    var out = c
    while (contrastOnWhite(out) < 5.6f && l > 0.12f) {
        l -= 0.02f
        out = Color.hsl(h, s, l, c.alpha)
    }
    return out
}

// ── Harmony & Sky glass ───────────────────────────────────────────────────────

val LocalSolidSurface = staticCompositionLocalOf<Color?> { null }

val SolidSurface: Color @Composable get() = LocalSolidSurface.current ?: LocalHolyStepsColors.current.bgSurface

private fun harmonyPalette(base: HolyStepsColors): HolyStepsColors = if (base.isLight) base.copy(
    bgDark = Color.Transparent,
    bgSurface = Color(0xF5FCF9F3),
    bgCard = Color(0xF5FCF9F3),
    overlayTint = RichOverlayLight,
) else base.copy(
    bgDark = Color.Transparent,
    bgSurface = HarmonyCardFill,
    bgCard = HarmonyCardFill,
    textPrimary = Color(0xFFFAF6F2),
    textSecondary = Color(0xFFE6DDD5),
    textMuted = Color(0xFFAEB6C6),
    textSubtle = Color(0xFF9AA3B2),
    purpleText = HarmonyRingFaith,
    greenText = HarmonyRingBody,
    goldText = HarmonyPeachItalic,
    overlayTint = RichOverlayDark,
).let { if (SeaActive.value) it.copy(textPrimary = Color(0xFFF3EDE4), textSecondary = Color(0xFFE2DACE), textMuted = Color(0xFFD2C9BC), textSubtle = Color(0xFFB4BAC0), overlayTint = Color.Unspecified) else it }

private fun glassScheme(cs: ColorScheme, base: HolyStepsColors, solid: Color): ColorScheme = glassSchemeBase(cs, base).solidContainers(solid)

private fun glassSchemeBase(cs: ColorScheme, base: HolyStepsColors): ColorScheme = if (base.isLight) cs else cs.copy(
    primary = HarmonyGoldButton,
    onPrimary = HarmonyOnGold,
    secondary = HarmonyPeachItalic,
    primaryContainer = if (SeaActive.value) Color(0xFF2D2138) else Color(0xFF232C45),
    onPrimaryContainer = Color(0xFFFAF6F2)
)

@Composable
fun PremiumGlass(content: @Composable () -> Unit) {
    if (com.holysteps.app.ui.premium.LocalPremium.current) { content(); return }
    val base = LocalHolyStepsColors.current
    val solid = when {
        base.isLight -> Color(0xFFFBF7F0)
        LocalCanvasTheme.current -> Color(0xFF131B2B)
        LocalSeaTheme.current -> Color(0xFF1A242E)
        else -> Color(0xFF151A17)
    }
    CompositionLocalProvider(
        LocalHolyStepsColors provides harmonyPalette(base),
        LocalSolidSurface provides solid,
        com.holysteps.app.ui.premium.LocalPremium provides true,
    ) {
        MaterialTheme(colorScheme = glassScheme(MaterialTheme.colorScheme, base, solid), content = content)
    }
}

@Composable
fun SkyGlass(content: @Composable () -> Unit) {
    if (com.holysteps.app.ui.premium.LocalPremium.current) { content(); return }
    val latest by androidx.compose.runtime.rememberUpdatedState(content)
    val kept = remember { androidx.compose.runtime.movableContentOf { latest() } }
    if (LocalGoldTheme.current) { GoldGlass { kept() }; return }
    val base = LocalHolyStepsColors.current
    val pearl = LocalPearlTheme.current
    val sea = LocalSeaTheme.current
    // Sea: the ring-pattern picture fills the page behind every screen.
    val seaImage = if (sea) androidx.compose.ui.graphics.ImageBitmap.imageResource(com.holysteps.app.R.drawable.theme_sea) else null
    val harmony = LocalHarmonyTheme.current && !base.isLight
    val harmonyLook = LocalHarmonyTheme.current
    val glass = harmonyPalette(base).let { if (pearl) it.copy(bgSurface = Color(0xC2FFFFFF), bgCard = Color(0xC2FFFFFF)) else it }
    val skySolid = if (base.isLight) Color(0xFFFBF7F0) else if (sea) Color(0xFF1A242E) else Color(0xFF151A17)

    val forced = LocalSkyHour.current
    var hour by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(forced ?: nowHour()) }
    androidx.compose.runtime.LaunchedEffect(forced) {
        if (forced != null) hour = forced
        else while (true) { hour = nowHour(); kotlinx.coroutines.delay(60_000) }
    }
    val tod = skyAt(hour)
    val canvas = LocalCanvasTheme.current
    val sky = when {
        // Light (Canvas Light, which Light opens as): the warm alabaster page.
        base.isLight -> Brush.verticalGradient(listOf(Color(0xFFF1ECE3), Color(0xFFEDE7DC), Color(0xFFE8E1D4)))
        canvas -> Brush.verticalGradient(listOf(Color(0xFF1A2230), Color(0xFF151C28), Color(0xFF0F1520)))
        // Dark: the flat deep navy page.
        harmony -> Brush.verticalGradient(listOf(HarmonyPlumTop, HarmonyPlumMid, HarmonyPlumBottom))
        else -> Brush.verticalGradient(listOf(tod.top, tod.mid, tod.low, tod.bottom))
    }
    val haze = when {
        base.isLight -> Color.Transparent
        canvas -> Color(0x402A3548)
        harmony -> HarmonyGlow
        else -> tod.haze
    }
    val glow = when {
        base.isLight -> Color(0x40FFFFFF)
        canvas -> Color(0x2A3A4A5C)
        harmony -> Color(0x0A9FB4E0)
        else -> tod.glow
    }
    val stars = remember { starField(260) }

    val harmonyFilter = remember(harmonyLook) { androidx.compose.ui.graphics.Paint().apply {
        colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(if (harmonyLook) 1f else 0.84f) })
    } }
    val linenMuted = remember { androidx.compose.ui.graphics.Paint().apply {
        colorFilter = androidx.compose.ui.graphics.ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.6f) })
    } }

    Box(
        Modifier.fillMaxSize().drawBehind {
            if (pearl) { pearlBackdrop(); return@drawBehind }
            if (seaImage != null) {
                drawRect(Color(0xFF1B2530))
                val scale = maxOf(size.width / seaImage.width, size.height / seaImage.height)
                val w = (seaImage.width * scale).toInt(); val h = (seaImage.height * scale).toInt()
                drawImage(
                    seaImage,
                    dstOffset = androidx.compose.ui.unit.IntOffset(((size.width - w) / 2f).toInt(), ((size.height - h) / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(w, h),
                )
                // Deep water: the rings stay, the page sinks deeper toward the bottom, with champagne light from above
                // and a teal glow below, so text and cards read (iPhone: HSBackground).
                drawRect(Brush.verticalGradient(listOf(Color(0xFF16202A).copy(alpha = 0.38f), Color(0xFF0B1219).copy(alpha = 0.70f))))
                drawRect(Brush.radialGradient(listOf(Color(0xFFD4BC9E).copy(alpha = 0.14f), Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.05f), radius = size.width * 0.9f))
                drawRect(Brush.radialGradient(listOf(Color(0xFF3E7C86).copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.08f, size.height * 0.8f), radius = size.width * 0.8f))
                return@drawBehind
            }
            drawRect(sky)
            drawRect(Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.16f), radius = size.width * 0.85f))
            drawRect(Brush.radialGradient(listOf(haze, Color.Transparent), center = Offset(size.width * 0.5f, size.height * 0.44f), radius = size.width * 0.95f))
            if (harmony && canvas) {
                // Canvas Dark keeps its violet aurora at the top right and its soft vignette.
                drawRect(Brush.radialGradient(listOf(Color(0xFF6E4FB8).copy(alpha = 0.16f), Color.Transparent), center = Offset(size.width * 0.9f, size.height * 0.03f), radius = size.width * 0.8f))
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.32f)), center = Offset(size.width * 0.5f, size.height * 0.5f), radius = size.height * 0.75f))
            } else if (harmony) {
                // Dark: only a very faint cool vignette at the edges, for depth (no aurora, no warm glow).
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Color(0xFF04060C).copy(alpha = 0.22f)), center = Offset(size.width * 0.5f, size.height * 0.5f), radius = size.height * 0.75f))
            }
            if (!base.isLight && !harmony) {
                val h = minOf(size.height, size.width * 2.2f)
                stars.forEach { (x, y, a) ->
                    val fade = (1f - y).coerceIn(0f, 1f)
                    if (tod.stars > 0.01f) drawCircle(Color.White.copy(alpha = a * fade * tod.stars), radius = if (a > 0.6f) 1.6f else 1f, center = Offset(x * size.width, y * h))
                }
            }
        }.drawWithContent {
            drawIntoCanvas { c ->
                c.saveLayer(androidx.compose.ui.geometry.Rect(Offset.Zero, size), if (base.isLight && !harmonyLook) linenMuted else harmonyFilter)
                drawContent()
                c.restore()
            }
        }
    ) {
        CompositionLocalProvider(
            LocalHolyStepsColors provides glass,
            LocalSolidSurface provides skySolid,
            com.holysteps.app.ui.premium.LocalPremium provides true,
        ) {
            androidx.compose.material3.MaterialTheme(colorScheme = glassScheme(androidx.compose.material3.MaterialTheme.colorScheme, base, skySolid).let {
                if (pearl) it.copy(outline = Color(0xFF7D7466), surfaceContainerHighest = Color(0xFFD9D2C4)) else it
            }) {
                val inset = LocalBarInset.current
                // The tab bar's height is already taken off: tell inset-aware children (imePadding) so the keyboard
                // lifts the page by only what it covers beyond the bar, not keyboard + bar (which squeezed chat's input).
                Box(Modifier.fillMaxSize().padding(bottom = inset).consumeWindowInsets(androidx.compose.foundation.layout.PaddingValues(bottom = inset))) {
                    CompositionLocalProvider(LocalBarInset provides 0.dp) { kept() }
                }
            }
        }
    }
}

val LocalBarInset = staticCompositionLocalOf { 0.dp }

@Composable
fun BarSafe(content: @Composable () -> Unit) {
    val inset = LocalBarInset.current
    Box(Modifier.fillMaxSize().background(LocalHolyStepsColors.current.bgDark).padding(bottom = inset).consumeWindowInsets(androidx.compose.foundation.layout.PaddingValues(bottom = inset))) {
        CompositionLocalProvider(LocalBarInset provides 0.dp) { content() }
    }
}

val LocalSkyHour = androidx.compose.runtime.staticCompositionLocalOf<Float?> { null }

private fun nowHour(): Float = java.time.LocalTime.now().let { it.hour + it.minute / 60f }

private class SkyTone(val top: Color, val mid: Color, val low: Color, val bottom: Color, val haze: Color, val glow: Color, val stars: Float)

private val NIGHT = SkyTone(Color(0xFF0C0D13), Color(0xFF111219), Color(0xFF0E0F15), Color(0xFF09090D), Color(0x24A08670), Color(0x146E6A8C), 1f)
private val DAWN = SkyTone(Color(0xFF171B33), Color(0xFF332B45), Color(0xFF4E3438), Color(0xFF1E1619), Color(0x55D49A72), Color(0x1F8C8AB4), 0.35f)
private val DAY = SkyTone(Color(0xFF1D3247), Color(0xFF26394B), Color(0xFF1E2C38), Color(0xFF131A21), Color(0x24A9C2CC), Color(0x3398BEDC), 0f)
private val DUSK = SkyTone(Color(0xFF1C1730), Color(0xFF3A2440), Color(0xFF552A2C), Color(0xFF1A1012), Color(0x55DC8C5A), Color(0x1A9A7AB0), 0.25f)

private val SKY_KEYS = listOf(0f to NIGHT, 4.5f to NIGHT, 6.5f to DAWN, 9f to DAY, 16f to DAY, 18.5f to DUSK, 20.5f to NIGHT, 24f to NIGHT)

private fun skyAt(hour: Float): SkyTone {
    val h = hour.coerceIn(0f, 24f)
    val i = SKY_KEYS.indexOfLast { it.first <= h }.coerceIn(0, SKY_KEYS.size - 2)
    val (h0, a) = SKY_KEYS[i]; val (h1, b) = SKY_KEYS[i + 1]
    val t = if (h1 > h0) ((h - h0) / (h1 - h0)).coerceIn(0f, 1f) else 0f
    val e = t * t * (3f - 2f * t)
    fun c(x: Color, y: Color) = androidx.compose.ui.graphics.lerp(x, y, e)
    return SkyTone(c(a.top, b.top), c(a.mid, b.mid), c(a.low, b.low), c(a.bottom, b.bottom), c(a.haze, b.haze), c(a.glow, b.glow), a.stars + (b.stars - a.stars) * e)
}

private fun starField(n: Int): List<Triple<Float, Float, Float>> {
    val r = java.util.Random(7L)
    return List(n) { Triple(r.nextFloat(), r.nextFloat(), 0.15f + r.nextFloat() * r.nextFloat() * 0.7f) }
}

// ── Premium look helpers ─────────────────────────────────────────────────────

val PremiumDark: Boolean @Composable get() = com.holysteps.app.ui.premium.LocalPremium.current && !LocalHolyStepsColors.current.isLight

val PremiumPill = Color(0x38E8CC93)

@Composable
fun accentFill(c: Color): Color = if (PremiumDark) HarmonyGoldButton else c

val PremiumText: Color @Composable get() = if (PremiumDark) HarmonyOnGold else Color.Unspecified

/** Label color for a button filled with accentFill(c): dark ink on gold (8.9:1), otherwise whichever of
 *  white or dark ink reads better on the fill. Never white on gold. */
@Composable
fun onAccent(c: Color): Color {
    val fill = accentFill(c)
    if (PremiumDark) return HarmonyOnGold
    val l = fill.luminance()
    val white = 1.05f / (l + 0.05f)
    val dark = (l + 0.05f) / (HarmonyOnGold.luminance() + 0.05f)
    return if (white >= dark) Color.White else HarmonyOnGold
}

@Composable
fun accentTrack(c: Color): Color = if (PremiumDark) HarmonyGoldButton else c

@Composable
fun cardBrush(b: Brush): Brush = if (PremiumDark) (if (RichDark) richGlassBrush(false) else androidx.compose.ui.graphics.SolidColor(BgSurface)) else b

@Composable
fun sheetBrush(b: Brush): Brush = if (PremiumDark) androidx.compose.ui.graphics.SolidColor(SolidSurface) else b

@Composable
fun sheetFill(c: Color): Color = if (PremiumDark) SolidSurface else c

@Composable
fun pickFillFor(c: Color): Color = if (PremiumDark) Color(0x2EE2BE76) else c

@Composable
fun pickRingFor(c: Color): Color = if (PremiumDark) HarmonyGoldEdge else c

@Composable
fun headerBrush(b: Brush): Brush = if (PremiumDark) androidx.compose.ui.graphics.SolidColor(Color.Transparent) else b
