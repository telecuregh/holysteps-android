package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.DuelShare
import com.holysteps.app.ui.DuelShareDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*

/** Sequentially matches the verse's words against the (ordered) blanked words
 *  to rebuild the fill-in-the-blank display — exact inverse of buildDuelRounds(). */
private fun blankedDisplayText(verseText: String, blankedWords: List<String>): String {
    val words = verseText.split(" ").toMutableList()
    var ptr = 0
    for (i in words.indices) {
        if (ptr >= blankedWords.size) break
        val stripped = words[i].trim(',', '.', ';', ':', '\'', '"')
        if (stripped == blankedWords[ptr]) {
            words[i] = "_____"
            ptr++
        }
    }
    return words.joinToString(" ")
}

/**
 * Real-time head-to-head verse-recall duels. Matchmaking, round scoring, and
 * rating all happen over Firestore with no backend — see
 * AppViewModel.startDuelSearch()/submitDuelAnswer()/maybeAdvanceDuelRound().
 */
@Composable
fun DuelsScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val duels by viewModel.duels.collectAsState()
    val uid = state.firebaseUid
    val doc = duels.doc
    val inGame = doc != null && doc.status == DuelStatus.ACTIVE.name
    var confirmLeave by remember { mutableStateOf(false) }
    // Leaving the screen never strands anyone: searching stops, and a game in progress asks first.
    val goBack = {
        when {
            inGame -> confirmLeave = true
            duels.searching -> { viewModel.cancelDuelSearch(); onBack() }
            else -> onBack()
        }
    }
    androidx.activity.compose.BackHandler(enabled = inGame || duels.searching) { goBack() }
    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text("Leave this duel?") },
            text = { Text("The duel ends for both of you. No one wins and your rating doesn't change.") },
            confirmButton = { TextButton(onClick = { confirmLeave = false; viewModel.abandonDuel() }) { Text("Leave duel", color = Warning, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep playing", color = TextPrimary) } }
        )
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { goBack() }) { Icon(Icons.Default.ArrowBack, "Back", tint = TextPrimary) }
            Column(Modifier.weight(1f)) {
                Text("SCRIPTURE DUELS & FELLOWSHIP", color = Color(0xFFFBBF24).readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(if (doc == null) "Scripture Duels · All 6 Modes" else DuelMode.of(doc.mode).title, color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(BgSurface).padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text("Rating ${duels.myRating}", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        when {
            doc == null && !duels.searching -> DuelIdleBody(isOffline = state.isOffline, mode = DuelMode.of(duels.mode),
                onMode = { viewModel.setDuelMode(it.id) }, onFind = { viewModel.startDuelSearch() },
                challenge = { DuelChallengeEntry(viewModel, state, DuelMode.of(duels.mode), onNavigate) })
            doc == null && duels.searching && duels.paired -> DuelFoundBody(
                mode = DuelMode.of(duels.mode), name = duels.opponentName, rating = duels.opponentRating, iAmReady = duels.iAmReady, opponentReady = duels.opponentReady,
                onStart = { viewModel.readyForDuel() }, onSkip = { viewModel.skipDuelOpponent() }, onCancel = { viewModel.cancelDuelSearch() })
            doc == null && duels.searching -> DuelSearchingBody(mode = DuelMode.of(duels.mode), isOffline = state.isOffline, notice = duels.notice, onCancel = { viewModel.cancelDuelSearch() },
                onPractice = { viewModel.cancelDuelSearch(); onNavigate("verses") })
            doc != null && doc.status == DuelStatus.ABANDONED.name -> DuelEndedBody(doc = doc, uid = uid, onDone = { viewModel.leaveDuel() })
            doc != null && doc.status == DuelStatus.COMPLETED.name -> DuelResultBody(
                doc = doc, uid = uid, ratingDelta = duels.lastRatingDelta, myRating = duels.myRating,
                onDone = { viewModel.leaveDuel() }, onAgain = { viewModel.duelAgain() }
            )
            doc != null -> DuelActiveBody(doc = doc, rounds = duels.rounds, uid = uid, onSubmit = { idx, answers -> viewModel.submitDuelAnswer(idx, answers) },
                onChoose = { idx, option, ms -> viewModel.submitDuelChoice(idx, option, ms) }, onLeave = { confirmLeave = true })
        }
    }
}

private fun DuelMode.icon(): ImageVector = when (this) {
    DuelMode.BLANKS -> Icons.Outlined.EditNote
    DuelMode.WHERE -> Icons.Outlined.Place
    DuelMode.FINISH -> Icons.Outlined.Extension
    DuelMode.QUIZ -> Icons.Outlined.Quiz
    DuelMode.BOOKS -> Icons.Outlined.AutoStories
    DuelMode.MIX -> Icons.Outlined.Shuffle
}

private fun DuelMode.howItGoes(): String =
    if (this == DuelMode.BLANKS) "3 rounds · type the words" else "5 rounds · 15 seconds each · the last counts double"

@Composable
private fun DuelIdleBody(isOffline: Boolean, mode: DuelMode, onMode: (DuelMode) -> Unit, onFind: () -> Unit, challenge: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        Text("Choose a duel", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(10.dp))
        DuelMode.values().forEach { m ->
            val on = m == mode
            Row(
                Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (on) Color(0xFFFBBF24).copy(alpha = 0.12f) else BgSurface)
                    .border(1.dp, if (on) Color(0xFFFBBF24).copy(alpha = 0.8f) else NeutralOverlay(0.12f), RoundedCornerShape(16.dp))
                    .clickable { onMode(m) }.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(m.icon(), contentDescription = null, tint = if (on) GoldText else TextSecondary, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(m.title, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    Text(m.blurb, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
                    Text(m.howItGoes(), color = TextMuted, fontSize = 11.sp)
                }
                if (on) Icon(Icons.Outlined.CheckCircle, contentDescription = null, tint = GoldText, modifier = Modifier.size(20.dp))
            }
        }
        Spacer(Modifier.height(12.dp))
        // Shareable challenges (adults, owner switch on): a second button above "Find a Duel". Live matchmaking is unchanged.
        challenge()
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onFind,
            // Never blocked by the phone's own "offline" guess, which can be wrong (VPN, Private DNS, some Wi-Fi):
            // the search simply tries, and says so if it really can't reach anyone.
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Text("Find a Duel", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(20.dp))
        // Off until asked for: a note when someone else starts looking, so two people who want a game find each other.
        val ctx = androidx.compose.ui.platform.LocalContext.current
        var alerts by remember { mutableStateOf(com.holysteps.app.data.DuelAlerts.enabled(ctx)) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Tell me when someone wants a duel", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("A notification when a player is waiting. Never at night.", color = TextMuted, fontSize = 12.sp)
            }
            Switch(checked = alerts, onCheckedChange = { alerts = it; com.holysteps.app.data.DuelAlerts.setEnabled(ctx, it) })
        }
    }
}

@Composable
private fun DuelSearchingBody(mode: DuelMode, isOffline: Boolean, notice: String, onCancel: () -> Unit, onPractice: () -> Unit) {
    var waited by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(1000); waited++ } }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.12f), RoundedCornerShape(20.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            run {
                CircularProgressIndicator(color = Color(0xFFFBBF24), modifier = Modifier.size(44.dp), strokeWidth = 4.dp)
                Spacer(Modifier.height(16.dp))
                Text("Looking for an opponent", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(mode.title, color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(4.dp))
                Text("%d:%02d".format(waited / 60, waited % 60), color = GoldText, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                if (notice.isNotBlank()) {
                    Text(notice, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    if (isOffline) "Your phone says it may be offline. We'll keep trying; check Wi-Fi or mobile data if this takes long."
                    else if (waited < 20) "You'll be matched with someone near your rating."
                    else "No one is free right now. Keep this screen open and we'll keep looking, or invite a friend.",
                    color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        if (waited >= 20 || isOffline) {
            Button(
                onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(android.content.Intent.EXTRA_TEXT, com.holysteps.app.i18n.tr("Duel me on Bible verses in HolySteps! Open the Faith tab, tap Scripture Duels, then Find a Duel at the same time as me.") +
                            "\n\n" + com.holysteps.app.i18n.tr("Get the app:") + " " + com.holysteps.app.data.AppLinks.shareUrl("duel_invite"))
                    runCatching { ctx.startActivity(android.content.Intent.createChooser(send, com.holysteps.app.i18n.tr("Invite a friend to duel"))) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24)),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp)
            ) { Text("Invite a friend to duel", color = Color(0xFF1F1B16), fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onPractice, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, NeutralOverlay(0.35f))
            ) { Text("Practice on your own instead", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
            Spacer(Modifier.height(10.dp))
        }
        OutlinedButton(
            onClick = onCancel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Warning.copy(alpha = 0.6f))
        ) { Text("Stop searching", color = Warning, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
    }
}

/** An opponent was found. The duel starts only when both players tap Start duel. */
@Composable
private fun DuelFoundBody(mode: DuelMode, name: String, rating: Int, iAmReady: Boolean, opponentReady: Boolean, onStart: () -> Unit, onSkip: () -> Unit, onCancel: () -> Unit) {
    val who = name.ifBlank { "Your opponent" }
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(BgSurface)
                .border(1.dp, Color(0xFFFBBF24).copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("OPPONENT FOUND", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(mode.title, color = TextSecondary, fontSize = 13.sp)
            Spacer(Modifier.height(10.dp))
            Text(who, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("Rating $rating", color = TextSecondary, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            ReadyRow("You", iAmReady)
            Spacer(Modifier.height(6.dp))
            ReadyRow(who, opponentReady)
        }
        Spacer(Modifier.height(20.dp))
        if (!iAmReady) {
            Button(
                onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24)),
                shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("Start duel", color = Color(0xFF1F1B16), fontWeight = FontWeight.ExtraBold, fontSize = 17.sp) }
            Spacer(Modifier.height(6.dp))
            Text("The duel begins when you both tap Start.", color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        } else {
            CircularProgressIndicator(color = Color(0xFFFBBF24), modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(10.dp))
            Text(if (opponentReady) "Starting the duel…" else "Waiting for $who to tap Start…", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(20.dp))
        OutlinedButton(
            onClick = onSkip, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, NeutralOverlay(0.35f))
        ) { Text("Find someone else", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onCancel, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(52.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Warning.copy(alpha = 0.6f))
        ) { Text("Cancel", color = Warning, fontWeight = FontWeight.Bold, fontSize = 15.sp) }
    }
}

@Composable
private fun ReadyRow(who: String, ready: Boolean) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(who, color = TextPrimary, fontSize = 15.sp, maxLines = 1, modifier = Modifier.weight(1f))
        Text(if (ready) "✓ Ready" else "Not ready yet", color = if (ready) GreenText else TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DuelActiveBody(
    doc: DuelDoc, rounds: List<DuelRoundDoc>, uid: String, onSubmit: (Int, List<String>) -> Unit,
    onChoose: (Int, String, Long) -> Unit, onLeave: () -> Unit
) {
    val amI1 = doc.player1Uid == uid
    val myScore = if (amI1) doc.player1Score else doc.player2Score
    val oppScore = if (amI1) doc.player2Score else doc.player1Score
    val oppName = if (amI1) doc.player2Name else doc.player1Name
    val roundIdx = doc.currentRound
    val round = rounds.getOrNull(roundIdx)

    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("You: $myScore", color = GreenText, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Round ${(roundIdx + 1).coerceAtMost(doc.rounds)} of ${doc.rounds}", color = TextMuted, fontSize = 13.sp)
            Text("${oppName.ifBlank { "Opponent" }}: $oppScore", color = Warning, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        }
        Spacer(Modifier.height(20.dp))

        if (round == null) {
            Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color(0xFFFBBF24)) }
            LeaveDuelButton(onLeave)
            return
        }

        if (round.kind in DuelContent.CHOICE_KINDS) {
            DuelChoiceRound(doc = doc, round = round, roundIdx = roundIdx, amI1 = amI1, oppName = oppName, onChoose = onChoose)
            LeaveDuelButton(onLeave)
            Spacer(Modifier.height(24.dp))
            return@Column
        }

        val myCorrect = if (amI1) round.player1Correct else round.player2Correct
        val iAnswered = myCorrect >= 0
        val ctx = androidx.compose.ui.platform.LocalContext.current
        // The first 21 verses every app has, or the bigger duel list.
        val verse = MEMORY_VERSES.firstOrNull { it.id == round.verseId }
            ?: DuelContent.verse(ctx, round.verseId)?.let { MemoryVerse(it.id, it.ref, it.en) }

        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            glow = HarmonyRingFaith,
            warm = true
        ) {
            Text(
                "\"${blankedDisplayText(verse?.text ?: "", round.blankedWords)}\"",
                color = TextPrimary, fontSize = 16.sp, lineHeight = 25.sp
            )
            Spacer(Modifier.height(8.dp))
            Text("— ${verse?.reference ?: round.verseId}", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(20.dp))

        if (iAnswered) {
            // Waiting: show how long, and once it's clearly too long say so and offer the way out up front.
            var waited by remember(roundIdx) { mutableIntStateOf(0) }
            LaunchedEffect(roundIdx) { while (true) { kotlinx.coroutines.delay(1000); waited++ } }
            val who = oppName.ifBlank { "Your opponent" }
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                    .border(1.dp, NeutralOverlay(0.12f), RoundedCornerShape(16.dp)).padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("✓ Your answer is in", color = GreenText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                if (waited < 45) {
                    CircularProgressIndicator(color = Color(0xFFFBBF24), modifier = Modifier.size(28.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Waiting for $who… %d:%02d".format(waited / 60, waited % 60), color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center)
                } else {
                    Text("$who hasn't answered for %d:%02d.".format(waited / 60, waited % 60), color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(4.dp))
                    Text("They may have left. You can keep waiting or end the duel; no one loses rating.", color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onLeave, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Warning, contentColor = Color.White)
                    ) { Text("End the duel", fontWeight = FontWeight.Bold, fontSize = 15.sp) }
                }
            }
            if (waited < 45) LeaveDuelButton(onLeave)
        } else {
            var answers by remember(roundIdx) { mutableStateOf(List(round.blankedWords.size) { "" }) }
            round.blankedWords.forEachIndexed { i, _ ->
                OutlinedTextField(
                    value = answers.getOrElse(i) { "" },
                    onValueChange = { v -> answers = answers.toMutableList().also { it[i] = v } },
                    label = { Text("Blank ${i + 1}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = Color(0xFFFBBF24), unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
            }
            Button(
                onClick = { onSubmit(roundIdx, answers) },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Submit", color = Color(0xFF1F1B16), fontWeight = FontWeight.ExtraBold)
            }
            LeaveDuelButton(onLeave)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LeaveDuelButton(onLeave: () -> Unit) {
    Spacer(Modifier.height(12.dp))
    TextButton(onClick = onLeave, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
        Text("Leave duel", color = Warning, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

/** The duel ended early: say who left, plainly, with no winner and no rating change. */
@Composable
private fun DuelEndedBody(doc: DuelDoc, uid: String, onDone: () -> Unit) {
    val oppName = (if (doc.player1Uid == uid) doc.player2Name else doc.player1Name).ifBlank { "Your opponent" }
    val iLeft = doc.endedBy == uid
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text("🕊️", fontSize = 56.sp)
        Spacer(Modifier.height(14.dp))
        Text("Duel ended", color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(Modifier.height(8.dp))
        Text(if (iLeft) "You left the duel." else "$oppName left the duel.", color = TextSecondary, fontSize = 15.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(4.dp))
        Text("No winner, and ratings don't change.", color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Button(
            onClick = onDone, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFBBF24))
        ) { Text("Done", color = Color(0xFF1F1B16), fontWeight = FontWeight.ExtraBold) }
    }
}

@Composable
private fun DuelResultBody(doc: DuelDoc, uid: String, ratingDelta: Int, myRating: Int, onDone: () -> Unit, onAgain: () -> Unit) {
    val amI1 = doc.player1Uid == uid
    val myScore = if (amI1) doc.player1Score else doc.player2Score
    val oppScore = if (amI1) doc.player2Score else doc.player1Score
    val oppName = if (amI1) doc.player2Name else doc.player1Name
    val myName = if (amI1) doc.player1Name else doc.player2Name
    val won = doc.winnerUid == uid
    val tied = doc.winnerUid.isBlank()
    // A win or a tie can be shared as a picture (only this player's own name, never the other player's).
    var sharing by remember { mutableStateOf(false) }
    if (sharing) DuelShareDialog(DuelShare(myScore, oppScore, tied, myRating, ratingDelta, myName), onDismiss = { sharing = false })

    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        Text(if (tied) "🤝" else if (won) "🏆" else "💪", fontSize = 64.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            if (tied) "Tied match" else if (won) "Victory!" else "Good fight",
            color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(8.dp))
        Text("You $myScore — $oppScore ${oppName.ifBlank { "Opponent" }}", color = TextMuted, fontSize = 14.sp)
        Spacer(Modifier.height(10.dp))
        Box(
            Modifier.clip(RoundedCornerShape(12.dp))
                .background(if (ratingDelta >= 0) GreenPrimary.copy(alpha = 0.2f) else Warning.copy(alpha = 0.15f))
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            Text(
                "${if (ratingDelta >= 0) "+" else ""}$ratingDelta rating",
                color = if (ratingDelta >= 0) GreenText else Warning, fontWeight = FontWeight.Bold, fontSize = 14.sp
            )
        }
        Spacer(Modifier.height(28.dp))
        if (won || tied) {
            OutlinedButton(
                onClick = { sharing = true },
                border = BorderStroke(1.dp, GoldText),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) { Text(if (tied) "Share the tie" else "Share my win", fontWeight = FontWeight.Bold, color = GoldText) }
            Spacer(Modifier.height(10.dp))
        }
        Button(
            onClick = onAgain,
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Duel again", fontWeight = FontWeight.Bold, color = HarmonyOnGold) }
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary)),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) { Text("Done", fontWeight = FontWeight.Bold, color = PremiumText) }
    }
}

/**
 * A multiple-choice round: 15 seconds, four answers, one tap. The tap is final; the right answer shows straight after,
 * with the points, and the next round comes once both players have answered (or run out of time).
 */
@Composable
private fun DuelChoiceRound(doc: DuelDoc, round: DuelRoundDoc, roundIdx: Int, amI1: Boolean, oppName: String, onChoose: (Int, String, Long) -> Unit) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val last = roundIdx == doc.rounds - 1
    val answer = round.blankedWords.firstOrNull().orEmpty()
    val sentBefore = (if (amI1) round.player1Correct else round.player2Correct) >= 0
    val theirs = if (amI1) round.player2Correct else round.player1Correct
    val who = oppName.ifBlank { "Your opponent" }
    val limit = DuelContent.SECONDS * 1000L
    val startedAt = remember(roundIdx) { android.os.SystemClock.elapsedRealtime() }
    var chosen by remember(roundIdx) { mutableStateOf<String?>(null) }
    var took by remember(roundIdx) { mutableLongStateOf(0L) }
    var elapsed by remember(roundIdx) { mutableLongStateOf(0L) }
    val done = chosen != null || sentBefore
    LaunchedEffect(roundIdx, sentBefore) {
        while (chosen == null && !sentBefore) {
            elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            if (elapsed >= limit) { chosen = ""; took = limit; onChoose(roundIdx, "", limit); break }
            kotlinx.coroutines.delay(100)
        }
    }
    val (heading, body) = remember(round) { DuelContent.question(ctx, round) }

    if (last) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Text("Double points!", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFFFBBF24).copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(10.dp))
    }
    LinearProgressIndicator(
        progress = { if (done) 0f else (1f - elapsed.toFloat() / limit).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = if (!done && elapsed > limit - 5_000) Warning else Color(0xFFFBBF24), trackColor = NeutralOverlay(0.12f)
    )
    Spacer(Modifier.height(14.dp))
    GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyRingFaith, warm = true) {
        // Already in the player's language (DuelContent); shown as is.
        androidx.compose.material3.Text(heading.uppercase(), color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.Text(body, color = TextPrimary, fontSize = 17.sp, lineHeight = 25.sp)
    }
    Spacer(Modifier.height(16.dp))
    round.options.forEach { opt ->
        val picked = chosen == opt
        val right = opt == answer
        val border = when {
            done && right -> GreenText
            done && picked -> Warning
            else -> NeutralOverlay(0.18f)
        }
        val fill = when {
            done && right -> GreenPrimary.copy(alpha = 0.18f)
            done && picked -> Warning.copy(alpha = 0.15f)
            else -> BgSurface
        }
        Box(
            Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(fill)
                .border(1.dp, border, RoundedCornerShape(14.dp))
                .clickable(enabled = !done) {
                    val ms = android.os.SystemClock.elapsedRealtime() - startedAt
                    chosen = opt; took = ms; onChoose(roundIdx, opt, ms)
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            androidx.compose.material3.Text(DuelContent.option(ctx, round, opt), color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp,
                fontWeight = if (done && right) FontWeight.Bold else FontWeight.Normal)
        }
    }
    if (done) {
        Spacer(Modifier.height(4.dp))
        val mine = chosen
        val got = if (mine != null) mine == answer else (if (amI1) round.player1Correct else round.player2Correct) > 0
        Text(
            when {
                mine == "" -> "Time's up"
                got && mine != null -> com.holysteps.app.i18n.tr("Correct! +{0}").replace("{0}", DuelContent.points(true, took, last).toString())
                got -> "Correct!"
                else -> "Not this time"
            },
            color = if (got) GreenText else Warning, fontSize = 15.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(4.dp))
        Text(
            when {
                theirs < 0 -> com.holysteps.app.i18n.tr("Waiting for {0}…").replace("{0}", who)
                theirs > 0 -> com.holysteps.app.i18n.tr("{0} got it right").replace("{0}", who)
                else -> com.holysteps.app.i18n.tr("{0} missed it").replace("{0}", who)
            },
            color = TextSecondary, fontSize = 13.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
        )
    }
}
