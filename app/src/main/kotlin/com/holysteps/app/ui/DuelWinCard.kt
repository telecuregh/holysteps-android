package com.holysteps.app.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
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
import androidx.core.content.res.ResourcesCompat
import com.holysteps.app.R
import com.holysteps.app.i18n.I18n
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One finished Scripture Duel, as the player who shares it saw it. The other player's name is never on the card. */
data class DuelShare(
    val myScore: Int, val theirScore: Int = 0, val tied: Boolean = false, val rating: Int = 0, val ratingDelta: Int = 0, val name: String = "",
    /** Set for a shareable challenge (DUEL-CHALLENGE-CONTRACT 6.6): no rating badge, "#2 of 7", and the challenge link in the share text. */
    val challenge: ChallengeCard? = null,
)

/** A played challenge on the share card: the player's standing and the sentence (with the link) that goes with the picture. */
data class ChallengeCard(val rank: Int, val players: Int, val text: String)

/**
 * The picture a duel winner (or either player after a tie) can share. It uses the Navy Glass look of the shared verse
 * images (navy with a blue and a gold glow, a frosted card with a thin gold edge): a gold trophy, "I won a Scripture
 * Duel", the score, a badge with the player's name (if they want it) and rating, 2 Timothy 2:15, and an invitation to
 * duel them. Tall for Stories and Status, square for posts.
 */
object DuelWinCard {
    private const val NAVY = 0xFF0B1530.toInt()
    private const val GOLD = 0xFFDEBE82.toInt()
    private const val INK = 0xFFF4ECDD.toInt()

    // 2 Timothy 2:15, its first clause, word for word from the app's KJV and Reina-Valera 1909.
    private const val VERSE_EN = "Study to shew thyself approved unto God"
    private const val REF_EN = "2 Timothy 2:15  ·  KJV"
    private const val VERSE_ES = "Procura con diligencia presentarte á Dios aprobado"
    private const val REF_ES = "2 Timoteo 2:15  ·  RV 1909"

    private class Faces(val serifBold: Typeface, val serif: Typeface, val bold: Typeface, val semi: Typeface, val medium: Typeface)

    private fun alpha(color: Int, a: Int) = (color and 0x00FFFFFF) or (a shl 24)
    private fun face(ctx: Context, id: Int, fallback: Typeface): Typeface = runCatching { ResourcesCompat.getFont(ctx, id) }.getOrNull() ?: fallback
    private fun paint(face: Typeface, size: Float, color: Int, spacing: Float = 0f) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = face; textSize = size; this.color = color; letterSpacing = spacing
    }
    private fun centered(text: CharSequence, p: TextPaint, width: Int): StaticLayout =
        StaticLayout.Builder.obtain(text, 0, text.length, p, width.coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 1.06f).setIncludePad(false).build()

    fun render(ctx: Context, d: DuelShare, format: CardFormat, showName: Boolean): Bitmap {
        val w = format.width; val h = format.height
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(NAVY)
        glow(c, w * 0.13f, h * 0.05f, w * 0.62f, 0xFF2B4A8C.toInt(), 150)
        glow(c, w * 0.98f, h * 0.97f, w * 0.55f, 0xFFC79A52.toInt(), 80)

        val f = Faces(
            serifBold = face(ctx, R.font.fraunces_semibold, Typeface.create(Typeface.SERIF, Typeface.BOLD)),
            serif = face(ctx, R.font.fraunces_medium, Typeface.SERIF),
            bold = face(ctx, R.font.inter_bold, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            semi = face(ctx, R.font.inter_semibold, Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
            medium = face(ctx, R.font.inter_medium, Typeface.SANS_SERIF),
        )
        val tall = format == CardFormat.STORY
        val outer = if (tall) 80f else 56f
        val card = RectF(outer, if (tall) 150f else outer, w - outer, h - (if (tall) 150f else outer))
        c.drawRoundRect(card, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(0xFFFFFFFF.toInt(), 18) })
        c.drawRoundRect(card, 48f, 48f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = alpha(GOLD, 153) })

        val pad = if (tall) 60f else 48f
        val left = card.left + pad
        val right = card.right - pad

        // Footer: where to get the app (the short link works on iPhone and Android alike: holysteps.org/get sends each
        // phone to its own store, with the sharer's ref code for the referral), and the wordmark.
        val footerY = card.bottom - (if (tall) 120f else 92f)
        rule(c, left, right, footerY)
        val footSize = if (tall) 27f else 24f
        val base = footerY + (if (tall) 66f else 54f)
        val mark = paint(f.semi, footSize * 0.9f, alpha(INK, 180), 0.25f)
        val markW = mark.measureText("HOLYSTEPS")
        val link = paint(f.semi, footSize, GOLD)
        val linkText = ShareStamp.shortLink()
        val linkRoom = right - markW - 24f - left
        if (link.measureText(linkText) > linkRoom) link.textSize *= linkRoom / link.measureText(linkText)
        // A challenge's link goes in the share text, not in the picture.
        if (d.challenge == null) c.drawText(linkText, left, base, link)
        c.drawText("HOLYSTEPS", right - markW, base, mark)

        // Everything else fits between the top of the card and the footer, getting a little smaller if a language runs long.
        val top = card.top + (if (tall) 90f else 56f)
        val room = footerY - (if (tall) 50f else 34f) - top
        var s = 1f
        while (s > 0.55f && content(null, d, f, tall, showName, s, left, right, 0f) > room) s -= 0.03f
        val used = content(null, d, f, tall, showName, s, left, right, 0f)
        content(c, d, f, tall, showName, s, left, right, top + ((room - used) / 2f).coerceAtLeast(0f))
        return bmp
    }

    /** Lays out the middle of the card from [y0] and returns its height. Draws only when [c] is given. */
    private fun content(c: Canvas?, d: DuelShare, f: Faces, tall: Boolean, showName: Boolean, s: Float, left: Float, right: Float, y0: Float): Float {
        val cx = (left + right) / 2f
        val width = (right - left).toInt()
        val ts = if (tall) s else s * 0.82f      // type on the square card is a little smaller
        val g = if (tall) s else s * 0.62f       // and its gaps are tighter
        var y = y0
        fun text(layout: StaticLayout) {
            if (c != null) { c.save(); c.translate(cx - layout.width / 2f, y); layout.draw(c); c.restore() }
            y += layout.height
        }
        val tr = { t: String -> com.holysteps.app.i18n.tr(t) }

        text(centered(tr("Scripture Duel").uppercase(), paint(f.semi, 24f * ts, GOLD, 0.37f), width))
        y += 70f * g
        val trophyH = (if (tall) 230f else 150f) * s
        if (c != null) trophy(c, cx, y, trophyH)
        y += trophyH + 52f * g

        val ch = d.challenge
        var head = tr(if (ch != null) "I played a Scripture Duel challenge" else if (d.tied) "We tied a Scripture Duel" else "I won a Scripture Duel")
        // On the tall card the headline breaks over two lines; keep its last two words together ("Scripture Duel").
        if (tall && head.contains(' ')) head = head.substringBeforeLast(' ') + " " + head.substringAfterLast(' ')
        text(centered(head, paint(f.serifBold, 76f * ts, INK), (width * (if (tall) 0.86f else 1f)).toInt()))
        y += 26f * g
        text(centered(if (ch != null) "${d.myScore}" else "${d.myScore} – ${d.theirScore}", paint(f.serifBold, 140f * ts, GOLD), width))
        y += 6f * g
        text(centered(if (ch != null && ch.rank > 0) com.holysteps.app.i18n.tr("#{0} of {1}").replace("{0}", ch.rank.toString()).replace("{1}", ch.players.toString()) else tr("final score"),
            paint(f.medium, 28f * ts, alpha(INK, 160)), width))
        y += 36f * g
        if (ch != null) {
            // No rating badge on a challenge: the name only, and only when the player chose to show it.
            if (showName && d.name.isNotBlank()) { y += nameBadge(c, d, f, ts, cx, y, width.toFloat()); y += 62f * g } else y += 10f * g
        } else {
            y += badge(c, d, f, showName, ts, cx, y, width.toFloat())
            y += 62f * g
        }
        if (c != null) rule(c, left, right, y)
        y += 2f + 40f * g

        val es = I18n.spanish
        text(centered("“${if (es) VERSE_ES else VERSE_EN}”", paint(f.serif, 44f * ts, alpha(INK, 230)), (width * 0.92f).toInt()))
        y += 16f * g
        text(centered(if (es) REF_ES else REF_EN, paint(f.semi, 26f * ts, GOLD), width))
        y += 48f * g
        if (c != null) rule(c, left, right, y)
        y += 2f + 42f * g

        text(centered(tr("Think you know the Bible better?"), paint(f.medium, 36f * ts, INK), width))
        y += 14f * g
        text(centered(tr(if (ch != null) "Join with the link" else "Challenge me on HolySteps"), paint(f.bold, 40f * ts, GOLD), width))
        return y - y0
    }

    /** The rounded badge with only the player's name (a challenge card shows no rating). Returns its height. */
    private fun nameBadge(c: Canvas?, d: DuelShare, f: Faces, s: Float, cx: Float, y: Float, maxW: Float): Float {
        val namePaint = paint(f.bold, 31f * s, INK)
        val padX = 38f * s
        val hgt = 68f * s
        val name = TextUtils.ellipsize(d.name.trim(), namePaint, (maxW - 2 * padX).coerceAtLeast(60f * s), TextUtils.TruncateAt.END).toString()
        val w = namePaint.measureText(name)
        if (c != null) {
            val r = RectF(cx - w / 2f - padX, y, cx + w / 2f + padX, y + hgt)
            c.drawRoundRect(r, hgt / 2f, hgt / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(GOLD, 28) })
            c.drawRoundRect(r, hgt / 2f, hgt / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = alpha(GOLD, 110) })
            val fm = namePaint.fontMetrics
            c.drawText(name, cx - w / 2f, y + hgt / 2f - (fm.ascent + fm.descent) / 2f, namePaint)
        }
        return hgt
    }

    /** The rounded badge: "Name · Duel rating 1212 ▲ 12". The name is left out when hidden or blank. Returns its height. */
    private fun badge(c: Canvas?, d: DuelShare, f: Faces, showName: Boolean, s: Float, cx: Float, y: Float, maxW: Float): Float {
        val namePaint = paint(f.bold, 31f * s, INK)
        val ratePaint = paint(f.semi, 29f * s, GOLD)
        val change = when {
            d.ratingDelta > 0 -> "   ▲ ${d.ratingDelta}"
            d.ratingDelta < 0 -> "   ▼ ${-d.ratingDelta}"
            else -> ""
        }
        val rate = com.holysteps.app.i18n.tr("Duel rating ${d.rating}") + change
        val padX = 38f * s
        val hgt = 68f * s
        val sep = "   ·   "
        val rateW = ratePaint.measureText(rate)
        val room = (maxW - 2 * padX - rateW - ratePaint.measureText(sep)).coerceAtLeast(60f * s)
        val name = if (showName && d.name.isNotBlank()) TextUtils.ellipsize(d.name.trim(), namePaint, room, TextUtils.TruncateAt.END).toString() else ""
        val textW = (if (name.isNotEmpty()) namePaint.measureText(name) + ratePaint.measureText(sep) else 0f) + rateW
        if (c != null) {
            val r = RectF(cx - textW / 2f - padX, y, cx + textW / 2f + padX, y + hgt)
            c.drawRoundRect(r, hgt / 2f, hgt / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(GOLD, 28) })
            c.drawRoundRect(r, hgt / 2f, hgt / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 2f; color = alpha(GOLD, 110) })
            val fm = ratePaint.fontMetrics
            val baseline = y + hgt / 2f - (fm.ascent + fm.descent) / 2f
            var x = cx - textW / 2f
            if (name.isNotEmpty()) {
                c.drawText(name, x, baseline, namePaint); x += namePaint.measureText(name)
                c.drawText(sep, x, baseline, ratePaint); x += ratePaint.measureText(sep)
            }
            c.drawText(rate, x, baseline, ratePaint)
        }
        return hgt
    }

    /** A gold line-art trophy with a small cross on the cup, [height] tall, centered on [cx]. */
    private fun trophy(c: Canvas, cx: Float, top: Float, height: Float) {
        val u = height / 302f
        fun x(v: Float) = cx + v * u
        fun y(v: Float) = top + v * u
        c.drawCircle(cx, y(115f), 170f * u, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(cx, y(115f), 170f * u, alpha(GOLD, 56), alpha(GOLD, 0), Shader.TileMode.CLAMP)
        })
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; strokeWidth = 8f * u; color = GOLD; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        }
        c.drawPath(Path().apply {
            moveTo(x(-150f), y(0f)); lineTo(x(150f), y(0f)); lineTo(x(117f), y(150f)); lineTo(x(52f), y(205f))
            lineTo(x(-52f), y(205f)); lineTo(x(-117f), y(150f)); close()
        }, line)
        c.drawArc(RectF(x(-220f), y(15f), x(-80f), y(135f)), 90f, 180f, false, line)
        c.drawArc(RectF(x(80f), y(15f), x(220f), y(135f)), -90f, 180f, false, line)
        c.drawLine(x(0f), y(205f), x(0f), y(262f), line)
        c.drawRoundRect(RectF(x(-95f), y(262f), x(95f), y(302f)), 10f * u, 10f * u, line)
        val thin = Paint(line).apply { strokeWidth = 6f * u }
        c.drawLine(x(0f), y(42f), x(0f), y(140f), thin)
        c.drawLine(x(-34f), y(74f), x(34f), y(74f), thin)
    }

    private fun glow(c: Canvas, x: Float, y: Float, r: Float, rgb: Int, a: Int) {
        c.drawCircle(x, y, r, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(x, y, r, alpha(rgb, a), alpha(rgb, 0), Shader.TileMode.CLAMP)
        })
    }

    private fun rule(c: Canvas, x1: Float, x2: Float, y: Float) {
        c.drawLine(x1, y, x2, y, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = alpha(GOLD, 90); strokeWidth = 2f })
    }

    /** Opens the share sheet with the card (written by [VerseImage.writePng]) and a line with the store link. */
    fun shareFile(ctx: Context, d: DuelShare, f: File): Boolean = runCatching {
        val tr = { t: String -> com.holysteps.app.i18n.tr(t) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val line = d.challenge?.text ?: (tr(if (d.tied) "We tied a Scripture Duel" else "I won a Scripture Duel") + (if (d.tied) " 🤝 " else " 🏆 ") +
            tr("Think you know the Bible better?") + " " + tr("Challenge me on HolySteps") + ": " + com.holysteps.app.data.AppLinks.shareUrl("duel"))
        val send = Intent(Intent.ACTION_SEND).setType("image/png")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, line)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        ctx.startActivity(Intent.createChooser(send, tr(if (d.challenge != null) "Share my result" else if (d.tied) "Share the tie" else "Share my win")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }.isSuccess
}

/** After a duel: see the card, pick its shape and whether your name shows, then share it or save it to Photos. */
@Composable
fun DuelShareDialog(share: DuelShare, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var format by remember { mutableStateOf(CardFormat.STORY) }
    // A challenge card hides the name until the player turns it on.
    var showName by remember { mutableStateOf(share.challenge == null) }
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var status by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(format, showName, share) {
        bmp = null
        bmp = withContext(Dispatchers.Default) { DuelWinCard.render(context, share, format, showName) }
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(if (share.challenge != null) "Share my result" else if (share.tied) "Share the tie" else "Share my win", color = TextPrimary) },
        text = {
            Column {
                Box(Modifier.fillMaxWidth().heightIn(max = 360.dp).aspectRatio(format.width / format.height.toFloat(), matchHeightConstraintsFirst = true)
                    .align(Alignment.CenterHorizontally).clip(RoundedCornerShape(12.dp)).background(NeutralOverlay(0.06f)), contentAlignment = Alignment.Center) {
                    val b = bmp
                    if (b == null) CircularProgressIndicator(color = PurpleLight)
                    else Image(b.asImageBitmap(), contentDescription = com.holysteps.app.i18n.tr("Preview of your duel card"), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CardFormat.values().forEach { fmt ->
                        val on = fmt == format
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .semantics { selected = on }.clickable(role = Role.RadioButton) { format = fmt }
                            .padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(fmt.label, color = if (on) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp)
                        }
                    }
                }
                if (share.name.isNotBlank()) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Show my name", color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Switch(checked = showName, onCheckedChange = { showName = it })
                    }
                }
                status?.let { Text(it, color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val b = bmp ?: return@TextButton
                scope.launch {
                    val file = withContext(Dispatchers.IO) { runCatching { VerseImage.writePng(context, b) }.getOrNull() }
                    val ok = file != null && DuelWinCard.shareFile(context, share, file)
                    status = if (ok) null else "Couldn't open sharing on this phone."
                }
            }, enabled = bmp != null) { Text("Share", color = PurpleText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            Row {
                if (VerseImage.canSave) TextButton(onClick = {
                    val b = bmp ?: return@TextButton
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { VerseImage.saveToPhotos(context, b, VerseCard("", "Scripture Duel", "")) }
                        status = if (ok) "Saved to Photos (Pictures › HolySteps)." else "Couldn't save the image."
                    }
                }, enabled = bmp != null) { Text("Save", color = PurpleText) }
                TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) }
            }
        }
    )
}
