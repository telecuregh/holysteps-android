package com.holysteps.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.holysteps.app.data.LabelFreeMap
import com.holysteps.app.data.LabelFreeStyle
import com.holysteps.app.data.MapLayerStyle
import com.holysteps.app.data.MapMath
import com.holysteps.app.data.MvtDecoder
import com.holysteps.app.data.MvtFeature
import com.holysteps.app.data.MvtLayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Draws the label-free map ([LabelFreeMap], [LabelFreeStyle]) for a walk card on the phone. Tiles come straight from
 * OpenFreeMap as vector data (only the tile number is sent: no route, no account, no key) and are kept on the phone
 * for a week. Nothing about the walk is uploaded. Text is never drawn here: the only words on the map are the
 * attribution the card adds.
 */
object WalkCardMap {
    private const val CACHE_DIR = "ofm_tiles"
    private const val CACHE_MS = 7L * 24 * 3600 * 1000
    private const val MAX_TILE_BYTES = 2_000_000
    @Volatile private var template: String? = null
    @Volatile private var templateAt = 0L

    private fun userAgent(ctx: Context): String {
        val v = runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull() ?: "1"
        return "HolySteps-Android/$v (walk share card)"
    }

    private fun get(ctx: Context, url: String, max: Int): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 5_000; c.readTimeout = 8_000
        c.setRequestProperty("User-Agent", userAgent(ctx))
        try {
            if (c.responseCode != 200) return@runCatching null
            c.inputStream.use { ins ->
                val out = java.io.ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = ins.read(buf); if (n < 0) break
                    out.write(buf, 0, n)
                    if (out.size() > max) return@runCatching null
                }
                out.toByteArray()
            }
        } finally { c.disconnect() }
    }.getOrNull()

    private fun tileTemplate(ctx: Context): String? {
        val now = System.currentTimeMillis()
        template?.let { if (now - templateAt < 24 * 3600 * 1000L) return it }
        val f = File(ctx.cacheDir, "$CACHE_DIR/tilejson.txt")
        val fresh = get(ctx, LabelFreeMap.TILEJSON_URL, 2_000_000)?.toString(Charsets.UTF_8)?.let { LabelFreeMap.tileTemplate(it) }
        if (fresh != null) {
            template = fresh; templateAt = now
            runCatching { f.parentFile?.mkdirs(); f.writeText(fresh) }
            return fresh
        }
        // Offline: the last known build still serves its tiles from the cache.
        return runCatching { f.readText().takeIf { it.startsWith("https://${LabelFreeMap.HOST}/") } }.getOrNull()
    }

    private fun cacheFile(ctx: Context, t: MapMath.TileId) = File(ctx.cacheDir, "$CACHE_DIR/${t.z}_${t.x}_${t.y}.pbf")

    private fun tile(ctx: Context, tpl: String?, t: MapMath.TileId): List<MvtLayer>? {
        val f = cacheFile(ctx, t)
        val cached = f.takeIf { it.exists() && System.currentTimeMillis() - it.lastModified() < CACHE_MS }?.let { runCatching { it.readBytes() }.getOrNull() }
        val bytes = cached ?: tpl?.let { get(ctx, LabelFreeMap.tileUrl(it, t), MAX_TILE_BYTES) }?.also { b ->
            runCatching { f.parentFile?.mkdirs(); f.writeBytes(b) }
        } ?: return null
        return MvtDecoder.decode(bytes)
    }

    /** Drops cached tiles older than a week (called before a card is made). */
    private fun prune(ctx: Context) = runCatching {
        val now = System.currentTimeMillis()
        File(ctx.cacheDir, CACHE_DIR).listFiles()?.forEach { if (it.name.endsWith(".pbf") && now - it.lastModified() > CACHE_MS) it.delete() }
    }

    /**
     * Draws the ground for [view] into [box] (already clipped by the caller). Returns true when at least one tile was
     * drawn; false leaves the plain background (offline), which still makes a good card.
     */
    suspend fun draw(ctx: Context, c: Canvas, box: RectF, view: LabelFreeMap.View, tileZoom: Int, waitMs: Long): Boolean {
        c.drawRect(box, Paint().apply { color = LabelFreeStyle.LAND })
        val ids = view.tiles(tileZoom).take(LabelFreeMap.MAX_TILES)
        val loaded: List<Pair<MapMath.TileId, List<MvtLayer>>> = withContext(Dispatchers.IO) {
            prune(ctx)
            val tpl = tileTemplate(ctx)
            val gate = Semaphore(LabelFreeMap.PARALLEL)
            withTimeoutOrNull(waitMs) {
                coroutineScope { ids.map { t -> async { gate.withPermit { tile(ctx, tpl, t)?.let { t to it } } } }.awaitAll().filterNotNull() }
            } ?: ids.mapNotNull { t -> cacheFile(ctx, t).takeIf { it.exists() }?.let { f -> runCatching { t to MvtDecoder.decode(f.readBytes()) }.getOrNull() } }
        }
        if (loaded.isEmpty()) return false
        // Layer by layer across all tiles, so a park in one tile never covers a street from the next.
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        for (layer in LabelFreeStyle.layers) {
            if (layer.kind == MapLayerStyle.Kind.BACKGROUND) continue
            val p = if (layer.kind == MapLayerStyle.Kind.FILL) fill else line
            p.color = layer.color
            if (layer.kind == MapLayerStyle.Kind.LINE) p.strokeWidth = LabelFreeStyle.widthAt(layer, view.zoom)
            for ((t, layers) in loaded) {
                val left = box.left + view.tileLeft(t); val top = box.top + view.tileTop(t)
                val size = view.tileSize(t.z)
                for (ml in layers) {
                    if (ml.name != layer.sourceLayer) continue
                    val k = (size / ml.extent).toFloat()
                    val path = Path().apply { fillType = Path.FillType.WINDING }
                    var any = false
                    for (f in ml.features) {
                        if (!LabelFreeStyle.matches(layer, ml.name, f, view.zoom)) continue
                        addFeature(path, f, left.toFloat(), top.toFloat(), k); any = true
                    }
                    if (any) c.drawPath(path, p)
                }
            }
        }
        return true
    }

    private fun addFeature(path: Path, f: MvtFeature, left: Float, top: Float, k: Float) {
        for (part in f.parts) {
            if (part.size < 4) continue
            path.moveTo(left + part[0] * k, top + part[1] * k)
            var i = 2
            while (i + 1 < part.size) { path.lineTo(left + part[i] * k, top + part[i + 1] * k); i += 2 }
            if (f.type == MvtFeature.POLYGON) path.close()
        }
    }
}
