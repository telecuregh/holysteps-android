package com.holysteps.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.holysteps.app.data.BiblePlaces
import com.holysteps.app.data.CANON_BOOKS
import com.holysteps.app.data.MapMath
import com.holysteps.app.data.MapScale
import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.border
import com.holysteps.app.ui.theme.BgDark
import com.holysteps.app.ui.theme.HarmonyGoldEdge
import com.holysteps.app.ui.theme.SolidSurface
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary
import kotlin.math.abs
import kotlin.math.sqrt

// ─── Dialog ──────────────────────────────────────────────────────────────────

@Composable
fun BibleMapDialog(book: String, ch: Int, onDismiss: () -> Unit) {
    val context   = androidx.compose.ui.platform.LocalContext.current
    val bookIdx   = remember(book) { CANON_BOOKS.indexOf(book) }
    val places    = remember(bookIdx, ch) { BiblePlaces.forChapter(context, bookIdx, ch) }

    Dialog(
        onDismissRequest = onDismiss,
        properties       = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .clip(RoundedCornerShape(20.dp))
                .background(SolidSurface)
                .border(1.dp, HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
        ) {
            Column(Modifier.fillMaxSize()) {
                // Header
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically,
                ) {
                    Text(
                        if (places.isEmpty()) "No places mapped in this chapter"
                        else "${places.size} place${if (places.size == 1) "" else "s"} in this chapter",
                        color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        "✕", color = TextMuted, fontSize = 20.sp,
                        modifier = Modifier.clip(CircleShape).clickable(onClick = onDismiss).padding(8.dp),
                    )
                }
                // Map
                BibleMapCanvas(places = places, modifier = Modifier.weight(1f).fillMaxWidth())
                // Attribution
                Text(
                    BiblePlaces.ATTRIBUTION,
                    color = TextMuted, fontSize = 10.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }
    }
}

// ─── Map canvas ───────────────────────────────────────────────────────────────

private const val TILE_PX = 256.0

@Composable
fun BibleMapCanvas(places: List<BiblePlaces.Place>, modifier: Modifier = Modifier) {
    // Viewport state (default: Jerusalem area)
    var cLat by remember { mutableFloatStateOf(31.8f) }
    var cLon by remember { mutableFloatStateOf(35.5f) }
    var zoom by remember { mutableIntStateOf(5) }

    // Canvas size in px (filled by onSizeChanged)
    var canvasW by remember { mutableFloatStateOf(0f) }
    var canvasH by remember { mutableFloatStateOf(0f) }

    var selected by remember { mutableStateOf<BiblePlaces.Place?>(null) }
    val measurer  = rememberTextMeasurer()

    // Fit viewport to places once canvas dimensions are known
    var fitted by remember { mutableStateOf(false) }
    LaunchedEffect(canvasW, canvasH, places) {
        if (!fitted && canvasW > 0f && canvasH > 0f && places.isNotEmpty()) {
            fitted = true
            val minLat = places.minOf { it.lat.toDouble() }
            val maxLat = places.maxOf { it.lat.toDouble() }
            val minLon = places.minOf { it.lon.toDouble() }
            val maxLon = places.maxOf { it.lon.toDouble() }
            cLat = ((minLat + maxLat) / 2).toFloat()
            cLon = ((minLon + maxLon) / 2).toFloat()
            zoom = MapMath.fitZoom(
                minLat, maxLat, minLon, maxLon,
                canvasW.toDouble(), canvasH.toDouble(),
                paddingPx = 48.0, tilePx = TILE_PX, maxZoom = 9,
            )
        }
    }

    Box(
        modifier
            .onSizeChanged { canvasW = it.width.toFloat(); canvasH = it.height.toFloat() }
            // Tap → select nearest dot
            .pointerInput(places) {
                detectTapGestures { tap ->
                    if (canvasW <= 0f || places.isEmpty()) return@detectTapGestures
                    val nearest = places.minByOrNull { p ->
                        val (px, py) = MapMath.project(
                            p.lat.toDouble(), p.lon.toDouble(),
                            cLat.toDouble(), cLon.toDouble(),
                            zoom, canvasW.toDouble(), canvasH.toDouble(), TILE_PX,
                        )
                        (px - tap.x) * (px - tap.x) + (py - tap.y) * (py - tap.y)
                    }
                    selected = nearest?.let { p ->
                        val (px, py) = MapMath.project(
                            p.lat.toDouble(), p.lon.toDouble(),
                            cLat.toDouble(), cLon.toDouble(),
                            zoom, canvasW.toDouble(), canvasH.toDouble(), TILE_PX,
                        )
                        val d = sqrt((px - tap.x) * (px - tap.x) + (py - tap.y) * (py - tap.y))
                        if (d < 56f) p else null
                    }
                }
            }
            // Pan and pinch-zoom
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pinch = 1f; var travelled = 0f; var engaged = false
                    do {
                        val event = awaitPointerEvent()
                        val zc  = event.calculateZoom()
                        val pan = event.calculatePan()
                        travelled += pan.getDistance()
                        if (!engaged && (travelled > slop || (event.changes.size > 1 && abs(zc - 1f) > 0.02f)))
                            engaged = true
                        if (engaged) {
                            if (pan != Offset.Zero) {
                                val cx = MapMath.worldX(cLon.toDouble(), zoom, TILE_PX)
                                val cy = MapMath.worldY(cLat.toDouble(), zoom, TILE_PX)
                                cLon = MapMath.lonAt(cx - pan.x, zoom, TILE_PX).toFloat().coerceIn(-180f, 180f)
                                cLat = MapMath.latAt(cy - pan.y, zoom, TILE_PX).toFloat().coerceIn(-85f, 85f)
                            }
                            if (zc != 1f) {
                                pinch *= zc
                                val step = MapScale.pinchStep(pinch)
                                if (step != 0) { zoom = (zoom + step).coerceIn(MapMath.MIN_ZOOM, 10); pinch = 1f }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            if (canvasW <= 0f) return@Canvas

            // Helper — project lat/lon to canvas Offset
            fun proj(lat: Double, lon: Double): Offset {
                val (x, y) = MapMath.project(lat, lon,
                    cLat.toDouble(), cLon.toDouble(),
                    zoom, canvasW.toDouble(), canvasH.toDouble(), TILE_PX)
                return Offset(x.toFloat(), y.toFloat())
            }

            // Build a closed path from a list of [lat,lon] pairs
            fun closedPath(pts: List<DoubleArray>): Path = Path().apply {
                val o = proj(pts[0][0], pts[0][1])
                moveTo(o.x, o.y)
                pts.drop(1).forEach { (la, lo) -> val p = proj(la, lo); lineTo(p.x, p.y) }
                close()
            }

            // Build an open polyline path
            fun openPath(pts: List<DoubleArray>): Path = Path().apply {
                val o = proj(pts[0][0], pts[0][1])
                moveTo(o.x, o.y)
                pts.drop(1).forEach { (la, lo) -> val p = proj(la, lo); lineTo(p.x, p.y) }
            }

            // ── Land background ────────────────────────────────────────────
            drawRect(COLOR_LAND)

            // ── Mediterranean Sea ──────────────────────────────────────────
            drawPath(closedPath(MED_SEA_POLY), COLOR_SEA)

            // ── Gulf of Aqaba ──────────────────────────────────────────────
            drawPath(closedPath(AQABA_POLY), COLOR_SEA)

            // ── Dead Sea (oval) ────────────────────────────────────────────
            run {
                val c  = proj(DEAD_SEA_LAT, DEAD_SEA_LON)
                val rx = abs(proj(DEAD_SEA_LAT, DEAD_SEA_LON + DEAD_SEA_DW).x - c.x)
                val ry = abs(proj(DEAD_SEA_LAT + DEAD_SEA_DH, DEAD_SEA_LON).y - c.y)
                drawOval(COLOR_SEA, topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2f, ry * 2f))
            }

            // ── Sea of Galilee (oval) ──────────────────────────────────────
            run {
                val c  = proj(GALILEE_LAT, GALILEE_LON)
                val rx = abs(proj(GALILEE_LAT, GALILEE_LON + GALILEE_DW).x - c.x)
                val ry = abs(proj(GALILEE_LAT + GALILEE_DH, GALILEE_LON).y - c.y)
                drawOval(COLOR_SEA, topLeft = Offset(c.x - rx, c.y - ry), size = Size(rx * 2f, ry * 2f))
            }

            // ── Jordan River ───────────────────────────────────────────────
            drawPath(openPath(JORDAN), COLOR_RIVER, style = Stroke(width = 2.5f))

            // ── Nile ───────────────────────────────────────────────────────
            drawPath(openPath(NILE), COLOR_RIVER, style = Stroke(width = 2.5f))

            // ── Place dots ─────────────────────────────────────────────────
            for (p in places) {
                val o   = proj(p.lat.toDouble(), p.lon.toDouble())
                val sel = p === selected
                drawCircle(if (sel) COLOR_DOT_SEL else COLOR_DOT, if (sel) 10f else 7f, center = o)
                drawCircle(Color.White, if (sel) 10f else 7f, center = o, style = Stroke(width = 1.5f))
            }

            // ── Label for selected place ───────────────────────────────────
            selected?.let { p ->
                val o      = proj(p.lat.toDouble(), p.lon.toDouble())
                val layout = measurer.measure(p.name,
                    TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium))
                val lw = layout.size.width + 16f
                val lh = layout.size.height + 10f
                val lx = (o.x - lw / 2f).coerceIn(4f, canvasW - lw - 4f)
                val ly = (o.y - lh - 14f).coerceIn(4f, canvasH - lh - 4f)
                drawRoundRect(Color(0xCC000000),
                    topLeft      = Offset(lx, ly),
                    size         = Size(lw, lh),
                    cornerRadius = CornerRadius(6f))
                drawText(layout, topLeft = Offset(lx + 8f, ly + 5f))
            }
        }

        // ── Zoom buttons ───────────────────────────────────────────────────
        Column(
            Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            ZoomBtn("+") { zoom = (zoom + 1).coerceAtMost(10) }
            ZoomBtn("−") { zoom = (zoom - 1).coerceAtLeast(MapMath.MIN_ZOOM) }
        }
    }
}

@Composable
private fun ZoomBtn(label: String, onClick: () -> Unit) {
    Box(
        Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x99000000))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

// ─── Colors ───────────────────────────────────────────────────────────────────

private val COLOR_LAND    = Color(0xFFD9CBAD)
private val COLOR_SEA     = Color(0xFF4A7B9D)
private val COLOR_RIVER   = Color(0xFF4A7B9D).copy(alpha = 0.65f)
private val COLOR_DOT     = Color(0xFFE8562A)
private val COLOR_DOT_SEL = Color(0xFFFFD700)

// ─── Base map geometry — approximate outlines (public domain) ─────────────────

/** Mediterranean Sea polygon (simplified Levant coast, clockwise, sea fills the enclosed west side). */
private val MED_SEA_POLY = listOf(
    da(38.0, 25.0),  da(38.0, 36.5),  da(37.0, 36.3),  da(36.0, 36.0),
    da(35.6, 35.9),  da(34.5, 35.5),  da(33.9, 35.2),  da(32.1, 34.8),
    da(31.5, 34.5),  da(31.2, 34.3),  da(30.9, 32.3),  da(29.0, 32.6),
    da(27.0, 33.0),  da(25.0, 32.0),  da(25.0, 25.0),  da(38.0, 25.0),
)

/** Gulf of Aqaba / northern Red Sea tip. */
private val AQABA_POLY = listOf(
    da(29.5, 34.7),  da(29.5, 35.0),  da(28.0, 34.5),  da(28.0, 34.4),
)

// Dead Sea: center and half-extents in degrees
private const val DEAD_SEA_LAT = 31.52;  private const val DEAD_SEA_LON = 35.47
private const val DEAD_SEA_DW  = 0.14;   private const val DEAD_SEA_DH  = 0.40

// Sea of Galilee: center and half-extents in degrees
private const val GALILEE_LAT = 32.82;   private const val GALILEE_LON = 35.59
private const val GALILEE_DW  = 0.10;    private const val GALILEE_DH  = 0.14

/** Jordan River polyline (simplified). */
private val JORDAN = listOf(
    da(33.1, 35.65),  da(32.9, 35.60),  da(32.7, 35.57),
    da(32.5, 35.59),  da(32.1, 35.57),  da(31.8, 35.56),
)

/** Nile lower stretch (very simplified). */
private val NILE = listOf(
    da(31.2, 32.0),  da(30.9, 31.6),  da(30.1, 31.1),  da(29.5, 31.2),
)

/** Shorthand: [lat, lon] DoubleArray literal. */
private fun da(lat: Double, lon: Double): DoubleArray = doubleArrayOf(lat, lon)
