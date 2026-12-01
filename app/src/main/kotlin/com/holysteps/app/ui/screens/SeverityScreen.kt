package com.holysteps.app.ui.screens

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.time.LocalDate
import java.util.Locale
import java.time.temporal.ChronoUnit

/**
 * A daily severity log for people tracking PCOS, endometriosis or PMDD: pain 0-10 and four 0-3 ratings
 * (irritability, anxiety, low mood, fatigue). It shows the average in the 7 days before each period against the rest
 * of the cycle, which is the pattern doctors ask for (PMDD is confirmed by ratings over at least 2 cycles).
 * It tracks and compares. It never says a person has a condition. Stored on the phone ("symptom_scores").
 */
object SeverityLog {
    private const val PREFS = "symptom_scores"
    val ITEMS = listOf("Irritability", "Anxiety", "Low mood", "Fatigue")
    /** date -> [pain, irritability, anxiety, low mood, fatigue] */
    fun all(ctx: Context): Map<String, List<Int>> = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("log", "").let { com.holysteps.app.data.LocalCrypto.openString(it) ?: "" }
        .split(";").mapNotNull { e -> e.split(",").takeIf { it.size == 6 && it[0].length == 10 }?.let { f -> val v = f.drop(1).map { it.toIntOrNull() ?: 0 }; f[0] to v } }.toMap()
    fun save(ctx: Context, date: String, v: List<Int>) {
        val m = all(ctx).toMutableMap(); m[date] = v
        val s = m.entries.sortedBy { it.key }.takeLast(400).joinToString(";") { (d, x) -> d + "," + x.joinToString(",") }
        ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("log", com.holysteps.app.data.LocalCrypto.sealString(s)).apply()
    }
    fun clear(ctx: Context) { ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply() }

    /** Days until the next KNOWN period start, or null when no later start is logged. */
    fun daysToNext(date: String, starts: List<String>): Int? {
        val d = LocalDate.parse(date)
        val next = starts.filter { it > date }.minOrNull() ?: return null
        return ChronoUnit.DAYS.between(d, LocalDate.parse(next)).toInt()
    }
    data class Compare(val before: Double, val rest: Double, val nBefore: Int, val nRest: Int)
    fun compare(all: Map<String, List<Int>>, starts: List<String>, idx: Int, scale: Double): Compare? {
        val b = mutableListOf<Double>(); val r = mutableListOf<Double>()
        all.forEach { (d, v) -> val g = daysToNext(d, starts) ?: return@forEach; (if (g in 1..7) b else r).add(v[idx] * scale) }
        if (b.size < 3 || r.size < 3) return null
        return Compare(b.average(), r.average(), b.size, r.size)
    }
}

@Composable
private fun Num(n: Int, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(10.dp)).background(if (on) HarmonyGoldButton.copy(alpha = 0.25f) else BgSurface)
        .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
        .clickable(onClick = onClick).padding(horizontal = 11.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text("$n", color = if (on) TextPrimary else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun SeverityScreen(periodStarts: List<String>, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val today = LocalDate.now().toString()
    var tick by remember { mutableStateOf(0) }
    val log = remember(tick) { SeverityLog.all(ctx) }
    var v by remember { mutableStateOf(log[today] ?: listOf(0, 0, 0, 0, 0)) }
    val labels = listOf("Pain (0 none, 10 worst)") + SeverityLog.ITEMS.map { "$it (0 none, 3 severe)" }

    DetailScreen("🌸 CYCLE", "Symptom severity", "Rate today in 30 seconds. After a couple of cycles you can see whether the week before your period is different. Private: it stays on your phone.", PinkCycle, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            labels.forEachIndexed { i, l ->
                Text(l, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = if (i == 0) 0.dp else 10.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0..(if (i == 0) 10 else 3)).forEach { n -> Num(n, v[i] == n) { v = v.toMutableList().also { it[i] = n } } }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(HarmonyGoldButton.copy(alpha = 0.22f)).border(1.dp, HarmonyGoldEdge, RoundedCornerShape(12.dp))
                .clickable { SeverityLog.save(ctx, today, v); tick++ }.padding(12.dp), contentAlignment = Alignment.Center) {
                Text(if (log.containsKey(today)) "Update today" else "Save today", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("${log.size} days logged", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp))
        }
        // Severe low mood or anxiety: crisis help on the same screen, not one tap away (PMDD carries a real suicide risk).
        if (v[3] == 3 || v[2] == 3) {
            Spacer(Modifier.height(10.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("You don't have to get through this alone", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("If you're having thoughts of hurting yourself or that life isn't worth living, call or text 988 now. It's free and open 24/7. In danger right now, call 911. If days like this come before your period, tell your doctor: there is treatment that helps.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                val ctxCall = LocalContext.current
                Text("📞 Call or text 988", color = HarmonyGoldEdge, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp).clickable { runCatching { ctxCall.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:988"))) } })
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("The week before your period", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            val rows = listOf(Triple("Pain", 0, 10)) + SeverityLog.ITEMS.mapIndexed { i, n -> Triple(n, i + 1, 3) }
            val starts = periodStarts.filter { it.length == 10 }.distinct()
            var any = false
            rows.forEach { (name, idx, max) ->
                SeverityLog.compare(log, starts, idx, 1.0)?.let { c ->
                    any = true
                    val higher = c.before >= c.rest + max * 0.2
                    Text("$name: %.1f the week before, %.1f the rest of the cycle (out of $max)%s".format(Locale.US, c.before, c.rest, if (higher) " · higher before your period" else ""),
                        color = if (higher) TextPrimary else TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
                }
            }
            if (!any) Text("Needs at least 3 rated days in the week before a logged period, and 3 other days. Keep rating each day, ideally for 2 full cycles.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 6.dp))
            Text("This is a record to show your doctor, not a diagnosis. Severe pain, symptoms that disrupt work or relationships, or any thoughts of hurting yourself are reasons to get care. In a crisis call or text 988.",
                color = TextMuted, fontSize = 10.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}
