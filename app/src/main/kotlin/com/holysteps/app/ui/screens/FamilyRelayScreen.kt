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
import androidx.compose.ui.graphics.Brush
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
 * Household step-and-faith relay — one baton, passed member to member. A
 * premium feature (PaywallReason.FAMILY_RELAY): see
 * AppViewModel.createFamilyRelay()/joinFamilyRelayByCode()/passBaton().
 */
@Composable
fun FamilyRelayScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val relay by viewModel.familyRelay.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
            Column {
                Text("🔥 FAMILY FAITH RELAY", color = Color(0xFFFB923C).readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("One baton, passed daily", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        val doc = relay.doc
        if (doc == null) {
            if (relay.loading) {
                if (state.isOffline) {
                    OfflineEmptyState(text = "You're offline. Your family relay will load once you're back online.")
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFFB923C)) }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text("🔥", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("No relay yet", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Start a relay for your household, or join one with an invite code.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showJoin = true }, colors = ButtonDefaults.buttonColors(containerColor = SolidSurface)) { Text("Join with code") }
                        Button(onClick = { showCreate = true }, enabled = state.user.canUse(Feature.FAMILY_RELAY),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFB923C))) {
                            Text(if (state.user.canUse(Feature.FAMILY_RELAY)) "Start a relay" else "Start a relay  " + Feature.FAMILY_RELAY.lockLabel())
                        }
                    }
                    if (!state.user.canUse(Feature.FAMILY_RELAY)) {
                        Spacer(Modifier.height(10.dp))
                        Text("Joining with a code is free. Starting a relay needs a paid plan.", color = TextSubtle, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
            }
        } else {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 100.dp)) {
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        glow = HarmonyRingCycle,
                        warm = true
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Text("🔥 ${relay.doc?.streakDays ?: 0}", color = TextPrimary, fontSize = 36.sp, fontWeight = FontWeight.Light)
                            Text("day streak", color = HarmonyAccent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    Box(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                            .background(BgSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        InviteCodeRow(code = doc.inviteCode, label = "Invite code")
                    }
                    if (doc.createdBy == state.firebaseUid && doc.memberUids.size > 1) ManageMembersButton(
                        members = doc.memberUids.mapIndexed { i, u -> u to doc.memberNames.getOrElse(i) { "" } }, myUid = state.firebaseUid,
                        onRemove = { viewModel.removeGroupMember("familyRelay", relay.familyId, it) }
                    )
                    Spacer(Modifier.height(12.dp))
                    LiveRoomsCard(
                        group = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.FAMILY, relay.familyId, doc.name.ifBlank { "your family" }, doc.createdBy, movedFrom = com.holysteps.app.data.SealedKeys.str(androidx.compose.ui.platform.LocalContext.current, "movedFrom:${relay.familyId}")),
                        state = state,
                        onOpenRoom = { viewModel.openRoute("live_room") },
                        onUpgrade = { viewModel.showPaywall(PaywallReason.LIVE_ROOMS) }
                    )
                    Spacer(Modifier.height(16.dp))

                    if (relay.isMyTurn) {
                        GlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            glow = HarmonyGoldButton
                        ) {
                            Column {
                                Text("It's your turn with the baton 🕯️", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(Modifier.height(4.dp))
                                // A live checklist, so it's clear what's left before the baton can go on.
                                val checks = remember(state.prayerDone, state.bibleReadToday, state.todaySteps) { viewModel.relayChecklist() }
                                val ready = relay.isMyTurn && checks.all { it.second }
                                Text(if (ready) "Prayer, Bible reading, and steps are done — pass it on!" else "Finish these today to pass it on:",
                                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                                Spacer(Modifier.height(6.dp))
                                checks.forEach { (label, done) ->
                                    Text((if (done) "✅  " else "⬜  ") + com.holysteps.app.i18n.tr(label), color = if (done) TextPrimary else TextMuted, fontSize = 13.sp,
                                        modifier = Modifier.padding(vertical = 3.dp))
                                }
                                Spacer(Modifier.height(12.dp))
                                var confirmPass by remember { mutableStateOf(false) }
                                if (confirmPass) AlertDialog(
                                    onDismissRequest = { confirmPass = false },
                                    title = { Text("Pass the baton?") },
                                    text = { Text("It goes to the next person in the family right away, and it can't be taken back.") },
                                    confirmButton = { TextButton(onClick = { confirmPass = false; viewModel.passBaton() }) { Text("Pass it on") } },
                                    dismissButton = { TextButton(onClick = { confirmPass = false }) { Text("Cancel") } })
                                Button(
                                    onClick = { confirmPass = true },
                                    colors = ButtonDefaults.buttonColors(containerColor = if (ready) Color(0xFFFB923C) else Color(0xFF2D2140)),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) { Text("Pass the Baton", fontWeight = FontWeight.Bold, color = Color.White) }
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                    }

                    Text("Baton order", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                }
                items(doc.memberUids.indices.toList()) { i ->
                    val holding = i == doc.currentHolderIndex.mod(doc.memberUids.size.coerceAtLeast(1))
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (holding) Color(0xFFFB923C).copy(alpha = 0.15f) else BgSurface)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (holding) "🕯️" else "👤", fontSize = 16.sp)
                        Spacer(Modifier.width(10.dp))
                        Text(doc.memberNames.getOrElse(i) { "Member" }, color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        if (holding) Text("Holding", color = Color(0xFFFB923C).readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                item { Spacer(Modifier.height(16.dp)); Text("Recent passes", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Spacer(Modifier.height(8.dp)) }
                items(relay.recentLog) { log ->
                    val time = remember(log.passedAt) { SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(log.passedAt)) }
                    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("•", color = TextSubtle, fontSize = 12.sp)
                        Spacer(Modifier.width(8.dp))
                        Text("${log.displayName} passed it on", color = TextSecondary, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        Text(time, color = TextSubtle, fontSize = 11.sp)
                    }
                }
                if (doc.createdBy != state.firebaseUid && state.firebaseUid.isNotBlank()) item(key = "leave") {
                    var confirm by remember { mutableStateOf(false) }
                    TextButton(onClick = { confirm = true }, modifier = Modifier.padding(top = 12.dp).defaultMinSize(minHeight = 48.dp)) { Text("Leave this relay", color = TextMuted, fontSize = 13.sp) }
                    if (confirm) AlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text("Leave this relay?") },
                        text = { Text("The baton keeps going with the rest of your family. You can join again with the code.") },
                        confirmButton = { TextButton(onClick = { confirm = false; viewModel.leaveFamilyRelay() }) { Text("Leave", color = Warning) } },
                        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Stay") } }
                    )
                }
            }
        }
    }

    if (showCreate) {
        CreateNamedGroupDialog(
            title = "Start a relay", label = "Family name (optional)", placeholder = "Our Family",
            onCreate = { name -> viewModel.createFamilyRelay(name); showCreate = false },
            onDismiss = { showCreate = false }
        )
    }
    if (showJoin) {
        JoinByCodeDialog(
            title = "Join a relay",
            onJoin = { code -> viewModel.joinFamilyRelayByCode(code); showJoin = false },
            onDismiss = { showJoin = false }
        )
    }
}

@Composable
private fun RelayLockedBody(onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("🔥", fontSize = 56.sp)
        Spacer(Modifier.height(16.dp))
        Text("Keep the household accountable", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            "One shared baton, passed between family members each day they pray, read, and move.",
            color = TextMuted, fontSize = 14.sp, lineHeight = 20.sp, textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onUnlock,
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Get the Faith plan", color = onAccent(GoldPrimary), fontWeight = FontWeight.Bold) }
    }
}

@Composable
fun CreateNamedGroupDialog(title: String, label: String, placeholder: String, onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            OutlinedTextField(modifier = Modifier.focusOnOpen(), 
                value = name, onValueChange = { name = it },
                label = { Text(label) },
                placeholder = { Text(placeholder, color = TextSubtle) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                    focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                )
            )
        },
        confirmButton = { TextButton(onClick = { onCreate(name) }) { Text("Create", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}
