package com.holysteps.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.IsLightTheme
import com.holysteps.app.ui.theme.NeutralOverlay
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary
import com.holysteps.app.ui.theme.TextSecondary

// The insight charts (Home and Fitness): drawn with Compose Canvas, in the one accent (gold) on navy, no gridlines and
// no legends beyond tiny dots. Still: nothing blinks or loops.

/** Chart gold: satin gold on navy, deep gold on the light page. */
val ChartGold: Color @Composable get() = if (IsLightTheme) Color(0xFF8A6A2E) else Color(0xFFE2BE76)
/** The muted navy blue for the rest of a series (sleep bars, the follicular arc). */
val ChartNavy: Color @Composable get() = if (IsLightTheme) Color(0xFFB4BED6) else Color(0xFF46557C)
/** Rose: period days only. */
val ChartRose: Color @Composable get() = if (IsLightTheme) Color(0xFFC2577C) else Color(0xFFE57A9E)
val ChartBlue: Color @Composable get() = if (IsLightTheme) Color(0xFF6F86B8) else Color(0xFF8FA6D6)

/** A day's initial, Monday first (Spanish: L M X J V S D). */
fun dayInitial(ymd: String): String {
    val names = if (I18n.spanish) listOf("L", "M", "X", "J", "V", "S", "D") else listOf("M", "T", "W", "T", "F", "S", "S")
    return runCatching { names[java.time.LocalDate.parse(ymd).dayOfWeek.value - 1] }.getOrDefault("")
}

/** Day initials under a chart: one per column, the last (today) in gold. */
@Composable
private fun DayInitials(days: List<String>, highlight: Int) {
    Row(Modifier.fillMaxWidth()) {
        days.forEachIndexed { i, d ->
            Text(dayInitial(d), color = if (i == highlight) ChartGold else TextMuted, fontSize = 11.sp,
                fontWeight = if (i == highlight) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Seven days of steps as a smooth curved line with a soft gold fill under it, a dashed goal line with a small label,
 * and the best day as a ring dot with its value (today, when it isn't the best, as a small gold dot).
 */
@Composable
fun StepsLineChart(days: List<String>, steps: List<Int>, goal: Int, bestIndex: Int, modifier: Modifier = Modifier) {
    val gold = ChartGold
    val muted = TextMuted
    val ink = TextPrimary
    val dotFill = if (IsLightTheme) Color(0xFFFBF7F0) else Color(0xFF141B2E)
    val measurer = rememberTextMeasurer()
    val goalLabel = I18n.tr("Goal {0}").replace("{0}", "%,d".format(java.util.Locale.US, goal))
    val bestLabel = "%,d".format(java.util.Locale.US, steps.getOrElse(bestIndex) { 0 })
    val description = I18n.tr("Steps for the last 7 days. Best day {0}.").replace("{0}", bestLabel)
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (steps.size < 2) return@Canvas
            val top = 26.dp.toPx(); val bottom = size.height - 6.dp.toPx()
            val maxV = (maxOf(steps.maxOrNull() ?: 0, goal) * 1.08f).coerceAtLeast(1f)
            val col = size.width / steps.size
            fun x(i: Int) = col * (i + 0.5f)
            fun y(v: Int) = bottom - (v / maxV) * (bottom - top)
            val pts = steps.mapIndexed { i, v -> Offset(x(i), y(v)) }
            // A smooth curve: each segment a cubic with flat handles at the midpoint, so it never overshoots.
            val line = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 1 until pts.size) {
                    val a = pts[i - 1]; val b = pts[i]; val mx = (a.x + b.x) / 2f
                    cubicTo(mx, a.y, mx, b.y, b.x, b.y)
                }
            }
            val fill = Path().apply {
                addPath(line)
                lineTo(pts.last().x, bottom); lineTo(pts.first().x, bottom); close()
            }
            drawPath(fill, Brush.verticalGradient(listOf(gold.copy(alpha = 0.30f), gold.copy(alpha = 0f)), startY = top, endY = bottom))
            // The goal: a fine dashed line with a small label at the right.
            val gy = y(goal)
            drawLine(muted.copy(alpha = 0.55f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
            val gl = measurer.measure(goalLabel, TextStyle(color = muted, fontSize = 10.sp))
            drawText(gl, topLeft = Offset(size.width - gl.size.width - 2.dp.toPx(), (gy - gl.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
            drawPath(line, gold, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round))
            // Today (when it isn't the best day): a small gold dot.
            val today = pts.size - 1
            if (today != bestIndex) drawCircle(gold, 3.dp.toPx(), pts[today])
            // The best day: a ring dot with its value above it.
            val bp = pts[bestIndex.coerceIn(pts.indices)]
            drawCircle(dotFill, 5.dp.toPx(), bp)
            drawCircle(gold, 5.dp.toPx(), bp, style = Stroke(2.dp.toPx()))
            val bl = measurer.measure(bestLabel, TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
            val lx = (bp.x - bl.size.width / 2f).coerceIn(0f, size.width - bl.size.width)
            drawText(bl, topLeft = Offset(lx, (bp.y - bl.size.height - 7.dp.toPx()).coerceAtLeast(0f)))
        }
        Spacer(Modifier.height(4.dp))
        DayInitials(days, days.size - 1)
    }
}

/** Nights as rounded bars: last night in gold, the rest in muted navy blue; a missing night is a faint stub. */
@Composable
fun SleepBarsChart(days: List<String>, minutes: List<Int?>, modifier: Modifier = Modifier) {
    val gold = ChartGold
    val navy = ChartNavy
    val stub = NeutralOverlay(0.10f)
    val ink = TextPrimary
    val measurer = rememberTextMeasurer()
    val last = minutes.lastOrNull()
    val lastLabel = last?.let { com.holysteps.app.data.Insights.hoursMinutes(it) }.orEmpty()
    val description = I18n.tr("Sleep for the last 7 nights. Last night {0}.").replace("{0}", lastLabel)
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(104.dp)) {
            val top = 20.dp.toPx(); val bottom = size.height
            val maxV = (minutes.filterNotNull().maxOrNull() ?: 480).coerceAtLeast(480).toFloat()
            val col = size.width / minutes.size.coerceAtLeast(1)
            val bw = (col * 0.46f).coerceAtMost(22.dp.toPx())
            val r = CornerRadius(bw / 2f, bw / 2f)
            minutes.forEachIndexed { i, m ->
                val cx = col * (i + 0.5f)
                if (m == null) {
                    drawRoundRect(stub, Offset(cx - bw / 2f, bottom - 6.dp.toPx()), Size(bw, 6.dp.toPx()), r)
                } else {
                    val h = (m / maxV * (bottom - top)).coerceAtLeast(bw)
                    drawRoundRect(if (i == minutes.size - 1) gold else navy, Offset(cx - bw / 2f, bottom - h), Size(bw, h), r)
                    if (i == minutes.size - 1) {
                        val tl = measurer.measure(lastLabel, TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold))
                        val lx = (cx - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width)
                        drawText(tl, topLeft = Offset(lx, (bottom - h - tl.size.height - 4.dp.toPx()).coerceAtLeast(0f)))
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        DayInitials(days, days.size - 1)
    }
}

/**
 * The cycle as a ring of phase arcs (period rose, follicular muted blue, fertile days gold, the rest a faint track) with
 * a dot for today and the day in the middle. Tiny dots name the arcs.
 */
@Composable
fun CycleRingChart(ring: com.holysteps.app.data.Insights.CycleRing, modifier: Modifier = Modifier) {
    val rose = ChartRose; val blue = ChartBlue; val gold = ChartGold
    val track = NeutralOverlay(0.10f)
    val dot = TextPrimary
    val dotRim = if (IsLightTheme) Color(0xFFFBF7F0) else Color(0xFF141B2E)
    val description = I18n.tr("Cycle day {0} of {1}").replace("{0}", "${ring.day}").replace("{1}", "${ring.length}")
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(112.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(112.dp)) {
                val sw = 9.dp.toPx()
                val inset = sw / 2f + 6.dp.toPx()
                val tl = Offset(inset, inset)
                val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
                val per = 360f / ring.length
                val gap = 1.6f
                fun arc(from: Int, to: Int, c: Color) {
                    if (to < from) return
                    drawArc(c, -90f + (from - 1) * per + gap / 2f, (to - from + 1) * per - gap, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Butt))
                }
                arc(1, ring.length, track)
                arc(1, ring.periodLength, rose)
                val follicularEnd = (ring.fertileFrom ?: (ring.length - 15)) - 1
                arc(ring.periodLength + 1, follicularEnd.coerceAtMost(ring.length), blue)
                if (ring.fertileFrom != null && ring.fertileTo != null) arc(ring.fertileFrom, ring.fertileTo, gold)
                // Today: a dot on the ring, in the middle of today's slice.
                val a = Math.toRadians((-90.0 + (ring.day - 0.5) * per))
                val rr = sz.width / 2f
                val c = Offset(size.width / 2f + rr * Math.cos(a).toFloat(), size.height / 2f + rr * Math.sin(a).toFloat())
                drawCircle(dotRim, sw * 0.85f, c)
                drawCircle(dot, sw * 0.55f, c)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Day ${ring.day}", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Light)
                Text("of ${ring.length}", color = TextMuted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            LegendDot(rose, "Period")
            LegendDot(blue, "Follicular")
            if (ring.fertileFrom != null) LegendDot(gold, "Fertile window")
            LegendDot(dot, "Today")
        }
    }
}

@Composable
private fun LegendDot(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Text(label, color = TextSecondary, fontSize = 11.sp)
    }
}
