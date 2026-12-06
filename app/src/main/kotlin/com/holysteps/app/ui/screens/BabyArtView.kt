package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.BabyArt
import com.holysteps.app.data.CycleSigns
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Plum = Color(0xFF1A1530)
private val Pink = Color(0xFFF472B6)

/**
 * The week's baby illustration, turned by dragging left or right. Shows nothing until pictures are published for
 * that week, so the pregnancy card looks the same as before for weeks without art.
 */
@Composable
fun BabyArtView(currentWeek: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var week by remember(currentWeek) { mutableIntStateOf(BabyArt.clampWeek(currentWeek)) }
    var frames by remember { mutableStateOf<List<ImageBitmap>?>(null) }
    // The week the pictures on screen are drawn for: differs from [week] while that week is not drawn yet in this skin tone.
    var shownWeek by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var retry by remember { mutableIntStateOf(0) }
    var anyPublished by remember { mutableStateOf(false) }
    var frame by remember(week) { mutableIntStateOf(0) }
    var choices by remember { mutableStateOf<List<BabyArt.Tone>>(emptyList()) }
    var tone by remember { mutableStateOf<BabyArt.Tone?>(null) }

    // First, what's published and which skin tone to show (the person's own choice when it has pictures).
    LaunchedEffect(Unit) {
        val idx = BabyArt.published(context)
        choices = idx.offeredTones
        tone = BabyArt.toneToShow(idx, BabyArt.chosenTone(context))
        anyPublished = !idx.isEmpty()
        if (tone == null) loading = false
    }
    // Then the week's pictures in that tone. The old picture is cleared so a week never shows another week's baby.
    LaunchedEffect(week, tone, retry) {
        val t = tone ?: return@LaunchedEffect
        loading = true
        frames = null
        val shown = BabyArt.framesOrClosest(context, t, week)
        val decoded = withContext(Dispatchers.IO) {
            shown?.files?.mapNotNull { f -> runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() }?.takeIf { it.isNotEmpty() }
        }
        shownWeek = if (decoded != null) shown?.week ?: week else week
        frames = decoded
        loading = false
    }

    // Until a week is published (or while first checking), the pregnancy card stays as it was.
    if (!anyPublished) return

    val stepPx = with(LocalDensity.current) { 26.dp.toPx() }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth(0.82f).aspectRatio(frames?.firstOrNull()?.let { it.width.toFloat() / it.height } ?: 0.67f)
                .clip(RoundedCornerShape(16.dp)).background(Plum)
                .pointerInput(frames?.size) {
                    val count = frames?.size ?: 0
                    var start = 0; var dx = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { start = frame; dx = 0f },
                        onHorizontalDrag = { change, amount -> change.consume(); dx += amount; frame = BabyArt.frameAfterDrag(start, -dx, stepPx, count) },
                    )
                }
                .semantics { contentDescription = com.holysteps.app.i18n.tr("Illustration of a baby at week $week of pregnancy. Drag left or right to turn it.") },
            contentAlignment = Alignment.Center
        ) {
            val f = frames
            when {
                f != null -> Image(f[frame.coerceIn(0, f.lastIndex)], contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                loading -> CircularProgressIndicatorSmall()
                // Every week is published in every skin tone, so no picture means it couldn't download: say so and offer a retry.
                else -> Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                    Text("Couldn't load this picture. Check your connection.", color = Color(0xFFD3D1C7), fontSize = 13.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    androidx.compose.material3.TextButton(onClick = { retry++ }) { Text("Try again", color = Color(0xFFF1D7A8), fontSize = 13.sp) }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            WeekArrow("‹", enabled = week > BabyArt.FIRST_WEEK, label = "Previous week") { week-- }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (week == BabyArt.clampWeek(currentWeek)) "Week $week · this week" else "Week $week", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(if ((frames?.size ?: 0) > 1) "Drag the baby to turn" else "An illustration, not a medical image", color = TextMuted, fontSize = 11.sp)
            }
            WeekArrow("›", enabled = week < BabyArt.LAST_WEEK, label = "Next week") { week++ }
        }
        if ((frames?.size ?: 0) > 1) Text("An illustration, not a medical image", color = TextMuted, fontSize = 11.sp)
        // How big the baby is this week, as something familiar: the picture shows growth, this shows size.
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            val icon = CycleSigns.sizeEmoji(week)
            if (icon.isNotEmpty()) { androidx.compose.material3.Text(icon, fontSize = 18.sp); Spacer(Modifier.width(6.dp)) }
            Text(CycleSigns.sizeLine(week), color = TextSecondary, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        // This week's picture in this skin tone is still being drawn: say which week's picture is shown instead.
        if (frames != null && shownWeek != 0 && shownWeek != week) {
            Text("Showing the closest picture in this skin tone: week $shownWeek.", color = TextMuted, fontSize = 11.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.padding(top = 2.dp))
        }
        if (choices.size > 1) {
            Spacer(Modifier.height(10.dp))
            Text("Baby's skin tone", color = TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                choices.forEach { t ->
                    val on = t == tone
                    Box(
                        Modifier.clip(RoundedCornerShape(16.dp)).background(if (on) Pink.copy(alpha = 0.28f) else Pink.copy(alpha = 0.08f))
                            .clickable(role = Role.RadioButton, onClickLabel = t.label) { BabyArt.choose(context, t); tone = t }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) { Text(t.label, color = if (on) TextPrimary else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
    }
}

@Composable
private fun WeekArrow(symbol: String, enabled: Boolean, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(if (enabled) Pink.copy(alpha = 0.16f) else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) { Text(symbol, color = if (enabled) TextPrimary else TextMuted, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun CircularProgressIndicatorSmall() {
    androidx.compose.material3.CircularProgressIndicator(Modifier.size(28.dp), color = Pink, strokeWidth = 2.dp)
}
