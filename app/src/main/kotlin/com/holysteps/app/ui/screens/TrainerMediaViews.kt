package com.holysteps.app.ui.screens

import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clipToBounds
import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import android.view.Surface
import android.view.TextureView
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.holysteps.app.data.ClipHealth
import com.holysteps.app.data.TrainerClip
import com.holysteps.app.data.safeMediaUrl
import com.holysteps.app.ui.theme.BgSurface
import com.holysteps.app.ui.theme.TextMuted
import com.holysteps.app.ui.theme.TextPrimary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

// ═════════════════════════════════════════════════════════════════════════════
// Showing the trainer: the picture (downloaded once, kept on the phone) and the video player.
// ═════════════════════════════════════════════════════════════════════════════

private object TrainerImages {
    private const val MAX_BYTES = 6 * 1024 * 1024
    private const val MAX_SIDE = 1280
    private const val DISK_BUDGET = 40L * 1024 * 1024
    private const val REFRESH_MS = 24 * 60 * 60 * 1000L
    private const val RETRY_STALE_MS = 30 * 60 * 1000L

    private val memory = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    private fun dir(ctx: Context) = File(ctx.cacheDir, "trainer-img").apply { mkdirs() }
    private fun name(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(40)

    suspend fun load(ctx: Context, rawUrl: String): Bitmap? = withContext(Dispatchers.IO) {
        val url = safeMediaUrl(rawUrl, video = false)
        if (url.isEmpty()) return@withContext null
        memory.get(url)?.let { return@withContext it }
        val f = File(dir(ctx), name(url))
        runCatching {
            val stale = f.exists() && System.currentTimeMillis() - f.lastModified() > REFRESH_MS
            if (!f.exists() || f.length() == 0L || stale) {
                // A picture can be replaced on the server (a new trainer photo); refresh daily, keep the old one if offline.
                val bytes = runCatching { download(url) }.getOrNull()
                if (bytes != null) { writeWhole(f, bytes); trim(ctx) }
                else if (!f.exists() || f.length() == 0L) return@runCatching null
                else f.setLastModified(System.currentTimeMillis() - REFRESH_MS + RETRY_STALE_MS)
            }
            decode(f)
        }.getOrNull()?.also { memory.put(url, it) }
    }

    private fun download(url: String): ByteArray? {
        val c = URL(url).openConnection() as HttpURLConnection
        return try {
            c.connectTimeout = 8_000; c.readTimeout = 15_000
            com.holysteps.app.data.addHolyStepsSignIn(c)
            if (c.responseCode != 200) return null
            if (c.contentLength > MAX_BYTES) return null
            c.inputStream.use { it.readBytes() }.takeIf { it.size in 1..MAX_BYTES }
        } finally { c.disconnect() }
    }

    private fun decode(f: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(f.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) { f.delete(); return null }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_SIDE) sample *= 2
        val bmp = BitmapFactory.decodeFile(f.path, BitmapFactory.Options().apply { inSampleSize = sample })
        if (bmp == null) f.delete()
        return bmp
    }

    /** Writes through a private temporary file, so a picture another screen is reading is never half-written. */
    private fun writeWhole(f: File, bytes: ByteArray) {
        val tmp = File(f.path + "." + System.nanoTime() + ".part")
        try {
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(f)) f.writeBytes(bytes)
        } finally { tmp.delete() }
    }

    /** Keeps the picture cache under its budget by removing the oldest files first. */
    private fun trim(ctx: Context) {
        val files = dir(ctx).listFiles()?.filterNot { it.name.endsWith(".part") }?.sortedBy { it.lastModified() } ?: return
        var total = files.sumOf { it.length() }
        for (f in files) { if (total <= DISK_BUDGET) break; total -= f.length(); f.delete() }
    }
}

/** A downloaded picture, or nothing while it loads or if it cannot be had. */
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")   // it does assign value; the check misreads the delegate form
@Composable
fun RemoteImage(url: String?, modifier: Modifier = Modifier, contentDescription: String? = null, contentScale: ContentScale = ContentScale.Crop) {
    val ctx = LocalContext.current
    if (url == null) {
        Box(modifier.background(BgSurface), contentAlignment = Alignment.Center) { Text("🏋") }
        return
    }
    val bmp by androidx.compose.runtime.key(url) { produceState<ImageBitmap?>(null, url) { value = TrainerImages.load(ctx, url)?.asImageBitmap() } }
    val b = bmp
    if (b != null) Image(b, contentDescription, modifier, contentScale = contentScale)
    else Box(modifier.background(BgSurface))
}

/** The trainer's picture with a play button when there is a video. Shown only when the workout has real footage. */
@Composable
fun TrainerCard(clip: TrainerClip, modifier: Modifier = Modifier) {
    var playing by remember { mutableStateOf(false) }
    Column(modifier) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(14.dp))
                .then(if (clip.hasVideo) Modifier.clickable { playing = true } else Modifier)
        ) {
            if (clip.hasPhoto) RemoteImage(clip.photoUrl, Modifier.fillMaxSize(), "Trainer ${clip.trainer}".trim())
            else Box(Modifier.fillMaxSize().background(Color(0xFF1F1147)))
            if (clip.hasVideo) {
                Box(
                    Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Default.PlayArrow, "Watch the trainer", tint = Color.White, modifier = Modifier.size(34.dp)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val who = clip.trainer.ifEmpty { "Your trainer" }
                Text(
                    if (clip.hasVideo) "Watch $who demonstrate this" else "With $who",
                    color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                )
                if (clip.credit.isNotEmpty()) Text(clip.credit, color = TextMuted, fontSize = 11.sp)
                // The trainers are AI-generated; say so wherever one is shown (no "real trainer" claims).
                Text("AI-generated trainer", color = TextMuted, fontSize = 11.sp)
            }
        }
    }
    if (playing) TrainerVideoDialog(clip) { playing = false }
}

/** Full-screen player for the trainer's clip (MP4, WebM or an HLS stream). Falls back to the browser if the phone cannot play it. */
@Composable
fun TrainerVideoDialog(clip: TrainerClip, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val url = remember(clip.videoUrl) { safeMediaUrl(clip.videoUrl, video = true) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(url.isEmpty()) }
    var view by remember { mutableStateOf<VideoView?>(null) }
    var attempt by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    DisposableEffect(Unit) { onDispose { runCatching { view?.stopPlayback() } } }
    // A stream that never starts, or stops for half a minute while it fills up, is treated as failed: better the
    // "could not be played" page with a way to try again than a spinner (or a frozen picture) that goes on forever.
    LaunchedEffect(loading, failed, attempt) {
        if (loading && !failed) { delay(30_000); if (loading) failed = true }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (!failed) {
                key(attempt) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { c ->
                            VideoView(c).apply {
                                keepScreenOn = true
                                setMediaController(MediaController(c).also { it.setAnchorView(this) })
                                setOnPreparedListener { loading = false; it.start() }
                                // While the stream stops to fill its buffer the picture holds still; say so with the spinner.
                                setOnInfoListener { _, what, _ ->
                                    when (what) {
                                        MediaPlayer.MEDIA_INFO_BUFFERING_START -> loading = true
                                        MediaPlayer.MEDIA_INFO_BUFFERING_END, MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START -> loading = false
                                    }
                                    false
                                }
                                setOnErrorListener { _, _, _ -> failed = true; true }
                                setVideoURI(Uri.parse(url))
                                view = this
                            }
                        }
                    )
                }
                if (loading) CircularProgressIndicator(Modifier.align(Alignment.Center).size(36.dp), color = Color.White, strokeWidth = 3.dp)
            } else {
                Column(Modifier.align(Alignment.Center).padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("This video could not be played here.", color = Color.White, fontSize = 15.sp)
                    Text("Check your connection, or open it in your browser.", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    if (url.isNotEmpty()) TextButton(onClick = { loading = true; failed = false; attempt++ }) { Text("Try again", color = Color(0xFFC4B5FD)) }
                    if (url.isNotEmpty()) TextButton(onClick = {
                        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text("Open in browser", color = Color(0xFFC4B5FD)) }
                }
            }
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    if (clip.title.isNotEmpty()) Text(clip.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    if (clip.trainer.isNotEmpty()) Text(clip.trainer, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp)
                }
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.5f)).clickable(onClick = onDismiss).semantics { contentDescription = com.holysteps.app.i18n.tr("Close") },
                    contentAlignment = Alignment.Center
                ) { Text("✕", color = Color.White, fontSize = 18.sp) }
            }
        }
    }
}

/** The trainer's photo when there is one for this move, otherwise [fallback] (the drawn figure). */
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
fun TrainerPhotoOr(url: String?, modifier: Modifier = Modifier, contentDescription: String? = null, fallback: @Composable () -> Unit) {
    val ctx = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null, url) { value = url?.let { TrainerImages.load(ctx, it)?.asImageBitmap() } }
    val b = bmp
    if (b != null) Image(b, contentDescription, modifier, contentScale = ContentScale.Fit) else fallback()
}

/** Short looping clips of the trainer doing each move ("<move>.mp4" next to "<move>.jpg"), kept on the phone once downloaded. */
private object TrainerLoops {
    private const val MAX_BYTES = 12 * 1024 * 1024
    private const val DISK_BUDGET = 150L * 1024 * 1024
    private const val RETRY_MS = 2 * 60 * 1000L
    private val missing = java.util.concurrent.ConcurrentHashMap<String, Long>()
    // One download per clip at a time. The workout screen and the prefetch can both ask for the same move at once, and
    // two writers on one file leave a clip that is partly zeros: it starts, then freezes or garbles where the gaps are.
    private val gates = java.util.concurrent.ConcurrentHashMap<String, Mutex>()

    private fun dir(ctx: Context) = File(ctx.cacheDir, "trainer-loop").apply { mkdirs() }
    private fun name(url: String) = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }.take(40) + ".mp4"

    fun cached(ctx: Context, url: String): File? = File(dir(ctx), name(url)).takeIf { it.isFile && it.length() in 10_001L..MAX_BYTES.toLong() }

    /** The clip on the phone, downloading it first if needed; null when the server has none for this move (asked again later). */
    suspend fun load(ctx: Context, rawUrl: String, retry: Boolean = false): File? = withContext(Dispatchers.IO) {
        val url = safeMediaUrl(rawUrl, video = true)
        if (url.isEmpty()) return@withContext null
        cached(ctx, url)?.let { it.setLastModified(System.currentTimeMillis()); return@withContext it }
        if (retry) missing.remove(url)
        missing[url]?.let { if (System.currentTimeMillis() - it < RETRY_MS) return@withContext null }
        gates.getOrPut(url) { Mutex() }.withLock {
            // Someone else may have finished this very clip while we waited our turn.
            cached(ctx, url)?.let { it.setLastModified(System.currentTimeMillis()); return@withLock it }
            val f = File(dir(ctx), name(url))
            val tmp = File(f.path + "." + System.nanoTime() + ".part")
            val ok = runCatching {
                val c = URL(url).openConnection() as HttpURLConnection
                try {
                    c.connectTimeout = 8_000; c.readTimeout = 20_000
                    com.holysteps.app.data.addHolyStepsSignIn(c)
                    val expected = c.contentLengthLong
                    if (c.responseCode != 200 || expected > MAX_BYTES) return@runCatching false
                    var n = 0L
                    c.inputStream.use { inp -> tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) { val r = inp.read(buf); if (r < 0) break; n += r; if (n > MAX_BYTES) return@runCatching false; out.write(buf, 0, r) }
                    } }
                    // Only a whole MP4 is kept: the size the server announced, and an MP4 header (not a captive-portal page).
                    val head = ByteArray(12).also { h -> tmp.inputStream().use { it.read(h) } }
                    n > 10_000 && ClipHealth.completeDownload(n, expected) && ClipHealth.looksLikeMp4(head) && tmp.renameTo(f)
                } finally { c.disconnect() }
            }.getOrDefault(false)
            if (!ok) { tmp.delete(); missing[url] = System.currentTimeMillis(); return@withLock null }
            val files = dir(ctx).listFiles()?.filterNot { it.name.endsWith(".part") }?.sortedBy { it.lastModified() } ?: emptyList()
            var total = files.sumOf { it.length() }
            for (old in files) { if (total <= DISK_BUDGET) break; if (old != f) { total -= old.length(); old.delete() } }
            f
        }
    }
}

/**
 * The trainer, moving. Plays the trainer's looping clip for this move (silent, paused with the workout) when the
 * server has one; until then the drawn figure keeps moving with the real trainer's photo in the corner as a form guide.
 * [photoUrl] null (no photo for this move, or a rest) shows just the moving figure.
 */
@android.annotation.SuppressLint("ProduceStateDoesNotAssignValue")
@Composable
fun TrainerMotion(photoUrl: String?, animate: Boolean, modifier: Modifier = Modifier, contentDescription: String? = null, showFigure: Boolean, figure: @Composable (Modifier) -> Unit) {
    val ctx = LocalContext.current
    if (photoUrl == null) {
        if (showFigure) { figure(modifier); return }
        Box(modifier.background(BgSurface), contentAlignment = Alignment.Center) {
            Text(contentDescription ?: "🏋", color = TextPrimary, textAlign = TextAlign.Center)
        }
        return
    }
    val loopUrl = com.holysteps.app.data.Programs.loop(photoUrl)
    val cachedNow = remember(loopUrl) { loopUrl?.let { u -> safeMediaUrl(u, video = true).takeIf { it.isNotEmpty() }?.let { TrainerLoops.cached(ctx, it) } } }
    // null = still looking, false = the server has no clip for this move, true = playable file in [file]
    var file by remember(loopUrl) { mutableStateOf(cachedNow) }
    var looked by remember(loopUrl) { mutableStateOf(cachedNow != null || loopUrl == null) }
    var retry by remember(loopUrl) { mutableStateOf(0) }
    androidx.compose.runtime.LaunchedEffect(loopUrl, retry) {
        if (loopUrl != null && (cachedNow == null || retry > 0)) {
            file = TrainerLoops.load(ctx, loopUrl, retry > 0)
            if (file == null && retry == 0) {
                delay(1500)
                file = TrainerLoops.load(ctx, loopUrl, true)
            }
            looked = true
        }
    }
    val photo by androidx.compose.runtime.key(photoUrl, retry) {
        produceState<ImageBitmap?>(null, photoUrl) { value = TrainerImages.load(ctx, photoUrl)?.asImageBitmap() }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val f = file
        if (f != null) {
            var failed by remember(f, retry) { mutableStateOf(false) }
            if (!failed) {
                // The clip's own picture sits under it until its first frame is drawn, so there is never an empty frame.
                LoopingClip(f, animate, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)), contentDescription, photo) { broken ->
                    failed = true
                    if (broken) f.delete()      // only a damaged file is thrown away (and fetched again); a stuck player is not the file's fault
                }
                return@Box
            }
        }
        val p = photo
        if (!looked) {
            // The clip is still being fetched: hold on the trainer's own picture (or nothing for a moment), never the drawn
            // figure, which would flash up and then be replaced by the real trainer.
            if (p != null) Image(p, contentDescription, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            else androidx.compose.material3.CircularProgressIndicator()
            return@Box
        }
        // No clip to play: show the real trainer's picture for this move. The drawn figure is never shown for a move;
        // with nothing loaded at all (offline before anything was saved) a plain card names the move instead.
        if (p != null) {
            Image(p, contentDescription, Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
            if (loopUrl != null) {
                androidx.compose.material3.Button(
                    onClick = { file = null; looked = false; retry++ },
                    modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp)
                ) { Text("Retry video") }
            }
        } else if (loopUrl != null) {
            Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(contentDescription ?: "Your trainer", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
                Text("Couldn’t load the training video.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
                TextButton(onClick = { file = null; looked = false; retry++ }) { Text("Try again") }
            }
        } else if (showFigure) {
            figure(Modifier.fillMaxSize())
        } else {
            Text(contentDescription ?: "🏋", color = TextPrimary, textAlign = TextAlign.Center)
        }
    }
}

/** Starts downloading the clips for the moves coming up, so each plays the moment its turn comes. */
suspend fun prefetchTrainerLoops(ctx: Context, photoUrls: List<String>) {
    for (u in photoUrls.distinct()) com.holysteps.app.data.Programs.loop(u)?.let { runCatching { TrainerLoops.load(ctx, it) } }
}

/**
 * A silent looping clip drawn on a TextureView. Unlike VideoView (a SurfaceView, which sits behind the window and is
 * hidden by any background the screen paints), a TextureView draws inside the Compose layout, so it shows on the
 * workout card and honours its rounded corners.
 *
 * Each clip gets its own view and its own player. A TextureView that already has a surface never asks for another, so a
 * new move's player swapped in underneath it was never shown and the picture stayed frozen on the last frame of the move
 * before. Keying on the file makes every move start clean.
 */
@Composable
private fun LoopingClip(file: File, animate: Boolean, modifier: Modifier, contentDescription: String?, poster: ImageBitmap?, onGiveUp: (broken: Boolean) -> Unit) {
    key(file.absolutePath) { ClipSurface(file, animate, modifier, contentDescription, poster, onGiveUp) }
}

@Composable
private fun ClipSurface(file: File, animate: Boolean, modifier: Modifier, contentDescription: String?, poster: ImageBitmap?, onGiveUp: (broken: Boolean) -> Unit) {
    var aspect by remember { mutableFloatStateOf(16f / 9f) }
    var shown by remember { mutableStateOf(false) }
    val giveUp by rememberUpdatedState(onGiveUp)
    val clip = remember { ClipPlayer(file.path, onSize = { w, h -> aspect = w.toFloat() / h }, onFirstFrame = { shown = true }, onGiveUp = { giveUp(it) }) }
    SideEffect { clip.play(animate) }
    // Nothing runs while the app is off screen; it picks up again when the app comes back.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, clip) {
        val watch = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_START -> clip.foreground(true)
                Lifecycle.Event.ON_STOP -> clip.foreground(false)
                else -> Unit
            }
        }
        lifecycle.addObserver(watch)
        clip.foreground(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        onDispose { lifecycle.removeObserver(watch) }
    }
    // The watchdog: a clip that should be moving but has stopped drawing frames is nudged, then rebuilt, and only then given up on.
    LaunchedEffect(clip) { while (true) { delay(ClipHealth.CHECK_MS); clip.inspect() } }
    // The clip covers its whole frame, like a photo set to crop: it is scaled up until no background shows, and the
    // edges that overflow are trimmed by the frame's clip. The trainer stays centered.
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.clipToBounds(), contentAlignment = Alignment.Center) {
        val boxW = maxWidth
        val boxH = maxHeight
        val cover = if (boxH.value <= 0f || boxW.value <= 0f) Modifier.fillMaxWidth().aspectRatio(aspect)
            else if (aspect > boxW.value / boxH.value) Modifier.requiredSize(boxH * aspect, boxH)
            else Modifier.requiredSize(boxW, boxW / aspect)
        if (!shown && poster != null) Image(poster, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        AndroidView(
            modifier = cover,
            factory = { c ->
                TextureView(c).apply {
                    isOpaque = false
                    contentDescription?.let { this.contentDescription = it }
                    surfaceTextureListener = clip.surfaceListener
                }
            }
        )
    }
}

/**
 * One clip on one TextureView: owns the MediaPlayer and keeps it healthy. It all runs on the main thread.
 *
 *  - The player is made when the view first has a surface, and follows the surface if it is lost and comes back (the app
 *    goes away and returns) rather than starting over or failing on a dead surface.
 *  - [play] follows the workout (paused, resting) and [foreground] follows the app, so nothing runs while the screen is off.
 *  - Every frame drawn is counted. If none arrives while the clip should be playing, [inspect] nudges the player, then
 *    rebuilds it, and only then gives up (the screen falls back to the photo) instead of leaving a frozen frame.
 *  - It is released the moment it leaves the screen, so players never pile up.
 */
private class ClipPlayer(
    private val path: String,
    private val onSize: (Int, Int) -> Unit,
    private val onFirstFrame: () -> Unit,
    private val onGiveUp: (broken: Boolean) -> Unit
) : RememberObserver {
    private var mp: MediaPlayer? = null
    private var surface: Surface? = null
    private var prepared = false
    private var wantPlay = false
    private var foreground = true
    private var closed = false
    private var rendered = false
    private var rebuilds = 0
    private var strikes = 0
    private var builtAt = 0L
    private var lastFrameAt = SystemClock.uptimeMillis()

    val surfaceListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) = attach(st)
        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean { detach(); return true }
        override fun onSurfaceTextureUpdated(st: SurfaceTexture) = frame()
    }

    fun play(want: Boolean) { if (wantPlay != want) { wantPlay = want; restartClock(); settle() } }
    fun foreground(on: Boolean) { if (foreground != on) { foreground = on; restartClock(); settle() } }

    /** Looks at the clip once a second: still prepared in time, still drawing frames? If not, the escalating fix. */
    fun inspect() {
        if (closed) return
        val now = SystemClock.uptimeMillis()
        val p = mp
        // A decoder that hangs while preparing gives no error, only silence.
        if (p != null && !prepared && surface != null && now - builtAt > ClipHealth.PREPARE_MS) { builtAt = now; rebuild(); return }
        val should = p != null && prepared && surface != null && wantPlay && foreground
        // It stopped on its own: start it again.
        if (should && p != null && runCatching { !p.isPlaying }.getOrDefault(true)) settle()
        when (ClipHealth.verdict(should, now, lastFrameAt, strikes)) {
            ClipHealth.Verdict.OK -> Unit
            ClipHealth.Verdict.NUDGE -> { strikes++; lastFrameAt = now; runCatching { p?.seekTo(0); p?.start() } }
            ClipHealth.Verdict.REBUILD -> { strikes++; lastFrameAt = now; rebuild() }
            ClipHealth.Verdict.GIVE_UP -> giveUp(false)
        }
    }

    private fun restartClock() { lastFrameAt = SystemClock.uptimeMillis(); strikes = 0 }

    private fun frame() {
        lastFrameAt = SystemClock.uptimeMillis()
        strikes = 0
        if (!rendered) { rendered = true; onFirstFrame() }
    }

    private fun attach(st: SurfaceTexture) {
        if (closed) return
        runCatching { surface?.release() }
        val s = Surface(st)
        surface = s
        val p = mp
        if (p == null) { build(); return }
        // The player already exists (the surface was lost and has come back): hand it the new one and carry on.
        if (runCatching { p.setSurface(s) }.isFailure) { rebuild(); return }
        restartClock()
        settle()
    }

    private fun detach() {
        // The view's surface is going away: stop drawing into it first, or the decoder is left writing to a dead surface.
        runCatching { mp?.let { if (prepared && it.isPlaying) it.pause() } }
        runCatching { mp?.setSurface(null) }
        runCatching { surface?.release() }
        surface = null
    }

    private fun build() {
        val s = surface ?: return
        dropPlayer()
        builtAt = SystemClock.uptimeMillis()
        val p = MediaPlayer()
        mp = p
        try {
            p.setDataSource(path)
            p.setSurface(s)
            p.isLooping = true
            p.setVolume(0f, 0f)
            p.setOnVideoSizeChangedListener { _, w, h -> if (p === mp && w > 0 && h > 0) onSize(w, h) }
            p.setOnPreparedListener { if (p === mp) { prepared = true; restartClock(); settle() } }
            p.setOnErrorListener { _, what, extra -> if (p === mp) failed(what, extra); true }
            p.prepareAsync()
        } catch (e: Exception) {
            failed(ClipHealth.ERROR_UNKNOWN, ClipHealth.ERROR_IO)
        }
    }

    /** Makes the player do what the workout and the app ask: play, or hold (showing the first frame if nothing was shown yet). */
    private fun settle() {
        val p = mp ?: return
        if (closed || !prepared || surface == null) return
        runCatching {
            if (wantPlay && foreground) { if (!p.isPlaying) p.start() }
            else if (p.isPlaying) p.pause()
            else if (!rendered) p.seekTo(0)
        }.onFailure { failed(ClipHealth.ERROR_UNKNOWN, 0) }
    }

    private fun failed(what: Int, extra: Int) {
        if (closed) return
        when (ClipHealth.onError(what, extra, rebuilds, rendered)) {
            ClipHealth.OnError.REBUILD -> rebuild()
            ClipHealth.OnError.GIVE_UP -> giveUp(false)
            ClipHealth.OnError.GIVE_UP_BROKEN -> giveUp(true)
        }
    }

    private fun rebuild() {
        if (closed) return
        if (rebuilds >= ClipHealth.MAX_REBUILDS) { giveUp(false); return }
        rebuilds++
        build()
    }

    private fun giveUp(broken: Boolean) {
        if (closed) return
        release()
        onGiveUp(broken)
    }

    private fun dropPlayer() {
        val p = mp ?: return
        mp = null
        prepared = false
        runCatching { p.setOnErrorListener(null); p.setOnPreparedListener(null); p.setOnVideoSizeChangedListener(null) }
        runCatching { p.release() }
    }

    fun release() {
        if (closed) return
        closed = true
        dropPlayer()
        runCatching { surface?.release() }
        surface = null
    }

    override fun onRemembered() {}
    override fun onForgotten() = release()
    override fun onAbandoned() = release()
}
