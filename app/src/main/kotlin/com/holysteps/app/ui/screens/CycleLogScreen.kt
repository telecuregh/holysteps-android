package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import java.time.LocalDate

/**
 * A one-tap daily mood scale and a pregnancy-test log. Both stay on the phone (SharedPreferences "cycle_log").
 * Nothing here diagnoses anything: a positive test points to a clinician, and a persistent low mood points to
 * help (the local emergency number or a crisis line in a crisis). Entries are "yyyy-MM-dd,value" lines, one per day (mood) or per test, sealed with this
 * phone's Keystore key (LocalCrypto).
 */
object CycleLog {
    private const val PREFS = "cycle_log"
    val MOODS = listOf("😞" to "Very low", "😕" to "Low", "😐" to "Okay", "🙂" to "Good", "😄" to "Great")
    val TESTS = listOf("Negative", "Positive", "Faint line", "Invalid")

    private fun p(ctx: Context) = ctx.applicationContext.sealedPrefs(PREFS)
    private fun read(ctx: Context, key: String): List<Pair<String, String>> =
        (com.holysteps.app.data.LocalCrypto.openString(p(ctx).getString(key, "")) ?: "").split(";").mapNotNull { e -> e.split(",", limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() }?.let { it[0] to it[1] } }
    private fun write(ctx: Context, key: String, l: List<Pair<String, String>>) { p(ctx).edit().putString(key, com.holysteps.app.data.LocalCrypto.sealString(l.joinToString(";") { "${it.first},${it.second}" })).apply() }

    /** Mood 1..5 by date, oldest first. */
    fun moods(ctx: Context): List<Pair<String, Int>> = read(ctx, "mood").mapNotNull { (d, v) -> v.toIntOrNull()?.let { d to it } }.sortedBy { it.first }
    fun setMood(ctx: Context, v: Int, date: String = LocalDate.now().toString()) = write(ctx, "mood", read(ctx, "mood").filter { it.first != date } + (date to v.toString()))
    fun tests(ctx: Context): List<Pair<String, String>> = read(ctx, "tests").sortedBy { it.first }
    fun addTest(ctx: Context, result: String) = write(ctx, "tests", read(ctx, "tests") + (LocalDate.now().toString() to result))
    fun removeLastTest(ctx: Context) = write(ctx, "tests", read(ctx, "tests").sortedBy { it.first }.dropLast(1))
    fun clear(ctx: Context) { p(ctx).edit().clear().apply() }

    /** True when the last 7 days average low (2 or under) with at least 4 entries. */
    fun lowWeek(ctx: Context): Boolean {
        val cut = LocalDate.now().minusDays(6).toString()
        val w = moods(ctx).filter { it.first >= cut }.map { it.second }
        return w.size >= 4 && w.average() <= 2.0
    }
}

@Composable
private fun LogPill(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(12.dp))
            .background(if (selected) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
            .border(1.dp, if (selected) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (selected) TextPrimary else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun CycleLogScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    val today = LocalDate.now().toString()
    val moods = remember(tick) { CycleLog.moods(ctx) }
    val tests = remember(tick) { CycleLog.tests(ctx) }
    val todayMood = moods.lastOrNull { it.first == today }?.second
    val recent = moods.takeLast(14)

    DetailScreen("🌸 CYCLE", "Mood and tests", "Two quick logs that help you and your doctor see patterns. Private: they stay on your phone. If you turn on backup they go in it, locked with your recovery code — and sealed with a second key your phone keeps if you also turn on email recovery.", PinkCycle, onBack) {
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("How is your mood today?", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CycleLog.MOODS.forEachIndexed { i, (e, _) ->
                    LogPill(e, todayMood == i + 1, Modifier.weight(1f)) { CycleLog.setMood(ctx, i + 1); tick++ }
                }
            }
            todayMood?.let { Text("Today: ${CycleLog.MOODS[it - 1].second}", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 6.dp)) }
            if (recent.size >= 2) {
                Spacer(Modifier.height(10.dp))
                Text("Last ${recent.size} days", color = TextMuted, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
                    recent.forEach { (_, v) ->
                        Box(Modifier.weight(1f).height((8 + v * 8).dp).clip(RoundedCornerShape(3.dp)).background(PinkCycle.copy(alpha = 0.25f + v * 0.15f)))
                    }
                }
            }
        }
        if (CycleLog.lowWeek(ctx)) {
            Spacer(Modifier.height(8.dp))
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("A low week", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Your mood has been low most days this week. If it keeps up, or it gets heavy before your period each month, tell your doctor. If you are in crisis, call your local emergency number or reach out to a crisis line where you live, any time.",
                    color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
            Text("Pregnancy test log", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text("Log the result you read, so you remember the dates.", color = TextMuted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CycleLog.TESTS.take(2).forEach { r -> LogPill(r, false, Modifier.weight(1f)) { CycleLog.addTest(ctx, r); tick++ } }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 6.dp)) {
                CycleLog.TESTS.drop(2).forEach { r -> LogPill(r, false, Modifier.weight(1f)) { CycleLog.addTest(ctx, r); tick++ } }
            }
            tests.takeLast(5).reversed().forEach { (d, r) -> Text("$d · $r", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
            if (tests.isNotEmpty()) Text("Undo last", color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp).clickable { CycleLog.removeLastTest(ctx); tick++ })
            tests.lastOrNull()?.let { (_, r) ->
                Spacer(Modifier.height(8.dp))
                Text(
                    when (r) {
                        "Positive" -> "A positive home test is very likely right. Call a doctor or clinic to confirm and start prenatal care. Tap \"🤰 Pregnancy\" at the top of the Cycle tab for the kick counter, contraction timer and appointments."
                        "Faint line" -> "Any line, even a faint one, usually means pregnant, if it showed within the time on the box. Test again in 2 to 3 days with first-morning urine, and see a doctor to confirm."
                        "Invalid" -> "An invalid test can't be read. Use a new test and follow the box instructions."
                        else -> "Testing early can miss a pregnancy. If your period hasn't come, test again in a few days with first-morning urine. If it is still missing, see a doctor."
                    }, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp
                )
            }
        }
    }
}
