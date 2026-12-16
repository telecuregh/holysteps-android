package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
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
import kotlinx.coroutines.delay
import java.time.LocalDate

/**
 * Kick counter, contraction timer and appointment list for pregnancy. Private, on this phone ("preg_tools").
 * Guidance is general (ACOG, March of Dimes, Count the Kicks): kick counting is usually started around 28 weeks, and a
 * provider's own instructions always win. A contraction pattern or a change in movement is a reason to call, not to wait.
 */
object PregTools {
    private const val PREFS = "preg_tools"
    private fun p(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)

    /** Kick sessions: "date,minutes" for the time it took to reach 10 movements. */
    fun kicks(ctx: Context): List<Pair<String, Int>> = (com.holysteps.app.data.LocalCrypto.openString(p(ctx).getString("kicks", "")) ?: "").split(";").mapNotNull { e -> e.split(",").takeIf { it.size == 2 }?.let { it[1].toIntOrNull()?.let { m -> it[0] to m } } }
    fun addKick(ctx: Context, minutes: Int) = saveKicks(ctx, kicks(ctx) + (LocalDate.now().toString() to minutes))
    /** Removes a saved session logged by mistake ([i] counts from the oldest). */
    fun removeKick(ctx: Context, i: Int) = saveKicks(ctx, kicks(ctx).toMutableList().also { if (i in it.indices) it.removeAt(i) })
    private fun saveKicks(ctx: Context, l: List<Pair<String, Int>>) = p(ctx).edit().putString("kicks", com.holysteps.app.data.LocalCrypto.sealString(l.takeLast(30).joinToString(";") { "${it.first},${it.second}" })).apply()

    /** Appointments: "date|note". */
    fun appts(ctx: Context): List<Pair<String, String>> = (com.holysteps.app.data.LocalCrypto.openString(p(ctx).getString("appts", "")) ?: "").split("\n").mapNotNull { e -> e.split("|", limit = 2).takeIf { it.size == 2 && it[0].length == 10 }?.let { it[0] to it[1] } }.sortedBy { it.first }
    private fun saveAppts(ctx: Context, l: List<Pair<String, String>>) = p(ctx).edit().putString("appts", com.holysteps.app.data.LocalCrypto.sealString(l.joinToString("\n") { "${it.first}|${it.second.replace("\n", " ").replace("|", "/")}" })).apply()
    fun addAppt(ctx: Context, date: String, note: String) = saveAppts(ctx, appts(ctx) + (date to note))
    fun removeAppt(ctx: Context, i: Int) = saveAppts(ctx, appts(ctx).toMutableList().also { if (i in it.indices) it.removeAt(i) })
    fun clear(ctx: Context) { p(ctx).edit().clear().apply() }

    /** A kick session in progress survives leaving the screen or the app: (start ms, movements so far), or null. */
    fun session(ctx: Context): Pair<Long, Int>? {
        val start = p(ctx).getLong("k_start", 0L)
        if (start <= 0L) return null
        // A count left open for hours (forgotten, or yesterday's) is dropped rather than shown as an overdue warning.
        if (System.currentTimeMillis() - start > 3 * 3_600_000L) { endSession(ctx); return null }
        return start to p(ctx).getInt("k_count", 0)
    }
    fun saveSession(ctx: Context, start: Long, count: Int) = p(ctx).edit().putLong("k_start", start).putInt("k_count", count).apply()
    fun endSession(ctx: Context) = p(ctx).edit().remove("k_start").remove("k_count").apply()

    /** Contractions (start, end) and one in progress, kept for 12 hours so a timing in labor isn't lost to a phone call. */
    fun contractions(ctx: Context): List<Pair<Long, Long>> {
        val cut = System.currentTimeMillis() - 12 * 3_600_000L
        return (com.holysteps.app.data.LocalCrypto.openString(p(ctx).getString("contr", "")) ?: "").split(";").mapNotNull { e -> e.split(",").takeIf { it.size == 2 }?.let { a -> a[0].toLongOrNull()?.let { s -> a[1].toLongOrNull()?.let { s to it } } } }.filter { it.first >= cut }
    }
    fun saveContractions(ctx: Context, l: List<Pair<Long, Long>>) = p(ctx).edit().putString("contr", com.holysteps.app.data.LocalCrypto.sealString(l.takeLast(200).joinToString(";") { "${it.first},${it.second}" })).apply()
    fun contractionStart(ctx: Context): Long = p(ctx).getLong("c_start", 0L).takeIf { System.currentTimeMillis() - it < 30 * 60_000L } ?: 0L
    fun setContractionStart(ctx: Context, ms: Long) = p(ctx).edit().putLong("c_start", ms).apply()

    /** Whether this is her first birth: hospitals tell people who have given birth before to come in sooner. */
    fun firstBirth(ctx: Context): Boolean = p(ctx).getBoolean("first_birth", true)
    fun setFirstBirth(ctx: Context, on: Boolean) = p(ctx).edit().putBoolean("first_birth", on).apply()

    /**
     * Contractions are (startMs, endMs), measured start to start. First birth: the 5-1-1 pattern (about 5 minutes apart,
     * about 1 minute long, for 1 hour); some hospitals use 4-1-1. After a previous birth labor is often faster, so
     * hospitals say to come in at about 5 to 7 minutes apart ([maxGapMin] = 7).
     */
    fun fiveOneOne(c: List<Pair<Long, Long>>, maxGapMin: Double = 6.0): Boolean {
        if (c.size < 6) return false
        val hourAgo = c.last().second - 60 * 60_000L
        val w = c.filter { it.first >= hourAgo }
        if (w.size < 6 || w.first().first > hourAgo + 10 * 60_000L) return false
        val gaps = w.zipWithNext { a, b -> (b.first - a.first) / 60_000.0 }
        val lens = w.map { (it.second - it.first) / 1000.0 }
        return gaps.all { it <= maxGapMin } && lens.average() >= 45.0
    }
}

@Composable
private fun PtBtn(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp)).background(HarmonyGoldButton.copy(alpha = 0.22f))
            .border(1.dp, HarmonyGoldEdge, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun PregnancyToolsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }

    // Kick counter
    val saved = remember { PregTools.session(ctx) }
    var kickStart by remember { mutableStateOf(saved?.first ?: 0L) }
    var kicks by remember { mutableStateOf(saved?.second ?: 0) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    // Contraction timer
    var cStart by remember { mutableStateOf(PregTools.contractionStart(ctx)) }
    val contractions = remember { mutableStateListOf<Pair<Long, Long>>().apply { addAll(PregTools.contractions(ctx)) } }
    LaunchedEffect(kickStart, cStart) { while (kickStart != 0L || cStart != 0L) { now = System.currentTimeMillis(); delay(1000) } }

    fun mmss(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

    DetailScreen("🤰 PREGNANCY", "Pregnancy tools", "A kick counter, a contraction timer and your appointments. Private: they stay on your phone.", PinkCycle, onBack) {
        // ── Kick counter ──
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Kick counter", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Start around 28 weeks, or earlier if your provider asks. Count at about the same time each day, when your baby is usually active. Tap once for each kick, roll, swish or jab (not hiccups), and stop at 10.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            Spacer(Modifier.height(10.dp))
            if (kickStart == 0L) {
                PtBtn("Start counting", Modifier.fillMaxWidth()) { kickStart = System.currentTimeMillis(); kicks = 0; PregTools.saveSession(ctx, kickStart, 0) }
            } else {
                Text("$kicks / 10 · ${mmss(now - kickStart)}", color = TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PtBtn("＋ Movement", Modifier.weight(1f)) {
                        kicks++
                        if (kicks >= 10) { PregTools.addKick(ctx, ((System.currentTimeMillis() - kickStart) / 60_000L).toInt().coerceAtLeast(1)); PregTools.endSession(ctx); kickStart = 0L; tick++ }
                        else PregTools.saveSession(ctx, kickStart, kicks)
                    }
                    // A tap by mistake comes off the count (never below 0).
                    PtBtn("− Movement") { if (kicks > 0) { kicks--; PregTools.saveSession(ctx, kickStart, kicks) } }
                    PtBtn("Cancel") { PregTools.endSession(ctx); kickStart = 0L }
                }
                if (now - kickStart > 2 * 3_600_000L) Text("Fewer than 10 movements in 2 hours. Call your provider or labor and delivery now. Don't wait.", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 17.sp, modifier = Modifier.padding(top = 8.dp))
            }
            val ks = remember(tick) { PregTools.kicks(ctx) }
            ks.withIndex().toList().takeLast(5).reversed().forEach { (i, k) ->
                Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${k.first} · 10 movements in ${k.second} min", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    Text("Remove", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { PregTools.removeKick(ctx, i); tick++ }.padding(6.dp))
                }
            }
            if (ks.size >= 3) { val avg = ks.dropLast(1).takeLast(7).map { it.second }.average(); if (ks.last().second > avg * 2 && ks.last().second > 30) Text("That was slower than your usual. If baby's movement seems less than normal, call your provider. Don't wait until the next day.", color = TextSecondary, fontSize = 12.sp, lineHeight = 16.sp, modifier = Modifier.padding(top = 8.dp)) }
            Text("What matters most is a change from your baby's usual pattern. Weaker, slower or fewer movements than normal, or none you can feel, are a reason to call your provider or go in now, whatever the count says. Kick counting helps you notice; it can't promise that everything is fine.", color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        // ── Contraction timer ──
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Contraction timer", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text("Tap when one starts and again when it ends. Time apart is counted from the start of one to the start of the next.", color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            var first by remember { mutableStateOf(PregTools.firstBirth(ctx)) }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(true to "First baby", false to "I've given birth before").forEach { (v, l) ->
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(10.dp)).background(if (first == v) HarmonyGoldButton.copy(alpha = 0.25f) else BgSurface)
                        .border(1.dp, if (first == v) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.2f), RoundedCornerShape(10.dp))
                        .clickable { first = v; PregTools.setFirstBirth(ctx, v) }.padding(8.dp), contentAlignment = Alignment.Center) {
                        Text(l, color = if (first == v) TextPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            if (cStart == 0L) {
                PtBtn("Contraction started", Modifier.fillMaxWidth()) { cStart = System.currentTimeMillis(); PregTools.setContractionStart(ctx, cStart) }
            } else {
                Text("Lasting ${mmss(now - cStart)}", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PtBtn("Contraction ended", Modifier.weight(1f)) {
                        contractions += cStart to System.currentTimeMillis(); cStart = 0L
                        PregTools.setContractionStart(ctx, 0L); PregTools.saveContractions(ctx, contractions.toList())
                    }
                    // Started by mistake: nothing is saved.
                    PtBtn("Cancel") { cStart = 0L; PregTools.setContractionStart(ctx, 0L) }
                }
            }
            contractions.takeLast(6).reversed().let { last ->
                val all = contractions.toList()
                last.forEach { c ->
                    val i = all.indexOf(c)
                    val gap = if (i > 0) " · ${mmss(c.first - all[i - 1].first)} since the last began" else ""
                    Text("${mmss(c.second - c.first)} long$gap", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp))
                }
            }
            val firstNow = first
            if (PregTools.fiveOneOne(contractions.toList(), if (firstNow) 6.0 else 7.0)) {
                Spacer(Modifier.height(8.dp))
                Text(if (firstNow) "Your contractions have been about 5 minutes apart and about a minute long for an hour (the 5-1-1 pattern). Call your provider or head to the hospital now."
                    else "Your contractions have been regular, about 7 minutes apart or closer, for an hour. After a previous birth labor can move fast: call your provider or head to the hospital now.", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp)
            }
            if (contractions.isNotEmpty()) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                Text("Undo last", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { contractions.removeAt(contractions.lastIndex); PregTools.saveContractions(ctx, contractions.toList()) })
                Text("Clear", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { contractions.clear(); PregTools.saveContractions(ctx, emptyList()) })
            }
            Text("Call right away, whatever the timer says, if your water breaks, you have bleeding, the baby moves less, you have constant severe pain, or you are before 37 weeks and having regular contractions. If you've given birth before, live far from the hospital, or had a C-section, your provider may want you in sooner. Follow their numbers. In an emergency, call your local emergency number.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(top = 8.dp))
        }
        Spacer(Modifier.height(12.dp))
        // ── Appointments ──
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Appointments", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            var date by remember { mutableStateOf("") }
            var note by remember { mutableStateOf("") }
            val appts = remember(tick) { PregTools.appts(ctx) }
            val today = LocalDate.now().toString()
            appts.forEachIndexed { i, (d, n) ->
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (d < today) "✓ " else ""}$d · $n", color = if (d < today) TextMuted else TextPrimary, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    Text("Remove", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.clickable { PregTools.removeAppt(ctx, i); tick++ })
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(date, { date = it.take(10) }, label = { Text("Date (YYYY-MM-DD)", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(note, { note = it.take(60) }, label = { Text("What is it? (anatomy scan, glucose test)", fontSize = 12.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            var err by remember { mutableStateOf("") }
            PtBtn("Add appointment", Modifier.fillMaxWidth()) {
                val ok = runCatching { LocalDate.parse(date); true }.getOrDefault(false)
                err = when { !ok -> "Use the date as YYYY-MM-DD, for example ${LocalDate.now().plusDays(7)}."; note.isBlank() -> "Add what the appointment is."; else -> "" }
                if (err.isEmpty()) { PregTools.addAppt(ctx, date, note.trim()); date = ""; note = ""; tick++ }
            }
            if (err.isNotEmpty()) Text(err, color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(12.dp))
        Text("General information, not a medical device or a diagnosis. Your doctor or midwife's instructions come first. In an emergency, call your local emergency number.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
    }
}
