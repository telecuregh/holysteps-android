package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
 * Moderated small support groups (max 12 members). Free feature — the real
 * guardrail here is moderation, not a paywall. A post flagged by the simple
 * safety keyword pass (circlePostNeedsFlag) shows a notice to the moderator;
 * the moderator or the post's own author can hide or delete it.
 */
@Composable
fun CycleCirclesScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val circles by viewModel.cycleCircles.collectAsState()
    val crisisHold by viewModel.communityCrisis.collectAsState()
    var showCreate by remember { mutableStateOf(false) }
    var showJoin by remember { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    var anonymous by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<Pair<String, CycleCirclePostDoc>?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var openedId by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    var openNext by remember { mutableStateOf(false) }
    LaunchedEffect(circles.selectedCircleId) { if (openNext && circles.selectedCircleId.isNotBlank()) { openedId = circles.selectedCircleId; openNext = false } }
    if (openedId != null && circles.myCircles.none { it.id == openedId } && !circles.loading) openedId = null
    androidx.activity.compose.BackHandler(enabled = openedId != null) { openedId = null }
    val openedName = circles.myCircles.firstOrNull { it.id == openedId }?.name

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (openedId != null) openedId = null else onBack() }) { Icon(Icons.Default.ArrowBack, "Back", tint = TextMuted) }
            Column(Modifier.weight(1f)) {
                Text("💗 CYCLE CIRCLES", color = PinkCycle.readable(), fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text(if (openedId != null) openedName?.ifBlank { null } ?: "Your circle" else "Your circles", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            if (openedId == null) {
                TextButton(onClick = { showJoin = true }) { Text("Join", color = PinkCycle.readable(), fontSize = 13.sp) }
                TextButton(onClick = { showCreate = true }) { Text("+ New", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        if (circles.myCircles.isEmpty()) {
            if (circles.loading) {
                if (state.isOffline) {
                    OfflineEmptyState(text = "You're offline. Your circles will load once you're back online.")
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = PinkCycle) }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
                ) {
                    Text("💗", fontSize = 48.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("No circles yet", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(6.dp))
                    Text("Up to 12 people, moderated, just for support. Start one or join with a code.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(8.dp))
                    Text(CIRCLE_RULES, color = TextSubtle, fontSize = 11.sp, lineHeight = 15.sp, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(20.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { showJoin = true }, colors = ButtonDefaults.buttonColors(containerColor = SolidSurface)) { Text("Join with code") }
                        Button(onClick = { showCreate = true }, colors = ButtonDefaults.buttonColors(containerColor = PinkCycle)) { Text("Start a circle") }
                    }
                }
            }
        } else {
            if (openedId == null) {
                // This person's circles, each by its name, tapped to go in.
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(circles.myCircles, key = { it.id }) { c ->
                        GlassCard(Modifier.fillMaxWidth().clickable { viewModel.selectCycleCircle(c.id); openedId = c.id }) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("💗", fontSize = 26.sp)
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(c.name.ifBlank { "Our Circle" }, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                                    Text("${c.memberCount} member${if (c.memberCount == 1) "" else "s"}", color = TextMuted, fontSize = 12.sp)
                                }
                                Text("Open ›", color = PinkCycle.readable(), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
            val myUid = state.firebaseUid
            val doc = circles.doc
            val isModerator = doc?.moderatorUid == myUid

            if (doc != null) {
                Row(
                    Modifier.padding(horizontal = 20.dp, vertical = 2.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${doc.memberUids.size}/$CYCLE_CIRCLE_MAX_MEMBERS members",
                        color = TextSubtle, fontSize = 11.sp, modifier = Modifier.weight(1f)
                    )
                    InviteCodeRow(code = doc.inviteCode, label = "Code")
                }
                if (isModerator && doc.memberUids.size > 1) ManageMembersButton(
                    members = doc.memberUids.mapIndexed { i, u -> u to doc.memberNames.getOrElse(i) { "" } }, myUid = myUid,
                    onRemove = { viewModel.removeGroupMember("cycleCircle", circles.selectedCircleId, it) },
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                if (!isModerator) TextButton(onClick = { confirmLeave = true }, modifier = Modifier.padding(horizontal = 12.dp)) {
                    Text("Leave circle", color = TextMuted, fontSize = 12.sp)
                }
            }

            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                if (doc != null && circles.selectedCircleId.isNotBlank()) {
                    item(key = "live_${circles.selectedCircleId}") {
                        LiveRoomsCard(
                            group = com.holysteps.app.live.LiveGroup.sealed(com.holysteps.app.live.LiveGroupType.CYCLE, circles.selectedCircleId, doc.name.ifBlank { "your circle" }, doc.moderatorUid, movedFrom = com.holysteps.app.data.SealedKeys.str(androidx.compose.ui.platform.LocalContext.current, "movedFrom:${circles.selectedCircleId}")),
                            state = state,
                            onOpenRoom = { viewModel.openRoute("live_room") },
                            onUpgrade = { viewModel.showPaywall(PaywallReason.LIVE_ROOMS) },
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                    }
                }
                if (circles.posts.isEmpty()) {
                    item {
                        Text("No posts yet — be the first to share something.", color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(vertical = 24.dp), textAlign = TextAlign.Center)
                    }
                }
                val myPseudonym = viewModel.circlePseudonym(circles.selectedCircleId)
                items(circles.posts.filter { (_, p) -> p.authorUid == myUid || p.authorUid.isBlank() || p.authorUid !in state.hiddenPeople }, key = { it.first }) { (postId, post) ->
                    val mine = post.authorUid == myUid || (post.pseudonym.isNotBlank() && post.pseudonym == myPseudonym)
                    if (!post.hidden) {
                        CirclePostRow(
                            post = if (post.pseudonym.isNotBlank() && post.authorName.isBlank()) post.copy(authorName = "A member") else post,
                            canModerate = isModerator || mine,
                            onReport = if (!mine) ({ reporting = postId to post }) else null,
                            onHide = { viewModel.moderateCirclePost(postId, hide = true) },
                            onDelete = { viewModel.deleteCirclePost(postId) }
                        )
                    } else if (isModerator) {
                        CirclePostRow(
                            post = post, hiddenNotice = true, canModerate = true,
                            onHide = { viewModel.moderateCirclePost(postId, hide = false) },
                            onDelete = { viewModel.deleteCirclePost(postId) }
                        )
                    }
                }
            }

            if (circles.selectedCircleId.isNotBlank()) {
                val prompt = remember(circles.selectedCircleId, circles.myCircles) { circlePromptToday(circles.selectedCircleId, circles.myCircles.firstOrNull { it.id == circles.selectedCircleId }?.name.orEmpty()) }
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PinkCycle.copy(alpha = 0.12f))
                        .clickable { draft = prompt }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("💭", fontSize = 16.sp)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("TODAY'S PROMPT", color = PinkCycle.readable(), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(prompt, color = TextPrimary, fontSize = 12.sp, lineHeight = 16.sp)
                    }
                }
            }

            if (circles.selectedCircleId.isNotBlank()) Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp).clickable { anonymous = !anonymous },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
                Text("Post without my name", color = TextMuted, fontSize = 12.sp)
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it },
                    placeholder = { Text("Share something with the circle…", color = TextSubtle) },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = PinkCycle, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { if (draft.isNotBlank()) { viewModel.postToCycleCircle(draft, anonymous); draft = "" } }) {
                    Text("➤", color = PinkCycle.readable(), fontSize = 20.sp)
                }
            }
            Text(CIRCLE_RULES, color = TextSubtle, fontSize = 11.sp, lineHeight = 14.sp, modifier = Modifier.padding(horizontal = 20.dp))
            }
        }
    }

    reporting?.let { (postId, post) ->
        val who = post.authorName.ifBlank { "this member" }
        val circleId = circles.selectedCircleId
        com.holysteps.app.ui.components.ReportDialog(
            title = "Report this post",
            note = "It goes to the HolySteps team and the circle's moderator can remove it. $who isn't told who reported it.",
            hideName = if (post.authorName == "A member" || post.authorUid.isBlank()) null else who,
            onDismiss = { reporting = null },
            onSend = { reason, details, hide, done ->
                viewModel.fileReport(com.holysteps.app.data.ReportKind.SG_ITEM, reason, "sg/$circleId/items/$postId", post.authorUid, post.text, details) { problem ->
                    if (problem == null && hide) viewModel.hidePerson(post.authorUid, who)
                    done(problem)
                }
            }
        )
    }
    // Crisis words in a post: the private crisis card first, before anything is posted or any plan check.
    if (crisisHold != null) {
        com.holysteps.app.ui.components.CommunityCrisisDialog(
            onShare = { viewModel.publishAfterCrisisCard() },
            onSafetyPlan = { viewModel.dismissCommunityCrisis(); onNavigate(com.holysteps.app.data.CrisisWords.SAFETY_PLAN_ROUTE) },
            onDismiss = { viewModel.dismissCommunityCrisis() }
        )
    }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false },
        title = { Text("Leave this circle?") },
        text = { Text("You'll stop seeing its posts. You can join again with the code.") },
        confirmButton = { TextButton(onClick = { confirmLeave = false; viewModel.leaveCycleCircle() }) { Text("Leave", color = Warning) } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Stay") } }
    )
    if (showCreate) {
        CreateNamedGroupDialog(
            title = "Start a circle", label = "Circle name (optional)", placeholder = "Our Circle",
            onCreate = { name -> openNext = true; viewModel.createCycleCircle(name); showCreate = false },
            onDismiss = { showCreate = false }
        )
    }
    if (showJoin) {
        JoinByCodeDialog(
            title = "Join a circle",
            onJoin = { code -> openNext = true; viewModel.joinCycleCircleByCode(code); showJoin = false },
            onDismiss = { showJoin = false }
        )
    }
}

@Composable
private fun CirclePostRow(
    post: CycleCirclePostDoc,
    canModerate: Boolean,
    onReport: (() -> Unit)? = null,
    onHide: () -> Unit,
    onDelete: () -> Unit,
    hiddenNotice: Boolean = false
) {
    val time = remember(post.createdAt) { SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(post.createdAt)) }
    Column(
        Modifier.fillMaxWidth().padding(vertical = 5.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(BgSurface)
            .border(1.dp, if (post.flagged) Warning.copy(alpha = 0.4f) else NeutralOverlay(0.06f), RoundedCornerShape(14.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(post.authorName.ifBlank { "Member" }, color = PinkCycle.readable(), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(time, color = TextSubtle, fontSize = 11.sp)
        }
        Spacer(Modifier.height(4.dp))
        if (hiddenNotice) {
            Text("(Hidden) ${post.text}", color = TextSubtle, fontSize = 13.sp, lineHeight = 18.sp)
        } else {
            Text(post.text, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
        }
        if (post.flagged) {
            Spacer(Modifier.height(6.dp))
            // Only the moderator sees the label, so the person who wrote it isn't shamed for asking for help.
            if (canModerate) Text("⚠️ Flagged for moderator review", color = Warning, fontSize = 11.sp)
            // Readers and the writer see help right away; a small circle's moderator may not be online.
            Text("If you or someone here is thinking about suicide or self-harm, call your local emergency number now, or reach out to a crisis line where you live.",
                color = TextSecondary, fontSize = 11.sp, lineHeight = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
        if (onReport != null && !canModerate) {
            TextButton(onClick = onReport, contentPadding = PaddingValues(0.dp)) { Text("Report or hide", color = TextMuted, fontSize = 11.sp) }
        }
        if (canModerate) {
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (onReport != null) TextButton(onClick = onReport, contentPadding = PaddingValues(0.dp)) { Text("Report", color = TextMuted, fontSize = 11.sp) }
                TextButton(onClick = onHide, contentPadding = PaddingValues(0.dp)) {
                    Text(if (hiddenNotice) "Unhide" else "Hide", color = TextMuted, fontSize = 11.sp)
                }
                TextButton(onClick = onDelete, contentPadding = PaddingValues(0.dp)) {
                    Text("Delete", color = Warning, fontSize = 11.sp)
                }
            }
        }
    }
}

/** House rules for every circle: peer support, not medical care, and where to go in a crisis. */
internal const val CIRCLE_RULES =
    "Circle rules: be kind, keep others' stories private, and share experiences, not medical advice. Members aren't doctors and " +
        "moderators aren't online all the time, so for anything urgent call your doctor, and in a crisis call your local emergency number or a crisis line where you live. " +
        "Don't post names, phone numbers, addresses or photos that could identify anyone."
