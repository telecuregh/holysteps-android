package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.holysteps.app.data.TeenHome
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.BackTap
import com.holysteps.app.ui.components.ChartRose
import com.holysteps.app.ui.components.EmojiLineIcon
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.components.ScreenPhoto
import com.holysteps.app.ui.theme.*

/**
 * Teen Mode's look, built from the adult app's own pieces (GlassCard, the gold button, the line-icon set, the photo
 * header) so a teen's screens match the adult ones; the teen Home has its own design (below). Icons are vector line icons in the app's gold and
 * rose; no emoji is drawn. Nothing here loops or moves on its own.
 */

/** A round gold-rimmed badge holding a line icon (the same as the Home step rows). */
@Composable
internal fun TeenBadge(emoji: String, size: androidx.compose.ui.unit.Dp = 36.dp, tint: Color = GoldText) {
    Box(Modifier.size(size).clip(CircleShape).background(HarmonyGoldButton.copy(alpha = 0.14f))
        .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.40f), CircleShape), contentAlignment = Alignment.Center) {
        EmojiLineIcon(emoji, tint = tint, size = size * 0.5f)
    }
}

/** One glass card, as on the adult screens: a gold line icon in a badge, a title, a small line, a chevron when it opens something. */
@Composable
internal fun TeenCard(
    title: String, body: String? = null, emoji: String = "", onClick: (() -> Unit)? = null,
    done: Boolean = false, locked: Boolean = false, content: @Composable ColumnScope.() -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(20.dp)
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().let {
        if (onClick != null) it.clip(shape).clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() } else it
    }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (emoji.isNotBlank()) { TeenBadge(emoji); Spacer(Modifier.width(12.dp)) }
            Column(Modifier.weight(1f)) {
                Text(tr(title), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp)
                if (body != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(body, color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                }
            }
            if (done) { Spacer(Modifier.width(8.dp)); Icon(Icons.Outlined.CheckCircle, contentDescription = tr("Done"), tint = HarmonyRingBody, modifier = Modifier.size(20.dp)) }
            if (locked) { Spacer(Modifier.width(8.dp)); Icon(Icons.Outlined.Lock, contentDescription = tr("Locked"), tint = TextMuted, modifier = Modifier.size(18.dp)) }
            if (onClick != null && !done) { Spacer(Modifier.width(6.dp)); Text("›", color = TextMuted, fontSize = 20.sp) }
        }
        content()
    }
}

@Composable
internal fun TeenBullets(lines: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
        lines.forEach {
            Row(verticalAlignment = Alignment.Top) {
                Text("•", color = HarmonyAccent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(8.dp))
                Text(tr(it), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
    }
}

/** The adult gold button, with an optional line icon. */
@Composable
internal fun TeenButton(label: String, enabled: Boolean = true, icon: ImageVector? = null, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Button(onClick = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }, enabled = enabled,
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp).heightIn(min = 48.dp),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold,
            disabledContainerColor = HarmonyGoldButton.copy(alpha = 0.35f), disabledContentColor = HarmonyOnGold.copy(alpha = 0.6f))) {
        if (icon != null) { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)) }
        Text(tr(label), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = HarmonyOnGold)
    }
}

/** A small bold group label between lists of cards. */
@Composable
internal fun TeenGroupLabel(text: String) {
    Text(tr(text), color = TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 24.dp, top = 14.dp, bottom = 2.dp).semantics { heading() })
}

/** A quiet note under a card (small, muted). */
@Composable
internal fun TeenNote(text: String, modifier: Modifier = Modifier) {
    Text(text, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, modifier = modifier.padding(horizontal = 24.dp, vertical = 6.dp))
}

/**
 * A teen detail screen with the adult detail look: a back link, an optional photo that fades into the page, a small
 * icon label, the title and a line of explanation. [label] may start with an emoji; it is drawn as a line icon.
 */
@Composable
internal fun TeenScaffold(
    label: String, title: String, subtitle: String?, onBack: () -> Unit, photo: Int? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val first = label.trim().firstOrNull()
    val hasIcon = first != null && !first.isLetterOrDigit()
    val iconEmoji = if (hasIcon) label.trim().substringBefore(' ') else ""
    val labelText = if (hasIcon) label.trim().substringAfter(' ', "") else label
    val accent = PurplePrimary.readable()
    Column(Modifier.fillMaxSize().background(BgDark).imePadding().verticalScroll(rememberScrollState()).padding(bottom = 60.dp)) {
        Text("← Back", color = TextMuted, fontSize = 13.sp,
            modifier = Modifier.padding(top = 40.dp, start = 20.dp).then(BackTap.modifier(onBack)))
        if (photo != null) ScreenPhoto(photo, height = 170.dp)
        Column(Modifier.fillMaxWidth().padding(top = if (photo != null) 0.dp else 6.dp, start = 20.dp, end = 20.dp, bottom = 14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (hasIcon) { EmojiLineIcon(iconEmoji, tint = accent, size = 14.dp); Spacer(Modifier.width(6.dp)) }
                Text(tr(labelText), color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Text(tr(title), color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.semantics { heading() })
            if (subtitle != null) {
                Spacer(Modifier.height(4.dp))
                Text(tr(subtitle), color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
        }
        content()
    }
}

/** One symptom a teen can log: its words, its line icon and its color. */
internal data class TeenSymptomLook(val label: String, val icon: ImageVector, val tint: Color)

internal fun teenSymptomLook(s: String): TeenSymptomLook = when (s) {
    "cramps" -> TeenSymptomLook("Cramps", Icons.Outlined.WaterDrop, Color(0xFFE57A9E))
    "mood" -> TeenSymptomLook("Mood swings", Icons.Outlined.Mood, Color(0xFFB28BE0))
    "energy" -> TeenSymptomLook("Low energy", Icons.Outlined.Bolt, Color(0xFFE2BE76))
    "sleep" -> TeenSymptomLook("Poor sleep", Icons.Outlined.Bedtime, Color(0xFF7FA8EC))
    "skin" -> TeenSymptomLook("Breakouts", Icons.Outlined.Face, Color(0xFFF0A6B9))
    "headache" -> TeenSymptomLook("Headache", Icons.Outlined.Healing, Color(0xFFD8A9C9))
    "bloating" -> TeenSymptomLook("Bloating", Icons.Outlined.Air, Color(0xFF8FD0A8))
    "tender" -> TeenSymptomLook("Tender chest", Icons.Outlined.FavoriteBorder, Color(0xFFEFA4B8))
    else -> TeenSymptomLook(s, Icons.Outlined.RadioButtonUnchecked, Color(0xFFE2BE76))
}

/** The adult two-per-row symptom chips (same shape, rim and spacing), each with its own icon and color; the icon becomes a check when chosen. */
@Composable
internal fun TeenSymptomChips(symptoms: List<String>, selected: Set<String>, onToggle: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    symptoms.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            row.forEach { s ->
                val look = teenSymptomLook(s)
                val isSel = s in selected
                val shape = RoundedCornerShape(10.dp)
                Row(
                    Modifier.weight(1f).padding(vertical = 4.dp).clip(shape)
                        .background(if (isSel) look.tint.copy(alpha = 0.20f) else BgSurface)
                        .border(1.dp, if (isSel) look.tint else HarmonyGoldEdge.copy(alpha = 0.22f), shape)
                        .selectable(selected = isSel, role = Role.Checkbox) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle(s) }
                        .heightIn(min = 48.dp).padding(horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
                ) {
                    Icon(if (isSel) Icons.Outlined.Check else look.icon, contentDescription = null, tint = look.tint, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(tr(look.label), color = if (isSel) TextPrimary else TextSecondary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

// ── The teen Home (the owner's design, Dec 10 2026) ─────────────────────────
// A deep navy page, see-through glass cards with thin light rims, gold line icons and one gold-framed verse card.
// Light theme: the warm alabaster page with the rich ivory glass. Nothing moves on its own.

/** The gold of the teen Home's icons and accents: satin gold on navy, the deep polished gold on the light page. */
internal val TeenGold: Color @Composable get() = if (IsLightTheme) GoldText else Color(0xFFE2BE76)

/** The pale gold of the verse and its reference. */
private val TeenVerseGold: Color @Composable get() = if (IsLightTheme) GoldText else Color(0xFFE8CC93)

/** The teen Home's page, fixed behind the scrolling content. */
@Composable
internal fun TeenHomeBackdrop(content: @Composable BoxScope.() -> Unit) {
    val light = IsLightTheme
    Box(Modifier.fillMaxSize().drawBehind {
        if (light) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFFF1ECE3), Color(0xFFEDE7DC), Color(0xFFE8E1D4))))
            return@drawBehind
        }
        val w = size.width; val h = size.height
        drawRect(Brush.verticalGradient(0f to Color(0xFF151D2B), 0.16f to Color(0xFF1E2938), 0.55f to Color(0xFF1A2637), 1f to Color(0xFF1C2633)))
        // A soft warm light at the top right and the lower right, and a cooler blue on the left, as in the design.
        drawRect(Brush.radialGradient(listOf(Color(0x5C4F4A3A), Color.Transparent), center = Offset(w, h * 0.12f), radius = (w * 0.95f).coerceAtLeast(1f)))
        drawRect(Brush.radialGradient(listOf(Color(0x40494434), Color.Transparent), center = Offset(w, h * 0.80f), radius = (w * 0.85f).coerceAtLeast(1f)))
        drawRect(Brush.radialGradient(listOf(Color(0x33203A5E), Color.Transparent), center = Offset(0f, h * 0.48f), radius = (w * 0.9f).coerceAtLeast(1f)))
    }, content = content)
}

/** A see-through glass card: a faint white veil over the navy with a hairline rim, brighter at the top (Light: ivory glass). */
@Composable
internal fun Modifier.teenGlass(shape: Shape): Modifier =
    if (IsLightTheme) this.clip(shape).background(richGlassBrush(true)).border(1.dp, richRimBrush(true), shape)
    else this.clip(shape).background(Brush.verticalGradient(listOf(Color(0x21FFFFFF), Color(0x12FFFFFF))))
        .border(1.dp, Brush.verticalGradient(listOf(Color(0x3DFFFFFF), Color(0x17FFFFFF))), shape)

/**
 * "Hi, {name}" and, on the right, the "Teen Mode • private on this phone" pill (opens Teen Mode). The greeting keeps
 * up to about half the row; the pill takes the rest and wraps to two lines on a narrow phone.
 */
@Composable
internal fun TeenHomeHeader(greeting: String, onTeenMode: () -> Unit) {
    val light = IsLightTheme
    val pill = RoundedCornerShape(50)
    BoxWithConstraints(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp)) {
        val greetingMax = maxWidth * 0.52f
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(greeting, color = TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = greetingMax).semantics { heading() })
            Spacer(Modifier.width(10.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                Box(Modifier.heightIn(min = 48.dp).clip(pill).clickable(role = Role.Button, onClick = onTeenMode), contentAlignment = Alignment.Center) {
                    Row(Modifier.clip(pill).background(if (light) Color.White.copy(alpha = 0.55f) else Color(0x14FFFFFF))
                        .border(1.dp, if (light) Color(0x4D5A4218) else Color(0x47FFFFFF), pill).padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = TeenGold, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Teen Mode • private on this phone", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/**
 * The verse card: dark glass in a gold frame with a soft gold glow, the words in large gold serif and the reference
 * under them. [saved] null hides the bookmark (Faith off: a reset line, nothing to save).
 */
@Composable
internal fun TeenVerseHero(text: String, reference: String, serif: Boolean, saved: Boolean?, onBookmark: () -> Unit) {
    val light = IsLightTheme
    val r = 22.dp
    val shape = RoundedCornerShape(r)
    val gold = TeenVerseGold
    val glint = if (light) Color(0x40D9AE5E) else Color(0x59F0C878)
    val fontSize = when {
        text.length <= 44 -> 30.sp; text.length <= 80 -> 26.sp; text.length <= 120 -> 22.sp; else -> 19.sp
    }
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth()
            .softHalo(if (light) Color(0x0AC8973E) else Color(0x0FE2BE76), r, spread = 14.dp)
            // The frame's glints: light gathers at the middle of the top and bottom edges.
            .drawBehind {
                val w = size.width; val h = size.height
                listOf(0f, h).forEach { y ->
                    drawOval(Brush.radialGradient(listOf(glint, Color.Transparent), center = Offset(w / 2f, y), radius = (w * 0.34f).coerceAtLeast(1f)),
                        topLeft = Offset(w * 0.16f, y - 14.dp.toPx()), size = Size(w * 0.68f, 28.dp.toPx()))
                }
            }
            .clip(shape)
            .background(if (light) richWarmBrush(true) else Brush.linearGradient(listOf(Color(0xFF343C49), Color(0xFF2A3341), Color(0xFF262F3D))))
            .drawBehind { if (!light) drawRect(Brush.radialGradient(listOf(Color(0x1FD6A05A), Color.Transparent), center = Offset(size.width * 0.5f, 0f), radius = (size.width * 0.7f).coerceAtLeast(1f))) }
            .border(1.6.dp, if (light) goldFrameBrush(true) else Brush.horizontalGradient(0f to Color(0xFFB0874A), 0.5f to Color(0xFFF6DFA6), 1f to Color(0xFFB0874A)), shape)
            .border(1.6.dp, Brush.verticalGradient(0f to Color.Transparent, 0.5f to (if (light) Color(0x80FFF4D2) else Color(0x99FFF0C4)), 1f to Color.Transparent), shape)
    ) {
        Column(Modifier.fillMaxWidth().padding(start = 22.dp, end = if (saved != null) 56.dp else 22.dp, top = 22.dp, bottom = 20.dp)) {
            Text(text, color = gold, fontSize = fontSize, lineHeight = fontSize * 1.18f, fontWeight = FontWeight.SemiBold,
                fontFamily = if (serif) LinenSerif else null)
            Spacer(Modifier.height(10.dp))
            Text(reference, color = gold, fontSize = 16.sp)
        }
        if (saved != null) {
            val label = tr(if (saved) "Remove from saved verses" else "Save this verse")
            Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(48.dp).clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = label, onClick = onBookmark)
                .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                Icon(if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder, contentDescription = null, tint = gold, modifier = Modifier.size(26.dp))
            }
        }
    }
}

/** The satin gold pill button ("▶ Start • 3–5 min"). */
@Composable
internal fun TeenGoldPill(label: String, onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    val shape = RoundedCornerShape(50)
    Row(Modifier.heightIn(min = 44.dp).satinGold(shape).border(1.dp, Color(0x59FFF4D2), shape)
        .clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onClick() }
        .padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = HarmonyOnGold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = HarmonyOnGold, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** Today: one step (Grace for Teens, or a short reset with Faith off), or "You're done for today" with a check. */
@Composable
internal fun TeenTodayCard(title: String, line: String, done: Boolean, onStart: () -> Unit) {
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().teenGlass(RoundedCornerShape(18.dp)).padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (done) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = TeenGold, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(3.dp))
            Text(line, color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (!done) { Spacer(Modifier.width(10.dp)); TeenGoldPill(TeenHome.START, onStart) }
    }
}

/** The thin info row: "{n} days showing up • Grace days active", with Hide (and Share on a milestone day). */
@Composable
internal fun TeenStreakRow(days: Int, onHide: () -> Unit, onShare: (() -> Unit)?) {
    val gold = TeenGold
    val rest = TextSecondary
    val main = tr(TeenHome.streakText(days))
    val grace = tr(TeenHome.GRACE_LINE)
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().teenGlass(RoundedCornerShape(16.dp)).heightIn(min = 52.dp).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(buildAnnotatedString {
            withStyle(SpanStyle(color = gold, fontWeight = FontWeight.SemiBold)) { append(main) }
            if (false) withStyle(SpanStyle(color = rest)) { append(" • $grace") }
        }, fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
        if (onShare != null) TeenRowAction("Share", onShare)
        TeenRowAction("Hide", onHide)
    }
}

@Composable
private fun TeenRowAction(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).widthIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
        Text(label, color = TextMuted, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** The line icon of each Home tile and chip. */
internal fun teenTileIcon(t: TeenHome.Tile): ImageVector = when (t) {
    TeenHome.Tile.CYCLE -> TeenIcons.CalendarHeart
    TeenHome.Tile.BODY -> TeenIcons.HandsLotus
    TeenHome.Tile.SLEEP -> TeenIcons.MoonStars
    TeenHome.Tile.SERMONS -> TeenIcons.HeadphonesTalk
    TeenHome.Tile.WALK -> Icons.AutoMirrored.Outlined.DirectionsWalk
    TeenHome.Tile.PHONE_FAST -> Icons.Outlined.PhoneDisabled
    TeenHome.Tile.SEASONS -> Icons.Outlined.CalendarMonth
    TeenHome.Tile.EXAM -> Icons.Outlined.School
}

/** The 2×2 grid: a gold line icon at the top left, a bold title and a muted line. Rows keep equal heights. */
@Composable
internal fun TeenTileGrid(tiles: List<TeenHome.Tile>, faith: Boolean, onOpen: (TeenHome.Tile) -> Unit) {
    val haptic = LocalHapticFeedback.current
    tiles.chunked(2).forEach { row ->
        Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            row.forEach { t ->
                Column(Modifier.weight(1f).fillMaxHeight().teenGlass(RoundedCornerShape(18.dp))
                    .clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onOpen(t) }
                    .heightIn(min = 128.dp).padding(16.dp)) {
                    Icon(teenTileIcon(t), contentDescription = null, tint = TeenGold, modifier = Modifier.size(38.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(TeenHome.title(t, faith), color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, lineHeight = 21.sp)
                    Spacer(Modifier.height(3.dp))
                    Text(TeenHome.subtitle(t, com.holysteps.app.data.TeenMode.healthGuidesSignedOff), color = TextMuted, fontSize = 12.5.sp, lineHeight = 16.sp)
                }
            }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }
}

/** Bible, Prayer List and Sleep Sounds: three equal tiles with a centered icon and label. */
@Composable
internal fun TeenToolRow(onNavigate: (String) -> Unit) {
    val haptic = LocalHapticFeedback.current
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        listOf(Triple("Bible", TeenIcons.BibleCross, "bible"), Triple("Prayer List", TeenIcons.PrayingHands, "prayer_list"),
            Triple("Sleep Sounds", TeenIcons.SoundMoon, "sleep")).forEach { (label, icon, route) ->
            Column(Modifier.weight(1f).fillMaxHeight().teenGlass(RoundedCornerShape(18.dp))
                .clickable(role = Role.Button) { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onNavigate(route) }
                .heightIn(min = 104.dp).padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Icon(icon, contentDescription = null, tint = TeenGold, modifier = Modifier.size(36.dp))
                Spacer(Modifier.height(10.dp))
                Text(label, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, lineHeight = 19.sp)
            }
        }
    }
}

/** "Youth Group Code": the title, the line, and a round arrow button on the right (the whole card opens it). */
@Composable
internal fun TeenYouthCard(onOpen: () -> Unit) {
    val light = IsLightTheme
    val pill = RoundedCornerShape(50)
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth().teenGlass(RoundedCornerShape(18.dp)).clickable(role = Role.Button, onClick = onOpen)
        .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Youth Group Code", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(3.dp))
            Text("Got a code from your youth leader? Enter it here.", color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(width = 56.dp, height = 44.dp).clip(pill).background(if (light) Color.White.copy(alpha = 0.6f) else Color(0x14FFFFFF))
            .border(1.dp, if (light) Color(0x4D5A4218) else Color(0x47FFFFFF), pill), contentAlignment = Alignment.Center) {
            Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = null, tint = TextSecondary, modifier = Modifier.size(22.dp))
        }
    }
}

/** "More for you": compact chips for what isn't in the grid, so nothing teens had on Home before is gone. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TeenMoreChips(tiles: List<TeenHome.Tile>, faith: Boolean, onOpen: (TeenHome.Tile) -> Unit) {
    if (tiles.isEmpty()) return
    Text("More for you", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 24.dp, top = 4.dp).semantics { heading() })
    FlowRow(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEach { t ->
            Row(Modifier.heightIn(min = 44.dp).teenGlass(RoundedCornerShape(50)).clickable(role = Role.Button) { onOpen(t) }.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(teenTileIcon(t), contentDescription = null, tint = TeenGold, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(TeenHome.title(t, faith), color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1)
            }
        }
    }
}

/**
 * The teen Home's own line icons, drawn on Material's 24-unit grid with a 1.5 stroke to sit beside the outlined set:
 * the calendar with a heart, hands holding a lotus, a moon with two small stars, headphones with a speech bubble, a
 * Bible with a cross, praying hands with a heart and sound waves under a moon. No sparkle icons.
 */
internal object TeenIcons {
    private fun line(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
            paths.forEach { d ->
                addPath(PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 1.5f,
                    strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
            }
        }.build()

    val CalendarHeart: ImageVector by lazy { line("TeenCalendarHeart",
        "M5,5 H19 A2,2 0 0 1 21,7 V19 A2,2 0 0 1 19,21 H5 A2,2 0 0 1 3,19 V7 A2,2 0 0 1 5,5 Z",
        "M3,9.5 H21", "M8,3 V7", "M16,3 V7",
        "M12,18.4 C9.2,16.5 8.2,15.1 8.2,13.9 C8.2,12.8 9,12.1 9.9,12.1 C10.8,12.1 11.5,12.6 12,13.3 C12.5,12.6 13.2,12.1 14.1,12.1 C15,12.1 15.8,12.8 15.8,13.9 C15.8,15.1 14.8,16.5 12,18.4 Z") }

    val HandsLotus: ImageVector by lazy { line("TeenHandsLotus",
        "M12,3.5 C10.6,5 10.2,6.8 10.6,8.6 C10.9,9.7 11.4,10.5 12,11 C12.6,10.5 13.1,9.7 13.4,8.6 C13.8,6.8 13.4,5 12,3.5 Z",
        "M11.4,10.9 C9.4,10.9 7.9,9.6 7.5,7.3 C9,7.2 10.2,7.8 10.9,8.7",
        "M12.6,10.9 C14.6,10.9 16.1,9.6 16.5,7.3 C15,7.2 13.8,7.8 13.1,8.7",
        "M3.5,10 V13.4 C3.5,15 4.3,16.5 5.6,17.4 L8.2,19.2 V21",
        "M5.5,11.5 L7.9,14.4 C8.5,15.1 9.6,15.2 10.3,14.6",
        "M20.5,10 V13.4 C20.5,15 19.7,16.5 18.4,17.4 L15.8,19.2 V21",
        "M18.5,11.5 L16.1,14.4 C15.5,15.1 14.4,15.2 13.7,14.6") }

    val MoonStars: ImageVector by lazy { line("TeenMoonStars",
        "M12,3 A6,6 0 0 0 21,12 A9,9 0 1 1 12,3 Z",
        "M16.5,3.8 V6.8", "M15,5.3 H18", "M19.6,8.4 V10.4", "M18.6,9.4 H20.6") }

    val HeadphonesTalk: ImageVector by lazy { line("TeenHeadphonesTalk",
        "M3.5,15 V12 A8.5,8.5 0 0 1 20.5,12 V15",
        "M3.5,14.5 A1.5,1.5 0 0 1 5,13 H5.5 A1.5,1.5 0 0 1 7,14.5 V18.5 A1.5,1.5 0 0 1 5.5,20 H5 A1.5,1.5 0 0 1 3.5,18.5 Z",
        "M17,14.5 A1.5,1.5 0 0 1 18.5,13 H19 A1.5,1.5 0 0 1 20.5,14.5 V18.5 A1.5,1.5 0 0 1 19,20 H18.5 A1.5,1.5 0 0 1 17,18.5 Z",
        "M10,12.5 H14 A1,1 0 0 1 15,13.5 V16.5 A1,1 0 0 1 14,17.5 H12 L10.5,19 V17.5 H10 A1,1 0 0 1 9,16.5 V13.5 A1,1 0 0 1 10,12.5 Z",
        "M10.8,14.3 H13.2", "M10.8,15.8 H12.4") }

    val BibleCross: ImageVector by lazy { line("TeenBibleCross",
        "M4,19.5 V4.5 A2.5,2.5 0 0 1 6.5,2 H20 V22 H6.5 A2.5,2.5 0 0 1 6.5,17 H20",
        "M12,5.5 V13.5", "M9.5,8 H14.5") }

    val PrayingHands: ImageVector by lazy { line("TeenPrayingHands",
        "M12,4 C11.2,4 10.6,4.7 10.4,5.6 L9.3,11.8 C9.2,12.3 9,12.8 8.6,13.2 L5.2,16.8 L8,20 H12 Z",
        "M12,4 C12.8,4 13.4,4.7 13.6,5.6 L14.7,11.8 C14.8,12.3 15,12.8 15.4,13.2 L18.8,16.8 L16,20 H12",
        "M3.9,18.1 L6.7,21.3", "M20.1,18.1 L17.3,21.3",
        "M19,8 C17.7,7.2 17.1,6.5 17.1,5.8 C17.1,5.2 17.6,4.8 18.1,4.8 C18.5,4.8 18.8,5 19,5.3 C19.2,5 19.5,4.8 19.9,4.8 C20.4,4.8 20.9,5.2 20.9,5.8 C20.9,6.5 20.3,7.2 19,8 Z") }

    val SoundMoon: ImageVector by lazy { line("TeenSoundMoon",
        "M3.5,13.5 V16.5", "M6,11.5 V18.5", "M8.5,9 V21", "M11,11.5 V18.5", "M13.5,13 V17", "M16,14 V16",
        "M17.5,2.3 A2.5,2.5 0 0 0 21.3,6.1 A3.8,3.8 0 1 1 17.5,2.3 Z") }
}

/** The rose used for period days across the teen cycle screen (the adult chart rose). */
internal val TeenRose: Color @Composable get() = ChartRose

// No "Awaiting medical review" tag: the teen health guides are hidden until their clinician sign-off is recorded
// (TeenContent.shows), and other teen items show no review label.
