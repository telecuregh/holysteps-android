package com.holysteps.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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

/** Champagne slate: the luteal days, quiet beside the rose, blue and gold. */
val ChartChampagne: Color @Composable get() = if (IsLightTheme) Color(0xFFCFC5B2) else Color(0xFF7E7868)

/** Figures that keep their width as they change (tabular), for numbers that tick over. */
private val Tabular: TextStyle @Composable get() = androidx.compose.material3.LocalTextStyle.current.copy(fontFeatureSettings = "tnum")

private class RingColors(val rose: Color, val blue: Color, val gold: Color, val luteal: Color, val track: Color, val dot: Color, val rim: Color)

@Composable
private fun ringColors() = RingColors(ChartRose, ChartBlue, ChartGold, ChartChampagne, NeutralOverlay(0.08f), TextPrimary,
    if (IsLightTheme) Color(0xFFFBF7F0) else Color(0xFF141B2E))

/** The phase arcs and today's dot, inset so the dot fits. Arcs have hairline gaps between them; nothing animates. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.cycleArcs(ring: com.holysteps.app.data.Insights.CycleRing, c: RingColors, sw: Float) {
    val inset = sw / 2f + sw * 0.75f
    val tl = Offset(inset, inset)
    val sz = Size(size.width - 2 * inset, size.height - 2 * inset)
    val per = 360f / ring.length
    val gap = 1.4f
    fun arc(from: Int, to: Int, col: Color) {
        if (to < from) return
        drawArc(col, -90f + (from - 1) * per + gap / 2f, (to - from + 1) * per - gap, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Butt))
    }
    arc(1, ring.length, c.track)
    arc(1, ring.periodLength.coerceAtMost(ring.length), c.rose)
    if (ring.phases) {
        val follicularEnd = ((ring.fertileFrom ?: (ring.length - 15)) - 1).coerceAtMost(ring.length)
        arc(ring.periodLength + 1, follicularEnd, c.blue)
        if (ring.fertileFrom != null && ring.fertileTo != null) arc(ring.fertileFrom, ring.fertileTo, c.gold)
        arc(maxOf(ring.fertileTo ?: follicularEnd, ring.periodLength) + 1, ring.length, c.luteal)
    }
    val rr = sz.width / 2f
    fun at(day: Int, r: Float): Offset {
        val a = Math.toRadians((-90.0 + (day - 0.5) * per))
        return Offset(size.width / 2f + r * Math.cos(a).toFloat(), size.height / 2f + r * Math.sin(a).toFloat())
    }
    // Ovulation (an estimate): a small gold dot just inside the ring.
    if (ring.phases) ring.ovulation?.let { drawCircle(c.gold, sw * 0.22f, at(it, rr - sw * 1.05f)) }
    // Today: a dot on the ring, in the middle of today's slice.
    val t = at(ring.day, rr)
    drawCircle(c.rim, sw * 0.85f, t)
    drawCircle(c.dot, sw * 0.55f, t)
}

/**
 * The cycle as a ring of phase arcs (period rose, follicular muted blue, fertile days gold, luteal champagne slate) with
 * a dot for today and the day in the middle. Tiny dots name the arcs.
 */
@Composable
fun CycleRingChart(ring: com.holysteps.app.data.Insights.CycleRing, modifier: Modifier = Modifier, side: @Composable ColumnScope.() -> Unit = { RingLegend(ring, ringColors()) }) {
    val c = ringColors()
    val description = I18n.tr("Cycle day {0} of {1}").replace("{0}", "${ring.day}").replace("{1}", "${ring.length}")
    Row(modifier.semantics(mergeDescendants = true) { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(96.dp)) { cycleArcs(ring, c, 9.dp.toPx()) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Day", color = TextMuted, fontSize = 10.sp)
                Text("${ring.day}", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, style = Tabular)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) { side() }
    }
}

@Composable
private fun RingLegend(ring: com.holysteps.app.data.Insights.CycleRing, c: RingColors) {
    LegendDot(c.rose, "Period")
    if (ring.phases) {
        LegendDot(c.blue, "Follicular")
        if (ring.fertileFrom != null) LegendDot(c.gold, "Fertile window")
        LegendDot(c.luteal, "Luteal")
    }
    LegendDot(c.dot, "Today")
}

/**
 * Cycle › Today: the big ring. "Day N" large in the middle with "of 28 · menstrual" ([sub]) under it, and a two-line
 * dot legend beneath, so no label is ever cut short.
 */
@Composable
fun CycleTodayRing(ring: com.holysteps.app.data.Insights.CycleRing, sub: String, modifier: Modifier = Modifier) {
    val c = ringColors()
    val description = I18n.tr("Cycle day {0} of {1}").replace("{0}", "${ring.day}").replace("{1}", "${ring.length}")
    Column(modifier.semantics(mergeDescendants = true) { contentDescription = description }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(184.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(184.dp)) { cycleArcs(ring, c, 12.dp.toPx()) }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(I18n.tr("Day {0}").replace("{0}", "${ring.day}"), color = TextPrimary, fontSize = 32.sp, fontWeight = FontWeight.SemiBold,
                    style = Tabular, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(sub, color = TextMuted, fontSize = 12.sp, style = Tabular, maxLines = 1)
            }
        }
        Spacer(Modifier.height(12.dp))
        // One short line, as on iPhone: period, follicular, fertile and luteal (or period and the other days on a hormonal method).
        val items = buildList {
            add(c.rose to "Period")
            if (ring.phases) {
                add(c.blue to "Follicular")
                if (ring.fertileFrom != null) add(c.gold to "Fertile")
                add(c.luteal to "Luteal")
            } else add(c.blue to "Other days")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (col, label) -> LegendDot(col, label) }
        }
    }
}

/**
 * A short history as rounded bars (Cycle › Insights): the latest in gold with its value above it, the rest in muted navy,
 * a fine dashed line at the average with a small label, and a small muted label under each bar.
 */
@Composable
fun HistoryBarsChart(values: List<Int>, labels: List<String>, average: Int, description: String, modifier: Modifier = Modifier) {
    val gold = ChartGold
    val navy = ChartNavy
    val muted = TextMuted
    val ink = TextPrimary
    val measurer = rememberTextMeasurer()
    val avgLabel = I18n.tr("avg {0}").replace("{0}", "$average")
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(112.dp)) {
            if (values.isEmpty()) return@Canvas
            val top = 22.dp.toPx(); val bottom = size.height
            val lo = (minOf(values.minOrNull() ?: 0, average) * 0.6f)
            val hi = (maxOf(values.maxOrNull() ?: 1, average) * 1.04f).coerceAtLeast(lo + 1f)
            fun y(v: Float) = bottom - ((v - lo) / (hi - lo)) * (bottom - top)
            val col = size.width / values.size
            val bw = (col * 0.42f).coerceAtMost(24.dp.toPx())
            val r = CornerRadius(bw / 2f, bw / 2f)
            values.forEachIndexed { i, v ->
                val cx = col * (i + 0.5f)
                val yt = y(v.toFloat()).coerceAtMost(bottom - bw)
                val last = i == values.size - 1
                drawRoundRect(if (last) gold else navy, Offset(cx - bw / 2f, yt), Size(bw, bottom - yt), r)
                if (last) {
                    val tl = measurer.measure("$v", TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                    val lx = (cx - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width)
                    drawText(tl, topLeft = Offset(lx, (yt - tl.size.height - 4.dp.toPx()).coerceAtLeast(0f)))
                }
            }
            val ay = y(average.toFloat())
            drawLine(muted.copy(alpha = 0.55f), Offset(0f, ay), Offset(size.width, ay), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
            val al = measurer.measure(avgLabel, TextStyle(color = muted, fontSize = 10.sp, fontFeatureSettings = "tnum"))
            drawText(al, topLeft = Offset(2.dp.toPx(), (ay - al.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                val last = i == labels.size - 1
                Text(l, color = if (last) ChartGold else TextMuted, fontSize = 11.sp, maxLines = 1,
                    fontWeight = if (last) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * Fitness › Progress: seven days of steps as rounded bars. Today in gold with its count above it, the rest in muted
 * navy (a day with no steps is a faint stub), a fine dashed goal line with a small label, day initials beneath.
 */
@Composable
fun StepBarsChart(days: List<String>, steps: List<Int>, goal: Int, modifier: Modifier = Modifier) {
    val gold = ChartGold
    val navy = ChartNavy
    val stub = NeutralOverlay(0.10f)
    val muted = TextMuted
    val ink = TextPrimary
    val measurer = rememberTextMeasurer()
    val goalLabel = I18n.tr("Goal {0}").replace("{0}", "%,d".format(java.util.Locale.US, goal))
    val todayLabel = "%,d".format(java.util.Locale.US, steps.lastOrNull() ?: 0)
    val description = I18n.tr("Steps for the last 7 days. Today {0}.").replace("{0}", todayLabel)
    Column(modifier.semantics { contentDescription = description }) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (steps.isEmpty()) return@Canvas
            val top = 22.dp.toPx(); val bottom = size.height
            val maxV = (maxOf(steps.maxOrNull() ?: 0, goal) * 1.06f).coerceAtLeast(1f)
            fun y(v: Int) = bottom - (v / maxV) * (bottom - top)
            val col = size.width / steps.size
            val bw = (col * 0.46f).coerceAtMost(22.dp.toPx())
            val r = CornerRadius(bw / 2f, bw / 2f)
            steps.forEachIndexed { i, v ->
                val cx = col * (i + 0.5f)
                val today = i == steps.size - 1
                if (v <= 0) {
                    drawRoundRect(if (today) gold.copy(alpha = 0.35f) else stub, Offset(cx - bw / 2f, bottom - 6.dp.toPx()), Size(bw, 6.dp.toPx()), CornerRadius(3.dp.toPx(), 3.dp.toPx()))
                } else {
                    val yt = y(v).coerceAtMost(bottom - bw)
                    drawRoundRect(if (today) gold else navy, Offset(cx - bw / 2f, yt), Size(bw, bottom - yt), r)
                    if (today) {
                        val tl = measurer.measure(todayLabel, TextStyle(color = ink, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"))
                        val lx = (cx - tl.size.width / 2f).coerceIn(0f, size.width - tl.size.width)
                        drawText(tl, topLeft = Offset(lx, (yt - tl.size.height - 4.dp.toPx()).coerceAtLeast(0f)))
                    }
                }
            }
            val gy = y(goal)
            drawLine(muted.copy(alpha = 0.55f), Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx())))
            val gl = measurer.measure(goalLabel, TextStyle(color = muted, fontSize = 10.sp, fontFeatureSettings = "tnum"))
            drawText(gl, topLeft = Offset(2.dp.toPx(), (gy - gl.size.height - 2.dp.toPx()).coerceAtLeast(0f)))
        }
        Spacer(Modifier.height(6.dp))
        DayInitials(days, days.size - 1)
    }
}

@Composable
private fun LegendDot(c: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(c))
        Spacer(Modifier.width(6.dp))
        Text(label, color = TextSecondary, fontSize = 11.sp, maxLines = 1)
    }
}
