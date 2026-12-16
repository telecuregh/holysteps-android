package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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

/**
 * Random-cohort weekly step/active-day league — Duolingo-style promotion and
 * relegation. Real Firestore-backed data: the standings below are other real
 * users' weekly totals, not a simulation, and tier rollover actually happens
 * once a week boundary passes (see AppViewModel.loadLeague()).
 */
@Composable
fun LeaguesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit) {
    val leagues by viewModel.leagues.collectAsState()
    val faith = com.holysteps.app.data.fitnessFaithFull(state)   // Faith in Fitness: faith tier names only at Full

    LaunchedEffect(Unit) { viewModel.syncLeagueProgress() }
    LaunchedEffect(state.todaySteps) { viewModel.syncLeagueProgress() }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
            Column {
                Text("🏆 LEAGUES", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(leagueTierName(leagues.tier, faith) + " League", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        }
        // Leagues are opt-in (LeagueConsent): nothing is sent until the person joins here.
        if (!leagues.joined) {
            LeagueJoinCard(leagues.nickname, onJoin = { showName -> viewModel.joinLeague(showName) }, onNotNow = onBack)
            return
        }
        // Someone who was already playing before leagues were opt-in keeps their place and is asked once.
        if (leagues.askKeep) LeagueKeepCard(leagues.nickname, onKeep = { viewModel.joinLeague(showName = false) }, onLeave = { viewModel.leaveLeague() })
        // The whole ladder, lowest to highest, with this week's place on it.
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            (6 downTo 1).forEach { t ->
                val here = t == leagues.tier
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(10.dp))
                        .background(if (here) GoldPrimary.copy(alpha = 0.22f) else BgSurface)
                        .border(if (here) 1.5.dp else 0.dp, if (here) GoldPrimary else Color.Transparent, RoundedCornerShape(10.dp))
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(leagueTierShort(t, faith), color = if (here) TextPrimary else TextMuted, fontSize = 11.sp,
                        fontWeight = if (here) FontWeight.Bold else FontWeight.Normal, maxLines = 1)
                }
            }
        }
        if (faith) Text(
            "\"The righteous shall flourish like the palm tree: he shall grow like a cedar in Lebanon.\" Psalm 92:12",
            color = TextMuted, fontSize = 11.sp, lineHeight = 15.sp,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
        )

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        if (leagues.lastResult.isNotBlank()) {
            GlassCard(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).fillMaxWidth()
                    .clickable { viewModel.dismissLeagueResult() },
                glow = HarmonyGoldButton,
                warm = true
            ) {
                Text(leagues.lastResult, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        if (leagues.loading) {
            if (state.isOffline) {
                OfflineEmptyState(text = "You're offline. Your league will load once you're back online.")
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = GoldPrimary)
                }
            }
            return
        }

        if (leagues.standings.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "Finding your league…\nCome back in a moment.",
                    color = TextMuted, fontSize = 14.sp, textAlign = TextAlign.Center
                )
            }
            return
        }

        Text(
            "Top ${LEAGUE_PROMOTE_COUNT} move up, bottom ${LEAGUE_DEMOTE_COUNT} move down when the week resets Monday.",
            color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
        )

        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            itemsIndexed(leagues.standings) { index, s ->
                LeagueRow(rank = index + 1, standing = s, total = leagues.standings.size,
                    sameName = leagues.standings.count { it.displayName == s.displayName } > 1)
            }
            if (!leagues.askKeep) item { LeagueCodeCard(viewModel) }
            if (!leagues.askKeep) item { LeagueSettings(leagues, onShowName = { viewModel.setLeagueShowName(it) }, onLeave = { viewModel.leaveLeague() }) }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

/** The consent to join (LeagueConsent): what is shared, with whom, and how to stop. Nickname by default. */
@Composable
private fun LeagueJoinCard(nickname: String, onJoin: (Boolean) -> Unit, onNotNow: () -> Unit) {
    var showName by remember { mutableStateOf(false) }
    GlassCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
        Text(LeagueConsent.TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Text(LeagueConsent.BODY, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(10.dp))
        if (nickname.isNotBlank() && !showName) Text(LeagueConsent.NICK_NOTE.replace("{0}", nickname), color = TextMuted, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(LeagueConsent.NAME_CHOICE, color = TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Switch(checked = showName, onCheckedChange = { showName = it })
        }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onNotNow, modifier = Modifier.weight(1f)) { Text(LeagueConsent.NOT_NOW) }
            Button(onClick = { onJoin(showName) }, modifier = Modifier.weight(1f)) { Text(LeagueConsent.JOIN) }
        }
    }
}

/** "Keep competing in leagues?" for someone who was already playing (LeagueConsent): their place is kept meanwhile. */
@Composable
fun LeagueKeepCard(nickname: String, onKeep: () -> Unit, onLeave: () -> Unit, modifier: Modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)) {
    GlassCard(modifier = modifier.fillMaxWidth(), glow = HarmonyGoldButton, warm = true) {
        Text(LeagueConsent.KEEP_TITLE, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(8.dp))
        Text(LeagueConsent.KEEP_BODY.replace("{0}", nickname), color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onLeave, modifier = Modifier.weight(1f)) { Text(LeagueConsent.KEEP_NO) }
            Button(onClick = onKeep, modifier = Modifier.weight(1f)) { Text(LeagueConsent.KEEP_YES) }
        }
    }
}

/** Under the standings: name or nickname, and leaving (which deletes this account's row). */
@Composable
private fun LeagueSettings(leagues: LeagueUiState, onShowName: (Boolean) -> Unit, onLeave: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(LeagueConsent.NAME_CHOICE, color = TextPrimary, fontSize = 14.sp)
                if (!leagues.showName && leagues.nickname.isNotBlank()) Text(LeagueConsent.NICK_NOTE.replace("{0}", leagues.nickname), color = TextMuted, fontSize = 12.sp)
            }
            Switch(checked = leagues.showName, onCheckedChange = onShowName)
        }
        TextButton(onClick = { confirm = true }) { Text(LeagueConsent.LEAVE, color = TextMuted, fontSize = 13.sp) }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(LeagueConsent.LEAVE + "?") },
        text = { Text("Your name and steps are removed from this league, and nothing more is sent.") },
        confirmButton = { TextButton(onClick = { confirm = false; onLeave() }) { Text(LeagueConsent.LEAVE) } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

@Composable
private fun LeagueRow(rank: Int, standing: LeagueStanding, total: Int, sameName: Boolean = false) {
    val inPromoZone = rank <= LEAGUE_PROMOTE_COUNT
    val inDemoZone = rank > total - LEAGUE_DEMOTE_COUNT && total > LEAGUE_DEMOTE_COUNT
    val border = when {
        inPromoZone -> GreenPrimary.copy(alpha = 0.4f)
        inDemoZone -> Warning.copy(alpha = 0.35f)
        else -> NeutralOverlay(0.06f)
    }
    val medal = when (rank) { 1 -> "🥇"; 2 -> "🥈"; 3 -> "🥉"; else -> "" }

    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (standing.isSelf) PurplePrimary.copy(alpha = 0.18f) else BgSurface)
            .border(1.dp, border, RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
            if (medal.isNotEmpty()) Text(medal, fontSize = 18.sp)
            else Text("$rank", color = TextMuted, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                standing.displayName.ifBlank { "Member" } + when {
                    standing.isSelf -> " (You)"
                    // Two players with the same name: show a short part of the account ID so they can be told apart.
                    sameName -> " · " + standing.uid.takeLast(4).uppercase()
                    else -> ""
                },
                color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp
            )
            Text("${standing.steps} steps · ${standing.workouts} active days", color = TextMuted, fontSize = 11.sp)
        }
        Text("${standing.score}", color = if (inPromoZone) GreenText else TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
    }
}

/** The league code: only people who have it can read this league (its key is made from the code on the phones). */
@Composable
private fun LeagueCodeCard(viewModel: AppViewModel) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val code = remember { viewModel.myLeagueCode() }
    var input by remember { mutableStateOf("") }
    var bad by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Text("League code", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text("Only people with this code see your league. Share it with friends to compete together.", color = TextMuted, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("LEAGUE-$code", color = TextSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
            TextButton(onClick = {
                val i = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT, "Join my HolySteps league: in HolySteps, open Leagues and enter LEAGUE-$code")
                runCatching { ctx.startActivity(android.content.Intent.createChooser(i, null)) }
            }) { Text("Share") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = input, onValueChange = { input = it; bad = false }, label = { Text("Join with a code") }, singleLine = true,
                isError = bad, modifier = Modifier.weight(1f))
            TextButton(onClick = { if (viewModel.joinLeagueCode(input)) input = "" else bad = true }) { Text("Join") }
        }
        if (bad) Text("That code isn't right. Check it and try again.", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
    }
}
