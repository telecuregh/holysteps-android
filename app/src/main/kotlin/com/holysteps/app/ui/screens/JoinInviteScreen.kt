package com.holysteps.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.data.InvitePrefill
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch

/** Opened from an invite link or a QR scanned with the phone's camera. Says what the invite is for and joins only
 *  when the person taps Join, so a link alone never adds anyone to anything. */
@Composable
fun JoinInviteScreen(viewModel: AppViewModel, state: AppState, code: String, kind: String, onDone: (String) -> Unit, onBack: () -> Unit) {
    val invite = remember(code, kind) { InviteLinks.validate(code, kind) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val (what, emoji) = when (invite?.kind) {
        "FAITH" -> "a faith league" to "🏆"
        "RELAY" -> "a family faith relay" to "🔥"
        "LINK" -> "partner coaching" to "💞"
        "CIRCLE" -> "a cycle circle" to "💗"
        "HABIT" -> "a habit circle" to "🤝"
        "PAIR" -> "an accountability partnership" to "🛡️"
        "READ" -> "a Bible reading group" to "📖"
        "CHURCH" -> "a church" to "⛪"
        "safety" -> "a safety circle" to "🧭"
        "baby" -> "a shared baby log" to "👶"
        else -> "" to "✉️"
    }

    fun join(i: InviteLinks.Invite) {
        when (i.kind) {
            "FAITH" -> { viewModel.joinFaithLeagueByCode(i.code); onDone("faith_leagues") }
            "RELAY" -> { viewModel.joinFamilyRelayByCode(i.code); onDone("family_relay") }
            "LINK" -> { viewModel.acceptPartnerLinkByCode(i.code); onDone("partner_coaching") }
            "CIRCLE" -> { viewModel.joinCycleCircleByCode(i.code); onDone("cycle_circles") }
            "HABIT" -> { viewModel.joinHabitCircle(i.code); onDone("habit_circles") }
            "READ" -> { busy = true; scope.launch { val id = viewModel.joinReadingGroupByCode(i.code); busy = false; onDone(if (id != null) "reading_together/$id" else "reading_together") } }
            "CHURCH" -> { busy = true; scope.launch { val id = viewModel.joinChurchByCode(i.code); busy = false; onDone(if (id != null) "church/$id" else "church") } }
            // These ask for a little more (your name, or a confirmation) on their own screens; the code is filled in there.
            "PAIR" -> { InvitePrefill.put(i); onDone("freedom_partner") }
            "safety" -> { InvitePrefill.put(i); onDone("safety") }
            "baby" -> { InvitePrefill.put(i); onDone("baby") }
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(emoji, fontSize = 52.sp)
        Spacer(Modifier.height(12.dp))
        if (invite == null) {
            Text("This invite link isn't complete", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Text("Ask the person who invited you to send it again.", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(20.dp))
            TextButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Back", color = PurpleText) }
            return@Column
        }
        Text("You're invited to ${com.holysteps.app.i18n.tr(what)}", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(invite.code, color = TextSecondary, fontSize = 15.sp, fontFamily = FontFamily.Monospace,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(NeutralOverlay(0.08f)).padding(horizontal = 14.dp, vertical = 8.dp))
        Spacer(Modifier.height(8.dp))
        Text("Only join if you know who sent this.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
        // Groups that walk together: say up front if this phone can't count the steps.
        if (invite.kind == "FAITH" || invite.kind == "HABIT") {
            Spacer(Modifier.height(14.dp))
            com.holysteps.app.ui.components.StepTrackingNotice(state, onNavigate = onDone, forGroup = true)
        }
        Spacer(Modifier.height(22.dp))
        Button(onClick = { if (!busy) join(invite) }, enabled = !busy, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PurplePrimary)) {
            Text(if (busy) "Joining…" else "Join", fontWeight = FontWeight.Bold, color = androidx.compose.ui.graphics.Color.White)
        }
        TextButton(onClick = onBack, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) { Text("Not now", color = TextMuted) }
    }
}
