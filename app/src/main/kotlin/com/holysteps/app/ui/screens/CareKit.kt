package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.theme.*

// Small shared pieces for the Body & energy and Baby tracker screens.

/**
 * One accent: every care screen's tone is gold, except red, which stays for danger and errors (and so keeps its
 * meaning). Deep gold on the light page.
 */
@Composable
internal fun careTone(c: Color): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(android.graphics.Color.argb((c.alpha * 255).toInt(), (c.red * 255).toInt(), (c.green * 255).toInt(), (c.blue * 255).toInt()), hsv)
    val danger = (hsv[0] < 12f || hsv[0] > 352f) && hsv[1] > 0.45f
    return if (danger) c else if (IsLightTheme) Color(0xFF8A6A2E) else HarmonyGoldButton
}

@Composable
internal fun CareHeader(kicker: String, title: String, tone: Color, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = com.holysteps.app.i18n.tr("Back"), tint = TextMuted) }
        Column {
            // A leading emoji in the kicker shows as a line icon in the screen's tone.
            val first = kicker.substringBefore(' ')
            val icon = if (' ' in kicker && first.none { it.isLetterOrDigit() }) com.holysteps.app.ui.components.LineIcons.forEmoji(first) else null
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = careTone(tone), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                }
                Text(if (icon != null) kicker.substringAfter(' ') else kicker, color = careTone(tone), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Text(title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }
    }
}

@Composable
internal fun CareCard(modifier: Modifier = Modifier, tint: Color? = null, side: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.padding(horizontal = side).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(tint?.let { careTone(it).copy(alpha = 0.10f) } ?: BgSurface).padding(14.dp),
        content = content
    )
}

@Composable
internal fun CareTitle(text: String) {
    Text(text, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun CareBullets(items: List<String>, mark: String, tone: Color) {
    items.forEach {
        Row(Modifier.padding(vertical = 4.dp)) {
            Text(mark, color = careTone(tone), fontSize = 13.sp, modifier = Modifier.width(22.dp))
            Text(it, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}

/** A 1–5 scale as five tappable pills, with the chosen word shown underneath. 0 = not chosen. */
@Composable
internal fun CareScale(label: String, value: Int, words: List<String>, tone: Color, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            if (value in 1..5) Text(words[value - 1], color = TextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            (1..5).forEach { n ->
                val on = n == value
                Box(
                    Modifier.weight(1f).height(38.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (on) careTone(tone).copy(alpha = 0.28f) else NeutralOverlay(0.06f))
                        .border(1.dp, if (on) careTone(tone) else Color.Transparent, RoundedCornerShape(10.dp))
                        .selectable(selected = on, role = Role.RadioButton) { onPick(if (on) 0 else n) }
                        .semantics { contentDescription = com.holysteps.app.i18n.tr("$label: ${words[n - 1]}") },
                    contentAlignment = Alignment.Center
                ) { Text("$n", color = if (on) TextPrimary else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
            }
        }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun CareChips(options: List<Pair<String, String>>, selected: Set<String>, tone: Color, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) ->
            val on = id in selected
            Box(
                Modifier.clip(RoundedCornerShape(20.dp))
                    .background(if (on) careTone(tone).copy(alpha = 0.22f) else NeutralOverlay(0.05f))
                    .border(1.dp, if (on) careTone(tone) else NeutralOverlay(0.1f), RoundedCornerShape(20.dp))
                    .toggleable(value = on, role = Role.Checkbox) { onToggle(id) }
                    .padding(horizontal = 12.dp, vertical = 7.dp)
            ) { Text(label, color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
internal fun CarePill(label: String, tone: Color, modifier: Modifier = Modifier, filled: Boolean = false, onClick: () -> Unit) {
    val t = careTone(tone)
    val gold = t != tone || t == HarmonyGoldButton
    Box(
        modifier.then(if (filled && gold) Modifier.satinGold(RoundedCornerShape(12.dp)) else Modifier.clip(RoundedCornerShape(12.dp)).background(if (filled) t else t.copy(alpha = 0.16f)))
            .clickable(role = Role.Button, onClick = onClick).padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (filled && gold) HarmonyOnGold else if (filled) Color.White else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }
}

/** A verse and a prayer in Faith mode, a reflection in Wellness mode. */
@Composable
internal fun CareWordCard(faith: Boolean, verseRef: String, verseText: String, prayer: String, reflection: String, onPrayAbout: (() -> Unit)? = null) {
    CareCard(tint = PurplePrimary) {
        if (faith) {
            Text("“$verseText”", color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            Text("— $verseRef (KJV)", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.height(10.dp))
            Text("🙏 A prayer", color = PurpleText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(prayer, color = TextPrimary, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 4.dp))
            if (onPrayAbout != null) {
                Spacer(Modifier.height(10.dp))
                CarePill("Pray about this", PurplePrimary, onClick = onPrayAbout)
            }
        } else {
            Text("🌿 For today", color = PurpleText, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Text(reflection, color = TextPrimary, fontSize = 14.sp, lineHeight = 20.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** A row of small bars for a 1–5 series (0 = not logged), oldest on the left. */
@Composable
internal fun CareBars(values: List<Int>, tone: Color, label: String) {
    Row(
        Modifier.fillMaxWidth().height(44.dp).semantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { v ->
            Box(
                Modifier.weight(1f).fillMaxHeight(if (v <= 0) 0.06f else v / 5f).clip(RoundedCornerShape(2.dp))
                    .background(if (v <= 0) NeutralOverlay(0.08f) else tone.copy(alpha = 0.35f + v * 0.12f))
            )
        }
    }
}

internal fun Context.shareCareText(text: String, title: String) {
    runCatching {
        startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(text)).putExtra(Intent.EXTRA_SUBJECT, com.holysteps.app.i18n.tr(title)), com.holysteps.app.i18n.tr(title))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
