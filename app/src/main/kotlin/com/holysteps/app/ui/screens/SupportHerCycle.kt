package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.time.LocalDate
import java.util.zip.CRC32

/**
 * "Support her cycle": she sends her husband a short code; his phone works out her phase from it, offline.
 * No server and no account link: the code carries only her last period start, cycle and period length, whether she
 * shares her fertile days, and an end date (60 days), after which he needs a fresh code from her. Symptoms, notes,
 * moods and intimacy logs are never in it.
 */
object HerCycleCode {
    data class Share(val startEpoch: Long, val cycleLen: Int, val periodLen: Int, val untilEpoch: Long, val fertile: Boolean)

    private fun sum(s: String): String { val c = CRC32(); c.update(s.toByteArray()); return (c.value % 1296).toString(36).padStart(2, '0') }

    fun encode(s: Share): String {
        val body = listOf(s.startEpoch, s.cycleLen.toLong(), s.periodLen.toLong(), s.untilEpoch, if (s.fertile) 1L else 0L).joinToString(".") { it.toString(36) }
        return ("HS-" + body + "-" + sum(body)).uppercase()
    }

    fun decode(raw: String): Share? = runCatching {
        val t = raw.trim().uppercase().removePrefix("HS-")
        val body = t.substringBeforeLast("-"); val chk = t.substringAfterLast("-")
        if (sum(body.lowercase()).uppercase() != chk) return null
        val f = body.lowercase().split(".").map { it.toLong(36) }
        if (f.size != 5) return null
        Share(f[0], f[1].toInt().coerceIn(18, 60), f[2].toInt().coerceIn(1, 12), f[3], f[4] == 1L)
    }.getOrNull()

    /** Cycle day today (1-based), rolling forward through predicted cycles. */
    fun cycleDay(s: Share, today: Long): Int = (Math.floorMod(today - s.startEpoch, s.cycleLen.toLong()) + 1).toInt()
    fun daysToNextPeriod(s: Share, today: Long): Int = s.cycleLen - cycleDay(s, today) + 1

    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("her_cycle", Context.MODE_PRIVATE)
    fun saved(ctx: Context): Share? = prefs(ctx).getString("code", null)?.let { decode(it) }
    fun save(ctx: Context, code: String?) { prefs(ctx).edit().apply { if (code == null) remove("code") else putString("code", code) }.apply() }

    fun tips(p: CyclePhase, faith: Boolean): List<String> = when (p) {
        CyclePhase.MENSTRUAL -> listOf(
            "Energy is often lowest now and cramps are common. Take something off her list without being asked.",
            "A heating pad, her favorite snack, or handling dinner says a lot.",
            "Ask \"What would help today?\" — then do that, not what you'd want.",
        ) + if (faith) listOf("Pray for her by name today — rest, comfort and strength.") else emptyList()
        CyclePhase.FOLLICULAR -> listOf(
            "Energy and mood usually rise this week. A good time for plans, projects and date nights.",
            "Try something new together — a walk, a class, a new place.",
        ) + if (faith) listOf("Read a psalm of thanks together this week.") else emptyList()
        CyclePhase.OVULATION -> listOf(
            "Many women feel most social and confident around now. Compliment her — specifically.",
            "Plan quality time; she may enjoy being out with friends too.",
        ) + if (faith) listOf("Thank God out loud for one thing you love about her.") else emptyList()
        CyclePhase.LUTEAL -> listOf(
            "In the days before her period, many women feel more tired, bloated or irritable. It's hormones, not you — stay patient.",
            "Keep plans light, offer comfort food and a quiet night, and pick up extra chores.",
            "Listen more than you fix.",
        ) + if (faith) listOf("Pray for peace and patience for both of you this week.") else emptyList()
    }
}

@Composable
private fun SmallChip(label: String, on: Boolean = false, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) HarmonyGoldButton.copy(alpha = 0.22f) else BgSurface)
        .border(1.dp, if (on) HarmonyGoldEdge else HarmonyGoldEdge.copy(alpha = 0.22f), RoundedCornerShape(12.dp))
        .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp)) {
        Text(label, color = if (on) TextPrimary else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** On her Cycle screen: make and send a code. */
@Composable
fun ShareWithHusbandCard(state: AppState) {
    val ctx = LocalContext.current
    var fertile by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(30) }
    val start = runCatching { LocalDate.parse(state.user.lastPeriodStart).toEpochDay() }.getOrNull()
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("💞 Let your partner support you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Send him a private code. His HolySteps shows your phase, when your period is due, and how to love you well that week. Your symptoms, notes and moods are never shared. You choose how long the code works. A code can't be pulled back once it's sent, so pick the shortest time you're comfortable with. When it ends, he sees nothing until you send a new one.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(8.dp))
        if (start == null) {
            Text("Log your last period first.", color = TextSecondary, fontSize = 12.sp)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallChip(if (fertile) "✓ Include fertile days" else "Include fertile days", fertile) { fertile = !fertile }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 30, 60).forEach { d -> SmallChip(if (days == d) "✓ $d days" else "$d days", days == d) { days = d } }
                SmallChip("Send code") {
                    val code = HerCycleCode.encode(HerCycleCode.Share(start, state.user.cycleLength, state.user.periodLength, LocalDate.now().toEpochDay() + days, fertile))
                    val msg = com.holysteps.app.i18n.tr("Here's my HolySteps cycle code. Open HolySteps → Men's Wellness → Support her cycle and paste it:") + "\n$code"
                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), null)) }
                }
            }
        }
    }
    Spacer(Modifier.height(10.dp))
}

/** On his side: paste the code, then a daily view of her phase with tips. */
@Composable
fun SupportHerCycleScreen(state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var share by remember { mutableStateOf(HerCycleCode.saved(ctx)) }
    var input by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    val today = LocalDate.now().toEpochDay()
    val faith = state.user.contentMode.isFaith

    DetailScreen("💞 PARTNERS", "Support her cycle", "When your partner shares her code, you'll see where she is in her cycle and simple ways to love her well. It stays on your phone.", Color(0xFFF472B6), onBack) {
        val s = share
        if (s == null || s.untilEpoch < today) {
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                if (s != null) Text("Her code ended. Ask her for a new one.", color = Color(0xFFF59E0B), fontSize = 12.sp)
                Text("Paste the code she sent you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(input, { input = it; bad = false }, singleLine = true, placeholder = { Text("HS-…", color = TextMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth())
                if (bad) Text("That code doesn't look right — copy it again from her message.", color = Color(0xFFF43F5E), fontSize = 11.sp)
                Spacer(Modifier.height(8.dp))
                SmallChip("Connect") {
                    val code = Regex("HS-[A-Za-z0-9.]+-[A-Za-z0-9]{2}").find(input.uppercase())?.value ?: input
                    val d = HerCycleCode.decode(code)
                    if (d == null || d.untilEpoch < today) bad = true else { HerCycleCode.save(ctx, code); share = d }
                }
                Spacer(Modifier.height(6.dp))
                Text("She makes the code in her HolySteps: Cycle → Let your partner support you.", color = TextMuted, fontSize = 11.sp)
            }
        } else {
            val day = HerCycleCode.cycleDay(s, today)
            val phase = cyclePhaseFor(day, s.periodLen, s.cycleLen)
            val toNext = HerCycleCode.daysToNextPeriod(s, today)
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text("${phase.emoji} ${phase.label} · day $day", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (phase == CyclePhase.MENSTRUAL) "Her period is likely now." else "Her next period is in about $toNext day${if (toNext == 1) "" else "s"}.",
                    color = TextSecondary, fontSize = 12.sp)
                if (s.fertile && (phase == CyclePhase.OVULATION || day in (s.cycleLen - 19)..(s.cycleLen - 12)))
                    Text("✨ Likely fertile window", color = Color(0xFFF59E0B), fontSize = 12.sp)
                Text("These are predictions from her last period — every cycle varies.", color = TextMuted, fontSize = 10.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            SectionHeader("How to love her this week")
            HerCycleCode.tips(phase, faith).forEach {
                Text("• $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 3.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Shared until ${LocalDate.ofEpochDay(s.untilEpoch).let { "${it.monthValue}/${it.dayOfMonth}/${it.year}" }} · Remove",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp).clickable { HerCycleCode.save(ctx, null); share = null; input = "" })
        }
    }
}
