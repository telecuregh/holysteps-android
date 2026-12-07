package com.holysteps.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*

/**
 * Day 6 of a new account's first week: "Your week", what the person actually used most (WeekRecapOffer) and the plans
 * that keep it, with a button to the plans. One day only; "Not now" hides it (remembered on this phone).
 */
@Composable
internal fun WeekRecapCard(state: AppState, uses: List<Habits.Use>, onSeePlans: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = remember { context.getSharedPreferences("week_recap", android.content.Context.MODE_PRIVATE) }
    var closed by remember { mutableStateOf(prefs.getBoolean("closed", false)) }
    if (closed) return
    val user = state.user
    val now = PlanClock.now()
    val offer = remember(uses, user.trialUsedAt, user.contentMode, user.gender) { WeekRecapOffer.build(user, uses, now) } ?: return

    SectionHeader("Your week")
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("What you used most", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text("Not now", color = TextMuted, fontSize = 12.sp, modifier = Modifier.clickable {
                prefs.edit().putBoolean("closed", true).apply()
                closed = true
            }.padding(4.dp))
        }
        offer.used.forEach { u ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                com.holysteps.app.ui.components.EmojiLineIcon(u.emoji, tint = GoldText, size = 20.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(u.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(WeekRecapOffer.often(u.days), color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Your 7-day Complete Preview ends automatically. There is no charge.", color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            when {
                offer.complete -> com.holysteps.app.i18n.tr("Complete keeps all of it: {0}.")
                    .replace("{0}", offer.plans.joinToString(", ") { user.nameOf(it) })
                offer.plans.size == 1 -> com.holysteps.app.i18n.tr("The {0} plan keeps these.").replace("{0}", user.nameOf(offer.plans.first()))
                else -> "Any plan keeps these."
            },
            color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onSeePlans, modifier = Modifier.fillMaxWidth().height(46.dp), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)
        ) { Text("See the plans", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
    }
}
