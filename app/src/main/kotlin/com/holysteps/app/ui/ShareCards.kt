package com.holysteps.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.holysteps.app.data.AppLinks
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.components.generateQrBitmap
import com.holysteps.app.ui.premium.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The short link and QR code printed on share pictures, so anyone who sees one can get HolySteps: the smart link
 * holysteps.org/get (each phone goes to its own store, iPhone or Android) with the sharer's ref code, which the server
 * matches to the sharer for the "give 30 days, get 30 days" referral (growth.ts). No account id, name or health data.
 */
object ShareStamp {
    /** "holysteps.org/get?r=AB12CD34EF", printed on the picture (no https:// so it reads cleanly). */
    fun shortLink(): String = shortLinkFor(AppLinks.refCode())

    /** The printed link for a ref code ("" = none). Pure, for tests. */
    fun shortLinkFor(ref: String): String = "holysteps.org/get" + if (ref.isNotEmpty()) "?r=$ref" else ""

    /** Draws the QR code for [url] on a white rounded square at ([left], [top]), [size] px wide. */
    fun drawQr(c: Canvas, url: String, left: Float, top: Float, size: Float) {
        val pad = size * 0.06f
        c.drawRoundRect(RectF(left, top, left + size, top + size), size * 0.08f, size * 0.08f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        val inner = (size - 2 * pad).toInt().coerceAtLeast(64)
        val qr = generateQrBitmap(url, inner) ?: return
        c.drawBitmap(qr, left + pad, top + pad, null)
        qr.recycle()
    }
}

/**
 * Something worth sharing: a finished walk, a workout, or this week's sermon. [kind] tags the link ("walk", "workout",
 * "sermon") so installs from each kind of share can be counted. Only what the person sees on the card is shared.
 */
data class MomentShare(
    val kind: String,
    val emoji: String,
    /** Small caps line at the top ("PRAYER WALK", "WORKOUT DONE", "THIS WEEK'S SERMON"). */
    val kicker: String,
    val headline: String,
    val detail: String,
    /** An optional verse or closing line under the detail. */
    val line: String = "",
    /** The words that go with the picture in the share sheet (the link is added after them). */
    val message: String,
)

/** Draws a [MomentShare] as a 1080 px picture (tall for Stories, square for posts) with the short link and a QR code. */
object MomentShareCard {
    private const val TOP = 0xFF0B1530.toInt()
    private const val BOTTOM = 0xFF1E2F5C.toInt()
    private const val GOLD = 0xFFDEBE82.toInt()
    private const val INK = 0xFFF4ECDD.toInt()

    private fun paint(size: Float, color: Int, bold: Boolean = false, serif: Boolean = false, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = size; this.color = color; letterSpacing = spacing
    }
    private fun layout(text: String, p: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.08f).setIncludePad(false).build()

    fun render(m: MomentShare, format: CardFormat): Bitmap {
        val w = format.width; val h = format.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), TOP, BOTTOM, Shader.TileMode.CLAMP) })
        c.drawCircle(w * 0.85f, h * 0.9f, w * 0.6f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(w * 0.85f, h * 0.9f, w * 0.6f, (GOLD and 0x00FFFFFF) or (70 shl 24), GOLD and 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        val tall = format == CardFormat.STORY
        val margin = w * 0.09f
        val width = (w - 2 * margin).toInt()

        // Footer: QR code on the right; the short link and the wordmark on the left.
        val qr = if (tall) 220f else 190f
        val footTop = h - margin - qr
        ShareStamp.drawQr(c, AppLinks.shareUrl(m.kind), w - margin - qr, footTop, qr)
        val linkPaint = paint(if (tall) 30f else 27f, GOLD, bold = true)
        val linkText = if (com.holysteps.app.data.WalkShareRules.carriesRef(m.kind)) ShareStamp.shortLink() else ShareStamp.shortLinkFor("")
        val textRight = w - margin - qr - 30f
        val linkSize = linkPaint.measureText(linkText)
        if (linkSize > textRight - margin) linkPaint.textSize *= (textRight - margin) / linkSize
        c.drawText(tr("Get HolySteps free:"), margin, footTop + qr * 0.42f, paint(if (tall) 28f else 25f, (INK and 0x00FFFFFF) or (200 shl 24)))
        c.drawText(linkText, margin, footTop + qr * 0.62f, linkPaint)
        c.drawText("HOLYSTEPS", margin, footTop + qr * 0.95f, paint(if (tall) 26f else 23f, (INK and 0x00FFFFFF) or (170 shl 24), bold = true, spacing = 0.25f))

        // The middle, fitted between the top and the footer (smaller type when the words run long).
        val room = footTop - margin * 1.5f
        var s = 1f
        fun blocks(scale: Float): List<StaticLayout> = buildList {
            add(layout(tr(m.kicker).uppercase(), paint(28f * scale, GOLD, bold = true, spacing = 0.3f), width))
            add(layout(m.emoji, paint(120f * scale, INK), width))
            add(layout(tr(m.headline), paint((if (tall) 84f else 72f) * scale, INK, bold = true, serif = true), width))
            if (m.detail.isNotBlank()) add(layout(tr(m.detail), paint(38f * scale, (INK and 0x00FFFFFF) or (215 shl 24)), width))
            if (m.line.isNotBlank()) add(layout(tr(m.line), paint(34f * scale, GOLD, serif = true), width))
        }
        var parts = blocks(s)
        val gap = { scale: Float -> 48f * scale }
        while (s > 0.5f && parts.sumOf { it.height } + gap(s) * (parts.size - 1) > room) { s -= 0.05f; parts = blocks(s) }
        val used = parts.sumOf { it.height } + gap(s) * (parts.size - 1)
        var y = margin + ((room - used) / 2f).coerceAtLeast(0f)
        parts.forEach { l -> c.save(); c.translate(margin, y); l.draw(c); c.restore(); y += l.height + gap(s) }
        return bmp
    }

    /** Opens the share sheet with the picture (written by [VerseImage.writePng]), the message and the link. Main thread. */
    fun share(ctx: Context, m: MomentShare, f: java.io.File): Boolean = runCatching {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, tr(m.message) + "\n\n" + tr("Get HolySteps free:") + " " + AppLinks.shareUrl(m.kind))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, tr("Share")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

/** A "Share" text button that makes the picture for [share] (off the main thread) and opens the share sheet. */
@Composable
fun ShareMomentButton(share: () -> MomentShare, label: String = "Share", color: Color = Color.Unspecified, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    TextButton(
        enabled = !busy,
        onClick = {
            val m = share()
            busy = true
            scope.launch {
                val bmp = withContext(Dispatchers.Default) { runCatching { MomentShareCard.render(m, CardFormat.STORY) }.getOrNull() }
                val file = bmp?.let { withContext(Dispatchers.IO) { runCatching { VerseImage.writePng(ctx, it) }.getOrNull() } }
                val ok = file != null && MomentShareCard.share(ctx, m, file)
                if (!ok) {
                    // No picture: share the words and the link on their own.
                    runCatching {
                        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_TEXT, tr(m.message) + "\n\n" + tr("Get HolySteps free:") + " " + AppLinks.shareUrl(m.kind))
                        ctx.startActivity(Intent.createChooser(send, tr("Share")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
                busy = false
            }
        },
        modifier = modifier.defaultMinSize(minHeight = 44.dp)
    ) { Text("↗ " + tr(label), color = if (color == Color.Unspecified) com.holysteps.app.ui.theme.GoldText else color, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}
