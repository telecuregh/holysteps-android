package com.holysteps.app.ui.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0F0A1E)
val BgSurface = Color(0xFF1A1035)
val BgCard = Color(0xFF1A1035)
val PurplePrimary = Color(0xFF8B5CF6)
val PurpleLight = Color(0xFFA78BFA)
val PurpleDark = Color(0xFF6C3CE1)
val GreenPrimary = Color(0xFF059669)
val GreenLight = Color(0xFF34D399)
val GreenDark = Color(0xFF064E3B)
val PinkCycle = Color(0xFFF43F5E)
val GreenCycle = Color(0xFF10B981)
val AmberCycle = Color(0xFFF59E0B)
val PurpleCycle = Color(0xFF8B5CF6)
val TextPrimary = Color(0xFFFFFFFF)
val TextMuted = Color(0xFF9CA3AF)
val TextSubtle = Color(0xFF6B7280)
val Warning = Color(0xFFFCA5A5)

private val DarkColorScheme = darkColorScheme(
    primary = PurplePrimary,
    onPrimary = Color.White,
    secondary = PurpleLight,
    onSecondary = Color.White,
    background = BgDark,
    onBackground = TextPrimary,
    surface = BgSurface,
    onSurface = TextPrimary,
    tertiary = GreenPrimary,
)

@Composable
fun HolyStepsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography(),
        content = content
    )
}
