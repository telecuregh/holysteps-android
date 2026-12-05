package com.holysteps.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.random.Random

/** One verse to turn into an image. [attribution] is the credit an openly licensed translation requires. */
data class VerseCard(val text: String, val reference: String, val translation: String, val attribution: String = "")

enum class CardFormat(val label: String, val width: Int, val height: Int) {
    SQUARE("Square · posts", 1080, 1080), STORY("Tall · stories and Status", 1080, 1920)
}

/** Backgrounds drawn in code (no photos, so nothing to license and nothing to download). */
enum class CardTheme(val label: String, val top: Int, val bottom: Int, val glow: Int, val stars: Boolean = false) {
    DAWN("Dawn", 0xFF2A1458.toInt(), 0xFFE8823A.toInt(), 0x66FFD08A),
    NIGHT("Night", 0xFF070B1E.toInt(), 0xFF1E1B4B.toInt(), 0x334F46E5, stars = true),
    SEA("Sea", 0xFF06263A.toInt(), 0xFF0E7490.toInt(), 0x4422D3EE),
    MEADOW("Meadow", 0xFF0B2A1C.toInt(), 0xFF3F7A3A.toInt(), 0x44BEF264),
    ROSE("Rose", 0xFF3B0B2E.toInt(), 0xFFBE4B7A.toInt(), 0x55FBCFE8),
    PLAIN("Plain", 0xFF111018.toInt(), 0xFF111018.toInt(), 0x00000000);
}

object VerseImage {

    /** Draws the card. Text is fitted to the space: long verses get smaller type, never cut off. */
    fun render(card: VerseCard, theme: CardTheme, format: CardFormat): Bitmap {
        val w = format.width; val h = format.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), theme.top, theme.bottom, Shader.TileMode.CLAMP)
        })
        if (theme.glow != 0) c.drawCircle(w * 0.5f, h * 0.38f, w * 0.75f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.5f, h * 0.38f, w * 0.75f, theme.glow, 0x00000000, Shader.TileMode.CLAMP)
        })
        if (theme.stars) {
            val r = Random(card.reference.hashCode())
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            repeat(140) {
                p.color = android.graphics.Color.argb(40 + r.nextInt(150), 255, 255, 255)
                c.drawCircle(r.nextFloat() * w, r.nextFloat() * h * 0.9f, 0.8f + r.nextFloat() * 2.2f, p)
            }
        }

        val margin = w * 0.11f
        val boxW = (w - 2 * margin).toInt()
        val footer = h * 0.18f   // room for the credit, the wordmark and the short link
        val boxH = h - footer - margin * 1.4f
        val quote = "“${card.text.trim()}”"
        val serif = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF8F4EE.toInt(); typeface = serif }
        var size = if (format == CardFormat.STORY) 76f else 68f
        var layout: StaticLayout
        while (true) {
            textPaint.textSize = size
            layout = staticLayout(quote, textPaint, boxW, 1.18f)
            if (layout.height <= boxH || size <= 30f) break
            size -= 2f
        }
        val refPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFCD34D.toInt(); textSize = size.coerceIn(34f, 46f); typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); letterSpacing = 0.04f
        }
        val refText = if (card.translation.isBlank()) card.reference else "${card.reference}  ·  ${card.translation}"
        val refLayout = staticLayout(refText, refPaint, boxW, 1.1f)
        val gap = size * 0.9f
        val blockH = layout.height + gap + refLayout.height
        var y = ((h - footer) - blockH) / 2f + margin * 0.3f
        if (y < margin) y = margin
        c.save(); c.translate(margin, y); layout.draw(c); c.restore()
        c.save(); c.translate(margin, y + layout.height + gap); refLayout.draw(c); c.restore()

        // Footer: the required credit for openly licensed translations, then the app's mark.
        val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xB3FFFFFF.toInt(); textSize = 26f; typeface = Typeface.SANS_SERIF }
        var fy = h - margin * 0.9f
        val mark = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xE6FFFFFF.toInt(); textSize = 32f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); letterSpacing = 0.12f
        }
        val markText = "HOLYSTEPS"
        // The short link under the wordmark, so anyone who sees the picture can get the app (holysteps.org/get).
        val link = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xCCFFFFFF.toInt(); textSize = 24f; typeface = Typeface.SANS_SERIF }
        val linkText = ShareStamp.shortLink()
        c.drawText(linkText, (w - link.measureText(linkText)) / 2f, fy, link)
        fy -= 40f
        c.drawText(markText, (w - mark.measureText(markText)) / 2f, fy, mark)
        if (card.attribution.isNotBlank()) {
            val credit = staticLayout(card.attribution, small, boxW, 1.1f, Layout.Alignment.ALIGN_CENTER)
            fy -= 44f + credit.height
            c.save(); c.translate(margin, fy); credit.draw(c); c.restore()
        }
        return bmp
    }

    private fun staticLayout(text: String, paint: TextPaint, width: Int, spacing: Float, align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setAlignment(align).setLineSpacing(0f, spacing).setIncludePad(false).build()

    private fun shareDir(ctx: Context) = File(ctx.cacheDir, "share").apply { mkdirs() }

    /** Writes the card to the share folder (old ones are cleared) and returns the file. */
    fun writePng(ctx: Context, bmp: Bitmap): File {
        val dir = shareDir(ctx)
        val now = System.currentTimeMillis()
        dir.listFiles()?.filter { now - it.lastModified() > 60 * 60_000L }?.forEach { it.delete() }
        val f = File(dir, "verse_$now.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return f
    }

    /** Opens the share sheet for a card already written by [writePng]. Call on the main thread. */
    fun shareFile(ctx: Context, card: VerseCard, f: File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(if (card.translation.isBlank()) card.reference else "${card.reference} (${card.translation})") + "\n\n" + com.holysteps.app.i18n.tr("Shared from HolySteps. Get the app:") + " " + com.holysteps.app.data.AppLinks.shareUrl("verse_image"))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, com.holysteps.app.i18n.tr("Share verse")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess

    /** Saves to Pictures/HolySteps (Android 10+, no permission needed). */
    val canSave: Boolean get() = Build.VERSION.SDK_INT >= 29

    fun saveToPhotos(ctx: Context, bmp: Bitmap, card: VerseCard): Boolean {
        if (!canSave) return false
        return runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "HolySteps ${card.reference.replace(Regex("[^A-Za-z0-9 :]"), "")} ${System.currentTimeMillis()}.png".replace(":", "-"))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/HolySteps")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            resolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: run { resolver.delete(uri, null, null); return false }
            values.clear(); values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        }.getOrDefault(false)
    }
}

/** Pick a background and shape, see it, then share it or save it to Photos. */
@Composable
fun VerseImageDialog(card: VerseCard, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var theme by remember { mutableStateOf(CardTheme.DAWN) }
    var format by remember { mutableStateOf(CardFormat.SQUARE) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(theme, format, card) {
        bmp = null
        bmp = withContext(Dispatchers.Default) { VerseImage.render(card, theme, format) }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Verse image", color = TextPrimary) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().heightIn(max = 340.dp).aspectRatio(format.width / format.height.toFloat(), matchHeightConstraintsFirst = true)
                    .align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)), contentAlignment = Alignment.Center) {
                    val b = bmp
                    if (b == null) CircularProgressIndicator(color = PurpleLight)
                    else Image(b.asImageBitmap(), contentDescription = com.holysteps.app.i18n.tr("Preview: ${card.reference} on a ${theme.label.lowercase()} background"), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardTheme.values().forEach { t ->
                        val on = t == theme
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(Color(t.bottom))
                            .border(if (on) 2.dp else 0.dp, Color.White, RoundedCornerShape(12.dp))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { theme = t }
                            .padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(t.label, color = Color.White, fontSize = 12.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardFormat.values().forEach { f ->
                        val on = f == format
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { format = f }
                            .padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(f.label, color = if (on) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
                status?.let { Text(it, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val b = bmp ?: return@TextButton
                scope.launch {
                    val f = withContext(Dispatchers.IO) { runCatching { VerseImage.writePng(context, b) }.getOrNull() }
                    val ok = f != null && VerseImage.shareFile(context, card, f)
                    status = if (ok) null else "Couldn't open sharing on this phone."
                }
            }, enabled = bmp != null) { Text("Share", color = PurpleText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (VerseImage.canSave) TextButton(onClick = {
                    val b = bmp ?: return@TextButton
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { VerseImage.saveToPhotos(context, b, card) }
                        status = if (ok) "Saved to Photos (Pictures › HolySteps)." else "Couldn't save the image."
                    }
                }, enabled = bmp != null) { Text("Save", color = PurpleText) }
                TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) }
            }
        }
    )
}
