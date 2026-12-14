package com.holysteps.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.holysteps.app.data.AppLinks
import com.holysteps.app.data.AppState
import com.holysteps.app.data.AppViewModel
import com.holysteps.app.data.FaithFamily
import com.holysteps.app.data.FaithFamilyFlag
import com.holysteps.app.data.FaithFamilySync
import com.holysteps.app.data.KidsMode
import com.holysteps.app.data.PartnerLinkStatus
import com.holysteps.app.data.TeenMode
import com.holysteps.app.i18n.I18n
import com.holysteps.app.i18n.tr
import com.holysteps.app.ui.FaithFamilyCard
import com.holysteps.app.ui.VerseImage
import com.holysteps.app.ui.components.QrCodeImage
import com.holysteps.app.ui.premium.Text
import com.holysteps.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * My Faith Family (TREE-CONTRACT §3.8): the person in the middle, who brought them (if they chose), the people they
 * brought (counts only, local labels), and side branches from what the phone already has (groups, circles, family relay,
 * faith community, challenges, partners, step league). Drawn once with Canvas: no animation of any kind; pinch-zoom and
 * pan move the view, never the drawing. "Show as list" gives the same content as an accessible list.
 *
 * Teens see only "My groups" (D6): no parent, no children, no invites, no share card, no code entry.
 */

/** One leaf on a side branch: a group's own name (or a fixed label) and a short detail ("{0} people"). */
internal data class FfLeaf(val text: String, val detail: String = "")
internal data class FfBranch(val title: String, val leaves: List<FfLeaf>)

private fun people(n: Int): String = FaithFamily.peopleLabel(n, ::tr)

private fun monthYear(jw: String): String = runCatching {
    val d = java.time.LocalDate.parse(FaithFamily.weekMonday(jw) ?: return "")
    val loc = if (I18n.spanish) java.util.Locale.forLanguageTag("es-US") else java.util.Locale.US
    d.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", loc))
}.getOrDefault("")

private fun shareFamilyLink(ctx: Context) {
    val t = FaithFamily.mint("family")
    if (t.isEmpty()) return
    val link = FaithFamily.familyLink(t, AppLinks.refCode())
    runCatching {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, FaithFamilyCard.shareText(link))
        ctx.startActivity(Intent.createChooser(send, tr("Invite someone")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

@Composable
fun FaithFamilyScreen(vm: AppViewModel, state: AppState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val band by TeenMode.band.collectAsState()
    val teen = band == com.holysteps.app.data.AgeBand.TEEN
    // Kids profiles never show it; with the owner's switch off the screen is hidden.
    if (KidsMode.active || !FaithFamilyFlag.on) { LaunchedEffect(Unit) { onBack() }; return }

    val ff by FaithFamily.state.collectAsState()
    val failed by FaithFamilySync.failed.collectAsState()
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { runCatching { FaithFamily.load(ctx) } }
        if (!teen && state.firebaseUid.isNotBlank()) { vm.loadReadingGroups(); vm.loadChurches() }
    }
    val branches = rememberBranches(vm, teen)
    var asList by rememberSaveable { mutableStateOf(false) }
    var openBranch by remember { mutableStateOf<FfBranch?>(null) }
    var openChild by remember { mutableStateOf<FaithFamily.Slot?>(null) }
    var openParent by remember { mutableStateOf(false) }
    var showCode by remember { mutableStateOf(false) }
    var enterCode by remember { mutableStateOf(false) }
    var showAllChildren by remember { mutableStateOf(false) }
    val today = FaithFamily.today()
    val children = remember(ff) { ff.liveSlots.sortedWith(compareBy({ it.jw }, { it.seen })) }
    val headline = FaithFamily.headline(ff.direct, ff.further, ::tr)

    Column(Modifier.fillMaxSize().background(BgDark)) {
        Row(Modifier.fillMaxWidth().padding(top = 48.dp, start = 8.dp, end = 16.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, tr("Back"), tint = TextMuted) }
            Text(if (teen) "My groups" else "My Faith Family", color = TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { asList = !asList }) { Text(if (asList) "Show as tree" else "Show as list", color = GoldText, fontSize = 13.sp) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 100.dp)) {
            if (!teen) {
                Text(headline, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 23.sp)
                if (failed) Text("Couldn't update counts right now. Showing what this phone already knows.", color = TextMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                Spacer(Modifier.height(12.dp))
            }
            if (asList) FamilyList(teen, ff, children, branches, onChild = { openChild = it }, onParent = { openParent = true })
            else FamilyTree(teen, ff, children, branches, headline,
                onBranch = { openBranch = it }, onChild = { openChild = it }, onParent = { openParent = true }, onMore = { showAllChildren = true })

            if (!teen) {
                Spacer(Modifier.height(16.dp))
                Button(onClick = { shareFamilyLink(ctx) }, modifier = Modifier.fillMaxWidth().height(48.dp), shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = HarmonyGoldButton, contentColor = HarmonyOnGold)) {
                    Text("Invite someone", color = HarmonyOnGold, fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showCode = true }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(14.dp)) { Text("Show my code", color = GoldText, fontSize = 13.sp) }
                    if (ff.direct >= 1) ShareFamilyButton(ff.direct, ff.further, Modifier.weight(1f))
                }
                if (FaithFamily.mayEnterCode(ff, today, teen, KidsMode.active, FaithFamilyFlag.on)) {
                    TextButton(onClick = { enterCode = true }, modifier = Modifier.fillMaxWidth()) { Text("Have an invite code?", color = GoldText, fontSize = 13.sp) }
                }
                Spacer(Modifier.height(16.dp))
                Text("Your faith family lives on this phone. HolySteps keeps only sealed counts it can't read or connect to anyone, and never a list of who invited whom.",
                    color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp)
                Text("Counts from further down the tree can take a few days to arrive.", color = TextMuted, fontSize = 12.sp, lineHeight = 17.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }

    openBranch?.let { b -> BranchDialog(b) { openBranch = null } }
    openChild?.let { c -> ChildDialog(c, onDismiss = { openChild = null }) }
    if (openParent && ff.parent != null && !teen) ParentDialog(ff.parent!!, onDismiss = { openParent = false })
    if (showCode && !teen) CodeDialog { showCode = false }
    if (enterCode && !teen) EnterCodeDialog { enterCode = false }
    if (showAllChildren && !teen) AllChildrenDialog(children, onChild = { showAllChildren = false; openChild = it }) { showAllChildren = false }
}

// ── Side branches from what the phone already has ────────────────────────────

@Composable
private fun rememberBranches(vm: AppViewModel, teen: Boolean): List<FfBranch> {
    val ctx = LocalContext.current
    val faith by vm.faithLeagues.collectAsState()
    val reading by vm.readingTogether.collectAsState()
    val cycle by vm.cycleCircles.collectAsState()
    val habit by vm.habitCircles.collectAsState()
    val relay by vm.familyRelay.collectAsState()
    val church by vm.church.collectAsState()
    val coach by vm.partnerCoaching.collectAsState()
    val streaks by vm.friendStreaks.collectAsState()
    val leagues by vm.leagues.collectAsState()
    val safety by com.holysteps.app.data.SafetyManager.local.collectAsState()
    val freedom by com.holysteps.app.data.FreedomStore.state.collectAsState()
    val safetyUi by remember(safety.circleId, teen) {
        if (safety.circleId.isBlank() || teen) kotlinx.coroutines.flow.flowOf(null) else com.holysteps.app.data.SafetyManager.observe()
    }.collectAsState(initial = null)
    val cycleOpen = !com.holysteps.app.ui.screens.CycleLock.enabled(ctx) || com.holysteps.app.ui.screens.CycleLock.isUnlocked()
    val youth = remember(teen) { if (teen) runCatching { com.holysteps.app.data.TeenLocal.youthCodes(ctx) }.getOrDefault(emptyList()) else emptyList() }
    val challenges = remember { runCatching { com.holysteps.app.data.DuelChallengeStore.list(ctx) }.getOrDefault(emptyList()) }

    val groups = faith.myGroups.map { FfLeaf(it.name.ifBlank { tr("Groups") }, people(it.memberCount)) } +
        reading.groups.map { (_, g) -> FfLeaf(g.name.ifBlank { tr("Groups") }, people(g.memberUids.size)) }
    val circles = cycle.myCircles.map { FfLeaf(if (cycleOpen && it.name.isNotBlank()) it.name else tr("Cycle circle"), people(it.memberCount)) } +
        habit.myCircles.map { (_, c) -> FfLeaf(c.name.ifBlank { tr("Circles") }, people(c.memberUids.size)) }
    val out = ArrayList<FfBranch>()
    out += FfBranch("Groups", groups)
    out += FfBranch("Circles", circles)
    if (teen) {
        out += FfBranch("Youth group", youth.map { FfLeaf(it.label.ifBlank { it.title }) })
        return out.filter { it.leaves.isNotEmpty() }
    }
    relay.doc?.let { d -> out += FfBranch("Family relay", listOf(FfLeaf(d.name.ifBlank { tr("Family relay") }, people(d.memberUids.size)))) }
    out += FfBranch("Faith community", church.churches.map { (_, c) -> FfLeaf(c.name.ifBlank { tr("Faith community") }, people(c.memberUids.size)) })
    val played = challenges.count { it.played || it.host }
    val rivals = challenges.count { !it.host }
    if (played > 0 || rivals > 0) out += FfBranch("Challenges", listOf(FfLeaf(tr("{0} challenges played · {1} rivals").replace("{0}", "$played").replace("{1}", "$rivals"))))
    val partners = ArrayList<FfLeaf>()
    coach.doc?.takeIf { it.status == PartnerLinkStatus.ACTIVE.name || it.status == PartnerLinkStatus.PAUSED.name || it.status == PartnerLinkStatus.ACCEPTED.name }
        ?.let { partners += FfLeaf(tr("Partner coaching")) }
    if (freedom.partner != null) partners += FfLeaf(tr("Accountability partner"))
    streaks.forEach { _ -> partners += FfLeaf(tr("Walk partner")) }
    if (safety.circleId.isNotBlank()) partners += FfLeaf(tr("Walk Safety"), safetyUi?.circle?.memberUids?.size?.let { people(it) }.orEmpty())
    out += FfBranch("Partners", partners)
    if (leagues.joined && leagues.leagueId.isNotBlank()) out += FfBranch("Step league", listOf(FfLeaf(tr("Step league · Tier {0}").replace("{0}", "${leagues.tier}"))))
    return out.filter { it.leaves.isNotEmpty() }
}

// ── The tree (drawn once; pinch-zoom and pan only move the view) ─────────────

private data class Placed(val key: String, val center: Offset, val half: Size, val pill: Boolean)

@Composable
private fun FamilyTree(
    teen: Boolean, ff: FaithFamily.State, children: List<FaithFamily.Slot>, branches: List<FfBranch>, headline: String,
    onBranch: (FfBranch) -> Unit, onChild: (FaithFamily.Slot) -> Unit, onParent: () -> Unit, onMore: () -> Unit,
) {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val lineColor = TextMuted.copy(alpha = 0.55f)
    val accent = HarmonyGoldButton
    val nodeFill = BgSurface
    val ink = TextPrimary
    val muted = TextMuted
    val onAccent = HarmonyOnGold
    val person = rememberVectorPainter(Icons.Outlined.Person)
    var scale by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val shownKids = if (teen) emptyList() else children.takeLast(12)
    val moreKids = if (teen) 0 else (children.size - shownKids.size)
    val left = branches.filterIndexed { i, _ -> i % 2 == 0 }
    val right = branches.filterIndexed { i, _ -> i % 2 == 1 }
    val hasParent = !teen && ff.parent != null
    val kidRows = if (shownKids.size + (if (moreKids > 0) 1 else 0) > 7) 2 else 1
    val heightDp = if (teen) 360.dp else if (kidRows == 2) 640.dp else 560.dp
    var placed by remember { mutableStateOf<List<Placed>>(emptyList()) }
    val a11y = buildString {
        append(if (teen) tr("My groups") else headline)
        if (hasParent) append(". ").append(tr("Who brought you"))
        branches.forEach { b -> append(". ").append(tr(b.title)).append(": ").append(b.leaves.joinToString(", ") { l -> l.text + if (l.detail.isNotEmpty()) " " + l.detail else "" }) }
    }

    Box(
        Modifier.fillMaxWidth().height(heightDp).clip(RoundedCornerShape(18.dp)).background(BgSurface.copy(alpha = 0.35f))
            .border(1.dp, NeutralOverlay(0.10f), RoundedCornerShape(18.dp))
            .pointerInput(Unit) { detectTransformGestures { _, p, z, _ -> scale = (scale * z).coerceIn(0.6f, 3f); pan += p } }
            .semantics { contentDescription = a11y }
    ) {
        Canvas(
            Modifier.fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale; translationX = pan.x; translationY = pan.y }
                .pointerInput(placed, branches, shownKids) {
                    detectTapGestures { pos ->
                        val hit = placed.firstOrNull { p -> Rect(p.center - Offset(p.half.width, p.half.height), p.center + Offset(p.half.width, p.half.height)).contains(pos) }
                            ?: return@detectTapGestures
                        when {
                            hit.key == "parent" -> onParent()
                            hit.key == "more" -> onMore()
                            hit.key.startsWith("branch:") -> branches.getOrNull(hit.key.removePrefix("branch:").toInt())?.let(onBranch)
                            hit.key.startsWith("child:") -> shownKids.firstOrNull { it.s == hit.key.removePrefix("child:") }?.let(onChild)
                        }
                    }
                }
        ) {
            val w = size.width; val h = size.height
            val dp = density.density
            val cx = w / 2f
            val youY = if (teen) h * 0.5f else h * 0.40f
            val youR = 30f * dp
            val pillHalf = Size(w * 0.15f, 23f * dp)
            val stroke = 2f * dp
            val list = ArrayList<Placed>()
            list += Placed("you", Offset(cx, youY), Size(youR, youR), false)
            if (hasParent) list += Placed("parent", Offset(cx, h * 0.09f), Size(w * 0.22f, 22f * dp), true)
            fun side(items: List<FfBranch>, x: Float) {
                val gap = 62f * dp
                items.forEachIndexed { i, b ->
                    val y = youY + (i - (items.size - 1) / 2f) * gap
                    list += Placed("branch:" + branches.indexOf(b), Offset(x, y), pillHalf, true)
                }
            }
            side(left, w * 0.17f); side(right, w * 0.83f)
            val kidKeys = shownKids.map { "child:" + it.s } + if (moreKids > 0) listOf("more") else emptyList()
            val perRow = if (kidRows == 2) (kidKeys.size + 1) / 2 else kidKeys.size
            kidKeys.forEachIndexed { i, k ->
                val row = if (kidRows == 2 && i >= perRow) 1 else 0
                val idx = if (row == 1) i - perRow else i
                val count = if (row == 1) kidKeys.size - perRow else perRow
                val x = if (count == 1) cx else w * 0.1f + idx * (w * 0.8f / (count - 1))
                val y = if (row == 0) h * (if (kidRows == 2) 0.72f else 0.80f) else h * 0.88f
                list += Placed(k, Offset(x, y), Size(18f * dp, 18f * dp), k == "more")
            }

            // Connectors first (smooth cubic curves, 2 dp, the muted line color).
            fun curve(a: Offset, b: Offset, horizontal: Boolean) {
                val p = Path().apply {
                    moveTo(a.x, a.y)
                    if (horizontal) cubicTo((a.x + b.x) / 2f, a.y, (a.x + b.x) / 2f, b.y, b.x, b.y)
                    else cubicTo(a.x, (a.y + b.y) / 2f, b.x, (a.y + b.y) / 2f, b.x, b.y)
                }
                drawPath(p, lineColor, style = Stroke(stroke))
            }
            list.forEach { p ->
                when {
                    p.key == "parent" -> curve(Offset(cx, p.center.y + p.half.height), Offset(cx, youY - youR), false)
                    p.key.startsWith("branch:") -> {
                        val toLeft = p.center.x < cx
                        curve(Offset(if (toLeft) cx - youR else cx + youR, youY), Offset(if (toLeft) p.center.x + p.half.width else p.center.x - p.half.width, p.center.y), true)
                    }
                    p.key.startsWith("child:") || p.key == "more" -> curve(Offset(cx, youY + youR), Offset(p.center.x, p.center.y - p.half.height), false)
                }
            }
            // Nodes.
            list.forEach { p ->
                when {
                    p.key == "you" -> {
                        drawCircle(accent, youR, p.center)
                        drawPerson(person, p.center, youR * 1.1f, onAccent)
                        drawLabel(measurer, tr("You"), Offset(p.center.x, p.center.y + youR + 4f * dp), ink, 12, true, w * 0.3f)
                    }
                    p.key == "parent" -> {
                        pill(p, nodeFill, lineColor, stroke)
                        val label = ff.parent?.label?.ifBlank { null } ?: tr("Who brought you")
                        drawLabel(measurer, label, Offset(p.center.x, p.center.y - 8f * dp), ink, 12, true, p.half.width * 1.9f)
                    }
                    p.key.startsWith("branch:") -> {
                        val b = branches[p.key.removePrefix("branch:").toInt()]
                        pill(p, nodeFill, lineColor, stroke)
                        drawLabel(measurer, tr(b.title), Offset(p.center.x, p.center.y - 15f * dp), ink, 11, true, p.half.width * 1.85f)
                        val sub = if (b.leaves.size == 1) b.leaves[0].detail.ifBlank { b.leaves[0].text } else "${b.leaves.size}"
                        drawLabel(measurer, sub, Offset(p.center.x, p.center.y + 1f * dp), muted, 10, false, p.half.width * 1.85f)
                    }
                    p.key == "more" -> {
                        drawCircle(nodeFill, p.half.width, p.center); drawCircle(lineColor, p.half.width, p.center, style = Stroke(stroke))
                        drawLabel(measurer, "+$moreKids", Offset(p.center.x, p.center.y - 8f * dp), ink, 11, true, p.half.width * 2f)
                    }
                    p.key.startsWith("child:") -> {
                        val s = shownKids.first { it.s == p.key.removePrefix("child:") }
                        drawCircle(nodeFill, p.half.width, p.center); drawCircle(lineColor, p.half.width, p.center, style = Stroke(stroke))
                        drawPerson(person, p.center, p.half.width * 1.2f, ink)
                        if (s.n > 0) drawLabel(measurer, "+${s.n}", Offset(p.center.x, p.center.y + p.half.height + 2f * dp), muted, 10, true, w * 0.12f)
                    }
                }
            }
            if (placed != list) placed = list
        }
    }
}

private fun DrawScope.pill(p: Placed, fill: Color, line: Color, stroke: Float) {
    val tl = p.center - Offset(p.half.width, p.half.height)
    val size = Size(p.half.width * 2, p.half.height * 2)
    drawRoundRect(fill, tl, size, androidx.compose.ui.geometry.CornerRadius(p.half.height, p.half.height))
    drawRoundRect(line, tl, size, androidx.compose.ui.geometry.CornerRadius(p.half.height, p.half.height), style = Stroke(stroke))
}

private fun DrawScope.drawPerson(painter: androidx.compose.ui.graphics.vector.VectorPainter, center: Offset, side: Float, tint: Color) {
    translate(center.x - side / 2f, center.y - side / 2f) {
        with(painter) { draw(Size(side, side), colorFilter = ColorFilter.tint(tint)) }
    }
}

private fun DrawScope.drawLabel(m: TextMeasurer, text: String, topCenter: Offset, color: Color, sizeSp: Int, bold: Boolean, maxWidth: Float) {
    val r: TextLayoutResult = m.measure(
        text, TextStyle(color = color, fontSize = sizeSp.sp, fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal, textAlign = TextAlign.Center),
        overflow = TextOverflow.Ellipsis, maxLines = 1, constraints = Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1)),
    )
    drawText(r, topLeft = Offset(topCenter.x - r.size.width / 2f, topCenter.y))
}

// ── The same content as a list (TalkBack reads every node) ───────────────────

@Composable
private fun FamilyList(teen: Boolean, ff: FaithFamily.State, children: List<FaithFamily.Slot>, branches: List<FfBranch>,
                       onChild: (FaithFamily.Slot) -> Unit, onParent: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!teen && ff.parent != null) ListRow(ff.parent.label.ifBlank { tr("Who brought you") }, if (ff.parent.label.isNotBlank()) tr("Who brought you") else "", onParent)
        ListRow(tr("You"), "", null)
        if (!teen) children.forEach { c ->
            ListRow(c.label.ifBlank { tr("Joined in {0}").replace("{0}", monthYear(c.jw)) },
                (if (c.label.isNotBlank()) tr("Joined in {0}").replace("{0}", monthYear(c.jw)) + " · " else "") + tr("{0} more through them").replace("{0}", "${c.n}")) { onChild(c) }
        }
        branches.forEach { b ->
            Text(b.title, color = GoldText, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
            b.leaves.forEach { l -> ListRow(l.text, l.detail, null) }
        }
    }
}

@Composable
private fun ListRow(title: String, detail: String, onClick: (() -> Unit)?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(BgSurface).border(1.dp, NeutralOverlay(0.10f), RoundedCornerShape(12.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }.padding(12.dp)
    ) {
        Text(title, color = TextPrimary, fontSize = 14.sp)
        if (detail.isNotEmpty()) Text(detail, color = TextMuted, fontSize = 12.sp)
    }
}

// ── Sheets ───────────────────────────────────────────────────────────────────

@Composable
private fun BranchDialog(b: FfBranch, onDismiss: () -> Unit) {
    var all by remember { mutableStateOf(false) }
    val shown = if (all) b.leaves else b.leaves.take(6)
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(b.title, color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                shown.forEach { l ->
                    Column { Text(l.text, color = TextPrimary, fontSize = 14.sp); if (l.detail.isNotEmpty()) Text(l.detail, color = TextMuted, fontSize = 12.sp) }
                }
                if (!all && b.leaves.size > 6) TextButton(onClick = { all = true }) { Text(tr("+{0} more").replace("{0}", "${b.leaves.size - 6}"), color = GoldText) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = GoldText) } },
    )
}

@Composable
private fun ChildDialog(c: FaithFamily.Slot, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var label by remember { mutableStateOf(c.label) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text(tr("Joined in {0}").replace("{0}", monthYear(c.jw)), color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("{0} more through them").replace("{0}", "${c.n}"), color = TextSecondary, fontSize = 14.sp)
                Text("Name this branch", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = label, onValueChange = { label = it.take(FaithFamily.LABEL_MAX) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Only you see this name. It stays on this phone.", color = TextMuted, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = { FaithFamily.setChildLabel(ctx, c.s, label); onDismiss() }) { Text("Save", color = GoldText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) } },
    )
}

@Composable
private fun ParentDialog(p: FaithFamily.Parent, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var label by remember { mutableStateOf(p.label) }
    var confirm by remember { mutableStateOf(false) }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false }, containerColor = SolidSurface,
            title = { Text("Remove who brought me", color = TextPrimary) },
            text = { Text("You'll leave their tree. They'll see one less person.", color = TextSecondary) },
            confirmButton = { TextButton(onClick = { confirm = false; onDismiss(); scope.launch { FaithFamilySync.removeParent(ctx) } }) { Text("Remove", color = Color(0xFFF87171)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel", color = TextMuted) } },
        )
        return
    }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Who brought you", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Name this branch", color = TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = label, onValueChange = { label = it.take(FaithFamily.LABEL_MAX) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Only you see this name. It stays on this phone.", color = TextMuted, fontSize = 12.sp)
                TextButton(onClick = { confirm = true }) { Text("Remove who brought me", color = Color(0xFFF87171)) }
            }
        },
        confirmButton = { TextButton(onClick = { FaithFamily.setParentLabel(ctx, label); onDismiss() }) { Text("Save", color = GoldText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) } },
    )
}

@Composable
private fun AllChildrenDialog(children: List<FaithFamily.Slot>, onChild: (FaithFamily.Slot) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("My Faith Family", color = TextPrimary) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                children.forEach { c ->
                    ListRow(c.label.ifBlank { tr("Joined in {0}").replace("{0}", monthYear(c.jw)) }, tr("{0} more through them").replace("{0}", "${c.n}")) { onChild(c) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = GoldText) } },
    )
}

/** "Show my code": a QR of a fresh family link and the typed form. */
@Composable
private fun CodeDialog(onDismiss: () -> Unit) {
    val t = remember { FaithFamily.mint("family") }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Show my code", color = TextPrimary) },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (t.isNotEmpty()) {
                    QrCodeImage(FaithFamily.familyLink(t, AppLinks.refCode()), sizeDp = 220.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(FaithFamily.typed(t), color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close", color = GoldText) } },
    )
}

/** "Have an invite code?": typed or pasted (the clipboard is read only when Paste is tapped). */
@Composable
private fun EnterCodeDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    var text by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = SolidSurface,
        title = { Text("Have an invite code?", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = text, onValueChange = { text = it.take(80); message = null }, singleLine = true,
                    placeholder = { Text("Enter the code", color = TextMuted) },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters), modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = {
                    val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager)?.primaryClip
                    clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(ctx)?.toString()?.let { text = it.trim().take(80) }
                }) { Text("Paste", color = GoldText) }
                message?.let { Text(it, color = TextSecondary, fontSize = 13.sp) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val refused = FaithFamily.offerTyped(ctx, text)
                if (refused == null) onDismiss() else message = tr(refused)
            }) { Text("Connect", color = GoldText) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close", color = TextMuted) } },
    )
}

@Composable
private fun ShareFamilyButton(direct: Int, further: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    OutlinedButton(
        enabled = !busy, modifier = modifier, shape = RoundedCornerShape(14.dp),
        onClick = {
            val t = FaithFamily.mint("family")
            if (t.isEmpty()) return@OutlinedButton
            busy = true
            scope.launch {
                val bmp = withContext(Dispatchers.Default) { runCatching { FaithFamilyCard.render(direct, further) }.getOrNull() }
                val file = bmp?.let { withContext(Dispatchers.IO) { runCatching { VerseImage.writePng(ctx, it) }.getOrNull() } }
                FaithFamilyCard.share(ctx, file, FaithFamily.familyLink(t, AppLinks.refCode()))
                busy = false
            }
        },
    ) { Text("Share my faith family", color = GoldText, fontSize = 13.sp) }
}

/**
 * "Did this person bring you to HolySteps?" (§3.4): shown once for a token that arrived with a link or the install,
 * after the link's own flow (joining a group, opening a duel) is done. Yes puts this phone on their tree; No forgets it.
 */
@Composable
fun FaithFamilyOfferHost(route: String?) {
    val ctx = LocalContext.current
    val pending by FaithFamily.pending.collectAsState()
    val t = pending ?: return
    val busyRoute = route.orEmpty().let { it.startsWith("join") || it.startsWith("duel_challenge") || it.startsWith("onboarding") || it.startsWith("teen_") }
    if (busyRoute) return
    if (!FaithFamily.active()) { LaunchedEffect(t) { FaithFamily.decline(ctx) }; return }
    AlertDialog(
        onDismissRequest = { FaithFamily.decline(ctx) }, containerColor = SolidSurface,
        title = { Text("Did this person bring you to HolySteps?", color = TextPrimary) },
        text = {
            Text("If you say yes, you'll appear on their faith family tree as someone they brought. They won't see your name, only that one more person joined, and how many people you bring later. HolySteps never learns who invited whom.",
                color = TextSecondary, fontSize = 14.sp, lineHeight = 20.sp)
        },
        confirmButton = { TextButton(onClick = { FaithFamily.accept(ctx) }) { Text("Yes, they brought me", color = GoldText, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = { FaithFamily.decline(ctx) }) { Text("No, I was already here", color = TextMuted) } },
    )
}
