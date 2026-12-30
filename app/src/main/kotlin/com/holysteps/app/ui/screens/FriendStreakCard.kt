package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FriendStreakInfo
import com.holysteps.app.data.InviteLinks
import com.holysteps.app.ui.components.GlassCard
import com.holysteps.app.ui.theme.*

private val Flame = Color(0xFFFF8A3D)

/** Friend streaks on Faith → Today: start one, join one with a code, and see each streak with today's check marks. */
@Composable
fun FriendStreakCard(viewModel: AppViewModel, state: AppState) {
    val ctx = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val streaks by viewModel.friendStreaks.collectAsState()
    val circles by viewModel.habitCircles.collectAsState()
    var joining by remember { mutableStateOf(false) }
    // One invite at a time: taps while a streak is being made don't make another.
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(streaks.size, circles.message) { creating = false }
    val doIt = if (faith) "pray or read the Bible" else "do your practice or read"

    if (joining) JoinCodeDialog(onJoin = { viewModel.joinHabitCircle(it); joining = false }, onDismiss = { joining = false })
    // Cancel a streak, sent or received, after one clear question.
    var canceling by remember { mutableStateOf<FriendStreakInfo?>(null) }
    canceling?.let { s ->
        AlertDialog(
            onDismissRequest = { canceling = null },
            title = { Text(when { s.endedByFriend -> "Remove this streak?"; s.waitingForFriend -> "Delete this invite?"; else -> "End this Two by Two?" }) },
            text = {
                Text(when {
                    s.endedByFriend -> "Your friend ended it, so it can't grow any more."
                    s.waitingForFriend -> "The code ${s.inviteCode} will stop working, so nobody can join with it."
                    s.mine -> "This ends your streak with ${s.friendName} for both of you. Your ${s.streak}-day streak is cleared."
                    else -> "You'll leave your streak with ${s.friendName}. They can invite someone else."
                }, fontSize = 13.sp)
            },
            confirmButton = {
                TextButton(onClick = { viewModel.cancelFriendStreak(s); canceling = null }) {
                    Text(when { s.endedByFriend -> "Remove"; s.waitingForFriend -> "Delete invite"; else -> "End streak" }, color = Color(0xFFE5484D))
                }
            },
            dismissButton = { TextButton(onClick = { canceling = null }) { Text("Keep it") } }
        )
    }

    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔥", fontSize = 18.sp)
            Spacer(Modifier.width(6.dp))
            Text("Two by Two", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Free", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
        if (streaks.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text("Keep one streak with a friend. It grows only on days you both $doIt in HolySteps, so you keep each other going.",
                color = TextMuted, fontSize = 13.sp, lineHeight = 18.sp)
        }
        streaks.forEach { s ->
            Spacer(Modifier.height(12.dp))
            StreakRow(s, faith, onShare = { shareFriendInvite(ctx, s.inviteCode, faith) },
                onNudge = { viewModel.cheerHabitMember(s.circleId, s.friendUid, "🙏") },
                onCancel = { canceling = s })
        }
        circles.message?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, color = GoldText, fontSize = 12.sp, modifier = Modifier.clickable { viewModel.clearHabitMessage() })
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StreakButton(if (creating) "Making your invite…" else "Invite a friend", primary = true, modifier = Modifier.weight(1f)) {
                // A streak already waiting for a friend keeps its code: share that one again instead of making a new
                // streak (and a new code) on every tap.
                val waiting = streaks.firstOrNull { it.waitingForFriend && it.mine }
                when {
                    waiting != null -> shareFriendInvite(ctx, waiting.inviteCode, faith)
                    creating -> {}
                    else -> { creating = true; viewModel.createFriendStreak { code -> creating = false; shareFriendInvite(ctx, code, faith) } }
                }
            }
            StreakButton("I have a code", primary = false, modifier = Modifier.weight(1f)) { joining = true }
        }
    }
}

@Composable
private fun StreakRow(s: FriendStreakInfo, faith: Boolean, onShare: () -> Unit, onNudge: () -> Unit, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(52.dp).clip(CircleShape).background(if (s.streak > 0) Flame.copy(alpha = 0.18f) else BgSurface)
                .border(1.dp, Flame.copy(alpha = if (s.streak > 0) 0.6f else 0.2f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${s.streak}", color = if (s.streak > 0) Flame else TextMuted, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(if (s.streak == 1) "day" else "days", color = TextMuted, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            if (s.endedByFriend) {
                Text("Your friend ended this streak", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Start a new one with the button below.", color = TextMuted, fontSize = 12.sp)
            } else if (s.waitingForFriend) {
                Text("Waiting for your friend to join", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("Code ${s.inviteCode}", color = TextMuted, fontSize = 12.sp)
                Text("Share the invite again", color = HarmonyPeachItalic, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable(onClick = onShare))
            } else {
                Text("With ${s.friendName}", color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("You ${if (s.meToday) "✓" else "○"}   ${s.friendName} ${if (s.friendToday) "✓" else "○"}" +
                    if (s.best > s.streak) "   · best ${s.best}" else "",
                    color = TextMuted, fontSize = 12.sp)
                when {
                    s.meToday && s.friendToday -> Text("You both showed up today 🙌", color = GreenText, fontSize = 12.sp)
                    s.meToday -> Text("Nudge ${s.friendName} 🙏", color = HarmonyPeachItalic, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable(onClick = onNudge))
                    else -> Text(if (faith) "Pray or read today to keep it going" else "Do your practice or read today to keep it going",
                        color = if (s.atRisk) Flame else TextMuted, fontSize = 12.sp)
                }
            }
            // A joined streak ends from a quiet link; a waiting or ended one gets a clear delete button on the right.
            if (!s.endedByFriend && !s.waitingForFriend) Text(
                "End streak", color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(top = 4.dp).clickable(onClick = onCancel)
            )
        }
        if (s.endedByFriend || s.waitingForFriend) {
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = if (s.waitingForFriend) "Delete invite" else "Remove",
                    tint = Color(0xFFE5484D), modifier = Modifier.size(22.dp))
            }
        }
    }
}

@Composable
private fun StreakButton(label: String, primary: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).background(if (primary) HarmonyGoldButton else BgSurface)
            .border(1.dp, if (primary) Color.Transparent else HarmonyGoldEdge.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(vertical = 11.dp),
        contentAlignment = Alignment.Center
    ) { Text(label, color = if (primary) HarmonyOnGold else TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
private fun JoinCodeDialog(onJoin: (String) -> Unit, onDismiss: () -> Unit) {
    var code by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Join a Two by Two") },
        text = {
            Column {
                Text("Type the code your friend sent you.", fontSize = 13.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = code, onValueChange = { code = it.uppercase().take(24) }, singleLine = true,
                    placeholder = { Text("HABIT-7K2Q9M4XPA") })
            }
        },
        confirmButton = { TextButton(onClick = { if (code.isNotBlank()) onJoin(code) }) { Text("Join") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

private fun shareFriendInvite(ctx: Context, code: String, faith: Boolean) {
    val text = (if (faith) "Keep a prayer streak with me on HolySteps! It grows on days we both pray or read the Bible. "
        else "Keep a streak with me on HolySteps! It grows on days we both show up. ") +
        "Join here: ${InviteLinks.url(code)} (or enter code $code)"
    com.holysteps.app.ui.components.InviteShare.send(ctx, "Invite a friend", text, code)
}


private val STREAK_SHARE_DAYS = setOf(3, 7, 14, 30, 60, 100, 365)

/**
 * The one thing to do today, first on Faith → Today. Before today's prayer: start a short prayer with Grace, or mark
 * that you prayed. After it: the day is done, with one next step: share a streak milestone, or invite a friend to
 * keep a streak with you (a friend waiting is the best reason to come back tomorrow).
 */
@Composable
fun TodayStepCard(viewModel: AppViewModel, state: AppState, onPray: () -> Unit, onShareStreak: (Int) -> Unit) {
    val ctx = LocalContext.current
    val faith = state.user.contentMode.isFaith
    val streaks by viewModel.friendStreaks.collectAsState()
    val done = state.prayerDone.any { it }
    val streak = state.prayerStreakDays
    var creating by remember { mutableStateOf(false) }
    LaunchedEffect(streaks.size) { creating = false }

    GlassCard(modifier = Modifier.padding(horizontal = 20.dp)) {
        if (!done) {
            Text("Today's step", color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(if (faith) "3 minutes of prayer with Grace" else "3 quiet minutes with Grace", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            if (faith) Text("My Grace Is Enough", color = TextSecondary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(if (streak > 0) "Keep your streak going today." else if (faith) "One short prayer starts your streak." else "One short practice starts your streak.",
                color = TextMuted, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            StreakButton(if (faith) "Pray now" else "Start now", primary = true, modifier = Modifier.fillMaxWidth(), onClick = onPray)
            Text(if (faith) "I already prayed today" else "I already did it today", color = HarmonyPeachItalic, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().clickable { viewModel.markNextPrayer() }.padding(vertical = 12.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Check, contentDescription = null, tint = GoldText, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Done for today", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                // Tapped by mistake: takes back the prayer marked last (and the streak, when it was today's only one).
                Text("Undo", color = TextMuted, fontSize = 13.sp, modifier = Modifier.clickable { viewModel.undoLastPrayer() }.padding(8.dp))
            }
            Spacer(Modifier.height(4.dp))
            Text(if (streak == 1) "1 day in a row" else "$streak days in a row", color = TextMuted, fontSize = 13.sp)
            if (streak in STREAK_SHARE_DAYS) {
                Spacer(Modifier.height(12.dp))
                StreakButton("Share your streak", primary = true, modifier = Modifier.fillMaxWidth()) { onShareStreak(streak) }
            } else if (streaks.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("A friend makes it easier to come back tomorrow.", color = TextSecondary, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                StreakButton(if (creating) "Making your invite…" else "Keep it going with a friend", primary = true, modifier = Modifier.fillMaxWidth()) {
                    if (!creating) { creating = true; viewModel.createFriendStreak { code -> creating = false; shareFriendInvite(ctx, code, faith) } }
                }
            }
        }
    }
}
