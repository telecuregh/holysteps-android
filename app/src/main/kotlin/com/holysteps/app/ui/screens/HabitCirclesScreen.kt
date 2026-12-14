package com.holysteps.app.ui.screens

import com.holysteps.app.ui.components.lockedLook
import com.holysteps.app.ui.components.focusOnOpen
import com.holysteps.app.ui.premium.Text
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.ui.art.*
import com.holysteps.app.ui.components.InviteCodeRow
import com.holysteps.app.ui.components.QrScannerDialog
import com.holysteps.app.ui.theme.*

// ═══════════════════════════════════════════════════════════════════════════════
// Habit Circles — shared daily habits, a group streak, cheers and invites.
// ═══════════════════════════════════════════════════════════════════════════════

/** A member's illustrated figure (index stored on their member doc). */
internal fun figureForIndex(i: Int): FigureStyle = when (i) {
    in 10..12 -> listOf(FigureStyle.MAN_A, FigureStyle.MAN_B, FigureStyle.MAN_C)[i - 10]
    in 20..21 -> listOf(FigureStyle.MATURE_WOMAN, FigureStyle.MATURE_WOMAN_B)[i - 20]
    else -> listOf(FigureStyle.WOMAN_A, FigureStyle.WOMAN_B, FigureStyle.WOMAN_C)[i.mod(3)]
}

/** Everything the Habit Circles screen asks the app to do (keeps the screen stateless). */
class HabitActions(
    val load: () -> Unit = {},
    val select: (String) -> Unit = {},
    val create: (HabitTemplate, String, String, Int) -> Unit = { _, _, _, _ -> },
    val join: (String) -> Unit = {},
    val leave: (String) -> Unit = {},
    val rename: (String, String) -> Unit = { _, _ -> },
    val checkIn: (String) -> Unit = {},
    val cheer: (String, String, String) -> Unit = { _, _, _ -> },
    val clearMessage: () -> Unit = {},
    val openDailyCheckIn: () -> Unit = {},
    val showPaywall: () -> Unit = {},
    val showLivePaywall: () -> Unit = {},
    val removeMember: (String, String) -> Unit = { _, _ -> },
    val undoCheckIn: (String) -> Unit = {}
)

@Composable
fun HabitCirclesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val ui by viewModel.habitCircles.collectAsState()
    val actions = remember(viewModel) {
        HabitActions(
            load = { viewModel.loadMyHabitCircles() },
            select = { viewModel.selectHabitCircle(it) },
            create = { t, n, c, d -> viewModel.createHabitCircle(t, n, c, d) },
            join = { viewModel.joinHabitCircle(it) },
            leave = { viewModel.leaveHabitCircle(it) },
            rename = { id, n -> viewModel.renameHabitCircle(id, n) },
            checkIn = { viewModel.habitCheckIn(it) },
            cheer = { id, to, e -> viewModel.cheerHabitMember(id, to, e) },
            clearMessage = { viewModel.clearHabitMessage() },
            openDailyCheckIn = { viewModel.openCheckIn() },
            showPaywall = { viewModel.showPaywall(PaywallReason.HABIT_CIRCLES) },
            showLivePaywall = { viewModel.showPaywall(PaywallReason.LIVE_ROOMS) },
            removeMember = { id, member -> viewModel.removeGroupMember("habitCircle", id, member) },
            undoCheckIn = { viewModel.undoHabitCheckIn(it) }
        )
    }
    // Opened from Fitness › Together: the circles follow Faith in Fitness, so below Full they use the neutral wording
    // (as in Wellness mode). Opened from anywhere else they follow the app's content mode as before.
    val fromFitness = remember { SubTabRequest.circlesFromFitness.also { SubTabRequest.circlesFromFitness = false } }
    val mode = if (fromFitness && !com.holysteps.app.data.fitnessFaithFull(state)) ContentMode.WELLNESS else LocalContentMode.current
    CompositionLocalProvider(LocalContentMode provides mode) {
        HabitCirclesContent(state, ui, actions, onBack, onNavigate)
    }
}

@Composable
fun HabitCirclesContent(state: AppState, ui: HabitCircleUiState, actions: HabitActions, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { actions.load() }
    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(com.holysteps.app.i18n.tr(it)); actions.clearMessage() }
    }

    Box(Modifier.fillMaxSize().background(BgDark)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            val selected = ui.selected
            val groupStyles = remember(ui.members, selected) {
                val figs = ui.members.values.sortedBy { it.joinedAt }.map { figureForIndex(it.figure) }
                if (figs.size >= 2) figs.take(5)
                else listOf(FigureStyle.WOMAN_A, FigureStyle.MAN_A, FigureStyle.MATURE_WOMAN, FigureStyle.WOMAN_C)
            }
            Box(Modifier.fillMaxWidth().height(230.dp)) {
                // A bright scene so every member is drawn in their own colors, not as a silhouette.
                SceneArt(SceneKind.MEADOW, Modifier.fillMaxSize(), people = ScenePeople.GROUP, groupStyles = groupStyles, peopleAt = 0.62f)
                SceneScrim(0.65f)
                HeroBackButton(onBack)
                Column(Modifier.align(Alignment.BottomStart).padding(20.dp)) {
                    Text("HABIT CIRCLES", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                    Text(selected?.let { "${it.emoji} ${it.name}" } ?: "Better together", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, maxLines = 2)
                    Text(
                        selected?.let { "Activity: ${it.habit.ifBlank { "the circle's habit" }}" } ?: "Pick a habit, invite your people, keep a group streak.",
                        color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp
                    )
                }
            }

            if (state.firebaseUid.isBlank()) {
                Text(
                    "Connecting to HolySteps… Habit Circles need an internet connection the first time.",
                    color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(20.dp)
                )
            }

            // Circle switcher
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ui.myCircles.forEach { (id, c) ->
                    val sel = id == ui.selectedId
                    Box(
                        Modifier.clip(RoundedCornerShape(20.dp)).background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.06f))
                            .clickable { actions.select(id) }.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) { Text("${c.emoji} ${c.name}", color = if (sel) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
                }
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, PurpleLight, RoundedCornerShape(20.dp))
                        .clickable { showCreate = true }.padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text("+ Start a circle", color = PurpleText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                Box(
                    Modifier.clip(RoundedCornerShape(20.dp)).border(1.dp, NeutralOverlay(0.2f), RoundedCornerShape(20.dp))
                        .clickable { showJoin = true }.padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text("Join with code", color = TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }

            if (selected == null) {
                if (!ui.loading || state.firebaseUid.isBlank()) EmptyCircles(onCreate = { showCreate = true }, onJoin = { showJoin = true })
                else Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PurpleText) }
            } else {
                CircleDetail(actions, state, ui, selected, onNavigate)
            }
            Spacer(Modifier.height(40.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(16.dp))
    }

    if (showCreate) CreateCircleSheet(actions, state, ui.busy, onDismiss = { showCreate = false })
    if (showJoin) JoinCircleDialog(onJoin = { actions.join(it); showJoin = false }, onDismiss = { showJoin = false })
}

@Composable
private fun EmptyCircles(onCreate: () -> Unit, onJoin: () -> Unit) {
    val faith = LocalContentMode.current.isFaith
    Column(Modifier.padding(horizontal = 20.dp)) {
        listOf(
            "🔥" to "A group streak that only grows when most of you show up",
            "✓" to (if (faith) "Verified check-ins from your steps, workouts, prayer and Scripture" else "Verified check-ins from your steps, workouts, daily practice and calm sessions"),
            "👏" to "Cheer each other on — one tap, every day",
            "🔒" to "Private — only people with your code can join (up to $HABIT_CIRCLE_MAX_MEMBERS)"
        ).forEach { (e, t) ->
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(CircleShape).background(PurplePrimary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) { Text(e, fontSize = 15.sp) }
                Spacer(Modifier.width(12.dp))
                Text(t, color = TextSecondary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(16.dp))
        Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) { Text("Start a circle", fontWeight = FontWeight.Bold, color = HarmonyOnGold) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onJoin, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) {
            Text("I have an invite code", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun CircleDetail(actions: HabitActions, state: AppState, ui: HabitCircleUiState, c: HabitCircleDoc, onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val today = todayString()
    val uid = state.firebaseUid
    val circleId = ui.selectedId
    val members = c.memberUids.size.coerceAtLeast(1)
    val need = groupThreshold(members)
    val todayUids = ui.checkins.filter { it.date == today }.map { it.uid }.toSet()
    val streak = groupStreak(ui.checkins, members, today)
    val best = maxOf(bestGroupStreak(ui.checkins, members), streak)
    val dayN = circleDayNumber(c.startDate, today)
    val completion = circleCompletion(ui.checkins, members, c.startDate, today)
    val iDid = uid in todayUids
    val myCheckin = ui.checkins.firstOrNull { it.date == today && it.uid == uid }
    val proof = c.proofType
    val proofMet = habitProofMet(proof, state)
    val isOwner = c.ownerUid == uid
    val faith = LocalContentMode.current.isFaith
    val campaignMilestone = HabitCircleCampaign.shareableMilestone(c.templateId, dayN, iDid)
    var showSettings by remember { mutableStateOf(false) }

    Column(Modifier.padding(horizontal = 20.dp)) {
        // The activity, named plainly, is the first thing every member sees.
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)) {
            Text("THE ACTIVITY", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(2.dp))
            Text(c.habit.ifBlank { "The circle's habit" }, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
            Text(
                if (c.days > 0) "Everyone does this every day, for ${c.days} days." else "Everyone does this every day.",
                color = TextSecondary, fontSize = 13.sp
            )
        }
        Spacer(Modifier.height(12.dp))
        HowCircleWorksCard(circleId, c, proof, need, isOwner)
        Spacer(Modifier.height(12.dp))
        // Streak + progress
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("🔥", "$streak", "group streak", Modifier.weight(1f), highlight = streak > 0)
            StatTile("🏆", "$best", "best streak", Modifier.weight(1f))
            StatTile("📈", "${(completion * 100).toInt()}%", "all check-ins", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        LiveRoomsCard(
            group = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.HABIT, circleId, c.name.ifBlank { "your circle" }, c.ownerUid, movedFrom = com.holysteps.app.data.SealedKeys.str(androidx.compose.ui.platform.LocalContext.current, "movedFrom:${circleId}")),
            state = state,
            onOpenRoom = { onNavigate("live_room") },
            onUpgrade = actions.showLivePaywall
        )
        if (dayN != null && c.days > 0) {
            Spacer(Modifier.height(10.dp))
            val done = dayN > c.days
            Text(
                if (done) "🎉 Challenge complete — ${c.days} days together. Keep going if you like!" else "Day $dayN of ${c.days}",
                color = if (done) GoldText else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            LinearProgressIndicator(
                progress = { (dayN.coerceAtMost(c.days) / c.days.toFloat()) }, modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                color = GoldPrimary, trackColor = NeutralOverlay(0.08f)
            )
            if (campaignMilestone != null) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = {
                        val t: (String) -> String = { com.holysteps.app.i18n.tr(it) }
                        val text = t(HabitCircleCampaign.milestoneMessage(campaignMilestone, faith)) + "\n" +
                            t(HabitCircleCampaign.inviteLead(faith)) + "\n" +
                            t("Open HolySteps → Habit Circles → Join with code: ${c.inviteCode}")
                        com.holysteps.app.ui.components.InviteShare.send(
                            ctx = context,
                            title = "Share your milestone",
                            message = text,
                            code = c.inviteCode,
                            cardTitle = t(HabitCircleCampaign.milestoneTitle(campaignMilestone)),
                            cardSubtitle = c.name
                        )
                        FeatureUse.use(HabitCircleCampaign.ANALYTICS_MILESTONE_SHARED)
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share this milestone", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Today
        Spacer(Modifier.height(14.dp))
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
                .border(1.dp, if (todayUids.size >= need) GreenPrimary.copy(alpha = 0.6f) else NeutralOverlay(0.08f), RoundedCornerShape(16.dp))
                .padding(14.dp)
        ) {
            Text("Today", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text(
                when {
                    todayUids.size >= need -> "🎉 Streak secured for today — ${todayUids.size} of $members checked in"
                    else -> "${todayUids.size} of $members checked in · ${need - todayUids.size} more to keep the streak"
                },
                color = if (todayUids.size >= need) GreenText else TextSecondary, fontSize = 13.sp
            )
            Spacer(Modifier.height(10.dp))
            // Everyone in the circle: lit up and celebrating once they've checked in.
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                c.memberUids.forEach { m ->
                    val member = ui.members[m]
                    val did = m in todayUids
                    val style = figureForIndex(member?.figure ?: 0)
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(54.dp)) {
                        Box(Modifier.size(54.dp, 64.dp).clip(RoundedCornerShape(12.dp)).background(if (did) GreenPrimary.copy(alpha = 0.12f) else NeutralOverlay(0.03f))) {
                            HumanFigure(
                                if (did) Moves.PRAISE else Moves.STAND,
                                if (did) style else FigureStyle.silhouette(Color(0xFF6B7280), style.hairStyle),
                                Modifier.fillMaxSize().padding(4.dp), animate = did, showFloor = false
                            )
                        }
                        Text(
                            if (m == uid) "You" else (member?.displayName ?: "…").substringBefore(' ').take(8),
                            color = if (did) TextPrimary else TextMuted, fontSize = 11.sp, maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            when {
                iDid -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("✅ You're checked in", color = GreenText, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (myCheckin?.verified == true) {
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(GreenPrimary.copy(alpha = 0.2f)).padding(horizontal = 6.dp, vertical = 2.dp)) {
                            Text("✓ verified", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    // Checked in by mistake: removes today's check-in from the circle.
                    TextButton(onClick = { actions.undoCheckIn(circleId) }) { Text("Undo", color = TextMuted, fontSize = 12.sp) }
                }
                proofMet == true || proof == HabitProof.MANUAL -> Button(
                    onClick = { actions.checkIn(circleId) }, modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GreenPrimary))
                ) { Text(if (proofMet == true) "Check in · verified ✓" else "I did it today ✓", fontWeight = FontWeight.Bold, color = PremiumText) }
                else -> Column {
                    val faith = LocalContentMode.current.isFaith
                    val pct = habitProgressPercent(proof, state, today)
                    Text("YOUR PART TODAY", color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Spacer(Modifier.height(2.dp))
                    Text(proof.needsFor(faith), color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    if (pct != null) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                            color = GreenPrimary, trackColor = NeutralOverlay(0.10f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            if (proof == HabitProof.STEP_GOAL) {
                                val left = (state.user.stepGoal - state.todaySteps).coerceAtLeast(0)
                                "%,d of %,d steps".format(state.todaySteps, state.user.stepGoal) + " · " + "%,d to go".format(left)
                            } else if (pct > 0) "$pct% done" else "Not started yet today",
                            color = TextSecondary, fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    val route = habitProofRoute(proof)
                    if (proof == HabitProof.CHECKIN) {
                        Button(onClick = { actions.openDailyCheckIn() }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                            Text("Check in now", fontWeight = FontWeight.Bold, color = PremiumText)
                        }
                    } else if (route != null) {
                        Button(onClick = {
                            // Land on the place where the habit is done, not on the sub-tab that happened to be open last.
                            when (proof) {
                                HabitProof.STEP_GOAL -> SubTabRequest.fitness = 0
                                HabitProof.PRAYER, HabitProof.PRAY_AND_MOVE -> SubTabRequest.faith = 1
                                else -> {}
                            }
                            onNavigate(route)
                        }, modifier = Modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))) {
                            Text(
                                when (proof) {
                                    HabitProof.STEP_GOAL -> "Open today's steps"
                                    HabitProof.PRAYER, HabitProof.PRAY_AND_MOVE -> if (faith) "Go to prayer" else "Open daily practice"
                                    HabitProof.WORKOUT -> "Open today's workout"
                                    HabitProof.SCRIPTURE -> if (faith) "Read today's word" else "Read today's reflection"
                                    HabitProof.SANCTUARY -> "Open a session"
                                    else -> "Do it now"
                                },
                                fontWeight = FontWeight.Bold, color = PremiumText
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("You'll be checked in automatically when it's done.", color = TextMuted, fontSize = 12.sp)
                    if (honorCheckInAllowed(proof, state)) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { actions.checkIn(circleId) }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Text("I did it outside the app", color = TextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Last 14 days
        Spacer(Modifier.height(14.dp))
        Text("Last 14 days", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        val byDate = ui.checkins.groupBy { it.date }.mapValues { e -> e.value.map { it.uid }.toSet().size }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            lastNDates(today, 14).forEach { d ->
                val n = byDate[d] ?: 0
                val met = n >= need
                val beforeStart = c.startDate.isNotBlank() && d < c.startDate
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.fillMaxWidth().aspectRatio(0.7f).clip(RoundedCornerShape(5.dp))
                            .background(
                                when {
                                    beforeStart -> Color.Transparent
                                    met -> GreenPrimary
                                    n > 0 -> GoldPrimary.copy(alpha = 0.55f)
                                    d == today -> NeutralOverlay(0.1f)
                                    else -> NeutralOverlay(0.05f)
                                }
                            )
                            .then(if (d == today) Modifier.border(1.5.dp, PurplePrimary, RoundedCornerShape(5.dp)) else Modifier),
                        contentAlignment = Alignment.Center
                    ) { if (!beforeStart && n > 0) Text("$n", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    Text(d.takeLast(2).trimStart('0'), color = TextMuted, fontSize = 11.sp)
                }
            }
        }
        Text("Green = enough of you showed up ($need+). Gold = some did.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))

        // Members
        Spacer(Modifier.height(16.dp))
        Text("Members · $members/$HABIT_CIRCLE_MAX_MEMBERS", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        // Cheers you received today: a clear gold banner with the real emoji and who sent it.
        val cheersToMe = ui.cheers.filter { it.toUid == uid }
        if (cheersToMe.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(GoldPrimary.copy(alpha = 0.16f))
                    .border(1.dp, GoldPrimary.copy(alpha = 0.5f), RoundedCornerShape(14.dp)).padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                androidx.compose.material3.Text(cheersToMe.joinToString(" ") { it.emoji }, fontSize = 24.sp)
                Spacer(Modifier.width(10.dp))
                Text(
                    "${cheersToMe.map { it.fromName.substringBefore(' ').ifBlank { "Someone" } }.distinct().joinToString(", ")} cheered you on today",
                    color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
        }
        // Who the circle has cheered most this week: a small board, so the work people put in gets seen.
        val ranking = cheerRanking(ui.weekCheers, c.memberUids)
        val cheersFor = ranking.toMap()
        // The top-cheered member is marked by their name (below), instead of a separate card that just repeats names.
        val topCheers = cheersFor.values.maxOrNull() ?: 0
        Spacer(Modifier.height(8.dp))
        // What you tapped shows at once, before the server answers, so a cheer never feels lost.
        val sentNow = remember(circleId, today) { mutableStateMapOf<String, String>() }
        // The leader removes someone from that person's own row, after a clear confirmation.
        var removing by remember { mutableStateOf<String?>(null) }
        removing?.let { who ->
            val whoName = ui.members[who]?.displayName?.ifBlank { null } ?: "this member"
            AlertDialog(
                onDismissRequest = { removing = null },
                title = { Text("Remove $whoName?") },
                text = { Text("They leave this circle and its live rooms. The invite code changes, so the old one stops working. You can invite them again later.") },
                confirmButton = { TextButton(onClick = { actions.removeMember(circleId, who); removing = null }) { Text("Remove", color = Warning, fontWeight = FontWeight.Bold) } },
                dismissButton = { TextButton(onClick = { removing = null }) { Text("Cancel", color = TextPrimary) } }
            )
        }
        c.memberUids.sortedWith(compareBy({ it != uid }, { ui.members[it]?.joinedAt ?: 0L })).forEach { m ->
            val member = ui.members[m]
            val did = m in todayUids
            val mStreak = memberStreak(ui.checkins, m, today)
            val myCheerTo = ui.cheers.firstOrNull { it.fromUid == uid && it.toUid == m }?.emoji ?: sentNow[m]
            // Cheers are for the work: only someone who has started today (or finished) can be cheered.
            val working = m in todayUids || (ui.progress[m]?.takeIf { it.date == today }?.percent ?: 0) > 0
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp).clip(RoundedCornerShape(12.dp)).background(BgSurface)) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PersonAvatar(figureForIndex(member?.figure ?: 0), size = 38.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    val suffix = buildString { if (m == uid) append(" (you)"); if (m == c.ownerUid) append(" · leader") }
                    // Most cheered this week is shown right here, by the name, rather than in a separate card.
                    val isTopCheered = members >= 2 && topCheers > 0 && (cheersFor[m] ?: 0) == topCheers
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isTopCheered) {
                            androidx.compose.material3.Text("🏆", fontSize = 13.sp)
                            Spacer(Modifier.width(4.dp))
                        }
                        Text(
                            (member?.displayName ?: "Member") + suffix,
                            color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
                        )
                    }
                    // Everyone sees where each member is today: done, on the way (a percentage), or not started.
                    // Personal streaks stay private.
                    val pct = if (did) 100 else ui.progress[m]?.takeIf { it.date == today }?.percent?.coerceIn(0, 100)
                        ?: if (m == uid) habitProgressPercent(proof, state, today) else null
                    val status = when {
                        did -> "Done today"
                        pct != null && pct > 0 -> "On the way · $pct%"
                        else -> "Not started yet today"
                    }
                    val got = cheersFor[m] ?: 0
                    Text(status + (if (m == uid && mStreak > 1) " · $mStreak-day streak" else "") +
                        (if (got > 0) " · " + (if (got == 1) "1 cheer this week" else "$got cheers this week") else ""),
                        color = if (did) GreenText else if (pct != null && pct > 0) GoldText else TextSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (pct != null || did) {
                        Spacer(Modifier.height(5.dp))
                        Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(NeutralOverlay(0.14f))) {
                            Box(Modifier.fillMaxWidth(((pct ?: 100) / 100f).coerceIn(0.02f, 1f)).height(6.dp).clip(RoundedCornerShape(3.dp))
                                .background(if (did) GreenLight else GoldPrimary))
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                if (isOwner && m != uid) {
                    OutlinedButton(
                        onClick = { removing = m }, shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Warning.copy(alpha = 0.6f)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp), modifier = Modifier.heightIn(min = 36.dp)
                    ) { Text("Remove", color = Warning, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
                }
            }
            // Cheer row: the real emojis, big enough to tap; the one you sent stays lit.
            if (m != uid) {
                val who = (member?.displayName ?: "them").substringBefore(' ')
                if (!working && myCheerTo == null) {
                    Text("You can cheer $who once they start today.", color = TextSecondary, fontSize = 12.sp,
                        modifier = Modifier.padding(start = 10.dp, end = 10.dp, bottom = 10.dp))
                } else Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(if (myCheerTo != null) "You cheered $who" else "Cheer $who on", color = if (myCheerTo != null) GoldText else TextSecondary,
                        fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    cheerReactions(LocalContentMode.current.isFaith).forEach { e ->
                        val mine = myCheerTo == e
                        Box(
                            Modifier.padding(start = 6.dp).size(40.dp).clip(CircleShape)
                                .background(if (mine) GoldPrimary.copy(alpha = 0.35f) else NeutralOverlay(0.10f))
                                .border(if (mine) 2.dp else 1.dp, if (mine) GoldPrimary else NeutralOverlay(0.18f), CircleShape)
                                .clickable { sentNow[m] = e; actions.cheer(circleId, m, e) },
                            contentAlignment = Alignment.Center
                        ) { androidx.compose.material3.Text(e, fontSize = 20.sp) }
                    }
                }
            }
            }
        }

        // Invite
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).padding(14.dp)) {
            Text("Invite your people", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            Text("Anyone with this code can join (up to $HABIT_CIRCLE_MAX_MEMBERS).", color = TextMuted, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            InviteCodeRow(code = c.inviteCode, showShare = false)   // this screen has its own Share button with the activity name
            Button(
                onClick = {
                    val t: (String) -> String = { com.holysteps.app.i18n.tr(it) }
                    val lead = if (HabitCircleCampaign.isFortyDayCampaign(c.templateId)) {
                        t(HabitCircleCampaign.inviteLead(faith))
                    } else {
                        t("Join my HolySteps circle “${c.name}”.")
                    }
                    val text = lead + "\n" +
                        t("Circle: ${c.name}") + "\n" +
                        t("Activity: ${c.habit.ifBlank { "the circle's habit" }}") + "\n" +
                        (if (c.days > 0) t("Every day for ${c.days} days.") + "\n" else "") +
                        t("Open HolySteps → Habit Circles → Join with code: ${c.inviteCode}") + "\n" +
                        t("Get the app:") + " " + com.holysteps.app.data.AppLinks.shareUrl("circle")
                    com.holysteps.app.ui.components.InviteShare.send(context, "Invite to your circle", text, c.inviteCode)
                    if (HabitCircleCampaign.isFortyDayCampaign(c.templateId)) {
                        FeatureUse.use(HabitCircleCampaign.ANALYTICS_INVITE_SHARED)
                    }
                },
                shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
            ) {
                Icon(Icons.Default.Share, null, modifier = Modifier.size(16.dp), tint = onAccent(PurplePrimary))
                Spacer(Modifier.width(6.dp))
                Text("Share invite", fontWeight = FontWeight.Bold, color = PremiumText)
            }
        }

        Spacer(Modifier.height(12.dp))
        Row {
            if (isOwner) TextButton(onClick = { showSettings = true }) { Text("Rename circle", color = PurpleText) }
            Spacer(Modifier.weight(1f))
            var confirmLeave by remember { mutableStateOf(false) }
            TextButton(onClick = { confirmLeave = true }) { Text("Leave circle", color = Color(0xFFFB7185).readable()) }
            if (confirmLeave) {
                AlertDialog(
                    onDismissRequest = { confirmLeave = false },
                    title = { Text("Leave ${c.name}?") },
                    text = { Text("Your past check-ins stay with the circle. You can rejoin later with the invite code.") },
                    confirmButton = { TextButton(onClick = { confirmLeave = false; actions.leave(circleId) }) { Text("Leave", color = Color(0xFFFB7185).readable()) } },
                    dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Stay", color = PurpleText) } },
                    containerColor = SolidSurface
                )
            }
        }
    }

    if (showSettings) {
        var name by remember { mutableStateOf(c.name) }
        AlertDialog(
            onDismissRequest = { showSettings = false },
            title = { Text("Rename circle") },
            text = { OutlinedTextField(value = name, onValueChange = { name = it.take(60) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { actions.rename(circleId, name); showSettings = false }) { Text("Save", color = PurpleText) } },
            dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel", color = TextMuted) } },
            containerColor = SolidSurface
        )
    }
}

@Composable
private fun StatTile(emoji: String, value: String, label: String, modifier: Modifier, highlight: Boolean = false) {
    Column(
        modifier.clip(RoundedCornerShape(14.dp))
            .background(cardBrush(if (highlight) Brush.linearGradient(listOf(Deep(0xFFF97316).copy(alpha = 0.3f), Deep(0xFFDB2777).copy(alpha = 0.2f))) else Brush.linearGradient(listOf(BgSurface, BgSurface))))
            .border(1.dp, NeutralOverlay(0.08f), RoundedCornerShape(14.dp)).padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(emoji, fontSize = 18.sp)
        Text(value, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Text(label, color = TextMuted, fontSize = 11.sp)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateCircleSheet(actions: HabitActions, state: AppState, busy: Boolean, onDismiss: () -> Unit) {
    var template by remember { mutableStateOf<HabitTemplate?>(null) }
    var name by remember { mutableStateOf("") }
    var custom by remember { mutableStateOf("") }
    var days by remember { mutableIntStateOf(30) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState, containerColor = SolidSurface) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
            val t = template
            if (t == null) {
                Text("Start a circle", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                Text("Choose what you'll do together every day.", color = TextMuted, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                habitTemplatesFor(LocalContentMode.current).forEach { tpl ->
                    val locked = tpl.premium && !state.user.canUse(Feature.HABIT_TEMPLATES)
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(14.dp)).background(NeutralOverlay(0.04f))
                            .then(if (locked) Modifier.lockedLook() else Modifier.clickable {
                                template = tpl; days = tpl.days; name = if (tpl.id == "custom") "" else tpl.title
                            }),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(width = 78.dp, height = 70.dp)) {
                            SceneArt(tpl.scene, Modifier.fillMaxSize(), animate = false)
                            Text(tpl.emoji, fontSize = 26.sp, modifier = Modifier.align(Alignment.Center))
                        }
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(tpl.title + if (locked) "  " + Feature.HABIT_TEMPLATES.lockLabel() else "", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            Text(tpl.blurb, color = TextMuted, fontSize = 11.sp, lineHeight = 14.sp, maxLines = 2)
                            if (tpl.proof != HabitProof.MANUAL) Text("✓ Verified in-app", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { template = null }) { Text("‹ Back", color = PurpleText) }
                }
                Text("${t.emoji} ${if (t.id == "custom") "Your own habit" else t.title}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = it.take(60) }, label = { Text("Circle name") }, singleLine = true,
                    modifier = Modifier.focusOnOpen().fillMaxWidth()
                )
                if (t.id == "custom") {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = custom, onValueChange = { custom = it.take(80) }, label = { Text("Daily habit (e.g. “No phone first hour”)") },
                        singleLine = true, modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text("Daily habit: ${t.habit}", color = TextSecondary, fontSize = 13.sp)
                    Text("How it's verified: ${t.proof.needsFor(LocalContentMode.current.isFaith).lowercase()}", color = TextMuted, fontSize = 12.sp)
                }
                Spacer(Modifier.height(12.dp))
                Text("Length", color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(7, 14, 21, 30, 0).forEach { d ->
                        val sel = days == d
                        Box(
                            Modifier.clip(RoundedCornerShape(12.dp)).background(if (sel) accentFill(PurplePrimary) else NeutralOverlay(0.05f))
                                .clickable { days = d }.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) { Text(if (d == 0) "Ongoing" else "$d days", color = if (sel) onAccent(PurplePrimary) else TextPrimary, fontSize = 12.sp) }
                    }
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { actions.create(t, name, custom, days); onDismiss() },
                    enabled = !busy && (t.id != "custom" || custom.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = accentFill(PurplePrimary))
                ) { Text("Create & get invite code", fontWeight = FontWeight.Bold, color = PremiumText) }
                Spacer(Modifier.height(6.dp))
                Text(
                    "Your plan: lead up to ${state.user.habitCircleLimit()} circle${if (state.user.habitCircleLimit() == 1) "" else "s"} and join as many as you like.",
                    color = TextMuted, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun JoinCircleDialog(onJoin: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var showScanner by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Join a circle", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(modifier = Modifier.focusOnOpen(), 
                    value = code, onValueChange = { code = it.uppercase().take(24) }, singleLine = true,
                    placeholder = { Text("HABIT-XXXXXX") },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PurplePrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
                TextButton(onClick = { showScanner = true }) { Text("Scan QR code instead", color = PurpleText, fontSize = 13.sp) }
            }
        },
        confirmButton = { TextButton(onClick = { if (code.isNotBlank()) onJoin(code.trim()) }) { Text("Join", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
    if (showScanner) {
        QrScannerDialog(onResult = { scanned -> code = scanned.trim().uppercase(); showScanner = false }, onDismiss = { showScanner = false })
    }
}

/** The cheers offered on a member's row (whole emojis, so none is cut in half). */
private fun cheerReactions(faith: Boolean) = listOf("👏", "🔥", if (faith) "🙏" else "🙌", "💪")

/**
 * "How this circle works", in plain words, at the top of every circle: open the first time someone sees the circle
 * (so a new member reads it), then folded to one line they can open again.
 */
@Composable
private fun HowCircleWorksCard(circleId: String, c: HabitCircleDoc, proof: HabitProof, need: Int, isOwner: Boolean) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("habit_circle_help", android.content.Context.MODE_PRIVATE) }
    var open by remember(circleId) { mutableStateOf(!prefs.getBoolean(circleId, false)) }
    val faith = LocalContentMode.current.isFaith
    val manual = proof == HabitProof.MANUAL
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface)
            .border(1.dp, GoldPrimary.copy(alpha = if (open) 0.5f else 0.2f), RoundedCornerShape(16.dp))
    ) {
        Row(
            Modifier.fillMaxWidth().clickable { open = !open; if (!open) prefs.edit().putBoolean(circleId, true).apply() }.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("How this circle works", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text(if (open) "Hide" else "Show", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        if (open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                HowLine("1", "The habit", if (c.days > 0) "Everyone here does the same thing every day: ${c.habit.ifBlank { "the circle's habit" }}, for ${c.days} days."
                    else "Everyone here does the same thing every day: ${c.habit.ifBlank { "the circle's habit" }}.")
                HowLine("2", "Checking in", if (manual) "When you've done it, tap the check-in button. Once a day, on your honor."
                    else "${proof.needsFor(faith)}. HolySteps sees it and checks you in, so there's nothing to report and no one can just claim it.")
                HowLine("3", "The group streak", "The streak grows on each day at least $need of you check in. Miss that, and it starts again.")
                HowLine("4", "What others see", "Everyone sees how far along each member is today: done, on the way with a percentage, or not started. They never see your step count or your own streak.")
                HowLine("5", "Help each other", com.holysteps.app.i18n.tr("Cheer the people who are doing the work: once someone has started today, tap an emoji on their row. Or start a live room to do it together.") +
                    if (isOwner) " " + com.holysteps.app.i18n.tr("As the leader, you can remove a member from their row.") else "")
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { open = false; prefs.edit().putBoolean(circleId, true).apply() },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldPrimary), shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) { Text("Got it", color = Color(0xFF1F1B16), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun HowLine(n: String, title: String, body: String) {
    Row(Modifier.padding(top = 10.dp)) {
        Box(Modifier.size(24.dp).clip(CircleShape).background(GoldPrimary.copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            Text(n, color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(body, color = TextSecondary, fontSize = 13.sp, lineHeight = 19.sp)
        }
    }
}
