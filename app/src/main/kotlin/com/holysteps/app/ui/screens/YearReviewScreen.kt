package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.holysteps.app.data.AppState
import com.holysteps.app.data.YearReview
import com.holysteps.app.data.compactText
import com.holysteps.app.data.YearStats
import com.holysteps.app.data.todayString
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*
import java.io.File

private val Plum = Color(0xFF2A1630)
private val Rose = Color(0xFF7A3B5E)

@Composable
fun YearReviewScreen(state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val today = remember { todayString() }
    val year = YearReview.reviewYear(today) ?: today.take(4).toInt()
    val s = remember(state.prayerRequests.size, state.stepHistory.size, state.bibleHighlights.size) { YearReview.compute(state, year) }
    val unit = state.user.distanceUnit

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp)) {
        Column(
            Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Plum, Color.Transparent)))
                .padding(start = 20.dp, end = 20.dp, top = 48.dp, bottom = 16.dp)
        ) {
            Text("← Back", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp, modifier = com.holysteps.app.ui.components.BackTap.modifier(onBack))
            Spacer(Modifier.height(18.dp))
            Text(if (faith) "Your Year with God" else "Your Year in HolySteps", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
            Text("$year", color = GoldText, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(if (faith) "\"Hitherto hath the LORD helped us.\" 1 Samuel 7:12" else "A look back at what you showed up for.",
                color = Color.White.copy(alpha = 0.8f), fontSize = 14.sp)
        }

        if (!s.worthShowing) {
            GlassCard(Modifier.padding(horizontal = 20.dp)) {
                Text("Your story is just beginning", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text("Pray, walk and read through the year and this page fills with your moments. Come back next December.",
                    color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp)
            }
            return@Column
        }

        YearMoment("🙏", "${s.prayerDays}", if (faith) "days you met with God in prayer" else "days you did your daily practice", show = s.prayerDays > 0)
        YearMoment("👣", unit.compactText(s.km), "walked: ${"%,d".format(s.steps)} steps", show = s.steps > 0,
            extra = s.bestStepDay?.let { (d, n) -> "Your biggest day: ${"%,d".format(n)} steps on ${com.holysteps.app.data.SeasonDates.longDay(d)}" })
        YearMoment("🌸", "${s.prayersAnswered}", if (faith) "prayers answered" else "intentions reached", show = s.prayersAnswered > 0 || s.prayersPlanted > 0,
            extra = s.answeredExample?.let { p -> "\"${p.text}\"" + if (p.testimony.isNotBlank()) ": ${p.testimony}" else "" }
                ?: "${s.prayersPlanted} planted this year, still growing.")
        s.verseToKeep?.let { v ->
            YearMoment("📜", v.ref, "a verse you held onto", show = true, extra = "\"${v.text.take(220)}\"" + if (v.note.isNotBlank()) "\nYour note: ${v.note}" else "")
        }
        YearMoment("📖", "${s.bibleDays}", "days on your Bible reading plan", show = faith && s.bibleDays > 0)
        YearMoment("🧠", "${s.quizCorrect}", "quiz answers right, over ${s.quizDays} ${if (s.quizDays == 1) "day" else "days"}", show = faith && s.quizDays > 0)
        YearMoment("⭐", "${s.adventDoors}", "Advent doors opened", show = faith && s.adventDoors > 0)

        Spacer(Modifier.height(12.dp))
        Box(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(HarmonyGoldButton)
                .clickable { shareYear(ctx, s, faith, unit.compactText(s.km)) }.padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) { Text("Share my year", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
        Spacer(Modifier.height(10.dp))
        Text(if (faith) "Thank You, Lord, for every step of this year. Walk with me into the next one." else "Here's to the next year.",
            color = TextMuted, fontSize = 13.sp, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 30.dp))
    }
}

@Composable
private fun YearMoment(emoji: String, big: String, label: String, show: Boolean, extra: String? = null) {
    if (!show) return
    Box(
        Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Plum, Rose.copy(alpha = 0.85f)))).padding(20.dp)
    ) {
        Column {
            Text(emoji, fontSize = 28.sp)
            Text(big, color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp)
            Text(label, color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            extra?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = Color(0xFFF4D7A8), fontSize = 13.sp, lineHeight = 19.sp, fontStyle = FontStyle.Italic)
            }
        }
    }
}

/** A tall picture of the year's numbers, for stories and Status. */
private fun shareYear(ctx: Context, s: YearStats, faith: Boolean, distance: String) {
    runCatching {
        val w = 1080; val h = 1920
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)
        val bg = Paint().apply { shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), android.graphics.Color.rgb(42, 22, 48), android.graphics.Color.rgb(122, 59, 94), android.graphics.Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), bg)
        val title = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 84f; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        val gold = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.rgb(244, 196, 106); textSize = 56f; typeface = Typeface.DEFAULT_BOLD }
        val big = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE; textSize = 120f; typeface = Typeface.DEFAULT_BOLD }
        val small = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(220, 255, 255, 255); textSize = 46f }
        val x = 90f
        c.drawText(if (faith) "My Year with God" else "My Year in HolySteps", x, 260f, title)
        c.drawText("${s.year}", x, 350f, gold)
        var y = 560f
        fun row(n: String, label: String) { c.drawText(n, x, y, big); c.drawText(label, x, y + 70f, small); y += 280f }
        if (s.prayerDays > 0) row("${s.prayerDays}", if (faith) "days in prayer" else "days of practice")
        if (s.steps > 0) row(distance, "walked")
        if (s.prayersAnswered > 0) row("${s.prayersAnswered}", if (faith) "prayers answered" else "intentions reached")
        if (faith && s.quizCorrect > 0 && y < 1500f) row("${s.quizCorrect}", "Bible quiz answers right")
        c.drawText(if (faith) "Hitherto hath the LORD helped us. 1 Samuel 7:12" else "Here's to the next year.", x, 1760f, small)
        c.drawText("HolySteps", x, 1840f, gold)
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val f = File(dir, "year_${s.year}_${System.currentTimeMillis()}.png")
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr(if (faith) "My year with God on HolySteps." else "My year on HolySteps.") + " " + com.holysteps.app.data.AppLinks.shareUrl("year"))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Share my year").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

/** On Home from December 15 through January: the year in review is ready. */
@Composable
fun YearReviewHomeCard(state: AppState, onOpen: () -> Unit) {
    if (!YearReview.showOnHome(todayString(), com.holysteps.app.data.KidsMode.active)) return
    val year = YearReview.reviewYear(todayString()) ?: return
    val faith = state.user.contentMode.isFaith
    Box(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(Plum, Rose))).clickable(onClick = onOpen).padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // A plain line icon (owner rule: no sparkle icons).
            androidx.compose.material3.Icon(Icons.Outlined.CalendarMonth, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(if (faith) "Your Year with God is ready" else "Your year in review is ready", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(if (faith) "Look back on $year: every prayer, step and answer." else "Look back on $year: every step, check-in and win.", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
            }
            Text("→", color = Color(0xFFF4D7A8), fontSize = 20.sp)
        }
    }
}
