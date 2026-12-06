package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Active Partner Coaching — consent-based daily "how to support her" tips.
 * Privacy-critical design: every tip is generated on HER device from HER
 * local cycle state (see AppViewModel.generateAndShareTodayTip/buildPartnerTip)
 * — raw symptoms, mood, or dates are never written anywhere. She controls the
 * link's status (pause/revoke) at every moment via setPartnerLinkStatus().
 */
@Composable
fun PartnerCoachingScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val coaching by viewModel.partnerCoaching.collectAsState()
    var showJoin by remember { mutableStateOf(false) }
    val doc = coaching.doc
    // Never spin forever: (re)start the listener for this account, and after a while offer a way out.
    LaunchedEffect(state.firebaseUid) { viewModel.loadMyPartnerLinks() }
    var slow by remember { mutableStateOf(false) }
    LaunchedEffect(coaching.loading) { slow = false; if (coaching.loading) { kotlinx.coroutines.delay(10_000); slow = true } }

    LaunchedEffect(doc?.status, state.cyclePhase, state.symptomsToday) {
        if (coaching.isOwner && doc?.status == PartnerLinkStatus.ACTIVE.name) {
            viewModel.generateAndShareTodayTip()
        }
    }

    // Tapping "Invite my partner" opens the system share sheet as soon as the invite is ready, so she can send it via
    // WhatsApp, Messages, email — any app. She can also re-share later from the code card.
    val shareCtx = androidx.compose.ui.platform.LocalContext.current
    var autoShare by remember { mutableStateOf(false) }
    LaunchedEffect(autoShare, doc?.status, doc?.inviteCode) {
        val d = doc
        if (autoShare && d != null && d.status == PartnerLinkStatus.PENDING.name && d.inviteCode.isNotBlank()) {
            val code = com.holysteps.app.data.PairKeys.secret(shareCtx, coaching.linkId)?.let { com.holysteps.app.data.PairCrypto.invite(d.inviteCode, it) } ?: d.inviteCode
            com.holysteps.app.ui.components.InviteShare.send(shareCtx, "Share invite", com.holysteps.app.ui.components.inviteShareText(code), code)
            autoShare = false
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) { Icon(Icons.Default.ArrowBack, "Back", tint = TextMuted) }
            Column {
                Text("💞 PARTNER COACHING", color = Color(0xFFF472B6).readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Support, without the data", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        if (doc == null) {
            if (coaching.loading) {
                if (state.isOffline) {
                    OfflineEmptyState(text = "You're offline. This will load once you're back online.")
                } else {
                    Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = Color(0xFFF472B6))
                        if (slow) {
                            Spacer(Modifier.height(16.dp))
                            Text(if (state.firebaseUid.isBlank()) "Still connecting to HolySteps…" else "This is taking longer than usual.",
                                color = TextMuted, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            TextButton(onClick = { slow = false; viewModel.loadMyPartnerLinks(force = true) }, modifier = Modifier.defaultMinSize(minHeight = 48.dp)) {
                                Text("Try again", color = Color(0xFFF472B6).readable(), fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text("💞", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        if (state.user.gender == UserGender.FEMALE) "Invite your partner in" else "Connect with your partner",
                        color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "She shares a daily tip on how to support her — never her raw symptoms, mood, or dates. She can pause or revoke it anytime.",
                        color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 18.sp
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TextButton(onClick = { showJoin = true }) { Text("I have a code", color = PurpleText) }
                        if (state.user.gender == UserGender.FEMALE) {
                            Button(onClick = { autoShare = true; viewModel.createPartnerLink() }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF472B6))) {
                                Text("Invite my partner")
                            }
                        }
                    }
                    if (!state.user.canUse(Feature.PARTNER_COACHING)) {
                        Spacer(Modifier.height(10.dp))
                        Text(if (state.user.gender == UserGender.FEMALE) "Entering a partner's code is free. Inviting your partner needs a paid plan."
                            else "Entering her code is free.", color = TextSubtle, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        } else if (coaching.isOwner) {
            OwnerBody(viewModel = viewModel, doc = doc, sharePredictions = state.partnerSharePredictions, linkId = coaching.linkId)
        } else {
            PartnerBody(coaching = coaching)
        }
    }

    if (showJoin) {
        JoinByCodeDialog(
            title = "Enter her invite code",
            onJoin = { code -> viewModel.acceptPartnerLinkByCode(code); showJoin = false },
            onDismiss = { showJoin = false }
        )
    }
}

@Composable
private fun OwnerBody(viewModel: AppViewModel, doc: PartnerLinkDoc, sharePredictions: Boolean, linkId: String) {
    val statusLabel = when (doc.status) {
        PartnerLinkStatus.PENDING.name -> "Waiting for your partner to enter the code"
        PartnerLinkStatus.ACCEPTED.name -> "Someone entered your code"
        PartnerLinkStatus.ACTIVE.name -> "Sharing is active"
        PartnerLinkStatus.PAUSED.name -> "Sharing is paused"
        else -> "Revoked"
    }
    val statusColor = when (doc.status) {
        PartnerLinkStatus.ACTIVE.name -> GreenLight
        PartnerLinkStatus.PAUSED.name -> GoldLight
        else -> TextMuted
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                .background(BgSurface).border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp))
                .padding(14.dp)
        ) {
            Column {
                Text(statusLabel, color = statusColor.readable(), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (doc.status == PartnerLinkStatus.PENDING.name) {
                    Spacer(Modifier.height(6.dp))
                    InviteCodeRow(code = com.holysteps.app.data.PairKeys.secret(androidx.compose.ui.platform.LocalContext.current, linkId)?.let { com.holysteps.app.data.PairCrypto.invite(doc.inviteCode, it) } ?: doc.inviteCode, label = "Share code")
                } else if (doc.status == PartnerLinkStatus.ACCEPTED.name) {
                    // She confirms who joined before anything is shared, so a code that reached the wrong person shares nothing.
                    Spacer(Modifier.height(6.dp))
                    Text("${doc.partnerName.ifBlank { "Someone" }} entered your code. Is this your partner? Nothing is shared until you allow it.",
                        color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = { viewModel.setPartnerLinkStatus(PartnerLinkStatus.ACTIVE) }) { Text("Yes, allow", color = GreenText) }
                        OutlinedButton(onClick = { viewModel.setPartnerLinkStatus(PartnerLinkStatus.REVOKED) }) { Text("Not my partner", color = Warning) }
                    }
                } else if (doc.partnerName.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text("Connected with ${doc.partnerName}", color = TextMuted, fontSize = 12.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (doc.status == PartnerLinkStatus.ACTIVE.name) {
                OutlinedButton(onClick = { viewModel.setPartnerLinkStatus(PartnerLinkStatus.PAUSED) }) { Text("Pause sharing", color = GoldText) }
            } else if (doc.status == PartnerLinkStatus.PAUSED.name) {
                OutlinedButton(onClick = { viewModel.setPartnerLinkStatus(PartnerLinkStatus.ACTIVE) }) { Text("Resume sharing", color = GreenText) }
            }
            if (doc.status != PartnerLinkStatus.REVOKED.name) {
                OutlinedButton(onClick = { viewModel.setPartnerLinkStatus(PartnerLinkStatus.REVOKED) }) { Text("Revoke", color = Warning) }
            }
        }

        Spacer(Modifier.height(14.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Share my predictions", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                Text("Read-only: days until your period, today's fertility level, or your pregnancy week.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
            }
            Switch(checked = sharePredictions, onCheckedChange = { viewModel.setPartnerSharePredictions(it) })
        }
        Spacer(Modifier.height(16.dp))
        Text(
            "Only a short supportive note and a general phase label are sent, plus your predictions if you turn that on. Never your symptoms, mood, or exact dates.",
            color = TextSubtle, fontSize = 11.sp, lineHeight = 16.sp
        )
    }
}

@Composable
private fun PartnerBody(coaching: PartnerCoachingUiState) {
    if (coaching.doc?.status == PartnerLinkStatus.ACCEPTED.name) {
        Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
            Text("Code accepted. Waiting for her to confirm it's you. Tips start once she does.", color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center)
        }
        return
    }
    val tip = coaching.todayTip
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp)) {
        item {
            if (tip != null) {
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(Color(0xFF1E0A3C)).border(1.dp, Color(0xFFF472B6).copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                        .padding(18.dp)
                ) {
                    Column {
                        Text("Today's tip 💞", color = Color(0xFFF472B6).readable(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(tip.tipText, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp)
                        if (tip.sharePredictions) {
                            Spacer(Modifier.height(10.dp))
                            val lines = listOfNotNull(
                                tip.daysToPeriod.takeIf { it >= 0 }?.let { if (it == 0) "🌹 Her period is due about today" else "🌹 Period in about $it day${if (it == 1) "" else "s"}" },
                                tip.fertileLevel.takeIf { it.isNotBlank() && it != "LOW" }?.let { "🌿 Fertility today: ${it.lowercase().replaceFirstChar { c -> c.uppercase() }}" },
                                tip.pregnancyWeek.takeIf { it > 0 }?.let { "🤰 Week $it of pregnancy: baby is about the size of ${com.holysteps.app.data.CycleSigns.week(it).size}" }
                            )
                            lines.forEach { Text(it, color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(vertical = 1.dp)) }
                        }
                    }
                }
            } else {
                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    Text("No tip yet today — check back soon.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("Recent tips", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
        }
        items(coaching.tipHistory.filter { it != tip }) { t ->
            val time = remember(t.generatedAt) { SimpleDateFormat("MMM d", Locale.US).format(Date(t.generatedAt)) }
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(t.tipText, color = TextSecondary, fontSize = 12.sp, lineHeight = 17.sp)
                }
                Text(time, color = TextSubtle, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun PartnerLockedBody(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("💞", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text("Support her, without the details", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "A short daily tip on how to show up for her — she stays fully in control of what's shared.",
            color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("See the plans", color = onAccent(GoldPrimary), fontWeight = FontWeight.Bold) }
    }
}
