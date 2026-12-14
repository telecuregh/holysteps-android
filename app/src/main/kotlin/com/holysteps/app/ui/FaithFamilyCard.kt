package com.holysteps.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.holysteps.app.data.FaithFamily
import com.holysteps.app.i18n.tr

/**
 * The "My faith family" share picture (TREE-CONTRACT §3.9): 1080 × 1350, drawn on the phone in the app's adult look
 * (same palette and pipeline as [MomentShareCard]). It carries **counts only**: a simple tree silhouette (you, up to 12
 * dots for the people you brought, a cluster for "further"), the line, and the wordmark. No names, labels, group names,
 * photos, dates or QR code.
 */
object FaithFamilyCard {
    const val WIDTH = 1080
    const val HEIGHT = 1350
    private const val TOP = 0xFF0B1530.toInt()
    private const val BOTTOM = 0xFF1E2F5C.toInt()
    private const val GOLD = 0xFFDEBE82.toInt()
    private const val INK = 0xFFF4ECDD.toInt()

    private fun alpha(c: Int, a: Int) = (c and 0x00FFFFFF) or (a shl 24)
    private fun paint(size: Float, color: Int, bold: Boolean = false, serif: Boolean = false, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
        textSize = size; this.color = color; letterSpacing = spacing
    }
    private fun layout(text: String, p: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.1f).setIncludePad(false).build()

    fun render(direct: Int, further: Int): Bitmap {
        val w = WIDTH; val h = HEIGHT
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), TOP, BOTTOM, Shader.TileMode.CLAMP) })
        val margin = w * 0.09f
        val width = (w - 2 * margin).toInt()

        // Title.
        val title = layout(tr("My faith family").uppercase(), paint(34f, GOLD, bold = true, spacing = 0.28f), width)
        c.save(); c.translate(margin, margin); title.draw(c); c.restore()

        // The tree silhouette: you at the top, the people you brought below, and a cluster for those they brought.
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(INK, 110); style = Paint.Style.STROKE; strokeWidth = 5f }
        val youX = w / 2f; val youY = 330f; val youR = 54f
        val shown = direct.coerceIn(0, 12)
        val rowY = 610f
        val xs = (0 until shown).map { i -> if (shown == 1) youX else margin + 40f + i * ((w - 2 * margin - 80f) / (shown - 1)) }
        for (x in xs) {
            val p = Path().apply { moveTo(youX, youY + youR); cubicTo(youX, (youY + rowY) / 2f, x, (youY + rowY) / 2f, x, rowY - 26f) }
            c.drawPath(p, line)
        }
        if (further > 0 && shown > 0) {
            val clusterY = 760f
            val p = Path().apply { moveTo(youX, rowY + 26f); cubicTo(youX, rowY + 70f, youX, clusterY - 70f, youX, clusterY - 40f) }
            c.drawPath(p, line)
            val dots = further.coerceAtMost(18)
            val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(INK, 170) }
            for (i in 0 until dots) {
                val ring = i / 6; val k = i % 6
                val ang = Math.toRadians((k * 60.0) + ring * 30.0)
                val r = 22f + ring * 26f
                c.drawCircle(youX + (r * Math.cos(ang)).toFloat(), clusterY + (r * Math.sin(ang)).toFloat(), 9f, dot)
            }
        }
        c.drawCircle(youX, youY, youR, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = GOLD })
        val childFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(INK, 225) }
        for (x in xs) c.drawCircle(x, rowY, 24f, childFill)

        // The line (counts only) and the footer.
        val headline = layout(FaithFamily.cardLine(direct, further, ::tr), paint(60f, INK, bold = true, serif = true), width)
        val footer = layout(tr("Walking in faith together"), paint(36f, GOLD, serif = true), width)
        var y = 900f
        c.save(); c.translate(margin, y); headline.draw(c); c.restore(); y += headline.height + 36f
        c.save(); c.translate(margin, y); footer.draw(c); c.restore()
        val mark = paint(34f, alpha(INK, 190), bold = true, spacing = 0.3f).apply { textAlign = Paint.Align.CENTER }
        c.drawText("HOLYSTEPS", w / 2f, h - margin * 0.8f, mark)
        return bmp
    }

    /** The share text: "Join my faith family on HolySteps: {link}". */
    fun shareText(link: String): String = tr("Join my faith family on HolySteps: {0}").replace("{0}", link)

    /** Opens the share sheet with the picture (from [VerseImage.writePng]) and a fresh family link. Main thread. */
    fun share(ctx: Context, f: java.io.File?, link: String): Boolean = runCatching {
        val send = Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, shareText(link))
        if (f != null) send.setType("image/png").putExtra(Intent.EXTRA_STREAM, FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        else send.setType("text/plain")
        ctx.startActivity(Intent.createChooser(send, tr("Share my faith family")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}
