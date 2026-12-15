package com.holysteps.app.ui.screens

import com.holysteps.app.data.sealedPrefs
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

/**
 * "Support your partner's cycle": she sends her partner a code; his phone works out her phase from it, offline.
 * No server and no account link. The code is sealed (AES-256-GCM) with a sharing key she tells her partner herself, in
 * person or on a call, never in the same message, so anyone who sees the text sees only unreadable characters. Inside:
 * her last period start, cycle and period length, her learned luteal length and this cycle's ovulation day (so his
 * screen agrees with hers), whether she's on hormonal birth control, whether she shares fertile days, and an end date,
 * after which he needs a fresh code. Symptoms, notes, moods and intimacy logs are never in it.
 * Codes from before (HS-…, readable by anyone) are no longer accepted.
 */
object HerCycleCode {
    data class Share(val startEpoch: Long, val cycleLen: Int, val periodLen: Int, val untilEpoch: Long, val fertile: Boolean,
                     val luteal: Int = CycleForecast.DEFAULT_LUTEAL, val ovDay: Int = 0, val hormonal: Boolean = false)

    const val PREFIX = "HSC-"
    private const val CONTEXT = "holysteps-partner-cycle-v1"
    private val CODE_RE = Regex("""HSC-[A-Za-z0-9_-]{40,}""")

    /** A new sharing key: 16 characters (80 bits), the same alphabet as partner invites. */
    fun newKey(): String = PairCrypto.newSecret()

    /** The key as she reads it out: ABCD-EFGH-JKLM-NPQR. */
    fun showKey(key: String): String = key.chunked(4).joinToString("-")

    /** The key from what her partner typed (spaces, dashes and lower case are fine), or null. */
    fun cleanKey(input: String): String? =
        input.uppercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }.takeIf { it.length == PairCrypto.SECRET_CHARS && it.all { c -> c in "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" } }

    private fun keyBytes(key: String): ByteArray = Vault.hmac(Vault.sha256("$CONTEXT|$key".toByteArray(Charsets.UTF_8)), "partner-cycle")

    fun encode(s: Share, key: String): String {
        val o = org.json.JSONObject().put("s", s.startEpoch).put("c", s.cycleLen).put("p", s.periodLen).put("u", s.untilEpoch)
            .put("f", s.fertile).put("l", s.luteal).put("o", s.ovDay).put("h", s.hormonal)
        val sealed = Vault.seal(keyBytes(key), o.toString().toByteArray(Charsets.UTF_8), CONTEXT)
        return PREFIX + B64Url.encode(sealed)
    }

    /** The share in [raw] opened with [key], or null (a wrong key, an old readable code, or a damaged one). */
    fun decode(raw: String, key: String): Share? = runCatching {
        val code = find(raw) ?: return null
        val bytes = B64Url.decode(code.removePrefix(PREFIX)) ?: return null
        val o = org.json.JSONObject(String(Vault.open(keyBytes(key), bytes, CONTEXT) ?: return null, Charsets.UTF_8))
        Share(o.getLong("s"), o.getInt("c").coerceIn(15, 90), o.getInt("p").coerceIn(1, 12), o.getLong("u"), o.optBoolean("f"),
            o.optInt("l", CycleForecast.DEFAULT_LUTEAL).coerceIn(CycleForecast.MIN_LUTEAL, CycleForecast.MAX_LUTEAL), o.optInt("o", 0), o.optBoolean("h"))
    }.getOrNull()

    /** The code inside a pasted message, or null. */
    fun find(input: String): String? = CODE_RE.find(input)?.value

    /** Cycle day today (1-based), rolling forward through predicted cycles. */
    fun cycleDay(s: Share, today: Long): Int = (Math.floorMod(today - s.startEpoch, s.cycleLen.toLong()) + 1).toInt()
    fun daysToNextPeriod(s: Share, today: Long): Int = s.cycleLen - cycleDay(s, today) + 1

    /** The phase on his screen, from the same ovulation as hers (CycleModel): her forecast's day in the cycle she sent,
     *  her luteal length after that; no ovulation phases on a hormonal method. */
    fun phase(s: Share, today: Long): CyclePhase {
        val firstCycle = (today - s.startEpoch) in 0L until s.cycleLen.toLong()
        return cyclePhaseFor(cycleDay(s, today), s.periodLen, s.cycleLen, s.ovDay.takeIf { firstCycle && it > 0 }, s.luteal, s.hormonal)
    }

    /** Her likely fertile days (the 5 days before ovulation and the day after), only when she chose to share them. */
    fun fertileToday(s: Share, today: Long): Boolean {
        if (!s.fertile || s.hormonal) return false
        val firstCycle = (today - s.startEpoch) in 0L until s.cycleLen.toLong()
        val ov = s.ovDay.takeIf { firstCycle && it > 0 } ?: (s.cycleLen - s.luteal)
        return cycleDay(s, today) in (ov - 5)..(ov + 1)
    }

    private fun prefs(ctx: Context) = ctx.applicationContext.sealedPrefs("her_cycle")
    /** His side: the code and key he connected with. */
    fun saved(ctx: Context): Share? {
        val p = prefs(ctx)
        val code = p.getString("code", null) ?: return null
        val key = LocalCrypto.openString(p.getString("key", null) ?: return null) ?: return null
        return decode(code, key)
    }
    fun savedKey(ctx: Context): String? = prefs(ctx).getString("key", null)?.let { LocalCrypto.openString(it) }
    fun save(ctx: Context, code: String?, key: String? = null) {
        prefs(ctx).edit().apply {
            if (code == null) { remove("code"); remove("key") } else { putString("code", code); key?.let { putString("key", LocalCrypto.sealString(it)) } }
        }.apply()
    }

    /** Her side: the sharing key she gave her partner (made once; a new one stops every code made with the old key). */
    fun myKey(ctx: Context): String {
        LocalCrypto.openString(prefs(ctx).getString("my_key", null) ?: "")?.takeIf { cleanKey(it) != null }?.let { return it }
        return newMyKey(ctx)
    }
    fun newMyKey(ctx: Context): String = newKey().also { prefs(ctx).edit().putString("my_key", LocalCrypto.sealString(it)).apply() }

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

/** On her Cycle screen: make and send a sealed code; the sharing key goes to her partner separately. */
@Composable
fun SharePartnerCycleCard(state: AppState) {
    val ctx = LocalContext.current
    var fertile by remember { mutableStateOf(false) }
    var days by remember { mutableStateOf(30) }
    var key by remember { mutableStateOf(HerCycleCode.myKey(ctx)) }
    var askNewKey by remember { mutableStateOf(false) }
    val start = runCatching { LocalDate.parse(state.user.lastPeriodStart).toEpochDay() }.getOrNull()
    // Fertile days only for someone trying to conceive with no birth control (CycleModel), never as "safe" days.
    val canShareFertile = CycleModel.showsFertilityChances(state.user.cycleGoal, state.birthControl)
    GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Text("💞 Let your partner support you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text("Send your partner a private code. Their HolySteps shows your phase, when your period is due, and how to love you well that week. Your symptoms, notes and moods are never shared. The code is locked, so only someone with your sharing key can read it. You choose how long the code works. A code can't be pulled back once it's sent, so pick the shortest time you're comfortable with. When it ends, your partner sees nothing until you send a new one.",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
        Spacer(Modifier.height(8.dp))
        if (start == null) {
            Text("Log your last period first.", color = TextSecondary, fontSize = 12.sp)
        } else {
            if (canShareFertile) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SmallChip(if (fertile) "✓ Include fertile days" else "Include fertile days", fertile) { fertile = !fertile }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(7, 30, 60).forEach { d -> SmallChip(if (days == d) "✓ $d days" else "$d days", days == d) { days = d } }
                SmallChip("Send code") {
                    val pred = state.cyclePrediction
                    val code = HerCycleCode.encode(HerCycleCode.Share(start, state.user.cycleLength, state.user.periodLength, LocalDate.now().toEpochDay() + days,
                        fertile && canShareFertile, pred?.lutealDays ?: CycleForecast.DEFAULT_LUTEAL,
                        pred?.let { CycleModel.ovulationDay(state.user.lastPeriodStart, it.ovulationDate) } ?: 0, CycleModel.hormonal(state.birthControl)), key)
                    val msg = com.holysteps.app.i18n.tr("Here's my HolySteps cycle code. Open HolySteps, go to Men's Wellness, then Support your partner's cycle, and paste it. I'll tell you the sharing key myself.") + "\n$code"
                    runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg), null)) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text("Your sharing key: ${HerCycleCode.showKey(key)}", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text("Tell your partner this key yourself, in person or on a call. Don't send it in the same message as the code. Your partner enters it once.",
                color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp)
            Text(if (askNewKey) "Tap again to make a new key. Codes made with the old key will stop opening on your partner's phone." else "Make a new sharing key",
                color = HarmonyGoldEdge, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp).clickable {
                    if (askNewKey) { key = HerCycleCode.newMyKey(ctx); askNewKey = false } else askNewKey = true
                })
        }
    }
    Spacer(Modifier.height(10.dp))
}

/** On the partner's side: paste the code and enter the key once, then a daily view of her phase with tips. */
@Composable
fun SupportHerCycleScreen(state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var share by remember { mutableStateOf(HerCycleCode.saved(ctx)) }
    var input by remember { mutableStateOf("") }
    var keyInput by remember { mutableStateOf(HerCycleCode.savedKey(ctx)?.let { HerCycleCode.showKey(it) } ?: "") }
    var bad by remember { mutableStateOf<String?>(null) }
    val today = LocalDate.now().toEpochDay()
    val faith = state.user.contentMode.isFaith

    DetailScreen("💞 PARTNERS", "Support your partner's cycle", "When your partner shares her code, you'll see where she is in her cycle and simple ways to love her well. It stays on your phone.", Color(0xFFF472B6), onBack) {
        val s = share
        if (s == null || s.untilEpoch < today) {
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                if (s != null) Text("Her code ended. Ask her for a new one.", color = Color(0xFFF59E0B), fontSize = 12.sp)
                Text("Paste the code she sent you", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(input, { input = it; bad = null }, singleLine = true, placeholder = { Text("HSC-…", color = TextMuted) },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text("Sharing key (she tells you this herself)", color = TextSecondary, fontSize = 12.sp)
                OutlinedTextField(keyInput, { keyInput = it; bad = null }, singleLine = true, placeholder = { Text("ABCD-EFGH-JKLM-NPQR", color = TextMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth())
                bad?.let { Text(it, color = Color(0xFFF43F5E), fontSize = 11.sp) }
                Spacer(Modifier.height(8.dp))
                SmallChip("Connect") {
                    val code = HerCycleCode.find(input)
                    val key = HerCycleCode.cleanKey(keyInput)
                    val d = if (code != null && key != null) HerCycleCode.decode(code, key) else null
                    bad = when {
                        code == null && input.contains("HS-", ignoreCase = true) -> "That's an older code. Ask her to send a new one from her HolySteps."
                        code == null -> "That code doesn't look right. Copy it again from her message."
                        key == null -> "Enter the 16-character sharing key she told you."
                        d == null -> "That key doesn't open this code. Check the key with her."
                        d.untilEpoch < today -> "That code has ended. Ask her for a new one."
                        else -> null
                    }
                    if (bad == null && d != null) { HerCycleCode.save(ctx, code, key); share = d }
                }
                Spacer(Modifier.height(6.dp))
                Text("She makes the code in her HolySteps: Cycle, then Let your partner support you.", color = TextMuted, fontSize = 11.sp)
            }
        } else {
            val day = HerCycleCode.cycleDay(s, today)
            val phase = HerCycleCode.phase(s, today)
            val toNext = HerCycleCode.daysToNextPeriod(s, today)
            GlassCard(Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
                Text(if (s.hormonal && phase != CyclePhase.MENSTRUAL) "Day $day" else "${phase.emoji} ${phase.label} · day $day", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Text(if (phase == CyclePhase.MENSTRUAL) "Her period is likely now." else "Her next period is in about $toNext day${if (toNext == 1) "" else "s"}.",
                    color = TextSecondary, fontSize = 12.sp)
                if (HerCycleCode.fertileToday(s, today)) Text("✨ Likely fertile window", color = Color(0xFFF59E0B), fontSize = 12.sp)
                Text("These are predictions from her last period. Every cycle varies.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.height(10.dp))
            SectionHeader("How to love her this week")
            HerCycleCode.tips(phase, faith).forEach {
                Text("• $it", color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 3.dp))
            }
            Spacer(Modifier.height(14.dp))
            Text("Shared until ${LocalDate.ofEpochDay(s.untilEpoch).let { "${it.monthValue}/${it.dayOfMonth}/${it.year}" }} · Remove",
                color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 20.dp).clickable { HerCycleCode.save(ctx, null); share = null; input = ""; keyInput = "" })
        }
    }
}
