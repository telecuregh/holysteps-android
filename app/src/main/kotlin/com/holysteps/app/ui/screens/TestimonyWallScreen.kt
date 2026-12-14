package com.holysteps.app.ui.screens

import com.holysteps.app.ui.premium.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.MoreVert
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
import androidx.compose.ui.window.Dialog
import com.holysteps.app.data.*
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Public, Instagram-style scrollable feed where anyone can share a testimony
 * or a prayer request, react with "praying", and comment — unlike Cycle
 * Circles (a private 12-person group), this is open to the whole community.
 *
 * Deliberately text + reactions only, no photo/video: Firebase Storage would
 * be needed for media uploads, and new Firebase projects can only turn
 * Storage on after moving to the paid Blaze plan — so media stays out unless
 * the user explicitly opts into that upgrade.
 *
 * Moderation is lighter than Cycle Circles' (there's no single moderator for
 * a public wall): the author can always delete their own post, and a post
 * that a few independent viewers report is hidden from everyone but its
 * author (see TESTIMONY_REPORT_HIDE_THRESHOLD). A prayer request flagged by
 * the same keyword pass as Cycle Circles is never hidden — community support
 * is the point — it just also shows a gentle crisis-resource note.
 */
@Composable
fun TestimonyWallScreen(viewModel: AppViewModel, state: AppState, onBack: () -> Unit, onNavigate: (String) -> Unit = {}) {
    val wall by viewModel.testimonyWall.collectAsState()
    val crisisHold by viewModel.communityCrisis.collectAsState()
    // Saved across rotation and process death, so a half-written post is never lost.
    var showCompose by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var showAnswer by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    val question = remember { DailyQuestion.today() }
    val myUid = state.firebaseUid

    var reportingPost by remember { mutableStateOf<Pair<String, TestimonyPostDoc>?>(null) }
    var reportingComment by remember { mutableStateOf<Pair<String, TestimonyCommentDoc>?>(null) }
    // Blocking is its own action, apart from reporting (Google Play's user-generated content policy): it hides
    // everything that person posts on this phone, and they aren't told.
    var blocking by remember { mutableStateOf<Pair<String, String>?>(null) }   // authorKey to the name shown
    val hidden = state.hiddenPeople
    val mine = wall.myPostIds
    val visiblePosts = remember(wall.posts, wall.filter, mine, hidden) {
        wall.posts.filter { (postId, post) ->
            (postId in mine || post.reportCount < TESTIMONY_REPORT_HIDE_THRESHOLD) &&
                (postId in mine || post.authorKey !in hidden) &&
                when (wall.filter) {
                    TestimonyFilter.ALL -> true
                    TestimonyFilter.QUESTION -> post.type == TestimonyType.DISCUSSION.name && DailyQuestion.isToday(post.createdAt)
                    TestimonyFilter.TESTIMONIES -> post.type == TestimonyType.TESTIMONY.name
                    TestimonyFilter.PRAYER_REQUESTS -> post.type == TestimonyType.PRAYER_REQUEST.name
                    TestimonyFilter.MINE -> postId in mine
                }
        }
    }

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = TextMuted) }
            Column(Modifier.weight(1f)) {
                Text("🕊️ TESTIMONY & PRAYER WALL", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Share what God is doing", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            Button(onClick = { showCompose = true }, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                Text("+ Share", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }

        if (state.isOffline) {
            OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        }

        LazyRow(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(TestimonyFilter.entries.toList()) { f ->
                val selected = f == wall.filter
                Box(
                    Modifier.clip(RoundedCornerShape(12.dp))
                        .background(if (selected) GoldPrimary.copy(alpha = 0.25f) else BgSurface)
                        .border(1.dp, if (selected) GoldPrimary else NeutralOverlay(0.08f), RoundedCornerShape(12.dp))
                        .clickable { viewModel.setTestimonyFilter(f) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(f.label, color = if (selected) GoldText else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Today's question: everyone answers the same one.
        GlassCard(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp).fillMaxWidth()
                .clickable { viewModel.setTestimonyFilter(TestimonyFilter.QUESTION) },
            glow = HarmonyGoldButton,
            warm = true
        ) {
            Text("💬 TODAY'S QUESTION", color = HarmonyAccent, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, letterSpacing = 1.2.sp)
            Spacer(Modifier.height(4.dp))
            Text(question, color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, lineHeight = 21.sp)
            Spacer(Modifier.height(8.dp))
            val answers = wall.posts.count { it.second.type == TestimonyType.DISCUSSION.name && DailyQuestion.isToday(it.second.createdAt) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (answers == 0) "Be the first to answer" else "$answers answer${if (answers == 1) "" else "s"} today", color = TextMuted, fontSize = 12.sp, modifier = Modifier.weight(1f))
                Button(onClick = { showAnswer = true }, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                    Text("Answer", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        if (wall.loading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = GoldPrimary) }
        } else if (visiblePosts.isEmpty()) {
            Column(
                Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
            ) {
                Text("🕊️", fontSize = 48.sp)
                Spacer(Modifier.height(12.dp))
                Text("No posts yet", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text("Be the first to share a testimony or a prayer request.", color = TextMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Button(onClick = { showCompose = true }, colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary))) {
                    Text("Share something", color = onAccent(GoldPrimary), fontWeight = FontWeight.Bold)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
                items(visiblePosts, key = { it.first }) { (postId, post) ->
                    TestimonyCard(
                        post = post,
                        isMine = postId in mine,
                        isPraying = postId in wall.prayingIds,
                        onTogglePraying = { viewModel.togglePrayingFor(postId) },
                        onOpenComments = { viewModel.openTestimonyComments(postId) },
                        onDelete = { viewModel.deleteTestimony(postId) },
                        onReport = { reportingPost = postId to post },
                        onBlock = { blocking = post.authorKey to (if (post.anonymous) "this person" else post.displayName()) },
                        onMarkAnswered = { note -> viewModel.markTestimonyAnswered(postId, note) }
                    )
                }
            }
        }
    }

    if (showAnswer) {
        AnswerQuestionDialog(question, onPost = { text, anon -> viewModel.postTestimony(TestimonyType.DISCUSSION, text, anon); showAnswer = false },
            onDismiss = { showAnswer = false })
    }

    if (showCompose) {
        ComposeTestimonyDialog(
            onPost = { type, text, anon -> viewModel.postTestimony(type, text, anon); showCompose = false },
            onDismiss = { showCompose = false }
        )
    }

    // Crisis words in a post or comment: the private crisis card first, before anything is posted or any plan check.
    if (crisisHold != null) {
        com.holysteps.app.ui.components.CommunityCrisisDialog(
            onShare = { viewModel.publishAfterCrisisCard() },
            onSafetyPlan = { viewModel.dismissCommunityCrisis(); onNavigate(com.holysteps.app.data.CrisisWords.SAFETY_PLAN_ROUTE) },
            onDismiss = { viewModel.dismissCommunityCrisis() }
        )
    }

    if (wall.openPostId.isNotBlank()) {
        TestimonyCommentsDialog(
            myCommentIds = wall.myCommentIds,
            postIsMine = wall.openPostId in mine,
            loading = wall.commentsLoading,
            comments = wall.comments.filter { (id, c) -> id in wall.myCommentIds || c.authorKey !in hidden },
            onPost = { text -> viewModel.postTestimonyComment(wall.openPostId, text, anonymous = false) },
            onDelete = { commentId -> viewModel.deleteTestimonyComment(wall.openPostId, commentId) },
            onReport = { commentId, comment -> reportingComment = commentId to comment },
            onBlock = { comment -> blocking = comment.authorKey to (if (comment.anonymous) "this person" else comment.displayName()) },
            onDismiss = { viewModel.closeTestimonyComments() }
        )
    }

    blocking?.let { (key, who) ->
        AlertDialog(
            onDismissRequest = { blocking = null },
            title = { Text("Block $who?") },
            text = { Text("You won't see their posts or comments anymore. They aren't told. Profile → Hidden people lets you unblock them.") },
            confirmButton = { TextButton(onClick = { viewModel.hidePerson(key, who); blocking = null }) { Text("Block") } },
            dismissButton = { TextButton(onClick = { blocking = null }) { Text("Cancel") } }
        )
    }
    reportingPost?.let { (postId, post) ->
        val who = if (post.anonymous) "this person" else post.displayName()
        ReportDialog(
            title = "Report this post",
            note = "The post goes to the HolySteps team. Posts that several people report are hidden for everyone until we look.",
            hideName = who,
            onDismiss = { reportingPost = null },
            onSend = { reason, details, hide, done ->
                viewModel.reportTestimony(postId)
                viewModel.fileReport(ReportKind.TESTIMONY, reason, "testimonies/$postId", "", post.text, details) { problem ->
                    if (problem == null && hide) viewModel.hidePerson(post.authorKey, who)
                    done(problem)
                }
            }
        )
    }
    reportingComment?.let { (commentId, comment) ->
        val postId = wall.openPostId
        val who = if (comment.anonymous) "this person" else comment.displayName()
        ReportDialog(
            title = "Report this comment",
            note = "The comment goes to the HolySteps team. The person isn't told who reported it.",
            hideName = who,
            onDismiss = { reportingComment = null },
            onSend = { reason, details, hide, done ->
                viewModel.fileReport(ReportKind.COMMENT, reason, "testimonies/$postId/comments/$commentId", "", comment.text, details) { problem ->
                    if (problem == null && hide) viewModel.hidePerson(comment.authorKey, who)
                    done(problem)
                }
            }
        )
    }
}

@Composable
private fun TestimonyCard(
    post: TestimonyPostDoc,
    isMine: Boolean,
    isPraying: Boolean,
    onTogglePraying: () -> Unit,
    onOpenComments: () -> Unit,
    onDelete: () -> Unit,
    onReport: () -> Unit,
    onBlock: () -> Unit,
    onMarkAnswered: (String) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }
    var showAnsweredDialog by remember { mutableStateOf(false) }
    val time = remember(post.createdAt) { SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(post.createdAt)) }
    val isPrayerRequest = post.type == TestimonyType.PRAYER_REQUEST.name
    val isAnswer = post.type == TestimonyType.DISCUSSION.name

    GlassCard(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        glow = if (post.answered) HarmonyRingBody else HarmonyRingFaith
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(CircleShape)
                    .background((if (isPrayerRequest) PinkCycle else GoldPrimary).copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) { Text(if (isPrayerRequest) "🙏" else if (isAnswer) "💬" else "🎉", fontSize = 16.sp) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(post.displayName(), color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                Text(
                    "${if (isPrayerRequest) "Prayer Request" else if (isAnswer) "Answer" else "Testimony"} · $time",
                    color = TextSubtle, fontSize = 11.sp
                )
            }
            if (post.answered) {
                Box(
                    Modifier.clip(RoundedCornerShape(8.dp)).background(GreenPrimary.copy(alpha = 0.2f))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) { Text("ANSWERED 🙌", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.width(4.dp))
            }
            Box {
                IconButton(onClick = { showMenu = true }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.MoreVert, null, tint = TextSubtle, modifier = Modifier.size(18.dp))
                }
                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                    if (isMine) {
                        DropdownMenuItem(text = { Text("Delete") }, onClick = { showMenu = false; onDelete() })
                    } else {
                        DropdownMenuItem(text = { Text("Report") }, onClick = { showMenu = false; onReport() })
                        if (post.authorKey.isNotBlank()) DropdownMenuItem(text = { Text("Block this person") }, onClick = { showMenu = false; onBlock() })
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        if (isAnswer) Text("Q: " + DailyQuestion.forDay(DailyQuestion.dayOf(post.createdAt)), color = GoldText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(bottom = 4.dp))
        Text(post.text, color = TextPrimary, fontSize = 14.sp, lineHeight = 19.sp)

        if (post.answered && post.answeredNote.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(GreenPrimary.copy(alpha = 0.1f)).padding(10.dp)
            ) {
                Text("🙌 Answered", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(2.dp))
                Text(post.answeredNote, color = TextPrimary, fontSize = 13.sp, lineHeight = 18.sp)
            }
        }

        if (post.flagged) {   // every post type with crisis words, not only prayer requests
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                    .background(Warning.copy(alpha = 0.12f)).padding(10.dp)
            ) {
                Text(
                    "If you're going through something heavy right now, please also talk to someone today — a friend, a pastor, or a counselor. If you're thinking about ending your life or you're in danger, call your local emergency number now, or reach out to a crisis line where you live.",
                    color = TextPrimary, fontSize = 11.sp, lineHeight = 15.sp
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable { onTogglePraying() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (isPraying) "🙏" else "🤲", fontSize = 15.sp)
                Spacer(Modifier.width(5.dp))
                Text(
                    if (post.prayingCount <= 0L) "Praying" else "Praying (${post.prayingCount})",
                    color = if (isPraying) PinkCycle else TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.width(14.dp))
            Row(
                Modifier.clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenComments() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("💬", fontSize = 15.sp)
                Spacer(Modifier.width(5.dp))
                Text(
                    if (post.commentCount <= 0) "Comment" else "Comments (${post.commentCount})",
                    color = TextMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.weight(1f))
            if (isMine && isPrayerRequest && !post.answered) {
                TextButton(onClick = { showAnsweredDialog = true }, contentPadding = PaddingValues(horizontal = 6.dp)) {
                    Text("Mark answered", color = GreenText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showAnsweredDialog) {
        MarkAnsweredDialog(
            onConfirm = { note -> onMarkAnswered(note); showAnsweredDialog = false },
            onDismiss = { showAnsweredDialog = false }
        )
    }
}

@Composable
private fun MarkAnsweredDialog(onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var note by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SolidSurface,
        title = { Text("Mark as answered 🙌", color = TextPrimary) },
        text = {
            Column {
                Text("Want to share how God answered this? (optional)", color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = note, onValueChange = { note = it.take(300) },
                    placeholder = { Text("What happened…", color = TextSubtle) },
                    minLines = 2, maxLines = 5,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = GreenPrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(note) }) { Text("Mark answered", color = GreenText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

@Composable
private fun ComposeTestimonyDialog(onPost: (TestimonyType, String, Boolean) -> Unit, onDismiss: () -> Unit) {
    var type by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(TestimonyType.TESTIMONY) }
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var anonymous by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(18.dp)
        ) {
            Text("Share with the community", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(14.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(TestimonyType.TESTIMONY, TestimonyType.PRAYER_REQUEST).forEach { t ->
                    val selected = t == type
                    Box(
                        Modifier.clip(RoundedCornerShape(12.dp))
                            .background(if (selected) (if (t == TestimonyType.PRAYER_REQUEST) PinkCycle else GoldPrimary).copy(alpha = 0.22f) else BgDark)
                            .border(1.dp, if (selected) (if (t == TestimonyType.PRAYER_REQUEST) PinkCycle else GoldPrimary) else NeutralOverlay(0.1f), RoundedCornerShape(12.dp))
                            .clickable { type = t }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("${t.emoji} ${t.label}", color = if (selected) TextPrimary else TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
                value = text, onValueChange = { text = it.take(600) },
                placeholder = {
                    Text(
                        if (type == TestimonyType.TESTIMONY) "What is God doing in your life?" else "What would you like prayer for?",
                        color = TextSubtle
                    )
                },
                minLines = 4, maxLines = 8,
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                    focusedBorderColor = GoldPrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                )
            )
            Text("${text.length}/600", color = TextSubtle, fontSize = 11.sp, modifier = Modifier.align(Alignment.End).padding(top = 2.dp))

            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.fillMaxWidth().clickable { anonymous = !anonymous }.padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Switch(
                    checked = anonymous, onCheckedChange = { anonymous = it },
                    colors = SwitchDefaults.colors(checkedTrackColor = accentTrack(GoldPrimary))
                )
                Spacer(Modifier.width(8.dp))
                Text("Post anonymously", color = TextMuted, fontSize = 13.sp)
            }

            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
                Spacer(Modifier.width(6.dp))
                Button(
                    onClick = { if (text.isNotBlank()) onPost(type, text, anonymous) },
                    colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary)),
                    enabled = text.isNotBlank()
                ) { Text("Share", color = onAccent(GoldPrimary), fontWeight = FontWeight.Bold) }
            }
        }
    }
}

@Composable
private fun TestimonyCommentsDialog(
    myCommentIds: Set<String>,
    postIsMine: Boolean,
    loading: Boolean,
    comments: List<Pair<String, TestimonyCommentDoc>>,
    onPost: (String) -> Unit,
    onDelete: (String) -> Unit,
    onReport: (String, TestimonyCommentDoc) -> Unit,
    onBlock: (TestimonyCommentDoc) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = 480.dp)
                .clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Comments", color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, null, tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))

            Box(Modifier.weight(1f, fill = false)) {
                if (loading) {
                    Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GoldPrimary, modifier = Modifier.size(22.dp))
                    }
                } else if (comments.isEmpty()) {
                    Text("No comments yet.", color = TextSubtle, fontSize = 12.sp, modifier = Modifier.padding(vertical = 16.dp))
                } else {
                    LazyColumn(Modifier.heightIn(max = 300.dp)) {
                        items(comments, key = { it.first }) { (commentId, comment) ->
                            val isMineComment = commentId in myCommentIds
                            val canDelete = isMineComment || postIsMine
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(comment.displayName(), color = GoldText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                    Text(comment.text, color = TextPrimary, fontSize = 13.sp, lineHeight = 17.sp)
                                }
                                if (canDelete) {
                                    IconButton(onClick = { onDelete(commentId) }, modifier = Modifier.size(24.dp)) {
                                        Icon(Icons.Default.Delete, null, tint = TextSubtle, modifier = Modifier.size(14.dp))
                                    }
                                }
                                if (!isMineComment) {
                                    IconButton(onClick = { onReport(commentId, comment) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Flag, "Report this comment", tint = TextSubtle, modifier = Modifier.size(14.dp))
                                    }
                                    if (comment.authorKey.isNotBlank()) IconButton(onClick = { onBlock(comment) }, modifier = Modifier.size(32.dp)) {
                                        Icon(Icons.Default.Block, "Block this person", tint = TextSubtle, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = draft, onValueChange = { draft = it.take(300) },
                    placeholder = { Text("Add a comment…", color = TextSubtle) },
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary,
                        focusedBorderColor = GoldPrimary, unfocusedBorderColor = NeutralOverlay(0.2f)
                    )
                )
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { if (draft.isNotBlank()) { onPost(draft); draft = "" } }) {
                    Text("➤", color = GoldPrimary.readable(), fontSize = 20.sp)
                }
            }
        }
    }
}


@Composable
private fun AnswerQuestionDialog(question: String, onPost: (String, Boolean) -> Unit, onDismiss: () -> Unit) {
    var text by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    var anonymous by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(20.dp)).background(SolidSurface).padding(18.dp)) {
            Text("💬 Today's question", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(question, color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, lineHeight = 22.sp)
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(value = text, onValueChange = { text = it.take(600) }, placeholder = { Text("Your answer") },
                modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp))
            Text("${text.length}/600", color = TextMuted, fontSize = 11.sp, modifier = Modifier.align(Alignment.End))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = anonymous, onCheckedChange = { anonymous = it })
                Text("Post anonymously", color = TextSecondary, fontSize = 13.sp)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) }
                Button(onClick = { onPost(text.trim(), anonymous) }, enabled = text.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = accentFill(GoldPrimary))) {
                    Text("Share", color = onAccent(GoldPrimary), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
