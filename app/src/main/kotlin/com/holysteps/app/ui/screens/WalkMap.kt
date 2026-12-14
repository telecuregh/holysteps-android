package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.BuildConfig
import com.holysteps.app.data.MapMath
import com.holysteps.app.data.MapScale
import com.holysteps.app.data.MapTiles
import com.holysteps.app.data.TileBackoff
import com.holysteps.app.data.TileCachePolicy
import com.holysteps.app.data.CachedTile
import com.holysteps.app.data.TileQueue
import com.holysteps.app.data.PaceBand
import com.holysteps.app.data.RouteBounds
import com.holysteps.app.data.RoutePoint
import com.holysteps.app.ui.theme.PremiumDark
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

// ═════════════════════════════════════════════════════════════════════════════
// The map. Tiles come from OpenStreetMap by way of HolySteps' own server (which caches them for everyone), are kept on
// the phone for a week, and are drawn on a Canvas with the walk's route on top, colored by how fast each stretch was.
// Only the tile numbers leave the phone (which part of the world is on screen), never the route, and never your name
// or account.
// ═════════════════════════════════════════════════════════════════════════════

/** A place drawn on the map as a small round badge (a prayer walk's places). Tapping one shows its [label]. */
data class MapMark(val lat: Double, val lon: Double, val emoji: String, val label: String)

/** Colors for the route, by pace band; the same colors are used in the legend on the summary. */
val BandColors = listOf(
    Color(0xFF94A3B8), // stroll
    Color(0xFF38BDF8), // easy
    Color(0xFF22C55E), // moderate
    Color(0xFFF59E0B), // brisk
    Color(0xFFEF4444)  // power
)
val BandUnknown = Color(0xFF64748B)

fun bandColor(band: Int): Color = BandColors.getOrNull(band) ?: BandUnknown

/**
 * The same five paces on the night sky. The sky draws everything through a soft-colour filter, which would leave the day
 * set looking washed out and too alike, so these are a little brighter and cleaner; after the filter they read as five
 * distinct, quiet tones.
 */
val BandColorsNight = listOf(
    Color(0xFFB7C3D4), // stroll
    Color(0xFF52D2FF), // easy
    Color(0xFF4BE38F), // moderate
    Color(0xFFFFBA4D), // brisk
    Color(0xFFFF6E6E)  // power
)
val BandUnknownNight = Color(0xFF8793A6)

fun bandColor(band: Int, night: Boolean): Color =
    if (night) BandColorsNight.getOrNull(band) ?: BandUnknownNight else bandColor(band)

/** The pace colour for the look the screen is in (night sky or day); use this inside composables. */
@Composable
fun paceColor(band: Int): Color = bandColor(band, PremiumDark)

/** The colour for "standing still" in the look the screen is in. */
@Composable
fun standingColor(): Color = if (PremiumDark) BandUnknownNight else BandUnknown

/**
 * The 4×5 colour matrix (Compose's layout; the offsets are 0..255) that turns a daytime OpenStreetMap tile into a night
 * map: invert it, turn the hues back half way round so water stays blue and parks stay green, soften the colours, and
 * lift the blacks a little so roads and their outlines stay readable. Applied as a filter, so tiles stay the ordinary
 * ones everyone shares and nothing is downloaded twice.
 */
internal fun nightMapMatrix(saturation: Float = 0.8f, scale: Float = 1.1f, lift: Float = 20f): FloatArray {
    val hue = arrayOf(                       // CSS hue-rotate(180deg)
        floatArrayOf(-0.574f, 1.430f, 0.144f),
        floatArrayOf(0.426f, 0.430f, 0.144f),
        floatArrayOf(0.426f, 1.430f, -0.856f)
    )
    val lum = floatArrayOf(0.213f, 0.715f, 0.072f)
    val m = FloatArray(20)
    for (i in 0..2) {
        var rowSum = 0f
        for (j in 0..2) {
            // (soft colours × hue turn), row i, column j. The soft-colour step is (1 − s)·luminance + s·identity.
            var sh = 0f
            for (k in 0..2) sh += ((1f - saturation) * lum[k] + if (i == k) saturation else 0f) * hue[k][j]
            m[i * 5 + j] = -scale * sh
            rowSum += sh
        }
        m[i * 5 + 4] = 255f * scale * rowSum + lift
    }
    m[18] = 1f
    return m
}

private val NightTileFilter: ColorFilter by lazy { ColorFilter.colorMatrix(ColorMatrix(nightMapMatrix())) }

/** The ink the map is drawn and labelled with: the day set, or the night set (dark glass, warm white, sage). */
private class MapInk(
    val ground: Color,            // behind tiles that have not arrived yet
    val casing: Color,            // outline under the route so it stands off the streets
    val glass: Color,             // buttons and note boxes
    val glassEdge: Color,         // their hairline edge (transparent by day)
    val text: Color,
    val soft: Color,              // the attribution strip
    val softText: Color,
    val ring: Color,              // the white ring round "you are here" and the start/end dots
    val you: Color,               // the default "you are here" colour
    val start: Color,
    val end: Color,
    val badge: Color,             // place badges
    val badgeRing: Color,
    val badgeChosen: Color,
    val shadow: Color
)

private val DayInk = MapInk(
    ground = Color(0xFFE5E7EB), casing = Color.White, glass = Color.White.copy(alpha = 0.92f), glassEdge = Color.Transparent,
    text = Color(0xFF111827), soft = Color.White.copy(alpha = 0.75f), softText = Color(0xFF374151),
    ring = Color.White, you = Color(0xFF2563EB), start = Color(0xFF16A34A), end = Color(0xFFDC2626),
    badge = Color.White, badgeRing = Color(0xFF7C3AED), badgeChosen = Color(0xFFF59E0B), shadow = Color.Black.copy(alpha = 0.22f)
)

private val NightInk = MapInk(
    ground = Color(0xFF16171C), casing = Color(0xE60A0B0F), glass = Color(0xE61D1E24), glassEdge = Color(0x33F3EEE8),
    text = Color(0xFFF3EEE8), soft = Color(0x99121318), softText = Color(0xFFB9B2AA),
    ring = Color(0xFFF3EEE8), you = Color(0xFF8CB8AE), start = Color(0xFF4ADE80), end = Color(0xFFFB7185),
    badge = Color(0xFF1D1E24), badgeRing = Color(0xFFA78BFA), badgeChosen = Color(0xFFFBBF24), shadow = Color.Black.copy(alpha = 0.45f)
)

/** What one download attempt came to. */
private sealed class Fetched {
    class Got(val bytes: ByteArray) : Fetched()
    /** The server asked us to slow down. */
    class Limited(val waitMs: Long) : Fetched()
    /** Couldn't reach it, or it had a problem of its own. */
    object Down : Fetched()
    /** The request itself was wrong; asking again won't help. */
    object Bad : Fetched()
}

/**
 * Gets map tiles to the screen without ever blocking it or hammering a server.
 *  - A tile is looked for in memory, then on disk, then on the HolySteps server (which caches for everyone), then, only
 *    if that server can't be reached, on OpenStreetMap directly.
 *  - Waiting requests are served newest first; ones the person has already panned past expire instead of piling up.
 *  - Two downloads at a time, a pause when a server says "slow down", and a growing wait before retrying a failure.
 *  - Disk writes are atomic, damaged files are deleted, the cache is size-capped, and an old tile is better than a
 *    blank one when there is no connection.
 */
private object TileStore {
    private const val QUEUE_AGE_MS = 8_000L
    private const val MAX_WORKERS = 2                       // OpenStreetMap's policy allows two at once
    private const val PROXY_SKIP_MS = 120_000L

    private val mem = object : android.util.LruCache<String, ImageBitmap>(memoryBudget()) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }
    private val lock = Any()
    private val queue = TileQueue<MapMath.TileId>(QUEUE_AGE_MS)
    private val running = HashSet<String>()
    private var workers = 0
    private val failures = ConcurrentHashMap<String, Pair<Int, Long>>()   // key -> (count, don't-retry-before)
    @Volatile private var backoffUntil = 0L
    @Volatile private var proxySkipUntil = 0L
    @Volatile private var netFailures = 0
    private val pruned = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /** Counts up whenever a tile arrives, so the map redraws. */
    val arrivals = MutableStateFlow(0)
    /** True after several downloads in a row couldn't connect, so the map can say so. */
    val stalled = MutableStateFlow(false)

    private fun memoryBudget(): Int {
        val max = Runtime.getRuntime().maxMemory()
        return (max / 16).coerceIn(8L * 1024 * 1024, 24L * 1024 * 1024).toInt()
    }

    fun peek(id: MapMath.TileId): ImageBitmap? = mem.get(MapTiles.key(id))

    fun request(ctx: Context, id: MapMath.TileId) {
        val key = MapTiles.key(id)
        if (mem.get(key) != null) return
        val now = System.currentTimeMillis()
        val f = failures[key]
        if (f != null && now < f.second) return
        val app = ctx.applicationContext
        synchronized(lock) {
            if (key in running) return
            queue.push(id, now)
        }
        if (pruned.compareAndSet(false, true)) scope.launch { runCatching { prune(app) } }
        pump(app)
    }

    private fun pump(app: Context) {
        synchronized(lock) {
            while (workers < MAX_WORKERS && queue.size > 0 && System.currentTimeMillis() >= backoffUntil) {
                workers++
                scope.launch { work(app) }
            }
        }
    }

    private suspend fun work(app: Context) {
        while (true) {
            val id: MapMath.TileId? = synchronized(lock) {
                val now = System.currentTimeMillis()
                val next = if (now < backoffUntil) null else queue.pop(now)
                if (next == null) workers-- else running.add(MapTiles.key(next))
                next
            }
            if (id == null) return
            val key = MapTiles.key(id)
            try { fetch(app, id) } catch (_: Exception) { noteFailure(key) } finally { synchronized(lock) { running.remove(key) } }
        }
    }

    private fun fetch(app: Context, id: MapMath.TileId) {
        val key = MapTiles.key(id)
        var img: ImageBitmap? = null
        val cached = readDisk(app, id, allowStale = false)
        if (cached != null) {
            img = decode(cached)
            if (img == null) file(app, id).delete()                   // damaged: never trust it again
        }
        if (img == null) {
            when (val r = download(id)) {
                is Fetched.Got -> {
                    img = decode(r.bytes)
                    if (img != null) { writeDisk(app, id, r.bytes); netFailures = 0; stalled.value = false }
                }
                is Fetched.Limited -> backoffUntil = System.currentTimeMillis() + r.waitMs
                is Fetched.Down -> if (++netFailures >= 3) stalled.value = true
                is Fetched.Bad -> Unit
            }
            // An old tile is better than a blank one.
            if (img == null) readDisk(app, id, allowStale = true)?.let { img = decode(it) }
        }
        val got = img
        if (got != null) {
            mem.put(key, got); failures.remove(key)
            arrivals.update { it + 1 }
        } else noteFailure(key)
    }

    private fun noteFailure(key: String) {
        if (failures.size > 500) failures.clear()
        val n = (failures[key]?.first ?: 0) + 1
        failures[key] = n to System.currentTimeMillis() + TileBackoff.delayMs(n)
    }

    private fun decode(bytes: ByteArray): ImageBitmap? = try {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.takeIf { it.width in 1..1024 && it.height in 1..1024 }?.asImageBitmap()
    } catch (_: OutOfMemoryError) {
        mem.evictAll(); null                                                  // free what we can; the tile will be asked for again
    } catch (_: Exception) { null }

    private fun file(ctx: Context, id: MapMath.TileId) = File(ctx.cacheDir, "tiles/${id.z}/${id.x}/${id.y}.png")

    private fun readDisk(ctx: Context, id: MapMath.TileId, allowStale: Boolean): ByteArray? = runCatching {
        val f = file(ctx, id)
        if (!f.exists()) return@runCatching null
        val age = System.currentTimeMillis() - f.lastModified()
        if (!allowStale && age >= TileCachePolicy.FRESH_MS) return@runCatching null
        if (f.length() !in 9..MapTiles.MAX_TILE_BYTES.toLong()) { f.delete(); return@runCatching null }
        f.readBytes().takeIf { MapTiles.isPng(it) } ?: run { f.delete(); null }
    }.getOrNull()

    /** Writes to a temporary file and renames it, so a crash or a full disk never leaves half a tile behind. */
    private fun writeDisk(ctx: Context, id: MapMath.TileId, bytes: ByteArray) {
        runCatching {
            val f = file(ctx, id)
            f.parentFile?.mkdirs()
            val tmp = File(f.parentFile, "${f.name}.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) tmp.delete() }
        }
    }

    private fun prune(ctx: Context) {
        val root = File(ctx.cacheDir, "tiles")
        if (!root.isDirectory) return
        val files = root.walkTopDown().filter { it.isFile }.map { CachedTile(it.path, it.lastModified(), it.length()) }.toList()
        // Leftover temp files from an interrupted write go too.
        files.filter { it.path.endsWith(".tmp") }.forEach { File(it.path).delete() }
        TileCachePolicy.selectPrune(files.filterNot { it.path.endsWith(".tmp") }, System.currentTimeMillis()).forEach { File(it).delete() }
    }

    private fun download(id: MapMath.TileId): Fetched {
        val now = System.currentTimeMillis()
        if (now >= proxySkipUntil) {
            val r = get(MapTiles.proxyUrl(id), MapTiles.PROXY_HOST)
            if (r is Fetched.Got || r is Fetched.Limited || r is Fetched.Bad) return r
            proxySkipUntil = now + PROXY_SKIP_MS                                   // our server is having trouble; go direct for a while
        }
        return get(MapTiles.osmUrl(id), MapTiles.OSM_HOST)
    }

    private fun get(url: String, host: String): Fetched {
        val c = try { URL(url).openConnection() as HttpURLConnection } catch (_: Exception) { return Fetched.Bad }
        return try {
            if (c.url.protocol != "https" || c.url.host != host) return Fetched.Bad
            c.instanceFollowRedirects = false
            c.connectTimeout = 8_000; c.readTimeout = 10_000
            // OpenStreetMap requires an identifying User-Agent.
            c.setRequestProperty("User-Agent", "HolySteps/${BuildConfig.VERSION_NAME} (Android; https://holysteps.org)")
            c.setRequestProperty("Accept", "image/png")
            // Our tile server serves new tiles only to the real HolySteps app (so it can't be used as a free map
            // service). It gets an App Check token, never the account's sign-in token: which map squares are fetched
            // must not be linkable to a person (they trace a walk). OpenStreetMap itself gets neither.
            if (host == MapTiles.PROXY_HOST) tileToken()?.let { c.setRequestProperty("X-Firebase-AppCheck", it) }
            when (val code = c.responseCode) {
                200 -> {
                    if (c.contentLength > MapTiles.MAX_TILE_BYTES) return Fetched.Bad
                    val bytes = c.inputStream.use { it.readNBytesCapped(MapTiles.MAX_TILE_BYTES + 1) }
                    if (MapTiles.isPng(bytes)) Fetched.Got(bytes) else Fetched.Down   // a captive portal's web page, for example
                }
                429, 503 -> Fetched.Limited((c.getHeaderField("Retry-After")?.toLongOrNull()?.coerceIn(5L, 300L) ?: 60L) * 1000L)
                400, 403, 404 -> Fetched.Bad
                else -> Fetched.Down
            }
        } catch (_: Exception) {
            Fetched.Down
        } finally { c.disconnect() }
    }

    /**
     * This app's App Check token (not linked to the account), reused for a few minutes (tiles come in bursts). Called on
     * a download thread. Never the Firebase sign-in token.
     */
    @Volatile private var token: Pair<String, Long>? = null
    private fun tileToken(): String? {
        token?.let { (t, at) -> if (System.currentTimeMillis() - at < 5 * 60_000L) return t }
        return com.holysteps.app.security.AppCheckSetup.tokenBlocking()?.also { token = it to System.currentTimeMillis() }
    }

    private fun java.io.InputStream.readNBytesCapped(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (out.size() < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}

/**
 * The map with the route. With [follow] the view stays on the newest point (for a live walk) until the person drags it,
 * and a recenter button brings it back. Otherwise the view is fitted to the whole route.
 *
 * Pinch, double-tap, the + and − buttons and dragging all work. While a tile is still loading, the blurrier picture
 * from a lower zoom is shown in its place, so the map never flashes empty.
 *
 * To show someone else's position (the safety circle), pass [markerColor], [accuracyM] and [showStart] = false.
 */
@Composable
fun WalkMap(
    route: List<RoutePoint>,
    modifier: Modifier = Modifier,
    follow: Boolean = false,
    shape: androidx.compose.ui.graphics.Shape = RoundedCornerShape(16.dp),
    markerColor: Color = Color.Unspecified,
    accuracyM: Double = 0.0,
    showStart: Boolean = true,
    description: String = "Map of the walk route",
    offlineNote: String = "Map pictures can't load right now. Your route is still being recorded.",
    marks: List<MapMark> = emptyList(),
    /** One entry per route point: false where others never see the route (drawn gray, for the owner only). */
    shownToOthers: BooleanArray? = null,
    /** Private zones, drawn as soft circles (owner only). */
    zones: List<com.holysteps.app.data.PrivateZone> = emptyList(),
    /** Long-press on the map: the place pressed (used to add a private zone). */
    onLongPress: ((Double, Double) -> Unit)? = null
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    // On the night sky the map is drawn dark and muted, with dark glass controls; by day it stays the ordinary map.
    val night = PremiumDark
    val ink = if (night) NightInk else DayInk
    val you = if (markerColor == Color.Unspecified) ink.you else markerColor
    val tileFilter = if (night) NightTileFilter else null
    val tilePx = with(density) { 192.dp.toPx() }.toDouble()
    var size by remember { mutableStateOf(IntSize.Zero) }
    var zoom by remember { mutableStateOf(if (follow) 17 else -1) }
    // Where the person has dragged the map to (lat, lon); null means "wherever it would be by itself".
    var anchor by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    val arrivals by TileStore.arrivals.collectAsState()
    var picked by remember { mutableStateOf<MapMark?>(null) }
    val measurer = rememberTextMeasurer()
    val badgeStyle = remember { TextStyle(fontSize = 13.sp) }
    val badgeLayouts = remember(marks.map { it.emoji }.toSet()) { marks.map { it.emoji }.toSet().associateWith { measurer.measure(it, badgeStyle) } }
    val stalled by TileStore.stalled.collectAsState()

    val bounds = remember(route) { RouteBounds.of(route) }
    val last = route.lastOrNull()

    // Fit the whole route once the view's size is known (static maps), or pick a street-level zoom (live).
    val fitZ = remember(bounds, size, follow) {
        if (follow || bounds == null || size.width == 0) 17
        else MapMath.fitZoom(bounds.minLat, bounds.maxLat, bounds.minLon, bounds.maxLon, size.width.toDouble(), size.height.toDouble(),
            with(density) { 36.dp.toPx() }.toDouble(), tilePx, maxZoom = 17)
    }
    val z = if (zoom < 0) fitZ else zoom

    val baseLat = if (follow) last?.lat ?: bounds?.centerLat ?: 0.0 else bounds?.centerLat ?: 0.0
    val baseLon = if (follow) last?.lon ?: bounds?.centerLon ?: 0.0 else bounds?.centerLon ?: 0.0
    val cLat = anchor?.first ?: baseLat
    val cLon = anchor?.second ?: baseLon

    val placed = remember(cLat, cLon, z, size) {
        if (size.width == 0 || bounds == null && last == null) emptyList()
        else MapMath.farthestFirst(MapMath.tilesFor(cLat, cLon, z, size.width.toDouble(), size.height.toDouble(), tilePx),
            size.width.toDouble(), size.height.toDouble(), tilePx)
    }
    // Ask for what's missing, and keep asking every few seconds while something still is (a failed tile waits its turn).
    LaunchedEffect(placed) {
        while (true) {
            var missing = false
            for (p in placed) if (TileStore.peek(p.tile) == null) { TileStore.request(ctx, p.tile); missing = true }
            if (!missing) break
            delay(4_000)
        }
    }
    val anyMissing = placed.any { TileStore.peek(it.tile) == null }

    val dragBy = rememberUpdatedState(fun(dx: Float, dy: Float) {
        val lat = MapMath.latAt(MapMath.worldY(cLat, z, tilePx) - dy, z, tilePx).coerceIn(-85.0, 85.0)
        var lon = MapMath.lonAt(MapMath.worldX(cLon, z, tilePx) - dx, z, tilePx)
        if (lon > 180.0) lon -= 360.0 else if (lon < -180.0) lon += 360.0
        anchor = lat to lon
    })
    val zoomBy = rememberUpdatedState(fun(step: Int) { zoom = (z + step).coerceIn(MapMath.MIN_ZOOM, MapMath.MAX_ZOOM) })
    // A tap on a badge shows what it is; a tap anywhere else hides that again.
    val tapAt = rememberUpdatedState(fun(at: Offset) {
        if (marks.isEmpty() || size.width == 0) { picked = null; return }
        val reach = with(density) { 22.dp.toPx() }
        picked = marks.minByOrNull { m ->
            val (x, y) = MapMath.project(m.lat, m.lon, cLat, cLon, z, size.width.toDouble(), size.height.toDouble(), tilePx)
            kotlin.math.hypot(x - at.x, y - at.y)
        }?.takeIf { m ->
            val (x, y) = MapMath.project(m.lat, m.lon, cLat, cLon, z, size.width.toDouble(), size.height.toDouble(), tilePx)
            kotlin.math.hypot(x - at.x, y - at.y) <= reach
        }
    })

    val longPressAt = rememberUpdatedState(fun(at: Offset) {
        val cb = onLongPress ?: return
        if (size.width == 0) return
        val lat = MapMath.latAt(MapMath.worldY(cLat, z, tilePx) + at.y - size.height / 2.0, z, tilePx)
        var lon = MapMath.lonAt(MapMath.worldX(cLon, z, tilePx) + at.x - size.width / 2.0, z, tilePx)
        if (lon > 180.0) lon -= 360.0 else if (lon < -180.0) lon += 360.0
        cb(lat.coerceIn(-85.0, 85.0), lon)
    })

    Box(
        modifier
            .clip(shape)
            .background(ink.ground)
            .onSizeChanged { size = it }
            .semantics { contentDescription = com.holysteps.app.i18n.tr(description) }
            .pointerInput(onLongPress != null) {
                detectTapGestures(onDoubleTap = { zoomBy.value(1) }, onTap = { tapAt.value(it) },
                    onLongPress = if (onLongPress == null) null else { at -> longPressAt.value(at) })
            }
            .pointerInput(Unit) {
                val slop = viewConfiguration.touchSlop
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var pinch = 1f
                    var travelled = 0f
                    var engaged = false
                    do {
                        val event = awaitPointerEvent()
                        val zc = event.calculateZoom()
                        val pan = event.calculatePan()
                        travelled += pan.getDistance()
                        // A tap must stay a tap, so nothing moves until the fingers have clearly travelled or pinched.
                        if (!engaged && (travelled > slop || (event.changes.size > 1 && kotlin.math.abs(zc - 1f) > 0.02f))) engaged = true
                        if (engaged) {
                            if (pan != Offset.Zero) dragBy.value(pan.x, pan.y)
                            if (zc != 1f) {
                                pinch *= zc
                                val step = MapScale.pinchStep(pinch)
                                if (step != 0) { zoomBy.value(step); pinch = 1f }
                            }
                            event.changes.forEach { if (it.positionChanged()) it.consume() }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE") val tick = arrivals                 // read so the map redraws when a tile arrives
            val w = size.width.toDouble(); val h = size.height.toDouble()
            val dstSize = IntSize(Math.ceil(tilePx).toInt() + 1, Math.ceil(tilePx).toInt() + 1)
            for (p in placed) {
                val dst = IntOffset(Math.round(p.left).toInt(), Math.round(p.top).toInt())
                val img = TileStore.peek(p.tile)
                if (img != null) {
                    drawImage(img, srcOffset = IntOffset.Zero, srcSize = IntSize(img.width, img.height), dstOffset = dst, dstSize = dstSize, colorFilter = tileFilter)
                } else {
                    // Not here yet: stretch the nearest blurrier picture we do have, so there's no empty gap.
                    for (levels in 1..3) {
                        val crop = MapMath.ancestor(p.tile, levels) ?: break
                        val parent = TileStore.peek(crop.parent) ?: continue
                        val sw = (parent.width * crop.fsize).toInt().coerceAtLeast(1)
                        val sh = (parent.height * crop.fsize).toInt().coerceAtLeast(1)
                        drawImage(parent, srcOffset = IntOffset((parent.width * crop.fx).toInt(), (parent.height * crop.fy).toInt()),
                            srcSize = IntSize(sw, sh), dstOffset = dst, dstSize = dstSize, colorFilter = tileFilter)
                        break
                    }
                }
            }
            fun pt(r: RoutePoint): Offset {
                val (x, y) = MapMath.project(r.lat, r.lon, cLat, cLon, z, w, h, tilePx)
                return Offset(x.toFloat(), y.toFloat())
            }
            fun offscreen(a: Offset, b: Offset) =
                (a.x < -50 && b.x < -50) || (a.y < -50 && b.y < -50) || (a.x > size.width + 50 && b.x > size.width + 50) || (a.y > size.height + 50 && b.y > size.height + 50)
            // Private zones (owner only): a soft circle around each moved center.
            for (zn in zones) {
                val (zx, zy) = MapMath.project(zn.lat, zn.lon, cLat, cLon, z, w, h, tilePx)
                val rad = (zn.radiusM / MapScale.metersPerPixel(zn.lat, z, tilePx)).toFloat()
                if (rad < 2f || rad > 20_000f) continue
                drawCircle(Color(0xFF7C3AED).copy(alpha = 0.12f), rad, Offset(zx.toFloat(), zy.toFloat()))
                drawCircle(Color(0xFF7C3AED).copy(alpha = 0.55f), rad, Offset(zx.toFloat(), zy.toFloat()), style = Stroke(2.dp.toPx()))
            }
            val casing = 9.dp.toPx(); val line = 5.dp.toPx()
            val hiddenInk = if (night) Color(0xFF5B6170) else Color(0xFF9CA3AF)
            fun shown(i: Int) = shownToOthers == null || (shownToOthers.getOrElse(i) { true } && shownToOthers.getOrElse(i - 1) { true })
            for (i in 1 until route.size) {
                val a = route[i - 1]; val b = route[i]
                if (a.seg != b.seg) continue
                val pa = pt(a); val pb = pt(b)
                if (offscreen(pa, pb)) continue
                drawLine(ink.casing, pa, pb, casing, StrokeCap.Round)
            }
            for (i in 1 until route.size) {
                val a = route[i - 1]; val b = route[i]
                if (a.seg != b.seg) continue
                val pa = pt(a); val pb = pt(b)
                if (offscreen(pa, pb)) continue
                drawLine(if (shown(i)) bandColor(b.band, night) else hiddenInk, pa, pb, line, StrokeCap.Round)
            }
            if (route.isNotEmpty() && showStart) {
                val s = pt(route.first())
                drawCircle(ink.ring, 8.dp.toPx(), s); drawCircle(ink.start, 5.dp.toPx(), s)
                if (!follow && route.size > 1) {
                    val e = pt(route.last())
                    drawCircle(ink.ring, 8.dp.toPx(), e); drawCircle(ink.end, 5.dp.toPx(), e)
                }
            }
            // Places prayed for: a round badge with the place's emoji (the picked one ringed in gold).
            val badge = 12.dp.toPx()
            for (m in marks) {
                val (mx, my) = MapMath.project(m.lat, m.lon, cLat, cLon, z, w, h, tilePx)
                val c = Offset(mx.toFloat(), my.toFloat())
                if (c.x < -badge || c.y < -badge || c.x > size.width + badge || c.y > size.height + badge) continue
                val chosen = m == picked
                drawCircle(ink.shadow, badge + 1.dp.toPx(), c + Offset(0f, 1.5.dp.toPx()))
                drawCircle(ink.badge, badge, c)
                drawCircle(if (chosen) ink.badgeChosen else ink.badgeRing, badge, c, style = Stroke((if (chosen) 3 else 2).dp.toPx()))
                badgeLayouts[m.emoji]?.let { l -> drawText(l, topLeft = Offset(c.x - l.size.width / 2f, c.y - l.size.height / 2f)) }
            }
            if (follow && last != null) {
                val c = pt(last)
                // How sure the GPS is: a faint circle as wide as the uncertainty (only when it is big enough to see).
                val acc = (accuracyM / MapScale.metersPerPixel(last.lat, z, tilePx)).toFloat()
                if (acc > 14.dp.toPx() && acc < w.toFloat()) drawCircle(you.copy(alpha = 0.12f), acc, c)
                drawCircle(you.copy(alpha = 0.2f), 18.dp.toPx(), c)
                drawCircle(ink.ring, 9.dp.toPx(), c)
                drawCircle(you, 6.dp.toPx(), c, style = androidx.compose.ui.graphics.drawscope.Fill)
            }
        }

        // Controls
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            MapButton("+", "Zoom in", ink) { zoomBy.value(1) }
            MapButton("−", "Zoom out", ink) { zoomBy.value(-1) }
            if (anchor != null || (!follow && zoom >= 0)) MapButton("◎", if (follow) "Back to the latest position" else "Fit the whole route", ink) {
                anchor = null; if (!follow) zoom = -1
            }
        }
        picked?.takeIf { it in marks }?.let { m ->
            Text("${m.emoji} ${m.label}", color = ink.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).fillMaxWidth(0.75f)
                    .clip(RoundedCornerShape(8.dp)).background(ink.glass).border(0.5.dp, ink.glassEdge, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp))
        }
        Text(
            MapTiles.ATTRIBUTION, color = ink.softText, fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomEnd).background(ink.soft).padding(horizontal = 4.dp, vertical = 1.dp)
        )
        if (stalled && anyMissing && route.isNotEmpty()) {
            Text(offlineNote, color = ink.text, fontSize = 11.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).fillMaxWidth(0.7f)
                    .clip(RoundedCornerShape(8.dp)).background(ink.glass).border(0.5.dp, ink.glassEdge, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 5.dp))
        }
        if (route.isEmpty()) {
            Text("Finding your location…", color = ink.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.align(Alignment.Center)
                    .clip(RoundedCornerShape(10.dp)).background(ink.glass).border(0.5.dp, ink.glassEdge, RoundedCornerShape(10.dp)).padding(12.dp))
        }
    }
}

@Composable
private fun MapButton(label: String, description: String, ink: MapInk, onClick: () -> Unit) {
    Box(
        Modifier.padding(bottom = 6.dp).size(40.dp).clip(CircleShape).background(ink.glass).border(0.5.dp, ink.glassEdge, CircleShape)
            .semantics { contentDescription = com.holysteps.app.i18n.tr(description); role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(label, color = ink.text, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clearAndSetSemantics { }) }
}

/** A small legend: which color is which pace. */
@Composable
fun BandLegend(modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)) {
        PaceBand.entries.forEach { b ->
            androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(paceColor(b.ordinal)))
                androidx.compose.foundation.layout.Spacer(Modifier.size(4.dp))
                Text(b.label, color = com.holysteps.app.ui.theme.TextMuted, fontSize = 11.sp)
            }
        }
    }
}

/**
 * Map tiles for a share picture: asks for any that aren't loaded yet and waits up to [waitMs] for them. Only tile
 * numbers are requested (as for the map on screen); the picture is drawn on the phone. Missing tiles come back absent.
 */
internal suspend fun tilesForShare(ctx: Context, tiles: List<MapMath.TileId>, waitMs: Long): Map<MapMath.TileId, android.graphics.Bitmap> {
    val until = System.currentTimeMillis() + waitMs
    tiles.forEach { if (TileStore.peek(it) == null) TileStore.request(ctx, it) }
    while (tiles.any { TileStore.peek(it) == null } && System.currentTimeMillis() < until) delay(150)
    return tiles.mapNotNull { t -> TileStore.peek(t)?.let { t to it.asAndroidBitmap() } }.toMap()
}
