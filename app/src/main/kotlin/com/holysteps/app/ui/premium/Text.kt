package com.holysteps.app.ui.premium

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp

val LocalPremium = staticCompositionLocalOf { false }

/** Set to true by a container that paints a dark photo or fill under its text in the white theme, so that text keeps its own light color. */
val LocalOnDark = staticCompositionLocalOf { false }

/** In the white theme, text colors chosen for the dark theme (peach, pale gold, pastel rings, faded grays) can vanish on the light page.
 *  Any text color too faint to read there is darkened, keeping its hue, until it reads clearly (at least 4.5:1, the WCAG AA level for
 *  body text), and heavily faded text is made more solid. Near-white text is left alone: it sits on a photo or a dark button. */
/** Set to true by a container that paints a light fill (a pale chip, a white button) under its text in the dark themes, so
 *  that text keeps its own dark color. */
val LocalOnLight = staticCompositionLocalOf { false }

/** In the dark themes (Dark and Sea), a mid-tone text color chosen for a light page or a bright chip (a strong purple,
 *  green, red or pink) can sink into the cards, most of all on Sea's slate. Any such color is lifted, keeping its hue,
 *  until it reads (4.5:1, WCAG AA) against the theme's cards; faded text is made more solid. Near-black and darker colors
 *  (luminance under 0.10) are left alone: they sit on gold buttons, white buttons and pale chips. */
@Composable
internal fun darkSafe(c: Color): Color {
    if (c == Color.Unspecified || c.alpha == 0f || LocalOnLight.current) return c
    val solid = c.copy(alpha = 1f)
    if (solid.luminance() < 0.10f) return c
    // The cards' luminance: Sea's slate glass is a little lighter than Dark's plum.
    val card = if (com.holysteps.app.ui.theme.LocalSeaTheme.current) 0.024f else 0.010f
    val a = c.alpha
    // What the eye gets: the color seen through its own transparency over the card.
    fun contrast(x: Color, alpha: Float): Float {
        val l = alpha * x.luminance() + (1f - alpha) * card
        return (maxOf(l, card) + 0.05f) / (minOf(l, card) + 0.05f)
    }
    if (contrast(solid, a) >= 4.5f) return c
    val hsl = FloatArray(3)
    androidx.core.graphics.ColorUtils.colorToHSL(solid.toArgb(), hsl)
    var l = hsl[2]
    var out = solid
    while (contrast(out, a) < 4.5f && l < 0.96f) {
        l += 0.02f
        out = Color(androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], l)))
    }
    return out.copy(alpha = if (contrast(out, a) < 4.5f) maxOf(a, 0.85f) else a)
}

@Composable
internal fun lightSafe(c: Color): Color {
    if (c != Color.Unspecified && c.alpha != 0f && !com.holysteps.app.ui.theme.IsLightTheme) return darkSafe(c)
    if (c == Color.Unspecified || c.alpha == 0f || !com.holysteps.app.ui.theme.IsLightTheme || LocalOnDark.current) return c
    val solid = c.copy(alpha = 1f)
    if (solid.luminance() >= 0.88f) return c
    // The warm alabaster page (luminance about 0.80) and its ivory cards: text is deepened until it reads on both.
    val page = 0.80f
    fun contrast(x: Color) = (page + 0.05f) / (x.luminance() + 0.05f)
    var out = solid
    if (contrast(out) < 4.5f) {
        val hsl = FloatArray(3)
        androidx.core.graphics.ColorUtils.colorToHSL(solid.toArgb(), hsl)
        var l = hsl[2]
        while (contrast(out) < 4.5f && l > 0.08f) {
            l -= 0.02f
            out = Color(androidx.core.graphics.ColorUtils.HSLToColor(floatArrayOf(hsl[0], hsl[1], l)))
        }
    }
    return out.copy(alpha = if (c.alpha < 0.85f) maxOf(c.alpha, 0.85f) else c.alpha)
}

private fun isEmojiCodePoint(cp: Int): Boolean =
    cp in 0x1F000..0x1FAFF || cp in 0x2600..0x2712 || cp in 0x2718..0x27BF || cp == 0x2B50 || cp == 0x2B06 ||
        cp in 0x2194..0x21FF || cp == 0xFE0F || cp == 0x200D || cp == 0x20E3 || cp in 0xE0020..0xE007F

internal fun stripEmoji(s: String): String {
    if (s.none { it.code >= 0x2190 }) return s
    val b = StringBuilder(s.length)
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        if (!isEmojiCodePoint(cp)) b.appendCodePoint(cp)
        i += Character.charCount(cp)
    }
    return b.toString().replace(Regex("[ \t]{2,}"), " ").replace(Regex("(?m)^ +| +$"), "")
}

internal fun iconFor(emoji: String): ImageVector? = when (emoji.replace("️", "")) {
    "🔥" -> Icons.Outlined.LocalFireDepartment
    "🕊", "🙏", "🤲", "🙌" -> Icons.Outlined.VolunteerActivism
    "👑", "🏆", "🥇", "🥈", "🥉", "🏅" -> Icons.Outlined.WorkspacePremium
    "🌿", "🌱", "🌳", "🌸", "🌼", "🌹" -> Icons.Outlined.Spa
    "✨", "🌟", "⭐" -> Icons.Outlined.WbSunny
    "🎉" -> Icons.Outlined.Celebration
    "🛡", "🔑" -> Icons.Outlined.Shield
    "🔒" -> Icons.Outlined.Lock
    "👣", "🚶", "🏃", "👟", "🥾", "🚶‍♂", "🦵" -> Icons.AutoMirrored.Outlined.DirectionsWalk
    "⚡", "🔋" -> Icons.Outlined.Bolt
    "📖", "📓", "📚", "✝" -> Icons.AutoMirrored.Outlined.MenuBook
    "💬", "💭" -> Icons.Outlined.ChatBubbleOutline
    "✅" -> Icons.Outlined.CheckCircle
    "🌙", "😴", "🌗" -> Icons.Outlined.Bedtime
    "🎯" -> Icons.Outlined.TrackChanges
    "💪", "🏋", "🤸" -> Icons.Outlined.FitnessCenter
    "💛", "❤", "💗", "💞", "💚", "💓", "💔" -> Icons.Outlined.FavoriteBorder
    "📈", "📊" -> Icons.AutoMirrored.Outlined.TrendingUp
    "🤝" -> Icons.Outlined.Handshake
    "☀", "🌅", "🌄" -> Icons.Outlined.WbSunny
    "🎧", "🎙", "🎶", "🎵" -> Icons.Outlined.Headphones
    "🧭", "🗺", "📍" -> Icons.Outlined.Explore
    "🧠", "🧘" -> Icons.Outlined.SelfImprovement
    "📡" -> Icons.Outlined.Sensors
    "⚠", "🚨" -> Icons.Outlined.WarningAmber
    "🎁" -> Icons.Outlined.CardGiftcard
    "🏠", "🏡" -> Icons.Outlined.Home
    "🛤", "🏞", "⛰", "🏔" -> Icons.Outlined.Landscape
    "🕯", "💡" -> Icons.Outlined.Lightbulb
    "📅", "📆", "🕒" -> Icons.Outlined.CalendarMonth
    "💧" -> Icons.Outlined.WaterDrop
    "🌧", "☁", "🌦" -> Icons.Outlined.Cloud
    "🌊" -> Icons.Outlined.Waves
    "🌌", "🌃" -> Icons.Outlined.NightsStay
    "🔇" -> Icons.AutoMirrored.Outlined.VolumeOff
    "🧸", "👶", "🍼" -> Icons.Outlined.ChildCare
    "🩺", "🏥" -> Icons.Outlined.MedicalServices
    "📋", "📝", "✏", "✍" -> Icons.Outlined.EditNote
    "👤", "🧍", "👨", "👩" -> Icons.Outlined.Person
    "👨‍👩‍👧", "👪" -> Icons.Outlined.People
    "🔁", "🔄", "↩" -> Icons.Outlined.Refresh
    "🚴" -> Icons.AutoMirrored.Outlined.DirectionsBike
    "🚗" -> Icons.Outlined.DirectionsCar
    "🔔" -> Icons.Outlined.NotificationsNone
    "🔕" -> Icons.Outlined.NotificationsOff
    "⚔" -> Icons.Outlined.Shield
    "☦" -> Icons.Outlined.Church
    "🪑" -> Icons.Outlined.Chair
    "🗑" -> Icons.Outlined.DeleteOutline
    "📷" -> Icons.Outlined.PhotoCamera
    "📏" -> Icons.Outlined.Straighten
    "⌚" -> Icons.Outlined.Watch
    "⛪", "🏛" -> Icons.Outlined.Church
    "🙂", "😊", "😄" -> Icons.Outlined.SentimentSatisfied
    "😐", "😶", "😕", "🤔" -> Icons.Outlined.SentimentNeutral
    "😞", "🙁", "😟", "😫" -> Icons.Outlined.SentimentDissatisfied
    "🪫" -> Icons.Outlined.BatteryAlert
    "⏱", "⏰" -> Icons.Outlined.Timer
    "🌐", "🌍" -> Icons.Outlined.Language
    "ℹ" -> Icons.Outlined.Info
    "➤" -> Icons.AutoMirrored.Outlined.ArrowForward
    "⬆" -> Icons.Outlined.ArrowUpward
    "🫁" -> Icons.Outlined.Air
    "🌀", "🌪", "🌫" -> Icons.Outlined.Air
    "🎓", "🏫" -> Icons.Outlined.School
    "🛒" -> Icons.Outlined.ShoppingCart
    "💎", "💍" -> Icons.Outlined.Diamond
    "💼" -> Icons.Outlined.Work
    "🗂" -> Icons.Outlined.Folder
    "💵" -> Icons.Outlined.Payments
    "🤰" -> Icons.Outlined.PregnantWoman
    "✈" -> Icons.Outlined.Flight
    "⛓" -> Icons.Outlined.Link
    "🆔" -> Icons.Outlined.Badge
    "👏", "👍" -> Icons.Outlined.ThumbUp
    "⏸" -> Icons.Outlined.PauseCircle
    "💳" -> Icons.Outlined.CreditCard
    "📦" -> Icons.Outlined.Inventory2
    "🎂" -> Icons.Outlined.Cake
    "🤎" -> Icons.Outlined.Gesture
    "🤍" -> Icons.Outlined.Layers
    else -> null
}

@Composable
private fun EmojiIcon(text: String, color: Color, fontSize: TextUnit, style: TextStyle, modifier: Modifier) {
    val size = when {
        fontSize.isSpecified -> fontSize
        style.fontSize.isSpecified -> style.fontSize
        else -> 16.sp
    }
    val dp = with(LocalDensity.current) { (size.value * 1.15f).sp.toDp() }
    val tint = lightSafe(if (color != Color.Unspecified) color else com.holysteps.app.ui.theme.TextSecondary)
    Icon(iconFor(text.trim()) ?: Icons.Outlined.Circle, contentDescription = null, tint = tint, modifier = modifier.size(dp))
}

/** Pure: the spoken name of a glyph drawn as a whole button ("‹" and "←" are always Back), or null. A "✕" names
 *  itself where it is drawn, since it closes in some places and deletes in others. */
fun glyphLabel(text: String): String? = when (text.trim()) {
    "‹", "←" -> "Back"
    else -> null
}

@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val said = com.holysteps.app.i18n.tr(text)
    var shown = said
    // A back button drawn as a bare glyph ("‹") gets a spoken name, or TalkBack reads "angle quotation mark".
    @Suppress("NAME_SHADOWING")
    val modifier = glyphLabel(text)?.let { label ->
        modifier.then(Modifier.semantics { contentDescription = com.holysteps.app.i18n.tr(label) })
    } ?: modifier
    if (LocalPremium.current) {
        shown = stripEmoji(said)
        if (shown.isBlank() && text.isNotBlank()) {
            if (iconFor(text.trim()) != null) EmojiIcon(text, color, fontSize, style, modifier)
            return
        }
    }
    val (fam, weight) = harmonyAndLinenType(fontFamily, fontSize, fontStyle, fontWeight)
    androidx.compose.material3.Text(
        text = shown, modifier = modifier, color = lightSafe(color), fontSize = fontSize, fontStyle = fontStyle, fontWeight = weight,
        fontFamily = fam, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
        lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        onTextLayout = onTextLayout, style = style,
    )
}

@Composable
fun Text(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    inlineContent: Map<String, InlineTextContent> = mapOf(),
    onTextLayout: (TextLayoutResult) -> Unit = {},
    style: TextStyle = LocalTextStyle.current,
) {
    val said = if (text.spanStyles.isEmpty() && text.paragraphStyles.isEmpty()) AnnotatedString(com.holysteps.app.i18n.tr(text.text)) else text
    val (fam, weight) = harmonyAndLinenType(fontFamily, fontSize, fontStyle, fontWeight)
    androidx.compose.material3.Text(
        text = said, modifier = modifier, color = lightSafe(color), fontSize = fontSize, fontStyle = fontStyle, fontWeight = weight,
        fontFamily = fam, letterSpacing = letterSpacing, textDecoration = textDecoration, textAlign = textAlign,
        lineHeight = lineHeight, overflow = overflow, softWrap = softWrap, maxLines = maxLines, minLines = minLines,
        inlineContent = inlineContent, onTextLayout = onTextLayout, style = style,
    )
}

@Composable
private fun harmonyAndLinenType(family: FontFamily?, size: TextUnit, style: FontStyle?, weight: FontWeight?): Pair<FontFamily?, FontWeight?> {
    if (family != null) return family to weight
    val isLight = com.holysteps.app.ui.theme.IsLightTheme
    // Harmony (both Dark and Light): clean Inter for everything, elegant Playfair for italic accent lines.
    val isHarmony = com.holysteps.app.ui.theme.LocalHarmonyTheme.current && !com.holysteps.app.ui.theme.LocalPearlTheme.current
    if (isHarmony) {
        return if (style == FontStyle.Italic) {
            com.holysteps.app.ui.theme.HarmonySerif to FontWeight.Normal
        } else {
            com.holysteps.app.ui.theme.LinenSans to weight
        }
    }
    if (!isLight) return null to weight
    val serif = style == FontStyle.Italic || (size.isSpecified && size.isSp && size.value >= 20f)
    if (!serif) return com.holysteps.app.ui.theme.LinenSans to weight
    val w = if (style == FontStyle.Italic) FontWeight.Normal
        else if (weight != null && weight >= FontWeight.Bold) FontWeight.SemiBold else FontWeight.Medium
    return com.holysteps.app.ui.theme.LinenSerif to w
}
