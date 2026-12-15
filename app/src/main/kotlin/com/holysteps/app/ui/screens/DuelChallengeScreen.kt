package com.holysteps.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.*
import com.holysteps.app.firebase.FirebaseRepository
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.ChallengeCard
import com.holysteps.app.ui.DuelShare
import com.holysteps.app.ui.DuelShareDialog
import com.holysteps.app.ui.components.*
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// ════════════════════════════════════════════════════════════════════════════
// Shareable Scripture Duel challenges (DUEL-CHALLENGE-CONTRACT.md section 6). Everyone who opens the link plays the same
// questions whenever they like; the score joins a small list. A challenge never changes the duel rating. Not offered
// to Teen Mode (13-17) in this version: the route is hidden for them (TeenProfile) and this screen refuses too.
// ════════════════════════════════════════════════════════════════════════════

private val Gold = Color(0xFFFBBF24)

private fun DuelMode.chIcon() = when (this) {
    DuelMode.BLANKS -> Icons.Outlined.EditNote
    DuelMode.WHERE -> Icons.Outlined.Place
    DuelMode.FINISH -> Icons.Outlined.Extension
    DuelMode.QUIZ -> Icons.Outlined.Quiz
    DuelMode.BOOKS -> Icons.Outlined.AutoStories
    DuelMode.MIX -> Icons.Outlined.Shuffle
}

private fun DuelMode.chHowItGoes(): String =
    if (this == DuelMode.BLANKS) "3 rounds · type the words" else "5 rounds · 15 seconds each · the last counts double"

private fun fillIn(template: String, vararg parts: Any): String =
    parts.foldIndexed(tr(template)) { i, acc, p -> acc.replace("{$i}", p.toString()) }

private fun clock(ms: Long): String = "%d:%02d.%d".format(ms / 60_000, (ms / 1000) % 60, (ms % 1000) / 100)

private fun nowMs() = runCatching { PlanClock.now() }.getOrDefault(System.currentTimeMillis())

private fun closesText(expMs: Long, now: Long): String {
    val d = DuelChallenge.daysLeft(expMs, now)
    return when { d <= 0 -> tr("Closes today"); d == 1 -> tr("Closes in 1 day"); else -> fillIn("Closes in {0} days", d) }
}

private fun shareLink(ctx: Context, code: String) {
    // A fresh Faith Family token for each share (none for teens or when the switch is off).
    val text = DuelChallenge.shareText(code, AppLinks.refCode(), I18n.spanish, com.holysteps.app.data.FaithFamily.mint("duel"))
    runCatching {
        ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), tr("Challenge someone"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        FeatureUse.use("duel_challenge_shared")
    }
}

// ── The buttons on the Duels screen (6.1) ─────────────────────────────────────

/** "Challenge someone", "Have a challenge link?" and "My challenges", under the mode list. Adults only; hidden when the owner switch is off. */
@Composable
fun DuelChallengeEntry(vm: AppViewModel, state: AppState, mode: DuelMode, onNavigate: (String) -> Unit) {
    val teen by TeenMode.band.collectAsState()
    if (!DuelChallenge.maySee(teen == AgeBand.TEEN, DuelChallengeFlag.on)) return
    var create by remember { mutableStateOf(false) }
    var link by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { create = true }, shape = RoundedCornerShape(16.dp), border = BorderStroke(1.dp, Gold.copy(alpha = 0.8f)),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Outlined.Share, contentDescription = null, tint = GoldText, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text("Challenge someone", color = GoldText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        }
        Text("Share a link. Everyone plays the same questions whenever they like.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp, end = 4.dp))
        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { link = true }) { Icon(Icons.Outlined.Link, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Have a challenge link?", color = PurpleText, fontSize = 13.sp) }
            TextButton(onClick = { onNavigate("duel_challenge") }) { Icon(Icons.Outlined.EmojiEvents, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("My challenges", color = PurpleText, fontSize = 13.sp) }
        }
    }
    if (create) CreateChallengeDialog(state, mode, onDismiss = { create = false }, onCreated = { code -> create = false; onNavigate("duel_challenge?code=$code") })
    if (link) ChallengeLinkDialog(onDismiss = { link = false }, onOpen = { code -> link = false; onNavigate("duel_challenge?code=$code") })
}

/** Pick a size, type the name to show, then make the challenge and open the share sheet with its link. */
@Composable
private fun CreateChallengeDialog(state: AppState, mode: DuelMode, onDismiss: () -> Unit, onCreated: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { FirebaseRepository() }
    var size by remember { mutableIntStateOf(DuelChallenge.DEFAULT_SIZE) }
    var name by remember { mutableStateOf(DuelChallengeStore.lastName(ctx)) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() }, containerColor = SolidSurface,
        title = { Text("Challenge someone", color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(mode.chIcon(), null, tint = GoldText, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(10.dp))
                    Column { Text(mode.title, color = TextPrimary, fontWeight = FontWeight.Bold); Text(mode.chHowItGoes(), color = TextMuted, fontSize = 12.sp) }
                }
                Spacer(Modifier.height(14.dp))
                Text("Up to how many players?", color = TextSecondary, fontSize = 13.sp)
                Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DuelChallenge.SIZES.forEach { n ->
                        val on = n == size
                        Box(Modifier.clip(RoundedCornerShape(12.dp)).background(if (on) Gold.copy(alpha = 0.2f) else NeutralOverlay(0.06f))
                            .border(1.dp, if (on) Gold.copy(alpha = 0.8f) else NeutralOverlay(0.12f), RoundedCornerShape(12.dp))
                            .clickable(enabled = !busy) { size = n }.defaultMinSize(minWidth = 48.dp, minHeight = 44.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                            Text("$n", color = if (on) GoldText else TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = name, onValueChange = { name = DuelChallenge.clipName(it); error = null }, singleLine = true, enabled = !busy,
                    label = { Text("Your name (shown to players)") }, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = Gold, unfocusedBorderColor = NeutralOverlay(0.2f))
                )
                Text("Leave it empty to show Player. The server can't read names.", color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
                error?.let { Text(it, color = Warning, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp)) }
                if (busy) { Spacer(Modifier.height(8.dp)); CircularProgressIndicator(color = Gold, modifier = Modifier.size(24.dp)) }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                val clean = DuelChallenge.checkName(name)
                if (clean is DuelChallenge.NameCheck.Bad) { error = tr(clean.message); return@TextButton }
                val ok = (clean as DuelChallenge.NameCheck.Ok).name
                val blocked = DuelChallengeStore.createBlockedBy(DuelChallengeStore.list(ctx), DuelChallengeStore.createdTimes(ctx), nowMs())
                if (blocked != null) { error = fillIn("You have {0} open challenges. Wait for one to close.", blocked); return@TextButton }
                if (state.isOffline) { error = tr("Connect to the internet to make a challenge."); return@TextButton }
                busy = true; error = null
                scope.launch {
                    val code = DuelChallenge.newCode(); val creator = DuelChallenge.newToken(); val player = DuelChallenge.newToken()
                    val exp = withTimeoutOrNull(12_000L) { runCatching { repo.createDuelChallenge(code, mode.id, size, ok, creator) }.getOrNull() }
                    if (exp == null) { busy = false; error = tr("Couldn't make the challenge. Check your connection and try again."); return@launch }
                    val cid = DuelChallenge.cid(code)
                    DuelChallengeStore.put(ctx, DcEntry(cid = cid, code = code, mode = mode.id, max = size, exp = exp, host = true, creatorToken = creator,
                        playerToken = player, myPid = DuelChallenge.pid(cid, player), name = ok, status = DuelChallengeStore.OPEN, addedAt = nowMs()))
                    DuelChallengeStore.setLastName(ctx, ok); DuelChallengeStore.noteCreated(ctx)
                    FeatureUse.use("duel_challenge_created")
                    busy = false
                    shareLink(ctx, code)
                    onCreated(code)
                }
            }) { Text("Create and share", color = PurpleText, fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

/** "Have a challenge link?": a field to type or paste the link or code. The clipboard is read only inside the Paste tap. */
@Composable
fun ChallengeLinkDialog(onDismiss: () -> Unit, onOpen: (String) -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    fun open() {
        val parsed = DuelChallenge.parseLink(text)
        if (parsed == null) error = true else onOpen(parsed.code)
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Have a challenge link?", color = TextPrimary) },
        text = {
            Column {
                OutlinedTextField(
                    value = text, onValueChange = { text = it; error = false }, singleLine = true, label = { Text("Paste or type the code") }, modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = Gold, unfocusedBorderColor = NeutralOverlay(0.2f))
                )
                TextButton(onClick = {
                    // Only here, on the person's own tap: nothing reads the clipboard at launch or in the background.
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val pasted = cm?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString().orEmpty()
                    text = pasted.take(600); error = false
                }) { Icon(Icons.Outlined.ContentPaste, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Paste", color = PurpleText) }
                if (error) Text("That doesn't look like a challenge link.", color = Warning, fontSize = 13.sp)
            }
        },
        confirmButton = { TextButton(onClick = { open() }, enabled = text.isNotBlank()) { Text("Open", color = PurpleText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = TextMuted) } }
    )
}

// ── The screen ────────────────────────────────────────────────────────────────

/** [code] empty: the "My challenges" list. Otherwise that challenge. */
@Composable
fun DuelChallengeScreen(vm: AppViewModel, state: AppState, code: String, onBack: () -> Unit, onNavigate: (String) -> Unit) {
    val band by TeenMode.band.collectAsState()
    val teen = band == AgeBand.TEEN
    var leaveGuard by remember { mutableStateOf<(() -> Unit)?>(null) }
    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { leaveGuard?.invoke() ?: onBack() }) { Icon(Icons.Default.ArrowBack, tr("Back"), tint = TextPrimary) }
            Text("Scripture Duel challenge", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (state.isOffline) OfflineBanner(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
        when {
            teen -> Message("This isn't available in Teen Mode.", Icons.Outlined.Lock)
            !DuelChallengeFlag.on -> Message("Challenges are paused right now. Please try again later.", Icons.Outlined.PauseCircle)
            code.isBlank() -> MyChallengesBody(onNavigate)
            else -> ChallengeBody(vm, state, code, onBack, onNavigate) { leaveGuard = it }
        }
    }
}

@Composable
private fun Message(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, extra: @Composable ColumnScope.() -> Unit = {}) {
    Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = TextMuted, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(12.dp))
        Text(text, color = TextPrimary, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center)
        extra()
    }
}

// ── My challenges (6.5) ───────────────────────────────────────────────────────

@Composable
private fun MyChallengesBody(onNavigate: (String) -> Unit) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf(DuelChallengeStore.list(ctx)) }
    var link by remember { mutableStateOf(false) }
    val now = remember { nowMs() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
        Text("My challenges", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        if (list.isEmpty()) Text("No challenges yet.", color = TextSecondary, fontSize = 15.sp, modifier = Modifier.padding(vertical = 16.dp))
        list.forEach { e ->
            val closed = e.exp in 1..now
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp).clip(RoundedCornerShape(16.dp)).background(BgSurface)
                .border(1.dp, NeutralOverlay(0.12f), RoundedCornerShape(16.dp)).clickable { onNavigate("duel_challenge?code=${e.code}") }.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(DuelMode.of(e.mode).chIcon(), null, tint = GoldText, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(DuelMode.of(e.mode).title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text(if (e.played && e.myS != null) fillIn("Played · {0}", e.myS) else tr("Not played"), color = TextSecondary, fontSize = 13.sp)
                    Text(if (e.exp <= 0L) com.holysteps.app.i18n.trKey("status.open", "Open") else if (closed) tr("Closed") else closesText(e.exp, now), color = TextMuted, fontSize = 12.sp)
                }
                Text(if (closed) "Closed" else if (e.played) "Played" else com.holysteps.app.i18n.trKey("status.open", "Open"), color = if (closed) TextMuted else GoldText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { DuelChallengeStore.forget(ctx, e.cid); list = DuelChallengeStore.list(ctx) }) {
                    Icon(Icons.Outlined.Close, tr("Forget this challenge"), tint = TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }
        TextButton(onClick = { link = true }) { Icon(Icons.Outlined.Link, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Have a challenge link?", color = PurpleText) }
    }
    if (link) ChallengeLinkDialog(onDismiss = { link = false }, onOpen = { link = false; onNavigate("duel_challenge?code=$it") })
}

// ── One challenge (6.3) ───────────────────────────────────────────────────────

private enum class Load { LOADING, READY, NOT_FOUND, OFFLINE }

@Composable
private fun ChallengeBody(vm: AppViewModel, state: AppState, code: String, onBack: () -> Unit, onNavigate: (String) -> Unit, setLeaveGuard: ((() -> Unit)?) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { FirebaseRepository() }
    val cid = remember(code) { DuelChallenge.cid(code) }
    val pool = remember { DuelPoolAsset.get(ctx) }
    var entry by remember(code) { mutableStateOf(DuelChallengeStore.get(ctx, cid)) }
    var challenge by remember(code) { mutableStateOf<DcChallenge?>(null) }
    var rows by remember(code) { mutableStateOf<List<DuelChallenge.Row>>(emptyList()) }
    var load by remember(code) { mutableStateOf(Load.LOADING) }
    var retry by remember { mutableIntStateOf(0) }
    var playing by remember(code) { mutableStateOf(false) }
    var justPlayed by remember(code) { mutableStateOf(false) }
    var posting by remember(code) { mutableStateOf(false) }
    var nameText by remember(code) { mutableStateOf(entry?.name?.takeIf { it.isNotEmpty() } ?: DuelChallengeStore.lastName(ctx)) }
    var nameError by remember { mutableStateOf<String?>(null) }

    fun save(e: DcEntry) { entry = e; DuelChallengeStore.put(ctx, e) }

    // Read the challenge: from the server, or from the phone's cache when it has seen it. No network and no cache: wait.
    LaunchedEffect(code, retry, state.isOffline) {
        if (challenge == null) load = Load.LOADING
        when (val r = repo.getDuelChallenge(code)) {
            is FirebaseRepository.DcRead.Found -> {
                challenge = r.challenge; load = Load.READY
                val e = entry
                if (e == null || e.exp <= 0L) {
                    val token = e?.playerToken?.ifEmpty { null } ?: DuelChallenge.newToken()
                    save((e ?: DcEntry(cid = cid, code = code, mode = r.challenge.mode, addedAt = nowMs())).copy(
                        mode = r.challenge.mode, pv = r.challenge.pv, max = r.challenge.max, exp = r.challenge.expMs, playerToken = token,
                        myPid = DuelChallenge.pid(cid, token), status = DuelChallengeStore.OPEN))
                    FeatureUse.use("duel_challenge_opened")
                }
            }
            FirebaseRepository.DcRead.NotFound -> load = Load.NOT_FOUND
            FirebaseRepository.DcRead.Offline -> {
                if (challenge == null) load = Load.OFFLINE
                // Remember the code: the app opens this challenge when the network is back.
                if (entry == null) save(DcEntry(cid = cid, code = code, mode = "mix", status = DuelChallengeStore.PENDING, addedAt = nowMs()))
            }
        }
    }
    // Live: the counter and the list.
    LaunchedEffect(code, load == Load.READY) {
        if (load != Load.READY) return@LaunchedEffect
        launch { repo.observeDuelChallenge(code).collect { c -> if (c != null) challenge = c } }
        repo.observeDuelResults(code).collect { r -> rows = r }
    }
    // A result sent while offline: once it shows in the list it is posted; if the challenge closed first, say so.
    LaunchedEffect(rows, challenge) {
        val e = entry ?: return@LaunchedEffect
        if (e.status != DuelChallengeStore.QUEUED || e.myPid.isEmpty()) return@LaunchedEffect
        if (rows.any { it.pid == e.myPid }) save(e.copy(status = DuelChallengeStore.PLAYED))
        else if (challenge?.let { it.expMs in 1..nowMs() } == true && repo.duelResultExists(cid, e.myPid) == false) save(e.copy(status = DuelChallengeStore.NOT_POSTED))
    }

    val e = entry
    val ch = challenge
    val mode = DuelMode.of(ch?.mode ?: e?.mode)

    // Finish: pad the rounds not played with timeouts, post once, keep the result on the phone.
    fun finish(answers: List<DcAnswer>) {
        val cur = entry ?: return
        val c = challenge ?: return
        val limit = DuelChallenge.limitMs(c.mode)
        val all = answers + List((DuelChallenge.roundCount(c.mode) - answers.size).coerceAtLeast(0)) { DcAnswer(0, limit, 0) }
        val t = DuelChallenge.total(c.mode, all)
        val ms = DuelChallenge.postedMs(c.mode, t.ms)
        justPlayed = true; playing = false
        FeatureUse.use("duel_challenge_played")
        val done = cur.copy(status = DuelChallengeStore.QUEUED, myS = t.s, myMs = ms, myC = t.c, roundsDone = all.size, answers = all)
        save(done)
        if (!DuelChallenge.plausible(c.mode, t.s, t.c, ms)) { save(done.copy(status = DuelChallengeStore.NOT_POSTED)); return }
        val app = ctx.applicationContext
        scope.launch {
            posting = true
            val r = repo.postDuelResult(code, c.expMs, cur.name, t.s, ms, t.c, cur.playerToken) { later ->
                val s = when (later) {
                    FirebaseRepository.DcPost.POSTED -> DuelChallengeStore.PLAYED
                    FirebaseRepository.DcPost.REJECTED -> DuelChallengeStore.NOT_POSTED
                    FirebaseRepository.DcPost.QUEUED -> null
                }
                if (s != null) DuelChallengeStore.get(app, cid)?.let { x -> DuelChallengeStore.put(app, x.copy(status = s)); entry = x.copy(status = s) }
            }
            posting = false
            val s = when (r) { FirebaseRepository.DcPost.POSTED -> DuelChallengeStore.PLAYED; FirebaseRepository.DcPost.REJECTED -> DuelChallengeStore.NOT_POSTED; else -> DuelChallengeStore.QUEUED }
            DuelChallengeStore.get(ctx, cid)?.let { save(it.copy(status = s)) }
        }
    }

    // Leaving while playing asks first; the answers so far are counted.
    var confirmLeave by remember { mutableStateOf(false) }
    val leaving = playing
    LaunchedEffect(leaving) { setLeaveGuard(if (leaving) ({ confirmLeave = true }) else null) }
    DisposableEffect(Unit) { onDispose { setLeaveGuard(null) } }
    androidx.activity.compose.BackHandler(enabled = leaving) { confirmLeave = true }
    if (confirmLeave) AlertDialog(
        onDismissRequest = { confirmLeave = false }, containerColor = SolidSurface,
        title = { Text("Leave this challenge?", color = TextPrimary) },
        text = { Text("Leave this challenge? Your answers so far will be counted.", color = TextSecondary) },
        confirmButton = { TextButton(onClick = { confirmLeave = false; entry?.let { finish(it.answers) } }) { Text("Leave", color = Warning, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { confirmLeave = false }) { Text("Keep playing", color = TextPrimary) } }
    )

    when {
        load == Load.LOADING -> Column(Modifier.fillMaxWidth().padding(40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Gold); Spacer(Modifier.height(14.dp)); Text("Opening the challenge...", color = TextSecondary)
        }
        load == Load.NOT_FOUND -> Message("We couldn't find this challenge. It may have ended, or the link is incomplete.", Icons.Outlined.SearchOff) {
            TextButton(onClick = onBack) { Text("Done", color = PurpleText) }
        }
        load == Load.OFFLINE -> Message("You're offline. We'll open this challenge when you're back.", Icons.Outlined.CloudOff) {
            TextButton(onClick = { retry++ }) { Text("Try again", color = PurpleText) }
        }
        e == null || ch == null || pool == null -> Message("Challenges are paused right now. Please try again later.", Icons.Outlined.PauseCircle)
        playing -> PlayBody(pool, e, ch, code, onAnswers = { answers -> save(e.copy(status = DuelChallengeStore.PLAYING, roundsDone = answers.size, answers = answers)) }, onFinish = { finish(it) })
        e.status == DuelChallengeStore.PLAYED || e.status == DuelChallengeStore.QUEUED || e.status == DuelChallengeStore.NOT_POSTED ->
            ResultsBody(vm, state, e, ch, rows, code, justPlayed, posting, pool) { onBack() }
        else -> ReadyBody(
            vm, e, ch, rows, code, nameText, nameError, onName = { nameText = DuelChallenge.clipName(it); nameError = null },
            onPlay = {
                val gate = DuelChallenge.gate(ch.pv, ch.players, ch.max, ch.expMs, nowMs())
                if (gate != DuelChallenge.Gate.OPEN && e.roundsDone == 0) return@ReadyBody
                if (e.status != DuelChallengeStore.PLAYING && !e.host) {
                    val c = DuelChallenge.checkName(nameText)
                    if (c is DuelChallenge.NameCheck.Bad) { nameError = tr(c.message); return@ReadyBody }
                    val clean = (c as DuelChallenge.NameCheck.Ok).name
                    DuelChallengeStore.setLastName(ctx, clean); save(e.copy(name = clean, status = DuelChallengeStore.PLAYING))
                } else save(e.copy(status = DuelChallengeStore.PLAYING))
                playing = true
            },
            onFinishNow = { finish(e.answers) }, onNavigate = onNavigate,
        )
    }
}

// ── Ready: the invitation, the Play button and the list so far ───────────────

@Composable
private fun ReadyBody(
    vm: AppViewModel, e: DcEntry, ch: DcChallenge, rows: List<DuelChallenge.Row>, code: String, nameText: String, nameError: String?,
    onName: (String) -> Unit, onPlay: () -> Unit, onFinishNow: () -> Unit, onNavigate: (String) -> Unit,
) {
    val ctx = LocalContext.current
    val mode = DuelMode.of(ch.mode)
    val now = nowMs()
    val gate = DuelChallenge.gate(ch.pv, ch.players, ch.max, ch.expMs, now)
    val resumed = e.roundsDone > 0
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text(if (e.host) tr("You made this challenge.") else if (ch.hostName.isNotBlank()) fillIn("{0} invited you", ch.hostName) else tr("A friend invited you"),
            color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Gold.copy(alpha = 0.10f)).border(1.dp, Gold.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(mode.chIcon(), null, tint = GoldText, modifier = Modifier.size(28.dp)); Spacer(Modifier.width(12.dp))
            Column {
                Text(mode.title, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(mode.chHowItGoes(), color = TextSecondary, fontSize = 13.sp)
                Text(fillIn("{0} of {1} played · {2}", ch.players, ch.max, closesText(ch.expMs, now)), color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
        Spacer(Modifier.height(16.dp))
        when (gate) {
            DuelChallenge.Gate.EXPIRED -> Message("This challenge has ended. Scores are removed after 7 days.", Icons.Outlined.Timer)
            DuelChallenge.Gate.FULL -> Message(fillIn("This challenge is full ({0} players).", ch.max), Icons.Outlined.Groups)
            DuelChallenge.Gate.NEEDS_UPDATE -> Message("Update HolySteps to play this challenge.", Icons.Outlined.SystemUpdate)
            DuelChallenge.Gate.OPEN -> PlayControls(resumed, nameText, nameError, onName, onPlay, onFinishNow, e)
        }
        if (e.host) HostTools(code, e)
        if (gate != DuelChallenge.Gate.NEEDS_UPDATE) {
            Spacer(Modifier.height(16.dp))
            Leaderboard(vm, e, ch, rows, code, limit = 5)
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun PlayControls(resumed: Boolean, nameText: String, nameError: String?, onName: (String) -> Unit, onPlay: () -> Unit, onFinishNow: () -> Unit, e: DcEntry) {
    if (!resumed && !e.host) {
        OutlinedTextField(
            value = nameText, onValueChange = onName, singleLine = true, label = { Text("Your name (shown to players)") }, modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = Gold, unfocusedBorderColor = NeutralOverlay(0.2f))
        )
        nameError?.let { Text(it, color = Warning, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp)) }
        Spacer(Modifier.height(10.dp))
    }
    Button(onClick = onPlay, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold),
        shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth().height(52.dp)) {
        Text(if (resumed) "Continue" else "Play", color = HarmonyOnGold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
    Text("You play once. Your score joins the list.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
    if (resumed) TextButton(onClick = onFinishNow, modifier = Modifier.fillMaxWidth()) { Text("Finish now", color = PurpleText) }
}

/** The host's own tools: the link to copy or share again, and the QR code. */
@Composable
private fun HostTools(code: String, e: DcEntry) {
    val ctx = LocalContext.current
    var qr by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(BgSurface).border(1.dp, NeutralOverlay(0.12f), RoundedCornerShape(16.dp)).padding(14.dp)) {
        Text("Invite more", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(DuelChallenge.display(code), color = TextSecondary, fontSize = 13.sp, modifier = Modifier.padding(top = 2.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = { shareLink(ctx, code) }) { Icon(Icons.Outlined.Share, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Share link", color = PurpleText) }
            TextButton(onClick = {
                (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.setPrimaryClip(ClipData.newPlainText("HolySteps",
                    DuelChallenge.linkFor(code, AppLinks.refCode(), com.holysteps.app.data.FaithFamily.mint("duel")))); copied = true
            }) { Icon(Icons.Outlined.Link, null, tint = PurpleText, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (copied) "Link copied" else "Copy link", color = PurpleText) }
            TextButton(onClick = { qr = true }) { Text("Show QR", color = PurpleText) }
        }
    }
    if (qr) androidx.compose.ui.window.Dialog(onDismissRequest = { qr = false }) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(SolidSurface.copy(alpha = 1f)).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val qrFt = remember { com.holysteps.app.data.FaithFamily.mint("duel") }
            QrCodeImage(content = DuelChallenge.linkFor(code, AppLinks.refCode(), qrFt), sizeDp = 220.dp)
            Spacer(Modifier.height(10.dp)); Text(DuelChallenge.display(code), color = TextMuted, fontSize = 13.sp)
            TextButton(onClick = { qr = false }) { Text("Close", color = PurpleText) }
        }
    }
}

// ── The list (6.3, 10.4) ──────────────────────────────────────────────────────

@Composable
private fun Leaderboard(vm: AppViewModel, e: DcEntry, ch: DcChallenge, rows: List<DuelChallenge.Row>, code: String, limit: Int) {
    val scope = rememberCoroutineScope()
    val repo = remember { FirebaseRepository() }
    var all by remember { mutableStateOf(false) }
    var hide by remember { mutableStateOf<DuelChallenge.Row?>(null) }
    var report by remember { mutableStateOf<DuelChallenge.Row?>(null) }
    var hidden by remember { mutableStateOf(setOf<String>()) }
    val shown = rows.filter { it.pid !in hidden }
    val ranks = DuelChallenge.ranks(shown)
    Text("Leaderboard", color = TextMuted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(8.dp))
    if (shown.isEmpty()) Text("Be the first to play.", color = TextSecondary, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
    shown.take(if (all) 50 else limit).forEachIndexed { i, r ->
        val mine = r.pid == e.myPid
        var menu by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(if (mine) Gold.copy(alpha = 0.12f) else BgSurface)
            .border(1.dp, if (mine) Gold.copy(alpha = 0.6f) else NeutralOverlay(0.10f), RoundedCornerShape(12.dp)).padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${ranks[i]}", color = GoldText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.width(28.dp))
            Column(Modifier.weight(1f)) {
                Text(r.name.ifBlank { tr("Player") }, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val tags = listOfNotNull(if (mine) tr("You") else null, if (mine && e.host) tr("Host") else null).joinToString(" · ")
                if (tags.isNotEmpty()) Text(tags, color = GoldText, fontSize = 11.sp)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("${r.s}", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(clock(r.ms), color = TextMuted, fontSize = 11.sp)
            }
            if (!mine) Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Outlined.MoreVert, tr("More"), tint = TextMuted, modifier = Modifier.size(18.dp)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    if (e.host && e.creatorToken.isNotEmpty()) DropdownMenuItem(text = { Text("Hide this player") }, onClick = { menu = false; hide = r })
                    DropdownMenuItem(text = { Text("Report this name") }, onClick = { menu = false; report = r })
                }
            } else Spacer(Modifier.width(8.dp))
        }
    }
    if (shown.size > limit) TextButton(onClick = { all = !all }) { Text(if (all) "Show less" else "See all", color = PurpleText) }
    hide?.let { r ->
        AlertDialog(
            onDismissRequest = { hide = null }, containerColor = SolidSurface,
            title = { Text("Hide this player", color = TextPrimary) },
            text = { Text("Their score disappears for everyone. This can't be undone.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = {
                hide = null
                scope.launch { runCatching { repo.hideDuelResult(DuelChallenge.cid(code), r.pid, e.creatorToken); hidden = hidden + r.pid } }
            }) { Text("Hide this player", color = Warning, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { hide = null }) { Text("Cancel", color = TextMuted) } }
        )
    }
    report?.let { r ->
        ReportDialog(
            title = "Report this name", note = "The name goes to the HolySteps team. Nothing else from this phone is sent.", hideName = null,
            onDismiss = { report = null },
            onSend = { reason, details, _, done ->
                vm.fileReport(ReportKind.DC_NAME, reason, DuelChallenge.resultPath(DuelChallenge.cid(code), r.pid), "", r.name.take(40), details, done)
            }
        )
    }
}

// ── Playing (6.3 `playing`) ───────────────────────────────────────────────────

@Composable
private fun PlayBody(pool: DcPool, e: DcEntry, ch: DcChallenge, code: String, onAnswers: (List<DcAnswer>) -> Unit, onFinish: (List<DcAnswer>) -> Unit) {
    val rounds = remember(code, ch.mode) { DuelChallenge.rounds(pool, ch.mode, code) }
    var answers by remember(code) { mutableStateOf(e.answers.take(rounds.size)) }
    val idx = answers.size
    // The round shown is the next one not answered; after answering it shows the result and a Next button.
    var last by remember(code) { mutableStateOf<DcAnswer?>(null) }
    val round = rounds.getOrNull(if (last != null) idx - 1 else idx)
    if (round == null) { LaunchedEffect(Unit) { onFinish(answers) }; return }
    val isLast = round.i == rounds.size - 1
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp)) {
        Text(fillIn("Round {0} of {1}", round.i + 1, rounds.size), color = TextMuted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 10.dp))
        key(round.i) {
            val record: (DcAnswer) -> Unit = { a -> val next = answers + a; answers = next; last = a; onAnswers(next) }
            if (round.kind == "blanks") BlanksRound(pool, round, last, record) else ChoiceRound(pool, round, isLast, last, record)
        }
        if (last != null) {
            Spacer(Modifier.height(8.dp))
            Button(onClick = { last = null; if (isLast) onFinish(answers) },
                colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text(if (isLast) "See result" else "Next", color = HarmonyOnGold, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

/** What a choice round asks, in the player's language (the same wording as the live duels). */
private fun choiceQuestion(pool: DcPool, r: DcRound): Pair<String, String> {
    val es = I18n.spanish
    return when (r.kind) {
        "where" -> pool.verse(r.verseId)!!.let { v -> tr("Where is this verse found?") to "“${if (es && v.es.isNotBlank()) v.es else v.en}”" }
        "finish" -> pool.verse(r.verseId)!!.let { v -> tr("Finish the verse") to "“${if (es && v.esA.isNotBlank()) v.esA else v.enA} …”" }
        "quiz" -> tr("Bible Quiz") to quizText(pool, r, r.prompt.orEmpty())
        else -> tr("Books of the Bible") to tr(r.prompt.orEmpty())
    }
}

private fun quizText(pool: DcPool, r: DcRound, english: String): String {
    if (!I18n.spanish) return english
    val q = r.quizIndex?.let { pool.quiz.getOrNull(it) } ?: return english
    if (q.es.size < 5) return english
    if (english == q.q) return q.es[0]
    val i = (listOf(q.a) + q.w).indexOf(english)
    return if (i >= 0) q.es[i + 1] else english
}

private fun choiceOption(pool: DcPool, r: DcRound, option: String): String {
    val es = I18n.spanish
    return when (r.kind) {
        "where" -> pool.verse(option)?.let { v -> if (es && v.esRef.isNotBlank()) v.esRef else v.ref } ?: option
        "finish" -> pool.verse(option)?.let { v -> "… " + if (es && v.esB.isNotBlank()) v.esB else v.enB } ?: option
        "quiz" -> quizText(pool, r, option)
        else -> tr(option)
    }
}

@Composable
private fun ChoiceRound(pool: DcPool, round: DcRound, isLast: Boolean, done: DcAnswer?, onAnswer: (DcAnswer) -> Unit) {
    val limit = DuelChallenge.CHOICE_SECONDS * 1000L
    val startedAt = remember { android.os.SystemClock.elapsedRealtime() }
    var chosen by remember { mutableStateOf<String?>(null) }
    var elapsed by remember { mutableLongStateOf(0L) }
    val answered = done != null || chosen != null
    LaunchedEffect(Unit) {
        while (chosen == null && done == null) {
            elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            if (elapsed >= limit) { chosen = ""; onAnswer(DcAnswer(0, limit, 0)); break }
            kotlinx.coroutines.delay(100)
        }
    }
    val (heading, body) = remember(round) { choiceQuestion(pool, round) }
    if (isLast) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text("Double points!", color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(Gold.copy(alpha = 0.15f)).padding(horizontal = 12.dp, vertical = 4.dp))
    }
    LinearProgressIndicator(progress = { if (answered) 0f else (1f - elapsed.toFloat() / limit).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp).height(6.dp).clip(RoundedCornerShape(3.dp)),
        color = if (!answered && elapsed > limit - 5_000) Warning else Gold, trackColor = NeutralOverlay(0.12f))
    Spacer(Modifier.height(14.dp))
    GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyRingFaith, warm = true) {
        androidx.compose.material3.Text(heading.uppercase(), color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.Text(body, color = TextPrimary, fontSize = 17.sp, lineHeight = 25.sp)
    }
    Spacer(Modifier.height(16.dp))
    round.options.forEach { opt ->
        val picked = chosen == opt; val right = opt == round.answer
        val border = when { answered && right -> GreenText; answered && picked -> Warning; else -> NeutralOverlay(0.18f) }
        val fill = when { answered && right -> GreenPrimary.copy(alpha = 0.18f); answered && picked -> Warning.copy(alpha = 0.15f); else -> BgSurface }
        Box(Modifier.fillMaxWidth().padding(bottom = 10.dp).heightIn(min = 52.dp).clip(RoundedCornerShape(14.dp)).background(fill).border(1.dp, border, RoundedCornerShape(14.dp))
            .clickable(enabled = !answered) {
                val ms = (android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtMost(limit)
                chosen = opt
                val ok = opt == round.answer
                onAnswer(DcAnswer(if (ok) 1 else 0, ms, DuelChallenge.choicePoints(ok, ms, isLast)))
            }.padding(horizontal = 16.dp, vertical = 12.dp), contentAlignment = Alignment.CenterStart) {
            androidx.compose.material3.Text(choiceOption(pool, round, opt), color = TextPrimary, fontSize = 15.sp, lineHeight = 21.sp, fontWeight = if (answered && right) FontWeight.Bold else FontWeight.Normal)
        }
    }
    done?.let { a ->
        Text(when { a.ms >= limit && a.c == 0 && chosen == "" -> tr("Time's up"); a.c > 0 -> fillIn("Correct! +{0}", a.p); else -> tr("Not this time") },
            color = if (a.c > 0) GreenText else Warning, fontSize = 15.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }
}

@Composable
private fun BlanksRound(pool: DcPool, round: DcRound, done: DcAnswer?, onAnswer: (DcAnswer) -> Unit) {
    val v = pool.verse(round.verseId)!!
    val limit = DuelChallenge.BLANKS_SECONDS * 1000L
    val startedAt = remember { android.os.SystemClock.elapsedRealtime() }
    var typed by remember { mutableStateOf(List(round.blank.size) { "" }) }
    var elapsed by remember { mutableLongStateOf(0L) }
    var submitted by remember { mutableStateOf(false) }
    fun submit(timeout: Boolean) {
        if (submitted) return
        submitted = true
        val ms = if (timeout) limit else (android.os.SystemClock.elapsedRealtime() - startedAt).coerceAtMost(limit)
        val right = round.blank.indices.count { DuelChallenge.wordRight(typed[it], DuelChallenge.originalWord(v.en, round.blank[it])) }
        onAnswer(DcAnswer(right, ms, DuelChallenge.blanksPoints(right, ms)))
    }
    LaunchedEffect(Unit) {
        while (!submitted && done == null) {
            elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
            if (elapsed >= limit) { submit(true); break }
            kotlinx.coroutines.delay(250)
        }
    }
    LinearProgressIndicator(progress = { if (submitted) 0f else (1f - elapsed.toFloat() / limit).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)), color = if (!submitted && elapsed > limit - 10_000) Warning else Gold, trackColor = NeutralOverlay(0.12f))
    Spacer(Modifier.height(14.dp))
    GlassCard(modifier = Modifier.fillMaxWidth(), glow = HarmonyRingFaith, warm = true) {
        androidx.compose.material3.Text("“${DuelChallenge.blankedText(v.en, round.blank)}”", color = TextPrimary, fontSize = 16.sp, lineHeight = 25.sp)
        Spacer(Modifier.height(8.dp))
        androidx.compose.material3.Text("— ${if (I18n.spanish && v.esRef.isNotBlank()) v.esRef else v.ref}", color = HarmonyAccent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        if (I18n.spanish) androidx.compose.material3.Text(tr("The verse is in English (KJV)"), color = TextMuted, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
    }
    Spacer(Modifier.height(16.dp))
    if (done == null) {
        round.blank.indices.forEach { i ->
            OutlinedTextField(value = typed[i], onValueChange = { s -> typed = typed.toMutableList().also { it[i] = s } }, singleLine = true, enabled = !submitted,
                label = { Text(fillIn("Word {0}", i + 1)) }, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedTextColor = TextPrimary, unfocusedTextColor = TextPrimary, focusedBorderColor = Gold, unfocusedBorderColor = NeutralOverlay(0.2f)))
        }
        Button(onClick = { submit(false) }, colors = ButtonDefaults.buttonColors(containerColor = Gold), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Submit", color = Color(0xFF1F1B16), fontWeight = FontWeight.ExtraBold)
        }
    } else {
        round.blank.forEach { w -> Text(DuelChallenge.originalWord(v.en, w).trim(',', '.', ';', ':', '\'', '"', '?', '!'), color = GreenText, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        Spacer(Modifier.height(6.dp))
        Text(fillIn("{0} right", done.c) + " · +${done.p}", color = if (done.c > 0) GreenText else Warning, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

// ── Results (6.3 `results`) ───────────────────────────────────────────────────

@Composable
private fun ResultsBody(vm: AppViewModel, state: AppState, e: DcEntry, ch: DcChallenge, rows: List<DuelChallenge.Row>, code: String, justPlayed: Boolean, posting: Boolean, pool: DcPool, onDone: () -> Unit) {
    val ctx = LocalContext.current
    var card by remember { mutableStateOf(false) }
    val sorted = rows
    val ranks = DuelChallenge.ranks(sorted)
    val myIdx = sorted.indexOfFirst { it.pid == e.myPid }
    val total = maxOf(ch.players, sorted.size)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("${e.myS ?: 0}", color = GoldText, fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        if (myIdx >= 0) Text(fillIn("You are #{0} of {1}", ranks[myIdx], total), color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Text("${clock(e.myMs ?: 0L)} · " + fillIn("{0} right", e.myC ?: 0), color = TextSecondary, fontSize = 14.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        Spacer(Modifier.height(10.dp))
        val note = when {
            e.status == DuelChallengeStore.NOT_POSTED -> "Your score was saved on this phone, but the challenge closed before it could post."
            e.status == DuelChallengeStore.QUEUED && !posting -> "Your score is saved. It will post when you're online."
            else -> null
        }
        if (note != null) Text(note, color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center, lineHeight = 19.sp, modifier = Modifier.fillMaxWidth())
        if (!justPlayed && e.status != DuelChallengeStore.NOT_POSTED) Text(fillIn("You already played this one. Your score: {0}.", e.myS ?: 0), color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        if (posting) Box(Modifier.fillMaxWidth().padding(8.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Gold, modifier = Modifier.size(22.dp)) }
        Spacer(Modifier.height(16.dp))
        Leaderboard(vm, e, ch, rows, code, limit = 50)
        Spacer(Modifier.height(12.dp))
        Button(onClick = { card = true }, colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Text("Share my result", color = HarmonyOnGold, fontWeight = FontWeight.Bold)
        }
        OutlinedButton(onClick = { shareLink(ctx, code) }, shape = RoundedCornerShape(14.dp), border = BorderStroke(1.dp, Gold.copy(alpha = 0.7f)), modifier = Modifier.fillMaxWidth().height(48.dp).padding(top = 0.dp)) {
            Text("Invite more", color = GoldText, fontWeight = FontWeight.SemiBold)
        }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text("Done", color = TextPrimary) }
        Text("Challenges don't change your rating.", color = TextMuted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp))
    }
    if (card) DuelShareDialog(
        share = DuelShare(myScore = e.myS ?: 0, name = e.name,
            challenge = ChallengeCard(rank = if (myIdx >= 0) ranks[myIdx] else 0, players = total, text = DuelChallenge.shareText(code, AppLinks.refCode(), I18n.spanish, remember { com.holysteps.app.data.FaithFamily.mint("duel") }))),
        onDismiss = { card = false }
    )
}
