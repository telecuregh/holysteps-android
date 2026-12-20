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
 * Plain-language promises: how paying works, and how to leave. The privacy explanation lives on the privacy
 * page only; this screen only links to it. Add a line only when the app really does it.
 */
@Composable
fun TrustScreen(onNavigate: (String) -> Unit, onBack: () -> Unit) {

    DetailScreen("🤝 OUR PROMISES", "How we treat you", "Short and plain. The full text is in the Privacy Policy and Terms.", PurplePrimary, onBack) {
        Block("🔒 Privacy", emptyList()) { Link("Read the Privacy Policy") { onNavigate("legal/privacy") } }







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
