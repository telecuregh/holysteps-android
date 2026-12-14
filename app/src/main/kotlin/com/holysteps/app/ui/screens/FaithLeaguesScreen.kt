package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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

/**
 * Real small-group / family / church leaderboards with a rotating weekly MVP.
 * Unlike Leagues (random cohort), every member here is someone the user
 * actually invited — scoring is built from real prayer-consistency and
 * acts-of-service counts synced from local state (see
 * AppViewModel.syncFaithLeagueProgress).
 */
@Composable
fun FaithLeaguesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val faithLeagues by viewModel.faithLeagues.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    // Starting a group comes with any plan; joining one is free.
    val canStart = state.user.canUse(Feature.CREATE_GROUP)
    val startGroup: () -> Unit = { if (canStart) showCreate = true }
    var showJoin by remember { mutableStateOf(false) }
    var showMission by remember { mutableStateOf(false) }
    // Which group is open (null: the list of groups). A group just created or joined opens by itself.
    var openedId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var openNext by remember { mutableStateOf(false) }
    LaunchedEffect(faithLeagues.selectedGroupId) { if (openNext && faithLeagues.selectedGroupId.isNotBlank()) { openedId = faithLeagues.selectedGroupId; openNext = false } }
    if (openedId != null && faithLeagues.myGroups.none { it.id == openedId } && !faithLeagues.loading) openedId = null
    androidx.activity.compose.BackHandler(enabled = openedId != null) { openedId = null }
    val openedName = faithLeagues.myGroups.firstOrNull { it.id == openedId }?.name
    var confirmEnd by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (openedId != null) openedId = null else onBack() }) { Icon(Icons.Default.ArrowBack, "Back", tint = TextMuted) }
            Column(Modifier.weight(1f)) {
                Text("👥 GROUPS", color = PurpleText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(if (openedId != null) openedName?.ifBlank { null } ?: "Your group" else "Your groups", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (openedId == null) {
                TextButton(onClick = { showJoin = true }) { Text("Join", color = PurpleText, fontSize = 13.sp) }
                TextButton(onClick = startGroup, enabled = canStart) { Text(if (canStart) "+ New" else Feature.CREATE_GROUP.lockLabel(), color = if (canStart) GoldText else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        if (faithLeagues.myGroups.isEmpty()) {
            if (faithLeagues.loading) {
                if (state.isOffline) {
                    OfflineEmptyState(text = "You're offline. Your groups will load once you're back online.")
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurplePrimary) }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text("🤝", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("No groups yet", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Create a group with any name, then invite people with a link, a QR code or the code. Or join one you were invited to.",
                        color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showJoin = true }, colors = ButtonDefaults.buttonColors(containerColor = SolidSurface)) {
                            Text("Join with code")
                        }
                        Button(onClick = startGroup, enabled = canStart, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                            Text(if (canStart) "Create a group" else "Create a group  " + Feature.CREATE_GROUP.lockLabel(), color = if (canStart) HarmonyOnGold else TextMuted, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        } else {
            if (openedId == null) {
                // The list of this person's groups: each by its name, tapped to go in.
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(faithLeagues.myGroups, key = { it.id }) { g ->
                        val type = try { FaithLeagueType.valueOf(g.type) } catch (_: Exception) { FaithLeagueType.SMALL_GROUP }
                        GlassCard(Modifier.fillMaxWidth().clickable { viewModel.selectFaithLeague(g.id); openedId = g.id }, glow = HarmonyRingFaith) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("👥", fontSize = 26.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(g.name.ifBlank { "Our group" }, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text("${g.memberCount} member${if (g.memberCount == 1) "" else "s"}", color = TextMuted, fontSize = 12.sp)
                                }
                                Text("Open ›", color = PurpleText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            } else {
            val doc = faithLeagues.doc
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (doc != null) {
                    // Invite: share the link, show the QR code, or send the code.
                    item(key = "invite") {
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text("Invite people", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text("Share the link, let them scan the QR code, or send them the code.", color = TextMuted, fontSize = 12.sp, lineHeight = 16.sp)
                            Spacer(Modifier.height(8.dp))
                            InviteCodeRow(code = doc.inviteCode, label = "Code")
                            if (doc.createdBy == state.firebaseUid && doc.memberUids.size > 1) ManageMembersButton(
                                members = doc.memberUids.map { u -> u to "" }, myUid = state.firebaseUid,
                                onRemove = { viewModel.removeGroupMember("faithLeague", faithLeagues.selectedGroupId, it) }
                            )
                        }
                    }
                    if (faithLeagues.selectedGroupId.isNotBlank()) item(key = "mission_${faithLeagues.selectedGroupId}") {
                        // While the group is on screen, the person's steps reach the mission right away (every ~500 steps).
                        LaunchedEffect(faithLeagues.selectedGroupId, doc.missionStart, state.todaySteps / 500) {
                            if (doc.missionStart.isNotBlank()) viewModel.syncMissionSteps(faithLeagues.selectedGroupId, doc)
                        }
                        MissionCard(doc, faithLeagues.missionSteps, state, onSet = { showMission = true }, onEnd = { confirmEnd = true }, onNavigate = onNavigate)
                    }
                    // Members: everyone in the group, by the name they use in the app.
                    item(key = "members") {
                        val names = remember(faithLeagues.missionSteps, faithLeagues.standings) {
                            faithLeagues.missionSteps.associate { it.first to it.second.displayName } + faithLeagues.standings.associate { it.uid to it.stat.displayName }
                        }
                        val stand = remember(doc, faithLeagues.missionSteps) { com.holysteps.app.data.Missions.standings(doc, faithLeagues.missionSteps, state.firebaseUid).associateBy { it.uid } }
                        val clock by androidx.compose.runtime.produceState(System.currentTimeMillis()) {
                            while (true) { kotlinx.coroutines.delay(20_000); value = System.currentTimeMillis() }
                        }
                        val unit = state.user.distanceUnit
                        GlassCard(Modifier.fillMaxWidth()) {
                            Text("Members · ${doc.memberUids.size}", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            doc.memberUids.sortedWith(compareBy({ it != state.firebaseUid }, { it != doc.createdBy })).forEach { uid ->
                                val name = names[uid]?.ifBlank { null } ?: if (uid == state.firebaseUid) state.firebaseDisplayName.ifBlank { "You" } else "Member"
                                val tag = listOfNotNull(if (uid == state.firebaseUid) "you" else null, if (uid == doc.createdBy) "started the group" else null).joinToString(" · ")
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).background(NeutralOverlay(0.12f)), contentAlignment = Alignment.Center) {
                                        Text(name.take(1).uppercase(), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Text(name, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Column(horizontalAlignment = Alignment.End) {
                                        val walking = (faithLeagues.walkingNow[uid] ?: 0L) > clock - 150_000
                                        if (walking) Text("🚶 Walking now", color = MissionGreen.readable(), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        else if (doc.missionStart.isNotBlank()) {
                                            val km = if (uid == state.firebaseUid) com.holysteps.app.data.Missions.stepsSince(doc.missionStart, state.groupStepHistory, 0, todayString()) * STEP_LENGTH_KM
                                                else stand[uid]?.km ?: 0.0
                                            Text("${unit.valueText(km)} ${unit.short}", color = TextSecondary, fontSize = 12.sp)
                                        }
                                        if (tag.isNotEmpty()) Text(tag, color = TextSubtle, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }
                    if (faithLeagues.selectedGroupId.isNotBlank()) item(key = "live_${faithLeagues.selectedGroupId}") {
                        LiveRoomsCard(
                            group = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.FAITH, faithLeagues.selectedGroupId, doc.name.ifBlank { "your group" }, doc.createdBy, movedFrom = com.holysteps.app.data.SealedKeys.str(androidx.compose.ui.platform.LocalContext.current, "movedFrom:${faithLeagues.selectedGroupId}")),
                            state = state,
                            onOpenRoom = { viewModel.openRoute("live_room") },
                            onUpgrade = { viewModel.showPaywall(PaywallReason.LIVE_ROOMS) }
                        )
                    }
                } else {
                    item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurplePrimary) } }
                }
                if (doc != null && doc.createdBy != state.firebaseUid && state.firebaseUid.isNotBlank()) item(key = "leave") {
                    var confirm by remember { mutableStateOf(false) }
                    TextButton(onClick = { confirm = true }, modifier = Modifier.padding(top = 12.dp).defaultMinSize(minHeight = 48.dp)) { Text("Leave this group", color = TextMuted, fontSize = 13.sp) }
                    if (confirm) AlertDialog(
                        onDismissRequest = { confirm = false },
                        title = { Text("Leave this group?") },
                        text = { Text("Your steps are taken out of the group's goal. You can join again with the code.") },
                        confirmButton = { TextButton(onClick = { confirm = false; viewModel.leaveFaithLeague() }) { Text("Leave", color = Warning) } },
                        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Stay") } }
                    )
                }
                item { Spacer(Modifier.height(80.dp)) }
            }
            }
        }
    }

    if (showCreate) {
        CreateFaithLeagueDialog(
            onCreate = { name, type -> openNext = true; viewModel.createFaithLeague(name, type); showCreate = false },
            onDismiss = { showCreate = false }
        )
    }
    val missionDoc = faithLeagues.doc
    if (showMission && missionDoc != null) {
        SetMissionDialog(missionDoc, state.user.distanceUnit,
            onSave = { name, km, why -> viewModel.setFaithLeagueMission(name, km, why); showMission = false },
            onDismiss = { showMission = false })
    }
    if (confirmEnd) {
        AlertDialog(
            onDismissRequest = { confirmEnd = false },
            title = { Text("End this walking goal?") },
            text = { Text("The group's total for it won't be shown anymore. You can set a new goal any time.") },
            confirmButton = { TextButton(onClick = { viewModel.setFaithLeagueMission("", 0, ""); confirmEnd = false }) { Text("End it") } },
            dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep it") } }
        )
    }
    if (showJoin) {
        JoinByCodeDialog(
            title = "Join a group",
            onJoin = { code -> openNext = true; viewModel.joinFaithLeagueByCode(code); showJoin = false },
            onDismiss = { showJoin = false }
        )
    }
}

/** What the group did together this week: totals only, so no one's prayer life is ranked or on display. */
@Composable
private fun GroupWeekCard(standings: List<FaithLeagueStanding>, memberCount: Int) {
    val prayed = standings.sumOf { it.stat.prayerCount }
    val service = standings.sumOf { it.stat.serviceActs }
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
        Text("🙏 Together this week", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column { Text("$prayed", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp); Text("days of prayer", color = TextMuted, fontSize = 11.sp) }
            Column { Text("$service", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp); Text("acts of service", color = TextMuted, fontSize = 11.sp) }
            Column { Text("$memberCount", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp); Text(if (memberCount == 1) "member" else "members", color = TextMuted, fontSize = 11.sp) }
        }
        if (prayed + service == 0) Text("Pray, read, or log an act of service and it adds to the group's week.", color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
    }
}

/** This person's own week, shown only to them. */
@Composable
private fun MyWeekCard(me: FaithLeagueStanding) {
    Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(14.dp)).background(PurplePrimary.copy(alpha = 0.14f)).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text("🔒", fontSize = 14.sp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text("Your week", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text("${me.stat.prayerCount} days prayed · ${me.stat.serviceActs} acts of service · only you see this", color = TextMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun FaithLeagueMemberRow(standing: FaithLeagueStanding) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(standing.stat.displayName.ifBlank { "Believer" } + if (standing.isSelf) " (You)" else "", color = TextPrimary, fontSize = 14.sp)
            // Someone's own numbers only when they chose to share them.
            if (standing.stat.shared && !standing.isSelf)
                Text("${standing.stat.prayerCount} days prayed · ${standing.stat.serviceActs} acts of service", color = TextMuted, fontSize = 11.sp)
        }
        if (standing.stat.totalScore > 0) Text("✓ active this week", color = GreenText, fontSize = 11.sp)
    }
}

@Composable
private fun CreateFaithLeagueDialog(onCreate: (String, FaithLeagueType) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Create a group", color = TextPrimary) },
        text = {
            OutlinedTextField(modifier = Modifier.focusOnOpen(),
                value = name, onValueChange = { name = it.take(60) },
                label = { Text("Group name") }, placeholder = { Text("Like: Morning Walkers") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                    focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                )
            )
        },
        confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = { onCreate(name.trim(), FaithLeagueType.SMALL_GROUP) }) { Text("Create", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
fun JoinByCodeDialog(title: String, onJoin: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text(title, color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(modifier = Modifier.focusOnOpen(), 
                    value = code, onValueChange = { code = it.uppercase() },
                    label = { Text("Invite code") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
                TextButton(onClick = { showScanner = true }) { Text("Scan QR code instead", color = PurpleText, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = { if (code.isNotBlank()) onJoin(code.trim()) }) { Text("Join", color = PurpleText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
    if (showScanner) {
        QrScannerDialog(
            onResult = { scanned -> code = scanned.uppercase(); showScanner = false },
            onDismiss = { showScanner = false }
        )
    }
}
