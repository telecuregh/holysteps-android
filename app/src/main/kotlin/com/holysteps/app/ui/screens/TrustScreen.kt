package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

/**
 * Plain-language promises: privacy, how paying works, and how to leave. Every line here is backed by the Privacy
 * Policy, the Backup screen or the plans screen. Add a line only when the app really does it.
 */
@Composable
fun TrustScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {
    val promise = com.holysteps.app.data.PrivacyPromise.lines(androidx.compose.ui.platform.LocalContext.current)
    DetailScreen("🤝 OUR PROMISES", "How we treat you", "Short and plain. The full text is in the Privacy Policy and Terms.", PurplePrimary, onBack) {
        Block("🔒 Your data", listOf(
            "We do not sell your personal information. There are no ad networks in HolySteps.") + promise + listOf(
            "We don't keep a log of when or where you open the app, and we don't keep your network address with your account. For fraud checks we keep, for 30 days and under a coded ID, when your account last checked in and the phones it was used on.",
            "Your mood check-ins stay on your phone. Your journal and prayers are only copied off it if you turn on backup.",
            "Backup is encrypted with a recovery code only you hold. We can't open it and we can't recover the code for you.",
            "Sharing your cycle with your partner sends only your phase dates, never symptoms, notes or moods. You choose how long the code works.",
            "Turn backup off and it's deleted."
        )) { Link("Read the Privacy Policy") { onNavigate("legal/privacy") } }
        Block("💳 Paying", listOf(
            "Most of HolySteps is free for good. Safety help, including crisis help and the mood check, is always free.",
            "Plans renew each month or year until you cancel. The price you see is the price you pay.",
            "If a plan is going to end, we tell you three days before, not after."
        )) { Link("See plans") { onNavigate("pricing") } }
        Block("🚪 Leaving", listOf(
            "Cancel any time at holysteps.org/manage. You keep your plan until the end of the time you've paid for.",
            "Subscribed through Google Play? Cancel it in Google Play.",
            "New phone? Restore from Backup & restore with your recovery code."
        )) { Link("Backup & restore") { onNavigate("backup") } }
        Spacer(Modifier.height(80.dp))
    }
}

@Composable
private fun Block(title: String, lines: List<String>, footer: @Composable () -> Unit) {
    GlassCard(Modifier.padding(horizontal = 20.dp, vertical = 6.dp).fillMaxWidth()) {
        Text(title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        lines.forEach { Text("• $it", color = TextMuted, fontSize = 13.sp, lineHeight = 19.sp, modifier = Modifier.padding(bottom = 6.dp)) }
        footer()
    }
}

@Composable
private fun Link(label: String, onClick: () -> Unit) {
    Text(label + " ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(onClick = onClick).padding(top = 4.dp))
}
